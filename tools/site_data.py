#!/usr/bin/env python3
"""Fills the website's live parts at deploy time, so visitors' browsers never call GitHub.

    python3 tools/site_data.py _site

Replaces the blocks between <!-- data:NAME --> and <!-- /data:NAME --> in index.html:
  issues        open issues labelled "good first issue" or "help wanted"
  contributors  people with commits, avatars downloaded into media/people/
  dev-avatar    the repository owner's avatar

Env: GITHUB_REPOSITORY (owner/name) and GITHUB_TOKEN (optional, raises rate limits).
Any network failure keeps the block's fallback content: the site always deploys.
"""
from __future__ import annotations

import html
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

API = "https://api.github.com"
TIMEOUT = 20
MAX_TASKS = 6
STARTER_LABELS = ("good first issue", "help wanted")


def log(msg: str) -> None:
    print(f"site_data: {msg}", file=sys.stderr)


def request(url: str, token: str | None, accept: str = "application/vnd.github+json") -> bytes | None:
    headers = {"Accept": accept, "User-Agent": "pickle-site-build"}
    if token and url.startswith(API):
        headers["Authorization"] = f"Bearer {token}"
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=TIMEOUT) as r:
            return r.read()
    except (urllib.error.URLError, TimeoutError, OSError) as e:
        log(f"{url}: {e}")
        return None


def api(path: str, token: str | None) -> list | dict | None:
    body = request(f"{API}/{path}", token)
    if body is None:
        return None
    try:
        return json.loads(body)
    except json.JSONDecodeError as e:
        log(f"{path}: bad JSON ({e})")
        return None


def save_avatar(url: str, dest: Path, size: int) -> bool:
    sep = "&" if "?" in url else "?"
    data = request(f"{url}{sep}s={size}", None, accept="image/*")
    if not data:
        return False
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_bytes(data)
    return True


def starter_issues(repo: str, token: str | None) -> list[dict]:
    seen: dict[int, dict] = {}
    for label in STARTER_LABELS:
        q = urllib.parse.quote(label)
        found = api(f"repos/{repo}/issues?state=open&labels={q}&per_page={MAX_TASKS}&sort=updated", token)
        for issue in found if isinstance(found, list) else []:
            if "pull_request" not in issue:
                issue["_label"] = label
                seen.setdefault(issue["number"], issue)
    return sorted(seen.values(), key=lambda i: i["number"])[:MAX_TASKS]


def render_issues(issues: list[dict]) -> str:
    e = html.escape
    return "\n".join(
        f'            <li><a class="task" href="{e(i["html_url"])}"><span><span class="num">#{i["number"]}</span>'
        f'{e(i["title"])}</span><span class="label">{e(i["_label"])}</span></a></li>'
        for i in issues
    )


def render_people(site: Path, people: list[dict] | None) -> str | None:
    if not people:
        return None
    out = []
    for p in people:
        login = p.get("login", "")
        if p.get("type") != "User" or login.endswith("[bot]") or not re.fullmatch(r"[A-Za-z0-9-]+", login):
            continue
        rel = f"media/people/{login}.png"
        inner = (f'<img src="{rel}" alt="{login}" width="56" height="56" loading="lazy">'
                 if save_avatar(p["avatar_url"], site / rel, 112)
                 else f'<span class="initial">{html.escape(login[:1].upper())}</span>')
        out.append(f'            <a class="person" href="https://github.com/{login}" title="{login}">{inner}</a>')
    return "\n".join(out) or None


def render_owner(site: Path, owner: str, token: str | None, people: list[dict] | None) -> str | None:
    user = api(f"users/{owner}", token)
    url = user.get("avatar_url") if isinstance(user, dict) else None
    url = url or next((p["avatar_url"] for p in people or [] if p.get("login") == owner), None)
    rel = f"media/people/{owner}.png"
    if not url or not save_avatar(url, site / rel, 480):
        return None
    return f'        <img src="{rel}" alt="Somraj Sarkar" width="240" height="240">'


def fill(page: str, name: str, content: str | None) -> str:
    pattern = re.compile(rf"(<!-- data:{name} -->\n).*?(\n?<!-- /data:{name} -->)", re.S)
    if not pattern.search(page):
        log(f"marker data:{name} not found")
        return page
    if content is None:
        log(f"{name}: keeping fallback")
        return page
    return pattern.sub(lambda m: m.group(1) + content + "\n" + m.group(2).lstrip("\n"), page, count=1)


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__, file=sys.stderr)
        return 2
    site = Path(sys.argv[1])
    index = site / "index.html"
    repo = os.environ.get("GITHUB_REPOSITORY", "YelloMush/Pickle")
    token = os.environ.get("GITHUB_TOKEN") or None
    owner = repo.split("/")[0]

    page = index.read_text(encoding="utf-8")
    issues = starter_issues(repo, token)
    page = fill(page, "issues", render_issues(issues) if issues else None)
    people = api(f"repos/{repo}/contributors?per_page=60", token)
    people = people if isinstance(people, list) else None
    page = fill(page, "contributors", render_people(site, people))
    page = fill(page, "dev-avatar", render_owner(site, owner, token, people))
    index.write_text(page, encoding="utf-8")
    log(f"{len(issues)} starter tasks")
    return 0


if __name__ == "__main__":
    sys.exit(main())

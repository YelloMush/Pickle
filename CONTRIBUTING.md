# Contributing

Thanks for wanting to help! Pickle is a small, ad-free, offline app, and the easiest way to make it better is often **not code at all**.

## Ways to help

| You can… | How | Kotlin? |
|---|---|---|
| Report a bug | [Open a bug report](https://github.com/YelloMush/Pickle/issues/new?template=bug_report.yml) | No |
| Suggest a song, or fix one | [Song or lesson issue](https://github.com/YelloMush/Pickle/issues/new?template=content.yml), or edit [`content/songs.json`](content/songs.json) | No |
| Improve a lesson's wording | Edit [`content/path.json`](content/path.json) | No |
| Add an exercise or tuning | Edit [`content/exercises.json`](content/exercises.json) / [`content/tunings.json`](content/tunings.json) | No |
| Suggest a feature | [Open a feature request](https://github.com/YelloMush/Pickle/issues/new?template=feature_request.yml) | No |
| Fix a bug or build a feature | Code, see below. Open an issue first for anything big | Yes |

The content format is documented in **[content/README.md](content/README.md)**.

### Editing content right on GitHub

No setup needed:

1. Open a file in [`content/`](content/), click the ✏️ pencil.
2. Make your change and click **Propose changes**. GitHub forks the repo and opens a pull request for you.
3. CI checks your change in a few minutes. If it fails, the log says exactly which entry to fix.

## Building it yourself

You need **JDK 21** and the **Android SDK** (platform `android-37.2`); Android Studio installs both.

```bash
git clone https://github.com/YelloMush/Pickle.git
cd Pickle
./gradlew test               # all unit tests (the same as CI)
./gradlew :app:installDebug  # onto a phone with USB debugging on
```

Tuning, coaching and content live in plain-Kotlin modules (`core/dsp`, `core/theory`, `core/coach`) whose tests run on a normal JVM, no phone needed. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) explains how the pieces fit.

## The non-negotiables

These are what the app *is*, so pull requests that break them won't be merged:

- **No network access.** No `INTERNET` permission, no SDKs that phone home, no analytics, no crash reporters.
- **No ads, no tracking, no accounts.**
- **No copyrighted material.** No tabs, lyrics or sheet music, and no assets you don't have the rights to.
- **Original design.** Not a copy of another app's look.

## Pull requests

- One change per PR; keep it small.
- `./gradlew test` passes. Warnings are errors in the core modules.
- Changing the UI? Add a screenshot or a short clip.
- Don't rename existing lesson or exercise ids: people's saved progress uses them.
- Write commit messages that say *why*.

By contributing you agree that your work is licensed under the project's [GPL-3.0 license](LICENSE).

## Be kind

Everyone here is learning, the guitar and the code. Be patient and constructive, and assume good intent.
Taking part means agreeing to the [code of conduct](CODE_OF_CONDUCT.md). Security problems go through
[private reporting](SECURITY.md), not public issues.

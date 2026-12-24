#!/usr/bin/env python3
"""Builds the README's and website's images from rendered app screens.

  ./gradlew :app:testDebugUnitTest -PscreenshotDir=$OUT --tests '*ScreenshotTest*' --tests '*ReadmeMediaTest*'
  python3 tools/readme_media.py $OUT

Writes docs/readme/: hero-light.png, hero-dark.png, demo-*.gif and screens/*.png.
Needs Pillow.
"""
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "readme"
FONTS = ROOT / "app" / "src" / "main" / "res" / "font"

CREAM, INK = (251, 246, 236), (23, 21, 31)
DARK_BG = (10, 10, 10)
PASTELS = [(200, 192, 248), (192, 230, 214), (247, 221, 114), (243, 186, 216), (248, 208, 180)]


def font(weight: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONTS / f"outfit_{weight}.ttf"), size)


def rounded(im: Image.Image, radius: int) -> Image.Image:
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width - 1, im.height - 1), radius, fill=255)
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out


def phone(screen: Image.Image, height: int, dark: bool) -> Image.Image:
    """A screenshot in a simple rounded phone body with a soft shadow."""
    bezel = max(8, height // 70)
    shot = screen.convert("RGB").resize((round(screen.width * (height - 2 * bezel) / screen.height), height - 2 * bezel), Image.LANCZOS)
    w, h = shot.width + 2 * bezel, height
    body = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ImageDraw.Draw(body).rounded_rectangle(
        (0, 0, w - 1, h - 1), radius=h // 15, fill=(38, 38, 42) if dark else INK,
        outline=(90, 90, 96) if dark else None, width=2,
    )
    body.alpha_composite(rounded(shot, h // 15 - bezel), (bezel, bezel))
    pad = 60
    canvas = Image.new("RGBA", (w + 2 * pad, h + 2 * pad), (0, 0, 0, 0))
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((pad, pad + 18, pad + w, pad + h + 18), radius=h // 15, fill=(0, 0, 0, 150 if dark else 70))
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(26)))
    canvas.alpha_composite(body, (pad, pad))
    return canvas


def hero(shots: Path, dark: bool, chips: tuple[str, ...] = ("No ads", "No account", "Works offline")) -> Image.Image:
    W, H = 1800, 900
    bg = DARK_BG if dark else CREAM
    ink = (240, 238, 232) if dark else INK
    muted = (150, 150, 150) if dark else (96, 92, 104)
    im = Image.new("RGBA", (W, H), bg + (255,))

    # Soft pastel glow behind the phones.
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    g = ImageDraw.Draw(glow)
    alpha = 70 if dark else 200
    for (x, y, r), c in zip([(1180, 330, 300), (1480, 560, 260), (980, 640, 230), (1560, 200, 180)], PASTELS):
        g.ellipse((x - r, y - r, x + r, y + r), fill=c + (alpha,))
    im.alpha_composite(glow.filter(ImageFilter.GaussianBlur(90)))

    d = ImageDraw.Draw(im)
    x = 110
    d.text((x, 170), "Pickle", font=font("extrabold", 150), fill=ink)
    d.text((x, 330), "Guitar tuner & coach", font=font("light", 72), fill=ink)
    d.text((x, 450), "Tune up in seconds, then learn guitar", font=font("regular", 40), fill=muted)
    d.text((x, 502), "with a coach that listens. A few minutes a day.", font=font("regular", 40), fill=muted)

    px, py = x, 610
    for label, c in zip(chips, [PASTELS[2], PASTELS[1], PASTELS[0]]):
        f = font("semibold", 30)
        tw = d.textlength(label, font=f)
        d.rounded_rectangle((px, py, px + tw + 48, py + 58), radius=29, fill=c)
        d.text((px + 24, py + 11), label, font=f, fill=INK)
        px += tw + 48 + 16

    names = (["1-tuner-in-tune.png", "2b-practice-dark.png", "12c-session-dark.png"] if dark
             else ["tuner-final.png", "2-practice-today.png", "12-session.png"])
    tuner, home, session = (Image.open(shots / n) for n in names)
    back_h, front_h = 700, 800
    left = phone(home, back_h, dark)
    right = phone(session, back_h, dark)
    front = phone(tuner, front_h, dark)
    im.alpha_composite(left, (900, 150))
    im.alpha_composite(right, (1390, 150))
    im.alpha_composite(front, (1110, 30))
    return im.convert("RGB")


def frames(folder: Path, width: int):
    """Frames scaled to [width]; consecutive duplicates collapse into one longer frame."""
    out = []
    for p in sorted(folder.glob("*.png")):
        f = Image.open(p).convert("RGB")
        f = f.resize((width, round(f.height * width / f.width)), Image.LANCZOS)
        if out and ImageChops.difference(out[-1][0], f).getbbox() is None:
            out[-1][1] += 1
        else:
            out.append([f, 1])
    return out


def gif(folder: Path, name: str, step_ms: int, hold_ms: int, last_ms: int, width: int = 360):
    seq = frames(folder, width)
    images, durations = [], []
    for i, (f, n) in enumerate(seq):
        images.append(f.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
        ms = step_ms if n == 1 else max(hold_ms, step_ms * n)
        durations.append(last_ms if i == len(seq) - 1 else ms)
    images[0].save(OUT / name, save_all=True, append_images=images[1:], duration=durations, loop=0, optimize=True, disposal=1)
    print(f"{name}: {len(images)} frames, {(OUT / name).stat().st_size // 1024} KB")


def screen(src: Path, name: str, width: int = 540):
    im = Image.open(src).convert("RGB")
    im = im.resize((width, round(im.height * width / im.width)), Image.LANCZOS)
    im.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(OUT / "screens" / name, optimize=True)


def main():
    shots = Path(sys.argv[1])
    (OUT / "screens").mkdir(parents=True, exist_ok=True)
    tuner_frames = sorted((shots / "frames" / "tuner").glob("*.png"))
    Image.open(tuner_frames[-1]).save(shots / "tuner-final.png")

    for dark in (False, True):
        name = "hero-dark.png" if dark else "hero-light.png"
        hero(shots, dark).save(OUT / name, optimize=True)
        print(f"{name}: {(OUT / name).stat().st_size // 1024} KB")
    # Link previews (og:image) and the GitHub social preview: 1280×640, light.
    social = hero(shots, False, chips=("Open source", "No ads", "Works offline"))
    social.resize((1280, 640), Image.LANCZOS).save(OUT / "social-preview.png", optimize=True)

    gif(shots / "frames" / "tuner", "demo-tuner.gif", step_ms=70, hold_ms=700, last_ms=2200)
    gif(shots / "frames" / "session", "demo-session.gif", step_ms=50, hold_ms=900, last_ms=2200)
    gif(shots / "frames" / "levelcheck", "demo-levelcheck.gif", step_ms=900, hold_ms=1400, last_ms=2400)

    for src, name in [
        ("1b-tuner-flat-light.png", "tuner.png"),
        ("2-practice-today.png", "home.png"),
        ("12-session.png", "session.png"),
        ("12b-session-feed.png", "keep-going.png"),
        ("11-whole-path.png", "path.png"),
        ("8-lesson-chord.png", "lesson.png"),
        ("9-chord-check.png", "chord-check.png"),
        ("10-strum.png", "strum.png"),
        ("6-learn-chords.png", "learn-chords.png"),
        ("5-learn-scales.png", "learn-scales.png"),
        ("1-tuner-in-tune.png", "tuner-dark.png"),
        ("12c-session-dark.png", "session-dark.png"),
        ("2b-practice-dark.png", "home-dark.png"),  # used by the website
        ("0c-levelcheck-result.png", "levelcheck.png"),
    ]:
        screen(shots / src, name)
    total = sum(p.stat().st_size for p in OUT.rglob("*") if p.is_file())
    print(f"total {total // 1024} KB")


if __name__ == "__main__":
    main()

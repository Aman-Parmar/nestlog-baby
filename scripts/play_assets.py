#!/usr/bin/env python3
"""Generate Play Store assets from Roborazzi captures.

Usage: python3 scripts/play_assets.py <ci-screenshots-dir>
  <dir>/phone/*.png  9:16 captures (1233x2193)
  <dir>/wear/*.png   1:1 captures (576x576)

Outputs (all spec-checked):
  docs/play/screenshots/phone/01..08  1080x1920 RGB
  docs/play/screenshots/headline-variant/01..03  1080x1920 RGB, band <=15%
  docs/play/screenshots/wear/01..02   576x576 RGB
  docs/play/icon-512.png              512x512 RGBA
  docs/play/feature-graphic-1024x500.png  1024x500 RGB
  docs/screenshots/{phone,wear} refreshed from captures
"""
import math
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SERIF = "/usr/share/fonts/truetype/noto/NotoSerif-Bold.ttf"
SANS = "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"

PLUM = (74, 46, 63)
PLUM_DEEP = (51, 32, 47)
CREAM = (255, 246, 234)
MOONLIGHT = (247, 232, 216)
HONEY = (246, 205, 126)
ROSE = (201, 111, 82)
ROSE_LIGHT = (240, 180, 155)
EGG = (255, 252, 246)

PHONE_ORDER = [
    ("02-today.png", "01-today-hero.png"),
    ("13-dock-closeup.png", "02-one-tap-log.png"),
    ("03-timeline.png", "03-timeline.png"),
    ("04-charts.png", "04-patterns.png"),
    ("05-growth-milestones.png", "05-growing.png"),
    ("10-widget.png", "06-widget.png"),
    ("11-privacy.png", "07-privacy-export.png"),
    ("01-onboarding.png", "08-onboarding.png"),
]
HEADLINES = [
    ("01-today-hero.png", "Log it one-handed."),
    ("02-one-tap-log.png", "Feed, diaper, sleep. One tap."),
    ("03-timeline.png", "The whole day, at a glance."),
]


def flatten(img: Image.Image, bg=CREAM) -> Image.Image:
    img = img.convert("RGBA")
    base = Image.new("RGB", img.size, bg)
    base.paste(img, mask=img.split()[3])
    return base


def phone_shot(src: Path) -> Image.Image:
    """9:16 capture -> 1080x1920 RGB."""
    return flatten(Image.open(src)).resize((1080, 1920), Image.LANCZOS)


def headline_variant(src: Path, text: str) -> Image.Image:
    """Headline band <=15% of frame on plum, raw UI below (control = raw)."""
    band = 270  # 14% of 1920
    ui = Image.open(src).convert("RGB").resize((1080, 1920 - band), Image.LANCZOS)
    out = Image.new("RGB", (1080, 1920), PLUM)
    out.paste(ui, (0, band))
    d = ImageDraw.Draw(out)
    size = 74
    while size > 40:
        font = ImageFont.truetype(SERIF, size)
        if d.textlength(text, font=font) <= 960:
            break
        size -= 4
    d.text((60, band // 2), text, font=font, fill=MOONLIGHT, anchor="lm")
    d.rectangle([60, band - 26, 180, band - 18], fill=HONEY)
    return out


def draw_icon(size=512) -> Image.Image:
    """Enlarged moon, no stars, thick nest. RGBA full square."""
    s = size * 4
    img = Image.new("RGBA", (s, s), PLUM + (255,))
    d = ImageDraw.Draw(img)
    # crescent: honey disc minus offset plum disc
    cx, cy, r = s * 0.56, s * 0.38, s * 0.30
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=HONEY + (255,))
    ox, oy, orr = cx + r * 0.52, cy - r * 0.34, r * 0.86
    d.ellipse([ox - orr, oy - orr, ox + orr, oy + orr], fill=PLUM + (255,))
    # egg
    ex, ey, ew, eh = s * 0.50, s * 0.66, s * 0.17, s * 0.22
    d.ellipse([ex - ew / 2, ey - eh / 2, ex + ew / 2, ey + eh / 2], fill=EGG + (255,))
    # thick nest: layered arcs
    for i, (col, yy, ww) in enumerate([
        (ROSE_LIGHT, 0.70, 0.045),
        (ROSE, 0.75, 0.055),
        ((156, 74, 48), 0.81, 0.055),
    ]):
        box = [s * 0.13, s * (yy - 0.16), s * 0.87, s * (yy + 0.16)]
        d.arc(box, start=15, end=165, fill=col + (255,), width=int(s * ww))
    return img.resize((size, size), Image.LANCZOS)


def feature_graphic(hero: Path) -> Image.Image:
    """'One thumb at 3am.' + hero UI crop. Cream ground (not near-black),
    center-safe, no icon repeat, no promo words."""
    W, H = 1024, 500
    img = Image.new("RGB", (W, H), CREAM)
    d = ImageDraw.Draw(img)
    # soft blush wash right side
    for x in range(W):
        t = max(0.0, (x - 430) / (W - 430))
        col = tuple(int(CREAM[i] + (246 - CREAM[i]) * t * 0.7) if i == 0 else
                    int(CREAM[i] + ((217, 198)[i - 1] - CREAM[i]) * t * 0.7)
                    for i in range(3))
        d.line([(x, 0), (x, H)], fill=col)
    # hero UI crop in rounded frame, center-safe
    ui = Image.open(hero).convert("RGB")
    crop = ui.crop((30, 400, 1050, 1290)).resize((380, 332), Image.LANCZOS)
    mask = Image.new("L", crop.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, crop.size[0], crop.size[1]], 36, fill=255)
    img.paste(crop, (590, 84), mask)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([590, 84, 970, 416], 36, outline=(232, 179, 148), width=3)
    font = ImageFont.truetype(SERIF, 84)
    d.text((64, 150), "One thumb", font=font, fill=PLUM_DEEP)
    d.text((64, 248), "at 3am.", font=font, fill=PLUM_DEEP)
    d.rectangle([68, 368, 188, 378], fill=ROSE)
    sub = ImageFont.truetype(SANS, 30)
    d.text((64, 402), "Feeds · diapers · sleep", font=sub, fill=(122, 101, 92))
    return img


def main() -> None:
    src = Path(sys.argv[1])
    phone_in, wear_in = src / "phone", src / "wear"
    play_phone = ROOT / "docs/play/screenshots/phone"
    play_wear = ROOT / "docs/play/screenshots/wear"
    variant = ROOT / "docs/play/screenshots/headline-variant"
    for d in (play_phone, play_wear, variant):
        d.mkdir(parents=True, exist_ok=True)
    for old in play_phone.glob("*.png"):
        old.unlink()

    for src_name, out_name in PHONE_ORDER:
        phone_shot(phone_in / src_name).save(play_phone / out_name)
        print("phone", out_name)
    for name, text in HEADLINES:
        headline_variant(play_phone / name, text).save(variant / name)
        print("variant", name, repr(text))
    for f in sorted(wear_in.glob("*.png")):
        img = flatten(Image.open(f), bg=PLUM_DEEP).resize((576, 576), Image.LANCZOS)
        img.save(play_wear / f.name)
        print("wear", f.name)

    draw_icon().save(ROOT / "docs/play/icon-512.png")
    feature_graphic(play_phone / "01-today-hero.png").save(
        ROOT / "docs/play/feature-graphic-1024x500.png")
    print("icon + feature graphic")

    # refresh docs screenshots from captures
    for kind in ("phone", "wear"):
        dst = ROOT / "docs/screenshots" / kind
        dst.mkdir(parents=True, exist_ok=True)
        for f in (src / kind).glob("*.png"):
            shutil.copy(f, dst / f.name)


if __name__ == "__main__":
    main()

"""Builds 1080x1920 Play Store screenshots (caption + app screen) from docs/screenshots.

Play requires the long side to be at most twice the short side, so raw 1080x2400
emulator shots can't be uploaded as is.  Run: python3 play-store/make_store_screenshots.py
"""
import os
from PIL import Image, ImageDraw, ImageFont

SRC = "docs/screenshots"
OUT = "play-store/screenshots"
W, H = 1080, 1920
BG = (240, 68, 58)
BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
REG = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"

SETS = {
    "en": [
        ("en-1-on-light", "Take back your time", "Limit Reels, Shorts & TikTok"),
        ("en-3-pause-light", "Pause. Breathe.", "5 seconds to change your mind"),
        ("en-2-scrolled-light", "You choose the rules", "Per app, with a daily limit"),
        ("en-4-on-dark", "Beautiful in the dark", "Light and dark theme"),
        ("en-5-consent", "Private by design", "No internet. No data collected."),
    ],
    "uk": [
        ("3-on-light", "Поверніть собі час", "Обмеження Reels, Shorts і TikTok"),
        ("7-pause-light", "Пауза. Вдих.", "5 секунд, щоб передумати"),
        ("6-scrolled-light", "Ваші правила", "Для кожного додатка, з денним лімітом"),
        ("8-pause-dark", "Гарно і в темряві", "Світла й темна тема"),
        ("5-consent-dark", "Приватність понад усе", "Без інтернету. Без збору даних."),
    ],
}


def rounded(img, radius):
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, *img.size], radius, fill=255)
    out = Image.new("RGBA", img.size)
    out.paste(img, (0, 0), mask)
    return out


def build(name, title, sub, path):
    canvas = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(canvas)
    ft, fs = ImageFont.truetype(BOLD, 76), ImageFont.truetype(REG, 42)
    d.text((W // 2, 150), title, font=ft, fill="white", anchor="mm")
    d.text((W // 2, 240), sub, font=fs, fill=(255, 225, 222), anchor="mm")
    shot = Image.open(os.path.join(SRC, name + ".png")).convert("RGB")
    shot = shot.crop((0, 0, shot.width, int(shot.height * 0.93)))  # drop gesture bar
    sw = 860
    sh = int(shot.height * sw / shot.width)
    shot = rounded(shot.resize((sw, sh), Image.LANCZOS), 48)
    canvas.paste(shot, ((W - sw) // 2, 330), shot)
    canvas.save(path)


for lang, items in SETS.items():
    os.makedirs(os.path.join(OUT, lang), exist_ok=True)
    for i, (name, title, sub) in enumerate(items, 1):
        if os.path.exists(os.path.join(SRC, name + ".png")):
            build(name, title, sub, os.path.join(OUT, lang, f"{i}.png"))
            print("built", lang, i)

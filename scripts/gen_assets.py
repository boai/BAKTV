#!/usr/bin/env python3
"""生成 BAKTV 的 TV banner 与各密度应用图标（无外部素材，纯渐变绘制）。"""

from __future__ import annotations

import math
import os
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"

BG_TOP = (11, 13, 20)
BG_BOTTOM = (26, 12, 36)
MAGENTA = (255, 61, 129)
CYAN = (34, 211, 238)
GOLD = (255, 209, 102)


def _font(size: int) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    """优先使用系统 Helvetica/PingFang，找不到则退回默认字体。"""
    for path in (
        "/System/Library/Fonts/Helvetica.ttc",
        "/System/Library/Fonts/PingFang.ttc",
        "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
    ):
        try:
            if os.path.exists(path):
                return ImageFont.truetype(path, size)
        except OSError:
            continue
    return ImageFont.load_default()


def _gradient(width: int, height: int) -> Image.Image:
    image = Image.new("RGB", (width, height), BG_TOP)
    pixels = image.load()
    for y in range(height):
        t = y / max(1, height - 1)
        r = int(BG_TOP[0] + (BG_BOTTOM[0] - BG_TOP[0]) * t)
        g = int(BG_TOP[1] + (BG_BOTTOM[1] - BG_TOP[1]) * t)
        b = int(BG_TOP[2] + (BG_BOTTOM[2] - BG_TOP[2]) * t)
        for x in range(width):
            pixels[x, y] = (r, g, b)
    return image


def _glow(image: Image.Image, center: tuple[int, int], radius: int, color: tuple[int, int, int]) -> None:
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    draw.ellipse(
        (center[0] - radius, center[1] - radius, center[0] + radius, center[1] + radius),
        fill=(*color, 70),
    )
    layer = layer.filter(ImageFilter.GaussianBlur(radius // 2))
    image.alpha_composite(layer) if image.mode == "RGBA" else image.paste(
        Image.alpha_composite(image.convert("RGBA"), layer).convert("RGB")
    )


def make_banner() -> None:
    width, height = 320, 180
    image = _gradient(width, height).convert("RGBA")
    _glow(image, (58, 46), 62, MAGENTA)
    _glow(image, (262, 140), 66, CYAN)
    draw = ImageDraw.Draw(image)

    # 简单音波线条
    for i in range(7):
        x = 24 + i * 10
        h = 10 + int(abs(math.sin(i * 0.9)) * 30)
        draw.rounded_rectangle((x, 138 - h // 2, x + 4, 138 + h // 2), radius=2, fill=(*CYAN, 150))

    draw.text((24, 22), "BAKTV", font=_font(46), fill=(245, 245, 250, 255))
    draw.text((26, 78), "电视点歌", font=_font(24), fill=(*GOLD, 255))
    draw.text((26, 112), "点歌 · 跟唱 · 同步歌词", font=_font(12), fill=(184, 190, 208, 255))

    out = RES / "drawable" / "tv_banner.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    image.convert("RGB").save(out, "PNG")
    print(f"wrote {out}")


def make_icon(size: int) -> Image.Image:
    image = _gradient(size, size).convert("RGBA")
    _glow(image, (int(size * 0.2), int(size * 0.2)), int(size * 0.35), MAGENTA)
    _glow(image, (int(size * 0.8), int(size * 0.8)), int(size * 0.38), CYAN)
    draw = ImageDraw.Draw(image)
    text = "B"
    font = _font(int(size * 0.58))
    box = draw.textbbox((0, 0), text, font=font)
    tw, th = box[2] - box[0], box[3] - box[1]
    draw.text(
        ((size - tw) / 2 - box[0], (size - th) / 2 - box[1] - size * 0.03),
        text,
        font=font,
        fill=(245, 245, 250, 255),
    )
    return image.convert("RGB")


def make_icons() -> None:
    for folder, size in (
        ("mipmap-mdpi", 48),
        ("mipmap-hdpi", 72),
        ("mipmap-xhdpi", 96),
        ("mipmap-xxhdpi", 144),
        ("mipmap-xxxhdpi", 192),
    ):
        out = RES / folder / "ic_launcher.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        make_icon(size).save(out, "PNG")
        print(f"wrote {out} ({size}x{size})")


if __name__ == "__main__":
    make_banner()
    make_icons()

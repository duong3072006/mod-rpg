#!/usr/bin/env python3
"""
Generates 3 pure white-on-black additive VFX textures for Mini-Boss Cyclops Warden:
- cyclops_magic_outer.png: 512x512 Fairy Tail Warden Magic Circle (chain-link outer ring, 6-flange war-mace star, iron runes)
- cyclops_magic_inner.png: 512x512 Fairy Tail Cyclops Eye & Prison Crest inner seal
- cyclops_prison_bars.png: 256x256 glowing iron prison bar lattice + chain bands for Hắc Ngục Triệu Hồi
Outputs to: src/main/resources/assets/abyssalrpg/textures/vfx/cyclops_*.png
"""

import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT_DIR = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "textures" / "vfx"
OUT_DIR.mkdir(parents=True, exist_ok=True)


def save_additive_gray(arr_01: np.ndarray, name: str) -> None:
    arr = np.clip(arr_01, 0.0, 1.0)
    u8 = np.round(arr * 255.0).astype(np.uint8)
    rgba = np.stack([u8, u8, u8, u8], axis=-1)
    out = OUT_DIR / name
    Image.fromarray(rgba, mode="RGBA").save(out)
    print(f"VFX_TEX_OK: {out.name} ({rgba.shape[1]}x{rgba.shape[0]}, max={u8.max()})")


def gen_magic_outer() -> None:
    S = 512
    cx = cy = S * 0.5
    img = Image.new("L", (S, S), 0)
    draw = ImageDraw.Draw(img)

    for r, w, val in [(238, 6, 255), (222, 3, 215), (190, 5, 245), (176, 2, 185), (132, 3, 200)]:
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), outline=val, width=w)

    # 6-point Iron Warden Hexagram
    for tri in range(2):
        pts = []
        for k in range(3):
            a = math.radians(tri * 60.0 + k * 120.0 - 90.0)
            pts.append((cx + math.cos(a) * 188.0, cy + math.sin(a) * 188.0))
        draw.polygon(pts, outline=250, width=5)

    # 12 iron shackle / spike runes between r=192..220
    for i in range(12):
        a = math.radians(i * 30.0)
        ca, sa = math.cos(a), math.sin(a)
        tx, ty = -sa, ca
        r0, r1 = 195.0, 219.0
        rm = 0.5 * (r0 + r1)
        p0 = (cx + ca * r0, cy + sa * r0)
        p1 = (cx + ca * r1, cy + sa * r1)
        pl = (cx + ca * rm - tx * 10.0, cy + sa * rm - ty * 10.0)
        pr = (cx + ca * rm + tx * 10.0, cy + sa * rm + ty * 10.0)
        draw.polygon([p0, pl, p1, pr], outline=245, width=3)
        draw.line([p0, p1], fill=220, width=2)

    # 6 heavy studded nodes at star tips
    for k in range(6):
        a = math.radians(k * 60.0 - 90.0)
        vx, vy = cx + math.cos(a) * 188.0, cy + math.sin(a) * 188.0
        draw.ellipse((vx - 12, vy - 12, vx + 12, vy + 12), outline=255, width=4)
        draw.ellipse((vx - 4, vy - 4, vx + 4, vy + 4), fill=255)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=4.0)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.50, 0.0, 1.0)
    yy, xx = np.mgrid[0:S, 0:S]
    rr = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (S * 0.5)
    mask = np.clip((0.99 - rr) / 0.04, 0.0, 1.0)
    save_additive_gray(combined * mask, "cyclops_magic_outer.png")


def gen_magic_inner() -> None:
    S = 512
    cx = cy = S * 0.5
    img = Image.new("L", (S, S), 0)
    draw = ImageDraw.Draw(img)

    for r, w, val in [(212, 5, 255), (160, 3, 215), (104, 4, 240)]:
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), outline=val, width=w)

    # Central Cyclops Diamond Eye Sigil
    eye = [(cx, cy - 54), (cx + 88, cy), (cx, cy + 54), (cx - 88, cy)]
    draw.polygon(eye, outline=255, width=5)
    draw.ellipse((cx - 26, cy - 26, cx + 26, cy + 26), outline=255, width=4)
    draw.ellipse((cx - 10, cy - 20, cx + 10, cy + 20), fill=255)

    # 8 heavy radial mace flanges
    for k in range(8):
        a = math.radians(k * 45.0)
        ca, sa = math.cos(a), math.sin(a)
        draw.line([(cx + ca * 106, cy + sa * 106), (cx + ca * 208, cy + sa * 208)], fill=245, width=4)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=3.8)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.48, 0.0, 1.0)
    yy, xx = np.mgrid[0:S, 0:S]
    rr = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (S * 0.5)
    mask = np.clip((0.99 - rr) / 0.04, 0.0, 1.0)
    save_additive_gray(combined * mask, "cyclops_magic_inner.png")


def gen_prison_bars() -> None:
    """256x256 glowing iron prison cage bars + horizontal shackle bands (tiles seamlessly horizontally)."""
    W, H = 256, 256
    img = Image.new("L", (W, H), 0)
    draw = ImageDraw.Draw(img)

    # 4 vertical pointed iron bars
    for i in range(4):
        x = int((i + 0.5) * (W / 4.0))
        draw.rectangle((x - 6, 24, x + 6, H - 14), fill=235)
        draw.line([(x, 12), (x, H - 12)], fill=255, width=4)
        # Spearhead top spike
        draw.polygon([(x, 4), (x - 10, 26), (x + 10, 26)], fill=255)

    # 3 horizontal iron lock bands
    for y in [34, 128, 224]:
        draw.rectangle((0, y - 5, W, y + 5), fill=225)
        draw.line([(0, y), (W, y)], fill=255, width=3)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=4.5)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.52, 0.0, 1.0)
    # Soft fade near very top and bottom
    yy = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    vmask = np.clip(yy / 0.06, 0.0, 1.0) * np.clip((1.0 - yy) / 0.06, 0.0, 1.0)
    save_additive_gray(combined * vmask, "cyclops_prison_bars.png")


if __name__ == "__main__":
    gen_magic_outer()
    gen_magic_inner()
    gen_prison_bars()
    print("ALL CYCLOPS WARDEN VFX TEXTURES GENERATED!")

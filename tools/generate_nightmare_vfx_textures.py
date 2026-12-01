#!/usr/bin/env python3
"""
Generates 6 pure white-on-black additive VFX textures for Boss Nightmare Knight v4:
- Pure grayscale RGB=I, A=I on black (0,0,0,0) so GL_ONE/GL_ONE additive blending
  renders razor-sharp crimson-black / demonic ruby-gold magic circles, thin slash trails,
  falling light greatswords, soul-grasp chains, and shadow silhouettes with ZERO muddy smoke.
Outputs to: src/main/resources/assets/abyssalrpg/textures/vfx/nightmare_*.png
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
    """512x512 Fairy Tail Demonic Crimson Outer Magic Circle: crisp Gothic rings, 8-point Eclipse star, 16 sword runes."""
    S = 512
    cx = cy = S * 0.5
    img = Image.new("L", (S, S), 0)
    draw = ImageDraw.Draw(img)

    # Sharp concentric gothic borders
    for r, w, val in [(240, 6, 255), (225, 3, 215), (194, 4, 245), (182, 2, 185), (132, 3, 200)]:
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), outline=val, width=w)

    # 8-point Nightmare Eclipse Star (2 interlaced rotated squares)
    for sq in range(2):
        pts = []
        for k in range(4):
            a = math.radians(sq * 45.0 + k * 90.0 - 90.0)
            pts.append((cx + math.cos(a) * 192.0, cy + math.sin(a) * 192.0))
        draw.polygon(pts, outline=250, width=4)

    # 16 gothic blade runes between r=196 and r=223
    for i in range(16):
        a = math.radians(i * 22.5)
        ca, sa = math.cos(a), math.sin(a)
        tx, ty = -sa, ca
        r0, r1 = 197.0, 222.0
        rm = 0.5 * (r0 + r1)
        p_in = (cx + ca * r0, cy + sa * r0)
        p_out = (cx + ca * r1, cy + sa * r1)
        p_l = (cx + ca * rm - tx * 7.5, cy + sa * rm - ty * 7.5)
        p_r = (cx + ca * rm + tx * 7.5, cy + sa * rm + ty * 7.5)
        if i % 2 == 0:
            # Tiny greatsword cross glyph
            draw.line([p_in, p_out], fill=250, width=3)
            draw.line([p_l, p_r], fill=235, width=2)
        else:
            # Diamond fang rune
            draw.polygon([p_in, p_l, p_out, p_r], outline=225, width=2)

    # 8 vertex seals on the 8-point star tips
    for k in range(8):
        a = math.radians(k * 45.0 - 90.0)
        vx, vy = cx + math.cos(a) * 192.0, cy + math.sin(a) * 192.0
        draw.ellipse((vx - 10, vy - 10, vx + 10, vy + 10), outline=255, width=3)
        draw.ellipse((vx - 3, vy - 3, vx + 3, vy + 3), fill=255)

    # 32 fine crown notches on outer rim
    for i in range(32):
        a = math.radians(i * 11.25)
        r0 = 226.0
        r1 = 238.0 if (i % 2 == 0) else 232.0
        draw.line(
            [(cx + math.cos(a) * r0, cy + math.sin(a) * r0),
             (cx + math.cos(a) * r1, cy + math.sin(a) * r1)],
            fill=210, width=2,
        )

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=4.2)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.50, 0.0, 1.0)
    yy, xx = np.mgrid[0:S, 0:S]
    rr = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (S * 0.5)
    mask = np.clip((0.99 - rr) / 0.04, 0.0, 1.0)
    save_additive_gray(combined * mask, "nightmare_magic_outer.png")


def gen_magic_inner() -> None:
    """512x512 Fairy Tail Inner Fallen Knight Crest: eclipsed crescent moon, crossed greatswords, blood hex."""
    S = 512
    cx = cy = S * 0.5
    img = Image.new("L", (S, S), 0)
    draw = ImageDraw.Draw(img)

    for r, w, val in [(214, 5, 255), (170, 3, 210), (112, 4, 245), (54, 3, 230)]:
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), outline=val, width=w)

    # 6-point abyssal seal
    for tri in range(2):
        pts = []
        for k in range(3):
            a = math.radians(tri * 60.0 + k * 120.0 - 90.0)
            pts.append((cx + math.cos(a) * 206.0, cy + math.sin(a) * 206.0))
        draw.polygon(pts, outline=240, width=3)

    # Crossed Knight Greatsword beams through center (4 diagonal blades)
    for deg in [45.0, 135.0, -45.0, -135.0]:
        a = math.radians(deg)
        ca, sa = math.cos(a), math.sin(a)
        tx, ty = -sa, ca
        p0 = (cx + ca * 32.0, cy + sa * 32.0)
        p1 = (cx + ca * 165.0, cy + sa * 165.0)
        pl = (cx + ca * 64.0 - tx * 14.0, cy + sa * 64.0 - ty * 14.0)
        pr = (cx + ca * 64.0 + tx * 14.0, cy + sa * 64.0 + ty * 14.0)
        draw.line([p0, p1], fill=255, width=4)
        draw.line([pl, pr], fill=240, width=3)

    # Inner eclipse crescent ring + bright blood-heart core
    draw.ellipse((cx - 32, cy - 32, cx + 32, cy + 32), outline=255, width=4)
    draw.ellipse((cx - 12, cy - 12, cx + 12, cy + 12), fill=255)

    # 12 fine radial needles
    for k in range(12):
        a = math.radians(k * 30.0)
        r0 = 58.0
        r1 = 108.0 if (k % 2 == 0) else 86.0
        draw.line(
            [(cx + math.cos(a) * r0, cy + math.sin(a) * r0),
             (cx + math.cos(a) * r1, cy + math.sin(a) * r1)],
            fill=210, width=2,
        )

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=3.8)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.48, 0.0, 1.0)
    yy, xx = np.mgrid[0:S, 0:S]
    rr = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (S * 0.5)
    mask = np.clip((0.99 - rr) / 0.04, 0.0, 1.0)
    save_additive_gray(combined * mask, "nightmare_magic_inner.png")


def gen_slash_ribbon() -> None:
    """256x256 ultra-sharp thin greatsword slash trail: razor edge at V=0.82, crisp dark-edged taper, 0 smoke."""
    H, W = 256, 256
    v, u = np.mgrid[0:H, 0:W].astype(np.float32)
    u /= W  # along arc 0..1
    v /= H  # radial thickness 0..1 (0 = inner fade, 1 = outer cutting edge)

    # Smooth taper at arc start and sharp spear tip at arc end
    u_env = np.power(np.sin(np.clip(u, 0.0, 1.0) * math.pi), 0.55)
    # Sharp leading cutting edge concentrated near v = 0.80..0.92 with thin trailing streak
    edge_core = np.exp(-((v - 0.84) / 0.075) ** 2)
    mid_sheen = 0.52 * np.exp(-((v - 0.64) / 0.16) ** 2) * (0.75 + 0.25 * np.sin(u * math.pi * 6.0))
    inner_wisp = 0.26 * np.exp(-((v - 0.36) / 0.14) ** 2) * np.power(u, 0.6)
    # Razor micro-filaments along U
    streaks = 0.82 + 0.18 * np.sin(v * 38.0 + u * 10.0)
    val = (edge_core * 1.15 + mid_sheen + inner_wisp) * u_env * streaks
    # Clean zero border
    v_mask = np.clip(v / 0.08, 0.0, 1.0) * np.clip((1.0 - v) / 0.06, 0.0, 1.0)
    save_additive_gray(np.clip(val * v_mask, 0.0, 1.0), "nightmare_slash_ribbon.png")


def gen_light_greatsword() -> None:
    """256x512 glowing demonic greatsword silhouette for Sword Rain of Tartarus & Eclipse energy blade."""
    W, H = 256, 512
    img = Image.new("L", (W, H), 0)
    draw = ImageDraw.Draw(img)
    cx = W * 0.5

    # Pommel & grip (top: y = 18..112)
    draw.polygon([(cx, 14), (cx - 14, 34), (cx, 54), (cx + 14, 34)], fill=235)
    draw.rectangle((cx - 6, 48, cx + 6, 118), fill=215)

    # Demonic horned crossguard (y = 112..148)
    draw.polygon([
        (cx - 72, 108), (cx - 42, 134), (cx - 18, 142),
        (cx + 18, 142), (cx + 42, 134), (cx + 72, 108),
        (cx + 52, 144), (cx + 16, 152), (cx - 16, 152), (cx - 52, 144)
    ], fill=255)

    # Colossal broad tapered blade (y = 148..496) with glowing central blood-ridge
    draw.polygon([
        (cx - 24, 148), (cx + 24, 148),
        (cx + 19, 398), (cx, 498), (cx - 19, 398)
    ], fill=205)
    # Bright cutting edges & inner fuller core
    draw.line([(cx - 23, 150), (cx - 18, 398), (cx, 496)], fill=255, width=4)
    draw.line([(cx + 23, 150), (cx + 18, 398), (cx, 496)], fill=255, width=4)
    draw.polygon([
        (cx - 6, 156), (cx + 6, 156),
        (cx + 4, 412), (cx, 484), (cx - 4, 412)
    ], fill=255)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=6.0)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.55, 0.0, 1.0)
    save_additive_gray(combined, "nightmare_light_sword.png")


def gen_soul_chain() -> None:
    """256x256 seamless crimson soul-chain & energy-drill ribbon texture (tiles cleanly along V)."""
    H, W = 256, 256
    img = Image.new("L", (W, H), 0)
    draw = ImageDraw.Draw(img)
    cx = W * 0.5

    # 4 interlocking angular demonic chain links tiling seamlessly across H=256
    for k in range(-1, 5):
        y0 = k * 64 + 4
        y1 = y0 + 54
        if k % 2 == 0:
            # Wide diamond/oval link
            draw.rounded_rectangle((cx - 44, y0, cx + 44, y1), radius=20, outline=255, width=10)
            draw.rounded_rectangle((cx - 32, y0 + 10, cx + 32, y1 - 10), radius=12, outline=190, width=3)
        else:
            # Edge-on bright spine link
            draw.rounded_rectangle((cx - 14, y0 - 6, cx + 14, y1 + 6), radius=10, fill=245)
            draw.line([(cx, y0 - 8), (cx, y1 + 8)], fill=255, width=4)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=5.0)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.52, 0.0, 1.0)
    save_additive_gray(combined, "nightmare_soul_chain.png")


def gen_shadow_silhouette() -> None:
    """256x256 spectral winged Fallen Knight silhouette for Shadow-Wing Counter afterimage."""
    S = 256
    img = Image.new("L", (S, S), 0)
    draw = ImageDraw.Draw(img)
    cx = S * 0.5

    # Swept bat wings silhouette
    draw.polygon([
        (cx - 10, 96), (cx - 64, 34), (cx - 116, 62), (cx - 94, 108),
        (cx - 72, 138), (cx - 48, 126), (cx - 24, 148)
    ], fill=165, outline=255)
    draw.polygon([
        (cx + 10, 96), (cx + 64, 34), (cx + 116, 62), (cx + 94, 108),
        (cx + 72, 138), (cx + 48, 126), (cx + 24, 148)
    ], fill=165, outline=255)

    # Horned helm + armored shoulders + cloaked torso
    draw.polygon([(cx - 14, 52), (cx - 34, 28), (cx - 20, 62)], fill=250)
    draw.polygon([(cx + 14, 52), (cx + 34, 28), (cx + 20, 62)], fill=250)
    draw.ellipse((cx - 16, 48, cx + 16, 82), fill=220)
    draw.polygon([(cx - 38, 86), (cx + 38, 86), (cx + 28, 152), (cx + 46, 240), (cx - 46, 240), (cx - 28, 152)], fill=180)
    # Glowing crimson chest core & eyes
    draw.ellipse((cx - 9, 106, cx + 9, 124), fill=255)
    draw.ellipse((cx - 9, 61, cx - 3, 66), fill=255)
    draw.ellipse((cx + 3, 61, cx + 9, 66), fill=255)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=4.5)), dtype=np.float32) / 255.0
    combined = np.clip(base * 0.85 + glow * 0.65, 0.0, 1.0)
    save_additive_gray(combined, "nightmare_shadow_afterimage.png")


if __name__ == "__main__":
    gen_magic_outer()
    gen_magic_inner()
    gen_slash_ribbon()
    gen_light_greatsword()
    gen_soul_chain()
    gen_shadow_silhouette()
    print("ALL NIGHTMARE VFX TEXTURES GENERATED!")

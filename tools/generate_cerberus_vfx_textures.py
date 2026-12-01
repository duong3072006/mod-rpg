#!/usr/bin/env python3
"""
Generates 6 pure white-on-black additive VFX textures for Boss Cerberus v5:
- Pure grayscale RGB=I, A=I on black (0,0,0,0) so GL_ONE/GL_ONE additive blending
  produces razor-sharp glowing lava orange-red / molten gold effects with ZERO black boxes or muddy tinting.
Outputs to: src/main/resources/assets/abyssalrpg/textures/vfx/cerberus_*.png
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
    """512x512 Fairy Tail Hellfire Outer Magic Ring: sharp concentric rings, 12 runes, 6-point Tartarus star."""
    S = 512
    cx = cy = S * 0.5
    img = Image.new("L", (S, S), 0)
    draw = ImageDraw.Draw(img)

    # Outer double ring with crisp glow border
    for r, w, val in [(238, 6, 255), (222, 3, 210), (192, 4, 240), (180, 2, 180), (138, 3, 200)]:
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), outline=val, width=w)

    # 6-point Hellfire Hexagram (2 interlaced equilateral triangles)
    for tri in range(2):
        pts = []
        for k in range(3):
            a = math.radians(tri * 60.0 + k * 120.0 - 90.0)
            pts.append((cx + math.cos(a) * 190.0, cy + math.sin(a) * 190.0))
        draw.polygon(pts, outline=250, width=4)

    # 12 sharp angular Tartarus rune glyphs between r=192 and r=222
    for i in range(12):
        a = math.radians(i * 30.0)
        ca, sa = math.cos(a), math.sin(a)
        tx, ty = -sa, ca
        r0, r1 = 196.0, 219.0
        rm = 0.5 * (r0 + r1)
        # Main spoke or chevron glyph
        p_in = (cx + ca * r0, cy + sa * r0)
        p_out = (cx + ca * r1, cy + sa * r1)
        p_l = (cx + ca * rm - tx * 9.0, cy + sa * rm - ty * 9.0)
        p_r = (cx + ca * rm + tx * 9.0, cy + sa * rm + ty * 9.0)
        if i % 2 == 0:
            draw.line([p_in, p_out], fill=245, width=3)
            draw.line([p_l, p_out, p_r], fill=230, width=3)
        else:
            draw.polygon([p_in, p_l, p_out, p_r], outline=235, width=2)

    # 24 fine outer tick spikes along rim
    for i in range(24):
        a = math.radians(i * 15.0 + 7.5)
        r0 = 224.0
        r1 = 236.0 if (i % 2 == 0) else 231.0
        draw.line(
            [(cx + math.cos(a) * r0, cy + math.sin(a) * r0),
             (cx + math.cos(a) * r1, cy + math.sin(a) * r1)],
            fill=210, width=2,
        )

    # 6 vertex circles on hexagram tips
    for k in range(6):
        a = math.radians(k * 60.0 - 90.0)
        vx, vy = cx + math.cos(a) * 190.0, cy + math.sin(a) * 190.0
        draw.ellipse((vx - 11, vy - 11, vx + 11, vy + 11), outline=255, width=3)
        draw.ellipse((vx - 4, vy - 4, vx + 4, vy + 4), fill=255)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=4.5)), dtype=np.float32) / 255.0
    combined = np.clip(base * 1.0 + glow * 0.55, 0.0, 1.0)
    # Soft circular mask to prevent any corner bleed
    yy, xx = np.mgrid[0:S, 0:S]
    rr = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (S * 0.5)
    mask = np.clip((0.99 - rr) / 0.04, 0.0, 1.0)
    save_additive_gray(combined * mask, "cerberus_magic_outer.png")


def gen_magic_inner() -> None:
    """512x512 Fairy Tail Inner Tri-Head Seal: sharp inverted triangle, 3 head rings, radial sigils."""
    S = 512
    cx = cy = S * 0.5
    img = Image.new("L", (S, S), 0)
    draw = ImageDraw.Draw(img)

    for r, w, val in [(216, 5, 255), (168, 3, 210), (108, 4, 240), (48, 3, 230)]:
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), outline=val, width=w)

    # 3-headed Cerberus Triangle + inverted smaller triangle
    pts1 = []
    pts2 = []
    for k in range(3):
        a1 = math.radians(k * 120.0 - 90.0)
        a2 = math.radians(k * 120.0 + 90.0)
        pts1.append((cx + math.cos(a1) * 212.0, cy + math.sin(a1) * 212.0))
        pts2.append((cx + math.cos(a2) * 145.0, cy + math.sin(a2) * 145.0))
    draw.polygon(pts1, outline=255, width=5)
    draw.polygon(pts2, outline=220, width=3)

    # 3 sub-circles at the 3 triangle vertices (representing the 3 heads!)
    for vx, vy in pts1:
        draw.ellipse((vx - 26, vy - 26, vx + 26, vy + 26), outline=250, width=3)
        draw.ellipse((vx - 12, vy - 12, vx + 12, vy + 12), outline=210, width=2)

    # 12 radial flame blades inside inner circle
    for k in range(12):
        a = math.radians(k * 30.0)
        r0 = 52.0
        r1 = 104.0 if (k % 2 == 0) else 84.0
        draw.line(
            [(cx + math.cos(a) * r0, cy + math.sin(a) * r0),
             (cx + math.cos(a) * r1, cy + math.sin(a) * r1)],
            fill=220, width=3 if (k % 2 == 0) else 2,
        )

    # Core star burst
    draw.ellipse((cx - 14, cy - 14, cx + 14, cy + 14), fill=255)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=4.0)), dtype=np.float32) / 255.0
    combined = np.clip(base + glow * 0.50, 0.0, 1.0)
    yy, xx = np.mgrid[0:S, 0:S]
    rr = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (S * 0.5)
    mask = np.clip((0.99 - rr) / 0.04, 0.0, 1.0)
    save_additive_gray(combined * mask, "cerberus_magic_inner.png")


def gen_flame_stream() -> None:
    """256x256 seamless tiling sharp hellfire streak filaments along V (scrolling beam texture)."""
    H, W = 256, 256
    v, u = np.mgrid[0:H, 0:W].astype(np.float32)
    u /= W
    v /= H

    # Seamless periodic streaks along V with sharp high-energy ribs
    field = np.zeros((H, W), dtype=np.float32)
    rng = np.random.default_rng(777)
    for _ in range(22):
        u0 = rng.uniform(0.0, 1.0)
        v0 = rng.uniform(0.0, 1.0)
        freq_v = rng.choice([1.0, 2.0, 3.0])
        amp_u = rng.uniform(0.015, 0.045)
        width = rng.uniform(0.014, 0.036)
        # Wrapped u-distance to sinuous stream line
        u_line = (u0 + amp_u * np.sin(2.0 * math.pi * (v * freq_v + v0))) % 1.0
        du = np.abs(u - u_line)
        du = np.minimum(du, 1.0 - du)
        streak = np.exp(-((du / width) ** 2))
        pulse = 0.55 + 0.45 * np.sin(2.0 * math.pi * (v * freq_v + rng.uniform(0, 1)))
        field += streak * pulse * rng.uniform(0.28, 0.52)

    # Add crisp longitudinal plasma veins
    veins = 0.22 * (0.5 + 0.5 * np.cos(2.0 * math.pi * (u * 6.0 + 0.25 * np.sin(2.0 * math.pi * v * 2.0)))) ** 3
    arr = np.clip(field * 0.85 + veins + 0.14, 0.0, 1.0)
    save_additive_gray(arr, "cerberus_flame_stream.png")


def gen_vortex_swirl() -> None:
    """256x256 seamless diagonal hellfire vortex ribbons (Infernal Maelstrom Spin)."""
    H, W = 256, 256
    v, u = np.mgrid[0:H, 0:W].astype(np.float32)
    u /= W
    v /= H

    # Diagonal bands (3 wraps around circumference per height)
    phase1 = (u * 3.0 + v * 2.0) % 1.0
    phase2 = (u * 5.0 + v * 3.0 + 0.35) % 1.0
    band1 = np.exp(-(((phase1 - 0.5) / 0.14) ** 2))
    band2 = np.exp(-(((phase2 - 0.5) / 0.10) ** 2)) * 0.72
    wisp = 0.25 * (0.5 + 0.5 * np.sin(2.0 * math.pi * (u * 8.0 + v * 4.0))) ** 2

    # Smooth vertical fade at very top & bottom of funnel
    edge_v = np.maximum(0.0, np.sin(v * math.pi)) ** 0.65
    arr = np.clip((band1 + band2 + wisp) * edge_v, 0.0, 1.0)
    save_additive_gray(arr, "cerberus_vortex_swirl.png")


def gen_claw_slash() -> None:
    """256x256 ultra-sharp crescent claw/blade slash arc (U = arc length 0..1, V = inner..outer radius 0..1)."""
    H, W = 256, 256
    v, u = np.mgrid[0:H, 0:W].astype(np.float32)
    u /= W
    v /= H

    # Sharp tapered arc lengthwise (points to razor tips at u=0 and u=1)
    len_env = np.maximum(0.0, np.sin(u * math.pi)) ** 0.70
    # Razor bright leading outer edge at v ~ 0.78, sleek trailing fade toward v=0.05
    ridge = np.exp(-(((v - 0.78) / 0.11) ** 2))
    trail = np.exp(-(((v - 0.52) / 0.26) ** 2)) * 0.52 * (v > 0.08)
    edge_cut = np.clip((1.0 - v) / 0.12, 0.0, 1.0) * np.clip(v / 0.10, 0.0, 1.0)
    # Subtle lengthwise energy striations
    striations = 0.85 + 0.15 * np.sin(u * math.pi * 6.0 + v * 12.0)
    arr = np.clip((ridge * 1.15 + trail) * len_env * edge_cut * striations, 0.0, 1.0)
    save_additive_gray(arr, "cerberus_claw_slash.png")


def gen_chain_link() -> None:
    """256x128 seamless horizontal energy chain links (Chains of Hades)."""
    H, W = 128, 256
    img = Image.new("L", (W, H), 0)
    draw = ImageDraw.Draw(img)

    # 2 full chain links tiling seamlessly across W=256
    for cx in [0, 128, 256]:
        # Outer glowing oval link
        draw.rounded_rectangle((cx - 56, 22, cx + 56, H - 22), radius=38, outline=255, width=10)
        draw.rounded_rectangle((cx - 48, 30, cx + 48, H - 30), radius=30, outline=160, width=4)
    # Interlocking center bridge bars
    for cx in [64, 192]:
        draw.rounded_rectangle((cx - 42, 48, cx + 42, H - 48), radius=14, fill=255)
        draw.line([(cx - 46, H // 2), (cx + 46, H // 2)], fill=255, width=8)

    base = np.asarray(img, dtype=np.float32) / 255.0
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(radius=4.5)), dtype=np.float32) / 255.0
    # Fade softly at top/bottom V borders so ribbon edges never hard-clip
    yy = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    edge_v = np.clip(np.minimum(yy, 1.0 - yy) / 0.10, 0.0, 1.0)
    arr = np.clip((base + glow * 0.55) * edge_v, 0.0, 1.0)
    save_additive_gray(arr, "cerberus_chain_link.png")


if __name__ == "__main__":
    gen_magic_outer()
    gen_magic_inner()
    gen_flame_stream()
    gen_vortex_swirl()
    gen_claw_slash()
    gen_chain_link()
    print("ALL_CERBERUS_VFX_TEXTURES_OK")

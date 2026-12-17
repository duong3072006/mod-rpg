#!/usr/bin/env python3
"""
vanilla_pbr_tex.py — 2X Nearest-Neighbor Pixel-Art PBR Shading & UV Utility for 3D Weapons
Provides:
  1. Reusable Python shading helpers (paint_metal_rect, paint_marble_rect, paint_leather_rect,
     paint_glow_orb) for procedural crisp 2X Minecraft weapon textures with zero blur.
  2. CLI tools:
     - uv-guide --geo weapon.geo.json --out weapon_uv_guide.png [--scale 2]
     - stats    --tex weapon.png [--glow weapon_glowmask.png]
"""

import argparse
import hashlib
import json
import math
import numpy as np
from PIL import Image, ImageDraw


def hex_to_rgb(hex_str):
    s = hex_str.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def clamp_rgb(r, g, b):
    return (max(0, min(255, int(round(r)))), max(0, min(255, int(round(g)))), max(0, min(255, int(round(b)))))


def paint_metal_rect(img, x, y, w, h, base_hex, dark_hex, highlight_hex, bevel_ridge=True, seed=42):
    """Paint a crisp nearest-neighbor forged metal face with beveled specular edge & central ridge."""
    rng = np.random.default_rng(seed)
    base = np.array(hex_to_rgb(base_hex), dtype=np.float32)
    dark = np.array(hex_to_rgb(dark_hex), dtype=np.float32)
    hi = np.array(hex_to_rgb(highlight_hex), dtype=np.float32)
    px = img.load()

    for dy in range(h):
        ty = dy / max(h - 1, 1)
        for dx in range(w):
            tx = dx / max(w - 1, 1)
            # Anisotropic vertical sheen + subtle steel micro-grain
            grain = rng.uniform(-7.0, 7.0)
            if bevel_ridge and w >= 4:
                dist_center = abs(tx - 0.5) * 2.0
                if dx == 0 or dx == w - 1:
                    col = hi * 0.92 + grain
                elif dx == w // 2:
                    col = hi * 1.0 + grain * 0.5
                elif dx < w // 2:
                    col = base * (1.05 - 0.12 * dist_center) + grain
                else:
                    col = (base * 0.72 + dark * 0.28) * (1.0 - 0.10 * dist_center) + grain
            else:
                col = base * (1.0 - 0.22 * ty) + dark * (0.22 * ty) + grain
            px[x + dx, y + dy] = (*clamp_rgb(col[0], col[1], col[2]), 255)


def paint_marble_rect(img, x, y, w, h, top_hex, bot_hex, vein_hex, seed=7):
    """Paint a crisp 2X cracked-marble / stone blade gradient with delicate 1px veins."""
    rng = np.random.default_rng(seed)
    c_top = np.array(hex_to_rgb(top_hex), dtype=np.float32)
    c_bot = np.array(hex_to_rgb(bot_hex), dtype=np.float32)
    c_vein = np.array(hex_to_rgb(vein_hex), dtype=np.float32)
    px = img.load()

    for dy in range(h):
        t = dy / max(h - 1, 1)
        grad = c_top * (1.0 - t) + c_bot * t
        for dx in range(w):
            grain = rng.uniform(-6.0, 6.0)
            ridge_bias = 1.07 if (w >= 4 and dx < w // 2) else 0.93
            # Delicate diagonal mineral vein
            v_wave = math.sin((dx * 0.55 + dy * 0.22) + math.sin(dy * 0.17) * 1.6)
            if abs(v_wave) > 0.965:
                col = grad * 0.55 + c_vein * 0.45
            else:
                col = grad * ridge_bias + grain
            px[x + dx, y + dy] = (*clamp_rgb(col[0], col[1], col[2]), 255)


def paint_leather_rect(img, x, y, w, h, base_hex, seam_hex, seed=13):
    """Paint crisp diagonal wrapped leather grip texture."""
    rng = np.random.default_rng(seed)
    base = np.array(hex_to_rgb(base_hex), dtype=np.float32)
    seam = np.array(hex_to_rgb(seam_hex), dtype=np.float32)
    px = img.load()

    for dy in range(h):
        for dx in range(w):
            grain = rng.uniform(-5.0, 5.0)
            if (dx + dy) % 4 == 0:
                col = seam + grain * 0.5
            else:
                col = base + grain
            px[x + dx, y + dy] = (*clamp_rgb(col[0], col[1], col[2]), 255)


def paint_glow_orb(base_img, glow_img, x, y, size, rim_hex, core_hex, hot_hex):
    """Paint a glowing gem/core onto both base texture and emissive glowmask."""
    c_rim = np.array(hex_to_rgb(rim_hex), dtype=np.float32)
    c_core = np.array(hex_to_rgb(core_hex), dtype=np.float32)
    c_hot = np.array(hex_to_rgb(hot_hex), dtype=np.float32)
    bpx = base_img.load()
    gpx = glow_img.load()
    half = (size - 1) * 0.5

    for dy in range(size):
        for dx in range(size):
            r = math.hypot((dx - half) / max(half, 1e-5), (dy - half) / max(half, 1e-5))
            if r <= 1.05:
                if r < 0.35:
                    col = c_hot
                elif r < 0.75:
                    col = c_core
                else:
                    col = c_rim
                rgba = (*clamp_rgb(col[0], col[1], col[2]), 255)
                bpx[x + dx, y + dy] = rgba
                gpx[x + dx, y + dy] = rgba


def _bone_color(name):
    h = hashlib.md5(name.encode("utf-8")).digest()
    return (75 + h[0] % 155, 75 + h[1] % 155, 75 + h[2] % 155, 225)


def cmd_uv_guide(geo_path, out_path, scale):
    with open(geo_path, "r", encoding="utf-8") as f:
        data = json.load(f)
    geo = data["minecraft:geometry"][0]
    desc = geo.get("description", {})
    tw = int(desc.get("texture_width", 64)) * scale
    th = int(desc.get("texture_height", 64)) * scale

    img = Image.new("RGBA", (tw, th), (20, 22, 28, 255))
    draw = ImageDraw.Draw(img)

    for b in geo.get("bones", []):
        col = _bone_color(b["name"])
        for c in b.get("cubes", []):
            sx, sy, sz = c.get("size", [0, 0, 0])
            uv = c.get("uv", [0, 0])
            if isinstance(uv, list) and len(uv) == 2:
                u, v = int(uv[0]) * scale, int(uv[1]) * scale
                wi = int(round(sx)) * scale
                hi = int(round(sy)) * scale
                di = int(round(sz)) * scale
                rects = [
                    (u + di, v, wi, di),
                    (u + di + wi, v, wi, di),
                    (u, v + di, di, hi),
                    (u + di, v + di, wi, hi),
                    (u + di + wi, v + di, di, hi),
                    (u + di + wi + di, v + di, wi, hi),
                ]
                for rx, ry, rw, rh in rects:
                    if rw > 0 and rh > 0:
                        draw.rectangle([rx, ry, rx + rw - 1, ry + rh - 1], fill=col, outline=(255, 255, 255, 190))
            elif isinstance(uv, dict):
                for fd in uv.values():
                    fu, fv = fd.get("uv", [0, 0])
                    fw, fh = fd.get("uv_size", [0, 0])
                    x0 = int(min(fu, fu + fw) * scale)
                    y0 = int(min(fv, fv + fh) * scale)
                    x1 = int(max(fu, fu + fw) * scale) - 1
                    y1 = int(max(fv, fv + fh) * scale) - 1
                    if x1 >= x0 and y1 >= y0:
                        draw.rectangle([x0, y0, x1, y1], fill=col, outline=(255, 255, 255, 190))

    img.save(out_path)
    print(f"Saved UV layout guide ({tw}x{th}, scale={scale}x): {out_path}")


def cmd_stats(tex_path, glow_path):
    img = Image.open(tex_path).convert("RGBA")
    arr = np.array(img)
    opaque = arr[:, :, 3] > 0
    rgb_opaque = arr[opaque, :3]
    uniq = len(np.unique(rgb_opaque.reshape(-1, 3), axis=0)) if len(rgb_opaque) else 0
    print(f"Base texture: {img.size[0]}x{img.size[1]}, opaque_px={int(opaque.sum())}, unique_colors={uniq}")

    if glow_path:
        g = Image.open(glow_path).convert("RGBA")
        ga = np.array(g)[:, :, 3] > 10
        print(f"Glowmask    : {g.size[0]}x{g.size[1]}, emissive_px={int(ga.sum())} ({ga.mean()*100:.2f}% canvas)")


def main():
    p = argparse.ArgumentParser(description="2X Pixel-Art PBR Texture & UV Helper for 3D Weapons")
    sub = p.add_subparsers(dest="cmd", required=True)
    p1 = sub.add_parser("uv-guide")
    p1.add_argument("--geo", required=True)
    p1.add_argument("--out", required=True)
    p1.add_argument("--scale", type=int, default=1)
    p2 = sub.add_parser("stats")
    p2.add_argument("--tex", required=True)
    p2.add_argument("--glow")
    args = p.parse_args()

    if args.cmd == "uv-guide":
        cmd_uv_guide(args.geo, args.out, args.scale)
    elif args.cmd == "stats":
        cmd_stats(args.tex, args.glow)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""
Sinh bộ 6 texture VFX nền đen thuần túy (Pure Grayscale-on-Black, RGB=I, A=I)
dành riêng cho chế độ hòa trộn cộng sáng (`RenderStateShard.ADDITIVE_TRANSPARENCY`)
của Boss Leviathan — Abyssal Deep-Sea Titan:
  1. leviathan_magic_outer.png   (512x512) — Vòng phép 2D Fairy Tail ngoài (vòng đôi, sóng biển, rune cổ)
  2. leviathan_magic_inner.png   (512x512) — Vòng phép 2D Fairy Tail trong (ngôi sao 8 cánh + lục giác đinh ba)
  3. leviathan_hydro_stream.png  (512x512) — Luồng thủy nhiệt cuộn UV liền mạch (seamless tileable)
  4. leviathan_vortex_swirl.png  (512x512) — Dòng xoáy cuộn UV chéo cho phễu Maelstrom 24 cạnh
  5. leviathan_slash_crescent.png(512x128) — Lưỡi chém & sóng trăng khuyết sắc nét không viền hộp
  6. leviathan_ring_soft.png     (256x256) — Vòng sáng mảnh cho sóng âm & nhẫn áp suất

Chạy: python tools/generate_leviathan_vfx_textures.py
"""

import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
VFX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "textures" / "vfx"


def save_additive_gray(arr_01: np.ndarray, path: Path) -> None:
    """Lưu ảnh grayscale-on-black chuẩn ADDITIVE_TRANSPARENCY: nền RGB=0, A=0 biến mất 100%."""
    val = np.clip(arr_01, 0.0, 1.0)
    u8 = (val * 255.0 + 0.5).astype(np.uint8)
    rgba = np.stack([u8, u8, u8, u8], axis=-1)
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(rgba, "RGBA").save(path)
    print(f"VFX_TEX_OK: {path.name:30s} {u8.shape[1]}x{u8.shape[0]} corner={rgba[0,0].tolist()}")


def gen_magic_outer(size: int = 512) -> np.ndarray:
    img = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(img)
    cx = cy = size / 2.0
    R = size * 0.46

    # 3 vòng tròn đồng tâm sắc nét kiểu Fairy Tail
    for rad_f, width in [(1.00, 6), (0.93, 3), (0.76, 5), (0.71, 2)]:
        r = R * rad_f
        d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=240, width=width)

    # 24 vạch chia rune + ký tự hình học quanh vành đai ngoài (0.77 -> 0.92)
    r_mid = R * 0.845
    r_in = R * 0.77
    r_out = R * 0.92
    for i in range(24):
        ang = (i / 24.0) * math.tau
        ca, sa = math.cos(ang), math.sin(ang)
        d.line([cx + ca * r_in, cy + sa * r_in, cx + ca * r_out, cy + sa * r_out], fill=215, width=3 if i % 3 == 0 else 2)
        # Họa tiết tam giác / sóng đinh ba xen kẽ
        a2 = ang + (math.tau / 48.0)
        px = cx + math.cos(a2) * r_mid
        py = cy + math.sin(a2) * r_mid
        if i % 2 == 0:
            rr = R * 0.040
            d.ellipse([px - rr, py - rr, px + rr, py + rr], outline=245, width=2)
        else:
            tx = -math.sin(a2) * (R * 0.036)
            ty = math.cos(a2) * (R * 0.036)
            nx = math.cos(a2) * (R * 0.044)
            ny = math.sin(a2) * (R * 0.044)
            d.polygon([(px + nx, py + ny), (px - nx * 0.6 + tx, py - ny * 0.6 + ty),
                       (px - nx * 0.6 - tx, py - ny * 0.6 - ty)], outline=245, width=2)

    # 8 vòng tròn nhỏ giao điểm ngôi sao ngoài
    for i in range(8):
        ang = (i / 8.0) * math.tau
        px = cx + math.cos(ang) * (R * 0.735)
        py = cy + math.sin(ang) * (R * 0.735)
        rr = R * 0.065
        d.ellipse([px - rr, py - rr, px + rr, py + rr], outline=255, width=3)

    # Thêm hào quang mượt quanh nét vẽ (zero background)
    glow = img.filter(ImageFilter.GaussianBlur(radius=4.5))
    core = np.array(img, dtype=np.float32) / 255.0
    halo = np.array(glow, dtype=np.float32) / 255.0
    out = np.clip(core + halo * 0.65, 0.0, 1.0)
    # Tắt hoàn toàn rìa ngoài R*1.06 để 4 góc tuyệt đối bằng 0
    yy, xx = np.mgrid[0:size, 0:size]
    dist = np.hypot(xx - cx, yy - cy) / (size * 0.5)
    mask = np.clip((0.98 - dist) / 0.06, 0.0, 1.0)
    return out * mask


def gen_magic_inner(size: int = 512) -> np.ndarray:
    img = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(img)
    cx = cy = size / 2.0
    R = size * 0.42

    # Vòng trong & tâm
    for rad_f, width in [(0.95, 4), (0.64, 3), (0.34, 4), (0.14, 3)]:
        r = R * rad_f
        d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=235, width=width)

    # Hai hình vuông xoay 45° tạo ngôi sao 8 cánh kiểu Fairy Tail!
    for offset in (0.0, math.pi / 4.0):
        pts = [(cx + math.cos(offset + k * math.pi / 2.0) * (R * 0.94),
                cy + math.sin(offset + k * math.pi / 2.0) * (R * 0.94)) for k in range(4)]
        d.polygon(pts, outline=255, width=4)

    # Hai tam giác ngược nhau (Lục giác ma pháp) bên trong
    for offset in (0.0, math.pi):
        pts = [(cx + math.cos(offset + k * math.tau / 3.0) * (R * 0.64),
                cy + math.sin(offset + k * math.tau / 3.0) * (R * 0.64)) for k in range(3)]
        d.polygon(pts, outline=240, width=3)

    # 8 tia năng lượng tỏa từ lõi
    for i in range(8):
        ang = (i / 8.0) * math.tau
        d.line([cx + math.cos(ang) * (R * 0.14), cy + math.sin(ang) * (R * 0.14),
                cx + math.cos(ang) * (R * 0.94), cy + math.sin(ang) * (R * 0.94)], fill=190, width=2)

    glow = img.filter(ImageFilter.GaussianBlur(radius=4.0))
    core = np.array(img, dtype=np.float32) / 255.0
    halo = np.array(glow, dtype=np.float32) / 255.0
    out = np.clip(core + halo * 0.62, 0.0, 1.0)
    yy, xx = np.mgrid[0:size, 0:size]
    dist = np.hypot(xx - cx, yy - cy) / (size * 0.5)
    mask = np.clip((0.97 - dist) / 0.07, 0.0, 1.0)
    return out * mask


def gen_hydro_stream(size: int = 512) -> np.ndarray:
    """Seamless UV-scrolling boiling hydro-thermal energy streaks (chạy dọc trục V)."""
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    u = (xx / size) * math.tau
    v = (yy / size) * math.tau

    # Sóng dài mảnh tốc độ cao dọc trục V, ghép nhiều tầng hài tuần hoàn 100% (seamless U & V!)
    warp = 0.22 * np.sin(v * 2.0 + u * 1.0) + 0.14 * np.cos(v * 3.0 - u * 2.0)
    s1 = np.abs(np.sin((u + warp) * 4.0 + np.sin(v * 1.0) * 0.6)) ** 3.2
    s2 = np.abs(np.sin((u - warp * 1.3) * 7.0 + np.cos(v * 2.0) * 0.9)) ** 4.0
    s3 = (0.5 + 0.5 * np.sin(v * 4.0 + np.sin(u * 3.0) * 1.6)) * (0.5 + 0.5 * np.cos(u * 5.0 - v * 2.0))
    ribbons = np.clip(s1 * 0.65 + s2 * 0.55 + (s3 ** 1.8) * 0.45, 0.0, 1.0)
    # Giữ nền tối sạch để cộng sáng nổi bật từng dải dòng chảy
    return np.clip((ribbons - 0.12) / 0.88, 0.0, 1.0) ** 1.25


def gen_vortex_swirl(size: int = 512) -> np.ndarray:
    """Seamless diagonal-scrolling helical swirl ribbons cho phễu Maelstrom 24 cạnh."""
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    u = (xx / size) * math.tau
    v = (yy / size) * math.tau

    # Gân xoáy chéo (u*3 + v*2) liền mạch 100%
    diag1 = u * 3.0 + v * 2.0 + 0.35 * np.sin(u * 2.0 - v * 3.0)
    diag2 = u * 5.0 + v * 3.0 + 0.25 * np.cos(u * 4.0 + v * 1.0)
    band1 = (0.5 + 0.5 * np.sin(diag1)) ** 3.5
    band2 = (0.5 + 0.5 * np.sin(diag2 + 1.2)) ** 4.5
    foam = (0.5 + 0.5 * np.sin(u * 8.0 + v * 5.0)) ** 6.0
    out = np.clip(band1 * 0.72 + band2 * 0.52 + foam * 0.38, 0.0, 1.0)
    return np.clip((out - 0.08) / 0.92, 0.0, 1.0) ** 1.2


def gen_slash_crescent(w: int = 512, h: int = 128) -> np.ndarray:
    """Lưỡi chém & sóng trăng khuyết sắc nét: mép ngoài v->1 chói rực, đuôi u=0/1 vuốt nhọn mượt về 0."""
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    u = xx / (w - 1)   # 0..1 dọc cung
    v = yy / (h - 1)   # 0..1 từ trong ra mép ngoài sắc bén

    # Vuốt nhọn 2 đầu lưỡi trăng khuyết (chặn giá trị âm nhỏ do float32 sin(pi))
    taper_u = np.maximum(0.0, np.sin(u * math.pi)) ** 0.75
    # Mép sắc nét tại v ~ 0.86, mờ mượt về 0 ở v=0 và v=1 (0 viền hộp!)
    edge_sharp = np.exp(-((v - 0.84) / 0.11) ** 2)
    trail_body = np.clip(v / 0.84, 0.0, 1.0) ** 2.2 * np.clip((1.0 - v) / 0.16, 0.0, 1.0)
    streak = 0.80 + 0.20 * np.sin(u * math.tau * 5.0 + v * 9.0)
    val = (edge_sharp * 0.95 + trail_body * 0.65 * streak) * taper_u
    # Tắt rìa trên/dưới sạch sẽ
    border_v = np.clip(v / 0.08, 0.0, 1.0) * np.clip((1.0 - v) / 0.06, 0.0, 1.0)
    return np.clip(val * border_v, 0.0, 1.0)


def gen_ring_soft(size: int = 256) -> np.ndarray:
    """Vòng sáng mảnh sắc nét trên nền đen thuần (0 góc trắng)."""
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    c = (size - 1) * 0.5
    r = np.hypot(xx - c, yy - c) / c
    ring_main = np.exp(-((r - 0.82) / 0.045) ** 2)
    ring_inner = np.exp(-((r - 0.68) / 0.025) ** 2) * 0.45
    outer_cut = np.clip((0.98 - r) / 0.06, 0.0, 1.0)
    return np.clip((ring_main + ring_inner) * outer_cut, 0.0, 1.0)


def main():
    save_additive_gray(gen_magic_outer(512), VFX_DIR / "leviathan_magic_outer.png")
    save_additive_gray(gen_magic_inner(512), VFX_DIR / "leviathan_magic_inner.png")
    save_additive_gray(gen_hydro_stream(512), VFX_DIR / "leviathan_hydro_stream.png")
    save_additive_gray(gen_vortex_swirl(512), VFX_DIR / "leviathan_vortex_swirl.png")
    save_additive_gray(gen_slash_crescent(512, 128), VFX_DIR / "leviathan_slash_crescent.png")
    save_additive_gray(gen_ring_soft(256), VFX_DIR / "leviathan_ring_soft.png")


if __name__ == "__main__":
    main()

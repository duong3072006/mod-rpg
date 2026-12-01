#!/usr/bin/env python3
"""
Bộ sinh 1:1 chuẩn mật độ pixel-art Minecraft (`128x128`, ZERO noise)
cho **Nightmare Knight Armor v6 — Sleek Abyssal Dark-Magic Sovereign**:

1. **Bảng màu Đen - Đỏ Huyết nguyên bản (XÓA HOÀN TOÀN viền bạc sáng `#7A7E8A`, đổ bóng khối 3D tự nhiên)**:
   - **Đen Than Sâu (`#141318`)** & **Đỏ Huyết Sẫm (`#4A0B12`)**: dùng làm viền mép ngoài và khe rãnh tối giữa các lớp giáp xếp tầng.
   - **Xám Tím Than tối (`#2B2933`)**: đánh sáng mềm ở phần bề mặt lồi chính giữa từng tấm giáp (giảm ~40% độ sáng so với viền bạc cũ)
     tạo khối 3D mềm mại, huyền bí mà không bị đóng khung cứng nhắc.
   - **Chuyển sắc đỏ thẫm (`#7A121B`) loang nhẹ quanh cổ ngữ phát sáng**: hòa quyện ánh đỏ rực của các đường cổ ngữ (Runes)
     trên **lưng mũ**, **giáp vai** và **cẳng tay** tự nhiên vào nền giáp đen than.
   - **Glowmask phát sáng fullbright (`AutoGlowingGeoLayer`)**:
     + Lõi trái tim **Nightmare Core** trước ngực (`chest_core_heart`) + 2 chốt ruby ngực,
     + **2 viên ngọc đỏ rực ở 2 bên giáp vai** (`PAULDRON_GEM`),
     + **Các đường cổ ngữ (Runes) phát sáng + quầng đỏ thẫm `#7A121B` loang mềm** trên lưng mũ (`HELM_BACK_RUNE`),
       giáp vai (`PAULDRON_TIER2_RUNE`, `PAULDRON_FRONT_RUNE`) và cẳng tay (`VAMBRACE_SHIELD`, `GAUNTLET_TRIMMED`).

2. **Hình khối thanh thoát hơn (~30% mỏng gọn hơn ở các nẹp viền vai, bao tay, mũ & gáy)**:
   - Giữ trọn cấu trúc 3 tầng giáp vai, mũi mũ chữ V, 2 má vát chéo, sống gai lưng mũ, khớp khuỷu (`armorRightForearm`/`armorLeftForearm`),
     tấm chắn cẳng tay, gai khuỷu tay, khiên đầu gối nhọn và ủng vuốt đỏ — nhưng thu gọn ~30% độ dày các thanh nẹp viền
     để tổng thể thanh thoát, nhẹ nhàng và đậm chất ma thuật bóng tối.

Chạy: python tools/generate_nightmare_armor_model.py
"""

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
PREVIEW_DIR = ROOT / "tools" / "nightmare_armor_previews"

TEX_W = 128
TEX_H = 128

REG = {
    # Hàng 0 (y=0..8): Mũ + vật liệu nền 4x4 sạch nét
    "HELM_TOP":             (0,   0,  8,  8),
    "HELM_BACK":            (8,   0,  8,  8),
    "HELM_SIDE":            (16,  0,  8,  8),
    "HELM_BROW":            (24,  0,  8,  4),
    "CHEEK_GUARD":          (24,  4,  4,  4),
    "CROWN_CREST":          (28,  4,  4,  4),

    "STEEL_DARK":           (34,  0,  4,  4),
    "STEEL_MID":            (38,  0,  4,  4),
    "STEEL_BRIGHT":         (42,  0,  4,  4),
    "STEEL_BEVEL":          (46,  0,  4,  4),
    "OBS_DEEP":             (50,  0,  4,  4),
    "HORN_BASE":            (54,  0,  4,  4),
    "HORN_MID":             (58,  0,  4,  4),
    "HORN_TIP":             (62,  0,  4,  4),
    "RUBY_CLASP":           (66,  0,  4,  4),
    "CLAW_BLOOD":           (70,  0,  4,  4),
    "WING_BONE":            (74,  0,  4,  4),
    "WING_JOINT":           (78,  0,  4,  4),
    "RIB_BONE":             (82,  0,  4,  4),
    "ARM_STRAP_RED":        (86,  0,  4,  2),
    "ARM_CAP":              (86,  2,  4,  4),
    "BACK_CLASP":           (92,  0,  6,  6),
    "BELT_BUCKLE":          (98,  0,  4,  4),
    "SPIKE_METAL":          (102, 0,  4,  4),
    "CORE_HEART_OUTER":     (108, 0,  4,  6),
    "CORE_HEART_INNER":     (112, 0,  4,  6),
    "CORE_HEART_GLOW":      (116, 0,  4,  4),
    "RIB_CLAW_SILVER":      (116, 4,  4,  4),
    "EMPTY_TRANS":          (124, 124, 1, 1),

    # Hàng 1 (y=10..22): Ngực, lưng, tay, đai, đùi, gối, ủng nền
    "CHEST_FRONT":          (0,  10,  8, 12),
    "CHEST_BACK":           (8,  10,  8, 12),
    "CHEST_SIDE":           (16, 10,  4, 12),
    "CHEST_CHEVRON":        (20, 10,  6,  6),
    "PAULDRON_TOP":         (26, 10,  6,  6),
    "PAULDRON_OUT":         (32, 10,  6,  6),
    "PAULDRON_FRONT":       (38, 10,  6,  6),
    "ARM_SLEEVE":           (44, 10,  4, 11),
    "GAUNTLET_OUT":         (48, 10,  6,  6),
    "GAUNTLET_FRONT":       (54, 10,  6,  6),
    "WAIST_BELT":           (60, 10, 10,  2),
    "WAIST_RIBS":           (60, 13,  8,  4),
    "THIGH_FRONT":          (70, 10,  4,  8),
    "THIGH_SIDE":           (74, 10,  4,  8),
    "THIGH_BACK":           (78, 10,  4,  8),
    "HIP_TASSET":           (82, 10,  4,  5),
    "KNEE_GUARD":           (86, 10,  4,  4),
    "BOOT_CUFF":            (90, 10,  6,  3),
    "BOOT_FRONT":           (90, 14,  5,  6),
    "BOOT_SIDE_R":          (96, 14,  5,  6),
    "BOOT_SIDE_L":          (102, 14, 5,  6),
    "BOOT_BACK":            (108, 14, 5,  6),
    "BOOT_SOLE":            (114, 14, 5,  5),

    # Hàng 2 (y=32..52): 6 TẤM MÀNG CÁNH DƠI ĐỎ RÁCH (>= 4px padding alpha=0 xung quanh!)
    "WING_MEM_INNER_R":     (4,  32, 10, 16),
    "WING_MEM_MID_R":       (20, 32, 12, 20),
    "WING_MEM_OUTER_R":     (38, 32, 12, 18),
    "WING_MEM_INNER_L":     (56, 32, 10, 16),
    "WING_MEM_MID_L":       (72, 32, 12, 20),
    "WING_MEM_OUTER_L":     (90, 32, 12, 18),

    # Hàng 3 (y=60..74): Áo choàng toàn lưng 3 đoạn RÁCH ĐỎ + Khố trước đỏ rách (>= 4px padding alpha=0!)
    "CAPE_UPPER":           (4,  60, 12, 12),
    "CAPE_MID":             (22, 60, 14, 12),
    "CAPE_LOWER":           (42, 60, 16, 14),
    "TABARD_FRONT":         (64, 60,  8, 14),

    # Hàng 4 (y=79..93): Vùng UV Nightmare v6 (Đen than #141318 + Đỏ huyết sẫm #4A0B12 + Lồi tím than #2B2933 + Cổ ngữ loang #7A121B!)
    "HELM_BACK_RUNE":       (0,  79, 16, 14),  # Lưng mũ 16x14: đen than #141318 + đổ bóng lồi #2B2933 + cổ ngữ loang đỏ #7A121B!
    "HELM_BROW_V":          (18, 79, 10,  6),  # Mũi mũ nhọn chữ V đổ bóng lồi #2B2933 + viền than/đỏ huyết #4A0B12
    "CHEEK_BEVEL":          (30, 79,  6,  8),  # Tấm che gò má vát chéo tối huyền bí
    "DORSAL_SPINE":         (38, 79,  6,  8),  # Sống gai lưng mũ đen than -> sống tím than tối #2B2933 -> chỉ đỏ huyết #4A0B12
    "PAULDRON_TIER1":       (46, 79, 10,  6),  # Tầng 1 giáp vai đổ bóng khối lồi mềm #2B2933 + rãnh đỏ huyết #4A0B12
    "PAULDRON_TIER2_RUNE":  (58, 79, 12, 10),  # Tầng 2 giáp vai 12x10: cổ ngữ đỏ rực + quầng đỏ thẫm #7A121B loang mềm!
    "PAULDRON_TIER3":       (72, 79, 10,  6),  # Tầng 3 giáp vai xếp tầng đổ bóng tự nhiên + khe đỏ huyết #4A0B12
    "PAULDRON_INNER":       (84, 79,  6,  8),  # Mặt trong giáp vai đỏ huyết sẫm #4A0B12 / #7A121B
    "PAULDRON_GEM":         (92, 79,  6,  6),  # Viên ngọc vai đỏ rực khảm viền đen than-đỏ huyết (PHÁT SÁNG!)
    "DARK_EDGE_TRIM":       (100, 79, 4,  4),  # Viền nẹp tối thanh thoát (#141318 + #4A0B12 + #2B2933 — KHÔNG bạc sáng!)
    "CRIMSON_UNDER":        (106, 79, 6,  6),  # Mảng giáp lót đỏ huyết sẫm (#4A0B12 -> #7A121B)
    "ELBOW_SPIKE":          (114, 79, 6,  8),  # Gai vai & gai khuỷu tay đen than -> sống tím than #2B2933 + cạnh đỏ huyết

    # Hàng 5 (y=95..105): Tấm chắn cẳng tay cổ ngữ loang đỏ, đai bụng, gối Poleyn & ống chân đổ bóng 3D mềm
    "VAMBRACE_SHIELD":      (0,  95,  8, 10),  # Tấm chắn cẳng tay vát nhọn + CỔ NGỮ ĐỎ PHÁT SÁNG loang quầng #7A121B!
    "ABDOMEN_CRIMSON":      (10, 95, 10,  6),  # Đai bụng đỏ huyết sẫm #4A0B12 -> #7A121B xen nếp đen than
    "POLEYN_KNEE":          (22, 95, 10, 10),  # Khiên đầu gối nhọn chữ V đổ bóng lồi #2B2933 + viền khe #141318/#4A0B12
    "ANKLE_CRIMSON":        (34, 95,  8,  6),  # Cổ chân đỏ huyết sẫm #4A0B12 -> #7A121B nối gối -> ủng
    "GREAVE_FRONT":         (44, 95,  8, 10),  # Mặt trước ống chân đổ bóng lồi mềm #2B2933 + rãnh tối #141318
    "GREAVE_SIDE_R":        (54, 95,  8, 10),  # Mặt hông phải ủng đổ bóng tối + khuyết đỏ huyết
    "GREAVE_SIDE_L":        (64, 95,  8, 10),  # Mặt hông trái ủng đối xứng
    "THIGH_PLATE":          (74, 95,  8, 10),  # Tấm giáp đùi đổ bóng lồi mềm #2B2933 + viền khe #141318/#4A0B12
    "PAULDRON_FRONT_RUNE":  (84, 95, 12,  8),  # Mặt trước/sau tầng giữa vai: cổ ngữ đỏ rực + quầng loang #7A121B!
    "GAUNTLET_TRIMMED":     (98, 95,  8,  8),  # Bao tay cẳng tay + cổ ngữ phát sáng mảnh loang #7A121B!
}


def verify_uv_and_padding():
    occupied = {}
    for k, (x0, y0, w, h) in REG.items():
        assert x0 >= 0 and y0 >= 0 and x0 + w <= TEX_W and y0 + h <= TEX_H, f"Out of bounds: {k}"
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                assert (x, y) not in occupied, f"UV overlap at ({x},{y}) between {occupied[(x,y)]} and {k}"
                occupied[(x, y)] = k
    for k, (x0, y0, w, h) in REG.items():
        if not (k.startswith("WING_MEM_") or k.startswith("CAPE_") or k == "TABARD_FRONT"):
            continue
        for y in range(max(0, y0 - 2), min(TEX_H, y0 + h + 2)):
            for x in range(max(0, x0 - 2), min(TEX_W, x0 + w + 2)):
                if x0 <= x < x0 + w and y0 <= y < y0 + h:
                    continue
                assert (x, y) not in occupied, f"Cutout padding violated near {k} at ({x},{y}) by {occupied[(x,y)]}"


def uv_rect(key: str) -> dict:
    x0, y0, w, h = REG[key]
    return {"uv": [x0, y0], "uv_size": [w, h]}


def uv_box(mat_key: str, face_mats=None) -> dict:
    base = uv_rect(mat_key)
    uvs = {"north": base, "south": base, "east": base, "west": base, "up": base, "down": base}
    if face_mats:
        for fn, mk in face_mats.items():
            uvs[fn] = uv_rect(mk)
    return uvs


def make_cube(origin, size, mat: str, rot=None, pivot=None, face_mats=None) -> dict:
    ox, oy, oz = [round(float(v), 3) for v in origin]
    sx, sy, sz = [round(float(v), 3) for v in size]
    c = {"origin": [ox, oy, oz], "size": [sx, sy, sz], "uv": uv_box(mat, face_mats)}
    if rot is not None and any(abs(v) > 1e-4 for v in rot):
        if pivot is None:
            pivot = [ox + sx * 0.5, oy + sy * 0.5, oz + sz * 0.5]
        c["pivot"] = [round(float(v), 3) for v in pivot]
        c["rotation"] = [round(float(v), 2) for v in rot]
    return c


def make_centered_cube(center, size, mat: str, rot=None, face_mats=None) -> dict:
    cx, cy, cz = [float(v) for v in center]
    sx, sy, sz = [float(v) for v in size]
    return make_cube(
        [cx - sx * 0.5, cy - sy * 0.5, cz - sz * 0.5],
        [sx, sy, sz],
        mat,
        rot=rot,
        pivot=[cx, cy, cz],
        face_mats=face_mats,
    )


def make_segment_cube(p0, p1, sx: float, sy: float, mat: str, pad: float = 0.45, face_mats=None) -> dict:
    dx = float(p1[0] - p0[0])
    dy = float(p1[1] - p0[1])
    dz = float(p1[2] - p0[2])
    length = math.sqrt(dx * dx + dy * dy + dz * dz)
    assert length > 1e-5, "Zero-length segment"
    cx = (p0[0] + p1[0]) * 0.5
    cy = (p0[1] + p1[1]) * 0.5
    cz = (p0[2] + p1[2]) * 0.5
    uy = max(-1.0, min(1.0, dy / length))
    rot_x = math.degrees(math.asin(uy))
    rot_y = math.degrees(math.atan2(dx, dz))
    return make_centered_cube(
        [cx, cy, cz], [sx, sy, length + pad], mat,
        rot=[rot_x, rot_y, 0.0],
        face_mats=face_mats,
    )


def make_cutout_plane(center, width, height, front_key: str, back_key: str, rot=None, thickness: float = 0.08) -> dict:
    return make_centered_cube(
        center, [width, height, thickness], "EMPTY_TRANS",
        rot=rot,
        face_mats={
            "north": front_key,
            "south": back_key,
            "up":    "EMPTY_TRANS",
            "down":  "EMPTY_TRANS",
            "east":  "EMPTY_TRANS",
            "west":  "EMPTY_TRANS",
        }
    )


def make_sleeve_segment(cx: float, y0: float, y1: float, w: float, v_top_frac: float, v_bot_frac: float):
    """Tạo khúc ống tay cắt chính xác tại khớp khuỷu Y=18.0 cho GeoArmorElbowSync."""
    x0, y0_uv, uw, vh = REG["ARM_SLEEVE"]
    uv_side = {
        "uv": [round(float(x0), 4), round(float(y0_uv + vh * v_top_frac), 4)],
        "uv_size": [round(float(uw), 4), round(float(vh * (v_bot_frac - v_top_frac)), 4)],
    }
    uv_cap = uv_rect("ARM_CAP")
    return {
        "origin": [round(cx - w * 0.5, 4), round(y0, 4), round(-w * 0.5, 4)],
        "size": [round(w, 4), round(y1 - y0, 4), round(w, 4)],
        "uv": {
            "north": dict(uv_side),
            "south": dict(uv_side),
            "east":  dict(uv_side),
            "west":  dict(uv_side),
            "up":    dict(uv_cap),
            "down":  dict(uv_cap),
        },
    }


def build_nightmare_armor_geo():
    """
    Hệ tọa độ Bedrock/GeckoLib 1.12.0:
      - Y=0: đế giày | Y=12: hông | Y=18: khuỷu tay | Y=22: vai | Y=24: cổ | Y=32: đỉnh đầu
      - -Z = TRƯỚC | +Z = SAU | -X = PHẢI người chơi | +X = TRÁI người chơi
    Mọi thanh nẹp viền quanh vai, bao tay, gáy & chân đều được thu gọn mỏng hơn ~30% cho dáng thanh thoát ma thuật bóng tối!
    """
    horn_faces = {
        "up": "HORN_TIP", "down": "HORN_BASE",
        "north": "HORN_MID", "south": "HORN_BASE",
        "east": "HORN_MID", "west": "HORN_MID",
    }
    bone_faces = {
        "up": "WING_JOINT", "down": "OBS_DEEP",
        "north": "WING_BONE", "south": "WING_BONE",
        "east": "WING_BONE", "west": "WING_BONE",
    }
    claw_faces = {
        "up": "CLAW_BLOOD", "down": "HORN_BASE",
        "north": "CLAW_BLOOD", "south": "HORN_BASE",
        "east": "CLAW_BLOOD", "west": "CLAW_BLOOD",
    }
    spine_faces = {
        "up": "DARK_EDGE_TRIM", "down": "OBS_DEEP",
        "north": "DORSAL_SPINE", "south": "DARK_EDGE_TRIM",
        "east": "DORSAL_SPINE", "west": "DORSAL_SPINE",
    }

    # ==================== 1. MŨ THANH THOÁT: MŨI CHỮ V + MÁ VÁT CHÉO + SỐNG GAI GỌN + CỔ NGỮ LOANG ĐỎ (`armorHead`) ====================
    head_cubes = [
        # Khung đỉnh mũ gọn hơn (9.50 x 1.05 x 9.60) đổ bóng mềm #2B2933, viền đen than #141318
        make_cube(
            [-4.75, 31.95, -4.78], [9.50, 1.08, 9.60], "STEEL_DARK",
            face_mats={
                "up":    "HELM_TOP",
                "north": "STEEL_DARK",
                "south": "STEEL_DARK",
                "east":  "HELM_BROW",
                "west":  "HELM_BROW",
                "down":  "OBS_DEEP",
            }
        ),
        # Vòm đỉnh mũ thanh thoát
        make_centered_cube(
            [0.0, 33.32, +0.08], [5.80, 0.78, 8.35], "STEEL_DARK",
            face_mats={"up": "HELM_TOP", "north": "CROWN_CREST", "south": "STEEL_DARK", "east": "HELM_BROW", "west": "HELM_BROW"}
        ),

        # --- MŨI MŨ NHỌN CHỮ V THANH MẢNH CHẾCH XUỐNG SỐNG MŨI (thu gọn ~30% độ dày nẹp!) ---
        make_cube(
            [-4.68, 30.60, -4.82], [9.36, 1.42, 0.44], "STEEL_DARK",
            face_mats={"north": "STEEL_DARK", "up": "DARK_EDGE_TRIM", "down": "OBS_DEEP"}
        ),
        make_centered_cube(
            [0.0, 29.88, -5.14], [2.25, 2.15, 0.50], "HELM_BROW_V",
            rot=[-10.0, 0.0, 0.0],
            face_mats={"north": "HELM_BROW_V", "up": "STEEL_DARK", "east": "DARK_EDGE_TRIM", "west": "DARK_EDGE_TRIM"}
        ),
        make_centered_cube(
            [0.0, 28.48, -5.24], [1.22, 1.65, 0.44], "CROWN_CREST",
            rot=[-14.0, 0.0, 0.0],
            face_mats={"north": "CROWN_CREST", "east": "DARK_EDGE_TRIM", "west": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM"}
        ),
        make_centered_cube(
            [0.0, 27.45, -5.20], [0.54, 1.05, 0.36], "DARK_EDGE_TRIM",
            rot=[-18.0, 0.0, 0.0]
        ),

        # --- MẶT SAU LƯNG MŨ: HOA VĂN CỔ NGỮ ĐỎ LOANG #7A121B + SỐNG GAI KIM LOẠI THANH MẢNH (~30% GỌN HƠN!) ---
        make_cube(
            [-4.75, 23.95, +4.08], [9.50, 8.15, 0.74], "STEEL_DARK",
            face_mats={"south": "HELM_BACK_RUNE", "up": "STEEL_DARK", "down": "DARK_EDGE_TRIM", "east": "STEEL_DARK", "west": "STEEL_DARK"}
        ),
        # Sống lưng gáy thu gọn ~30% (0.86 x 8.05 x 0.60) để hoa văn cổ ngữ đỏ hai bên thoáng & nổi bật!
        make_centered_cube(
            [0.0, 28.32, +4.88], [0.86, 8.05, 0.60], "DORSAL_SPINE",
            face_mats={"south": "DARK_EDGE_TRIM", "east": "DORSAL_SPINE", "west": "DORSAL_SPINE", "up": "DARK_EDGE_TRIM", "down": "OBS_DEEP"}
        ),
        # 6 đốt sống gai chạy dọc từ đỉnh đầu xuống gáy (mảnh sắc thanh thoát hơn ~25-30%!)
        make_segment_cube((0.0, 33.55, -3.45), (0.0, 34.90, -1.60), 0.72, 1.08, "DORSAL_SPINE", pad=0.26, face_mats=spine_faces),
        make_segment_cube((0.0, 33.75, -1.20), (0.0, 35.48, +1.50), 0.78, 1.18, "DORSAL_SPINE", pad=0.30, face_mats=spine_faces),
        make_segment_cube((0.0, 33.20, +1.80), (0.0, 34.72, +4.95), 0.76, 1.15, "DORSAL_SPINE", pad=0.30, face_mats=spine_faces),
        make_segment_cube((0.0, 31.25, +4.55), (0.0, 32.10, +6.48), 0.68, 1.06, "DORSAL_SPINE", pad=0.24, face_mats=spine_faces),
        make_segment_cube((0.0, 28.75, +4.62), (0.0, 29.15, +6.35), 0.65, 1.00, "DORSAL_SPINE", pad=0.22, face_mats=spine_faces),
        make_segment_cube((0.0, 26.25, +4.62), (0.0, 25.88, +6.05), 0.60, 0.92, "DORSAL_SPINE", pad=0.20, face_mats=spine_faces),
        # Gờ cổ gáy sau thu gọn mỏng nhẹ (~30% mảnh hơn!)
        make_centered_cube(
            [0.0, 24.28, +4.76], [7.65, 0.96, 0.80], "STEEL_DARK",
            rot=[+15.0, 0.0, 0.0],
            face_mats={"south": "HELM_BROW", "up": "DARK_EDGE_TRIM", "down": "CRIMSON_UNDER"}
        ),

        # Hai thành bên mũ gọn nhẹ (0.74 dày)
        make_cube([-4.75, 28.45, -4.78], [0.74, 3.60, 9.60], "STEEL_DARK", face_mats={"west": "HELM_SIDE", "north": "STEEL_DARK", "down": "DARK_EDGE_TRIM"}),
        make_cube([-4.75, 24.05, -2.80], [0.74, 4.50, 7.62], "STEEL_DARK", face_mats={"west": "HELM_SIDE", "north": "STEEL_DARK", "down": "DARK_EDGE_TRIM"}),
        make_cube([+4.01, 28.45, -4.78], [0.74, 3.60, 9.60], "STEEL_DARK", face_mats={"east": "HELM_SIDE", "north": "STEEL_DARK", "down": "DARK_EDGE_TRIM"}),
        make_cube([+4.01, 24.05, -2.80], [0.74, 4.50, 7.62], "STEEL_DARK", face_mats={"east": "HELM_SIDE", "north": "STEEL_DARK", "down": "DARK_EDGE_TRIM"}),
    ]

    # Cánh mày chữ V thanh mảnh + 2 tấm che gò má vát chéo gọn nhẹ + cánh gáy thanh thoát
    for s in (-1.0, 1.0):
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"
        # 1. Cánh mày chữ V nghiêng sắc gọn (mỏng ~30%)
        head_cubes.append(make_centered_cube(
            [s * 2.65, 30.22, -5.02], [4.55, 1.28, 0.50], "HELM_BROW_V",
            rot=[+4.0, s * -11.0, s * -19.0],
            face_mats={"north": "HELM_BROW_V", "down": "DARK_EDGE_TRIM", "up": "STEEL_DARK", outer_f: "DARK_EDGE_TRIM"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 4.45, 31.38, -4.92], [1.55, 0.56, 0.86], "DARK_EDGE_TRIM",
            rot=[+8.0, s * -12.0, s * -20.0]
        ))

        # 2. Hai tấm che gò má vát chéo thanh thoát (mỏng ~28%, ôm sát khuôn mặt!)
        head_cubes.append(make_centered_cube(
            [s * 4.24, 26.80, -3.82], [0.84, 3.85, 2.25], "CHEEK_BEVEL",
            rot=[+8.0, s * -20.0, s * +10.0],
            face_mats={"north": "CHEEK_BEVEL", outer_f: "CHEEK_BEVEL", inner_f: "CRIMSON_UNDER", "down": "DARK_EDGE_TRIM"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 3.25, 24.55, -4.55], [1.95, 0.92, 0.92], "CHEEK_BEVEL",
            rot=[+6.0, s * -26.0, s * +18.0],
            face_mats={"north": "CHEEK_BEVEL", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM", inner_f: "CRIMSON_UNDER"}
        ))

        # 3. Cánh gáy vát góc mỏng (~30% gọn hơn!) + 2 gai gáy mảnh
        head_cubes.append(make_centered_cube(
            [s * 4.46, 27.60, +4.22], [0.76, 6.00, 0.82], "STEEL_DARK",
            rot=[0.0, s * +28.0, 0.0],
            face_mats={outer_f: "HELM_SIDE", "south": "HELM_SIDE", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM"}
        ))
        head_cubes.append(make_segment_cube(
            (s * 4.35, 28.55, +4.25), (s * 5.25, 29.30, +6.05),
            0.62, 0.60, "DORSAL_SPINE", pad=0.18, face_mats=spine_faces
        ))
        head_cubes.append(make_segment_cube(
            (s * 4.25, 26.15, +4.32), (s * 5.02, 25.88, +5.85),
            0.56, 0.54, "DORSAL_SPINE", pad=0.16, face_mats=spine_faces
        ))

    # Cặp sừng cừu đỏ huyết cong xoắn chữ ký của Nightmare Knight
    def build_boss_ram_horn(s: float):
        hc = []
        pts = [
            (s * 3.85, 31.55, -2.35),
            (s * 5.65, 34.05, -1.65),
            (s * 7.85, 35.15, -0.10),
            (s * 9.35, 34.15, +1.95),
            (s * 9.30, 31.70, +2.65),
            (s * 8.15, 30.20, +1.55),
            (s * 6.95, 30.10, +0.20),
        ]
        specs = [
            (2.45, 2.45, "HORN_BASE"),
            (2.25, 2.25, "HORN_MID"),
            (2.00, 2.00, "HORN_TIP"),
            (1.72, 1.72, "HORN_MID"),
            (1.38, 1.38, "HORN_MID"),
            (0.95, 0.95, "HORN_TIP"),
        ]
        for idx, (w, h, mat) in enumerate(specs):
            hc.append(make_segment_cube(pts[idx], pts[idx + 1], w, h, mat, pad=0.72, face_mats=horn_faces))
        return hc

    horn_r_cubes = build_boss_ram_horn(-1.0)
    horn_l_cubes = build_boss_ram_horn(+1.0)

    # ==================== 2. ÁO GIÁP NGỰC LỒNG NGỰC MỞ + ĐỔ BÓNG ĐEN-ĐỎ HUYẾT + ĐAI BỤNG ĐỎ SẪM (`armorBody`) ====================
    body_cubes = [
        make_centered_cube(
            [0.0, 18.0, 0.0], [9.68, 12.15, 5.68], "STEEL_DARK",
            face_mats={
                "north": "CHEST_FRONT",
                "south": "CHEST_BACK",
                "east":  "CHEST_SIDE",
                "west":  "CHEST_SIDE",
                "up":    "STEEL_DARK",
                "down":  "OBS_DEEP",
            }
        ),
        # Cổ giáp gọn thanh thoát
        make_centered_cube(
            [0.0, 24.02, +2.20], [7.60, 1.25, 1.28], "STEEL_DARK",
            rot=[+14.0, 0.0, 0.0],
            face_mats={"up": "DARK_EDGE_TRIM", "south": "HELM_BROW", "north": "CRIMSON_UNDER"}
        ),
        make_centered_cube([-3.65, 23.92, +0.20], [1.35, 1.08, 4.90], "STEEL_DARK", rot=[0.0, 0.0, +10.0], face_mats={"up": "DARK_EDGE_TRIM", "west": "STEEL_DARK"}),
        make_centered_cube([+3.65, 23.92, +0.20], [1.35, 1.08, 4.90], "STEEL_DARK", rot=[0.0, 0.0, -10.0], face_mats={"up": "DARK_EDGE_TRIM", "east": "STEEL_DARK"}),

        # Khung viền cổ ngực & đáy hốc tim thanh mảnh
        make_centered_cube([0.0, 22.85, -3.02], [7.60, 0.88, 0.48], "STEEL_DARK", face_mats={"north": "HELM_BROW", "up": "DARK_EDGE_TRIM", "down": "CRIMSON_UNDER"}),
        make_centered_cube([0.0, 14.65, -3.02], [6.60, 0.64, 0.44], "STEEL_DARK", face_mats={"north": "HELM_BROW", "up": "DARK_EDGE_TRIM", "down": "OBS_DEEP"}),

        # Mảng giáp lót bụng & đai eo đỏ huyết sẫm #4A0B12 -> #7A121B xen nếp đen than
        make_centered_cube(
            [0.0, 13.65, -2.90], [7.70, 1.65, 0.46], "ABDOMEN_CRIMSON",
            face_mats={"north": "ABDOMEN_CRIMSON", "up": "DARK_EDGE_TRIM", "down": "OBS_DEEP"}
        ),
        make_centered_cube(
            [0.0, 13.25, 0.0], [9.92, 1.22, 5.96], "CRIMSON_UNDER",
            face_mats={"north": "ABDOMEN_CRIMSON", "south": "ABDOMEN_CRIMSON", "east": "CRIMSON_UNDER", "west": "CRIMSON_UNDER", "up": "STEEL_DARK"}
        ),
        make_centered_cube(
            [0.0, 12.22, 0.0], [10.05, 1.32, 6.10], "STEEL_DARK",
            face_mats={"north": "WAIST_BELT", "south": "WAIST_BELT", "east": "WAIST_BELT", "west": "WAIST_BELT", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM"}
        ),
        make_centered_cube([0.0, 12.40, -3.22], [2.70, 1.60, 0.44], "BELT_BUCKLE", rot=[-6.0, 0.0, 0.0], face_mats={"north": "BELT_BUCKLE", "up": "DARK_EDGE_TRIM"}),
        make_centered_cube([0.0, 11.10, -3.14], [1.65, 1.25, 0.38], "STEEL_MID", rot=[-10.0, 0.0, 0.0], face_mats={"north": "CROWN_CREST", "down": "DARK_EDGE_TRIM"}),

        # Chốt lưng chữ V nối cổ áo choàng gọn hơn
        make_centered_cube([0.0, 22.10, +3.22], [6.50, 3.45, 0.70], "BACK_CLASP", rot=[+10.0, 0.0, 0.0], face_mats={"south": "BACK_CLASP", "up": "DARK_EDGE_TRIM"}),
        make_centered_cube([0.0, 19.80, +3.16], [4.00, 2.25, 0.56], "STEEL_DARK", rot=[+14.0, 0.0, 0.0], face_mats={"south": "BACK_CLASP"}),
    ]

    rib_claw_faces = {
        "north": "RIB_CLAW_SILVER", "south": "OBS_DEEP",
        "up": "RIB_CLAW_SILVER", "down": "STEEL_DARK",
        "east": "RIB_CLAW_SILVER", "west": "RIB_CLAW_SILVER",
    }
    for s in (-1.0, 1.0):
        outer_f = "west" if s < 0 else "east"
        body_cubes.append(make_centered_cube(
            [s * 3.28, 20.65, -3.14], [3.32, 3.30, 0.60], "CHEST_CHEVRON",
            rot=[-5.0, s * -20.0, s * +6.0],
            face_mats={"north": "CHEST_CHEVRON", "up": "DARK_EDGE_TRIM", "down": "OBS_DEEP", outer_f: "DARK_EDGE_TRIM"}
        ))
        body_cubes.append(make_centered_cube(
            [s * 3.50, 16.95, -3.08], [2.88, 3.50, 0.56], "STEEL_DARK",
            rot=[+4.0, s * -18.0, s * -5.0],
            face_mats={"north": "CHEST_CHEVRON", "down": "DARK_EDGE_TRIM", outer_f: "DARK_EDGE_TRIM"}
        ))

        open_ribs = [
            ((s * 3.65, 20.75, -2.85), (s * 2.95, 20.55, -3.80), (s * 1.72, 20.15, -4.02), 0.66, 0.50),
            ((s * 3.80, 19.15, -2.85), (s * 3.10, 19.00, -3.90), (s * 1.85, 18.85, -4.12), 0.70, 0.52),
            ((s * 3.75, 17.55, -2.85), (s * 3.05, 17.48, -3.88), (s * 1.80, 17.55, -4.08), 0.68, 0.50),
            ((s * 3.50, 16.05, -2.85), (s * 2.82, 16.10, -3.74), (s * 1.62, 16.38, -3.92), 0.62, 0.46),
        ]
        for p_root, p_mid, p_tip, w1, w2 in open_ribs:
            body_cubes.append(make_segment_cube(p_root, p_mid, w1, w1 * 0.90, "RIB_BONE", pad=0.20))
            body_cubes.append(make_segment_cube(p_mid, p_tip, w2, w2 * 0.88, "RIB_CLAW_SILVER", pad=0.16, face_mats=rib_claw_faces))

        body_cubes.append(make_centered_cube(
            [s * 3.55, 22.15, -3.38], [1.85, 1.85, 0.42], "DARK_EDGE_TRIM",
            rot=[-5.0, s * -12.0, 0.0]
        ))
        body_cubes.append(make_centered_cube(
            [s * 3.55, 22.15, -3.60], [1.44, 1.44, 0.42], "RUBY_CLASP",
            rot=[-5.0, s * -12.0, +45.0]
        ))
        body_cubes.append(make_centered_cube(
            [s * 3.55, 22.15, -3.64], [1.34, 1.34, 0.38], "RUBY_CLASP",
            rot=[-5.0, s * -12.0, 0.0]
        ))

        for ry in (16.55, 15.30, 14.15):
            body_cubes.append(make_centered_cube(
                [s * 4.88, ry, -0.45], [0.36, 0.46, 3.50], "RIB_BONE",
                rot=[0.0, 0.0, s * -6.0],
                face_mats={outer_f: "STEEL_DARK"}
            ))

    # ==================== 2-CORE. TRÁI TIM NIGHTMARE CORE PHÁT SÁNG & ĐẬP NHỊP (`chest_core_heart`) ====================
    heart_y = 18.35
    heart_z = -3.10
    chest_core_heart_cubes = [
        make_centered_cube([0.0, heart_y, heart_z],        [2.45, 3.35, 1.12], "CORE_HEART_OUTER"),
        make_centered_cube([0.0, heart_y, heart_z - 0.05], [1.85, 4.10, 0.94], "CORE_HEART_OUTER"),
        make_centered_cube([0.0, heart_y, heart_z - 0.02], [1.22, 4.55, 0.76], "CORE_HEART_OUTER"),
        make_centered_cube([0.0, heart_y + 0.05, heart_z - 0.24], [1.72, 2.75, 0.98], "CORE_HEART_INNER"),
        make_centered_cube([0.0, heart_y + 0.10, heart_z - 0.44], [1.15, 1.75, 0.80], "CORE_HEART_GLOW"),
        make_centered_cube([0.0, heart_y + 0.12, heart_z - 0.52], [0.82, 0.82, 0.64], "CORE_HEART_GLOW", rot=[0.0, 0.0, +45.0]),
        make_centered_cube([-0.46, heart_y + 2.18, heart_z - 0.20], [0.32, 0.68, 0.42], "RIB_CLAW_SILVER", rot=[+12.0, 0.0, -14.0]),
        make_centered_cube([+0.46, heart_y + 2.18, heart_z - 0.20], [0.32, 0.68, 0.42], "RIB_CLAW_SILVER", rot=[+12.0, 0.0, +14.0]),
        make_centered_cube([-0.46, heart_y - 2.18, heart_z - 0.20], [0.32, 0.68, 0.42], "RIB_CLAW_SILVER", rot=[-12.0, 0.0, +14.0]),
        make_centered_cube([+0.46, heart_y - 2.18, heart_z - 0.20], [0.32, 0.68, 0.42], "RIB_CLAW_SILVER", rot=[-12.0, 0.0, -14.0]),
    ]

    # ==================== 2a. KHỐ VẢI ĐỎ RÁCH & 2b. ÁO CHOÀNG ĐỎ TOÀN LƯNG & 2c. ĐÔI CÁNH DƠI ====================
    tabard_front_cubes = [
        make_cutout_plane([0.0, 7.65, -3.50], 3.30, 7.50, "TABARD_FRONT", "TABARD_FRONT", rot=[-5.0, 0.0, 0.0], thickness=0.14),
    ]
    cape_upper_cubes = [
        make_cutout_plane([0.0, 18.25, +3.95], 9.20, 8.60, "CAPE_UPPER", "CAPE_UPPER", rot=[+13.0, 0.0, 0.0], thickness=0.18),
    ]
    cape_mid_cubes = [
        make_cutout_plane([0.0, 10.75, +6.05], 13.20, 8.30, "CAPE_MID", "CAPE_MID", rot=[+18.0, 0.0, 0.0], thickness=0.18),
    ]
    cape_lower_cubes = [
        make_cutout_plane([0.0, 3.75, +8.80], 17.40, 8.00, "CAPE_LOWER", "CAPE_LOWER", rot=[+24.0, 0.0, 0.0], thickness=0.18),
    ]

    WING_YAW_DEG = 18.0
    WING_COS = math.cos(math.radians(WING_YAW_DEG))
    WING_SIN = math.sin(math.radians(WING_YAW_DEG))

    def wing_pt(s: float, t: float, y: float):
        return (s * (2.35 + t * WING_COS), y, 3.30 + t * WING_SIN)

    def build_demon_wing(s: float):
        f_tag = "R" if s < 0 else "L"
        b_tag = "L" if s < 0 else "R"
        p_sh = wing_pt(s, 0.0,  21.6)
        p_el = wing_pt(s, 6.4,  26.0)
        p_wr = wing_pt(s, 13.4, 29.6)
        p_tp = wing_pt(s, 21.8, 25.4)

        f1_tip = wing_pt(s, 6.1,  12.4)
        f2_tip = wing_pt(s, 10.2, 11.8)
        f3_tip = wing_pt(s, 14.4, 12.6)
        f4_tip = wing_pt(s, 18.8, 15.2)

        def add_claw_tip(p_from, p_to, w):
            dx = p_to[0] - p_from[0]
            dy = p_to[1] - p_from[1]
            dz = p_to[2] - p_from[2]
            L = max(1e-5, math.sqrt(dx * dx + dy * dy + dz * dz))
            p_ext = (p_to[0] + dx / L * 1.45, p_to[1] + dy / L * 1.45, p_to[2] + dz / L * 1.45)
            return make_segment_cube(p_to, p_ext, w * 0.75, w * 0.75, "CLAW_BLOOD", pad=0.18, face_mats=claw_faces)

        upper = [
            make_segment_cube(p_sh, p_el, 1.28, 1.28, "WING_BONE", pad=0.65, face_mats=bone_faces),
            make_centered_cube(p_el, [1.55, 1.55, 1.55], "WING_JOINT"),
            make_segment_cube(p_el, f1_tip, 0.62, 0.62, "WING_BONE", pad=0.25, face_mats=bone_faces),
            add_claw_tip(p_el, f1_tip, 0.62),
            make_cutout_plane(
                wing_pt(s, 3.20, 19.30), 6.50, 13.80,
                f"WING_MEM_INNER_{f_tag}", f"WING_MEM_INNER_{b_tag}",
                rot=[0.0, s * -WING_YAW_DEG, 0.0],
            ),
        ]

        thumb_mid = (p_wr[0] - s * 0.55, p_wr[1] + 1.95, p_wr[2] - 0.55)
        thumb_tip = (p_wr[0] - s * 2.10, p_wr[1] + 2.65, p_wr[2] - 1.25)
        mid = [
            make_segment_cube(p_el, p_wr, 1.22, 1.22, "WING_BONE", pad=0.65, face_mats=bone_faces),
            make_centered_cube(p_wr, [1.52, 1.52, 1.52], "WING_JOINT"),
            make_segment_cube(p_wr, thumb_mid, 0.90, 0.90, "WING_BONE", pad=0.45, face_mats=bone_faces),
            make_segment_cube(thumb_mid, thumb_tip, 0.64, 0.64, "CLAW_BLOOD", pad=0.30, face_mats=claw_faces),
            make_segment_cube(p_wr, f2_tip, 0.58, 0.58, "WING_BONE", pad=0.22, face_mats=bone_faces),
            add_claw_tip(p_wr, f2_tip, 0.58),
            make_segment_cube(p_wr, f3_tip, 0.56, 0.56, "WING_BONE", pad=0.22, face_mats=bone_faces),
            add_claw_tip(p_wr, f3_tip, 0.56),
            make_cutout_plane(
                wing_pt(s, 9.90, 20.80), 8.20, 18.20,
                f"WING_MEM_MID_{f_tag}", f"WING_MEM_MID_{b_tag}",
                rot=[0.0, s * -WING_YAW_DEG, 0.0],
            ),
        ]

        p_tip_claw = wing_pt(s, 23.2, 24.0)
        tip = [
            make_segment_cube(p_wr, p_tp, 1.05, 1.05, "WING_BONE", pad=0.55, face_mats=bone_faces),
            make_segment_cube(p_tp, p_tip_claw, 0.68, 0.68, "CLAW_BLOOD", pad=0.25, face_mats=claw_faces),
            make_segment_cube(p_wr, f4_tip, 0.52, 0.52, "WING_BONE", pad=0.20, face_mats=bone_faces),
            add_claw_tip(p_wr, f4_tip, 0.52),
            make_cutout_plane(
                wing_pt(s, 17.60, 21.60), 8.60, 16.40,
                f"WING_MEM_OUTER_{f_tag}", f"WING_MEM_OUTER_{b_tag}",
                rot=[0.0, s * -WING_YAW_DEG, 0.0],
            ),
        ]
        return upper, mid, tip

    wing_r_upper, wing_r_mid, wing_r_tip = build_demon_wing(-1.0)
    wing_l_upper, wing_l_mid, wing_l_tip = build_demon_wing(+1.0)

    # ==================== 3. GIÁP VAI 3 TẦNG THANH THOÁT + CỔ NGỮ LOANG ĐỎ + BAO TAY GỌN (~30% MỎNG HƠN!) ====================
    def build_knight_arm_articulated(s: float):
        cx = s * 6.0
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"

        y_bot, y_elbow, y_top = 12.70, 18.00, 24.10
        sy_total = y_top - y_bot
        frac_top = (y_top - y_elbow) / sy_total
        plug_y0, plug_y1 = 17.05, 18.95
        plug_f0 = (y_top - plug_y1) / sy_total
        plug_f1 = (y_top - plug_y0) / sy_total

        upper = [
            # 1. Ống bắp tay trên (Y = 18.0 .. 24.1)
            make_sleeve_segment(cx, y_elbow, y_top, 4.64, 0.0, frac_top),
            # Đai bắp tay đỏ huyết sẫm gọn gàng
            make_centered_cube(
                [cx, 19.22, 0.0], [4.92, 0.90, 4.92], "CRIMSON_UNDER",
                face_mats={"up": "DARK_EDGE_TRIM", "down": "OBS_DEEP"}
            ),

            # 2. Lớp lót đỏ huyết sẫm #4A0B12 / #7A121B mặt trong vai & khe giữa 3 tầng
            make_centered_cube(
                [cx - s * 1.88, 22.15, 0.0], [0.82, 3.95, 5.25], "PAULDRON_INNER",
                rot=[0.0, 0.0, s * -6.0],
                face_mats={
                    inner_f: "PAULDRON_INNER",
                    "north": "CRIMSON_UNDER",
                    "south": "CRIMSON_UNDER",
                    "up":    "DARK_EDGE_TRIM",
                    "down":  "CRIMSON_UNDER",
                }
            ),
            make_centered_cube(
                [cx + s * 0.36, 22.15, 0.0], [4.72, 3.80, 4.98], "CRIMSON_UNDER",
                rot=[0.0, 0.0, s * -10.0],
                face_mats={inner_f: "PAULDRON_INNER", "down": "CRIMSON_UNDER"}
            ),

            # 3. BA TẦNG GIÁP VAI XẾP LỚP THANH THOÁT (thu gọn ~30% nẹp viền, bỏ hẳn khung bạc sáng!)
            # --- Tầng 1 (Trên cùng) ---
            make_centered_cube(
                [cx + s * 0.74, 24.40, 0.0], [5.55, 1.32, 5.75], "PAULDRON_TIER1",
                rot=[0.0, 0.0, s * -22.0],
                face_mats={
                    "up":    "PAULDRON_TIER1",
                    "north": "PAULDRON_TIER1",
                    "south": "PAULDRON_TIER1",
                    outer_f: "DARK_EDGE_TRIM",
                    inner_f: "PAULDRON_INNER",
                    "down":  "CRIMSON_UNDER",
                }
            ),
            # Nẹp mép ngoài tầng 1 thu mỏng ~35% (0.22 x 0.28)
            make_centered_cube(
                [cx + s * 3.36, 23.82, 0.0], [0.22, 0.28, 5.82], "DARK_EDGE_TRIM",
                rot=[0.0, 0.0, s * -22.0]
            ),

            # --- Tầng 2 (Tầng chính ở giữa — CỔ NGỮ ĐỎ PHÁT SÁNG LOANG QUẦNG #7A121B!) ---
            make_centered_cube(
                [cx + s * 1.08, 22.38, 0.0], [6.32, 2.15, 6.20], "PAULDRON_TIER2_RUNE",
                rot=[0.0, 0.0, s * -14.0],
                face_mats={
                    "north": "PAULDRON_FRONT_RUNE",
                    "south": "PAULDRON_FRONT_RUNE",
                    outer_f: "PAULDRON_TIER2_RUNE",
                    inner_f: "PAULDRON_INNER",
                    "up":    "STEEL_DARK",
                    "down":  "DARK_EDGE_TRIM",
                }
            ),
            # Gờ nẹp đáy tầng 2 thu mỏng ~35% (0.19 dày), tông tối-đỏ huyết!
            make_centered_cube(
                [cx + s * 1.28, 21.24, 0.0], [6.38, 0.19, 6.26], "DARK_EDGE_TRIM",
                rot=[0.0, 0.0, s * -14.0]
            ),

            # --- Tầng 3 (Tầng lá vai dưới xòe gọn) ---
            make_centered_cube(
                [cx + s * 1.15, 20.15, 0.0], [6.02, 1.40, 5.78], "PAULDRON_TIER3",
                rot=[0.0, 0.0, s * -9.0],
                face_mats={
                    "north": "PAULDRON_TIER3",
                    "south": "PAULDRON_TIER3",
                    outer_f: "PAULDRON_TIER3",
                    inner_f: "PAULDRON_INNER",
                    "up":    "CRIMSON_UNDER",
                    "down":  "DARK_EDGE_TRIM",
                }
            ),
            make_centered_cube(
                [cx + s * 1.26, 19.44, 0.0], [6.08, 0.18, 5.84], "DARK_EDGE_TRIM",
                rot=[0.0, 0.0, s * -9.0]
            ),

            # 4. VIÊN NGỌC VAI ĐỎ RỰC PHÁT SÁNG KHẢM VIỀN ĐEN THAN-ĐỎ HUYẾT THANH MẢNH!
            make_centered_cube(
                [cx + s * 3.76, 22.70, -1.70], [0.44, 1.98, 1.98], "DARK_EDGE_TRIM",
                rot=[+45.0, s * -34.0, s * -14.0]
            ),
            make_centered_cube(
                [cx + s * 3.98, 22.70, -1.86], [0.48, 1.50, 1.50], "PAULDRON_GEM",
                rot=[+45.0, s * -34.0, s * -14.0]
            ),
            make_centered_cube(
                [cx + s * 4.06, 22.70, -1.92], [0.42, 1.14, 1.14], "PAULDRON_GEM",
                rot=[0.0, s * -34.0, s * -14.0]
            ),

            # 5. Bộ 3 gai vai gothic thanh sắc hướng lên trên (~25% mảnh gọn hơn!)
            make_segment_cube(
                (cx + s * 1.15, 24.70, -0.15), (cx + s * 2.25, 28.35, 0.00),
                0.92, 0.92, "ELBOW_SPIKE", pad=0.30, face_mats=spine_faces
            ),
            make_segment_cube(
                (cx + s * 2.25, 28.35, 0.00), (cx + s * 2.75, 29.95, +0.16),
                0.44, 0.44, "DARK_EDGE_TRIM", pad=0.18
            ),
            make_segment_cube(
                (cx + s * 3.00, 23.55, -0.20), (cx + s * 4.88, 26.65, 0.00),
                0.86, 0.84, "ELBOW_SPIKE", pad=0.28, face_mats=spine_faces
            ),
            make_segment_cube(
                (cx + s * 4.88, 26.65, 0.00), (cx + s * 5.65, 27.95, +0.16),
                0.42, 0.42, "DARK_EDGE_TRIM", pad=0.16
            ),
            make_segment_cube(
                (cx + s * 2.18, 23.70, +1.98), (cx + s * 3.50, 26.20, +2.98),
                0.70, 0.70, "ELBOW_SPIKE", pad=0.22, face_mats=spine_faces
            ),
        ]

        forearm = [
            # 1. Ống cẳng tay dưới (Y = 12.7 .. 18.0) + Đệm khuỷu chìm 0.08px (khớp 100% GeoArmorElbowSync!)
            make_sleeve_segment(cx, y_bot, y_elbow, 4.64, frac_top, 1.0),
            make_sleeve_segment(cx, plug_y0, plug_y1, 4.48, plug_f0, plug_f1),

            # 2. Lót cổ tay đỏ huyết sẫm gọn gàng
            make_centered_cube(
                [cx + s * 0.05, 13.05, 0.0], [5.00, 0.86, 5.00], "CRIMSON_UNDER",
                face_mats={"down": "CRIMSON_UNDER", "up": "OBS_DEEP"}
            ),

            # 3. Thân bao tay gọn thanh thoát (~30% mỏng viền hơn!) + CỔ NGỮ ĐỎ PHÁT SÁNG LOANG #7A121B!
            make_centered_cube(
                [cx + s * 0.12, 15.30, 0.0], [5.24, 4.18, 5.24], "GAUNTLET_TRIMMED",
                face_mats={
                    "north": "GAUNTLET_TRIMMED",
                    "south": "GAUNTLET_TRIMMED",
                    outer_f: "GAUNTLET_TRIMMED",
                    inner_f: "STEEL_DARK",
                    "up":    "DARK_EDGE_TRIM",
                    "down":  "DARK_EDGE_TRIM",
                }
            ),
            # Vành cổ bao tay thu gọn ~35% (5.42 x 0.26)
            make_centered_cube([cx + s * 0.14, 17.40, 0.0], [5.42, 0.26, 5.42], "DARK_EDGE_TRIM"),

            # 4. Tấm chắn cẳng tay vát nhọn thanh mảnh (~30% mỏng hơn!) + CỔ NGỮ ĐỎ PHÁT SÁNG LOANG #7A121B!
            make_centered_cube(
                [cx + s * 2.74, 15.65, -0.04], [0.54, 4.35, 3.85], "VAMBRACE_SHIELD",
                rot=[0.0, 0.0, s * +6.0],
                face_mats={
                    outer_f: "VAMBRACE_SHIELD",
                    inner_f: "CRIMSON_UNDER",
                    "north": "DARK_EDGE_TRIM",
                    "south": "DARK_EDGE_TRIM",
                    "up":    "DARK_EDGE_TRIM",
                    "down":  "DARK_EDGE_TRIM",
                }
            ),
            make_centered_cube(
                [cx + s * 2.62, 13.18, -0.08], [0.46, 1.88, 2.00], "VAMBRACE_SHIELD",
                rot=[0.0, 0.0, s * +14.0],
                face_mats={outer_f: "VAMBRACE_SHIELD", "north": "DARK_EDGE_TRIM", "south": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 2.46, 12.22, -0.08], [0.32, 0.88, 0.86], "DARK_EDGE_TRIM",
                rot=[0.0, 0.0, s * +18.0]
            ),
            make_centered_cube(
                [cx + s * 1.38, 15.25, -2.72], [2.32, 3.65, 0.38], "VAMBRACE_SHIELD",
                rot=[-6.0, s * -18.0, 0.0],
                face_mats={"north": "VAMBRACE_SHIELD", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM", outer_f: "STEEL_DARK"}
            ),

            # 5. Khiên khuỷu tay & gai khuỷu tay vát sắc thanh thoát (~28% gọn hơn!)
            make_centered_cube(
                [cx + s * 2.66, 17.70, +0.84], [0.96, 1.72, 2.05], "ELBOW_SPIKE",
                rot=[+16.0, s * +16.0, s * -18.0],
                face_mats={outer_f: "ELBOW_SPIKE", "south": "DARK_EDGE_TRIM", "up": "DARK_EDGE_TRIM"}
            ),
            make_segment_cube(
                (cx + s * 2.62, 17.65, +0.90), (cx + s * 4.05, 19.22, +2.45),
                0.82, 0.86, "ELBOW_SPIKE", pad=0.26, face_mats=spine_faces
            ),
            make_segment_cube(
                (cx + s * 4.05, 19.22, +2.45), (cx + s * 4.88, 20.12, +3.40),
                0.40, 0.42, "DARK_EDGE_TRIM", pad=0.16
            ),
            make_centered_cube([cx + s * 3.16, 15.98, +0.32], [0.68, 0.68, 0.70], "DORSAL_SPINE", rot=[0.0, 0.0, s * +24.0]),
            make_centered_cube([cx + s * 3.12, 14.52, +0.32], [0.66, 0.66, 0.68], "CLAW_BLOOD",   rot=[0.0, 0.0, s * +26.0]),
        ]

        return upper, forearm

    rarm_cubes, rforearm_cubes = build_knight_arm_articulated(-1.0)
    larm_cubes, lforearm_cubes = build_knight_arm_articulated(+1.0)

    # ==================== 4. QUẦN GIÁP ĐỔ BÓNG MỀM + KHIÊN ĐẦU GỐI NHỌN THANH THOÁT (`armorRightLeg`, `armorLeftLeg`) ====================
    def build_knight_leg(s: float):
        cx = s * 2.0
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"
        return [
            make_centered_cube(
                [cx, 8.50, 0.0], [4.76, 7.05, 4.76], "STEEL_DARK",
                face_mats={
                    "north": "THIGH_PLATE",
                    "south": "THIGH_BACK",
                    outer_f: "THIGH_PLATE",
                    inner_f: "OBS_DEEP",
                    "up":    "OBS_DEEP",
                    "down":  "OBS_DEEP",
                }
            ),
            make_centered_cube(
                [cx + s * 2.40, 8.20, 0.0], [0.54, 2.10, 4.02], "CRIMSON_UNDER",
                rot=[0.0, 0.0, s * -10.0],
                face_mats={outer_f: "CRIMSON_UNDER", "down": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 2.58, 10.05, 0.0], [0.68, 3.75, 4.42], "HIP_TASSET",
                rot=[0.0, 0.0, s * -13.0],
                face_mats={outer_f: "HIP_TASSET", "north": "DARK_EDGE_TRIM", "south": "DARK_EDGE_TRIM", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 0.14, 9.85, -2.50], [3.82, 2.28, 0.48], "THIGH_PLATE",
                rot=[-8.0, s * -6.0, 0.0],
                face_mats={"north": "THIGH_PLATE", "up": "STEEL_DARK", "down": "DARK_EDGE_TRIM", outer_f: "STEEL_DARK"}
            ),
            make_centered_cube(
                [cx + s * 0.16, 7.95, -2.50], [3.58, 1.85, 0.44], "THIGH_PLATE",
                rot=[-6.0, s * -6.0, 0.0],
                face_mats={"north": "THIGH_PLATE", "down": "DARK_EDGE_TRIM", outer_f: "STEEL_DARK"}
            ),

            # Khiên đầu gối nhọn thanh mảnh (~30% gọn hơn, đổ bóng mềm #2B2933 + rãnh đỏ huyết #4A0B12!)
            make_centered_cube(
                [cx + s * 0.15, 6.45, -2.80], [3.32, 2.48, 0.64], "POLEYN_KNEE",
                rot=[-10.0, 0.0, 0.0],
                face_mats={"north": "POLEYN_KNEE", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM", outer_f: "STEEL_DARK", inner_f: "STEEL_DARK"}
            ),
            make_centered_cube(
                [cx + s * 0.15, 5.18, -2.98], [1.88, 1.78, 0.48], "POLEYN_KNEE",
                rot=[-14.0, 0.0, 0.0],
                face_mats={"north": "POLEYN_KNEE", "down": "DARK_EDGE_TRIM", outer_f: "DARK_EDGE_TRIM", inner_f: "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 0.15, 5.96, -3.24], [0.48, 2.75, 0.32], "DORSAL_SPINE",
                rot=[-13.0, 0.0, 0.0],
                face_mats={"north": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 2.54, 6.32, -0.35], [0.56, 2.25, 2.22], "ELBOW_SPIKE",
                rot=[0.0, s * -20.0, s * -14.0],
                face_mats={outer_f: "ELBOW_SPIKE", "north": "DARK_EDGE_TRIM", "south": "STEEL_DARK", "up": "DARK_EDGE_TRIM"}
            ),
        ]

    rleg_cubes = build_knight_leg(-1.0)
    lleg_cubes = build_knight_leg(+1.0)

    # ==================== 5. ỦNG GIÁP ĐEN THAN - ĐỎ HUYẾT + 3 MÓNG VUỐT ĐỎ (`armorRightBoot`, `armorLeftBoot`) ====================
    def build_knight_boot(s: float):
        cx = s * 2.0
        tag = "R" if s < 0 else "L"
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"
        cubes = [
            # Cổ chân lót đỏ huyết sẫm #4A0B12 -> #7A121B nối gối nhọn xuống ủng
            make_centered_cube(
                [cx + s * 0.56, 5.12, -0.06], [4.96, 1.54, 5.58], "ANKLE_CRIMSON",
                face_mats={
                    "north": "ANKLE_CRIMSON",
                    "south": "ANKLE_CRIMSON",
                    outer_f: "ANKLE_CRIMSON",
                    inner_f: "CRIMSON_UNDER",
                    "up":    "DARK_EDGE_TRIM",
                    "down":  "CRIMSON_UNDER",
                }
            ),
            # Thân ủng đen than đổ bóng lồi #2B2933
            make_centered_cube(
                [cx + s * 0.64, 2.38, -0.08], [5.08, 4.78, 5.82], "STEEL_DARK",
                face_mats={
                    "north": "GREAVE_FRONT",
                    "south": "BOOT_BACK",
                    outer_f: f"GREAVE_SIDE_{tag}",
                    inner_f: "OBS_DEEP",
                    "down":  "BOOT_SOLE",
                    "up":    "DARK_EDGE_TRIM",
                }
            ),
            make_centered_cube(
                [cx + s * 0.62, 4.18, +2.80], [3.55, 1.10, 0.42], "CRIMSON_UNDER",
                face_mats={"south": "ANKLE_CRIMSON", "up": "DARK_EDGE_TRIM", "down": "OBS_DEEP"}
            ),
            # Cánh cổ ủng ngoài thanh mảnh (~30% gọn hơn!)
            make_centered_cube(
                [cx + s * 3.16, 3.95, -0.05], [0.46, 2.40, 4.65], f"GREAVE_SIDE_{tag}",
                rot=[0.0, 0.0, s * -11.0],
                face_mats={outer_f: f"GREAVE_SIDE_{tag}", "north": "DARK_EDGE_TRIM", "south": "DARK_EDGE_TRIM", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 0.58, 3.68, -3.06], [2.58, 2.95, 0.46], "GREAVE_FRONT",
                rot=[-8.0, 0.0, 0.0],
                face_mats={"north": "GREAVE_FRONT", "up": "DARK_EDGE_TRIM", "down": "DARK_EDGE_TRIM", outer_f: "STEEL_DARK", inner_f: "STEEL_DARK"}
            ),
            make_centered_cube(
                [cx + s * 0.58, 3.68, -3.28], [0.42, 2.82, 0.28], "DORSAL_SPINE",
                rot=[-8.0, 0.0, 0.0],
                face_mats={"north": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 0.66, 0.50, -0.15], [5.16, 0.98, 6.10], "OBS_DEEP",
                face_mats={"down": "BOOT_SOLE", "north": "DARK_EDGE_TRIM", outer_f: "DARK_EDGE_TRIM", "south": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 0.66, 1.60, +3.14], [2.20, 1.65, 0.72], "ELBOW_SPIKE",
                rot=[+18.0, 0.0, 0.0],
                face_mats={"south": "DORSAL_SPINE", "up": "DARK_EDGE_TRIM"}
            ),
            make_centered_cube(
                [cx + s * 0.62, 1.42, -3.16], [4.48, 1.88, 0.98], "STEEL_DARK",
                rot=[+10.0, 0.0, 0.0],
                face_mats={"up": "GREAVE_FRONT", "north": "GREAVE_FRONT", outer_f: "STEEL_DARK"}
            ),
        ]
        toe_specs = [
            (cx + s * 0.55 - 1.38, 1.02, -3.60, -1.65, -4.90, 0.82),
            (cx + s * 0.55,        1.08, -3.68,  0.00, -5.30, 0.92),
            (cx + s * 0.55 + 1.38, 1.02, -3.60, +1.65, -4.90, 0.82),
        ]
        for tx0, ty0, tz0, dx_out, tz1, w in toe_specs:
            p0 = (tx0, ty0, tz0)
            p1 = (tx0 + (dx_out - (tx0 - (cx + s * 0.55))) * 0.20, ty0 - 0.16, tz0 - 0.68)
            p2 = (cx + s * 0.55 + dx_out, 0.24, tz1)
            cubes.append(make_segment_cube(p0, p1, w, w * 0.90, "STEEL_DARK", pad=0.22, face_mats={"up": "DARK_EDGE_TRIM"}))
            cubes.append(make_segment_cube(p1, p2, w * 0.68, w * 0.64, "CLAW_BLOOD", pad=0.16, face_mats=claw_faces))
        return cubes

    rboot_cubes = build_knight_boot(-1.0)
    lboot_cubes = build_knight_boot(+1.0)

    bones = [
        {"name": "bipedHead", "pivot": [0, 24, 0]},
        {"name": "armorHead", "parent": "bipedHead", "pivot": [0, 24, 0], "cubes": head_cubes},
        {"name": "horn_r",    "parent": "armorHead", "pivot": [-3.85, 31.55, -2.35], "cubes": horn_r_cubes},
        {"name": "horn_l",    "parent": "armorHead", "pivot": [+3.85, 31.55, -2.35], "cubes": horn_l_cubes},

        {"name": "bipedBody",        "pivot": [0, 24, 0]},
        {"name": "armorBody",        "parent": "bipedBody",  "pivot": [0, 24, 0],     "cubes": body_cubes},
        {"name": "chest_core_heart", "parent": "armorBody",  "pivot": [0, heart_y, heart_z], "cubes": chest_core_heart_cubes},
        {"name": "tabard_front",     "parent": "armorBody",  "pivot": [0, 11.5, -3.35], "cubes": tabard_front_cubes},
        {"name": "cape_upper",       "parent": "armorBody",  "pivot": [0, 22.3, +3.40], "cubes": cape_upper_cubes},
        {"name": "cape_mid",         "parent": "cape_upper", "pivot": [0, 14.4, +5.05], "cubes": cape_mid_cubes},
        {"name": "cape_lower",       "parent": "cape_mid",   "pivot": [0, 7.0,  +7.30], "cubes": cape_lower_cubes},

        {"name": "wing_r_upper", "parent": "armorBody",    "pivot": list(wing_pt(-1.0,  0.0, 21.6)), "cubes": wing_r_upper},
        {"name": "wing_r_mid",   "parent": "wing_r_upper", "pivot": list(wing_pt(-1.0,  6.4, 26.0)), "cubes": wing_r_mid},
        {"name": "wing_r_tip",   "parent": "wing_r_mid",   "pivot": list(wing_pt(-1.0, 13.4, 29.6)), "cubes": wing_r_tip},

        {"name": "wing_l_upper", "parent": "armorBody",    "pivot": list(wing_pt(+1.0,  0.0, 21.6)), "cubes": wing_l_upper},
        {"name": "wing_l_mid",   "parent": "wing_l_upper", "pivot": list(wing_pt(+1.0,  6.4, 26.0)), "cubes": wing_l_mid},
        {"name": "wing_l_tip",   "parent": "wing_l_mid",   "pivot": list(wing_pt(+1.0, 13.4, 29.6)), "cubes": wing_l_tip},

        # Tay giáp tách 2 khớp khuỷu chuẩn `GeoArmorElbowSync` (pivot khuỷu `[±5.0, 18.0, 0.0]`)
        {"name": "bipedRightArm",     "pivot": [-5, 22, 0]},
        {"name": "armorRightArm",     "parent": "bipedRightArm", "pivot": [-5.0, 22.0, 0.0], "cubes": rarm_cubes},
        {"name": "armorRightForearm", "parent": "armorRightArm", "pivot": [-5.0, 18.0, 0.0], "rotation": [0.0, 0.0, 0.0], "cubes": rforearm_cubes},

        {"name": "bipedLeftArm",      "pivot": [5, 22, 0]},
        {"name": "armorLeftArm",      "parent": "bipedLeftArm",  "pivot": [5.0, 22.0, 0.0], "cubes": larm_cubes},
        {"name": "armorLeftForearm",  "parent": "armorLeftArm",  "pivot": [5.0, 18.0, 0.0], "rotation": [0.0, 0.0, 0.0], "cubes": lforearm_cubes},

        {"name": "bipedRightLeg",  "pivot": [-2, 12, 0]},
        {"name": "armorRightLeg",  "parent": "bipedRightLeg", "pivot": [-2, 12, 0], "cubes": rleg_cubes},
        {"name": "armorRightBoot", "parent": "bipedRightLeg", "pivot": [-2, 12, 0], "cubes": rboot_cubes},

        {"name": "bipedLeftLeg",   "pivot": [2, 12, 0]},
        {"name": "armorLeftLeg",   "parent": "bipedLeftLeg",  "pivot": [2, 12, 0], "cubes": lleg_cubes},
        {"name": "armorLeftBoot",  "parent": "bipedLeftLeg",  "pivot": [2, 12, 0], "cubes": lboot_cubes},
    ]

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.nightmare_armor",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 4.2,
                    "visible_bounds_height": 3.8,
                    "visible_bounds_offset": [0.0, 1.4, 0.3],
                },
                "bones": bones,
            }
        ],
    }
    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    out = ASSETS / "geo" / "armor" / "nightmare_armor.geo.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    print(f"GEO_OK: {out} ({len(bones)} bones, {total_cubes} cubes, 128x128 1:1 UV, sleek dark-magic)")
    return geo, total_cubes


def build_nightmare_armor_animations():
    anims = {
        "animation.nightmare_armor.idle": {
            "loop": True,
            "animation_length": 2.0,
            "bones": {},
        }
    }
    out = ASSETS / "animations" / "armor" / "nightmare_armor.animation.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"format_version": "1.8.0", "animations": anims}, indent=2), encoding="utf-8")
    print(f"ANIM_OK: {out}")


def build_nightmare_armor_texture_128():
    verify_uv_and_padding()
    diff = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
    glow = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)

    # BẢNG MÀU NIGHTMARE KNIGHT v6 — ĐEN THAN SÂU & ĐỎ HUYẾT (XÓA HOÀN TOÀN BẠC SÁNG #7A7E8A!):
    # - Đen Than Sâu (#141318 = "1") & Đỏ Huyết Sẫm (#4A0B12 = "x"): viền mép ngoài & khe rãnh giữa các lớp giáp xếp tầng!
    # - Thép Đen Nền (#1C1B22 = "2"): chuyển mượt từ mép tối lên vùng lồi.
    # - Xám Tím Than Tối (#2B2933 = "3") & Lồi Mềm (#383543 = "4"): đánh sáng nhẹ mặt lồi giữa từng tấm giáp (giảm ~40% độ sáng so với bạc cũ!).
    # - Chuyển Sắc Đỏ Thẫm Loang (#7A121B = "g"): tỏa quầng mềm quanh các đường cổ ngữ đỏ rực (lưng mũ, giáp vai, cẳng tay)!
    P = {
        ".": (0, 0, 0, 0),

        # Lớp 1: Đổ bóng khối 3D tự nhiên (Tối ở mép & khe -> Sáng mềm ở mặt lồi giữa!)
        "0": (12, 11, 15, 255),      # #0C0B0F Khe sâu tuyệt đối
        "1": (20, 19, 24, 255),      # #141318 ĐEN THAN SÂU CHUẨN (viền & rãnh!)
        "2": (29, 28, 35, 255),      # #1D1C23 Thép đen trung gian
        "3": (43, 41, 51, 255),      # #2B2933 XÁM TÍM THAN TỐI CHUẨN (đánh sáng lồi giữa tấm giáp!)
        "4": (56, 53, 66, 255),      # #383542 Đỉnh lồi mềm (tối hơn 50%+ so với bạc cũ!)
        "5": (70, 66, 82, 255),      # #464252 Điểm sáng mảnh đỉnh sống gai / mũi nhọn

        # Lớp 2: Đỏ Huyết Sẫm & Quầng Chuyển Sắc Cổ Ngữ (hòa quyện tự nhiên vào giáp đen!)
        "x": (74, 11, 18, 255),      # #4A0B12 ĐỎ HUYẾT SẪM CHUẨN (viền cạnh & khe rãnh xếp tầng!)
        "d": (92, 13, 21, 255),      # #5C0D15 Đỏ huyết bóng đổ
        "g": (122, 18, 27, 255),     # #7A121B CHUYỂN SẮC ĐỎ THẪM LOANG QUANH CỔ NGỮ!
        "D": (139, 21, 30, 255),     # #8B151E Giáp lót đỏ thẫm (mặt trong vai, bụng, cổ chân)
        "u": (166, 26, 38, 255),     # #A61A26 Gờ sáng vải/giáp lót đỏ thẫm

        # Sừng cừu & vuốt đỏ huyết
        "h": (74, 11, 18, 255),      # #4A0B12
        "H": (126, 20, 32, 255),
        "R": (178, 34, 48, 255),
        "T": (214, 62, 76, 255),

        # Cổ ngữ & Ngọc phát sáng đỏ rực (PHÁT SÁNG khi emissive=True; quầng `g` loang dịu!)
        "e": (174, 22, 34, 255),
        "E": (228, 30, 46, 255),
        "G": (255, 86, 94, 255),
        "P": (255, 202, 192, 255),

        # Áo choàng & khố đỏ hoàng gia
        "c": (62, 9, 16, 255),
        "C": (112, 16, 28, 255),
        "M": (158, 26, 42, 255),
        "L": (192, 40, 56, 255),

        # Màng cánh dơi đỏ rách
        "w": (74, 13, 22, 255),
        "W": (122, 26, 38, 255),
        "m": (162, 44, 58, 255),

        # Xương sườn & móng kẹp lồng ngực (tối huyền bí, không bạc chói!)
        "b": (52, 38, 36, 255),
        "B": (82, 62, 58, 255),
        "I": (114, 88, 82, 255),
        "S": (58, 54, 68, 255),      # Kim loại tím than tối (thay bạc sáng cho móng sườn!)
        "Y": (82, 77, 94, 255),      # Điểm sáng dịu cho móng kẹp tim

        # Giáp xích ống tay
        "a": (15, 14, 19, 255),
        "A": (25, 24, 30, 255),
        "v": (38, 36, 45, 255),

        # Trái Tim Nightmare Core (#7F1C26 -> #B82934 -> #FFA28A -> #FFE0D4)
        "k": (127, 28, 38, 255),
        "K": (184, 41, 52, 255),
        "q": (232, 74, 86, 255),
        "Q": (255, 162, 138, 255),
        "F": (255, 224, 212, 255),
    }

    GLOW_CHARS = {
        # Trái tim Nightmare Core
        "k": (132, 20, 34, 175),
        "K": (205, 38, 52, 225),
        "q": (245, 78, 90, 245),
        "Q": (255, 168, 144, 255),
        "F": (255, 232, 220, 255),
        # Quầng đỏ thẫm #7A121B loang nhẹ quanh cổ ngữ + Lõi cổ ngữ & ngọc vai rực đỏ!
        "g": (122, 18, 27, 110),     # Loang dịu tự nhiên hòa vào nền giáp đen!
        "e": (184, 24, 36, 205),
        "E": (242, 36, 52, 245),
        "G": (255, 92, 100, 255),
        "P": (255, 214, 204, 255),
    }

    def paint(key: str, rows, emissive: bool = False):
        x0, y0, w, h = REG[key]
        assert len(rows) == h, f"{key}: expected {h} rows, got {len(rows)}"
        for y, row in enumerate(rows):
            assert len(row) == w, f"{key} row {y}: expected {w} chars, got {len(row)}"
            for x, ch in enumerate(row):
                diff[y0 + y, x0 + x] = P[ch]
                if emissive and ch in GLOW_CHARS:
                    glow[y0 + y, x0 + x] = GLOW_CHARS[ch]

    # ==================== HÀNG 0: MŨ + VẬT LIỆU NỀN (ĐỔ BÓNG LỒI MỀM #2B2933, MÉP #141318 & #4A0B12!) ====================
    paint("HELM_TOP", [
        "111xx111",
        "12233221",
        "12344321",
        "x344443x",
        "x344443x",
        "12344321",
        "12233221",
        "111xx111",
    ])
    paint("HELM_BACK", [
        "111xx111",
        "12233221",
        "12333321",
        "12344321",
        "12344321",
        "12333321",
        "11222211",
        "011xx110",
    ])
    paint("HELM_SIDE", [
        "111xx111",
        "12333221",
        "12343211",
        "12343211",
        "12333211",
        "11232111",
        "11222110",
        "011xx100",
    ])
    paint("HELM_BROW", [
        "11233211",
        "12344321",
        "12233221",
        "x11xx11x",
    ])
    paint("CHEEK_GUARD", [
        "1231",
        "1342",
        "1231",
        "x11x",
    ])
    paint("CROWN_CREST", [
        "1341",
        "1341",
        "1231",
        "x12x",
    ])

    paint("STEEL_DARK",    ["1121", "1232", "1221", "0110"])
    paint("STEEL_MID",     ["1231", "2342", "1231", "1121"])
    paint("STEEL_BRIGHT",  ["2342", "3453", "2342", "1231"])
    paint("STEEL_BEVEL",   ["1341", "2342", "1231", "x11x"])
    paint("OBS_DEEP",      ["0110", "1111", "0110", "0000"])
    paint("HORN_BASE",     ["HHHh", "hHHh", "hhhh", "hhHh"])
    paint("HORN_MID",      ["RRRH", "HRRH", "hHHh", "HRRH"])
    paint("HORN_TIP",      ["TTTR", "RRTR", "HRRH", "HHRH"])
    paint("RUBY_CLASP",    ["gEEg", "EGPE", "EGGE", "gEEg"], emissive=True)
    paint("CLAW_BLOOD",    ["TTRH", "RRHh", "HHhh", "hh00"])
    paint("WING_BONE",     ["0121", "1232", "0121", "0010"])
    paint("WING_JOINT",    ["1231", "2342", "1231", "0120"])
    paint("RIB_BONE",      ["bBBI", "BIIB", "bBBb", "0bb0"])
    paint("ARM_STRAP_RED", ["xDDx", "DuuD"])
    paint("ARM_CAP",       ["aaaa", "aAAa", "aAAa", "aaaa"])
    paint("BACK_CLASP", [
        "123321",
        "134431",
        "x2332x",
        "1x33x1",
        "012210",
        "00xx00",
    ])
    paint("BELT_BUCKLE",   ["1341", "x23x", "xggx", "0110"])
    paint("SPIKE_METAL",   ["1234", "1233", "1123", "0112"])
    paint("CORE_HEART_OUTER", [
        "kKKk",
        "KqqK",
        "KqQK",
        "KqQK",
        "KqqK",
        "kKKk",
    ], emissive=True)
    paint("CORE_HEART_INNER", [
        "KqqK",
        "qQQq",
        "QFFQ",
        "QFFQ",
        "qQQq",
        "KqqK",
    ], emissive=True)
    paint("CORE_HEART_GLOW", [
        "qQQq",
        "QFFQ",
        "QFFQ",
        "qQQq",
    ], emissive=True)
    paint("RIB_CLAW_SILVER", [
        "SYY4",
        "YSY4",
        "SSY3",
        "2SS2",
    ])
    paint("EMPTY_TRANS", ["."])

    # ==================== HÀNG 1: NGỰC, LƯNG, TAY, ĐAI, ĐÙI, ỦNG ====================
    paint("CHEST_FRONT", [
        "11233211",
        "12000021",
        "100kk001",
        "10kKKk01",
        "10kKqK01",
        "10kKqK01",
        "10kKKk01",
        "100kk001",
        "11000011",
        "1xxggxx1",
        "11233211",
        "01111110",
    ], emissive=True)
    paint("CHEST_BACK", [
        "11233211",
        "12344321",
        "12333321",
        "x234432x",
        "12033021",
        "12344321",
        "x233332x",
        "12033021",
        "12344321",
        "12233221",
        "1xxggxx1",
        "011xx110",
    ])
    paint("CHEST_SIDE", [
        "1231", "1341", "1231", "1221",
        "1231", "0110", "bBBI", "0110",
        "bBBI", "0xx0", "xDDx", "0110",
    ])
    paint("CHEST_CHEVRON", [
        "123321",
        "134431",
        "134431",
        "123321",
        "x2332x",
        "01xx10",
    ])
    paint("PAULDRON_TOP",   ["123321", "234432", "234432", "123321", "122221", "x1xx1x"])
    paint("PAULDRON_OUT",   ["123321", "234432", "234432", "123321", "122221", "x1xx1x"])
    paint("PAULDRON_FRONT", ["123321", "234432", "234432", "123321", "122221", "x1xx1x"])
    paint("ARM_SLEEVE", [
        "aAAa", "avva", "aAAa", "avva",
        "aAAa", "a33a", "aAAa", "avva",
        "aAAa", "avva", "aaaa",
    ])
    paint("GAUNTLET_OUT",   ["123321", "234432", "234432", "123321", "x1gg1x", "11xx11"])
    paint("GAUNTLET_FRONT", ["123321", "234432", "234432", "123321", "x1gg1x", "11xx11"])
    paint("WAIST_BELT", [
        "1123443211",
        "x1xg22gx1x",
    ])
    paint("WAIST_RIBS", [
        "0bB11Bb0",
        "bBI00IBb",
        "0bB11Bb0",
        "bBI00IBb",
    ])
    paint("THIGH_FRONT", ["1221", "1331", "2342", "1331", "1231", "1221", "1121", "x11x"])
    paint("THIGH_SIDE",  ["1221", "1331", "2342", "1331", "1231", "1221", "1121", "x11x"])
    paint("THIGH_BACK",  ["1121", "1231", "1231", "1221", "1231", "1121", "1111", "0110"])
    paint("HIP_TASSET",  ["1231", "1341", "2342", "1231", "x11x"])
    paint("KNEE_GUARD",  ["1331", "2342", "1231", "x11x"])
    paint("BOOT_CUFF",   ["123321", "xggDDx", "11xx11"])
    paint("BOOT_FRONT",  ["12321", "13431", "13431", "12321", "12221", "x111x"])
    boot_side_r = ["12321", "13431", "13431", "12321", "11221", "x111x"]
    paint("BOOT_SIDE_R", boot_side_r)
    paint("BOOT_SIDE_L", [row[::-1] for row in boot_side_r])
    paint("BOOT_BACK",   ["12321", "13431", "12321", "12221", "11211", "x111x"])
    paint("BOOT_SOLE",   ["01110", "12321", "12321", "12221", "01110"])

    # ==================== HÀNG 4 & 5: BẢNG MÀU ĐEN THAN #141318 + LỒI TÍM THAN #2B2933 + CỔ NGỮ LOANG ĐỎ #7A121B! ====================
    # 1. MẶT SAU MŨ (16x14): Viền đen than #141318 & đỏ huyết #4A0B12, lồi mềm #2B2933, 2 cổ ngữ đỏ rực có quầng #7A121B loang tự nhiên!
    paint("HELM_BACK_RUNE", [
        "111111xxxx111111",
        "1233321001233321",
        "123gEg1001gEg321",
        "12geGe1001eGeg21",
        "123gEg1001gEg321",
        "12gEgE1001EgEg21",
        "123gPg1001gPg321",
        "123gGg1001gGg321",
        "12geEg1001gEeg21",
        "123gEg1001gEg321",
        "123geg1001geg321",
        "1223321001233221",
        "1122221001222211",
        "x11111xxxx11111x",
    ], emissive=True)

    # 2. MŨI MŨ NHỌN CHỮ V (10x6): Đánh sáng lồi mềm #2B2933 ở giữa, tối dần ra mép đen than #141318 & đỏ huyết #4A0B12!
    paint("HELM_BROW_V", [
        "1112222111",
        "1233443321",
        "1234444321",
        "1223443221",
        "x12233221x",
        "0x11xx11x0",
    ])

    # 3. TẤM CHE GÒ MÁ VÁT CHÉO (6x8): Mềm mại không khung bạc, ánh lồi #2B2933 giữa bản giáp + chỉ đỏ huyết ẩn!
    paint("CHEEK_BEVEL", [
        "112211",
        "1233x1",
        "1343x1",
        "1343x1",
        "1232x1",
        "123221",
        "x1221x",
        "0x11x0",
    ])

    # 4. SỐNG GAI LƯNG MŨ (6x8): Gốc đen than #141318 -> sống lồi #2B2933/#383542 -> chỉ đỏ huyết ẩn #4A0B12!
    paint("DORSAL_SPINE", [
        "11234x",
        "122344",
        "12334x",
        "122344",
        "12334x",
        "122334",
        "01223x",
        "011221",
    ])

    # 5. BA TẦNG GIÁP VAI XẾP LỚP (ĐỔ BÓNG LỒI TỰ NHIÊN #2B2933 + KHE ĐỎ HUYẾT #4A0B12 + CỔ NGỮ LOANG #7A121B!)
    paint("PAULDRON_TIER1", [
        "1122332211",
        "1234444321",
        "1234444321",
        "1223333221",
        "x11222211x",
        "xxxxxxxxxx",
    ])
    # Tầng 2 (giữa vai, 12x10): CỔ NGỮ ĐỎ RỰC với QUẦNG CHUYỂN SẮC ĐỎ THẪM #7A121B (`g`) loang nhẹ vào nền giáp đen than!
    paint("PAULDRON_TIER2_RUNE", [
        "111223322111",
        "12333gg33321",
        "1233geEg3321",
        "12geEggeEg21",
        "123gEGPGg321",
        "1233gEGg3321",
        "12geEggeEg21",
        "1233geEg3321",
        "11222gg22211",
        "x111xxxx111x",
    ], emissive=True)
    paint("PAULDRON_FRONT_RUNE", [
        "111223322111",
        "12333gg33321",
        "1233geEg3321",
        "12geEGPeg321",
        "1233gEeg3321",
        "123geggeg321",
        "112223322211",
        "x111xxxx111x",
    ], emissive=True)
    paint("PAULDRON_TIER3", [
        "xxxxxxxxxx",
        "1233443321",
        "1234444321",
        "1233443321",
        "1122332211",
        "x111xx111x",
    ])
    paint("PAULDRON_INNER", [
        "11xx11",
        "xggDDx",
        "xgDDgx",
        "xDuuDx",
        "xDggDx",
        "xgDDgx",
        "xggDDx",
        "11xx11",
    ])
    # Viên ngọc vai đỏ rực trong viền đen than & đỏ huyết sẫm (không còn viền bạc sáng!)
    paint("PAULDRON_GEM", [
        "11xx11",
        "xgEEgx",
        "xEGPGx",
        "xEGGEx",
        "xgEEgx",
        "11xx11",
    ], emissive=True)

    # Nẹp viền tối thanh thoát (Đen than #141318 + Đỏ huyết sẫm #4A0B12 + gờ lồi tím than #2B2933 — 0% bạc sáng!)
    paint("DARK_EDGE_TRIM", [
        "1231",
        "x34x",
        "1231",
        "0xx0",
    ])
    paint("CRIMSON_UNDER", [
        "xggDDx",
        "xgDDgx",
        "gDuuDg",
        "xgDDgx",
        "xDxxDx",
        "xggDDx",
    ])

    # 6. TẤM CHẮN CẲNG TAY (8x10) & BAO TAY (8x8): Đổ bóng lồi #2B2933 + CỔ NGỮ ĐỎ PHÁT SÁNG LOANG QUẦNG #7A121B!
    paint("VAMBRACE_SHIELD", [
        "11233211",
        "123gg321",
        "12gEeg21",
        "123gGg21",
        "12gEPg21",
        "123gEg21",
        "12gEeg21",
        "123gg321",
        "x123321x",
        "0x1xx1x0",
    ], emissive=True)
    paint("GAUNTLET_TRIMMED", [
        "11233211",
        "123gg321",
        "12gEGg21",
        "123gEg21",
        "123gg321",
        "12344321",
        "xggDDggx",
        "111xx111",
    ], emissive=True)

    # Gai vai & gai khuỷu tay (6x8): Đen than #141318 -> sống lồi #2B2933/#383542 -> lưỡi đỏ huyết #4A0B12
    paint("ELBOW_SPIKE", [
        "11234x",
        "122344",
        "12334x",
        "122344",
        "12334x",
        "122334",
        "01223x",
        "011221",
    ])

    # Đai bụng đỏ huyết sẫm #4A0B12 -> #7A121B
    paint("ABDOMEN_CRIMSON", [
        "111xxxx111",
        "xggDDggDDx",
        "xDDx33xDDx",
        "xggDDggDDx",
        "xDDx22xDDx",
        "111xxxx111",
    ])

    # Khiên đầu gối nhọn chữ V (Poleyn 10x10): Đổ bóng lồi mềm #2B2933/#383542 ở giữa, viền đen than #141318 & đỏ huyết #4A0B12!
    paint("POLEYN_KNEE", [
        "1112332111",
        "1233443321",
        "1234444321",
        "1234554321",
        "1234444321",
        "1223443221",
        "x12333321x",
        "0x123321x0",
        "00x1221x00",
        "000xxxx000",
    ])

    # Cổ chân đỏ huyết sẫm #4A0B12 -> #7A121B nối gối -> ủng
    paint("ANKLE_CRIMSON", [
        "11xxxx11",
        "xgDuuDgx",
        "xDD33DDx",
        "xgDuuDgx",
        "xDDxxDDx",
        "11xxxx11",
    ])

    # Ống chân ủng & Đùi: Đánh sáng lồi mềm #2B2933 ở giữa, rãnh viền đen than #141318 & đỏ huyết #4A0B12 (0% khung bạc!)
    paint("GREAVE_FRONT", [
        "11233211",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12233221",
        "12233221",
        "11233211",
        "x11xx11x",
    ])
    greave_side_r = [
        "11233211",
        "1xggDDx1",
        "12343221",
        "12344321",
        "12344321",
        "12343211",
        "12233211",
        "11232111",
        "11222111",
        "x11xx11x",
    ]
    paint("GREAVE_SIDE_R", greave_side_r)
    paint("GREAVE_SIDE_L", [row[::-1] for row in greave_side_r])
    paint("THIGH_PLATE", [
        "11233211",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12233221",
        "12344321",
        "12233221",
        "xggDDggx",
        "111xx111",
    ])

    # ==================== HÀNG 2: 6 TẤM MÀNG CÁNH DƠI ĐỎ HUYẾT RÁCH ====================
    def arch(t, ta, ya, tb, yb, lift):
        u = max(0.0, min(1.0, (t - ta) / max(1e-5, tb - ta)))
        return ya + (yb - ya) * u + lift * 4.0 * u * (1.0 - u)

    def build_wing_mem_rows(w: int, h: int, t0: float, t1: float, y0: float, y1: float, top_fn, bot_fn, holes):
        rows = []
        for r in range(h):
            y = y1 - (r + 0.5) / h * (y1 - y0)
            chars = []
            for c in range(w):
                t = t1 - (c + 0.5) / w * (t1 - t0)
                yt = top_fn(t)
                yb = bot_fn(t)
                tatter = 0.75 if ((c * 5 + 1) % 3 == 0) else 0.0
                if (yb + tatter) <= y <= yt:
                    in_hole = any((c - hc) ** 2 + (r - hr) ** 2 <= rad2 for hc, hr, rad2 in holes)
                    if in_hole:
                        chars.append(".")
                    else:
                        d_top = yt - y
                        d_bot = y - (yb + tatter)
                        span = max(1.0, yt - (yb + tatter))
                        v_frac = d_top / span
                        edge_dist = min(c, w - 1 - c)
                        if d_top < 1.35 or d_bot < 1.05 or edge_dist == 0:
                            chars.append("w")
                        elif 0.22 <= v_frac <= 0.68 and edge_dist >= 2:
                            chars.append("m")
                        else:
                            chars.append("W")
                else:
                    chars.append(".")
            rows.append("".join(chars))
        return rows

    mem_inner_r = build_wing_mem_rows(
        10, 16, 0.0, 6.50, 12.40, 26.20,
        top_fn=lambda t: 21.60 + (26.00 - 21.60) * min(1.0, max(0.0, t / 6.40)),
        bot_fn=lambda t: arch(t, 0.0, 14.50, 6.10, 12.40, lift=2.90) if t <= 6.10 else 12.40 + (t - 6.10) * 0.5,
        holes=[(4.2, 8.8, 0.7)],
    )
    mem_mid_r = build_wing_mem_rows(
        12, 20, 5.80, 14.00, 11.70, 29.90,
        top_fn=lambda t: 26.00 + (29.60 - 26.00) * min(1.0, max(0.0, (t - 6.40) / (13.40 - 6.40))),
        bot_fn=lambda t: (
            arch(t, 6.10, 12.40, 10.20, 11.80, lift=3.40)
            if t <= 10.20
            else arch(t, 10.20, 11.80, 14.40, 12.60, lift=3.50)
        ),
        holes=[(3.5, 11.2, 0.8), (8.2, 9.4, 0.7)],
    )
    mem_outer_r = build_wing_mem_rows(
        12, 18, 13.30, 21.90, 13.40, 29.80,
        top_fn=lambda t: 29.60 + (25.40 - 29.60) * min(1.0, max(0.0, (t - 13.40) / (21.80 - 13.40))),
        bot_fn=lambda t: (
            arch(t, 14.40, 12.60, 18.80, 15.20, lift=3.10)
            if t <= 18.80
            else (15.20 + (25.40 - 15.20) * (max(0.0, min(1.0, (t - 18.80) / (21.80 - 18.80))) ** 0.75))
        ),
        holes=[(5.5, 9.2, 0.9), (8.4, 12.0, 0.6)],
    )
    paint("WING_MEM_INNER_R", mem_inner_r)
    paint("WING_MEM_MID_R",   mem_mid_r)
    paint("WING_MEM_OUTER_R", mem_outer_r)
    paint("WING_MEM_INNER_L", [row[::-1] for row in mem_inner_r])
    paint("WING_MEM_MID_L",   [row[::-1] for row in mem_mid_r])
    paint("WING_MEM_OUTER_L", [row[::-1] for row in mem_outer_r])

    # ==================== HÀNG 3: ÁO CHOÀNG ĐỎ HOÀNG GIA & KHỐ ĐỎ RÁCH ====================
    paint("CAPE_UPPER", [
        "..cCMLLMCMc.",
        "..cCMLLMCMc.",
        ".cCMcMLcMLMc",
        ".cCMcMLcMLMc",
        ".cCMcMLcMLMc",
        ".cCMcMLcMLMc",
        "cCMcCMLcMLMc",
        "cCMcCMLcMLMc",
        "cCMcCMLcMLMc",
        "cCMcCMLcMLMc",
        "cCMcCMLcMLMc",
        "cCMcCMLcMLMc",
    ])
    paint("CAPE_MID", [
        ".cCMcCMLcMLMc.",
        ".cCMcCMLcMLMc.",
        ".cCMcCMLcMLMc.",
        ".cCMcCMLcMLMc.",
        "cCMcCMLcCMLcMc",
        "cCMcCMLcCMLcMc",
        "cCMcCMLcCMLcMc",
        "cCMcCMLcCMLcMc",
        "cCMcCMLcCMLcMc",
        "cCMcCMLcCMLcMc",
        "cCMcCMLcCMLcMc",
        "cCMcCMLcCMLcMc",
    ])
    paint("CAPE_LOWER", [
        ".cCMcCMLcCMLcMc.",
        ".cCMcCMLcCMLcMc.",
        "cCMcCMLcCMLcCMMc",
        "cCMcCMLcCMLcCMMc",
        "cCMcCMLcCMLcCMMc",
        "cCMcCMLcCMLcCMMc",
        "cCMcCMLcCMLcCMMc",
        "cCM.CMLcCMLc.MMc",
        "cCMcCMLcCMLcCMMc",
        "cC.cCM.cCM.cCM.c",
        "cC.cC..cC..cC..c",
        "c..cC..c...cC..c",
        "c..c...c....c...",
        ".......c........",
    ])
    paint("TABARD_FRONT", [
        "cCMLLMCM",
        "cCMcMLMc",
        "cCMcMLMc",
        "cCMcMLMc",
        "cCMcMLMc",
        "cCMcMLMc",
        "cCMcMLMc",
        "cCMcMLMc",
        "cCMcMLMc",
        ".CMcMLM.",
        ".CMcMLM.",
        ".C.cML.c",
        ".C.cM..c",
        "...c....",
    ])

    for k in (
        "WING_MEM_INNER_R", "WING_MEM_MID_R", "WING_MEM_OUTER_R",
        "WING_MEM_INNER_L", "WING_MEM_MID_L", "WING_MEM_OUTER_L",
        "CAPE_UPPER", "CAPE_MID", "CAPE_LOWER", "TABARD_FRONT",
    ):
        x0, y0, w, h = REG[k]
        sub_a = diff[y0:y0 + h, x0:x0 + w, 3]
        assert np.all((sub_a == 0) | (sub_a == 255)), f"Non-binary alpha in {k}"
        pad = diff[y0 - 2:y0 + h + 2, x0 - 2:x0 + w + 2, 3].copy()
        pad[2:2 + h, 2:2 + w] = 0
        assert not np.any(pad != 0), f"Non-zero padding around {k}"

    out_dir = ASSETS / "textures" / "armor"
    out_dir.mkdir(parents=True, exist_ok=True)
    Image.fromarray(diff, "RGBA").save(out_dir / "nightmare_armor.png")
    Image.fromarray(glow, "RGBA").save(out_dir / "nightmare_armor_glowmask.png")
    glow_px = int(np.sum(glow[:, :, 3] > 0))
    print(f"TEX_ARMOR_OK: {out_dir / 'nightmare_armor.png'} ({TEX_W}x{TEX_H} 1:1 pixel-art, total glowTexels={glow_px})")
    return diff.astype(np.float32), glow.astype(np.float32)


def update_armor_item_icons():
    PAL = {
        ".": (0, 0, 0, 0),
        "0": (12, 11, 15, 255),
        "1": (20, 19, 24, 255),      # #141318 đen than sâu
        "2": (29, 28, 35, 255),
        "3": (43, 41, 51, 255),      # #2B2933 xám tím than tối
        "4": (58, 54, 68, 255),
        "x": (74, 11, 18, 255),      # #4A0B12 đỏ huyết sẫm
        "g": (122, 18, 27, 255),     # #7A121B đỏ thẫm loang
        "h": (78, 12, 20, 255),
        "H": (140, 22, 34, 255),
        "R": (204, 38, 52, 255),
        "E": (244, 38, 54, 255),
        "c": (66, 9, 16, 255),
        "C": (118, 17, 28, 255),
        "M": (166, 28, 44, 255),
        "Q": (255, 162, 138, 255),
    }
    SPRITES = {
        "nightmare_helmet": [
            "................",
            "..0RR0.040.0RR0.",
            ".0RHR0134310RHR0",
            ".0H00123432100H0",
            ".0h01234443210h0",
            "..00x2334332x00.",
            "...0x3204023x0..",
            "...0130.3.0310..",
            "...013x...x310..",
            "...0121...1210..",
            "...0x20...02x0..",
            "....00.....00...",
            "................",
            "................",
            "................",
            "................",
        ],
        "nightmare_chestplate": [
            ".04..........40.",
            ".0340......0430.",
            "0x34310..01343x0",
            "01gE31x00x13Eg10",
            ".0xxxg3RR3gxxx0.",
            "..0134RQQ4R310..",
            "..0C14RQQ4R1C0..",
            "..0CM34RR43MC0..",
            "..0CM0xggx0MC0..",
            "..0CM013310MC0..",
            "..0CM0xggx0MC0..",
            "..0cC013310Cc0..",
            "..0cC00MM00Cc0..",
            "..0c.00MM00.c0..",
            "...0...00...0...",
            "................",
        ],
        "nightmare_leggings": [
            "................",
            "..000000000000..",
            ".013331gg133310.",
            ".01343xMMx34310.",
            ".013420MM024310.",
            ".012310CM013210.",
            ".012300CM003210.",
            ".0x320.CM.023x0.",
            ".01430.CM.03410.",
            ".01320.cC.02310.",
            ".00x00.c..00x00.",
            ".01320....02310.",
            ".01210....01210.",
            "..000......000..",
            "................",
            "................",
        ],
        "nightmare_boots": [
            "................",
            "................",
            "................",
            "..0xx0....0xx0..",
            ".0xggx0..0xggx0.",
            ".013310..013310.",
            ".013410..014310.",
            ".013410..014310.",
            ".012310..013210.",
            "0x23310..01332x0",
            "0R23210..01232R0",
            "0RH2210..0122HR0",
            "0h00000..00000h0",
            "................",
            "................",
            "................",
        ],
    }
    tex_dir = ASSETS / "textures" / "item"
    tex_dir.mkdir(parents=True, exist_ok=True)
    for name, rows in SPRITES.items():
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = im.load()
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                px[x, y] = PAL[ch]
        im.save(tex_dir / f"{name}.png")
    print("ICONS_OK: Updated 4 Nightmare Knight Armor v6 16x16 icons")


def bedrock_rot_matrix(rot_deg):
    rx = -math.radians(rot_deg[0])
    ry = +math.radians(rot_deg[1])
    rz = -math.radians(rot_deg[2])
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]], dtype=np.float64)
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]], dtype=np.float64)
    return Rz @ Ry @ Rx


def build_steve_body_faces():
    faces = []

    def add_box(bmin, bmax, rgb):
        x0, y0, z0 = bmin
        x1, y1, z1 = bmax
        corners = np.array([
            [x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0],
            [x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1],
        ], dtype=np.float64)
        for idxs in ([0, 1, 2, 3], [5, 4, 7, 6], [4, 0, 3, 7], [1, 5, 6, 2], [3, 2, 6, 7], [4, 5, 1, 0]):
            faces.append((corners[idxs], None, rgb))

    add_box((-4.0, 24.0, -4.0), (4.0, 32.0, 4.0), (190, 152, 130))
    add_box((-4.02, 29.8, -4.02), (4.02, 32.02, 4.02), (62, 40, 26))
    add_box((-3.0, 27.0, -4.05), (-2.0, 28.0, -3.98), (244, 246, 250))
    add_box((-2.0, 27.0, -4.05), (-1.0, 28.0, -3.98), (58, 122, 74))
    add_box((+2.0, 27.0, -4.05), (+3.0, 28.0, -3.98), (244, 246, 250))
    add_box((+1.0, 27.0, -4.05), (+2.0, 28.0, -3.98), (58, 122, 74))
    add_box((-4.0, 12.0, -2.0), (+4.0, 24.0, +2.0), (46, 134, 140))
    add_box((-4.0,  0.0, -2.0), ( 0.0, 12.0, +2.0), (54, 58, 122))
    add_box(( 0.0,  0.0, -2.0), (+4.0, 12.0, +2.0), (54, 58, 122))
    add_box((-8.0, 12.0, -2.0), (-4.0, 24.0, +2.0), (190, 152, 130))
    add_box((+4.0, 12.0, -2.0), (+8.0, 24.0, +2.0), (190, 152, 130))
    return faces


def render_multi_angle_preview(geo: dict, diff_img, glow_img):
    armor_faces = build_steve_body_faces()
    for b in geo["minecraft:geometry"][0]["bones"]:
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            corners = np.array([
                [ox, oy, oz], [ox + sx, oy, oz], [ox + sx, oy + sy, oz], [ox, oy + sy, oz],
                [ox, oy, oz + sz], [ox + sx, oy, oz + sz], [ox + sx, oy + sy, oz + sz], [ox, oy + sy, oz + sz],
            ], dtype=np.float64)
            if "rotation" in c:
                piv = np.array(c["pivot"], dtype=np.float64)
                R = bedrock_rot_matrix(c["rotation"])
                corners = ((corners - piv) @ R.T) + piv
            uv_map = c["uv"]
            for fname, idxs in (
                ("north", [0, 1, 2, 3]), ("south", [5, 4, 7, 6]),
                ("west",  [4, 0, 3, 7]), ("east",  [1, 5, 6, 2]),
                ("up",    [3, 2, 6, 7]), ("down",  [4, 5, 1, 0]),
            ):
                armor_faces.append((corners[idxs], uv_map[fname], None))

    def raster(face_list, view_mat, w, h, sc, center, ambient=0.58, bg=(26, 28, 36)):
        fb = np.zeros((h, w, 3), dtype=np.float32)
        fb[:, :] = bg
        zbuf = np.full((h, w), -1e9, dtype=np.float32)
        ld = np.array([0.28, 0.74, -0.60], dtype=np.float64)
        ld /= np.linalg.norm(ld)
        cx, cy = w * 0.5, h * 0.52

        for quad, uv, flat_rgb in face_list:
            rel = quad - center[None, :]
            cam = (view_mat @ rel.T).T
            n = np.cross(quad[1] - quad[0], quad[3] - quad[0])
            nl = np.linalg.norm(n)
            if nl < 1e-6:
                continue
            n /= nl
            shade = ambient + (1.0 - ambient) * abs(float(np.dot(n, ld)))
            scr = np.stack([cx - cam[:, 0] * sc, cy - cam[:, 1] * sc, cam[:, 2]], axis=1)
            if uv is not None:
                u0, v0 = uv["uv"]
                uw, uh = uv["uv_size"]
                u1, v1 = u0 + uw - 0.001, v0 + uh - 0.001
                uvs = [(u0, v1), (u1, v1), (u1, v0), (u0, v0)]
            else:
                uvs = [(0, 0), (0, 0), (0, 0), (0, 0)]
            for tri in ((0, 1, 2), (0, 2, 3)):
                p0, p1, p2 = scr[tri[0]], scr[tri[1]], scr[tri[2]]
                t0, t1, t2 = uvs[tri[0]], uvs[tri[1]], uvs[tri[2]]
                x0 = max(0, int(math.floor(min(p0[0], p1[0], p2[0]))))
                x1 = min(w - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
                y0 = max(0, int(math.floor(min(p0[1], p1[1], p2[1]))))
                y1 = min(h - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
                if x0 > x1 or y0 > y1:
                    continue
                area = (p1[0] - p0[0]) * (p2[1] - p0[1]) - (p2[0] - p0[0]) * (p1[1] - p0[1])
                if abs(area) < 1e-4:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1 + 1, dtype=np.float32) + 0.5,
                                     np.arange(y0, y1 + 1, dtype=np.float32) + 0.5)
                w0 = ((p1[0] - gx) * (p2[1] - gy) - (p2[0] - gx) * (p1[1] - gy)) / area
                w1 = ((p2[0] - gx) * (p0[1] - gy) - (p0[0] - gx) * (p2[1] - gy)) / area
                w2 = 1.0 - w0 - w1
                ins = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                if not np.any(ins):
                    continue
                z = w0 * p0[2] + w1 * p1[2] + w2 * p2[2]
                sub_z = zbuf[y0:y1 + 1, x0:x1 + 1]
                cand = ins & (z > sub_z)
                if not np.any(cand):
                    continue
                if flat_rgb is not None:
                    cy_i, cx_i = np.where(cand)
                    sub_z[cy_i, cx_i] = z[cy_i, cx_i]
                    fb[y0 + cy_i, x0 + cx_i] = np.clip(np.array(flat_rgb, dtype=np.float32) * shade, 0, 255)
                else:
                    u = np.clip(np.floor(w0[cand] * t0[0] + w1[cand] * t1[0] + w2[cand] * t2[0]).astype(np.int32), 0, TEX_W - 1)
                    v = np.clip(np.floor(w0[cand] * t0[1] + w1[cand] * t1[1] + w2[cand] * t2[1]).astype(np.int32), 0, TEX_H - 1)
                    alpha = diff_img[v, u, 3]
                    vis = alpha > 128
                    if not np.any(vis):
                        continue
                    cy_all, cx_all = np.where(cand)
                    cy_i, cx_i = cy_all[vis], cx_all[vis]
                    sub_z[cy_i, cx_i] = z[cand][vis]
                    lit = diff_img[v[vis], u[vis], :3] * shade
                    g_a = glow_img[v[vis], u[vis], 3:4] / 255.0
                    lit = np.where(g_a > 0.15, lit * (1.0 - g_a * 0.85) + glow_img[v[vis], u[vis], :3] * (g_a * 1.12), lit)
                    fb[y0 + cy_i, x0 + cx_i] = np.clip(lit, 0, 255)
        return Image.fromarray(fb.astype(np.uint8), "RGB")

    def cam_mat(yw, pt):
        y, p = math.radians(yw), math.radians(pt)
        cy, sy = math.cos(y), math.sin(y)
        cp, sp = math.cos(p), math.sin(p)
        return np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])

    ctr_full     = np.array([0.0, 18.0,  1.2], dtype=np.float64)
    ctr_upper_f  = np.array([0.0, 24.5, -1.2], dtype=np.float64)
    ctr_helm_b   = np.array([0.0, 27.2, +2.0], dtype=np.float64)
    ctr_lower    = np.array([0.0,  7.5, -1.0], dtype=np.float64)

    pw, ph = 480, 480
    im_front  = raster(armor_faces, cam_mat(180,  4), pw, ph,  9.2, ctr_full,    ambient=0.58, bg=(26, 28, 36))
    im_34f    = raster(armor_faces, cam_mat(138,  6), pw, ph, 10.6, ctr_full,    ambient=0.58, bg=(26, 28, 36))
    im_back   = raster(armor_faces, cam_mat(0,    4), pw, ph,  9.2, ctr_full,    ambient=0.58, bg=(28, 30, 40))
    im_head_f = raster(armor_faces, cam_mat(162,  4), pw, ph, 17.5, ctr_upper_f, ambient=0.54, bg=(22, 24, 32))
    im_head_b = raster(armor_faces, cam_mat(22,   5), pw, ph, 18.0, ctr_helm_b,  ambient=0.52, bg=(22, 24, 32))
    im_legs   = raster(armor_faces, cam_mat(152,  6), pw, ph, 19.0, ctr_lower,   ambient=0.56, bg=(24, 26, 34))

    sheet = Image.new("RGB", (pw * 3, ph * 2), (14, 14, 18))
    panels = [
        (im_front,  0, 0, "1. FRONT HERO v6: #141318 CHARCOAL + #4A0B12 BLOOD + #2B2933 CONVEX"),
        (im_34f,    1, 0, "2. 3/4 VIEW v6: SLEEK 3-TIER + FOREARM & PAULDRON RUNE BLEED #7A121B"),
        (im_back,   2, 0, "3. BACK FULL v6: SLIM DORSAL SPINE + BLOOD-AURA RUNES + CAPE/WINGS"),
        (im_head_f, 0, 1, "4. CLOSE-UP: SLEEK V-BROW + NO SILVER FRAME + SHOULDER GEMS + HEART"),
        (im_head_b, 1, 1, "5. CLOSE-UP BACK: SLIM DORSAL SPINE + #7A121B RUNE GRADIENT BLEED"),
        (im_legs,   2, 1, "6. CLOSE-UP LOWER: SOFT CONVEX SHADING + CRIMSON JOINTS + CLAWS"),
    ]
    dr = ImageDraw.Draw(sheet)
    for im, gx, gy, title in panels:
        sheet.paste(im, (gx * pw, gy * ph))
        dr.text((gx * pw + 8, gy * ph + 8), title, fill=(242, 210, 206))

    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    out_preview = PREVIEW_DIR / "nightmare_armor_preview_v6.png"
    sheet.save(out_preview)
    print(f"PREVIEW_OK: {out_preview}")


if __name__ == "__main__":
    geo_data, cubes = build_nightmare_armor_geo()
    build_nightmare_armor_animations()
    diff_img, glow_img = build_nightmare_armor_texture_128()
    update_armor_item_icons()
    render_multi_angle_preview(geo_data, diff_img, glow_img)
    print(f"ALL_DONE: Nightmare Knight Armor v6 (Sleek Abyssal Black-Blood Shading + #7A121B Rune Aura Bleed + 30% Slimmer Trims, {cubes} cubes)")

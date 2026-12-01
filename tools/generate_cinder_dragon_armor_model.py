#!/usr/bin/env python3
"""
Bộ sinh 1:1 chuẩn mật độ pixel-art Minecraft (`128x128`, ZERO noise)
cho **Cinder Dragon Armor v5 — Sleek Volcanic Ash & Smoldering Ember Sovereign**:

1. **Bảng màu nguyên bản Hỏa Long Tro Tàn (XÓA 100% viền vàng đồng `#C89646`, đổ bóng khối 3D tự nhiên)**:
   - **Đen Tro Sâu (`#151216`)** & **Đỏ Sẫm Huyết Long (`#4A0E12`)**: viền mép ngoài và khe rãnh tối giữa các lớp vảy rồng xếp tầng,
     đồng bộ tự nhiên với đôi cánh rồng màng đỏ.
   - **Xám Tro Ấm (`#2D272E`)**: đánh sáng mềm phần bề mặt lồi chính giữa từng tấm vảy rồng tạo khối 3D tự nhiên không đóng khung cứng.
   - **Xám Ngà Tro trầm (`#8C7D70`)**: cho đầu mũi sừng, móng vuốt tay/chân và răng nanh (thay hoàn toàn vàng sáng).
   - **Glowmask tự phát sáng (`AutoGlowingGeoLayer`)**:
     + Khe dung nham & 3 ngọc lửa trước ngực (`CHEST_CAVITY`, `CHEST_GEM`, `WAIST_BUCKLE`),
     + 2 mắt rồng trên mũ (`DRAGON_EYE`),
     + Tinh thể lửa ở chóp đuôi (`TAIL_CRYSTAL`),
     + **Các khe nứt than hồng mảnh (`#FF6A00`) có viền đỏ sẫm loang nhẹ xung quanh** chạy dọc giáp vai, cẳng tay và sau gáy mũ.

2. **Hình khối thanh thoát hơn (~30% mỏng gọn ở các nẹp viền vai, bao tay, lưng mũ & ống chân)**:
   - Giữ trọn cấu trúc 3 tầng vảy rồng vai, sống gai vây rồng 7 đốt lưng mũ + 2 cặp vảy mang rồng, 2 tấm váy giáp hông (Hip Tassets),
     vây gai rồng khuỷu tay vát ngược, khớp khuỷu (`armorRightForearm`/`armorLeftForearm` + `claw_gauntlet_r/l`),
     khiên gối vảy nhọn, cánh rồng 3 khớp và đuôi 5 đốt — nhưng thu mỏng ~30% các thanh nẹp viền cho tổng thể gọn sắc và đậm chất hỏa long tro tàn.

Chạy: python tools/generate_cinder_dragon_armor_model.py
"""

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
PREVIEW_DIR = ROOT / "tools" / "cinder_dragon_armor_previews"

TEX_W = 128
TEX_H = 128

REG = {
    # Hàng 0 (y=0..8): Vỏ đầu rồng + mõm + mắt rồng + vật liệu 4x4 phẳng sạch
    "HELM_BACK":             (0,   0,  8,  8),
    "HELM_SIDE":             (8,   0,  8,  8),
    "HELM_TOP":              (16,  0,  8,  8),
    "DRAGON_SNOUT":          (24,  0,  6,  4),
    "DRAGON_NOSE":           (24,  4,  6,  3),
    "DRAGON_EYE":            (32,  0,  3,  2),
    "HORN_BASE":             (36,  0,  4,  4),  # Gốc sừng: Đen Tro Sâu #151216
    "HORN_MID":              (40,  0,  4,  4),  # Thân sừng: Đỏ Sẫm Huyết Long #4A0E12 -> #6E1418
    "HORN_DARK":             (44,  0,  4,  4),
    "BONE_LIGHT":            (48,  0,  4,  4),
    "BASALT_PLATE":          (52,  0,  4,  4),
    "BASALT_DARK":           (56,  0,  4,  4),
    "CRIMSON_TRIM":          (60,  0,  4,  4),
    "WING_BONE":             (64,  0,  4,  4),
    "TAIL_SEG":              (68,  0,  4,  4),
    "TAIL_CRYSTAL":          (72,  0,  4,  4),
    "ARM_CAP":               (76,  0,  4,  4),
    "BOOT_CLAW":             (80,  0,  2,  2),
    "FANG_IVORY":            (84,  0,  1,  3),  # Răng nanh Xám Ngà Tro trầm #8C7D70
    "CHEST_GEM":             (88,  0,  4,  4),
    "CLAW_CRIMSON":          (94,  0,  4,  4),
    "MAGMA_SEAM":            (100, 0,  4,  4),
    "BEVEL_STEEL":           (106, 0,  4,  4),
    "CHEEK_GUARD":           (112, 0,  4,  5),
    "EMPTY_TRANS":           (124, 124, 1, 1),

    # Hàng 1 (y=10..23): Thân giáp, ngực, lưng, vai nền, ống tay, găng, quần, ủng
    "CHEST_FRONT":           (0,  10,  8, 12),
    "CHEST_CORE":            (8,  10,  4, 10),
    "CHEST_BACK":            (12, 10,  8, 12),
    "CHEST_SIDE":            (20, 10,  4, 12),
    "BACK_SHELL":            (24, 10,  6, 10),
    "PAULDRON_FRONT":        (30, 10,  6,  6),
    "PAULDRON_OUT":          (36, 10,  6,  6),
    "ARM_SLEEVE":            (42, 10,  4, 11),
    "ARM_BAND":              (46, 10,  5,  2),
    "GAUNTLET_CUFF":         (46, 13,  6,  4),
    "LEG_THIGH":             (53, 10,  4,  8),
    "LEG_BELT":              (57, 10,  5,  3),
    "BOOT_CUFF":             (53, 18,  6,  3),
    "BOOT_SOLE":             (60, 18,  5,  5),
    "PAULDRON_TOP":          (66, 10,  6,  6),
    "CHEST_PECTORAL":        (73, 10,  5,  6),
    "HIP_TASSET":            (79, 10,  4,  5),

    # Hàng 2 (y=34..54): 6 TẤM MÀNG CÁNH DƠI ĐỎ THẪM (>= 6 px padding alpha=0 xung quanh!)
    "WING_MEM_INNER_R":      (4,  34, 10, 16),
    "WING_MEM_MID_R":        (20, 34, 12, 20),
    "WING_MEM_OUTER_R":      (38, 34, 12, 18),
    "WING_MEM_INNER_L":      (56, 34, 10, 16),
    "WING_MEM_MID_L":        (72, 34, 12, 20),
    "WING_MEM_OUTER_L":      (90, 34, 12, 18),

    # Hàng 3 (y=62..78): Rãnh dung nham ngực, Đai eo, Quần, Ủng, Sừng vai
    "CHEST_CAVITY":          (4,  62, 10, 12),
    "WAIST_BELT_FRONT":      (18, 62, 10,  2),
    "WAIST_BUCKLE":          (18, 66,  4,  4),
    "LEG_FRONT_R":           (30, 62,  4,  8),
    "LEG_FRONT_L":           (36, 62,  4,  8),
    "LEG_BACK_R":            (42, 62,  4,  8),
    "LEG_BACK_L":            (48, 62,  4,  8),
    "LEG_SIDE":              (54, 62,  4,  8),
    "BOOT_FRONT":            (60, 62,  5,  6),
    "BOOT_SIDE_R":           (66, 62,  5,  6),
    "BOOT_SIDE_L":           (72, 62,  5,  6),
    "BOOT_BACK":             (78, 62,  5,  6),
    "BOOT_CLAW_IVORY":       (84, 62,  4,  4),
    "ASH_STONE":             (90, 62,  4,  4),
    "KNEE_TAB":              (96, 62,  4,  4),
    "SCALE_PLATE":           (102, 62, 4,  4),
    "SCALE_RING":            (108, 62, 5,  3),
    "OBSIDIAN_RIM":          (115, 62, 4,  4),
    "PAULDRON_HORN_BASE":    (18, 74,  4,  4),
    "PAULDRON_HORN_MID":     (24, 74,  4,  4),
    "PAULDRON_HORN_TIP":     (30, 74,  4,  4),

    # Hàng 4 (y=81..95): Vùng UV Cinder Dragon v5 (Đen Tro #151216 + Xám Tro Ấm #2D272E + Đỏ Huyết Long #4A0E12 + Than Hồng #FF6A00!)
    "HELM_BACK_VEIN":        (0,  81, 16, 14),  # Lưng mũ 16x14: đen tro #151216 + lồi #2D272E + 2 khe than hồng #FF6A00 loang đỏ sẫm!
    "DRAGON_FIN_SPINE":      (18, 81,  6,  8),  # Sống gai vây rồng: đen tro -> vây đỏ huyết long #4A0E12 -> sống xám tro ấm #2D272E!
    "GILL_SCALE_PLATE":      (26, 81,  8, 10),  # 2 cặp vảy mang rồng sau gáy: lồi #2D272E + khe đỏ huyết long #4A0E12!
    "PAULDRON_TIER1_SCALE":  (36, 81, 10,  6),  # Tầng 1 giáp vai đổ bóng lồi #2D272E + mép tối #151216/#4A0E12
    "PAULDRON_TIER2_VEIN":   (48, 81, 12, 10),  # Tầng 2 giáp vai 12x10: khe nứt than hồng mảnh #FF6A00 loang đỏ sẫm!
    "PAULDRON_TIER3_SCALE":  (62, 81, 10,  6),  # Tầng 3 giáp vai xếp tầng đổ bóng tự nhiên + khe đỏ huyết long #4A0E12
    "PAULDRON_INNER_RED":    (74, 81,  6,  8),  # Mặt trong giáp vai đỏ sẫm huyết long #4A0E12 / #6E1418
    "ASH_BLOOD_EDGE":        (82, 81,  4,  4),  # Viền nẹp tối thanh thoát (#151216 + #4A0E12 + #2D272E — 0% vàng đồng!)
    "CRIMSON_SCALE_SUB":     (88, 81,  6,  6),  # Mảng vảy phụ đỏ sẫm huyết long (#4A0E12 -> #6E1418)
    "HORN_TIP":              (96, 81,  4,  4),  # Đầu mũi sừng & móng vuốt Xám Ngà Tro trầm #8C7D70!
    "PAULDRON_FRONT_VEIN":   (102, 81, 12, 8),  # Mặt trước/sau tầng giữa vai: khe nứt than hồng mảnh #FF6A00 loang đỏ sẫm!
    "ANKLE_JOINT_RED":       (116, 81, 8,  6),  # Khớp gối / cổ chân đỏ sẫm huyết long đồng bộ cánh đỏ!

    # Hàng 5 (y=97..109): Cẳng tay khe nứt than hồng #FF6A00, Hip Tassets đỏ sẫm + tro, Gối vảy nhọn & Ống chân đổ bóng 3D mềm
    "FOREARM_VAMBRACE_VEIN": (0,  97, 10, 12),  # Tấm chắn cẳng tay vảy rồng + khe nứt than hồng #FF6A00 loang đỏ sẫm!
    "GAUNTLET_CUFF_VEIN":    (12, 97, 10,  8),  # Cổ tay bao tay đổ bóng #2D272E + khe nứt than hồng #FF6A00!
    "HIP_TASSET_DRAGON":     (24, 97,  8, 10),  # 2 tấm váy giáp vảy rồng hông: xen kẽ đen tro #151216 + đỏ sẫm #4A0E12/#6E1418!
    "POLEYN_SCALE_BRONZE":   (34, 97, 10, 10),  # Tấm bảo vệ đầu gối hình vảy nhọn đổ bóng lồi #2D272E + viền khe #151216/#4A0E12!
    "GREAVE_FRONT_BRONZE":   (46, 97,  8, 10),  # Ống chân trước đổ bóng lồi mềm #2D272E + rãnh tối #151216
    "GREAVE_SIDE_BRONZE_R":  (56, 97,  8, 10),  # Mặt hông phải ủng đổ bóng tối + khuyết đỏ huyết long
    "GREAVE_SIDE_BRONZE_L":  (66, 97,  8, 10),  # Mặt hông trái ủng đối xứng
    "THIGH_SCALE_BRONZE":    (76, 97,  8, 10),  # Giáp đùi đổ bóng lồi mềm #2D272E + khe #151216/#4A0E12
    "CHEST_PECTORAL_BRONZE": (86, 97,  8, 10),  # Mảng ngực vảy rồng đổ bóng tự nhiên ôm khe dung nham
}


def verify_uv_and_wing_padding():
    occupied = {}
    for k, (x0, y0, w, h) in REG.items():
        assert x0 >= 0 and y0 >= 0 and x0 + w <= TEX_W and y0 + h <= TEX_H, f"Out of bounds: {k}"
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                assert (x, y) not in occupied, f"UV overlap at ({x},{y}) between {occupied[(x,y)]} and {k}"
                occupied[(x, y)] = k
    for k, (x0, y0, w, h) in REG.items():
        if not k.startswith("WING_MEM_"):
            continue
        for y in range(max(0, y0 - 2), min(TEX_H, y0 + h + 2)):
            for x in range(max(0, x0 - 2), min(TEX_W, x0 + w + 2)):
                if x0 <= x < x0 + w and y0 <= y < y0 + h:
                    continue
                assert (x, y) not in occupied, f"Wing padding violated near {k} at ({x},{y}) by {occupied[(x,y)]}"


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


def make_segment_cube(p0, p1, sx: float, sy: float, mat: str, pad: float = 0.48, face_mats=None) -> dict:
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


def make_membrane_plane(center, width, height, front_key: str, back_key: str, rot=None) -> dict:
    return make_centered_cube(
        center, [width, height, 0.06], "EMPTY_TRANS",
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


def build_cinder_dragon_armor_geo():
    """
    Hệ tọa độ Bedrock/GeckoLib 1.12.0:
      - Y=0: đế giày | Y=12: hông | Y=18: khuỷu tay | Y=22: vai | Y=24: cổ | Y=32: đỉnh đầu
      - -Z = TRƯỚC | +Z = SAU | -X = PHẢI người chơi | +X = TRÁI người chơi
    Thu gọn ~30% độ dày các nẹp viền quanh vai, bao tay, lưng mũ & ống chân cho dáng gọn sắc đúng chất hỏa long tro tàn!
    """
    # Chuyển sắc cặp sừng 3 tầng: Đen Tro Sâu #151216 -> Đỏ Sẫm Huyết Long #4A0E12/#6E1418 -> Xám Ngà Tro trầm #8C7D70!
    horn_base_faces = {"up": "HORN_BASE", "down": "BASALT_DARK", "north": "HORN_BASE", "south": "BASALT_DARK", "east": "HORN_BASE", "west": "HORN_BASE"}
    horn_mid_faces  = {"up": "HORN_MID",  "down": "HORN_BASE",   "north": "HORN_MID",  "south": "HORN_BASE",   "east": "HORN_MID",  "west": "HORN_MID"}
    horn_tip_faces  = {"up": "HORN_TIP",  "down": "HORN_MID",    "north": "HORN_TIP",  "south": "HORN_MID",    "east": "HORN_TIP",  "west": "HORN_TIP"}

    fin_faces = {
        "up": "ASH_BLOOD_EDGE", "down": "BASALT_DARK",
        "north": "DRAGON_FIN_SPINE", "south": "ASH_BLOOD_EDGE",
        "east": "DRAGON_FIN_SPINE", "west": "DRAGON_FIN_SPINE",
    }
    bone_faces = {
        "up": "HORN_MID", "down": "BASALT_DARK",
        "north": "WING_BONE", "south": "WING_BONE",
        "east": "WING_BONE", "west": "WING_BONE",
    }
    claw_tip_faces = {
        "north": "CLAW_CRIMSON", "south": "CRIMSON_SCALE_SUB",
        "up": "ASH_BLOOD_EDGE", "down": "CRIMSON_SCALE_SUB",
        "east": "CLAW_CRIMSON", "west": "CLAW_CRIMSON",
    }

    # ==================== 1. MŨ ĐẦU RỒNG THANH THOÁT: SỐNG GAI VÂY RỒNG + 2 CẶP VẢY MANG + KHE THAN HỒNG LƯNG MŨ ====================
    head_cubes = [
        # Nóc mũ gọn thanh thoát (9.52 x 1.06 x 9.68) đổ bóng lồi #2D272E, mép đen tro #151216
        make_cube(
            [-4.76, 32.05, -4.84], [9.52, 1.06, 9.68], "BASALT_DARK",
            face_mats={"up": "HELM_TOP", "north": "BASALT_DARK", "south": "BASALT_DARK", "east": "BASALT_PLATE", "west": "BASALT_PLATE"}
        ),
        make_centered_cube(
            [0.0, 33.42, +0.08], [6.10, 0.76, 8.35], "BASALT_PLATE",
            face_mats={"up": "HELM_TOP", "north": "ASH_BLOOD_EDGE", "east": "BASALT_PLATE", "west": "BASALT_PLATE"}
        ),

        # --- MẶT SAU LƯNG MŨ: KHE NỨT THAN HỒNG #FF6A00 LOANG ĐỎ SẪM + SỐNG GAI VÂY RỒNG THANH MẢNH (~30% GỌN HƠN!) ---
        make_cube(
            [-4.76, 23.90, +4.08], [9.52, 8.25, 0.74], "BASALT_DARK",
            face_mats={"south": "HELM_BACK_VEIN", "up": "BASALT_DARK", "down": "ASH_BLOOD_EDGE", "east": "BASALT_DARK", "west": "BASALT_DARK"}
        ),
        # Đường ray sống lưng sau gáy thu gọn ~30% (0.84 x 8.05 x 0.60)
        make_centered_cube(
            [0.0, 28.38, +4.86], [0.84, 8.05, 0.60], "DRAGON_FIN_SPINE",
            face_mats={"south": "ASH_BLOOD_EDGE", "east": "DRAGON_FIN_SPINE", "west": "DRAGON_FIN_SPINE", "up": "ASH_BLOOD_EDGE", "down": "BASALT_DARK"}
        ),
        # 7 đốt sống gai vây rồng thanh sắc chạy dọc từ đỉnh đầu xuống gáy (~25-30% mảnh gọn hơn!)
        make_segment_cube((0.0, 33.60, -3.35), (0.0, 34.95, -1.50), 0.74, 1.12, "DRAGON_FIN_SPINE", pad=0.26, face_mats=fin_faces),
        make_segment_cube((0.0, 33.80, -1.05), (0.0, 35.52, +1.50), 0.80, 1.24, "DRAGON_FIN_SPINE", pad=0.30, face_mats=fin_faces),
        make_segment_cube((0.0, 33.18, +1.80), (0.0, 34.68, +4.80), 0.78, 1.20, "DRAGON_FIN_SPINE", pad=0.30, face_mats=fin_faces),
        make_segment_cube((0.0, 31.55, +4.52), (0.0, 32.42, +6.62), 0.72, 1.12, "DRAGON_FIN_SPINE", pad=0.24, face_mats=fin_faces),
        make_segment_cube((0.0, 29.28, +4.62), (0.0, 29.75, +6.52), 0.68, 1.06, "DRAGON_FIN_SPINE", pad=0.22, face_mats=fin_faces),
        make_segment_cube((0.0, 27.02, +4.62), (0.0, 27.12, +6.32), 0.64, 1.00, "DRAGON_FIN_SPINE", pad=0.20, face_mats=fin_faces),
        make_segment_cube((0.0, 24.85, +4.58), (0.0, 24.48, +5.98), 0.60, 0.90, "DRAGON_FIN_SPINE", pad=0.18, face_mats=fin_faces),
        # Gờ cổ sau thu gọn mỏng (~30% mảnh hơn!)
        make_centered_cube(
            [0.0, 24.22, +4.76], [7.68, 0.96, 0.82], "BASALT_DARK",
            rot=[+15.0, 0.0, 0.0],
            face_mats={"south": "GILL_SCALE_PLATE", "up": "ASH_BLOOD_EDGE", "down": "CRIMSON_SCALE_SUB"}
        ),

        # Hai thành bên mũ gọn (0.74 dày)
        make_cube([-4.76, 28.45, -4.84], [0.74, 3.70, 9.68], "BASALT_DARK", face_mats={"west": "HELM_SIDE", "north": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE"}),
        make_cube([-4.76, 23.95, -3.38], [0.74, 4.55, 8.22], "BASALT_DARK", face_mats={"west": "HELM_SIDE", "north": "CHEEK_GUARD", "down": "ASH_BLOOD_EDGE"}),
        make_cube([+4.02, 28.45, -4.84], [0.74, 3.70, 9.68], "BASALT_DARK", face_mats={"east": "HELM_SIDE", "north": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE"}),
        make_cube([+4.02, 23.95, -3.38], [0.74, 4.55, 8.22], "BASALT_DARK", face_mats={"east": "HELM_SIDE", "north": "CHEEK_GUARD", "down": "ASH_BLOOD_EDGE"}),

        # 1b. MÕM RỒNG ĐEN TRO ĐỔ BÓNG MỀM #2D272E (hở trọn mắt người chơi!)
        make_cube(
            [-4.06, 29.05, -7.08], [8.12, 3.38, 2.70], "BASALT_PLATE",
            face_mats={"up": "DRAGON_SNOUT", "north": "DRAGON_SNOUT", "east": "BASALT_PLATE", "west": "BASALT_PLATE", "down": "BASALT_DARK"}
        ),
        make_cube(
            [-3.40, 28.92, -8.98], [6.80, 2.86, 2.22], "BASALT_PLATE",
            face_mats={"north": "DRAGON_NOSE", "up": "DRAGON_SNOUT", "east": "BASALT_PLATE", "west": "BASALT_PLATE", "down": "BASALT_DARK"}
        ),
        make_centered_cube([0.0, 32.18, -6.90], [2.20, 0.62, 3.68], "BASALT_PLATE", rot=[-8.0, 0.0, 0.0], face_mats={"up": "ASH_BLOOD_EDGE", "north": "ASH_BLOOD_EDGE"}),

        # 1c. SỪNG MŨI CHUYỂN MÀU: Đen tro #151216 -> Đỏ sẫm #4A0E12 -> Xám Ngà Tro trầm #8C7D70!
        make_segment_cube((0.0, 31.68, -8.10), (0.0, 33.50, -7.90), 1.46, 1.46, "HORN_BASE", pad=0.52, face_mats=horn_base_faces),
        make_segment_cube((0.0, 33.50, -7.90), (0.0, 35.05, -7.30), 1.08, 1.08, "HORN_MID",  pad=0.46, face_mats=horn_mid_faces),
        make_segment_cube((0.0, 35.05, -7.30), (0.0, 36.18, -6.45), 0.68, 0.68, "HORN_TIP",  pad=0.32, face_mats=horn_tip_faces),
    ]

    # 1d. MÁ GIÁP + 2 CẶP VẢY MANG RỒNG GỌN SẮC + 2 MẮT RỒNG PHÁT SÁNG + RĂNG NANH XÁM NGÀ TRO!
    for s in (-1.0, 1.0):
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"

        head_cubes.append(make_centered_cube(
            [s * 4.35, 26.25, -3.86], [0.88, 4.25, 1.98], "CHEEK_GUARD",
            rot=[0.0, s * -12.0, s * -5.0],
            face_mats={"north": "CHEEK_GUARD", outer_f: "HELM_SIDE", inner_f: "CRIMSON_SCALE_SUB", "down": "ASH_BLOOD_EDGE"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 3.68, 24.42, -4.48], [1.62, 0.86, 0.92], "CHEEK_GUARD",
            rot=[0.0, s * -18.0, s * +8.0],
            face_mats={"north": "ASH_BLOOD_EDGE", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE", inner_f: "CRIMSON_SCALE_SUB"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 4.32, 31.90, -5.48], [1.55, 0.84, 3.12], "BASALT_PLATE",
            rot=[+10.0, s * -12.0, s * -18.0],
            face_mats={"north": "ASH_BLOOD_EDGE", "up": "ASH_BLOOD_EDGE", outer_f: "ASH_BLOOD_EDGE"}
        ))

        # 2 tấm vảy mang rồng ôm hai bên sau gáy (thu gọn độ dày ~28% cho thanh thoát!)
        head_cubes.append(make_centered_cube(
            [s * 4.78, 28.42, +3.65], [0.82, 2.85, 3.18], "GILL_SCALE_PLATE",
            rot=[+10.0, s * +26.0, s * -16.0],
            face_mats={outer_f: "GILL_SCALE_PLATE", "south": "GILL_SCALE_PLATE", inner_f: "CRIMSON_SCALE_SUB", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 4.68, 25.55, +4.02], [0.78, 2.70, 2.92], "GILL_SCALE_PLATE",
            rot=[-8.0, s * +30.0, s * -22.0],
            face_mats={outer_f: "GILL_SCALE_PLATE", "south": "GILL_SCALE_PLATE", inner_f: "CRIMSON_SCALE_SUB", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE"}
        ))
        head_cubes.append(make_segment_cube(
            (s * 4.62, 28.48, +4.08), (s * 5.82, 29.15, +5.92),
            0.62, 0.60, "DRAGON_FIN_SPINE", pad=0.18, face_mats=fin_faces
        ))
        head_cubes.append(make_segment_cube(
            (s * 4.52, 25.60, +4.25), (s * 5.65, 25.28, +5.85),
            0.56, 0.54, "DRAGON_FIN_SPINE", pad=0.16, face_mats=fin_faces
        ))

        # Hốc mắt & Đôi mắt rồng cam-vàng TỰ PHÁT SÁNG
        head_cubes.append(make_centered_cube(
            [s * 4.30, 30.60, -5.70], [1.18, 1.34, 2.15], "BASALT_DARK",
            rot=[0.0, s * -12.0, 0.0],
            face_mats={"north": "DRAGON_EYE", outer_f: "DRAGON_EYE"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 4.35, 29.48, -5.60], [1.28, 0.86, 2.48], "BASALT_PLATE",
            rot=[0.0, s * -10.0, 0.0],
            face_mats={"down": "ASH_BLOOD_EDGE"}
        ))
        # 2 cặp răng nanh Xám Ngà Tro trầm #8C7D70
        head_cubes.append(make_centered_cube([s * 3.48, 28.55, -8.20], [0.74, 1.28, 0.74], "FANG_IVORY", rot=[+4.0, 0.0, s * -5.0]))
        head_cubes.append(make_centered_cube([s * 3.45, 27.70, -8.15], [0.44, 0.66, 0.44], "FANG_IVORY", rot=[+6.0, 0.0, s * -7.0]))
        head_cubes.append(make_centered_cube([s * 4.22, 28.42, -5.70], [0.74, 1.44, 0.74], "FANG_IVORY", rot=[+4.0, 0.0, s * -6.0]))
        head_cubes.append(make_centered_cube([s * 4.19, 27.42, -5.65], [0.46, 0.76, 0.46], "FANG_IVORY", rot=[+6.0, 0.0, s * -8.0]))

    # Cặp sừng rồng chuyển sắc: Đen tro #151216 -> Đỏ sẫm huyết long #4A0E12/#6E1418 -> Xám Ngà Tro trầm #8C7D70!
    def build_boss_crown_horns(s: float):
        hc = []
        u_pts = [
            (s * 4.45, 31.95, -0.85),
            (s * 5.65, 33.80, +1.05),
            (s * 6.70, 35.95, +3.15),
            (s * 7.45, 38.15, +5.25),
            (s * 7.75, 40.05, +6.95),
        ]
        u_specs = [
            (2.22, 2.22, "HORN_BASE", horn_base_faces),
            (1.85, 1.85, "HORN_MID",  horn_mid_faces),
            (1.44, 1.44, "HORN_MID",  horn_mid_faces),
            (0.94, 0.94, "HORN_TIP",  horn_tip_faces),
        ]
        for idx, (w, h, mat, fm) in enumerate(u_specs):
            hc.append(make_segment_cube(u_pts[idx], u_pts[idx + 1], w, h, mat, pad=0.70, face_mats=fm))

        l_pts = [
            (s * 4.50, 28.90, +0.45),
            (s * 5.80, 29.80, +2.25),
            (s * 6.85, 30.85, +4.05),
            (s * 7.55, 32.00, +5.55),
        ]
        l_specs = [
            (1.62, 1.56, "HORN_BASE", horn_base_faces),
            (1.26, 1.22, "HORN_MID",  horn_mid_faces),
            (0.82, 0.80, "HORN_TIP",  horn_tip_faces),
        ]
        for idx, (w, h, mat, fm) in enumerate(l_specs):
            hc.append(make_segment_cube(l_pts[idx], l_pts[idx + 1], w, h, mat, pad=0.60, face_mats=fm))
        return hc

    horn_r_cubes = build_boss_crown_horns(-1.0)
    horn_l_cubes = build_boss_crown_horns(+1.0)

    # ==================== 2. ÁO GIÁP NGỰC DUNG NHAM + 2 TẤM VÁY GIÁP HÔNG GỌN THANH THOÁT (`armorBody`) ====================
    body_cubes = [
        make_centered_cube(
            [0.0, 18.0, 0.0], [9.64, 12.15, 5.64], "BASALT_PLATE",
            face_mats={
                "north": "CHEST_CAVITY",
                "south": "CHEST_BACK",
                "east":  "CHEST_SIDE",
                "west":  "CHEST_SIDE",
                "up":    "BASALT_DARK",
                "down":  "BASALT_DARK",
            }
        ),
        # Cổ giáp gọn nhẹ (~25% mảnh hơn!)
        make_centered_cube(
            [0.0, 24.02, +2.10], [7.55, 1.22, 1.26], "BASALT_DARK",
            rot=[+14.0, 0.0, 0.0],
            face_mats={"up": "ASH_BLOOD_EDGE", "south": "BASALT_PLATE", "north": "CRIMSON_SCALE_SUB"}
        ),
        make_centered_cube([-3.62, 23.92, +0.25], [1.35, 1.08, 4.88], "BASALT_DARK", rot=[0.0, 0.0, +10.0], face_mats={"up": "ASH_BLOOD_EDGE", "west": "BASALT_DARK"}),
        make_centered_cube([+3.62, 23.92, +0.25], [1.35, 1.08, 4.88], "BASALT_DARK", rot=[0.0, 0.0, -10.0], face_mats={"up": "ASH_BLOOD_EDGE", "east": "BASALT_DARK"}),

        # Mảng lót eo đỏ sẫm huyết long
        make_centered_cube(
            [0.0, 13.30, 0.0], [9.84, 1.08, 5.92], "CRIMSON_SCALE_SUB",
            face_mats={"north": "ANKLE_JOINT_RED", "south": "ANKLE_JOINT_RED", "east": "CRIMSON_SCALE_SUB", "west": "CRIMSON_SCALE_SUB", "up": "ASH_BLOOD_EDGE"}
        ),
        # Đai eo đen tro - đỏ sẫm gọn + khóa đai lõi dung nham phát sáng!
        make_centered_cube(
            [0.0, 12.28, 0.0], [10.02, 1.32, 6.08], "BASALT_DARK",
            face_mats={
                "north": "WAIST_BELT_FRONT",
                "south": "WAIST_BELT_FRONT",
                "east":  "WAIST_BELT_FRONT",
                "west":  "WAIST_BELT_FRONT",
                "up":    "ASH_BLOOD_EDGE",
                "down":  "ASH_BLOOD_EDGE",
            }
        ),
        make_centered_cube(
            [0.0, 12.38, -3.18], [2.30, 1.32, 0.38], "BASALT_DARK",
            face_mats={"north": "WAIST_BUCKLE", "up": "ASH_BLOOD_EDGE"}
        ),
        # Tấm vảy giáp giữa bụng dưới gọn sắc
        make_centered_cube(
            [0.0, 10.65, -3.08], [2.72, 2.38, 0.44], "HIP_TASSET_DRAGON",
            rot=[-8.0, 0.0, 0.0],
            face_mats={"north": "HIP_TASSET_DRAGON", "down": "ASH_BLOOD_EDGE"}
        ),

        # Mai lưng phân đốt + 3 gai vây sống lưng rồng gọn sắc
        make_centered_cube(
            [0.0, 18.0, +3.24], [5.70, 9.70, 1.24], "BACK_SHELL",
            face_mats={"south": "BACK_SHELL", "up": "ASH_BLOOD_EDGE", "down": "TAIL_SEG"}
        ),
        make_centered_cube([0.0, 22.0, +4.42], [0.92, 1.85, 1.62], "DRAGON_FIN_SPINE", rot=[-32.0, 0.0, 0.0], face_mats=fin_faces),
        make_centered_cube([0.0, 19.0, +4.52], [0.92, 1.85, 1.62], "DRAGON_FIN_SPINE", rot=[-36.0, 0.0, 0.0], face_mats=fin_faces),
        make_centered_cube([0.0, 16.0, +4.42], [0.88, 1.72, 1.52], "DRAGON_FIN_SPINE", rot=[-40.0, 0.0, 0.0], face_mats=fin_faces),

        make_centered_cube([0.0, 13.80, -3.00], [9.05, 0.44, 0.38], "BASALT_DARK", face_mats={"north": "ASH_BLOOD_EDGE", "up": "ASH_BLOOD_EDGE"}),

        # Cụm 3 viên ngọc tinh thể lửa trong khe dung nham ngực (TỰ PHÁT SÁNG!)
        make_centered_cube([+0.06, 16.15, -3.28], [1.36, 1.36, 0.86], "CHEST_GEM", rot=[+7.0, -5.0, -28.0]),
        make_centered_cube([-0.55, 18.00, -3.22], [0.84, 0.84, 0.72], "CHEST_GEM", rot=[+4.0, +6.0, +38.0]),
        make_centered_cube([+0.55, 18.12, -3.22], [0.82, 0.82, 0.72], "CHEST_GEM", rot=[-3.0, -5.0, +4.0]),
    ]

    for s in (-1.0, 1.0):
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"

        body_cubes.append(make_centered_cube(
            [s * 2.94, 21.15, -3.08], [3.78, 4.25, 0.56], "CHEST_PECTORAL_BRONZE",
            rot=[-5.0, s * -10.0, 0.0],
            face_mats={"north": "CHEST_PECTORAL_BRONZE", "up": "ASH_BLOOD_EDGE", "down": "BASALT_DARK", outer_f: "ASH_BLOOD_EDGE"}
        ))
        body_cubes.append(make_centered_cube(
            [s * 3.24, 17.55, -3.00], [3.18, 2.92, 0.46], "BASALT_PLATE",
            rot=[0.0, s * -8.0, 0.0],
            face_mats={"north": "CHEST_PECTORAL_BRONZE", "down": "ASH_BLOOD_EDGE"}
        ))
        body_cubes.append(make_centered_cube(
            [s * 3.38, 14.90, -2.96], [2.90, 2.32, 0.44], "BASALT_PLATE",
            rot=[+5.0, s * -8.0, 0.0],
            face_mats={"north": "HIP_TASSET_DRAGON", "down": "ASH_BLOOD_EDGE"}
        ))

        claw_tiers = [
            ((s * 2.40, 20.85, -2.92), (s * 1.85, 20.72, -3.56), (s * 0.78, 20.52, -3.90), 0.78, 0.64),
            ((s * 2.85, 18.25, -2.92), (s * 2.28, 18.20, -3.60), (s * 1.25, 18.12, -3.92), 0.80, 0.66),
            ((s * 3.05, 15.20, -2.92), (s * 2.48, 15.26, -3.58), (s * 1.25, 15.42, -3.90), 0.82, 0.68),
        ]
        for p_root, p_knuckle, p_tip, w_root, w_tip in claw_tiers:
            body_cubes.append(make_segment_cube(p_root, p_knuckle, w_root, w_root, "HORN_BASE", pad=0.22, face_mats=horn_base_faces))
            body_cubes.append(make_segment_cube(p_knuckle, p_tip, w_tip, w_tip, "CLAW_CRIMSON", pad=0.20, face_mats=claw_tip_faces))

        # Tầng trên của 2 tấm váy giáp vảy rồng hông (mỏng ~28% gọn nhẹ!)
        body_cubes.append(make_centered_cube(
            [s * 4.95, 11.40, -0.25], [0.74, 2.58, 5.38], "HIP_TASSET_DRAGON",
            rot=[0.0, s * -10.0, s * -17.0],
            face_mats={
                outer_f: "HIP_TASSET_DRAGON",
                inner_f: "CRIMSON_SCALE_SUB",
                "north": "HIP_TASSET_DRAGON",
                "south": "HIP_TASSET_DRAGON",
                "up":    "ASH_BLOOD_EDGE",
                "down":  "ASH_BLOOD_EDGE",
            }
        ))

        for sy in (20.20, 17.55, 14.95):
            body_cubes.append(make_centered_cube([s * 4.90, sy, 0.0], [0.34, 1.85, 3.05], "SCALE_PLATE", rot=[0.0, 0.0, s * -8.0]))
        for sy, sw in ((21.70, 2.30), (18.70, 2.35), (15.80, 2.10)):
            body_cubes.append(make_centered_cube([s * 3.40, sy, +3.04], [sw, 2.10, 0.44], "SCALE_PLATE", rot=[+11.0, s * +6.0, 0.0]))

    # ==================== 2b. ĐÔI CÁNH RỒNG 3 KHỚP ĐỐI XỨNG ====================
    WING_YAW_DEG = 20.0
    WING_COS = math.cos(math.radians(WING_YAW_DEG))
    WING_SIN = math.sin(math.radians(WING_YAW_DEG))

    def wing_pt(s: float, t: float, y: float):
        return (s * (2.2 + t * WING_COS), y, 3.05 + t * WING_SIN)

    def build_boss_dragon_wing(s: float):
        f_tag = "R" if s < 0 else "L"
        b_tag = "L" if s < 0 else "R"
        p_sh = wing_pt(s, 0.0,  21.5)
        p_el = wing_pt(s, 6.2,  25.3)
        p_wr = wing_pt(s, 13.0, 27.9)
        p_tp = wing_pt(s, 20.6, 25.3)

        f1_tip = wing_pt(s, 5.8,  14.7)
        f2_tip = wing_pt(s, 9.6,  14.5)
        f3_tip = wing_pt(s, 13.4, 15.1)
        f4_tip = wing_pt(s, 17.4, 17.7)

        upper = [
            make_segment_cube(p_sh, p_el, 1.32, 1.32, "WING_BONE", pad=0.65, face_mats=bone_faces),
            make_centered_cube(wing_pt(s, 2.6, 23.75), [0.75, 1.25, 0.75], "HORN_MID", rot=[+6.0, s * -WING_YAW_DEG, s * -12.0], face_mats=horn_mid_faces),
            make_centered_cube(wing_pt(s, 5.0, 25.30), [0.75, 1.28, 0.75], "HORN_MID", rot=[+6.0, s * -WING_YAW_DEG, s * -14.0], face_mats=horn_mid_faces),
            make_segment_cube(p_el, f1_tip, 0.58, 0.58, "WING_BONE", pad=0.25, face_mats=bone_faces),
            make_membrane_plane(
                wing_pt(s, 3.15, 20.00), 6.30, 11.00,
                f"WING_MEM_INNER_{f_tag}", f"WING_MEM_INNER_{b_tag}",
                rot=[0.0, s * -WING_YAW_DEG, 0.0],
            ),
        ]

        thumb_mid = (p_wr[0] - s * 0.25, p_wr[1] + 1.85, p_wr[2] - 0.55)
        thumb_tip = (p_wr[0] - s * 0.95, p_wr[1] + 2.75, p_wr[2] - 1.65)
        mid = [
            make_segment_cube(p_el, p_wr, 1.24, 1.24, "WING_BONE", pad=0.65, face_mats=bone_faces),
            make_centered_cube(wing_pt(s, 9.6, 27.40), [0.72, 1.22, 0.72], "HORN_MID", rot=[+6.0, s * -WING_YAW_DEG, s * -10.0], face_mats=horn_mid_faces),
            make_segment_cube(p_wr, thumb_mid, 0.92, 0.92, "HORN_MID", pad=0.50, face_mats=horn_mid_faces),
            make_segment_cube(thumb_mid, thumb_tip, 0.64, 0.64, "HORN_TIP", pad=0.35, face_mats=horn_tip_faces),
            make_segment_cube(p_wr, f2_tip, 0.54, 0.54, "WING_BONE", pad=0.20, face_mats=bone_faces),
            make_segment_cube(p_wr, f3_tip, 0.52, 0.52, "WING_BONE", pad=0.20, face_mats=bone_faces),
            make_membrane_plane(
                wing_pt(s, 9.60, 21.20), 7.80, 13.80,
                f"WING_MEM_MID_{f_tag}", f"WING_MEM_MID_{b_tag}",
                rot=[0.0, s * -WING_YAW_DEG, 0.0],
            ),
        ]

        p_tip_end = wing_pt(s, 21.8, 24.5)
        tip = [
            make_segment_cube(p_wr, p_tp, 1.05, 1.05, "WING_BONE", pad=0.55, face_mats=bone_faces),
            make_segment_cube(p_tp, p_tip_end, 0.68, 0.68, "HORN_TIP", pad=0.30, face_mats=horn_tip_faces),
            make_centered_cube(wing_pt(s, 16.8, 27.35), [0.64, 1.05, 0.64], "HORN_MID", rot=[+6.0, s * -WING_YAW_DEG, s * +10.0], face_mats=horn_mid_faces),
            make_segment_cube(p_wr, f4_tip, 0.48, 0.48, "WING_BONE", pad=0.18, face_mats=bone_faces),
            make_membrane_plane(
                wing_pt(s, 16.90, 21.50), 7.80, 13.20,
                f"WING_MEM_OUTER_{f_tag}", f"WING_MEM_OUTER_{b_tag}",
                rot=[0.0, s * -WING_YAW_DEG, 0.0],
            ),
        ]
        return upper, mid, tip

    wing_r_upper, wing_r_mid, wing_r_tip = build_boss_dragon_wing(-1.0)
    wing_l_upper, wing_l_mid, wing_l_tip = build_boss_dragon_wing(+1.0)

    # ==================== 2c. ĐUÔI RỒNG 4 ĐỐT + CHÙY TINH THỂ LỬA PHÁT SÁNG & CẶP LIỀM XÁM NGÀ TRO ====================
    tz = 0.42
    tail_1_cubes = [
        make_centered_cube([0.0, 12.10, +4.15 + tz], [3.40, 3.00, 4.60], "TAIL_SEG", rot=[-16.0, 0.0, 0.0]),
        make_centered_cube([0.0, 14.00, +4.40 + tz], [0.82, 1.42, 1.42], "DRAGON_FIN_SPINE", rot=[-32.0, 0.0, 0.0], face_mats=fin_faces),
    ]
    tail_2_cubes = [
        make_centered_cube([0.0, 11.00, +7.40 + tz], [2.85, 2.50, 4.60], "TAIL_SEG", rot=[-8.0, 0.0, 0.0]),
        make_centered_cube([0.0, 12.60, +7.85 + tz], [0.76, 1.32, 1.32], "DRAGON_FIN_SPINE", rot=[-24.0, 0.0, 0.0], face_mats=fin_faces),
    ]
    tail_3_cubes = [
        make_centered_cube([0.0, 10.68, +10.75 + tz], [2.35, 2.10, 4.60], "TAIL_SEG", rot=[+10.0, 0.0, 0.0]),
        make_centered_cube([0.0, 12.10, +11.10 + tz], [0.70, 1.24, 1.24], "DRAGON_FIN_SPINE", rot=[-8.0, 0.0, 0.0], face_mats=fin_faces),
    ]
    tail_4_cubes = [
        make_centered_cube([0.0, 11.25, +13.95 + tz], [1.95, 1.75, 4.40], "TAIL_SEG", rot=[+18.0, 0.0, 0.0]),
        make_centered_cube([0.0, 12.50, +14.20 + tz], [0.64, 1.14, 1.14], "DRAGON_FIN_SPINE", rot=[+4.0, 0.0, 0.0], face_mats=fin_faces),
    ]
    tail_tip_cubes = [
        make_centered_cube([0.0, 11.55, +15.55 + tz], [1.80, 1.60, 1.55], "TAIL_SEG", rot=[+18.0, 0.0, 0.0]),
        make_centered_cube([0.0, 11.75, +16.05 + tz], [2.55, 1.65, 1.75], "BASALT_PLATE", rot=[+18.0, 0.0, 0.0], face_mats={"up": "ASH_BLOOD_EDGE"}),
        make_centered_cube([0.0, 12.25, +16.95 + tz], [2.30, 1.95, 2.30], "TAIL_CRYSTAL", rot=[+18.0, +45.0, 0.0]),
        make_centered_cube([0.0, 12.35, +17.05 + tz], [1.80, 2.15, 1.80], "TAIL_CRYSTAL", rot=[+20.0, 0.0, +45.0]),
        make_segment_cube((0.0, 12.35, +17.40 + tz), (0.0, 13.15, +19.85 + tz), 1.20, 1.08, "HORN_MID", pad=0.45, face_mats=horn_mid_faces),
        make_segment_cube((0.0, 13.15, +19.85 + tz), (0.0, 13.70, +21.65 + tz), 0.78, 0.72, "HORN_TIP", pad=0.35, face_mats=horn_tip_faces),
    ]
    for s in (-1.0, 1.0):
        p_arc = [
            (s * 1.15, 11.85, +16.35 + tz),
            (s * 2.85, 12.20, +17.45 + tz),
            (s * 3.55, 12.75, +19.10 + tz),
            (s * 3.15, 13.35, +20.80 + tz),
            (s * 2.10, 13.80, +21.95 + tz),
            (s * 0.95, 14.08, +22.35 + tz),
        ]
        p_specs = [
            (1.52, 1.32, "HORN_BASE", horn_base_faces),
            (1.42, 1.26, "HORN_BASE", horn_base_faces),
            (1.26, 1.14, "HORN_MID",  horn_mid_faces),
            (1.04, 0.96, "HORN_MID",  horn_mid_faces),
            (0.76, 0.72, "HORN_TIP",  horn_tip_faces),
        ]
        for idx, (w, h, mat, fm) in enumerate(p_specs):
            tail_tip_cubes.append(make_segment_cube(p_arc[idx], p_arc[idx + 1], w, h, mat, pad=0.58, face_mats=fm))

    # ==================== 3. GIÁP VAI 3 TẦNG VẢY RỒNG THANH THOÁT + KHE THAN HỒNG #FF6A00 + VÂY KHUỶU (~30% GỌN HƠN!) ====================
    def build_dragon_arm_articulated(s: float):
        cx = s * 6.0
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"

        y_bot, y_elbow, y_top = 13.55, 18.00, 24.15
        sy_total = y_top - y_bot
        frac_top = (y_top - y_elbow) / sy_total
        plug_y0, plug_y1 = 17.05, 18.95
        plug_f0 = (y_top - plug_y1) / sy_total
        plug_f1 = (y_top - plug_y0) / sy_total

        upper = [
            make_sleeve_segment(cx, y_elbow, y_top, 4.56, 0.0, frac_top),
            make_centered_cube(
                [cx, 19.15, 0.0], [4.84, 0.88, 4.84], "CRIMSON_SCALE_SUB",
                face_mats={"up": "ASH_BLOOD_EDGE", "down": "BASALT_DARK"}
            ),

            # Lớp giáp phụ đỏ sẫm huyết long mặt trong vai & khe giữa 3 tầng
            make_centered_cube(
                [cx - s * 1.88, 22.15, 0.0], [0.82, 3.95, 5.25], "PAULDRON_INNER_RED",
                rot=[0.0, 0.0, s * -6.0],
                face_mats={
                    inner_f: "PAULDRON_INNER_RED",
                    "north": "CRIMSON_SCALE_SUB",
                    "south": "CRIMSON_SCALE_SUB",
                    "up":    "ASH_BLOOD_EDGE",
                    "down":  "CRIMSON_SCALE_SUB",
                }
            ),
            make_centered_cube(
                [cx + s * 0.36, 22.12, 0.0], [4.72, 3.80, 4.98], "CRIMSON_SCALE_SUB",
                rot=[0.0, 0.0, s * -10.0],
                face_mats={inner_f: "PAULDRON_INNER_RED", "down": "CRIMSON_SCALE_SUB"}
            ),

            # --- Tầng 1 (Trên cùng — thu mỏng nẹp viền ~30%, bỏ hẳn viền vàng!) ---
            make_centered_cube(
                [cx + s * 0.74, 24.40, 0.0], [5.54, 1.32, 5.75], "PAULDRON_TIER1_SCALE",
                rot=[0.0, 0.0, s * -22.0],
                face_mats={
                    "up":    "PAULDRON_TIER1_SCALE",
                    "north": "PAULDRON_TIER1_SCALE",
                    "south": "PAULDRON_TIER1_SCALE",
                    outer_f: "ASH_BLOOD_EDGE",
                    inner_f: "PAULDRON_INNER_RED",
                    "down":  "CRIMSON_SCALE_SUB",
                }
            ),
            make_centered_cube(
                [cx + s * 3.36, 23.80, 0.0], [0.22, 0.28, 5.82], "ASH_BLOOD_EDGE",
                rot=[0.0, 0.0, s * -22.0]
            ),

            # --- Tầng 2 (Tầng chính rộng nhất — KHE NỨT THAN HỒNG #FF6A00 LOANG ĐỎ SẪM!) ---
            make_centered_cube(
                [cx + s * 1.08, 22.38, 0.0], [6.34, 2.14, 6.20], "PAULDRON_TIER2_VEIN",
                rot=[0.0, 0.0, s * -14.0],
                face_mats={
                    "north": "PAULDRON_FRONT_VEIN",
                    "south": "PAULDRON_FRONT_VEIN",
                    outer_f: "PAULDRON_TIER2_VEIN",
                    inner_f: "PAULDRON_INNER_RED",
                    "up":    "BASALT_DARK",
                    "down":  "ASH_BLOOD_EDGE",
                }
            ),
            make_centered_cube(
                [cx + s * 1.28, 21.24, 0.0], [6.38, 0.19, 6.26], "ASH_BLOOD_EDGE",
                rot=[0.0, 0.0, s * -14.0]
            ),

            # --- Tầng 3 (Tầng vảy dưới gọn thanh thoát) ---
            make_centered_cube(
                [cx + s * 1.14, 20.12, 0.0], [6.02, 1.38, 5.78], "PAULDRON_TIER3_SCALE",
                rot=[0.0, 0.0, s * -9.0],
                face_mats={
                    "north": "PAULDRON_TIER3_SCALE",
                    "south": "PAULDRON_TIER3_SCALE",
                    outer_f: "PAULDRON_TIER3_SCALE",
                    inner_f: "PAULDRON_INNER_RED",
                    "up":    "CRIMSON_SCALE_SUB",
                    "down":  "ASH_BLOOD_EDGE",
                }
            ),
            make_centered_cube(
                [cx + s * 1.24, 19.42, 0.0], [6.08, 0.18, 5.84], "ASH_BLOOD_EDGE",
                rot=[0.0, 0.0, s * -9.0]
            ),
        ]

        forearm = [
            make_sleeve_segment(cx, y_bot, y_elbow, 4.56, frac_top, 1.0),
            make_sleeve_segment(cx, plug_y0, plug_y1, 4.40, plug_f0, plug_f1),

            # Thân bao tay gọn hơn (~30% mỏng viền!) + khe nứt than hồng mảnh #FF6A00 loang đỏ sẫm!
            make_centered_cube(
                [cx + s * 0.12, 15.30, 0.0], [5.28, 3.92, 5.28], "GAUNTLET_CUFF_VEIN",
                face_mats={
                    "north": "GAUNTLET_CUFF_VEIN",
                    "south": "GAUNTLET_CUFF_VEIN",
                    outer_f: "GAUNTLET_CUFF_VEIN",
                    inner_f: "BASALT_DARK",
                    "up":    "ASH_BLOOD_EDGE",
                    "down":  "CRIMSON_SCALE_SUB",
                }
            ),
            make_centered_cube([cx + s * 0.14, 17.30, 0.0], [5.46, 0.22, 5.46], "ASH_BLOOD_EDGE"),

            # Tấm chắn cẳng tay vảy rồng thanh mảnh (~30% mỏng hơn!) + khe nứt than hồng #FF6A00!
            make_centered_cube(
                [cx + s * 2.74, 15.60, -0.04], [0.54, 4.35, 3.88], "FOREARM_VAMBRACE_VEIN",
                rot=[0.0, 0.0, s * +6.0],
                face_mats={
                    outer_f: "FOREARM_VAMBRACE_VEIN",
                    inner_f: "CRIMSON_SCALE_SUB",
                    "north": "ASH_BLOOD_EDGE",
                    "south": "ASH_BLOOD_EDGE",
                    "up":    "ASH_BLOOD_EDGE",
                    "down":  "ASH_BLOOD_EDGE",
                }
            ),
            make_centered_cube(
                [cx + s * 1.38, 15.25, -2.72], [2.30, 3.55, 0.38], "FOREARM_VAMBRACE_VEIN",
                rot=[-6.0, s * -16.0, 0.0],
                face_mats={"north": "FOREARM_VAMBRACE_VEIN", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE", outer_f: "BASALT_DARK"}
            ),

            # Vây gai rồng vát ngược ở khuỷu tay thanh sắc (~28% gọn hơn!)
            make_centered_cube(
                [cx + s * 2.66, 17.65, +0.84], [0.96, 1.82, 2.08], "DRAGON_FIN_SPINE",
                rot=[+16.0, s * +16.0, s * -16.0],
                face_mats={outer_f: "GILL_SCALE_PLATE", "south": "ASH_BLOOD_EDGE", "up": "ASH_BLOOD_EDGE"}
            ),
            make_segment_cube(
                (cx + s * 2.60, 17.72, +0.90), (cx + s * 4.02, 19.25, +2.55),
                0.80, 1.00, "DRAGON_FIN_SPINE", pad=0.26, face_mats=fin_faces
            ),
            make_segment_cube(
                (cx + s * 4.02, 19.25, +2.55), (cx + s * 4.80, 20.15, +3.65),
                0.42, 0.50, "HORN_TIP", pad=0.16, face_mats=horn_tip_faces
            ),
            make_segment_cube(
                (cx + s * 2.66, 16.05, +0.92), (cx + s * 3.76, 17.15, +2.20),
                0.64, 0.78, "DRAGON_FIN_SPINE", pad=0.20, face_mats=fin_faces
            ),
            make_segment_cube(
                (cx + s * 3.76, 17.15, +2.20), (cx + s * 4.30, 17.78, +2.98),
                0.34, 0.42, "HORN_TIP", pad=0.14, face_mats=horn_tip_faces
            ),
        ]

        return upper, forearm

    rarm_cubes, rforearm_cubes = build_dragon_arm_articulated(-1.0)
    larm_cubes, lforearm_cubes = build_dragon_arm_articulated(+1.0)

    # ==================== 3a. SỪNG VAI RỒNG (`pauldron_horn_r/l`) & GĂNG MÓNG VUỐT (`claw_gauntlet_r/l`) ====================
    def build_pauldron_horn(s: float):
        cx = s * 6.0
        hc = []
        m_pts = [
            (s * 8.95,  23.88, -0.10),
            (s * 10.42, 25.00, +0.25),
            (s * 11.50, 26.58, +0.68),
            (s * 12.05, 28.35, +1.12),
            (s * 12.12, 29.90, +1.50),
        ]
        m_spec = [
            (1.88, 1.84, "HORN_BASE", horn_base_faces),
            (1.48, 1.46, "HORN_MID",  horn_mid_faces),
            (1.08, 1.06, "HORN_MID",  horn_mid_faces),
            (0.64, 0.64, "HORN_TIP",  horn_tip_faces),
        ]
        for idx, (w, h, mat, fm) in enumerate(m_spec):
            hc.append(make_segment_cube(m_pts[idx], m_pts[idx + 1], w, h, mat, pad=0.58, face_mats=fm))

        hc.append(make_segment_cube(
            (cx + s * 1.32, 24.80, -0.15), (cx + s * 2.28, 27.98, +0.15),
            0.90, 0.90, "DRAGON_FIN_SPINE", pad=0.26, face_mats=fin_faces
        ))
        hc.append(make_segment_cube(
            (cx + s * 2.28, 27.98, +0.15), (cx + s * 2.66, 29.38, +0.32),
            0.46, 0.46, "HORN_TIP", pad=0.18, face_mats=horn_tip_faces
        ))

        s_pts = [
            (s * 8.85,  22.52, +1.12),
            (s * 10.22, 23.60, +1.80),
            (s * 11.18, 24.95, +2.38),
        ]
        hc.append(make_segment_cube(s_pts[0], s_pts[1], 1.04, 1.00, "HORN_MID", pad=0.44, face_mats=horn_mid_faces))
        hc.append(make_segment_cube(s_pts[1], s_pts[2], 0.62, 0.60, "HORN_TIP", pad=0.30, face_mats=horn_tip_faces))
        return hc

    def build_claw_gauntlet(s: float):
        """Găng móng vuốt rồng Xám Ngà Tro trầm #8C7D70 gắn trực tiếp lên `armor*Forearm` (gập khuỷu khít 100%!)."""
        cx = s * 6.0
        gc = [
            make_centered_cube([cx + s * 2.46, 13.35,  0.00], [0.42, 1.96, 4.52], "SCALE_PLATE", rot=[0.0, 0.0, s * -6.0], face_mats={"down": "ASH_BLOOD_EDGE"}),
            make_centered_cube([cx + s * 0.52, 13.15, -2.36], [3.62, 1.38, 0.36], "BASALT_DARK", rot=[-8.0, 0.0, 0.0], face_mats={"north": "GAUNTLET_CUFF_VEIN", "down": "ASH_BLOOD_EDGE"}),
            make_centered_cube([cx + s * 0.58, 13.20, +2.32], [3.48, 1.38, 0.36], "SCALE_PLATE", rot=[+8.0, 0.0, 0.0], face_mats={"down": "ASH_BLOOD_EDGE"}),
            make_centered_cube([cx + s * 2.52, 12.66,  0.00], [0.34, 0.34, 4.30], "ASH_BLOOD_EDGE"),
            make_centered_cube([cx + s * 0.55, 12.60, -2.42], [3.48, 0.32, 0.30], "ASH_BLOOD_EDGE"),
        ]
        claw_specs = [
            ((cx + s * 0.25, 12.56, -2.34), (cx + s * 0.25, 11.88, -2.64), (cx + s * 0.10, 11.02, -2.24)),
            ((cx + s * 1.50, 12.56, -2.30), (cx + s * 1.70, 11.88, -2.58), (cx + s * 1.46, 11.00, -2.14)),
            ((cx + s * 2.50, 12.62, -0.80), (cx + s * 2.74, 11.90, -0.98), (cx + s * 2.36, 11.04, -0.80)),
            ((cx + s * 2.50, 12.62, +0.94), (cx + s * 2.74, 11.90, +0.78), (cx + s * 2.36, 11.10, +0.88)),
        ]
        for p0, p1, p2 in claw_specs:
            gc.append(make_segment_cube(p0, p1, 0.56, 0.56, "HORN_MID", pad=0.20, face_mats=horn_mid_faces))
            gc.append(make_segment_cube(p1, p2, 0.42, 0.42, "HORN_TIP", pad=0.14, face_mats=horn_tip_faces))
        return gc

    pauldron_horn_r_cubes = build_pauldron_horn(-1.0)
    pauldron_horn_l_cubes = build_pauldron_horn(+1.0)
    claw_gauntlet_r_cubes = build_claw_gauntlet(-1.0)
    claw_gauntlet_l_cubes = build_claw_gauntlet(+1.0)

    # ==================== 4. QUẦN GIÁP + VÁY HÔNG + TẤM GỐI VẢY NHỌN THANH THOÁT (`armorRightLeg`, `armorLeftLeg`) ====================
    def build_dragon_leg(s: float):
        cx = s * 2.0
        tag = "R" if s < 0 else "L"
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"
        return [
            make_centered_cube(
                [cx, 8.45, 0.0], [4.74, 7.05, 4.74], "BASALT_DARK",
                face_mats={
                    "north": "THIGH_SCALE_BRONZE",
                    "south": f"LEG_BACK_{tag}",
                    outer_f: "THIGH_SCALE_BRONZE",
                    inner_f: "BASALT_DARK",
                    "up":    "BASALT_DARK",
                    "down":  "BASALT_DARK",
                }
            ),
            make_centered_cube(
                [cx + s * 2.40, 8.05, -0.05], [0.54, 2.20, 4.10], "CRIMSON_SCALE_SUB",
                rot=[0.0, 0.0, s * -10.0],
                face_mats={outer_f: "CRIMSON_SCALE_SUB", "down": "ASH_BLOOD_EDGE"}
            ),
            # Tầng dưới Hip Tasset gọn ~28%
            make_centered_cube(
                [cx + s * 2.62, 9.60, -0.20], [0.70, 3.88, 4.68], "HIP_TASSET_DRAGON",
                rot=[0.0, s * -10.0, s * -14.0],
                face_mats={outer_f: "HIP_TASSET_DRAGON", "north": "HIP_TASSET_DRAGON", "south": "BASALT_DARK", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 0.14, 9.65, -2.48], [3.78, 2.40, 0.44], "THIGH_SCALE_BRONZE",
                rot=[-8.0, s * -6.0, 0.0],
                face_mats={"north": "THIGH_SCALE_BRONZE", "down": "ASH_BLOOD_EDGE", outer_f: "BASALT_DARK"}
            ),
            make_centered_cube(
                [cx, 6.45, 0.0], [5.12, 1.06, 5.20], "ANKLE_JOINT_RED",
                rot=[+10.0, 0.0, 0.0],
                face_mats={"up": "ASH_BLOOD_EDGE", "down": "CRIMSON_SCALE_SUB"}
            ),

            # Tấm bảo vệ đầu gối hình vảy nhọn thanh thoát (~30% mỏng gọn hơn, đổ bóng mềm #2D272E + khe #151216/#4A0E12!)
            make_centered_cube(
                [cx + s * 0.14, 6.42, -2.78], [3.34, 2.48, 0.62], "POLEYN_SCALE_BRONZE",
                rot=[-10.0, 0.0, 0.0],
                face_mats={"north": "POLEYN_SCALE_BRONZE", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE", outer_f: "BASALT_DARK", inner_f: "BASALT_DARK"}
            ),
            make_centered_cube(
                [cx + s * 0.14, 5.14, -2.98], [1.90, 1.76, 0.48], "POLEYN_SCALE_BRONZE",
                rot=[-14.0, 0.0, 0.0],
                face_mats={"north": "POLEYN_SCALE_BRONZE", "down": "ASH_BLOOD_EDGE", outer_f: "ASH_BLOOD_EDGE", inner_f: "ASH_BLOOD_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 0.14, 5.95, -3.24], [0.48, 2.72, 0.32], "DRAGON_FIN_SPINE",
                rot=[-13.0, 0.0, 0.0],
                face_mats={"north": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 2.54, 6.32, -0.35], [0.56, 2.25, 2.22], "GILL_SCALE_PLATE",
                rot=[0.0, s * -20.0, s * -14.0],
                face_mats={outer_f: "GILL_SCALE_PLATE", "north": "ASH_BLOOD_EDGE", "up": "ASH_BLOOD_EDGE"}
            ),
        ]

    rleg_cubes = build_dragon_leg(-1.0)
    lleg_cubes = build_dragon_leg(+1.0)

    # ==================== 5. ỦNG GIÁP ĐEN TRO + KHỚP ĐỎ SẪM HUYẾT LONG + 3 MÓNG VUỐT XÁM NGÀ TRO ====================
    def build_dragon_boot(s: float):
        cx = s * 2.0
        tag = "R" if s < 0 else "L"
        outer_f = "west" if s < 0 else "east"
        inner_f = "east" if s < 0 else "west"
        cubes = [
            make_centered_cube(
                [cx + s * 0.56, 5.05, -0.06], [5.00, 1.48, 5.60], "ANKLE_JOINT_RED",
                face_mats={
                    "north": "ANKLE_JOINT_RED",
                    "south": "ANKLE_JOINT_RED",
                    outer_f: "ANKLE_JOINT_RED",
                    inner_f: "CRIMSON_SCALE_SUB",
                    "up":    "ASH_BLOOD_EDGE",
                    "down":  "CRIMSON_SCALE_SUB",
                }
            ),
            make_centered_cube(
                [cx + s * 0.64, 2.38, -0.08], [5.06, 4.78, 5.82], "BASALT_DARK",
                face_mats={
                    "north": "GREAVE_FRONT_BRONZE",
                    "south": "BOOT_BACK",
                    outer_f: f"GREAVE_SIDE_BRONZE_{tag}",
                    inner_f: "BASALT_DARK",
                    "down":  "BOOT_SOLE",
                    "up":    "ASH_BLOOD_EDGE",
                }
            ),
            make_centered_cube(
                [cx + s * 0.62, 4.15, +2.80], [3.55, 1.08, 0.42], "CRIMSON_SCALE_SUB",
                face_mats={"south": "ANKLE_JOINT_RED", "up": "ASH_BLOOD_EDGE", "down": "BASALT_DARK"}
            ),
            # Cánh cổ ủng ngoài & nẹp ống chân thu mỏng ~30%!
            make_centered_cube(
                [cx + s * 3.16, 3.92, -0.05], [0.46, 2.38, 4.65], f"GREAVE_SIDE_BRONZE_{tag}",
                rot=[0.0, 0.0, s * -11.0],
                face_mats={outer_f: f"GREAVE_SIDE_BRONZE_{tag}", "north": "BASALT_DARK", "south": "BASALT_DARK", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 0.48, 3.65, -3.06], [2.54, 2.96, 0.46], "GREAVE_FRONT_BRONZE",
                rot=[-8.0, 0.0, 0.0],
                face_mats={"north": "GREAVE_FRONT_BRONZE", "up": "ASH_BLOOD_EDGE", "down": "ASH_BLOOD_EDGE", outer_f: "BASALT_DARK", inner_f: "BASALT_DARK"}
            ),
            make_centered_cube(
                [cx + s * 0.48, 3.65, -3.28], [0.40, 2.82, 0.26], "DRAGON_FIN_SPINE",
                rot=[-8.0, 0.0, 0.0],
                face_mats={"north": "ASH_BLOOD_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 0.70, 0.44, -0.20], [5.20, 0.98, 6.14], "BASALT_DARK",
                face_mats={"down": "BOOT_SOLE", "up": "BASALT_DARK", "north": "ASH_BLOOD_EDGE", outer_f: "ASH_BLOOD_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 0.55, 1.65, +3.10], [2.95, 2.15, 0.58], "DRAGON_FIN_SPINE",
                rot=[+14.0, 0.0, 0.0],
                face_mats={"south": "GILL_SCALE_PLATE", "up": "ASH_BLOOD_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 0.52, 1.48, -3.20], [4.42, 1.42, 1.32], "BASALT_DARK",
                rot=[+24.0, 0.0, 0.0],
                face_mats={"up": "GREAVE_FRONT_BRONZE", "north": "ASH_BLOOD_EDGE"}
            ),
        ]

        # 3 ngón móng vuốt rồng mỗi bàn chân (gốc đỏ sẫm -> mũi Xám Ngà Tro trầm #8C7D70!)
        for offset_x in (-1.38, 0.0, +1.38):
            bx = cx + s * 0.52 + offset_x
            cubes.append(make_centered_cube(
                [bx, 0.56, -3.35], [0.92, 1.32, 1.10], "CLAW_CRIMSON",
                face_mats={**claw_tip_faces, "down": "BOOT_SOLE"},
            ))
            cubes.append(make_segment_cube(
                (bx, 1.96, -2.72), (bx, 0.96, -4.00),
                0.88, 0.84, "HORN_MID", pad=0.18, face_mats=horn_mid_faces,
            ))
            cubes.append(make_centered_cube(
                [bx, 0.44, -4.12], [0.88, 1.08, 1.26], "HORN_TIP", face_mats=horn_tip_faces
            ))
        return cubes

    rboot_cubes = build_dragon_boot(-1.0)
    lboot_cubes = build_dragon_boot(+1.0)

    bones = [
        {"name": "bipedHead", "pivot": [0, 24, 0]},
        {"name": "armorHead", "parent": "bipedHead", "pivot": [0, 24, 0], "cubes": head_cubes},
        {"name": "horn_r",    "parent": "armorHead", "pivot": [-4.85, 31.6, 0.0], "cubes": horn_r_cubes},
        {"name": "horn_l",    "parent": "armorHead", "pivot": [+4.85, 31.6, 0.0], "cubes": horn_l_cubes},

        {"name": "bipedBody",     "pivot": [0, 24, 0]},
        {"name": "armorBody",     "parent": "bipedBody",     "pivot": [0, 24, 0], "cubes": body_cubes},
        {"name": "wing_r_upper",  "parent": "armorBody",     "pivot": [-2.2, 21.5, +3.05],   "cubes": wing_r_upper},
        {"name": "wing_r_mid",    "parent": "wing_r_upper",  "pivot": [-8.03, 25.3, +5.17],  "cubes": wing_r_mid},
        {"name": "wing_r_tip",    "parent": "wing_r_mid",    "pivot": [-14.42, 27.9, +7.50], "cubes": wing_r_tip},
        {"name": "wing_l_upper",  "parent": "armorBody",     "pivot": [+2.2, 21.5, +3.05],   "cubes": wing_l_upper},
        {"name": "wing_l_mid",    "parent": "wing_l_upper",  "pivot": [+8.03, 25.3, +5.17],  "cubes": wing_l_mid},
        {"name": "wing_l_tip",    "parent": "wing_l_mid",    "pivot": [+14.42, 27.9, +7.50], "cubes": wing_l_tip},
        {"name": "tail_1",        "parent": "armorBody",     "pivot": [0.0, 12.60, +2.60 + tz],  "cubes": tail_1_cubes},
        {"name": "tail_2",        "parent": "tail_1",        "pivot": [0.0, 11.45, +5.90 + tz],  "cubes": tail_2_cubes},
        {"name": "tail_3",        "parent": "tail_2",        "pivot": [0.0, 10.70, +9.25 + tz],  "cubes": tail_3_cubes},
        {"name": "tail_4",        "parent": "tail_3",        "pivot": [0.0, 10.95, +12.55 + tz], "cubes": tail_4_cubes},
        {"name": "tail_tip",      "parent": "tail_4",        "pivot": [0.0, 11.70, +15.60 + tz], "cubes": tail_tip_cubes},

        # Tay giáp tách 2 khớp khuỷu chuẩn `GeoArmorElbowSync` (`claw_gauntlet_r/l` gắn đúng lên `armor*Forearm`!)
        {"name": "bipedRightArm",     "pivot": [-5, 22, 0]},
        {"name": "armorRightArm",     "parent": "bipedRightArm",     "pivot": [-5.0, 22.0, 0.0], "cubes": rarm_cubes},
        {"name": "pauldron_horn_r",   "parent": "armorRightArm",     "pivot": [-9.05, 23.90, -0.10], "cubes": pauldron_horn_r_cubes},
        {"name": "armorRightForearm", "parent": "armorRightArm",     "pivot": [-5.0, 18.0, 0.0], "rotation": [0.0, 0.0, 0.0], "cubes": rforearm_cubes},
        {"name": "claw_gauntlet_r",   "parent": "armorRightForearm", "pivot": [-6.0, 13.40, 0.00], "cubes": claw_gauntlet_r_cubes},

        {"name": "bipedLeftArm",      "pivot": [5, 22, 0]},
        {"name": "armorLeftArm",      "parent": "bipedLeftArm",      "pivot": [5.0, 22.0, 0.0], "cubes": larm_cubes},
        {"name": "pauldron_horn_l",   "parent": "armorLeftArm",      "pivot": [+9.05, 23.90, -0.10], "cubes": pauldron_horn_l_cubes},
        {"name": "armorLeftForearm",  "parent": "armorLeftArm",      "pivot": [5.0, 18.0, 0.0], "rotation": [0.0, 0.0, 0.0], "cubes": lforearm_cubes},
        {"name": "claw_gauntlet_l",   "parent": "armorLeftForearm",  "pivot": [+6.0, 13.40, 0.00], "cubes": claw_gauntlet_l_cubes},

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
                    "identifier": "geometry.cinder_dragon_armor",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 4.4,
                    "visible_bounds_height": 4.2,
                    "visible_bounds_offset": [0.0, 1.4, 0.25],
                },
                "bones": bones,
            }
        ],
    }
    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    out = ASSETS / "geo" / "armor" / "cinder_dragon_armor.geo.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    print(f"GEO_OK: {out} ({len(bones)} bones, {total_cubes} cubes, {TEX_W}x{TEX_H} 1:1 UV, sleek volcanic ash)")
    return geo, total_cubes


def build_cinder_dragon_armor_animations():
    anims = {
        "animation.cinder_dragon_armor.idle": {
            "loop": True,
            "animation_length": 3.2,
            "bones": {},
        }
    }
    out = ASSETS / "animations" / "armor" / "cinder_dragon_armor.animation.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"format_version": "1.8.0", "animations": anims}, indent=2), encoding="utf-8")
    print(f"ANIM_OK: {out}")


def build_cinder_dragon_armor_textures():
    verify_uv_and_wing_padding()
    diff = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
    glow = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)

    # BẢNG MÀU CINDER DRAGON v5 — ĐEN TRO SÂU + XÁM TRO ẤM + ĐỎ SẪM HUYẾT LONG + CAM THAN HỒNG (XÓA 100% VÀNG ĐỒNG #C89646!):
    # - Đen Tro Sâu (#151216 = "1") & Đỏ Sẫm Huyết Long (#4A0E12 = "c"): viền mép ngoài & khe rãnh xếp tầng vảy rồng!
    # - Xám Tro Ấm (#2D272E = "3") & Đỉnh Lồi Mềm (#3D353F = "4"): đánh sáng nhẹ bề mặt lồi giữa từng tấm giáp!
    # - Xám Ngà Tro Trầm (#8C7D70 = "B"): cho đầu mũi sừng, răng nanh & móng vuốt (KHÔNG vàng sáng!).
    # - Quầng Đỏ Sẫm Loang Quanh Khe Than Hồng ("g" = #781614 -> "v" = #B42C08 -> "f" = #FF6A00 -> "F" = #FFA21C)!
    P = {
        ".": (0, 0, 0, 0),

        # Lớp 1: Đổ bóng khối 3D tự nhiên (Tối ở mép & khe -> Xám Tro Ấm #2D272E ở mặt lồi giữa!)
        "0": (12, 10, 13, 255),       # #0C0A0D — khe sâu tuyệt đối
        "1": (21, 18, 22, 255),       # #151216 — ĐEN TRO SÂU CHUẨN (viền & rãnh!)
        "2": (32, 28, 33, 255),       # #201C21 — thân vảy tro trung gian
        "3": (45, 39, 46, 255),       # #2D272E — XÁM TRO ẤM CHUẨN (đánh sáng lồi giữa tấm giáp!)
        "4": (61, 53, 63, 255),       # #3D353F — đỉnh lồi mềm (tối tự nhiên, không chói!)
        "5": (77, 68, 80, 255),       # #4D4450 — điểm sáng mảnh sống vảy

        # Lớp 2: Đỏ Sẫm Huyết Long & Quầng Đỏ Loang Than Hồng (đồng bộ 100% cánh đỏ!)
        "c": (74, 14, 18, 255),       # #4A0E12 — ĐỎ SẪM HUYẾT LONG CHUẨN (viền cạnh & khe vảy xếp tầng!)
        "C": (106, 20, 24, 255),      # #6A1418 — vảy phụ đỏ sẫm (vai trong, Hip Tassets, khớp chân)
        "u": (138, 28, 32, 255),      # #8A1C20 — gờ sáng vảy đỏ sẫm
        "g": (124, 24, 20, 255),      # #7C1814 — quầng đỏ sẫm loang mềm quanh khe nứt than hồng #FF6A00!

        # Obsidian tối cho khung xương cánh & nền lưng
        "o": (20, 17, 23, 255),
        "O": (34, 29, 39, 255),
        "p": (50, 44, 56, 255),
        "P": (68, 60, 76, 255),

        # Màng cánh dơi đỏ thẫm rồng lửa (đồng bộ hoàn hảo với #4A0E12 / #6A1418!)
        "w": (78, 14, 16, 255),
        "W": (124, 24, 24, 255),
        "m": (162, 36, 30, 255),

        # Rìa đá nung quanh khe dung nham ngực
        "r": (84, 20, 14, 255),
        "R": (124, 30, 16, 255),

        # Lớp lót tay đá tro tối
        "a": (17, 15, 19, 255),
        "A": (28, 24, 30, 255),

        # Lớp 3: Xám Ngà Tro trầm (#8C7D70) cho đầu mũi sừng, móng vuốt & răng nanh (KHÔNG vàng sáng!)
        "b": (102, 91, 82, 255),      # #665B52 — bóng xám ngà tro
        "B": (140, 125, 112, 255),    # #8C7D70 — XÁM NGÀ TRO TRẦM CHUẨN!
        "I": (168, 152, 138, 255),    # #A8988A — chóp sáng xám ngà tro trầm

        # Đá núi lửa trung
        "d": (32, 28, 30, 255),
        "D": (48, 42, 46, 255),
        "s": (66, 58, 62, 255),

        # Lớp 4: LÕI DUNG NHAM, MẮT RỒNG, TINH THỂ ĐUÔI & KHE NỨT THAN HỒNG (#FF6A00) — PHÁT SÁNG KHI emit_glow=True!
        "v": (176, 42, 8, 255),       # #B02A08 — rìa nóng khe than hồng
        "f": (255, 106, 0, 255),      # #FF6A00 — KHE NỨT THAN HỒNG CAM VÀNG CHUẨN!
        "F": (255, 162, 28, 255),     # #FFA21C — tâm khe nứt than hồng rực sáng
        "Y": (255, 224, 96, 255),     # #FFE060 — điểm cực nóng mắt rồng / lõi ngực / tinh thể đuôi
        "H": (255, 248, 202, 255),    # #FFF8CA — tâm tinh thể trắng-vàng
    }

    GLOW_CHARS = {
        "g": (124, 24, 20, 105),      # Viền đỏ sẫm loang dịu tự nhiên hòa vào vảy đen tro!
        "v": (184, 46, 10, 205),
        "f": (255, 106, 0, 250),
        "F": (255, 168, 32, 255),
        "Y": (255, 228, 104, 255),
        "H": (255, 250, 210, 255),
    }

    def paint(key: str, rows, emit_glow: bool = False):
        x0, y0, w, h = REG[key]
        assert len(rows) == h, f"{key}: expected {h} rows, got {len(rows)}"
        for y, row in enumerate(rows):
            assert len(row) == w, f"{key} row {y}: expected {w} chars, got {len(row)}"
            for x, ch in enumerate(row):
                diff[y0 + y, x0 + x] = P[ch]
                if emit_glow and ch in GLOW_CHARS:
                    glow[y0 + y, x0 + x] = GLOW_CHARS[ch]

    # ==================== HÀNG 0: MŨ + SỪNG XÁM NGÀ TRO + VẬT LIỆU NỀN ====================
    paint("HELM_TOP", [
        "111cc111",
        "12333321",
        "13444431",
        "c344443c",
        "c344443c",
        "13444431",
        "12333321",
        "111cc111",
    ])
    paint("HELM_BACK", [
        "111cc111",
        "12333321",
        "12344321",
        "12344321",
        "12344321",
        "12333321",
        "11222211",
        "011cc110",
    ])
    paint("HELM_SIDE", [
        "111cc111",
        "12343321",
        "12344311",
        "12343211",
        "12333211",
        "11232111",
        "11222110",
        "011cc100",
    ])
    paint("CHEEK_GUARD", [
        "1231",
        "1342",
        "1341",
        "1231",
        "c11c",
    ])
    paint("DRAGON_SNOUT", [
        "123321",
        "234432",
        "123321",
        "c1221c",
    ])
    paint("DRAGON_NOSE", [
        "123321",
        "203302",
        "c1221c",
    ])
    paint("DRAGON_EYE", [
        "F0F",
        "f0Y",
    ], emit_glow=True)
    # Răng nanh Xám Ngà Tro trầm #8C7D70
    paint("FANG_IVORY", ["b", "B", "I"])

    # CHUYỂN MÀU CẶP SỪNG: Đen Tro Sâu #151216 -> Đỏ Sẫm Huyết Long #4A0E12/#6A1418 -> Xám Ngà Tro trầm #8C7D70!
    paint("HORN_BASE", ["1231", "1221", "22c2", "0120"])
    paint("HORN_MID",  ["cCuC", "CuuC", "cCCc", "cCCc"])
    paint("HORN_TIP",  ["bIBb", "BBIB", "bBBb", "cbbc"])
    paint("HORN_DARK", ["0120", "1221", "1120", "0010"])

    paint("BONE_LIGHT",   ["IIBB", "IBBb", "BBbb", "bbbb"])
    paint("BASALT_PLATE", ["1231", "2342", "1231", "1121"])
    paint("BASALT_DARK",  ["1121", "1221", "1110", "0000"])
    paint("BEVEL_STEEL",  ["1341", "2342", "1231", "c11c"])
    paint("MAGMA_SEAM",   ["1221", "2332", "1221", "0110"])
    paint("CRIMSON_TRIM", ["cCCc", "CuuC", "cCCc", "0cc0"])
    paint("WING_BONE",    ["0121", "1232", "0121", "0010"])
    paint("TAIL_SEG",     ["1231", "2342", "1231", "01c0"])
    # Tinh thể lửa chóp đuôi TỰ PHÁT SÁNG!
    paint("TAIL_CRYSTAL", [
        "fFFf",
        "FYYF",
        "FYHF",
        "fFFf",
    ], emit_glow=True)
    # 3 viên ngọc lửa khe ngực TỰ PHÁT SÁNG!
    paint("CHEST_GEM", [
        "fFYF",
        "FYHY",
        "YHHY",
        "FFYf",
    ], emit_glow=True)
    paint("CLAW_CRIMSON", ["cCCc", "CuuC", "cCCc", "1cC1"])
    paint("OBSIDIAN_RIM", ["0121", "1232", "0121", "0010"])
    paint("SCALE_PLATE",  ["1231", "2342", "1231", "c11c"])
    paint("SCALE_RING",   ["12321", "23432", "c111c"])
    paint("PAULDRON_HORN_BASE", ["1231", "1221", "22c2", "0120"])
    paint("PAULDRON_HORN_MID",  ["cCuC", "CuuC", "cCCc", "cCCc"])
    paint("PAULDRON_HORN_TIP",  ["bIBb", "BBIB", "bBBb", "cbbc"])
    paint("EMPTY_TRANS", ["."])

    # ==================== HÀNG 1 & 3: NGỰC DUNG NHAM, LƯNG, ĐAI EO, CHÂN, ỦNG ====================
    paint("CHEST_CAVITY", [
        "1232rr2321",
        "1222vf2221",
        "122rvFv221",
        "122vfFf221",
        "122vFYFv21",
        "12rvFYFv21",
        "122fFYYf21",
        "122fFYYf21",
        "122vfFFv21",
        "1222vff221",
        "1222rr2221",
        "0111cc1110",
    ], emit_glow=True)
    paint("CHEST_PECTORAL", ["12321", "23432", "23432", "12321", "12221", "c111c"])
    paint("CHEST_FRONT", [
        "11233211",
        "12344321",
        "12333321",
        "122dd221",
        "122DD221",
        "122dd221",
        "122DD221",
        "122dd221",
        "12333321",
        "12233221",
        "1ccCCcc1",
        "011cc110",
    ])
    paint("CHEST_CORE", [
        "dDDd", "DssD", "dfFd", "dFYd", "dYYd",
        "dFYd", "dfFd", "DssD", "dDDd", "rRRr",
    ], emit_glow=False)
    paint("CHEST_BACK", [
        "11233211",
        "123oo321",
        "123Op321",
        "123oo321",
        "123Op321",
        "123oo321",
        "123Op321",
        "123oo321",
        "123Op321",
        "123oo321",
        "1ccCCcc1",
        "011cc110",
    ])
    paint("CHEST_SIDE", [
        "1231", "1341", "1231", "1221",
        "1231", "1341", "1221", "1121",
        "1231", "1cC1", "cCCc", "0110",
    ])
    paint("BACK_SHELL", [
        "12op21", "23po32", "12op21", "23po32", "12op21",
        "23po32", "12op21", "23po32", "12op21", "11oo11",
    ])
    paint("PAULDRON_FRONT", ["123321", "234432", "234432", "123321", "122221", "c1cc1c"])
    paint("PAULDRON_OUT",   ["123321", "234432", "234432", "123321", "122221", "c1cc1c"])
    paint("PAULDRON_TOP",   ["123321", "234432", "234432", "123321", "122221", "c1cc1c"])
    paint("ARM_SLEEVE", [
        "aAAa", "A23A", "aAAa", "A32A", "aAAa", "A23A",
        "aAAa", "A32A", "aAAa", "a22a", "aaaa",
    ])
    paint("ARM_CAP",          ["aaaa", "aAAa", "aAAa", "aaaa"])
    paint("ARM_BAND",         ["12321", "c121c"])
    paint("GAUNTLET_CUFF",    ["123321", "234432", "c1CC1c", "11cc11"])
    paint("WAIST_BELT_FRONT", ["1123443211", "c1cC22Cc1c"])
    paint("WAIST_BUCKLE", [
        "1341",
        "cFf1",
        "cFF1",
        "1cc1",
    ], emit_glow=True)
    paint("HIP_TASSET",  ["1231", "13C1", "2342", "12C1", "c11c"])
    paint("ASH_STONE",   ["1231", "2342", "1231", "0120"])
    paint("KNEE_TAB",    ["1341", "2342", "1231", "c11c"])
    paint("LEG_THIGH",   ["1221", "1331", "2342", "1331", "1231", "1221", "1121", "c11c"])
    paint("LEG_BELT",    ["12321", "23432", "c111c"])
    leg_front_r = ["1221", "1331", "2342", "1331", "1231", "1221", "1121", "c11c"]
    paint("LEG_FRONT_R", leg_front_r)
    paint("LEG_FRONT_L", [row[::-1] for row in leg_front_r])
    leg_back_l = ["1121", "1231", "1231", "1221", "1231", "1121", "1111", "0110"]
    paint("LEG_BACK_L",  leg_back_l)
    paint("LEG_BACK_R",  [row[::-1] for row in leg_back_l])
    paint("LEG_SIDE",    ["1221", "1331", "2342", "1331", "1231", "1221", "1121", "c11c"])
    paint("BOOT_CUFF",   ["123321", "cCCuCc", "11cc11"])
    paint("BOOT_FRONT",  ["12321", "13431", "13431", "12321", "12221", "c111c"])
    boot_side_r = ["12321", "13431", "13431", "12321", "11221", "c111c"]
    paint("BOOT_SIDE_R", boot_side_r)
    paint("BOOT_SIDE_L", [row[::-1] for row in boot_side_r])
    paint("BOOT_BACK",   ["12321", "13431", "12321", "12221", "11211", "c111c"])
    paint("BOOT_SOLE",   ["01110", "12321", "12321", "12221", "01110"])
    paint("BOOT_CLAW",   ["IB", "bB"])
    paint("BOOT_CLAW_IVORY", ["BIBB", "IBIB", "BIBb", "bBBb"])

    # ==================== HÀNG 4 & 5: ĐỔ BÓNG LỒI MỀM #2D272E + KHE NỨT THAN HỒNG #FF6A00 LOANG ĐỎ SẪM! ====================
    # 1. LƯNG MŨ (16x14): Viền đen tro #151216 & đỏ huyết long #4A0E12, lồi mềm #2D272E, 2 khe nứt than hồng #FF6A00 loang đỏ sẫm!
    paint("HELM_BACK_VEIN", [
        "111111cccc111111",
        "1233321001233321",
        "123gvg1001gvg321",
        "123gfg1001gfg321",
        "12gvfg1001gfvg21",
        "123gFg1001gFg321",
        "123gfg1001gfg321",
        "12gvFg1001gFvg21",
        "123gfg1001gfg321",
        "123gvg1001gvg321",
        "1223g210012g3221",
        "1223321001233221",
        "1122221001222211",
        "c11111cccc11111c",
    ], emit_glow=True)

    # 2. SỐNG GAI VÂY RỒNG (6x8): gốc đen tro #151216 -> vây đỏ sẫm huyết long #4A0E12 -> sống xám tro ấm #2D272E/#3D353F!
    paint("DRAGON_FIN_SPINE", [
        "11cC34",
        "12cC33",
        "11cC34",
        "12cC33",
        "11cC34",
        "12cC33",
        "01cC23",
        "011c22",
    ])

    # 3. 2 CẶP TẤM VẢY MANG RỒNG ÔM HAI BÊN SAU GÁY (8x10): đổ bóng lồi #2D272E + khe mang đỏ huyết long #4A0E12!
    paint("GILL_SCALE_PLATE", [
        "11233211",
        "12344321",
        "12343cC1",
        "13443Cu1",
        "12343cC1",
        "12343221",
        "12332cC1",
        "11232Cu1",
        "c123321c",
        "0c1cc1c0",
    ])

    # 4. BA TẦNG GIÁP VAI VẢY RỒNG XẾP LỚP (ĐỔ BÓNG LỒI TỰ NHIÊN #2D272E + KHE THAN HỒNG #FF6A00 LOANG ĐỎ SẪM!)
    paint("PAULDRON_TIER1_SCALE", [
        "1122332211",
        "1234444321",
        "1234444321",
        "1223333221",
        "c11222211c",
        "cccccccccc",
    ])
    paint("PAULDRON_TIER2_VEIN", [
        "111223322111",
        "123333333321",
        "12gvg3333321",
        "123gfg333321",
        "123gvFfg3321",
        "12333gvFfg21",
        "123333gvgf21",
        "12333333gv21",
        "112223322211",
        "c111cccc111c",
    ], emit_glow=True)
    paint("PAULDRON_FRONT_VEIN", [
        "111223322111",
        "123333333321",
        "12gvg3333321",
        "123gfFg33321",
        "12333gfFg321",
        "1233333gfvg1",
        "112223322211",
        "c111cccc111c",
    ], emit_glow=True)
    paint("PAULDRON_TIER3_SCALE", [
        "cccccccccc",
        "1233443321",
        "1234444321",
        "1233443321",
        "1122332211",
        "c111cc111c",
    ])
    paint("PAULDRON_INNER_RED", [
        "11cc11",
        "cCuuCc",
        "cCCCCc",
        "cCuuCc",
        "cCccCc",
        "cCuuCc",
        "cCCCCc",
        "11cc11",
    ])

    # Nẹp viền tối thanh thoát (#151216 + #4A0E12 + #2D272E — 0% vàng đồng!)
    paint("ASH_BLOOD_EDGE", [
        "1231",
        "c34c",
        "1231",
        "0cc0",
    ])
    paint("CRIMSON_SCALE_SUB", [
        "cCuuCc",
        "cCCCCc",
        "CuuuCC",
        "cCCCCc",
        "cCccCc",
        "cCuuCc",
    ])
    paint("ANKLE_JOINT_RED", [
        "11cccc11",
        "cCuuuuCc",
        "cCC33CCc",
        "cCuuuuCc",
        "cCCccCCc",
        "11cccc11",
    ])

    # 5. TẤM CHẮN CẲNG TAY (10x12) & BAO TAY (10x8): KHE NỨT THAN HỒNG MẢNH #FF6A00 LOANG VIỀN ĐỎ SẪM!
    paint("FOREARM_VAMBRACE_VEIN", [
        "1123333211",
        "1234334321",
        "1233gvg321",
        "1233gfg321",
        "123gvFg321",
        "1233gfg321",
        "1233gFvg21",
        "1233gfg321",
        "123gvFg321",
        "1233gfg321",
        "1123gvg211",
        "c111cc111c",
    ], emit_glow=True)
    paint("GAUNTLET_CUFF_VEIN", [
        "1123333211",
        "1233gvg321",
        "1233gfg321",
        "123gvFg321",
        "1233gfg321",
        "1123gvg211",
        "1cCCCCCCc1",
        "c111cc111c",
    ], emit_glow=True)

    # 6. 2 TẤM VÁY GIÁP VẢY RỒNG HÔNG (HIP TASSETS, 8x10): Đen Tro #151216 + Đỏ Sẫm Huyết Long #4A0E12/#6A1418 + Lồi #2D272E!
    paint("HIP_TASSET_DRAGON", [
        "11233211",
        "12cCCc21",
        "1cCuuCc1",
        "12344321",
        "1cCuuCc1",
        "1cCCCCc1",
        "12344321",
        "1cCuuCc1",
        "c123321c",
        "0c1cc1c0",
    ])

    # 7. TẤM BẢO VỆ ĐẦU GỐI HÌNH VẢY NHỌN (POLEYN, 10x10): Đổ bóng lồi mềm #2D272E/#3D353F, viền tối #151216/#4A0E12!
    paint("POLEYN_SCALE_BRONZE", [
        "1112332111",
        "1233443321",
        "1234444321",
        "1234554321",
        "1234444321",
        "1223443221",
        "c12333321c",
        "0c123321c0",
        "00c1221c00",
        "000cccc000",
    ])

    # 8. ỐNG CHÂN ỦNG, ĐÙI & NGỰC: Đổ bóng khối 3D lồi mềm #2D272E, rãnh tối #151216/#4A0E12 (0% viền vàng!)
    paint("GREAVE_FRONT_BRONZE", [
        "11233211",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12233221",
        "12233221",
        "11233211",
        "c11cc11c",
    ])
    greave_side_r = [
        "11233211",
        "1cCuuCC1",
        "12343221",
        "12344321",
        "12344321",
        "12343211",
        "12233211",
        "11232111",
        "11222111",
        "c11cc11c",
    ]
    paint("GREAVE_SIDE_BRONZE_R", greave_side_r)
    paint("GREAVE_SIDE_BRONZE_L", [row[::-1] for row in greave_side_r])
    paint("THIGH_SCALE_BRONZE", [
        "11233211",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12233221",
        "12344321",
        "12233221",
        "1cCCCCc1",
        "111cc111",
    ])
    paint("CHEST_PECTORAL_BRONZE", [
        "11233211",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12344321",
        "12233221",
        "12344321",
        "1cCCCCc1",
        "111cc111",
    ])

    # ==================== HÀNG 2: 6 TẤM MÀNG CÁNH DƠI ĐỎ THẪM (GIỮ NGUYÊN PADDING SẠCH 100%) ====================
    def build_wing_mem_rows(w: int, h: int, t0: float, t1: float, y0: float, y1: float, top_fn, bot_fn):
        rows = []
        for r in range(h):
            y = y1 - (r + 0.5) / h * (y1 - y0)
            chars = []
            for c in range(w):
                t = t1 - (c + 0.5) / w * (t1 - t0)
                yt = top_fn(t)
                yb = bot_fn(t)
                if yb <= y <= yt:
                    d_top = yt - y
                    d_bot = y - yb
                    if d_top < 0.85 or d_bot < 0.75:
                        chars.append("w")
                    elif ((c * 3 + r) % 5 == 0) or (2.2 < d_top < 5.5 and (c + r) % 2 == 0):
                        chars.append("m")
                    else:
                        chars.append("W")
                else:
                    chars.append(".")
            rows.append("".join(chars))
        return rows

    def arch(t, ta, ya, tb, yb, lift):
        u = max(0.0, min(1.0, (t - ta) / max(1e-5, tb - ta)))
        return ya + (yb - ya) * u + lift * 4.0 * u * (1.0 - u)

    mem_inner_r = build_wing_mem_rows(
        10, 16, 0.0, 6.30, 14.50, 25.50,
        top_fn=lambda t: 21.50 + (25.30 - 21.50) * min(1.0, max(0.0, t / 6.20)),
        bot_fn=lambda t: arch(t, 0.0, 14.90, 5.80, 14.70, lift=2.55) if t <= 5.80 else 14.70 + (t - 5.80) * 0.4,
    )
    mem_mid_r = build_wing_mem_rows(
        12, 20, 5.70, 13.50, 14.30, 28.10,
        top_fn=lambda t: 25.30 + (27.90 - 25.30) * min(1.0, max(0.0, (t - 6.20) / (13.00 - 6.20))),
        bot_fn=lambda t: (
            arch(t, 5.80, 14.70, 9.60, 14.50, lift=2.90)
            if t <= 9.60
            else arch(t, 9.60, 14.50, 13.40, 15.10, lift=3.10)
        ),
    )
    mem_outer_r = build_wing_mem_rows(
        12, 18, 13.00, 20.80, 14.90, 28.10,
        top_fn=lambda t: 27.90 + (25.30 - 27.90) * min(1.0, max(0.0, (t - 13.00) / (20.60 - 13.00))),
        bot_fn=lambda t: (
            arch(t, 13.40, 15.10, 17.40, 17.70, lift=2.80)
            if t <= 17.40
            else (17.70 + (25.30 - 17.70) * (max(0.0, min(1.0, (t - 17.40) / (20.60 - 17.40))) ** 0.72))
        ),
    )
    paint("WING_MEM_INNER_R", mem_inner_r)
    paint("WING_MEM_MID_R",   mem_mid_r)
    paint("WING_MEM_OUTER_R", mem_outer_r)
    paint("WING_MEM_INNER_L", [row[::-1] for row in mem_inner_r])
    paint("WING_MEM_MID_L",   [row[::-1] for row in mem_mid_r])
    paint("WING_MEM_OUTER_L", [row[::-1] for row in mem_outer_r])

    for k in ("WING_MEM_INNER_R", "WING_MEM_MID_R", "WING_MEM_OUTER_R", "WING_MEM_INNER_L", "WING_MEM_MID_L", "WING_MEM_OUTER_L"):
        x0, y0, w, h = REG[k]
        sub_a = diff[y0:y0 + h, x0:x0 + w, 3]
        assert np.all((sub_a == 0) | (sub_a == 255)), f"Non-binary alpha in {k}"
        pad = diff[y0 - 2:y0 + h + 2, x0 - 2:x0 + w + 2, 3].copy()
        pad[2:2 + h, 2:2 + w] = 0
        assert not np.any(pad != 0), f"Non-zero padding around {k}"

    glow_px = int(np.sum(glow[:, :, 3] > 0))
    opaque_px = int(np.sum(diff[:, :, 3] > 0))
    out_dir = ASSETS / "textures" / "armor"
    out_dir.mkdir(parents=True, exist_ok=True)
    Image.fromarray(diff, "RGBA").save(out_dir / "cinder_dragon_armor.png")
    Image.fromarray(glow, "RGBA").save(out_dir / "cinder_dragon_armor_glowmask.png")
    print(f"TEX_ARMOR_OK: {TEX_W}x{TEX_H} (glowTexels={glow_px}/{opaque_px} = {100.0 * glow_px / max(1, opaque_px):.1f}%)")
    return diff.astype(np.float32), glow.astype(np.float32)


def update_armor_item_icons():
    PAL = {
        ".": (0, 0, 0, 0),
        "0": (12, 10, 13, 255),
        "1": (21, 18, 22, 255),       # #151216 đen tro sâu
        "2": (32, 28, 33, 255),
        "3": (45, 39, 46, 255),       # #2D272E xám tro ấm
        "4": (62, 54, 64, 255),
        "c": (74, 14, 18, 255),       # #4A0E12 đỏ sẫm huyết long
        "C": (110, 20, 24, 255),
        "B": (140, 125, 112, 255),    # #8C7D70 xám ngà tro trầm
        "I": (168, 152, 138, 255),
        "f": (255, 106, 0, 255),      # #FF6A00 than hồng
        "F": (255, 162, 28, 255),
        "Y": (255, 224, 96, 255),
    }
    SPRITES = {
        "cinder_dragon_helmet": [
            "................",
            ".0B0...0B0..0B0.",
            ".0CB0.00C0.0BC0.",
            "..0Cc002200cC0..",
            "..020134431020..",
            ".0C0123443210C0.",
            ".020F034430F020.",
            "..00Y023320Y00..",
            "..013430034310..",
            "..01B234432B10..",
            "..0cB.0000.Bc0..",
            "..02B......B20..",
            "...00......00...",
            "................",
            "................",
            "................",
        ],
        "cinder_dragon_chestplate": [
            ".0B..........B0.",
            ".0CB0......0BC0.",
            "0c3f430..034f3c0",
            "013431C00C134310",
            ".01ccC0fF0Ccc10.",
            "..01340FY04310..",
            "..01340YY04310..",
            "..01340FY04310..",
            "..01330fF03310..",
            "..0C13133131C0..",
            "..0C1CC11CC1C0..",
            "..0C013FY310C0..",
            "...0.01cc10.0...",
            "......0CC0......",
            ".......00.......",
            "................",
        ],
        "cinder_dragon_leggings": [
            "................",
            "..000000000000..",
            ".013331CC133310.",
            ".01CC313313CC10.",
            ".01C340cc043C10.",
            ".013420CC024310.",
            ".01330.00.03310.",
            ".0C320....023C0.",
            ".01440....04410.",
            ".01330....03310.",
            ".00c00....00c00.",
            ".01320....02310.",
            ".01210....01210.",
            "..000......000..",
            "................",
            "................",
        ],
        "cinder_dragon_boots": [
            "................",
            "................",
            "................",
            "..0cc0....0cc0..",
            ".0cCCc0..0cCCc0.",
            ".013310..013310.",
            ".013410..014310.",
            ".013410..014310.",
            ".012310..013210.",
            "0c23310..01332c0",
            "0C23210..01232C0",
            "0BC2210..0122CB0",
            "0B00000..00000B0",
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
    print("ICONS_OK: Updated 4 Cinder Dragon Armor v5 16x16 icons")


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

    def raster(face_list, view_mat, w, h, sc, center, ambient=0.58, bg=(24, 24, 30)):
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

    ctr_full    = np.array([0.0, 18.5,  1.5], dtype=np.float64)
    ctr_upper_f = np.array([0.0, 24.5, -1.6], dtype=np.float64)
    ctr_helm_b  = np.array([0.0, 27.5, +2.0], dtype=np.float64)
    ctr_lower   = np.array([0.0,  7.5, -1.0], dtype=np.float64)

    pw, ph = 480, 480
    im_front  = raster(armor_faces, cam_mat(180,  4), pw, ph,  9.2, ctr_full,    ambient=0.58, bg=(24, 24, 30))
    im_34f    = raster(armor_faces, cam_mat(136,  6), pw, ph, 10.6, ctr_full,    ambient=0.58, bg=(24, 24, 30))
    im_back   = raster(armor_faces, cam_mat(0,    6), pw, ph,  8.6, ctr_full,    ambient=0.58, bg=(26, 26, 34))
    im_head_f = raster(armor_faces, cam_mat(158,  4), pw, ph, 16.5, ctr_upper_f, ambient=0.54, bg=(20, 20, 26))
    im_head_b = raster(armor_faces, cam_mat(24,   6), pw, ph, 17.5, ctr_helm_b,  ambient=0.52, bg=(20, 20, 26))
    im_legs   = raster(armor_faces, cam_mat(150,  6), pw, ph, 19.0, ctr_lower,   ambient=0.56, bg=(22, 22, 28))

    sheet = Image.new("RGB", (pw * 3, ph * 2), (14, 13, 16))
    panels = [
        (im_front,  0, 0, "1. FRONT HERO v5: #151216 ASH + #2D272E CONVEX + #4A0E12 BLOOD"),
        (im_34f,    1, 0, "2. 3/4 VIEW v5: ZERO GOLD FRAME + #FF6A00 EMBER CRACKS + ELBOW FINS"),
        (im_back,   2, 0, "3. BACK FULL v5: SLIM DORSAL FINS + GILL FRILLS + TAIL CRYSTAL"),
        (im_head_f, 0, 1, "4. CLOSE-UP: #8C7D70 ASH-IVORY HORNS + GLOWING EYES + CHEST LAVA"),
        (im_head_b, 1, 1, "5. CLOSE-UP BACK: SLIM DORSAL FINS + #FF6A00 EMBER CRACK HALO"),
        (im_legs,   2, 1, "6. CLOSE-UP LOWER: HIP TASSETS + SOFT CONVEX POLEYN + ASH CLAWS"),
    ]
    dr = ImageDraw.Draw(sheet)
    for im, gx, gy, title in panels:
        sheet.paste(im, (gx * pw, gy * ph))
        dr.text((gx * pw + 8, gy * ph + 8), title, fill=(246, 212, 184))

    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    out_preview = PREVIEW_DIR / "cinder_dragon_armor_preview_v5.png"
    sheet.save(out_preview)
    print(f"PREVIEW_OK: {out_preview}")


if __name__ == "__main__":
    geo_data, cubes = build_cinder_dragon_armor_geo()
    build_cinder_dragon_armor_animations()
    diff_img, glow_img = build_cinder_dragon_armor_textures()
    update_armor_item_icons()
    render_multi_angle_preview(geo_data, diff_img, glow_img)
    print(f"ALL_DONE: Cinder Dragon Armor v5 (Sleek Volcanic Ash + Dragon-Blood Crimson + Smoldering #FF6A00 Embers + 30% Slimmer Trims, {cubes} cubes)")

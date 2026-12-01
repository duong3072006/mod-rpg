#!/usr/bin/env python3
"""
Bộ sinh 1:1 **Cerberus Armor v2 — Hellhound Warden Edition** (`abyssalrpg`, Minecraft 1.21.1 Fabric + GeckoLib 4.8.3):
Giữ nguyên bản sắc đặc trưng (3 đầu chó địa ngục + xích sắt + lửa địa ngục + Song Đao Cánh Tay co rút + đồng bộ ánh nhìn 3 đầu)
nhưng nâng cấp toàn diện phom khối 3D, bảng màu Hắc Diện Tím Than / Sắt Hun Khói & hiệu ứng loang màu (Gradient Bleed):

  1. Mũ Giáp Đầu Sói Chính (`armorHead` + `cerberus_helm_jaw` + `cerberus_ear_r/l`):
     - Bịt kín 100% 2 khe hở màu xám hai bên má/gáy bằng lớp sọ kín chồng khít + bờm lông cháy xù ôm liền cổ gáy.
     - Hạ gọn đỉnh hộp ôm sát đầu, mõm sói vát nhọn sắc cạnh (hàm há gầm lửa) & đôi tai sói nhọn vuốt hơi ngả về sau.
  2. 2 Đầu Chó Trên Vai (`cerberus_shoulder_head_r/l` + `cerberus_shoulder_jaw_r/l`) & Giáp Vai Bọc Bờm Lông Xù:
     - Xoay 2 đầu vai chếch ra ngoài (`Yaw: ±18°`, `Pitch: -8°`) với hàm hé mở gầm gừ (hòa quyện tự nhiên vào bờm cổ).
     - Đắp giáp vai bọc bờm lông cháy xù (`CHARRED_MANE`) nối liền từ cổ xuống ôm lấy gốc 2 đầu vai, xóa hoàn toàn khối hộp rời.
  3. Tách Biệt 100% Mặt Trước & Mặt Sau (`armorBody` + `cerberus_magma_core` + `cerberus_pelt_upper/lower` + `cerberus_back_chain_r/l` + `cerberus_tail`):
     - Ngực: Xóa dải dung nham dọc phẳng lì; thay bằng giáp ức dày hình chữ V ôm Lõi Lò Lửa Địa Ngục cỡ vừa ở tâm,
       siết chặt bằng dây xích sắt 3D bản dày có mắt xích rõ nét (lỗ xích alpha-cutout).
     - Lưng: Xóa sạch dải dung nham & chữ X copy từ ngực; thay bằng **Tấm Bờm Lông Địa Ngục rách tơi (Tattered Hellhound Pelt)**
       rủ từ bả vai xuống thắt lưng với gấu rách cháy than hồng, kèm 2 đoạn xích sắt đứt rủ nhẹ & đuôi gai ngắn ở thắt lưng (không cánh).
  4. Eo, Tay & Chân:
     - Xóa 3 chấm vuông đỏ & vạch thẳng kiểu robot ở cổ tay; thay bằng **còng sắt địa ngục (Shackles)**, giáp cẳng tay vát nhọn
       có vết nứt lửa hữu cơ (giữ trọn vẹn khớp khuỷu `armorRight/LeftForearm` & lưỡi đao co rút `cerberus_arm_blade_r/l`).
     - Thêm **đai lưng xích sắt 3D** & **tà giáp/lông hông vát chéo** phá dáng hộp chữ nhật ở eo.
     - Gọt gọn ủng hộp vuông, bổ sung **khiên đầu gối hình mũi nhọn** & **3 móng vuốt sói lớn** nổi bật ở mũi ủng.
  5. Base Texture (`256x256`) & `_glowmask.png` (`RenderType.entityTranslucentEmissive`):
     - Nền Hắc Diện Tím Than (`#161220 -> #2A223A`) đánh soft convex shading + vân lông cháy xù + Sắt Hun Khói (`#36333D -> #544F5E`).
     - Gradient Bleed mượt (`#FFC400 -> #FF3B00 -> #6E0F0F`) cho mắt/miệng 3 đầu, lõi ngực, vết nứt hữu cơ & gấu cháy bờm lưng.

Chạy: python tools/generate_cerberus_armor_model.py
"""

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
PREVIEW_DIR = ROOT / "tools" / "cerberus_armor_previews"

TEX_W = 256
TEX_H = 256

REG = {
    # ==================== HÀNG 0 (y=0..18): VẬT LIỆU HẮC DIỆN TÍM THAN, SẮT HUN KHÓI, MẮT, NANH, VUỐT, LÕI LỬA ====================
    "OBS_DARK":         (  0,   0, 14, 14),  # Hắc diện tím than sâu #161220
    "OBS_MID":          ( 16,   0, 14, 14),  # Hắc diện tím than trung #1F192E
    "OBS_PLATE":        ( 32,   0, 14, 14),  # Tấm giáp tím than lồi mềm #2A223A
    "OBSIDIAN_HORN":    ( 48,   0, 14, 14),  # Tai sói / gai obsidian vuốt ngược
    "OBSIDIAN_TIP":     ( 64,   0, 12, 12),  # Chóp tai / chóp gai sắc lạnh
    "IRON_CHAIN":       ( 78,   0, 14, 14),  # Sắt hun khói mắt xích cạnh #36333D -> #544F5E
    "IRON_SHACKLE":     ( 94,   0, 16, 14),  # Còng sắt địa ngục có đinh tán nổi
    "IRON_CLASP":       (112,   0, 14, 14),  # Chốt khóa / vòng neo xích sắt hun khói
    "CLAW_WOLF":        (128,   0, 14, 16),  # Móng vuốt sói lớn (gốc tối + khe than hồng -> lưỡi xám ngà sắc!)
    "DORSAL_SPIKE":     (144,   0, 12, 14),  # Gai sống đuôi / sống gáy
    "EYE_RED":          (158,   0, 10,  6),  # Mắt đầu chính (đỏ cam loang vàng)
    "EYE_SMALL_RED":    (170,   0,  8,  5),  # Mắt đầu vai trái (Fire - đỏ cam)
    "EYE_SMALL_PURPLE": (170,   7,  8,  5),  # Mắt đầu vai phải (Shadow - tím rực)
    "FANG_IVORY":       (180,   0,  6, 10),  # Răng nanh ngà sắc
    "NOSE_DARK":        (188,   0, 10,  6),  # Chóp mũi sói hắc diện
    "FURNACE_CORE":     (200,   0, 16, 16),  # Lõi Lò Lửa Địa Ngục (#FFC400 -> #FF3B00 -> #6E0F0F + khung sắt đen!)
    "FURNACE_CORE_HOT": (203,   3, 10, 10),  # Tâm phát sáng mạnh nhất của FURNACE_CORE (100% alpha=255 vàng trắng-cam trên glowmask gốc!)
    "MOLTEN_CRACK":     (218,   0, 14, 16),  # Họng lửa / khe dung nham loang màu
    "MOLTEN_CRACK_HOT": (221,   2,  7, 12),  # Khe sáng lửa mảnh rực nhất bên trong MOLTEN_CRACK (trên glowmask gốc!)
    "BOOT_SOLE":        (234,   0, 12, 12),  # Đế ủng tối bền chắc

    # ==================== HÀNG 1 (y=20..50): TẤM GIÁP THÂN, MŨ & CẦU VAI PHÂN TÁCH RÕ MẶT TRƯỚC - MẶT SAU ====================
    "CHEST_FRONT_CAV":  (  0,  20, 22, 26),  # Nền ngực có quầng lửa loang cục bộ quanh lõi tâm (0 dải dọc từ cổ xuống bụng!)
    "CHEST_BACK_PLATE": ( 24,  20, 22, 26),  # Mặt lưng giáp tím than + khớp xương sống sắt hun khói (0 dải dung nham, 0 chữ X!)
    "CHEST_SIDE":       ( 48,  20, 14, 26),  # Hông giáp thân
    "CHEST_V_R":        ( 64,  20, 18, 22),  # Tấm ức chữ V phải (đánh khối lồi mềm + loang nhiệt nhẹ mép trong!)
    "CHEST_V_L":        ( 84,  20, 18, 22),  # Tấm ức chữ V trái
    "ABDOMEN_PLATE":    (104,  20, 18, 18),  # Giáp bụng dưới phân đốt sạch gọn (0 dải dung nham!)
    "HELM_TOP":         (124,  20, 18, 18),  # Đỉnh mũ sói ôm sát đầu
    "HELM_SIDE":        (144,  20, 18, 18),  # Thành bên & má mũ kín mít (khe lửa xéo thái dương)
    "HELM_BACK":        (164,  20, 18, 18),  # Gáy mũ bọc bờm lông cháy xù (0 khe hở xám!)
    "HELM_SNOUT_TOP":   (184,  20, 16, 14),  # Sống mõm sói sắc cạnh
    "HELM_SNOUT_SIDE":  (202,  20, 16, 12),  # Má mõm sói + vệt nứt lửa mảnh
    "PAULDRON_PLATE":   (220,  20, 20, 20),  # Giáp vai vát cong có vết nứt lửa hữu cơ

    # ==================== HÀNG 2 (y=52..96): CẲNG TAY, GĂNG, LƯỠI ĐAO, CHÂN, KHIÊN GỐI & ỦNG GỌN ====================
    "ARM_BICEP":        (  0,  52, 16, 18),  # Bắp tay giáp tím than phân tầng
    "FOREARM_FRONT":    ( 18,  52, 16, 22),  # Mặt trước cẳng tay vát nhọn (0 chấm vuông robot!)
    "FOREARM_OUTER":    ( 36,  52, 18, 24),  # Mặt ngoài cẳng tay có vết nứt lửa hữu cơ uốn lượn
    "GAUNTLET_HAND":    ( 56,  52, 16, 16),  # Bàn tay bọc giáp tím than + nếp khớp sắt hun khói
    "BLADE_FIN_SIDE":   ( 74,  52, 18, 28),  # Song Đao Cánh Tay co rút (`cerberus_arm_blade_r/l`)
    "LEG_FRONT":        ( 94,  52, 16, 24),  # Đùi trước tím than có vết nứt lửa hữu cơ + đai sắt
    "LEG_SIDE":         (112,  52, 16, 24),  # Mặt bên đùi
    "LEG_BACK":         (130,  52, 16, 24),  # Mặt sau đùi
    "KNEE_SHIELD":      (148,  52, 16, 20),  # Khiên đầu gối hình mũi nhọn sắc nét + khe than hồng tâm
    "BOOT_FRONT":       (166,  52, 18, 20),  # Ống ủng trước gọt gọn + vết nứt lửa mảnh
    "BOOT_SIDE":        (186,  52, 18, 20),  # Thành bên ủng gọt gọn (0 vạch ngang kiểu thành lũy!)
    "BOOT_HEEL":        (206,  52, 16, 18),  # Gót ủng bọc sắt hun khói
    "CHARRED_MANE":     (224,  52, 28, 28),  # Bờm lông cháy xù (bọc liền cổ -> gốc 2 đầu vai & sau gáy!)

    # ==================== HÀNG 3 (y=102..152): ALPHA-CUTOUT (MẮT XÍCH LỖ RỖNG, TÀ LÔNG HÔNG, LỬA GÓT GỌN) — PADDING >= 4px! ====================
    "HIP_TASSET":       (  4, 104, 24, 34),  # Tà giáp/lông hông vát chéo có gấu rách cháy than hồng!
    "CHAIN_LINK_FACE":  ( 36, 104, 18, 22),  # Mắt xích sắt hun khói 3D có lỗ rỗng ở giữa!
    "FLAME_HEEL":       ( 62, 104, 14, 18),  # Lửa gót ủng nhỏ gọn có gradient bleed (#FFC400 -> #FF3B00 -> #6E0F0F)
    "FLAME_SIDE":       ( 84, 104, 14, 16),  # Lửa bên gót nhỏ gọn

    # ==================== HÀNG 4 (y=160..248): TẤM BỜM LÔNG ĐỊA NGỤC RÁCH TƠI SAU LƯNG (TATTERED HELLHOUND PELT) — PADDING >= 4px! ====================
    "PELT_UPPER":       (  4, 164, 56, 40),  # Nửa trên tấm bờm lông địa ngục rủ từ bả vai (vân lông xù tím than + khuy sắt)
    "PELT_LOWER":       ( 68, 164, 62, 48),  # Nửa dưới tấm bờm rách tơi cắt alpha nham nhở + viền gấu cháy than hồng!
    # Vùng con tái sử dụng trực tiếp từ PELT_UPPER & PELT_LOWER (0 chỉnh sửa PNG, 0 đường phát sáng dọc ở mép nối!)
    "PELT_FUR_CLEAN":   ( 10, 169, 44, 30),  # 100% lông bờm tối xếp tầng không khuy sắt, không phát sáng (dùng cho lưng & vai!)
    "PELT_HEM_WRAP":    ( 74, 164, 49, 48),  # Lông tối ở trên -> mép gấu rách cháy than hồng phát sáng ở dưới (quấn eo 360°!)
    "PELT_HEM_L":       ( 74, 164, 26, 48),  # Biến thể rách cháy trái cho vạt quấn Broly (tránh lặp răng cưa!)
    "PELT_HEM_M":       ( 86, 164, 26, 48),  # Biến thể rách cháy giữa cho góc hông quấn Broly
    "PELT_HEM_R":       ( 97, 164, 26, 48),  # Biến thể rách cháy phải cho vạt quấn Broly
    "EMPTY_TRANS":      (250, 250,  2,  2),
}

CUTOUT_KEYS = ("HIP_TASSET", "CHAIN_LINK_FACE", "FLAME_HEEL", "FLAME_SIDE", "PELT_UPPER", "PELT_LOWER")


SUBRECT_KEYS = (
    "FURNACE_CORE_HOT", "MOLTEN_CRACK_HOT",
    "PELT_FUR_CLEAN", "PELT_HEM_WRAP", "PELT_HEM_L", "PELT_HEM_M", "PELT_HEM_R",
)


def verify_uv_layout():
    occupied = {}
    for k, (x0, y0, w, h) in REG.items():
        assert x0 >= 0 and y0 >= 0 and x0 + w <= TEX_W and y0 + h <= TEX_H, f"OOB: {k}"
        if k in SUBRECT_KEYS:
            continue
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                assert (x, y) not in occupied, f"UV overlap at ({x},{y}): {occupied[(x, y)]} vs {k}"
                occupied[(x, y)] = k
    for k in CUTOUT_KEYS:
        x0, y0, w, h = REG[k]
        for y in range(max(0, y0 - 4), min(TEX_H, y0 + h + 4)):
            for x in range(max(0, x0 - 4), min(TEX_W, x0 + w + 4)):
                if x0 <= x < x0 + w and y0 <= y < y0 + h:
                    continue
                assert (x, y) not in occupied, f"Cutout padding violated near {k} at ({x},{y}) by {occupied[(x,y)]}"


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


def matrix_to_bedrock_euler(M):
    ry_rad = math.asin(max(-1.0, min(1.0, -float(M[2, 0]))))
    if abs(math.cos(ry_rad)) > 1e-5:
        rx_rad = -math.atan2(float(M[2, 1]), float(M[2, 2]))
        rz_rad = -math.atan2(float(M[1, 0]), float(M[0, 0]))
    else:
        rx_rad = 0.0
        rz_rad = -math.atan2(-float(M[0, 1]), float(M[1, 1]))
    rot = [math.degrees(rx_rad), math.degrees(ry_rad), math.degrees(rz_rad)]
    assert np.allclose(bedrock_rot_matrix(rot), M, atol=1e-4), f"Euler mismatch for {rot}"
    return rot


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


def place_in_frame(frame_origin, frame_R, local_center, size, mat: str, local_rot=None, face_mats=None) -> dict:
    p0 = np.array(frame_origin, dtype=np.float64)
    lc = np.array(local_center, dtype=np.float64)
    wc = p0 + frame_R @ lc
    R_loc = bedrock_rot_matrix(local_rot) if local_rot is not None else np.eye(3, dtype=np.float64)
    R_world = frame_R @ R_loc
    w_rot = matrix_to_bedrock_euler(R_world)
    return make_centered_cube(tuple(wc), size, mat, rot=w_rot, face_mats=face_mats)


def make_segment_cube(p0, p1, w: float, h: float, mat: str, pad: float = 0.0, face_mats=None) -> dict:
    a = np.array(p0, dtype=np.float64)
    b = np.array(p1, dtype=np.float64)
    d = b - a
    length = float(np.linalg.norm(d))
    if length < 1e-5:
        return make_centered_cube(tuple(a), (w, h, 0.2), mat, face_mats=face_mats)
    ez = d / length
    up = np.array([0.0, 1.0, 0.0], dtype=np.float64)
    if abs(float(np.dot(ez, up))) > 0.96:
        up = np.array([1.0, 0.0, 0.0], dtype=np.float64)
    ex = np.cross(up, ez)
    ex /= np.linalg.norm(ex)
    ey = np.cross(ez, ex)
    ey /= np.linalg.norm(ey)
    M = np.column_stack([ex, ey, ez])
    rot = matrix_to_bedrock_euler(M)
    mid = (a + b) * 0.5
    return make_centered_cube(tuple(mid), (w, h, length + pad), mat, rot=rot, face_mats=face_mats)


def make_cutout_plane(center, w: float, h: float, mat: str, rot=None, thickness: float = 0.14) -> dict:
    return make_centered_cube(
        center, [w, h, thickness], mat, rot=rot,
        face_mats={
            "north": mat, "south": mat,
            "east": "EMPTY_TRANS", "west": "EMPTY_TRANS",
            "up": "EMPTY_TRANS", "down": "EMPTY_TRANS",
        },
    )


def make_side_cutout_plane(center, depth_z: float, h: float, mat: str, rot=None, thickness: float = 0.14) -> dict:
    """Mảng vạt lông mặt bên hông (east/west đều hướng thẳng đứng -> gấu cháy luôn ở đáy -Y!)."""
    return make_centered_cube(
        center, [thickness, h, depth_z], mat, rot=rot,
        face_mats={
            "east": mat, "west": mat,
            "north": "EMPTY_TRANS", "south": "EMPTY_TRANS",
            "up": "EMPTY_TRANS", "down": "EMPTY_TRANS",
        },
    )


def make_corner_wrap_plane(center, w: float, h: float, mat: str, yaw_deg: float, flare_out_deg: float,
                           slant_deg: float = 0.0, is_back: bool = False, thickness: float = 0.14) -> dict:
    """
    Mảng vạt lông góc chéo (|yaw_deg| < 65°) loe đáy ra ngoài theo đúng pháp tuyến hướng tâm,
    đảm bảo 100% chiều UV đứng thẳng (phần lông tối ở đỉnh +Y, phần gấu rách cháy cam đỏ ở đáy -Y!).
    """
    # Khi ở mặt trước (is_back=False): flare_x < 0 đẩy đáy (-Y) ra phía trước (-Z).
    # Khi ở mặt sau (is_back=True): flare_x > 0 đẩy đáy (-Y) ra phía sau (+Z).
    pitch_deg = (+flare_out_deg if is_back else -flare_out_deg)
    R = bedrock_rot_matrix([0.0, yaw_deg, 0.0]) @ bedrock_rot_matrix([pitch_deg, 0.0, slant_deg])
    rot = matrix_to_bedrock_euler(R)
    return make_cutout_plane(center, w, h, mat, rot=rot, thickness=thickness)


def build_heavy_chain_run(p0, p1, link_count: int = 7, link_w: float = 0.88, link_t: float = 0.34,
                          normal_hint=None) -> list:
    """
    Xích sắt 3D BẢN DÀY CÓ MẮT XÍCH RÕ NÉT (thay thế hoàn toàn 2 que mảnh dính cũ!):
    - Mắt chẵn: bản dẹt rộng (`link_w x link_t`) mang texture `CHAIN_LINK_FACE` (có lỗ khoét rỗng ở giữa mắt xích!).
    - Mắt lẻ: xoay 90° (`link_t x link_w`) lồng khít qua mắt chẵn tạo chuỗi xích rèn sắt hun khói chân thực!
    """
    a = np.array(p0, dtype=np.float64)
    b = np.array(p1, dtype=np.float64)
    d = b - a
    total_len = float(np.linalg.norm(d))
    if total_len < 1e-4:
        return []
    ez = d / total_len
    if normal_hint is None:
        up = np.array([0.0, 0.0, -1.0], dtype=np.float64)
        if abs(float(np.dot(ez, up))) > 0.90:
            up = np.array([0.0, 1.0, 0.0], dtype=np.float64)
    else:
        up = np.array(normal_hint, dtype=np.float64)
        up /= max(1e-5, float(np.linalg.norm(up)))
        if abs(float(np.dot(ez, up))) > 0.92:
            up = np.array([0.0, 1.0, 0.0], dtype=np.float64)
    ex = np.cross(up, ez)
    ex /= max(1e-5, float(np.linalg.norm(ex)))
    ey = np.cross(ez, ex)
    ey /= max(1e-5, float(np.linalg.norm(ey)))
    M = np.column_stack([ex, ey, ez])
    rot = matrix_to_bedrock_euler(M)

    seg_len = total_len / float(link_count)
    cubes = []
    for i in range(link_count):
        mid = a + (b - a) * ((i + 0.5) / float(link_count))
        l_len = seg_len * 1.24  # gối khớp 24% để từng mắt lồng nhau chắc chắn
        if i % 2 == 0:
            # Mắt nằm áp mặt (rộng theo ex, mỏng theo ey): vẽ mặt xích có lỗ khoét trên up/down!
            cubes.append(make_centered_cube(
                tuple(mid), (link_w, link_t, l_len), "IRON_CHAIN", rot=rot,
                face_mats={"up": "CHAIN_LINK_FACE", "down": "CHAIN_LINK_FACE",
                           "east": "IRON_CHAIN", "west": "IRON_CHAIN",
                           "north": "IRON_CLASP", "south": "IRON_CLASP"},
            ))
        else:
            # Mắt dựng đứng xoay 90° (mỏng theo ex, rộng theo ey): vẽ mặt xích có lỗ khoét trên east/west!
            cubes.append(make_centered_cube(
                tuple(mid), (link_t, link_w * 0.94, l_len), "IRON_CLASP", rot=rot,
                face_mats={"east": "CHAIN_LINK_FACE", "west": "CHAIN_LINK_FACE",
                           "up": "IRON_CHAIN", "down": "IRON_CHAIN",
                           "north": "IRON_CLASP", "south": "IRON_CLASP"},
            ))
    return cubes


def build_cerberus_armor_geo():
    """
    Cerberus Armor v7 — Dark Fantasy Berserker Wolf-Pelt Warden (GEO-ONLY, 100% untouched PNG textures!):
    - Mũ Trùm Sói Hoang Dã (Berserker Wolf-Pelt Hood): xóa hoàn toàn 2 mắt lửa ở góc trán & 4 răng ngang trên mái;
      đỉnh mũ lông nhô nhẹ hơi chúi xuống che bóng trán nối mượt bờm gáy xuống áo choàng; đôi tai sói ngả hẳn về sau
      và hơi mở ra ngoài (`Pitch: -35°`, `Yaw: ±25°`); bổ sung vòng cổ giáp sắt dày (armored collar / bevor) ôm cằm & cổ dưới.
    - Ngực & Bất đối xứng vai: đẩy tấm giáp ngực dày & dây xích vắt chéo áp sát khép hẹp khe hở để lõi lửa ẩn sâu bên trong;
      vai trái đắp lớp lông bờm dày + xích quấn dày hơn vai phải tạo khí chất Dark Fantasy thực thụ.
    - Xóa khóa thắt lưng siêu nhân hình thoi: thay bằng đai xích sắt vắt chéo hơi bất đối xứng kèm các tấm giáp/tà lông rách
      phủ lệch nhẹ qua mép đùi.
    - Giáp gối thẳng gọn ôm sát đầu gối (xóa khiên gối xoay chéo 45° hình thoi rời rạc).
    """
    # ==================== 1. MŨ TRÙM SÓI HOANG DÃ (BERSERKER WOLF-PELT HOOD + IRON BEVOR COLLAR) ====================
    # - Xóa sạch 2 mắt lửa góc trán & 4 răng ngang trên mái; mở mặt tự nhiên dưới bóng trùm lông thú nặng!
    head_cubes = [
        # 1. Vòm mũ trùm bọc lớp lông bờm cháy xù ôm kín đỉnh đầu (`Y = 31.6..33.4`), nhô nhẹ & chúi xuống che bóng trán!
        make_centered_cube([0.0, 32.22, -0.35], [9.10, 1.15, 9.45], "CHARRED_MANE",
                           face_mats={"up": "CHARRED_MANE", "north": "CHARRED_MANE", "south": "CHARRED_MANE",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE", "down": "OBS_DARK"}),
        make_centered_cube([0.0, 32.85, -0.55], [6.85, 0.82, 8.65], "CHARRED_MANE", rot=[+6.0, 0.0, 0.0]),
        make_centered_cube([0.0, 33.24, -0.15], [4.10, 0.62, 7.60], "CHARRED_MANE", rot=[+10.0, 0.0, 0.0]),

        # 2. Góc vát chữ V nhẹ ở giữa trán mũ trùm lông (XÓA ĐƯỜNG CẮT NGANG PHẲNG TRÊN TRÁN!)
        # Hai vạt lông trùm hai bên dốc chéo nhẹ về giữa trán tạo hình chữ V tự nhiên che bóng trán (hở thoáng trọn đôi mắt!)
        make_centered_cube([-2.68, 31.82, -4.64], [4.15, 1.24, 1.32], "CHARRED_MANE", rot=[+16.0, +12.0, +13.0],
                           face_mats={"up": "CHARRED_MANE", "north": "CHARRED_MANE", "down": "OBS_DARK",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE", "south": "OBS_DARK"}),
        make_centered_cube([+2.68, 31.82, -4.64], [4.15, 1.24, 1.32], "CHARRED_MANE", rot=[+16.0, -12.0, -13.0],
                           face_mats={"up": "CHARRED_MANE", "north": "CHARRED_MANE", "down": "OBS_DARK",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE", "south": "OBS_DARK"}),
        # Chóp vát chữ V trung tâm hơi chúi xuống giữa sống trán (tạo bóng sâu & xóa sạch vạch ngang phẳng!)
        make_centered_cube([0.0, 31.34, -5.18], [3.45, 1.08, 1.54], "HELM_SNOUT_TOP", rot=[+22.0, 0.0, 0.0],
                           face_mats={"up": "CHARRED_MANE", "north": "OBS_MID", "down": "OBS_DARK",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE", "south": "OBS_DARK"}),
        make_centered_cube([0.0, 30.76, -5.56], [1.96, 0.98, 1.24], "OBS_MID", rot=[+26.0, 0.0, 0.0],
                           face_mats={"up": "CHARRED_MANE", "north": "OBS_DARK", "down": "OBS_DARK",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE", "south": "OBS_DARK"}),
        # Vành lót tối sâu bên trong đỉnh trán chia 2 nửa vát chữ V ăn khớp mép lông
        make_centered_cube([-2.25, 31.32, -4.34], [4.25, 0.68, 0.52], "OBS_DARK", rot=[+8.0, +8.0, +11.0]),
        make_centered_cube([+2.25, 31.32, -4.34], [4.25, 0.68, 0.52], "OBS_DARK", rot=[+8.0, -8.0, -11.0]),

        # 3. VÒNG CỔ GIÁP SẮT GỌT MỎNG (ARMORED COLLAR / BEVOR) ÉP SÁT CẰM & CỔ HƠN ~0.5u (HẾT CẢM GIÁC RỤT CỔ!)
        make_centered_cube([0.0, 24.38, -4.08], [5.35, 1.18, 0.52], "IRON_SHACKLE", rot=[-11.0, 0.0, 0.0],
                           face_mats={"north": "IRON_SHACKLE", "up": "IRON_CLASP", "down": "OBS_DARK",
                                      "east": "OBS_PLATE", "west": "OBS_PLATE", "south": "OBS_DARK"}),
        make_centered_cube([0.0, 24.48, -4.30], [2.65, 0.96, 0.34], "OBS_PLATE", rot=[-13.0, 0.0, 0.0],
                           face_mats={"north": "OBS_PLATE", "up": "IRON_SHACKLE", "down": "OBS_DARK",
                                      "east": "IRON_SHACKLE", "west": "IRON_SHACKLE", "south": "OBS_DARK"}),
        # Vòng đệm sắt mảnh ôm sát dưới cằm nối mượt vào giáp cổ thân
        make_centered_cube([0.0, 23.76, -3.35], [7.20, 0.76, 1.42], "OBS_DARK",
                           face_mats={"north": "IRON_SHACKLE", "down": "OBS_DARK", "up": "OBS_DARK",
                                      "east": "IRON_SHACKLE", "west": "IRON_SHACKLE"}),

        # 4. MẶT SAU MŨ: NẾP LÔNG BỜM GỌT MỎNG ÔM SÁT GÁY CHẢY MƯỢT XUỐNG ÁO CHOÀNG (0 DÀY CỘP!)
        make_centered_cube([0.0, 30.85, +4.22], [8.35, 3.10, 0.88], "CHARRED_MANE", rot=[+13.0, 0.0, 0.0]),
        make_centered_cube([0.0, 28.05, +4.50], [8.15, 3.45, 0.92], "CHARRED_MANE", rot=[+16.0, 0.0, 0.0]),
        make_centered_cube([0.0, 25.15, +4.72], [7.95, 3.40, 0.94], "CHARRED_MANE", rot=[+19.0, 0.0, 0.0]),
        make_centered_cube([0.0, 23.20, +4.72], [7.45, 2.15, 0.86], "CHARRED_MANE", rot=[+21.0, 0.0, 0.0]),
        # Tấm sống giáp sau gáy mang khe nứt lửa chữ V ôm sát gọn vào gáy
        make_centered_cube([0.0, 28.10, +4.92], [4.15, 5.65, 0.44], "HELM_BACK", rot=[+10.0, 0.0, 0.0],
                           face_mats={"south": "HELM_BACK", "north": "OBS_DARK", "up": "CHARRED_MANE", "down": "CHARRED_MANE",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE"}),
        make_centered_cube([-2.42, 29.85, +4.82], [2.15, 3.25, 0.68], "CHARRED_MANE", rot=[+12.0, -14.0, -22.0]),
        make_centered_cube([+2.42, 29.85, +4.82], [2.15, 3.25, 0.68], "CHARRED_MANE", rot=[+12.0, +14.0, +22.0]),
        make_centered_cube([0.0, 28.00, +4.04], [8.42, 7.90, 0.56], "OBS_DARK"),
    ]

    for s in (-1.0, +1.0):
        outer_hf = "east" if s < 0 else "west"
        inner_hf = "west" if s < 0 else "east"
        head_cubes.extend([
            # Vỏ sọ & nếp trùm lông hai bên thái dương kín gọn ôm sát đầu Steve (0 hở khe xám!)
            make_centered_cube([s * 4.30, 28.95, +0.42], [0.76, 6.26, 8.12], "OBS_MID",
                               face_mats={outer_hf: "CHARRED_MANE", inner_hf: "OBS_DARK",
                                          "south": "CHARRED_MANE", "north": "CHARRED_MANE", "up": "CHARRED_MANE"}),
            # Nếp trùm lông chéo rủ từ góc trán xuống che bóng thái dương
            make_centered_cube([s * 4.14, 30.25, -3.52], [1.08, 2.80, 2.25], "CHARRED_MANE",
                               rot=[+14.0, s * -18.0, s * +10.0]),
            # Tấm che má & viền hàm sắt gọt mỏng ôm sát vào vòng cổ bevor dưới cằm
            make_centered_cube([s * 4.06, 27.25, -2.52], [0.68, 4.62, 3.05], "OBS_PLATE",
                               rot=[+5.0, s * -14.0, s * +7.0],
                               face_mats={outer_hf: "OBS_PLATE", inner_hf: "OBS_DARK",
                                          "north": "IRON_SHACKLE", "south": "CHARRED_MANE"}),
            make_centered_cube([s * 3.45, 24.62, -3.55], [1.68, 1.24, 1.04], "IRON_SHACKLE",
                               rot=[-8.0, s * -26.0, s * +9.0],
                               face_mats={"north": "IRON_SHACKLE", outer_hf: "OBS_PLATE", inner_hf: "OBS_DARK",
                                          "up": "IRON_CLASP", "down": "OBS_DARK"}),
            # Lớp lông bờm xếp tầng vuốt gọn hai bên gáy nối liền vào áo choàng & vai
            make_centered_cube([s * 4.28, 29.55, +3.08], [0.96, 3.25, 2.75], "CHARRED_MANE", rot=[+15.0, s * +14.0, s * -10.0]),
            make_centered_cube([s * 4.10, 26.55, +3.55], [0.98, 3.35, 2.75], "CHARRED_MANE", rot=[+19.0, s * +16.0, s * -8.0]),
            make_segment_cube((s * 3.05, 31.10, +3.45), (s * 3.55, 31.25, +5.25), 0.80, 0.84, "CHARRED_MANE", pad=0.14),
            make_segment_cube((s * 3.20, 28.25, +3.85), (s * 3.72, 27.70, +5.55), 0.78, 0.84, "CHARRED_MANE", pad=0.14),
        ])

    # ĐÔI TAI SÓI XOAY MỞ HƠI CHẾCH LÊN & RA NGOÀI (`Pitch: -25°`, `Yaw: ±30°`, `Roll: ±15°`) + KHE SÁNG LỬA MẢNH TRONG LÒNG TAI!
    # Đã kiểm chứng vector 3D: `ear_dir = [±0.439, +0.821, +0.366]` (mở xòe ra ngoài & ngả sau tự nhiên!), `inner_face.z = -0.785` (lộ rõ khe lửa lòng tai chính diện!)
    def build_laid_back_wolf_ear(s: float):
        ear_root = np.array([s * 2.95, 32.15, -0.45], dtype=np.float64)
        R_ear = bedrock_rot_matrix([-25.0, s * 30.0, s * +15.0])
        return [
            # Thân tai sói tam giác bản rộng sắc nét (gốc lông bờm rộng -> giữa thuôn -> chóp nhọn)
            place_in_frame(ear_root, R_ear, [0.0, 1.10, +0.10], [2.42, 2.35, 1.04], "CHARRED_MANE",
                           face_mats={"north": "OBS_DARK", "south": "CHARRED_MANE", "up": "CHARRED_MANE",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE", "down": "OBS_DARK"}),
            place_in_frame(ear_root, R_ear, [0.0, 2.95, +0.14], [1.76, 2.05, 0.76], "OBSIDIAN_HORN",
                           face_mats={"north": "OBS_DARK", "south": "OBSIDIAN_HORN", "up": "OBSIDIAN_HORN",
                                      "east": "OBSIDIAN_HORN", "west": "OBSIDIAN_HORN", "down": "OBS_DARK"}),
            place_in_frame(ear_root, R_ear, [0.0, 4.38, +0.16], [0.84, 1.38, 0.48], "OBSIDIAN_TIP"),
            # Lòng tai tối lõm mặt trước ôm gọn khe sáng lửa cam mảnh (0 lòi ra ngoài viền tai!)
            place_in_frame(ear_root, R_ear, [0.0, 2.05, -0.34], [1.28, 2.95, 0.24], "OBS_DARK"),
            place_in_frame(ear_root, R_ear, [0.0, 2.02, -0.46], [0.24, 2.48, 0.16], "MOLTEN_CRACK_HOT"),
        ]

    ear_r_cubes = build_laid_back_wolf_ear(-1.0)
    ear_l_cubes = build_laid_back_wolf_ear(+1.0)

    # ==================== 2. GIÁP THÂN DÁNG V-TAPER SĂN CHẮC (ÉP MỎNG NGỰC/BỤNG & THÓP EO RÕ RỆT Ở GÓC 3/4, 0 Z-FIGHTING!) ====================
    body_cubes = [
        # Khung thân chia 2 tầng V-Taper: Ngực trên rắn chắc (`8.84 x 4.74`) -> Eo bụng thu gọn tối đa (`8.54 x 4.54`, ôm sát thân Steve 8.5x4.5!)
        make_centered_cube(
            [0.0, 20.65, 0.0], [8.84, 6.50, 4.74], "OBS_MID",
            face_mats={
                "north": "OBS_DARK",
                "south": "CHEST_BACK_PLATE",
                "east":  "CHEST_SIDE",
                "west":  "CHEST_SIDE",
                "up":    "OBS_DARK",
                "down":  "OBS_DARK",
            }
        ),
        make_centered_cube(
            [0.0, 14.78, 0.0], [8.54, 5.56, 4.56], "OBS_MID",
            face_mats={
                "north": "OBS_DARK",
                "south": "CHEST_BACK_PLATE",
                "east":  "CHEST_SIDE",
                "west":  "CHEST_SIDE",
                "up":    "OBS_DARK",
                "down":  "OBS_DARK",
            }
        ),
        # Cổ giáp sắt gọt mỏng (Gorget) & cầu nối bờm lông phủ rộng từ sau gáy tràn sang cả 2 vai (`armorBody`)
        make_centered_cube([0.0, 23.72, +0.34], [10.45, 1.52, 5.75], "CHARRED_MANE",
                           face_mats={"up": "CHARRED_MANE", "north": "IRON_SHACKLE", "south": "CHARRED_MANE",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE"}),
        make_centered_cube([0.0, 23.30, -2.84], [6.95, 1.38, 0.68], "IRON_SHACKLE", rot=[-14.0, 0.0, 0.0],
                           face_mats={"north": "IRON_SHACKLE", "up": "IRON_CLASP", "down": "OBS_DARK",
                                      "east": "OBS_PLATE", "west": "OBS_PLATE"}),
        make_centered_cube([0.0, 22.45, -2.96], [5.65, 0.96, 0.56], "OBS_PLATE", rot=[-8.0, 0.0, 0.0],
                           face_mats={"north": "OBS_PLATE", "up": "IRON_SHACKLE", "down": "OBS_DARK"}),

        # GIÁP BỤNG DƯỚI ÉP MỎNG TỐI ĐA LÙI SÁT THÂN (`Z = -2.48..-2.38`, LÕM HẲN SO VỚI NGỰC `Z = -3.45` TẠO DÁNG CHỮ V SĂN CHẮC!)
        make_centered_cube([0.0, 15.42, -2.48], [5.85, 2.08, 0.42], "ABDOMEN_PLATE", rot=[+6.0, 0.0, 0.0],
                           face_mats={"north": "ABDOMEN_PLATE", "up": "OBS_PLATE", "down": "OBS_DARK",
                                      "east": "OBS_MID", "west": "OBS_MID"}),
        make_centered_cube([0.0, 13.70, -2.44], [5.45, 1.75, 0.38], "ABDOMEN_PLATE", rot=[+3.0, 0.0, 0.0],
                           face_mats={"north": "ABDOMEN_PLATE", "up": "OBS_PLATE", "down": "OBS_DARK",
                                      "east": "OBS_MID", "west": "OBS_MID"}),
        make_centered_cube([0.0, 12.15, -2.38], [5.05, 1.35, 0.34], "OBS_PLATE", rot=[+1.0, 0.0, 0.0],
                           face_mats={"north": "OBS_PLATE", "up": "OBS_MID", "down": "OBS_DARK",
                                      "east": "OBS_DARK", "west": "OBS_DARK"}),

        # Thanh lồng sắt gọn áp sát quanh khe ngực (`Z = -3.02..-2.92`, lùi sát thân -0.7u, 0 cắt lõi lửa!)
        make_segment_cube((-1.46, 21.10, -3.04), (-1.18, 16.72, -2.92), 0.38, 0.34, "IRON_SHACKLE", pad=0.08),
        make_segment_cube((+1.46, 21.10, -3.04), (+1.18, 16.72, -2.92), 0.38, 0.34, "IRON_SHACKLE", pad=0.08),
        make_centered_cube([0.0, 16.60, -2.92], [2.78, 0.56, 0.40], "IRON_SHACKLE", rot=[+7.0, 0.0, 0.0]),

        # --- VÒNG ĐAI LÔNG EO & NÚT THẮT GIỮA EO KIỂU BROLY DBS (`armorBody`, CHẠM MÉP DƯỚI BỤNG GIÁP!) ---
        # Vòng lông trên ôm eo dưới bụng giáp (tách hoàn toàn khỏi áo choàng lưng bên ngoài!)
        make_centered_cube([0.0, 12.12, +0.02], [8.76, 1.48, 4.88], "CHARRED_MANE",
                           face_mats={"north": "CHARRED_MANE", "south": "CHARRED_MANE",
                                      "east": "CHARRED_MANE", "west": "CHARRED_MANE",
                                      "up": "CHARRED_MANE", "down": "OBS_DARK"}),
        # Cụm nút thắt lông dày ở CHÍNH GIỮA MẶT TRƯỚC EO (ngay mép dưới bụng giáp, X=0, Y=11.95 -> đỉnh chữ V ngược sắc nét!)
        make_centered_cube([0.0, 11.95, -2.88], [2.42, 1.56, 0.88], "CHARRED_MANE", rot=[-6.0, 0.0, 0.0]),
        make_centered_cube([+0.46, 12.00, -3.14], [1.85, 1.10, 0.56], "CHARRED_MANE", rot=[-10.0, -14.0, -24.0]),
        make_centered_cube([-0.46, 11.92, -3.10], [1.85, 1.08, 0.54], "CHARRED_MANE", rot=[-10.0, +14.0, +24.0]),
        # Nếp lông lưng eo gọn (nằm BÊN TRONG, cách áo choàng lưng buông rủ bên ngoài > 1.4u!)
        make_centered_cube([0.0, 11.55, +2.54], [8.70, 1.32, 0.44], "CHARRED_MANE", rot=[+5.0, 0.0, 0.0]),

        # XÍCH SẮT EO CHỈ NẰM Ở PHẦN EO TRƯỚC & BÊN TRONG QUẦN (XÓA HOÀN TOÀN XÍCH SIẾT MẶT NGOÀI LƯNG ÁO CHOÀNG!)
        *build_heavy_chain_run((-4.58, 12.88, -2.66), (-0.92, 12.16, -2.92), link_count=4, link_w=0.58, link_t=0.20, normal_hint=(0, 0, -1)),
        *build_heavy_chain_run((+4.58, 12.88, -2.66), (+0.92, 12.16, -2.92), link_count=4, link_w=0.58, link_t=0.20, normal_hint=(0, 0, -1)),

        # Cầu nối bờm lông sau gáy/bả vai trên `armorBody` (phần từ bả vai xuống tách riêng thành Áo Choàng A-Line buông rủ!)
        make_centered_cube([0.0, 22.88, +2.72], [10.65, 2.35, 0.92], "CHARRED_MANE", rot=[+10.0, 0.0, 0.0]),
    ]

    for s in (-1.0, +1.0):
        in_face = "west" if s < 0 else "east"
        out_face = "east" if s < 0 else "west"
        v_mat = "CHEST_V_R" if s < 0 else "CHEST_V_L"

        # GIÁP ỨC ĐẨY LÙI SÁT THÂN ~0.65u (`Z = -2.78`, dày `0.72`) VẪN GIỮ KHE MỞ SẠCH QUANH LÕI LỬA (0 CẮT CHỒNG LÕI!)
        body_cubes.append(make_centered_cube(
            [s * 2.98, 20.42, -2.78], [3.42, 4.15, 0.72], v_mat,
            rot=[-5.0, s * -10.0, s * -8.0],
            face_mats={"north": v_mat, in_face: "IRON_SHACKLE", out_face: "OBS_MID", "up": "IRON_SHACKLE", "down": "OBS_DARK"}
        ))
        body_cubes.append(make_centered_cube(
            [s * 2.82, 17.32, -2.68], [2.95, 2.65, 0.64], v_mat,
            rot=[+6.0, s * -10.0, s * +14.0],
            face_mats={"north": v_mat, in_face: "IRON_SHACKLE", out_face: "OBS_DARK", "up": "OBS_PLATE", "down": "OBS_DARK"}
        ))

        # CẦU NỐI LÔNG CỔ/BẢ VAI TRÀN ĐỀU SANG CẢ 2 VAI + VẮT VÒNG NHẸ RA TRƯỚC XƯƠNG ĐÒN DƯỚI XÍCH CHỮ X (`armorBody`)
        mane_w = 3.05 if s > 0 else 2.80
        mane_h = 2.15 if s > 0 else 1.95
        body_cubes.append(make_centered_cube(
            [s * 4.45, 23.62 if s > 0 else 23.52, +0.26], [mane_w, mane_h, 5.95 if s > 0 else 5.75], "CHARRED_MANE",
            rot=[+6.0, s * -8.0, s * -10.0]
        ))
        # Vạt lông vai vắt nhẹ về phía trước xương đòn, nằm ngay SAU chốt & dây xích chữ X (tạo cảm giác xích ghìm da thú lên giáp!)
        body_cubes.append(make_centered_cube(
            [s * 3.85, 22.72, -2.72], [2.52, 2.15, 0.64], "CHARRED_MANE",
            rot=[-9.0, s * -11.0, s * -16.0]
        ))

        # Chốt đinh tán sắt hun khói ghìm mép lông vai trước & chốt xích ngực dưới
        body_cubes.append(make_centered_cube([s * 4.02, 22.65, -3.14], [0.78, 0.78, 0.54], "IRON_CLASP", rot=[0.0, 0.0, 45.0]))
        body_cubes.append(make_centered_cube([s * 3.92, 14.85, -2.84], [0.72, 0.72, 0.48], "IRON_CLASP", rot=[0.0, 0.0, 45.0]))

        # Dải lông xéo vắt từ nút thắt giữa eo chéo gắt ra 2 bên hông (`rotZ = s * +30°` -> tạo đỉnh chữ V ngược `/\` rộng mở hoàn toàn 2 đùi!)
        body_cubes.append(make_centered_cube(
            [s * 2.62, 11.56, -2.70], [3.55, 1.32, 0.54], "CHARRED_MANE",
            rot=[-7.0, s * -16.0, s * +30.0]
        ))
        # Nếp lông hông trên (trên `armorBody`, nối từ dải chéo trước vòng qua hông sang lưng eo quần)
        body_cubes.append(make_centered_cube(
            [s * 4.48, 11.75, +0.02], [0.48, 1.52, 5.14], "CHARRED_MANE",
            rot=[0.0, 0.0, s * -6.0]
        ))
        # Xích hông gọn bên trong phần eo quần (KHÔNG siết ngang mặt ngoài lưng áo choàng!)
        body_cubes.extend(build_heavy_chain_run((s * 4.66, 12.68, -2.35), (s * 4.66, 12.22, +2.25), link_count=5, link_w=0.54, link_t=0.18, normal_hint=(s, 0, 0)))

    # DÂY XÍCH SẮT CHỮ X GHÌM CHẶT TẤM DA THÚ LÊN NGỰC (`Z = -3.32..-3.02`, 0 Z-FIGHTING VỚI GIÁP NGỰC HAY LÕI LỬA!)
    body_cubes.extend(build_heavy_chain_run((-4.05, 22.62, -3.34), (+3.92, 14.92, -3.02), link_count=9, link_w=0.76, link_t=0.26, normal_hint=(0, 0, -1)))
    body_cubes.extend(build_heavy_chain_run((+4.05, 22.62, -3.40), (-3.92, 14.92, -3.08), link_count=9, link_w=0.76, link_t=0.26, normal_hint=(0, 0, -1)))

    # LÕI LÒ LỬA ĐỊA NGỤC TRÒN GỌN RỰC SÁNG LÙI SÁT THÂN NGAY SAU XÍCH CHỮ X (`Z = -2.58..-2.70`, cách nền ngực -2.36 >= 0.22u -> 0 Z-FIGHTING!)
    magma_core_cubes = [
        make_centered_cube([0.0, 18.85, -2.58], [2.46, 2.56, 0.32], "FURNACE_CORE", rot=[0.0, 0.0, 45.0]),
        make_centered_cube([0.0, 18.85, -2.72], [2.04, 2.28, 0.28], "FURNACE_CORE_HOT"),
    ]

    # ==================== 2b. ÁO CHOÀNG LÔNG BUÔNG RỦ TỰ DO (FLOWING A-LINE CAPE, TÁCH +1.2..1.6u NGOÀI QUẦN LÔNG BROLY!) ====================
    # Nối mượt từ bờm phủ 2 vai ở đỉnh (`Y = 22.9, Z = +2.68`), hơi nghiêng về sau (`+10.5° -> +12.5°`) và loe rộng dần xuống gấu rách lửa!
    pelt_upper_cubes = [
        make_cutout_plane([0.0, 19.15, +3.32], 10.65, 7.65, "PELT_FUR_CLEAN", rot=[+10.5, 0.0, 0.0], thickness=0.16),
        # Gờ chuyển tiếp mềm từ bờm phủ vai trên xuống thân áo choàng buông rủ
        make_centered_cube([-3.85, 22.25, +3.02], [2.65, 2.05, 0.62], "CHARRED_MANE", rot=[+11.0, +10.0, +8.0]),
        make_centered_cube([+3.85, 22.25, +3.02], [2.85, 2.15, 0.66], "CHARRED_MANE", rot=[+11.0, -10.0, -8.0]),
    ]
    pelt_lower_cubes = [
        # Đuôi áo choàng A-Line loe rộng (`W = 12.60`) nghiêng `+12.5°`, tách rõ `+1.3..+1.7u` ngoài phần lông quấn eo/chân!
        make_cutout_plane([0.0, 11.45, +4.78], 12.60, 8.20, "PELT_HEM_WRAP", rot=[+12.5, 0.0, 0.0], thickness=0.16),
    ]

    # Giữ xương `cerberus_back_chain_r/l` rỗng để tương thích 100% Java mà không tạo xích chắn áo choàng buông rủ!
    back_chain_r_cubes = []
    back_chain_l_cubes = []

    # ==================== 3. CÁNH TAY GỌN SĂN CHẮC (TÁCH RÕ KHE THỞ VỚI EO) + GIÁP VAI BẤT ĐỐI XỨNG ÉP GỐC SÁT THÂN ====================
    def build_arm_and_shoulder_head(s: float):
        outer_face = "east" if s < 0 else "west"
        inner_face = "west" if s < 0 else "east"
        cx = s * 6.0
        is_left = (s > 0.0)

        # --- 3a. BẮP TAY GỌN + MẢNG LÔNG BỜM PHỦ FULL ĐỈNH & MẶT SAU VAI (GẮN TRỰC TIẾP VÀO `armorLeft/RightArm` CHỐNG CLIPPING!) ---
        arm_cubes = [
            make_centered_cube(
                [cx + s * 0.08, 21.00, 0.0], [4.60, 6.45, 4.62], "ARM_BICEP",
                face_mats={"north": "ARM_BICEP", "south": "ARM_BICEP",
                           outer_face: "ARM_BICEP", inner_face: "OBS_DARK",
                           "up": "OBS_DARK", "down": "OBS_DARK"},
            ),
            make_centered_cube(
                [cx + s * 0.08, 23.60, 0.0], [4.72, 0.56, 4.72], "IRON_SHACKLE",
                face_mats={"up": "OBS_DARK", "down": "OBS_DARK"},
            ),
            # Chỉ giữ điểm nhấn nổi nhẹ mặt ngoài bắp tay
            make_centered_cube(
                [cx + s * 2.44, 20.35, 0.0], [0.32, 3.85, 3.40], "OBS_PLATE",
                rot=[0.0, 0.0, s * +6.0],
                face_mats={outer_face: "OBS_PLATE", inner_face: "OBS_DARK",
                           "north": "OBS_PLATE", "south": "OBS_PLATE", "up": "IRON_CLASP", "down": "OBS_DARK"},
            ),
            # --- FULL-SHOULDER HELLHOUND FUR MANTLE TRÊN `armorLeftArm` / `armorRightArm` (GỐI KHÍT CẦU NỐI CỔ-VAI TRÊN `armorBody`!) ---
            # 1) Bờm lông gối khít gốc trong vai nối mượt với cổ/bả vai
            make_centered_cube(
                [s * 5.25, 24.16 if is_left else 24.02, +0.24],
                [3.55 if is_left else 3.25, 1.92 if is_left else 1.74, 6.05 if is_left else 5.82],
                "CHARRED_MANE", rot=[+7.0, 0.0, s * +14.0]
            ),
            # 2) Tầng lông dày phủ trùm trọn đỉnh giáp vai (cả vai trái lẫn vai phải!)
            make_centered_cube(
                [s * 7.02, 24.02 if is_left else 23.86, +0.26],
                [4.92 if is_left else 4.62, 1.72 if is_left else 1.56, 6.08 if is_left else 5.84],
                "CHARRED_MANE", rot=[+6.0, 0.0, s * +23.0]
            ),
            # 3) Tầng lông rủ ôm mép ngoài bờ vai
            make_centered_cube(
                [s * 8.42 if is_left else s * 8.22, 22.64 if is_left else 22.58, +0.18],
                [2.42 if is_left else 2.15, 2.28 if is_left else 2.08, 5.72 if is_left else 5.45],
                "CHARRED_MANE", rot=[+4.0, 0.0, s * +34.0]
            ),
            # 4) Mảng bờm lưng vai nối liền mặt sau 2 bên vai vào áo choàng lưng
            make_centered_cube(
                [s * 6.82, 22.12, +2.86],
                [4.55 if is_left else 4.25, 3.42 if is_left else 3.18, 1.12],
                "CHARRED_MANE", rot=[+15.0, s * -10.0, s * +15.0]
            ),
            make_cutout_plane(
                [s * 6.62, 19.95, +3.24], 3.75 if is_left else 3.45, 2.35, "PELT_FUR_CLEAN",
                rot=[+14.0, s * -8.0, s * +13.0], thickness=0.14
            ),
            # 5) Mép lông vắt vòng nhẹ về phía trước vai trên (hướng về chốt xích chữ X trước ngực!)
            make_centered_cube(
                [s * 6.28, 22.92 if is_left else 22.80, -2.38],
                [3.42 if is_left else 3.15, 2.02 if is_left else 1.86, 0.86],
                "CHARRED_MANE", rot=[-13.0, s * +10.0, s * +20.0]
            ),
        ]

        # --- 3b. GIÁP VAI THÉP BẤT ĐỐI XỨNG & XÍCH SẮT LỘ NÉT BÊN DƯỚI TẤM LÔNG PHỦ VAI ---
        pauldron_cubes = [
            make_centered_cube(
                [s * 5.42, 21.85, 0.0], [2.95, 4.20, 4.72], "OBS_MID",
                face_mats={"north": "ARM_BICEP", "south": "ARM_BICEP",
                           outer_face: "OBS_PLATE", inner_face: "OBS_DARK", "up": "CHARRED_MANE", "down": "OBS_DARK"},
            ),
        ]

        if is_left:
            # VAI TRÁI (`+X`): giáp thép + 2 dải xích & sừng obsidian vuốt ngược nổi bật dưới lớp bờm dày
            pauldron_cubes.extend([
                make_centered_cube(
                    [s * 7.22, 22.38, 0.0], [4.95, 2.35, 5.38], "PAULDRON_PLATE",
                    rot=[0.0, 0.0, s * +25.0],
                    face_mats={"up": "CHARRED_MANE", "north": "OBS_PLATE", "south": "OBS_PLATE",
                               outer_face: "PAULDRON_PLATE", inner_face: "OBS_DARK", "down": "OBS_DARK"},
                ),
                make_centered_cube(
                    [s * 8.15, 20.22, 0.0], [2.42, 2.78, 4.82], "OBS_PLATE",
                    rot=[0.0, 0.0, s * +31.0],
                    face_mats={outer_face: "PAULDRON_PLATE", "north": "OBS_PLATE", "south": "OBS_PLATE",
                               "up": "OBS_PLATE", "down": "OBS_DARK"},
                ),
                make_centered_cube([s * 5.35, 23.88, -2.78], [0.76, 0.76, 0.56], "IRON_CLASP", rot=[0.0, 0.0, 45.0]),
                make_centered_cube([s * 9.35, 21.32, +1.85], [0.72, 0.72, 0.54], "IRON_CLASP", rot=[0.0, 0.0, 45.0]),
                *build_heavy_chain_run(
                    (s * 5.35, 24.08, -2.86), (s * 9.48, 21.48, +1.96),
                    link_count=5, link_w=0.84, link_t=0.32, normal_hint=(s * 0.52, 0.80, -0.28)
                ),
                *build_heavy_chain_run(
                    (s * 5.55, 23.28, +2.78), (s * 9.52, 20.68, -1.86),
                    link_count=5, link_w=0.80, link_t=0.30, normal_hint=(s * 0.62, 0.72, +0.28)
                ),
                make_segment_cube((s * 6.90, 23.25, +0.98), (s * 7.95, 24.55, +3.25), 1.35, 1.12, "OBSIDIAN_HORN", pad=0.20),
                make_segment_cube((s * 7.95, 24.55, +3.25), (s * 8.65, 25.55, +5.25), 0.84, 0.72, "OBSIDIAN_HORN", pad=0.16),
                make_segment_cube((s * 8.65, 25.55, +5.25), (s * 9.05, 26.22, +6.55), 0.40, 0.34, "OBSIDIAN_TIP",  pad=0.10),
            ])
        else:
            # VAI PHẢI (`-X`): giáp thép gọn săn chắc & xích sắt nổi bật bên dưới tấm bờm phủ vai
            pauldron_cubes.extend([
                make_centered_cube(
                    [s * 7.02, 22.40, 0.0], [4.38, 2.00, 5.05], "PAULDRON_PLATE",
                    rot=[0.0, 0.0, s * +26.0],
                    face_mats={"up": "OBS_PLATE", "north": "OBS_PLATE", "south": "OBS_PLATE",
                               outer_face: "PAULDRON_PLATE", inner_face: "OBS_DARK", "down": "OBS_DARK"},
                ),
                make_centered_cube([s * 7.02, 23.12, -2.08], [4.18, 0.34, 0.62], "IRON_SHACKLE", rot=[0.0, 0.0, s * +26.0]),
                make_centered_cube([s * 7.02, 23.12, +2.08], [4.18, 0.34, 0.62], "IRON_SHACKLE", rot=[0.0, 0.0, s * +26.0]),
                make_centered_cube(
                    [s * 7.82, 20.40, 0.0], [2.18, 2.48, 4.62], "OBS_PLATE",
                    rot=[0.0, 0.0, s * +32.0],
                    face_mats={outer_face: "OBS_PLATE", "north": "OBS_PLATE", "south": "OBS_PLATE",
                               "up": "IRON_SHACKLE", "down": "OBS_DARK"},
                ),
                *build_heavy_chain_run(
                    (s * 5.45, 23.58, -2.62), (s * 8.95, 21.22, +1.84),
                    link_count=5, link_w=0.72, link_t=0.28, normal_hint=(s * 0.56, 0.76, -0.28)
                ),
                make_segment_cube((s * 6.65, 22.80, +1.15), (s * 8.08, 22.00, +3.45), 0.96, 0.76, "OBSIDIAN_HORN", pad=0.14),
                make_segment_cube((s * 8.08, 22.00, +3.45), (s * 8.85, 21.42, +4.85), 0.44, 0.34, "OBSIDIAN_TIP",  pad=0.08),
            ])

        # --- 3c. CẲNG TAY GỌN SÁT MẶT TRONG (`4.60 x 4.62` phủ kín lớp áo ngoài ±2.25 -> 0 Z-FIGHTING!) + ĐIỂM NHẤN MẶT NGOÀI ---
        forearm_cubes = [
            make_centered_cube([cx + s * 0.06, 18.05, 0.0], [4.58, 1.80, 4.60], "OBS_DARK"),
            make_centered_cube(
                [cx + s * 0.08, 16.55, 0.0], [4.60, 3.68, 4.62], "FOREARM_FRONT",
                face_mats={"north": "FOREARM_FRONT", "south": "FOREARM_FRONT",
                           outer_face: "FOREARM_OUTER", inner_face: "OBS_MID",
                           "up": "OBS_DARK", "down": "OBS_DARK"},
            ),
            # Chỉ giữ điểm nhấn nổi nhẹ ở mặt ngoài bao tay!
            make_centered_cube(
                [cx + s * 2.46, 16.58, 0.0], [0.44, 3.72, 3.25], "FOREARM_OUTER",
                rot=[0.0, 0.0, s * -6.0],
                face_mats={outer_face: "FOREARM_OUTER", inner_face: "OBS_DARK",
                           "north": "OBS_PLATE", "south": "OBS_PLATE", "up": "IRON_CLASP", "down": "OBS_DARK"},
            ),
            make_centered_cube([cx + s * 2.58, 18.20, +0.22], [0.44, 1.24, 1.24], "OBS_PLATE", rot=[+45.0, 0.0, s * -10.0]),
            # Còng sắt cổ tay gọn ôm tay (mặt trong thu sát, điểm nhấn nổi mặt ngoài!)
            make_centered_cube(
                [cx + s * 0.14, 14.80, 0.0], [4.76, 0.78, 4.82], "IRON_SHACKLE",
                face_mats={"north": "IRON_SHACKLE", "south": "IRON_SHACKLE",
                           outer_face: "IRON_SHACKLE", inner_face: "IRON_CHAIN",
                           "up": "OBS_DARK", "down": "OBS_DARK"},
            ),
            make_centered_cube([cx + s * 2.56, 14.80, +0.05], [0.36, 0.62, 0.78], "IRON_CLASP"),
            make_centered_cube(
                [cx + s * 0.06, 13.20, 0.0], [4.58, 2.92, 4.60], "GAUNTLET_HAND",
                face_mats={"north": "GAUNTLET_HAND", "south": "OBS_PLATE",
                           outer_face: "GAUNTLET_HAND", inner_face: "OBS_DARK",
                           "up": "OBS_DARK", "down": "OBS_DARK"},
            ),
            make_centered_cube([cx + s * 2.42, 13.28, 0.0], [0.34, 1.84, 3.65], "OBS_PLATE", rot=[0.0, 0.0, s * +5.0]),
            make_centered_cube([cx + s * 2.48, 12.16, 0.0], [0.42, 0.52, 3.92], "IRON_SHACKLE",
                               face_mats={"up": "OBS_DARK", "down": "OBS_DARK"}),
        ]

        wrist_chain_piv = [round(cx + s * 2.74, 3), 14.65, +0.35]
        wrist_chain_cubes = build_heavy_chain_run(
            (cx + s * 2.74, 14.65, +0.35),
            (cx + s * 2.98, 12.65, +0.85),
            link_count=2, link_w=0.64, link_t=0.24, normal_hint=(s, 0, 0)
        )

        for fz in (-1.52, -0.51, +0.51, +1.52):
            forearm_cubes.extend([
                make_centered_cube([cx + s * 2.18, 11.72, fz], [0.58, 0.72, 0.56], "CLAW_WOLF", rot=[0.0, 0.0, s * -8.0]),
                make_centered_cube([cx + s * 1.96, 11.02, fz], [0.38, 0.88, 0.38], "CLAW_WOLF", rot=[0.0, 0.0, s * -20.0]),
                make_centered_cube([cx + s * 1.72, 10.56, fz], [0.24, 0.42, 0.24], "FANG_IVORY", rot=[0.0, 0.0, s * -30.0]),
            ])
        forearm_cubes.extend([
            make_centered_cube([cx - s * 1.18, 11.86, -2.18], [0.56, 0.66, 0.54], "CLAW_WOLF", rot=[-14.0, 0.0, s * +10.0]),
            make_centered_cube([cx - s * 0.96, 11.24, -2.02], [0.34, 0.74, 0.34], "FANG_IVORY", rot=[-24.0, 0.0, s * +18.0]),
        ])

        blade_piv = [round(cx + s * 2.38, 3), 16.00, +0.18]
        blade_cubes = [
            make_centered_cube([cx + s * 3.44, 16.45, +0.18], [1.85, 3.10, 1.15], "BLADE_FIN_SIDE",
                               rot=[0.0, 0.0, s * +22.0],
                               face_mats={"north": "BLADE_FIN_SIDE", "south": "BLADE_FIN_SIDE",
                                          outer_face: "OBS_PLATE", inner_face: "IRON_CLASP",
                                          "up": "OBS_PLATE", "down": "OBS_DARK"}),
            make_centered_cube([cx + s * 4.24, 18.85, +0.26], [1.72, 2.75, 0.96], "BLADE_FIN_SIDE",
                               rot=[0.0, 0.0, s * +10.0],
                               face_mats={"north": "BLADE_FIN_SIDE", "south": "BLADE_FIN_SIDE",
                                          outer_face: "OBS_PLATE", inner_face: "IRON_CLASP",
                                          "up": "OBS_PLATE", "down": "OBS_DARK"}),
            make_centered_cube([cx + s * 4.28, 20.68, +0.32], [1.14, 1.95, 0.72], "OBSIDIAN_HORN", rot=[0.0, 0.0, s * -14.0]),
            make_centered_cube([cx + s * 3.92, 21.85, +0.36], [0.56, 1.10, 0.48], "OBSIDIAN_TIP",  rot=[0.0, 0.0, s * -26.0]),
            make_centered_cube([cx + s * 4.28, 16.20, +0.22], [0.22, 2.95, 0.68], "MOLTEN_CRACK",  rot=[0.0, 0.0, s * +22.0]),
            make_centered_cube([cx + s * 5.08, 18.75, +0.28], [0.22, 2.65, 0.58], "FURNACE_CORE",  rot=[0.0, 0.0, s * +10.0]),
            make_centered_cube([cx + s * 4.82, 20.72, +0.32], [0.20, 1.85, 0.44], "MOLTEN_CRACK",  rot=[0.0, 0.0, s * -14.0]),
            make_centered_cube([cx + s * 3.26, 14.05, +0.18], [1.28, 2.25, 0.92], "OBSIDIAN_HORN", rot=[0.0, 0.0, s * +18.0]),
            make_centered_cube([cx + s * 2.88, 12.60, +0.18], [0.64, 1.38, 0.60], "OBSIDIAN_TIP",  rot=[0.0, 0.0, s * +26.0]),
            make_centered_cube([cx + s * 3.84, 13.85, +0.20], [0.20, 2.15, 0.52], "MOLTEN_CRACK",  rot=[0.0, 0.0, s * +18.0]),
        ]

        return arm_cubes, pauldron_cubes, forearm_cubes, wrist_chain_piv, wrist_chain_cubes, blade_piv, blade_cubes

    (rarm_cubes, rpauldron_cubes, rfore_cubes, rwchain_piv, rwchain_cubes, rblade_piv, rblade_cubes) = build_arm_and_shoulder_head(-1.0)
    (larm_cubes, lpauldron_cubes, lfore_cubes, lwchain_piv, lwchain_cubes, lblade_piv, lblade_cubes) = build_arm_and_shoulder_head(+1.0)

    # ==================== 4. QUẦN GIÁP + TẤM LÔNG QUẤN EO 360° KIỂU BROLY (BẤT ĐỐI XỨNG + GẤU RÁCH CHÁY + LOE 10° CHỐNG XUYÊN CHÂN!) ====================
    def build_leg_cubes(s: float):
        lx = s * 2.15
        outer_f = "east" if s < 0 else "west"
        inner_f = "west" if s < 0 else "east"
        is_left = (s > 0.0)
        cubes = [
            make_centered_cube(
                [lx, 8.65, 0.0], [4.54, 7.00, 4.78], "LEG_FRONT",
                face_mats={
                    "north": "LEG_FRONT",
                    "south": "LEG_BACK",
                    outer_f: "LEG_SIDE",
                    inner_f: "OBS_DARK",
                    "up":    "OBS_DARK",
                    "down":  "OBS_DARK",
                }
            ),
            # GIÁP GỐI TRUNG CỔ ÔM THẲNG GỌN VÀO ĐẦU GỐI (`rotZ = 0`, LỘ NỔI RÕ DƯỚI ĐƯỜNG XẺ CHỮ V CỦA VÁY LÔNG BROLY!)
            make_centered_cube(
                [lx, 6.45, -2.58], [3.35, 2.30, 0.56], "KNEE_SHIELD",
                rot=[-5.0, 0.0, 0.0],
                face_mats={"north": "KNEE_SHIELD", "up": "OBS_PLATE", "down": "OBS_DARK",
                           outer_f: "OBS_PLATE", inner_f: "OBS_PLATE", "south": "OBS_DARK"},
            ),
            # Gờ khớp sắt trên & dưới ôm sát khớp đầu gối (cấu trúc poleyn giáp hiệp sĩ!)
            make_centered_cube(
                [lx, 7.62, -2.50], [3.55, 0.62, 0.48], "IRON_SHACKLE",
                rot=[-4.0, 0.0, 0.0],
                face_mats={"north": "IRON_SHACKLE", "up": "OBS_PLATE", "down": "OBS_DARK",
                           outer_f: "OBS_PLATE", inner_f: "OBS_PLATE"},
            ),
            make_centered_cube(
                [lx, 5.22, -2.58], [2.95, 0.68, 0.46], "OBS_PLATE",
                rot=[-7.0, 0.0, 0.0],
                face_mats={"north": "OBS_PLATE", "up": "OBS_MID", "down": "OBS_DARK",
                           outer_f: "OBS_MID", inner_f: "OBS_MID"},
            ),
        ]

        # --- VẠT LÔNG QUẤN EO KIỂU BROLY DBS: XẺ CHỮ V NGƯỢC RỘNG LỘ HOÀN TOÀN 2 ĐÙI & 2 GỐI + RỦ DÀI XÒE RỘNG QUANH HÔNG/SAU CHÂN! ---
        # - Xóa hoàn toàn mảng che ngang mặt trước đùi (không giống váy kín!).
        # - 2 vạt trước tách gắt sang trái/phải từ nút thắt eo (`Roll = s * -30°`) -> mở chữ V ngược rộng `/\` lộ 100% mặt trước cả 2 đùi & 2 gối!
        # - 2 bên hông & phía sau rủ dài xuống gần cổ ủng (`Y ~ 5.0`, ngang bắp chân), xòe tự nhiên `12.5°–13.5°` tạo khoảng rỗng quanh chân!
        front_hem_mat = "PELT_HEM_L" if is_left else "PELT_HEM_R"
        side_hem_mat  = "PELT_HEM_R" if is_left else "PELT_HEM_L"
        back_hem_mat  = "PELT_HEM_L" if is_left else "PELT_HEM_R"
        rear_z        = +3.04 if is_left else +2.96  # Lệch 0.08u giữa trái/phải sau chân -> 0 Z-fighting!
        cubes.extend([
            # 1) Vạt trước vát chéo gắt ra ngoài hông (`Roll = s * -29°`, `Yaw = s * -26°`), mở rộng chữ V ngược lộ 100% mặt trước cả 2 đùi & 2 gối!
            make_corner_wrap_plane(
                [s * 4.24, 9.10, -2.50], 2.75, 5.95, front_hem_mat,
                yaw_deg=s * -26.0, flare_out_deg=12.0, slant_deg=s * -29.0, is_back=False, thickness=0.14
            ),
            # 2) Mảng nối góc trước-ngoài hông (vuốt mượt từ vạt chéo trước xuống rèm hông dài ngang bắp chân, xòe 13°!)
            make_corner_wrap_plane(
                [s * 4.86, 8.65, -1.85], 3.55, 6.90, "PELT_HEM_M",
                yaw_deg=s * -50.0, flare_out_deg=13.0, slant_deg=s * -10.0, is_back=False, thickness=0.14
            ),
            # 3) Rèm lông hông ngoài dài gần chạm cổ ủng (`Y = 12.1 -> 5.0`), xòe ra ngoài `13.5°` tạo khoảng rỗng quanh chân!
            make_side_cutout_plane(
                [s * 5.26, 8.55, +0.18], 5.45, 7.20, side_hem_mat,
                rot=[0.0, 0.0, s * -13.5], thickness=0.14
            ),
            # 4) Mảng nối góc sau-ngoài dài gần cổ ủng (`Y = 12.1 -> 5.0`), xòe ngoài `13°`
            make_corner_wrap_plane(
                [s * 4.65, 8.52, +2.38], 3.85, 7.25, "PELT_HEM_M",
                yaw_deg=s * +46.0, flare_out_deg=13.0, slant_deg=s * +3.0, is_back=True, thickness=0.14
            ),
            # 5) Vạt lông sau chân dài gần cổ ủng (`Y = 12.1 -> 4.95`), xòe sau `+12°` (nằm gọn BÊN TRONG áo choàng lưng buông rủ!)
            make_cutout_plane(
                [s * 2.10, 8.50, rear_z], 4.88, 7.25, back_hem_mat,
                rot=[+12.0, s * +4.0, s * -2.0], thickness=0.14
            ),
        ])
        return cubes

    rleg_cubes = build_leg_cubes(-1.0)
    lleg_cubes = build_leg_cubes(+1.0)

    # ==================== 5. ỦNG GỌT GỌN + CÒNG CỔ CHÂN SẮT + 3 MÓNG VUỐT SÓI LỚN (`armorRight/LeftBoot`) ====================
    def build_boot_and_flames(s: float):
        bx = s * 2.28
        outer_f = "east" if s < 0 else "west"
        inner_f = "west" if s < 0 else "east"
        boot_cubes = [
            # Thân ủng gọt gọn thanh thoát (thu gọn chiều sâu 5.82 -> 5.18, hết khối hộp vuông thô!)
            make_centered_cube(
                [bx, 2.55, -0.04], [4.76, 4.65, 5.18], "BOOT_SIDE",
                face_mats={
                    "north": "BOOT_FRONT",
                    "south": "BOOT_HEEL",
                    outer_f: "BOOT_SIDE",
                    inner_f: "OBS_DARK",
                    "up":    "OBS_DARK",
                    "down":  "BOOT_SOLE",
                }
            ),
            # Còng sắt hun khói bọc cổ chân (`Y = 4.65`)
            make_centered_cube([bx, 4.68, -0.04], [4.98, 0.88, 5.32], "IRON_SHACKLE",
                               face_mats={"up": "IRON_CLASP", "down": "OBS_DARK"}),
            # Tấm ống chân trước vát nghiêng gọn sắc tạo dáng thuôn khí động học
            make_centered_cube(
                [bx, 3.10, -2.76], [2.95, 3.25, 0.54], "BOOT_FRONT", rot=[-9.0, 0.0, 0.0],
                face_mats={"north": "BOOT_FRONT", "up": "IRON_CLASP", "down": "OBS_DARK",
                           outer_f: "OBS_PLATE", inner_f: "OBS_PLATE"},
            ),
            # Mũi ủng vát thuôn về trước (thay cho cục hộp vuông to cũ!)
            make_centered_cube(
                [bx, 1.05, -2.08], [4.46, 1.72, 2.05], "OBS_PLATE", rot=[+6.0, 0.0, 0.0],
                face_mats={"down": "BOOT_SOLE", "up": "OBS_PLATE", outer_f: "BOOT_SIDE", inner_f: "OBS_DARK"}
            ),
            make_centered_cube([bx, 0.28, -0.26], [4.78, 0.60, 5.65], "BOOT_SOLE"),
            # MẶT SAU ỦNG: GỜ GIÁP GÓT 3D NỔI KHỐI + KHE SÁNG MẢNH RỰC + CỰA SẮT RÈN SẮC BÉN (xóa hoàn toàn tam giác lửa phẳng!)
            make_centered_cube([bx, 2.08, +2.84], [3.85, 3.05, 0.72], "BOOT_HEEL", rot=[+4.0, 0.0, 0.0],
                               face_mats={"south": "BOOT_HEEL", "up": "OBS_PLATE", "down": "BOOT_SOLE",
                                          outer_f: "OBS_PLATE", inner_f: "OBS_PLATE"}),
            # Gờ sống giáp gót vát dọc & khe sáng lửa mảnh nổi rõ rực rỡ ở tâm gót ủng
            make_centered_cube([bx, 2.18, +3.24], [1.42, 2.65, 0.44], "OBS_PLATE", rot=[+4.0, 0.0, 0.0]),
            make_centered_cube([bx, 2.22, +3.48], [0.34, 2.08, 0.20], "MOLTEN_CRACK", rot=[+4.0, 0.0, 0.0]),
            # Cựa sắt hun khói nhỏ sắc bén rèn 3D chĩa gọn về sau-hơi vểnh lên ở gót ủng
            make_centered_cube([bx, 1.02, +3.36], [1.08, 0.88, 0.78], "IRON_CLASP"),
            make_segment_cube((bx, 1.02, +3.45), (bx, 0.82, +4.62), 0.50, 0.54, "IRON_SHACKLE", pad=0.10),
            make_segment_cube((bx, 0.82, +4.62), (bx, 1.12, +5.38), 0.28, 0.30, "CLAW_WOLF", pad=0.06),
        ]

        # 3 MÓNG VUỐT SÓI LỚN NỔI BẬT Ở MŨI ỦNG (vuốt giữa lớn nhất, 2 vuốt biên xòe nhẹ đầy uy lực!)
        claw_specs = [
            # (ox,   bw,   bh,  tlen, splay_x, z_off)
            (-1.44, 0.86, 0.96, 1.48,  -0.30, +0.26),
            ( 0.00, 1.28, 1.38, 2.32,   0.00, -0.14),
            (+1.44, 0.86, 0.96, 1.48,  +0.30, +0.26),
        ]
        for ox, bw, bh, tlen, splay_x, z_off in claw_specs:
            # Ổ khớp vuốt sắt hun khói & 3 đốt vuốt sói cong găm về trước
            boot_cubes.append(make_centered_cube([bx + ox, 0.72, -2.88 + z_off], [bw * 1.06, bh * 0.92, 0.95], "IRON_CLASP",
                                                 face_mats={"down": "BOOT_SOLE", "up": "IRON_SHACKLE"}))
            boot_cubes.append(make_segment_cube(
                (bx + ox, 1.68 if ox == 0 else 1.26, -2.55 + z_off),
                (bx + ox + splay_x * 0.42, 0.84, -3.55 + z_off),
                bw * 0.88, bh * 0.76, "CLAW_WOLF", pad=0.14,
            ))
            boot_cubes.append(make_segment_cube(
                (bx + ox + splay_x * 0.36, 0.80, -3.38 + z_off),
                (bx + ox + splay_x * 0.92, 0.42, -3.38 + z_off - tlen * 0.64),
                bw * 0.70, bh * 0.56, "CLAW_WOLF", pad=0.10,
            ))
            boot_cubes.append(make_segment_cube(
                (bx + ox + splay_x * 0.86, 0.44, -3.38 + z_off - tlen * 0.54),
                (bx + ox + splay_x * 1.32, 0.18, -3.38 + z_off - tlen),
                bw * 0.38, bh * 0.32, "FANG_IVORY", pad=0.06,
            ))

        return boot_cubes

    rboot_cubes = build_boot_and_flames(-1.0)
    lboot_cubes = build_boot_and_flames(+1.0)

    bones = [
        {"name": "bipedHead",         "pivot": [0, 24, 0]},
        {"name": "armorHead",         "parent": "bipedHead", "pivot": [0, 24, 0], "cubes": head_cubes},
        {"name": "cerberus_ear_r",    "parent": "armorHead", "pivot": [-2.95, 32.15, -0.45], "cubes": ear_r_cubes},
        {"name": "cerberus_ear_l",    "parent": "armorHead", "pivot": [+2.95, 32.15, -0.45], "cubes": ear_l_cubes},

        {"name": "bipedBody",             "pivot": [0, 24, 0]},
        {"name": "armorBody",             "parent": "bipedBody",           "pivot": [0, 24, 0],           "cubes": body_cubes},
        {"name": "cerberus_magma_core",   "parent": "armorBody",           "pivot": [0.0, 18.85, -2.58],  "cubes": magma_core_cubes},
        {"name": "cerberus_pelt_upper",   "parent": "armorBody",           "pivot": [0.0, 22.85, +2.68],  "cubes": pelt_upper_cubes},
        {"name": "cerberus_pelt_lower",   "parent": "cerberus_pelt_upper", "pivot": [0.0, 15.45, +3.96],  "cubes": pelt_lower_cubes},
        {"name": "cerberus_back_chain_r", "parent": "armorBody",           "pivot": [-3.15, 12.50, +3.18],"cubes": back_chain_r_cubes},
        {"name": "cerberus_back_chain_l", "parent": "armorBody",           "pivot": [+3.15, 12.50, +3.18],"cubes": back_chain_l_cubes},

        {"name": "bipedRightArm",          "pivot": [-5, 22, 0]},
        {"name": "armorRightArm",          "parent": "bipedRightArm",     "pivot": [-5, 22, 0],  "cubes": rarm_cubes},
        {"name": "cerberus_pauldron_r",    "parent": "armorRightArm",     "pivot": [-5, 22, 0],  "cubes": rpauldron_cubes},
        {"name": "armorRightForearm",      "parent": "armorRightArm",     "pivot": [-5, 18, 0],  "cubes": rfore_cubes},
        {"name": "cerberus_wrist_chain_r", "parent": "armorRightForearm", "pivot": rwchain_piv,  "cubes": rwchain_cubes},
        {"name": "cerberus_arm_blade_r",   "parent": "armorRightForearm", "pivot": rblade_piv,   "cubes": rblade_cubes},

        {"name": "bipedLeftArm",           "pivot": [5, 22, 0]},
        {"name": "armorLeftArm",           "parent": "bipedLeftArm",      "pivot": [5, 22, 0],   "cubes": larm_cubes},
        {"name": "cerberus_pauldron_l",    "parent": "armorLeftArm",      "pivot": [5, 22, 0],   "cubes": lpauldron_cubes},
        {"name": "armorLeftForearm",       "parent": "armorLeftArm",      "pivot": [5, 18, 0],   "cubes": lfore_cubes},
        {"name": "cerberus_wrist_chain_l", "parent": "armorLeftForearm",  "pivot": lwchain_piv,  "cubes": lwchain_cubes},
        {"name": "cerberus_arm_blade_l",   "parent": "armorLeftForearm",  "pivot": lblade_piv,   "cubes": lblade_cubes},

        {"name": "bipedRightLeg",         "pivot": [-2, 12, 0]},
        {"name": "armorRightLeg",         "parent": "bipedRightLeg", "pivot": [-2, 12, 0], "cubes": rleg_cubes},
        {"name": "armorRightBoot",        "parent": "bipedRightLeg", "pivot": [-2, 12, 0], "cubes": rboot_cubes},

        {"name": "bipedLeftLeg",          "pivot": [2, 12, 0]},
        {"name": "armorLeftLeg",          "parent": "bipedLeftLeg",  "pivot": [2, 12, 0],  "cubes": lleg_cubes},
        {"name": "armorLeftBoot",         "parent": "bipedLeftLeg",  "pivot": [2, 12, 0],  "cubes": lboot_cubes},
    ]

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.cerberus_armor",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 3.6,
                    "visible_bounds_height": 3.8,
                    "visible_bounds_offset": [0.0, 1.34, 0.0],
                },
                "bones": bones,
            }
        ],
    }
    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    out = ASSETS / "geo" / "armor" / "cerberus_armor.geo.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    print(f"GEO_OK: {out} ({len(bones)} bones, {total_cubes} cubes, {TEX_W}x{TEX_H}, Hellhound Warden v4)")
    return geo, total_cubes


def build_cerberus_armor_animations():
    anim = {
        "format_version": "1.8.0",
        "animations": {
            "animation.cerberus_armor.idle": {
                "loop": True,
                "animation_length": 2.4,
                "bones": {
                    "cerberus_pelt_upper": {
                        "rotation": {
                            "0.0": [0.0, 0.0, 0.0],
                            "0.6": [2.2, 0.0, 1.2],
                            "1.2": [0.4, 0.0, 0.0],
                            "1.8": [2.4, 0.0, -1.2],
                            "2.4": [0.0, 0.0, 0.0],
                        }
                    },
                    "cerberus_pelt_lower": {
                        "rotation": {
                            "0.0": [0.5, 0.0, -0.8],
                            "0.6": [3.2, 0.0, 1.4],
                            "1.2": [1.8, 0.0, 1.8],
                            "1.8": [3.5, 0.0, -1.6],
                            "2.4": [0.5, 0.0, -0.8],
                        }
                    },
                },
            }
        },
    }
    out = ASSETS / "animations" / "armor" / "cerberus_armor.animation.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(anim, indent=2), encoding="utf-8")
    print(f"ANIM_OK: {out}")


def build_cerberus_armor_textures():
    """
    Base Texture (`cerberus_armor.png`) & Glowmask (`cerberus_armor_glowmask.png`) — Hellhound Warden v6 (Tactile Pixel Art):
    - XÓA 100% kiểu tô airbrush mượt bóng nhựa và KHÔNG vẽ lại viền hộp chữ nhật 1px quanh mép cube!
    - Thép đúc gồ ghề 4 sắc độ tách bậc rõ nét (`#120D14 -> #1E1724 -> #2E2438 -> #493C56`) bằng cụm pixel sắc cạnh
      + Bayer 4x4 dithering tinh tế + vết xước chiến đấu chéo mảnh 1-2px (`#5E526B`), vết sứt góc bất quy tắc & đinh tán sắt nhỏ.
    - Lông bờm xếp tầng sắc nét (layered jagged pixel fur tufts) cho áo choàng, mũ trùm, bờm cổ & mép trên vai,
      độ sắc nét khớp 100% với gấu lửa rách bên dưới.
    - Lõi ngực & `_glowmask.png`: lõi than/nham thạch nứt vỡ dạng pixel sắc cạnh (`#FFF5B8 -> #FF7B00 -> #9E1B08`)
      kèm quầng đỏ sẫm (`#5C1014`) dạng pixel dither sắc (0 blur mịn!).
    - Xích sắt, đai lưng, còng cổ tay & cổ ủng: điểm bắt sáng kim loại sắc (`#6B6375`) trên từng đốt xích & cạnh còng.
    - Đùi & ống chân: xóa đường cong chữ U đều -> họa tiết các tấm giáp vảy rèn xếp chồng sần thép + khe nhiệt ngắn gãy khúc tự nhiên từ kẽ giáp.
    """
    verify_uv_layout()
    diff = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
    glow = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)

    def hash2(x, y, seed=17):
        n = (int(x) * 374761393 + int(y) * 668265263 + int(seed) * 1442695041) & 0xFFFFFFFF
        n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
        return ((n ^ (n >> 16)) & 0xFF) / 255.0

    def smooth_noise2(fx: float, fy: float, seed=17) -> float:
        x0 = int(math.floor(fx)); y0 = int(math.floor(fy))
        tx = fx - x0; ty = fy - y0
        ux = tx * tx * (3.0 - 2.0 * tx); uy = ty * ty * (3.0 - 2.0 * ty)
        v00 = hash2(x0, y0, seed); v10 = hash2(x0 + 1, y0, seed)
        v01 = hash2(x0, y0 + 1, seed); v11 = hash2(x0 + 1, y0 + 1, seed)
        return (v00 * (1.0 - ux) + v10 * ux) * (1.0 - uy) + (v01 * (1.0 - ux) + v11 * ux) * uy

    def clamp01(v: float) -> float:
        return 0.0 if v < 0.0 else (1.0 if v > 1.0 else v)

    # Ma trận Bayer 4x4 chuẩn pixel-art cho dithering sắc nét giữa các bậc màu (0 blur airbrush!)
    BAYER4 = (
        ( 0,  8,  2, 10),
        (12,  4, 14,  6),
        ( 3, 11,  1,  9),
        (15,  7, 13,  5),
    )

    def bayer_dither(x: int, y: int) -> float:
        return (BAYER4[y & 3][x & 3] + 0.5) / 16.0 - 0.5  # [-0.46875, +0.46875]

    def quantize_ramp(val: float, ramp, x: int, y: int, dither_amt: float = 0.28):
        """Lượng tử hóa sắc nét về bảng màu rời rạc kèm Bayer pixel dithering tinh tế (tạo pixel clusters rõ rệt, 0 nhòe!)."""
        n = len(ramp) - 1
        scaled = clamp01(val) * n + bayer_dither(x, y) * dither_amt
        idx = int(round(scaled))
        idx = 0 if idx < 0 else (n if idx > n else idx)
        return ramp[idx]

    # ==================== BẢNG MÀU RỜI RẠC SẮC NÉT v6 (TACTILE MINECRAFT PIXEL ART) ====================
    # 1. 4 sắc độ thép đúc rèn gồ ghề tách biệt rõ + màu vết xước chiến đấu & rãnh sâu
    C_CHIP_DARK  = ( 10,   7,  13)  # #0A070D Rãnh khấc tối sát vết xước / vết sứt
    C_STEEL_0    = ( 18,  13,  20)  # #120D14 Bậc 0: hố tối thép rèn / khe chồng vảy
    C_STEEL_1    = ( 30,  23,  36)  # #1E1724 Bậc 1: thân thép đen tối
    C_STEEL_2    = ( 46,  36,  56)  # #2E2438 Bậc 2: cụm thép đúc trung sáng
    C_STEEL_3    = ( 73,  60,  86)  # #493C56 Bậc 3: đỉnh cụm thép bắt sáng rõ khối!
    C_SCRATCH    = ( 94,  82, 107)  # #5E526B Vết xước chiến đấu chéo mảnh 1-2px & mép sứt bắt sáng!
    STEEL_RAMP   = (C_STEEL_0, C_STEEL_1, C_STEEL_2, C_STEEL_3)

    # 2. Sắt hun khói sắc cạnh (`#1C1821 -> #2D2733 -> #463E50 -> #6B6375`) cho xích, đai lưng, còng & đinh tán!
    C_IRON_0     = ( 24,  20,  29)  # #18141D Rãnh tối kim loại
    C_IRON_1     = ( 45,  39,  51)  # #2D2733 Thân sắt hun khói tối
    C_IRON_2     = ( 70,  62,  80)  # #463E50 Bề mặt sắt rèn trung
    C_IRON_3     = (107,  99, 117)  # #6B6375 Pixel bắt sáng kim loại sắc trên đốt xích, cạnh còng & đinh tán!
    C_IRON_4     = (134, 126, 144)  # #867E90 Điểm lóe đinh tán 1px cực tiết chế
    IRON_RAMP    = (C_IRON_0, C_IRON_1, C_IRON_2, C_IRON_3)

    # 3. Lông bờm thú xù xếp tầng sắc nét (layered jagged pixel fur tufts!)
    C_FUR_0      = ( 14,   9,  18)  # #0E0912 Gốc bóng sâu dưới tầng lông chồng
    C_FUR_1      = ( 27,  20,  34)  # #1B1422 Chân thớ lông tối
    C_FUR_2      = ( 46,  36,  56)  # #2E2438 Thân chỏm lông tím than
    C_FUR_3      = ( 74,  61,  88)  # #4A3D58 Ngọn chỏm lông xám tím cháy sém sắc nét!
    C_FUR_4      = ( 96,  83, 110)  # #60536E Điểm bắt sáng đầu chỏm lông trên đỉnh
    C_FUR_SINGE  = ( 78,  26,  22)  # #4E1A16 Mép lông cháy sém tiếp giáp than hồng
    FUR_RAMP     = (C_FUR_0, C_FUR_1, C_FUR_2, C_FUR_3)

    # 4. Lửa & Nham Thạch Pixel Sắc Cạnh (`#FFF5B8 -> #FF7B00 -> #9E1B08` + pixel dither đỏ sẫm `#5C1014`, 0 blur!)
    C_MAGMA_DITH = ( 92,  16,  20)  # #5C1014 Quầng loang đỏ sẫm dạng pixel dither sắc
    C_MAGMA_DEEP = (158,  27,   8)  # #9E1B08 Bậc 1: viền nham thạch đỏ thẫm sắc cạnh
    C_MAGMA_ORG  = (255, 123,   0)  # #FF7B00 Bậc 2: nham thạch cam rực sắc bậc
    C_MAGMA_CORE = (255, 245, 184)  # #FFF5B8 Bậc 3: lõi nứt trắng vàng rực rỡ!
    C_COAL_CRUST = ( 24,  14,  20)  # #180E14 Mảng than đen nứt vỡ nổi trên lõi lò lửa

    # Dự phòng mắt tím Shadow (pixel sắc bậc)
    C_PURP_0     = ( 68,  14, 108)
    C_PURP_1     = (176,  56, 255)
    C_PURP_2     = (245, 206, 255)

    def set_pixel_magma(px: int, py: int, level: int, purple: bool = False):
        """
        Ghi pixel nham thạch SẮC CẠNH theo bậc rời rạc (0 blur airbrush!):
        - level 1: loang đỏ sẫm `#5C1014` (chỉ đặt bằng dither có chọn lọc, glow alpha = 104)
        - level 2: viền nham thạch `#9E1B08` (glow alpha = 186)
        - level 3: nham thạch cam `#FF7B00` (glow alpha = 240)
        - level 4: lõi nứt trắng vàng `#FFF5B8` (glow alpha = 255)
        """
        if level <= 0:
            return
        if purple:
            tbl = {1: (C_PURP_0, 110), 2: (C_PURP_0, 175), 3: (C_PURP_1, 235), 4: (C_PURP_2, 255)}
        else:
            tbl = {
                1: (C_MAGMA_DITH, 104),
                2: (C_MAGMA_DEEP, 188),
                3: (C_MAGMA_ORG,  242),
                4: (C_MAGMA_CORE, 255),
            }
        col, ga = tbl[min(4, level)]
        if diff[py, px, 3] == 0:
            diff[py, px] = (*col, 255)
        else:
            # Giữ nguyên alpha cutout (nếu đang vẽ gấu áo choàng bán trong suốt!)
            diff[py, px, :3] = col
        if ga >= glow[py, px, 3]:
            glow[py, px] = (*col, ga)

    def set_dithered_magma(px: int, py: int, strength: float, purple: bool = False, seed: int = 0):
        """Chuyển cường độ nhiệt -> bậc pixel nham thạch sắc nét dùng Bayer 4x4 dithering (KHÔNG làm mờ blur!)."""
        s = clamp01(strength)
        if s <= 0.08:
            return
        d = bayer_dither(px + (seed & 3), py + ((seed >> 2) & 3))
        if s >= 0.78 + d * 0.14:
            set_pixel_magma(px, py, 4, purple=purple)
        elif s >= 0.50 + d * 0.18:
            set_pixel_magma(px, py, 3, purple=purple)
        elif s >= 0.28 + d * 0.18:
            set_pixel_magma(px, py, 2, purple=purple)
        elif s >= 0.14 + d * 0.24:
            # Loang đỏ sẫm dạng pixel dither thưa sắc cạnh `#5C1014`!
            set_pixel_magma(px, py, 1, purple=purple)

    def cellular_cluster(x: int, y: int, cell_sz: float, seed: int) -> float:
        """Tạo cụm pixel thép đúc gồ ghề (hammered steel pixel clusters 2-3px, 0 nhiễu hạt vụn & 0 nhòe airbrush!)."""
        gx = int(math.floor(x / cell_sz))
        gy = int(math.floor(y / cell_sz))
        best_d2 = 99.0
        best_v = 0.5
        for oy in (-1, 0, 1):
            for ox in (-1, 0, 1):
                cx = gx + ox
                cy = gy + oy
                px = (cx + 0.2 + 0.6 * hash2(cx, cy, seed)) * cell_sz
                py = (cy + 0.2 + 0.6 * hash2(cx, cy, seed + 17)) * cell_sz
                d2 = (x + 0.5 - px) ** 2 + (y + 0.5 - py) ** 2
                if d2 < best_d2:
                    best_d2 = d2
                    best_v = hash2(cx, cy, seed + 31)
        # Kết hợp giá trị ô (tạo mảng cụm phẳng gồ ghề) + độ lồi tâm ô
        return best_v * 0.72 + (1.0 - min(1.0, math.sqrt(best_d2) / cell_sz)) * 0.28

    def fill_cast_steel_clusters(key: str, lift: float = 0.0, seed: int = 11,
                                 top_light: float = 0.38, dome_x: float = 0.50, dome_y: float = 0.28,
                                 dome_str: float = 0.26, cell_sz: float = 3.2, dither_amt: float = 0.34):
        """
        Thép đúc rèn gồ ghề 4 sắc độ sắc nét (`#120D14 -> #1E1724 -> #2E2438 -> #493C56`):
        - Dùng cụm pixel hammered-steel + Bayer 4x4 dithering sắc nét (XÓA hẳn cảm giác nhựa mịn airbrush!).
        - TUYỆT ĐỐI KHÔNG vẽ viền hộp 1px thẳng bao quanh mép cube!
        """
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                nx = (x + 0.5) / w
                dir_top = ((1.0 - ny) ** 1.25) * top_light
                dx = (nx - dome_x) / 0.56
                dy = (ny - dome_y) / 0.54
                dome = math.exp(-(dx * dx + dy * dy) * 1.15) * dome_str
                # Cụm thép đúc gồ ghề tạo mảng pixel clusters 2-4px có chiều sâu vật lý
                cl = (cellular_cluster(x, y, cell_sz, seed) - 0.5) * 0.38
                pit = (hash2(x // 2, y // 2, seed + 9) - 0.5) * 0.14
                val = 0.18 + dir_top + dome + lift + cl + pit
                diff[y0 + y, x0 + x] = (*quantize_ramp(val, STEEL_RAMP, x, y, dither_amt=dither_amt), 255)

    def paint_scratches_chips_rivets(key: str, scratches=(), chips=(), rivets=()):
        """
        Thêm chi tiết chiến đấu sắc cạnh chuẩn Minecraft pixel art:
        - `scratches`: danh sách `(x0, y0, dx, dy, length)` vẽ vết xước chéo mảnh 1-2px màu `#5E526B` + rãnh khấc `#0A070D` sát bên!
        - `chips`: danh sách `(cx, cy)` tạo vết sứt góc nhỏ bất quy tắc (1px khuyết tối `#0A070D` + 1px cạnh sáng `#5E526B`).
        - `rivets`: danh sách `(rx, ry)` vẽ đinh tán sắt nhỏ (`#6B6375` + bóng `#120D14`) gần đường ghép khớp.
        """
        x0, y0, w, h = REG[key]
        for sx, sy, ddx, ddy, length in scratches:
            for i in range(length):
                px = int(round(sx + ddx * i))
                py = int(round(sy + ddy * i))
                if 0 <= px < w and 0 <= py < h:
                    diff[y0 + py, x0 + px] = (*C_SCRATCH, 255)
                    # Rãnh khấc tối 1px ngay phía dưới tạo cảm giác vết chém ăn sâu vào thép đúc!
                    if py + 1 < h and (i < length - 1 or length <= 3):
                        diff[y0 + py + 1, x0 + px] = (*C_CHIP_DARK, 255)
        for cx, cy in chips:
            if 0 <= cx < w and 0 <= cy < h:
                diff[y0 + cy, x0 + cx] = (*C_CHIP_DARK, 255)
                for nx_o, ny_o in ((1, 0), (0, 1)):
                    px, py = cx + nx_o, cy + ny_o
                    if 0 <= px < w and 0 <= py < h:
                        diff[y0 + py, x0 + px] = (*C_SCRATCH, 255)
        for rx, ry in rivets:
            if 0 <= rx < w and 0 <= ry < h:
                diff[y0 + ry, x0 + rx] = (*C_IRON_3, 255)
                if ry + 1 < h:
                    diff[y0 + ry + 1, x0 + rx] = (*C_STEEL_0, 255)

    def paint_layered_pixel_fur(key: str, tier_h: float = 6.0, tuft_w: float = 4.0,
                                top_boost: float = 0.26, seed: int = 81):
        """
        Vẽ LÔNG BỜM XẾP TẦNG SẮC NÉT DẠNG CHỎM LÔNG SÓI XÙ BẤT QUY TẮC (0 hàng ngang kiểu ngói lợp, 0 nhòe airbrush!):
        - Mỗi dải lọn lông dọc có độ lệch chiều cao `col_warp` ngẫu nhiên để các chỏm lông nhọn xếp chồng so le hữu cơ ở nhiều cao độ khác nhau!
        - Tương phản rõ giữa gốc bóng sâu `#0E0912` / `#1B1422` dưới mỗi tầng lọn lông và mũi chỏm xám tím cháy sém `#4A3D58` / `#60536E`.
        """
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                # Lọn lông xô lệch tự nhiên theo chiều ngang + độ lệch dọc lớn theo từng cột lọn -> xóa hoàn toàn sọc ngang đều!
                sway = math.sin(y * 0.22 + seed) * 0.9
                xs = x + sway
                tuft_col = int(math.floor(xs / tuft_w))
                u = ((xs / tuft_w) - tuft_col) * 2.0 - 1.0  # -1..+1 trong 1 lọn lông nhọn
                col_warp = hash2(tuft_col, 7, seed + 3) * tier_h * 1.45 + math.sin(x * 0.32 + seed) * 1.4
                yw = y + col_warp
                base_tier = int(math.floor(yw / tier_h))
                # Mũi chỏm lông V nhọn sắc có chiều dài biến thiên giữa các lọn
                tip_drop = (1.0 - abs(u)) * 3.1 + (hash2(tuft_col, base_tier, seed) - 0.5) * 1.8
                local_y = yw - base_tier * tier_h
                eff_h = tier_h + tip_drop - 1.2
                if local_y >= eff_h:
                    dist_under = local_y - eff_h
                    diff[y0 + y, x0 + x] = (*(C_FUR_0 if dist_under < 1.35 else C_FUR_1), 255)
                    continue

                t_tip = clamp01(local_y / max(1.8, eff_h))
                # Sọc thớ lông dọc 1px sắc nét chạy xuyên dọc lọn lông
                strand = 0.16 if ((x + tuft_col) & 1) == 0 else -0.10
                tuft_var = (hash2(tuft_col, base_tier, seed + 5) - 0.5) * 0.24
                top_l = (1.0 - ny) * top_boost
                v = 0.10 + (t_tip ** 1.2) * 0.64 + strand + tuft_var + top_l
                if t_tip > 0.76 and abs(u) < 0.44:
                    col = C_FUR_4 if (ny < 0.44 and hash2(x, y, seed + 9) > 0.38) else C_FUR_3
                elif t_tip < 0.20:
                    col = C_FUR_0 if hash2(x, y, seed + 13) > 0.35 else C_FUR_1
                else:
                    col = quantize_ramp(v, FUR_RAMP, x, y, dither_amt=0.22)
                diff[y0 + y, x0 + x] = (*col, 255)

    def paint_jagged_pixel_crevice(key: str, pts_px, intensity: float = 0.96, seed: int = 41,
                                   max_dither_r: float = 2.6, bright_core: bool = True, core_r: float = 0.52):
        """
        Vẽ KHE NHIỆT NGẮN GÃY KHÚC TỰ NHIÊN BẰNG PIXEL SẮC CẠNH (0 đường mờ blur airbrush!):
        - Tâm khe 1px gãy khúc sắc bậc `#FFF5B8 -> #FF7B00 -> #9E1B08`.
        - Quầng loang đỏ sẫm `#5C1014` xung quanh hoàn toàn bằng Bayer pixel dithering sắc nét!
        """
        x0, y0, w, h = REG[key]
        seg_lens = [math.hypot(pts_px[i + 1][0] - pts_px[i][0], pts_px[i + 1][1] - pts_px[i][1])
                    for i in range(len(pts_px) - 1)]
        total_len = max(1e-4, sum(seg_lens))

        for y in range(h):
            for x in range(w):
                best_d = 1e9
                best_u = 0.0
                acc = 0.0
                for i in range(len(pts_px) - 1):
                    ax, ay = pts_px[i]
                    bx, by = pts_px[i + 1]
                    vx, vy = bx - ax, by - ay
                    l2 = vx * vx + vy * vy
                    t = 0.0 if l2 < 1e-6 else clamp01(((x + 0.5 - ax) * vx + (y + 0.5 - ay) * vy) / l2)
                    cx, cy = ax + t * vx, ay + t * vy
                    d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                    if d < best_d:
                        best_d = d
                        best_u = (acc + t * seg_lens[i]) / total_len
                    acc += seg_lens[i]

                if best_d > max_dither_r:
                    continue
                # Đầu khe thuôn nhọn tự nhiên nhưng sắc nét từng pixel
                end_f = clamp01(min(best_u / 0.18, (1.0 - best_u) / 0.18))
                if end_f <= 0.05:
                    continue
                hot_spot = 0.85 + 0.20 * hash2(x, y, seed + 3)
                if best_d <= core_r:
                    # Tâm khe 1px sắc bậc `#FFF5B8` (ở đoạn nóng nhất) -> `#FF7B00`!
                    lvl = 4 if (bright_core and end_f > 0.52 and intensity * hot_spot > 0.84) else 3
                    set_pixel_magma(x0 + x, y0 + y, lvl)
                elif best_d <= core_r + 0.58:
                    # Mép khe sắc bậc `#FF7B00` hoặc `#9E1B08` (chọn theo pixel dither)
                    t = 1.0 - (best_d - core_r) / 0.58
                    set_dithered_magma(x0 + x, y0 + y, (0.28 + t * 0.40) * intensity * (0.50 + 0.50 * end_f), seed=seed + 7)
                else:
                    # Loang đỏ sẫm `#5C1014` dạng pixel dither sắc cạnh (tuyệt đối 0 blur mịn!)
                    t = 1.0 - (best_d - core_r - 0.58) / max(0.5, max_dither_r - core_r - 0.58)
                    if t > 0.15 and ((x + y + seed) & 1) == 0 and hash2(x, y, seed + 11) < t * 0.82 * end_f:
                        set_pixel_magma(x0 + x, y0 + y, 1)

    def fill_forged_iron_crisp(key: str, rivets: bool = False, shackle_profile: bool = False, seed: int = 61):
        """
        Sắt hun khói sắc nét cho xích, đai lưng & còng (`#18141D -> #2D2733 -> #463E50 -> #6B6375`):
        - Có các pixel bắt sáng kim loại sắc `#6B6375` dọc cạnh gờ rèn & tâm đinh tán giúp kim loại tách khối rõ khỏi giáp tối!
        - Giữ mép trên/dưới tối `#18141D` để 0 bleed trắng và 0 đóng khung thô.
        """
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                cl = (cellular_cluster(x, y, 2.8, seed) - 0.5) * 0.28
                if shackle_profile:
                    # Gờ còng rèn nổi sắc: mép 0 & h-1 tối sâu -> gờ bắt sáng kim loại `#6B6375` ở hàng 2 & h-3!
                    if y in (0, h - 1):
                        diff[y0 + y, x0 + x] = (*C_IRON_0, 255)
                        continue
                    ridge = 0.86 if y == 2 else (0.64 if y == h - 3 else 0.34 + (1.0 - ny) * 0.28)
                    # Tạo các đốt bắt sáng kim loại sắc `#6B6375` ngắt nhịp tự nhiên theo chiều ngang còng
                    if y == 2 and ((x % 4) in (1, 2)):
                        diff[y0 + y, x0 + x] = (*C_IRON_3, 255)
                        continue
                    v = ridge + cl
                else:
                    cyl = max(0.0, 1.0 - abs(ny - 0.36) * 1.45)
                    v = 0.16 + cyl * 0.68 + cl
                diff[y0 + y, x0 + x] = (*quantize_ramp(v, IRON_RAMP, x, y, dither_amt=0.30), 255)
        if rivets:
            ry = h // 2
            for rx in (3, w // 2, w - 4):
                if 2 <= rx < w - 2 and 2 <= ry < h - 2:
                    diff[y0 + ry, x0 + rx] = (*C_IRON_4, 255)
                    diff[y0 + ry - 1, x0 + rx] = (*C_IRON_3, 255)
                    diff[y0 + ry + 1, x0 + rx] = (*C_IRON_0, 255)
                    diff[y0 + ry, x0 + rx + 1] = (*C_IRON_0, 255)

    # ==================== 1. VẬT LIỆU CƠ BẢN HÀNG 0 (CRISP PIXEL CLUSTERS, 0 AIRBRUSH, 0 BOX FRAMES!) ====================
    fill_cast_steel_clusters("OBS_DARK",      lift=-0.16, seed=11, top_light=0.22, dome_str=0.14, cell_sz=3.0)
    fill_cast_steel_clusters("OBS_MID",       lift=-0.02, seed=12, top_light=0.34, dome_str=0.22, cell_sz=3.2)
    fill_cast_steel_clusters("OBS_PLATE",     lift=+0.10, seed=13, top_light=0.40, dome_str=0.28, cell_sz=3.0)
    paint_scratches_chips_rivets("OBS_PLATE", scratches=[(3, 3, 1, 1, 3), (9, 8, -1, 1, 2)], chips=[(11, 2)], rivets=[(2, 11)])

    fill_cast_steel_clusters("OBSIDIAN_HORN", lift=+0.08, seed=14, top_light=0.36, dome_str=0.26, cell_sz=2.8)
    paint_scratches_chips_rivets("OBSIDIAN_HORN", scratches=[(4, 4, 1, 1, 3)], chips=[(9, 9)])
    fill_cast_steel_clusters("OBSIDIAN_TIP",  lift=+0.18, seed=15, top_light=0.42, dome_str=0.30, cell_sz=2.6)
    fill_cast_steel_clusters("DORSAL_SPIKE",  lift=+0.10, seed=16, top_light=0.38, dome_str=0.26, cell_sz=2.8)
    fill_cast_steel_clusters("NOSE_DARK",     lift=-0.20, seed=17, top_light=0.18, dome_str=0.14, cell_sz=2.6)
    fill_cast_steel_clusters("BOOT_SOLE",     lift=-0.24, seed=18, top_light=0.14, dome_str=0.10, cell_sz=3.0)

    fill_forged_iron_crisp("IRON_CHAIN",   rivets=False, shackle_profile=False, seed=21)
    fill_forged_iron_crisp("IRON_SHACKLE", rivets=True,  shackle_profile=True,  seed=22)
    fill_forged_iron_crisp("IRON_CLASP",   rivets=True,  shackle_profile=False, seed=23)

    # Móng vuốt sói lớn (`CLAW_WOLF`): chuyển bậc pixel sắc từ gốc tối -> thép hun khói -> mũi vuốt ngà sắc!
    CLAW_RAMP = (C_STEEL_0, C_IRON_1, C_IRON_3, (176, 168, 184), (232, 226, 236))
    x0, y0, w, h = REG["CLAW_WOLF"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            ridge = max(0.0, 1.0 - abs(nx - 0.50) * 1.9)
            v = ny * 0.72 + ridge * 0.34 - 0.08
            diff[y0 + y, x0 + x] = (*quantize_ramp(v, CLAW_RAMP, x, y, dither_amt=0.26), 255)
            if ny < 0.24 and abs(nx - 0.50) < 0.22:
                set_dithered_magma(x0 + x, y0 + y, (1.0 - ny / 0.24) * 0.68, seed=26)

    # Răng nanh ngà sắc (`FANG_IVORY`): 3 bậc pixel ngà sắc cạnh
    FANG_RAMP = ((148, 138, 154), (198, 190, 204), (242, 236, 244))
    x0, y0, w, h = REG["FANG_IVORY"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            ridge = 1.0 - abs((x + 0.5) / w - 0.5) * 1.6
            diff[y0 + y, x0 + x] = (*quantize_ramp(0.18 + ny * 0.52 + ridge * 0.34, FANG_RAMP, x, y, dither_amt=0.20), 255)

    # Mắt mũ rực sáng pixel sắc bậc (`#FFF5B8 -> #FF7B00 -> #9E1B08` + pixel dither `#5C1014`, 0 blur!)
    for key, is_purp, sd in (("EYE_RED", False, 31), ("EYE_SMALL_RED", False, 32), ("EYE_SMALL_PURPLE", True, 33)):
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                nx = (x + 0.5) / w
                diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
                d = math.hypot((nx - 0.50) * 1.65, (ny - 0.50) * 1.95)
                set_dithered_magma(x0 + x, y0 + y, clamp01(1.18 - d * 0.96), purple=is_purp, seed=sd)

    # LÕI NGỰC & KHÓA THẮT LƯNG (`FURNACE_CORE`): LÕI THAN / NHAM THẠCH NỨT VỠ DẠNG PIXEL SẮC CẠNH (0 ĐỐM BLUR TRÒN MỊN!)
    # Mảng vỏ than nứt vỡ đen (`#180E14`) kẹp các khe nham thạch trắng vàng (`#FFF5B8 -> #FF7B00 -> #9E1B08`) & pixel dither đỏ sẫm!
    x0, y0, w, h = REG["FURNACE_CORE"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            diff[y0 + y, x0 + x] = (*C_COAL_CRUST, 255)
            # Tạo mảng tinh thể / than nứt vỡ sắc cạnh bằng khoảng cách từ tâm + đường nứt chéo hình sao!
            dx = (nx - 0.50) * 2.0
            dy = (ny - 0.50) * 2.0
            r_oct = max(abs(dx), abs(dy)) * 0.65 + (abs(dx) + abs(dy)) * 0.42
            # 3 khe nứt magma sắc cạnh tỏa ra từ tâm tinh thể lò lửa!
            crack_a = min(abs(dx - dy * 0.65), abs(dx + dy * 0.72), abs(dy - 0.10 * dx))
            if r_oct < 0.44:
                # Lõi tinh thể trung tâm trắng vàng chói sắc bậc (`#FFF5B8`)
                lvl = 4 if (r_oct < 0.30 or crack_a < 0.22) else 3
                set_pixel_magma(x0 + x, y0 + y, lvl)
            elif crack_a < 0.17 and r_oct < 0.96:
                # Mạch nứt nham thạch sáng rực xuyên qua lớp than nứt vỡ!
                lvl = 4 if r_oct < 0.64 else (3 if r_oct < 0.84 else 2)
                set_pixel_magma(x0 + x, y0 + y, lvl)
            elif r_oct < 0.74:
                # Vành than nứt nung đỏ cam sắc bậc (xen 2-3 mảnh vỏ than đen vỡ tạo độ gai góc thật!)
                shard = cellular_cluster(x, y, 3.0, 37)
                if shard < 0.26 and r_oct > 0.50:
                    diff[y0 + y, x0 + x] = (*C_COAL_CRUST, 255)
                else:
                    set_dithered_magma(x0 + x, y0 + y, clamp01(0.84 - r_oct * 0.62 + shard * 0.22), seed=37)
            elif r_oct < 1.02:
                # Viền đỏ sẫm sắc cạnh & pixel dither `#5C1014` (0 mờ nhòe!)
                set_dithered_magma(x0 + x, y0 + y, clamp01(0.54 - (r_oct - 0.74) * 1.45), seed=38)

    # Khe lửa sắc bậc cho lòng tai sói, gân gai vai & khe sáng dọc gót ủng (`MOLTEN_CRACK`)
    x0, y0, w, h = REG["MOLTEN_CRACK"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
            # Lắc 1px nhẹ theo chiều dọc tạo cảm giác khe nhiệt nứt thật chứ không kẻ thước thẳng
            wob = 0.06 * math.sin(ny * math.pi * 3.0)
            dx = abs((nx + wob) - 0.50) * 2.1
            end_y = clamp01(min(ny / 0.10, (1.0 - ny) / 0.10))
            set_dithered_magma(x0 + x, y0 + y, clamp01((1.08 - dx * 0.96) * (0.45 + 0.55 * end_y)), seed=39)

    # ==================== 2. GIÁP THÂN, BỤNG XẾP LAMELLAR, MŨ LÔNG XẾP TẦNG & GIÁP VAI THÉP ĐÚC ====================
    # Ngực nền (`CHEST_FRONT_CAV`): thép đúc 4 bậc + quầng đỏ sẫm `#5C1014` dạng PIXEL DITHER quanh lõi ngực (0 đốm blur!)
    fill_cast_steel_clusters("CHEST_FRONT_CAV", lift=-0.08, seed=41, top_light=0.28, dome_str=0.16, cell_sz=3.4)
    x0, y0, w, h = REG["CHEST_FRONT_CAV"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            dc = math.hypot((nx - 0.50) / 0.34, (ny - 0.42) / 0.26)
            if dc < 1.05:
                set_dithered_magma(x0 + x, y0 + y, clamp01(0.76 - dc * 0.72), seed=43)

    # Mặt lưng (`CHEST_BACK_PLATE`): thép đúc gồ ghề + khớp sống lưng sắt hun khói sắc sáng `#6B6375`
    fill_cast_steel_clusters("CHEST_BACK_PLATE", lift=-0.04, seed=44, top_light=0.30, dome_str=0.18, cell_sz=3.4)
    x0, y0, w, h = REG["CHEST_BACK_PLATE"]
    for y in range(h):
        if y % 5 in (1, 2, 3):
            diff[y0 + y, x0 + w // 2 - 1] = (*C_IRON_2, 255)
            diff[y0 + y, x0 + w // 2]     = (*(C_IRON_3 if y % 5 == 1 else C_IRON_2), 255)
            diff[y0 + y, x0 + w // 2 + 1] = (*C_IRON_1, 255)
        elif y % 5 == 4:
            for ox in (-1, 0, 1):
                diff[y0 + y, x0 + w // 2 + ox] = (*C_STEEL_0, 255)

    fill_cast_steel_clusters("CHEST_SIDE", lift=-0.08, seed=45, top_light=0.26, dome_str=0.16, cell_sz=3.2)

    # 2 Tấm ức chữ V (`CHEST_V_R`, `CHEST_V_L`): cụm pixel thép đúc 4 bậc + vết xước chiến đấu + đinh tán + dither đỏ sẫm mép trong!
    for key, is_right, sd in (("CHEST_V_R", True, 46), ("CHEST_V_L", False, 47)):
        dome_x = 0.36 if is_right else 0.64
        fill_cast_steel_clusters(key, lift=+0.08, seed=sd, top_light=0.40, dome_x=dome_x, dome_y=0.26, dome_str=0.30, cell_sz=3.2)
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                nx = (x + 0.5) / w
                inner_u = (1.0 - nx) if is_right else nx
                # Gờ ghép giáp vát chéo bằng bậc cụm pixel sắc (0 vạch thẳng cứng!)
                curve_y = 0.24 + (inner_u ** 1.15) * 0.52
                dy_c = ny - curve_y
                if -0.08 < dy_c < 0.0:
                    diff[y0 + y, x0 + x] = (*C_STEEL_3, 255)
                elif 0.0 <= dy_c < 0.07:
                    diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
                # Loang nhiệt đỏ sẫm dạng pixel dither ở mép trong hướng về lõi lò lửa!
                if inner_u < 0.28 and 0.18 < ny < 0.86:
                    vy = max(0.0, 1.0 - abs(ny - 0.50) / 0.38)
                    set_dithered_magma(x0 + x, y0 + y, (1.0 - inner_u / 0.28) * vy * 0.44, seed=sd + 6)
        if is_right:
            paint_scratches_chips_rivets(
                key,
                scratches=[(3, 4, 1, 1, 4), (10, 6, 1, 1, 3), (4, 14, 1, -1, 3)],
                chips=[(2, 18), (14, 3)],
                rivets=[(3, 10), (7, 15), (12, 18)],
            )
        else:
            paint_scratches_chips_rivets(
                key,
                scratches=[(14, 5, -1, 1, 4), (7, 12, -1, 1, 3), (12, 16, -1, -1, 2)],
                chips=[(15, 17), (3, 4)],
                rivets=[(14, 10), (10, 15), (5, 18)],
            )

    # BỤNG DƯỚI (`ABDOMEN_PLATE`): 3 tầng giáp xếp vát cong dạng cụm pixel thép đúc sắc nét + vết xước & đinh tán!
    fill_cast_steel_clusters("ABDOMEN_PLATE", lift=+0.02, seed=48, top_light=0.34, dome_y=0.22, dome_str=0.22, cell_sz=3.0)
    x0, y0, w, h = REG["ABDOMEN_PLATE"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            arch = ((abs(nx - 0.50) * 2.0) ** 1.65) * 0.14
            phase = ((ny + arch) * 3.0) % 1.0
            if phase < 0.17:
                diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
            elif 0.17 <= phase < 0.36 and abs(nx - 0.50) < 0.34:
                diff[y0 + y, x0 + x] = (*quantize_ramp(0.76 + (hash2(x, y, 49) - 0.5) * 0.25, STEEL_RAMP, x, y, 0.24), 255)
    paint_scratches_chips_rivets("ABDOMEN_PLATE", scratches=[(4, 3, 1, 1, 3), (12, 10, -1, 1, 3)], rivets=[(3, 6), (14, 6), (4, 12), (13, 12)])

    # MŨ TRÙM LÔNG XẾP TẦNG SẮC NÉT (`HELM_TOP`, `HELM_SIDE`, `HELM_BACK`) & MÕM THÉP ĐÚC (`HELM_SNOUT_TOP/SIDE`)
    paint_layered_pixel_fur("HELM_TOP",  tier_h=5.2, tuft_w=3.8, top_boost=0.30, seed=51)
    paint_layered_pixel_fur("HELM_SIDE", tier_h=5.2, tuft_w=3.6, top_boost=0.24, seed=52)
    fill_cast_steel_clusters("HELM_SNOUT_TOP",  lift=+0.10, seed=53, top_light=0.44, dome_y=0.26, dome_str=0.30, cell_sz=2.8)
    paint_scratches_chips_rivets("HELM_SNOUT_TOP", scratches=[(4, 3, 1, 1, 3), (11, 7, -1, 1, 2)], chips=[(2, 9)])
    fill_cast_steel_clusters("HELM_SNOUT_SIDE", lift=+0.05, seed=54, top_light=0.36, dome_y=0.24, dome_str=0.24, cell_sz=2.8)
    paint_scratches_chips_rivets("HELM_SNOUT_SIDE", scratches=[(5, 4, 1, 1, 3)], rivets=[(3, 8), (12, 8)])

    # MẶT SAU GÁY MŨ (`HELM_BACK`): lông bờm xếp tầng sắc nét + KHE NHIỆT CHỮ V GÃY KHÚC PIXEL SẮC CẠNH!
    paint_layered_pixel_fur("HELM_BACK", tier_h=5.2, tuft_w=3.8, top_boost=0.22, seed=55)
    paint_jagged_pixel_crevice(
        "HELM_BACK",
        pts_px=[(4.2, 2.8), (6.0, 8.2), (8.5, 14.6), (11.0, 8.2), (12.8, 2.8)],
        intensity=0.96, seed=59, max_dither_r=2.5, bright_core=True,
    )

    # GIÁP VAI (`PAULDRON_PLATE`): chỏm lông xếp tầng sắc ở mép trên + thép đúc 4 bậc gồ ghề + vết xước & đinh tán + khe nhiệt gãy khúc!
    fill_cast_steel_clusters("PAULDRON_PLATE", lift=+0.09, seed=56, top_light=0.40, dome_x=0.48, dome_y=0.30, dome_str=0.30, cell_sz=3.0)
    x0, y0, w, h = REG["PAULDRON_PLATE"]
    # Hàng chỏm lông răng cưa sắc nét phủ rủ từ mép trên tấm vai (không kẻ vạch thẳng!)
    for x in range(w):
        u = ((x / 3.6) % 1.0) * 2.0 - 1.0
        tip_y = int(round(3.6 + (1.0 - abs(u)) * 2.2 + (hash2(x // 3, 1, 58) - 0.5) * 1.4))
        for y in range(min(h, tip_y + 1)):
            if y == tip_y:
                diff[y0 + y, x0 + x] = (*C_FUR_0, 255)
            elif y >= tip_y - 1 and abs(u) < 0.55:
                diff[y0 + y, x0 + x] = (*C_FUR_3, 255)
            elif y <= 1:
                diff[y0 + y, x0 + x] = (*C_FUR_1, 255)
            else:
                diff[y0 + y, x0 + x] = (*(C_FUR_2 if ((x + y) & 1) == 0 else C_FUR_1), 255)
    paint_scratches_chips_rivets(
        "PAULDRON_PLATE",
        scratches=[(3, 8, 1, 1, 4), (14, 9, -1, 1, 3), (4, 15, 1, 0, 3)],
        chips=[(2, 16), (17, 13)],
        rivets=[(3, 11), (16, 11), (5, 17), (14, 17)],
    )
    paint_jagged_pixel_crevice(
        "PAULDRON_PLATE",
        pts_px=[(9.5, 5.2), (10.6, 9.4), (8.6, 13.5), (9.8, 17.6)],
        intensity=0.96, seed=57, max_dither_r=2.6, bright_core=True,
    )

    # ==================== 3. BẮP TAY, CẲNG TAY, GĂNG, LƯỠI ĐAO, ĐÙI & ỐNG CHÂN VẢY RÈN XẾP CHỒNG! ====================
    fill_cast_steel_clusters("ARM_BICEP", lift=+0.04, seed=61, top_light=0.36, dome_y=0.24, dome_str=0.24, cell_sz=3.0)
    x0, y0, w, h = REG["ARM_BICEP"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            arch = ((abs(nx - 0.50) * 2.0) ** 1.6) * 0.10
            phase = ((ny + arch) * 2.6) % 1.0
            if phase < 0.16:
                diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
            elif 0.16 <= phase < 0.30 and abs(nx - 0.50) < 0.35:
                diff[y0 + y, x0 + x] = (*C_STEEL_3, 255)
    paint_scratches_chips_rivets("ARM_BICEP", scratches=[(3, 4, 1, 1, 3), (11, 11, -1, 1, 3)], rivets=[(2, 8), (13, 8)])

    fill_cast_steel_clusters("FOREARM_FRONT", lift=+0.06, seed=62, top_light=0.38, dome_y=0.26, dome_str=0.26, cell_sz=3.0)
    paint_scratches_chips_rivets("FOREARM_FRONT", scratches=[(4, 5, 1, 1, 4), (11, 13, -1, 1, 3)], chips=[(2, 17)], rivets=[(3, 3), (12, 3), (3, 18), (12, 18)])

    fill_cast_steel_clusters("FOREARM_OUTER", lift=+0.08, seed=63, top_light=0.40, dome_y=0.26, dome_str=0.28, cell_sz=3.0)
    paint_scratches_chips_rivets("FOREARM_OUTER", scratches=[(3, 5, 1, 1, 3), (14, 14, -1, 1, 3)], rivets=[(3, 4), (14, 4), (3, 19), (14, 19)])
    paint_jagged_pixel_crevice(
        "FOREARM_OUTER",
        pts_px=[(9.2, 4.2), (7.6, 10.0), (10.2, 15.2), (8.6, 20.4)],
        intensity=0.94, seed=64, max_dither_r=2.4, bright_core=True,
    )

    # Găng tay thép đúc sắc cạnh + thanh khớp đốt sắt hun khói bắt sáng `#6B6375` (0 viền hộp 1px!)
    fill_cast_steel_clusters("GAUNTLET_HAND", lift=+0.04, seed=65, top_light=0.34, dome_y=0.30, dome_str=0.24, cell_sz=2.8)
    x0, y0, w, h = REG["GAUNTLET_HAND"]
    for x in range(w):
        diff[y0 + 0, x0 + x] = (*C_STEEL_0, 255)
    for x in range(1, w - 1):
        diff[y0 + 3, x0 + x] = (*(C_IRON_3 if (x % 3 != 0) else C_IRON_2), 255)
        diff[y0 + 4, x0 + x] = (*C_IRON_0, 255)
    for kx in (3, 6, 10, 13):
        if kx < w - 1:
            diff[y0 + 2, x0 + kx] = (*C_IRON_4, 255)
            for ky in range(6, h - 1):
                diff[y0 + ky, x0 + kx - 1] = (*C_STEEL_0, 255)
                if ky % 3 == 1:
                    diff[y0 + ky, x0 + kx] = (*C_STEEL_3, 255)

    # Song đao cánh tay (`BLADE_FIN_SIDE`): thép đúc gồ ghề + vết xước + lưỡi lửa pixel sắc bậc!
    fill_cast_steel_clusters("BLADE_FIN_SIDE", lift=+0.08, seed=66, top_light=0.40, dome_x=0.34, dome_y=0.34, dome_str=0.28, cell_sz=3.0)
    paint_scratches_chips_rivets("BLADE_FIN_SIDE", scratches=[(4, 6, 1, 1, 4), (5, 16, 1, -1, 3)], rivets=[(3, 4), (3, 22)])
    x0, y0, w, h = REG["BLADE_FIN_SIDE"]
    for y in range(h):
        for x in range(w):
            dist_e = (w - 1) - x
            if dist_e == 0:
                set_pixel_magma(x0 + x, y0 + y, 4)
            elif dist_e == 1:
                set_pixel_magma(x0 + x, y0 + y, 3)
            elif dist_e == 2:
                set_pixel_magma(x0 + x, y0 + y, 2)
            elif dist_e == 3 and ((x + y) & 1) == 0:
                set_pixel_magma(x0 + x, y0 + y, 1)
            elif x <= 1:
                diff[y0 + y, x0 + x] = (*(C_IRON_3 if x == 1 else C_IRON_1), 255)

    # HỖ TRỢ VẼ HỌA TIẾT TẤM GIÁP VẢY RÈN XẾP CHỒNG SẦN THÉP (cho Đùi `LEG_FRONT` & Ống Chân `BOOT_FRONT` — XÓA đường cong chữ U đều!)
    def fill_forged_scale_plates(key: str, scale_w: float = 5.4, scale_h: float = 4.6, seed: int = 71):
        """
        Họa tiết các tấm giáp vảy rèn xếp chồng (staggered hammered forged steel scales):
        - Từng vảy hình khiên thuôn xếp so le giữa các hàng, viền bóng khấc `#120D14` tách tầng sắc nét.
        - Bề mặt mỗi vảy đánh 4 sắc độ thép đúc gồ ghề (`#120D14 -> #1E1724 -> #2E2438 -> #493C56`) + điểm sáng đỉnh vảy!
        - TUYỆT ĐỐI KHÔNG kẻ viền hộp chữ nhật 1px bao quanh mép cube!
        """
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                row = int(math.floor(y / scale_h))
                x_off = x + (row & 1) * (scale_w * 0.5)
                col_id = int(math.floor(x_off / scale_w))
                u = ((x_off / scale_w) - col_id) * 2.0 - 1.0  # -1..+1 trong 1 vảy
                # Hình dáng đáy vảy rèn thuôn nhọn nhẹ dạng khiên cổ (không phải đường U đều ngang cả đùi!)
                rim_y = scale_h - 0.55 - (u * u) * 1.45 + (hash2(col_id, row, seed) - 0.5) * 0.65
                ly = y - row * scale_h
                if ly >= rim_y:
                    # Khe bóng sâu `#120D14` nằm ngay dưới mũi vảy tầng trên
                    diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
                    continue
                # Mép hai bên vảy có khe rãnh mỏng tự nhiên
                if abs(u) > 0.84 and ly > 1.0:
                    diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
                    continue
                # Lồi thép rèn bên trong từng vảy (sáng nhất ở tâm trên, có độ sần hammered cluster!)
                t_y = clamp01(ly / max(1.0, rim_y))
                convex = (1.0 - abs(u) * 0.68) * (0.35 + 0.65 * (1.0 - abs(t_y - 0.42)))
                dir_top = (1.0 - ny) * 0.28
                plate_var = (hash2(col_id, row, seed + 5) - 0.5) * 0.24
                cl = (hash2(x, y, seed + 11) - 0.5) * 0.14
                v = 0.12 + convex * 0.56 + dir_top + plate_var + cl
                diff[y0 + y, x0 + x] = (*quantize_ramp(v, STEEL_RAMP, x, y, dither_amt=0.28), 255)

    # ĐÙI (`LEG_FRONT`): các tấm giáp vảy rèn xếp chồng sần thép + vết xước & đinh tán + khe nhiệt NGẮN gãy khúc rỉ ra từ kẽ giáp!
    fill_forged_scale_plates("LEG_FRONT", scale_w=5.2, scale_h=4.6, seed=71)
    paint_scratches_chips_rivets(
        "LEG_FRONT",
        scratches=[(2, 3, 1, 1, 3), (12, 7, -1, 1, 3), (3, 17, 1, 1, 3)],
        chips=[(13, 19), (2, 11)],
        rivets=[(3, 2), (12, 2), (4, 21), (11, 21)],
    )
    # 2 khe nhiệt mảnh ngắn gãy khúc tự nhiên rỉ ra từ kẽ vảy rèn (thay thế hoàn toàn các đường chữ U đều!)
    paint_jagged_pixel_crevice(
        "LEG_FRONT",
        pts_px=[(4.4, 6.2), (7.2, 8.8), (6.0, 11.8)],
        intensity=0.88, seed=72, max_dither_r=1.85, bright_core=True, core_r=0.40,
    )
    paint_jagged_pixel_crevice(
        "LEG_FRONT",
        pts_px=[(10.8, 13.6), (8.6, 16.0), (10.2, 18.6)],
        intensity=0.84, seed=73, max_dither_r=1.80, bright_core=True, core_r=0.38,
    )

    fill_cast_steel_clusters("LEG_SIDE", lift=+0.00, seed=73, top_light=0.34, dome_y=0.26, dome_str=0.22, cell_sz=3.2)
    paint_scratches_chips_rivets("LEG_SIDE", scratches=[(4, 6, 1, 1, 3), (10, 15, -1, 1, 3)], rivets=[(3, 3), (12, 3)])
    fill_cast_steel_clusters("LEG_BACK", lift=-0.06, seed=74, top_light=0.24, dome_y=0.30, dome_str=0.16, cell_sz=3.4)

    # KHIÊN GỐI NANH SÓI (`KNEE_SHIELD`): thép đúc 4 bậc gồ ghề + vết xước & đinh tán + khe nhiệt mảnh ngắn!
    fill_cast_steel_clusters("KNEE_SHIELD", lift=+0.07, seed=75, top_light=0.40, dome_y=0.24, dome_str=0.28, cell_sz=2.8)
    x0, y0, w, h = REG["KNEE_SHIELD"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            wing = abs(nx - 0.50) - (0.44 - ny * 0.34)
            if wing > 0.04:
                diff[y0 + y, x0 + x] = (*C_STEEL_0, 255)
            elif abs(nx - 0.50) < 0.07 and 0.14 < ny < 0.86:
                diff[y0 + y, x0 + x] = (*C_STEEL_3, 255)
    paint_scratches_chips_rivets("KNEE_SHIELD", scratches=[(4, 4, 1, 1, 3), (11, 8, -1, 1, 2)], rivets=[(3, 3), (12, 3)])
    paint_jagged_pixel_crevice(
        "KNEE_SHIELD",
        pts_px=[(7.8, 5.2), (7.2, 9.6), (8.2, 13.8)],
        intensity=0.88, seed=76, max_dither_r=2.0, bright_core=True,
    )

    # ỐNG CHÂN ỦNG (`BOOT_FRONT`): các tấm giáp vảy rèn xếp chồng sần thép + vết xước/đinh tán + 1 khe nhiệt ngắn gãy khúc tự nhiên!
    fill_forged_scale_plates("BOOT_FRONT", scale_w=5.6, scale_h=4.6, seed=77)
    paint_scratches_chips_rivets(
        "BOOT_FRONT",
        scratches=[(3, 4, 1, 1, 3), (13, 12, -1, 1, 3)],
        chips=[(14, 5)],
        rivets=[(3, 3), (14, 3), (4, 16), (13, 16)],
    )
    paint_jagged_pixel_crevice(
        "BOOT_FRONT",
        pts_px=[(6.6, 6.8), (9.2, 9.8), (7.8, 13.2), (10.0, 15.4)],
        intensity=0.86, seed=78, max_dither_r=1.85, bright_core=True, core_r=0.38,
    )

    fill_cast_steel_clusters("BOOT_SIDE", lift=+0.02, seed=79, top_light=0.34, dome_y=0.28, dome_str=0.22, cell_sz=3.2)
    paint_scratches_chips_rivets("BOOT_SIDE", scratches=[(4, 6, 1, 1, 3), (12, 12, -1, 1, 3)], rivets=[(3, 15), (14, 15)])

    # GÓT ỦNG (`BOOT_HEEL`): thép đúc gồ ghề 4 sắc độ + đinh tán sắt sắc `#6B6375` + vết xước (0 viền hộp 1px!)
    fill_cast_steel_clusters("BOOT_HEEL", lift=+0.02, seed=80, top_light=0.32, dome_y=0.28, dome_str=0.24, cell_sz=3.0)
    paint_scratches_chips_rivets("BOOT_HEEL", scratches=[(4, 5, 1, 1, 3), (11, 10, -1, 1, 3)], rivets=[(3, 4), (12, 4), (3, 13), (12, 13)])

    # Bờm lông xếp tầng sắc nét (`CHARRED_MANE`)
    paint_layered_pixel_fur("CHARRED_MANE", tier_h=5.6, tuft_w=4.0, top_boost=0.24, seed=81)

    # ==================== 4. ALPHA-CUTOUT: MẮT XÍCH KIM LOẠI SẮC `#6B6375`, TÀ LÔNG XẾP TẦNG & ÁO CHOÀNG BỜM LƯNG SẮC NÉT ====================
    # (a) Mắt xích sắt hun khói 3D (`CHAIN_LINK_FACE`): pixel bắt sáng kim loại sắc `#6B6375` nổi rõ từng đốt xích!
    x0, y0, w, h = REG["CHAIN_LINK_FACE"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            dx = abs(nx - 0.50) / 0.45
            dy = abs(ny - 0.50) / 0.47
            r_out = (dx ** 2.6 + dy ** 2.6) ** (1.0 / 2.6)
            r_in  = ((abs(nx - 0.50) / 0.20) ** 2.4 + (abs(ny - 0.50) / 0.25) ** 2.4) ** (1.0 / 2.4)
            if r_out > 1.02 or r_in < 0.86:
                continue
            ring_mid = 1.0 - abs((r_out - 0.72) / 0.30)
            v = clamp01(0.18 + ring_mid * 0.66 + (0.28 - ny * 0.38))
            # Điểm bắt sáng kim loại sắc `#6B6375` / `#867E90` trên cung trên & cạnh ngoài mắt xích!
            if ring_mid > 0.72 and ny < 0.46:
                col = C_IRON_4 if (ny < 0.26 and abs(nx - 0.50) < 0.26) else C_IRON_3
            else:
                col = quantize_ramp(v, IRON_RAMP, x, y, dither_amt=0.24)
            diff[y0 + y, x0 + x] = (*col, 255)

    # (b) Tà lông hông (`HIP_TASSET`): thép đúc + chỏm lông xếp tầng sắc nét + gấu cháy pixel sắc bậc!
    x0, y0, w, h = REG["HIP_TASSET"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            jag_bot = 0.88 - abs(nx - 0.45) * 0.24 + (smooth_noise2(x / 2.0, 4.0, 91) - 0.5) * 0.24
            if ny > jag_bot:
                continue
            if ny < 0.24 + (hash2(x // 2, 3, 93) - 0.5) * 0.06:
                cl = (cellular_cluster(x, y, 2.8, 93) - 0.5) * 0.34
                diff[y0 + y, x0 + x] = (*quantize_ramp(0.32 + (1.0 - ny / 0.28) * 0.42 + cl, STEEL_RAMP, x, y, 0.28), 255)
                continue
            # Chỏm lông xếp tầng sắc nét trên tà hông
            tier = int(math.floor(y / 5.4))
            xs = x + (tier & 1) * 1.9
            tid = int(math.floor(xs / 3.8))
            u = ((xs / 3.8) - tid) * 2.0 - 1.0
            eff_h = 5.4 + (1.0 - abs(u)) * 1.9 + (hash2(tid, tier, 92) - 0.5) * 1.2 - 0.8
            ly = y - tier * 5.4
            if ly >= eff_h:
                c = C_FUR_0 if (ly - eff_h) < 1.1 else C_FUR_1
            else:
                t_tip = clamp01(ly / max(1.5, eff_h))
                c = C_FUR_3 if (t_tip > 0.76 and abs(u) < 0.50) else quantize_ramp(0.14 + t_tip * 0.62, FUR_RAMP, x, y, 0.22)
            dist_hem = jag_bot - ny
            if dist_hem < 0.19:
                ft = 1.0 - dist_hem / 0.19
                al = 255 if ft < 0.68 else 195
                diff[y0 + y, x0 + x] = (*(C_FUR_SINGE if ft > 0.35 else c), al)
                if ft > 0.24:
                    set_dithered_magma(x0 + x, y0 + y, 0.22 + (ft ** 1.15) * 0.76, seed=94)
            else:
                diff[y0 + y, x0 + x] = (*c, 255)

    # (c) Đã xóa hoàn toàn sticker lửa tam giác phẳng ở gót ủng (`FLAME_HEEL`, `FLAME_SIDE` để trống sạch!)

    # (d) ÁO CHOÀNG BỜM LÔNG XẾP TẦNG SẮC NÉT (`PELT_UPPER` + `PELT_LOWER` — khớp 100% độ sắc với gấu lửa cháy bên dưới!)
    def paint_layered_hellhound_pelt(key: str, seg_idx: int):
        x0, y0, w, h = REG[key]
        tier_h = 6.2
        tuft_w = 4.6
        for y in range(h):
            ny = (y + 0.5) / h
            gy = (seg_idx + ny) / 2.0
            global_y = seg_idx * 40 + y
            for x in range(w):
                nx = (x + 0.5) / w
                dx = abs(nx - 0.50)
                side_jag = (smooth_noise2(3.0, global_y / 3.2, 111) - 0.5) * 0.08
                half_w = (0.45 + gy * 0.04) + side_jag
                if seg_idx == 1:
                    tatter = (smooth_noise2(x / 3.0, 5.0, 113) - 0.48) * 0.36 + (hash2(x, 11, 115) - 0.5) * 0.22
                    lobe = 0.80 - abs(dx - 0.22) * 0.32
                    bot_lim = lobe + tatter
                else:
                    bot_lim = 1.0
                if dx > half_w or ny > bot_lim:
                    continue
                if seg_idx == 1 and (bot_lim - ny) < 0.22 and hash2(x, y, 117) < 0.12:
                    continue

                # Đai ghim sắt hun khói sắc cạnh ở mép trên vai áo choàng (có điểm sáng `#6B6375` & đinh tán!)
                if seg_idx == 0 and y < 5:
                    if y in (0, 4):
                        c_bar = C_IRON_0
                    elif y == 1:
                        c_bar = C_IRON_3 if (x % 6 in (2, 3, 4)) else C_IRON_2
                    else:
                        c_bar = C_IRON_4 if (y == 2 and x % 10 == 5) else C_IRON_1
                    diff[y0 + y, x0 + x] = (*c_bar, 255)
                    continue

                # Từng lớp chỏm lông thú xù xếp chồng so le tự nhiên ở nhiều cao độ (XÓA hẳn sọc ngang kiểu ngói lợp!)
                fan_x = (x - w * 0.5) * (1.0 - gy * 0.08) + w * 0.5
                xs = fan_x + math.sin(global_y * 0.18 + (nx - 0.5) * 2.4) * 1.15
                tid = int(math.floor(xs / tuft_w))
                u = ((xs / tuft_w) - tid) * 2.0 - 1.0
                # Độ lệch dọc mạnh theo từng dải lọn lông tạo hình dáng bộ lông sói xù bất quy tắc
                col_warp = hash2(tid, 13, 119) * tier_h * 1.55 + math.sin(x * 0.26) * 1.8
                yw = global_y + col_warp
                tier = int(math.floor(yw / tier_h))
                tip_drop = (1.0 - abs(u)) * 3.4 + (hash2(tid, tier, 119) - 0.5) * 2.2
                ly = yw - tier * tier_h
                eff_h = tier_h + tip_drop - 1.2

                if ly >= eff_h:
                    c = C_FUR_0 if (ly - eff_h) < 1.35 else C_FUR_1
                else:
                    t_tip = clamp01(ly / max(1.8, eff_h))
                    strand = 0.15 if ((int(round(xs)) + tid) & 1) == 0 else -0.10
                    tvar = (hash2(tid, tier, 121) - 0.5) * 0.24
                    top_l = (1.0 - gy) * 0.24 - dx * 0.18
                    v = 0.10 + (t_tip ** 1.2) * 0.64 + strand + tvar + top_l
                    if t_tip > 0.76 and abs(u) < 0.44:
                        c = C_FUR_4 if (gy < 0.46 and hash2(x, y, 127) > 0.40) else C_FUR_3
                    elif t_tip < 0.20:
                        c = C_FUR_0 if hash2(x, y, 129) > 0.35 else C_FUR_1
                    else:
                        c = quantize_ramp(v, FUR_RAMP, x, y, dither_amt=0.22)

                if seg_idx == 1:
                    dist_hem = bot_lim - ny
                    if dist_hem < 0.26:
                        ft = 1.0 - max(0.0, dist_hem) / 0.26
                        al = 255 if ft < 0.70 else 190
                        diff[y0 + y, x0 + x] = (*(C_FUR_SINGE if ft > 0.30 else c), al)
                        ember_s = (ft ** 1.12) * (0.58 + 0.42 * hash2(x, y // 2, 123))
                        if ember_s > 0.14:
                            set_dithered_magma(x0 + x, y0 + y, min(0.98, ember_s), seed=123)
                        continue
                if (half_w - dx) < 0.042 and gy > 0.36 and hash2(x, y, 125) > 0.46:
                    diff[y0 + y, x0 + x] = (*C_FUR_SINGE, 240)
                    set_dithered_magma(x0 + x, y0 + y, 0.28 + gy * 0.42, seed=125)
                else:
                    diff[y0 + y, x0 + x] = (*c, 255)

    paint_layered_hellhound_pelt("PELT_UPPER", 0)
    paint_layered_hellhound_pelt("PELT_LOWER", 1)

    # ==================== 5. EXTRUDE VIỀN UV 1px CHO TOÀN BỘ Ô OPAQUE (CHỐNG 100% VIỀN TRẮNG/ALPHA BLEED!) ====================
    for key, (x0, y0, w, h) in REG.items():
        if key in CUTOUT_KEYS or key == "EMPTY_TRANS":
            continue
        for arr in (diff, glow):
            if y0 - 1 >= 0:
                arr[y0 - 1, x0:x0 + w] = arr[y0, x0:x0 + w]
            if y0 + h < TEX_H:
                arr[y0 + h, x0:x0 + w] = arr[y0 + h - 1, x0:x0 + w]
            if x0 - 1 >= 0:
                arr[y0:y0 + h, x0 - 1] = arr[y0:y0 + h, x0]
            if x0 + w < TEX_W:
                arr[y0:y0 + h, x0 + w] = arr[y0:y0 + h, x0 + w - 1]
            if y0 - 1 >= 0 and x0 - 1 >= 0:
                arr[y0 - 1, x0 - 1] = arr[y0, x0]
            if y0 - 1 >= 0 and x0 + w < TEX_W:
                arr[y0 - 1, x0 + w] = arr[y0, x0 + w - 1]
            if y0 + h < TEX_H and x0 - 1 >= 0:
                arr[y0 + h, x0 - 1] = arr[y0 + h - 1, x0]
            if y0 + h < TEX_H and x0 + w < TEX_W:
                arr[y0 + h, x0 + w] = arr[y0 + h - 1, x0 + w - 1]

    out_diff = ASSETS / "textures" / "armor" / "cerberus_armor.png"
    out_glow = ASSETS / "textures" / "armor" / "cerberus_armor_glowmask.png"
    out_diff.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(diff, mode="RGBA").save(out_diff)
    Image.fromarray(glow, mode="RGBA").save(out_glow)
    glow_px = int((glow[:, :, 3] > 0).sum())
    semi_px = int(((diff[:, :, 3] > 0) & (diff[:, :, 3] < 250)).sum())
    print(f"TEX_OK: {out_diff} & {out_glow} ({TEX_W}x{TEX_H}, glowPx={glow_px}, semiPx={semi_px})")
    return diff, glow


def build_cerberus_item_icons():
    """Giữ sạch 6 icon Cerberus chuẩn bảng màu Hắc Diện Tím Than + Sắt Hun Khói + Lửa Địa Ngục."""
    pal16 = {
        ".": (  0,   0,   0,   0),
        "0": ( 18,  13,  20, 255),  # #120D14 bậc 0 thép đúc
        "1": ( 30,  23,  36, 255),  # #1E1724 bậc 1 thép đúc
        "2": ( 46,  36,  56, 255),  # #2E2438 bậc 2 thép đúc
        "3": ( 73,  60,  86, 255),  # #493C56 bậc 3 thép đúc
        "4": ( 94,  82, 107, 255),  # #5E526B vết xước chiến đấu sắc
        "s": ( 70,  62,  80, 255),  # #463E50 sắt hun khói
        "m": ( 45,  39,  51, 255),  # #2D2733 sắt hun khói tối
        "c": (107,  99, 117, 255),  # #6B6375 điểm sáng kim loại sắc trên đốt xích
        "d": ( 92,  16,  20, 255),  # #5C1014 dither đỏ sẫm
        "r": (158,  27,   8, 255),  # #9E1B08 bậc nham thạch đỏ
        "o": (255, 123,   0, 255),  # #FF7B00 bậc nham thạch cam
        "h": (255, 245, 184, 255),  # #FFF5B8 lõi nứt trắng vàng
        "i": (232, 226, 236, 255),
        "b": ( 24,  14,  20, 255),  # #180E14 vỏ than nứt vỡ
    }
    pal32 = dict(pal16)
    pal32.update({
        "5": ( 92,  82, 118, 255),
        "c": (118, 112, 130, 255),
        "w": (255, 252, 224, 255),
        "g": (176, 170, 184, 255),
        "p": (184,  62, 255, 255),
        "q": (244, 194, 255, 255),
        "v": ( 92,  24, 152, 255),
    })

    def mirror_32(half_rows, eye_left_map=None, eye_right_map=None):
        assert len(half_rows) == 32
        full = []
        for hr in half_rows:
            assert len(hr) == 16
            left, right = hr, hr[::-1]
            if eye_left_map:
                for k, v in eye_left_map.items(): left = left.replace(k, v)
            if eye_right_map:
                for k, v in eye_right_map.items(): right = right.replace(k, v)
            full.append(left + right)
        return full

    # Mũ sói Hở Mặt v4: tai sói kéo dài vuốt sắc có khe sáng cam-vàng lòng tai + mắt rực + 2 cặp nanh thái dương + 2 tấm má mỏng!
    helmet_32 = mirror_32([
        "................",
        "...0............",
        "...05...........",
        "...040..........",
        "....04o0........",
        "....03ho0.......",
        "....023or0......",
        ".....023r0......",
        ".....0123400000.",
        ".....00234433340",
        ".....03443222332",
        "....023322233223",
        "....0r1234432222",
        "....0d0120023332",
        ".....0120ro01233",
        ".....01210hw0232",
        "....0021100dr022",
        "....032122100132",
        "....02320i022321",
        "....02310i001210",
        "....0221.0..000.",
        "....0221........",
        "....0121........",
        "....0120........",
        ".....0210.......",
        ".....0120.......",
        "......010.......",
        "......00........",
        "................",
        "................",
        "................",
        "................",
    ])

    # Giáp ngực Hellhound Warden v4: Giáp vai 2 tầng vát sắc + 1 cặp gai lớn vuốt ngược + xích chéo + khe lửa vai + Lõi Lò Lửa rực!
    chestplate_32 = mirror_32([
        "................",
        "................",
        "..0.............",
        "..050...........",
        "..04o0..........",
        "...0430.........",
        "...034200.......",
        "..012343200.....",
        ".0123sc32100....",
        "0234s22sc2100000",
        "01232oh2sc301211",
        "0023o2220sc01221",
        ".034r33202sc2210",
        ".03432232022cs21",
        ".023211210221cs1",
        ".0232r12202320sc",
        ".0121112102330oh",
        ".00233320012rohw",
        "032234321012rhw0",
        "02o223211002rh0c",
        "02r222211012rhw0",
        "022223211012rohw",
        "0222222110221cs1",
        "012223211022cs21",
        "0csssssc0.0sc012",
        ".0smmmms0.033011",
        ".01222210.022111",
        ".01211210.0csssc",
        ".00122210.000000",
        "..0i010i0.......",
        "..0i0.0i0.......",
        "...0...0........",
    ])

    icons = {
        "cerberus_helmet.png": helmet_32,
        "cerberus_chestplate.png": chestplate_32,
        "cerberus_leggings.png": [
            "................",
            "..000000000000..",
            "..0csssccsssc0..",
            "..0232m22m2320..",
            "..031221122130..",
            ".023sr1001rs320.",
            ".022bro00orb220.",
            ".0d2boh00hob2d0.",
            ".0r2bro00orb2r0.",
            "..0434d00d4340..",
            "..013s2002s310..",
            "..012s1001s210..",
            "..012210012210..",
            "..01110..01110..",
            "...000....000...",
            "................",
        ],
        "cerberus_boots.png": [
            "................",
            "................",
            "..00000..00000..",
            "..0csc0..0csc0..",
            "..02320..02320..",
            "..04210..01240..",
            ".002r10..01r200.",
            ".023o32..23o320.",
            ".021h10..01h120.",
            ".020r430034r020.",
            ".02023100132020.",
            ".0s1204004021s0.",
            ".0i2i0i00i0i2i0.",
            ".0i1i0i00i0i1i0.",
            "..0.0.0..0.0.0..",
            "................",
        ],
    }
    item_dir = ASSETS / "textures" / "item"
    item_dir.mkdir(parents=True, exist_ok=True)
    for fname, rows in icons.items():
        sz = len(rows)
        cur_pal = pal32 if sz == 32 else pal16
        arr = np.zeros((sz, sz, 4), dtype=np.uint8)
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                arr[y, x] = cur_pal[ch]
        Image.fromarray(arr, "RGBA").save(item_dir / fname)
    print(f"ICONS_OK: Updated 4 Hellhound Warden armor icons -> {item_dir}")


def render_cerberus_previews(geo_data, diff_img, glow_img):
    """Render ảnh kiểm định 3D đa góc (áp đúng góc xoay xương `cerberus_shoulder_head_r/l` ±18° Yaw / -8° Pitch + alpha blend!)."""
    all_faces = []
    bones_map = {b["name"]: b for b in geo_data["minecraft:geometry"][0]["bones"]}

    def add_dummy(center, size, rgb):
        cx, cy, cz = center
        sx, sy, sz = size
        x0, x1 = cx - sx * 0.5, cx + sx * 0.5
        y0, y1 = cy - sy * 0.5, cy + sy * 0.5
        z0, z1 = cz - sz * 0.5, cz + sz * 0.5
        pts = np.array([
            [x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0],
            [x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1],
        ], dtype=np.float64)
        for idxs in ([0, 1, 2, 3], [5, 4, 7, 6], [1, 5, 6, 2], [4, 0, 3, 7], [3, 2, 6, 7], [4, 5, 1, 0]):
            all_faces.append((pts[idxs], None, rgb, False))

    # Nhân vật Steve + lớp áo ngoài outer sleeve (4.50x12.20x4.50) màu sáng để kiểm định 100% KHÔNG còn 2 ô vuông hở da/áo ở bắp tay!
    add_dummy([0.0, 28.0, 0.0], [7.9, 7.9, 7.9], (196, 168, 146))
    add_dummy([-1.8, 28.1, -3.98], [1.4, 0.9, 0.12], (52, 68, 128))
    add_dummy([+1.8, 28.1, -3.98], [1.4, 0.9, 0.12], (52, 68, 128))
    add_dummy([ 0.0, 26.8, -3.98], [1.4, 0.8, 0.12], (166, 132, 110))
    add_dummy([ 0.0, 25.5, -3.98], [2.4, 0.7, 0.12], (124, 86, 72))
    add_dummy([0.0, 18.0, 0.0], [8.40, 12.20, 4.40], (165, 165, 175))
    add_dummy([-6.0, 18.0, 0.0], [4.50, 12.20, 4.50], (218, 180, 152))
    add_dummy([+6.0, 18.0, 0.0], [4.50, 12.20, 4.50], (218, 180, 152))
    add_dummy([-2.0, 6.0, 0.0], [4.40, 12.20, 4.40], (140, 140, 155))
    add_dummy([+2.0, 6.0, 0.0], [4.40, 12.20, 4.40], (140, 140, 155))

    def get_bone_chain(bname):
        ch = []
        cur = bname
        while cur:
            ch.append(cur)
            cur = bones_map[cur].get("parent")
        return ch

    for bone in geo_data["minecraft:geometry"][0]["bones"]:
        # Mặc định ẩn 2 lưỡi đao co rút trong ảnh nghỉ để nhìn rõ dáng giáp chuẩn (như trong game!)
        if bone["name"] in ("cerberus_arm_blade_r", "cerberus_arm_blade_l"):
            continue
        chain = get_bone_chain(bone["name"])
        for c in bone.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            corners = np.array([
                [ox, oy, oz], [ox + sx, oy, oz], [ox + sx, oy + sy, oz], [ox, oy + sy, oz],
                [ox, oy, oz + sz], [ox + sx, oy, oz + sz], [ox + sx, oy + sy, oz + sz], [ox, oy + sy, oz + sz],
            ], dtype=np.float64)
            if "rotation" in c:
                piv = np.array(c["pivot"], dtype=np.float64)
                R = bedrock_rot_matrix(c["rotation"])
                corners = (R @ (corners - piv).T).T + piv
            # Áp rotation của chuỗi xương (bao gồm Yaw ±18° & Pitch -8° của 2 đầu vai!)
            for bn in chain:
                bobj = bones_map[bn]
                if "rotation" in bobj:
                    piv = np.array(bobj["pivot"], dtype=np.float64)
                    R = bedrock_rot_matrix(bobj["rotation"])
                    corners = (R @ (corners - piv).T).T + piv
            uv_map = c["uv"]
            for fname, idxs in (
                ("north", [0, 1, 2, 3]), ("south", [5, 4, 7, 6]),
                ("west",  [1, 5, 6, 2]), ("east",  [4, 0, 3, 7]),
                ("up",    [3, 2, 6, 7]), ("down",  [4, 5, 1, 0]),
            ):
                fuv = uv_map[fname]
                if fuv["uv"] == list(REG["EMPTY_TRANS"][:2]):
                    continue
                is_trans = (fuv["uv"][1] >= 102)
                all_faces.append((corners[idxs], fuv, None, is_trans))

    opaque_f = [f for f in all_faces if not f[3]]
    trans_f  = [f for f in all_faces if f[3]]

    def raster(view_mat, w, h, sc, center, ambient=0.58, bg=(22, 20, 28)):
        fb = np.zeros((h, w, 3), dtype=np.float32)
        fb[:, :] = bg
        zbuf = np.full((h, w), -1e9, dtype=np.float32)
        ld = np.array([0.34, 0.74, -0.58], dtype=np.float64); ld /= np.linalg.norm(ld)
        cx, cy = w * 0.5, h * 0.52

        def draw_pass(flist, is_tp):
            items = []
            for quad, uv, flat_rgb, _ in flist:
                rel = quad - center[None, :]
                cam = (view_mat @ rel.T).T
                items.append((float(cam[:, 2].mean()), quad, cam, uv, flat_rgb))
            if is_tp:
                items.sort(key=lambda it: it[0])  # back-to-front (smaller cam.z is farther since zbuf uses >)
            for _, quad, cam, uv, flat_rgb in items:
                n = np.cross(quad[1] - quad[0], quad[3] - quad[0])
                nl = np.linalg.norm(n)
                if nl < 1e-6: continue
                n /= nl
                shade = ambient + (1.0 - ambient) * abs(float(np.dot(n, ld)))
                scr = np.stack([cx - cam[:, 0] * sc, cy - cam[:, 1] * sc, cam[:, 2]], axis=1)
                if uv is not None:
                    u0, v0 = uv["uv"]; uw, uh = uv["uv_size"]
                    u1, v1 = u0 + uw - 0.001, v0 + uh - 0.001
                    uvs = [(u0, v1), (u1, v1), (u1, v0), (u0, v0)]
                else:
                    uvs = [(0, 0)] * 4
                for tri in ((0, 1, 2), (0, 2, 3)):
                    p0, p1, p2 = scr[tri[0]], scr[tri[1]], scr[tri[2]]
                    t0, t1, t2 = uvs[tri[0]], uvs[tri[1]], uvs[tri[2]]
                    x0 = max(0, int(math.floor(min(p0[0], p1[0], p2[0]))))
                    x1 = min(w - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
                    y0 = max(0, int(math.floor(min(p0[1], p1[1], p2[1]))))
                    y1 = min(h - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
                    if x0 > x1 or y0 > y1: continue
                    area = (p1[0] - p0[0]) * (p2[1] - p0[1]) - (p2[0] - p0[0]) * (p1[1] - p0[1])
                    if abs(area) < 1e-4: continue
                    gx, gy = np.meshgrid(np.arange(x0, x1 + 1, dtype=np.float32) + 0.5,
                                         np.arange(y0, y1 + 1, dtype=np.float32) + 0.5)
                    w0 = ((p1[0] - gx) * (p2[1] - gy) - (p2[0] - gx) * (p1[1] - gy)) / area
                    w1 = ((p2[0] - gx) * (p0[1] - gy) - (p0[0] - gx) * (p2[1] - gy)) / area
                    w2 = 1.0 - w0 - w1
                    ins = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                    if not np.any(ins): continue
                    z = w0 * p0[2] + w1 * p1[2] + w2 * p2[2]
                    sub_z = zbuf[y0:y1 + 1, x0:x1 + 1]
                    cand = ins & (z > sub_z)
                    if not np.any(cand): continue
                    if flat_rgb is not None:
                        cy_i, cx_i = np.where(cand)
                        sub_z[cy_i, cx_i] = z[cy_i, cx_i]
                        fb[y0 + cy_i, x0 + cx_i] = np.clip(np.array(flat_rgb, dtype=np.float32) * shade, 0, 255)
                    else:
                        u = np.clip(np.floor(w0[cand] * t0[0] + w1[cand] * t1[0] + w2[cand] * t2[0]).astype(np.int32), 0, TEX_W - 1)
                        v = np.clip(np.floor(w0[cand] * t0[1] + w1[cand] * t1[1] + w2[cand] * t2[1]).astype(np.int32), 0, TEX_H - 1)
                        al = diff_img[v, u, 3]
                        vis = al >= 35
                        if not np.any(vis): continue
                        cy_all, cx_all = np.where(cand)
                        cy_i, cx_i = cy_all[vis], cx_all[vis]
                        u_v, v_v = u[vis], v[vis]
                        af = al[vis].astype(np.float32) / 255.0
                        lit = diff_img[v_v, u_v, :3].astype(np.float32) * shade
                        ga = glow_img[v_v, u_v, 3:4].astype(np.float32) / 255.0
                        g_rgb = glow_img[v_v, u_v, :3].astype(np.float32)
                        lit = np.clip(lit * (1.0 - ga * 0.45) + g_rgb * ga * 1.05, 0, 255)
                        if not is_tp:
                            sub_z[cy_i, cx_i] = z[cand][vis]
                            fb[y0 + cy_i, x0 + cx_i] = lit
                        else:
                            sub_z[cy_i, cx_i] = np.where(af > 0.90, z[cand][vis], sub_z[cy_i, cx_i])
                            bg_c = fb[y0 + cy_i, x0 + cx_i]
                            fb[y0 + cy_i, x0 + cx_i] = lit * af[:, None] + bg_c * (1.0 - af[:, None])

        draw_pass(opaque_f, False)
        draw_pass(trans_f, True)
        return Image.fromarray(np.clip(fb, 0, 255).astype(np.uint8), "RGB")

    def cam_mat(yw, pt):
        y, p = math.radians(yw), math.radians(pt)
        cy, sy = math.cos(y), math.sin(y); cp, sp = math.cos(p), math.sin(p)
        return np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])

    pw, ph = 480, 480
    sheet = Image.new("RGB", (pw * 3, ph * 2), (22, 20, 28))
    dr = ImageDraw.Draw(sheet)
    panels = [
        (180,  4, 11.4, [0.0, 16.5, -0.2], "1. FRONT: CENTER KNOT + WIDE INVERTED-V EXPOSING BOTH THIGHS"),
        (140,  8, 11.4, [0.0, 16.5, -0.2], "2. 3/4 RIGHT: DBS BROLY OPEN FRONT + LONG FLARED HIP WRAP"),
        ( 90,  4, 11.4, [0.0, 16.5, +1.0], "3. SIDE PROFILE: FREE-FLOWING A-LINE CAPE SEPARATED FROM WRAP"),
        (  0,  6, 11.4, [0.0, 16.5, +0.8], "4. BACK: FULL-SHOULDER MANTLE + FREE FLOWING A-LINE CAPE"),
        (158,  8, 15.8, [0.0, 10.6, -0.5], "5. CLOSE-UP BROLY KNOT + OPEN INVERTED-V + EXPOSED KNEES"),
        ( 65,  6, 14.5, [0.0, 12.2, +1.4], "6. REAR-SIDE CLOSE-UP: CAPE Z-GAP OUTSIDE BROLY HIP WRAP"),
    ]
    for idx, (yw, pt, sc, ctr, title) in enumerate(panels):
        im = raster(cam_mat(yw, pt), pw, ph, sc, np.array(ctr, dtype=np.float64))
        px, py = (idx % 3) * pw, (idx // 3) * ph
        sheet.paste(im, (px, py))
        dr.text((px + 10, py + 8), title, fill=(255, 245, 184))

    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    out_p = PREVIEW_DIR / "cerberus_hellhound_warden_v6_pixelart_preview.png"
    sheet.save(out_p)
    print(f"PREVIEW_OK: {out_p}")


if __name__ == "__main__":
    # GEO + ANIM ONLY: TUYỆT ĐỐI KHÔNG chỉnh sửa hay ghi đè bất kỳ file .png nào!
    geo_data, cubes = build_cerberus_armor_geo()
    build_cerberus_armor_animations()
    diff_img = np.array(Image.open(ASSETS / "textures" / "armor" / "cerberus_armor.png").convert("RGBA"), dtype=np.uint8)
    glow_img = np.array(Image.open(ASSETS / "textures" / "armor" / "cerberus_armor_glowmask.png").convert("RGBA"), dtype=np.uint8)
    render_cerberus_previews(geo_data, diff_img, glow_img)
    print(f"ALL_DONE: Cerberus Armor v8 DBS Broly Waist Wrap + Flowing A-Line Cape (GEO+ANIM ONLY, {cubes} cubes, PNG untouched)")

"""
Generator Bộ Giáp **Spirit Hydra Armor v14 — Abyssal Sovereign (Thủy Vương Uy Nghi)**
cho Minecraft 1.21.1 Fabric + GeckoLib 4.8.3 (`abyssalrpg`).

Dựng mới hoàn toàn từ đầu (KHÔNG tái sử dụng khung tối/vuông vức hay texture đen kịt của v12/v13)
để đạt độ nổi bật, tương phản màu sắc và khí chất Boss Endgame ngang hàng `nightmare_knight_armor`
và `cinder_dragon_armor` nhưng khác biệt 100% (KHÔNG cánh dơi, KHÔNG xương sườn ngực):

  1. **Bảng màu 4 chất liệu tương phản mạnh (Xóa sạch tình trạng 95% đen kịt):**
     - **50% Vảy Hắc Diện (`#141C2B` -> `#24344D`):** Lớp giáp cứng chính sắc cạnh ở thân, vai, tay, chân & mũ.
     - **30% Xanh Ngọc Biển Sâu Rõ Sắc (`#126685` -> `#24B4D6`):** Phủ thành MẢNG LỚN NỔI BẬT cho Áo Choàng
       Thủy Vương xẻ đôi sau lưng, dải tà rủ giữa hông dài quá đầu gối, Cổ Áo Vây Cao bán trong suốt,
       mang thái dương gọn & khe xếp lớp vai.
     - **12% Xương Ngà Trắng Xanh (`#C2DBE8` -> `#EAF6FC`):** Cặp sừng rồng dài uốn cong mượt, bộ ngàm xương
       chữ V ôm tinh thể ngực, gờ nổi trên 2 lá vai, gai ngà dọc sống đuôi & 3 vuốt rồng mũi ủng!
     - **8% `_glowmask.png` (`#66F7FF` -> `#FFFFFF` có gradient bleed):** Tập trung phát sáng rực tại
       Viên Tinh Thể Linh Hồn cỡ lớn giữa ngực, mắt mũ, 1 khe sáng dọc trên bao tay & ống chân,
       sống gáy mũ và mắt/miệng/chóp sừng đầu đuôi Hydra!

  2. **Cấu trúc hình khối `.geo.json` mới uy nghi, sắc cạnh (33 xương):**
     - **Mũ & Sừng Rồng Uốn Cong:** 4 khúc sừng rồng dài uốn cong mượt về sau (gốc đen -> thân ngà `#C2DBE8 -> #EAF6FC`
       -> chóp băng phát sáng), mũi mũ chữ V sắc, mắt giáp sáng & cặp mang nhỏ vuốt gọn sau thái dương.
     - **Silhouette Lưng Quyền Lực:** Áo Choàng Thủy Vương 3 đoạn (`cape_upper -> cape_mid -> cape_lower`)
       chuyển sắc `#126685 -> #24B4D6` xẻ đôi rách gấu thủy triều + Cổ Áo Vây Cao (`hydra_collar_r/l`) dựng chéo
       sau vai bằng nan đen căng màng xanh ngọc bán trong suốt (0 cánh dơi, 0 quạt tròn che mũ!).
     - **Ngực & Thân Dưới:** 1 Viên Tinh Thể Linh Hồn đa diện cỡ lớn (`hydra_soul_core`, tỷ lệ ngang lõi tim Nightmare!)
       ôm bởi ngàm xương ngà chữ V; 1 dải tà rủ giữa hông màu xanh biển dài quá đầu gối (`hydra_tabard_front`)
       + 2 tấm tà hông mỏng vát chéo.
     - **Vai 2 Lá Vát Nhọn + Tay/Chân Khe Dọc + Đuôi Đầu Hydra Gai Ngà:** Giáp vai 2 lá vát nhọn chéo ra ngoài
       lộ khe xanh biển `#126685 -> #24B4D6` và gờ xương ngà; bao tay & ống chân gọn sắc có 1 khe sáng dọc mỗi bên;
       mũi ủng 3 vuốt ngà trắng xanh; giữ nguyên **Đuôi Đầu Spirit Hydra** uốn cao qua vai phải (thêm gai ngà) &
       toàn bộ code Java bắn kỹ năng từ miệng đầu đuôi!
"""
import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(r"c:\Users\Admin\Desktop\mod\mod-rpg")
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
PREVIEWS = ROOT / "tools" / "spirit_hydra_armor_previews"

TEX_W, TEX_H = 256, 256

# Layout UV 256x256 hoàn toàn mới (0 chồng lấn; mọi vùng bán trong suốt/cutout đều có padding >= 2px sạch 100%!)
REG = {
    # ==================== HÀNG 0 (Y = 0..17): VẬT LIỆU 4 CHẤT LIỆU TƯƠNG PHẢN MẠNH ====================
    "OBS_DARK":          (  0,   0, 12, 12),   # Vảy hắc diện sâu #141C2B
    "OBS_PLATE":         ( 12,   0, 14, 14),   # Vảy hắc diện đánh khối lồi mềm #141C2B -> #24344D
    "OBS_EDGE":          ( 26,   0, 12, 12),   # Cạnh vát sắc #24344D -> #364F72
    "SHADOW_JOINT":      ( 38,   0, 10, 10),   # Khe khớp tối sâu #0A0F18
    "SEA_FABRIC":        ( 48,   0, 16, 16),   # Mảng XANH NGỌC BIỂN SÂU RÕ SẮC #126685 -> #24B4D6 (lót vai, khe vai, đai!)
    "SEA_BRIGHT":        ( 64,   0, 14, 14),   # Xanh ngọc biển sáng nổi bật #1D94B8 -> #24B4D6
    "IVORY_BASE":        ( 78,   0, 14, 14),   # XƯƠNG NGÀ TRẮNG XANH #C2DBE8 -> #EAF6FC (ngàm chữ V, gờ vai, sừng, vuốt!)
    "IVORY_BRIGHT":      ( 92,   0, 12, 14),   # Xương ngà sáng đỉnh #D6ECF6 -> #EAF6FC
    "IVORY_HORN_ROOT":   (104,   0, 12, 14),   # Chuyển sắc gốc sừng: hắc diện #141C2B -> ngà #C2DBE8
    "IVORY_HORN_TIP":    (116,   0, 12, 14),   # Chóp sừng/vuốt: ngà #EAF6FC -> băng phát sáng #66F7FF -> #FFFFFF!
    "IVORY_CLAW":        (128,   0, 12, 14),   # 3 Vuốt rồng ngà trắng xanh mũi ủng (thân ngà nổi bật -> đầu băng sáng!)
    "CORE_CRYSTAL_OUT":  (140,   0, 14, 16),   # Vỏ ngoài Viên Tinh Thể Linh Hồn lớn (#126685 -> #24B4D6 -> #66F7FF)
    "CORE_CRYSTAL_MID":  (154,   0, 12, 16),   # Lớp trong Viên Tinh Thể rực sáng (#66F7FF -> #D8FFFF)
    "CORE_CRYSTAL_HOT":  (166,   0, 10, 14),   # Tâm trắng rực (#FFFFFF!)
    "HYDRA_EYE":         (176,   0, 10,  8),   # Mắt mũ phát sáng rực #66F7FF -> #FFFFFF
    "NAPE_SPINE_GLOW":   (196,   0, 10, 16),   # Sống gáy mũ & sống lưng phát sáng sắc nét
    "BOOT_SOLE":         (220,   0, 10, 10),   # Đế ủng tối #0D131E
    "EMPTY_TRANS":       (252,   0,  2,  2),

    # ==================== HÀNG 1 (Y = 18..58): MŨ + NGỰC TỎA LOANG + VAI 2 LÁ + TAY/CHÂN KHE DỌC ====================
    "HELM_DOME":         (  0,  18, 18, 18),   # Đỉnh mũ vảy hắc diện #141C2B -> #24344D
    "HELM_SIDE":         ( 18,  18, 16, 16),   # Thành bên mũ
    "HELM_BROW_V":       ( 34,  18, 18, 14),   # Mũi mũ chữ V sắc cạnh có viền mảnh ngà
    "HELM_CHEEK":        ( 52,  18, 12, 16),   # Tấm má gọn sắc ôm mặt
    "HELM_BACK_PLATE":   ( 64,  18, 22, 20),   # Mặt sau mũ vảy hắc diện sạch (chỉ 1 sống gáy sáng chính giữa!)
    "CHEST_CAVITY":      ( 86,  18, 24, 28),   # Nền giáp ngực vảy hắc diện có quầng loang sáng rộng quanh Tinh Thể lớn!
    "CHEST_BACK_PLATE":  (110,  18, 22, 26),   # Tấm lưng giáp hắc diện + mảng xanh biển
    "PAULDRON_BLADE_1":  (132,  18, 26, 20),   # Lá vai trên vát nhọn chéo + mép xanh biển sâu
    "PAULDRON_BLADE_2":  (158,  18, 26, 20),   # Lá vai dưới vát nhọn chéo sắc cạnh
    "WAIST_SASH_SEA":    (184,  18, 26, 12),   # Đai lưng xanh biển rõ sắc `#126685 -> #24B4D6` + viền hắc diện
    "HIP_TASSET_SLIM":   (210,  18, 18, 22),   # 2 tấm tà hông mỏng vát chéo (hắc diện + mảng xanh biển rõ sắc!)
    "ARM_SLEEVE":        (228,  18, 14, 26),   # Ống tay lót tối-xanh biển đồng nhất cho `GeoArmorElbowSync`

    # ==================== HÀNG 2 (Y = 60..104): BAO TAY & ỐNG CHÂN CÓ 1 KHE SÁNG DỌC + ĐÙI + GỐI + ỦNG ====================
    "VAMBRACE_SLIT":     (  0,  60, 18, 24),   # Bao tay gọn sắc có ĐÚNG 1 KHE SÁNG DỌC sắc nét (`#66F7FF -> #FFFFFF`)!
    "VAMBRACE_SIDE":     ( 18,  60, 16, 22),   # Mặt phụ bao tay hắc diện sạch
    "BICEP_SCALE":       ( 34,  60, 16, 20),   # Bắp tay vảy hắc diện gọn sạch
    "THIGH_SCALE":       ( 50,  60, 16, 24),   # Đùi vảy hắc diện sạch
    "THIGH_INNER_SEA":   ( 66,  60, 14, 24),   # Mặt trong đùi xanh biển sâu `#126685`
    "KNEE_SHIELD":       ( 80,  60, 16, 20),   # Giáp gối vát nhọn gọn sắc + điểm vát ngà
    "GREAVE_SLIT":       ( 96,  60, 18, 24),   # Ống chân gọn sắc có ĐÚNG 1 KHE SÁNG DỌC sắc nét (`#66F7FF -> #FFFFFF`)!
    "GREAVE_SIDE":       (114,  60, 16, 22),   # Mặt bên ống chân & ủng hắc diện sạch
    "ABDOMEN_CHEVRON":   (136,  60, 28, 28),   # Lá giáp bụng vát chữ V vảy bazan + mép xanh biển `#145C82` + khe năng lượng mảnh giữa bụng!
    "ABDOMEN_WING":      (166,  60, 22, 16),   # Cánh lá giáp bụng & eo vát chữ V vảy bazan + mép vát xanh biển thẫm `#145C82`

    # ==================== HÀNG 3 (Y = 108..162): MÀNG BÁN TRONG SUỐT (CỔ ÁO VÂY CAO & MANG MŨ GỌN) — PADDING >= 2px! ====================
    "COLLAR_FIN_L":      (  4, 110, 34, 44),   # Cổ Áo Vây Cao (Regal Fin-Collar) bán trong suốt xanh ngọc biển sâu -> sáng!
    "COLLAR_FIN_R":      ( 44, 110, 34, 44),
    "HELM_GILL_L":       ( 84, 110, 20, 34),   # Cặp mang nhỏ vuốt gọn sau thái dương mũ
    "HELM_GILL_R":       (110, 110, 20, 34),

    # ==================== HÀNG 4 (Y = 166..252): ÁO CHOÀNG THỦY VƯƠNG XẺ ĐÔI 3 ĐOẠN + VẠT TRƯỚC CHÂN 2 ĐỐT GỌN NHẸ (PADDING >= 2px!) ====================
    "CAPE_UPPER":        (  4, 168, 48, 36),   # Đoạn trên Áo Choàng Thủy Vương (#126685 xanh biển sâu + viền ngà vai!)
    "CAPE_MID":          ( 58, 168, 56, 36),   # Đoạn giữa Áo Choàng Thủy Vương (#126685 -> #1E9AC0 bắt đầu xẻ chữ V!)
    "CAPE_LOWER":        (120, 168, 66, 46),   # Đoạn dưới Áo Choàng XẺ ĐÔI ĐUÔI ÉN RÁCH THỦY TRIỀU (#1E9AC0 -> #24B4D6 -> phát sáng dịu!)
    "TABARD_FRONT_UP":   (194, 168, 24, 30),   # Đoạn trên vạt trước chân gọn nhẹ (vảy bụng chia đốt boss!)
    "TABARD_FRONT_LOW":  (224, 168, 24, 34),   # Đoạn dưới vạt trước chân khớp gập động (thuôn nhọn gọn ngang gối!)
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
        if y0 < 108:
            continue
        for y in range(max(0, y0 - 2), min(TEX_H, y0 + h + 2)):
            for x in range(max(0, x0 - 2), min(TEX_W, x0 + w + 2)):
                if x0 <= x < x0 + w and y0 <= y < y0 + h:
                    continue
                assert (x, y) not in occupied, f"Cutout padding violated near {k} at ({x},{y}) by {occupied[(x,y)]}"


def bedrock_rot_matrix(rot_deg):
    rx, ry, rz = [math.radians(v) for v in rot_deg]
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, sx], [0, -sx, cx]], dtype=np.float64)
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    Rz = np.array([[cz, sz, 0], [-sz, cz, 0], [0, 0, 1]], dtype=np.float64)
    return Rz @ Ry @ Rx


def rot_deg_from_basis(ex, ey):
    ex = ex / max(1e-6, float(np.linalg.norm(ex)))
    ey = ey - np.dot(ey, ex) * ex
    ey = ey / max(1e-6, float(np.linalg.norm(ey)))
    ez = np.cross(ex, ey)
    ez = ez / max(1e-6, float(np.linalg.norm(ez)))
    M = np.column_stack([ex, ey, ez])
    if np.linalg.det(M) < 0:
        ez = -ez
        M = np.column_stack([ex, ey, ez])
    ry_rad = math.asin(max(-1.0, min(1.0, -M[2, 0])))
    if abs(math.cos(ry_rad)) > 1e-4:
        rx_rad = -math.atan2(M[2, 1], M[2, 2])
        rz_rad = -math.atan2(M[1, 0], M[0, 0])
    else:
        rx_rad = 0.0
        rz_rad = -math.atan2(-M[0, 1], M[1, 1])
    rot_deg = [math.degrees(rx_rad), math.degrees(ry_rad), math.degrees(rz_rad)]
    R_chk = bedrock_rot_matrix(rot_deg)
    assert np.linalg.norm(R_chk[:, 0] - ex) < 1e-3 and np.linalg.norm(R_chk[:, 1] - ey) < 1e-3
    return rot_deg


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


def make_segment_cube(p1, p2, w: float, h: float, mat: str, pad: float = 0.0, face_mats=None) -> dict:
    a = np.array(p1, dtype=np.float64)
    b = np.array(p2, dtype=np.float64)
    d = b - a
    L = float(np.linalg.norm(d))
    assert L > 1e-4
    u = d / L
    horiz = math.hypot(u[0], u[2])
    ry_rad = math.atan2(u[0], u[2]) if horiz > 1e-6 else 0.0
    rx_rad = math.asin(max(-1.0, min(1.0, u[1])))
    rot_deg = [math.degrees(rx_rad), math.degrees(ry_rad), 0.0]
    R = bedrock_rot_matrix(rot_deg)
    assert np.linalg.norm(R[:, 2] - u) < 1e-3, f"Basis mismatch: {R[:, 2]} vs {u}"
    mid = (a + b) * 0.5
    return make_centered_cube(tuple(mid), (w, h, L + pad), mat, rot=rot_deg, face_mats=face_mats)


def make_fin_plane(center, w: float, h: float, front_mat: str, back_mat: str, rot, thickness: float = 0.08) -> dict:
    uvs = uv_box("EMPTY_TRANS", {"north": front_mat, "south": back_mat})
    cx, cy, cz = [float(v) for v in center]
    return {
        "origin": [round(cx - w * 0.5, 3), round(cy - h * 0.5, 3), round(cz - thickness * 0.5, 3)],
        "size": [round(w, 3), round(h, 3), thickness],
        "pivot": [round(cx, 3), round(cy, 3), round(cz, 3)],
        "rotation": [round(float(v), 2) for v in rot],
        "uv": uvs,
    }


def make_sleeve_segment(cx: float, y0: float, y1: float, width: float, frac0: float, frac1: float) -> dict:
    ox, oy, ow, oh = REG["ARM_SLEEVE"]
    ov0 = oy + frac0 * oh
    ovh = max(0.5, (frac1 - frac0) * oh)
    s_uv = {"uv": [round(ox, 3), round(ov0, 3)], "uv_size": [ow, round(ovh, 3)]}
    return {
        "origin": [round(cx - width * 0.5, 3), round(y0, 3), round(-width * 0.5, 3)],
        "size": [round(width, 3), round(y1 - y0, 3), round(width, 3)],
        "uv": {
            "north": s_uv, "south": s_uv, "east": s_uv, "west": s_uv,
            "up": uv_rect("SHADOW_JOINT"), "down": uv_rect("SHADOW_JOINT"),
        },
    }


# ==================== CỔ ÁO VÂY CAO HOÀNG GIA (`REGAL FIN-COLLAR` — NAN XƯƠNG ĐEN + MÀNG XANH NGỌC BÁN TRONG SUỐT!) ====================
# Dựng chéo sau 2 vai (`y=21.8 -> 30.2`, `|x|=2.6 -> 10.2`), TÁCH SẠCH KHỎI MŨ & 0 CÁNH DƠI!
COLLAR_RAYS = [
    (+52.0,  8.6, 0.34),
    (+26.0, 10.2, 0.38),
    (  0.0,  9.6, 0.36),
    (-26.0,  7.6, 0.30),
]


def collar_basis(s: float):
    u_out = np.array([s * 0.72, 0.44, 0.538], dtype=np.float64)
    u_out /= np.linalg.norm(u_out)
    ref_up = np.array([s * -0.14, 0.94, -0.31], dtype=np.float64)
    u_up = ref_up - np.dot(ref_up, u_out) * u_out
    u_up /= np.linalg.norm(u_up)
    return u_out, u_up


def collar_ray_radius(ang_deg: float) -> float:
    if ang_deg < COLLAR_RAYS[-1][0] - 2.0 or ang_deg > COLLAR_RAYS[0][0] + 2.0:
        return 0.0
    for i in range(len(COLLAR_RAYS) - 1):
        a0, r0, _ = COLLAR_RAYS[i]
        a1, r1, _ = COLLAR_RAYS[i + 1]
        if a1 <= ang_deg <= a0:
            t = (a0 - ang_deg) / max(1e-5, a0 - a1)
            return (r0 + (r1 - r0) * t) * (1.0 - 0.14 * math.sin(t * math.pi))
    return 0.0


def build_spirit_hydra_armor_geo():
    """
    Hệ tọa độ Bedrock/GeckoLib 1.12.0:
      - Y=0: đế giày | Y=12: hông | Y=18: khuỷu tay | Y=22: vai | Y=24: cổ | Y=32: đỉnh đầu
      - -Z = TRƯỚC | +Z = SAU | -X = PHẢI người chơi | +X = TRÁI người chơi
      - QUY ƯỚC MẶT UV CHUẨN GECKOLIB (`BakedModelFactory.VertexSet`):
        * Phải (`s < 0`, `-X`): outer_f = `"east"`, inner_f = `"west"`!
        * Trái (`s > 0`, `+X`): outer_f = `"west"`, inner_f = `"east"`!
    """
    # ==================== 1. MŨ CHIẾN VƯƠNG TRUNG CỔ — ABYSSAL BARBUTE HELM (XÓA MẮT TRÁN, XÓA MŨI TRẮNG, SỪNG CONG THẤP RA SAU!) ====================
    head_cubes = [
        # Vòm mũ hiệp sĩ Barbute hắc diện vuốt thuôn lên đỉnh (xóa khối hộp vuông trên đầu!)
        make_cube(
            [-4.56, 31.92, -4.68], [9.12, 1.08, 9.42], "OBS_DARK",
            face_mats={"up": "HELM_DOME", "north": "OBS_PLATE", "south": "OBS_DARK", "east": "HELM_SIDE", "west": "HELM_SIDE"}
        ),
        make_centered_cube(
            [0.0, 33.15, +0.06], [5.85, 0.96, 8.65], "OBS_PLATE",
            face_mats={"up": "HELM_DOME", "north": "OBS_PLATE", "south": "OBS_DARK", "east": "OBS_PLATE", "west": "OBS_PLATE"}
        ),
        make_centered_cube(
            [0.0, 33.78, +0.10], [3.10, 0.64, 7.85], "OBS_PLATE",
            face_mats={"up": "OBS_EDGE", "north": "OBS_EDGE", "south": "OBS_DARK", "east": "OBS_PLATE", "west": "OBS_PLATE"}
        ),
        # SỐNG ĐỈNH MŨ BARBUTE CHẠY DỌC GIỮA ĐẦU (sắc cạnh, cao gọn từ sống trán vồng qua đỉnh đầu xuống gáy!)
        make_centered_cube(
            [0.0, 34.18, -0.10], [1.08, 1.05, 9.55], "OBS_EDGE", rot=[+3.0, 0.0, 0.0],
            face_mats={"up": "OBS_EDGE", "north": "OBS_EDGE", "south": "OBS_PLATE", "east": "OBS_PLATE", "west": "OBS_PLATE"}
        ),
        make_centered_cube(
            [0.0, 32.92, -4.74], [1.16, 2.25, 0.82], "OBS_EDGE", rot=[+12.0, 0.0, 0.0],
            face_mats={"north": "OBS_EDGE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_PLATE", "west": "OBS_PLATE"}
        ),
        # Vành trán Barbute vát cung sắc cạnh nằm gọn trên trán (`Y = 30.8..32.1`, lộ hoàn toàn đôi mắt nhân vật!)
        make_cube([-4.56, 30.85, -4.80], [9.12, 1.25, 0.54], "OBS_PLATE",
                  face_mats={"north": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_EDGE", "west": "OBS_EDGE"}),
        make_centered_cube([0.0, 30.65, -5.00], [1.75, 1.18, 0.52], "OBS_PLATE", rot=[+10.0, 0.0, 0.0],
                           face_mats={"north": "OBS_EDGE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_PLATE", "west": "OBS_PLATE"}),

        # Mặt sau mũ hiệp sĩ vát thuôn sạch + 1 sống gáy phát sáng mảnh thanh lịch
        make_cube(
            [-4.56, 23.95, +4.02], [9.12, 8.15, 0.78], "OBS_DARK",
            face_mats={"south": "HELM_BACK_PLATE", "up": "OBS_DARK", "down": "SHADOW_JOINT", "east": "HELM_SIDE", "west": "HELM_SIDE"}
        ),
        make_centered_cube([0.0, 28.55, +4.92], [0.88, 8.35, 0.68], "OBS_PLATE",
                           face_mats={"south": "NAPE_SPINE_GLOW", "east": "OBS_EDGE", "west": "OBS_EDGE", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}),
        make_centered_cube([0.0, 24.45, +4.76], [8.75, 1.45, 0.76], "OBS_PLATE", rot=[+14.0, 0.0, 0.0],
                           face_mats={"south": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_EDGE", "west": "OBS_EDGE"}),

        # Hai thành bên mũ Barbute kín gọn
        make_cube([-4.56, 28.45, -4.68], [0.76, 3.65, 9.42], "OBS_DARK", face_mats={"east": "HELM_SIDE", "north": "OBS_PLATE", "down": "SHADOW_JOINT"}),
        make_cube([-4.56, 24.02, -2.55], [0.76, 4.50, 7.35], "OBS_DARK", face_mats={"east": "HELM_SIDE", "north": "OBS_PLATE", "down": "SHADOW_JOINT"}),
        make_cube([+3.80, 28.45, -4.68], [0.76, 3.65, 9.42], "OBS_DARK", face_mats={"west": "HELM_SIDE", "north": "OBS_PLATE", "down": "SHADOW_JOINT"}),
        make_cube([+3.80, 24.02, -2.55], [0.76, 4.50, 7.35], "OBS_DARK", face_mats={"west": "HELM_SIDE", "north": "OBS_PLATE", "down": "SHADOW_JOINT"}),
    ]

    for s in (-1.0, 1.0):
        outer_f = "east" if s < 0 else "west"
        inner_f = "west" if s < 0 else "east"
        # Mày mũ vát chéo sắc nét nối sống đỉnh mũ sang 2 thái dương (KHÔNG gắn mắt sáng, cao gọn trên mắt người chơi!)
        head_cubes.append(make_centered_cube(
            [s * 2.48, 30.88, -4.92], [4.35, 0.96, 0.52], "OBS_PLATE",
            rot=[+5.0, s * -12.0, s * -9.0],
            face_mats={"north": "OBS_PLATE", "down": "SHADOW_JOINT", "up": "OBS_EDGE", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
        ))
        # 2 TẤM GIÁP MÁ MỎNG DỊCH RA NGOÀI HAI BÊN (`X ±1.2u` -> `±4.22 / ±4.02`) VÁT ÔM SÁT VIỀN NGOÀI XƯƠNG QUAI HÀM -> LỘ 100% MẶT & ĐÔI MẮT!
        head_cubes.append(make_centered_cube(
            [s * 4.24, 28.15, -2.95], [0.54, 3.35, 2.35], "HELM_CHEEK",
            rot=[+4.0, s * +10.0, s * +5.0],
            face_mats={"north": "OBS_EDGE", outer_f: "HELM_CHEEK", inner_f: "SHADOW_JOINT", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 4.02, 25.55, -3.55], [0.50, 2.85, 2.05], "HELM_CHEEK",
            rot=[+6.0, s * +18.0, s * +8.0],
            face_mats={"north": "HELM_CHEEK", outer_f: "OBS_PLATE", inner_f: "SHADOW_JOINT", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}
        ))
        head_cubes.append(make_centered_cube(
            [s * 3.72, 24.42, -4.15], [0.68, 1.05, 0.95], "OBS_PLATE",
            rot=[+4.0, s * +24.0, s * +10.0],
            face_mats={"north": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
        ))

        # --- CẶP SỪNG NGÀ TRẮNG NÂNG CAO & MỞ RỘNG GÓC VƯƠN (`Pitch: -20°`, `Yaw: ±28°`, `Roll: ±18°`) ---
        # Vươn cao qua đỉnh mũ Barbute (`Y = 34.2 -> 38.25`) nhưng vẫn uốn cong mượt ra phía sau tạo khung đầu Chiến Vương uy nghi chính diện!
        h_pts = [
            (s * 3.85, 31.85, -1.75),
            (s * 5.25, 33.95, +0.05),
            (s * 6.42, 36.15, +2.35),
            (s * 6.72, 37.65, +4.95),
            (s * 6.08, 38.25, +7.25),
        ]
        h_specs = [
            (1.36, 1.36, "IVORY_HORN_ROOT", 0.46),
            (1.12, 1.12, "IVORY_BASE",      0.40),
            (0.86, 0.86, "IVORY_BASE",      0.34),
            (0.54, 0.54, "IVORY_HORN_TIP",  0.22),
        ]
        for idx, (hw, hh, mat, pad) in enumerate(h_specs):
            head_cubes.append(make_segment_cube(h_pts[idx], h_pts[idx + 1], hw, hh, mat, pad=pad))

    # Cặp mang nhỏ vuốt gọn phía sau gáy mũ (`hydra_crest_r/l` — lùi gọn thấp hơn cặp sừng cong để 0 chồng chéo!)
    def build_sleek_temple_gill(s: float):
        piv = np.array([s * 4.35, 27.65, +0.45], dtype=np.float64)
        u_out = np.array([s * 0.40, 0.14, 0.905], dtype=np.float64); u_out /= np.linalg.norm(u_out)
        up0 = np.array([0.0, 1.0, 0.0], dtype=np.float64)
        u_up = up0 - np.dot(up0, u_out) * u_out; u_up /= np.linalg.norm(u_up)
        rot_deg = rot_deg_from_basis(u_out if s > 0 else -u_out, u_up)
        f_tag, b_tag = ("R", "L") if s < 0 else ("L", "R")
        cc = []
        for ang_d, rlen in ((+28.0, 2.65), (+6.0, 3.15), (-18.0, 2.85), (-38.0, 2.15)):
            rad = math.radians(ang_d)
            d_r = u_out * math.cos(rad) + u_up * math.sin(rad); d_r /= np.linalg.norm(d_r)
            cc.append(make_segment_cube(tuple(piv + d_r * 0.08), tuple(piv + d_r * (rlen * 0.55)), 0.24, 0.22, "OBS_PLATE", pad=0.08))
            cc.append(make_segment_cube(tuple(piv + d_r * (rlen * 0.55)), tuple(piv + d_r * rlen), 0.15, 0.15, "OBS_DARK",  pad=0.05))
        cc.append(make_fin_plane(tuple(piv + u_out * 1.55 + u_up * 0.02), 3.10, 4.25, f"HELM_GILL_{f_tag}", f"HELM_GILL_{b_tag}", rot=rot_deg, thickness=0.05))
        return cc

    hydra_crest_r = build_sleek_temple_gill(-1.0)
    hydra_crest_l = build_sleek_temple_gill(+1.0)

    # ==================== 2. NGỰC TẤM RÈN CHỮ V GỌN SẮC + THẮT EO TAM GIÁC NGƯỢC (V-TAPER) & TẦNG GIÁP EO (`FAULDS`) ====================
    body_cubes = [
        # Khung thân 2 tầng dáng V-Taper (ngực trên rộng vừa -> eo thóp gọn sát thân vanilla 8.50x4.50, 0 Z-fighting!)
        make_centered_cube(
            [0.0, 20.65, 0.0], [8.88, 6.42, 4.78], "OBS_DARK",
            face_mats={"north": "CHEST_CAVITY", "south": "CHEST_BACK_PLATE", "east": "OBS_DARK", "west": "OBS_DARK", "up": "OBS_DARK", "down": "SHADOW_JOINT"}
        ),
        make_centered_cube(
            [0.0, 14.80, 0.0], [8.56, 5.72, 4.58], "OBS_DARK",
            face_mats={"north": "OBS_DARK", "south": "CHEST_BACK_PLATE", "east": "OBS_DARK", "west": "OBS_DARK", "up": "OBS_DARK", "down": "SHADOW_JOINT"}
        ),
        # Cổ giáp gọn thấp & kéo sát thân hơn để phần cổ và cằm thoáng rõ nét
        make_centered_cube([0.0, 23.16, -2.56], [6.65, 1.22, 0.64], "OBS_PLATE", rot=[-12.0, 0.0, 0.0],
                           face_mats={"north": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}),
        make_centered_cube([0.0, 23.92, +2.34], [7.65, 1.48, 0.92], "OBS_PLATE", rot=[+14.0, 0.0, 0.0],
                           face_mats={"south": "OBS_PLATE", "up": "OBS_EDGE", "north": "SEA_FABRIC"}),
        make_centered_cube([-3.72, 23.84, -0.06], [1.15, 1.22, 4.76], "OBS_PLATE", rot=[0.0, 0.0, +14.0],
                           face_mats={"up": "OBS_EDGE", "east": "OBS_PLATE", "west": "SEA_FABRIC"}),
        make_centered_cube([+3.72, 23.84, -0.06], [1.15, 1.22, 4.76], "OBS_PLATE", rot=[0.0, 0.0, -14.0],
                           face_mats={"up": "OBS_EDGE", "west": "OBS_PLATE", "east": "SEA_FABRIC"}),

        # --- 3 TẦNG LÁ GIÁP BỤNG XẾP CHỒNG VÁT CHỮ V ÉP MỎNG SÁT THÂN (`size Z = 0.34..0.40`, THÓT EO V-TAPER RÕ RỆT!) ---
        # Tầng 1 (chấn thủy ngay dưới chóp V lõi tinh thể ngực, Y ~ 16.5)
        make_centered_cube([0.0, 16.50, -2.54], [2.35, 1.44, 0.40], "ABDOMEN_CHEVRON", rot=[+5.0, 0.0, 0.0],
                           face_mats={"north": "ABDOMEN_CHEVRON", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_DARK", "west": "OBS_DARK"}),
        # Tầng 2 (giữa bụng ép sát & mỏng gọn, Y ~ 15.14)
        make_centered_cube([0.0, 15.14, -2.52], [2.35, 1.46, 0.38], "ABDOMEN_CHEVRON", rot=[+3.0, 0.0, 0.0],
                           face_mats={"north": "ABDOMEN_CHEVRON", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_DARK", "west": "OBS_DARK"}),
        # Tầng 3 (bụng dưới thót gọn nối xuống tầng giáp eo chữ V, Y ~ 13.78)
        make_centered_cube([0.0, 13.78, -2.48], [2.30, 1.46, 0.36], "ABDOMEN_CHEVRON", rot=[+1.5, 0.0, 0.0],
                           face_mats={"north": "ABDOMEN_CHEVRON", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_DARK", "west": "OBS_DARK"}),
        # Mũi V trung tâm tầng giáp eo (`Y = 12.48 -> 11.68`, ép mỏng sát thân, 0 bụng phệ!)
        make_centered_cube([0.0, 12.48, -2.48], [2.18, 1.42, 0.36], "ABDOMEN_CHEVRON", rot=[-3.0, 0.0, 0.0],
                           face_mats={"north": "ABDOMEN_CHEVRON", "up": "OBS_EDGE", "down": "SHADOW_JOINT", "east": "OBS_EDGE", "west": "OBS_EDGE"}),
        make_centered_cube([0.0, 11.68, -2.48], [1.48, 0.78, 0.34], "OBS_EDGE", rot=[-6.0, 0.0, 0.0],
                           face_mats={"north": "OBS_EDGE", "up": "OBS_PLATE", "down": "SHADOW_JOINT"}),
        # Lưng giáp eo xếp lớp ép mỏng gọn sát lưng (giữ liên kết sạch với gốc đuôi `tail_1`)
        make_centered_cube([0.0, 13.55, +2.55], [8.68, 1.42, 0.46], "OBS_PLATE", rot=[+5.0, 0.0, 0.0],
                           face_mats={"south": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}),
        make_centered_cube([0.0, 12.16, +2.66], [8.88, 1.50, 0.48], "OBS_PLATE", rot=[+8.0, 0.0, 0.0],
                           face_mats={"south": "OBS_PLATE", "up": "OBS_EDGE", "down": "SEA_FABRIC"}),

        # Sống lưng phát sáng & chốt giữ áo choàng / cổ vây (giữ nguyên điểm neo `cape_upper` & `hydra_collar`)
        make_centered_cube([0.0, 21.85, +2.86], [7.25, 2.78, 0.64], "OBS_PLATE", rot=[+8.0, 0.0, 0.0],
                           face_mats={"south": "OBS_PLATE", "up": "OBS_EDGE", "down": "SEA_FABRIC"}),
        make_centered_cube([0.0, 18.10, +2.64], [0.88, 8.65, 0.42], "NAPE_SPINE_GLOW"),
    ]

    for s in (-1.0, 1.0):
        outer_f = "east" if s < 0 else "west"
        inner_f = "west" if s < 0 else "east"
        # 2 TẤM GIÁP ỨC GỌT MỎNG (`0.80u / 0.72u`), KÉO LÙI SÁT THÂN & HẠ NHẸ MÉP TRÊN CHO THOÁNG CỔ/CẰM!
        body_cubes.append(make_centered_cube(
            [s * 2.86, 20.16, -2.86], [3.52, 4.18, 0.80], "OBS_PLATE",
            rot=[-6.0, s * -15.0, s * +11.0],
            face_mats={"north": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
        ))
        body_cubes.append(make_centered_cube(
            [s * 2.66, 17.20, -2.74], [2.98, 2.68, 0.72], "OBS_PLATE",
            rot=[+5.0, s * -14.0, s * +15.0],
            face_mats={"north": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
        ))
        # Gờ vát giáp rèn tối chạy viền mép trong khe chữ V (ôm sát khung pha lê, không nhô dày!)
        body_cubes.append(make_segment_cube(
            (s * 0.54, 17.08, -3.10), (s * 1.76, 21.82, -3.26),
            0.32, 0.36, "OBS_EDGE", pad=0.12,
            face_mats={"north": "OBS_EDGE", inner_f: "OBS_DARK", outer_f: "OBS_PLATE"}
        ))

        # 3 TẦNG CÁNH LÁ GIÁP BỤNG & EO ÉP MỎNG (`0.38..0.46u`) & THU HẸP NGANG TẠO DÁNG THÓT EO V-TAPER!
        # Cánh bụng tầng 1
        body_cubes.append(make_centered_cube(
            [s * 2.12, 16.86, -2.52], [2.88, 1.20, 0.38], "ABDOMEN_WING",
            rot=[+4.0, s * -13.0, s * -17.0],
            face_mats={"north": "ABDOMEN_WING", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_DARK"}
        ))
        # Cánh bụng tầng 2
        body_cubes.append(make_centered_cube(
            [s * 2.34, 15.54, -2.52], [3.15, 1.24, 0.38], "ABDOMEN_WING",
            rot=[+3.0, s * -13.0, s * -17.0],
            face_mats={"north": "ABDOMEN_WING", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_DARK"}
        ))
        # Tầng eo 1 (thót eo gọn vào trong rõ rệt so với ngực trên!)
        body_cubes.append(make_centered_cube(
            [s * 2.55, 14.26, -2.48], [3.55, 1.40, 0.44], "ABDOMEN_WING",
            rot=[+2.0, s * -12.0, s * -16.0],
            face_mats={"north": "ABDOMEN_WING", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
        ))
        # Tầng eo 2 (xếp lớp ngoài ôm gọn xuống đầu tà giáp hông!)
        body_cubes.append(make_centered_cube(
            [s * 2.66, 12.96, -2.48], [3.75, 1.46, 0.46], "ABDOMEN_WING",
            rot=[-4.0, s * -13.0, s * -17.0],
            face_mats={"north": "ABDOMEN_WING", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
        ))
        # Tầng eo sườn ép sát thân (tạo khoảng hở thoáng tách biệt thân eo với cánh tay ở góc nhìn 3/4!)
        body_cubes.append(make_centered_cube(
            [s * 4.44, 13.65, -0.02], [0.44, 1.56, 4.82], "OBS_PLATE",
            rot=[0.0, 0.0, s * -6.0],
            face_mats={outer_f: "OBS_PLATE", inner_f: "SEA_FABRIC", "north": "OBS_EDGE", "south": "OBS_EDGE", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}
        ))
        body_cubes.append(make_centered_cube(
            [s * 4.56, 12.26, -0.02], [0.46, 1.56, 4.94], "OBS_PLATE",
            rot=[0.0, 0.0, s * -10.0],
            face_mats={outer_f: "OBS_PLATE", inner_f: "SEA_FABRIC", "north": "OBS_EDGE", "south": "OBS_EDGE", "up": "OBS_EDGE", "down": "SEA_FABRIC"}
        ))

    # ==================== 2a. LÕI TINH THỂ NGỰC CHỮ V LIỀN MẠCH KÉO SÁT CÙNG GIÁP ỨC (`OUT` -> `MID` -> `HOT` NHỎ!) ====================
    # Lùi sát theo ngực (`Z = -2.68..-2.94`), hoàn toàn tách khỏi mặt thân trước `-2.39`, giữ nguyên độ mở chữ V rực rỡ!
    core_y = 19.45
    core_z = -2.76
    soul_core_cubes = [
        # Tầng vỏ ngoài xanh biển sâu (`#0E5A7A`) ôm viền chữ V thuôn nhọn dần xuống chóp đáy
        make_centered_cube([0.0, 20.38, -2.68], [1.98, 2.22, 0.56], "CORE_CRYSTAL_OUT"),
        make_centered_cube([0.0, 19.24, -2.70], [1.52, 2.32, 0.54], "CORE_CRYSTAL_OUT"),
        make_centered_cube([0.0, 18.18, -2.72], [1.00, 1.00, 0.50], "CORE_CRYSTAL_OUT", rot=[0.0, 0.0, 45.0]),
        # Tầng thân pha lê xanh ngọc vát cạnh (`#2CE0FF`) liền mạch toàn chiều dài chữ V
        make_centered_cube([0.0, 20.26, -2.80], [1.48, 2.06, 0.52], "CORE_CRYSTAL_MID"),
        make_centered_cube([0.0, 18.92, -2.82], [1.10, 1.56, 0.50], "CORE_CRYSTAL_MID"),
        make_centered_cube([0.0, 18.25, -2.84], [0.74, 0.74, 0.46], "CORE_CRYSTAL_MID", rot=[0.0, 0.0, 45.0]),
        # Điểm tụ lõi trắng-xanh nhỏ gọn đúng tâm trên của viên pha lê (tạo chiều sâu đá quý, KHÔNG trắng bệt!)
        make_centered_cube([0.0, 19.88, -2.94], [0.78, 0.78, 0.40], "CORE_CRYSTAL_HOT", rot=[0.0, 0.0, 45.0]),
    ]

    # ==================== 2b. CỔ ÁO VÂY CAO HOÀNG GIA (`hydra_collar_r`, `hydra_collar_l`) ====================
    def build_regal_fin_collar(s: float):
        piv = np.array([s * 2.55, 22.15, +3.10], dtype=np.float64)
        u_out, u_up = collar_basis(s)
        rot_deg = rot_deg_from_basis(u_out if s > 0 else -u_out, u_up)
        f_tag, b_tag = ("R", "L") if s < 0 else ("L", "R")
        out = [
            make_centered_cube(tuple(piv), [1.15, 1.45, 0.90], "OBS_PLATE", rot=[+12.0, s * -16.0, 0.0]),
        ]
        for ang_d, rlen, rw in COLLAR_RAYS:
            rad = math.radians(ang_d)
            d_r = u_out * math.cos(rad) + u_up * math.sin(rad); d_r /= np.linalg.norm(d_r)
            p0 = piv + d_r * 0.12
            p1 = piv + d_r * (rlen * 0.56)
            p2 = piv + d_r * rlen
            out.append(make_segment_cube(tuple(p0), tuple(p1), rw, rw, "OBS_PLATE", pad=0.14))
            out.append(make_segment_cube(tuple(p1), tuple(p2), rw * 0.58, rw * 0.58, "OBS_DARK", pad=0.10))
            out.append(make_segment_cube(tuple(p2 - d_r * 0.25), tuple(p2 + d_r * 0.55), rw * 0.44, rw * 0.44, "IVORY_HORN_TIP", pad=0.06))
        mem_ctr = piv + u_out * 5.30 + u_up * 1.30
        out.append(make_fin_plane(tuple(mem_ctr), 10.60, 14.20, f"COLLAR_FIN_{f_tag}", f"COLLAR_FIN_{b_tag}", rot=rot_deg, thickness=0.06))
        return out

    collar_r_cubes = build_regal_fin_collar(-1.0)
    collar_l_cubes = build_regal_fin_collar(+1.0)

    # ==================== 2c. ÁO CHOÀNG THỦY VƯƠNG XẺ ĐÔI 3 ĐOẠN + DẢI VẢY GIỮA LUỒN GỌN TỪ DƯỚI TẦNG GIÁP EO RA! ====================
    cape_upper_cubes = [
        make_fin_plane([0.0, 18.65, +3.85], 9.40, 8.40, "CAPE_UPPER", "CAPE_UPPER", rot=[+13.0, 0.0, 0.0], thickness=0.18),
    ]
    cape_mid_cubes = [
        make_fin_plane([0.0, 11.25, +5.90], 13.00, 8.10, "CAPE_MID", "CAPE_MID", rot=[+18.0, 0.0, 0.0], thickness=0.18),
    ]
    cape_lower_cubes = [
        make_fin_plane([0.0, 4.15, +8.65], 16.80, 8.20, "CAPE_LOWER", "CAPE_LOWER", rot=[+24.0, 0.0, 0.0], thickness=0.18),
    ]
    # Dải vảy giữa luồn gọn sát ngay BÊN DƯỚI mũi V của tầng giáp eo mới (`Z = -2.44`, sau mũi V `Z = -2.68`, tránh chạm đùi `-2.25`!)
    tabard_front_cubes = [
        make_fin_plane([0.0, 9.95, -2.46], 2.32, 3.55, "TABARD_FRONT_UP", "TABARD_FRONT_UP", rot=[-3.5, 0.0, 0.0], thickness=0.12),
    ]
    tabard_lower_cubes = [
        make_fin_plane([0.0, 6.78, -2.70], 2.18, 3.25, "TABARD_FRONT_LOW", "TABARD_FRONT_LOW", rot=[-4.5, 0.0, 0.0], thickness=0.12),
    ]

    # ==================== 3. GIÁP VAI ÔM XUÔI (GIỮ NGUYÊN 100%) + LÀM THON BẮP TAY & CẲNG TAY (0 Z-FIGHTING!) ====================
    def build_hydra_arm_articulated(s: float):
        cx = s * 6.0
        outer_f = "east" if s < 0 else "west"
        inner_f = "west" if s < 0 else "east"

        y_bot, y_elbow, y_top = 12.25, 18.00, 24.10
        sy_total = y_top - y_bot
        frac_top = (y_top - y_elbow) / sy_total
        plug_y0, plug_y1 = 17.05, 18.95
        plug_f0 = (y_top - plug_y1) / sy_total
        plug_f1 = (y_top - plug_y0) / sy_total

        upper = [
            make_sleeve_segment(cx, y_elbow, y_top, 4.60, 0.0, frac_top),
            # Giáp bắp tay làm thon gọn sát tay vanilla (`4.66 x 4.66`, đủ tránh lớp áo tay `4.50` -> 0 Z-fighting!)
            make_centered_cube(
                [cx + s * 0.04, 19.65, 0.0], [4.66, 3.88, 4.66], "BICEP_SCALE",
                face_mats={"north": "BICEP_SCALE", "south": "BICEP_SCALE", outer_f: "BICEP_SCALE", inner_f: "SEA_FABRIC", "up": "OBS_DARK", "down": "SHADOW_JOINT"}
            ),
            # Lớp lót xanh ngọc biển sâu ẩn gọn bên trong các tầng vai (tạo khe màu tinh tế, 0 lộ khối vuông!)
            make_centered_cube(
                [cx - s * 1.45, 22.35, 0.0], [0.88, 3.55, 5.10], "SEA_FABRIC", rot=[0.0, 0.0, s * +8.0],
                face_mats={inner_f: "SEA_BRIGHT", "north": "SEA_FABRIC", "south": "SEA_FABRIC", "up": "OBS_EDGE", "down": "SEA_FABRIC"}
            ),

            # --- GIÁP VAI TRUNG CỔ 3 TẦNG XẾP LỚP UỐN ÔM XUÔI TỰ NHIÊN XUỐNG BẮP TAY (XÓA SẠCH THANH XƯƠNG TRẮNG CHĨA NGANG!) ---
            # Lưu ý dấu `rotZ` của `bedrock_rot_matrix`: `+s * deg` khiến cạnh ngoài (`s*X`) XUÔI XUỐNG (`-Y`) ôm mượt bờ vai!
            # Tầng vai 1 (vòm đỉnh vai ôm sát bờ vai, dốc nhẹ xuống ngoài `rotZ = s * +18°`)
            make_centered_cube(
                [cx + s * 0.65, 23.72, 0.0], [5.45, 1.65, 5.65], "PAULDRON_BLADE_1",
                rot=[+2.0, s * -8.0, s * +18.0],
                face_mats={"up": "PAULDRON_BLADE_1", "north": "PAULDRON_BLADE_1", "south": "PAULDRON_BLADE_1",
                           outer_f: "OBS_EDGE", inner_f: "OBS_EDGE", "down": "SEA_FABRIC"}
            ),
            # Gờ sống thép vảy tối ôm sát đỉnh vòm vai (không tạo vạch trắng chói kiểu siêu nhân!)
            make_centered_cube(
                [cx + s * 0.85, 24.38, 0.0], [4.55, 0.52, 1.25], "OBS_EDGE",
                rot=[+2.0, s * -8.0, s * +18.0],
                face_mats={"up": "OBS_EDGE", "north": "OBS_EDGE", "south": "OBS_EDGE", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
            ),
            # Tầng vai 2 (lớp giữa xếp chồng uốn cong sâu hơn ôm xuống đầu bắp tay, `rotZ = s * +34°`)
            make_centered_cube(
                [cx + s * 2.15, 22.02, 0.0], [3.65, 2.05, 5.45], "PAULDRON_BLADE_2",
                rot=[+2.0, s * -8.0, s * +34.0],
                face_mats={"up": "PAULDRON_BLADE_2", "north": "OBS_PLATE", "south": "OBS_PLATE",
                           outer_f: "PAULDRON_BLADE_2", inner_f: "SEA_FABRIC", "down": "SEA_BRIGHT"}
            ),
            # Tầng vai 3 (lớp dưới thuôn gọn áp sát mặt ngoài bắp tay, `rotZ = s * +52°`)
            make_centered_cube(
                [cx + s * 2.75, 20.12, 0.0], [2.45, 2.25, 4.95], "OBS_PLATE",
                rot=[+2.0, s * -6.0, s * +52.0],
                face_mats={"up": "OBS_EDGE", "north": "OBS_PLATE", "south": "OBS_PLATE",
                           outer_f: "OBS_PLATE", inner_f: "SEA_FABRIC", "down": "SHADOW_JOINT"}
            ),
        ]

        # --- BAO TAY THON GỌN SẮC CÓ ĐÚNG 1 KHE SÁNG DỌC MỖI BÊN (`VAMBRACE_SLIT`, TÁCH KHOẢNG HỞ VỚI EO 3/4!) ---
        forearm = [
            make_sleeve_segment(cx, y_bot, y_elbow, 4.60, frac_top, 1.0),
            make_sleeve_segment(cx, plug_y0, plug_y1, 4.48, plug_f0, plug_f1),

            make_centered_cube(
                [cx + s * 0.06, 13.08, 0.0], [4.74, 0.86, 4.74], "SEA_FABRIC",
                face_mats={"north": "SEA_BRIGHT", "south": "SEA_FABRIC", outer_f: "OBS_EDGE", inner_f: "SEA_FABRIC", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}
            ),
            make_centered_cube(
                [cx + s * 0.08, 15.55, 0.0], [4.76, 4.10, 4.76], "VAMBRACE_SIDE",
                face_mats={"north": "VAMBRACE_SIDE", "south": "VAMBRACE_SIDE", outer_f: "VAMBRACE_SLIT", inner_f: "OBS_DARK", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}
            ),
            make_centered_cube(
                [cx + s * 2.48, 15.65, -0.05], [0.40, 4.15, 3.35], "VAMBRACE_SLIT",
                rot=[0.0, 0.0, s * +5.0],
                face_mats={outer_f: "VAMBRACE_SLIT", inner_f: "SEA_FABRIC", "north": "OBS_EDGE", "south": "OBS_EDGE", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}
            ),
            # Mũi vát gọn khuỷu tay thép tối ôm gọn sát cẳng tay
            make_segment_cube(
                (cx + s * 2.32, 17.55, +0.85), (cx + s * 2.92, 18.42, +2.25),
                0.44, 0.88, "OBS_EDGE", pad=0.14
            ),
            make_centered_cube([cx, 12.15, 0.0], [4.62, 0.48, 4.62], "OBS_DARK", face_mats={"down": "BOOT_SOLE"}),
        ]
        for ox, is_mid in ((-1.18, False), (0.0, True), (+1.18, False)):
            w_r = 0.68 if is_mid else 0.58
            forearm.append(make_centered_cube([cx + ox, 12.56, -2.34], [w_r, 0.84, 0.36], "OBS_EDGE"))
            forearm.append(make_centered_cube([cx + ox, 11.78, -1.72], [w_r * 0.72, 0.44, 1.20], "OBS_DARK"))

        return upper, forearm

    rarm_cubes, rforearm_cubes = build_hydra_arm_articulated(-1.0)
    larm_cubes, lforearm_cubes = build_hydra_arm_articulated(+1.0)

    # ==================== 4. 2 TẤM TÀ GIÁP HÔNG (SIDE TASSETS) ÔM MỎNG SÁT ĐÙI + ĐÙI & GIÁP GỐI (`armorRight/LeftLeg`) ====================
    def build_hydra_leg(s: float):
        cx = s * 2.02
        outer_f = "east" if s < 0 else "west"
        inner_f = "west" if s < 0 else "east"
        return [
            make_centered_cube(
                [cx, 8.42, 0.0], [4.62, 7.06, 4.62], "THIGH_SCALE",
                face_mats={"north": "THIGH_SCALE", "south": "THIGH_SCALE", outer_f: "THIGH_SCALE", inner_f: "THIGH_INNER_SEA", "up": "OBS_DARK", "down": "SHADOW_JOINT"}
            ),
            # 2 TẤM TÀ GIÁP HÔNG MỎNG DẸT ÉP SÁT MẶT NGOÀI ĐÙI (`0.36u / 0.30u`, THU HẸP ĐỘ LOE GỌN HÔNG!)
            # Tấm tasset trên ôm gọn sát hông ngoài (`rotZ = s * -11°`)
            make_centered_cube(
                [cx + s * 2.48, 10.16, -0.32], [0.36, 3.55, 4.35], "HIP_TASSET_SLIM",
                rot=[-3.5, s * -11.0, s * -11.0],
                face_mats={outer_f: "HIP_TASSET_SLIM", inner_f: "SEA_FABRIC", "north": "OBS_EDGE", "south": "OBS_EDGE", "up": "OBS_EDGE", "down": "SEA_BRIGHT"}
            ),
            # Tấm tasset dưới mỏng dẹt ôm xuôi sát đùi ngoài (`rotZ = s * -14°`)
            make_centered_cube(
                [cx + s * 2.82, 7.45, -0.26], [0.30, 2.85, 3.45], "HIP_TASSET_SLIM",
                rot=[-4.0, s * -11.0, s * -14.0],
                face_mats={outer_f: "HIP_TASSET_SLIM", inner_f: "SEA_FABRIC", "north": "OBS_EDGE", "south": "OBS_EDGE", "up": "OBS_EDGE", "down": "OBS_EDGE"}
            ),
            # Giáp gối trung cổ vát thẳng gọn sắc ôm sát đùi
            make_centered_cube(
                [cx + s * 0.04, 6.28, -2.56], [3.15, 2.28, 0.50], "KNEE_SHIELD", rot=[-7.0, 0.0, 0.0],
                face_mats={"north": "KNEE_SHIELD", "up": "OBS_EDGE", "down": "SEA_FABRIC", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 0.04, 5.02, -2.64], [2.35, 0.82, 0.42], "OBS_PLATE", rot=[-10.0, 0.0, 0.0],
                face_mats={"north": "OBS_PLATE", "up": "OBS_EDGE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
            ),
        ]

    rleg_cubes = build_hydra_leg(-1.0)
    lleg_cubes = build_hydra_leg(+1.0)

    # ==================== 5. ỐNG CHÂN GỌN SẮC CÓ 1 KHE SÁNG DỌC + 3 VUỐT RỒNG NGÀ TRẮNG XANH (`armorRight/LeftBoot`) ====================
    def build_hydra_boot(s: float):
        cx = s * 2.28
        outer_f = "east" if s < 0 else "west"
        inner_f = "west" if s < 0 else "east"
        cubes = [
            # Cổ chân viền xanh biển rõ sắc
            make_centered_cube(
                [cx, 4.78, -0.04], [4.98, 1.08, 5.34], "SEA_FABRIC",
                face_mats={"north": "SEA_BRIGHT", "south": "SEA_FABRIC", outer_f: "SEA_BRIGHT", inner_f: "SEA_FABRIC", "up": "OBS_EDGE", "down": "SHADOW_JOINT"}
            ),
            # Thân ủng & ống chân hắc diện gọn sắc
            make_centered_cube(
                [cx, 2.22, -0.06], [4.94, 4.54, 5.44], "GREAVE_SIDE",
                face_mats={"down": "BOOT_SOLE", "up": "OBS_EDGE", "north": "GREAVE_SLIT", outer_f: "GREAVE_SIDE", inner_f: "OBS_DARK", "south": "GREAVE_SIDE"}
            ),
            # Tấm ống chân nổi trước & mặt ngoài có ĐÚNG 1 KHE SÁNG DỌC sắc nét (`GREAVE_SLIT`)!
            make_centered_cube(
                [cx, 3.28, -2.90], [2.75, 3.25, 0.50], "GREAVE_SLIT", rot=[-8.0, 0.0, 0.0],
                face_mats={"north": "GREAVE_SLIT", "up": "IVORY_BASE", "down": "SHADOW_JOINT", outer_f: "OBS_EDGE", inner_f: "OBS_EDGE"}
            ),
            make_centered_cube(
                [cx + s * 2.58, 3.15, -0.05], [0.50, 3.75, 3.55], "GREAVE_SLIT", rot=[0.0, 0.0, s * -7.0],
                face_mats={outer_f: "GREAVE_SLIT", inner_f: "SEA_FABRIC", "north": "OBS_EDGE", "south": "OBS_EDGE", "up": "IVORY_BASE", "down": "SHADOW_JOINT"}
            ),
        ]
        # 3 VUỐT RỒNG NGÀ TRẮNG XANH (`#C2DBE8 -> #EAF6FC` + chóp băng sáng `#66F7FF`) SẮC NÉT!
        claw_specs = [
            (-1.62, 0.88, 0.96, 1.12, -0.28, +0.30),
            ( 0.00, 1.62, 1.56, 2.38,  0.00, -0.14),
            (+1.62, 0.88, 0.96, 1.12, +0.28, +0.30),
        ]
        for ox, bw, bh, tlen, splay_x, z_off in claw_specs:
            cubes.append(make_centered_cube([cx + ox, 0.64, -2.98 + z_off], [bw, bh, 1.08], "OBS_PLATE", face_mats={"down": "BOOT_SOLE", "up": "IVORY_BASE"}))
            cubes.append(make_segment_cube(
                (cx + ox, 1.94 if ox == 0 else 1.42, -2.52 + z_off),
                (cx + ox + splay_x * 0.42, 0.78, -3.56 + z_off),
                bw * 0.86, bh * 0.72, "IVORY_BASE", pad=0.14
            ))
            cubes.append(make_segment_cube(
                (cx + ox + splay_x * 0.36, 0.74, -3.38 + z_off),
                (cx + ox + splay_x * 1.00, 0.34, -3.38 + z_off - tlen * 0.64),
                bw * 0.70, bh * 0.54, "IVORY_CLAW", pad=0.10
            ))
            cubes.append(make_segment_cube(
                (cx + ox + splay_x * 0.94, 0.40, -3.38 + z_off - tlen * 0.54),
                (cx + ox + splay_x * 1.42, 0.18, -3.38 + z_off - tlen),
                bw * 0.36, bh * 0.30, "IVORY_HORN_TIP", pad=0.06
            ))
        return cubes

    rboot_cubes = build_hydra_boot(-1.0)
    lboot_cubes = build_hydra_boot(+1.0)

    # ==================== 6. ĐUÔI THỦY QUÁI PHÍA SAU LƯNG + VÂY ĐUÔI XẺ NHỌN ABYSSAL FIN-BLADE (`tail_1..tail_6 -> tail_tip`) ====================
    # - Xóa bỏ hoàn toàn đầu rồng, hàm (`tail_jaw`), mắt, răng, sừng ở chóp đuôi!
    # - Mọc từ giữa thắt lưng sau (`X = 0`) kéo thẳng ra PHÍA SAU LƯNG (+Z) theo đường cong chữ S thanh thoát bên dưới áo choàng xẻ đôi.
    # - Chóp đuôi (`tail_tip`) mang bộ Vây Đuôi Thủy Quái Xẻ Nhọn (Abyssal Fin-Blade) mảnh gọn dùng 100% UV vây xanh ngọc & vảy bazan có sẵn!
    tail_pts = [
        np.array([0.0, 11.85,  +3.25], dtype=np.float64),  # tail_1 root (giữa thắt lưng sau)
        np.array([0.0,  9.35,  +5.65], dtype=np.float64),  # tail_2 (hạ thấp nhẹ bên dưới áo choàng giữa)
        np.array([0.0,  7.15,  +8.45], dtype=np.float64),  # tail_3 (lách mượt dưới phần xẻ đôi đuôi én áo choàng)
        np.array([0.0,  5.85, +11.65], dtype=np.float64),  # tail_4 (đáy võng đường cong chữ S, cách mặt đất ~5u)
        np.array([0.0,  5.95, +14.95], dtype=np.float64),  # tail_5 (duỗi mượt ra sau)
        np.array([0.0,  7.15, +18.05], dtype=np.float64),  # tail_6 (uốn vểnh nhẹ về sau)
        np.array([0.0,  8.65, +20.65], dtype=np.float64),  # tail_tip (gốc bộ Vây Đuôi Thủy Quái Xẻ Nhọn!)
    ]
    tail_widths = [2.42, 2.12, 1.84, 1.56, 1.28, 1.02]
    tail_seg_cubes = []
    for idx in range(6):
        p0, p1 = tail_pts[idx], tail_pts[idx + 1]
        tw = tail_widths[idx]
        th = tw * 0.92
        d = p1 - p0
        u = d / max(1e-5, float(np.linalg.norm(d)))
        mid = (p0 + p1) * 0.5
        # Pháp tuyến hướng lên trên sống đuôi trong mặt phẳng YZ
        up_v = np.array([0.0, 1.0, 0.0], dtype=np.float64)
        up_v = up_v - np.dot(up_v, u) * u
        up_v /= max(1e-5, float(np.linalg.norm(up_v)))
        sp_base = mid + up_v * (th * 0.44)
        sp_tip = sp_base + up_v * (0.78 + (5 - idx) * 0.05) + u * 0.65
        seg = [
            make_segment_cube(
                tuple(p0), tuple(p1), tw, th, "OBS_PLATE", pad=0.42,
                face_mats={"up": "OBS_PLATE", "down": "SEA_FABRIC", "north": "OBS_PLATE",
                           "south": "OBS_PLATE", "east": "THIGH_SCALE", "west": "THIGH_SCALE"}
            ),
            # Khe mạch năng lượng mảnh dọc sống lưng đuôi + gai vảy bazan vuốt xuôi gọn về sau
            make_segment_cube(
                tuple(p0 + up_v * (th * 0.45)), tuple(p1 + up_v * (th * 0.45)),
                0.32, 0.24, "NAPE_SPINE_GLOW", pad=0.14
            ),
            make_segment_cube(
                tuple(sp_base), tuple(sp_tip),
                0.30, 0.48, "OBS_EDGE" if idx < 4 else "IVORY_HORN_TIP", pad=0.08
            ),
        ]
        tail_seg_cubes.append(seg)

    # BỘ VÂY ĐUÔI THỦY QUÁI XẺ NHỌN (`tail_tip` — ABYSSAL FIN-BLADE, XÓA SẠCH ĐẦU/HÀM/MẮT/RĂNG/SỪNG!)
    tp = tail_pts[6]  # [0.0, 8.65, +20.65]
    # Trục cục bộ mặt phẳng dọc YZ cho cánh vây xẻ đôi trên & dưới
    ex_up = np.array([0.0, +0.46, +0.888], dtype=np.float64); ex_up /= np.linalg.norm(ex_up)
    ey_up = np.array([0.0, +0.888, -0.46], dtype=np.float64); ey_up /= np.linalg.norm(ey_up)
    rot_fin_up = rot_deg_from_basis(ex_up, ey_up)

    ex_dn = np.array([0.0, -0.40, +0.916], dtype=np.float64); ex_dn /= np.linalg.norm(ex_dn)
    ey_dn = np.array([0.0, +0.916, +0.40], dtype=np.float64); ey_dn /= np.linalg.norm(ey_dn)
    rot_fin_dn = rot_deg_from_basis(ex_dn, ey_dn)

    tail_tip_cubes = [
        # Sống trục giữa chóp đuôi thuôn nhọn bằng vảy bazan + mạch sáng lõi thanh mảnh
        make_segment_cube(
            (0.0, 8.65, +20.55), (0.0, 9.75, +23.85),
            0.84, 0.80, "OBS_PLATE", pad=0.22,
            face_mats={"up": "OBS_EDGE", "down": "SEA_FABRIC", "east": "OBS_PLATE", "west": "OBS_PLATE"}
        ),
        make_segment_cube((0.0, 9.75, +23.85), (0.0, 10.25, +25.75), 0.42, 0.42, "OBS_EDGE", pad=0.14),
        make_segment_cube((0.0, 8.85, +20.65), (0.0, 9.95, +24.25), 0.24, 0.24, "NAPE_SPINE_GLOW", pad=0.10),

        # NAN XƯƠNG BAZAN CẠNH TRÊN & CẠNH DƯỚI CỦA BỘ VÂY XẺ NHỌN (TẠO KHUNG ĐUÔI LƯỠI HÁI THỦY QUÁI!)
        # Cánh vây trên vươn dài sắc bén (`Z -> +27.8, Y -> 13.3`)
        make_segment_cube((0.0, 9.05, +20.85), (0.0, 11.45, +24.65), 0.34, 0.56, "OBS_PLATE", pad=0.16),
        make_segment_cube((0.0, 11.45, +24.65), (0.0, 13.25, +27.75), 0.22, 0.36, "IVORY_HORN_TIP", pad=0.10),
        make_segment_cube((0.0, 9.55, +22.45), (0.0, 11.35, +26.45), 0.20, 0.24, "OBS_EDGE", pad=0.08),
        # Cánh vây dưới vát nhọn gọn cân đối (`Z -> +26.8, Y -> 5.6`)
        make_segment_cube((0.0, 8.35, +20.85), (0.0, 6.75, +24.25), 0.32, 0.52, "OBS_PLATE", pad=0.16),
        make_segment_cube((0.0, 6.75, +24.25), (0.0, 5.55, +26.85), 0.20, 0.34, "IVORY_HORN_TIP", pad=0.10),
        make_segment_cube((0.0, 8.65, +22.45), (0.0, 7.35, +25.85), 0.18, 0.22, "OBS_EDGE", pad=0.08),

        # MÀNG VÂY THỦY QUÁI XANH NGỌC BÁN TRONG SUỐT XẺ ĐÔI (`HELM_GILL_L/R` đồng hướng gốc -> ngọn rách vuốt về sau!)
        make_fin_plane((0.0, 10.95, +24.55), 5.85, 3.65, "HELM_GILL_L", "HELM_GILL_R", rot=rot_fin_up, thickness=0.07),
        make_fin_plane((0.0,  7.45, +24.15), 5.35, 3.25, "HELM_GILL_L", "HELM_GILL_R", rot=rot_fin_dn, thickness=0.07),

        # 2 Vây ổn định ngang mảnh bằng vảy bazan viền xanh ngọc (tạo độ sắc 3D khi nhìn chính diện sau lưng!)
        make_segment_cube((-0.25, 8.85, +21.15), (-2.15, 9.25, +24.45), 0.72, 0.20, "OBS_EDGE", pad=0.12,
                          face_mats={"up": "OBS_EDGE", "down": "SEA_BRIGHT", "east": "SEA_BRIGHT", "west": "OBS_PLATE"}),
        make_segment_cube((+0.25, 8.85, +21.15), (+2.15, 9.25, +24.45), 0.72, 0.20, "OBS_EDGE", pad=0.12,
                          face_mats={"up": "OBS_EDGE", "down": "SEA_BRIGHT", "west": "SEA_BRIGHT", "east": "OBS_PLATE"}),
    ]

    bones = [
        {"name": "bipedHead",     "pivot": [0, 24, 0]},
        {"name": "armorHead",     "parent": "bipedHead", "pivot": [0, 24, 0], "cubes": head_cubes},
        {"name": "hydra_crest_r", "parent": "armorHead", "pivot": [-4.35, 27.65, +0.45], "cubes": hydra_crest_r},
        {"name": "hydra_crest_l", "parent": "armorHead", "pivot": [+4.35, 27.65, +0.45], "cubes": hydra_crest_l},

        {"name": "bipedBody",          "pivot": [0, 24, 0]},
        {"name": "armorBody",          "parent": "bipedBody", "pivot": [0, 24, 0], "cubes": body_cubes},
        {"name": "hydra_soul_core",    "parent": "armorBody", "pivot": [0.0, core_y, core_z], "cubes": soul_core_cubes},
        {"name": "hydra_collar_r",     "parent": "armorBody", "pivot": [-2.55, 22.15, +3.10], "cubes": collar_r_cubes},
        {"name": "hydra_collar_l",     "parent": "armorBody", "pivot": [+2.55, 22.15, +3.10], "cubes": collar_l_cubes},
        {"name": "hydra_tabard_front", "parent": "armorBody",          "pivot": [0.0, 11.62, -2.40], "cubes": tabard_front_cubes},
        {"name": "hydra_tabard_lower", "parent": "hydra_tabard_front", "pivot": [0.0,  8.38, -2.58], "cubes": tabard_lower_cubes},
        {"name": "cape_upper",         "parent": "armorBody", "pivot": [0.0, 22.75, +3.25], "cubes": cape_upper_cubes},
        {"name": "cape_mid",           "parent": "cape_upper","pivot": [0.0, 14.85, +4.95], "cubes": cape_mid_cubes},
        {"name": "cape_lower",         "parent": "cape_mid",  "pivot": [0.0,  7.55, +7.25], "cubes": cape_lower_cubes},

        {"name": "tail_1",   "parent": "armorBody", "pivot": [round(float(v), 3) for v in tail_pts[0]], "cubes": tail_seg_cubes[0]},
        {"name": "tail_2",   "parent": "tail_1",    "pivot": [round(float(v), 3) for v in tail_pts[1]], "cubes": tail_seg_cubes[1]},
        {"name": "tail_3",   "parent": "tail_2",    "pivot": [round(float(v), 3) for v in tail_pts[2]], "cubes": tail_seg_cubes[2]},
        {"name": "tail_4",   "parent": "tail_3",    "pivot": [round(float(v), 3) for v in tail_pts[3]], "cubes": tail_seg_cubes[3]},
        {"name": "tail_5",   "parent": "tail_4",    "pivot": [round(float(v), 3) for v in tail_pts[4]], "cubes": tail_seg_cubes[4]},
        {"name": "tail_6",   "parent": "tail_5",    "pivot": [round(float(v), 3) for v in tail_pts[5]], "cubes": tail_seg_cubes[5]},
        {"name": "tail_tip", "parent": "tail_6",    "pivot": [round(float(v), 3) for v in tail_pts[6]], "cubes": tail_tip_cubes},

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
                    "identifier": "geometry.spirit_hydra_armor",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 5.4,
                    "visible_bounds_height": 4.8,
                    "visible_bounds_offset": [-0.30, 1.55, 0.35],
                },
                "bones": bones,
            }
        ],
    }
    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    out = ASSETS / "geo" / "armor" / "spirit_hydra_armor.geo.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    print(f"GEO_OK: {out} ({len(bones)} bones, {total_cubes} cubes, {TEX_W}x{TEX_H}, v14 Abyssal Sovereign - Tailless)")
    return geo, total_cubes


def build_spirit_hydra_armor_animations():
    anims = {
        "animation.spirit_hydra_armor.idle": {
            "loop": True,
            "animation_length": 3.2,
            "bones": {},
        },
    }
    out = ASSETS / "animations" / "armor" / "spirit_hydra_armor.animation.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"format_version": "1.8.0", "animations": anims}, indent=2), encoding="utf-8")
    print(f"ANIM_OK: {out}")


def build_spirit_hydra_armor_textures():
    """
    Texture & Glowmask **Spirit Hydra Armor v14 (Boss-Matched Organic Pixel Art)**:
    - Giữ nguyên 100% phom 3D `.geo.json` & logic Java v14; vẽ lại hoàn toàn bề mặt theo đúng file texture gốc
      của entity boss `textures/entity/spirit_hydra.png` (`512x512`):
      1. **Vảy Bazan Hữu Cơ (0 viền thẳng 1px cơ khí!):** Vảy rồng xếp chồng dạng vòm/chữ U thô nhám với
         pixel dithering tương phản mạnh từ bảng màu thật của boss (`#0B0E16`, `#151820`, `#191D2E`, `#272D3A`,
         `#2C3A52`, `#444E60`).
      2. **Áo Choàng Xẻ Đôi & Cổ Vây theo đúng nét màng mang Boss:** Xóa bỏ hoàn toàn airbrush mịn phẳng;
         vẽ các vệt xước pixel dọc thô chuyển sắc `#E8FFFF -> #5FF6FF -> #2CD4F8 -> #0EA5E9 -> #0A80B5`,
         xen gân xương mảnh và mép gấu cắt alpha rách răng cưa nham nhở tự nhiên.
      3. **Tà Giáp Trước Hông theo đúng vảy bụng chia đốt Boss:** Xóa 3 hình thoi cứng; vẽ dải vảy bụng chia đốt
         trắng xám bạc ở giữa (`#E8FFFF/#B4C6C6`) chuyển răng cưa pixel ra xanh ngọc (`#4DF4FF -> #0EA5E9 -> #0A80B5`) hai rìa.
      4. **Sừng, Ngàm Xương & Móng Vuốt Hữu Cơ:** Ngấn đốt ngang, vết xước tối & chuyển tiếp vảy bazan nham nhở ở gốc.
      5. **`_glowmask.png` Vết Nứt Năng Lượng Hữu Cơ:** Phá vỡ đường thẳng cứng ở gáy, bao tay & ống chân thành
         vết nứt năng lượng lởm chởm độ dày không đều rỉ ra từ kẽ vảy bazan!
    """
    verify_uv_and_padding()
    diff = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
    glow = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)

    def hash2(x, y, seed=17):
        n = (int(x) * 374761393 + int(y) * 668265263 + int(seed) * 1442695041) & 0xFFFFFFFF
        n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
        return ((n ^ (n >> 16)) & 0xFF) / 255.0

    # Ma trận Bayer 2x2 tạo pixel dithering sắc nét đúng chất Minecraft pixel-art của boss!
    BAYER2 = ((0.15, 0.65), (0.85, 0.35))

    def lerp_c(c0, c1, t):
        t = max(0.0, min(1.0, float(t)))
        return (
            int(round(c0[0] + (c1[0] - c0[0]) * t)),
            int(round(c0[1] + (c1[1] - c0[1]) * t)),
            int(round(c0[2] + (c1[2] - c0[2]) * t)),
            255,
        )

    # ==================== BẢNG MÀU TRÍCH TRỰC TIẾP TỪ BOSS `textures/entity/spirit_hydra.png` ====================
    # 1. Vảy đá bazan & hắc diện thô nhám (6 bậc rời rạc tạo dithering thô tương phản cao!)
    BASALT_PAL = [
        ( 11,  14,  22),  # 0: #0B0E16 khe vảy đen hắc diện sâu
        ( 21,  24,  32),  # 1: #151820 bóng tối vảy bazan boss
        ( 25,  29,  46),  # 2: #191D2E tím than đá bazan đặc trưng boss
        ( 39,  45,  58),  # 3: #272D3A nền vảy chính (#1 nhiều nhất trong spirit_hydra.png!)
        ( 44,  58,  82),  # 4: #2C3A52 điểm nhấn vảy nổi
        ( 68,  78,  96),  # 5: #444E60 hạt sáng khoáng bazan (#2 nhiều nhất trong spirit_hydra.png!)
    ]
    C_ABYSS = BASALT_PAL[0]

    # 2. Màng mang & vảy bụng xanh ngọc của boss (từ `spirit_hydra.png` tiles 3 & 4!)
    GILL_PAL = [
        ( 14,  48,  72),  # 0: #0E3048 xanh biển thẫm khe gân
        ( 10, 104, 148),  # 1: #0A6894 xanh biển đậm
        ( 10, 128, 181),  # 2: #0A80B5 xanh biển sâu boss
        ( 14, 165, 233),  # 3: #0EA5E9 xanh lam biển sáng boss
        ( 44, 212, 248),  # 4: #2CD4F8 xanh ngọc boss
        ( 77, 244, 255),  # 5: #4DF4FF ngọc sáng boss
        ( 95, 246, 255),  # 6: #5FF6FF xanh băng rực boss
        (232, 255, 255),  # 7: #E8FFFF trắng băng boss
    ]

    # 3. Bụng vảy bạc & xương ngà quái thú (từ `spirit_hydra.png` + `#C2DBE8 -> #EAF6FC`!)
    C_BELLY_CREV = (128, 148, 158)  # rãnh chia đốt bụng xám xanh
    C_BELLY_MID  = (180, 198, 198)  # #B4C6C6 vảy bụng xám bạc boss
    C_BELLY_HI   = (224, 242, 246)  # #E0F2F6 đỉnh đốt vảy bụng sáng
    C_BELLY_WHT  = (238, 252, 255)  # #EEFCFF tâm đốt vảy bụng trắng xám

    IVORY_PAL = [
        ( 52,  62,  76),  # 0: #343E4C rãnh đốt & vết xước sâu tối rõ nét trên xương/sừng
        ( 90, 108, 126),  # 1: #5A6C7E bóng đốt xương ngà lạnh
        (138, 166, 184),  # 2: #8AA6B8 ngà xám lạnh
        (184, 212, 228),  # 3: #B8D4E4 xương ngà trắng xanh
        (218, 238, 248),  # 4: #DAEEF8 ngà sáng
        (238, 249, 255),  # 5: #EEF9FF đỉnh ngà quái thú
    ]

    C_GLOW_SEA  = ( 14, 138, 196)
    C_GLOW_CYAN = ( 95, 246, 255)   # #5FF6FF
    C_GLOW_WHT  = (255, 255, 255)   # #FFFFFF

    def smooth_noise2(fx: float, fy: float, seed: int = 17) -> float:
        """Value noise 2D hữu cơ tạo mảng loang da bazan/màng mang tự nhiên như boss."""
        x0 = int(math.floor(fx)); y0 = int(math.floor(fy))
        tx = fx - x0; ty = fy - y0
        ux = tx * tx * (3.0 - 2.0 * tx)
        uy = ty * ty * (3.0 - 2.0 * ty)
        v00 = hash2(x0,     y0,     seed)
        v10 = hash2(x0 + 1, y0,     seed)
        v01 = hash2(x0,     y0 + 1, seed)
        v11 = hash2(x0 + 1, y0 + 1, seed)
        return (v00 * (1.0 - ux) + v10 * ux) * (1.0 - uy) + (v01 * (1.0 - ux) + v11 * ux) * uy

    def pick_dither(pal, val01: float, x: int, y: int, seed: int = 19, rough: float = 0.28):
        """Chọn màu bậc rời rạc theo pixel dithering thô của boss (0 airbrush trơn bóng!)."""
        n_steps = len(pal) - 1
        jit = (hash2(x, y, seed) - 0.5) * rough + (BAYER2[y & 1][x & 1] - 0.5) * 0.20
        v = max(0.0, min(1.0, val01 + jit))
        idx = int(round(v * n_steps))
        return (*pal[max(0, min(n_steps, idx))], 255)

    def set_glow(px, py, strength: float, jitter_seed: int = 0):
        s = max(0.0, min(1.0, float(strength)))
        if jitter_seed:
            s = max(0.0, min(1.0, s + (hash2(px, py, jitter_seed) - 0.5) * 0.14))
        if s <= 0.04:
            return
        if s < 0.38:
            col = lerp_c(GILL_PAL[1], GILL_PAL[3], s / 0.38)[:3]
            a = int(round(42 + (s / 0.38) * 114))
        elif s < 0.74:
            col = lerp_c(GILL_PAL[4], C_GLOW_CYAN, (s - 0.38) / 0.36)[:3]
            a = int(round(156 + ((s - 0.38) / 0.36) * 84))
        else:
            col = lerp_c(C_GLOW_CYAN, C_GLOW_WHT, (s - 0.74) / 0.26)[:3]
            a = int(round(240 + ((s - 0.74) / 0.26) * 15))
        if a > glow[py, px, 3]:
            glow[py, px] = (*col, a)
        cur = diff[py, px, :3].astype(np.float32)
        blend = min(0.96, 0.44 + s * 0.54)
        diff[py, px, :3] = np.clip(cur * (1.0 - blend) + np.array(col, dtype=np.float32) * blend, 0, 255).astype(np.uint8)
        diff[py, px, 3] = 255

    def fill_boss_basalt_scales(key: str, brightness: float = 0.0, sea_edge_hint: bool = False,
                                scale_w: float = 5.4, scale_h: float = 4.6, seed: int = 13):
        """
        Vẽ bề mặt giáp bằng VẢY RỒNG BAZAN XẾP CHỒNG DẠNG VÒM CHỮ U HỮU CƠ giống hệt da boss Spirit Hydra:
        - XÓA SẠCH đường thẳng 1px & đường ngang giống tường gạch!
        - Các hàng vảy vòm chữ U xếp gối đầu lên nhau (hàng trên phủ bóng cong hình lưỡi liềm xuống hàng dưới).
        - Phối mảng loang đá bazan thô (macro mottled skin + pixel dithering) giữa #0B0E16, #191D2E, #272D3A, #2C3A52, #444E60!
        """
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                nx = (x + 0.5) / w

                # Tìm vảy chữ U gần nhất có tính đến hàng trên gối chồng (overhang) lên hàng dưới!
                base_r = int(math.floor(y / scale_h))
                best_d = 99.0
                best_id = (0, 0)
                under_shadow = 0.0

                for dr in (-1, 0, 1):
                    r = base_r + dr
                    row_off = (r & 1) * (scale_w * 0.50) + (hash2(r, 7, seed) - 0.5) * 1.1
                    c_est = int(math.floor((x - row_off) / scale_w))
                    for dc in (-1, 0, 1):
                        c = c_est + dc
                        cx = (c + 0.5) * scale_w + row_off + (hash2(c, r, seed + 2) - 0.5) * 0.85
                        cy = r * scale_h + (hash2(c + 5, r, seed + 3) - 0.5) * 0.65
                        # Dáng vảy vòm chữ U thuôn nhọn dần xuống dưới (KHÔNG hình chữ nhật!)
                        dx = (x + 0.5 - cx) / (scale_w * 0.56)
                        dy = (y + 0.5 - cy) / (scale_h * 1.24)
                        if dy < -0.05 or dy > 1.22:
                            continue
                        # Vòm cong chữ U: càng xuống đáy càng bo tròn vào tâm
                        u_rad = math.hypot(dx * (0.95 + max(0.0, dy - 0.20) * 0.35), max(0.0, dy - 0.16) * 1.06)
                        if dr == -1:
                            # Hàng trên gối đè xuống: nếu nằm trong vòm chữ U hàng trên -> thuộc vảy hàng trên;
                            # nếu nằm ngay sát mép ngoài vòm (0.92..1.18) -> nhận bóng đổ hình lưỡi liềm tối!
                            if u_rad <= 0.96:
                                best_d = u_rad
                                best_id = (c, r)
                                under_shadow = 0.0
                                break
                            elif u_rad < 1.18:
                                under_shadow = max(under_shadow, (1.18 - u_rad) / 0.26)
                        else:
                            if best_d > 0.96 and u_rad < best_d:
                                best_d = u_rad
                                best_id = (c, r)
                    if best_d <= 0.96 and dr == -1:
                        break

                # Mảng loang bazan tự nhiên của boss (macro blotch + per-scale variation + grit thô)
                mottle   = (smooth_noise2(x / 5.5, y / 5.5, seed + 13) - 0.5) * 0.42
                tile_var = (hash2(best_id[0] + 17, best_id[1] + 31, seed) - 0.5) * 0.30
                px_grit  = (hash2(x, y, seed + 5) - 0.5) * 0.34
                d_body   = math.hypot((nx - 0.50) * 1.32, (ny - 0.46) * 1.32)
                convex   = max(0.0, 1.0 - d_body * d_body * 0.40)

                if best_d > 0.80:
                    # Khe cong chữ U tự nhiên ngăn cách từng vảy bazan (#0B0E16 / #151820)
                    val = 0.05 + max(0.0, px_grit * 0.35)
                else:
                    # Lưng vảy gồ nổi bắt ánh khoáng bazan (#272D3A -> #2C3A52 -> #444E60), có bóng lưỡi liềm dưới vảy trên
                    crown = max(0.0, 1.0 - best_d * 0.85)
                    # Viền bắt sáng tinh tế ở mép vòm vảy trước khi tụt xuống khe tối
                    lip_hi = 0.14 if (0.58 < best_d <= 0.76) else 0.0
                    val = 0.24 + crown * 0.38 + lip_hi + convex * 0.16 + brightness + mottle + tile_var + px_grit * 0.45 - under_shadow * 0.42

                # Tạo bóng khe lởm chởm tự nhiên ở rìa cuối tấm giáp (theo vòm vảy, 0 đường thẳng!)
                if ny > 0.86 and (best_d > 0.58 or hash2(x, y, seed + 19) > 0.48):
                    val -= 0.18

                if sea_edge_hint and ny > 0.76 and (best_d > 0.70 or hash2(x, y, seed + 61) > 0.50):
                    diff[y0 + y, x0 + x] = pick_dither(GILL_PAL[:4], 0.26 + (ny - 0.76) * 2.1 + mottle * 0.4, x, y, seed + 62, rough=0.34)
                else:
                    diff[y0 + y, x0 + x] = pick_dither(BASALT_PAL, val, x, y, seed, rough=0.32)

    def fill_monster_ivory(key: str, root_scale_blend: bool = False, tip_glow: bool = False,
                           bright_boost: float = 0.0, seed: int = 33):
        """
        Xương/Sừng/Ngàm/Vuốt Quái Thú hữu cơ:
        - Các NGẤN ĐỐT NGANG (annular horn rings) sâu, rõ nét cách nhau 3-4px.
        - VẾT XƯỚC DỌC TỐI & vân hạt xương thô tự nhiên (không trắng trơn bóng nhựa!).
        - Nếu `root_scale_blend=True`: gốc chuyển tiếp lởm chởm vảy bazan đen bám lên gốc sừng/vuốt!
        """
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h  # 0 = ngọn/trên, 1 = gốc/dưới
            for x in range(w):
                nx = (x + 0.5) / w
                dx = abs(nx - 0.50) * 2.0

                if root_scale_blend:
                    jag = 0.48 + 0.16 * math.sin(nx * math.pi * 5.0) + (hash2(x, y // 2, seed + 3) - 0.5) * 0.24
                    if ny > jag:
                        b_val = 0.14 + (1.0 - (ny - jag) * 1.4) * 0.35 + (hash2(x, y, seed + 9) - 0.5) * 0.40
                        diff[y0 + y, x0 + x] = pick_dither(BASALT_PAL, b_val, x, y, seed + 11, rough=0.34)
                        continue

                # Ngấn đốt ngang sừng/xương quái thú đậm sâu rõ nét
                ring_phase = (y + math.sin(nx * math.pi) * 0.85) % 3.5
                is_ring_groove = (ring_phase < 0.95)
                is_ring_ridge  = (0.95 <= ring_phase < 1.80)
                scratch = (hash2(x, y // 3, seed + 17) < 0.18) and (hash2(x, y, seed + 21) < 0.76)

                val = 0.54 + (1.0 - dx * 0.68) * 0.34 + bright_boost + (hash2(x, y, seed) - 0.5) * 0.20
                if is_ring_groove:
                    val -= 0.44
                elif is_ring_ridge:
                    val += 0.18
                if scratch:
                    val -= 0.36

                diff[y0 + y, x0 + x] = pick_dither(IVORY_PAL, val, x, y, seed + 5, rough=0.20)

                if tip_glow:
                    glow_lim = 0.48 + (hash2(x, 1, seed + 31) - 0.5) * 0.20
                    if ny < glow_lim:
                        g_s = (1.0 - ny / max(0.15, glow_lim)) * (0.76 + 0.24 * hash2(x, y, seed + 33))
                        set_glow(x0 + x, y0 + y, g_s, jitter_seed=seed + 35)

    def fill_boss_sea_hide(key: str, bright: bool = False, seed: int = 55):
        """Mảng da/vảy xanh biển đậm của boss có vệt xước & dither pixel thô (0 bóng nhựa!)."""
        x0, y0, w, h = REG[key]
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                # Vệt xước dọc hữu cơ theo từng cột pixel
                col_s = (hash2(x, 5, seed) - 0.5) * 0.30
                row_rib = -0.18 if (y % 4 == 0) else (0.10 if (y % 4 == 2) else 0.0)
                val = (0.48 if bright else 0.26) + ny * 0.24 + col_s + row_rib + (hash2(x, y, seed + 2) - 0.5) * 0.24
                diff[y0 + y, x0 + x] = pick_dither(GILL_PAL[:6], val, x, y, seed + 4, rough=0.30)

    def paint_boss_gill_membrane(key_l: str, key_r: str, ray_count: int = 4, is_collar: bool = False):
        """
        Vẽ Cổ Vây / Mang Mũ / Mang Đuôi theo đúng nét MÀNG MANG BOSS SPIRIT HYDRA:
        - Vệt xước pixel thô chạy dọc tia từ trắng xanh (`#E8FFFF`) -> xanh ngọc (`#5FF6FF/#2CD4F8`) -> xanh biển đậm (`#0EA5E9/#0A80B5`).
        - Xen kẽ gân xương tối mảnh & mép ngoài cắt răng cưa alpha rách nham nhở tự nhiên + đốm pixel năng lượng rải rác!
        """
        xl, yl, w, h = REG[key_l]
        xr, yr, _, _ = REG[key_r]
        for py in range(h):
            ny = (py + 0.5) / h
            for px in range(w):
                nx = (px + 0.5) / w
                if is_collar:
                    v = 8.4 - ny * 14.2
                    u = nx * 10.6
                    r = math.hypot(u, v)
                    if r < 0.55:
                        continue
                    ang_d = math.degrees(math.atan2(v, max(1e-4, u)))
                    r_base = collar_ray_radius(ang_d)
                    if r_base <= 0.4:
                        continue
                    # Răng cưa alpha rách nham nhở dọc theo từng dải góc pixel (đúng kiểu màng mang boss!)
                    ang_bucket = int(round(ang_d * 0.9))
                    jag_teeth = (hash2(ang_bucket, 13, 121) - 0.45) * 2.2 + (hash2(ang_bucket * 2, 7, 123) - 0.5) * 1.1
                    r_lim = r_base + jag_teeth
                    if r > r_lim:
                        continue
                    # Lỗ rách nhỏ tự nhiên gần mép ngoài giống tile mang boss `(384..512, 0..128)`!
                    t_r = max(0.0, min(1.0, r / max(0.5, r_lim)))
                    if t_r > 0.72 and hash2(px, py, 127) < 0.14:
                        continue
                    streak_id = int(round(ang_d * 0.75))
                    vein_dist = abs(((ang_d + 26.0) % 26.0) - 13.0)
                    is_bone_vein = (vein_dist < 1.15 and t_r < 0.90)
                else:
                    cy = abs(ny - 0.50) * 2.0
                    # Mép rách răng cưa pixel sắc nét từng hàng ngang
                    row_jag = (hash2(py, 9, 131) - 0.48) * 0.24 + 0.09 * math.sin(ny * math.pi * (ray_count - 1) * 2.0)
                    outer_lim = (0.92 - cy * cy * 0.36) + row_jag
                    if nx > outer_lim or (nx < 0.12 and cy > 0.40 + nx * 2.2):
                        continue
                    t_r = max(0.0, min(1.0, nx / max(0.15, outer_lim)))
                    if t_r > 0.74 and hash2(px, py, 135) < 0.14:
                        continue
                    streak_id = py
                    ang = math.atan2(ny - 0.5, max(0.05, nx))
                    is_bone_vein = (abs(math.sin(ang * ray_count * 1.5)) < 0.11 and t_r < 0.88)

                # Vệt xước pixel thô dọc tia: Gốc sáng trắng xanh (#E8FFFF -> #5FF6FF) -> Thân ngọc (#2CD4F8/#0EA5E9) -> Mép rách xanh biển đậm (#0A80B5)!
                streak_shift = (hash2(streak_id, 21, 141) - 0.5) * 0.32
                px_spark = hash2(px, py, 143)
                if is_bone_vein and px_spark > 0.25:
                    rgb = BASALT_PAL[2] if t_r > 0.35 else GILL_PAL[1]
                    alpha = 235
                    g_a = 28
                    g_rgb = GILL_PAL[2]
                else:
                    # Đảo chiều t_r: 0 ở gốc = sáng trắng-ngọc (val ~ 0.95), 1 ở rìa rách = xanh biển đậm (val ~ 0.25)
                    col_v = 0.94 - t_r * 0.72 + streak_shift + (px_spark - 0.5) * 0.18
                    # Đốm pixel trắng-xanh lốm đốm rải rác trên màng mang giống boss spirit_hydra.png!
                    if 0.35 < t_r < 0.82 and px_spark > 0.91:
                        rgb = GILL_PAL[7]
                        g_rgb = C_GLOW_WHT
                        g_a = 220
                    else:
                        rgb = pick_dither(GILL_PAL, col_v, px, py, 147, rough=0.28)[:3]
                        g_str = max(0.0, (0.90 - t_r * 0.68 + streak_shift * 0.5))
                        g_rgb = pick_dither(GILL_PAL[2:], g_str, px, py, 149, rough=0.22)[:3]
                        g_a = int(round(min(215, max(0.0, g_str * 195))))
                    # Alpha rách tự nhiên (đặc hơn dọc gân, mờ thoáng hơn ở vệt rách ngoài)
                    alpha = max(86, min(238, int(round(230 - t_r * 105 + (px_spark - 0.5) * 40))))

                diff[yl + py, xl + px] = (*rgb, alpha)
                glow[yl + py, xl + px] = (*g_rgb, g_a)
                diff[yr + py, xr + (w - 1 - px)] = (*rgb, alpha)
                glow[yr + py, xr + (w - 1 - px)] = (*g_rgb, g_a)

    def paint_organic_energy_crack(key: str, seed: int = 74, wide_pockets: bool = True, narrow_spine: bool = False):
        """
        Vẽ VẾT NỨT NĂNG LƯỢNG HỮU CƠ rỉ ra từ kẽ vảy bazan (thay thế hoàn toàn đường thẳng cứng nhắc trên `_glowmask.png`!):
        - Độ dày mảnh không đều (0px bị vảy kẹp kín -> 1px rỉ mảnh -> 2.5px tụ năng lượng) uốn lượn theo kẽ vảy + nhánh rẽ ngang!
        """
        fill_boss_basalt_scales(key, brightness=+0.02, sea_edge_hint=False, scale_w=5.0, scale_h=4.4, seed=seed)
        x0, y0, w, h = REG[key]
        cx_arr = []
        cur_x = w * 0.50
        for y in range(h):
            ny = (y + 0.5) / h
            # Uốn lượn S-bend rõ hơn để phá hoàn toàn cảm giác vạch dọc thẳng tắp!
            wave = math.sin(ny * math.pi * 3.4 + seed * 0.7) * (w * (0.18 if narrow_spine else 0.14))
            step = (hash2(y, 11, seed + 50) - 0.5) * 1.55
            target_x = w * 0.50 + wave
            cur_x = max(w * 0.22, min(w * 0.78, cur_x * 0.58 + target_x * 0.42 + step))
            cx_arr.append(cur_x)

        for y in range(1, h - 1):
            ny = (y + 0.5) / h
            if ny < 0.07 or ny > 0.93:
                continue
            # Với sống gáy hẹp: tạo 2 chỗ cầu vảy bazan kẹp đứt vết nứt tự nhiên để KHÔNG giống thanh đèn thẳng!
            if narrow_spine and ((0.27 < ny < 0.34) or (0.64 < ny < 0.70)):
                continue
            c_x = cx_arr[y]
            pocket = 0.5 + 0.5 * math.sin(ny * math.pi * 5.2 + seed)
            half_crack = (0.50 + pocket * (1.25 if wide_pockets else 0.90)) * (0.70 + 0.55 * hash2(y, 23, seed + 51))
            if hash2(y, 31, seed + 52) < 0.12:
                half_crack *= 0.28

            for x in range(w):
                dx = abs((x + 0.5) - c_x)
                branch_hit = False
                if y % 4 in (1, 2) and dx < half_crack + 2.4:
                    b_dir = 1.0 if ((y // 4) & 1) else -1.0
                    if ((x + 0.5) - c_x) * b_dir > 0 and hash2(x, y, seed + 57) > 0.38:
                        branch_hit = True

                if dx <= half_crack:
                    core_t = 1.0 - (dx / max(0.35, half_crack)) * 0.52
                    set_glow(x0 + x, y0 + y, min(1.0, core_t * (0.86 + 0.24 * pocket)), jitter_seed=seed + 60)
                elif dx <= half_crack + 1.45 or branch_hit:
                    bleed_t = max(0.0, 1.0 - (dx - half_crack) / 1.65) * (0.62 if branch_hit else 0.44)
                    if hash2(x, y, seed + 63) > 0.22:
                        set_glow(x0 + x, y0 + y, bleed_t, jitter_seed=seed + 65)

    # ==================== 1. TOÀN BỘ GIÁP VẢY BAZAN HỮU CƠ CỦA BOSS (0 VIỀN THẲNG 1px!) ====================
    fill_boss_basalt_scales("OBS_DARK",         brightness=-0.16, seed=11)
    fill_boss_basalt_scales("OBS_PLATE",        brightness=+0.02, seed=12)
    fill_boss_basalt_scales("OBS_EDGE",         brightness=+0.16, seed=13)
    fill_boss_basalt_scales("HELM_DOME",        brightness=+0.04, seed=21)
    fill_boss_basalt_scales("HELM_SIDE",        brightness=+0.00, seed=22)
    fill_boss_basalt_scales("HELM_BROW_V",      brightness=+0.10, seed=23)
    fill_boss_basalt_scales("HELM_CHEEK",       brightness=+0.06, seed=24)
    fill_boss_basalt_scales("HELM_BACK_PLATE",  brightness=+0.00, seed=25)
    fill_boss_basalt_scales("CHEST_BACK_PLATE", brightness=+0.00, sea_edge_hint=True, seed=26)
    fill_boss_basalt_scales("PAULDRON_BLADE_1", brightness=+0.06, sea_edge_hint=True, seed=27)
    fill_boss_basalt_scales("PAULDRON_BLADE_2", brightness=+0.04, sea_edge_hint=True, seed=28)
    fill_boss_basalt_scales("VAMBRACE_SIDE",    brightness=+0.02, seed=29)
    fill_boss_basalt_scales("BICEP_SCALE",      brightness=-0.04, seed=30)
    fill_boss_basalt_scales("THIGH_SCALE",      brightness=-0.04, seed=31)
    fill_boss_basalt_scales("KNEE_SHIELD",      brightness=+0.08, sea_edge_hint=True, seed=32)
    fill_boss_basalt_scales("GREAVE_SIDE",      brightness=+0.02, seed=33)

    # 2 tấm tà hông mỏng vát chéo (`HIP_TASSET_SLIM`): vảy bazan trên chuyển răng cưa hữu cơ xuống vảy xanh biển boss!
    fill_boss_basalt_scales("HIP_TASSET_SLIM", brightness=+0.04, sea_edge_hint=False, seed=34)
    x0, y0, w, h = REG["HIP_TASSET_SLIM"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            split_y = 0.42 + (hash2(x, 3, 35) - 0.5) * 0.16
            if ny > split_y:
                t_s = (ny - split_y) / max(0.2, 1.0 - split_y)
                row_rib = -0.16 if (y % 4 == 0) else 0.0
                diff[y0 + y, x0 + x] = pick_dither(GILL_PAL[1:6], 0.25 + t_s * 0.58 + row_rib, x, y, 36, rough=0.30)

    # Khớp tối, đế ủng & ống tay lót vảy bazan thô
    for key, sd in (("SHADOW_JOINT", 38), ("BOOT_SOLE", 39), ("ARM_SLEEVE", 40)):
        fill_boss_basalt_scales(key, brightness=-0.20 if key != "ARM_SLEEVE" else -0.12, seed=sd)

    # ==================== 2. MẢNG XANH BIỂN BOSS & ĐAI VẢY BỤNG CHIA ĐỐT ====================
    fill_boss_sea_hide("SEA_FABRIC",      bright=False, seed=51)
    fill_boss_sea_hide("SEA_BRIGHT",      bright=True,  seed=52)
    fill_boss_sea_hide("THIGH_INNER_SEA", bright=False, seed=53)

    # Đai eo (`WAIST_SASH_SEA`) dùng vảy rồng biển xếp chồng cong sâu màu xanh biển đậm boss (0 thanh xanh phẳng!).
    x0, y0, w, h = REG["WAIST_SASH_SEA"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            # Vảy rồng biển chữ U xếp lớp đậm sâu (#0E3048 khe -> #0A6894/#0A80B5 thân -> #2CD4F8 vảy gồ)
            row_i = int(y // 3.5)
            col_f = (x + (row_i & 1) * 2.4) / 4.8
            lx = (col_f - math.floor(col_f)) - 0.5
            ly = ((y % 3.5) / 3.5)
            u_r = math.hypot(lx * 1.45, max(0.0, ly - 0.15) * 1.15)
            mottle = (smooth_noise2(x / 4.5, y / 3.5, 58) - 0.5) * 0.36
            if u_r > 0.80:
                diff[y0 + y, x0 + x] = pick_dither(BASALT_PAL[:3], 0.35 + mottle, x, y, 59, rough=0.30)
            else:
                v_w = 0.28 + (1.0 - u_r * 0.85) * 0.48 + mottle - abs(ny - 0.5) * 0.35
                diff[y0 + y, x0 + x] = pick_dither(GILL_PAL[:5], v_w, x, y, 60, rough=0.30)

    # ==================== 3. SỪNG, NGÀM XƯƠNG NGỰC & 3 MÓNG VUỐT QUÁI THÚ HỮU CƠ ====================
    fill_monster_ivory("IVORY_BASE",      root_scale_blend=False, tip_glow=False, bright_boost=-0.04, seed=61)
    fill_monster_ivory("IVORY_BRIGHT",    root_scale_blend=False, tip_glow=False, bright_boost=+0.12, seed=62)
    fill_monster_ivory("IVORY_HORN_ROOT", root_scale_blend=True,  tip_glow=False, bright_boost=-0.06, seed=63)
    fill_monster_ivory("IVORY_HORN_TIP",  root_scale_blend=False, tip_glow=True,  bright_boost=+0.14, seed=64)
    fill_monster_ivory("IVORY_CLAW",      root_scale_blend=True,  tip_glow=True,  bright_boost=+0.02, seed=65)

    # ==================== 4. `_glowmask.png` VẾT NỨT NĂNG LƯỢNG HỮU CƠ + TINH THỂ NGỰC TỎA RẠN VẢY ====================
    # (a) Nền ngực vảy bazan thô có vết nứt năng lượng lởm chởm tỏa ra quanh Tinh Thể lớn (lấy cảm hứng tile `(0..128, 384..512)` của boss!)
    fill_boss_basalt_scales("CHEST_CAVITY", brightness=-0.04, seed=71)
    x0, y0, w, h = REG["CHEST_CAVITY"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            ang = math.atan2(ny - 0.38, nx - 0.50)
            ray_jag = 0.22 * math.sin(ang * 7.0) + (hash2(x, y, 72) - 0.5) * 0.28
            d_core = math.hypot((nx - 0.50) / 0.36, (ny - 0.38) / 0.32) + ray_jag * 0.25
            if d_core < 1.15:
                set_glow(x0 + x, y0 + y, max(0.0, 0.96 - d_core * 0.82), jitter_seed=73)

    # Lõi Tinh Thể đa diện dither pixel sắc nét (0 airbrush mịn!)
    for key, g_min, g_max, sd in (
        ("CORE_CRYSTAL_OUT", 0.42, 0.88, 76),
        ("CORE_CRYSTAL_MID", 0.72, 0.98, 77),
        ("CORE_CRYSTAL_HOT", 0.90, 1.00, 78),
    ):
        x0, y0, w, h = REG[key]
        for y in range(h):
            for x in range(w):
                d = math.hypot(abs((x + 0.5) / w - 0.5) * 1.75, abs((y + 0.5) / h - 0.5) * 1.55)
                facet = (hash2(x // 2, y // 2, sd) - 0.5) * 0.16
                diff[y0 + y, x0 + x] = pick_dither(GILL_PAL[2:], 0.85 - d * 0.45 + facet, x, y, sd + 1, rough=0.22)
                set_glow(x0 + x, y0 + y, max(0.30, g_max - d * (g_max - g_min) + facet), jitter_seed=sd + 2)

    # (b) VẾT NỨT NĂNG LƯỢNG HỮU CƠ KHÔNG ĐỀU Ở BAO TAY, ỐNG CHÂN & SỐNG GÁY MŨ (PHÁ VỠ HOÀN TOÀN ĐƯỜNG THẲNG CỨNG!)
    paint_organic_energy_crack("VAMBRACE_SLIT",   seed=81, wide_pockets=True,  narrow_spine=False)
    paint_organic_energy_crack("GREAVE_SLIT",     seed=82, wide_pockets=True,  narrow_spine=False)
    paint_organic_energy_crack("NAPE_SPINE_GLOW", seed=83, wide_pockets=False, narrow_spine=True)
    # Rỉ ánh sáng khe vảy mảnh lởm chởm từ sống gáy sang 2 bên `HELM_BACK_PLATE` để hòa quyện tự nhiên vào nền vảy bazan!
    xb, yb, wb, hb = REG["HELM_BACK_PLATE"]
    for py in range(2, hb - 2):
        ny = (py + 0.5) / hb
        if 0.14 < ny < 0.86 and (py % 5 in (1, 2)):
            for side in (-1, 1):
                reach = int(round(1.5 + hash2(py, side + 3, 84) * 2.5))
                for step_x in range(1, reach + 1):
                    px = int(wb // 2 + side * step_x)
                    if 0 <= px < wb and hash2(px, py, 85) > 0.35:
                        set_glow(xb + px, yb + py, max(0.18, 0.52 - step_x * 0.14), jitter_seed=86)

    # (c) Mắt mũ phát sáng rực
    x0, y0, w, h = REG["HYDRA_EYE"]
    for y in range(h):
        for x in range(w):
            d = math.hypot(abs((x + 0.5) / w - 0.5) * 1.65, abs((y + 0.5) / h - 0.5) * 2.10)
            diff[y0 + y, x0 + x] = (*C_ABYSS, 255)
            set_glow(x0 + x, y0 + y, max(0.0, 1.08 - d * 0.90), jitter_seed=85)

    # ==================== 5. CỔ VÂY & MANG MŨ (NÉT MÀNG MANG PIXEL XƯỚC RÁCH CỦA BOSS!) ====================
    paint_boss_gill_membrane("COLLAR_FIN_L", "COLLAR_FIN_R", ray_count=4, is_collar=True)
    paint_boss_gill_membrane("HELM_GILL_L",  "HELM_GILL_R",  ray_count=4, is_collar=False)

    # ==================== 6. ÁO CHOÀNG THỦY VƯƠNG XẺ ĐÔI 3 ĐOẠN (NÉT VỆT XƯỚC MÀNG MANG BOSS + GẤU RÁCH NHAM NHỞ!) ====================
    def paint_boss_gill_cape(key: str, seg_idx: int):
        x0, y0, w, h = REG[key]
        for py in range(h):
            ny = (py + 0.5) / h
            gy = (seg_idx + ny) / 3.0  # 0 = vai trên, 1 = đuôi rách dưới cùng
            for px in range(w):
                nx = (px + 0.5) / w
                dx = abs(nx - 0.50)

                # Rìa ngoài & rãnh xẻ đôi lởm chởm tự nhiên theo vệt pixel (0 đường kẻ thẳng tắp!)
                side_jag = (hash2(py + seg_idx * 40, 5, 161) - 0.5) * 0.045
                if seg_idx == 0:
                    half_w = 0.45 + ny * 0.04 + side_jag
                    split_w = 0.0
                    bot_lim = 1.0
                elif seg_idx == 1:
                    half_w = 0.48 + side_jag
                    split_w = max(0.0, (ny - 0.50) / 0.50) * 0.095 + (side_jag * 0.6 if ny > 0.52 else 0.0)
                    bot_lim = 1.0
                else:
                    half_w = 0.49 - ny * 0.03 + side_jag
                    split_w = 0.095 + ny * 0.18 + side_jag * 0.5
                    # Gấu áo cắt alpha RÁCH RĂNG CƯA NHAM NHỞ TỰ NHIÊN theo từng cụm vây rách (giống màng mang boss!)
                    col_tooth = (smooth_noise2(px / 2.2, 3.0, 165) - 0.45) * 0.36 + (hash2(px, 11, 167) - 0.5) * 0.22
                    arch_tail = 0.85 - abs(dx - 0.33) * 0.42
                    bot_lim = arch_tail + col_tooth

                if dx > half_w or dx < split_w or ny > bot_lim:
                    continue
                if seg_idx == 2 and (bot_lim - ny) < 0.22 and hash2(px, py, 169) < 0.11:
                    continue

                px_noise = hash2(px, py, 175)

                # Vai trên: vảy bazan hữu cơ của boss gối cong xuống bám vào màng áo choàng (KHÔNG kẻ đường thẳng!)
                mantle_edge = 0.22 - dx * 0.16 + 0.06 * math.sin(dx * 26.0) + (hash2(px // 2, 7, 177) - 0.5) * 0.10
                if seg_idx == 0 and ny < mantle_edge:
                    b_n = smooth_noise2(px / 4.0, py / 3.5, 178)
                    diff[y0 + py, x0 + px] = pick_dither(BASALT_PAL, 0.18 + b_n * 0.42 + (px_noise - 0.5) * 0.25, px, py, 178, rough=0.34)
                    continue

                # Vệt cọ hữu cơ xòe nhẹ ra 2 tà đuôi (2-3px painterly bands, XÓA SẠCH hiệu ứng sọc mã vạch 1px!)
                u_flow = (dx - gy * 0.075) * w
                band_brush = (smooth_noise2(u_flow / 2.6, gy * 3.8, 171) - 0.5) * 0.52
                fine_brush = (smooth_noise2(u_flow / 1.35, gy * 8.5, 173) - 0.5) * 0.24

                # Chỉ 3 tia gân xương mảnh uốn cong tự nhiên mỗi nửa áo choàng (mảnh dần về cuối, 0 thanh rào thẳng đứng!)
                vein_u = dx - gy * 0.065
                min_vein_d = min(abs(vein_u - 0.10), abs(vein_u - 0.25), abs(vein_u - 0.39))
                vein_w = 0.015 * (1.0 - gy * 0.52)
                is_rib = (min_vein_d < vein_w and gy < 0.84 and px_noise > 0.16)

                if is_rib:
                    rgb = BASALT_PAL[2] if gy < 0.55 else GILL_PAL[0]
                    alpha = 248
                else:
                    # Tầng sắc chuẩn màng mang boss: Xanh biển sâu (#0A6894/#0A80B5) trên vai -> Xanh ngọc (#0EA5E9/#2CD4F8) ->
                    # Mép đuôi rách loang sáng trắng xanh (#5FF6FF/#E8FFFF) theo vệt cọ hữu cơ!
                    streak_val = 0.26 + gy * 0.46 + band_brush + fine_brush
                    # Hào quang nhẹ dọc sát tia gân tạo chiều sâu màng mang thực thụ
                    if min_vein_d < vein_w * 3.2 and gy < 0.85:
                        streak_val -= 0.12
                    if seg_idx == 2 and (bot_lim - ny) < 0.28:
                        streak_val += (1.0 - max(0.0, bot_lim - ny) / 0.28) * 0.34

                    # Chỉ điểm đốm sáng trắng-xanh tụ theo vệt sáng mạnh (tránh rắc hạt trắng loang lổ!)
                    if streak_val > 0.88 and px_noise > 0.55:
                        rgb = GILL_PAL[7]
                    else:
                        rgb = pick_dither(GILL_PAL[1:], streak_val, px, py, 179, rough=0.24)[:3]

                    alpha = 255
                    if seg_idx == 2 and (bot_lim - ny) < 0.26:
                        f_tip = 1.0 - max(0.0, bot_lim - ny) / 0.26
                        alpha = max(96, min(255, int(round(255 - f_tip * 118 + (px_noise - 0.5) * 28))))
                        if f_tip > 0.22 and px_noise > 0.25:
                            g_c = pick_dither(GILL_PAL[3:], 0.45 + f_tip * 0.52, px, py, 181, rough=0.22)[:3]
                            glow[y0 + py, x0 + px] = (*g_c, max(0, min(200, int(round(44 + f_tip * 145)))))
                    elif streak_val > 0.82 and px_noise > 0.62:
                        glow[y0 + py, x0 + px] = (*GILL_PAL[5], 88)

                diff[y0 + py, x0 + px] = (*rgb, alpha)

    paint_boss_gill_cape("CAPE_UPPER", 0)
    paint_boss_gill_cape("CAPE_MID",   1)
    paint_boss_gill_cape("CAPE_LOWER", 2)

    # ==================== 7. VẠT TRƯỚC CHÂN 2 ĐỐT GỌN NHẸ (`TABARD_FRONT_UP` + `TABARD_FRONT_LOW`) — VẢY BỤNG CHIA ĐỐT BOSS! ====================
    # Trắng xám chia đốt ngang ở giữa (`#E8FFFF/#B4C6C6`) chuyển răng cưa pixel sang xanh ngọc -> xanh biển đậm hai rìa,
    # thu gọn bề rộng thanh thoát & vuốt nhọn tự nhiên ở đầu vạt đoạn dưới!
    def paint_boss_belly_tabard(key: str, seg_idx: int):
        x0, y0, wt, ht = REG[key]
        h_up = REG["TABARD_FRONT_UP"][3]
        h_tot = h_up + REG["TABARD_FRONT_LOW"][3]
        for py in range(ht):
            gy_px = py + (h_up if seg_idx == 1 else 0)
            gy = (gy_px + 0.5) / h_tot  # 0.0 = đai lưng, 1.0 = chóp nhọn vạt trước ngang gối
            # Dáng vạt gọn thanh thoát, vuốt thuôn nhẹ dần từ eo xuống giữa gối
            half_w = 0.44 * (1.0 - gy * 0.14 - max(0.0, gy - 0.58) * 0.42)
            # Chia đốt vảy bụng ngang liên tục qua khớp nối mỗi 5px
            seg_row = gy_px % 5
            is_seg_seam = (seg_row == 0)
            is_seg_hi   = (seg_row in (1, 2))
            for px in range(wt):
                nx = (px + 0.5) / wt
                dx = abs(nx - 0.50)
                if seg_idx == 1:
                    tip_jag = (hash2(px, 13, 191) - 0.5) * 0.09
                    bot_lim = 0.96 - dx * 0.72 + tip_jag
                    ny_seg = (py + 0.5) / ht
                    if dx > half_w or ny_seg > bot_lim:
                        continue
                else:
                    ny_seg = (py + 0.5) / ht
                    bot_lim = 1.0
                    if dx > half_w:
                        continue

                u_x = dx / max(0.10, half_w)  # 0 = chính giữa bụng, 1 = mép ngoài
                teeth = (hash2(px, gy_px, 193) - 0.5) * 0.16 + (hash2(gy_px, 7, 195) - 0.5) * 0.14
                u_j = u_x + teeth

                if u_j < 0.44:
                    if is_seg_seam:
                        rgb = C_BELLY_CREV
                    else:
                        b_n = hash2(px, gy_px, 197)
                        rgb = C_BELLY_WHT if (is_seg_hi and b_n > 0.35) else (C_BELLY_HI if b_n > 0.30 else C_BELLY_MID)
                elif u_j < 0.73:
                    v_c = (0.78 if is_seg_hi else 0.62) - (0.32 if is_seg_seam else 0.0)
                    rgb = pick_dither(GILL_PAL[2:7], v_c, px, gy_px, 199, rough=0.28)[:3]
                    if not is_seg_seam and hash2(px, gy_px, 201) > 0.55:
                        glow[y0 + py, x0 + px] = (*GILL_PAL[5], 82)
                else:
                    v_s = (0.52 if is_seg_hi else 0.36) - (0.30 if is_seg_seam else 0.0) - max(0.0, u_x - 0.80) * 1.4
                    rgb = pick_dither(GILL_PAL[:5], v_s, px, gy_px, 203, rough=0.30)[:3]

                alpha = 255
                if seg_idx == 1 and (bot_lim - ny_seg) < 0.18:
                    ft = 1.0 - max(0.0, bot_lim - ny_seg) / 0.18
                    alpha = max(115, min(255, int(round(255 - ft * 110))))
                    if ft > 0.35 and hash2(px, gy_px, 205) > 0.30:
                        glow[y0 + py, x0 + px] = (*GILL_PAL[4], max(0, min(255, int(round(ft * 140)))))
                diff[y0 + py, x0 + px] = (*rgb, alpha)

    paint_boss_belly_tabard("TABARD_FRONT_UP",  0)
    paint_boss_belly_tabard("TABARD_FRONT_LOW", 1)

    out_diff = ASSETS / "textures" / "armor" / "spirit_hydra_armor.png"
    out_glow = ASSETS / "textures" / "armor" / "spirit_hydra_armor_glowmask.png"
    out_diff.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(diff, mode="RGBA").save(out_diff)
    Image.fromarray(glow, mode="RGBA").save(out_glow)
    glow_px = int((glow[:, :, 3] > 0).sum())
    semi_px = int(((diff[:, :, 3] > 0) & (diff[:, :, 3] < 250)).sum())
    print(f"TEX_ARMOR_OK: 256x256 v14 Boss-Matched Organic Pixel Art (glowPx={glow_px}, translucentPx={semi_px})")
    return diff, glow


def build_item_icons():
    icon_dir = ASSETS / "textures" / "item"
    icon_dir.mkdir(parents=True, exist_ok=True)
    P = {
        ".": (0, 0, 0, 0),
        "0": (10, 15, 24, 255),
        "1": (20, 28, 43, 255),
        "2": (36, 52, 77, 255),
        "s": (18, 102, 133, 255),
        "b": (36, 180, 214, 255),
        "i": (214, 234, 245, 255),
        "c": (102, 247, 255, 255),
        "w": (255, 255, 255, 255),
    }
    icons = {
        # Mũ sừng rồng ngà uốn cong + mang nhỏ xanh biển!
        "spirit_hydra_helmet.png": [
            "c..............c",
            ".i............i.",
            "..i1..1221..1i..",
            "..12122ii22121..",
            ".b12222ii22221b.",
            "sb12c122221c21bs",
            "sb1221.ii.1221bs",
            ".s121..1i..121s.",
            "..121......121..",
            "..11i......i11..",
            "...1s......s1...",
            "....1......1....",
            "................",
            "................",
            "................",
            "................",
        ],
        # Áo ngực tinh thể trắng-xanh lớn ôm ngàm xương ngà chữ V + vai 2 lá xanh biển/ngà!
        "spirit_hydra_chestplate.png": [
            "i..............i",
            "1i2..11..11..2i1",
            "2sb1122cw2211bs2",
            "12s12icwwci21s21",
            ".1212icwwci2121.",
            ".i1122icci2211i.",
            "..11.12ii21.11..",
            ".....11ss11.....",
            ".....1sbb11.....",
            ".....1sbs11.....",
            "......sbs1......",
            "......sbs.......",
            ".......b........",
            "................",
            "................",
            "................",
        ],
        # Quần vảy bazan + dải tà vảy bụng chia đốt trắng bạc-xanh ngọc của boss!
        "spirit_hydra_leggings.png": [
            "................",
            "..111ssssss111..",
            "..122sbiibs221..",
            "..1221bwwb1221..",
            "..s221biib122s..",
            "..s221bwwb122s..",
            "..b221siis122b..",
            "...221bwwb122...",
            "...221.ii.122...",
            "...121.ss.121...",
            "...111....111...",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        # Ủng khe sáng dọc + 3 vuốt ngà trắng xanh!
        "spirit_hydra_boots.png": [
            "................",
            "................",
            "................",
            "..1111....1111..",
            "..12c1....1c21..",
            "..12c1....1c21..",
            "..12s1....1s21..",
            "..sbb1....1bbs..",
            "..1221....1221..",
            ".12221....12221.",
            "122221....122221",
            "i1.i.i....i.i.1i",
            "c..w.c....c.w..c",
            "................",
            "................",
            "................",
        ],
    }
    for fname, rows in icons.items():
        img = np.zeros((16, 16, 4), dtype=np.uint8)
        for y, row in enumerate(rows):
            for x, ch in enumerate(row[:16]):
                img[y, x] = P[ch]
        Image.fromarray(img, mode="RGBA").save(icon_dir / fname)
    print(f"ICONS_OK: Updated 4 Spirit Hydra Armor v14 icons -> {icon_dir}")


def render_6angle_preview(geo, diff, glow):
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    tex = diff.astype(np.float32).copy()
    ga = glow[:, :, 3:4].astype(np.float32) / 255.0
    g_rgb = glow[:, :, :3].astype(np.float32)
    tex[:, :, :3] = np.clip(tex[:, :, :3] * (1.0 - ga * 0.45) + g_rgb * ga * 0.94, 0, 255)
    tex[:, :, 3] = np.maximum(tex[:, :, 3], glow[:, :, 3])
    glow_mask = glow[:, :, 3].astype(np.float32) / 255.0

    face_defs = [
        ("north", [0, 1, 2, 3]), ("south", [5, 4, 7, 6]),
        ("east",  [4, 0, 3, 7]), ("west",  [1, 5, 6, 2]),
        ("up",    [3, 2, 6, 7]), ("down",  [4, 5, 1, 0]),
    ]
    quads = []
    for orig, sz, col in (
        ([-4, 24, -4], [8, 8, 8], (194, 150, 118)),
        ([-3.0, 27.2, -4.06], [1.6, 1.0, 0.1], (255, 255, 255)),
        ([-2.2, 27.2, -4.10], [0.8, 1.0, 0.1], (85, 68, 145)),
        ([+1.4, 27.2, -4.06], [1.6, 1.0, 0.1], (255, 255, 255)),
        ([+1.4, 27.2, -4.10], [0.8, 1.0, 0.1], (85, 68, 145)),
    ):
        ox, oy, oz = orig; sx, sy, sz_ = sz
        c8 = np.array([
            [ox, oy, oz], [ox+sx, oy, oz], [ox+sx, oy+sy, oz], [ox, oy+sy, oz],
            [ox, oy, oz+sz_], [ox+sx, oy, oz+sz_], [ox+sx, oy+sy, oz+sz_], [ox, oy+sy, oz+sz_],
        ], float)
        for _, idxs in face_defs:
            quads.append((c8[idxs], None, col, False))

    for bone in geo["minecraft:geometry"][0]["bones"]:
        for c in bone.get("cubes", []):
            ox, oy, oz = c["origin"]; sx, sy, sz = c["size"]
            c8 = np.array([
                [ox, oy, oz], [ox+sx, oy, oz], [ox+sx, oy+sy, oz], [ox, oy+sy, oz],
                [ox, oy, oz+sz], [ox+sx, oy, oz+sz], [ox+sx, oy+sy, oz+sz], [ox, oy+sy, oz+sz],
            ], float)
            if "rotation" in c:
                piv = np.array(c["pivot"], float)
                R = bedrock_rot_matrix(c["rotation"])
                c8 = ((c8 - piv) @ R.T) + piv
            uv_map = c.get("uv", {})
            for fname, idxs in face_defs:
                if isinstance(uv_map, dict) and fname in uv_map:
                    fuv = uv_map[fname]
                    if fuv["uv"] == list(REG["EMPTY_TRANS"][:2]):
                        continue
                    is_trans = (fuv["uv"][1] >= 108)
                    quads.append((c8[idxs], fuv, None, is_trans))

    opaque_q = [q for q in quads if not q[3]]
    trans_q  = [q for q in quads if q[3]]

    def render_view(yaw_deg, pitch_deg, center, scale, w=500, h=460):
        ry, rp = math.radians(yaw_deg), math.radians(pitch_deg)
        cy, sy = math.cos(ry), math.sin(ry); cp, sp_ = math.cos(rp), math.sin(rp)
        vm = np.array([[1,0,0],[0,cp,-sp_],[0,sp_,cp]], float) @ np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]], float)
        ctr = np.array(center, float)
        fb = np.full((h, w, 3), (15, 20, 29), dtype=np.float32)
        zb = np.full((h, w), -1e9, dtype=np.float32)
        ld = np.array([-0.34, 0.78, -0.52], float); ld /= np.linalg.norm(ld)

        def draw_list(qlist, is_trans_pass):
            items = [(float(((pts3 - ctr) @ vm.T)[:, 2].mean()), (pts3 - ctr) @ vm.T, fuv, solid) for pts3, fuv, solid, _ in qlist]
            if is_trans_pass:
                items.sort(key=lambda it: it[0], reverse=True)
            for _, vp, fuv, solid in items:
                n = np.cross(vp[1] - vp[0], vp[2] - vp[0])
                nl = np.linalg.norm(n)
                if nl < 1e-6: continue
                n /= nl
                sh = 0.50 + 0.50 * max(0.0, abs(float(np.dot(n, ld))))
                sp = np.stack([w * 0.5 + vp[:, 0] * scale, h * 0.52 - vp[:, 1] * scale, -vp[:, 2]], axis=1)
                uvs = [(fuv["uv"][0], fuv["uv"][1] + fuv["uv_size"][1]), (fuv["uv"][0] + fuv["uv_size"][0], fuv["uv"][1] + fuv["uv_size"][1]),
                       (fuv["uv"][0] + fuv["uv_size"][0], fuv["uv"][1]), (fuv["uv"][0], fuv["uv"][1])] if fuv is not None else None
                for a, b, c_i in ((0, 1, 2), (0, 2, 3)):
                    p0, p1, p2 = sp[a], sp[b], sp[c_i]
                    mnx, mxx = max(0, int(math.floor(min(p0[0], p1[0], p2[0])))), min(w - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
                    mny, mxy = max(0, int(math.floor(min(p0[1], p1[1], p2[1])))), min(h - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
                    if mnx > mxx or mny > mxy: continue
                    area = (p1[0] - p0[0]) * (p2[1] - p0[1]) - (p2[0] - p0[0]) * (p1[1] - p0[1])
                    if abs(area) < 1e-4: continue
                    inv = 1.0 / area
                    gx, gy = np.meshgrid(np.arange(mnx, mxx + 1, dtype=np.float32) + 0.5, np.arange(mny, mxy + 1, dtype=np.float32) + 0.5)
                    w0 = ((p1[0] - gx) * (p2[1] - gy) - (p2[0] - gx) * (p1[1] - gy)) * inv
                    w1 = ((p2[0] - gx) * (p0[1] - gy) - (p0[0] - gx) * (p2[1] - gy)) * inv
                    w2 = 1.0 - w0 - w1
                    ins = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                    if not np.any(ins): continue
                    z = w0 * p0[2] + w1 * p1[2] + w2 * p2[2]
                    sz_buf = zb[mny:mxy + 1, mnx:mxx + 1]
                    cand = ins & (z > sz_buf)
                    if not np.any(cand): continue
                    cy, cx = np.where(cand)
                    if solid is not None:
                        sz_buf[cy, cx] = z[cy, cx]
                        fb[mny + cy, mnx + cx] = np.clip(np.array(solid, float) * sh, 0, 255)
                    else:
                        uv0, uv1, uv2 = uvs[a], uvs[b], uvs[c_i]
                        u = np.clip((w0[cand] * uv0[0] + w1[cand] * uv1[0] + w2[cand] * uv2[0]).astype(np.int32), 0, TEX_W - 1)
                        v = np.clip((w0[cand] * uv0[1] + w1[cand] * uv1[1] + w2[cand] * uv2[1]).astype(np.int32), 0, TEX_H - 1)
                        al = tex[v, u, 3]
                        vis = al >= 30.0
                        if not np.any(vis): continue
                        cy, cx, u, v, al = cy[vis], cx[vis], u[vis], v[vis], al[vis] / 255.0
                        em = glow_mask[v, u]
                        col = np.clip(tex[v, u, :3] * (sh * (1.0 - em * 0.76) + em * 0.98)[:, None], 0, 255)
                        if not is_trans_pass:
                            sz_buf[cy, cx] = z[cy, cx]
                            fb[mny + cy, mnx + cx] = col
                        else:
                            sz_buf[cy, cx] = np.where(al > 0.94, z[cy, cx], sz_buf[cy, cx])
                            bg = fb[mny + cy, mnx + cx]
                            fb[mny + cy, mnx + cx] = col * al[:, None] + bg * (1.0 - al[:, None])

        draw_list(opaque_q, False)
        draw_list(trans_q, True)
        return Image.fromarray(np.clip(fb, 0, 255).astype(np.uint8))

    views = [
        ("1. FRONT: V-TAPER SILHOUETTE + SLIM ARMS & TASSETS",         0.0,  -6.0, ( 0.0, 18.2,  0.0),  8.8),
        ("2. FRONT 3/4: ATHLETIC V-TAPER + ARM-WAIST GAP",           -36.0,  -8.0, ( 0.0, 16.5,  0.0),  9.8),
        ("3. SIDE PROFILE: SLIM CHEST + RECESSED ABDOMEN + TAIL",    -90.0,  -4.0, ( 0.0, 16.5, +4.0),  8.5),
        ("4. BACK FULL: SWALLOWTAIL CAPE + REAR TAIL + FIN-BLADE",   180.0,  -8.0, ( 0.0, 16.5, +5.5),  8.2),
        ("5. CLOSE-UP 3/4 TORSO: BREASTPLATE -> ABDOMEN -> TASSET",  -32.0,  -8.0, ( 0.0, 15.2, -1.2), 14.0),
        ("6. CLOSE-UP SIDE-3/4: CHEST PROJECTION & FLAT WAIST",      -68.0,  -4.0, ( 0.0, 15.8, -0.5), 14.0),
    ]
    sheet = Image.new("RGB", (500 * 3, 460 * 2), (15, 20, 29))
    draw = ImageDraw.Draw(sheet)
    for idx, (title, yaw, pit, ctr, sc) in enumerate(views):
        im = render_view(yaw, pit, ctr, sc)
        px = (idx % 3) * 500; py = (idx // 3) * 460
        sheet.paste(im, (px, py))
        draw.text((px + 12, py + 10), title, fill=(140, 245, 255))
    out_p = PREVIEWS / "spirit_hydra_armor_preview_v14_organic.png"
    sheet.save(out_p)
    print(f"PREVIEW_OK: {out_p}")


def patch_spirit_hydra_front_torso_textures():
    """
    Chỉnh sửa CỤC BỘ (in-place) CHỈ 8 vùng UV mặt trước thân giữa của `spirit_hydra_armor.png` & `_glowmask.png`:
      - Lõi tinh thể ngực: `CORE_CRYSTAL_OUT`, `CORE_CRYSTAL_MID`, `CORE_CRYSTAL_HOT`, `CHEST_CAVITY`
      - Giáp bụng & eo (`faulds`): `ABDOMEN_CHEVRON`, `ABDOMEN_WING`
      - Tà giữa quần: `TABARD_FRONT_UP`, `TABARD_FRONT_LOW`
    TUYỆT ĐỐI giữ nguyên 100% từng pixel của mũ, sừng, vai, cổ vây, tay, áo choàng, 2 tà hông, ủng và đuôi!
    """
    verify_uv_and_padding()
    diff_path = ASSETS / "textures" / "armor" / "spirit_hydra_armor.png"
    glow_path = ASSETS / "textures" / "armor" / "spirit_hydra_armor_glowmask.png"
    diff_orig = np.array(Image.open(diff_path).convert("RGBA"), dtype=np.uint8)
    glow_orig = np.array(Image.open(glow_path).convert("RGBA"), dtype=np.uint8)
    diff = diff_orig.copy()
    glow = glow_orig.copy()

    ALLOWED_KEYS = (
        "CORE_CRYSTAL_OUT",
        "CORE_CRYSTAL_MID",
        "CORE_CRYSTAL_HOT",
        "CHEST_CAVITY",
        "ABDOMEN_CHEVRON",
        "ABDOMEN_WING",
        "TABARD_FRONT_UP",
        "TABARD_FRONT_LOW",
    )

    def hash2(x, y, seed=17):
        n = (int(x) * 374761393 + int(y) * 668265263 + int(seed) * 1442695041) & 0xFFFFFFFF
        n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
        return ((n ^ (n >> 16)) & 0xFF) / 255.0

    def smooth_noise2(fx: float, fy: float, seed: int = 17) -> float:
        x0 = int(math.floor(fx)); y0 = int(math.floor(fy))
        tx = fx - x0; ty = fy - y0
        ux = tx * tx * (3.0 - 2.0 * tx)
        uy = ty * ty * (3.0 - 2.0 * ty)
        v00 = hash2(x0,     y0,     seed)
        v10 = hash2(x0 + 1, y0,     seed)
        v01 = hash2(x0,     y0 + 1, seed)
        v11 = hash2(x0 + 1, y0 + 1, seed)
        return (v00 * (1.0 - ux) + v10 * ux) * (1.0 - uy) + (v01 * (1.0 - ux) + v11 * ux) * uy

    BAYER2 = ((0.15, 0.65), (0.85, 0.35))

    def pick_dither(pal, val01: float, x: int, y: int, seed: int = 19, rough: float = 0.28):
        n_steps = len(pal) - 1
        jit = (hash2(x, y, seed) - 0.5) * rough + (BAYER2[y & 1][x & 1] - 0.5) * 0.20
        v = max(0.0, min(1.0, val01 + jit))
        idx = int(round(v * n_steps))
        return (*pal[max(0, min(n_steps, idx))], 255)

    # Bảng màu vảy đá bazan đồng bộ 100% với giáp ngực & vai hiện tại (`OBS_PLATE` / `OBS_DARK`)
    BASALT_PAL = [
        ( 11,  14,  22),  # #0B0E16
        ( 21,  24,  32),  # #151820
        ( 25,  29,  46),  # #191D2E
        ( 39,  45,  58),  # #272D3A
        ( 44,  58,  82),  # #2C3A52
        ( 68,  78,  96),  # #444E60
    ]
    C_DEEP_SHADOW = ( 7,  10,  16)  # #070A10 đường bóng tối sâu tách tầng giáp xếp chồng
    C_SLATE_HI    = (45,  66,  89)  # #2D4259 highlight xám xanh trầm ở gờ trên (0 emissive!)

    def paint_basalt_scale_rect(key: str, brightness: float = -0.02, seed: int = 41,
                                scale_w: float = 5.4, scale_h: float = 4.6):
        x0, y0, w, h = REG[key]
        glow[y0:y0 + h, x0:x0 + w] = 0
        for y in range(h):
            ny = (y + 0.5) / h
            for x in range(w):
                nx = (x + 0.5) / w
                base_r = int(math.floor(y / scale_h))
                best_d = 99.0
                best_id = (0, 0)
                under_shadow = 0.0
                for dr in (-1, 0, 1):
                    r = base_r + dr
                    row_off = (r & 1) * (scale_w * 0.50) + (hash2(r, 7, seed) - 0.5) * 1.1
                    c_est = int(math.floor((x - row_off) / scale_w))
                    for dc in (-1, 0, 1):
                        c = c_est + dc
                        cx = (c + 0.5) * scale_w + row_off + (hash2(c, r, seed + 2) - 0.5) * 0.85
                        cy = r * scale_h + (hash2(c + 5, r, seed + 3) - 0.5) * 0.65
                        dx = (x + 0.5 - cx) / (scale_w * 0.56)
                        dy = (y + 0.5 - cy) / (scale_h * 1.24)
                        if dy < -0.05 or dy > 1.22:
                            continue
                        u_rad = math.hypot(dx * (0.95 + max(0.0, dy - 0.20) * 0.35), max(0.0, dy - 0.16) * 1.06)
                        if dr == -1:
                            if u_rad <= 0.96:
                                best_d = u_rad; best_id = (c, r); under_shadow = 0.0; break
                            elif u_rad < 1.18:
                                under_shadow = max(under_shadow, (1.18 - u_rad) / 0.26)
                        else:
                            if best_d > 0.96 and u_rad < best_d:
                                best_d = u_rad; best_id = (c, r)
                    if best_d <= 0.96 and dr == -1:
                        break
                mottle   = (smooth_noise2(x / 5.5, y / 5.5, seed + 13) - 0.5) * 0.40
                tile_var = (hash2(best_id[0] + 17, best_id[1] + 31, seed) - 0.5) * 0.28
                px_grit  = (hash2(x, y, seed + 5) - 0.5) * 0.34
                d_body   = math.hypot((nx - 0.50) * 1.28, (ny - 0.46) * 1.28)
                convex   = max(0.0, 1.0 - d_body * d_body * 0.36)
                if best_d > 0.80:
                    val = 0.05 + max(0.0, px_grit * 0.30)
                else:
                    crown = max(0.0, 1.0 - best_d * 0.85)
                    lip_hi = 0.12 if (0.58 < best_d <= 0.76) else 0.0
                    val = 0.23 + crown * 0.36 + lip_hi + convex * 0.14 + brightness + mottle + tile_var + px_grit * 0.42 - under_shadow * 0.40
                diff[y0 + y, x0 + x] = pick_dither(BASALT_PAL, val, x, y, seed, rough=0.32)

    # ==================== 1. LÕI TINH THỂ NGỰC VÁT CẠNH PHA LÊ SẮC NÉT (`OUT` -> `MID` -> `HOT` NHỎ!) ====================
    # Bảng bậc pha lê sắc nét: viền ngoài xanh biển sâu (#0E5A7A) -> thân xanh ngọc trong (#2CE0FF) -> điểm lõi trắng xanh nhỏ ở tâm!
    C_CRYS_SHADOW = (  8,  58,  82)   # #083A52 bóng sâu mặt vát
    C_CRYS_RIM    = ( 14,  90, 122)   # #0E5A7A viền ngoài xanh biển sâu
    C_CRYS_MID_D  = ( 21, 124, 158)   # #157C9E mặt vát tối trong pha lê
    C_CRYS_MID_L  = ( 28, 168, 204)   # #1CA8CC mặt vát trung gian
    C_CRYS_AQUA   = ( 44, 224, 255)   # #2CE0FF thân pha lê xanh ngọc trong
    C_CRYS_RIDGE  = (108, 240, 255)   # #6CF0FF gờ bắt sáng cạnh vát pha lê
    C_CRYS_GLINT  = (216, 252, 255)   # #D8FCFF tâm lõi trắng xanh nhỏ gọn
    C_CRYS_PEAK   = (242, 255, 255)   # #F2FFFF điểm sáng hội tụ nhỏ nhất (chỉ vài pixel tâm!)

    # (a) CORE_CRYSTAL_OUT (14x16): Khung vát ngoài xanh biển sâu #0E5A7A (phát sáng dịu, giữ độ sâu viền!)
    x0, y0, w, h = REG["CORE_CRYSTAL_OUT"]
    glow[y0:y0 + h, x0:x0 + w] = 0
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            edge = (x == 0 or x == w - 1 or y == 0 or y == h - 1)
            diag = (nx - 0.5) * 0.9 + (ny - 0.5) * 1.1  # trên-trái sáng hơn, dưới-phải sâu hơn
            if edge:
                rgb = C_CRYS_SHADOW if diag > 0.1 else C_CRYS_RIM
                ga = 82
                g_rgb = C_CRYS_RIM
            elif diag < -0.22:
                rgb = C_CRYS_MID_L if (x + y) % 3 != 0 else C_CRYS_MID_D
                ga = 132
                g_rgb = C_CRYS_MID_L
            elif diag < 0.20:
                rgb = C_CRYS_MID_D if hash2(x, y, 301) > 0.30 else C_CRYS_RIM
                ga = 112
                g_rgb = C_CRYS_MID_D
            else:
                rgb = C_CRYS_RIM if hash2(x, y, 302) > 0.35 else C_CRYS_SHADOW
                ga = 88
                g_rgb = C_CRYS_RIM
            diff[y0 + y, x0 + x] = (*rgb, 255)
            glow[y0 + y, x0 + x] = (*g_rgb, ga)

    # (b) CORE_CRYSTAL_MID (12x16): Thân pha lê xanh ngọc trong (#0E5A7A viền -> #2CE0FF các mặt vát cạnh sắc nét, 0 trắng bệt!)
    x0, y0, w, h = REG["CORE_CRYSTAL_MID"]
    glow[y0:y0 + h, x0:x0 + w] = 0
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            ux = abs(nx - 0.50) * 2.0
            uy = abs(ny - 0.46) * 2.0
            on_rim = (x == 0 or x == w - 1 or y == 0 or y == h - 1)
            # Cắt 4 mặt vát chéo sắc cạnh giống viên đá quý chữ V
            facet_diag = (nx - 0.50) * 1.05 + (ny - 0.46) * 0.95
            on_ridge = (abs(abs(nx - 0.50) - abs(ny - 0.46) * 0.72) < 0.085 and ux > 0.14 and ux < 0.78)
            if on_rim:
                rgb = C_CRYS_RIM
                g_rgb = C_CRYS_RIM
                ga = 98
            elif on_ridge and facet_diag < 0.15:
                rgb = C_CRYS_RIDGE
                g_rgb = C_CRYS_RIDGE
                ga = 216
            elif ux < 0.42 and uy < 0.52:
                # Lõi trong suốt xanh ngọc trong #2CE0FF (để tâm trắng nhỏ dành riêng cho CORE_CRYSTAL_HOT!)
                rgb = C_CRYS_AQUA if (facet_diag < 0.18) else C_CRYS_MID_L
                g_rgb = C_CRYS_AQUA
                ga = 204 if (facet_diag < 0.18) else 182
            elif facet_diag < -0.14:
                rgb = C_CRYS_AQUA if hash2(x, y, 311) > 0.25 else C_CRYS_MID_L
                g_rgb = C_CRYS_AQUA
                ga = 192
            elif facet_diag < 0.24:
                rgb = C_CRYS_MID_L if hash2(x, y, 312) > 0.30 else C_CRYS_MID_D
                g_rgb = C_CRYS_MID_L
                ga = 166
            else:
                rgb = C_CRYS_MID_D if hash2(x, y, 313) > 0.32 else C_CRYS_RIM
                g_rgb = C_CRYS_MID_D
                ga = 136
            diff[y0 + y, x0 + x] = (*rgb, 255)
            glow[y0 + y, x0 + x] = (*g_rgb, ga)

    # (c) CORE_CRYSTAL_HOT (10x14): Viên tâm pha lê nhỏ — hòa mượt vào thân xanh ngọc `#2CE0FF` -> ĐÚNG 1 điểm lõi trắng xanh nhỏ ở tâm!
    x0, y0, w, h = REG["CORE_CRYSTAL_HOT"]
    glow[y0:y0 + h, x0:x0 + w] = 0
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            ux = abs(nx - 0.50) * 2.0
            uy = abs(ny - 0.48) * 2.0
            d_dia = ux * 0.95 + uy * 0.90  # khoảng cách hình thoi vát cạnh sắc nét!
            on_rim = (x == 0 or x == w - 1 or y == 0 or y == h - 1)
            if on_rim:
                # Hòa mượt bằng xanh ngọc trong (#2CE0FF / #1CA8CC), KHÔNG tạo viền đen cắt giữa thân pha lê!
                rgb = C_CRYS_MID_L if (nx + ny > 1.08) else C_CRYS_AQUA
                g_rgb = C_CRYS_MID_L if (nx + ny > 1.08) else C_CRYS_AQUA
                ga = 186
            elif d_dia < 0.28:
                # Chỉ đúng ~5-6 pixel ở chính tâm là điểm trắng xanh rực tạo chiều sâu đá quý!
                rgb = C_CRYS_PEAK
                g_rgb = C_CRYS_PEAK
                ga = 242
            elif d_dia < 0.52:
                rgb = C_CRYS_GLINT if (nx + ny < 1.04) else C_CRYS_RIDGE
                g_rgb = C_CRYS_GLINT if (nx + ny < 1.04) else C_CRYS_RIDGE
                ga = 224
            elif d_dia < 0.92:
                rgb = C_CRYS_AQUA if (nx + ny < 1.08) else C_CRYS_MID_L
                g_rgb = C_CRYS_AQUA
                ga = 200 if (nx + ny < 1.08) else 184
            else:
                rgb = C_CRYS_MID_L
                g_rgb = C_CRYS_MID_L
                ga = 178
            diff[y0 + y, x0 + x] = (*rgb, 255)
            glow[y0 + y, x0 + x] = (*g_rgb, ga)

    # (d) CHEST_CAVITY (24x28): Nền hốc ngực vảy bazan tối + quầng xanh biển sâu gọn quanh lõi chữ V (KHÔNG rò sáng xuống bụng!)
    paint_basalt_scale_rect("CHEST_CAVITY", brightness=-0.06, seed=71)
    x0, y0, w, h = REG["CHEST_CAVITY"]
    for y in range(h):
        ny = (y + 0.5) / h
        if ny > 0.54:
            continue  # Tuyệt đối không rò ánh sáng xuống nửa dưới bụng!
        for x in range(w):
            nx = (x + 0.5) / w
            # Dáng chữ V thuôn nhỏ dần từ trên xuống đáy hốc ngực (`ny = 0.50`)
            v_width = max(0.06, 0.24 - max(0.0, ny - 0.18) * 0.42)
            d_v = math.hypot((nx - 0.50) / v_width, (ny - 0.32) / 0.20)
            if d_v < 1.05:
                s = max(0.0, 1.0 - d_v / 1.05)
                ga = int(round(32 + s * 86))
                g_rgb = C_CRYS_MID_L if s > 0.55 else C_CRYS_RIM
                glow[y0 + y, x0 + x] = (*g_rgb, ga)
                cur = diff[y0 + y, x0 + x, :3].astype(np.float32)
                blend = 0.28 * s
                diff[y0 + y, x0 + x, :3] = np.clip(cur * (1.0 - blend) + np.array(g_rgb, dtype=np.float32) * blend, 0, 255).astype(np.uint8)

    # ==================== 2. GIÁP BỤNG & EO (`ABDOMEN_CHEVRON` + `ABDOMEN_WING`) — VẢY BAZAN TỐI TỰ NHIÊN (0 KHÓA KÉO, 0 VIỀN XANH DƯƠNG PHẲNG!) ====================
    # (a) ABDOMEN_CHEVRON (28x28): đồng bộ 100% mật độ vảy bazan với ngực/vai + bóng sâu `#070A10` dưới mép xếp chồng + highlight trầm `#2D4259` gờ trên!
    paint_basalt_scale_rect("ABDOMEN_CHEVRON", brightness=-0.02, seed=211)
    x0, y0, w, h = REG["ABDOMEN_CHEVRON"]
    for y in range(h):
        ny = (y + 0.5) / h
        for x in range(w):
            nx = (x + 0.5) / w
            dx = abs(nx - 0.50) * 2.0  # 0 ở giữa, 1 ở 2 bên mép
            # Gờ trên vát chữ V nhẹ nhận ánh sáng xám xanh trầm `#2D4259` (ngắt đoạn tự nhiên theo hạt vảy, KHÔNG vẽ đường kẻ cứng!)
            top_v = 0.08 + (1.0 - dx) * 0.08
            if abs(ny - top_v) < 0.055 and hash2(x, y, 213) > 0.24:
                diff[y0 + y, x0 + x] = (*C_SLATE_HI, 255)
            # Nếp V chồng lớp phía dưới tách tầng bằng đường bóng tối sâu `#070A10` (mép dưới + vệt bóng chữ V 2px)
            bot_v = 0.88 - dx * 0.14
            if (ny >= bot_v) or (y >= h - 2):
                diff[y0 + y, x0 + x] = (*C_DEEP_SHADOW, 255)
            elif ny >= bot_v - 0.065 and hash2(x, y, 215) > 0.30:
                # Viền vảy ngay trên bóng đổ giữ ánh xám xanh trầm nhẹ cho nổi khối tầng chữ V
                diff[y0 + y, x0 + x] = (*C_SLATE_HI, 255)
    # Bảo đảm 100% không phát sáng
    glow[y0:y0 + h, x0:x0 + w] = 0

    # (b) ABDOMEN_WING (22x16): cánh giáp bụng & eo (`faulds`) đồng bộ mật độ vảy bazan + bóng tối `#070A10` dưới mép + highlight `#2D4259` gờ trên!
    paint_basalt_scale_rect("ABDOMEN_WING", brightness=-0.02, seed=221)
    x0, y0, w, h = REG["ABDOMEN_WING"]
    for y in range(h):
        for x in range(w):
            if y == 0 or (y == 1 and hash2(x, y, 223) > 0.34):
                diff[y0 + y, x0 + x] = (*C_SLATE_HI, 255)
            elif y >= h - 2 or (y == h - 3 and hash2(x, y, 225) > 0.55):
                diff[y0 + y, x0 + x] = (*C_DEEP_SHADOW, 255)
            elif y == h - 3 and hash2(x, y, 226) > 0.45:
                diff[y0 + y, x0 + x] = (*BASALT_PAL[4], 255)
    glow[y0:y0 + h, x0:x0 + w] = 0

    # ==================== 3. TÀ GIỮA QUẦN (`TABARD_FRONT_UP` + `TABARD_FRONT_LOW`) — TỐI GIẢN 0 PHÁT SÁNG, CHUYỂN SẮC PIXEL THÔ ====================
    # Vảy đen xanh (`#101A29`) ở phần gốc trên -> chuyển sắc pixel thô xuống xanh biển trầm (`#134863` -> `#1C6E8C`) ở mũi tà hơi xước nhẹ!
    TABARD_DARK_PAL = [
        (  7,  10,  16),  # #070A10 khe bóng sâu dưới mũi eo
        ( 12,  20,  33),  # #0C1421 khe vảy đen xanh
        ( 16,  26,  41),  # #101A29 vảy đen xanh chủ đạo phần gốc trên
        ( 22,  37,  56),  # #162538 đỉnh vảy đen xanh trầm
    ]
    TABARD_SEA_PAL = [
        ( 16,  26,  41),  # #101A29 gốc tối chuyển tiếp
        ( 17,  48,  72),  # #113048 trung gian đậm
        ( 19,  72,  99),  # #134863 xanh biển trầm
        ( 24,  91, 120),  # #185B78 xanh biển sâu
        ( 28, 110, 140),  # #1C6E8C mũi tà xanh biển trầm đồng bộ áo choàng & tà hông
        ( 35, 124, 154),  # #237C9A điểm xước pixel rìa chóp (KHÔNG neon, KHÔNG emissive!)
    ]

    h_up = REG["TABARD_FRONT_UP"][3]
    h_tot = h_up + REG["TABARD_FRONT_LOW"][3]
    for seg_idx, key in enumerate(("TABARD_FRONT_UP", "TABARD_FRONT_LOW")):
        x0, y0, wt, ht = REG[key]
        diff[y0:y0 + ht, x0:x0 + wt] = 0
        glow[y0:y0 + ht, x0:x0 + wt] = 0
        for py in range(ht):
            gy_px = py + (h_up if seg_idx == 1 else 0)
            gy = (gy_px + 0.5) / h_tot  # 0.0 = gốc trên dưới eo, 1.0 = chóp nhọn
            ny_seg = (py + 0.5) / ht
            half_w = 0.44 * (1.0 - gy * 0.14 - max(0.0, gy - 0.56) * 0.42)
            for px in range(wt):
                nx = (px + 0.5) / wt
                dx = abs(nx - 0.50)
                # Rìa bên hơi xước nhẹ tự nhiên ở phần dưới (đồng bộ áo choàng & 2 tà hông!)
                side_fray = (hash2(gy_px, 7, 241) - 0.5) * (0.025 if gy < 0.55 else 0.060)
                eff_hw = half_w + side_fray
                if seg_idx == 1:
                    tip_jag = (hash2(px, 13, 243) - 0.5) * 0.08
                    bot_lim = 0.94 - dx * 0.86 + tip_jag
                    if dx > eff_hw or ny_seg > bot_lim:
                        continue
                    # Vết xước rách nhẹ tự nhiên sát rìa chóp nhọn (giữ mũi chóp vững 2-3px, tránh kim nhọn 1px!)
                    dist_tip = bot_lim - ny_seg
                    if dist_tip < 0.09 and dx > 0.06 and hash2(px, py, 245) < 0.18:
                        continue
                else:
                    bot_lim = 1.0
                    dist_tip = 1.0
                    if dx > eff_hw:
                        continue

                u_x = dx / max(0.10, eff_hw)
                # Hạt vảy chữ U thô ở nửa trên + vệt cọ dọc thô phần đuôi tà
                scale_r = gy_px // 4
                scale_c = int((px + (scale_r & 1) * 2.0) // 4)
                sx_loc = ((px + (scale_r & 1) * 2.0) % 4) / 4.0 - 0.5
                sy_loc = (gy_px % 4) / 4.0
                is_scale_seam = (math.hypot(sx_loc * 1.45, max(0.0, sy_loc - 0.20) * 1.25) > 0.78)
                v_grain = (hash2(px, gy_px // 2, 247) - 0.5) * 0.24
                mottle = (smooth_noise2(px / 4.2, gy_px / 4.8, 249) - 0.5) * 0.26

                # Ngưỡng chuyển sắc răng cưa pixel thô liền mạch qua khớp nối UP -> LOW từ vảy đen xanh (#101A29) -> xanh biển trầm (#134863 -> #1C6E8C)
                trans_jag = 0.36 + (smooth_noise2(px / 2.6, 2.0, 251) - 0.5) * 0.15 + (hash2(px, gy_px, 252) - 0.5) * 0.12
                if gy < 0.08:
                    # Bóng tối sâu ngay dưới mũi V của tầng giáp eo
                    rgb = C_DEEP_SHADOW if (gy < 0.045 or hash2(px, gy_px, 253) > 0.35) else TABARD_DARK_PAL[1]
                elif gy < trans_jag:
                    # Phần gốc trên: vảy đen xanh #101A29 đồng bộ mật độ hạt vảy
                    sc_val = (0.18 if is_scale_seam else 0.62) + mottle + (hash2(scale_c, scale_r, 254) - 0.5) * 0.24 - u_x * 0.18
                    rgb = pick_dither(TABARD_DARK_PAL, sc_val, px, gy_px, 255, rough=0.30)[:3]
                else:
                    # Phần thân dưới & mũi tà: chuyển sắc pixel thô từ #101A29 -> #134863 -> #1C6E8C (0 phát sáng!)
                    t_sea = max(0.0, min(1.0, (gy - (trans_jag - 0.06)) / max(0.18, 1.0 - (trans_jag - 0.06))))
                    sea_val = 0.20 + t_sea * 0.72 + v_grain + mottle * 0.85 - (0.16 if (is_scale_seam and gy < 0.68) else 0.0) - max(0.0, u_x - 0.76) * 0.55
                    if seg_idx == 1 and dist_tip < 0.16:
                        sea_val += 0.12
                    rgb = pick_dither(TABARD_SEA_PAL, sea_val, px, gy_px, 257, rough=0.32)[:3]

                # Mép ngoài & rìa chóp hơi xước nhẹ (alpha mịn ở vài pixel chóp rách, tuyệt đối không tạo viền sáng!)
                alpha = 255
                if seg_idx == 1 and dist_tip < 0.11:
                    ft = 1.0 - max(0.0, dist_tip) / 0.11
                    alpha = max(145, min(255, int(round(255 - ft * 85 + (hash2(px, py, 259) - 0.5) * 30))))
                diff[y0 + py, x0 + px] = (*rgb, alpha)

    # Xác thực CỨNG: 0 pixel nào ngoài đúng 8 vùng UV mục tiêu bị thay đổi!
    allowed_mask = np.zeros((TEX_H, TEX_W), dtype=bool)
    for k in ALLOWED_KEYS:
        rx, ry, rw, rh = REG[k]
        allowed_mask[ry:ry + rh, rx:rx + rw] = True
    outside_diff_changed = int(np.any(diff != diff_orig, axis=2)[~allowed_mask].sum())
    outside_glow_changed = int(np.any(glow != glow_orig, axis=2)[~allowed_mask].sum())
    assert outside_diff_changed == 0, f"Forbidden diff pixels modified: {outside_diff_changed}"
    assert outside_glow_changed == 0, f"Forbidden glow pixels modified: {outside_glow_changed}"

    Image.fromarray(diff, mode="RGBA").save(diff_path)
    Image.fromarray(glow, mode="RGBA").save(glow_path)
    print(f"TEX_PATCH_OK: 8 front-torso regions updated cleanly (0 pixels touched outside target regions!)")
    return diff, glow


if __name__ == "__main__":
    # GEO-ONLY: TUYỆT ĐỐI KHÔNG chỉnh sửa hay ghi đè bất kỳ file .png nào!
    geo, n_cubes = build_spirit_hydra_armor_geo()
    diff = np.array(Image.open(ASSETS / "textures" / "armor" / "spirit_hydra_armor.png").convert("RGBA"), dtype=np.uint8)
    glow = np.array(Image.open(ASSETS / "textures" / "armor" / "spirit_hydra_armor_glowmask.png").convert("RGBA"), dtype=np.uint8)
    render_6angle_preview(geo, diff, glow)
    print(f"ALL_DONE: Spirit Hydra Armor v17 Athletic V-Taper (GEO-ONLY, {n_cubes} cubes, PNG 100% untouched)")

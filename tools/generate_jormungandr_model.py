#!/usr/bin/env python3
"""
Bộ sinh Model v6 — S-Curve Spine (Xóa góc gập 90° bụng/cổ, phân bổ độ cong qua 6 đốt `body_2(-15°) -> body_1(-22°) ->
neck_1(-25°) -> neck_2(-18°) -> neck_3(-10°) -> head(+90°)`, pivot chính tâm mặt cắt kèm vòng khớp phân giác chống
lòi góc vuông vảy bụng, thân dưới `body_3..tail_tip` uốn sóng S ngang ±8°–10° theo nhóm 4 đốt, mang cổ 3 tầng giọt nước
`Yaw ±18°, Roll ±14°` kèm gai viền thu nhỏ 40% vuốt xuôi ra sau), Texture 1024x1024 fullbright, 24 Animation GeckoLib 4.8.3,
bộ kiểm định Forward Kinematics (FK) & ảnh preview 3D 4 góc nhìn cho Boss Jörmungandr.

Cấu trúc chuỗi xương 2 nhánh xuất phát từ điểm tiếp đất `pivot_center` (bind pose thẳng ngang mượt, 0 góc gập 90°!):
  - Nhánh nâng S-Curve (-Z -> uốn cong +90° mượt):
      `pivot_center -> body_2 (-15°) -> body_1 (-22°) -> chest (0°) -> neck_1 (-25°) -> neck_2 (-18°) -> neck_3 (-10°) -> neck_4 (0°) -> head (+90°)`
      + `jaw` -> `tongue` (lưỡi đỏ thẫm chẻ đôi), `horn_l`, `horn_r`, locator `mouth_venom`
      + Mang cổ 3 tầng vảy giọt nước xếp lớp dọc `neck_4`, `neck_3`, `neck_2` (`hood_upper`, `hood`, `hood_lower`)
  - Nhánh thân dưới bám đất (+Z, uốn sóng S ngang ±8°–10° theo nhóm 4 đốt):
      `pivot_center -> body_3 -> body_4 -> ... -> body_14 -> tail_tip` (kèm locator `tail_tip_fx`)

Chạy: python tools/generate_jormungandr_model.py
"""

import json
import math
import shutil
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
BACKUP_V3_DIR = ROOT / "tools" / "backup_jormungandr_v3"
PREVIEW_DIR = ROOT / "tools" / "preview_jormungandr_v6"

TEX_W = 1024
TEX_H = 1024

NUM_BODY_SEGMENTS = 14
NUM_NECK_SEGMENTS = 4
SPINE_YC = 13.8  # Tâm mặt cắt dọc sống lưng ngang (đáy bụng pivot_center chạm đúng y = 0.0 px!)

# Bảng vùng vật liệu trên atlas 1024x1024: (x0, y0, w, h)
MAT = {
    "SCALE_BACK":     (0,   0,   384, 384),
    "BELLY":          (384, 0,   256, 384),
    "HOOD_MEMBRANE":  (640, 0,   384, 384),
    "HEAD_SCALE":     (0,   384, 256, 256),
    "EYE_SLIT":       (256, 384, 192, 192),
    "FANG_BONE":      (448, 384, 192, 192),
    "MOUTH_RED":      (640, 384, 192, 192),
    "HORN_DARK":      (832, 384, 192, 192),
    "HOOD_RIB":       (0,   640, 256, 192),
    "DORSAL_VEIN":    (256, 640, 256, 192),
    "TAIL_CORE":      (512, 640, 256, 192),
    "LIP_ARMOR":      (768, 640, 256, 192),
    "EYE_SOCKET":     (0,   832, 128, 128),
    "EYE_SLIT_HQ":    (128, 832, 256, 192),
    "HEAD_RIM_PLATE": (384, 832, 256, 192),
    "HORN_SCULPT":    (640, 832, 256, 192),
}


def backup_v3_once() -> None:
    if BACKUP_V3_DIR.exists() and any(BACKUP_V3_DIR.rglob("*.json")):
        return
    files = [
        ASSETS / "geo" / "entity" / "jormungandr.geo.json",
        ASSETS / "animations" / "entity" / "jormungandr.animation.json",
    ]
    copied = 0
    for f in files:
        if f.exists():
            dst = BACKUP_V3_DIR / f.relative_to(ASSETS)
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(f, dst)
            copied += 1
    if copied:
        print(f"BACKUP_V3_OK: {copied} files saved to {BACKUP_V3_DIR}")


def uv_box(mat_key: str, pad: int = 10, sub_u=(0.0, 1.0), sub_v=(0.0, 1.0)) -> dict:
    x0, y0, w, h = MAT[mat_key]
    iw, ih = w - 2 * pad, h - 2 * pad
    ux = int(round(x0 + pad + sub_u[0] * iw))
    uy = int(round(y0 + pad + sub_v[0] * ih))
    uw = max(4, int(round((sub_u[1] - sub_u[0]) * iw)))
    uh = max(4, int(round((sub_v[1] - sub_v[0]) * ih)))
    f = {"uv": [ux, uy], "uv_size": [uw, uh]}
    return {"north": f, "south": f, "east": f, "west": f, "up": f, "down": f}


def make_cube(origin, size, mat: str, rot=None, pivot=None, inflate: float = 0.0,
              top_mat=None, bot_mat=None, front_mat=None, side_mat=None,
              sub_u=(0.0, 1.0), sub_v=(0.0, 1.0)) -> dict:
    ox, oy, oz = float(origin[0]), float(origin[1]), float(origin[2])
    sx, sy, sz = float(size[0]), float(size[1]), float(size[2])
    base = uv_box(mat, sub_u=sub_u, sub_v=sub_v)
    if top_mat:
        base["up"] = uv_box(top_mat)["up"]
    if bot_mat:
        base["down"] = uv_box(bot_mat)["down"]
    if front_mat:
        base["north"] = uv_box(front_mat)["north"]
    if side_mat:
        sf = uv_box(side_mat)["east"]
        base["east"] = sf
        base["west"] = sf

    c = {
        "origin": [round(ox, 3), round(oy, 3), round(oz, 3)],
        "size": [round(sx, 3), round(sy, 3), round(sz, 3)],
        "uv": base,
    }
    if abs(inflate) > 1e-4:
        c["inflate"] = round(float(inflate), 3)
    if rot is not None and any(abs(v) > 1e-4 for v in rot):
        if pivot is None:
            pivot = [ox + sx * 0.5, oy + sy * 0.5, oz + sz * 0.5]
        c["pivot"] = [round(float(pivot[0]), 3), round(float(pivot[1]), 3), round(float(pivot[2]), 3)]
        c["rotation"] = [round(float(rot[0]), 2), round(float(rot[1]), 2), round(float(rot[2]), 2)]
    return c


def mirror_x_cube(c: dict) -> dict:
    ox, oy, oz = c["origin"]
    sx, sy, sz = c["size"]
    m = {
        "origin": [round(-(ox + sx), 3), oy, oz],
        "size": [sx, sy, sz],
        "uv": c["uv"],
    }
    if "inflate" in c:
        m["inflate"] = c["inflate"]
    if "rotation" in c:
        rx, ry, rz = c["rotation"]
        px, py, pz = c["pivot"]
        m["pivot"] = [round(-px, 3), py, pz]
        m["rotation"] = [rx, round(-ry, 2), round(-rz, 2)]
    return m


def mat_rot_geckolib_gl(rx_deg: float, ry_deg: float, rz_deg: float) -> np.ndarray:
    """Ma trận xoay CHÍNH XÁC 1:1 của GeckoLib 4.8.3 trong không gian GL (đã lật X): Rz(+rz) * Ry(-ry) * Rx(-rx)."""
    ax, ay, az = math.radians(-rx_deg), math.radians(-ry_deg), math.radians(rz_deg)
    cx, sx = math.cos(ax), math.sin(ax)
    cy, sy = math.cos(ay), math.sin(ay)
    cz, sz = math.cos(az), math.sin(az)
    Rx = np.array([[1.0, 0.0, 0.0], [0.0, cx, -sx], [0.0, sx, cx]], dtype=np.float64)
    Ry = np.array([[cy, 0.0, sy], [0.0, 1.0, 0.0], [-sy, 0.0, cy]], dtype=np.float64)
    Rz = np.array([[cz, -sz, 0.0], [sz, cz, 0.0], [0.0, 0.0, 1.0]], dtype=np.float64)
    return Rz @ Ry @ Rx


def mat_rot_xyz_bedrock(rx_deg: float, ry_deg: float, rz_deg: float) -> np.ndarray:
    """
    Ma trận xoay CHÍNH XÁC 1:1 trong hệ tọa độ JSON Bedrock (đối ứng chuẩn 100% BakedModelFactory.Builtin + RenderUtil):
    Vì GeckoLib lật x_gl = -x_json trước khi xoay Rz(+rz) * Ry(-ry) * Rx(-rx), nên trong hệ JSON:
      M_json = S_x @ (Rz(+rz) @ Ry(-ry) @ Rx(-rx)) @ S_x = Rz(-rz) @ Ry(+ry) @ Rx(-rx)!
    """
    S = np.diag([-1.0, 1.0, 1.0])
    return S @ mat_rot_geckolib_gl(rx_deg, ry_deg, rz_deg) @ S


def add_tapered_chain(out_list: list, points: list, radii: list, mat: str,
                      overlap: float = 0.85, sub_v_span=(0.0, 1.0)) -> None:
    """
    Dựng chuỗi khối vuốt nhọn liền mạch 100% (sừng, răng nanh) theo ĐÚNG ma trận GeckoLib 4.8.3 (`Rz(-rz)*Ry(+ry)*Rx(-rx)`):
    Với trục cục bộ `+Y`: Ry(+ry) @ Rx(-rx) @ (0,1,0) = (-sin(ry)*sin(rx), cos(rx), -cos(ry)*sin(rx)).
    Đặt rx = -atan2(horiz, uy) (khi đó -sin(rx) = +horiz >= 0) và ry = +atan2(ux, uz) -> khớp vector (b-a) sai số < 1e-4!
    """
    n = len(points) - 1
    for i in range(n):
        a = np.array(points[i], dtype=np.float64)
        b = np.array(points[i + 1], dtype=np.float64)
        vec = b - a
        seg_len = float(np.linalg.norm(vec))
        if seg_len < 1e-4:
            continue
        u = vec / seg_len
        horiz = math.hypot(u[0], u[2])
        rx_deg = -math.degrees(math.atan2(horiz, u[1]))
        ry_deg = math.degrees(math.atan2(u[0], u[2])) if horiz > 1e-5 else 0.0
        rot_deg = [round(rx_deg, 2), round(ry_deg, 2), 0.0]

        # Kiểm định toán học trực tiếp bằng ma trận GeckoLib 1:1 (chống đứt đoạn sừng/nanh tuyệt đối!)
        R_chk = mat_rot_xyz_bedrock(rot_deg[0], rot_deg[1], rot_deg[2])
        u_chk = R_chk @ np.array([0.0, 1.0, 0.0], dtype=np.float64)
        assert float(np.linalg.norm(u_chk - u)) < 0.015, f"add_tapered_chain mismatch: {u_chk} vs {u}"

        w_mid = 0.5 * (radii[i] + radii[i + 1])
        v0 = sub_v_span[0] + (sub_v_span[1] - sub_v_span[0]) * (i / float(n))
        v1 = sub_v_span[0] + (sub_v_span[1] - sub_v_span[0]) * ((i + 1) / float(n))
        out_list.append(make_cube(
            [a[0] - w_mid * 0.5, a[1] - overlap * 0.45, a[2] - w_mid * 0.5],
            [w_mid, seg_len + overlap, w_mid],
            mat,
            rot=rot_deg,
            pivot=a.tolist(),
            sub_v=(v0, v1),
        ))


def mat_4x4_around_pivot(pivot, rot_deg, pos=(0.0, 0.0, 0.0)) -> np.ndarray:
    p = np.array(pivot, dtype=np.float64)
    R = mat_rot_xyz_bedrock(rot_deg[0], rot_deg[1], rot_deg[2])
    M = np.eye(4, dtype=np.float64)
    M[:3, :3] = R
    M[:3, 3] = p - R @ p + np.array([pos[0], pos[1], pos[2]], dtype=np.float64)
    return M


def build_upper_scurve_segment(z_rear: float, seg_len: float, rx: float, ry: float,
                               eps: float, bend_deg: float, y_c: float = SPINE_YC,
                               has_head_ball_cap: bool = False,
                               add_dorsal_spikes: bool = True, spike_depth: float = 2.4) -> list[dict]:
    """
    Xây 1 đốt sống nhánh nâng S-Curve (`body_2`, `body_1`, `neck_1 .. neck_4`) hướng ngang theo trục `-Z`:
      - Điểm gốc xoay (Pivot) đặt chính xác tại TÂM MẶT CẮT NỐI `[0.0, y_c, z_rear]`.
      - Khối thân chính dừng gọn trong khoảng `[z_front .. z_rear]` (KHÔNG nhô vuông 6 px ra ngoài khớp!).
      - Tại mặt cắt khớp `z_rear`, gắn **Vòng Khớp Phân Giác (Bisector Joint Drum + Cầu Vảy Bụng cong)** xoay đúng
        `+bend_deg * 0.5` quanh tâm `[0.0, y_c, z_rear]` -> khi đốt uốn lên `-bend_deg`, cầu nối nằm đúng tiếp tuyến
        phân giác giữa 2 đốt, lấp kín 100% khe hở mặt bụng mà TUYỆT ĐỐI KHÔNG LÒI GÓC VUÔNG vảy bụng!
      - Gai đen sống lưng (+Y, xoay ra sau +Z khi cổ dựng đứng) cắm sâu `2.4 px` vào lõi, vuốt xuôi `-32°`!
    """
    rx_e = rx + eps
    ry_e = ry + eps
    z_front = z_rear - seg_len
    zm = 0.5 * (z_rear + z_front)
    z_pad_f = 0.9
    z_pad_r = 0.9

    cubes = [
        # Lõi bát giác đặc kín dừng gọn sát mặt cắt khớp (chống lòi góc vuông khi uốn cong!)
        make_cube([-rx_e * 0.80, y_c - ry_e * 0.78, z_front - z_pad_f],
                  [rx_e * 1.60, ry_e * 1.56, seg_len + z_pad_f + z_pad_r],
                  "SCALE_BACK", bot_mat="BELLY"),
        # Hai vai lưng vát ±38° (+Y)
        make_cube([rx_e * 0.24, y_c + ry_e * 0.34, z_front - 0.8],
                  [rx_e * 0.65, ry_e * 0.44, seg_len + 1.6],
                  "SCALE_BACK", rot=[0, 0, 38], pivot=[rx_e * 0.56, y_c + ry_e * 0.56, zm]),
        make_cube([-rx_e * 0.89, y_c + ry_e * 0.34, z_front - 0.8],
                  [rx_e * 0.65, ry_e * 0.44, seg_len + 1.6],
                  "SCALE_BACK", rot=[0, 0, -38], pivot=[-rx_e * 0.56, y_c + ry_e * 0.56, zm]),
        # Hai hông tròn
        make_cube([rx_e * 0.73, y_c - ry_e * 0.42, z_front - 0.8],
                  [rx_e * 0.28, ry_e * 0.84, seg_len + 1.6],
                  "SCALE_BACK"),
        make_cube([-rx_e * 1.01, y_c - ry_e * 0.42, z_front - 0.8],
                  [rx_e * 0.28, ry_e * 0.84, seg_len + 1.6],
                  "SCALE_BACK"),
        # Chuyển tiếp hông-bụng vát ±40° (-Y)
        make_cube([rx_e * 0.24, y_c - ry_e * 0.83, z_front - 0.6],
                  [rx_e * 0.64, ry_e * 0.34, seg_len + 1.2],
                  "SCALE_BACK", bot_mat="BELLY", rot=[0, 0, -40], pivot=[rx_e * 0.56, y_c - ry_e * 0.66, zm]),
        make_cube([-rx_e * 0.88, y_c - ry_e * 0.83, z_front - 0.6],
                  [rx_e * 0.64, ry_e * 0.34, seg_len + 1.2],
                  "SCALE_BACK", bot_mat="BELLY", rot=[0, 0, 40], pivot=[-rx_e * 0.56, y_c - ry_e * 0.66, zm]),
        # Giáp sống lưng phẳng bo mượt (+Y) + mạch tím phát sáng mảnh
        make_cube([-rx_e * 0.52, y_c + ry_e * 0.72, z_front - 1.2],
                  [rx_e * 1.04, ry_e * 0.26, seg_len + 2.4],
                  "SCALE_BACK"),
        make_cube([-rx_e * 0.10, y_c + ry_e * 0.90, z_front - 0.8],
                  [rx_e * 0.20, ry_e * 0.12, seg_len + 1.6],
                  "DORSAL_VEIN"),
        # Ba bản vảy bụng ngang nằm GỌN bên trong đốt (cách khớp 1.3 px -> KHÔNG BAO GIỜ lòi góc vuông khi uốn!)
        make_cube([-rx_e * 0.65, y_c - ry_e * 0.97, z_rear - seg_len * 0.34],
                  [rx_e * 1.30, ry_e * 0.24, seg_len * 0.29],
                  "BELLY", sub_v=(0.04, 0.34)),
        make_cube([-rx_e * 0.65, y_c - ry_e * 0.97, z_rear - seg_len * 0.65],
                  [rx_e * 1.30, ry_e * 0.24, seg_len * 0.30],
                  "BELLY", sub_v=(0.34, 0.66)),
        make_cube([-rx_e * 0.65, y_c - ry_e * 0.97, z_front + seg_len * 0.05],
                  [rx_e * 1.30, ry_e * 0.24, seg_len * 0.29],
                  "BELLY", sub_v=(0.66, 0.96)),
    ]

    # --- VÒNG KHỚP PHÂN GIÁC MỀM MẠI TẠI TÂM KHỚP `z_rear` (BISECTOR JOINT COLLAR + VENTRAL BRIDGE) ---
    # Khi đốt xoay nâng `-bend_deg`, vòng khớp có góc cục bộ `+0.5 * bend_deg` sẽ nằm đúng ĐƯỜNG PHÂN GIÁC
    # tiếp tuyến mượt mà giữa 2 đốt, lấp kín 100% khe mở bụng mà KHÔNG tạo cạnh gãy hay góc vuông thò ra!
    half_b = round(bend_deg * 0.5, 2)
    j_len = 7.4 + bend_deg * 0.24
    j_rx = rx * 0.945
    j_ry = ry * 0.945
    jpiv = [0.0, y_c, z_rear]
    cubes.extend([
        # Lõi khớp hình trụ bát giác bo tròn quanh tâm pivot `z_rear`
        make_cube([-j_rx * 0.80, y_c - j_ry * 0.78, z_rear - j_len * 0.5],
                  [j_rx * 1.60, j_ry * 1.56, j_len],
                  "SCALE_BACK", bot_mat="BELLY", rot=[half_b, 0, 0], pivot=jpiv),
        make_cube([j_rx * 0.72, y_c - j_ry * 0.44, z_rear - j_len * 0.46],
                  [j_rx * 0.26, j_ry * 0.88, j_len * 0.92],
                  "SCALE_BACK", rot=[half_b, 0, 0], pivot=jpiv),
        make_cube([-j_rx * 0.98, y_c - j_ry * 0.44, z_rear - j_len * 0.46],
                  [j_rx * 0.26, j_ry * 0.88, j_len * 0.92],
                  "SCALE_BACK", rot=[half_b, 0, 0], pivot=jpiv),
        make_cube([-j_rx * 0.50, y_c + j_ry * 0.70, z_rear - j_len * 0.46],
                  [j_rx * 1.00, j_ry * 0.25, j_len * 0.92],
                  "SCALE_BACK", rot=[half_b, 0, 0], pivot=jpiv),
        # Cầu vảy bụng cong tiếp tuyến (mảnh, ôm sát mặt cong bụng -Y, nối liền 2 đốt 0 khe 0 góc vuông!)
        make_cube([-j_rx * 0.65, y_c - j_ry * 1.00, z_rear - (6.6 + bend_deg * 0.18) * 0.5],
                  [j_rx * 1.30, j_ry * 0.25, 6.6 + bend_deg * 0.18],
                  "BELLY", rot=[half_b, 0, 0], pivot=jpiv, sub_v=(0.35, 0.65)),
    ])

    # Nếu là đốt cổ trên cùng (`neck_4`), thêm chỏm khớp cầu kín ở `z_front` để khi `head` gập +90° luôn liền mạch!
    if has_head_ball_cap:
        hpiv = [0.0, y_c, z_front]
        cubes.extend([
            make_cube([-rx * 0.72, y_c - ry * 0.74, z_front - 5.5],
                      [rx * 1.44, ry * 1.48, 11.0],
                      "SCALE_BACK", bot_mat="BELLY", rot=[-45.0, 0, 0], pivot=hpiv),
            make_cube([-rx * 0.58, y_c - ry * 0.92, z_front - 4.2],
                      [rx * 1.16, ry * 0.26, 8.4],
                      "BELLY", rot=[-45.0, 0, 0], pivot=hpiv, sub_v=(0.35, 0.65)),
        ])

    # Chỉ đặt gai sống lưng gọn trên phần thân (`body_2`, `body_1`); để chuỗi cổ `neck_1..4` mượt liền khối 100% cùng mang cổ (0 gai lơ lửng!)
    if add_dorsal_spikes:
        for k in range(2):
            frac = 0.28 + k * 0.44
            sz = z_rear - seg_len * frac
            sy_base = y_c + ry_e * 0.76 - spike_depth
            sp_len = 4.2 + (1.0 - frac) * 0.8
            cubes.append(make_cube(
                [-1.15, sy_base, sz - 1.4],
                [2.3, sp_len + spike_depth, 2.8],
                "HORN_SCULPT",
                rot=[-32.0, 0.0, 0.0],
                pivot=[0.0, sy_base + spike_depth * 0.5, sz],
            ))
    return cubes


def build_horizontal_body_segment(z_front: float, seg_len: float, rx: float, ry: float,
                                  eps: float, is_pivot: bool = False) -> list[dict]:
    """
    Xây 1 đốt thân nằm ngang bám sát mặt đất (`pivot_center` & `body_3 .. body_14`):
      - Tâm đốt nằm ở `y = ry` (đáy bụng chạm chính xác `y = 0.0 px` trên mặt cỏ!).
      - Riêng `pivot_center`: mặt trước dừng gọn tại `z_front` (0 gờ vuông nhô ra khi `body_2` uốn lên -15°!).
      - Các đốt `body_3..14`: khớp cầu chuyển tiếp gọn tại `z_front` giúp uốn sóng S ngang ±8°–10° cực mượt!
    """
    rx_e = rx + eps
    ry_e = ry + eps
    yc = ry  # bụng dưới chạm y = 0.0!
    z0 = z_front
    zm = z0 + seg_len * 0.5
    front_ov = 0.8 if is_pivot else 3.8
    rear_ov = 1.6 if is_pivot else 2.6

    cubes = [
        # Lõi bát giác đặc kín
        make_cube([-rx_e * 0.82, yc - ry_e * 0.78, z0 - front_ov],
                  [rx_e * 1.64, ry_e * 1.56, seg_len + front_ov + rear_ov],
                  "SCALE_BACK", bot_mat="BELLY"),
        # Hai vai lưng vát ±38°
        make_cube([rx_e * 0.24, yc + ry_e * 0.34, z0 - front_ov * 0.7],
                  [rx_e * 0.66, ry_e * 0.44, seg_len + front_ov * 0.7 + rear_ov * 0.9],
                  "SCALE_BACK", rot=[0, 0, 38], pivot=[rx_e * 0.56, yc + ry_e * 0.56, zm]),
        make_cube([-rx_e * 0.90, yc + ry_e * 0.34, z0 - front_ov * 0.7],
                  [rx_e * 0.66, ry_e * 0.44, seg_len + front_ov * 0.7 + rear_ov * 0.9],
                  "SCALE_BACK", rot=[0, 0, -38], pivot=[-rx_e * 0.56, yc + ry_e * 0.56, zm]),
        # Hai hông tròn
        make_cube([rx_e * 0.74, yc - ry_e * 0.42, z0 - front_ov * 0.7],
                  [rx_e * 0.28, ry_e * 0.84, seg_len + front_ov * 0.7 + rear_ov * 0.9],
                  "SCALE_BACK"),
        make_cube([-rx_e * 1.02, yc - ry_e * 0.42, z0 - front_ov * 0.7],
                  [rx_e * 0.28, ry_e * 0.84, seg_len + front_ov * 0.7 + rear_ov * 0.9],
                  "SCALE_BACK"),
        # Chuyển tiếp hông-bụng vát ±40°
        make_cube([rx_e * 0.24, yc - ry_e * 0.84, z0 - front_ov * 0.6],
                  [rx_e * 0.64, ry_e * 0.34, seg_len + front_ov * 0.6 + rear_ov * 0.8],
                  "SCALE_BACK", bot_mat="BELLY", rot=[0, 0, -40], pivot=[rx_e * 0.56, yc - ry_e * 0.66, zm]),
        make_cube([-rx_e * 0.88, yc - ry_e * 0.84, z0 - front_ov * 0.6],
                  [rx_e * 0.64, ry_e * 0.34, seg_len + front_ov * 0.6 + rear_ov * 0.8],
                  "SCALE_BACK", bot_mat="BELLY", rot=[0, 0, 40], pivot=[-rx_e * 0.56, yc - ry_e * 0.66, zm]),
        # Giáp sống lưng phẳng bo mượt + mạch sáng mảnh
        make_cube([-rx_e * 0.52, yc + ry_e * 0.72, z0 - front_ov * 0.75],
                  [rx_e * 1.04, ry_e * 0.26, seg_len + front_ov * 0.75 + rear_ov * 0.9],
                  "SCALE_BACK"),
        make_cube([-rx_e * 0.10, yc + ry_e * 0.90, z0 - front_ov * 0.5],
                  [rx_e * 0.20, ry_e * 0.12, seg_len + front_ov * 0.5 + rear_ov * 0.7],
                  "DORSAL_VEIN"),
        # Ba bản vảy bụng ngang chạm sát cỏ (dừng gọn trong khớp, 0 lòi góc vuông!)
        make_cube([-rx_e * 0.64, yc - ry_e * 0.98, z0 + (1.2 if is_pivot else -0.4)],
                  [rx_e * 1.28, ry_e * 0.24, seg_len * 0.32],
                  "BELLY", sub_v=(0.04, 0.34)),
        make_cube([-rx_e * 0.64, yc - ry_e * 0.98, z0 + seg_len * 0.34],
                  [rx_e * 1.28, ry_e * 0.24, seg_len * 0.32],
                  "BELLY", sub_v=(0.34, 0.66)),
        make_cube([-rx_e * 0.64, yc - ry_e * 0.98, z0 + seg_len * 0.66],
                  [rx_e * 1.28, ry_e * 0.24, seg_len * 0.32],
                  "BELLY", sub_v=(0.66, 0.96)),
    ]

    # Hai gai đen sống lưng thon gọn cắm sâu 2.2 px vào lõi lưng -> 0 Floating Spikes!
    sp_h = max(1.8, ry_e * 0.44)
    sp_w = max(1.3, rx_e * 0.20)
    sp_z = max(4.2, rx_e * 0.48)
    for k in range(2):
        sz = z0 + seg_len * (0.26 + k * 0.48)
        cubes.append(make_cube(
            [-sp_w * 0.5, yc + ry_e * 0.56, sz - sp_z * 0.42],
            [sp_w, sp_h + 2.0, sp_z],
            "HORN_DARK",
            rot=[-26.0, 0.0, 0.0],
            pivot=[0.0, yc + ry_e * 0.72, sz],
        ))
    return cubes


def build_cobra_hood_3tier_bones(neck_idle_M: dict[str, np.ndarray],
                                 neck_z_spans: dict[str, tuple[float, float]]) -> list[dict]:
    """
    THIẾT KẾ LẠI HOÀN TOÀN MANG CỔ HỔ MANG 3 TẦNG GIỌT NƯỚC THUÔN MƯỢT (V7 — ZERO FLOATING / ZERO BAT-WING!):
      1. Xóa sạch 100% các khối gai rời, nan lồi và khối viền bậc thang phía sau cổ!
      2. Hệ xương 3 tầng đối xứng gắn trực tiếp làm xương con của 3 đốt cổ tương ứng:
           - `hood_left_1` / `hood_right_1` (child of `neck_3`): tầng trên rộng vừa phải (~10 units) nối mượt với đầu.
           - `hood_left_2` / `hood_right_2` (child of `neck_2`): tầng giữa phình rộng nhất (~15 units) tạo uy lực.
           - `hood_left_3` / `hood_right_3` (child of `neck_1`): tầng dưới thu hẹp nhanh (~7 units) vuốt gọn ôm sát hai bên ngực.
      3. Pivot đặt sâu tại CHÍNH TÂM ĐỐT CỔ `[0.0, SPINE_YC + 0.6, piv_z]`, phần gốc mỗi tấm mang cắm ngập vào
         bên trong lõi cổ ít nhất `4.5 - 6.0 units` (vượt xa ngưỡng ≥ `2.0 units`) -> liền khối 100% khi cổ uốn cong!
      4. Dựng bằng các tấm mang mỏng (`độ dày tổng 2.20 units`, chuẩn `2.0 - 2.5 units`) nối tiếp nhau ĐỈNH-NỐI-ĐỈNH
         theo đúng tiếp tuyến đường cong giọt nước (góc chênh nhẹ `6° - 8°` ôm cong mềm mại) với góc mở chuẩn
         **`Yaw: ±15°`, `Roll: ±8°`** hơi ôm về phía sau (trên cổ ngang `-Z` tương ứng `[0.0, ∓8.0, ±15.0]`)!
    """
    # Đường cong giọt nước chuẩn rắn hổ mang trong không gian thế giới ở tư thế Combat Idle (y_world ∈ [36.0 .. 116.5]):
    # Trả về ĐỘ VƯƠN RA NGOÀI MÉP CỔ (units vượt quá bán kính cổ ~15.5 units):
    #   - Gốc sọ (y = 116.5):  ~1.2 units (nối liền hộp sọ/gò má)
    #   - Tầng trên `neck_3` (y ≈ 97):   ~10.0 units (rộng vừa phải)
    #   - Tầng giữa `neck_2` (y ≈ 75):   ~15.0 units (phình rộng nhất giọt nước!)
    #   - Tầng dưới `neck_1` (y ≈ 52):    ~7.0 units -> vuốt gọn về 0.2 units ôm sát hai bên ngực (y = 36)!
    y_top_world = 116.5
    y_bot_world = 36.0
    y_span = y_top_world - y_bot_world  # 80.5 units

    def teardrop_protrusion(y_world: float) -> float:
        t = max(0.0, min(1.0, (y_top_world - y_world) / y_span))
        peak_t = 0.48  # Đỉnh phình rộng nhất 15.0 units ngay tầng giữa (`neck_2`, y ≈ 78 px)
        if t <= peak_t:
            u = t / peak_t
            env = math.sin(u * math.pi * 0.5) ** 0.88
            return 1.2 + 13.8 * env
        else:
            u = (t - peak_t) / (1.0 - peak_t)
            env = (0.5 * (1.0 + math.cos(u * math.pi))) ** 1.12
            return 0.2 + 14.8 * env

    def teardrop_outer_x(y_world: float, neck_rx: float) -> float:
        return neck_rx + teardrop_protrusion(y_world)

    def build_smooth_tier_cubes(parent_name: str, z_hi: float, z_lo: float, neck_rx: float,
                                tier_index: int, panels: int,
                                l_piv: list[float], l_rot: list[float]) -> list[dict]:
        """
        Dựng 1 tầng mang mỏng (tổng dày `2.20 units`: màng tím `1.05` + giáp lưng đen `1.15`),
        gồm các tấm tiếp tuyến nối đỉnh-với-đỉnh dọc đường bao giọt nước (0 bậc thang răng cưa, 0 gai lơ lửng!),
        gốc cắm sâu vào bên trong lõi cổ (`world_x ≈ 9.8 < neck_rx ≈ 15.5` -> ngập sâu ≥ `5.5 units`!).
        """
        cubes = []
        # Các tầng xếp ngói mỏng chồng sạch 0.85 units tránh giao cắt Z trên khớp cong S-Curve!
        y_base = SPINE_YC + 0.6 + tier_index * 0.85

        # Ma trận biến đổi đầy đủ từ hệ cục bộ xương mang sang thế giới trong Combat Idle
        M_world = neck_idle_M[parent_name] @ mat_4x4_around_pivot(l_piv, l_rot)
        R_w = M_world[:3, :3]
        t_w = M_world[:3, 3]

        # Lấy mẫu N+1 điểm đỉnh chính xác trên đường cong giọt nước ngoài (P_0 .. P_N)
        pts = []
        tgs = []
        for i in range(panels + 1):
            frac = i / float(panels)
            z_loc = z_hi + (z_lo - z_hi) * frac
            # Giải điểm mép ngoài (x_out, y_out, z_loc) sao cho sau khi xoay xương vào Combat Idle
            # nó nằm ĐÚNG trên đường cong giọt nước `teardrop_outer_x(y_world, neck_rx)`!
            x_out = neck_rx + 8.0
            yw = float((R_w @ np.array([x_out, y_base, z_loc], dtype=np.float64) + t_w)[1])
            tg = 0.5
            y_curve = y_base
            for _ in range(8):
                tg = max(0.0, min(1.0, (y_top_world - yw) / y_span))
                # Độ cong ôm vỏ sò nhẹ 0.8 unit theo chiều cao mang
                y_curve = y_base - 0.8 * math.sin(math.pi * tg)
                p_cur = R_w @ np.array([x_out, y_curve, z_loc], dtype=np.float64) + t_w
                yw = float(p_cur[1])
                x_tgt = teardrop_outer_x(yw, neck_rx)
                # Giải ngược x_out chính xác từ hàng X của R_w
                x_out = float((x_tgt - t_w[0] - R_w[0, 1] * y_curve - R_w[0, 2] * z_loc) / max(0.35, R_w[0, 0]))
                x_out = max(neck_rx + 0.2, x_out)
            pts.append((x_out, y_curve, z_loc))
            tgs.append(tg)

        # Dựng từng tấm mang mỏng tiếp tuyến nối liền P_k -> P_{k+1} (độ dày 2.20 units, gốc cắm ngập vào thân cổ ≥ 4.5 units!)
        for k in range(panels):
            x0, y0, z0 = pts[k]
            x1, y1, z1 = pts[k + 1]
            tg0, tg1 = tgs[k], tgs[k + 1]

            mx = 0.5 * (x0 + x1)
            my = 0.5 * (y0 + y1)
            mz = 0.5 * (z0 + z1)
            dx = x1 - x0
            dz = z1 - z0
            edge_len = math.hypot(dx, dz)

            # Góc tiếp tuyến chính xác theo ma trận GeckoLib 1:1 `Ry(+ry)`: (0,0,+1) -> (+sin(ry), 0, +cos(ry))!
            # => ry = +atan2(dx, dz) căn cạnh ngoài tấm mang trùng khớp 100% đoạn P_k -> P_{k+1} (0 răng cưa!)
            tangent_ry = math.degrees(math.atan2(dx, max(1.0, dz)))
            cos_t = max(0.55, math.cos(math.radians(tangent_ry)))
            # Độ cong chênh nhẹ 6° - 8° ôm cong mặt mang ra phía sau lưng (+Y_local -> +Z_world): trong GeckoLib Rz(-rz) đẩy +X về +Y khi rz < 0!
            cup_roll = -(6.0 + 2.0 * math.sin(math.pi * 0.5 * (tg0 + tg1)))

            # Chiều rộng tính từ cạnh ngoài vào trong lõi cổ (đích x_inner = 9.5 px < neck_rx ~15.5 px -> cắm ngập ~6.0 units!)
            # Bảo đảm góc trong không vượt qua trục giữa cổ (x >= 4.0 px) và luôn ngập sâu >= 2.5 units vào thân cổ!
            target_inner_x = 9.5
            panel_w = max(5.2, (mx - target_inner_x) / cos_t)
            # Kẹp an toàn để góc trong khi xoay nghiêng vẫn nằm trọn trong bán cầu trái cổ (x >= 3.5)
            max_safe_w = max(5.2, (mx - 4.0) / cos_t)
            panel_w = min(panel_w, max_safe_w)

            # Chồng mép siêu mỏng `0.55 units` giữa các tấm liên tiếp để không bao giờ lộ khe hở khi cổ uốn!
            slab_len = edge_len + 0.55
            y_jit = 0.015 if (k % 2 == 0) else -0.015
            piv_p = [round(mx, 3), round(my, 3), round(mz, 3)]

            v0_uv = max(0.03, min(0.94, min(tg0, tg1) * 0.90 + 0.04))
            v1_uv = max(v0_uv + 0.04, min(0.97, max(tg0, tg1) * 0.90 + 0.06))
            u1_uv = min(0.96, 0.22 + 0.72 * min(1.0, (mx - neck_rx) / 15.5))

            # Lớp trước: Màng tím dạ quang mảnh (dày 1.05 units, mặt trước -Y_local -> -Z_world khi đứng!)
            mem_cube = make_cube(
                [mx - panel_w, my - 1.05 + y_jit, mz - slab_len * 0.5],
                [panel_w - 0.35, 1.05, slab_len],
                "HOOD_MEMBRANE",
                rot=[0.0, tangent_ry, cup_roll],
                pivot=piv_p,
                sub_u=(0.06, u1_uv),
                sub_v=(v0_uv, v1_uv),
            )
            mid_uv = uv_box("HOOD_MEMBRANE", sub_u=(0.15, 0.25), sub_v=(0.45, 0.55))["north"]
            mem_cube["uv"]["north"] = mid_uv
            mem_cube["uv"]["south"] = mid_uv
            cubes.append(mem_cube)

            # Lớp sau: Tấm giáp vảy đen bóng (dày 1.15 units, ôm sát lưng mang & tạo đường viền ngoài sắc mượt -> tổng dày 2.20 units!)
            cubes.append(make_cube(
                [mx - panel_w - 0.3, my + y_jit, mz - (slab_len + 0.20) * 0.5],
                [panel_w + 0.3, 1.15, slab_len + 0.20],
                "SCALE_BACK",
                rot=[0.0, tangent_ry, cup_roll],
                pivot=piv_p,
            ))

        return cubes

    bones = []
    # 3 tầng đối xứng `hood_left_1..3` & `hood_right_1..3` là xương con TRỰC TIẾP của `neck_3`, `neck_2`, `neck_1`!
    n4_f, _    = neck_z_spans["neck_4"]  # -120.5 (ngay sát đáy hộp sọ)
    n3_f, n3_r = neck_z_spans["neck_3"]  # (-100.0, -78.0)
    n2_f, n2_r = neck_z_spans["neck_2"]  # ( -78.0, -56.0)
    n1_f, n1_r = neck_z_spans["neck_1"]  # ( -56.0, -33.5)

    tiers = [
        # (left_name,    right_name,     parent,   z_hi(head),  z_lo(chest), neck_rx, tier_idx, panels, has_loc)
        ("hood_left_1", "hood_right_1", "neck_3", n4_f + 1.5,  n3_r + 1.0,  15.2,    0,        5,      False),
        ("hood_left_2", "hood_right_2", "neck_2", n2_f - 1.5,  n2_r + 1.0,  15.7,    1,        5,      True),
        ("hood_left_3", "hood_right_3", "neck_1", n1_f - 1.5,  n1_r - 1.5,  16.0,    2,        4,      False),
    ]

    for lname, rname, parent, z_hi, z_lo, n_rx, t_idx, n_panels, has_loc in tiers:
        piv_y = round(SPINE_YC + 0.6 + t_idx * 0.85, 3)
        piv_z = round(0.5 * (z_hi + z_lo), 3)
        # Pivot đặt SÂU TẠI CHÍNH TÂM ĐỐT CỔ (`x = 0.0`) để khi mang xoay ±15° hay khép khiên Aegis vẫn ngập kín trong cổ 100%!
        l_piv = [0.0, piv_y, piv_z]
        r_piv = [0.0, piv_y, piv_z]
        # Theo ma trận GeckoLib 1:1 `Rz(-rz)*Ry(+ry)*Rx(-rx)` trên cổ ngang (-Z) khi dựng đứng -90°:
        #   - rz = -15.0° (trái) đẩy +X về +Y_local (+Z_world = ôm ra sau đúng Yaw ±15°!)
        #   - ry = +8.0°  (trái) đẩy +X về -Z_local (+Y_world = nghiêng nhẹ đúng Roll ±8°!)
        l_rot = [0.0, 8.0, -15.0]
        r_rot = [0.0, -8.0, 15.0]

        l_cubes = build_smooth_tier_cubes(parent, z_hi, z_lo, n_rx, t_idx, n_panels, l_piv, l_rot)
        r_cubes = [mirror_x_cube(c) for c in l_cubes]

        l_bone = {"name": lname, "parent": parent, "pivot": l_piv, "rotation": l_rot, "cubes": l_cubes}
        r_bone = {"name": rname, "parent": parent, "pivot": r_piv, "rotation": r_rot, "cubes": r_cubes}
        if has_loc:
            l_loc = [30.5, piv_y + 4.5, piv_z]
            r_loc = [-30.5, piv_y + 4.5, piv_z]
            l_bone["locators"] = {"hood_l_edge": l_loc}
            r_bone["locators"] = {"hood_r_edge": r_loc}
            bones.append(l_bone)
            bones.append(r_bone)
            bones.append({"name": "hood_l_edge", "parent": lname, "pivot": l_loc, "cubes": []})
            bones.append({"name": "hood_r_edge", "parent": rname, "pivot": r_loc, "cubes": []})
        else:
            bones.append(l_bone)
            bones.append(r_bone)

    return bones


def build_head_bones(head_pivot: list[float]) -> list[dict]:
    """
    ĐIÊU KHẮC LẠI TOÀN BỘ CỤM ĐẦU RẮN THẦN THOẠI JÖRMUNGANDR (V8 — GECKOLIB 1:1 CHÍNH XÁC!):
      - Hình khối đầu mũi tên/kim cương rắn lục-hổ mang dài sắc nét (dài ~44 px, thon dần về chóp mõm nhọn, KHÔNG tù mập!).
      - Xóa bỏ toàn bộ khối rối chồng chéo và thanh vảy xanh lồi sau gáy; thay bằng giáp đỉnh sọ xếp lớp sạch mượt + mạch tím ở giữa.
      - Đôi mắt đỏ rực fullbright thuôn xếch ẩn sâu dưới sống giáp mày dày sắc lạnh (hướng +22° về trước — dữ tợn, KHÔNG lồi mắt ếch!).
      - 2 sừng rồng-rắn hắc diện thạch uốn cong mượt liền khối 100% (đã sửa đúng dấu `add_tapered_chain` 1:1 GeckoLib -> 0 mảnh rời!)
        + 1 đôi ngạnh má ôm gọn góc hàm + 2 răng nanh độc cong dài sắc nhọn + hàm dưới thuôn khớp khít mõm trên + lưỡi chẻ đôi đỏ thẫm.
    """
    hx, hy, hz = head_pivot
    bones = []

    def off(origin):
        return [origin[0] + hx, origin[1] + hy, origin[2] + hz]

    def off_pts(pts):
        return [[p[0] + hx, p[1] + hy, p[2] + hz] for p in pts]

    # --- 1. HỘP SỌ & MÕM TRÊN (`head`) ---
    head_cubes = [
        # Khớp cổ áo phía sau sọ ôm gọn kín đỉnh `neck_4` (100% giáp đen sau gáy, 0 thanh xanh thò ra sau!)
        make_cube(off([-10.2, -10.5, -8.0]), [20.4, 12.0, 18.5], "SCALE_BACK", front_mat="BELLY"),
        make_cube(off([-8.4, -10.0, -10.2]), [16.8, 7.6, 3.4], "BELLY", rot=[10, 0, 0]),
        make_cube(off([-9.2, -3.5, 4.5]), [18.4, 7.2, 7.6], "HEAD_SCALE", rot=[-10, 0, 0]),
        make_cube(off([-7.4, 1.4, 4.6]), [14.8, 3.2, 8.2], "HEAD_RIM_PLATE", rot=[-10, 0, 0]),

        # Hộp sọ trung tâm bè ngang kiểu đầu rắn độc mũi tên + vòm giáp đỉnh đầu phẳng uy nghi
        make_cube(off([-10.0, -3.8, -11.0]), [20.0, 8.4, 19.5], "HEAD_SCALE"),
        make_cube(off([-8.4, 3.4, -12.5]), [16.8, 2.8, 19.0], "HEAD_RIM_PLATE", rot=[4, 0, 0]),
        make_cube(off([-5.8, 5.0, -10.0]), [11.6, 2.0, 16.5], "HEAD_RIM_PLATE", rot=[-4, 0, 0]),
        make_cube(off([-1.3, 5.8, -19.0]), [2.6, 1.3, 24.5], "DORSAL_VEIN", rot=[2, 0, 0]),

        # Mõm trên thuôn dài sắc nhọn 3 bậc (từ z=-11 vươn tới chóp mõm z=-36, tạo dáng đầu rắn dài dũng mãnh!)
        make_cube(off([-8.4, -3.0, -22.5]), [16.8, 6.8, 13.5], "HEAD_SCALE"),
        make_cube(off([-6.4, -2.8, -30.5]), [12.8, 5.8, 10.0], "HEAD_SCALE"),
        make_cube(off([-4.2, -2.5, -35.8]), [8.4, 4.6, 6.6], "HEAD_RIM_PLATE", rot=[6, 0, 0]),
        # Sống mũi vát dốc xuôi liền mạch từ trán xuống đầu mũi (không bị gồ tù như mặt chó!)
        make_cube(off([-6.4, 2.8, -23.5]), [12.8, 2.4, 13.0], "HEAD_RIM_PLATE", rot=[10, 0, 0]),
        make_cube(off([-4.4, 1.8, -31.2]), [8.8, 2.1, 9.6], "HEAD_RIM_PLATE", rot=[14, 0, 0]),
        make_cube(off([-2.6, 1.0, -36.2]), [5.2, 1.8, 6.0], "HEAD_RIM_PLATE", rot=[18, 0, 0]),
        # Giáp chóp mũi sắc gọn
        make_cube(off([-3.4, -2.9, -36.8]), [6.8, 3.2, 2.6], "LIP_ARMOR"),

        # Vòm họng đỏ thẫm giấu gọn bên trong viền môi giáp đen (chỉ lộ rõ khi há hàm gầm!)
        make_cube(off([-5.4, -3.7, -27.2]), [10.8, 1.8, 22.5], "MOUTH_RED"),
        make_cube(off([-5.6, -3.2, -8.0]), [11.2, 4.6, 9.2], "MOUTH_RED"),
    ]

    # --- 2. CÁC MẢNG ĐỐI XỨNG HAI BÊN ĐẦU (CÁNH TRÁI +X, DÙNG ĐÚNG DẤU GECKOLIB: +ry THUÔN VÀO MŨI, +rz VÁT XUỐNG NGOÀI!) ---
    side_head = [
        # Góc hàm / Thái dương vát rộng thành hình đầu mũi tên rắn độc (+ry thuôn mượt về trước!)
        make_cube(off([7.6, -4.2, -9.5]), [6.2, 7.2, 16.5], "HEAD_SCALE", rot=[0, 15, 10]),
        make_cube(off([10.4, -3.4, -2.0]), [4.2, 5.4, 11.5], "HEAD_RIM_PLATE", rot=[-4, 20, 14]),
        # Tấm giáp vát thái dương trên (nghiêng xuống ngoài +rz = +26°, thuôn vào trước +ry = +14°)
        make_cube(off([6.2, 2.0, -11.5]), [5.6, 2.6, 17.5], "HEAD_RIM_PLATE", rot=[3, 14, 26]),

        # Đường viền má & môi trên thuôn chụm liền khít về chóp mõm (+ry = +18° -> +24°)
        make_cube(off([6.2, -3.5, -22.5]), [3.6, 3.6, 14.5], "HEAD_SCALE", rot=[0, 18, 6]),
        make_cube(off([6.6, -4.1, -22.0]), [2.4, 2.2, 15.5], "LIP_ARMOR", rot=[0, 18, 0]),
        make_cube(off([3.8, -3.8, -32.2]), [2.4, 2.1, 11.8], "LIP_ARMOR", rot=[0, 24, 0]),

        # Hốc mắt sâu đen tuyền & Sống giáp mày rồng-rắn sắc lạnh che khuất phần trên mắt!
        # (+ry = +22° xoay mặt mắt hướng về phía trước; -rz = -10° tạo khóe mắt xếch dữ tợn!)
        make_cube(off([7.0, -0.4, -21.8]), [2.8, 4.0, 9.8], "EYE_SOCKET", rot=[4, 22, -8]),
        # Giáp mày sắc nhô che trên mắt (dốc xuống phía mũi +rx = +12°, thuôn vào mũi +ry = +20°, vát ngoài +rz = +16°)
        make_cube(off([6.0, 2.9, -22.8]), [5.2, 2.0, 13.0], "HEAD_RIM_PLATE", rot=[12, 20, 16]),
        make_cube(off([4.8, 3.0, -25.8]), [3.8, 1.8, 7.4], "HEAD_RIM_PLATE", rot=[16, 24, 14]),
        # Gờ má dưới nâng mắt (làm mắt chìm sâu uy nghiêm, KHÔNG lồi ra ngoài!)
        make_cube(off([7.4, -1.5, -21.6]), [3.2, 1.9, 10.2], "HEAD_RIM_PLATE", rot=[4, 22, 8]),

        # Lỗ mũi sắc nét hai bên đầu mõm
        make_cube(off([3.5, 0.2, -33.2]), [1.5, 1.4, 2.6], "EYE_SOCKET", rot=[8, 22, 0]),
    ]

    # Con ngươi đỏ rực fullbright nằm gọn bên trong hốc mắt sâu (`EYE_SLIT_HQ`)
    eye_l = make_cube(off([8.45, 0.05, -21.2]), [1.9, 3.1, 8.2], "EYE_SLIT_HQ", rot=[4, 22, -8])
    glow_edge_uv = uv_box("EYE_SLIT_HQ", pad=12, sub_u=(0.16, 0.38), sub_v=(0.24, 0.76))["north"]
    eye_l["uv"]["north"] = glow_edge_uv
    eye_l["uv"]["down"] = glow_edge_uv
    eye_l["uv"]["up"] = uv_box("EYE_SOCKET")["up"]
    side_head.append(eye_l)

    # 1 đôi ngạnh giáp má mảnh sắc gọn gắn chặt góc hàm (3 đốt liên kết 100%!)
    add_tapered_chain(side_head, off_pts([
        [10.8, -2.0, 1.5], [13.2, -1.6, 7.8], [14.8, -0.8, 13.8], [15.6, 0.2, 18.8],
    ]), [2.5, 1.85, 1.15, 0.42], "HORN_SCULPT", overlap=1.10)

    # 2 Răng nanh độc hổ mang chính dài cong nhọn + 3 răng phụ gọn sắc (100% liền khối!)
    add_tapered_chain(side_head, off_pts([
        [4.5, -2.6, -29.4], [4.3, -5.8, -28.8], [3.9, -8.4, -27.7], [3.4, -10.5, -26.4],
    ]), [1.95, 1.38, 0.84, 0.28], "FANG_BONE", overlap=0.65)
    for rx_f, rz_f, r_len, r_w in ((6.0, -23.8, 3.0, 1.02), (6.9, -19.2, 2.6, 0.92), (7.7, -14.8, 2.2, 0.82)):
        add_tapered_chain(side_head, off_pts([
            [rx_f, -3.4, rz_f], [rx_f - 0.2, -3.7 - r_len * 0.55, rz_f + 0.4], [rx_f - 0.4, -3.7 - r_len, rz_f + 1.0],
        ]), [r_w, r_w * 0.62, 0.25], "FANG_BONE", overlap=0.45)

    for sc in side_head:
        head_cubes.append(sc)
        head_cubes.append(mirror_x_cube(sc))

    bones.append({
        "name": "head",
        "parent": "neck_4",
        "pivot": [hx, hy, hz],
        "rotation": [0.0, 0.0, 0.0],
        "locators": {
            "mouth_venom": off([0.0, -7.2, -28.0]),
        },
        "cubes": head_cubes,
    })
    bones.append({"name": "mouth_venom", "parent": "head", "pivot": off([0.0, -7.2, -28.0]), "cubes": []})

    # --- 3. HÀM DƯỚI THUÔN NHỌN KHỚP MÕM TRÊN (`jaw`) ---
    jaw_cubes = [
        make_cube(off([-8.6, -7.0, -16.5]), [17.2, 3.6, 21.0], "HEAD_SCALE", bot_mat="BELLY"),
        make_cube(off([-6.2, -6.6, -26.0]), [12.4, 3.2, 11.2], "HEAD_SCALE", bot_mat="BELLY"),
        make_cube(off([-3.8, -6.1, -32.6]), [7.6, 2.8, 7.6], "LIP_ARMOR", bot_mat="BELLY"),
        make_cube(off([-2.2, -5.7, -34.8]), [4.4, 2.3, 3.0], "HEAD_RIM_PLATE", bot_mat="BELLY", rot=[-8, 0, 0]),
        # Vảy bụng dưới cằm mượt mà (dừng gọn trong gầm hàm, KHÔNG thò ra sau gáy!)
        make_cube(off([-7.2, -7.8, -16.8]), [14.4, 1.4, 20.0], "BELLY"),
        make_cube(off([-4.8, -7.2, -26.8]), [9.6, 1.3, 11.2], "BELLY"),
        # Sàn miệng đỏ thẫm
        make_cube(off([-5.8, -4.1, -27.5]), [11.6, 1.5, 22.0], "MOUTH_RED"),
    ]
    jaw_side = [
        # Viền hàm dưới thuôn chụm về cằm (+ry = +16° -> +23° đúng chiều GeckoLib!)
        make_cube(off([7.4, -6.5, -7.5]), [2.8, 3.2, 12.0], "HEAD_RIM_PLATE", rot=[0, 14, 10]),
        make_cube(off([6.2, -6.0, -18.5]), [2.3, 2.5, 16.5], "LIP_ARMOR", rot=[0, 18, 0]),
        make_cube(off([3.8, -5.8, -29.8]), [2.2, 2.3, 12.2], "LIP_ARMOR", rot=[0, 24, 0]),
    ]
    for rx_j, rz_j, r_len, r_w in ((3.2, -28.8, 2.8, 0.98), (4.8, -23.6, 2.4, 0.88), (6.0, -18.4, 2.1, 0.78)):
        add_tapered_chain(jaw_side, off_pts([
            [rx_j, -4.3, rz_j], [rx_j - 0.2, -4.1 + r_len * 0.55, rz_j + 0.4], [rx_j - 0.4, -4.1 + r_len, rz_j + 0.9],
        ]), [r_w, r_w * 0.60, 0.24], "FANG_BONE", overlap=0.40)
    for jc in jaw_side:
        jaw_cubes.append(jc)
        jaw_cubes.append(mirror_x_cube(jc))
    bones.append({"name": "jaw", "parent": "head", "pivot": off([0.0, -3.8, 3.8]), "cubes": jaw_cubes})

    # --- 4. LƯỠI CHẺ ĐÔI ĐỎ THẪM (`tongue`) ---
    tongue_cubes = [
        make_cube(off([-1.4, -3.7, -10.0]), [2.8, 0.80, 8.0], "MOUTH_RED"),
        make_cube(off([-1.1, -3.6, -17.0]), [2.2, 0.72, 7.5], "MOUTH_RED"),
        make_cube(off([-0.8, -3.5, -22.5]), [1.6, 0.65, 6.0], "MOUTH_RED"),
        make_cube(off([0.18, -3.5, -28.8]), [0.85, 0.58, 6.8], "MOUTH_RED", rot=[0, -22, 0], pivot=off([0.42, -3.2, -22.2])),
        make_cube(off([-1.03, -3.5, -28.8]), [0.85, 0.58, 6.8], "MOUTH_RED", rot=[0, 22, 0], pivot=off([-0.42, -3.2, -22.2])),
    ]
    bones.append({"name": "tongue", "parent": "jaw", "pivot": off([0.0, -3.5, -4.2]), "cubes": tongue_cubes})

    # --- 5. CẶP SỪNG RỒNG-RẮN HẮC DIỆN THẠCH LIỀN KHỐI 100% (`horn_l`, `horn_r` — 0 MẢNH RỜI!) ---
    horn_l_cubes = []
    horn_pts = off_pts([
        [6.2, 3.2, -5.0], [9.2, 7.6, 2.2], [12.0, 10.8, 10.2],
        [14.4, 12.6, 18.8], [16.2, 13.0, 27.2], [17.4, 12.4, 34.8], [18.0, 11.2, 41.2],
    ])
    horn_radii = [4.2, 3.55, 2.88, 2.22, 1.60, 1.02, 0.40]
    add_tapered_chain(horn_l_cubes, horn_pts, horn_radii, "HORN_SCULPT", overlap=1.65)
    # Đường gân tím phát sáng chạy dọc thân sừng liền khối 100%!
    add_tapered_chain(horn_l_cubes, off_pts([
        [6.8, 5.2, -3.2], [9.6, 9.2, 3.8], [12.3, 12.0, 11.6], [14.6, 13.5, 20.0], [16.2, 13.7, 27.8],
    ]), [0.95, 0.80, 0.65, 0.48, 0.30], "DORSAL_VEIN", overlap=1.10)
    bones.append({"name": "horn_l", "parent": "head", "pivot": off([6.2, 3.6, -4.5]), "cubes": horn_l_cubes})
    bones.append({"name": "horn_r", "parent": "head", "pivot": off([-6.2, 3.6, -4.5]), "cubes": [mirror_x_cube(c) for c in horn_l_cubes]})

    return bones


def build_tail_tip_bone(z_start: float, r_base: float) -> list[dict]:
    """Chóp đuôi lưỡi sừng thuôn nhọn dài (`tail_tip`, dài ~74 px) gắn vào `body_14`, bám sát mặt đất y >= 0."""
    yc = r_base
    r = r_base * 1.12
    cubes = [
        make_cube([-r * 0.92, yc - r * 0.86, z_start - 4.0], [r * 1.84, r * 1.70, 12.3], "SCALE_BACK", bot_mat="BELLY"),
        make_cube([-r * 0.78, yc - r * 0.72, z_start + 7.0], [r * 1.56, r * 1.44, 13.5], "SCALE_BACK", bot_mat="BELLY"),
        make_cube([-r * 0.62, yc - r * 0.58, z_start + 19.2], [r * 1.24, r * 1.16, 13.0], "TAIL_CORE", bot_mat="BELLY"),
        make_cube([-r * 0.48, yc - r * 0.44, z_start + 31.0], [r * 0.96, r * 0.88, 12.5], "TAIL_CORE"),
        make_cube([-r * 0.18, yc - r * 0.18, z_start + 31.4], [r * 0.36, r * 0.36, 12.0], "DORSAL_VEIN"),
        # Gai sừng chóp đuôi thanh mảnh cắm sâu vào lõi đuôi (0 lơ lửng)
        make_cube([-r * 0.22, yc + r * 0.30, z_start + 7.5], [r * 0.44, r * 0.58, 10.0], "HORN_DARK", rot=[-22, 0, 0]),
        make_cube([-r * 0.18, yc + r * 0.24, z_start + 21.0], [r * 0.36, r * 0.50, 9.5], "HORN_DARK", rot=[-26, 0, 0]),
        make_cube([r * 0.20, yc - r * 0.16, z_start + 22.0], [r * 0.32, r * 0.32, 10.2], "HORN_DARK", rot=[0, 24, 0]),
        make_cube([-r * 0.52, yc - r * 0.16, z_start + 22.0], [r * 0.32, r * 0.32, 10.2], "HORN_DARK", rot=[0, -24, 0]),
        # Mũi kiếm sừng vuốt nhọn mượt ở chóp đuôi (tới z_start + 74 px!)
        make_cube([-r * 0.34, yc - r * 0.32, z_start + 42.4], [r * 0.68, r * 0.64, 11.5], "TAIL_CORE"),
        make_cube([-r * 0.14, yc - r * 0.36, z_start + 43.2], [r * 0.28, r * 0.72, 11.2], "HORN_DARK"),
        make_cube([-r * 0.10, yc - r * 0.14, z_start + 44.0], [r * 0.20, r * 0.28, 13.5], "DORSAL_VEIN"),
        make_cube([-r * 0.20, yc - r * 0.22, z_start + 53.0], [r * 0.40, r * 0.44, 10.5], "HORN_DARK"),
        make_cube([-r * 0.12, yc - r * 0.14, z_start + 62.6], [r * 0.24, r * 0.28, 8.2], "HORN_DARK"),
        make_cube([-r * 0.07, yc - r * 0.09, z_start + 69.8], [r * 0.14, r * 0.18, 5.2], "HORN_DARK"),
    ]
    return [
        {
            "name": "tail_tip",
            "parent": f"body_{NUM_BODY_SEGMENTS}",
            "pivot": [0.0, round(yc, 3), round(z_start, 3)],
            "locators": {"tail_tip_fx": [0.0, round(yc, 3), round(z_start + 72.0, 3)]},
            "cubes": cubes,
        },
        {"name": "tail_tip_fx", "parent": "tail_tip", "pivot": [0.0, round(yc, 3), round(z_start + 72.0, 3)], "cubes": []},
    ]


def build_geo() -> tuple[dict, int]:
    """
    Xây dựng mô hình v6 — S-Curve Spine (0 góc gập 90° ở bụng/cổ!):
      - `pivot_center`: điểm tỳ bụng trên mặt đất (`z = +12..+36`, `y = 0..27.6`, pivot `[0.0, 13.8, 24.0]`).
      - Nhánh nâng S-Curve (-Z đồng trục tại `y = 13.8`, mỗi pivot đặt chính tâm mặt cắt giữa 2 đốt!):
          `pivot_center -> body_2 (-15°) -> body_1 (-22°) -> chest (0°) -> neck_1 (-25°) -> neck_2 (-18°) -> neck_3 (-10°) -> neck_4 (0°) -> head (+90°)`
      - Nhánh thân dưới (+Z bám sát mặt đất `y = 0`):
          `pivot_center -> body_3 -> body_4 -> ... -> body_14 -> tail_tip`
    """
    bones = []

    # 1. XƯƠNG GỐC TRUNG TÂM `pivot_center` (điểm tiếp đất giữa `body_2` & `body_3`, z = +12..+36, y = 0..27.6)
    z_pivot_front = 12.0
    pivot_len = 24.0
    pivot_cubes = build_horizontal_body_segment(z_pivot_front, pivot_len, rx=16.8, ry=SPINE_YC, eps=0.0, is_pivot=True)
    bones.append({
        "name": "pivot_center",
        "pivot": [0.0, SPINE_YC, z_pivot_front + pivot_len * 0.5],
        "cubes": pivot_cubes,
    })

    # 2. NHÁNH NÂNG S-CURVE: `body_2 -> body_1 -> chest -> neck_1 -> neck_2 -> neck_3 -> neck_4 -> head`
    # Toàn bộ hướng thẳng `-Z` ở bind pose (0 góc gập 90°!), pivot đặt chính TÂM MẶT CẮT nối giữa hai đốt!
    upper_specs = [
        # (name,    parent,         seg_len, rx,   ry,   eps,   idle_pitch_deg, has_head_cap)
        ("body_2", "pivot_center",  23.0,   16.5, 13.6,  0.04, -15.0, False),
        ("body_1", "body_2",        22.5,   16.3, 13.4, -0.04, -22.0, False),
        ("chest",  "body_1",         0.0,   16.0, 13.0,  0.00,   0.0, False),  # khớp tương thích 0-chiều dài nối liền `body_1 -> neck_1`
        ("neck_1", "chest",         22.5,   16.0, 13.0,  0.04, -25.0, False),
        ("neck_2", "neck_1",        22.0,   15.7, 12.6, -0.04, -18.0, False),
        ("neck_3", "neck_2",        22.0,   15.3, 12.2,  0.04, -10.0, False),
        ("neck_4", "neck_3",        20.5,   14.7, 11.7, -0.04,   0.0, True),
    ]
    z_up = z_pivot_front  # +12.0
    M_chain = np.eye(4, dtype=np.float64)
    neck_idle_M: dict[str, np.ndarray] = {}
    neck_z_spans: dict[str, tuple[float, float]] = {}

    for name, parent, seg_len, rx, ry, eps, idle_pitch, has_cap in upper_specs:
        piv = [0.0, SPINE_YC, round(z_up, 3)]
        M_chain = M_chain @ mat_4x4_around_pivot(piv, [idle_pitch, 0.0, 0.0])
        neck_idle_M[name] = M_chain.copy()
        if seg_len <= 0.0:
            bones.append({"name": name, "parent": parent, "pivot": piv, "cubes": []})
            continue
        bones.append({
            "name": name,
            "parent": parent,
            "pivot": piv,
            "cubes": build_upper_scurve_segment(
                z_rear=z_up, seg_len=seg_len, rx=rx, ry=ry, eps=eps,
                bend_deg=abs(idle_pitch), y_c=SPINE_YC, has_head_ball_cap=has_cap,
                add_dorsal_spikes=not name.startswith("neck_"),
            ),
        })
        neck_z_spans[name] = (round(z_up - seg_len, 3), round(z_up, 3))
        z_up -= seg_len

    # Đầu gắn vào chỏm khớp cầu ở đầu `neck_4` tại [0.0, 13.8, -120.5]
    head_piv = [0.0, SPINE_YC, round(z_up, 3)]
    bones.extend(build_head_bones(head_piv))
    # Mang cổ hổ mang 3 tầng giọt nước gắn dọc `neck_4`, `neck_3`, `neck_2` (giải đúng theo S-Curve Combat Idle!)
    bones.extend(build_cobra_hood_3tier_bones(neck_idle_M, neck_z_spans))

    # 3. NHÁNH THÂN DƯỚI BÁM ĐẤT: `body_3 .. body_14` + `tail_tip` (12 đốt thân + chóp đuôi nhọn ~388 px sau `pivot_center`)
    lower_specs = [
        # (idx, seg_len, rx,   ry)
        ( 3, 27.0, 16.2, 13.4),
        ( 4, 27.0, 15.5, 12.8),
        ( 5, 27.0, 14.7, 12.2),
        ( 6, 26.5, 13.8, 11.5),
        ( 7, 26.5, 12.9, 10.8),
        ( 8, 26.5, 11.9, 10.0),
        ( 9, 26.0, 10.9,  9.2),
        (10, 26.0,  9.8,  8.4),
        (11, 25.5,  8.7,  7.5),
        (12, 25.5,  7.6,  6.6),
        (13, 25.0,  6.5,  5.7),
        (14, 24.5,  5.4,  4.8),
    ]
    z_down = z_pivot_front + pivot_len  # +36.0
    prev_ry = SPINE_YC
    parent_name = "pivot_center"
    for k, (idx, seg_len, rx, ry) in enumerate(lower_specs):
        bname = f"body_{idx}"
        eps = 0.045 if (k % 2 == 0) else -0.045
        # Pivot chính tâm mặt cắt nối giữa hai đốt liên tiếp!
        piv_y = round(0.5 * (prev_ry + ry), 3)
        bones.append({
            "name": bname,
            "parent": parent_name,
            "pivot": [0.0, piv_y, round(z_down, 3)],
            "cubes": build_horizontal_body_segment(z_down, seg_len, rx=rx, ry=ry, eps=eps, is_pivot=False),
        })
        parent_name = bname
        prev_ry = ry
        z_down += seg_len

    bones.extend(build_tail_tip_bone(z_down, r_base=4.0))

    # Tính vị trí đầu thực tế trong Combat Idle để in thông số chuẩn xác
    head_idle_world = (neck_idle_M["neck_4"] @ np.array([head_piv[0], head_piv[1], head_piv[2], 1.0]))[:3]
    total_snake_px = (z_down + 75.0) - (z_up - 34.0)

    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.jormungandr",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 96.0,
                    "visible_bounds_height": 36.0,
                    "visible_bounds_offset": [0.0, 8.0, 12.0],
                },
                "bones": bones,
            }
        ],
    }
    out = ASSETS / "geo" / "entity" / "jormungandr.geo.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        json.dump(geo, f, indent=2)
    print(
        f"GEO_OK: {out} ({len(bones)} bones, {total_cubes} cubes, total_snake_len={total_snake_px:.1f}px, "
        f"idle_head=({head_idle_world[0]:.1f}, {head_idle_world[1]:.1f}, {head_idle_world[2]:.1f}))"
    )
    return geo, total_cubes


# =============================================================================
# 2. SINH 4 TEXTURE 1024x1024 CHẤT LƯỢNG CAO (GIỮ NGUYÊN BẢNG MÀU RẮN HỔ MANG!)
# =============================================================================
def hex_arr(h: str) -> np.ndarray:
    h = h.lstrip("#")
    return np.array([int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)], dtype=np.float32)


def draw_cracks_mask(w: int, h: int, seed: int, count: int = 3) -> np.ndarray:
    img = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(img)
    rng = np.random.default_rng(seed)
    for k in range(count):
        x = float(w * (0.16 + 0.68 * (k / max(1, count - 1))) + rng.uniform(-w * 0.05, w * 0.05))
        y = 0.0
        pts = [(x, y)]
        for _ in range(11):
            y += h / 10.0
            x += float(rng.uniform(-w * 0.06, w * 0.06))
            pts.append((x, y))
        d.line(pts, fill=115, width=6)
        d.line(pts, fill=205, width=3)
        d.line(pts, fill=255, width=1)
        for b_idx in (3, 7):
            bx, by = pts[b_idx]
            dir_x = 1.0 if (k + b_idx) % 2 == 0 else -1.0
            bpts = [(bx, by), (bx + dir_x * w * 0.055, by + h * 0.05), (bx + dir_x * w * 0.10, by + h * 0.095)]
            d.line(bpts, fill=125, width=4)
            d.line(bpts, fill=235, width=2)
    return np.array(img, dtype=np.float32) / 255.0


def build_textures() -> None:
    base = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
    base[:, :, :3] = [14, 15, 22]
    base[:, :, 3] = 255
    glow = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
    enraged = base.copy()
    enraged_glow = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)

    c_crevice = hex_arr("#0B0B10")
    c_s1 = hex_arr("#151620")
    c_s2 = hex_arr("#212333")
    c_s3 = hex_arr("#32364D")
    c_s4 = hex_arr("#4C5273")
    c_b_center = hex_arr("#6C7BE0")
    c_b_edge = hex_arr("#3A4596")
    c_b_groove = hex_arr("#1E2452")
    c_h_black = hex_arr("#0E0E16")
    c_h_deep = hex_arr("#432B84")
    c_h_mid = hex_arr("#6B4BC4")
    c_h_bright = hex_arr("#BBA3FF")
    c_h_rib = hex_arr("#E6DCFF")
    c_rim_steel = hex_arr("#555E88")
    c_rim_violet = hex_arr("#7A66B8")
    c_p2_outer = hex_arr("#7C2AD1")
    c_p2_mid = hex_arr("#D685FF")
    c_p2_core = hex_arr("#FFFFFF")

    # 1. SCALE_BACK
    x0, y0, w, h = MAT["SCALE_BACK"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    sx_cell, sy_cell = 48.0, 42.0
    row = np.floor(yy / sy_cell)
    u = ((xx + (row % 2.0) * (sx_cell * 0.5)) % sx_cell) / sx_cell - 0.5
    v = (yy % sy_cell) / sy_cell
    half_w = np.clip(0.50 - 0.16 * (v ** 1.6), 0.10, 0.52)
    edge_dist = 1.0 - np.maximum((np.abs(u) / half_w) ** 1.35, (np.maximum(0.0, (v - 0.52) / 0.48)) ** 1.45)
    dome = np.clip(edge_dist, 0.0, 1.0)
    keel = np.exp(-((u * 9.0) ** 2)) * np.clip(1.0 - v * 0.5, 0.0, 1.0) * 0.28
    top_rim = np.exp(-(((v - 0.14) * 7.5) ** 2)) * np.clip(1.0 - np.abs(u) * 1.9, 0.0, 1.0)
    ao = np.clip(edge_dist * 4.2, 0.0, 1.0) * np.clip(1.0 - np.exp(-((1.0 - v) * 8.0)) * 0.55, 0.35, 1.0)
    t_body = np.clip(dome * 0.82 + keel, 0.0, 1.0)
    col = c_crevice * (1.0 - ao[:, :, None]) + (
        c_s1 * np.clip(1.0 - t_body * 1.5, 0.0, 1.0)[:, :, None]
        + c_s2 * np.clip(1.0 - np.abs(t_body - 0.45) * 2.2, 0.0, 1.0)[:, :, None]
        + c_s3 * np.clip((t_body - 0.38) * 1.65, 0.0, 1.0)[:, :, None]
    ) * ao[:, :, None]
    col = col * (1.0 - top_rim[:, :, None] * 0.72) + c_s4 * (top_rim[:, :, None] * 0.72)
    crevice_mask = (edge_dist < 0.08).astype(np.float32)
    col = col * (1.0 - crevice_mask[:, :, None] * 0.85) + c_crevice * (crevice_mask[:, :, None] * 0.85)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(col, 0, 255).astype(np.uint8)

    cracks = draw_cracks_mask(w, h, seed=42, count=3)
    e_col = col * (1.0 - top_rim[:, :, None] * 0.42) + np.array([112, 86, 174], dtype=np.float32) * (top_rim[:, :, None] * 0.42)
    c_layer = (
        c_p2_outer * np.clip(cracks * 2.2, 0.0, 1.0)[:, :, None] * (1.0 - np.clip((cracks - 0.45) * 2.2, 0.0, 1.0))[:, :, None]
        + c_p2_mid * np.clip((cracks - 0.35) * 2.4, 0.0, 1.0)[:, :, None] * (1.0 - np.clip((cracks - 0.75) * 4.0, 0.0, 1.0))[:, :, None]
        + c_p2_core * np.clip((cracks - 0.72) * 3.8, 0.0, 1.0)[:, :, None]
    )
    mix = np.clip(cracks * 1.35, 0.0, 1.0)[:, :, None]
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(e_col * (1.0 - mix) + np.clip(c_layer, 0, 255) * mix, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_layer, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(cracks * 250.0, 0, 255).astype(np.uint8)

    # 2. HEAD_SCALE
    x0, y0, w, h = MAT["HEAD_SCALE"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    hx, hy = 58.0, 50.0
    hr = np.floor(yy / hy)
    hu = ((xx + (hr % 2.0) * (hx * 0.5)) % hx) / hx - 0.5
    hv = (yy % hy) / hy
    h_half_w = np.clip(0.50 - 0.22 * (hv ** 1.45), 0.12, 0.52)
    h_edge = 1.0 - np.maximum((np.abs(hu) / h_half_w) ** 1.3, (np.maximum(0.0, (hv - 0.45) / 0.55)) ** 1.4)
    h_ao = np.clip(h_edge * 4.2, 0.0, 1.0)
    h_keel = np.exp(-((hu * 8.0) ** 2)) * np.clip(1.0 - hv * 0.55, 0.0, 1.0) * 0.34
    h_bevel = np.exp(-(((hv - 0.14) * 7.0) ** 2)) * np.clip(1.0 - np.abs(hu) * 1.85, 0.0, 1.0)
    ht = np.clip(np.clip(h_edge, 0, 1) * 0.8 + h_keel, 0, 1)
    h_col = c_crevice * (1.0 - h_ao[:, :, None]) + (c_s1 * 0.25 + c_s2 * 0.42 + c_s3 * (0.33 + 0.65 * ht)[:, :, None]) * h_ao[:, :, None]
    h_col = h_col * (1.0 - h_bevel[:, :, None] * 0.78) + c_rim_steel * (h_bevel[:, :, None] * 0.78) + c_rim_violet * (h_keel * 0.48)[:, :, None]
    h_crev = (h_edge < 0.08).astype(np.float32)
    h_col = h_col * (1.0 - h_crev[:, :, None] * 0.85) + c_crevice * (h_crev[:, :, None] * 0.85)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(h_col, 0, 255).astype(np.uint8)
    h_cracks = draw_cracks_mask(w, h, seed=99, count=2)
    he_col = h_col * (1.0 - h_cracks[:, :, None] * 0.92) + (c_p2_mid * 0.55 + c_p2_core * 0.45) * h_cracks[:, :, None]
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(he_col, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip((c_p2_mid * 0.55 + c_p2_core * 0.45) * (h_cracks > 0.15)[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(h_cracks * 245.0, 0, 255).astype(np.uint8)

    # 3. BELLY
    x0, y0, w, h = MAT["BELLY"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    u_center = 1.0 - np.abs((xx / float(w)) * 2.0 - 1.0)
    center_curve = np.clip(u_center ** 0.72, 0.0, 1.0)
    band_h = h / 10.0
    arch_y = yy + 4.5 * (1.0 - center_curve)
    bv = (arch_y % band_h) / band_h
    groove = np.clip((bv - 0.82) / 0.16, 0.0, 1.0)
    under_shadow = np.clip(1.0 - bv / 0.12, 0.0, 1.0) * 0.35
    ridge_hi = np.exp(-(((bv - 0.24) * 5.2) ** 2)) * center_curve * 0.28
    grain = 0.96 + 0.04 * np.sin(xx * 0.45 + np.floor(arch_y / band_h) * 2.1)
    b_base = c_b_edge * (1.0 - center_curve[:, :, None]) + c_b_center * center_curve[:, :, None]
    b_col = b_base * grain[:, :, None] * (1.0 - under_shadow[:, :, None]) + np.array([150, 166, 248], dtype=np.float32) * ridge_hi[:, :, None]
    b_col = b_col * (1.0 - groove[:, :, None] * 0.88) + c_b_groove * (groove[:, :, None] * 0.88)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(b_col, 0, 255).astype(np.uint8)
    eb_col = b_col * 1.15 + np.array([38, 18, 56], dtype=np.float32) * (center_curve * (1.0 - groove))[:, :, None]
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(eb_col, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_mid * 0.75, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(ridge_hi * 360.0 * (1.0 - groove), 0, 145).astype(np.uint8)

    # 4. HOOD_MEMBRANE
    x0, y0, w, h = MAT["HOOD_MEMBRANE"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx = (xx / float(w)) * 2.0 - 1.0
    ny = (yy / float(h)) * 2.0 - 1.0
    r_oval = np.sqrt((nx * 1.06) ** 2 + (ny * 0.92) ** 2)
    t1 = np.clip(1.0 - r_oval, 0.0, 1.0)
    w_black = np.clip((r_oval - 0.84) * 5.5, 0.0, 1.0)
    w_deep = np.clip(1.0 - np.abs(r_oval - 0.70) * 3.0, 0.0, 1.0)
    w_mid = np.clip(1.0 - np.abs(r_oval - 0.42) * 2.4, 0.0, 1.0)
    w_bright = np.clip(1.0 - r_oval * 1.75, 0.0, 1.0)
    hm_col = (c_h_black * w_black[:, :, None] + c_h_deep * w_deep[:, :, None] + c_h_mid * w_mid[:, :, None] + c_h_bright * w_bright[:, :, None]) / np.maximum(0.001, w_black + w_deep + w_mid + w_bright)[:, :, None]
    fan_angle = np.arctan2(ny * 0.9, nx + 1.15)
    rib_wave = np.exp(-((np.sin(fan_angle * 6.5) * 9.0) ** 2)) * np.clip(1.0 - np.clip((r_oval - 0.88) * 8.0, 0.0, 1.0), 0.0, 1.0)
    eye_dx, eye_dy = (nx - 0.04) * 2.35, (ny + 0.04) * 1.65
    eye_r = np.sqrt(eye_dx ** 2 + eye_dy ** 2)
    almond = np.abs(eye_dx) + 0.55 * (eye_dy ** 2)
    outer_rune = np.exp(-(((almond - 0.62) * 18.0) ** 2)) * (eye_r < 0.92)
    inner_rune = np.exp(-(((almond - 0.36) * 22.0) ** 2)) * (eye_r < 0.65)
    dark_iris = np.clip((0.35 - almond) * 14.0, 0.0, 1.0) * (eye_r < 0.55)
    slit_glow = np.exp(-(((eye_dx * 16.0) ** 2) + ((eye_dy * 3.2) ** 2)))
    rim_rune = np.exp(-(((r_oval - 0.78) * 24.0) ** 2))
    rune_line = np.clip(outer_rune + inner_rune * 0.85 + rim_rune * 0.70 + rib_wave * 0.45, 0.0, 1.0)
    hm_p1 = hm_col * (1.0 - dark_iris[:, :, None] * 0.72) + np.array([22, 14, 46], dtype=np.float32) * (dark_iris[:, :, None] * 0.72)
    hm_p1 = hm_p1 * (1.0 - rune_line[:, :, None] * 0.85) + c_h_rib * (rune_line[:, :, None] * 0.85)
    hm_p1 = hm_p1 * (1.0 - slit_glow[:, :, None] * 0.92) + np.array([255, 84, 156], dtype=np.float32) * (slit_glow[:, :, None] * 0.92)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(hm_p1, 0, 255).astype(np.uint8)
    p1_g_rgb = (c_h_bright * 0.45 + c_h_rib * 0.55) * (1.0 - slit_glow[:, :, None]) + np.array([255, 72, 138], dtype=np.float32) * slit_glow[:, :, None]
    glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(p1_g_rgb, 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(rune_line * 215.0 + slit_glow * 255.0 + t1 * 68.0, 0, 255).astype(np.uint8)
    hm_p2 = hm_p1 * 1.18 + c_p2_mid * (rune_line * 0.45 + t1 * 0.18)[:, :, None] + c_p2_core * (slit_glow * 0.75 + outer_rune * 0.45)[:, :, None]
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(hm_p2, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_mid * 0.55 + c_p2_core * (0.45 + 0.55 * np.clip(outer_rune + slit_glow, 0, 1))[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(rune_line * 255.0 + slit_glow * 255.0 + t1 * 80.0, 0, 255).astype(np.uint8)

    # 5. EYE_SLIT & EYE_SLIT_HQ
    for eye_key in ("EYE_SLIT", "EYE_SLIT_HQ"):
        x0, y0, w, h = MAT[eye_key]
        yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
        ex, ey = (xx / float(w)) * 2.0 - 1.0, (yy / float(h)) * 2.0 - 1.0
        er = np.sqrt((ex * 0.92) ** 2 + (ey * 1.08) ** 2)
        iris_fibers = 0.88 + 0.12 * np.sin(np.arctan2(ey, ex) * 22.0 + er * 6.0)
        slit_half_w = 0.115 * np.clip(1.0 - (np.abs(ey) ** 1.35) * 0.92, 0.0, 1.0)
        pupil_mask = np.clip((slit_half_w - np.abs(ex)) * 32.0, 0.0, 1.0)
        pupil_halo = np.exp(-(((np.abs(ex) - slit_half_w - 0.04) * 14.0) ** 2)) * np.clip(1.0 - np.abs(ey) * 0.85, 0.0, 1.0)
        t_mid = np.clip(1.0 - er * 0.92, 0.0, 1.0)
        t_core = np.clip(1.0 - np.sqrt((ex * 1.45) ** 2 + (ey * 1.35) ** 2), 0.0, 1.0) ** 1.55
        eye_p1 = (hex_arr("#C80018") * (1.0 - t_mid[:, :, None]) + hex_arr("#FF3322") * t_mid[:, :, None]) * iris_fibers[:, :, None]
        core_mix = np.clip(t_core * 0.88 + pupil_halo * 0.55, 0.0, 1.0)[:, :, None]
        eye_p1 = (eye_p1 * (1.0 - core_mix) + hex_arr("#FFE699") * core_mix) * (1.0 - pupil_mask[:, :, None]) + hex_arr("#0B0104") * pupil_mask[:, :, None]
        base[y0:y0 + h, x0:x0 + w, :3] = np.clip(eye_p1, 0, 255).astype(np.uint8)
        glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(eye_p1 * 1.12, 0, 255).astype(np.uint8)
        glow[y0:y0 + h, x0:x0 + w, 3] = np.clip((1.0 - pupil_mask * 0.96) * 255.0, 0, 255).astype(np.uint8)
        eye_p2 = hex_arr("#E0083C") * (1.0 - t_mid[:, :, None]) + hex_arr("#FF44AA") * t_mid[:, :, None]
        c2_mix = np.clip(t_core * 1.15 + pupil_halo * 0.70, 0.0, 1.0)[:, :, None]
        eye_p2 = (eye_p2 * (1.0 - c2_mix) + hex_arr("#FFF7FF") * c2_mix) * (1.0 - pupil_mask[:, :, None]) + hex_arr("#0B0104") * pupil_mask[:, :, None]
        enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(eye_p2, 0, 255).astype(np.uint8)
        enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(eye_p2 * 1.10, 0, 255).astype(np.uint8)
        enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip((1.0 - pupil_mask * 0.94) * 255.0, 0, 255).astype(np.uint8)

    # 6. FANG_BONE
    x0, y0, w, h = MAT["FANG_BONE"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    fy, fx = yy / float(h), 1.0 - np.abs((xx / float(w)) * 2.0 - 1.0)
    ivory = hex_arr("#D4CEC4") * (1.0 - fx[:, :, None] * 0.55) + hex_arr("#F4EFE6") * (fx[:, :, None] * 0.55)
    root_venom = np.clip((0.28 - fy) / 0.28, 0.0, 1.0)
    tip_sheen = np.clip((fy - 0.72) / 0.28, 0.0, 1.0)
    f_col = ivory * (1.0 - root_venom[:, :, None] * 0.48) + hex_arr("#9B2252") * (root_venom[:, :, None] * 0.48) + np.array([12, 12, 10], dtype=np.float32) * (tip_sheen * fx)[:, :, None]
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(f_col, 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, :3] = hex_arr("#C4366E")
    glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(root_venom * 125.0, 0, 255).astype(np.uint8)
    fe_col = ivory * (1.0 - root_venom[:, :, None] * 0.58) + hex_arr("#A44CE6") * (root_venom[:, :, None] * 0.58)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(fe_col, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = hex_arr("#D685FF")
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(root_venom * 195.0 + tip_sheen * 95.0, 0, 255).astype(np.uint8)

    # 7. MOUTH_RED
    x0, y0, w, h = MAT["MOUTH_RED"]
    yy, _ = np.mgrid[0:h, 0:w].astype(np.float32)
    ribs = 0.5 + 0.5 * np.sin(yy * 0.22)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(np.array([98, 12, 20], dtype=np.float32) + np.array([78, 16, 22], dtype=np.float32) * ribs[:, :, None], 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, :3] = np.array([185, 26, 40], dtype=np.uint8)
    glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(70.0 + ribs * 65.0, 0, 255).astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(np.array([145, 22, 46], dtype=np.float32) + np.array([92, 28, 52], dtype=np.float32) * ribs[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.array([255, 68, 120], dtype=np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(145.0 + ribs * 80.0, 0, 255).astype(np.uint8)

    # 8. HORN_DARK
    x0, y0, w, h = MAT["HORN_DARK"]
    yy, _ = np.mgrid[0:h, 0:w].astype(np.float32)
    ridge = np.exp(-((((yy % 18.0) / 18.0 - 0.25) * 6.0) ** 2))
    ho_col = c_crevice + (c_s2 - c_crevice) * 0.85 + (c_s4 - c_s2) * ridge[:, :, None] * 0.85
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(ho_col, 0, 255).astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(ho_col + c_p2_outer * (ridge * 0.55)[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_mid, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(ridge * 115.0, 0, 255).astype(np.uint8)

    # 9. HOOD_RIB
    x0, y0, w, h = MAT["HOOD_RIB"]
    yy, _ = np.mgrid[0:h, 0:w].astype(np.float32)
    ry_c = 1.0 - np.abs((yy / float(h)) * 2.0 - 1.0)
    rib_col = c_h_deep * (1.0 - ry_c[:, :, None]) + c_h_bright * (ry_c ** 0.7)[:, :, None] + (c_h_rib - c_h_bright) * (ry_c ** 2.2)[:, :, None]
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(rib_col, 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_h_rib, 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, 3] = np.clip((ry_c ** 1.4) * 165.0, 0, 255).astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(rib_col * 1.15 + c_p2_core * (ry_c ** 1.8)[:, :, None] * 0.45, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_core * 0.55 + c_p2_mid * 0.45, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip((ry_c ** 0.9) * 235.0, 0, 255).astype(np.uint8)

    # 10. DORSAL_VEIN
    x0, y0, w, h = MAT["DORSAL_VEIN"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    vc = np.exp(-((((xx / float(w)) * 2.0 - 1.0) * 3.2) ** 2))
    pulse = 0.75 + 0.25 * np.sin(yy * 0.14)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_s1 * (1.0 - vc[:, :, None]) + np.array([106, 86, 178], dtype=np.float32) * (vc * pulse)[:, :, None], 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, :3] = np.array([138, 112, 224], dtype=np.uint8)
    glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(vc * pulse * 105.0, 0, 255).astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_outer * (1.0 - vc[:, :, None]) + (c_p2_mid * 0.4 + c_p2_core * 0.6) * vc[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_mid * 0.35 + c_p2_core * 0.65, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(vc * 255.0, 0, 255).astype(np.uint8)

    # 11. TAIL_CORE
    x0, y0, w, h = MAT["TAIL_CORE"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    tx = np.abs((xx / float(w)) * 2.0 - 1.0)
    seam = np.exp(-(((((yy + tx * 44.0) % 36.0) / 36.0 - 0.50) * 14.0) ** 2))
    tc_p1 = (c_s1 * 0.7 + c_s3 * (0.35 + 0.55 * (1.0 - tx))[:, :, None]) * (1.0 - seam[:, :, None] * 0.65) + c_h_deep * (seam[:, :, None] * 0.65)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(tc_p1, 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_h_bright, 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(seam * 95.0, 0, 255).astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(tc_p1 * 0.85 + (c_p2_mid * 0.55 + c_p2_core * 0.45) * seam[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_mid * 0.45 + c_p2_core * 0.55, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(seam * 245.0, 0, 255).astype(np.uint8)

    # 12. LIP_ARMOR
    x0, y0, w, h = MAT["LIP_ARMOR"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    cell = (xx % 32.0) / 32.0
    lip_groove = ((cell < 0.10) | (cell > 0.90)).astype(np.float32)
    lip_hi = np.exp(-((((yy / float(h)) - 0.18) * 5.2) ** 2)) * (1.0 - lip_groove)
    la_col = (c_s2 * (1.0 - lip_groove[:, :, None] * 0.72) + c_crevice * (lip_groove[:, :, None] * 0.72)) * (1.0 - lip_hi[:, :, None] * 0.76) + c_rim_steel * (lip_hi[:, :, None] * 0.76)
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(la_col, 0, 255).astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(la_col + c_rim_violet * (lip_hi * 0.42)[:, :, None], 0, 255).astype(np.uint8)

    # 13. EYE_SOCKET
    x0, y0, w, h = MAT["EYE_SOCKET"]
    base[y0:y0 + h, x0:x0 + w, :3] = hex_arr("#050508").astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = hex_arr("#050508").astype(np.uint8)

    # 14. HEAD_RIM_PLATE
    x0, y0, w, h = MAT["HEAD_RIM_PLATE"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx, ny = xx / float(w), yy / float(h)
    border_hi = np.exp(-((np.minimum(nx, 1.0 - nx) * 17.0) ** 2)) * 0.78 + np.exp(-(((ny - 0.10) * 11.0) ** 2)) * 0.95
    center_keel = np.exp(-(((nx - 0.5) * 9.0) ** 2)) * 0.45
    ao_bot = np.clip(1.0 - np.exp(-((1.0 - ny) * 10.0)), 0.25, 1.0)
    hp_col = (c_s1 * (1.0 - (1.0 - ny)[:, :, None] * 0.55) + c_s3 * ((1.0 - ny) * 0.55)[:, :, None]) * ao_bot[:, :, None]
    hp_col = hp_col * (1.0 - np.clip(border_hi * 0.80, 0, 1)[:, :, None]) + c_rim_steel * np.clip(border_hi * 0.80, 0, 1)[:, :, None]
    hp_col = hp_col + c_rim_violet * np.clip(center_keel * 0.65 + (border_hi > 0.75) * 0.25, 0, 1)[:, :, None]
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(hp_col, 0, 255).astype(np.uint8)
    hp_cr = draw_cracks_mask(w, h, seed=131, count=2)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(hp_col * (1.0 - hp_cr[:, :, None] * 0.88) + (c_p2_mid * 0.5 + c_p2_core * 0.5) * hp_cr[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_mid * 0.45 + c_p2_core * 0.55, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(hp_cr * 225.0, 0, 255).astype(np.uint8)

    # 15. HORN_SCULPT
    x0, y0, w, h = MAT["HORN_SCULPT"]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx, ny = xx / float(w), yy / float(h)
    cyl = 1.0 - np.abs(nx * 2.0 - 1.0)
    ridge = np.exp(-((((yy % 20.0) / 20.0 - 0.28) * 6.5) ** 2))
    root_violet = np.clip((0.36 - ny) / 0.36, 0.0, 1.0)
    hs_col = (c_crevice * 0.6 + c_s2 * (0.4 + 0.6 * cyl)[:, :, None]) * (1.0 - root_violet[:, :, None] * 0.52) + hex_arr("#4B2D86") * (root_violet[:, :, None] * 0.52)
    hs_col = hs_col + c_rim_steel * (ridge * 0.65 * (0.45 + 0.55 * cyl))[:, :, None] + c_rim_violet * (np.exp(-((cyl - 0.85) * 6.0) ** 2) * 0.42)[:, :, None]
    base[y0:y0 + h, x0:x0 + w, :3] = np.clip(hs_col, 0, 255).astype(np.uint8)
    glow[y0:y0 + h, x0:x0 + w, :3] = c_rim_violet
    glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(root_violet * 75.0, 0, 255).astype(np.uint8)
    enraged[y0:y0 + h, x0:x0 + w, :3] = np.clip(hs_col + c_p2_outer * (ridge * 0.45 + root_violet * 0.40)[:, :, None], 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, :3] = np.clip(c_p2_mid, 0, 255).astype(np.uint8)
    enraged_glow[y0:y0 + h, x0:x0 + w, 3] = np.clip(ridge * 120.0 + root_violet * 160.0, 0, 255).astype(np.uint8)

    tex_dir = ASSETS / "textures" / "entity"
    tex_dir.mkdir(parents=True, exist_ok=True)
    Image.fromarray(base, "RGBA").save(tex_dir / "jormungandr.png")
    Image.fromarray(glow, "RGBA").save(tex_dir / "jormungandr_glowmask.png")
    Image.fromarray(enraged, "RGBA").save(tex_dir / "jormungandr_enraged.png")
    Image.fromarray(enraged_glow, "RGBA").save(tex_dir / "jormungandr_enraged_glowmask.png")
    print(f"TEX_OK: 4 entity textures ({TEX_W}x{TEX_H})")


# =============================================================================
# 3. SINH 24 ANIMATION V6 (S-CURVE SPINE 6 ĐỐT + THÂN DƯỚI `body_3..tail_tip` SÓNG S ±8°–10° NHÓM 4 ĐỐT!)
# =============================================================================
# Phân bổ chính xác góc nâng cổ S-Curve qua 6 đốt liên tiếp (tổng âm -90° + đầu +90° = 0° hướng thẳng phía trước!):
SCURVE_BASE_PITCH = {
    "body_2": -15.0,
    "body_1": -22.0,
    "neck_1": -25.0,
    "neck_2": -18.0,
    "neck_3": -10.0,
    "neck_4":   0.0,
    "head":    90.0,
}
# Góc nghiêng tích lũy của từng đốt nhánh trên trong tư thế đứng thẳng (dùng để chuyển góc xoay Yaw thế giới sang trục cục bộ!):
SCURVE_CUM_ELEV = {
    "body_2": 15.0,
    "body_1": 37.0,
    "neck_1": 62.0,
    "neck_2": 80.0,
    "neck_3": 90.0,
    "neck_4": 90.0,
    "head":    0.0,
}

# Đường sóng chữ S mở rộng cho chuỗi thân dưới `body_3 .. body_14 + tail_tip` (±8°..±10° theo từng nhóm 4 đốt thân!):
# Cân xứng 2 bên trục trung tâm (X=0): nhập sóng +2 đốt, vòng phải -4 đốt, vòng trái +4 đốt, vuốt đuôi -3 đốt!
LOWER_BODY_BONES = [f"body_{k}" for k in range(3, NUM_BODY_SEGMENTS + 1)] + ["tail_tip"]
LOWER_SWAVE_BASE_YAW = {
    "body_3":   8.6,  "body_4":   9.4,
    "body_5":  -8.8,  "body_6":  -9.6,  "body_7":  -9.6,  "body_8":  -8.8,
    "body_9":   8.8,  "body_10":  9.6,  "body_11":  9.6,  "body_12":  8.8,
    "body_13": -8.4,  "body_14": -9.0,  "tail_tip": -8.2,
}


def kf(vec, easing: str | None = None):
    v = [round(float(x), 2) for x in vec]
    if easing:
        return {"vector": v, "easing": easing}
    return v


def upright_vec(bname: str, d_pitch: float = 0.0, world_yaw: float = 0.0, world_roll: float = 0.0) -> list[float]:
    """
    Chuyển (delta Pitch, Yaw thế giới, Roll thế giới) thành góc xoay Bedrock `[rx, ry, rz]` cho từng đốt trong chuỗi S-Curve!
      - Tự cộng sẵn góc nền S-Curve (`body_2: -15°, body_1: -22°, neck_1: -25°, neck_2: -18°, neck_3: -10°, neck_4: 0°, head: +90°`).
      - Tự chiếu góc xoay trái/phải (`world_yaw`) & nghiêng (`world_roll`) đúng theo góc nâng tích lũy `theta` của từng đốt!
    """
    rx = SCURVE_BASE_PITCH[bname] + d_pitch
    rad = math.radians(SCURVE_CUM_ELEV[bname])
    c, s = math.cos(rad), math.sin(rad)
    # Khi đốt nâng lên góc `theta` quanh trục X: Yaw thế giới phân tách thành (+cos*ry, +sin*rz); Roll phân tách thành (-sin*ry, +cos*rz)!
    ry = world_yaw * c - world_roll * s
    rz = world_yaw * s + world_roll * c
    return [round(rx, 2), round(ry, 2), round(rz, 2)]


def add_upright_chain(bones_dict: dict, timeline: dict[str, dict[str, tuple[float, float, float]]],
                      easing: str | None = None) -> None:
    """Ghi keyframe cho cả 7 đốt chuỗi S-Curve (`body_2, body_1, neck_1..4, head`) từ từ điển delta theo mốc thời gian."""
    for bname in ("body_2", "body_1", "neck_1", "neck_2", "neck_3", "neck_4", "head"):
        kfs = {}
        for ts, pose in timeline.items():
            dp, wy, wr = pose.get(bname, (0.0, 0.0, 0.0))
            kfs[ts] = kf(upright_vec(bname, dp, wy, wr), easing)
        bones_dict[bname] = {"rotation": kfs}


def add_lower_swave_static(bones_dict: dict, start_ts: str = "0.0", end_ts: str = "1.0",
                           easing: str | None = None) -> None:
    """Giữ nguyên đường sóng S mở rộng ±8°..±10° cho chuỗi `body_3..tail_tip` trong các skill đứng yên thân dưới."""
    for bname in LOWER_BODY_BONES:
        y = LOWER_SWAVE_BASE_YAW[bname]
        bones_dict[bname] = {"rotation": {start_ts: kf([0.0, y, 0.0], easing), end_ts: kf([0.0, y, 0.0], easing)}}


def add_hood_3tier_anim(bones_dict: dict, upright_left_kf_map: dict, easing: str | None = None,
                         tier_scales=(0.90, 1.00, 0.85)) -> None:
    """
    Đồng bộ hoạt ảnh cho cả 3 tầng mang cổ (`hood_left_1..3` / `hood_right_1..3` gắn `neck_3`, `neck_2`, `neck_1`)!
    Tham số `upright_left_kf_map` nhận `(ux, uy, uz)` theo quy ước đứng thẳng quen thuộc:
      - `uy < 0`: bung mở mang / gập về phía trước làm khiên Aegis (`-68°`) -> map vào cục bộ `rz = +uy`!
      - `uy > 0`: ép gọn mang xuôi sát ra sau lưng (`+26°` khi ngủ/lao/độn thổ) -> map vào cục bộ `rz = +uy`!
      - `uz`: nghiêng nâng mép mang -> map vào cục bộ `ry = -uz`!
    """
    pairs = [
        ("hood_left_1", "hood_right_1", tier_scales[0]),
        ("hood_left_2", "hood_right_2", tier_scales[1]),
        ("hood_left_3", "hood_right_3", tier_scales[2]),
    ]
    for lname, rname, sc in pairs:
        lk, rk = {}, {}
        for ts, vec in upright_left_kf_map.items():
            ux, uy, uz = vec[0] * sc, vec[1] * sc, vec[2] * sc
            # Ma trận GeckoLib 1:1 `Rz(-rz)*Ry(+ry)*Rx(-rx)` trên cổ ngang (-Z):
            #   uy > 0 (ôm ra sau) -> rz = -uy; uy < 0 (mở/khép khiên Aegis trước mặt) -> rz = -uy > 0; uz (nâng mép) -> ry = +uz!
            lk[ts] = kf([ux, uz, -uy], easing)
            rk[ts] = kf([ux, -uz, uy], easing)
        bones_dict[lname] = {"rotation": lk}
        bones_dict[rname] = {"rotation": rk}


def build_animations() -> dict:
    anims = {}

    # -------------------------------------------------------------------------
    # II.1. Dáng Đứng Chiến Đấu (`serpent_combat_idle`, lặp 2.60s / 52 ticks, easeInOutSine)
    #   - S-Curve Spine 6 đốt chuẩn yêu cầu:
    #       `body_2: -15°`, `body_1: -22°`, `neck_1: -25°`, `neck_2: -18°`, `neck_3: -10°`, `head: +90°`
    #     (nhịp thở cực mượt ±1° quanh vị trí gốc, đầu giữ cân bằng ngang thẳng hướng mục tiêu!).
    #   - Thân dưới `body_3 .. tail_tip`: uốn sóng chữ S mở rộng ±8°..±10° qua từng nhóm 4 đốt thân!
    # -------------------------------------------------------------------------
    idle_bones = {
        "pivot_center": {
            "position": {"0.0": kf([0, 0.0, 0], "easeInOutSine"), "1.3": kf([0, 0.35, 0], "easeInOutSine"), "2.6": kf([0, 0.0, 0], "easeInOutSine")},
            "rotation": {"0.0": kf([0, 0, 0], "easeInOutSine"), "2.6": kf([0, 0, 0], "easeInOutSine")},
        },
        "chest":  {"rotation": {"0.0": kf([0, 0, 0], "easeInOutSine"), "2.6": kf([0, 0, 0], "easeInOutSine")}},
        "jaw":    {"rotation": {"0.0": kf([6, 0, 0], "easeInOutSine"),  "1.3": kf([13, 0, 0], "easeInOutSine"),  "2.6": kf([6, 0, 0], "easeInOutSine")}},
        "tongue": {
            "position": {"0.0": [0, 0, 2], "1.08": [0, 0, 2], "1.20": [0, 0, -9.5], "1.26": [0, 0, -8.5], "1.35": [0, 0, 2], "2.6": [0, 0, 2]},
            "rotation": {"0.0": [0, 0, 0], "1.18": [8, 12, 0], "1.26": [-8, -12, 0], "1.35": [0, 0, 0], "2.6": [0, 0, 0]},
        },
    }
    # Đúng chính xác 6 góc nâng S-Curve ở t=0.0 & t=2.6, kèm nhịp thở mềm mại ±1° ở t=1.3 (tổng vẫn bù trừ giữ đầu ngang!)
    add_upright_chain(idle_bones, {
        "0.0": {},
        "1.3": {"body_2": (-1.0, 0, 0), "body_1": (-1.0, 0, 0), "neck_1": (0.5, 0, 0), "neck_2": (1.0, 0, 0), "neck_3": (0.5, 0, 0), "neck_4": (1.0, 0, 0), "head": (-1.0, 0, 0)},
        "2.6": {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(idle_bones, {
        "0.0": [-1, -4, 2],
        "1.3": [-3, -8, 4],
        "2.6": [-1, -4, 2],
    }, easing="easeInOutSine")

    # Chuỗi thân dưới `body_3 .. tail_tip` uốn sóng ngang chữ S mở rộng (±8° đến ±10° qua từng nhóm 4 đốt thân!)
    for idx, bname in enumerate(LOWER_BODY_BONES):
        base_yaw = LOWER_SWAVE_BASE_YAW[bname]
        rot_kfs = {}
        for step in range(9):
            t_sec = round(step * (2.6 / 8.0), 3)
            ang = 2.0 * math.pi * ((t_sec - idx * 0.14) / 2.6)
            # Sóng thở siêu mượt ±0.6° -> giữ trọn mọi đốt trong dải ±8.0°..±10.2°!
            yaw = base_yaw + 0.6 * math.sin(ang)
            rot_kfs[f"{t_sec:.3f}".rstrip("0").rstrip(".") or "0.0"] = kf([0.0, yaw, 0.0], "easeInOutSine")
        idle_bones[bname] = {"rotation": rot_kfs}
    anims["serpent_combat_idle"] = {"loop": True, "animation_length": 2.6, "bones": idle_bones}

    # -------------------------------------------------------------------------
    # II.2. Dáng Nghỉ Ngơi / Cuộn Tròn (`serpent_sleep`, lặp 4.00s)
    #   - Vì bind pose thẳng ngang bám đất, toàn thân `body_1..14`, `neck_1..4`, `head` cuộn bẹp sát cỏ cực tự nhiên!
    # -------------------------------------------------------------------------
    sleep_bones = {
        "pivot_center": {
            "position": {"0.0": kf([0, -0.8, 0], "easeInOutSine"), "2.0": kf([0, -0.5, 0], "easeInOutSine"), "4.0": kf([0, -0.8, 0], "easeInOutSine")},
        },
        "body_2": {"rotation": {"0.0": kf([-2, -24, 0], "easeInOutSine"), "2.0": kf([-3, -24, 0], "easeInOutSine"), "4.0": kf([-2, -24, 0], "easeInOutSine")}},
        "body_1": {"rotation": {"0.0": kf([-2, -26, 0], "easeInOutSine"), "2.0": kf([-3, -26, 0], "easeInOutSine"), "4.0": kf([-2, -26, 0], "easeInOutSine")}},
        "neck_1": {"rotation": {"0.0": kf([0, -24, 0], "easeInOutSine"),  "2.0": kf([-1, -24, 0], "easeInOutSine"), "4.0": kf([0, -24, 0], "easeInOutSine")}},
        "neck_2": {"rotation": {"0.0": kf([1, -22, 0], "easeInOutSine"),  "2.0": kf([0, -22, 0], "easeInOutSine"),  "4.0": kf([1, -22, 0], "easeInOutSine")}},
        "neck_3": {"rotation": {"0.0": kf([1, -18, 0], "easeInOutSine"),  "2.0": kf([1, -18, 0], "easeInOutSine"),  "4.0": kf([1, -18, 0], "easeInOutSine")}},
        "neck_4": {"rotation": {"0.0": kf([2, -12, 0], "easeInOutSine"),  "2.0": kf([2, -12, 0], "easeInOutSine"),  "4.0": kf([2, -12, 0], "easeInOutSine")}},
        "head":   {"rotation": {"0.0": kf([4, -10, 0], "easeInOutSine"),  "2.0": kf([3, -10, 0], "easeInOutSine"),  "4.0": kf([4, -10, 0], "easeInOutSine")}},
        "jaw":    {"rotation": {"0.0": [0, 0, 0], "4.0": [0, 0, 0]}},
        "tongue": {"position": {"0.0": [0, 0, 3], "4.0": [0, 0, 3]}},
    }
    add_hood_3tier_anim(sleep_bones, {"0.0": [10, 26, -12], "4.0": [10, 26, -12]})
    for idx, bname in enumerate(LOWER_BODY_BONES):
        sy = 28.0 - idx * 0.45 if bname != "tail_tip" else 20.0
        sleep_bones[bname] = {
            "rotation": {"0.0": kf([0, sy, 0], "easeInOutSine"), "2.0": kf([0, sy + 1.0, 0], "easeInOutSine"), "4.0": kf([0, sy, 0], "easeInOutSine")}
        }
    anims["serpent_sleep"] = {"loop": True, "animation_length": 4.0, "bones": sleep_bones}

    # -------------------------------------------------------------------------
    # II.3. Trườn Lướt Sóng Ngang (`serpent_slither_walk`, chu kỳ 1.20s)
    #   - Duy trì S-Curve 6 đốt đứng uy nghi (hơi rướn nhẹ về trước khi trườn) + sóng sin ngang `8.5°..10.5°`
    #     truyền mượt dọc `body_3 .. tail_tip`!
    # -------------------------------------------------------------------------
    walk_bones = {
        "pivot_center": {
            "position": {"0.0": [0, 0, 0], "1.2": [0, 0, 0]},
            "rotation": {"0.0": [0, 4, 0], "0.3": [0, -4, 0], "0.6": [0, -4, 0], "0.9": [0, 4, 0], "1.2": [0, 4, 0]},
        },
        "chest":  {"rotation": {"0.0": [0, 0, 0], "1.2": [0, 0, 0]}},
        "jaw":    {"rotation": {"0.0": [6, 0, 0],  "0.6": [11, 0, 0], "1.2": [6, 0, 0]}},
        "tongue": {"position": {"0.0": [0, 0, 2], "0.55": [0, 0, -7], "0.80": [0, 0, 2], "1.2": [0, 0, 2]}},
    }
    add_upright_chain(walk_bones, {
        "0.0": {"body_2": (2.0, -4, 0), "body_1": (2.0, 0, 0), "neck_1": (2.0, 0, 0), "neck_2": (1.0, 0, 0), "neck_3": (0.0, 0, 0), "neck_4": (0.0, 0, 0), "head": (-7.0, 0, 0)},
        "0.3": {"body_2": (3.0,  4, 0), "body_1": (2.0, 0, 0), "neck_1": (2.0, 0, 0), "neck_2": (1.0, 0, 0), "neck_3": (0.0, 0, 0), "neck_4": (0.0, 0, 0), "head": (-8.0, 0, 0)},
        "0.6": {"body_2": (2.0,  4, 0), "body_1": (2.0, 0, 0), "neck_1": (2.0, 0, 0), "neck_2": (1.0, 0, 0), "neck_3": (0.0, 0, 0), "neck_4": (0.0, 0, 0), "head": (-7.0, 0, 0)},
        "0.9": {"body_2": (3.0, -4, 0), "body_1": (2.0, 0, 0), "neck_1": (2.0, 0, 0), "neck_2": (1.0, 0, 0), "neck_3": (0.0, 0, 0), "neck_4": (0.0, 0, 0), "head": (-8.0, 0, 0)},
        "1.2": {"body_2": (2.0, -4, 0), "body_1": (2.0, 0, 0), "neck_1": (2.0, 0, 0), "neck_2": (1.0, 0, 0), "neck_3": (0.0, 0, 0), "neck_4": (0.0, 0, 0), "head": (-7.0, 0, 0)},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(walk_bones, {"0.0": [6, 6, -3], "0.6": [8, 3, -2], "1.2": [6, 6, -3]})
    for idx, bname in enumerate(LOWER_BODY_BONES):
        amp = 8.4 + 1.8 * (idx / float(max(1, len(LOWER_BODY_BONES) - 1)))
        rot_kfs = {}
        for step in range(9):
            t_sec = round(step * (1.2 / 8.0), 3)
            ang = 2.0 * math.pi * (t_sec / 1.2) - idx * 0.78
            yaw = amp * math.sin(ang)
            rot_kfs[f"{t_sec:.3f}".rstrip("0").rstrip(".") or "0.0"] = kf([0.0, yaw, 0.0], "easeInOutSine")
        walk_bones[bname] = {"rotation": rot_kfs}
    anims["serpent_slither_walk"] = {"loop": True, "animation_length": 1.2, "bones": walk_bones}

    # -------------------------------------------------------------------------
    # II.4. Lao Xé Gió / Trườn Tốc Độ Cao (`serpent_sprint_charge`, chu kỳ 0.70s)
    #   - Hạ thấp đường cong S-Curve còn ~36° khí động học, lao nhanh sát mặt cỏ!
    # -------------------------------------------------------------------------
    sprint_bones = {
        "pivot_center": {"position": {"0.0": [0, -0.8, 0], "0.35": [0, -0.4, 0], "0.7": [0, -0.8, 0]}},
        "body_2": {"rotation": {"0.0": [-7, 0, 0],  "0.35": [-8, 0, 0],  "0.7": [-7, 0, 0]}},
        "body_1": {"rotation": {"0.0": [-10, 0, 0], "0.35": [-11, 0, 0], "0.7": [-10, 0, 0]}},
        "neck_1": {"rotation": {"0.0": [-10, 0, 0], "0.35": [-10, 0, 0], "0.7": [-10, 0, 0]}},
        "neck_2": {"rotation": {"0.0": [-6, 0, 0],  "0.35": [-6, 0, 0],  "0.7": [-6, 0, 0]}},
        "neck_3": {"rotation": {"0.0": [-3, 0, 0],  "0.35": [-3, 0, 0],  "0.7": [-3, 0, 0]}},
        "neck_4": {"rotation": {"0.0": [0, 0, 0],   "0.35": [0, 0, 0],   "0.7": [0, 0, 0]}},
        "head":   {"rotation": {"0.0": [36, 0, 0],  "0.35": [38, 0, 0],  "0.7": [36, 0, 0]}},
        "jaw":    {"rotation": {"0.0": [14, 0, 0],  "0.35": [22, 0, 0],  "0.7": [14, 0, 0]}},
    }
    add_hood_3tier_anim(sprint_bones, {"0.0": [14, 24, -10], "0.35": [16, 26, -10], "0.7": [14, 24, -10]})
    for idx, bname in enumerate(LOWER_BODY_BONES):
        amp = 9.0 + 2.0 * (idx / float(max(1, len(LOWER_BODY_BONES) - 1)))
        rot_kfs = {}
        for step in range(9):
            t_sec = round(step * (0.7 / 8.0), 3)
            ang = 2.0 * math.pi * (t_sec / 0.7) - idx * 0.72
            yaw = amp * math.sin(ang)
            rot_kfs[f"{t_sec:.3f}".rstrip("0").rstrip(".") or "0.0"] = kf([0.0, yaw, 0.0], "easeInOutSine")
        sprint_bones[bname] = {"rotation": rot_kfs}
    anims["serpent_sprint_charge"] = {"loop": True, "animation_length": 0.7, "bones": sprint_bones}

    # -------------------------------------------------------------------------
    # II.5. Độn Thổ (`serpent_burrow`, 1.40s) & Trồi Đất (`serpent_emerge`, 1.20s)
    # -------------------------------------------------------------------------
    burrow_bones = {
        "pivot_center": {
            "position": {"0.0": [0, 0, 0], "0.35": [0, -8, -4], "0.85": [0, -58, -14], "1.4": [0, -110, -20]},
            "rotation": {"0.0": [0, 0, 0], "0.35": [28, 0, 0], "0.85": [66, 0, 0], "1.4": [82, 0, 0]},
        },
        "body_2": {"rotation": {"0.0": [-15, 0, 0], "0.35": [6, 0, 0],  "1.4": [4, 0, 0]}},
        "body_1": {"rotation": {"0.0": [-22, 0, 0], "0.35": [6, 0, 0],  "1.4": [4, 0, 0]}},
        "neck_1": {"rotation": {"0.0": [-25, 0, 0], "0.35": [4, 0, 0],  "1.4": [2, 0, 0]}},
        "neck_2": {"rotation": {"0.0": [-18, 0, 0], "0.35": [4, 0, 0],  "1.4": [2, 0, 0]}},
        "neck_3": {"rotation": {"0.0": [-10, 0, 0], "0.35": [2, 0, 0],  "1.4": [0, 0, 0]}},
        "neck_4": {"rotation": {"0.0": [0, 0, 0],   "0.35": [0, 0, 0],  "1.4": [0, 0, 0]}},
        "head":   {"rotation": {"0.0": [90, 0, 0],  "0.35": [6, 0, 0],  "1.4": [4, 0, 0]}},
    }
    add_hood_3tier_anim(burrow_bones, {"0.0": [4, 4, 0], "0.35": [18, 28, -12], "1.4": [20, 30, -12]})
    for idx, bname in enumerate(LOWER_BODY_BONES):
        delay = round(0.14 + idx * 0.065, 2)
        base_y = LOWER_SWAVE_BASE_YAW[bname]
        burrow_bones[bname] = {
            "rotation": {"0.0": [0, base_y, 0], f"{delay}": [-14, -9 if idx % 2 == 0 else 9, 0], "1.4": [-10, 0, 0]}
        }
    anims["serpent_burrow"] = {"animation_length": 1.4, "bones": burrow_bones}

    emerge_bones = {
        "pivot_center": {
            "position": {"0.0": [0, -96, 0], "0.28": [0, 22, 0], "0.62": [0, 30, -6], "0.78": [0, 6, -1], "1.2": kf([0, 0, 0], "easeInOutSine")},
            "rotation": {"0.0": [-85, 0, 0], "0.35": [-55, 0, 0], "0.78": [-10, 0, 0], "1.2": kf([0, 0, 0], "easeInOutSine")},
        },
        "jaw": {"rotation": {"0.0": [58, 0, 0], "0.45": [64, 0, 0], "0.78": [12, 0, 0], "1.2": kf([6, 0, 0], "easeInOutSine")}},
    }
    # Hồi thế mượt 0.42s cuối (`0.78 -> 1.20`) về đúng dáng đứng S-Curve!
    add_upright_chain(emerge_bones, {
        "0.0":  {"body_2": (12, 0, 0), "body_1": (16, 0, 0), "neck_1": (18, 0, 0), "neck_2": (12, 0, 0), "neck_3": (6, 0, 0), "head": (-72, 0, 0)},
        "0.55": {"body_2": (6, 0, 0),  "body_1": (8, 0, 0),  "neck_1": (8, 0, 0),  "neck_2": (6, 0, 0),  "neck_3": (4, 0, 0), "head": (-22, 0, 0)},
        "0.78": {"body_2": (3, 0, 0),  "body_1": (4, 0, 0),  "neck_1": (4, 0, 0),  "neck_2": (3, 0, 0),  "neck_3": (2, 0, 0), "head": (-12, 0, 0)},
        "1.2":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(emerge_bones, {"0.0": [14, 24, -10], "0.35": [-4, -12, 6], "0.78": [-3, -8, 4], "1.2": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(emerge_bones, "0.0", "1.2")
    anims["serpent_emerge"] = {"animation_length": 1.2, "bones": emerge_bones}

    # -------------------------------------------------------------------------
    # III. COMBO ĐÁNH THƯỜNG 5 NHỊP (5-HIT MELEE COMBO — HỒI THẾ 0.35s–0.45s CUỐI VỀ S-CURVE IDLE!)
    # -------------------------------------------------------------------------
    # Hit 1: Độc Nha Phóng Kích (`serpent_viper_strike`, 0.85s — hồi thế 0.35s cuối `0.50 -> 0.85`!)
    viper_bones = {
        "pivot_center": {
            "position": {"0.0": [0, 0, 0], "0.26": [0, 0, 10], "0.42": [0, -2, -26], "0.50": [0, -1, -18], "0.85": kf([0, 0, 0], "easeInOutSine")},
            "rotation": {"0.0": [0, 0, 0], "0.85": [0, 0, 0]},
        },
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.26": [55, 0, 0], "0.42": [60, 0, 0], "0.50": [4, 0, 0], "0.85": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(viper_bones, {
        "0.0":  {},
        "0.26": {"body_2": (-10, 0, 0), "body_1": (-12, 0, 0), "neck_1": (18, 0, 0), "neck_2": (16, 0, 0), "neck_3": (-18, 0, 0), "neck_4": (-14, 0, 0), "head": (20, 0, 0)},
        "0.42": {"body_2": (12, 0, 0),  "body_1": (18, 0, 0),  "neck_1": (20, 0, 0), "neck_2": (14, 0, 0), "neck_3": (8, 0, 0),   "neck_4": (6, 0, 0),   "head": (-74, 0, 0)},
        "0.50": {"body_2": (9, 8, 0),   "body_1": (13, 10, 0), "neck_1": (13, 10, 0), "neck_2": (9, 8, 0), "neck_3": (5, 8, 0),   "neck_4": (4, 6, 0),   "head": (-50, 20, -10)},
        "0.85": {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(viper_bones, {"0.0": [-1, -4, 2], "0.26": [-4, -14, 8], "0.50": [8, 10, -4], "0.85": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(viper_bones, "0.0", "0.85")
    anims["serpent_viper_strike"] = {"animation_length": 0.85, "bones": viper_bones}

    # Hit 2: Hắc Giác Hoành Tảo (`serpent_hood_sweep`, 0.85s — hồi thế 0.37s cuối `0.48 -> 0.85`!)
    sweep_bones = {
        "jaw": {"rotation": {"0.0": [8, 0, 0], "0.35": [36, 0, 0], "0.48": [24, 0, 0], "0.85": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(sweep_bones, {
        "0.0":  {"body_2": (4, -6, 0),   "body_1": (4, -6, 0),   "neck_1": (4, -6, 0)},
        "0.26": {"body_2": (10, -24, -6), "body_1": (12, -26, -8), "neck_1": (12, -20, -6), "neck_2": (10, -16, -6), "neck_3": (8, -14, -5), "neck_4": (6, -12, -4), "head": (-56, -14, -16)},
        "0.48": {"body_2": (10,  24,  6), "body_1": (14,  28,  8), "neck_1": (14,  22,  6), "neck_2": (12,  18,  6), "neck_3": (8,  16,  5), "neck_4": (6,  14,  4), "head": (-60,  18,  16)},
        "0.85": {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(sweep_bones, {"0.0": [-2, -6, 4], "0.35": [-6, -16, 10], "0.48": [-5, -12, 8], "0.85": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(sweep_bones, "0.0", "0.85")
    anims["serpent_hood_sweep"] = {"animation_length": 0.85, "bones": sweep_bones}

    # Hit 3: Cự Vĩ Quất Roi (`serpent_tail_whip`, 1.00s — hồi thế 0.38s cuối `0.62 -> 1.00`!)
    tail_whip_bones = {
        "pivot_center": {"rotation": {"0.0": [0, 0, 0], "0.35": [0, -35, 0], "0.62": [0, 58, 0], "1.0": kf([0, 0, 0], "easeInOutSine")}},
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.55": [38, 0, 0], "0.62": [32, 0, 0], "1.0": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(tail_whip_bones, {
        "0.0":  {},
        "0.35": {"body_2": (-2, 16, 0), "body_1": (-2, 14, 0), "neck_1": (0, 8, 0)},
        "0.62": {"body_2": (4, -22, 0), "body_1": (4, -20, 0), "neck_1": (2, -12, 0), "head": (-8, -10, 0)},
        "1.0":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(tail_whip_bones, {"0.0": [-1, -4, 2], "0.62": [-5, -14, 8], "1.0": [-1, -4, 2]}, easing="easeInOutSine")
    for idx, bname in enumerate(LOWER_BODY_BONES):
        base_s = LOWER_SWAVE_BASE_YAW[bname]
        w_back = 14.0 + idx * 1.25 if bname != "tail_tip" else 32.0
        w_lash = -(16.0 + idx * 1.45) if bname != "tail_tip" else -38.0
        tail_whip_bones[bname] = {
            "rotation": {"0.0": [0, base_s, 0], "0.35": [0, round(w_back, 2), 0], "0.62": [0, round(w_lash, 2), 0], "1.0": kf([0, base_s, 0], "easeInOutSine")}
        }
    anims["serpent_tail_whip"] = {"animation_length": 1.0, "bones": tail_whip_bones}

    # Hit 4: Thiết Vĩ Giáng Đỉnh (`serpent_tail_spear_slam`, 1.05s — hồi thế 0.39s cuối `0.66 -> 1.05`!)
    slam_bones = {
        "pivot_center": {"position": {"0.0": [0, 0, 0], "0.45": [0, 2, 0], "0.66": [0, -2, 0], "1.05": kf([0, 0, 0], "easeInOutSine")}},
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.45": [38, 0, 0], "0.66": [48, 0, 0], "1.05": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(slam_bones, {
        "0.0":  {},
        "0.45": {"body_2": (6, 0, 0), "body_1": (6, 0, 0), "head": (-10, 0, 0)},
        "0.66": {"body_2": (-4, 0, 0), "body_1": (-4, 0, 0), "head": (8, 0, 0)},
        "1.05": {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(slam_bones, {"0.0": [-1, -4, 2], "0.66": [-6, -14, 8], "1.05": [-1, -4, 2]}, easing="easeInOutSine")
    lift_pitches = [10, 14, 17, 17, 15, 12, 9, 6, 3, -2, -6, -9, -12]
    for idx, bname in enumerate(LOWER_BODY_BONES):
        base_s = LOWER_SWAVE_BASE_YAW[bname]
        lp = lift_pitches[idx]
        dp = -2.0 if idx < 5 else 2.5
        slam_bones[bname] = {
            "rotation": {"0.0": [0, base_s, 0], "0.45": [lp, 0, 0], "0.66": [dp, 0, 0], "1.05": kf([0, base_s, 0], "easeInOutSine")}
        }
    anims["serpent_tail_spear_slam"] = {"animation_length": 1.05, "bones": slam_bones}

    # Hit 5: Mãng Xà Cuộn Siết (`serpent_constrictor_spin`, 1.00s — hồi thế 0.38s cuối `0.62 -> 1.00`!)
    spin_bones = {
        "pivot_center": {
            "rotation": {"0.0": [0, 0, 0], "0.16": [0, -28, 0], "0.42": [0, 180, 0], "0.62": [0, 360, 0], "1.0": kf([0, 360, 0], "easeInOutSine")},
        },
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.42": [46, 0, 0], "0.62": [30, 0, 0], "1.0": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(spin_bones, {
        "0.0":  {},
        "0.36": {"body_2": (10, 0, 8), "body_1": (12, 0, 8), "neck_1": (10, 0, 6), "neck_2": (8, 0, 4), "neck_3": (6, 0, 4), "head": (-42, 0, 0)},
        "0.62": {"body_2": (8, 0, -6), "body_1": (8, 0, -6), "neck_1": (6, 0, -4), "neck_2": (4, 0, -2), "neck_3": (2, 0, -2), "head": (-24, 0, 0)},
        "1.0":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(spin_bones, {"0.0": [-1, -4, 2], "0.42": [-5, -14, 8], "0.62": [-4, -10, 6], "1.0": [-1, -4, 2]}, easing="easeInOutSine")
    for bname in LOWER_BODY_BONES:
        base_s = LOWER_SWAVE_BASE_YAW[bname]
        spin_bones[bname] = {"rotation": {"0.0": [0, base_s, 0], "0.42": [0, 18, 0], "0.62": [0, 14, 0], "1.0": kf([0, base_s, 0], "easeInOutSine")}}
    anims["serpent_constrictor_spin"] = {"animation_length": 1.0, "bones": spin_bones}

    # -------------------------------------------------------------------------
    # IV. 8 KỸ NĂNG ĐẶC BIỆT (ANIME & MYTHIC SERPENT SKILLS — HỒI THẾ 0.38s–0.48s CUỐI VỀ S-CURVE IDLE!)
    # -------------------------------------------------------------------------
    # Skill 1: Hắc Độc Long Hống (`serpent_venom_roar`, 2.20s — hồi thế 0.40s cuối `1.80 -> 2.20`!)
    roar_bones = {
        "jaw": {"rotation": {"0.0": [8, 0, 0], "0.65": [42, 0, 0], "0.78": [62, 0, 0], "1.80": [58, 0, 0], "2.2": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(roar_bones, {
        "0.0":  {},
        "0.65": {"body_2": (-4, 0, 0),  "body_1": (-6, 0, 0),  "neck_1": (-6, 0, 0),  "neck_2": (-5, 0, 0), "neck_3": (-4, 0, 0), "neck_4": (-4, 0, 0), "head": (-10, 0, 0)},
        "0.78": {"body_2": (4, -10, 0), "body_1": (4, -12, 0), "neck_1": (6, -10, 0), "neck_2": (5, -8, 0), "neck_3": (4, -6, 0), "neck_4": (4, -6, 0), "head": (-26, -10, 0)},
        "1.32": {"body_2": (4,   0, 0), "body_1": (4,   0, 0), "neck_1": (6,   0, 0), "neck_2": (5,  0, 0), "neck_3": (4,  0, 0), "neck_4": (4,  0, 0), "head": (-26,   0, 0)},
        "1.80": {"body_2": (4,  10, 0), "body_1": (4,  12, 0), "neck_1": (6,  10, 0), "neck_2": (5,  8, 0), "neck_3": (4,  6, 0), "neck_4": (4,  6, 0), "head": (-26,  10, 0)},
        "2.2":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(roar_bones, {"0.0": [-1, -4, 2], "0.65": [-6, -16, 10], "1.80": [-6, -16, 10], "2.2": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(roar_bones, "0.0", "2.2")
    anims["serpent_venom_roar"] = {"animation_length": 2.2, "bones": roar_bones}

    # Skill 2: Độc Nha Mưa Rơi (`serpent_fang_barrage`, 1.60s — hồi thế 0.40s cuối `1.20 -> 1.60`!)
    barrage_bones = {
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.35": [60, 0, 0], "1.20": [54, 0, 0], "1.6": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(barrage_bones, {
        "0.0":  {},
        "0.35": {"body_2": (-5, 0, 0), "body_1": (-6, 0, 0), "neck_1": (-8, 0, 0), "neck_2": (-10, 0, 0), "neck_3": (-10, 0, 0), "neck_4": (-10, 0, 0), "head": (-48, 0, 0)},
        "0.80": {"body_2": (-5, 0, 0), "body_1": (-6, 0, 0), "neck_1": (-8, 0, 0), "neck_2": (-10, 0, 0), "neck_3": (-10, 0, 0), "neck_4": (-10, 0, 0), "head": (-52, 8, 0)},
        "1.20": {"body_2": (-4, 0, 0), "body_1": (-5, 0, 0), "neck_1": (-6, 0, 0), "neck_2": (-8, 0, 0),  "neck_3": (-8, 0, 0),  "neck_4": (-8, 0, 0),  "head": (-46, -8, 0)},
        "1.6":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(barrage_bones, {"0.0": [-1, -4, 2], "0.40": [-6, -16, 10], "1.20": [-5, -14, 8], "1.6": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(barrage_bones, "0.0", "1.6")
    anims["serpent_fang_barrage"] = {"animation_length": 1.6, "bones": barrage_bones}

    # Skill 3: Địa Long Đột Kích (`serpent_subterranean_ambush`, 2.40s — hồi thế 0.42s cuối `1.98 -> 2.40`!)
    ambush_bones = {
        "pivot_center": {
            "position": {"0.0": [0, 0, 0], "0.35": [0, -16, -6], "0.78": [0, -112, -14], "1.58": [0, -112, 0], "1.82": [0, 38, 0], "1.98": [0, 34, -4], "2.24": [0, 0, 0], "2.4": kf([0, 0, 0], "easeInOutSine")},
            "rotation": {"0.0": [0, 0, 0], "0.40": [75, 0, 0], "0.78": [85, 0, 0], "1.58": [-85, 0, 0], "1.82": [-64, 0, 0], "1.98": [-22, 0, 0], "2.4": kf([0, 0, 0], "easeInOutSine")},
        },
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.75": [0, 0, 0], "1.65": [64, 0, 0], "1.98": [14, 0, 0], "2.4": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(ambush_bones, {
        "0.0":  {},
        "0.40": {"body_2": (18, 0, 0), "body_1": (24, 0, 0), "neck_1": (26, 0, 0), "neck_2": (18, 0, 0), "neck_3": (10, 0, 0), "head": (-84, 0, 0)},
        "1.58": {"body_2": (12, 0, 0), "body_1": (16, 0, 0), "neck_1": (18, 0, 0), "neck_2": (12, 0, 0), "neck_3": (6, 0, 0),  "head": (-78, 0, 0)},
        "1.98": {"body_2": (6, 0, 0),  "body_1": (8, 0, 0),  "neck_1": (8, 0, 0),  "neck_2": (6, 0, 0),  "neck_3": (4, 0, 0),  "head": (-18, 0, 0)},
        "2.4":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(ambush_bones, {"0.0": [2, 0, 0], "0.50": [18, 28, -12], "1.75": [-6, -16, 10], "1.98": [-4, -10, 6], "2.4": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(ambush_bones, "0.0", "2.4")
    anims["serpent_subterranean_ambush"] = {"animation_length": 2.4, "bones": ambush_bones}

    # Skill 4: Tử Vong Triền Nhiễu (`serpent_coiling_death_domain`, 1.80s — hồi thế 0.45s cuối `1.35 -> 1.80`!)
    domain_bones = {
        "pivot_center": {"rotation": {"0.0": [0, 0, 0], "0.45": [0, 22, 0], "1.35": [0, 22, 0], "1.8": kf([0, 0, 0], "easeInOutSine")}},
        "jaw": {"rotation": {"0.0": [8, 0, 0], "0.45": [52, 0, 0], "1.35": [56, 0, 0], "1.8": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(domain_bones, {
        "0.0":  {},
        "0.45": {"body_2": (-4, -8, 0), "body_1": (-6, -10, 0), "neck_1": (-6, -10, 0), "neck_2": (-4, -8, 0), "neck_3": (-4, -6, 0), "head": (-10, -10, 0)},
        "1.15": {"body_2": (6, -8, 0),  "body_1": (8, -10, 0),  "neck_1": (8, -10, 0),  "neck_2": (6, -8, 0),  "neck_3": (6, -6, 0),  "head": (-28, -10, 0)},
        "1.35": {"body_2": (5, -6, 0),  "body_1": (6, -8, 0),   "neck_1": (6, -8, 0),   "neck_2": (4, -6, 0),  "neck_3": (4, -4, 0),  "head": (-22, -8, 0)},
        "1.8":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(domain_bones, {"0.0": [-1, -4, 2], "0.50": [-6, -16, 10], "1.35": [-6, -16, 10], "1.8": [-1, -4, 2]}, easing="easeInOutSine")
    for bname in LOWER_BODY_BONES:
        base_s = LOWER_SWAVE_BASE_YAW[bname]
        domain_bones[bname] = {"rotation": {"0.0": [0, base_s, 0], "0.45": [0, 22, 0], "1.35": [0, 22, 0], "1.8": kf([0, base_s, 0], "easeInOutSine")}}
    anims["serpent_coiling_death_domain"] = {"animation_length": 1.8, "bones": domain_bones}

    # Skill 5: Bạo Phong Bạnh Cổ (`serpent_hood_gale_slash`, 1.30s — hồi thế 0.38s cuối `0.92 -> 1.30`!)
    gale_bones = {
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.45": [42, 0, 0], "0.92": [48, 0, 0], "1.3": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(gale_bones, {
        "0.0":  {},
        "0.22": {"body_2": (8, -18, -8),  "body_1": (10, -22, -10), "neck_1": (10, -18, -10), "neck_2": (8, -14, -8), "neck_3": (6, -12, -8), "neck_4": (4, -10, -6), "head": (-46, -16, -20)},
        "0.45": {"body_2": (10,  20,  8), "body_1": (12,  24,  10), "neck_1": (12,  20,  10), "neck_2": (8,  16,  8), "neck_3": (6,  14,  8), "neck_4": (6,  12,  6), "head": (-50,  18,  20)},
        "0.68": {"body_2": (8,   18,  8), "body_1": (10,  22,  10), "neck_1": (10,  18,  10), "neck_2": (8,  14,  8), "neck_3": (6,  12,  8), "neck_4": (4,  10,  6), "head": (-46,  16,  20)},
        "0.92": {"body_2": (10, -20, -8), "body_1": (12, -24, -10), "neck_1": (12, -20, -10), "neck_2": (8, -16, -8), "neck_3": (6, -14, -8), "neck_4": (6, -12, -6), "head": (-50, -18, -20)},
        "1.3":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(gale_bones, {"0.0": [-2, -6, 4], "0.45": [-8, -18, 12], "0.92": [-8, -18, 12], "1.3": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(gale_bones, "0.0", "1.3")
    anims["serpent_hood_gale_slash"] = {"animation_length": 1.3, "bones": gale_bones}

    # Skill 6: Huyễn Ảnh Phân Thân Xà (`serpent_phantom_mirage`, 1.50s — hồi thế 0.45s cuối `1.05 -> 1.50`!)
    mirage_bones = {
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.76": [56, 0, 0], "1.05": [6, 0, 0], "1.5": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(mirage_bones, {
        "0.0":  {},
        "0.14": {"body_2": (-2, -12, -4), "body_1": (-4, -14, -4), "neck_1": (2,  14,  4)},
        "0.28": {"body_2": (-2,  12,  4), "body_1": (-4,  14,  4), "neck_1": (2, -14, -4)},
        "0.42": {"body_2": (-4, -14, -5), "body_1": (-6, -16, -5), "neck_1": (4,  18,  6)},
        "0.56": {"body_2": (-4,  14,  5), "body_1": (-6,  16,  5), "neck_1": (4, -18, -6)},
        "0.76": {"body_2": (-8, 0, 0),    "body_1": (-10, 0, 0),   "neck_1": (18, 0, 0), "neck_2": (14, 0, 0), "neck_3": (-18, 0, 0), "neck_4": (-14, 0, 0), "head": (18, 0, 0)},
        "0.96": {"body_2": (12, 0, 0),    "body_1": (16, 0, 0),    "neck_1": (18, 0, 0), "neck_2": (12, 0, 0), "neck_3": (8, 0, 0),   "neck_4": (6, 0, 0),   "head": (-70, 0, 0)},
        "1.05": {"body_2": (10, 0, 0),    "body_1": (13, 0, 0),    "neck_1": (14, 0, 0), "neck_2": (10, 0, 0), "neck_3": (6, 0, 0),   "neck_4": (5, 0, 0),   "head": (-56, 0, 0)},
        "1.5":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(mirage_bones, {"0.0": [-1, -4, 2], "0.56": [-6, -16, 10], "1.05": [-4, -10, 6], "1.5": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(mirage_bones, "0.0", "1.5")
    anims["serpent_phantom_mirage"] = {"animation_length": 1.5, "bones": mirage_bones}

    # Skill 7: Áp Lực Thần Xà (`serpent_gorgon_glare`, 1.40s — hồi thế 0.40s cuối `1.00 -> 1.40`!)
    gorgon_bones = {
        "pivot_center": {"position": {"0.0": [0, 0, 0], "0.45": [0, 3.0, 0], "1.00": [0, 3.0, 0], "1.4": kf([0, 0, 0], "easeInOutSine")}},
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.45": [28, 0, 0], "1.00": [34, 0, 0], "1.4": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(gorgon_bones, {
        "0.0":  {},
        "0.45": {"body_2": (-3, 0, 0), "body_1": (-4, 0, 0), "neck_1": (-4, 0, 0), "neck_2": (1, 0, 0), "neck_3": (2, 0, 0), "neck_4": (2, 0, 0), "head": (10, 0, 0)},
        "1.00": {"body_2": (-3, 0, 0), "body_1": (-4, 0, 0), "neck_1": (-4, 0, 0), "neck_2": (1, 0, 0), "neck_3": (2, 0, 0), "neck_4": (2, 0, 0), "head": (10, 0, 0)},
        "1.4":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(gorgon_bones, {"0.0": [-1, -4, 2], "0.45": [-8, -18, 12], "1.00": [-8, -18, 12], "1.4": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(gorgon_bones, "0.0", "1.4")
    anims["serpent_gorgon_glare"] = {"animation_length": 1.4, "bones": gorgon_bones}

    # Skill 8: Tận Thế Xà Thần (`serpent_world_eater`, Tuyệt Kỹ — 2.80s, hồi thế 0.48s cuối `2.32 -> 2.80`!)
    we_bones = {
        "pivot_center": {
            "position": {"0.0": [0, 0, 0], "0.48": [0, -4, 4], "1.05": [0, 82, -6], "1.50": [0, 96, -14], "1.98": [0, 2, -26], "2.32": [0, 0, -10], "2.8": kf([0, 0, 0], "easeInOutSine")},
            "rotation": {"0.0": [0, 0, 0], "0.48": [-14, 0, 0], "1.05": [-42, 0, 0], "1.50": [52, 0, 0], "1.96": [78, 0, 0], "2.32": [14, 0, 0], "2.8": kf([0, 0, 0], "easeInOutSine")},
        },
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.95": [68, 0, 0], "1.50": [75, 0, 0], "1.96": [75, 0, 0], "2.10": [4, 0, 0], "2.32": [6, 0, 0], "2.8": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(we_bones, {
        "0.0":  {},
        "0.48": {"body_2": (-6, 0, 0), "body_1": (-8, 0, 0), "neck_1": (16, 0, 0), "neck_2": (10, 0, 0), "neck_3": (-12, 0, 0), "neck_4": (-10, 0, 0), "head": (10, 0, 0)},
        "1.05": {"body_2": (-4, 0, 0), "body_1": (-4, 0, 0), "neck_1": (-6, 0, 0), "head": (-22, 0, 0)},
        "1.50": {"body_2": (10, 0, 0), "body_1": (14, 0, 0), "neck_1": (16, 0, 0), "neck_2": (12, 0, 0), "neck_3": (8, 0, 0), "neck_4": (6, 0, 0), "head": (-54, 0, 0)},
        "1.96": {"body_2": (12, 0, 0), "body_1": (16, 0, 0), "neck_1": (18, 0, 0), "neck_2": (12, 0, 0), "neck_3": (8, 0, 0), "neck_4": (6, 0, 0), "head": (-62, 0, 0)},
        "2.32": {"body_2": (6, 0, 0),  "body_1": (8, 0, 0),  "neck_1": (8, 0, 0),  "neck_2": (6, 0, 0),  "neck_3": (4, 0, 0), "neck_4": (2, 0, 0), "head": (-26, 0, 0)},
        "2.8":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(we_bones, {"0.0": [-1, -4, 2], "1.10": [-6, -16, 12], "1.96": [12, 20, -8], "2.32": [4, 8, -2], "2.8": [-1, -4, 2]}, easing="easeInOutSine")
    for bname in LOWER_BODY_BONES:
        base_s = LOWER_SWAVE_BASE_YAW[bname]
        we_bones[bname] = {
            "rotation": {"0.0": [0, base_s, 0], "0.48": [0, 24, 0], "1.15": [-10, 6, 0], "1.96": [-8, 0, 0], "2.32": [-3, round(base_s * 0.5, 2), 0], "2.8": kf([0, base_s, 0], "easeInOutSine")}
        }
    anims["serpent_world_eater"] = {"animation_length": 2.8, "bones": we_bones}

    # -------------------------------------------------------------------------
    # V. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG (SERPENT GUARD & COUNTER — HỒI THẾ 0.40s–0.42s CUỐI VỀ S-CURVE IDLE!)
    # -------------------------------------------------------------------------
    # Guard 1: Khiên Bạnh Cổ Hổ Mang (`serpent_hood_aegis`, 1.50s — hồi thế 0.40s cuối `1.10 -> 1.50`!)
    aegis_bones = {
        "jaw": {"rotation": {"0.0": [6, 0, 0], "0.22": [2, 0, 0], "1.10": [2, 0, 0], "1.5": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(aegis_bones, {
        "0.0":  {},
        "0.22": {"body_2": (8, 0, 0), "body_1": (10, 0, 0), "neck_1": (12, 0, 0), "neck_2": (8, 0, 0), "neck_3": (-12, 0, 0), "neck_4": (-14, 0, 0), "head": (-14, 0, 0)},
        "1.10": {"body_2": (8, 0, 0), "body_1": (10, 0, 0), "neck_1": (12, 0, 0), "neck_2": (8, 0, 0), "neck_3": (-12, 0, 0), "neck_4": (-14, 0, 0), "head": (-14, 0, 0)},
        "1.5":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(aegis_bones, {"0.0": [-1, -4, 2], "0.20": [-4, -68, -6], "1.10": [-4, -68, -6], "1.5": [-1, -4, 2]},
                        easing="easeInOutSine", tier_scales=(0.95, 1.00, 0.92))
    add_lower_swave_static(aegis_bones, "0.0", "1.5")
    anims["serpent_hood_aegis"] = {"animation_length": 1.5, "bones": aegis_bones}

    # Guard 2: Lắc Đầu Gạt Kiếm (`serpent_fang_deflect`, 0.80s — hồi thế 0.42s cuối `0.38 -> 0.80`!)
    deflect_bones = {
        "jaw": {"rotation": {"0.0": [8, 0, 0], "0.16": [48, 0, 0], "0.38": [12, 0, 0], "0.8": kf([6, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(deflect_bones, {
        "0.0":  {},
        "0.14": {"body_2": (4, -12, -5), "body_1": (6, -16, -6), "neck_1": (6, -16, -6), "neck_2": (4, -14, -6), "neck_3": (2, -14, -6), "neck_4": (2, -12, -6), "head": (-20, -26, -20)},
        "0.38": {"body_2": (6,  16,  6), "body_1": (8,  18,  8), "neck_1": (8,  20,  8), "neck_2": (6,  18,  8), "neck_3": (4,  18,  8), "neck_4": (4,  16,  8), "head": (-26,  38,  22)},
        "0.8":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(deflect_bones, {"0.0": [-1, -4, 2], "0.38": [-5, -14, 8], "0.8": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(deflect_bones, "0.0", "0.8")
    anims["serpent_fang_deflect"] = {"animation_length": 0.8, "bones": deflect_bones}

    # Guard 3: Lột Xác Thuấn Di (`serpent_shed_skin_slip`, 0.90s — hồi thế 0.40s cuối `0.50 -> 0.90`!)
    shed_bones = {
        "pivot_center": {"position": {"0.0": [0, 0, 0], "0.25": [0, -8, 12], "0.50": [0, 2, -6], "0.9": kf([0, 0, 0], "easeInOutSine")}},
    }
    add_upright_chain(shed_bones, {
        "0.0":  {},
        "0.25": {"body_2": (12, -10, 0), "body_1": (14, -12, 0), "neck_1": (14, -12, 0), "neck_2": (10, -10, 0), "neck_3": (6, -8, 0), "head": (-50, 0, 0)},
        "0.50": {"body_2": (4,   12, 0), "body_1": (6,   12, 0), "neck_1": (4,    8, 0), "head": (-12, 0, 0)},
        "0.9":  {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(shed_bones, {"0.0": [-1, -4, 2], "0.25": [14, 24, -10], "0.50": [-5, -14, 8], "0.9": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(shed_bones, "0.0", "0.9")
    anims["serpent_shed_skin_slip"] = {"animation_length": 0.9, "bones": shed_bones}

    # Hệ thống: Phase 2 Transition (`serpent_phase_change`, 5.50s — hồi thế 0.50s cuối `5.00 -> 5.50`!) & Death (`serpent_death`, 2.60s)
    p2_bones = {
        "pivot_center": {"position": {"0.0": [0, 0, 0], "1.5": [0, 4, 0], "5.0": [0, 5, 0], "5.5": kf([0, 0, 0], "easeInOutSine")}},
        "jaw":    {"rotation": {"0.0": [8, 0, 0], "1.2": [66, 0, 0], "5.0": [58, 0, 0], "5.5": kf([6, 0, 0], "easeInOutSine")}},
        "tongue": {"position": {"0.0": [0, 0, 2], "1.4": [0, 0, -9], "5.0": [0, 0, -8], "5.5": kf([0, 0, 2], "easeInOutSine")}},
    }
    add_upright_chain(p2_bones, {
        "0.0": {},
        "1.2": {"body_2": (-4, 0, 0), "body_1": (-6, 0, 0), "neck_1": (-8, 0, 0), "neck_2": (-6, 0, 0), "neck_3": (-6, 0, 0), "neck_4": (-6, 0, 0), "head": (-36, 0, 0)},
        "2.7": {"body_2": (-4, 0, 0), "body_1": (-6, 0, 0), "neck_1": (-8, 0, 0), "neck_2": (-6, 0, 0), "neck_3": (-6, 0, 0), "neck_4": (-6, 0, 0), "head": (-40, 16, 0)},
        "5.0": {"body_2": (-3, 0, 0), "body_1": (-5, 0, 0), "neck_1": (-6, 0, 0), "neck_2": (-5, 0, 0), "neck_3": (-5, 0, 0), "neck_4": (-5, 0, 0), "head": (-34, -10, 0)},
        "5.5": {},
    }, easing="easeInOutSine")
    add_hood_3tier_anim(p2_bones, {"0.0": [-1, -4, 2], "1.2": [-8, -18, 12], "5.0": [-8, -18, 12], "5.5": [-1, -4, 2]}, easing="easeInOutSine")
    add_lower_swave_static(p2_bones, "0.0", "5.5")
    anims["serpent_phase_change"] = {"animation_length": 5.5, "bones": p2_bones}

    death_bones = {
        "pivot_center": {"position": {"0.0": [0, 0, 0], "2.6": [0, -2, 0]}},
        "body_2": {"rotation": {"0.0": [-15, 0, 0], "1.2": [-4, 10, 14],  "2.6": [0, 16, 26]}},
        "body_1": {"rotation": {"0.0": [-22, 0, 0], "1.2": [-4, 10, 12],  "2.6": [0, 14, 18]}},
        "neck_1": {"rotation": {"0.0": [-25, 0, 0], "2.6": [0, 12, 12]}},
        "neck_2": {"rotation": {"0.0": [-18, 0, 0], "2.6": [0, 10, 10]}},
        "neck_3": {"rotation": {"0.0": [-10, 0, 0], "2.6": [0, 8, 10]}},
        "neck_4": {"rotation": {"0.0": [0, 0, 0],   "2.6": [0, 8, 8]}},
        "head":   {"rotation": {"0.0": [90, 0, 0],  "2.6": [4, 14, 22]}},
        "jaw":    {"rotation": {"0.0": [8, 0, 0],   "1.2": [48, 0, 0], "2.6": [34, 0, 0]}},
        "tongue": {"position": {"0.0": [0, 0, 2],   "2.6": [0, 0, -9]}},
    }
    add_hood_3tier_anim(death_bones, {"0.0": [-1, -4, 2], "2.6": [16, 26, -12]})
    add_lower_swave_static(death_bones, "0.0", "2.6")
    anims["serpent_death"] = {"loop": "hold_on_last_frame", "animation_length": 2.6, "bones": death_bones}

    out = ASSETS / "animations" / "entity" / "jormungandr.animation.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        json.dump({"format_version": "1.8.0", "animations": anims}, f, indent=2)
    print(f"ANIM_OK: {out} ({len(anims)} animations)")
    return anims


# =============================================================================
# 4. KIỂM ĐỊNH FORWARD KINEMATICS + RENDER PREVIEW 3D (FRONT, SIDE S-CURVE, TOP S-WAVE, CLOSE-UP BELLY JOINT)
# =============================================================================
def sample_anim_bone(anim_bone: dict, t_sec: float) -> tuple[list[float], list[float]]:
    def interp_channel(ch):
        if ch is None:
            return [0.0, 0.0, 0.0]
        if isinstance(ch, list):
            return [float(v) for v in ch]
        pts = []
        for k, v in ch.items():
            vec = v["vector"] if isinstance(v, dict) else v
            pts.append((float(k), [float(x) for x in vec]))
        pts.sort(key=lambda x: x[0])
        if t_sec <= pts[0][0]:
            return pts[0][1]
        if t_sec >= pts[-1][0]:
            return pts[-1][1]
        for i in range(len(pts) - 1):
            t0, v0 = pts[i]
            t1, v1 = pts[i + 1]
            if t0 <= t_sec <= t1:
                f = (t_sec - t0) / max(1e-6, t1 - t0)
                return [v0[j] + (v1[j] - v0[j]) * f for j in range(3)]
        return pts[-1][1]
    return interp_channel(anim_bone.get("rotation")), interp_channel(anim_bone.get("position"))


def compute_fk_world_cubes(geo: dict, anim: dict | None = None, t_sec: float = 0.0):
    bones = geo["minecraft:geometry"][0]["bones"]
    by_name = {b["name"]: b for b in bones}
    world_M = {}

    def get_M(bname: str) -> np.ndarray:
        if bname in world_M:
            return world_M[bname]
        b = by_name[bname]
        parent_M = get_M(b["parent"]) if "parent" in b else np.eye(4, dtype=np.float64)
        bind_rot = b.get("rotation", [0.0, 0.0, 0.0])
        a_rot, a_pos = ([0.0, 0.0, 0.0], [0.0, 0.0, 0.0])
        if anim is not None and bname in anim.get("bones", {}):
            a_rot, a_pos = sample_anim_bone(anim["bones"][bname], t_sec)
        tot_rot = [bind_rot[j] + a_rot[j] for j in range(3)]
        local_M = mat_4x4_around_pivot(b["pivot"], tot_rot, a_pos)
        M = parent_M @ local_M
        world_M[bname] = M
        return M

    tex_path = ASSETS / "textures" / "entity" / "jormungandr.png"
    tex_img = np.array(Image.open(tex_path).convert("RGB"))

    out_boxes = []
    for b in bones:
        M_bone = get_M(b["name"])
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            inf = c.get("inflate", 0.0)
            x0, x1 = ox - inf, ox + sx + inf
            y0, y1 = oy - inf, oy + sy + inf
            z0, z1 = oz - inf, oz + sz + inf
            corners = np.array([
                [x0, y0, z0, 1], [x1, y0, z0, 1], [x1, y1, z0, 1], [x0, y1, z0, 1],
                [x0, y0, z1, 1], [x1, y0, z1, 1], [x1, y1, z1, 1], [x0, y1, z1, 1],
            ], dtype=np.float64)
            if "rotation" in c:
                Mc = mat_4x4_around_pivot(c["pivot"], c["rotation"])
                corners = (Mc @ corners.T).T
            wc = (M_bone @ corners.T).T[:, :3]
            uv_n = c["uv"]["down"]["uv"] if b["name"].startswith("hood") else c["uv"]["north"]["uv"]
            uv_s = c["uv"]["down"]["uv_size"] if b["name"].startswith("hood") else c["uv"]["north"]["uv_size"]
            cx_uv = min(TEX_W - 1, max(0, int(uv_n[0] + uv_s[0] * 0.5)))
            cy_uv = min(TEX_H - 1, max(0, int(uv_n[1] + uv_s[1] * 0.5)))
            col = tuple(int(v) for v in tex_img[cy_uv, cx_uv])
            out_boxes.append((b["name"], wc, col))
    return out_boxes, world_M


def render_preview_sheet(geo: dict, anims: dict) -> None:
    """Xuất sheet 4 góc nhìn chuẩn Combat Idle v6: Front Hood, Full Side S-Curve, Top S-Wave, & Side Close-Up Khớp Bụng/Cổ!"""
    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    W, H = 640, 520
    sheet = Image.new("RGB", (W * 2, H * 2), (18, 20, 28))

    FACES = [
        (0, 1, 2, 3), (4, 5, 6, 7),
        (0, 1, 5, 4), (2, 3, 7, 6),
        (1, 2, 6, 5), (0, 3, 7, 4),
    ]

    def draw_view(boxes, title: str, proj_fn, dst_xy):
        img = Image.new("RGB", (W, H), (22, 24, 34))
        d = ImageDraw.Draw(img)
        polys = []
        pts_all = []
        for bname, wc, col in boxes:
            p3 = np.array([proj_fn(v) for v in wc])
            pts_all.append(p3[:, :2])
            for fi in FACES:
                fp = p3[list(fi)]
                v1 = fp[1] - fp[0]
                v2 = fp[2] - fp[0]
                n = np.cross(v1, v2)
                n_len = float(np.linalg.norm(n))
                shade = 0.62 + 0.38 * abs(n[2] / max(1e-6, n_len))
                sc = tuple(min(255, max(0, int(c * shade))) for c in col)
                depth = float(np.mean(fp[:, 2]))
                polys.append((depth, [(float(pt[0]), float(pt[1])) for pt in fp], sc))

        pts_cat = np.vstack(pts_all)
        umin, vmin = pts_cat.min(axis=0)
        umax, vmax = pts_cat.max(axis=0)
        pad = 36.0
        scale = min((W - 2 * pad) / max(1.0, umax - umin), (H - 2 * pad - 24.0) / max(1.0, vmax - vmin))
        cx = 0.5 * (umin + umax)
        cy = 0.5 * (vmin + vmax)

        polys.sort(key=lambda x: x[0])
        for _, pts2, sc in polys:
            sp = [(W * 0.5 + (px - cx) * scale, H * 0.5 + 12.0 - (py - cy) * scale) for px, py in pts2]
            d.polygon(sp, fill=sc, outline=(10, 11, 16))
        d.text((14, 10), title, fill=(235, 225, 255))
        sheet.paste(img, dst_xy)

    idle_boxes, _ = compute_fk_world_cubes(geo, anims["serpent_combat_idle"], 0.0)

    # 1. Front View (Combat Idle — kiểm tra mang giọt nước thuôn mượt `hood_left/right_1..3` & đầu ngang +90°!)
    front_set = {"pivot_center", "body_2", "body_1", "chest", "neck_1", "neck_2", "neck_3", "neck_4",
                 "head", "jaw", "tongue", "horn_l", "horn_r",
                 "hood_left_1", "hood_right_1", "hood_left_2", "hood_right_2", "hood_left_3", "hood_right_3"}
    front_boxes = [b for b in idle_boxes if b[0] in front_set]
    draw_view(front_boxes, "1. FRONT VIEW (Combat Idle): Sleek 3-Tier Teardrop Hood (10/15/7u, Yaw +-15, Roll +-8)",
              lambda v: (v[0], v[1], -v[2]), (0, 0))

    # 2. Full Side Profile (Combat Idle — toàn thân S-Curve 6 đốt + thân dưới uốn sóng!)
    draw_view(idle_boxes, "2. FULL SIDE PROFILE (Combat Idle): Smooth 6-Seg S-Curve Spine",
              lambda v: (v[2], v[1], v[0]), (W, 0))

    # 3. Top-Down Combat Idle (uốn sóng ngang chữ S ±8-10 deg qua từng nhóm 4 đốt `body_3..tail_tip`!)
    draw_view(idle_boxes, "3. TOP VIEW (Combat Idle): Grounded S-Wave +-8..10 deg (4-Seg Groups)",
              lambda v: (v[2], v[0], v[1]), (0, H))

    # 4. Side Close-Up (Zoom sát đường cong bụng/cổ `body_3 -> pivot -> body_2 -> body_1 -> neck_1..4 -> head`!)
    closeup_set = front_set | {"body_3", "body_4"}
    closeup_boxes = [b for b in idle_boxes if b[0] in closeup_set]
    draw_view(closeup_boxes, "4. SIDE CLOSE-UP (Belly-Neck S-Curve): Zero 90-Deg Kink / Smooth Ventral Scales",
              lambda v: (v[2], v[1], v[0]), (W, H))

    out_png = PREVIEW_DIR / "jormungandr_v6_sheet.png"
    sheet.save(out_png)
    print(f"PREVIEW_OK: {out_png}")

    # Xuất thêm sheet cận cảnh 4 góc ĐẦU + MANG CỔ (Front, Back như ảnh người chơi, 3/4 Hero, Side Close-Up) theo 1:1 GeckoLib!
    head_sheet = Image.new("RGB", (W * 2, H * 2), (18, 20, 28))
    head_hood_set = {"neck_1", "neck_2", "neck_3", "neck_4", "head", "jaw", "tongue", "horn_l", "horn_r",
                     "hood_left_1", "hood_right_1", "hood_left_2", "hood_right_2", "hood_left_3", "hood_right_3"}
    hh_boxes = [b for b in idle_boxes if b[0] in head_hood_set]

    def draw_head_view(boxes, title: str, proj_fn, dst_xy):
        img = Image.new("RGB", (W, H), (22, 24, 34))
        d = ImageDraw.Draw(img)
        polys = []
        pts_all = []
        for bname, wc, col in boxes:
            p3 = np.array([proj_fn(v) for v in wc])
            pts_all.append(p3[:, :2])
            for fi in FACES:
                fp = p3[list(fi)]
                v1 = fp[1] - fp[0]
                v2 = fp[2] - fp[0]
                n = np.cross(v1, v2)
                n_len = float(np.linalg.norm(n))
                shade = 0.62 + 0.38 * abs(n[2] / max(1e-6, n_len))
                sc = tuple(min(255, max(0, int(c * shade))) for c in col)
                depth = float(np.mean(fp[:, 2]))
                polys.append((depth, [(float(pt[0]), float(pt[1])) for pt in fp], sc))
        pts_cat = np.vstack(pts_all)
        umin, vmin = pts_cat.min(axis=0)
        umax, vmax = pts_cat.max(axis=0)
        pad = 36.0
        scale = min((W - 2 * pad) / max(1.0, umax - umin), (H - 2 * pad - 24.0) / max(1.0, vmax - vmin))
        cx, cy = 0.5 * (umin + umax), 0.5 * (vmin + vmax)
        polys.sort(key=lambda x: x[0])
        for _, pts2, sc in polys:
            sp = [(W * 0.5 + (px - cx) * scale, H * 0.5 + 12.0 - (py - cy) * scale) for px, py in pts2]
            d.polygon(sp, fill=sc, outline=(10, 11, 16))
        d.text((14, 10), title, fill=(235, 225, 255))
        head_sheet.paste(img, dst_xy)

    c34, s34 = math.cos(math.radians(32.0)), math.sin(math.radians(32.0))
    cp, sp_a = math.cos(math.radians(12.0)), math.sin(math.radians(12.0))
    draw_head_view(hh_boxes, "1. FRONT HEAD + HOOD (1:1 GeckoLib)", lambda v: (-v[0], v[1], -v[2]), (0, 0))
    draw_head_view(hh_boxes, "2. BACK HEAD + HOOD (1:1 GeckoLib)", lambda v: (v[0], v[1], v[2]), (W, 0))
    draw_head_view(hh_boxes, "3. 3/4 HERO VIEW (1:1 GeckoLib)",
                   lambda v: (-v[0] * c34 + v[2] * s34, v[1] * cp - (-v[0] * s34 - v[2] * c34) * sp_a, -v[0] * s34 - v[2] * c34), (0, H))
    draw_head_view(hh_boxes, "4. SIDE PROFILE HEAD + HORNS + HOOD (1:1 GeckoLib)", lambda v: (v[2], v[1], v[0]), (W, H))

    head_png = PREVIEW_DIR / "jormungandr_head_preview.png"
    head_sheet.save(head_png)
    print(f"HEAD_PREVIEW_OK: {head_png}")


def verify_rig_fk(geo: dict, anims: dict) -> None:
    bones = geo["minecraft:geometry"][0]["bones"]
    by_name = {b["name"]: b for b in bones}

    # 1. Xác minh cấu trúc 2 nhánh S-Curve v6
    expected_upper = ["pivot_center", "body_2", "body_1", "chest", "neck_1", "neck_2", "neck_3", "neck_4", "head"]
    for i in range(1, len(expected_upper)):
        assert by_name[expected_upper[i]]["parent"] == expected_upper[i - 1], f"Broken upper chain at {expected_upper[i]}"

    expected_lower = ["pivot_center"] + LOWER_BODY_BONES
    for i in range(1, len(expected_lower)):
        assert by_name[expected_lower[i]]["parent"] == expected_lower[i - 1], f"Broken lower chain at {expected_lower[i]}"

    for child in ("jaw", "horn_l", "horn_r"):
        assert by_name[child]["parent"] == "head", f"{child} must parent to head"
    assert by_name["tongue"]["parent"] == "jaw"

    # Kiểm tra cấu trúc mang cổ 3 tầng mới `hood_left_1..3` & `hood_right_1..3` gắn trực tiếp `neck_3`, `neck_2`, `neck_1`!
    hood_specs_check = [
        ("hood_left_1", "hood_right_1", "neck_3", 15.2),
        ("hood_left_2", "hood_right_2", "neck_2", 15.7),
        ("hood_left_3", "hood_right_3", "neck_1", 16.0),
    ]
    for lname, rname, parent, n_rx in hood_specs_check:
        lb, rb = by_name[lname], by_name[rname]
        assert lb["parent"] == parent and rb["parent"] == parent, f"{lname}/{rname} must parent to {parent}"
        assert lb["pivot"][0] == 0.0 and rb["pivot"][0] == 0.0, f"{lname}/{rname} pivot X must be centered inside neck!"
        assert lb["rotation"] == [0.0, 8.0, -15.0] and rb["rotation"] == [0.0, -8.0, 15.0], "Hood Yaw ±15°, Roll ±8° mismatch!"
        # Kiểm tra gốc cắm ngập ít nhất 2.0 units vào bên trong thân cổ (`min_inner_x <= neck_rx - 2.0`)
        min_x_root = min(c["origin"][0] for c in lb["cubes"])
        assert min_x_root <= n_rx - 2.0, f"{lname} root not embedded >=2u inside neck: minX={min_x_root:.2f}, neckRx={n_rx}"

    # 2. Xác minh đúng 6 góc S-Curve trong `serpent_combat_idle` tại t=0.0 & đầu ngang tuyệt đối!
    idle = anims["serpent_combat_idle"]
    for bname, exp_pitch in (("body_2", -15.0), ("body_1", -22.0), ("neck_1", -25.0),
                             ("neck_2", -18.0), ("neck_3", -10.0), ("head", 90.0)):
        rot0, _ = sample_anim_bone(idle["bones"][bname], 0.0)
        assert abs(rot0[0] - exp_pitch) < 0.05, f"Combat idle {bname} pitch={rot0[0]} != {exp_pitch}"

    _, world_M = compute_fk_world_cubes(geo, idle, 0.0)
    # Vector hướng mõm đầu (-Z cục bộ) trong Combat Idle phải nằm ngang tuyệt đối (|y| < 0.02, z < -0.99)!
    head_fwd = world_M["head"][:3, :3] @ np.array([0.0, 0.0, -1.0])
    assert abs(head_fwd[1]) < 0.02 and head_fwd[2] < -0.99, f"Head not horizontal in Combat Idle: fwd={head_fwd}"

    # 3. Xác minh thân dưới `body_3..tail_tip` bám mặt đất (`minY ≈ 0.0`) & uốn sóng ngang ±8°..±10.5°!
    for bname in LOWER_BODY_BONES:
        if bname != "tail_tip":
            min_y = min(c["origin"][1] for c in by_name[bname]["cubes"])
            assert -0.5 <= min_y <= 1.2, f"{bname} floating/sunk: minY={min_y:.2f} px"
        yaws = [abs((kv["vector"] if isinstance(kv, dict) else kv)[1]) for kv in idle["bones"][bname]["rotation"].values()]
        assert 7.5 <= max(yaws) <= 10.6, f"{bname} idle S-wave yaw {max(yaws):.2f} outside +-8..10 deg!"

    # 4. Xác minh TOÀN BỘ 18 animation kỹ năng/đòn đánh đều hồi thế 0.35s–0.50s cuối về ĐÚNG dáng đứng S-Curve!
    upright_skill_anims = [
        "serpent_emerge", "serpent_viper_strike", "serpent_hood_sweep", "serpent_tail_whip",
        "serpent_tail_spear_slam", "serpent_constrictor_spin", "serpent_venom_roar", "serpent_fang_barrage",
        "serpent_subterranean_ambush", "serpent_coiling_death_domain", "serpent_hood_gale_slash",
        "serpent_phantom_mirage", "serpent_gorgon_glare", "serpent_world_eater",
        "serpent_hood_aegis", "serpent_fang_deflect", "serpent_shed_skin_slip", "serpent_phase_change",
    ]
    for sname in upright_skill_anims:
        sanim = anims[sname]
        end_t = float(sanim["animation_length"])
        # Kiểm tra giai đoạn hồi thế cuối cùng của `head` nằm đúng khoảng 0.35s - 0.50s!
        head_times = sorted(float(k) for k in sanim["bones"]["head"]["rotation"].keys())
        recov_span = head_times[-1] - head_times[-2]
        assert 0.34 <= recov_span <= 0.52, f"{sname} recovery span {recov_span:.2f}s outside 0.35-0.50s!"
        for bname, exp_pitch in SCURVE_BASE_PITCH.items():
            rot_end, _ = sample_anim_bone(sanim["bones"][bname], end_t)
            assert abs(rot_end[0] - exp_pitch) < 0.05 and abs(rot_end[1]) < 0.05 and abs(rot_end[2]) < 0.05, (
                f"{sname} end pose {bname}={rot_end} != S-Curve [{exp_pitch}, 0, 0]"
            )
        _, end_M = compute_fk_world_cubes(geo, sanim, end_t)
        h_fwd = end_M["head"][:3, :3] @ np.array([0.0, 0.0, -1.0])
        h_pos = end_M["head"] @ np.array([by_name["head"]["pivot"][0], by_name["head"]["pivot"][1], by_name["head"]["pivot"][2], 1.0])
        assert abs(h_fwd[1]) < 0.02 and h_fwd[2] < -0.99 and h_pos[1] > 112.0, (
            f"{sname} collapsed at end: headY={h_pos[1]:.1f}, fwd={h_fwd}"
        )

    # 5. Xác minh mọi xương được tham chiếu trong 24 animation đều tồn tại trong model
    for aname, adata in anims.items():
        for bname in adata.get("bones", {}).keys():
            assert bname in by_name, f"Animation {aname} references missing bone '{bname}'"

    print(
        f"FK_VERIFY_OK: v6 S-Curve Rig verified | 6-seg arch (-15/-22/-25/-18/-10/+90 -> headFwd=({head_fwd[0]:.2f},{head_fwd[1]:.2f},{head_fwd[2]:.2f})) "
        f"| {len(upright_skill_anims)}/18 skill anims recover 0.35-0.50s to exact S-Curve (headY>112px, 0 collapse) "
        f"| body_3..tail_tip grounded S-wave (+-8..10 deg, 4-seg groups) | {len(anims)}/24 anims 100% matched!"
    )


if __name__ == "__main__":
    backup_v3_once()
    geo_data, total_cubes = build_geo()
    build_textures()
    anim_data = build_animations()
    verify_rig_fk(geo_data, anim_data)
    render_preview_sheet(geo_data, anim_data)
    print(f"ALL_DONE: Jormungandr v6 S-Curve rebuilt ({total_cubes} cubes, {TEX_W}x{TEX_H}, 24 animations)")

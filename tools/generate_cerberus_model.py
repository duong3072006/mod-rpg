#!/usr/bin/env python3
"""
Bộ sinh Model + 10 Texture 512x512 (Tactile Pixel-Art đồng bộ 1:1 với `cerberus_armor` v6)
cho Boss Cerberus (abyssalrpg:cerberus) — Chúa Tể Chó Săn Địa Ngục v8 (Muscular Hellhound Sovereign):

1. Phom dáng `.geo.json` (dựng mới cho cả `cerberus.geo.json` 38 bone & `cerberus_single.geo.json` 30 bone,
   giữ nguyên 100% tên xương, phân cấp, bind-pose `[0, 0, 0]` và toàn bộ locator để tương thích 100% với 23 animation v7):
   - Thu gọn chiều dài thân ~15% (`61.5 -> 52.0`), nâng cao & mở rộng lồng ngực/vai cơ bắp vạm vỡ, thóp gọn bụng eo sau.
   - Chuyển 4 chân từ dáng bò thằn lằn sang **dáng Chó Săn Địa Ngục cơ bắp khớp chân sói (digitigrade)** đứng cao ráo, oai vệ.
   - Bổ sung **3 vòng cổ sắt hun khói có gai + các mắt xích đứt 3D rỗng lòng** quanh gốc 3 chiếc cổ (kết nối thẩm mỹ trực tiếp với `cerberus_armor`).
   - Xóa sạch toàn bộ que gai nâu thẳng dài cắm xiên ở vai/lưng/khuỷu; thay bằng **bờm lông cháy xù dày & hàng gai đá hắc diện ngắn vuốt xuôi sống lưng**.
   - Chỉnh **răng nanh vát sắc, so le độ dài (nanh trước dài vượt trội)** và **xóa hoàn toàn miếng dán lửa 2D phẳng ở chóp đuôi**,
     thay bằng **chóp đuôi 3D bờm lông cháy xù bọc gai xương cong ôm lõi than hồng nứt vỡ sắc nét**.

2. Base Texture & `_glowmask.png` (`512x512` x 5 biến thể: normal, enraged, alpha, fire, shadow):
   - Xóa bỏ 100% vân lưới gạch vuông, màu nhựa nâu kẻ sọc và mảng cam gạch phẳng lì ở bụng/cổ chân/bàn chân!
   - Đồng bộ chuẩn chất liệu pixel-art sắc nét từ `cerberus_armor`:
     * Da thú hắc diện nứt vỡ hữu cơ 4 sắc độ (`#120D14 -> #1E1724 -> #2E2438 -> #493C56`, vết sẹo `#5E526B`) bằng cụm pixel + Bayer dithering.
     * Lông bờm cháy xù xếp tầng sắc nét (`layered jagged pixel fur tufts`) cho cổ, vai, sống lưng & chóp đuôi.
     * Sừng xương cháy / hắc diện đen tro (`#15111B -> #4A4052`) có vân xước nhám & khe nứt nhiệt mảnh ở gốc/chóp, ĐỒNG BỘ cho cả 3 đầu.
     * Chỉ phân hóa màu mắt & khe mạch năng lượng mảnh trên má giữa 3 đầu (Fire cam vàng / Alpha đỏ rực / Shadow tím năng lượng).
     * Bụng & chân tối màu chỉ rỉ khe nứt nham thạch mảnh từ kẽ giáp kèm loang đỏ sẫm dạng pixel dither.
     * Khoang miệng pixel nham thạch tách bậc sắc cạnh (`#120A10` sâu cổ họng -> `#9E1B08` -> `#FF6A00` -> `#FFF5B8`).

Chạy: python tools/generate_cerberus_model.py
(KHÔNG ghi đè `cerberus.animation.json` v7 23 animation!)
"""

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
PREVIEW_DIR = ROOT / "tools" / "cerberus_previews"

TEX_W = 512
TEX_H = 512

# Vùng vật liệu trên atlas 512x512 (x0, y0, w, h) — 0 chồng lấn, dùng chung 100% cho Phase 1 & Phase 2!
MAT = {
    # Hàng 0 (y=0..128)
    "OBS_HIDE":          (  0,   0, 128, 128),  # Da thú hắc diện nứt vỡ hữu cơ (#120D14 -> #493C56 + sẹo #5E526B)
    "OBS_HIDE_CRACKED":  (128,   0, 128, 128),  # Da hắc diện sần vai/đùi có khe nứt nham thạch mảnh + pixel dither đỏ sẫm
    "BELLY_DARK_SEAMS":  (256,   0, 128, 128),  # Bụng/ức tối màu có khe nhiệt mảnh rỉ giữa kẽ giáp (0 cam gạch phẳng!)
    "CHAIN_LINK":        (384,   0, 128, 128),  # Mắt xích sắt hun khói 3D rỗng lòng (alpha-cutout sắc nét, nối cổ!)

    # Hàng 1 (y=128..256)
    "CHARRED_HORN":      (  0, 128, 128, 128),  # Sừng xương cháy / hắc diện đen tro (#15111B -> #4A4052) đồng bộ cả 3 đầu!
    "LIMB_DARK_SEAM":    (128, 128, 128, 128),  # Cẳng chân da hắc diện tối có khe nhiệt mảnh dọc gân chân (0 cam gạch!)
    "PAW_DARK_OBSIDIAN": (256, 128, 128, 128),  # Bàn chân sói tối màu nứt vảy + khe nhiệt nhỏ ở khớp ngón (0 cam gạch!)
    "CHARRED_FUR":       (384, 128, 128, 128),  # Lông bờm cháy xù xếp tầng sắc nét (layered jagged pixel fur tufts!)

    # Hàng 2 (y=256..384)
    "HEAD_ALPHA":        (  0, 256, 128, 128),  # Da hắc diện đầu Alpha + khe mạch năng lượng mảnh trên má (đỏ-vàng)
    "HEAD_FIRE":         (128, 256, 128, 128),  # Da hắc diện đầu Fire + khe mạch năng lượng mảnh trên má (cam-vàng)
    "HEAD_SHADOW":       (256, 256, 128, 128),  # Da hắc diện đầu Shadow + khe mạch năng lượng mảnh trên má (tím)
    "MOUTH_MAGMA":       (384, 256, 128, 128),  # Họng lửa pixel nham thạch tách bậc sắc cạnh (tối cổ họng -> #FFF5B8/#FF6A00!)

    # Hàng 3a (y=384..448)
    "EYE_ALPHA":         (  0, 384,  64,  64),  # Mắt Alpha sắc bậc (đỏ rực / đổi theo biến thể Phase 2)
    "EYE_FIRE":          ( 64, 384,  64,  64),  # Mắt Fire sắc bậc (vàng-cam rực)
    "EYE_SHADOW":        (128, 384,  64,  64),  # Mắt Shadow sắc bậc (tím năng lượng rực)
    "FANG_IVORY":        (192, 384,  64,  64),  # Răng nanh ngà vát sắc (#625766 -> #F7F2E8)
    "CLAW_OBSIDIAN":     (256, 384,  64,  64),  # Móng vuốt hắc diện sắc lạnh (#120D14 -> #746980)
    "IRON_SMOKED":       (320, 384,  64,  64),  # Sắt hun khói sắc cạnh (#18141D -> #6B6375) cho 3 vòng cổ có gai & còng chân!
    "MAGMA_CORE":        (384, 384,  64,  64),  # Lõi than hồng nứt vỡ sắc cạnh cho chóp đuôi 3D & kẽ ngực!
    "FUR_SCORCHED":      (448, 384,  64,  64),  # Chỏm lông cháy xù có mũi than hồng rực cho chóp đuôi 3D!

    # Hàng 3b (y=448..512)
    "EMPTY_TRANS":       (  0, 448,  16,  16),  # Ô trong suốt tuyệt đối cho cạnh mỏng mắt xích cutout
    "DARK_JOINT":        (256, 448, 128,  64),  # Khớp lồng tối sâu nối kín cổ/thân/đuôi/chân
    "SPINE_OBSIDIAN":    (384, 448, 128,  64),  # Hàng gai đá hắc diện ngắn vuốt xuôi sống lưng & đuôi
}


def verify_mat_layout() -> None:
    occ = np.zeros((TEX_H, TEX_W), dtype=np.int32)
    for k, (x0, y0, w, h) in MAT.items():
        assert 0 <= x0 and 0 <= y0 and x0 + w <= TEX_W and y0 + h <= TEX_H, f"OOB: {k}"
        assert occ[y0:y0 + h, x0:x0 + w].sum() == 0, f"Overlap in MAT: {k}"
        occ[y0:y0 + h, x0:x0 + w] = 1


def bedrock_rot_matrix(rot_deg):
    """Ma trận xoay CHÍNH XÁC 100% theo GeckoLib 4.8.3: R_true(rx, ry, rz) = Rz(-rz) @ Ry(+ry) @ Rx(-rx)."""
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


def uv_face(mat_key: str, pad: int = 2, sub_u=(0.0, 1.0), sub_v=(0.0, 1.0)) -> dict:
    x0, y0, w, h = MAT[mat_key]
    iw, ih = max(2, w - 2 * pad), max(2, h - 2 * pad)
    ux = int(round(x0 + pad + sub_u[0] * iw))
    uy = int(round(y0 + pad + sub_v[0] * ih))
    uw = max(2, int(round((sub_u[1] - sub_u[0]) * iw)))
    uh = max(2, int(round((sub_v[1] - sub_v[0]) * ih)))
    return {"uv": [ux, uy], "uv_size": [uw, uh]}


def uv_box(mat_key: str, pad: int = 2, sub_u=(0.0, 1.0), sub_v=(0.0, 1.0),
           face_overrides: dict | None = None, transparent_edges: tuple = ()) -> dict:
    f = uv_face(mat_key, pad=pad, sub_u=sub_u, sub_v=sub_v)
    uvs = {"north": f, "south": f, "east": f, "west": f, "up": f, "down": f}
    if face_overrides:
        for side, spec in face_overrides.items():
            if isinstance(spec, str):
                uvs[side] = uv_face(spec, pad=pad)
            else:
                mk, su, sv = spec
                uvs[side] = uv_face(mk, pad=pad, sub_u=su, sub_v=sv)
    if transparent_edges:
        trans = uv_face("EMPTY_TRANS", pad=2)
        for side in transparent_edges:
            uvs[side] = trans
    return uvs


def make_cube(origin, size, mat: str, rot=None, pivot=None,
              sub_u=(0.0, 1.0), sub_v=(0.0, 1.0), pad: int = 2,
              face_overrides: dict | None = None,
              transparent_edges: tuple = ()) -> dict:
    ox, oy, oz = float(origin[0]), float(origin[1]), float(origin[2])
    sx, sy, sz = float(size[0]), float(size[1]), float(size[2])
    uvs = uv_box(mat, pad=pad, sub_u=sub_u, sub_v=sub_v,
                 face_overrides=face_overrides, transparent_edges=transparent_edges)
    c = {
        "origin": [round(ox, 3), round(oy, 3), round(oz, 3)],
        "size": [round(sx, 3), round(sy, 3), round(sz, 3)],
        "uv": uvs,
    }
    if rot is not None and any(abs(v) > 1e-4 for v in rot):
        if pivot is None:
            pivot = [ox + sx * 0.5, oy + sy * 0.5, oz + sz * 0.5]
        c["pivot"] = [round(float(pivot[0]), 3), round(float(pivot[1]), 3), round(float(pivot[2]), 3)]
        c["rotation"] = [round(float(rot[0]), 2), round(float(rot[1]), 2), round(float(rot[2]), 2)]
    return c


def make_centered_cube(center, size, mat: str, rot=None, pad: int = 2,
                       face_overrides: dict | None = None,
                       transparent_edges: tuple = ()) -> dict:
    cx, cy, cz = center
    sx, sy, sz = size
    return make_cube([cx - sx * 0.5, cy - sy * 0.5, cz - sz * 0.5], [sx, sy, sz], mat,
                     rot=rot, pivot=[cx, cy, cz], pad=pad,
                     face_overrides=face_overrides, transparent_edges=transparent_edges)


def add_chain_rod(out_list: list, p_start, p_end, thickness_a: float, thickness_b: float,
                  segments: int, mat: str, overlap: float = 0.28, sub_v_span=(0.0, 1.0),
                  face_overrides: dict | None = None, aspect_z: float = 1.0) -> None:
    """Dựng thanh/sừng/chân/móng/nanh liền khối dọc p_start -> p_end kiểm định chặt với R_true GeckoLib."""
    a = np.array(p_start, dtype=np.float64)
    b = np.array(p_end, dtype=np.float64)
    vec = b - a
    total_len = float(np.linalg.norm(vec))
    if total_len < 1e-4:
        return
    u_dir = vec / total_len
    horiz = math.hypot(u_dir[0], u_dir[2])
    a_rad = math.atan2(horiz, u_dir[1])
    ry_rad = math.atan2(u_dir[0], u_dir[2]) if horiz > 1e-5 else 0.0
    rot_deg = [-math.degrees(a_rad), +math.degrees(ry_rad), 0.0]

    chk = bedrock_rot_matrix(rot_deg) @ np.array([0.0, 1.0, 0.0], dtype=np.float64)
    assert np.allclose(chk, u_dir, atol=1e-3), f"Rod vector mismatch: {chk} vs {u_dir}"

    for i in range(segments):
        t0 = i / float(segments)
        t1 = (i + 1) / float(segments)
        tm = 0.5 * (t0 + t1)
        tx = thickness_a + (thickness_b - thickness_a) * tm
        tz = tx * aspect_z
        p0 = a + vec * t0
        seg_len = (total_len / segments) + overlap
        v0 = sub_v_span[0] + (sub_v_span[1] - sub_v_span[0]) * t0
        v1 = sub_v_span[0] + (sub_v_span[1] - sub_v_span[0]) * t1
        out_list.append(make_cube(
            [p0[0] - tx * 0.5, p0[1] - overlap * 0.35, p0[2] - tz * 0.5],
            [tx, seg_len, tz],
            mat,
            rot=rot_deg,
            pivot=p0.tolist(),
            sub_v=(v0, v1),
            face_overrides=face_overrides,
        ))


def add_curved_horn(out_list: list, pts: list, r_start: float, r_end: float,
                    mat: str = "CHARRED_HORN", segments_per_span: int = 3) -> None:
    """Dựng sừng xương cháy / hắc diện cong thuôn nhọn (đồng bộ chất liệu `CHARRED_HORN`, 0 đốt nhựa sọc đen!)."""
    n = len(pts) - 1
    for i in range(n):
        t0 = i / float(n)
        t1 = (i + 1) / float(n)
        ra = r_start + (r_end - r_start) * t0
        rb = r_start + (r_end - r_start) * t1
        add_chain_rod(out_list, pts[i], pts[i + 1], ra, rb, segments_per_span, mat,
                      overlap=0.42, sub_v_span=(t0, t1), aspect_z=1.06)


def add_dangling_chain(out_list: list, p0, p1, link_count: int = 3,
                       link_w: float = 2.6, link_t: float = 0.95, normal_hint=(0.0, 0.0, -1.0)) -> None:
    """Dựng dây xích sắt hun khói 3D đứt rủ (mắt xích lỗ rỗng `CHAIN_LINK` vuông góc xen kẽ giống `cerberus_armor`!)."""
    a = np.array(p0, dtype=np.float64)
    b = np.array(p1, dtype=np.float64)
    d = b - a
    total_len = float(np.linalg.norm(d))
    if total_len < 1e-4:
        return
    ez = d / total_len
    up = np.array(normal_hint, dtype=np.float64)
    up /= max(1e-5, float(np.linalg.norm(up)))
    if abs(float(np.dot(ez, up))) > 0.92:
        up = np.array([1.0, 0.0, 0.0], dtype=np.float64)
    ex = np.cross(up, ez)
    ex /= max(1e-5, float(np.linalg.norm(ex)))
    ey = np.cross(ez, ex)
    ey /= max(1e-5, float(np.linalg.norm(ey)))
    rot = matrix_to_bedrock_euler(np.column_stack([ex, ey, ez]))

    seg_len = total_len / float(link_count)
    for i in range(link_count):
        mid = a + d * ((i + 0.5) / float(link_count))
        l_len = seg_len * 1.28
        if i % 2 == 0:
            out_list.append(make_centered_cube(
                tuple(mid), (link_w, link_t, l_len), "IRON_SMOKED", rot=rot,
                face_overrides={"up": "CHAIN_LINK", "down": "CHAIN_LINK",
                                "east": "IRON_SMOKED", "west": "IRON_SMOKED",
                                "north": "IRON_SMOKED", "south": "IRON_SMOKED"},
            ))
        else:
            out_list.append(make_centered_cube(
                tuple(mid), (link_t, link_w * 0.94, l_len), "IRON_SMOKED", rot=rot,
                face_overrides={"east": "CHAIN_LINK", "west": "CHAIN_LINK",
                                "up": "IRON_SMOKED", "down": "IRON_SMOKED",
                                "north": "IRON_SMOKED", "south": "IRON_SMOKED"},
            ))


def add_local_box_in_frame(out_list: list, frame_origin, frame_yaw_deg: float, frame_pitch_deg: float,
                           loc_min, loc_size, mat: str, extra_rot=(0.0, 0.0, 0.0),
                           face_overrides: dict | None = None) -> None:
    """Đặt cube trong hệ cục bộ cổ/đầu rồi xoay theo `frame_yaw_deg` (giữ `bone.rotation = [0, 0, 0]`!)."""
    o = np.array(frame_origin, dtype=np.float64)
    lm = np.array(loc_min, dtype=np.float64)
    ls = np.array(loc_size, dtype=np.float64)
    lc = lm + ls * 0.5
    R_f = bedrock_rot_matrix([frame_pitch_deg, frame_yaw_deg, 0.0])
    wc = o + R_f @ lc
    tot_rot = [frame_pitch_deg + extra_rot[0], frame_yaw_deg + extra_rot[1], extra_rot[2]]
    out_list.append(make_cube(
        [wc[0] - ls[0] * 0.5, wc[1] - ls[1] * 0.5, wc[2] - ls[2] * 0.5],
        ls.tolist(),
        mat,
        rot=tot_rot,
        pivot=wc.tolist(),
        face_overrides=face_overrides,
    ))


def transform_pt(frame_origin, yaw_deg: float, pitch_deg: float, loc_pt) -> list:
    o = np.array(frame_origin, dtype=np.float64)
    R_f = bedrock_rot_matrix([pitch_deg, yaw_deg, 0.0])
    return (o + R_f @ np.array(loc_pt, dtype=np.float64)).tolist()


# =============================================================================
# 1. CỤM CỔ + VÒNG CỔ SẮT CÓ GAI & XÍCH ĐỨT + ĐẦU CHÓ SĂN ĐỊA NGỤC + HÀM RĂNG SO LE
# =============================================================================
def build_head_unit(bones: list, idx: int, neck_root: list, fan_yaw_deg: float,
                    role: str, head_scale: float = 1.0) -> list:
    head_mat = {"FIRE": "HEAD_FIRE", "ALPHA": "HEAD_ALPHA", "SHADOW": "HEAD_SHADOW"}[role]
    eye_mat  = {"FIRE": "EYE_FIRE",  "ALPHA": "EYE_ALPHA",  "SHADOW": "EYE_SHADOW"}[role]

    nr = np.array(neck_root, dtype=np.float64)
    R_fan = bedrock_rot_matrix([0.0, fan_yaw_deg, 0.0])
    # Cổ chó săn cơ bắp ngẩng cao oai vệ về trước (-Z)
    upper_piv = (nr + R_fan @ np.array([0.0, 3.8 * head_scale, -9.2 * head_scale])).tolist()
    head_piv  = (nr + R_fan @ np.array([0.0, 6.4 * head_scale, -17.6 * head_scale])).tolist()

    # --- A. CỔ DƯỚI (`neck_1/2/3`) + VÒNG CỔ SẮT HUN KHÓI CÓ GAI & XÍCH ĐỨT + BỜM LÔNG XÙ ---
    n1c = []
    # Khớp lồng cổ-vai kín
    add_local_box_in_frame(n1c, nr, fan_yaw_deg, 0.0,
                           [-6.6 * head_scale, -6.0 * head_scale, -3.8 * head_scale],
                           [13.2 * head_scale, 12.2 * head_scale, 8.2 * head_scale],
                           "DARK_JOINT", face_overrides={"down": "BELLY_DARK_SEAMS"})
    # Thân cổ cơ bắp bọc lông bờm cháy xù ở trên/hai bên & da tối có khe nhiệt mảnh ở họng dưới
    add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                           [-5.8 * head_scale, -4.6 * head_scale, -10.8 * head_scale],
                           [11.6 * head_scale, 10.6 * head_scale, 11.4 * head_scale],
                           "CHARRED_FUR", face_overrides={"down": "BELLY_DARK_SEAMS"})
    # Chỏm bờm lông cháy xù dày phủ dọc sống gáy & hai bên cổ + hàng gai đá ngắn vuốt xuôi!
    for side in (-1, 1):
        for k in range(3):
            add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                                   [(4.8 if side > 0 else -7.4) * head_scale, (-1.8 + k * 2.8) * head_scale, (-9.8 + k * 2.8) * head_scale],
                                   [2.6 * head_scale, 4.2 * head_scale, 5.2 * head_scale],
                                   "CHARRED_FUR", extra_rot=(-18.0, side * -12.0, side * 18.0))
    for k in range(3):
        add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                               [-3.8 * head_scale, 4.8 * head_scale, (-9.6 + k * 3.3) * head_scale],
                               [7.6 * head_scale, 3.6 * head_scale, 4.4 * head_scale],
                               "CHARRED_FUR", extra_rot=(-28.0, 0.0, 0.0))
        add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                               [-1.5 * head_scale, 7.2 * head_scale, (-8.8 + k * 3.3) * head_scale],
                               [3.0 * head_scale, 2.8 * head_scale, 3.4 * head_scale],
                               "SPINE_OBSIDIAN", extra_rot=(-40.0, 0.0, 0.0))

    # VÒNG CỔ SẮT HUN KHÓI CÓ GAI & MẮT XÍCH ĐỨT RỦ QUANH GỐC CỔ (kết nối 1:1 với Cerberus Armor!)
    collar_z = -4.2 * head_scale
    collar_r_x = 6.7 * head_scale
    collar_r_y = 6.1 * head_scale
    # 4 thanh vòng cổ bát giác dày bằng sắt hun khói
    add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                           [-collar_r_x, collar_r_y - 1.1 * head_scale, collar_z - 1.7 * head_scale],
                           [collar_r_x * 2.0, 2.1 * head_scale, 3.4 * head_scale], "IRON_SMOKED")
    add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                           [-collar_r_x, -collar_r_y - 0.9 * head_scale, collar_z - 1.7 * head_scale],
                           [collar_r_x * 2.0, 2.2 * head_scale, 3.4 * head_scale], "IRON_SMOKED")
    for side in (-1, 1):
        add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                               [(collar_r_x - 1.1 * head_scale) if side > 0 else -(collar_r_x + 1.0 * head_scale),
                                -collar_r_y, collar_z - 1.7 * head_scale],
                               [2.1 * head_scale, collar_r_y * 2.0, 3.4 * head_scale], "IRON_SMOKED")
    # 6 gai sắt rèn chĩa ra quanh vòng cổ!
    for ang_deg in (-150, -90, -35, +35, +90, +150):
        ar = math.radians(ang_deg)
        sx0 = math.sin(ar) * (collar_r_x + 0.4 * head_scale)
        sy0 = math.cos(ar) * (collar_r_y + 0.4 * head_scale)
        sx1 = math.sin(ar) * (collar_r_x + 3.6 * head_scale)
        sy1 = math.cos(ar) * (collar_r_y + 3.4 * head_scale)
        p_sb = transform_pt(nr, fan_yaw_deg, -14.0, [sx0, sy0, collar_z])
        p_st = transform_pt(nr, fan_yaw_deg, -14.0, [sx1, sy1, collar_z + 0.9 * head_scale])
        add_chain_rod(n1c, p_sb, p_st, 1.55 * head_scale, 0.34 * head_scale, 2, "IRON_SMOKED", overlap=0.14)
    # Khóa vòng neo xích & 3 mắt xích sắt đứt rủ dưới cổ!
    add_local_box_in_frame(n1c, nr, fan_yaw_deg, -14.0,
                           [-1.7 * head_scale, -collar_r_y - 2.3 * head_scale, collar_z - 1.5 * head_scale],
                           [3.4 * head_scale, 2.4 * head_scale, 3.0 * head_scale], "IRON_SMOKED")
    ch_p0 = transform_pt(nr, fan_yaw_deg, -14.0, [0.0, -collar_r_y - 2.2 * head_scale, collar_z - 0.5 * head_scale])
    ch_p1 = [ch_p0[0] + math.sin(math.radians(-fan_yaw_deg)) * 1.4,
             ch_p0[1] - (8.8 if idx == 2 else 7.4) * head_scale,
             ch_p0[2] - 1.8 * head_scale]
    add_dangling_chain(n1c, ch_p0, ch_p1, link_count=3, link_w=2.4 * head_scale, link_t=0.88 * head_scale,
                       normal_hint=(0.0, 0.0, -1.0))

    bones.append({
        "name": f"neck_{idx}",
        "parent": "chest",
        "pivot": [round(float(nr[0]), 3), round(float(nr[1]), 3), round(float(nr[2]), 3)],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": n1c,
    })

    # --- B. CỔ TRÊN (`neck_1/2/3_upper`) — LÔNG BỜM XÙ CHẢY NGƯỢC & CƠ HỌNG TỐI ---
    n2c = []
    add_local_box_in_frame(n2c, upper_piv, fan_yaw_deg, 0.0,
                           [-5.3 * head_scale, -4.5 * head_scale, -2.4 * head_scale],
                           [10.6 * head_scale, 9.4 * head_scale, 5.4 * head_scale],
                           "DARK_JOINT", face_overrides={"down": "BELLY_DARK_SEAMS"})
    add_local_box_in_frame(n2c, upper_piv, fan_yaw_deg, -8.0,
                           [-5.1 * head_scale, -4.4 * head_scale, -9.8 * head_scale],
                           [10.2 * head_scale, 9.2 * head_scale, 10.4 * head_scale],
                           "OBS_HIDE", face_overrides={"up": "CHARRED_FUR", "down": "BELLY_DARK_SEAMS"})
    # Bờm lông dày ôm gáy cổ trên & hàng gai sống gáy ngắn vuốt xuôi
    for side in (-1, 1):
        for k in range(3):
            add_local_box_in_frame(n2c, upper_piv, fan_yaw_deg, -8.0,
                                   [(4.3 if side > 0 else -6.8) * head_scale, (-1.8 + k * 2.6) * head_scale, (-8.8 + k * 2.6) * head_scale],
                                   [2.5 * head_scale, 3.6 * head_scale, 4.8 * head_scale],
                                   "CHARRED_FUR", extra_rot=(-16.0, side * -12.0, side * 16.0))
    for k in range(3):
        add_local_box_in_frame(n2c, upper_piv, fan_yaw_deg, -8.0,
                               [-3.4 * head_scale, 4.2 * head_scale, (-8.8 + k * 3.0) * head_scale],
                               [6.8 * head_scale, 3.2 * head_scale, 4.0 * head_scale],
                               "CHARRED_FUR", extra_rot=(-30.0, 0.0, 0.0))
        add_local_box_in_frame(n2c, upper_piv, fan_yaw_deg, -8.0,
                               [-1.3 * head_scale, 6.4 * head_scale, (-8.2 + k * 3.0) * head_scale],
                               [2.6 * head_scale, 2.4 * head_scale, 3.0 * head_scale],
                               "SPINE_OBSIDIAN", extra_rot=(-42.0, 0.0, 0.0))

    bones.append({
        "name": f"neck_{idx}_upper",
        "parent": f"neck_{idx}",
        "pivot": [round(float(upper_piv[0]), 3), round(float(upper_piv[1]), 3), round(float(upper_piv[2]), 3)],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": n2c,
    })

    # --- C. ĐẦU CHÓ SĂN ĐỊA NGỤC SẮC SẢO (`head_1/2/3`) — ĐỒNG BỘ SỪNG XƯƠNG CHÁY + TAI SÓI + RĂNG SO LE! ---
    hs = head_scale * 1.16
    hc = []
    # Sọ sói săn mạnh mẽ (bờm lông ôm đỉnh sau, da hắc diện nứt vỡ + mạch năng lượng má ở hai bên!)
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-5.6 * hs, -3.0 * hs, -8.6 * hs],
                           [11.2 * hs, 8.6 * hs, 9.6 * hs],
                           head_mat, face_overrides={"up": "CHARRED_FUR", "down": "MOUTH_MAGMA"})
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-4.4 * hs, 4.6 * hs, -9.2 * hs],
                           [8.8 * hs, 2.4 * hs, 9.2 * hs],
                           "CHARRED_FUR", extra_rot=(6.0, 0.0, 0.0))
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-2.8 * hs, 6.0 * hs, -8.4 * hs],
                           [5.6 * hs, 1.8 * hs, 7.6 * hs],
                           "OBS_HIDE", extra_rot=(8.0, 0.0, 0.0))

    # Gò má sói sắc cạnh có mạch năng lượng riêng từng đầu (`head_mat`) + chân mày xếch + đôi mắt rực sáng!
    for side in (-1, 1):
        # Tấm má sau mang mạch năng lượng tinh tế trên `_glowmask.png`
        add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                               [(4.7 if side > 0 else -7.1) * hs, -2.5 * hs, -9.6 * hs],
                               [2.4 * hs, 5.8 * hs, 8.8 * hs],
                               head_mat, extra_rot=(0.0, side * -10.0, side * 12.0))
        # Chỏm lông bờm má rủ xéo ra sau kiểu sói săn
        add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                               [(5.4 if side > 0 else -7.6) * hs, -3.4 * hs, -4.4 * hs],
                               [2.2 * hs, 4.4 * hs, 6.2 * hs],
                               "CHARRED_FUR", extra_rot=(-12.0, side * -18.0, side * 20.0))
        add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                               [(4.0 if side > 0 else -6.2) * hs, -1.6 * hs, -15.4 * hs],
                               [2.2 * hs, 3.8 * hs, 6.6 * hs],
                               "OBS_HIDE", extra_rot=(4.0, side * -12.0, side * 8.0))
        # Gờ mày xếch dữ tợn che trên hốc mắt
        add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                               [(2.9 if side > 0 else -6.3) * hs, 3.7 * hs, -13.4 * hs],
                               [3.4 * hs, 2.0 * hs, 7.4 * hs],
                               "OBS_HIDE", extra_rot=(14.0, side * -10.0, side * -18.0))
        # ĐÔI MẮT XẾCH PIXEL SẮC BẬC (Đỏ Alpha / Vàng Cam Fire / Tím Shadow!)
        add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                               [(4.35 if side > 0 else -5.85) * hs, 1.75 * hs, -12.8 * hs],
                               [1.5 * hs, 1.65 * hs, 3.8 * hs],
                               eye_mat, extra_rot=(15.0, side * -10.0, 0.0))
        add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                               [(4.45 if side > 0 else -5.75) * hs, 0.85 * hs, -12.4 * hs],
                               [1.3 * hs, 0.90 * hs, 3.5 * hs],
                               "DARK_JOINT", extra_rot=(14.0, side * -10.0, 0.0))

    # Mõm sói săn dài khỏe 3 bậc thuôn nhọn (da hắc diện nứt vỡ, 0 lưới gạch!) + chóp mũi đen + sống mũi gồ
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-4.4 * hs, -1.2 * hs, -15.8 * hs],
                           [8.8 * hs, 5.0 * hs, 8.2 * hs],
                           "OBS_HIDE", face_overrides={"down": "MOUTH_MAGMA"})
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-3.4 * hs, -0.8 * hs, -21.2 * hs],
                           [6.8 * hs, 4.2 * hs, 6.0 * hs],
                           "OBS_HIDE", face_overrides={"down": "MOUTH_MAGMA"})
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-2.3 * hs, -0.4 * hs, -23.4 * hs],
                           [4.6 * hs, 3.2 * hs, 2.8 * hs],
                           "OBS_HIDE", face_overrides={"down": "MOUTH_MAGMA"})
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-1.7 * hs, 3.3 * hs, -21.6 * hs],
                           [3.4 * hs, 1.5 * hs, 11.8 * hs],
                           "OBS_HIDE_CRACKED", extra_rot=(7.0, 0.0, 0.0))
    # Chóp mũi sói tối sắc nét + lỗ mũi
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-1.6 * hs, 1.6 * hs, -24.1 * hs],
                           [3.2 * hs, 1.8 * hs, 1.4 * hs], "DARK_JOINT")
    for side in (-1, 1):
        add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                               [(3.2 if side > 0 else -4.4) * hs, -1.2 * hs, -20.8 * hs],
                               [1.2 * hs, 1.3 * hs, 12.2 * hs], "OBS_HIDE")

    # Khoang vòm họng lửa pixel sắc bậc (`MOUTH_MAGMA`)
    add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                           [-3.6 * hs, -1.9 * hs, -20.6 * hs],
                           [7.2 * hs, 1.2 * hs, 14.8 * hs], "MOUTH_MAGMA")

    # RĂNG NANH HÀM TRÊN VÁT SẮC, SO LE ĐỘ DÀI (NANH TRƯỚC DÀI VƯỢT TRỘI HƠN HẲN RĂNG HÀM SAU!)
    for side in (-1, 1):
        # Cặp nanh sói trước dài vát nhọn hơi cong hướng vào trong
        p_fb = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 2.9 * hs, -0.7 * hs, -20.4 * hs])
        p_fm = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 2.95 * hs, -3.4 * hs, -20.9 * hs])
        p_ft = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 2.75 * hs, -5.6 * hs, -20.4 * hs])
        add_chain_rod(hc, p_fb, p_fm, 1.55 * hs, 0.92 * hs, 2, "FANG_IVORY", overlap=0.16)
        add_chain_rod(hc, p_fm, p_ft, 0.90 * hs, 0.24 * hs, 2, "FANG_IVORY", overlap=0.12)

        # Hàng răng hàm vát nhọn so le độ dài (răng nanh phụ dài, răng kẽ ngắn, vát nhọn thay vì cột vuông!)
        tooth_specs = [
            # (tz,    tlen,  base_w)
            (-18.2, 2.35, 0.92),
            (-16.2, 1.35, 0.72),
            (-14.2, 2.05, 0.86),
            (-12.2, 1.15, 0.68),
            (-10.2, 1.70, 0.80),
            ( -8.4, 1.05, 0.66),
        ]
        for tz, tlen, bw in tooth_specs:
            bx = side * (3.55 - (-tz - 8.4) * 0.04) * hs
            p0 = transform_pt(head_piv, fan_yaw_deg, 4.0, [bx, -1.0 * hs, tz * hs])
            p1 = transform_pt(head_piv, fan_yaw_deg, 4.0, [bx * 0.96, (-1.0 - tlen) * hs, (tz + 0.35) * hs])
            add_chain_rod(hc, p0, p1, bw * hs, 0.20 * hs, 2, "FANG_IVORY", overlap=0.10)
    # 4 răng cửa trước mảnh sắc so le
    for tx_o, tl in ((-1.7, 1.75), (-0.6, 1.30), (+0.6, 1.30), (+1.7, 1.75)):
        p0 = transform_pt(head_piv, fan_yaw_deg, 4.0, [tx_o * hs, -0.8 * hs, -22.8 * hs])
        p1 = transform_pt(head_piv, fan_yaw_deg, 4.0, [tx_o * hs, (-0.8 - tl) * hs, -23.0 * hs])
        add_chain_rod(hc, p0, p1, 0.72 * hs, 0.18 * hs, 2, "FANG_IVORY", overlap=0.08)

    # ĐÔI TAI SÓI NHỌN VUỐT NGƯỢC + SỪNG XƯƠNG CHÁY ĐỒNG BỘ CHẤT LIỆU `CHARRED_HORN` CHO CẢ 3 ĐẦU!
    for side in (-1, 1):
        # Đôi tai sói săn sắc nhọn vểnh hơi ngả về sau (đồng nhất dáng Chó Săn Địa Ngục trên cả 3 đầu!)
        e0 = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 4.4 * hs, 5.2 * hs, -4.8 * hs])
        e1 = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 6.2 * hs, 10.6 * hs, +0.4 * hs])
        e2 = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 7.0 * hs, 14.4 * hs, +4.4 * hs])
        add_chain_rod(hc, e0, e1, 2.6 * hs, 1.5 * hs, 2, "CHARRED_FUR", overlap=0.22, aspect_z=0.72)
        add_chain_rod(hc, e1, e2, 1.45 * hs, 0.34 * hs, 2, "OBS_HIDE", overlap=0.16, aspect_z=0.68)

        # Cặp sừng xương cháy / hắc diện đen tro (`CHARRED_HORN`) vuốt cong uy nghi (Alpha cao vương miện hơn nhẹ!)
        if role == "ALPHA":
            c_pts = [
                transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 3.8 * hs, 5.4 * hs, -7.2 * hs]),
                transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 6.6 * hs, 9.2 * hs, -2.8 * hs]),
                transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 8.2 * hs, 14.6 * hs, +2.6 * hs]),
                transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 7.2 * hs, 19.2 * hs, +6.2 * hs]),
            ]
            add_curved_horn(hc, c_pts, 2.4 * hs, 0.45 * hs, "CHARRED_HORN", segments_per_span=3)
            # Cặp gai sừng phụ trán gọn sắc đồng bộ `CHARRED_HORN`
            a0 = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 2.4 * hs, 6.2 * hs, -9.6 * hs])
            a1 = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 4.0 * hs, 10.6 * hs, -4.6 * hs])
            add_chain_rod(hc, a0, a1, 1.45 * hs, 0.35 * hs, 2, "CHARRED_HORN", overlap=0.18)
        else:
            # Fire & Shadow dùng ĐÚNG 1 chất liệu `CHARRED_HORN` đồng bộ với Alpha, dáng vuốt ngược sắc gọn cân đối!
            h_pts = [
                transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 3.8 * hs, 5.2 * hs, -6.8 * hs]),
                transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 6.8 * hs, 8.6 * hs, -1.6 * hs]),
                transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 7.8 * hs, 12.8 * hs, +4.8 * hs]),
            ]
            add_curved_horn(hc, h_pts, 2.2 * hs, 0.42 * hs, "CHARRED_HORN", segments_per_span=3)
            # Gai má nhỏ vuốt ngược đồng bộ `CHARRED_HORN`
            g0 = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 5.0 * hs, 0.4 * hs, -5.8 * hs])
            g1 = transform_pt(head_piv, fan_yaw_deg, 4.0, [side * 7.4 * hs, 2.4 * hs, +2.4 * hs])
            add_chain_rod(hc, g0, g1, 1.4 * hs, 0.30 * hs, 2, "CHARRED_HORN", overlap=0.16)

    if role == "ALPHA":
        # Mào vương miện đá ngắn vuốt ngược giữa trán Alpha
        for k in range(3):
            add_local_box_in_frame(hc, head_piv, fan_yaw_deg, 4.0,
                                   [(-1.2 + k * 0.18) * hs, (6.0 + k * 1.1) * hs, (-11.0 + k * 2.6) * hs],
                                   [(2.4 - k * 0.36) * hs, (3.2 - k * 0.45) * hs, (3.8 - k * 0.35) * hs],
                                   "SPINE_OBSIDIAN", extra_rot=(-26.0 - k * 5.0, 0.0, 0.0))

    loc_name = {1: "mouth_fire_l", 2: "mouth_fire_c", 3: "mouth_fire_r"}[idx]
    mouth_pt = transform_pt(head_piv, fan_yaw_deg, 4.0, [0.0, -2.5 * hs, -17.6 * hs])

    bones.append({
        "name": f"head_{idx}",
        "parent": f"neck_{idx}_upper",
        "pivot": [round(float(head_piv[0]), 3), round(float(head_piv[1]), 3), round(float(head_piv[2]), 3)],
        "rotation": [0.0, 0.0, 0.0],
        "locators": {
            loc_name: [round(mouth_pt[0], 3), round(mouth_pt[1], 3), round(mouth_pt[2], 3)],
        },
        "cubes": hc,
    })

    # --- D. HÀM DƯỚI (`jaw_1/2/3`) — HÁ GẦM LỘ HỌNG PIXEL NHAM THẠCH & RĂNG NANH SO LE VÁT SẮC! ---
    jaw_piv = transform_pt(head_piv, fan_yaw_deg, 4.0, [0.0, -2.7 * hs, -4.6 * hs])
    jc = []
    jaw_pitch = 16.0
    add_local_box_in_frame(jc, jaw_piv, fan_yaw_deg, jaw_pitch,
                           [-4.0 * hs, -2.6 * hs, -13.6 * hs],
                           [8.0 * hs, 2.6 * hs, 14.0 * hs],
                           "OBS_HIDE", face_overrides={"up": "MOUTH_MAGMA", "down": "BELLY_DARK_SEAMS"})
    add_local_box_in_frame(jc, jaw_piv, fan_yaw_deg, jaw_pitch,
                           [-3.0 * hs, -2.3 * hs, -18.0 * hs],
                           [6.0 * hs, 2.3 * hs, 5.0 * hs],
                           "OBS_HIDE", face_overrides={"up": "MOUTH_MAGMA", "down": "BELLY_DARK_SEAMS"})
    # Chỏm lông cằm rủ gọn + khoang lửa đáy hàm pixel tách bậc
    add_local_box_in_frame(jc, jaw_piv, fan_yaw_deg, jaw_pitch,
                           [-2.5 * hs, -3.2 * hs, -15.6 * hs],
                           [5.0 * hs, 1.3 * hs, 11.4 * hs], "CHARRED_FUR")
    add_local_box_in_frame(jc, jaw_piv, fan_yaw_deg, jaw_pitch,
                           [-3.0 * hs, -0.35 * hs, -16.8 * hs],
                           [6.0 * hs, 0.85 * hs, 14.4 * hs], "MOUTH_MAGMA")

    # Răng nanh dưới vát sắc so le (nanh trước lớn dài hơn!)
    for side in (-1, 1):
        p_lb = transform_pt(jaw_piv, fan_yaw_deg, jaw_pitch, [side * 2.4 * hs, 0.0, -16.6 * hs])
        p_lt = transform_pt(jaw_piv, fan_yaw_deg, jaw_pitch, [side * 2.3 * hs, 3.6 * hs, -17.1 * hs])
        add_chain_rod(jc, p_lb, p_lt, 1.28 * hs, 0.22 * hs, 3, "FANG_IVORY", overlap=0.14)
        for tz, tlen, bw in ((-14.4, 1.75, 0.78), (-12.4, 1.05, 0.64), (-10.4, 1.55, 0.74), (-8.4, 0.95, 0.62), (-6.4, 1.35, 0.68)):
            bx = side * (3.05 - (-tz - 6.4) * 0.04) * hs
            p0 = transform_pt(jaw_piv, fan_yaw_deg, jaw_pitch, [bx, 0.0, tz * hs])
            p1 = transform_pt(jaw_piv, fan_yaw_deg, jaw_pitch, [bx * 0.95, tlen * hs, (tz - 0.25) * hs])
            add_chain_rod(jc, p0, p1, bw * hs, 0.18 * hs, 2, "FANG_IVORY", overlap=0.08)
        # Má hàm vát cạnh
        add_local_box_in_frame(jc, jaw_piv, fan_yaw_deg, jaw_pitch,
                               [(3.6 if side > 0 else -5.0) * hs, -2.5 * hs, -13.6 * hs],
                               [1.4 * hs, 2.1 * hs, 10.4 * hs], "OBS_HIDE",
                               extra_rot=(0.0, side * -8.0, side * 12.0))

    bones.append({
        "name": f"jaw_{idx}",
        "parent": f"head_{idx}",
        "pivot": [round(float(jaw_piv[0]), 3), round(float(jaw_piv[1]), 3), round(float(jaw_piv[2]), 3)],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": jc,
    })
    return [round(mouth_pt[0], 2), round(mouth_pt[1], 2), round(mouth_pt[2], 2)]


# =============================================================================
# 2. BỐN CHÂN SÓI CƠ BẮP DÁNG DIGITIGRADE CAO RÁO + CÒNG SẮT HUN KHÓI (BỎ DÁNG THẰN LẰN!)
# =============================================================================
def build_leg_assembly(bones: list, leg_id: str, parent: str, side: int, is_front: bool,
                       hip: list, knee: list, ankle: list, paw_center: list) -> list:
    hp = np.array(hip, dtype=np.float64)
    kn = np.array(knee, dtype=np.float64)
    an = np.array(ankle, dtype=np.float64)
    pc = np.array(paw_center, dtype=np.float64)

    # 1. Bả vai / Đùi trên cơ bắp (`leg_fl`, `leg_fr`, `leg_bl`, `leg_br`)
    uc = []
    r_h = 6.4 if is_front else 6.6
    # Khối cơ vai / đùi sau căng tròn cơ bắp nối khít thân
    uc.append(make_cube([hp[0] - r_h * 0.92, hp[1] - r_h * 0.95, hp[2] - r_h * 1.15],
                        [r_h * 1.84, r_h * 1.90, r_h * 2.30], "OBS_HIDE_CRACKED",
                        face_overrides={"up": "CHARRED_FUR"}))
    # Bờm lông xù phủ mép trên vai/hông nối mượt xuống chân
    uc.append(make_cube([hp[0] - r_h * 0.85 + side * 1.2, hp[1] + r_h * 0.35, hp[2] - r_h * 1.05],
                        [r_h * 1.55, 4.4, r_h * 2.05], "CHARRED_FUR",
                        rot=[0.0, 0.0, side * 18.0], pivot=hp.tolist()))
    # Thân bắp tay trước / đùi sau cơ bắp thon dần xuống khuỷu/kheo chân sói (dùng `OBS_HIDE` sạch trên 6 đốt -> 0 lặp khe sáng!)
    add_chain_rod(uc, hp, kn, 10.6 if is_front else 11.4, 7.6 if is_front else 7.4,
                  6, "OBS_HIDE", overlap=0.90, aspect_z=1.28)
    add_chain_rod(uc, hp + np.array([side * 2.4, 1.0, -0.8]),
                  kn + np.array([side * 1.8, 0.8, 0.4]),
                  4.8, 3.6, 4, "OBS_HIDE", overlap=0.55, aspect_z=1.32)
    # 1 tấm cơ đùi ngoài duy nhất mang khe nứt nham thạch mảnh (không lặp trên từng đốt rod!)
    mid_leg = hp * 0.56 + kn * 0.44
    uc.append(make_centered_cube(
        (mid_leg + np.array([side * 3.8, 0.6, -0.6])).tolist(),
        [2.6, 9.2, 8.8], "OBS_HIDE_CRACKED", rot=[0.0, 0.0, side * 12.0],
    ))
    # Chùm lông cháy xù chảy dọc mặt sau cánh tay / đùi sau (tạo dáng sói săn cơ bắp!)
    add_chain_rod(uc, hp + np.array([side * 0.6, -1.2, +4.2]),
                  kn + np.array([side * 0.8, +0.6, +3.6]),
                  4.4, 2.8, 4, "CHARRED_FUR", overlap=0.50, aspect_z=0.92)
    # Khớp khuỷu/gối kín chắc + tấm bọc gối hắc diện
    uc.append(make_cube([kn[0] - 3.8, kn[1] - 3.8, kn[2] - 4.0], [7.6, 7.6, 8.0], "DARK_JOINT"))
    uc.append(make_cube([kn[0] - 2.6 + side * 1.2, kn[1] - 2.4, kn[2] - 4.4], [5.2, 4.8, 3.4], "SPINE_OBSIDIAN"))

    # Cựa đá ngắn vuốt xuôi sau khuỷu/kheo (XÓA hẳn cặp sừng nâu khổng lồ 18-đơn-vị cắm dựng đứng cũ!)
    if is_front:
        sp_pts = [
            (kn + np.array([side * 1.4, -0.8, +2.6])).tolist(),
            (kn + np.array([side * 2.8, +1.8, +6.6])).tolist(),
            (kn + np.array([side * 3.4, +4.6, +9.8])).tolist(),
        ]
        add_curved_horn(uc, sp_pts, 2.4, 0.48, "CHARRED_HORN", segments_per_span=2)
    else:
        # Khớp kheo chân sau sói (hock) sắc gọn kèm gai đá ngắn
        add_chain_rod(uc, kn + np.array([side * 0.8, 0.4, +2.8]),
                      kn + np.array([side * 1.6, +3.2, +7.2]), 2.2, 0.45, 3, "CHARRED_HORN")

    bones.append({
        "name": leg_id,
        "parent": parent,
        "pivot": [round(float(hp[0]), 3), round(float(hp[1]), 3), round(float(hp[2]), 3)],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": uc,
    })

    # 2. Cẳng chân dưới thon dài cơ bắp kiểu sói (`leg_*_lower`) + CÒNG SẮT HUN KHÓI CỔ CHÂN (0 cam gạch!)
    lc = []
    add_chain_rod(lc, kn, an, 7.0 if is_front else 6.8, 5.4 if is_front else 5.2,
                  6, "LIMB_DARK_SEAM", overlap=0.78, aspect_z=1.18)
    # Tấm giáp sống ống chân trước sắc gọn + chùm lông gân gót phía sau
    add_chain_rod(lc, kn + np.array([side * 0.8, -1.0, -2.0]),
                  an + np.array([side * 0.6, +0.8, -1.8]),
                  3.4, 2.6, 4, "OBS_HIDE", overlap=0.45)
    add_chain_rod(lc, kn + np.array([0.0, -1.6, +2.6]),
                  an + np.array([0.0, +2.0, +2.4]),
                  3.0, 1.8, 4, "CHARRED_FUR", overlap=0.40)
    # Còng sắt hun khói tối bọc cổ chân (kết nối thẩm mỹ trực tiếp với Cerberus Armor boots!)
    cuff_p = an + np.array([0.0, +1.8, 0.0])
    lc.append(make_centered_cube(cuff_p.tolist(), [6.8, 2.6, 7.4], "IRON_SMOKED"))
    lc.append(make_centered_cube((cuff_p + np.array([side * 3.6, 0.0, 0.0])).tolist(), [1.1, 1.6, 2.2], "IRON_SMOKED"))
    # Khớp cổ chân tối màu (0 cam gạch!)
    lc.append(make_cube([an[0] - 3.3, an[1] - 2.2, an[2] - 3.6], [6.6, 4.6, 7.2], "PAW_DARK_OBSIDIAN"))

    lower_name = f"{leg_id}_lower"
    bones.append({
        "name": lower_name,
        "parent": leg_id,
        "pivot": [round(float(kn[0]), 3), round(float(kn[1]), 3), round(float(kn[2]), 3)],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": lc,
    })

    # 3. Bàn chân sói cơ bắp tối màu (`foot_*`) — 4 ngón vuốt hắc diện sắc lạnh bám đất (0 mảng cam gạch!)
    fc = []
    # Xương bàn chân (pastern) nối chéo từ cổ chân digitigrade xuống đệm ngón!
    add_chain_rod(fc, an, np.array([pc[0], 2.2, pc[2] + 0.6]), 5.6, 6.6, 3, "PAW_DARK_OBSIDIAN", overlap=0.45, aspect_z=1.08)
    fc.append(make_cube([pc[0] - 4.6, 0.2, pc[2] - 4.2], [9.2, 3.8, 8.6], "PAW_DARK_OBSIDIAN",
                        face_overrides={"up": "OBS_HIDE"}))
    fc.append(make_cube([pc[0] - 3.8, 3.2, pc[2] - 3.2], [7.6, 1.8, 6.8], "OBS_HIDE"))

    # 4 ngón sói chụm gọn uy lực hướng về trước + 4 móng vuốt hắc diện sắc!
    toe_angles_deg = [-28.0, -9.5, +9.5, +28.0]
    toe_lens = [5.4, 7.0, 7.0, 5.2]
    yaw_bias = side * -6.0
    for ang_d, tlen in zip(toe_angles_deg, toe_lens):
        rad = math.radians(ang_d + yaw_bias)
        dir_xz = np.array([math.sin(rad), 0.0, -math.cos(rad)], dtype=np.float64)
        t_root  = np.array([pc[0], 1.7, pc[2]], dtype=np.float64) + dir_xz * 2.8
        t_knuck = t_root + dir_xz * (tlen * 0.56) + np.array([0.0, -0.20, 0.0])
        t_end   = t_knuck + dir_xz * (tlen * 0.48) + np.array([0.0, -0.42, 0.0])
        claw_tip = t_end + dir_xz * 4.4 + np.array([0.0, -0.82, 0.0])
        add_chain_rod(fc, t_root, t_knuck, 2.5, 2.2, 2, "PAW_DARK_OBSIDIAN", overlap=0.28, aspect_z=1.10)
        add_chain_rod(fc, t_knuck, t_end, 2.15, 1.75, 2, "OBS_HIDE", overlap=0.26, aspect_z=1.08)
        add_chain_rod(fc, t_end, claw_tip, 1.75, 0.36, 3, "CLAW_OBSIDIAN", overlap=0.20, aspect_z=1.04)
        fc.append(make_cube([t_knuck[0] - 1.2, t_knuck[1] + 0.5, t_knuck[2] - 1.2], [2.4, 1.2, 2.4], "SPINE_OBSIDIAN"))

    # Huyền đề (dewclaw) sau cổ chân đặc trưng của sói săn!
    dew_root = an + np.array([-side * 1.8, -1.6, +2.6])
    dew_tip  = dew_root + np.array([-side * 0.6, -2.0, +2.4])
    add_chain_rod(fc, dew_root, dew_tip, 1.35, 0.32, 2, "CLAW_OBSIDIAN", overlap=0.14)
    fc.append(make_cube([pc[0] - 2.3, 0.2, pc[2] + 3.2], [4.6, 2.6, 3.2], "PAW_DARK_OBSIDIAN"))

    foot_name = leg_id.replace("leg_", "foot_")
    pad_loc_name = leg_id.replace("leg_", "foot_pad_")
    bones.append({
        "name": foot_name,
        "parent": lower_name,
        "pivot": [round(float(an[0]), 3), round(float(an[1]), 3), round(float(an[2]), 3)],
        "rotation": [0.0, 0.0, 0.0],
        "locators": {
            pad_loc_name: [round(float(pc[0]), 3), 0.2, round(float(pc[2]), 3)],
        },
        "cubes": fc,
    })
    return [round(float(pc[0]), 2), 0.2, round(float(pc[2]), 2)]


# =============================================================================
# 3. ĐUÔI CHÓ SĂN ĐỊA NGỤC 6 ĐỐT + CHÓP ĐUÔI 3D BỜM LÔNG CHÁY XÙ BỌC GAI XƯƠNG & LÕI THAN HỒNG!
#    (XÓA HOÀN TOÀN MIẾNG DÁN LỬA 2D PHẲNG Ở CHÓP ĐUÔI!)
# =============================================================================
def build_tail_assembly(bones: list, tail_start_y: float, tail_start_z: float) -> tuple[list, list]:
    # Đuôi sói săn cong uy lực hơi vểnh lên ở cuối (không kéo lê phẳng như thằn lằn!)
    # (seg_l, w_a, h_a, w_b, h_b, dy_delta)
    specs = [
        (9.5, 11.4, 9.8, 9.6, 8.4, -2.2),  # tail_1
        (9.5,  9.4, 8.2, 7.8, 7.0, -1.6),  # tail_2
        (9.5,  7.6, 6.8, 6.4, 5.8, -0.4),  # tail_3
        (9.2,  6.2, 5.6, 5.0, 4.6, +1.0),  # tail_4 (uốn vểnh uy vệ!)
        (9.0,  4.8, 4.4, 3.8, 3.6, +2.0),  # tail_5
        (8.8,  3.6, 3.4, 2.8, 2.8, +2.4),  # tail_6
    ]
    cur_y = tail_start_y
    cur_z = tail_start_z
    prev = "pelvis"

    for ti, (seg_l, wa, ha, wb, hb, dy) in enumerate(specs):
        idx = ti + 1
        tc = []
        y_mid = cur_y + dy * 0.5
        pitch = math.degrees(math.atan2(-dy, seg_l))
        tc.append(make_cube([-(wa * 0.44), cur_y - ha * 0.44, cur_z - 1.8],
                            [wa * 0.88, ha * 0.88, 3.6], "DARK_JOINT"))
        # Lõi đốt đuôi bọc da hắc diện tối (trên phủ bờm lông cháy xù, dưới có khe nhiệt mảnh tối màu!)
        tc.append(make_cube([-wa * 0.49, cur_y - ha * 0.49, cur_z - 0.4],
                            [wa * 0.98, ha * 0.98, seg_l * 0.56 + 1.0], "OBS_HIDE",
                            rot=[pitch, 0.0, 0.0], pivot=[0.0, cur_y, cur_z],
                            face_overrides={"up": "CHARRED_FUR", "down": "BELLY_DARK_SEAMS"}))
        tc.append(make_cube([-wb * 0.49, y_mid - hb * 0.49, cur_z + seg_l * 0.46],
                            [wb * 0.98, hb * 0.98, seg_l * 0.58 + 1.0], "OBS_HIDE_CRACKED" if ti < 3 else "OBS_HIDE",
                            rot=[pitch, 0.0, 0.0], pivot=[0.0, y_mid, cur_z + seg_l * 0.5],
                            face_overrides={"up": "CHARRED_FUR", "down": "BELLY_DARK_SEAMS"}))
        # Bờm lông xù & gai đá ngắn vuốt xuôi dọc sống đuôi
        for k in range(2):
            fk = 0.25 + k * 0.5
            rw = max(1.6, (wa + (wb - wa) * fk) * 0.44)
            rh = max(1.5, (ha + (hb - ha) * fk) * 0.36)
            yk = cur_y + dy * fk
            tc.append(make_cube([-rw * 0.5, yk + (ha + (hb - ha) * fk) * 0.36, cur_z + k * seg_l * 0.5],
                                [rw, rh, seg_l * 0.44], "SPINE_OBSIDIAN" if k == 0 else "CHARRED_FUR",
                                rot=[-34.0 + pitch, 0.0, 0.0], pivot=[0.0, yk + 1.0, cur_z + (k + 0.5) * seg_l * 0.5]))

        tname = f"tail_{idx}"
        bones.append({
            "name": tname,
            "parent": prev,
            "pivot": [0.0, round(cur_y, 3), round(cur_z, 3)],
            "rotation": [0.0, 0.0, 0.0],
            "cubes": tc,
        })
        cur_y += dy
        cur_z += seg_l
        prev = tname

    # --- CHÓP ĐUÔI 3D BỜM LÔNG CHÁY XÙ BỌC GAI XƯƠNG & LÕI THAN HỒNG NỨT VỠ (`tail_flame` — 0 MIẾNG DÁN 2D!) ---
    tf_piv = [0.0, round(cur_y, 3), round(cur_z - 0.8, 3)]
    tfc = []
    # 1. Còng sắt hun khói siết gốc chỏm đuôi
    tfc.append(make_centered_cube([0.0, cur_y, cur_z + 0.4], [4.2, 4.2, 2.4], "IRON_SMOKED"))

    # 2. Chỏm bờm lông cháy xù 3D xếp tầng nở rộ quanh gốc chóp đuôi (mở lộ rõ lõi than hồng nứt vỡ ở giữa!)
    tfc.append(make_centered_cube([0.0, cur_y + 0.3, cur_z + 3.4], [6.6, 6.2, 5.8], "CHARRED_FUR", rot=[-14.0, 0.0, 0.0]))
    for k in range(6):
        ang = (math.tau * k) / 6.0
        ox = math.cos(ang) * 3.2
        oy = math.sin(ang) * 3.0
        p0 = [ox * 0.65, cur_y + oy * 0.65, cur_z + 1.0]
        p1 = [ox * 1.48, cur_y + oy * 1.42 + 0.6, cur_z + 6.4]
        p2 = [ox * 1.55, cur_y + oy * 1.48 + 1.4, cur_z + 11.2]
        add_chain_rod(tfc, p0, p1, 2.8, 2.3, 2, "CHARRED_FUR", overlap=0.32)
        add_chain_rod(tfc, p1, p2, 2.2, 0.72, 2, "FUR_SCORCHED", overlap=0.22)

    # 3. 6 gai xương cháy / hắc diện cong vuốt ngược ôm lồng thoáng quanh lõi than hồng nứt vỡ!
    for k in range(6):
        ang = (math.tau * k) / 6.0 + math.pi / 6.0
        ca, sa = math.cos(ang), math.sin(ang)
        sp_pts = [
            [ca * 2.2, cur_y + sa * 2.2, cur_z + 1.2],
            [ca * 5.8, cur_y + sa * 5.6 + 1.0, cur_z + 7.2],
            [ca * 5.0, cur_y + sa * 4.8 + 2.4, cur_z + 14.0],
            [ca * 2.4, cur_y + sa * 2.4 + 3.8, cur_z + 19.0],
        ]
        add_curved_horn(tfc, sp_pts, 1.95, 0.38, "CHARRED_HORN", segments_per_span=2)

    # 4. LÕI THAN HỒNG NỨT VỠ 3D SẮC NÉT (`MAGMA_CORE`) nổi rực rõ từ mọi góc giữa lồng gai xương & bờm lông cháy xù!
    tfc.append(make_centered_cube([0.0, cur_y + 1.4, cur_z + 10.2], [6.2, 6.2, 7.4], "MAGMA_CORE", rot=[+16.0, 0.0, +45.0]))
    tfc.append(make_centered_cube([0.0, cur_y + 2.4, cur_z + 14.8], [4.0, 4.0, 5.2], "MAGMA_CORE", rot=[+14.0, +45.0, 0.0]))
    tfc.append(make_centered_cube([0.0, cur_y + 3.2, cur_z + 18.0], [2.0, 2.0, 3.2], "MAGMA_CORE", rot=[+12.0, 0.0, +45.0]))

    tail_fire_pt = [0.0, round(cur_y + 1.4, 2), round(cur_z + 10.2, 2)]
    tail_tip_pt  = [0.0, round(cur_y + 3.4, 2), round(cur_z + 19.0, 2)]
    bones.append({
        "name": "tail_flame",
        "parent": "tail_6",
        "pivot": tf_piv,
        "rotation": [0.0, 0.0, 0.0],
        "locators": {
            "tail_fire": tail_fire_pt,
            "tail_tip": tail_tip_pt,
        },
        "cubes": tfc,
    })
    return tail_fire_pt, tail_tip_pt


# =============================================================================
# 4. DỰNG TOÀN BỘ CERBERUS v8 — CHÓ SĂN ĐỊA NGỤC CƠ BẮP (`cerberus.geo.json` & `cerberus_single.geo.json`)
# =============================================================================
def build_cerberus_geo(single_head: bool = False) -> tuple[dict, int, dict]:
    verify_mat_layout()
    bones = []
    # Nâng cao trọng tâm thân lên `body_y = 35.5` (từ 29.5) + rút gọn chiều dài thân ~15% -> dáng chó săn cao ráo, ngực nở, eo thóp!
    body_y = 35.5

    bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0], "cubes": []})
    bones.append({"name": "body", "parent": "root", "pivot": [0.0, body_y, 0.0], "rotation": [0.0, 0.0, 0.0], "cubes": []})

    # -------------------------------------------------------------------------
    # A. LỒNG NGỰC & VAI CƠ BẮP VẠM VỠ NÂNG CAO (`chest`, Z = [-21.0 .. +3.5])
    # -------------------------------------------------------------------------
    ch_c = [
        # Lồng ngực cơ bắp sâu & rộng (cao từ Y=24.5 lên 49.5 -> dáng vai sói đồ sộ đầy uy lực!)
        make_cube([-17.0, body_y - 11.0, -21.0], [34.0, 21.8, 24.4], "OBS_HIDE",
                  face_overrides={"up": "CHARRED_FUR", "down": "BELLY_DARK_SEAMS"}),
        # Gờ vai trên bọc bờm lông cháy xù dày dặn
        make_cube([-15.2, body_y + 9.4, -20.2], [30.4, 6.2, 21.6], "CHARRED_FUR"),
        make_cube([-11.4, body_y + 14.2, -18.4], [22.8, 4.0, 17.8], "CHARRED_FUR",
                  rot=[-10.0, 0.0, 0.0], pivot=[0.0, body_y + 15.2, -9.5]),
        # Khớp lồng ngực-eo kín
        make_cube([-12.4, body_y - 7.8, +2.0], [24.8, 16.4, 4.6], "DARK_JOINT",
                  face_overrides={"down": "BELLY_DARK_SEAMS"}),
    ]

    # Ngực ức trước tối màu cơ bắp (chỉ rỉ khe nhiệt mảnh & 1 lõi khe ngực nhỏ, 0 cam gạch phẳng!)
    for k in range(5):
        zk = -21.8 + k * 4.5
        wk = 25.0 - abs(k - 1.5) * 1.8
        ch_c.append(make_cube([-wk * 0.5, body_y - 12.6 + k * 0.55, zk], [wk, 2.8, 5.0], "BELLY_DARK_SEAMS"))
    ch_c.append(make_cube([-12.4, body_y - 10.6, -22.8], [24.8, 14.4, 2.8], "OBS_HIDE",
                          face_overrides={"north": "BELLY_DARK_SEAMS"}))
    # 2 khối cơ ức chó săn hắc diện tối ôm gọn lấy lõi lò lửa nứt vỡ giữa ngực (đồng bộ dáng ngực Cerberus Armor!)
    for side in (-1, 1):
        ch_c.append(make_cube([side * 6.0 - 4.8, body_y - 9.2, -24.0], [9.6, 10.2, 2.6], "OBS_HIDE",
                              rot=[10.0, side * -14.0, 0.0], pivot=[side * 6.0, body_y - 4.2, -22.6]))
    ch_c.append(make_centered_cube([0.0, body_y - 4.2, -23.8], [4.4, 6.2, 1.8], "MAGMA_CORE", rot=[10.0, 0.0, +45.0]))

    if single_head:
        for side in (-1, 1):
            sx = 6.0 if side > 0 else -16.8
            ch_c.append(make_cube([sx, body_y - 0.5, -22.4], [10.8, 13.6, 10.4], "CHARRED_FUR",
                                  rot=[10.0, side * -18.0, side * 14.0],
                                  pivot=[side * 11.4, body_y + 6.2, -17.2]))
            ch_c.append(make_cube([sx + side * 0.6, body_y + 10.2, -21.0], [8.8, 4.2, 9.0], "CHARRED_FUR",
                                  rot=[14.0, side * -14.0, side * 18.0],
                                  pivot=[side * 11.4, body_y + 12.0, -16.5]))

    # Bờm lông cháy xù phủ 2 bả vai cơ bắp xếp tầng sắc nét
    for side in (-1, 1):
        bx = 15.2 if side > 0 else -20.6
        ch_c.append(make_cube([bx, body_y - 4.8, -19.8], [5.4, 17.6, 20.4], "OBS_HIDE_CRACKED",
                              face_overrides={"up": "CHARRED_FUR"}))
        for k in range(5):
            px = (10.6 + k * 0.4) if side > 0 else -(18.0 + k * 0.4)
            ch_c.append(make_cube([px, body_y + 11.0 - k * 1.1, -20.4 + k * 4.6],
                                  [7.4, 4.6, 5.8], "CHARRED_FUR",
                                  rot=[8.0 - k * 2.5, side * -10.0, side * (22.0 - k * 1.5)],
                                  pivot=[side * 14.2, body_y + 12.6 - k * 1.1, -17.6 + k * 4.6]))
            qx = (13.6 + k * 0.3) if side > 0 else -(18.6 + k * 0.3)
            ch_c.append(make_cube([qx, body_y + 6.2 - k * 0.9, -19.4 + k * 4.6],
                                  [5.0, 4.4, 5.4], "CHARRED_FUR" if k < 3 else "OBS_HIDE_CRACKED",
                                  rot=[4.0 - k * 2.0, side * -8.0, side * 16.0],
                                  pivot=[side * 16.0, body_y + 8.0 - k * 0.9, -16.8 + k * 4.6]))

    # HÀNG GAI ĐÁ HẮC DIỆN NGẮN VUỐT XUÔI DỌC SỐNG LƯNG & BỜM LÔNG CHÁY XÙ (0 que nâu dài cắm xiên!)
    for k in range(5):
        zk = -19.2 + k * 4.6
        w_f = 9.2 - k * 0.55
        # Cụm bờm lông sống lưng nổi dày
        ch_c.append(make_cube([-w_f * 0.5, body_y + 15.4 - k * 1.15, zk], [w_f, 4.4 - k * 0.2, 5.4], "CHARRED_FUR",
                              rot=[-26.0, 0.0, 0.0], pivot=[0.0, body_y + 16.4 - k * 1.15, zk + 2.4]))
        # Gai đá ngắn sắc vuốt xuôi thẳng theo sống lưng (`SPINE_OBSIDIAN`)
        p0 = [0.0, body_y + 17.6 - k * 1.15, zk + 0.8]
        p1 = [0.0, body_y + 21.8 - k * 1.15, zk + 5.6]
        add_chain_rod(ch_c, p0, p1, 3.0 - k * 0.22, 0.55, 2, "SPINE_OBSIDIAN", overlap=0.22, aspect_z=1.35)

    bones.append({
        "name": "chest",
        "parent": "body",
        "pivot": [0.0, body_y, -9.0],
        "rotation": [0.0, 0.0, 0.0],
        "locators": {
            "crack_vent_fl": [-17.4, body_y + 4.5, -13.0],
            "crack_vent_fr": [ 17.4, body_y + 4.5, -13.0],
            "crack_vent_back": [0.0, body_y + 16.5, -5.0],
        },
        "cubes": ch_c,
    })

    # -------------------------------------------------------------------------
    # B. BỜM VAI CƠ BẮP + GAI VAI HẮC DIỆN NGẮN VUỐT XUÔI (`shoulder_horn_l`, `shoulder_horn_r`)
    #    (Giữ nguyên tên bone cho 23 animation; XÓA sạch cặp sừng nâu C-arch khổng lồ rời rạc!)
    # -------------------------------------------------------------------------
    for side, hname in ((-1, "shoulder_horn_l"), (+1, "shoulder_horn_r")):
        hc = []
        root_p = [side * 16.2, body_y + 6.8, -15.0]
        # Cụm bờm vai xù dày ôm vai
        hc.append(make_centered_cube(root_p, [7.6, 8.2, 11.4], "CHARRED_FUR", rot=[-14.0, side * -12.0, side * 18.0]))
        hc.append(make_centered_cube([side * 16.8, body_y + 9.2, -10.8], [6.2, 6.2, 9.8], "CHARRED_FUR", rot=[-20.0, side * -14.0, side * 22.0]))
        # 2 gai đá/sừng xương cháy ngắn hầm hố vuốt xuôi gọn theo bờ vai (đồng bộ dáng gai vai của Cerberus Armor!)
        spur_1 = [
            [side * 15.8, body_y + 8.6, -15.6],
            [side * 18.6, body_y + 12.2, -9.8],
            [side * 19.6, body_y + 15.0, -3.4],
        ]
        add_curved_horn(hc, spur_1, 3.2, 0.60, "CHARRED_HORN", segments_per_span=2)
        spur_2 = [
            [side * 16.4, body_y + 5.2, -11.6],
            [side * 19.0, body_y + 7.8, -6.2],
            [side * 19.6, body_y + 9.6, -0.8],
        ]
        add_curved_horn(hc, spur_2, 2.4, 0.48, "CHARRED_HORN", segments_per_span=2)
        bones.append({
            "name": hname,
            "parent": "chest",
            "pivot": [round(root_p[0], 3), round(root_p[1], 3), round(root_p[2], 3)],
            "rotation": [0.0, 0.0, 0.0],
            "cubes": hc,
        })

    # -------------------------------------------------------------------------
    # C. BA CỔ VÒNG SẮT CÓ GAI + BA ĐẦU SÓI SĂN ĐỊA NGỤC (`±18°`, `0°`)
    # -------------------------------------------------------------------------
    mouth_pivots = [None, None, None]
    if not single_head:
        mouth_pivots[0] = build_head_unit(bones, 1, [-12.6, body_y + 4.8, -19.8], +18.0, "FIRE",   head_scale=0.98)
        mouth_pivots[1] = build_head_unit(bones, 2, [  0.0, body_y + 9.8, -20.8],   0.0, "ALPHA",  head_scale=1.10)
        mouth_pivots[2] = build_head_unit(bones, 3, [+12.6, body_y + 4.8, -19.8], -18.0, "SHADOW", head_scale=0.98)
    else:
        mouth_pivots[1] = build_head_unit(bones, 2, [  0.0, body_y + 8.2, -20.8],   0.0, "ALPHA",  head_scale=1.12)
        mouth_pivots[0] = mouth_pivots[1]
        mouth_pivots[2] = mouth_pivots[1]

    # -------------------------------------------------------------------------
    # D. EO BỤNG THÓP GỌN KIỂU CHÓ SĂN (`body_mid`, Z = [+2.5..+17.0]) & HÔNG CƠ BẮP (`pelvis`, Z = [+16.0..+31.0])
    # -------------------------------------------------------------------------
    mid_c = [
        # Bụng eo sau thóp cao hơn ngực rõ rệt (Y đáy = body_y - 6.8 = 28.7 vs ngực 24.5 -> chuẩn đường cong bụng chó săn!)
        make_cube([-11.6, body_y - 6.8, +2.5], [23.2, 15.2, 14.5], "OBS_HIDE",
                  face_overrides={"up": "CHARRED_FUR", "down": "BELLY_DARK_SEAMS"}),
        make_cube([-9.8, body_y + 7.2, +3.0], [19.6, 3.4, 13.4], "CHARRED_FUR"),
        make_cube([-10.4, body_y - 6.0, +15.8], [20.8, 13.8, 3.8], "DARK_JOINT",
                  face_overrides={"down": "BELLY_DARK_SEAMS"}),
    ]
    for k in range(4):
        wk = 18.8 - k * 0.9
        mid_c.append(make_cube([-wk * 0.5, body_y - 8.2 + k * 0.45, +2.6 + k * 3.4], [wk, 2.2, 3.8], "BELLY_DARK_SEAMS"))
    for side in (-1, 1):
        for k in range(3):
            ux = 10.2 if side > 0 else -13.6
            mid_c.append(make_cube([ux, body_y + 1.6, +3.2 + k * 4.5], [3.4, 6.8, 4.4], "OBS_HIDE_CRACKED" if k == 0 else "OBS_HIDE",
                                   rot=[0.0, 0.0, side * 16.0], pivot=[side * 11.8, body_y + 5.0, +5.4 + k * 4.5]))
    for k in range(3):
        zk = +3.6 + k * 4.4
        mid_c.append(make_cube([-3.2, body_y + 9.8 - k * 0.5, zk], [6.4, 3.4, 4.6], "CHARRED_FUR",
                               rot=[-24.0, 0.0, 0.0], pivot=[0.0, body_y + 10.6 - k * 0.5, zk + 2.0]))
        add_chain_rod(mid_c, [0.0, body_y + 11.6 - k * 0.5, zk + 0.8],
                      [0.0, body_y + 14.8 - k * 0.5, zk + 4.4], 2.2, 0.45, 2, "SPINE_OBSIDIAN", overlap=0.18, aspect_z=1.3)

    bones.append({
        "name": "body_mid",
        "parent": "body",
        "pivot": [0.0, body_y, +3.0],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": mid_c,
    })

    pel_c = [
        # Hông cơ bắp gọn chắc (rút ngắn 18 -> 15 đơn vị)
        make_cube([-12.0, body_y - 6.6, +16.2], [24.0, 14.8, 14.8], "OBS_HIDE",
                  face_overrides={"up": "CHARRED_FUR", "down": "BELLY_DARK_SEAMS"}),
        make_cube([-9.6, body_y + 6.8, +16.8], [19.2, 3.0, 13.4], "CHARRED_FUR"),
        make_cube([-8.8, body_y - 5.2, +29.8], [17.6, 11.6, 3.8], "DARK_JOINT",
                  face_overrides={"down": "BELLY_DARK_SEAMS"}),
    ]
    for k in range(4):
        wk = 17.0 - k * 1.0
        pel_c.append(make_cube([-wk * 0.5, body_y - 7.6 + k * 0.35, +16.4 + k * 3.4], [wk, 2.0, 3.8], "BELLY_DARK_SEAMS"))
    for side in (-1, 1):
        for k in range(3):
            px = 10.4 if side > 0 else -14.2
            pel_c.append(make_cube([px, body_y - 2.6, +16.8 + k * 4.5], [3.8, 9.6, 4.6], "OBS_HIDE_CRACKED" if k == 1 else "OBS_HIDE",
                                   rot=[0.0, 0.0, side * 14.0], pivot=[side * 12.2, body_y + 2.2, +19.0 + k * 4.5]))
    for k in range(3):
        zk = +17.2 + k * 4.2
        pel_c.append(make_cube([-2.8, body_y + 8.6 - k * 0.5, zk], [5.6, 3.2, 4.4], "CHARRED_FUR",
                               rot=[-22.0, 0.0, 0.0], pivot=[0.0, body_y + 9.4 - k * 0.5, zk + 2.0]))
        add_chain_rod(pel_c, [0.0, body_y + 10.2 - k * 0.5, zk + 0.8],
                      [0.0, body_y + 13.2 - k * 0.5, zk + 4.2], 2.0, 0.42, 2, "SPINE_OBSIDIAN", overlap=0.18, aspect_z=1.25)

    bones.append({
        "name": "pelvis",
        "parent": "body_mid",
        "pivot": [0.0, body_y, +16.6],
        "rotation": [0.0, 0.0, 0.0],
        "locators": {
            "crack_vent_bl": [-13.4, body_y + 1.5, +23.2],
            "crack_vent_br": [ 13.4, body_y + 1.5, +23.2],
        },
        "cubes": pel_c,
    })

    # -------------------------------------------------------------------------
    # E. BỐN CHÂN SÓI SĂN CAO RÁO CƠ BẮP DÁNG DIGITIGRADE (BỎ CHÂN THẰN LẰN BÒ NGANG!)
    # -------------------------------------------------------------------------
    foot_pads = []
    foot_pads.append(build_leg_assembly(
        bones, "leg_fl", "chest", -1, True,
        hip=[-15.8, body_y + 2.0, -12.4],
        knee=[-19.6, 22.4, -8.8],
        ankle=[-19.0, 7.2, -13.0],
        paw_center=[-19.4, 0.2, -16.8],
    ))
    foot_pads.append(build_leg_assembly(
        bones, "leg_fr", "chest", +1, True,
        hip=[+15.8, body_y + 2.0, -12.4],
        knee=[+19.6, 22.4, -8.8],
        ankle=[+19.0, 7.2, -13.0],
        paw_center=[+19.4, 0.2, -16.8],
    ))
    foot_pads.append(build_leg_assembly(
        bones, "leg_bl", "pelvis", -1, False,
        hip=[-13.2, body_y + 0.6, +23.2],
        knee=[-17.2, 21.8, +31.8],
        ankle=[-16.8, 7.4, +27.2],
        paw_center=[-17.2, 0.2, +22.4],
    ))
    foot_pads.append(build_leg_assembly(
        bones, "leg_br", "pelvis", +1, False,
        hip=[+13.2, body_y + 0.6, +23.2],
        knee=[+17.2, 21.8, +31.8],
        ankle=[+16.8, 7.4, +27.2],
        paw_center=[+17.2, 0.2, +22.4],
    ))

    # -------------------------------------------------------------------------
    # F. ĐUÔI CHÓ SĂN 6 ĐỐT + CHÓP ĐUÔI 3D BỜM LÔNG CHÁY XÙ BỌC GAI XƯƠNG & LÕI THAN HỒNG!
    # -------------------------------------------------------------------------
    tail_fire_pt, tail_tip_pt = build_tail_assembly(bones, body_y + 0.8, +30.8)

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.cerberus_single" if single_head else "geometry.cerberus",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 16,
                    "visible_bounds_height": 11,
                    "visible_bounds_offset": [0, 3.2, 0.5],
                },
                "bones": bones,
            }
        ],
    }

    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    fname = "cerberus_single.geo.json" if single_head else "cerberus.geo.json"
    out_path = ASSETS / "geo" / "entity" / fname
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(geo, f, indent=2)

    meta = {
        "bones": len(bones),
        "cubes": total_cubes,
        "mouth_pivots": mouth_pivots,
        "foot_pads": foot_pads,
        "tail_fire": tail_fire_pt,
        "tail_tip": tail_tip_pt,
    }
    print(f"GEO_OK: {fname} -> {len(bones)} bones, {total_cubes} cubes")
    if not single_head:
        print(f"LOCATORS: mouth_l={mouth_pivots[0]} mouth_c={mouth_pivots[1]} mouth_r={mouth_pivots[2]}")
        print(f"          tail_fire={tail_fire_pt} tail_tip={tail_tip_pt} foot_pads={foot_pads}")
    return geo, total_cubes, meta


# =============================================================================
# 5. SINH 10 TEXTURE 512x512 TACTILE PIXEL ART (ĐỒNG BỘ 1:1 VỚI `cerberus_armor` v6!)
#    Xóa sạch vân gạch vuông, sừng nhựa nâu, cam gạch phẳng và họng gradient mịn!
# =============================================================================
BAYER4 = (
    ( 0,  8,  2, 10),
    (12,  4, 14,  6),
    ( 3, 11,  1,  9),
    (15,  7, 13,  5),
)


def _hash2(x: int, y: int, seed: int) -> float:
    n = (int(x) * 374761393 + int(y) * 668265263 + int(seed) * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def _bayer(x: int, y: int) -> float:
    return (BAYER4[y & 3][x & 3] + 0.5) / 16.0 - 0.5


def _clamp01(v: float) -> float:
    return 0.0 if v < 0.0 else (1.0 if v > 1.0 else v)


def _quantize(val: float, ramp, x: int, y: int, dither: float = 0.28):
    n = len(ramp) - 1
    idx = int(round(_clamp01(val) * n + _bayer(x, y) * dither))
    return ramp[0 if idx < 0 else (n if idx > n else idx)]


def _cellular(x: int, y: int, cell_sz: float, seed: int) -> float:
    gx = int(math.floor(x / cell_sz))
    gy = int(math.floor(y / cell_sz))
    best_d2 = 999.0
    best_v = 0.5
    for oy in (-1, 0, 1):
        for ox in (-1, 0, 1):
            cx, cy = gx + ox, gy + oy
            px = (cx + 0.2 + 0.6 * _hash2(cx, cy, seed)) * cell_sz
            py = (cy + 0.2 + 0.6 * _hash2(cx, cy, seed + 17)) * cell_sz
            d2 = (x + 0.5 - px) ** 2 + (y + 0.5 - py) ** 2
            if d2 < best_d2:
                best_d2 = d2
                best_v = _hash2(cx, cy, seed + 31)
    return best_v * 0.72 + (1.0 - min(1.0, math.sqrt(best_d2) / cell_sz)) * 0.28


# Bảng màu pixel-art chuẩn `cerberus_armor` v6
C_DARK_CHIP = ( 10,   7,  13)  # #0A070D
C_OBS_0     = ( 18,  13,  20)  # #120D14
C_OBS_1     = ( 30,  23,  36)  # #1E1724
C_OBS_2     = ( 46,  36,  56)  # #2E2438
C_OBS_3     = ( 73,  60,  86)  # #493C56
C_SCAR      = ( 94,  82, 107)  # #5E526B
OBS_RAMP    = (C_OBS_0, C_OBS_1, C_OBS_2, C_OBS_3)

# Sừng xương cháy / hắc diện đen tro (`#15111B -> #4A4052`, 0 nhựa nâu!)
C_HORN_0    = ( 21,  17,  27)  # #15111B
C_HORN_1    = ( 36,  30,  43)  # #241E2B
C_HORN_2    = ( 54,  46,  64)  # #362E40
C_HORN_3    = ( 74,  64,  82)  # #4A4052
C_HORN_HI   = ( 98,  87, 107)  # #62576B
HORN_RAMP   = (C_HORN_0, C_HORN_1, C_HORN_2, C_HORN_3)

# Sắt hun khói sắc cạnh (`#18141D -> #766D84`) cho 3 vòng cổ có gai, mắt xích & còng chân nổi khối rõ!
C_IRON_0    = ( 24,  20,  29)  # #18141D
C_IRON_1    = ( 48,  42,  55)  # #302A37
C_IRON_2    = ( 78,  70,  89)  # #4E4659
C_IRON_3    = (118, 109, 132)  # #766D84
C_IRON_4    = (148, 139, 160)  # #948BA0
IRON_RAMP   = (C_IRON_0, C_IRON_1, C_IRON_2, C_IRON_3)

# Lông bờm cháy xù xếp tầng sắc nét
C_FUR_0     = ( 14,   9,  18)  # #0E0912
C_FUR_1     = ( 27,  20,  34)  # #1B1422
C_FUR_2     = ( 48,  38,  58)  # #30263A
C_FUR_3     = ( 80,  66,  95)  # #50425F
C_FUR_4     = (104,  90, 120)  # #685A78
FUR_RAMP    = (C_FUR_0, C_FUR_1, C_FUR_2, C_FUR_3)


def _energy_palette(mode: str):
    """4 bậc pixel tách biệt sắc cạnh: (dither_bleed, deep, mid, core_peak)."""
    if mode == "shadow":
        return ((66, 14, 102), (118, 28, 196), (186, 68, 255), (248, 212, 255))
    if mode == "alpha":
        return ((92, 14, 18), (168, 22, 16), (255, 62, 18), (255, 240, 180))
    if mode == "enraged":
        return ((108, 18, 16), (192, 34, 8), (255, 118, 0), (255, 250, 204))
    # Default hellfire / fire (`#5C1014 -> #9E1B08 -> #FF6A00 -> #FFF5B8`)
    return ((92, 16, 20), (158, 27, 8), (255, 106, 0), (255, 245, 184))


def _set_block(arr, x0, y0, gx, gy, px_sz, rgba):
    py0 = y0 + gy * px_sz
    px0 = x0 + gx * px_sz
    arr[py0:py0 + px_sz, px0:px0 + px_sz] = rgba


def _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, level: int, mode: str):
    if level <= 0:
        return
    pal = _energy_palette(mode)
    col = pal[min(3, level - 1)]
    ga = (148, 204, 242, 255)[min(3, level - 1)]
    _set_block(diff, x0, y0, gx, gy, px_sz, (*col, 255))
    _set_block(glow, x0, y0, gx, gy, px_sz, (*col, ga))


def _paint_crevice_grid(diff, glow, rect, px_sz: int, polylines: list, mode: str,
                        intensity: float = 0.94, seed: int = 41, core_r: float = 0.56, dither_r: float = 2.4):
    """Vẽ khe nứt nham thạch pixel sắc cạnh + loang đỏ sẫm dạng Bayer pixel dither (0 blur!)."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    for pts in polylines:
        pts_g = [(u * (gw - 1), v * (gh - 1)) for (u, v) in pts]
        seg_l = [math.hypot(pts_g[i + 1][0] - pts_g[i][0], pts_g[i + 1][1] - pts_g[i][1]) for i in range(len(pts_g) - 1)]
        tot = max(1e-4, sum(seg_l))
        for gy in range(gh):
            for gx in range(gw):
                best_d = 1e9
                best_u = 0.0
                acc = 0.0
                for i in range(len(pts_g) - 1):
                    ax, ay = pts_g[i]; bx, by = pts_g[i + 1]
                    vx, vy = bx - ax, by - ay
                    l2 = vx * vx + vy * vy
                    t = 0.0 if l2 < 1e-6 else _clamp01(((gx + 0.5 - ax) * vx + (gy + 0.5 - ay) * vy) / l2)
                    d = math.hypot(gx + 0.5 - (ax + t * vx), gy + 0.5 - (ay + t * vy))
                    if d < best_d:
                        best_d = d
                        best_u = (acc + t * seg_l[i]) / tot
                    acc += seg_l[i]
                if best_d > dither_r:
                    continue
                end_f = _clamp01(min(best_u / 0.16, (1.0 - best_u) / 0.16))
                if end_f <= 0.06:
                    continue
                hot = 0.84 + 0.22 * _hash2(gx, gy, seed + 3)
                if best_d <= core_r:
                    lvl = 4 if (end_f > 0.45 and intensity * hot > 0.84) else 3
                    _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, lvl, mode)
                elif best_d <= core_r + 0.68:
                    d_b = _bayer(gx + seed, gy)
                    s = (0.38 + (1.0 - (best_d - core_r) / 0.68) * 0.42) * intensity * (0.5 + 0.5 * end_f)
                    if s >= 0.58 + d_b * 0.20:
                        _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 3, mode)
                    elif s >= 0.30 + d_b * 0.22:
                        _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 2, mode)
                else:
                    t = 1.0 - (best_d - core_r - 0.68) / max(0.5, dither_r - core_r - 0.68)
                    if t > 0.16 and ((gx + gy + seed) & 1) == 0 and _hash2(gx, gy, seed + 11) < t * 0.85 * end_f:
                        _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 1, mode)


def paint_obsidian_hide(diff, glow, rect, mode: str, cracked: bool = False, cheek_vein: str | None = None,
                        seed: int = 11, px_sz: int = 4):
    """Da thú hắc diện nứt vỡ hữu cơ 4 sắc độ sắc nét (`#120D14 -> #493C56`, 0 vân lưới gạch vuông!)."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    for gy in range(gh):
        ny = (gy + 0.5) / gh
        for gx in range(gw):
            nx = (gx + 0.5) / gw
            # Cụm da thú hắc diện hữu cơ bất quy tắc (organic cracked hide clusters, 0 ô gạch vuông!)
            cl_macro = _cellular(gx, gy, 5.2, seed)
            cl_fine  = _cellular(gx, gy, 2.6, seed + 19)
            # Rãnh da nứt tự nhiên ở biên cụm (organic crevice cracks, không đều!)
            dir_top = ((1.0 - ny) ** 1.15) * 0.32
            dome = math.exp(-(((nx - 0.5) / 0.60) ** 2 + ((ny - 0.34) / 0.58) ** 2) * 0.9) * 0.22
            val = 0.14 + dir_top + dome + (cl_macro - 0.5) * 0.44 + (cl_fine - 0.5) * 0.24
            if cl_macro < 0.18:
                col = C_OBS_0
            else:
                col = _quantize(val, OBS_RAMP, gx, gy, dither=0.32)
            _set_block(diff, x0, y0, gx, gy, px_sz, (*col, 255))

    # Vài vết xước chiến đấu chéo mảnh `#5E526B` + khấc `#0A070D`
    for k in range(3):
        sx = int(_hash2(k, 1, seed + 41) * (gw - 8)) + 3
        sy = int(_hash2(k, 2, seed + 43) * (gh - 8)) + 3
        ddx = 1 if (k & 1) == 0 else -1
        for i in range(4):
            px, py = sx + ddx * i, sy + i
            if 1 <= px < gw - 1 and 1 <= py < gh - 2:
                _set_block(diff, x0, y0, px, py, px_sz, (*C_SCAR, 255))
                _set_block(diff, x0, y0, px, py + 1, px_sz, (*C_DARK_CHIP, 255))

    if cracked:
        # Khe nứt nham thạch mảnh gãy khúc hữu cơ (0 chữ X neon thô!)
        cracks = [
            [(0.18, 0.24), (0.36, 0.38), (0.50, 0.54), (0.44, 0.76)],
            [(0.50, 0.54), (0.72, 0.44), (0.84, 0.58)],
        ]
        if mode == "enraged":
            cracks.append([(0.24, 0.72), (0.44, 0.64), (0.76, 0.78)])
        _paint_crevice_grid(diff, glow, rect, px_sz, cracks, mode,
                            intensity=1.0 if mode == "enraged" else 0.92, seed=seed + 51, core_r=0.52, dither_r=2.4)

    if cheek_vein:
        # Khe mạch năng lượng tinh tế trên má đầu (đổi màu theo Alpha/Fire/Shadow trên `_glowmask.png`!)
        veins = [
            [(0.22, 0.46), (0.44, 0.52), (0.68, 0.42), (0.84, 0.48)],
            [(0.44, 0.52), (0.58, 0.68)],
        ]
        _paint_crevice_grid(diff, glow, rect, px_sz, veins, cheek_vein,
                            intensity=0.96, seed=seed + 71, core_r=0.48, dither_r=2.2)


def paint_layered_fur_boss(diff, glow, rect, mode: str, scorched_tips: bool = False, seed: int = 81, px_sz: int = 4):
    """Lông bờm cháy xù xếp tầng sắc nét (layered jagged pixel fur tufts, 0 sọc ngói ngang, 0 nhòe airbrush!)."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    tier_h = 6.4 if gw >= 32 else 4.8
    tuft_w = 4.2 if gw >= 32 else 3.4
    for gy in range(gh):
        ny = (gy + 0.5) / gh
        for gx in range(gw):
            sway = math.sin(gy * 0.22 + seed) * 0.9
            xs = gx + sway
            tcol = int(math.floor(xs / tuft_w))
            u = ((xs / tuft_w) - tcol) * 2.0 - 1.0
            col_warp = _hash2(tcol, 9, seed + 3) * tier_h * 1.55 + math.sin(gx * 0.28 + seed) * 1.4
            yw = gy + col_warp
            tier = int(math.floor(yw / tier_h))
            tip_drop = (1.0 - abs(u)) * 3.2 + (_hash2(tcol, tier, seed) - 0.5) * 1.9
            ly = yw - tier * tier_h
            eff_h = tier_h + tip_drop - 1.2
            if ly >= eff_h:
                c = C_FUR_0 if (ly - eff_h) < 1.35 else C_FUR_1
                _set_block(diff, x0, y0, gx, gy, px_sz, (*c, 255))
                continue
            t_tip = _clamp01(ly / max(1.6, eff_h))
            strand = 0.16 if ((gx + tcol) & 1) == 0 else -0.10
            tvar = (_hash2(tcol, tier, seed + 5) - 0.5) * 0.24
            top_l = (1.0 - ny) * 0.24
            v = 0.10 + (t_tip ** 1.18) * 0.64 + strand + tvar + top_l
            if t_tip > 0.76 and abs(u) < 0.45:
                c = C_FUR_4 if (ny < 0.48 and _hash2(gx, gy, seed + 9) > 0.36) else C_FUR_3
            elif t_tip < 0.18:
                c = C_FUR_0 if _hash2(gx, gy, seed + 13) > 0.35 else C_FUR_1
            else:
                c = _quantize(v, FUR_RAMP, gx, gy, dither=0.22)
            _set_block(diff, x0, y0, gx, gy, px_sz, (*c, 255))

            if scorched_tips and ny > 0.42 and t_tip > 0.62:
                fe = _clamp01((ny - 0.42) / 0.58) * ((t_tip - 0.62) / 0.38)
                if fe > 0.58:
                    _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 4 if fe > 0.82 else 3, mode)
                elif fe > 0.28:
                    _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 2, mode)
                elif fe > 0.14 and ((gx + gy) & 1) == 0:
                    _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 1, mode)


def paint_belly_dark_seams(diff, glow, rect, mode: str, seed: int = 73, px_sz: int = 4):
    """Bụng tối màu xếp đốt cơ hắc diện + chỉ rỉ khe nứt nham thạch mảnh từ kẽ bụng (XÓA cam gạch phẳng!)."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    for gy in range(gh):
        for gx in range(gw):
            nx = abs((gx + 0.5) / gw * 2.0 - 1.0)
            # Xếp tầng vảy bụng tối cong chữ V nhẹ
            seg = (gy + int(nx * 3.5)) % 7
            cl = (_cellular(gx, gy, 3.6, seed) - 0.5) * 0.32
            if seg == 0:
                col = C_OBS_0
            elif seg == 1:
                col = _quantize(0.68 - nx * 0.24 + cl, OBS_RAMP, gx, gy, 0.26)
            else:
                col = _quantize(0.28 + (1.0 - nx) * 0.22 + cl, OBS_RAMP, gx, gy, 0.28)
            _set_block(diff, x0, y0, gx, gy, px_sz, (*col, 255))

    # Khe nhiệt mảnh rỉ tự nhiên giữa 2 kẽ bụng tối (có dither đỏ sẫm, KHÔNG phủ cam gạch!)
    seams = [
        [(0.22, 0.26), (0.42, 0.34), (0.58, 0.34), (0.78, 0.26)],
        [(0.26, 0.64), (0.46, 0.72), (0.60, 0.70), (0.76, 0.62)],
    ]
    if mode == "enraged":
        seams.append([(0.50, 0.34), (0.48, 0.52), (0.52, 0.70)])
    _paint_crevice_grid(diff, glow, rect, px_sz, seams, mode,
                        intensity=0.96 if mode == "enraged" else 0.86, seed=seed + 11, core_r=0.42, dither_r=2.1)


def paint_charred_horn(diff, glow, rect, mode: str, seed: int = 211, px_sz: int = 4):
    """Sừng xương cháy / hắc diện đen tro (`#15111B -> #4A4052`, 0 nhựa nâu kẻ sọc!) + vết nứt nhiệt mảnh ở gốc/đầu sừng."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    for gy in range(gh):
        ny = (gy + 0.5) / gh  # 0=gốc sừng, 1=chóp sừng
        for gx in range(gw):
            nx = (gx + 0.5) / gw
            # Thớ xương dọc gồ ghề + khía ngang nhẹ bất quy tắc (không sọc đen nhựa!)
            ridge = 1.0 - abs(nx - 0.50) * 1.4
            grain = (_hash2(gx, gy // 3, seed) - 0.5) * 0.34 + (_cellular(gx, gy, 3.8, seed + 7) - 0.5) * 0.26
            notch = -0.22 if ((gy % 6 == 0) and _hash2(gx // 2, gy, seed + 13) > 0.42) else 0.0
            val = 0.14 + ny * 0.42 + ridge * 0.28 + grain + notch
            col = C_HORN_HI if (val > 0.90 and ny > 0.55) else _quantize(val, HORN_RAMP, gx, gy, dither=0.28)
            _set_block(diff, x0, y0, gx, gy, px_sz, (*col, 255))

    # Vết nứt nhiệt nhẹ ở gốc sừng (v < 0.28) và chóp sừng (v > 0.78)
    cracks = [
        [(0.34, 0.04), (0.44, 0.14), (0.38, 0.25)],
        [(0.66, 0.06), (0.58, 0.18)],
        [(0.50, 0.78), (0.46, 0.90), (0.54, 0.96)],
    ]
    _paint_crevice_grid(diff, glow, rect, px_sz, cracks, mode,
                        intensity=0.96 if mode == "enraged" else 0.84, seed=seed + 31, core_r=0.40, dither_r=1.9)


def paint_limb_and_paw(diff, glow, rect_limb, rect_paw, mode: str, seed: int = 151, px_sz: int = 4):
    """Cẳng chân & bàn chân tối màu nứt vảy hắc diện + chỉ rỉ khe nhiệt mảnh (XÓA cam gạch ở cổ chân & bàn chân!)."""
    paint_obsidian_hide(diff, glow, rect_limb, mode, cracked=False, seed=seed, px_sz=px_sz)
    _paint_crevice_grid(
        diff, glow, rect_limb, px_sz,
        [[(0.48, 0.14), (0.56, 0.38), (0.44, 0.62), (0.52, 0.84)]],
        mode, intensity=0.90 if mode == "enraged" else 0.82, seed=seed + 9, core_r=0.40, dither_r=2.0,
    )
    paint_obsidian_hide(diff, glow, rect_paw, mode, cracked=False, seed=seed + 23, px_sz=px_sz)
    # Khe nhiệt mảnh nhỏ ở khớp gập bàn chân
    _paint_crevice_grid(
        diff, glow, rect_paw, px_sz,
        [[(0.24, 0.50), (0.48, 0.54), (0.76, 0.48)]],
        mode, intensity=0.86 if mode == "enraged" else 0.76, seed=seed + 29, core_r=0.38, dither_r=1.8,
    )


def paint_mouth_magma_stepped(diff, glow, rect, mode: str, px_sz: int = 4):
    """Khoang miệng & họng lửa pixel nham thạch tách bậc sắc cạnh (tối sâu trong cổ họng -> sáng rực #FFF5B8/#FF6A00 dọc khe lửa!)."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    C_THROAT_DEEP = (18, 10, 16)  # #120A10 Tối sâu trong cổ họng
    C_THROAT_MID  = (34, 14, 20)  # #220E14 Thành họng cháy sém
    for gy in range(gh):
        ny = (gy + 0.5) / gh
        for gx in range(gw):
            nx = (gx + 0.5) / gw
            cl = _cellular(gx, gy, 3.8, 301)
            base_c = C_THROAT_DEEP if (cl < 0.55 or ny < 0.25) else C_THROAT_MID
            _set_block(diff, x0, y0, gx, gy, px_sz, (*base_c, 255))
            # Lõi khe lửa nứt vỡ sắc bậc dọc giữa vòm họng & 2 nhánh hàm (0 gradient mịn trơn!)
            dx = abs(nx - 0.50) * 2.0
            crack_c = abs((nx - 0.50) + math.sin(ny * 8.0) * 0.08) * 2.0
            # Sâu trong cổ họng (ny nhỏ) tối hơn; rực sáng nhất ở kẽ lửa giữa & phần giữa-trước khoang miệng!
            depth_f = _clamp01((ny - 0.10) / 0.78)
            s = (1.08 - crack_c * 1.15) * (0.42 + 0.68 * depth_f) + (cl - 0.5) * 0.28
            d = _bayer(gx, gy)
            if s >= 0.76 + d * 0.16 and dx < 0.45:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 4, mode)
            elif s >= 0.50 + d * 0.18:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 3, mode)
            elif s >= 0.28 + d * 0.20:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 2, mode)
            elif s >= 0.14 + d * 0.24 and ((gx + gy) & 1) == 0:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 1, mode)


def paint_magma_core_cracked(diff, glow, rect, mode: str, px_sz: int = 2):
    """Lõi than hồng nứt vỡ sắc cạnh (đồng bộ 1:1 với lõi ngực `cerberus_armor` v6!) cho chóp đuôi 3D & kẽ ngực."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    C_COAL = (24, 14, 20)
    for gy in range(gh):
        ny = (gy + 0.5) / gh
        for gx in range(gw):
            nx = (gx + 0.5) / gw
            _set_block(diff, x0, y0, gx, gy, px_sz, (*C_COAL, 255))
            dx = (nx - 0.50) * 2.0
            dy = (ny - 0.50) * 2.0
            r_oct = max(abs(dx), abs(dy)) * 0.65 + (abs(dx) + abs(dy)) * 0.42
            crack = min(abs(dx - dy * 0.68), abs(dx + dy * 0.72), abs(dy - 0.12 * dx))
            if r_oct < 0.42:
                lvl = 4 if (r_oct < 0.28 or crack < 0.20) else 3
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, lvl, mode)
            elif crack < 0.16 and r_oct < 0.96:
                lvl = 4 if r_oct < 0.62 else (3 if r_oct < 0.82 else 2)
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, lvl, mode)
            elif r_oct < 0.78:
                shard = _cellular(gx, gy, 4.2, 377)
                if shard < 0.28 and r_oct > 0.46:
                    _set_block(diff, x0, y0, gx, gy, px_sz, (*C_COAL, 255))
                else:
                    s = _clamp01(0.84 - r_oct * 0.64 + shard * 0.22)
                    d = _bayer(gx, gy)
                    lvl = 3 if s >= 0.54 + d * 0.18 else (2 if s >= 0.30 + d * 0.18 else 1)
                    _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, lvl, mode)
            elif r_oct < 1.02 and ((gx + gy) & 1) == 0:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 1, mode)


def paint_smoked_iron_and_chain(diff, rect_iron, rect_chain):
    """Sắt hun khói sắc cạnh (`#18141D -> #6B6375`) cho 3 vòng cổ có gai, còng chân & mắt xích 3D rỗng lòng!"""
    x0, y0, w, h = rect_iron
    px_sz = 2
    gw, gh = w // px_sz, h // px_sz
    for gy in range(gh):
        ny = (gy + 0.5) / gh
        for gx in range(gw):
            if gy in (0, gh - 1):
                col = C_IRON_0
            elif gy == 3 and (gx % 5 in (1, 2, 3)):
                col = C_IRON_3
            else:
                cyl = max(0.0, 1.0 - abs(ny - 0.36) * 1.45)
                cl = (_cellular(gx, gy, 3.6, 221) - 0.5) * 0.28
                col = _quantize(0.16 + cyl * 0.68 + cl, IRON_RAMP, gx, gy, dither=0.28)
            _set_block(diff, x0, y0, gx, gy, px_sz, (*col, 255))
    # Đinh tán nổi sắc `#867E90` trên vòng cổ
    for rx in (6, gw // 2, gw - 7):
        ry = gh // 2
        _set_block(diff, x0, y0, rx, ry, px_sz, (*C_IRON_4, 255))
        _set_block(diff, x0, y0, rx, ry - 1, px_sz, (*C_IRON_3, 255))
        _set_block(diff, x0, y0, rx, ry + 1, px_sz, (*C_IRON_0, 255))

    # Mắt xích 3D rỗng lòng (`CHAIN_LINK`, binary alpha cutout sạch cho `entityCutoutNoCull`!)
    cx0, cy0, cw, ch = rect_chain
    diff[cy0:cy0 + ch, cx0:cx0 + cw] = (0, 0, 0, 0)
    px_c = 4
    cgw, cgh = cw // px_c, ch // px_c
    for gy in range(cgh):
        ny = (gy + 0.5) / cgh
        for gx in range(cgw):
            nx = (gx + 0.5) / cgw
            r_out = ((abs(nx - 0.50) / 0.44) ** 2.6 + (abs(ny - 0.50) / 0.46) ** 2.6) ** (1.0 / 2.6)
            r_in  = ((abs(nx - 0.50) / 0.20) ** 2.4 + (abs(ny - 0.50) / 0.24) ** 2.4) ** (1.0 / 2.4)
            if r_out > 1.02 or r_in < 0.86:
                continue
            ring_mid = 1.0 - abs((r_out - 0.72) / 0.30)
            v = _clamp01(0.18 + ring_mid * 0.66 + (0.28 - ny * 0.38))
            if ring_mid > 0.72 and ny < 0.46:
                col = C_IRON_4 if (ny < 0.26 and abs(nx - 0.50) < 0.26) else C_IRON_3
            else:
                col = _quantize(v, IRON_RAMP, gx, gy, dither=0.24)
            _set_block(diff, cx0, cy0, gx, gy, px_c, (*col, 255))


def paint_eye_stepped(diff, glow, rect, mode: str, px_sz: int = 2):
    """Mắt sói khe xếch pixel sắc bậc (0 gradient mờ phẳng!)."""
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    for gy in range(gh):
        ny = (gy + 0.5) / gh
        for gx in range(gw):
            nx = (gx + 0.5) / gw
            _set_block(diff, x0, y0, gx, gy, px_sz, (*C_OBS_0, 255))
            d = math.hypot((nx - 0.50) * 1.55, (ny - 0.50) * 1.95)
            # Đồng tử khe dọc rực trắng vàng sáng nhất ở tâm mắt
            slit = abs(nx - 0.50) * 4.5 + abs(ny - 0.50) * 1.5
            if slit < 0.65 or d < 0.34:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 4, mode)
            elif d < 0.66:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 3, mode)
            elif d < 0.90:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 2, mode)
            elif d < 1.06 and ((gx + gy) & 1) == 0:
                _set_magma_block(diff, glow, x0, y0, gx, gy, px_sz, 1, mode)


def paint_quantized_part(diff, rect, ramp, px_sz: int = 2, seed: int = 401, ridge_x: bool = True):
    x0, y0, w, h = rect
    gw, gh = w // px_sz, h // px_sz
    for gy in range(gh):
        ny = (gy + 0.5) / gh
        for gx in range(gw):
            nx = (gx + 0.5) / gw
            r_f = (1.0 - abs(nx - 0.50) * 1.6) * 0.30 if ridge_x else 0.0
            cl = (_cellular(gx, gy, 3.5, seed) - 0.5) * 0.24
            col = _quantize(0.14 + ny * 0.58 + r_f + cl, ramp, gx, gy, dither=0.24)
            _set_block(diff, x0, y0, gx, gy, px_sz, (*col, 255))


def build_textures() -> None:
    verify_mat_layout()
    tex_dir = ASSETS / "textures" / "entity"
    tex_dir.mkdir(parents=True, exist_ok=True)

    # 5 biến thể đồng bộ 100%:
    # - Phase 1 (`normal`): 3 đầu cùng 1 da hắc diện & 1 chất liệu sừng xương cháy; phân hóa MẮT + KHE MẠCH MÁ (Alpha Đỏ / Fire Cam Vàng / Shadow Tím)!
    # - Phase 1 Overdrive (`enraged`): rực nóng hơn trên các khe nứt & lõi than hồng.
    # - Phase 2 (`alpha` / `fire` / `shadow`): đầu giữa (`EYE_ALPHA` + `HEAD_ALPHA`) & khe năng lượng đổi đúng màu Đỏ / Cam / Tím!
    variants = [
        # (var_key, base_name, body_mode, eye_alpha_mode, eye_fire_mode, eye_shadow_mode)
        ("normal",  "cerberus",         "fire",    "alpha",   "fire",   "shadow"),
        ("enraged", "cerberus_enraged", "enraged", "enraged", "enraged","shadow"),
        ("alpha",   "cerberus_alpha",   "alpha",   "alpha",   "alpha",  "alpha"),
        ("fire",    "cerberus_fire",    "fire",    "fire",    "fire",   "fire"),
        ("shadow",  "cerberus_shadow",  "shadow",  "shadow",  "shadow", "shadow"),
    ]

    FANG_RAMP = ((98, 87, 102), (174, 162, 152), (222, 212, 198), (247, 242, 232))
    CLAW_RAMP = (C_OBS_0, (43, 36, 51), (74, 64, 84), (116, 105, 128))
    JOINT_RAMP = (C_DARK_CHIP, C_OBS_0, C_OBS_1)

    for var_key, base_name, body_mode, e_a, e_f, e_s in variants:
        diff = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
        glow = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)

        paint_obsidian_hide(diff, glow, MAT["OBS_HIDE"],         body_mode, cracked=False, seed=11)
        paint_obsidian_hide(diff, glow, MAT["OBS_HIDE_CRACKED"], body_mode, cracked=True,  seed=23)
        paint_belly_dark_seams(diff, glow, MAT["BELLY_DARK_SEAMS"], body_mode, seed=73)
        paint_smoked_iron_and_chain(diff, MAT["IRON_SMOKED"], MAT["CHAIN_LINK"])

        paint_charred_horn(diff, glow, MAT["CHARRED_HORN"], body_mode, seed=211)
        paint_limb_and_paw(diff, glow, MAT["LIMB_DARK_SEAM"], MAT["PAW_DARK_OBSIDIAN"], body_mode, seed=151)
        paint_layered_fur_boss(diff, glow, MAT["CHARRED_FUR"], body_mode, scorched_tips=False, seed=81, px_sz=4)

        paint_obsidian_hide(diff, glow, MAT["HEAD_ALPHA"],  body_mode, cracked=False, cheek_vein=e_a, seed=101)
        paint_obsidian_hide(diff, glow, MAT["HEAD_FIRE"],   body_mode, cracked=False, cheek_vein=e_f, seed=107)
        paint_obsidian_hide(diff, glow, MAT["HEAD_SHADOW"], body_mode, cracked=False, cheek_vein=e_s, seed=113)
        paint_mouth_magma_stepped(diff, glow, MAT["MOUTH_MAGMA"], body_mode, px_sz=4)

        paint_eye_stepped(diff, glow, MAT["EYE_ALPHA"],  e_a, px_sz=2)
        paint_eye_stepped(diff, glow, MAT["EYE_FIRE"],   e_f, px_sz=2)
        paint_eye_stepped(diff, glow, MAT["EYE_SHADOW"], e_s, px_sz=2)

        paint_quantized_part(diff, MAT["FANG_IVORY"],     FANG_RAMP,  px_sz=2, seed=401, ridge_x=True)
        paint_quantized_part(diff, MAT["CLAW_OBSIDIAN"],  CLAW_RAMP,  px_sz=2, seed=409, ridge_x=True)
        paint_magma_core_cracked(diff, glow, MAT["MAGMA_CORE"], body_mode, px_sz=2)
        paint_layered_fur_boss(diff, glow, MAT["FUR_SCORCHED"], body_mode, scorched_tips=True, seed=97, px_sz=2)

        paint_quantized_part(diff, MAT["DARK_JOINT"],     JOINT_RAMP, px_sz=4, seed=421, ridge_x=False)
        paint_obsidian_hide(diff, glow, MAT["SPINE_OBSIDIAN"], body_mode, cracked=False, seed=433, px_sz=4)
        # Bắt sáng gờ đá sống lưng (`SPINE_OBSIDIAN`)
        sx0, sy0, sw, sh = MAT["SPINE_OBSIDIAN"]
        for gx in range(sw // 4):
            if _hash2(gx, 1, 439) > 0.25:
                _set_block(diff, sx0, sy0, gx, 1, 4, (*C_OBS_3, 255))
            if _hash2(gx, 2, 443) > 0.68:
                _set_block(diff, sx0, sy0, gx, 2, 4, (*C_SCAR, 255))

        Image.fromarray(diff, "RGBA").save(tex_dir / f"{base_name}.png")
        Image.fromarray(glow, "RGBA").save(tex_dir / f"{base_name}_glowmask.png")

    print(f"TEX_OK: 10 tactile pixel-art textures (5 variants x diffuse+glowmask, {TEX_W}x{TEX_H} RGBA) -> {tex_dir}")


# =============================================================================
# 6. BỘ RENDER PREVIEW 3D Z-BUFFER ALPHA-CUTOUT ĐA GÓC (P1 6 GÓC + P2 3 DẠNG)
# =============================================================================
def collect_world_geometry(geo: dict):
    bone_map = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}
    xforms = {}

    def get_xform(name):
        if name in xforms:
            return xforms[name]
        b = bone_map[name]
        piv = np.array(b.get("pivot", [0.0, 0.0, 0.0]), dtype=np.float64)
        R_loc = bedrock_rot_matrix(b.get("rotation", [0.0, 0.0, 0.0]))
        t_loc = piv - R_loc @ piv
        parent = b.get("parent")
        if parent and parent in bone_map:
            Rp, tp = get_xform(parent)
            R = Rp @ R_loc
            t = Rp @ t_loc + tp
        else:
            R, t = R_loc, t_loc
        xforms[name] = (R, t)
        return R, t

    faces = []
    pts_all = []
    face_defs = [
        ("north", (0, 1, 2, 3)),
        ("south", (5, 4, 7, 6)),
        ("west",  (4, 0, 3, 7)),
        ("east",  (1, 5, 6, 2)),
        ("up",    (3, 2, 6, 7)),
        ("down",  (4, 5, 1, 0)),
    ]

    for b in geo["minecraft:geometry"][0]["bones"]:
        Rb, tb = get_xform(b["name"])
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            corners = np.array([
                [ox,      oy,      oz],
                [ox + sx, oy,      oz],
                [ox + sx, oy + sy, oz],
                [ox,      oy + sy, oz],
                [ox,      oy,      oz + sz],
                [ox + sx, oy,      oz + sz],
                [ox + sx, oy + sy, oz + sz],
                [ox,      oy + sy, oz + sz],
            ], dtype=np.float64)
            if "rotation" in c:
                cp = np.array(c["pivot"], dtype=np.float64)
                Rc = bedrock_rot_matrix(c["rotation"])
                corners = ((corners - cp) @ Rc.T) + cp
            world_c = (corners @ Rb.T) + tb
            pts_all.append(world_c)
            uv_map = c["uv"]
            for fname, idxs in face_defs:
                if fname in uv_map:
                    faces.append((world_c[list(idxs)], uv_map[fname]))

    all_p = np.vstack(pts_all)
    return faces, all_p.min(axis=0), all_p.max(axis=0)


def rasterize(faces, diff_img, glow_img, view_mat, width, height, scale, center,
              bg=(22, 20, 28), light_dir=None):
    fb = np.zeros((height, width, 3), dtype=np.float32)
    fb[:, :] = np.array(bg, dtype=np.float32)
    zbuf = np.full((height, width), -1e9, dtype=np.float32)
    cx, cy = width * 0.5, height * 0.54
    if light_dir is None:
        light_dir = np.array([0.42, 0.78, -0.46], dtype=np.float64)
    light_dir = light_dir / np.linalg.norm(light_dir)

    def rtri(p0, p1, p2, uv0, uv1, uv2, shade):
        min_x = max(0, int(math.floor(min(p0[0], p1[0], p2[0]))))
        max_x = min(width - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
        min_y = max(0, int(math.floor(min(p0[1], p1[1], p2[1]))))
        max_y = min(height - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
        if min_x > max_x or min_y > max_y:
            return
        area = (p1[0] - p0[0]) * (p2[1] - p0[1]) - (p2[0] - p0[0]) * (p1[1] - p0[1])
        if abs(area) < 1e-4:
            return
        inv = 1.0 / area
        xs = np.arange(min_x, max_x + 1, dtype=np.float32) + 0.5
        ys = np.arange(min_y, max_y + 1, dtype=np.float32) + 0.5
        gx, gy = np.meshgrid(xs, ys)
        w0 = ((p1[0] - gx) * (p2[1] - gy) - (p2[0] - gx) * (p1[1] - gy)) * inv
        w1 = ((p2[0] - gx) * (p0[1] - gy) - (p0[0] - gx) * (p2[1] - gy)) * inv
        w2 = 1.0 - w0 - w1
        inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not np.any(inside):
            return
        z = w0 * p0[2] + w1 * p1[2] + w2 * p2[2]
        sub_z = zbuf[min_y:max_y + 1, min_x:max_x + 1]
        cand = inside & (z > sub_z)
        if not np.any(cand):
            return
        u = np.clip((w0[cand] * uv0[0] + w1[cand] * uv1[0] + w2[cand] * uv2[0]).astype(np.int32), 0, TEX_W - 1)
        v = np.clip((w0[cand] * uv0[1] + w1[cand] * uv1[1] + w2[cand] * uv2[1]).astype(np.int32), 0, TEX_H - 1)
        ap = diff_img[v, u, 3] >= 128.0
        if not np.any(ap):
            return
        cy_i, cx_i = np.where(cand)
        cy_i, cx_i = cy_i[ap], cx_i[ap]
        u, v = u[ap], v[ap]
        sub_z[cy_i, cx_i] = z[cy_i, cx_i]
        dc = diff_img[v, u, :3]
        gc = glow_img[v, u, :3]
        ga = glow_img[v, u, 3:4] / 255.0
        lit = dc * shade * (1.0 - ga * 0.85) + gc * (ga * 1.15)
        fb[min_y + cy_i, min_x + cx_i] = np.clip(lit, 0, 255)

    for quad, uv in faces:
        rel = quad - center[None, :]
        cam = (view_mat @ rel.T).T
        n = np.cross(quad[1] - quad[0], quad[3] - quad[0])
        nl = np.linalg.norm(n)
        if nl < 1e-6:
            continue
        n /= nl
        shade = 0.46 + 0.54 * abs(float(np.dot(n, light_dir)))
        scr = np.stack([cx - cam[:, 0] * scale, cy - cam[:, 1] * scale, cam[:, 2]], axis=1)
        u0, v0 = uv["uv"]
        uw, uh = uv["uv_size"]
        u1, v1 = u0 + max(1, uw) - 0.01, v0 + max(1, uh) - 0.01
        uvs = [(u0, v1), (u1, v1), (u1, v0), (u0, v0)]
        rtri(scr[0], scr[1], scr[2], uvs[0], uvs[1], uvs[2], shade)
        rtri(scr[0], scr[2], scr[3], uvs[0], uvs[2], uvs[3], shade)

    return Image.fromarray(fb.astype(np.uint8), "RGB")


def render_previews(geo_p1: dict, geo_p2: dict) -> None:
    tex_dir = ASSETS / "textures" / "entity"
    def load_pair(name):
        return (
            np.array(Image.open(tex_dir / f"{name}.png").convert("RGBA"), dtype=np.float32),
            np.array(Image.open(tex_dir / f"{name}_glowmask.png").convert("RGBA"), dtype=np.float32),
        )

    d_p1, g_p1 = load_pair("cerberus")
    d_en, g_en = load_pair("cerberus_enraged")
    d_al, g_al = load_pair("cerberus_alpha")
    d_fi, g_fi = load_pair("cerberus_fire")
    d_sh, g_sh = load_pair("cerberus_shadow")

    faces1, bmin1, bmax1 = collect_world_geometry(geo_p1)
    c1 = (bmin1 + bmax1) * 0.5
    span1 = float(np.max(bmax1 - bmin1))

    faces2, bmin2, bmax2 = collect_world_geometry(geo_p2)
    c2 = (bmin2 + bmax2) * 0.5
    span2 = float(np.max(bmax2 - bmin2))

    def cam_mat(yaw_deg, pitch_deg):
        y, p = math.radians(yaw_deg), math.radians(pitch_deg)
        cy, sy = math.cos(y), math.sin(y)
        cp, sp = math.cos(p), math.sin(p)
        return np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])

    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    pw, ph = 560, 420
    sc1 = (min(pw, ph) * 0.84) / max(1.0, span1)
    sc2 = (min(pw, ph) * 0.84) / max(1.0, span2)
    bg = (22, 20, 28)

    views = [
        (180,  8, sc1 * 1.48, np.array([0.0, 34.0, -14.0]), d_p1, g_p1, "1. FRONT: 3 SPIKED COLLARS + CHAINS + STAGGERED FANGS + HIGH CHEST"),
        (142, 12, sc1 * 1.22, c1 + np.array([0.0, 2.0, -4.0]), d_p1, g_p1, "2. 3/4 FRONT: DIGITIGRADE HOUND STANCE + CHARRED MANE + UNIFIED HORNS"),
        (-90,  5, sc1 * 1.15, c1,                           d_p1, g_p1, "3. SIDE PROFILE: COMPACT TORSO + TUCKED WAIST + 3D TAIL CLUB"),
        ( 35, 12, sc1 * 1.32, np.array([0.0, 30.0, +42.0]), d_p1, g_p1, "4. REAR 3/4: 3D FUR + BONE SPINES + CRACKED EMBER TAIL CLUB"),
        (165,  8, sc1 * 2.10, np.array([0.0, 44.0, -42.0]), d_p1, g_p1, "5. CLOSE-UP: 3 HEADS, UNIFIED CHARRED HORNS, MAGMA THROAT, COLLARS"),
        (142, 12, sc1 * 1.22, c1 + np.array([0.0, 2.0, -4.0]), d_en, g_en, "6. ENRAGED OVERDRIVE: BLAZING PIXEL CREVICES & CRACKED CORES"),
    ]
    sheet1 = Image.new("RGB", (pw * 3, ph * 2), (16, 15, 22))
    for i, (yw, pt, sc, ctr, dm, gm, title) in enumerate(views):
        im = rasterize(faces1, dm, gm, cam_mat(yw, pt), pw, ph, sc, ctr, bg=bg)
        ImageDraw.Draw(im).text((10, 8), title, fill=(255, 245, 184))
        sheet1.paste(im, ((i % 3) * pw, (i // 3) * ph))
    sheet1.save(PREVIEW_DIR / "cerberus_boss_v8_p1_sheet.png")

    p2_specs = [
        (d_al, g_al, 142, 12, "P2 SINGLE: ALPHA_HEAD (CRIMSON-GOLD EYE/CHEEK + SPIKED COLLAR)"),
        (d_fi, g_fi, -142, 12, "P2 SINGLE: FIRE_HEAD (ORANGE-GOLD EYE/CHEEK + CHARRED MANE)"),
        (d_sh, g_sh, 146, 12, "P2 SINGLE: SHADOW_HEAD (VIOLET EYE/CHEEK + VIOLET TAIL CORE)"),
    ]
    sheet2 = Image.new("RGB", (pw * 3, ph), (16, 15, 22))
    for i, (dm, gm, yw, pt, title) in enumerate(p2_specs):
        im = rasterize(faces2, dm, gm, cam_mat(yw, pt), pw, ph, sc2 * 1.28, c2, bg=bg)
        ImageDraw.Draw(im).text((10, 8), title, fill=(255, 245, 184))
        sheet2.paste(im, (i * pw, 0))
    sheet2.save(PREVIEW_DIR / "cerberus_boss_v8_p2_sheet.png")

    print(
        f"PREVIEW_OK: Saved P1 & P2 sheets -> {PREVIEW_DIR} | "
        f"P1 bbox X=[{bmin1[0]:.1f}..{bmax1[0]:.1f}] Y=[{bmin1[1]:.1f}..{bmax1[1]:.1f}] Z=[{bmin1[2]:.1f}..{bmax1[2]:.1f}] | "
        f"P2 bbox X=[{bmin2[0]:.1f}..{bmax2[0]:.1f}] Y=[{bmin2[1]:.1f}..{bmax2[1]:.1f}] Z=[{bmin2[2]:.1f}..{bmax2[2]:.1f}]"
    )


if __name__ == "__main__":
    geo_p1, cubes_p1, meta_p1 = build_cerberus_geo(single_head=False)
    geo_p2, cubes_p2, meta_p2 = build_cerberus_geo(single_head=True)
    build_textures()
    render_previews(geo_p1, geo_p2)
    print(f"ALL_DONE: Cerberus Boss v8 Muscular Hellhound (P1: {meta_p1['bones']}b/{cubes_p1}c | P2: {meta_p2['bones']}b/{cubes_p2}c | {TEX_W}x{TEX_H})")

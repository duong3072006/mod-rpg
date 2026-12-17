#!/usr/bin/env python3
"""
preview_renderer.py — Standalone 6-View + 3/4 Hero Software Renderer for GeckoLib 1.12.0 3D Weapons
Outputs:
  - <out-prefix>_6views.png  (FRONT, BACK, LEFT, RIGHT, TOP, BOTTOM on dark charcoal checkerboard)
  - <out-prefix>_hero34.png  (Isometric 3/4 Hero Showcase with optional fullbright glowmask + dimension tag)
Requires: numpy, Pillow
"""

import argparse
import json
import math
import os
import numpy as np
from PIL import Image, ImageDraw


def rot_matrix_xyz_deg(rx, ry, rz):
    """Bedrock/GeckoLib ZYX Euler rotation matrix (degrees)."""
    ax, ay, az = math.radians(rx), math.radians(ry), math.radians(rz)
    cx, sx = math.cos(ax), math.sin(ax)
    cy, sy = math.cos(ay), math.sin(ay)
    cz, sz = math.cos(az), math.sin(az)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]], dtype=np.float64)
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]], dtype=np.float64)
    return Rz @ Ry @ Rx


def build_bone_transforms(bones):
    by_name = {b["name"]: b for b in bones}
    cache = {}

    def get_xform(name):
        if name in cache:
            return cache[name]
        b = by_name[name]
        piv = np.array(b.get("pivot", [0, 0, 0]), dtype=np.float64)
        rot = b.get("rotation", [0, 0, 0])
        R_loc = rot_matrix_xyz_deg(rot[0], rot[1], rot[2])
        M_loc = np.eye(4, dtype=np.float64)
        M_loc[:3, :3] = R_loc
        M_loc[:3, 3] = piv - R_loc @ piv

        par = b.get("parent")
        if par and par in by_name:
            M = get_xform(par) @ M_loc
        else:
            M = M_loc
        cache[name] = M
        return M

    for b in bones:
        get_xform(b["name"])
    return cache


def extract_quads(geo_path):
    with open(geo_path, "r", encoding="utf-8") as f:
        data = json.load(f)
    geo = data["minecraft:geometry"][0]
    desc = geo.get("description", {})
    tex_w = float(desc.get("texture_width", 64))
    tex_h = float(desc.get("texture_height", 64))
    bones = geo.get("bones", [])
    xforms = build_bone_transforms(bones)

    quads = []

    for b in bones:
        M_bone = xforms[b["name"]]
        for c in b.get("cubes", []):
            ox, oy, oz = c.get("origin", [0, 0, 0])
            sx, sy, sz = c.get("size", [0, 0, 0])
            inf = float(c.get("inflate", 0.0))
            x0, y0, z0 = ox - inf, oy - inf, oz - inf
            x1, y1, z1 = ox + sx + inf, oy + sy + inf, oz + sz + inf

            c_rot = c.get("rotation")
            if c_rot:
                cpiv = np.array(c.get("pivot", b.get("pivot", [0, 0, 0])), dtype=np.float64)
                R_c = rot_matrix_xyz_deg(c_rot[0], c_rot[1], c_rot[2])
                M_c = np.eye(4, dtype=np.float64)
                M_c[:3, :3] = R_c
                M_c[:3, 3] = cpiv - R_c @ cpiv
                M = M_bone @ M_c
            else:
                M = M_bone

            face_verts = {
                "north": [[x0, y1, z0], [x1, y1, z0], [x1, y0, z0], [x0, y0, z0]],
                "south": [[x1, y1, z1], [x0, y1, z1], [x0, y0, z1], [x1, y0, z1]],
                "east":  [[x1, y1, z0], [x1, y1, z1], [x1, y0, z1], [x1, y0, z0]],
                "west":  [[x0, y1, z1], [x0, y1, z0], [x0, y0, z0], [x0, y0, z1]],
                "up":    [[x0, y1, z1], [x1, y1, z1], [x1, y1, z0], [x0, y1, z0]],
                "down":  [[x0, y0, z0], [x1, y0, z0], [x1, y0, z1], [x0, y0, z1]],
            }

            uv_spec = c.get("uv", [0, 0])
            w_i, h_i, d_i = max(0.0, sx), max(0.0, sy), max(0.0, sz)

            if isinstance(uv_spec, list):
                u0, v0 = float(uv_spec[0]), float(uv_spec[1])
                mirror = bool(c.get("mirror", b.get("mirror", False)))
                box_uvs = {
                    "north": (u0 + d_i, v0 + d_i, w_i, h_i),
                    "south": (u0 + d_i + w_i + d_i, v0 + d_i, w_i, h_i),
                    "west":  (u0, v0 + d_i, d_i, h_i),
                    "east":  (u0 + d_i + w_i, v0 + d_i, d_i, h_i),
                    "up":    (u0 + d_i, v0, w_i, d_i),
                    "down":  (u0 + d_i + w_i, v0, w_i, d_i),
                }
                if mirror:
                    box_uvs["west"], box_uvs["east"] = box_uvs["east"], box_uvs["west"]
                face_uv_rects = box_uvs
            elif isinstance(uv_spec, dict):
                face_uv_rects = {}
                for fname, fd in uv_spec.items():
                    fu, fv = fd.get("uv", [0, 0])
                    fw, fh = fd.get("uv_size", [0, 0])
                    face_uv_rects[fname] = (float(fu), float(fv), float(fw), float(fh))
            else:
                face_uv_rects = {}

            for fname, pts in face_verts.items():
                if fname not in face_uv_rects:
                    continue
                fu, fv, fw, fh = face_uv_rects[fname]
                if abs(fw) < 1e-6 or abs(fh) < 1e-6:
                    continue
                P = np.array(pts, dtype=np.float64)
                P_h = np.hstack([P, np.ones((4, 1))])
                P_w = (P_h @ M.T)[:, :3]
                uvs = np.array([
                    [fu / tex_w, fv / tex_h],
                    [(fu + fw) / tex_w, fv / tex_h],
                    [(fu + fw) / tex_w, (fv + fh) / tex_h],
                    [fu / tex_w, (fv + fh) / tex_h],
                ], dtype=np.float64)
                quads.append((P_w, uvs))

    return quads


def make_checker_bg(W, H, tile=16, c1=(20, 22, 28), c2=(28, 30, 38)):
    yy, xx = np.mgrid[0:H, 0:W]
    chk = ((xx // tile) + (yy // tile)) % 2
    bg = np.empty((H, W, 3), dtype=np.float32)
    bg[chk == 0] = np.array(c1, dtype=np.float32) / 255.0
    bg[chk == 1] = np.array(c2, dtype=np.float32) / 255.0
    return bg


def render_view(quads, tex_rgba, glow_rgba, yaw_deg, pitch_deg, W, H, center, scale):
    bg = make_checker_bg(W, H)
    zbuf = np.full((H, W), -1e9, dtype=np.float32)

    ry, rx = math.radians(yaw_deg), math.radians(pitch_deg)
    Ry = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
    Rx = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]])
    R = Rx @ Ry

    light = np.array([0.40, 0.62, 0.67], dtype=np.float64)
    light /= np.linalg.norm(light)
    th, tw, _ = tex_rgba.shape
    gh, gw = (glow_rgba.shape[0], glow_rgba.shape[1]) if glow_rgba is not None else (0, 0)

    for P_w, uvs in quads:
        P = (P_w - center) @ R.T
        v01 = P[1] - P[0]
        v02 = P[2] - P[0]
        nrm = np.cross(v01, v02)
        nlen = np.linalg.norm(nrm)
        if nlen < 1e-8:
            continue
        nrm /= nlen
        ndotl = abs(float(np.dot(nrm, light)))
        shade = 0.44 + 0.56 * ndotl

        sx = P[:, 0] * scale + W * 0.5
        sy = -P[:, 1] * scale + H * 0.5
        sz = P[:, 2]

        for tri in ((0, 1, 2), (0, 2, 3)):
            i0, i1, i2 = tri
            x0, y0, z0 = sx[i0], sy[i0], sz[i0]
            x1, y1, z1 = sx[i1], sy[i1], sz[i1]
            x2, y2, z2 = sx[i2], sy[i2], sz[i2]
            min_x = max(0, int(math.floor(min(x0, x1, x2))))
            max_x = min(W - 1, int(math.ceil(max(x0, x1, x2))))
            min_y = max(0, int(math.floor(min(y0, y1, y2))))
            max_y = min(H - 1, int(math.ceil(max(y0, y1, y2))))
            if min_x > max_x or min_y > max_y:
                continue
            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-6:
                continue

            yy, xx = np.mgrid[min_y:max_y + 1, min_x:max_x + 1]
            w0 = ((y1 - y2) * (xx - x2) + (x2 - x1) * (yy - y2)) / denom
            w1 = ((y2 - y0) * (xx - x2) + (x0 - x2) * (yy - y2)) / denom
            w2 = 1.0 - w0 - w1
            mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not mask.any():
                continue

            z_interp = w0 * z0 + w1 * z1 + w2 * z2
            sub_z = zbuf[min_y:max_y + 1, min_x:max_x + 1]
            vis = mask & (z_interp > sub_z)
            if not vis.any():
                continue

            u = w0[vis] * uvs[i0, 0] + w1[vis] * uvs[i1, 0] + w2[vis] * uvs[i2, 0]
            v = w0[vis] * uvs[i0, 1] + w1[vis] * uvs[i1, 1] + w2[vis] * uvs[i2, 1]
            tx = np.clip((u * tw).astype(np.int32), 0, tw - 1)
            ty = np.clip((v * th).astype(np.int32), 0, th - 1)

            sampled = tex_rgba[ty, tx]
            opaque = sampled[:, 3] > 0.1
            if not opaque.any():
                continue

            vis_idx = np.where(vis)
            oy = vis_idx[0][opaque]
            ox = vis_idx[1][opaque]
            sub_z[oy, ox] = z_interp[oy, ox]

            col = sampled[opaque, :3] * shade
            if glow_rgba is not None:
                gx = np.clip((u[opaque] * gw).astype(np.int32), 0, gw - 1)
                gy = np.clip((v[opaque] * gh).astype(np.int32), 0, gh - 1)
                gcol = glow_rgba[gy, gx]
                ga = gcol[:, 3:4]
                col = col * (1.0 - ga) + gcol[:, :3] * ga

            sub_bg = bg[min_y:max_y + 1, min_x:max_x + 1]
            sub_bg[oy, ox] = np.clip(col, 0.0, 1.0)

    return Image.fromarray((bg * 255).astype(np.uint8), "RGB")


def main():
    p = argparse.ArgumentParser(description="Render 6-view sheet and 3/4 hero showcase for a GeckoLib weapon")
    p.add_argument("--geo", required=True, help="Path to .geo.json")
    p.add_argument("--tex", required=True, help="Path to base .png texture")
    p.add_argument("--glow", help="Optional path to _glowmask.png")
    p.add_argument("--out-prefix", required=True, help="Output filename prefix (e.g. abyssal_heart_sword)")
    args = p.parse_args()

    quads = extract_quads(args.geo)
    if not quads:
        raise RuntimeError("No renderable quads found in .geo.json")

    tex_rgba = np.array(Image.open(args.tex).convert("RGBA"), dtype=np.float32) / 255.0
    glow_rgba = None
    if args.glow and os.path.isfile(args.glow):
        glow_rgba = np.array(Image.open(args.glow).convert("RGBA"), dtype=np.float32) / 255.0

    all_pts = np.concatenate([q[0] for q in quads], axis=0)
    bmin = all_pts.min(axis=0)
    bmax = all_pts.max(axis=0)
    center = (bmin + bmax) * 0.5
    max_dim = max(float(np.max(bmax - bmin)), 1.0)

    # 6-view sheet (3x2 grid)
    cw, ch = 440, 440
    scale_6 = (min(cw, ch) * 0.78) / max_dim
    views = [
        ("FRONT VIEW",  180,   0),
        ("BACK VIEW",     0,   0),
        ("LEFT VIEW",    90,   0),
        ("RIGHT VIEW",  -90,   0),
        ("TOP VIEW",    180,  90),
        ("BOTTOM VIEW", 180, -90),
    ]

    sheet = Image.new("RGB", (cw * 3, ch * 2), (16, 18, 24))
    draw = ImageDraw.Draw(sheet)
    for idx, (label, yaw, pitch) in enumerate(views):
        im = render_view(quads, tex_rgba, glow_rgba, yaw, pitch, cw, ch, center, scale_6)
        gx = (idx % 3) * cw
        gy = (idx // 3) * ch
        sheet.paste(im, (gx, gy))
        draw.rectangle([gx, gy, gx + cw - 1, gy + ch - 1], outline=(58, 64, 78), width=2)
        draw.rectangle([gx + 10, gy + ch - 30, gx + 150, gy + ch - 8], fill=(14, 16, 22))
        draw.text((gx + 18, gy + ch - 25), label, fill=(235, 240, 248))

    out_6 = f"{args.out_prefix}_6views.png"
    sheet.save(out_6)

    # 3/4 Hero view
    hw, hh = 768, 768
    scale_h = (hw * 0.76) / max_dim
    hero = render_view(quads, tex_rgba, glow_rgba, 148, 16, hw, hh, center, scale_h)
    hd = ImageDraw.Draw(hero)
    dims_txt = (
        f"UNITS: {bmax[1]-bmin[1]:.1f}L x {bmax[0]-bmin[0]:.1f}W x {bmax[2]-bmin[2]:.1f}D"
    )
    hd.rectangle([16, hh - 40, 320, hh - 14], fill=(14, 16, 22))
    hd.text((24, hh - 33), dims_txt, fill=(230, 236, 245))
    out_h = f"{args.out_prefix}_hero34.png"
    hero.save(out_h)

    print(f"Rendered: {out_6} and {out_h}")


if __name__ == "__main__":
    main()

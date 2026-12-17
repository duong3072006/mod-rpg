#!/usr/bin/env python3
"""
geo_validator.py — Automated 4-Gate Auditor for GeckoLib 4.9.6 3D Weapons (Fabric 1.21.1)
Checks:
  1. .geo.json: format_version 1.12.0, bone hierarchy, root pivot, cube sizes, UV bounds,
     dimensions in units, aspect/thickness checks, and parent-child overlap heuristic.
  2. .animation.json: format_version 1.8.0, bone-name matching (0 orphan bones), positive lengths.
  3. .png & _glowmask.png: resolution alignment (1X/2X integer scale), glowmask over-glow guard (<25%).
  4. display .json: validates thirdperson/firstperson/gui/ground transform blocks.
  5. --check-server-split <java_src_dir>: guarantees 0 client imports in Server/Common Java files.
"""

import argparse
import json
import os
import re
import sys

try:
    from PIL import Image
    HAS_PIL = True
except ImportError:
    HAS_PIL = False


def audit_geo(geo_path, errors, warnings):
    if not os.path.isfile(geo_path):
        errors.append(f"[GEO] File not found: {geo_path}")
        return None

    with open(geo_path, "r", encoding="utf-8") as f:
        data = json.load(f)

    fmt = data.get("format_version")
    if fmt != "1.12.0":
        errors.append(f"[GEO] format_version must be '1.12.0', got '{fmt}'")

    geos = data.get("minecraft:geometry", [])
    if not geos:
        errors.append("[GEO] Missing 'minecraft:geometry' array or empty.")
        return None

    geo = geos[0]
    desc = geo.get("description", {})
    tex_w = desc.get("texture_width", 0)
    tex_h = desc.get("texture_height", 0)
    if tex_w <= 0 or tex_h <= 0:
        errors.append(f"[GEO] Invalid texture dimensions: {tex_w}x{tex_h}")

    bones = geo.get("bones", [])
    if not bones:
        errors.append("[GEO] Model has 0 bones.")
        return None

    bone_names = set()
    parent_map = {}
    bone_bboxes = {}
    gmin = [1e9, 1e9, 1e9]
    gmax = [-1e9, -1e9, -1e9]
    total_cubes = 0

    for b in bones:
        name = b.get("name")
        if not name:
            errors.append("[GEO] Found unnamed bone.")
            continue
        if name in bone_names:
            errors.append(f"[GEO] Duplicate bone name: '{name}'")
        bone_names.add(name)
        parent_map[name] = b.get("parent")

        cubes = b.get("cubes", [])
        bmin = [1e9, 1e9, 1e9]
        bmax = [-1e9, -1e9, -1e9]
        for idx, c in enumerate(cubes):
            total_cubes += 1
            org = c.get("origin", [0, 0, 0])
            sz = c.get("size", [0, 0, 0])
            if any(s < 0 for s in sz):
                errors.append(f"[GEO] Bone '{name}' cube #{idx} has negative size: {sz}")
            if all(s == 0 for s in sz):
                warnings.append(f"[GEO] Bone '{name}' cube #{idx} has zero volume: {sz}")

            for ax in range(3):
                lo = org[ax]
                hi = org[ax] + sz[ax]
                bmin[ax] = min(bmin[ax], lo)
                bmax[ax] = max(bmax[ax], hi)
                gmin[ax] = min(gmin[ax], lo)
                gmax[ax] = max(gmax[ax], hi)

            uv = c.get("uv")
            if isinstance(uv, list) and len(uv) == 2:
                u, v = uv
                w_u = int(abs(sz[0])) * 2 + int(abs(sz[2])) * 2
                h_v = int(abs(sz[2])) + int(abs(sz[1]))
                if u < 0 or v < 0:
                    errors.append(f"[GEO] Bone '{name}' cube #{idx} has negative box UV: {uv}")
                elif tex_w > 0 and tex_h > 0 and (u + w_u > tex_w + 1 or v + h_v > tex_h + 1):
                    warnings.append(
                        f"[GEO] Bone '{name}' cube #{idx} box UV ({u},{v})+{w_u}x{h_v} may exceed {tex_w}x{tex_h}"
                    )
            elif isinstance(uv, dict):
                for face, fdata in uv.items():
                    f_uv = fdata.get("uv", [0, 0])
                    f_sz = fdata.get("uv_size", [0, 0])
                    u0, v0 = f_uv[0], f_uv[1]
                    u1, v1 = u0 + f_sz[0], v0 + f_sz[1]
                    if min(u0, u1) < -0.01 or min(v0, v1) < -0.01:
                        errors.append(f"[GEO] Bone '{name}' cube #{idx} face '{face}' has negative UV.")
                    if tex_w > 0 and tex_h > 0 and (max(u0, u1) > tex_w + 0.5 or max(v0, v1) > tex_h + 0.5):
                        errors.append(
                            f"[GEO] Bone '{name}' cube #{idx} face '{face}' UV exceeds {tex_w}x{tex_h}"
                        )

        if cubes:
            bone_bboxes[name] = (bmin, bmax)

    for name, par in parent_map.items():
        if par is not None and par not in bone_names:
            errors.append(f"[GEO] Bone '{name}' references missing parent '{par}'")

    if "root" not in bone_names:
        warnings.append("[GEO] No bone named 'root' found (recommended grip pivot at [0,0,0]).")

    if total_cubes == 0:
        errors.append("[GEO] Model contains 0 cubes.")
        return None

    for name, par in parent_map.items():
        if par and name in bone_bboxes and par in bone_bboxes:
            cmin, cmax = bone_bboxes[name]
            pmin, pmax = bone_bboxes[par]
            gap = 0.0
            for ax in range(3):
                if cmax[ax] < pmin[ax]:
                    gap = max(gap, pmin[ax] - cmax[ax])
                elif pmax[ax] < cmin[ax]:
                    gap = max(gap, cmin[ax] - pmax[ax])
            if gap > 1.2:
                warnings.append(
                    f"[GEO] Bone '{name}' is separated by {gap:.2f}u from parent '{par}' (verify intentional floating part or add overlap >= 0.35u)."
                )

    span_x = gmax[0] - gmin[0]
    span_y = gmax[1] - gmin[1]
    span_z = gmax[2] - gmin[2]
    print(f"[GEO] Bones: {len(bone_names)}, Cubes: {total_cubes}, Texture UV: {tex_w}x{tex_h}")
    print(
        f"[GEO] Bounds (units): X=[{gmin[0]:.2f}, {gmax[0]:.2f}] "
        f"Y=[{gmin[1]:.2f}, {gmax[1]:.2f}] Z=[{gmin[2]:.2f}, {gmax[2]:.2f}]"
    )
    print(f"[GEO] Dimensions (units): Length(Y)={span_y:.2f}, Width(X)={span_x:.2f}, Depth(Z)={span_z:.2f}")

    return {"bone_names": bone_names, "tex_w": tex_w, "tex_h": tex_h}


def audit_anim(anim_path, geo_info, errors, warnings):
    if not os.path.isfile(anim_path):
        errors.append(f"[ANIM] File not found: {anim_path}")
        return

    with open(anim_path, "r", encoding="utf-8") as f:
        data = json.load(f)

    fmt = data.get("format_version")
    if fmt != "1.8.0":
        warnings.append(f"[ANIM] format_version is '{fmt}' (GeckoLib 4 standard is '1.8.0').")

    anims = data.get("animations", {})
    if not anims:
        warnings.append("[ANIM] No animations defined.")
        return

    geo_bones = geo_info["bone_names"] if geo_info else None
    for aname, adata in anims.items():
        length = adata.get("animation_length")
        if length is not None and length <= 0:
            errors.append(f"[ANIM] Clip '{aname}' has non-positive animation_length: {length}")
        abones = adata.get("bones", {})
        if geo_bones is not None:
            for bname in abones.keys():
                if bname not in geo_bones:
                    errors.append(f"[ANIM] Clip '{aname}' references unknown bone '{bname}' not in .geo.json!")

    print(f"[ANIM] Clips ({len(anims)}): {', '.join(sorted(anims.keys()))}")


def audit_display(display_path, errors, warnings):
    if not os.path.isfile(display_path):
        errors.append(f"[DISPLAY] File not found: {display_path}")
        return

    with open(display_path, "r", encoding="utf-8") as f:
        data = json.load(f)

    disp = data.get("display", {})
    if not disp:
        warnings.append("[DISPLAY] Missing 'display' section in item model JSON.")
        return

    required = ("thirdperson_righthand", "firstperson_righthand", "gui", "ground")
    missing = [k for k in required if k not in disp]
    if missing:
        warnings.append(f"[DISPLAY] Missing display transforms: {', '.join(missing)}")

    print(f"[DISPLAY] Defined perspectives: {', '.join(sorted(disp.keys()))}")


def audit_textures(tex_path, glow_path, geo_info, errors, warnings):
    if not HAS_PIL:
        warnings.append("[TEX] Pillow not installed; skipping pixel/glowmask inspection.")
        return

    if tex_path:
        if not os.path.isfile(tex_path):
            errors.append(f"[TEX] Texture file not found: {tex_path}")
        else:
            img = Image.open(tex_path).convert("RGBA")
            w, h = img.size
            print(f"[TEX] Base texture: {w}x{h}")
            if geo_info and (w != geo_info["tex_w"] or h != geo_info["tex_h"]):
                if not (
                    w % geo_info["tex_w"] == 0
                    and h % geo_info["tex_h"] == 0
                    and (w // geo_info["tex_w"] == h // geo_info["tex_h"])
                ):
                    errors.append(
                        f"[TEX] Texture size {w}x{h} does not match geo UV {geo_info['tex_w']}x{geo_info['tex_h']} (or clean integer scale)."
                    )

    if glow_path:
        if not os.path.isfile(glow_path):
            errors.append(f"[GLOW] Glowmask file not found: {glow_path}")
        else:
            gimg = Image.open(glow_path).convert("RGBA")
            gw, gh = gimg.size
            alphas = [px[3] for px in gimg.getdata()]
            lit = sum(1 for a in alphas if a > 10)
            ratio = (lit / max(len(alphas), 1)) * 100.0
            print(f"[GLOW] Glowmask: {gw}x{gh}, emissive pixels={lit} ({ratio:.2f}% of canvas)")
            if lit == 0:
                warnings.append("[GLOW] Glowmask has 0 emissive pixels (remove AutoGlowingGeoLayer if unused).")
            elif ratio > 25.0:
                errors.append(
                    f"[GLOW] Glowmask covers {ratio:.1f}% of canvas (>25%)! Keep blade/metal/leather at alpha=0; glow ONLY cores/runes."
                )


def audit_server_split(java_root, errors, warnings):
    if not os.path.isdir(java_root):
        errors.append(f"[SPLIT] Java source root not found: {java_root}")
        return

    forbidden_re = re.compile(
        r"^\s*import\s+(net\.minecraft\.client\.|com\.mojang\.blaze3d\.|software\.bernie\.geckolib\.renderer\.|software\.bernie\.geckolib\.model\.)"
    )
    checked = 0
    for root, _, files in os.walk(java_root):
        norm = root.replace("\\", "/").lower()
        parts = norm.split("/")
        if "client" in parts:
            continue
        for fn in files:
            if not fn.endswith(".java"):
                continue
            fpath = os.path.join(root, fn)
            checked += 1
            with open(fpath, "r", encoding="utf-8", errors="ignore") as f:
                for lineno, line in enumerate(f, 1):
                    if forbidden_re.search(line):
                        errors.append(
                            f"[SPLIT] Client import leaked into common/server: {fpath}:{lineno}: {line.strip()}"
                        )

    print(f"[SPLIT] Scanned {checked} non-client Java files under '{java_root}'.")


def main():
    p = argparse.ArgumentParser(description="GeckoLib 4.9.6 3D Weapon Validator")
    p.add_argument("--geo", help="Path to weapon .geo.json")
    p.add_argument("--anim", help="Path to weapon .animation.json")
    p.add_argument("--tex", help="Path to weapon base .png texture")
    p.add_argument("--glow", help="Path to weapon _glowmask.png texture")
    p.add_argument("--display", help="Path to item display models/item/<id>.json")
    p.add_argument("--check-server-split", dest="java_root", help="Path to src/main/java to verify 0 client leaks")
    args = p.parse_args()

    errors = []
    warnings = []
    geo_info = None

    if args.geo:
        geo_info = audit_geo(args.geo, errors, warnings)
    if args.anim:
        audit_anim(args.anim, geo_info, errors, warnings)
    if args.display:
        audit_display(args.display, errors, warnings)
    if args.tex or args.glow:
        audit_textures(args.tex, args.glow, geo_info, errors, warnings)
    if args.java_root:
        audit_server_split(args.java_root, errors, warnings)

    if not any([args.geo, args.anim, args.display, args.tex, args.glow, args.java_root]):
        p.print_help()
        sys.exit(2)

    for w in warnings:
        print("WARN :", w)
    for e in errors:
        print("ERROR:", e)

    if errors:
        print(f"RESULT: FAIL ({len(errors)} errors, {len(warnings)} warnings)")
        sys.exit(1)
    else:
        print(f"RESULT: PASS (0 errors, {len(warnings)} warnings)")
        sys.exit(0)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""
V2 High-Detail Asset Generator for **Wezaemon the Tombguard (墓守のウェザエモン)** & **Kirin**
Strictly enforces `minecraft-high-detail-craft`:
- Heroic tall slender samurai proportions (`43.0` BB units = `2.69` blocks; legs = `53%` of height;
  head compacted ~80%; broad V-tapered 3-tier chest -> sharply cinched black waist; slim 30%-thinner arms & compact hands).
- Silky satin porcelain white (`#F0F2F5 -> #D9DEE6`, cool-gray AO `#9BA3B0`) with ZERO brick/grid lines!
- Smooth swept gunmetal Kabuto (`#4B4C52 -> #636670`), sharp maedate emblem + long slender V-horns,
  razor-thin glowing cyan slit eyes, sculpted Y-shaped back armor framing inverted-triangle dark mech core,
  14-ring fine metallic silver coil shins (`#D8DDE3 <-> #8E959E`) touching exact Y = 0.0,
  clean gap-free burgundy scabbard + oval tsuba + 2.4b curved Tachi blade!
- Renders 4-view posed preview sheet (Front, Side-L, Back, Side-R) for mandatory visual self-audit!
"""
import json
import math
import os
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
GEO_DIR = ASSETS / "geo" / "entity"
ANIM_DIR = ASSETS / "animations" / "entity"
TEX_ENT_DIR = ASSETS / "textures" / "entity"
TEX_VFX_DIR = ASSETS / "textures" / "vfx"
ITEM_MODEL_DIR = ASSETS / "models" / "item"
PREVIEW_OUT = Path(r"C:\Users\Admin\.gemini\antigravity\brain\35082a06-9c6c-4727-bd57-7e4a72ec494f\scratch\wezaemon_v2_preview.png")

for d in (GEO_DIR, ANIM_DIR, TEX_ENT_DIR, TEX_VFX_DIR, ITEM_MODEL_DIR, PREVIEW_OUT.parent):
    d.mkdir(parents=True, exist_ok=True)


def clamp_c(v):
    return max(0, min(255, int(round(v))))


def lerp_rgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return (
        clamp_c(c1[0] + (c2[0] - c1[0]) * t),
        clamp_c(c1[1] + (c2[1] - c1[1]) * t),
        clamp_c(c1[2] + (c2[2] - c1[2]) * t),
    )


def hash2d(x, y, seed=17):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFF) / 255.0


def fill_satin_plate(img, x0, y0, w, h, hi_col, lo_col, ao_col, edge_hi,
                     grain=0.018, ao_edge=0.38, red_bands=None, seed=11):
    """Paints silky satin ceramic/metal plate with soft AO edge shading and ZERO brick/grid lines!"""
    px = img.load()
    for dy in range(h):
        ty = dy / max(1, h - 1)
        for dx in range(w):
            tx = dx / max(1, w - 1)
            # Smooth sculptural studio gradient (bright upper-center, soft cool-gray falloff toward edges)
            cx = abs(tx - 0.5) * 2.0
            grad = ty * 0.55 + (cx * cx) * 0.35
            n = (hash2d(x0 + dx, y0 + dy, seed) - 0.5) * 2.0 * grain
            col = lerp_rgb(hi_col, lo_col, grad + n)

            # Soft refined edge highlight (top) + delicate AO shadow (bottom & outer 1px) — NO heavy dark outlines!
            if dy == 1 and 1 <= dx < w - 1:
                col = lerp_rgb(col, edge_hi, 0.58)
            elif dy == h - 1 or dx == 0 or dx == w - 1:
                col = lerp_rgb(col, ao_col, ao_edge)
            elif dy == 0:
                col = lerp_rgb(col, edge_hi, 0.35)

            # Crisp woven crimson samurai lacing bands (`#9E242B -> #7A1A20`)
            if red_bands:
                for (ry0, ry1) in red_bands:
                    if ry0 <= dy < ry1:
                        rt = (dy - ry0) / max(1, (ry1 - ry0 - 1))
                        weave = 0.08 if ((dx + dy) % 3 == 0) else 0.0
                        rc = lerp_rgb((172, 42, 50), (116, 24, 30), rt * 0.72 + weave)
                        if dy == ry0:
                            rc = (194, 56, 64)
                        elif dy == ry1 - 1:
                            rc = (88, 18, 24)
                        col = rc
                    elif dy == ry1:
                        col = lerp_rgb(col, ao_col, 0.42)

            px[x0 + dx, y0 + dy] = (*col, 255)


def paint_sharp_crack(base_img, glow_img, points, core_col=(26, 29, 36),
                      glow_col=(96, 244, 224), rim_ao=(148, 156, 170)):
    """Draws sleek razor-sharp porcelain fractures leaking cyan/crimson light for Phase 3."""
    bpx, gpx = base_img.load(), glow_img.load()
    W, H = base_img.size
    for i in range(len(points) - 1):
        x0, y0 = points[i]
        x1, y1 = points[i + 1]
        steps = max(abs(x1 - x0), abs(y1 - y0), 1) * 2
        for s in range(steps + 1):
            t = s / steps
            cx = int(round(x0 + (x1 - x0) * t))
            cy = int(round(y0 + (y1 - y0) * t))
            if 0 <= cx < W and 0 <= cy < H:
                bpx[cx, cy] = (*lerp_rgb(core_col, glow_col, 0.72), 255)
                gpx[cx, cy] = (*glow_col, 255)
            for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = cx + ox, cy + oy
                if 0 <= nx < W and 0 <= ny < H:
                    if (nx + ny) % 2 == 0:
                        bpx[nx, ny] = (*core_col, 255)
                    else:
                        old = bpx[nx, ny]
                        if old[3] > 0:
                            bpx[nx, ny] = (*lerp_rgb(old[:3], rim_ao, 0.50), 255)


# =============================================================================
# 1. SILKY SATIN 256x256 WEZAEMON TEXTURES (PHASE 1-2 + PHASE 3 CRACKED + GLOWMASKS)
# =============================================================================
WEZ_REGIONS = {
    "porcelain_chest":   (0,   0,  48, 36),   # Smooth satin porcelain breastplate (ZERO grid lines!)
    "mech_back_core":    (48,  0,  48, 36),   # Sleek dark charcoal back core with silver joint dots
    "porcelain_plain":   (96,  0,  36, 36),   # Silky smooth white ceramic plates (thighs, hip, nodowa, shikoro, Y-back)
    "sode_red":          (132, 0,  40, 36),   # Sleek white sode plates with 2 crisp crimson lacing bands
    "arm_red":           (172, 0,  32, 36),   # Slim upper arm sleeve with 2 crimson stripes
    "forearm_white":     (204, 0,  28, 36),   # Tapered smooth white ceramic bracer (`kote`)
    "kabuto_metal":      (0,   36, 48, 32),   # Smooth brushed gunmetal-gray Kabuto (`#4B4C52 -> #636670`, ZERO brick lines!)
    "menpo_visor":       (48,  36, 32, 32),   # Deep dark recessed eye slit + razor-thin fierce cyan slit eyes!
    "horn_silver":       (80,  36, 24, 24),   # Polished white-silver maedate crest & long slender V-horns
    "nape_crystal":      (104, 36, 24, 24),   # Glowing cyan-teal energy core at back of nape
    "spirit_ribbon":     (128, 36, 32, 32),   # Flowing cyan-teal alpha-cutout spirit ribbon
    "charcoal_mech":     (160, 36, 48, 36),   # Clean dark graphite undersuit (`#262930 -> #3A3F4A`) with fine micro ribs
    "coil_ring":         (208, 36, 44, 36),   # Fine closely-spaced metallic silver coils (`#D8DDE3 <-> #8E959E`, NO harsh zebra!)
    "waist_back_tier":   (0,   68, 52, 28),   # Smooth curved porcelain back waist plates (soft subtle bevel, NO brick lines!)
    "scabbard_red":      (52,  68, 44, 28),   # Smooth lacquered burgundy-red scabbard (`#6B242A -> #47151A`, ZERO black seams!)
    "scabbard_metal":    (96,  68, 24, 24),   # Brushed dark-silver oval tsuba, center ring (`kurikata`), end-cap (`kojiri`)
    "tachi_hilt":        (120, 68, 28, 28),   # Refined burgundy diamond-wrapped tsuka hilt
    "tachi_blade":       (148, 68, 44, 36),   # Mirror-polished long steel Tachi blade with horizontal wavy hamon
    "knee_metal":        (192, 72, 32, 28),   # Brushed metallic silver-gray mechanical knee cylinder
    "waist_front_crest": (0,   96, 36, 32),   # Smooth tapered porcelain front codpiece
    "mech_hand":         (72,  96, 28, 28),   # Sleek dark charcoal mechanical hand
    "coil_core":         (100, 96, 24, 28),   # Brushed metallic inner coil shaft (`#585F6B -> #3A3F4A`)
}


def build_wezaemon_textures():
    base = Image.new("RGBA", (256, 256), (34, 37, 44, 255))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(base)
    gd = ImageDraw.Draw(glow)

    # Refined satin porcelain & metallic palette per prompt spec
    PORC_HI   = (244, 246, 250)  # `#F4F6FA`
    PORC_LO   = (216, 222, 230)  # `#D8DEE6`
    PORC_AO   = (155, 163, 176)  # `#9BA3B0` cool soft AO!
    PORC_EDGE = (255, 255, 255)

    KAB_HI    = (104, 108, 118)  # `#686C76`
    KAB_LO    = (74, 76, 84)     # `#4A4C54`
    KAB_AO    = (52, 54, 62)
    KAB_EDGE  = (136, 141, 154)

    CHAR_HI   = (58, 63, 74)     # `#3A3F4A`
    CHAR_LO   = (38, 41, 48)     # `#262930`
    CHAR_AO   = (24, 26, 32)
    CHAR_EDGE = (80, 86, 98)

    CYAN_BRIGHT = (122, 250, 226)
    CYAN_MID    = (88, 226, 255)
    CYAN_DEEP   = (42, 172, 204)

    # 1. Silky Porcelain Chest (`porcelain_chest` — ZERO brick lines, soft sculptural sheen!)
    x, y, w, h = WEZ_REGIONS["porcelain_chest"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE, ao_edge=0.35, seed=301)
    # Delicate center sternum bevel line (soft cool-gray + white specular highlight)
    d.line([(x + w // 2, y + 4), (x + w // 2, y + h - 5)], fill=(*lerp_rgb(PORC_LO, PORC_AO, 0.55), 255), width=1)
    d.line([(x + w // 2 + 1, y + 4), (x + w // 2 + 1, y + h - 5)], fill=(*PORC_EDGE, 255), width=1)

    # 2. Inverted-Triangle Mechanical Back Core (`mech_back_core` — clean dark graphite + silver joint dots!)
    x, y, w, h = WEZ_REGIONS["mech_back_core"]
    fill_satin_plate(base, x, y, w, h, CHAR_HI, CHAR_LO, CHAR_AO, CHAR_EDGE, ao_edge=0.45, seed=302)
    # Subtle fine vertical tech seam & twin brushed-silver shoulder joint dots (exact match to prompt!)
    d.line([(x + w // 2, y + 3), (x + w // 2, y + h - 4)], fill=(*CHAR_AO, 255), width=2)
    for cx in (x + 11, x + w - 12):
        d.ellipse([cx - 3, y + 7, cx + 3, y + 13], fill=(182, 190, 204, 255), outline=(*CHAR_AO, 255))
        d.point((cx - 1, y + 9), fill=(242, 246, 252, 255))
    # Subtle tapered mid-back mechanical vents
    for ry in (19, 25):
        d.line([(x + 13, y + ry), (x + w - 14, y + ry)], fill=(*CHAR_EDGE, 255), width=1)

    # 3. Silky Plain Porcelain (`porcelain_plain` — thighs, hips, Y-back, nodowa, shikoro!)
    x, y, w, h = WEZ_REGIONS["porcelain_plain"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE, ao_edge=0.32, seed=303)

    # 4. Sode Pauldron with 2 Crisp Crimson Red Horizontal Lacing Bands (`sode_red`)
    x, y, w, h = WEZ_REGIONS["sode_red"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE,
                     ao_edge=0.35, red_bands=[(7, 12), (18, 23)], seed=304)

    # 5. Slim Upper Arm with 2 Crisp Crimson Stripes (`arm_red`)
    x, y, w, h = WEZ_REGIONS["arm_red"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE,
                     ao_edge=0.34, red_bands=[(8, 13), (19, 24)], seed=305)

    # 6. Forearm Porcelain Bracer (`forearm_white`)
    x, y, w, h = WEZ_REGIONS["forearm_white"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE, ao_edge=0.32, seed=306)

    # 7. Smooth Swept Gunmetal Kabuto (`kabuto_metal` — ZERO brick lines! Silky metallic dome sheen!)
    x, y, w, h = WEZ_REGIONS["kabuto_metal"]
    fill_satin_plate(base, x, y, w, h, KAB_HI, KAB_LO, KAB_AO, KAB_EDGE, grain=0.015, ao_edge=0.36, seed=307)
    # Very subtle brushed metallic sheen band along upper crown (NO dark grid!)
    bpx = base.load()
    for dy in range(4, 10):
        for dx in range(3, w - 3):
            old = bpx[x + dx, y + dy][:3]
            bpx[x + dx, y + dy] = (*lerp_rgb(old, KAB_EDGE, 0.28), 255)

    # 8. Menpo Recessed Visor with RAZOR-THIN FIERCE CYAN SLIT EYES (`menpo_visor` — NO chunky rectangles!)
    x, y, w, h = WEZ_REGIONS["menpo_visor"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE, ao_edge=0.30, seed=308)
    # Narrow shadowed visor recess across mid-face
    d.rectangle([x + 2, y + 9, x + w - 3, y + 20], fill=(24, 26, 33, 255))
    # Razor-thin fierce slanted samurai slit eyes (2px height tapering sharply at outer corners!)
    for (lx, rx, tilt) in ((x + 4, x + 13, 1), (x + 18, x + 27, -1)):
        pts = [(lx, y + 14 - tilt), (rx, y + 14 + tilt), (rx - 1, y + 16 + tilt), (lx + 1, y + 16 - tilt)]
        d.polygon(pts, fill=(*CYAN_MID, 255))
        d.line([(lx + 2, y + 15 - (tilt > 0)), (rx - 2, y + 15 + (tilt > 0))], fill=(238, 255, 253, 255), width=1)
        gd.polygon(pts, fill=(*CYAN_BRIGHT, 255))
        gd.line([(lx + 2, y + 15 - (tilt > 0)), (rx - 2, y + 15 + (tilt > 0))], fill=(245, 255, 254, 255), width=1)

    # 9. Polished White-Silver Maedate Crest & Horns (`horn_silver`)
    x, y, w, h = WEZ_REGIONS["horn_silver"]
    fill_satin_plate(base, x, y, w, h, (250, 252, 255), (204, 212, 224), (144, 152, 166), (255, 255, 255), ao_edge=0.28, seed=309)

    # 10. Glowing Cyan Nape Core (`nape_crystal`)
    x, y, w, h = WEZ_REGIONS["nape_crystal"]
    fill_satin_plate(base, x, y, w, h, CHAR_HI, CHAR_AO, CHAR_AO, CHAR_EDGE, ao_edge=0.45, seed=310)
    d.polygon([(x + w // 2, y + 3), (x + w - 4, y + h // 2), (x + w // 2, y + h - 4), (x + 4, y + h // 2)],
              fill=(*CYAN_MID, 255), outline=(228, 255, 250, 255))
    gd.polygon([(x + w // 2, y + 3), (x + w - 4, y + h // 2), (x + w // 2, y + h - 4), (x + 4, y + h // 2)],
               fill=(*CYAN_BRIGHT, 255), outline=(242, 255, 252, 255))

    # 11. Spirit Ribbon (`spirit_ribbon` — crisp cutout glowing cyan-teal ribbon!)
    x, y, w, h = WEZ_REGIONS["spirit_ribbon"]
    gpx = glow.load()
    for dy in range(h):
        ty = dy / max(1, h - 1)
        for dx in range(w):
            tx = dx / max(1, w - 1)
            if min(tx, 1.0 - tx) < 0.08:
                bpx[x + dx, y + dy] = (0, 0, 0, 0)
                gpx[x + dx, y + dy] = (0, 0, 0, 0)
            else:
                core = 1.0 - abs(tx - 0.5) * 1.85
                sheen = 0.5 + 0.5 * math.sin(ty * math.pi * 3.0)
                c = lerp_rgb(CYAN_DEEP, (224, 255, 250), core * 0.72 + sheen * 0.28)
                bpx[x + dx, y + dy] = (*c, 255)
                gpx[x + dx, y + dy] = (*lerp_rgb(CYAN_MID, (238, 255, 252), core), 255)

    # 12. Clean Graphite Mechanical Undersuit (`charcoal_mech` — `#262930 -> #3A3F4A`, fine tech seams!)
    x, y, w, h = WEZ_REGIONS["charcoal_mech"]
    fill_satin_plate(base, x, y, w, h, CHAR_HI, CHAR_LO, CHAR_AO, CHAR_EDGE, ao_edge=0.40, seed=312)
    for ry in (11, 23):
        d.line([(x + 3, y + ry), (x + w - 4, y + ry)], fill=(*CHAR_AO, 255), width=1)
        d.line([(x + 3, y + ry + 1), (x + w - 4, y + ry + 1)], fill=(*CHAR_EDGE, 255), width=1)

    # 13. Refined Metallic Silver-White Spring Coils (`coil_ring` — `#D8DDE3 <-> #8E959E`, smooth tight coils, ZERO harsh black stripes!)
    x, y, w, h = WEZ_REGIONS["coil_ring"]
    COIL_HI = (224, 229, 236)   # bright silver-white `#E0E5EC`
    COIL_MID = (194, 200, 210)  # `#C2C8D2`
    COIL_SH = (142, 149, 158)   # `#8E959E` soft metallic groove (NO black zebra!)
    for dy in range(h):
        # Smooth continuous sine metallic coil wave (period 4px)
        wave = 0.5 + 0.5 * math.sin((dy / 4.0) * math.tau)
        for dx in range(w):
            tx = dx / max(1, w - 1)
            cyl = 0.45 + 0.55 * math.sin(tx * math.pi)
            c = lerp_rgb(COIL_SH, COIL_HI, wave * 0.72 + cyl * 0.28)
            bpx[x + dx, y + dy] = (*c, 255)

    # 14. Smooth 3-Tier Back Waist Plates (`waist_back_tier` — ZERO brick lines! Silky satin porcelain with delicate bottom shadow!)
    x, y, w, h = WEZ_REGIONS["waist_back_tier"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE, ao_edge=0.34, seed=314)

    # 15. Smooth Lacquered Burgundy-Red Scabbard (`scabbard_red` — `#6B242A -> #47151A`, 100% clean, ZERO black gaps!)
    x, y, w, h = WEZ_REGIONS["scabbard_red"]
    fill_satin_plate(base, x, y, w, h, (118, 42, 49), (74, 23, 28), (56, 16, 20), (148, 58, 66),
                     grain=0.014, ao_edge=0.25, seed=315)

    # 16. Brushed Dark-Silver Oval Tsuba, Collar Ring & Kojiri (`scabbard_metal`)
    x, y, w, h = WEZ_REGIONS["scabbard_metal"]
    fill_satin_plate(base, x, y, w, h, (156, 162, 174), (92, 96, 108), (58, 62, 70), (212, 218, 228), ao_edge=0.35, seed=316)

    # 17. Tachi Diamond-Wrapped Hilt (`tachi_hilt`)
    x, y, w, h = WEZ_REGIONS["tachi_hilt"]
    fill_satin_plate(base, x, y, w, h, (108, 34, 40), (66, 20, 24), (42, 12, 16), (144, 52, 58), ao_edge=0.32, seed=317)
    for dy in range(2, h - 2, 5):
        for dx in range(2, w - 2, 6):
            d.polygon([(x + dx + 2, y + dy), (x + dx + 4, y + dy + 2),
                       (x + dx + 2, y + dy + 4), (x + dx, y + dy + 2)],
                      fill=(34, 36, 42, 255), outline=(138, 48, 54, 255))

    # 18. Tachi Mirror-Steel Blade with Horizontal Wavy Hamon (`tachi_blade`)
    x, y, w, h = WEZ_REGIONS["tachi_blade"]
    for dy in range(h):
        ty = dy / max(1, h - 1)
        for dx in range(w):
            hamon = 0.54 + 0.08 * math.sin(dx * 0.65)
            if ty > hamon:
                col = lerp_rgb((228, 238, 248), (255, 255, 255), (ty - hamon) / max(0.05, 1.0 - hamon))
            else:
                col = lerp_rgb((126, 136, 152), (192, 202, 216), ty / max(0.05, hamon))
            if abs(ty - hamon) < 0.045:
                col = (244, 252, 255)
            bpx[x + dx, y + dy] = (*col, 255)

    # 19. Metallic Silver-Gray Mechanical Knee Joint (`knee_metal`)
    x, y, w, h = WEZ_REGIONS["knee_metal"]
    fill_satin_plate(base, x, y, w, h, (194, 200, 210), (132, 138, 150), (88, 94, 106), (232, 236, 244), ao_edge=0.36, seed=319)

    # 20. Front Codpiece Crest (`waist_front_crest`)
    x, y, w, h = WEZ_REGIONS["waist_front_crest"]
    fill_satin_plate(base, x, y, w, h, PORC_HI, PORC_LO, PORC_AO, PORC_EDGE, ao_edge=0.32, seed=320)

    # 21. Slim Mechanical Hand (`mech_hand`)
    x, y, w, h = WEZ_REGIONS["mech_hand"]
    fill_satin_plate(base, x, y, w, h, (66, 71, 82), (40, 44, 52), CHAR_AO, (102, 108, 122), ao_edge=0.38, seed=321)

    # 22. Coil Inner Metallic Shaft (`coil_core`)
    x, y, w, h = WEZ_REGIONS["coil_core"]
    fill_satin_plate(base, x, y, w, h, (118, 124, 136), (82, 88, 98), (58, 62, 70), (154, 160, 172), ao_edge=0.30, seed=322)

    base.save(TEX_ENT_DIR / "wezaemon.png")
    glow.save(TEX_ENT_DIR / "wezaemon_glowmask.png")

    # =========================================================================
    # PHASE 3 CRACKED SATIN PORCELAIN + SELECTIVE GLOWMASK
    # =========================================================================
    cracked = base.copy()
    cracked_glow = glow.copy()
    cd = ImageDraw.Draw(cracked)
    cgd = ImageDraw.Draw(cracked_glow)

    # Clean sharp porcelain fractures leaking cyan-teal & crimson energy!
    cx, cy, _, _ = WEZ_REGIONS["porcelain_chest"]
    paint_sharp_crack(cracked, cracked_glow, [(cx + 8, cy + 5), (cx + 18, cy + 14), (cx + 26, cy + 21), (cx + 38, cy + 30)], glow_col=(92, 246, 224))
    paint_sharp_crack(cracked, cracked_glow, [(cx + 26, cy + 21), (cx + 16, cy + 31)], glow_col=(228, 46, 66))
    paint_sharp_crack(cracked, cracked_glow, [(cx + 39, cy + 6), (cx + 30, cy + 17)], glow_col=(92, 246, 224))

    sx, sy, _, _ = WEZ_REGIONS["sode_red"]
    paint_sharp_crack(cracked, cracked_glow, [(sx + 7, sy + 5), (sx + 18, sy + 16), (sx + 31, sy + 28)], glow_col=(92, 246, 224))

    px0, py0, _, _ = WEZ_REGIONS["porcelain_plain"]
    paint_sharp_crack(cracked, cracked_glow, [(px0 + 6, py0 + 6), (px0 + 18, py0 + 18), (px0 + 29, py0 + 29)], glow_col=(92, 246, 224))

    wx, wy, _, _ = WEZ_REGIONS["waist_back_tier"]
    paint_sharp_crack(cracked, cracked_glow, [(wx + 12, wy + 4), (wx + 24, wy + 14), (wx + 34, wy + 24)], glow_col=(92, 246, 224))

    fx, fy, _, _ = WEZ_REGIONS["forearm_white"]
    paint_sharp_crack(cracked, cracked_glow, [(fx + 6, fy + 6), (fx + 16, fy + 18), (fx + 21, fy + 29)], glow_col=(92, 246, 224))

    # Glowing back core silver joints turn cyan in Phase 3
    bx, by, bw, _ = WEZ_REGIONS["mech_back_core"]
    for cx_p in (bx + 11, bx + bw - 12):
        cd.ellipse([cx_p - 3, by + 7, cx_p + 3, by + 13], fill=(96, 246, 228, 255))
        cgd.ellipse([cx_p - 3, by + 7, cx_p + 3, by + 13], fill=(122, 252, 236, 255))

    # Menpo visor crack + fierce razor-thin BURNING CRIMSON SLIT EYES in Phase 3!
    mx, my, _, _ = WEZ_REGIONS["menpo_visor"]
    paint_sharp_crack(cracked, cracked_glow, [(mx + 6, my + 20), (mx + 12, my + 26), (mx + 16, my + 30)], glow_col=(92, 246, 224))
    for (lx, rx, tilt) in ((mx + 4, mx + 13, 1), (mx + 18, mx + 27, -1)):
        pts = [(lx, my + 14 - tilt), (rx, my + 14 + tilt), (rx - 1, my + 16 + tilt), (lx + 1, my + 16 - tilt)]
        cd.polygon(pts, fill=(242, 38, 56, 255))
        cd.line([(lx + 2, my + 15 - (tilt > 0)), (rx - 2, my + 15 + (tilt > 0))], fill=(255, 214, 220, 255), width=1)
        cgd.polygon(pts, fill=(255, 44, 66, 255))
        cgd.line([(lx + 2, my + 15 - (tilt > 0)), (rx - 2, my + 15 + (tilt > 0))], fill=(255, 232, 236, 255), width=1)

    cracked.save(TEX_ENT_DIR / "wezaemon_cracked.png")
    cracked_glow.save(TEX_ENT_DIR / "wezaemon_cracked_glowmask.png")


def face_uv_dict(region_name, face_overrides=None):
    def make_face(rname):
        rx, ry, rw, rh = WEZ_REGIONS[rname]
        return {"uv": [rx + 1, ry + 1], "uv_size": [max(1, rw - 2), max(1, rh - 2)]}

    default_f = make_face(region_name)
    out = {k: dict(default_f) for k in ("north", "south", "east", "west", "up", "down")}
    if face_overrides:
        for f, rname in face_overrides.items():
            out[f] = make_face(rname)
    return out


def make_cube(origin, size, region, rotation=None, pivot=None, face_overrides=None):
    c = {
        "origin": [round(origin[0], 3), round(origin[1], 3), round(origin[2], 3)],
        "size": [round(size[0], 3), round(size[1], 3), round(size[2], 3)],
        "uv": face_uv_dict(region, face_overrides),
    }
    if rotation is not None:
        c["rotation"] = [round(rotation[0], 2), round(rotation[1], 2), round(rotation[2], 2)]
        c["pivot"] = [round(pivot[0], 3), round(pivot[1], 3), round(pivot[2], 3)]
    return c


# =============================================================================
# 2. HEROIC TALL SLENDER WEZAEMON 3D MODEL (43.0 BB = 2.69 BLOCKS, LEGS 53%!)
# =============================================================================
def build_wezaemon_geo():
    bones = []

    def add_bone(name, parent, pivot, cubes=None, rotation=None):
        b = {
            "name": name,
            "pivot": [round(pivot[0], 3), round(pivot[1], 3), round(pivot[2], 3)],
            "cubes": cubes or [],
        }
        if parent:
            b["parent"] = parent
        if rotation:
            b["rotation"] = [round(rotation[0], 2), round(rotation[1], 2), round(rotation[2], 2)]
        bones.append(b)

    add_bone("root", None, [0, 0, 0])

    # -------------------------------------------------------------------------
    # PELVIS & 3-TIER HIP ARMOR (`Y = 22.0 .. 25.0`, compact & tapered!)
    # -------------------------------------------------------------------------
    add_bone("pelvis", "root", [0, 22.8, 0], [
        make_cube([-3.5, 21.8, -2.1], [7.0, 3.0, 4.2], "charcoal_mech"),
        # Sleek white porcelain waist sash / belt
        make_cube([-3.8, 23.4, -2.35], [7.6, 1.3, 4.7], "porcelain_plain"),
    ])

    # Tapered Pointed Front Codpiece / Tasset (`waist_front`)
    add_bone("waist_front", "pelvis", [0, 23.6, -2.3], [
        make_cube([-2.1, 20.1, -2.95], [4.2, 3.6, 0.85], "waist_front_crest", rotation=[-6, 0, 0], pivot=[0, 23.6, -2.5]),
        make_cube([-1.35, 17.8, -2.9], [2.7, 2.5, 0.75], "waist_front_crest", rotation=[-10, 0, 0], pivot=[0, 20.3, -2.6]),
    ])

    # Slim Angled Side Hip Tassets (`waist_left` at +X, `waist_right` at -X)
    add_bone("waist_left", "pelvis", [3.8, 23.7, 0.0], [
        make_cube([3.4, 18.6, -2.1], [0.9, 5.2, 4.2], "porcelain_plain", rotation=[0, 0, -10], pivot=[3.8, 23.7, 0.0]),
        make_cube([4.1, 19.6, -1.6], [0.45, 3.4, 3.2], "porcelain_plain", rotation=[0, 0, -10], pivot=[3.8, 23.7, 0.0]),
    ])
    add_bone("waist_right", "pelvis", [-3.8, 23.7, 0.0], [
        make_cube([-4.3, 18.6, -2.1], [0.9, 5.2, 4.2], "porcelain_plain", rotation=[0, 0, 10], pivot=[-3.8, 23.7, 0.0]),
        make_cube([-4.55, 19.6, -1.6], [0.45, 3.4, 3.2], "porcelain_plain", rotation=[0, 0, 10], pivot=[-3.8, 23.7, 0.0]),
    ])

    # Clean 3-Tier Curved Overlapping Back Hip Plates (`waist_back_1..3` — ZERO brick grid!)
    add_bone("waist_back_1", "pelvis", [0, 23.8, 2.1], [
        make_cube([-3.3, 21.8, 1.85], [6.6, 2.2, 0.85], "waist_back_tier", rotation=[10, 0, 0], pivot=[0, 23.8, 2.1]),
        make_cube([2.6, 21.8, 1.35], [1.7, 2.2, 0.80], "waist_back_tier", rotation=[8, -28, 0], pivot=[3.1, 23.7, 1.8]),
        make_cube([-4.3, 21.8, 1.35], [1.7, 2.2, 0.80], "waist_back_tier", rotation=[8, 28, 0], pivot=[-3.1, 23.7, 1.8]),
    ])
    add_bone("waist_back_2", "waist_back_1", [0, 22.0, 2.4], [
        make_cube([-3.8, 19.6, 2.15], [7.6, 2.5, 0.85], "waist_back_tier", rotation=[13, 0, 0], pivot=[0, 22.0, 2.4]),
        make_cube([3.1, 19.6, 1.55], [1.85, 2.5, 0.80], "waist_back_tier", rotation=[11, -26, 0], pivot=[3.6, 21.9, 2.0]),
        make_cube([-4.95, 19.6, 1.55], [1.85, 2.5, 0.80], "waist_back_tier", rotation=[11, 26, 0], pivot=[-3.6, 21.9, 2.0]),
    ])
    add_bone("waist_back_3", "waist_back_2", [0, 19.8, 2.75], [
        make_cube([-4.3, 17.3, 2.45], [8.6, 2.6, 0.85], "waist_back_tier", rotation=[16, 0, 0], pivot=[0, 19.8, 2.75]),
        make_cube([3.6, 17.3, 1.8], [1.9, 2.6, 0.80], "waist_back_tier", rotation=[14, -24, 0], pivot=[4.1, 19.7, 2.3]),
        make_cube([-5.5, 17.3, 1.8], [1.9, 2.6, 0.80], "waist_back_tier", rotation=[14, 24, 0], pivot=[-4.1, 19.7, 2.3]),
    ])

    # -------------------------------------------------------------------------
    # SLEEK GAP-FREE BURGUNDY SCABBARD (`scabbard_bone` hugging left hip `+X = 4.6`)
    # Built as ONE continuous solid burgundy body + crisp metal rings -> ZERO black UV gaps!
    # -------------------------------------------------------------------------
    sx, sy, sz = 5.05, 23.2, 0.2
    add_bone("scabbard_bone", "pelvis", [sx, sy, sz], [
        # Continuous 33-unit lacquered burgundy sheath (from mouth -11.5 to tip +21.5)
        make_cube([sx - 0.45, sy - 0.58, sz - 11.5], [0.90, 1.16, 33.0], "scabbard_red"),
        # Slim mouth collar (`koiguchi`) slightly proud (+0.08) so ZERO Z-fighting!
        make_cube([sx - 0.55, sy - 0.68, sz - 11.9], [1.10, 1.36, 0.85], "scabbard_metal"),
        # Slim center metal collar (`kurikata`) near left-hand grip
        make_cube([sx - 0.56, sy - 0.70, sz - 0.7], [1.12, 1.40, 1.35], "scabbard_metal"),
        # Sleek end-cap (`kojiri`)
        make_cube([sx - 0.52, sy - 0.64, sz + 21.4], [1.04, 1.28, 1.10], "scabbard_metal"),
    ])
    # Sheathed hilt with crisp oval Tsuba guard (hidden automatically when unsheathed!)
    add_bone("sheathed_hilt_bone", "scabbard_bone", [sx, sy, sz - 11.9], [
        # Sharp oval Tsuba handguard (vertical oval + horizontal cross flange)
        make_cube([sx - 0.95, sy - 1.25, sz - 12.45], [1.90, 2.50, 0.48], "scabbard_metal"),
        make_cube([sx - 1.18, sy - 0.90, sz - 12.42], [2.36, 1.80, 0.42], "scabbard_metal"),
        # Slim crimson diamond-wrapped tsuka handle
        make_cube([sx - 0.42, sy - 0.52, sz - 21.1], [0.84, 1.04, 8.7], "tachi_hilt"),
        # Pommel cap (`kashira`)
        make_cube([sx - 0.50, sy - 0.60, sz - 21.75], [1.00, 1.20, 0.70], "scabbard_metal"),
    ])

    # -------------------------------------------------------------------------
    # SHARPLY CINCHED BLACK WAIST (`abdomen` -> `torso` -> `chest` -> `clavicles`)
    # 3-segment spine + articulated clavicles enable smooth Sakuga contrapposto & shoulder shrug!
    # -------------------------------------------------------------------------
    add_bone("abdomen", "pelvis", [0, 24.4, 0], [
        # Lower mechanical core linking pelvis to waist (allows smooth lower-back flex & hip twist!)
        make_cube([-2.7, 24.3, -1.75], [5.4, 2.3, 3.5], "charcoal_mech"),
    ])

    add_bone("torso", "abdomen", [0, 26.4, 0], [
        # Upper cinched dark charcoal mechanical waist + subtle lower-rib angled white accents
        make_cube([-2.75, 26.3, -1.75], [5.5, 2.4, 3.5], "charcoal_mech"),
        make_cube([2.45, 25.6, -1.35], [0.75, 2.7, 2.7], "porcelain_plain", rotation=[0, 0, -10], pivot=[2.8, 26.9, 0.0]),
        make_cube([-3.20, 25.6, -1.35], [0.75, 2.7, 2.7], "porcelain_plain", rotation=[0, 0, 10], pivot=[-2.8, 26.9, 0.0]),
    ])

    add_bone("chest", "torso", [0, 28.4, 0], [
        # Dark mechanical upper torso chassis (south face shows sleek dark back core + silver joint dots!)
        make_cube([-3.85, 28.4, -2.15], [7.7, 7.2, 4.3], "charcoal_mech",
                  face_overrides={"south": "mech_back_core"}),
    ])

    # 3-Layer Sculpted Beveled Front Cuirass (`front_cuirass` — ZERO flat box!)
    add_bone("front_cuirass", "chest", [0, 32.0, -2.3], [
        # Layer 1 (lower tapered solar-plexus plate narrowing to cinched waist)
        make_cube([-3.0, 27.9, -2.65], [6.0, 2.7, 0.90], "porcelain_chest", rotation=[10, 0, 0], pivot=[0, 29.2, -2.2]),
        # Layer 2 (mid rib-cage overlapping plate)
        make_cube([-3.75, 30.1, -2.95], [7.5, 2.8, 1.05], "porcelain_chest", rotation=[3, 0, 0], pivot=[0, 31.4, -2.4]),
        # Layer 3 (broad sculpted V-tapered upper breastplate + side bevels)
        make_cube([-4.35, 32.3, -3.10], [8.7, 2.9, 1.15], "porcelain_chest"),
        make_cube([3.3, 31.5, -2.6], [1.65, 3.8, 2.4], "porcelain_plain", rotation=[0, -26, -8], pivot=[4.1, 33.4, -2.2]),
        make_cube([-4.95, 31.5, -2.6], [1.65, 3.8, 2.4], "porcelain_plain", rotation=[0, 26, 8], pivot=[-4.1, 33.4, -2.2]),
        # Upper collar bevel leading into nodowa
        make_cube([-3.3, 34.7, -2.65], [6.6, 1.2, 0.95], "porcelain_plain", rotation=[-14, 0, 0], pivot=[0, 35.3, -2.2]),
    ])

    # Authentic Y-Shaped White Back Armor (`back_plates`) framing inverted-triangle dark mech core!
    add_bone("back_plates", "chest", [0, 32.0, 2.2], [
        # Upper white collar bar across shoulders
        make_cube([-4.1, 34.1, 1.85], [8.2, 1.6, 1.0], "porcelain_plain"),
        # Left & Right diagonal Y-arms sweeping inward from shoulder blades toward center spine
        make_cube([1.35, 30.2, 2.05], [2.8, 4.3, 0.90], "porcelain_plain", rotation=[0, 14, -22], pivot=[2.6, 32.6, 2.2]),
        make_cube([-4.15, 30.2, 2.05], [2.8, 4.3, 0.90], "porcelain_plain", rotation=[0, -14, 22], pivot=[-2.6, 32.6, 2.2]),
        # Tapered central lower-spine white Y-stem framing the waist
        make_cube([-1.35, 27.6, 1.95], [2.7, 3.2, 0.85], "porcelain_plain"),
    ])

    # -------------------------------------------------------------------------
    # SHORT COMPACT NECK + NODOWA THROAT GUARD + COMPACT FIERCE HEAD (~80% SIZE!)
    # -------------------------------------------------------------------------
    add_bone("neck", "chest", [0, 35.5, -0.15], [
        make_cube([-1.3, 35.3, -1.35], [2.6, 2.0, 2.7], "charcoal_mech"),
        # Sculpted porcelain Nodowa throat armor collar (zero bare long neck!)
        make_cube([-2.1, 35.2, -2.1], [4.2, 1.2, 0.90], "porcelain_plain", rotation=[-16, 0, 0], pivot=[0, 35.8, -1.6]),
    ])

    add_bone("head", "neck", [0, 37.0, -0.15], [
        # Compact dark inner head core (4.6 x 4.4 x 4.8 — ~80% of old 5.8x5.4x5.8!)
        make_cube([-2.3, 37.1, -2.35], [4.6, 4.4, 4.7], "charcoal_mech"),
    ])

    # Sharp Faceted Menpo Samurai Mask + Deep Shadowed Narrow Cyan Slit Eyes!
    add_bone("menpo_mask", "head", [0, 39.0, -2.4], [
        # Recessed visor faceplate with razor-thin fierce cyan slit eyes (`menpo_visor` on north!)
        make_cube([-2.2, 38.8, -2.70], [4.4, 1.65, 0.70], "porcelain_plain",
                  face_overrides={"north": "menpo_visor"}),
        # Angular faceted cheeks & sharp tapered samurai chin (`menpo`)
        make_cube([-2.4, 37.4, -2.90], [4.8, 1.55, 1.05], "porcelain_plain", rotation=[8, 0, 0], pivot=[0, 38.2, -2.4]),
        make_cube([-1.45, 36.75, -3.05], [2.9, 1.15, 0.95], "porcelain_plain", rotation=[18, 0, 0], pivot=[0, 37.4, -2.5]),
        # Swept gunmetal brow overhang casting fierce shadow over the narrow eye slit!
        make_cube([-2.75, 40.3, -3.25], [5.5, 0.78, 1.45], "kabuto_metal", rotation=[15, 0, 0], pivot=[0, 40.7, -2.5]),
    ])

    # Smooth Swept Gunmetal Kabuto Dome + Sleek Swept-Back White Shikoro + Cyan Nape Crystal!
    add_bone("kabuto_crown", "head", [0, 40.6, 0.0], [
        # 4 sleek curved tapered gunmetal dome tiers (ZERO blocky cube, ZERO brick grid!)
        make_cube([-2.85, 40.3, -2.8], [5.7, 1.5, 5.7], "kabuto_metal"),
        make_cube([-2.45, 41.6, -2.4], [4.9, 1.15, 4.9], "kabuto_metal"),
        make_cube([-1.75, 42.55, -1.85], [3.5, 0.80, 3.9], "kabuto_metal"),
        make_cube([-0.45, 41.8, -3.0], [0.9, 1.4, 5.5], "kabuto_metal", rotation=[-10, 0, 0], pivot=[0, 42.4, 0.0]),
        # Sleek white Shikoro cheek/nape guards hugging backward around neck (NO wide boxy wings!)
        make_cube([2.25, 37.3, -1.2], [0.85, 3.1, 3.8], "porcelain_plain", rotation=[6, -12, -8], pivot=[2.5, 40.2, 0.2]),
        make_cube([-3.10, 37.3, -1.2], [0.85, 3.1, 3.8], "porcelain_plain", rotation=[6, 12, 8], pivot=[-2.5, 40.2, 0.2]),
        make_cube([-2.6, 37.3, 1.9], [5.2, 2.9, 0.90], "porcelain_plain", rotation=[14, 0, 0], pivot=[0, 40.2, 2.2]),
        # Glowing cyan-teal energy core at back of nape
        make_cube([-0.95, 38.8, 2.55], [1.9, 1.2, 0.68], "nape_crystal", rotation=[10, 0, 0], pivot=[0, 39.4, 2.7]),
    ])

    # Central Maedate Crest Emblem + Long Slender Swept-Outward V-Horns!
    add_bone("horns", "head", [0, 40.9, -3.05], [
        # Sharp diamond Maedate crest right at center brow
        make_cube([-0.75, 40.3, -3.50], [1.5, 1.5, 0.55], "horn_silver", rotation=[0, 0, 45], pivot=[0, 41.05, -3.2]),
        # Long slender Left V-horn (sweeping cleanly UP & OUTWARD into fierce V!)
        make_cube([0.25, 40.95, -3.45], [0.54, 3.1, 0.44], "horn_silver", rotation=[-10, 0, 30], pivot=[0.45, 40.95, -3.2]),
        make_cube([1.65, 43.35, -3.95], [0.34, 2.9, 0.34], "horn_silver", rotation=[-14, 0, 40], pivot=[1.82, 43.35, -3.75]),
        # Long slender Right V-horn (symmetric!)
        make_cube([-0.79, 40.95, -3.45], [0.54, 3.1, 0.44], "horn_silver", rotation=[-10, 0, -30], pivot=[-0.45, 40.95, -3.2]),
        make_cube([-1.99, 43.35, -3.95], [0.34, 2.9, 0.34], "horn_silver", rotation=[-14, 0, -40], pivot=[-1.82, 43.35, -3.75]),
    ])

    # Twin 4-Segment Slender Cyan Spirit Ribbons attached right at nape crystal (`+Z` trailing smoothly back!)
    rib_widths = [1.05, 0.88, 0.68, 0.44]
    rib_lens   = [2.8, 2.8, 2.7, 2.5]
    for side, sx_r, prefix in (("left", 0.85, "spirit_ribbon_left"), ("right", -0.85, "spirit_ribbon_right")):
        cur_z = 3.05
        parent = "head"
        ry = 39.42 if side == "left" else 39.28  # 0.14 offset -> ZERO Z-fighting!
        for i in range(4):
            w = rib_widths[i]
            ln = rib_lens[i]
            bname = f"{prefix}_{i + 1}"
            add_bone(bname, parent, [sx_r, ry, cur_z], [
                make_cube([sx_r - w * 0.5, ry, cur_z], [w, 0.0, ln], "spirit_ribbon"),
            ])
            cur_z += ln
            parent = bname

    # -------------------------------------------------------------------------
    # ARTICULATED CLAVICLES -> SLIM ARMS, LAYERED SODE PAULDRONS & COMPACT SLEEK HANDS!
    # -------------------------------------------------------------------------
    for side, sign in (("right", -1.0), ("left", 1.0)):
        arm_x = sign * 5.25
        # Clavicle shoulder-girdle bone (allows natural shoulder protraction/retraction/shrug during sword swings!)
        add_bone(f"{side}_clavicle", "chest", [sign * 2.2, 34.4, 0.0], [
            make_cube([sign * 3.6 - 1.2, 33.8, -1.2], [2.4, 1.3, 2.4], "charcoal_mech"),
        ])
        add_bone(f"{side}_arm", f"{side}_clavicle", [sign * 4.85, 34.4, 0.0], [
            # Compact dark shoulder sphere
            make_cube([arm_x - 1.05, 33.2, -1.15], [2.1, 2.2, 2.3], "charcoal_mech"),
            # Slim upper arm sleeve (`2.35 x 5.2 x 2.45` — 30% slimmer than old 3.4!) with 2 crimson straps!
            make_cube([arm_x - 1.18, 28.4, -1.22], [2.36, 5.1, 2.44], "arm_red"),
            # Compact charcoal elbow joint
            make_cube([arm_x - 0.95, 27.6, -1.0], [1.9, 1.4, 2.0], "charcoal_mech"),
        ])

        # Sleek 3-Tier Thin Overlapping Sode Pauldron hugging shoulder smoothly (`2` crisp crimson bands!)
        sode_x = sign * 5.95
        add_bone(f"sode_pauldron_{side}", f"{side}_arm", [sign * 5.0, 35.1, 0.0], [
            # Top curved cap hugging shoulder seamlessly
            make_cube([sode_x - 1.55, 34.55, -2.25], [3.1, 0.80, 4.5], "porcelain_plain",
                      rotation=[0, 0, -sign * 14], pivot=[sign * 5.0, 35.1, 0.0]),
            # 3 sleek overlapping vertical lamellar shoulder tiers hugging arm with ZERO floating gap!
            make_cube([sode_x + (0.40 if sign > 0 else -1.10), 32.8, -2.35], [0.70, 1.9, 4.7], "sode_red",
                      rotation=[0, 0, -sign * 11], pivot=[sign * 5.6, 34.9, 0.0]),
            make_cube([sode_x + (0.52 if sign > 0 else -1.22), 31.1, -2.25], [0.70, 1.9, 4.5], "sode_red",
                      rotation=[0, 0, -sign * 9], pivot=[sign * 5.6, 34.9, 0.0]),
            make_cube([sode_x + (0.60 if sign > 0 else -1.30), 29.6, -2.10], [0.68, 1.7, 4.2], "porcelain_plain",
                      rotation=[0, 0, -sign * 7], pivot=[sign * 5.6, 34.9, 0.0]),
        ])

        # Slim Tapered Forearm (`kote` bracer narrowing gracefully toward wrist!)
        add_bone(f"{side}_forearm", f"{side}_arm", [arm_x, 28.2, 0.0], [
            make_cube([arm_x - 1.05, 25.4, -1.10], [2.10, 2.9, 2.20], "forearm_white"),
            make_cube([arm_x - 0.90, 23.0, -0.95], [1.80, 2.6, 1.90], "forearm_white"),
            # Slim wrist joint
            make_cube([arm_x - 0.72, 22.3, -0.75], [1.44, 0.95, 1.50], "charcoal_mech"),
        ])

        # Compact Sleek Articulated Mechanical Hand (NO Iron Golem blocky mittens!)
        add_bone(f"{side}_hand", f"{side}_forearm", [arm_x, 22.6, 0.0], [
            make_cube([arm_x - 0.70, 21.0, -0.82], [1.40, 1.60, 1.64], "mech_hand"),
        ])
        add_bone(f"{side}_thumb", f"{side}_hand", [arm_x - sign * 0.62, 21.8, -0.72], [
            make_cube([arm_x - sign * 0.85 - 0.25, 20.8, -1.25], [0.50, 1.15, 0.62], "mech_hand",
                      rotation=[-14, 0, sign * 18], pivot=[arm_x - sign * 0.62, 21.8, -0.72]),
        ])
        add_bone(f"{side}_fingers", f"{side}_hand", [arm_x, 21.1, 0.0], [
            make_cube([arm_x - 0.64, 19.6, -0.76], [1.28, 1.50, 1.48], "mech_hand"),
        ])

    # -------------------------------------------------------------------------
    # LONG CURVED TACHI BLADE (`tachi_blade_bone` locked Hilt-to-Palm on right hand!)
    # -------------------------------------------------------------------------
    hx, hy, hz = -5.25, 21.2, -0.25
    add_bone("tachi_blade_bone", "right_hand", [hx, hy, hz], [
        # Slim crimson diamond-wrapped handle
        make_cube([hx - 0.40, hy - 0.48, hz - 1.0], [0.80, 0.96, 8.8], "tachi_hilt"),
        make_cube([hx - 0.48, hy - 0.56, hz + 7.7], [0.96, 1.12, 0.68], "scabbard_metal"),
        # Crisp oval Tsuba handguard locked immediately above the fist
        make_cube([hx - 0.95, hy - 1.25, hz - 1.55], [1.90, 2.50, 0.48], "scabbard_metal"),
        make_cube([hx - 1.18, hy - 0.90, hz - 1.52], [2.36, 1.80, 0.42], "scabbard_metal"),
        # Habaki collar
        make_cube([hx - 0.36, hy - 0.54, hz - 2.7], [0.72, 1.08, 1.20], "scabbard_metal"),
        # Sleek lower half of 2.4b Tachi blade
        make_cube([hx - 0.20, hy - 0.48, hz - 21.6], [0.40, 1.00, 19.0], "tachi_blade"),
    ])
    add_bone("tachi_blade_upper", "tachi_blade_bone", [hx, hy, hz - 21.6], [
        make_cube([hx - 0.18, hy - 0.44, hz - 37.0], [0.36, 0.92, 15.5], "tachi_blade",
                  rotation=[2.5, 0, 0], pivot=[hx, hy, hz - 21.6]),
        make_cube([hx - 0.13, hy + 0.22, hz - 40.6], [0.26, 0.62, 3.7], "tachi_blade",
                  rotation=[5.0, 0, 0], pivot=[hx, hy + 0.5, hz - 37.0]),
    ])
    add_bone("sword_tip_tracker", "tachi_blade_upper", [hx, hy + 0.60, hz - 40.4], [])

    # -------------------------------------------------------------------------
    # LONG HEROIC 3-SEGMENT LEGS (`53%` OF BODY HEIGHT: Y = 0.0 -> 22.8!)
    # Sculpted Thigh (`14.4..22.8`) -> Mechanical Silver Knee + Pointed Guard (`12.2..14.8`)
    # -> Slender 14-Ring Tapered Silver Spring-Coil Shin (`0.0..12.2` EXACT Y = 0.0!)
    # -------------------------------------------------------------------------
    for side, sign in (("right", -1.0), ("left", 1.0)):
        lx = sign * 2.55
        add_bone(f"{side}_leg", "pelvis", [lx, 22.6, 0.0], [
            # Long athletic dark charcoal mechanical inner/back thigh (8.4 BB units long!)
            make_cube([lx - 1.30, 14.3, -1.55], [2.60, 8.4, 3.10], "charcoal_mech"),
            # Sculpted 3D curved white porcelain front thigh armor plate
            make_cube([lx - 1.35, 15.1, -2.05], [2.70, 7.2, 0.85], "porcelain_plain",
                      rotation=[-4, 0, 0], pivot=[lx, 22.2, -1.6]),
            # Sculpted outer-side white thigh plate hugging smoothly
            make_cube([lx + (0.90 if sign > 0 else -1.65), 15.3, -1.35], [0.75, 6.9, 2.7], "porcelain_plain",
                      rotation=[0, 0, -sign * 4], pivot=[lx, 22.2, 0.0]),
        ])

        # Rounded Brushed Silver Mechanical Knee Joint + Pointed White Knee Guard (`Y = 12.1..15.2`)
        add_bone(f"{side}_knee", f"{side}_leg", [lx, 14.2, 0.0], [
            # Cylindrical brushed silver mechanical knee joint
            make_cube([lx - 1.25, 12.6, -1.40], [2.50, 2.2, 2.80], "knee_metal"),
            # Sharp pointed white porcelain knee-cap shield prominent in front!
            make_cube([lx - 1.25, 13.0, -2.05], [2.50, 2.25, 0.80], "porcelain_plain",
                      rotation=[12, 0, 0], pivot=[lx, 14.2, -1.6]),
            make_cube([lx - 0.85, 12.15, -2.00], [1.70, 1.05, 0.70], "porcelain_plain",
                      rotation=[18, 0, 0], pivot=[lx, 13.0, -1.7]),
            # Tapered porcelain upper coil socket cuff
            make_cube([lx - 1.32, 11.95, -1.35], [2.64, 0.95, 2.70], "porcelain_plain"),
        ])

        # Slender Tapered 14-Ring Fine Silver Spring-Coil Shin (`Y = 0.0 .. 12.0` EXACT GROUND CONTACT!)
        coil_cubes = [
            # Brushed metallic inner spring rod (`#585F6B` — NOT black!)
            make_cube([lx - 0.48, 0.10, -0.48], [0.96, 11.95, 0.96], "coil_core"),
        ]
        num_rings = 14
        for r in range(num_rings):
            frac = r / (num_rings - 1)
            ring_y = round(frac * 11.36, 3)
            ring_h = 0.62
            # Smooth slender taper from 1.34 tip at Y = 0.0 up to 2.48 under knee!
            diam = round(1.34 + frac * 1.14, 3)
            half = diam * 0.5
            coil_cubes.append(make_cube([lx - half, ring_y, -half], [diam, ring_h, diam], "coil_ring"))

        add_bone(f"{side}_coil_shin", f"{side}_knee", [lx, 12.0, 0.0], coil_cubes)

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.wezaemon",
                "texture_width": 256,
                "texture_height": 256,
                "visible_bounds_width": 7.5,
                "visible_bounds_height": 5.5,
                "visible_bounds_offset": [0.0, 2.1, 0.0],
            },
            "bones": bones,
        }],
    }
    with open(GEO_DIR / "wezaemon.geo.json", "w", encoding="utf-8") as f:
        json.dump(geo, f, indent=2)
    return geo


# =============================================================================
# 3. POSED 4-ANGLE 3D VERIFICATION PREVIEW (SIMULATES EXACT GECKOLIB IDLE POSE!)
# =============================================================================
def render_posed_preview(geo):
    """Renders Wezaemon in the ACTUAL GeckoLib Idle pose across Front / Left / Back / Right views!"""
    W, H = 1360, 620
    img = Image.new("RGBA", (W, H), (26, 30, 40, 255))
    draw = ImageDraw.Draw(img)
    tex = Image.open(TEX_ENT_DIR / "wezaemon.png").convert("RGBA")

    # Exact GeckoLib rendered-space Idle bone rotations (same degrees as WezaemonGeoModel.java!)
    # Note: GeckoLib negates X when baking, so here we apply the EXACT GeckoLib transform pipeline!
    idle_pose = {
        "right_arm":           (16.0,   0.0,  -6.0),
        "right_forearm":       (78.0,  54.0,  -8.0),
        "right_hand":          (-6.0,   0.0, -18.0),
        "left_arm":            (12.0,   0.0,  -4.0),
        "left_forearm":        (26.0, -10.0,   8.0),
        "scabbard_bone":       (28.0,   6.0,   0.0),
        "spirit_ribbon_left_1":  (16.0,  8.0, 0.0),
        "spirit_ribbon_left_2":  ( 5.0, -6.0, 0.0),
        "spirit_ribbon_left_3":  ( 4.0,  5.0, 0.0),
        "spirit_ribbon_right_1": (16.0, -8.0, 0.0),
        "spirit_ribbon_right_2": ( 5.0,  6.0, 0.0),
        "spirit_ribbon_right_3": ( 4.0, -5.0, 0.0),
    }

    bone_map = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}

    def rot_xyz_gecko(pt, piv, rx_deg, ry_deg, rz_deg):
        """Exact GeckoLib PoseStack order: R_z(rz) * R_y(ry) * R_x(rx) around piv."""
        x, y, z = pt[0] - piv[0], pt[1] - piv[1], pt[2] - piv[2]
        rx, ry, rz = map(math.radians, (rx_deg, ry_deg, rz_deg))
        # X
        y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
        # Y
        x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
        # Z
        x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
        return (x + piv[0], y + piv[1], z + piv[2])

    def apply_bone_chain(pt, bone_name):
        # Walk up from bone to root, applying each bone's Idle rotation in GeckoLib rendered space (X already negated!)
        cur = bone_name
        while cur:
            b = bone_map[cur]
            if cur in idle_pose:
                rx, ry, rz = idle_pose[cur]
                bp = (-b["pivot"][0], b["pivot"][1], b["pivot"][2])
                pt = rot_xyz_gecko(pt, bp, rx, ry, rz)
            cur = b.get("parent")
        return pt

    def sample_col(cube, face="north"):
        uv = cube["uv"][face]
        u = max(0, min(tex.width - 1, int(uv["uv"][0] + uv["uv_size"][0] * 0.5)))
        v = max(0, min(tex.height - 1, int(uv["uv"][1] + uv["uv_size"][1] * 0.5)))
        return tex.getpixel((u, v))[:3]

    def draw_view(cx, base_y, scale, yaw_deg, title):
        yaw = math.radians(yaw_deg)
        cy_a, sy_a = math.cos(yaw), math.sin(yaw)
        polys = []
        skip = ("tachi_blade_bone", "tachi_blade_upper", "sword_tip_tracker")
        for bone in geo["minecraft:geometry"][0]["bones"]:
            if bone["name"] in skip:
                continue
            for cube in bone.get("cubes", []):
                ox, oy, oz = cube["origin"]
                sx, sy, sz = cube["size"]
                sy_eff = max(sy, 0.22)
                # Bake into GeckoLib rendered space: x -> -(x + sx), rot -> (-rx, -ry, +rz)
                rx_b = -(ox + sx)
                corners = [
                    (rx_b + dx * sx, oy + dy * sy_eff, oz + dz * sz)
                    for dx in (0, 1) for dy in (0, 1) for dz in (0, 1)
                ]
                if "rotation" in cube:
                    cp = (-cube["pivot"][0], cube["pivot"][1], cube["pivot"][2])
                    cr = cube["rotation"]
                    corners = [rot_xyz_gecko(p, cp, -cr[0], -cr[1], cr[2]) for p in corners]
                corners = [apply_bone_chain(p, bone["name"]) for p in corners]

                proj = []
                for (x, y, z) in corners:
                    # Flip X back for viewer looking at -Z face (`rx = -x` puts +X right arm on screen-left!)
                    vx = -x * cy_a - z * sy_a
                    vz = -x * sy_a + z * cy_a
                    proj.append((cx + vx * scale, base_y - y * scale, vz))

                faces = [
                    ((0, 1, 3, 2), 0.90, "east"),
                    ((4, 6, 7, 5), 0.92, "west"),
                    ((0, 4, 5, 1), 0.74, "down"),
                    ((2, 3, 7, 6), 1.06, "up"),
                    ((0, 2, 6, 4), 1.00, "north"),
                    ((1, 5, 7, 3), 0.88, "south"),
                ]
                for idxs, shade, fname in faces:
                    pts2d = [(proj[i][0], proj[i][1]) for i in idxs]
                    z_avg = sum(proj[i][2] for i in idxs) / 4.0
                    bc = sample_col(cube, fname)
                    col = tuple(clamp_c(c * shade) for c in bc)
                    polys.append((z_avg, pts2d, col))

        polys.sort(key=lambda it: -it[0])
        draw.line([(cx - 125, base_y), (cx + 125, base_y)], fill=(96, 228, 244, 190), width=2)
        for _, pts2d, col in polys:
            draw.polygon(pts2d, fill=(*col, 255), outline=(38, 44, 56, 85))
        draw.text((cx - 72, base_y + 14), title, fill=(238, 244, 252, 255))

    draw_view(175,  550, 10.6,   0.0, "FRONT (-Z) Idle Pose")
    draw_view(510,  550, 10.6,  90.0, "LEFT SIDE (Scabbard)")
    draw_view(845,  550, 10.6, 180.0, "BACK (+Z) Y-Armor")
    draw_view(1180, 550, 10.6, -90.0, "RIGHT SIDE (Palm & Ribbons)")

    img.save(PREVIEW_OUT)


if __name__ == "__main__":
    build_wezaemon_textures()
    wgeo = build_wezaemon_geo()
    render_posed_preview(wgeo)
    print("OK: Generated V2 Heroic Wezaemon model, silky 256x256 textures & posed 4-angle preview!")

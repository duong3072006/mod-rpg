"""
Generates all 24 validated Blockbench / GeckoLib 4.8.3 animations for Boss Spirit Hydra (4 Heads)
into src/main/resources/assets/abyssalrpg/animations/entity/spirit_hydra.animation.json.

Strict adherence to spirit_hydra.geo.json (87 bones):
- Phase offset (0.15s - 0.25s) across all 4 necks (neck_1..4) so they weave independently like 4 serpents.
- Negative pitch compensation on head_1..4 so snouts aim at player chest/eye level (never dip into grass).
- 100% 1:1 animation lengths with HydraBossEntity tick durations (20 ticks = 1.00s).
"""

import json
import math
from pathlib import Path

ROOT = Path(r"c:\Users\Admin\Desktop\mod\mod-rpg")
GEO_PATH = ROOT / "src/main/resources/assets/abyssalrpg/geo/entity/spirit_hydra.geo.json"
OUT_PATH = ROOT / "src/main/resources/assets/abyssalrpg/animations/entity/spirit_hydra.animation.json"

NECK_IDS = [1, 2, 3, 4]  # 1=outer_l, 2=inner_l, 3=inner_r, 4=outer_r
PHASE_OFFSETS = {1: 0.00, 2: 0.20, 3: 0.42, 4: 0.62}  # 0.20-0.22s staggered offsets
TAIL_SEGS = [f"tail_{i}" for i in range(1, 10)]


def r3(x):
    return round(float(x), 3)


def vec(x, y, z):
    return [r3(x), r3(y), r3(z)]


def k(t):
    return f"{t:.2f}"


def add_rot(bones, name, t, rx, ry, rz):
    bones.setdefault(name, {}).setdefault("rotation", {})[k(t)] = vec(rx, ry, rz)


def add_pos(bones, name, t, px, py, pz):
    bones.setdefault(name, {}).setdefault("position", {})[k(t)] = vec(px, py, pz)


def sample_times(length, step=0.10):
    n = int(round(length / step))
    return [round(i * step, 2) for i in range(n + 1)]


def set_neck_pose(bones, idx, t, base_pitch, base_yaw, base_roll,
                  s_curve_pitch=0.0, head_pitch_comp=-10.0, head_yaw=0.0,
                  jaw_open=0.0, frill_flare=0.0):
    """Distribute bend cleanly across neck_i_seg_1..6 + head_i + jaw_i + frill_i_l/r.
    Bedrock sign convention (R_true = Rz(-rz) @ Ry(+ry) @ Rx(-rx)):
      - NEGATIVE pitch (-X) raises neck/head UPWARD (+Y)
      - POSITIVE pitch (+X) dips neck/head DOWNWARD (-Y)
    """
    seg_weights_p = [0.24, 0.22, 0.20, 0.15, 0.11, 0.08]
    seg_weights_y = [0.24, 0.22, 0.20, 0.16, 0.11, 0.07]
    # Negative on base segments lifts neck root up; positive on upper segments arches forward horizontally
    s_curve = [-0.45, -0.35, -0.10, +0.20, +0.35, +0.35]
    for s in range(6):
        sp = base_pitch * seg_weights_p[s] + s_curve_pitch * s_curve[s]
        sy = base_yaw * seg_weights_y[s]
        sr = base_roll * (0.25 if s < 3 else 0.12)
        add_rot(bones, f"neck_{idx}_seg_{s+1}", t, sp, sy, sr)
    # Pitch compensation keeps snout horizontal/slightly raised (never dipping into grass)
    add_rot(bones, f"head_{idx}", t, head_pitch_comp, head_yaw, -base_roll * 0.15)
    add_rot(bones, f"jaw_{idx}", t, jaw_open, 0.0, 0.0)
    if frill_flare != 0.0:
        add_rot(bones, f"frill_{idx}_l", t, 0.0, -frill_flare, 0.0)
        add_rot(bones, f"frill_{idx}_r", t, 0.0, +frill_flare, 0.0)


def set_tail_wave(bones, t, length, yaw_amp=12.0, pitch_amp=5.0, delay_per_seg=0.12,
                  base_pitch=0.0, base_yaw=0.0):
    for i, name in enumerate(TAIL_SEGS):
        phase = (t - i * delay_per_seg) * (2.0 * math.pi / length)
        amp_scale = 0.55 + 0.08 * i
        py = base_yaw * (0.14 if i < 6 else 0.08) + math.sin(phase) * yaw_amp * amp_scale
        px = base_pitch * (0.14 if i < 6 else 0.08) + math.cos(phase) * pitch_amp * (0.6 + 0.06 * i)
        add_rot(bones, name, t, px, py, math.sin(phase) * 3.0)


def set_legs_planted(bones, t, body_drop=0.0):
    """Bend knee/shin/ankle proportionally to body_drop so all 4 feet stay glued to grass Y=0."""
    knee = body_drop * 1.4
    for side, sgn in [("fl", 1), ("fr", -1)]:
        add_rot(bones, f"leg_{side}_shoulder", t, knee * 0.25, 0.0, sgn * knee * 0.12)
        add_rot(bones, f"leg_{side}", t, -knee * 0.45, 0.0, 0.0)
        add_rot(bones, f"leg_{side}_shin", t, knee * 0.55, 0.0, 0.0)
        add_rot(bones, f"leg_{side}_foot", t, -knee * 0.35, 0.0, 0.0)
    for side, sgn in [("bl", 1), ("br", -1)]:
        add_rot(bones, f"leg_{side}", t, -knee * 0.35, 0.0, sgn * knee * 0.10)
        add_rot(bones, f"leg_{side}_shin", t, knee * 0.50, 0.0, 0.0)
        add_rot(bones, f"leg_{side}_ankle", t, -knee * 0.30, 0.0, 0.0)
        add_rot(bones, f"leg_{side}_foot", t, knee * 0.15, 0.0, 0.0)


def set_grounded_stride_legs(bones, t, w, stride_amp=1.0):
    """Physically grounded diagonal reptile gait (FL+BR vs FR+BL).
    Accounts for real Z-bent limb pivots in spirit_hydra.geo.json so stance claws stay flush at Y=0.0b
    and swing claws clear grass smoothly by +0.35..0.60b (NEVER floating, NEVER sinking underground!).
    """
    for name, phase in [("fl", w), ("fr", w + math.pi)]:
        ps = math.sin(phase)              # +1 = forward reach, -1 = backward push
        lift = max(0.0, math.cos(phase))  # >0 only while swinging forward
        sh_rx = (-6.0 * ps - 4.0 * lift) * stride_amp
        up_rx = (-5.5 * ps - 6.0 * lift) * stride_amp
        shin_rx = (8.5 * ps + 13.0 * lift) * stride_amp
        foot_rx = (3.0 * ps - 3.0 * lift) * stride_amp
        add_rot(bones, f"leg_{name}_shoulder", t, sh_rx, 0.0, 0.0)
        add_rot(bones, f"leg_{name}", t, up_rx, 0.0, 0.0)
        add_rot(bones, f"leg_{name}_shin", t, shin_rx, 0.0, 0.0)
        add_rot(bones, f"leg_{name}_foot", t, foot_rx, 0.0, 0.0)

    for name, phase in [("bl", w + math.pi), ("br", w)]:
        ps = math.sin(phase)
        lift = max(0.0, math.cos(phase))
        # Back thigh pivots forward to knee (dZ=-9.2) then back to ankle (dZ=+10.8):
        # keep thigh/shin asymmetric so stance push-back never dips underground!
        up_rx = (-3.6 * ps - 5.5 * lift - 2.2) * stride_amp
        shin_rx = (4.8 * ps + 11.0 * lift + 3.2) * stride_amp
        ankle_rx = (-1.0 * ps - 6.0 * lift - 1.2) * stride_amp
        foot_rx = (-0.4 * ps + 1.0 * lift) * stride_amp
        add_rot(bones, f"leg_{name}", t, up_rx, 0.0, 0.0)
        add_rot(bones, f"leg_{name}_shin", t, shin_rx, 0.0, 0.0)
        add_rot(bones, f"leg_{name}_ankle", t, ankle_rx, 0.0, 0.0)
        add_rot(bones, f"leg_{name}_foot", t, foot_rx, 0.0, 0.0)


# =============================================================================
# II. IDLE, SLEEP, WALK, SLITHER DASH, EMERGE, DEATH
# =============================================================================

def anim_combat_idle():
    """hydra_combat_idle — 3.00s (60t), loop, EaseInOutSine:
    - All 4 feet planted rock-solid at Y=0.0b on grass, subtle breathing on chest/body.
    - All 4 neck roots raised proudly (negative Bedrock pitch) so all 4 heads float >= 8-13 blocks high,
      snouts horizontal/parallel to ground, 0.20s phase offsets, tail sin wave 0.12s/seg.
    """
    L = 3.0
    bones = {}
    for t in sample_times(L, 0.15):
        w = 2.0 * math.pi * t / L
        s = math.sin(w)
        c = math.cos(w)
        # Keep body Y oscillation tight so all 4 claws remain firmly planted on grass!
        add_pos(bones, "body", t, 0.0, -0.15 + 0.22 * s, 0.0)
        add_rot(bones, "body", t, -0.5 + 0.4 * s, 0.0, 0.45 * c)
        add_rot(bones, "chest", t, -2.5 - 1.2 * s, 0.0, 0.0)
        set_legs_planted(bones, t, body_drop=0.25 * (1.0 - s))

        for idx in NECK_IDS:
            ph = w - PHASE_OFFSETS[idx] * (2.0 * math.pi / L)
            ws = math.sin(ph)
            wc = math.cos(ph)
            is_outer = idx in (1, 4)
            side_sgn = -1.0 if idx in (1, 2) else 1.0
            if is_outer:
                # Outer heads: lifted proud at chest/shoulder height (NEVER dipping!), fanned guarding flanks
                base_p = -8.0 + 3.5 * ws
                base_y = side_sgn * 6.0 + 8.0 * wc
                head_comp = +2.0 - 2.5 * ws
                frill = 6.0 + 4.0 * max(0.0, ws)
            else:
                # Inner heads: tall vertical sovereign stance, snouts leveled straight ahead
                base_p = -12.0 + 3.5 * ws
                base_y = side_sgn * 3.0 + 5.5 * wc
                head_comp = +3.0 - 2.0 * ws
                frill = 8.0 + 4.0 * max(0.0, ws)
            set_neck_pose(bones, idx, t, base_p, base_y, side_sgn * 3.5 * wc,
                          s_curve_pitch=10.0 + 3.0 * ws,
                          head_pitch_comp=head_comp,
                          head_yaw=-base_y * 0.25,
                          jaw_open=3.0 + 3.0 * max(0.0, ws),
                          frill_flare=frill)

        set_tail_wave(bones, t, L, yaw_amp=11.0, pitch_amp=4.5, delay_per_seg=0.12)
    return {"loop": True, "animation_length": L, "bones": bones}


def anim_sleep():
    """hydra_sleep — 4.50s (90t), loop:
    - Belly lowered to grass (Body Pos Y: -4.5), 4 legs folded outward to sides
    - 2 outer necks coiled close along flanks; 2 inner necks crossed resting chins on shoulders/back.
    """
    L = 4.5
    bones = {}
    for t in sample_times(L, 0.25):
        w = 2.0 * math.pi * t / L
        br = math.sin(w)
        add_pos(bones, "body", t, 0.0, -4.5 + 0.35 * br, 0.0)
        add_rot(bones, "body", t, 3.0 + 1.0 * br, 0.0, 0.0)
        add_rot(bones, "chest", t, 4.0 + 1.5 * br, 0.0, 0.0)

        # Fold 4 legs outward along ground
        for side, sgn in [("fl", 1), ("fr", -1)]:
            add_rot(bones, f"leg_{side}_shoulder", t, 12.0, sgn * 18.0, sgn * 36.0)
            add_rot(bones, f"leg_{side}", t, -34.0, 0.0, sgn * 18.0)
            add_rot(bones, f"leg_{side}_shin", t, 52.0, 0.0, 0.0)
            add_rot(bones, f"leg_{side}_foot", t, -18.0, 0.0, 0.0)
        for side, sgn in [("bl", 1), ("br", -1)]:
            add_rot(bones, f"leg_{side}", t, 28.0, sgn * -20.0, sgn * 34.0)
            add_rot(bones, f"leg_{side}_shin", t, -42.0, 0.0, 0.0)
            add_rot(bones, f"leg_{side}_ankle", t, 24.0, 0.0, 0.0)
            add_rot(bones, f"leg_{side}_foot", t, -10.0, 0.0, 0.0)

        # Outer necks (1, 4) coiled back along flanks
        set_neck_pose(bones, 1, t, base_pitch=46.0 + 2.0 * br, base_yaw=-58.0, base_roll=-14.0,
                      s_curve_pitch=-10.0, head_pitch_comp=-24.0, head_yaw=-18.0, jaw_open=-14.0, frill_flare=-8.0)
        set_neck_pose(bones, 4, t, base_pitch=46.0 + 2.0 * br, base_yaw=+58.0, base_roll=+14.0,
                      s_curve_pitch=-10.0, head_pitch_comp=-24.0, head_yaw=+18.0, jaw_open=-14.0, frill_flare=-8.0)
        # Inner necks (2, 3) crossed over each other resting chins on shoulders/back
        set_neck_pose(bones, 2, t, base_pitch=42.0 + 2.2 * br, base_yaw=+38.0, base_roll=+12.0,
                      s_curve_pitch=8.0, head_pitch_comp=-20.0, head_yaw=+10.0, jaw_open=-14.0, frill_flare=-8.0)
        set_neck_pose(bones, 3, t, base_pitch=50.0 + 2.2 * br, base_yaw=-38.0, base_roll=-12.0,
                      s_curve_pitch=10.0, head_pitch_comp=-22.0, head_yaw=-10.0, jaw_open=-14.0, frill_flare=-8.0)

        # Tail relaxed curled along grass
        for i, name in enumerate(TAIL_SEGS):
            add_rot(bones, name, t, 8.0 if i < 4 else -4.0, 14.0 + 2.0 * br, 0.0)
    return {"loop": True, "animation_length": L, "bones": bones}


def anim_walk():
    """hydra_walk — 1.80s (36t), loop:
    - Heavy grounded reptilian stride: stance claws ALWAYS stay firmly planted on grass (Y=0.0b),
      swing claws lift only ~0.4-0.65b — NEVER floating in midair or sinking underground!
    - Base neck segments raised UPWARD (negative Bedrock pitch) keeping ALL 4 heads floating
      8-13 blocks high with snouts parallel to grass, swaying smoothly side-to-side (Yaw) with steps!
    """
    L = 1.8
    bones = {}
    for t in sample_times(L, 0.15):
        w = 2.0 * math.pi * t / L
        s = math.sin(w)
        c = math.cos(w)
        # Body dips slightly at mid-stride to match shortened leg vertical reach -> planted feet stay at Y=0.0b!
        add_pos(bones, "body", t, 0.0, -0.10 - 0.14 * abs(s), 0.0)
        add_rot(bones, "body", t, -0.5 + 0.3 * abs(c), 3.0 * s, 1.4 * s)
        add_rot(bones, "torso", t, -0.6, -4.0 * s, 0.0)
        add_rot(bones, "chest", t, -2.2, 4.8 * s, -1.6 * s)
        add_rot(bones, "pelvis", t, 0.0, -4.2 * s, 1.4 * s)

        set_grounded_stride_legs(bones, t, w, stride_amp=1.0)

        # 4 necks raised high at base (negative pitch) + smooth horizontal Yaw sway synced with footsteps!
        for idx in NECK_IDS:
            is_left = idx in (1, 2)
            is_outer = idx in (1, 4)
            ph = w - PHASE_OFFSETS[idx] * (2.0 * math.pi / L)
            bal = s if is_left else -s
            ws = math.sin(ph)
            wc = math.cos(ph)
            base_p = (-14.0 if is_outer else -12.0) + 3.0 * ws
            base_y = (-4.0 if is_left else 4.0) + (9.0 * bal) + 4.5 * wc
            head_comp = (+6.0 if is_outer else +3.0) - 2.0 * ws
            set_neck_pose(bones, idx, t, base_p, base_y, 3.0 * bal,
                          s_curve_pitch=14.0,
                          head_pitch_comp=head_comp,
                          head_yaw=-base_y * 0.30,
                          jaw_open=4.0 + 3.0 * max(0.0, bal))

        set_tail_wave(bones, t, L, yaw_amp=15.0, pitch_amp=3.5, delay_per_seg=0.10)
    return {"loop": True, "animation_length": L, "bones": bones}


def anim_slither_dash():
    """hydra_slither_dash — 0.90s (18t), loop:
    - Fast, low-slung predatory quadrupedal charge (Komodo-dragon sprint) with S-wave spine/tail
      and ALL 4 FEET actively gripping the grass (ZERO tucked floating legs, ZERO buried legs!).
    - All 4 heads held proud & sleek at 8-12 blocks high with snouts parallel to grass!
    """
    L = 0.9
    bones = {}
    for t in sample_times(L, 0.10):
        w = 2.0 * math.pi * t / L
        s = math.sin(w)
        c = math.cos(w)
        add_pos(bones, "body", t, 0.65 * s, -0.15 - 0.18 * abs(s), 0.0)
        add_rot(bones, "body", t, -0.6, 5.5 * s, 1.6 * c)
        add_rot(bones, "torso", t, -0.8, -9.0 * s, 0.0)
        add_rot(bones, "chest_rear", t, -0.8, 8.5 * s, 0.0)
        add_rot(bones, "chest", t, -2.5, -6.5 * s, -1.8 * c)
        add_rot(bones, "pelvis", t, 0.0, 9.5 * s, 0.0)

        # Grounded rapid predatory stride — feet always plant firmly on the grass!
        set_grounded_stride_legs(bones, t, w, stride_amp=1.22)

        for idx in NECK_IDS:
            ph = w - PHASE_OFFSETS[idx] * (2.0 * math.pi / L)
            is_outer = idx in (1, 4)
            side_in = {1: +16.0, 2: +6.0, 3: -6.0, 4: -16.0}[idx]
            set_neck_pose(bones, idx, t,
                          base_pitch=(-16.0 if is_outer else -12.0) + 2.5 * math.sin(ph),
                          base_yaw=side_in + 8.5 * math.cos(ph),
                          base_roll=3.0 * math.sin(ph),
                          s_curve_pitch=15.0,
                          head_pitch_comp=+9.0 if is_outer else +4.0,
                          head_yaw=-side_in * 0.25,
                          jaw_open=10.0, frill_flare=14.0)

        set_tail_wave(bones, t, L, yaw_amp=22.0, pitch_amp=3.0, delay_per_seg=0.06, base_pitch=8.0)
    return {"loop": True, "animation_length": L, "bones": bones}


def anim_emerge():
    """emerge — 1.80s (36t): Dramatic rising roar with staggered 4-neck unfurl."""
    L = 1.8
    bones = {}
    keyframes = [0.0, 0.50, 1.00, 1.40, 1.80]
    for t in keyframes:
        u = t / L
        if t <= 0.50:
            add_pos(bones, "body", t, 0.0, -5.0 * (1.0 - t / 0.50), 0.0)
            add_rot(bones, "body", t, 12.0 * (1.0 - t / 0.50), 0.0, 0.0)
        elif t <= 1.00:
            add_pos(bones, "body", t, 0.0, 1.4, 0.0)
            add_rot(bones, "body", t, -10.0, 0.0, 0.0)
        else:
            fade = (t - 1.00) / 0.80
            add_pos(bones, "body", t, 0.0, 1.4 * (1.0 - fade), 0.0)
            add_rot(bones, "body", t, -10.0 * (1.0 - fade), 0.0, 0.0)

        for idx in NECK_IDS:
            roar = 1.0 if 0.50 <= t <= 1.25 else 0.0
            set_neck_pose(bones, idx, t,
                          base_pitch=-32.0 * roar + (25.0 if t == 0.0 else 0.0),
                          base_yaw=0.0, base_roll=0.0,
                          s_curve_pitch=12.0,
                          head_pitch_comp=-28.0 * roar - 10.0,
                          jaw_open=42.0 * roar, frill_flare=28.0 * roar)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_death():
    """death — 2.80s (56t), hold_on_last_frame: Staggered 4-head collapse."""
    L = 2.8
    bones = {}
    for t in [0.0, 0.55, 1.20, 1.90, 2.80]:
        u = t / L
        e = u * u
        add_pos(bones, "body", t, 0.0, -5.5 * e, 0.0)
        add_rot(bones, "body", t, 8.0 * e, 0.0, 14.0 * e)
        for idx in NECK_IDS:
            delay = PHASE_OFFSETS[idx] * 0.85
            lu = max(0.0, min(1.0, (t - delay) / (L - 0.6)))
            le = lu * lu
            side_sgn = -1.0 if idx in (1, 2) else 1.0
            set_neck_pose(bones, idx, t,
                          base_pitch=62.0 * le,
                          base_yaw=side_sgn * 18.0 * le,
                          base_roll=side_sgn * 25.0 * le,
                          s_curve_pitch=-8.0 * le,
                          head_pitch_comp=-18.0 * le,
                          jaw_open=22.0 * le, frill_flare=-12.0 * le)
        for i, name in enumerate(TAIL_SEGS):
            add_rot(bones, name, t, 8.0 * e, 10.0 * e, 0.0)
    return {"loop": "hold_on_last_frame", "animation_length": L, "bones": bones}


# =============================================================================
# III. 6 BASIC MELEE ATTACKS
# =============================================================================

def anim_twin_head_bite():
    """1. Song Đầu Liên Phệ (twin_head_bite — 0.95s / 19t):
    - 0.00-0.30s: inner_l (head 2) recoils (-25 deg), jaw wide.
    - 0.30-0.45s: inner_l lunges forward & snaps shut (hit 1 @ 0.40s = 8t); inner_r (head 3) winds up.
    - 0.55-0.70s: inner_r lunges forward & snaps shut (hit 2 @ 0.65s = 13t).
    """
    L = 0.95
    bones = {}
    times = [0.00, 0.15, 0.30, 0.40, 0.48, 0.55, 0.65, 0.75, 0.95]
    for t in times:
        # Body lunge shift
        lunge = 1.0 if (0.35 <= t <= 0.45 or 0.60 <= t <= 0.70) else 0.0
        add_pos(bones, "body", t, 0.0, -0.8 * lunge, -2.0 * lunge)
        add_rot(bones, "chest", t, 5.0 * lunge, (-8.0 if t <= 0.48 else +8.0) * lunge, 0.0)

        # Head 2 (inner_l): windup 0..0.30, strike 0.30..0.45, recover
        if t <= 0.30:
            u = t / 0.30
            set_neck_pose(bones, 2, t, -28.0 * u, -10.0 * u, -6.0 * u,
                          s_curve_pitch=18.0 * u, head_pitch_comp=-14.0, jaw_open=46.0 * u, frill_flare=22.0 * u)
        elif t <= 0.45:
            u = (t - 0.30) / 0.15
            set_neck_pose(bones, 2, t, -28.0 + 82.0 * u, -10.0 + 26.0 * u, 6.0 * u,
                          s_curve_pitch=-22.0 * u, head_pitch_comp=-42.0 * u, jaw_open=46.0 * (1.0 - u), frill_flare=26.0)
        else:
            u = min(1.0, (t - 0.45) / 0.45)
            set_neck_pose(bones, 2, t, 54.0 * (1.0 - u), 16.0 * (1.0 - u), 0.0,
                          s_curve_pitch=-22.0 * (1.0 - u), head_pitch_comp=-42.0 * (1.0 - u) - 8.0 * u, jaw_open=0.0)

        # Head 3 (inner_r): windup 0.25..0.55, strike 0.55..0.70, recover
        if t < 0.25:
            set_neck_pose(bones, 3, t, -6.0, 4.0, 0.0, head_pitch_comp=-8.0, jaw_open=4.0)
        elif t <= 0.55:
            u = (t - 0.25) / 0.30
            set_neck_pose(bones, 3, t, -28.0 * u, +10.0 * u, +6.0 * u,
                          s_curve_pitch=18.0 * u, head_pitch_comp=-14.0, jaw_open=46.0 * u, frill_flare=22.0 * u)
        elif t <= 0.70:
            u = (t - 0.55) / 0.15
            set_neck_pose(bones, 3, t, -28.0 + 82.0 * u, +10.0 - 26.0 * u, -6.0 * u,
                          s_curve_pitch=-22.0 * u, head_pitch_comp=-42.0 * u, jaw_open=46.0 * (1.0 - u), frill_flare=26.0)
        else:
            u = min(1.0, (t - 0.70) / 0.25)
            set_neck_pose(bones, 3, t, 54.0 * (1.0 - u), -16.0 * (1.0 - u), 0.0,
                          s_curve_pitch=-22.0 * (1.0 - u), head_pitch_comp=-42.0 * (1.0 - u) - 8.0 * u, jaw_open=0.0)

        # Outer heads brace alertly with slight phase offset
        for idx, sgn in [(1, -1.0), (4, 1.0)]:
            set_neck_pose(bones, idx, t, 12.0, sgn * 8.0, 0.0, head_pitch_comp=-16.0, jaw_open=12.0, frill_flare=10.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_sweeping_fang_whip(left_side=True):
    """2. Hoành Tảo Độc Nha (sweeping_fang_whip_l / _r — 1.00s / 20t):
    - 0.00-0.35s: outer neck drops low to grass & swings wide outward.
    - 0.35-0.65s: violent 150-deg inward lash like a spiked whip (hit @ 0.50s = 10t)!
    """
    L = 1.0
    bones = {}
    whip_idx = 1 if left_side else 4
    other_outer = 4 if left_side else 1
    sgn = -1.0 if left_side else 1.0  # -Y is left, +Y is right

    for t in [0.00, 0.20, 0.35, 0.48, 0.60, 0.75, 1.00]:
        if t <= 0.35:
            u = t / 0.35
            add_rot(bones, "chest", t, 6.0 * u, sgn * 18.0 * u, -sgn * 8.0 * u)
            set_neck_pose(bones, whip_idx, t,
                          base_pitch=34.0 * u, base_yaw=sgn * 58.0 * u, base_roll=sgn * 20.0 * u,
                          s_curve_pitch=-16.0 * u, head_pitch_comp=-28.0 * u, jaw_open=38.0 * u, frill_flare=28.0 * u)
        elif t <= 0.60:
            u = (t - 0.35) / 0.25
            add_rot(bones, "chest", t, 6.0, sgn * (18.0 - 44.0 * u), sgn * 10.0 * u)
            # Whip 150 deg inward!
            set_neck_pose(bones, whip_idx, t,
                          base_pitch=36.0, base_yaw=sgn * (58.0 - 150.0 * u), base_roll=-sgn * 24.0 * u,
                          s_curve_pitch=-20.0, head_pitch_comp=-32.0, jaw_open=42.0, frill_flare=34.0)
        else:
            u = (t - 0.60) / 0.40
            add_rot(bones, "chest", t, 6.0 * (1.0 - u), -sgn * 26.0 * (1.0 - u), sgn * 10.0 * (1.0 - u))
            set_neck_pose(bones, whip_idx, t,
                          base_pitch=36.0 * (1.0 - u), base_yaw=-sgn * 92.0 * (1.0 - u), base_roll=-sgn * 24.0 * (1.0 - u),
                          s_curve_pitch=-20.0 * (1.0 - u), head_pitch_comp=-32.0 * (1.0 - u) - 12.0 * u,
                          jaw_open=42.0 * (1.0 - u), frill_flare=34.0 * (1.0 - u))

        # Other 3 heads track center poised
        for idx in [2, 3, other_outer]:
            set_neck_pose(bones, idx, t, -4.0 if idx in (2, 3) else 10.0,
                          -sgn * 10.0 * (1.0 if 0.35 <= t <= 0.65 else 0.0), 0.0,
                          head_pitch_comp=-10.0, jaw_open=14.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_quad_spear_thrust():
    """3. Tứ Thủ Xuyên Tâm (quad_spear_thrust — 1.15s / 23t):
    - 0.00-0.40s: All 4 necks recoil back simultaneously, frills flare max wide.
    - 0.40-0.60s: All 4 heads spear straight forward converging at 1 point (hit @ 0.55s = 11t).
    - 0.60-0.85s: Hold spear pose 0.25s, then recover.
    """
    L = 1.15
    bones = {}
    conv_yaw = {1: +38.0, 2: +14.0, 3: -14.0, 4: -38.0}
    for t in [0.00, 0.20, 0.40, 0.52, 0.60, 0.85, 1.15]:
        if t <= 0.40:
            u = t / 0.40
            add_pos(bones, "body", t, 0.0, 1.0 * u, 3.2 * u)
            add_rot(bones, "chest", t, -14.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t,
                              base_pitch=-38.0 * u, base_yaw=conv_yaw[idx] * 0.4 * u, base_roll=0.0,
                              s_curve_pitch=24.0 * u, head_pitch_comp=-10.0, jaw_open=36.0 * u, frill_flare=38.0 * u)
        elif t <= 0.60:
            u = (t - 0.40) / 0.20
            add_pos(bones, "body", t, 0.0, 1.0 - 2.4 * u, 3.2 - 7.8 * u)
            add_rot(bones, "chest", t, -14.0 + 28.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                pitch_end = 42.0 if idx in (2, 3) else 28.0
                set_neck_pose(bones, idx, t,
                              base_pitch=-38.0 + (38.0 + pitch_end) * u,
                              base_yaw=conv_yaw[idx] * (0.4 + 0.6 * u), base_roll=0.0,
                              s_curve_pitch=24.0 - 52.0 * u,
                              head_pitch_comp=-10.0 - 30.0 * u,
                              jaw_open=36.0 * (1.0 - 0.7 * u), frill_flare=38.0)
        elif t <= 0.85:
            add_pos(bones, "body", t, 0.0, -1.4, -4.6)
            add_rot(bones, "chest", t, 14.0, 0.0, 0.0)
            for idx in NECK_IDS:
                pitch_end = 42.0 if idx in (2, 3) else 28.0
                set_neck_pose(bones, idx, t,
                              base_pitch=pitch_end, base_yaw=conv_yaw[idx], base_roll=0.0,
                              s_curve_pitch=-28.0, head_pitch_comp=-40.0, jaw_open=10.0, frill_flare=34.0)
        else:
            u = (t - 0.85) / 0.30
            add_pos(bones, "body", t, 0.0, -1.4 * (1.0 - u), -4.6 * (1.0 - u))
            add_rot(bones, "chest", t, 14.0 * (1.0 - u), 0.0, 0.0)
            for idx in NECK_IDS:
                pitch_end = 42.0 if idx in (2, 3) else 28.0
                set_neck_pose(bones, idx, t,
                              base_pitch=pitch_end * (1.0 - u), base_yaw=conv_yaw[idx] * (1.0 - u), base_roll=0.0,
                              s_curve_pitch=-28.0 * (1.0 - u), head_pitch_comp=-40.0 * (1.0 - u) - 10.0 * u,
                              jaw_open=0.0, frill_flare=34.0 * (1.0 - u))
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_colossal_tail_sweep():
    """4. Cự Vĩ Quét Ngang (colossal_tail_sweep — 1.10s / 22t):
    - Twist rear half 180 deg, sweep full 9-segment tail low along ground in 220-deg arc behind (hit @ 0.55-0.75s).
    """
    L = 1.10
    bones = {}
    for t in [0.00, 0.25, 0.42, 0.55, 0.72, 0.90, 1.10]:
        if t <= 0.42:
            u = t / 0.42
            add_rot(bones, "body", t, 4.0 * u, -42.0 * u, -6.0 * u)
            add_rot(bones, "pelvis", t, 6.0 * u, -38.0 * u, 0.0)
            for i, name in enumerate(TAIL_SEGS):
                add_rot(bones, name, t, 8.0 * u if i < 4 else -4.0 * u, -18.0 * u, 0.0)
        elif t <= 0.72:
            u = (t - 0.42) / 0.30
            add_rot(bones, "body", t, 6.0, -42.0 + 110.0 * u, 8.0 * u)
            add_rot(bones, "pelvis", t, 8.0, -38.0 + 96.0 * u, 0.0)
            for i, name in enumerate(TAIL_SEGS):
                # Sweep violent 220 deg arc close to ground
                yaw_seg = (-18.0 + 40.0 * u) * (1.0 + 0.06 * i)
                add_rot(bones, name, t, 12.0 if i < 4 else -6.0, yaw_seg, 0.0)
        else:
            u = (t - 0.72) / 0.38
            add_rot(bones, "body", t, 6.0 * (1.0 - u), 68.0 * (1.0 - u), 8.0 * (1.0 - u))
            add_rot(bones, "pelvis", t, 8.0 * (1.0 - u), 58.0 * (1.0 - u), 0.0)
            for i, name in enumerate(TAIL_SEGS):
                add_rot(bones, name, t, (12.0 if i < 4 else -6.0) * (1.0 - u), 22.0 * (1.0 - u), 0.0)

        # Counterbalance 4 necks opposite to body twist
        for idx in NECK_IDS:
            set_neck_pose(bones, idx, t, 8.0, 0.0, 0.0, head_pitch_comp=-14.0, jaw_open=16.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_spiked_tail_slam():
    """5. Thiết Vĩ Giáng Đỉnh (spiked_tail_slam — 1.15s / 23t):
    - 0.00-0.50s: Raise spiked tail straight vertical skyward (total Pitch -85 deg).
    - 0.50-0.65s: Slam straight down onto grass behind (hit @ 0.65s = 13t)!
    """
    L = 1.15
    bones = {}
    for t in [0.00, 0.25, 0.50, 0.65, 0.85, 1.15]:
        if t <= 0.50:
            u = t / 0.50
            add_pos(bones, "body", t, 0.0, 1.2 * u, 0.0)
            add_rot(bones, "pelvis", t, -18.0 * u, 0.0, 0.0)
            for i, name in enumerate(TAIL_SEGS):
                # -85 deg total vertical lift across tail segments
                add_rot(bones, name, t, (-16.0 if i < 5 else -4.0) * u, 0.0, 0.0)
        elif t <= 0.65:
            u = (t - 0.50) / 0.15
            add_pos(bones, "body", t, 0.0, 1.2 - 3.0 * u, 0.0)
            add_rot(bones, "pelvis", t, -18.0 + 34.0 * u, 0.0, 0.0)
            for i, name in enumerate(TAIL_SEGS):
                start_p = -16.0 if i < 5 else -4.0
                end_p = 18.0 if i < 5 else -12.0
                add_rot(bones, name, t, start_p + (end_p - start_p) * u, 0.0, 0.0)
        else:
            u = (t - 0.65) / 0.50
            add_pos(bones, "body", t, 0.0, -1.8 * (1.0 - u), 0.0)
            add_rot(bones, "pelvis", t, 16.0 * (1.0 - u), 0.0, 0.0)
            for i, name in enumerate(TAIL_SEGS):
                end_p = 18.0 if i < 5 else -12.0
                add_rot(bones, name, t, end_p * (1.0 - u), 0.0, 0.0)

        for idx in NECK_IDS:
            set_neck_pose(bones, idx, t, 10.0, 0.0, 0.0, head_pitch_comp=-14.0, jaw_open=14.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_soul_pincer_clamp():
    """6. Gọng Kìm Oan Hồn (soul_pincer_clamp — 1.00s / 20t):
    - 0.00-0.35s: Both outer heads (1 & 4) spread wide outward.
    - 0.35-0.55s: Clamp violently inward smashing skulls/jaws together at center chest (hit @ 0.50s = 10t)!
    """
    L = 1.00
    bones = {}
    for t in [0.00, 0.20, 0.35, 0.50, 0.68, 1.00]:
        if t <= 0.35:
            u = t / 0.35
            add_pos(bones, "body", t, 0.0, -1.0 * u, 1.2 * u)
            add_rot(bones, "chest", t, 8.0 * u, 0.0, 0.0)
            set_neck_pose(bones, 1, t, 28.0 * u, -42.0 * u, -18.0 * u,
                          s_curve_pitch=-12.0 * u, head_pitch_comp=-24.0 * u, jaw_open=46.0 * u, frill_flare=30.0 * u)
            set_neck_pose(bones, 4, t, 28.0 * u, +42.0 * u, +18.0 * u,
                          s_curve_pitch=-12.0 * u, head_pitch_comp=-24.0 * u, jaw_open=46.0 * u, frill_flare=30.0 * u)
        elif t <= 0.55:
            u = (t - 0.35) / 0.20
            add_pos(bones, "body", t, 0.0, -1.0 - 0.8 * u, 1.2 - 3.6 * u)
            add_rot(bones, "chest", t, 8.0 + 8.0 * u, 0.0, 0.0)
            set_neck_pose(bones, 1, t, 28.0 + 16.0 * u, -42.0 + 112.0 * u, -18.0 + 36.0 * u,
                          s_curve_pitch=-22.0, head_pitch_comp=-36.0, jaw_open=46.0 * (1.0 - u), frill_flare=34.0)
            set_neck_pose(bones, 4, t, 28.0 + 16.0 * u, +42.0 - 112.0 * u, +18.0 - 36.0 * u,
                          s_curve_pitch=-22.0, head_pitch_comp=-36.0, jaw_open=46.0 * (1.0 - u), frill_flare=34.0)
        else:
            u = (t - 0.55) / 0.45
            add_pos(bones, "body", t, 0.0, -1.8 * (1.0 - u), -2.4 * (1.0 - u))
            add_rot(bones, "chest", t, 16.0 * (1.0 - u), 0.0, 0.0)
            set_neck_pose(bones, 1, t, 44.0 * (1.0 - u), +70.0 * (1.0 - u), 18.0 * (1.0 - u),
                          s_curve_pitch=-22.0 * (1.0 - u), head_pitch_comp=-36.0 * (1.0 - u) - 10.0 * u, jaw_open=0.0)
            set_neck_pose(bones, 4, t, 44.0 * (1.0 - u), -70.0 * (1.0 - u), -18.0 * (1.0 - u),
                          s_curve_pitch=-22.0 * (1.0 - u), head_pitch_comp=-36.0 * (1.0 - u) - 10.0 * u, jaw_open=0.0)

        # Inner 2 heads rear slightly back watching the crush
        for idx in (2, 3):
            set_neck_pose(bones, idx, t, -18.0 if t <= 0.65 else -18.0 * (1.0 - (t - 0.65) / 0.35),
                          0.0, 0.0, head_pitch_comp=-6.0, jaw_open=20.0)
    return {"loop": False, "animation_length": L, "bones": bones}


# =============================================================================
# IV. 8 SIGNATURE MAGIC SKILLS
# =============================================================================

def anim_quad_soul_flame_roar():
    """Skill 1: Tứ Long Oan Hồn Hống (quad_soul_flame_roar — 2.40s / 48t):
    - 0.00-0.70s: All 4 heads rear slightly charging, jaws open wide, frills flared max.
    - 0.70-2.00s: Neutral braced neck stance with subtle roar vibration so SpiritHydraGeoModel
      can dynamically aim each head + upper neck directly at its assigned target (multi-target
      or point-blank down to 45 deg pitch) without fighting hardcoded sweep keyframes!
    - 2.00-2.40s: Recover smoothly.
    """
    L = 2.40
    bones = {}
    for t in sample_times(L, 0.15):
        if t <= 0.70:
            u = t / 0.70
            add_pos(bones, "body", t, 0.0, 0.8 * u, 1.2 * u)
            add_rot(bones, "chest", t, -6.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t,
                              base_pitch=-18.0 * u, base_yaw=0.0, base_roll=0.0,
                              s_curve_pitch=10.0 * u, head_pitch_comp=-10.0 * u,
                              jaw_open=44.0 * u, frill_flare=38.0 * u)
        elif t <= 2.00:
            add_pos(bones, "body", t, 0.0, -0.4, -1.2)
            add_rot(bones, "chest", t, 0.0, 0.0, 0.0)
            for idx in NECK_IDS:
                is_outer = idx in (1, 4)
                vib = 1.6 * math.sin(t * 28.0 + idx * 1.4)
                # Neutral base pitch cancels head_orient (+6/+9 deg) so GeoModel live tracking starts from 0 deg!
                set_neck_pose(bones, idx, t,
                              base_pitch=(-6.0 if is_outer else -9.0) + vib,
                              base_yaw=0.0, base_roll=0.0,
                              s_curve_pitch=8.0,
                              head_pitch_comp=0.0,
                              jaw_open=50.0, frill_flare=44.0)
        else:
            u = (t - 2.00) / 0.40
            add_pos(bones, "body", t, 0.0, -0.4 * (1.0 - u), -1.2 * (1.0 - u))
            add_rot(bones, "chest", t, 0.0, 0.0, 0.0)
            for idx in NECK_IDS:
                is_outer = idx in (1, 4)
                base_n = -6.0 if is_outer else -9.0
                set_neck_pose(bones, idx, t, base_n * (1.0 - u), 0.0, 0.0,
                              s_curve_pitch=8.0 * (1.0 - u),
                              head_pitch_comp=0.0,
                              jaw_open=50.0 * (1.0 - u), frill_flare=44.0 * (1.0 - u))
        set_tail_wave(bones, t, L, yaw_amp=12.0, pitch_amp=4.0, delay_per_seg=0.10)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_abyssal_soul_prison():
    """Skill 2: Ma Pháp Trận Băng Ngục (abyssal_soul_prison — 1.50s / 30t):
    - 2 inner heads (2, 3) roar skyward; 2 outer heads (1, 4) slam chins hard onto ground (hit @ 0.55s = 11t).
    """
    L = 1.50
    bones = {}
    for t in [0.00, 0.30, 0.55, 0.85, 1.15, 1.50]:
        if t <= 0.30:
            u = t / 0.30
            add_pos(bones, "body", t, 0.0, 1.2 * u, 0.0)
            for idx in (2, 3):
                set_neck_pose(bones, idx, t, -34.0 * u, 0.0, 0.0,
                              head_pitch_comp=-32.0 * u, jaw_open=46.0 * u, frill_flare=34.0 * u)
            for idx in (1, 4):
                set_neck_pose(bones, idx, t, -26.0 * u, 0.0, 0.0,
                              head_pitch_comp=-12.0, jaw_open=26.0 * u, frill_flare=28.0 * u)
        elif t <= 0.55:
            u = (t - 0.30) / 0.25
            add_pos(bones, "body", t, 0.0, 1.2 - 3.2 * u, 0.0)
            for idx in (2, 3):
                set_neck_pose(bones, idx, t, -38.0, 0.0, 0.0,
                              head_pitch_comp=-36.0, jaw_open=50.0, frill_flare=38.0)
            for idx in (1, 4):
                set_neck_pose(bones, idx, t, -26.0 + 90.0 * u, 0.0, 0.0,
                              s_curve_pitch=-18.0 * u, head_pitch_comp=-28.0 * u, jaw_open=8.0, frill_flare=36.0)
        elif t <= 1.15:
            add_pos(bones, "body", t, 0.0, -2.0, 0.0)
            for idx in (2, 3):
                set_neck_pose(bones, idx, t, -34.0, 0.0, 0.0,
                              head_pitch_comp=-32.0, jaw_open=48.0, frill_flare=36.0)
            for idx in (1, 4):
                set_neck_pose(bones, idx, t, 64.0, 0.0, 0.0,
                              s_curve_pitch=-18.0, head_pitch_comp=-28.0, jaw_open=6.0, frill_flare=32.0)
        else:
            u = (t - 1.15) / 0.35
            add_pos(bones, "body", t, 0.0, -2.0 * (1.0 - u), 0.0)
            for idx in (2, 3):
                set_neck_pose(bones, idx, t, -34.0 * (1.0 - u), 0.0, 0.0,
                              head_pitch_comp=-32.0 * (1.0 - u) - 8.0 * u, jaw_open=48.0 * (1.0 - u), frill_flare=36.0 * (1.0 - u))
            for idx in (1, 4):
                set_neck_pose(bones, idx, t, 64.0 * (1.0 - u), 0.0, 0.0,
                              s_curve_pitch=-18.0 * (1.0 - u), head_pitch_comp=-28.0 * (1.0 - u) - 12.0 * u, jaw_open=0.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_soulfire_meteor_barrage():
    """Skill 3: Mưa Sao Băng Oan Hồn (soulfire_meteor_barrage — 2.00s / 40t):
    - All 4 heads rear straight skyward (Head Pitch -60 deg) roaring repeatedly with staggered pulses!
    """
    L = 2.00
    bones = {}
    for t in sample_times(L, 0.15):
        if t <= 0.45:
            u = t / 0.45
            add_pos(bones, "body", t, 0.0, 1.4 * u, 0.0)
            add_rot(bones, "chest", t, -16.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, -34.0 * u, 0.0, 0.0,
                              s_curve_pitch=14.0 * u, head_pitch_comp=-60.0 * u,
                              jaw_open=48.0 * u, frill_flare=38.0 * u)
        elif t <= 1.65:
            add_pos(bones, "body", t, 0.0, 1.4, 0.0)
            add_rot(bones, "chest", t, -16.0, 0.0, 0.0)
            for idx in NECK_IDS:
                pulse = math.sin((t - PHASE_OFFSETS[idx]) * 16.0)
                set_neck_pose(bones, idx, t,
                              base_pitch=-36.0 + 6.0 * pulse,
                              base_yaw=6.0 * math.cos(t * 9.0 + idx), base_roll=0.0,
                              s_curve_pitch=14.0,
                              head_pitch_comp=-60.0 + 5.0 * pulse,
                              jaw_open=40.0 + 12.0 * max(0.0, pulse),
                              frill_flare=38.0 + 6.0 * max(0.0, pulse))
        else:
            u = (t - 1.65) / 0.35
            add_pos(bones, "body", t, 0.0, 1.4 * (1.0 - u), 0.0)
            add_rot(bones, "chest", t, -16.0 * (1.0 - u), 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, -36.0 * (1.0 - u), 0.0, 0.0,
                              head_pitch_comp=-60.0 * (1.0 - u) - 10.0 * u,
                              jaw_open=42.0 * (1.0 - u), frill_flare=38.0 * (1.0 - u))
        set_tail_wave(bones, t, L, yaw_amp=15.0, pitch_amp=6.0, delay_per_seg=0.10)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_convergence_soul_beam():
    """Skill 4: Hội Tụ Hủy Diệt (convergence_soul_beam — 2.20s / 44t):
    - 0.00-0.75s: All 4 heads cluster tightly into a HIGH ring (~8-10b above ground, NEVER dipping to belly!), frills flared max!
    - 0.75-1.85s: Fire giant 40-block soul beam straight out from between the 4 converged dragon heads!
    """
    L = 2.20
    bones = {}
    ring_yaw = {1: +40.0, 2: +15.0, 3: -15.0, 4: -40.0}
    # Outer heads raise slightly (-14 deg) & inner heads hold proud (+6 deg) so all 4 mouths converge around Y ~ 8.5-9.5 blocks!
    ring_pitch = {1: -14.0, 2: +6.0, 3: +6.0, 4: -14.0}
    for t in sample_times(L, 0.15):
        if t <= 0.75:
            u = t / 0.75
            add_pos(bones, "body", t, 0.0, -0.4 * u, 1.4 * u)
            add_rot(bones, "chest", t, -2.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t,
                              base_pitch=ring_pitch[idx] * u,
                              base_yaw=ring_yaw[idx] * u,
                              base_roll=0.0,
                              s_curve_pitch=10.0 * u,
                              head_pitch_comp=(-ring_pitch[idx] * 0.5) * u,
                              jaw_open=48.0 * u, frill_flare=46.0 * u)
        elif t <= 1.85:
            vib = math.sin(t * 42.0) * 1.8
            add_pos(bones, "body", t, 0.0, -0.4, 2.0)
            add_rot(bones, "chest", t, -2.0 + vib * 0.3, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t,
                              base_pitch=ring_pitch[idx] + vib,
                              base_yaw=ring_yaw[idx],
                              base_roll=0.0,
                              s_curve_pitch=10.0,
                              head_pitch_comp=-ring_pitch[idx] * 0.5,
                              jaw_open=52.0, frill_flare=48.0)
        else:
            u = (t - 1.85) / 0.35
            add_pos(bones, "body", t, 0.0, -0.4 * (1.0 - u), 2.0 * (1.0 - u))
            add_rot(bones, "chest", t, -2.0 * (1.0 - u), 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t,
                              base_pitch=ring_pitch[idx] * (1.0 - u),
                              base_yaw=ring_yaw[idx] * (1.0 - u),
                              base_roll=0.0,
                              s_curve_pitch=10.0 * (1.0 - u),
                              head_pitch_comp=(-ring_pitch[idx] * 0.5) * (1.0 - u),
                              jaw_open=52.0 * (1.0 - u), frill_flare=48.0 * (1.0 - u))
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_quad_slam_shockwave():
    """Skill 5: Địa Chấn Tứ Phương (quad_slam_shockwave — 1.40s / 28t):
    - 0.00-0.55s: Lift all 4 heads high above back.
    - 0.55-0.75s: Slam all 4 heads down simultaneously in front fan (hit @ 0.70s = 14t)!
    """
    L = 1.40
    bones = {}
    fan_yaw = {1: -10.0, 2: -4.0, 3: +4.0, 4: +10.0}
    for t in [0.00, 0.25, 0.55, 0.70, 0.95, 1.40]:
        if t <= 0.55:
            u = t / 0.55
            add_pos(bones, "body", t, 0.0, 2.2 * u, 1.8 * u)
            add_rot(bones, "body", t, -14.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, -46.0 * u, fan_yaw[idx] * u, 0.0,
                              s_curve_pitch=16.0 * u, head_pitch_comp=-20.0 * u, jaw_open=38.0 * u, frill_flare=34.0 * u)
        elif t <= 0.70:
            u = (t - 0.55) / 0.15
            add_pos(bones, "body", t, 0.0, 2.2 - 5.2 * u, 1.8 - 4.0 * u)
            add_rot(bones, "body", t, -14.0 + 28.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, -46.0 + 116.0 * u, fan_yaw[idx], 0.0,
                              s_curve_pitch=-22.0 * u, head_pitch_comp=-32.0 * u, jaw_open=12.0, frill_flare=38.0)
        elif t <= 0.95:
            add_pos(bones, "body", t, 0.0, -3.0, -2.2)
            add_rot(bones, "body", t, 14.0, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, 70.0, fan_yaw[idx], 0.0,
                              s_curve_pitch=-22.0, head_pitch_comp=-32.0, jaw_open=10.0, frill_flare=32.0)
        else:
            u = (t - 0.95) / 0.45
            add_pos(bones, "body", t, 0.0, -3.0 * (1.0 - u), -2.2 * (1.0 - u))
            add_rot(bones, "body", t, 14.0 * (1.0 - u), 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, 70.0 * (1.0 - u), fan_yaw[idx] * (1.0 - u), 0.0,
                              s_curve_pitch=-22.0 * (1.0 - u), head_pitch_comp=-32.0 * (1.0 - u) - 10.0 * u,
                              jaw_open=0.0, frill_flare=32.0 * (1.0 - u))
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_soul_chain_snare():
    """Skill 6: Xích Linh Hồn Trói Buộc (soul_chain_snare — 1.30s / 26t):
    - 0.00-0.45s: Head 2 (inner_l) lunges & shoots soul chain (hit @ 0.45s = 9t).
    - 0.45-0.85s: Head 2 yanks violently back pulling player toward Heads 1, 3, 4 holding wide jaws ready!
    - 0.85-1.05s: Heads 1, 3, 4 chomp forward onto pulled player (hit 2 @ 0.95s = 19t)!
    """
    L = 1.30
    bones = {}
    for t in [0.00, 0.25, 0.45, 0.70, 0.85, 0.98, 1.30]:
        if t <= 0.45:
            u = t / 0.45
            set_neck_pose(bones, 2, t, 8.0 * u, +12.0 * u, 0.0,
                          s_curve_pitch=10.0 * u, head_pitch_comp=-10.0 * u, jaw_open=46.0 * u, frill_flare=32.0 * u)
            for idx in (1, 3, 4):
                set_neck_pose(bones, idx, t, -16.0 * u, 0.0, 0.0, head_pitch_comp=-6.0, jaw_open=42.0 * u, frill_flare=28.0 * u)
        elif t <= 0.85:
            u = (t - 0.45) / 0.40
            add_pos(bones, "body", t, 0.0, 0.4 * u, 2.0 * u)
            # Head 2 yanks straight back!
            set_neck_pose(bones, 2, t, 8.0 - 44.0 * u, +12.0 * (1.0 - u), 0.0,
                          s_curve_pitch=10.0 + 16.0 * u, head_pitch_comp=-18.0, jaw_open=12.0, frill_flare=36.0)
            # Other 3 heads rear wide open awaiting prey!
            for idx in (1, 3, 4):
                set_neck_pose(bones, idx, t, -28.0, {1: +22.0, 3: -8.0, 4: -22.0}[idx], 0.0,
                              head_pitch_comp=-10.0, jaw_open=50.0, frill_flare=36.0)
        elif t <= 1.00:
            u = (t - 0.85) / 0.15
            add_pos(bones, "body", t, 0.0, 0.8 - 2.0 * u, 2.8 - 5.2 * u)
            set_neck_pose(bones, 2, t, -48.0 * (1.0 - u), 0.0, 0.0, head_pitch_comp=-12.0, jaw_open=10.0)
            # 3 awaiting heads chomp violently onto pulled target!
            for idx in (1, 3, 4):
                set_neck_pose(bones, idx, t, -28.0 + 78.0 * u, {1: +32.0, 3: -12.0, 4: -32.0}[idx], 0.0,
                              s_curve_pitch=-22.0 * u, head_pitch_comp=-42.0 * u, jaw_open=50.0 * (1.0 - u), frill_flare=38.0)
        else:
            u = (t - 1.00) / 0.30
            add_pos(bones, "body", t, 0.0, -1.2 * (1.0 - u), -2.4 * (1.0 - u))
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, (50.0 if idx != 2 else 0.0) * (1.0 - u), 0.0, 0.0,
                              head_pitch_comp=-12.0, jaw_open=0.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_maelstrom_neck_spin():
    """Skill 7: Lốc Xoáy Mang Gai (maelstrom_neck_spin — 1.80s / 36t):
    - Hunker 4 legs low, spin full body + 4 splayed necks + spiked tail 360 deg (2 full rotations!) slashing 14b radius!
    """
    L = 1.80
    bones = {}
    for t in sample_times(L, 0.10):
        if t <= 0.30:
            u = t / 0.30
            add_pos(bones, "body", t, 0.0, -2.6 * u, 0.0)
            add_rot(bones, "body", t, 4.0 * u, -24.0 * u, 0.0)
            set_legs_planted(bones, t, body_drop=2.6 * u)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, 28.0 * u, 0.0, 0.0,
                              head_pitch_comp=-24.0 * u, jaw_open=34.0 * u, frill_flare=40.0 * u)
        elif t <= 1.50:
            u = (t - 0.30) / 1.20
            spin = -24.0 + 384.0 * u  # 1 clean readable 360-deg spin (never dizzy/erratic!)
            add_pos(bones, "body", t, 0.0, -1.2, 0.0)
            add_rot(bones, "body", t, 2.0, spin, 0.0)
            set_legs_planted(bones, t, body_drop=1.2)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t,
                              base_pitch=6.0, base_yaw={1: -22.0, 2: -8.0, 3: +8.0, 4: +22.0}[idx],
                              base_roll=10.0, s_curve_pitch=10.0,
                              head_pitch_comp=-10.0, jaw_open=42.0, frill_flare=44.0)
            for i, name in enumerate(TAIL_SEGS):
                add_rot(bones, name, t, 6.0 if i < 4 else -4.0, -14.0, 0.0)
        else:
            u = (t - 1.50) / 0.30
            add_pos(bones, "body", t, 0.0, -1.2 * (1.0 - u), 0.0)
            add_rot(bones, "body", t, 2.0 * (1.0 - u), 360.0, 0.0)
            set_legs_planted(bones, t, body_drop=1.2 * (1.0 - u))
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, 6.0 * (1.0 - u), 0.0, 0.0,
                              head_pitch_comp=-10.0 * (1.0 - u),
                              jaw_open=42.0 * (1.0 - u), frill_flare=44.0 * (1.0 - u))
            for i, name in enumerate(TAIL_SEGS):
                add_rot(bones, name, t, 0.0, 0.0, 0.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_hydra_regeneration():
    """Skill 8: Tái Sinh Đầu Rồng (hydra_regeneration — 2.00s / 40t):
    - 0.00-1.30s: Agonized stagger, body trembling, outer/injured neck drooping low burning with soul fire.
    - 1.30-2.00s: Explosive regrowth roar skyward surrounded by rotating Fairy Tail 2D magic circle!
    """
    L = 2.00
    bones = {}
    for t in sample_times(L, 0.15):
        if t <= 1.30:
            u = t / 1.30
            sh = math.sin(t * 28.0) * 3.5
            add_pos(bones, "body", t, 0.0, -2.2 * math.sin(u * math.pi), 0.0)
            add_rot(bones, "body", t, 8.0, sh, sh * 0.7)
            for idx in NECK_IDS:
                droop = 58.0 if idx in (1, 4) else 26.0
                set_neck_pose(bones, idx, t, droop + sh, sh * 2.0, sh,
                              s_curve_pitch=-10.0, head_pitch_comp=-24.0, jaw_open=26.0, frill_flare=10.0)
        elif t <= 1.75:
            u = (t - 1.30) / 0.45
            add_pos(bones, "body", t, 0.0, 1.8 * u, 0.0)
            add_rot(bones, "body", t, -14.0 * u, 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, -38.0 * u, 0.0, 0.0,
                              s_curve_pitch=16.0 * u, head_pitch_comp=-42.0 * u, jaw_open=52.0 * u, frill_flare=46.0 * u)
        else:
            u = (t - 1.75) / 0.25
            add_pos(bones, "body", t, 0.0, 1.8 * (1.0 - u), 0.0)
            add_rot(bones, "body", t, -14.0 * (1.0 - u), 0.0, 0.0)
            for idx in NECK_IDS:
                set_neck_pose(bones, idx, t, -38.0 * (1.0 - u), 0.0, 0.0,
                              head_pitch_comp=-42.0 * (1.0 - u) - 10.0 * u,
                              jaw_open=52.0 * (1.0 - u), frill_flare=46.0 * (1.0 - u))
    return {"loop": False, "animation_length": L, "bones": bones}


# =============================================================================
# V. 3 GUARD & COUNTER MECHANICS
# =============================================================================

def anim_phalanx_wall():
    """Guard 1: Bức Tường Tứ Cổ (phalanx_wall — 1.60s / 32t):
    - All 4 necks weave tightly crossed directly across front of chest forming an impenetrable scale wall,
      all 8 glowing cyan frills erected outward toward incoming attacks!
    """
    L = 1.60
    bones = {}
    # Cross weave: outer_l -> right, outer_r -> left, inner_l -> right-low, inner_r -> left-low
    weave_yaw = {1: +54.0, 2: +30.0, 3: -30.0, 4: -54.0}
    weave_pitch = {1: +32.0, 2: +40.0, 3: +44.0, 4: +36.0}
    weave_roll = {1: +22.0, 2: +16.0, 3: -16.0, 4: -22.0}
    for t in [0.00, 0.20, 0.40, 1.25, 1.60]:
        hold = 1.0 if 0.20 <= t <= 1.25 else 0.0
        add_pos(bones, "body", t, 0.0, -2.0 * hold, 1.2 * hold)
        add_rot(bones, "chest", t, 8.0 * hold, 0.0, 0.0)
        set_legs_planted(bones, t, body_drop=2.0 * hold)
        for idx in NECK_IDS:
            set_neck_pose(bones, idx, t,
                          base_pitch=weave_pitch[idx] * hold,
                          base_yaw=weave_yaw[idx] * hold,
                          base_roll=weave_roll[idx] * hold,
                          s_curve_pitch=-16.0 * hold,
                          head_pitch_comp=-28.0 * hold - 8.0 * (1.0 - hold),
                          jaw_open=12.0 * hold, frill_flare=52.0 * hold)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_fang_cross_parry():
    """Counter 2: Gạt Kiếm Độc Nha (fang_cross_parry — 0.85s / 17t):
    - 0.00-0.35s: Outer head (neck_1) swings horizontally knocking player's sword away with forehead horn!
    - 0.35-0.85s: Inner head (neck_2) immediately lunges forward at +50% speed for devastating bite (hit @ 0.55s = 11t)!
    """
    L = 0.85
    bones = {}
    for t in [0.00, 0.15, 0.30, 0.42, 0.55, 0.70, 0.85]:
        # Outer head 1: quick horizontal horn deflect 0..0.35s
        if t <= 0.15:
            u = t / 0.15
            set_neck_pose(bones, 1, t, 22.0 * u, -24.0 * u, -22.0 * u, head_pitch_comp=-22.0, frill_flare=28.0 * u)
        elif t <= 0.35:
            u = (t - 0.15) / 0.20
            set_neck_pose(bones, 1, t, 24.0, -24.0 + 92.0 * u, -22.0 + 48.0 * u, head_pitch_comp=-26.0, frill_flare=36.0)
        else:
            u = (t - 0.35) / 0.50
            set_neck_pose(bones, 1, t, 24.0 * (1.0 - u), 68.0 * (1.0 - u), 26.0 * (1.0 - u), head_pitch_comp=-14.0)

        # Inner head 2: winds up during deflect -> explodes forward into crushing bite at 0.55s!
        if t <= 0.35:
            u = t / 0.35
            set_neck_pose(bones, 2, t, -34.0 * u, -8.0 * u, 0.0,
                          s_curve_pitch=20.0 * u, head_pitch_comp=-14.0, jaw_open=50.0 * u, frill_flare=32.0 * u)
        elif t <= 0.55:
            u = (t - 0.35) / 0.20
            add_pos(bones, "body", t, 0.0, -1.0 * u, -3.0 * u)
            set_neck_pose(bones, 2, t, -34.0 + 92.0 * u, -8.0 + 22.0 * u, 0.0,
                          s_curve_pitch=-26.0 * u, head_pitch_comp=-44.0 * u, jaw_open=50.0 * (1.0 - u), frill_flare=38.0)
        else:
            u = (t - 0.55) / 0.30
            add_pos(bones, "body", t, 0.0, -1.0 * (1.0 - u), -3.0 * (1.0 - u))
            set_neck_pose(bones, 2, t, 58.0 * (1.0 - u), 14.0 * (1.0 - u), 0.0,
                          s_curve_pitch=-26.0 * (1.0 - u), head_pitch_comp=-44.0 * (1.0 - u) - 8.0 * u, jaw_open=0.0)

        for idx in (3, 4):
            set_neck_pose(bones, idx, t, 4.0, 0.0, 0.0, head_pitch_comp=-12.0, jaw_open=16.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def anim_tail_counter_lash():
    """Counter 3: Quật Đuôi Phản Kích (tail_counter_lash — 0.80s / 16t):
    - Sudden violent reverse-whip of spiked tail knocking backstabbing player 12b forward into front jaws (hit @ 0.35s = 7t)!
    """
    L = 0.80
    bones = {}
    for t in [0.00, 0.18, 0.35, 0.55, 0.80]:
        if t <= 0.18:
            u = t / 0.18
            add_rot(bones, "pelvis", t, 6.0 * u, -34.0 * u, 0.0)
            for i, name in enumerate(TAIL_SEGS):
                add_rot(bones, name, t, 10.0 * u if i < 4 else -6.0 * u, -16.0 * u, 0.0)
        elif t <= 0.35:
            u = (t - 0.18) / 0.17
            add_rot(bones, "pelvis", t, -8.0 * u, -34.0 + 98.0 * u, 0.0)
            for i, name in enumerate(TAIL_SEGS):
                add_rot(bones, name, t, -14.0 * u if i < 5 else -8.0 * u, -16.0 + 42.0 * u, 0.0)
        else:
            u = (t - 0.35) / 0.45
            add_rot(bones, "pelvis", t, -8.0 * (1.0 - u), 64.0 * (1.0 - u), 0.0)
            for i, name in enumerate(TAIL_SEGS):
                add_rot(bones, name, t, (-14.0 if i < 5 else -8.0) * (1.0 - u), 26.0 * (1.0 - u), 0.0)

        # All 4 heads open jaws awaiting player hurled forward!
        for idx in NECK_IDS:
            set_neck_pose(bones, idx, t, -8.0, 0.0, 0.0, head_pitch_comp=-12.0, jaw_open=38.0, frill_flare=28.0)
    return {"loop": False, "animation_length": L, "bones": bones}


def bedrock_rot_matrix(rot_deg):
    rx = -math.radians(rot_deg[0])
    ry = +math.radians(rot_deg[1])
    rz = -math.radians(rot_deg[2])
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    Ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mat_mul(Rz, mat_mul(Ry, Rx))


def mat_mul(A, B):
    return [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def mat_vec(M, v):
    return [sum(M[i][k] * v[k] for k in range(3)) for i in range(3)]


def verify_locomotion_fk(geo_bones, anims):
    """Forward Kinematics check verifying ALL 4 heads stay >= 4.0 blocks high & snouts level,
    AND verifying ALL 4 FEET stay properly grounded on grass (no floating feet, no legs buried underground!).
    """
    bone_map = {b["name"]: b for b in geo_bones}
    scale_to_blocks = 3.45 / 16.0
    foot_bones = ["leg_fl_foot", "leg_fr_foot", "leg_bl_foot", "leg_br_foot"]
    for aname in [
        "animation.spirit_hydra.hydra_combat_idle",
        "animation.spirit_hydra.hydra_walk",
        "animation.spirit_hydra.hydra_slither_dash",
    ]:
        adata = anims[aname]
        times = sorted({t for bd in adata["bones"].values() for ch in bd.values() for t in ch.keys()})
        min_y = 999.0
        min_pitch = 999.0
        max_pitch = -999.0
        worst_low_foot = 999.0
        worst_high_foot = -999.0
        worst_stance_gap = -999.0
        for tk in times:
            world_R = {}
            world_P = {}
            for b in geo_bones:
                name = b["name"]
                parent = b.get("parent")
                piv = b.get("pivot", [0.0, 0.0, 0.0])
                bind_rot = b.get("rotation", [0.0, 0.0, 0.0])
                anim_rot = adata["bones"].get(name, {}).get("rotation", {}).get(tk, [0.0, 0.0, 0.0])
                anim_pos = adata["bones"].get(name, {}).get("position", {}).get(tk, [0.0, 0.0, 0.0])
                tot_rot = [bind_rot[i] + anim_rot[i] for i in range(3)]
                R_local = bedrock_rot_matrix(tot_rot)
                if parent is None:
                    R_p = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
                    P_p = [0.0, 0.0, 0.0]
                    piv_p = [0.0, 0.0, 0.0]
                else:
                    R_p = world_R[parent]
                    P_p = world_P[parent]
                    piv_p = bone_map[parent].get("pivot", [0.0, 0.0, 0.0])
                rel = [piv[i] - piv_p[i] + anim_pos[i] for i in range(3)]
                d = mat_vec(R_p, rel)
                world_P[name] = [P_p[i] + d[i] for i in range(3)]
                world_R[name] = mat_mul(R_p, R_local)
            for idx in NECK_IDS:
                hname = f"head_{idx}"
                hp = world_P[hname]
                hR = world_R[hname]
                snout_tip_rel = mat_vec(hR, [0.0, 0.0, -14.0])
                tip_y = (hp[1] + snout_tip_rel[1]) * scale_to_blocks
                fwd = mat_vec(hR, [0.0, 0.0, -1.0])
                pitch_deg = math.degrees(math.asin(max(-1.0, min(1.0, fwd[1]))))
                min_y = min(min_y, tip_y)
                min_pitch = min(min_pitch, pitch_deg)
                max_pitch = max(max_pitch, pitch_deg)
            frame_feet = []
            for fname in foot_bones:
                fb = bone_map[fname]
                fpiv = fb.get("pivot", [0.0, 0.0, 0.0])
                fR = world_R[fname]
                fP = world_P[fname]
                fmin = 999.0
                for c in fb.get("cubes", []):
                    ox, oy, oz = c["origin"]
                    sx, sy, sz = c["size"]
                    for dx in (0, sx):
                        for dy in (0, sy):
                            for dz in (0, sz):
                                w = mat_vec(fR, [ox + dx - fpiv[0], oy + dy - fpiv[1], oz + dz - fpiv[2]])
                                fmin = min(fmin, (fP[1] + w[1]) * scale_to_blocks)
                frame_feet.append(fmin)
            frame_feet.sort()
            worst_low_foot = min(worst_low_foot, frame_feet[0])
            worst_high_foot = max(worst_high_foot, frame_feet[-1])
            # Second-lowest foot must stay planted near grass (diagonal pair grounded!)
            worst_stance_gap = max(worst_stance_gap, frame_feet[1])
        print(f"  FK CHECK {aname:44s}: minSnoutY={min_y:.2f}b | snoutPitch=[{min_pitch:+.1f}°, {max_pitch:+.1f}°] | feet=[{worst_low_foot:+.2f}b..{worst_high_foot:+.2f}b] stance2nd={worst_stance_gap:+.2f}b")
        if min_y < 4.0:
            raise RuntimeError(f"FK FAILED for {aname}: snout dropped to {min_y:.2f} blocks (< 4.0b)!")
        if min_pitch < -12.0:
            raise RuntimeError(f"FK FAILED for {aname}: snout pitched down {min_pitch:.1f} deg (< -12 deg)!")
        if worst_stance_gap > 0.25:
            raise RuntimeError(f"FK FAILED for {aname}: 2nd lowest foot floated to {worst_stance_gap:+.2f}b (> +0.25b)!")
        if worst_low_foot < -0.55:
            raise RuntimeError(f"FK FAILED for {aname}: foot sunk underground to {worst_low_foot:+.2f}b (< -0.55b)!")
        if worst_high_foot > 0.95:
            raise RuntimeError(f"FK FAILED for {aname}: swing foot lifted too high {worst_high_foot:+.2f}b (> +0.95b)!")


def main():
    geo = json.loads(GEO_PATH.read_text(encoding="utf-8"))
    geo_bones = geo["minecraft:geometry"][0]["bones"]
    valid_bones = {b["name"] for b in geo_bones}

    anims = {
        "animation.spirit_hydra.hydra_combat_idle": anim_combat_idle(),
        "animation.spirit_hydra.hydra_sleep": anim_sleep(),
        "animation.spirit_hydra.hydra_walk": anim_walk(),
        "animation.spirit_hydra.hydra_slither_dash": anim_slither_dash(),
        "animation.spirit_hydra.emerge": anim_emerge(),
        "animation.spirit_hydra.death": anim_death(),

        "animation.spirit_hydra.twin_head_bite": anim_twin_head_bite(),
        "animation.spirit_hydra.sweeping_fang_whip_l": anim_sweeping_fang_whip(left_side=True),
        "animation.spirit_hydra.sweeping_fang_whip_r": anim_sweeping_fang_whip(left_side=False),
        "animation.spirit_hydra.quad_spear_thrust": anim_quad_spear_thrust(),
        "animation.spirit_hydra.colossal_tail_sweep": anim_colossal_tail_sweep(),
        "animation.spirit_hydra.spiked_tail_slam": anim_spiked_tail_slam(),
        "animation.spirit_hydra.soul_pincer_clamp": anim_soul_pincer_clamp(),

        "animation.spirit_hydra.quad_soul_flame_roar": anim_quad_soul_flame_roar(),
        "animation.spirit_hydra.abyssal_soul_prison": anim_abyssal_soul_prison(),
        "animation.spirit_hydra.soulfire_meteor_barrage": anim_soulfire_meteor_barrage(),
        "animation.spirit_hydra.convergence_soul_beam": anim_convergence_soul_beam(),
        "animation.spirit_hydra.quad_slam_shockwave": anim_quad_slam_shockwave(),
        "animation.spirit_hydra.soul_chain_snare": anim_soul_chain_snare(),
        "animation.spirit_hydra.maelstrom_neck_spin": anim_maelstrom_neck_spin(),
        "animation.spirit_hydra.hydra_regeneration": anim_hydra_regeneration(),

        "animation.spirit_hydra.phalanx_wall": anim_phalanx_wall(),
        "animation.spirit_hydra.fang_cross_parry": anim_fang_cross_parry(),
        "animation.spirit_hydra.tail_counter_lash": anim_tail_counter_lash(),
    }

    # Strict validation: 100% of referenced bone names MUST exist in spirit_hydra.geo.json
    errors = []
    for aname, adata in anims.items():
        for bname in adata["bones"].keys():
            if bname not in valid_bones:
                errors.append(f"{aname}: unknown bone '{bname}'")
    if errors:
        raise RuntimeError("Animation validation failed:\n" + "\n".join(errors))

    verify_locomotion_fk(geo_bones, anims)

    payload = {"format_version": "1.8.0", "animations": anims}
    OUT_PATH.write_text(json.dumps(payload, indent=2), encoding="utf-8")
    print(f"OK: Generated {len(anims)} validated Spirit Hydra animations -> {OUT_PATH}")
    for aname, adata in anims.items():
        print(f"  - {aname:48s} len={adata['animation_length']:.2f}s ({int(round(adata['animation_length']*20)):2d}t) bones={len(adata['bones'])}")


if __name__ == "__main__":
    main()

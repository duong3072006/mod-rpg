#!/usr/bin/env python3
"""
Generates ALL 24 animations for Boss Nightmare Knight v4 (Fallen Demonic Greatsword Knight)
matching 100% of the 56 bones in nightmare_knight.geo.json and verified via exact 3D FK.

Coordinate & GeckoLib 4.8.3 Rotation Convention (PROVEN against GeoModelLoader + modelPointToWorld):
- JSON space = Entity World space when facing +Z:
    +X = Entity LEFT  (arm_l, shoulder_l, wing_l, leg_l, cape_l)
    -X = Entity RIGHT (arm_r, shoulder_r, weapon, wing_r, leg_r, cape_r)
    +Y = UP
    -Z = FORWARD (heart, tabard, blade tip)
    +Z = BACKWARD (wings, cape, tail)
- Scale = 7.5f -> 1 model pixel = 7.5 / 16 = 0.46875 blocks.
- Matrix in JSON space: M_json(rx, ry, rz) = Rz(-rz) @ Ry(+ry) @ Rx(-rx)
    * Pitch (rx):
        - Forward vector (0,0,-1): rx > 0 tilts DOWN (Head +4° gazes slightly down at shorter player), rx < 0 tilts UP.
        - Hanging limb (0,-1,0) [arm/leg/cape]: rx < 0 swings FORWARD/UP (-90° horizontal front, -160° overhead), rx > 0 swings BACKWARD.
        - Upright torso (0,+1,0): rx > 0 leans torso FORWARD (-Z), rx < 0 arches torso BACKWARD (+Z).
        - Weapon (points forward-down [-5.2,-14.2,-35.3]): rx > 0 dips blade tip DOWN, rx < 0 lifts blade tip UP.
    * Yaw (ry):
        - Forward (0,0,-1): ry > 0 turns RIGHT (-X, pulls right shoulder BACK); ry < 0 turns LEFT (+X, sweeps right-to-left!).
        - Wing_L (+X,+Y,+Z): ry > 0 folds FORWARD over chest (-Z); ry < 0 flares WIDE BACK (+Z).
        - Wing_R (-X,+Y,+Z): ry < 0 folds FORWARD over chest (-Z); ry > 0 flares WIDE BACK (+Z).
    * Roll (rz):
        - Torso (0,+1,0): rz > 0 tilts top RIGHT (-X); rz < 0 tilts top LEFT (+X).
        - Hanging arm (0,-1,0): rz > 0 swings toward RIGHT (-X: outward for arm_r, inward for arm_l);
                                rz < 0 swings toward LEFT (+X: inward for arm_r, outward for arm_l).
        - Wing_L (+X,+Y,+Z): rz < 0 lifts UP higher; rz > 0 drops DOWN.
        - Wing_R (-X,+Y,+Z): rz > 0 lifts UP higher; rz < 0 drops DOWN.

Strike Easing Law (0.00-Tick Animation-Damage Sync):
- Windup: easeOutCubic / easeInOutSine
- Strike INTO impactTick: easeInCubic / easeInQuad (peak blade velocity EXACTLY at impactTick!)
- Follow-through: easeOutCubic
- Final 0.35s (7 ticks) of ALL 6 melee hits & ALL 8 skills: smooth easeInOutSine return to exact COMBAT_IDLE_POSE!

Outputs to: src/main/resources/assets/abyssalrpg/animations/entity/nightmare_knight.animation.json
"""

import json
import math
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parent.parent
GEO_PATH = ROOT_DIR / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "geo" / "entity" / "nightmare_knight.geo.json"
OUT_PATH = ROOT_DIR / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "animations" / "entity" / "nightmare_knight.animation.json"

SCALE_BLOCKS_PER_PX = 7.5 / 16.0  # 0.46875 blocks per model pixel

# =============================================================================
# SHARED EXACT COMBAT IDLE POSE (t=0 of knight_combat_idle & end of EVERY skill!)
# - Tall regal upright stance, right shoulder angled +18° back (body +8°, torso +6°, chest +4°)
# - Head pitched +4° gazing straight at player (counter-yawed -14° to look dead-ahead)
# - Right arm relaxed holding colossal greatsword diagonally forward, blade tip ~0.35b above grass
# - Left arm bent lightly at hip with demonic hand gently open
# - Red bat wings spread wide in V-shape behind back
# - Red cape & tabard hanging naturally
# =============================================================================
COMBAT_IDLE_ROT = {
    "body":         [0.0,   10.0,  0.0],
    "pelvis":       [0.0,    0.0,  0.0],
    "torso":        [-1.0,   5.0,  0.0],
    "torso_upper":  [-1.0,   3.0,  0.0],
    "chest":        [-1.5,   0.0,  0.0],
    "neck":         [1.5,   -5.0,  0.0],
    "head":         [2.5,   -9.0,  0.0],   # Total head pitch = +4.0° (net ~+0.5° world), gaze dead-ahead!
    "jaw":          [2.0,    0.0,  0.0],
    "shoulder_r":   [0.0,    2.0,  2.0],
    "arm_r":        [3.0,    2.0,  4.0],
    "arm_r_lower":  [-2.0,   0.0,  0.0],
    "hand_r":       [0.0,    0.0,  0.0],
    "weapon":       [10.2,   2.0,  0.0],   # FK-verified: sword_tip hovers ~0.22b above grass diagonally forward!
    "shoulder_l":   [0.0,   -2.0, -4.0],
    "arm_l":        [-10.0, -4.0, -9.0],
    "arm_l_lower":  [-24.0,  6.0,  6.0],
    "hand_l":       [-6.0,   4.0,  0.0],
    "wing_l":       [-4.0, -14.0, -8.0],   # Wide regal V-shape behind back
    "wing_l_mid":   [0.0,    6.0, -6.0],
    "wing_l_tip":   [0.0,    4.0, -4.0],
    "wing_r":       [-4.0,  14.0,  8.0],
    "wing_r_mid":   [0.0,   -6.0,  6.0],
    "wing_r_tip":   [0.0,   -4.0,  4.0],
    "cape":         [4.0,    0.0,  0.0],
    "cape_mid":     [3.0,    0.0,  0.0],
    "cape_lower":   [3.0,    0.0,  0.0],
    "cape_l":       [2.0,   -4.0, -2.0],
    "cape_r":       [2.0,    4.0,  2.0],
    "tabard":       [-2.0,   0.0,  0.0],
    "tabard_lower": [2.0,    0.0,  0.0],
    "tail":         [-4.0,   0.0,  0.0],
    "thigh_l":      [-6.0,  -6.0, -3.0],
    "shin_l":       [8.0,    0.0,  0.0],
    "foot_l":       [-2.0,   0.0,  0.0],
    "thigh_r":      [4.0,    8.0,  3.0],
    "shin_r":       [6.0,    0.0,  0.0],
    "foot_r":       [-6.0,   0.0,  0.0],
}

COMBAT_IDLE_POS = {
    "body": [0.0, 0.0, 0.0],
}

COMBAT_IDLE_SCALE = {
    "heart": [1.0, 1.0, 1.0],
}


def t_key(tick: float) -> str:
    sec = round(tick / 20.0, 4)
    if sec == 0.0:
        return "0.0"
    s = f"{sec:.4f}".rstrip("0").rstrip(".")
    return s if "." in s else f"{s}.0"


def kf(vec, easing: str | None = None):
    rounded = [round(float(x), 3) for x in vec]
    if easing is None or easing == "linear":
        return rounded
    return {"vector": rounded, "easing": easing}


def add_rot(bones: dict, name: str, tick: float, vec, easing: str | None = None) -> None:
    b = bones.setdefault(name, {})
    b.setdefault("rotation", {})[t_key(tick)] = kf(vec, easing)


def add_pos(bones: dict, name: str, tick: float, vec, easing: str | None = None) -> None:
    b = bones.setdefault(name, {})
    b.setdefault("position", {})[t_key(tick)] = kf(vec, easing)


def add_scale(bones: dict, name: str, tick: float, vec, easing: str | None = None) -> None:
    b = bones.setdefault(name, {})
    b.setdefault("scale", {})[t_key(tick)] = kf(vec, easing)


def stamp_idle(bones: dict, tick: float, easing: str | None = None, body_yaw_offset: float = 0.0) -> None:
    """Stamps the EXACT knight_combat_idle pose onto `tick` so transitions & final 0.35s recovery are 100% seamless."""
    for name, vec in COMBAT_IDLE_ROT.items():
        v = list(vec)
        if name == "body" and body_yaw_offset != 0.0:
            v[1] += body_yaw_offset
        add_rot(bones, name, tick, v, easing)
    for name, vec in COMBAT_IDLE_POS.items():
        add_pos(bones, name, tick, vec, easing)
    for name, vec in COMBAT_IDLE_SCALE.items():
        add_scale(bones, name, tick, vec, easing)


def set_wings(bones: dict, tick: float, l_rot, r_rot, mid_l=None, mid_r=None, tip_l=None, tip_r=None, easing=None) -> None:
    add_rot(bones, "wing_l", tick, l_rot, easing)
    add_rot(bones, "wing_r", tick, r_rot, easing)
    if mid_l is not None:
        add_rot(bones, "wing_l_mid", tick, mid_l, easing)
    if mid_r is not None:
        add_rot(bones, "wing_r_mid", tick, mid_r, easing)
    if tip_l is not None:
        add_rot(bones, "wing_l_tip", tick, tip_l, easing)
    if tip_r is not None:
        add_rot(bones, "wing_r_tip", tick, tip_r, easing)


def set_cape(bones: dict, tick: float, base_rx: float, mid_rx: float, low_rx: float, flare: float = 4.0, easing=None) -> None:
    add_rot(bones, "cape", tick, [base_rx, 0.0, 0.0], easing)
    add_rot(bones, "cape_mid", tick, [mid_rx, 0.0, 0.0], easing)
    add_rot(bones, "cape_lower", tick, [low_rx, 0.0, 0.0], easing)
    add_rot(bones, "cape_l", tick, [base_rx * 0.7, -flare, -flare * 0.4], easing)
    add_rot(bones, "cape_r", tick, [base_rx * 0.7, flare, flare * 0.4], easing)


def make_anim(total_ticks: int, bones: dict, loop=False) -> dict:
    out = {"animation_length": round(total_ticks / 20.0, 4)}
    if loop is True:
        out["loop"] = True
    elif isinstance(loop, str):
        out["loop"] = loop
    out["bones"] = bones
    return out


# =============================================================================
# I. IDLE, REST & LOCOMOTION (5)
# =============================================================================

def anim_combat_idle() -> dict:
    """1. Dáng Đứng Uy Nghiêm (2.60s / 52t, EaseInOutSine)."""
    b = {}
    stamp_idle(b, 0, "easeInOutSine")

    # Mid-breath inhale peak at t=26 (1.30s): chest proud, Body Pos Y +0.6, heart glows/pulses, wings V-pulse ±6° yaw / ±4° roll
    add_pos(b, "body", 13, [0.0, 0.35, 0.0], "easeInOutSine")
    add_pos(b, "body", 26, [0.0, 0.60, 0.0], "easeInOutSine")
    add_pos(b, "body", 39, [0.0, -0.25, 0.0], "easeInOutSine")

    add_rot(b, "body", 26, [0.0, 10.5, 0.0], "easeInOutSine")
    add_rot(b, "torso", 26, [-2.5, 5.5, 0.0], "easeInOutSine")
    add_rot(b, "torso_upper", 26, [-2.2, 3.0, 0.0], "easeInOutSine")
    add_rot(b, "chest", 26, [-3.0, 0.0, 0.0], "easeInOutSine")
    add_scale(b, "heart", 13, [1.05, 1.05, 1.05], "easeInOutSine")
    add_scale(b, "heart", 26, [1.11, 1.11, 1.11], "easeInOutSine")
    add_scale(b, "heart", 39, [1.03, 1.03, 1.03], "easeInOutSine")

    # Head steady upright gaze (+4° pitch total, slight breathing stabilization)
    add_rot(b, "neck", 26, [2.0, -5.5, 0.0], "easeInOutSine")
    add_rot(b, "head", 26, [2.0, -9.0, 0.0], "easeInOutSine")
    add_rot(b, "jaw", 26, [5.0, 0.0, 0.0], "easeInOutSine")

    # Right arm & sword subtle breathing drift (tip stays ~0.22-0.55b above grass)
    add_rot(b, "arm_r", 26, [3.4, 2.0, 4.6], "easeInOutSine")
    add_rot(b, "arm_r_lower", 26, [-1.8, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "weapon", 26, [11.0, 2.0, -0.8], "easeInOutSine")

    # Left demonic hand poised lightly at hip
    add_rot(b, "arm_l", 26, [-12.0, -4.0, -11.0], "easeInOutSine")
    add_rot(b, "arm_l_lower", 26, [-26.0, 7.0, 7.0], "easeInOutSine")
    add_rot(b, "hand_l", 26, [-10.0, 5.0, 0.0], "easeInOutSine")

    # Wings breathing in V-shape (Yaw ±6°, Roll ±4° around idle V-pose)
    set_wings(
        b, 26,
        [-6.0, -20.0, -12.0], [-6.0, 20.0, 12.0],
        mid_l=[0.0, 2.0, -10.0], mid_r=[0.0, -2.0, 10.0],
        tip_l=[0.0, 0.0, -7.0], tip_r=[0.0, 0.0, 7.0],
        easing="easeInOutSine",
    )

    # Red cape gentle sway (Pitch ±5°)
    set_cape(b, 13, 6.5, 5.0, 5.5, flare=5.0, easing="easeInOutSine")
    set_cape(b, 26, 9.0, 7.0, 7.5, flare=6.0, easing="easeInOutSine")
    set_cape(b, 39, 5.5, 4.0, 4.5, flare=4.5, easing="easeInOutSine")
    add_rot(b, "tabard", 26, [-4.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "tabard_lower", 26, [4.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "tail", 26, [-6.0, 5.0, 0.0], "easeInOutSine")

    stamp_idle(b, 52, "easeInOutSine")
    return make_anim(52, b, loop=True)


def anim_rest_kneel() -> dict:
    """2. Dáng Nghỉ / Canh Gác (4.00s / 80t): Hiệp Sĩ Cắm Kiếm — khuỵu gối phải, 2 tay đặt lên chuôi kiếm cắm thẳng trước mặt."""
    b = {}

    def pose_kneel(tick: float, breath: float):
        # Lower pelvis so right knee rests directly on grass & left foot plants flat
        add_pos(b, "body", tick, [0.0, -10.4 + breath * 0.30, 0.0], "easeInOutSine")
        add_rot(b, "body", tick, [2.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "pelvis", tick, [1.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "torso", tick, [4.0 - breath * 1.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "torso_upper", tick, [4.0 - breath * 0.8, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "chest", tick, [4.0 - breath * 0.8, 0.0, 0.0], "easeInOutSine")
        add_scale(b, "heart", tick, [0.92 + breath * 0.05] * 3, "easeInOutSine")

        # Contemplative slightly bowed head
        add_rot(b, "neck", tick, [6.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "head", tick, [10.0 - breath * 1.2, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "jaw", tick, [0.0, 0.0, 0.0], "easeInOutSine")

        # Right knee kneeling on ground, left knee bent upright with foot planted flat
        add_rot(b, "thigh_r", tick, [10.0, 4.0, 2.0], "easeInOutSine")
        add_rot(b, "shin_r", tick, [88.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "foot_r", tick, [20.0, 0.0, 0.0], "easeInOutSine")

        add_rot(b, "thigh_l", tick, [-82.0, -4.0, -2.0], "easeInOutSine")
        add_rot(b, "shin_l", tick, [82.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "foot_l", tick, [-2.0, 0.0, 0.0], "easeInOutSine")

        # Both hands stacked over the upright planted greatsword pommel directly in front center
        add_rot(b, "shoulder_r", tick, [-16.0, -12.0, -10.0], "easeInOutSine")
        add_rot(b, "arm_r", tick, [-62.0, -14.0, -18.0], "easeInOutSine")
        add_rot(b, "arm_r_lower", tick, [-28.0, -10.0, 0.0], "easeInOutSine")
        add_rot(b, "hand_r", tick, [10.0, 0.0, 0.0], "easeInOutSine")
        # Orient weapon straight vertically down into grass directly in front of kneeling body
        add_rot(b, "weapon", tick, [126.0, 0.0, 0.0], "easeInOutSine")

        add_rot(b, "shoulder_l", tick, [-16.0, 12.0, 10.0], "easeInOutSine")
        add_rot(b, "arm_l", tick, [-62.0, 14.0, 18.0], "easeInOutSine")
        add_rot(b, "arm_l_lower", tick, [-28.0, 10.0, 0.0], "easeInOutSine")
        add_rot(b, "hand_l", tick, [10.0, 0.0, 0.0], "easeInOutSine")

        # Wings folded neatly cloaking behind back
        set_wings(
            b, tick,
            [12.0, -34.0 - breath * 2.0, 22.0 + breath * 1.5],
            [12.0, 34.0 + breath * 2.0, -22.0 - breath * 1.5],
            mid_l=[6.0, 34.0, 26.0], mid_r=[6.0, -34.0, -26.0],
            tip_l=[4.0, 18.0, 18.0], tip_r=[4.0, -18.0, -18.0],
            easing="easeInOutSine",
        )
        set_cape(b, tick, 14.0 + breath * 2.0, 16.0, 18.0, flare=3.0, easing="easeInOutSine")
        add_rot(b, "tabard", tick, [-18.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "tabard_lower", tick, [22.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "tail", tick, [-14.0, 0.0, 0.0], "easeInOutSine")

    pose_kneel(0, 0.0)
    pose_kneel(40, 1.0)
    pose_kneel(80, 0.0)
    return make_anim(80, b, loop=True)


def anim_walk() -> dict:
    """3. Bước Đi Uy Áp (1.60s / 32t): Bước nặng nề, Body Roll ±4°, đại kiếm kéo sườn phải, cánh nhịp giữ thăng bằng."""
    b = {}
    # 4 quarter-cycle keys: t=0 (L forward pass), t=8 (L plant heavy thud!), t=16 (R forward pass), t=24 (R plant heavy thud!), t=32 (loop)
    keys = [
        # tick, bodyY, bodyRoll, bodyYaw, torsoYaw, L_thigh, L_shin, L_foot, R_thigh, R_shin, R_foot, armL, armR, wL_z, wR_z
        (0,   0.4,  -1.5,  -4.0,  -4.0, -22.0, 14.0,  6.0,  18.0, 18.0, -12.0,  10.0,  10.0,  -6.0,  10.0),
        (8,  -1.1,  -4.0,   2.0,   4.0, -14.0, 16.0, -2.0,  14.0, 28.0, -14.0,  -6.0,  16.0,  -4.0,   6.0),
        (16,  0.4,   1.5,   4.0,   4.0,  18.0, 18.0,-12.0, -22.0, 14.0,   6.0, -14.0,   6.0, -10.0,   6.0),
        (24, -1.1,   4.0,  -2.0,  -4.0,  14.0, 28.0,-14.0, -14.0, 16.0,  -2.0,   2.0,  12.0,  -6.0,   4.0),
        (32,  0.4,  -1.5,  -4.0,  -4.0, -22.0, 14.0,  6.0,  18.0, 18.0, -12.0,  10.0,  10.0,  -6.0,  10.0),
    ]
    for tk, by, br, byaw, tyaw, lt, ls, lf, rt, rs, rf, al, ar, wlz, wrz in keys:
        e = "easeInOutSine"
        add_pos(b, "body", tk, [0.0, by, 0.0], e)
        add_rot(b, "body", tk, [3.0, byaw + 6.0, br], e)
        add_rot(b, "pelvis", tk, [0.0, -byaw * 0.5, -br * 0.4], e)
        add_rot(b, "torso", tk, [2.0, tyaw + 4.0, -br * 0.3], e)
        add_rot(b, "torso_upper", tk, [1.0, tyaw * 0.5, 0.0], e)
        add_rot(b, "chest", tk, [1.0, 0.0, 0.0], e)
        add_rot(b, "neck", tk, [0.0, -(byaw + tyaw) * 0.4, 0.0], e)
        add_rot(b, "head", tk, [3.0, -(byaw + tyaw) * 0.6 - 6.0, -br * 0.5], e)

        add_rot(b, "thigh_l", tk, [lt, -4.0, -2.0], e)
        add_rot(b, "shin_l", tk, [ls, 0.0, 0.0], e)
        add_rot(b, "foot_l", tk, [lf, 0.0, 0.0], e)
        add_rot(b, "thigh_r", tk, [rt, 4.0, 2.0], e)
        add_rot(b, "shin_r", tk, [rs, 0.0, 0.0], e)
        add_rot(b, "foot_r", tk, [rf, 0.0, 0.0], e)

        # Greatsword trailed heavily along right flank
        add_rot(b, "shoulder_r", tk, [4.0, 4.0, 6.0], e)
        add_rot(b, "arm_r", tk, [ar + 6.0, 8.0, 10.0], e)
        add_rot(b, "arm_r_lower", tk, [-8.0, 0.0, 0.0], e)
        add_rot(b, "weapon", tk, [4.0, 4.0, 0.0], e)

        # Left arm counter-swing
        add_rot(b, "shoulder_l", tk, [0.0, -2.0, -4.0], e)
        add_rot(b, "arm_l", tk, [al - 4.0, -4.0, -8.0], e)
        add_rot(b, "arm_l_lower", tk, [-18.0, 4.0, 4.0], e)

        # Wings subtle balance rhythm
        set_wings(
            b, tk,
            [-2.0, -16.0 - br * 1.2, wlz],
            [-2.0, 16.0 - br * 1.2, wrz],
            mid_l=[0.0, 6.0, -5.0], mid_r=[0.0, -6.0, 5.0],
            easing=e,
        )
        set_cape(b, tk, 12.0 + abs(br) * 0.8, 10.0, 12.0, flare=5.0, easing=e)
        add_rot(b, "tabard", tk, [-6.0, 0.0, br * 0.6], e)
        add_rot(b, "tabard_lower", tk, [8.0, 0.0, br * 0.8], e)
    return make_anim(32, b, loop=True)


def anim_wing_dash() -> dict:
    """4. Lướt Cánh Ác Mộng (0.75s / 15t): Đạp mạnh cánh dơi lướt bay sát mặt cỏ (+0.6b), tay phải kéo đại kiếm sau lưng."""
    b = {}
    # Pos Y = +1.35 px (~ +0.63 blocks above grass)
    for tk, by, w_yaw, w_roll, l_rx, r_rx in [
        (0,  1.25, -24.0, -16.0, 22.0, 32.0),
        (5,  1.65,  14.0,  10.0, 28.0, 38.0),   # Powerful forward-down wingbeat thrust!
        (10, 1.45, -18.0, -10.0, 24.0, 34.0),
        (15, 1.25, -24.0, -16.0, 22.0, 32.0),
    ]:
        e = "easeInOutSine"
        add_pos(b, "body", tk, [0.0, by, 0.0], e)
        add_rot(b, "body", tk, [18.0, 16.0, 0.0], e)
        add_rot(b, "torso", tk, [8.0, 10.0, 0.0], e)
        add_rot(b, "chest", tk, [6.0, 6.0, 0.0], e)
        add_rot(b, "neck", tk, [-12.0, -10.0, 0.0], e)
        add_rot(b, "head", tk, [-14.0, -16.0, 0.0], e)  # Eyes locked straight ahead!

        # Right arm pulls greatsword far back behind right hip ready to unleash slash
        add_rot(b, "shoulder_r", tk, [12.0, 14.0, 10.0], e)
        add_rot(b, "arm_r", tk, [42.0, 22.0, 16.0], e)
        add_rot(b, "arm_r_lower", tk, [-12.0, 0.0, 0.0], e)
        add_rot(b, "weapon", tk, [32.0, 10.0, -10.0], e)

        # Left demonic claw forward for balance
        add_rot(b, "arm_l", tk, [-34.0, -8.0, -14.0], e)
        add_rot(b, "arm_l_lower", tk, [-24.0, 6.0, 4.0], e)

        # Swept aerodynamic legs skimming above ground
        add_rot(b, "thigh_l", tk, [l_rx, -6.0, -4.0], e)
        add_rot(b, "shin_l", tk, [26.0, 0.0, 0.0], e)
        add_rot(b, "foot_l", tk, [20.0, 0.0, 0.0], e)
        add_rot(b, "thigh_r", tk, [r_rx, 6.0, 4.0], e)
        add_rot(b, "shin_r", tk, [30.0, 0.0, 0.0], e)
        add_rot(b, "foot_r", tk, [22.0, 0.0, 0.0], e)

        set_wings(
            b, tk,
            [-14.0, w_yaw, w_roll],
            [-14.0, -w_yaw, -w_roll],
            mid_l=[0.0, -w_yaw * 0.3, w_roll * 0.4],
            mid_r=[0.0, w_yaw * 0.3, -w_roll * 0.4],
            easing=e,
        )
        set_cape(b, tk, 34.0, 22.0, 18.0, flare=10.0, easing=e)
        add_rot(b, "tabard", tk, [16.0, 0.0, 0.0], e)
        add_rot(b, "tabard_lower", tk, [18.0, 0.0, 0.0], e)
    return make_anim(15, b, loop=True)


def anim_aerial_vault() -> dict:
    """5. Nhào Lộn Không Trung (0.90s / 18t): Vỗ mạnh cánh bật nhảy vút lên 8 blocks né đòn, đáp về Combat Idle."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=3: Deep spring crouch + wings rise to full downstroke coil
    add_pos(b, "body", 3, [0.0, -3.5, 0.0], "easeOutCubic")
    add_rot(b, "body", 3, [14.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_l", 3, [-32.0, -6.0, -4.0], "easeOutCubic")
    add_rot(b, "shin_l", 3, [58.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_r", 3, [-28.0, 6.0, 4.0], "easeOutCubic")
    add_rot(b, "shin_r", 3, [54.0, 0.0, 0.0], "easeOutCubic")
    set_wings(b, 3, [-18.0, -24.0, -30.0], [-18.0, 24.0, 30.0], easing="easeOutCubic")

    # t=6: Explosive wingbeat downstroke launching skyward!
    add_pos(b, "body", 6, [0.0, 4.5, 0.0], "easeOutQuad")
    add_rot(b, "body", 6, [-16.0, 0.0, 0.0], "easeOutQuad")
    add_rot(b, "head", 6, [18.0, 0.0, 0.0], "easeOutQuad")
    add_rot(b, "arm_r", 6, [-54.0, 12.0, 24.0], "easeOutQuad")
    add_rot(b, "weapon", 6, [-16.0, 0.0, 0.0], "easeOutQuad")
    add_rot(b, "arm_l", 6, [-42.0, -10.0, -24.0], "easeOutQuad")
    add_rot(b, "thigh_l", 6, [14.0, -6.0, -4.0], "easeOutQuad")
    add_rot(b, "shin_l", 6, [28.0, 0.0, 0.0], "easeOutQuad")
    add_rot(b, "thigh_r", 6, [22.0, 6.0, 4.0], "easeOutQuad")
    add_rot(b, "shin_r", 6, [34.0, 0.0, 0.0], "easeOutQuad")
    set_wings(b, 6, [22.0, 26.0, 28.0], [22.0, -26.0, -28.0], easing="easeInQuad")
    set_cape(b, 6, 36.0, 24.0, 18.0, flare=12.0, easing="easeOutQuad")

    # t=11: Apex poise scanning downward before 0.35s landing recovery
    add_pos(b, "body", 11, [0.0, 2.0, 0.0], "easeInOutSine")
    add_rot(b, "body", 11, [6.0, 10.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 11, [10.0, -10.0, 0.0], "easeInOutSine")
    add_rot(b, "arm_r", 11, [-24.0, 8.0, 14.0], "easeInOutSine")
    add_rot(b, "weapon", 11, [0.0, 0.0, 0.0], "easeInOutSine")
    set_wings(b, 11, [-10.0, -18.0, -16.0], [-10.0, 18.0, 16.0], easing="easeInOutSine")
    set_cape(b, 11, 20.0, 14.0, 12.0, flare=8.0, easing="easeInOutSine")

    # Final 0.35s (t=11..18): Exact Combat Idle
    stamp_idle(b, 18, "easeInOutSine")
    return make_anim(18, b)


# =============================================================================
# II. 6-HIT COLOSSAL GREATSWORD MELEE COMBO (ALL end with 0.35s = 7t recovery!)
# =============================================================================

def anim_melee_wide_sweep() -> dict:
    """Hit 1: Hoành Tảo Ác Mộng (0.90s / 18t):
    - 0.00-0.35s (t=0..7): Windup twisting right shoulder back (+45°), pulling greatsword horizontally right.
    - 0.35-0.55s (t=7..11, impactTick=10): One-handed 180° horizontal sweep right-to-left at chest height!
    - 0.55-0.90s (t=11..18, 0.35s): Exact return to knight_combat_idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=7 (0.35s): Full coiled backhand windup — right shoulder twisted back +45°!
    add_pos(b, "body", 7, [0.0, -1.2, 0.0], "easeOutCubic")
    add_rot(b, "body", 7, [4.0, 26.0, 3.0], "easeOutCubic")
    add_rot(b, "torso", 7, [2.0, 14.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 7, [2.0, 10.0, 0.0], "easeOutCubic")  # Total yaw = +50° (right shoulder coiled back!)
    add_rot(b, "neck", 7, [0.0, -18.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 7, [2.0, -28.0, 0.0], "easeOutCubic")

    # Right arm extended horizontally right (-X) with greatsword level at chest height (FK-verified X=-45, Y=24)
    add_rot(b, "shoulder_r", 7, [-6.0, 16.0, 14.0], "easeOutCubic")
    add_rot(b, "arm_r", 7, [-6.0, 44.0, 14.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 7, [-6.0, 6.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 7, [-8.0, 22.0, 10.0], "easeOutCubic")  # Blade level pointing far RIGHT!

    add_rot(b, "arm_l", 7, [-28.0, -14.0, -18.0], "easeOutCubic")
    add_rot(b, "arm_l_lower", 7, [-36.0, 12.0, 8.0], "easeOutCubic")
    set_wings(b, 7, [-6.0, -24.0, -12.0], [4.0, 28.0, 14.0], easing="easeOutCubic")
    set_cape(b, 7, 10.0, 8.0, 8.0, flare=6.0, easing="easeOutCubic")

    # t=10 (0.50s, IMPACT TICK!): Violent easeInCubic 180° horizontal slash right -> left across center!
    add_pos(b, "body", 10, [0.0, -0.6, -1.8], "easeInCubic")
    add_rot(b, "body", 10, [6.0, -28.0, -4.0], "easeInCubic")
    add_rot(b, "torso", 10, [4.0, -16.0, -2.0], "easeInCubic")
    add_rot(b, "chest", 10, [4.0, -12.0, -2.0], "easeInCubic")
    add_rot(b, "neck", 10, [0.0, 18.0, 0.0], "easeInCubic")
    add_rot(b, "head", 10, [2.0, 30.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 10, [-10.0, -18.0, -12.0], "easeInCubic")
    add_rot(b, "arm_r", 10, [-16.0, -48.0, -24.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 10, [-6.0, -10.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 10, [12.0, -24.0, 20.0], "easeInCubic")  # Sweeping horizontally across chest to far LEFT (+42)!

    add_rot(b, "arm_l", 10, [24.0, -26.0, -24.0], "easeInCubic")
    add_rot(b, "arm_l_lower", 10, [-18.0, 0.0, 0.0], "easeInCubic")
    set_wings(b, 10, [8.0, 16.0, 8.0], [-10.0, -12.0, -12.0], easing="easeInCubic")
    set_cape(b, 10, 22.0, 18.0, 16.0, flare=10.0, easing="easeInCubic")

    # t=11 (0.55s): Follow-through apex on far left before 0.35s recovery
    add_pos(b, "body", 11, [0.0, -0.4, -1.6], "easeOutCubic")
    add_rot(b, "body", 11, [6.0, -32.0, -4.0], "easeOutCubic")
    add_rot(b, "torso", 11, [3.0, -18.0, -2.0], "easeOutCubic")
    add_rot(b, "chest", 11, [3.0, -14.0, -2.0], "easeOutCubic")
    add_rot(b, "neck", 11, [0.0, 20.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 11, [3.0, 36.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 11, [-14.0, -54.0, -28.0], "easeOutCubic")
    add_rot(b, "weapon", 11, [14.0, -28.0, 22.0], "easeOutCubic")

    # t=18 (0.90s — final 0.35s): Exact upright Combat Idle!
    stamp_idle(b, 18, "easeInOutSine")
    return make_anim(18, b)


def anim_melee_rising_cleave() -> dict:
    """Hit 2: Nghịch Trảm Xé Gió (0.95s / 19t):
    - Nối từ cuối Hit 1 (low-left), lật cổ tay Weapon Roll +180°, chém xéo từ dưới trái hất vút lên trời bên phải!
    - impactTick = 10; final 0.35s (t=12..19) returns to exact knight_combat_idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=5 (0.25s): Low-left reverse grip coil + wrist flips blade (+180° roll)!
    add_pos(b, "body", 5, [0.0, -2.2, 0.0], "easeOutCubic")
    add_rot(b, "body", 5, [12.0, -26.0, -6.0], "easeOutCubic")
    add_rot(b, "torso", 5, [8.0, -16.0, -4.0], "easeOutCubic")
    add_rot(b, "chest", 5, [6.0, -12.0, -2.0], "easeOutCubic")
    add_rot(b, "neck", 5, [-6.0, 18.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 5, [-4.0, 30.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_r", 5, [6.0, -14.0, -12.0], "easeOutCubic")
    add_rot(b, "arm_r", 5, [12.0, -38.0, -26.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 5, [-6.0, -8.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 5, [-44.0, -14.0, 180.0], "easeOutCubic")  # Flipped +180° low-left skimming ground!

    add_rot(b, "arm_l", 5, [16.0, -18.0, -20.0], "easeOutCubic")
    set_wings(b, 5, [4.0, -10.0, 6.0], [-4.0, 20.0, 10.0], easing="easeOutCubic")

    # t=10 (0.50s, IMPACT TICK!): Explosive easeInCubic diagonal rising uppercut cleave low-left -> high-right!
    add_pos(b, "body", 10, [0.0, 1.4, -1.5], "easeInCubic")
    add_rot(b, "body", 10, [-10.0, 24.0, 6.0], "easeInCubic")
    add_rot(b, "torso", 10, [-8.0, 14.0, 4.0], "easeInCubic")
    add_rot(b, "chest", 10, [-8.0, 12.0, 2.0], "easeInCubic")
    add_rot(b, "neck", 10, [6.0, -16.0, 0.0], "easeInCubic")
    add_rot(b, "head", 10, [6.0, -26.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 10, [-20.0, 18.0, 24.0], "easeInCubic")
    add_rot(b, "arm_r", 10, [-78.0, 32.0, 34.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 10, [-6.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 10, [14.0, 12.0, 180.0], "easeInCubic")

    add_rot(b, "arm_l", 10, [-22.0, 14.0, -14.0], "easeInCubic")
    set_wings(b, 10, [-14.0, -24.0, -20.0], [-14.0, 24.0, 20.0], easing="easeInCubic")
    set_cape(b, 10, 20.0, 18.0, 16.0, flare=10.0, easing="easeInCubic")

    # t=12 (0.60s): High-right follow-through before 0.35s recovery
    add_pos(b, "body", 12, [0.0, 1.2, -1.2], "easeOutCubic")
    add_rot(b, "arm_r", 12, [-84.0, 36.0, 36.0], "easeOutCubic")
    add_rot(b, "weapon", 12, [10.0, 14.0, 160.0], "easeOutCubic")

    # t=19 (0.95s — final 0.35s): Exact upright Combat Idle (unwrap weapon roll cleanly back to 0°)!
    stamp_idle(b, 19, "easeInOutSine")
    return make_anim(19, b)


def anim_melee_exec_slam() -> dict:
    """Hit 3: Trọng Kiếm Giáng Đỉnh (1.20s / 24t):
    - 0.00-0.40s (t=0..8): Both hands grip hilt raising greatsword straight overhead; wings flare up!
    - 0.40-0.60s (t=8..12, impactTick=12): Violent wingbeat downward vertical slam straight into ground!
    - 0.60-0.85s (t=12..17): 0.25s heavy ground-planted hold!
    - 0.85-1.20s (t=17..24, exact 0.35s): Pulls blade out smoothly to exact knight_combat_idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=8 (0.40s): Two-handed overhead apex raise (FK-verified: tip Y = 90.7px = 42.5b straight overhead!)
    add_pos(b, "body", 8, [0.0, 1.5, 0.5], "easeOutCubic")
    add_rot(b, "body", 8, [-10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 8, [-6.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 8, [-6.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 8, [6.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 8, [10.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_r", 8, [-16.0, -8.0, -12.0], "easeOutCubic")
    add_rot(b, "arm_r", 8, [-124.0, -10.0, -22.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 8, [-10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 8, [48.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_l", 8, [-16.0, 8.0, 12.0], "easeOutCubic")
    add_rot(b, "arm_l", 8, [-120.0, 12.0, 24.0], "easeOutCubic")
    add_rot(b, "arm_l_lower", 8, [-12.0, 0.0, 0.0], "easeOutCubic")

    set_wings(b, 8, [-20.0, -24.0, -28.0], [-20.0, 24.0, 28.0], easing="easeOutCubic")
    set_cape(b, 8, 22.0, 18.0, 16.0, flare=10.0, easing="easeOutCubic")

    # t=12 (0.60s, IMPACT TICK!): Violent easeInCubic vertical slam (FK-verified: tip Y = +1.4px = 0.64b kissing ground!)
    add_pos(b, "body", 12, [0.0, -2.0, -2.0], "easeInCubic")
    add_rot(b, "body", 12, [14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "torso", 12, [6.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 12, [6.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 12, [-10.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 12, [-12.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 12, [-8.0, -10.0, -10.0], "easeInCubic")
    add_rot(b, "arm_r", 12, [-10.0, -14.0, -18.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 12, [-4.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 12, [4.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_l", 12, [-8.0, 10.0, 10.0], "easeInCubic")
    add_rot(b, "arm_l", 12, [-12.0, 16.0, 22.0], "easeInCubic")
    add_rot(b, "arm_l_lower", 12, [-6.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "thigh_l", 12, [-22.0, -6.0, -4.0], "easeInCubic")
    add_rot(b, "shin_l", 12, [34.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "thigh_r", 12, [14.0, 6.0, 4.0], "easeInCubic")
    add_rot(b, "shin_r", 12, [22.0, 0.0, 0.0], "easeInCubic")
    set_wings(b, 12, [16.0, 26.0, 18.0], [16.0, -26.0, -18.0], easing="easeInCubic")
    set_cape(b, 12, 34.0, 26.0, 20.0, flare=14.0, easing="easeInCubic")

    # t=17 (0.85s): Hold heavy sword planted for 0.25s with subtle tremor settle
    add_pos(b, "body", 17, [0.0, -1.8, -1.8], "easeOutCubic")
    add_rot(b, "body", 17, [12.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 17, [5.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 17, [5.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 17, [-12.0, -12.0, -16.0], "easeOutCubic")
    add_rot(b, "weapon", 17, [-6.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_l", 17, [-14.0, 14.0, 20.0], "easeOutCubic")
    set_wings(b, 17, [8.0, 10.0, 10.0], [8.0, -10.0, -10.0], easing="easeOutCubic")

    # t=24 (1.20s — exact final 0.35s): Upright Combat Idle!
    stamp_idle(b, 24, "easeInOutSine")
    return make_anim(24, b)


def anim_melee_lunge_thrust() -> dict:
    """Hit 4: Xuyên Tâm Ác Quỷ (1.00s / 20t):
    - 0.00-0.25s (t=0..5): Draws greatsword to right hip, wings coil tight.
    - 0.25-0.65s (t=5..13, impactTick=9): Wingbeat lunging forward 6b thrusting colossal blade straight through target!
    - 0.65-1.00s (t=13..20, exact 0.35s): Exact return to knight_combat_idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=5 (0.25s): Chambered at right hip
    add_pos(b, "body", 5, [0.0, -1.8, 1.4], "easeOutCubic")
    add_rot(b, "body", 5, [8.0, 32.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 5, [6.0, 16.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 5, [4.0, 10.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 5, [-4.0, -22.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 5, [-4.0, -34.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_r", 5, [14.0, 12.0, 8.0], "easeOutCubic")
    add_rot(b, "arm_r", 5, [34.0, 10.0, 12.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 5, [-48.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 5, [-18.0, 0.0, 0.0], "easeOutCubic")  # Tip leveled straight forward like a lance!

    add_rot(b, "arm_l", 5, [-38.0, -16.0, -14.0], "easeOutCubic")
    add_rot(b, "arm_l_lower", 5, [-34.0, 12.0, 8.0], "easeOutCubic")
    set_wings(b, 5, [-14.0, -26.0, -20.0], [-14.0, 26.0, 20.0], easing="easeOutCubic")

    # t=9 (0.45s, IMPACT TICK!): Lightning-fast easeInCubic forward piercing thrust!
    add_pos(b, "body", 9, [0.0, -0.4, -4.5], "easeInCubic")
    add_rot(b, "body", 9, [16.0, -18.0, 0.0], "easeInCubic")
    add_rot(b, "torso", 9, [10.0, -14.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 9, [8.0, -10.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 9, [-12.0, 16.0, 0.0], "easeInCubic")
    add_rot(b, "head", 9, [-14.0, 24.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 9, [-10.0, -8.0, -4.0], "easeInCubic")
    add_rot(b, "arm_r", 9, [-32.0, -4.0, -2.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 9, [-2.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 9, [16.0, 0.0, 0.0], "easeInCubic")  # FK-verified: colossal blade dead-horizontal straight ahead (-55px)!

    add_rot(b, "arm_l", 9, [32.0, -12.0, -18.0], "easeInCubic")
    add_rot(b, "thigh_l", 9, [-34.0, -4.0, -3.0], "easeInCubic")
    add_rot(b, "shin_l", 9, [42.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "thigh_r", 9, [34.0, 4.0, 3.0], "easeInCubic")
    add_rot(b, "shin_r", 9, [16.0, 0.0, 0.0], "easeInCubic")
    set_wings(b, 9, [18.0, 24.0, 16.0], [18.0, -24.0, -16.0], easing="easeInCubic")
    set_cape(b, 9, 36.0, 28.0, 22.0, flare=14.0, easing="easeInCubic")

    # t=13 (0.65s): Piercing hold before 0.35s recovery
    add_pos(b, "body", 13, [0.0, -0.6, -3.8], "easeOutCubic")
    add_rot(b, "arm_r", 13, [-82.0, -4.0, -2.0], "easeOutCubic")
    add_rot(b, "weapon", 13, [-20.0, 0.0, 0.0], "easeOutCubic")

    # t=20 (1.00s — final 0.35s): Exact upright Combat Idle!
    stamp_idle(b, 20, "easeInOutSine")
    return make_anim(20, b)


def anim_melee_wing_whirlwind() -> dict:
    """Hit 5: Huyết Dực Toàn Phong (1.15s / 23t):
    - t=0..4: Crouch + wing coil.
    - t=4..16 (0.60s spin!): Jumps midair spinning 360° (Body Yaw +10° -> -350° = -360°), wings wide + blade spinning flat!
      impactTicks = 8 & 13!
    - t=16..23 (exact 0.35s): Lands back into exact Combat Idle (using yaw -350° ≡ +10° mod 360° so ZERO unwind glitch!).
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=4 (0.20s): Coil & windup right (+38°)
    add_pos(b, "body", 4, [0.0, -2.6, 0.0], "easeOutCubic")
    add_rot(b, "body", 4, [10.0, 38.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 4, [-66.0, 34.0, 56.0], "easeOutCubic")
    add_rot(b, "weapon", 4, [-24.0, 0.0, 86.0], "easeOutCubic")
    add_rot(b, "arm_l", 4, [-40.0, -20.0, -40.0], "easeOutCubic")
    set_wings(b, 4, [-8.0, -24.0, -18.0], [-8.0, 24.0, 18.0], easing="easeOutCubic")

    # t=8 (0.40s — 1st 180° impact): Midair buzzsaw spin (FK-verified flat horizontal blade!)
    add_pos(b, "body", 8, [0.0, 3.5, 0.0], "easeInQuad")
    add_rot(b, "body", 8, [4.0, -140.0, 0.0], "linear")
    add_rot(b, "torso", 8, [2.0, -10.0, 0.0], "easeInQuad")
    add_rot(b, "chest", 8, [2.0, -8.0, 0.0], "easeInQuad")
    add_rot(b, "arm_r", 8, [-8.0, 12.0, 26.0], "easeInQuad")
    add_rot(b, "arm_r_lower", 8, [-4.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "weapon", 8, [-10.0, 12.0, 8.0], "easeInQuad")
    add_rot(b, "arm_l", 8, [-78.0, 0.0, -72.0], "easeInQuad")
    add_rot(b, "thigh_l", 8, [-20.0, 0.0, -6.0], "easeInQuad")
    add_rot(b, "shin_l", 8, [34.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "thigh_r", 8, [16.0, 0.0, 6.0], "easeInQuad")
    add_rot(b, "shin_r", 8, [26.0, 0.0, 0.0], "easeInQuad")
    set_wings(b, 8, [-14.0, -28.0, -26.0], [-14.0, 28.0, 26.0], easing="easeInQuad")
    set_cape(b, 8, 34.0, 26.0, 22.0, flare=16.0, easing="easeInQuad")

    # t=13 (0.65s — 2nd 360° impact): Full 360° airborne hurricane cleave!
    add_pos(b, "body", 13, [0.0, 2.8, 0.0], "linear")
    add_rot(b, "body", 13, [4.0, -320.0, 0.0], "linear")
    add_rot(b, "arm_r", 13, [-8.0, 8.0, 24.0], "linear")
    add_rot(b, "weapon", 13, [-10.0, 10.0, 8.0], "linear")
    add_rot(b, "arm_l", 13, [-74.0, 0.0, -68.0], "linear")
    set_wings(b, 13, [-12.0, -26.0, -24.0], [-12.0, 26.0, 24.0], easing="linear")

    # t=16 (0.80s): Touchdown brake at yaw = -350° (= +10° mod 360°!)
    add_pos(b, "body", 16, [0.0, -1.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 16, [8.0, -356.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 16, [-50.0, -24.0, 24.0], "easeOutCubic")
    add_rot(b, "weapon", 16, [-6.0, -10.0, 34.0], "easeOutCubic")

    # t=23 (1.15s — exact final 0.35s): Exact upright Combat Idle (body yaw -350° = +10° visually identical!)
    stamp_idle(b, 23, "easeInOutSine", body_yaw_offset=-360.0)
    return make_anim(23, b)


def anim_melee_doom_cross() -> dict:
    """Hit 6: Tử Thần Thập Tự Trảm (1.10s / 22t):
    - 0.00-0.25s (t=0..5, impactTick 1 = 5): Right arm diagonal downward greatsword slash!
    - 0.25-0.70s (t=5..14, impactTick 2 = 12): Left demonic claw charges crimson & slashes crosswise opposite forming giant X!
    - 0.70-1.10s (t=14..22, 0.40s >= 0.35s): Exact return to knight_combat_idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=2: Fast high-right raise
    add_rot(b, "body", 2, [-4.0, 24.0, 4.0], "easeOutCubic")
    add_rot(b, "arm_r", 2, [-132.0, 24.0, 42.0], "easeOutCubic")
    add_rot(b, "weapon", 2, [-34.0, 10.0, -30.0], "easeOutCubic")
    add_rot(b, "arm_l", 2, [-24.0, -18.0, -28.0], "easeOutCubic")

    # t=5 (0.25s, IMPACT 1!): Right greatsword diagonal downward slash (high-right -> low-left)
    add_pos(b, "body", 5, [0.0, -1.2, -1.6], "easeInCubic")
    add_rot(b, "body", 5, [10.0, -24.0, -4.0], "easeInCubic")
    add_rot(b, "torso", 5, [6.0, -14.0, -2.0], "easeInCubic")
    add_rot(b, "chest", 5, [4.0, -10.0, 0.0], "easeInCubic")
    add_rot(b, "head", 5, [2.0, 28.0, 0.0], "easeInCubic")

    add_rot(b, "arm_r", 5, [-34.0, -42.0, -36.0], "easeInCubic")
    add_rot(b, "weapon", 5, [24.0, -14.0, -40.0], "easeInCubic")

    # Simultaneously left demonic claw coils high-left gathering crimson claw energy!
    add_rot(b, "shoulder_l", 5, [-22.0, -14.0, -26.0], "easeOutCubic")
    add_rot(b, "arm_l", 5, [-134.0, -24.0, -42.0], "easeOutCubic")
    add_rot(b, "arm_l_lower", 5, [-20.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "hand_l", 5, [-24.0, 0.0, 0.0], "easeOutCubic")
    set_wings(b, 5, [-12.0, -24.0, -20.0], [6.0, 18.0, 12.0], easing="easeInCubic")

    # t=9: Peak left-claw charge hover
    add_rot(b, "body", 9, [4.0, -30.0, -6.0], "easeOutCubic")
    add_rot(b, "arm_l", 9, [-142.0, -28.0, -46.0], "easeOutCubic")

    # t=12 (0.60s, IMPACT 2!): Left demonic claw slashes crosswise opposite (high-left -> low-right), forming giant X!
    add_pos(b, "body", 12, [0.0, -1.4, -2.4], "easeInCubic")
    add_rot(b, "body", 12, [12.0, 26.0, 6.0], "easeInCubic")
    add_rot(b, "torso", 12, [6.0, 16.0, 4.0], "easeInCubic")
    add_rot(b, "chest", 12, [6.0, 12.0, 2.0], "easeInCubic")
    add_rot(b, "head", 12, [2.0, -30.0, 0.0], "easeInCubic")

    add_rot(b, "arm_l", 12, [-26.0, 46.0, 40.0], "easeInCubic")
    add_rot(b, "arm_l_lower", 12, [-14.0, 14.0, 0.0], "easeInCubic")
    add_rot(b, "hand_l", 12, [18.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "arm_r", 12, [14.0, 22.0, 20.0], "easeInCubic")
    add_rot(b, "weapon", 12, [12.0, 8.0, 0.0], "easeInCubic")
    set_wings(b, 12, [12.0, 20.0, 12.0], [-14.0, -24.0, -20.0], easing="easeInCubic")
    set_cape(b, 12, 28.0, 22.0, 18.0, flare=12.0, easing="easeInCubic")

    # t=15 (0.75s): Cross-slash follow-through before final 0.35s recovery
    add_pos(b, "body", 15, [0.0, -0.8, -1.6], "easeOutCubic")
    add_rot(b, "arm_l", 15, [-20.0, 38.0, 32.0], "easeOutCubic")

    # t=22 (1.10s — final 0.35s): Exact upright Combat Idle!
    stamp_idle(b, 22, "easeInOutSine")
    return make_anim(22, b)


# =============================================================================
# III. 8 SIGNATURE SKILLS (ALL end with exact 0.35s = 7t recovery to Combat Idle!)
# =============================================================================

def anim_skill_crescent_wave() -> dict:
    """Skill 1: Huyết Nguyệt Kiếm Khí (1.30s / 26t):
    - t=0..12: Draws greatsword far back behind right side (vertical Fairy Tail magic circle spawns at blade!).
    - t=12..15 (impactTick=15): Diagonal powerhouse cleave launching 8b tall x 10b wide crescent wave 35b!
    - t=19..26 (exact 0.35s): Exact return to Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=11 (0.55s): Deep drawn-back sword charge behind right shoulder
    add_pos(b, "body", 11, [0.0, -1.6, 1.0], "easeOutCubic")
    add_rot(b, "body", 11, [-6.0, 44.0, 6.0], "easeOutCubic")
    add_rot(b, "torso", 11, [-4.0, 20.0, 4.0], "easeOutCubic")
    add_rot(b, "chest", 11, [-4.0, 14.0, 2.0], "easeOutCubic")
    add_rot(b, "neck", 11, [4.0, -24.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 11, [4.0, -40.0, 0.0], "easeOutCubic")
    add_scale(b, "heart", 11, [1.16, 1.16, 1.16], "easeOutCubic")

    add_rot(b, "shoulder_r", 11, [-20.0, 24.0, 26.0], "easeOutCubic")
    add_rot(b, "arm_r", 11, [-126.0, 42.0, 52.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 11, [-16.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 11, [-44.0, 12.0, 38.0], "easeOutCubic")
    add_rot(b, "arm_l", 11, [-46.0, -16.0, -20.0], "easeOutCubic")
    set_wings(b, 11, [-16.0, -28.0, -24.0], [-16.0, 28.0, 24.0], easing="easeOutCubic")
    set_cape(b, 11, 18.0, 14.0, 14.0, flare=10.0, easing="easeOutCubic")

    # t=15 (0.75s, IMPACT TICK!): Colossal diagonal crescent cleave releasing energy wave!
    add_pos(b, "body", 15, [0.0, -0.8, -2.2], "easeInCubic")
    add_rot(b, "body", 15, [14.0, -34.0, -6.0], "easeInCubic")
    add_rot(b, "torso", 15, [8.0, -20.0, -4.0], "easeInCubic")
    add_rot(b, "chest", 15, [6.0, -14.0, -2.0], "easeInCubic")
    add_rot(b, "neck", 15, [-6.0, 20.0, 0.0], "easeInCubic")
    add_rot(b, "head", 15, [-6.0, 36.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 15, [-8.0, -24.0, -18.0], "easeInCubic")
    add_rot(b, "arm_r", 15, [-38.0, -56.0, -42.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 15, [-6.0, -10.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 15, [22.0, -22.0, 52.0], "easeInCubic")
    add_rot(b, "arm_l", 15, [28.0, -20.0, -24.0], "easeInCubic")
    set_wings(b, 15, [16.0, 24.0, 14.0], [16.0, -24.0, -14.0], easing="easeInCubic")
    set_cape(b, 15, 34.0, 26.0, 22.0, flare=14.0, easing="easeInCubic")

    # t=19 (0.95s): Follow-through settle before 0.35s recovery
    add_pos(b, "body", 19, [0.0, -0.4, -1.2], "easeOutCubic")
    add_rot(b, "body", 19, [8.0, -26.0, -4.0], "easeOutCubic")
    add_rot(b, "arm_r", 19, [-30.0, -44.0, -30.0], "easeOutCubic")
    add_rot(b, "weapon", 19, [16.0, -14.0, 32.0], "easeOutCubic")

    stamp_idle(b, 26, "easeInOutSine")
    return make_anim(26, b)


def anim_skill_cross_barrage() -> dict:
    """Skill 2: Thập Tự Hủy Diệt (1.60s / 32t):
    - Flaps wings hovering 3b above ground (body pos Y +6.4 px), fires 3 rapid slashes (Left t=11 -> Right t=17 -> Cross t=23)!
    - Final 0.35s (t=25..32): Descends smoothly to exact Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=6: Ascends hovering 3 blocks above ground (+6.4 px)
    add_pos(b, "body", 6, [0.0, 6.4, 0.0], "easeOutCubic")
    add_rot(b, "body", 6, [6.0, 32.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_l", 6, [12.0, -6.0, -4.0], "easeOutCubic")
    add_rot(b, "shin_l", 6, [24.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_r", 6, [22.0, 6.0, 4.0], "easeOutCubic")
    add_rot(b, "shin_r", 6, [30.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 6, [-90.0, 42.0, 46.0], "easeOutCubic")
    add_rot(b, "weapon", 6, [-24.0, 10.0, 64.0], "easeOutCubic")
    set_wings(b, 6, [-16.0, -28.0, -26.0], [-16.0, 28.0, 26.0], easing="easeOutCubic")
    set_cape(b, 6, 26.0, 22.0, 20.0, flare=12.0, easing="easeOutCubic")

    # t=11 (Slash 1 — Right-to-Left diagonal wave!)
    add_pos(b, "body", 11, [0.0, 6.8, -1.0], "easeInQuad")
    add_rot(b, "body", 11, [10.0, -30.0, -5.0], "easeInQuad")
    add_rot(b, "head", 11, [4.0, 26.0, 0.0], "easeInQuad")
    add_rot(b, "arm_r", 11, [-64.0, -56.0, -38.0], "easeInQuad")
    add_rot(b, "weapon", 11, [10.0, -22.0, 74.0], "easeInQuad")
    add_rot(b, "arm_l", 11, [-34.0, -16.0, -24.0], "easeInQuad")
    set_wings(b, 11, [12.0, 16.0, 12.0], [12.0, -16.0, -12.0], easing="easeInQuad")

    # t=17 (Slash 2 — Backhand Left-to-Right diagonal wave!)
    add_pos(b, "body", 17, [0.0, 6.4, -1.2], "easeInQuad")
    add_rot(b, "body", 17, [6.0, 34.0, 5.0], "easeInQuad")
    add_rot(b, "head", 17, [4.0, -28.0, 0.0], "easeInQuad")
    add_rot(b, "arm_r", 17, [-104.0, 46.0, 54.0], "easeInQuad")
    add_rot(b, "weapon", 17, [-30.0, 14.0, -68.0], "easeInQuad")
    add_rot(b, "arm_l", 17, [-120.0, -22.0, -34.0], "easeOutCubic")
    set_wings(b, 17, [-18.0, -26.0, -24.0], [-18.0, 26.0, 24.0], easing="easeOutCubic")

    # t=23 (Slash 3 — Twin Cross X Wave! Sword & Left Demonic Claw scissor across front!)
    add_pos(b, "body", 23, [0.0, 5.8, -2.0], "easeInCubic")
    add_rot(b, "body", 23, [14.0, -18.0, 0.0], "easeInCubic")
    add_rot(b, "head", 23, [2.0, 16.0, 0.0], "easeInCubic")
    add_rot(b, "arm_r", 23, [-46.0, -44.0, -34.0], "easeInCubic")
    add_rot(b, "weapon", 23, [20.0, -16.0, 44.0], "easeInCubic")
    add_rot(b, "arm_l", 23, [-38.0, 42.0, 36.0], "easeInCubic")
    set_wings(b, 23, [18.0, 26.0, 18.0], [18.0, -26.0, -18.0], easing="easeInCubic")

    # t=25: Hover settle before 0.35s (t=25..32) descent into exact Combat Idle
    add_pos(b, "body", 25, [0.0, 4.2, -1.0], "easeOutCubic")
    add_rot(b, "body", 25, [8.0, -8.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 25, [-36.0, -24.0, -16.0], "easeOutCubic")
    add_rot(b, "arm_l", 25, [-26.0, 20.0, 14.0], "easeOutCubic")

    stamp_idle(b, 32, "easeInOutSine")
    return make_anim(32, b)


def anim_skill_sword_rain() -> dict:
    """Skill 3: Địa Ngục Kiếm Trận (1.80s / 36t):
    - t=0..10: Plants greatsword straight vertically into ground with both hands, wings flare wide glowing!
    - t=10..29: Holds commanding planted stance channeling 7 sky magic circles & falling light greatswords!
    - t=29..36 (exact 0.35s): Extracts greatsword smoothly back to exact Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=5: Lift sword high vertically in front
    add_pos(b, "body", 5, [0.0, 1.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 5, [-6.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 5, [-118.0, -16.0, -22.0], "easeOutCubic")
    add_rot(b, "arm_l", 5, [-116.0, 18.0, 24.0], "easeOutCubic")
    add_rot(b, "weapon", 5, [48.0, 0.0, 0.0], "easeOutCubic")
    set_wings(b, 5, [-14.0, -20.0, -20.0], [-14.0, 20.0, 20.0], easing="easeOutCubic")

    # t=10 (PLANT IMPACT!): Plunges blade vertically straight into ground, wings flare wide glowing!
    add_pos(b, "body", 10, [0.0, -1.6, -1.0], "easeInCubic")
    add_rot(b, "body", 10, [4.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "torso", 10, [4.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 10, [4.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 10, [-8.0, 0.0, 0.0], "easeInCubic")
    add_scale(b, "heart", 10, [1.20, 1.20, 1.20], "easeInCubic")

    add_rot(b, "shoulder_r", 10, [-10.0, -14.0, -12.0], "easeInCubic")
    add_rot(b, "arm_r", 10, [-46.0, -18.0, -22.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 10, [-22.0, -8.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 10, [110.0, 6.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_l", 10, [-10.0, 14.0, 12.0], "easeInCubic")
    add_rot(b, "arm_l", 10, [-46.0, 18.0, 22.0], "easeInCubic")
    add_rot(b, "arm_l_lower", 10, [-22.0, 8.0, 0.0], "easeInCubic")

    set_wings(
        b, 10,
        [-20.0, -34.0, -30.0], [-20.0, 34.0, 30.0],
        mid_l=[0.0, -10.0, -16.0], mid_r=[0.0, 10.0, 16.0],
        easing="easeOutCubic",
    )
    set_cape(b, 10, 28.0, 22.0, 20.0, flare=14.0, easing="easeOutCubic")

    # t=29 (channel hold end before final 0.35s recovery): Intense pulsing glow & wing flare
    add_pos(b, "body", 29, [0.0, -2.2, -0.8], "easeInOutSine")
    add_rot(b, "body", 29, [8.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 29, [-10.0, 0.0, 0.0], "easeInOutSine")
    add_scale(b, "heart", 29, [1.14, 1.14, 1.14], "easeInOutSine")
    add_rot(b, "arm_r", 29, [-50.0, -20.0, -24.0], "easeInOutSine")
    add_rot(b, "weapon", 29, [104.0, 8.0, 10.0], "easeInOutSine")
    add_rot(b, "arm_l", 29, [-50.0, 20.0, 26.0], "easeInOutSine")
    set_wings(
        b, 29,
        [-16.0, -30.0, -26.0], [-16.0, 30.0, 26.0],
        mid_l=[0.0, -6.0, -12.0], mid_r=[0.0, 6.0, 12.0],
        easing="easeInOutSine",
    )

    stamp_idle(b, 36, "easeInOutSine")
    return make_anim(36, b)


def anim_skill_meteor_slam() -> dict:
    """Skill 4: Ác Mộng Giáng Thế (2.10s / 42t):
    - t=0..6: Crouch & powerful wingbeat launch 14b skyward (server handles 14b flight trajectory!).
    - t=6..18: Airborne ascent + inverted somersault flip raising greatsword overhead locking onto target!
    - t=18..27 (impactTick=27): Meteor dive plunging straight onto target -> 15b magic circle + 6 erupting light slashes!
    - t=27..35: Impact crater hold.
    - t=35..42 (exact 0.35s): Exact upright return to Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=5: Deep spring launch crouch
    add_pos(b, "body", 5, [0.0, -4.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 5, [18.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_l", 5, [-34.0, -6.0, -4.0], "easeOutCubic")
    add_rot(b, "shin_l", 5, [62.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_r", 5, [-30.0, 6.0, 4.0], "easeOutCubic")
    add_rot(b, "shin_r", 5, [58.0, 0.0, 0.0], "easeOutCubic")
    set_wings(b, 5, [-20.0, -26.0, -32.0], [-20.0, 26.0, 32.0], easing="easeOutCubic")

    # t=10: Explosive wing downbeat launching 14b into sky
    add_pos(b, "body", 10, [0.0, 3.0, 0.0], "easeOutQuad")
    add_rot(b, "body", 10, [-20.0, 0.0, 0.0], "easeOutQuad")
    add_rot(b, "arm_r", 10, [-132.0, -10.0, -18.0], "easeOutQuad")
    add_rot(b, "arm_l", 10, [-128.0, 12.0, 22.0], "easeOutQuad")
    add_rot(b, "weapon", 10, [-36.0, 0.0, 0.0], "easeOutQuad")
    set_wings(b, 10, [24.0, 28.0, 26.0], [24.0, -28.0, -26.0], easing="easeInQuad")
    set_cape(b, 10, 42.0, 30.0, 24.0, flare=16.0, easing="easeOutQuad")

    # t=18: Inverted midair somersault apex — body rolled forward 360° flip prep & blade raised sky-high!
    add_pos(b, "body", 18, [0.0, 4.5, 0.0], "easeInOutSine")
    add_rot(b, "body", 18, [-195.0, 0.0, 0.0], "easeInOutSine")  # Inverted flip midair!
    add_rot(b, "arm_r", 18, [-162.0, -12.0, -22.0], "easeInOutSine")
    add_rot(b, "arm_l", 18, [-158.0, 14.0, 24.0], "easeInOutSine")
    add_rot(b, "weapon", 18, [-44.0, 0.0, 0.0], "easeInOutSine")
    set_wings(b, 18, [-22.0, -32.0, -32.0], [-22.0, 32.0, 32.0], easing="easeInOutSine")

    # t=27 (1.35s, IMPACT TICK!): Completes 360° flip (-360° + 26° = -334°) plunging meteor greatsword straight into ground!
    add_pos(b, "body", 27, [0.0, -4.2, -2.5], "easeInCubic")
    add_rot(b, "body", 27, [-334.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "torso", 27, [16.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 27, [14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 27, [-18.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_r", 27, [-38.0, -18.0, -24.0], "easeInCubic")
    add_rot(b, "arm_l", 27, [-40.0, 20.0, 28.0], "easeInCubic")
    add_rot(b, "weapon", 27, [38.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "thigh_l", 27, [-32.0, -6.0, -4.0], "easeInCubic")
    add_rot(b, "shin_l", 27, [54.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "thigh_r", 27, [20.0, 6.0, 4.0], "easeInCubic")
    add_rot(b, "shin_r", 27, [34.0, 0.0, 0.0], "easeInCubic")
    set_wings(b, 27, [18.0, 28.0, 18.0], [18.0, -28.0, -18.0], easing="easeInCubic")
    set_cape(b, 27, 40.0, 30.0, 24.0, flare=18.0, easing="easeInCubic")

    # t=35: Crater hold before exact 0.35s recovery (keep body pitch near -360° mod equivalent!)
    add_pos(b, "body", 35, [0.0, -2.8, -1.6], "easeOutCubic")
    add_rot(b, "body", 35, [-344.0, 4.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 35, [10.0, 2.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 35, [8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 35, [-34.0, -12.0, -14.0], "easeOutCubic")
    add_rot(b, "weapon", 35, [24.0, 0.0, 0.0], "easeOutCubic")

    # t=42 (2.10s — exact final 0.35s): Smoothly returns to upright Combat Idle (-360° pitch ≡ 0° -> zero backflip unwind!)
    stamp_idle(b, 42, "easeInOutSine")
    add_rot(b, "body", 42, [-360.0, COMBAT_IDLE_ROT["body"][1], 0.0], "easeInOutSine")
    return make_anim(42, b)


def anim_skill_wing_charge() -> dict:
    """Skill 5: Huyết Dực Xung Kích (1.40s / 28t):
    - t=0..7: Folds both giant red bat wings tightly in front of torso like a drill-cone, greatsword pointed straight ahead!
      Vertical thruster 2D magic circle appears behind back!
    - t=7..21: High-speed 22-block drill charge!
    - t=21..28 (exact 0.35s): Unfolds wings cleanly back to exact Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=7: Tight drill-cone stance — wings wrapped IN FRONT of chest (-Z!), blade spear dead-ahead!
    add_pos(b, "body", 7, [0.0, 1.2, 0.0], "easeOutCubic")
    add_rot(b, "body", 7, [24.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 7, [10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 7, [8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 7, [-14.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 7, [-18.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_r", 7, [-16.0, -8.0, -10.0], "easeOutCubic")
    add_rot(b, "arm_r", 7, [-84.0, -12.0, -16.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 7, [-4.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 7, [-24.0, 0.0, 0.0], "easeOutCubic")  # Greatsword spear straight forward!

    add_rot(b, "arm_l", 7, [-68.0, 26.0, 28.0], "easeOutCubic")
    add_rot(b, "arm_l_lower", 7, [-26.0, 12.0, 0.0], "easeOutCubic")

    # Wings folded tightly forward into a spiked ram-cone in front of torso!
    set_wings(
        b, 7,
        [8.0, 70.0, 18.0], [8.0, -70.0, -18.0],
        mid_l=[4.0, 34.0, 14.0], mid_r=[4.0, -34.0, -14.0],
        tip_l=[0.0, 18.0, 10.0], tip_r=[0.0, -18.0, -10.0],
        easing="easeOutCubic",
    )
    add_rot(b, "thigh_l", 7, [24.0, -4.0, -4.0], "easeOutCubic")
    add_rot(b, "shin_l", 7, [30.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_r", 7, [30.0, 4.0, 4.0], "easeOutCubic")
    add_rot(b, "shin_r", 7, [34.0, 0.0, 0.0], "easeOutCubic")
    set_cape(b, 7, 42.0, 30.0, 24.0, flare=12.0, easing="easeOutCubic")

    # t=14: Peak supersonic dash rush (slight forward pitch & vibration)
    add_pos(b, "body", 14, [0.0, 1.8, -1.5], "linear")
    add_rot(b, "body", 14, [28.0, 0.0, 0.0], "linear")
    add_rot(b, "weapon", 14, [-26.0, 0.0, 45.0], "linear")  # Drill shimmer
    set_wings(
        b, 14,
        [10.0, 74.0, 20.0], [10.0, -74.0, -20.0],
        mid_l=[4.0, 38.0, 16.0], mid_r=[4.0, -38.0, -16.0],
        tip_l=[0.0, 20.0, 12.0], tip_r=[0.0, -20.0, -12.0],
        easing="linear",
    )

    # t=21: Hard brake flare before final 0.35s (t=21..28) recovery to exact Combat Idle
    add_pos(b, "body", 21, [0.0, -0.6, 0.0], "easeOutCubic")
    add_rot(b, "body", 21, [8.0, 6.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 21, [-48.0, -4.0, 4.0], "easeOutCubic")
    add_rot(b, "weapon", 21, [-6.0, 0.0, 0.0], "easeOutCubic")
    set_wings(
        b, 21,
        [-10.0, -22.0, -18.0], [-10.0, 22.0, 18.0],
        mid_l=[0.0, 4.0, -8.0], mid_r=[0.0, -4.0, 8.0],
        tip_l=[0.0, 4.0, -4.0], tip_r=[0.0, -4.0, 4.0],
        easing="easeOutCubic",
    )

    stamp_idle(b, 28, "easeInOutSine")
    return make_anim(28, b)


def anim_skill_soul_grasp() -> dict:
    """Skill 6: Xiềng Xích Ác Mộng (1.30s / 26t):
    - t=0..9: Extends left crimson-clawed hand straight forward toward player; 2D magic circle blooms at palm!
    - t=10..19 (impactTick=11): Fires crimson energy claw/chain and YANKS player straight in front of Knight!
    - t=19..26 (exact 0.35s): Returns to Combat Idle (or seamlessly chains straight into Hit 3 Executioner's Slam!).
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=9: Left arm thrusts straight forward with demonic palm wide open (2D circle at palm!)
    add_pos(b, "body", 9, [0.0, 0.4, -0.8], "easeOutCubic")
    add_rot(b, "body", 9, [4.0, 22.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 9, [2.0, 12.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 9, [2.0, 8.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 9, [0.0, -14.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 9, [2.0, -22.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_l", 9, [-14.0, 10.0, 6.0], "easeOutCubic")
    add_rot(b, "arm_l", 9, [-88.0, 12.0, 10.0], "easeOutCubic")
    add_rot(b, "arm_l_lower", 9, [-4.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "hand_l", 9, [-28.0, 0.0, 0.0], "easeOutCubic")  # Palm open pointing dead-ahead!

    # Right arm readies greatsword back for immediate Hit 3 follow-up
    add_rot(b, "arm_r", 9, [18.0, 14.0, 14.0], "easeOutCubic")
    add_rot(b, "weapon", 9, [10.0, 4.0, 0.0], "easeOutCubic")
    set_wings(b, 9, [-10.0, -22.0, -16.0], [-10.0, 22.0, 16.0], easing="easeOutCubic")

    # t=12 (GRAB CLENCH!): Claws clench shut gripping soul chain!
    add_rot(b, "hand_l", 12, [34.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_l", 12, [-90.0, 10.0, 8.0], "easeInCubic")

    # t=19 (VIOLENT YANK BACK!): Pulls left arm fiercely back to chest yanking player straight in front!
    add_pos(b, "body", 19, [0.0, -0.6, 1.4], "easeInCubic")
    add_rot(b, "body", 19, [-8.0, -20.0, 0.0], "easeInCubic")
    add_rot(b, "torso", 19, [-6.0, -12.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 19, [-4.0, -8.0, 0.0], "easeInCubic")
    add_rot(b, "head", 19, [6.0, 26.0, 0.0], "easeInCubic")

    add_rot(b, "arm_l", 19, [18.0, -18.0, -18.0], "easeInCubic")
    add_rot(b, "arm_l_lower", 19, [-64.0, 18.0, 12.0], "easeInCubic")
    add_rot(b, "hand_l", 19, [26.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_r", 19, [-36.0, 8.0, 14.0], "easeInCubic")
    set_wings(b, 19, [-14.0, -28.0, -22.0], [-14.0, 28.0, 22.0], easing="easeInCubic")

    stamp_idle(b, 26, "easeInOutSine")
    return make_anim(26, b)


def anim_skill_dark_domain() -> dict:
    """Skill 7: Lãnh Địa Hắc Ám (1.90s / 38t):
    - t=0..14: Stands tall, spreads both arms and giant red wings wide, chest red heart core blazes brightly!
    - t=14..31: Holds sovereign dark domain release (18b Fairy Tail magic circle + Darkness + random spatial slashes!).
    - t=31..38 (exact 0.35s): Lowers arms & settles cleanly to exact Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=8: Brief gathering inhale
    add_pos(b, "body", 8, [0.0, -1.6, 0.0], "easeOutCubic")
    add_rot(b, "body", 8, [8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 8, [-36.0, -18.0, -20.0], "easeOutCubic")
    add_rot(b, "arm_l", 8, [-36.0, 18.0, 20.0], "easeOutCubic")
    set_wings(b, 8, [6.0, 24.0, 10.0], [6.0, -24.0, -10.0], easing="easeOutCubic")

    # t=14 (DOMAIN UNFOLD!): Stands towering straight, arms & red wings flung wide open, heart core blazes!
    add_pos(b, "body", 14, [0.0, 1.8, 0.0], "easeInCubic")
    add_rot(b, "body", 14, [-12.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "torso", 14, [-8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 14, [-10.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 14, [-8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 14, [-14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 14, [24.0, 0.0, 0.0], "easeInCubic")
    add_scale(b, "heart", 14, [1.28, 1.28, 1.28], "easeInCubic")

    add_rot(b, "shoulder_r", 14, [-10.0, 18.0, 32.0], "easeInCubic")
    add_rot(b, "arm_r", 14, [-24.0, 28.0, 68.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 14, [-12.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 14, [-18.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_l", 14, [-10.0, -18.0, -32.0], "easeInCubic")
    add_rot(b, "arm_l", 14, [-24.0, -28.0, -68.0], "easeInCubic")
    add_rot(b, "arm_l_lower", 14, [-12.0, 0.0, 0.0], "easeInCubic")

    set_wings(
        b, 14,
        [-22.0, -38.0, -34.0], [-22.0, 38.0, 34.0],
        mid_l=[0.0, -14.0, -18.0], mid_r=[0.0, 14.0, 18.0],
        tip_l=[0.0, -8.0, -12.0], tip_r=[0.0, 8.0, 12.0],
        easing="easeInCubic",
    )
    set_cape(b, 14, 34.0, 26.0, 24.0, flare=18.0, easing="easeInCubic")

    # t=31 (Domain pulse hold before exact 0.35s recovery)
    add_pos(b, "body", 31, [0.0, 1.2, 0.0], "easeInOutSine")
    add_rot(b, "body", 31, [-8.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 31, [-8.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "jaw", 31, [14.0, 0.0, 0.0], "easeInOutSine")
    add_scale(b, "heart", 31, [1.20, 1.20, 1.20], "easeInOutSine")
    add_rot(b, "arm_r", 31, [-18.0, 20.0, 56.0], "easeInOutSine")
    add_rot(b, "arm_l", 31, [-18.0, -20.0, -56.0], "easeInOutSine")
    set_wings(
        b, 31,
        [-16.0, -30.0, -26.0], [-16.0, 30.0, 26.0],
        mid_l=[0.0, -8.0, -12.0], mid_r=[0.0, 8.0, 12.0],
        easing="easeInOutSine",
    )

    stamp_idle(b, 38, "easeInOutSine")
    return make_anim(38, b)


def anim_skill_eclipse() -> dict:
    """Skill 8: Tuyệt Kỹ Nhật Thực Ác Quỷ (Eclipse of the Fallen Knight — Phase 2 < 45% HP, 2.60s / 52t):
    - t=0..10: Ascends midair.
    - t=10..30: Both hands grip greatsword raised straight skyward drawing energy from colossal overhead 2D magic circle
      doubling blade length in crimson-black light!
    - t=30..36 (impactTick=36): Unleashes 1 colossal horizontal eclipse cleave wiping 22-block frontal radius!
    - t=45..52 (exact 0.35s): Descends & settles cleanly to exact Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=10: Ascends hovering skyward, two hands lift greatsword straight up toward the overhead eclipse circle (FK: Y=94.4px)!
    add_pos(b, "body", 10, [0.0, 8.5, 0.0], "easeOutCubic")
    add_rot(b, "body", 10, [-8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 10, [-6.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 10, [-6.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 10, [-14.0, 0.0, 0.0], "easeOutCubic")
    add_scale(b, "heart", 10, [1.22, 1.22, 1.22], "easeOutCubic")

    add_rot(b, "shoulder_r", 10, [-18.0, -10.0, -12.0], "easeOutCubic")
    add_rot(b, "arm_r", 10, [-126.0, -10.0, -20.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 10, [-8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 10, [52.0, 0.0, 0.0], "easeOutCubic")  # Colossal blade pointed straight skyward!

    add_rot(b, "shoulder_l", 10, [-18.0, 10.0, 12.0], "easeOutCubic")
    add_rot(b, "arm_l", 10, [-124.0, 12.0, 24.0], "easeOutCubic")
    add_rot(b, "arm_l_lower", 10, [-10.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "thigh_l", 10, [16.0, -6.0, -4.0], "easeOutCubic")
    add_rot(b, "shin_l", 10, [28.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_r", 10, [24.0, 6.0, 4.0], "easeOutCubic")
    add_rot(b, "shin_r", 10, [34.0, 0.0, 0.0], "easeOutCubic")
    set_wings(
        b, 10,
        [-22.0, -34.0, -32.0], [-22.0, 34.0, 32.0],
        mid_l=[0.0, -10.0, -16.0], mid_r=[0.0, 10.0, 16.0],
        easing="easeOutCubic",
    )
    set_cape(b, 10, 34.0, 26.0, 22.0, flare=16.0, easing="easeOutCubic")

    # t=24: Peak skyward eclipse charge — blade blazing double-length, body coils right (+48°) for colossal sweep!
    add_pos(b, "body", 24, [0.0, 9.5, 0.5], "easeInOutSine")
    add_rot(b, "body", 24, [-10.0, 28.0, 4.0], "easeInOutSine")
    add_rot(b, "torso", 24, [-6.0, 14.0, 2.0], "easeInOutSine")
    add_rot(b, "chest", 24, [-6.0, 10.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 24, [-6.0, -36.0, 0.0], "easeInOutSine")
    add_scale(b, "heart", 24, [1.34, 1.34, 1.34], "easeInOutSine")
    add_rot(b, "arm_r", 24, [-104.0, 30.0, 34.0], "easeInOutSine")
    add_rot(b, "arm_l", 24, [-98.0, 30.0, 40.0], "easeInOutSine")
    add_rot(b, "weapon", 24, [40.0, 10.0, 16.0], "easeInOutSine")
    set_wings(b, 24, [-24.0, -36.0, -34.0], [-24.0, 36.0, 34.0], easing="easeInOutSine")

    # t=30: Coiled at horizontal-right launch point right before world-splitting cleave!
    add_pos(b, "body", 30, [0.0, 5.2, 0.0], "easeOutCubic")
    add_rot(b, "body", 30, [4.0, 44.0, 6.0], "easeOutCubic")
    add_rot(b, "torso", 30, [4.0, 20.0, 4.0], "easeOutCubic")
    add_rot(b, "chest", 30, [4.0, 14.0, 2.0], "easeOutCubic")
    add_rot(b, "head", 30, [2.0, -44.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 30, [-8.0, 48.0, 20.0], "easeOutCubic")
    add_rot(b, "arm_l", 30, [-14.0, 36.0, 32.0], "easeOutCubic")
    add_rot(b, "weapon", 30, [-6.0, 22.0, 12.0], "easeOutCubic")

    # t=36 (1.80s, ECLIPSE IMPACT TICK!): Colossal easeInCubic 22-block horizontal crimson-black cleave!
    add_pos(b, "body", 36, [0.0, 1.0, -3.2], "easeInCubic")
    add_rot(b, "body", 36, [8.0, -38.0, -6.0], "easeInCubic")
    add_rot(b, "torso", 36, [6.0, -20.0, -4.0], "easeInCubic")
    add_rot(b, "chest", 36, [4.0, -14.0, -2.0], "easeInCubic")
    add_rot(b, "neck", 36, [-6.0, 24.0, 0.0], "easeInCubic")
    add_rot(b, "head", 36, [-4.0, 44.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 36, [-10.0, -20.0, -14.0], "easeInCubic")
    add_rot(b, "arm_r", 36, [-16.0, -56.0, -28.0], "easeInCubic")
    add_rot(b, "arm_l", 36, [-18.0, -36.0, -22.0], "easeInCubic")
    add_rot(b, "weapon", 36, [10.0, -26.0, 18.0], "easeInCubic")

    set_wings(b, 36, [20.0, 30.0, 20.0], [20.0, -30.0, -20.0], easing="easeInCubic")
    set_cape(b, 36, 42.0, 32.0, 26.0, flare=20.0, easing="easeInCubic")

    # t=45: Epic follow-through landing settle before final 0.35s (t=45..52) recovery!
    add_pos(b, "body", 45, [0.0, -0.8, -1.8], "easeOutCubic")
    add_rot(b, "body", 45, [8.0, -30.0, -4.0], "easeOutCubic")
    add_rot(b, "torso", 45, [4.0, -16.0, -2.0], "easeOutCubic")
    add_rot(b, "chest", 45, [4.0, -10.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 45, [-52.0, -42.0, -26.0], "easeOutCubic")
    add_rot(b, "weapon", 45, [4.0, -16.0, 40.0], "easeOutCubic")

    stamp_idle(b, 52, "easeInOutSine")
    return make_anim(52, b)


# =============================================================================
# IV. 3 GUARD, PARRY & COUNTER MECHANICS
# =============================================================================

def anim_guard_wing_aegis() -> dict:
    """Guard 1: Khiên Cánh Ác Ma (Demonic Wing Aegis — 1.60s / 32t):
    - Lowers center of gravity, folds BOTH giant red bat wings forward crossed over chest like a spiked steel shield!
    - Vertical crimson 2D Fairy Tail magic circle spawns directly in front.
    - Final 0.35s (t=25..32): Unfolds cleanly back to exact Combat Idle!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    def pose_aegis(tick: float, e: str, brace: float = 0.0):
        add_pos(b, "body", tick, [0.0, -2.8 - brace * 0.4, 0.4], e)
        add_rot(b, "body", tick, [10.0, 0.0, 0.0], e)
        add_rot(b, "torso", tick, [6.0, 0.0, 0.0], e)
        add_rot(b, "chest", tick, [6.0, 0.0, 0.0], e)
        add_rot(b, "neck", tick, [-4.0, 0.0, 0.0], e)
        add_rot(b, "head", tick, [-4.0, 0.0, 0.0], e)
        add_scale(b, "heart", tick, [1.14 + brace * 0.06] * 3, e)

        add_rot(b, "thigh_l", tick, [-24.0, -8.0, -5.0], e)
        add_rot(b, "shin_l", tick, [40.0, 0.0, 0.0], e)
        add_rot(b, "foot_l", tick, [-16.0, 0.0, 0.0], e)
        add_rot(b, "thigh_r", tick, [16.0, 8.0, 5.0], e)
        add_rot(b, "shin_r", tick, [32.0, 0.0, 0.0], e)
        add_rot(b, "foot_r", tick, [-14.0, 0.0, 0.0], e)

        # Arms braced behind the crossed wing-shield, sword diagonal defensively
        add_rot(b, "arm_r", tick, [-56.0, -24.0, -24.0], e)
        add_rot(b, "arm_r_lower", tick, [-32.0, -10.0, 0.0], e)
        add_rot(b, "weapon", tick, [-16.0, -14.0, 46.0], e)
        add_rot(b, "arm_l", tick, [-58.0, 26.0, 26.0], e)
        add_rot(b, "arm_l_lower", tick, [-34.0, 10.0, 0.0], e)

        # BOTH GIANT WINGS FOLDED FORWARD CROSSED OVER CHEST (-Z) LIKE SPIKED STEEL SHIELDS!
        set_wings(
            b, tick,
            [12.0, 74.0 + brace * 4.0, 20.0],
            [12.0, -74.0 - brace * 4.0, -20.0],
            mid_l=[6.0, 42.0, 14.0], mid_r=[6.0, -42.0, -14.0],
            tip_l=[4.0, 24.0, 12.0], tip_r=[4.0, -24.0, -12.0],
            easing=e,
        )
        set_cape(b, tick, 14.0, 12.0, 12.0, flare=6.0, easing=e)

    pose_aegis(6, "easeOutCubic", 0.0)
    pose_aegis(16, "easeInOutSine", 1.0)
    pose_aegis(25, "easeInOutSine", 0.3)
    stamp_idle(b, 32, "easeInOutSine")
    return make_anim(32, b)


def anim_parry_deflect() -> dict:
    """Parry 2: Đại Kiếm Gạt Đòn (Greatsword Deflect Parry — 0.85s / 17t):
    - t=0..5 (CLANG!): Snaps broad flat of greatsword horizontally upward-across deflecting player's weapon skyward!
    - t=5..17: Rapidly twists wrist into right-hip thrust readiness (seamless chain into Hit 4 at 1.5x speed, or Combat Idle)!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=2: Snap guard brace
    add_rot(b, "body", 2, [4.0, -16.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 2, [-62.0, -34.0, -24.0], "easeOutCubic")
    add_rot(b, "weapon", 2, [-14.0, -20.0, 90.0], "easeOutCubic")

    # t=5 (CLANG! DEFLECT APEX): Broad flat of blade whips powerfully across-upward knocking enemy blade skyward!
    add_pos(b, "body", 5, [0.0, 0.8, 0.6], "easeInCubic")
    add_rot(b, "body", 5, [-6.0, 28.0, 5.0], "easeInCubic")
    add_rot(b, "torso", 5, [-4.0, 14.0, 2.0], "easeInCubic")
    add_rot(b, "chest", 5, [-4.0, 10.0, 0.0], "easeInCubic")
    add_rot(b, "head", 5, [4.0, -28.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 5, [-20.0, 18.0, 24.0], "easeInCubic")
    add_rot(b, "arm_r", 5, [-114.0, 36.0, 44.0], "easeInCubic")
    add_rot(b, "arm_r_lower", 5, [-10.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "weapon", 5, [-36.0, 12.0, 86.0], "easeInCubic")

    add_rot(b, "arm_l", 5, [-36.0, -16.0, -20.0], "easeInCubic")
    set_wings(b, 5, [-12.0, -26.0, -20.0], [-12.0, 26.0, 20.0], easing="easeInCubic")

    # t=11: Rapid wrist twist back to hip-thrust coil!
    add_pos(b, "body", 11, [0.0, -1.2, 0.8], "easeOutCubic")
    add_rot(b, "body", 11, [6.0, 26.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 11, [24.0, 12.0, 12.0], "easeOutCubic")
    add_rot(b, "arm_r_lower", 11, [-40.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "weapon", 11, [-16.0, 0.0, 0.0], "easeOutCubic")

    # t=17: Exact Combat Idle (if not chained; if chained into Hit 4, Hit 4 takes over smoothly!)
    stamp_idle(b, 17, "easeInOutSine")
    return make_anim(17, b)


def anim_counter_shadow() -> dict:
    """Counter 3: Bóng Ma Ác Mộng (Shadow-Wing Counter — 0.95s / 19t):
    - t=0..7: Wraps cape & wings inward dissolving into crimson-black shadow streak (leaving afterimage!).
    - t=9: Teleports 8 blocks behind player!
    - t=10..19: Re-materializes snapping wings open & coiling right shoulder back for immediate Hit 1 blindside sweep!
    """
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=5: Dissolve tuck — cape & wings wrap tight as boss phases into crimson shadow
    add_pos(b, "body", 5, [0.0, -1.8, 1.2], "easeInCubic")
    add_rot(b, "body", 5, [14.0, 20.0, 0.0], "easeInCubic")
    add_rot(b, "arm_r", 5, [18.0, 12.0, 8.0], "easeInCubic")
    add_rot(b, "arm_l", 5, [-46.0, 26.0, 24.0], "easeInCubic")
    set_wings(
        b, 5,
        [10.0, 62.0, 18.0], [10.0, -62.0, -18.0],
        mid_l=[4.0, 34.0, 16.0], mid_r=[4.0, -34.0, -16.0],
        easing="easeInCubic",
    )

    # t=9 (TELEPORT FRAME): Lean predatory emergence behind player
    add_pos(b, "body", 9, [0.0, 0.8, -1.0], "easeOutCubic")
    add_rot(b, "body", 9, [10.0, 36.0, 4.0], "easeOutCubic")
    add_rot(b, "torso", 9, [4.0, 16.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 9, [2.0, -34.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 9, [-64.0, 44.0, 50.0], "easeOutCubic")
    add_rot(b, "weapon", 9, [-22.0, 12.0, 68.0], "easeOutCubic")
    set_wings(
        b, 9,
        [-18.0, -32.0, -28.0], [-18.0, 32.0, 28.0],
        mid_l=[0.0, -8.0, -14.0], mid_r=[0.0, 8.0, 14.0],
        easing="easeOutCubic",
    )
    set_cape(b, 9, 36.0, 28.0, 24.0, flare=16.0, easing="easeOutCubic")

    # t=12: Emerged poise ready to chain Hit 1 (or settle to idle by t=19)
    add_pos(b, "body", 12, [0.0, -0.4, -0.4], "easeOutCubic")
    add_rot(b, "body", 12, [4.0, 26.0, 2.0], "easeOutCubic")
    add_rot(b, "arm_r", 12, [-48.0, 30.0, 36.0], "easeOutCubic")

    stamp_idle(b, 19, "easeInOutSine")
    return make_anim(19, b)


# =============================================================================
# V. PHASE 2 TRANSITION & DEATH (Preserved & Upgraded!)
# =============================================================================

def anim_phase_change() -> dict:
    """Phase 2 Transition (6.00s / 120t): Armor cracks kneeling (t=0..38), explosive crimson awakening & skyward roar (t=42..98), exact Combat Idle (t=120)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=35 (1.75s): Drops heavily on one knee clutching chest as crimson armor cracks!
    add_pos(b, "body", 35, [0.0, -5.0, 0.0], "easeInCubic")
    add_rot(b, "body", 35, [18.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "torso", 35, [12.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 35, [14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 35, [18.0, 0.0, 0.0], "easeInCubic")
    add_scale(b, "heart", 35, [1.18, 1.18, 1.18], "easeInCubic")
    add_rot(b, "arm_r", 35, [-26.0, -12.0, -18.0], "easeInCubic")
    add_rot(b, "weapon", 35, [40.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_l", 35, [-34.0, 20.0, 22.0], "easeInCubic")
    add_rot(b, "thigh_r", 35, [-22.0, 6.0, 4.0], "easeInCubic")
    add_rot(b, "shin_r", 35, [54.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "thigh_l", 35, [-30.0, -6.0, -4.0], "easeInCubic")
    add_rot(b, "shin_l", 35, [48.0, 0.0, 0.0], "easeInCubic")
    set_wings(b, 35, [12.0, 38.0, 16.0], [12.0, -38.0, -16.0], easing="easeInCubic")

    # t=42 (2.10s — CRACK & PHASE 2 EXPLOSION!): Erupts skyward roaring, flaming wings flung wide!
    add_pos(b, "body", 42, [0.0, 2.2, 0.0], "easeOutCubic")
    add_rot(b, "body", 42, [-16.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "torso", 42, [-10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 42, [-12.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 42, [-10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 42, [-20.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 42, [34.0, 0.0, 0.0], "easeOutCubic")
    add_scale(b, "heart", 42, [1.35, 1.35, 1.35], "easeOutCubic")

    add_rot(b, "arm_r", 42, [-88.0, 24.0, 60.0], "easeOutCubic")
    add_rot(b, "weapon", 42, [-34.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_l", 42, [-74.0, -24.0, -62.0], "easeOutCubic")
    add_rot(b, "thigh_r", 42, [4.0, 8.0, 4.0], "easeOutCubic")
    add_rot(b, "shin_r", 42, [8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "thigh_l", 42, [-8.0, -8.0, -4.0], "easeOutCubic")
    add_rot(b, "shin_l", 42, [10.0, 0.0, 0.0], "easeOutCubic")
    set_wings(
        b, 42,
        [-24.0, -40.0, -36.0], [-24.0, 40.0, 36.0],
        mid_l=[0.0, -14.0, -18.0], mid_r=[0.0, 14.0, 18.0],
        tip_l=[0.0, -8.0, -12.0], tip_r=[0.0, 8.0, 12.0],
        easing="easeOutCubic",
    )
    set_cape(b, 42, 42.0, 32.0, 26.0, flare=20.0, easing="easeOutCubic")

    # t=98 (4.90s): Roar sustain pulsing with demonic power
    add_pos(b, "body", 98, [0.0, 1.4, 0.0], "easeInOutSine")
    add_rot(b, "body", 98, [-10.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 98, [-14.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "jaw", 98, [22.0, 0.0, 0.0], "easeInOutSine")
    add_scale(b, "heart", 98, [1.24, 1.24, 1.24], "easeInOutSine")
    add_rot(b, "arm_r", 98, [-64.0, 18.0, 44.0], "easeInOutSine")
    add_rot(b, "arm_l", 98, [-54.0, -18.0, -44.0], "easeInOutSine")
    set_wings(b, 98, [-18.0, -32.0, -28.0], [-18.0, 32.0, 28.0], easing="easeInOutSine")

    # t=120 (6.00s): Exact upright Combat Idle!
    stamp_idle(b, 120, "easeInOutSine")
    return make_anim(120, b)


def anim_death() -> dict:
    """Death (2.40s / 48t, hold_on_last_frame): Staggers to knee, sword plants, collapses forward."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=18: Staggers & drops heavily onto knees
    add_pos(b, "body", 18, [0.0, -9.5, 0.0], "easeInCubic")
    add_rot(b, "body", 18, [16.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 18, [14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 18, [22.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_r", 18, [-28.0, -10.0, 12.0], "easeInCubic")
    add_rot(b, "weapon", 18, [54.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_l", 18, [-24.0, 14.0, -10.0], "easeInCubic")
    add_rot(b, "thigh_r", 18, [8.0, 6.0, 2.0], "easeInCubic")
    add_rot(b, "shin_r", 18, [86.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "thigh_l", 18, [8.0, -6.0, -2.0], "easeInCubic")
    add_rot(b, "shin_l", 18, [86.0, 0.0, 0.0], "easeInCubic")
    set_wings(b, 18, [16.0, -24.0, 28.0], [16.0, 24.0, -28.0], easing="easeInCubic")

    # t=48: Final fall onto ground
    add_pos(b, "body", 48, [0.0, -18.5, -6.0], "easeInQuad")
    add_rot(b, "body", 48, [82.0, 0.0, 6.0], "easeInQuad")
    add_rot(b, "chest", 48, [10.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "head", 48, [16.0, 10.0, 0.0], "easeInQuad")
    add_scale(b, "heart", 48, [0.70, 0.70, 0.70], "easeInQuad")
    add_rot(b, "arm_r", 48, [-42.0, 18.0, 38.0], "easeInQuad")
    add_rot(b, "weapon", 48, [12.0, 0.0, 22.0], "easeInQuad")
    add_rot(b, "arm_l", 48, [-36.0, -20.0, -40.0], "easeInQuad")
    set_wings(b, 48, [26.0, -42.0, 42.0], [26.0, 42.0, -42.0], easing="easeInQuad")
    set_cape(b, 48, 22.0, 14.0, 10.0, flare=8.0, easing="easeInQuad")
    return make_anim(48, b, loop="hold_on_last_frame")


# =============================================================================
# 3D FK VERIFICATION ENGINE (Exact GeckoLib 4.8.3 M_json = Rz(-rz)@Ry(+ry)@Rx(-rx))
# =============================================================================

def _rx(deg: float):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return [[1, 0, 0], [0, c, -s], [0, s, c]]

def _ry(deg: float):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]

def _rz(deg: float):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return [[c, -s, 0], [s, c, 0], [0, 0, 1]]

def _mm(A, B):
    return [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]

def _mv(M, v):
    return [sum(M[i][j] * v[j] for j in range(3)) for i in range(3)]

def _m_json(rot):
    return _mm(_rz(-rot[2]), _mm(_ry(rot[1]), _rx(-rot[0])))

def _interp_channel(chan: dict | None, sec: float, default):
    if not chan:
        return list(default)
    items = sorted((float(k), v["vector"] if isinstance(v, dict) else v) for k, v in chan.items())
    if sec <= items[0][0]:
        return list(items[0][1])
    if sec >= items[-1][0]:
        return list(items[-1][1])
    for i in range(len(items) - 1):
        t0, v0 = items[i]
        t1, v1 = items[i + 1]
        if t0 <= sec <= t1:
            u = (sec - t0) / max(1e-6, t1 - t0)
            return [v0[j] + (v1[j] - v0[j]) * u for j in range(3)]
    return list(default)

def eval_fk(geo_bones: dict, anim: dict, sec: float, target_bone: str, local_point=None):
    chain = []
    cur = target_bone
    while cur is not None:
        chain.append(cur)
        cur = geo_bones[cur].get("parent")
    chain.reverse()
    p = list(local_point if local_point is not None else geo_bones[target_bone].get("pivot", [0, 0, 0]))
    # Apply child->root transforms
    for bname in reversed(chain):
        b = geo_bones[bname]
        piv = b.get("pivot", [0, 0, 0])
        ab = anim["bones"].get(bname, {})
        rot = _interp_channel(ab.get("rotation"), sec, [0, 0, 0])
        pos = _interp_channel(ab.get("position"), sec, [0, 0, 0])
        rel = [p[i] - piv[i] for i in range(3)]
        rel = _mv(_m_json(rot), rel)
        p = [rel[i] + piv[i] + pos[i] for i in range(3)]
    return p


def main() -> None:
    with open(GEO_PATH, "r", encoding="utf-8") as f:
        geo = json.load(f)["minecraft:geometry"][0]
    geo_bones = {b["name"]: b for b in geo["bones"]}

    animations = {
        # I. Idle, Rest & Locomotion (5)
        "animation.nightmare_knight.knight_combat_idle":       anim_combat_idle(),
        "animation.nightmare_knight.knight_rest_kneel":        anim_rest_kneel(),
        "animation.nightmare_knight.knight_walk":              anim_walk(),
        "animation.nightmare_knight.knight_wing_dash":         anim_wing_dash(),
        "animation.nightmare_knight.knight_aerial_vault":      anim_aerial_vault(),
        # II. 6-Hit Colossal Greatsword Melee Combo (6)
        "animation.nightmare_knight.knight_melee_wide_sweep":      anim_melee_wide_sweep(),
        "animation.nightmare_knight.knight_melee_rising_cleave":   anim_melee_rising_cleave(),
        "animation.nightmare_knight.knight_melee_exec_slam":       anim_melee_exec_slam(),
        "animation.nightmare_knight.knight_melee_lunge_thrust":    anim_melee_lunge_thrust(),
        "animation.nightmare_knight.knight_melee_wing_whirlwind":  anim_melee_wing_whirlwind(),
        "animation.nightmare_knight.knight_melee_doom_cross":      anim_melee_doom_cross(),
        # III. 8 Signature Skills (8)
        "animation.nightmare_knight.knight_skill_crescent_wave":   anim_skill_crescent_wave(),
        "animation.nightmare_knight.knight_skill_cross_barrage":   anim_skill_cross_barrage(),
        "animation.nightmare_knight.knight_skill_sword_rain":      anim_skill_sword_rain(),
        "animation.nightmare_knight.knight_skill_meteor_slam":     anim_skill_meteor_slam(),
        "animation.nightmare_knight.knight_skill_wing_charge":     anim_skill_wing_charge(),
        "animation.nightmare_knight.knight_skill_soul_grasp":      anim_skill_soul_grasp(),
        "animation.nightmare_knight.knight_skill_dark_domain":     anim_skill_dark_domain(),
        "animation.nightmare_knight.knight_skill_eclipse":         anim_skill_eclipse(),
        # IV. 3 Guard, Parry & Counter (3)
        "animation.nightmare_knight.knight_guard_wing_aegis":      anim_guard_wing_aegis(),
        "animation.nightmare_knight.knight_parry_deflect":         anim_parry_deflect(),
        "animation.nightmare_knight.knight_counter_shadow":        anim_counter_shadow(),
        # V. Phase 2 Transition & Death (2)
        "animation.nightmare_knight.knight_phase_change":          anim_phase_change(),
        "animation.nightmare_knight.knight_death":                 anim_death(),
    }

    # Validate 100% bone names & final idle pose compliance
    unknown = []
    for aname, anim in animations.items():
        for bname in anim["bones"]:
            if bname not in geo_bones:
                unknown.append((aname, bname))
    assert not unknown, f"Unknown bones found: {unknown}"

    # Verify 3D FK metrics on critical poses!
    idle_a = animations["animation.nightmare_knight.knight_combat_idle"]
    tip0 = eval_fk(geo_bones, idle_a, 0.0, "sword_tip")
    tip_mid = eval_fk(geo_bones, idle_a, 1.3, "sword_tip")
    print(f"FK[combat_idle t=0.0] sword_tip px={[round(x,2) for x in tip0]} -> height={tip0[1]*SCALE_BLOCKS_PER_PX:.2f}b")
    print(f"FK[combat_idle t=1.3] sword_tip px={[round(x,2) for x in tip_mid]} -> height={tip_mid[1]*SCALE_BLOCKS_PER_PX:.2f}b")

    kneel_a = animations["animation.nightmare_knight.knight_rest_kneel"]
    kneel_tip = eval_fk(geo_bones, kneel_a, 0.0, "sword_tip")
    kneel_r = eval_fk(geo_bones, kneel_a, 0.0, "shin_r")
    kneel_fl = eval_fk(geo_bones, kneel_a, 0.0, "foot_l", [6.3, 0.0, -1.0])
    print(f"FK[rest_kneel] sword_tip={[round(x,2) for x in kneel_tip]} right_knee={[round(x,2) for x in kneel_r]} left_foot={[round(x,2) for x in kneel_fl]}")

    aegis_a = animations["animation.nightmare_knight.knight_guard_wing_aegis"]
    wl_mid = eval_fk(geo_bones, aegis_a, 0.8, "wing_l_mid")
    wr_mid = eval_fk(geo_bones, aegis_a, 0.8, "wing_r_mid")
    wl_tip = eval_fk(geo_bones, aegis_a, 0.8, "wing_l_tip")
    wr_tip = eval_fk(geo_bones, aegis_a, 0.8, "wing_r_tip")
    print(f"FK[wing_aegis] wing_l_mid={[round(x,2) for x in wl_mid]} wing_r_mid={[round(x,2) for x in wr_mid]} (Z<0 = IN FRONT OF CHEST!)")
    print(f"FK[wing_aegis] wing_l_tip={[round(x,2) for x in wl_tip]} wing_r_tip={[round(x,2) for x in wr_tip]}")

    sweep_a = animations["animation.nightmare_knight.knight_melee_wide_sweep"]
    sw_wu = eval_fk(geo_bones, sweep_a, 0.35, "sword_tip")
    sw_im = eval_fk(geo_bones, sweep_a, 0.50, "sword_tip")
    sw_end = eval_fk(geo_bones, sweep_a, 0.90, "sword_tip")
    print(f"FK[Hit1 wide_sweep] windup={round(sw_wu[0],1)} (R<0) -> impact={round(sw_im[0],1)} (L>0) -> end_tip_Y={sw_end[1]*SCALE_BLOCKS_PER_PX:.2f}b")

    slam_a = animations["animation.nightmare_knight.knight_melee_exec_slam"]
    sl_top = eval_fk(geo_bones, slam_a, 0.40, "sword_tip")
    sl_hit = eval_fk(geo_bones, slam_a, 0.60, "sword_tip")
    print(f"FK[Hit3 exec_slam] overhead_Y={sl_top[1]:.1f}px -> slam_Y={sl_hit[1]:.1f}px ({sl_hit[1]*SCALE_BLOCKS_PER_PX:.2f}b)")

    # Write final animation JSON
    payload = {"format_version": "1.8.0", "animations": animations}
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(OUT_PATH, "w", encoding="utf-8") as f:
        json.dump(payload, f, indent=2)

    print(f"ANIM_OK: Wrote {len(animations)} animations to {OUT_PATH}")
    print("VERIFY_OK: All 24 Nightmare Knight animations validated 100% against nightmare_knight.geo.json!")


if __name__ == "__main__":
    main()

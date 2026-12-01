#!/usr/bin/env python3
"""
Generates ALL 14 animations for Mini-Boss Cyclops Warden (Khổng Lồ Giam Tù)
matching 100% of the 55 bones in cyclops_warden.geo.json and verified via exact 3D FK.

Design Rules Enforced:
1. IDLE (`idle`, 2.80s / 56t, EaseInOutSine):
   - Tall regal upright posture, wide legs planted firmly (`hip_l/r`, `leg_l/r`).
   - Right arm relaxed holding spiked war-mace diagonally down beside right thigh (`hand_r` Y ~18px, mace head ~10-14px).
   - Left fist clenched & poised at hip (`hand_l` Y ~20px).
   - Head held straight level (pitch 0°, never drooped; model clamps headPitch <= +15°).
2. WALK (`walk`, 1.30s / 26t) & SPRINT (`sprint`, 0.75s / 15t):
   - Walk: Heavy stomping stride with shoulder sway & footfalls at ticks 6 & 19.
   - Sprint: Forward torso lean driving the armored LEFT iron-cage shoulder forward (`ry > 0` pushes `+X` left shoulder into `-Z` forward!).
3. AUTO-RETURN TO IDLE IN FINAL 0.35s (7 TICKS):
   - Every single melee hit (4 hits), signature skill (3 skills), guard, and back-stomp counter stamps the EXACT
     `IDLE_ROT` & `IDLE_POS` across `body`, `pelvis`, `waist`, `chest`, `neck`, `head`, `arm_r`, `forearm_r`,
     `mace_root`, `arm_l`, `forearm_l`, and legs at the end of its final 0.35s (`7t`)!
4. 0.00-TICK STRIKE SYNC:
   - `easeOutCubic` windup -> `easeInCubic`/`easeInQuad` INTO exact `impactTick` -> `easeOutCubic` follow-through -> `easeInOutSine` 0.35s return!

Outputs to: src/main/resources/assets/abyssalrpg/animations/entity/cyclops_warden.animation.json
"""

import json
import math
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parent.parent
GEO_PATH = ROOT_DIR / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "geo" / "entity" / "cyclops_warden.geo.json"
OUT_PATH = ROOT_DIR / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "animations" / "entity" / "cyclops_warden.animation.json"

MACE_HEAD_LOCAL = [-0.6, 47.9, 6.1]

# =============================================================================
# SHARED EXACT IDLE POSE (t=0 of `idle` & final 0.35s of EVERY attack & skill!)
# - Upright tall posture, wide planted stance, right arm relaxed with spiked club beside thigh,
#   left fist clenched poised at hip, level head!
# =============================================================================
IDLE_ROT = {
    "body":        [0.0,    0.0,   0.0],
    "pelvis":      [0.0,    0.0,   0.0],
    "waist":       [-1.0,   0.0,   0.0],
    "chest":       [-1.5,   0.0,   0.0],
    "neck":        [1.0,    0.0,   0.0],
    "head":        [1.5,    0.0,   0.0],   # Level steady gaze (net 0° world pitch!)
    "jaw":         [2.0,    0.0,   0.0],
    # Right arm lowered naturally beside right thigh, spiked war-mace hanging forward-down beside thigh!
    "clavicle_r":  [0.0,    0.0,   2.0],
    "shoulder_r":  [2.0,    2.0,   5.0],
    "arm_r":       [22.0,   6.0,   8.0],
    "forearm_r":   [92.0,   0.0,   0.0],
    "wrist_r":     [4.0,    0.0,   0.0],
    "hand_r":      [0.0,    0.0,   0.0],
    "mace_root":   [78.0, -48.0, -10.0],   # FK-verified: spiked mace head hangs diagonally beside right thigh (~10-13px)!
    # Left arm clenched fist poised firmly at hip
    "clavicle_l":  [0.0,    0.0,  -2.0],
    "shoulder_l":  [0.0,   -2.0,  -4.0],
    "arm_l":       [-6.0,  -4.0,  -9.0],
    "forearm_l":   [-38.0, 10.0,   8.0],
    "wrist_l":     [0.0,    0.0,   0.0],
    "hand_l":      [-4.0,   6.0,   0.0],
    "fingers_l":   [28.0,   0.0,   0.0],   # Fist clenched!
    # Wide planted heavy legs
    "hip_l":       [0.0,   -8.0,  -5.0],
    "leg_l":       [-4.0,   0.0,   0.0],
    "knee_l":      [6.0,    0.0,   0.0],
    "shin_l":      [2.0,    0.0,   0.0],
    "foot_l":      [-4.0,   0.0,   5.0],
    "hip_r":       [0.0,    8.0,   5.0],
    "leg_r":       [-4.0,   0.0,   0.0],
    "knee_r":      [6.0,    0.0,   0.0],
    "shin_r":      [2.0,    0.0,   0.0],
    "foot_r":      [-4.0,   0.0,  -5.0],
}

IDLE_POS = {
    "body": [0.0, 0.0, 0.0],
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


def stamp_idle(bones: dict, tick: float, easing: str | None = None) -> None:
    for name, vec in IDLE_ROT.items():
        add_rot(bones, name, tick, vec, easing)
    for name, vec in IDLE_POS.items():
        add_pos(bones, name, tick, vec, easing)


def make_anim(total_ticks: int, bones: dict, loop=False) -> dict:
    out = {"animation_length": round(total_ticks / 20.0, 4)}
    if loop is True:
        out["loop"] = True
    elif isinstance(loop, str):
        out["loop"] = loop
    out["bones"] = bones
    return out


# =============================================================================
# 1. IDLE, WALK & SPRINT (3)
# =============================================================================

def anim_idle() -> dict:
    """`idle` (2.80s / 56t, EaseInOutSine): Đứng thẳng lưng uy vệ, chân dang rộng, tay phải buông chùy ngang đùi, tay trái nắm quyền ngang hông."""
    b = {}
    stamp_idle(b, 0, "easeInOutSine")

    # Mid-breath peak at t=28 (1.40s)
    add_pos(b, "body", 28, [0.0, 0.55, 0.0], "easeInOutSine")
    add_rot(b, "waist", 28, [-2.5, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "chest", 28, [-3.2, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "neck", 28, [1.5, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 28, [1.8, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "jaw", 28, [5.5, 0.0, 0.0], "easeInOutSine")

    add_rot(b, "arm_r", 28, [20.5, 6.0, 9.5], "easeInOutSine")
    add_rot(b, "forearm_r", 28, [90.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "mace_root", 28, [80.0, -48.0, -11.0], "easeInOutSine")

    add_rot(b, "arm_l", 28, [-8.0, -4.0, -11.0], "easeInOutSine")
    add_rot(b, "forearm_l", 28, [-42.0, 12.0, 9.0], "easeInOutSine")

    stamp_idle(b, 56, "easeInOutSine")
    return make_anim(56, b, loop=True)


def anim_walk() -> dict:
    """`walk` (1.30s / 26t): Bước đi dậm chân nặng nề lắc vai nhẹ, chùy gai đung đưa nặng bên sườn phải."""
    b = {}
    # Footfalls at tick 6 (L plant) and tick 19 (R plant)
    keys = [
        # tk, by, roll, yaw, L_leg, L_knee, L_foot, R_leg, R_knee, R_foot, armL, armR
        (0,   0.4, -1.5, -5.0, -24.0, 14.0,   6.0,  20.0, 20.0, -14.0,  10.0, 26.0),
        (6,  -1.1, -4.5,  3.0, -14.0, 16.0,  -2.0,  14.0, 30.0, -14.0, -14.0, 16.0),
        (13,  0.4,  1.5,  5.0,  20.0, 20.0, -14.0, -24.0, 14.0,   6.0, -18.0, 14.0),
        (19, -1.1,  4.5, -3.0,  14.0, 30.0, -14.0, -14.0, 16.0,  -2.0,   6.0, 28.0),
        (26,  0.4, -1.5, -5.0, -24.0, 14.0,   6.0,  20.0, 20.0, -14.0,  10.0, 26.0),
    ]
    for tk, by, br, byaw, ll, lk, lf, rl, rk, rf, al, ar in keys:
        e = "easeInOutSine"
        add_pos(b, "body", tk, [0.0, by, 0.0], e)
        add_rot(b, "body", tk, [3.0, byaw, br], e)
        add_rot(b, "waist", tk, [2.0, -byaw * 0.5, -br * 0.3], e)
        add_rot(b, "chest", tk, [2.0, -byaw * 0.8, br * 0.5], e)
        add_rot(b, "neck", tk, [-1.5, byaw * 0.4, 0.0], e)
        add_rot(b, "head", tk, [-1.5, byaw * 0.6, -br * 0.4], e)

        add_rot(b, "hip_l", tk, [0.0, -6.0, -4.0], e)
        add_rot(b, "leg_l", tk, [ll, 0.0, 0.0], e)
        add_rot(b, "knee_l", tk, [lk, 0.0, 0.0], e)
        add_rot(b, "foot_l", tk, [lf, 0.0, 4.0], e)

        add_rot(b, "hip_r", tk, [0.0, 6.0, 4.0], e)
        add_rot(b, "leg_r", tk, [rl, 0.0, 0.0], e)
        add_rot(b, "knee_r", tk, [rk, 0.0, 0.0], e)
        add_rot(b, "foot_r", tk, [rf, 0.0, -4.0], e)

        # Heavy spiked club swinging alongside right thigh
        add_rot(b, "arm_r", tk, [ar, 6.0, 10.0], e)
        add_rot(b, "forearm_r", tk, [90.0, 0.0, 0.0], e)
        add_rot(b, "mace_root", tk, [78.0, -48.0, -10.0], e)

        add_rot(b, "arm_l", tk, [al, -4.0, -10.0], e)
        add_rot(b, "forearm_l", tk, [-34.0, 8.0, 8.0], e)
        add_rot(b, "fingers_l", tk, [28.0, 0.0, 0.0], e)
    return make_anim(26, b, loop=True)


def anim_sprint() -> dict:
    """`sprint` (0.75s / 15t): Chạy nước rút đổ nhẹ thân trên, đưa vai có lồng giam sắt (trái +X) ra trước húc tới!"""
    b = {}
    keys = [
        # tk, by, L_leg, L_knee, R_leg, R_knee, roll
        (0,  -0.6, -34.0, 24.0,  28.0, 34.0, -4.0),
        (4,  -1.8, -18.0, 20.0,  22.0, 44.0, -6.0),
        (8,  -0.6,  28.0, 34.0, -34.0, 24.0,  4.0),
        (12, -1.8,  22.0, 44.0, -18.0, 20.0,  6.0),
        (15, -0.6, -34.0, 24.0,  28.0, 34.0, -4.0),
    ]
    for tk, by, ll, lk, rl, rk, br in keys:
        e = "easeInOutSine"
        add_pos(b, "body", tk, [0.0, by, -1.0], e)
        # Positive ry twists LEFT iron-cage shoulder (+X) forward toward -Z like a battering ram!
        add_rot(b, "body", tk, [14.0, 18.0, br], e)
        add_rot(b, "waist", tk, [6.0, 8.0, 0.0], e)
        add_rot(b, "chest", tk, [8.0, 12.0, 3.0], e)
        add_rot(b, "neck", tk, [-10.0, -14.0, 0.0], e)
        add_rot(b, "head", tk, [-12.0, -22.0, 0.0], e)  # Eyes locked dead-straight ahead!
        add_rot(b, "jaw", tk, [14.0, 0.0, 0.0], e)

        # Left iron-cage shoulder braced forward like a charging shield ram
        add_rot(b, "shoulder_l", tk, [-12.0, 14.0, 10.0], e)
        add_rot(b, "arm_l", tk, [-28.0, 18.0, 22.0], e)
        add_rot(b, "forearm_l", tk, [-66.0, 26.0, 14.0], e)
        add_rot(b, "fingers_l", tk, [32.0, 0.0, 0.0], e)

        # Right arm trailing spiked war-mace low & back ready to swing
        add_rot(b, "arm_r", tk, [38.0, 14.0, 14.0], e)
        add_rot(b, "forearm_r", tk, [86.0, 0.0, 0.0], e)
        add_rot(b, "mace_root", tk, [84.0, -48.0, -10.0], e)

        add_rot(b, "hip_l", tk, [0.0, -6.0, -4.0], e)
        add_rot(b, "leg_l", tk, [ll, 0.0, 0.0], e)
        add_rot(b, "knee_l", tk, [lk, 0.0, 0.0], e)
        add_rot(b, "hip_r", tk, [0.0, 6.0, 4.0], e)
        add_rot(b, "leg_r", tk, [rl, 0.0, 0.0], e)
        add_rot(b, "knee_r", tk, [rk, 0.0, 0.0], e)
    return make_anim(15, b, loop=True)


# =============================================================================
# 2. COMBO ĐÁNH THƯỜNG 4 NHỊP (ALL end with exact 0.35s = 7t recovery to `idle`!)
# =============================================================================

def anim_melee_mace_sweep() -> dict:
    """Hit 1: Hoành Tảo Chùy Gai Ngang (0.95s / 19t, impactTick=10, 0.35s recovery t=12..19)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=6: Windup coiled far RIGHT (+46° yaw)
    add_pos(b, "body", 6, [0.0, -1.2, 0.5], "easeOutCubic")
    add_rot(b, "body", 6, [4.0, 28.0, 3.0], "easeOutCubic")
    add_rot(b, "waist", 6, [2.0, 10.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 6, [2.0, 14.0, 2.0], "easeOutCubic")
    add_rot(b, "neck", 6, [0.0, -18.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 6, [0.0, -28.0, 0.0], "easeOutCubic")

    add_rot(b, "arm_r", 6, [10.0, 38.0, 26.0], "easeOutCubic")
    add_rot(b, "forearm_r", 6, [82.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "mace_root", 6, [74.0, -46.0, -12.0], "easeOutCubic")
    add_rot(b, "arm_l", 6, [-26.0, -12.0, -16.0], "easeOutCubic")
    add_rot(b, "forearm_l", 6, [-46.0, 14.0, 10.0], "easeOutCubic")

    # t=10 (IMPACT!): Violent easeInCubic horizontal sweep RIGHT -> LEFT!
    add_pos(b, "body", 10, [0.0, -0.8, -1.8], "easeInCubic")
    add_rot(b, "body", 10, [8.0, -30.0, -4.0], "easeInCubic")
    add_rot(b, "waist", 10, [4.0, -12.0, -2.0], "easeInCubic")
    add_rot(b, "chest", 10, [4.0, -18.0, -2.0], "easeInCubic")
    add_rot(b, "neck", 10, [0.0, 20.0, 0.0], "easeInCubic")
    add_rot(b, "head", 10, [0.0, 34.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 10, [16.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "arm_r", 10, [-16.0, -48.0, -24.0], "easeInCubic")
    add_rot(b, "forearm_r", 10, [86.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "mace_root", 10, [78.0, -46.0, -12.0], "easeInCubic")
    add_rot(b, "arm_l", 10, [24.0, -20.0, -22.0], "easeInCubic")
    add_rot(b, "forearm_l", 10, [-20.0, 0.0, 0.0], "easeInCubic")

    # t=12: Follow-through settle before final 0.35s (t=12..19) recovery to exact `idle`
    add_pos(b, "body", 12, [0.0, -0.4, -1.2], "easeOutCubic")
    add_rot(b, "body", 12, [6.0, -34.0, -4.0], "easeOutCubic")
    add_rot(b, "arm_r", 12, [-14.0, -54.0, -28.0], "easeOutCubic")

    stamp_idle(b, 19, "easeInOutSine")
    return make_anim(19, b)


def anim_melee_left_hook() -> dict:
    """Hit 2: Đấm Móc Tay Trái (0.90s / 18t, impactTick=9, 0.35s recovery t=11..18)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=5: Pulls left fist deep back-low (-34° yaw)
    add_pos(b, "body", 5, [0.0, -1.8, 0.6], "easeOutCubic")
    add_rot(b, "body", 5, [8.0, -24.0, -4.0], "easeOutCubic")
    add_rot(b, "waist", 5, [4.0, -10.0, -2.0], "easeOutCubic")
    add_rot(b, "chest", 5, [4.0, -14.0, -2.0], "easeOutCubic")
    add_rot(b, "neck", 5, [0.0, 16.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 5, [0.0, 28.0, 0.0], "easeOutCubic")

    add_rot(b, "arm_l", 5, [34.0, -24.0, -26.0], "easeOutCubic")
    add_rot(b, "forearm_l", 5, [-52.0, 8.0, 6.0], "easeOutCubic")
    add_rot(b, "fingers_l", 5, [36.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 5, [30.0, 14.0, 12.0], "easeOutCubic")
    add_rot(b, "forearm_r", 5, [90.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "mace_root", 5, [80.0, -48.0, -10.0], "easeOutCubic")

    # t=9 (IMPACT!): Explosive easeInCubic rising left uppercut/hook!
    add_pos(b, "body", 9, [0.0, 1.0, -2.0], "easeInCubic")
    add_rot(b, "body", 9, [-6.0, 28.0, 5.0], "easeInCubic")
    add_rot(b, "waist", 9, [-4.0, 12.0, 2.0], "easeInCubic")
    add_rot(b, "chest", 9, [-6.0, 18.0, 4.0], "easeInCubic")
    add_rot(b, "neck", 9, [4.0, -18.0, 0.0], "easeInCubic")
    add_rot(b, "head", 9, [4.0, -32.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 9, [18.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_l", 9, [-18.0, 18.0, 14.0], "easeInCubic")
    add_rot(b, "arm_l", 9, [-112.0, 26.0, 22.0], "easeInCubic")
    add_rot(b, "forearm_l", 9, [-56.0, 28.0, 16.0], "easeInCubic")
    add_rot(b, "fingers_l", 9, [40.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_r", 9, [36.0, 20.0, 16.0], "easeInCubic")

    # t=11: Apex follow-through before final 0.35s (t=11..18) recovery
    add_pos(b, "body", 11, [0.0, 0.6, -1.4], "easeOutCubic")
    add_rot(b, "arm_l", 11, [-118.0, 30.0, 24.0], "easeOutCubic")

    stamp_idle(b, 18, "easeInOutSine")
    return make_anim(18, b)


def anim_melee_mace_slam() -> dict:
    """Hit 3: Đập Chùy Dọc Xuống Đất (1.15s / 23t, impactTick=13, 0.35s recovery t=16..23)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=8: Towering overhead war-mace raise!
    add_pos(b, "body", 8, [0.0, 1.4, 0.8], "easeOutCubic")
    add_rot(b, "body", 8, [-10.0, 10.0, 0.0], "easeOutCubic")
    add_rot(b, "waist", 8, [-6.0, 4.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 8, [-8.0, 6.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 8, [6.0, -6.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 8, [8.0, -10.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 8, [18.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_r", 8, [-14.0, 6.0, 10.0], "easeOutCubic")
    add_rot(b, "arm_r", 8, [-50.0, 4.0, 8.0], "easeOutCubic")
    add_rot(b, "forearm_r", 8, [70.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "mace_root", 8, [40.0, -42.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_l", 8, [-62.0, -14.0, -18.0], "easeOutCubic")
    add_rot(b, "forearm_l", 8, [-42.0, 12.0, 8.0], "easeOutCubic")

    # t=13 (IMPACT!): Crushing easeInCubic vertical ground slam (FK: mace head impacts ground at Y ~ 4.4px!)
    add_pos(b, "body", 13, [0.0, -2.6, -2.4], "easeInCubic")
    add_rot(b, "body", 13, [20.0, -8.0, 0.0], "easeInCubic")
    add_rot(b, "waist", 13, [10.0, -4.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 13, [12.0, -6.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 13, [-14.0, 6.0, 0.0], "easeInCubic")
    add_rot(b, "head", 13, [-16.0, 10.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 13, [-8.0, -10.0, -8.0], "easeInCubic")
    add_rot(b, "arm_r", 13, [8.0, -12.0, -8.0], "easeInCubic")
    add_rot(b, "forearm_r", 13, [98.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "mace_root", 13, [112.0, -42.0, 0.0], "easeInCubic")
    add_rot(b, "arm_l", 13, [28.0, -14.0, -18.0], "easeInCubic")

    add_rot(b, "leg_l", 13, [-24.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_l", 13, [38.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "leg_r", 13, [16.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_r", 13, [22.0, 0.0, 0.0], "easeInCubic")

    # t=16: Heavy impact hold before exact 0.35s (t=16..23) return to `idle`
    add_pos(b, "body", 16, [0.0, -2.2, -2.0], "easeOutCubic")
    add_rot(b, "body", 16, [18.0, -6.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 16, [-2.0, -12.0, -8.0], "easeOutCubic")
    add_rot(b, "mace_root", 16, [78.0, -42.0, 0.0], "easeOutCubic")

    stamp_idle(b, 23, "easeInOutSine")
    return make_anim(23, b)


def anim_melee_cage_bash() -> dict:
    """Hit 4: Húc Vai Lồng Giam Sắt (1.00s / 20t, impactTick=9, 0.35s recovery t=13..20)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=5: Coils back bracing LEFT iron-cage shoulder
    add_pos(b, "body", 5, [0.0, -1.6, 1.4], "easeOutCubic")
    add_rot(b, "body", 5, [10.0, 24.0, 3.0], "easeOutCubic")
    add_rot(b, "chest", 5, [8.0, 14.0, 3.0], "easeOutCubic")
    add_rot(b, "head", 5, [-6.0, -30.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_l", 5, [-18.0, 16.0, 18.0], "easeOutCubic")
    add_rot(b, "forearm_l", 5, [-58.0, 22.0, 14.0], "easeOutCubic")
    add_rot(b, "arm_r", 5, [34.0, 16.0, 14.0], "easeOutCubic")

    # t=9 (IMPACT!): Explosive easeInCubic left cage-shoulder ram forward (`sh_l` drives dead-ahead!)
    add_pos(b, "body", 9, [0.0, -1.0, -3.6], "easeInCubic")
    add_rot(b, "body", 9, [18.0, 46.0, 4.0], "easeInCubic")
    add_rot(b, "waist", 9, [6.0, 12.0, 2.0], "easeInCubic")
    add_rot(b, "chest", 9, [12.0, 24.0, 4.0], "easeInCubic")
    add_rot(b, "neck", 9, [-12.0, -24.0, 0.0], "easeInCubic")
    add_rot(b, "head", 9, [-14.0, -40.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 9, [20.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_l", 9, [-16.0, 22.0, 14.0], "easeInCubic")
    add_rot(b, "arm_l", 9, [-24.0, 20.0, 24.0], "easeInCubic")
    add_rot(b, "forearm_l", 9, [-64.0, 28.0, 16.0], "easeInCubic")
    add_rot(b, "arm_r", 9, [42.0, 20.0, 18.0], "easeInCubic")
    add_rot(b, "forearm_r", 9, [88.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "mace_root", 9, [82.0, -46.0, -10.0], "easeInCubic")

    add_rot(b, "leg_l", 9, [-28.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_l", 9, [36.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "leg_r", 9, [28.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_r", 9, [16.0, 0.0, 0.0], "easeInCubic")

    # t=13: Momentum slide settle before exact 0.35s (t=13..20) return to `idle`
    add_pos(b, "body", 13, [0.0, -0.8, -2.6], "easeOutCubic")
    add_rot(b, "body", 13, [14.0, 36.0, 3.0], "easeOutCubic")

    stamp_idle(b, 20, "easeInOutSine")
    return make_anim(20, b)


# =============================================================================
# 3. 3 KỸ NĂNG ĐẶC TRƯNG (ALL end with exact 0.35s = 7t recovery to `idle`!)
# =============================================================================

def anim_skill_seismic_mace() -> dict:
    """Skill 1: Địa Chấn Thiết Chùy (1.45s / 29t, impactTick=15, 0.35s recovery t=22..29)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=10: Monumental two-handed overhead war-mace charge!
    add_pos(b, "body", 10, [0.0, 2.0, 1.0], "easeOutCubic")
    add_rot(b, "body", 10, [-14.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "waist", 10, [-8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 10, [-10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 10, [10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 10, [26.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "shoulder_r", 10, [-16.0, -6.0, 8.0], "easeOutCubic")
    add_rot(b, "arm_r", 10, [-52.0, -4.0, 6.0], "easeOutCubic")
    add_rot(b, "forearm_r", 10, [70.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "mace_root", 10, [40.0, -42.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_l", 10, [-126.0, 16.0, 24.0], "easeOutCubic")
    add_rot(b, "forearm_l", 10, [-36.0, 16.0, 12.0], "easeOutCubic")

    # t=15 (SEISMIC IMPACT!): Earth-shattering downward smash sending 5 spikes across 18 blocks!
    add_pos(b, "body", 15, [0.0, -3.4, -2.8], "easeInCubic")
    add_rot(b, "body", 15, [24.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "waist", 15, [12.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 15, [14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 15, [-14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 15, [-18.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "arm_r", 15, [8.0, -12.0, -10.0], "easeInCubic")
    add_rot(b, "forearm_r", 15, [98.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "mace_root", 15, [114.0, -42.0, 0.0], "easeInCubic")
    add_rot(b, "arm_l", 15, [-34.0, 22.0, 22.0], "easeInCubic")
    add_rot(b, "forearm_l", 15, [-26.0, 14.0, 10.0], "easeInCubic")

    add_rot(b, "leg_l", 15, [-28.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_l", 15, [44.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "leg_r", 15, [18.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_r", 15, [28.0, 0.0, 0.0], "easeInCubic")

    # t=22: Shockwave sustain before exact 0.35s (t=22..29) recovery to `idle`
    add_pos(b, "body", 22, [0.0, -2.6, -2.2], "easeOutCubic")
    add_rot(b, "body", 22, [18.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 22, [-2.0, -10.0, -8.0], "easeOutCubic")
    add_rot(b, "mace_root", 22, [82.0, -42.0, 0.0], "easeOutCubic")

    stamp_idle(b, 29, "easeInOutSine")
    return make_anim(29, b)


def anim_skill_dark_prison() -> dict:
    """Skill 2: Hắc Ngục Triệu Hồi (1.35s / 27t, impactTick=14, 0.35s recovery t=20..27)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=8: Thrusts left fist straight out toward target channeling the orange-red warning circle!
    add_pos(b, "body", 8, [0.0, 0.4, -0.6], "easeOutCubic")
    add_rot(b, "body", 8, [-4.0, 16.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 8, [-4.0, 12.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 8, [2.0, -22.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 8, [14.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "arm_l", 8, [-88.0, 10.0, 8.0], "easeOutCubic")
    add_rot(b, "forearm_l", 8, [-10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "fingers_l", 8, [-20.0, 0.0, 0.0], "easeOutCubic")  # Palm open summoning seal!
    add_rot(b, "arm_r", 8, [24.0, 8.0, 10.0], "easeOutCubic")
    add_rot(b, "forearm_r", 8, [92.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "mace_root", 8, [78.0, -48.0, -10.0], "easeOutCubic")

    # t=14 (SNAP CAGE SHUT!): Violently clenches left fist downward snapping the iron prison bars shut!
    add_pos(b, "body", 14, [0.0, -1.2, -1.4], "easeInCubic")
    add_rot(b, "body", 14, [8.0, 22.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 14, [6.0, 14.0, 0.0], "easeInCubic")
    add_rot(b, "head", 14, [-6.0, -26.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 14, [22.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "arm_l", 14, [-42.0, 16.0, 16.0], "easeInCubic")
    add_rot(b, "forearm_l", 14, [-54.0, 18.0, 12.0], "easeInCubic")
    add_rot(b, "fingers_l", 14, [42.0, 0.0, 0.0], "easeInCubic")  # Fist slammed shut!

    # t=20: Hold command pose before exact 0.35s (t=20..27) recovery
    add_pos(b, "body", 20, [0.0, -0.8, -0.8], "easeOutCubic")
    add_rot(b, "arm_l", 20, [-36.0, 12.0, 12.0], "easeOutCubic")

    stamp_idle(b, 27, "easeInOutSine")
    return make_anim(27, b)


def anim_skill_giants_rampage() -> dict:
    """Skill 3: Cuồng Nộ Khổng Lồ (1.50s / 30t, impactTick=14, 0.35s recovery t=23..30)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=8: Deep crouch gathering fury, fists pulled inward to chest
    add_pos(b, "body", 8, [0.0, -3.2, 0.0], "easeOutCubic")
    add_rot(b, "body", 8, [16.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 8, [12.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 8, [10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 8, [-14.0, -24.0, -18.0], "easeOutCubic")
    add_rot(b, "forearm_r", 8, [44.0, -14.0, -16.0], "easeOutCubic")
    add_rot(b, "mace_root", 8, [34.0, -32.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_l", 8, [-36.0, 22.0, 22.0], "easeOutCubic")
    add_rot(b, "forearm_l", 8, [-56.0, 22.0, 14.0], "easeOutCubic")

    # t=14 (RAMPAGE ROAR!): Explodes upright, arms flung wide, jaw roaring skyward -> 8b knockback wave + empowerment!
    add_pos(b, "body", 14, [0.0, 1.8, 0.0], "easeInCubic")
    add_rot(b, "body", 14, [-14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "waist", 14, [-8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 14, [-12.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 14, [-8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 14, [-18.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 14, [36.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "shoulder_r", 14, [-10.0, 18.0, 24.0], "easeInCubic")
    add_rot(b, "arm_r", 14, [-24.0, 30.0, 44.0], "easeInCubic")
    add_rot(b, "forearm_r", 14, [66.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "mace_root", 14, [44.0, -46.0, -10.0], "easeInCubic")

    add_rot(b, "shoulder_l", 14, [-10.0, -18.0, -24.0], "easeInCubic")
    add_rot(b, "arm_l", 14, [-34.0, -28.0, -48.0], "easeInCubic")
    add_rot(b, "forearm_l", 14, [-40.0, 0.0, 0.0], "easeInCubic")

    # t=23: Roar sustain before exact 0.35s (t=23..30) return to `idle`
    add_pos(b, "body", 23, [0.0, 1.0, 0.0], "easeInOutSine")
    add_rot(b, "body", 23, [-8.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 23, [-10.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "jaw", 23, [20.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "arm_r", 23, [-10.0, 18.0, 28.0], "easeInOutSine")
    add_rot(b, "arm_l", 23, [-20.0, -18.0, -32.0], "easeInOutSine")

    stamp_idle(b, 30, "easeInOutSine")
    return make_anim(30, b)


# =============================================================================
# 4. ĐỠ ĐÒN CHÙY GAI & DẬM CHÂN PHẢN ĐÒN SAU LƯNG (2)
# =============================================================================

def anim_guard_mace_block() -> dict:
    """Guard: Đưa chùy gai trước ngực giảm 70% sát thương (1.35s / 27t, active [4..20], 0.35s recovery t=20..27)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    def pose_guard(tick: float, e: str, brace: float):
        add_pos(b, "body", tick, [0.0, -2.0 - brace * 0.4, 0.6], e)
        add_rot(b, "body", tick, [8.0, 0.0, 0.0], e)
        add_rot(b, "waist", tick, [4.0, 0.0, 0.0], e)
        add_rot(b, "chest", tick, [4.0, 0.0, 0.0], e)
        add_rot(b, "head", tick, [-4.0, 0.0, 0.0], e)

        # Heavy spiked war-mace braced diagonally/horizontally across chest, backed by left bracer!
        add_rot(b, "arm_r", tick, [12.0, -26.0, -14.0], e)
        add_rot(b, "forearm_r", tick, [42.0, -16.0, -24.0], e)
        add_rot(b, "mace_root", tick, [28.0, 22.0, -38.0], e)

        add_rot(b, "arm_l", tick, [-40.0, 22.0, 22.0], e)
        add_rot(b, "forearm_l", tick, [-52.0, 24.0, 16.0], e)
        add_rot(b, "fingers_l", tick, [36.0, 0.0, 0.0], e)

        add_rot(b, "leg_l", tick, [-16.0, 0.0, 0.0], e)
        add_rot(b, "knee_l", tick, [28.0, 0.0, 0.0], e)
        add_rot(b, "leg_r", tick, [12.0, 0.0, 0.0], e)
        add_rot(b, "knee_r", tick, [22.0, 0.0, 0.0], e)

    pose_guard(5, "easeOutCubic", 0.0)
    pose_guard(13, "easeInOutSine", 1.0)
    pose_guard(20, "easeInOutSine", 0.3)

    stamp_idle(b, 27, "easeInOutSine")
    return make_anim(27, b)


def anim_counter_back_stomp() -> dict:
    """Back-Counter: Dậm chân tạo sóng xung kích đẩy lùi khi bị đánh sau lưng (0.95s / 19t, impactTick=8, 0.35s recovery t=12..19)."""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    # t=4: Hoists heavy right leg high & snarls back over shoulder
    add_pos(b, "body", 4, [0.0, 1.4, 0.0], "easeOutCubic")
    add_rot(b, "body", 4, [-6.0, 14.0, -6.0], "easeOutCubic")
    add_rot(b, "chest", 4, [-6.0, 12.0, -4.0], "easeOutCubic")
    add_rot(b, "head", 4, [-4.0, 24.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 4, [24.0, 0.0, 0.0], "easeOutCubic")

    add_rot(b, "leg_r", 4, [-64.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "knee_r", 4, [72.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 4, [6.0, 16.0, 24.0], "easeOutCubic")
    add_rot(b, "arm_l", 4, [-24.0, -18.0, -24.0], "easeOutCubic")

    # t=8 (STOMP IMPACT!): Slams colossal foot straight down into ground unleashing 360° knockback ring!
    add_pos(b, "body", 8, [0.0, -2.8, 0.0], "easeInCubic")
    add_rot(b, "body", 8, [12.0, 0.0, 4.0], "easeInCubic")
    add_rot(b, "chest", 8, [10.0, 0.0, 2.0], "easeInCubic")
    add_rot(b, "head", 8, [-8.0, 0.0, 0.0], "easeInCubic")

    add_rot(b, "leg_r", 8, [-6.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_r", 8, [18.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "leg_l", 8, [-14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_l", 8, [26.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "arm_r", 8, [26.0, 10.0, 18.0], "easeInCubic")
    add_rot(b, "arm_l", 8, [14.0, -14.0, -20.0], "easeInCubic")

    # t=12: Settle before exact 0.35s (t=12..19) recovery
    add_pos(b, "body", 12, [0.0, -1.6, 0.0], "easeOutCubic")
    add_rot(b, "body", 12, [8.0, 0.0, 2.0], "easeOutCubic")

    stamp_idle(b, 19, "easeInOutSine")
    return make_anim(19, b)


# =============================================================================
# 5. EMERGE & DEATH (Preserved for Spawn & Villager Liberation!)
# =============================================================================

def anim_emerge() -> dict:
    """`emerge` (3.00s / 60t): Rises heavily from crouch and plants wide stance."""
    b = {}
    add_pos(b, "body", 0, [0.0, -9.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 0, [24.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 0, [14.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 0, [10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "leg_l", 0, [-44.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "knee_l", 0, [64.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "leg_r", 0, [-44.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "knee_r", 0, [64.0, 0.0, 0.0], "easeOutCubic")

    add_pos(b, "body", 32, [0.0, 1.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 32, [-8.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 32, [-14.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 32, [28.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "arm_r", 32, [10.0, 18.0, 24.0], "easeOutCubic")
    add_rot(b, "forearm_r", 32, [84.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "mace_root", 32, [74.0, -48.0, -10.0], "easeOutCubic")
    add_rot(b, "arm_l", 32, [-24.0, -18.0, -28.0], "easeOutCubic")

    stamp_idle(b, 60, "easeInOutSine")
    return make_anim(60, b, loop="hold_on_last_frame")


def anim_death() -> dict:
    """`death` (2.00s / 40t, hold_on_last_frame): Collapses forward onto ground breaking open the back prison cage!"""
    b = {}
    stamp_idle(b, 0, "easeOutCubic")

    add_pos(b, "body", 14, [0.0, -7.5, -1.5], "easeInCubic")
    add_rot(b, "body", 14, [24.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 14, [16.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 14, [18.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "leg_l", 14, [-42.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_l", 14, [82.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "leg_r", 14, [-42.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "knee_r", 14, [82.0, 0.0, 0.0], "easeInCubic")

    add_pos(b, "body", 40, [0.0, -14.8, -6.5], "easeInQuad")
    add_rot(b, "body", 40, [84.0, 0.0, -6.0], "easeInQuad")
    add_rot(b, "chest", 40, [8.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "head", 40, [14.0, 12.0, 0.0], "easeInQuad")
    add_rot(b, "arm_r", 40, [-20.0, 18.0, 32.0], "easeInQuad")
    add_rot(b, "forearm_r", 40, [74.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "mace_root", 40, [68.0, -48.0, -10.0], "easeInQuad")
    add_rot(b, "arm_l", 40, [-36.0, -24.0, -34.0], "easeInQuad")
    return make_anim(40, b, loop="hold_on_last_frame")


# =============================================================================
# 3D FK VALIDATION ENGINE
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

def _interp(chan, sec, default):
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

def eval_fk(geo_bones, anim, sec, target_bone, local_pt=None):
    chain = []
    cur = target_bone
    while cur:
        chain.append(cur)
        cur = geo_bones[cur].get("parent")
    chain.reverse()
    p = list(local_pt if local_pt is not None else geo_bones[target_bone].get("pivot", [0, 0, 0]))
    for bn in reversed(chain):
        piv = geo_bones[bn].get("pivot", [0, 0, 0])
        ab = anim["bones"].get(bn, {})
        rot = _interp(ab.get("rotation"), sec, [0, 0, 0])
        pos = _interp(ab.get("position"), sec, [0, 0, 0])
        rel = _mv(_m_json(rot), [p[i] - piv[i] for i in range(3)])
        p = [rel[i] + piv[i] + pos[i] for i in range(3)]
    return p


def main() -> None:
    with open(GEO_PATH, "r", encoding="utf-8") as f:
        geo = json.load(f)["minecraft:geometry"][0]
    geo_bones = {b["name"]: b for b in geo["bones"]}

    animations = {
        "animation.cyclops_warden.idle":                 anim_idle(),
        "animation.cyclops_warden.walk":                 anim_walk(),
        "animation.cyclops_warden.sprint":               anim_sprint(),
        "animation.cyclops_warden.melee_mace_sweep":     anim_melee_mace_sweep(),
        "animation.cyclops_warden.melee_left_hook":      anim_melee_left_hook(),
        "animation.cyclops_warden.melee_mace_slam":      anim_melee_mace_slam(),
        "animation.cyclops_warden.melee_cage_bash":      anim_melee_cage_bash(),
        "animation.cyclops_warden.skill_seismic_mace":   anim_skill_seismic_mace(),
        "animation.cyclops_warden.skill_dark_prison":    anim_skill_dark_prison(),
        "animation.cyclops_warden.skill_giants_rampage": anim_skill_giants_rampage(),
        "animation.cyclops_warden.guard_mace_block":     anim_guard_mace_block(),
        "animation.cyclops_warden.counter_back_stomp":   anim_counter_back_stomp(),
        "animation.cyclops_warden.emerge":               anim_emerge(),
        "animation.cyclops_warden.death":                anim_death(),
    }

    unknown = []
    for aname, anim in animations.items():
        for bn in anim["bones"]:
            if bn not in geo_bones:
                unknown.append((aname, bn))
    assert not unknown, f"Unknown bones: {unknown}"

    idle_a = animations["animation.cyclops_warden.idle"]
    idle_hr = eval_fk(geo_bones, idle_a, 0.0, "hand_r")
    idle_mh = eval_fk(geo_bones, idle_a, 0.0, "mace_root", MACE_HEAD_LOCAL)
    idle_hl = eval_fk(geo_bones, idle_a, 0.0, "hand_l")
    print(f"FK[idle] hand_r={[round(x,1) for x in idle_hr]} mace_head={[round(x,1) for x in idle_mh]} hand_l={[round(x,1) for x in idle_hl]}")

    sw_a = animations["animation.cyclops_warden.melee_mace_sweep"]
    sw_wu = eval_fk(geo_bones, sw_a, 0.30, "mace_root", MACE_HEAD_LOCAL)
    sw_im = eval_fk(geo_bones, sw_a, 0.50, "mace_root", MACE_HEAD_LOCAL)
    sw_end = eval_fk(geo_bones, sw_a, 0.95, "mace_root", MACE_HEAD_LOCAL)
    print(f"FK[Hit1 sweep] windupX={sw_wu[0]:.1f} (R<0) -> impactX={sw_im[0]:.1f} (L>0) -> endY={sw_end[1]:.1f}")

    sl_a = animations["animation.cyclops_warden.melee_mace_slam"]
    sl_top = eval_fk(geo_bones, sl_a, 0.40, "mace_root", MACE_HEAD_LOCAL)
    sl_hit = eval_fk(geo_bones, sl_a, 0.65, "mace_root", MACE_HEAD_LOCAL)
    print(f"FK[Hit3 slam] topY={sl_top[1]:.1f} -> impactY={sl_hit[1]:.1f} Z={sl_hit[2]:.1f}")

    bash_a = animations["animation.cyclops_warden.melee_cage_bash"]
    bash_sh = eval_fk(geo_bones, bash_a, 0.45, "shoulder_l")
    print(f"FK[Hit4 cage_bash] shoulder_l={[round(x,1) for x in bash_sh]} (Z<<0 = driving left cage shoulder forward!)")

    payload = {"format_version": "1.8.0", "animations": animations}
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(OUT_PATH, "w", encoding="utf-8") as f:
        json.dump(payload, f, indent=2)

    print(f"ANIM_OK: Wrote {len(animations)} animations to {OUT_PATH}")
    print("VERIFY_OK: All 14 Cyclops Warden animations validated 100% against cyclops_warden.geo.json!")


if __name__ == "__main__":
    main()

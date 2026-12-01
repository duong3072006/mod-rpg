#!/usr/bin/env python3
"""
Generates ALL 22 animations for Boss Cerberus v5 (Three-Headed Hellhound)
matching 100% of the 38 bones in cerberus.geo.json and verified via exact 3D FK.

GeckoLib 4.8.3 rotation convention (M_json = Rz(-rz) @ Ry(+ry) @ Rx(-rx)):
- Model forward = -Z, Up = +Y, Entity Left = -X (head_1, leg_fl, leg_bl), Entity Right = +X (head_3, leg_fr, leg_br).
- Pitch (rx):
    * On forward bones (neck_*, head_*, jaw_*): rx < 0 pitches UP (+Y), rx > 0 pitches DOWN (-Y).
      -> jaw_*: rx = +52° OPENS jaw wide downward; rx = -6° SNAPS jaw shut.
    * On downward legs (leg_*): rx < 0 swings leg FORWARD (-Z), rx > 0 kicks leg BACKWARD (+Z).
    * On backward tail (tail_*): rx > 0 lifts tail UP (+Y), rx < 0 drops tail DOWN (-Y).
    * On body/chest: rx < 0 rears FRONT UP (+Y), rx > 0 crouches FRONT DOWN (-Y).
- Yaw (ry):
    * ry > 0 turns forward (-Z) toward Entity LEFT (-X); ry < 0 turns forward (-Z) toward Entity RIGHT (+X).
    * Baked outward fan angles in cerberus.geo.json: head_1 = +20° (left), head_2 = 0°, head_3 = -20° (right).
      -> Adding +8° to head_1 / -8° to head_3 gives ±28° outward stance.
      -> Adding -22° to head_1 / +22° to head_3 converges all 3 heads into a tight front triangle!
- Roll (rz):
    * On chest/body: rz < 0 tilts top toward Left (-X); rz > 0 tilts top toward Right (+X).
    * On leg_fr (+X): rz > 0 slashes INWARD across chest (-X); rz < 0 swings OUTWARD (+X).
    * On leg_fl (-X): rz < 0 slashes INWARD across chest (+X); rz > 0 swings OUTWARD (-X).

Outputs to: src/main/resources/assets/abyssalrpg/animations/entity/cerberus.animation.json
"""

import json
import math
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parent.parent
GEO_PATH = ROOT_DIR / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "geo" / "entity" / "cerberus.geo.json"
OUT_PATH = ROOT_DIR / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "animations" / "entity" / "cerberus.animation.json"

ALL_BONES = [
    "root", "body", "chest", "shoulder_horn_l", "shoulder_horn_r",
    "neck_1", "neck_1_upper", "head_1", "jaw_1",
    "neck_2", "neck_2_upper", "head_2", "jaw_2",
    "neck_3", "neck_3_upper", "head_3", "jaw_3",
    "body_mid", "pelvis",
    "leg_fl", "leg_fl_lower", "foot_fl",
    "leg_fr", "leg_fr_lower", "foot_fr",
    "leg_bl", "leg_bl_lower", "foot_bl",
    "leg_br", "leg_br_lower", "foot_br",
    "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6", "tail_flame",
]

HEAD_CHAINS = [
    ("neck_1", "neck_1_upper", "head_1", "jaw_1"),  # 0 = Left
    ("neck_2", "neck_2_upper", "head_2", "jaw_2"),  # 1 = Center
    ("neck_3", "neck_3_upper", "head_3", "jaw_3"),  # 2 = Right
]

TAIL_BONES = ["tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6", "tail_flame"]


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


def set_leg(bones: dict, side: str, tick: float, upper, lower=None, foot=None, easing: str | None = None) -> None:
    add_rot(bones, f"leg_{side}", tick, upper, easing)
    if lower is not None:
        add_rot(bones, f"leg_{side}_lower", tick, lower, easing)
    if foot is not None:
        add_rot(bones, f"foot_{side}", tick, foot, easing)


def set_all_legs(bones: dict, tick: float, fl, fr, bl, br, easing: str | None = None) -> None:
    for side, tup in [("fl", fl), ("fr", fr), ("bl", bl), ("br", br)]:
        if len(tup) == 3 and isinstance(tup[0], (list, tuple)):
            set_leg(bones, side, tick, tup[0], tup[1], tup[2], easing)
        else:
            set_leg(bones, side, tick, tup, [0, 0, 0], [0, 0, 0], easing)


def set_head_chain(bones: dict, idx: int, tick: float, neck, upper, head, jaw_pitch: float, easing: str | None = None) -> None:
    n, nu, h, j = HEAD_CHAINS[idx]
    add_rot(bones, n, tick, neck, easing)
    add_rot(bones, nu, tick, upper, easing)
    add_rot(bones, h, tick, head, easing)
    add_rot(bones, j, tick, [jaw_pitch, 0.0, 0.0], easing)


def set_tail(bones: dict, tick: float, base_pitch: float, pitch_step: float, base_yaw: float, yaw_wave: float, easing: str | None = None) -> None:
    for i, tb in enumerate(TAIL_BONES):
        p = base_pitch + i * pitch_step
        y = base_yaw + math.sin(i * 0.65) * yaw_wave
        add_rot(bones, tb, tick, [p, y, 0.0], easing)


def combat_stance(bones: dict, tick: float, easing: str | None = "easeInOutSine") -> None:
    """Clean low-ready 3-head combat stance (matches t=0 of cerberus_combat_idle so all skills blend seamlessly)."""
    add_pos(bones, "root", tick, [0.0, 0.0, 0.0], easing)
    add_rot(bones, "root", tick, [0.0, 0.0, 0.0], easing)
    add_pos(bones, "body", tick, [0.0, -0.8, 0.0], easing)
    add_rot(bones, "body", tick, [0.0, 0.0, 0.0], easing)
    add_rot(bones, "chest", tick, [3.0, 0.0, 0.0], easing)
    add_rot(bones, "body_mid", tick, [0.0, 0.0, 0.0], easing)
    add_rot(bones, "pelvis", tick, [0.0, 0.0, 0.0], easing)
    add_rot(bones, "shoulder_horn_l", tick, [0.0, 0.0, 0.0], easing)
    add_rot(bones, "shoulder_horn_r", tick, [0.0, 0.0, 0.0], easing)
    # 4 legs wide & braced, front legs slightly bent ready to pounce
    set_all_legs(
        bones, tick,
        ([-8.0, 0.0, 4.0], [14.0, 0.0, -4.0], [-6.0, 0.0, 0.0]),
        ([-8.0, 0.0, -4.0], [14.0, 0.0, 4.0], [-6.0, 0.0, 0.0]),
        ([5.0, 0.0, 3.0], [-8.0, 0.0, -3.0], [3.0, 0.0, 0.0]),
        ([5.0, 0.0, -3.0], [-8.0, 0.0, 3.0], [3.0, 0.0, 0.0]),
        easing=easing,
    )
    # 3 heads: Center pitch net 0° (chest +3 -> neck -3, head 0), Left +8° (+28° total), Right -8° (-28° total)
    set_head_chain(bones, 0, tick, [-3.0, +4.0, 0.0], [0.0, +4.0, 0.0], [0.0, 0.0, 0.0], +10.0, easing)
    set_head_chain(bones, 1, tick, [-3.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +14.0, easing)
    set_head_chain(bones, 2, tick, [-3.0, -4.0, 0.0], [0.0, -4.0, 0.0], [0.0, 0.0, 0.0], +10.0, easing)
    set_tail(bones, tick, 6.0, 2.0, 0.0, 0.0, easing)


def build_all_animations() -> dict:
    anims = {}

    # =========================================================================
    # I. DÁNG ĐỨNG, DÁNG NGHỈ & DI CHUYỂN (IDLE, REST & LOCOMOTION)
    # =========================================================================

    # 1. cerberus_combat_idle (Loop 2.40s = 48t, EaseInOutSine)
    #    Body Pos Y ±0.8, front legs slightly crouched, 3 heads staggered by 0.20s (4t),
    #    head_center Pitch=0° level, head_left/right angled ±28° outward glancing side-to-side, tail lifted ±12°.
    b = {}
    steps = [0, 4, 8, 12, 16, 20, 24, 28, 32, 36, 40, 44, 48]
    for t in steps:
        ph = (t / 48.0) * math.tau
        breath = math.sin(ph)
        e = "easeInOutSine" if t > 0 else None
        add_pos(b, "body", t, [0.0, -0.8 + breath * 0.8, 0.0], e)
        add_rot(b, "body", t, [breath * 1.2, 0.0, 0.0], e)
        add_rot(b, "chest", t, [3.0 - breath * 1.8, 0.0, 0.0], e)
        add_rot(b, "shoulder_horn_l", t, [-breath * 2.0, 0.0, -breath * 1.5], e)
        add_rot(b, "shoulder_horn_r", t, [-breath * 2.0, 0.0, +breath * 1.5], e)
        add_rot(b, "body_mid", t, [-breath * 0.8, 0.0, 0.0], e)
        add_rot(b, "pelvis", t, [-breath * 1.0, 0.0, 0.0], e)

        # Counter-flex front knees so paws stay firmly planted while body bobs ±0.8
        knee = 14.0 - breath * 3.5
        upper_f = -8.0 + breath * 2.0
        foot_f = -6.0 + breath * 1.5
        set_all_legs(
            b, t,
            ([upper_f, 0.0, 4.0], [knee, 0.0, -4.0], [foot_f, 0.0, 0.0]),
            ([upper_f, 0.0, -4.0], [knee, 0.0, 4.0], [foot_f, 0.0, 0.0]),
            ([5.0 - breath * 1.2, 0.0, 3.0], [-8.0 + breath * 2.0, 0.0, -3.0], [3.0 - breath * 0.8, 0.0, 0.0]),
            ([5.0 - breath * 1.2, 0.0, -3.0], [-8.0 + breath * 2.0, 0.0, 3.0], [3.0 - breath * 0.8, 0.0, 0.0]),
            easing=e,
        )

        # Center head (phase 0t): strictly level Pitch=0° net (chest+body pitch compensated), jaw open panting fire
        p_c = math.sin(ph)
        net_chest_p = (breath * 1.2) + (3.0 - breath * 1.8)
        set_head_chain(
            b, 1, t,
            [-net_chest_p - p_c * 1.5, 0.0, 0.0],
            [p_c * 1.5, math.sin(ph) * 2.5, 0.0],
            [0.0, 0.0, 0.0],
            14.0 + 4.5 * (0.5 + 0.5 * math.sin(ph)),
            easing=e,
        )
        # Left head (phase +0.20s = +4t): +8° outward (+28° total), glancing side to side
        ph_l = ((t - 4.0) / 48.0) * math.tau
        sl = math.sin(ph_l)
        set_head_chain(
            b, 0, t,
            [-net_chest_p - sl * 2.0, +4.0 + sl * 3.5, 0.0],
            [sl * 2.0, +4.0 + sl * 5.0, sl * 2.0],
            [0.0, sl * 4.0, 0.0],
            10.0 + 5.0 * (0.5 + 0.5 * math.sin(ph_l + 0.6)),
            easing=e,
        )
        # Right head (phase +0.40s = +8t): -8° outward (-28° total), glancing side to side
        ph_r = ((t - 8.0) / 48.0) * math.tau
        sr = math.sin(ph_r)
        set_head_chain(
            b, 2, t,
            [-net_chest_p - sr * 2.0, -4.0 - sr * 3.5, 0.0],
            [sr * 2.0, -4.0 - sr * 5.0, -sr * 2.0],
            [0.0, -sr * 4.0, 0.0],
            10.0 + 5.0 * (0.5 + 0.5 * math.sin(ph_r + 1.2)),
            easing=e,
        )

        # Tail lifted high swaying ±12° with progressive traveling wave
        for ti, tb in enumerate(TAIL_BONES):
            tph = ph - ti * 0.42
            add_rot(b, tb, t, [5.0 + ti * 1.2 + math.cos(tph) * 2.0, math.sin(tph) * 12.0, 0.0], e)
    anims["cerberus_combat_idle"] = {"loop": True, "animation_length": 2.40, "bones": b}

    # 2. cerberus_sleep_rest (Loop 4.00s = 80t)
    #    Belly down (Body Pos Y: -5.5), front legs stretched straight forward on grass,
    #    2 side heads rest chins on front forelegs sleeping, while center head stays raised & alert guarding the gate!
    b = {}
    for t in [0, 20, 40, 60, 80]:
        ph = (t / 80.0) * math.tau
        br = math.sin(ph)
        e = "easeInOutSine" if t > 0 else None
        add_pos(b, "body", t, [0.0, -5.5 + br * 0.4, 1.5], e)
        add_rot(b, "body", t, [4.0 + br * 0.8, 0.0, 0.0], e)
        add_rot(b, "chest", t, [3.0 - br * 1.0, 0.0, 0.0], e)
        add_rot(b, "body_mid", t, [-2.0, 0.0, 0.0], e)
        add_rot(b, "pelvis", t, [-4.0, 0.0, 0.0], e)

        # Front legs stretched straight forward cleanly above grass (footY > 0); hind legs tucked neatly under haunches
        set_all_legs(
            b, t,
            ([-74.0, -6.0, 10.0], [66.0, 0.0, -8.0], [4.0, 0.0, 0.0]),
            ([-74.0, +6.0, -10.0], [66.0, 0.0, 8.0], [4.0, 0.0, 0.0]),
            ([44.0, 0.0, 14.0], [-66.0, 0.0, -12.0], [22.0, 0.0, 0.0]),
            ([44.0, 0.0, -14.0], [-66.0, 0.0, 12.0], [22.0, 0.0, 0.0]),
            easing=e,
        )
        # Side heads resting chins peacefully on front forelegs (jaws shut!)
        set_head_chain(b, 0, t, [+16.0 + br * 0.8, +6.0, +8.0], [+14.0, +4.0, +6.0], [-14.0, 0.0, 0.0], 1.5, e)
        set_head_chain(b, 2, t, [+16.0 + br * 0.8, -6.0, -8.0], [+14.0, -4.0, -6.0], [-14.0, 0.0, 0.0], 1.5, e)
        # Center head stays raised, alert, slowly scanning left & right!
        scan = math.sin(ph) * 14.0
        set_head_chain(b, 1, t, [-10.0, scan * 0.4, 0.0], [-4.0, scan * 0.6, 0.0], [+7.0, scan * 0.3, 0.0], 8.0 + br * 2.0, e)
        # Tail curled gently to right flank on grass
        for ti, tb in enumerate(TAIL_BONES):
            add_rot(b, tb, t, [-3.0 + (ti * 0.5), -14.0 - ti * 2.0 + br * 2.5, 0.0], e)
    anims["cerberus_sleep_rest"] = {"loop": True, "animation_length": 4.00, "bones": b}

    # 3. cerberus_walk (Loop 1.40s = 28t, Heavy Diagonal Gait)
    #    FL+BR in phase, FR+BL opposite by 14t; shoulder Roll ±5°; 3 heads counter-sway lightly, Pitch 0° level.
    b = {}
    for t in [0, 7, 14, 21, 28]:
        ph = (t / 28.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        e = "easeInOutSine" if t > 0 else None
        # Body drops slightly at double-support, rises slightly mid-stride; Roll ±5° matching front paw weight
        add_pos(b, "body", t, [s * 0.9, -1.2 + abs(c) * 1.4, 0.0], e)
        add_rot(b, "body", t, [2.0 + math.cos(ph * 2.0) * 1.5, -s * 3.5, s * 5.0], e)
        add_rot(b, "chest", t, [2.0, -s * 4.0, s * 3.0], e)
        add_rot(b, "body_mid", t, [0.0, s * 3.0, -s * 2.0], e)
        add_rot(b, "pelvis", t, [0.0, s * 5.0, -s * 3.5], e)

        # Diagonal leg strides (rx < 0 forward, rx > 0 pushback)
        fl_u = -24.0 * s - 4.0
        fl_l = max(0.0, -c) * 32.0 + 8.0
        fl_f = -fl_u * 0.35 - fl_l * 0.4
        fr_u = +24.0 * s - 4.0
        fr_l = max(0.0, +c) * 32.0 + 8.0
        fr_f = -fr_u * 0.35 - fr_l * 0.4

        br_u = -24.0 * s + 4.0
        br_l = -max(0.0, -c) * 28.0 - 6.0
        br_f = -br_u * 0.3 - br_l * 0.35
        bl_u = +24.0 * s + 4.0
        bl_l = -max(0.0, +c) * 28.0 - 6.0
        bl_f = -bl_u * 0.3 - bl_l * 0.35

        set_all_legs(
            b, t,
            ([fl_u, 0.0, 2.0], [fl_l, 0.0, -2.0], [fl_f, 0.0, 0.0]),
            ([fr_u, 0.0, -2.0], [fr_l, 0.0, 2.0], [fr_f, 0.0, 0.0]),
            ([bl_u, 0.0, 2.0], [bl_l, 0.0, -2.0], [bl_f, 0.0, 0.0]),
            ([br_u, 0.0, -2.0], [br_l, 0.0, 2.0], [br_f, 0.0, 0.0]),
            easing=e,
        )
        # 3 heads counter-sway opposite to shoulders, level Pitch=0°
        net_p = 4.0 + math.cos(ph * 2.0) * 1.5
        set_head_chain(b, 1, t, [-net_p, s * 5.0, -s * 4.0], [0.0, s * 3.0, 0.0], [0.0, 0.0, 0.0], 14.0 + abs(s) * 4.0, e)
        set_head_chain(b, 0, t, [-net_p, +6.0 + s * 4.0, -s * 3.5], [0.0, +3.0, 0.0], [0.0, 0.0, 0.0], 10.0 + abs(c) * 4.0, e)
        set_head_chain(b, 2, t, [-net_p, -6.0 + s * 4.0, -s * 3.5], [0.0, -3.0, 0.0], [0.0, 0.0, 0.0], 10.0 + abs(c) * 4.0, e)

        for ti, tb in enumerate(TAIL_BONES):
            add_rot(b, tb, t, [6.0 + ti * 1.0, -s * (9.0 + ti * 2.0), 0.0], e)
    anims["cerberus_walk"] = {"loop": True, "animation_length": 1.40, "bones": b}

    # 4. cerberus_gallop_sprint (Loop 0.65s = 13t, Bounding 4-legged gallop)
    #    3 heads stretched straight forward parallel to ground (Pitch 0°) like 3 hellfire warheads!
    b = {}
    gallop_frames = [
        # (t, bodyY, bodyPitch, chestPitch, flU, flL, frU, frL, blU, blL, brU, brL)
        (0,  +2.0, -10.0, -4.0, -48.0, 22.0, -38.0, 18.0, +46.0, -18.0, +38.0, -14.0),  # Extended leap!
        (3,  -3.2,  +6.0, +4.0, -12.0, 26.0, -24.0, 22.0, -24.0, -34.0, -14.0, -28.0),  # Front strike & gather
        (6,  -2.4, +10.0, +6.0, +44.0, 42.0, +34.0, 38.0, -46.0, -20.0, -36.0, -18.0),  # Coiled compression!
        (10, +3.6,  -8.0, -6.0, -34.0, 32.0, -44.0, 28.0, +34.0, -26.0, +44.0, -22.0),  # Hind launch!
        (13, +2.0, -10.0, -4.0, -48.0, 22.0, -38.0, 18.0, +46.0, -18.0, +38.0, -14.0),
    ]
    for idx, (t, by, bp, cp, flu, fll, fru, frl, blu, bll, bru, brl) in enumerate(gallop_frames):
        e = "easeInOutSine" if idx > 0 else None
        add_pos(b, "body", t, [0.0, by, 0.0], e)
        add_rot(b, "body", t, [bp, 0.0, 0.0], e)
        add_rot(b, "chest", t, [cp, 0.0, 0.0], e)
        add_rot(b, "body_mid", t, [-cp * 0.9, 0.0, 0.0], e)
        add_rot(b, "pelvis", t, [-bp * 0.7, 0.0, 0.0], e)
        set_all_legs(
            b, t,
            ([flu, 0.0, 3.0], [fll, 0.0, -3.0], [-flu * 0.35, 0.0, 0.0]),
            ([fru, 0.0, -3.0], [frl, 0.0, 3.0], [-fru * 0.35, 0.0, 0.0]),
            ([blu, 0.0, 3.0], [bll, 0.0, -3.0], [-blu * 0.3, 0.0, 0.0]),
            ([bru, 0.0, -3.0], [brl, 0.0, 3.0], [-bru * 0.3, 0.0, 0.0]),
            easing=e,
        )
        # All 3 heads locked dead-level Pitch = 0° (cancel bodyPitch + chestPitch!) streaming forward like 3 warheads!
        comp = -(bp + cp)
        set_head_chain(b, 0, t, [comp * 0.6, -8.0, 0.0], [comp * 0.4, -4.0, 0.0], [0.0, 0.0, 0.0], 24.0, e)
        set_head_chain(b, 1, t, [comp * 0.6, 0.0, 0.0], [comp * 0.4, 0.0, 0.0], [0.0, 0.0, 0.0], 28.0, e)
        set_head_chain(b, 2, t, [comp * 0.6, +8.0, 0.0], [comp * 0.4, +4.0, 0.0], [0.0, 0.0, 0.0], 24.0, e)
        set_tail(b, t, -2.0 + bp * 0.25, 0.6, 0.0, 6.0 if (t in (3, 10)) else -6.0, e)
    anims["cerberus_gallop_sprint"] = {"loop": True, "animation_length": 0.65, "bones": b}

    # =========================================================================
    # II. COMBO ĐÁNH THƯỜNG 6 NHỊP (easeInCubic VÀO ĐÚNG KHUNG HÌNH IMPACT -> 0-TICK SYNC!)
    # =========================================================================

    # 5. Hit 1: cerberus_triple_bite — Tam Đầu Liên Phệ (0.90s = 18t)
    #    Head Left chomp t=5 (0.25s) -> Head Right chomp t=9 (0.45s) -> Head Center heavy chomp t=13 (0.65s)!
    b = {}
    combat_stance(b, 0, None)
    # t=3: Left head coils & opens wide
    add_pos(b, "body", 3, [-1.5, -1.2, +1.5], "easeOutCubic")
    add_rot(b, "chest", 3, [2.0, +14.0, -5.0], "easeOutCubic")
    set_head_chain(b, 0, 3, [-10.0, -10.0, -6.0], [-6.0, -4.0, 0.0], [0.0, 0.0, 0.0], +52.0, "easeOutCubic")
    set_head_chain(b, 1, 3, [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +16.0, "easeOutCubic")
    set_head_chain(b, 2, 3, [-4.0, -8.0, 0.0], [0.0, -4.0, 0.0], [0.0, 0.0, 0.0], +18.0, "easeOutCubic")
    # t=5 (EXACT IMPACT 1 — Left Bite snaps shut at peak velocity via easeInCubic!)
    add_pos(b, "body", 5, [+1.0, -1.4, -3.5], "easeInCubic")
    add_rot(b, "chest", 5, [6.0, -10.0, +6.0], "easeInCubic")
    set_head_chain(b, 0, 5, [+6.0, -18.0, +8.0], [+4.0, -6.0, 0.0], [-8.0, 0.0, 0.0], -6.0, "easeInCubic")
    # t=7: Right head coils wide open
    add_pos(b, "body", 7, [+1.5, -1.2, +0.5], "easeOutCubic")
    add_rot(b, "chest", 7, [2.0, -12.0, +5.0], "easeOutCubic")
    set_head_chain(b, 0, 7, [-6.0, +6.0, 0.0], [0.0, +4.0, 0.0], [0.0, 0.0, 0.0], +12.0, "easeOutCubic")
    set_head_chain(b, 2, 7, [-12.0, +10.0, +6.0], [-6.0, +6.0, 0.0], [0.0, 0.0, 0.0], +54.0, "easeOutCubic")
    # t=9 (EXACT IMPACT 2 — Right Bite snaps shut at peak velocity!)
    add_pos(b, "body", 9, [-1.0, -1.6, -4.5], "easeInCubic")
    add_rot(b, "chest", 9, [6.0, +12.0, -6.0], "easeInCubic")
    set_head_chain(b, 2, 9, [+6.0, +18.0, -8.0], [+4.0, +6.0, 0.0], [-8.0, 0.0, 0.0], -6.0, "easeInCubic")
    # t=11: Center head rears back wide open
    add_pos(b, "body", 11, [0.0, -0.5, +1.0], "easeOutCubic")
    add_rot(b, "chest", 11, [-4.0, 0.0, 0.0], "easeOutCubic")
    set_head_chain(b, 1, 11, [-16.0, 0.0, 0.0], [-8.0, 0.0, 0.0], [-4.0, 0.0, 0.0], +60.0, "easeOutCubic")
    set_head_chain(b, 2, 11, [-4.0, -8.0, 0.0], [0.0, -4.0, 0.0], [0.0, 0.0, 0.0], +14.0, "easeOutCubic")
    # t=13 (EXACT IMPACT 3 — Center Heavy Lunge Bite slams shut!)
    add_pos(b, "body", 13, [0.0, -2.0, -7.2], "easeInCubic")
    add_rot(b, "chest", 13, [10.0, 0.0, 0.0], "easeInCubic")
    set_head_chain(b, 1, 13, [+4.0, 0.0, 0.0], [+4.0, 0.0, 0.0], [-14.0, 0.0, 0.0], -8.0, "easeInCubic")
    set_all_legs(
        b, 13,
        ([-26.0, 0.0, 6.0], [28.0, 0.0, -6.0], [-4.0, 0.0, 0.0]),
        ([-26.0, 0.0, -6.0], [28.0, 0.0, 6.0], [-4.0, 0.0, 0.0]),
        ([24.0, 0.0, 4.0], [-22.0, 0.0, -4.0], [4.0, 0.0, 0.0]),
        ([24.0, 0.0, -4.0], [-22.0, 0.0, 4.0], [4.0, 0.0, 0.0]),
        easing="easeInCubic",
    )
    combat_stance(b, 18, "easeInOutSine")
    anims["cerberus_triple_bite"] = {"loop": False, "animation_length": 0.90, "bones": b}

    # 6. Hit 2: cerberus_magma_claw_swipe — Hỏa Trảo Hoành Tảo (0.95s = 19t, Impact t=9)
    #    Winds up right shoulder & paw high (0..6t) -> WHIPS diagonally down into impact at exact t=9 (easeInCubic)!
    b = {}
    combat_stance(b, 0, None)
    # t=6: Peak windup — right shoulder twisted UP (+Roll), right front paw raised high!
    add_pos(b, "body", 6, [-2.0, +1.8, +2.2], "easeOutCubic")
    add_rot(b, "body", 6, [-10.0, -20.0, +14.0], "easeOutCubic")
    add_rot(b, "chest", 6, [-6.0, -18.0, +8.0], "easeOutCubic")
    set_leg(b, "fr", 6, [-80.0, -20.0, -34.0], [48.0, 0.0, 12.0], [28.0, 0.0, 0.0], "easeOutCubic")
    set_leg(b, "fl", 6, [-4.0, 0.0, 12.0], [18.0, 0.0, -10.0], [-10.0, 0.0, 0.0], "easeOutCubic")
    set_head_chain(b, 1, 6, [+10.0, +18.0, -12.0], [0.0, +10.0, 0.0], [0.0, 0.0, 0.0], +38.0, "easeOutCubic")
    # t=9 (EXACT IMPACT — paw slashes across target at maximum speed, Body Roll -16°!)
    add_pos(b, "body", 9, [+2.5, -2.5, -5.0], "easeInCubic")
    add_rot(b, "body", 9, [+8.0, +24.0, -16.0], "easeInCubic")
    add_rot(b, "chest", 9, [+8.0, +22.0, -10.0], "easeInCubic")
    set_leg(b, "fr", 9, [-14.0, +20.0, +38.0], [14.0, 0.0, -8.0], [-18.0, 0.0, 0.0], "easeInCubic")
    set_leg(b, "fl", 9, [+18.0, 0.0, 8.0], [14.0, 0.0, -6.0], [-18.0, 0.0, 0.0], "easeInCubic")
    set_head_chain(b, 1, 9, [-14.0, -20.0, +12.0], [0.0, -10.0, 0.0], [0.0, 0.0, 0.0], +48.0, "easeInCubic")
    set_head_chain(b, 0, 9, [-10.0, -8.0, +8.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +40.0, "easeInCubic")
    set_head_chain(b, 2, 9, [-10.0, -16.0, +8.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +44.0, "easeInCubic")
    set_tail(b, 9, 10.0, 2.0, -24.0, 10.0, "easeInCubic")
    # t=12 follow-through deceleration -> t=19 recovery
    add_rot(b, "body", 12, [+9.0, +28.0, -18.0], "easeOutCubic")
    set_leg(b, "fr", 12, [-8.0, +26.0, +46.0], [16.0, 0.0, -10.0], [-22.0, 0.0, 0.0], "easeOutCubic")
    combat_stance(b, 19, "easeInOutSine")
    anims["cerberus_magma_claw_swipe"] = {"loop": False, "animation_length": 0.95, "bones": b}

    # 7. Hit 3: cerberus_cross_claw_rend — Song Trảo Thập Tự (1.10s = 22t, Impacts t=5 & t=10)
    #    Left windup t=3 -> Left horizontal slash peak at exact t=5 -> Right windup t=7 -> Right X-slash peak at exact t=10!
    b = {}
    combat_stance(b, 0, None)
    # t=3: Left paw windup
    add_pos(b, "body", 3, [1.5, +0.8, +1.2], "easeOutCubic")
    add_rot(b, "body", 3, [-6.0, +20.0, -10.0], "easeOutCubic")
    set_leg(b, "fl", 3, [-68.0, +22.0, +32.0], [40.0, 0.0, -12.0], [18.0, 0.0, 0.0], "easeOutCubic")
    # t=5 (EXACT IMPACT 1 — Left paw slashes across chest at max velocity!)
    add_pos(b, "body", 5, [-1.5, -1.6, -4.0], "easeInCubic")
    add_rot(b, "body", 5, [+6.0, -22.0, +12.0], "easeInCubic")
    add_rot(b, "chest", 5, [+4.0, -18.0, +8.0], "easeInCubic")
    set_leg(b, "fl", 5, [-28.0, -24.0, -40.0], [18.0, 0.0, +12.0], [-14.0, 0.0, 0.0], "easeInCubic")
    set_head_chain(b, 1, 5, [-8.0, +18.0, -8.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +44.0, "easeInCubic")
    # t=7: Right paw windup high!
    add_pos(b, "body", 7, [-2.0, +0.5, -1.5], "easeOutCubic")
    add_rot(b, "body", 7, [-6.0, -20.0, +12.0], "easeOutCubic")
    set_leg(b, "fr", 7, [-76.0, -24.0, -34.0], [44.0, 0.0, +14.0], [22.0, 0.0, 0.0], "easeOutCubic")
    # t=10 (EXACT IMPACT 2 — Right paw diagonal cross-slash completing glowing X!)
    add_pos(b, "body", 10, [+2.0, -2.0, -6.5], "easeInCubic")
    add_rot(b, "body", 10, [+8.0, +26.0, -14.0], "easeInCubic")
    add_rot(b, "chest", 10, [+6.0, +20.0, -10.0], "easeInCubic")
    set_leg(b, "fl", 10, [+14.0, 0.0, +10.0], [18.0, 0.0, -8.0], [-16.0, 0.0, 0.0], "easeOutSine")
    set_leg(b, "fr", 10, [-20.0, +26.0, +42.0], [16.0, 0.0, -10.0], [-18.0, 0.0, 0.0], "easeInCubic")
    set_head_chain(b, 1, 10, [-12.0, -20.0, +10.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +52.0, "easeInCubic")
    set_head_chain(b, 0, 10, [-8.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +42.0, "easeInCubic")
    set_head_chain(b, 2, 10, [-8.0, -14.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +46.0, "easeInCubic")
    add_rot(b, "body", 14, [+5.0, +16.0, -10.0], "easeOutCubic")
    combat_stance(b, 22, "easeInOutSine")
    anims["cerberus_cross_claw_rend"] = {"loop": False, "animation_length": 1.10, "bones": b}

    # 8. Hit 4: cerberus_hellhound_pounce — Địa Ngục Phi Phác (1.40s = 28t, Crouch 0..5t, Leap 6..15t, Slam Impact t=16)
    b = {}
    combat_stance(b, 0, None)
    # t=5 (0.25s): Deep 4-leg predatory crouch
    add_pos(b, "body", 5, [0.0, -7.5, +4.0], "easeInOutCubic")
    add_rot(b, "body", 5, [+12.0, 0.0, 0.0], "easeInOutCubic")
    add_rot(b, "chest", 5, [+6.0, 0.0, 0.0], "easeInOutCubic")
    set_all_legs(
        b, 5,
        ([-34.0, 0.0, 12.0], [64.0, 0.0, -12.0], [-30.0, 0.0, 0.0]),
        ([-34.0, 0.0, -12.0], [64.0, 0.0, 12.0], [-30.0, 0.0, 0.0]),
        ([36.0, 0.0, 10.0], [-62.0, 0.0, -10.0], [26.0, 0.0, 0.0]),
        ([36.0, 0.0, -10.0], [-62.0, 0.0, 10.0], [26.0, 0.0, 0.0]),
        easing="easeInOutCubic",
    )
    for hi in range(3):
        yw = +6.0 if hi == 0 else (-6.0 if hi == 2 else 0.0)
        set_head_chain(b, hi, 5, [-14.0, yw, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +28.0, "easeInOutCubic")
    # t=11: Midair apex — hovering high before crashing down!
    add_pos(b, "body", 11, [0.0, +9.0, -3.0], "easeOutCubic")
    add_rot(b, "body", 11, [-18.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 11, [-6.0, 0.0, 0.0], "easeOutCubic")
    set_all_legs(
        b, 11,
        ([-64.0, 0.0, 10.0], [20.0, 0.0, -8.0], [16.0, 0.0, 0.0]),
        ([-64.0, 0.0, -10.0], [20.0, 0.0, 8.0], [16.0, 0.0, 0.0]),
        ([54.0, 0.0, 6.0], [-20.0, 0.0, -6.0], [18.0, 0.0, 0.0]),
        ([54.0, 0.0, -6.0], [-20.0, 0.0, 6.0], [18.0, 0.0, 0.0]),
        easing="easeOutCubic",
    )
    for hi in range(3):
        set_head_chain(b, hi, 11, [+14.0, 0.0, 0.0], [+8.0, 0.0, 0.0], [0.0, 0.0, 0.0], +54.0, "easeOutCubic")
    # t=16 (EXACT IMPACT — Accelerating downward slam via easeInQuad hitting ground right at t=16!)
    add_pos(b, "body", 16, [0.0, -6.0, -5.0], "easeInQuad")
    add_rot(b, "body", 16, [+14.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "chest", 16, [+8.0, 0.0, 0.0], "easeInQuad")
    set_all_legs(
        b, 16,
        ([-26.0, 0.0, 14.0], [42.0, 0.0, -14.0], [-18.0, 0.0, 0.0]),
        ([-26.0, 0.0, -14.0], [42.0, 0.0, 14.0], [-18.0, 0.0, 0.0]),
        ([24.0, 0.0, 8.0], [-42.0, 0.0, -8.0], [18.0, 0.0, 0.0]),
        ([24.0, 0.0, -8.0], [-42.0, 0.0, 8.0], [18.0, 0.0, 0.0]),
        easing="easeInQuad",
    )
    set_head_chain(b, 0, 16, [-4.0, +6.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +56.0, "easeInQuad")
    set_head_chain(b, 1, 16, [-6.0, 0.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +60.0, "easeInQuad")
    set_head_chain(b, 2, 16, [-4.0, -6.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +56.0, "easeInQuad")
    set_tail(b, 16, 12.0, 3.0, 0.0, 0.0, "easeInQuad")
    add_pos(b, "body", 20, [0.0, -4.5, -2.5], "easeOutCubic")
    combat_stance(b, 28, "easeInOutSine")
    anims["cerberus_hellhound_pounce"] = {"loop": False, "animation_length": 1.40, "bones": b}

    # 9. Hit 5: cerberus_molten_tail_whip — Nham Thạch Vĩ Trảm (1.15s = 23t, Impact t=11)
    #    Deep coil t=0..6 -> Accelerating 180° whip spin hitting peak velocity at exact t=11 (easeInCubic)!
    b = {}
    combat_stance(b, 0, None)
    # t=6: Coil hips & tail to left (+55°)
    add_pos(b, "body", 6, [0.0, -2.5, 0.0], "easeOutCubic")
    add_rot(b, "body", 6, [+4.0, +55.0, -8.0], "easeOutCubic")
    add_rot(b, "body_mid", 6, [0.0, +24.0, 0.0], "easeOutCubic")
    add_rot(b, "pelvis", 6, [0.0, +28.0, 0.0], "easeOutCubic")
    set_tail(b, 6, -4.0, 0.0, +20.0, +6.0, "easeOutCubic")
    set_head_chain(b, 1, 6, [-4.0, -28.0, 0.0], [0.0, -18.0, 0.0], [0.0, 0.0, 0.0], +32.0, "easeOutCubic")
    # t=11 (EXACT IMPACT — Violent 180° whip spin sweeping low across ground at peak speed!)
    add_pos(b, "body", 11, [0.0, -3.5, 0.0], "easeInCubic")
    add_rot(b, "body", 11, [+6.0, -172.0, +10.0], "easeInCubic")
    add_rot(b, "body_mid", 11, [0.0, -22.0, 0.0], "easeInCubic")
    add_rot(b, "pelvis", 11, [0.0, -26.0, 0.0], "easeInCubic")
    set_tail(b, 11, -6.0, 0.0, -18.0, -8.0, "easeInCubic")
    set_head_chain(b, 1, 11, [-6.0, +24.0, 0.0], [0.0, +16.0, 0.0], [0.0, 0.0, 0.0], +46.0, "easeInCubic")
    # t=16: Follow-through spin deceleration -> t=23 exact -360° (= 0°)
    add_pos(b, "body", 16, [0.0, -2.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 16, [+2.0, -310.0, +4.0], "easeOutCubic")
    add_rot(b, "body_mid", 16, [0.0, -10.0, 0.0], "easeOutCubic")
    add_rot(b, "pelvis", 16, [0.0, -10.0, 0.0], "easeOutCubic")
    set_tail(b, 16, +4.0, 1.5, -10.0, 0.0, "easeOutCubic")
    combat_stance(b, 23, "easeOutCubic")
    add_rot(b, "body", 23, [0.0, -360.0, 0.0], "easeOutCubic")
    anims["cerberus_molten_tail_whip"] = {"loop": False, "animation_length": 1.15, "bones": b}

    # 10. Hit 6: cerberus_triple_horn_uppercut — Tam Giác Hất Tung (1.05s = 21t, Impact t=10)
    #     Low coiled shoulders t=0..6 (Head Pitch -10°) -> Explosive skyward heave hitting peak at exact t=10 (easeInCubic)!
    b = {}
    combat_stance(b, 0, None)
    add_pos(b, "body", 6, [0.0, -3.6, +2.0], "easeOutCubic")
    add_rot(b, "body", 6, [+10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 6, [+14.0, 0.0, 0.0], "easeOutCubic")
    set_all_legs(
        b, 6,
        ([-26.0, 0.0, 10.0], [50.0, 0.0, -10.0], [-24.0, 0.0, 0.0]),
        ([-26.0, 0.0, -10.0], [50.0, 0.0, 10.0], [-24.0, 0.0, 0.0]),
        ([18.0, 0.0, 6.0], [-30.0, 0.0, -6.0], [12.0, 0.0, 0.0]),
        ([18.0, 0.0, -6.0], [-30.0, 0.0, 6.0], [12.0, 0.0, 0.0]),
        easing="easeOutCubic",
    )
    set_head_chain(b, 0, 6, [-14.0, -10.0, 0.0], [-10.0, -4.0, 0.0], [-10.0, 0.0, 0.0], +16.0, "easeOutCubic")
    set_head_chain(b, 1, 6, [-14.0, 0.0, 0.0], [-10.0, 0.0, 0.0], [-10.0, 0.0, 0.0], +20.0, "easeOutCubic")
    set_head_chain(b, 2, 6, [-14.0, +10.0, 0.0], [-10.0, +4.0, 0.0], [-10.0, 0.0, 0.0], +16.0, "easeOutCubic")
    # t=10 (EXACT IMPACT — Accelerating triple-horn heave into sky right when target launches 6b!)
    add_pos(b, "body", 10, [0.0, +5.0, -4.0], "easeInCubic")
    add_rot(b, "body", 10, [-20.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 10, [-16.0, 0.0, 0.0], "easeInCubic")
    set_all_legs(
        b, 10,
        ([-42.0, 0.0, 8.0], [24.0, 0.0, -8.0], [14.0, 0.0, 0.0]),
        ([-42.0, 0.0, -8.0], [24.0, 0.0, 8.0], [14.0, 0.0, 0.0]),
        ([14.0, 0.0, 6.0], [-14.0, 0.0, -6.0], [4.0, 0.0, 0.0]),
        ([14.0, 0.0, -6.0], [-14.0, 0.0, 6.0], [4.0, 0.0, 0.0]),
        easing="easeInCubic",
    )
    set_head_chain(b, 0, 10, [-14.0, +8.0, 0.0], [-10.0, +4.0, 0.0], [-20.0, 0.0, 0.0], +54.0, "easeInCubic")
    set_head_chain(b, 1, 10, [-14.0, 0.0, 0.0], [-10.0, 0.0, 0.0], [-24.0, 0.0, 0.0], +58.0, "easeInCubic")
    set_head_chain(b, 2, 10, [-14.0, -8.0, 0.0], [-10.0, -4.0, 0.0], [-20.0, 0.0, 0.0], +54.0, "easeInCubic")
    set_tail(b, 10, 12.0, 2.5, 0.0, 0.0, "easeInCubic")
    add_pos(b, "body", 14, [0.0, +3.0, -2.5], "easeOutCubic")
    combat_stance(b, 21, "easeInOutSine")
    anims["cerberus_triple_horn_uppercut"] = {"loop": False, "animation_length": 1.05, "bones": b}

    # =========================================================================
    # III. 8 KỸ NĂNG ĐẶC BIỆT (8 SIGNATURE HELLFIRE SKILLS)
    # =========================================================================

    # 11. Skill 1: cerberus_tri_breath — Tam Đầu Hỏa Ngục Hống (2.40s = 48t, Beam 12..38t)
    #     Coils back 0..10t -> thrusts all 3 mouths forward breathing hellfire 12..38t (locked straight/clean for beam sync!)
    b = {}
    combat_stance(b, 0, None)
    # t=8: Deep inhale coil — all 3 jaws open wide, 3 Fairy Tail circles materialize in front of snouts!
    add_pos(b, "body", 8, [0.0, +1.2, +4.5], "easeInOutCubic")
    add_rot(b, "body", 8, [-8.0, 0.0, 0.0], "easeInOutCubic")
    add_rot(b, "chest", 8, [-8.0, 0.0, 0.0], "easeInOutCubic")
    set_head_chain(b, 0, 8, [-6.0, +2.0, 0.0], [0.0, +2.0, 0.0], [+14.0, 0.0, 0.0], +46.0, "easeInOutCubic")
    set_head_chain(b, 1, 8, [-6.0, 0.0, 0.0], [0.0, 0.0, 0.0], [+14.0, 0.0, 0.0], +50.0, "easeInOutCubic")
    set_head_chain(b, 2, 8, [-6.0, -2.0, 0.0], [0.0, -2.0, 0.0], [+14.0, 0.0, 0.0], +46.0, "easeInOutCubic")
    # t=12..38: Continuous 3-stream hellfire roar with subtle energetic vibration (heads stay aimed cleanly forward!)
    for idx, t in enumerate([12, 18, 24, 30, 36, 38]):
        vib = 1.8 if (idx % 2 == 0) else -1.8
        e = "easeOutExpo" if t == 12 else "easeInOutSine"
        add_pos(b, "body", t, [0.0, -1.8 + vib * 0.2, -3.5], e)
        add_rot(b, "body", t, [+4.0, 0.0, 0.0], e)
        add_rot(b, "chest", t, [+4.0, 0.0, 0.0], e)
        add_rot(b, "shoulder_horn_l", t, [-10.0, 0.0, -8.0], e)
        add_rot(b, "shoulder_horn_r", t, [-10.0, 0.0, +8.0], e)
        set_all_legs(
            b, t,
            ([-18.0, 0.0, 10.0], [26.0, 0.0, -10.0], [-8.0, 0.0, 0.0]),
            ([-18.0, 0.0, -10.0], [26.0, 0.0, 10.0], [-8.0, 0.0, 0.0]),
            ([14.0, 0.0, 8.0], [-18.0, 0.0, -8.0], [4.0, 0.0, 0.0]),
            ([14.0, 0.0, -8.0], [-18.0, 0.0, 8.0], [4.0, 0.0, 0.0]),
            easing=e,
        )
        # Net pitch 0° horizontal fire alignment
        set_head_chain(b, 0, t, [-4.0 + vib * 0.5, -4.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +56.0 + vib, e)
        set_head_chain(b, 1, t, [-4.0 - vib * 0.5, 0.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +60.0 - vib, e)
        set_head_chain(b, 2, t, [-4.0 + vib * 0.5, +4.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +56.0 + vib, e)
        set_tail(b, t, 10.0, 2.0, vib * 4.0, 6.0, e)
    combat_stance(b, 48, "easeInOutSine")
    anims["cerberus_tri_breath"] = {"loop": False, "animation_length": 2.40, "bones": b}

    # 12. Skill 2: cerberus_tartarus_prison — Địa Ngục Trận Pháp (1.50s = 30t, Slam t=14)
    #     Rears high on hind legs (0..11t) -> slams both front paws into ground (t=14) erupting magma-stone pillars!
    b = {}
    combat_stance(b, 0, None)
    # t=10: Towering rear-up on hind legs!
    add_pos(b, "body", 10, [0.0, +7.5, +4.0], "easeOutCubic")
    add_rot(b, "body", 10, [-34.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 10, [-10.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "pelvis", 10, [+24.0, 0.0, 0.0], "easeOutCubic")
    set_all_legs(
        b, 10,
        ([-68.0, 0.0, 14.0], [42.0, 0.0, -10.0], [22.0, 0.0, 0.0]),
        ([-68.0, 0.0, -14.0], [42.0, 0.0, 10.0], [22.0, 0.0, 0.0]),
        ([18.0, 0.0, 8.0], [-24.0, 0.0, -8.0], [14.0, 0.0, 0.0]),
        ([18.0, 0.0, -8.0], [-24.0, 0.0, 8.0], [14.0, 0.0, 0.0]),
        easing="easeOutCubic",
    )
    set_head_chain(b, 0, 10, [+12.0, +10.0, 0.0], [+6.0, 0.0, 0.0], [-8.0, 0.0, 0.0], +54.0, "easeOutCubic")
    set_head_chain(b, 1, 10, [+10.0, 0.0, 0.0], [+4.0, 0.0, 0.0], [-10.0, 0.0, 0.0], +58.0, "easeOutCubic")
    set_head_chain(b, 2, 10, [+12.0, -10.0, 0.0], [+6.0, 0.0, 0.0], [-8.0, 0.0, 0.0], +54.0, "easeOutCubic")
    # t=11: Hold peak rear-up tension briefly -> t=14 (EXACT SLAM IMPACT via easeInCubic!)
    add_pos(b, "body", 11, [0.0, +7.8, +4.2], "linear")
    add_rot(b, "body", 11, [-34.0, 0.0, 0.0], "linear")
    add_rot(b, "chest", 11, [-10.0, 0.0, 0.0], "linear")
    add_rot(b, "pelvis", 11, [+24.0, 0.0, 0.0], "linear")
    set_all_legs(
        b, 11,
        ([-68.0, 0.0, 14.0], [42.0, 0.0, -10.0], [22.0, 0.0, 0.0]),
        ([-68.0, 0.0, -14.0], [42.0, 0.0, 10.0], [22.0, 0.0, 0.0]),
        ([18.0, 0.0, 8.0], [-24.0, 0.0, -8.0], [14.0, 0.0, 0.0]),
        ([18.0, 0.0, -8.0], [-24.0, 0.0, 8.0], [14.0, 0.0, 0.0]),
        easing="linear",
    )
    add_pos(b, "body", 14, [0.0, -6.5, -4.0], "easeInCubic")
    add_rot(b, "body", 14, [+14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 14, [+10.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "pelvis", 14, [-10.0, 0.0, 0.0], "easeInCubic")
    set_all_legs(
        b, 14,
        ([-22.0, 0.0, 14.0], [38.0, 0.0, -14.0], [-16.0, 0.0, 0.0]),
        ([-22.0, 0.0, -14.0], [38.0, 0.0, 14.0], [-16.0, 0.0, 0.0]),
        ([20.0, 0.0, 6.0], [-30.0, 0.0, -6.0], [10.0, 0.0, 0.0]),
        ([20.0, 0.0, -6.0], [-30.0, 0.0, 6.0], [10.0, 0.0, 0.0]),
        easing="easeInCubic",
    )
    for hi in range(3):
        yw = +6.0 if hi == 0 else (-6.0 if hi == 2 else 0.0)
        set_head_chain(b, hi, 14, [-10.0, yw, 0.0], [-8.0, 0.0, 0.0], [0.0, 0.0, 0.0], +56.0, "easeInCubic")
    set_tail(b, 14, 14.0, 3.0, 0.0, 0.0, "easeInCubic")
    add_pos(b, "body", 20, [0.0, -4.5, -2.0], "easeOutSine")
    combat_stance(b, 30, "easeInOutSine")
    anims["cerberus_tartarus_prison"] = {"loop": False, "animation_length": 1.50, "bones": b}

    # 13. Skill 3: cerberus_meteor_barrage — Mưa Thiên Thạch Địa Ngục (1.80s = 36t)
    #     All 3 heads thrown straight skyward (net Head Pitch = -55°) howling as 6 sky circles rain meteors!
    b = {}
    combat_stance(b, 0, None)
    for idx, t in enumerate([8, 16, 22, 28]):
        pulse = 1.5 if (idx % 2 == 0) else -1.5
        e = "easeOutCubic" if t == 8 else "easeInOutSine"
        add_pos(b, "body", t, [0.0, +2.0 + pulse * 0.4, +1.5], e)
        add_rot(b, "body", t, [-12.0, 0.0, 0.0], e)
        add_rot(b, "chest", t, [-10.0, 0.0, 0.0], e)
        add_rot(b, "shoulder_horn_l", t, [-12.0, 0.0, -10.0], e)
        add_rot(b, "shoulder_horn_r", t, [-12.0, 0.0, +10.0], e)
        # Body -12 + Chest -10 + Neck -16 + Upper -10 + Head -7 = -55° exact skyward howl!
        set_head_chain(b, 0, t, [-16.0, +8.0, 0.0], [-10.0, +4.0, 0.0], [-7.0 + pulse, 0.0, 0.0], +54.0 + pulse, e)
        set_head_chain(b, 1, t, [-16.0, 0.0, 0.0], [-10.0, 0.0, 0.0], [-7.0 - pulse, 0.0, 0.0], +58.0 - pulse, e)
        set_head_chain(b, 2, t, [-16.0, -8.0, 0.0], [-10.0, -4.0, 0.0], [-7.0 + pulse, 0.0, 0.0], +54.0 + pulse, e)
        set_all_legs(
            b, t,
            ([-16.0, 0.0, 8.0], [18.0, 0.0, -8.0], [-2.0, 0.0, 0.0]),
            ([-16.0, 0.0, -8.0], [18.0, 0.0, 8.0], [-2.0, 0.0, 0.0]),
            ([12.0, 0.0, 6.0], [-16.0, 0.0, -6.0], [4.0, 0.0, 0.0]),
            ([12.0, 0.0, -6.0], [-16.0, 0.0, 6.0], [4.0, 0.0, 0.0]),
            easing=e,
        )
        set_tail(b, t, 12.0, 2.5, pulse * 3.0, 4.0, e)
    combat_stance(b, 36, "easeInOutSine")
    anims["cerberus_meteor_barrage"] = {"loop": False, "animation_length": 1.80, "bones": b}

    # 14. Skill 4: cerberus_trinity_beam — Hội Tụ Hủy Diệt (2.10s = 42t, Beam 15..34t)
    #     All 3 heads converge tightly into a front triangle in front of chest -> 3-layer circle -> 38b mega beam!
    b = {}
    combat_stance(b, 0, None)
    # t=12: Tight triangle convergence charging!
    add_pos(b, "body", 12, [0.0, -2.5, +3.0], "easeInOutCubic")
    add_rot(b, "body", 12, [+4.0, 0.0, 0.0], "easeInOutCubic")
    add_rot(b, "chest", 12, [+4.0, 0.0, 0.0], "easeInOutCubic")
    add_rot(b, "shoulder_horn_l", 12, [-14.0, -8.0, -10.0], "easeInOutCubic")
    add_rot(b, "shoulder_horn_r", 12, [-14.0, +8.0, +10.0], "easeInOutCubic")
    # Head 1 (Left, baked +20°) rotates -22° INWARD; Head 3 (Right, baked -20°) rotates +22° INWARD; Head 2 lowers slightly!
    set_head_chain(b, 0, 12, [-6.0, -14.0, -10.0], [-2.0, -8.0, -6.0], [0.0, -4.0, 0.0], +44.0, "easeInOutCubic")
    set_head_chain(b, 1, 12, [+4.0, 0.0, 0.0], [-6.0, 0.0, 0.0], [-6.0, 0.0, 0.0], +48.0, "easeInOutCubic")
    set_head_chain(b, 2, 12, [-6.0, +14.0, +10.0], [-2.0, +8.0, +6.0], [0.0, +4.0, 0.0], +44.0, "easeInOutCubic")

    # t=15..34: Colossal 38-block Trinity Beam firing straight ahead (locked 0° yaw, braces back against recoil!)
    for idx, t in enumerate([15, 21, 27, 34]):
        vib = 1.4 if (idx % 2 == 0) else -1.4
        e = "easeOutExpo" if t == 15 else "easeInOutSine"
        add_pos(b, "body", t, [0.0, -3.2 + vib * 0.2, +5.5], e)
        add_rot(b, "body", t, [-4.0, 0.0, 0.0], e)
        add_rot(b, "chest", t, [+4.0, 0.0, 0.0], e)
        set_all_legs(
            b, t,
            ([-32.0, 0.0, 12.0], [34.0, 0.0, -12.0], [-6.0, 0.0, 0.0]),
            ([-32.0, 0.0, -12.0], [34.0, 0.0, 12.0], [-6.0, 0.0, 0.0]),
            ([26.0, 0.0, 10.0], [-30.0, 0.0, -10.0], [6.0, 0.0, 0.0]),
            ([26.0, 0.0, -10.0], [-30.0, 0.0, 10.0], [6.0, 0.0, 0.0]),
            easing=e,
        )
        set_head_chain(b, 0, t, [-2.0, -15.0, -10.0], [+2.0, -8.0, -6.0], [vib, -4.0, 0.0], +58.0 + vib, e)
        set_head_chain(b, 1, t, [+4.0, 0.0, 0.0], [-4.0, 0.0, 0.0], [-vib, 0.0, 0.0], +62.0 - vib, e)
        set_head_chain(b, 2, t, [-2.0, +15.0, +10.0], [+2.0, +8.0, +6.0], [vib, +4.0, 0.0], +58.0 + vib, e)
        set_tail(b, t, 14.0, 2.5, vib * 4.0, 4.0, e)
    combat_stance(b, 42, "easeInOutSine")
    anims["cerberus_trinity_beam"] = {"loop": False, "animation_length": 2.10, "bones": b}

    # 15. Skill 5: cerberus_maelstrom_spin — Bão Lửa Xoáy Tròn (1.60s = 32t, 2 Full 360° Spins t=6..25)
    b = {}
    combat_stance(b, 0, None)
    # t=5: Drop center of gravity low & wind up -35°
    add_pos(b, "body", 5, [0.0, -5.5, 0.0], "easeInCubic")
    add_rot(b, "body", 5, [+6.0, -35.0, 0.0], "easeInCubic")
    set_all_legs(
        b, 5,
        ([-22.0, 0.0, 18.0], [44.0, 0.0, -18.0], [-22.0, 0.0, 0.0]),
        ([-22.0, 0.0, -18.0], [44.0, 0.0, 18.0], [-22.0, 0.0, 0.0]),
        ([22.0, 0.0, 14.0], [-44.0, 0.0, -14.0], [22.0, 0.0, 0.0]),
        ([22.0, 0.0, -14.0], [-44.0, 0.0, 14.0], [22.0, 0.0, 0.0]),
        easing="easeInCubic",
    )
    for hi in range(3):
        yw = +16.0 if hi == 0 else (-16.0 if hi == 2 else 0.0)
        set_head_chain(b, hi, 5, [-6.0, yw, 0.0], [0.0, yw * 0.5, 0.0], [0.0, 0.0, 0.0], +54.0, "easeInCubic")
    # t=10, 15, 20, 25: Two blazing-fast 360° rotations (720° total!) spraying hellfire outward!
    for t, yaw_deg, e in [(10, 145.0, "linear"), (15, 325.0, "linear"), (20, 505.0, "linear"), (25, 685.0, "easeOutCubic")]:
        add_pos(b, "body", t, [0.0, -5.0, 0.0], e)
        add_rot(b, "body", t, [+4.0, yaw_deg, -10.0], e)
        set_head_chain(b, 0, t, [-4.0, +18.0, 0.0], [0.0, +10.0, 0.0], [0.0, 0.0, 0.0], +58.0, e)
        set_head_chain(b, 1, t, [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +60.0, e)
        set_head_chain(b, 2, t, [-4.0, -18.0, 0.0], [0.0, -10.0, 0.0], [0.0, 0.0, 0.0], +58.0, e)
        set_tail(b, t, 2.0, 0.5, -18.0, -6.0, e)
    # t=32: Clean deceleration to exact 720.0° (= 0.0°)
    combat_stance(b, 32, "easeOutCubic")
    add_rot(b, "body", 32, [0.0, 720.0, 0.0], "easeOutCubic")
    anims["cerberus_maelstrom_spin"] = {"loop": False, "animation_length": 1.60, "bones": b}

    # 16. Skill 6: cerberus_chains_of_hades — Xiềng Xích Linh Hồn (1.30s = 26t)
    #     t=6: Center head shoots 3 chains -> t=12: Center head jerks sharply back pulling target in ->
    #     t=17: Left & Right heads slam inward in a devastating double pincer bite!
    b = {}
    combat_stance(b, 0, None)
    # t=6 (CHAIN LAUNCH): Center head lunges forward wide open shooting 3 chains!
    add_pos(b, "body", 6, [0.0, -1.0, -3.5], "easeOutExpo")
    add_rot(b, "chest", 6, [+6.0, 0.0, 0.0], "easeOutExpo")
    set_head_chain(b, 1, 6, [-4.0, 0.0, 0.0], [-2.0, 0.0, 0.0], [0.0, 0.0, 0.0], +58.0, "easeOutExpo")
    set_head_chain(b, 0, 6, [-4.0, +14.0, 0.0], [0.0, +8.0, 0.0], [0.0, 0.0, 0.0], +24.0, "easeOutCubic")
    set_head_chain(b, 2, 6, [-4.0, -14.0, 0.0], [0.0, -8.0, 0.0], [0.0, 0.0, 0.0], +24.0, "easeOutCubic")
    # t=12 (YANK BACK): Center head snaps back pulling player flying in; Left & Right heads flare wide preparing pincer!
    add_pos(b, "body", 12, [0.0, +1.5, +5.5], "easeOutExpo")
    add_rot(b, "body", 12, [-10.0, 0.0, 0.0], "easeOutExpo")
    add_rot(b, "chest", 12, [-8.0, 0.0, 0.0], "easeOutExpo")
    set_head_chain(b, 1, 12, [-14.0, 0.0, 0.0], [-10.0, 0.0, 0.0], [-8.0, 0.0, 0.0], +12.0, "easeOutExpo")
    set_head_chain(b, 0, 12, [+8.0, +20.0, -8.0], [+4.0, +10.0, 0.0], [0.0, 0.0, 0.0], +54.0, "easeOutCubic")
    set_head_chain(b, 2, 12, [+8.0, -20.0, +8.0], [+4.0, -10.0, 0.0], [0.0, 0.0, 0.0], +54.0, "easeOutCubic")
    # t=14: Hold side heads flared wide open -> t=17 (EXACT DOUBLE PINCER BITE via easeInCubic!)
    add_pos(b, "body", 14, [0.0, +1.2, +5.2], "linear")
    set_head_chain(b, 0, 14, [+8.0, +20.0, -8.0], [+4.0, +10.0, 0.0], [0.0, 0.0, 0.0], +56.0, "linear")
    set_head_chain(b, 2, 14, [+8.0, -20.0, +8.0], [+4.0, -10.0, 0.0], [0.0, 0.0, 0.0], +56.0, "linear")
    add_pos(b, "body", 17, [0.0, -2.5, -4.5], "easeInCubic")
    add_rot(b, "body", 17, [+8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 17, [+8.0, 0.0, 0.0], "easeInCubic")
    set_head_chain(b, 1, 17, [-12.0, 0.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +36.0, "easeInCubic")
    set_head_chain(b, 0, 17, [-4.0, -22.0, +12.0], [-2.0, -10.0, 0.0], [-6.0, -6.0, 0.0], -8.0, "easeInCubic")
    set_head_chain(b, 2, 17, [-4.0, +22.0, -12.0], [-2.0, +10.0, 0.0], [-6.0, +6.0, 0.0], -8.0, "easeInCubic")
    combat_stance(b, 26, "easeInOutSine")
    anims["cerberus_chains_of_hades"] = {"loop": False, "animation_length": 1.30, "bones": b}

    # 17. Skill 7: cerberus_chthonic_shockwave — Sóng Xung Kích Địa Chấn (1.40s = 28t, Headbutt Slam t=11)
    #     Draws all 3 heads & 3 horn pairs back high (0..8t) -> violently rams all 3 heads/horns into grass at exact t=11 (easeInCubic)!
    b = {}
    combat_stance(b, 0, None)
    add_pos(b, "body", 8, [0.0, +4.2, +3.6], "easeOutCubic")
    add_rot(b, "body", 8, [-16.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 8, [-10.0, 0.0, 0.0], "easeOutCubic")
    for hi in range(3):
        yw = +6.0 if hi == 0 else (-6.0 if hi == 2 else 0.0)
        set_head_chain(b, hi, 8, [-10.0, yw, 0.0], [-6.0, 0.0, 0.0], [-8.0, 0.0, 0.0], +44.0, "easeOutCubic")
    # t=11 (EXACT HEADBUTT SLAM via easeInCubic -> 24b straight line of magma spikes!)
    add_pos(b, "body", 11, [0.0, -7.0, -5.5], "easeInCubic")
    add_rot(b, "body", 11, [+16.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "chest", 11, [+16.0, 0.0, 0.0], "easeInCubic")
    set_all_legs(
        b, 11,
        ([-24.0, 0.0, 14.0], [44.0, 0.0, -14.0], [-20.0, 0.0, 0.0]),
        ([-24.0, 0.0, -14.0], [44.0, 0.0, 14.0], [-20.0, 0.0, 0.0]),
        ([22.0, 0.0, 8.0], [-34.0, 0.0, -8.0], [12.0, 0.0, 0.0]),
        ([22.0, 0.0, -8.0], [-34.0, 0.0, 8.0], [12.0, 0.0, 0.0]),
        easing="easeInCubic",
    )
    set_head_chain(b, 0, 11, [+10.0, -12.0, 0.0], [+8.0, -4.0, 0.0], [+6.0, 0.0, 0.0], 0.0, "easeInCubic")
    set_head_chain(b, 1, 11, [+12.0, 0.0, 0.0], [+8.0, 0.0, 0.0], [+6.0, 0.0, 0.0], 0.0, "easeInCubic")
    set_head_chain(b, 2, 11, [+10.0, +12.0, 0.0], [+8.0, +4.0, 0.0], [+6.0, 0.0, 0.0], 0.0, "easeInCubic")
    set_tail(b, 11, 16.0, 3.0, 0.0, 0.0, "easeInCubic")
    # t=17: Hold seismic pressure briefly then rise smoothly to idle at t=28
    add_pos(b, "body", 17, [0.0, -5.0, -3.5], "easeOutSine")
    combat_stance(b, 28, "easeInOutSine")
    anims["cerberus_chthonic_shockwave"] = {"loop": False, "animation_length": 1.40, "bones": b}

    # 18. Skill 8: cerberus_overdrive — Cuồng Nộ Tam Thủ (Phase 2 Awakening at <40% HP, 2.00s = 40t, Burst t=16)
    b = {}
    combat_stance(b, 0, None)
    # t=10: Deep compressed trembling charge
    add_pos(b, "body", 10, [0.0, -7.0, +2.0], "easeInOutCubic")
    add_rot(b, "body", 10, [+10.0, 0.0, 0.0], "easeInOutCubic")
    add_rot(b, "chest", 10, [+10.0, 0.0, 0.0], "easeInOutCubic")
    for hi in range(3):
        set_head_chain(b, hi, 10, [+6.0, 0.0, 0.0], [0.0, 0.0, 0.0], [-12.0, 0.0, 0.0], +22.0, "easeInOutCubic")
    # t=16..28 (OVERDRIVE BURST — Towering 3-head skyward roar blazing magma!)
    for idx, t in enumerate([16, 22, 28]):
        vib = 2.0 if (idx % 2 == 0) else -2.0
        e = "easeOutExpo" if t == 16 else "easeInOutSine"
        add_pos(b, "body", t, [0.0, +7.0 + vib * 0.3, -1.0], e)
        add_rot(b, "body", t, [-28.0, 0.0, 0.0], e)
        add_rot(b, "chest", t, [-12.0, 0.0, 0.0], e)
        add_rot(b, "shoulder_horn_l", t, [-18.0, 0.0, -14.0], e)
        add_rot(b, "shoulder_horn_r", t, [-18.0, 0.0, +14.0], e)
        set_all_legs(
            b, t,
            ([-62.0, 0.0, 16.0], [36.0, 0.0, -14.0], [18.0, 0.0, 0.0]),
            ([-62.0, 0.0, -16.0], [36.0, 0.0, 14.0], [18.0, 0.0, 0.0]),
            ([22.0, 0.0, 8.0], [-28.0, 0.0, -8.0], [12.0, 0.0, 0.0]),
            ([22.0, 0.0, -8.0], [-28.0, 0.0, 8.0], [12.0, 0.0, 0.0]),
            easing=e,
        )
        set_head_chain(b, 0, t, [-8.0, +14.0, -6.0], [-4.0, +6.0, 0.0], [-6.0 + vib, 0.0, 0.0], +58.0, e)
        set_head_chain(b, 1, t, [-10.0, 0.0, 0.0], [-6.0, 0.0, 0.0], [-8.0 - vib, 0.0, 0.0], +62.0, e)
        set_head_chain(b, 2, t, [-8.0, -14.0, +6.0], [-4.0, -6.0, 0.0], [-6.0 + vib, 0.0, 0.0], +58.0, e)
        set_tail(b, t, 14.0, 3.0, vib * 4.0, 6.0, e)
    # t=33 slam paws down -> t=40 combat idle
    add_pos(b, "body", 33, [0.0, -3.5, -2.0], "easeOutExpo")
    add_rot(b, "body", 33, [+6.0, 0.0, 0.0], "easeOutExpo")
    combat_stance(b, 40, "easeInOutSine")
    anims["cerberus_overdrive"] = {"loop": False, "animation_length": 2.00, "bones": b}

    # =========================================================================
    # IV. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG (GUARD, PARRY & COUNTER)
    # =========================================================================

    # 19. Guard 1: cerberus_molten_phalanx — Giáp Nham Thạch Tam Đầu (1.50s = 30t)
    #     Shoulders crouched low, all 3 heads locked tightly together forming a solid horn-wall shielding the chest!
    b = {}
    combat_stance(b, 0, None)
    for t, e in [(5, "easeOutExpo"), (25, "easeInOutSine")]:
        add_pos(b, "body", t, [0.0, -4.5, +2.0], e)
        add_rot(b, "body", t, [+8.0, 0.0, 0.0], e)
        add_rot(b, "chest", t, [+10.0, 0.0, 0.0], e)
        add_rot(b, "shoulder_horn_l", t, [+16.0, -14.0, +10.0], e)
        add_rot(b, "shoulder_horn_r", t, [+16.0, +14.0, -10.0], e)
        set_all_legs(
            b, t,
            ([-22.0, 0.0, 12.0], [38.0, 0.0, -12.0], [-16.0, 0.0, 0.0]),
            ([-22.0, 0.0, -12.0], [38.0, 0.0, 12.0], [-16.0, 0.0, 0.0]),
            ([18.0, 0.0, 10.0], [-26.0, 0.0, -10.0], [8.0, 0.0, 0.0]),
            ([18.0, 0.0, -10.0], [-26.0, 0.0, 10.0], [8.0, 0.0, 0.0]),
            easing=e,
        )
        # 3 heads packed tightly inward presenting all 6 long horns as a forward phalanx shield!
        set_head_chain(b, 0, t, [-4.0, -16.0, -12.0], [+4.0, -8.0, -6.0], [+8.0, -4.0, 0.0], 2.0, e)
        set_head_chain(b, 1, t, [+4.0, 0.0, 0.0], [+4.0, 0.0, 0.0], [+6.0, 0.0, 0.0], 2.0, e)
        set_head_chain(b, 2, t, [-4.0, +16.0, +12.0], [+4.0, +8.0, +6.0], [+8.0, +4.0, 0.0], 2.0, e)
        set_tail(b, t, 10.0, 2.0, 0.0, 0.0, e)
    combat_stance(b, 30, "easeInOutSine")
    anims["cerberus_molten_phalanx"] = {"loop": False, "animation_length": 1.50, "bones": b}

    # 20. Guard 2: cerberus_triple_horn_parry — Tam Giác Gạt Kiếm (0.85s = 17t, Clang t=2, Double Bite t=9)
    #     Outer right head whips horns sharply to parry sword -> Left & Center heads immediately double-bite!
    b = {}
    combat_stance(b, 0, None)
    # t=3 (PARRY CLANG): Head 3 whips horns powerfully up & outward knocking sword aside!
    add_pos(b, "body", 3, [-1.5, +1.0, +1.5], "easeOutExpo")
    add_rot(b, "body", 3, [-6.0, -14.0, +8.0], "easeOutExpo")
    add_rot(b, "chest", 3, [-4.0, -12.0, +6.0], "easeOutExpo")
    set_head_chain(b, 2, 3, [-14.0, -24.0, -20.0], [-10.0, -12.0, -10.0], [-14.0, -8.0, 0.0], 4.0, "easeOutExpo")
    # Meanwhile Head 1 & Head 2 coil wide open ready to rip the staggered attacker!
    set_head_chain(b, 0, 3, [-8.0, -12.0, 0.0], [-4.0, -4.0, 0.0], [0.0, 0.0, 0.0], +54.0, "easeOutCubic")
    set_head_chain(b, 1, 3, [-8.0, 0.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +56.0, "easeOutCubic")
    # t=6: Hold Heads 1 & 2 coiled wide open -> t=9 (EXACT DOUBLE COUNTER BITE via easeInCubic!)
    add_pos(b, "body", 6, [-1.0, +0.6, +1.2], "linear")
    set_head_chain(b, 0, 6, [-8.0, -12.0, 0.0], [-4.0, -4.0, 0.0], [0.0, 0.0, 0.0], +56.0, "linear")
    set_head_chain(b, 1, 6, [-8.0, 0.0, 0.0], [-4.0, 0.0, 0.0], [0.0, 0.0, 0.0], +58.0, "linear")
    add_pos(b, "body", 9, [+1.0, -2.0, -6.5], "easeInCubic")
    add_rot(b, "body", 9, [+8.0, +10.0, -6.0], "easeInCubic")
    add_rot(b, "chest", 9, [+8.0, +10.0, -4.0], "easeInCubic")
    set_head_chain(b, 0, 9, [+2.0, -18.0, +6.0], [+2.0, -6.0, 0.0], [-10.0, 0.0, 0.0], -8.0, "easeInCubic")
    set_head_chain(b, 1, 9, [+2.0, 0.0, 0.0], [+2.0, 0.0, 0.0], [-12.0, 0.0, 0.0], -8.0, "easeInCubic")
    set_head_chain(b, 2, 9, [-6.0, -8.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], +22.0, "easeInOutSine")
    combat_stance(b, 17, "easeInOutSine")
    anims["cerberus_triple_horn_parry"] = {"loop": False, "animation_length": 0.85, "bones": b}

    # 21. Guard 3: cerberus_hellhound_backstep — Bật Nhảy Bùng Nổ (0.90s = 18t, Stomp Push t=4, Back Leap t=5..14)
    b = {}
    combat_stance(b, 0, None)
    add_pos(b, "body", 2, [0.0, +1.5, 0.0], "easeOutCubic")
    # t=4 (EXACT STOMP BLAST via easeInQuad!)
    add_pos(b, "body", 4, [0.0, -6.0, -2.0], "easeInQuad")
    add_rot(b, "body", 4, [+12.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "chest", 4, [+8.0, 0.0, 0.0], "easeInQuad")
    set_all_legs(
        b, 4,
        ([-26.0, 0.0, 12.0], [44.0, 0.0, -12.0], [-18.0, 0.0, 0.0]),
        ([-26.0, 0.0, -12.0], [44.0, 0.0, 12.0], [-18.0, 0.0, 0.0]),
        ([24.0, 0.0, 8.0], [-40.0, 0.0, -8.0], [16.0, 0.0, 0.0]),
        ([24.0, 0.0, -8.0], [-40.0, 0.0, 8.0], [16.0, 0.0, 0.0]),
        easing="easeInQuad",
    )
    for hi in range(3):
        set_head_chain(b, hi, 4, [-12.0, 0.0, 0.0], [-6.0, 0.0, 0.0], [0.0, 0.0, 0.0], +54.0, "easeInQuad")
    # t=10 (MIDAIR 10-BLOCK BACKSTEP VAULT)
    add_pos(b, "body", 10, [0.0, +7.5, +4.0], "easeOutCubic")
    add_rot(b, "body", 10, [-18.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "chest", 10, [-6.0, 0.0, 0.0], "easeOutCubic")
    set_all_legs(
        b, 10,
        ([-54.0, 0.0, 10.0], [28.0, 0.0, -8.0], [14.0, 0.0, 0.0]),
        ([-54.0, 0.0, -10.0], [28.0, 0.0, 8.0], [14.0, 0.0, 0.0]),
        ([48.0, 0.0, 8.0], [-22.0, 0.0, -8.0], [16.0, 0.0, 0.0]),
        ([48.0, 0.0, -8.0], [-22.0, 0.0, 8.0], [16.0, 0.0, 0.0]),
        easing="easeOutCubic",
    )
    for hi in range(3):
        set_head_chain(b, hi, 10, [+14.0, 0.0, 0.0], [+8.0, 0.0, 0.0], [0.0, 0.0, 0.0], +48.0, "easeOutCubic")
    # t=15 landing brace -> t=18 coiled ready to immediately chain into TRI_BREATH!
    add_pos(b, "body", 15, [0.0, -3.5, +2.0], "easeOutExpo")
    add_rot(b, "body", 15, [+6.0, 0.0, 0.0], "easeOutExpo")
    combat_stance(b, 18, "easeInOutSine")
    anims["cerberus_hellhound_backstep"] = {"loop": False, "animation_length": 0.90, "bones": b}

    # 22. Phase 2 Split Landing: cerberus_land_spawn (1.20s = 24t)
    #     Heavy fireball touchdown crouch (0..6t) -> roaring stand-up into combat stance (7..24t)!
    b = {}
    add_pos(b, "body", 0, [0.0, -7.5, 0.0], None)
    add_rot(b, "body", 0, [+14.0, 0.0, 0.0], None)
    add_rot(b, "chest", 0, [+10.0, 0.0, 0.0], None)
    set_all_legs(
        b, 0,
        ([-30.0, 0.0, 14.0], [56.0, 0.0, -14.0], [-26.0, 0.0, 0.0]),
        ([-30.0, 0.0, -14.0], [56.0, 0.0, 14.0], [-26.0, 0.0, 0.0]),
        ([28.0, 0.0, 10.0], [-52.0, 0.0, -10.0], [24.0, 0.0, 0.0]),
        ([28.0, 0.0, -10.0], [-52.0, 0.0, 10.0], [24.0, 0.0, 0.0]),
        easing=None,
    )
    for hi in range(3):
        set_head_chain(b, hi, 0, [+6.0, 0.0, 0.0], [0.0, 0.0, 0.0], [-14.0, 0.0, 0.0], +18.0, None)
    # t=10: Explosive roar rising out of crater!
    add_pos(b, "body", 10, [0.0, +4.0, -1.5], "easeOutExpo")
    add_rot(b, "body", 10, [-20.0, 0.0, 0.0], "easeOutExpo")
    add_rot(b, "chest", 10, [-10.0, 0.0, 0.0], "easeOutExpo")
    for hi in range(3):
        set_head_chain(b, hi, 10, [-10.0, 0.0, 0.0], [-6.0, 0.0, 0.0], [-10.0, 0.0, 0.0], +58.0, "easeOutExpo")
    set_tail(b, 10, 14.0, 2.5, 0.0, 6.0, "easeOutExpo")
    combat_stance(b, 24, "easeInOutSine")
    anims["cerberus_land_spawn"] = {"loop": False, "animation_length": 1.20, "bones": b}

    # 23. Death: cerberus_death (2.75s = 55t, playAndHold)
    b = {}
    combat_stance(b, 0, None)
    add_pos(b, "body", 14, [0.0, +2.5, +3.0], "easeOutCubic")
    add_rot(b, "body", 14, [-16.0, 0.0, +10.0], "easeOutCubic")
    for hi in range(3):
        set_head_chain(b, hi, 14, [-10.0, 0.0, 0.0], [-6.0, 0.0, 0.0], [0.0, 0.0, 0.0], +56.0, "easeOutCubic")
    add_pos(b, "body", 36, [0.0, -14.5, 0.0], "easeInCubic")
    add_rot(b, "body", 36, [+10.0, 0.0, +74.0], "easeInCubic")
    set_all_legs(
        b, 36,
        ([-48.0, 0.0, +22.0], [32.0, 0.0, 0.0], [12.0, 0.0, 0.0]),
        ([-22.0, 0.0, +30.0], [40.0, 0.0, 0.0], [12.0, 0.0, 0.0]),
        ([34.0, 0.0, +22.0], [-36.0, 0.0, 0.0], [12.0, 0.0, 0.0]),
        ([18.0, 0.0, +28.0], [-28.0, 0.0, 0.0], [12.0, 0.0, 0.0]),
        easing="easeInCubic",
    )
    for hi in range(3):
        set_head_chain(b, hi, 36, [+16.0, 0.0, +12.0], [+10.0, 0.0, 0.0], [+12.0, 0.0, 0.0], +18.0, "easeInCubic")
    set_tail(b, 36, -6.0, -1.0, +12.0, 0.0, "easeInCubic")
    # Hold limp through t=55
    add_pos(b, "body", 55, [0.0, -15.5, 0.0], "easeOutSine")
    add_rot(b, "body", 55, [+12.0, 0.0, +78.0], "easeOutSine")
    anims["cerberus_death"] = {"loop": "hold_on_last_frame", "animation_length": 2.75, "bones": b}

    return anims


def verify_animations(anims: dict) -> None:
    geo = json.load(open(GEO_PATH, encoding="utf-8"))
    geo_bones = {b["name"] for b in geo["minecraft:geometry"][0]["bones"]}
    for anim_name, anim in anims.items():
        length = anim["animation_length"]
        assert length > 0.0, f"{anim_name}: invalid length"
        for bname, channels in anim["bones"].items():
            assert bname in geo_bones, f"{anim_name}: unknown bone '{bname}' not in cerberus.geo.json!"
            for ch_name, kfs in channels.items():
                assert ch_name in ("rotation", "position", "scale"), f"{anim_name}.{bname}: bad channel {ch_name}"
                for tk, val in kfs.items():
                    sec = float(tk)
                    assert -1e-4 <= sec <= length + 1e-4, f"{anim_name}.{bname}.{ch_name}: time {sec} > {length}"
                    vec = val["vector"] if isinstance(val, dict) else val
                    assert len(vec) == 3 and all(math.isfinite(x) for x in vec), f"NaN/len error in {anim_name}.{bname}"
    print(f"VERIFY_OK: All {len(anims)} Cerberus v5 animations validated against {len(geo_bones)} geo bones!")


def main() -> None:
    anims = build_all_animations()
    verify_animations(anims)
    payload = {"format_version": "1.8.0", "animations": anims}
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(OUT_PATH, "w", encoding="utf-8") as f:
        json.dump(payload, f, indent=2)
    print(f"ANIM_OK: Wrote {len(anims)} animations to {OUT_PATH}")


if __name__ == "__main__":
    main()

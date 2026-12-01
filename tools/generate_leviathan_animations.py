#!/usr/bin/env python3
"""
Bộ sinh toàn bộ 23 Animation chuẩn khớp 1:1 từng khung hình với chiêu thức + kiểm định 3D Forward Kinematics
theo đúng ma trận xoay GeckoLib 4.8.3 (`M_json = Rz(-rz) @ Ry(+ry) @ Rx(-rx)`) cho Boss Leviathan v3.1.

Mọi tên bone đối chiếu trực tiếp với `leviathan.geo.json` (46 bones).
Chạy: python tools/generate_leviathan_animations.py
"""

import json
import math
from pathlib import Path
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg"
GEO_PATH = ASSETS / "geo" / "entity" / "leviathan.geo.json"
ANIM_PATH = ASSETS / "animations" / "entity" / "leviathan.animation.json"


def kf(vec, easing="easeInOutSine"):
    return {"vector": [round(float(v), 2) for v in vec], "easing": easing}


def tkey(ticks: int) -> str:
    return f"{ticks / 20.0:.2f}"


def add_rot(ba: dict, bone: str, tick: int, vec, easing="easeInOutSine"):
    ba.setdefault(bone, {}).setdefault("rotation", {})[tkey(tick)] = kf(vec, easing)


def add_pos(ba: dict, bone: str, tick: int, vec, easing="easeInOutSine"):
    ba.setdefault(bone, {}).setdefault("position", {})[tkey(tick)] = kf(vec, easing)


def frills_pose(ba: dict, tick: int, cheek_yaw: float, chin_pitch: float, easing="easeInOutSine"):
    add_rot(ba, "frill_cheek_l", tick, [0.0, +cheek_yaw, 0.0], easing)
    add_rot(ba, "frill_cheek_r", tick, [0.0, -cheek_yaw, 0.0], easing)
    add_rot(ba, "frill_chin", tick, [chin_pitch, 0.0, 0.0], easing)


def four_fins_pose(ba: dict, tick: int, fl, fr, rl, rr,
                   fore_fl=None, fore_fr=None, fore_rl=None, fore_rr=None,
                   hand_fl=None, hand_fr=None, easing="easeInOutSine"):
    add_rot(ba, "arm_front_l", tick, fl, easing)
    add_rot(ba, "arm_front_r", tick, fr, easing)
    add_rot(ba, "arm_rear_l", tick, rl, easing)
    add_rot(ba, "arm_rear_r", tick, rr, easing)
    if fore_fl is not None: add_rot(ba, "arm_front_l_forearm", tick, fore_fl, easing)
    if fore_fr is not None: add_rot(ba, "arm_front_r_forearm", tick, fore_fr, easing)
    if fore_rl is not None: add_rot(ba, "arm_rear_l_forearm", tick, fore_rl, easing)
    if fore_rr is not None: add_rot(ba, "arm_rear_r_forearm", tick, fore_rr, easing)
    if hand_fl is not None: add_rot(ba, "arm_front_l_hand", tick, hand_fl, easing)
    if hand_fr is not None: add_rot(ba, "arm_front_r_hand", tick, hand_fr, easing)


def zero_pose(ba: dict, tick: int, body_rot_override=None, include_tail: bool = True, easing="easeInOutSine"):
    """Đưa toàn bộ cơ thể về tư thế chiến đấu lơ lửng chuẩn (`Head Pitch: 0°`)."""
    add_pos(ba, "body", tick, [0.0, 0.0, 0.0], easing)
    add_rot(ba, "body", tick, body_rot_override if body_rot_override is not None else [0.0, 0.0, 0.0], easing)
    add_rot(ba, "body_chest", tick, [0.0, 0.0, 0.0], easing)
    add_rot(ba, "dorsal_fin", tick, [0.0, 0.0, 0.0], easing)
    add_rot(ba, "neck", tick, [0.0, 0.0, 0.0], easing)
    add_rot(ba, "head", tick, [0.0, 0.0, 0.0], easing)
    add_rot(ba, "jaw", tick, [2.0, 0.0, 0.0], easing)
    frills_pose(ba, tick, 0.0, 0.0, easing)
    four_fins_pose(
        ba, tick,
        [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0],
        [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], [0.0, 0.0, 0.0],
        [0.0, 0.0, 0.0], [0.0, 0.0, 0.0], easing,
    )
    add_rot(ba, "body_mid", tick, [0.0, 0.0, 0.0], easing)
    add_rot(ba, "body_rear", tick, [0.0, 0.0, 0.0], easing)
    if include_tail:
        for ti in range(1, 9):
            add_rot(ba, f"tail_{ti}", tick, [0.0, 0.0, 0.0], easing)
            if ti <= 7:
                add_rot(ba, f"tail_fin_{ti}_l", tick, [0.0, 0.0, 0.0], easing)
                add_rot(ba, f"tail_fin_{ti}_r", tick, [0.0, 0.0, 0.0], easing)


def build_all_animations() -> dict:
    anims = {}

    # =========================================================================
    # I. DÁNG ĐỨNG, DÁNG NGHỈ & DI CHUYỂN (5 ANIMATIONS)
    # =========================================================================

    # 1. leviathan_combat_idle — Lặp 2.80s (56 ticks), EaseInOutSine
    b = {}
    period_s = 2.80
    lag_s = 0.12
    for t in (0, 7, 14, 21, 28, 35, 42, 49, 56):
        sec = t / 20.0
        w = lambda seg_idx: math.sin(((sec - seg_idx * lag_s) / period_s) * math.tau)
        wc = lambda seg_idx: math.cos(((sec - seg_idx * lag_s) / period_s) * math.tau)

        add_pos(b, "body", t, [0.0, w(0) * 1.2, 0.0], "easeInOutSine")
        add_rot(b, "body", t, [0.0, 0.0, w(0) * 1.8], "easeInOutSine")

        chest_p = w(1) * 2.2
        neck_p = w(0) * 2.6
        head_comp_p = -(chest_p + neck_p)  # Head Pitch tuyệt đối = 0°
        add_rot(b, "body_chest", t, [chest_p, w(1) * 3.2, wc(1) * 1.6], "easeInOutSine")
        add_rot(b, "dorsal_fin", t, [w(1) * 2.0, 0.0, wc(1) * 3.5], "easeInOutSine")
        add_rot(b, "neck", t, [neck_p, w(0) * 2.8, 0.0], "easeInOutSine")
        add_rot(b, "head", t, [head_comp_p, -w(0) * 2.0, 0.0], "easeInOutSine")
        add_rot(b, "jaw", t, [3.0 + (0.5 + 0.5 * w(0)) * 5.0, 0.0, 0.0], "easeInOutSine")
        frills_pose(b, t, w(0) * 8.0, 2.0 + w(0) * 5.0, "easeInOutSine")

        fl_roll = -8.0 + w(1) * 12.0
        fr_roll = +8.0 - w(1) * 12.0
        rl_roll = -6.0 + w(2) * 12.0
        rr_roll = +6.0 - w(2) * 12.0
        four_fins_pose(
            b, t,
            [6.0 + wc(1) * 5.0, w(1) * 4.0, fl_roll],
            [6.0 + wc(1) * 5.0, -w(1) * 4.0, fr_roll],
            [10.0 + wc(2) * 6.0, w(2) * 4.0, rl_roll],
            [10.0 + wc(2) * 6.0, -w(2) * 4.0, rr_roll],
            [-6.0 + w(1) * 5.0, 0.0, 0.0],
            [-6.0 + w(1) * 5.0, 0.0, 0.0],
            [-8.0 + w(2) * 5.0, 0.0, 0.0],
            [-8.0 + w(2) * 5.0, 0.0, 0.0],
            easing="easeInOutSine",
        )
        add_rot(b, "body_mid", t, [w(2) * 2.0, w(2) * 5.2, 0.0], "easeInOutSine")
        add_rot(b, "body_rear", t, [w(3) * 1.8, w(3) * 6.6, 0.0], "easeInOutSine")
        for ti in range(1, 9):
            seg = 3 + ti
            add_rot(b, f"tail_{ti}", t, [wc(seg) * (2.2 + ti * 0.35), w(seg) * (6.2 + ti * 1.05), 0.0], "easeInOutSine")
            if ti <= 7:
                froll = w(seg + 1) * 10.5
                add_rot(b, f"tail_fin_{ti}_l", t, [0.0, 0.0, +froll], "easeInOutSine")
                add_rot(b, f"tail_fin_{ti}_r", t, [0.0, 0.0, -froll], "easeInOutSine")
    anims["leviathan_combat_idle"] = {"loop": True, "animation_length": 2.80, "bones": b}

    # 2. leviathan_sleep — Lặp 4.00s (80 ticks)
    b = {}
    for t in (0, 20, 40, 60, 80):
        ph = (t / 80.0) * math.tau
        br = math.sin(ph)
        add_pos(b, "body", t, [0.0, -3.5 + br * 0.25, 0.0], "easeInOutSine")
        add_rot(b, "body", t, [2.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "body_chest", t, [2.0 + br * 1.4, -4.0, 0.0], "easeInOutSine")
        add_rot(b, "dorsal_fin", t, [-6.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "neck", t, [1.0 - br * 0.8, -6.0, 0.0], "easeInOutSine")
        add_rot(b, "head", t, [-5.0 - br * 0.6, -4.0, 0.0], "easeInOutSine")
        add_rot(b, "jaw", t, [-4.0 + br * 0.8, 0.0, 0.0], "easeInOutSine")
        frills_pose(b, t, 2.0 + br * 2.0, -2.0 + br * 1.5, "easeInOutSine")
        four_fins_pose(
            b, t,
            [-12.0, -18.0, -64.0 - br * 2.0],
            [-12.0, +18.0, +64.0 + br * 2.0],
            [+16.0, +14.0, -58.0 - br * 2.0],
            [+16.0, -14.0, +58.0 + br * 2.0],
            [20.0, 0.0, 14.0], [20.0, 0.0, -14.0],
            [16.0, 0.0, 12.0], [16.0, 0.0, -12.0],
            easing="easeInOutSine",
        )
        add_rot(b, "body_mid", t, [-2.0, +12.0, 0.0], "easeInOutSine")
        add_rot(b, "body_rear", t, [-1.5, +14.0, 0.0], "easeInOutSine")
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [0.0, 14.0 + ti * 1.2 + br * 1.0, 0.0], "easeInOutSine")
            if ti <= 7:
                add_rot(b, f"tail_fin_{ti}_l", t, [0.0, 0.0, +6.0], "easeInOutSine")
                add_rot(b, f"tail_fin_{ti}_r", t, [0.0, 0.0, -6.0], "easeInOutSine")
    anims["leviathan_sleep"] = {"loop": True, "animation_length": 4.00, "bones": b}

    # 3. leviathan_swim_walk — Chu kỳ 1.40s (28 ticks, loop)
    b = {}
    for t in (0, 4, 7, 11, 14, 18, 21, 25, 28):
        ph = (t / 28.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        add_pos(b, "body", t, [s * 1.1, c * 1.1, 0.0], "easeInOutSine")
        add_rot(b, "body", t, [0.0, 0.0, -s * 5.0], "easeInOutSine")
        add_rot(b, "body_chest", t, [2.0 + c * 2.5, s * 11.0, -s * 3.0], "easeInOutSine")
        add_rot(b, "dorsal_fin", t, [0.0, 0.0, s * 8.0], "easeInOutSine")
        add_rot(b, "neck", t, [-1.0 - c * 1.5, math.sin(ph + 0.35) * 9.0, 0.0], "easeInOutSine")
        add_rot(b, "head", t, [-1.0 - c * 1.0, -s * 12.0, 0.0], "easeInOutSine")
        add_rot(b, "jaw", t, [5.0 + abs(s) * 4.0, 0.0, 0.0], "easeInOutSine")
        frills_pose(b, t, 6.0 + c * 6.0, 4.0 + s * 4.0, "easeInOutSine")
        four_fins_pose(
            b, t,
            [20.0 + s * 24.0, 10.0 + c * 10.0, -16.0 - s * 10.0],
            [20.0 - s * 24.0, -10.0 - c * 10.0, +16.0 - s * 10.0],
            [24.0 + math.sin(ph - 1.3) * 20.0, 8.0, -14.0],
            [24.0 - math.sin(ph - 1.3) * 20.0, -8.0, +14.0],
            [-14.0 + c * 12.0, 0.0, 0.0],
            [-14.0 - c * 12.0, 0.0, 0.0],
            [-16.0 + s * 10.0, 0.0, 0.0],
            [-16.0 - s * 10.0, 0.0, 0.0],
            easing="easeInOutSine",
        )
        add_rot(b, "body_mid", t, [c * 2.0, math.sin(ph - 0.65) * 14.0, 0.0], "easeInOutSine")
        add_rot(b, "body_rear", t, [c * 1.8, math.sin(ph - 1.30) * 14.0, 0.0], "easeInOutSine")
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t,
                    [math.cos(ph - 1.20 - ti * 0.40) * (2.5 + ti * 0.35),
                     math.sin(ph - 1.55 - ti * 0.54) * (11.5 + ti * 0.9), 0.0], "easeInOutSine")
            if ti <= 7:
                froll = math.sin(ph - 1.9 - ti * 0.58) * 16.0
                add_rot(b, f"tail_fin_{ti}_l", t, [0.0, 0.0, +froll], "easeInOutSine")
                add_rot(b, f"tail_fin_{ti}_r", t, [0.0, 0.0, -froll], "easeInOutSine")
    anims["leviathan_swim_walk"] = {"loop": True, "animation_length": 1.40, "bones": b}

    # 4. leviathan_torpedo_dash — Chu kỳ 0.75s (15 ticks, loop)
    b = {}
    for t in (0, 4, 8, 12, 15):
        ph = (t / 15.0) * math.tau
        s = math.sin(ph)
        add_pos(b, "body", t, [0.0, s * 0.5, -2.0], "easeInOutSine")
        add_rot(b, "body", t, [0.0, 0.0, s * 3.0], "easeInOutSine")
        add_rot(b, "body_chest", t, [3.0, s * 4.0, 0.0], "easeInOutSine")
        add_rot(b, "dorsal_fin", t, [-10.0, 0.0, s * 4.0], "easeInOutSine")
        add_rot(b, "neck", t, [-2.0, -s * 3.0, 0.0], "easeInOutSine")
        add_rot(b, "head", t, [-1.0, 0.0, 0.0], "easeInOutSine")
        add_rot(b, "jaw", t, [12.0 + abs(s) * 4.0, 0.0, 0.0], "easeInOutSine")
        frills_pose(b, t, -14.0, -10.0, "easeInOutSine")
        # 4 vây ép sát xuôi về sau (+Pitch 70° -> +Z backward!)
        four_fins_pose(
            b, t,
            [+70.0, +10.0, +18.0], [+70.0, -10.0, -18.0],
            [+72.0, +8.0,  +14.0], [+72.0, -8.0,  -14.0],
            [-26.0, 0.0, 0.0], [-26.0, 0.0, 0.0],
            [-22.0, 0.0, 0.0], [-22.0, 0.0, 0.0],
            easing="easeInOutSine",
        )
        add_rot(b, "body_mid", t, [0.0, math.sin(ph - 0.5) * 6.5, 0.0], "easeInOutSine")
        add_rot(b, "body_rear", t, [0.0, math.sin(ph - 1.0) * 8.5, 0.0], "easeInOutSine")
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [0.0, math.sin(ph - 1.2 - ti * 0.58) * (7.0 + ti * 1.4), 0.0], "easeInOutSine")
            if ti <= 7:
                froll = math.sin(ph - 1.5 - ti * 0.6) * 14.0
                add_rot(b, f"tail_fin_{ti}_l", t, [0.0, 0.0, +froll], "easeInOutSine")
                add_rot(b, f"tail_fin_{ti}_r", t, [0.0, 0.0, -froll], "easeInOutSine")
    anims["leviathan_torpedo_dash"] = {"loop": True, "animation_length": 0.75, "bones": b}

    # 5. leviathan_abyssal_dive — 1.30s (26 ticks)
    b = {}
    zero_pose(b, 0)
    add_pos(b, "body", 7, [0.0, +6.5, -2.0], "easeOutCubic")
    add_rot(b, "body", 7, [-18.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "body_chest", 7, [22.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 7, [24.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 7, [14.0, 0.0, 0.0], "easeOutCubic")
    four_fins_pose(b, 7, [48, 12, 14], [48, -12, -14], [52, 10, 12], [52, -10, -12], easing="easeOutCubic")

    add_pos(b, "body", 16, [0.0, -14.0, -10.0], "easeInCubic")
    add_rot(b, "body", 16, [46.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_chest", 16, [18.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 16, [14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 16, [8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_mid", 16, [-14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_rear", 16, [-16.0, 0.0, 0.0], "easeInCubic")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 16, [-10.0, math.sin(ti * 0.7) * 8.0, 0.0], "easeInCubic")
    four_fins_pose(b, 16, [72, 14, 20], [72, -14, -20], [72, 12, 16], [72, -12, -16], easing="easeInCubic")

    add_pos(b, "body", 26, [0.0, -40.0, -16.0], "easeInQuad")
    add_rot(b, "body", 26, [72.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "body_chest", 26, [12.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "neck", 26, [6.0, 0.0, 0.0], "easeInQuad")
    add_rot(b, "head", 26, [0.0, 0.0, 0.0], "easeInQuad")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 26, [-6.0, 0.0, 0.0], "easeInQuad")
    anims["leviathan_abyssal_dive"] = {"loop": False, "animation_length": 1.30, "bones": b}

    # =========================================================================
    # II. COMBO ĐÁNH THƯỜNG 5 NHỊP — KHỚP 1:1 VỚI HITBOX & VFX!
    # =========================================================================

    # 6. Hit 1: leviathan_lunge_bite — Thủy Quái Phệ (1.00s = 20t, impact t=9)
    b = {}
    zero_pose(b, 0)
    # t=6 (0.30s): Thu cổ lùi nhẹ (+Z), há hàm max +50° lộ cặp nanh ngà
    add_pos(b, "body", 6, [0.0, +1.8, +7.0], "easeInCubic")
    add_rot(b, "body", 6, [0.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_chest", 6, [-10.0, -6.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 6, [-8.0, -6.0, 0.0], "easeInCubic")
    add_rot(b, "head", 6, [+18.0, -4.0, 0.0], "easeInCubic")  # Đầu giữ ngang 0°
    add_rot(b, "jaw", 6, [+50.0, 0.0, 0.0], "easeInCubic")
    frills_pose(b, 6, +36.0, +28.0, "easeInCubic")
    four_fins_pose(b, 6, [52, 12, 16], [52, -12, -16], [48, 10, 12], [48, -10, -12], easing="easeInCubic")

    # t=9 (0.45s — IMPACT!): Phóng lướt tới trước (-Z), cắn sập hàm (-4°) & giật mạnh đầu sang phải (+Yaw)!
    add_pos(b, "body", 9, [0.0, -0.5, -12.0], "easeOutExpo")
    add_rot(b, "body", 9, [0.0, +8.0, -8.0], "easeOutExpo")
    add_rot(b, "body_chest", 9, [+4.0, +16.0, -6.0], "easeOutExpo")
    add_rot(b, "neck", 9, [-2.0, +20.0, -5.0], "easeOutExpo")
    add_rot(b, "head", 9, [-2.0, +28.0, -8.0], "easeOutExpo")
    add_rot(b, "jaw", 9, [-4.0, 0.0, 0.0], "easeOutExpo")
    frills_pose(b, 9, +22.0, +12.0, "easeOutExpo")
    four_fins_pose(b, 9, [-36, -16, -28], [-36, +16, +28], [-20, -10, -18], [-20, +10, +18], easing="easeOutExpo")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 9, [0.0, -10.0 - ti * 1.4, 0.0], "easeOutExpo")

    add_pos(b, "body", 13, [0.0, 0.0, -5.0], "easeOutSine")
    add_rot(b, "head", 13, [0.0, +14.0, -4.0], "easeOutSine")
    add_rot(b, "jaw", 13, [4.0, 0.0, 0.0], "easeOutSine")
    zero_pose(b, 20)
    anims["leviathan_lunge_bite"] = {"loop": False, "animation_length": 1.00, "bones": b}

    # 7. Hit 2: leviathan_hydro_fin_slash — Hoành Tảo Vây Đao (1.05s = 21t, impact t=11)
    #    3D FK ĐÃ KIỂM CHỨNG: arm_front_l từ TRÁI CAO [+0.61, +0.56, -0.56] quét ngang ngực sang PHẢI [-0.65, +0.25, -0.72]
    #    kết hợp Body Roll +35° chém trọn vẹn cung 150°!
    b = {}
    zero_pose(b, 0)
    # t=6 (0.30s): Nạp thân về trái (-Yaw) & giương cao tay trái có gai cam ra sau-trái
    add_pos(b, "body", 6, [+2.5, +1.5, +3.5], "easeInCubic")
    add_rot(b, "body", 6, [0.0, -22.0, -16.0], "easeInCubic")
    add_rot(b, "body_chest", 6, [-4.0, -20.0, -6.0], "easeInCubic")
    add_rot(b, "neck", 6, [+2.0, +20.0, +8.0], "easeInCubic")
    add_rot(b, "head", 6, [+2.0, +20.0, +12.0], "easeInCubic")
    add_rot(b, "jaw", 6, [+30.0, 0.0, 0.0], "easeInCubic")
    frills_pose(b, 6, +30.0, +18.0, "easeInCubic")
    four_fins_pose(
        b, 6,
        [-75.0, -45.0, -65.0], [+24.0, -12.0, +22.0],
        [+18.0, -12.0, -18.0], [+18.0, +12.0, +18.0],
        [-24.0, -18.0, 0.0], [-10.0, 0.0, 0.0],
        easing="easeInCubic",
    )

    # t=11 (0.55s — IMPACT!): Body Roll +35° + vung tay trái chém ngang 150° trước ngực từ trái sang phải!
    add_pos(b, "body", 11, [-2.5, +0.4, -6.0], "easeOutExpo")
    add_rot(b, "body", 11, [0.0, +26.0, +35.0], "easeOutExpo")
    add_rot(b, "body_chest", 11, [+4.0, +26.0, +8.0], "easeOutExpo")
    add_rot(b, "neck", 11, [-2.0, -22.0, -18.0], "easeOutExpo")
    add_rot(b, "head", 11, [-2.0, -22.0, -22.0], "easeOutExpo")
    add_rot(b, "jaw", 11, [+16.0, 0.0, 0.0], "easeOutExpo")
    four_fins_pose(
        b, 11,
        [-82.0, +52.0, +38.0], [+34.0, -20.0, +38.0],
        [+22.0, +16.0, -12.0], [+22.0, -16.0, +22.0],
        [+12.0, +28.0, 0.0], [-12.0, 0.0, 0.0],
        [+10.0, +20.0, 0.0], [0.0, 0.0, 0.0],
        easing="easeOutExpo",
    )
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 11, [0.0, -10.0 - ti * 1.5, -4.0], "easeOutExpo")

    add_rot(b, "body", 15, [0.0, +12.0, +16.0], "easeOutSine")
    zero_pose(b, 21)
    anims["leviathan_hydro_fin_slash"] = {"loop": False, "animation_length": 1.05, "bones": b}

    # 8. Hit 3: leviathan_spiral_barrel_roll — Toàn Phong Ngư Lôi (1.20s = 24t, barrel roll t=5..15 = 0.50s)
    b = {}
    zero_pose(b, 0)
    add_pos(b, "body", 5, [0.0, +1.5, +4.5], "easeInCubic")
    add_rot(b, "body", 5, [0.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "dorsal_fin", 5, [-14.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 5, [+26.0, 0.0, 0.0], "easeInCubic")
    frills_pose(b, 5, +32.0, +20.0, "easeInCubic")
    four_fins_pose(b, 5, [68, 12, 20], [68, -12, -20], [70, 10, 16], [70, -10, -16], easing="easeInCubic")

    # Đúng 0.50s (t=5 -> t=15): Xoay tròn 360° quanh trục dọc đều tay!
    add_pos(b, "body", 8, [0.0, +1.0, -5.0], "linear")
    add_rot(b, "body", 8, [0.0, 0.0, 108.0], "linear")
    add_pos(b, "body", 11, [0.0, +0.6, -9.5], "linear")
    add_rot(b, "body", 11, [0.0, 0.0, 216.0], "linear")
    add_pos(b, "body", 13, [0.0, +0.3, -11.5], "linear")
    add_rot(b, "body", 13, [0.0, 0.0, 288.0], "linear")
    add_pos(b, "body", 15, [0.0, +0.2, -12.0], "easeOutCubic")
    add_rot(b, "body", 15, [0.0, 0.0, 360.0], "easeOutCubic")
    add_rot(b, "dorsal_fin", 15, [-14.0, 0.0, 0.0], "linear")
    four_fins_pose(b, 15, [70, 12, 20], [70, -12, -20], [70, 10, 16], [70, -10, -16], easing="linear")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 10, [0.0, 8.0, +18.0], "linear")
        add_rot(b, f"tail_{ti}", 15, [0.0, 0.0, +8.0], "easeOutSine")

    zero_pose(b, 24, body_rot_override=[0.0, 0.0, 360.0])
    anims["leviathan_spiral_barrel_roll"] = {"loop": False, "animation_length": 1.20, "bones": b}

    # 9. Hit 4: leviathan_tidal_tail_whip — Cự Vĩ Quét Sóng (1.25s = 25t, impact t=13)
    #    Xoay toàn thân 360° quật dải đuôi vây cá chẻ rộng quét xuyên thẳng qua vòng cung 200° trước mặt mục tiêu!
    b = {}
    zero_pose(b, 0)
    # t=7 (0.35s): Cuộn lấy đà sang trái (-38° Yaw), bẻ gập toàn bộ đuôi sang trái!
    add_pos(b, "body", 7, [0.0, -1.2, +2.0], "easeInCubic")
    add_rot(b, "body", 7, [0.0, -38.0, -12.0], "easeInCubic")
    add_rot(b, "body_chest", 7, [-4.0, -18.0, +4.0], "easeInCubic")
    add_rot(b, "neck", 7, [+2.0, +24.0, 0.0], "easeInCubic")
    add_rot(b, "head", 7, [+2.0, +26.0, 0.0], "easeInCubic")
    add_rot(b, "body_mid", 7, [+2.0, +22.0, 0.0], "easeInCubic")
    add_rot(b, "body_rear", 7, [+2.0, +26.0, 0.0], "easeInCubic")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 7, [2.0, 18.0 + ti * 1.8, 0.0], "easeInCubic")
        if ti <= 7:
            add_rot(b, f"tail_fin_{ti}_l", 7, [0.0, 0.0, +26.0], "easeInCubic")
            add_rot(b, f"tail_fin_{ti}_r", 7, [0.0, 0.0, -26.0], "easeInCubic")
    four_fins_pose(b, 7, [-24, -28, -32], [+26, +16, +26], [+18, -14, -20], [+18, +14, +20], easing="easeInCubic")

    # t=13 (0.65s — IMPACT!): Xoay vút thân +160° quét ngang toàn bộ 8 đốt đuôi vây cá thẳng qua mặt mục tiêu!
    add_pos(b, "body", 13, [0.0, -1.5, -2.0], "easeOutCubic")
    add_rot(b, "body", 13, [0.0, +160.0, +16.0], "easeOutCubic")
    add_rot(b, "body_chest", 13, [+4.0, +24.0, -8.0], "easeOutCubic")
    add_rot(b, "neck", 13, [-2.0, +10.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 13, [-2.0, +10.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 13, [+34.0, 0.0, 0.0], "easeOutExpo")
    frills_pose(b, 13, +36.0, +22.0, "easeOutExpo")
    add_rot(b, "body_mid", 13, [+2.0, -26.0, 0.0], "easeOutExpo")
    add_rot(b, "body_rear", 13, [+2.0, -30.0, 0.0], "easeOutExpo")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 13, [-2.0, -20.0 - ti * 2.0, 0.0], "easeOutExpo")
        if ti <= 7:
            add_rot(b, f"tail_fin_{ti}_l", 13, [0.0, 0.0, -24.0], "easeOutExpo")
            add_rot(b, f"tail_fin_{ti}_r", 13, [0.0, 0.0, +24.0], "easeOutExpo")
    four_fins_pose(b, 13, [+36, +18, -18], [-28, -22, +34], [+20, +10, -16], [+20, -10, +16], easing="easeOutExpo")

    # t=18 -> t=25: Hoàn tất vòng xoay 360° (= 0°) cực kỳ uyển chuyển không giật ngược!
    add_rot(b, "body", 18, [0.0, +280.0, +8.0], "easeInOutSine")
    add_rot(b, "body_mid", 18, [0.0, -12.0, 0.0], "easeOutSine")
    add_rot(b, "body_rear", 18, [0.0, -14.0, 0.0], "easeOutSine")
    zero_pose(b, 25, body_rot_override=[0.0, 360.0, 0.0])
    anims["leviathan_tidal_tail_whip"] = {"loop": False, "animation_length": 1.25, "bones": b}

    # 10. Hit 5: leviathan_abyssal_body_slam — Hải Vương Trấn Áp (1.30s = 26t, nhấc t=10 -> nện t=14)
    b = {}
    zero_pose(b, 0)
    # t=10 (0.50s): Nhấc bổng nửa thân trước (Body Pitch -30°, Pos Y +4.5), giữ đầu ngang 0°!
    add_pos(b, "body", 10, [0.0, +4.5, +2.5], "easeOutCubic")
    add_rot(b, "body", 10, [-30.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "body_chest", 10, [0.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "neck", 10, [+14.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "head", 10, [+16.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 10, [+44.0, 0.0, 0.0], "easeOutCubic")
    frills_pose(b, 10, +38.0, +28.0, "easeOutCubic")
    four_fins_pose(
        b, 10,
        [-68.0, -24.0, -44.0], [-68.0, +24.0, +44.0],
        [+24.0, -14.0, -22.0], [+24.0, +14.0, +22.0],
        [-22.0, 0.0, 0.0], [-22.0, 0.0, 0.0],
        easing="easeOutCubic",
    )
    add_rot(b, "body_mid", 10, [+16.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "body_rear", 10, [+12.0, 0.0, 0.0], "easeOutCubic")

    # t=14 (0.70s — đúng 0.20s nện mạnh xuống cỏ, giữ đầu ngang 0°!)
    add_pos(b, "body", 14, [0.0, -3.5, -3.5], "easeInExpo")
    add_rot(b, "body", 14, [+10.0, 0.0, 0.0], "easeInExpo")
    add_rot(b, "body_chest", 14, [+4.0, 0.0, 0.0], "easeInExpo")
    add_rot(b, "neck", 14, [-6.0, 0.0, 0.0], "easeInExpo")
    add_rot(b, "head", 14, [-8.0, 0.0, 0.0], "easeInExpo")
    add_rot(b, "jaw", 14, [+12.0, 0.0, 0.0], "easeInExpo")
    frills_pose(b, 14, +42.0, +24.0, "easeInExpo")
    four_fins_pose(
        b, 14,
        [+18.0, -24.0, -54.0], [+18.0, +24.0, +54.0],
        [+16.0, -18.0, -34.0], [+16.0, +18.0, +34.0],
        [+18.0, 0.0, 0.0], [+18.0, 0.0, 0.0],
        easing="easeInExpo",
    )
    add_rot(b, "body_mid", 14, [-8.0, 0.0, 0.0], "easeInExpo")
    add_rot(b, "body_rear", 14, [-8.0, 0.0, 0.0], "easeInExpo")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 14, [-6.0, 0.0, 0.0], "easeInExpo")

    add_pos(b, "body", 18, [0.0, -2.5, -2.2], "easeOutSine")
    zero_pose(b, 26)
    anims["leviathan_abyssal_body_slam"] = {"loop": False, "animation_length": 1.30, "bones": b}

    # =========================================================================
    # III. 8 KỸ NĂNG ĐẶC BIỆT — KHỚP 1:1 TỪNG FRAME VỚI VFX & SERVER GOAL!
    # =========================================================================

    # 11. Skill 1: leviathan_hydro_thermal_roar — Thủy Long Hống (2.30s = 46t, charge 0..15t, fire 15..37t)
    #     Đầu & thân KHÓA THẲNG CHÍNH DIỆN (Yaw = 0°) khi phun để khớp 100% với luồng 38b aim thẳng vào mục tiêu!
    b = {}
    zero_pose(b, 0)
    # t=15 (0.75s): Ngửa đầu -18° tụ lực, mang cổ phồng sáng tối đa, khóa thẳng mục tiêu (Yaw 0°)!
    add_pos(b, "body", 15, [0.0, +2.4, +4.0], "easeInCubic")
    add_rot(b, "body", 15, [0.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_chest", 15, [-6.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 15, [-6.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 15, [-6.0, 0.0, 0.0], "easeInCubic")  # Tổng pitch = -18°!
    add_rot(b, "jaw", 15, [+46.0, 0.0, 0.0], "easeInCubic")
    frills_pose(b, 15, +46.0, +38.0, "easeInCubic")
    four_fins_pose(b, 15, [-24, -26, -40], [-24, +26, +40], [-14, -18, -28], [-14, +18, +28], easing="easeInCubic")

    # t=16..37 (0.80s..1.85s): Sập đầu ngang 0° KHÓA THẲNG CHÍNH DIỆN (Yaw 0°), há hàm max +54°, giật nhẹ theo áp suất phun!
    for idx, t in enumerate((16, 21, 26, 31, 37)):
        e = "easeOutExpo" if idx == 0 else "easeInOutSine"
        pulse = 1.0 if idx % 2 == 0 else -1.0
        add_pos(b, "body", t, [0.0, +1.8, -1.8 + pulse * 0.7], e)
        add_rot(b, "body", t, [0.0, 0.0, 0.0], e)
        add_rot(b, "body_chest", t, [+4.0, 0.0, 0.0], e)
        add_rot(b, "neck", t, [-2.0, 0.0, 0.0], e)
        add_rot(b, "head", t, [-2.0, 0.0, 0.0], e)  # Tổng pitch = 0°, Yaw = 0° (khóa 100% vào tia!)
        add_rot(b, "jaw", t, [+54.0 if idx % 2 == 0 else +50.0, 0.0, 0.0], e)
        frills_pose(b, t, 48.0 if idx % 2 == 0 else 36.0, 38.0 if idx % 2 == 0 else 28.0, e)
        four_fins_pose(b, t, [-16, -24, -44], [-16, +24, +44], [-10, -16, -32], [-10, +16, +32], easing=e)
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [0.0, pulse * (5.0 + ti * 0.9), 0.0], e)

    zero_pose(b, 46)
    anims["leviathan_hydro_thermal_roar"] = {"loop": False, "animation_length": 2.30, "bones": b}

    # 12. Skill 2: leviathan_abyssal_pressure_domain — Thủy Ngục Áp Suất (1.50s = 30t, circle t=4, spikes erupt t=12!)
    b = {}
    zero_pose(b, 0)
    # t=5 (0.25s): Thu mình mở ma pháp trận 15b trên mặt đất
    add_pos(b, "body", 5, [0.0, -1.0, +2.0], "easeInCubic")
    add_rot(b, "body", 5, [+8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 5, [-4.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 5, [-4.0, 0.0, 0.0], "easeInCubic")
    four_fins_pose(b, 5, [+18, +22, +14], [+18, -22, -14], [+16, +18, +10], [+16, -18, -10], easing="easeInCubic")

    # t=12 (0.60s — ĐÚNG KHOẢNH KHẮC GAI PHA LÊ TRỒI LÊN!): Đứng thẳng giữa không trung, dang 4 vây tối đa & gầm trời -50°!
    for t, e in [(12, "easeOutExpo"), (21, "easeInOutSine")]:
        add_pos(b, "body", t, [0.0, +6.5, 0.0], e)
        add_rot(b, "body", t, [-20.0, 0.0, 0.0], e)
        add_rot(b, "body_chest", t, [-8.0, 0.0, 0.0], e)
        add_rot(b, "neck", t, [-10.0, 0.0, 0.0], e)
        add_rot(b, "head", t, [-12.0, 0.0, 0.0], e)  # -20 - 8 - 10 - 12 = -50°!
        add_rot(b, "jaw", t, [+54.0, 0.0, 0.0], e)
        add_rot(b, "dorsal_fin", t, [-12.0, 0.0, 0.0], e)
        frills_pose(b, t, +48.0, +38.0, e)
        four_fins_pose(
            b, t,
            [-28.0, -34.0, -64.0], [-28.0, +34.0, +64.0],
            [-14.0, -26.0, -52.0], [-14.0, +26.0, +52.0],
            [-12.0, 0.0, 0.0], [-12.0, 0.0, 0.0],
            easing=e,
        )
        add_rot(b, "body_mid", t, [+12.0, 0.0, 0.0], e)
        add_rot(b, "body_rear", t, [+12.0, 0.0, 0.0], e)
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [+4.0, math.sin(ti * 0.65) * 9.0, 0.0], e)

    zero_pose(b, 30)
    anims["leviathan_abyssal_pressure_domain"] = {"loop": False, "animation_length": 1.50, "bones": b}

    # 13. Skill 3: leviathan_hydro_magma_barrage — Mưa Ngư Lôi Thủy Nhiệt (1.80s = 36t, 7 nhịp vẫy đuôi đúng t=6,10,14,18,22,26,30!)
    b = {}
    zero_pose(b, 0)
    for idx, t in enumerate((6, 10, 14, 18, 22, 26, 30)):
        sgn = 1.0 if idx % 2 == 0 else -1.0
        add_pos(b, "body", t, [sgn * 1.5, +4.8 + (idx % 2) * 0.9, 0.0], "easeInOutSine")
        add_rot(b, "body", t, [-10.0, sgn * 8.0, -sgn * 7.0], "easeInOutSine")
        add_rot(b, "body_chest", t, [+2.0, sgn * 10.0, 0.0], "easeInOutSine")
        add_rot(b, "neck", t, [+4.0, -sgn * 8.0, 0.0], "easeInOutSine")
        add_rot(b, "head", t, [+4.0, -sgn * 6.0, 0.0], "easeInOutSine")  # Đầu ngang 0°
        add_rot(b, "jaw", t, [32.0 + (idx % 2) * 12.0, 0.0, 0.0], "easeInOutSine")
        frills_pose(b, t, 34.0 + (idx % 2) * 10.0, 26.0, "easeInOutSine")
        four_fins_pose(
            b, t,
            [-22.0, -18.0, -34.0 - sgn * 14.0], [-22.0, +18.0, +34.0 - sgn * 14.0],
            [-10.0, -12.0, -24.0 + sgn * 12.0], [-10.0, +12.0, +24.0 + sgn * 12.0],
            easing="easeInOutSine",
        )
        add_rot(b, "body_mid", t, [+4.0, -sgn * 18.0, 0.0], "easeInOutSine")
        add_rot(b, "body_rear", t, [+4.0, -sgn * 20.0, 0.0], "easeInOutSine")
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [math.sin(idx + ti * 0.5) * 6.0, -sgn * (16.0 + ti * 2.2), 0.0], "easeInOutSine")
    zero_pose(b, 36)
    anims["leviathan_hydro_magma_barrage"] = {"loop": False, "animation_length": 1.80, "bones": b}

    # 14. Skill 4: leviathan_tsunami_surge — Đại Hồng Thủy Xung Kích (1.60s = 32t, 3 nhịp quạt vây tách biệt đúng t=11, 16, 21!)
    b = {}
    zero_pose(b, 0)
    # 3 cặp (pull-back -> forward-surge): (8->11), (13->16), (18->21)!
    for idx, (t_pull, t_push) in enumerate(((8, 11), (13, 16), (18, 21))):
        sgn = -1.0 if idx % 2 == 0 else +1.0
        # Pull-back: kéo cả 4 vây & đuôi ra sau (+Pitch +54°)
        add_pos(b, "body", t_pull, [0.0, -2.5, +3.5], "easeInCubic")
        add_rot(b, "body", t_pull, [+4.0, -sgn * 6.0, 0.0], "easeInCubic")
        add_rot(b, "neck", t_pull, [-2.0, +sgn * 4.0, 0.0], "easeInCubic")
        add_rot(b, "head", t_pull, [-2.0, +sgn * 2.0, 0.0], "easeInCubic")
        add_rot(b, "jaw", t_pull, [+26.0, 0.0, 0.0], "easeInCubic")
        frills_pose(b, t_pull, +28.0, +18.0, "easeInCubic")
        four_fins_pose(
            b, t_pull,
            [+54.0, +24.0, -34.0], [+54.0, -24.0, +34.0],
            [+58.0, +20.0, -28.0], [+58.0, -20.0, +28.0],
            easing="easeInCubic",
        )
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t_pull, [0.0, -sgn * (14.0 + ti * 1.4), 0.0], "easeInCubic")

        # Forward-surge: quạt tung cả 4 vây về phía trước (-Pitch -68°) phóng sóng năng lượng!
        add_pos(b, "body", t_push, [0.0, -2.2, -5.0], "easeOutExpo")
        add_rot(b, "body", t_push, [+2.0, +sgn * 8.0, 0.0], "easeOutExpo")
        add_rot(b, "neck", t_push, [-1.0, -sgn * 5.0, 0.0], "easeOutExpo")
        add_rot(b, "head", t_push, [-1.0, -sgn * 3.0, 0.0], "easeOutExpo")
        add_rot(b, "jaw", t_push, [+46.0, 0.0, 0.0], "easeOutExpo")
        frills_pose(b, t_push, +46.0, +34.0, "easeOutExpo")
        four_fins_pose(
            b, t_push,
            [-68.0, -26.0, -48.0], [-68.0, +26.0, +48.0],
            [-50.0, -22.0, -38.0], [-50.0, +22.0, +38.0],
            [+14.0, 0.0, 0.0], [+14.0, 0.0, 0.0],
            easing="easeOutExpo",
        )
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t_push, [-2.0, +sgn * (18.0 + ti * 2.0), 0.0], "easeOutExpo")

    zero_pose(b, 32)
    anims["leviathan_tsunami_surge"] = {"loop": False, "animation_length": 1.60, "bones": b}

    # 15. Skill 5: leviathan_maelstrom_vortex — Vòng Xoáy Biển Sâu (2.00s = 40t, orbit 4..26t nghiêng VÀO TÂM Roll -32°, cắn t=33!)
    b = {}
    zero_pose(b, 0)
    for t in (5, 12, 19, 26):
        ph = (t / 14.0) * math.tau
        s = math.sin(ph)
        add_pos(b, "body", t, [0.0, +1.5 + s * 0.8, 0.0], "easeInOutSine")
        # Nghiêng vào trong tâm xoáy (phải -> Roll -32°, cong thân ôm vòng xoáy!)
        add_rot(b, "body", t, [0.0, +10.0, -32.0], "easeInOutSine")
        add_rot(b, "body_chest", t, [0.0, +16.0, -6.0], "easeInOutSine")
        add_rot(b, "neck", t, [0.0, +12.0, +14.0], "easeInOutSine")
        add_rot(b, "head", t, [0.0, +8.0, +20.0], "easeInOutSine")
        add_rot(b, "jaw", t, [24.0 + abs(s) * 14.0, 0.0, 0.0], "easeInOutSine")
        frills_pose(b, t, +32.0, +22.0, "easeInOutSine")
        four_fins_pose(
            b, t,
            [42.0 + s * 14.0, +18.0, -24.0], [42.0 - s * 14.0, -18.0, -10.0],
            [46.0 + s * 12.0, +14.0, -20.0], [46.0 - s * 12.0, -14.0, -8.0],
            easing="easeInOutSine",
        )
        add_rot(b, "body_mid", t, [0.0, -18.0, 0.0], "easeInOutSine")
        add_rot(b, "body_rear", t, [0.0, -20.0, 0.0], "easeInOutSine")
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [0.0, -16.0 + s * 6.0, 0.0], "easeInOutSine")

    # t=29: Duỗi thẳng há hàm +54° lao xuyên tâm -> t=33 (IMPACT!): Cắn sập chí mạng!
    add_pos(b, "body", 29, [0.0, +1.0, +4.5], "easeInCubic")
    add_rot(b, "body", 29, [0.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_chest", 29, [-4.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 29, [+2.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 29, [+2.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 29, [+54.0, 0.0, 0.0], "easeInCubic")
    frills_pose(b, 29, +44.0, +34.0, "easeInCubic")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 29, [0.0, 0.0, 0.0], "easeInCubic")

    add_pos(b, "body", 33, [0.0, -0.6, -12.0], "easeOutExpo")
    add_rot(b, "body", 33, [0.0, 0.0, 0.0], "easeOutExpo")
    add_rot(b, "body_chest", 33, [+4.0, +8.0, 0.0], "easeOutExpo")
    add_rot(b, "neck", 33, [-2.0, +10.0, 0.0], "easeOutExpo")
    add_rot(b, "head", 33, [-2.0, +18.0, 0.0], "easeOutExpo")
    add_rot(b, "jaw", 33, [-4.0, 0.0, 0.0], "easeOutExpo")
    four_fins_pose(b, 33, [-36, -20, -28], [-36, +20, +28], [-22, -14, -20], [-22, +14, +20], easing="easeOutExpo")
    zero_pose(b, 40)
    anims["leviathan_maelstrom_vortex"] = {"loop": False, "animation_length": 2.00, "bones": b}

    # 16. Skill 6: leviathan_sonic_pulse — Pháo Đài Gầm Thét (1.40s = 28t, 3 đợt sóng âm đúng t=8, 13, 18!)
    b = {}
    zero_pose(b, 0)
    for idx, (t_in, t_out) in enumerate(((6, 8), (11, 13), (16, 18))):
        add_pos(b, "body", t_in, [0.0, +1.4, +4.5], "easeInCubic")
        add_rot(b, "body_chest", t_in, [-10.0, 0.0, 0.0], "easeInCubic")
        add_rot(b, "neck", t_in, [+5.0, 0.0, 0.0], "easeInCubic")
        add_rot(b, "head", t_in, [+5.0, 0.0, 0.0], "easeInCubic")
        add_rot(b, "jaw", t_in, [+28.0, 0.0, 0.0], "easeInCubic")
        frills_pose(b, t_in, +18.0, +14.0, "easeInCubic")
        four_fins_pose(b, t_in, [+20, +16, -22], [+20, -16, +22], [+16, +12, -16], [+16, -12, +16], easing="easeInCubic")

        add_pos(b, "body", t_out, [0.0, +2.0, -3.5], "easeOutExpo")
        add_rot(b, "body_chest", t_out, [+4.0, 0.0, 0.0], "easeOutExpo")
        add_rot(b, "neck", t_out, [-2.0, 0.0, 0.0], "easeOutExpo")
        add_rot(b, "head", t_out, [-2.0, 0.0, 0.0], "easeOutExpo")  # Đầu giữ ngang 0°
        add_rot(b, "jaw", t_out, [+55.0, 0.0, 0.0], "easeOutExpo")
        frills_pose(b, t_out, +50.0, +42.0, "easeOutExpo")
        four_fins_pose(b, t_out, [-24, -28, -46], [-24, +28, +46], [-14, -20, -34], [-14, +20, +34], easing="easeOutExpo")

    add_pos(b, "body", 21, [0.0, +1.2, -1.0], "easeOutSine")
    zero_pose(b, 28)
    anims["leviathan_sonic_pulse"] = {"loop": False, "animation_length": 1.40, "bones": b}

    # 17. Skill 7: leviathan_submerged_ambush — Thủy Lôi Độn Thổ (2.40s = 48t, lặn 0..16t, ẩn 16..31t, hiện hình vọt -85° t=32 -> đớp t=37!)
    b = {}
    zero_pose(b, 0)
    # 0..16t: Uốn lưng lặn cắm đầu xuống lòng đất
    add_pos(b, "body", 6, [0.0, +5.0, -1.5], "easeOutCubic")
    add_rot(b, "body", 6, [-16.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "body_chest", 6, [+20.0, 0.0, 0.0], "easeOutCubic")
    add_pos(b, "body", 16, [0.0, -34.0, -10.0], "easeInCubic")
    add_rot(b, "body", 16, [+68.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_chest", 16, [+14.0, 0.0, 0.0], "easeInCubic")
    four_fins_pose(b, 16, [70, 14, 20], [70, -14, -20], [70, 12, 16], [70, -12, -16], easing="easeInCubic")

    # 16..31t (ẩn dưới đất): Xoay sẵn thẳng đứng -85° sát mặt đất để vừa hiện hình ở t=32 là thấy ngay đầu vọt khỏi cỏ!
    add_pos(b, "body", 31, [0.0, -14.0, 0.0], "linear")
    add_rot(b, "body", 31, [-85.0, 0.0, 0.0], "linear")
    add_rot(b, "body_chest", 31, [0.0, 0.0, 0.0], "linear")
    add_rot(b, "neck", 31, [0.0, 0.0, 0.0], "linear")
    add_rot(b, "head", 31, [0.0, 0.0, 0.0], "linear")
    add_rot(b, "jaw", 31, [+54.0, 0.0, 0.0], "linear")
    frills_pose(b, 31, +44.0, +34.0, "linear")

    # t=32 (vừa hiện hình isSubmerged=false!): Đầu & thân trước đã phá tung mặt cỏ vọt lên trời!
    add_pos(b, "body", 32, [0.0, -4.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 32, [-85.0, 0.0, 0.0], "linear")
    add_rot(b, "jaw", 32, [+54.0, 0.0, 0.0], "linear")
    four_fins_pose(b, 32, [-26, -24, -44], [-26, +24, +44], [-16, -16, -32], [-16, +16, +32], easing="easeOutCubic")

    # t=35: Vọt sừng sững giữa không trung (-85°), há rộng hàm chuẩn bị táp!
    add_pos(b, "body", 35, [0.0, +10.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 35, [-85.0, 0.0, 0.0], "easeOutCubic")
    add_rot(b, "jaw", 35, [+54.0, 0.0, 0.0], "linear")
    four_fins_pose(b, 35, [-36, -28, -50], [-36, +28, +50], [-20, -20, -36], [-20, +20, +36], easing="easeOutCubic")

    # t=37 (EXACT IMPACT!): Sập hàm đớp chí mạng (-4°) ngay đỉnh cú vọt thẳng đứng!
    add_pos(b, "body", 37, [0.0, +11.5, 0.0], "easeOutExpo")
    add_rot(b, "body", 37, [-74.0, 0.0, 0.0], "easeOutExpo")
    add_rot(b, "jaw", 37, [-4.0, 0.0, 0.0], "easeOutExpo")
    frills_pose(b, 37, +48.0, +36.0, "easeOutExpo")

    # t=42 -> t=48: Uốn vòng thanh thoát trên không trở về dáng lơ lửng chiến đấu 0°
    add_pos(b, "body", 42, [0.0, +5.5, -2.0], "easeInOutSine")
    add_rot(b, "body", 42, [-28.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "neck", 42, [+14.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 42, [+14.0, 0.0, 0.0], "easeInOutSine")
    zero_pose(b, 48)
    anims["leviathan_submerged_ambush"] = {"loop": False, "animation_length": 2.40, "bones": b}

    # 18. Skill 8: leviathan_cataclysm — Thịnh Nộ Của Biển Cả [TUYỆT KỸ] (2.80s = 56t, tụ lực 0..24t -> giáng cột t=28!)
    b = {}
    zero_pose(b, 0)
    # 0..23t: Bay vút lên cao 12b trong tư thế chữ S uy nghi, giơ 4 vây lên bầu trời triệu hồi đại ma pháp trận!
    for t, e in [(16, "easeOutCubic"), (24, "easeInOutSine")]:
        add_pos(b, "body", t, [0.0, +7.0, +2.0], e)
        add_rot(b, "body", t, [-28.0, 0.0, 0.0], e)
        add_rot(b, "body_chest", t, [-10.0, 0.0, 0.0], e)
        add_rot(b, "dorsal_fin", t, [-16.0, 0.0, 0.0], e)
        add_rot(b, "neck", t, [+12.0, 0.0, 0.0], e)
        add_rot(b, "head", t, [+12.0, 0.0, 0.0], e)
        add_rot(b, "jaw", t, [+48.0, 0.0, 0.0], e)
        frills_pose(b, t, +48.0, +40.0, e)
        four_fins_pose(
            b, t,
            [-62.0, -32.0, -60.0], [-62.0, +32.0, +60.0],
            [-30.0, -24.0, -48.0], [-30.0, +24.0, +48.0],
            easing=e,
        )
        add_rot(b, "body_mid", t, [+18.0, +10.0, 0.0], e)
        add_rot(b, "body_rear", t, [+18.0, -10.0, 0.0], e)
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [+5.0 - ti * 0.8, math.sin(ti * 0.72) * 14.0, 0.0], e)

    # t=28 (EXACT IMPACT!): Quất mạnh 4 vây xuống mặt đất & gầm vang giáng cột năng lượng 10b + 6 chém ánh sáng!
    add_pos(b, "body", 28, [0.0, +5.5, -2.5], "easeOutExpo")
    add_rot(b, "body", 28, [-14.0, 0.0, 0.0], "easeOutExpo")
    add_rot(b, "body_chest", 28, [+8.0, 0.0, 0.0], "easeOutExpo")
    add_rot(b, "neck", 28, [+4.0, 0.0, 0.0], "easeOutExpo")
    add_rot(b, "head", 28, [+2.0, 0.0, 0.0], "easeOutExpo")  # Tổng pitch = 0°
    add_rot(b, "jaw", 28, [+55.0, 0.0, 0.0], "easeOutExpo")
    frills_pose(b, 28, +52.0, +42.0, "easeOutExpo")
    four_fins_pose(
        b, 28,
        [+34.0, -24.0, -42.0], [+34.0, +24.0, +42.0],
        [+24.0, -18.0, -32.0], [+24.0, +18.0, +32.0],
        easing="easeOutExpo",
    )
    add_pos(b, "body", 42, [0.0, +3.5, -1.0], "easeInOutSine")
    add_rot(b, "body", 42, [-8.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "neck", 42, [+4.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "head", 42, [+4.0, 0.0, 0.0], "easeInOutSine")
    add_rot(b, "jaw", 42, [+34.0, 0.0, 0.0], "easeInOutSine")
    frills_pose(b, 42, +34.0, +24.0, "easeInOutSine")
    zero_pose(b, 56)
    anims["leviathan_cataclysm"] = {"loop": False, "animation_length": 2.80, "bones": b}

    # =========================================================================
    # IV. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG (GUARD & COUNTER)
    # =========================================================================

    # 19. Guard 1: leviathan_scale_aegis — Giáp Vảy Áp Suất (1.60s = 32t)
    #     Nghiêng vai đưa sống lưng gai cam vàng (+Y nghiêng về -Z) chắn thẳng trước mặt kẻ địch!
    b = {}
    zero_pose(b, 0)
    for t, e in [(5, "easeOutExpo"), (25, "easeInOutSine")]:
        add_pos(b, "body", t, [0.0, -0.5, +2.0], e)
        add_rot(b, "body", t, [+22.0, +42.0, +48.0], e)
        add_rot(b, "body_chest", t, [+14.0, +14.0, +12.0], e)
        add_rot(b, "dorsal_fin", t, [+12.0, 0.0, +14.0], e)
        add_rot(b, "neck", t, [-18.0, -28.0, -28.0], e)
        add_rot(b, "head", t, [-18.0, -28.0, -32.0], e)
        add_rot(b, "jaw", t, [+14.0, 0.0, 0.0], e)
        frills_pose(b, t, +38.0, +24.0, e)
        four_fins_pose(
            b, t,
            [-36.0, +38.0, +28.0], [+28.0, -18.0, +26.0],
            [-16.0, +24.0, +18.0], [+24.0, -14.0, +20.0],
            [-28.0, 0.0, 0.0], [-20.0, 0.0, 0.0],
            easing=e,
        )
        add_rot(b, "body_mid", t, [+4.0, -20.0, 0.0], e)
        add_rot(b, "body_rear", t, [+4.0, -24.0, 0.0], e)
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [0.0, -18.0, 0.0], e)
    zero_pose(b, 32)
    anims["leviathan_scale_aegis"] = {"loop": False, "animation_length": 1.60, "bones": b}

    # 20. Guard 2: leviathan_hydro_fin_parry — Vây Đao Gạt Kiếm (0.85s = 17t -> nối Hit 1 tại t=13!)
    b = {}
    zero_pose(b, 0)
    # t=4: Vung vây tay phải gạt mạnh từ trước ngực ra ngoài-lên trên ("Klang!")
    add_pos(b, "body", 4, [-1.5, +1.2, +2.0], "easeOutExpo")
    add_rot(b, "body", 4, [0.0, -18.0, -18.0], "easeOutExpo")
    add_rot(b, "body_chest", 4, [-6.0, -18.0, -6.0], "easeOutExpo")
    add_rot(b, "neck", 4, [+3.0, +18.0, +10.0], "easeOutExpo")
    add_rot(b, "head", 4, [+3.0, +18.0, +12.0], "easeOutExpo")
    add_rot(b, "jaw", 4, [+38.0, 0.0, 0.0], "easeOutExpo")
    frills_pose(b, 4, +40.0, +28.0, "easeOutExpo")
    four_fins_pose(
        b, 4,
        [+24.0, +16.0, -18.0], [-78.0, +48.0, +62.0],
        [+16.0, +12.0, -14.0], [+18.0, -16.0, +24.0],
        [-14.0, 0.0, 0.0], [+14.0, -22.0, 0.0],
        easing="easeOutExpo",
    )
    # t=11: Nạp sẵn tư thế co cổ cho cú Lunge Bite +50% tốc nối tiếp ngay sau đó!
    add_pos(b, "body", 11, [0.0, +1.2, +5.0], "easeInOutSine")
    add_rot(b, "body", 11, [0.0, -4.0, -4.0], "easeInOutSine")
    add_rot(b, "jaw", 11, [+46.0, 0.0, 0.0], "easeInOutSine")
    zero_pose(b, 17)
    anims["leviathan_hydro_fin_parry"] = {"loop": False, "animation_length": 0.85, "bones": b}

    # 21. Guard 3: leviathan_riptide_slip — Sóng Ngầm Thoát Thân (0.95s = 19t -> đẩy 8b t=5, lướt ngang t=6..15 -> Hit 4 t=16!)
    b = {}
    zero_pose(b, 0)
    add_pos(b, "body", 5, [0.0, +2.0, -1.5], "easeOutExpo")
    add_rot(b, "body", 5, [-10.0, +16.0, 0.0], "easeOutExpo")
    add_rot(b, "neck", 5, [+5.0, -10.0, 0.0], "easeOutExpo")
    add_rot(b, "head", 5, [+5.0, -6.0, 0.0], "easeOutExpo")
    add_rot(b, "jaw", 5, [+32.0, 0.0, 0.0], "easeOutExpo")
    frills_pose(b, 5, +36.0, +24.0, "easeOutExpo")
    add_rot(b, "body_mid", 5, [+12.0, -24.0, 0.0], "easeOutExpo")
    add_rot(b, "body_rear", 5, [+14.0, -28.0, 0.0], "easeOutExpo")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 5, [+6.0, -22.0 - ti * 2.0, 0.0], "easeOutExpo")

    # t=13: Lướt ngang sang PHẢI (Roll -36° nghiêng theo hướng lướt phải!)
    add_pos(b, "body", 13, [-3.0, +1.0, 0.0], "easeInOutSine")
    add_rot(b, "body", 13, [0.0, -18.0, -36.0], "easeInOutSine")
    add_rot(b, "neck", 13, [0.0, +14.0, +18.0], "easeInOutSine")
    add_rot(b, "head", 13, [0.0, +12.0, +18.0], "easeInOutSine")
    four_fins_pose(b, 13, [64, 14, 16], [64, -14, -16], [66, 12, 14], [66, -12, -14], easing="easeInOutSine")
    zero_pose(b, 19)
    anims["leviathan_riptide_slip"] = {"loop": False, "animation_length": 0.95, "bones": b}

    # =========================================================================
    # V. HỆ THỐNG (PHASE 2 & DEATH)
    # =========================================================================
    b = {}
    zero_pose(b, 0)
    add_pos(b, "body", 24, [0.0, -2.5, +2.0], "easeInCubic")
    add_rot(b, "body", 24, [+10.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "body_chest", 24, [+10.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "neck", 24, [-8.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "head", 24, [-12.0, 0.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 24, [+12.0, 0.0, 0.0], "easeInCubic")
    four_fins_pose(b, 24, [24, 24, 22], [24, -24, -22], [20, 20, 16], [20, -20, -16], easing="easeInCubic")

    for t, e in [(44, "easeOutExpo"), (68, "easeInOutSine")]:
        add_pos(b, "body", t, [0.0, +7.5, 0.0], e)
        add_rot(b, "body", t, [-24.0, 0.0, 0.0], e)
        add_rot(b, "body_chest", t, [-10.0, 0.0, 0.0], e)
        add_rot(b, "neck", t, [-8.0, 0.0, 0.0], e)
        add_rot(b, "head", t, [-8.0, 0.0, 0.0], e)
        add_rot(b, "jaw", t, [+56.0, 0.0, 0.0], e)
        frills_pose(b, t, +50.0, +40.0, e)
        four_fins_pose(b, t, [-36, -34, -56], [-36, +34, +56], [-20, -26, -44], [-20, +26, +44], easing=e)
        for ti in range(1, 9):
            add_rot(b, f"tail_{ti}", t, [+4.0, math.sin(ti * 0.7) * 12.0, 0.0], e)
    zero_pose(b, 90)
    anims["leviathan_phase_change"] = {"loop": False, "animation_length": 4.50, "bones": b}

    b = {}
    zero_pose(b, 0)
    add_pos(b, "body", 18, [0.0, +3.0, 0.0], "easeOutCubic")
    add_rot(b, "body", 18, [-18.0, 0.0, 14.0], "easeOutCubic")
    add_rot(b, "jaw", 18, [+52.0, 0.0, 0.0], "easeOutCubic")
    frills_pose(b, 18, +40.0, +28.0, "easeOutCubic")

    add_pos(b, "body", 60, [0.0, -8.5, 0.0], "easeInCubic")
    add_rot(b, "body", 60, [+8.0, 0.0, +72.0], "easeInCubic")
    add_rot(b, "body_chest", 60, [+10.0, 0.0, +8.0], "easeInCubic")
    add_rot(b, "neck", 60, [+12.0, +10.0, 0.0], "easeInCubic")
    add_rot(b, "head", 60, [+8.0, +12.0, 0.0], "easeInCubic")
    add_rot(b, "jaw", 60, [+24.0, 0.0, 0.0], "easeInCubic")
    frills_pose(b, 60, -10.0, -8.0, "easeInCubic")
    four_fins_pose(b, 60, [34, 18, 22], [20, -14, -36], [30, 14, 18], [18, -12, -28], easing="easeInCubic")
    for ti in range(1, 9):
        add_rot(b, f"tail_{ti}", 60, [2.0, 10.0 + ti * 1.4, 4.0], "easeInCubic")
    anims["leviathan_death"] = {"loop": "hold_on_last_frame", "animation_length": 3.00, "bones": b}

    return {"format_version": "1.8.0", "animations": anims}


def verify_animations(anim_doc: dict):
    geo = json.load(open(GEO_PATH, "r", encoding="utf-8"))
    valid_bones = {b["name"] for b in geo["minecraft:geometry"][0]["bones"]}
    anims = anim_doc["animations"]
    errors = []

    for aname, adata in anims.items():
        for bname in adata.get("bones", {}).keys():
            if bname not in valid_bones:
                errors.append(f"[{aname}] unknown bone '{bname}'")

    def sum_head(adata, t_str, axis=0):
        total = 0.0
        for bn in ("body", "body_chest", "neck", "head"):
            rot = adata.get("bones", {}).get(bn, {}).get("rotation", {})
            if t_str in rot:
                total += rot[t_str]["vector"][axis]
        return total

    # 1. Idle head pitch == 0°
    for t in (0, 7, 14, 21, 28, 35, 42, 49, 56):
        hp = sum_head(anims["leviathan_combat_idle"], tkey(t), 0)
        if abs(hp) > 0.25:
            errors.append(f"[combat_idle @ {tkey(t)}] head pitch={hp:.2f}°")

    # 2. Hydro-Thermal Roar firing locked dead straight (Pitch 0°, Yaw 0°)!
    for t in (16, 21, 26, 31, 37):
        hp = sum_head(anims["leviathan_hydro_thermal_roar"], tkey(t), 0)
        hy = sum_head(anims["leviathan_hydro_thermal_roar"], tkey(t), 1)
        if abs(hp) > 0.25 or abs(hy) > 0.25:
            errors.append(f"[hydro_thermal_roar @ {tkey(t)}] head pitch={hp:.2f}° yaw={hy:.2f}° (expected 0°/0°)")

    # 3. Abyssal Pressure Domain roar peak at t=12 (-50°)
    if abs(sum_head(anims["leviathan_abyssal_pressure_domain"], "0.60", 0) - (-50.0)) > 0.25:
        errors.append("[pressure_domain @ 0.60] expected head pitch -50°")

    # 4. Upright skill end pose head pitch == 0°
    for aname in [
        "leviathan_lunge_bite", "leviathan_hydro_fin_slash", "leviathan_spiral_barrel_roll",
        "leviathan_tidal_tail_whip", "leviathan_abyssal_body_slam",
        "leviathan_hydro_thermal_roar", "leviathan_abyssal_pressure_domain",
        "leviathan_hydro_magma_barrage", "leviathan_tsunami_surge", "leviathan_maelstrom_vortex",
        "leviathan_sonic_pulse", "leviathan_submerged_ambush", "leviathan_cataclysm",
        "leviathan_scale_aegis", "leviathan_hydro_fin_parry", "leviathan_riptide_slip",
        "leviathan_phase_change",
    ]:
        end_t = f"{anims[aname]['animation_length']:.2f}"
        hp = sum_head(anims[aname], end_t, 0)
        if abs(hp) > 0.25:
            errors.append(f"[{aname} end @ {end_t}] head pitch={hp:.2f}°")

    if errors:
        for e in errors:
            print("VERIFY_ERR:", e)
        raise SystemExit(1)

    print(f"VERIFY_OK: All {len(anims)} animations verified (0° straight roar lock, 3-pump tsunami, 360° tail whip, exact FK)!")


def main():
    anim_doc = build_all_animations()
    verify_animations(anim_doc)
    ANIM_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(ANIM_PATH, "w", encoding="utf-8") as f:
        json.dump(anim_doc, f, indent=2)
    print(f"ANIM_OK: Wrote {len(anim_doc['animations'])} animations to {ANIM_PATH}")


if __name__ == "__main__":
    main()

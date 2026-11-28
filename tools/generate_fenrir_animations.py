#!/usr/bin/env python3
"""
Sinh trọn bộ 23 Animation mới hoàn toàn cho Boss Fenrir — FEL (Thần Sói Bão Tố)
khớp 100% thiết kế 4 nhóm:
  I.   Idle (`fel_idle` 2.50s), Rest (`fel_rest_sleep` 4.00s), Walk (`fel_walk` 1.40s),
       Sprint (`fel_sprint` 0.65s), Emerge (`emerge` 3.20s), Death (`death` 2.40s)
  II.  6 Đòn Đánh Thường Cận Chiến:
       1. `claw_swipe` (Thần Lang Trảo)
       2. `twin_fang_claw` (Liên Hoàn Song Trảo)
       3. `crushing_jaw_lunge` (Toái Cốt Phệ)
       4. `spiked_shoulder_ram` (Bờm Gai Xung Kích)
       5. `gale_tail_whip` (Cuồng Phong Vĩ Trảm)
       6. `apex_pounce` (Thiên Lang Phi Phác)
  III. 8 Kỹ Năng Đặc Biệt Nguyên Tố & Tuyệt Kỹ:
       1. `wind_cutter` (Phong Nhận Trảm)
       2. `hellfire_roar` (Hỏa Ngục Bộc Phá)
       3. `glacial_prison` (Băng Ngục Trận)
       4. `thunderbolt_judgment` (Lôi Đình Thiên Phạt)
       5. `earth_spire_surge` (Địa Chấn Thạch Thương)
       6. `aqua_vortex` (Thủy Toàn Oa — xoay tròn 360°)
       7. `sacred_sanctuary` (Thần Thánh Tịnh Hóa)
       8. `sovereign_roar` (Thần Uy Áp Chế — Tuyệt Kỹ)
  IV.  3 Cơ Chế Đỡ Đòn & Phản Công:
       1. `aegis_barrier` (Kết Giới Thần Thú)
       2. `spiked_mane_deflect` (Bờm Gai Phản Kích)
       3. `shadow_step` (Thuấn Di Tàn Ảnh)

QUY TẮC AN TOÀN GECKOLIB 4.8.3 (0 XUNG ĐỘT KHỚP):
  - `fenrir_boss.animation.json` CHỈ keyframe xương khung chính (`body`, `pelvis`, `spine_1..3`,
    `chest`, `mane_top`, `neck_1..4`, `head`, `jaw`, `ear_l/r`, 4 chân, `tail_1..8`).
  - TUYỆT ĐỐI KHÔNG keyframe 164 khớp lông đa khớp, 2 chóp tai (`ear_l/r_tip`), 4 mí mắt (`eyelid_*`)
    vì các khớp đó thuộc quyền điều khiển tuyệt đối của `FenrirGeoModel.java`.
"""

import json
import math
from pathlib import Path

ROOT = Path(r"C:\Users\Admin\Desktop\mod\mod-rpg")
GEO_PATH = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "geo" / "entity" / "fenrir_boss.geo.json"
ANIM_PATH = ROOT / "src" / "main" / "resources" / "assets" / "abyssalrpg" / "animations" / "entity" / "fenrir_boss.animation.json"


def kf(vec, easing="easeInOutSine"):
    return {"vector": [round(float(v), 2) for v in vec], "easing": easing}


def tail_wave_delayed(length: float, steps: int, amp_x: float, amp_y: float, amp_z: float,
                      delay_per_seg: float = 0.10, cycles: float = 1.0,
                      bias_x: float = 0.0, bias_y: float = 0.0) -> dict:
    """Sóng đuôi truyền trễ mượt từ gốc -> ngọn (`tail_1`..`tail_8`), chuẩn độ trễ 0.10s/đốt!"""
    out = {}
    for i in range(8):
        gain = 0.55 + i * 0.13
        seg_delay = i * delay_per_seg
        rot = {}
        for s in range(steps + 1):
            t = (s / float(steps)) * length
            ang = ((t - seg_delay) / length) * math.tau * cycles
            bx = bias_x * (0.45 + i * 0.09)
            by = bias_y * (0.45 + i * 0.10)
            rot[f"{t:.2f}"] = kf([
                bx + amp_x * gain * math.sin(ang),
                by + amp_y * gain * math.sin(ang + 0.45),
                amp_z * gain * math.cos(ang),
            ], "easeInOutSine")
        out[f"tail_{i + 1}"] = {"rotation": rot}
    return out


def build_all_animations() -> dict:
    anims = {}

    # =========================================================================
    # I. DÁNG ĐỨNG, DÁNG NGHỈ, DI CHUYỂN & VÒNG ĐỜI
    # =========================================================================

    # 1. Dáng Đứng Uy Nghiêm (`fel_idle` — Lặp 2.50s / 50 ticks, EaseInOutSine)
    #    - Body Pos Y nhún nhẹ ±0.8 theo nhịp thở, lưng thẳng uy vệ, ngực ưỡn cao
    #    - Bờm lưng/cổ phập phồng Pitch ±3°
    #    - Ngẩng cao đầu (Head Pitch: -8°), hai tai vểnh cao cử động Roll ±4°, hàm khép hờ
    #    - Đuôi xù vểnh cao uốn lượn chậm rãi từ tail_1 -> tail_5..8, mỗi đốt trễ 0.10s
    idle_b = {
        "body": {
            "position": {
                "0.00": kf([0, +0.8, 0]),
                "1.25": kf([0, -0.8, 0]),
                "2.50": kf([0, +0.8, 0]),
            },
        },
        "spine_1": {"rotation": {"0.00": kf([-0.8, 0, 0]), "1.25": kf([+0.6, 0, 0]), "2.50": kf([-0.8, 0, 0])}},
        "spine_2": {"rotation": {"0.00": kf([-1.0, 0, 0]), "1.25": kf([+0.8, 0, 0]), "2.50": kf([-1.0, 0, 0])}},
        "spine_3": {"rotation": {"0.00": kf([-1.4, 0, 0]), "1.25": kf([+0.8, 0, 0]), "2.50": kf([-1.4, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([-2.6, 0, 0]), "1.25": kf([-0.4, 0, 0]), "2.50": kf([-2.6, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([-3.0, 0, 0]), "1.25": kf([+3.0, 0, 0]), "2.50": kf([-3.0, 0, 0])}},
        "shoulder_fl": {"rotation": {"0.00": kf([-1.5, 0, -1.0]), "1.25": kf([+1.0, 0, 0.0]), "2.50": kf([-1.5, 0, -1.0])}},
        "shoulder_fr": {"rotation": {"0.00": kf([-1.5, 0, +1.0]), "1.25": kf([+1.0, 0, 0.0]), "2.50": kf([-1.5, 0, +1.0])}},
        "neck_1": {"rotation": {"0.00": kf([-2.0, 0, 0]), "1.25": kf([-0.8, 0, 0]), "2.50": kf([-2.0, 0, 0])}},
        "neck_2": {"rotation": {"0.00": kf([-1.8, 0, 0]), "1.25": kf([-0.6, 0, 0]), "2.50": kf([-1.8, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([-1.2, 0, 0]), "1.25": kf([-0.4, 0, 0]), "2.50": kf([-1.2, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([-1.0, 0, 0]), "1.25": kf([-0.2, 0, 0]), "2.50": kf([-1.0, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([-8.0, 0, 0]), "1.25": kf([-7.2, 0, 0]), "2.50": kf([-8.0, 0, 0])}},
        "jaw":    {"rotation": {"0.00": kf([2.2, 0, 0]),  "1.25": kf([4.8, 0, 0]),  "2.50": kf([2.2, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([-2, 0, -4.0]), "1.25": kf([+1, 0, +4.0]), "2.50": kf([-2, 0, -4.0])}},
        "ear_r":  {"rotation": {"0.00": kf([-2, 0, +4.0]), "1.25": kf([+1, 0, -4.0]), "2.50": kf([-2, 0, +4.0])}},
    }
    idle_b.update(tail_wave_delayed(2.50, 10, amp_x=2.6, amp_y=5.4, amp_z=1.5, delay_per_seg=0.10, cycles=1.0, bias_x=-2.0))
    anims["animation.fenrir_boss.fel_idle"] = {"loop": True, "animation_length": 2.50, "bones": idle_b}

    # 2. Dáng Nghỉ Ngơi / Nằm Đợi Cơm (`fel_rest_sleep` — Lặp 4.00s)
    #    - Nằm phủ phục kiêu hãnh sát mặt cỏ (bụng model Y=19.5 -> hạ -17.5 chạm cỏ êm mượt!)
    #    - Hai chân trước duỗi thẳng song song về phía trước; hai chân sau gập gọn sang một bên hông
    #    - Gác cằm lên hai chân trước (Head Pitch: +12°), đuôi hạ thấp uốn cong nhẹ trên cỏ, nhịp thở chậm sâu
    rest_b = {
        "body": {
            "position": {"0.00": kf([0, -17.4, 0]), "2.00": kf([0, -18.2, 0]), "4.00": kf([0, -17.4, 0])},
            "rotation": {"0.00": kf([2.0, 0, 0]),   "2.00": kf([3.2, 0, 0]),   "4.00": kf([2.0, 0, 0])},
        },
        "pelvis":  {"rotation": {"0.00": kf([4.0, -8.0, 10.0]), "2.00": kf([4.8, -8.0, 10.5]), "4.00": kf([4.0, -8.0, 10.0])}},
        "spine_1": {"rotation": {"0.00": kf([-1.5, 4.0, -4.0]), "2.00": kf([-0.5, 4.0, -4.0]), "4.00": kf([-1.5, 4.0, -4.0])}},
        "spine_2": {"rotation": {"0.00": kf([-1.5, 3.0, -3.0]), "2.00": kf([-0.2, 3.0, -3.0]), "4.00": kf([-1.5, 3.0, -3.0])}},
        "spine_3": {"rotation": {"0.00": kf([1.0, 1.0, -2.0]),  "2.00": kf([2.6, 1.0, -2.0]),  "4.00": kf([1.0, 1.0, -2.0])}},
        "chest":   {"rotation": {"0.00": kf([2.5, 0, 0]),       "2.00": kf([4.4, 0, 0]),       "4.00": kf([2.5, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([1.0, 0, 0]),      "2.00": kf([3.2, 0, 0]),       "4.00": kf([1.0, 0, 0])}},
        # Cổ cong êm hạ đầu gác cằm lên hai chân trước (Head Pitch: +12°!)
        "neck_1": {"rotation": {"0.00": kf([10.0, 0, 0]), "2.00": kf([11.5, 0, 0]), "4.00": kf([10.0, 0, 0])}},
        "neck_2": {"rotation": {"0.00": kf([10.0, 0, 0]), "2.00": kf([11.0, 0, 0]), "4.00": kf([10.0, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([8.0, 0, 0]),  "2.00": kf([9.0, 0, 0]),  "4.00": kf([8.0, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([6.0, 0, 0]),  "2.00": kf([6.8, 0, 0]),  "4.00": kf([6.0, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([12.0, -4.0, 2.0]), "2.00": kf([12.5, +4.0, -1.5]), "4.00": kf([12.0, -4.0, 2.0])}},
        "jaw":    {"rotation": {"0.00": kf([0.8, 0, 0]),  "2.00": kf([2.0, 0, 0]),  "4.00": kf([0.8, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([6, 0, -10]),  "2.00": kf([8, 0, -12]),  "4.00": kf([6, 0, -10])}},
        "ear_r":  {"rotation": {"0.00": kf([6, 0, +10]),  "2.00": kf([8, 0, +12]),  "4.00": kf([6, 0, +10])}},
        # Hai chân trước duỗi thẳng song song về phía trước trên mặt cỏ
        "shoulder_fl": {"rotation": {"0.00": kf([-12, 0, -4]), "4.00": kf([-12, 0, -4])}},
        "leg_fl":      {"rotation": {"0.00": kf([-74, -4, 4]), "4.00": kf([-74, -4, 4])}},
        "elbow_fl":    {"rotation": {"0.00": kf([+6, 0, 0]),   "4.00": kf([+6, 0, 0])}},
        "leg_fl_low":  {"rotation": {"0.00": kf([-4, 0, 0]),   "4.00": kf([-4, 0, 0])}},
        "wrist_fl":    {"rotation": {"0.00": kf([+22, 0, 0]),  "4.00": kf([+22, 0, 0])}},
        "foot_fl":     {"rotation": {"0.00": kf([+58, 0, 0]),  "4.00": kf([+58, 0, 0])}},

        "shoulder_fr": {"rotation": {"0.00": kf([-12, 0, +4]), "4.00": kf([-12, 0, +4])}},
        "leg_fr":      {"rotation": {"0.00": kf([-74, +4, -4]),"4.00": kf([-74, +4, -4])}},
        "elbow_fr":    {"rotation": {"0.00": kf([+6, 0, 0]),   "4.00": kf([+6, 0, 0])}},
        "leg_fr_low":  {"rotation": {"0.00": kf([-4, 0, 0]),   "4.00": kf([-4, 0, 0])}},
        "wrist_fr":    {"rotation": {"0.00": kf([+22, 0, 0]),  "4.00": kf([+22, 0, 0])}},
        "foot_fr":     {"rotation": {"0.00": kf([+58, 0, 0]),  "4.00": kf([+58, 0, 0])}},

        # Hai chân sau gập gọn sang một bên hông
        "hip_bl":      {"rotation": {"0.00": kf([-10, -18, -22]), "4.00": kf([-10, -18, -22])}},
        "leg_bl":      {"rotation": {"0.00": kf([-52, -16, -24]), "4.00": kf([-52, -16, -24])}},
        "leg_bl_mid":  {"rotation": {"0.00": kf([+78, 0, 0]),     "4.00": kf([+78, 0, 0])}},
        "hock_bl":     {"rotation": {"0.00": kf([-58, 0, 0]),     "4.00": kf([-58, 0, 0])}},
        "foot_bl":     {"rotation": {"0.00": kf([+32, 0, 0]),     "4.00": kf([+32, 0, 0])}},

        "hip_br":      {"rotation": {"0.00": kf([-8, -14, +14]),  "4.00": kf([-8, -14, +14])}},
        "leg_br":      {"rotation": {"0.00": kf([-48, -12, +18]), "4.00": kf([-48, -12, +18])}},
        "leg_br_mid":  {"rotation": {"0.00": kf([+74, 0, 0]),     "4.00": kf([+74, 0, 0])}},
        "hock_br":     {"rotation": {"0.00": kf([-52, 0, 0]),     "4.00": kf([-52, 0, 0])}},
        "foot_br":     {"rotation": {"0.00": kf([+28, 0, 0]),     "4.00": kf([+28, 0, 0])}},
    }
    rest_b.update(tail_wave_delayed(4.00, 8, amp_x=1.4, amp_y=3.2, amp_z=0.8, delay_per_seg=0.14, cycles=1.0, bias_x=22.0, bias_y=14.0))
    anims["animation.fenrir_boss.fel_rest_sleep"] = {"loop": True, "animation_length": 4.00, "bones": rest_b}

    # 3. Đi Bộ Thần Thú (`fel_walk` — Chu kỳ 1.40s / 28 ticks)
    #    - Khoan thai, mỗi bước chân trước nhấc cao dứt khoát (Pitch: -32°), vai nhún nhẹ (Roll ±3°), đầu luôn ngẩng cao ổn định
    walk_b = {
        "body": {
            "position": {"0.00": kf([0, +0.6, 0]), "0.35": kf([0, -0.7, 0]), "0.70": kf([0, +0.6, 0]), "1.05": kf([0, -0.7, 0]), "1.40": kf([0, +0.6, 0])},
            "rotation": {"0.00": kf([-1.0, 0, +2.8]), "0.70": kf([-1.0, 0, -2.8]), "1.40": kf([-1.0, 0, +2.8])},
        },
        "spine_1": {"rotation": {"0.00": kf([-1.2, +2.0, 0]), "0.70": kf([+1.2, -2.0, 0]), "1.40": kf([-1.2, +2.0, 0])}},
        "spine_2": {"rotation": {"0.00": kf([-1.0, +0.8, 0]), "0.70": kf([+1.0, -0.8, 0]), "1.40": kf([-1.0, +0.8, 0])}},
        "spine_3": {"rotation": {"0.00": kf([-1.2, -1.6, 0]), "0.70": kf([+1.2, +1.6, 0]), "1.40": kf([-1.2, -1.6, 0])}},
        "chest":   {"rotation": {"0.00": kf([-2.0, -2.2, +3.0]), "0.70": kf([-2.0, +2.2, -3.0]), "1.40": kf([-2.0, -2.2, +3.0])}},
        "mane_top": {"rotation": {"0.00": kf([-2.5, 0, 0]), "0.70": kf([+1.5, 0, 0]), "1.40": kf([-2.5, 0, 0])}},
        # Đầu luôn ổn định ngẩng cao uy nghi (-8°)
        "neck_1": {"rotation": {"0.00": kf([-1.5, 0, -1.0]), "0.70": kf([-1.5, 0, +1.0]), "1.40": kf([-1.5, 0, -1.0])}},
        "neck_2": {"rotation": {"0.00": kf([-1.2, 0, 0]),    "0.70": kf([-1.2, 0, 0]),    "1.40": kf([-1.2, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([-1.0, 0, 0]),    "0.70": kf([-1.0, 0, 0]),    "1.40": kf([-1.0, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([-0.8, 0, 0]),    "0.70": kf([-0.8, 0, 0]),    "1.40": kf([-0.8, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([-8.0, 0, -1.8]), "0.70": kf([-8.0, 0, +1.8]), "1.40": kf([-8.0, 0, -1.8])}},
        "ear_l":  {"rotation": {"0.00": kf([-3, 0, -3.5]),   "0.70": kf([-1, 0, -1.5]),   "1.40": kf([-3, 0, -3.5])}},
        "ear_r":  {"rotation": {"0.00": kf([-1, 0, +1.5]),   "0.70": kf([-3, 0, +3.5]),   "1.40": kf([-1, 0, +1.5])}},
        # Chân trước nhấc cao dứt khoát Pitch: -32°
        "shoulder_fl": {"rotation": {"0.00": kf([-10, 0, -3.0]), "0.70": kf([+8, 0, +2.0]),  "1.40": kf([-10, 0, -3.0])}},
        "leg_fl":      {"rotation": {"0.00": kf([-32, 0, 0]),    "0.35": kf([-4, 0, 0]),     "0.70": kf([+20, 0, 0]), "1.05": kf([-16, 0, 0]), "1.40": kf([-32, 0, 0])}},
        "elbow_fl":    {"rotation": {"0.00": kf([+14, 0, 0]),    "0.35": kf([+2, 0, 0]),     "0.70": kf([+6, 0, 0]),  "1.05": kf([+28, 0, 0]), "1.40": kf([+14, 0, 0])}},
        "leg_fl_low":  {"rotation": {"0.00": kf([+8, 0, 0]),     "0.35": kf([0, 0, 0]),      "0.70": kf([+4, 0, 0]),  "1.05": kf([+18, 0, 0]), "1.40": kf([+8, 0, 0])}},
        "wrist_fl":    {"rotation": {"0.00": kf([+14, 0, 0]),    "0.35": kf([0, 0, 0]),      "0.70": kf([-14, 0, 0]), "1.05": kf([+22, 0, 0]), "1.40": kf([+14, 0, 0])}},
        "foot_fl":     {"rotation": {"0.00": kf([+6, 0, 0]),     "0.35": kf([0, 0, 0]),      "0.70": kf([-8, 0, 0]),  "1.05": kf([-8, 0, 0]),  "1.40": kf([+6, 0, 0])}},

        "shoulder_fr": {"rotation": {"0.00": kf([+8, 0, -2.0]),  "0.70": kf([-10, 0, +3.0]), "1.40": kf([+8, 0, -2.0])}},
        "leg_fr":      {"rotation": {"0.00": kf([+20, 0, 0]),    "0.35": kf([-16, 0, 0]),    "0.70": kf([-32, 0, 0]), "1.05": kf([-4, 0, 0]),  "1.40": kf([+20, 0, 0])}},
        "elbow_fr":    {"rotation": {"0.00": kf([+6, 0, 0]),     "0.35": kf([+28, 0, 0]),    "0.70": kf([+14, 0, 0]), "1.05": kf([+2, 0, 0]),  "1.40": kf([+6, 0, 0])}},
        "leg_fr_low":  {"rotation": {"0.00": kf([+4, 0, 0]),     "0.35": kf([+18, 0, 0]),    "0.70": kf([+8, 0, 0]),  "1.05": kf([0, 0, 0]),   "1.40": kf([+4, 0, 0])}},
        "wrist_fr":    {"rotation": {"0.00": kf([-14, 0, 0]),    "0.35": kf([+22, 0, 0]),    "0.70": kf([+14, 0, 0]), "1.05": kf([0, 0, 0]),   "1.40": kf([-14, 0, 0])}},
        "foot_fr":     {"rotation": {"0.00": kf([-8, 0, 0]),     "0.35": kf([-8, 0, 0]),     "0.70": kf([+6, 0, 0]),  "1.05": kf([0, 0, 0]),   "1.40": kf([-8, 0, 0])}},

        # Chân sau nhịp đối chéo khoan thai
        "hip_br":     {"rotation": {"0.00": kf([-8, 0, 0]),  "0.70": kf([+8, 0, 0]),  "1.40": kf([-8, 0, 0])}},
        "leg_br":     {"rotation": {"0.00": kf([-22, 0, 0]), "0.35": kf([-4, 0, 0]),  "0.70": kf([+22, 0, 0]), "1.05": kf([-8, 0, 0]),  "1.40": kf([-22, 0, 0])}},
        "leg_br_mid": {"rotation": {"0.00": kf([+14, 0, 0]), "0.35": kf([+6, 0, 0]),  "0.70": kf([-8, 0, 0]),  "1.05": kf([+24, 0, 0]), "1.40": kf([+14, 0, 0])}},
        "hock_br":    {"rotation": {"0.00": kf([-6, 0, 0]),  "0.35": kf([-2, 0, 0]),  "0.70": kf([+10, 0, 0]), "1.05": kf([-14, 0, 0]), "1.40": kf([-6, 0, 0])}},
        "foot_br":    {"rotation": {"0.00": kf([+6, 0, 0]),  "0.35": kf([0, 0, 0]),   "0.70": kf([-8, 0, 0]),  "1.05": kf([+10, 0, 0]), "1.40": kf([+6, 0, 0])}},

        "hip_bl":     {"rotation": {"0.00": kf([+8, 0, 0]),  "0.70": kf([-8, 0, 0]),  "1.40": kf([+8, 0, 0])}},
        "leg_bl":     {"rotation": {"0.00": kf([+22, 0, 0]), "0.35": kf([-8, 0, 0]),  "0.70": kf([-22, 0, 0]), "1.05": kf([-4, 0, 0]),  "1.40": kf([+22, 0, 0])}},
        "leg_bl_mid": {"rotation": {"0.00": kf([-8, 0, 0]),  "0.35": kf([+24, 0, 0]), "0.70": kf([+14, 0, 0]), "1.05": kf([+6, 0, 0]),  "1.40": kf([-8, 0, 0])}},
        "hock_bl":    {"rotation": {"0.00": kf([+10, 0, 0]), "0.35": kf([-14, 0, 0]), "0.70": kf([-6, 0, 0]),  "1.05": kf([-2, 0, 0]),  "1.40": kf([+10, 0, 0])}},
        "foot_bl":    {"rotation": {"0.00": kf([-8, 0, 0]),  "0.35": kf([+10, 0, 0]), "0.70": kf([+6, 0, 0]),  "1.05": kf([0, 0, 0]),   "1.40": kf([-8, 0, 0])}},
    }
    walk_b.update(tail_wave_delayed(1.40, 8, amp_x=3.5, amp_y=6.8, amp_z=2.0, delay_per_seg=0.10, cycles=1.0, bias_x=6.0))
    anims["animation.fenrir_boss.fel_walk"] = {"loop": True, "animation_length": 1.40, "bones": walk_b}

    # 4. Chạy Tốc Độ Thần Thánh (`fel_sprint` — Chu kỳ 0.65s / 13 ticks, Gallop!)
    #    - Hai chân trước vươn dài xé gió Pitch: -48°, hai chân sau đạp bật đẩy thân lướt không trung
    #    - Body Pos Y dao động +2.5 <-> -1.0; đuôi kéo thẳng ngang ra sau theo luồng gió tốc độ cao
    sprint_b = {
        "body": {
            "position": {"0.00": kf([0, +2.5, -1.2]), "0.18": kf([0, -0.4, 0.0], "easeInCubic"), "0.34": kf([0, -1.0, +1.0]), "0.50": kf([0, +1.8, -0.8], "easeOutCubic"), "0.65": kf([0, +2.5, -1.2])},
            "rotation": {"0.00": kf([-8.5, 0, 0]), "0.34": kf([+9.0, 0, 0]), "0.65": kf([-8.5, 0, 0])},
        },
        "spine_1": {"rotation": {"0.00": kf([-7.5, 0, 0]), "0.34": kf([+9.5, 0, 0]), "0.65": kf([-7.5, 0, 0])}},
        "spine_2": {"rotation": {"0.00": kf([-7.0, 0, 0]), "0.34": kf([+9.0, 0, 0]), "0.65": kf([-7.0, 0, 0])}},
        "spine_3": {"rotation": {"0.00": kf([-6.0, 0, 0]), "0.34": kf([+8.0, 0, 0]), "0.65": kf([-6.0, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([+6.0, 0, 0]), "0.34": kf([-5.0, 0, 0]), "0.65": kf([+6.0, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([+14.0, 0, 0]), "0.34": kf([+18.0, 0, 0]), "0.65": kf([+14.0, 0, 0])}},
        "neck_1": {"rotation": {"0.00": kf([+6.0, 0, 0]), "0.34": kf([-2.0, 0, 0]), "0.65": kf([+6.0, 0, 0])}},
        "neck_2": {"rotation": {"0.00": kf([+5.0, 0, 0]), "0.34": kf([-2.0, 0, 0]), "0.65": kf([+5.0, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([+3.0, 0, 0]), "0.34": kf([-1.5, 0, 0]), "0.65": kf([+3.0, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([+2.0, 0, 0]), "0.34": kf([-1.0, 0, 0]), "0.65": kf([+2.0, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([-8.0, 0, 0]), "0.34": kf([-4.0, 0, 0]), "0.65": kf([-8.0, 0, 0])}},
        "jaw":    {"rotation": {"0.00": kf([10.0, 0, 0]), "0.34": kf([16.0, 0, 0]), "0.65": kf([10.0, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([-18, 0, -12]), "0.34": kf([-14, 0, -10]), "0.65": kf([-18, 0, -12])}},
        "ear_r":  {"rotation": {"0.00": kf([-18, 0, +12]), "0.34": kf([-14, 0, +10]), "0.65": kf([-18, 0, +12])}},
        # Gallop: Hai chân trước vươn song song xé gió Pitch: -48°!
        "shoulder_fl": {"rotation": {"0.00": kf([-14, 0, 0]), "0.34": kf([+14, 0, 0]), "0.65": kf([-14, 0, 0])}},
        "leg_fl":      {"rotation": {"0.00": kf([-48, 0, 0]), "0.22": kf([-8, 0, 0]),  "0.38": kf([+34, 0, 0]), "0.52": kf([-20, 0, 0]), "0.65": kf([-48, 0, 0])}},
        "elbow_fl":    {"rotation": {"0.00": kf([+10, 0, 0]), "0.38": kf([+28, 0, 0]), "0.65": kf([+10, 0, 0])}},
        "wrist_fl":    {"rotation": {"0.00": kf([+16, 0, 0]), "0.38": kf([-24, 0, 0]), "0.65": kf([+16, 0, 0])}},

        "shoulder_fr": {"rotation": {"0.00": kf([-12, 0, 0]), "0.34": kf([+14, 0, 0]), "0.65": kf([-12, 0, 0])}},
        "leg_fr":      {"rotation": {"0.00": kf([-45, 0, 0]), "0.18": kf([-48, 0, 0]), "0.36": kf([+32, 0, 0]), "0.52": kf([-18, 0, 0]), "0.65": kf([-45, 0, 0])}},
        "elbow_fr":    {"rotation": {"0.00": kf([+12, 0, 0]), "0.36": kf([+26, 0, 0]), "0.65": kf([+12, 0, 0])}},
        "wrist_fr":    {"rotation": {"0.00": kf([+14, 0, 0]), "0.36": kf([-22, 0, 0]), "0.65": kf([+14, 0, 0])}},

        # Hai chân sau đạp bật mạnh đẩy bay về phía trước
        "hip_bl":     {"rotation": {"0.00": kf([+14, 0, 0]), "0.34": kf([-14, 0, 0]), "0.65": kf([+14, 0, 0])}},
        "leg_bl":     {"rotation": {"0.00": kf([+44, 0, 0]), "0.22": kf([-18, 0, 0]), "0.36": kf([-42, 0, 0]), "0.52": kf([+12, 0, 0]), "0.65": kf([+44, 0, 0])}},
        "leg_bl_mid": {"rotation": {"0.00": kf([-18, 0, 0]), "0.36": kf([+34, 0, 0]), "0.65": kf([-18, 0, 0])}},
        "hock_bl":    {"rotation": {"0.00": kf([+18, 0, 0]), "0.36": kf([-24, 0, 0]), "0.65": kf([+18, 0, 0])}},

        "hip_br":     {"rotation": {"0.00": kf([+14, 0, 0]), "0.34": kf([-14, 0, 0]), "0.65": kf([+14, 0, 0])}},
        "leg_br":     {"rotation": {"0.00": kf([+42, 0, 0]), "0.20": kf([-14, 0, 0]), "0.34": kf([-44, 0, 0]), "0.50": kf([+16, 0, 0]), "0.65": kf([+42, 0, 0])}},
        "leg_br_mid": {"rotation": {"0.00": kf([-16, 0, 0]), "0.34": kf([+32, 0, 0]), "0.65": kf([-16, 0, 0])}},
        "hock_br":    {"rotation": {"0.00": kf([+16, 0, 0]), "0.34": kf([-22, 0, 0]), "0.65": kf([+16, 0, 0])}},
    }
    # Đuôi kéo thẳng ngang ra phía sau theo luồng gió tốc độ cao!
    sprint_b.update(tail_wave_delayed(0.65, 6, amp_x=4.5, amp_y=4.0, amp_z=1.5, delay_per_seg=0.05, cycles=1.0, bias_x=22.0))
    anims["animation.fenrir_boss.fel_sprint"] = {"loop": True, "animation_length": 0.65, "bones": sprint_b}

    # 5. EMERGE (3.20s hold — khớp SPAWN_ANIM_DURATION = 64t)
    em_b = {
        "body":   {"position": {"0.00": kf([0, -10.0, 0]), "1.50": kf([0, -2.0, 0], "easeOutCubic"), "2.10": kf([0, +2.0, 0], "easeOutExpo"), "3.20": kf([0, 0, 0])}},
        "chest":  {"rotation": {"0.00": kf([10, 0, 0]),    "2.10": kf([-12, 0, 0], "easeOutExpo"),  "3.20": kf([-2, 0, 0])}},
        "neck_1": {"rotation": {"0.00": kf([8, 0, 0]),     "2.10": kf([-12, 0, 0], "easeOutExpo"),  "3.20": kf([-2, 0, 0])}},
        "neck_2": {"rotation": {"0.00": kf([8, 0, 0]),     "2.10": kf([-12, 0, 0], "easeOutExpo"),  "3.20": kf([-1.5, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([6, 0, 0]),     "2.10": kf([-10, 0, 0], "easeOutExpo"),  "3.20": kf([-1, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([4, 0, 0]),     "2.10": kf([-8, 0, 0], "easeOutExpo"),   "3.20": kf([-1, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([12, 0, 0]),    "2.10": kf([-22, 0, 0], "easeOutExpo"),  "3.20": kf([-8, 0, 0])}},
        "jaw":    {"rotation": {"0.00": kf([0, 0, 0]),     "2.10": kf([46, 0, 0], "easeOutExpo"),   "3.20": kf([2, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([-12, 0, -10]), "2.10": kf([-18, 0, -14], "easeOutExpo"),"3.20": kf([-2, 0, -4])}},
        "ear_r":  {"rotation": {"0.00": kf([-12, 0, +10]), "2.10": kf([-18, 0, +14], "easeOutExpo"),"3.20": kf([-2, 0, +4])}},
    }
    em_b.update(tail_wave_delayed(3.20, 8, amp_x=4.0, amp_y=8.0, amp_z=2.0, delay_per_seg=0.10, cycles=2.0))
    anims["animation.fenrir_boss.emerge"] = {"loop": "hold_on_last_frame", "animation_length": 3.20, "bones": em_b}

    # 6. DEATH (2.40s hold)
    death_b = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "1.10": kf([0, -9.5, 0], "easeInCubic"), "2.40": kf([0, -18.5, 0], "easeOutBounce")},
            "rotation": {"0.00": kf([0, 0, 0]), "1.30": kf([8, 0, 26], "easeInCubic"),   "2.40": kf([10, 0, 62], "easeOutCubic")},
        },
        "neck_1": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([10, -4, 0], "easeOutCubic")}},
        "neck_2": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([14, -8, 0], "easeOutCubic")}},
        "neck_3": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([12, -8, 0], "easeOutCubic")}},
        "neck_4": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([10, -6, 0], "easeOutCubic")}},
        "head":   {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([18, -14, 0], "easeOutCubic")}},
        "jaw":    {"rotation": {"0.00": kf([0, 0, 0]), "1.00": kf([32, 0, 0]), "2.40": kf([12, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([10, 0, -14], "easeOutCubic")}},
        "ear_r":  {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([10, 0, +14], "easeOutCubic")}},
        "leg_fl": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([-32, 0, -14], "easeOutCubic")}},
        "leg_fr": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([-24, 0, +18], "easeOutCubic")}},
        "leg_bl": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([+28, 0, -12], "easeOutCubic")}},
        "leg_br": {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([+22, 0, +16], "easeOutCubic")}},
    }
    for i in range(8):
        death_b[f"tail_{i + 1}"] = {"rotation": {"0.00": kf([0, 0, 0]), "2.40": kf([20 - i * 1.4, 14 + i * 0.6, 0], "easeOutCubic")}}
    anims["animation.fenrir_boss.death"] = {"loop": "hold_on_last_frame", "animation_length": 2.40, "bones": death_b}

    # =========================================================================
    # II. BỘ 6 ĐÒN ĐÁNH THƯỜNG CẬN CHIẾN (6 BASIC MELEE ATTACKS)
    # =========================================================================

    # Basic 1: Thần Lang Trảo (`claw_swipe` — 0.65s / 13t)
    #   - 0.00s–0.25s: Nghiêng vai phải (Body Roll: -14°), giơ cao chân trước phải lên ngang đầu
    #   - 0.25s–0.40s: Vả chéo cực nhanh xuống đất -> hồi 0.65s
    b1 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.25": kf([0, +3.2, +1.8], "easeInCubic"), "0.40": kf([0, -1.6, -2.8], "easeOutExpo"), "0.65": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-12, +14, -14.0], "easeInCubic"), "0.40": kf([+10, -16, +8.0], "easeOutExpo"), "0.65": kf([0, 0, 0])},
        },
        "spine_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-6, +10, -6]), "0.40": kf([+8, -14, +4], "easeOutExpo"), "0.65": kf([0, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-10, +16, -8]), "0.40": kf([+10, -22, +6], "easeOutExpo"), "0.65": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]), "0.25": kf([-12, -12, +8]), "0.40": kf([-2, +10, -4], "easeOutExpo"), "0.65": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]),  "0.25": kf([30, 0, 0]),     "0.40": kf([42, 0, 0], "easeOutExpo"),  "0.65": kf([2, 0, 0])}},
        "shoulder_fr": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-32, -16, +18], "easeInCubic"), "0.40": kf([+16, +18, -12], "easeOutExpo"), "0.65": kf([0, 0, 0])}},
        "leg_fr":      {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-84, -18, +26], "easeInCubic"), "0.40": kf([+34, +32, -18], "easeOutExpo"), "0.65": kf([0, 0, 0])}},
        "elbow_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([+34, 0, 0]),                    "0.40": kf([-14, 0, 0], "easeOutExpo"),     "0.65": kf([0, 0, 0])}},
        "wrist_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([+26, 0, 0]),                    "0.40": kf([-22, 0, 0], "easeOutExpo"),     "0.65": kf([0, 0, 0])}},
        "ear_l": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-14, 0, -12]), "0.65": kf([0, 0, 0])}},
        "ear_r": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-14, 0, +12]), "0.65": kf([0, 0, 0])}},
    }
    b1.update(tail_wave_delayed(0.65, 6, amp_x=6.0, amp_y=12.0, amp_z=3.0, delay_per_seg=0.05, cycles=1.0, bias_x=6.0))
    anims["animation.fenrir_boss.claw_swipe"] = {"animation_length": 0.65, "bones": b1}

    # Basic 2: Liên Hoàn Song Trảo (`twin_fang_claw` — 0.85s / 17t)
    #   - 0.25s: Vả ngang chân trái từ trái sang phải
    #   - 0.45s: Nối tiếp ngay bằng cú vả chéo chân phải từ trên xuống (tạo chữ X)
    b2 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.14": kf([0, +2.0, +1.5]), "0.25": kf([0, -0.8, -2.5], "easeOutExpo"), "0.35": kf([0, +3.4, -0.5]), "0.45": kf([0, -2.0, -3.8], "easeOutExpo"), "0.85": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.14": kf([-8, -16, +10]), "0.25": kf([+4, +20, -6], "easeOutExpo"), "0.35": kf([-14, +18, -14]), "0.45": kf([+12, -20, +8], "easeOutExpo"), "0.85": kf([0, 0, 0])},
        },
        "chest": {"rotation": {"0.00": kf([0, 0, 0]), "0.14": kf([-6, -18, 0]), "0.25": kf([+6, +24, 0], "easeOutExpo"), "0.35": kf([-12, +16, -8]), "0.45": kf([+14, -24, +6], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "head":  {"rotation": {"0.00": kf([-8, 0, 0]), "0.25": kf([-4, -12, 0]), "0.45": kf([+2, +12, 0]), "0.85": kf([-8, 0, 0])}},
        "jaw":   {"rotation": {"0.00": kf([2, 0, 0]),  "0.25": kf([36, 0, 0]),   "0.45": kf([46, 0, 0]),   "0.85": kf([2, 0, 0])}},
        # Nhịp 1 (0.25s): Chân trái vả ngang từ trái -> phải
        "shoulder_fl": {"rotation": {"0.00": kf([0, 0, 0]), "0.14": kf([-24, +22, -22]), "0.25": kf([-10, -28, +18], "easeOutExpo"), "0.50": kf([0, 0, 0]), "0.85": kf([0, 0, 0])}},
        "leg_fl":      {"rotation": {"0.00": kf([0, 0, 0]), "0.14": kf([-62, +28, -32]), "0.25": kf([-24, -44, +24], "easeOutExpo"), "0.50": kf([0, 0, 0]), "0.85": kf([0, 0, 0])}},
        "elbow_fl":    {"rotation": {"0.00": kf([0, 0, 0]), "0.14": kf([+24, 0, 0]),     "0.25": kf([-10, 0, 0], "easeOutExpo"),     "0.50": kf([0, 0, 0]), "0.85": kf([0, 0, 0])}},
        # Nhịp 2 (0.45s): Chân phải vả chéo từ trên xuống
        "shoulder_fr": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-12, -8, +8]), "0.35": kf([-34, -16, +20]), "0.45": kf([+18, +22, -14], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "leg_fr":      {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-26, -8, +10]), "0.35": kf([-88, -18, +24]), "0.45": kf([+36, +34, -20], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "elbow_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+32, 0, 0]),    "0.45": kf([-16, 0, 0], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "wrist_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+26, 0, 0]),    "0.45": kf([-22, 0, 0], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
    }
    b2.update(tail_wave_delayed(0.85, 6, amp_x=6.0, amp_y=14.0, amp_z=3.0, delay_per_seg=0.06, cycles=1.5, bias_x=6.0))
    anims["animation.fenrir_boss.twin_fang_claw"] = {"animation_length": 0.85, "bones": b2}

    # Basic 3: Toái Cốt Phệ (`crushing_jaw_lunge` — 0.90s / 18t)
    #   - 0.20s: Thu cổ lùi nhẹ
    #   - 0.40s: Lao thẳng đầu ngang tầm ngực mục tiêu (Head Pitch: 0°), ngoạm chặt
    #   - 0.58s: Giật mạnh đầu sang ngang (Yaw: +35°)
    b3 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.20": kf([0, -3.5, +4.2], "easeInCubic"), "0.40": kf([0, +0.4, -7.8], "easeOutExpo"), "0.58": kf([0, -0.4, -6.4]), "0.90": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([+6, 0, 0]), "0.40": kf([-4, 0, 0], "easeOutExpo"), "0.58": kf([-2, +10, -6]), "0.90": kf([0, 0, 0])},
        },
        "chest":  {"rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([+8, 0, 0]),  "0.40": kf([-6, 0, 0], "easeOutExpo"), "0.58": kf([-4, +14, -6]), "0.90": kf([0, 0, 0])}},
        "neck_1": {"rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([-12, 0, 0]), "0.40": kf([+6, 0, 0], "easeOutExpo"), "0.58": kf([+4, +12, -4]), "0.90": kf([0, 0, 0])}},
        "neck_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([-12, 0, 0]), "0.40": kf([+6, 0, 0], "easeOutExpo"), "0.58": kf([+4, +14, -4]), "0.90": kf([0, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([-8, 0, 0]),  "0.40": kf([+4, 0, 0], "easeOutExpo"), "0.58": kf([+2, +14, -4]), "0.90": kf([0, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([-6, 0, 0]),  "0.40": kf([+2, 0, 0], "easeOutExpo"), "0.58": kf([0, +16, -4]),  "0.90": kf([0, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([-8, 0, 0]),"0.20": kf([-6, 0, 0]),  "0.40": kf([0.0, 0.0, 0.0], "easeOutExpo"), "0.58": kf([0.0, +35.0, -14.0], "easeOutExpo"), "0.90": kf([-8, 0, 0])}},
        "jaw":    {"rotation": {"0.00": kf([2, 0, 0]), "0.28": kf([54, 0, 0], "easeInCubic"), "0.40": kf([-2, 0, 0], "easeOutExpo"), "0.58": kf([0, 0, 0]), "0.90": kf([2, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([0, 0, 0]), "0.40": kf([-22, 0, -16]), "0.90": kf([0, 0, 0])}},
        "ear_r":  {"rotation": {"0.00": kf([0, 0, 0]), "0.40": kf([-22, 0, +16]), "0.90": kf([0, 0, 0])}},
        "leg_fl": {"rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([-26, 0, 0]), "0.40": kf([+28, 0, 0], "easeOutExpo"), "0.90": kf([0, 0, 0])}},
        "leg_fr": {"rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([-26, 0, 0]), "0.40": kf([+28, 0, 0], "easeOutExpo"), "0.90": kf([0, 0, 0])}},
    }
    b3.update(tail_wave_delayed(0.90, 6, amp_x=6.0, amp_y=12.0, amp_z=3.0, delay_per_seg=0.06, cycles=1.0, bias_x=10.0))
    anims["animation.fenrir_boss.crushing_jaw_lunge"] = {"animation_length": 0.90, "bones": b3}

    # Basic 4: Bờm Gai Xung Kích (`spiked_shoulder_ram` — 0.85s / 17t)
    #   - Hạ thấp vai, lao ngang húc mạnh toàn bộ khối bờm gai bên sườn vào mục tiêu (0.45s)
    b4 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.22": kf([-4.5, -5.2, +1.5], "easeInCubic"), "0.45": kf([+7.5, -3.2, -3.2], "easeOutExpo"), "0.85": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+8, -28, -18], "easeInCubic"),     "0.45": kf([+6, +34, +24], "easeOutExpo"),     "0.85": kf([0, 0, 0])},
        },
        "spine_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+6, -14, -10]), "0.45": kf([+4, +18, +12], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "spine_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+8, -18, -12]), "0.45": kf([+6, +22, +16], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+14, -22, -16]),"0.45": kf([+10, +26, +20], "easeOutExpo"),"0.85": kf([0, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([0, 0, 0]), "0.45": kf([-14, +14, +18], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]), "0.22": kf([+6, +24, +12]), "0.45": kf([+2, -26, -12], "easeOutExpo"), "0.85": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]),  "0.45": kf([36, 0, 0]), "0.85": kf([2, 0, 0])}},
        "shoulder_fl": {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+12, 0, -14]), "0.45": kf([-18, -20, -26], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "leg_fl":      {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([-24, 0, -14]), "0.45": kf([+18, -12, -22], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
        "leg_fr":      {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+16, 0, +16]), "0.45": kf([-24, +12, +14], "easeOutExpo"), "0.85": kf([0, 0, 0])}},
    }
    b4.update(tail_wave_delayed(0.85, 6, amp_x=6.0, amp_y=16.0, amp_z=6.0, delay_per_seg=0.06, cycles=1.0, bias_x=10.0))
    anims["animation.fenrir_boss.spiked_shoulder_ram"] = {"animation_length": 0.85, "bones": b4}

    # Basic 5: Cuồng Phong Vĩ Trảm (`gale_tail_whip` — 0.90s / 18t)
    #   - Xoay nhanh nửa thân sau 180°, vung chiếc đuôi xù quét ngang sát mặt đất tạo vệt gió bán nguyệt
    b5 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.22": kf([0, -2.5, 0]), "0.45": kf([0, -1.5, 0], "easeOutExpo"), "0.90": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([0, -45, -8], "easeInCubic"), "0.48": kf([0, +180, +6], "easeOutExpo"), "0.68": kf([0, +180, 0]), "0.90": kf([0, +360, 0], "easeInOutSine")},
        },
        "pelvis":  {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+6, -24, 0]), "0.48": kf([+10, +34, 0], "easeOutExpo"), "0.90": kf([0, 0, 0])}},
        "spine_1": {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([0, -16, 0]),  "0.48": kf([0, +24, 0], "easeOutExpo"),   "0.90": kf([0, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([0, +22, 0]),  "0.48": kf([0, -26, 0], "easeOutExpo"),   "0.90": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]),"0.22": kf([-6, +26, 0]), "0.48": kf([-6, -28, 0], "easeOutExpo"),  "0.90": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]), "0.45": kf([36, 0, 0]),   "0.90": kf([2, 0, 0])}},
        "leg_bl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([-24, 0, 0]),  "0.48": kf([+24, 0, -14], "easeOutExpo"), "0.90": kf([0, 0, 0])}},
        "leg_br":  {"rotation": {"0.00": kf([0, 0, 0]), "0.22": kf([+18, 0, 0]),  "0.48": kf([-20, 0, +14], "easeOutExpo"), "0.90": kf([0, 0, 0])}},
    }
    # Hạ đuôi thấp quét ngang sát mặt cỏ tạo cung bán nguyệt
    for i in range(8):
        b5[f"tail_{i + 1}"] = {
            "rotation": {
                "0.00": kf([0, 0, 0]),
                "0.22": kf([18 + i * 2.0, -24 - i * 3.0, -8], "easeInCubic"),
                "0.48": kf([22 + i * 2.2, +32 + i * 4.0, +10], "easeOutExpo"),
                "0.72": kf([12 + i * 1.2, +14 + i * 2.0, 0]),
                "0.90": kf([0, 0, 0]),
            }
        }
    anims["animation.fenrir_boss.gale_tail_whip"] = {"animation_length": 0.90, "bones": b5}

    # Basic 6: Thiên Lang Phi Phác (`apex_pounce` — 1.15s / 23t)
    #   - 0.00s–0.25s: Khuỵu sâu 4 chân
    #   - 0.25s–0.55s: Bật nhảy vồ tới trước 8 blocks (Body Pitch: -20° lúc bay lên)
    #   - 0.55s–0.75s: Đè hai chân trước xuống mục tiêu (Body Pitch: +15° lúc đáp đất) -> hồi 1.15s
    b6 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.25": kf([0, -7.2, +4.0], "easeInCubic"), "0.52": kf([0, +9.0, -4.5], "easeOutCubic"), "0.72": kf([0, -4.2, -2.0], "easeOutExpo"), "1.15": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([+14, 0, 0], "easeInCubic"),     "0.52": kf([-20.0, 0, 0], "easeOutCubic"),    "0.72": kf([+15.0, 0, 0], "easeOutExpo"),    "1.15": kf([0, 0, 0])},
        },
        "spine_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([+8, 0, 0]),  "0.52": kf([-10, 0, 0]), "0.72": kf([+10, 0, 0]), "1.15": kf([0, 0, 0])}},
        "spine_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([+8, 0, 0]),  "0.52": kf([-10, 0, 0]), "0.72": kf([+10, 0, 0]), "1.15": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]),"0.25": kf([-4, 0, 0]),  "0.52": kf([-12, 0, 0]), "0.72": kf([+4, 0, 0]),  "1.15": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]), "0.52": kf([46, 0, 0]),  "0.78": kf([18, 0, 0]),  "1.15": kf([2, 0, 0])}},
        "leg_fl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-34, 0, 0]), "0.52": kf([-62, 0, -10], "easeOutCubic"), "0.72": kf([+22, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "leg_fr":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-34, 0, 0]), "0.52": kf([-62, 0, +10], "easeOutCubic"), "0.72": kf([+22, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "leg_bl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-26, 0, 0]), "0.52": kf([+48, 0, 0], "easeOutCubic"),   "0.72": kf([-18, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "leg_br":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-26, 0, 0]), "0.52": kf([+48, 0, 0], "easeOutCubic"),   "0.72": kf([-18, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "ear_l":   {"rotation": {"0.00": kf([0, 0, 0]), "0.52": kf([-18, 0, -14]), "1.15": kf([0, 0, 0])}},
        "ear_r":   {"rotation": {"0.00": kf([0, 0, 0]), "0.52": kf([-18, 0, +14]), "1.15": kf([0, 0, 0])}},
    }
    b6.update(tail_wave_delayed(1.15, 6, amp_x=8.0, amp_y=10.0, amp_z=3.0, delay_per_seg=0.07, cycles=1.0, bias_x=14.0))
    anims["animation.fenrir_boss.apex_pounce"] = {"animation_length": 1.15, "bones": b6}

    # =========================================================================
    # III. BỘ 8 KỸ NĂNG ĐẶC BIỆT (8 SIGNATURE MAGIC SKILLS)
    # =========================================================================

    # Skill 1: Phong Nhận Trảm (`wind_cutter` — 0.95s / 19t, cast tại 0.55s)
    #   - Vung mạnh chân trước phải chém dứt khoát (0.55s), vòng phép 2D xanh ngọc trước chân
    s1 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.35": kf([0, +4.0, +2.2], "easeInCubic"), "0.55": kf([0, -1.8, -3.2], "easeOutExpo"), "0.95": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([-16, +18, -14], "easeInCubic"), "0.55": kf([+12, -20, +8], "easeOutExpo"), "0.95": kf([0, 0, 0])},
        },
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([-12, +18, -10]), "0.55": kf([+12, -24, +6], "easeOutExpo"), "0.95": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]), "0.35": kf([-10, -14, +6]), "0.55": kf([-4, +14, -4], "easeOutExpo"), "0.95": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]),  "0.55": kf([36, 0, 0], "easeOutExpo"), "0.95": kf([2, 0, 0])}},
        "shoulder_fr": {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([-36, -22, +24], "easeInCubic"), "0.55": kf([+22, +28, -18], "easeOutExpo"), "0.95": kf([0, 0, 0])}},
        "leg_fr":      {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([-92, -22, +28], "easeInCubic"), "0.55": kf([+38, +38, -22], "easeOutExpo"), "0.95": kf([0, 0, 0])}},
        "elbow_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+30, 0, 0]), "0.55": kf([-16, 0, 0], "easeOutExpo"), "0.95": kf([0, 0, 0])}},
        "wrist_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+24, 0, 0]), "0.55": kf([-24, 0, 0], "easeOutExpo"), "0.95": kf([0, 0, 0])}},
    }
    s1.update(tail_wave_delayed(0.95, 6, amp_x=6.0, amp_y=14.0, amp_z=3.0, delay_per_seg=0.06, cycles=1.5, bias_x=6.0))
    anims["animation.fenrir_boss.wind_cutter"] = {"animation_length": 0.95, "bones": s1}

    # Skill 2: Hỏa Ngục Bộc Phá (`hellfire_roar` — 2.00s / 40t)
    #   - Ngửa đầu lên góc -15° (giữ thẳng tầm nhìn), há rộng hàm, quét luồng lửa ngang trước mặt
    s2 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.35": kf([0, -2.8, +2.0], "easeInCubic"), "0.50": kf([0, +1.5, -1.5], "easeOutExpo"), "1.65": kf([0, +1.0, -1.0]), "2.00": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-4, -14, 0]), "1.10": kf([-4, 0, 0]), "1.65": kf([-4, +14, 0]), "2.00": kf([0, 0, 0])},
        },
        "chest":  {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+8, 0, 0]),  "0.50": kf([-6, -12, 0], "easeOutExpo"), "1.10": kf([-6, 0, 0]), "1.65": kf([-6, +12, 0]), "2.00": kf([0, 0, 0])}},
        "neck_1": {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-3, -6, 0]), "1.65": kf([-3, +6, 0]), "2.00": kf([0, 0, 0])}},
        "neck_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-3, -6, 0]), "1.65": kf([-3, +6, 0]), "2.00": kf([0, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-2, -6, 0]), "1.65": kf([-2, +6, 0]), "2.00": kf([0, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-2, -6, 0]), "1.65": kf([-2, +6, 0]), "2.00": kf([0, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([-8, 0, 0]),"0.35": kf([-10, -10, 0]), "0.50": kf([-15.0, -16.0, 0], "easeOutExpo"), "1.10": kf([-15.0, 0.0, 0]), "1.65": kf([-15.0, +16.0, 0]), "2.00": kf([-8, 0, 0])}},
        "jaw":    {"rotation": {"0.00": kf([2, 0, 0]), "0.45": kf([52, 0, 0], "easeOutExpo"), "1.65": kf([48, 0, 0]), "2.00": kf([2, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-18, 0, -14]), "1.65": kf([-18, 0, -14]), "2.00": kf([0, 0, 0])}},
        "ear_r":  {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-18, 0, +14]), "1.65": kf([-18, 0, +14]), "2.00": kf([0, 0, 0])}},
    }
    s2.update(tail_wave_delayed(2.00, 10, amp_x=6.0, amp_y=12.0, amp_z=3.0, delay_per_seg=0.08, cycles=2.0, bias_x=-4.0))
    anims["animation.fenrir_boss.hellfire_roar"] = {"animation_length": 2.00, "bones": s2}

    # Skill 3: Băng Ngục Trận (`glacial_prison` — 1.20s / 24t, dậm đất tại 0.70s)
    #   - Nhấc cao chân trước phải rồi dậm mạnh xuống đất (0.70s) -> bung ma pháp trận băng r=10b
    s3 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.48": kf([0, +5.2, +2.2], "easeOutCubic"), "0.70": kf([0, -3.6, -1.8], "easeOutExpo"), "0.92": kf([0, -2.0, -1.0]), "1.20": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.48": kf([-20, +8, -8], "easeOutCubic"),   "0.70": kf([+12, -4, +4], "easeOutExpo"),   "1.20": kf([0, 0, 0])},
        },
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.48": kf([-14, +8, -6]), "0.70": kf([+10, -4, +4], "easeOutExpo"), "1.20": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]), "0.48": kf([-14, 0, 0]),  "0.70": kf([+4, 0, 0], "easeOutExpo"),    "1.20": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]),  "0.70": kf([36, 0, 0], "easeOutExpo"), "1.20": kf([2, 0, 0])}},
        "shoulder_fr": {"rotation": {"0.00": kf([0, 0, 0]), "0.48": kf([-34, 0, +10], "easeOutCubic"), "0.70": kf([+12, 0, 0], "easeOutExpo"), "1.20": kf([0, 0, 0])}},
        "leg_fr":      {"rotation": {"0.00": kf([0, 0, 0]), "0.48": kf([-86, 0, +14], "easeOutCubic"), "0.70": kf([+10, 0, 0], "easeOutExpo"), "1.20": kf([0, 0, 0])}},
        "elbow_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.48": kf([+44, 0, 0], "easeOutCubic"),   "0.70": kf([0, 0, 0], "easeOutExpo"),   "1.20": kf([0, 0, 0])}},
        "wrist_fr":    {"rotation": {"0.00": kf([0, 0, 0]), "0.48": kf([+30, 0, 0]),                   "0.70": kf([0, 0, 0], "easeOutExpo"),   "1.20": kf([0, 0, 0])}},
    }
    s3.update(tail_wave_delayed(1.20, 8, amp_x=6.5, amp_y=10.0, amp_z=2.5, delay_per_seg=0.07, cycles=1.5, bias_x=-4.0))
    anims["animation.fenrir_boss.glacial_prison"] = {"animation_length": 1.20, "bones": s3}

    # Skill 4: Lôi Đình Thiên Phạt (`thunderbolt_judgment` — 1.45s / 29t)
    #   - Ngẩng cao đầu hú vang lên trời (Head Pitch: -45°), 3 dải bờm phát sáng xanh tím
    s4 = {
        "body":   {"position": {"0.00": kf([0, 0, 0]), "0.28": kf([0, -2.8, +1.5], "easeInCubic"), "0.55": kf([0, +3.0, -1.0], "easeOutExpo"), "1.15": kf([0, +2.0, -0.6]), "1.45": kf([0, 0, 0])}},
        "chest":  {"rotation": {"0.00": kf([0, 0, 0]), "0.28": kf([+10, 0, 0]), "0.55": kf([-14, 0, 0], "easeOutExpo"), "1.15": kf([-12, 0, 0]), "1.45": kf([0, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-18, 0, 0], "easeOutExpo"), "1.15": kf([-16, 0, 0]), "1.45": kf([0, 0, 0])}},
        "neck_1": {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-12, 0, 0], "easeOutExpo"), "1.15": kf([-10, 0, 0]), "1.45": kf([0, 0, 0])}},
        "neck_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-12, 0, 0], "easeOutExpo"), "1.15": kf([-10, 0, 0]), "1.45": kf([0, 0, 0])}},
        "neck_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-10, 0, 0], "easeOutExpo"), "1.15": kf([-8, 0, 0]),  "1.45": kf([0, 0, 0])}},
        "neck_4": {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-10, 0, 0], "easeOutExpo"), "1.15": kf([-8, 0, 0]),  "1.45": kf([0, 0, 0])}},
        "head":   {"rotation": {"0.00": kf([-8, 0, 0]),"0.55": kf([-45.0, 0, 0], "easeOutExpo"),"1.15": kf([-40.0, 0, 0]), "1.45": kf([-8, 0, 0])}},
        "jaw":    {"rotation": {"0.00": kf([2, 0, 0]), "0.55": kf([50, 0, 0], "easeOutExpo"),  "1.15": kf([40, 0, 0]),  "1.45": kf([2, 0, 0])}},
        "ear_l":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-22, 0, -16]), "1.15": kf([-18, 0, -14]), "1.45": kf([0, 0, 0])}},
        "ear_r":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-22, 0, +16]), "1.15": kf([-18, 0, +14]), "1.45": kf([0, 0, 0])}},
    }
    s4.update(tail_wave_delayed(1.45, 8, amp_x=7.0, amp_y=12.0, amp_z=3.0, delay_per_seg=0.07, cycles=2.0, bias_x=-8.0))
    anims["animation.fenrir_boss.thunderbolt_judgment"] = {"animation_length": 1.45, "bones": s4}

    # Skill 5: Địa Chấn Thạch Thương (`earth_spire_surge` — 1.15s / 23t, húc đất tại 0.55s)
    #   - Húc mạnh đầu và bờm gai vai xuống mặt đất, đẩy sóng lực thẳng 18 blocks về phía trước
    s5 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.32": kf([0, +3.8, +3.2], "easeInCubic"), "0.55": kf([0, -7.8, -5.0], "easeOutExpo"), "0.82": kf([0, -5.5, -3.2]), "1.15": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.32": kf([-16, 0, 0], "easeInCubic"),     "0.55": kf([+22, 0, 0], "easeOutExpo"),     "0.82": kf([+14, 0, 0]),    "1.15": kf([0, 0, 0])},
        },
        "spine_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.32": kf([-8, 0, 0]),  "0.55": kf([+12, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "spine_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.32": kf([-10, 0, 0]), "0.55": kf([+14, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.32": kf([-12, 0, 0]), "0.55": kf([+18, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "neck_1":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([+12, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "neck_2":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([+12, 0, 0], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]),"0.32": kf([-16, 0, 0]), "0.55": kf([+24, 0, 0], "easeOutExpo"), "1.15": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]), "0.55": kf([24, 0, 0]),  "1.15": kf([2, 0, 0])}},
        "leg_fl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.32": kf([-32, 0, -10]), "0.55": kf([+24, 0, -14], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
        "leg_fr":  {"rotation": {"0.00": kf([0, 0, 0]), "0.32": kf([-32, 0, +10]), "0.55": kf([+24, 0, +14], "easeOutExpo"), "1.15": kf([0, 0, 0])}},
    }
    s5.update(tail_wave_delayed(1.15, 6, amp_x=7.0, amp_y=10.0, amp_z=3.0, delay_per_seg=0.06, cycles=1.5, bias_x=-10.0))
    anims["animation.fenrir_boss.earth_spire_surge"] = {"animation_length": 1.15, "bones": s5}

    # Skill 6: Thủy Toàn Oa (`aqua_vortex` — 1.25s / 25t)
    #   - Xoay tròn cơ thể tại chỗ một vòng nhanh 360°, quanh chân hiện vòng phép xanh biển
    s6 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.20": kf([0, -3.2, 0]), "0.55": kf([0, +2.6, 0]), "0.90": kf([0, -1.2, 0]), "1.25": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.20": kf([+6, -24, 0], "easeInCubic"), "0.78": kf([-6, +360, +8], "easeOutCubic"), "1.05": kf([0, +360, 0]), "1.25": kf([0, +360, 0])},
        },
        "spine_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.45": kf([0, +20, 0]), "1.25": kf([0, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.45": kf([-6, +24, 0]), "1.25": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]), "0.45": kf([-12, +18, 0]), "1.25": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]),  "0.55": kf([40, 0, 0]), "1.25": kf([2, 0, 0])}},
        "leg_fl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-34, 0, -14]), "1.25": kf([0, 0, 0])}},
        "leg_fr":  {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([-20, 0, +14]), "1.25": kf([0, 0, 0])}},
        "leg_bl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([+26, 0, -10]), "1.25": kf([0, 0, 0])}},
        "leg_br":  {"rotation": {"0.00": kf([0, 0, 0]), "0.50": kf([+26, 0, +10]), "1.25": kf([0, 0, 0])}},
    }
    s6.update(tail_wave_delayed(1.25, 8, amp_x=6.0, amp_y=18.0, amp_z=5.0, delay_per_seg=0.06, cycles=2.5, bias_x=10.0, bias_y=18.0))
    anims["animation.fenrir_boss.aqua_vortex"] = {"animation_length": 1.25, "bones": s6}

    # Skill 7: Thần Thánh Tịnh Hóa (`sacred_sanctuary` — 1.65s / 33t)
    #   - Đứng uy nghiêm, ưỡn ngực cao tỏa hào quang vàng kim, phóng chùm tia từ vòng phép trước ngực
    s7 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.40": kf([0, +2.4, +1.0], "easeOutCubic"), "1.30": kf([0, +2.0, +0.8]), "1.65": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.40": kf([-8.0, 0, 0], "easeOutCubic"),   "1.30": kf([-7.0, 0, 0]),    "1.65": kf([0, 0, 0])},
        },
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.40": kf([-14.0, 0, 0], "easeOutCubic"), "1.30": kf([-12.0, 0, 0]), "1.65": kf([0, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([0, 0, 0]), "0.40": kf([-12.0, 0, 0]), "1.30": kf([-10.0, 0, 0]), "1.65": kf([0, 0, 0])}},
        "neck_1":  {"rotation": {"0.00": kf([0, 0, 0]), "0.40": kf([-4.0, 0, 0]),  "1.30": kf([-4.0, 0, 0]), "1.65": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]), "0.40": kf([-6.0, 0, 0]), "1.30": kf([-6.0, 0, 0]), "1.65": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]),  "0.50": kf([18.0, 0, 0]), "1.30": kf([14.0, 0, 0]), "1.65": kf([2, 0, 0])}},
        "ear_l":   {"rotation": {"0.00": kf([0, 0, 0]),  "0.40": kf([-4, 0, -6]),  "1.30": kf([-4, 0, -6]),  "1.65": kf([0, 0, 0])}},
        "ear_r":   {"rotation": {"0.00": kf([0, 0, 0]),  "0.40": kf([-4, 0, +6]),  "1.30": kf([-4, 0, +6]),  "1.65": kf([0, 0, 0])}},
        "leg_fl":  {"rotation": {"0.00": kf([0, 0, 0]),  "0.40": kf([+6, 0, -8]),  "1.30": kf([+6, 0, -8]),  "1.65": kf([0, 0, 0])}},
        "leg_fr":  {"rotation": {"0.00": kf([0, 0, 0]),  "0.40": kf([+6, 0, +8]),  "1.30": kf([+6, 0, +8]),  "1.65": kf([0, 0, 0])}},
    }
    s7.update(tail_wave_delayed(1.65, 8, amp_x=4.0, amp_y=8.5, amp_z=2.0, delay_per_seg=0.08, cycles=2.0, bias_x=-6.0))
    anims["animation.fenrir_boss.sacred_sanctuary"] = {"animation_length": 1.65, "bones": s7}

    # Skill 8: Thần Uy Áp Chế (`sovereign_roar` — Tuyệt Kỹ, 1.60s / 32t, gầm vang 1.20s)
    #   - Ưỡn ngực, dựng đứng 3 dải bờm lưng và gầm một tiếng vang trời
    s8 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.35": kf([0, -5.0, +2.8], "easeInCubic"), "0.55": kf([0, +5.4, -2.0], "easeOutExpo"), "1.20": kf([0, +4.2, -1.5]), "1.60": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+12, 0, 0], "easeInCubic"),     "0.55": kf([-18, 0, 0], "easeOutExpo"),     "1.20": kf([-14, 0, 0]),    "1.60": kf([0, 0, 0])},
        },
        "spine_2": {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+8, 0, 0]),  "0.55": kf([-12, 0, 0], "easeOutExpo"), "1.20": kf([-10, 0, 0]), "1.60": kf([0, 0, 0])}},
        "spine_3": {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+10, 0, 0]), "0.55": kf([-14, 0, 0], "easeOutExpo"), "1.20": kf([-12, 0, 0]), "1.60": kf([0, 0, 0])}},
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.35": kf([+12, 0, 0]), "0.55": kf([-20, 0, 0], "easeOutExpo"), "1.20": kf([-18, 0, 0]), "1.60": kf([0, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-26, 0, 0], "easeOutExpo"), "1.20": kf([-24, 0, 0]), "1.60": kf([0, 0, 0])}},
        "neck_1":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-10, 0, 0], "easeOutExpo"), "1.20": kf([-8, 0, 0]),  "1.60": kf([0, 0, 0])}},
        "neck_2":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-10, 0, 0], "easeOutExpo"), "1.20": kf([-8, 0, 0]),  "1.60": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]),"0.35": kf([+6, 0, 0]),  "0.55": kf([-24, 0, 0], "easeOutExpo"), "1.20": kf([-20, 0, 0]), "1.60": kf([-8, 0, 0])}},
        "jaw":     {"rotation": {"0.00": kf([2, 0, 0]), "0.55": kf([56, 0, 0], "easeOutExpo"), "1.20": kf([46, 0, 0]), "1.60": kf([2, 0, 0])}},
        "ear_l":   {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-24, 0, -18]), "1.20": kf([-20, 0, -14]), "1.60": kf([0, 0, 0])}},
        "ear_r":   {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-24, 0, +18]), "1.20": kf([-20, 0, +14]), "1.60": kf([0, 0, 0])}},
        "leg_fl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-22, 0, -12], "easeOutExpo"), "1.20": kf([-16, 0, -10]), "1.60": kf([0, 0, 0])}},
        "leg_fr":  {"rotation": {"0.00": kf([0, 0, 0]), "0.55": kf([-22, 0, +12], "easeOutExpo"), "1.20": kf([-16, 0, +10]), "1.60": kf([0, 0, 0])}},
    }
    s8.update(tail_wave_delayed(1.60, 10, amp_x=9.0, amp_y=14.0, amp_z=4.0, delay_per_seg=0.06, cycles=3.0, bias_x=-10.0))
    anims["animation.fenrir_boss.sovereign_roar"] = {"animation_length": 1.60, "bones": s8}

    # =========================================================================
    # IV. HỆ THỐNG ĐỠ ĐÒN & PHẢN DAME (3 COUNTERS & BARRIER)
    # =========================================================================

    # Counter 1: Kết Giới Thần Thú (`aegis_barrier` — 1.80s / 36t)
    c1 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.25": kf([0, -2.4, +1.2], "easeOutCubic"), "1.50": kf([0, -1.8, +1.0]), "1.80": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-6, 0, 0]), "1.50": kf([-5, 0, 0]), "1.80": kf([0, 0, 0])},
        },
        "chest":   {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-8, 0, 0]), "1.50": kf([-6, 0, 0]), "1.80": kf([0, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-10, 0, 0]), "1.50": kf([-8, 0, 0]), "1.80": kf([0, 0, 0])}},
        "head":    {"rotation": {"0.00": kf([-8, 0, 0]), "0.25": kf([-10, 0, 0]), "1.50": kf([-10, 0, 0]), "1.80": kf([-8, 0, 0])}},
        "ear_l":   {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-16, 0, -14]), "1.50": kf([-16, 0, -14]), "1.80": kf([0, 0, 0])}},
        "ear_r":   {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-16, 0, +14]), "1.50": kf([-16, 0, +14]), "1.80": kf([0, 0, 0])}},
        "leg_fl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-16, 0, -12]), "1.50": kf([-14, 0, -10]), "1.80": kf([0, 0, 0])}},
        "leg_fr":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([-16, 0, +12]), "1.50": kf([-14, 0, +10]), "1.80": kf([0, 0, 0])}},
        "leg_bl":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([+14, 0, -8]),  "1.50": kf([+12, 0, -8]),  "1.80": kf([0, 0, 0])}},
        "leg_br":  {"rotation": {"0.00": kf([0, 0, 0]), "0.25": kf([+14, 0, +8]),  "1.50": kf([+12, 0, +8]),  "1.80": kf([0, 0, 0])}},
    }
    c1.update(tail_wave_delayed(1.80, 8, amp_x=4.5, amp_y=9.0, amp_z=2.5, delay_per_seg=0.08, cycles=2.0, bias_x=-4.0))
    anims["animation.fenrir_boss.aegis_barrier"] = {"animation_length": 1.80, "bones": c1}

    # Counter 2: Bờm Gai Phản Kích (`spiked_mane_deflect` — 0.45s / 9t)
    #   - Giật mạnh vai và cổ dùng bờm gai nhọn gạt bật vũ khí người chơi!
    c2 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.15": kf([+2.5, -1.8, -1.2], "easeOutExpo"), "0.45": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-4, +24, -18], "easeOutExpo"),     "0.45": kf([0, 0, 0])},
        },
        "chest":    {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-8, +28, -16], "easeOutExpo"), "0.45": kf([0, 0, 0])}},
        "mane_top": {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-18, +18, -18], "easeOutExpo"),"0.45": kf([0, 0, 0])}},
        "neck_1":   {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-6, +20, -10], "easeOutExpo"), "0.45": kf([0, 0, 0])}},
        "neck_2":   {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-6, +20, -10], "easeOutExpo"), "0.45": kf([0, 0, 0])}},
        "head":     {"rotation": {"0.00": kf([-8, 0, 0]),"0.15": kf([-4, -22, +12], "easeOutExpo"), "0.45": kf([-8, 0, 0])}},
        "jaw":      {"rotation": {"0.00": kf([2, 0, 0]), "0.15": kf([30, 0, 0]), "0.45": kf([2, 0, 0])}},
        "shoulder_fr": {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-22, +22, +24], "easeOutExpo"), "0.45": kf([0, 0, 0])}},
    }
    c2.update(tail_wave_delayed(0.45, 4, amp_x=6.0, amp_y=12.0, amp_z=4.0, delay_per_seg=0.04, cycles=1.0, bias_x=6.0))
    anims["animation.fenrir_boss.spiked_mane_deflect"] = {"animation_length": 0.45, "bones": c2}

    # Counter 3: Thuấn Di Tàn Ảnh (`shadow_step` — 0.50s / 10t)
    c3 = {
        "body": {
            "position": {"0.00": kf([0, 0, 0]), "0.15": kf([0, -5.5, +4.0], "easeInCubic"), "0.35": kf([0, +1.5, -5.0], "easeOutExpo"), "0.50": kf([0, 0, 0])},
            "rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([+12, 0, 0]), "0.35": kf([-10, 0, 0], "easeOutExpo"), "0.50": kf([0, 0, 0])},
        },
        "head":   {"rotation": {"0.00": kf([-8, 0, 0]), "0.25": kf([-4, 0, 0]), "0.50": kf([-8, 0, 0])}},
        "leg_fl": {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-40, 0, 0]), "0.35": kf([+30, 0, 0]), "0.50": kf([0, 0, 0])}},
        "leg_fr": {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-40, 0, 0]), "0.35": kf([+30, 0, 0]), "0.50": kf([0, 0, 0])}},
        "leg_bl": {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-22, 0, 0]), "0.35": kf([+36, 0, 0]), "0.50": kf([0, 0, 0])}},
        "leg_br": {"rotation": {"0.00": kf([0, 0, 0]), "0.15": kf([-22, 0, 0]), "0.35": kf([+36, 0, 0]), "0.50": kf([0, 0, 0])}},
    }
    c3.update(tail_wave_delayed(0.50, 4, amp_x=6.0, amp_y=8.0, amp_z=2.0, delay_per_seg=0.04, cycles=1.0, bias_x=22.0))
    anims["animation.fenrir_boss.shadow_step"] = {"animation_length": 0.50, "bones": c3}

    return anims


def validate_and_write():
    geo = json.load(open(GEO_PATH, "r", encoding="utf-8"))
    valid_bones = {b["name"] for b in geo["minecraft:geometry"][0]["bones"]}

    # Khớp thuộc quyền sở hữu độc quyền của FenrirGeoModel.java — tuyệt đối không keyframe!
    forbidden_substrings = ("plume", "tuft", "cuff", "wisp", "forearm_", "shin_", "beard", "streamer", "crest", "collar", "flank", "eyelid", "ear_l_tip", "ear_r_tip")

    anims = build_all_animations()
    for aname, adata in anims.items():
        for bname in adata["bones"].keys():
            if bname not in valid_bones:
                raise ValueError(f"Unknown bone '{bname}' in animation '{aname}'!")
            if any(f in bname for f in forbidden_substrings):
                raise ValueError(f"Conflict bone '{bname}' in animation '{aname}' belongs to FenrirGeoModel!")

    payload = {"format_version": "1.8.0", "animations": anims}
    ANIM_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(ANIM_PATH, "w", encoding="utf-8") as f:
        json.dump(payload, f, indent=2)
    print(f"FEL_ANIM_OK: wrote {len(anims)} validated animations to {ANIM_PATH}")
    for aname, adata in anims.items():
        print(f"  - {aname:44s} len={adata['animation_length']:4.2f}s loop={str(adata.get('loop', False)):18s} bones={len(adata['bones'])}")


if __name__ == "__main__":
    validate_and_write()

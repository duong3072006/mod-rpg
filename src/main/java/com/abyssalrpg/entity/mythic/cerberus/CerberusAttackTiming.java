package com.abyssalrpg.entity.mythic.cerberus;

import com.abyssalrpg.config.CerberusConfig;
import com.abyssalrpg.entity.mythic.CerberusBossEntity.SkillState;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bảng định nghĩa timeline thống nhất (Single Source of Truth) 1:1 giữa `cerberus.animation.json`
 * và toàn bộ cửa sổ sát thương / VFX trên Server của Boss Cerberus v5:
 * - 6-Hit Melee Combo
 * - 8 Signature Hellfire Skills (bao gồm Tuyệt Kỹ Pha 2 Overdrive)
 * - 3 Thế Đỡ Đòn & Phản Công (Molten Phalanx Guard, Triple-Horn Parry, Hellhound Backstep)
 * - Đồng bộ 0-tick drift với single unified `AnimationController("main", 1)`!
 */
public final class CerberusAttackTiming {
    private CerberusAttackTiming() {}

    public record HitWindow(int hitStartTick, int hitEndTick, int impactTick) {
        public boolean isActive(double prevAnimTick, double currAnimTick) {
            return currAnimTick >= hitStartTick && prevAnimTick <= hitEndTick;
        }

        public boolean crossedImpact(double prevAnimTick, double currAnimTick) {
            return prevAnimTick < impactTick && currAnimTick >= impactTick;
        }
    }

    public record SkillTimeline(
            SkillState state,
            String animKey,
            int totalTicks,
            int lockAimTick,
            boolean allowSpeedup,
            HitWindow... hitWindows
    ) {}

    private static final Map<SkillState, SkillTimeline> TABLE = new EnumMap<>(SkillState.class);

    static {
        // === II. COMBO ĐÁNH THƯỜNG 6 NHỊP (khớp 1:1 với generate_cerberus_animations.py) ===
        // Hit 1: Tam Đầu Liên Phệ (0.90s = 18t -> Trái t=5, Phải t=9, Giữa t=13)
        reg(new SkillTimeline(SkillState.TRIPLE_ALTERNATING_BITE, "cerberus_triple_bite", 18, 12, true,
                new HitWindow(4, 6, 5),
                new HitWindow(8, 10, 9),
                new HitWindow(12, 14, 13)));

        // Hit 2: Hỏa Trảo Hoành Tảo (0.95s = 19t -> Impact t=9)
        reg(new SkillTimeline(SkillState.MAGMA_CLAW_SWIPE, "cerberus_magma_claw_swipe", 19, 7, true,
                new HitWindow(8, 11, 9)));

        // Hit 3: Song Trảo Thập Tự (1.10s = 22t -> Trái t=5, Phải t=10 = dấu X!)
        reg(new SkillTimeline(SkillState.CROSS_CLAW_REND, "cerberus_cross_claw_rend", 22, 8, true,
                new HitWindow(4, 6, 5),
                new HitWindow(9, 11, 10)));

        // Hit 4: Địa Ngục Phi Phác (1.40s = 28t -> Crouch 0..5, Leap 6..15, Slam t=16)
        reg(new SkillTimeline(SkillState.HELLHOUND_POUNCE, "cerberus_hellhound_pounce", 28, 7, true,
                new HitWindow(6, 15, 6),
                new HitWindow(15, 18, 16)));

        // Hit 5: Nham Thạch Vĩ Trảm (1.15s = 23t -> Whip Sweep Impact t=11)
        reg(new SkillTimeline(SkillState.MOLTEN_TAIL_WHIP, "cerberus_molten_tail_whip", 23, 5, true,
                new HitWindow(9, 14, 11)));

        // Hit 6: Tam Giác Hất Tung (1.05s = 21t -> Uppercut Impact t=10)
        reg(new SkillTimeline(SkillState.TRIPLE_HORN_UPPERCUT, "cerberus_triple_horn_uppercut", 21, 7, true,
                new HitWindow(9, 12, 10)));

        // === III. 8 KỸ NĂNG ĐẶC BIỆT ===
        // Skill 1: Tam Đầu Hỏa Ngục Hống (2.40s = 48t -> Active 3-beam Smart Target 12..38t)
        reg(new SkillTimeline(SkillState.CERBERUS_TRI_BREATH, "cerberus_tri_breath", 48, 10, true,
                new HitWindow(12, 38, 12)));

        // Skill 2: Địa Ngục Trận Pháp (1.50s = 30t -> Circle t=2, Slam & Magma Pillars erupt +0.6s = t=14)
        reg(new SkillTimeline(SkillState.TARTARUS_MAGMA_PRISON, "cerberus_tartarus_prison", 30, 10, true,
                new HitWindow(13, 18, 14)));

        // Skill 3: Mưa Thiên Thạch Địa Ngục (1.80s = 36t -> 6 sky circles launch t=10,13,16,19,22,25)
        reg(new SkillTimeline(SkillState.HELLFIRE_METEOR_BARRAGE, "cerberus_meteor_barrage", 36, 8, true,
                new HitWindow(10, 11, 10),
                new HitWindow(13, 14, 13),
                new HitWindow(16, 17, 16),
                new HitWindow(19, 20, 19),
                new HitWindow(22, 23, 22),
                new HitWindow(25, 26, 25)));

        // Skill 4: Hội Tụ Hủy Diệt (2.10s = 42t -> 3-head triangle 0..14t -> Colossal 38b beam 15..34t)
        reg(new SkillTimeline(SkillState.TRINITY_HELL_BEAM, "cerberus_trinity_beam", 42, 13, true,
                new HitWindow(15, 34, 15)));

        // Skill 5: Bão Lửa Xoáy Tròn (1.60s = 32t -> 2 full 360° spins 6..25t, r=13b)
        reg(new SkillTimeline(SkillState.INFERNAL_MAELSTROM_SPIN, "cerberus_maelstrom_spin", 32, 4, true,
                new HitWindow(6, 25, 6)));

        // Skill 6: Xiềng Xích Linh Hồn (1.30s = 26t -> Chain Latch & Yank t=6..14 -> Double Side-Head Bite t=17)
        reg(new SkillTimeline(SkillState.CHAINS_OF_HADES, "cerberus_chains_of_hades", 26, 5, true,
                new HitWindow(6, 14, 6),
                new HitWindow(16, 19, 17)));

        // Skill 7: Sóng Xung Kích Địa Chấn (1.40s = 28t -> Headbutt Slam t=11 -> Sequential 24b Spike Line 11..22t)
        reg(new SkillTimeline(SkillState.CHTHONIC_SHOCKWAVE, "cerberus_chthonic_shockwave", 28, 9, true,
                new HitWindow(11, 22, 11)));

        // Skill 8: Cuồng Nộ Tam Thủ (Tuyệt Kỹ Pha 2 <40% HP — 2.00s = 40t, Burst t=16, fixed 1.0x)
        reg(new SkillTimeline(SkillState.CERBERUS_OVERDRIVE, "cerberus_overdrive", 40, 0, false,
                new HitWindow(15, 20, 16)));

        // === IV. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG ===
        // Guard 1: Giáp Nham Thạch Tam Đầu (1.50s = 30t -> Guard active 3..26t)
        reg(new SkillTimeline(SkillState.MOLTEN_PHALANX_GUARD, "cerberus_molten_phalanx", 30, 4, false,
                new HitWindow(3, 26, 4)));

        // Guard 2: Tam Giác Gạt Kiếm (0.85s = 17t -> Parry Clang t=2, 2-Head Counter Bite t=9)
        reg(new SkillTimeline(SkillState.TRIPLE_HORN_PARRY, "cerberus_triple_horn_parry", 17, 6, true,
                new HitWindow(2, 4, 2),
                new HitWindow(8, 11, 9)));

        // Guard 3: Bật Nhảy Bùng Nổ (0.90s = 18t -> Stomp Blast 8b KB t=4, Backstep 10b t=5..14 -> Chains into TRI_BREATH!)
        reg(new SkillTimeline(SkillState.HELLHOUND_BACKSTEP, "cerberus_hellhound_backstep", 18, 4, false,
                new HitWindow(3, 6, 4),
                new HitWindow(5, 14, 5)));

        // === CHUYỂN PHASE 2 TÁCH 3 CÁ THỂ & ĐÁP ĐẤT & CHẾT ===
        reg(new SkillTimeline(SkillState.PHASE_SPLIT, "cerberus_overdrive", 40, 0, false));
        reg(new SkillTimeline(SkillState.LAND_SPAWN, "cerberus_land_spawn", 24, 0, false));
        reg(new SkillTimeline(SkillState.DEATH, "cerberus_death", 55, 0, false));
    }

    private static void reg(SkillTimeline tl) {
        TABLE.put(tl.state(), tl);
    }

    public static SkillTimeline forSkill(SkillState state) {
        return TABLE.get(state);
    }

    public static Map<SkillState, SkillTimeline> allTimelines() {
        return TABLE;
    }

    /**
     * Tốc độ phát animation đồng bộ 1:1 giữa Server và GeckoLib Client:
     * - Phase 1: 1.00f
     * - Phase 2 (Cuồng Nộ Tam Thủ <40% HP): +30% (`1.30f`) cho các đòn đánh & kỹ năng!
     */
    public static float getAnimSpeed(SkillState state, boolean overdriveActive) {
        SkillTimeline tl = TABLE.get(state);
        if (tl == null || !tl.allowSpeedup() || !overdriveActive) {
            return 1.0f;
        }
        return CerberusConfig.get().overdriveAttackSpeedMultiplier;
    }
}

package com.abyssalrpg.entity.mythic.cinder;

import com.abyssalrpg.config.CinderDragonConfig;
import com.abyssalrpg.entity.mythic.CinderDragonBossEntity.SkillState;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bảng timeline đồng bộ 0-tick giữa `cinder_dragon.animation.json` và logic hitbox/VFX trên Server:
 * - 6 Đòn Đánh Thường tầm 2.5x (Wind-up 0.35–0.55s, Strike sắc bén, Hold rõ ràng).
 * - 4 Kỹ Năng Đặc Biệt anime (vòng phép thuật 2D kiểu Fairy Tail).
 * - 3 Cơ Chế Đỡ Đòn & Phản Công (Thiết Dực Bích, Hắc Giác Gạt Kiếm, Bạo Phong Bật Nhảy).
 * - 5 Timeline Phase 2 "Hỏa Long Vô Form" (4 chiêu độc quyền + biến hình 5.5s).
 */
public final class DragonAttackTiming {
    private DragonAttackTiming() {}

    public record HitWindow(int startTick, int endTick, int impactTick) {
        public boolean isActive(double prevAnimTick, double currAnimTick) {
            return currAnimTick >= startTick && prevAnimTick <= endTick;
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
            boolean allowPhase2Speedup,
            HitWindow... hitWindows
    ) {}

    private static final Map<SkillState, SkillTimeline> TABLE = new EnumMap<>(SkillState.class);

    static {
        // --- II. 6 ĐÒN ĐÁNH THƯỜNG (TẦM 2.5x — TĂNG TỐC 1.2x Ở PHASE 2) ---
        // 1. Trảo Huyết Trảm (0.95s = 19t): lấy đà 0..9t, quật 9..12t (impact 10t), giữ thế 12..19t
        reg(new SkillTimeline(SkillState.ATTACK_CRIMSON_CLAW, "attack_crimson_claw", 19, 8, true,
                new HitWindow(9, 12, 10)));
        // 2. Liên Hoàn Song Trảo (0.95s = 19t): lấy đà 0..7t, Hit 1 @ 8t (7..10t), Hit 2 @ 12t (11..14t), giữ 14..19t
        reg(new SkillTimeline(SkillState.ATTACK_TWIN_CLAW_CROSS, "attack_twin_claw_cross", 19, 7, true,
                new HitWindow(7, 10, 8),
                new HitWindow(11, 14, 12)));
        // 3. Long Hàm Xé Xác (0.95s = 19t): thu cổ 0..9t, phóng cắn & giật 9..13t (impact 10t), giữ 13..19t
        reg(new SkillTimeline(SkillState.ATTACK_PREDATOR_BITE, "attack_predator_bite", 19, 8, true,
                new HitWindow(9, 13, 10)));
        // 4. Quét Đuôi Bán Nguyệt (1.00s = 20t): xoay trái 0..10t, quét 190° phải 10..15t, giữ 15..20t
        reg(new SkillTimeline(SkillState.ATTACK_CRESCENT_TAIL, "attack_crescent_tail", 20, 6, true,
                new HitWindow(10, 15, 11)));
        // 5. Thiết Vĩ Giáng Thiên (1.05s = 21t): nhấc đuôi 95° 0..11t, quật dọc 11..14t (impact 12t), cắm đất 0.35s
        reg(new SkillTimeline(SkillState.ATTACK_METEOR_TAIL_SLAM, "attack_meteor_tail_slam", 21, 8, true,
                new HitWindow(11, 14, 12)));
        // 6. Toái Giác Hất Tung (0.95s = 19t): hạ vai khóa sừng 0..9t, hất tung 8b 9..13t (impact 10t), giữ 0.30s
        reg(new SkillTimeline(SkillState.ATTACK_SKYWARD_HORN_TOSS, "attack_skyward_horn_toss", 19, 8, true,
                new HitWindow(9, 13, 10)));

        // --- III. 4 KỸ NĂNG ĐẶC BIỆT (FAIRY TAIL 2D CIRCLES & TẦM 2.5x) ---
        // 1. Hỏa Long Hống (2.80s = 56t): tụ lực 0..17t (0.85s), khai hỏa quét 17..47t (1.50s), thu 47..56t
        reg(new SkillTimeline(SkillState.SKILL_CRIMSON_ROAR, "skill_crimson_roar", 56, 16, false,
                new HitWindow(17, 47, 17)));
        // 2. Trọng Lực Diệt Long (1.50s = 30t): dựng người 0..16t (0.80s), giáng đòn 16..20t (impact 18t), uy áp 0.50s
        reg(new SkillTimeline(SkillState.SKILL_ABYSSAL_GRAVITY, "skill_abyssal_gravity", 30, 14, true,
                new HitWindow(17, 20, 18)));
        // 3. Diệt Long Tinh Quang Trận (2.30s = 46t): cất cánh 0..12t, triệu hồi 7 vòng phép & mưa lao 12..36t, đáp 36..46t
        reg(new SkillTimeline(SkillState.SKILL_ETERNAL_STARFALL, "skill_eternal_starfall", 46, 12, false,
                new HitWindow(24, 38, 24)));
        // 4. Huyết Dực Xung Kích (1.65s = 33t): nạp lực 0..12t (0.60s), lướt 32b 12..26t (0.70s), phanh trượt 26..33t (0.35s)
        reg(new SkillTimeline(SkillState.SKILL_CRIMSON_BLITZ, "skill_crimson_blitz", 33, 12, false,
                new HitWindow(12, 26, 12)));

        // --- IV. 3 KIỂU ĐỠ ĐÒN & PHẢN CÔNG ---
        // 1. Thiết Dực Bích (1.80s = 36t)
        reg(new SkillTimeline(SkillState.GUARD_AEGIS_WING, "guard_aegis_wing", 36, 36, false));
        // 2. Hắc Giác Gạt Kiếm (0.90s = 18t; 0..5t = 0.25s gạt sừng -> nối thẳng Long Hàm Xé Xác 1.4x)
        reg(new SkillTimeline(SkillState.PARRY_HORN_CROSS, "parry_horn_cross", 18, 5, false,
                new HitWindow(1, 5, 2)));
        // 3. Bạo Phong Bật Nhảy (1.10s = 22t): 0..5t gập cánh, 5..17t bung cánh sóng 12b + nhảy lùi 14b, 17..22t hạ cánh
        reg(new SkillTimeline(SkillState.EVADE_GALE_REPULSE, "evade_gale_repulse", 22, 5, false,
                new HitWindow(5, 17, 5)));

        // --- V. PHASE 2 "HỎA LONG VÔ FORM": 4 CHIÊU ĐỘC QUYỀN + BIẾN HÌNH ---
        reg(new SkillTimeline(SkillState.SKYFALL_INFERNO, "skyfall_inferno", 92, 18, false,
                new HitWindow(28, 68, 28),
                new HitWindow(79, 82, 80)));
        reg(new SkillTimeline(SkillState.SCORCHED_EARTH_BEAM, "beam", 64, 22, false,
                new HitWindow(26, 48, 26)));
        reg(new SkillTimeline(SkillState.CATACLYSM_WING_DIVE, "dive", 76, 44, false,
                new HitWindow(51, 54, 52),
                new HitWindow(57, 60, 58)));
        reg(new SkillTimeline(SkillState.ASHEN_SUPERNOVA, "supernova", 88, 42, false,
                new HitWindow(46, 49, 46),
                new HitWindow(56, 58, 56),
                new HitWindow(66, 68, 66)));
        reg(new SkillTimeline(SkillState.PHASE_CHANGE, "phase_change", 110, 0, false));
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

    /** Tốc độ phát đồng bộ 0-tick giữa Server và Client (tự nhân 1.2x ở Phase 2 cho đòn phù hợp & 1.4x khi Parry). */
    public static float getAnimSpeed(SkillState state, boolean phase2, float extraSpeedMult) {
        float base = 1.0f;
        if (phase2) {
            SkillTimeline tl = TABLE.get(state);
            if (tl != null && tl.allowPhase2Speedup()) {
                base = CinderDragonConfig.get().phase2AttackAnimSpeed;
            }
        }
        return Math.max(0.5f, Math.min(2.0f, base * extraSpeedMult));
    }
}

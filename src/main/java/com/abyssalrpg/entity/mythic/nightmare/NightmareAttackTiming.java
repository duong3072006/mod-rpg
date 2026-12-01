package com.abyssalrpg.entity.mythic.nightmare;

import com.abyssalrpg.config.NightmareKnightConfig;
import com.abyssalrpg.entity.mythic.NightmareKnightBossEntity.SkillState;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bảng định nghĩa timeline thống nhất (Single Source of Truth) khớp tuyệt đối 1:1 với
 * `nightmare_knight.animation.json` (tạo từ `tools/generate_nightmare_animations.py`)!
 *
 * Mọi đòn đều kết thúc bằng 0.35s (7 ticks) hồi thế thẳng đứng về `knight_combat_idle`
 * và dùng đường cong `easeInCubic`/`easeInQuad` vào đúng `impactTick` -> 0.00-tick lệch!
 */
public final class NightmareAttackTiming {
    private NightmareAttackTiming() {}

    public record HitWindow(int startTick, int endTick, int impactTick) {
        public boolean isActive(double prevAnimTick, double currAnimTick) {
            return currAnimTick >= startTick && prevAnimTick <= endTick;
        }

        public boolean crossedImpact(double prevAnimTick, double currAnimTick) {
            return prevAnimTick < impactTick && currAnimTick >= impactTick;
        }

        public double impactSeconds() {
            return impactTick / 20.0;
        }
    }

    public record SkillTimeline(
            SkillState state,
            String animKey,
            int totalTicks,
            int lockAimTick,
            boolean allowPhase2Speedup,
            HitWindow... hitWindows
    ) {
        public double animationLengthSeconds() {
            return totalTicks / 20.0;
        }
    }

    private static final Map<SkillState, SkillTimeline> TABLE = new EnumMap<>(SkillState.class);

    static {
        // --- Di chuyển nhảy không trung ---
        reg(new SkillTimeline(SkillState.AERIAL_VAULT, "knight_aerial_vault", 18, 4, true,
                new HitWindow(4, 6, 4)));

        // --- Combo Đánh Thường 6 Nhịp Đại Kiếm (0.35s cuối hồi Combat Idle) ---
        reg(new SkillTimeline(SkillState.MELEE_WIDE_SWEEP, "knight_melee_wide_sweep", 18, 7, true,
                new HitWindow(9, 12, 10)));
        reg(new SkillTimeline(SkillState.MELEE_RISING_CLEAVE, "knight_melee_rising_cleave", 19, 6, true,
                new HitWindow(9, 12, 10)));
        reg(new SkillTimeline(SkillState.MELEE_EXEC_SLAM, "knight_melee_exec_slam", 24, 9, true,
                new HitWindow(11, 14, 12)));
        reg(new SkillTimeline(SkillState.MELEE_LUNGE_THRUST, "knight_melee_lunge_thrust", 20, 6, true,
                new HitWindow(8, 12, 9)));
        reg(new SkillTimeline(SkillState.MELEE_WING_WHIRLWIND, "knight_melee_wing_whirlwind", 23, 5, true,
                new HitWindow(7, 11, 8),
                new HitWindow(12, 15, 13)));
        reg(new SkillTimeline(SkillState.MELEE_DOOM_CROSS, "knight_melee_doom_cross", 22, 4, true,
                new HitWindow(4, 7, 5),
                new HitWindow(11, 14, 12)));

        // --- 8 Kỹ Năng Đặc Biệt (Vòng Phép Fairy Tail & Đại Kiếm) ---
        reg(new SkillTimeline(SkillState.SKILL_CRESCENT_WAVE, "knight_skill_crescent_wave", 26, 12, true,
                new HitWindow(14, 17, 15)));
        reg(new SkillTimeline(SkillState.SKILL_CROSS_BARRAGE, "knight_skill_cross_barrage", 32, 8, true,
                new HitWindow(11, 12, 11),
                new HitWindow(17, 18, 17),
                new HitWindow(23, 24, 23)));
        reg(new SkillTimeline(SkillState.SKILL_SWORD_RAIN, "knight_skill_sword_rain", 36, 10, true,
                new HitWindow(10, 11, 10)));
        reg(new SkillTimeline(SkillState.SKILL_METEOR_SLAM, "knight_skill_meteor_slam", 42, 18, true,
                new HitWindow(26, 30, 27)));
        reg(new SkillTimeline(SkillState.SKILL_WING_CHARGE, "knight_skill_wing_charge", 28, 7, true,
                new HitWindow(7, 21, 8)));
        reg(new SkillTimeline(SkillState.SKILL_SOUL_GRASP, "knight_skill_soul_grasp", 26, 10, true,
                new HitWindow(10, 15, 11)));
        reg(new SkillTimeline(SkillState.SKILL_DARK_DOMAIN, "knight_skill_dark_domain", 38, 10, true,
                new HitWindow(14, 15, 14)));
        reg(new SkillTimeline(SkillState.SKILL_ECLIPSE, "knight_skill_eclipse", 52, 30, false,
                new HitWindow(34, 40, 36)));

        // --- 3 Thế Đỡ Đòn & Phản Công ---
        reg(new SkillTimeline(SkillState.GUARD_WING_AEGIS, "knight_guard_wing_aegis", 32, 6, false,
                new HitWindow(5, 25, 6)));
        reg(new SkillTimeline(SkillState.PARRY_DEFLECT, "knight_parry_deflect", 17, 5, false,
                new HitWindow(4, 6, 5)));
        reg(new SkillTimeline(SkillState.COUNTER_SHADOW, "knight_counter_shadow", 19, 9, false,
                new HitWindow(8, 10, 9)));

        // --- Chuyển Phase 2 cố định 1.0x trong 120 tick (6.00s) ---
        reg(new SkillTimeline(SkillState.PHASE_CHANGE, "knight_phase_change", 120, 0, false));
    }

    private static void reg(SkillTimeline tl) {
        TABLE.put(tl.state(), tl);
    }

    public static SkillTimeline forSkill(SkillState state) {
        return TABLE.get(state);
    }

    public static float getAnimSpeed(SkillState state, boolean phase2) {
        SkillTimeline tl = TABLE.get(state);
        if (tl == null || !phase2 || !tl.allowPhase2Speedup()) {
            return 1.0f;
        }
        return NightmareKnightConfig.get().phase2AttackAnimSpeed;
    }
}

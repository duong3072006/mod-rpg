package com.abyssalrpg.entity.mythic.leviathan;

import com.abyssalrpg.config.LeviathanConfig;
import com.abyssalrpg.entity.mythic.LeviathanBossEntity.SkillState;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bảng định nghĩa timeline chuẩn 1:1 giữa `leviathan.animation.json` và cửa sổ sát thương / VFX Server
 * cho toàn bộ 5 Đòn Cận Chiến, 8 Kỹ Năng Đặc Biệt và 3 Thế Đỡ Đòn & Phản Công của Boss Leviathan v3.
 *
 * Quy ước cứng (20 ticks = 1.00 giây ở tốc độ 1.0x):
 * - `totalTicks == Math.round(animation_length * 20)` khớp tuyệt đối 100% với `leviathan.animation.json`.
 */
public final class LeviathanAttackTiming {
    private LeviathanAttackTiming() {}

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
    ) {
        public double animationLengthSeconds() {
            return totalTicks / 20.0;
        }
    }

    private static final Map<SkillState, SkillTimeline> TABLE = new EnumMap<>(SkillState.class);

    static {
        // --- II. 5-Hit Melee Combo ---
        reg(new SkillTimeline(SkillState.LUNGE_BITE, "leviathan_lunge_bite", 20, 6, true,
                new HitWindow(6, 10, 9)));
        reg(new SkillTimeline(SkillState.HYDRO_FIN_SLASH, "leviathan_hydro_fin_slash", 21, 6, true,
                new HitWindow(8, 12, 11)));
        reg(new SkillTimeline(SkillState.SPIRAL_BARREL_ROLL, "leviathan_spiral_barrel_roll", 24, 5, true,
                new HitWindow(5, 15, 7)));
        reg(new SkillTimeline(SkillState.TIDAL_TAIL_WHIP, "leviathan_tidal_tail_whip", 25, 7, true,
                new HitWindow(10, 15, 13)));
        reg(new SkillTimeline(SkillState.ABYSSAL_BODY_SLAM, "leviathan_abyssal_body_slam", 26, 9, true,
                new HitWindow(13, 16, 14)));

        // --- III. 8 Signature Skills ---
        reg(new SkillTimeline(SkillState.HYDRO_THERMAL_ROAR, "leviathan_hydro_thermal_roar", 46, 15, false,
                new HitWindow(15, 37, 15)));
        reg(new SkillTimeline(SkillState.ABYSSAL_PRESSURE_DOMAIN, "leviathan_abyssal_pressure_domain", 30, 8, false,
                new HitWindow(12, 22, 12)));
        reg(new SkillTimeline(SkillState.HYDRO_MAGMA_BARRAGE, "leviathan_hydro_magma_barrage", 36, 30, false,
                new HitWindow(6, 30, 6)));
        reg(new SkillTimeline(SkillState.TSUNAMI_SURGE, "leviathan_tsunami_surge", 32, 9, false,
                new HitWindow(11, 12, 11),
                new HitWindow(16, 17, 16),
                new HitWindow(21, 22, 21)));
        reg(new SkillTimeline(SkillState.MAELSTROM_VORTEX, "leviathan_maelstrom_vortex", 40, 26, false,
                new HitWindow(4, 26, 4),
                new HitWindow(30, 34, 33)));
        reg(new SkillTimeline(SkillState.DEEP_SEA_SONIC_PULSE, "leviathan_sonic_pulse", 28, 7, false,
                new HitWindow(8, 9, 8),
                new HitWindow(13, 14, 13),
                new HitWindow(18, 19, 18)));
        reg(new SkillTimeline(SkillState.SUBMERGED_AMBUSH, "leviathan_submerged_ambush", 48, 30, false,
                new HitWindow(16, 31, 16),
                new HitWindow(32, 41, 37)));
        reg(new SkillTimeline(SkillState.LEVIATHAN_CATACLYSM, "leviathan_cataclysm", 56, 22, false,
                new HitWindow(26, 44, 28)));

        // --- IV. 3 Guard & Counter Mechanics ---
        reg(new SkillTimeline(SkillState.ABYSSAL_SCALE_AEGIS, "leviathan_scale_aegis", 32, 4, false,
                new HitWindow(4, 26, 4)));
        reg(new SkillTimeline(SkillState.HYDRO_FIN_PARRY, "leviathan_hydro_fin_parry", 17, 4, false,
                new HitWindow(4, 10, 4)));
        reg(new SkillTimeline(SkillState.RIPTIDE_SLIP_COUNTER, "leviathan_riptide_slip", 19, 5, false,
                new HitWindow(4, 14, 5)));

        // --- V. System ---
        reg(new SkillTimeline(SkillState.PHASE_CHANGE, "leviathan_phase_change", 90, 0, false));
        reg(new SkillTimeline(SkillState.DEATH, "leviathan_death", 60, 0, false));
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

    public static float getAnimSpeed(SkillState state, boolean phase2) {
        SkillTimeline tl = TABLE.get(state);
        if (tl == null || !tl.allowSpeedup() || !phase2) {
            return 1.0f;
        }
        return LeviathanConfig.get().phase2AttackAnimSpeed;
    }
}

package com.abyssalrpg.entity.mythic.hydra;

import com.abyssalrpg.config.SpiritHydraConfig;
import com.abyssalrpg.entity.mythic.HydraBossEntity.SkillState;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bảng timeline chuẩn 1:1 giữa `spirit_hydra.animation.json` và logic Server của Boss Spirit Hydra 4 Đầu.
 * 20 ticks = 1.00 giây ở tốc độ 1.0x; tăng +15% tốc độ đánh mỗi tầng Tái Sinh Đầu Rồng (`regenStacks`).
 */
public final class HydraAttackTiming {
    private HydraAttackTiming() {}

    public record SkillTimeline(
            SkillState state,
            String animKey,
            int totalTicks,
            boolean allowSpeedup
    ) {
        public double animationLengthSeconds() {
            return totalTicks / 20.0;
        }
    }

    private static final Map<SkillState, SkillTimeline> TABLE = new EnumMap<>(SkillState.class);

    static {
        // III. 6 Đòn Đánh Thường Cận Chiến
        reg(new SkillTimeline(SkillState.TWIN_HEAD_BITE, "twin_head_bite", 19, true));
        reg(new SkillTimeline(SkillState.SWEEPING_FANG_WHIP_L, "sweeping_fang_whip_l", 20, true));
        reg(new SkillTimeline(SkillState.SWEEPING_FANG_WHIP_R, "sweeping_fang_whip_r", 20, true));
        reg(new SkillTimeline(SkillState.QUAD_SPEAR_THRUST, "quad_spear_thrust", 23, true));
        reg(new SkillTimeline(SkillState.COLOSSAL_TAIL_SWEEP, "colossal_tail_sweep", 22, true));
        reg(new SkillTimeline(SkillState.SPIKED_TAIL_SLAM, "spiked_tail_slam", 23, true));
        reg(new SkillTimeline(SkillState.SOUL_PINCER_CLAMP, "soul_pincer_clamp", 20, true));

        // IV. 8 Kỹ Năng Đặc Biệt
        reg(new SkillTimeline(SkillState.QUAD_SOUL_FLAME_ROAR, "quad_soul_flame_roar", 48, false));
        reg(new SkillTimeline(SkillState.ABYSSAL_SOUL_PRISON, "abyssal_soul_prison", 30, false));
        reg(new SkillTimeline(SkillState.SOULFIRE_METEOR_BARRAGE, "soulfire_meteor_barrage", 40, false));
        reg(new SkillTimeline(SkillState.CONVERGENCE_SOUL_BEAM, "convergence_soul_beam", 44, false));
        reg(new SkillTimeline(SkillState.QUAD_SLAM_SHOCKWAVE, "quad_slam_shockwave", 28, false));
        reg(new SkillTimeline(SkillState.SOUL_CHAIN_SNARE, "soul_chain_snare", 26, false));
        reg(new SkillTimeline(SkillState.MAELSTROM_NECK_SPIN, "maelstrom_neck_spin", 36, false));
        reg(new SkillTimeline(SkillState.HYDRA_REGENERATION, "hydra_regeneration", 40, false));

        // V. 3 Cơ Chế Đỡ Đòn & Phản Công
        reg(new SkillTimeline(SkillState.PHALANX_WALL, "phalanx_wall", 32, false));
        reg(new SkillTimeline(SkillState.FANG_CROSS_PARRY, "fang_cross_parry", 17, true));
        reg(new SkillTimeline(SkillState.TAIL_COUNTER_LASH, "tail_counter_lash", 16, true));

        reg(new SkillTimeline(SkillState.DEATH, "death", 56, false));
    }

    private static void reg(SkillTimeline tl) {
        TABLE.put(tl.state(), tl);
    }

    public static SkillTimeline forSkill(SkillState state) {
        return TABLE.get(state);
    }

    public static float getAnimSpeed(SkillState state, int regenStacks) {
        SkillTimeline tl = TABLE.get(state);
        if (tl == null || !tl.allowSpeedup()) {
            return 1.0f;
        }
        float bonus = (float) (Math.max(0, regenStacks) * SpiritHydraConfig.get().regenSpeedBonusPerStack);
        return Math.min(1.50f, 1.0f + bonus);
    }
}

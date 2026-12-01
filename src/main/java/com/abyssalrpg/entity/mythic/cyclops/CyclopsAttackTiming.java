package com.abyssalrpg.entity.mythic.cyclops;

import com.abyssalrpg.entity.mythic.CyclopsWardenBossEntity.SkillState;

import java.util.EnumMap;
import java.util.Map;

/**
 * Single Source of Truth đồng bộ 0.00-tick giữa `cyclops_warden.animation.json` và AI chiến đấu của Cyclops Warden.
 * Mọi đòn đều kết thúc bằng đúng 0.35s (7 ticks) hồi thế thẳng đứng về `idle`.
 */
public final class CyclopsAttackTiming {
    private CyclopsAttackTiming() {}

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
            HitWindow... hitWindows
    ) {}

    private static final Map<SkillState, SkillTimeline> TABLE = new EnumMap<>(SkillState.class);

    static {
        // Combo đánh thường 4 nhịp (0.35s cuối = 7t trả thẳng về `idle`)
        reg(new SkillTimeline(SkillState.MELEE_MACE_SWEEP, "melee_mace_sweep", 19, 6,
                new HitWindow(9, 12, 10)));
        reg(new SkillTimeline(SkillState.MELEE_LEFT_HOOK, "melee_left_hook", 18, 5,
                new HitWindow(8, 11, 9)));
        reg(new SkillTimeline(SkillState.MELEE_MACE_SLAM, "melee_mace_slam", 23, 8,
                new HitWindow(12, 15, 13)));
        reg(new SkillTimeline(SkillState.MELEE_CAGE_BASH, "melee_cage_bash", 20, 6,
                new HitWindow(8, 13, 9)));

        // 3 Kỹ năng đặc trưng (vòng phép 2D kiểu Fairy Tail cam đỏ)
        reg(new SkillTimeline(SkillState.SKILL_SEISMIC_MACE, "skill_seismic_mace", 29, 10,
                new HitWindow(15, 17, 15)));
        reg(new SkillTimeline(SkillState.SKILL_DARK_PRISON, "skill_dark_prison", 27, 9,
                new HitWindow(14, 16, 14)));
        reg(new SkillTimeline(SkillState.SKILL_GIANTS_RAMPAGE, "skill_giants_rampage", 30, 8,
                new HitWindow(14, 16, 14)));

        // Đỡ đòn Chùy Gai & Dậm Chân Phản Đòn Sau Lưng
        reg(new SkillTimeline(SkillState.GUARD_MACE_BLOCK, "guard_mace_block", 27, 5,
                new HitWindow(4, 20, 5)));
        reg(new SkillTimeline(SkillState.COUNTER_BACK_STOMP, "counter_back_stomp", 19, 4,
                new HitWindow(7, 11, 8)));
    }

    private static void reg(SkillTimeline tl) {
        TABLE.put(tl.state(), tl);
    }

    public static SkillTimeline forSkill(SkillState state) {
        return TABLE.get(state);
    }
}

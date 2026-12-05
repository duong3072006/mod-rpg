package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import net.minecraft.util.Mth;

/**
 * Trạng thái combo 5 nhịp (cửa sổ 28 ticks), Guard nội suy 3-4 ticks & Giáng Long Kích cho Hải Thần Đinh Ba.
 */
public final class AbyssalComboState {
    public static final long COMBO_WINDOW_TICKS = 48L; // 2.4s giữ trọn chuỗi Hit 1 -> Hit 5 với nhịp 0.8s/đòn

    public AbyssalLoadout loadout = AbyssalLoadout.NONE;
    public AbyssalStance stanceMode = AbyssalStance.STANDING;

    public float prevStance = 0.0F;
    public float stance = 0.0F;
    public float prevSprint = 0.0F;
    public float sprint = 0.0F;
    public long sprintGraceUntilTick = -1000L;
    public float prevGuard = 0.0F;
    public float guard = 0.0F;
    public float guardRecoil = 0.0F;
    public float prevAir = 0.0F;
    public float air = 0.0F;

    public boolean attacking = false;
    public AbyssalActionType action = AbyssalActionType.IDLE;
    public long startTick = -1000L;
    public float durationTicks = 7.0F;
    public float hitStopLeft = 0.0F;
    public float hitStopAcc = 0.0F;
    public boolean hasTransitionFrom = false;
    public long lastComboTick = -1000L;

    public boolean plunging = false;
    public int plungeTicks = 0;
    public boolean plungeLanded = false;

    public final FullBodyPose idlePose = new FullBodyPose();
    public final FullBodyPose blendFromPose = new FullBodyPose();
    public final AbyssalPoseFrame currentFrame = new AbyssalPoseFrame();
    public final FullBodyPose lastComputedPose = new FullBodyPose();
    public long lastSeenTick = 0L;

    public float getStance(float pt) { return Mth.clamp(Mth.lerp(pt, prevStance, stance), 0.0F, 1.0F); }
    public float getSprint(float pt) { return Mth.clamp(Mth.lerp(pt, prevSprint, sprint), 0.0F, 1.0F); }
    public float getGuard(float pt)  { return Mth.clamp(Mth.lerp(pt, prevGuard, guard), 0.0F, 1.0F); }
    public float getAir(float pt)    { return Mth.clamp(Mth.lerp(pt, prevAir, air), 0.0F, 1.0F); }

    public float getElapsed(long tick, float pt) {
        float raw = (tick - startTick) + pt;
        float frozen = hitStopAcc + (hitStopLeft > 0.0F ? Math.min(pt, hitStopLeft) : 0.0F);
        return Math.max(0.0F, raw - frozen);
    }

    public boolean isActive(long tick, float pt) {
        if (!attacking || action == AbyssalActionType.IDLE) {
            return false;
        }
        if (plunging && action == AbyssalActionType.AERIAL_RAIN_JUDGMENT) {
            return true;
        }
        float e = getElapsed(tick, pt);
        return e >= -0.25F && e < durationTicks;
    }

    public float getAlpha(long tick, float pt) {
        if (!attacking || action == AbyssalActionType.IDLE || durationTicks <= 0.1F) {
            return 0.0F;
        }
        return Mth.clamp(getElapsed(tick, pt) / durationTicks, 0.0F, 1.0F);
    }

    public void startAction(AbyssalActionType newAction, float ticks, long nowTick) {
        if (this.stance > 0.05F) {
            this.blendFromPose.copyFrom(this.lastComputedPose);
            this.hasTransitionFrom = true;
        } else {
            this.hasTransitionFrom = false;
        }
        this.attacking = (newAction != AbyssalActionType.IDLE);
        this.action = newAction;
        this.startTick = nowTick;
        this.durationTicks = Mth.clamp(ticks, 4.0F, 40.0F);
        this.hitStopLeft = 0.0F;
        this.hitStopAcc = 0.0F;
        this.lastSeenTick = nowTick;
        if (newAction != AbyssalActionType.AERIAL_RAIN_JUDGMENT) {
            this.plunging = false;
            this.plungeTicks = 0;
            this.plungeLanded = false;
        }
        if (newAction.moveType != null && !newAction.contextual && !newAction.weaponArt) {
            this.lastComboTick = nowTick;
        }
    }

    public void resetAll() {
        this.loadout = AbyssalLoadout.NONE;
        this.stanceMode = AbyssalStance.STANDING;
        this.prevStance = this.stance = 0.0F;
        this.prevSprint = this.sprint = 0.0F;
        this.sprintGraceUntilTick = -1000L;
        this.prevGuard = this.guard = 0.0F;
        this.guardRecoil = 0.0F;
        this.prevAir = this.air = 0.0F;
        this.attacking = false;
        this.action = AbyssalActionType.IDLE;
        this.hasTransitionFrom = false;
        this.plunging = false;
        this.plungeTicks = 0;
        this.plungeLanded = false;
        this.currentFrame.reset();
        this.lastComputedPose.reset();
    }
}

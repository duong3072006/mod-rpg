package com.abyssalrpg.client.anim.bluerose;

import net.minecraft.util.Mth;

/**
 * Hàm làm mượt chuyển động (`smoothStep` / `easeOutCubic`) cho **Blue Rose Sword**.
 */
public final class BlueRoseMotionEvaluator {
    private BlueRoseMotionEvaluator() {}

    public static float smoothStep(float t) {
        float u = Mth.clamp(t, 0.0f, 1.0f);
        return u * u * (3.0f - 2.0f * u);
    }

    public static float easeOutCubic(float t) {
        float u = 1.0f - Mth.clamp(t, 0.0f, 1.0f);
        return 1.0f - u * u * u;
    }

    public static BlueRosePoseFrame evaluateLocomotion(boolean airborne, boolean sneaking, float sprintBlend) {
        if (airborne) {
            return BlueRoseStance.airbornePose();
        }
        if (sneaking) {
            return BlueRoseStance.sneakPose();
        }
        return BlueRosePoseFrame.lerp(BlueRoseStance.idlePose(), BlueRoseStance.sprintPose(), smoothStep(sprintBlend));
    }
}

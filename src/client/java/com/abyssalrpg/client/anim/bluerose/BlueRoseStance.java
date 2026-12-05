package com.abyssalrpg.client.anim.bluerose;

/**
 * Các thế đứng tĩnh chuẩn Zero-Jitter cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**.
 */
public final class BlueRoseStance {
    private static final BlueRosePoseFrame IDLE = BlueRosePoseFrame.ofDegrees(
            -0.8f,
            +4.0f, -26.0f, 0.0f,
            0.0f, 0.0f,
            -72.0f, -14.0f, +18.0f, -12.0f,
            +16.0f, +10.0f, -18.0f, -22.0f,
            +15.0f, -10.0f, +2.0f,
            -16.0f, -14.0f, -2.0f,
            0.0f, 0.0f, 0.0f);

    private static final BlueRosePoseFrame SPRINT = BlueRosePoseFrame.ofDegrees(
            -0.6f,
            +14.0f, -12.0f, 0.0f,
            0.0f, 0.0f,
            +28.0f, +14.0f, +18.0f, -8.0f,
            -26.0f, +10.0f, -14.0f, -18.0f,
            +18.0f, 0.0f, +2.0f,
            -18.0f, 0.0f, -2.0f,
            0.0f, 0.0f, 0.0f);

    private static final BlueRosePoseFrame SNEAK = BlueRosePoseFrame.ofDegrees(
            -2.0f,
            +20.0f, -18.0f, 0.0f,
            0.0f, 0.0f,
            -64.0f, -12.0f, +16.0f, -18.0f,
            +14.0f, +12.0f, -18.0f, -26.0f,
            +22.0f, -8.0f, +3.0f,
            -20.0f, -10.0f, -3.0f,
            0.0f, 0.0f, 0.0f);

    private static final BlueRosePoseFrame AIRBORNE = BlueRosePoseFrame.ofDegrees(
            0.0f,
            +8.0f, -18.0f, 0.0f,
            0.0f, 0.0f,
            -84.0f, -10.0f, +20.0f, -16.0f,
            +18.0f, +14.0f, -22.0f, -24.0f,
            +20.0f, 0.0f, +3.0f,
            -16.0f, 0.0f, -3.0f,
            0.0f, 0.0f, 0.0f);

    private BlueRoseStance() {}

    public static BlueRosePoseFrame idlePose() {
        return IDLE;
    }

    public static BlueRosePoseFrame sprintPose() {
        return SPRINT;
    }

    public static BlueRosePoseFrame sneakPose() {
        return SNEAK;
    }

    public static BlueRosePoseFrame airbornePose() {
        return AIRBORNE;
    }
}

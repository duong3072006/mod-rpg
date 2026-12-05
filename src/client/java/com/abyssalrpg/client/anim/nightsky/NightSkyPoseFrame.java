package com.abyssalrpg.client.anim.nightsky;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import net.minecraft.util.Mth;

/**
 * Khung hình pose toàn thân cho **Night-Sky Blade (`abyssalrpg:night_sky_blade`)**:
 * - Tuân thủ Zero-Jitter Standard (`AGENTS.md`): `withBreathing` trả thẳng `this` (0% dao động hình sin).
 * - Khóa khuỷu tay 1 trục giải phẫu (`elbowY = 0, elbowZ = 0, elbowX <= 0`).
 * - Trong `writeToFullBodyPose`, giữ `headAddX = headAddY = headAddZ = 0` vì `head` là sibling của `body`
 *   trong Minecraft `HumanoidModel` -> đầu luôn nhìn thẳng `0°` không xoay lệch theo thân!
 */
public record NightSkyPoseFrame(
        float rootOffsetYBlocks,
        float torsoPitch, float torsoYaw, float torsoRoll,
        float headPitch, float headYaw, float headRoll,
        float rightArmX, float rightArmY, float rightArmZ,
        float rightElbowX,
        float leftArmX, float leftArmY, float leftArmZ,
        float leftElbowX,
        float rightLegX, float rightLegY, float rightLegZ,
        float leftLegX, float leftLegY, float leftLegZ,
        float deltaWeaponPitch, float deltaWeaponYaw, float deltaWeaponRoll
) {
    private static final float DEG2RAD = (float) (Math.PI / 180.0);

    public static NightSkyPoseFrame ofDegrees(
            float rootOffsetYPixels,
            float torsoPitchDeg, float torsoYawDeg, float torsoRollDeg,
            float headPitchDeg, float headYawDeg,
            float rightArmXDeg, float rightArmYDeg, float rightArmZDeg,
            float rightElbowXDeg,
            float leftArmXDeg, float leftArmYDeg, float leftArmZDeg,
            float leftElbowXDeg,
            float rightLegXDeg, float rightLegYDeg, float rightLegZDeg,
            float leftLegXDeg, float leftLegYDeg, float leftLegZDeg,
            float deltaWeaponPitchDeg, float deltaWeaponYawDeg, float deltaWeaponRollDeg
    ) {
        float autoHeadRollDeg = -0.6f * torsoRollDeg;
        return new NightSkyPoseFrame(
                rootOffsetYPixels / 16.0f,
                torsoPitchDeg * DEG2RAD, torsoYawDeg * DEG2RAD, torsoRollDeg * DEG2RAD,
                headPitchDeg * DEG2RAD, headYawDeg * DEG2RAD, autoHeadRollDeg * DEG2RAD,
                rightArmXDeg * DEG2RAD, rightArmYDeg * DEG2RAD, rightArmZDeg * DEG2RAD,
                Math.min(0.0f, rightElbowXDeg * DEG2RAD),
                leftArmXDeg * DEG2RAD, leftArmYDeg * DEG2RAD, leftArmZDeg * DEG2RAD,
                Math.min(0.0f, leftElbowXDeg * DEG2RAD),
                rightLegXDeg * DEG2RAD, rightLegYDeg * DEG2RAD, rightLegZDeg * DEG2RAD,
                leftLegXDeg * DEG2RAD, leftLegYDeg * DEG2RAD, leftLegZDeg * DEG2RAD,
                deltaWeaponPitchDeg * DEG2RAD, deltaWeaponYawDeg * DEG2RAD, deltaWeaponRollDeg * DEG2RAD
        );
    }

    public static NightSkyPoseFrame lerp(NightSkyPoseFrame a, NightSkyPoseFrame b, float t) {
        float u = Mth.clamp(t, 0.0f, 1.0f);
        return new NightSkyPoseFrame(
                Mth.lerp(u, a.rootOffsetYBlocks, b.rootOffsetYBlocks),
                Mth.lerp(u, a.torsoPitch, b.torsoPitch),
                Mth.lerp(u, a.torsoYaw, b.torsoYaw),
                Mth.lerp(u, a.torsoRoll, b.torsoRoll),
                Mth.lerp(u, a.headPitch, b.headPitch),
                Mth.lerp(u, a.headYaw, b.headYaw),
                Mth.lerp(u, a.headRoll, b.headRoll),
                Mth.lerp(u, a.rightArmX, b.rightArmX),
                Mth.lerp(u, a.rightArmY, b.rightArmY),
                Mth.lerp(u, a.rightArmZ, b.rightArmZ),
                Math.min(0.0f, Mth.lerp(u, a.rightElbowX, b.rightElbowX)),
                Mth.lerp(u, a.leftArmX, b.leftArmX),
                Mth.lerp(u, a.leftArmY, b.leftArmY),
                Mth.lerp(u, a.leftArmZ, b.leftArmZ),
                Math.min(0.0f, Mth.lerp(u, a.leftElbowX, b.leftElbowX)),
                Mth.lerp(u, a.rightLegX, b.rightLegX),
                Mth.lerp(u, a.rightLegY, b.rightLegY),
                Mth.lerp(u, a.rightLegZ, b.rightLegZ),
                Mth.lerp(u, a.leftLegX, b.leftLegX),
                Mth.lerp(u, a.leftLegY, b.leftLegY),
                Mth.lerp(u, a.leftLegZ, b.leftLegZ),
                Mth.lerp(u, a.deltaWeaponPitch, b.deltaWeaponPitch),
                Mth.lerp(u, a.deltaWeaponYaw, b.deltaWeaponYaw),
                Mth.lerp(u, a.deltaWeaponRoll, b.deltaWeaponRoll)
        );
    }

    /** Zero-Jitter Standard (`AGENTS.md`): KHÔNG cộng dao động thở hình sin vào tay cầm vũ khí khi đứng yên! */
    public NightSkyPoseFrame withBreathing(float phaseRad, float amplitude) {
        return this;
    }

    /**
     * Ghi khung hình sang `FullBodyPose` dùng chung cho `HumanoidModelMixin`, `PlayerRendererMixin` và `TogetsuBentArmRig`.
     */
    public void writeToFullBodyPose(FullBodyPose out, boolean attacking, float stanceWeight,
                                    float sprintBlend, float walkSpeed) {
        out.reset();
        float w = Mth.clamp(stanceWeight, 0.0F, 1.0F);
        out.isAttacking = attacking;
        out.overrideVanilla = (w >= 0.99F);

        out.rootTranslateY = this.rootOffsetYBlocks * w;

        out.bodyX = this.torsoPitch * w;
        out.bodyY = this.torsoYaw * w;
        out.bodyZ = this.torsoRoll * w;

        // Sibling Head 0° Rule: trong Minecraft `head` không phải con của `body` -> giữ cộng thêm = 0° để đầu luôn nhìn thẳng!
        out.headAddX = 0.0F;
        out.headAddY = 0.0F;
        out.headAddZ = 0.0F;

        out.rightArmX = this.rightArmX * w;
        out.rightArmY = this.rightArmY * w;
        out.rightArmZ = this.rightArmZ * w;

        out.leftArmX = this.leftArmX * w;
        out.leftArmY = this.leftArmY * w;
        out.leftArmZ = this.leftArmZ * w;

        // Khóa khuỷu 1 trục giải phẫu tuyệt đối (`elbowY = 0, elbowZ = 0, elbowX <= 0`)
        out.rightElbowX = Math.min(0.0F, this.rightElbowX);
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.leftElbowX = Math.min(0.0F, this.leftElbowX);
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;
        out.elbowWeight = w;

        out.armWeight = w;

        // Khi đứng yên hoặc đang tấn công: khóa thế tấn chân; khi chạy/đi bộ nhanh: hòa mượt bước chân vanilla!
        float moveWeight = Math.max(sprintBlend, Mth.clamp(walkSpeed * 1.4F, 0.0F, 1.0F));
        float legW = attacking
                ? w * Mth.lerp(sprintBlend, 0.92F, 0.30F)
                : (moveWeight < 0.25F ? w * (1.0F - (moveWeight / 0.25F)) : 0.0F);
        out.legWeight = Mth.clamp(legW, 0.0F, 1.0F);
        out.rightLegX = this.rightLegX;
        out.rightLegY = this.rightLegY;
        out.rightLegZ = this.rightLegZ;
        out.leftLegX = this.leftLegX;
        out.leftLegY = this.leftLegY;
        out.leftLegZ = this.leftLegZ;
    }
}

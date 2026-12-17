package com.abyssalrpg.client.anim.nightsky;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.jetbrains.annotations.Nullable;

/**
 * Hệ thống Rig Animation Toàn Thân 2 Khớp chuẩn **Kirito 60+ FPS** (`SmoothAnimMath` easing curves + cross-fade):
 * - **Pose Đứng Song Kiếm (`Dual-Wield Idle`):** Thân khóa thẳng `body.xRot = 0`, `body.yRot = 0`,
 *   hai tay buông tự nhiên mở nhẹ ra ngoài (`rightArm: xRot=+0.06F, zRot=+0.26F`; `leftArm: xRot=+0.06F, zRot=-0.26F`),
 *   cả 2 thanh kiếm xoay theo **chữ V ngược (`/ \`)** chĩa mũi hướng xuống đất & chếch nhẹ ra ngoài `~28°–30°`, thoáng 100% mặt & ngực,
 *   kèm nhịp thở rất nhẹ theo `ageInTicks` liên tục!
 * - **Pose Chạy (`Dual-Wield Sprint`):** Nghiêng thân nhẹ `body.xRot = +0.28F` (bù đồng bộ đầu/tay/chân),
 *   hai tay kéo thấp hai thanh kiếm ép dọc ra sau hai bên hông theo hình chữ V ngược xé gió!
 * - **Pose Đỡ (`Cross-Blade Guard`):** Đưa 2 kiếm bắt chéo chữ X trước ngực
 *   (`rightArm: xRot=-0.95F, yRot=-0.45F`; `leftArm: xRot=-0.95F, yRot=+0.45F`).
 * - **Đầy đủ 10-Hit Dual-Blades Combo (`DUAL_1`..`DUAL_10`), Solo Skills (`Vorpal Strike` / `Night Sky Expansion` / `Sonic Leap` / `Blue Rose Bloom`),
 *   & Dual Skills (`Double Circular` / `Starburst Stream` 16-Hit / 28t)!**
 */
public final class NightSkyExcaliburRig {
    private static final float D = Mth.DEG_TO_RAD;

    private record KeyPose(
            float rootY,
            float bodyX, float bodyY, float bodyZ,
            float headX, float headY,
            float rLegX, float rLegY, float rLegZ, float rKneeX, float rLegPosY, float rLegPosZ,
            float lLegX, float lLegY, float lLegZ, float lKneeX, float lLegPosY, float lLegPosZ,
            float rArmX, float rArmY, float rArmZ, float rElbX, float rElbZ, float rPosX, float rPosY, float rPosZ,
            float lArmX, float lArmY, float lArmZ, float lElbX, float lElbZ, float lPosX, float lPosY, float lPosZ,
            float rBladeP, float rBladeR, float rBladeY, float rBladeOffX, float rBladeOffY, float rBladeOffZ,
            float lBladeP, float lBladeR, float lBladeY, float lBladeOffX, float lBladeOffY, float lBladeOffZ
    ) {
        KeyPose(float rootY,
                float bodyX, float bodyY, float bodyZ,
                float headX, float headY,
                float rLegX, float rLegY, float rLegZ, float rKneeX, float rLegPosY, float rLegPosZ,
                float lLegX, float lLegY, float lLegZ, float lKneeX, float lLegPosY, float lLegPosZ,
                float rArmX, float rArmY, float rArmZ, float rElbX, float rElbZ, float rPosX, float rPosY, float rPosZ,
                float lArmX, float lArmY, float lArmZ, float lElbX, float lElbZ, float lPosX, float lPosY, float lPosZ,
                float rBladeP, float rBladeR, float rBladeY, float rBladeOffY) {
            this(rootY, bodyX, bodyY, bodyZ, headX, headY,
                    rLegX, rLegY, rLegZ, rKneeX, rLegPosY, rLegPosZ,
                    lLegX, lLegY, lLegZ, lKneeX, lLegPosY, lLegPosZ,
                    rArmX, rArmY, rArmZ, rElbX, rElbZ, rPosX, rPosY, rPosZ,
                    lArmX, lArmY, lArmZ, lElbX, lElbZ, lPosX, lPosY, lPosZ,
                    rBladeP, rBladeR, rBladeY, 0.0F, rBladeOffY, 0.0F,
                    0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        }

        KeyPose(float rootY,
                float bodyX, float bodyY, float bodyZ,
                float headX, float headY,
                float rLegX, float rLegY, float rLegZ, float rKneeX, float rLegPosY, float rLegPosZ,
                float lLegX, float lLegY, float lLegZ, float lKneeX, float lLegPosY, float lLegPosZ,
                float rArmX, float rArmY, float rArmZ, float rElbX, float rElbZ, float rPosX, float rPosY, float rPosZ,
                float lArmX, float lArmY, float lArmZ, float lElbX, float lElbZ, float lPosX, float lPosY, float lPosZ,
                float rBladeP, float rBladeR, float rBladeY, float rBladeOffY,
                float lBladeP, float lBladeR, float lBladeY, float lBladeOffY) {
            this(rootY, bodyX, bodyY, bodyZ, headX, headY,
                    rLegX, rLegY, rLegZ, rKneeX, rLegPosY, rLegPosZ,
                    lLegX, lLegY, lLegZ, lKneeX, lLegPosY, lLegPosZ,
                    rArmX, rArmY, rArmZ, rElbX, rElbZ, rPosX, rPosY, rPosZ,
                    lArmX, lArmY, lArmZ, lElbX, lElbZ, lPosX, lPosY, lPosZ,
                    rBladeP, rBladeR, rBladeY, 0.0F, rBladeOffY, 0.0F,
                    lBladeP, lBladeR, lBladeY, 0.0F, lBladeOffY, 0.0F);
        }
    }

    // Aerodynamic Dual-Blade Sprint trailing blade wrist angles (smooth 6-tick sweep from idle, zero gimbal flip)
    private static final float KIRITO_SPRINT_BLADE_R_P = -62.0F;
    private static final float KIRITO_SPRINT_BLADE_L_P = -66.0F;
    private static final float KIRITO_SPRINT_BLADE_R = -18.0F; // Right outward (-), Left outward (+)

    // =========================================================================
    // A. IDLE, GUARD, SHEATHE & SOLO 1H POSES
    // =========================================================================

    private static final KeyPose KP_SHEATHED_IDLE = new KeyPose(
            0.0000F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            +0.04F, 0.0F, +0.12F, -8.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            +0.04F, 0.0F, -0.12F, -8.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            0.0F, 0.0F, 0.0F, 0.0F);

    /**
     * 1H Idle (Đơn Kiếm — Single-Wield Combat Guard):
     * - Dáng đứng chiến đấu 3/4 vững chắc: `rootY = -1.0px (-0.0625F)`, `torsoYaw = -16°`, `torsoPitch = +5°`,
     *   đầu giữ thẳng hướng mục tiêu (`headPitch = 0°`, counter-rotated `+16°` so với thân), chân bước rộng vững (`rLegX=-13°, lLegX=+15°, ±8°`).
     * - Tay phải hạ gọn ở tầm eo/ngực dưới bên ngoài hông phải (`rArmX=-32°, rArmY=-16°, rArmZ=+14°, rElbX=-24°`, khóa khuỷu 1 trục),
     *   lưỡi kiếm chĩa chếch tiến lên phía trước (`P=-32°, Y=-8°, R=+12°`), chuôi kiếm thoáng sạch 0% xuyên ngực.
     * - Tay trái thả lỏng cân bằng tự nhiên sau hông (`lArmX=+16°, lArmY=+8°, lArmZ=-14°, lElbX=-18°`).
     */
    private static final KeyPose KP_1H_IDLE = new KeyPose(
            -0.0625F, +5.0F * D, -16.0F * D, 0.0F, 0.0F, 0.0F,
            -13.0F * D, 0.0F, +8.0F * D, 0.0F, 0.00F, 0.00F,
            +15.0F * D, 0.0F, -8.0F * D, 0.0F, 0.00F, 0.00F,
            -32.0F * D, -16.0F * D, +14.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            +16.0F * D, +8.0F * D, -14.0F * D, -18.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            -16.0F, -40.0F, -6.0F, -0.020F);

    /**
     * Full-Body Asymmetric Dual-Blade Guard Stance (Better Combat / Epic Fight / Kirito + Sunraku kinematics):
     * - Torso & Stance: `body.yaw = -16°` (athletic side-angled stance), `body.pitch = +6°` (combat lean),
     *   head counter-rotated `+16°` automatically in `HumanoidModelMixin` to stay locked straight ahead.
     * - Right Arm (`night_sky_blade` — Lead High Guard): `pitch = -42°`, `yaw = -18°`, `roll = +14°`,
     *   wrist `MatrixStack` tilt `+12°` pitch, `-8°` yaw so the dark blade angles diagonally forward-upward.
     * - Left Arm (`blue_rose_sword` — Low Flank Counter Guard): `pitch = -20°`, `yaw = +24°`, `roll = -28°`,
     *   wrist outward cant `-15°` roll so the ice-blue blade sweeps outward at a lower counterweight angle.
     */
    private static final KeyPose KP_DUAL_IDLE = new KeyPose(
            -0.0625F, +6.0F * D, -16.0F * D, 0.0F, 0.0F, 0.0F,
            -14.0F * D, +6.0F * D, +8.0F * D, +10.0F * D, 0.00F, 0.00F,
            +16.0F * D, -8.0F * D, -8.0F * D, +6.0F * D, 0.00F, 0.00F,
            -42.0F * D, -18.0F * D, +14.0F * D, -20.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            -20.0F * D, +24.0F * D, -28.0F * D, -18.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            -18.0F, -24.0F, -8.0F, -0.020F,
            -34.0F, +56.0F, +10.0F, -0.020F);

    // Reinforced Blade Guard (1H — Kirito vs Gabriel):
    // Khóa thẳng body.yRot = 0.0F; dựng chéo kiếm ~50° trước ngực (rArmX=-0.95F, rArmY=-0.35F),
    // tay trái áp sát sau sống kiếm trợ lực (lArmX=-0.92F, lArmY=+0.48F), chân trái bước lên (-0.25F), chân phải lùi ghì lực (+0.32F)!
    private static final KeyPose KP_1H_FRONT_GUARD = new KeyPose(
            -0.0550F, +0.10F, 0.0F, 0.0F, 0.0F, 0.0F,
            +0.32F, +4.0F * D, +3.0F * D, +8.0F * D, 0.00F, +0.35F,
            -0.26F, -4.0F * D, -3.0F * D, +18.0F * D, 0.00F, -0.35F,
            -0.95F, -0.35F, +0.08F, -0.38F, 0.0F, +0.08F, +0.18F, -0.95F,
            -0.92F, +0.48F, -0.08F, -0.42F, 0.0F, -0.22F, +0.18F, -1.05F,
            -12.0F, +46.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_OVERHEAD_GUARD = new KeyPose(
            -0.0500F, -4.0F * D, -12.0F * D, 0.0F, 0.0F, 0.0F,
            +0.32F, -6.0F * D, +2.0F * D, 0.0F, 0.00F, +0.25F,
            -0.26F, -8.0F * D, -2.0F * D, +16.0F * D, 0.00F, -0.25F,
            -146.0F * D, -0.20F, +0.22F, -0.45F, 0.0F, 0.00F, -1.40F, -1.40F,
            -0.28F, +0.24F, -0.34F, -0.48F, 0.0F, 0.00F, 0.00F, -0.20F,
            -60.0F, +52.0F, 0.0F, -0.020F);

    /**
     * Forward-Projected Dual-Wield Cross-Guard Stance (Zero Hilt/Wrist/Torso Clipping):
     * - Grounded defensive brace: `body.pitch = +8°`, knees bent into athletic counter-balance (`rLeg +20°, lLeg -18°`).
     * - Right Arm (`night_sky_blade`): `pitch = -58°`, `yaw = -24°`, `roll = -12°`, pushed forward & slightly wider (`x=-0.55px, z=-1.80px`).
     * - Left Arm (`blue_rose_sword`): `pitch = -54°`, `yaw = +24°`, `roll = +12°`, offset `1.5px` further forward (`x=+0.55px, z=-3.30px`)
     *   so the two crossed blades form a clean X-guard `0.38–0.45` blocks ahead of the chest with zero z-fighting or wrist/torso clipping!
     */
    private static final KeyPose KP_DUAL_FRONT_GUARD = new KeyPose(
            -0.0750F, +8.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +20.0F * D, -6.0F * D, +4.0F * D, +18.0F * D, 0.00F, +0.40F,
            -18.0F * D, +6.0F * D, -4.0F * D, +24.0F * D, 0.00F, -0.40F,
            -58.0F * D, -24.0F * D, -12.0F * D, -10.0F * D, 0.0F, -1.10F, +0.40F, -0.30F,
            -54.0F * D, +24.0F * D, +12.0F * D, -10.0F * D, 0.0F, +1.10F, +0.40F, -1.80F,
            -8.0F, +34.0F, 0.0F, -0.050F, 0.0F, -0.020F,
            -8.0F, -34.0F, 0.0F, +0.050F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_OVERHEAD_GUARD = new KeyPose(
            -0.0500F, -4.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +0.32F, -6.0F * D, +2.0F * D, 0.0F, 0.00F, +0.25F,
            -0.26F, +6.0F * D, -2.0F * D, +16.0F * D, 0.00F, -0.25F,
            -146.0F * D, -0.22F, +0.24F, -0.42F, 0.0F, 0.00F, -1.30F, -1.40F,
            -146.0F * D, +0.22F, -0.24F, -0.42F, 0.0F, 0.00F, -1.30F, -1.40F,
            -56.0F, +46.0F, 0.0F, -0.020F,
            -56.0F, -46.0F, 0.0F, -0.020F);

    // 1H Combo & Skills
    private static final KeyPose KP_1H_H1_WIND = new KeyPose(
            -0.0500F, +0.08F, +0.26F, 0.0F, 0.0F, 0.0F,
            +15.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.40F, +1.20F,
            -16.0F * D, -10.0F * D, -2.0F * D, +16.0F * D, -0.57F, -1.20F,
            -118.0F * D, +26.0F * D, +28.0F * D, -24.0F * D, 0.0F, +0.10F, 0.00F, -0.80F,
            -18.0F * D, +14.0F * D, -22.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, -0.40F,
            -44.0F, -28.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H1_MID = new KeyPose(
            -0.0625F, +0.13F, 0.0F, 0.0F, 0.0F, 0.0F,
            +15.0F * D, +16.0F * D, +2.0F * D, 0.0F, -0.42F, +1.20F,
            -18.0F * D, -10.0F * D, -2.0F * D, +18.0F * D, -0.55F, -1.20F,
            -84.0F * D, -12.0F * D, +12.0F * D, -16.0F * D, 0.0F, +0.25F, +0.10F, -1.00F,
            +18.0F * D, +14.0F * D, -26.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.50F,
            -84.0F, +12.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H1_END = new KeyPose(
            -0.0500F, +0.15F, -0.32F, 0.0F, 0.0F, 0.0F,
            +15.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.40F, +1.20F,
            -16.0F * D, -10.0F * D, -2.0F * D, +16.0F * D, -0.57F, -1.20F,
            -34.0F * D, -28.0F * D, +4.0F * D, -18.0F * D, 0.0F, +0.40F, +0.20F, -1.00F,
            +32.0F * D, +18.0F * D, -28.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.80F,
            -68.0F, +26.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H2_DIP = new KeyPose(
            -0.0750F, +0.18F, -0.34F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.45F, +1.20F,
            -18.0F * D, -10.0F * D, -2.0F * D, +18.0F * D, -0.60F, -1.20F,
            -38.0F * D, -32.0F * D, +4.0F * D, -26.0F * D, 0.0F, +0.40F, +0.50F, -0.90F,
            +28.0F * D, +16.0F * D, -26.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, +0.60F,
            -80.0F, +34.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H2_END = new KeyPose(
            -0.0500F, +0.08F, +0.34F, 0.0F, 0.0F, 0.0F,
            -24.0F * D, +12.0F * D, +2.0F * D, +24.0F * D, -0.68F, -1.50F,
            +16.0F * D, -10.0F * D, -2.0F * D, 0.0F, -0.40F, +1.20F,
            -126.0F * D, +28.0F * D, +24.0F * D, -16.0F * D, 0.0F, +0.15F, -0.30F, -0.90F,
            +24.0F * D, +14.0F * D, -28.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.70F,
            -40.0F, -30.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H3_COIL = new KeyPose(
            -0.0938F, +0.14F, +0.30F, 0.0F, 0.0F, 0.0F,
            +22.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.95F, +1.80F,
            -24.0F * D, -12.0F * D, -2.0F * D, +24.0F * D, -1.15F, -1.80F,
            +24.0F * D, -4.0F * D, +18.0F * D, -88.0F * D, 0.0F, 0.00F, +0.40F, +1.00F,
            -28.0F * D, +12.0F * D, -20.0F * D, -34.0F * D, 0.0F, 0.00F, 0.00F, -0.40F,
            -72.0F, -6.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_H3_LUNGE_WIDE = new KeyPose(
            -0.0950F, +0.16F, -0.26F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +14.0F * D, +6.0F * D, +6.0F * D, -0.70F, +1.80F,
            -30.0F * D, -10.0F * D, -8.0F * D, +32.0F * D, -0.80F, -1.80F,
            -22.0F * D, -18.0F * D, +78.0F * D, -4.0F * D, 0.0F, +0.30F, +0.10F, -1.00F,
            +34.0F * D, +18.0F * D, -30.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.85F,
            -88.0F, -10.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_H3_THRUST = new KeyPose(
            -0.0750F, +0.18F, -0.24F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +14.0F * D, +2.0F * D, 0.0F, -0.75F, +2.00F,
            -26.0F * D, -8.0F * D, -2.0F * D, +26.0F * D, -0.90F, -2.00F,
            -86.0F * D, +4.0F * D, +10.0F * D, -6.0F * D, 0.0F, +0.20F, +0.20F, -2.00F,
            +36.0F * D, +18.0F * D, -30.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.90F,
            -86.0F, -6.0F, 0.0F, +0.020F);

    private static final KeyPose KP_1H_H4_PREP = new KeyPose(
            -0.1500F, +0.16F, +0.22F, 0.0F, 0.0F, 0.0F,
            -28.0F * D, +10.0F * D, +4.0F * D, +42.0F * D, -0.90F, -1.00F,
            +24.0F * D, -8.0F * D, -4.0F * D, +36.0F * D, -0.90F, +1.00F,
            -46.0F * D, -18.0F * D, +12.0F * D, -28.0F * D, 0.0F, +0.10F, +0.30F, -0.40F,
            +22.0F * D, +14.0F * D, -26.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.50F,
            -86.0F, +18.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_H4_LEAP = new KeyPose(
            +0.3200F, -0.06F, 0.0F, 0.0F, 0.0F, 0.0F,
            -54.0F * D, +6.0F * D, +2.0F * D, +78.0F * D, 0.00F, -0.40F,
            +22.0F * D, -6.0F * D, -2.0F * D, +36.0F * D, 0.00F, +0.40F,
            -156.0F * D, +10.0F * D, +14.0F * D, -10.0F * D, 0.0F, 0.00F, -1.00F, -0.40F,
            +18.0F * D, +16.0F * D, -32.0F * D, -28.0F * D, 0.0F, 0.00F, 0.00F, +0.40F,
            -46.0F, -10.0F, 0.0F, 0.000F);

    private static final KeyPose KP_1H_H4_SLAM = new KeyPose(
            -0.1800F, +0.18F, -0.22F, 0.0F, 0.0F, 0.0F,
            -46.0F * D, +10.0F * D, +2.0F * D, +68.0F * D, -1.20F, -1.50F,
            +28.0F * D, -8.0F * D, -2.0F * D, +42.0F * D, -1.20F, +1.50F,
            -32.0F * D, -14.0F * D, +10.0F * D, -16.0F * D, 0.0F, +0.30F, +0.30F, -1.20F,
            +36.0F * D, +18.0F * D, -30.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, +0.85F,
            -62.0F, +12.0F, 0.0F, -0.020F);

    // Night Sky Solo Hit 2 (Horizontal — xoay hông chém ngang ngực trái -> phải)
    private static final KeyPose KP_1H_NS_H2_WIND = new KeyPose(
            -0.0680F, +0.12F, -0.34F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +14.0F * D, +2.0F * D, 0.0F, -0.42F, +1.15F,
            -18.0F * D, -10.0F * D, -2.0F * D, +18.0F * D, -0.55F, -1.15F,
            -84.0F * D, -38.0F * D, +4.0F * D, -18.0F * D, 0.0F, +0.35F, +0.10F, -0.95F,
            +26.0F * D, +14.0F * D, -26.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.60F,
            -82.0F, +76.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_NS_H2_END = new KeyPose(
            -0.0720F, +0.14F, +0.38F, 0.0F, 0.0F, 0.0F,
            -22.0F * D, +10.0F * D, +2.0F * D, +22.0F * D, -0.60F, -1.35F,
            +18.0F * D, -10.0F * D, -2.0F * D, 0.0F, -0.42F, +1.15F,
            -84.0F * D, +40.0F * D, +24.0F * D, -14.0F * D, 0.0F, +0.15F, +0.05F, -0.95F,
            +30.0F * D, +16.0F * D, -28.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.75F,
            -82.0F, -76.0F, 0.0F, -0.020F);

    // Night Sky Solo Hit 3 (Vertical Arc — bổ thẳng đứng từ trên đỉnh đầu xuống dưới)
    private static final KeyPose KP_1H_NS_H3_OVER = new KeyPose(
            +0.0200F, -0.06F, +0.20F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +8.0F * D, +2.0F * D, 0.0F, 0.00F, +0.70F,
            -18.0F * D, -8.0F * D, -2.0F * D, +20.0F * D, 0.00F, -0.70F,
            -166.0F * D, +4.0F * D, +8.0F * D, -16.0F * D, 0.0F, +0.08F, -0.90F, -0.40F,
            -28.0F * D, +16.0F * D, -24.0F * D, -30.0F * D, 0.0F, 0.00F, 0.00F, -0.25F,
            -42.0F, 0.0F, 0.0F, 0.000F);

    private static final KeyPose KP_1H_NS_H3_DOWN = new KeyPose(
            -0.1200F, +0.18F, -0.20F, 0.0F, 0.0F, 0.0F,
            -32.0F * D, +8.0F * D, +2.0F * D, +42.0F * D, -0.90F, -1.25F,
            +24.0F * D, -8.0F * D, -2.0F * D, +24.0F * D, -0.80F, +1.25F,
            -28.0F * D, -6.0F * D, +6.0F * D, -14.0F * D, 0.0F, +0.20F, +0.35F, -1.15F,
            +34.0F * D, +16.0F * D, -28.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.85F,
            -78.0F, +2.0F, 0.0F, -0.020F);

    // Blue Rose Solo Hit 2 (Reverse Backhand — lật cổ tay vung ngược sống kiếm ngang trái -> phải)
    private static final KeyPose KP_1H_BR_H2_WIND = new KeyPose(
            -0.0640F, +0.10F, -0.32F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +12.0F * D, +2.0F * D, 0.0F, -0.40F, +1.10F,
            -18.0F * D, -10.0F * D, -2.0F * D, +18.0F * D, -0.52F, -1.10F,
            -76.0F * D, -42.0F * D, +4.0F * D, -24.0F * D, 0.0F, +0.38F, +0.18F, -0.90F,
            +22.0F * D, +14.0F * D, -26.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.55F,
            -84.0F, +72.0F, +160.0F, -0.020F);

    private static final KeyPose KP_1H_BR_H2_END = new KeyPose(
            -0.0680F, +0.13F, +0.36F, 0.0F, 0.0F, 0.0F,
            -20.0F * D, +10.0F * D, +2.0F * D, +20.0F * D, -0.58F, -1.25F,
            +18.0F * D, -10.0F * D, -2.0F * D, 0.0F, -0.40F, +1.10F,
            -78.0F * D, +42.0F * D, +26.0F * D, -12.0F * D, 0.0F, +0.12F, +0.06F, -0.88F,
            +28.0F * D, +16.0F * D, -28.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.72F,
            -82.0F, -72.0F, +160.0F, -0.020F);

    // Blue Rose Solo Hit 4 (Whirl Slash — xoay nửa vòng thân quét ngang băng diện rộng)
    private static final KeyPose KP_1H_BR_H4_WHIRL = new KeyPose(
            -0.0800F, +0.14F, +0.28F, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +12.0F * D, +4.0F * D, 0.0F, -0.48F, +1.15F,
            -18.0F * D, -12.0F * D, -4.0F * D, +18.0F * D, -0.48F, -1.15F,
            -80.0F * D, +36.0F * D, +40.0F * D, -10.0F * D, 0.0F, +0.20F, 0.00F, -0.70F,
            +26.0F * D, +14.0F * D, -32.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.60F,
            -84.0F, -74.0F, 0.0F, -0.020F);

    // Blue Rose Solo Hit 5 (Glacial Pierce — xoay mũi kiếm đâm xoáy thẳng tới)
    private static final KeyPose KP_1H_BR_H5_SPIRAL = new KeyPose(
            -0.0780F, +0.18F, -0.26F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +14.0F * D, +2.0F * D, 0.0F, -0.75F, +2.00F,
            -26.0F * D, -8.0F * D, -2.0F * D, +26.0F * D, -0.90F, -2.00F,
            -88.0F * D, +4.0F * D, +10.0F * D, -6.0F * D, 0.0F, +0.20F, +0.20F, -2.10F,
            +36.0F * D, +18.0F * D, -30.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.90F,
            -86.0F, -6.0F, +180.0F, +0.025F);

    // Solo R-Skill Two-Handed Ground Plant (Night Sky Expansion / Blue Rose Bloom — cả 2 kiếm trong 16 ticks đầu):
    // Hai tay cùng nắm chặt chuôi kiếm cắm thẳng đứng xuống tâm vòng ấn ngay trước mặt:
    // body.xRot = +0.16F, body.yRot = 0.0F, rightArm.xRot = -0.88F, rightArm.yRot = -0.22F,
    // leftArm.xRot = -0.88F, leftArm.yRot = +0.22F; mũi kiếm xoay chĩa thẳng đứng cắm ngập nhẹ vào tâm ấn ký!
    private static final KeyPose KP_1H_PLUNGE_PLANT = new KeyPose(
            -0.0700F, +0.16F, 0.0F, 0.0F, 0.0F, 0.0F,
            -20.0F * D, +6.0F * D, +3.0F * D, +24.0F * D, -0.40F, -0.60F,
            +16.0F * D, -6.0F * D, -3.0F * D, +20.0F * D, -0.40F, +0.60F,
            -0.88F, -0.22F, +0.02F, -0.08F, 0.0F, +1.10F, +0.35F, -1.10F,
            -0.88F, +0.22F, -0.02F, -0.08F, 0.0F, -1.10F, +0.35F, -1.10F,
            -145.0F, +1.0F, 0.0F, -0.11F, -0.14F, 0.0F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

    private static final KeyPose KP_1H_PARRY_BEAT1 = new KeyPose(
            -0.0500F, +0.10F, +0.30F, 0.0F, 0.0F, 0.0F,
            +14.0F * D, +20.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -16.0F * D, +18.0F * D, -2.0F * D, +16.0F * D, 0.00F, 0.00F,
            -80.0F * D, +26.0F * D, +24.0F * D, -18.0F * D, 0.0F, +0.20F, +0.20F, -1.00F,
            +18.0F * D, +14.0F * D, -24.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, +0.40F,
            -56.0F, -34.0F, 0.0F, -0.040F);

    private static final KeyPose KP_1H_PARRY_BEAT2 = new KeyPose(
            -0.0625F, +0.16F, -0.34F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, -18.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -18.0F * D, -22.0F * D, -2.0F * D, +18.0F * D, 0.00F, 0.00F,
            -78.0F * D, -34.0F * D, +6.0F * D, -16.0F * D, 0.0F, +0.35F, +0.20F, -1.00F,
            +32.0F * D, +18.0F * D, -28.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.80F,
            -76.0F, +46.0F, 0.0F, -0.020F);

    private static final KeyPose KP_SHEATHE_P1 = new KeyPose(
            -0.0375F, +4.0F * D, -12.0F * D, 0.0F, 0.0F, 0.0F,
            +12.0F * D, -6.0F * D, +1.5F * D, 0.0F, 0.00F, 0.00F,
            -12.0F * D, -10.0F * D, -1.5F * D, +12.0F * D, 0.00F, 0.00F,
            -142.0F * D, +16.0F * D, +18.0F * D, -48.0F * D, 0.0F, 0.00F, -0.40F, +0.40F,
            -18.0F * D, +8.0F * D, -16.0F * D, -20.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            -128.0F, -12.0F, 0.0F, -0.020F);

    private static final KeyPose KP_SHEATHE_P2 = new KeyPose(
            -0.03125F, +3.0F * D, -10.0F * D, 0.0F, 0.0F, 0.0F,
            +11.0F * D, -6.0F * D, +1.5F * D, 0.0F, 0.00F, 0.00F,
            -11.0F * D, -8.0F * D, -1.5F * D, +11.0F * D, 0.00F, 0.00F,
            -164.0F * D, +10.0F * D, +10.0F * D, -68.0F * D, 0.0F, 0.00F, -0.60F, +0.80F,
            -14.0F * D, +6.0F * D, -14.0F * D, -16.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            0.0F, 0.0F, 0.0F, 0.0F);

    // =========================================================================
    // B. 5-HIT KEYFRAMED DUAL-BLADES COMBO & DUAL SKILLS POSES
    // =========================================================================

    // Combo 1 (Right Diagonal Cleave): Night-Sky winds up above right shoulder (-85°) -> snaps diagonally down-left (+35°) with torso twisting left (+22°)
    private static final KeyPose KP_DUAL_H1_WIND = new KeyPose(
            -0.0650F, +4.0F * D, -24.0F * D, 0.0F, 0.0F, 0.0F,
            -16.0F * D, +14.0F * D, +6.0F * D, +12.0F * D, -0.35F, -0.80F,
            +18.0F * D, -12.0F * D, -6.0F * D, +8.0F * D, -0.35F, +0.80F,
            -85.0F * D, +28.0F * D, +30.0F * D, -24.0F * D, 0.0F, +0.10F, -0.25F, -0.55F,
            -12.0F * D, +22.0F * D, -30.0F * D, -20.0F * D, 0.0F, -0.05F, +0.10F, +0.35F,
            -32.0F, -28.0F, -10.0F, -0.020F,
            -12.0F, -18.0F, +8.0F, -0.020F);

    private static final KeyPose KP_DUAL_H1_MID = new KeyPose(
            -0.0800F, +12.0F * D, +2.0F * D, 0.0F, 0.0F, 0.0F,
            -18.0F * D, +10.0F * D, +5.0F * D, +16.0F * D, -0.45F, -1.00F,
            +18.0F * D, -10.0F * D, -5.0F * D, +10.0F * D, -0.40F, +1.00F,
            -26.0F * D, -10.0F * D, +16.0F * D, -14.0F * D, 0.0F, +0.25F, +0.10F, -1.05F,
            +18.0F * D, +18.0F * D, -32.0F * D, -18.0F * D, 0.0F, -0.05F, +0.10F, +0.55F,
            -56.0F, +14.0F, -4.0F, -0.020F,
            -24.0F, -20.0F, +8.0F, -0.020F);

    private static final KeyPose KP_DUAL_H1_END = new KeyPose(
            -0.0700F, +14.0F * D, +22.0F * D, 0.0F, 0.0F, 0.0F,
            -16.0F * D, +8.0F * D, +5.0F * D, +14.0F * D, -0.40F, -0.90F,
            +20.0F * D, -12.0F * D, -5.0F * D, +10.0F * D, -0.40F, +0.90F,
            +35.0F * D, -34.0F * D, +8.0F * D, -16.0F * D, 0.0F, +0.35F, +0.25F, -0.95F,
            +24.0F * D, +16.0F * D, -30.0F * D, -22.0F * D, 0.0F, -0.05F, +0.10F, +0.50F,
            -68.0F, +30.0F, +6.0F, -0.020F,
            -28.0F, -22.0F, +10.0F, -0.020F);

    // Combo 2 (Left Rising Cross-Slash): Blue Rose sweeps from low-left hip (+48°) diagonally up to upper-right (-62°) as right hand flows into rear guard
    private static final KeyPose KP_DUAL_H2_WIND = new KeyPose(
            -0.0850F, +14.0F * D, +22.0F * D, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +12.0F * D, +5.0F * D, +8.0F * D, -0.45F, +1.00F,
            -18.0F * D, -12.0F * D, -5.0F * D, +18.0F * D, -0.50F, -1.00F,
            +26.0F * D, -16.0F * D, +24.0F * D, -22.0F * D, 0.0F, +0.05F, +0.12F, +0.45F,
            +48.0F * D, -24.0F * D, -26.0F * D, -24.0F * D, 0.0F, -0.15F, +0.35F, -0.35F,
            -56.0F, -16.0F, -6.0F, -0.020F,
            -68.0F, +34.0F, +10.0F, -0.020F);

    private static final KeyPose KP_DUAL_H2_MID = new KeyPose(
            -0.0680F, +8.0F * D, -2.0F * D, 0.0F, 0.0F, 0.0F,
            -16.0F * D, +10.0F * D, +5.0F * D, +14.0F * D, -0.40F, -0.95F,
            +16.0F * D, -10.0F * D, -5.0F * D, +10.0F * D, -0.40F, +0.95F,
            +28.0F * D, -14.0F * D, +26.0F * D, -20.0F * D, 0.0F, +0.08F, +0.14F, +0.55F,
            -18.0F * D, +12.0F * D, -18.0F * D, -14.0F * D, 0.0F, -0.25F, +0.08F, -0.95F,
            -58.0F, -18.0F, -8.0F, -0.020F,
            -44.0F, -12.0F, +4.0F, -0.020F);

    private static final KeyPose KP_DUAL_H2_END = new KeyPose(
            -0.0520F, +4.0F * D, -24.0F * D, 0.0F, 0.0F, 0.0F,
            -18.0F * D, +10.0F * D, +5.0F * D, +14.0F * D, -0.35F, -1.05F,
            +18.0F * D, -10.0F * D, -5.0F * D, +8.0F * D, -0.35F, +1.05F,
            +24.0F * D, -14.0F * D, +22.0F * D, -20.0F * D, 0.0F, +0.10F, +0.12F, +0.50F,
            -62.0F * D, +34.0F * D, -14.0F * D, -14.0F * D, 0.0F, -0.30F, -0.18F, -0.95F,
            -56.0F, -18.0F, -8.0F, -0.020F,
            -18.0F, -32.0F, -6.0F, -0.020F);

    // Combo 3 (Double Horizontal Scissor Cross): Both arms open wide (±45° roll) -> snap inward simultaneously in chest-level X-cross!
    private static final KeyPose KP_DUAL_H3_WIND = new KeyPose(
            -0.0750F, +4.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +12.0F * D, +6.0F * D, +10.0F * D, -0.45F, +1.15F,
            -18.0F * D, -12.0F * D, -6.0F * D, +18.0F * D, -0.50F, -1.15F,
            -68.0F * D, +34.0F * D, +45.0F * D, -16.0F * D, 0.0F, +0.18F, +0.05F, -0.45F,
            -68.0F * D, -34.0F * D, -45.0F * D, -16.0F * D, 0.0F, -0.18F, +0.05F, -0.45F,
            -54.0F, -42.0F, -8.0F, -0.020F,
            -54.0F, +42.0F, +8.0F, -0.020F);

    private static final KeyPose KP_DUAL_H3_CROSS = new KeyPose(
            -0.0900F, +16.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +20.0F * D, +12.0F * D, +6.0F * D, +12.0F * D, -0.60F, +1.45F,
            -22.0F * D, -12.0F * D, -6.0F * D, +22.0F * D, -0.68F, -1.45F,
            -66.0F * D, -36.0F * D, +10.0F * D, -14.0F * D, 0.0F, +0.28F, +0.12F, -1.25F,
            -66.0F * D, +36.0F * D, -10.0F * D, -14.0F * D, 0.0F, -0.28F, +0.12F, -1.25F,
            -46.0F, +44.0F, +6.0F, -0.020F,
            -46.0F, -44.0F, -6.0F, -0.020F);

    // Combo 4 (Reverse-Grip Twin Uppercut): Smoothly flip BOTH MatrixStack wrist grips mid-swing into upward twin launch + body extension!
    private static final KeyPose KP_DUAL_H4_BACK_WIND = new KeyPose(
            -0.1400F, +18.0F * D, -14.0F * D, 0.0F, 0.0F, 0.0F,
            -24.0F * D, +10.0F * D, +6.0F * D, +36.0F * D, -0.85F, -1.05F,
            +22.0F * D, -10.0F * D, -6.0F * D, +28.0F * D, -0.85F, +1.05F,
            +32.0F * D, -22.0F * D, +18.0F * D, -28.0F * D, 0.0F, +0.25F, +0.35F, -0.55F,
            +32.0F * D, +22.0F * D, -18.0F * D, -28.0F * D, 0.0F, -0.25F, +0.35F, -0.55F,
            -102.0F, +24.0F, +180.0F, -0.020F,
            -102.0F, -24.0F, -180.0F, -0.020F);

    private static final KeyPose KP_DUAL_H4_BACK_END = new KeyPose(
            +0.0750F, -8.0F * D, +14.0F * D, 0.0F, 0.0F, 0.0F,
            +14.0F * D, +8.0F * D, +4.0F * D, +4.0F * D, 0.00F, +0.55F,
            -16.0F * D, -8.0F * D, -4.0F * D, +10.0F * D, 0.00F, -0.55F,
            -118.0F * D, +16.0F * D, +24.0F * D, -12.0F * D, 0.0F, +0.15F, -0.55F, -0.75F,
            -118.0F * D, -16.0F * D, -24.0F * D, -12.0F * D, 0.0F, -0.15F, -0.55F, -0.75F,
            -128.0F, -26.0F, +180.0F, -0.010F,
            -128.0F, +26.0F, -180.0F, -0.010F);

    // Hit 5 (Spiral Fang - Left): Bước tới đâm xoáy băng thẳng ngực bằng tay trái!
    private static final KeyPose KP_DUAL_H5_SPIRAL_COIL = new KeyPose(
            -0.0850F, +0.14F, -0.30F, 0.0F, 0.0F, 0.0F,
            -20.0F * D, +12.0F * D, +3.0F * D, +20.0F * D, -0.65F, -1.40F,
            +20.0F * D, -12.0F * D, -3.0F * D, 0.0F, -0.55F, +1.40F,
            +30.0F * D, -14.0F * D, +28.0F * D, -22.0F * D, 0.0F, 0.00F, +0.10F, +0.50F,
            +22.0F * D, +6.0F * D, -18.0F * D, -84.0F * D, 0.0F, 0.00F, +0.30F, +0.90F,
            -136.0F, -14.0F, 0.0F, -0.020F,
            -74.0F, +6.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H5_SPIRAL_THRUST = new KeyPose(
            -0.0800F, +0.18F, +0.28F, 0.0F, 0.0F, 0.0F,
            -26.0F * D, +10.0F * D, +3.0F * D, +26.0F * D, -0.85F, -1.80F,
            +24.0F * D, -10.0F * D, -3.0F * D, 0.0F, -0.70F, +1.80F,
            +36.0F * D, -18.0F * D, +30.0F * D, -22.0F * D, 0.0F, 0.00F, +0.10F, +0.75F,
            -88.0F * D, -4.0F * D, -10.0F * D, -6.0F * D, 0.0F, -0.20F, +0.20F, -2.00F,
            -138.0F, -14.0F, 0.0F, -0.020F,
            -86.0F, +6.0F, +180.0F, +0.020F);

    // Hit 6 (Shadow Crescent - Right): Vặn hông chém vòng cung ngang cực rộng bằng tay phải!
    private static final KeyPose KP_DUAL_H6_WIND = new KeyPose(
            -0.0800F, +0.12F, +0.36F, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +16.0F * D, +3.0F * D, 0.0F, -0.50F, +1.30F,
            -20.0F * D, -12.0F * D, -3.0F * D, +20.0F * D, -0.60F, -1.30F,
            -84.0F * D, +40.0F * D, +26.0F * D, -16.0F * D, 0.0F, +0.15F, 0.00F, -0.75F,
            +28.0F * D, +14.0F * D, -28.0F * D, -20.0F * D, 0.0F, 0.00F, +0.10F, +0.50F,
            -78.0F, -62.0F, 0.0F, -0.020F,
            -134.0F, +14.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H6_END = new KeyPose(
            -0.0850F, +0.16F, -0.38F, 0.0F, 0.0F, 0.0F,
            +20.0F * D, +14.0F * D, +3.0F * D, 0.0F, -0.60F, +1.50F,
            -22.0F * D, -14.0F * D, -3.0F * D, +22.0F * D, -0.70F, -1.50F,
            -82.0F * D, -42.0F * D, +6.0F * D, -14.0F * D, 0.0F, +0.35F, +0.10F, -1.10F,
            +32.0F * D, +16.0F * D, -30.0F * D, -20.0F * D, 0.0F, 0.00F, +0.10F, +0.65F,
            -76.0F, +66.0F, 0.0F, -0.020F,
            -136.0F, +14.0F, 0.0F, -0.020F);

    // Hit 7 (Glacial Uppercut - Left): Chém hất mạnh từ dưới lên bằng tay trái!
    private static final KeyPose KP_DUAL_H7_DIP = new KeyPose(
            -0.1400F, +0.18F, +0.26F, 0.0F, 0.0F, 0.0F,
            -26.0F * D, +10.0F * D, +4.0F * D, +38.0F * D, -0.85F, -1.00F,
            +22.0F * D, -10.0F * D, -4.0F * D, +30.0F * D, -0.85F, +1.00F,
            +28.0F * D, -14.0F * D, +26.0F * D, -22.0F * D, 0.0F, 0.00F, +0.10F, +0.40F,
            -24.0F * D, +26.0F * D, -8.0F * D, -28.0F * D, 0.0F, -0.25F, +0.45F, -0.80F,
            -134.0F, -14.0F, 0.0F, -0.020F,
            -82.0F, -28.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H7_RISE = new KeyPose(
            +0.0400F, +0.08F, -0.30F, 0.0F, 0.0F, 0.0F,
            +14.0F * D, +8.0F * D, +2.0F * D, 0.0F, 0.00F, +0.60F,
            -18.0F * D, -8.0F * D, -2.0F * D, +18.0F * D, 0.00F, -0.60F,
            +24.0F * D, -12.0F * D, +28.0F * D, -20.0F * D, 0.0F, 0.00F, +0.10F, +0.45F,
            -146.0F * D, -18.0F * D, -20.0F * D, -12.0F * D, 0.0F, -0.15F, -0.90F, -0.60F,
            -136.0F, -14.0F, 0.0F, -0.020F,
            -38.0F, +24.0F, 0.0F, 0.000F);

    // Hit 8 (Dual Whirlwind - Both): Xoay thân 360° tung 2 lưỡi kiếm chém vòng ngang!
    private static final KeyPose KP_DUAL_H8_SPIN = new KeyPose(
            -0.0800F, +0.15F, 0.0F, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +12.0F * D, +4.0F * D, 0.0F, -0.50F, +1.20F,
            -18.0F * D, -12.0F * D, -4.0F * D, +18.0F * D, -0.50F, -1.20F,
            -78.0F * D, +36.0F * D, +42.0F * D, -12.0F * D, 0.0F, +0.20F, 0.00F, -0.65F,
            -78.0F * D, -36.0F * D, -42.0F * D, -12.0F * D, 0.0F, -0.20F, 0.00F, -0.65F,
            -84.0F, -68.0F, 0.0F, -0.020F,
            -84.0F, +68.0F, 0.0F, -0.020F);

    // Hit 9 (Twin-Blade Thrust - Both): Thu kiếm 2 bên hông -> Đâm thẳng song song về trước!
    private static final KeyPose KP_DUAL_H9_COIL = new KeyPose(
            -0.1000F, +0.14F, 0.0F, 0.0F, 0.0F, 0.0F,
            +22.0F * D, +14.0F * D, +3.0F * D, 0.0F, -0.90F, +1.80F,
            -24.0F * D, -10.0F * D, -3.0F * D, +24.0F * D, -1.05F, -1.80F,
            +24.0F * D, -4.0F * D, +18.0F * D, -88.0F * D, 0.0F, 0.00F, +0.30F, +0.90F,
            +24.0F * D, +4.0F * D, -18.0F * D, -88.0F * D, 0.0F, 0.00F, +0.30F, +0.90F,
            -72.0F, -6.0F, 0.0F, -0.020F,
            -72.0F, +6.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H9_THRUST = new KeyPose(
            -0.0875F, +0.18F, 0.0F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +12.0F * D, +3.0F * D, 0.0F, -0.75F, +2.00F,
            -26.0F * D, -8.0F * D, -3.0F * D, +26.0F * D, -0.90F, -2.00F,
            -86.0F * D, +4.0F * D, +10.0F * D, -6.0F * D, 0.0F, +0.20F, +0.20F, -2.00F,
            -86.0F * D, -4.0F * D, -10.0F * D, -6.0F * D, 0.0F, -0.20F, +0.20F, -2.00F,
            -86.0F, -6.0F, 0.0F, +0.020F,
            -86.0F, +6.0F, 0.0F, +0.020F);

    // Hit 10 (Eclipse Finisher - Both): Nhảy nhẹ lên không + Bổ chéo chữ X khổng lồ!
    private static final KeyPose KP_DUAL_H10_HOP = new KeyPose(
            +0.2800F, -0.06F, 0.0F, 0.0F, 0.0F, 0.0F,
            +26.0F * D, +8.0F * D, +2.0F * D, +40.0F * D, 0.00F, +0.40F,
            -22.0F * D, -6.0F * D, -2.0F * D, +38.0F * D, 0.00F, -0.40F,
            -160.0F * D, +18.0F * D, +24.0F * D, -14.0F * D, 0.0F, +0.10F, -1.20F, -0.50F,
            -160.0F * D, -18.0F * D, -24.0F * D, -14.0F * D, 0.0F, -0.10F, -1.20F, -0.50F,
            -44.0F, -24.0F, 0.0F, 0.000F,
            -44.0F, +24.0F, 0.0F, 0.000F);

    private static final KeyPose KP_DUAL_H10_XSLAM = new KeyPose(
            -0.1400F, +0.18F, 0.0F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +14.0F * D, +3.0F * D, +16.0F * D, -1.00F, +1.90F,
            -26.0F * D, -14.0F * D, -3.0F * D, +30.0F * D, -1.15F, -1.90F,
            -42.0F * D, -26.0F * D, +8.0F * D, -16.0F * D, 0.0F, +0.25F, +0.35F, -1.35F,
            -42.0F * D, +26.0F * D, -8.0F * D, -16.0F * D, 0.0F, -0.25F, +0.35F, -1.35F,
            -52.0F, +38.0F, 0.0F, -0.020F,
            -52.0F, -38.0F, 0.0F, -0.020F);

    // Asymmetric Deflect (Phản Đòn Bất Đối Xứng): Xoay thân gạt cao tay phải Night Sky & quét thấp tay trái Blue Rose!
    private static final KeyPose KP_DUAL_PARRY_BEAT1 = new KeyPose(
            -0.0680F, +0.12F, -0.26F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +12.0F * D, +3.0F * D, 0.0F, 0.00F, 0.00F,
            -18.0F * D, -10.0F * D, -3.0F * D, +18.0F * D, 0.00F, 0.00F,
            -112.0F * D, +34.0F * D, +30.0F * D, -14.0F * D, 0.0F, +0.20F, -0.18F, -0.85F,
            -44.0F * D, -32.0F * D, -34.0F * D, -22.0F * D, 0.0F, -0.18F, +0.25F, -0.75F,
            -44.0F, -38.0F, 0.0F, -0.030F,
            -72.0F, +36.0F, 0.0F, -0.030F);

    // Double Circular (8t): Nghiêng thân chồm tới +0.38F, 2 tay sải rộng lệch góc cao-thấp xoay 360° cực mượt!
    private static final KeyPose KP_DUAL_CIRCULAR_START = new KeyPose(
            -0.0850F, +0.38F, -0.26F, 0.0F, 0.0F, 0.0F,
            +20.0F * D, +12.0F * D, +4.0F * D, +12.0F * D, -0.55F, +1.35F,
            -22.0F * D, -12.0F * D, -4.0F * D, +24.0F * D, -0.60F, -1.35F,
            -104.0F * D, +38.0F * D, +46.0F * D, -10.0F * D, 0.0F, +0.25F, -0.20F, -0.60F,
            -50.0F * D, -36.0F * D, -48.0F * D, -14.0F * D, 0.0F, -0.25F, +0.25F, -0.60F,
            -84.0F, -64.0F, 0.0F, -0.020F,
            -92.0F, +68.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_CIRCULAR_END = new KeyPose(
            -0.0850F, +0.38F, +0.26F, 0.0F, 0.0F, 0.0F,
            -22.0F * D, +12.0F * D, +4.0F * D, +24.0F * D, -0.60F, -1.35F,
            +20.0F * D, -12.0F * D, -4.0F * D, +12.0F * D, -0.55F, +1.35F,
            -56.0F * D, -32.0F * D, +42.0F * D, -14.0F * D, 0.0F, +0.22F, +0.18F, -0.75F,
            -102.0F * D, +34.0F * D, -44.0F * D, -10.0F * D, 0.0F, -0.22F, -0.18F, -0.75F,
            -88.0F, +64.0F, 0.0F, -0.020F,
            -82.0F, -64.0F, 0.0F, -0.020F);

    // Pha 1 Starburst Stream & The Eclipse (Ticks 0 - 2): Tư thế lao áp sát khí động học cực thấp!
    private static final KeyPose KP_DUAL_DASH_LUNGE = new KeyPose(
            -0.0950F, +0.34F, 0.0F, 0.0F, 0.0F, 0.0F,
            +26.0F * D, +8.0F * D, +3.0F * D, +16.0F * D, -0.60F, +1.50F,
            -28.0F * D, -8.0F * D, -3.0F * D, +30.0F * D, -0.70F, -1.50F,
            +40.0F * D, -12.0F * D, +28.0F * D, -26.0F * D, 0.0F, +0.10F, +0.15F, +0.65F,
            +40.0F * D, +12.0F * D, -28.0F * D, -26.0F * D, 0.0F, -0.10F, +0.15F, +0.65F,
            -128.0F, -18.0F, 0.0F, -0.020F,
            -128.0F, +18.0F, 0.0F, -0.020F);

    // Góc chém thứ 8 bất quy tắc (Asymmetric Reverse Twin Scissor): Phải bổ chéo cao-trái, Trái hất ngược thấp-phải!
    private static final KeyPose KP_DUAL_SCISSOR_A = new KeyPose(
            -0.0750F, +0.16F, -0.42F, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +12.0F * D, +3.0F * D, 0.0F, -0.48F, +1.25F,
            -20.0F * D, -12.0F * D, -3.0F * D, +20.0F * D, -0.58F, -1.25F,
            -130.0F * D, +34.0F * D, +32.0F * D, -16.0F * D, 0.0F, +0.20F, -0.25F, -0.75F,
            -28.0F * D, +28.0F * D, -14.0F * D, -22.0F * D, 0.0F, -0.25F, +0.35F, -0.95F,
            -42.0F, -34.0F, 0.0F, -0.020F,
            -84.0F, -48.0F, +150.0F, -0.020F);

    private static final KeyPose KP_DUAL_SCISSOR_B = new KeyPose(
            -0.0750F, +0.18F, +0.42F, 0.0F, 0.0F, 0.0F,
            -20.0F * D, +12.0F * D, +3.0F * D, +20.0F * D, -0.58F, -1.25F,
            +18.0F * D, -12.0F * D, -3.0F * D, 0.0F, -0.48F, +1.25F,
            -36.0F * D, -34.0F * D, +10.0F * D, -16.0F * D, 0.0F, +0.32F, +0.25F, -1.10F,
            -132.0F * D, -32.0F * D, -28.0F * D, -14.0F * D, 0.0F, -0.18F, -0.28F, -0.80F,
            -76.0F, +42.0F, 0.0F, -0.020F,
            -38.0F, +34.0F, +160.0F, -0.020F);

    // Pha 3 Finisher (Hit 16 / Hit 27): Chồm thân +0.28F, đẩy thẳng 2 tay bắt chéo chữ X trước mặt với easeOutBack(1.06)!
    private static final KeyPose KP_DUAL_X_FINISHER_PREP = new KeyPose(
            -0.0900F, +0.12F, 0.0F, 0.0F, 0.0F, 0.0F,
            +22.0F * D, +12.0F * D, +3.0F * D, +10.0F * D, -0.65F, +1.50F,
            -24.0F * D, -12.0F * D, -3.0F * D, +24.0F * D, -0.75F, -1.50F,
            -108.0F * D, +38.0F * D, +34.0F * D, -22.0F * D, 0.0F, +0.18F, -0.10F, -0.45F,
            -108.0F * D, -38.0F * D, -34.0F * D, -22.0F * D, 0.0F, -0.18F, -0.10F, -0.45F,
            -48.0F, -36.0F, 0.0F, -0.020F,
            -48.0F, +36.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_X_FINISHER = new KeyPose(
            -0.1100F, +0.28F, 0.0F, 0.0F, 0.0F, 0.0F,
            +26.0F * D, +14.0F * D, +3.0F * D, +14.0F * D, -0.85F, +1.85F,
            -28.0F * D, -14.0F * D, -3.0F * D, +28.0F * D, -0.95F, -1.85F,
            -68.0F * D, -32.0F * D, +10.0F * D, -10.0F * D, 0.0F, +0.28F, +0.16F, -1.65F,
            -68.0F * D, +32.0F * D, -10.0F * D, -10.0F * D, 0.0F, -0.28F, +0.16F, -1.65F,
            -44.0F, +46.0F, 0.0F, -0.020F,
            -44.0F, -46.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_SHEATHE_P1 = new KeyPose(
            -0.0375F, +4.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +12.0F * D, -6.0F * D, +1.5F * D, 0.0F, 0.00F, 0.00F,
            -12.0F * D, +6.0F * D, -1.5F * D, +12.0F * D, 0.00F, 0.00F,
            -142.0F * D, +16.0F * D, +18.0F * D, -48.0F * D, 0.0F, 0.00F, -0.40F, +0.40F,
            -142.0F * D, -16.0F * D, -18.0F * D, -48.0F * D, 0.0F, 0.00F, -0.40F, +0.40F,
            -128.0F, -12.0F, 0.0F, -0.020F,
            -128.0F, +12.0F, 0.0F, -0.020F);

    private NightSkyExcaliburRig() {}

    public static boolean isDualWieldOffhandSword(@Nullable ItemStack offhand) {
        if (offhand == null || offhand.isEmpty()) {
            return false;
        }
        return offhand.is(ModItems.NIGHT_SKY_BLADE)
                || offhand.is(ModItems.BLUE_ROSE_SWORD)
                || offhand.getItem() instanceof SwordItem
                || offhand.is(ModItems.EXCALIBUR)
                || offhand.is(ModItems.KATANA)
                || offhand.is(ModItems.MURAMASA)
                || offhand.is(ModItems.DUAL_KNIFE)
                || offhand.is(ModItems.TOGETSU);
    }

    public static boolean isDualWielding(@Nullable Player player) {
        return player != null
                && player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)
                && isDualWieldOffhandSword(player.getOffhandItem());
    }

    public static boolean hasNonSwordOffhand(@Nullable Player player) {
        if (player == null || !player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return false;
        }
        ItemStack off = player.getOffhandItem();
        return !off.isEmpty() && !isDualWieldOffhandSword(off);
    }

    /** Legacy 16-arg overload delegating with ageInTicks = 0. */
    public static void evaluateFullBodyPose(
            FullBodyPose out,
            FullBodyPose scratchIdle,
            FullBodyPose scratchAlt,
            FullBodyPose scratchGuard,
            FullBodyPose scratchGuardAlt,
            @Nullable NightSkyActionType action,
            float actionAlpha,
            float stance,
            float sprint,
            float crouch,
            float guard,
            float guardOverhead,
            float sheathe,
            float walkSpeed,
            boolean dualWield,
            boolean preserveOffhandArm
    ) {
        evaluateFullBodyPose(out, scratchIdle, scratchAlt, scratchGuard, scratchGuardAlt,
                action, actionAlpha, stance, sprint, crouch, guard, guardOverhead, sheathe,
                walkSpeed, 0.0F, dualWield, preserveOffhandArm);
    }

    /** Overload 17 tham số mặc định (Blue Rose Sword giữ nguyên 12 ticks cắm kiếm). */
    public static void evaluateFullBodyPose(
            FullBodyPose out,
            FullBodyPose scratchIdle,
            FullBodyPose scratchAlt,
            FullBodyPose scratchGuard,
            FullBodyPose scratchGuardAlt,
            @Nullable NightSkyActionType action,
            float actionAlpha,
            float stance,
            float sprint,
            float crouch,
            float guard,
            float guardOverhead,
            float sheathe,
            float walkSpeed,
            float ageInTicks,
            boolean dualWield,
            boolean preserveOffhandArm
    ) {
        evaluateFullBodyPose(out, scratchIdle, scratchAlt, scratchGuard, scratchGuardAlt,
                action, actionAlpha, stance, sprint, crouch, guard, guardOverhead, sheathe,
                walkSpeed, ageInTicks, dualWield, preserveOffhandArm, false);
    }

    /**
     * Left-Hand Single-Wield Combat Guard (khi chỉ cầm 1 thanh `night_sky_blade` hoặc `blue_rose_sword` ở tay trái / offhand):
     * - Không để tay trái buông thẳng dựng kiếm sát mặt; đặt tay trái vào thế thủ nghiêng tiến (`leftArmX = -30°`,
     *   `leftArmY = +14°`, `leftArmZ = -16°`, `leftElbowX = -22°`), mũi kiếm chĩa tiến lên phía trước ~`35°` và mở nhẹ ra ngoài.
     * - Giữ nguyên tay phải & bước chân vanilla (`preserveVanillaRightArm = true`, `legWeight = 0`), 0% rung (`AGENTS.md`).
     */
    public static void evaluateOffhandOnlyGuardPose(FullBodyPose out) {
        out.reset();
        out.preserveVanillaRightArm = true;
        out.preserveVanillaLeftArm = false;
        out.overrideVanilla = false;
        out.isAttacking = false;
        out.armWeight = 1.0F;
        out.legWeight = 0.0F;
        out.elbowWeight = 1.0F;
        out.kneeWeight = 0.0F;

        out.leftArmX = -30.0F * D;
        out.leftArmY = +14.0F * D;
        out.leftArmZ = -16.0F * D;
        out.leftElbowX = -22.0F * D;
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;

        out.leftBladePitchDeg = -14.0F;
        out.leftBladeRollDeg = +40.0F;
        out.leftBladeYawDeg = +6.0F;
        out.leftBladeOffY = -0.020F;
    }

    /** Overload 18 tham số giữ tương thích ngược (ủy quyền sang overload 22 tham số). */
    public static void evaluateFullBodyPose(
            FullBodyPose out,
            FullBodyPose scratchIdle,
            FullBodyPose scratchAlt,
            FullBodyPose scratchGuard,
            FullBodyPose scratchGuardAlt,
            @Nullable NightSkyActionType action,
            float actionAlpha,
            float stance,
            float sprint,
            float crouch,
            float guard,
            float guardOverhead,
            float sheathe,
            float walkSpeed,
            float ageInTicks,
            boolean dualWield,
            boolean preserveOffhandArm,
            boolean isNightSkyWeapon
    ) {
        evaluateFullBodyPose(out, scratchIdle, scratchAlt, scratchGuard, scratchGuardAlt,
                null, action, actionAlpha, 0.0F, stance, 0.0F, sprint, crouch, guard, guardOverhead, sheathe,
                0.0F, walkSpeed, ageInTicks, dualWield, preserveOffhandArm, isNightSkyWeapon);
    }

    /**
     * Đánh giá đầy đủ `FullBodyPose` 60+ FPS chuẩn **SAO: Alicization** (Zero-Allocation):
     * - Đường cong lực anime 4 giai đoạn (`SmoothAnimMath.animeSlashCurve`) & quán tính mũi kiếm (`animeBladeTipLag`).
     * - Nối đòn trực tiếp Pose-to-Pose từ `prevEndPose` (không kéo tay về 0 giữa combo) + `blendOut` 7 ticks cuối chuỗi.
     * - Nhịp thở sin 2 lớp trên ngực/vai/mũi kiếm, cross-fade `Idle <-> Walk <-> Sprint` 4 ticks & `Guard` 3 ticks!
     */
    public static void evaluateFullBodyPose(
            FullBodyPose out,
            FullBodyPose scratchIdle,
            FullBodyPose scratchAlt,
            FullBodyPose scratchGuard,
            FullBodyPose scratchGuardAlt,
            @Nullable FullBodyPose prevEndPose,
            @Nullable NightSkyActionType action,
            float actionAlpha,
            float recoveryBlendOut,
            float stance,
            float walkBlend,
            float sprint,
            float crouch,
            float guard,
            float guardOverhead,
            float sheathe,
            float limbSwing,
            float walkSpeed,
            float ageInTicks,
            boolean dualWield,
            boolean preserveOffhandArm,
            boolean isNightSkyWeapon
    ) {
        // 1. Build Asymmetric Dual-Blade Guard Stance + subtle 2.5-second (50-tick) breathing cycle
        KeyPose drawnIdle = dualWield ? KP_DUAL_IDLE : KP_1H_IDLE;
        applyKeyPose(scratchIdle, drawnIdle, 1.0F, 1.0F, 1.0F);
        if (dualWield && ageInTicks > 0.0F) {
            float breathWeight = (1.0F - sprint) * (1.0F - guard) * (1.0F - sheathe);
            if (breathWeight > 0.01F) {
                // Exact 2.5-second (50-tick) calm sine-wave breathing cycle: ±1.5° chest/shoulder rise & micro blade sway
                float breath = Mth.sin(ageInTicks * 0.1256637F) * breathWeight;
                scratchIdle.bodyX += breath * (1.5F * D);
                scratchIdle.rightArmX -= breath * (1.5F * D);
                scratchIdle.leftArmX -= breath * (1.2F * D);
                scratchIdle.rightArmZ += breath * (0.8F * D);
                scratchIdle.leftArmZ -= breath * (0.8F * D);
                scratchIdle.rightBladePitchDeg += breath * 1.2F;
                scratchIdle.leftBladePitchDeg += breath * 1.0F;
            }
        }

        // Smooth Walk/Strafe Blending (70% guard retention + 30% natural counter-sway)
        float walkEffective = walkBlend * (1.0F - sprint) * (1.0F - guard) * (1.0F - sheathe);
        if (walkEffective > 0.002F) {
            fillDrawnWalkPose(scratchAlt, dualWield, limbSwing, Math.max(walkSpeed, 0.25F * walkEffective));
            scratchIdle.blendFrom(scratchAlt, 1.0F - SmoothAnimMath.easeInOutCubic(walkEffective));
        }

        if (sheathe > 0.001F) {
            applyKeyPose(scratchAlt, KP_SHEATHED_IDLE, 1.0F, 1.0F, 1.0F);
            if (sprint > 0.001F || walkSpeed > 0.22F) {
                float runW = Mth.clamp(Math.max(sprint, (walkSpeed - 0.18F) * 2.5F), 0.0F, 1.0F);
                fillSheathedRunPose(scratchGuardAlt, dualWield);
                scratchAlt.blendFrom(scratchGuardAlt, 1.0F - SmoothAnimMath.smootherstep(runW));
            }
            scratchIdle.blendFrom(scratchAlt, 1.0F - SmoothAnimMath.smootherstep(sheathe));
        }

        // Aerodynamic Ninja/Dual-Blade Sprint (6-tick smooth lerp when drawn!)
        if (sprint > 0.001F && sheathe < 0.55F) {
            fillDrawnSprintPose(scratchAlt, dualWield, limbSwing);
            scratchIdle.blendFrom(scratchAlt, 1.0F - SmoothAnimMath.easeInOutCubic(sprint) * (1.0F - sheathe));
        }

        if (crouch > 0.001F) {
            fillCrouchPose(scratchAlt, sheathe < 0.55F, dualWield);
            scratchIdle.blendFrom(scratchAlt, 1.0F - SmoothAnimMath.smootherstep(crouch));
        }

        // Cross-fade 3 ticks: Guard (Song kiếm chữ X trước ngực / Đơn kiếm tay trái áp sống kiếm + trụ chân trái -0.26F, phải +0.32F)
        if (guard > 0.001F) {
            applyKeyPose(scratchGuard, dualWield ? KP_DUAL_FRONT_GUARD : KP_1H_FRONT_GUARD, 1.0F, 1.0F, 1.0F);
            if (guardOverhead > 0.001F) {
                applyKeyPose(scratchGuardAlt, dualWield ? KP_DUAL_OVERHEAD_GUARD : KP_1H_OVERHEAD_GUARD, 1.0F, 1.0F, 1.0F);
                scratchGuard.blendFrom(scratchGuardAlt, 1.0F - SmoothAnimMath.smootherstep(guardOverhead));
            }
            scratchGuard.fovOffsetDeg = -2.2F;
            scratchIdle.blendFrom(scratchGuard, 1.0F - SmoothAnimMath.easeInOutCubic(guard));
        }

        // 2. Nếu đang thực hiện chiêu thức hoặc đang giữ thế nối đòn / blendOut mượt (7t combo / 3t dual skill)
        boolean isCombo = (action != null && action.isComboStep());
        boolean isDualSkill = (action != null && action.isDualSkill());
        boolean actionPoseLive = (action != null) && ((isCombo || isDualSkill)
                ? (actionAlpha > 0.001F && recoveryBlendOut < 0.999F)
                : (actionAlpha > 0.001F && actionAlpha < 0.999F));
        if (actionPoseLive) {
            float clampedAlpha = Mth.clamp(actionAlpha, 0.0F, 1.0F);
            fillActionPose(out, scratchAlt, prevEndPose, action, clampedAlpha, dualWield, isNightSkyWeapon);

            if (isCombo || isDualSkill) {
                // Giữ nhịp thở siêu nhẹ ở pha giữ thế nối đòn combo (0.72..1.00) để nhân vật sống động không đông cứng
                if (isCombo && clampedAlpha >= 0.72F && ageInTicks > 0.0F) {
                    float holdBreath = Mth.sin(ageInTicks * 0.11F) * 0.012F * (1.0F - recoveryBlendOut);
                    out.bodyX += holdBreath * 0.5F;
                    out.rightArmX += holdBreath;
                    if (dualWield) {
                        out.leftArmX += holdBreath;
                    }
                }
                // Combo: blendOut 7 ticks cuối chuỗi | Dual Skill: cross-fade mượt 3 ticks về Idle (ngắt ngay nếu Guard/Sprint!)
                float interruptBlend = (clampedAlpha >= 0.999F) ? Math.max(guard, sprint) : 0.0F;
                float effectiveRecovery = Mth.clamp(Math.max(recoveryBlendOut, interruptBlend), 0.0F, 1.0F);
                if (effectiveRecovery > 0.001F) {
                    out.blendFrom(scratchIdle, 1.0F - SmoothAnimMath.easeInOutCubic(effectiveRecovery));
                }
            } else if (action != NightSkyActionType.SHEATHE && action != NightSkyActionType.UNSHEATHE
                    && action != NightSkyActionType.PARRY_DEFLECT && clampedAlpha > 0.84F) {
                out.blendFrom(scratchIdle, 1.0F - SmoothAnimMath.easeInOutCubic((clampedAlpha - 0.84F) / 0.16F));
            }

            out.isAttacking = (action != NightSkyActionType.SHEATHE && action != NightSkyActionType.UNSHEATHE);
            out.overrideVanilla = out.isAttacking;
            out.firstPersonCameraRollDeg = Mth.clamp(out.firstPersonCameraRollDeg, -1.2F, +1.2F);
            boolean lockTwoHandPlant = (action == NightSkyActionType.WEAPON_ART_2);
            out.preserveVanillaLeftArm = !lockTwoHandPlant && (out.preserveVanillaLeftArm
                    || (preserveOffhandArm && action != NightSkyActionType.SHEATHE && action != NightSkyActionType.UNSHEATHE));
            return;
        }

        // 3. Trạng thái nền (Idle / Walk / Combat Sprint / Crouch / Guard / Sheathed)
        out.copyFrom(scratchIdle);
        out.isAttacking = false;
        float sw = SmoothAnimMath.smootherstep(stance);
        float standFactor = 1.0F - Mth.clamp(walkSpeed * 2.5F, 0.0F, 1.0F);
        boolean sheathedRun = sheathe > 0.55F && (sprint > 0.15F || walkSpeed > 0.22F);

        out.armWeight = sw;
        out.elbowWeight = sw;
        out.rootRollDeg *= sw;

        boolean fullySheathedIdleOrWalk = (sheathe > 0.55F && guard < 0.05F);
        if (fullySheathedIdleOrWalk) {
            float sprintFade = SmoothAnimMath.smootherstep(Mth.clamp((sheathe - 0.55F) / 0.30F, 0.0F, 1.0F));
            out.armWeight = (sprint > 0.05F) ? (sw * (1.0F - sprintFade)) : standFactor;
            out.elbowWeight = Math.max(standFactor * 0.65F, sprint);
            out.legWeight = 0.0F;
            out.kneeWeight = 0.0F;
            out.rootTranslateY = 0.0F;
            out.overrideVanilla = false;
            out.firstPersonCameraRollDeg = 0.0F;
            out.preserveVanillaLeftArm = false;
            return;
        }

        float rootWeight = (guard > 0.25F || sprint > 0.05F)
                ? 1.0F
                : Math.max(standFactor, walkEffective * 0.65F) * (sheathedRun ? 0.0F : 1.0F);
        out.rootTranslateY *= sw * rootWeight;
        out.bodyX *= sw;
        out.bodyY *= sw;
        out.bodyZ *= sw;
        out.headAddX = 0.0F;
        out.headAddY = 0.0F;
        out.headAddZ = 0.0F;
        out.rightArmPosX *= sw;
        out.rightArmPosY *= sw;
        out.rightArmPosZ *= sw;
        out.leftArmPosX *= sw;
        out.leftArmPosY *= sw;
        out.leftArmPosZ *= sw;

        float baseLeg = (guard > 0.25F)
                ? Math.max(0.85F, standFactor)
                : standFactor * (1.0F - Math.max(sprint, Math.max(walkEffective, sheathedRun ? 1.0F : 0.0F)));
        out.legWeight = sw * baseLeg;
        out.kneeWeight = out.legWeight * (sheathe < 0.55F ? 1.0F : (1.0F - crouch));
        out.overrideVanilla = (sw > 0.75F)
                && (guard > 0.25F || sprint > 0.05F || (!sheathedRun && crouch < 0.15F));
        out.firstPersonCameraRollDeg = 0.0F;
        out.preserveVanillaLeftArm = preserveOffhandArm;
    }

    public static void evaluateUnarmedBackSheathedPose(FullBodyPose out, float unarmedSprint, float walkSpeed, float ageInTicks) {
        out.reset();
        float spr = SmoothAnimMath.smootherstep(unarmedSprint);
        float standFactor = 1.0F - Mth.clamp(walkSpeed * 3.0F, 0.0F, 1.0F);
        float breath = Mth.sin(ageInTicks * 0.06F);
        float breathCos = Mth.cos(ageInTicks * 0.06F);

        if (spr > 0.02F) {
            out.bodyX = +0.28F * spr;
            out.headAddX = 0.0F;
            out.armWeight = 0.0F;
            out.rightElbowX = -20.0F * D;
            out.leftElbowX = -20.0F * D;
            out.elbowWeight = spr;
        } else {
            out.bodyX = +1.2F * D * standFactor * (0.5F + 0.5F * breath);
            out.rightArmX = (-3.5F + 1.2F * breath) * D;
            out.rightArmZ = (+7.0F + 0.7F * breathCos) * D;
            out.rightElbowX = -8.0F * D;
            out.leftArmX = (-3.5F - 1.2F * breath) * D;
            out.leftArmZ = (-7.0F - 0.7F * breathCos) * D;
            out.leftElbowX = -8.0F * D;
            out.armWeight = standFactor * 0.68F;
            out.elbowWeight = standFactor * 0.60F;
        }
        out.legWeight = 0.0F;
        out.kneeWeight = 0.0F;
        out.overrideVanilla = false;
        out.firstPersonCameraRollDeg = 0.0F;
        out.preserveVanillaLeftArm = false;
    }

    /**
     * Đánh giá 1 đòn chém 2 mốc (`wind -> end`) theo đường cong lực anime 4 giai đoạn:
     * 1) `0.00 -> 0.22`: Chuyển mượt trực tiếp từ `prevEndPose` sang tư thế lấy đà nén lực (`-0.14` easeInQuad).
     * 2) `0.22 -> 0.55`: Bùng nổ quất cực nhanh `-0.14 -> +1.08` (`easeOutExpo`).
     * 3) `0.55 -> 0.72`: Mũi kiếm vẩy vượt ngưỡng `+8%` rồi thu hồi êm về `+1.00` (`smoothstep`).
     * 4) `0.72 -> 1.00`: Giữ chắc tư thế kết đòn (`+1.00`) sẵn sàng nối trực tiếp sang đòn sau!
     */
    private static void evalAnimeSlashPose(
            FullBodyPose out, FullBodyPose scratch, @Nullable FullBodyPose prevEndPose,
            KeyPose defaultFrom, KeyPose wind, KeyPose end,
            float alpha, float elbowW, float kneeW, float legW,
            boolean rightActive, boolean leftActive
    ) {
        float curve = SmoothAnimMath.animeSlashCurve(alpha);
        lerpKeyPoseUnclamped(out, wind, end, curve, elbowW, kneeW, legW);
        if (alpha < 0.22F) {
            float toWind = SmoothAnimMath.easeInOutCubic(alpha / 0.22F);
            if (prevEndPose != null) {
                out.blendFrom(prevEndPose, toWind);
            } else {
                applyKeyPose(scratch, defaultFrom, elbowW, kneeW, legW);
                out.blendFrom(scratch, toWind);
            }
        }
        float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
        if (rightActive) {
            out.rightBladePitchDeg += tipLag * 9.0F;
            out.rightBladeRollDeg  -= tipLag * 4.5F;
        }
        if (leftActive) {
            out.leftBladePitchDeg += tipLag * 9.0F;
            out.leftBladeRollDeg  += tipLag * 4.5F;
        }
    }

    /** Đánh giá đòn chém 3 mốc (`wind -> mid -> end`) theo đúng đường cong lực anime 4 giai đoạn + nối Pose-to-Pose! */
    private static void evalAnimeSlash3Pose(
            FullBodyPose out, FullBodyPose scratch, @Nullable FullBodyPose prevEndPose,
            KeyPose defaultFrom, KeyPose wind, KeyPose mid, KeyPose end,
            float alpha, float elbowW, float kneeW, float legW,
            boolean rightActive, boolean leftActive
    ) {
        float curve = SmoothAnimMath.animeSlashCurve(alpha);
        if (curve <= 0.0F) {
            lerpKeyPoseUnclamped(out, wind, mid, curve * 1.4F, elbowW, kneeW, legW);
        } else if (curve < 0.5F) {
            lerpKeyPoseUnclamped(out, wind, mid, curve * 2.0F, elbowW, kneeW, legW);
        } else if (curve <= 1.0F) {
            lerpKeyPoseUnclamped(out, mid, end, (curve - 0.5F) * 2.0F, elbowW, kneeW, legW);
        } else {
            lerpKeyPoseUnclamped(out, mid, end, 1.0F + (curve - 1.0F) * 1.1F, elbowW, kneeW, legW);
        }
        if (alpha < 0.22F) {
            float toWind = SmoothAnimMath.easeInOutCubic(alpha / 0.22F);
            if (prevEndPose != null) {
                out.blendFrom(prevEndPose, toWind);
            } else {
                applyKeyPose(scratch, defaultFrom, elbowW, kneeW, legW);
                out.blendFrom(scratch, toWind);
            }
        }
        float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
        if (rightActive) {
            out.rightBladePitchDeg += tipLag * 9.0F;
            out.rightBladeRollDeg  -= tipLag * 4.5F;
        }
        if (leftActive) {
            out.leftBladePitchDeg += tipLag * 9.0F;
            out.leftBladeRollDeg  += tipLag * 4.5F;
        }
    }

    /**
     * Multi-stage Keyframed Easing Curve for the 5-Hit Dual-Wield Combo:
     * - `0.00–0.20` **Anticipation:** smooth coil from `prevEndPose` (or default) into `wind` (`easeInOutCubic`).
     * - `0.20–0.55` **Explosive Strike:** violent snap from `wind -> end` via `SmoothAnimMath.easeOutExpo`.
     * - `0.55–1.00` **Inertial Follow-Through & Recovery:** momentum carry & rebound settle via `SmoothAnimMath.easeOutBack`.
     */
    private static void evalKeyframedDualCombo(
            FullBodyPose out, FullBodyPose scratch, @Nullable FullBodyPose prevEndPose,
            KeyPose defaultFrom, KeyPose wind, @Nullable KeyPose mid, KeyPose end,
            float alpha, float elbowW, float kneeW, float legW,
            boolean rightActive, boolean leftActive
    ) {
        if (alpha < 0.20F) {
            float u = SmoothAnimMath.easeInOutCubic(alpha / 0.20F);
            applyKeyPose(out, wind, elbowW, kneeW, legW);
            if (prevEndPose != null) {
                out.blendFrom(prevEndPose, u);
            } else {
                applyKeyPose(scratch, defaultFrom, elbowW, kneeW, legW);
                out.blendFrom(scratch, u);
            }
        } else if (alpha < 0.55F) {
            float u = SmoothAnimMath.easeOutExpo((alpha - 0.20F) / 0.35F);
            if (mid != null) {
                if (u < 0.5F) {
                    lerpKeyPose(out, wind, mid, u * 2.0F, elbowW, kneeW, legW);
                } else {
                    lerpKeyPose(out, mid, end, (u - 0.5F) * 2.0F, elbowW, kneeW, legW);
                }
            } else {
                lerpKeyPose(out, wind, end, u, elbowW, kneeW, legW);
            }
        } else {
            // Inertial Follow-Through & Recovery using easeOutBack (overshoots ~+6% then settles cleanly to 1.00!)
            float u = (alpha - 0.55F) / 0.45F;
            float settle = SmoothAnimMath.easeOutBack(u, 1.08F);
            float followT = 1.0F + (settle - 1.0F) * 0.55F;
            lerpKeyPoseUnclamped(out, mid != null ? mid : wind, end, followT, elbowW, kneeW, legW);
        }
        float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
        if (rightActive) {
            out.rightBladePitchDeg += tipLag * 8.5F;
            out.rightBladeRollDeg  -= tipLag * 4.0F;
        }
        if (leftActive) {
            out.leftBladePitchDeg += tipLag * 8.5F;
            out.leftBladeRollDeg  += tipLag * 4.0F;
        }
    }

    private static void fillActionPose(FullBodyPose p, FullBodyPose scratch, @Nullable FullBodyPose prevEnd,
                                       NightSkyActionType action, float alpha,
                                       boolean dual, boolean isNightSkyWeapon) {
        KeyPose idle = dual ? KP_DUAL_IDLE : KP_1H_IDLE;
        switch (action) {
            // ================= 5-HIT KEYFRAMED DUAL-BLADES COMBO (0.0-0.2 ANTICIPATION -> 0.2-0.55 EXP STRIKE -> 0.55-1.0 BACK FOLLOW-THROUGH) =================
            case DUAL_1 -> {
                // Combo 1 (Right Diagonal Cleave): -85° right shoulder windup -> +35° diagonal down-left cleave + torso twist left (+22°)
                evalKeyframedDualCombo(p, scratch, prevEnd, idle, KP_DUAL_H1_WIND, KP_DUAL_H1_MID, KP_DUAL_H1_END,
                        alpha, 1.0F, 0.88F, 0.88F, true, false);
            }
            case DUAL_2 -> {
                // Combo 2 (Left Rising Cross-Slash): +48° low-left hip -> -62° upper-right diagonal rise as right flows to rear guard
                evalKeyframedDualCombo(p, scratch, prevEnd, KP_DUAL_H1_END, KP_DUAL_H2_WIND, KP_DUAL_H2_MID, KP_DUAL_H2_END,
                        alpha, 1.0F, 0.88F, 0.88F, false, true);
            }
            case DUAL_3 -> {
                // Combo 3 (Double Horizontal Scissor Cross): wide ±45° roll open -> simultaneous inward X-cross snap at chest level!
                evalKeyframedDualCombo(p, scratch, prevEnd, KP_DUAL_H2_END, KP_DUAL_H3_WIND, null, KP_DUAL_H3_CROSS,
                        alpha, 1.0F, 0.94F, 0.94F, true, true);
                if (alpha >= 0.20F && alpha < 0.70F) {
                    p.fovOffsetDeg = Mth.sin(((alpha - 0.20F) / 0.50F) * Mth.PI) * 3.0F;
                }
            }
            case DUAL_4 -> {
                // Combo 4 (Reverse-Grip Twin Uppercut): smooth mid-swing wrist grip flip (0° -> 180°) + upward twin launch & body extension!
                evalKeyframedDualCombo(p, scratch, prevEnd, KP_DUAL_H3_CROSS, KP_DUAL_H4_BACK_WIND, null, KP_DUAL_H4_BACK_END,
                        alpha, 1.0F, 0.94F, 0.94F, true, true);
                // Smoothly flip both wrist grips from standard (0°) to reverse-grip (+180°/-180°) across anticipation into strike
                float flipU = SmoothAnimMath.easeInOutCubic(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F));
                p.rightBladeYawDeg = Mth.lerp(flipU, 0.0F, +180.0F);
                p.leftBladeYawDeg  = Mth.lerp(flipU, 0.0F, -180.0F);
                if (alpha >= 0.20F && alpha < 0.68F) {
                    p.fovOffsetDeg = Mth.sin(((alpha - 0.20F) / 0.48F) * Mth.PI) * 3.2F;
                }
            }
            case DUAL_5 -> {
                // Combo 5 (360° Whirlwind Finisher): full 360° body yaw spin (easeInOutCubic) with both blades extended horizontally!
                applyKeyPose(p, KP_DUAL_H8_SPIN, 1.0F, 0.96F, 0.96F);
                if (alpha < 0.16F) {
                    float u = SmoothAnimMath.easeInOutCubic(alpha / 0.16F);
                    if (prevEnd != null) {
                        p.blendFrom(prevEnd, u);
                    } else {
                        applyKeyPose(scratch, KP_DUAL_H4_BACK_END, 1.0F, 0.94F, 0.94F);
                        p.blendFrom(scratch, u);
                    }
                    p.rootYawDeg = +18.0F * u;
                } else if (alpha < 0.86F) {
                    float spinU = (alpha - 0.16F) / 0.70F;
                    float spinEase = SmoothAnimMath.easeInOutCubic(spinU);
                    p.rootYawDeg = Mth.lerp(spinEase, +18.0F, -360.0F);
                    p.fovOffsetDeg = Mth.sin(spinU * Mth.PI) * 4.4F;
                } else {
                    p.rootYawDeg = 0.0F;
                }
                float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
                p.rightBladePitchDeg += tipLag * 9.0F;
                p.leftBladePitchDeg  += tipLag * 9.0F;
            }
            case DUAL_6 -> {
                // Hit 6: Shadow Crescent (Right — hip-twist wide horizontal arc)
                evalAnimeSlashPose(p, scratch, prevEnd, KP_DUAL_H5_SPIRAL_THRUST, KP_DUAL_H6_WIND, KP_DUAL_H6_END,
                        alpha, 1.0F, 0.92F, 0.92F, true, false);
            }
            case DUAL_7 -> {
                // Hit 7: Glacial Uppercut (Left — powerful upward cleave)
                evalAnimeSlashPose(p, scratch, prevEnd, KP_DUAL_H6_END, KP_DUAL_H7_DIP, KP_DUAL_H7_RISE,
                        alpha, 1.0F, 0.94F, 0.94F, false, true);
                if (alpha >= 0.22F && alpha < 0.68F) {
                    p.fovOffsetDeg = Mth.sin(((alpha - 0.22F) / 0.46F) * Mth.PI) * 2.8F;
                }
            }
            case DUAL_8 -> {
                // Hit 8: Dual Whirlwind (Both — full 360° spin AOE + giữ thế cuối để nối thẳng sang DUAL_9!)
                applyKeyPose(p, KP_DUAL_H8_SPIN, 1.0F, 0.94F, 0.94F);
                if (alpha < 0.18F) {
                    float toSpin = SmoothAnimMath.easeInOutCubic(alpha / 0.18F);
                    if (prevEnd != null) {
                        p.blendFrom(prevEnd, toSpin);
                    } else {
                        applyKeyPose(scratch, KP_DUAL_H7_RISE, 1.0F, 0.92F, 0.92F);
                        p.blendFrom(scratch, toSpin);
                    }
                    p.rootYawDeg = +16.0F * SmoothAnimMath.easeInQuad(alpha / 0.18F);
                } else if (alpha < 0.80F) {
                    float u = (alpha - 0.18F) / 0.62F;
                    p.rootYawDeg = Mth.lerp(SmoothAnimMath.easeOutExpo(u), +16.0F, -360.0F);
                    float spinEnv = Mth.sin(u * Mth.PI);
                    p.fovOffsetDeg = spinEnv * 3.8F;
                } else {
                    p.rootYawDeg = 0.0F;
                }
                float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
                p.rightBladePitchDeg += tipLag * 8.0F;
                p.leftBladePitchDeg  += tipLag * 8.0F;
            }
            case DUAL_9 -> {
                // Hit 9: Twin-Blade Thrust (Both — hips coil -> parallel thrust!)
                evalAnimeSlashPose(p, scratch, prevEnd, KP_DUAL_H8_SPIN, KP_DUAL_H9_COIL, KP_DUAL_H9_THRUST,
                        alpha, 1.0F, 0.96F, 0.96F, true, true);
                if (alpha < 0.22F) {
                    p.fovOffsetDeg = -2.2F * SmoothAnimMath.easeInQuad(alpha / 0.22F);
                } else if (alpha < 0.68F) {
                    float u = SmoothAnimMath.easeOutExpo((alpha - 0.22F) / 0.46F);
                    p.fovOffsetDeg = Mth.lerp(u, -2.2F, +4.2F);
                }
            }
            case DUAL_10 -> {
                // Hit 10: Eclipse Finisher (Both — hop + giant X-cross slam + ±1.2° camera roll + 7t blendOut!)
                if (alpha < 0.24F) {
                    float u = SmoothAnimMath.easeInOutCubic(alpha / 0.24F);
                    applyKeyPose(p, KP_DUAL_H10_HOP, 1.0F, 0.96F, 0.96F);
                    if (prevEnd != null) {
                        p.blendFrom(prevEnd, u);
                    } else {
                        applyKeyPose(scratch, KP_DUAL_H9_THRUST, 1.0F, 0.96F, 0.96F);
                        p.blendFrom(scratch, u);
                    }
                    p.fovOffsetDeg = -3.0F * u;
                } else {
                    float slamT = Mth.clamp((alpha - 0.24F) / 0.76F, 0.0F, 1.0F);
                    float curve = SmoothAnimMath.animeSlashCurve(0.22F + slamT * 0.78F);
                    float normC = (curve + 0.14F) / 1.14F; // 0..1.07..1.00
                    lerpKeyPoseUnclamped(p, KP_DUAL_H10_HOP, KP_DUAL_H10_XSLAM, normC, 1.0F, 0.98F, 0.98F);
                    float tipLag = SmoothAnimMath.animeBladeTipLag(0.22F + slamT * 0.78F);
                    p.rightBladePitchDeg += tipLag * 10.0F;
                    p.leftBladePitchDeg  += tipLag * 10.0F;
                    p.fovOffsetDeg = Mth.lerp(Mth.clamp(normC, 0.0F, 1.0F), -3.0F, +5.4F) * (1.0F - 0.6F * slamT);
                }
            }

            // ================= SOLO 5-HIT COMBO (4-STAGE ANIME CURVE + POSE-TO-POSE) =================
            case ATTACK_1 -> {
                // Night Sky Hit 1 (Slant 45°) | Blue Rose Hit 1 (Diagonal Sweep)
                KeyPose wind = dual ? KP_DUAL_H1_WIND : KP_1H_H1_WIND;
                KeyPose mid  = dual ? KP_DUAL_H1_MID  : KP_1H_H1_MID;
                KeyPose end  = dual ? KP_DUAL_H1_END  : KP_1H_H1_END;
                evalAnimeSlash3Pose(p, scratch, prevEnd, idle, wind, mid, end,
                        alpha, 1.0F, 0.88F, 0.88F, true, false);
            }
            case ATTACK_2 -> {
                if (!dual) {
                    // Night Sky Hit 2 (Horizontal trái -> phải) | Blue Rose Hit 2 (Reverse Backhand lật cổ tay)
                    KeyPose wind = isNightSkyWeapon ? KP_1H_NS_H2_WIND : KP_1H_BR_H2_WIND;
                    KeyPose end  = isNightSkyWeapon ? KP_1H_NS_H2_END  : KP_1H_BR_H2_END;
                    evalAnimeSlashPose(p, scratch, prevEnd, KP_1H_H1_END, wind, end,
                            alpha, 1.0F, 0.88F, 0.88F, true, false);
                } else {
                    evalAnimeSlash3Pose(p, scratch, prevEnd, KP_DUAL_H1_END, KP_DUAL_H2_WIND, KP_DUAL_H2_MID, KP_DUAL_H2_END,
                            alpha, 1.0F, 0.88F, 0.88F, false, true);
                }
            }
            case ATTACK_3 -> {
                if (!dual) {
                    if (isNightSkyWeapon) {
                        // Night Sky Hit 3 (Vertical Arc): Bổ thẳng đứng từ đỉnh đầu xuống dưới!
                        evalAnimeSlashPose(p, scratch, prevEnd, KP_1H_NS_H2_END, KP_1H_NS_H3_OVER, KP_1H_NS_H3_DOWN,
                                alpha, 1.0F, 0.94F, 0.94F, true, false);
                        if (alpha >= 0.22F && alpha < 0.68F) {
                            p.fovOffsetDeg = Mth.sin(((alpha - 0.22F) / 0.46F) * Mth.PI) * 3.0F;
                        }
                    } else {
                        // Blue Rose Hit 3 (Rising Crescent): Chém hất vòng cung từ dưới lên!
                        evalAnimeSlashPose(p, scratch, prevEnd, KP_1H_BR_H2_END, KP_1H_H2_DIP, KP_1H_H2_END,
                                alpha, 1.0F, 0.92F, 0.92F, true, false);
                        if (alpha >= 0.22F && alpha < 0.68F) {
                            p.fovOffsetDeg = Mth.sin(((alpha - 0.22F) / 0.46F) * Mth.PI) * 2.6F;
                        }
                    }
                } else {
                    evalAnimeSlashPose(p, scratch, prevEnd, KP_DUAL_H2_END, KP_DUAL_H3_WIND, KP_DUAL_H3_CROSS,
                            alpha, 1.0F, 0.92F, 0.92F, true, true);
                }
            }
            case ATTACK_4 -> {
                if (!dual) {
                    if (isNightSkyWeapon) {
                        // Night Sky Hit 4 (Rage Spike): Lao lướt đâm thẳng mũi kiếm!
                        evalAnimeSlashPose(p, scratch, prevEnd, KP_1H_NS_H3_DOWN, KP_1H_H3_COIL, KP_1H_H3_THRUST,
                                alpha, 1.0F, 0.96F, 0.96F, true, false);
                        if (alpha < 0.22F) {
                            p.fovOffsetDeg = -1.8F * SmoothAnimMath.easeInQuad(alpha / 0.22F);
                        } else if (alpha < 0.68F) {
                            p.fovOffsetDeg = Mth.lerp(SmoothAnimMath.easeOutExpo((alpha - 0.22F) / 0.46F), -1.8F, +3.6F);
                        }
                    } else {
                        // Blue Rose Hit 4 (Whirl Slash): Xoay nửa vòng thân quét ngang băng + giữ thế nối sang Hit 5!
                        applyKeyPose(p, KP_1H_BR_H4_WHIRL, 1.0F, 0.94F, 0.94F);
                        if (alpha < 0.18F) {
                            float toWhirl = SmoothAnimMath.easeInOutCubic(alpha / 0.18F);
                            if (prevEnd != null) {
                                p.blendFrom(prevEnd, toWhirl);
                            } else {
                                applyKeyPose(scratch, KP_1H_H2_END, 1.0F, 0.90F, 0.90F);
                                p.blendFrom(scratch, toWhirl);
                            }
                            p.rootYawDeg = +14.0F * SmoothAnimMath.easeInQuad(alpha / 0.18F);
                        } else if (alpha < 0.78F) {
                            float u = (alpha - 0.18F) / 0.60F;
                            p.rootYawDeg = Mth.lerp(SmoothAnimMath.easeOutExpo(u), +14.0F, -200.0F);
                            p.fovOffsetDeg = Mth.sin(u * Mth.PI) * 3.0F;
                        } else {
                            float u = SmoothAnimMath.easeInOutCubic((alpha - 0.78F) / 0.22F);
                            p.rootYawDeg = Mth.lerp(u, -200.0F, -360.0F);
                        }
                        p.rightBladePitchDeg += SmoothAnimMath.animeBladeTipLag(alpha) * 8.5F;
                    }
                } else {
                    evalAnimeSlashPose(p, scratch, prevEnd, KP_DUAL_H3_CROSS, KP_DUAL_H9_COIL, KP_DUAL_H9_THRUST,
                            alpha, 1.0F, 0.94F, 0.94F, true, true);
                }
            }
            case ATTACK_5 -> {
                if (!dual) {
                    if (isNightSkyWeapon) {
                        // Night Sky Hit 5 (Savage Fulcrum): Hất chéo ngược -> bổ chéo chữ X chốt hạ + +1.15° camera roll!
                        if (alpha < 0.42F) {
                            float u = alpha / 0.42F;
                            evalAnimeSlashPose(p, scratch, prevEnd, KP_1H_H3_THRUST, KP_1H_H2_DIP, KP_1H_H2_END,
                                    u, 1.0F, 0.94F, 0.94F, true, false);
                        } else {
                            float u = (alpha - 0.42F) / 0.58F;
                            float curve = SmoothAnimMath.animeSlashCurve(0.18F + u * 0.82F);
                            float normC = Mth.clamp((curve + 0.14F) / 1.14F, 0.0F, 1.08F);
                            lerpKeyPoseUnclamped(p, KP_1H_H1_WIND, KP_1H_H1_END, normC, 1.0F, 0.96F, 0.96F);
                            p.rightBladePitchDeg += SmoothAnimMath.animeBladeTipLag(0.18F + u * 0.82F) * 10.0F;
                            float env = u < 0.65F ? Mth.sin((u / 0.65F) * Mth.PI) : 0.0F;
                            p.fovOffsetDeg = env * 4.2F;
                        }
                    } else {
                        // Blue Rose Hit 5 (Glacial Pierce): Đâm xoáy băng chốt hạ + -1.10° camera roll!
                        evalAnimeSlashPose(p, scratch, prevEnd, KP_1H_BR_H4_WHIRL, KP_1H_H3_COIL, KP_1H_BR_H5_SPIRAL,
                                alpha, 1.0F, 0.96F, 0.96F, true, false);
                        if (alpha < 0.22F) {
                            p.fovOffsetDeg = -2.0F * SmoothAnimMath.easeInQuad(alpha / 0.22F);
                        } else if (alpha < 0.72F) {
                            float u = (alpha - 0.22F) / 0.50F;
                            float env = Mth.sin(u * Mth.PI);
                            p.fovOffsetDeg = Mth.lerp(SmoothAnimMath.easeOutExpo(u), -2.0F, +4.2F);
                            p.firstPersonCameraRollDeg = -1.10F * env;
                        }
                    }
                } else {
                    evalAnimeSlashPose(p, scratch, prevEnd, KP_DUAL_H9_THRUST, KP_DUAL_H10_HOP, KP_DUAL_H10_XSLAM,
                            alpha, 1.0F, 0.96F, 0.96F, true, true);
                    if (alpha >= 0.22F && alpha < 0.72F) {
                        p.firstPersonCameraRollDeg = +1.15F * Mth.sin(((alpha - 0.22F) / 0.50F) * Mth.PI);
                    }
                }
            }
            case DASH_THRUST -> {
                KeyPose coil   = dual ? KP_DUAL_H9_COIL   : KP_1H_H3_COIL;
                KeyPose thrust = dual ? KP_DUAL_H9_THRUST : KP_1H_H3_THRUST;
                evalAnimeSlashPose(p, scratch, prevEnd, idle, coil, thrust,
                        alpha, 1.0F, 0.94F, 0.94F, true, dual);
            }
            case AIR_SLASH -> {
                KeyPose start = dual ? KP_DUAL_H10_HOP   : KP_1H_H4_LEAP;
                KeyPose end   = dual ? KP_DUAL_H10_XSLAM : KP_1H_H4_SLAM;
                evalAnimeSlashPose(p, scratch, prevEnd, idle, start, end,
                        alpha, 1.0F, 0.94F, 0.94F, true, dual);
            }
            case CROUCH_UPPERCUT -> {
                KeyPose dip  = dual ? KP_DUAL_H7_DIP  : KP_1H_H2_DIP;
                KeyPose rise = dual ? KP_DUAL_H7_RISE : KP_1H_H2_END;
                evalAnimeSlashPose(p, scratch, prevEnd, idle, dip, rise,
                        alpha, 1.0F, 0.90F, 0.90F, true, dual);
            }

            // ================= SOLO & DUAL SKILLS (GIỮ NGUYÊN 100% POSE CẮM KIẾM [R] 16 TICKS!) =================
            case WEAPON_ART_1 -> {
                // Solo Skill 1: Vorpal Strike (piercing lunge) / Sonic Leap (leap cleave)
                if (alpha < 0.22F) {
                    float u = SmoothAnimMath.easeInOutCubic(alpha / 0.22F);
                    lerpKeyPose(p, idle, KP_1H_H3_COIL, u, 1.0F, 0.94F, 0.94F);
                    p.fovOffsetDeg = -2.4F * u;
                } else if (alpha < 0.56F) {
                    float u = SmoothAnimMath.easeOutExpo((alpha - 0.22F) / 0.34F);
                    lerpKeyPose(p, KP_1H_H3_COIL, KP_1H_H3_THRUST, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = Mth.lerp(u, -2.4F, +5.2F);
                } else {
                    applyKeyPose(p, KP_1H_H3_THRUST, 1.0F, 0.94F, 0.94F);
                    p.fovOffsetDeg = +4.0F * (1.0F - (alpha - 0.56F) / 0.44F);
                }
            }
            case WEAPON_ART_2 -> {
                // Solo Skill [R] (cho CẢ 2 KIẾM: Night Sky Expansion 26t & Blue Rose Bloom 30t):
                // Khóa chặt trong suốt 16 ticks đầu (Night Sky: 16/26 = 0.62F; Blue Rose: 16/30 = 0.54F)
                // ở tư thế hai tay nắm chặt chuôi cắm thẳng đứng thanh kiếm ngập nhẹ vào tâm vòng ấn,
                // sau đó nội suy mượt về pose đứng chữ V ngược!
                float plungeEnd = 0.06F;
                float holdEnd   = isNightSkyWeapon ? 0.62F : 0.54F;
                if (alpha < plungeEnd) {
                    float u = SmoothAnimMath.easeOutQuart(alpha / plungeEnd);
                    lerpKeyPose(p, idle, KP_1H_PLUNGE_PLANT, u, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = +3.2F * u;
                } else if (alpha < holdEnd) {
                    applyKeyPose(p, KP_1H_PLUNGE_PLANT, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = +3.2F * (1.0F - (alpha - plungeEnd) / (holdEnd - plungeEnd));
                } else {
                    float u = SmoothAnimMath.easeInOutCubic((alpha - holdEnd) / (1.0F - holdEnd));
                    lerpKeyPose(p, KP_1H_PLUNGE_PLANT, idle, u, 1.0F, 0.92F, 0.92F);
                    p.fovOffsetDeg = 0.0F;
                }
            }
            case PARRY_DEFLECT -> {
                // Solo Perfect Parry: Gạt hất mũi vũ khí địch lên trên -> chém phản công Riposte Slash!
                // Dual Perfect Parry (Asymmetric Deflect): Tay phải Night Sky gạt văng -> tay trái Blue Rose đâm xoáy phản kích!
                KeyPose guard = dual ? KP_DUAL_FRONT_GUARD : KP_1H_FRONT_GUARD;
                KeyPose beat1 = dual ? KP_DUAL_PARRY_BEAT1 : KP_1H_PARRY_BEAT1;
                KeyPose beat2 = dual ? KP_DUAL_H5_SPIRAL_THRUST : KP_1H_PARRY_BEAT2;
                if (alpha < 0.34F) {
                    float u = SmoothAnimMath.easeOutExpo(alpha / 0.34F);
                    lerpKeyPose(p, guard, beat1, u, 1.0F, 0.96F, 0.96F);
                } else if (alpha < 0.72F) {
                    float u = SmoothAnimMath.easeOutExpo((alpha - 0.34F) / 0.38F);
                    lerpKeyPose(p, beat1, beat2, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = Mth.sin(u * Mth.PI) * 3.4F;
                } else {
                    lerpKeyPose(p, beat2, idle, SmoothAnimMath.easeInOutCubic((alpha - 0.72F) / 0.28F), 1.0F, 0.90F, 0.90F);
                }
            }
            case SHEATHE -> {
                KeyPose p1 = dual ? KP_DUAL_SHEATHE_P1 : KP_SHEATHE_P1;
                if (alpha < 0.33F) lerpKeyPose(p, idle, p1, SmoothAnimMath.easeInOutCubic(alpha / 0.33F), 1.0F, 0.90F, 0.90F);
                else if (alpha < 0.76F) lerpKeyPose(p, p1, KP_SHEATHE_P2, SmoothAnimMath.smootherstep((alpha - 0.33F) / 0.43F), 1.0F, 0.90F, 0.90F);
                else lerpKeyPose(p, KP_SHEATHE_P2, KP_SHEATHED_IDLE, SmoothAnimMath.smootherstep((alpha - 0.76F) / 0.24F), 1.0F, 0.90F, 0.90F);
            }
            case UNSHEATHE -> {
                KeyPose p1 = dual ? KP_DUAL_SHEATHE_P1 : KP_SHEATHE_P1;
                if (alpha < 0.30F) lerpKeyPose(p, KP_SHEATHED_IDLE, KP_SHEATHE_P2, SmoothAnimMath.easeInOutCubic(alpha / 0.30F), 1.0F, 0.90F, 0.90F);
                else if (alpha < 0.64F) lerpKeyPose(p, KP_SHEATHE_P2, p1, SmoothAnimMath.easeOutExpo((alpha - 0.30F) / 0.34F), 1.0F, 0.92F, 0.92F);
                else lerpKeyPose(p, p1, idle, SmoothAnimMath.easeOutBack((alpha - 0.64F) / 0.36F), 1.0F, 0.90F, 0.90F);
            }
            case DOUBLE_CIRCULAR -> {
                // Song Luân Trảm (8 ticks): Nghiêng thân chồm tới (+0.38F), xoay tròn 360° mượt bằng easeOutQuart,
                // 2 tay sải rộng lệch góc cao-thấp kèm độ trễ quán tính mũi kiếm, sau tick 8 tự cross-fade 3t về Idle!
                float spinU = Mth.clamp(alpha / 0.82F, 0.0F, 1.0F);
                float spinEase = SmoothAnimMath.easeOutQuart(spinU);
                lerpKeyPose(p, KP_DUAL_CIRCULAR_START, KP_DUAL_CIRCULAR_END, spinEase, 1.0F, 0.96F, 0.96F);
                p.bodyX = +0.38F;
                p.rootYawDeg = -360.0F * spinEase;
                // Độ trễ quán tính mũi kiếm theo tốc độ góc xoay (lệch pha cao-thấp sắc nét!)
                float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
                p.rightBladePitchDeg += tipLag * 12.0F;
                p.rightBladeRollDeg  -= tipLag * 6.0F;
                p.leftBladePitchDeg  += tipLag * 12.0F;
                p.leftBladeRollDeg   += tipLag * 6.0F;
                float env = Mth.sin(spinU * Mth.PI);
                p.fovOffsetDeg = env * 4.2F;
                p.firstPersonCameraRollDeg = -0.95F * env;
            }
            case STARBURST_STREAM -> {
                // Tinh Bộc Lưu — 18 ticks (0-2t lao áp sát + 2-15t chuỗi 8 góc chém bất quy tắc lặp siêu tốc + 15-18t X-Cross easeOutBack 1.06!)
                if (alpha < 0.111F) {
                    // Pha 1 (Ticks 0 - 2): Lao áp sát cực thấp khí động học!
                    float u = SmoothAnimMath.easeOutQuart(alpha / 0.111F);
                    lerpKeyPose(p, idle, KP_DUAL_DASH_LUNGE, u, 1.0F, 0.94F, 0.94F);
                    p.fovOffsetDeg = +3.2F * u;
                } else if (alpha < 0.833F) {
                    // Pha 2 (Ticks 2 - 15 — 13 ticks tung đủ 15 nhịp đan chéo bất quy tắc 8 góc, body.yRot dao động -0.42F..+0.42F!)
                    float scaled = ((alpha - 0.111F) / 0.722F) * 15.0F;
                    int beat = Math.min(14, (int) scaled);
                    float bt = Mth.clamp(scaled - beat, 0.0F, 1.0F);
                    evalDualFlurryBeat(p, beat, bt, 1.0F);
                    p.fovOffsetDeg = 1.8F + 1.8F * Mth.sin(bt * Mth.PI);
                } else {
                    // Pha 3 (Ticks 15 - 18 — Hit 16): Chồm thân +0.28F đẩy 2 tay bắt chéo chữ X với easeOutBack(1.06)!
                    float u = Mth.clamp((alpha - 0.833F) / 0.167F, 0.0F, 1.0F);
                    float bounce = SmoothAnimMath.easeOutBack(Mth.clamp(u / 0.55F, 0.0F, 1.0F), 1.06F);
                    lerpKeyPoseUnclamped(p, KP_DUAL_X_FINISHER_PREP, KP_DUAL_X_FINISHER, bounce, 1.0F, 0.98F, 0.98F);
                    p.bodyX = Mth.lerp(Mth.clamp(bounce, 0.0F, 1.0F), +0.16F, +0.28F);
                    float tipLag = SmoothAnimMath.animeBladeTipLag(Mth.clamp(u / 0.75F, 0.0F, 1.0F));
                    p.rightBladePitchDeg += tipLag * 9.0F;
                    p.leftBladePitchDeg  += tipLag * 9.0F;
                    float impactEnv = u < 0.65F ? Mth.sin((u / 0.65F) * Mth.PI) : 0.0F;
                    p.fovOffsetDeg = +5.6F * impactEnv;
                    p.firstPersonCameraRollDeg = +1.20F * impactEnv;
                }
            }
            case THE_ECLIPSE -> {
                // Nhật Thực (The Eclipse) — 22 ticks (0-2t lao + 2-20t 26 liên trảm 8 góc bất quy tắc + 20-22t Bổ Chéo Kép easeOutBack 1.06!)
                if (alpha < 0.091F) {
                    float u = SmoothAnimMath.easeOutQuart(alpha / 0.091F);
                    lerpKeyPose(p, idle, KP_DUAL_DASH_LUNGE, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = +3.6F * u;
                } else if (alpha < 0.909F) {
                    float scaled = ((alpha - 0.091F) / 0.818F) * 26.0F;
                    int beat = Math.min(25, (int) scaled);
                    float bt = Mth.clamp(scaled - beat, 0.0F, 1.0F);
                    evalDualFlurryBeat(p, beat, bt, 1.05F);
                    p.fovOffsetDeg = 2.4F + 2.0F * Mth.sin(bt * Mth.PI);
                } else {
                    // Ticks 20 - 22 (Hit 27): Chồm thân +0.28F đẩy 2 tay bắt chéo chữ X kép với easeOutBack(1.06)!
                    float u = Mth.clamp((alpha - 0.909F) / 0.091F, 0.0F, 1.0F);
                    float bounce = SmoothAnimMath.easeOutBack(Mth.clamp(u / 0.58F, 0.0F, 1.0F), 1.06F);
                    lerpKeyPoseUnclamped(p, KP_DUAL_X_FINISHER_PREP, KP_DUAL_X_FINISHER, bounce, 1.0F, 0.98F, 0.98F);
                    p.bodyX = Mth.lerp(Mth.clamp(bounce, 0.0F, 1.0F), +0.16F, +0.28F);
                    float tipLag = SmoothAnimMath.animeBladeTipLag(Mth.clamp(u / 0.78F, 0.0F, 1.0F));
                    p.rightBladePitchDeg += tipLag * 10.0F;
                    p.leftBladePitchDeg  += tipLag * 10.0F;
                    float impactEnv = u < 0.70F ? Mth.sin((u / 0.70F) * Mth.PI) : 0.0F;
                    p.fovOffsetDeg = +6.6F * impactEnv;
                    p.firstPersonCameraRollDeg = -1.20F * impactEnv;
                }
            }
        }
    }

    /**
     * Chuỗi 8 góc chém bất quy tắc siêu tốc cho **Starburst Stream (18t)** & **The Eclipse (22t)**:
     * - Nội suy liên tục theo `bt` (`exactTime = currentTick + partialTick`), không nhảy bước tick nguyên!
     * - Xoay vặn thân trên `body.yRot` dao động nhanh trong `[-0.42F .. +0.42F]` theo từng nhịp kiếm
     *   (kèm Counter-Rotation đầu `0.90F` & Shoulder Pivot Sync tại `HumanoidModelMixin`).
     */
    private static void evalDualFlurryBeat(FullBodyPose p, int beat, float bt, float twistScale) {
        float e = SmoothAnimMath.easeOutExpo(bt);
        float maxTwist = Mth.clamp(0.42F * twistScale, 0.38F, 0.42F);
        switch (beat & 7) {
            case 0 -> {
                // Góc 1: Chém chéo cao phải -> dưới trái
                lerpKeyPose(p, KP_DUAL_H1_WIND, KP_DUAL_H1_END, e, 1.0F, 0.96F, 0.96F);
                p.bodyY = Mth.lerp(e, +maxTwist, -maxTwist);
            }
            case 1 -> {
                // Góc 2: Quét ngang trái -> phải
                lerpKeyPose(p, KP_DUAL_H2_WIND, KP_DUAL_H2_END, e, 1.0F, 0.96F, 0.96F);
                p.bodyY = Mth.lerp(e, -maxTwist, +maxTwist);
            }
            case 2 -> {
                // Góc 3: Hất ngược cổ tay phải (Reverse Backhand)
                lerpKeyPose(p, KP_DUAL_H4_BACK_WIND, KP_DUAL_H4_BACK_END, e, 1.0F, 0.96F, 0.96F);
                p.bodyY = Mth.lerp(e, -maxTwist * 0.95F, +maxTwist);
            }
            case 3 -> {
                // Góc 4: Đâm xoáy băng tay trái
                lerpKeyPose(p, KP_DUAL_H5_SPIRAL_COIL, KP_DUAL_H5_SPIRAL_THRUST, e, 1.0F, 0.96F, 0.96F);
                p.bodyY = Mth.lerp(e, -maxTwist * 0.90F, +maxTwist * 0.92F);
            }
            case 4 -> {
                // Góc 5: Cắt chữ X kép trước ngực
                lerpKeyPose(p, KP_DUAL_H3_WIND, KP_DUAL_H3_CROSS, e, 1.0F, 0.98F, 0.98F);
                p.bodyX = Mth.lerp(e, +0.12F, +0.24F);
                p.bodyY = Mth.lerp(e, +maxTwist * 0.55F, -maxTwist * 0.55F);
            }
            case 5 -> {
                // Góc 6: Vung vòng cung ngang cực rộng tay phải
                lerpKeyPose(p, KP_DUAL_H6_WIND, KP_DUAL_H6_END, e, 1.0F, 0.96F, 0.96F);
                p.bodyY = Mth.lerp(e, +maxTwist, -maxTwist);
            }
            case 6 -> {
                // Góc 7: Hất ngược tay trái từ dưới lên cao (Glacial Uppercut)
                lerpKeyPose(p, KP_DUAL_H7_DIP, KP_DUAL_H7_RISE, e, 1.0F, 0.96F, 0.96F);
                p.bodyY = Mth.lerp(e, +maxTwist * 0.90F, -maxTwist);
            }
            default -> {
                // Góc 8: Cắt kéo bất đối xứng (Phải bổ cao-trái, Trái hất thấp-phải!)
                lerpKeyPose(p, KP_DUAL_SCISSOR_A, KP_DUAL_SCISSOR_B, e, 1.0F, 0.98F, 0.98F);
                p.bodyY = Mth.lerp(e, -maxTwist, +maxTwist);
            }
        }
        float tipLag = SmoothAnimMath.animeBladeTipLag(bt);
        p.rightBladePitchDeg += tipLag * 9.5F;
        p.leftBladePitchDeg  += tipLag * 9.5F;
    }

    public static void fillHipScabbardTransform(
            @Nullable NightSkyActionType action,
            float actionAlpha,
            float sheatheBlend,
            float sprintBlend,
            float crouchBlend,
            float walkSpeed,
            boolean rightHipMirror,
            float[] out7
    ) {
        float tx = +0.295F, ty = +0.656F, tz = -0.055F;
        float rx = 56.0F, ry = +10.0F, rz = -8.0F;
        float slidePx = 0.0F;

        if (rightHipMirror) {
            tx = -tx;
            ry = -ry;
            rz = -rz;
        }
        out7[0] = tx;
        out7[1] = ty;
        out7[2] = tz;
        out7[3] = rx;
        out7[4] = ry;
        out7[5] = rz;
        out7[6] = slidePx;
    }

    /**
     * Smooth Walk/Strafe Blending:
     * Retains 70% of the asymmetric dual-blade combat guard + 30% natural counter-phase shoulder sway
     * synchronized cleanly with leg stride (`limbSwing`) without reverting to stiff vanilla swings!
     */
    private static void fillDrawnWalkPose(FullBodyPose p, boolean dual, float limbSwing, float walkAmp) {
        applyKeyPose(p, dual ? KP_DUAL_IDLE : KP_1H_IDLE, 1.0F, 0.0F, 0.0F);
        float amp = Mth.clamp(walkAmp, 0.0F, 1.0F);
        float step = Mth.cos(limbSwing * 0.6662F) * amp;
        p.rootTranslateY = -0.042F - Math.abs(step) * 0.012F;
        p.bodyX = (+8.5F + 2.5F * amp) * D;
        p.bodyY = (-12.0F * D) + step * (5.0F * D);
        if (dual) {
            // 70% asymmetric guard retention + 30% natural stride counter-sway
            p.rightArmX = (-42.0F * D) * 0.70F + (-42.0F * D * 0.30F) + step * (11.0F * D);
            p.rightArmZ = (+14.0F * D) + Math.abs(step) * (2.5F * D);
            p.leftArmX  = (-20.0F * D) * 0.70F + (-20.0F * D * 0.30F) - step * (11.0F * D);
            p.leftArmZ  = (-28.0F * D) - Math.abs(step) * (2.5F * D);
        } else {
            p.leftArmX = (+16.0F * D) + 0.24F * step;
        }
    }

    /**
     * Aerodynamic Ninja / Dual-Blade Sprint (6-tick smooth lerp):
     * - Low-drag forward lean (`body.pitch = +18°`), sweeping both arms backward-outward
     *   (`rightArm.pitch = +32°, roll = +22°`; `leftArm.pitch = +36°, roll = -24°`)
     *   with wrist angles adjusted so both blades trail sleekly behind the player's hips!
     */
    private static void fillDrawnSprintPose(FullBodyPose p, boolean dual, float limbSwing) {
        p.reset();
        float stepCos = Mth.cos(limbSwing * 0.6662F);
        float stepBob = Mth.sin(limbSwing * 1.3324F);

        p.rootTranslateY = -0.0650F - Math.abs(stepCos) * 0.012F;
        p.bodyX = +18.0F * D + stepBob * (1.2F * D);
        p.bodyY = stepCos * (3.5F * D);
        p.headAddX = 0.0F;
        p.headAddY = 0.0F;
        p.headAddZ = 0.0F;

        if (!dual) {
            p.rightArmX = +32.0F * D + stepCos * (4.0F * D);
            p.rightArmY = -10.0F * D;
            p.rightArmZ = +22.0F * D;
            p.rightElbowX = -16.0F * D;
            p.rightArmPosZ = +0.35F;
            p.rightBladePitchDeg = KIRITO_SPRINT_BLADE_R_P;
            p.rightBladeRollDeg = KIRITO_SPRINT_BLADE_R;
            p.rightBladeYawDeg = -8.0F;

            p.leftArmX = -20.0F * D - stepCos * (14.0F * D);
            p.leftArmY = +10.0F * D;
            p.leftArmZ = -20.0F * D;
            p.leftElbowX = -26.0F * D;
            p.leftArmPosZ = -0.15F;
            p.fovOffsetDeg = 1.6F;
            return;
        }

        // Dual-Wield Aerodynamic Sprint: sleek backward-trailing blades behind hips!
        p.rightArmX = +32.0F * D + stepCos * (3.5F * D);
        p.rightArmY = -10.0F * D;
        p.rightArmZ = +22.0F * D;
        p.rightElbowX = -16.0F * D;
        p.rightArmPosZ = +0.36F;
        p.rightBladePitchDeg = KIRITO_SPRINT_BLADE_R_P;
        p.rightBladeRollDeg = KIRITO_SPRINT_BLADE_R;
        p.rightBladeYawDeg = -8.0F;

        p.leftArmX = +36.0F * D - stepCos * (3.5F * D);
        p.leftArmY = +10.0F * D;
        p.leftArmZ = -24.0F * D;
        p.leftElbowX = -16.0F * D;
        p.leftArmPosZ = +0.36F;
        p.leftBladePitchDeg = KIRITO_SPRINT_BLADE_L_P;
        p.leftBladeRollDeg = -KIRITO_SPRINT_BLADE_R;
        p.leftBladeYawDeg = +8.0F;
        p.fovOffsetDeg = 2.4F;
    }

    private static void fillSheathedRunPose(FullBodyPose p, boolean dual) {
        p.reset();
        p.armWeight = 0.0F;
        p.legWeight = 0.0F;
        p.elbowWeight = 1.0F;
        p.kneeWeight = 0.0F;
        p.bodyX = +0.28F;
        p.rightElbowX = -20.0F * D;
        p.leftElbowX = -20.0F * D;
    }

    private static void fillCrouchPose(FullBodyPose p, boolean drawn, boolean dual) {
        if (!drawn) {
            fillSheathedRunPose(p, dual);
            p.legWeight = 1.0F;
            p.kneeWeight = 0.0F;
            p.rightLegX = +0.140F;
            p.leftLegX = -0.140F;
            p.rightLegZ = +0.10F;
            p.leftLegZ = -0.10F;
            return;
        }
        applyKeyPose(p, dual ? KP_DUAL_IDLE : KP_1H_IDLE, 1.0F, 0.85F, 1.0F);
        p.rootTranslateY = 0.0F;
        p.bodyX = +0.070F;
        p.bodyY = 0.0F;
        p.bodyZ = 0.0F;
        p.rightLegX = -0.436F;
        p.leftLegX = +0.436F;
        p.rightLegZ = +0.10F;
        p.leftLegZ = -0.10F;
        p.rightKneeX = +0.34F;
        p.leftKneeX = +0.26F;
    }

    private static void applyKeyPose(FullBodyPose p, KeyPose k, float elbowW, float kneeW, float legW) {
        p.reset();
        p.armWeight = 1.0F;
        p.legWeight = legW;
        p.elbowWeight = elbowW;
        p.kneeWeight = kneeW;

        p.rootTranslateY = k.rootY;
        p.bodyX = k.bodyX;
        p.bodyY = k.bodyY;
        p.bodyZ = k.bodyZ;
        p.headAddX = k.headX;
        p.headAddY = k.headY;

        p.rightLegX = k.rLegX;
        p.rightLegY = k.rLegY;
        p.rightLegZ = k.rLegZ;
        p.rightKneeX = k.rKneeX;
        p.rightLegPosY = k.rLegPosY;
        p.rightLegPosZ = k.rLegPosZ;

        p.leftLegX = k.lLegX;
        p.leftLegY = k.lLegY;
        p.leftLegZ = k.lLegZ;
        p.leftKneeX = k.lKneeX;
        p.leftLegPosY = k.lLegPosY;
        p.leftLegPosZ = k.lLegPosZ;

        p.rightArmX = k.rArmX;
        p.rightArmY = k.rArmY;
        p.rightArmZ = k.rArmZ;
        p.rightElbowX = k.rElbX;
        p.rightElbowZ = k.rElbZ;
        p.rightArmPosX = k.rPosX;
        p.rightArmPosY = k.rPosY;
        p.rightArmPosZ = k.rPosZ;

        p.leftArmX = k.lArmX;
        p.leftArmY = k.lArmY;
        p.leftArmZ = k.lArmZ;
        p.leftElbowX = k.lElbX;
        p.leftElbowZ = k.lElbZ;
        p.leftArmPosX = k.lPosX;
        p.leftArmPosY = k.lPosY;
        p.leftArmPosZ = k.lPosZ;

        p.rightBladePitchDeg = k.rBladeP;
        p.rightBladeRollDeg = k.rBladeR;
        p.rightBladeYawDeg = k.rBladeY;
        p.rightBladeOffX = k.rBladeOffX;
        p.rightBladeOffY = k.rBladeOffY;
        p.rightBladeOffZ = k.rBladeOffZ;

        p.leftBladePitchDeg = k.lBladeP;
        p.leftBladeRollDeg = k.lBladeR;
        p.leftBladeYawDeg = k.lBladeY;
        p.leftBladeOffX = k.lBladeOffX;
        p.leftBladeOffY = k.lBladeOffY;
        p.leftBladeOffZ = k.lBladeOffZ;
    }

    private static void lerpKeyPose(FullBodyPose p, KeyPose a, KeyPose b, float t,
                                    float elbowW, float kneeW, float legW) {
        p.reset();
        p.armWeight = 1.0F;
        p.legWeight = legW;
        p.elbowWeight = elbowW;
        p.kneeWeight = kneeW;

        p.rootTranslateY = Mth.lerp(t, a.rootY, b.rootY);
        p.bodyX = Mth.lerp(t, a.bodyX, b.bodyX);
        p.bodyY = Mth.lerp(t, a.bodyY, b.bodyY);
        p.bodyZ = Mth.lerp(t, a.bodyZ, b.bodyZ);
        p.headAddX = Mth.lerp(t, a.headX, b.headX);
        p.headAddY = Mth.lerp(t, a.headY, b.headY);

        p.rightLegX = Mth.lerp(t, a.rLegX, b.rLegX);
        p.rightLegY = Mth.lerp(t, a.rLegY, b.rLegY);
        p.rightLegZ = Mth.lerp(t, a.rLegZ, b.rLegZ);
        p.rightKneeX = Mth.lerp(t, a.rKneeX, b.rKneeX);
        p.rightLegPosY = Mth.lerp(t, a.rLegPosY, b.rLegPosY);
        p.rightLegPosZ = Mth.lerp(t, a.rLegPosZ, b.rLegPosZ);

        p.leftLegX = Mth.lerp(t, a.lLegX, b.lLegX);
        p.leftLegY = Mth.lerp(t, a.lLegY, b.lLegY);
        p.leftLegZ = Mth.lerp(t, a.lLegZ, b.lLegZ);
        p.leftKneeX = Mth.lerp(t, a.lKneeX, b.lKneeX);
        p.leftLegPosY = Mth.lerp(t, a.lLegPosY, b.lLegPosY);
        p.leftLegPosZ = Mth.lerp(t, a.lLegPosZ, b.lLegPosZ);

        p.rightArmX = Mth.lerp(t, a.rArmX, b.rArmX);
        p.rightArmY = Mth.lerp(t, a.rArmY, b.rArmY);
        p.rightArmZ = Mth.lerp(t, a.rArmZ, b.rArmZ);
        p.rightElbowX = Mth.lerp(t, a.rElbX, b.rElbX);
        p.rightElbowZ = Mth.lerp(t, a.rElbZ, b.rElbZ);
        p.rightArmPosX = Mth.lerp(t, a.rPosX, b.rPosX);
        p.rightArmPosY = Mth.lerp(t, a.rPosY, b.rPosY);
        p.rightArmPosZ = Mth.lerp(t, a.rPosZ, b.rPosZ);

        p.leftArmX = Mth.lerp(t, a.lArmX, b.lArmX);
        p.leftArmY = Mth.lerp(t, a.lArmY, b.lArmY);
        p.leftArmZ = Mth.lerp(t, a.lArmZ, b.lArmZ);
        p.leftElbowX = Mth.lerp(t, a.lElbX, b.lElbX);
        p.leftElbowZ = Mth.lerp(t, a.lElbZ, b.lElbZ);
        p.leftArmPosX = Mth.lerp(t, a.lPosX, b.lPosX);
        p.leftArmPosY = Mth.lerp(t, a.lPosY, b.lPosY);
        p.leftArmPosZ = Mth.lerp(t, a.lPosZ, b.lPosZ);

        p.rightBladePitchDeg = Mth.rotLerp(t, a.rBladeP, b.rBladeP);
        p.rightBladeRollDeg = Mth.rotLerp(t, a.rBladeR, b.rBladeR);
        p.rightBladeYawDeg = Mth.rotLerp(t, a.rBladeY, b.rBladeY);
        p.rightBladeOffX = Mth.lerp(t, a.rBladeOffX, b.rBladeOffX);
        p.rightBladeOffY = Mth.lerp(t, a.rBladeOffY, b.rBladeOffY);
        p.rightBladeOffZ = Mth.lerp(t, a.rBladeOffZ, b.rBladeOffZ);

        p.leftBladePitchDeg = Mth.rotLerp(t, a.lBladeP, b.lBladeP);
        p.leftBladeRollDeg = Mth.rotLerp(t, a.lBladeR, b.lBladeR);
        p.leftBladeYawDeg = Mth.rotLerp(t, a.lBladeY, b.lBladeY);
        p.leftBladeOffX = Mth.lerp(t, a.lBladeOffX, b.lBladeOffX);
        p.leftBladeOffY = Mth.lerp(t, a.lBladeOffY, b.lBladeOffY);
        p.leftBladeOffZ = Mth.lerp(t, a.lBladeOffZ, b.lBladeOffZ);
    }

    /** Nội suy KHÔNG kẹp [0..1] cho đường cong lực anime 4 giai đoạn (lấy đà -0.14 -> vẩy lố +1.08 -> giữ +1.00). */
    private static void lerpKeyPoseUnclamped(FullBodyPose p, KeyPose a, KeyPose b, float t,
                                             float elbowW, float kneeW, float legW) {
        p.reset();
        p.armWeight = 1.0F;
        p.legWeight = legW;
        p.elbowWeight = elbowW;
        p.kneeWeight = kneeW;

        p.rootTranslateY = SmoothAnimMath.lerpUnclamped(t, a.rootY, b.rootY);
        p.bodyX = SmoothAnimMath.lerpUnclamped(t, a.bodyX, b.bodyX);
        p.bodyY = SmoothAnimMath.lerpUnclamped(t, a.bodyY, b.bodyY);
        p.bodyZ = SmoothAnimMath.lerpUnclamped(t, a.bodyZ, b.bodyZ);
        p.headAddX = SmoothAnimMath.lerpUnclamped(t, a.headX, b.headX);
        p.headAddY = SmoothAnimMath.lerpUnclamped(t, a.headY, b.headY);

        p.rightLegX = SmoothAnimMath.lerpUnclamped(t, a.rLegX, b.rLegX);
        p.rightLegY = SmoothAnimMath.lerpUnclamped(t, a.rLegY, b.rLegY);
        p.rightLegZ = SmoothAnimMath.lerpUnclamped(t, a.rLegZ, b.rLegZ);
        p.rightKneeX = SmoothAnimMath.lerpUnclamped(t, a.rKneeX, b.rKneeX);
        p.rightLegPosY = SmoothAnimMath.lerpUnclamped(t, a.rLegPosY, b.rLegPosY);
        p.rightLegPosZ = SmoothAnimMath.lerpUnclamped(t, a.rLegPosZ, b.rLegPosZ);

        p.leftLegX = SmoothAnimMath.lerpUnclamped(t, a.lLegX, b.lLegX);
        p.leftLegY = SmoothAnimMath.lerpUnclamped(t, a.lLegY, b.lLegY);
        p.leftLegZ = SmoothAnimMath.lerpUnclamped(t, a.lLegZ, b.lLegZ);
        p.leftKneeX = SmoothAnimMath.lerpUnclamped(t, a.lKneeX, b.lKneeX);
        p.leftLegPosY = SmoothAnimMath.lerpUnclamped(t, a.lLegPosY, b.lLegPosY);
        p.leftLegPosZ = SmoothAnimMath.lerpUnclamped(t, a.lLegPosZ, b.lLegPosZ);

        p.rightArmX = SmoothAnimMath.lerpUnclamped(t, a.rArmX, b.rArmX);
        p.rightArmY = SmoothAnimMath.lerpUnclamped(t, a.rArmY, b.rArmY);
        p.rightArmZ = SmoothAnimMath.lerpUnclamped(t, a.rArmZ, b.rArmZ);
        p.rightElbowX = SmoothAnimMath.lerpUnclamped(t, a.rElbX, b.rElbX);
        p.rightElbowZ = SmoothAnimMath.lerpUnclamped(t, a.rElbZ, b.rElbZ);
        p.rightArmPosX = SmoothAnimMath.lerpUnclamped(t, a.rPosX, b.rPosX);
        p.rightArmPosY = SmoothAnimMath.lerpUnclamped(t, a.rPosY, b.rPosY);
        p.rightArmPosZ = SmoothAnimMath.lerpUnclamped(t, a.rPosZ, b.rPosZ);

        p.leftArmX = SmoothAnimMath.lerpUnclamped(t, a.lArmX, b.lArmX);
        p.leftArmY = SmoothAnimMath.lerpUnclamped(t, a.lArmY, b.lArmY);
        p.leftArmZ = SmoothAnimMath.lerpUnclamped(t, a.lArmZ, b.lArmZ);
        p.leftElbowX = SmoothAnimMath.lerpUnclamped(t, a.lElbX, b.lElbX);
        p.leftElbowZ = SmoothAnimMath.lerpUnclamped(t, a.lElbZ, b.lElbZ);
        p.leftArmPosX = SmoothAnimMath.lerpUnclamped(t, a.lPosX, b.lPosX);
        p.leftArmPosY = SmoothAnimMath.lerpUnclamped(t, a.lPosY, b.lPosY);
        p.leftArmPosZ = SmoothAnimMath.lerpUnclamped(t, a.lPosZ, b.lPosZ);

        p.rightBladePitchDeg = SmoothAnimMath.rotLerpUnclamped(t, a.rBladeP, b.rBladeP);
        p.rightBladeRollDeg = SmoothAnimMath.rotLerpUnclamped(t, a.rBladeR, b.rBladeR);
        p.rightBladeYawDeg = SmoothAnimMath.rotLerpUnclamped(t, a.rBladeY, b.rBladeY);
        p.rightBladeOffX = SmoothAnimMath.lerpUnclamped(t, a.rBladeOffX, b.rBladeOffX);
        p.rightBladeOffY = SmoothAnimMath.lerpUnclamped(t, a.rBladeOffY, b.rBladeOffY);
        p.rightBladeOffZ = SmoothAnimMath.lerpUnclamped(t, a.rBladeOffZ, b.rBladeOffZ);

        p.leftBladePitchDeg = SmoothAnimMath.rotLerpUnclamped(t, a.lBladeP, b.lBladeP);
        p.leftBladeRollDeg = SmoothAnimMath.rotLerpUnclamped(t, a.lBladeR, b.lBladeR);
        p.leftBladeYawDeg = SmoothAnimMath.rotLerpUnclamped(t, a.lBladeY, b.lBladeY);
        p.leftBladeOffX = SmoothAnimMath.lerpUnclamped(t, a.lBladeOffX, b.lBladeOffX);
        p.leftBladeOffY = SmoothAnimMath.lerpUnclamped(t, a.lBladeOffY, b.lBladeOffY);
        p.leftBladeOffZ = SmoothAnimMath.lerpUnclamped(t, a.lBladeOffZ, b.lBladeOffZ);
    }
}

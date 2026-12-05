package com.abyssalrpg.client.anim.nightsky;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.jetbrains.annotations.Nullable;

/**
 * Hệ thống Rig Animation Toàn Thân 2 Khớp (Khuỷu tay + Đầu gối) theo chuẩn **Excalibur Royal Swordplay**,
 * thiết kế riêng cho **cầm kiếm 1 tay (1H)** và tự động kích hoạt **Song Kiếm (Dual-Wield)** khi tay phụ cầm kiếm thứ 2:
 * - **Chế độ 1 tay (`!dualWield`):** Tay phải thực hiện trọn vẹn bộ kiếm thuật Excalibur (Combat Idle 42°, Noble Sprint,
 *   Front Guard 45°, Overhead Guard `Pitch < -30°`, Royal Parry Counter 2 nhịp, 3-Phase Sheathe/Unsheathe vào vỏ hông trái,
 *   Combo 5 nhịp + 360° Golden Crescent Art 1 + Starburst Cleave Art 2), trong khi tay trái hoàn toàn tự do (giữ thăng bằng
 *   kiếm sĩ 1 tay khi trống, hoặc giữ nguyên pose vanilla khi cầm khiên/đuốc/vật phẩm ở tay phụ).
 * - **Chế độ Song Kiếm (`dualWield`):** Khi tay phụ cầm thanh `Night-Sky Blade` thứ 2 hoặc bất kỳ thanh kiếm nào
 *   (`SwordItem`, `Excalibur`, `Katana`, `Muramasa`, `Dual Knife`, `Togetsu`), cả 2 tay & 2 lưỡi kiếm đồng bộ thành
 *   kiếm thuật Song Kiếm kiểu Excalibur (Idle song kiếm, Twin Sprint, Đỡ chéo chữ X / Đỡ trên đầu chữ X, Combo luân phiên
 *   Phải → Trái → Đâm Xuyên Kéo → Nhảy Bổ X-Slam → Song Kiếm Vorpal Thrust → Xoáy 360° Song Kiếm!).
 * - **Zero-Jitter (`AGENTS.md`):** `firstPersonCameraRollDeg = 0`, 0 dao động sin khi đứng/chạy, chân chạm đất `Y = 0.00`.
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
        /** Constructor gọn cho pose 1 tay (tay trái không có lưỡi kiếm -> leftBlade = 0). */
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

        /** Constructor đầy đủ 2 kiếm cho chế độ Song Kiếm (`Dual-Wield`). */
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

    // Kirito High-Speed Dash Sprint constants (streamlined backward along arms, 0% sideways flare, 0% wobble, TipY=+0.40!)
    private static final float KIRITO_SPRINT_BLADE_P = -138.0F;
    private static final float KIRITO_SPRINT_BLADE_R = +6.0F;

    // =========================================================================
    // A. CHẾ ĐỘ CẦM 1 TAY (KIRITO BLACK SWORDSMAN 1H — KHUỶU 1 TRỤC, ĐẦU THẲNG 0°)
    // =========================================================================

    private static final KeyPose KP_SHEATHED_IDLE = new KeyPose(
            0.0000F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            -4.0F * D, 0.0F, +7.0F * D, -10.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            -4.0F * D, 0.0F, -7.0F * D, -10.0F * D, 0.0F, 0.00F, 0.00F, 0.00F,
            0.0F, 0.0F, 0.0F, 0.0F);

    /** 1H Natural Straight-Arm Idle (chuẩn dáng cầm thẳng tay không co khuỷu như `2facab99.jpg`): đứng thẳng tự nhiên, tay phải duỗi thẳng nhẹ về trước (-16°/0°/+6°, khuỷu 0°), kiếm chĩa thẳng dài chếch lên tự nhiên (+12° => nâng ~28°), 0% rung sin! */
    private static final KeyPose KP_1H_IDLE = new KeyPose(
            0.0000F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            -16.0F * D, 0.0F, +6.0F * D, 0.0F, 0.0F, 0.00F, 0.00F, 0.00F,
            -4.0F * D, 0.0F, -4.0F * D, 0.0F, 0.0F, 0.00F, 0.00F, 0.00F,
            +12.0F, 0.0F, 0.0F, -0.020F);

    // Hit 1 (1H): Diagonal Right-to-Left Cleave (chuẩn 1 trục khuỷu `elbowZ = 0`)
    private static final KeyPose KP_1H_H1_WIND = new KeyPose(
            -0.0500F, +5.0F * D, +30.0F * D, 0.0F, 0.0F, 0.0F,
            +15.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.40F, +1.20F,
            -16.0F * D, -10.0F * D, -2.0F * D, +16.0F * D, -0.57F, -1.20F,
            -118.0F * D, +26.0F * D, +28.0F * D, -24.0F * D, 0.0F, +0.10F, 0.00F, -0.80F,
            -18.0F * D, +14.0F * D, -22.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, -0.40F,
            -44.0F, -28.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H1_MID = new KeyPose(
            -0.0625F, +8.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +15.0F * D, +16.0F * D, +2.0F * D, 0.0F, -0.42F, +1.20F,
            -18.0F * D, -10.0F * D, -2.0F * D, +18.0F * D, -0.55F, -1.20F,
            -84.0F * D, -12.0F * D, +12.0F * D, -16.0F * D, 0.0F, +0.25F, +0.10F, -1.00F,
            +18.0F * D, +14.0F * D, -26.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.50F,
            -84.0F, +12.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H1_END = new KeyPose(
            -0.0500F, +10.0F * D, -34.0F * D, 0.0F, 0.0F, 0.0F,
            +15.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.40F, +1.20F,
            -16.0F * D, -10.0F * D, -2.0F * D, +16.0F * D, -0.57F, -1.20F,
            -34.0F * D, -28.0F * D, +4.0F * D, -18.0F * D, 0.0F, +0.40F, +0.20F, -1.00F,
            +32.0F * D, +18.0F * D, -28.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.80F,
            -68.0F, +26.0F, 0.0F, -0.030F);

    // Hit 2 (1H): Vung cung rộng từ thấp-trái hất chéo lên trên-phải (SAO Fatal Bullet 00:17–00:18)
    private static final KeyPose KP_1H_H2_DIP = new KeyPose(
            -0.0750F, +18.0F * D, -36.0F * D, 0.0F, 0.0F, 0.0F,
            +16.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.45F, +1.20F,
            -18.0F * D, -10.0F * D, -2.0F * D, +18.0F * D, -0.60F, -1.20F,
            -38.0F * D, -32.0F * D, +4.0F * D, -26.0F * D, 0.0F, +0.40F, +0.50F, -0.90F,
            +28.0F * D, +16.0F * D, -26.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, +0.60F,
            -80.0F, +34.0F, 0.0F, -0.030F);

    private static final KeyPose KP_1H_H2_END = new KeyPose(
            -0.0500F, -6.0F * D, +38.0F * D, 0.0F, 0.0F, 0.0F,
            -24.0F * D, +12.0F * D, +2.0F * D, +24.0F * D, -0.68F, -1.50F,
            +16.0F * D, -10.0F * D, -2.0F * D, 0.0F, -0.40F, +1.20F,
            -126.0F * D, +28.0F * D, +24.0F * D, -16.0F * D, 0.0F, +0.15F, -0.30F, -0.90F,
            +24.0F * D, +14.0F * D, -28.0F * D, -22.0F * D, 0.0F, 0.00F, 0.00F, +0.70F,
            -40.0F, -30.0F, 0.0F, -0.030F);

    // Hit 3 (1H): Xoạc chân rộng + Vươn thẳng tay phải quét/đâm ngang tầm rộng (SAO Fatal Bullet 00:22)
    // Hit 5 (1H) giữ bản Vorpal Thrust đâm sâu trực diện
    private static final KeyPose KP_1H_H3_COIL = new KeyPose(
            -0.0938F, +10.0F * D, +34.0F * D, 0.0F, 0.0F, 0.0F,
            +22.0F * D, +18.0F * D, +2.0F * D, 0.0F, -0.95F, +1.80F,
            -24.0F * D, -12.0F * D, -2.0F * D, +24.0F * D, -1.15F, -1.80F,
            +24.0F * D, -4.0F * D, +18.0F * D, -88.0F * D, 0.0F, 0.00F, +0.40F, +1.00F,
            -28.0F * D, +12.0F * D, -20.0F * D, -34.0F * D, 0.0F, 0.00F, 0.00F, -0.40F,
            -72.0F, -6.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_H3_LUNGE_WIDE = new KeyPose(
            -0.0950F, +16.0F * D, -24.0F * D, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +14.0F * D, +6.0F * D, +6.0F * D, -0.70F, +1.80F,
            -30.0F * D, -10.0F * D, -8.0F * D, +32.0F * D, -0.80F, -1.80F,
            -22.0F * D, -18.0F * D, +78.0F * D, -4.0F * D, 0.0F, +0.30F, +0.10F, -1.00F,
            +34.0F * D, +18.0F * D, -30.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.85F,
            -88.0F, -10.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_H3_THRUST = new KeyPose(
            -0.0750F, +16.0F * D, -18.0F * D, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +14.0F * D, +2.0F * D, 0.0F, -0.75F, +2.00F,
            -26.0F * D, -8.0F * D, -2.0F * D, +26.0F * D, -0.90F, -2.00F,
            -86.0F * D, +4.0F * D, +10.0F * D, -6.0F * D, 0.0F, +0.20F, +0.20F, -2.00F,
            +36.0F * D, +18.0F * D, -30.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.90F,
            -86.0F, -6.0F, 0.0F, +0.020F);

    // Hit 4 (1H): Chùng thấp (00:12) -> Bật nhảy co gối giơ thẳng kiếm quá đầu (00:13) -> Quỳ một gối bổ đất (00:14)
    private static final KeyPose KP_1H_H4_PREP = new KeyPose(
            -0.1500F, +16.0F * D, +18.0F * D, 0.0F, 0.0F, 0.0F,
            -28.0F * D, +10.0F * D, +4.0F * D, +42.0F * D, -0.90F, -1.00F,
            +24.0F * D, -8.0F * D, -4.0F * D, +36.0F * D, -0.90F, +1.00F,
            -46.0F * D, -18.0F * D, +12.0F * D, -28.0F * D, 0.0F, +0.10F, +0.30F, -0.40F,
            +22.0F * D, +14.0F * D, -26.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.50F,
            -86.0F, +18.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_H4_LEAP = new KeyPose(
            +0.4400F, -8.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            -54.0F * D, +6.0F * D, +2.0F * D, +78.0F * D, 0.00F, -0.40F,
            +22.0F * D, -6.0F * D, -2.0F * D, +36.0F * D, 0.00F, +0.40F,
            -156.0F * D, +10.0F * D, +14.0F * D, -10.0F * D, 0.0F, 0.00F, -1.00F, -0.40F,
            +18.0F * D, +16.0F * D, -32.0F * D, -28.0F * D, 0.0F, 0.00F, 0.00F, +0.40F,
            -46.0F, -10.0F, 0.0F, 0.000F);

    private static final KeyPose KP_1H_H4_SLAM = new KeyPose(
            -0.1800F, +28.0F * D, -10.0F * D, 0.0F, 0.0F, 0.0F,
            -46.0F * D, +10.0F * D, +2.0F * D, +68.0F * D, -1.20F, -1.50F,
            +28.0F * D, -8.0F * D, -2.0F * D, +42.0F * D, -1.20F, +1.50F,
            -32.0F * D, -14.0F * D, +10.0F * D, -16.0F * D, 0.0F, +0.30F, +0.30F, -1.20F,
            +36.0F * D, +18.0F * D, -30.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, +0.85F,
            -62.0F, +12.0F, 0.0F, -0.020F);

    // Guard & Parry Counter (1H — 0% xuyên thân, 1 trục khuỷu)
    private static final KeyPose KP_1H_FRONT_GUARD = new KeyPose(
            -0.0500F, +6.0F * D, -18.0F * D, 0.0F, 0.0F, 0.0F,
            +16.0F * D, -10.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -18.0F * D, -12.0F * D, -2.0F * D, +18.0F * D, 0.00F, 0.00F,
            -68.0F * D, +4.0F * D, +14.0F * D, -30.0F * D, 0.0F, 0.00F, +0.30F, -1.10F,
            -18.0F * D, +16.0F * D, -22.0F * D, -34.0F * D, 0.0F, 0.00F, 0.00F, -0.20F,
            -18.0F, +32.0F, 0.0F, -0.040F);

    private static final KeyPose KP_1H_OVERHEAD_GUARD = new KeyPose(
            -0.0500F, -4.0F * D, -14.0F * D, 0.0F, 0.0F, 0.0F,
            +16.0F * D, -6.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -18.0F * D, -10.0F * D, -2.0F * D, +18.0F * D, 0.0F, 0.00F,
            -146.0F * D, +8.0F * D, +16.0F * D, -28.0F * D, 0.0F, 0.00F, -1.50F, -1.60F,
            -16.0F * D, +16.0F * D, -24.0F * D, -32.0F * D, 0.0F, 0.00F, 0.00F, -0.20F,
            -64.0F, +54.0F, 0.0F, -0.020F);

    private static final KeyPose KP_1H_PARRY_BEAT1 = new KeyPose(
            -0.0500F, +6.0F * D, +34.0F * D, 0.0F, 0.0F, 0.0F,
            +14.0F * D, +20.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -16.0F * D, +18.0F * D, -2.0F * D, +16.0F * D, 0.00F, 0.00F,
            -80.0F * D, +26.0F * D, +24.0F * D, -18.0F * D, 0.0F, +0.20F, +0.20F, -1.00F,
            +18.0F * D, +14.0F * D, -24.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, +0.40F,
            -56.0F, -34.0F, 0.0F, -0.040F);

    private static final KeyPose KP_1H_PARRY_BEAT2 = new KeyPose(
            -0.0625F, +14.0F * D, -38.0F * D, 0.0F, 0.0F, 0.0F,
            +16.0F * D, -18.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -18.0F * D, -22.0F * D, -2.0F * D, +18.0F * D, 0.0F, 0.00F,
            -78.0F * D, -34.0F * D, +6.0F * D, -16.0F * D, 0.0F, +0.35F, +0.20F, -1.00F,
            +32.0F * D, +18.0F * D, -28.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.80F,
            -76.0F, +46.0F, 0.0F, -0.020F);

    // Weapon Art 2 (1H): Overhead Raise -> Cleave
    private static final KeyPose KP_1H_ULT_P1 = new KeyPose(
            0.0000F, -6.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +12.0F * D, +8.0F * D, +2.0F * D, 0.0F, 0.00F, +0.60F,
            -12.0F * D, -6.0F * D, -2.0F * D, +12.0F * D, 0.00F, -0.60F,
            -162.0F * D, +12.0F * D, +16.0F * D, -14.0F * D, 0.0F, 0.00F, -1.40F, -0.40F,
            +14.0F * D, +14.0F * D, -28.0F * D, -26.0F * D, 0.0F, 0.00F, 0.00F, +0.40F,
            -46.0F, -14.0F, 0.0F, 0.000F);

    private static final KeyPose KP_1H_ULT_P2 = new KeyPose(
            -0.0750F, +20.0F * D, -18.0F * D, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +15.0F * D, +2.0F * D, 0.0F, -0.50F, +1.60F,
            -22.0F * D, -8.0F * D, -2.0F * D, +22.0F * D, -0.65F, -1.60F,
            -62.0F * D, -24.0F * D, +8.0F * D, -18.0F * D, 0.0F, +0.40F, 0.00F, -1.10F,
            +36.0F * D, +18.0F * D, -30.0F * D, -24.0F * D, 0.0F, 0.00F, 0.00F, +0.80F,
            -76.0F, +34.0F, 0.0F, -0.020F);

    // 3-Phase Back-Scabbard Sheathe/Unsheathe (với tay lên vai phải/vai trái chuẩn đeo chéo sau lưng Kirito!)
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
    // B. CHẾ ĐỘ SONG KIẾM (KIRITO STARBURST STREAM DUAL WIELD — BẤT ĐỐI XỨNG, 2 TAY TÁCH RỘNG!)
    // =========================================================================

    /** Dual-Wield Natural Straight-Arm Idle (chuẩn dáng cầm thẳng tay tự nhiên như `2facab99.jpg`): đứng thẳng gọn gàng, CẢ 2 cánh tay duỗi thẳng cạnh sườn (-16°/0°/±6°, khuỷu 0° không co gập), cả 2 thanh kiếm chĩa thẳng dài song song chếch lên tự nhiên (+12° => nâng ~28°) về phía trước! */
    private static final KeyPose KP_DUAL_IDLE = new KeyPose(
            0.0000F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            0.0F, 0.0F, 0.0F, 0.0F, 0.00F, 0.00F,
            -16.0F * D, 0.0F, +6.0F * D, 0.0F, 0.0F, 0.00F, 0.00F, 0.00F,
            -16.0F * D, 0.0F, -6.0F * D, 0.0F, 0.0F, 0.00F, 0.00F, 0.00F,
            +12.0F, 0.0F, 0.0F, -0.020F,
            +12.0F, 0.0F, 0.0F, -0.020F);

    // Hit 1 (Dual · 0.24s): Tay Phải bổ chéo từ trên-phải -> dưới-trái, Tay Trái thu gọn sau-trái lấy đối trọng!
    private static final KeyPose KP_DUAL_H1_WIND = new KeyPose(
            -0.0750F, +8.0F * D, +26.0F * D, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +16.0F * D, +3.0F * D, 0.0F, -0.40F, +1.20F,
            -18.0F * D, -10.0F * D, -3.0F * D, +18.0F * D, -0.55F, -1.20F,
            -118.0F * D, +26.0F * D, +28.0F * D, -24.0F * D, 0.0F, +0.10F, 0.00F, -0.70F,
            +32.0F * D, +14.0F * D, -26.0F * D, -22.0F * D, 0.0F, 0.00F, +0.10F, +0.40F,
            -44.0F, -28.0F, 0.0F, -0.020F,
            -144.0F, +10.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H1_MID = new KeyPose(
            -0.0875F, +12.0F * D, -4.0F * D, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +14.0F * D, +3.0F * D, 0.0F, -0.42F, +1.20F,
            -20.0F * D, -10.0F * D, -3.0F * D, +20.0F * D, -0.55F, -1.20F,
            -78.0F * D, -8.0F * D, +12.0F * D, -16.0F * D, 0.0F, +0.25F, +0.10F, -1.00F,
            +36.0F * D, +14.0F * D, -28.0F * D, -20.0F * D, 0.0F, 0.00F, +0.10F, +0.50F,
            -74.0F, +12.0F, 0.0F, -0.020F,
            -140.0F, +10.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H1_END = new KeyPose(
            -0.0750F, +14.0F * D, -32.0F * D, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +16.0F * D, +3.0F * D, 0.0F, -0.40F, +1.20F,
            -18.0F * D, -10.0F * D, -3.0F * D, +18.0F * D, -0.55F, -1.20F,
            -34.0F * D, -28.0F * D, +4.0F * D, -18.0F * D, 0.0F, +0.35F, +0.20F, -0.90F,
            +24.0F * D, +12.0F * D, -28.0F * D, -24.0F * D, 0.0F, 0.00F, +0.10F, +0.40F,
            -68.0F, +26.0F, 0.0F, -0.020F,
            -138.0F, +10.0F, 0.0F, -0.020F);

    // Hit 2 (Dual · 0.24s): Tay Trái chém ngược từ trên-trái -> dưới-phải, Tay Phải thu về sườn phải!
    private static final KeyPose KP_DUAL_H2_WIND = new KeyPose(
            -0.0750F, +8.0F * D, -26.0F * D, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +12.0F * D, +3.0F * D, 0.0F, -0.40F, +1.20F,
            -18.0F * D, -12.0F * D, -3.0F * D, +18.0F * D, -0.55F, -1.20F,
            +32.0F * D, -14.0F * D, +26.0F * D, -22.0F * D, 0.0F, 0.00F, +0.10F, +0.40F,
            -118.0F * D, -26.0F * D, -28.0F * D, -24.0F * D, 0.0F, -0.10F, 0.00F, -0.70F,
            -144.0F, -10.0F, 0.0F, -0.020F,
            -44.0F, +28.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H2_MID = new KeyPose(
            -0.0875F, +12.0F * D, +4.0F * D, 0.0F, 0.0F, 0.0F,
            -20.0F * D, +12.0F * D, +3.0F * D, +20.0F * D, -0.55F, -1.20F,
            +18.0F * D, -12.0F * D, -3.0F * D, 0.0F, -0.42F, +1.20F,
            +36.0F * D, -14.0F * D, +28.0F * D, -20.0F * D, 0.0F, 0.00F, +0.10F, +0.50F,
            -78.0F * D, +8.0F * D, -12.0F * D, -16.0F * D, 0.0F, -0.25F, +0.10F, -1.00F,
            -140.0F, -10.0F, 0.0F, -0.020F,
            -74.0F, -12.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H2_END = new KeyPose(
            -0.0750F, +14.0F * D, +32.0F * D, 0.0F, 0.0F, 0.0F,
            -22.0F * D, +12.0F * D, +3.0F * D, +22.0F * D, -0.60F, -1.30F,
            +18.0F * D, -10.0F * D, -3.0F * D, 0.0F, -0.40F, +1.20F,
            +24.0F * D, -12.0F * D, +28.0F * D, -24.0F * D, 0.0F, 0.00F, +0.10F, +0.40F,
            -34.0F * D, +28.0F * D, -4.0F * D, -18.0F * D, 0.0F, -0.35F, +0.20F, -0.90F,
            -138.0F, -10.0F, 0.0F, -0.020F,
            -68.0F, -26.0F, 0.0F, -0.020F);

    // Hit 3 (Dual · 0.28s): Rapid Twin Horizontal Sweep (Cả 2 kiếm quét ngang tốc độ cao Phải -> Trái tầm ngực!)
    private static final KeyPose KP_DUAL_H3_WIND = new KeyPose(
            -0.0875F, +10.0F * D, +34.0F * D, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +14.0F * D, +3.0F * D, 0.0F, -0.50F, +1.40F,
            -20.0F * D, -10.0F * D, -3.0F * D, +20.0F * D, -0.65F, -1.40F,
            -82.0F * D, +32.0F * D, +22.0F * D, -16.0F * D, 0.0F, +0.15F, 0.00F, -0.80F,
            -82.0F * D, +24.0F * D, -10.0F * D, -24.0F * D, 0.0F, -0.10F, 0.00F, -0.80F,
            -78.0F, -56.0F, 0.0F, -0.020F,
            -78.0F, -52.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H3_CROSS = new KeyPose(
            -0.0875F, +14.0F * D, -36.0F * D, 0.0F, 0.0F, 0.0F,
            +20.0F * D, +12.0F * D, +3.0F * D, 0.0F, -0.65F, +1.60F,
            -22.0F * D, -12.0F * D, -3.0F * D, +22.0F * D, -0.80F, -1.60F,
            -82.0F * D, -34.0F * D, +6.0F * D, -16.0F * D, 0.0F, +0.25F, +0.10F, -1.10F,
            -82.0F * D, -32.0F * D, -24.0F * D, -14.0F * D, 0.0F, -0.25F, +0.10F, -1.10F,
            -76.0F, +58.0F, 0.0F, -0.020F,
            -76.0F, +54.0F, 0.0F, -0.020F);

    // Hit 4 (Dual · 0.32s): Forward Lunge Twin Thrust (Thu kiếm 2 bên hông -> Đâm thẳng song song cực tốc về trước!)
    private static final KeyPose KP_DUAL_H4_COIL = new KeyPose(
            -0.1000F, +14.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +22.0F * D, +14.0F * D, +3.0F * D, 0.0F, -0.90F, +1.80F,
            -24.0F * D, -10.0F * D, -3.0F * D, +24.0F * D, -1.05F, -1.80F,
            +24.0F * D, -4.0F * D, +18.0F * D, -88.0F * D, 0.0F, 0.00F, +0.30F, +0.90F,
            +24.0F * D, +4.0F * D, -18.0F * D, -88.0F * D, 0.0F, 0.00F, +0.30F, +0.90F,
            -72.0F, -6.0F, 0.0F, -0.020F,
            -72.0F, +6.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H4_THRUST = new KeyPose(
            -0.0875F, +20.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +12.0F * D, +3.0F * D, 0.0F, -0.75F, +2.00F,
            -26.0F * D, -8.0F * D, -3.0F * D, +26.0F * D, -0.90F, -2.00F,
            -86.0F * D, +4.0F * D, +10.0F * D, -6.0F * D, 0.0F, +0.20F, +0.20F, -2.00F,
            -86.0F * D, -4.0F * D, -10.0F * D, -6.0F * D, 0.0F, -0.20F, +0.20F, -2.00F,
            -86.0F, -6.0F, 0.0F, +0.020F,
            -86.0F, +6.0F, 0.0F, +0.020F);

    // Hit 5 (Dual · 0.46s): STARBURST CROSS X-Finisher (Mở rộng 2 vai -> Bùng nổ chém chữ X cắt chéo + 0.06s hit-stop!)
    private static final KeyPose KP_DUAL_H5_WIND = new KeyPose(
            -0.0750F, +6.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +18.0F * D, +12.0F * D, +3.0F * D, 0.0F, -0.60F, +1.50F,
            -20.0F * D, -12.0F * D, -3.0F * D, +20.0F * D, -0.75F, -1.50F,
            -76.0F * D, +30.0F * D, +32.0F * D, -22.0F * D, 0.0F, +0.15F, 0.00F, -0.60F,
            -76.0F * D, -30.0F * D, -32.0F * D, -22.0F * D, 0.0F, -0.15F, 0.00F, -0.60F,
            -52.0F, -28.0F, 0.0F, -0.020F,
            -52.0F, +28.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_H5_CROSS = new KeyPose(
            -0.1000F, +20.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +14.0F * D, +3.0F * D, 0.0F, -0.85F, +1.90F,
            -26.0F * D, -14.0F * D, -3.0F * D, +26.0F * D, -1.00F, -1.90F,
            -74.0F * D, -14.0F * D, +10.0F * D, -16.0F * D, 0.0F, +0.20F, +0.15F, -1.40F,
            -74.0F * D, +14.0F * D, -10.0F * D, -16.0F * D, 0.0F, -0.20F, +0.15F, -1.40F,
            -34.0F, +34.0F, 0.0F, -0.020F,
            -34.0F, -34.0F, 0.0F, -0.020F);

    // Leap Slam pose dùng cho Air Slash & Weapon Art 1 (1 trục khuỷu `elbowZ = 0`!)
    private static final KeyPose KP_DUAL_H4_LEAP = new KeyPose(
            +0.1250F, -8.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +24.0F * D, +8.0F * D, +2.0F * D, +36.0F * D, 0.00F, +0.40F,
            -18.0F * D, -6.0F * D, -2.0F * D, +34.0F * D, 0.00F, -0.40F,
            -158.0F * D, +14.0F * D, +20.0F * D, -14.0F * D, 0.0F, +0.10F, -1.20F, -0.50F,
            -158.0F * D, -14.0F * D, -20.0F * D, -14.0F * D, 0.0F, -0.10F, -1.20F, -0.50F,
            -46.0F, -20.0F, 0.0F, 0.000F,
            -46.0F, +20.0F, 0.0F, 0.000F);

    private static final KeyPose KP_DUAL_H4_SLAM = new KeyPose(
            -0.0938F, +22.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +22.0F * D, +14.0F * D, +2.0F * D, 0.0F, -0.95F, +1.80F,
            -24.0F * D, -8.0F * D, -2.0F * D, +24.0F * D, -1.15F, -1.80F,
            -36.0F * D, -16.0F * D, +8.0F * D, -20.0F * D, 0.0F, +0.25F, +0.40F, -1.20F,
            -36.0F * D, +16.0F * D, -8.0F * D, -20.0F * D, 0.0F, -0.25F, +0.40F, -1.20F,
            -78.0F, +16.0F, 0.0F, -0.020F,
            -78.0F, -16.0F, 0.0F, -0.020F);

    // Guard & Overhead Guard & Parry (Dual-Wield — 2 cổ tay tách rộng X=±0.44, 2 lưỡi bắt chéo chữ X sắc bén, 0% dính tay!)
    private static final KeyPose KP_DUAL_FRONT_GUARD = new KeyPose(
            -0.0625F, +8.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, -8.0F * D, +3.0F * D, 0.0F, 0.00F, 0.00F,
            -18.0F * D, +8.0F * D, -3.0F * D, +18.0F * D, 0.00F, 0.00F,
            -66.0F * D, +8.0F * D, +12.0F * D, -28.0F * D, 0.0F, 0.00F, +0.20F, -1.10F,
            -66.0F * D, -8.0F * D, -12.0F * D, -28.0F * D, 0.0F, 0.00F, +0.20F, -1.10F,
            -8.0F, +38.0F, 0.0F, -0.030F,
            -8.0F, -38.0F, 0.0F, -0.030F);

    private static final KeyPose KP_DUAL_OVERHEAD_GUARD = new KeyPose(
            -0.0500F, -4.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +16.0F * D, -6.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -18.0F * D, +6.0F * D, -2.0F * D, +18.0F * D, 0.00F, 0.00F,
            -146.0F * D, +12.0F * D, +18.0F * D, -26.0F * D, 0.0F, 0.00F, -1.40F, -1.50F,
            -146.0F * D, -12.0F * D, -18.0F * D, -26.0F * D, 0.0F, 0.00F, -1.40F, -1.50F,
            -58.0F, +46.0F, 0.0F, -0.020F,
            -58.0F, -46.0F, 0.0F, -0.020F);

    private static final KeyPose KP_DUAL_PARRY_BEAT1 = new KeyPose(
            -0.0625F, +6.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +14.0F * D, +10.0F * D, +2.0F * D, 0.0F, 0.00F, 0.00F,
            -16.0F * D, -10.0F * D, -2.0F * D, +16.0F * D, 0.0F, 0.00F,
            -78.0F * D, +28.0F * D, +28.0F * D, -18.0F * D, 0.0F, +0.15F, +0.10F, -0.90F,
            -78.0F * D, -28.0F * D, -28.0F * D, -18.0F * D, 0.0F, -0.15F, +0.10F, -0.90F,
            -54.0F, -32.0F, 0.0F, -0.030F,
            -54.0F, +32.0F, 0.0F, -0.030F);

    // Weapon Art 2 (Dual): Nâng Song Kiếm Trời Cao -> Chém Chữ X Hủy Diệt!
    private static final KeyPose KP_DUAL_ULT_P1 = new KeyPose(
            0.0000F, -8.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +12.0F * D, +8.0F * D, +2.0F * D, 0.0F, 0.00F, +0.60F,
            -12.0F * D, -8.0F * D, -2.0F * D, +12.0F * D, 0.00F, -0.60F,
            -162.0F * D, +16.0F * D, +22.0F * D, -14.0F * D, 0.0F, +0.10F, -1.40F, -0.40F,
            -162.0F * D, -16.0F * D, -22.0F * D, -14.0F * D, 0.0F, -0.10F, -1.40F, -0.40F,
            -46.0F, -22.0F, 0.0F, 0.000F,
            -46.0F, +22.0F, 0.0F, 0.000F);

    private static final KeyPose KP_DUAL_SHEATHE_P1 = new KeyPose(
            -0.0375F, +4.0F * D, 0.0F, 0.0F, 0.0F, 0.0F,
            +12.0F * D, -6.0F * D, +1.5F * D, 0.0F, 0.00F, 0.00F,
            -12.0F * D, +6.0F * D, -1.5F * D, +12.0F * D, 0.00F, 0.00F,
            -142.0F * D, +16.0F * D, +18.0F * D, -48.0F * D, 0.0F, 0.00F, -0.40F, +0.40F,
            -142.0F * D, -16.0F * D, -18.0F * D, -48.0F * D, 0.0F, 0.00F, -0.40F, +0.40F,
            -128.0F, -12.0F, 0.0F, -0.020F,
            -128.0F, +12.0F, 0.0F, -0.020F);

    private NightSkyExcaliburRig() {}

    /** Trả về `true` nếu vật phẩm tay phụ là kiếm (hỗ trợ Song Kiếm: Night-Sky thứ 2, Excalibur, Katana, SwordItem...). */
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

    /** Trả về `true` khi cầm Night-Sky Blade ở tay chính và vật phẩm KHÔNG phải kiếm ở tay phụ (khiên, đuốc, đồ ăn...). */
    public static boolean hasNonSwordOffhand(@Nullable Player player) {
        if (player == null || !player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return false;
        }
        ItemStack off = player.getOffhandItem();
        return !off.isEmpty() && !isDualWieldOffhandSword(off);
    }

    /**
     * Đánh giá đầy đủ `FullBodyPose` 2 khớp (khuỷu tay + đầu gối + 2 lưỡi kiếm) kiểu Excalibur cho 1H & Song Kiếm!
     */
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
        // 1. Xây dựng tư thế nền (Idle <-> Sheathed <-> Sprint <-> Crouch <-> Guard / Overhead Guard)
        KeyPose drawnIdle = dualWield ? KP_DUAL_IDLE : KP_1H_IDLE;
        applyKeyPose(scratchIdle, drawnIdle, 1.0F, 1.0F, 1.0F);

        if (sheathe > 0.001F) {
            applyKeyPose(scratchAlt, KP_SHEATHED_IDLE, 1.0F, 1.0F, 1.0F);
            if (sprint > 0.001F || walkSpeed > 0.22F) {
                float runW = Mth.clamp(Math.max(sprint, (walkSpeed - 0.18F) * 2.5F), 0.0F, 1.0F);
                fillSheathedRunPose(scratchGuardAlt, dualWield);
                scratchAlt.blendFrom(scratchGuardAlt, 1.0F - smootherstep(runW));
            }
            scratchIdle.blendFrom(scratchAlt, 1.0F - smootherstep(sheathe));
        }

        if (sprint > 0.001F && sheathe < 0.85F) {
            fillDrawnSprintPose(scratchAlt, dualWield);
            scratchIdle.blendFrom(scratchAlt, 1.0F - smootherstep(sprint) * (1.0F - sheathe));
        }

        if (crouch > 0.001F) {
            fillCrouchPose(scratchAlt, sheathe < 0.55F, dualWield);
            scratchIdle.blendFrom(scratchAlt, 1.0F - smootherstep(crouch));
        }

        if (guard > 0.001F) {
            applyKeyPose(scratchGuard, dualWield ? KP_DUAL_FRONT_GUARD : KP_1H_FRONT_GUARD, 1.0F, 1.0F, 1.0F);
            if (guardOverhead > 0.001F) {
                applyKeyPose(scratchGuardAlt, dualWield ? KP_DUAL_OVERHEAD_GUARD : KP_1H_OVERHEAD_GUARD, 1.0F, 1.0F, 1.0F);
                scratchGuard.blendFrom(scratchGuardAlt, 1.0F - smootherstep(guardOverhead));
            }
            scratchGuard.fovOffsetDeg = -2.2F;
            scratchIdle.blendFrom(scratchGuard, 1.0F - smootherstep(guard));
        }

        // 2. Nếu đang có hành động (Combo 1..5, Contextual, Arts, Parry Deflect, Sheathe/Unsheathe)
        if (action != null && actionAlpha > 0.001F && actionAlpha < 0.999F) {
            fillActionPose(out, action, actionAlpha, dualWield);
            if (action == NightSkyActionType.SHEATHE || action == NightSkyActionType.UNSHEATHE) {
                if (sprint > 0.15F || walkSpeed > 0.22F) {
                    float runW = Mth.clamp(Math.max(sprint, (walkSpeed - 0.18F) * 2.5F), 0.0F, 1.0F);
                    out.legWeight = 0.0F;
                    out.kneeWeight = 0.0F;
                    out.bodyX = Mth.lerp(runW, out.bodyX, +16.0F * D);
                    out.rootTranslateY = Mth.lerp(runW, out.rootTranslateY, -0.040F);
                    if (action == NightSkyActionType.SHEATHE && actionAlpha > 0.72F) {
                        float blendEnd = smootherstep((actionAlpha - 0.72F) / 0.28F);
                        out.armWeight = Mth.lerp(blendEnd, 1.0F, 0.0F);
                        out.elbowWeight = 1.0F;
                        out.bodyX = Mth.lerp(blendEnd, out.bodyX, +18.0F * D);
                        out.rightElbowX = Mth.lerp(blendEnd, out.rightElbowX, -20.0F * D);
                        out.leftElbowX = Mth.lerp(blendEnd, out.leftElbowX, -20.0F * D);
                    } else if (!dualWield && preserveOffhandArm) {
                        out.preserveVanillaLeftArm = true;
                    } else if (!dualWield && action == NightSkyActionType.SHEATHE) {
                        out.preserveVanillaLeftArm = true;
                    }
                }
            } else if (action != NightSkyActionType.PARRY_DEFLECT && actionAlpha > 0.86F) {
                out.blendFrom(scratchIdle, 1.0F - smootherstep((actionAlpha - 0.86F) / 0.14F));
            }
            out.isAttacking = (action != NightSkyActionType.SHEATHE && action != NightSkyActionType.UNSHEATHE);
            out.overrideVanilla = out.isAttacking;
            out.firstPersonCameraRollDeg = 0.0F; // AGENTS.md Zero-Jitter: 0° camera tilt wobble!
            out.preserveVanillaLeftArm = out.preserveVanillaLeftArm
                    || (preserveOffhandArm && action != NightSkyActionType.SHEATHE && action != NightSkyActionType.UNSHEATHE);
            return;
        }

        // 3. Trạng thái nền (Idle / Sprint / Crouch / Guard / Sheathed)
        out.copyFrom(scratchIdle);
        out.isAttacking = false;
        float sw = smootherstep(stance);
        float standFactor = 1.0F - Mth.clamp(walkSpeed * 2.5F, 0.0F, 1.0F);
        boolean sheathedRun = sheathe > 0.55F && (sprint > 0.15F || walkSpeed > 0.22F);

        out.armWeight = sw;
        // Giữ nguyên khuỷu tay `-18°` khi Sprint (không nhân `1 - sprint` làm đơ cứng tay chạy!)
        out.elbowWeight = sw;
        out.rootRollDeg *= sw;
        // Khi đang cất kiếm trong vỏ sau lưng (tra vỏ) -> trả tay & bước đi tự nhiên cho vanilla!
        boolean fullySheathedIdleOrWalk = (sheathe > 0.85F && guard < 0.05F);
        if (fullySheathedIdleOrWalk) {
            out.armWeight = (sprint > 0.05F) ? 0.0F : standFactor;
            out.elbowWeight = Math.max(standFactor * 0.65F, sprint);
            out.legWeight = 0.0F;
            out.kneeWeight = 0.0F;
            out.rootTranslateY = 0.0F;
            out.overrideVanilla = false;
            out.firstPersonCameraRollDeg = 0.0F;
            out.preserveVanillaLeftArm = false;
            return;
        }
        // Giữ trọng tâm hạ `-1.5px` khi Sprint (Kirito Dash lean!) lẫn khi Idle/Guard
        float rootWeight = (guard > 0.25F || sprint > 0.05F)
                ? 1.0F
                : standFactor * (sheathedRun ? 0.0F : 1.0F);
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
                : standFactor * (1.0F - Math.max(sprint, sheathedRun ? 1.0F : 0.0F));
        out.legWeight = sw * baseLeg;
        out.kneeWeight = out.legWeight * (sheathe < 0.55F ? 1.0F : (1.0F - crouch));
        out.overrideVanilla = (sw > 0.75F)
                && (guard > 0.25F || (standFactor > 0.65F && sprint < 0.15F && !sheathedRun && crouch < 0.15F));
        out.firstPersonCameraRollDeg = 0.0F;
        out.preserveVanillaLeftArm = preserveOffhandArm;
    }

    /**
     * Tư thế tự nhiên khi người chơi **không cầm kiếm trên tay** (đang cất Night-Sky Blade / Blue Rose Sword sau lưng trên hotbar):
     * - Bỏ hoàn toàn khóa tay cầm kiếm: đứng yên thả lỏng tự nhiên kèm nhịp thở nhẹ, đi bộ dùng vanilla arm swing,
     *   chạy nhanh (`sprintBlend`) ngả người `+18°`, đầu nhìn thẳng `0°`, 2 tay đánh tay thể thao với khuỷu gập `-20°`!
     */
    public static void evaluateUnarmedBackSheathedPose(FullBodyPose out, float unarmedSprint, float walkSpeed, float ageInTicks) {
        out.reset();
        float spr = smootherstep(unarmedSprint);
        float standFactor = 1.0F - Mth.clamp(walkSpeed * 3.0F, 0.0F, 1.0F);
        float breath = Mth.sin(ageInTicks * 0.06F);
        float breathCos = Mth.cos(ageInTicks * 0.06F);

        if (spr > 0.02F) {
            // Dynamic Kirito-style athletic sprint while swords rest in back scabbards
            out.bodyX = +18.0F * D * spr;
            out.headAddX = 0.0F;
            out.armWeight = 0.0F; // Let vanilla brisk arm swing drive shoulders cleanly!
            out.rightElbowX = -20.0F * D;
            out.leftElbowX = -20.0F * D;
            out.elbowWeight = spr;
        } else {
            // Relaxed athletic unarmed idle with subtle breathing sway when standing still (0 lock when walking!)
            out.bodyX = +1.5F * D * standFactor * (0.5F + 0.5F * breath);
            out.rightArmX = (-4.0F + 1.5F * breath) * D;
            out.rightArmZ = (+7.0F + 0.8F * breathCos) * D;
            out.rightElbowX = -10.0F * D;
            out.leftArmX = (-4.0F - 1.5F * breath) * D;
            out.leftArmZ = (-7.0F - 0.8F * breathCos) * D;
            out.leftElbowX = -10.0F * D;
            out.armWeight = standFactor * 0.72F;
            out.elbowWeight = standFactor * 0.65F;
        }
        out.legWeight = 0.0F;
        out.kneeWeight = 0.0F;
        out.overrideVanilla = false;
        out.firstPersonCameraRollDeg = 0.0F;
        out.preserveVanillaLeftArm = false;
    }

    private static void fillActionPose(FullBodyPose p, NightSkyActionType action, float alpha, boolean dual) {
        KeyPose idle = dual ? KP_DUAL_IDLE : KP_1H_IDLE;
        switch (action) {
            case ATTACK_1 -> {
                // Nhịp 1 (0.24s): Tay Phải bổ chéo từ trên-phải -> dưới-trái!
                KeyPose wind = dual ? KP_DUAL_H1_WIND : KP_1H_H1_WIND;
                KeyPose mid = dual ? KP_DUAL_H1_MID : KP_1H_H1_MID;
                KeyPose end = dual ? KP_DUAL_H1_END : KP_1H_H1_END;
                if (alpha < 0.22F) {
                    lerpKeyPose(p, idle, wind, easeOutCubic(alpha / 0.22F), 1.0F, 0.86F, 0.86F);
                } else if (alpha < 0.42F) {
                    lerpKeyPose(p, wind, mid, easeOutQuart((alpha - 0.22F) / 0.20F), 1.0F, 0.88F, 0.88F);
                } else if (alpha < 0.64F) {
                    lerpKeyPose(p, mid, end, easeOutQuart((alpha - 0.42F) / 0.22F), 1.0F, 0.88F, 0.88F);
                } else {
                    applyKeyPose(p, end, 1.0F, 0.86F, 0.86F);
                }
            }
            case ATTACK_2 -> {
                // Nhịp 2 (0.24s): 1H = Hất chéo ngược | Song Kiếm = Tay Trái chém ngược từ trên-trái -> dưới-phải!
                if (!dual) {
                    if (alpha < 0.23F) {
                        lerpKeyPose(p, KP_1H_H1_END, KP_1H_H2_DIP, easeOutCubic(alpha / 0.23F), 1.0F, 0.86F, 0.86F);
                    } else if (alpha < 0.60F) {
                        lerpKeyPose(p, KP_1H_H2_DIP, KP_1H_H2_END, easeOutQuart((alpha - 0.23F) / 0.37F), 1.0F, 0.88F, 0.88F);
                    } else {
                        applyKeyPose(p, KP_1H_H2_END, 1.0F, 0.85F, 0.85F);
                    }
                } else {
                    if (alpha < 0.22F) {
                        lerpKeyPose(p, KP_DUAL_H1_END, KP_DUAL_H2_WIND, easeOutCubic(alpha / 0.22F), 1.0F, 0.86F, 0.86F);
                    } else if (alpha < 0.42F) {
                        lerpKeyPose(p, KP_DUAL_H2_WIND, KP_DUAL_H2_MID, easeOutQuart((alpha - 0.22F) / 0.20F), 1.0F, 0.88F, 0.88F);
                    } else if (alpha < 0.64F) {
                        lerpKeyPose(p, KP_DUAL_H2_MID, KP_DUAL_H2_END, easeOutQuart((alpha - 0.42F) / 0.22F), 1.0F, 0.88F, 0.88F);
                    } else {
                        applyKeyPose(p, KP_DUAL_H2_END, 1.0F, 0.85F, 0.85F);
                    }
                }
            }
            case ATTACK_3 -> {
                // Nhịp 3 (0.28s): 1H = Xoạc rộng vươn tay quét ngang tầm rộng (00:22) | Song Kiếm = Twin Horizontal Sweep
                if (!dual) {
                    if (alpha < 0.26F) {
                        lerpKeyPose(p, KP_1H_H2_END, KP_1H_H3_COIL, easeOutCubic(alpha / 0.26F), 1.0F, 0.90F, 0.90F);
                    } else if (alpha < 0.64F) {
                        float t = easeOutExpo((alpha - 0.26F) / 0.38F);
                        lerpKeyPose(p, KP_1H_H3_COIL, KP_1H_H3_LUNGE_WIDE, t, 1.0F, 0.92F, 0.92F);
                        p.fovOffsetDeg = Mth.sin(t * Mth.PI) * 3.4F;
                    } else {
                        lerpKeyPose(p, KP_1H_H3_LUNGE_WIDE, KP_1H_IDLE, smootherstep((alpha - 0.64F) / 0.36F) * 0.55F, 1.0F, 0.86F, 0.86F);
                    }
                } else {
                    if (alpha < 0.24F) {
                        lerpKeyPose(p, KP_DUAL_H2_END, KP_DUAL_H3_WIND, easeOutCubic(alpha / 0.24F), 1.0F, 0.90F, 0.90F);
                    } else if (alpha < 0.62F) {
                        float t = easeOutExpo((alpha - 0.24F) / 0.38F);
                        lerpKeyPose(p, KP_DUAL_H3_WIND, KP_DUAL_H3_CROSS, t, 1.0F, 0.92F, 0.92F);
                        p.fovOffsetDeg = Mth.sin(t * Mth.PI) * 3.2F;
                    } else {
                        lerpKeyPose(p, KP_DUAL_H3_CROSS, KP_DUAL_IDLE, smootherstep((alpha - 0.62F) / 0.38F) * 0.55F, 1.0F, 0.86F, 0.86F);
                    }
                }
            }
            case ATTACK_4 -> {
                // Nhịp 4 (0.32s): 1H = Chùng thấp -> Bật nhảy co gối -> Quỳ một gối bổ đất (00:12–00:14) | Song Kiếm = Đâm kép
                if (!dual) {
                    if (alpha < 0.16F) {
                        lerpKeyPose(p, KP_1H_H3_LUNGE_WIDE, KP_1H_H4_PREP, easeOutCubic(alpha / 0.16F), 1.0F, 0.90F, 0.90F);
                    } else if (alpha < 0.42F) {
                        lerpKeyPose(p, KP_1H_H4_PREP, KP_1H_H4_LEAP, easeOutCubic((alpha - 0.16F) / 0.26F), 1.0F, 0.92F, 0.92F);
                    } else if (alpha < 0.62F) {
                        float t = easeOutQuart((alpha - 0.42F) / 0.20F);
                        lerpKeyPose(p, KP_1H_H4_LEAP, KP_1H_H4_SLAM, t, 1.0F, 0.96F, 0.96F);
                        p.fovOffsetDeg = Mth.sin(t * Mth.PI) * 4.0F;
                    } else if (alpha < 0.80F) {
                        applyKeyPose(p, KP_1H_H4_SLAM, 1.0F, 0.96F, 0.96F);
                    } else {
                        lerpKeyPose(p, KP_1H_H4_SLAM, KP_1H_IDLE, smootherstep((alpha - 0.80F) / 0.20F), 1.0F, 0.88F, 0.88F);
                    }
                } else {
                    if (alpha < 0.26F) {
                        float u = easeOutCubic(alpha / 0.26F);
                        lerpKeyPose(p, KP_DUAL_H3_CROSS, KP_DUAL_H4_COIL, u, 1.0F, 0.92F, 0.92F);
                        p.fovOffsetDeg = -2.0F * u;
                    } else if (alpha < 0.60F) {
                        float u = easeOutExpo((alpha - 0.26F) / 0.34F);
                        lerpKeyPose(p, KP_DUAL_H4_COIL, KP_DUAL_H4_THRUST, u, 1.0F, 0.94F, 0.94F);
                        p.fovOffsetDeg = Mth.lerp(u, -2.0F, +4.2F);
                    } else if (alpha < 0.74F) {
                        applyKeyPose(p, KP_DUAL_H4_THRUST, 1.0F, 0.94F, 0.94F);
                        p.fovOffsetDeg = +3.2F * (1.0F - (alpha - 0.60F) / 0.14F);
                    } else {
                        lerpKeyPose(p, KP_DUAL_H4_THRUST, KP_DUAL_IDLE, smootherstep((alpha - 0.74F) / 0.26F), 1.0F, 0.88F, 0.88F);
                    }
                }
            }
            case ATTACK_5 -> {
                // Nhịp 5 (0.46s): 1H = Vorpal Strike | Song Kiếm = STARBURST CROSS X-Finisher (kèm 0.06s hit-stop hold!)
                if (!dual) {
                    if (alpha < 0.26F) {
                        float u = easeOutCubic(alpha / 0.26F);
                        lerpKeyPose(p, KP_1H_IDLE, KP_1H_H3_COIL, u, 1.0F, 0.92F, 0.92F);
                        p.fovOffsetDeg = -2.4F * u;
                    } else if (alpha < 0.54F) {
                        float u = easeOutExpo((alpha - 0.26F) / 0.28F);
                        lerpKeyPose(p, KP_1H_H3_COIL, KP_1H_H3_THRUST, u, 1.0F, 0.94F, 0.94F);
                        p.fovOffsetDeg = Mth.lerp(u, -2.4F, +4.8F);
                    } else if (alpha < 0.67F) {
                        // 0.06s impact hit-stop hold!
                        applyKeyPose(p, KP_1H_H3_THRUST, 1.0F, 0.94F, 0.94F);
                        p.fovOffsetDeg = +3.6F;
                    } else {
                        lerpKeyPose(p, KP_1H_H3_THRUST, KP_1H_IDLE, smootherstep((alpha - 0.67F) / 0.33F), 1.0F, 0.88F, 0.88F);
                    }
                } else {
                    if (alpha < 0.24F) {
                        float u = easeOutCubic(alpha / 0.24F);
                        lerpKeyPose(p, KP_DUAL_H4_THRUST, KP_DUAL_H5_WIND, u, 1.0F, 0.92F, 0.92F);
                        p.fovOffsetDeg = -2.6F * u;
                    } else if (alpha < 0.46F) {
                        float u = easeOutExpo((alpha - 0.24F) / 0.22F);
                        lerpKeyPose(p, KP_DUAL_H5_WIND, KP_DUAL_H5_CROSS, u, 1.0F, 0.96F, 0.96F);
                        p.fovOffsetDeg = Mth.lerp(u, -2.6F, +5.2F);
                    } else if (alpha < 0.59F) {
                        // 0.06s impact hit-stop hold (0.13 * 0.46s ≈ 0.06s) khóa chữ X rực sáng!
                        applyKeyPose(p, KP_DUAL_H5_CROSS, 1.0F, 0.96F, 0.96F);
                        p.fovOffsetDeg = +4.6F;
                    } else {
                        float u = smootherstep((alpha - 0.59F) / 0.41F);
                        lerpKeyPose(p, KP_DUAL_H5_CROSS, KP_DUAL_IDLE, u, 1.0F, 0.88F, 0.88F);
                        p.fovOffsetDeg = +4.6F * (1.0F - u);
                    }
                }
            }
            case DASH_THRUST -> {
                // Sonic Leap / Dash Thrust: lao đâm xuyên siêu tốc (Song Kiếm đâm kép!)
                KeyPose coil = dual ? KP_DUAL_H4_COIL : KP_1H_H3_COIL;
                KeyPose thrust = dual ? KP_DUAL_H4_THRUST : KP_1H_H3_THRUST;
                if (alpha < 0.24F) {
                    float u = easeOutCubic(alpha / 0.24F);
                    lerpKeyPose(p, idle, coil, u, 1.0F, 0.92F, 0.92F);
                    p.fovOffsetDeg = -2.2F * u;
                } else if (alpha < 0.56F) {
                    float u = easeOutExpo((alpha - 0.24F) / 0.32F);
                    lerpKeyPose(p, coil, thrust, u, 1.0F, 0.94F, 0.94F);
                    p.fovOffsetDeg = Mth.lerp(u, -2.2F, +4.8F);
                } else if (alpha < 0.72F) {
                    applyKeyPose(p, thrust, 1.0F, 0.94F, 0.94F);
                    p.fovOffsetDeg = +3.6F * (1.0F - (alpha - 0.56F) / 0.16F);
                } else {
                    lerpKeyPose(p, thrust, idle, smootherstep((alpha - 0.72F) / 0.28F), 1.0F, 0.88F, 0.88F);
                }
            }
            case AIR_SLASH -> {
                if (!dual) {
                    if (alpha < 0.28F) {
                        lerpKeyPose(p, idle, KP_1H_H4_LEAP, easeOutCubic(alpha / 0.28F), 1.0F, 0.90F, 0.90F);
                    } else if (alpha < 0.58F) {
                        lerpKeyPose(p, KP_1H_H4_LEAP, KP_1H_H4_SLAM, easeOutQuart((alpha - 0.28F) / 0.30F), 1.0F, 0.94F, 0.94F);
                    } else if (alpha < 0.78F) {
                        applyKeyPose(p, KP_1H_H4_SLAM, 1.0F, 0.94F, 0.94F);
                    } else {
                        lerpKeyPose(p, KP_1H_H4_SLAM, idle, smootherstep((alpha - 0.78F) / 0.22F), 1.0F, 0.88F, 0.88F);
                    }
                } else {
                    KeyPose start = KP_DUAL_H4_LEAP;
                    KeyPose finish = KP_DUAL_H5_CROSS;
                    if (alpha < 0.24F) {
                        lerpKeyPose(p, idle, start, easeOutCubic(alpha / 0.24F), 1.0F, 0.88F, 0.88F);
                    } else {
                        lerpKeyPose(p, start, finish, easeOutExpo(Mth.clamp((alpha - 0.24F) / 0.56F, 0.0F, 1.0F)), 1.0F, 0.90F, 0.90F);
                    }
                }
            }
            case CROUCH_UPPERCUT -> {
                KeyPose dip = dual ? KP_DUAL_H5_CROSS : KP_1H_H2_DIP;
                KeyPose rise = dual ? KP_DUAL_H4_LEAP : KP_1H_H2_END;
                if (alpha < 0.24F) {
                    lerpKeyPose(p, idle, dip, easeOutCubic(alpha / 0.24F), 1.0F, 0.88F, 0.88F);
                } else if (alpha < 0.62F) {
                    lerpKeyPose(p, dip, rise, easeOutExpo((alpha - 0.24F) / 0.38F), 1.0F, 0.90F, 0.90F);
                } else {
                    lerpKeyPose(p, rise, idle, smootherstep((alpha - 0.62F) / 0.38F), 1.0F, 0.86F, 0.86F);
                }
            }
            case WEAPON_ART_1 -> {
                // Tuyệt Kỹ 1 (Golden Crescent Style): Quét xoay tròn 360° -> Nhảy bổ Slam (Song Kiếm X-Slam)!
                KeyPose spinPose = dual ? KP_DUAL_H1_END : KP_1H_H1_END;
                KeyPose leap = dual ? KP_DUAL_H4_LEAP : KP_1H_H4_LEAP;
                KeyPose slam = dual ? KP_DUAL_H4_SLAM : KP_1H_H4_SLAM;
                if (alpha < 0.44F) {
                    float spinT = alpha / 0.44F;
                    applyKeyPose(p, spinPose, 1.0F, 0.92F, 0.92F);
                    p.rootYawDeg = -360.0F * smootherstep(spinT);
                    p.fovOffsetDeg = Mth.sin(spinT * Mth.PI) * 3.6F;
                } else if (alpha < 0.64F) {
                    lerpKeyPose(p, spinPose, leap, easeOutCubic((alpha - 0.44F) / 0.20F), 1.0F, 0.92F, 0.92F);
                } else if (alpha < 0.80F) {
                    float u = easeOutQuart((alpha - 0.64F) / 0.16F);
                    lerpKeyPose(p, leap, slam, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = Mth.sin(u * Mth.PI) * 4.5F;
                } else {
                    lerpKeyPose(p, slam, idle, smootherstep((alpha - 0.80F) / 0.20F), 1.0F, 0.88F, 0.88F);
                }
            }
            case WEAPON_ART_2 -> {
                // Tuyệt Kỹ 2 (Starburst Eclipse): Nâng kiếm qua đầu tụ lực -> Bổ ngang/Chém X hủy diệt!
                KeyPose raise = dual ? KP_DUAL_ULT_P1 : KP_1H_ULT_P1;
                KeyPose cleave = dual ? KP_DUAL_H5_CROSS : KP_1H_ULT_P2;
                if (alpha < 0.34F) {
                    float u = easeOutCubic(alpha / 0.34F);
                    lerpKeyPose(p, idle, raise, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = -4.2F * u;
                } else if (alpha < 0.56F) {
                    float u = easeOutQuart((alpha - 0.34F) / 0.22F);
                    lerpKeyPose(p, raise, cleave, u, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = Mth.lerp(u, -4.2F, +6.4F);
                } else if (alpha < 0.78F) {
                    applyKeyPose(p, cleave, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = +5.0F * (1.0F - (alpha - 0.56F) / 0.22F);
                } else {
                    lerpKeyPose(p, cleave, idle, smootherstep((alpha - 0.78F) / 0.22F), 1.0F, 0.90F, 0.90F);
                }
            }
            case PARRY_DEFLECT -> {
                // Royal Parry Counter 2 nhịp (Beat 1 gạt bung -> Beat 2 chém phản công chữ X!)
                KeyPose guard = dual ? KP_DUAL_FRONT_GUARD : KP_1H_FRONT_GUARD;
                KeyPose beat1 = dual ? KP_DUAL_PARRY_BEAT1 : KP_1H_PARRY_BEAT1;
                KeyPose mid = dual ? KP_DUAL_H1_MID : KP_1H_H1_MID;
                KeyPose beat2 = dual ? KP_DUAL_H5_CROSS : KP_1H_PARRY_BEAT2;
                if (alpha < 0.34F) {
                    float u = easeOutExpo(alpha / 0.34F);
                    lerpKeyPose(p, guard, beat1, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = -2.2F * Mth.sin(u * Mth.PI);
                } else if (alpha < 0.54F) {
                    float u = easeOutQuart((alpha - 0.34F) / 0.20F);
                    lerpKeyPose(p, beat1, mid, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = Mth.lerp(u, 0.0F, +4.8F);
                } else if (alpha < 0.78F) {
                    float u = easeOutExpo((alpha - 0.54F) / 0.24F);
                    lerpKeyPose(p, mid, beat2, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = +4.8F * (1.0F - u * 0.45F);
                } else {
                    lerpKeyPose(p, beat2, idle, smootherstep((alpha - 0.78F) / 0.22F), 1.0F, 0.90F, 0.90F);
                }
            }
            case SHEATHE -> {
                // 3 Pha cất kiếm lên vỏ đeo chéo sau lưng Kirito!
                KeyPose p1 = dual ? KP_DUAL_SHEATHE_P1 : KP_SHEATHE_P1;
                if (alpha < 0.33F) {
                    lerpKeyPose(p, idle, p1, easeOutCubic(alpha / 0.33F), 1.0F, 0.90F, 0.90F);
                } else if (alpha < 0.76F) {
                    lerpKeyPose(p, p1, KP_SHEATHE_P2, smootherstep((alpha - 0.33F) / 0.43F), 1.0F, 0.90F, 0.90F);
                } else {
                    lerpKeyPose(p, KP_SHEATHE_P2, KP_SHEATHED_IDLE, smootherstep((alpha - 0.76F) / 0.24F), 1.0F, 0.90F, 0.90F);
                }
            }
            case UNSHEATHE -> {
                // Rút kiếm nhanh dứt khoát từ sau vai lên thế thủ Kirito!
                KeyPose p1 = dual ? KP_DUAL_SHEATHE_P1 : KP_SHEATHE_P1;
                if (alpha < 0.30F) {
                    lerpKeyPose(p, KP_SHEATHED_IDLE, KP_SHEATHE_P2, easeOutCubic(alpha / 0.30F), 1.0F, 0.90F, 0.90F);
                } else if (alpha < 0.64F) {
                    lerpKeyPose(p, KP_SHEATHE_P2, p1, easeOutExpo((alpha - 0.30F) / 0.34F), 1.0F, 0.92F, 0.92F);
                } else {
                    lerpKeyPose(p, p1, idle, easeOutQuart((alpha - 0.64F) / 0.36F), 1.0F, 0.90F, 0.90F);
                }
            }
            case DOUBLE_CIRCULAR -> {
                // Kirito Dual Blades — Double Circular (2 vòng xoáy 360° ngược chiều liên tiếp!)
                if (alpha < 0.44F) {
                    float u = alpha / 0.44F;
                    lerpKeyPose(p, KP_DUAL_H1_WIND, KP_DUAL_H1_END, easeOutQuart(u), 1.0F, 0.94F, 0.94F);
                    p.rootYawDeg = -360.0F * smootherstep(u);
                    p.fovOffsetDeg = Mth.sin(u * Mth.PI) * 3.8F;
                } else if (alpha < 0.86F) {
                    float u = (alpha - 0.44F) / 0.42F;
                    lerpKeyPose(p, KP_DUAL_H2_WIND, KP_DUAL_H2_END, easeOutQuart(u), 1.0F, 0.96F, 0.96F);
                    p.rootYawDeg = +360.0F * smootherstep(u);
                    p.fovOffsetDeg = Mth.sin(u * Mth.PI) * 4.4F;
                } else {
                    float u = smootherstep((alpha - 0.86F) / 0.14F);
                    lerpKeyPose(p, KP_DUAL_H5_CROSS, idle, u, 1.0F, 0.90F, 0.90F);
                }
            }
            case STARBURST_STREAM -> {
                // Kirito Dual Blades — STARBURST STREAM (16 Liên Trảm Huyền Thoại · 2.40s · 100% F5 <-> FPP!)
                if (alpha < 0.77F) {
                    float scaled = (alpha / 0.77F) * 14.0F;
                    int beat = Math.min(13, (int) scaled);
                    float bt = Mth.clamp(scaled - beat, 0.0F, 1.0F);
                    float e = easeOutQuart(bt);
                    switch (beat % 6) {
                        case 0 -> lerpKeyPose(p, KP_DUAL_H1_WIND, KP_DUAL_H1_END, e, 1.0F, 0.94F, 0.94F);
                        case 1 -> lerpKeyPose(p, KP_DUAL_H2_WIND, KP_DUAL_H2_END, e, 1.0F, 0.94F, 0.94F);
                        case 2 -> lerpKeyPose(p, KP_DUAL_H3_WIND, KP_DUAL_H3_CROSS, e, 1.0F, 0.96F, 0.96F);
                        case 3 -> lerpKeyPose(p, KP_DUAL_H4_COIL, KP_DUAL_H4_THRUST, e, 1.0F, 0.96F, 0.96F);
                        case 4 -> lerpKeyPose(p, KP_DUAL_H5_WIND, KP_DUAL_H5_CROSS, e, 1.0F, 0.96F, 0.96F);
                        default -> {
                            lerpKeyPose(p, KP_DUAL_H1_END, KP_DUAL_H2_END, e, 1.0F, 0.96F, 0.96F);
                            p.rootYawDeg = -360.0F * smootherstep(bt);
                        }
                    }
                    p.fovOffsetDeg = 1.6F + 1.8F * Mth.sin(bt * Mth.PI);
                } else if (alpha < 0.87F) {
                    // Nhát 15: Hất Song Kiếm Chữ X lên trời (`Twin X-Uppercut`)!
                    float u = easeOutCubic((alpha - 0.77F) / 0.10F);
                    lerpKeyPose(p, KP_DUAL_H5_CROSS, KP_DUAL_ULT_P1, u, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = Mth.lerp(u, +2.0F, -3.6F);
                } else if (alpha < 0.95F) {
                    // Nhát 16 FINISHER: Phóng Song Kiếm Xuyên Phá Bùng Nổ (`Starburst Stream Finisher`)!
                    float u = easeOutExpo((alpha - 0.87F) / 0.08F);
                    lerpKeyPose(p, KP_DUAL_H4_COIL, KP_DUAL_H4_THRUST, u, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = Mth.lerp(u, -3.6F, +5.8F);
                } else {
                    float u = smootherstep((alpha - 0.95F) / 0.05F);
                    lerpKeyPose(p, KP_DUAL_H4_THRUST, idle, u, 1.0F, 0.92F, 0.92F);
                    p.fovOffsetDeg = +5.8F * (1.0F - u);
                }
            }
        }
    }

    /**
     * Điền 7 tham số vị trí & góc xoay của Vỏ Kiếm Xanh Navy gắn trên hông (`hm.body`) theo đúng 3 pha Excalibur:
     * `[0..2] = (tx, ty, tz)`, `[3..5] = (rxDeg, ryDeg, rzDeg)`, `[6] = slideOffsetPx` (trượt dọc trục vỏ khi cất/rút).
     * Khi `rightHipMirror == true`, tự động phản xạ đối xứng sang hông phải cho thanh kiếm phụ (Song Kiếm Night-Sky!).
     */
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

        if (action == NightSkyActionType.SHEATHE && actionAlpha > 0.001F && actionAlpha < 0.999F) {
            if (actionAlpha < 0.33F) {
                float u = easeOutCubic(actionAlpha / 0.33F);
                tx = Mth.lerp(u, +0.295F, +0.160F);
                ty = Mth.lerp(u, +0.656F, +0.450F);
                tz = Mth.lerp(u, -0.055F, -0.440F);
                rx = Mth.lerp(u, 56.0F, 48.0F);
                ry = Mth.lerp(u, +10.0F, -14.0F);
                rz = Mth.lerp(u, -8.0F, +8.0F);
            } else if (actionAlpha < 0.76F) {
                float u = smootherstep((actionAlpha - 0.33F) / 0.43F);
                float slideU = easeOutCubic(Mth.clamp((actionAlpha - 0.33F) / 0.39F, 0.0F, 1.0F));
                tx = Mth.lerp(u, +0.160F, +0.240F);
                ty = Mth.lerp(u, +0.450F, +0.560F);
                tz = Mth.lerp(u, -0.440F, -0.220F);
                rx = Mth.lerp(u, 48.0F, 52.0F);
                ry = Mth.lerp(u, -14.0F, 0.0F);
                rz = Mth.lerp(u, +8.0F, -2.0F);
                slidePx = Mth.lerp(slideU, -16.5F, 0.0F);
            } else {
                float u = smootherstep((actionAlpha - 0.76F) / 0.24F);
                tx = Mth.lerp(u, +0.240F, +0.295F);
                ty = Mth.lerp(u, +0.560F, +0.656F);
                tz = Mth.lerp(u, -0.220F, -0.055F);
                rx = Mth.lerp(u, 52.0F, 56.0F);
                ry = Mth.lerp(u, 0.0F, +10.0F);
                rz = Mth.lerp(u, -2.0F, -8.0F);
            }
        } else if (action == NightSkyActionType.UNSHEATHE && actionAlpha > 0.001F && actionAlpha < 0.999F) {
            if (actionAlpha < 0.30F) {
                float u = easeOutCubic(actionAlpha / 0.30F);
                tx = Mth.lerp(u, +0.295F, +0.210F);
                ty = Mth.lerp(u, +0.656F, +0.510F);
                tz = Mth.lerp(u, -0.055F, -0.320F);
                rx = Mth.lerp(u, 56.0F, 48.0F);
                ry = Mth.lerp(u, +10.0F, -10.0F);
                rz = Mth.lerp(u, -8.0F, +4.0F);
                slidePx = Mth.lerp(u, 0.0F, -15.5F);
            } else {
                float u = smootherstep((actionAlpha - 0.30F) / 0.70F);
                tx = Mth.lerp(u, +0.210F, +0.295F);
                ty = Mth.lerp(u, +0.510F, +0.656F);
                tz = Mth.lerp(u, -0.320F, -0.055F);
                rx = Mth.lerp(u, 48.0F, 56.0F);
                ry = Mth.lerp(u, -10.0F, +10.0F);
                rz = Mth.lerp(u, +4.0F, -8.0F);
            }
        } else if (sheatheBlend > 0.55F) {
            float run = smootherstep(Mth.clamp(Math.max(sprintBlend, (walkSpeed - 0.18F) * 2.5F), 0.0F, 1.0F));
            if (run > 0.001F) {
                tx = Mth.lerp(run, +0.295F, +0.290F);
                ty = Mth.lerp(run, +0.656F, +0.597F);
                tz = Mth.lerp(run, -0.055F, -0.078F);
                rx = Mth.lerp(run, 56.0F, 66.0F);
                ry = Mth.lerp(run, +10.0F, +22.0F);
                rz = Mth.lerp(run, -8.0F, -8.0F);
            }
            float crouch = smootherstep(crouchBlend);
            if (crouch > 0.001F) {
                tx = Mth.lerp(crouch, tx, +0.290F);
                ty = Mth.lerp(crouch, ty, +0.487F);
                tz = Mth.lerp(crouch, tz, -0.355F);
                rx = Mth.lerp(crouch, rx, 44.0F);
                ry = Mth.lerp(crouch, ry, +22.0F);
                rz = Mth.lerp(crouch, rz, -8.0F);
            }
        }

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

    private static void fillDrawnSprintPose(FullBodyPose p, boolean dual) {
        p.reset();
        if (!dual) {
            // Đơn Kiếm 1H Sprint (SAO Fatal Bullet 00:04, 00:06–00:08):
            // Thân đổ về trước +22°, đầu thẳng 0°, tay phải ép chuôi dọc hông sau-phải (+44°/-12°/+16°, khuỷu -16°)
            // kéo lưỡi kiếm dài ra sau-phải (-140°/-14°), tay trái gập nhẹ đối trọng trước-trái (-22°/+8°/-18°, khuỷu -28°), 0% rung sin!
            p.rootTranslateY = -0.0750F;
            p.bodyX = +22.0F * D;
            p.headAddX = 0.0F;
            p.headAddY = 0.0F;
            p.headAddZ = 0.0F;

            p.rightArmX = +44.0F * D;
            p.rightArmY = -12.0F * D;
            p.rightArmZ = +16.0F * D;
            p.rightElbowX = -16.0F * D;
            p.rightArmPosZ = +0.45F;
            p.rightBladePitchDeg = -140.0F;
            p.rightBladeRollDeg = -14.0F;
            p.rightBladeYawDeg = 0.0F;

            p.leftArmX = -22.0F * D;
            p.leftArmY = +8.0F * D;
            p.leftArmZ = -18.0F * D;
            p.leftElbowX = -28.0F * D;
            p.leftArmPosZ = -0.25F;
            p.fovOffsetDeg = 1.6F;
            return;
        }
        // Kirito Song Kiếm High-Speed Dash Sprint:
        // Hạ trọng tâm -1.5px (-0.09375F), thân đổ mạnh +24° về trước, đầu nhìn thẳng 0°,
        // cánh tay vuốt ra sau dọc sườn (+46°, yaw ±10°, mở ±18°, khuỷu -18°),
        // mũi kiếm xuôi thẳng dọc cánh tay về sau (-138°, ±6° -> TipY=+0.40, 0% chĩa ngang, 0% chạm đất)!
        p.rootTranslateY = -0.09375F;
        p.bodyX = +24.0F * D;
        p.headAddX = 0.0F;
        p.headAddY = 0.0F;
        p.headAddZ = 0.0F;

        p.rightArmX = +46.0F * D;
        p.rightArmY = -10.0F * D;
        p.rightArmZ = +18.0F * D;
        p.rightElbowX = -18.0F * D;
        p.rightArmPosZ = +0.50F;
        p.rightBladePitchDeg = KIRITO_SPRINT_BLADE_P;
        p.rightBladeRollDeg = KIRITO_SPRINT_BLADE_R;
        p.rightBladeYawDeg = 0.0F;

        p.leftArmX = +46.0F * D;
        p.leftArmY = +10.0F * D;
        p.leftArmZ = -18.0F * D;
        p.leftElbowX = -18.0F * D;
        p.leftArmPosZ = +0.50F;
        p.leftBladePitchDeg = KIRITO_SPRINT_BLADE_P;
        p.leftBladeRollDeg = -KIRITO_SPRINT_BLADE_R;
        p.leftBladeYawDeg = 0.0F;
        p.fovOffsetDeg = 2.0F;
    }

    private static void fillSheathedRunPose(FullBodyPose p, boolean dual) {
        p.reset();
        p.armWeight = 0.0F;
        p.legWeight = 0.0F;
        p.elbowWeight = 1.0F;
        p.kneeWeight = 0.0F;
        p.bodyX = +18.0F * D;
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
        p.bodyY = dual ? 0.0F : +0.120F;
        p.bodyZ = 0.0F;
        p.rightLegX = -0.436F;
        p.leftLegX = +0.436F;
        p.rightLegY = 0.0F;
        p.leftLegY = 0.0F;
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

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeOutCubic(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - u * u * u;
    }

    private static float easeOutQuart(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - u * u * u * u;
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return (x >= 1.0F) ? 1.0F : (1.0F - (float) Math.pow(2.0, -10.0 * x));
    }
}

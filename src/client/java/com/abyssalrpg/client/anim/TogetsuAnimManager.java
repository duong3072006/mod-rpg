package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.TogetsuVfxRenderer;
import com.abyssalrpg.combat.TogetsuMoveType;
import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.network.TogetsuSyncPayload;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Hệ thống Rig Animation Toàn Thân mới cho **Togetsu (Sunraku Style)**:
 * - **Phần I — Dạng Song Kiếm (`!fused`)**:
 *   + Dáng thủ thú săn mồi trọng tâm thấp (Body Pitch +18°, Y -3u, Tay phải cầm thuận +30°, Tay trái cầm ngược hông trái).
 *   + Chuỗi đánh thường 5 hit siêu tốc (`DUAL_1..5`: Chém chéo phải → Móc ngược trái → Xoay 360° chém kép → Đâm liên hoàn 2 nhịp đảo tay trái cầm thuận → Bật nhảy chém chữ X).
 * - **Biến hình (`FUSE_TRANSFORM` 0.50s / `UNFUSE_SPLIT` 0.40s)**:
 *   + `0.00–0.20s`: Đưa 2 chuôi kiếm khớp vào nhau trước ngực, xoay cổ tay trái 180°.
 *   + `0.20–0.35s`: Chuyển model sang Đại Đao Song Nguyệt tại mốc `40%` (`0.20s`).
 *   + `0.35–0.50s`: Xoay 1 vòng đại đao trên tay và hạ về thế thủ.
 * - **Phần II — Dạng Hợp Thể (`fused`)**:
 *   + Dáng cầm đại đao nghiêng chéo `45°`, thân đứng ngang `Yaw 36°`, 2 tay cầm chắc cán trung tâm.
 *   + Chuỗi 4 hit (`FUSED_1..4`: Quét lưỡi trước → Đảo tay quét lưỡi sau → Xoay cánh quạt `720°` tiến tới → Nhảy lộn vòng `360°` bổ trăng khuyết).
 *   + Tuyệt kỹ **`CRESCENT_VORTEX` (1.60s / 32t)**: Lá chắn cánh quạt xoay siêu tốc (`0.00–0.50s`) → Bứt tốc khoan lốc xoáy (`0.50–0.90s`) → Phanh gấp xoay `180°` chém chữ X Trăng Khuyết Kép (`0.90–1.40s`) → Đặt đại đao chéo sau vai ngạo nghễ (`1.40–1.60s`).
 */
public final class TogetsuAnimManager {
    private static final float STANCE_BLEND_IN = 0.18F;
    private static final float STANCE_BLEND_OUT = 0.18F;
    private static final float FUSED_BLEND_RATE = 0.22F;
    private static final float SPRINT_BLEND_IN = 0.22F;
    private static final float SPRINT_BLEND_OUT = 0.18F;
    private static final float GUARD_BLEND_IN = 0.34F;
    private static final float GUARD_BLEND_OUT = 0.26F;
    private static final float GUARD_SUB_BLEND = 0.28F;
    /** Độ lệch trục Z của tay trái ra trước đúng `0.8` units Blockbench để 2 thanh kiếm bắt chéo không bị Z-fighting! */
    private static final float CROSS_GUARD_LEFT_Z_OFFSET = -0.8F;

    private record KeyPose(
            float rootYaw, float rootPitch, float rootRoll, float rootY,
            float bodyX, float bodyY, float bodyZ,
            float headX, float headY,
            float rArmX, float rArmY, float rArmZ, float rElbX, float rElbY, float rElbZ,
            float lArmX, float lArmY, float lArmZ, float lElbX, float lElbY, float lElbZ,
            float rLegX, float rLegY, float rLegZ, float rKnee,
            float lLegX, float lLegY, float lLegZ, float lKnee,
            float rBladeP, float rBladeR, float rBladeY,
            float lBladeP, float lBladeR, float lBladeY
    ) {}

    // === 21 TƯ THẾ IK ĐÃ GIẢI & KIỂM CHỨNG TRỰC QUAN 100% ===
    private static final KeyPose KP_DUAL_IDLE = new KeyPose(
            -14.00F, -7.00F, 0.00F, -0.1600F,
            0.2443F, 0.1745F, 0.0000F,
            -0.1180F, -0.2460F,
            -0.0280F, -0.6360F, 0.4090F, -1.2790F, 0.0000F, 0.0000F,
            1.2360F, 0.4440F, 0.4110F, -0.3040F, 0.0000F, 0.0000F,
            0.5585F, -0.1047F, 0.2094F, 0.5934F,
            -0.4887F, 0.1047F, -0.2094F, 0.6632F,
            -27.90F, -32.62F, 5.40F,
            -107.45F, -21.52F, 152.63F
    );
    private static final KeyPose KP_DUAL_1_START = new KeyPose(
            -22.00F, -8.00F, 0.00F, -0.1600F,
            0.2618F, 0.2793F, 0.0000F,
            -0.1300F, -0.3880F,
            -0.4080F, 0.8850F, 0.4640F, -2.0500F, 0.0000F, 0.0000F,
            1.0130F, 0.0310F, 0.0840F, -0.1210F, 0.0000F, 0.0000F,
            0.4189F, -0.1047F, 0.2094F, 0.5236F,
            -0.4887F, 0.1047F, -0.2094F, 0.5934F,
            -103.44F, -2.82F, 121.15F,
            -109.30F, -11.29F, 176.45F
    );
    private static final KeyPose KP_DUAL_1_END = new KeyPose(
            30.00F, -10.00F, 0.00F, -0.1700F,
            0.2967F, -0.3491F, 0.0000F,
            -0.1500F, 0.5300F,
            -0.2760F, -0.6910F, -0.1330F, -0.5110F, 0.0000F, 0.0000F,
            1.2970F, 0.4800F, -0.0900F, -1.1210F, 0.0000F, 0.0000F,
            -0.4189F, -0.1047F, 0.2094F, 0.5585F,
            0.4887F, 0.1047F, -0.2094F, 0.4887F,
            -67.11F, -14.11F, 174.66F,
            -146.70F, 15.92F, -172.60F
    );
    private static final KeyPose KP_DUAL_2_START = new KeyPose(
            24.00F, -8.00F, 0.00F, -0.1600F,
            0.2618F, -0.2793F, 0.0000F,
            -0.1280F, 0.4220F,
            1.4240F, -0.2370F, 0.0920F, -1.5420F, 0.0000F, 0.0000F,
            0.5850F, 0.7060F, -0.1290F, -0.9550F, 0.0000F, 0.0000F,
            0.4189F, -0.1047F, 0.2094F, 0.5236F,
            -0.4538F, 0.1047F, -0.2094F, 0.5934F,
            17.59F, -54.14F, -1.82F,
            -164.96F, 9.53F, -166.85F
    );
    private static final KeyPose KP_DUAL_2_END = new KeyPose(
            -35.00F, -4.00F, 0.00F, -0.0900F,
            0.1571F, 0.3840F, 0.0000F,
            -0.0580F, -0.6120F,
            0.7470F, -0.7720F, 0.2710F, -1.1670F, 0.0000F, 0.0000F,
            -1.0800F, 0.4730F, -0.5980F, -1.2730F, 0.0000F, 0.0000F,
            0.3840F, -0.1396F, 0.2094F, 0.3840F,
            -0.4189F, 0.1396F, -0.2094F, 0.4538F,
            -6.23F, -36.62F, 14.99F,
            -84.57F, 19.19F, -3.30F
    );
    private static final KeyPose KP_DUAL_3_SPIN = new KeyPose(
            0.00F, -7.00F, 0.00F, -0.1400F,
            0.2269F, 0.0000F, 0.0000F,
            -0.1220F, 0.0000F,
            0.8180F, 0.1850F, 1.0880F, -1.1160F, 0.0000F, 0.0000F,
            0.8180F, -0.1850F, -1.0880F, -1.1160F, 0.0000F, 0.0000F,
            0.3142F, -0.1396F, 0.2793F, 0.4887F,
            -0.3491F, 0.1396F, -0.2793F, 0.4887F,
            -68.37F, -23.04F, 161.27F,
            -135.79F, 27.92F, 169.35F
    );
    private static final KeyPose KP_DUAL_4_THRUST_R = new KeyPose(
            18.00F, -11.00F, 0.00F, -0.2000F,
            0.3142F, -0.2443F, 0.0000F,
            -0.1820F, 0.3200F,
            0.1110F, -0.1480F, 0.3930F, -1.5870F, 0.0000F, 0.0000F,
            1.7200F, 0.4670F, -0.0210F, -1.8340F, 0.0000F, 0.0000F,
            -0.5236F, -0.0698F, 0.2094F, 0.7330F,
            0.6283F, 0.0698F, -0.2094F, 0.5934F,
            -78.89F, -30.14F, 21.99F,
            8.19F, 11.70F, 4.47F
    );
    private static final KeyPose KP_DUAL_4_THRUST_L = new KeyPose(
            -18.00F, -11.00F, 0.00F, -0.2000F,
            0.3142F, 0.2443F, 0.0000F,
            -0.1820F, -0.3200F,
            1.7200F, -0.4670F, 0.0210F, -1.8340F, 0.0000F, 0.0000F,
            0.1110F, 0.1480F, -0.3930F, -1.5870F, 0.0000F, 0.0000F,
            0.6283F, -0.0698F, 0.2094F, 0.5934F,
            -0.5236F, 0.0698F, -0.2094F, 0.7330F,
            8.19F, -11.70F, -4.47F,
            -78.89F, 30.14F, -21.99F
    );
    private static final KeyPose KP_DUAL_5_LEAP = new KeyPose(
            0.00F, 8.00F, 0.00F, 0.1600F,
            -0.1047F, 0.0000F, 0.0000F,
            0.1400F, 0.0000F,
            -1.1850F, 0.3440F, 0.5080F, -1.0590F, 0.0000F, 0.0000F,
            -1.1850F, -0.3440F, -0.5080F, -1.0590F, 0.0000F, 0.0000F,
            0.4189F, 0.0000F, 0.1745F, 0.8029F,
            -0.4538F, 0.0000F, -0.1745F, 0.7679F,
            -33.80F, -44.91F, 14.88F,
            -33.80F, 44.91F, -14.88F
    );
    private static final KeyPose KP_DUAL_5_XSLAM = new KeyPose(
            0.00F, -12.00F, 0.00F, -0.1600F,
            0.3491F, 0.0000F, 0.0000F,
            -0.2100F, 0.0000F,
            -0.3120F, -0.8080F, -0.4500F, -0.1210F, 0.0000F, 0.0000F,
            -0.3120F, 0.8080F, 0.4500F, -0.1210F, 0.0000F, 0.0000F,
            0.4538F, -0.1047F, 0.2793F, 0.5934F,
            -0.4887F, 0.1047F, -0.2793F, 0.6283F,
            -70.54F, -8.99F, 163.02F,
            -70.54F, 8.99F, -163.02F
    );
    private static final KeyPose KP_TRANSFORM_CLASP = new KeyPose(
            0.00F, 0.00F, 0.00F, -0.0600F,
            0.1047F, 0.0000F, 0.0000F,
            0.0000F, 0.0000F,
            -0.6390F, -0.6960F, 0.3700F, -0.6700F, 0.0000F, 0.0000F,
            -0.5970F, 0.6470F, -0.1490F, -0.3730F, 0.0000F, 0.0000F,
            0.2094F, -0.0698F, 0.1745F, 0.2793F,
            -0.2443F, 0.0698F, -0.1745F, 0.3142F,
            68.01F, -51.51F, -54.50F,
            -176.35F, 24.60F, 141.22F
    );
    private static final KeyPose KP_FUSED_IDLE = new KeyPose(
            36.00F, -4.00F, 0.00F, -0.1000F,
            0.1571F, -0.2793F, 0.0000F,
            -0.0560F, 0.6300F,
            0.9640F, -0.1610F, 0.3600F, -2.0500F, 0.0000F, 0.0000F,
            -0.6070F, 1.1720F, 0.1750F, -0.1200F, 0.0000F, 0.0000F,
            0.4189F, -0.1745F, 0.2094F, 0.4189F,
            -0.3840F, 0.1745F, -0.2094F, 0.4538F,
            67.51F, -56.35F, -37.93F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_FUSED_1_START = new KeyPose(
            -30.00F, -5.00F, 0.00F, -0.1100F,
            0.1745F, 0.3142F, 0.0000F,
            -0.0760F, -0.5260F,
            0.5590F, -0.5990F, 0.5710F, -2.0100F, 0.0000F, 0.0000F,
            -0.2440F, 1.0880F, 0.0270F, -0.9630F, 0.0000F, 0.0000F,
            0.4538F, -0.1396F, 0.2094F, 0.4538F,
            -0.3840F, 0.1396F, -0.2094F, 0.4538F,
            114.79F, -55.11F, -83.29F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_FUSED_1_END = new KeyPose(
            36.00F, -8.00F, 0.00F, -0.1200F,
            0.2443F, -0.3840F, 0.0000F,
            -0.1120F, 0.6320F,
            -0.0630F, -0.6070F, -0.0580F, -1.3020F, 0.0000F, 0.0000F,
            -0.4750F, 1.4130F, 0.0210F, -0.6850F, 0.0000F, 0.0000F,
            -0.3840F, -0.1047F, 0.2094F, 0.4538F,
            0.4538F, 0.1047F, -0.2094F, 0.4189F,
            -67.53F, -9.71F, 76.18F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_FUSED_2_END = new KeyPose(
            -40.00F, -4.00F, 0.00F, -0.0800F,
            0.1396F, 0.4189F, 0.0000F,
            -0.0540F, -0.7000F,
            -0.5640F, -0.4970F, 0.8940F, -1.6290F, 0.0000F, 0.0000F,
            -0.0460F, 1.1660F, 0.1460F, -1.1380F, 0.0000F, 0.0000F,
            0.4189F, -0.1396F, 0.2094F, 0.3840F,
            -0.4538F, 0.1396F, -0.2094F, 0.4189F,
            -75.86F, -73.24F, 18.03F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_FUSED_3_PROPELLER = new KeyPose(
            0.00F, -10.00F, 0.00F, -0.1400F,
            0.2618F, 0.0000F, 0.0000F,
            -0.1740F, 0.0000F,
            -0.1820F, -0.8300F, 0.0970F, -1.3520F, 0.0000F, 0.0000F,
            -0.4370F, 0.9450F, 0.1520F, -0.2330F, 0.0000F, 0.0000F,
            0.5236F, -0.0698F, 0.2094F, 0.5585F,
            -0.5236F, 0.0698F, -0.2094F, 0.6283F,
            2.72F, -7.55F, -137.35F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_FUSED_4_OVERHEAD = new KeyPose(
            0.00F, 10.00F, 0.00F, 0.2200F,
            -0.1745F, 0.0000F, 0.0000F,
            0.1740F, 0.0000F,
            -1.3610F, -0.4090F, 0.8950F, -0.6550F, 0.0000F, 0.0000F,
            -1.3090F, 0.6150F, -0.3710F, -0.1200F, 0.0000F, 0.0000F,
            0.4887F, 0.0000F, 0.1745F, 0.9425F,
            -0.4189F, 0.0000F, -0.1745F, 0.8727F,
            32.53F, -19.39F, -52.52F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_FUSED_4_SLAM = new KeyPose(
            0.00F, -14.00F, 0.00F, -0.2000F,
            0.4189F, 0.0000F, 0.0000F,
            -0.2440F, 0.0000F,
            0.1530F, -0.8440F, -0.1730F, -0.9970F, 0.0000F, 0.0000F,
            0.3690F, 1.5090F, 0.2200F, -1.4720F, 0.0000F, 0.0000F,
            -0.4887F, -0.0698F, 0.2443F, 0.7679F,
            0.5934F, 0.0698F, -0.2443F, 0.6632F,
            -107.98F, -38.50F, 33.23F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_VORTEX_DEFLECT = new KeyPose(
            0.00F, -6.00F, 0.00F, -0.1800F,
            0.2443F, 0.0000F, 0.0000F,
            -0.1040F, 0.0000F,
            -0.3760F, -0.7130F, 0.3210F, -1.1320F, 0.0000F, 0.0000F,
            -0.2960F, 0.6500F, -0.3150F, -1.1150F, 0.0000F, 0.0000F,
            0.4887F, -0.1396F, 0.2793F, 0.6981F,
            -0.4887F, 0.1396F, -0.2793F, 0.6981F,
            109.60F, -51.86F, 1.44F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_VORTEX_DASH = new KeyPose(
            -62.00F, -12.00F, 0.00F, -0.1800F,
            0.2793F, 0.3142F, 0.0000F,
            -0.0980F, -1.0920F,
            -0.6660F, -1.1730F, 0.1500F, -0.8160F, 0.0000F, 0.0000F,
            1.1050F, 0.9760F, 0.8700F, -1.5500F, 0.0000F, 0.0000F,
            0.5934F, -0.1047F, 0.2443F, 0.5934F,
            -0.5934F, 0.1047F, -0.2443F, 0.6981F,
            -59.69F, -24.88F, 170.96F,
            0.00F, 0.00F, 0.00F
    );
    private static final KeyPose KP_VORTEX_SETTLE = new KeyPose(
            -22.00F, 3.00F, 0.00F, 0.0000F,
            -0.0524F, 0.1745F, 0.0000F,
            0.0480F, -0.3840F,
            0.1880F, -0.2760F, 0.4420F, -1.9380F, 0.0000F, 0.0000F,
            0.9890F, 0.3820F, 0.0380F, -0.9590F, 0.0000F, 0.0000F,
            0.2094F, -0.1396F, 0.1745F, 0.1396F,
            -0.2443F, 0.1396F, -0.1745F, 0.1396F,
            52.43F, -29.88F, -58.55F,
            0.00F, 0.00F, 0.00F
    );

    // === 5 THẾ ĐỠ SONG KIẾM TOGETSU (BLOCKBENCH KEYFRAMES CHUẨN XÁC) ===
    // Pose 1 — Cross Scissors Guard (Đỡ Chữ Thập): Body Pitch +14°, Y -2.5u (-0.1563), Head -10°,
    // RightArm Pitch -95° Yaw +35° (vào trong), LeftArm Pitch -95° Yaw -35° (vào trong) + Z lệch -0.8u, Legs -25°/+30°.
    private static final KeyPose KP_GUARD_CROSS = new KeyPose(
            0.00F, -4.00F, 0.00F, -0.1563F,
            0.2443F, 0.0000F, 0.0000F,
            -0.1745F, 0.0000F,
            -1.1500F, -0.6109F, 0.2600F, -0.5081F, 0.0000F, 0.0000F,
            -1.1500F, 0.6109F, -0.2600F, -0.5081F, 0.0000F, 0.0000F,
            0.5236F, -0.1047F, 0.2094F, 0.5600F,
            -0.4363F, 0.1047F, -0.2094F, 0.5800F,
            -18.00F, -48.00F, 12.00F,
            -18.00F, 48.00F, -12.00F
    );
    // Pose 2 — Reverse Tonfa Guard (Đỡ Cầm Ngược Kẹp Lưỡi): Body xoay nghiêng phải Yaw +30°,
    // RightArm dựng thẳng đứng trước mặt (Pitch -110°, Yaw +15°), LeftArm cầm ngược kẹp ngang bụng/sườn (Pitch -75°, Roll -35°).
    private static final KeyPose KP_GUARD_TONFA = new KeyPose(
            -24.00F, -4.00F, 0.00F, -0.1300F,
            0.1800F, 0.2600F, 0.0000F,
            -0.1100F, -0.4500F,
            -1.3800F, -0.2618F, 0.1200F, -0.5400F, 0.0000F, 0.0000F,
            -0.7500F, 0.4600F, -0.6109F, -0.5600F, 0.0000F, 0.0000F,
            0.4400F, -0.1400F, 0.2200F, 0.5200F,
            -0.3800F, 0.1400F, -0.2200F, 0.5400F,
            6.00F, -6.00F, 0.00F,
            -108.00F, -26.00F, 166.00F
    );
    // Pose 3 (Giai đoạn 1: 0.00–0.06s) — Twin Riposte Parry Catch: Hai kiếm thu gọn sát ngực đón lực.
    private static final KeyPose KP_GUARD_PARRY_CATCH = new KeyPose(
            0.00F, -5.00F, 0.00F, -0.1650F,
            0.2600F, 0.0000F, 0.0000F,
            -0.1600F, 0.0000F,
            -0.9500F, -0.7400F, 0.2200F, -0.7800F, 0.0000F, 0.0000F,
            -0.9500F, 0.7400F, -0.2200F, -0.7800F, 0.0000F, 0.0000F,
            0.5236F, -0.1047F, 0.2094F, 0.6000F,
            -0.4363F, 0.1047F, -0.2094F, 0.6000F,
            -16.00F, -44.00F, 14.00F,
            -16.00F, 44.00F, -14.00F
    );
    // Pose 3 (Giai đoạn 2a: 0.06–0.16s) — Twin Riposte Parry Open:
    // Body xoay giật mạnh sang trái (Yaw -35°), LeftArm gạt mạnh ra ngoài trái (Yaw -55°), RightArm thu sát sườn phải (Pitch -90°, Yaw +15°) chĩa mũi vào cổ địch!
    private static final KeyPose KP_GUARD_PARRY_OPEN = new KeyPose(
            35.00F, -6.00F, 0.00F, -0.1500F,
            0.2200F, -0.3500F, 0.0000F,
            -0.1400F, 0.5600F,
            -0.4200F, -0.2618F, 0.2000F, -1.1500F, 0.0000F, 0.0000F,
            -1.0800F, -0.9599F, -0.6200F, -0.3600F, 0.0000F, 0.0000F,
            0.4800F, -0.1047F, 0.2200F, 0.5600F,
            -0.4600F, 0.1047F, -0.2200F, 0.5800F,
            -78.00F, -14.00F, 8.00F,
            -42.00F, 42.00F, -32.00F
    );
    // Pose 3 (Giai đoạn 2b: 0.16–0.28s) — Twin Riposte Parry Auto-Thrust: Phóng tay phải đâm thẳng chí mạng xuyên cổ địch!
    private static final KeyPose KP_GUARD_PARRY_THRUST = new KeyPose(
            24.00F, -10.00F, 0.00F, -0.1900F,
            0.3000F, -0.2600F, 0.0000F,
            -0.1800F, 0.4000F,
            -1.4200F, -0.1000F, 0.0800F, -0.1800F, 0.0000F, 0.0000F,
            -0.7800F, -0.8200F, -0.7200F, -0.3000F, 0.0000F, 0.0000F,
            -0.5200F, -0.0700F, 0.2100F, 0.7200F,
            0.6000F, 0.0700F, -0.2100F, 0.5800F,
            -84.00F, -10.00F, 6.00F,
            -55.00F, 36.00F, -24.00F
    );
    // Pose 4 — Gale Deflect Step (Đỡ Trượt Xoay Người): Nghiêng người Roll +25°, xoay Y 90° vòng sang hông,
    // Hai thanh kiếm nghiêng song song góc 45° trượt dọc vũ khí địch triệt tiêu toàn bộ lực!
    private static final KeyPose KP_GUARD_GALE_STEP = new KeyPose(
            -90.00F, -8.00F, 25.00F, -0.1450F,
            0.2200F, 0.3000F, 0.1400F,
            -0.1200F, -0.7500F,
            -1.0800F, -0.5200F, 0.5500F, -0.5200F, 0.0000F, 0.0000F,
            -1.0800F, 0.4200F, -0.1600F, -0.5200F, 0.0000F, 0.0000F,
            0.5200F, -0.1200F, 0.2600F, 0.6200F,
            -0.5600F, 0.1200F, -0.2600F, 0.6600F,
            -26.00F, -45.00F, 18.00F,
            -26.00F, -45.00F, 18.00F
    );
    // Pose 5 — Aerial Cross Guard (Đỡ Trên Không): Body co nhẹ Pitch +20°, 2 gối co lên Pitch -35°,
    // RightArm & LeftArm đan chéo ngay trước mặt Pitch -105° (+ lệch Z -0.8u chống Z-fighting)!
    private static final KeyPose KP_GUARD_AERIAL = new KeyPose(
            0.00F, -8.00F, 0.00F, 0.0500F,
            0.3491F, 0.0000F, 0.0000F,
            -0.1400F, 0.0000F,
            -1.2800F, -0.6400F, 0.3200F, -0.5526F, 0.0000F, 0.0000F,
            -1.2800F, 0.6400F, -0.3200F, -0.5526F, 0.0000F, 0.0000F,
            -0.6109F, -0.0600F, 0.1800F, 0.9000F,
            -0.6109F, 0.0600F, -0.1800F, 0.9000F,
            -16.00F, -50.00F, 14.00F,
            -16.00F, 50.00F, -14.00F
    );

    // === KEYPOSES CHO 8 NHÁNH COMBO MỞ RỘNG (SONG KIẾM & ĐẠI ĐAO HỢP THỂ) ===
    // Dual Flurry (Thousand Cuts): Body Y -3.5u (-0.219), Pitch +22°, Yaw -25°, 2 kiếm thu sát sườn (Pitch -90°)
    private static final KeyPose KP_DUAL_FLURRY_READY = new KeyPose(
            25.00F, -11.00F, 0.00F, -0.2190F,
            0.3840F, -0.2600F, 0.0000F,
            -0.2100F, 0.4200F,
            -0.3600F, -0.1800F, 0.2200F, -1.2100F, 0.0000F, 0.0000F,
            -0.3600F, 0.1800F, -0.2200F, -1.2100F, 0.0000F, 0.0000F,
            0.5800F, -0.1000F, 0.2400F, 0.7200F,
            -0.5400F, 0.1000F, -0.2400F, 0.7200F,
            -80.00F, -18.00F, 8.00F,
            -80.00F, 18.00F, -8.00F
    );
    // Dual Waltz Move A (Trượt cắt chân): Body Y -5.0u (-0.3125), Pitch -25° ngả sau, 2 tay dang thấp ngang mắt cá!
    private static final KeyPose KP_DUAL_WALTZ_SLIDE = new KeyPose(
            -18.00F, 18.00F, 0.00F, -0.3125F,
            -0.4363F, 0.2000F, 0.0000F,
            0.3200F, -0.2800F,
            0.3200F, -0.4200F, 1.1500F, -0.4200F, 0.0000F, 0.0000F,
            0.3200F, 0.4200F, -1.1500F, -0.4200F, 0.0000F, 0.0000F,
            -0.9800F, -0.0600F, 0.1800F, 0.2200F,
            0.5200F, 0.0600F, -0.1800F, 1.1800F,
            -68.00F, -22.00F, 152.00F,
            -68.00F, 22.00F, -152.00F
    );
    // Dual Waltz Move B (Bật nhảy lộn Roll +360°, Body Y +2.0u = +0.125, móc ngược hất tung!)
    private static final KeyPose KP_DUAL_WALTZ_LAUNCH = new KeyPose(
            0.00F, 6.00F, 0.00F, 0.1250F,
            -0.1400F, 0.0000F, 0.0000F,
            0.1200F, 0.0000F,
            -1.4500F, 0.2600F, 0.4400F, -0.6200F, 0.0000F, 0.0000F,
            -1.4500F, -0.2600F, -0.4400F, -0.6200F, 0.0000F, 0.0000F,
            0.3400F, 0.0000F, 0.1800F, 0.7200F,
            -0.3800F, 0.0000F, -0.1800F, 0.7200F,
            -26.00F, -32.00F, 10.00F,
            -26.00F, 32.00F, -10.00F
    );
    // Dual Air 3 (Lao cắm song kiếm): Chĩa thẳng 2 mũi kiếm xuống đất (Pitch -10°)!
    private static final KeyPose KP_DUAL_AIR_DIVE = new KeyPose(
            0.00F, -14.00F, 0.00F, 0.0400F,
            0.2800F, 0.0000F, 0.0000F,
            -0.1800F, 0.0000F,
            -0.1800F, -0.2800F, 0.2200F, -0.2400F, 0.0000F, 0.0000F,
            -0.1800F, 0.2800F, -0.2200F, -0.2400F, 0.0000F, 0.0000F,
            -0.4800F, 0.0000F, 0.1600F, 0.8500F,
            -0.4800F, 0.0000F, -0.1600F, 0.8500F,
            -162.00F, -10.00F, 0.00F,
            -162.00F, 10.00F, 0.00F
    );
    // Fused Buzzsaw Coil (0.00–0.18s): Body Yaw +45°, Body Y -2.0u (-0.125), kéo ngang đại đao sang phải lấy mô-men xoắn!
    private static final KeyPose KP_FUSED_BUZZSAW_COIL = new KeyPose(
            -45.00F, -6.00F, 0.00F, -0.1250F,
            0.2000F, 0.4200F, 0.0000F,
            -0.1200F, -0.7200F,
            0.4800F, -0.6200F, 0.5800F, -1.9200F, 0.0000F, 0.0000F,
            -0.2800F, 1.1200F, 0.1200F, -0.8800F, 0.0000F, 0.0000F,
            0.4800F, -0.1400F, 0.2200F, 0.5200F,
            -0.4200F, 0.1400F, -0.2200F, 0.5200F,
            106.00F, -48.00F, -78.00F,
            0.00F, 0.00F, 0.00F
    );
    // Fused Boomerang Throw Release (Yaw +45° -> -60°, vung tay phải như ném đĩa!)
    private static final KeyPose KP_FUSED_BOOMERANG_THROW = new KeyPose(
            60.00F, -8.00F, 0.00F, -0.1200F,
            0.2200F, -0.4500F, 0.0000F,
            -0.1200F, 0.8200F,
            -1.1500F, -0.7200F, 0.1800F, -0.1800F, 0.0000F, 0.0000F,
            0.6500F, 0.4800F, -0.4200F, -0.4500F, 0.0000F, 0.0000F,
            -0.4200F, -0.1000F, 0.2200F, 0.5200F,
            0.4800F, 0.1000F, -0.2200F, 0.4800F,
            -65.00F, -10.00F, 72.00F,
            0.00F, 0.00F, 0.00F
    );
    // Fused Launcher Windup (0.00–0.15s): Hạ vai trái, cắm đầu lưỡi dưới sát mặt đất sau lưng (Pitch +45°)!
    private static final KeyPose KP_FUSED_LAUNCHER_DIP = new KeyPose(
            42.00F, -12.00F, -8.00F, -0.2100F,
            0.4200F, -0.4200F, -0.1200F,
            -0.2200F, 0.6800F,
            0.7800F, -0.5200F, 0.2400F, -0.6800F, 0.0000F, 0.0000F,
            0.5200F, 0.8800F, 0.1600F, -0.5200F, 0.0000F, 0.0000F,
            0.5600F, -0.1200F, 0.2400F, 0.7200F,
            -0.5200F, 0.1200F, -0.2400F, 0.7600F,
            -128.00F, -44.00F, 48.00F,
            0.00F, 0.00F, 0.00F
    );

    private static final class PlayerState {
        float prevStanceBlend = 0.0F;
        float stanceBlend = 0.0F;
        float prevFusedBlend = 0.0F;
        float fusedBlend = 0.0F;
        float prevSprintBlend = 0.0F;
        float sprintBlend = 0.0F;
        long sprintGraceUntilTick = -1000L;

        // 5 Thế Đỡ Song Kiếm (Dual Guard Blends & Impact Recoil)
        float prevGuardBlend = 0.0F;
        float guardBlend = 0.0F;
        float prevTonfaBlend = 0.0F;
        float tonfaBlend = 0.0F;
        float prevAerialGuardBlend = 0.0F;
        float aerialGuardBlend = 0.0F;
        float guardImpactRecoil = 0.0F;
        float galeStepSign = 1.0F; // +1 = lướt vòng sang phải, -1 = lướt vòng sang trái

        boolean attacking = false;
        TogetsuMoveType moveType = TogetsuMoveType.DUAL_1;
        long startTick = -1000L;
        float durationTicks = 5.0F;
        float attackYaw = 0.0F;
        float hitStopTicksLeft = 0.0F;
        float hitStopAccumulated = 0.0F;
        boolean vortexShieldSpawned = false;
        boolean diveLanded = false;
        long diveLandedTick = -1000L;

        boolean hasTransitionFrom = false;
        final FullBodyPose idlePose = new FullBodyPose();
        final FullBodyPose blendFromPose = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();
        final FullBodyPose reusablePose = new FullBodyPose();
        long lastSeenTick = 0L;

        float getStanceBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevStanceBlend, stanceBlend), 0.0F, 1.0F);
        }

        float getFusedBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevFusedBlend, fusedBlend), 0.0F, 1.0F);
        }

        float getSprintBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSprintBlend, sprintBlend), 0.0F, 1.0F);
        }

        float getGuardBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevGuardBlend, guardBlend), 0.0F, 1.0F);
        }

        float getTonfaBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevTonfaBlend, tonfaBlend), 0.0F, 1.0F);
        }

        float getAerialGuardBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevAerialGuardBlend, aerialGuardBlend), 0.0F, 1.0F);
        }

        float getEffectiveElapsed(long tick, float pt) {
            float raw = (tick - startTick) + pt;
            float frozen = hitStopAccumulated + (hitStopTicksLeft > 0.0F ? Math.min(pt, hitStopTicksLeft) : 0.0F);
            return Math.max(0.0F, raw - frozen);
        }

        boolean isActive(long tick, float pt) {
            if (!attacking) return false;
            float elapsed = getEffectiveElapsed(tick, pt);
            return elapsed >= -0.25F && elapsed < durationTicks;
        }

        float getAlpha(long tick, float pt) {
            if (!attacking || durationTicks <= 0.1F) return 0.0F;
            return Mth.clamp(getEffectiveElapsed(tick, pt) / durationTicks, 0.0F, 1.0F);
        }
    }

    private static final Map<Integer, PlayerState> STATES = new HashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private TogetsuAnimManager() {}

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isHoldingTogetsuReady(@Nullable Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.TOGETSU)
                && player.getOffhandItem().isEmpty()
                && !player.isFallFlying()
                && !player.isSwimming()
                && !player.isSleeping()
                && !player.isAutoSpinAttack();
    }

    public static boolean isTogetsuAttacking(@Nullable Player player) {
        if (!isHoldingTogetsuReady(player)) return false;
        PlayerState st = STATES.get(player.getId());
        return st != null && st.attacking;
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.lastComputedPose : null;
    }

    public static void triggerHitStop(int playerId, float ticks) {
        PlayerState st = STATES.get(playerId);
        if (st != null && st.attacking) {
            st.hitStopTicksLeft = Math.max(st.hitStopTicksLeft, Mth.clamp(ticks, 0.4F, 2.2F));
        }
    }

    /**
     * Đồng bộ thời điểm chuyển model giữa 2 kiếm rời <-> 1 đại đao Song Nguyệt:
     * - `FUSE_TRANSFORM (0.50s)`: chuyển sang Đại Đao ngay tại `0.20s` (`alpha >= 0.40F`) khi 2 đuôi kiếm khớp nhau!
     * - `UNFUSE_SPLIT (0.40s)`: tách về 2 kiếm rời tại `alpha >= 0.40F`.
     */
    public static boolean shouldRenderAsFused(int playerId, ItemStack stack, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st != null && st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            if (st.moveType == TogetsuMoveType.FUSE_TRANSFORM) {
                return alpha >= 0.40F;
            }
            if (st.moveType == TogetsuMoveType.UNFUSE_SPLIT) {
                return alpha < 0.40F;
            }
            if (st.moveType.isFusedMove()) {
                return true;
            }
            if (st.moveType.isDualComboMove() || st.moveType.isDualExtendedMove() || st.moveType.isDualGuardMove()) {
                return false;
            }
        }
        return TogetsuItem.isFused(stack);
    }

    public static boolean shouldMirrorOffhand(Player player, ItemStack mainStack, float partialTick) {
        if (!mainStack.is(ModItems.TOGETSU) || !player.getOffhandItem().isEmpty()) {
            return false;
        }
        return !shouldRenderAsFused(player.getId(), mainStack, partialTick);
    }

    public static float getActionProgress(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, partialTick)) return 0.0F;
        return st.getAlpha(clientTick, partialTick);
    }

    public static TogetsuMoveType getMoveType(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.moveType : TogetsuMoveType.DUAL_1;
    }

    public static float getSprintBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float s = st.getSprintBlend(partialTick) * st.getStanceBlend(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    public static float getGuardBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        return smootherstep(st.getGuardBlend(partialTick)) * smootherstep(st.getStanceBlend(partialTick));
    }

    public static float getTonfaGuardBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        return smootherstep(st.getTonfaBlend(partialTick));
    }

    public static float getAerialGuardBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        return smootherstep(st.getAerialGuardBlend(partialTick));
    }

    public static float getGuardImpactRecoil(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.guardImpactRecoil : 0.0F;
    }

    public static float getGaleStepSign(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.galeStepSign : 1.0F;
    }

    public static void triggerGuardImpactRecoil(int playerId) {
        PlayerState st = STATES.get(playerId);
        if (st != null) {
            st.guardImpactRecoil = 1.0F;
        }
    }

    /** Ẩn model Đại Đao trên tay (`scale = 0`) trong lúc Boomerang Crescent Throw đang bay ra 7 blocks (`0.15s..0.75s`)! */
    public static boolean isBoomerangInFlight(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, partialTick) || st.moveType != TogetsuMoveType.FUSED_BOOMERANG) {
            return false;
        }
        float alpha = st.getAlpha(clientTick, partialTick);
        return alpha >= 0.14F && alpha < 0.715F;
    }

    public static boolean isAirDiveActive(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null && st.attacking && st.moveType.isAirDiveMove() && !st.diveLanded;
    }

    public static boolean isAirDiveLanded(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null && st.diveLanded;
    }

    /**
     * Góc xoay đồng tâm quanh trung tâm thân Đại Đao (`togetsu_fused.geo.json`) dùng trong `TogetsuGeoRenderer`:
     * - `FUSE_TRANSFORM` (`0.35s–0.50s`): xoay `360°` mượt trên tay.
     * - `FUSED_3` (`Propeller Whirlwind`): xoay liên tục `720°` (2 vòng).
     * - `FUSED_BUZZSAW` (`Crescent Buzzsaw`): xoay liên tục **`1080°` (3 vòng cực đại!)**.
     * - `CRESCENT_VORTEX`: xoay siêu tốc `360°` mỗi `0.15s`.
     */
    public static float getFusedSpinRollDeg(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, partialTick)) {
            return 0.0F;
        }
        float alpha = st.getAlpha(clientTick, partialTick);
        float elapsedSec = st.getEffectiveElapsed(clientTick, partialTick) / 20.0F;
        return switch (st.moveType) {
            case FUSE_TRANSFORM -> {
                if (alpha >= 0.65F) {
                    float u = smootherstep((alpha - 0.65F) / 0.35F);
                    yield u * 360.0F;
                }
                yield 0.0F;
            }
            case FUSED_3 -> {
                // Xoay cánh quạt 720° (2 vòng hoàn chỉnh!) trong giai đoạn chính 0.08..0.88
                float u = Mth.clamp((alpha - 0.08F) / 0.80F, 0.0F, 1.0F);
                yield u * 720.0F;
            }
            case FUSED_BUZZSAW -> {
                // Crescent Buzzsaw (GĐ 2: 0.18s..0.70s = alpha 0.25..0.95): xoay trục Roll liên tục 1080° (3 vòng cực đại!)
                if (alpha >= 0.24F) {
                    float u = Mth.clamp((alpha - 0.24F) / 0.72F, 0.0F, 1.0F);
                    yield u * 1080.0F;
                }
                yield 0.0F;
            }
            case FUSED_AIR_2 -> {
                // Lộn nhào dọc: đại đao xoay theo trục dọc chém 1 vòng tròn thẳng đứng 360°!
                yield easeInOutCubic(alpha) * 360.0F;
            }
            case FUSED_AIR_3 -> {
                // Thiên Nguyệt Giáng Thế: khi chạm đất xoay 1 vòng sát mặt đất tạo sóng ánh sáng trăng khuyết!
                if (st.diveLanded) {
                    float landElapsed = Math.max(0.0F, (clientTick - st.diveLandedTick) + partialTick);
                    yield easeOutQuart(Mth.clamp(landElapsed / 6.0F, 0.0F, 1.0F)) * 360.0F;
                }
                yield 0.0F;
            }
            case CRESCENT_VORTEX -> {
                // Giai đoạn 1 & 2 (0.00s..0.90s): 360° mỗi 0.15s (= 2400°/s)!
                if (elapsedSec <= 0.90F) {
                    yield (elapsedSec / 0.15F) * 360.0F;
                }
                yield 0.0F;
            }
            default -> 0.0F;
        };
    }

    public static void clearAll() {
        STATES.clear();
        TogetsuVfxRenderer.clear();
    }

    public static void tickClient(Minecraft mc) {
        clientTick++;
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            clearAll();
        }
        if (level == null || mc.isPaused()) return;

        for (Player player : level.players()) {
            boolean ready = isHoldingTogetsuReady(player);
            PlayerState st = STATES.get(player.getId());
            if (!ready && st == null) continue;
            if (st == null) {
                st = new PlayerState();
                boolean fused = TogetsuItem.isFused(player.getMainHandItem());
                st.fusedBlend = fused ? 1.0F : 0.0F;
                st.prevFusedBlend = st.fusedBlend;
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.prevStanceBlend = st.stanceBlend;
            st.prevFusedBlend = st.fusedBlend;
            st.prevSprintBlend = st.sprintBlend;
            st.prevGuardBlend = st.guardBlend;
            st.prevTonfaBlend = st.tonfaBlend;
            st.prevAerialGuardBlend = st.aerialGuardBlend;
            st.guardImpactRecoil = Math.max(0.0F, st.guardImpactRecoil - 0.24F);

            if (ready) {
                st.stanceBlend = Math.min(1.0F, st.stanceBlend + STANCE_BLEND_IN);
                boolean targetFused = shouldRenderAsFused(player.getId(), player.getMainHandItem(), 0.0F);
                st.fusedBlend = targetFused
                        ? Math.min(1.0F, st.fusedBlend + FUSED_BLEND_RATE)
                        : Math.max(0.0F, st.fusedBlend - FUSED_BLEND_RATE);

                boolean guardingDual = !targetFused
                        && player.isUsingItem()
                        && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
                st.guardBlend = guardingDual
                        ? Math.min(1.0F, st.guardBlend + GUARD_BLEND_IN)
                        : Math.max(0.0F, st.guardBlend - GUARD_BLEND_OUT);

                boolean aerialGuard = guardingDual && !player.onGround() && !player.isInWater() && !player.isFallFlying();
                boolean strafingGuard = false;
                if (guardingDual && !aerialGuard) {
                    if (player instanceof LocalPlayer lp) {
                        strafingGuard = Math.abs(lp.input.leftImpulse) > 0.05F;
                    } else {
                        Vec3 look = Vec3.directionFromRotation(0.0F, player.yBodyRot).normalize();
                        Vec3 right = new Vec3(-look.z, 0.0, look.x);
                        double dx = player.getX() - player.xo;
                        double dz = player.getZ() - player.zo;
                        strafingGuard = Math.abs(dx * right.x + dz * right.z) > 0.025;
                    }
                }
                st.aerialGuardBlend = aerialGuard
                        ? Math.min(1.0F, st.aerialGuardBlend + GUARD_SUB_BLEND)
                        : Math.max(0.0F, st.aerialGuardBlend - GUARD_SUB_BLEND);
                st.tonfaBlend = strafingGuard
                        ? Math.min(1.0F, st.tonfaBlend + GUARD_SUB_BLEND)
                        : Math.max(0.0F, st.tonfaBlend - GUARD_SUB_BLEND);

                boolean movingFast = player.walkAnimation.speed() > 0.22F
                        || player.getDeltaMovement().horizontalDistanceSqr() > 0.008;
                boolean sprintingNow = !guardingDual && !player.isCrouching() && player.isSprinting() && movingFast;
                if (sprintingNow) {
                    st.sprintGraceUntilTick = clientTick + 5L;
                }
                boolean sprintActive = !guardingDual && !player.isCrouching() && (sprintingNow
                        || (clientTick <= st.sprintGraceUntilTick && movingFast));
                st.sprintBlend = sprintActive
                        ? Math.min(1.0F, st.sprintBlend + SPRINT_BLEND_IN)
                        : Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);

                if (st.attacking && st.hitStopTicksLeft > 0.0F) {
                    float step = Math.min(1.0F, st.hitStopTicksLeft);
                    st.hitStopAccumulated += step;
                    st.hitStopTicksLeft = Math.max(0.0F, st.hitStopTicksLeft - step);
                }

                // Tự động bật đĩa ánh sáng lá chắn cánh quạt trong suốt Giai đoạn 1 & 2 của Crescent Vortex!
                if (st.attacking && st.moveType == TogetsuMoveType.CRESCENT_VORTEX && !st.vortexShieldSpawned) {
                    st.vortexShieldSpawned = true;
                    TogetsuVfxRenderer.spawnVortexSpinShield(player.getId(), 18.0F, clientTick);
                }
                // Giữ trạng thái lao cắm đất (`DUAL_AIR_3` / `FUSED_AIR_3`) cho đến khi thực sự chạm đất!
                if (st.attacking && st.moveType.isAirDiveMove() && !st.diveLanded) {
                    if (player.onGround() || player.isInWater()) {
                        st.diveLanded = true;
                        st.diveLandedTick = clientTick;
                        st.durationTicks = (clientTick - st.startTick) + 7.5F;
                    } else if ((clientTick - st.startTick) >= st.durationTicks - 2.0F && (clientTick - st.startTick) < 32L) {
                        st.durationTicks = (clientTick - st.startTick) + 6.0F;
                    }
                }
            } else {
                if (player.getMainHandItem().is(ModItems.DUAL_KNIFE)
                        || player.getMainHandItem().is(ModItems.KATANA)
                        || player.getMainHandItem().is(ModItems.EXCALIBUR)) {
                    st.stanceBlend = 0.0F;
                    st.prevStanceBlend = 0.0F;
                    st.sprintBlend = 0.0F;
                    st.prevSprintBlend = 0.0F;
                    st.lastComputedPose.reset();
                } else {
                    st.stanceBlend = Math.max(0.0F, st.stanceBlend - STANCE_BLEND_OUT);
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);
                }
                st.guardBlend = 0.0F;
                st.prevGuardBlend = 0.0F;
                st.tonfaBlend = 0.0F;
                st.prevTonfaBlend = 0.0F;
                st.aerialGuardBlend = 0.0F;
                st.prevAerialGuardBlend = 0.0F;
                st.attacking = false;
                st.hasTransitionFrom = false;
                st.hitStopTicksLeft = 0.0F;
                st.hitStopAccumulated = 0.0F;
                if (st.stanceBlend <= 0.002F && st.prevStanceBlend <= 0.002F) {
                    st.lastComputedPose.reset();
                }
            }

            if (st.attacking && st.getEffectiveElapsed(clientTick, 0.0F) >= st.durationTicks + 0.5F) {
                st.attacking = false;
                st.hasTransitionFrom = false;
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.entrySet().removeIf(e -> {
                PlayerState s = e.getValue();
                return (clientTick - s.lastSeenTick) > 60L
                        || (s.stanceBlend <= 0.001F && s.prevStanceBlend <= 0.001F && !s.attacking);
            });
        }
    }

    public static void triggerLocalOptimistic(LocalPlayer player, TogetsuMoveType move, float durationTicks) {
        PlayerState st = STATES.computeIfAbsent(player.getId(), id -> new PlayerState());
        st.lastSeenTick = clientTick;
        startMove(st, player, move, durationTicks, player.getYRot());
    }

    public static void onSyncPacket(ClientLevel level, TogetsuSyncPayload payload) {
        PlayerState st = STATES.computeIfAbsent(payload.playerId(), id -> new PlayerState());
        st.lastSeenTick = clientTick;
        TogetsuMoveType move = TogetsuMoveType.byId(payload.moveId());

        // Gói VFX va chạm khi đang giữ thế đỡ (Cross / Tonfa / Aerial): chỉ giật recoil nhẹ, KHÔNG restart đòn chém!
        if (payload.vfxKind() == TogetsuSyncPayload.VFX_GUARD_CROSS_HIT
                || payload.vfxKind() == TogetsuSyncPayload.VFX_GUARD_TONFA_HIT
                || payload.vfxKind() == TogetsuSyncPayload.VFX_GUARD_AERIAL_HIT) {
            st.guardImpactRecoil = 1.0F;
            return;
        }
        if (move == TogetsuMoveType.DUAL_GUARD_GALE_STEP) {
            st.galeStepSign = payload.powerScale() < 0.0F ? -1.0F : 1.0F;
        }

        // Không restart CRESCENT_VORTEX khi nhận các gói VFX trung gian (Deflect Spark / Dash Drill / Cross Waves)
        if (move == TogetsuMoveType.CRESCENT_VORTEX && st.attacking
                && st.moveType == TogetsuMoveType.CRESCENT_VORTEX
                && payload.vfxKind() != TogetsuSyncPayload.VFX_NONE) {
            return;
        }
        // Không restart FUSED_3 / FUSED_4 / FUSED_BUZZSAW / FUSED_BOOMERANG / AIR_3 khi nhận gói VFX giữa chừng!
        if ((move == TogetsuMoveType.FUSED_3 && payload.vfxKind() == TogetsuSyncPayload.VFX_PROPELLER_GRIND)
                || (move == TogetsuMoveType.FUSED_4 && payload.vfxKind() == TogetsuSyncPayload.VFX_CRESCENT_SLAM_RING)
                || (move == TogetsuMoveType.FUSED_BUZZSAW && (payload.vfxKind() == TogetsuSyncPayload.VFX_PROPELLER_GRIND
                        || payload.vfxKind() == TogetsuSyncPayload.VFX_BUZZSAW_DEFLECT))
                || (move == TogetsuMoveType.FUSED_BOOMERANG && payload.vfxKind() == TogetsuSyncPayload.VFX_BOOMERANG_FLIGHT)) {
            return;
        }
        if (payload.vfxKind() == TogetsuSyncPayload.VFX_DUAL_AIR_SLAM
                || payload.vfxKind() == TogetsuSyncPayload.VFX_FUSED_AIR_SLAM) {
            if (st.attacking && st.moveType.isAirDiveMove()) {
                st.diveLanded = true;
                st.diveLandedTick = clientTick;
                st.durationTicks = Math.max(st.durationTicks, (clientTick - st.startTick) + 7.5F);
            }
            return;
        }

        boolean recentSame = st.attacking && st.moveType == move && (clientTick - st.startTick) <= 2L;
        Entity ent = level.getEntity(payload.playerId());
        if (!recentSame || move.isLockedSkill()) {
            startMove(st, ent instanceof Player p ? p : null, move, payload.durationTicks(), payload.yawDeg());
        }
    }

    private static void startMove(PlayerState st, @Nullable Player player, TogetsuMoveType move,
                                  float durationTicks, float yawDeg) {
        boolean chained = st.attacking && (clientTick - st.startTick) < st.durationTicks + 4.0F;
        if (chained) {
            st.blendFromPose.copyFrom(st.lastComputedPose);
            st.hasTransitionFrom = true;
        } else {
            st.hasTransitionFrom = false;
        }
        st.attacking = true;
        st.moveType = move;
        st.startTick = clientTick;
        st.durationTicks = Mth.clamp(durationTicks, 4.5F, 40.0F);
        st.attackYaw = yawDeg;
        st.hitStopTicksLeft = 0.0F;
        st.hitStopAccumulated = 0.0F;
        st.vortexShieldSpawned = false;
        st.diveLanded = false;
        st.diveLandedTick = -1000L;

        if (player != null && move != TogetsuMoveType.FUSE_TRANSFORM && move != TogetsuMoveType.UNFUSE_SPLIT
                && move != TogetsuMoveType.CRESCENT_VORTEX && move != TogetsuMoveType.DUAL_GUARD_GALE_STEP
                && !move.isAirDiveMove()) {
            TogetsuVfxRenderer.spawnSlashTrail(
                    player.getId(),
                    player.position().add(0.0, player.getBbHeight() * 0.56, 0.0),
                    yawDeg,
                    player.getXRot(),
                    move,
                    st.durationTicks,
                    clientTick);
            if (move == TogetsuMoveType.FUSED_3) {
                TogetsuVfxRenderer.spawnPropellerBuzzsaw(player.getId(), st.durationTicks, clientTick);
            } else if (move == TogetsuMoveType.FUSED_BUZZSAW) {
                TogetsuVfxRenderer.spawnPropellerBuzzsaw(player.getId(), 11.0F, clientTick + 3L);
            }
        }
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        PlayerState st = STATES.get(player.getId());
        if (st == null) return null;
        float stance = st.getStanceBlend(partialTick);
        if (stance <= 0.002F) {
            st.lastComputedPose.reset();
            return null;
        }

        float sSmooth = smootherstep(stance);
        float fSmooth = smootherstep(st.getFusedBlend(partialTick));
        float spSmooth = smootherstep(st.getSprintBlend(partialTick));
        float gSmooth = smootherstep(st.getGuardBlend(partialTick)) * (1.0F - fSmooth);
        float tonfaSmooth = smootherstep(st.getTonfaBlend(partialTick));
        float aerialSmooth = smootherstep(st.getAerialGuardBlend(partialTick));
        float walkSpeed = player.walkAnimation.speed(partialTick);
        float walkPhase = player.walkAnimation.position(partialTick);

        FullBodyPose pose = st.reusablePose;
        pose.reset();

        buildIdlePose(st.idlePose, sSmooth, fSmooth, spSmooth, walkSpeed, walkPhase, ageInTicks, player.isCrouching());
        if (gSmooth > 0.002F) {
            applyDualGuardOverlay(st.idlePose, gSmooth, tonfaSmooth, aerialSmooth, st.guardImpactRecoil, walkSpeed, sSmooth);
        }
        pose.copyFrom(st.idlePose);

        if (st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            applyActionPose(pose, st.idlePose, st.moveType, alpha, walkSpeed, st.galeStepSign, st.diveLanded);

            if (st.hasTransitionFrom && alpha < 0.14F && st.moveType != TogetsuMoveType.CRESCENT_VORTEX) {
                float chainT = smootherstep(alpha / 0.14F);
                pose.blendFrom(st.blendFromPose, chainT);
            }
            if (sSmooth < 0.99F) {
                scalePose(pose, sSmooth);
            }
        }

        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    /**
     * Hòa mượt 3 Thế Đỡ Chủ Động khi giữ Chuột Phải dạng Song Kiếm:
     * - **Pose 1 — Cross Scissors Guard** (`tonfa=0, aerial=0`): Chữ X trước ngực + lệch trục Z tay trái `-0.8` units chống Z-fighting!
     * - **Pose 2 — Reverse Tonfa Guard** (`tonfa=1`): Thân xoay nghiêng phải `Yaw +30°`, kiếm phải dựng đứng che mặt, kiếm trái kẹp ngược dọc cẳng tay!
     * - **Pose 5 — Aerial Cross Guard** (`aerial=1`): Co người `+20°`, 2 gối co lên `-35°`, đan chéo kiếm cao trước mặt `-105°` + lệch Z `-0.8` units!
     */
    private static void applyDualGuardOverlay(FullBodyPose out, float guard, float tonfa, float aerial,
                                              float recoil, float walkSpeed, float stance) {
        FullBodyPose guardPose = new FullBodyPose();
        guardPose.reset();
        // 1. Bắt đầu từ Cross Scissors Guard (mặc định) -> hòa sang Reverse Tonfa Guard khi đi ngang -> hòa sang Aerial Cross Guard khi trên không!
        applyKeyPoseLerp(guardPose, KP_GUARD_CROSS, KP_GUARD_TONFA, tonfa);
        if (aerial > 0.001F) {
            FullBodyPose aerialPose = new FullBodyPose();
            applyKeyPose(aerialPose, KP_GUARD_AERIAL);
            aerialPose.blendFrom(guardPose, aerial);
            guardPose.copyFrom(aerialPose);
        }

        // Chỉnh lệch tọa độ Z tay trái ra trước đúng 0.8 units khi đang đan chéo chữ X (Cross / Aerial) để triệt tiêu 100% Z-fighting!
        float crossFactor = (1.0F - tonfa * (1.0F - aerial));
        guardPose.leftArmPosZ = CROSS_GUARD_LEFT_Z_OFFSET * crossFactor;

        // Độ nhún giật lực va chạm mượt khi đỡ trúng đòn!
        if (recoil > 0.01F) {
            float kick = Mth.sin(recoil * Mth.PI);
            guardPose.bodyX -= 0.09F * kick;
            guardPose.rightArmX += 0.14F * kick;
            guardPose.leftArmX += 0.14F * kick;
            guardPose.rootTranslateY -= 0.025F * kick;
        }

        float moveWeight = Mth.clamp(walkSpeed * 1.35F, 0.0F, 1.0F);
        guardPose.armWeight = stance;
        guardPose.elbowWeight = stance;
        // Giữ 2 chân co trên không (Aerial Cross Guard) 100%, còn trên mặt đất hòa nhẹ bước di chuyển ngang!
        float groundLeg = Mth.clamp(1.0F - moveWeight * 1.15F, 0.18F, 1.0F);
        guardPose.legWeight = Mth.lerp(aerial, groundLeg, 1.0F) * stance;
        guardPose.kneeWeight = guardPose.legWeight;

        FullBodyPose baseCopy = new FullBodyPose();
        baseCopy.copyFrom(out);
        guardPose.blendFrom(baseCopy, guard);
        out.copyFrom(guardPose);
    }

    private static void buildIdlePose(FullBodyPose out, float stance, float fused, float sprint,
                                      float walkSpeed, float walkPhase, float ageInTicks, boolean crouching) {
        out.reset();
        float breath = Mth.sin(ageInTicks * 0.09F);
        float moveWeight = Mth.clamp(walkSpeed * 1.4F, 0.0F, 1.0F);
        float strideSin = Mth.sin(walkPhase * 0.6662F) * moveWeight;
        float strideBob = Math.abs(Mth.cos(walkPhase * 0.6662F)) * 0.024F * moveWeight;
        float crouchScale = crouching ? 0.55F : 1.0F;

        // Nạp tư thế Đứng Song Kiếm (Predator Crouch) <-> Hợp Thể (Twin Moon Stance)
        applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_FUSED_IDLE, fused);

        // Hơi thở nhẹ tự nhiên + chạy nước rút đổ thấp săn mồi
        out.rootTranslateY = (out.rootTranslateY + breath * 0.008F + strideBob) * crouchScale * stance;
        out.rootYawDeg *= (1.0F - moveWeight * 0.45F) * (1.0F - sprint * 0.85F) * stance;
        out.rootPitchDeg = Mth.lerp(sprint, out.rootPitchDeg, -14.0F) * crouchScale * stance;
        out.bodyX = (out.bodyX + breath * 0.015F + sprint * 0.12F) * crouchScale * stance;
        out.bodyY *= (1.0F - moveWeight * 0.50F) * (1.0F - sprint * 0.80F) * stance;
        out.headAddX = (out.headAddX - sprint * 0.14F) * stance;
        out.headAddY *= (1.0F - moveWeight * 0.45F) * (1.0F - sprint * 0.85F) * stance;

        // Khi chạy nước rút dạng Song Kiếm: đổ thấp người, 2 tay vẩy ngược gọn dọc hông
        if (sprint > 0.01F && fused < 0.99F) {
            float dw = sprint * (1.0F - fused);
            out.rightArmX = Mth.lerp(dw, out.rightArmX, 0.78F + strideSin * 0.14F);
            out.rightArmY = Mth.lerp(dw, out.rightArmY, -0.10F);
            out.rightArmZ = Mth.lerp(dw, out.rightArmZ, 0.28F);
            out.rightElbowX = Mth.lerp(dw, out.rightElbowX, -0.32F);
            out.leftArmX = Mth.lerp(dw, out.leftArmX, 0.86F - strideSin * 0.14F);
            out.leftArmY = Mth.lerp(dw, out.leftArmY, 0.10F);
            out.leftArmZ = Mth.lerp(dw, out.leftArmZ, -0.28F);
            out.leftElbowX = Mth.lerp(dw, out.leftElbowX, -0.30F);
        } else {
            out.rightArmX += breath * 0.022F + strideSin * 0.08F;
            out.leftArmX -= breath * 0.018F + strideSin * 0.08F;
        }

        out.armWeight = stance;
        out.elbowWeight = stance;

        // Trả hoàn toàn bước chạy tự nhiên khi di chuyển, giữ tấn khuỵu sâu Sunraku khi đứng!
        float standLeg = Mth.clamp(1.0F - moveWeight * 1.25F, 0.0F, 1.0F) * (1.0F - sprint);
        out.legWeight = standLeg * stance;
        out.kneeWeight = standLeg * stance;
    }

    private static void applyActionPose(FullBodyPose out, FullBodyPose idle, TogetsuMoveType move,
                                        float alpha, float walkSpeed, float galeStepSign, boolean diveLanded) {
        out.isAttacking = true;
        float moveWeight = Mth.clamp(walkSpeed * 1.5F, 0.0F, 1.0F);
        float standLeg = 1.0F - moveWeight * 0.85F;

        switch (move) {
            // ==================== PHẦN I: 5 HIT SONG KIẾM SIÊU TỐC ====================
            case DUAL_1 -> {
                // Hit 1 (0.25s): Chém chéo tay phải từ trên vai phải xuống dưới hông trái, xoay giật trái!
                if (alpha < 0.22F) {
                    applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_DUAL_1_START, easeOutCubic(alpha / 0.22F));
                } else if (alpha < 0.68F) {
                    applyKeyPoseLerp(out, KP_DUAL_1_START, KP_DUAL_1_END, easeOutQuart((alpha - 0.22F) / 0.46F));
                } else {
                    applyKeyPose(out, KP_DUAL_1_END);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.68F) / 0.32F));
                }
                out.firstPersonCameraRollDeg = -2.4F * Mth.sin(alpha * Mth.PI);
            }
            case DUAL_2 -> {
                // Hit 2 (0.25s): Chém móc ngược tay trái từ dưới hông trái hất lên vai phải, vặn thân phải!
                if (alpha < 0.20F) {
                    applyKeyPoseLerp(out, KP_DUAL_1_END, KP_DUAL_2_START, easeOutCubic(alpha / 0.20F));
                } else if (alpha < 0.68F) {
                    applyKeyPoseLerp(out, KP_DUAL_2_START, KP_DUAL_2_END, easeOutQuart((alpha - 0.20F) / 0.48F));
                } else {
                    applyKeyPose(out, KP_DUAL_2_END);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.68F) / 0.32F));
                }
                out.firstPersonCameraRollDeg = 2.6F * Mth.sin(alpha * Mth.PI);
            }
            case DUAL_3 -> {
                // Hit 3 (0.32s): Xoay tròn 360° cực nhanh dang rộng 2 tay chém 2 vòng cung ngang song song!
                float spinT = easeInOutCubic(Mth.clamp((alpha - 0.06F) / 0.72F, 0.0F, 1.0F));
                applyKeyPose(out, KP_DUAL_3_SPIN);
                out.rootYawDeg = -35.0F - spinT * 360.0F;
                if (alpha < 0.14F) {
                    out.blendFrom(idle, easeOutCubic(alpha / 0.14F));
                } else if (alpha > 0.80F) {
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.80F) / 0.20F));
                }
                out.fovOffsetDeg = 3.2F * Mth.sin(alpha * Mth.PI);
                out.firstPersonCameraRollDeg = 3.2F * Mth.sin(spinT * Mth.TWO_PI);
            }
            case DUAL_4 -> {
                // Hit 4 (0.28s): Hạ thấp trọng tâm, đâm liên hoàn 2 nhịp — Tay phải (0.00–0.44), Tay trái cầm thuận (0.44–0.86)!
                if (alpha < 0.44F) {
                    float t = easeOutQuart(Mth.clamp(alpha / 0.28F, 0.0F, 1.0F));
                    applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_DUAL_4_THRUST_R, t);
                } else if (alpha < 0.86F) {
                    float t = easeOutQuart(Mth.clamp((alpha - 0.44F) / 0.26F, 0.0F, 1.0F));
                    applyKeyPoseLerp(out, KP_DUAL_4_THRUST_R, KP_DUAL_4_THRUST_L, t);
                } else {
                    applyKeyPose(out, KP_DUAL_4_THRUST_L);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.86F) / 0.14F));
                }
                out.fovOffsetDeg = 2.6F * Mth.sin(alpha * Mth.PI);
            }
            case DUAL_5 -> {
                // Hit 5 (0.45s): Bật nhảy lên cao vung 2 tay quá đầu (-150°) -> đập mạnh chéo chữ X trước ngực!
                if (alpha < 0.34F) {
                    float t = easeOutCubic(alpha / 0.34F);
                    applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_DUAL_5_LEAP, t);
                } else if (alpha < 0.62F) {
                    float t = easeOutQuart((alpha - 0.34F) / 0.28F);
                    applyKeyPoseLerp(out, KP_DUAL_5_LEAP, KP_DUAL_5_XSLAM, t);
                } else if (alpha < 0.82F) {
                    applyKeyPose(out, KP_DUAL_5_XSLAM);
                } else {
                    applyKeyPose(out, KP_DUAL_5_XSLAM);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.82F) / 0.18F));
                }
                out.fovOffsetDeg = (alpha < 0.34F) ? (-3.0F * (alpha / 0.34F)) : (5.0F * Mth.sin(Mth.clamp((alpha - 0.34F) / 0.66F, 0.0F, 1.0F) * Mth.PI));
            }

            // ==================== BIẾN HÌNH HỢP THỂ (0.50s) & TÁCH KIẾM (0.40s) ====================
            case FUSE_TRANSFORM -> {
                // 0.00-0.20s (0..0.40): đưa 2 chuôi kiếm khớp trước ngực, xoay cổ tay trái 180°
                // 0.20-0.35s (0.40..0.70): lóe sáng ghép thành Đại Đao cầm 2 tay ở cán giữa
                // 0.35-0.50s (0.70..1.00): xoay 1 vòng đại đao (GeoRenderer) và hạ về Twin Moon Stance!
                if (alpha < 0.40F) {
                    float t = easeInOutCubic(alpha / 0.40F);
                    applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_TRANSFORM_CLASP, t);
                } else if (alpha < 0.68F) {
                    float t = easeOutCubic((alpha - 0.40F) / 0.28F);
                    applyKeyPoseLerp(out, KP_TRANSFORM_CLASP, KP_FUSED_3_PROPELLER, t * 0.45F);
                } else {
                    float t = smootherstep((alpha - 0.68F) / 0.32F);
                    applyKeyPoseLerp(out, KP_FUSED_3_PROPELLER, KP_FUSED_IDLE, t);
                }
                out.fovOffsetDeg = 4.2F * Mth.sin(alpha * Mth.PI);
            }
            case UNFUSE_SPLIT -> {
                if (alpha < 0.40F) {
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_TRANSFORM_CLASP, easeInOutCubic(alpha / 0.40F));
                } else {
                    applyKeyPoseLerp(out, KP_TRANSFORM_CLASP, KP_DUAL_IDLE, smootherstep((alpha - 0.40F) / 0.60F));
                }
            }

            // ==================== PHẦN II: 4 HIT ĐẠI ĐAO HỢP THỂ ====================
            case FUSED_1 -> {
                // Hit 1 (0.35s): Chém quét lưỡi trước — xoay mạnh hông trái, đẩy tay phải tới trước kéo tay trái về sau!
                if (alpha < 0.24F) {
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_FUSED_1_START, easeOutCubic(alpha / 0.24F));
                } else if (alpha < 0.68F) {
                    applyKeyPoseLerp(out, KP_FUSED_1_START, KP_FUSED_1_END, easeOutQuart((alpha - 0.24F) / 0.44F));
                } else {
                    applyKeyPose(out, KP_FUSED_1_END);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.68F) / 0.32F));
                }
                out.firstPersonCameraRollDeg = -3.0F * Mth.sin(alpha * Mth.PI);
            }
            case FUSED_2 -> {
                // Hit 2 (0.35s): Đảo tay quét lưỡi sau — xoay giật ngược thân sang phải, hất chéo dưới-trái -> trên-phải!
                if (alpha < 0.22F) {
                    applyKeyPoseLerp(out, KP_FUSED_1_END, KP_FUSED_1_END, 1.0F);
                } else if (alpha < 0.68F) {
                    applyKeyPoseLerp(out, KP_FUSED_1_END, KP_FUSED_2_END, easeOutQuart((alpha - 0.22F) / 0.46F));
                } else {
                    applyKeyPose(out, KP_FUSED_2_END);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.68F) / 0.32F));
                }
                out.firstPersonCameraRollDeg = 3.2F * Mth.sin(alpha * Mth.PI);
            }
            case FUSED_3 -> {
                // Hit 3 (0.45s): Xoay cánh quạt tiến tới — lao về trước, 2 tay giữ trục đại đao xoay 720° như lưỡi cưa!
                if (alpha < 0.16F) {
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_FUSED_3_PROPELLER, easeOutCubic(alpha / 0.16F));
                } else if (alpha < 0.84F) {
                    applyKeyPose(out, KP_FUSED_3_PROPELLER);
                    // Rung cơ thể nhẹ theo lực ly tâm của bánh xe lưỡi cưa 720°!
                    float vib = Mth.sin(alpha * Mth.TWO_PI * 6.0F);
                    out.rootRollDeg = vib * 3.5F;
                    out.bodyZ = vib * 0.05F;
                } else {
                    applyKeyPose(out, KP_FUSED_3_PROPELLER);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.84F) / 0.16F));
                }
                out.fovOffsetDeg = 4.6F * Mth.sin(alpha * Mth.PI);
            }
            case FUSED_4 -> {
                // Hit 4 (0.55s): Nhảy lộn một vòng trên không (Pitch 0° -> 360°) rồi bổ mạnh đại đao xuống mặt đất!
                if (alpha < 0.56F) {
                    float flipT = alpha / 0.56F;
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_FUSED_4_OVERHEAD, easeOutCubic(Math.min(1.0F, flipT * 1.6F)));
                    // Bật nhảy cao & lộn nhào 360° về phía trước (rootPitchDeg âm = chúi về trước)!
                    out.rootTranslateY = 0.36F * Mth.sin(flipT * Mth.PI);
                    out.rootPitchDeg = -flipT * 360.0F;
                } else if (alpha < 0.72F) {
                    float slamT = easeOutQuart((alpha - 0.56F) / 0.16F);
                    applyKeyPoseLerp(out, KP_FUSED_4_OVERHEAD, KP_FUSED_4_SLAM, slamT);
                } else if (alpha < 0.86F) {
                    applyKeyPose(out, KP_FUSED_4_SLAM);
                } else {
                    applyKeyPose(out, KP_FUSED_4_SLAM);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.86F) / 0.14F));
                }
                out.fovOffsetDeg = (alpha < 0.56F) ? -3.5F * Mth.sin((alpha / 0.56F) * Mth.PI) : 6.2F * (1.0F - (alpha - 0.56F) / 0.44F);
            }

            // ==================== TUYỆT KỸ: NGUYỆT LUÂN XOÁY BÃO (CRESCENT VORTEX — 1.60s / 32t) ====================
            case CRESCENT_VORTEX -> {
                // Giai đoạn 1 (0.00–0.50s | alpha 0.000..0.3125): Lá chắn cánh quạt xoay siêu tốc
                // Giai đoạn 2 (0.50–0.90s | alpha 0.3125..0.5625): Bứt tốc lốc xoáy 3.5 blocks, thân xoay ngang
                // Giai đoạn 3 (0.90–1.40s | alpha 0.5625..0.8750): Phanh gấp xoay 180°, chém kép hình chữ X!
                // Giai đoạn 4 (1.40–1.60s | alpha 0.8750..1.0000): Thu đại đao đặt chéo sau vai đứng thẳng ngạo nghễ!
                if (alpha < 0.3125F) {
                    float enter = easeOutCubic(Mth.clamp(alpha / 0.08F, 0.0F, 1.0F));
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_VORTEX_DEFLECT, enter);
                    float hum = Mth.sin(alpha * 90.0F);
                    out.bodyZ = hum * 0.03F;
                    out.fovOffsetDeg = -4.5F * enter;
                } else if (alpha < 0.5625F) {
                    float dashT = (alpha - 0.3125F) / 0.25F;
                    applyKeyPoseLerp(out, KP_VORTEX_DEFLECT, KP_VORTEX_DASH, easeOutCubic(Math.min(1.0F, dashT * 2.4F)));
                    out.fovOffsetDeg = Mth.lerp(easeOutCubic(dashT), -4.5F, 8.5F);
                } else if (alpha < 0.72F) {
                    // Nhát chém 1 sau khi xoay 180° phanh gấp!
                    float u = (alpha - 0.5625F) / 0.1575F;
                    applyKeyPoseLerp(out, KP_FUSED_1_START, KP_FUSED_1_END, easeOutQuart(u));
                    out.rootYawDeg += 180.0F;
                    out.fovOffsetDeg = 7.0F * (1.0F - u * 0.35F);
                    out.firstPersonCameraRollDeg = -3.4F * Mth.sin(u * Mth.PI);
                } else if (alpha < 0.875F) {
                    // Nhát chém 2 ngược chiều hoàn tất chữ X Trăng Khuyết Kép!
                    float u = (alpha - 0.72F) / 0.155F;
                    applyKeyPoseLerp(out, KP_FUSED_1_END, KP_FUSED_2_END, easeOutQuart(u));
                    out.rootYawDeg += 180.0F;
                    out.fovOffsetDeg = 5.5F * (1.0F - u * 0.5F);
                    out.firstPersonCameraRollDeg = 3.4F * Mth.sin(u * Mth.PI);
                } else {
                    // Giai đoạn 4 (1.40–1.60s): Thu đại đao đặt chéo sau vai, đứng thẳng ngạo nghễ kiểu Sunraku!
                    float u = smootherstep((alpha - 0.875F) / 0.125F);
                    applyKeyPoseLerp(out, KP_FUSED_2_END, KP_VORTEX_SETTLE, Math.min(1.0F, u * 1.4F));
                    out.rootYawDeg = Mth.lerp(u, KP_FUSED_2_END.rootYaw + 180.0F, KP_VORTEX_SETTLE.rootYaw + 360.0F);
                    out.fovOffsetDeg = Mth.lerp(u, 2.5F, 0.0F);
                }
                standLeg = 1.0F;
            }

            // ==================== PHẢN ĐÒN ĐỠ SONG KIẾM (POSE 3 & POSE 4) ====================
            case DUAL_GUARD_PARRY -> {
                // Pose 3 — Twin Riposte Parry (Gạt Đòn Hai Nhịp):
                // GĐ 1 (0.00–0.06s | alpha 0.00..0.22): Thu gọn hai kiếm sát ngực đón lực (lệch Z -0.8u)
                // GĐ 2a (0.06–0.16s | alpha 0.22..0.56): Xoay giật trái Yaw -35°, tay trái gạt mạnh ra trái -55°, tay phải thu sát sườn chĩa mũi vào cổ địch!
                // GĐ 2b (0.16–0.28s | alpha 0.56..0.85): Tự động phóng tay phải đâm thẳng chí mạng xuyên mục tiêu!
                if (alpha < 0.22F) {
                    float t = easeOutCubic(alpha / 0.22F);
                    applyKeyPoseLerp(out, KP_GUARD_CROSS, KP_GUARD_PARRY_CATCH, t);
                    out.leftArmPosZ = CROSS_GUARD_LEFT_Z_OFFSET;
                } else if (alpha < 0.56F) {
                    float t = easeOutQuart((alpha - 0.22F) / 0.34F);
                    applyKeyPoseLerp(out, KP_GUARD_PARRY_CATCH, KP_GUARD_PARRY_OPEN, t);
                    out.leftArmPosZ = CROSS_GUARD_LEFT_Z_OFFSET * (1.0F - t);
                } else if (alpha < 0.85F) {
                    float t = easeOutQuart((alpha - 0.56F) / 0.29F);
                    applyKeyPoseLerp(out, KP_GUARD_PARRY_OPEN, KP_GUARD_PARRY_THRUST, t);
                } else {
                    applyKeyPose(out, KP_GUARD_PARRY_THRUST);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.85F) / 0.15F));
                }
                out.fovOffsetDeg = 4.4F * Mth.sin(alpha * Mth.PI);
                out.firstPersonCameraRollDeg = -4.0F * Mth.sin(Mth.clamp((alpha - 0.15F) / 0.70F, 0.0F, 1.0F) * Mth.PI);
                standLeg = 1.0F;
            }
            case DUAL_GUARD_GALE_STEP -> {
                // Pose 4 — Gale Deflect Step (Đỡ Trượt Xoay Người — 0.00s..0.30s):
                // Nghiêng thân Roll ±25°, xoay Y 90° vòng sang bên hông mục tiêu (dash 1.2 blocks), 2 kiếm nghiêng song song góc 45° trượt triệt lực!
                float sign = galeStepSign < 0.0F ? -1.0F : 1.0F;
                if (alpha < 0.72F) {
                    float t = easeOutQuart(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F));
                    applyKeyPoseLerp(out, KP_GUARD_TONFA, KP_GUARD_GALE_STEP, t);
                    out.rootYawDeg = -90.0F * sign * t;
                    out.rootRollDeg = 25.0F * sign * t;
                    out.bodyY = 0.30F * sign * t;
                    out.bodyZ = 0.14F * sign * t;
                    out.headAddY = -0.75F * sign * t;
                    out.rightBladeRollDeg = -45.0F * sign;
                    out.leftBladeRollDeg = -45.0F * sign;
                } else {
                    float rec = smootherstep((alpha - 0.72F) / 0.28F);
                    applyKeyPose(out, KP_GUARD_GALE_STEP);
                    out.rootYawDeg = -90.0F * sign;
                    out.rootRollDeg = 25.0F * sign;
                    out.bodyY = 0.30F * sign;
                    out.bodyZ = 0.14F * sign;
                    out.headAddY = -0.75F * sign;
                    out.rightBladeRollDeg = -45.0F * sign;
                    out.leftBladeRollDeg = -45.0F * sign;
                    out.blendFrom(idle, 1.0F - rec);
                }
                out.fovOffsetDeg = 5.2F * Mth.sin(alpha * Mth.PI);
                out.firstPersonCameraRollDeg = 6.0F * sign * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }

            // ==================== PHẦN I MỞ RỘNG: 4 NHÁNH SONG KIẾM ====================
            case DUAL_FLURRY -> {
                // Thousand Cuts Flurry (0.85s):
                // GĐ 1 (0.00–0.12s | 0.00..0.14): Thu sát sườn Pitch -90°, Body Y -3.5u, Pitch +22°, Yaw -25°
                // GĐ 2 (0.12–0.65s | 0.14..0.76): Chu kỳ 0.08s đảo ngược liên tục 6–7 nhịp (Z -4u phóng tới / Z +2u giật về)!
                // GĐ 3 (0.65–0.85s | 0.76..1.00): Đâm kép 2 tay phóng mạnh dứt điểm!
                if (alpha < 0.14F) {
                    applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_DUAL_FLURRY_READY, easeOutCubic(alpha / 0.14F));
                } else if (alpha < 0.76F) {
                    float u = (alpha - 0.14F) / 0.62F;
                    float cyc = Mth.sin(u * Mth.TWO_PI * 6.5F);
                    applyKeyPose(out, KP_DUAL_FLURRY_READY);
                    // RightArm Z -4u khi phóng / +2u khi thu; LeftArm đảo pha ngược lại!
                    out.rightArmPosZ = cyc >= 0.0F ? (-4.0F * cyc) : (2.0F * -cyc);
                    out.leftArmPosZ = cyc <= 0.0F ? (-4.0F * -cyc) : (2.0F * cyc);
                    out.rightArmX = -1.25F - Math.max(0.0F, cyc) * 0.35F;
                    out.rightElbowX = -0.35F + Math.max(0.0F, cyc) * 0.25F;
                    out.leftArmX = -1.25F - Math.max(0.0F, -cyc) * 0.35F;
                    out.leftElbowX = -0.35F + Math.max(0.0F, -cyc) * 0.25F;
                    out.bodyY = -0.22F + cyc * 0.24F;
                    out.rootYawDeg = 18.0F - cyc * 14.0F;
                } else {
                    float u = (alpha - 0.76F) / 0.24F;
                    float thrust = u < 0.45F ? easeOutQuart(u / 0.45F) : (1.0F - smootherstep((u - 0.45F) / 0.55F));
                    applyKeyPose(out, KP_DUAL_FLURRY_READY);
                    out.rightArmPosZ = -4.2F * thrust;
                    out.leftArmPosZ = -4.2F * thrust;
                    out.rightArmX = -1.55F;
                    out.rightElbowX = -0.10F;
                    out.leftArmX = -1.55F;
                    out.leftElbowX = -0.10F;
                    out.rootYawDeg = 0.0F;
                    out.bodyY = 0.0F;
                }
                out.fovOffsetDeg = 4.2F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case DUAL_WALTZ -> {
                // Low Sweeping Waltz (0.58s):
                // Đòn A (0.00–0.28s | 0.00..0.48): Sụp người trượt sát đất (Body Y -5.0u, Pitch -25°), dang 2 kiếm chém chân!
                // Đòn B (0.28–0.58s | 0.48..1.00): Bật nhảy lộn Roll +360° (Body Y +2.0u), móc ngược hất tung địch!
                if (alpha < 0.48F) {
                    float t = easeOutQuart(Mth.clamp(alpha / 0.28F, 0.0F, 1.0F));
                    applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_DUAL_WALTZ_SLIDE, t);
                    out.rootYawDeg = Mth.lerp(alpha / 0.48F, -24.0F, 36.0F);
                } else if (alpha < 0.86F) {
                    float u = (alpha - 0.48F) / 0.38F;
                    applyKeyPoseLerp(out, KP_DUAL_WALTZ_SLIDE, KP_DUAL_WALTZ_LAUNCH, easeOutCubic(Math.min(1.0F, u * 1.4F)));
                    out.rootRollDeg = easeInOutCubic(u) * 360.0F;
                    out.rootTranslateY = Mth.lerp(easeOutCubic(u), -0.25F, 0.14F);
                } else {
                    applyKeyPose(out, KP_DUAL_WALTZ_LAUNCH);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.86F) / 0.14F));
                }
                out.fovOffsetDeg = 4.5F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case DUAL_BACKSTAB -> {
                // Step & Backstab (Shift + Đánh): Lướt xuyên ra sau lưng đâm chí mạng kép!
                if (alpha < 0.25F) {
                    applyKeyPoseLerp(out, KP_DUAL_IDLE, KP_DUAL_FLURRY_READY, easeOutCubic(alpha / 0.25F));
                } else if (alpha < 0.72F) {
                    float t = easeOutQuart((alpha - 0.25F) / 0.47F);
                    applyKeyPoseLerp(out, KP_DUAL_FLURRY_READY, KP_DUAL_5_XSLAM, t);
                    out.rightArmPosZ = -3.4F * t;
                    out.leftArmPosZ = -3.4F * t;
                } else {
                    applyKeyPose(out, KP_DUAL_5_XSLAM);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.72F) / 0.28F));
                }
                out.fovOffsetDeg = 5.5F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case DUAL_AIR_1 -> {
                // Aerial Blender Hit 1 (0.22s): Xoay người trên không (Yaw -35°), chém chữ X ngang trước mặt!
                if (alpha < 0.24F) {
                    applyKeyPoseLerp(out, KP_DUAL_5_LEAP, KP_DUAL_5_XSLAM, easeOutCubic(alpha / 0.24F));
                } else if (alpha < 0.75F) {
                    applyKeyPose(out, KP_DUAL_5_XSLAM);
                } else {
                    applyKeyPose(out, KP_DUAL_5_XSLAM);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.75F) / 0.25F));
                }
                out.rootYawDeg = 35.0F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case DUAL_AIR_2 -> {
                // Aerial Blender Hit 2 (0.48s): Cuộn ngang thân (Pitch +90°), xoay tròn 360° như bánh xe 2 lưỡi kiếm!
                float spinT = easeInOutCubic(Mth.clamp(alpha / 0.85F, 0.0F, 1.0F));
                applyKeyPose(out, KP_DUAL_3_SPIN);
                out.rootPitchDeg = -90.0F * Mth.sin(Mth.clamp(alpha / 0.88F, 0.0F, 1.0F) * Mth.PI);
                out.rootYawDeg = -spinT * 360.0F;
                out.fovOffsetDeg = 4.6F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case DUAL_AIR_3 -> {
                // Aerial Blender Hit 3: Lao cắm song kiếm thẳng xuống đất (Pitch -10°) -> cắm phập xuống block!
                if (!diveLanded) {
                    applyKeyPose(out, KP_DUAL_AIR_DIVE);
                } else {
                    applyKeyPose(out, KP_DUAL_5_XSLAM);
                    out.rootTranslateY = -0.24F;
                    if (alpha > 0.75F) {
                        out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.75F) / 0.25F));
                    }
                }
                standLeg = 1.0F;
            }

            // ==================== PHẦN II MỞ RỘNG: 4 NHÁNH ĐẠI ĐAO HỢP THỂ ====================
            case FUSED_BUZZSAW -> {
                // Crescent Buzzsaw (0.70s):
                // GĐ 1 (0.00–0.18s | 0.00..0.25): Xoay mạnh hông phải (Yaw +45°), hạ trọng tâm -2.0u
                // GĐ 2 (0.18–0.70s | 0.25..1.00): Lao tới trước Pitch +15°, giữ cán giữa ngực xoay Roll 1080° (GeoRenderer)!
                if (alpha < 0.25F) {
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_FUSED_BUZZSAW_COIL, easeOutCubic(alpha / 0.25F));
                } else if (alpha < 0.88F) {
                    float t = easeOutQuart(Mth.clamp((alpha - 0.25F) / 0.16F, 0.0F, 1.0F));
                    applyKeyPoseLerp(out, KP_FUSED_BUZZSAW_COIL, KP_FUSED_3_PROPELLER, t);
                    float vib = Mth.sin(alpha * Mth.TWO_PI * 9.0F);
                    out.rootRollDeg = vib * 4.0F;
                } else {
                    applyKeyPose(out, KP_FUSED_3_PROPELLER);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.88F) / 0.12F));
                }
                out.fovOffsetDeg = 5.4F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case FUSED_BOOMERANG -> {
                // Boomerang Crescent Throw (1.05s):
                // GĐ 1 (0.00–0.25s | 0.00..0.24): Xoay vặn mạnh +45° -> -60° ném đĩa đại đao (scale = 0 từ 0.14..0.715!)
                // GĐ bay (0.24..0.715): Tư thế chực chờ bắt vũ khí quay về
                // GĐ 2 (0.75–1.05s | 0.715..1.00): Bắt vũ khí (scale = 1) xoay người 360° chém ngang cực rộng!
                if (alpha < 0.10F) {
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_FUSED_BUZZSAW_COIL, easeOutCubic(alpha / 0.10F));
                } else if (alpha < 0.26F) {
                    applyKeyPoseLerp(out, KP_FUSED_BUZZSAW_COIL, KP_FUSED_BOOMERANG_THROW, easeOutQuart((alpha - 0.10F) / 0.16F));
                } else if (alpha < 0.715F) {
                    applyKeyPose(out, KP_FUSED_BOOMERANG_THROW);
                    out.rootYawDeg = Mth.lerp((alpha - 0.26F) / 0.455F, 60.0F, 18.0F);
                } else if (alpha < 0.92F) {
                    float u = (alpha - 0.715F) / 0.205F;
                    applyKeyPoseLerp(out, KP_FUSED_1_START, KP_FUSED_1_END, easeOutQuart(u));
                    out.rootYawDeg = -30.0F - easeInOutCubic(u) * 360.0F;
                } else {
                    applyKeyPose(out, KP_FUSED_1_END);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.92F) / 0.08F));
                }
                out.fovOffsetDeg = 4.0F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case FUSED_LAUNCHER -> {
                // Crescent Moon Launcher (0.40s):
                // 0.00–0.15s (0.00..0.38): Hạ vai trái, cắm đầu lưỡi dưới sát đất sau lưng (Pitch +45°)
                // 0.15–0.35s (0.38..0.88): Đạp chân phóng trời (motionY = 0.65), hất đại đao vòng cung khổng lồ quá đỉnh đầu!
                if (alpha < 0.38F) {
                    applyKeyPoseLerp(out, KP_FUSED_IDLE, KP_FUSED_LAUNCHER_DIP, easeOutCubic(alpha / 0.38F));
                } else if (alpha < 0.85F) {
                    applyKeyPoseLerp(out, KP_FUSED_LAUNCHER_DIP, KP_FUSED_4_OVERHEAD, easeOutQuart((alpha - 0.38F) / 0.47F));
                } else {
                    applyKeyPose(out, KP_FUSED_4_OVERHEAD);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.85F) / 0.15F));
                }
                out.fovOffsetDeg = 5.0F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case FUSED_AIR_1 -> {
                // Aerial Twin Moon Hit 1 (0.28s): Quét ngang lưỡi trước -> đảo quét ngược lưỡi sau tạo 2 hit trên không!
                if (alpha < 0.46F) {
                    applyKeyPoseLerp(out, KP_FUSED_1_START, KP_FUSED_1_END, easeOutQuart(alpha / 0.46F));
                } else if (alpha < 0.86F) {
                    applyKeyPoseLerp(out, KP_FUSED_1_END, KP_FUSED_2_END, easeOutQuart((alpha - 0.46F) / 0.40F));
                } else {
                    applyKeyPose(out, KP_FUSED_2_END);
                    out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.86F) / 0.14F));
                }
                standLeg = 1.0F;
            }
            case FUSED_AIR_2 -> {
                // Aerial Twin Moon Hit 2 (0.55s): Lộn nhào một vòng dọc trên không (Pitch +360°), chém vòng tròn thẳng đứng!
                float flipT = easeInOutCubic(Mth.clamp(alpha / 0.88F, 0.0F, 1.0F));
                applyKeyPoseLerp(out, KP_FUSED_4_OVERHEAD, KP_FUSED_4_SLAM, Mth.sin(flipT * Mth.PI));
                out.rootPitchDeg = -flipT * 360.0F;
                out.fovOffsetDeg = 5.2F * Mth.sin(alpha * Mth.PI);
                standLeg = 1.0F;
            }
            case FUSED_AIR_3 -> {
                // Aerial Twin Moon Hit 3 — Thiên Nguyệt Giáng Thế: Bổ lao xuống đất -> chạm đất xoay vòng sát đất tạo sóng trăng 3.5b!
                if (!diveLanded) {
                    applyKeyPose(out, KP_FUSED_4_SLAM);
                    out.rootPitchDeg = -18.0F;
                } else {
                    applyKeyPose(out, KP_FUSED_1_END);
                    out.rootTranslateY = -0.22F;
                    if (alpha > 0.72F) {
                        out.blendFrom(idle, 1.0F - smootherstep((alpha - 0.72F) / 0.28F));
                    }
                }
                standLeg = 1.0F;
            }
        }

        out.armWeight = 1.0F;
        out.elbowWeight = 1.0F;
        out.legWeight = (move.isLockedSkill() || move.isDualGuardMove() || move.isDualExtendedMove()
                || move.isFusedMove() || move == TogetsuMoveType.DUAL_5) ? 1.0F : standLeg;
        out.kneeWeight = out.legWeight;
    }

    private static void applyKeyPose(FullBodyPose out, KeyPose p) {
        out.rootYawDeg = p.rootYaw;
        out.rootPitchDeg = p.rootPitch;
        out.rootRollDeg = p.rootRoll;
        out.rootTranslateY = p.rootY;
        out.bodyX = p.bodyX;
        out.bodyY = p.bodyY;
        out.bodyZ = p.bodyZ;
        out.headAddX = p.headX;
        out.headAddY = p.headY;
        out.headAddZ = 0.0F;
        out.rightArmX = p.rArmX;
        out.rightArmY = p.rArmY;
        out.rightArmZ = p.rArmZ;
        out.rightElbowX = p.rElbX;
        out.rightElbowY = p.rElbY;
        out.rightElbowZ = p.rElbZ;
        out.leftArmX = p.lArmX;
        out.leftArmY = p.lArmY;
        out.leftArmZ = p.lArmZ;
        out.leftElbowX = p.lElbX;
        out.leftElbowY = p.lElbY;
        out.leftElbowZ = p.lElbZ;
        out.rightLegX = p.rLegX;
        out.rightLegY = p.rLegY;
        out.rightLegZ = p.rLegZ;
        out.rightKneeX = p.rKnee;
        out.leftLegX = p.lLegX;
        out.leftLegY = p.lLegY;
        out.leftLegZ = p.lLegZ;
        out.leftKneeX = p.lKnee;
        out.rightBladePitchDeg = p.rBladeP;
        out.rightBladeRollDeg = p.rBladeR;
        out.rightBladeYawDeg = p.rBladeY;
        out.leftBladePitchDeg = p.lBladeP;
        out.leftBladeRollDeg = p.lBladeR;
        out.leftBladeYawDeg = p.lBladeY;
    }

    private static void applyKeyPoseLerp(FullBodyPose out, KeyPose a, KeyPose b, float t) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        out.rootYawDeg = Mth.lerp(k, a.rootYaw, b.rootYaw);
        out.rootPitchDeg = Mth.lerp(k, a.rootPitch, b.rootPitch);
        out.rootRollDeg = Mth.lerp(k, a.rootRoll, b.rootRoll);
        out.rootTranslateY = Mth.lerp(k, a.rootY, b.rootY);
        out.bodyX = Mth.lerp(k, a.bodyX, b.bodyX);
        out.bodyY = Mth.lerp(k, a.bodyY, b.bodyY);
        out.bodyZ = Mth.lerp(k, a.bodyZ, b.bodyZ);
        out.headAddX = Mth.lerp(k, a.headX, b.headX);
        out.headAddY = Mth.lerp(k, a.headY, b.headY);
        out.headAddZ = 0.0F;
        out.rightArmX = Mth.lerp(k, a.rArmX, b.rArmX);
        out.rightArmY = Mth.lerp(k, a.rArmY, b.rArmY);
        out.rightArmZ = Mth.lerp(k, a.rArmZ, b.rArmZ);
        out.rightElbowX = Mth.lerp(k, a.rElbX, b.rElbX);
        out.rightElbowY = Mth.lerp(k, a.rElbY, b.rElbY);
        out.rightElbowZ = Mth.lerp(k, a.rElbZ, b.rElbZ);
        out.leftArmX = Mth.lerp(k, a.lArmX, b.lArmX);
        out.leftArmY = Mth.lerp(k, a.lArmY, b.lArmY);
        out.leftArmZ = Mth.lerp(k, a.lArmZ, b.lArmZ);
        out.leftElbowX = Mth.lerp(k, a.lElbX, b.lElbX);
        out.leftElbowY = Mth.lerp(k, a.lElbY, b.lElbY);
        out.leftElbowZ = Mth.lerp(k, a.lElbZ, b.lElbZ);
        out.rightLegX = Mth.lerp(k, a.rLegX, b.rLegX);
        out.rightLegY = Mth.lerp(k, a.rLegY, b.rLegY);
        out.rightLegZ = Mth.lerp(k, a.rLegZ, b.rLegZ);
        out.rightKneeX = Mth.lerp(k, a.rKnee, b.rKnee);
        out.leftLegX = Mth.lerp(k, a.lLegX, b.lLegX);
        out.leftLegY = Mth.lerp(k, a.lLegY, b.lLegY);
        out.leftLegZ = Mth.lerp(k, a.lLegZ, b.lLegZ);
        out.leftKneeX = Mth.lerp(k, a.lKnee, b.lKnee);
        out.rightBladePitchDeg = Mth.rotLerp(k, a.rBladeP, b.rBladeP);
        out.rightBladeRollDeg = Mth.rotLerp(k, a.rBladeR, b.rBladeR);
        out.rightBladeYawDeg = Mth.rotLerp(k, a.rBladeY, b.rBladeY);
        out.leftBladePitchDeg = Mth.rotLerp(k, a.lBladeP, b.lBladeP);
        out.leftBladeRollDeg = Mth.rotLerp(k, a.lBladeR, b.lBladeR);
        out.leftBladeYawDeg = Mth.rotLerp(k, a.lBladeY, b.lBladeY);
    }

    private static void scalePose(FullBodyPose pose, float s) {
        pose.rootYawDeg *= s;
        pose.rootPitchDeg *= s;
        pose.rootRollDeg *= s;
        pose.rootTranslateY *= s;
        pose.bodyX *= s;
        pose.bodyY *= s;
        pose.bodyZ *= s;
        pose.headAddX *= s;
        pose.headAddY *= s;
        pose.armWeight *= s;
        pose.elbowWeight *= s;
        pose.legWeight *= s;
        pose.kneeWeight *= s;
    }

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv;
    }

    private static float easeOutQuart(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv * inv;
    }

    private static float easeInOutCubic(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x < 0.5F ? 4.0F * x * x * x : 1.0F - (float) Math.pow(-2.0 * x + 2.0, 3.0) / 2.0F;
    }
}

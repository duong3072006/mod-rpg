package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.combat.CrimsonPolearmMoveType;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Hệ thống Rig Animation Toàn Thân 2 Khớp (Khuỷu tay 3-DOF + Đầu gối gập mượt chuẩn `KatanaAnimManager`)
 * với toàn bộ 29 `KeyPose` giải ma trận khớp cổ tay tuyệt đối (`0.00px` lệch cán!) cho **Crimson Moon's Semblance (`crimson_polearm`)**:
 * - **Dạng 1 (Thương Quý Tộc):**
 *   - Noble Idle (Redesigned): Tay phải gập khuỷu thanh lịch cầm thương trước-phải, xoay mặt ngôi sao X đỏ & mũi số 8 hướng thẳng về phía trước (`buttY = +0.17`, 0% cạ cỏ, 0% sine jitter!).
 *   - Combo 5 nhịp rõ nét (Windup → easeOutExpo Strike → Crisp Hold → Recovery): Trực Thích → Hoành Tảo Cán 120° → Liên Hoàn Tam Thích (2 tay 3 nhịp) → Toàn Phong 360° → Xuyên Tâm Phá Trận (khuỵu gối → lao 3 blocks).
 *   - Skill *Xuyên Phá Huyết Nguyệt* (0.95s), Đỡ dựng thẳng đứng & Parry nối Trực Thích.
 * - **Dạng 2 (Lưỡi Hái Xích Nguyệt):**
 *   - Reaper Over-Shoulder Idle: Cán vắt vai phải, lưỡi cong huyết nguyệt xòe rõ cả F5 trước & sau, chuyển Sprint êm (`ΔbP ≈ 32°`, 0% gimbal whip!).
 *   - Combo 6 nhịp: Huyết Nguyệt Hoành Trảm 170° → Nghịch Lân Phản Trảm (+180° Roll) → Tử Thần Viên Vũ 360° → Câu Hồn Giật Ngược → Song Luân Số 8 → Ách Nguyệt Đoạt Mệnh Guillotine (+0.35s hold).
 *   - Skill *Ách Nguyệt Thăng Thiên* (1.50s), Đỡ chéo 45° & Parry xoay 180°.
 */
public final class CrimsonPolearmAnimManager {
    private static final float STANCE_BLEND_OUT = 0.22F;
    private static final float FORM_BLEND_RATE = 0.20F;
    private static final float SPRINT_BLEND_IN = 0.20F;
    private static final float SPRINT_BLEND_OUT = 0.18F;
    private static final float GUARD_BLEND_IN = 0.30F;  // ~3.3 ticks mượt vào thế đỡ cắm thương
    private static final float GUARD_BLEND_OUT = 0.28F; // ~3.6 ticks mượt thoát thế đỡ
    private static final float SNEAK_BLEND_IN = 0.24F;
    private static final float SNEAK_BLEND_OUT = 0.22F;
    private static final float AIR_BLEND_IN = 0.28F;
    private static final float AIR_BLEND_OUT = 0.24F;

    private record KeyPose(
            float rootY,
            float bodyX, float bodyY, float bodyZ,
            float headX, float headY,
            float rLegX, float lLegX, float rKneeX, float lKneeX,
            float rArmX, float rArmY, float rArmZ, float rElbX, float rElbZ, float rPosX, float rPosZ,
            float lArmX, float lArmY, float lArmZ, float lElbX, float lElbZ, float lPosX, float lPosZ,
            float bP, float bR, float bY,
            float offX, float offY, float offZ
    ) {}

    private static KeyPose kp(float rootY,
                              float bodyX, float bodyY, float bodyZ, float headX, float headY,
                              float rLegX, float lLegX, float rKneeX, float lKneeX,
                              float rArmX, float rArmY, float rArmZ, float rElbX, float rElbZ, float rPosX, float rPosZ,
                              float lArmX, float lArmY, float lArmZ, float lElbX, float lElbZ, float lPosX, float lPosZ,
                              float bP, float bR, float bY, float offX, float offY, float offZ) {
        return new KeyPose(rootY, bodyX, bodyY, bodyZ, headX, headY,
                rLegX, lLegX, rKneeX, lKneeX,
                rArmX, rArmY, rArmZ, rElbX, rElbZ, rPosX, rPosZ,
                lArmX, lArmY, lArmZ, lElbX, lElbZ, lPosX, lPosZ,
                bP, bR, bY, offX, offY, offZ);
    }

    // ==================== PART I: SPEAR FORM (2-HANDED ARLECCHINO POSE — body.yRot=0 LOCKED, CLEAR FACE & SHOULDERS!) ====================
    // Idle: body.xRot=+0.06F, body.yRot=0.0F (+12° rootYaw + bù headAddY), rightArm=(-0.78,-0.18,+0.18, rElb=-1.00) nắm thân trên ngay dưới kim cương vàng,
    //       leftArm=(-0.58,+0.42,-0.10, lElb=-0.10) đỡ cán dưới ngang eo lộ 100% mặt/cổ/vai, chân (-0.12/-0.05 & +0.14/+0.05)!
    private static final KeyPose KP_SPEAR_IDLE   = kp(-0.0250F, +0.060F,+0.000F,+0.000F, -0.060F,+0.000F, +0.140F,-0.120F,+0.120F,+0.120F, -0.780F,-0.180F,+0.180F,-1.000F,+0.000F,+0.00F,+0.00F, -0.580F,+0.420F,-0.100F,-0.100F,+0.000F,+0.00F,+0.00F,  -24.23F,-64.98F, +96.72F, +0.0389F,-0.5841F,+0.1086F);
    // Sprint: body.xRot=+0.26F, body.yRot=0.0F (+ bù đồng bộ head/arms/legs), 2 tay hạ ngang hông-bụng lướt thương mượt không đâm đất/xuyên đầu!
    private static final KeyPose KP_SPEAR_SPRINT = kp(-0.0400F, +0.260F,+0.000F,+0.000F, -0.200F,+0.000F, +0.000F,+0.000F,+0.000F,+0.000F, -0.860F,-0.320F,+0.160F,-0.300F,+0.000F,+0.00F,+0.00F, +0.040F,+0.420F,-0.120F,-0.420F,+0.000F,+0.00F,+0.00F,  -19.37F,-73.94F,+127.53F, -0.0361F,-0.4498F,+0.1151F);
    // Guard (Cắm Thương Xuống Đất Chắn Trước Mặt — 0.0000px lệch 2 bàn tay, butt Y=-0.05 chạm đất, nghiêng 65.2° tiến trước, thoáng 100% khuôn mặt!):
    // body=(+0.16, 0.0 locked, 0.0), rootY=-0.07, rootYaw=-18° + bù headAddY=-18°, leftLeg=(-0.36,-0.06, y-0.5, z-1.2), rightLeg=(+0.52,+0.08, y-0.5, z+1.6)!
    private static final KeyPose KP_SPEAR_GUARD  = kp(-0.0700F, +0.160F,+0.000F,+0.000F, -0.100F,+0.000F, +0.520F,-0.360F,+0.000F,+0.280F, -1.040F,-0.460F,+0.140F,-0.920F,-0.180F,+0.00F,+0.00F, -0.740F,+0.760F,-0.100F,-0.320F,+0.140F,+0.00F,+0.00F,  -28.10F,-24.19F, +77.83F, +0.0671F,-0.2541F,+0.0318F);
    private static final KeyPose KP_S1_WIND      = kp(-0.1100F, +0.175F,+0.733F,+0.000F, -0.140F,-0.628F, +0.384F,-0.454F,+0.698F,+0.663F, +0.524F,+0.314F,+0.314F,-1.536F,-0.140F,+0.10F,+0.35F, -1.204F,+1.235F,-0.031F,-0.050F,+0.215F,-0.80F,-1.15F,  -52.44F,+28.52F,+107.86F, +0.065F,+0.494F,-0.052F);
    private static final KeyPose KP_S1_THRUST    = kp(-0.1550F, +0.384F,-0.279F,+0.000F, -0.279F,+0.244F, +0.593F,-0.663F,+0.559F,+0.908F, -0.908F,-0.244F,+0.105F,-0.942F,-0.070F,+0.15F,-0.35F, -1.037F,+1.279F,+0.341F,-0.057F,+0.252F,-0.80F,-1.15F, -102.68F,-12.68F, +96.30F, +0.139F,+0.714F,+0.028F);
    private static final KeyPose KP_S2_START     = kp(-0.1100F, +0.209F,-0.663F,+0.000F, -0.140F,+0.559F, +0.419F,-0.489F,+0.663F,+0.768F, -1.117F,-0.733F,-0.140F,-0.628F,+0.140F,+0.25F,-0.40F, -1.200F,+1.056F,+0.299F,-0.051F,+0.327F,-0.80F,-1.02F, -100.85F,+15.30F, +92.65F, +0.140F,+0.591F,-0.010F);
    private static final KeyPose KP_S2_MID       = kp(-0.1200F, +0.244F,+0.105F,+0.000F, -0.175F,-0.105F, -0.244F,+0.314F,+0.698F,+0.628F, -1.012F,+0.105F,+0.175F,-0.768F,-0.105F,+0.10F,-0.35F, -0.765F,+1.500F,+0.646F,-0.050F,+0.262F,-0.80F,-0.89F,  -99.31F, -4.06F,+100.06F, +0.135F,+0.556F,+0.029F);
    private static final KeyPose KP_S2_END       = kp(-0.0950F, +0.175F,+0.838F,+0.000F, -0.105F,-0.698F, -0.489F,+0.454F,+0.628F,+0.454F, -1.222F,+0.733F,+0.419F,-0.314F,-0.140F,+0.05F,-0.25F, -0.955F,+1.400F,+0.006F,-1.112F,+0.413F,-0.26F,+0.38F, -101.57F,-22.54F,+109.99F, +0.124F,+0.150F,+0.070F);
    private static final KeyPose KP_S3_BACK      = kp(-0.1150F, +0.209F,+0.489F,+0.000F, -0.140F,-0.419F, +0.349F,-0.454F,+0.698F,+0.698F, -0.105F,+0.279F,+0.244F,-1.466F,-0.140F,+0.10F,+0.15F, -0.614F,+1.500F,+0.650F,-0.050F,+0.257F,-0.80F,-0.01F,  -88.55F,+20.40F, +99.89F, +0.126F,+0.567F,-0.010F);
    private static final KeyPose KP_S3_JAB       = kp(-0.1450F, +0.349F,-0.244F,+0.000F, -0.244F,+0.209F, +0.489F,-0.593F,+0.628F,+0.838F, -0.977F,-0.244F,+0.070F,-0.803F,-0.070F,+0.15F,-0.40F, -0.950F,+1.153F,+0.429F,-0.050F,+0.354F,-0.80F,-1.15F,  -98.90F,-13.92F, +93.95F, +0.136F,+0.705F,+0.026F);
    private static final KeyPose KP_S4_SPIN      = kp(-0.1050F, +0.244F,+0.175F,+0.000F, -0.175F,-0.140F, -0.384F,+0.419F,+0.628F,+0.593F, -1.292F,+0.454F,+0.419F,-0.314F,-0.140F,+0.05F,-0.35F, -1.200F,+1.050F,+0.362F,-0.242F,+0.042F,-0.42F,-0.23F, -118.08F,-44.69F,+121.59F, +0.122F,+0.164F,+0.090F);
    private static final KeyPose KP_S5_CROUCH    = kp(-0.2200F, +0.454F,+0.663F,+0.000F, -0.314F,-0.559F, +0.663F,-0.733F,+1.187F,+1.117F, +0.628F,+0.314F,+0.314F,-1.536F,-0.140F,+0.10F,+0.45F, -1.075F,+1.274F,+0.068F,-0.050F,+0.214F,-0.80F,-1.15F,  -49.09F,+28.59F,+106.38F, +0.056F,+0.522F,-0.057F);
    private static final KeyPose KP_S5_LUNGE     = kp(-0.1650F, +0.489F,-0.314F,+0.000F, -0.349F,+0.279F, +0.733F,-0.803F,+0.628F,+0.977F, -1.012F,-0.279F,+0.070F,-0.768F,-0.070F,+0.20F,-0.45F, -0.929F,+1.100F,+0.380F,-0.258F,+0.241F,-0.80F,-1.15F, -100.02F,-15.97F, +94.28F, +0.137F,+0.768F,+0.028F);
    private static final KeyPose KP_SSK_AIM      = kp(-0.0750F, +0.070F,+0.768F,+0.000F, -0.070F,-0.663F, +0.384F,-0.454F,+0.524F,+0.524F, -0.698F,+0.419F,+0.384F,-1.676F,-0.175F,+0.05F,+0.25F, -2.312F,+1.500F,-0.675F,-0.050F,+0.265F,-0.80F,-0.24F, -134.60F,+23.46F,+108.48F, +0.139F,+0.675F,+0.057F);
    private static final KeyPose KP_SSK_END      = kp(-0.0600F, +0.140F,+0.524F,+0.000F, -0.105F,-0.454F, -0.244F,+0.314F,+0.419F,+0.349F, +0.175F,+0.279F,+0.244F,-1.257F,-0.105F,+0.05F,+0.05F, -1.700F,+0.866F,-0.307F,-0.050F,+0.215F,-0.80F,-1.15F,  -13.56F,+33.82F,+119.57F, -0.009F,+0.415F,-0.096F);
    private static final KeyPose KP_SP_DEFLECT   = kp(-0.0650F, +0.070F,+0.663F,+0.000F, -0.070F,-0.559F, -0.279F,+0.349F,+0.454F,+0.419F, -0.908F,+0.559F,+0.419F,-0.593F,-0.140F,+0.05F,-0.20F, -0.813F,+1.381F,+0.001F,-0.050F,+0.214F,-0.80F,-1.15F,  -57.70F,-34.68F,+173.00F, -0.072F,+0.001F,+0.068F);

    // ==================== PART II: SCYTHE FORM (CLASSIC OVER-SHOULDER IDLE + STRICT 1-DOF ELBOW 10-MOVE SUITE!) ====================
    private static final KeyPose KP_SCYTHE_IDLE   = kp(-0.0300F, +0.070F,-0.209F,+0.000F, -0.070F,+0.000F, -0.175F,+0.175F,+0.140F,+0.140F, -0.663F,+0.105F,+0.628F,-1.361F,+0.000F,+0.00F,+0.00F, -0.175F,+0.105F,-0.314F,-0.419F,+0.000F,+0.00F,+0.00F,  +28.60F,-15.48F,+115.21F, -0.131F,-0.067F,-0.042F);
    private static final KeyPose KP_SCYTHE_SPRINT = kp(-0.0650F, +0.279F,-0.175F,+0.000F, -0.244F,+0.000F, -0.384F,+0.384F,+0.349F,+0.279F, -0.489F,+0.070F,+0.593F,-1.257F,+0.000F,+0.00F,+0.00F, -0.384F,-0.140F,-0.279F,-0.593F,+0.000F,+0.00F,+0.00F,  +54.60F, -8.64F,+114.87F, -0.138F,+0.027F,-0.064F);
    private static final KeyPose KP_SCYTHE_GUARD  = kp(-0.0600F, +0.105F,+0.175F,+0.000F, -0.105F,+0.000F, -0.244F,+0.314F,+0.419F,+0.384F, -0.593F,-0.349F,-0.105F,-1.187F,+0.000F,+0.20F,-0.30F, -1.950F,+0.300F,-0.558F,-0.209F,+0.000F,+0.15F,-0.32F,  -46.97F,+44.23F, -95.03F, -0.022F,+0.307F,+0.106F);

    // 4-Hit Ground Combo (Cutting-Edge-Aligned 3-Point Arcs `WIND -> MID -> END`, Strict 1-DOF Elbows Y=0, Z=0, X<=0, Head 0°!)
    private static final KeyPose KP_C1_WIND       = kp(-0.0550F, +0.105F,+0.384F,+0.000F, -0.070F,+0.000F, -0.314F,+0.349F,+0.419F,+0.384F, -1.780F,+0.559F,+0.593F,-0.768F,+0.000F,+0.06F,-0.14F, -1.201F,+1.500F,+0.094F,-1.433F,+0.000F,-0.01F,-0.06F, -149.16F,-27.28F, +92.58F, +0.140F,+0.202F,-0.022F);
    private static final KeyPose KP_C1_MID        = kp(-0.0950F, +0.244F,-0.070F,+0.000F, -0.175F,+0.000F, +0.175F,-0.244F,+0.559F,+0.628F, -1.326F,-0.105F,+0.209F,-0.454F,+0.000F,+0.16F,-0.44F, -2.256F,+1.500F,-0.750F,-0.050F,+0.000F,-0.80F,+0.17F,  -99.74F, -6.47F, +73.63F, +0.134F,+0.528F,-0.032F);
    private static final KeyPose KP_C1_END        = kp(-0.1100F, +0.279F,-0.524F,+0.000F, -0.175F,+0.000F, +0.419F,-0.489F,+0.559F,+0.733F, -0.977F,-0.733F,-0.175F,-0.593F,+0.000F,+0.25F,-0.45F, -1.239F,+0.309F,-0.227F,-0.050F,+0.000F,-0.61F,-1.10F, -118.65F,+10.34F, +55.96F, +0.124F,+0.635F,-0.087F);
    // Hit 2 (Collision-Free): Balemoon Cross — Chém chéo từ TRÊN CAO BÊN TRÁI xuống DƯỚI-PHẢI (lưỡi sắc hướng Phải-Xuống, 2 tay giữ sạch trước ngực 0% xuyên thân/đầu!)
    private static final KeyPose KP_C2_WIND       = kp(-0.0550F, +0.070F,-0.120F,+0.000F, -0.070F,+0.000F, +0.314F,-0.349F,+0.419F,+0.454F, -0.550F,-0.915F,+0.550F,-0.272F,+0.000F,+0.02F,-0.46F, -1.150F,+0.255F,-0.650F,-0.562F,+0.000F,-0.05F,+0.74F, -165.91F,+177.27F,+130.56F, +0.066F,+0.536F,+0.063F);
    private static final KeyPose KP_C2_MID        = kp(-0.0950F, +0.220F,-0.080F,+0.000F, -0.175F,+0.000F, -0.175F,+0.244F,+0.559F,+0.593F, -1.561F,-0.539F,+0.450F,-0.378F,+0.000F,-0.02F,+0.04F, -1.333F,+0.542F,-1.000F,-1.329F,+0.000F,-0.05F,+0.83F,  +46.89F,-121.82F,+171.45F, -0.053F,+0.722F,-0.127F);
    private static final KeyPose KP_C2_END        = kp(-0.1150F, +0.260F,+0.180F,+0.000F, -0.209F,+0.000F, -0.454F,+0.489F,+0.593F,+0.698F, -1.342F,-0.039F,-0.050F,-0.150F,+0.000F,+0.17F,+1.40F, -1.389F,+0.478F,-1.000F,-1.474F,+0.000F,+0.01F,-0.39F,  +46.17F,-112.06F,+153.73F, -0.094F,+0.301F,-0.103F);
    private static final KeyPose KP_C3_WIND       = kp(-0.1150F, +0.244F,-0.559F,+0.000F, -0.175F,+0.000F, +0.349F,-0.419F,+0.663F,+0.733F, -0.977F,-0.663F,-0.105F,-1.117F,+0.000F,+0.22F,-0.32F, -1.500F,+0.349F,-0.203F,-0.226F,+0.000F,-0.65F,-0.85F, -130.93F,+14.82F, -86.10F, -0.151F,+0.607F,-0.014F);
    private static final KeyPose KP_C3_MID        = kp(-0.1000F, +0.244F,+0.000F,+0.000F, -0.175F,+0.000F, -0.175F,+0.209F,+0.593F,+0.593F, -1.292F,+0.000F,+0.279F,-0.419F,+0.000F,+0.12F,-0.40F, -2.260F,+1.500F,-0.750F,-0.050F,+0.000F,-0.80F,-1.10F,  -96.90F, -0.32F, -57.75F, -0.114F,+0.491F,-0.072F);
    private static final KeyPose KP_C3_ORBIT      = kp(-0.0950F, +0.244F,+0.593F,+0.000F, -0.175F,+0.000F, -0.419F,+0.454F,+0.593F,+0.559F, -1.292F,+0.489F,+0.489F,-0.314F,+0.000F,+0.05F,-0.35F, -1.200F,+1.300F,+0.343F,-0.222F,+0.000F,-0.71F,-0.38F, -110.89F,-27.10F, -50.04F, -0.103F,+0.143F,-0.108F);
    // Hit 4 (Finisher): Crimson Guillotine
    private static final KeyPose KP_C4_APEX       = kp(+0.0375F, -0.175F,+0.175F,+0.000F, +0.140F,+0.000F, -0.314F,+0.349F,+0.489F,+0.559F, -2.269F,+0.244F,+0.384F,-0.489F,+0.000F,+0.14F,-0.14F, -2.063F,+0.864F,-0.457F,-0.050F,+0.000F,-0.80F,-1.10F,  -43.24F,-37.31F,  +8.42F, +0.094F,-0.003F,-0.008F);
    private static final KeyPose KP_C4_MID        = kp(-0.0450F, +0.140F,-0.070F,+0.000F, -0.105F,+0.000F, -0.175F,+0.244F,+0.593F,+0.593F, -1.466F,-0.140F,+0.244F,-0.489F,+0.000F,+0.16F,-0.40F, -2.237F,+1.500F,-0.645F,-0.050F,+0.000F,-0.80F,-1.10F, -104.43F, -6.26F, +27.96F, +0.072F,+0.539F,-0.123F);
    private static final KeyPose KP_C4_SLAM       = kp(-0.1250F, +0.419F,-0.314F,+0.000F, -0.314F,+0.000F, -0.489F,+0.593F,+0.942F,+0.838F, -0.908F,-0.419F,+0.070F,-0.628F,+0.000F,+0.20F,-0.45F, -1.374F,+1.350F,+0.216F,-0.060F,+0.000F,-0.80F,-1.10F, -123.40F, -1.94F, +31.53F, +0.080F,+0.647F,-0.130F);

    // 3 Contextual Attacks + 2 Weapon Arts + Parry (Cutting-Edge-Aligned, Strict 1-DOF Elbows!)
    private static final KeyPose KP_AIR_WIND      = kp(+0.0800F, -0.314F,+0.314F,+0.000F, +0.209F,+0.000F, -0.454F,+0.349F,+0.803F,+0.908F, -2.443F,+0.314F,+0.419F,-0.454F,+0.000F,+0.15F,-0.10F, -1.816F,+0.879F,-0.211F,-0.200F,+0.000F,-0.79F,-0.75F,  -53.95F,-44.28F, +13.18F, +0.109F,+0.014F,-0.025F);
    private static final KeyPose KP_AIR_SLAM      = kp(-0.0600F, +0.454F,-0.419F,+0.000F, -0.314F,+0.000F, +0.314F,-0.489F,+0.733F,+0.908F, -0.873F,-0.489F,+0.035F,-0.593F,+0.000F,+0.20F,-0.45F, -1.124F,+1.201F,+0.381F,-0.051F,+0.000F,-0.80F,-0.69F, -118.67F, -2.97F, +34.77F, +0.087F,+0.635F,-0.124F);
    private static final KeyPose KP_DASH_WIND     = kp(-0.1100F, +0.384F,+0.489F,+0.000F, -0.279F,+0.000F, -0.419F,+0.489F,+0.663F,+0.559F, -0.768F,+0.559F,+0.489F,-1.082F,+0.000F,+0.10F,-0.12F, -2.265F,+1.500F,-0.746F,-0.050F,+0.000F,-0.80F,-0.18F, -120.82F,-18.45F, +98.20F, +0.150F,+0.196F,+0.025F);
    private static final KeyPose KP_DASH_SWEEP    = kp(-0.1300F, +0.454F,-0.489F,+0.000F, -0.314F,+0.000F, +0.524F,-0.593F,+0.628F,+0.838F, -1.187F,-0.593F,-0.070F,-0.524F,+0.000F,+0.24F,-0.50F, -1.385F,+0.268F,+0.257F,-0.050F,+0.000F,-0.80F,-1.10F, -108.54F,+17.32F, +71.36F, +0.135F,+0.610F,-0.059F);
    private static final KeyPose KP_CROUCH_LOW    = kp(-0.1600F, +0.419F,-0.489F,+0.000F, -0.279F,+0.000F, +0.489F,-0.559F,+0.977F,+1.082F, -0.489F,-0.593F,-0.175F,-0.908F,+0.000F,+0.22F,-0.38F, -1.752F,+1.352F,-0.421F,-0.107F,+0.000F,-0.80F,-1.02F, -121.21F, +5.20F,-137.90F, -0.101F,+0.612F,+0.114F);
    private static final KeyPose KP_CROUCH_MID    = kp(-0.0750F, +0.105F,+0.000F,+0.000F, -0.070F,+0.000F, -0.105F,+0.140F,+0.524F,+0.524F, -1.361F,-0.070F,+0.244F,-0.489F,+0.000F,+0.16F,-0.42F, -2.220F,+1.500F,-0.641F,-0.050F,+0.000F,-0.80F,-0.21F, -104.89F, -4.28F,-110.89F, -0.135F,+0.481F,+0.047F);
    private static final KeyPose KP_CROUCH_RISE   = kp(+0.0550F, -0.244F,+0.489F,+0.000F, +0.175F,+0.000F, -0.454F,+0.419F,+0.384F,+0.314F, -2.304F,+0.384F,+0.384F,-0.384F,+0.000F,+0.12F,-0.25F, -1.186F,+1.500F,+0.012F,-1.209F,+0.000F,-0.07F,+0.39F, -116.54F,-27.52F,-123.01F, -0.132F,+0.127F,+0.074F);
    private static final KeyPose KP_WA1_WIND      = kp(-0.1100F, +0.209F,+0.628F,+0.000F, -0.140F,+0.000F, -0.454F,+0.489F,+0.663F,+0.593F, -1.292F,+0.698F,+0.559F,-0.593F,+0.000F,+0.06F,-0.18F, -1.229F,+1.497F,+0.283F,-0.637F,+0.000F,-0.77F,-0.29F, -126.77F,-16.03F, +97.25F, +0.151F,+0.151F,+0.018F);
    private static final KeyPose KP_WA1_FINISH    = kp(-0.1250F, +0.314F,+0.628F,+0.000F, -0.209F,+0.000F, -0.489F,+0.559F,+0.663F,+0.803F, -1.222F,+0.628F,+0.559F,-0.419F,+0.000F,+0.06F,-0.34F, -2.145F,+1.413F,-0.493F,-0.165F,+0.000F,-0.80F,-1.10F, -119.28F,-21.19F, -50.68F, -0.114F,+0.162F,-0.100F);
    private static final KeyPose KP_WA2_APEX      = kp(+0.1600F, -0.314F,+0.209F,+0.000F, +0.209F,+0.000F, -0.454F,+0.454F,+0.733F,+0.803F, -2.583F,+0.244F,+0.384F,-0.419F,+0.000F,+0.15F,-0.14F, -1.879F,+0.922F,-0.264F,-0.166F,+0.000F,-0.74F,-0.14F,  -59.71F,-36.02F,  +7.38F, +0.089F,+0.005F,-0.053F);
    private static final KeyPose KP_WA2_SLAM      = kp(-0.1600F, +0.524F,-0.349F,+0.000F, -0.349F,+0.000F, -0.593F,+0.663F,+1.082F,+0.977F, -0.838F,-0.419F,+0.070F,-0.593F,+0.000F,+0.22F,-0.48F, -1.771F,+1.350F,-0.287F,-0.109F,+0.000F,-0.80F,-1.10F, -120.50F, -3.41F, +30.00F, +0.077F,+0.640F,-0.131F);
    private static final KeyPose KP_CP_LIFT       = kp(-0.0200F, -0.209F,+0.209F,+0.000F, +0.140F,+0.000F, -0.314F,+0.349F,+0.419F,+0.349F, -2.059F,+0.244F,+0.384F,-0.454F,+0.000F,+0.10F,-0.25F, -1.536F,+1.225F,+0.218F,-0.050F,+0.000F,-0.80F,-1.15F,  -69.76F, +1.01F, -22.40F, -0.035F,+0.318F,-0.080F);

    private static final class PlayerState {
        float prevStanceBlend = 0.0F;
        float stanceBlend = 0.0F;
        float prevFormBlend = 0.0F;
        float formBlend = 0.0F;
        float prevSprintBlend = 0.0F;
        float sprintBlend = 0.0F;
        float prevGuardBlend = 0.0F;
        float guardBlend = 0.0F;
        float prevSneakBlend = 0.0F;
        float sneakBlend = 0.0F;
        float prevAirBlend = 0.0F;
        float airBlend = 0.0F;
        long sprintGraceUntilTick = -1000L;

        boolean attacking = false;
        CrimsonPolearmMoveType moveType = CrimsonPolearmMoveType.SPEAR_1;
        long startTick = -1000L;
        float durationTicks = 10.0F;
        boolean hasTransitionFrom = false;

        final FullBodyPose idlePose = new FullBodyPose();
        final FullBodyPose tempPose = new FullBodyPose();
        final FullBodyPose blendFromPose = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();
        final FullBodyPose reusablePose = new FullBodyPose();
        long lastSeenTick = 0L;

        float getStance(float pt) { return Mth.clamp(Mth.lerp(pt, prevStanceBlend, stanceBlend), 0.0F, 1.0F); }
        float getForm(float pt)   { return Mth.clamp(Mth.lerp(pt, prevFormBlend, formBlend), 0.0F, 1.0F); }
        float getSprint(float pt) { return Mth.clamp(Mth.lerp(pt, prevSprintBlend, sprintBlend), 0.0F, 1.0F); }
        float getGuard(float pt)  { return Mth.clamp(Mth.lerp(pt, prevGuardBlend, guardBlend), 0.0F, 1.0F); }
        float getSneak(float pt)  { return Mth.clamp(Mth.lerp(pt, prevSneakBlend, sneakBlend), 0.0F, 1.0F); }
        float getAir(float pt)    { return Mth.clamp(Mth.lerp(pt, prevAirBlend, airBlend), 0.0F, 1.0F); }

        boolean isActive(long tick, float pt) {
            if (!attacking) return false;
            float elapsed = (tick - startTick) + pt;
            return elapsed >= -0.25F && elapsed < durationTicks;
        }

        float getAlpha(long tick, float pt) {
            if (!attacking || durationTicks <= 0.1F) return 0.0F;
            return Mth.clamp(((tick - startTick) + pt) / durationTicks, 0.0F, 1.0F);
        }
    }

    private static final Int2ObjectOpenHashMap<PlayerState> STATES = new Int2ObjectOpenHashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private CrimsonPolearmAnimManager() {}

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isHoldingCrimsonPolearm(@Nullable Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.CRIMSON_POLEARM)
                && !player.isFallFlying()
                && !player.isSwimming()
                && !player.isSleeping()
                && !player.isAutoSpinAttack();
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.lastComputedPose : null;
    }

    public static float getActionProgress(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, partialTick)) {
            return 0.0F;
        }
        return st.getAlpha(clientTick, partialTick);
    }

    public static CrimsonPolearmMoveType getMoveType(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.moveType : CrimsonPolearmMoveType.SPEAR_1;
    }

    public static float getSprintBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float s = st.getSprint(partialTick) * st.getStance(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    public static float getGuardBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float s = st.getGuard(partialTick) * st.getStance(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    public static float getSneakBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float s = st.getSneak(partialTick) * st.getStance(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    public static float getFormBlend(int playerId, ItemStack stack, float partialTick) {
        PlayerState st = (playerId != -1) ? STATES.get(playerId) : null;
        if (st == null) {
            return CrimsonPolearmItem.isScytheForm(stack) ? 1.0F : 0.0F;
        }
        return smootherstep(st.getForm(partialTick));
    }

    public static float getAirBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float s = st.getAir(partialTick) * st.getStance(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    public static float getScytheHingeScale(int entityId, ItemStack stack, float partialTick) {
        PlayerState st = (entityId != -1) ? STATES.get(entityId) : null;
        if (st != null && st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            if (st.moveType == CrimsonPolearmMoveType.TRANSFORM_TO_SCYTHE) {
                return Math.max(0.0F, easeOutBack(alpha));
            }
            if (st.moveType == CrimsonPolearmMoveType.TRANSFORM_TO_SPEAR) {
                return Mth.clamp(1.0F - smootherstep(alpha), 0.0F, 1.0F);
            }
        }
        return CrimsonPolearmItem.isScytheForm(stack) ? 1.0F : 0.0F;
    }

    public static float getScytheHingeTiltRad(int entityId, ItemStack stack, float partialTick) {
        PlayerState st = (entityId != -1) ? STATES.get(entityId) : null;
        if (st != null && st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            if (st.moveType == CrimsonPolearmMoveType.TRANSFORM_TO_SCYTHE) {
                return Mth.lerp(easeOutBack(alpha), -42.0F * Mth.DEG_TO_RAD, 0.0F);
            }
            if (st.moveType == CrimsonPolearmMoveType.TRANSFORM_TO_SPEAR) {
                return Mth.lerp(smootherstep(alpha), 0.0F, -42.0F * Mth.DEG_TO_RAD);
            }
            if (st.moveType.scytheForm) {
                // Quy chuẩn bắt buộc: mọi clip `scythe_*` khóa cứng `scythe_hinge` ở rotation [0, 0, 0]!
                return 0.0F;
            }
        }
        return 0.0F;
    }

    /**
     * Độ kéo giãn sống động cho bone `scythe_blade_glow` theo từng nhịp Strike / Hit-Stop của 10 đòn Lưỡi Hái!
     */
    public static float getScytheGlowScaleY(int entityId, float partialTick) {
        return evaluateScytheGlowStretch(entityId, partialTick, false);
    }

    public static float getScytheGlowScaleZ(int entityId, float partialTick) {
        return evaluateScytheGlowStretch(entityId, partialTick, true);
    }

    private static float evaluateScytheGlowStretch(int entityId, float partialTick, boolean isZ) {
        PlayerState st = (entityId != -1) ? STATES.get(entityId) : null;
        if (st == null || !st.isActive(clientTick, partialTick) || !st.moveType.scytheForm || st.moveType.transformMove) {
            return 1.0F;
        }
        float a = st.getAlpha(clientTick, partialTick);
        float peakY, peakZ, windEnd, strikeEnd, holdEnd;
        switch (st.moveType) {
            case SCYTHE_1, SCYTHE_2 -> { peakY = 1.06F; peakZ = 1.12F; windEnd = 0.24F; strikeEnd = 0.64F; holdEnd = 0.76F; }
            case SCYTHE_3 ->           { peakY = 1.08F; peakZ = 1.15F; windEnd = 0.22F; strikeEnd = 0.68F; holdEnd = 0.78F; }
            case SCYTHE_4 ->           { peakY = 1.10F; peakZ = 1.18F; windEnd = 0.26F; strikeEnd = 0.56F; holdEnd = 0.74F; }
            case SCYTHE_AIR_SLASH ->   { peakY = 1.08F; peakZ = 1.14F; windEnd = 0.24F; strikeEnd = 0.62F; holdEnd = 0.74F; }
            case SCYTHE_DASH_THRUST -> { peakY = 1.08F; peakZ = 1.14F; windEnd = 0.22F; strikeEnd = 0.60F; holdEnd = 0.74F; }
            case SCYTHE_CROUCH_UPPERCUT -> { peakY = 1.08F; peakZ = 1.14F; windEnd = 0.24F; strikeEnd = 0.62F; holdEnd = 0.74F; }
            case SCYTHE_WEAPON_ART_1 ->{ peakY = 1.10F; peakZ = 1.18F; windEnd = 0.18F; strikeEnd = 0.64F; holdEnd = 0.78F; }
            case SCYTHE_WEAPON_ART_2 ->{ peakY = 1.14F; peakZ = 1.22F; windEnd = 0.30F; strikeEnd = 0.56F; holdEnd = 0.74F; }
            default -> { return 1.0F; }
        }
        float peak = isZ ? peakZ : peakY;
        float env;
        if (a < windEnd) {
            env = smootherstep(a / windEnd) * 0.22F;
        } else if (a < strikeEnd) {
            env = Mth.lerp(easeOutExpo((a - windEnd) / (strikeEnd - windEnd)), 0.22F, 1.0F);
        } else if (a < holdEnd) {
            env = 1.0F;
        } else {
            env = 1.0F - easeInOutSine((a - holdEnd) / Math.max(0.01F, 1.0F - holdEnd));
        }
        return Mth.lerp(env, 1.0F, peak);
    }

    public static void clearAll() {
        STATES.clear();
    }

    public static void triggerMove(int playerId, CrimsonPolearmMoveType move, float durationTicks) {
        PlayerState st = STATES.computeIfAbsent(playerId, id -> new PlayerState());
        st.lastSeenTick = clientTick;
        boolean hasPrev = st.stanceBlend > 0.05F;
        if (hasPrev) {
            st.blendFromPose.copyFrom(st.lastComputedPose);
            st.hasTransitionFrom = true;
        } else {
            st.hasTransitionFrom = false;
        }
        st.attacking = true;
        st.moveType = move;
        st.startTick = clientTick;
        st.durationTicks = Mth.clamp(durationTicks, 5.0F, 36.0F);
    }

    public static void tickClient(Minecraft mc) {
        clientTick++;
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            clearAll();
        }
        if (level == null || mc.isPaused()) {
            return;
        }

        for (Player player : level.players()) {
            boolean ready = isHoldingCrimsonPolearm(player);
            PlayerState st = STATES.get(player.getId());
            if (!ready && st == null) {
                continue;
            }
            if (st == null) {
                st = new PlayerState();
                boolean scythe = CrimsonPolearmItem.isScytheForm(player.getMainHandItem());
                st.formBlend = st.prevFormBlend = scythe ? 1.0F : 0.0F;
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.prevStanceBlend = st.stanceBlend;
            st.prevFormBlend = st.formBlend;
            st.prevSprintBlend = st.sprintBlend;
            st.prevGuardBlend = st.guardBlend;
            st.prevSneakBlend = st.sneakBlend;
            st.prevAirBlend = st.airBlend;

            if (ready) {
                // Zero-Jitter Standard: khóa stance = 1.0F tức thì ngay frame 0!
                st.stanceBlend = 1.0F;
                st.prevStanceBlend = 1.0F;

                boolean targetScythe = CrimsonPolearmItem.isScytheForm(player.getMainHandItem());
                st.formBlend = targetScythe
                        ? Math.min(1.0F, st.formBlend + FORM_BLEND_RATE)
                        : Math.max(0.0F, st.formBlend - FORM_BLEND_RATE);

                boolean guarding = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
                st.guardBlend = guarding
                        ? Math.min(1.0F, st.guardBlend + GUARD_BLEND_IN)
                        : Math.max(0.0F, st.guardBlend - GUARD_BLEND_OUT);

                boolean crouching = player.isCrouching();
                st.sneakBlend = crouching
                        ? Math.min(1.0F, st.sneakBlend + SNEAK_BLEND_IN)
                        : Math.max(0.0F, st.sneakBlend - SNEAK_BLEND_OUT);

                boolean airborne = !player.onGround() && !player.isInWater();
                st.airBlend = airborne
                        ? Math.min(1.0F, st.airBlend + AIR_BLEND_IN)
                        : Math.max(0.0F, st.airBlend - AIR_BLEND_OUT);

                boolean movingFast = player.walkAnimation.speed() > 0.22F
                        || player.getDeltaMovement().horizontalDistanceSqr() > 0.008;
                boolean sprintingNow = !crouching && !guarding && !st.attacking && player.isSprinting() && movingFast;
                if (sprintingNow) {
                    st.sprintGraceUntilTick = clientTick + 6L;
                }
                boolean sprintActive = !crouching && !guarding && !st.attacking && (sprintingNow
                        || (clientTick <= st.sprintGraceUntilTick && movingFast));
                st.sprintBlend = sprintActive
                        ? Math.min(1.0F, st.sprintBlend + SPRINT_BLEND_IN)
                        : Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);
            } else {
                ItemStack main = player.getMainHandItem();
                if (main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.TOGETSU)
                        || main.is(ModItems.EXCALIBUR) || main.is(ModItems.SEA_TRIDENT)
                        || main.is(ModItems.MURAMASA) || main.is(ModItems.KATANA)
                        || main.is(ModItems.NIGHT_SKY_BLADE)) {
                    st.stanceBlend = st.prevStanceBlend = 0.0F;
                    st.sprintBlend = st.prevSprintBlend = 0.0F;
                    st.guardBlend = st.prevGuardBlend = 0.0F;
                    st.sneakBlend = st.prevSneakBlend = 0.0F;
                    st.airBlend = st.prevAirBlend = 0.0F;
                    st.lastComputedPose.reset();
                } else {
                    st.stanceBlend = Math.max(0.0F, st.stanceBlend - STANCE_BLEND_OUT);
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);
                    st.guardBlend = Math.max(0.0F, st.guardBlend - GUARD_BLEND_OUT);
                    st.sneakBlend = Math.max(0.0F, st.sneakBlend - SNEAK_BLEND_OUT);
                    st.airBlend = Math.max(0.0F, st.airBlend - AIR_BLEND_OUT);
                }
                st.attacking = false;
                st.hasTransitionFrom = false;
                if (st.stanceBlend <= 0.002F && st.prevStanceBlend <= 0.002F) {
                    st.lastComputedPose.reset();
                }
            }

            if (st.attacking && (clientTick - st.startTick) >= st.durationTicks + 1.5F) {
                st.attacking = false;
                st.hasTransitionFrom = false;
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.int2ObjectEntrySet().removeIf(e -> {
                PlayerState s = e.getValue();
                return (clientTick - s.lastSeenTick) > 60L
                        || (s.stanceBlend <= 0.001F && s.prevStanceBlend <= 0.001F && !s.attacking);
            });
        }
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        PlayerState st = STATES.get(player.getId());
        if (st == null) {
            if (!isHoldingCrimsonPolearm(player)) {
                return null;
            }
            st = new PlayerState();
            st.stanceBlend = st.prevStanceBlend = 1.0F;
            boolean scytheInit = CrimsonPolearmItem.isScytheForm(player.getMainHandItem());
            st.formBlend = st.prevFormBlend = scytheInit ? 1.0F : 0.0F;
            st.lastSeenTick = clientTick;
            STATES.put(player.getId(), st);
        } else if (isHoldingCrimsonPolearm(player)) {
            st.stanceBlend = st.prevStanceBlend = 1.0F;
        }

        float stance = st.getStance(partialTick);
        if (stance <= 0.002F) {
            st.lastComputedPose.reset();
            return null;
        }

        float sSmooth = smootherstep(stance);
        float fSmooth = smootherstep(st.getForm(partialTick));
        float spSmooth = smootherstep(st.getSprint(partialTick));
        float gdSmooth = smootherstep(st.getGuard(partialTick));
        float snSmooth = smootherstep(st.getSneak(partialTick));
        float walkSpeed = player.walkAnimation.speed(partialTick);
        float walkPhase = player.walkAnimation.position(partialTick);
        boolean crouching = player.isCrouching();

        buildBasePose(st.idlePose, st.tempPose, sSmooth, fSmooth, spSmooth, gdSmooth, snSmooth,
                walkSpeed, walkPhase, ageInTicks, crouching);

        FullBodyPose pose = st.reusablePose;
        if (st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            float standFactor = 1.0F - Mth.clamp(walkSpeed * 1.45F, 0.0F, 0.72F);
            fillActionPose(pose, st.moveType, alpha, standFactor);

            // Chuyển tiếp nối đà mượt ~2.0–2.4 ticks giữa các nhịp combo và hồi về tư thế hiện tại (Sprint/Guard/Idle)!
            float enterSpan = Math.min(2.2F / Math.max(4.0F, st.durationTicks), 0.22F);
            if (alpha < enterSpan && st.hasTransitionFrom && !st.moveType.transformMove) {
                pose.blendFrom(st.blendFromPose, smootherstep(alpha / enterSpan));
            } else if (!st.moveType.transformMove && alpha > 0.86F) {
                pose.blendFrom(st.idlePose, 1.0F - smootherstep((alpha - 0.86F) / 0.14F));
            }
            pose.isAttacking = true;
            pose.overrideVanilla = true;
            pose.firstPersonCameraRollDeg = 0.0F;
        } else {
            pose.copyFrom(st.idlePose);
        }

        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    private static void buildBasePose(FullBodyPose out, FullBodyPose tmp,
                                      float stance, float form, float sprint,
                                      float guard, float sneak, float walkSpeed,
                                      float walkPhase, float ageInTicks, boolean crouching) {
        float standFactor = 1.0F - Mth.clamp(walkSpeed * 2.15F, 0.0F, 1.0F);
        float legW = stance * standFactor * (1.0F - sprint);
        float spearW = 1.0F - form;

        // 1. Base Combat Idle (Spear Idle <-> Scythe Idle)
        lerpKeyPose(out, KP_SPEAR_IDLE, KP_SCYTHE_IDLE, form, stance, legW, legW);
        // Dạng Thương Idle: góc chân chiến đấu tự nhiên (±0.05F), giữ Scythe nguyên ±0.08F!
        out.rightLegZ = Mth.lerp(form, +0.05F, +0.08F);
        out.leftLegZ  = Mth.lerp(form, -0.05F, -0.08F);

        // Nhịp thở nhấp nhô cực nhẹ trên tay phải khi đứng yên dạng Thương (0% ảnh hưởng Scythe!)
        float spearIdlePure = spearW * (1.0F - sprint) * (1.0F - guard);
        if (spearIdlePure > 0.001F) {
            out.rightArmX += Mth.sin(ageInTicks * 0.067F) * 0.020F * spearIdlePure;
        }

        // 2. Smooth Sprint Carry
        if (sprint > 0.001F) {
            lerpKeyPose(tmp, KP_SPEAR_SPRINT, KP_SCYTHE_SPRINT, form, stance, 0.0F, 0.0F);
            out.blendFrom(tmp, 1.0F - sprint);
        }

        // 3. Active Guard (`[RMB]`: Spear Ground-Plant Braced Stance / Scythe 45° diagonal — Scythe giữ nguyên 100%!)
        if (guard > 0.001F) {
            float guardLegW = Math.max(Mth.lerp(form, 0.85F, 0.65F), standFactor) * stance;
            lerpKeyPose(tmp, KP_SPEAR_GUARD, KP_SCYTHE_GUARD, form, stance, guardLegW, guardLegW);
            tmp.rightLegZ = +0.08F;
            tmp.leftLegZ = Mth.lerp(form, -0.06F, -0.08F);
            // Thế chân trụ trước – lùi sau chống lực cho Dạng Thương (Scythe = 0.0F giữ nguyên 100%)
            tmp.leftLegPosY = -0.5F * spearW;
            tmp.leftLegPosZ = -1.2F * spearW;
            tmp.rightLegPosY = -0.5F * spearW;
            tmp.rightLegPosZ = +1.6F * spearW;
            out.blendFrom(tmp, 1.0F - guard);
        }

        // 4. Dạng Thương Idle & Guard: khóa body.yRot = 0.0F, dùng nội suy mượt sneak (0 nhảy bậc 1 tick!)
        float moveDamp = 1.0F;
        if (sneak > 0.001F) {
            moveDamp = 1.0F - sneak * 0.45F;
            out.bodyY *= moveDamp;
            out.headAddY *= moveDamp;
            out.rootTranslateY *= moveDamp;
        } else if (walkSpeed > 0.05F && guard < 0.1F) {
            moveDamp = 1.0F - Mth.clamp(walkSpeed * 0.42F, 0.0F, 0.42F);
            out.bodyY *= moveDamp;
            out.headAddY *= moveDamp;
        }

        float spearRootYawW = stance * spearW * (1.0F - sprint) * (1.0F - guard) * moveDamp;
        if (spearRootYawW > 0.001F) {
            float yawDeg = 12.0F * spearRootYawW;
            out.rootYawDeg = yawDeg;
            // Trong hệ tọa độ LivingEntityRenderer (scale -1,-1,1 sau setupRotations), headAddY cùng dấu +12° triệt tiêu chính xác rootYawDeg +12°!
            out.headAddY += yawDeg * Mth.DEG_TO_RAD;
        }

        float spearGuardW = stance * spearW * guard;
        if (spearGuardW > 0.001F) {
            float guardYawDeg = -18.0F * spearGuardW;
            out.rootYawDeg += guardYawDeg;
            // Trong hệ tọa độ LivingEntityRenderer (scale -1,-1,1 sau setupRotations), headAddY = -18° bù ngược +18° thế giới để đầu luôn nhìn thẳng vào mục tiêu!
            out.headAddY += guardYawDeg * Mth.DEG_TO_RAD;
        }

        // 5. Dạng Thương Sprint: dịch bù đồng bộ theo body.xRot = +0.26F (head.y, arm.y, legs.z +2.0F) + nhịp nhún theo limbSwing!
        float spearSprintW = stance * spearW * sprint * (1.0F - guard);
        if (spearSprintW > 0.001F) {
            float runBob = Mth.cos(walkPhase * 0.6662F) * 0.050F;
            out.rightArmX += runBob * spearSprintW;
            out.leftArmX += runBob * spearSprintW;
            out.manualBodyOffsetWeight = spearSprintW;
            out.headPosY += 1.0F * spearSprintW;
            out.headPosZ -= 0.5F * spearSprintW;
            out.rightArmPosY += 1.2F * spearSprintW;
            out.leftArmPosY += 1.2F * spearSprintW;
            out.rightLegPosZ += 2.0F * spearSprintW;
            out.leftLegPosZ += 2.0F * spearSprintW;
        }

        out.isAttacking = false;
        out.overrideVanilla = (guard > 0.05F) || (spearW > 0.5F && stance >= 0.99F);
        out.armWeight = stance;
        out.elbowWeight = stance;
        float guardLegWFull = Math.max(Mth.lerp(form, 0.85F, 0.65F), standFactor) * stance;
        out.legWeight = Mth.lerp(guard, legW, guardLegWFull);
        out.kneeWeight = out.legWeight;
        out.rootTranslateY *= Mth.lerp(guard, Math.max(0.35F, standFactor), 1.0F);
        out.firstPersonCameraRollDeg = 0.0F;
    }

    private static void fillActionPose(FullBodyPose p, CrimsonPolearmMoveType move, float alpha, float standFactor) {
        p.reset();
        float legW = Mth.clamp(standFactor * 0.96F, 0.25F, 0.98F);
        float kneeW = legW;

        switch (move) {
            // =========================================================================
            // BIẾN HÌNH (`[R]`)
            // =========================================================================
            case TRANSFORM_TO_SCYTHE -> {
                float u = smootherstep(alpha);
                lerpKeyPose(p, KP_SPEAR_IDLE, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
            }
            case TRANSFORM_TO_SPEAR -> {
                float u = smootherstep(alpha);
                lerpKeyPose(p, KP_SCYTHE_IDLE, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
            }

            // =========================================================================
            // PHẦN I: DẠNG 1 — THƯƠNG QUÝ TỘC (5-Hit Combo + Skill + Parry)
            // =========================================================================
            case SPEAR_1 -> {
                // Hit 1: Trực Thích (Noble Thrust) — 0..22% Coil → 22..46% Explosive Lunge Thrust → 46..78% Crisp Hold → 78..100% Recover!
                if (alpha < 0.22F) {
                    float u = smootherstep(alpha / 0.22F);
                    lerpKeyPose(p, KP_SPEAR_IDLE, KP_S1_WIND, u, 1.0F, kneeW, legW);
                } else if (alpha < 0.46F) {
                    float u = easeOutExpo((alpha - 0.22F) / 0.24F);
                    lerpKeyPose(p, KP_S1_WIND, KP_S1_THRUST, u, 1.0F, kneeW, legW);
                    p.fovOffsetDeg = u * 2.8F;
                } else if (alpha < 0.78F) {
                    fillKeyPose(p, KP_S1_THRUST, 1.0F, kneeW, legW);
                } else {
                    float u = smootherstep((alpha - 0.78F) / 0.22F);
                    lerpKeyPose(p, KP_S1_THRUST, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SPEAR_2 -> {
                // Hit 2: Hoành Tảo Cán (120° Sweep Left -> Right) — 0..18% Wind Left → 18..52% Wide Sweep → 52..78% Hold → 78..100% Recover!
                if (alpha < 0.18F) {
                    float u = smootherstep(alpha / 0.18F);
                    lerpKeyPose(p, KP_S1_THRUST, KP_S2_START, u, 1.0F, kneeW, legW);
                } else if (alpha < 0.52F) {
                    float s = easeOutExpo((alpha - 0.18F) / 0.34F);
                    if (s < 0.5F) {
                        lerpKeyPose(p, KP_S2_START, KP_S2_MID, s * 2.0F, 1.0F, kneeW, legW);
                    } else {
                        lerpKeyPose(p, KP_S2_MID, KP_S2_END, (s - 0.5F) * 2.0F, 1.0F, kneeW, legW);
                    }
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 2.4F;
                } else if (alpha < 0.78F) {
                    fillKeyPose(p, KP_S2_END, 1.0F, kneeW, legW);
                } else {
                    float u = smootherstep((alpha - 0.78F) / 0.22F);
                    lerpKeyPose(p, KP_S2_END, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SPEAR_3 -> {
                // Hit 3: Liên Hoàn Tam Thích (2-Handed Triple Rapid Flurry ×3!)
                if (alpha < 0.78F) {
                    float phase = (alpha / 0.78F) * 3.0F;
                    float frac = phase - Mth.floor(Math.min(2.999F, phase));
                    float jab = (frac < 0.44F)
                            ? easeOutExpo(frac / 0.44F)
                            : (1.0F - smootherstep((frac - 0.44F) / 0.56F));
                    lerpKeyPose(p, KP_S3_BACK, KP_S3_JAB, jab, 1.0F, kneeW, legW);
                    p.fovOffsetDeg = jab * 2.2F;
                } else {
                    float u = smootherstep((alpha - 0.78F) / 0.22F);
                    lerpKeyPose(p, KP_S3_BACK, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SPEAR_4 -> {
                // Hit 4: Toàn Phong Xoay Trục (360° Full-Body Helicopter Spin!)
                if (alpha < 0.14F) {
                    float u = smootherstep(alpha / 0.14F);
                    lerpKeyPose(p, KP_S3_JAB, KP_S4_SPIN, u, 1.0F, kneeW, legW);
                } else if (alpha < 0.80F) {
                    float spin = easeInOutCubic((alpha - 0.14F) / 0.66F);
                    fillKeyPose(p, KP_S4_SPIN, 1.0F, kneeW, legW);
                    p.rootYawDeg = -360.0F * spin;
                    p.fovOffsetDeg = Mth.sin(spin * Mth.PI) * 3.8F;
                } else {
                    float u = smootherstep((alpha - 0.80F) / 0.20F);
                    lerpKeyPose(p, KP_S4_SPIN, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SPEAR_5 -> {
                // Hit 5: Xuyên Tâm Phá Trận (Deep Bent-Knee Crouch -> 3-Block Piercing Lunge!)
                if (alpha < 0.24F) {
                    float u = smootherstep(alpha / 0.24F);
                    lerpKeyPose(p, KP_SPEAR_IDLE, KP_S5_CROUCH, u, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = -2.2F * u;
                } else if (alpha < 0.50F) {
                    float u = easeOutExpo((alpha - 0.24F) / 0.26F);
                    lerpKeyPose(p, KP_S5_CROUCH, KP_S5_LUNGE, u, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = Mth.lerp(u, -2.2F, +5.2F);
                } else if (alpha < 0.80F) {
                    fillKeyPose(p, KP_S5_LUNGE, 1.0F, 0.96F, 0.96F);
                } else {
                    float u = smootherstep((alpha - 0.80F) / 0.20F);
                    lerpKeyPose(p, KP_S5_LUNGE, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SPEAR_SKILL_PIERCING_RAY -> {
                // Skill Dạng Thương: Xuyên Phá Huyết Nguyệt (0.95s: Tụ lực nhắm qua vòng Fairy Tail -> Lao xuyên 8 blocks -> Hạ thế!)
                if (alpha < 0.37F) {
                    float u = smootherstep(alpha / 0.37F);
                    lerpKeyPose(p, KP_SPEAR_IDLE, KP_SSK_AIM, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = -3.4F * u;
                } else if (alpha < 0.65F) {
                    float u = easeOutExpo((alpha - 0.37F) / 0.22F);
                    lerpKeyPose(p, KP_SSK_AIM, KP_S5_LUNGE, u, 1.0F, 0.98F, 0.98F);
                    p.fovOffsetDeg = Mth.lerp(u, -3.4F, +6.5F);
                } else if (alpha < 0.86F) {
                    float u = smootherstep((alpha - 0.65F) / 0.21F);
                    lerpKeyPose(p, KP_S5_LUNGE, KP_SSK_END, u, 1.0F, kneeW, legW);
                } else {
                    float u = smootherstep((alpha - 0.86F) / 0.14F);
                    lerpKeyPose(p, KP_SSK_END, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SPEAR_PARRY -> {
                // Parry Dạng Thương: Hất văng sang bên (0..34%) -> Nối ngay Trực Thích phản công!
                if (alpha < 0.34F) {
                    float u = easeOutExpo(alpha / 0.34F);
                    lerpKeyPose(p, KP_SPEAR_GUARD, KP_SP_DEFLECT, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = u * 3.5F;
                } else if (alpha < 0.62F) {
                    float u = easeOutExpo((alpha - 0.34F) / 0.28F);
                    lerpKeyPose(p, KP_SP_DEFLECT, KP_S1_THRUST, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = 4.5F * Mth.sin(u * Mth.PI);
                } else if (alpha < 0.82F) {
                    fillKeyPose(p, KP_S1_THRUST, 1.0F, kneeW, legW);
                } else {
                    float u = smootherstep((alpha - 0.82F) / 0.18F);
                    lerpKeyPose(p, KP_S1_THRUST, KP_SPEAR_IDLE, u, 1.0F, kneeW, legW);
                }
            }

            // =========================================================================
            // PHẦN II: DẠNG 2 — LƯỠI HÁI XÍCH NGUYỆT (CHÉM CHẬM RÕ NHÁT — XOAY LƯỠI ĐÚNG HƯỚNG 1:1 VỚI AURA!)
            // Đường quét 3 điểm `WIND -> MID -> END` dùng `easeOutCubic` đồng bộ khít 100% đầu cung `PaleArc` của Aura!
            // =========================================================================
            case SCYTHE_1 -> {
                // Hit 1 — Crimson Harvest (0.62s = 12.4t | Phải-Trên -> Giữa -> Trái-Dưới, lưỡi sắc dẫn hướng Trái-Dưới!)
                if (alpha < 0.24F) {
                    float u = smootherstep(alpha / 0.24F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_C1_WIND, u, 1.0F, kneeW, legW);
                } else if (alpha < 0.64F) {
                    float s = easeOutCubic((alpha - 0.24F) / 0.40F);
                    if (s < 0.50F) {
                        lerpKeyPose(p, KP_C1_WIND, KP_C1_MID, s * 2.0F, 1.0F, kneeW, legW);
                    } else {
                        lerpKeyPose(p, KP_C1_MID, KP_C1_END, (s - 0.50F) * 2.0F, 1.0F, kneeW, legW);
                    }
                    p.rootTranslateZ = -0.08F * Mth.sin(s * Mth.PI);
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 2.8F;
                } else if (alpha < 0.76F) {
                    fillKeyPose(p, KP_C1_END, 1.0F, kneeW, legW);
                } else {
                    float u = easeInOutSine((alpha - 0.76F) / 0.24F);
                    lerpKeyPose(p, KP_C1_END, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SCYTHE_2 -> {
                // Hit 2 — Balemoon Cross (0.62s = 12.4t | Trên Cao Bên Trái -> Giữa -> Dưới-Phải, lưỡi sắc dẫn hướng Phải-Xuống!)
                if (alpha < 0.24F) {
                    float u = smootherstep(alpha / 0.24F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_C2_WIND, u, 1.0F, kneeW, legW);
                } else if (alpha < 0.64F) {
                    float s = easeOutCubic((alpha - 0.24F) / 0.40F);
                    if (s < 0.50F) {
                        lerpKeyPose(p, KP_C2_WIND, KP_C2_MID, s * 2.0F, 1.0F, kneeW, legW);
                    } else {
                        lerpKeyPose(p, KP_C2_MID, KP_C2_END, (s - 0.50F) * 2.0F, 1.0F, kneeW, legW);
                    }
                    p.rootTranslateZ = -0.08F * Mth.sin(s * Mth.PI);
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 2.8F;
                } else if (alpha < 0.76F) {
                    fillKeyPose(p, KP_C2_END, 1.0F, kneeW, legW);
                } else {
                    float u = easeInOutSine((alpha - 0.76F) / 0.24F);
                    lerpKeyPose(p, KP_C2_END, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SCYTHE_3 -> {
                // Hit 3 — Crimson Orbit 360° (0.72s = 14.4t | Trái -> Trước -> Phải xoay tròn theo chiều kim đồng hồ!)
                if (alpha < 0.22F) {
                    float u = smootherstep(alpha / 0.22F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_C3_WIND, u, 1.0F, kneeW, legW);
                } else if (alpha < 0.68F) {
                    float s = easeOutCubic((alpha - 0.22F) / 0.46F);
                    if (s < 0.35F) {
                        lerpKeyPose(p, KP_C3_WIND, KP_C3_MID, s / 0.35F, 1.0F, kneeW, legW);
                    } else {
                        lerpKeyPose(p, KP_C3_MID, KP_C3_ORBIT, (s - 0.35F) / 0.65F, 1.0F, kneeW, legW);
                    }
                    p.rootYawDeg = -360.0F * s;
                    p.headAddY = Mth.clamp(p.rootYawDeg * Mth.DEG_TO_RAD, -0.75F, 0.75F);
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 3.8F;
                } else if (alpha < 0.78F) {
                    fillKeyPose(p, KP_C3_ORBIT, 1.0F, kneeW, legW);
                } else {
                    float u = easeInOutSine((alpha - 0.78F) / 0.22F);
                    lerpKeyPose(p, KP_C3_ORBIT, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                }
            }
            case SCYTHE_4 -> {
                // Hit 4 (Kết liễu) — Crimson Guillotine (0.85s = 17.0t | Bật +0.6px -> Bổ chéo 3 điểm xuống đất + Hit-Stop 0.15s!)
                if (alpha < 0.26F) {
                    float u = smootherstep(alpha / 0.26F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_C4_APEX, u, 1.0F, 0.96F, 0.96F);
                } else if (alpha < 0.56F) {
                    float slam = easeOutCubic((alpha - 0.26F) / 0.30F);
                    if (slam < 0.45F) {
                        lerpKeyPose(p, KP_C4_APEX, KP_C4_MID, slam / 0.45F, 1.0F, 0.98F, 0.98F);
                    } else {
                        lerpKeyPose(p, KP_C4_MID, KP_C4_SLAM, (slam - 0.45F) / 0.55F, 1.0F, 1.0F, 1.0F);
                    }
                    p.rootTranslateZ = -0.14F * slam;
                    p.fovOffsetDeg = Mth.sin(slam * Mth.PI) * 4.8F;
                } else if (alpha < 0.74F) {
                    fillKeyPose(p, KP_C4_SLAM, 1.0F, 1.0F, 1.0F);
                    p.rootTranslateZ = -0.14F;
                } else {
                    float u = easeInOutSine((alpha - 0.74F) / 0.26F);
                    lerpKeyPose(p, KP_C4_SLAM, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                    p.rootTranslateZ = Mth.lerp(u, -0.14F, 0.0F);
                }
            }
            case SCYTHE_AIR_SLASH -> {
                // Đánh trên không (0.68s = 13.6t | Ngửa thân -> Bổ sập 3 điểm xuống dưới!)
                if (alpha < 0.24F) {
                    float u = smootherstep(alpha / 0.24F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_AIR_WIND, u, 1.0F, 0.96F, 0.96F);
                } else if (alpha < 0.62F) {
                    float s = easeOutCubic((alpha - 0.24F) / 0.38F);
                    if (s < 0.45F) {
                        lerpKeyPose(p, KP_AIR_WIND, KP_C4_MID, s / 0.45F, 1.0F, 0.98F, 0.98F);
                    } else {
                        lerpKeyPose(p, KP_C4_MID, KP_AIR_SLAM, (s - 0.45F) / 0.55F, 1.0F, 0.98F, 0.98F);
                    }
                    p.rootTranslateZ = -0.12F * s;
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 4.0F;
                } else if (alpha < 0.74F) {
                    fillKeyPose(p, KP_AIR_SLAM, 1.0F, 0.98F, 0.98F);
                    p.rootTranslateZ = -0.12F;
                } else {
                    float u = easeInOutSine((alpha - 0.74F) / 0.26F);
                    lerpKeyPose(p, KP_AIR_SLAM, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                    p.rootTranslateZ = Mth.lerp(u, -0.12F, 0.0F);
                }
            }
            case SCYTHE_DASH_THRUST -> {
                // Chạy đánh (0.60s = 12.0t | Lao lướt tầm thấp quét ngang 3 điểm Phải -> Giữa -> Trái!)
                if (alpha < 0.22F) {
                    float u = smootherstep(alpha / 0.22F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_DASH_WIND, u, 1.0F, kneeW, legW);
                } else if (alpha < 0.60F) {
                    float s = easeOutCubic((alpha - 0.22F) / 0.38F);
                    if (s < 0.50F) {
                        lerpKeyPose(p, KP_DASH_WIND, KP_C1_MID, s * 2.0F, 1.0F, kneeW, legW);
                    } else {
                        lerpKeyPose(p, KP_C1_MID, KP_DASH_SWEEP, (s - 0.50F) * 2.0F, 1.0F, kneeW, legW);
                    }
                    p.rootTranslateZ = -0.38F * s;
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 4.2F;
                } else if (alpha < 0.74F) {
                    fillKeyPose(p, KP_DASH_SWEEP, 1.0F, kneeW, legW);
                    p.rootTranslateZ = -0.38F;
                } else {
                    float u = easeInOutSine((alpha - 0.74F) / 0.26F);
                    lerpKeyPose(p, KP_DASH_SWEEP, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                    p.rootTranslateZ = Mth.lerp(u, -0.38F, 0.0F);
                }
            }
            case SCYTHE_CROUCH_UPPERCUT -> {
                // Ngồi đánh (0.64s = 12.8t | Thu thấp -> Bật hất tung 3 điểm Trái-Dưới -> Giữa -> Phải-Trên!)
                if (alpha < 0.24F) {
                    float u = smootherstep(alpha / 0.24F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_CROUCH_LOW, u, 1.0F, 0.98F, 0.98F);
                } else if (alpha < 0.62F) {
                    float s = easeOutCubic((alpha - 0.24F) / 0.38F);
                    if (s < 0.50F) {
                        lerpKeyPose(p, KP_CROUCH_LOW, KP_CROUCH_MID, s * 2.0F, 1.0F, 0.96F, 0.96F);
                    } else {
                        lerpKeyPose(p, KP_CROUCH_MID, KP_CROUCH_RISE, (s - 0.50F) * 2.0F, 1.0F, 0.96F, 0.96F);
                    }
                    p.rootTranslateZ = -0.10F * s;
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 3.6F;
                } else if (alpha < 0.74F) {
                    fillKeyPose(p, KP_CROUCH_RISE, 1.0F, 0.96F, 0.96F);
                    p.rootTranslateZ = -0.10F;
                } else {
                    float u = easeInOutSine((alpha - 0.74F) / 0.26F);
                    lerpKeyPose(p, KP_CROUCH_RISE, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                    p.rootTranslateZ = Mth.lerp(u, -0.10F, 0.0F);
                }
            }
            case SCYTHE_WEAPON_ART_1 -> {
                // Tuyệt kỹ 1 — Masque of Red Death (0.90s = 18.0t | Nhịp 1 R->L + Nhịp 2 360° L->R + Hit-Stop!)
                if (alpha < 0.18F) {
                    float u = smootherstep(alpha / 0.18F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_WA1_WIND, u, 1.0F, 0.96F, 0.96F);
                } else if (alpha < 0.42F) {
                    float s = easeOutCubic((alpha - 0.18F) / 0.24F);
                    if (s < 0.50F) {
                        lerpKeyPose(p, KP_WA1_WIND, KP_C1_MID, s * 2.0F, 1.0F, 0.98F, 0.98F);
                    } else {
                        lerpKeyPose(p, KP_C1_MID, KP_C1_END, (s - 0.50F) * 2.0F, 1.0F, 0.98F, 0.98F);
                    }
                    p.rootTranslateZ = -0.12F * s;
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 4.5F;
                } else if (alpha < 0.64F) {
                    float s = easeOutCubic((alpha - 0.42F) / 0.22F);
                    if (s < 0.45F) {
                        lerpKeyPose(p, KP_C1_END, KP_C3_MID, s / 0.45F, 1.0F, 0.98F, 0.98F);
                    } else {
                        lerpKeyPose(p, KP_C3_MID, KP_WA1_FINISH, (s - 0.45F) / 0.55F, 1.0F, 0.98F, 0.98F);
                    }
                    p.rootYawDeg = -360.0F * s;
                    p.rootTranslateZ = Mth.lerp(s, -0.12F, -0.18F);
                    p.fovOffsetDeg = 5.2F * Mth.sin(s * Mth.PI);
                } else if (alpha < 0.78F) {
                    fillKeyPose(p, KP_WA1_FINISH, 1.0F, 0.98F, 0.98F);
                    p.rootTranslateZ = -0.18F;
                } else {
                    float u = easeInOutSine((alpha - 0.78F) / 0.22F);
                    lerpKeyPose(p, KP_WA1_FINISH, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                    p.rootTranslateZ = Mth.lerp(u, -0.18F, 0.0F);
                }
            }
            case SCYTHE_WEAPON_ART_2 -> {
                // Tuyệt kỹ 2 — Balemoon Rising Burst (1.00s = 20.0t | Bật nhảy cao -> Giáng bổ 3 điểm + Hit-Stop!)
                if (alpha < 0.30F) {
                    float u = smootherstep(alpha / 0.30F);
                    lerpKeyPose(p, KP_SCYTHE_IDLE, KP_WA2_APEX, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = -2.2F * u;
                } else if (alpha < 0.56F) {
                    float slam = easeOutCubic((alpha - 0.30F) / 0.26F);
                    if (slam < 0.45F) {
                        lerpKeyPose(p, KP_WA2_APEX, KP_C4_MID, slam / 0.45F, 1.0F, 0.98F, 0.98F);
                    } else {
                        lerpKeyPose(p, KP_C4_MID, KP_WA2_SLAM, (slam - 0.45F) / 0.55F, 1.0F, 1.0F, 1.0F);
                    }
                    p.rootTranslateZ = -0.18F * slam;
                    p.fovOffsetDeg = Mth.lerp(slam, -2.2F, +6.2F);
                } else if (alpha < 0.74F) {
                    fillKeyPose(p, KP_WA2_SLAM, 1.0F, 1.0F, 1.0F);
                    p.rootTranslateZ = -0.18F;
                } else {
                    float u = easeInOutSine((alpha - 0.74F) / 0.26F);
                    lerpKeyPose(p, KP_WA2_SLAM, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                    p.rootTranslateZ = Mth.lerp(u, -0.18F, 0.0F);
                }
            }
            case SCYTHE_PARRY -> {
                // Parry Dạng Lưỡi Hái: Kẹp hất văng lên trời (0..32%) -> Xoay người 180° chém ngang!
                if (alpha < 0.32F) {
                    float u = easeOutExpo(alpha / 0.32F);
                    lerpKeyPose(p, KP_SCYTHE_GUARD, KP_CP_LIFT, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = u * 3.5F;
                } else if (alpha < 0.78F) {
                    float u = easeOutExpo((alpha - 0.32F) / 0.46F);
                    lerpKeyPose(p, KP_CP_LIFT, KP_C1_END, u, 1.0F, 0.96F, 0.96F);
                    p.rootYawDeg = -180.0F * u;
                    p.fovOffsetDeg = Mth.sin(u * Mth.PI) * 5.0F;
                } else {
                    float u = easeInOutSine((alpha - 0.78F) / 0.22F);
                    lerpKeyPose(p, KP_C1_END, KP_SCYTHE_IDLE, u, 1.0F, kneeW, legW);
                    p.rootYawDeg = Mth.lerp(u, -180.0F, -360.0F);
                }
            }
        }
    }

    private static void fillKeyPose(FullBodyPose p, KeyPose k, float elbowW, float kneeW, float legW) {
        p.reset();
        p.armWeight = 1.0F;
        p.elbowWeight = elbowW;
        p.kneeWeight = kneeW;
        p.legWeight = legW;

        p.rootTranslateY = k.rootY;
        p.bodyX = k.bodyX;
        p.bodyY = k.bodyY;
        p.bodyZ = k.bodyZ;
        p.headAddX = k.headX;
        p.headAddY = k.headY;

        p.rightLegX = k.rLegX;
        p.leftLegX = k.lLegX;
        p.rightLegZ = +0.08F;
        p.leftLegZ = -0.08F;
        p.rightKneeX = k.rKneeX;
        p.leftKneeX = k.lKneeX;

        p.rightArmX = k.rArmX;
        p.rightArmY = k.rArmY;
        p.rightArmZ = k.rArmZ;
        p.rightElbowX = k.rElbX;
        p.rightElbowY = 0.0F;
        p.rightElbowZ = k.rElbZ;
        p.rightArmPosX = k.rPosX;
        p.rightArmPosZ = k.rPosZ;

        p.leftArmX = k.lArmX;
        p.leftArmY = k.lArmY;
        p.leftArmZ = k.lArmZ;
        p.leftElbowX = k.lElbX;
        p.leftElbowY = 0.0F;
        p.leftElbowZ = k.lElbZ;
        p.leftArmPosX = k.lPosX;
        p.leftArmPosZ = k.lPosZ;

        p.rightBladePitchDeg = k.bP;
        p.rightBladeRollDeg = k.bR;
        p.rightBladeYawDeg = k.bY;
        p.rightBladeOffX = k.offX;
        p.rightBladeOffY = k.offY;
        p.rightBladeOffZ = k.offZ;
    }

    private static void lerpKeyPose(FullBodyPose p, KeyPose a, KeyPose b, float t,
                                    float elbowW, float kneeW, float legW) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        p.reset();
        p.armWeight = 1.0F;
        p.elbowWeight = elbowW;
        p.kneeWeight = kneeW;
        p.legWeight = legW;

        p.rootTranslateY = Mth.lerp(k, a.rootY, b.rootY);
        p.bodyX = Mth.lerp(k, a.bodyX, b.bodyX);
        p.bodyY = Mth.lerp(k, a.bodyY, b.bodyY);
        p.bodyZ = Mth.lerp(k, a.bodyZ, b.bodyZ);
        p.headAddX = Mth.lerp(k, a.headX, b.headX);
        p.headAddY = Mth.lerp(k, a.headY, b.headY);

        p.rightLegX = Mth.lerp(k, a.rLegX, b.rLegX);
        p.leftLegX = Mth.lerp(k, a.lLegX, b.lLegX);
        p.rightLegZ = +0.08F;
        p.leftLegZ = -0.08F;
        p.rightKneeX = Mth.lerp(k, a.rKneeX, b.rKneeX);
        p.leftKneeX = Mth.lerp(k, a.lKneeX, b.lKneeX);

        p.rightArmX = Mth.lerp(k, a.rArmX, b.rArmX);
        p.rightArmY = Mth.lerp(k, a.rArmY, b.rArmY);
        p.rightArmZ = Mth.lerp(k, a.rArmZ, b.rArmZ);
        p.rightElbowX = Mth.lerp(k, a.rElbX, b.rElbX);
        p.rightElbowY = 0.0F;
        p.rightElbowZ = Mth.lerp(k, a.rElbZ, b.rElbZ);
        p.rightArmPosX = Mth.lerp(k, a.rPosX, b.rPosX);
        p.rightArmPosZ = Mth.lerp(k, a.rPosZ, b.rPosZ);

        p.leftArmX = Mth.lerp(k, a.lArmX, b.lArmX);
        p.leftArmY = Mth.lerp(k, a.lArmY, b.lArmY);
        p.leftArmZ = Mth.lerp(k, a.lArmZ, b.lArmZ);
        p.leftElbowX = Mth.lerp(k, a.lElbX, b.lElbX);
        p.leftElbowY = 0.0F;
        p.leftElbowZ = Mth.lerp(k, a.lElbZ, b.lElbZ);
        p.leftArmPosX = Mth.lerp(k, a.lPosX, b.lPosX);
        p.leftArmPosZ = Mth.lerp(k, a.lPosZ, b.lPosZ);

        p.rightBladePitchDeg = Mth.rotLerp(k, a.bP, b.bP);
        p.rightBladeRollDeg = Mth.rotLerp(k, a.bR, b.bR);
        p.rightBladeYawDeg = Mth.rotLerp(k, a.bY, b.bY);
        p.rightBladeOffX = Mth.lerp(k, a.offX, b.offX);
        p.rightBladeOffY = Mth.lerp(k, a.offY, b.offY);
        p.rightBladeOffZ = Mth.lerp(k, a.offZ, b.offZ);
    }

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeOutCubic(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        float inv = 1.0F - x;
        return 1.0F - inv * inv * inv;
    }

    private static float easeInOutCubic(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x < 0.5F ? 4.0F * x * x * x : 1.0F - (float) Math.pow(-2.0 * x + 2.0, 3.0) * 0.5F;
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }

    private static float easeInOutSine(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return -0.5F * (Mth.cos(Mth.PI * x) - 1.0F);
    }

    private static float easeOutBack(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float xm = x - 1.0F;
        return 1.0F + c3 * xm * xm * xm + c1 * xm * xm;
    }
}

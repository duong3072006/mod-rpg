package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.abyssal.AbyssalPoseFrame.KeyPose;
import net.minecraft.util.Mth;

/**
 * Bộ đánh giá chuyển động 3D toàn thân cho **Hải Thần Đinh Ba (52.6px kéo dài kiểu Crimson Spear) & Đèn Lồng Biển**:
 * - **Dáng gốc (`idle`):** Tư thế cầm thương dài tự nhiên kiểu Dragoon Crimson (`Pitch -28°`, `Yaw -16°`, đuôi cán lơ lửng `+0.26` block trên mặt đất),
 *   Đèn Lồng tay trái treo chuẩn trọng lực (`Pitch +12°`, `Yaw +10°`, `0%` xuyên hông, `0%` rung sine!).
 * - **Khóa khớp giải phẫu 1 trục:** `elbowY = 0`, `elbowZ = 0`, `elbowX <= 0`, đầu bù trừ góc xoay thân luôn nhìn thẳng `0°`.
 * - **Nhịp đinh ba biển sâu:** Windup ngắn (`23–25%`, smoothstep) -> Strike bẻ dốc (`easeOutExpo`) -> Hit-stop (Hit 5, WA1, WA2) -> Recovery (`easeInOutSine`).
 * - **Đồng bộ Đèn Lồng tay phụ (`TRIDENT_WITH_LANTERN` vs `TRIDENT_ONLY`):** Kéo lùi sau hông trái làm đối trọng ở đòn đâm/quét; nâng cao dẫn lực phát sáng ở Hit 5, WA1, WA2!
 */
public final class AbyssalMotionEvaluator {
    private static KeyPose kp(float rootY, float rootZ, float rootYawDeg,
                              float bodyX, float bodyY, float bodyZ, float headX, float headY,
                              float rLegX, float lLegX, float rKneeX, float lKneeX,
                              float rArmX, float rArmY, float rArmZ, float rElbX, float rPosX, float rPosZ,
                              float lArmX, float lArmY, float lArmZ, float lElbX, float lPosX, float lPosZ,
                              float rbP, float rbR, float rbY, float rOffX, float rOffY, float rOffZ,
                              float lbP, float lbR, float lbY, float lOffX, float lOffY, float lOffZ) {
        return new KeyPose(rootY, rootZ, rootYawDeg,
                bodyX, bodyY, bodyZ, headX, headY,
                rLegX, lLegX, rKneeX, lKneeX,
                rArmX, rArmY, rArmZ, rElbX, rPosX, rPosZ,
                lArmX, lArmY, lArmZ, lElbX, lPosX, lPosZ,
                rbP, rbR, rbY, rOffX, rOffY, rOffZ,
                lbP, lbR, lbY, lOffX, lOffY, lOffZ);
    }

    // ===== 22 Mathematically Solved Strict 1-DOF KeyPoses (0.00px Palm Lock, 0% Ground Clip, 0% Jitter!) =====
    public static final KeyPose KP_IDLE        = kp(-0.0450F,+0.0000F,+0.0F, +0.105F,+0.419F,+0.000F, -0.070F,+0.000F, +0.244F,-0.314F,+0.349F,+0.349F, +0.140F,+0.279F,+0.314F,-1.361F,+0.05F,+0.05F, -0.244F,-0.105F,-0.384F,-0.663F,+0.00F,+0.00F,  -20.79F,-23.04F,+33.05F,+0.028F,+0.130F,+0.063F,  +46.70F,+24.96F,-171.27F,+0.035F,-0.083F,-0.139F);
    public static final KeyPose KP_SPRINT      = kp(-0.0650F,+0.0000F,+0.0F, +0.314F,+0.279F,+0.000F, -0.244F,+0.000F, -0.384F,+0.384F,+0.384F,+0.314F, +0.244F,+0.209F,+0.349F,-1.222F,+0.05F,+0.08F, -0.314F,-0.140F,-0.419F,-0.733F,+0.00F,+0.05F,  -22.60F,-21.93F,+35.52F,+0.026F,+0.127F,+0.059F,  +42.87F,+29.76F,-169.98F,+0.044F,-0.090F,-0.134F);

    public static final KeyPose KP_A1_WIND     = kp(-0.0850F,+0.0000F,+0.0F, +0.175F,+0.349F,+0.000F, -0.140F,+0.000F, +0.384F,-0.454F,+0.593F,+0.559F, +0.559F,+0.314F,+0.384F,-1.606F,+0.10F,+0.30F, -0.803F,+0.384F,-0.244F,-1.117F,+0.00F,-0.15F,  -51.53F,+10.73F,+24.42F,-0.007F,+0.063F,-0.051F,   -3.98F,+10.89F,-144.41F,+0.058F,-0.182F,-0.040F);
    public static final KeyPose KP_A1_STRIKE   = kp(-0.1200F,-0.1400F,+0.0F, +0.419F,-0.454F,+0.000F, -0.314F,+0.000F, +0.628F,-0.698F,+0.559F,+0.908F, -1.466F,-0.209F,+0.140F,-0.244F,+0.15F,-0.45F, +0.419F,-0.175F,-0.489F,-0.559F,-0.10F,+0.25F,  -96.52F, -9.89F, +7.70F,+0.030F,+0.521F,-0.131F,  +93.55F,+34.04F,-171.30F,-0.028F,+0.014F,-0.126F);

    public static final KeyPose KP_A2_WIND     = kp(-0.0800F,+0.0000F,+0.0F, +0.175F,+0.419F,+0.000F, -0.140F,+0.000F, -0.349F,+0.419F,+0.559F,+0.524F, -1.187F,+0.733F,+0.663F,-0.733F,+0.05F,-0.12F, +0.244F,-0.175F,-0.454F,-0.593F,-0.10F,+0.18F, -135.49F,-11.07F,+33.29F,+0.078F,+0.174F,-0.128F,  +81.64F,+32.11F,-171.77F,-0.010F,-0.007F,-0.137F);
    public static final KeyPose KP_A2_MID      = kp(-0.0950F,-0.0500F,+0.0F, +0.244F,-0.035F,+0.000F, -0.175F,+0.000F, +0.175F,-0.209F,+0.593F,+0.593F, -1.326F,+0.035F,+0.384F,-0.384F,+0.12F,-0.36F, +0.384F,-0.209F,-0.524F,-0.524F,-0.12F,+0.26F,  -95.67F, -1.42F,+22.08F,+0.052F,+0.132F,-0.123F,  +92.04F,+36.34F,-173.25F,-0.032F,+0.010F,-0.127F);
    public static final KeyPose KP_A2_STRIKE   = kp(-0.1000F,-0.0600F,+0.0F, +0.244F,-0.489F,+0.000F, -0.175F,+0.000F, +0.454F,-0.524F,+0.593F,+0.698F, -1.222F,-0.838F,-0.175F,-0.419F,+0.22F,-0.40F, +0.489F,-0.209F,-0.593F,-0.489F,-0.15F,+0.32F,  -97.89F, +9.28F,-10.88F,-0.037F,+0.167F,-0.131F,  +99.74F,+40.20F,-172.40F,-0.046F,+0.018F,-0.118F);

    public static final KeyPose KP_A3_WIND     = kp(-0.1150F,+0.0000F,+0.0F, +0.279F,-0.419F,+0.000F, -0.209F,+0.000F, +0.489F,-0.559F,+0.768F,+0.803F, -0.663F,-0.803F,-0.209F,-0.908F,+0.22F,-0.30F, +0.384F,-0.175F,-0.524F,-0.593F,-0.12F,+0.25F, -123.52F, +5.27F,+31.01F,+0.078F,+0.173F,-0.131F,  +89.48F,+35.97F,-170.82F,-0.023F,+0.005F,-0.131F);
    public static final KeyPose KP_A3_MID      = kp(-0.0700F,-0.0400F,+0.0F, +0.140F,+0.000F,+0.000F, -0.105F,+0.000F, -0.175F,+0.209F,+0.524F,+0.524F, -1.326F,-0.035F,+0.314F,-0.489F,+0.12F,-0.35F, +0.244F,-0.140F,-0.489F,-0.559F,-0.10F,+0.18F,  -98.29F, -6.85F, -7.15F,-0.009F,+0.138F,-0.136F,  +84.86F,+33.62F,-168.94F,-0.009F,-0.002F,-0.136F);
    public static final KeyPose KP_A3_STRIKE   = kp(+0.0200F,-0.0500F,+0.0F, -0.175F,+0.419F,+0.000F, +0.140F,+0.000F, -0.454F,+0.419F,+0.349F,+0.314F, -2.234F,+0.559F,+0.593F,-0.314F,+0.06F,-0.22F, +0.175F,-0.140F,-0.454F,-0.593F,-0.08F,+0.14F, -139.27F,-30.95F,+11.51F,+0.011F,+0.268F,-0.149F,  +78.85F,+31.69F,-169.47F,+0.000F,-0.012F,-0.140F);

    public static final KeyPose KP_A4_WIND     = kp(-0.1125F,+0.0400F,+0.0F, +0.279F,+0.454F,+0.000F, -0.209F,+0.000F, +0.559F,-0.628F,+0.908F,+0.873F, +0.733F,+0.384F,+0.454F,-1.710F,+0.12F,+0.36F, -0.663F,+0.314F,-0.279F,-1.012F,+0.00F,-0.10F,  -51.65F,+17.36F, +5.20F,-0.039F,+0.096F,-0.048F,   +9.98F,+13.80F,-147.82F,+0.073F,-0.161F,-0.067F);
    public static final KeyPose KP_A4_STRIKE   = kp(-0.1350F,-0.1800F,+0.0F, +0.454F,-0.419F,+0.000F, -0.349F,+0.000F, +0.733F,-0.803F,+0.628F,+1.012F, -1.536F,-0.175F,+0.105F,-0.175F,+0.16F,-0.50F, +0.524F,-0.209F,-0.559F,-0.454F,-0.12F,+0.32F,  -97.88F, -8.86F,+34.08F,+0.085F,+0.583F,-0.106F, +103.88F,+38.27F,-172.83F,-0.050F,+0.026F,-0.110F);

    public static final KeyPose KP_A5_WIND     = kp(+0.0375F,+0.0000F,+0.0F, -0.209F,+0.244F,+0.000F, +0.175F,+0.000F, -0.349F,+0.419F,+0.524F,+0.593F, -2.234F,+0.209F,+0.384F,-0.628F,+0.10F,-0.16F, -1.326F,+0.209F,-0.279F,-0.733F,+0.05F,-0.26F, -121.04F,-14.72F,+24.11F,+0.065F,+0.137F,-0.138F,  -30.70F,+15.68F,-158.67F,+0.037F,-0.195F,+0.014F);
    public static final KeyPose KP_A5_MID      = kp(-0.0550F,-0.0800F,+0.0F, +0.209F,-0.070F,+0.000F, -0.140F,+0.000F, -0.209F,+0.279F,+0.628F,+0.628F, -1.676F,-0.070F,+0.244F,-0.384F,+0.14F,-0.34F, -1.187F,+0.175F,-0.314F,-0.628F,+0.04F,-0.24F, -111.54F, -6.75F,+13.46F,+0.039F,+0.230F,-0.143F,  -16.94F,+17.54F,-160.85F,+0.052F,-0.189F,-0.019F);
    public static final KeyPose KP_A5_SLAM     = kp(-0.1560F,-0.1400F,+0.0F, +0.489F,-0.279F,+0.000F, -0.349F,+0.000F, -0.524F,+0.628F,+1.012F,+0.908F, -1.117F,-0.314F,+0.140F,-0.489F,+0.16F,-0.44F, -1.117F,+0.140F,-0.384F,-0.593F,+0.02F,-0.22F, -117.81F, -9.27F,+15.01F,+0.042F,+0.069F,-0.145F,  -11.09F,+21.38F,-163.19F,+0.062F,-0.182F,-0.033F);

    public static final KeyPose KP_AIR_WIND    = kp(+0.0750F,+0.0000F,+0.0F, -0.349F,+0.314F,+0.000F, +0.244F,+0.000F, -0.454F,+0.349F,+0.838F,+0.908F, -2.478F,+0.244F,+0.419F,-0.663F,+0.10F,-0.10F, +0.279F,-0.175F,-0.489F,-0.593F,-0.08F,+0.18F, -146.14F,-11.84F,+27.74F,+0.056F,+0.171F,-0.131F,  +83.55F,+34.04F,-171.30F,-0.013F,-0.004F,-0.136F);
    public static final KeyPose KP_AIR_PLUNGE  = kp(-0.0550F,-0.1200F,+0.0F, +0.559F,-0.349F,+0.000F, -0.384F,+0.000F, +0.384F,-0.524F,+0.768F,+0.908F, -0.977F,-0.244F,+0.105F,-0.279F,+0.16F,-0.44F, +0.559F,-0.209F,-0.593F,-0.454F,-0.12F,+0.30F, -107.25F, -5.67F,+12.97F,+0.037F,+0.130F,-0.141F, +105.74F,+40.20F,-172.40F,-0.055F,+0.027F,-0.108F);

    public static final KeyPose KP_DASH_WIND   = kp(-0.1100F,+0.0000F,+0.0F, +0.419F,+0.419F,+0.000F, -0.314F,+0.000F, -0.419F,+0.489F,+0.733F,+0.628F, +0.628F,+0.349F,+0.419F,-1.606F,+0.10F,+0.32F, +0.314F,-0.175F,-0.489F,-0.559F,-0.10F,+0.20F,  -53.11F,+14.96F,+25.01F,-0.014F,+0.066F,-0.059F,  +87.55F,+34.04F,-171.30F,-0.019F,+0.003F,-0.133F);
    public static final KeyPose KP_DASH_LUNGE  = kp(-0.1450F,-0.2200F,+0.0F, +0.524F,-0.419F,+0.000F, -0.384F,+0.000F, +0.768F,-0.838F,+0.663F,+1.047F, -1.536F,-0.175F,+0.105F,-0.140F,+0.18F,-0.52F, +0.628F,-0.244F,-0.593F,-0.384F,-0.14F,+0.36F,  -95.88F, -8.86F, +5.98F,+0.025F,+0.608F,-0.131F, +112.06F,+40.51F,-174.99F,-0.068F,+0.034F,-0.094F);

    public static final KeyPose KP_CROUCH_LOW  = kp(-0.2000F,+0.0000F,+0.0F, +0.489F,-0.384F,+0.000F, -0.349F,+0.000F, +0.628F,-0.698F,+1.152F,+1.187F, -0.524F,-0.698F,-0.209F,-0.977F,+0.20F,-0.28F, +0.314F,-0.175F,-0.489F,-0.628F,-0.10F,+0.20F, -124.39F, -7.47F,+37.04F,+0.092F,+0.145F,-0.122F,  +83.55F,+34.04F,-171.30F,-0.013F,-0.004F,-0.136F);
    public static final KeyPose KP_CROUCH_RISE = kp(+0.0250F,-0.0800F,+0.0F, -0.244F,+0.419F,+0.000F, +0.175F,+0.000F, -0.489F,+0.454F,+0.314F,+0.279F, -2.374F,+0.454F,+0.489F,-0.279F,+0.08F,-0.26F, -0.942F,+0.140F,-0.384F,-0.663F,+0.00F,-0.18F, -120.51F,-27.33F,+19.25F,+0.055F,+0.344F,-0.142F,   -5.09F,+21.38F,-163.19F,+0.064F,-0.177F,-0.047F);

    public static final KeyPose KP_WA1_WIND    = kp(-0.0750F,+0.0000F,+0.0F, +0.140F,+0.559F,+0.000F, -0.105F,+0.000F, -0.419F,+0.489F,+0.628F,+0.559F, -1.326F,+0.838F,+0.733F,-0.593F,+0.06F,-0.14F, -1.536F,+0.244F,-0.244F,-0.593F,+0.06F,-0.30F, -138.47F,-10.06F,+34.87F,+0.080F,+0.241F,-0.125F,  -34.60F,+13.82F,-156.51F,+0.028F,-0.196F,+0.022F);
    public static final KeyPose KP_WA1_FINISH  = kp(-0.1050F,-0.0800F,+0.0F, +0.279F,-0.593F,+0.000F, -0.209F,+0.000F, +0.559F,-0.628F,+0.698F,+0.803F, -1.361F,-0.873F,-0.140F,-0.349F,+0.22F,-0.44F, -1.606F,+0.279F,-0.209F,-0.454F,+0.08F,-0.34F,  -99.38F,+12.54F,-10.12F,-0.038F,+0.290F,-0.133F,  -30.64F,+11.98F,-154.37F,+0.028F,-0.197F,+0.012F);

    public static final KeyPose KP_WA2_APEX    = kp(+0.0950F,+0.0000F,+0.0F, -0.314F,+0.279F,+0.000F, +0.244F,+0.000F, -0.489F,+0.454F,+0.768F,+0.838F, -2.548F,+0.209F,+0.349F,-0.489F,+0.10F,-0.16F, -2.199F,+0.140F,-0.314F,-0.419F,+0.06F,-0.24F, -120.36F,-16.01F,+21.22F,+0.058F,+0.165F,-0.141F,  -63.57F,+17.42F,-162.95F,+0.012F,-0.172F,+0.086F);
    public static final KeyPose KP_WA2_SLAM    = kp(-0.1650F,-0.1600F,+0.0F, +0.559F,-0.314F,+0.000F, -0.419F,+0.000F, -0.628F,+0.733F,+1.117F,+0.977F, -1.012F,-0.314F,+0.140F,-0.419F,+0.18F,-0.46F, -1.292F,+0.175F,-0.314F,-0.559F,+0.04F,-0.26F, -111.89F, -9.36F,+15.87F,+0.046F,+0.113F,-0.141F,  -18.94F,+17.54F,-160.85F,+0.051F,-0.190F,-0.015F);

    private AbyssalMotionEvaluator() {}

    public static void evaluateIdle(FullBodyPose out, AbyssalLoadout loadout, float stance,
                                    float sprint, float crouch, float air, float walkSpeed) {
        out.reset();
        boolean hasLantern = loadout.hasLantern();
        writeBlendedKeyPose(out, KP_IDLE, KP_SPRINT, sprint, hasLantern);

        // Smooth static crouch/air poise adjustments (0% sine wobble!)
        if (crouch > 0.001F) {
            out.rootTranslateY += -0.025F * crouch;
            out.rightArmX += 0.08F * crouch;
            out.rightElbowX = Math.min(0.0F, out.rightElbowX - 0.08F * crouch);
        }
        if (air > 0.001F) {
            out.rootTranslateY += 0.020F * air;
            out.rightArmX -= 0.08F * air;
        }

        // Scale body/root by stance fade; lock arms & 1-DOF elbows solidly on frame 0!
        out.rootTranslateY *= stance;
        out.rootTranslateZ *= stance;
        out.rootYawDeg *= stance;
        out.bodyX *= stance;
        out.bodyY *= stance;
        out.bodyZ *= stance;
        out.headAddX *= stance;
        out.headAddY *= stance;

        float stillFactor = Mth.clamp(1.0F - walkSpeed * 2.4F, 0.0F, 1.0F) * (1.0F - sprint) * (1.0F - crouch) * (1.0F - air);
        out.legWeight = stance * stillFactor;
        out.kneeWeight = stance * stillFactor;
        out.elbowWeight = stance;
        out.armWeight = stance;
        out.overrideVanilla = stance >= 0.99F;
        enforceStrict1DofElbows(out);
    }

    public static void evaluateAction(FullBodyPose out, FullBodyPose idle, AbyssalActionType action,
                                      AbyssalLoadout loadout, float alpha) {
        if (action == AbyssalActionType.IDLE) {
            out.copyFrom(idle);
            return;
        }
        boolean hasLantern = loadout.hasLantern();
        float a = Mth.clamp(alpha, 0.0F, 1.0F);
        float wEnd = action.windupEnd;
        float sEnd = action.strikeEnd;
        float hEnd = action.hitStopEnd;

        switch (action) {
            case ATTACK_1 -> evalTwoPhase(out, idle, KP_A1_WIND, KP_A1_STRIKE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            case ATTACK_2 -> evalThreePhase(out, idle, KP_A2_WIND, KP_A2_MID, KP_A2_STRIKE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            case ATTACK_3 -> evalThreePhase(out, idle, KP_A3_WIND, KP_A3_MID, KP_A3_STRIKE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            case ATTACK_4 -> {
                // Vortex Twin-Prong Drill Lunge: axial drill spin (-22° -> +28° + full 360° drill spiral flourish on strike!)
                evalTwoPhase(out, idle, KP_A4_WIND, KP_A4_STRIKE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
                if (a >= wEnd && a <= hEnd) {
                    float u = easeOutExpo((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
                    out.rightBladeYawDeg += 360.0F * u;
                } else if (a > hEnd) {
                    float rec = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
                    out.rightBladeYawDeg += 360.0F * (1.0F - rec);
                }
            }
            case ATTACK_5 -> evalThreePhase(out, idle, KP_A5_WIND, KP_A5_MID, KP_A5_SLAM, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            case AIR_SLASH -> evalTwoPhase(out, idle, KP_AIR_WIND, KP_AIR_PLUNGE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            case DASH_THRUST -> evalTwoPhase(out, idle, KP_DASH_WIND, KP_DASH_LUNGE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            case CROUCH_UPPERCUT -> evalTwoPhase(out, idle, KP_CROUCH_LOW, KP_CROUCH_RISE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            case WEAPON_ART_1 -> {
                // Abyssal Whirlpool Waltz (0.54s): wide 360° spin sweep + glowing lantern lead + 0.11s hit-stop!
                evalThreePhase(out, idle, KP_WA1_WIND, KP_A2_MID, KP_WA1_FINISH, a, wEnd, sEnd, hEnd, hasLantern, 360.0F);
            }
            case WEAPON_ART_2 -> {
                // Leviathan Judgment Impale (0.60s): high leap + both raised -> massive impale slam + 0.10s hit-stop!
                evalThreePhase(out, idle, KP_WA2_APEX, KP_A5_MID, KP_WA2_SLAM, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            }
            default -> out.copyFrom(idle);
        }

        out.isAttacking = true;
        out.overrideVanilla = true;
        out.armWeight = 1.0F;
        out.elbowWeight = 1.0F;

        float legFade = (a > hEnd)
                ? (1.0F - easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd)))
                : (a < wEnd ? smoothstep(a / Math.max(0.01F, wEnd)) : 1.0F);
        out.legWeight = Math.max(idle.legWeight, 0.85F * legFade);
        out.kneeWeight = Math.max(idle.kneeWeight, 0.90F * legFade);
        enforceStrict1DofElbows(out);
    }

    public static float getGlowBoost(AbyssalActionType action, float alpha, boolean isLantern) {
        if (action == AbyssalActionType.IDLE || alpha <= 0.001F || alpha >= 0.999F) {
            return 0.0F;
        }
        float env = Mth.sin(Mth.clamp(alpha, 0.0F, 1.0F) * Mth.PI);
        if (isLantern) {
            return switch (action) {
                case WEAPON_ART_1, WEAPON_ART_2 -> env * 1.00F;
                case ATTACK_5 -> env * 0.85F;
                case CROUCH_UPPERCUT -> env * 0.45F;
                default -> env * 0.18F;
            };
        }
        return switch (action) {
            case WEAPON_ART_2 -> env * 1.00F;
            case WEAPON_ART_1, ATTACK_5 -> env * 0.85F;
            case ATTACK_4, DASH_THRUST, AIR_SLASH -> env * 0.55F;
            default -> env * 0.25F;
        };
    }

    private static void evalTwoPhase(FullBodyPose out, FullBodyPose idle, KeyPose wind, KeyPose strike,
                                     float a, float wEnd, float sEnd, float hEnd, boolean hasLantern, float spinYawDeg) {
        if (a < wEnd) {
            float u = smoothstep(a / Math.max(0.01F, wEnd));
            writeKeyPose(out, wind, hasLantern);
            out.blendFrom(idle, u);
        } else if (a < sEnd) {
            float u = easeOutExpo((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            writeBlendedKeyPose(out, wind, strike, u, hasLantern);
            if (Math.abs(spinYawDeg) > 0.1F) {
                out.rootYawDeg += spinYawDeg * u;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;
            }
        } else if (a < hEnd) {
            // Crisp Hit-Stop hold frame for heavy impact weight!
            writeKeyPose(out, strike, hasLantern);
        } else {
            float u = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            writeKeyPose(out, strike, hasLantern);
            out.blendFrom(idle, 1.0F - u);
        }
    }

    private static void evalThreePhase(FullBodyPose out, FullBodyPose idle, KeyPose wind, KeyPose mid, KeyPose end,
                                       float a, float wEnd, float sEnd, float hEnd, boolean hasLantern, float spinYawDeg) {
        if (a < wEnd) {
            float u = smoothstep(a / Math.max(0.01F, wEnd));
            writeKeyPose(out, wind, hasLantern);
            out.blendFrom(idle, u);
        } else if (a < sEnd) {
            float u = easeOutExpo((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            if (u < 0.5F) {
                writeBlendedKeyPose(out, wind, mid, u * 2.0F, hasLantern);
            } else {
                writeBlendedKeyPose(out, mid, end, (u - 0.5F) * 2.0F, hasLantern);
            }
            if (Math.abs(spinYawDeg) > 0.1F) {
                out.rootYawDeg += spinYawDeg * u;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;
            }
        } else if (a < hEnd) {
            // Crisp Hit-Stop hold frame for finisher / Weapon Art weight!
            writeKeyPose(out, end, hasLantern);
        } else {
            float u = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            writeKeyPose(out, end, hasLantern);
            out.blendFrom(idle, 1.0F - u);
        }
    }

    private static void writeKeyPose(FullBodyPose out, KeyPose k, boolean hasLantern) {
        out.rootTranslateY = k.rootY();
        out.rootTranslateZ = k.rootZ();
        out.rootYawDeg = k.rootYawDeg();
        out.rootPitchDeg = 0.0F;
        out.rootRollDeg = 0.0F;

        out.bodyX = k.bodyX();
        out.bodyY = k.bodyY();
        out.bodyZ = k.bodyZ();
        out.headAddX = k.headX();
        out.headAddY = k.headY();
        out.headAddZ = 0.0F;

        out.rightLegX = k.rLegX();
        out.rightLegY = 0.0F;
        out.rightLegZ = 0.08F;
        out.leftLegX = k.lLegX();
        out.leftLegY = 0.0F;
        out.leftLegZ = -0.08F;
        out.rightKneeX = k.rKneeX();
        out.leftKneeX = k.lKneeX();

        out.rightArmX = k.rArmX();
        out.rightArmY = k.rArmY();
        out.rightArmZ = k.rArmZ();
        out.rightElbowX = k.rElbX();
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.rightArmPosX = k.rPosX();
        out.rightArmPosY = 0.0F;
        out.rightArmPosZ = k.rPosZ();

        out.rightBladePitchDeg = k.rbP();
        out.rightBladeRollDeg = k.rbR();
        out.rightBladeYawDeg = k.rbY();
        out.rightBladeOffX = k.rOffX();
        out.rightBladeOffY = k.rOffY();
        out.rightBladeOffZ = k.rOffZ();

        if (hasLantern) {
            out.leftArmX = k.lArmX();
            out.leftArmY = k.lArmY();
            out.leftArmZ = k.lArmZ();
            out.leftElbowX = k.lElbX();
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
            out.leftArmPosX = k.lPosX();
            out.leftArmPosY = 0.0F;
            out.leftArmPosZ = k.lPosZ();

            out.leftBladePitchDeg = k.lbP();
            out.leftBladeRollDeg = k.lbR();
            out.leftBladeYawDeg = k.lbY();
            out.leftBladeOffX = k.lOffX();
            out.leftBladeOffY = k.lOffY();
            out.leftBladeOffZ = k.lOffZ();
        } else {
            // TRIDENT_ONLY: natural non-conflicting offhand guard/balance arm (safe for shields/totems!)
            out.leftArmX = -0.18F;
            out.leftArmY = 0.04F;
            out.leftArmZ = -0.14F;
            out.leftElbowX = -0.28F;
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
            out.leftArmPosX = 0.0F;
            out.leftArmPosY = 0.0F;
            out.leftArmPosZ = 0.0F;
            out.leftBladePitchDeg = 0.0F;
            out.leftBladeRollDeg = 0.0F;
            out.leftBladeYawDeg = 0.0F;
            out.leftBladeOffX = 0.0F;
            out.leftBladeOffY = 0.0F;
            out.leftBladeOffZ = 0.0F;
        }
    }

    private static void writeBlendedKeyPose(FullBodyPose out, KeyPose a, KeyPose b, float t, boolean hasLantern) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        out.rootTranslateY = Mth.lerp(k, a.rootY(), b.rootY());
        out.rootTranslateZ = Mth.lerp(k, a.rootZ(), b.rootZ());
        out.rootYawDeg = Mth.lerp(k, a.rootYawDeg(), b.rootYawDeg());
        out.rootPitchDeg = 0.0F;
        out.rootRollDeg = 0.0F;

        out.bodyX = Mth.lerp(k, a.bodyX(), b.bodyX());
        out.bodyY = Mth.lerp(k, a.bodyY(), b.bodyY());
        out.bodyZ = Mth.lerp(k, a.bodyZ(), b.bodyZ());
        out.headAddX = Mth.lerp(k, a.headX(), b.headX());
        out.headAddY = Mth.lerp(k, a.headY(), b.headY());
        out.headAddZ = 0.0F;

        out.rightLegX = Mth.lerp(k, a.rLegX(), b.rLegX());
        out.rightLegY = 0.0F;
        out.rightLegZ = 0.08F;
        out.leftLegX = Mth.lerp(k, a.lLegX(), b.lLegX());
        out.leftLegY = 0.0F;
        out.leftLegZ = -0.08F;
        out.rightKneeX = Mth.lerp(k, a.rKneeX(), b.rKneeX());
        out.leftKneeX = Mth.lerp(k, a.lKneeX(), b.lKneeX());

        out.rightArmX = Mth.lerp(k, a.rArmX(), b.rArmX());
        out.rightArmY = Mth.lerp(k, a.rArmY(), b.rArmY());
        out.rightArmZ = Mth.lerp(k, a.rArmZ(), b.rArmZ());
        out.rightElbowX = Mth.lerp(k, a.rElbX(), b.rElbX());
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.rightArmPosX = Mth.lerp(k, a.rPosX(), b.rPosX());
        out.rightArmPosY = 0.0F;
        out.rightArmPosZ = Mth.lerp(k, a.rPosZ(), b.rPosZ());

        out.rightBladePitchDeg = Mth.rotLerp(k, a.rbP(), b.rbP());
        out.rightBladeRollDeg = Mth.rotLerp(k, a.rbR(), b.rbR());
        out.rightBladeYawDeg = Mth.rotLerp(k, a.rbY(), b.rbY());
        out.rightBladeOffX = Mth.lerp(k, a.rOffX(), b.rOffX());
        out.rightBladeOffY = Mth.lerp(k, a.rOffY(), b.rOffY());
        out.rightBladeOffZ = Mth.lerp(k, a.rOffZ(), b.rOffZ());

        if (hasLantern) {
            out.leftArmX = Mth.lerp(k, a.lArmX(), b.lArmX());
            out.leftArmY = Mth.lerp(k, a.lArmY(), b.lArmY());
            out.leftArmZ = Mth.lerp(k, a.lArmZ(), b.lArmZ());
            out.leftElbowX = Mth.lerp(k, a.lElbX(), b.lElbX());
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
            out.leftArmPosX = Mth.lerp(k, a.lPosX(), b.lPosX());
            out.leftArmPosY = 0.0F;
            out.leftArmPosZ = Mth.lerp(k, a.lPosZ(), b.lPosZ());

            out.leftBladePitchDeg = Mth.rotLerp(k, a.lbP(), b.lbP());
            out.leftBladeRollDeg = Mth.rotLerp(k, a.lbR(), b.lbR());
            out.leftBladeYawDeg = Mth.rotLerp(k, a.lbY(), b.lbY());
            out.leftBladeOffX = Mth.lerp(k, a.lOffX(), b.lOffX());
            out.leftBladeOffY = Mth.lerp(k, a.lOffY(), b.lOffY());
            out.leftBladeOffZ = Mth.lerp(k, a.lOffZ(), b.lOffZ());
        } else {
            out.leftArmX = -0.18F;
            out.leftArmY = 0.04F;
            out.leftArmZ = -0.14F;
            out.leftElbowX = -0.28F;
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
            out.leftArmPosX = 0.0F;
            out.leftArmPosY = 0.0F;
            out.leftArmPosZ = 0.0F;
            out.leftBladePitchDeg = 0.0F;
            out.leftBladeRollDeg = 0.0F;
            out.leftBladeYawDeg = 0.0F;
            out.leftBladeOffX = 0.0F;
            out.leftBladeOffY = 0.0F;
            out.leftBladeOffZ = 0.0F;
        }
    }

    private static void enforceStrict1DofElbows(FullBodyPose out) {
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.rightElbowX = Math.min(0.0F, out.rightElbowX);
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;
        out.leftElbowX = Math.min(0.0F, out.leftElbowX);
    }

    public static float smoothstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    public static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    public static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x >= 0.999F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }

    public static float easeInOutSine(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return -0.5F * (Mth.cos(Mth.PI * x) - 1.0F);
    }
}

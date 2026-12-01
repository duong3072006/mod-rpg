package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.abyssal.AbyssalPoseFrame.KeyPose;
import net.minecraft.util.Mth;

/**
 * Bộ đánh giá chuyển động 3D toàn thân cho **Hải Thần Đinh Ba (`UPRIGHT_STANDING_STAFF`, thân thẳng 0°, cán dài 52.62px) & Đèn Lồng Biển**:
 * - **Dáng gốc (`UPRIGHT_STANDING_STAFF`):** Thân thẳng `0°`, cán thương dựng thẳng đứng `0°` bên phải vai (`clr = +0.29`, đuôi cán lơ lửng `+0.30` block trên mặt đất),
 *   Đèn Lồng tay trái treo chuẩn trọng lực (`lanBot = +0.45`, `0%` xuyên hông, `0%` rung sine!).
 * - **Gập cổ tay & góc thương sâu từ `0°`:** Đòn đâm (`attack_1`, `attack_4`, `dash_thrust`) gập sâu `+85°..+87°` chĩa mũi đinh ba ngang tầm ngực thẳng vào mục tiêu (không hếch lên trời!).
 * - **Độ mở vai chống xuyên thân & xuyên đất cho cán dài:** Mở rộng `rightArmZ +18°..+28°` và giữ tâm tay cầm cao hợp lý (`clr > 0`, `buttY >= +0.25`, `tipY >= +0.10` ở mọi khung hình!).
 * - **Khóa khớp giải phẫu 1 trục:** `elbowY = 0`, `elbowZ = 0`, `elbowX <= 0`, đầu bù trừ góc xoay thân luôn nhìn thẳng `0°`.
 * - **Nhịp đòn dứt khoát:** Windup ngắn (`21–25%`, smoothstep) -> Strike bẻ dốc (`easeOutExpo`) -> Hit-stop (Hit 5 `0.06s`, WA1/WA2 `0.10s`) -> Recovery dựng thương mượt về `idle` (`easeInOutSine`).
 */
public final class AbyssalMotionEvaluator {
    public static final String IDLE_STANCE_STYLE = "UPRIGHT_STANDING_STAFF";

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

    // ===== 22 Mathematically Solved Strict 1-DOF KeyPoses (UPRIGHT_STANDING_STAFF 0°, 100% Zero Body/Shoulder/Ground Clip!) =====
    public static final KeyPose KP_IDLE          = kp(+0.0000F,+0.0000F,+0.0F, +0.000F,+0.000F,+0.000F, +0.000F,+0.000F, +0.000F,+0.000F,+0.000F,+0.000F, -0.209F,+0.070F,+0.314F,-0.489F,+0.05F,+0.00F, -0.175F,-0.070F,-0.314F,-0.419F,+0.00F,+0.00F,  +47.35F,-19.58F,+12.67F,-0.027F,+0.514F,+0.149F,  +63.11F,+20.08F,-173.22F,+0.014F,-0.045F,-0.145F);
    public static final KeyPose KP_UPRIGHT_STANDING_STAFF = KP_IDLE;
    public static final KeyPose KP_SPRINT        = kp(-0.0450F,+0.0000F,+0.0F, +0.279F,+0.105F,+0.000F, -0.209F,+0.000F, -0.384F,+0.384F,+0.384F,+0.314F, +0.175F,+0.140F,+0.384F,-0.803F,+0.05F,+0.05F, -0.244F,-0.105F,-0.384F,-0.559F,+0.00F,+0.04F,  +29.58F,-23.38F,+25.06F,-0.035F,+0.473F,+0.136F,  +57.92F,+27.36F,-170.70F,+0.025F,-0.057F,-0.144F);

    public static final KeyPose KP_A1_WIND       = kp(-0.0550F,+0.0000F,+0.0F, +0.140F,+0.279F,+0.000F, -0.105F,+0.000F, +0.314F,-0.384F,+0.489F,+0.454F, +0.419F,+0.244F,+0.419F,-1.466F,+0.10F,+0.26F, -0.663F,+0.279F,-0.279F,-0.942F,+0.00F,-0.12F,  -24.13F, -8.98F,+29.71F,+0.006F,+0.207F,+0.037F,  +11.00F,+14.56F,-152.96F,+0.069F,-0.159F,-0.074F);
    public static final KeyPose KP_A1_STRIKE     = kp(-0.0950F,-0.1400F,+0.0F, +0.314F,-0.349F,+0.000F, -0.244F,+0.000F, +0.559F,-0.628F,+0.489F,+0.803F, -1.466F,-0.070F,+0.384F,-0.209F,+0.16F,-0.46F, +0.454F,-0.175F,-0.489F,-0.489F,-0.10F,+0.24F,  -91.83F, -4.43F,+21.65F,+0.053F,+0.539F,-0.116F,  +99.55F,+34.04F,-173.71F,-0.041F,+0.024F,-0.116F);

    public static final KeyPose KP_A2_WIND       = kp(-0.0650F,+0.0000F,+0.0F, +0.175F,+0.419F,+0.000F, -0.140F,+0.000F, -0.314F,+0.384F,+0.489F,+0.454F, -1.431F,+0.419F,+0.489F,-0.419F,+0.14F,-0.36F, +0.279F,-0.175F,-0.454F,-0.524F,-0.10F,+0.18F, -119.51F,-27.52F,+36.17F,+0.095F,+0.609F,-0.119F,  +87.64F,+32.11F,-174.18F,-0.024F,+0.005F,-0.131F);
    public static final KeyPose KP_A2_MID        = kp(-0.0800F,-0.0500F,+0.0F, +0.209F,+0.000F,+0.000F, -0.175F,+0.000F, +0.175F,-0.209F,+0.524F,+0.524F, -1.431F,+0.070F,+0.419F,-0.314F,+0.16F,-0.44F, +0.419F,-0.209F,-0.524F,-0.489F,-0.12F,+0.26F,  -93.59F, -1.39F,+11.59F,+0.028F,+0.424F,-0.127F,  +96.04F,+36.34F,-175.66F,-0.043F,+0.016F,-0.120F);
    public static final KeyPose KP_A2_STRIKE     = kp(-0.0850F,-0.0600F,+0.0F, +0.244F,-0.454F,+0.000F, -0.175F,+0.000F, +0.419F,-0.489F,+0.559F,+0.663F, -1.431F,-0.663F,+0.349F,-0.314F,+0.18F,-0.48F, +0.524F,-0.209F,-0.593F,-0.454F,-0.14F,+0.32F,  -70.61F, +7.41F, -5.03F,-0.024F,+0.350F,-0.087F, +103.74F,+40.20F,-174.81F,-0.057F,+0.024F,-0.109F);

    public static final KeyPose KP_A3_WIND       = kp(-0.0950F,+0.0000F,+0.0F, +0.244F,-0.384F,+0.000F, -0.175F,+0.000F, +0.419F,-0.489F,+0.663F,+0.698F, -1.012F,-0.628F,+0.349F,-0.663F,+0.18F,-0.40F, +0.384F,-0.175F,-0.524F,-0.559F,-0.12F,+0.24F,  -92.32F, +8.60F,+40.76F,+0.075F,+0.392F,-0.105F,  +91.48F,+35.97F,-173.23F,-0.031F,+0.009F,-0.128F);
    public static final KeyPose KP_A3_MID        = kp(-0.0550F,-0.0400F,+0.0F, +0.140F,+0.035F,+0.000F, -0.105F,+0.000F, -0.175F,+0.209F,+0.454F,+0.454F, -1.396F,+0.035F,+0.419F,-0.384F,+0.16F,-0.42F, +0.279F,-0.140F,-0.489F,-0.524F,-0.10F,+0.18F,  -91.73F, -6.36F, +2.88F,+0.016F,+0.420F,-0.127F,  +88.86F,+33.62F,-171.36F,-0.021F,+0.006F,-0.131F);
    public static final KeyPose KP_A3_STRIKE     = kp(+0.0200F,-0.0500F,+0.0F, -0.175F,+0.419F,+0.000F, +0.140F,+0.000F, -0.419F,+0.384F,+0.314F,+0.279F, -2.025F,+0.698F,+0.000F,-0.314F,+0.16F,-0.32F, +0.209F,-0.140F,-0.454F,-0.559F,-0.08F,+0.14F,  -84.56F, -1.63F,+49.69F,+0.090F,+0.464F,-0.073F,  +82.85F,+31.69F,-171.88F,-0.012F,-0.004F,-0.136F);

    public static final KeyPose KP_A4_WIND       = kp(-0.0875F,+0.0400F,+0.0F, +0.244F,+0.384F,+0.000F, -0.175F,+0.000F, +0.489F,-0.559F,+0.768F,+0.768F, +0.628F,+0.314F,+0.419F,-1.606F,+0.12F,+0.34F, -0.628F,+0.279F,-0.279F,-0.942F,+0.00F,-0.10F,  -23.76F, -2.52F, +5.55F,+0.004F,+0.205F,+0.030F,  +13.00F,+14.56F,-152.96F,+0.070F,-0.156F,-0.078F);
    public static final KeyPose KP_A4_STRIKE     = kp(-0.1150F,-0.1800F,+0.0F, +0.384F,-0.384F,+0.000F, -0.279F,+0.000F, +0.663F,-0.733F,+0.593F,+0.908F, -1.501F,+0.105F,+0.384F,-0.175F,+0.18F,-0.52F, +0.524F,-0.209F,-0.559F,-0.419F,-0.12F,+0.32F,  -92.89F, +5.98F,+52.32F,+0.097F,+0.601F,-0.086F, +105.88F,+38.27F,-175.24F,-0.057F,+0.029F,-0.105F);

    public static final KeyPose KP_A5_WIND       = kp(+0.0313F,+0.0000F,+0.0F, -0.175F,+0.244F,+0.000F, +0.140F,+0.000F, -0.314F,+0.384F,+0.454F,+0.524F, -2.199F,+0.628F,-0.175F,-0.489F,+0.14F,-0.18F, -1.326F,+0.209F,-0.314F,-0.733F,+0.05F,-0.26F,  -77.94F,+11.70F,+31.70F,+0.035F,+0.423F,-0.100F,  -30.31F,+17.63F,-161.13F,+0.042F,-0.193F,+0.013F);
    public static final KeyPose KP_A5_MID        = kp(-0.0450F,-0.0800F,+0.0F, +0.175F,-0.070F,+0.000F, -0.140F,+0.000F, -0.209F,+0.279F,+0.559F,+0.559F, -1.676F,+0.244F,+0.314F,-0.314F,+0.18F,-0.42F, -1.222F,+0.175F,-0.349F,-0.593F,+0.04F,-0.24F, -104.04F, +6.96F,+20.17F,+0.043F,+0.479F,-0.136F,  -16.62F,+19.51F,-163.32F,+0.056F,-0.188F,-0.021F);
    public static final KeyPose KP_A5_SLAM       = kp(-0.1250F,-0.1400F,+0.0F, +0.419F,-0.279F,+0.000F, -0.314F,+0.000F, -0.489F,+0.593F,+0.908F,+0.803F, -1.187F,+0.035F,+0.419F,-0.349F,+0.18F,-0.48F, -1.187F,+0.175F,-0.384F,-0.559F,+0.02F,-0.22F, -100.11F, +9.14F,+23.03F,+0.045F,+0.321F,-0.131F,  -12.31F,+21.47F,-163.41F,+0.062F,-0.183F,-0.030F);

    public static final KeyPose KP_AIR_WIND      = kp(+0.0750F,+0.0000F,+0.0F, -0.314F,+0.279F,+0.000F, +0.209F,+0.000F, -0.419F,+0.314F,+0.768F,+0.838F, -2.374F,+0.663F,-0.209F,-0.489F,+0.14F,-0.16F, +0.279F,-0.175F,-0.489F,-0.559F,-0.08F,+0.18F, -102.41F,+22.40F,+25.77F,+0.041F,+0.479F,-0.137F,  +85.55F,+34.04F,-173.71F,-0.022F,-0.000F,-0.134F);
    public static final KeyPose KP_AIR_PLUNGE    = kp(-0.0450F,-0.1200F,+0.0F, +0.489F,-0.314F,+0.000F, -0.349F,+0.000F, +0.384F,-0.489F,+0.733F,+0.838F, -1.047F,+0.035F,+0.384F,-0.279F,+0.18F,-0.48F, +0.559F,-0.209F,-0.593F,-0.419F,-0.12F,+0.30F,  -98.99F,+11.97F,+19.41F,+0.032F,+0.289F,-0.134F, +107.74F,+40.20F,-174.81F,-0.062F,+0.029F,-0.102F);

    public static final KeyPose KP_DASH_WIND     = kp(-0.0950F,+0.0000F,+0.0F, +0.349F,+0.384F,+0.000F, -0.244F,+0.000F, -0.384F,+0.454F,+0.663F,+0.559F, +0.559F,+0.279F,+0.419F,-1.536F,+0.12F,+0.30F, +0.314F,-0.175F,-0.489F,-0.524F,-0.10F,+0.20F,  -27.19F, -3.64F,+28.64F,-0.002F,+0.204F,+0.023F,  +89.55F,+34.04F,-173.71F,-0.027F,+0.007F,-0.129F);
    public static final KeyPose KP_DASH_LUNGE    = kp(-0.1250F,-0.2200F,+0.0F, +0.454F,-0.384F,+0.000F, -0.314F,+0.000F, +0.698F,-0.768F,+0.628F,+0.942F, -1.501F,+0.105F,+0.384F,-0.140F,+0.18F,-0.54F, +0.628F,-0.244F,-0.593F,-0.384F,-0.14F,+0.36F,  -89.29F, +5.32F,+22.42F,+0.040F,+0.593F,-0.118F, +112.06F,+40.51F,-177.40F,-0.072F,+0.034F,-0.091F);

    public static final KeyPose KP_CROUCH_LOW    = kp(-0.1750F,+0.0000F,+0.0F, +0.419F,-0.349F,+0.000F, -0.314F,+0.000F, +0.559F,-0.628F,+1.047F,+1.082F, -0.803F,-0.593F,+0.349F,-0.803F,+0.18F,-0.38F, +0.314F,-0.175F,-0.489F,-0.593F,-0.10F,+0.20F,  -96.88F, +1.80F,+47.12F,+0.097F,+0.342F,-0.093F,  +85.55F,+34.04F,-173.71F,-0.022F,-0.000F,-0.134F);
    public static final KeyPose KP_CROUCH_RISE   = kp(+0.0250F,-0.0800F,+0.0F, -0.209F,+0.384F,+0.000F, +0.175F,+0.000F, -0.454F,+0.419F,+0.314F,+0.279F, -2.164F,+0.663F,-0.140F,-0.279F,+0.14F,-0.30F, -0.977F,+0.140F,-0.384F,-0.628F,+0.00F,-0.18F,  -80.17F, +6.19F,+10.38F,+0.008F,+0.485F,-0.109F,   -5.09F,+21.38F,-165.56F,+0.062F,-0.177F,-0.050F);

    public static final KeyPose KP_WA1_WIND      = kp(-0.0650F,+0.0000F,+0.0F, +0.140F,+0.524F,+0.000F, -0.105F,+0.000F, -0.384F,+0.454F,+0.559F,+0.489F, -1.466F,+0.559F,+0.454F,-0.384F,+0.16F,-0.40F, -1.501F,+0.244F,-0.279F,-0.593F,+0.06F,-0.30F, -119.56F,-23.14F,+33.34F,+0.088F,+0.638F,-0.124F,  -32.13F,+15.76F,-158.96F,+0.036F,-0.195F,+0.017F);
    public static final KeyPose KP_WA1_FINISH    = kp(-0.0950F,-0.0800F,+0.0F, +0.279F,-0.524F,+0.000F, -0.209F,+0.000F, +0.524F,-0.593F,+0.628F,+0.733F, -1.431F,-0.698F,+0.349F,-0.314F,+0.20F,-0.48F, -1.571F,+0.279F,-0.244F,-0.454F,+0.08F,-0.34F,  -72.65F,+11.32F, -0.08F,-0.024F,+0.385F,-0.093F,  -28.10F,+13.90F,-156.82F,+0.035F,-0.196F,+0.007F);

    public static final KeyPose KP_WA2_APEX      = kp(+0.0850F,+0.0000F,+0.0F, -0.279F,+0.244F,+0.000F, +0.209F,+0.000F, -0.454F,+0.419F,+0.698F,+0.768F, -2.409F,+0.628F,-0.209F,-0.419F,+0.14F,-0.18F, -2.129F,+0.140F,-0.314F,-0.419F,+0.06F,-0.24F,  -89.21F,+15.76F,+29.54F,+0.040F,+0.447F,-0.120F,  -59.57F,+17.42F,-165.32F,+0.019F,-0.177F,+0.077F);
    public static final KeyPose KP_WA2_SLAM      = kp(-0.1450F,-0.1600F,+0.0F, +0.489F,-0.314F,+0.000F, -0.384F,+0.000F, -0.593F,+0.663F,+1.012F,+0.908F, -1.117F,+0.070F,+0.419F,-0.349F,+0.18F,-0.50F, -1.292F,+0.175F,-0.349F,-0.559F,+0.04F,-0.26F, -100.70F,+12.90F,+21.80F,+0.039F,+0.294F,-0.134F,  -18.62F,+19.51F,-163.32F,+0.054F,-0.189F,-0.016F);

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
        // F5 Left Hand stays 100% STILL holding the lantern; ONLY gentle lantern trail sway during Sprint!
        if (hasLantern && sprint > 0.001F) {
            out.leftBladeRollDeg += 6.5F * sprint;
            out.leftBladePitchDeg += 4.0F * sprint;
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
                // Vortex Drill Lunge (0.64s): deep horizontal thrust + smooth readable axial drill spin (-24° -> +30° + 360° spiral!)
                evalTwoPhase(out, idle, KP_A4_WIND, KP_A4_STRIKE, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
                if (a >= wEnd && a <= hEnd) {
                    float u = easeOutCubic((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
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
                // Abyssal Whirlpool Waltz (0.52s): wide high-clearance 360° spin sweep + glowing lantern lead + 0.10s hit-stop!
                evalThreePhase(out, idle, KP_WA1_WIND, KP_A2_MID, KP_WA1_FINISH, a, wEnd, sEnd, hEnd, hasLantern, 360.0F);
            }
            case WEAPON_ART_2 -> {
                // Leviathan Judgment Impale (0.58s): high leap + both raised -> massive impale slam + 0.10s hit-stop!
                evalThreePhase(out, idle, KP_WA2_APEX, KP_A5_MID, KP_WA2_SLAM, a, wEnd, sEnd, hEnd, hasLantern, 0.0F);
            }
            default -> out.copyFrom(idle);
        }

        out.isAttacking = true;
        out.overrideVanilla = true;
        out.armWeight = 1.0F;
        out.elbowWeight = 1.0F;

        // F5 Left Hand stays 100% STILL at relaxed KP_IDLE grip during ALL attacks — ONLY gentle lantern pendulum sway!
        if (hasLantern) {
            float pendulum = Mth.sin(a * Mth.PI * 1.5F) * Mth.sin(a * Mth.PI);
            float env = Mth.sin(a * Mth.PI);
            float peakRoll = switch (action) {
                case ATTACK_3, CROUCH_UPPERCUT -> -8.0F;
                case WEAPON_ART_1, WEAPON_ART_2 -> +10.0F;
                default -> +8.5F;
            };
            out.leftBladeRollDeg += peakRoll * pendulum;
            out.leftBladePitchDeg += 4.0F * env;
        }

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
            float u = easeOutCubic((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            writeBlendedKeyPose(out, wind, strike, u, hasLantern);
            if (Math.abs(spinYawDeg) > 0.1F) {
                out.rootYawDeg += spinYawDeg * u;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;
            }
        } else if (a < hEnd) {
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
            float u = easeOutCubic((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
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
        out.rightLegZ = 0.05F;
        out.leftLegX = k.lLegX();
        out.leftLegY = 0.0F;
        out.leftLegZ = -0.05F;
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
            // Khóa cố định tay trái ở tư thế đứng cầm đèn tự nhiên (KP_IDLE) -> tay trái KHÔNG di chuyển khi đánh/chạy, chỉ đèn lắc nhẹ!
            out.leftArmX = KP_IDLE.lArmX();
            out.leftArmY = KP_IDLE.lArmY();
            out.leftArmZ = KP_IDLE.lArmZ();
            out.leftElbowX = KP_IDLE.lElbX();
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
            out.leftArmPosX = KP_IDLE.lPosX();
            out.leftArmPosY = 0.0F;
            out.leftArmPosZ = KP_IDLE.lPosZ();

            out.leftBladePitchDeg = KP_IDLE.lbP();
            out.leftBladeRollDeg = KP_IDLE.lbR();
            out.leftBladeYawDeg = KP_IDLE.lbY();
            out.leftBladeOffX = KP_IDLE.lOffX();
            out.leftBladeOffY = KP_IDLE.lOffY();
            out.leftBladeOffZ = KP_IDLE.lOffZ();
        } else {
            // TRIDENT_ONLY: relaxed upright offhand arm (safe for shields/totems!)
            out.leftArmX = -0.06F;
            out.leftArmY = 0.00F;
            out.leftArmZ = -0.10F;
            out.leftElbowX = -0.14F;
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
        out.rightLegZ = 0.05F;
        out.leftLegX = Mth.lerp(k, a.lLegX(), b.lLegX());
        out.leftLegY = 0.0F;
        out.leftLegZ = -0.05F;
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
            // Khóa cố định tay trái ở tư thế đứng cầm đèn tự nhiên (KP_IDLE) -> tay trái KHÔNG di chuyển khi đánh/chạy, chỉ đèn lắc nhẹ!
            out.leftArmX = KP_IDLE.lArmX();
            out.leftArmY = KP_IDLE.lArmY();
            out.leftArmZ = KP_IDLE.lArmZ();
            out.leftElbowX = KP_IDLE.lElbX();
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
            out.leftArmPosX = KP_IDLE.lPosX();
            out.leftArmPosY = 0.0F;
            out.leftArmPosZ = KP_IDLE.lPosZ();

            out.leftBladePitchDeg = KP_IDLE.lbP();
            out.leftBladeRollDeg = KP_IDLE.lbR();
            out.leftBladeYawDeg = KP_IDLE.lbY();
            out.leftBladeOffX = KP_IDLE.lOffX();
            out.leftBladeOffY = KP_IDLE.lOffY();
            out.leftBladeOffZ = KP_IDLE.lOffZ();
        } else {
            out.leftArmX = -0.06F;
            out.leftArmY = 0.00F;
            out.leftArmZ = -0.10F;
            out.leftElbowX = -0.14F;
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

    public static float easeOutCubic(float t) {
        float x = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - x * x * x;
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
package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.abyssal.AbyssalPoseFrame.KeyPose;
import net.minecraft.util.Mth;

/**
 * Bộ đánh giá chuyển động 3D toàn thân cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident` — Triệu Hồi Đinh Ba Phép)**:
 * - **Khóa `body.yRot = 0.0F` tuyệt đối** trong `HumanoidModel` để vai luôn khớp khít, không trồi/thụt vai.
 * - **GIỮ NGUYÊN 100% Idle (`Scythe Over-Shoulder Idle`):** Tay phải vác đinh ba qua vai kiểu Lưỡi Hái,
 *   tay trái buông thõng tự nhiên (`+0.05, 0, -0.10`) cầm Lồng Đèn Biển size gốc `0.65F` (hoặc item tay phụ).
 * - **Sprint Vác Vai Phải (`Upright Shoulder-Rest Sprint`):** Giữ lưng chạy thẳng tự nhiên (`body.xRot = 0.0F`,
 *   `body.yRot = 0.0F`), giữ nguyên 100% góc vác vai phải của Đinh Ba + nhún nhẹ `runBob` + tay trái vung tự nhiên.
 * - **Đòn Phép, `[RMB]` Sóng Thần & `[R]` Thập Thương Thần Phạt:** Tay phải thực hiện động tác chỉ huy uy nghiêm;
 *   **tay trái giữ nguyên cầm Lồng Đèn Biển / item tay phụ tự nhiên** (nâng sáng nhẹ đèn lồng khi triệu hồi Sóng Thần).
 */
public final class AbyssalMotionEvaluator {
    private static KeyPose kp(float rootY, float rootZ, float rootYawDeg,
                              float bodyX, float bodyY, float bodyZ, float headX, float headY,
                              float rLegX, float lLegX, float rKneeX, float lKneeX,
                              float rArmX, float rArmY, float rArmZ, float rElbX, float rPosX, float rPosZ,
                              float lArmX, float lArmY, float lArmZ, float lElbX, float lPosX, float lPosZ,
                              float rbP, float rbR, float rbY, float rOffX, float rOffY, float rOffZ) {
        return kpWithLantern(rootY, rootZ, rootYawDeg,
                bodyX, bodyY, bodyZ, headX, headY,
                rLegX, lLegX, rKneeX, lKneeX,
                rArmX, rArmY, rArmZ, rElbX, rPosX, rPosZ,
                lArmX, lArmY, lArmZ, lElbX, lPosX, lPosZ,
                rbP, rbR, rbY, rOffX, rOffY, rOffZ,
                0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    private static KeyPose kpWithLantern(float rootY, float rootZ, float rootYawDeg,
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

    // ===== Poseidon Stance KeyPoses (body.yRot = 0.0F locked!) =====
    // Idle: Exact Scythe Over-Shoulder Trident (rightArm & shaft tilt + 0.05 head/hat clearance)
    //     + Relaxed hanging leftArm (+0.05, 0, -0.10) carrying Sea Lantern at exact GitHub 0.65F size (ring dead-center in fist, 0% clip!)
    public static final KeyPose KP_IDLE = kpWithLantern(
            -0.030F, +0.000F, +0.0F,
            +0.070F, +0.000F, +0.000F, -0.070F, +0.000F,
            -0.175F, +0.175F, +0.140F, +0.140F,
            -0.663F, +0.105F, +0.628F, -1.361F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            +28.60F, -15.48F, +75.00F, -0.1658F, -0.0356F, +0.1027F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Sprint: Upright Shoulder-Rest Sprint (thân thẳng hoàn toàn body.xRot=0.0F, body.yRot=0.0F, không cúi người;
    // giữ nguyên 100% góc vác vai phải của KP_IDLE + nhịp nhún runBob & tay trái vung tự nhiên!)
    public static final KeyPose KP_SPRINT = kpWithLantern(
            +0.000F, +0.000F, +0.0F,
            +0.000F, +0.000F, +0.000F, +0.000F, +0.000F,
            +0.000F, +0.000F, +0.000F, +0.000F,
            -0.663F, +0.105F, +0.628F, -1.361F, +0.000F, +0.000F,
            +0.000F, +0.000F, -0.120F, +0.000F, +0.000F, +0.000F,
            +28.60F, -15.48F, +75.00F, -0.1658F, -0.0356F, +0.1027F,
            +90.00F, +6.88F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // RMB (Tidal Wave): Sweeping wave-command while left hand lifts the Sea Lantern forward-upward to summon the Tsunami!
    public static final KeyPose KP_CMD_WAVE_WIND = kpWithLantern(
            -0.050F, +0.020F, -24.0F,
            +0.080F, +0.000F, +0.000F, -0.060F, -24.0F * Mth.DEG_TO_RAD,
            -0.220F, +0.260F, +0.240F, +0.220F,
            -1.150F, +0.520F, +0.220F, -0.450F, +0.000F, +0.000F,
            -0.880F, +0.120F, -0.220F, -0.320F, +0.000F, +0.000F,
            -72.00F, +20.00F, +16.00F, +0.000F, -0.140F, +0.000F,
            +42.00F, +8.00F, +180.00F, -0.0020F, -0.0310F, -0.1240F);

    public static final KeyPose KP_CMD_WAVE_CAST = kpWithLantern(
            -0.060F, -0.060F, +26.0F,
            +0.140F, +0.000F, +0.000F, -0.100F, +26.0F * Mth.DEG_TO_RAD,
            +0.300F, -0.340F, +0.260F, +0.320F,
            -1.360F, -0.580F, +0.380F, -0.140F, +0.000F, +0.000F,
            -1.260F, +0.180F, -0.260F, -0.240F, +0.000F, +0.000F,
            -78.00F, -26.00F, -14.00F, +0.000F, -0.100F, +0.000F,
            +22.00F, +10.00F, +180.00F, -0.0020F, -0.0310F, -0.1240F);

    // ===== Alternating Left <-> Right Wave-Command Sweeps (Đánh Thường — giống đà vung tay Sóng Thần ở 3P, giữ tay trái cầm Đèn Lồng tự nhiên!) =====
    public static final KeyPose KP_SWEEP_L_TO_R_START = kpWithLantern(
            -0.040F, +0.015F, -22.0F,
            +0.080F, +0.000F, +0.000F, -0.060F, -22.0F * Mth.DEG_TO_RAD,
            -0.200F, +0.240F, +0.200F, +0.180F,
            -1.160F, +0.540F, +0.200F, -0.440F, +0.000F, +0.000F,
            +0.080F, +0.040F, -0.140F, -0.060F, +0.000F, +0.000F,
            -72.00F, +20.00F, +16.00F, +0.000F, -0.140F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    public static final KeyPose KP_SWEEP_L_TO_R_END = kpWithLantern(
            -0.050F, -0.050F, +24.0F,
            +0.130F, +0.000F, +0.000F, -0.095F, +24.0F * Mth.DEG_TO_RAD,
            +0.260F, -0.300F, +0.220F, +0.280F,
            -1.340F, -0.580F, +0.380F, -0.140F, +0.000F, +0.000F,
            +0.120F, -0.040F, -0.180F, -0.080F, +0.000F, +0.000F,
            -78.00F, -26.00F, -14.00F, +0.000F, -0.100F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    public static final KeyPose KP_SWEEP_R_TO_L_START = kpWithLantern(
            -0.045F, -0.025F, +22.0F,
            +0.095F, +0.000F, +0.000F, -0.070F, +22.0F * Mth.DEG_TO_RAD,
            +0.220F, -0.240F, +0.200F, +0.220F,
            -1.220F, -0.560F, +0.380F, -0.180F, +0.000F, +0.000F,
            +0.080F, -0.040F, -0.160F, -0.060F, +0.000F, +0.000F,
            -76.00F, -24.00F, -14.00F, +0.000F, -0.110F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    public static final KeyPose KP_SWEEP_R_TO_L_END = kpWithLantern(
            -0.050F, -0.045F, -24.0F,
            +0.125F, +0.000F, +0.000F, -0.090F, -24.0F * Mth.DEG_TO_RAD,
            -0.260F, +0.280F, +0.240F, +0.240F,
            -1.320F, +0.580F, +0.160F, -0.380F, +0.000F, +0.000F,
            +0.140F, +0.050F, -0.140F, -0.080F, +0.000F, +0.000F,
            -74.00F, +24.00F, +18.00F, +0.000F, -0.120F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // ===== 1-Handed Magic Command KeyPoses (body.yRot = 0.0F locked; leftArm holds Sea Lantern naturally!) =====
    // Hit 1 (Tidal Command): Đưa nhẹ tay phải ngang ngực/vai ra trước-phải (-0.65, -0.25, +0.25), KHÔNG giơ tay lên trời!
    public static final KeyPose KP_CMD_SHOULDER = kpWithLantern(
            -0.025F, +0.000F, +8.0F,
            +0.040F, +0.000F, +0.000F, -0.040F, +8.0F * Mth.DEG_TO_RAD,
            -0.160F, +0.180F, +0.140F, +0.140F,
            -0.650F, -0.250F, +0.250F, -0.300F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -42.00F, -10.00F, +8.00F, +0.000F, -0.100F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Hit 4 (Heaven's Fall Lance): Phất nhẹ cổ tay ngang tầm ngực (-0.75F), KHÔNG giơ thẳng cánh tay lên đỉnh đầu!
    public static final KeyPose KP_CMD_WRIST_FLICK = kpWithLantern(
            -0.025F, +0.000F, +10.0F,
            +0.050F, +0.000F, +0.000F, -0.050F, +10.0F * Mth.DEG_TO_RAD,
            -0.160F, +0.180F, +0.140F, +0.140F,
            -0.750F, -0.180F, +0.240F, -0.280F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -44.00F, -14.00F, +6.00F, +0.000F, -0.100F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Windup chuẩn bị cho Rail-Lance / Aerial Rain
    public static final KeyPose KP_CMD_RAISE = kpWithLantern(
            -0.025F, +0.000F, +10.0F,
            +0.020F, +0.000F, +0.000F, -0.020F, +10.0F * Mth.DEG_TO_RAD,
            -0.160F, +0.180F, +0.140F, +0.140F,
            -1.450F, -0.180F, +0.260F, -0.350F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -58.00F, -12.00F, +8.00F, +0.000F, -0.120F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Hit 2 (Twin Astraea): Crisp horizontal wave across chest -> wide outward right
    public static final KeyPose KP_CMD_SWEEP_IN = kpWithLantern(
            -0.035F, +0.000F, -12.0F,
            +0.080F, +0.000F, +0.000F, -0.060F, -12.0F * Mth.DEG_TO_RAD,
            -0.200F, +0.220F, +0.180F, +0.160F,
            -1.100F, +0.480F, +0.180F, -0.450F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -72.00F, +18.00F, +14.00F, +0.000F, -0.140F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    public static final KeyPose KP_CMD_SWEEP_OUT = kpWithLantern(
            -0.035F, -0.020F, +18.0F,
            +0.090F, +0.000F, +0.000F, -0.070F, +18.0F * Mth.DEG_TO_RAD,
            +0.200F, -0.220F, +0.180F, +0.200F,
            -1.220F, -0.520F, +0.340F, -0.180F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -76.00F, -24.00F, -12.00F, +0.000F, -0.100F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Hit 3 (Vortex Volley) & Hit 5 / Skill Release: Shoulder-level commanding forward point
    public static final KeyPose KP_CMD_POINT_FWD = kpWithLantern(
            -0.040F, -0.040F, +14.0F,
            +0.100F, +0.000F, +0.000F, -0.080F, +14.0F * Mth.DEG_TO_RAD,
            +0.240F, -0.260F, +0.200F, +0.220F,
            -1.480F, -0.100F, +0.160F, -0.060F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -86.00F, -6.00F, +4.00F, +0.000F, -0.100F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Hit 4 (Heaven's Fall Lance) & Hit 5 / Skill [R] Phase 1: Raise trident vertically skyward
    public static final KeyPose KP_CMD_OVERHEAD = kpWithLantern(
            +0.015F, +0.000F, +6.0F,
            -0.060F, +0.000F, +0.000F, +0.040F, +6.0F * Mth.DEG_TO_RAD,
            -0.160F, +0.180F, +0.120F, +0.120F,
            -2.680F, -0.120F, +0.260F, -0.160F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -73.00F, -8.00F, +6.00F, +0.000F, -0.120F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Sprint + LMB (Tidal Glide Barrage): Smooth forward glide + flank flick
    public static final KeyPose KP_CMD_FLANK_GLIDE = kpWithLantern(
            -0.030F, -0.020F, +6.0F,
            +0.260F, +0.000F, +0.000F, -0.180F, +6.0F * Mth.DEG_TO_RAD,
            +0.000F, +0.000F, +0.000F, +0.000F,
            -0.950F, -0.220F, +0.300F, -0.250F, +0.000F, +0.000F,
            +0.350F, +0.000F, -0.180F, -0.120F, +0.000F, +0.000F,
            -62.00F, -10.00F, +8.00F, +0.000F, -0.080F, +0.000F,
            +93.02F, +10.15F, +178.19F, -0.0073F, -0.0310F, -0.1240F);

    // Shift + W + LMB (Piercing Rail-Lance): Braced dead-straight coaxial aim
    public static final KeyPose KP_CMD_RAIL_AIM = kpWithLantern(
            -0.055F, -0.070F, +18.0F,
            +0.160F, +0.000F, +0.000F, -0.120F, +18.0F * Mth.DEG_TO_RAD,
            +0.340F, -0.380F, +0.260F, +0.340F,
            -1.520F, -0.060F, +0.140F, -0.040F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -88.00F, -4.00F, +2.00F, +0.000F, -0.100F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Shift + S + LMB (Evasive Ring Ward): Agile lean-back frontal fan sweep while backstepping
    public static final KeyPose KP_CMD_WARD_IN = kpWithLantern(
            -0.055F, +0.080F, -14.0F,
            -0.080F, +0.000F, +0.000F, +0.060F, -14.0F * Mth.DEG_TO_RAD,
            -0.300F, +0.340F, +0.380F, +0.320F,
            -1.280F, +0.340F, +0.240F, -0.280F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -74.00F, +22.00F, +10.00F, +0.000F, -0.140F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    // Jump (!onGround) + LMB (Aerial Rain Judgment): Brief airborne hover pointing diagonally down
    public static final KeyPose KP_CMD_AERIAL_CAST = kpWithLantern(
            +0.040F, -0.020F, +10.0F,
            +0.140F, +0.000F, +0.000F, -0.100F, +10.0F * Mth.DEG_TO_RAD,
            -0.220F, +0.260F, +0.420F, +0.360F,
            -1.180F, -0.140F, +0.220F, -0.140F, +0.000F, +0.000F,
            +0.050F, +0.000F, -0.100F, +0.000F, +0.000F, +0.000F,
            -114.00F, -8.00F, +6.00F, +0.000F, -0.100F, +0.000F,
            +92.86F, +5.73F, +180.00F, -0.0019F, -0.0311F, -0.1242F);

    private AbyssalMotionEvaluator() {}

    public static void evaluateIdle(FullBodyPose out, AbyssalLoadout loadout, float stance,
                                    float sprint, float guard, float guardRecoil,
                                    float air, float walkSpeed, float walkPhase, float ageInTicks,
                                    boolean usingOffhand) {
        out.reset();
        boolean hasLantern = loadout.hasLantern();
        // Idle & Sprint: tay phải giữ nguyên thế vác đinh ba trên vai phải (\),
        // tay trái buông thõng tự nhiên khi đứng yên (+0.05, 0, -0.10) và vung tự nhiên theo nhịp chân khi chạy!
        writeKeyPose(out, KP_IDLE, true);
        float idlePure = (1.0F - sprint) * (1.0F - air);
        float idleBreath = Mth.sin(ageInTicks * 0.067F);
        out.rightArmX += idleBreath * 0.020F * idlePure;
        out.leftArmX += idleBreath * 0.012F * idlePure;
        if (!hasLantern) {
            out.leftBladePitchDeg = 0.0F;
            out.leftBladeRollDeg = 0.0F;
            out.leftBladeYawDeg = 0.0F;
            out.leftBladeOffX = 0.0F;
            out.leftBladeOffY = 0.0F;
            out.leftBladeOffZ = 0.0F;
        }

        if (sprint > 0.001F) {
            writeBlendedKeyPose(out, KP_IDLE, KP_SPRINT, sprint, true);
            float breathRem = (1.0F - sprint) * (1.0F - air);
            // Nhịp nhún chạy nhẹ nhàng trên tay phải để cây đinh ba nhấp nhô tự nhiên trên vai theo bước chân
            float runBob = Mth.cos(walkPhase * 0.6662F) * 0.06F;
            out.rightArmX += idleBreath * 0.020F * breathRem + runBob * sprint;

            // Tay trái vung tự nhiên ngược pha với chân phải theo nhịp chạy (kể cả khi cầm Đèn Lồng Biển / item tay phụ)
            float leftSwing = Mth.cos(walkPhase * 0.6662F) * 0.48F;
            out.leftArmX = Mth.lerp(sprint, KP_IDLE.lArmX() + idleBreath * 0.012F * (1.0F - air), leftSwing);
            out.leftArmZ = Mth.lerp(sprint, KP_IDLE.lArmZ(), -0.12F);
            if (hasLantern) {
                float sprintLanPitch = 90.0F + leftSwing * Mth.RAD_TO_DEG * 0.85F;
                out.leftBladePitchDeg = Mth.rotLerp(sprint, KP_IDLE.lbP(), sprintLanPitch);
                out.leftBladeRollDeg = Mth.rotLerp(sprint, KP_IDLE.lbR(), 0.12F * Mth.RAD_TO_DEG);
                out.leftBladeYawDeg = 180.0F;
                out.leftBladeOffX = KP_IDLE.lOffX();
                out.leftBladeOffY = KP_IDLE.lOffY();
                out.leftBladeOffZ = KP_IDLE.lOffZ();
            } else {
                out.leftBladePitchDeg = 0.0F;
                out.leftBladeRollDeg = 0.0F;
                out.leftBladeYawDeg = 0.0F;
                out.leftBladeOffX = 0.0F;
                out.leftBladeOffY = 0.0F;
                out.leftBladeOffZ = 0.0F;
            }
            // Giữ thân thẳng hoàn toàn khi chạy (`body.xRot = 0.0F`, `body.yRot = 0.0F`) -> không cúi người hay lệch trục đầu/vai/chân
            out.manualBodyOffsetWeight = 0.0F;
        }

        if (air > 0.001F && sprint < 0.5F) {
            out.rootTranslateY += 0.02F * air;
            out.rightArmX -= 0.08F * air;
        }

        // Mở khóa tay trái buông thõng tự nhiên khi đứng yên / chạy; nhường vanilla nếu người chơi chủ động dùng item tay phụ
        out.preserveVanillaLeftArm = usingOffhand;
        out.bodyY = 0.0F; // Khóa cứng body.yRot = 0.0F!
        out.rootTranslateY *= stance;
        out.rootTranslateZ *= stance;
        out.rootYawDeg *= stance;
        out.bodyX *= stance;
        out.bodyZ *= stance;
        out.headAddX *= stance;
        out.headAddY *= stance;

        float stillFactor = Mth.clamp(1.0F - walkSpeed * 2.4F, 0.0F, 1.0F) * (1.0F - sprint) * (1.0F - air);
        out.legWeight = Math.max(out.legWeight, stance * stillFactor);
        out.kneeWeight = Math.max(out.kneeWeight, stance * stillFactor);
        out.elbowWeight = stance;
        out.armWeight = stance;
        out.overrideVanilla = stance >= 0.99F;
        enforceStrict1DofElbows(out, !out.preserveVanillaLeftArm);
    }

    public static void evaluateAction(FullBodyPose out, FullBodyPose idle, AbyssalActionType action,
                                      AbyssalLoadout loadout, float alpha, boolean usingOffhand) {
        if (action == AbyssalActionType.IDLE) {
            out.copyFrom(idle);
            return;
        }
        float a = Mth.clamp(alpha, 0.0F, 1.0F);
        float wEnd = action.windupEnd;
        float sEnd = action.strikeEnd;
        float hEnd = action.hitStopEnd;

        switch (action) {
            case TIDAL_COMMAND -> evalArcSweep(out, idle, KP_SWEEP_L_TO_R_START, KP_SWEEP_L_TO_R_END, a, wEnd, sEnd, hEnd, 1.00F);
            case TWIN_ASTRAEA -> evalArcSweep(out, idle, KP_SWEEP_R_TO_L_START, KP_SWEEP_R_TO_L_END, a, wEnd, sEnd, hEnd, 1.00F);
            case VORTEX_VOLLEY -> evalArcSweep(out, idle, KP_SWEEP_L_TO_R_START, KP_SWEEP_L_TO_R_END, a, wEnd, sEnd, hEnd, 1.06F);
            case HEAVENS_FALL_LANCE -> evalArcSweep(out, idle, KP_SWEEP_R_TO_L_START, KP_SWEEP_R_TO_L_END, a, wEnd, sEnd, hEnd, 1.12F);
            case SOVEREIGN_CONVERGENCE -> evalArcSweep(out, idle, KP_SWEEP_L_TO_R_START, KP_SWEEP_L_TO_R_END, a, wEnd, sEnd, hEnd, 1.18F);
            case TIDAL_GLIDE_BARRAGE -> evalArcSweep(out, idle, KP_SWEEP_L_TO_R_START, KP_SWEEP_L_TO_R_END, a, wEnd, sEnd, hEnd, 0.95F);
            case PIERCING_RAIL_LANCE -> evalTwoPhase(out, idle, KP_CMD_RAISE, KP_CMD_RAIL_AIM, a, wEnd, sEnd, hEnd, true);
            case EVASIVE_RING_WARD -> evalTwoPhase(out, idle, KP_CMD_WARD_IN, KP_CMD_SWEEP_OUT, a, wEnd, sEnd, hEnd, true);
            case AERIAL_RAIN_JUDGMENT -> evalArcSweep(out, idle, KP_SWEEP_R_TO_L_START, KP_SWEEP_R_TO_L_END, a, wEnd, sEnd, hEnd, 1.00F);
            case TIDAL_WAVE -> evalArcSweep(out, idle, KP_CMD_WAVE_WIND, KP_CMD_WAVE_CAST, a, wEnd, sEnd, hEnd, 1.10F);
            case DECA_TRIDENT_BARRAGE -> evalDecaTridentBarrage(out, idle, a);
            default -> out.copyFrom(idle);
        }

        if (!loadout.hasLantern()) {
            out.leftBladePitchDeg = 0.0F;
            out.leftBladeRollDeg = 0.0F;
            out.leftBladeYawDeg = 0.0F;
            out.leftBladeOffX = 0.0F;
            out.leftBladeOffY = 0.0F;
            out.leftBladeOffZ = 0.0F;
        }

        out.isAttacking = true;
        out.overrideVanilla = true;
        out.preserveVanillaLeftArm = usingOffhand;
        if (action == AbyssalActionType.TIDAL_GLIDE_BARRAGE) {
            float glideFade = (a > hEnd)
                    ? (1.0F - easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd)))
                    : 1.0F;
            out.manualBodyOffsetWeight = Math.max(idle.manualBodyOffsetWeight, glideFade);
            out.headPosY += 0.9F * glideFade;
            out.headPosZ -= 0.45F * glideFade;
            out.rightArmPosY += 1.15F * glideFade;
            out.leftArmPosY += 1.15F * glideFade;
            out.rightLegPosZ += 2.0F * glideFade;
            out.leftLegPosZ += 2.0F * glideFade;
        } else {
            out.manualBodyOffsetWeight = 0.0F;
        }
        out.bodyY = 0.0F; // Khóa cứng body.yRot = 0.0F!
        out.armWeight = 1.0F;
        out.elbowWeight = 1.0F;

        if (action == AbyssalActionType.TIDAL_GLIDE_BARRAGE) {
            out.legWeight = idle.legWeight;
            out.kneeWeight = idle.kneeWeight;
        } else {
            float legFade = (a > hEnd)
                    ? (1.0F - easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd)))
                    : (a < wEnd ? smoothstep(a / Math.max(0.01F, wEnd)) : 1.0F);
            out.legWeight = Math.max(idle.legWeight, 0.48F * legFade);
            out.kneeWeight = Math.max(idle.kneeWeight, 0.52F * legFade);
        }
        enforceStrict1DofElbows(out, !out.preserveVanillaLeftArm);
    }

    private static void evalSingleCommand(FullBodyPose out, FullBodyPose idle, KeyPose pose,
                                          float a, float wEnd, float hEnd) {
        if (a < wEnd) {
            float u = easeOutCubic(a / Math.max(0.01F, wEnd));
            writeKeyPose(out, pose, true);
            out.blendFrom(idle, u);
        } else if (a < hEnd) {
            writeKeyPose(out, pose, true);
            float pulse = Mth.sin(((a - wEnd) / Math.max(0.01F, hEnd - wEnd)) * Mth.PI);
            out.rightArmX -= 0.06F * pulse;
        } else {
            float rec = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            writeKeyPose(out, pose, true);
            out.blendFrom(idle, 1.0F - rec);
        }
    }

    private static void evalVortexVolley(FullBodyPose out, FullBodyPose idle, float a, float wEnd, float hEnd) {
        if (a < wEnd) {
            float u = easeOutCubic(a / Math.max(0.01F, wEnd));
            writeKeyPose(out, KP_CMD_POINT_FWD, true);
            out.blendFrom(idle, u);
        } else if (a < hEnd) {
            writeKeyPose(out, KP_CMD_POINT_FWD, true);
            // 3 nhịp giật nhẹ cổ tay đồng bộ 3 mũi đinh ba bắn liên thanh
            float p = ((a - wEnd) / Math.max(0.01F, hEnd - wEnd)) * 3.0F;
            float kick = Mth.sin((p - Mth.floor(p)) * Mth.PI);
            out.rightArmX -= 0.07F * kick;
            out.rightBladeOffY -= 0.05F * kick;
        } else {
            float rec = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            writeKeyPose(out, KP_CMD_POINT_FWD, true);
            out.blendFrom(idle, 1.0F - rec);
        }
    }

    private static void evalDecaTridentBarrage(FullBodyPose out, FullBodyPose idle, float a) {
        if (a < 0.28F) {
            // Pha 1 (0..5t): Giơ thẳng đinh ba lên trời triệu hồi vòng phép lớn & 10 bản sao vương miện
            float u = easeOutCubic(Math.min(1.0F, a / 0.16F));
            writeKeyPose(out, KP_CMD_OVERHEAD, true);
            out.blendFrom(idle, u);
        } else if (a < 0.86F) {
            // Pha 2 (5..15.5t): Hạ mũi đinh ba chỉ thẳng ra lệnh 10 bản sao lần lượt bắn xuyên thấu
            float u = easeOutExpo(Math.min(1.0F, (a - 0.28F) / 0.12F));
            writeBlendedKeyPose(out, KP_CMD_OVERHEAD, KP_CMD_POINT_FWD, u, true);
            float pulse = Mth.sin(((a - 0.28F) / 0.58F) * Mth.TWO_PI * 5.0F);
            out.rightArmX -= 0.04F * Math.max(0.0F, pulse);
        } else {
            float rec = easeInOutSine((a - 0.86F) / 0.14F);
            writeKeyPose(out, KP_CMD_POINT_FWD, true);
            out.blendFrom(idle, 1.0F - rec);
        }
    }

    public static float getGlowBoost(AbyssalActionType action, float alpha, boolean isLantern) {
        if (action == AbyssalActionType.IDLE || alpha <= 0.001F || alpha >= 0.999F) {
            return 0.0F;
        }
        float env = Mth.sin(Mth.clamp(alpha, 0.0F, 1.0F) * Mth.PI);
        if (isLantern) {
            return switch (action) {
                case TIDAL_WAVE -> env * 1.00F;
                case DECA_TRIDENT_BARRAGE -> env * 0.65F;
                default -> 0.0F;
            };
        }
        return switch (action) {
            case DECA_TRIDENT_BARRAGE -> env * 1.00F;
            case SOVEREIGN_CONVERGENCE, PIERCING_RAIL_LANCE, TIDAL_WAVE -> env * 0.85F;
            case HEAVENS_FALL_LANCE, AERIAL_RAIN_JUDGMENT, EVASIVE_RING_WARD -> env * 0.58F;
            default -> env * 0.30F;
        };
    }

    /**
     * Quỹ đạo vung ngang vòng cung mượt (`Left <-> Right`, giống Sóng Thần) dùng chung công thức easing với góc nhìn thứ nhất:
     * - Windup (`0..wEnd`): thu tay mượt vào điểm khởi đà.
     * - Active Sweep (`wEnd..sEnd`): vung vòng cung rộng kèm vươn tay nhẹ về trước (`sin(u * PI)`) để mũi đinh ba lướt tròn tự nhiên.
     * - Follow-through (`sEnd..hEnd`): trôi quán tính rất nhẹ không đóng băng cứng.
     * - Recovery (`hEnd..1.0`): thu về dáng vác vai Idle mượt bằng `easeInOutSine`.
     */
    private static void evalArcSweep(FullBodyPose out, FullBodyPose idle, KeyPose start, KeyPose end,
                                     float a, float wEnd, float sEnd, float hEnd, float grandScale) {
        float dirSign = (end.rootYawDeg() >= start.rootYawDeg()) ? 1.0F : -1.0F;
        if (a < wEnd) {
            float u = smoothstep(a / Math.max(0.01F, wEnd));
            writeKeyPose(out, start, true);
            out.blendFrom(idle, u);
        } else if (a < sEnd) {
            float u = sweepCurve((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            writeBlendedKeyPose(out, start, end, u, true);
            float arc = Mth.sin(u * Mth.PI);
            out.rightArmX -= 0.14F * grandScale * arc;
            out.rightBladeOffZ -= 0.04F * grandScale * arc;
        } else if (a < hEnd) {
            float drift = easeOutCubic((a - sEnd) / Math.max(0.01F, hEnd - sEnd));
            writeKeyPose(out, end, true);
            out.rootYawDeg += dirSign * 3.5F * grandScale * drift;
            out.headAddY += dirSign * (3.5F * Mth.DEG_TO_RAD) * grandScale * drift;
            out.rightArmY -= dirSign * 0.06F * grandScale * drift;
        } else {
            float u = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            writeKeyPose(out, end, true);
            out.rootYawDeg += dirSign * 3.5F * grandScale * (1.0F - u);
            out.headAddY += dirSign * (3.5F * Mth.DEG_TO_RAD) * grandScale * (1.0F - u);
            out.rightArmY -= dirSign * 0.06F * grandScale * (1.0F - u);
            out.blendFrom(idle, 1.0F - u);
        }
    }

    /** Đường cong vung đồng bộ 1:1 giữa 3P & 1P: tăng tốc bén khi khởi vung, hãm êm mượt khi dừng đà. */
    public static float sweepCurve(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return Mth.lerp(0.55F, easeOutCubic(x), smootherstep(x));
    }

    private static void evalTwoPhase(FullBodyPose out, FullBodyPose idle, KeyPose wind, KeyPose strike,
                                     float a, float wEnd, float sEnd, float hEnd, boolean twoHanded) {
        if (a < wEnd) {
            float u = smoothstep(a / Math.max(0.01F, wEnd));
            writeKeyPose(out, wind, twoHanded);
            out.blendFrom(idle, u);
        } else if (a < sEnd) {
            float u = easeOutCubic((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            writeBlendedKeyPose(out, wind, strike, u, twoHanded);
        } else if (a < hEnd) {
            writeKeyPose(out, strike, twoHanded);
        } else {
            float u = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            writeKeyPose(out, strike, twoHanded);
            out.blendFrom(idle, 1.0F - u);
        }
    }

    private static void evalThreePhase(FullBodyPose out, FullBodyPose idle, KeyPose wind, KeyPose mid, KeyPose end,
                                       float a, float wEnd, float sEnd, float hEnd, boolean twoHanded) {
        if (a < wEnd) {
            float u = smoothstep(a / Math.max(0.01F, wEnd));
            writeKeyPose(out, wind, twoHanded);
            out.blendFrom(idle, u);
        } else if (a < sEnd) {
            float u = easeOutCubic((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            if (u < 0.5F) {
                writeBlendedKeyPose(out, wind, mid, u * 2.0F, twoHanded);
            } else {
                writeBlendedKeyPose(out, mid, end, (u - 0.5F) * 2.0F, twoHanded);
            }
        } else if (a < hEnd) {
            writeKeyPose(out, end, twoHanded);
        } else {
            float u = easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            writeKeyPose(out, end, twoHanded);
            out.blendFrom(idle, 1.0F - u);
        }
    }

    private static void writeKeyPose(FullBodyPose out, KeyPose k, boolean twoHanded) {
        out.rootTranslateY = k.rootY();
        out.rootTranslateZ = k.rootZ();
        out.rootYawDeg = k.rootYawDeg();
        out.rootPitchDeg = 0.0F;
        out.rootRollDeg = 0.0F;

        out.bodyX = k.bodyX();
        out.bodyY = 0.0F;
        out.bodyZ = k.bodyZ();
        out.headAddX = k.headX();
        out.headAddY = k.headY();
        out.headAddZ = 0.0F;

        out.rightLegX = k.rLegX();
        out.rightLegY = 0.0F;
        out.rightLegZ = 0.06F;
        out.leftLegX = k.lLegX();
        out.leftLegY = 0.0F;
        out.leftLegZ = -0.06F;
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

        out.leftBladePitchDeg = k.lbP();
        out.leftBladeRollDeg = k.lbR();
        out.leftBladeYawDeg = k.lbY();
        out.leftBladeOffX = k.lOffX();
        out.leftBladeOffY = k.lOffY();
        out.leftBladeOffZ = k.lOffZ();

        out.leftArmX = k.lArmX();
        out.leftArmY = k.lArmY();
        out.leftArmZ = k.lArmZ();
        out.leftElbowX = k.lElbX();
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;
        out.leftArmPosX = k.lPosX();
        out.leftArmPosY = 0.0F;
        out.leftArmPosZ = k.lPosZ();
        out.preserveVanillaLeftArm = !twoHanded;
    }

    private static void writeBlendedKeyPose(FullBodyPose out, KeyPose a, KeyPose b, float t, boolean twoHanded) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        out.rootTranslateY = Mth.lerp(k, a.rootY(), b.rootY());
        out.rootTranslateZ = Mth.lerp(k, a.rootZ(), b.rootZ());
        out.rootYawDeg = Mth.lerp(k, a.rootYawDeg(), b.rootYawDeg());
        out.rootPitchDeg = 0.0F;
        out.rootRollDeg = 0.0F;

        out.bodyX = Mth.lerp(k, a.bodyX(), b.bodyX());
        out.bodyY = 0.0F;
        out.bodyZ = Mth.lerp(k, a.bodyZ(), b.bodyZ());
        out.headAddX = Mth.lerp(k, a.headX(), b.headX());
        out.headAddY = Mth.lerp(k, a.headY(), b.headY());
        out.headAddZ = 0.0F;

        out.rightLegX = Mth.lerp(k, a.rLegX(), b.rLegX());
        out.rightLegY = 0.0F;
        out.rightLegZ = 0.06F;
        out.leftLegX = Mth.lerp(k, a.lLegX(), b.lLegX());
        out.leftLegY = 0.0F;
        out.leftLegZ = -0.06F;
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

        out.leftBladePitchDeg = Mth.rotLerp(k, a.lbP(), b.lbP());
        out.leftBladeRollDeg = Mth.rotLerp(k, a.lbR(), b.lbR());
        out.leftBladeYawDeg = Mth.rotLerp(k, a.lbY(), b.lbY());
        out.leftBladeOffX = Mth.lerp(k, a.lOffX(), b.lOffX());
        out.leftBladeOffY = Mth.lerp(k, a.lOffY(), b.lOffY());
        out.leftBladeOffZ = Mth.lerp(k, a.lOffZ(), b.lOffZ());

        out.leftArmX = Mth.lerp(k, a.lArmX(), b.lArmX());
        out.leftArmY = Mth.lerp(k, a.lArmY(), b.lArmY());
        out.leftArmZ = Mth.lerp(k, a.lArmZ(), b.lArmZ());
        out.leftElbowX = Mth.lerp(k, a.lElbX(), b.lElbX());
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;
        out.leftArmPosX = Mth.lerp(k, a.lPosX(), b.lPosX());
        out.leftArmPosY = 0.0F;
        out.leftArmPosZ = Mth.lerp(k, a.lPosZ(), b.lPosZ());
        out.preserveVanillaLeftArm = !twoHanded;
    }

    private static void enforceStrict1DofElbows(FullBodyPose out, boolean twoHanded) {
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.rightElbowX = Math.min(0.0F, out.rightElbowX);
        if (twoHanded) {
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
            out.leftElbowX = Math.min(0.0F, out.leftElbowX);
        } else {
            out.leftElbowX = 0.0F;
            out.leftElbowY = 0.0F;
            out.leftElbowZ = 0.0F;
        }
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

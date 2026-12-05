package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.DualBladeTrailRenderer;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Hệ thống Rig Animation Toàn Thân 5 Nhịp Cực Rõ Nét (`DualBladeAnimManager`
 * v2):
 * - Mỗi nhịp kéo dài `11.5–14.0` tick có 3 pha rõ ràng:
 * + `0% -> 40%`: Bùng nổ cực nhanh tới biên độ lớn (`35°–42°` đổ người, xoay
 * vai `±75°`, sải tay vắt chéo tối đa, thế chân tấn/đá rõ nét).
 * + `40% -> 80%`: Giữ dáng (`Pose Hold` ~4–5 tick) để mắt người chơi thấy rõ
 * mồn một dáng kiếm sĩ ở góc nhìn F5!
 * + `80% -> 100%`: Thu mượt về thế thủ song đao (hoặc tự cross-fade nối đà nếu
 * đánh tiếp ở tick 8).
 * - Chuỗi 5 Nhịp phân biệt cực rõ bằng mắt thường:
 * 1. `COMBO_1` (11.5t): Đổ người bước lướt chém chéo rộng Tay Phải (Phải trên
 * -> Trái dưới).
 * 2. `COMBO_2` (11.5t): Xoay bật hông chém hất ngược Tay Trái (Trái dưới ->
 * Phải trên).
 * 3. `COMBO_3` (12.5t): 2 tay quét đồng thời 2 vòng cung chéo ngược chiều
 * (*Ancient Sculk Twinblade*).
 * 4. `COMBO_4` (14.0t): Hạ trọng tâm XOAY TRÒN TOÀN THÂN `360°` cực rõ + AOE
 * 3.5 block.
 * 5. `COMBO_5` (13.5t): Finisher — Bật nhảy nhẹ xoắn thân rồi vung chéo cả 2
 * đao bổ chữ X mạnh xuống!
 * - Đòn phụ: `SPRINT_THRUST` (11.0t), `AIR_SLASH` (11.5t) + `SKILL_DASH` (9.0t
 * cắt ngang khi tiếp đất).
 */
public final class DualBladeAnimManager {
    private static final float STANCE_BLEND_OUT = 0.20F; // ~5 ticks trả mượt sạch về vanilla
    private static final float SPRINT_BLEND_IN = 0.25F; // ~4 ticks vào mượt tư thế chạy Sát Thủ
    private static final float SPRINT_BLEND_OUT = 0.20F; // ~5 ticks thu mượt về thế thủ Dual Reverse-V

    // =========================================================================
    // CHỐT CỨNG v13: DUAL BLADE (Dual Reverse-V Warrior, Clean Renderer scale
    // 0.92F,
    // Local Grip Offset +0.125F, Khóa khuỷu 1 trục elbowY = 0, elbowZ = 0, 0%
    // Jitter!)
    // =========================================================================
    private static final float GRIP_OFF_Y = 0.125F;

    private static final float IDLE_R_ARM_X = -32.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_R_ARM_Y = -28.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_R_ARM_Z = 24.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_R_ELB_X = -65.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_R_BLADE_P = 154.42F;
    private static final float IDLE_R_BLADE_R = -15.51F;
    private static final float IDLE_R_BLADE_Y = -171.51F;

    private static final float IDLE_L_ARM_X = -18.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_L_ARM_Y = 24.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_L_ARM_Z = -26.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_L_ELB_X = -55.0F * Mth.DEG_TO_RAD;
    private static final float IDLE_L_BLADE_P = 173.63F;
    private static final float IDLE_L_BLADE_R = 9.30F;
    private static final float IDLE_L_BLADE_Y = 166.41F;

    // ASSASSIN SPRINT (`torsoPitch=+24°`, `rootY=-1.6px`, `headPitch=-20°`,
    // `ArmX=+28°, ArmZ=±22°, ElbowX=-22°`, 2 dao xuôi thẳng ra sau theo gió!)
    private static final float SPRINT_R_ARM_X = 28.0F * Mth.DEG_TO_RAD;
    private static final float SPRINT_R_ARM_Y = -8.0F * Mth.DEG_TO_RAD;
    private static final float SPRINT_R_ARM_Z = 22.0F * Mth.DEG_TO_RAD;
    private static final float SPRINT_L_ARM_X = 28.0F * Mth.DEG_TO_RAD;
    private static final float SPRINT_L_ARM_Y = 8.0F * Mth.DEG_TO_RAD;
    private static final float SPRINT_L_ARM_Z = -22.0F * Mth.DEG_TO_RAD;
    private static final float SPRINT_ELB_X = -22.0F * Mth.DEG_TO_RAD;

    private static final float SPRINT_RIGHT_BLADE_PITCH = -158.02F;
    private static final float SPRINT_RIGHT_BLADE_ROLL = -0.80F;
    private static final float SPRINT_RIGHT_BLADE_YAW = 170.99F;
    private static final float SPRINT_LEFT_BLADE_PITCH = -158.02F;
    private static final float SPRINT_LEFT_BLADE_ROLL = 0.80F;
    private static final float SPRINT_LEFT_BLADE_YAW = -170.99F;

    private static final Map<Integer, DualBladeAnimState> STATES = new HashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private DualBladeAnimManager() {
    }

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isDualWieldReady(Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.DUAL_KNIFE)
                && player.getOffhandItem().isEmpty()
                && !player.isFallFlying()
                && !player.isSwimming()
                && !player.isSleeping()
                && !player.isAutoSpinAttack();
    }

    /**
     * Kiểm tra người chơi có đang đánh bằng Dual Blade hay không (để
     * HumanoidModelMixin tắt hẳn vanilla swing!).
     */
    public static boolean isDualBladeAttacking(Player player) {
        if (!isDualWieldReady(player)) {
            return false;
        }
        DualBladeAnimState st = STATES.get(player.getId());
        return st != null && st.attacking;
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null ? st.lastComputedPose : null;
    }

    public static void clearAll() {
        STATES.clear();
        DualBladeTrailRenderer.clear();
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
            boolean ready = isDualWieldReady(player);
            DualBladeAnimState st = STATES.get(player.getId());
            if (!ready && st == null) {
                continue;
            }
            if (st == null) {
                st = new DualBladeAnimState();
                st.wasOnGround = player.onGround();
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.prevStanceBlend = st.stanceBlend;
            st.prevSprintBlend = st.sprintBlend;

            if (ready) {
                // Zero-Jitter Standard: khóa tức thì stance = 1.0F ngay trên frame 0!
                st.stanceBlend = 1.0F;
                st.prevStanceBlend = 1.0F;
                boolean movingFast = player.walkAnimation.speed() > 0.22F
                        || player.getDeltaMovement().horizontalDistanceSqr() > 0.008;
                boolean sprintingNow = !player.isCrouching() && player.isSprinting() && movingFast;
                if (sprintingNow) {
                    st.sprintGraceUntilTick = clientTick + 6L;
                }
                boolean sprintActive = !player.isCrouching() && (sprintingNow
                        || (clientTick <= st.sprintGraceUntilTick && movingFast));
                if (sprintActive) {
                    st.sprintBlend = Math.min(1.0F, st.sprintBlend + SPRINT_BLEND_IN);
                } else {
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);
                }
                // Tự động nối nhịp cắt ngang gọn khi tiếp đất ngay sau AIR_SLASH
                if (!st.wasOnGround && player.onGround() && clientTick <= st.pendingAirLandingUntilTick) {
                    st.pendingAirLandingUntilTick = -1000L;
                    startMove(st, player, DualBladeMoveType.SKILL_DASH, DualBladeMoveType.SKILL_DASH.baseDisplayTicks,
                            st.animSpeedMult, player.getYRot(), st.powerTier);
                }
            } else {
                var main = player.getMainHandItem();
                if (main.is(ModItems.TOGETSU) || main.is(ModItems.EXCALIBUR)
                        || main.is(ModItems.SEA_TRIDENT) || main.is(ModItems.MURAMASA)
                        || main.is(ModItems.CRIMSON_POLEARM) || main.is(ModItems.NIGHT_SKY_BLADE)) {
                    st.stanceBlend = 0.0F;
                    st.prevStanceBlend = 0.0F;
                    st.sprintBlend = 0.0F;
                    st.prevSprintBlend = 0.0F;
                    st.lastComputedPose.reset();
                } else {
                    st.stanceBlend = Math.max(0.0F, st.stanceBlend - STANCE_BLEND_OUT);
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);
                }
                st.attacking = false;
                st.hasTransitionFrom = false;
                st.pendingAirLandingUntilTick = -1000L;
            }
            st.wasOnGround = player.onGround();

            if (st.attacking && (clientTick - st.startTick) >= st.durationTicks + 1.5F) {
                st.attacking = false;
                st.hasTransitionFrom = false;
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.entrySet().removeIf(e -> {
                DualBladeAnimState s = e.getValue();
                return (clientTick - s.lastSeenTick) > 60L
                        || (s.stanceBlend <= 0.001F && s.prevStanceBlend <= 0.001F && !s.attacking);
            });
        }
    }

    public static void onComboPacket(ClientLevel level, DualBladeComboPayload payload) {
        DualBladeAnimState st = STATES.computeIfAbsent(payload.playerId(), id -> new DualBladeAnimState());
        st.lastSeenTick = clientTick;
        DualBladeMoveType move = payload.moveType();

        if (payload.hitConnected()) {
            DualBladeTrailRenderer.spawnImpactSparks(
                    new Vec3(payload.hitX(), payload.hitY(), payload.hitZ()), clientTick);
        }

        boolean recentSameOptimistic = st.attacking
                && st.moveType == move
                && (clientTick - st.startTick) <= 2L;

        Entity ent = level.getEntity(payload.playerId());
        if (!recentSameOptimistic) {
            startMove(st, ent instanceof Player p ? p : null, move,
                    payload.durationTicks(), payload.animSpeedMult(), payload.attackYaw(), payload.powerTier());
        } else {
            st.durationTicks = Mth.clamp(payload.durationTicks(), 4.5F, 15.5F);
            st.animSpeedMult = Mth.clamp(payload.animSpeedMult(), 0.5F, 2.5F);
            st.powerTier = payload.powerTier();
        }
    }

    public static void triggerLocalOptimistic(LocalPlayer player, DualBladeMoveType move,
            float durationTicks, float speedMult) {
        DualBladeAnimState st = STATES.computeIfAbsent(player.getId(), id -> new DualBladeAnimState());
        st.lastSeenTick = clientTick;
        startMove(st, player, move, durationTicks, speedMult, player.getYRot(), st.powerTier);
    }

    private static void startMove(DualBladeAnimState st, @Nullable Player player, DualBladeMoveType move,
            float durationTicks, float animSpeedMult, float attackYaw, int powerTier) {
        boolean chained = st.attacking && (clientTick - st.startTick) < st.durationTicks + 4.5F;
        if (chained) {
            st.blendFromPose.copyFrom(st.lastComputedPose);
            st.hasTransitionFrom = true;
        } else {
            st.hasTransitionFrom = false;
        }
        st.attacking = true;
        st.moveType = move;
        st.startTick = clientTick;
        st.durationTicks = Mth.clamp(durationTicks, 4.5F, 15.5F);
        st.animSpeedMult = Mth.clamp(animSpeedMult, 0.5F, 2.5F);
        st.attackYaw = attackYaw;
        st.powerTier = powerTier;

        if (move == DualBladeMoveType.AIR_SLASH) {
            st.pendingAirLandingUntilTick = clientTick + 16L;
        } else if (move != DualBladeMoveType.SKILL_DASH) {
            st.pendingAirLandingUntilTick = -1000L;
        }

        if (player != null && move != DualBladeMoveType.FLASH_DASH_CHARGE
                && move != DualBladeMoveType.FLASH_DASH_LAUNCH) {
            DualBladeTrailRenderer.spawnMoveTrail(
                    player.getId(),
                    player.position().add(0.0, player.getBbHeight() * 0.54, 0.0),
                    attackYaw,
                    player.getXRot(),
                    move,
                    st.durationTicks,
                    powerTier,
                    clientTick);
        }
    }

    public static float getAttackProgress(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null || !st.isAttackActive(clientTick, partialTick)) {
            return 0.0F;
        }
        return st.getAttackAlpha(clientTick, partialTick);
    }

    public static DualBladeMoveType getMoveType(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null ? st.moveType : DualBladeMoveType.COMBO_1;
    }

    /**
     * Hệ số mượt [0..1] của tư thế chạy Naruto Shinobi (dùng đồng bộ cả F5 lẫn góc
     * nhìn Thứ 1).
     */
    public static float getSprintBlend(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) {
            return 0.0F;
        }
        float s = st.getSprintBlend(partialTick) * st.getStanceBlend(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        DualBladeAnimState st = STATES.get(player.getId());
        if (st == null) {
            if (!isDualWieldReady(player)) {
                return null;
            }
            st = new DualBladeAnimState();
            st.wasOnGround = player.onGround();
            st.stanceBlend = 1.0F;
            st.prevStanceBlend = 1.0F;
            st.lastSeenTick = clientTick;
            STATES.put(player.getId(), st);
        } else if (isDualWieldReady(player)) {
            st.stanceBlend = 1.0F;
            st.prevStanceBlend = 1.0F;
        }
        float stance = st.getStanceBlend(partialTick);
        if (stance <= 0.001F) {
            st.lastComputedPose.reset();
            return null;
        }
        float smoothStance = stance * stance * (3.0F - 2.0F * stance);

        FullBodyPose pose = st.reusablePose;
        pose.reset();

        // --- A. CHỐT CỨNG v13 DUAL BLADE (Dual Reverse-V Warrior, scale 0.92F, offY
        // +0.125F, 1-DOF Elbows, 0% Jitter!) ---
        float walkSpeed = player.walkAnimation.speed(partialTick);
        float moveWeight = Mth.clamp(walkSpeed * 1.35F, 0.0F, 1.0F);
        float crouchScale = player.isCrouching() ? 0.55F : 1.0F;
        float rawSprint = st.getSprintBlend(partialTick);
        float sprint = rawSprint * rawSprint * (3.0F - 2.0F * rawSprint);

        float rootYaw = -6.0F * (1.0F - moveWeight * 0.45F);
        pose.rootYawDeg = rootYaw * smoothStance;
        pose.rootPitchDeg = 0.0F;
        pose.rootTranslateY = (-0.0875F * crouchScale) * smoothStance;
        pose.bodyX = (12.0F * Mth.DEG_TO_RAD * crouchScale) * smoothStance;
        pose.bodyY = (-8.0F * Mth.DEG_TO_RAD * (1.0F - moveWeight * 0.50F)) * smoothStance;
        pose.headAddX = (-10.0F * Mth.DEG_TO_RAD * crouchScale) * smoothStance;
        pose.headAddY = (rootYaw * Mth.DEG_TO_RAD) * smoothStance;

        pose.rightArmX = IDLE_R_ARM_X;
        pose.rightArmY = IDLE_R_ARM_Y;
        pose.rightArmZ = IDLE_R_ARM_Z;
        pose.rightElbowX = IDLE_R_ELB_X;
        pose.rightElbowY = 0.0F;
        pose.rightElbowZ = 0.0F;

        pose.leftArmX = IDLE_L_ARM_X;
        pose.leftArmY = IDLE_L_ARM_Y;
        pose.leftArmZ = IDLE_L_ARM_Z;
        pose.leftElbowX = IDLE_L_ELB_X;
        pose.leftElbowY = 0.0F;
        pose.leftElbowZ = 0.0F;

        pose.elbowWeight = smoothStance;
        pose.armWeight = smoothStance;
        pose.rightBladeOffY = GRIP_OFF_Y * smoothStance;
        pose.leftBladeOffY = GRIP_OFF_Y * smoothStance;

        pose.rightBladePitchDeg = IDLE_R_BLADE_P;
        pose.rightBladeRollDeg = IDLE_R_BLADE_R;
        pose.rightBladeYawDeg = IDLE_R_BLADE_Y;

        pose.leftBladePitchDeg = IDLE_L_BLADE_P;
        pose.leftBladeRollDeg = IDLE_L_BLADE_R;
        pose.leftBladeYawDeg = IDLE_L_BLADE_Y;

        float idleLeg = Mth.clamp(1.0F - moveWeight * 1.20F, 0.0F, 1.0F) * (1.0F - sprint) * smoothStance;
        pose.rightLegX = -18.0F * Mth.DEG_TO_RAD * idleLeg;
        pose.rightLegY = 15.0F * Mth.DEG_TO_RAD * idleLeg;
        pose.rightLegZ = 14.0F * Mth.DEG_TO_RAD * idleLeg;
        pose.leftLegX = 16.0F * Mth.DEG_TO_RAD * idleLeg;
        pose.leftLegY = -15.0F * Mth.DEG_TO_RAD * idleLeg;
        pose.leftLegZ = -14.0F * Mth.DEG_TO_RAD * idleLeg;
        pose.legWeight = idleLeg;

        // --- A2. ASSASSIN SPRINT (`torsoPitch=+24°`, `rootY=-1.6px`, `headPitch=-20°`,
        // `ArmX=+28°, ArmZ=±22°, ElbX=-22°`) ---
        if (sprint > 0.001F) {
            pose.rootYawDeg = Mth.lerp(sprint, pose.rootYawDeg, 0.0F);
            pose.rootPitchDeg = 0.0F;
            pose.rootTranslateY = Mth.lerp(sprint, pose.rootTranslateY, -0.10F * smoothStance);
            pose.bodyX = Mth.lerp(sprint, pose.bodyX, 24.0F * Mth.DEG_TO_RAD * smoothStance);
            pose.bodyY = Mth.lerp(sprint, pose.bodyY, 0.0F);
            pose.headAddX = Mth.lerp(sprint, pose.headAddX, -20.0F * Mth.DEG_TO_RAD * smoothStance);
            pose.headAddY = Mth.lerp(sprint, pose.headAddY, 0.0F);

            pose.rightArmX = Mth.lerp(sprint, pose.rightArmX, SPRINT_R_ARM_X);
            pose.rightArmY = Mth.lerp(sprint, pose.rightArmY, SPRINT_R_ARM_Y);
            pose.rightArmZ = Mth.lerp(sprint, pose.rightArmZ, SPRINT_R_ARM_Z);
            pose.rightElbowX = Mth.lerp(sprint, pose.rightElbowX, SPRINT_ELB_X);

            pose.leftArmX = Mth.lerp(sprint, pose.leftArmX, SPRINT_L_ARM_X);
            pose.leftArmY = Mth.lerp(sprint, pose.leftArmY, SPRINT_L_ARM_Y);
            pose.leftArmZ = Mth.lerp(sprint, pose.leftArmZ, SPRINT_L_ARM_Z);
            pose.leftElbowX = Mth.lerp(sprint, pose.leftElbowX, SPRINT_ELB_X);

            pose.rightBladePitchDeg = Mth.rotLerp(sprint, pose.rightBladePitchDeg, SPRINT_RIGHT_BLADE_PITCH);
            pose.rightBladeRollDeg = Mth.rotLerp(sprint, pose.rightBladeRollDeg, SPRINT_RIGHT_BLADE_ROLL);
            pose.rightBladeYawDeg = Mth.rotLerp(sprint, pose.rightBladeYawDeg, SPRINT_RIGHT_BLADE_YAW);

            pose.leftBladePitchDeg = Mth.rotLerp(sprint, pose.leftBladePitchDeg, SPRINT_LEFT_BLADE_PITCH);
            pose.leftBladeRollDeg = Mth.rotLerp(sprint, pose.leftBladeRollDeg, SPRINT_LEFT_BLADE_ROLL);
            pose.leftBladeYawDeg = Mth.rotLerp(sprint, pose.leftBladeYawDeg, SPRINT_LEFT_BLADE_YAW);
        }

        // --- B. ASSASSIN 3-HIT COMBO + ĐÒN PHỤ (1-DOF Elbows, Grip +0.125F, 0%
        // Jitter!) ---
        if (!st.isAttackActive(clientTick, partialTick)) {
            st.lastComputedPose.copyFrom(pose);
            return pose;
        }

        st.idleStancePose.copyFrom(pose);

        float alpha = st.getAttackAlpha(clientTick, partialTick);
        float sweep = DualBladeAnimState.poseHoldSweep(alpha);
        float w = smoothStance;
        float runDamp = 1.0F - moveWeight * 0.45F;

        pose.isAttacking = true;
        pose.armWeight = 1.0F;
        pose.elbowWeight = 1.0F;
        pose.rightElbowY = pose.rightElbowZ = 0.0F;
        pose.leftElbowY = pose.leftElbowZ = 0.0F;
        pose.rightBladeOffY = GRIP_OFF_Y;
        pose.leftBladeOffY = GRIP_OFF_Y;
        pose.legWeight = w * Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
        pose.rightBladePitchDeg = 0.0F;
        pose.rightBladeRollDeg = 0.0F;
        pose.rightBladeYawDeg = 0.0F;
        pose.leftBladePitchDeg = 0.0F;
        pose.leftBladeRollDeg = 0.0F;
        pose.leftBladeYawDeg = 0.0F;

        switch (st.moveType) {
            case COMBO_1 -> applyHit1AssassinRightSweep(pose, alpha, w, runDamp);
            case COMBO_2 -> applyHit2AssassinLeftRising(pose, alpha, w, runDamp);
            case COMBO_3 -> applyHit3AssassinDualXFinisher(pose, alpha, w, runDamp);
            case COMBO_4 -> applyHit4LowCrouchCyclone360(pose, alpha, w, runDamp, sprint);
            case COMBO_5 -> applyHit5AirborneTwistXRendSlam(pose, alpha, w, runDamp, moveWeight, sprint);
            case SPRINT_THRUST -> applySprintTwinFlashThrust(pose, alpha, w, sprint);
            case AIR_SLASH -> applyAirCrossCut(pose, alpha, w);
            case SKILL_DASH -> applyLandingHorizontalFollowUp(pose, sweep, w, runDamp);
            case FLASH_DASH_CHARGE -> applyFlashDashCharge(pose, alpha, w);
            case FLASH_DASH_LAUNCH -> applyFlashDashLaunch(pose, alpha, w);
            case FLASH_DASH_END -> applyFlashDashEndBrake(pose, alpha, w);
        }

        if (st.moveType != DualBladeMoveType.COMBO_4 && alpha < 0.12F) {
            float enterT = DualBladeAnimState.easeOutCubic(alpha / 0.12F);
            pose.blendFrom(st.hasTransitionFrom ? st.blendFromPose : st.idleStancePose, enterT);
        } else if (alpha > 0.72F && st.moveType != DualBladeMoveType.FLASH_DASH_CHARGE
                && st.moveType != DualBladeMoveType.FLASH_DASH_LAUNCH) {
            float backT = DualBladeAnimState.easeInOutCubic((alpha - 0.72F) / 0.28F);
            pose.blendFrom(st.idleStancePose, 1.0F - backT);
            pose.isAttacking = true;
        }

        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    /**
     * attack_1 (0.32s): Vặn hông Phải -> Trái (`torsoYaw: +14° -> -24°`),
     * tay phải quét chéo ngang tầm ngực (`easeOutExpo`), 1-DOF elbows, 0% camera
     * roll!
     */
    private static void applyHit1AssassinRightSweep(FullBodyPose p, float alpha, float w, float runDamp) {
        float s = easeOutExpo(Mth.clamp(alpha / 0.62F, 0.0F, 1.0F));
        float rootYaw = Mth.lerp(s, -12.0F, 14.0F) * (0.76F + 0.24F * runDamp);
        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = 0.0F;
        p.rootRollDeg = 0.0F;
        p.rootTranslateY = (-0.08F * runDamp) * w;

        p.bodyX = (14.0F * Mth.DEG_TO_RAD) * w;
        p.bodyY = (Mth.lerp(s, 14.0F, -24.0F) * Mth.DEG_TO_RAD) * w;
        p.bodyZ = 0.0F;
        p.headAddX = (-10.0F * Mth.DEG_TO_RAD) * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F) * w;

        p.rightArmX = Mth.lerp(s, -82.0F, -56.0F) * Mth.DEG_TO_RAD * w;
        p.rightArmY = Mth.lerp(s, 28.0F, -42.0F) * Mth.DEG_TO_RAD * w;
        p.rightArmZ = Mth.lerp(s, 34.0F, -14.0F) * Mth.DEG_TO_RAD * w;
        p.rightElbowX = Mth.lerp(s, -40.0F, -28.0F) * Mth.DEG_TO_RAD * w;

        p.leftArmX = (-18.0F * Mth.DEG_TO_RAD) * w;
        p.leftArmY = (22.0F * Mth.DEG_TO_RAD) * w;
        p.leftArmZ = (-26.0F * Mth.DEG_TO_RAD) * w;
        p.leftElbowX = (-52.0F * Mth.DEG_TO_RAD) * w;

        p.rightLegX = Mth.lerp(s, 14.0F, -24.0F) * Mth.DEG_TO_RAD * w;
        p.rightLegY = (10.0F * Mth.DEG_TO_RAD) * w;
        p.rightLegZ = (12.0F * Mth.DEG_TO_RAD) * w;
        p.leftLegX = Mth.lerp(s, -14.0F, 26.0F) * Mth.DEG_TO_RAD * w;
        p.leftLegY = (-10.0F * Mth.DEG_TO_RAD) * w;
        p.leftLegZ = (-12.0F * Mth.DEG_TO_RAD) * w;

        p.rightBladePitchDeg = Mth.rotLerp(s, IDLE_R_BLADE_P, -103.66F);
        p.rightBladeRollDeg = Mth.rotLerp(s, IDLE_R_BLADE_R, -2.08F);
        p.rightBladeYawDeg = Mth.rotLerp(s, IDLE_R_BLADE_Y, 62.61F);
        p.leftBladePitchDeg = -172.93F;
        p.leftBladeRollDeg = 17.10F;
        p.leftBladeYawDeg = -177.92F;
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * attack_2 (0.32s): Bật vai trái (`torsoYaw: +22°`), tay trái hất vòng cung
     * Dưới-Trái -> Trên-Phải (`easeOutExpo`), 1-DOF elbows, 0% camera roll!
     */
    private static void applyHit2AssassinLeftRising(FullBodyPose p, float alpha, float w, float runDamp) {
        float s = easeOutExpo(Mth.clamp(alpha / 0.62F, 0.0F, 1.0F));
        float rootYaw = Mth.lerp(s, 14.0F, -14.0F) * (0.76F + 0.24F * runDamp);
        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = 0.0F;
        p.rootRollDeg = 0.0F;
        p.rootTranslateY = (-0.08F * runDamp) * w;

        p.bodyX = (12.0F * Mth.DEG_TO_RAD) * w;
        p.bodyY = (Mth.lerp(s, -16.0F, 22.0F) * Mth.DEG_TO_RAD) * w;
        p.bodyZ = 0.0F;
        p.headAddX = (-10.0F * Mth.DEG_TO_RAD) * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F) * w;

        p.leftArmX = Mth.lerp(s, -24.0F, -92.0F) * Mth.DEG_TO_RAD * w;
        p.leftArmY = Mth.lerp(s, -34.0F, 40.0F) * Mth.DEG_TO_RAD * w;
        p.leftArmZ = Mth.lerp(s, -36.0F, 12.0F) * Mth.DEG_TO_RAD * w;
        p.leftElbowX = Mth.lerp(s, -46.0F, -24.0F) * Mth.DEG_TO_RAD * w;

        p.rightArmX = (-28.0F * Mth.DEG_TO_RAD) * w;
        p.rightArmY = (-24.0F * Mth.DEG_TO_RAD) * w;
        p.rightArmZ = (24.0F * Mth.DEG_TO_RAD) * w;
        p.rightElbowX = (-58.0F * Mth.DEG_TO_RAD) * w;

        p.rightLegX = Mth.lerp(s, -18.0F, 24.0F) * Mth.DEG_TO_RAD * w;
        p.rightLegY = (10.0F * Mth.DEG_TO_RAD) * w;
        p.rightLegZ = (12.0F * Mth.DEG_TO_RAD) * w;
        p.leftLegX = Mth.lerp(s, 18.0F, -26.0F) * Mth.DEG_TO_RAD * w;
        p.leftLegY = (-10.0F * Mth.DEG_TO_RAD) * w;
        p.leftLegZ = (-12.0F * Mth.DEG_TO_RAD) * w;

        p.leftBladePitchDeg = Mth.rotLerp(s, IDLE_L_BLADE_P, -93.08F);
        p.leftBladeRollDeg = Mth.rotLerp(s, IDLE_L_BLADE_R, -7.12F);
        p.leftBladeYawDeg = Mth.rotLerp(s, IDLE_L_BLADE_Y, -0.94F);
        p.rightBladePitchDeg = 169.53F;
        p.rightBladeRollDeg = -18.42F;
        p.rightBladeYawDeg = -179.59F;
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * attack_3 (0.40s — Dual X-Convergence Finisher): Hạ trọng tâm -2.0px
     * (-0.125F),
     * lao tới chém chéo chữ X trước ngực (cổ tay tách >= 3.2px!), thu mượt về Idle,
     * 0% camera roll!
     */
    private static void applyHit3AssassinDualXFinisher(FullBodyPose p, float alpha, float w, float runDamp) {
        float s = easeOutExpo(Mth.clamp((alpha - 0.14F) / 0.44F, 0.0F, 1.0F));
        p.rootYawDeg = 0.0F;
        p.rootPitchDeg = 0.0F;
        p.rootRollDeg = 0.0F;
        p.rootTranslateY = (Mth.lerp(s, -0.06F, -0.125F) * runDamp) * w;

        p.bodyX = (Mth.lerp(s, 8.0F, 18.0F) * Mth.DEG_TO_RAD) * w;
        p.bodyY = 0.0F;
        p.bodyZ = 0.0F;
        p.headAddX = (Mth.lerp(s, -6.0F, -14.0F) * Mth.DEG_TO_RAD) * w;
        p.headAddY = 0.0F;

        p.rightArmX = Mth.lerp(s, -46.0F, -68.0F) * Mth.DEG_TO_RAD * w;
        p.rightArmY = Mth.lerp(s, 42.0F, -18.0F) * Mth.DEG_TO_RAD * w;
        p.rightArmZ = Mth.lerp(s, 36.0F, 8.0F) * Mth.DEG_TO_RAD * w;
        p.rightElbowX = Mth.lerp(s, -34.0F, -28.0F) * Mth.DEG_TO_RAD * w;

        p.leftArmX = Mth.lerp(s, -46.0F, -68.0F) * Mth.DEG_TO_RAD * w;
        p.leftArmY = Mth.lerp(s, -42.0F, 18.0F) * Mth.DEG_TO_RAD * w;
        p.leftArmZ = Mth.lerp(s, -36.0F, -8.0F) * Mth.DEG_TO_RAD * w;
        p.leftElbowX = Mth.lerp(s, -34.0F, -28.0F) * Mth.DEG_TO_RAD * w;

        p.rightLegX = Mth.lerp(s, -10.0F, -26.0F) * Mth.DEG_TO_RAD * w;
        p.rightLegZ = (14.0F * Mth.DEG_TO_RAD) * w;
        p.leftLegX = Mth.lerp(s, 10.0F, 28.0F) * Mth.DEG_TO_RAD * w;
        p.leftLegZ = (-14.0F * Mth.DEG_TO_RAD) * w;

        p.rightBladePitchDeg = Mth.rotLerp(s, IDLE_R_BLADE_P, -120.47F);
        p.rightBladeRollDeg = Mth.rotLerp(s, IDLE_R_BLADE_R, 28.08F);
        p.rightBladeYawDeg = Mth.rotLerp(s, IDLE_R_BLADE_Y, 137.68F);

        p.leftBladePitchDeg = Mth.rotLerp(s, IDLE_L_BLADE_P, -120.47F);
        p.leftBladeRollDeg = Mth.rotLerp(s, IDLE_L_BLADE_R, -28.08F);
        p.leftBladeYawDeg = Mth.rotLerp(s, IDLE_L_BLADE_Y, -137.68F);
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * Nhịp 4 (`14.0t` — `360°` Shinobi Cyclone Spin-Sweep): Xoay tròn 360° liền
     * mạch ngay trên đà chạy Naruto!
     */
    private static void applyHit4LowCrouchCyclone360(FullBodyPose p, float alpha, float w, float runDamp,
            float naruto) {
        float spin = DualBladeAnimState.cyclone360Spin(alpha);
        float env = DualBladeAnimState.poseHoldEnvelope(alpha);
        p.rootYawDeg = (360.0F * spin) * w;
        p.rootPitchDeg = Mth.lerp(naruto, (-18.0F * runDamp - 6.0F) * env, -22.0F) * w;
        p.rootRollDeg = (-10.0F * Mth.sin(spin * Mth.TWO_PI) * runDamp * env) * w;
        p.rootTranslateY = Mth.lerp(naruto, -0.14F * runDamp * env, -0.09F) * w;

        p.bodyX = Mth.lerp(naruto, (0.18F * runDamp + 0.06F) * env, 0.14F) * w;
        p.bodyY = (0.18F * env) * w;
        p.bodyZ = 0.0F;
        p.headAddX = Mth.lerp(naruto, (0.20F * runDamp + 0.06F) * env, -0.20F) * w;
        p.headAddY = 0.0F;

        p.rightArmX = -1.44F * w;
        p.leftArmX = -1.30F * w;
        p.rightArmZ = 1.48F * w;
        p.leftArmZ = -1.42F * w;
        p.rightArmY = -0.20F * w;
        p.leftArmY = 0.30F * w;

        p.rightLegX = -0.64F * w;
        p.leftLegX = 0.62F * w;
        p.rightLegZ = 0.28F * w;
        p.leftLegZ = -0.28F * w;

        p.rightBladePitchDeg = -70.0F * w;
        p.rightBladeRollDeg = 84.0F * w;
        p.leftBladePitchDeg = -70.0F * w;
        p.leftBladeRollDeg = -84.0F * w;
        p.leftBladeYawDeg = 0.0F;
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * Nhịp 5 Finisher (`13.5t` — Airborne Asymmetric X-Rend Slam): đồng bộ liền
     * mạch với đà chạy Sát Thủ!
     */
    private static void applyHit5AirborneTwistXRendSlam(FullBodyPose p, float alpha, float w, float runDamp,
            float moveWeight, float naruto) {
        float leap = Mth.sin(Mth.clamp(alpha / 0.44F, 0.0F, 1.0F) * Mth.PI);
        float windup = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.24F, 0.0F, 1.0F));
        float slam = alpha < 0.22F
                ? 0.0F
                : (alpha < 0.46F
                        ? DualBladeAnimState.easeOutQuart((alpha - 0.22F) / 0.24F)
                        : 1.0F);

        p.rootTranslateY = (0.22F * leap - Mth.lerp(naruto, 0.12F * runDamp, 0.08F) * slam) * w;
        p.rootYawDeg = Mth.lerp(slam, -34.0F, 18.0F) * (0.72F + 0.28F * runDamp) * w;
        p.rootPitchDeg = (Mth.lerp(naruto, 10.0F, -10.0F) * leap * (1.0F - slam)
                - Mth.lerp(naruto, 20.0F * runDamp + 6.0F, 24.0F) * slam) * w;
        p.rootRollDeg = (-20.0F * leap * (1.0F - slam * 0.55F)) * w;

        p.bodyX = Mth.lerp(naruto, -0.10F * leap + (0.20F * runDamp + 0.06F) * slam, 0.14F) * w;
        p.bodyY = Mth.lerp(slam, -0.28F, 0.14F) * w;
        p.bodyZ = (-0.12F * leap) * w;
        p.headAddX = Mth.lerp(naruto, 0.20F * slam, -0.22F) * w;

        float rightArmX = Mth.lerp(slam, -2.65F * windup, -0.58F);
        float leftArmX = Mth.lerp(slam, -2.20F * windup, -0.92F);
        float armZ = Mth.lerp(slam, 0.90F * windup, -0.40F);
        float armY = Mth.lerp(slam, -0.30F * windup, 1.10F);
        p.rightArmX = rightArmX * w;
        p.leftArmX = leftArmX * w;
        p.rightArmZ = armZ * w;
        p.leftArmZ = -armZ * w;
        p.rightArmY = armY * w;
        p.leftArmY = -armY * w;
        p.rightElbowX = -24.0F * Mth.DEG_TO_RAD;
        p.leftElbowX = -24.0F * Mth.DEG_TO_RAD;

        p.legWeight = w * Math.max(leap * 0.80F, Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - naruto));
        p.leftLegX = Mth.lerp(slam, -1.18F * leap, 0.68F) * w;
        p.rightLegX = Mth.lerp(slam, 0.45F * leap, -0.66F) * w;
        p.rightLegZ = 0.20F * w;
        p.leftLegZ = -0.20F * w;

        p.rightBladePitchDeg = (-54.0F * slam) * w;
        p.rightBladeRollDeg = (48.0F * slam) * w;
        p.leftBladePitchDeg = (-54.0F * slam) * w;
        p.leftBladeRollDeg = (-48.0F * slam) * w;
        p.leftBladeYawDeg = 0.0F;
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * Sprint Opening Slash (`11.0t`): Vung bật từ tư thế Assassin Sprint ra chém
     * chéo 2 tay!
     */
    private static void applySprintTwinFlashThrust(FullBodyPose p, float alpha, float w, float naruto) {
        float whipR = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.36F, 0.0F, 1.0F));
        float whipL = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.14F) / 0.38F, 0.0F, 1.0F));

        p.rootPitchDeg = 0.0F;
        p.rootYawDeg = (Mth.lerp(whipR, -20.0F, 18.0F) - Mth.lerp(whipL, 0.0F, 26.0F)) * w;
        p.rootRollDeg = 0.0F;
        p.rootTranslateY = -0.10F * w;

        p.bodyX = 24.0F * Mth.DEG_TO_RAD * w;
        p.bodyY = (Mth.lerp(whipR, -0.22F, 0.24F) - 0.28F * whipL) * w;
        p.bodyZ = 0.0F;
        p.headAddX = -20.0F * Mth.DEG_TO_RAD * w;
        p.headAddY = Mth.clamp(p.rootYawDeg * Mth.DEG_TO_RAD, -0.62F, 0.62F);

        p.rightArmX = Mth.lerp(whipR, SPRINT_R_ARM_X * Math.max(0.5F, naruto), -56.0F * Mth.DEG_TO_RAD) * w;
        p.rightArmY = Mth.lerp(whipR, SPRINT_R_ARM_Y, -42.0F * Mth.DEG_TO_RAD) * w;
        p.rightArmZ = Mth.lerp(whipR, SPRINT_R_ARM_Z, -14.0F * Mth.DEG_TO_RAD) * w;
        p.rightElbowX = -26.0F * Mth.DEG_TO_RAD;

        p.leftArmX = Mth.lerp(whipL, SPRINT_L_ARM_X, -92.0F * Mth.DEG_TO_RAD) * w;
        p.leftArmY = Mth.lerp(whipL, SPRINT_L_ARM_Y, 40.0F * Mth.DEG_TO_RAD) * w;
        p.leftArmZ = Mth.lerp(whipL, SPRINT_L_ARM_Z, 12.0F * Mth.DEG_TO_RAD) * w;
        p.leftElbowX = -24.0F * Mth.DEG_TO_RAD;

        p.rightLegX = -0.52F * w;
        p.leftLegX = 0.68F * w;

        p.rightBladePitchDeg = Mth.rotLerp(whipR, SPRINT_RIGHT_BLADE_PITCH, -103.66F) * w;
        p.rightBladeRollDeg = Mth.rotLerp(whipR, SPRINT_RIGHT_BLADE_ROLL, -2.08F) * w;
        p.rightBladeYawDeg = Mth.rotLerp(whipR, SPRINT_RIGHT_BLADE_YAW, 62.61F) * w;

        p.leftBladePitchDeg = Mth.rotLerp(whipL, SPRINT_LEFT_BLADE_PITCH, -93.08F) * w;
        p.leftBladeRollDeg = Mth.rotLerp(whipL, SPRINT_LEFT_BLADE_ROLL, -7.12F) * w;
        p.leftBladeYawDeg = Mth.rotLerp(whipL, SPRINT_LEFT_BLADE_YAW, -0.94F) * w;
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * Jump / Air Attack (`11.5t` — Aerial Cross-Cut): xoay trên không `180°` chém
     * hất chéo 2 tay rõ nét!
     */
    private static void applyAirCrossCut(FullBodyPose p, float alpha, float w) {
        float spin = Mth.clamp(DualBladeAnimState.poseHoldSweep(alpha), 0.0F, 1.0F);
        p.rootYawDeg = (180.0F * spin) * w;
        p.rootPitchDeg = -10.0F * w;
        p.rootRollDeg = 12.0F * w;

        p.bodyX = 0.18F * w;
        p.rightArmX = Mth.lerp(spin, -0.64F, -2.10F) * w;
        p.leftArmX = Mth.lerp(spin, -0.72F, -1.96F) * w;
        p.rightArmZ = 1.12F * w;
        p.leftArmZ = -1.12F * w;
        p.rightArmY = -0.64F * w;
        p.leftArmY = 0.64F * w;
        p.rightElbowX = -24.0F * Mth.DEG_TO_RAD;
        p.leftElbowX = -24.0F * Mth.DEG_TO_RAD;

        p.legWeight = w * 0.90F;
        p.rightLegX = -0.82F * w;
        p.leftLegX = 0.58F * w;

        p.rightBladePitchDeg = -103.66F * w;
        p.rightBladeRollDeg = -2.08F * w;
        p.rightBladeYawDeg = 62.61F * w;
        p.leftBladePitchDeg = -93.08F * w;
        p.leftBladeRollDeg = -7.12F * w;
        p.leftBladeYawDeg = -0.94F * w;
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * Nhịp cắt ngang tự động khi tiếp đất ngay sau AIR_SLASH (`SKILL_DASH`,
     * `9.0t`).
     */
    private static void applyLandingHorizontalFollowUp(FullBodyPose p, float sweep, float w, float runDamp) {
        p.rootYawDeg = Mth.lerp(sweep, -36.0F, 36.0F) * (0.70F + 0.30F * runDamp) * w;
        p.rootPitchDeg = 0.0F;
        p.rootTranslateY = (-0.12F * runDamp) * w;

        p.bodyX = (0.20F * runDamp + 0.06F) * w;
        p.rightArmX = -1.24F * w;
        p.leftArmX = -1.24F * w;
        p.rightArmZ = 1.18F * w;
        p.leftArmZ = -1.18F * w;
        p.rightArmY = Mth.lerp(sweep, -0.76F, 0.96F) * w;
        p.leftArmY = Mth.lerp(sweep, 0.76F, -0.96F) * w;
        p.rightElbowX = -28.0F * Mth.DEG_TO_RAD;
        p.leftElbowX = -28.0F * Mth.DEG_TO_RAD;

        p.rightLegX = -0.58F * w;
        p.leftLegX = 0.66F * w;
        p.rightBladePitchDeg = -120.47F * w;
        p.rightBladeRollDeg = 28.08F * w;
        p.rightBladeYawDeg = 137.68F * w;
        p.leftBladePitchDeg = -120.47F * w;
        p.leftBladeRollDeg = -28.08F * w;
        p.leftBladeYawDeg = -137.68F * w;
        p.firstPersonCameraRollDeg = 0.0F;
    }

    /**
     * Pha 1 Flash Dash (`6.5t`): Vào tư thế chạy thấp nén đà cực ngầu — khuỵu sâu
     * trọng tâm (`-0.34`),
     * đổ chúi người `~48°`: tay phải (Standard Grip) duỗi thẳng ra sau lưng, tay
     * trái (Reverse Grip)
     * hạ thấp sát mạn sườn trái sao cho CẢ 2 MŨI ĐAO CHĨA THẲNG NGƯỢC RA SAU LƯNG
     * song song cực đẹp!
     */
    private static void applyFlashDashCharge(FullBodyPose p, float alpha, float w) {
        float coil = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.45F, 0.0F, 1.0F));
        p.rootTranslateY = (-0.34F * coil) * w;
        p.rootPitchDeg = (-48.0F * coil) * w;
        p.rootYawDeg = (-12.0F * coil) * w;
        p.rootRollDeg = 0.0F;

        p.bodyX = (0.58F * coil) * w;
        p.bodyY = (-0.16F * coil) * w;
        p.bodyZ = 0.0F;
        p.headAddX = (0.52F * coil) * w;
        p.headAddY = (0.14F * coil) * w;

        // Tay phải (cầm thẳng) duỗi thẳng ra sau lưng; tay trái (cầm ngược) ghìm thấp
        // sát mạn sườn trái -> 2 lưỡi cùng vút thẳng về sau!
        p.rightArmX = (1.52F * coil) * w;
        p.leftArmX = (-0.52F * coil) * w;
        p.rightArmY = (-0.18F * coil) * w;
        p.leftArmY = (0.28F * coil) * w;
        p.rightArmZ = (0.42F * coil) * w;
        p.leftArmZ = (-0.58F * coil) * w;

        // Khuỵu gối sâu thế xuất phát lao phóng
        p.rightLegX = (-0.98F * coil) * w;
        p.leftLegX = (1.16F * coil) * w;
        p.rightLegZ = (0.18F * coil) * w;
        p.leftLegZ = (-0.18F * coil) * w;
        p.legWeight = 1.0F;

        // Cả 2 mũi đao Netherite–Kim Cương Xanh chĩa thẳng ngược về sau song song đầy
        // sát khí!
        p.rightBladePitchDeg = 38.0F * coil * w;
        p.rightBladeRollDeg = 18.0F * coil * w;
        p.leftBladePitchDeg = 22.0F * coil * w;
        p.leftBladeRollDeg = -16.0F * coil * w;
        p.fovOffsetDeg = -6.5F * coil * w;
    }

    /**
     * Pha 2 Flash Dash (`7.5t` — 18 Block): Phóng lướt siêu tốc 18 block — đổ chúi
     * khí động học `52°`,
     * 2 mũi đao thuận–ngược xé gió thẳng về sau lưng!
     */
    private static void applyFlashDashLaunch(FullBodyPose p, float alpha, float w) {
        p.rootTranslateY = (-0.30F) * w;
        p.rootPitchDeg = (-52.0F) * w;
        p.rootYawDeg = 0.0F;
        p.rootRollDeg = 0.0F;

        p.bodyX = (0.62F) * w;
        p.bodyY = 0.0F;
        p.bodyZ = 0.0F;
        p.headAddX = (0.56F) * w;

        p.rightArmX = (1.68F) * w;
        p.leftArmX = (-0.64F) * w;
        p.rightArmY = (-0.10F) * w;
        p.leftArmY = (0.24F) * w;
        p.rightArmZ = (0.52F) * w;
        p.leftArmZ = (-0.66F) * w;

        p.rightLegX = (-0.78F) * w;
        p.leftLegX = (1.28F) * w;
        p.rightLegZ = (0.14F) * w;
        p.leftLegZ = (-0.14F) * w;
        p.legWeight = 1.0F;

        p.rightBladePitchDeg = 46.0F * w;
        p.rightBladeRollDeg = 22.0F * w;
        p.leftBladePitchDeg = 26.0F * w;
        p.leftBladeRollDeg = -18.0F * w;
        p.fovOffsetDeg = (12.5F * (1.0F - alpha * 0.22F)) * w;
    }

    /**
     * Pha 3 Flash Dash (`7.0t`): Hãm chân hạ thấp xoay chéo 2 kiếm (1 thuận + 1
     * ngược) dứt khoát khi 10 nhát chém bùng nổ!
     */
    private static void applyFlashDashEndBrake(FullBodyPose p, float alpha, float w) {
        float env = DualBladeAnimState.poseHoldEnvelope(alpha);
        float snap = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F));

        p.rootTranslateY = (-0.22F * env) * w;
        p.rootPitchDeg = (-32.0F * env) * w;
        p.rootYawDeg = (42.0F * snap * env) * w;
        p.rootRollDeg = (-10.0F * env) * w;

        p.bodyX = (0.36F * env) * w;
        p.bodyY = (0.38F * snap * env) * w;
        p.headAddX = (0.28F * env) * w;
        p.headAddY = (-0.42F * snap * env) * w;

        // Tay phải vung chéo thuận khóa rộng, tay trái cầm ngược bung quét backhand dứt
        // khoát!
        p.rightArmX = Mth.lerp(snap, 1.25F, -1.28F) * env * w;
        p.leftArmX = Mth.lerp(snap, -0.55F, -1.16F) * env * w;
        p.rightArmY = Mth.lerp(snap, -0.35F, 0.92F) * env * w;
        p.leftArmY = Mth.lerp(snap, 0.35F, 1.10F) * env * w;
        p.rightArmZ = Mth.lerp(snap, 0.45F, 1.28F) * env * w;
        p.leftArmZ = Mth.lerp(snap, -0.58F, -1.22F) * env * w;

        p.rightLegX = (-0.72F * env) * w;
        p.leftLegX = (0.78F * env) * w;
        p.rightLegZ = (0.26F * env) * w;
        p.leftLegZ = (-0.26F * env) * w;
        p.legWeight = 1.0F;

        p.rightBladePitchDeg = (-62.0F * env) * w;
        p.rightBladeRollDeg = (68.0F * env) * w;
        p.leftBladePitchDeg = (-62.0F * env) * w;
        p.leftBladeRollDeg = (-68.0F * env) * w;
        p.firstPersonCameraRollDeg = 0.0F;
        p.fovOffsetDeg = (4.5F * (1.0F - snap) * env) * w;
    }
}

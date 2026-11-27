package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.combat.ExcaliburMoveType;
import com.abyssalrpg.item.ExcaliburItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Hệ thống Rig Animation Toàn Thân chuẩn Radians (`@At("TAIL")` của `HumanoidModel.setupAnim`) cho
 * **Excalibur (Golden)** và **Excalibur Morgan (Saber Alter)**:
 * - **Golden Chivalrous Idle:** `rightArm=(-0.95, -0.35, -0.15)`, `leftArm=(-0.75, +0.45, 0.0)`, `body.yRot=-0.15`, `head.xRot=0.0`.
 * - **Saber Alter Idle (Morgan):** `rightArm=(-0.35, 0.0, -0.25)`, `leftArm=(-0.15, 0.0, +0.25)`, `body.yRot=+0.20`, `head.xRot=0.0`,
 *   lưỡi kiếm hắc diện thạch cắm thấp cạnh chân phải (0 chạm đất, `minY=+0.167`).
 * - **Noble Knight Sprint:** `body.xRot=0.25`, `head.xRot=-0.22`, `rightArm=(+0.45, 0.0, -0.25)` kéo kiếm lướt phía sau (`minY=+0.479`),
 *   tay trái đánh tự nhiên đồng bộ bước chạy!
 * - **3-Hit Knight Combo:** Hit 1 Diagonal Cleave (0.35s), Hit 2 Horizontal Sweep (0.35s), Hit 3 Heavy Overhead Slam (0.45s + 0.08s hit-stop!).
 * - **Two-Handed Vertical Beam Ultimate (RMB):** 0.65s Skyward Charge 90° thẳng đứng (`rightArm=(-2.65, -0.35, -0.10)`,
 *   `leftArm=(-2.60, +0.35, +0.10)`) + 0.10s Apex Flash + Vertical Overhead Slam (`-2.65 -> -0.25`, `body.xRot=0.32`, `head.xRot=-0.28`)
 *   + 0.20s Follow-Through Hold!
 * - **4.0s Dark Mana Channel ([R]):** `rightArm.xRot=-1.10`, `leftArm.xRot=-1.00`, `body.xRot=0.10`, `head.xRot=0.0` + Awakening Burst!
 */
public final class ExcaliburAnimManager {
    // Locked v13 Saber 2H Idle + Smooth Knight Sprint + 3-Hit 2H Combo Euler angles (1-DOF elbows, 0% jitter)
    private static final float IDLE_GOLD_P = -22.94F, IDLE_GOLD_R = -1.41F, IDLE_GOLD_Y = 178.24F;
    private static final float SPRINT_P = -34.0F, SPRINT_R = -12.0F, SPRINT_Y = 174.0F;
    private static final float SKY_P = -63.80F, SKY_R = 5.38F, SKY_Y = -20.15F;
    private static final float SKY_OFF_X = -0.3639F, SKY_OFF_Y = -0.1485F, SKY_OFF_Z = -0.0873F;
    private static final float MORGAN_IDLE_P = -34.00F, MORGAN_IDLE_R = -10.00F, MORGAN_IDLE_Y = 174.00F;
    private static final float CHANNEL_P = 6.43F, CHANNEL_R = -2.23F, CHANNEL_Y = 157.63F;
    private static final float SLAM_P = -17.85F, SLAM_R = -12.58F, SLAM_Y = -179.23F;

    private static final class ExcaliburAnimState {
        float prevStanceBlend = 0.0F;
        float stanceBlend = 0.0F;
        float prevSprintBlend = 0.0F;
        float sprintBlend = 0.0F;
        long sprintGraceUntilTick = -1000L;
        float prevMorganBlend = 0.0F;
        float morganBlend = 0.0F;

        boolean active = false;
        ExcaliburMoveType move = ExcaliburMoveType.COMBO_1;
        long startTick = -1000L;
        float durationTicks = 7.0F;
        float hitStopRemaining = 0.0F;
        float channelProgress = 0.0F;
        boolean channeling = false;
        long lastSeenTick = 0L;

        final FullBodyPose idlePose = new FullBodyPose();
        final FullBodyPose sprintPose = new FullBodyPose();
        final FullBodyPose actionPose = new FullBodyPose();
        final FullBodyPose blendFrom = new FullBodyPose();
        final FullBodyPose lastPose = new FullBodyPose();
        final FullBodyPose outPose = new FullBodyPose();
        boolean hasBlendFrom = false;
    }

    private static final Map<Integer, ExcaliburAnimState> STATES = new HashMap<>();
    private static long clientTickCounter = 0L;

    private ExcaliburAnimManager() {}

    public static long getClientTick() {
        return clientTickCounter;
    }

    public static void clearAll() {
        STATES.clear();
    }

    public static boolean isHoldingExcalibur(@Nullable Player player) {
        return player != null && player.getMainHandItem().is(ModItems.EXCALIBUR);
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        ExcaliburAnimState st = STATES.get(playerId);
        return (st != null && st.stanceBlend > 0.002F) ? st.lastPose : null;
    }

    public static float getActionProgress(int playerId, float partialTick) {
        ExcaliburAnimState st = STATES.get(playerId);
        if (st == null || !st.active) {
            return 0.0F;
        }
        if (st.channeling) {
            return Mth.clamp(st.channelProgress, 0.02F, 1.0F);
        }
        float elapsed = (clientTickCounter - st.startTick) + partialTick;
        float alpha = elapsed / Math.max(1.0F, st.durationTicks);
        return (alpha >= 0.0F && alpha < 1.0F) ? alpha : 0.0F;
    }

    public static float getChannelProgress(int playerId) {
        ExcaliburAnimState st = STATES.get(playerId);
        return (st != null && st.channeling) ? Mth.clamp(st.channelProgress, 0.0F, 1.0F) : 0.0F;
    }

    public static boolean isChanneling(int playerId) {
        ExcaliburAnimState st = STATES.get(playerId);
        return st != null && st.channeling;
    }

    public static ExcaliburMoveType getMoveType(int playerId) {
        ExcaliburAnimState st = STATES.get(playerId);
        return st != null ? st.move : ExcaliburMoveType.COMBO_1;
    }

    public static float getSprintBlend(int playerId, float partialTick) {
        ExcaliburAnimState st = STATES.get(playerId);
        if (st == null) {
            return 0.0F;
        }
        return smootherstep(Mth.clamp(Mth.lerp(partialTick, st.prevSprintBlend, st.sprintBlend), 0.0F, 1.0F));
    }

    public static float getGlowBoost(int playerId) {
        ExcaliburAnimState st = STATES.get(playerId);
        if (st == null) {
            return 0.0F;
        }
        if (st.channeling) {
            return 0.35F + 0.65F * st.channelProgress;
        }
        if (st.active && (st.move.isUltimate() || st.move == ExcaliburMoveType.MORGAN_AWAKEN)) {
            return 1.0F;
        }
        return 0.0F;
    }

    public static void triggerMove(int playerId, ExcaliburMoveType move, float durationTicks) {
        ExcaliburAnimState st = STATES.computeIfAbsent(playerId, k -> new ExcaliburAnimState());
        st.blendFrom.copyFrom(st.lastPose);
        st.hasBlendFrom = (st.stanceBlend > 0.05F);
        st.active = true;
        st.channeling = (move == ExcaliburMoveType.MORGAN_CHANNEL);
        if (st.channeling) {
            st.channelProgress = 0.0F;
        }
        st.move = move;
        st.startTick = clientTickCounter;
        st.durationTicks = Math.max(4.0F, durationTicks);
        st.hitStopRemaining = 0.0F;
        st.lastSeenTick = clientTickCounter;
    }

    public static void updateChannelProgress(int playerId, float progress) {
        ExcaliburAnimState st = STATES.computeIfAbsent(playerId, k -> new ExcaliburAnimState());
        if (!st.active || !st.channeling) {
            triggerMove(playerId, ExcaliburMoveType.MORGAN_CHANNEL, 80.0F);
        }
        st.channelProgress = Mth.clamp(progress, 0.0F, 1.0F);
        st.lastSeenTick = clientTickCounter;
    }

    public static void cancelChannel(int playerId) {
        ExcaliburAnimState st = STATES.get(playerId);
        if (st != null && st.channeling) {
            st.channeling = false;
            st.active = false;
            st.channelProgress = 0.0F;
        }
    }

    /** Kích hoạt hiệu ứng khựng chạm đòn 0.08s (~1.6 tick) cho Nhát 3 Heavy Overhead Judgment Slam! */
    public static void triggerHitStop(int playerId, float freezeTicks) {
        ExcaliburAnimState st = STATES.get(playerId);
        if (st != null && st.active) {
            st.hitStopRemaining = Math.max(st.hitStopRemaining, Mth.clamp(freezeTicks, 0.5F, 2.5F));
        }
    }

    public static void tickClient(Minecraft mc) {
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        clientTickCounter++;

        for (Player player : mc.level.players()) {
            boolean holding = isHoldingExcalibur(player);
            ExcaliburAnimState st = STATES.get(player.getId());
            if (!holding && st == null) {
                continue;
            }
            if (st == null) {
                st = new ExcaliburAnimState();
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTickCounter;
            st.prevStanceBlend = st.stanceBlend;
            st.prevSprintBlend = st.sprintBlend;
            st.prevMorganBlend = st.morganBlend;

            float targetStance = (holding && !player.isSleeping() && !player.isSwimming() && !player.isFallFlying()) ? 1.0F : 0.0F;
            // Khóa stance tức thì 1.0F khi cầm Excalibur (0 lọt frame bobbing vanilla lúc rút kiếm!)
            ItemStack main = player.getMainHandItem();
            if (targetStance > 0.5F) {
                st.stanceBlend = 1.0F;
                st.prevStanceBlend = 1.0F;
            } else if (main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.TOGETSU)
                    || main.is(ModItems.SEA_TRIDENT) || main.is(ModItems.MURAMASA)
                    || main.is(ModItems.CRIMSON_POLEARM)) {
                st.stanceBlend = 0.0F;
                st.prevStanceBlend = 0.0F;
                st.sprintBlend = 0.0F;
                st.prevSprintBlend = 0.0F;
                st.lastPose.reset();
            } else {
                st.stanceBlend = Mth.clamp(st.stanceBlend - 0.22F, 0.0F, 1.0F);
            }
            float targetMorgan = (holding && ExcaliburItem.isMorgan(main)) ? 1.0F : 0.0F;
            st.morganBlend = Mth.clamp(st.morganBlend + (targetMorgan > st.morganBlend ? 0.16F : -0.14F), 0.0F, 1.0F);

            boolean movingFast = player.walkAnimation.speed() > 0.18F
                    || player.getDeltaMovement().horizontalDistanceSqr() > 0.006;
            boolean sprintingNow = holding && player.isSprinting() && !player.isCrouching()
                    && !player.isPassenger() && (!st.active || !st.move.lockedSkill);
            if (sprintingNow) {
                st.sprintGraceUntilTick = clientTickCounter + 6L;
            }
            boolean sprintActive = holding && !player.isCrouching() && !player.isPassenger()
                    && (!st.active || !st.move.lockedSkill)
                    && (sprintingNow || (clientTickCounter <= st.sprintGraceUntilTick && movingFast));
            float targetSprint = sprintActive ? 1.0F : 0.0F;
            st.sprintBlend = Mth.clamp(st.sprintBlend + (targetSprint > st.sprintBlend ? 0.18F : -0.15F), 0.0F, 1.0F);

            if (st.hitStopRemaining > 0.0F) {
                st.hitStopRemaining = Math.max(0.0F, st.hitStopRemaining - 1.0F);
                st.startTick++; // Freeze timeline smoothly during 0.08s hit-stop!
            }

            if (st.active && !st.channeling) {
                float elapsed = clientTickCounter - st.startTick;
                if (elapsed >= st.durationTicks || !holding) {
                    st.active = false;
                    st.hasBlendFrom = false;
                }
            } else if (st.channeling && !holding) {
                st.channeling = false;
                st.active = false;
            }
        }

        Iterator<Map.Entry<Integer, ExcaliburAnimState>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            ExcaliburAnimState st = it.next().getValue();
            if ((clientTickCounter - st.lastSeenTick) > 60L || (st.stanceBlend <= 0.001F && !st.active)) {
                it.remove();
            }
        }
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        ExcaliburAnimState st = STATES.get(player.getId());
        boolean holding = isHoldingExcalibur(player) && !player.isSleeping() && !player.isSwimming() && !player.isFallFlying();
        if (st == null) {
            if (!holding) {
                return null;
            }
            st = new ExcaliburAnimState();
            st.stanceBlend = 1.0F;
            st.prevStanceBlend = 1.0F;
            st.lastSeenTick = clientTickCounter;
            STATES.put(player.getId(), st);
        }
        float stance = holding ? 1.0F : Mth.clamp(Mth.lerp(partialTick, st.prevStanceBlend, st.stanceBlend), 0.0F, 1.0F);
        if (stance <= 0.002F && !st.active) {
            return null;
        }

        float morgan = Mth.clamp(Mth.lerp(partialTick, st.prevMorganBlend, st.morganBlend), 0.0F, 1.0F);
        float sprint = Mth.clamp(Mth.lerp(partialTick, st.prevSprintBlend, st.sprintBlend), 0.0F, 1.0F);
        float walkSpeed = player.walkAnimation.speed(partialTick);

        // 1. Locked v13 Saber 2H Front-Guard Idle (1-DOF elbows, 0% jitter)
        fillIdlePose(st.idlePose, morgan);

        // 2. Smooth Knight Sprint (zero violent blade flip)
        if (sprint > 0.001F) {
            fillNobleSprintPose(st.sprintPose);
            st.idlePose.blendFrom(st.sprintPose, 1.0F - smootherstep(sprint));
        }

        FullBodyPose out = st.outPose;
        if (st.active) {
            float alpha = st.channeling
                    ? st.channelProgress
                    : Mth.clamp(((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
            fillActionPose(st.actionPose, st.move, alpha, morgan);
            out.copyFrom(st.actionPose);

            if (!st.channeling) {
                if (alpha < 0.16F && st.hasBlendFrom) {
                    out.blendFrom(st.blendFrom, smootherstep(alpha / 0.16F));
                } else if (alpha > 0.78F) {
                    out.blendFrom(st.idlePose, 1.0F - smootherstep((alpha - 0.78F) / 0.22F));
                }
            }
            out.isAttacking = true;
        } else {
            out.copyFrom(st.idlePose);
            out.isAttacking = false;
            out.armWeight = smootherstep(stance);
            float standFactor = 1.0F - Mth.clamp(walkSpeed * 2.5F, 0.0F, 1.0F);
            out.legWeight = smootherstep(stance) * standFactor * (1.0F - sprint);
        }

        st.lastPose.copyFrom(out);
        return out;
    }

    private static void fillIdlePose(FullBodyPose p, float morgan) {
        p.reset();
        float m = smootherstep(morgan);

        // Locked v13 Saber 2H Front-Guard Idle -> Morgan Idle (strict 1-DOF elbows, World Head Yaw = 0°)
        p.rootTranslateY = -0.02F;
        p.rootYawDeg = Mth.lerp(m, -12.0F, -10.0F);
        p.bodyX = Mth.lerp(m, 0.04F, 0.06F);
        p.bodyY = Mth.lerp(m, -0.16F, -0.10F);
        p.headAddX = 0.02F;
        p.headAddY = p.rootYawDeg * Mth.DEG_TO_RAD;

        p.rightArmX = Mth.lerp(m, -0.56F, -0.46F);
        p.rightArmY = Mth.lerp(m, -0.34F, -0.24F);
        p.rightArmZ = Mth.lerp(m, 0.14F, 0.18F);
        p.rightElbowX = Mth.lerp(m, -0.82F, -0.74F);

        p.leftArmX = Mth.lerp(m, -1.76F, -1.62F);
        p.leftArmY = Mth.lerp(m, 1.10F, 1.02F);
        p.leftArmZ = Mth.lerp(m, -0.80F, -0.72F);
        p.leftElbowX = Mth.lerp(m, -0.13F, -0.18F);
        p.elbowWeight = 1.0F;

        p.rightLegX = 0.16F;
        p.rightLegZ = 0.10F;
        p.leftLegX = -0.18F;
        p.leftLegZ = -0.10F;

        p.rightBladePitchDeg = Mth.rotLerp(m, IDLE_GOLD_P, MORGAN_IDLE_P);
        p.rightBladeRollDeg = Mth.rotLerp(m, IDLE_GOLD_R, MORGAN_IDLE_R);
        p.rightBladeYawDeg = Mth.rotLerp(m, IDLE_GOLD_Y, MORGAN_IDLE_Y);
    }

    private static void fillNobleSprintPose(FullBodyPose p) {
        p.reset();
        // Smooth Noble Knight Sprint (0% weapon jitter, smooth subtle blade lean from Idle — zero 180° flip!)
        p.rootTranslateY = -0.05F;
        p.rootYawDeg = 0.0F;
        p.bodyX = 15.0F * Mth.DEG_TO_RAD;
        p.bodyY = -8.0F * Mth.DEG_TO_RAD;
        p.headAddX = -12.0F * Mth.DEG_TO_RAD;
        p.headAddY = 0.0F;

        p.rightArmX = -0.22F;
        p.rightArmY = -0.14F;
        p.rightArmZ = 0.34F;
        p.rightElbowX = -0.64F;

        p.leftArmX = -0.48F;
        p.leftArmY = 0.0F;
        p.leftArmZ = -0.20F;
        p.leftElbowX = -0.56F;
        p.elbowWeight = 1.0F;

        p.rightBladePitchDeg = SPRINT_P;
        p.rightBladeRollDeg = SPRINT_R;
        p.rightBladeYawDeg = SPRINT_Y;
    }

    private static void fillActionPose(FullBodyPose p, ExcaliburMoveType move, float alpha, float morgan) {
        p.reset();
        p.armWeight = 1.0F;
        p.legWeight = 0.45F;
        p.elbowWeight = 1.0F;

        switch (move) {
            case COMBO_1 -> {
                // attack_1: Chém chéo 2 tay từ Trên-Phải xuống Dưới-Trái (easeOutExpo, 1-DOF elbows, 0 camera roll wobble!)
                float sweep = easeOutExpo(Mth.clamp((alpha - 0.10F) / 0.46F, 0.0F, 1.0F));
                p.rootTranslateY = -0.05F;
                p.rootYawDeg = Mth.lerp(sweep, -18.0F, 16.0F);
                p.bodyX = lerp3(sweep, -0.04F, 0.14F, 0.24F);
                p.bodyY = Mth.lerp(sweep, 0.26F, -0.35F);
                p.headAddY = p.rootYawDeg * Mth.DEG_TO_RAD;
                p.headAddX = -0.16F;

                p.rightArmX = lerp3(sweep, -1.96F, -1.28F, -0.91F);
                p.rightArmY = lerp3(sweep, 0.48F, -0.10F, -0.59F);
                p.rightArmZ = lerp3(sweep, 0.24F, 0.04F, -0.21F);
                p.rightElbowX = lerp3(sweep, -0.54F, -0.32F, -0.42F);

                p.leftArmX = lerp3(sweep, -2.05F, -1.78F, -1.71F);
                p.leftArmY = lerp3(sweep, 0.85F, 0.78F, 0.72F);
                p.leftArmZ = lerp3(sweep, -0.52F, -0.72F, -0.86F);
                p.leftElbowX = lerp3(sweep, -0.34F, -0.48F, -0.69F);

                p.rightLegX = Mth.lerp(sweep, 0.22F, -0.42F);
                p.leftLegX = Mth.lerp(sweep, -0.22F, 0.48F);
                p.rightLegZ = 0.20F;
                p.leftLegZ = -0.20F;

                p.rightBladePitchDeg = rotLerp3(sweep, -74.0F, -88.0F, -98.55F);
                p.rightBladeRollDeg = rotLerp3(sweep, -8.0F, -10.5F, -12.64F);
                p.rightBladeYawDeg = rotLerp3(sweep, 132.0F, 82.0F, 46.43F);
            }
            case COMBO_2 -> {
                // attack_2: Quét ngang rộng tầm eo từ Trái sang Phải (2 tay IK, 0 camera roll wobble!)
                float sweep = easeOutExpo(Mth.clamp((alpha - 0.08F) / 0.46F, 0.0F, 1.0F));
                p.rootTranslateY = -0.06F;
                p.rootYawDeg = Mth.lerp(sweep, 20.0F, -22.0F);
                p.bodyX = 0.21F;
                p.bodyY = Mth.lerp(sweep, -0.34F, 0.38F);
                p.headAddY = p.rootYawDeg * Mth.DEG_TO_RAD;
                p.headAddX = -0.14F;

                p.rightArmX = lerp3(sweep, -1.04F, -1.18F, -1.19F);
                p.rightArmY = lerp3(sweep, -0.62F, 0.04F, 0.63F);
                p.rightArmZ = lerp3(sweep, -0.18F, 0.14F, 0.42F);
                p.rightElbowX = -0.38F;

                p.leftArmX = lerp3(sweep, -1.72F, -2.14F, -2.52F);
                p.leftArmY = lerp3(sweep, 0.72F, 0.92F, 1.09F);
                p.leftArmZ = lerp3(sweep, -0.78F, -0.84F, -0.89F);
                p.leftElbowX = lerp3(sweep, -0.58F, -0.26F, -0.08F);

                p.rightLegX = Mth.lerp(sweep, -0.36F, 0.38F);
                p.leftLegX = Mth.lerp(sweep, 0.36F, -0.42F);
                p.rightLegZ = 0.24F;
                p.leftLegZ = -0.24F;

                p.rightBladePitchDeg = rotLerp3(sweep, -92.0F, -96.0F, -100.10F);
                p.rightBladeRollDeg = rotLerp3(sweep, -8.0F, -4.0F, -0.88F);
                p.rightBladeYawDeg = rotLerp3(sweep, 38.0F, -20.0F, -77.76F);
            }
            case COMBO_3 -> {
                // attack_3: Nhảy nhẹ bổ dọc 2 tay từ trên đầu xuống!
                float jumpArc = Mth.sin(Mth.clamp(alpha / 0.56F, 0.0F, 1.0F) * Mth.PI);
                float slam = easeOutExpo(Mth.clamp((alpha - 0.22F) / 0.36F, 0.0F, 1.0F));
                p.rootTranslateY = 0.16F * jumpArc - 0.06F * slam;
                p.rootYawDeg = 0.0F;
                p.bodyX = lerp3(slam, -0.14F, 0.12F, 0.31F);
                p.bodyY = 0.0F;
                p.headAddX = -0.24F;

                p.rightArmX = lerp3(slam, -2.55F, -1.90F, -1.43F);
                p.rightArmY = lerp3(slam, -0.24F, -0.26F, -0.28F);
                p.rightArmZ = lerp3(slam, -0.04F, 0.02F, 0.07F);
                p.rightElbowX = lerp3(slam, -0.42F, -0.34F, -0.31F);

                p.leftArmX = lerp3(slam, -2.48F, -2.06F, -1.73F);
                p.leftArmY = lerp3(slam, 0.42F, 0.70F, 0.97F);
                p.leftArmZ = lerp3(slam, 0.06F, 0.08F, 0.11F);
                p.leftElbowX = lerp3(slam, -0.32F, -0.18F, -0.08F);

                p.rightLegX = Mth.lerp(slam, -0.18F, -0.49F);
                p.leftLegX = Mth.lerp(slam, 0.18F, 0.59F);
                p.rightLegZ = 0.20F;
                p.leftLegZ = -0.20F;

                p.rightBladePitchDeg = rotLerp3(slam, -78.0F, -100.0F, -120.98F);
                p.rightBladeRollDeg = rotLerp3(slam, -6.0F, -10.0F, -13.59F);
                p.rightBladeYawDeg = rotLerp3(slam, 168.0F, 88.0F, 9.42F);
                p.fovOffsetDeg = Mth.sin(slam * Mth.PI) * 4.5F;
            }
            case ULT_EXCALIBUR, ULT_MORGAN -> {
                // Two-Handed Vertical Beam Ultimate (24 ticks = 1.20s):
                //   0.00..0.54 (0.00s - 0.65s): Skyward Charge 90° straight up!
                //   0.54..0.625 (0.65s - 0.75s): 0.10s Apex Flash!
                //   0.625..0.82 (0.75s - 0.98s): Vertical Overhead Slam (-2.65 -> -0.25, body.xRot=0.32, head=-0.28)!
                //   0.82..1.00 (0.98s - 1.20s): 0.20s+ Follow-Through Hold!
                p.legWeight = 0.85F;
                if (alpha < 0.625F) {
                    float raise = easeOutCubic(Mth.clamp(alpha / 0.28F, 0.0F, 1.0F));

                    p.bodyX = -0.05F * raise;
                    p.bodyY = 0.0F;
                    p.headAddX = 0.0F;

                    p.rightArmX = Mth.lerp(raise, -0.95F, -2.65F);
                    p.rightArmY = Mth.lerp(raise, -0.35F, -0.35F);
                    p.rightArmZ = -0.10F;

                    p.leftArmX = Mth.lerp(raise, -0.75F, -2.60F);
                    p.leftArmY = +0.35F;
                    p.leftArmZ = +0.10F;

                    p.rightLegZ = 0.12F;
                    p.leftLegZ = -0.12F;

                    p.rightBladePitchDeg = Mth.rotLerp(raise, IDLE_GOLD_P, SKY_P);
                    p.rightBladeRollDeg = Mth.rotLerp(raise, IDLE_GOLD_R, SKY_R);
                    p.rightBladeYawDeg = Mth.rotLerp(raise, IDLE_GOLD_Y, SKY_Y);
                    p.rightBladeOffX = SKY_OFF_X * raise;
                    p.rightBladeOffY = SKY_OFF_Y * raise;
                    p.rightBladeOffZ = SKY_OFF_Z * raise;
                    p.fovOffsetDeg = -5.5F * raise;
                } else {
                    float slam = easeOutQuart(Mth.clamp((alpha - 0.625F) / 0.18F, 0.0F, 1.0F));
                    p.bodyX = Mth.lerp(slam, -0.05F, 0.32F);
                    p.bodyY = 0.0F;
                    p.headAddX = Mth.lerp(slam, 0.0F, -0.28F);

                    p.rightArmX = Mth.lerp(slam, -2.65F, -0.25F);
                    p.rightArmY = Mth.lerp(slam, -0.35F, -0.22F);
                    p.rightArmZ = Mth.lerp(slam, -0.10F, 0.0F);

                    p.leftArmX = Mth.lerp(slam, -2.60F, -0.25F);
                    p.leftArmY = Mth.lerp(slam, +0.35F, +0.22F);
                    p.leftArmZ = Mth.lerp(slam, +0.10F, 0.0F);

                    p.rightLegX = Mth.lerp(slam, 0.0F, -0.24F);
                    p.leftLegX = Mth.lerp(slam, 0.0F, +0.30F);
                    p.rightLegZ = 0.12F;
                    p.leftLegZ = -0.12F;

                    p.rightBladePitchDeg = Mth.rotLerp(slam, SKY_P, SLAM_P);
                    p.rightBladeRollDeg = Mth.rotLerp(slam, SKY_R, SLAM_R);
                    p.rightBladeYawDeg = Mth.rotLerp(slam, SKY_Y, SLAM_Y);
                    p.rightBladeOffX = SKY_OFF_X * (1.0F - slam);
                    p.rightBladeOffY = SKY_OFF_Y * (1.0F - slam);
                    p.rightBladeOffZ = SKY_OFF_Z * (1.0F - slam);
                    p.fovOffsetDeg = Mth.lerp(slam, -5.5F, +9.5F) * (1.0F - Mth.clamp((alpha - 0.80F) / 0.20F, 0.0F, 1.0F));
                }
            }
            case MORGAN_CHANNEL -> {
                // 4.0s Dark Mana Gathering Stance ([R]): rightArm.xRot=-1.10, leftArm.xRot=-1.00, body.xRot=0.10, head.xRot=0.0!
                p.legWeight = 0.80F;
                p.bodyX = 0.10F;
                p.bodyY = 0.0F;
                p.headAddX = 0.0F;

                p.rightArmX = -1.10F;
                p.rightArmY = -0.38F;
                p.rightArmZ = -0.10F;

                p.leftArmX = -1.00F;
                p.leftArmY = +0.42F;
                p.leftArmZ = +0.10F;

                p.rightLegZ = 0.14F;
                p.leftLegZ = -0.14F;
                p.rightLegX = -0.10F;
                p.leftLegX = +0.10F;

                p.rightBladePitchDeg = CHANNEL_P;
                p.rightBladeRollDeg = CHANNEL_R;
                p.rightBladeYawDeg = CHANNEL_Y;
                p.fovOffsetDeg = -6.0F * alpha;
            }
            case MORGAN_AWAKEN -> {
                // Explosive Dark Awakening Burst at 4.0s -> settles cleanly into Saber Alter Idle!
                float burst = easeOutQuart(Mth.clamp(alpha / 0.35F, 0.0F, 1.0F));
                float settle = smootherstep(Mth.clamp((alpha - 0.45F) / 0.55F, 0.0F, 1.0F));
                p.legWeight = 0.85F;

                p.bodyX = Mth.lerp(settle, -0.14F * burst, 0.03F);
                p.bodyY = Mth.lerp(settle, 0.0F, 0.20F);
                p.headAddX = 0.0F;

                p.rightArmX = Mth.lerp(settle, -0.45F, -0.35F);
                p.rightArmY = 0.0F;
                p.rightArmZ = Mth.lerp(settle, -0.70F * burst, -0.25F);

                p.leftArmX = Mth.lerp(settle, -0.35F, -0.15F);
                p.leftArmY = 0.0F;
                p.leftArmZ = Mth.lerp(settle, +0.70F * burst, +0.25F);

                p.rightLegZ = 0.12F;
                p.leftLegZ = -0.12F;

                p.rightBladePitchDeg = MORGAN_IDLE_P;
                p.rightBladeRollDeg = MORGAN_IDLE_R;
                p.rightBladeYawDeg = MORGAN_IDLE_Y;
                p.fovOffsetDeg = Mth.sin(burst * Mth.PI) * 10.0F * (1.0F - settle);
            }
        }
    }

    private static float lerp3(float t, float a, float b, float c) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x < 0.5F ? Mth.lerp(x * 2.0F, a, b) : Mth.lerp((x - 0.5F) * 2.0F, b, c);
    }

    private static float rotLerp3(float t, float a, float b, float c) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x < 0.5F ? Mth.rotLerp(x * 2.0F, a, b) : Mth.rotLerp((x - 0.5F) * 2.0F, b, c);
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
        return x >= 0.999F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }
}

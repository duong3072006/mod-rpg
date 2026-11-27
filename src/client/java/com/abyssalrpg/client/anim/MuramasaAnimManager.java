package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.combat.MuramasaMoveType;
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
 * Hệ thống Rig Animation Toàn Thân 1-DOF Khuỷu Tay (`elbowY = 0, elbowZ = 0`) & Chống Rung 0% cho **Yêu Đao Muramasa Katana (v4)**:
 * - **Tư Thế Cầm Kiếm Chiến Đấu Chuẩn (Idle & Post-Slash Recovery — bỏ hoàn toàn động tác giơ tay lên ngực/cằm thu kiếm):**
 *   * **Tay Phải (Katana):** Hạ ngang tầm hông/sườn phải (`rightArmX = -26°`, `rightArmY = -8°`, `rightArmZ = +10°`, `rightElbowX = -32°`),
 *     cầm thuận hướng lưỡi thẳng về phía trước và chếch lên `33°` bên ngoài sườn phải (tách 100% khỏi thân và chân).
 *   * **Tay Trái (Vỏ kiếm Saya):** Buông tự nhiên bên hông trái (`leftArmX = +8°`, `leftArmY = +6°`, `leftArmZ = -10°`, `leftElbowX = -15°`),
 *     giữ vỏ kiếm xuôi chéo nhẹ ra sau-dưới bên ngoài hông trái (không bao giờ giơ lên ngực hay dịch chuyển lên hông).
 * - **Combo 4 Đòn Liền Mạch (LMB) + Iaijutsu (RMB) + Huyết Thệ (`[R]`):**
 *   Mọi đòn đánh đều khóa khuỷu tay 1 trục (`elbowY = 0, elbowZ = 0`) và chuyển mượt bằng **`easeInOutSine`** về đúng tư thế cầm kiếm chuẩn!
 */
public final class MuramasaAnimManager {
    // === Solved 1:1 Exact Euler Constants from SimMuramasaFixV4Preview ===
    // 1. Standard Combat Stance (Right Katana forward +33° up outside right flank, Left Scabbard trailing back-down outside left hip)
    private static final float IDLE_RP = -24.46F, IDLE_RR = -27.22F, IDLE_RY = -19.39F;
    private static final float IDLE_ROFF_Y = 0.02F;
    private static final float IDLE_LP = -155.75F, IDLE_LR = 4.81F, IDLE_LY = 14.08F;

    // 2. Attack Peak Blade Angles (1-DOF Elbow Compatible)
    private static final float HIT1_RP = -86.94F, HIT1_RR = 12.64F, HIT1_RY = -74.58F;
    private static final float HIT1_LP = -134.30F, HIT1_LR = -36.09F, HIT1_LY = 9.21F;
    private static final float HIT2_RP = -97.02F, HIT2_RR = -28.95F, HIT2_RY = 69.32F;
    private static final float HIT3_RP = -82.98F, HIT3_RR = -2.20F, HIT3_RY = -92.25F;
    private static final float HIT4_RP = -73.15F, HIT4_RR = -16.05F, HIT4_RY = 3.43F;

    private static final class MuramasaState {
        float prevStance = 1.0F;
        float stance = 1.0F;
        float prevSprint = 0.0F;
        float sprint = 0.0F;
        long sprintGraceUntilTick = -1000L;

        boolean wasHolding = false;
        boolean active = false;
        MuramasaMoveType move = MuramasaMoveType.COMBO_1;
        long startTick = -1000L;
        float durationTicks = 8.0F;
        long lastSeenTick = 0L;

        final FullBodyPose basePose = new FullBodyPose();
        final FullBodyPose sprintPose = new FullBodyPose();
        final FullBodyPose actionPose = new FullBodyPose();
        final FullBodyPose blendFrom = new FullBodyPose();
        final FullBodyPose lastPose = new FullBodyPose();
        final FullBodyPose outPose = new FullBodyPose();
        boolean hasBlendFrom = false;
    }

    private static final Map<Integer, MuramasaState> STATES = new HashMap<>();
    private static long clientTickCounter = 0L;

    private MuramasaAnimManager() {}

    public static long getClientTick() {
        return clientTickCounter;
    }

    public static void clearAll() {
        STATES.clear();
    }

    public static boolean isHoldingMuramasa(@Nullable Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.MURAMASA)
                && !player.isSleeping()
                && !player.isSwimming()
                && !player.isFallFlying();
    }

    public static boolean shouldMirrorScabbardOffhand(@Nullable Player player) {
        return player != null
                && player.getMainHandItem().is(ModItems.MURAMASA)
                && player.getOffhandItem().isEmpty();
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        MuramasaState st = STATES.get(playerId);
        return (st != null && st.stance > 0.002F) ? st.lastPose : null;
    }

    /** Vỏ kiếm luôn cầm gọn trên tay trái buông bên hông (không bao giờ dịch chuyển lên xương hông hay thu kiếm). */
    public static boolean isScabbardOnHip(@Nullable Player player) {
        return false;
    }

    /** Muramasa luôn ở trạng thái rút kiếm sẵn sàng chiến đấu (đã bỏ cơ chế tự tra vỏ). */
    public static boolean isDrawn(int playerId) {
        return true;
    }

    public static float getScabbardCoaxialSlidePx(int playerId, float partialTick) {
        return -1.0F;
    }

    public static boolean isKatanaInsideScabbard(@Nullable Player player, float partialTick) {
        return false;
    }

    public static float getActionProgress(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null || !st.active) {
            return 0.0F;
        }
        float alpha = ((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks);
        return (alpha >= 0.0F && alpha < 1.0F) ? alpha : 0.0F;
    }

    public static MuramasaMoveType getMoveType(int playerId) {
        MuramasaState st = STATES.get(playerId);
        return st != null ? st.move : MuramasaMoveType.COMBO_1;
    }

    public static float getSprintBlend(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null) {
            return 0.0F;
        }
        return smootherstep(Mth.clamp(Mth.lerp(partialTick, st.prevSprint, st.sprint), 0.0F, 1.0F));
    }

    public static float getGlowBoost(int playerId) {
        MuramasaState st = STATES.get(playerId);
        if (st == null || !st.active) {
            return 0.0F;
        }
        if (st.move == MuramasaMoveType.IAIJUTSU_DRAW || st.move == MuramasaMoveType.BLOOD_OATH_AWAKEN) {
            return 1.0F;
        }
        if (st.move == MuramasaMoveType.COMBO_4) {
            return 0.65F;
        }
        return st.move.isComboMove() ? 0.35F : 0.0F;
    }

    public static void triggerMove(int playerId, MuramasaMoveType move, float durationTicks) {
        if (move == MuramasaMoveType.CHIBURI_SHEATHE || move == MuramasaMoveType.DRAW_STANCE) {
            return;
        }
        MuramasaState st = STATES.computeIfAbsent(playerId, k -> new MuramasaState());
        st.blendFrom.copyFrom(st.lastPose);
        st.hasBlendFrom = (st.stance > 0.05F);
        st.active = true;
        st.move = move;
        st.startTick = clientTickCounter;
        st.durationTicks = Math.max(5.0F, durationTicks);
        st.lastSeenTick = clientTickCounter;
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
            boolean holding = isHoldingMuramasa(player);
            MuramasaState st = STATES.get(player.getId());
            if (!holding && st == null) {
                continue;
            }
            if (st == null) {
                st = new MuramasaState();
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTickCounter;
            st.prevStance = st.stance;
            st.prevSprint = st.sprint;

            if (holding) {
                // Khóa stance tức thì 1.0F về tư thế cầm kiếm chuẩn (0 rung, 0 lọt vẩy tay vanilla, 0 popup thu kiếm!)
                st.stance = 1.0F;
                st.prevStance = 1.0F;
                if (!st.wasHolding) {
                    st.wasHolding = true;
                    fillCombatStancePose(st.lastPose);
                }
            } else {
                st.wasHolding = false;
                st.active = false;
                ItemStack held = player.getMainHandItem();
                if (held.is(ModItems.DUAL_KNIFE) || held.is(ModItems.TOGETSU)
                        || held.is(ModItems.EXCALIBUR) || held.is(ModItems.KATANA)
                        || held.is(ModItems.SEA_TRIDENT) || held.is(ModItems.CRIMSON_POLEARM)) {
                    st.stance = 0.0F;
                    st.prevStance = 0.0F;
                } else {
                    st.stance = Mth.clamp(st.stance - 0.28F, 0.0F, 1.0F);
                }
            }

            boolean movingFast = player.walkAnimation.speed() > 0.14F
                    || player.getDeltaMovement().horizontalDistanceSqr() > 0.004;
            boolean sprintingNow = holding && player.isSprinting() && !player.isCrouching()
                    && !player.isPassenger() && (!st.active || !st.move.lockedSkill);
            if (sprintingNow) {
                st.sprintGraceUntilTick = clientTickCounter + 8L;
            }
            boolean sprintActive = holding && !player.isCrouching() && !player.isPassenger()
                    && (!st.active || !st.move.lockedSkill)
                    && (sprintingNow || (clientTickCounter <= st.sprintGraceUntilTick && movingFast));
            float targetSprint = sprintActive ? 1.0F : 0.0F;
            st.sprint = Mth.clamp(st.sprint + (targetSprint > st.sprint ? 0.18F : -0.15F), 0.0F, 1.0F);

            if (st.active) {
                float elapsed = clientTickCounter - st.startTick;
                if (elapsed >= st.durationTicks || !holding) {
                    st.active = false;
                    st.hasBlendFrom = false;
                }
            }
        }

        Iterator<Map.Entry<Integer, MuramasaState>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            MuramasaState st = it.next().getValue();
            if ((clientTickCounter - st.lastSeenTick) > 60L || (st.stance <= 0.001F && !st.active)) {
                it.remove();
            }
        }
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        MuramasaState st = STATES.get(player.getId());
        if (st == null) {
            if (!isHoldingMuramasa(player)) {
                return null;
            }
            st = new MuramasaState();
            st.wasHolding = true;
            st.lastSeenTick = clientTickCounter;
            fillCombatStancePose(st.lastPose);
            STATES.put(player.getId(), st);
        }
        float stance = Mth.clamp(Mth.lerp(partialTick, st.prevStance, st.stance), 0.0F, 1.0F);
        if (stance <= 0.002F && !st.active) {
            return null;
        }
        float sprint = Mth.clamp(Mth.lerp(partialTick, st.prevSprint, st.sprint), 0.0F, 1.0F);
        float walkSpeed = player.walkAnimation.speed(partialTick);

        fillCombatStancePose(st.basePose);
        if (sprint > 0.001F) {
            fillSprintOverlay(st.sprintPose, st.basePose);
            st.basePose.blendFrom(st.sprintPose, 1.0F - smootherstep(sprint));
        }

        FullBodyPose out = st.outPose;
        if (st.active) {
            float alpha = Mth.clamp(((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
            fillActionPose(st.actionPose, st.move, alpha);
            out.copyFrom(st.actionPose);

            // Chuyển mượt không khựng giữa các đòn combo liên tiếp
            if (alpha < 0.14F && st.hasBlendFrom) {
                out.blendFrom(st.blendFrom, easeInOutSine(alpha / 0.14F));
            }
            out.isAttacking = true;
            out.armWeight = 1.0F;
            out.elbowWeight = 1.0F;
            if (walkSpeed > 0.10F && st.move != MuramasaMoveType.COMBO_4 && st.move != MuramasaMoveType.IAIJUTSU_DRAW) {
                out.legWeight *= (1.0F - Mth.clamp(walkSpeed * 1.4F, 0.0F, 0.70F));
            }
        } else {
            out.copyFrom(st.basePose);
            out.isAttacking = false;
            out.armWeight = smootherstep(stance);
            out.elbowWeight = smootherstep(stance);
            float standFactor = 1.0F - Mth.clamp(walkSpeed * 2.5F, 0.0F, 1.0F);
            out.legWeight = smootherstep(stance) * standFactor * (1.0F - sprint);
        }

        // Khóa tuyệt đối khuỷu tay 1 trục (elbowY = 0, elbowZ = 0) trên mọi khung hình!
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;

        st.lastPose.copyFrom(out);
        return out;
    }

    /**
     * Tư Thế Cầm Kiếm Chiến Đấu Chuẩn (Idle & Post-Slash Recovery — 1-DOF Elbow, 0% Rung):
     * - Tay phải (Katana): hạ ngang hông/sườn phải (`-26°, -8°, +10°, elbowX = -32°`),
     *   lưỡi kiếm hướng thẳng về phía trước & chếch lên `33°` hoàn toàn ngoài sườn phải.
     * - Tay trái (Vỏ kiếm): buông tự nhiên bên hông trái (`+8°, +6°, -10°, elbowX = -15°`),
     *   vỏ kiếm xuôi chéo nhẹ ra sau-dưới bên ngoài hông trái.
     */
    private static void fillCombatStancePose(FullBodyPose p) {
        p.reset();
        p.rootTranslateY = -0.03F;
        p.rootYawDeg = 0.0F;
        p.bodyX = 4.0F * Mth.DEG_TO_RAD;
        p.bodyY = -8.0F * Mth.DEG_TO_RAD;
        p.headAddX = -3.0F * Mth.DEG_TO_RAD;
        p.headAddY = 0.0F;

        p.rightArmX = -26.0F * Mth.DEG_TO_RAD;
        p.rightArmY = -8.0F * Mth.DEG_TO_RAD;
        p.rightArmZ = 10.0F * Mth.DEG_TO_RAD;
        p.rightElbowX = -32.0F * Mth.DEG_TO_RAD;
        p.rightElbowY = 0.0F;
        p.rightElbowZ = 0.0F;

        p.leftArmX = 8.0F * Mth.DEG_TO_RAD;
        p.leftArmY = 6.0F * Mth.DEG_TO_RAD;
        p.leftArmZ = -10.0F * Mth.DEG_TO_RAD;
        p.leftElbowX = -15.0F * Mth.DEG_TO_RAD;
        p.leftElbowY = 0.0F;
        p.leftElbowZ = 0.0F;

        p.rightLegX = -12.0F * Mth.DEG_TO_RAD;
        p.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
        p.leftLegX = 12.0F * Mth.DEG_TO_RAD;
        p.leftLegZ = -8.0F * Mth.DEG_TO_RAD;

        p.rightBladePitchDeg = IDLE_RP;
        p.rightBladeRollDeg = IDLE_RR;
        p.rightBladeYawDeg = IDLE_RY;
        p.rightBladeOffY = IDLE_ROFF_Y;

        p.leftBladePitchDeg = IDLE_LP;
        p.leftBladeRollDeg = IDLE_LR;
        p.leftBladeYawDeg = IDLE_LY;
        p.elbowWeight = 1.0F;
    }

    /** Nghiêng thân chạy mượt ổn định — giữ góc lưỡi đồng nhất (0 lật góc gimbal, 0 rung!). */
    private static void fillSprintOverlay(FullBodyPose out, FullBodyPose base) {
        out.copyFrom(base);
        out.rootTranslateY = -0.06F;
        out.bodyX = base.bodyX + 12.0F * Mth.DEG_TO_RAD;
        out.headAddX = base.headAddX - 9.0F * Mth.DEG_TO_RAD;
        out.rightArmX = base.rightArmX + 16.0F * Mth.DEG_TO_RAD;
        out.rightArmZ = base.rightArmZ + 8.0F * Mth.DEG_TO_RAD;
        out.rightElbowX = -24.0F * Mth.DEG_TO_RAD;
        out.leftArmX = base.leftArmX + 14.0F * Mth.DEG_TO_RAD;
        out.leftArmZ = base.leftArmZ - 6.0F * Mth.DEG_TO_RAD;
    }

    /** Nội suy mượt toàn thân bằng `easeInOutSine` về đúng Tư Thế Cầm Kiếm Chiến Đấu Chuẩn. */
    private static void blendRecoveryToCombatStance(FullBodyPose p, float recoveryLinear) {
        if (recoveryLinear <= 0.0001F) {
            return;
        }
        float t = easeInOutSine(recoveryLinear);
        FullBodyPose idle = new FullBodyPose();
        fillCombatStancePose(idle);
        p.rootTranslateY = Mth.lerp(t, p.rootTranslateY, idle.rootTranslateY);
        p.rootYawDeg = Mth.lerp(t, p.rootYawDeg, idle.rootYawDeg);
        p.rootPitchDeg = Mth.lerp(t, p.rootPitchDeg, idle.rootPitchDeg);
        p.rootRollDeg = Mth.lerp(t, p.rootRollDeg, idle.rootRollDeg);
        p.bodyX = Mth.lerp(t, p.bodyX, idle.bodyX);
        p.bodyY = Mth.lerp(t, p.bodyY, idle.bodyY);
        p.bodyZ = Mth.lerp(t, p.bodyZ, idle.bodyZ);
        p.headAddX = Mth.lerp(t, p.headAddX, idle.headAddX);
        p.headAddY = Mth.lerp(t, p.headAddY, idle.headAddY);

        p.rightArmX = Mth.lerp(t, p.rightArmX, idle.rightArmX);
        p.rightArmY = Mth.lerp(t, p.rightArmY, idle.rightArmY);
        p.rightArmZ = Mth.lerp(t, p.rightArmZ, idle.rightArmZ);
        p.rightElbowX = Mth.lerp(t, p.rightElbowX, idle.rightElbowX);

        p.leftArmX = Mth.lerp(t, p.leftArmX, idle.leftArmX);
        p.leftArmY = Mth.lerp(t, p.leftArmY, idle.leftArmY);
        p.leftArmZ = Mth.lerp(t, p.leftArmZ, idle.leftArmZ);
        p.leftElbowX = Mth.lerp(t, p.leftElbowX, idle.leftElbowX);

        p.rightLegX = Mth.lerp(t, p.rightLegX, idle.rightLegX);
        p.rightLegZ = Mth.lerp(t, p.rightLegZ, idle.rightLegZ);
        p.leftLegX = Mth.lerp(t, p.leftLegX, idle.leftLegX);
        p.leftLegZ = Mth.lerp(t, p.leftLegZ, idle.leftLegZ);

        p.rightBladePitchDeg = Mth.rotLerp(t, p.rightBladePitchDeg, idle.rightBladePitchDeg);
        p.rightBladeRollDeg = Mth.rotLerp(t, p.rightBladeRollDeg, idle.rightBladeRollDeg);
        p.rightBladeYawDeg = Mth.rotLerp(t, p.rightBladeYawDeg, idle.rightBladeYawDeg);
        p.rightBladeOffX = Mth.lerp(t, p.rightBladeOffX, idle.rightBladeOffX);
        p.rightBladeOffY = Mth.lerp(t, p.rightBladeOffY, idle.rightBladeOffY);
        p.rightBladeOffZ = Mth.lerp(t, p.rightBladeOffZ, idle.rightBladeOffZ);

        p.leftBladePitchDeg = Mth.rotLerp(t, p.leftBladePitchDeg, idle.leftBladePitchDeg);
        p.leftBladeRollDeg = Mth.rotLerp(t, p.leftBladeRollDeg, idle.leftBladeRollDeg);
        p.leftBladeYawDeg = Mth.rotLerp(t, p.leftBladeYawDeg, idle.leftBladeYawDeg);
    }

    private static void fillActionPose(FullBodyPose p, MuramasaMoveType move, float alpha) {
        p.reset();
        p.armWeight = 1.0F;
        p.elbowWeight = 1.0F;
        p.legWeight = 0.72F;
        p.rightBladeOffY = IDLE_ROFF_Y;
        p.leftBladePitchDeg = IDLE_LP;
        p.leftBladeRollDeg = IDLE_LR;
        p.leftBladeYawDeg = IDLE_LY;

        switch (move) {
            case COMBO_1 -> {
                // HIT 1: Chém lướt ngang Trái -> Phải (0.40s / 8t), trả mượt easeInOutSine về Thế Cầm Kiếm Chuẩn!
                if (alpha < 0.28F) {
                    float c = easeOutCubic(alpha / 0.28F);
                    p.rootTranslateY = Mth.lerp(c, -0.03F, -0.09F);
                    p.rootYawDeg = 14.0F * c;
                    p.bodyX = Mth.lerp(c, 0.07F, 0.10F);
                    p.bodyY = Mth.lerp(c, -0.14F, 0.26F);
                    p.headAddX = -0.05F;
                    p.headAddY = -0.20F * c;

                    p.rightArmX = Mth.lerp(c, -0.45F, -0.82F);
                    p.rightArmY = Mth.lerp(c, -0.14F, -0.92F);
                    p.rightArmZ = Mth.lerp(c, 0.17F, -0.14F);
                    p.rightElbowX = Mth.lerp(c, -0.56F, -0.52F);

                    p.leftArmX = Mth.lerp(c, 0.14F, 0.28F);
                    p.leftArmY = 0.14F;
                    p.leftArmZ = -0.22F;
                    p.leftElbowX = -0.26F;

                    p.rightLegX = Mth.lerp(c, -0.21F, 0.20F);
                    p.leftLegX = Mth.lerp(c, 0.21F, -0.22F);
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(c, IDLE_RP, -102.0F);
                    p.rightBladeRollDeg = Mth.rotLerp(c, IDLE_RR, 14.0F);
                    p.rightBladeYawDeg = Mth.rotLerp(c, IDLE_RY, -104.0F);
                } else {
                    float sw = easeOutExpo(Mth.clamp((alpha - 0.28F) / 0.32F, 0.0F, 1.0F));
                    p.rootTranslateY = -0.09F;
                    p.rootYawDeg = Mth.lerp(sw, 14.0F, -32.0F);
                    p.bodyX = 0.12F;
                    p.bodyY = Mth.lerp(sw, 0.26F, -0.50F);
                    p.headAddX = -0.08F;
                    p.headAddY = Mth.lerp(sw, -0.20F, 0.44F);

                    p.rightArmX = Mth.lerp(sw, -0.82F, -1.24F);
                    p.rightArmY = Mth.lerp(sw, -0.92F, 0.68F);
                    p.rightArmZ = Mth.lerp(sw, -0.14F, 0.40F);
                    p.rightElbowX = Mth.lerp(sw, -0.52F, -0.24F);

                    p.leftArmX = Mth.lerp(sw, 0.28F, 0.62F);
                    p.leftArmY = 0.14F;
                    p.leftArmZ = -0.34F;
                    p.leftElbowX = -0.24F;

                    p.rightLegX = Mth.lerp(sw, 0.20F, -0.42F);
                    p.leftLegX = Mth.lerp(sw, -0.22F, 0.38F);
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(sw, -102.0F, HIT1_RP);
                    p.rightBladeRollDeg = Mth.rotLerp(sw, 14.0F, HIT1_RR);
                    p.rightBladeYawDeg = Mth.rotLerp(sw, -104.0F, HIT1_RY);
                    p.leftBladePitchDeg = Mth.rotLerp(sw, IDLE_LP, HIT1_LP);
                    p.leftBladeRollDeg = Mth.rotLerp(sw, IDLE_LR, HIT1_LR);
                    p.leftBladeYawDeg = Mth.rotLerp(sw, IDLE_LY, HIT1_LY);

                    if (alpha > 0.68F) {
                        blendRecoveryToCombatStance(p, (alpha - 0.68F) / 0.32F);
                    }
                }
            }
            case COMBO_2 -> {
                // HIT 2: Chém chéo Trên Phải -> Dưới Trái (0.35s / 7t), tay trái giữ vỏ cân bằng bên hông trái -> hồi easeInOutSine!
                if (alpha < 0.26F) {
                    float w = easeOutCubic(alpha / 0.26F);
                    p.rootTranslateY = -0.05F;
                    p.rootYawDeg = Mth.lerp(w, -24.0F, -36.0F);
                    p.bodyX = -0.04F * w;
                    p.bodyY = Mth.lerp(w, -0.40F, -0.60F);
                    p.headAddY = Mth.lerp(w, 0.34F, 0.50F);

                    p.rightArmX = Mth.lerp(w, -1.24F, -1.96F);
                    p.rightArmY = Mth.lerp(w, 0.58F, 0.42F);
                    p.rightArmZ = Mth.lerp(w, 0.38F, 0.32F);
                    p.rightElbowX = -0.42F;

                    p.leftArmX = Mth.lerp(w, 0.28F, 0.36F);
                    p.leftArmY = 0.12F;
                    p.leftArmZ = -0.26F;
                    p.leftElbowX = -0.26F;

                    p.rightLegX = -0.30F;
                    p.leftLegX = 0.26F;
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(w, HIT1_RP, -104.0F);
                    p.rightBladeRollDeg = Mth.rotLerp(w, HIT1_RR, -14.0F);
                    p.rightBladeYawDeg = Mth.rotLerp(w, HIT1_RY, 56.0F);
                } else {
                    float sw = easeOutExpo(Mth.clamp((alpha - 0.26F) / 0.30F, 0.0F, 1.0F));
                    p.rootTranslateY = Mth.lerp(sw, -0.05F, -0.10F);
                    p.rootYawDeg = Mth.lerp(sw, -36.0F, 30.0F);
                    p.bodyX = Mth.lerp(sw, -0.04F, 0.20F);
                    p.bodyY = Mth.lerp(sw, -0.60F, 0.52F);
                    p.headAddX = -0.12F * sw;
                    p.headAddY = Mth.lerp(sw, 0.50F, -0.46F);

                    p.rightArmX = Mth.lerp(sw, -1.96F, -0.76F);
                    p.rightArmY = Mth.lerp(sw, 0.42F, -0.74F);
                    p.rightArmZ = Mth.lerp(sw, 0.32F, -0.14F);
                    p.rightElbowX = Mth.lerp(sw, -0.42F, -0.34F);

                    p.leftArmX = Mth.lerp(sw, 0.36F, 0.56F);
                    p.leftArmY = 0.12F;
                    p.leftArmZ = -0.32F;
                    p.leftElbowX = -0.24F;

                    p.rightLegX = Mth.lerp(sw, -0.30F, 0.38F);
                    p.leftLegX = Mth.lerp(sw, 0.26F, -0.48F);
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(sw, -104.0F, HIT2_RP);
                    p.rightBladeRollDeg = Mth.rotLerp(sw, -14.0F, HIT2_RR);
                    p.rightBladeYawDeg = Mth.rotLerp(sw, 56.0F, HIT2_RY);

                    if (alpha > 0.68F) {
                        blendRecoveryToCombatStance(p, (alpha - 0.68F) / 0.32F);
                    }
                }
            }
            case COMBO_3 -> {
                // HIT 3: Hất ngược Dưới Trái -> Trên Phải (0.35s / 7t) -> hồi mượt easeInOutSine!
                if (alpha < 0.24F) {
                    float c = easeOutCubic(alpha / 0.24F);
                    p.rootTranslateY = Mth.lerp(c, -0.09F, -0.14F);
                    p.rootYawDeg = 32.0F;
                    p.bodyX = 0.22F;
                    p.bodyY = 0.52F;
                    p.headAddX = -0.16F;
                    p.headAddY = -0.46F;

                    p.rightArmX = -0.66F;
                    p.rightArmY = -0.78F;
                    p.rightArmZ = -0.18F;
                    p.rightElbowX = -0.42F;

                    p.leftArmX = 0.44F;
                    p.leftArmY = 0.12F;
                    p.leftArmZ = -0.30F;
                    p.leftElbowX = -0.24F;

                    p.rightLegX = 0.40F;
                    p.leftLegX = -0.48F;
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(c, HIT2_RP, -76.0F);
                    p.rightBladeRollDeg = Mth.rotLerp(c, HIT2_RR, -16.0F);
                    p.rightBladeYawDeg = Mth.rotLerp(c, HIT2_RY, -108.0F);
                } else {
                    float sw = easeOutExpo(Mth.clamp((alpha - 0.24F) / 0.28F, 0.0F, 1.0F));
                    p.rootTranslateY = Mth.lerp(sw, -0.14F, -0.02F);
                    p.rootYawDeg = Mth.lerp(sw, 32.0F, -32.0F);
                    p.bodyX = Mth.lerp(sw, 0.22F, -0.04F);
                    p.bodyY = Mth.lerp(sw, 0.52F, -0.52F);
                    p.headAddX = Mth.lerp(sw, -0.16F, 0.04F);
                    p.headAddY = Mth.lerp(sw, -0.46F, 0.46F);

                    p.rightArmX = Mth.lerp(sw, -0.66F, -1.58F);
                    p.rightArmY = Mth.lerp(sw, -0.78F, 0.24F);
                    p.rightArmZ = Mth.lerp(sw, -0.18F, 0.28F);
                    p.rightElbowX = Mth.lerp(sw, -0.42F, -0.30F);

                    p.leftArmX = Mth.lerp(sw, 0.44F, 0.28F);
                    p.leftArmY = 0.12F;
                    p.leftArmZ = -0.26F;
                    p.leftElbowX = -0.24F;

                    p.rightLegX = Mth.lerp(sw, 0.40F, -0.54F);
                    p.leftLegX = Mth.lerp(sw, -0.48F, 0.44F);
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(sw, -76.0F, HIT3_RP);
                    p.rightBladeRollDeg = Mth.rotLerp(sw, -16.0F, HIT3_RR);
                    p.rightBladeYawDeg = Mth.rotLerp(sw, -108.0F, HIT3_RY);

                    if (alpha > 0.68F) {
                        blendRecoveryToCombatStance(p, (alpha - 0.68F) / 0.32F);
                    }
                }
            }
            case COMBO_4 -> {
                // HIT 4: Bổ dọc dứt điểm toàn lực (0.55s / 11t) -> hồi mượt easeInOutSine về Thế Cầm Kiếm Chuẩn!
                p.legWeight = 0.86F;
                if (alpha < 0.32F) {
                    float w = easeOutCubic(alpha / 0.32F);
                    p.rootTranslateY = Mth.lerp(w, -0.02F, 0.05F);
                    p.rootYawDeg = Mth.lerp(w, -28.0F, 0.0F);
                    p.bodyX = Mth.lerp(w, -0.04F, -0.28F);
                    p.bodyY = Mth.lerp(w, -0.46F, 0.0F);
                    p.headAddX = -0.14F * w;
                    p.headAddY = Mth.lerp(w, 0.42F, 0.0F);

                    p.rightArmX = Mth.lerp(w, -1.58F, -2.78F);
                    p.rightArmY = Mth.lerp(w, 0.24F, -0.18F);
                    p.rightArmZ = Mth.lerp(w, 0.28F, 0.04F);
                    p.rightElbowX = -0.22F;

                    p.leftArmX = Mth.lerp(w, 0.28F, 0.42F);
                    p.leftArmY = 0.12F;
                    p.leftArmZ = -0.28F;
                    p.leftElbowX = -0.24F;

                    p.rightLegX = Mth.lerp(w, -0.54F, 0.14F);
                    p.leftLegX = Mth.lerp(w, 0.44F, -0.14F);
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(w, HIT3_RP, -136.0F);
                    p.rightBladeRollDeg = Mth.rotLerp(w, HIT3_RR, -8.0F);
                    p.rightBladeYawDeg = Mth.rotLerp(w, HIT3_RY, 0.0F);
                } else {
                    float slam = easeOutQuart(Mth.clamp((alpha - 0.32F) / 0.22F, 0.0F, 1.0F));
                    p.rootTranslateY = Mth.lerp(slam, 0.05F, -0.20F);
                    p.rootPitchDeg = -7.0F * slam;
                    p.bodyX = Mth.lerp(slam, -0.28F, 0.44F);
                    p.headAddX = Mth.lerp(slam, -0.14F, -0.30F);

                    p.rightArmX = Mth.lerp(slam, -2.78F, -0.58F);
                    p.rightArmY = -0.22F;
                    p.rightArmZ = 0.04F;
                    p.rightElbowX = Mth.lerp(slam, -0.22F, -0.28F);

                    p.leftArmX = Mth.lerp(slam, 0.42F, 0.56F);
                    p.leftArmY = 0.12F;
                    p.leftArmZ = -0.34F;
                    p.leftElbowX = -0.22F;

                    p.rightLegX = Mth.lerp(slam, 0.14F, -0.54F);
                    p.leftLegX = Mth.lerp(slam, -0.14F, 0.52F);
                    p.rightLegZ = 0.16F;
                    p.leftLegZ = -0.16F;

                    p.rightBladePitchDeg = Mth.rotLerp(slam, -136.0F, HIT4_RP);
                    p.rightBladeRollDeg = Mth.rotLerp(slam, -8.0F, HIT4_RR);
                    p.rightBladeYawDeg = Mth.rotLerp(slam, 0.0F, HIT4_RY);

                    if (alpha > 0.70F) {
                        blendRecoveryToCombatStance(p, (alpha - 0.70F) / 0.30F);
                    }
                }
            }
            case IAIJUTSU_DRAW -> {
                // RMB — Nhất Đao Huyết Nguyện (Flash Trắng Mù Lòa 10s + Lướt Chém 14 block) -> hồi mượt easeInOutSine!
                p.legWeight = 0.82F;
                if (alpha < 0.30F) {
                    float c = easeOutCubic(alpha / 0.30F);
                    p.rootTranslateY = Mth.lerp(c, -0.03F, -0.14F);
                    p.rootYawDeg = 22.0F * c;
                    p.bodyX = Mth.lerp(c, 0.07F, 0.26F);
                    p.bodyY = Mth.lerp(c, -0.14F, 0.34F);
                    p.headAddX = -0.20F * c;
                    p.headAddY = -0.28F * c;

                    p.rightArmX = Mth.lerp(c, -0.45F, -0.76F);
                    p.rightArmY = Mth.lerp(c, -0.14F, -0.80F);
                    p.rightArmZ = Mth.lerp(c, 0.17F, -0.14F);
                    p.rightElbowX = -0.60F;

                    p.leftArmX = Mth.lerp(c, 0.14F, -0.28F);
                    p.leftArmY = 0.26F;
                    p.leftArmZ = -0.18F;
                    p.leftElbowX = -0.44F;

                    p.rightLegX = 0.24F * c;
                    p.leftLegX = -0.26F * c;
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(c, IDLE_RP, -108.0F);
                    p.rightBladeRollDeg = Mth.rotLerp(c, IDLE_RR, 16.0F);
                    p.rightBladeYawDeg = Mth.rotLerp(c, IDLE_RY, -110.0F);
                    p.fovOffsetDeg = -6.0F * c;
                } else {
                    float draw = easeOutExpo(Mth.clamp((alpha - 0.30F) / 0.26F, 0.0F, 1.0F));
                    p.rootTranslateY = Mth.lerp(draw, -0.14F, -0.06F);
                    p.rootYawDeg = Mth.lerp(draw, 22.0F, -36.0F);
                    p.bodyX = Mth.lerp(draw, 0.26F, 0.14F);
                    p.bodyY = Mth.lerp(draw, 0.34F, -0.54F);
                    p.headAddX = -p.bodyX * 0.65F;
                    p.headAddY = -p.bodyY * 0.70F;

                    p.rightArmX = Mth.lerp(draw, -0.76F, -1.26F);
                    p.rightArmY = Mth.lerp(draw, -0.80F, 0.78F);
                    p.rightArmZ = Mth.lerp(draw, -0.14F, 0.44F);
                    p.rightElbowX = Mth.lerp(draw, -0.60F, -0.20F);

                    p.leftArmX = Mth.lerp(draw, -0.28F, 0.68F);
                    p.leftArmY = 0.16F;
                    p.leftArmZ = -0.38F;
                    p.leftElbowX = -0.24F;

                    p.rightLegX = Mth.lerp(draw, 0.24F, -0.44F);
                    p.leftLegX = Mth.lerp(draw, -0.26F, 0.42F);
                    p.rightLegZ = 0.14F;
                    p.leftLegZ = -0.14F;

                    p.rightBladePitchDeg = Mth.rotLerp(draw, -108.0F, HIT1_RP);
                    p.rightBladeRollDeg = Mth.rotLerp(draw, 16.0F, HIT1_RR);
                    p.rightBladeYawDeg = Mth.rotLerp(draw, -110.0F, HIT1_RY);
                    p.leftBladePitchDeg = Mth.rotLerp(draw, IDLE_LP, HIT1_LP);
                    p.leftBladeRollDeg = Mth.rotLerp(draw, IDLE_LR, HIT1_LR);
                    p.leftBladeYawDeg = Mth.rotLerp(draw, IDLE_LY, HIT1_LY);
                    p.fovOffsetDeg = Mth.lerp(draw, -6.0F, 9.0F) * (1.0F - Mth.clamp((alpha - 0.66F) / 0.34F, 0.0F, 1.0F));

                    if (alpha > 0.72F) {
                        blendRecoveryToCombatStance(p, (alpha - 0.72F) / 0.28F);
                    }
                }
            }
            case BLOOD_OATH_AWAKEN -> {
                // [R] — Huyết Thệ Yêu Đao -> trả mượt easeInOutSine về Thế Cầm Kiếm Chuẩn!
                float b = easeOutQuart(Mth.clamp(alpha / 0.38F, 0.0F, 1.0F));
                p.legWeight = 0.72F;
                p.bodyX = -0.10F * b;
                p.rightArmX = -0.42F * b;
                p.rightArmZ = 0.72F * b;
                p.rightElbowX = -0.25F;
                p.leftArmX = -0.26F * b;
                p.leftArmZ = -0.72F * b;
                p.leftElbowX = -0.25F;
                p.rightLegZ = 0.12F;
                p.leftLegZ = -0.12F;
                p.rightBladePitchDeg = HIT1_RP;
                p.rightBladeRollDeg = HIT1_RR;
                p.rightBladeYawDeg = HIT1_RY;
                p.fovOffsetDeg = Mth.sin(b * Mth.PI) * 8.0F * (1.0F - Mth.clamp((alpha - 0.50F) / 0.50F, 0.0F, 1.0F));
                if (alpha > 0.48F) {
                    blendRecoveryToCombatStance(p, (alpha - 0.48F) / 0.52F);
                }
            }
            case DRAW_STANCE, CHIBURI_SHEATHE -> fillCombatStancePose(p);
        }
    }

    private static float easeInOutSine(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return -(Mth.cos(Mth.PI * x) - 1.0F) * 0.5F;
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
        return x >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }
}

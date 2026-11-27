package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.combat.CrimsonPolearmMoveType;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Hệ thống Rig Animation Toàn Thân 2 Hình Thái cho **Crimson Moon's Semblance (`crimson_polearm` — Arlecchino)**:
 * - **Dạng Thương (`25°` Right):** Dựng chéo uy nghi bên phải, mũi chuôi cách đất an toàn (`buttY=0.28`), khóa khuỷu 1 trục.
 * - **Dạng Lưỡi Hái (Shoulder Carry):** Vắt chéo cao qua vai phải trong khoảng trống sau lưng (`headClr=3.9px`), lưỡi trăng đỏ rực sau vai.
 * - **Biến Hình (`transform_to_scythe` `0.32s easeOutBack` / `transform_to_spear` `0.24s`):** Đồng bộ 1:1 góc xoay cổ tay và độ bung bản lề `scythe_hinge`.
 * - **Combo 3 Đòn (`SPEAR_1..3` & `SCYTHE_1..3`) + Sprint mượt:** 100% Zero-Jitter (`0` bob, `0` camera roll wobble, `1-DOF elbows`).
 */
public final class CrimsonPolearmAnimManager {
    private static final float STANCE_BLEND_OUT = 0.22F;
    private static final float FORM_BLEND_RATE = 0.20F;
    private static final float SPRINT_BLEND_IN = 0.20F;
    private static final float SPRINT_BLEND_OUT = 0.18F;

    // === DẠNG THƯƠNG (`ARLECCHINO_SPEAR_25`) — Solved 1:1 from BuildCrimsonPolearmAssets ===
    private static final float SPEAR_R_ARM_X = -22.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_R_ARM_Y = 6.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_R_ARM_Z = 20.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_R_ELB_X = -48.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_L_ARM_X = -8.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_L_ARM_Y = -4.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_L_ARM_Z = -14.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_L_ELB_X = -22.0F * Mth.DEG_TO_RAD;
    private static final float SPEAR_BP = -5.46F;
    private static final float SPEAR_BR = -35.37F;
    private static final float SPEAR_BY = -142.07F;
    private static final float SPEAR_OFF_X = -0.011F;
    private static final float SPEAR_OFF_Y = 0.131F;
    private static final float SPEAR_OFF_Z = -0.112F;

    // === DẠNG LƯỠI HÁI (`ARLECCHINO_SCYTHE_SHOULDER`, headClr=3.9px) — Solved 1:1 ===
    private static final float SCYTHE_R_ARM_X = -38.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_R_ARM_Y = 6.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_R_ARM_Z = 36.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_R_ELB_X = -78.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_L_ARM_X = -10.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_L_ARM_Y = 6.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_L_ARM_Z = -18.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_L_ELB_X = -24.0F * Mth.DEG_TO_RAD;
    private static final float SCYTHE_BP = 33.97F;
    private static final float SCYTHE_BR = -24.05F;
    private static final float SCYTHE_BY = 120.12F;
    private static final float SCYTHE_OFF_X = -0.138F;
    private static final float SCYTHE_OFF_Y = 0.093F;
    private static final float SCYTHE_OFF_Z = -0.056F;

    private static final class PlayerState {
        float prevStanceBlend = 0.0F;
        float stanceBlend = 0.0F;
        float prevFormBlend = 0.0F;
        float formBlend = 0.0F;
        float prevSprintBlend = 0.0F;
        float sprintBlend = 0.0F;
        long sprintGraceUntilTick = -1000L;

        boolean attacking = false;
        CrimsonPolearmMoveType moveType = CrimsonPolearmMoveType.SPEAR_1;
        long startTick = -1000L;
        float durationTicks = 6.4F;
        boolean hasTransitionFrom = false;

        final FullBodyPose idlePose = new FullBodyPose();
        final FullBodyPose blendFromPose = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();
        final FullBodyPose reusablePose = new FullBodyPose();
        long lastSeenTick = 0L;

        float getStance(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevStanceBlend, stanceBlend), 0.0F, 1.0F);
        }

        float getForm(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevFormBlend, formBlend), 0.0F, 1.0F);
        }

        float getSprint(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSprintBlend, sprintBlend), 0.0F, 1.0F);
        }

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

    private static final Map<Integer, PlayerState> STATES = new HashMap<>();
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

    /**
     * Độ bung tỷ lệ `[0..1.14..1.0]` (`easeOutBack` trong `0.32s`) của bản lề `scythe_hinge`!
     */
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

    /**
     * Góc xoay mở nhẹ `-26° -> 0°` của khớp bản lề `scythe_hinge` trong pha biến hình!
     */
    public static float getScytheHingeTiltRad(int entityId, ItemStack stack, float partialTick) {
        PlayerState st = (entityId != -1) ? STATES.get(entityId) : null;
        if (st != null && st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            if (st.moveType == CrimsonPolearmMoveType.TRANSFORM_TO_SCYTHE) {
                return Mth.lerp(easeOutBack(alpha), -26.0F * Mth.DEG_TO_RAD, 0.0F);
            }
            if (st.moveType == CrimsonPolearmMoveType.TRANSFORM_TO_SPEAR) {
                return Mth.lerp(smootherstep(alpha), 0.0F, -26.0F * Mth.DEG_TO_RAD);
            }
        }
        return 0.0F;
    }

    public static void clearAll() {
        STATES.clear();
    }

    public static void triggerMove(int playerId, CrimsonPolearmMoveType move, float durationTicks) {
        PlayerState st = STATES.computeIfAbsent(playerId, id -> new PlayerState());
        st.lastSeenTick = clientTick;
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
        st.durationTicks = Mth.clamp(durationTicks, 4.5F, 24.0F);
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
                st.formBlend = scythe ? 1.0F : 0.0F;
                st.prevFormBlend = st.formBlend;
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.prevStanceBlend = st.stanceBlend;
            st.prevFormBlend = st.formBlend;
            st.prevSprintBlend = st.sprintBlend;

            if (ready) {
                // Zero-Jitter Standard: khóa tức thì stance = 1.0F ngay trên frame 0!
                st.stanceBlend = 1.0F;
                st.prevStanceBlend = 1.0F;
                boolean targetScythe = CrimsonPolearmItem.isScytheForm(player.getMainHandItem());
                st.formBlend = targetScythe
                        ? Math.min(1.0F, st.formBlend + FORM_BLEND_RATE)
                        : Math.max(0.0F, st.formBlend - FORM_BLEND_RATE);

                boolean movingFast = player.walkAnimation.speed() > 0.22F
                        || player.getDeltaMovement().horizontalDistanceSqr() > 0.008;
                boolean sprintingNow = !player.isCrouching() && player.isSprinting() && movingFast;
                if (sprintingNow) {
                    st.sprintGraceUntilTick = clientTick + 6L;
                }
                boolean sprintActive = !player.isCrouching() && (sprintingNow
                        || (clientTick <= st.sprintGraceUntilTick && movingFast));
                st.sprintBlend = sprintActive
                        ? Math.min(1.0F, st.sprintBlend + SPRINT_BLEND_IN)
                        : Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);
            } else {
                ItemStack main = player.getMainHandItem();
                if (main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.TOGETSU)
                        || main.is(ModItems.EXCALIBUR) || main.is(ModItems.SEA_TRIDENT)
                        || main.is(ModItems.MURAMASA)) {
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
            STATES.entrySet().removeIf(e -> {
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
            st.stanceBlend = 1.0F;
            st.prevStanceBlend = 1.0F;
            boolean scytheInit = CrimsonPolearmItem.isScytheForm(player.getMainHandItem());
            st.formBlend = scytheInit ? 1.0F : 0.0F;
            st.prevFormBlend = st.formBlend;
            st.lastSeenTick = clientTick;
            STATES.put(player.getId(), st);
        } else if (isHoldingCrimsonPolearm(player)) {
            st.stanceBlend = 1.0F;
            st.prevStanceBlend = 1.0F;
        }

        float stance = st.getStance(partialTick);
        if (stance <= 0.002F) {
            st.lastComputedPose.reset();
            return null;
        }

        float sSmooth = smootherstep(stance);
        float fSmooth = smootherstep(st.getForm(partialTick));
        float spSmooth = smootherstep(st.getSprint(partialTick));
        float walkSpeed = player.walkAnimation.speed(partialTick);

        FullBodyPose pose = st.reusablePose;
        pose.reset();
        buildIdlePose(st.idlePose, sSmooth, fSmooth, spSmooth, walkSpeed, player.isCrouching());
        pose.copyFrom(st.idlePose);

        if (st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            applyActionPose(pose, st.idlePose, st.moveType, alpha, walkSpeed, spSmooth);
            if (alpha < 0.12F) {
                float enterT = smootherstep(alpha / 0.12F);
                pose.blendFrom(st.hasTransitionFrom ? st.blendFromPose : st.idlePose, enterT);
            } else if (alpha > 0.74F) {
                float backT = smootherstep((alpha - 0.74F) / 0.26F);
                pose.blendFrom(st.idlePose, 1.0F - backT);
                pose.isAttacking = true;
            }
        }

        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    private static void buildIdlePose(FullBodyPose out, float stance, float form, float sprint,
                                      float walkSpeed, boolean crouching) {
        out.reset();
        float moveWeight = Mth.clamp(walkSpeed * 1.35F, 0.0F, 1.0F);
        float idleLeg = Mth.clamp(1.0F - moveWeight * 1.20F, 0.0F, 1.0F) * (1.0F - sprint);
        float crouchScale = crouching ? 0.55F : 1.0F;

        // Nội suy mượt giữa Dạng Thương (`form = 0`) <-> Dạng Lưỡi Hái vắt vai (`form = 1`)!
        float rootYaw = Mth.lerp(form, -8.0F, -12.0F) * (1.0F - moveWeight * 0.40F);
        float rootY = Mth.lerp(form, -0.02F, -0.03F) * crouchScale;
        float bodyX = (4.0F * Mth.DEG_TO_RAD) * crouchScale;
        float bodyY = Mth.lerp(form, -10.0F, -12.0F) * Mth.DEG_TO_RAD * (1.0F - moveWeight * 0.45F);
        float headX = (-4.0F * Mth.DEG_TO_RAD) * crouchScale;
        float headY = rootYaw * Mth.DEG_TO_RAD;

        float rArmX = Mth.lerp(form, SPEAR_R_ARM_X, SCYTHE_R_ARM_X);
        float rArmY = Mth.lerp(form, SPEAR_R_ARM_Y, SCYTHE_R_ARM_Y);
        float rArmZ = Mth.lerp(form, SPEAR_R_ARM_Z, SCYTHE_R_ARM_Z);
        float rElbX = Mth.lerp(form, SPEAR_R_ELB_X, SCYTHE_R_ELB_X);

        float lArmX = Mth.lerp(form, SPEAR_L_ARM_X, SCYTHE_L_ARM_X);
        float lArmY = Mth.lerp(form, SPEAR_L_ARM_Y, SCYTHE_L_ARM_Y);
        float lArmZ = Mth.lerp(form, SPEAR_L_ARM_Z, SCYTHE_L_ARM_Z);
        float lElbX = Mth.lerp(form, SPEAR_L_ELB_X, SCYTHE_L_ELB_X);

        float bP = Mth.rotLerp(form, SPEAR_BP, SCYTHE_BP);
        float bR = Mth.rotLerp(form, SPEAR_BR, SCYTHE_BR);
        float bY = Mth.rotLerp(form, SPEAR_BY, SCYTHE_BY);
        float offX = Mth.lerp(form, SPEAR_OFF_X, SCYTHE_OFF_X);
        float offY = Mth.lerp(form, SPEAR_OFF_Y, SCYTHE_OFF_Y);
        float offZ = Mth.lerp(form, SPEAR_OFF_Z, SCYTHE_OFF_Z);

        // Sprint thanh thoát cho cả 2 dạng (không lật gimbal 180°, không rung vũ khí!)
        if (sprint > 0.001F) {
            rootYaw = Mth.lerp(sprint, rootYaw, 0.0F);
            rootY = Mth.lerp(sprint, rootY, -0.06F);
            bodyX = Mth.lerp(sprint, bodyX, 16.0F * Mth.DEG_TO_RAD);
            bodyY = Mth.lerp(sprint, bodyY, -6.0F * Mth.DEG_TO_RAD);
            headX = Mth.lerp(sprint, headX, -12.0F * Mth.DEG_TO_RAD);
            headY = Mth.lerp(sprint, headY, 0.0F);

            rArmX = Mth.lerp(sprint, rArmX, Mth.lerp(form, 18.0F, -28.0F) * Mth.DEG_TO_RAD);
            rArmY = Mth.lerp(sprint, rArmY, 8.0F * Mth.DEG_TO_RAD);
            rArmZ = Mth.lerp(sprint, rArmZ, Mth.lerp(form, 24.0F, 34.0F) * Mth.DEG_TO_RAD);
            rElbX = Mth.lerp(sprint, rElbX, Mth.lerp(form, -26.0F, -72.0F) * Mth.DEG_TO_RAD);

            lArmX = Mth.lerp(sprint, lArmX, -24.0F * Mth.DEG_TO_RAD);
            lArmZ = Mth.lerp(sprint, lArmZ, -14.0F * Mth.DEG_TO_RAD);
            lElbX = Mth.lerp(sprint, lElbX, -32.0F * Mth.DEG_TO_RAD);
        }

        out.rootYawDeg = rootYaw * stance;
        out.rootPitchDeg = 0.0F;
        out.rootTranslateY = rootY * stance;
        out.bodyX = bodyX * stance;
        out.bodyY = bodyY * stance;
        out.bodyZ = 0.0F;
        out.headAddX = headX * stance;
        out.headAddY = headY * stance;
        out.headAddZ = 0.0F;

        out.rightArmX = rArmX;
        out.rightArmY = rArmY;
        out.rightArmZ = rArmZ;
        out.leftArmX = lArmX;
        out.leftArmY = lArmY;
        out.leftArmZ = lArmZ;

        out.elbowWeight = stance;
        out.rightElbowX = rElbX;
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.leftElbowX = lElbX;
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;

        out.armWeight = stance;
        out.rightBladePitchDeg = bP;
        out.rightBladeRollDeg = bR;
        out.rightBladeYawDeg = bY;
        out.rightBladeOffX = offX * stance;
        out.rightBladeOffY = offY * stance;
        out.rightBladeOffZ = offZ * stance;

        out.rightLegX = -14.0F * Mth.DEG_TO_RAD;
        out.rightLegZ = 10.0F * Mth.DEG_TO_RAD;
        out.leftLegX = 14.0F * Mth.DEG_TO_RAD;
        out.leftLegZ = -10.0F * Mth.DEG_TO_RAD;
        out.legWeight = idleLeg * stance;
    }

    private static void applyActionPose(FullBodyPose out, FullBodyPose idle, CrimsonPolearmMoveType move,
                                        float alpha, float walkSpeed, float sprint) {
        float moveWeight = Mth.clamp(walkSpeed * 1.35F, 0.0F, 1.0F);
        float runDamp = 1.0F - moveWeight * 0.45F;
        float legW = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);

        out.isAttacking = true;
        out.armWeight = 1.0F;
        out.elbowWeight = 1.0F;
        out.rightElbowY = out.rightElbowZ = 0.0F;
        out.leftElbowY = out.leftElbowZ = 0.0F;
        out.firstPersonCameraRollDeg = 0.0F;

        switch (move) {
            case TRANSFORM_TO_SCYTHE -> {
                // Xoay nhẹ cổ tay đưa thương vòng ra sau vai phải đồng bộ `0.32s easeOutBack` bung lưỡi hái!
                float t = easeOutBack(alpha);
                float cl = Mth.clamp(t, 0.0F, 1.0F);
                out.rootYawDeg = Mth.lerp(cl, -8.0F, -12.0F);
                out.rootTranslateY = Mth.lerp(cl, -0.02F, -0.03F);
                out.bodyX = 4.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(cl, -10.0F, -12.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -4.0F * Mth.DEG_TO_RAD;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(cl, SPEAR_R_ARM_X, SCYTHE_R_ARM_X) - 0.18F * Mth.sin(alpha * Mth.PI);
                out.rightArmY = Mth.lerp(cl, SPEAR_R_ARM_Y, SCYTHE_R_ARM_Y);
                out.rightArmZ = Mth.lerp(cl, SPEAR_R_ARM_Z, SCYTHE_R_ARM_Z);
                out.rightElbowX = Mth.lerp(cl, SPEAR_R_ELB_X, SCYTHE_R_ELB_X);
                out.leftArmX = Mth.lerp(cl, SPEAR_L_ARM_X, SCYTHE_L_ARM_X);
                out.leftArmY = Mth.lerp(cl, SPEAR_L_ARM_Y, SCYTHE_L_ARM_Y);
                out.leftArmZ = Mth.lerp(cl, SPEAR_L_ARM_Z, SCYTHE_L_ARM_Z);
                out.leftElbowX = Mth.lerp(cl, SPEAR_L_ELB_X, SCYTHE_L_ELB_X);

                out.rightBladePitchDeg = Mth.rotLerp(cl, SPEAR_BP, SCYTHE_BP);
                out.rightBladeRollDeg = Mth.rotLerp(cl, SPEAR_BR, SCYTHE_BR);
                out.rightBladeYawDeg = Mth.rotLerp(cl, SPEAR_BY, SCYTHE_BY);
                out.rightBladeOffX = Mth.lerp(cl, SPEAR_OFF_X, SCYTHE_OFF_X);
                out.rightBladeOffY = Mth.lerp(cl, SPEAR_OFF_Y, SCYTHE_OFF_Y);
                out.rightBladeOffZ = Mth.lerp(cl, SPEAR_OFF_Z, SCYTHE_OFF_Z);
                out.legWeight = legW;
            }
            case TRANSFORM_TO_SPEAR -> {
                float t = smootherstep(alpha);
                out.rootYawDeg = Mth.lerp(t, -12.0F, -8.0F);
                out.rootTranslateY = Mth.lerp(t, -0.03F, -0.02F);
                out.bodyX = 4.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(t, -12.0F, -10.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -4.0F * Mth.DEG_TO_RAD;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(t, SCYTHE_R_ARM_X, SPEAR_R_ARM_X);
                out.rightArmY = Mth.lerp(t, SCYTHE_R_ARM_Y, SPEAR_R_ARM_Y);
                out.rightArmZ = Mth.lerp(t, SCYTHE_R_ARM_Z, SPEAR_R_ARM_Z);
                out.rightElbowX = Mth.lerp(t, SCYTHE_R_ELB_X, SPEAR_R_ELB_X);
                out.leftArmX = Mth.lerp(t, SCYTHE_L_ARM_X, SPEAR_L_ARM_X);
                out.leftArmY = Mth.lerp(t, SCYTHE_L_ARM_Y, SPEAR_L_ARM_Y);
                out.leftArmZ = Mth.lerp(t, SCYTHE_L_ARM_Z, SPEAR_L_ARM_Z);
                out.leftElbowX = Mth.lerp(t, SCYTHE_L_ELB_X, SPEAR_L_ELB_X);

                out.rightBladePitchDeg = Mth.rotLerp(t, SCYTHE_BP, SPEAR_BP);
                out.rightBladeRollDeg = Mth.rotLerp(t, SCYTHE_BR, SPEAR_BR);
                out.rightBladeYawDeg = Mth.rotLerp(t, SCYTHE_BY, SPEAR_BY);
                out.rightBladeOffX = Mth.lerp(t, SCYTHE_OFF_X, SPEAR_OFF_X);
                out.rightBladeOffY = Mth.lerp(t, SCYTHE_OFF_Y, SPEAR_OFF_Y);
                out.rightBladeOffZ = Mth.lerp(t, SCYTHE_OFF_Z, SPEAR_OFF_Z);
                out.legWeight = legW;
            }
            case SPEAR_1 -> {
                float s = easeOutExpo(Mth.clamp(alpha / 0.56F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, -18.0F, -10.0F) * runDamp;
                out.rootYawDeg = rootYaw;
                out.rootTranslateY = -0.06F * runDamp;
                out.bodyX = 14.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 18.0F, -14.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -10.0F * Mth.DEG_TO_RAD;
                out.headAddY = rootYaw * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(s, -26.0F, -84.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 14.0F, -4.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 22.0F, 6.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -64.0F, -10.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = 12.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -22.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -26.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, SPEAR_BP, -6.0F);
                out.rightBladeRollDeg = Mth.rotLerp(s, SPEAR_BR, 0.0F);
                out.rightBladeYawDeg = Mth.rotLerp(s, SPEAR_BY, 180.0F);
                out.rightBladeOffX = 0.0F;
                out.rightBladeOffY = 0.14F;
                out.rightBladeOffZ = 0.0F;

                out.legWeight = legW;
                out.rightLegX = 24.0F * Mth.DEG_TO_RAD;
                out.leftLegX = -26.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 10.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -10.0F * Mth.DEG_TO_RAD;
            }
            case SPEAR_2 -> {
                float s = easeOutExpo(Mth.clamp(alpha / 0.58F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, -16.0F, 20.0F) * runDamp;
                out.rootYawDeg = rootYaw;
                out.rootTranslateY = -0.06F * runDamp;
                out.bodyX = 12.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 18.0F, -22.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -8.0F * Mth.DEG_TO_RAD;
                out.headAddY = rootYaw * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(s, -66.0F, -58.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 36.0F, -44.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 26.0F, -10.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = -18.0F * Mth.DEG_TO_RAD;

                out.leftArmX = 10.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -24.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -24.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = -20.0F;
                out.rightBladeRollDeg = Mth.rotLerp(s, -44.0F, 48.0F);
                out.rightBladeYawDeg = 180.0F;
                out.rightBladeOffX = 0.0F;
                out.rightBladeOffY = 0.14F;
                out.rightBladeOffZ = 0.0F;

                out.legWeight = legW;
                out.rightLegX = -22.0F * Mth.DEG_TO_RAD;
                out.leftLegX = 24.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 12.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -12.0F * Mth.DEG_TO_RAD;
            }
            case SPEAR_3 -> {
                float s = easeOutExpo(Mth.clamp((alpha - 0.12F) / 0.46F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, -24.0F, 12.0F) * runDamp;
                out.rootYawDeg = rootYaw;
                out.rootTranslateY = -0.10F * runDamp;
                out.bodyX = 20.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 22.0F, -16.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -14.0F * Mth.DEG_TO_RAD;
                out.headAddY = rootYaw * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(s, -36.0F, -92.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 18.0F, -6.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 24.0F, 4.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -58.0F, -8.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = 18.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -28.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -26.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = -4.0F;
                out.rightBladeRollDeg = 0.0F;
                out.rightBladeYawDeg = 180.0F;
                out.rightBladeOffX = 0.0F;
                out.rightBladeOffY = 0.12F;
                out.rightBladeOffZ = 0.0F;

                out.legWeight = legW;
                out.rightLegX = 32.0F * Mth.DEG_TO_RAD;
                out.leftLegX = -34.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 12.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -12.0F * Mth.DEG_TO_RAD;
            }
            case SCYTHE_1 -> {
                // Wide Right -> Left Blood Moon Reap!
                float s = easeOutExpo(Mth.clamp((alpha - 0.08F) / 0.50F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, -22.0F, 26.0F) * runDamp;
                out.rootYawDeg = rootYaw;
                out.rootTranslateY = -0.07F * runDamp;
                out.bodyX = 14.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 20.0F, -26.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -10.0F * Mth.DEG_TO_RAD;
                out.headAddY = rootYaw * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(s, -86.0F, -54.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 42.0F, -48.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 36.0F, -12.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -34.0F, -16.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = 12.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -26.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -26.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, -32.0F, -18.0F);
                out.rightBladeRollDeg = Mth.rotLerp(s, -58.0F, 52.0F);
                out.rightBladeYawDeg = Mth.rotLerp(s, 140.0F, 195.0F);
                out.rightBladeOffX = 0.0F;
                out.rightBladeOffY = 0.08F;
                out.rightBladeOffZ = 0.0F;

                out.legWeight = legW;
                out.rightLegX = -24.0F * Mth.DEG_TO_RAD;
                out.leftLegX = 26.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 12.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -12.0F * Mth.DEG_TO_RAD;
            }
            case SCYTHE_2 -> {
                // Reverse Rising Left -> Upper-Right Crescent Slash!
                float s = easeOutExpo(Mth.clamp((alpha - 0.08F) / 0.50F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, 22.0F, -26.0F) * runDamp;
                out.rootYawDeg = rootYaw;
                out.rootTranslateY = -0.06F * runDamp;
                out.bodyX = 12.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, -22.0F, 24.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -8.0F * Mth.DEG_TO_RAD;
                out.headAddY = rootYaw * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(s, -46.0F, -84.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, -44.0F, 42.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, -12.0F, 32.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -26.0F, -18.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = -16.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -28.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -28.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, -22.0F, -36.0F);
                out.rightBladeRollDeg = Mth.rotLerp(s, 54.0F, -56.0F);
                out.rightBladeYawDeg = Mth.rotLerp(s, 190.0F, 140.0F);
                out.rightBladeOffX = 0.0F;
                out.rightBladeOffY = 0.08F;
                out.rightBladeOffZ = 0.0F;

                out.legWeight = legW;
                out.rightLegX = 22.0F * Mth.DEG_TO_RAD;
                out.leftLegX = -24.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 12.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -12.0F * Mth.DEG_TO_RAD;
            }
            case SCYTHE_3 -> {
                // Heavy Crimson Moon Overhead Execution Cleave!
                float rise = smootherstep(Mth.clamp(alpha / 0.24F, 0.0F, 1.0F));
                float slam = easeOutExpo(Mth.clamp((alpha - 0.22F) / 0.36F, 0.0F, 1.0F));
                float hop = Mth.sin(Mth.clamp(alpha / 0.48F, 0.0F, 1.0F) * Mth.PI) * 0.14F * runDamp;

                out.rootYawDeg = Mth.lerp(slam, -14.0F * rise, 16.0F);
                out.rootTranslateY = hop - 0.10F * slam * runDamp;
                out.bodyX = Mth.lerp(slam, -6.0F * rise, 22.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(slam, 14.0F * rise, -18.0F) * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(slam, 4.0F * rise, -16.0F) * Mth.DEG_TO_RAD;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(slam, -148.0F * rise, -42.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(slam, 12.0F * rise, -24.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(slam, 18.0F * rise, 4.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(slam, -36.0F * rise, -14.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = Mth.lerp(slam, -44.0F * rise, 24.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = -26.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -28.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(slam, -24.0F, -12.0F);
                out.rightBladeRollDeg = Mth.rotLerp(slam, -18.0F, 18.0F);
                out.rightBladeYawDeg = 180.0F;
                out.rightBladeOffX = 0.0F;
                out.rightBladeOffY = 0.08F;
                out.rightBladeOffZ = 0.0F;

                out.legWeight = Math.max(legW, hop > 0.01F ? 0.85F : 0.0F);
                out.rightLegX = Mth.lerp(slam, -18.0F, -30.0F) * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(slam, 22.0F, 34.0F) * Mth.DEG_TO_RAD;
                out.rightLegZ = 12.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -12.0F * Mth.DEG_TO_RAD;
            }
        }
    }

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }

    private static float easeOutBack(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float u = x - 1.0F;
        return 1.0F + c3 * u * u * u + c1 * u * u;
    }
}

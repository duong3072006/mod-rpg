package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.SeaWeaponsVfxRenderer;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import com.abyssalrpg.registry.ModItems;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Cầu nối trung tâm giữa các Mixin và bộ rig thích ứng 1-Tay / 2-Tay của **Hải Thần Đinh Ba**.
 */
public final class AbyssalMixinBridge {
    private static final float STANCE_FADE_OUT = 0.22F;
    private static final float SPRINT_BLEND_RATE = 0.36F; // Smooth 2-3 ticks transition out of shoulder-rest
    private static final float GUARD_BLEND_RATE = 0.35F;  // Smooth 2-3 ticks transition into 2H Cross-Shaft Guard
    private static final float AIR_BLEND_RATE = 0.26F;

    private static final Int2ObjectOpenHashMap<AbyssalComboState> STATES = new Int2ObjectOpenHashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private AbyssalMixinBridge() {
    }

    public static long getClientTick() {
        return clientTick;
    }

    public static AbyssalLoadout getLoadout(@Nullable Player player) {
        return AbyssalLoadout.resolve(player);
    }

    public static boolean isHoldingAbyssal(@Nullable Player player) {
        return AbyssalLoadout.resolve(player).isActive();
    }

    /** Chặn hoàn toàn dáng giơ tay ném đinh ba mặc định (`UseAnim.SPEAR` / `ArmPose.THROW_SPEAR`) & `attackTime` vanilla! */
    public static boolean shouldSuppressVanillaSpearPose(@Nullable Player player) {
        return AbyssalLoadout.resolve(player).isActive();
    }

    public static boolean shouldMirrorLanternOffhand(@Nullable Player player) {
        if (player == null || !player.getMainHandItem().is(ModItems.SEA_TRIDENT)) {
            return false;
        }
        if (!player.getOffhandItem().isEmpty()) {
            return false;
        }
        return !shouldHideOffhandItem(player);
    }

    /** Không còn trạng thái đỡ 2 tay nên không bao giờ ẩn Lồng Đèn Biển / item tay phụ. */
    public static boolean shouldHideOffhandItem(@Nullable Player player) {
        return false;
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null && st.stance > 0.002F) ? st.lastComputedPose : null;
    }

    public static float getActionProgress(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null && st.isActive(clientTick, pt)) ? st.getAlpha(clientTick, pt) : 0.0F;
    }

    public static AbyssalActionType getActionType(int playerId) {
        return getActionType(playerId, 0.0F);
    }

    public static AbyssalActionType getActionType(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null && st.isActive(clientTick, pt)) ? st.action : AbyssalActionType.IDLE;
    }

    public static long getActionStartTick(int playerId) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null) ? st.startTick : -1000L;
    }

    public static float getActionElapsed(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null && st.isActive(clientTick, pt)) ? st.getElapsed(clientTick, pt) : 0.0F;
    }

    public static float getActionDurationTicks(int playerId) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null) ? st.durationTicks : 10.0F;
    }

    public static SeaWeaponsMoveType getMoveType(int playerId) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null) ? st.action.toMoveTypeOrDefault() : SeaWeaponsMoveType.TIDAL_COMMAND;
    }

    public static float getSprintBlend(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return st != null ? AbyssalMotionEvaluator.smootherstep(st.getSprint(pt) * st.getStance(pt)) : 0.0F;
    }

    public static float getGuardBlend(int playerId, float pt) {
        return 0.0F;
    }

    public static float getFirstPersonGuardProgress(int playerId, float pt) {
        return 0.0F;
    }

    public static float getGuardRecoil(int playerId) {
        return 0.0F;
    }

    public static float getCrouchBlend(int playerId, float pt) {
        return 0.0F;
    }

    public static float getAirBlend(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return st != null ? AbyssalMotionEvaluator.smoothstep(st.getAir(pt) * st.getStance(pt)) : 0.0F;
    }

    public static float getCastGlowBoost(int playerId, boolean isLantern) {
        return getCastGlowBoost(playerId, isLantern, 0.0F);
    }

    public static float getCastGlowBoost(int playerId, boolean isLantern, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, pt)) {
            return 0.0F;
        }
        return AbyssalMotionEvaluator.getGlowBoost(st.action, st.getAlpha(clientTick, pt), isLantern);
    }

    public static boolean isPlunging(int playerId) {
        return false;
    }

    public static void triggerAction(int playerId, AbyssalActionType action, float durationTicks) {
        AbyssalComboState st = STATES.computeIfAbsent(playerId, id -> new AbyssalComboState());
        st.startAction(action, durationTicks, clientTick);
    }

    public static void triggerMove(int playerId, SeaWeaponsMoveType move, float durationTicks) {
        triggerAction(playerId, AbyssalActionType.fromMoveType(move), durationTicks);
    }

    public static void startPlunge(int playerId) {
        triggerMove(playerId, SeaWeaponsMoveType.AERIAL_RAIN_JUDGMENT, SeaWeaponsMoveType.AERIAL_RAIN_JUDGMENT.baseDisplayTicks);
    }

    public static void onPlungeLanded(int playerId) {}

    public static void cancelPlunge(int playerId) {}

    public static void triggerGuardRecoil(int playerId) {}

    public static void triggerHitStop(int playerId, float ticks) {
        AbyssalComboState st = STATES.get(playerId);
        if (st != null && st.attacking) {
            st.hitStopLeft = Math.max(st.hitStopLeft, Mth.clamp(ticks, 0.5F, 4.0F));
        }
    }

    public static void clearAll() {
        STATES.clear();
        SeaWeaponsVfxRenderer.clear();
        com.abyssalrpg.client.renderer.SeaTridentGeoRenderer.clearFirstPersonMemory();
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
            AbyssalLoadout loadout = AbyssalLoadout.resolve(player);
            boolean holding = loadout.isActive();
            AbyssalComboState st = STATES.get(player.getId());
            if (!holding && st == null) {
                continue;
            }
            if (st == null) {
                st = new AbyssalComboState();
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.loadout = loadout;
            st.prevStance = st.stance;
            st.prevSprint = st.sprint;
            st.prevGuard = st.guard;
            st.prevAir = st.air;
            st.guardRecoil = Math.max(0.0F, st.guardRecoil - 0.25F);

            if (holding) {
                st.stance = 1.0F;
                st.prevStance = 1.0F;
                st.guard = 0.0F;
                st.prevGuard = 0.0F;

                boolean airborne = !player.onGround() && !player.isInWater();
                boolean movingFast = player.walkAnimation.speed() > 0.20F
                        || player.getDeltaMovement().horizontalDistanceSqr() > 0.006;
                boolean sprintingNow = !player.isCrouching() && player.isSprinting() && movingFast;
                if (sprintingNow) {
                    st.sprintGraceUntilTick = clientTick + 5L;
                }
                boolean sprintEffective = !player.isCrouching()
                        && (sprintingNow || (player.isSprinting() && clientTick <= st.sprintGraceUntilTick));
                st.stanceMode = AbyssalStance.resolve(player, player.walkAnimation.speed(), sprintEffective);

                st.sprint = sprintEffective
                        ? Math.min(1.0F, st.sprint + SPRINT_BLEND_RATE)
                        : Math.max(0.0F, st.sprint - SPRINT_BLEND_RATE);
                st.air = airborne
                        ? Math.min(1.0F, st.air + AIR_BLEND_RATE)
                        : Math.max(0.0F, st.air - AIR_BLEND_RATE);

                if (st.attacking && st.hitStopLeft > 0.0F) {
                    float step = Math.min(1.0F, st.hitStopLeft);
                    st.hitStopAcc += step;
                    st.hitStopLeft = Math.max(0.0F, st.hitStopLeft - step);
                }
                if (st.attacking && st.getElapsed(clientTick, 0.0F) >= st.durationTicks + 0.5F) {
                    st.attacking = false;
                    st.action = AbyssalActionType.IDLE;
                }
            } else {
                var main = player.getMainHandItem();
                if (main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.TOGETSU)
                        || main.is(ModItems.EXCALIBUR) || main.is(ModItems.KATANA)
                        || main.is(ModItems.MURAMASA) || main.is(ModItems.CRIMSON_POLEARM)
                        || main.is(ModItems.NIGHT_SKY_BLADE) || main.is(ModItems.BLUE_ROSE_SWORD)) {
                    st.resetAll();
                } else {
                    st.stance = Math.max(0.0F, st.stance - STANCE_FADE_OUT);
                    st.sprint = Math.max(0.0F, st.sprint - SPRINT_BLEND_RATE);
                    st.guard = Math.max(0.0F, st.guard - GUARD_BLEND_RATE);
                    st.air = Math.max(0.0F, st.air - AIR_BLEND_RATE);
                    st.attacking = false;
                    st.plunging = false;
                    if (st.stance <= 0.001F) {
                        st.lastComputedPose.reset();
                    }
                }
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.int2ObjectEntrySet().removeIf(e ->
                    (clientTick - e.getValue().lastSeenTick) > 60L
                            || (e.getValue().stance <= 0.001F && e.getValue().prevStance <= 0.001F && !e.getValue().attacking));
        }
    }
    @Nullable
    public static FullBodyPose applyPlayerPose(Player player, float partialTick, float limbSwingAmount,
            float ageInTicks) {
        AbyssalLoadout loadout = AbyssalLoadout.resolve(player);
        boolean holding = loadout.isActive();
        AbyssalComboState st = STATES.get(player.getId());
        if (st == null) {
            if (!holding) {
                return null;
            }
            st = new AbyssalComboState();
            st.loadout = loadout;
            st.stance = 1.0F;
            st.prevStance = 1.0F;
            st.lastSeenTick = clientTick;
            STATES.put(player.getId(), st);
        }
        st.loadout = loadout;

        float stance = holding ? 1.0F : AbyssalMotionEvaluator.smootherstep(st.getStance(partialTick));
        if (stance <= 0.002F) {
            st.lastComputedPose.reset();
            return null;
        }

        float sprint = AbyssalMotionEvaluator.smootherstep(st.getSprint(partialTick));
        float air = AbyssalMotionEvaluator.smoothstep(st.getAir(partialTick));
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(partialTick), 0.0F, 1.0F);
        float walkPhase = player.walkAnimation.position(partialTick);

        AbyssalPoseFrame frame = st.currentFrame;
        frame.loadout = loadout;
        frame.stance = st.stanceMode;

        boolean usingOffhand = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND;
        AbyssalMotionEvaluator.evaluateIdle(st.idlePose, loadout, stance, sprint, 0.0F, 0.0F, air, walkSpeed, walkPhase, ageInTicks, usingOffhand);
        frame.bodyPose.copyFrom(st.idlePose);
        frame.action = AbyssalActionType.IDLE;
        frame.actionAlpha = 0.0F;
        frame.tridentGlowBoost = 0.0F;
        frame.lanternGlowBoost = 0.0F;

        if (st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            frame.action = st.action;
            frame.actionAlpha = alpha;
            AbyssalMotionEvaluator.evaluateAction(frame.bodyPose, st.idlePose, st.action, loadout, alpha, usingOffhand);
            float elapsed = st.getElapsed(clientTick, partialTick);
            float enterTicks = Math.min(2.2F, st.durationTicks * 0.22F);
            if (st.hasTransitionFrom && elapsed < enterTicks) {
                float blend = AbyssalMotionEvaluator.smoothstep(elapsed / Math.max(0.01F, enterTicks));
                frame.bodyPose.blendFrom(st.blendFromPose, blend);
            }
            frame.tridentGlowBoost = AbyssalMotionEvaluator.getGlowBoost(st.action, alpha, false);
            frame.lanternGlowBoost = AbyssalMotionEvaluator.getGlowBoost(st.action, alpha, true);
        }

        st.lastComputedPose.copyFrom(frame.bodyPose);
        return frame.bodyPose;
    }
}

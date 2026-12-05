package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.SeaWeaponsVfxRenderer;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Cầu nối trung tâm giữa toàn bộ hệ thống Mixin (`HumanoidModelMixin`,
 * `PlayerRendererMixin`, `ItemInHandLayerMixin`,
 * `ItemInHandRendererMixin`) và bộ rig **Hải Thần Đinh Ba & Đèn Lồng Biển
 * (`com.abyssalrpg.client.anim.abyssal`)**:
 * - Chặn đè dáng ném mặc định `UseAnim.SPEAR` / `ArmPose.THROW_SPEAR` ngay
 * trước `HumanoidModel.setupAnim`.
 * - Khóa `stance = 1.0F` tức thì tại frame 0 (chuẩn 0% rung `AGENTS.md`).
 * - Đồng bộ trạng thái 2 cấu hình `TRIDENT_ONLY` và `TRIDENT_WITH_LANTERN` ở cả
 * F5 lẫn Góc nhìn thứ nhất.
 */
public final class AbyssalMixinBridge {
    private static final float STANCE_FADE_OUT = 0.20F;
    private static final float SPRINT_BLEND_RATE = 0.20F;
    private static final float CROUCH_BLEND_RATE = 0.24F;
    private static final float AIR_BLEND_RATE = 0.26F;

    private static final Map<Integer, AbyssalComboState> STATES = new HashMap<>();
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

    /**
     * Chặn hoàn toàn dáng giơ tay ném đinh ba mặc định (`UseAnim.SPEAR` /
     * `ArmPose.THROW_SPEAR`) & `attackTime` vanilla!
     */
    public static boolean shouldSuppressVanillaSpearPose(@Nullable Player player) {
        return AbyssalLoadout.resolve(player).isActive();
    }

    public static boolean shouldMirrorLanternOffhand(@Nullable Player player) {
        return AbyssalLoadout.resolve(player).hasLantern();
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
        AbyssalComboState st = STATES.get(playerId);
        return (st != null && st.attacking) ? st.action : AbyssalActionType.IDLE;
    }

    public static SeaWeaponsMoveType getMoveType(int playerId) {
        AbyssalComboState st = STATES.get(playerId);
        return (st != null) ? st.action.toMoveTypeOrDefault() : SeaWeaponsMoveType.ATTACK_1;
    }

    public static float getSprintBlend(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return st != null ? AbyssalMotionEvaluator.smootherstep(st.getSprint(pt) * st.getStance(pt)) : 0.0F;
    }

    public static float getCrouchBlend(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return st != null ? AbyssalMotionEvaluator.smoothstep(st.getCrouch(pt) * st.getStance(pt)) : 0.0F;
    }

    public static float getAirBlend(int playerId, float pt) {
        AbyssalComboState st = STATES.get(playerId);
        return st != null ? AbyssalMotionEvaluator.smoothstep(st.getAir(pt) * st.getStance(pt)) : 0.0F;
    }

    public static float getCastGlowBoost(int playerId, boolean isLantern) {
        AbyssalComboState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, 0.0F)) {
            return 0.0F;
        }
        return AbyssalMotionEvaluator.getGlowBoost(st.action, st.getAlpha(clientTick, 0.0F), isLantern);
    }

    public static void triggerAction(int playerId, AbyssalActionType action, float durationTicks) {
        AbyssalComboState st = STATES.computeIfAbsent(playerId, id -> new AbyssalComboState());
        st.startAction(action, durationTicks, clientTick);
    }

    public static void triggerMove(int playerId, SeaWeaponsMoveType move, float durationTicks) {
        triggerAction(playerId, AbyssalActionType.fromMoveType(move), durationTicks);
    }

    public static void triggerHitStop(int playerId, float ticks) {
        AbyssalComboState st = STATES.get(playerId);
        if (st != null && st.attacking) {
            st.hitStopLeft = Math.max(st.hitStopLeft, Mth.clamp(ticks, 0.5F, 3.0F));
        }
    }

    public static void clearAll() {
        STATES.clear();
        SeaWeaponsVfxRenderer.clear();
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
            st.prevCrouch = st.crouch;
            st.prevAir = st.air;

            if (holding) {
                // Zero-Jitter Standard (AGENTS.md): khóa tức thì stance = 1.0F ngay frame 0!
                st.stance = 1.0F;
                st.prevStance = 1.0F;

                boolean crouching = player.isCrouching();
                boolean airborne = !player.onGround() && !player.isInWater();
                boolean sprinting = !crouching && !st.attacking && player.isSprinting()
                        && (player.walkAnimation.speed() > 0.20F
                                || player.getDeltaMovement().horizontalDistanceSqr() > 0.008);
                st.stanceMode = AbyssalStance.resolve(player, player.walkAnimation.speed(), sprinting);

                st.sprint = sprinting
                        ? Math.min(1.0F, st.sprint + SPRINT_BLEND_RATE)
                        : Math.max(0.0F, st.sprint - SPRINT_BLEND_RATE);
                st.crouch = crouching
                        ? Math.min(1.0F, st.crouch + CROUCH_BLEND_RATE)
                        : Math.max(0.0F, st.crouch - CROUCH_BLEND_RATE);
                st.air = airborne
                        ? Math.min(1.0F, st.air + AIR_BLEND_RATE)
                        : Math.max(0.0F, st.air - AIR_BLEND_RATE);

                if (st.attacking && st.hitStopLeft > 0.0F) {
                    float step = Math.min(1.0F, st.hitStopLeft);
                    st.hitStopAcc += step;
                    st.hitStopLeft = Math.max(0.0F, st.hitStopLeft - step);
                }
                if (st.attacking && st.getElapsed(clientTick, 0.0F) >= st.durationTicks + 0.75F) {
                    st.attacking = false;
                    st.action = AbyssalActionType.IDLE;
                }
            } else {
                var main = player.getMainHandItem();
                if (main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.TOGETSU)
                        || main.is(ModItems.EXCALIBUR) || main.is(ModItems.KATANA)
                        || main.is(ModItems.MURAMASA) || main.is(ModItems.CRIMSON_POLEARM)
                        || main.is(ModItems.NIGHT_SKY_BLADE)) {
                    st.resetAll();
                } else {
                    st.stance = Math.max(0.0F, st.stance - STANCE_FADE_OUT);
                    st.sprint = Math.max(0.0F, st.sprint - SPRINT_BLEND_RATE);
                    st.crouch = Math.max(0.0F, st.crouch - CROUCH_BLEND_RATE);
                    st.air = Math.max(0.0F, st.air - AIR_BLEND_RATE);
                    st.attacking = false;
                    if (st.stance <= 0.001F) {
                        st.lastComputedPose.reset();
                    }
                }
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.entrySet().removeIf(e -> (clientTick - e.getValue().lastSeenTick) > 60L
                    || (e.getValue().stance <= 0.001F && e.getValue().prevStance <= 0.001F && !e.getValue().attacking));
        }
    }

    /**
     * Đánh giá đầy đủ pose toàn thân (đã khóa khuỷu 1 trục & đầu bù 0°) cho
     * `HumanoidModelMixin`,
     * `PlayerRendererMixin` và `ItemInHandLayerMixin`.
     */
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
        float crouch = AbyssalMotionEvaluator.smoothstep(st.getCrouch(partialTick));
        float air = AbyssalMotionEvaluator.smoothstep(st.getAir(partialTick));
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(partialTick), 0.0F, 1.0F);

        AbyssalPoseFrame frame = st.currentFrame;
        frame.loadout = loadout;
        frame.stance = st.stanceMode;

        AbyssalMotionEvaluator.evaluateIdle(st.idlePose, loadout, stance, sprint, crouch, air, walkSpeed);
        frame.bodyPose.copyFrom(st.idlePose);
        frame.action = AbyssalActionType.IDLE;
        frame.actionAlpha = 0.0F;
        frame.tridentGlowBoost = 0.0F;
        frame.lanternGlowBoost = 0.0F;

        if (st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            frame.action = st.action;
            frame.actionAlpha = alpha;
            AbyssalMotionEvaluator.evaluateAction(frame.bodyPose, st.idlePose, st.action, loadout, alpha);
            // Smooth cross-fade from previous pose during first 14% when chaining combos
            // mid-swing!
            if (st.hasTransitionFrom && alpha < 0.14F) {
                float blend = AbyssalMotionEvaluator.smoothstep(alpha / 0.14F);
                frame.bodyPose.blendFrom(st.blendFromPose, blend);
            }
            frame.tridentGlowBoost = AbyssalMotionEvaluator.getGlowBoost(st.action, alpha, false);
            frame.lanternGlowBoost = AbyssalMotionEvaluator.getGlowBoost(st.action, alpha, true);
        }

        st.lastComputedPose.copyFrom(frame.bodyPose);
        return frame.bodyPose;
    }
}

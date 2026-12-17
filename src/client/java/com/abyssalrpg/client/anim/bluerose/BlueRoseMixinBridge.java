package com.abyssalrpg.client.anim.bluerose;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyExcaliburRig;
import com.abyssalrpg.combat.BlueRoseMoveType;
import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Cầu nối Animation chuẩn 60+ FPS cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**:
 * - Dùng `SmoothAnimMath` sub-tick `partialTick`, cross-fade trạng thái `2–4 ticks` và cross-fade chuyển đòn `2.2 ticks`.
 * - Giữ kiếm rút sẵn trong tư thế **Dual-Wield Sprint** khi chạy nhanh (chỉ tra bao khi bấm `[G]` hoặc cất vào túi!).
 */
public final class BlueRoseMixinBridge {
    private static final float WALK_BLEND_RATE = 0.25F;        // 4 ticks cross-fade (Idle <-> Walk)
    private static final float SPRINT_BLEND_IN = 1.0F / 6.0F;  // 6 ticks smooth ergonomic sprint lerp
    private static final float SPRINT_BLEND_OUT = 1.0F / 6.0F; // 6 ticks smooth sprint recovery lerp
    private static final float CROUCH_BLEND_RATE = 0.30F;
    private static final float AIR_BLEND_RATE = 0.30F;
    private static final float GUARD_BLEND_IN = 0.34F;    // 3 ticks smooth Guard cross-fade
    private static final float GUARD_BLEND_OUT = 0.34F;   // 3 ticks smooth Guard cross-fade
    private static final float SHEATHE_BLEND_RATE = 0.30F;
    private static final float ACTION_CROSSFADE_TICKS = 2.2F;

    private static final class PlayerTrack {
        float prevStance = 1.0F;
        float stance = 1.0F;
        float prevWalk = 0.0F;
        float walk = 0.0F;
        float prevSprint = 0.0F;
        float sprint = 0.0F;
        float prevCrouch = 0.0F;
        float crouch = 0.0F;
        float prevAir = 0.0F;
        float air = 0.0F;
        float prevGuard = 0.0F;
        float guard = 0.0F;
        float prevGuardOverhead = 0.0F;
        float guardOverhead = 0.0F;
        float prevSheathe = 0.0F;
        float sheathe = 0.0F;
        boolean wasHoldingBlueRose = false;
        @Nullable
        Boolean syncedSheathed = null;
        long lastSeenTick = 0L;
        boolean hasCrossFadeSnapshot = false;
        boolean hasPrevEndPose = false;

        // Inertial Blade Tip Lag (độ trễ quán tính mũi kiếm 2 - 3 ticks so với góc xoay cánh tay — Zero-Allocation!)
        float prevArmSnapRX = 0.0F, prevArmSnapRY = 0.0F, prevArmSnapRZ = 0.0F;
        float prevArmSnapLX = 0.0F, prevArmSnapLY = 0.0F, prevArmSnapLZ = 0.0F;
        boolean hasArmSnap = false;
        float prevRightBladePitchLag = 0.0F, rightBladePitchLag = 0.0F, rightBladePitchLagVel = 0.0F;
        float prevRightBladeRollLag = 0.0F, rightBladeRollLag = 0.0F, rightBladeRollLagVel = 0.0F;
        float prevLeftBladePitchLag = 0.0F, leftBladePitchLag = 0.0F, leftBladePitchLagVel = 0.0F;
        float prevLeftBladeRollLag = 0.0F, leftBladeRollLag = 0.0F, leftBladeRollLagVel = 0.0F;

        final FullBodyPose scratchIdle = new FullBodyPose();
        final FullBodyPose scratchAlt = new FullBodyPose();
        final FullBodyPose scratchGuard = new FullBodyPose();
        final FullBodyPose scratchGuardAlt = new FullBodyPose();
        final FullBodyPose prevActionSnapshot = new FullBodyPose();
        final FullBodyPose prevEndPose = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();

        float getStance(float pt) { return SmoothAnimMath.lerp01(pt, prevStance, stance); }
        float getWalk(float pt) { return SmoothAnimMath.lerp01(pt, prevWalk, walk); }
        float getSprint(float pt) { return SmoothAnimMath.lerp01(pt, prevSprint, sprint); }
        float getCrouch(float pt) { return SmoothAnimMath.lerp01(pt, prevCrouch, crouch); }
        float getAir(float pt) { return SmoothAnimMath.lerp01(pt, prevAir, air); }
        float getGuard(float pt) { return SmoothAnimMath.lerp01(pt, prevGuard, guard); }
        float getGuardOverhead(float pt) { return SmoothAnimMath.lerp01(pt, prevGuardOverhead, guardOverhead); }
        float getSheathe(float pt) { return SmoothAnimMath.lerp01(pt, prevSheathe, sheathe); }
        float getRightBladePitchLag(float pt) { return SmoothAnimMath.lerp(pt, prevRightBladePitchLag, rightBladePitchLag); }
        float getRightBladeRollLag(float pt) { return SmoothAnimMath.lerp(pt, prevRightBladeRollLag, rightBladeRollLag); }
        float getLeftBladePitchLag(float pt) { return SmoothAnimMath.lerp(pt, prevLeftBladePitchLag, leftBladePitchLag); }
        float getLeftBladeRollLag(float pt) { return SmoothAnimMath.lerp(pt, prevLeftBladeRollLag, leftBladeRollLag); }

        void resetImmediate() {
            prevStance = stance = 0.0F;
            prevWalk = walk = 0.0F;
            prevSprint = sprint = 0.0F;
            prevCrouch = crouch = 0.0F;
            prevAir = air = 0.0F;
            prevGuard = guard = 0.0F;
            prevGuardOverhead = guardOverhead = 0.0F;
            prevSheathe = sheathe = 0.0F;
            wasHoldingBlueRose = false;
            syncedSheathed = null;
            hasCrossFadeSnapshot = false;
            hasPrevEndPose = false;
            hasArmSnap = false;
            prevRightBladePitchLag = rightBladePitchLag = rightBladePitchLagVel = 0.0F;
            prevRightBladeRollLag = rightBladeRollLag = rightBladeRollLagVel = 0.0F;
            prevLeftBladePitchLag = leftBladePitchLag = leftBladePitchLagVel = 0.0F;
            prevLeftBladeRollLag = leftBladeRollLag = leftBladeRollLagVel = 0.0F;
            lastComputedPose.reset();
        }
    }

    private static final Map<Integer, PlayerTrack> TRACKS = new HashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private BlueRoseMixinBridge() {}

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isHoldingBlueRose(@Nullable Player player) {
        return BlueRoseComboState.isHoldingBlueRose(player);
    }

    public static boolean isDualWielding(@Nullable Player player) {
        return player != null
                && player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)
                && NightSkyExcaliburRig.isDualWieldOffhandSword(player.getOffhandItem());
    }

    public static boolean hasNonSwordOffhand(@Nullable Player player) {
        if (player == null || !player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        ItemStack off = player.getOffhandItem();
        return !off.isEmpty() && !NightSkyExcaliburRig.isDualWieldOffhandSword(off);
    }

    public static Optional<BlueRoseComboState.TriggeredAction> onEquipDraw(Player player) {
        setSyncedSheathed(player.getId(), false);
        snapshotForCrossFade(player.getId());
        return BlueRoseComboState.onEquipDraw(player);
    }

    public static Optional<BlueRoseComboState.TriggeredAction> onPlayerSwing(Player player) {
        setSyncedSheathed(player.getId(), false);
        PlayerTrack tr = TRACKS.get(player.getId());
        if (tr != null) {
            tr.sheathe = tr.prevSheathe = 0.0F;
        }
        snapshotForCrossFade(player.getId());
        return BlueRoseComboState.onContextualSwing(player);
    }

    public static Optional<BlueRoseComboState.TriggeredAction> onTriggerWeaponArt(Player player, int artIndex) {
        setSyncedSheathed(player.getId(), false);
        PlayerTrack tr = TRACKS.get(player.getId());
        if (tr != null) {
            tr.sheathe = tr.prevSheathe = 0.0F;
        }
        snapshotForCrossFade(player.getId());
        return BlueRoseComboState.triggerWeaponArt(player, artIndex);
    }

    public static void triggerSyncedMove(Player player, BlueRoseMoveType move) {
        if (player == null || move == null) {
            return;
        }
        if (move == BlueRoseMoveType.SHEATHE) {
            setSyncedSheathed(player.getId(), true);
        } else if (move != BlueRoseMoveType.PARRY_DEFLECT) {
            setSyncedSheathed(player.getId(), false);
            PlayerTrack tr = TRACKS.get(player.getId());
            if (tr != null) {
                tr.sheathe = tr.prevSheathe = 0.0F;
            }
        }
        snapshotForCrossFade(player.getId());
        BlueRoseComboState.triggerExactAction(player.getUUID(), BlueRoseActionType.fromMoveType(move));
    }

    private static void snapshotForCrossFade(int playerId) {
        PlayerTrack tr = TRACKS.get(playerId);
        if (tr != null && tr.stance > 0.01F) {
            tr.prevActionSnapshot.copyFrom(tr.lastComputedPose);
            tr.prevEndPose.copyFrom(tr.lastComputedPose);
            tr.hasCrossFadeSnapshot = true;
            tr.hasPrevEndPose = true;
        }
    }

    public static void setSyncedSheathed(int playerId, boolean sheathed) {
        PlayerTrack tr = TRACKS.computeIfAbsent(playerId, id -> new PlayerTrack());
        tr.syncedSheathed = sheathed;
    }

    public static boolean isSheathed(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        PlayerTrack tr = TRACKS.get(player.getId());
        if (tr != null && tr.syncedSheathed != null) {
            return tr.syncedSheathed;
        }
        return BlueRoseSwordItem.isSheathed(player.getMainHandItem());
    }

    public static boolean isSwordInHipScabbard(@Nullable Player player, float pt) {
        if (player == null || !isHoldingBlueRose(player)) {
            return false;
        }
        BlueRoseActionType act = getActiveAction(player, pt);
        float alpha = getActionProgress(player, pt);
        if (act == BlueRoseActionType.SHEATH) {
            return alpha >= 0.33F;
        }
        if (act == BlueRoseActionType.DRAW) {
            return alpha < 0.30F;
        }
        if (act != null) {
            return false;
        }
        PlayerTrack tr = TRACKS.get(player.getId());
        if (tr != null) {
            return tr.getSheathe(pt) >= 0.55F;
        }
        return isSheathed(player);
    }

    public static boolean shouldHideHandSword(@Nullable Player player, float pt) {
        return isSwordInHipScabbard(player, pt);
    }

    /** Tạm ẩn mesh thanh kiếm ở tay phụ khi đang dùng `[R] Blue Rose Bloom` (cắm kiếm 2 tay, tránh xuyên hông)! */
    public static boolean shouldHideOffhandSwordForSkill(@Nullable Player player, float pt) {
        if (player == null || !player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        return getActiveAction(player, pt) == BlueRoseActionType.WEAPON_ART_2
                && NightSkyExcaliburRig.isDualWieldOffhandSword(player.getOffhandItem());
    }

    public static boolean shouldHideOffhandBlueRose(@Nullable Player player, float pt) {
        if (player == null || !player.getOffhandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        if (player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return isSwordInHipScabbard(player, pt) || shouldHideOffhandSwordForSkill(player, pt);
        }
        if (player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge.isSwordInHipScabbard(player, pt)
                    || com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge.shouldHideOffhandSwordForSkill(player, pt);
        }
        return false;
    }

    public static void fillHipScabbardTransform(@Nullable Player player, float pt, boolean rightHipMirror, float[] out7) {
        if (player == null) {
            NightSkyExcaliburRig.fillHipScabbardTransform(null, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, rightHipMirror, out7);
            return;
        }
        boolean holding = isHoldingBlueRose(player);
        PlayerTrack tr = TRACKS.get(player.getId());
        BlueRoseActionType act = holding ? getActiveAction(player, pt) : null;
        NightSkyActionType mappedAct = (act != null) ? act.toNightSkyAction() : null;
        float alpha = holding ? getActionProgress(player, pt) : 0.0F;
        float sheathe = holding
                ? ((tr != null) ? tr.getSheathe(pt) : (isSheathed(player) ? 1.0F : 0.0F))
                : 1.0F;
        float sprint = (tr != null && holding) ? tr.getSprint(pt) : (player.isSprinting() ? 1.0F : 0.0F);
        float crouch = (tr != null && holding) ? tr.getCrouch(pt) : (player.isCrouching() ? 1.0F : 0.0F);
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(pt), 0.0F, 1.0F);
        NightSkyExcaliburRig.fillHipScabbardTransform(mappedAct, alpha, sheathe, sprint, crouch, walkSpeed, rightHipMirror, out7);
    }

    public static void clearAll() {
        TRACKS.clear();
        BlueRoseComboState.clearAll();
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        PlayerTrack tr = TRACKS.get(playerId);
        return (tr != null && tr.stance > 0.002F) ? tr.lastComputedPose : null;
    }

    public static float getWalkBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? SmoothAnimMath.smootherstep(tr.getWalk(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getSprintBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? SmoothAnimMath.smootherstep(tr.getSprint(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getRightBladePitchLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.getRightBladePitchLag(pt) : 0.0F;
    }

    public static float getRightBladeRollLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.getRightBladeRollLag(pt) : 0.0F;
    }

    public static float getLeftBladePitchLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.getLeftBladePitchLag(pt) : 0.0F;
    }

    public static float getLeftBladeRollLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.getLeftBladeRollLag(pt) : 0.0F;
    }

    public static Optional<BlueRoseComboState.ActiveAction> getPoseAction(@Nullable Player player, float partialTick) {
        if (player == null) {
            return Optional.empty();
        }
        return BlueRoseComboState.getActive(player.getUUID(), partialTick)
                .filter(BlueRoseComboState.ActiveAction::isPoseActive);
    }

    public static float getCrouchBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? SmoothAnimMath.smootherstep(tr.getCrouch(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getAirBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? SmoothAnimMath.smootherstep(tr.getAir(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getGuardBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? SmoothAnimMath.smootherstep(tr.getGuard(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getGuardOverheadBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? SmoothAnimMath.smootherstep(tr.getGuardOverhead(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getSheatheBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? SmoothAnimMath.smootherstep(tr.getSheathe(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getActionProgress(@Nullable Player player) {
        return getActionProgress(player, 0.0F);
    }

    public static float getActionProgress(@Nullable Player player, float partialTick) {
        if (player == null) {
            return 0.0F;
        }
        return BlueRoseComboState.getActive(player.getUUID(), partialTick)
                .map(a -> a.progress() < 0.999F ? a.progress() : 0.0F)
                .orElse(0.0F);
    }

    @Nullable
    public static BlueRoseActionType getActiveAction(@Nullable Player player) {
        return getActiveAction(player, 0.0F);
    }

    @Nullable
    public static BlueRoseActionType getActiveAction(@Nullable Player player, float partialTick) {
        if (player == null) {
            return null;
        }
        return BlueRoseComboState.getActive(player.getUUID(), partialTick)
                .filter(a -> a.progress() < 0.999F)
                .map(BlueRoseComboState.ActiveAction::action)
                .orElse(null);
    }

    public static String resolveGeckoClipName(ItemStack stack, int entityId) {
        Minecraft mc = Minecraft.getInstance();
        Player player = null;
        if (mc.level != null && entityId != -1 && mc.level.getEntity(entityId) instanceof Player p) {
            player = p;
        } else if (mc.player != null && mc.player.getMainHandItem() == stack) {
            player = mc.player;
        }
        if (player == null || !isHoldingBlueRose(player)) {
            return "idle";
        }
        BlueRoseActionType act = getActiveAction(player, 0.0F);
        if (act != null) {
            return act.clipName();
        }
        if (!player.onGround() && !player.isInWater()) {
            return "airborne";
        }
        if (player.isCrouching()) {
            return "sneak";
        }
        if (player.isSprinting()) {
            return "sprint";
        }
        return "idle";
    }

    public static void tickClient(Minecraft mc) {
        clientTick++;
        BlueRoseComboState.tickHitStops();
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            clearAll();
        }
        if (level == null || mc.isPaused()) {
            return;
        }

        for (Player player : level.players()) {
            boolean holding = isHoldingBlueRose(player);
            PlayerTrack tr = TRACKS.get(player.getId());
            if (!holding && tr == null) {
                continue;
            }
            if (tr == null) {
                tr = new PlayerTrack();
                boolean initSheathed = BlueRoseSwordItem.isSheathed(player.getMainHandItem());
                tr.sheathe = tr.prevSheathe = initSheathed ? 1.0F : 0.0F;
                TRACKS.put(player.getId(), tr);
            }
            tr.lastSeenTick = clientTick;
            tr.prevStance = tr.stance;
            tr.prevWalk = tr.walk;
            tr.prevSprint = tr.sprint;
            tr.prevCrouch = tr.crouch;
            tr.prevAir = tr.air;
            tr.prevGuard = tr.guard;
            tr.prevGuardOverhead = tr.guardOverhead;
            tr.prevSheathe = tr.sheathe;
            tr.prevRightBladePitchLag = tr.rightBladePitchLag;
            tr.prevRightBladeRollLag = tr.rightBladeRollLag;
            tr.prevLeftBladePitchLag = tr.leftBladePitchLag;
            tr.prevLeftBladeRollLag = tr.leftBladeRollLag;

            if (holding) {
                boolean itemSheathed = BlueRoseSwordItem.isSheathed(player.getMainHandItem());
                if (!tr.wasHoldingBlueRose && !itemSheathed && getActiveAction(player, 0.0F) == null) {
                    onEquipDraw(player);
                }
                tr.wasHoldingBlueRose = true;
                tr.stance = 1.0F;
                tr.prevStance = 1.0F;

                boolean guarding = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
                if (guarding && Boolean.TRUE.equals(tr.syncedSheathed)) {
                    tr.syncedSheathed = false;
                }
                boolean manualSheathed = (tr.syncedSheathed != null ? tr.syncedSheathed : itemSheathed);
                if (tr.syncedSheathed != null && tr.syncedSheathed == itemSheathed) {
                    tr.syncedSheathed = null;
                }

                BlueRoseActionType activeAct = getActiveAction(player, 0.0F);
                boolean attacking = activeAct != null && activeAct != BlueRoseActionType.SHEATH
                        && activeAct != BlueRoseActionType.DRAW;
                boolean crouching = player.isCrouching();
                boolean airborne = !player.onGround() && !player.isInWater();
                boolean sprinting = !crouching && !attacking && !guarding && player.isSprinting();
                float moveSpeed = Mth.clamp(player.walkAnimation.speed(1.0F), 0.0F, 1.0F);
                boolean walking = !sprinting && !crouching && !attacking && !guarding && moveSpeed > 0.08F;
                boolean guardOverheadActive = guarding && !attacking && player.getXRot() < -30.0F;

                // Keep blades drawn during Sprint for aerodynamic Dual-Blade Sprint (sheathe only via manual [G] toggle!)
                boolean targetSheathed = !guarding && !attacking && manualSheathed;

                tr.walk = walking
                        ? Math.min(1.0F, tr.walk + WALK_BLEND_RATE)
                        : Math.max(0.0F, tr.walk - WALK_BLEND_RATE);
                tr.sprint = sprinting
                        ? Math.min(1.0F, tr.sprint + SPRINT_BLEND_IN)
                        : Math.max(0.0F, tr.sprint - SPRINT_BLEND_OUT);
                tr.crouch = crouching
                        ? Math.min(1.0F, tr.crouch + CROUCH_BLEND_RATE)
                        : Math.max(0.0F, tr.crouch - CROUCH_BLEND_RATE);
                tr.air = airborne
                        ? Math.min(1.0F, tr.air + AIR_BLEND_RATE)
                        : Math.max(0.0F, tr.air - AIR_BLEND_RATE);
                tr.guard = (guarding && !attacking)
                        ? Math.min(1.0F, tr.guard + GUARD_BLEND_IN)
                        : Math.max(0.0F, tr.guard - GUARD_BLEND_OUT);
                tr.guardOverhead = guardOverheadActive
                        ? Math.min(1.0F, tr.guardOverhead + GUARD_BLEND_IN)
                        : Math.max(0.0F, tr.guardOverhead - GUARD_BLEND_OUT);
                tr.sheathe = targetSheathed
                        ? Math.min(1.0F, tr.sheathe + SHEATHE_BLEND_RATE)
                        : Math.max(0.0F, tr.sheathe - SHEATHE_BLEND_RATE);

                // Cập nhật Quán Tính Mũi Kiếm (Inertial Blade Tip Lag — trễ pha 2 - 3 ticks so với vận tốc cánh tay!)
                boolean lockPlant = (activeAct == BlueRoseActionType.WEAPON_ART_2);
                if (lockPlant) {
                    tr.rightBladePitchLag *= 0.45F;
                    tr.rightBladeRollLag *= 0.45F;
                    tr.leftBladePitchLag *= 0.45F;
                    tr.leftBladeRollLag *= 0.45F;
                    tr.rightBladePitchLagVel = tr.rightBladeRollLagVel = 0.0F;
                    tr.leftBladePitchLagVel = tr.leftBladeRollLagVel = 0.0F;
                } else if (tr.hasArmSnap) {
                    FullBodyPose lp = tr.lastComputedPose;
                    float dRX = lp.rightArmX - tr.prevArmSnapRX;
                    float dRY = lp.rightArmY - tr.prevArmSnapRY;
                    float dRZ = lp.rightArmZ - tr.prevArmSnapRZ;
                    float dLX = lp.leftArmX - tr.prevArmSnapLX;
                    float dLY = lp.leftArmY - tr.prevArmSnapLY;
                    float dLZ = lp.leftArmZ - tr.prevArmSnapLZ;

                    float impRP = Mth.clamp(-dRX * 26.0F, -14.0F, +14.0F);
                    float impRR = Mth.clamp((dRY * 22.0F - dRZ * 16.0F), -12.0F, +12.0F);
                    float impLP = Mth.clamp(-dLX * 26.0F, -14.0F, +14.0F);
                    float impLR = Mth.clamp((dLY * 22.0F - dLZ * 16.0F), -12.0F, +12.0F);

                    tr.rightBladePitchLagVel = (tr.rightBladePitchLagVel + (impRP - tr.rightBladePitchLag) * 0.36F) * 0.54F;
                    tr.rightBladePitchLag = Mth.clamp(tr.rightBladePitchLag + tr.rightBladePitchLagVel, -16.0F, +16.0F);
                    tr.rightBladeRollLagVel = (tr.rightBladeRollLagVel + (impRR - tr.rightBladeRollLag) * 0.36F) * 0.54F;
                    tr.rightBladeRollLag = Mth.clamp(tr.rightBladeRollLag + tr.rightBladeRollLagVel, -14.0F, +14.0F);

                    tr.leftBladePitchLagVel = (tr.leftBladePitchLagVel + (impLP - tr.leftBladePitchLag) * 0.36F) * 0.54F;
                    tr.leftBladePitchLag = Mth.clamp(tr.leftBladePitchLag + tr.leftBladePitchLagVel, -16.0F, +16.0F);
                    tr.leftBladeRollLagVel = (tr.leftBladeRollLagVel + (impLR - tr.leftBladeRollLag) * 0.36F) * 0.54F;
                    tr.leftBladeRollLag = Mth.clamp(tr.leftBladeRollLag + tr.leftBladeRollLagVel, -14.0F, +14.0F);
                }
                FullBodyPose snap = tr.lastComputedPose;
                tr.prevArmSnapRX = snap.rightArmX; tr.prevArmSnapRY = snap.rightArmY; tr.prevArmSnapRZ = snap.rightArmZ;
                tr.prevArmSnapLX = snap.leftArmX;  tr.prevArmSnapLY = snap.leftArmY;  tr.prevArmSnapLZ = snap.leftArmZ;
                tr.hasArmSnap = true;
            } else {
                tr.wasHoldingBlueRose = false;
                BlueRoseComboState.clearPlayer(player.getUUID());
                tr.resetImmediate();
            }
        }

        if ((clientTick & 31L) == 0L && !TRACKS.isEmpty()) {
            TRACKS.entrySet().removeIf(e ->
                    (clientTick - e.getValue().lastSeenTick) > 60L
                            || (e.getValue().stance <= 0.001F && e.getValue().prevStance <= 0.001F));
        }
    }

    @Nullable
    public static FullBodyPose evaluateFullBodyPose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        return evaluateFullBodyPose(player, partialTick, player.walkAnimation.position(partialTick), limbSwingAmount, ageInTicks);
    }

    @Nullable
    public static FullBodyPose evaluateFullBodyPose(Player player, float partialTick, float limbSwing,
                                                    float limbSwingAmount, float ageInTicks) {
        boolean holding = isHoldingBlueRose(player);
        PlayerTrack tr = TRACKS.get(player.getId());
        if (tr == null) {
            if (!holding) {
                return null;
            }
            tr = new PlayerTrack();
            tr.stance = tr.prevStance = 1.0F;
            tr.wasHoldingBlueRose = true;
            boolean initSheathed = BlueRoseSwordItem.isSheathed(player.getMainHandItem());
            tr.sheathe = tr.prevSheathe = initSheathed ? 1.0F : 0.0F;
            tr.lastSeenTick = clientTick;
            TRACKS.put(player.getId(), tr);
        }

        float stance = holding ? 1.0F : tr.getStance(partialTick);
        if (stance <= 0.002F) {
            tr.lastComputedPose.reset();
            return null;
        }

        float walkBlend = tr.getWalk(partialTick);
        float sprint = tr.getSprint(partialTick);
        float crouch = tr.getCrouch(partialTick);
        float guard = tr.getGuard(partialTick);
        float guardOverhead = tr.getGuardOverhead(partialTick);
        float sheathe = tr.getSheathe(partialTick);
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(partialTick), 0.0F, 1.0F);
        boolean dualWield = isDualWielding(player);
        boolean preserveOffhand = hasNonSwordOffhand(player);

        Optional<BlueRoseComboState.ActiveAction> active = BlueRoseComboState.getActive(player.getUUID(), partialTick)
                .filter(BlueRoseComboState.ActiveAction::isPoseActive);
        BlueRoseActionType action = active.map(BlueRoseComboState.ActiveAction::action).orElse(null);
        float progress = active.map(BlueRoseComboState.ActiveAction::progress).orElse(0.0F);
        float elapsedTicks = active.map(BlueRoseComboState.ActiveAction::elapsedTicks).orElse(0.0F);
        float recoveryBlendOut = active.map(BlueRoseComboState.ActiveAction::recoveryBlendOut).orElse(1.0F);
        NightSkyActionType mappedAct = (action != null) ? action.toNightSkyAction() : null;

        FullBodyPose prevEnd = (mappedAct != null && tr.hasPrevEndPose) ? tr.prevEndPose : null;

        NightSkyExcaliburRig.evaluateFullBodyPose(
                tr.lastComputedPose,
                tr.scratchIdle, tr.scratchAlt, tr.scratchGuard, tr.scratchGuardAlt,
                prevEnd,
                mappedAct, progress, recoveryBlendOut, stance, walkBlend, sprint, crouch, guard, guardOverhead, sheathe,
                limbSwing, walkSpeed, ageInTicks, dualWield, preserveOffhand, false
        );

        // Cộng độ trễ quán tính mũi kiếm (2 - 3 ticks) tách riêng khỏi góc cánh tay (tắt khi đang cắm kiếm [R]!)
        if (mappedAct != NightSkyActionType.WEAPON_ART_2) {
            tr.lastComputedPose.rightBladePitchDeg += tr.getRightBladePitchLag(partialTick);
            tr.lastComputedPose.rightBladeRollDeg += tr.getRightBladeRollLag(partialTick);
            if (dualWield) {
                tr.lastComputedPose.leftBladePitchDeg += tr.getLeftBladePitchLag(partialTick);
                tr.lastComputedPose.leftBladeRollDeg += tr.getLeftBladeRollLag(partialTick);
            }
        }

        if (mappedAct != null && !mappedAct.isComboStep() && tr.hasCrossFadeSnapshot && elapsedTicks < ACTION_CROSSFADE_TICKS) {
            float fade = SmoothAnimMath.crossFade(elapsedTicks, ACTION_CROSSFADE_TICKS);
            tr.lastComputedPose.blendFrom(tr.prevActionSnapshot, fade);
        } else if (mappedAct == null) {
            tr.hasCrossFadeSnapshot = false;
            tr.hasPrevEndPose = false;
        }
        return tr.lastComputedPose;
    }

    public static boolean applyPlayerPose(LivingEntity entity, HumanoidModel<?> model,
                                          @Nullable ModelPart rightElbow, @Nullable ModelPart leftElbow, float sprintBlend) {
        return false;
    }

    public static void applyRootOffsetY(LivingEntity entity, PoseStack poseStack, float sprintBlend) {}

    public static boolean applyWeaponPose(LivingEntity entity, ItemDisplayContext displayContext,
                                          boolean isLeftHand, PoseStack poseStack, float sprintBlend) {
        return false;
    }
}

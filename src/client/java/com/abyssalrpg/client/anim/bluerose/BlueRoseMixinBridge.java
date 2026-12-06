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
 * - Loại bỏ hoàn toàn bước nhảy tick nguyên: dùng thời gian thực liên tục `exactTime = currentTick + partialTick`
 *   và hàm tắt dần mũ độc lập tốc độ khung hình (`1 - exp(-blendSpeed * deltaSeconds)`):
 *   + Chuyển tiếp `Idle <-> Walk <-> Sprint` tức thì bằng `blendSpeed = 18.0F` (`~2.5 ticks`).
 *   + Độ trễ quán tính mũi kiếm `~2 ticks` mượt ở mọi mức FPS (60/144/240 FPS).
 * - Giữ kiếm rút sẵn trong tư thế **Combat Sprint** khi chạy nhanh (chỉ tra bao khi bấm `[G]` hoặc cất vào túi!).
 */
public final class BlueRoseMixinBridge {
    /** Exponential damping độc lập FPS cho chuyển tiếp Idle <-> Walk <-> Sprint (`~2.5 ticks`). */
    private static final float LOCO_BLEND_SPEED = 18.0F;
    private static final float SHEATHE_BLEND_SPEED = 10.0F;
    /** Quán tính mũi kiếm trễ mềm `~2 ticks` (`0.10s`). */
    private static final float TIP_LAG_SPEED = 12.0F;
    private static final float ACTION_CROSSFADE_TICKS = 2.0F;

    private static final class PlayerTrack {
        float stance = 1.0F;
        float walk = 0.0F;
        float sprint = 0.0F;
        float crouch = 0.0F;
        float air = 0.0F;
        float sheathe = 0.0F;
        long lastRenderNanos = 0L;
        boolean wasHoldingBlueRose = false;
        @Nullable
        Boolean syncedSheathed = null;
        long lastSeenTick = 0L;
        boolean hasCrossFadeSnapshot = false;
        boolean hasStartSnapshot = false;

        // Inertial Blade Tip Lag (~2 ticks độc lập FPS — Zero-Allocation!)
        float prevArmSnapRX = 0.0F, prevArmSnapRY = 0.0F, prevArmSnapRZ = 0.0F;
        float prevArmSnapLX = 0.0F, prevArmSnapLY = 0.0F, prevArmSnapLZ = 0.0F;
        boolean hasArmSnap = false;
        float rightBladePitchLag = 0.0F;
        float rightBladeRollLag = 0.0F;
        float leftBladePitchLag = 0.0F;
        float leftBladeRollLag = 0.0F;

        final FullBodyPose scratchIdle = new FullBodyPose();
        final FullBodyPose scratchAlt = new FullBodyPose();
        final FullBodyPose scratchAlt2 = new FullBodyPose();
        final FullBodyPose prevActionSnapshot = new FullBodyPose();
        final FullBodyPose startPoseSnapshot = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();

        void resetImmediate() {
            stance = 0.0F;
            walk = 0.0F;
            sprint = 0.0F;
            crouch = 0.0F;
            air = 0.0F;
            sheathe = 0.0F;
            lastRenderNanos = 0L;
            wasHoldingBlueRose = false;
            syncedSheathed = null;
            hasCrossFadeSnapshot = false;
            hasStartSnapshot = false;
            hasArmSnap = false;
            rightBladePitchLag = rightBladeRollLag = 0.0F;
            leftBladePitchLag = leftBladeRollLag = 0.0F;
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
        snapshotForCrossFade(player.getId());
        return BlueRoseComboState.onContextualSwing(player);
    }

    public static Optional<BlueRoseComboState.TriggeredAction> onTriggerWeaponArt(Player player, int artIndex) {
        setSyncedSheathed(player.getId(), false);
        if (artIndex == 2) {
            PlayerTrack tr = TRACKS.get(player.getId());
            if (tr != null) {
                tr.sheathe = 0.0F;
            }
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
        } else {
            setSyncedSheathed(player.getId(), false);
            if (move == BlueRoseMoveType.WEAPON_ART_2) {
                PlayerTrack tr = TRACKS.get(player.getId());
                if (tr != null) {
                    tr.sheathe = 0.0F;
                }
            }
        }
        snapshotForCrossFade(player.getId());
        BlueRoseComboState.triggerExactAction(player.getUUID(), BlueRoseActionType.fromMoveType(move));
    }

    private static void snapshotForCrossFade(int playerId) {
        PlayerTrack tr = TRACKS.get(playerId);
        if (tr != null && tr.stance > 0.01F) {
            tr.prevActionSnapshot.copyFrom(tr.lastComputedPose);
            tr.startPoseSnapshot.copyFrom(tr.lastComputedPose);
            tr.hasCrossFadeSnapshot = true;
            tr.hasStartSnapshot = true;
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
            return tr.sheathe >= 0.55F;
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
                ? ((tr != null) ? tr.sheathe : (isSheathed(player) ? 1.0F : 0.0F))
                : 1.0F;
        float sprint = (tr != null && holding) ? tr.sprint : (player.isSprinting() ? 1.0F : 0.0F);
        float crouch = (tr != null && holding) ? tr.crouch : (player.isCrouching() ? 1.0F : 0.0F);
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
        return tr != null ? Mth.clamp(tr.walk * tr.stance, 0.0F, 1.0F) : 0.0F;
    }

    public static float getSprintBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? Mth.clamp(tr.sprint * tr.stance, 0.0F, 1.0F) : 0.0F;
    }

    public static float getRightBladePitchLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.rightBladePitchLag : 0.0F;
    }

    public static float getRightBladeRollLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.rightBladeRollLag : 0.0F;
    }

    public static float getLeftBladePitchLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.leftBladePitchLag : 0.0F;
    }

    public static float getLeftBladeRollLag(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? tr.leftBladeRollLag : 0.0F;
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
        return tr != null ? Mth.clamp(tr.crouch * tr.stance, 0.0F, 1.0F) : 0.0F;
    }

    public static float getAirBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? Mth.clamp(tr.air * tr.stance, 0.0F, 1.0F) : 0.0F;
    }

    public static float getSheatheBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? Mth.clamp(tr.sheathe * tr.stance, 0.0F, 1.0F) : 0.0F;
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

    /**
     * Cập nhật liên tục ở tốc độ khung hình thực (60/144/240 FPS) bằng hàm tắt dần mũ độc lập FPS:
     * {@code float alpha = 1.0F - (float) Math.exp(-blendSpeed * deltaSeconds)} (`blendSpeed = 18.0F` cho Idle/Walk/Sprint!).
     */
    public static void updateRealtimeForPlayer(Player player, float partialTick) {
        if (player == null || !isHoldingBlueRose(player)) {
            return;
        }
        PlayerTrack tr = TRACKS.computeIfAbsent(player.getId(), id -> {
            PlayerTrack n = new PlayerTrack();
            n.stance = 1.0F;
            n.sheathe = BlueRoseSwordItem.isSheathed(player.getMainHandItem()) ? 1.0F : 0.0F;
            return n;
        });
        tr.lastSeenTick = clientTick;
        tr.stance = 1.0F;

        boolean itemSheathed = BlueRoseSwordItem.isSheathed(player.getMainHandItem());
        if (!tr.wasHoldingBlueRose && !itemSheathed && getActiveAction(player, partialTick) == null) {
            onEquipDraw(player);
        }
        tr.wasHoldingBlueRose = true;

        long nowNanos = System.nanoTime();
        float dtSec;
        if (tr.lastRenderNanos == 0L) {
            dtSec = 0.016F;
        } else {
            dtSec = (nowNanos - tr.lastRenderNanos) * 1.0E-9F;
            if (dtSec < 0.0002F) {
                return; // Đã cập nhật trong cùng frame render
            }
            dtSec = Mth.clamp(dtSec, 0.0F, 0.05F);
        }
        tr.lastRenderNanos = nowNanos;

        boolean manualSheathed = (tr.syncedSheathed != null ? tr.syncedSheathed : itemSheathed);
        if (tr.syncedSheathed != null && tr.syncedSheathed == itemSheathed) {
            tr.syncedSheathed = null;
        }

        BlueRoseActionType activeAct = getActiveAction(player, partialTick);
        boolean attacking = activeAct != null && activeAct != BlueRoseActionType.SHEATH
                && activeAct != BlueRoseActionType.DRAW;
        boolean crouching = player.isCrouching();
        boolean airborne = !player.onGround() && !player.isInWater();
        boolean sprinting = !crouching && !attacking && player.isSprinting();
        float moveSpeed = Mth.clamp(player.walkAnimation.speed(partialTick), 0.0F, 1.0F);
        boolean walking = !sprinting && !crouching && !attacking && moveSpeed > 0.06F;

        float locoAlpha = 1.0F - (float) Math.exp(-LOCO_BLEND_SPEED * dtSec);
        float sheatheAlpha = 1.0F - (float) Math.exp(-SHEATHE_BLEND_SPEED * dtSec);

        tr.walk    += ((walking ? 1.0F : 0.0F) - tr.walk) * locoAlpha;
        tr.sprint  += ((sprinting ? 1.0F : 0.0F) - tr.sprint) * locoAlpha;
        tr.crouch  += ((crouching ? 1.0F : 0.0F) - tr.crouch) * locoAlpha;
        tr.air     += ((airborne ? 1.0F : 0.0F) - tr.air) * locoAlpha;
        tr.sheathe += ((manualSheathed ? 1.0F : 0.0F) - tr.sheathe) * sheatheAlpha;

        float tipAlpha = 1.0F - (float) Math.exp(-TIP_LAG_SPEED * dtSec);
        boolean lockPlant = (activeAct == BlueRoseActionType.WEAPON_ART_2);
        if (lockPlant) {
            tr.rightBladePitchLag *= (1.0F - tipAlpha);
            tr.rightBladeRollLag  *= (1.0F - tipAlpha);
            tr.leftBladePitchLag  *= (1.0F - tipAlpha);
            tr.leftBladeRollLag   *= (1.0F - tipAlpha);
        } else if (tr.hasArmSnap && dtSec > 0.001F) {
            FullBodyPose lp = tr.lastComputedPose;
            float invDt = 0.05F / dtSec;
            float dRX = (lp.rightArmX - tr.prevArmSnapRX) * invDt;
            float dRY = (lp.rightArmY - tr.prevArmSnapRY) * invDt;
            float dRZ = (lp.rightArmZ - tr.prevArmSnapRZ) * invDt;
            float dLX = (lp.leftArmX - tr.prevArmSnapLX) * invDt;
            float dLY = (lp.leftArmY - tr.prevArmSnapLY) * invDt;
            float dLZ = (lp.leftArmZ - tr.prevArmSnapLZ) * invDt;

            float impRP = Mth.clamp(-dRX * 22.0F, -12.0F, +12.0F);
            float impRR = Mth.clamp((dRY * 18.0F - dRZ * 14.0F), -10.0F, +10.0F);
            float impLP = Mth.clamp(-dLX * 22.0F, -12.0F, +12.0F);
            float impLR = Mth.clamp((dLY * 18.0F - dLZ * 14.0F), -10.0F, +10.0F);

            tr.rightBladePitchLag = Mth.clamp(tr.rightBladePitchLag + (impRP - tr.rightBladePitchLag) * tipAlpha, -14.0F, +14.0F);
            tr.rightBladeRollLag  = Mth.clamp(tr.rightBladeRollLag  + (impRR - tr.rightBladeRollLag)  * tipAlpha, -12.0F, +12.0F);
            tr.leftBladePitchLag  = Mth.clamp(tr.leftBladePitchLag  + (impLP - tr.leftBladePitchLag)  * tipAlpha, -14.0F, +14.0F);
            tr.leftBladeRollLag   = Mth.clamp(tr.leftBladeRollLag   + (impLR - tr.leftBladeRollLag)   * tipAlpha, -12.0F, +12.0F);
        }
        FullBodyPose snap = tr.lastComputedPose;
        tr.prevArmSnapRX = snap.rightArmX; tr.prevArmSnapRY = snap.rightArmY; tr.prevArmSnapRZ = snap.rightArmZ;
        tr.prevArmSnapLX = snap.leftArmX;  tr.prevArmSnapLY = snap.leftArmY;  tr.prevArmSnapLZ = snap.leftArmZ;
        tr.hasArmSnap = true;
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
            if (!holding && tr != null) {
                tr.wasHoldingBlueRose = false;
                BlueRoseComboState.clearPlayer(player.getUUID());
                tr.resetImmediate();
            }
        }

        if ((clientTick & 31L) == 0L && !TRACKS.isEmpty()) {
            TRACKS.entrySet().removeIf(e ->
                    (clientTick - e.getValue().lastSeenTick) > 60L
                            || e.getValue().stance <= 0.001F);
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
        if (holding) {
            updateRealtimeForPlayer(player, partialTick);
        }
        PlayerTrack tr = TRACKS.get(player.getId());
        if (tr == null) {
            return null;
        }

        float stance = holding ? 1.0F : tr.stance;
        if (stance <= 0.002F) {
            tr.lastComputedPose.reset();
            return null;
        }

        float walkBlend = tr.walk;
        float sprint = tr.sprint;
        float crouch = tr.crouch;
        float sheathe = tr.sheathe;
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

        FullBodyPose startSnap = (mappedAct != null && tr.hasStartSnapshot) ? tr.startPoseSnapshot : null;

        NightSkyExcaliburRig.evaluateFullBodyPose(
                tr.lastComputedPose,
                tr.scratchIdle, tr.scratchAlt, tr.scratchAlt2,
                startSnap,
                mappedAct, progress, recoveryBlendOut, stance, walkBlend, sprint, crouch, sheathe,
                limbSwing, walkSpeed, ageInTicks, dualWield, preserveOffhand, false
        );

        // Cộng độ trễ quán tính mũi kiếm (~2 ticks độc lập FPS, tắt khi đang cắm kiếm [R]!)
        if (mappedAct != NightSkyActionType.WEAPON_ART_2) {
            tr.lastComputedPose.rightBladePitchDeg += tr.rightBladePitchLag;
            tr.lastComputedPose.rightBladeRollDeg += tr.rightBladeRollLag;
            if (dualWield) {
                tr.lastComputedPose.leftBladePitchDeg += tr.leftBladePitchLag;
                tr.lastComputedPose.leftBladeRollDeg += tr.leftBladeRollLag;
            }
        }

        boolean usesSnapshotSlash = (mappedAct != null) && (mappedAct.isComboStep()
                || mappedAct == NightSkyActionType.AIR_SLASH
                || mappedAct == NightSkyActionType.DASH_THRUST
                || mappedAct == NightSkyActionType.CROUCH_UPPERCUT);
        if (mappedAct != null && !usesSnapshotSlash && tr.hasCrossFadeSnapshot && elapsedTicks < ACTION_CROSSFADE_TICKS) {
            float fade = SmoothAnimMath.crossFade(elapsedTicks, ACTION_CROSSFADE_TICKS);
            tr.lastComputedPose.blendFrom(tr.prevActionSnapshot, fade);
        } else if (mappedAct == null) {
            tr.hasCrossFadeSnapshot = false;
            tr.hasStartSnapshot = false;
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

package com.abyssalrpg.client.anim.bluerose;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyExcaliburRig;
import com.abyssalrpg.combat.BlueRoseMoveType;
import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.registry.ModItems;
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
 * Cầu nối trung tâm cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)** chuẩn **Excalibur 1 Tay + Song Kiếm (`Dual-Wield`)**:
 * - Tái sử dụng hệ 2 khớp (khuỷu tay + đầu gối + chân chạm đất `Y=0` + 2 lưỡi kiếm `rightBlade* / leftBlade*`)
 *   của {@link NightSkyExcaliburRig} để đồng bộ 100% cảm giác mượt, uy lực & 0% rung với **Night-Sky Blade** và **Excalibur**.
 * - Tự động gọi {@link #onEquipDraw(Player)} ngay khi người chơi đổi slot hotbar sang `blue_rose_sword`, tạo hoạt ảnh
 *   rút kiếm mượt mà từ vỏ băng bên hông trái!
 * - Hỗ trợ Song Kiếm 2 chiều hoàn hảo cùng **Night-Sky Blade**, 2 thanh **Blue Rose Sword**, hoặc bất kỳ kiếm nào ở tay phụ!
 */
public final class BlueRoseMixinBridge {
    private static final float SPRINT_BLEND_IN = 0.50F;
    private static final float SPRINT_BLEND_OUT = 0.32F;
    private static final float CROUCH_BLEND_RATE = 0.26F;
    private static final float AIR_BLEND_RATE = 0.28F;
    private static final float GUARD_BLEND_IN = 0.36F;
    private static final float GUARD_BLEND_OUT = 0.26F;
    private static final float SHEATHE_BLEND_RATE = 0.24F;

    private static final class PlayerTrack {
        float prevStance = 1.0F;
        float stance = 1.0F;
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
        boolean autoSprintSheathed = false;
        @Nullable
        Boolean syncedSheathed = null;
        long lastSeenTick = 0L;

        final FullBodyPose scratchIdle = new FullBodyPose();
        final FullBodyPose scratchAlt = new FullBodyPose();
        final FullBodyPose scratchGuard = new FullBodyPose();
        final FullBodyPose scratchGuardAlt = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();

        float getStance(float pt) { return Mth.clamp(Mth.lerp(pt, prevStance, stance), 0.0F, 1.0F); }
        float getSprint(float pt) { return Mth.clamp(Mth.lerp(pt, prevSprint, sprint), 0.0F, 1.0F); }
        float getCrouch(float pt) { return Mth.clamp(Mth.lerp(pt, prevCrouch, crouch), 0.0F, 1.0F); }
        float getAir(float pt) { return Mth.clamp(Mth.lerp(pt, prevAir, air), 0.0F, 1.0F); }
        float getGuard(float pt) { return Mth.clamp(Mth.lerp(pt, prevGuard, guard), 0.0F, 1.0F); }
        float getGuardOverhead(float pt) { return Mth.clamp(Mth.lerp(pt, prevGuardOverhead, guardOverhead), 0.0F, 1.0F); }
        float getSheathe(float pt) { return Mth.clamp(Mth.lerp(pt, prevSheathe, sheathe), 0.0F, 1.0F); }

        void resetImmediate() {
            prevStance = stance = 0.0F;
            prevSprint = sprint = 0.0F;
            prevCrouch = crouch = 0.0F;
            prevAir = air = 0.0F;
            prevGuard = guard = 0.0F;
            prevGuardOverhead = guardOverhead = 0.0F;
            prevSheathe = sheathe = 0.0F;
            wasHoldingBlueRose = false;
            autoSprintSheathed = false;
            syncedSheathed = null;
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
        return BlueRoseComboState.onEquipDraw(player);
    }

    public static Optional<BlueRoseComboState.TriggeredAction> onPlayerSwing(Player player) {
        setSyncedSheathed(player.getId(), false);
        return BlueRoseComboState.onContextualSwing(player);
    }

    public static Optional<BlueRoseComboState.TriggeredAction> onTriggerWeaponArt(Player player, int artIndex) {
        setSyncedSheathed(player.getId(), false);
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
        }
        BlueRoseComboState.triggerExactAction(player.getUUID(), BlueRoseActionType.fromMoveType(move));
    }

    public static void setSyncedSheathed(int playerId, boolean sheathed) {
        PlayerTrack tr = TRACKS.computeIfAbsent(playerId, id -> new PlayerTrack());
        tr.syncedSheathed = sheathed;
        if (!sheathed && tr.autoSprintSheathed) {
            tr.autoSprintSheathed = false;
            tr.sheathe = tr.prevSheathe = 0.0F;
        }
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
        BlueRoseActionType act = getActiveAction(player);
        float alpha = getActionProgress(player);
        if (act == BlueRoseActionType.SHEATH) {
            return alpha >= 0.33F;
        }
        if (act == BlueRoseActionType.DRAW) {
            return alpha < 0.30F;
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

    public static boolean shouldHideOffhandBlueRose(@Nullable Player player, float pt) {
        if (player == null || !player.getOffhandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        if (player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return isSwordInHipScabbard(player, pt);
        }
        if (player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge.isSwordInHipScabbard(player, pt);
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
        BlueRoseActionType act = holding ? getActiveAction(player) : null;
        NightSkyActionType mappedAct = (act != null) ? act.toNightSkyAction() : null;
        float alpha = holding ? getActionProgress(player) : 0.0F;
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

    public static float getSprintBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? BlueRoseMotionEvaluator.smoothStep(tr.getSprint(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getCrouchBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? BlueRoseMotionEvaluator.smoothStep(tr.getCrouch(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getAirBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? BlueRoseMotionEvaluator.smoothStep(tr.getAir(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getGuardBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? BlueRoseMotionEvaluator.smoothStep(tr.getGuard(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getGuardOverheadBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? BlueRoseMotionEvaluator.smoothStep(tr.getGuardOverhead(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getSheatheBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? BlueRoseMotionEvaluator.smoothStep(tr.getSheathe(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getActionProgress(@Nullable Player player) {
        if (player == null) {
            return 0.0F;
        }
        return BlueRoseComboState.getActive(player.getUUID())
                .map(a -> a.progress() < 0.999F ? a.progress() : 0.0F)
                .orElse(0.0F);
    }

    @Nullable
    public static BlueRoseActionType getActiveAction(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        return BlueRoseComboState.getActive(player.getUUID())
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
        BlueRoseActionType act = getActiveAction(player);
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
            tr.prevSprint = tr.sprint;
            tr.prevCrouch = tr.crouch;
            tr.prevAir = tr.air;
            tr.prevGuard = tr.guard;
            tr.prevGuardOverhead = tr.guardOverhead;
            tr.prevSheathe = tr.sheathe;

            if (holding) {
                boolean itemSheathed = BlueRoseSwordItem.isSheathed(player.getMainHandItem());
                // Tự động rút kiếm (`draw`) mượt mà từ vỏ hông trái khi vừa chuyển slot sang Blue Rose Sword!
                if (!tr.wasHoldingBlueRose && !itemSheathed && getActiveAction(player) == null) {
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

                BlueRoseActionType activeAct = getActiveAction(player);
                boolean attacking = activeAct != null && activeAct != BlueRoseActionType.SHEATH
                        && activeAct != BlueRoseActionType.DRAW;
                boolean crouching = player.isCrouching();
                boolean airborne = !player.onGround() && !player.isInWater();
                boolean sprinting = !crouching && !attacking && !guarding && player.isSprinting();
                boolean guardOverheadActive = guarding && !attacking && player.getXRot() < -30.0F;

                if (guarding || attacking) {
                    if (tr.autoSprintSheathed) {
                        tr.autoSprintSheathed = false;
                        tr.sheathe = tr.prevSheathe = 0.0F;
                    }
                } else if (crouching || manualSheathed) {
                    tr.autoSprintSheathed = false;
                } else if (sprinting && !tr.autoSprintSheathed) {
                    tr.autoSprintSheathed = true;
                    BlueRoseComboState.triggerExactAction(player.getUUID(), BlueRoseActionType.SHEATH);
                } else if (!sprinting && tr.autoSprintSheathed) {
                    tr.autoSprintSheathed = false;
                    BlueRoseComboState.triggerExactAction(player.getUUID(), BlueRoseActionType.DRAW);
                }

                boolean targetSheathed = !guarding && (manualSheathed || tr.autoSprintSheathed);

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
            } else {
                tr.wasHoldingBlueRose = false;
                BlueRoseComboState.clearPlayer(player.getUUID());
                // Giải phóng ngay mọi khóa tay cầm kiếm khi không cầm Blue Rose Sword!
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

        float sprint = tr.getSprint(partialTick);
        float crouch = tr.getCrouch(partialTick);
        float guard = tr.getGuard(partialTick);
        float guardOverhead = tr.getGuardOverhead(partialTick);
        float sheathe = tr.getSheathe(partialTick);
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(partialTick), 0.0F, 1.0F);
        boolean dualWield = isDualWielding(player);
        boolean preserveOffhand = hasNonSwordOffhand(player);

        Optional<BlueRoseComboState.ActiveAction> active = BlueRoseComboState.getActive(player.getUUID());
        BlueRoseActionType action = active.filter(a -> a.progress() < 0.999F)
                .map(BlueRoseComboState.ActiveAction::action).orElse(null);
        float progress = active.map(BlueRoseComboState.ActiveAction::progress).orElse(0.0F);
        NightSkyActionType mappedAct = (action != null) ? action.toNightSkyAction() : null;

        NightSkyExcaliburRig.evaluateFullBodyPose(
                tr.lastComputedPose,
                tr.scratchIdle, tr.scratchAlt, tr.scratchGuard, tr.scratchGuardAlt,
                mappedAct, progress, stance, sprint, crouch, guard, guardOverhead, sheathe,
                walkSpeed, dualWield, preserveOffhand
        );
        return tr.lastComputedPose;
    }

    // Compatibility hooks matching zip bridge signature
    public static boolean applyPlayerPose(LivingEntity entity, HumanoidModel<?> model,
            @Nullable ModelPart rightElbow, @Nullable ModelPart leftElbow, float sprintBlend) {
        return false;
    }

    public static void applyRootOffsetY(LivingEntity entity, PoseStack poseStack, float sprintBlend) {
    }

    public static boolean applyWeaponPose(LivingEntity entity, ItemDisplayContext displayContext,
            boolean isLeftHand, PoseStack poseStack, float sprintBlend) {
        return false;
    }
}

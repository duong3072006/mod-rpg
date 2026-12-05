package com.abyssalrpg.client.anim.nightsky;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.bluerose.BlueRoseComboState;
import com.abyssalrpg.combat.NightSkyMoveType;
import com.abyssalrpg.item.NightSkyBladeItem;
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
 * Cầu nối trung tâm cho **Night-Sky Blade (`abyssalrpg:night_sky_blade`)**
 * chuẩn **Excalibur 1 Tay + Song Kiếm (`Dual-Wield`)**:
 * - Dùng trực tiếp hệ 2 khớp (khuỷu tay + đầu gối + chân chạm đất `Y=0` + 2
 * lưỡi kiếm `rightBlade* / leftBlade*`)
 * trong {@link NightSkyExcaliburRig}.
 * - Khóa tức thì `stance = 1.0F` tại frame 0 (`Zero-Jitter Standard` trong
 * `AGENTS.md`).
 * - Hỗ trợ đầy đủ: Cầm 1 tay (tay trái tự do), Cầm Song Kiếm (`Night-Sky` thứ 2
 * hoặc bất kỳ kiếm nào ở tay phụ),
 * Đỡ Kiếm trực diện / trên đầu (`Pitch < -30°`) + Đỡ Chữ X Song Kiếm, Royal
 * Parry Counter 2 nhịp, và 3-Phase Thu/Rút Vỏ Kiếm!
 */
public final class NightSkyMixinBridge {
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
        boolean autoSprintSheathed = false;
        @Nullable
        Boolean syncedSheathed = null;
        long lastSeenTick = 0L;

        final FullBodyPose scratchIdle = new FullBodyPose();
        final FullBodyPose scratchAlt = new FullBodyPose();
        final FullBodyPose scratchGuard = new FullBodyPose();
        final FullBodyPose scratchGuardAlt = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();

        float getStance(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevStance, stance), 0.0F, 1.0F);
        }

        float getSprint(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSprint, sprint), 0.0F, 1.0F);
        }

        float getCrouch(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevCrouch, crouch), 0.0F, 1.0F);
        }

        float getAir(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevAir, air), 0.0F, 1.0F);
        }

        float getGuard(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevGuard, guard), 0.0F, 1.0F);
        }

        float getGuardOverhead(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevGuardOverhead, guardOverhead), 0.0F, 1.0F);
        }

        float getSheathe(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSheathe, sheathe), 0.0F, 1.0F);
        }

        void resetImmediate() {
            prevStance = stance = 0.0F;
            prevSprint = sprint = 0.0F;
            prevCrouch = crouch = 0.0F;
            prevAir = air = 0.0F;
            prevGuard = guard = 0.0F;
            prevGuardOverhead = guardOverhead = 0.0F;
            prevSheathe = sheathe = 0.0F;
            autoSprintSheathed = false;
            syncedSheathed = null;
            lastComputedPose.reset();
        }
    }

    private static final class UnarmedTrack {
        float prevSprint = 0.0F;
        float sprint = 0.0F;
        long lastSeenTick = 0L;
        final FullBodyPose lastPose = new FullBodyPose();

        float getSprint(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSprint, sprint), 0.0F, 1.0F);
        }
    }

    private static final Map<Integer, PlayerTrack> TRACKS = new HashMap<>();
    private static final Map<Integer, UnarmedTrack> UNARMED_TRACKS = new HashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private NightSkyMixinBridge() {
    }

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isHoldingNightSky(@Nullable Player player) {
        return NightSkyComboState.isHoldingNightSky(player);
    }

    public static boolean isDualWieldOffhandSword(@Nullable ItemStack stack) {
        return NightSkyExcaliburRig.isDualWieldOffhandSword(stack);
    }

    public static boolean isDualWielding(@Nullable Player player) {
        return NightSkyExcaliburRig.isDualWielding(player);
    }

    public static boolean hasNonSwordOffhand(@Nullable Player player) {
        return NightSkyExcaliburRig.hasNonSwordOffhand(player);
    }

    public static Optional<NightSkyComboState.TriggeredAction> onPlayerSwing(Player player) {
        setSyncedSheathed(player.getId(), false);
        return NightSkyComboState.onContextualSwing(player);
    }

    public static Optional<NightSkyComboState.TriggeredAction> onTriggerWeaponArt(Player player, int artIndex) {
        setSyncedSheathed(player.getId(), false);
        return NightSkyComboState.triggerWeaponArt(player, artIndex);
    }

    public static void triggerSyncedMove(Player player, NightSkyMoveType move) {
        if (player == null || move == null) {
            return;
        }
        if (move == NightSkyMoveType.SHEATHE) {
            setSyncedSheathed(player.getId(), true);
        } else if (move != NightSkyMoveType.PARRY_DEFLECT) {
            setSyncedSheathed(player.getId(), false);
        }
        NightSkyComboState.triggerExactAction(player.getUUID(), NightSkyActionType.fromMoveType(move));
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
        return NightSkyBladeItem.isSheathed(player.getMainHandItem());
    }

    /**
     * Trả về `true` khi thanh kiếm đang nằm hoặc trượt bên trong vỏ hông (đồng bộ 3
     * pha Excalibur!).
     */
    public static boolean isSwordInHipScabbard(@Nullable Player player, float pt) {
        if (player == null || !isHoldingNightSky(player)) {
            return false;
        }
        NightSkyActionType act = getActiveAction(player);
        float alpha = getActionProgress(player);
        if (act == NightSkyActionType.SHEATHE) {
            return alpha >= 0.33F;
        }
        if (act == NightSkyActionType.UNSHEATHE) {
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

    /**
     * Khi cầm 2 thanh kiếm và đang tra vỏ (kể cả tự động đút lên lưng lúc chạy Sprint) -> ẩn thanh Night-Sky tay phụ!
     */
    public static boolean shouldHideOffhandNightSky(@Nullable Player player, float pt) {
        if (player == null || !player.getOffhandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        if (main.is(ModItems.NIGHT_SKY_BLADE)) {
            return isSwordInHipScabbard(player, pt);
        }
        if (main.is(ModItems.BLUE_ROSE_SWORD)) {
            return com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge.isSwordInHipScabbard(player, pt);
        }
        return false;
    }

    public static void fillHipScabbardTransform(@Nullable Player player, float pt, boolean rightHipMirror,
            float[] out7) {
        if (player == null) {
            NightSkyExcaliburRig.fillHipScabbardTransform(null, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, rightHipMirror, out7);
            return;
        }
        PlayerTrack tr = TRACKS.get(player.getId());
        NightSkyActionType act = getActiveAction(player);
        float alpha = getActionProgress(player);
        float sheathe = (tr != null) ? tr.getSheathe(pt) : (isSheathed(player) ? 1.0F : 0.0F);
        float sprint = (tr != null) ? tr.getSprint(pt) : 0.0F;
        float crouch = (tr != null) ? tr.getCrouch(pt) : 0.0F;
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(pt), 0.0F, 1.0F);
        NightSkyExcaliburRig.fillHipScabbardTransform(act, alpha, sheathe, sprint, crouch, walkSpeed, rightHipMirror,
                out7);
    }

    public static void clearAll() {
        TRACKS.clear();
        UNARMED_TRACKS.clear();
        NightSkyComboState.clearAll();
        com.abyssalrpg.client.renderer.vfx.KiritoVfxRenderer.clearAll();
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        PlayerTrack tr = TRACKS.get(playerId);
        return (tr != null && tr.stance > 0.002F) ? tr.lastComputedPose : null;
    }

    @Nullable
    public static FullBodyPose getLastUnarmedPose(int playerId) {
        UnarmedTrack ut = UNARMED_TRACKS.get(playerId);
        return (ut != null && ut.lastSeenTick >= clientTick - 2L) ? ut.lastPose : null;
    }

    public static float getUnarmedSprintBlend(int playerId, float pt) {
        UnarmedTrack ut = UNARMED_TRACKS.get(playerId);
        return (ut != null) ? ut.getSprint(pt) : 0.0F;
    }

    public static float getSprintBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? NightSkyMotionEvaluator.smoothStep(tr.getSprint(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getCrouchBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? NightSkyMotionEvaluator.smoothStep(tr.getCrouch(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getAirBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? NightSkyMotionEvaluator.smoothStep(tr.getAir(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getGuardBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? NightSkyMotionEvaluator.smoothStep(tr.getGuard(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getGuardOverheadBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? NightSkyMotionEvaluator.smoothStep(tr.getGuardOverhead(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getSheatheBlend(int playerId, float pt) {
        PlayerTrack tr = TRACKS.get(playerId);
        return tr != null ? NightSkyMotionEvaluator.smoothStep(tr.getSheathe(pt) * tr.getStance(pt)) : 0.0F;
    }

    public static float getActionProgress(@Nullable Player player) {
        if (player == null) {
            return 0.0F;
        }
        return NightSkyComboState.getActive(player.getUUID())
                .map(a -> a.progress() < 0.999F ? a.progress() : 0.0F)
                .orElse(0.0F);
    }

    @Nullable
    public static NightSkyActionType getActiveAction(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        return NightSkyComboState.getActive(player.getUUID())
                .filter(a -> a.progress() < 0.999F)
                .map(NightSkyComboState.ActiveAction::action)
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
        if (player == null || !isHoldingNightSky(player)) {
            return "idle";
        }
        NightSkyActionType act = getActiveAction(player);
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
            // Cập nhật trạng thái chạy không vũ khí khi cất Night-Sky / Blue Rose sau lưng trên hotbar
            boolean hasAnyBackSword = !NightSkyComboState.findNightSkyStack(player).isEmpty()
                    || !BlueRoseComboState.findBlueRoseStack(player).isEmpty();
            boolean unarmedNow = hasAnyBackSword && !isHoldingAnyCustomWeapon(player);
            if (unarmedNow) {
                UnarmedTrack ut = UNARMED_TRACKS.computeIfAbsent(player.getId(), id -> new UnarmedTrack());
                ut.lastSeenTick = clientTick;
                ut.prevSprint = ut.sprint;
                boolean spr = player.isSprinting() && !player.isCrouching() && !player.isUsingItem();
                ut.sprint = spr ? Math.min(1.0F, ut.sprint + SPRINT_BLEND_IN) : Math.max(0.0F, ut.sprint - SPRINT_BLEND_OUT);
            } else {
                UNARMED_TRACKS.remove(player.getId());
            }

            boolean holding = isHoldingNightSky(player);
            PlayerTrack tr = TRACKS.get(player.getId());
            if (!holding && tr == null) {
                continue;
            }
            if (tr == null) {
                tr = new PlayerTrack();
                boolean initSheathed = NightSkyBladeItem.isSheathed(player.getMainHandItem());
                tr.sheathe = initSheathed ? 1.0F : 0.0F;
                tr.prevSheathe = tr.sheathe;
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
                tr.stance = 1.0F;
                tr.prevStance = 1.0F;

                boolean itemSheathed = NightSkyBladeItem.isSheathed(player.getMainHandItem());
                boolean guarding = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
                if (guarding && Boolean.TRUE.equals(tr.syncedSheathed)) {
                    tr.syncedSheathed = false;
                }
                boolean manualSheathed = (tr.syncedSheathed != null ? tr.syncedSheathed : itemSheathed);
                if (tr.syncedSheathed != null && tr.syncedSheathed == itemSheathed) {
                    tr.syncedSheathed = null;
                }

                NightSkyActionType activeAct = getActiveAction(player);
                boolean attacking = activeAct != null && activeAct != NightSkyActionType.SHEATHE
                        && activeAct != NightSkyActionType.UNSHEATHE;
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
                    NightSkyComboState.triggerExactAction(player.getUUID(), NightSkyActionType.SHEATHE);
                } else if (!sprinting && tr.autoSprintSheathed) {
                    tr.autoSprintSheathed = false;
                    NightSkyComboState.triggerExactAction(player.getUUID(), NightSkyActionType.UNSHEATHE);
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
                NightSkyComboState.clearPlayer(player.getUUID());
                // Giải phóng ngay mọi khóa tay cầm kiếm khi không cầm Night-Sky Blade trên tay chính!
                tr.resetImmediate();
            }
        }

        if ((clientTick & 31L) == 0L && (!TRACKS.isEmpty() || !UNARMED_TRACKS.isEmpty())) {
            TRACKS.entrySet().removeIf(e -> (clientTick - e.getValue().lastSeenTick) > 60L
                    || (e.getValue().stance <= 0.001F && e.getValue().prevStance <= 0.001F));
            UNARMED_TRACKS.entrySet().removeIf(e -> (clientTick - e.getValue().lastSeenTick) > 60L);
        }
    }

    private static boolean isHoldingAnyCustomWeapon(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.is(ModItems.NIGHT_SKY_BLADE) || off.is(ModItems.NIGHT_SKY_BLADE)
                || main.is(ModItems.BLUE_ROSE_SWORD) || off.is(ModItems.BLUE_ROSE_SWORD)
                || main.is(ModItems.EXCALIBUR) || off.is(ModItems.EXCALIBUR)
                || main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.TOGETSU)
                || main.is(ModItems.KATANA) || main.is(ModItems.MURAMASA)
                || main.is(ModItems.CRIMSON_POLEARM) || main.is(ModItems.SEA_TRIDENT);
    }

    @Nullable
    public static FullBodyPose evaluateUnarmedBackSheathedPose(Player player, float partialTick,
            float limbSwingAmount, float ageInTicks) {
        if (player == null || !player.isAlive()
                || player.isFallFlying() || player.isSwimming()
                || player.isSleeping() || player.isAutoSpinAttack()
                || player.isCrouching() || player.isUsingItem()
                || isHoldingAnyCustomWeapon(player)) {
            return null;
        }
        boolean hasAnyBackSword = !NightSkyComboState.findNightSkyStack(player).isEmpty()
                || !BlueRoseComboState.findBlueRoseStack(player).isEmpty();
        if (!hasAnyBackSword) {
            return null;
        }
        UnarmedTrack ut = UNARMED_TRACKS.computeIfAbsent(player.getId(), id -> new UnarmedTrack());
        ut.lastSeenTick = clientTick;
        float spr = Math.max(ut.getSprint(partialTick), player.isSprinting() ? 0.5F : 0.0F);
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(partialTick), 0.0F, 1.0F);
        NightSkyExcaliburRig.evaluateUnarmedBackSheathedPose(ut.lastPose, spr, walkSpeed, ageInTicks);
        return ut.lastPose;
    }

    @Nullable
    public static FullBodyPose evaluateFullBodyPose(Player player, float partialTick, float limbSwingAmount,
            float ageInTicks) {
        boolean holding = isHoldingNightSky(player);
        PlayerTrack tr = TRACKS.get(player.getId());
        if (tr == null) {
            if (!holding) {
                return null;
            }
            tr = new PlayerTrack();
            tr.stance = 1.0F;
            tr.prevStance = 1.0F;
            boolean initSheathed = NightSkyBladeItem.isSheathed(player.getMainHandItem());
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

        Optional<NightSkyComboState.ActiveAction> active = NightSkyComboState.getActive(player.getUUID());
        NightSkyActionType action = active.filter(a -> a.progress() < 0.999F)
                .map(NightSkyComboState.ActiveAction::action).orElse(null);
        float progress = active.map(NightSkyComboState.ActiveAction::progress).orElse(0.0F);

        NightSkyExcaliburRig.evaluateFullBodyPose(
                tr.lastComputedPose,
                tr.scratchIdle, tr.scratchAlt, tr.scratchGuard, tr.scratchGuardAlt,
                action, progress, stance, sprint, crouch, guard, guardOverhead, sheathe,
                walkSpeed, dualWield, preserveOffhand);
        return tr.lastComputedPose;
    }

    // Legacy compatibility helpers (preserved for any external callers)
    public static Optional<NightSkyPoseFrame> resolveCurrentFrame(Player player, float sprintBlend) {
        if (!isHoldingNightSky(player)) {
            return Optional.empty();
        }
        return Optional.of(NightSkyStance.idlePose());
    }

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

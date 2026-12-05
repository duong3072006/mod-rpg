package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.gui.TogetsuColorScreen;
import com.abyssalrpg.client.renderer.vfx.TogetsuVfxRenderer;
import com.abyssalrpg.combat.TogetsuCombatHandler;
import com.abyssalrpg.combat.TogetsuMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.network.TogetsuActionC2SPayload;
import com.abyssalrpg.network.TogetsuColorC2SPayload;
import com.abyssalrpg.network.TogetsuSyncPayload;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Cầu nối Client cho **Togetsu (Trăng Non & Trăng Khuyết / Hợp Nhất Song Nguyệt — phím `R`)**:
 * - Đăng ký phím tắt **`R`** (`key.abyssalrpg.togetsu_fuse`) để kích hoạt animation & hợp nhất/tách Song Nguyệt.
 * - Hỗ trợ chém gió mượt (qua `MinecraftAttackMixin`), Hold-to-Slash theo tốc đánh 2 dạng, và nhận gói đồng bộ VFX tối giản (0 particle vanilla!).
 */
public final class TogetsuClientState {
    private static KeyMapping fuseKey;
    private static KeyMapping skillKey;
    private static KeyMapping colorKey;
    private static long lastAirSwingTick = -100L;
    private static long lastHoldPacketTick = -100L;
    private static long lastRightSlashTick = -100L;
    private static long lastAnyDualSlashTick = -100L;
    private static boolean wasAttackKeyDown = false;
    private static boolean wasUseKeyDown = false;
    private static int localPredictedStep = 0;
    private static int localLeftVariant = 0;
    private static int localRightVariant = 0;

    private TogetsuClientState() {
    }

    public static void initKeybinds() {
        fuseKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.togetsu_fuse",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "key.categories.abyssalrpg"));
        skillKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.togetsu_skill",
                InputConstants.Type.MOUSE,
                GLFW.GLFW_MOUSE_BUTTON_4,
                "key.categories.abyssalrpg"));
        colorKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.togetsu_color",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                "key.categories.abyssalrpg"));
    }

    public static String getFuseKeyDisplayName() {
        return fuseKey != null ? fuseKey.getTranslatedKeyMessage().getString() : "R";
    }

    public static String getSkillKeyDisplayName() {
        return skillKey != null ? skillKey.getTranslatedKeyMessage().getString() : "Button 4";
    }

    public static String getColorKeyDisplayName() {
        return colorKey != null ? colorKey.getTranslatedKeyMessage().getString() : "C";
    }

    public static void onClientAirSwing(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.TOGETSU)) {
            return;
        }
        TogetsuMoveType cur = TogetsuAnimManager.getMoveType(player.getId());
        float curAlpha = TogetsuAnimManager.getActionProgress(player.getId(), 0.0F);
        if (curAlpha > 0.001F && (cur.isLockedSkill() || (cur == TogetsuMoveType.DUAL_5 && curAlpha < 0.84F))) {
            return;
        }

        boolean fused = TogetsuItem.isFused(stack);
        long tick = TogetsuAnimManager.getClientTick();
        if (!fused && tick - lastAnyDualSlashTick > 48L) {
            localPredictedStep = 0;
        }
        double actualSpd = Math.max(1.0, player.getAttributeValue(Attributes.ATTACK_SPEED));
        // Song Nguyệt: khóa chính xác 6 ticks (0.30 giây) mới chém được 1 nhát!
        long minInterval = fused ? 6L : Math.max(5L, Math.round(20.0 / actualSpd) - 2L);
        if (tick - lastAirSwingTick < minInterval) {
            return;
        }
        lastAirSwingTick = tick;
        lastHoldPacketTick = tick;
        lastAnyDualSlashTick = tick;

        // Chuột Trái ở dạng Song Đao = Kiếm Trái (Trăng Non — Lưỡi Trắng!)
        TogetsuMoveType move = fused
                ? TogetsuMoveType.fusedByStep(localPredictedStep)
                : TogetsuMoveType.resolveDualHandMove(false, player.onGround(), player.isInWater(),
                        player.fallDistance, player.isSprinting(), player.isCrouching(), localPredictedStep,
                        localLeftVariant);
        float dur = fused ? move.baseDisplayTicks : TogetsuCombatHandler.computeDualComboDurationTicks(actualSpd, move);
        TogetsuAnimManager.triggerLocalOptimistic(player, move, dur);
        if (!fused) {
            localLeftVariant = (localLeftVariant + 1) & 1;
        }
        advanceLocalStep(move, fused);
        ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_AIR_SLASH, -1));
    }

    private static void advanceLocalStep(TogetsuMoveType move, boolean fused) {
        if (!fused && move.isContextualDualMove()) {
            localPredictedStep = 1;
        } else {
            localPredictedStep = (localPredictedStep + 1)
                    % (fused ? TogetsuMoveType.FUSED_COMBO_COUNT : TogetsuMoveType.DUAL_COMBO_COUNT);
        }
    }

    public static void tickClient(Minecraft mc) {
        TogetsuAnimManager.tickClient(mc);
        long tick = TogetsuAnimManager.getClientTick();

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackKeyDown = false;
            wasUseKeyDown = false;
            return;
        }

        // 1. Xử lý phím [R] Hợp Nhất / Tách Song Nguyệt (Togetsu), Nhất Kiếm Tất Sát
        // (Katana) hoặc Tuyệt Kỹ Excalibur!
        while (fuseKey != null && fuseKey.consumeClick()) {
            if (mc.screen == null && !player.isSpectator()) {
                if (player.getMainHandItem().is(ModItems.TOGETSU)) {
                    ClientPlayNetworking
                            .send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_TOGGLE_FUSE, -1));
                } else if (player.getMainHandItem().is(ModItems.KATANA)) {
                    KatanaClientState.onIaidoBlinkKeyPressed(mc);
                } else if (player.getMainHandItem().is(ModItems.EXCALIBUR)) {
                    ExcaliburClientState.onUltimateKeyPressed(mc);
                } else if (player.getMainHandItem().is(ModItems.SEA_TRIDENT)) {
                    SeaWeaponsClientState.onWhirlpoolKeyPressed(player);
                } else if (player.getMainHandItem().is(ModItems.MURAMASA)) {
                    MuramasaClientState.onBloodOathKeyPressed(player);
                } else if (player.getMainHandItem().is(ModItems.CRIMSON_POLEARM)) {
                    CrimsonPolearmClientState.onTransformKeyPressed(player);
                } else if (player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
                    DualBladeClientState.onSpecialSkillKeyPressed(mc);
                } else if (player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
                    NightSkyClientState.onWeaponArtKeyPressed(player, player.isShiftKeyDown() ? 2 : 1);
                } else if (player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
                    BlueRoseClientState.onWeaponArtKeyPressed(player, player.isShiftKeyDown() ? 2 : 1);
                }
            }
        }

        // 1b. Xử lý phím Kỹ Năng Đặc Biệt (Togetsu, Crimson Moon's Semblance, Sea Trident & Dual Knife!)
        while (skillKey != null && skillKey.consumeClick()) {
            if (mc.screen == null && !player.isSpectator()) {
                if (player.getMainHandItem().is(ModItems.TOGETSU)) {
                    ClientPlayNetworking.send(new TogetsuActionC2SPayload(
                            TogetsuActionC2SPayload.ACTION_CAST_SKILL,
                            player.isShiftKeyDown() ? 1 : 0));
                } else if (player.getMainHandItem().is(ModItems.CRIMSON_POLEARM)) {
                    CrimsonPolearmClientState.onSkillKeyPressed(player);
                } else if (player.getMainHandItem().is(ModItems.SEA_TRIDENT)) {
                    SeaWeaponsClientState.onWeaponArtKeyPressed(player);
                } else if (player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
                    DualBladeClientState.onSpecialSkillKeyPressed(mc);
                } else if (player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
                    NightSkyClientState.onWeaponArtKeyPressed(player, player.isShiftKeyDown() ? 2 : 1);
                } else if (player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
                    BlueRoseClientState.onWeaponArtKeyPressed(player, player.isShiftKeyDown() ? 2 : 1);
                }
            }
        }

        // 1c. Xử lý phím [C] Mở bảng chọn & tự pha màu điểm sáng Togetsu (Shift + [C]
        // đổi nhanh preset kế tiếp!)
        while (colorKey != null && colorKey.consumeClick()) {
            if (mc.screen == null && !player.isSpectator() && player.getMainHandItem().is(ModItems.TOGETSU)) {
                if (player.isShiftKeyDown()) {
                    ClientPlayNetworking.send(new TogetsuColorC2SPayload((byte) 0, 0, 0, true));
                } else {
                    mc.setScreen(new TogetsuColorScreen(player.getMainHandItem()));
                }
            }
        }

        // 2. Điều khiển Chém Song Kiếm (Chuột Trái = Kiếm Trái Trăng Non | Chuột Phải = Kiếm Phải Trăng Khuyết) & Song Nguyệt
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.TOGETSU) || mc.screen != null || player.isSpectator()) {
            wasAttackKeyDown = false;
            wasUseKeyDown = false;
            return;
        }

        TogetsuMoveType cur = TogetsuAnimManager.getMoveType(player.getId());
        float curAlpha = TogetsuAnimManager.getActionProgress(player.getId(), 0.0F);
        if (curAlpha > 0.001F && (cur.isLockedSkill() || (cur == TogetsuMoveType.DUAL_5 && curAlpha < 0.84F))) {
            wasAttackKeyDown = mc.options.keyAttack.isDown();
            wasUseKeyDown = mc.options.keyUse.isDown();
            return;
        }

        boolean fused = TogetsuItem.isFused(stack);
        double actualSpd = Math.max(1.2, player.getAttributeValue(Attributes.ATTACK_SPEED));
        HitResult hit = mc.hitResult;

        // 3a. CHUỘT PHẢI Ở DẠNG SONG ĐAO -> CHÉM KIẾM PHẢI (TRĂNG KHUYẾT — LƯỠI ĐEN)!
        boolean useDown = mc.options.keyUse.isDown();
        boolean justPressedUse = useDown && !wasUseKeyDown;
        wasUseKeyDown = useDown;
        if (!fused && useDown && (hit == null || hit.getType() != HitResult.Type.BLOCK)) {
            boolean allowRight = justPressedUse || WeaponsConfig.get().enableHoldToSlash;
            if (allowRight && (tick - lastRightSlashTick) >= 6L && (tick - lastAnyDualSlashTick) >= 3L) {
                if (tick - lastAnyDualSlashTick > 48L) {
                    localPredictedStep = 0;
                }
                lastRightSlashTick = tick;
                lastAnyDualSlashTick = tick;
                int rightTargetId = (hit instanceof EntityHitResult ehr && ehr.getEntity().isAlive()
                        && ehr.getEntity().isAttackable())
                                ? ehr.getEntity().getId()
                                : -1;
                TogetsuMoveType rMove = TogetsuMoveType.resolveDualHandMove(
                        true, player.onGround(), player.isInWater(), player.fallDistance,
                        player.isSprinting(), player.isCrouching(), localPredictedStep, localRightVariant);
                float rDur = TogetsuCombatHandler.computeDualComboDurationTicks(actualSpd, rMove);
                TogetsuAnimManager.triggerLocalOptimistic(player, rMove, rDur);
                localRightVariant = (localRightVariant + 1) & 1;
                advanceLocalStep(rMove, false);
                ClientPlayNetworking
                        .send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_RIGHT_SLASH, rightTargetId));
            }
        }

        // 3b. CHUỘT TRÁI (Dạng Song Đao = Kiếm Trái Trăng Non | Dạng Song Nguyệt =
        // 3-hit combo 0.3s)
        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackKeyDown;
        wasAttackKeyDown = attackDown;
        if (!attackDown) {
            return;
        }

        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            return;
        }

        if (!fused && tick - lastAnyDualSlashTick > 48L) {
            localPredictedStep = 0;
        }

        if (justPressed && hit instanceof EntityHitResult) {
            if (fused && (tick - lastHoldPacketTick) < 6L) {
                return;
            }
            lastHoldPacketTick = tick;
            lastAirSwingTick = tick;
            lastAnyDualSlashTick = tick;
            TogetsuMoveType move = fused
                    ? TogetsuMoveType.fusedByStep(localPredictedStep)
                    : TogetsuMoveType.resolveDualHandMove(false, player.onGround(), player.isInWater(),
                            player.fallDistance, player.isSprinting(), player.isCrouching(), localPredictedStep,
                            localLeftVariant);
            float dur = fused ? move.baseDisplayTicks
                    : TogetsuCombatHandler.computeDualComboDurationTicks(actualSpd, move);
            TogetsuAnimManager.triggerLocalOptimistic(player, move, dur);
            if (!fused) {
                localLeftVariant = (localLeftVariant + 1) & 1;
            }
            advanceLocalStep(move, fused);
            return;
        }

        if (!justPressed && !WeaponsConfig.get().enableHoldToSlash) {
            return;
        }
        long holdMinTicks = fused ? 6L : 3L;
        if (player.getAttackStrengthScale(0.0F) < (fused ? 0.92F : 0.95F)
                || (tick - lastHoldPacketTick) < holdMinTicks) {
            return;
        }

        lastHoldPacketTick = tick;
        lastAnyDualSlashTick = tick;
        int targetId = -1;
        if (hit instanceof EntityHitResult ehr && ehr.getEntity().isAlive() && ehr.getEntity().isAttackable()) {
            targetId = ehr.getEntity().getId();
        } else {
            lastAirSwingTick = tick;
        }

        TogetsuMoveType move = fused
                ? TogetsuMoveType.fusedByStep(localPredictedStep)
                : TogetsuMoveType.resolveDualHandMove(false, player.onGround(), player.isInWater(),
                        player.fallDistance, player.isSprinting(), player.isCrouching(), localPredictedStep,
                        localLeftVariant);
        float dur = fused ? move.baseDisplayTicks : TogetsuCombatHandler.computeDualComboDurationTicks(actualSpd, move);
        TogetsuAnimManager.triggerLocalOptimistic(player, move, dur);
        if (!fused) {
            localLeftVariant = (localLeftVariant + 1) & 1;
        }
        advanceLocalStep(move, fused);

        player.swing(InteractionHand.MAIN_HAND);
        player.resetAttackStrengthTicker();
        ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_AIR_SLASH, targetId));
    }

    public static void handleSyncPayload(ClientLevel level, TogetsuSyncPayload p) {
        long tick = TogetsuAnimManager.getClientTick();
        TogetsuAnimManager.onSyncPacket(level, p);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == p.playerId()) {
            TogetsuMoveType m = TogetsuMoveType.byId(p.moveId());
            if (m.isContextualDualMove()) {
                localPredictedStep = 1;
            } else if (m == TogetsuMoveType.DUAL_1) {
                localRightVariant = 1;
                localPredictedStep = 1;
            } else if (m == TogetsuMoveType.DUAL_2) {
                localLeftVariant = 1;
                localPredictedStep = 2;
            } else if (m == TogetsuMoveType.DUAL_3) {
                localRightVariant = 0;
                localPredictedStep = 3;
            } else if (m == TogetsuMoveType.DUAL_4) {
                localLeftVariant = 0;
                localPredictedStep = 4;
            } else if (m == TogetsuMoveType.DUAL_5) {
                localPredictedStep = 0;
            } else if (m.id >= TogetsuMoveType.FUSED_1.id && m.id <= TogetsuMoveType.FUSED_3.id) {
                localPredictedStep = ((m.id - TogetsuMoveType.FUSED_1.id) + 1) % TogetsuMoveType.FUSED_COMBO_COUNT;
            } else if (m == TogetsuMoveType.FUSE_TRANSFORM || m == TogetsuMoveType.UNFUSE_SPLIT) {
                localPredictedStep = 0;
                localLeftVariant = 0;
                localRightVariant = 0;
            }
        }

        Vec3 pos = new Vec3(p.x(), p.y(), p.z());
        switch (p.vfxKind()) {
            case TogetsuSyncPayload.VFX_WAXING_CRIT -> TogetsuVfxRenderer.spawnLunarCritBurst(pos, true, tick);
            case TogetsuSyncPayload.VFX_WANING_CRIT -> TogetsuVfxRenderer.spawnLunarCritBurst(pos, false, tick);
            case TogetsuSyncPayload.VFX_FUSE_BURST -> TogetsuVfxRenderer.spawnFusionShockwave(pos, true, tick);
            case TogetsuSyncPayload.VFX_UNFUSE_BURST -> TogetsuVfxRenderer.spawnFusionShockwave(pos, false, tick);
            case TogetsuSyncPayload.VFX_CRESCENT_VORPAL_WAVE ->
                    TogetsuVfxRenderer.spawnCrescentVorpalWave(pos, p.yawDeg(), p.pitchDeg(), p.powerScale(), tick);
            case TogetsuSyncPayload.VFX_PIN_IMPACT -> TogetsuVfxRenderer.spawnFusionShockwave(pos, false, tick);
            case TogetsuSyncPayload.VFX_PIN_STAB_WAXING ->
                    TogetsuVfxRenderer.spawnPinStabFlash(pos, p.yawDeg(), true, Math.round(p.powerScale() * 10.0F), tick);
            case TogetsuSyncPayload.VFX_PIN_STAB_WANING ->
                    TogetsuVfxRenderer.spawnPinStabFlash(pos, p.yawDeg(), false, Math.round(p.powerScale() * 10.0F), tick);
            case TogetsuSyncPayload.VFX_VORPAL_CHARGE_PULSE -> TogetsuVfxRenderer.spawnVorpalChargeImplosion(pos, tick);
            case TogetsuSyncPayload.VFX_MOON_MARK -> TogetsuVfxRenderer.spawnMoonMarkRing(pos, tick);
            case TogetsuSyncPayload.VFX_MORPH_FINISHER_IMPACT -> {
                TogetsuAnimManager.triggerHitStop(p.playerId(), 1.6F); // 0.08s hit-stop impact frame!
                TogetsuVfxRenderer.spawnFusionShockwave(pos, false, tick);
            }
            case TogetsuSyncPayload.VFX_CRESCENT_WAVE_PROJ ->
                    TogetsuVfxRenderer.spawnSpinningCrescentWave(pos, p.yawDeg(), p.pitchDeg(), p.powerScale(), tick);
            default -> {
            }
        }
    }
}

package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.gui.TogetsuColorScreen;
import com.abyssalrpg.client.renderer.vfx.TogetsuVfxRenderer;
import com.abyssalrpg.combat.TogetsuMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.item.TogetsuGlowStyle;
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
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Cầu nối Client cho **Togetsu (Sunraku Style)**:
 * - **Chuột Trái (`LMB`)**: Chuỗi đánh thường 5 hit Song Kiếm (`DUAL_1..5`) hoặc 4 hit Đại Đao Hợp Thể (`FUSED_1..4`), hỗ trợ Hold-to-Slash mượt.
 * - **Phím `[R]` hoặc `[Shift + Chuột Phải]`**: Chuyển dạng tự do giữa Song Kiếm ↔ Đại Đao Song Nguyệt (tay phụ trống).
 * - **Phím `[Chuột Phải]` (ở Dạng Hợp Thể) hoặc phím Kỹ Năng**: Thi triển tuyệt kỹ **Nguyệt Luân Xoáy Bão (`Crescent Vortex`)**.
 * - **Phím `[C]` / `Shift + [C]`**: Mở bảng đổi màu điểm sáng 3D / xoay nhanh preset.
 */
public final class TogetsuClientState {
    private static final DustParticleOptions WAXING_WHITE =
            new DustParticleOptions(new Vector3f(0.95F, 0.98F, 1.00F), 0.80F);
    private static final DustParticleOptions LUNAR_CYAN =
            new DustParticleOptions(new Vector3f(0.45F, 0.92F, 1.00F), 0.96F);

    private static KeyMapping fuseKey;
    private static KeyMapping skillKey;
    private static KeyMapping colorKey;

    private static long lastSwingTick = -100L;
    private static long lastAirSwingTick = -100L;
    private static boolean wasAttackKeyDown = false;
    private static int attackHoldTicks = 0;
    private static boolean holdHeavyTriggeredThisHold = false;
    private static int localPredictedStep = 0;
    private static int localAirStep = 0;
    private static TogetsuMoveType lastLocalMove = TogetsuMoveType.DUAL_1;
    private static long launcherJumpClientTick = -1000L;
    private static int lastSentGuardStrafe = 0;
    private static boolean wasDualGuarding = false;
    private static int localAerialGuardTicks = 0;

    private TogetsuClientState() {}

    private static TogetsuMoveType predictNextLocalMove(LocalPlayer player, boolean fused, long tick) {
        boolean airborne = !player.onGround() && !player.isInWater() && !player.isFallFlying();
        if (airborne) {
            int airIdx = Math.floorMod(localAirStep, 3);
            if (!fused) {
                return switch (airIdx) {
                    case 0 -> TogetsuMoveType.DUAL_AIR_1;
                    case 1 -> TogetsuMoveType.DUAL_AIR_2;
                    default -> TogetsuMoveType.DUAL_AIR_3;
                };
            } else {
                return switch (airIdx) {
                    case 0 -> TogetsuMoveType.FUSED_AIR_1;
                    case 1 -> TogetsuMoveType.FUSED_AIR_2;
                    default -> TogetsuMoveType.FUSED_AIR_3;
                };
            }
        }
        if (player.isShiftKeyDown()) {
            return fused ? TogetsuMoveType.FUSED_LAUNCHER : TogetsuMoveType.DUAL_BACKSTAB;
        }
        long elapsed = tick - lastSwingTick;
        if (!fused && (lastLocalMove == TogetsuMoveType.DUAL_1 || lastLocalMove == TogetsuMoveType.DUAL_2)
                && elapsed >= 9L && elapsed <= 30L) {
            return TogetsuMoveType.DUAL_WALTZ;
        }
        if (fused && (lastLocalMove == TogetsuMoveType.FUSED_1 || lastLocalMove == TogetsuMoveType.FUSED_2)
                && elapsed >= 12L && elapsed <= 34L) {
            return TogetsuMoveType.FUSED_BOOMERANG;
        }
        if (elapsed > 44L) {
            localPredictedStep = 0;
        }
        return fused ? TogetsuMoveType.fusedByStep(localPredictedStep) : TogetsuMoveType.dualByStep(localPredictedStep);
    }

    private static void applyLocalMoveKinematics(LocalPlayer player, TogetsuMoveType move, boolean fused, long tick) {
        lastLocalMove = move;
        if (move == TogetsuMoveType.DUAL_AIR_1 || move == TogetsuMoveType.FUSED_AIR_1) {
            localAirStep = 1;
            lastAirSwingTick = tick;
            localPredictedStep = 0;
            Vec3 cur = player.getDeltaMovement();
            player.setDeltaMovement(cur.x * 0.65, fused ? 0.06 : 0.05, cur.z * 0.65);
        } else if (move == TogetsuMoveType.DUAL_AIR_2 || move == TogetsuMoveType.FUSED_AIR_2) {
            localAirStep = 2;
            lastAirSwingTick = tick;
            localPredictedStep = 0;
            Vec3 cur = player.getDeltaMovement();
            player.setDeltaMovement(cur.x * 0.55, fused ? 0.06 : 0.04, cur.z * 0.55);
        } else if (move == TogetsuMoveType.DUAL_AIR_3 || move == TogetsuMoveType.FUSED_AIR_3) {
            localAirStep = 0;
            lastAirSwingTick = tick;
            localPredictedStep = 0;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            player.setDeltaMovement(fwd.x * 0.16, fused ? -1.30 : -1.40, fwd.z * 0.16);
        } else if (move == TogetsuMoveType.FUSED_LAUNCHER) {
            launcherJumpClientTick = tick + 3L;
            localPredictedStep = 0;
        } else if (move.isDualComboMove() || (move.id >= TogetsuMoveType.FUSED_1.id && move.id <= TogetsuMoveType.FUSED_4.id)) {
            int baseIdx = fused ? (move.id - TogetsuMoveType.FUSED_1.id) : (move.id - TogetsuMoveType.DUAL_1.id);
            localPredictedStep = (baseIdx + 1) % (fused ? TogetsuMoveType.FUSED_COMBO_COUNT : TogetsuMoveType.DUAL_COMBO_COUNT);
        } else {
            localPredictedStep = 0;
        }
    }

    public static void initKeybinds() {
        fuseKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.togetsu_fuse",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "key.categories.abyssalrpg"
        ));
        skillKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.togetsu_skill",
                InputConstants.Type.MOUSE,
                GLFW.GLFW_MOUSE_BUTTON_4,
                "key.categories.abyssalrpg"
        ));
        colorKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.togetsu_color",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                "key.categories.abyssalrpg"
        ));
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
        if (!stack.is(ModItems.TOGETSU) || player.isUsingItem()) return;

        TogetsuMoveType cur = TogetsuAnimManager.getMoveType(player.getId());
        float curAlpha = TogetsuAnimManager.getActionProgress(player.getId(), 0.0F);
        if (curAlpha > 0.001F && cur.isLockedSkill()) {
            return;
        }

        boolean fused = TogetsuItem.isFused(stack);
        long tick = TogetsuAnimManager.getClientTick();
        long minInterval = fused ? 6L : 4L;
        if (tick - lastSwingTick < minInterval) {
            return;
        }
        lastSwingTick = tick;

        TogetsuMoveType move = predictNextLocalMove(player, fused, tick);
        TogetsuAnimManager.triggerLocalOptimistic(player, move, move.baseDisplayTicks);
        applyLocalMoveKinematics(player, move, fused, tick);
        ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_ATTACK, -1));
    }

    public static void tickClient(Minecraft mc) {
        TogetsuAnimManager.tickClient(mc);
        long tick = TogetsuAnimManager.getClientTick();

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackKeyDown = false;
            return;
        }

        // 1. Phím [R] Hợp Thể Togetsu / Tuyệt kỹ Mutilation Dual Knife / Nhất Kiếm Tất Sát Katana / Tuyệt kỹ Excalibur / Sea Trident / Muramasa
        while (fuseKey != null && fuseKey.consumeClick()) {
            if (mc.screen == null && !player.isSpectator()) {
                if (player.getMainHandItem().is(ModItems.TOGETSU)) {
                    ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_TOGGLE_FUSE, -1));
                } else if (player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
                    DualBladeClientState.onSpecialSkillKeyPressed(mc);
                } else if (player.getMainHandItem().is(ModItems.KATANA)) {
                    KatanaClientState.onIaidoBlinkKeyPressed(mc);
                } else if (player.getMainHandItem().is(ModItems.EXCALIBUR)) {
                    ExcaliburClientState.onUltimateKeyPressed(mc);
                } else if (player.getMainHandItem().is(ModItems.SEA_TRIDENT)) {
                    SeaWeaponsClientState.onWhirlpoolKeyPressed(player);
                } else if (player.getMainHandItem().is(ModItems.MURAMASA)) {
                    MuramasaClientState.onBloodOathKeyPressed(player);
                }
            }
        }

        // 2. Phím Kỹ Năng [Mouse4] — Nguyệt Luân Xoáy Bão Togetsu / Tử Vong Liên Kích Dual Knife
        while (skillKey != null && skillKey.consumeClick()) {
            if (mc.screen == null && !player.isSpectator()) {
                if (player.getMainHandItem().is(ModItems.TOGETSU)) {
                    ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_CAST_VORTEX, 0));
                } else if (player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
                    DualBladeClientState.onSpecialSkillKeyPressed(mc);
                }
            }
        }

        // 3. Phím [C] Đổi màu điểm sáng 3D
        while (colorKey != null && colorKey.consumeClick()) {
            if (mc.screen == null && !player.isSpectator() && player.getMainHandItem().is(ModItems.TOGETSU)) {
                if (player.isShiftKeyDown()) {
                    ClientPlayNetworking.send(new TogetsuColorC2SPayload((byte) 0, 0, 0, true));
                } else {
                    mc.setScreen(new TogetsuColorScreen(player.getMainHandItem()));
                }
            }
        }

        // 4. Hạt ánh trăng & đốm sao lấp lánh nhẹ dọc lưỡi kiếm
        if (WeaponsConfig.get().enableSlashVfx && (tick & 1L) == 0L) {
            spawnAmbientLunarSparkles(mc, level, player, tick);
        }

        // 5. Đồng bộ phím di chuyển ngang (A/D) & hãm rơi Aerial Cross Guard khi giữ Chuột Phải dạng Song Kiếm
        ItemStack stack = player.getMainHandItem();
        boolean dualGuarding = stack.is(ModItems.TOGETSU)
                && !TogetsuItem.isFused(stack)
                && player.getOffhandItem().isEmpty()
                && player.isUsingItem()
                && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        if (dualGuarding) {
            // Input.leftImpulse > 0 là đi sang TRÁI (phím A -> -1), < 0 là đi sang PHẢI (phím D -> +1)!
            int strafeSign = player.input.leftImpulse > 0.05F ? -1 : (player.input.leftImpulse < -0.05F ? 1 : 0);
            if (!wasDualGuarding || strafeSign != lastSentGuardStrafe) {
                lastSentGuardStrafe = strafeSign;
                ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_GUARD_STRAFE, strafeSign));
            }
            if (player.onGround() || player.isInWater() || player.isFallFlying()) {
                localAerialGuardTicks = 0;
            } else if (localAerialGuardTicks < 30) {
                localAerialGuardTicks++;
                Vec3 vel = player.getDeltaMovement();
                if (vel.y < -0.06) {
                    player.setDeltaMovement(vel.x, Mth.lerp(0.45, vel.y, -0.05), vel.z);
                }
            }
            wasDualGuarding = true;
            wasAttackKeyDown = mc.options.keyAttack.isDown();
            return;
        } else {
            if (wasDualGuarding && lastSentGuardStrafe != 0) {
                lastSentGuardStrafe = 0;
                ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_GUARD_STRAFE, 0));
            }
            wasDualGuarding = false;
            if (player.onGround() || player.isInWater() || player.isFallFlying()) {
                localAerialGuardTicks = 0;
            }
        }

        // 6. Chuỗi đánh thường & 8 nhánh combo mở rộng (Hold Attack / Delay / Shift / Air)
        if (!stack.is(ModItems.TOGETSU) || mc.screen != null || player.isSpectator()) {
            wasAttackKeyDown = false;
            attackHoldTicks = 0;
            holdHeavyTriggeredThisHold = false;
            return;
        }

        // Bật phóng lên trời cục bộ cho Crescent Moon Launcher ở mốc 0.15s (Tick 3)!
        if (launcherJumpClientTick > 0L && tick >= launcherJumpClientTick) {
            launcherJumpClientTick = -1000L;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            Vec3 cur = player.getDeltaMovement();
            player.setDeltaMovement(cur.x * 0.4 + fwd.x * 0.34, 0.65, cur.z * 0.4 + fwd.z * 0.34);
            localAirStep = 0;
            lastAirSwingTick = tick;
        }

        if (player.onGround() && !TogetsuAnimManager.isAirDiveActive(player.getId()) && (tick - lastAirSwingTick) > 4L) {
            localAirStep = 0;
        }

        TogetsuMoveType cur = TogetsuAnimManager.getMoveType(player.getId());
        float curAlpha = TogetsuAnimManager.getActionProgress(player.getId(), 0.0F);
        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackKeyDown;
        wasAttackKeyDown = attackDown;
        if (attackDown) {
            attackHoldTicks++;
        } else {
            attackHoldTicks = 0;
            holdHeavyTriggeredThisHold = false;
        }

        if (curAlpha > 0.001F && cur.isLockedSkill()) {
            return;
        }
        if (!attackDown) return;

        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            return;
        }

        boolean fused = TogetsuItem.isFused(stack);
        // Nhánh Hold Attack sau Hit 1 hoặc Hit 2: giữ chuột >= 5 ticks -> Thousand Cuts Flurry (Dual) / Crescent Buzzsaw (Twin Moon)!
        boolean holdFollowupEligible = player.onGround() && !player.isUsingItem()
                && (fused
                        ? (lastLocalMove == TogetsuMoveType.FUSED_1 || lastLocalMove == TogetsuMoveType.FUSED_2)
                        : (lastLocalMove == TogetsuMoveType.DUAL_1 || lastLocalMove == TogetsuMoveType.DUAL_2))
                && (tick - lastSwingTick) >= (fused ? 5L : 3L)
                && (tick - lastSwingTick) <= 30L;
        if (!holdHeavyTriggeredThisHold && holdFollowupEligible && attackHoldTicks >= 5) {
            holdHeavyTriggeredThisHold = true;
            lastSwingTick = tick;
            TogetsuMoveType heavyMove = fused ? TogetsuMoveType.FUSED_BUZZSAW : TogetsuMoveType.DUAL_FLURRY;
            TogetsuAnimManager.triggerLocalOptimistic(player, heavyMove, heavyMove.baseDisplayTicks);
            applyLocalMoveKinematics(player, heavyMove, fused, tick);
            ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_HOLD_HEAVY, -1));
            return;
        }

        if (justPressed && hit instanceof EntityHitResult) {
            long minInt = fused ? 6L : 4L;
            if (tick - lastSwingTick < minInt) return;
            lastSwingTick = tick;
            TogetsuMoveType move = predictNextLocalMove(player, fused, tick);
            TogetsuAnimManager.triggerLocalOptimistic(player, move, move.baseDisplayTicks);
            applyLocalMoveKinematics(player, move, fused, tick);
            return;
        }

        // Không auto Hold-to-Slash ngay sau Hit 1/2 để người chơi giữ chuột kích hoạt Thousand Cuts Flurry / Crescent Buzzsaw mượt mà!
        boolean allowAutoHold = WeaponsConfig.get().enableHoldToSlash && !holdFollowupEligible;
        if (!justPressed && !allowAutoHold) {
            return;
        }
        long holdMin = fused ? 7L : 5L;
        if (player.getAttackStrengthScale(0.0F) < 0.90F || (tick - lastSwingTick) < holdMin) {
            return;
        }

        lastSwingTick = tick;
        int targetId = (hit instanceof EntityHitResult ehr && ehr.getEntity().isAlive() && ehr.getEntity().isAttackable())
                ? ehr.getEntity().getId()
                : -1;
        TogetsuMoveType move = predictNextLocalMove(player, fused, tick);
        TogetsuAnimManager.triggerLocalOptimistic(player, move, move.baseDisplayTicks);
        applyLocalMoveKinematics(player, move, fused, tick);
        player.swing(InteractionHand.MAIN_HAND);
        player.resetAttackStrengthTicker();
        ClientPlayNetworking.send(new TogetsuActionC2SPayload(TogetsuActionC2SPayload.ACTION_ATTACK, targetId));
    }

    public static void handleSyncPayload(ClientLevel level, TogetsuSyncPayload p) {
        long tick = TogetsuAnimManager.getClientTick();
        TogetsuAnimManager.onSyncPacket(level, p);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == p.playerId()) {
            TogetsuMoveType m = TogetsuMoveType.byId(p.moveId());
            if (m.isDualComboMove()) {
                localPredictedStep = ((m.id - TogetsuMoveType.DUAL_1.id) + 1) % TogetsuMoveType.DUAL_COMBO_COUNT;
            } else if (m.id >= TogetsuMoveType.FUSED_1.id && m.id <= TogetsuMoveType.FUSED_4.id) {
                localPredictedStep = ((m.id - TogetsuMoveType.FUSED_1.id) + 1) % TogetsuMoveType.FUSED_COMBO_COUNT;
            } else if (m == TogetsuMoveType.FUSE_TRANSFORM || m == TogetsuMoveType.UNFUSE_SPLIT) {
                localPredictedStep = 0;
            }
        }

        Vec3 pos = new Vec3(p.x(), p.y(), p.z());
        switch (p.vfxKind()) {
            case TogetsuSyncPayload.VFX_FUSE_BURST -> {
                TogetsuVfxRenderer.spawnFusionShockwave(pos, true, tick);
                spawnFusionBurstParticles(level, pos, true);
            }
            case TogetsuSyncPayload.VFX_UNFUSE_BURST -> {
                TogetsuVfxRenderer.spawnFusionShockwave(pos, false, tick);
                spawnFusionBurstParticles(level, pos, false);
            }
            case TogetsuSyncPayload.VFX_X_SCISSOR_FINISHER -> {
                TogetsuAnimManager.triggerHitStop(p.playerId(), 1.2F);
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                spawnSilverScissorParticles(level, pos);
            }
            case TogetsuSyncPayload.VFX_PROPELLER_GRIND -> {
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                level.addParticle(ParticleTypes.SWEEP_ATTACK, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
            }
            case TogetsuSyncPayload.VFX_CRESCENT_SLAM_RING -> {
                TogetsuVfxRenderer.spawnCrescentSlamRing(pos, p.yawDeg(), p.powerScale(), tick);
                spawnFusionBurstParticles(level, pos, true);
            }
            case TogetsuSyncPayload.VFX_VORTEX_DEFLECT_SPARK -> {
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                for (int i = 0; i < 8; i++) {
                    double a = (Math.PI * 2.0 * i) / 8.0;
                    level.addParticle(LUNAR_CYAN, pos.x, pos.y, pos.z, Math.cos(a) * 0.22, 0.10, Math.sin(a) * 0.22);
                }
            }
            case TogetsuSyncPayload.VFX_VORTEX_DASH_DRILL -> {
                TogetsuVfxRenderer.spawnVortexDashTunnel(pos, p.yawDeg(), p.powerScale(), tick);
                spawnVortexWindParticles(level, pos, p.yawDeg());
            }
            case TogetsuSyncPayload.VFX_VORTEX_CROSS_WAVES -> {
                TogetsuVfxRenderer.spawnTwinMoonCrossWaves(pos, p.yawDeg(), p.pitchDeg(), p.powerScale(), tick);
                spawnFusionBurstParticles(level, pos, true);
            }
            case TogetsuSyncPayload.VFX_GUARD_CROSS_HIT, TogetsuSyncPayload.VFX_GUARD_TONFA_HIT -> {
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                for (int i = 0; i < 8; i++) {
                    double a = (Math.PI * 2.0 * i) / 8.0;
                    level.addParticle((i % 2 == 0) ? ParticleTypes.CRIT : WAXING_WHITE,
                            pos.x, pos.y, pos.z, Math.cos(a) * 0.18, 0.08, Math.sin(a) * 0.18);
                }
            }
            case TogetsuSyncPayload.VFX_GUARD_PARRY_SPARK -> {
                TogetsuAnimManager.triggerHitStop(p.playerId(), 1.4F);
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                TogetsuVfxRenderer.spawnFusionShockwave(pos, false, tick);
                for (int i = 0; i < 16; i++) {
                    double a = (Math.PI * 2.0 * i) / 16.0;
                    level.addParticle((i % 2 == 0) ? LUNAR_CYAN : ParticleTypes.END_ROD,
                            pos.x, pos.y, pos.z, Math.cos(a) * 0.28, 0.10 + (i % 3) * 0.05, Math.sin(a) * 0.28);
                }
            }
            case TogetsuSyncPayload.VFX_GUARD_GALE_STEP -> {
                TogetsuVfxRenderer.spawnGaleStepWindTrails(pos, p.yawDeg(), p.powerScale(), tick);
                spawnGaleStepParticles(level, pos, p.yawDeg(), p.powerScale());
            }
            case TogetsuSyncPayload.VFX_GUARD_AERIAL_HIT -> {
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                TogetsuVfxRenderer.spawnFusionShockwave(pos, false, tick);
                for (int i = 0; i < 12; i++) {
                    double a = (Math.PI * 2.0 * i) / 12.0;
                    level.addParticle((i % 2 == 0) ? ParticleTypes.CLOUD : LUNAR_CYAN,
                            pos.x, pos.y - 0.55, pos.z, Math.cos(a) * 0.16, -0.04, Math.sin(a) * 0.16);
                }
            }
            case TogetsuSyncPayload.VFX_FLURRY_CONES -> {
                TogetsuVfxRenderer.spawnFlurryConeStreaks(p.playerId(), pos, p.yawDeg(), tick);
            }
            case TogetsuSyncPayload.VFX_WALTZ_SLIDE -> {
                Vec3 fwd = Vec3.directionFromRotation(0.0F, p.yawDeg()).normalize();
                for (int i = 0; i < 12; i++) {
                    level.addParticle((i % 2 == 0) ? ParticleTypes.CLOUD : WAXING_WHITE,
                            pos.x + fwd.x * (i * 0.14), pos.y - 0.72, pos.z + fwd.z * (i * 0.14),
                            -fwd.x * 0.08, 0.04, -fwd.z * 0.08);
                }
            }
            case TogetsuSyncPayload.VFX_BACKSTAB_STEP -> {
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                TogetsuVfxRenderer.spawnFusionShockwave(pos, false, tick);
                for (int i = 0; i < 14; i++) {
                    double a = (Math.PI * 2.0 * i) / 14.0;
                    level.addParticle((i % 2 == 0) ? LUNAR_CYAN : ParticleTypes.END_ROD,
                            pos.x, pos.y, pos.z, Math.cos(a) * 0.22, 0.06, Math.sin(a) * 0.22);
                }
            }
            case TogetsuSyncPayload.VFX_DUAL_AIR_SLAM -> {
                TogetsuVfxRenderer.spawnCrescentSlamRing(pos, p.yawDeg(), Math.max(3.0F, p.powerScale()), tick);
                for (int i = 0; i < 20; i++) {
                    double a = (Math.PI * 2.0 * i) / 20.0;
                    level.addParticle((i % 2 == 0) ? ParticleTypes.CLOUD : ParticleTypes.CRIT,
                            pos.x + Math.cos(a) * 0.6, pos.y + 0.12, pos.z + Math.sin(a) * 0.6,
                            Math.cos(a) * 0.28, 0.14, Math.sin(a) * 0.28);
                }
            }
            case TogetsuSyncPayload.VFX_BUZZSAW_DEFLECT -> {
                TogetsuVfxRenderer.spawnSilverSparkBurst(pos, tick);
                for (int i = 0; i < 8; i++) {
                    double a = (Math.PI * 2.0 * i) / 8.0;
                    level.addParticle(LUNAR_CYAN, pos.x, pos.y, pos.z, Math.cos(a) * 0.22, 0.08, Math.sin(a) * 0.22);
                }
            }
            case TogetsuSyncPayload.VFX_BOOMERANG_FLIGHT -> {
                TogetsuVfxRenderer.spawnBoomerangTwinMoon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(), p.powerScale(), tick);
            }
            case TogetsuSyncPayload.VFX_FUSED_AIR_SLAM -> {
                TogetsuVfxRenderer.spawnCrescentSlamRing(pos, p.yawDeg(), Math.max(3.5F, p.powerScale()), tick);
                spawnFusionBurstParticles(level, pos, true);
            }
            default -> {}
        }
    }

    private static void spawnAmbientLunarSparkles(Minecraft mc, ClientLevel level, LocalPlayer localPlayer, long tick) {
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        AABB box = localPlayer.getBoundingBox().inflate(24.0);
        RandomSource rng = level.random;
        float timeSec = (level.getGameTime() % 240000L) / 20.0F;
        for (Player p : level.getEntitiesOfClass(Player.class, box,
                pl -> pl.isAlive() && pl.getMainHandItem().is(ModItems.TOGETSU) && pl.getOffhandItem().isEmpty())) {
            if (p == localPlayer && firstPerson) continue;
            ItemStack st = p.getMainHandItem();
            boolean fused = TogetsuAnimManager.shouldRenderAsFused(p.getId(), st, 0.0F);
            TogetsuGlowStyle glowStyle = TogetsuItem.getGlowStyle(st);
            int priRgb = glowStyle.resolvePrimaryRgb(TogetsuItem.getCustomPrimaryRgb(st), timeSec);
            int secRgb = glowStyle.resolveSecondaryRgb(TogetsuItem.getCustomSecondaryRgb(st), timeSec);
            float yawRad = p.yBodyRot * Mth.DEG_TO_RAD;
            double fwdX = -Math.sin(yawRad);
            double fwdZ = Math.cos(yawRad);
            double rightX = -Math.cos(yawRad);
            double rightZ = -Math.sin(yawRad);

            if (fused) {
                float u = rng.nextFloat();
                double r = Mth.lerp(u, -0.35, 0.45);
                double y = Mth.lerp(u, 0.72, 1.52);
                double f = 0.42 + (rng.nextDouble() - 0.5) * 0.14;
                TogetsuVfxRenderer.spawnBladeSparkle(
                        new Vec3(p.getX() + rightX * r + fwdX * f, p.getY() + y, p.getZ() + rightZ * r + fwdZ * f),
                        ((tick & 2L) == 0L) ? priRgb : secRgb, tick);
            } else if ((tick % 4L) == 0L) {
                // Kiếm phải cầm thuận phía trước + Kiếm trái cầm ngược bên hông trái
                TogetsuVfxRenderer.spawnBladeSparkle(
                        new Vec3(p.getX() + rightX * 0.36 + fwdX * 0.65, p.getY() + 0.96, p.getZ() + rightZ * 0.36 + fwdZ * 0.65),
                        secRgb, tick);
                TogetsuVfxRenderer.spawnBladeSparkle(
                        new Vec3(p.getX() - rightX * 0.46 - fwdX * 0.38, p.getY() + 0.76, p.getZ() - rightZ * 0.46 - fwdZ * 0.38),
                        priRgb, tick);
            }
        }
    }

    private static void spawnSilverScissorParticles(ClientLevel level, Vec3 pos) {
        for (int i = 0; i < 16; i++) {
            double ang = (Math.PI * 2.0 * i) / 16.0;
            level.addParticle((i % 2 == 0) ? ParticleTypes.CRIT : ParticleTypes.END_ROD,
                    pos.x, pos.y, pos.z,
                    Math.cos(ang) * 0.24, 0.08 + (i % 3) * 0.06, Math.sin(ang) * 0.24);
        }
    }

    private static void spawnVortexWindParticles(ClientLevel level, Vec3 pos, float yawDeg) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, yawDeg).normalize();
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        for (int s = 0; s < 14; s++) {
            double d = s * 0.26;
            double ang = s * 1.15;
            Vec3 p = pos.add(fwd.scale(d)).add(right.scale(Math.cos(ang) * 0.85)).add(0.0, Math.sin(ang) * 0.75, 0.0);
            level.addParticle((s % 2 == 0) ? LUNAR_CYAN : ParticleTypes.CLOUD, p.x, p.y, p.z,
                    fwd.x * 0.08, 0.02, fwd.z * 0.08);
        }
    }

    private static void spawnFusionBurstParticles(ClientLevel level, Vec3 pos, boolean fuse) {
        int count = fuse ? 24 : 12;
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count;
            double r = fuse ? 0.95 : 0.60;
            level.addParticle(fuse ? ((i % 2 == 0) ? ParticleTypes.END_ROD : LUNAR_CYAN) : WAXING_WHITE,
                    pos.x + Math.cos(ang) * r, pos.y + 0.12 + (i % 3) * 0.24, pos.z + Math.sin(ang) * r,
                    Math.cos(ang) * 0.18, 0.07, Math.sin(ang) * 0.18);
        }
    }

    private static void spawnGaleStepParticles(ClientLevel level, Vec3 origin, float yawDeg, float sideSign) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, yawDeg).normalize();
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        double sign = sideSign < 0.0F ? -1.0 : 1.0;
        Vec3 stepDir = right.scale(sign * 0.88).add(fwd.scale(0.47)).normalize();
        for (int i = 0; i < 16; i++) {
            double t = i / 15.0;
            Vec3 foot = origin.add(stepDir.scale(t * 1.35)).add(0.0, -0.78 + (i % 3) * 0.14, 0.0);
            Vec3 blade = origin.add(stepDir.scale(t * 1.25)).add(0.0, 0.08 + Math.sin(t * Math.PI) * 0.22, 0.0);
            level.addParticle(ParticleTypes.CLOUD, foot.x, foot.y, foot.z,
                    -stepDir.x * 0.06, 0.02, -stepDir.z * 0.06);
            level.addParticle((i % 2 == 0) ? WAXING_WHITE : ParticleTypes.END_ROD, blade.x, blade.y, blade.z,
                    stepDir.x * 0.10, 0.03, stepDir.z * 0.10);
        }
    }
}

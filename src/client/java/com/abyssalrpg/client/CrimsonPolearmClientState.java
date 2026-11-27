package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.combat.CrimsonPolearmMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.network.CrimsonPolearmActionC2SPayload;
import com.abyssalrpg.network.CrimsonPolearmSyncPayload;
import com.abyssalrpg.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

/**
 * Cầu nối Client cho **Crimson Moon's Semblance (`crimson_polearm` — Arlecchino)**:
 * - LMB đánh gió / Hold-to-Slash combo 3 nhịp cho cả Dạng Thương & Dạng Lưỡi Hái (`reset 1.2s`).
 * - Phím `[R]` đổi dạng tức thì Thương <-> Lưỡi Hái (bên cạnh `[RMB]`).
 * - Sinh hạt năng lượng Huyết Nguyệt đỏ thẫm khi biến hình và khi chém trúng ở Dạng Lưỡi Hái!
 */
public final class CrimsonPolearmClientState {
    private static final DustParticleOptions CRIMSON_ENERGY =
            new DustParticleOptions(new Vector3f(0.96F, 0.14F, 0.18F), 1.15F);
    private static final DustParticleOptions CRIMSON_CORE =
            new DustParticleOptions(new Vector3f(1.00F, 0.56F, 0.34F), 0.85F);

    private static long lastAirSwingTick = -100L;
    private static int localPredictedStep = 0;
    private static boolean wasAttackDown = false;

    private CrimsonPolearmClientState() {}

    public static void onClientAirSwing(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.CRIMSON_POLEARM)) {
            return;
        }
        long tick = CrimsonPolearmAnimManager.getClientTick();
        if (tick - lastAirSwingTick < 6L) {
            return;
        }
        if (tick - lastAirSwingTick > CrimsonPolearmCombatHandler.COMBO_RESET_TICKS) {
            localPredictedStep = 0;
        }
        lastAirSwingTick = tick;

        boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
        CrimsonPolearmMoveType move = CrimsonPolearmMoveType.comboByStep(scythe, localPredictedStep);
        localPredictedStep = (localPredictedStep + 1) % 3;
        CrimsonPolearmAnimManager.triggerMove(player.getId(), move, move.baseDisplayTicks);
        ClientPlayNetworking.send(new CrimsonPolearmActionC2SPayload(CrimsonPolearmActionC2SPayload.ACTION_AIR_SLASH, -1));
    }

    public static void onTransformKeyPressed(LocalPlayer player) {
        if (!player.getMainHandItem().is(ModItems.CRIMSON_POLEARM) || player.isSpectator()) {
            return;
        }
        ClientPlayNetworking.send(new CrimsonPolearmActionC2SPayload(CrimsonPolearmActionC2SPayload.ACTION_TOGGLE_FORM, -1));
    }

    public static void tickClient(Minecraft mc) {
        CrimsonPolearmAnimManager.tickClient(mc);
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackDown = false;
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.CRIMSON_POLEARM) || mc.screen != null || player.isSpectator()) {
            wasAttackDown = false;
            return;
        }

        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackDown;
        wasAttackDown = attackDown;
        HitResult hit = mc.hitResult;
        if (attackDown && !justPressed && WeaponsConfig.get().enableHoldToSlash
                && (hit == null || hit.getType() == HitResult.Type.MISS)) {
            onClientAirSwing(mc);
        }
    }

    public static void handleSyncPayload(ClientLevel level, CrimsonPolearmSyncPayload p) {
        CrimsonPolearmMoveType move = CrimsonPolearmMoveType.byId(p.moveId());
        if (p.eventType() == CrimsonPolearmSyncPayload.EVENT_SLASH
                || p.eventType() == CrimsonPolearmSyncPayload.EVENT_TRANSFORM) {
            CrimsonPolearmAnimManager.triggerMove(p.playerId(), move, p.durationTicks());
        }

        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        RandomSource rng = level.random;
        if (p.eventType() == CrimsonPolearmSyncPayload.EVENT_TRANSFORM) {
            int count = p.scytheForm() ? 18 : 10;
            for (int i = 0; i < count; i++) {
                double ang = (Math.PI * 2.0 * i) / count;
                double r = 0.55 + rng.nextDouble() * 0.45;
                level.addParticle((i % 3 == 0) ? CRIMSON_CORE : CRIMSON_ENERGY,
                        p.x() + Math.cos(ang) * r,
                        p.y() + (rng.nextDouble() - 0.3) * 0.65,
                        p.z() + Math.sin(ang) * r,
                        Math.cos(ang) * 0.08, 0.04, Math.sin(ang) * 0.08);
            }
        } else if (p.eventType() == CrimsonPolearmSyncPayload.EVENT_BLOOD_IMPACT) {
            int count = p.scytheForm() ? 14 : 7;
            if (p.scytheForm()) {
                level.addParticle(ParticleTypes.SWEEP_ATTACK, p.x(), p.y(), p.z(), 0.0, 0.0, 0.0);
            }
            for (int i = 0; i < count; i++) {
                double ang = rng.nextDouble() * Math.PI * 2.0;
                double spd = 0.08 + rng.nextDouble() * 0.10;
                level.addParticle((i % 3 == 0) ? CRIMSON_CORE : CRIMSON_ENERGY,
                        p.x() + (rng.nextDouble() - 0.5) * 0.5,
                        p.y() + (rng.nextDouble() - 0.5) * 0.5,
                        p.z() + (rng.nextDouble() - 0.5) * 0.5,
                        Math.cos(ang) * spd, 0.05 + rng.nextDouble() * 0.06, Math.sin(ang) * spd);
            }
        }
    }
}

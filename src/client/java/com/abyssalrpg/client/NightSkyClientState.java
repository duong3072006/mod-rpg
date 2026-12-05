package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.combat.NightSkyMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.NightSkyActionC2SPayload;
import com.abyssalrpg.network.NightSkySyncPayload;
import com.abyssalrpg.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

/**
 * Cầu nối Client cho **Night-Sky Blade (`abyssalrpg:night_sky_blade`)**:
 * - **LMB:** Combo 5 nhịp mặt đất (`Vertical -> Horizontal -> Slant -> Sonic
 * Leap -> Vorpal Strike`) + 3 đòn ngữ cảnh.
 * - **Hold RMB:** Đỡ Kiếm (`-70%` ST) & **Timed Parry (`0.20s`)**.
 * - **`[G]`:** Thu kiếm vào vỏ xanh navy bên hông trái / Rút kiếm khỏi vỏ
 * (`SHEATHE` / `UNSHEATHE`).
 * - **`[R]` / `Shift+[R]`:** Tuyệt Kỹ 1 (*Enhance Armament*) & Tuyệt Kỹ 2
 * (*Release Recollection*).
 */
public final class NightSkyClientState {
    private static final DustParticleOptions STARLIGHT_INDIGO = new DustParticleOptions(
            new Vector3f(0.32F, 0.24F, 0.62F), 0.78F);
    private static final DustParticleOptions STARLIGHT_AMETHYST = new DustParticleOptions(
            new Vector3f(0.56F, 0.42F, 0.85F), 0.72F);

    private static long lastSwingTick = -100L;
    private static long lastLocalOptimisticTick = -100L;
    private static long lastSheatheKeyTick = -100L;
    private static boolean wasAttackDown = false;

    private NightSkyClientState() {
    }

    public static void onClientAirSwing(Minecraft mc) {
        triggerLocalSwing(mc, true);
    }

    public static void onClientEntitySwing(Minecraft mc) {
        triggerLocalSwing(mc, false);
    }

    private static void triggerLocalSwing(Minecraft mc, boolean sendAirPacket) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()) {
            return;
        }
        if (!player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return;
        }
        NightSkyActionType cur = NightSkyMixinBridge.getActiveAction(player);
        float curAlpha = NightSkyMixinBridge.getActionProgress(player);
        if (cur != null && cur.isWeaponArt() && curAlpha < 0.82F) {
            return;
        }
        long tick = NightSkyMixinBridge.getClientTick();
        if (tick - lastSwingTick < 5L) {
            return;
        }
        lastSwingTick = tick;
        lastLocalOptimisticTick = tick;

        NightSkyMixinBridge.onPlayerSwing(player).ifPresent(triggered -> {
            if (WeaponsConfig.get().enableSlashVfx) {
                spawnLocalSlashParticles(mc.level, player, triggered.action());
            }
        });
        if (sendAirPacket) {
            ClientPlayNetworking.send(new NightSkyActionC2SPayload(NightSkyActionC2SPayload.ACTION_AIR_SLASH));
        }
    }

    /** Phím `[G]` chuyển đổi Thu kiếm về vỏ / Rút kiếm khỏi vỏ xanh navy! */
    public static void onSheatheKeyPressed(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()) {
            return;
        }
        if (!player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return;
        }
        long tick = NightSkyMixinBridge.getClientTick();
        if (tick - lastSheatheKeyTick < 8L) {
            return;
        }
        lastSheatheKeyTick = tick;
        boolean nextSheathed = !NightSkyMixinBridge.isSheathed(player);
        NightSkyMixinBridge.triggerSyncedMove(player,
                nextSheathed ? NightSkyMoveType.SHEATHE : NightSkyMoveType.UNSHEATHE);
        ClientPlayNetworking.send(new NightSkyActionC2SPayload(NightSkyActionC2SPayload.ACTION_TOGGLE_SHEATHE));
    }

    public static void onWeaponArtKeyPressed(LocalPlayer player, int artIndex) {
        if (player == null || !player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE) || player.isSpectator()) {
            return;
        }
        byte action = (artIndex == 2)
                ? NightSkyActionC2SPayload.ACTION_WEAPON_ART_2
                : NightSkyActionC2SPayload.ACTION_WEAPON_ART_1;
        ClientPlayNetworking.send(new NightSkyActionC2SPayload(action));
    }

    public static void tickClient(Minecraft mc) {
        NightSkyMixinBridge.tickClient(mc);

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackDown = false;
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.NIGHT_SKY_BLADE) || mc.screen != null || player.isSpectator() || player.isUsingItem()) {
            wasAttackDown = false;
            return;
        }

        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackDown;
        wasAttackDown = attackDown;
        HitResult hit = mc.hitResult;
        boolean canHoldAirSlash = (hit == null
                || hit.getType() == HitResult.Type.MISS
                || (player.isCreative() && hit.getType() == HitResult.Type.BLOCK));
        if (attackDown && !justPressed && WeaponsConfig.get().enableHoldToSlash && canHoldAirSlash) {
            onClientAirSwing(mc);
        }
    }

    private static void spawnLocalSlashParticles(ClientLevel level, Player player, NightSkyActionType action) {
        RandomSource rng = level.random;
        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad), fwdZ = Mth.cos(yawRad);
        double rightX = -Mth.cos(yawRad), rightZ = -Mth.sin(yawRad);
        double baseX = player.getX();
        double baseY = player.getY() + player.getBbHeight() * 0.62;
        double baseZ = player.getZ();

        int count = (action == NightSkyActionType.ATTACK_5 || action == NightSkyActionType.DASH_THRUST) ? 12 : 7;
        for (int i = 0; i < count; i++) {
            double u = (i / (double) Math.max(1, count - 1));
            double px, py, pz;
            if (action == NightSkyActionType.ATTACK_5 || action == NightSkyActionType.DASH_THRUST) {
                double dist = 0.8 + u * 2.8;
                px = baseX + fwdX * dist + (rng.nextDouble() - 0.5) * 0.16;
                py = baseY + (rng.nextDouble() - 0.5) * 0.16;
                pz = baseZ + fwdZ * dist + (rng.nextDouble() - 0.5) * 0.16;
            } else {
                double ang = (u * 2.0 - 1.0) * 1.15;
                double arcX = fwdX * Math.cos(ang) + rightX * Math.sin(ang);
                double arcZ = fwdZ * Math.cos(ang) + rightZ * Math.sin(ang);
                double rad = 1.65 + rng.nextDouble() * 0.42;
                px = baseX + arcX * rad;
                py = baseY + (u - 0.5) * (action == NightSkyActionType.ATTACK_3 ? 0.9 : -0.7);
                pz = baseZ + arcZ * rad;
            }
            level.addParticle((i % 2 == 0) ? STARLIGHT_INDIGO : STARLIGHT_AMETHYST, px, py, pz,
                    fwdX * 0.08, 0.02, fwdZ * 0.08);
        }
        if (action == NightSkyActionType.ATTACK_4 || action == NightSkyActionType.AIR_SLASH) {
            double impactX = baseX + fwdX * 1.35;
            double impactZ = baseZ + fwdZ * 1.35;
            double groundY = player.getY() + 0.10;
            for (int i = 0; i < 16; i++) {
                double ringAng = (Mth.TWO_PI * i) / 16.0;
                double cosA = Math.cos(ringAng), sinA = Math.sin(ringAng);
                level.addParticle((i % 3 == 0) ? ParticleTypes.FLAME : ((i % 2 == 0) ? ParticleTypes.CRIT : STARLIGHT_AMETHYST),
                        impactX + cosA * 0.45, groundY, impactZ + sinA * 0.45,
                        cosA * 0.22, 0.06 + rng.nextDouble() * 0.06, sinA * 0.22);
            }
        }
    }

    public static void handleSyncPayload(ClientLevel level, NightSkySyncPayload p) {
        long tick = NightSkyMixinBridge.getClientTick();
        NightSkyMoveType move = NightSkyMoveType.byId(p.moveId());
        Minecraft mc = Minecraft.getInstance();
        boolean isLocal = mc.player != null && mc.player.getId() == p.playerId();
        Entity ent = level.getEntity(p.playerId());

        if (p.eventType() == NightSkySyncPayload.EVENT_SHEATHE_STATE) {
            if (ent instanceof Player pl) {
                boolean isEcho = isLocal && (tick - lastSheatheKeyTick) <= 4L;
                if (!isEcho) {
                    NightSkyMixinBridge.triggerSyncedMove(pl, move);
                } else {
                    NightSkyMixinBridge.setSyncedSheathed(pl.getId(), move == NightSkyMoveType.SHEATHE);
                }
            }
            return;
        }

        if (p.eventType() == NightSkySyncPayload.EVENT_PARRY) {
            if (ent instanceof Player pl) {
                NightSkyMixinBridge.triggerSyncedMove(pl, NightSkyMoveType.PARRY_DEFLECT);
            }
            RandomSource rng = level.random;
            for (int i = 0; i < 12; i++) {
                double ang = (Mth.TWO_PI * i) / 12.0;
                level.addParticle((i % 2 == 0) ? ParticleTypes.CRIT : STARLIGHT_AMETHYST,
                        p.x() + Math.cos(ang) * 0.45,
                        p.y() + 0.15 + (rng.nextDouble() - 0.5) * 0.35,
                        p.z() + Math.sin(ang) * 0.45,
                        Math.cos(ang) * 0.16, 0.08, Math.sin(ang) * 0.16);
            }
            return;
        }

        if (p.eventType() == NightSkySyncPayload.EVENT_SLASH) {
            boolean duplicateEcho = isLocal && (tick - lastLocalOptimisticTick) <= 4L;
            if (!duplicateEcho && ent instanceof Player pl) {
                NightSkyMixinBridge.triggerSyncedMove(pl, move);
                if (WeaponsConfig.get().enableSlashVfx) {
                    spawnLocalSlashParticles(level, pl, NightSkyActionType.fromMoveType(move));
                }
            }
            return;
        }

        if (ent instanceof Player pl) {
            NightSkyMixinBridge.triggerSyncedMove(pl, move);
        }
        if (WeaponsConfig.get().enableSlashVfx) {
            RandomSource rng = level.random;
            boolean isArt2 = (p.eventType() == NightSkySyncPayload.EVENT_WEAPON_ART_2);
            int burst = isArt2 ? 28 : 18;
            double rad = isArt2 ? 3.6 : 2.5;
            for (int i = 0; i < burst; i++) {
                double ang = (Mth.TWO_PI * i) / burst;
                double r = 0.6 + rng.nextDouble() * rad;
                level.addParticle(
                        (i % 3 == 0) ? ParticleTypes.END_ROD : ((i % 2 == 0) ? STARLIGHT_INDIGO : STARLIGHT_AMETHYST),
                        p.x() + Math.cos(ang) * r,
                        p.y() + 0.2 + rng.nextDouble() * 1.4,
                        p.z() + Math.sin(ang) * r,
                        Math.cos(ang) * 0.14, 0.08 + rng.nextDouble() * 0.08, Math.sin(ang) * 0.14);
            }
        }
    }
}

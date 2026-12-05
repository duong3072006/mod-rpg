package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.bluerose.BlueRoseActionType;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.combat.BlueRoseMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.BlueRoseActionC2SPayload;
import com.abyssalrpg.network.BlueRoseSyncPayload;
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
 * Cầu nối Client cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**:
 * - **LMB:** Combo 5 nhịp Băng Kiếm + 3 đòn ngữ cảnh + hiệu ứng hạt băng tinh thể lam-ngọc!
 * - **Hold RMB:** Đỡ Kiếm Băng (`-70%` ST) & **Timed Frost Parry (`0.20s`)**.
 * - **`[G]`:** Thu kiếm về vỏ băng lam bên hông trái / Rút kiếm khỏi vỏ (`SHEATH` / `DRAW`).
 * - **`[R]` / `Shift+[R]`:** Enhance Armament (*Frost Bloom*) & Release Recollection (*Blue Rose Freeze*).
 */
public final class BlueRoseClientState {
    private static final DustParticleOptions GLACIAL_CYAN =
            new DustParticleOptions(new Vector3f(0.24F, 0.88F, 0.98F), 0.78F);
    private static final DustParticleOptions FROST_WHITE =
            new DustParticleOptions(new Vector3f(0.82F, 0.98F, 1.00F), 0.68F);

    private static long lastSwingTick = -100L;
    private static long lastLocalOptimisticTick = -100L;
    private static long lastSheatheKeyTick = -100L;
    private static boolean wasAttackDown = false;

    private BlueRoseClientState() {}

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
        if (!player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return;
        }
        BlueRoseActionType cur = BlueRoseMixinBridge.getActiveAction(player);
        float curAlpha = BlueRoseMixinBridge.getActionProgress(player);
        if (cur != null && cur.isWeaponArt() && curAlpha < 0.82F) {
            return;
        }
        long tick = BlueRoseMixinBridge.getClientTick();
        if (tick - lastSwingTick < 5L) {
            return;
        }
        lastSwingTick = tick;
        lastLocalOptimisticTick = tick;

        BlueRoseMixinBridge.onPlayerSwing(player).ifPresent(triggered -> {
            if (WeaponsConfig.get().enableSlashVfx) {
                spawnLocalFrostParticles(mc.level, player, triggered.action());
            }
        });
        if (sendAirPacket) {
            ClientPlayNetworking.send(new BlueRoseActionC2SPayload(BlueRoseActionC2SPayload.ACTION_AIR_SLASH));
        }
    }

    public static void onSheatheKeyPressed(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()) {
            return;
        }
        if (!player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return;
        }
        long tick = BlueRoseMixinBridge.getClientTick();
        if (tick - lastSheatheKeyTick < 8L) {
            return;
        }
        lastSheatheKeyTick = tick;
        boolean nextSheathed = !BlueRoseMixinBridge.isSheathed(player);
        BlueRoseMixinBridge.triggerSyncedMove(player, nextSheathed ? BlueRoseMoveType.SHEATHE : BlueRoseMoveType.UNSHEATHE);
        ClientPlayNetworking.send(new BlueRoseActionC2SPayload(BlueRoseActionC2SPayload.ACTION_TOGGLE_SHEATHE));
    }

    public static void onWeaponArtKeyPressed(LocalPlayer player, int artIndex) {
        if (player == null || !player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD) || player.isSpectator()) {
            return;
        }
        byte action = (artIndex == 2)
                ? BlueRoseActionC2SPayload.ACTION_WEAPON_ART_2
                : BlueRoseActionC2SPayload.ACTION_WEAPON_ART_1;
        ClientPlayNetworking.send(new BlueRoseActionC2SPayload(action));
    }

    public static void tickClient(Minecraft mc) {
        BlueRoseMixinBridge.tickClient(mc);

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackDown = false;
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.BLUE_ROSE_SWORD) || mc.screen != null || player.isSpectator() || player.isUsingItem()) {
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

    private static void spawnLocalFrostParticles(ClientLevel level, Player player, BlueRoseActionType action) {
        RandomSource rng = level.random;
        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad), fwdZ = Mth.cos(yawRad);
        double rightX = -Mth.cos(yawRad), rightZ = -Mth.sin(yawRad);
        double baseX = player.getX();
        double baseY = player.getY() + player.getBbHeight() * 0.62;
        double baseZ = player.getZ();

        int count = (action == BlueRoseActionType.ATTACK_5 || action == BlueRoseActionType.DASH_THRUST) ? 12 : 8;
        for (int i = 0; i < count; i++) {
            double u = (i / (double) Math.max(1, count - 1));
            double px, py, pz;
            if (action == BlueRoseActionType.ATTACK_5 || action == BlueRoseActionType.DASH_THRUST) {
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
                py = baseY + (u - 0.5) * (action == BlueRoseActionType.ATTACK_3 ? 0.9 : -0.7);
                pz = baseZ + arcZ * rad;
            }
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.SNOWFLAKE, px, py, pz, fwdX * 0.06, 0.03, fwdZ * 0.06);
            } else {
                level.addParticle((i % 2 == 0) ? GLACIAL_CYAN : FROST_WHITE, px, py, pz,
                        fwdX * 0.08, 0.02, fwdZ * 0.08);
            }
        }
        if (action == BlueRoseActionType.ATTACK_4 || action == BlueRoseActionType.AIR_SLASH) {
            double impactX = baseX + fwdX * 1.35;
            double impactZ = baseZ + fwdZ * 1.35;
            double groundY = player.getY() + 0.10;
            for (int i = 0; i < 16; i++) {
                double ringAng = (Mth.TWO_PI * i) / 16.0;
                double cosA = Math.cos(ringAng), sinA = Math.sin(ringAng);
                level.addParticle((i % 3 == 0) ? ParticleTypes.SNOWFLAKE : ((i % 2 == 0) ? ParticleTypes.CRIT : GLACIAL_CYAN),
                        impactX + cosA * 0.45, groundY, impactZ + sinA * 0.45,
                        cosA * 0.22, 0.06 + rng.nextDouble() * 0.06, sinA * 0.22);
            }
        }
    }

    public static void handleSyncPayload(ClientLevel level, BlueRoseSyncPayload p) {
        long tick = BlueRoseMixinBridge.getClientTick();
        BlueRoseMoveType move = BlueRoseMoveType.byId(p.moveId());
        Minecraft mc = Minecraft.getInstance();
        boolean isLocal = mc.player != null && mc.player.getId() == p.playerId();
        Entity ent = level.getEntity(p.playerId());

        if (p.eventType() == BlueRoseSyncPayload.EVENT_SHEATHE_STATE) {
            if (ent instanceof Player pl) {
                boolean isEcho = isLocal && (tick - lastSheatheKeyTick) <= 4L;
                if (!isEcho) {
                    BlueRoseMixinBridge.triggerSyncedMove(pl, move);
                } else {
                    BlueRoseMixinBridge.setSyncedSheathed(pl.getId(), move == BlueRoseMoveType.SHEATHE);
                }
            }
            return;
        }

        if (p.eventType() == BlueRoseSyncPayload.EVENT_PARRY) {
            if (ent instanceof Player pl) {
                BlueRoseMixinBridge.triggerSyncedMove(pl, BlueRoseMoveType.PARRY_DEFLECT);
            }
            RandomSource rng = level.random;
            for (int i = 0; i < 14; i++) {
                double ang = (Mth.TWO_PI * i) / 14.0;
                level.addParticle((i % 2 == 0) ? ParticleTypes.SNOWFLAKE : GLACIAL_CYAN,
                        p.x() + Math.cos(ang) * 0.45,
                        p.y() + 0.15 + (rng.nextDouble() - 0.5) * 0.35,
                        p.z() + Math.sin(ang) * 0.45,
                        Math.cos(ang) * 0.16, 0.08, Math.sin(ang) * 0.16);
            }
            return;
        }

        if (p.eventType() == BlueRoseSyncPayload.EVENT_SLASH) {
            boolean duplicateEcho = isLocal && (tick - lastLocalOptimisticTick) <= 4L;
            if (!duplicateEcho && ent instanceof Player pl) {
                BlueRoseMixinBridge.triggerSyncedMove(pl, move);
                if (WeaponsConfig.get().enableSlashVfx) {
                    spawnLocalFrostParticles(level, pl, BlueRoseActionType.fromMoveType(move));
                }
            }
            return;
        }

        if (ent instanceof Player pl) {
            BlueRoseMixinBridge.triggerSyncedMove(pl, move);
        }
        if (WeaponsConfig.get().enableSlashVfx) {
            RandomSource rng = level.random;
            boolean isArt2 = (p.eventType() == BlueRoseSyncPayload.EVENT_WEAPON_ART_2);
            int burst = isArt2 ? 36 : 24;
            double rad = isArt2 ? 4.4 : 3.2;
            for (int i = 0; i < burst; i++) {
                double ang = (Mth.TWO_PI * i) / burst;
                double r = 0.5 + rng.nextDouble() * rad;
                level.addParticle(
                        (i % 3 == 0) ? ParticleTypes.SNOWFLAKE : ((i % 2 == 0) ? GLACIAL_CYAN : FROST_WHITE),
                        p.x() + Math.cos(ang) * r,
                        p.y() + 0.15 + rng.nextDouble() * 1.5,
                        p.z() + Math.sin(ang) * r,
                        Math.cos(ang) * 0.14, 0.07 + rng.nextDouble() * 0.09, Math.sin(ang) * 0.14);
            }
        }
    }
}

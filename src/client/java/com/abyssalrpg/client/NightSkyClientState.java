package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.client.renderer.vfx.KiritoVfxRenderer;
import com.abyssalrpg.combat.KiritoDualBladesHandler;
import com.abyssalrpg.combat.NightSkyMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.BlueRoseActionC2SPayload;
import com.abyssalrpg.network.NightSkyActionC2SPayload;
import com.abyssalrpg.network.NightSkySyncPayload;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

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
    private static final DustParticleOptions STARLIGHT_VIOLET_DUST =
            new DustParticleOptions(new Vector3f(0.62F, 0.28F, 0.94F), 0.72F);
    private static final DustParticleOptions STARLIGHT_ICE_DUST =
            new DustParticleOptions(new Vector3f(0.28F, 0.88F, 1.00F), 0.68F);

    private static KeyMapping wingFlightKey;
    private static final DustParticleOptions STARLIGHT_INDIGO = new DustParticleOptions(
            new Vector3f(0.46F, 0.16F, 0.88F), 0.92F);
    private static final DustParticleOptions STARLIGHT_AMETHYST = new DustParticleOptions(
            new Vector3f(0.82F, 0.50F, 1.00F), 0.86F);

    private static long localCastLockUntilTick = -100L;
    private static long localNextAllowedSwingTick = -100L;
    private static long lastLocalOptimisticTick = -100L;
    private static long lastSheatheKeyTick = -100L;
    private static boolean wasAttackDown = false;

    private NightSkyClientState() {}

    public static void initKeybinds() {
        wingFlightKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.kirito_wing_flight",
                InputConstants.Type.MOUSE,
                GLFW.GLFW_MOUSE_BUTTON_5,
                "key.categories.abyssalrpg"));
    }

    public static String getWingFlightKeyDisplayName() {
        return wingFlightKey != null ? wingFlightKey.getTranslatedKeyMessage().getString() : "Button 5";
    }

    public static void applyLocalCastLock(int durationTicks) {
        long now = NightSkyMixinBridge.getClientTick();
        long until = now + Math.max(0, durationTicks);
        localCastLockUntilTick = Math.max(localCastLockUntilTick, until);
        localNextAllowedSwingTick = Math.max(localNextAllowedSwingTick, until);
    }

    public static boolean isLocalCastLocked() {
        return NightSkyMixinBridge.getClientTick() < localCastLockUntilTick;
    }

    public static boolean isLocalAttackBlocked(LocalPlayer player) {
        long now = NightSkyMixinBridge.getClientTick();
        if (now < localCastLockUntilTick || now < localNextAllowedSwingTick) {
            return true;
        }
        NightSkyActionType cur = NightSkyMixinBridge.getActiveAction(player);
        float curAlpha = NightSkyMixinBridge.getActionProgress(player);
        return cur != null && cur.isWeaponArt() && curAlpha < 0.86F;
    }

    public static void recordLocalAttackPacing(boolean twin, boolean finisher) {
        long now = NightSkyMixinBridge.getClientTick();
        long delay = finisher
                ? (twin ? KiritoDualBladesHandler.DUAL_FINISHER_RECOVERY_TICKS
                        : KiritoDualBladesHandler.SOLO_FINISHER_RECOVERY_TICKS)
                : (twin ? KiritoDualBladesHandler.DUAL_ATTACK_PACING_TICKS
                        : KiritoDualBladesHandler.SOLO_ATTACK_PACING_TICKS);
        localNextAllowedSwingTick = Math.max(localNextAllowedSwingTick, now + delay);
    }

    public static boolean onClientAirSwing(Minecraft mc) {
        return triggerLocalSwing(mc, true);
    }

    public static boolean onClientEntitySwing(Minecraft mc) {
        return triggerLocalSwing(mc, false);
    }

    /** Trả về `true` nếu đòn đánh bị khóa bởi Anti-Spam / Global Cast Lock (cần hủy click vanilla). */
    private static boolean triggerLocalSwing(Minecraft mc, boolean sendAirPacket) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()) {
            return false;
        }
        if (!player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return false;
        }
        if (isLocalAttackBlocked(player)) {
            return true;
        }
        long tick = NightSkyMixinBridge.getClientTick();
        lastLocalOptimisticTick = tick;

        boolean twin = KiritoDualBladesHandler.isKiritoTwinBlades(player);
        var opt = NightSkyMixinBridge.onPlayerSwing(player);
        opt.ifPresent(triggered -> {
            if (WeaponsConfig.get().enableSlashVfx) {
                spawnLocalSlashParticles(mc.level, player, triggered.action());
            }
        });
        boolean finisher = opt.map(t -> t.action() == NightSkyActionType.DUAL_10
                || t.action() == NightSkyActionType.ATTACK_5).orElse(false);
        recordLocalAttackPacing(twin, finisher);

        if (sendAirPacket) {
            ClientPlayNetworking.send(new NightSkyActionC2SPayload(NightSkyActionC2SPayload.ACTION_AIR_SLASH));
        }
        return false;
    }

    /** Phím `[G]` chuyển đổi Thu kiếm về vỏ / Rút kiếm khỏi vỏ xanh navy! */
    public static void onSheatheKeyPressed(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()
                || isLocalCastLocked()) {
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
        if (player == null || !player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)
                || player.isSpectator() || isLocalCastLocked()) {
            return;
        }
        byte action;
        if (artIndex == 2 && player.isShiftKeyDown() && KiritoDualBladesHandler.isKiritoTwinBlades(player)) {
            action = NightSkyActionC2SPayload.ACTION_ECLIPSE;
        } else {
            action = (artIndex == 2)
                    ? NightSkyActionC2SPayload.ACTION_WEAPON_ART_2
                    : NightSkyActionC2SPayload.ACTION_WEAPON_ART_1;
        }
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

        // Phím `bt5` (Mouse Button 5): Bật/tắt Đôi Cánh Bay 5 Phút khi cầm Song Kiếm Night-Sky + Blue Rose!
        while (wingFlightKey != null && wingFlightKey.consumeClick()) {
            if (mc.screen == null && !player.isSpectator()) {
                ItemStack main = player.getMainHandItem();
                if (main.is(ModItems.NIGHT_SKY_BLADE)) {
                    ClientPlayNetworking.send(new NightSkyActionC2SPayload(NightSkyActionC2SPayload.ACTION_WING_FLIGHT));
                } else if (main.is(ModItems.BLUE_ROSE_SWORD)) {
                    ClientPlayNetworking.send(new BlueRoseActionC2SPayload(BlueRoseActionC2SPayload.ACTION_WING_FLIGHT));
                }
            }
        }

        // Hạt ánh sao tím đậm quanh lưỡi Night-Sky Blade ở Tier 2 (>=60%) & Tier 3 (>=90%) + hào quang bay Song Kiếm!
        emitStarlightAbsorptionParticles(level, player);

        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.NIGHT_SKY_BLADE) || mc.screen != null || player.isSpectator() || player.isUsingItem()) {
            wasAttackDown = false;
            return;
        }

        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackDown;
        wasAttackDown = attackDown;
        HitResult hit = mc.hitResult;
        boolean canHoldAirSlash = (hit == null || hit.getType() != HitResult.Type.ENTITY);
        if (attackDown && !justPressed && WeaponsConfig.get().enableHoldToSlash && canHoldAirSlash) {
            onClientAirSwing(mc);
        }
    }

    private static void emitStarlightAbsorptionParticles(ClientLevel level, LocalPlayer player) {
        if (!WeaponsConfig.get().enableSlashVfx || !player.isAlive() || player.isSpectator()) {
            return;
        }
        long tick = NightSkyMixinBridge.getClientTick();
        int tier = KiritoVfxRenderer.getClientAbsorptionTier(player.getId());
        boolean flying = KiritoVfxRenderer.isWingFlightActive(player.getId(), tick);
        if (tier < 2 && !flying) {
            return;
        }
        int interval = (tier >= 3) ? 2 : 3;
        if ((tick % interval) != 0L) {
            return;
        }
        RandomSource rng = level.random;
        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double rightX = -Mth.cos(yawRad);
        double rightZ = -Mth.sin(yawRad);
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);

        // Hạt tinh tú tím đậm dọc lưỡi Night-Sky Blade (Tier 2 & Tier 3)
        if (tier >= 2 && (player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)
                || player.getOffhandItem().is(ModItems.NIGHT_SKY_BLADE))) {
            double sideSign = player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE) ? 0.42 : -0.42;
            double reach = 0.45 + rng.nextDouble() * 0.75;
            double px = player.getX() + rightX * sideSign + fwdX * reach + (rng.nextDouble() - 0.5) * 0.16;
            double py = player.getY() + 0.90 + rng.nextDouble() * 0.75;
            double pz = player.getZ() + rightZ * sideSign + fwdZ * reach + (rng.nextDouble() - 0.5) * 0.16;
            level.addParticle(STARLIGHT_VIOLET_DUST, px, py, pz, 0.0, 0.025, 0.0);
            if (tier >= 3 && rng.nextFloat() < 0.45F) {
                level.addParticle(ParticleTypes.END_ROD, px, py, pz, 0.0, 0.03, 0.0);
            }
        }
        // Hạt cánh nhị nguyên tím + băng khi đang bay Song Kiếm (bt5)
        if (flying) {
            double wingSpread = 0.88 + rng.nextDouble() * 0.74;
            double wy = player.getY() + 0.85 + rng.nextDouble() * 0.85;
            double rx = player.getX() + rightX * wingSpread - fwdX * 0.58;
            double rz = player.getZ() + rightZ * wingSpread - fwdZ * 0.58;
            double lx = player.getX() - rightX * wingSpread - fwdX * 0.58;
            double lz = player.getZ() - rightZ * wingSpread - fwdZ * 0.58;
            level.addParticle(STARLIGHT_VIOLET_DUST, rx, wy, rz, 0.0, -0.02, 0.0);
            level.addParticle(STARLIGHT_ICE_DUST, lx, wy, lz, 0.0, -0.02, 0.0);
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

        int count = (action == NightSkyActionType.ATTACK_5 || action == NightSkyActionType.DASH_THRUST
                || action == NightSkyActionType.DUAL_10) ? 14 : 10;
        for (int i = 0; i < count; i++) {
            double u = (i / (double) Math.max(1, count - 1));
            double px, py, pz;
            if (action == NightSkyActionType.ATTACK_5 || action == NightSkyActionType.DASH_THRUST) {
                double dist = 0.8 + u * 2.8;
                px = baseX + fwdX * dist + (rng.nextDouble() - 0.5) * 0.16;
                py = baseY + (rng.nextDouble() - 0.5) * 0.16;
                pz = baseZ + fwdZ * dist + (rng.nextDouble() - 0.5) * 0.16;
            } else {
                double ang = (u * 2.0 - 1.0) * 1.25;
                double arcX = fwdX * Math.cos(ang) + rightX * Math.sin(ang);
                double arcZ = fwdZ * Math.cos(ang) + rightZ * Math.sin(ang);
                double rad = 1.75 + rng.nextDouble() * 0.45;
                px = baseX + arcX * rad;
                py = baseY + (u - 0.5) * (action == NightSkyActionType.ATTACK_3 ? 0.95 : -0.75);
                pz = baseZ + arcZ * rad;
            }
            level.addParticle((i % 2 == 0) ? STARLIGHT_INDIGO : STARLIGHT_AMETHYST, px, py, pz,
                    fwdX * 0.09, 0.02, fwdZ * 0.09);
            if (i % 3 == 1) {
                level.addParticle(ParticleTypes.END_ROD, px, py, pz, fwdX * 0.06, 0.015, fwdZ * 0.06);
            }
        }
        if (action == NightSkyActionType.ATTACK_4 || action == NightSkyActionType.AIR_SLASH) {
            double impactX = baseX + fwdX * 1.35;
            double impactZ = baseZ + fwdZ * 1.35;
            double groundY = player.getY() + 0.10;
            for (int i = 0; i < 16; i++) {
                double ringAng = (Mth.TWO_PI * i) / 16.0;
                double cosA = Math.cos(ringAng), sinA = Math.sin(ringAng);
                level.addParticle(
                        (i % 3 == 0) ? ParticleTypes.FLAME : ((i % 2 == 0) ? ParticleTypes.CRIT : STARLIGHT_AMETHYST),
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

package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.combat.KiritoDualBladesHandler;
import com.abyssalrpg.combat.NightSkyMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.NightSkyActionC2SPayload;
import com.abyssalrpg.network.NightSkySyncPayload;
import com.abyssalrpg.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;

/**
 * Cầu nối Client cho **Night-Sky Blade** với hệ thống chống spam (`Attack Pacing` + `Finisher Recovery` + `Global Cast Lock`):
 * - Song Kiếm (10-Hit Combo): giãn cách `6 ticks` (`0.30s`), hồi thế sau Hit 10 `18 ticks` (`0.90s`).
 * - Đơn Kiếm (5-Hit Combo): giãn cách `11 ticks` (`0.55s`), hồi thế sau Hit 5 `20 ticks` (`1.00s`).
 * - `Global Cast Lock`: khóa đánh thường, đỡ đòn & bấm chồng skill trong suốt thời gian thi triển chiêu (`12–30 ticks`).
 */
public final class NightSkyClientState {
    private static long localNextAllowedSwingTick = -100L;
    private static long localCastLockUntilTick = -100L;
    private static long lastLocalOptimisticTick = -100L;
    private static long lastSheatheKeyTick = -100L;
    private static boolean wasAttackDown = false;

    private NightSkyClientState() {}

    public static void applyLocalCastLock(int durationTicks) {
        long now = NightSkyMixinBridge.getClientTick();
        long until = now + Math.max(0, durationTicks);
        localCastLockUntilTick = Math.max(localCastLockUntilTick, until);
        localNextAllowedSwingTick = Math.max(localNextAllowedSwingTick, until);
    }

    public static boolean isLocalCastLocked() {
        return NightSkyMixinBridge.getClientTick() < localCastLockUntilTick;
    }

    public static boolean isLocalAttackBlocked(Player player) {
        if (player == null) {
            return false;
        }
        long tick = NightSkyMixinBridge.getClientTick();
        return tick < localCastLockUntilTick || tick < localNextAllowedSwingTick;
    }

    public static void recordLocalAttackPacing(boolean isDual, boolean isFinisher) {
        long tick = NightSkyMixinBridge.getClientTick();
        long delay = isDual
                ? (isFinisher ? KiritoDualBladesHandler.DUAL_FINISHER_RECOVERY_TICKS : KiritoDualBladesHandler.DUAL_ATTACK_PACING_TICKS)
                : (isFinisher ? KiritoDualBladesHandler.SOLO_FINISHER_RECOVERY_TICKS : KiritoDualBladesHandler.SOLO_ATTACK_PACING_TICKS);
        localNextAllowedSwingTick = Math.max(localNextAllowedSwingTick, tick + delay);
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
        boolean finisher = opt.map(t -> t.action() == NightSkyActionType.DUAL_10 || t.action() == NightSkyActionType.ATTACK_5).orElse(false);
        recordLocalAttackPacing(twin, finisher);

        if (sendAirPacket) {
            ClientPlayNetworking.send(new NightSkyActionC2SPayload(NightSkyActionC2SPayload.ACTION_AIR_SLASH));
        }
        return false;
    }

    public static void onSheatheKeyPressed(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem() || isLocalCastLocked()) {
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
            return;
        }

        if (p.eventType() == NightSkySyncPayload.EVENT_SLASH) {
            boolean duplicateEcho = isLocal && (tick - lastLocalOptimisticTick) <= 3L;
            if (!duplicateEcho && ent instanceof Player pl) {
                NightSkyMixinBridge.triggerSyncedMove(pl, move);
            }
            return;
        }

        if (ent instanceof Player pl) {
            NightSkyMixinBridge.triggerSyncedMove(pl, move);
            if (isLocal && move.weaponArt) {
                applyLocalCastLock(Math.round(p.durationTicks()));
            }
        }
    }
}

package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.bluerose.BlueRoseActionType;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.combat.BlueRoseMoveType;
import com.abyssalrpg.combat.KiritoDualBladesHandler;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.BlueRoseActionC2SPayload;
import com.abyssalrpg.network.BlueRoseSyncPayload;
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
 * Cầu nối Client cho **Blue Rose Sword** dùng chung hệ khóa chống spam (`Global Cast Lock` & `Attack Pacing`)
 * với {@link NightSkyClientState} để chống lách nhịp bằng cách đổi tay kiếm!
 */
public final class BlueRoseClientState {
    private static long lastLocalOptimisticTick = -100L;
    private static long lastSheatheKeyTick = -100L;
    private static boolean wasAttackDown = false;

    private BlueRoseClientState() {}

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
        if (!player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        if (NightSkyClientState.isLocalAttackBlocked(player)) {
            return true;
        }
        long tick = BlueRoseMixinBridge.getClientTick();
        lastLocalOptimisticTick = tick;

        boolean twin = KiritoDualBladesHandler.isKiritoTwinBlades(player);
        var opt = BlueRoseMixinBridge.onPlayerSwing(player);
        boolean finisher = opt.map(t -> t.action() == BlueRoseActionType.DUAL_10 || t.action() == BlueRoseActionType.ATTACK_5).orElse(false);
        NightSkyClientState.recordLocalAttackPacing(twin, finisher);

        if (sendAirPacket) {
            ClientPlayNetworking.send(new BlueRoseActionC2SPayload(BlueRoseActionC2SPayload.ACTION_AIR_SLASH));
        }
        return false;
    }

    public static void onSheatheKeyPressed(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()
                || NightSkyClientState.isLocalCastLocked()) {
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
        if (player == null || !player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)
                || player.isSpectator() || NightSkyClientState.isLocalCastLocked()) {
            return;
        }
        byte action;
        if (artIndex == 2 && player.isShiftKeyDown() && KiritoDualBladesHandler.isKiritoTwinBlades(player)) {
            action = BlueRoseActionC2SPayload.ACTION_ECLIPSE;
        } else {
            action = (artIndex == 2)
                    ? BlueRoseActionC2SPayload.ACTION_WEAPON_ART_2
                    : BlueRoseActionC2SPayload.ACTION_WEAPON_ART_1;
        }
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
            return;
        }

        if (p.eventType() == BlueRoseSyncPayload.EVENT_SLASH) {
            boolean duplicateEcho = isLocal && (tick - lastLocalOptimisticTick) <= 3L;
            if (!duplicateEcho && ent instanceof Player pl) {
                BlueRoseMixinBridge.triggerSyncedMove(pl, move);
            }
            return;
        }

        if (ent instanceof Player pl) {
            BlueRoseMixinBridge.triggerSyncedMove(pl, move);
            if (isLocal && move.weaponArt) {
                NightSkyClientState.applyLocalCastLock(Math.round(p.durationTicks()));
            }
        }
    }
}

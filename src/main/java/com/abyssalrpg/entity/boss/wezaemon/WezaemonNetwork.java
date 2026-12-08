package com.abyssalrpg.entity.boss.wezaemon;

import com.abyssalrpg.cinematic.StartBossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Isolated network dispatcher for **Wezaemon the Tombguard (`abyssalrpg:wezaemon`)**.
 */
public final class WezaemonNetwork {
    private static boolean registered = false;

    private WezaemonNetwork() {}

    public static void registerPayloads() {
        if (registered) return;
        registered = true;
        PayloadTypeRegistry.playS2C().register(WezaemonEventS2CPayload.TYPE, WezaemonEventS2CPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StartBossCutscenePayload.TYPE, StartBossCutscenePayload.CODEC);
    }

    public static void broadcastBossCutscene(ServerLevel level, double x, double y, double z, double radius,
                                             int bossEntityId, int durationTicks) {
        double r2 = radius * radius;
        StartBossCutscenePayload payload = new StartBossCutscenePayload(bossEntityId, durationTicks);
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(x, y, z) <= r2) {
                ServerPlayNetworking.send(sp, payload);
            }
        }
    }

    public static void broadcast(ServerLevel level, double x, double y, double z, double radius,
                                 WezaemonEventS2CPayload payload) {
        double r2 = radius * radius;
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(x, y, z) <= r2) {
                ServerPlayNetworking.send(sp, payload);
            }
        }
    }

    public static void sendToPlayer(ServerPlayer player, WezaemonEventS2CPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }
}

package com.abyssalrpg.weapon.cultivation.frostsword;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Isolated CustomPacketPayload registration & broadcast helper for **Băng Hồn Cổ Kiếm**.
 */
public final class FrostSwordNetwork {
    private FrostSwordNetwork() {}

    public static void registerPayloads() {
        PayloadTypeRegistry.playC2S().register(FrostSwordActionC2SPayload.TYPE, FrostSwordActionC2SPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FrostSwordStateS2CPayload.TYPE, FrostSwordStateS2CPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FrostSwordVfxS2CPayload.TYPE, FrostSwordVfxS2CPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(FrostSwordActionC2SPayload.TYPE, (payload, ctx) ->
                ctx.server().execute(() -> FrostSwordCultivationManager.handleActionPacket(ctx.player(), payload)));
    }

    public static void broadcastState(ServerLevel level, ServerPlayer source, FrostSwordStateS2CPayload payload) {
        double maxDistSq = 96.0 * 96.0;
        for (ServerPlayer viewer : level.players()) {
            if (viewer == source || viewer.distanceToSqr(source) <= maxDistSq) {
                ServerPlayNetworking.send(viewer, payload);
            }
        }
    }

    public static void broadcastVfx(ServerLevel level, double x, double y, double z, FrostSwordVfxS2CPayload payload) {
        double maxDistSq = 96.0 * 96.0;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(x, y, z) <= maxDistSq) {
                ServerPlayNetworking.send(viewer, payload);
            }
        }
    }
}

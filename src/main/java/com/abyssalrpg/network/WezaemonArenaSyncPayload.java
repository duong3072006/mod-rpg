package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C sync packet for the active **Wezaemon Moonlit Cherry Blossom Arena**:
 * locks the local client sky to starry midnight (`18000` ticks), renders the
 * translucent 34-block circular energy boundary while Wezaemon is active, and
 * indicates whether the local player is inside the **Tombguard's Oath** Equalizer Field.
 */
public record WezaemonArenaSyncPayload(
        boolean active,
        boolean equalized,
        double centerX,
        double centerY,
        double centerZ,
        float radius
) implements CustomPacketPayload {
    public static final Type<WezaemonArenaSyncPayload> TYPE =
            new Type<>(AbyssalRpgMod.id("wezaemon_arena_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WezaemonArenaSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public WezaemonArenaSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    return new WezaemonArenaSyncPayload(
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readFloat()
                    );
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, WezaemonArenaSyncPayload payload) {
                    buf.writeBoolean(payload.active);
                    buf.writeBoolean(payload.equalized);
                    buf.writeDouble(payload.centerX);
                    buf.writeDouble(payload.centerY);
                    buf.writeDouble(payload.centerZ);
                    buf.writeFloat(payload.radius);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

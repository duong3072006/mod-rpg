package com.abyssalrpg.cinematic;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Reusable S2C Custom Payload launching a Boss Ultimate Cutscene (`StartBossCutscenePayload`)
 * for nearby spectators/challengers (e.g. Wezaemon's 100-tick / 5.0s **Tensei (天晴)**).
 */
public record StartBossCutscenePayload(
        int bossEntityId,
        int durationTicks
) implements CustomPacketPayload {

    public static final Type<StartBossCutscenePayload> TYPE =
            new Type<>(AbyssalRpgMod.id("start_boss_cutscene"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StartBossCutscenePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public StartBossCutscenePayload decode(RegistryFriendlyByteBuf buf) {
                    return new StartBossCutscenePayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, StartBossCutscenePayload p) {
                    buf.writeVarInt(p.bossEntityId);
                    buf.writeVarInt(p.durationTicks);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

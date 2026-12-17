package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói C2S gửi hành động của **Night-Sky Blade (`abyssalrpg:night_sky_blade`)**
 * từ Client lên Server.
 */
public record NightSkyActionC2SPayload(byte actionId) implements CustomPacketPayload {
    public static final byte ACTION_AIR_SLASH = 0;
    public static final byte ACTION_WEAPON_ART_1 = 1;
    public static final byte ACTION_WEAPON_ART_2 = 2;
    public static final byte ACTION_TOGGLE_SHEATHE = 3;
    public static final byte ACTION_ECLIPSE = 4;
    public static final byte ACTION_WING_FLIGHT = 5;

    public static final Type<NightSkyActionC2SPayload> TYPE = new Type<>(AbyssalRpgMod.id("night_sky_action_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NightSkyActionC2SPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeByte(p.actionId),
            buf -> new NightSkyActionC2SPayload(buf.readByte()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.abyssalrpg.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> Server Cultivation Action & Flight Steering Payload for **Băng Hồn Cổ Kiếm**.
 */
public record FrostSwordActionC2SPayload(
        byte action,
        float forward,
        float strafe,
        float vertical,
        float yawDeg,
        float pitchDeg
) implements CustomPacketPayload {

    public static final byte ACTION_TOGGLE_FLIGHT = 0;
    public static final byte ACTION_FLIGHT_BOOST = 1;
    public static final byte ACTION_TELEKINETIC_SLASH = 2;
    public static final byte ACTION_TOGGLE_GUARD = 3;
    public static final byte ACTION_CAST_MYRIAD = 4;
    public static final byte ACTION_FLIGHT_INPUT = 5;

    public static final CustomPacketPayload.Type<FrostSwordActionC2SPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("frost_sword_action_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FrostSwordActionC2SPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.action);
                buf.writeFloat(p.forward);
                buf.writeFloat(p.strafe);
                buf.writeFloat(p.vertical);
                buf.writeFloat(p.yawDeg);
                buf.writeFloat(p.pitchDeg);
            },
            buf -> new FrostSwordActionC2SPayload(
                    buf.readByte(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat()
            )
    );

    public static FrostSwordActionC2SPayload simple(byte action) {
        return new FrostSwordActionC2SPayload(action, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

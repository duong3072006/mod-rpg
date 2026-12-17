package com.abyssalrpg.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Lightweight Server -> Client Cultivation Sword VFX Event Packet (zero particle-packet spam!).
 */
public record FrostSwordVfxS2CPayload(
        byte kind,
        int ownerId,
        double x,
        double y,
        double z,
        float yawDeg,
        float pitchDeg,
        float rollDeg,
        float scale
) implements CustomPacketPayload {

    public static final byte VFX_SLASH_ARC_HORIZ = 0;
    public static final byte VFX_SLASH_ARC_DIAG = 1;
    public static final byte VFX_PIERCE_CHARGE_RING = 2;
    public static final byte VFX_PIERCE_BURST = 3;
    public static final byte VFX_MOUNT_RING = 4;
    public static final byte VFX_BOOST_RING = 5;
    public static final byte VFX_GUARD_SLASH = 6;
    public static final byte VFX_MYRIAD_GRAND_IMPACT = 7;

    public static final CustomPacketPayload.Type<FrostSwordVfxS2CPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("frost_sword_vfx_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FrostSwordVfxS2CPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.kind);
                buf.writeVarInt(p.ownerId);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.yawDeg);
                buf.writeFloat(p.pitchDeg);
                buf.writeFloat(p.rollDeg);
                buf.writeFloat(p.scale);
            },
            buf -> new FrostSwordVfxS2CPayload(
                    buf.readByte(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

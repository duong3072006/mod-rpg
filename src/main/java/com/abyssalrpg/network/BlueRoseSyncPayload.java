package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói S2C đồng bộ hoạt ảnh băng kiếm và hiệu ứng Hoa Hồng Xanh của **Blue Rose Sword
 * (`abyssalrpg:blue_rose_sword`)**.
 */
public record BlueRoseSyncPayload(
        byte eventType,
        int playerId,
        byte moveId,
        float durationTicks,
        double x,
        double y,
        double z,
        float yawDeg) implements CustomPacketPayload {
    public static final byte EVENT_SLASH = 0;
    public static final byte EVENT_WEAPON_ART_1 = 1;
    public static final byte EVENT_WEAPON_ART_2 = 2;
    public static final byte EVENT_SHEATHE_STATE = 3;
    public static final byte EVENT_PARRY = 4;

    public static final Type<BlueRoseSyncPayload> TYPE = new Type<>(AbyssalRpgMod.id("blue_rose_sync_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlueRoseSyncPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.eventType);
                buf.writeVarInt(p.playerId);
                buf.writeByte(p.moveId);
                buf.writeFloat(p.durationTicks);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.yawDeg);
            },
            buf -> new BlueRoseSyncPayload(
                    buf.readByte(),
                    buf.readVarInt(),
                    buf.readByte(),
                    buf.readFloat(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

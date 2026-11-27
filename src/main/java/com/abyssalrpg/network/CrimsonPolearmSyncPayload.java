package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói S2C đồng bộ animation biến hình (`transform_to_scythe` / `transform_to_spear`),
 * 3 nhịp combo Thương & Lưỡi Hái, và hiệu ứng Huyết Nguyệt cho **Crimson Moon's Semblance**.
 */
public record CrimsonPolearmSyncPayload(
        byte eventType,
        int playerId,
        byte moveId,
        boolean scytheForm,
        float durationTicks,
        double x,
        double y,
        double z,
        float yawDeg
) implements CustomPacketPayload {
    public static final byte EVENT_SLASH = 0;
    public static final byte EVENT_TRANSFORM = 1;
    public static final byte EVENT_BLOOD_IMPACT = 2;

    public static final Type<CrimsonPolearmSyncPayload> TYPE =
            new Type<>(AbyssalRpgMod.id("crimson_polearm_sync_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CrimsonPolearmSyncPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.eventType);
                buf.writeVarInt(p.playerId);
                buf.writeByte(p.moveId);
                buf.writeBoolean(p.scytheForm);
                buf.writeFloat(p.durationTicks);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.yawDeg);
            },
            buf -> new CrimsonPolearmSyncPayload(
                    buf.readByte(),
                    buf.readVarInt(),
                    buf.readByte(),
                    buf.readBoolean(),
                    buf.readFloat(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

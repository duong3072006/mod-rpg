package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói S2C đồng bộ animation & VFX tối giản (Đường chém/đâm nhạt + Vòng tròn ma pháp 2D Fairy Tail)
 * cho **Crimson Moon's Semblance (`crimson_polearm`)**.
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
    public static final byte EVENT_SKILL = 2;
    public static final byte EVENT_PARRY = 3;
    public static final byte EVENT_SKILL_CUTS = 4;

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

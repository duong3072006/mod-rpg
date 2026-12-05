package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói S2C đồng bộ hoạt ảnh kiếm kỹ và hiệu ứng tinh tú của **Night-Sky Blade
 * (`abyssalrpg:night_sky_blade`)**.
 */
public record NightSkySyncPayload(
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

        public static final Type<NightSkySyncPayload> TYPE = new Type<>(AbyssalRpgMod.id("night_sky_sync_s2c"));

        public static final StreamCodec<RegistryFriendlyByteBuf, NightSkySyncPayload> CODEC = StreamCodec.of(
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
                        buf -> new NightSkySyncPayload(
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

package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C đồng bộ animation, VFX vòng phép Fairy Tail & Sóng Thần 3D cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - `EVENT_CAST_COMMAND = 0`: Phát animation ra lệnh phép thuật (`moveId`, `durationTicks`).
 * - `EVENT_HIT_STOP = 1`: Đóng băng hitstop (`3 ticks`).
 * - `EVENT_MAGIC_CIRCLE = 2`: Mở vòng phép Fairy Tail tại `(x, y, z)`, hướng `(yawDeg, pitchDeg)`;
 *   `moveId == CIRCLE_HORIZONTAL (1)` = vòng nằm ngang trên không (Hit 4); `CIRCLE_VERTICAL (0)` = vòng dựng đứng;
 *   `param1 = startScale`, `param2 = endScale`, `durationTicks` = thời gian mở trước khi tan `7t (0.35s)`.
 * - `EVENT_AOE_RING = 3`: Vòng nổ nước AOE mảnh (`param1 = radius`) khi mũi đinh ba Hit 4 / Aerial Rain chạm đích.
 * - `EVENT_TIDAL_WAVE = 4`: Triệu hồi **Sóng Thần 3D cuộn ống (`Tidal Wave`)** từ `(x, y, z)` theo `yawDeg`,
 *   `param1 = rangeBlocks (22.0)`, `param2 = widthBlocks (9.6)`, `durationTicks = 28.0`.
 * - `EVENT_DECA_START = 5`: Khởi phát **Thập Thương Thần Phạt** (`18t`), bung vòng phép lớn `0.4 -> 2.8` sau/trên lưng.
 */
public record SeaWeaponsSyncPayload(
        byte eventType,
        int playerId,
        byte moveId,
        float durationTicks,
        double x,
        double y,
        double z,
        float yawDeg,
        float pitchDeg,
        float param1,
        float param2
) implements CustomPacketPayload {
    public static final byte EVENT_CAST_COMMAND = 0;
    public static final byte EVENT_HIT_STOP = 1;
    public static final byte EVENT_MAGIC_CIRCLE = 2;
    public static final byte EVENT_AOE_RING = 3;
    public static final byte EVENT_TIDAL_WAVE = 4;
    public static final byte EVENT_DECA_START = 5;

    public static final byte CIRCLE_VERTICAL = 0;
    public static final byte CIRCLE_HORIZONTAL = 1;
    public static final byte CIRCLE_GRAND_REAR = 2;
    public static final byte CIRCLE_TSUNAMI_PORTAL = 3;
    public static final byte CIRCLE_NORMAL_EMERGE = 4;

    public static final Type<SeaWeaponsSyncPayload> TYPE =
            new Type<>(AbyssalRpgMod.id("sea_weapons_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SeaWeaponsSyncPayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeByte(p.eventType);
                        buf.writeVarInt(p.playerId);
                        buf.writeByte(p.moveId);
                        buf.writeFloat(p.durationTicks);
                        buf.writeDouble(p.x);
                        buf.writeDouble(p.y);
                        buf.writeDouble(p.z);
                        buf.writeFloat(p.yawDeg);
                        buf.writeFloat(p.pitchDeg);
                        buf.writeFloat(p.param1);
                        buf.writeFloat(p.param2);
                    },
                    buf -> new SeaWeaponsSyncPayload(
                            buf.readByte(),
                            buf.readVarInt(),
                            buf.readByte(),
                            buf.readFloat(),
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

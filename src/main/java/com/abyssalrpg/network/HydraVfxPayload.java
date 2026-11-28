package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C siêu gọn kích hoạt toàn bộ VFX Anime Sắc Nét cho Boss Spirit Hydra 4 Đầu
 * (6 đòn đánh thường vệt xanh linh hồn không khói, 8 kỹ năng vòng phép Fairy Tail 2D & lửa linh hồn, 3 cơ chế phản đòn).
 */
public record HydraVfxPayload(
        byte kind,
        double x,
        double y,
        double z,
        float dirX,
        float dirY,
        float dirZ,
        float radius,
        int aux
) implements CustomPacketPayload {
    // --- III. 6 Đòn Đánh Thường (chỉ vệt chém/đâm mảnh xanh linh hồn, 0 khói bụi!) ---
    public static final byte KIND_BITE_SLASH = 1;
    public static final byte KIND_FANG_WHIP_ARC = 2;
    public static final byte KIND_QUAD_SPEAR_THRUST = 3;
    public static final byte KIND_TAIL_SWEEP_ARC = 4;
    public static final byte KIND_TAIL_SLAM_CRACK = 5;
    public static final byte KIND_PINCER_CLAMP = 6;

    // --- IV. 8 Kỹ Năng Đặc Biệt (Vòng Phép Fairy Tail 2D & Lửa Linh Hồn) ---
    public static final byte KIND_FLAME_ROAR_CIRCLE = 7;
    public static final byte KIND_FLAME_ROAR_STREAM = 8;
    public static final byte KIND_PRISON_CIRCLE = 9;
    public static final byte KIND_PRISON_SPIKE = 10;
    public static final byte KIND_METEOR_SKY_CIRCLE = 11;
    public static final byte KIND_METEOR_STREAK = 12;
    public static final byte KIND_SOUL_FIRE_PATCH = 13;
    public static final byte KIND_CONVERGENCE_CIRCLE = 14;
    public static final byte KIND_CONVERGENCE_BEAM = 15;
    public static final byte KIND_QUAD_SHOCKWAVE = 16;
    public static final byte KIND_SOUL_CHAIN = 17;
    public static final byte KIND_MAELSTROM_SLASH = 18;
    public static final byte KIND_REGEN_BURN = 19;
    public static final byte KIND_REGEN_CIRCLE = 20;

    // --- V. 3 Cơ Chế Đỡ Đòn & Phản Dame ---
    public static final byte KIND_PHALANX_REFLECT = 21;
    public static final byte KIND_FANG_PARRY = 22;
    public static final byte KIND_TAIL_COUNTER_SLASH = 23;

    public static final Type<HydraVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("hydra_vfx"));

    public static final StreamCodec<FriendlyByteBuf, HydraVfxPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.kind);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.dirX);
                buf.writeFloat(p.dirY);
                buf.writeFloat(p.dirZ);
                buf.writeFloat(p.radius);
                buf.writeInt(p.aux);
            },
            buf -> new HydraVfxPayload(
                    buf.readByte(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

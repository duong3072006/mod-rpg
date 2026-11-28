package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C siêu gọn kích hoạt trọn bộ VFX Anime Sắc Nét cho Boss Rắn Hổ Mang Jörmungandr v4:
 * - 5 Đòn Đánh Thường: chỉ vệt chém/cắn mảnh tím đen - đỏ thẫm & đường nứt tím (0 khói mù!).
 * - 8 Kỹ Năng Đặc Biệt: vòng phép 2D Fairy Tail sắc nét, luồng lửa độc UV-Scrolling 35b,
 *   7 vòng phép trời & 7 mũi nanh, đại ma pháp trận 14b & gai vảy đen, kiếm khí chữ X 30b,
 *   2 bóng ma rắn kẹp sườn, ánh nhìn Gorgon hình nón đỏ 22b & đại vụ nổ Tận Thế 18b!
 * - 3 Thế Đỡ Đòn & Phản Công: khiên vòng phép Bạnh Cổ, tia lửa Parry "Klang!", vỏ xác rắn Lột Xác!
 */
public record JormungandrVfxPayload(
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
    // --- III. 5 Đòn Đánh Thường ---
    public static final byte KIND_VIPER_STRIKE_SHOCK = 1;
    public static final byte KIND_HOOD_SWEEP_ARC = 2;
    public static final byte KIND_TAIL_WHIP_ARC = 3;
    public static final byte KIND_TAIL_SPEAR_CRACK = 4;
    public static final byte KIND_CONSTRICTOR_RING = 5;

    // --- IV. 8 Kỹ Năng Đặc Biệt ---
    public static final byte KIND_VENOM_ROAR_CIRCLES = 6;
    public static final byte KIND_VENOM_ROAR_BEAM = 7;
    public static final byte KIND_VENOM_FIRE_PATCH = 8;
    public static final byte KIND_FANG_BARRAGE_CIRCLE = 9;
    public static final byte KIND_FANG_BARRAGE_STREAK = 10;
    public static final byte KIND_AMBUSH_TRACK_CIRCLE = 11;
    public static final byte KIND_AMBUSH_ERUPT = 12;
    public static final byte KIND_COILING_DOMAIN_CIRCLE = 13;
    public static final byte KIND_COILING_DOMAIN_SPIKE = 14;
    public static final byte KIND_HOOD_GALE_SLASH = 15;
    public static final byte KIND_PHANTOM_MIRAGE_LUNGE = 16;
    public static final byte KIND_GORGON_EYE_CIRCLE = 17;
    public static final byte KIND_WORLD_EATER_MAW_CIRCLE = 18;
    public static final byte KIND_WORLD_EATER_EXPLOSION = 19;

    // --- V. 3 Thế Đỡ Đòn & Phản Công ---
    public static final byte KIND_HOOD_AEGIS_SHIELD = 20;
    public static final byte KIND_HOOD_AEGIS_SPIKE = 21;
    public static final byte KIND_FANG_DEFLECT_SPARK = 22;
    public static final byte KIND_SHED_SKIN_HUSK = 23;

    public static final Type<JormungandrVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("jormungandr_vfx"));

    public static final StreamCodec<FriendlyByteBuf, JormungandrVfxPayload> CODEC = StreamCodec.of(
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
            buf -> new JormungandrVfxPayload(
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

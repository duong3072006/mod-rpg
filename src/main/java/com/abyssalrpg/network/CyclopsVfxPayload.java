package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C siêu gọn cho hệ thống VFX tối giản sắc nét Additive (vòng phép thuật 2D kiểu Fairy Tail
 * màu cam đỏ, vệt vung mảnh, gai đá 6 cạnh, lồng Hắc Ngục, sóng đất Cuồng Nộ — 0 khói mù) của Cyclops Warden.
 */
public record CyclopsVfxPayload(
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
    /** Vệt vung mảnh cam đỏ (aux=0 hoành tảo ngang, 1 đấm móc trái, 2 đập dọc chùy). */
    public static final byte KIND_SLASH_ARC = 1;
    /** 1 vòng sóng xung kích phẳng sắc nét tại điểm đập chùy / dậm chân phản đòn. */
    public static final byte KIND_FLAT_SHOCKWAVE = 2;
    /** Sóng va đập dọc lồng giam sắt khi húc vai (Hit 4). */
    public static final byte KIND_SHOULDER_IMPACT = 3;
    /** Vòng phép thuật 2D phẳng kiểu Fairy Tail màu cam đỏ dưới đất. aux = durationTicks. */
    public static final byte KIND_FAIRY_CIRCLE = 4;
    /** Vòng phép chắn 2D dọc kiểu Fairy Tail trước ngực khi đưa chùy gai đỡ đòn. aux = durationTicks. */
    public static final byte KIND_VERTICAL_GUARD = 5;
    /** Mũi gai đá nhọn 6 cạnh trồi lên từ vòng phép nhỏ (Địa Chấn Thiết Chùy — hàng 5 gai dài 18b). aux = durationTicks. */
    public static final byte KIND_STONE_SPIKE = 6;
    /** Lồng song sắt năng lượng cam đỏ giam cầm mục tiêu trong 2.0s (40 ticks) — Hắc Ngục Triệu Hồi. aux = durationTicks. */
    public static final byte KIND_DARK_PRISON = 7;
    /** Vụ nổ gầm vang Cuồng Nộ Khổng Lồ (đại vòng phép 2D cam đỏ + sóng đẩy lùi 8 blocks). aux = durationTicks. */
    public static final byte KIND_RAMPAGE_ROAR = 8;
    /** Vệt sóng đất cam đỏ phóng tới trước từ đòn đánh thường cường hóa trong trạng thái Cuồng Nộ! radius = quãng đường bay. */
    public static final byte KIND_GROUND_WAVE = 9;
    /** Lóe sáng cam vàng khi đỡ đòn bằng chùy gai & kích hoạt phản đấm móc. */
    public static final byte KIND_GUARD_COUNTER_FLASH = 10;

    public static final Type<CyclopsVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("cyclops_vfx"));

    public static final StreamCodec<FriendlyByteBuf, CyclopsVfxPayload> CODEC = StreamCodec.of(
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
            buf -> new CyclopsVfxPayload(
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

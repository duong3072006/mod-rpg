package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Payload S2C gọn nhẹ cho toàn bộ VFX Anime sắc nét của Boss Fel (Fenrir — Thần Sói Bão Tố):
 * - 6 Đòn Đánh Thường: chỉ vệt chém mảnh trắng-xanh / bạc sắc nét (tuyệt đối không khói bụi!).
 * - 8 Kỹ Năng Đặc Biệt đa nguyên tố (Phong, Hỏa, Băng, Lôi, Thổ, Thủy, Thần Thánh, Tuyệt Kỹ)
 *   kết hợp vòng phép 2D kiểu Fairy Tail sắc nét theo đúng màu từng hệ.
 * - 3 Cơ Chế Đỡ Đòn & Phản Dame (Kết Giới Thần Thú, Bờm Gai Phản Kích, Thuấn Di Tàn Ảnh).
 */
public record FenrirVfxPayload(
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
    // --- II. 6 Đòn Đánh Thường (Vệt chém mảnh trắng-xanh / bạc, 0 khói bụi!) ---
    public static final byte KIND_CLAW_SWIPE = 1;        // 3 vệt cào mảnh trắng xanh
    public static final byte KIND_TWIN_FANG_X = 2;       // 2 vệt chém chữ X màu bạc (aux=0 ngang, aux=1 chéo)
    public static final byte KIND_CRUSHING_JAW = 3;      // Chớp hàm cắn xé + vệt giật ngang bạc
    public static final byte KIND_SHOULDER_RAM = 4;      // Vệt húc ngang bờm gai trắng xanh + tia chảy máu
    public static final byte KIND_GALE_TAIL_WHIP = 5;    // Dải vệt gió bán nguyệt trắng bạc quét sát đất
    public static final byte KIND_APEX_POUNCE_LAND = 6;  // Sóng chấn động gió trắng nhạt khi đáp đất

    // --- III. 8 Kỹ Năng Đặc Biệt Đa Nguyên Tố (Vòng phép 2D Fairy Tail) ---
    public static final byte KIND_WIND_CUTTER_CIRCLE = 7;  // Vòng phép 2D xanh ngọc trước chân phải
    public static final byte KIND_WIND_CUTTER_BLADE = 8;   // 3 lưỡi liềm gió xanh bạc bay xuyên 25 blocks
    public static final byte KIND_HELLFIRE_CIRCLES = 9;    // 2 vòng phép 2D đỏ cam xoay ngược chiều trước mõm
    public static final byte KIND_HELLFIRE_STREAM = 10;    // Luồng lửa xanh/đỏ UV-Scrolling dài 22 blocks
    public static final byte KIND_GLACIAL_CIRCLE = 11;     // Đại ma pháp trận băng 2D r=10 blocks trên đất
    public static final byte KIND_GLACIAL_SPIRE = 12;      // Cột băng nhọn 3D trồi thẳng từ đất
    public static final byte KIND_THUNDER_SKY_CIRCLE = 13; // Vòng phép 2D vàng tím lơ lửng trên trời
    public static final byte KIND_THUNDER_BOLT = 14;       // Tia sét 3D sắc nét giáng từ vòng phép trời xuống đất
    public static final byte KIND_EARTH_SPIRE = 15;        // Mũi nhọn đá 3D trồi lên dọc đường thẳng 18 blocks
    public static final byte KIND_AQUA_VORTEX = 16;        // Vòng phép xanh biển + cột lốc xoáy nước trong suốt
    public static final byte KIND_SANCTUARY_CIRCLE = 17;   // Vòng phép 2D lớn màu vàng kim trước ngực
    public static final byte KIND_SANCTUARY_BEAM = 18;     // Chùm tia sáng Thần Thánh vàng trắng xuyên mục tiêu
    public static final byte KIND_SOVEREIGN_ROAR = 19;     // 3 vòng sóng áp chế trắng bạc lan rộng 18 blocks

    // --- IV. 3 Cơ Chế Đỡ Đòn & Phản Công ---
    public static final byte KIND_AEGIS_BARRIER_ON = 20;   // Kết giới hình cầu + vòng phép 2D xanh bạc (aux=entityId)
    public static final byte KIND_AEGIS_REFLECT = 21;      // Lóe sáng phản 40% sát thương + tia đẩy lùi 4 blocks
    public static final byte KIND_MANE_DEFLECT = 22;       // Tia lửa trắng xanh + chớp Parry gạt vũ khí
    public static final byte KIND_SHADOW_STEP = 23;        // Vệt gió tàn ảnh trắng bạc nối điểm biến mất -> sau lưng

    public static final Type<FenrirVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("fenrir_vfx"));

    public static final StreamCodec<FriendlyByteBuf, FenrirVfxPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.kind);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.dirX);
                buf.writeFloat(p.dirY);
                buf.writeFloat(p.dirZ);
                buf.writeFloat(p.radius);
                buf.writeVarInt(p.aux);
            },
            buf -> new FenrirVfxPayload(
                    buf.readByte(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

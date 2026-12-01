package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C siêu gọn kích hoạt hệ thống VFX Additive 24-Segment & Vòng Phép 2D kiểu Fairy Tail
 * màu đỏ thẫm viền đen cho Boss Nightmare Knight v4 (0 khói mù, 0 vòng lặp particle trên server).
 */
public record NightmareVfxPayload(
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
    /** Vệt chém mảnh đỏ thẫm viền đen: aux=0 ngang 180° (Hit1), 1 chéo lên (Hit2), 2 dọc bổ (Hit3), 3 đôi vòng xoay 360° (Hit5), 4 chữ X (Hit6). */
    public static final byte KIND_SLASH_ARC = 1;
    /** Mũi khoan ánh sáng đỏ thẫm dọc lưỡi kiếm (Hit 4: Xuyên Tâm Ác Quỷ). */
    public static final byte KIND_THRUST_DRILL = 2;
    /** Vòng sóng xung kích đỏ đen tại điểm chạm đất / đáp cánh. */
    public static final byte KIND_SLAM_SHOCKWAVE = 3;
    /** Vòng phép thuật 2D kiểu Fairy Tail xoay dọc (trước lưỡi kiếm, sau lưng đẩy lực, lòng bàn tay trái, trước khiên cánh). aux = durationTicks | (tagId << 12). */
    public static final byte KIND_VERTICAL_CIRCLE = 4;
    /** Đại ma pháp trận 2D phẳng kiểu Fairy Tail trên đất hoặc bầu trời. aux = durationTicks | (tagId << 12). */
    public static final byte KIND_FLAT_CIRCLE = 5;
    /** Xóa sạch ngay các vòng phép 2D gắn `tagId = aux` (dùng khi đại kiếm Địa Ngục Kiếm Trận chạm đất). */
    public static final byte KIND_CLEAR_TAG = 6;
    /** Lưỡi liềm kiếm khí khổng lồ di chuyển (Skill 1: 8b x 10b bay 35b; Skill 2: 3 dải kiếm khí chéo bay 30b). aux = rollCode (0 ngang, 1 trái, 2 phải, 3 chữ X). */
    public static final byte KIND_CRESCENT_PROJECTILE = 7;
    /** Thanh đại kiếm ánh sáng đỏ lao cắm thẳng từ vòng phép trời xuống mặt đất (Skill 3: Địa Ngục Kiếm Trận). aux = travelTicks. */
    public static final byte KIND_FALLING_SWORD = 8;
    /** 6 đường chém ánh sáng trồi lên từ mặt đất kèm đại ma pháp trận 15b (Skill 4: Ác Mộng Giáng Thế). */
    public static final byte KIND_METEOR_ERUPTION = 9;
    /** Bàn tay / xiềng xích năng lượng đỏ nối từ tay trái Knight tới mục tiêu (Skill 6: Xiềng Xích Ác Mộng). dir = vector tới mục tiêu. */
    public static final byte KIND_SOUL_CHAIN = 10;
    /** Vệt chém không gian ngẫu nhiên cắt ngang trong Lãnh Địa Hắc Ám (Skill 7). aux = tiltAngleDeg. */
    public static final byte KIND_DOMAIN_SLASH = 11;
    /** Đại vòng phép trời + cột tụ năng lượng đỏ đen phóng dài gấp đôi đại kiếm (Skill 8: Nhật Thực Ác Quỷ). */
    public static final byte KIND_ECLIPSE_CHARGE = 12;
    /** Nhát chém ngang Nhật Thực Ác Quỷ bán kính 22 blocks (Skill 8 Impact). */
    public static final byte KIND_ECLIPSE_CLEAVE = 13;
    /** Lóe sáng khiên cánh + sóng xung kích đỏ phản đòn (Guard 1: Khiên Cánh Ác Ma). */
    public static final byte KIND_AEGIS_REFLECT = 14;
    /** Tóe tia lửa đỏ trắng + vòng âm thanh kim loại "CLANG!" (Parry 2: Đại Kiếm Gạt Đòn). */
    public static final byte KIND_PARRY_CLANG = 15;
    /** Hình nhân bóng đỏ đen lưu ảnh tại chỗ + vệt bóng dịch chuyển (Counter 3: Bóng Ma Ác Mộng). */
    public static final byte KIND_SHADOW_AFTERIMAGE = 16;
    /** Vụ nổ thức tỉnh Phase 2 Cuồng Bạo (vòng phép đỏ rực + cột năng lượng). */
    public static final byte KIND_PHASE_BURST = 17;
    /** Giữ tương thích ngược cho NightmareBoneSpikeEntity. */
    public static final byte KIND_SPIKE_ERUPT = 18;

    public static final Type<NightmareVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("nightmare_vfx"));

    public static final StreamCodec<FriendlyByteBuf, NightmareVfxPayload> CODEC = StreamCodec.of(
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
            buf -> new NightmareVfxPayload(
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

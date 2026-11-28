package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Payload S2C sắc nét cho toàn bộ VFX của Boss Cinder Dragon:
 * - 6 Đòn Đánh Thường: chỉ vệt chém mảnh đỏ/đỏ-đen, 1 vòng hàm nhỏ, 1 đường nứt đỏ thẳng, 1 trăng khuyết (KHÔNG khói, KHÔNG vòng phép).
 * - 4 Kỹ Năng Đặc Biệt: Vòng Phép Thuật 2D kiểu Fairy Tail (ký tự cổ + ngôi sao 8 cánh xoay ngược chiều) & chùm tia/mũi lao năng lượng đặc.
 * - 3 Kiểu Đỡ Đòn & Phản Công + Phase 2 "Hỏa Long Vô Form".
 */
public record CinderDragonVfxPayload(
        byte kind,
        double x,
        double y,
        double z,
        float dirX,
        float dirY,
        float dirZ,
        float radius,
        boolean enraged
) implements CustomPacketPayload {
    // --- II. 6 Đòn Đánh Thường (VFX Tối Giản Duy Nhất — Không khói, Không vòng phép) ---
    public static final byte KIND_CRIMSON_CLAW = 1;         // 3 vệt cào mảnh đỏ tươi dọc đầu móng (r=11b)
    public static final byte KIND_TWIN_CLAW_X = 2;          // 2 vệt chém chữ X đỏ-đen giao nhau sắc lẹm (dirY=0/1)
    public static final byte KIND_PREDATOR_BITE_RING = 3;   // 1 vòng sóng xung kích đỏ nhỏ lóe tại hàm khi cắn trúng
    public static final byte KIND_CRESCENT_TAIL = 4;        // 1 dải vệt chém dài đỏ sẫm quét ngang sát cỏ 200° (r=16b)
    public static final byte KIND_STRAIGHT_TAIL_CRACK = 5;  // 1 đường nứt sáng đỏ thẳng tắp tại chóp đuôi chạm đất
    public static final byte KIND_HORN_CRESCENT_UP = 6;     // 1 vệt sáng hình trăng khuyết hất thẳng lên trời

    // --- III. 4 Kỹ Năng Đặc Biệt (Vòng Phép Thuật 2D Fairy Tail & Năng Lượng Đặc) ---
    public static final byte KIND_ROAR_CIRCLES = 7;         // 3 vòng phép 2D Fairy Tail trước mõm (4.0b, 2.8b, 1.8b)
    public static final byte KIND_ROAR_BEAM = 8;            // Chùm tia lửa rồng đặc lõi vàng viền đỏ (dài 40b, rộng 6b)
    public static final byte KIND_GRAVITY_SLAM_CIRCLE = 9;  // Đại ma pháp trận 2D phẳng (Y+0.03, mở 2->18b trong 0.4s, xoay 1.5s)
    public static final byte KIND_STARFALL_CIRCLE = 10;     // 1 trong 7 vòng phép 2D trên không (cao 12b, r=2.5b)
    public static final byte KIND_STARFALL_SPEAR = 11;      // Mũi lao năng lượng đỏ rực lao thẳng từ vòng phép xuống đất
    public static final byte KIND_STARFALL_IMPACT = 12;     // 1 vòng sóng xung kích tròn gọn gàng khi lao cắm đất
    public static final byte KIND_BLITZ_LAUNCH_CIRCLE = 13; // 1 vòng phép 2D thẳng đứng (r=6b) trước ngực làm bệ phóng
    public static final byte KIND_BLITZ_WING_RIBBON = 14;   // 2 dải lụa ánh sáng đỏ rực dọc hai đầu cánh khi lướt 32b

    // --- IV. 3 Kiểu Đỡ Đòn & Phản Công ---
    public static final byte KIND_AEGIS_SHIELD_CIRCLE = 15; // 1 vòng phép 2D Fairy Tail đỏ vàng lớn (r=5b) trước 2 cánh
    public static final byte KIND_AEGIS_REFLECT_FLASH = 16; // Chớp phản đạn / kiếm khí từ Thiết Dực Bích
    public static final byte KIND_HORN_PARRY_CIRCLE = 17;   // 1 vòng phép nhỏ Fairy Tail + tia lửa đỏ tại điểm va chạm sừng
    public static final byte KIND_GALE_REPULSE_RING = 18;   // 1 vòng sóng xung kích tròn màu đỏ nhạt (r=12b) dưới chân

    // --- V. Phase 2 "Hỏa Long Vô Form", Vệt cháy & Chết ---
    public static final byte KIND_PHASE_BURST = 19;
    public static final byte KIND_FIRE_PATCH = 20;
    public static final byte KIND_DEATH_BURST = 21;
    public static final byte KIND_SKYFALL_STRIP = 22;
    public static final byte KIND_BEAM_CHARGE = 23;
    public static final byte KIND_BEAM_STREAM = 24;
    public static final byte KIND_DIVE_TARGET = 25;
    public static final byte KIND_DIVE_IMPACT = 26;
    public static final byte KIND_SUPERNOVA_CHARGE = 27;
    public static final byte KIND_SUPERNOVA_BURST = 28;
    public static final byte KIND_EMBER_TARGET = 29;
    public static final byte KIND_EMBER_IMPACT = 30;

    public static final Type<CinderDragonVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("cinder_dragon_vfx"));

    public static final StreamCodec<FriendlyByteBuf, CinderDragonVfxPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.kind);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.dirX);
                buf.writeFloat(p.dirY);
                buf.writeFloat(p.dirZ);
                buf.writeFloat(p.radius);
                buf.writeBoolean(p.enraged);
            },
            buf -> new CinderDragonVfxPayload(
                    buf.readByte(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

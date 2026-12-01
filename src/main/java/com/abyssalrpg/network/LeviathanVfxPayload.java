package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C siêu gọn cho hệ thống VFX tối giản sắc nét kiểu Fairy Tail 2D của Boss Leviathan v3
 * (0 vòng lặp sendParticles trên Server; 100% quad/ribbon/vòng phép 2D xanh biển sâu - cam vàng trên Client!).
 */
public record LeviathanVfxPayload(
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
    // --- I. Di chuyển & Lặn ---
    public static final byte KIND_DIVE_RIPPLE = 1;
    public static final byte KIND_TORPEDO_STREAK = 2;

    // --- II. Combo Đánh Thường 5 Nhịp (Vệt chém/cắn mảnh xanh biển - cam vàng, 0 khói mù!) ---
    public static final byte KIND_LUNGE_BITE_RING = 3;      // Hit 1: Vòng sóng xung kích xanh cam nhỏ tại điểm cắn
    public static final byte KIND_HYDRO_FIN_SLASH = 4;      // Hit 2: Vệt chém mảnh cam vàng quét ngang 150°
    public static final byte KIND_BARREL_ROLL_RIBBON = 5;   // Hit 3: Dải vệt chém xoắn ốc xanh cam
    public static final byte KIND_TIDAL_TAIL_WHIP = 6;      // Hit 4: Dải vệt chém mảnh xanh biển quét 200°
    public static final byte KIND_BODY_SLAM_RING = 7;       // Hit 5: Vòng sóng xung kích phẳng trên mặt cỏ r=12b

    // --- III. 8 Kỹ Năng Đặc Biệt (Vòng phép 2D Fairy Tail xanh biển sâu viền cam vàng + VFX sắc nét) ---
    public static final byte KIND_ROAR_CIRCLES = 8;             // Skill 1: 3 vòng phép 2D xếp dọc trước mõm
    public static final byte KIND_ROAR_BEAM = 9;                // Skill 1: Luồng áp suất thủy nhiệt UV-Scrolling 38b
    public static final byte KIND_PRESSURE_DOMAIN_CIRCLE = 10;  // Skill 2: Đại ma pháp trận 2D xanh thẫm r=15b
    public static final byte KIND_PRESSURE_SPIKE = 11;          // Skill 2: Cột nước / gai san hô nhọn trồi lên
    public static final byte KIND_BARRAGE_SKY_CIRCLE = 12;      // Skill 3: 7 vòng phép 2D trên trời màu cam xanh
    public static final byte KIND_BARRAGE_SPEAR = 13;           // Skill 3: 7 mũi lao thủy nhiệt sắc lẹm lao xuống
    public static final byte KIND_BOILING_PATCH = 14;           // Skill 3: Vệt lửa / nước sôi trên mặt cỏ
    public static final byte KIND_TSUNAMI_CIRCLE = 15;          // Skill 4: 1 vòng phép 2D thẳng đứng trước mặt
    public static final byte KIND_TSUNAMI_WAVE = 16;            // Skill 4: 3 lớp sóng năng lượng vòng cung xanh biển lướt 32b
    public static final byte KIND_MAELSTROM_CIRCLE = 17;        // Skill 5: Vòng phép 2D xoay tít xanh ngọc trên mặt đất
    public static final byte KIND_SONIC_RING = 18;              // Skill 6: 3 vòng sóng âm tròn đồng tâm sắc nét 24b
    public static final byte KIND_AMBUSH_TRACK_CIRCLE = 19;     // Skill 7: Vòng phép 2D cảnh báo cam đỏ đuổi theo chân
    public static final byte KIND_AMBUSH_ERUPT = 20;            // Skill 7: Cột nước/nham thạch phun lên khi vọt -85°
    public static final byte KIND_CATACLYSM_SKY_CIRCLE = 21;    // Skill 8: Đại ma pháp trận 2D khổng lồ trên bầu trời
    public static final byte KIND_CATACLYSM_PILLAR = 22;        // Skill 8: Cột năng lượng thủy nhiệt đường kính 10b
    public static final byte KIND_CATACLYSM_SLASH = 23;         // Skill 8: 6 đường chém ánh sáng bao quanh cột

    // --- IV. 3 Thế Đỡ Đòn & Phản Công ---
    public static final byte KIND_AEGIS_SHIELD_CIRCLE = 24;     // Guard 1: Vòng phép 2D xanh cam trước sườn lưng
    public static final byte KIND_AEGIS_REFLECT_SPIKE = 25;     // Guard 1: 3 gai nước sôi phản 40% sát thương
    public static final byte KIND_PARRY_CLANG_SPARK = 26;       // Guard 2: Tia lửa cam chữ X "Klang!" khi gạt kiếm
    public static final byte KIND_RIPTIDE_PUSH_RING = 27;       // Guard 3: Vòng sóng xung kích xanh biển đẩy lùi 8b

    // --- V. Hệ Thống ---
    public static final byte KIND_PHASE_PULSE = 28;
    public static final byte KIND_PHASE_CLIMAX = 29;
    public static final byte KIND_DEATH_BURST = 30;

    public static final Type<LeviathanVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("leviathan_vfx"));

    public static final StreamCodec<FriendlyByteBuf, LeviathanVfxPayload> CODEC = StreamCodec.of(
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
            buf -> new LeviathanVfxPayload(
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

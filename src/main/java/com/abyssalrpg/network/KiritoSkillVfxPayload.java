package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói S2C siêu nhẹ đồng bộ toàn bộ VFX 3D chuẩn anime *SAO: Alicization* & trạng thái khóa thi triển cho
 * **Night Sky Sword** & **Blue Rose Sword**:
 * - `SKILL_DOUBLE_CIRCULAR`: 2 vòng lốc xoáy nhị nguyên đan xen (`#6A1B9A` ngoài, `#38D9FF` trong).
 * - `SKILL_STARBURST_STREAM`: `1..15` đan mạng lưới lồng ánh sáng (`Spatial Slash Lattice`), `16` lóe sáng & vỡ tan lồng!
 * - `SKILL_SONIC_LEAP`: vệt chém băng tinh thể `#00B4FF -> #E0FFFF` + 7 tinh thể băng 3D hình thoi xoay tròn.
 * - `SKILL_DUAL_COMBO` / `SKILL_SOLO_SLASH`: dải vệt chém mờ sắc gọn cho đòn đánh thường.
 * - `SKILL_MAGIC_CIRCLE`: vòng phép Fairy Tail & mặt băng tinh thể (`CIRCLE_*`).
 * - `SKILL_INCARNATION_WAVE`: tia kiếm khí tầm `4.5 block` của Ý Niệm (*Incarnation*).
 * - `SKILL_HITSTOP`: khóa khung hitstop (`hitIndex` = `2`, `3`, `4` ticks).
 * - `SKILL_VORPAL_STRIKE`: vòng phép đen-tím tại điểm xuất phát + mũi khoan xung kích rỗng lõi đỏ thẫm `#FF2A6D` + 2 ruy-băng xoắn ốc.
 * - `SKILL_DRAIN_STREAM`: rễ cây hắc ám lan tới địch + luồng năng lượng tím-vàng kim bay uốn cong về Night Sky Sword.
 * - `SKILL_ICE_ROSE_TARGET`: cụm hoa hồng xanh băng 3D nhiều cánh + dây leo băng mọc tại vị trí kẻ địch bị đóng băng.
 * - `SKILL_INCARNATION_SYNC`: đồng bộ hào quang viền vàng kim `#FFD54F` trên 2 lưỡi kiếm trong `hitIndex` ticks (`160t = 8s`).
 * - `SKILL_CAST_LOCK`: đồng bộ `Global Cast Lock` (`hitIndex` ticks) lên client để khóa chồng animation tuyệt đối.
 */
public record KiritoSkillVfxPayload(
        int playerId,
        byte skillType,
        byte hitIndex,
        double x,
        double y,
        double z,
        float yawDeg,
        float pitchDeg,
        byte rightStyle,
        byte leftStyle) implements CustomPacketPayload {
    public static final byte SKILL_DOUBLE_CIRCULAR = 0;
    public static final byte SKILL_STARBURST_STREAM = 1;
    public static final byte SKILL_SONIC_LEAP = 2;
    public static final byte SKILL_DUAL_COMBO = 3;
    public static final byte SKILL_SOLO_SLASH = 4;
    public static final byte SKILL_MAGIC_CIRCLE = 5;
    public static final byte SKILL_INCARNATION_WAVE = 6;
    public static final byte SKILL_HITSTOP = 7;
    public static final byte SKILL_VORPAL_STRIKE = 8;
    public static final byte SKILL_DRAIN_STREAM = 9;
    public static final byte SKILL_ICE_ROSE_TARGET = 10;
    public static final byte SKILL_INCARNATION_SYNC = 11;
    public static final byte SKILL_CAST_LOCK = 12;
    public static final byte SKILL_PARRY_FLASH = 13;
    public static final byte SKILL_THE_ECLIPSE = 14;
    public static final byte SKILL_ABSORPTION_SYNC = 15;
    public static final byte SKILL_DIAMOND_WAVES = 16;
    public static final byte SKILL_WING_FLIGHT_SYNC = 17;

    // Magic circle subtypes for SKILL_MAGIC_CIRCLE (passed in hitIndex)
    public static final byte CIRCLE_VORPAL_TIP = 0;
    public static final byte CIRCLE_NIGHT_SKY_EXPANSION = 1;
    public static final byte CIRCLE_BLUE_ROSE_BLOOM = 2;
    public static final byte CIRCLE_BLUE_ROSE_SHATTER = 3;
    public static final byte CIRCLE_STARBURST_BACK = 4;
    public static final byte CIRCLE_ICE_RESONANCE_BURST = 5;
    public static final byte CIRCLE_ECLIPSE_HALO = 6;

    public static final byte STYLE_NIGHT_SKY = 0;
    public static final byte STYLE_BLUE_ROSE = 1;
    public static final byte STYLE_GOLD_STEEL = 2;

    public static final Type<KiritoSkillVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("kirito_skill_vfx_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, KiritoSkillVfxPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.playerId);
                buf.writeByte(p.skillType);
                buf.writeByte(p.hitIndex);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.yawDeg);
                buf.writeFloat(p.pitchDeg);
                buf.writeByte(p.rightStyle);
                buf.writeByte(p.leftStyle);
            },
            buf -> new KiritoSkillVfxPayload(
                    buf.readVarInt(),
                    buf.readByte(),
                    buf.readByte(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readByte(),
                    buf.readByte()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

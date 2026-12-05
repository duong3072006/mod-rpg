package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói S2C siêu nhẹ phát đúng từng nhịp chém 3D của hệ thống Song Kiếm **Kirito Dual Blades**
 * (`Double Circular`, `Starburst Stream` 16 liên trảm, & `Sonic Leap`):
 * - `skillType`: `0 = DOUBLE_CIRCULAR`, `1 = STARBURST_STREAM`, `2 = SONIC_LEAP`.
 * - `hitIndex`: số nhịp (`1..2` cho Double Circular, `1..16` cho Starburst Stream, `1` cho Sonic Leap).
 * - `rightStyle` / `leftStyle`: `0 = Night-Sky (Tím Đêm)`, `1 = Blue Rose (Băng Lam)`, `2 = Gold/Steel`.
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

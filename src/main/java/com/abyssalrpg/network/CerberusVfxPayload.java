package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C siêu gọn kích hoạt hiệu ứng VFX Additive 24-Segment & Vòng Phép 2D Fairy Tail
 * màu cam đỏ dung nham cho Boss Cerberus v5 trên Client (0 khói mù, 0 vòng lặp sendParticles trên Server).
 */
public record CerberusVfxPayload(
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
    // --- 6-Hit Melee Combo & Phase 2 Overdrive Sword Wave ---
    public static final byte KIND_BITE_FANG_FLASH = 1;
    public static final byte KIND_CLAW_TRIPLE = 2;
    public static final byte KIND_CLAW_CROSS = 3;
    public static final byte KIND_LAVA_SHOCKWAVE = 4;
    public static final byte KIND_TAIL_WHIP_ARC = 5;
    public static final byte KIND_UPPERCUT_ARC = 6;
    public static final byte KIND_OVERDRIVE_SLASH_WAVE = 7;

    // --- 8 Signature Hellfire Skills ---
    public static final byte KIND_TRI_BREATH_CIRCLE = 8;
    public static final byte KIND_TRI_BREATH_BEAM = 9;
    public static final byte KIND_TARTARUS_CIRCLE = 10;
    public static final byte KIND_TARTARUS_PILLAR = 11;
    public static final byte KIND_METEOR_SKY_CIRCLE = 12;
    public static final byte KIND_METEOR_STREAK = 13;
    public static final byte KIND_METEOR_CLEAR_CIRCLE = 14;
    public static final byte KIND_TRINITY_CIRCLE_3LAYER = 15;
    public static final byte KIND_TRINITY_BEAM = 16;
    public static final byte KIND_MAELSTROM_VORTEX = 17;
    public static final byte KIND_HADES_CHAIN = 18;
    public static final byte KIND_CHTHONIC_SPIKE = 19;
    public static final byte KIND_OVERDRIVE_BURST = 20;

    // --- 3 Guard / Parry / Counter, Phase 2 Split & Death ---
    public static final byte KIND_PHALANX_SHIELD = 21;
    public static final byte KIND_PHALANX_REFLECT = 22;
    public static final byte KIND_PARRY_CLANG = 23;
    public static final byte KIND_DEATH_CLIMAX = 24;
    public static final byte KIND_SPLIT_SPIRAL = 25;
    public static final byte KIND_SPLIT_EXPLOSION = 26;
    public static final byte KIND_SPLIT_FIREBALL = 27;
    public static final byte KIND_SPLIT_LAND_CIRCLE = 28;

    public static final Type<CerberusVfxPayload> TYPE = new Type<>(AbyssalRpgMod.id("cerberus_vfx"));

    public static final StreamCodec<FriendlyByteBuf, CerberusVfxPayload> CODEC = StreamCodec.of(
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
            buf -> new CerberusVfxPayload(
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

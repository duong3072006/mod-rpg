package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin C2S cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - `ACTION_ATTACK = 0`: Chuỗi 5 đòn phép / `Sprint+LMB` (*Tidal Glide Barrage*) / `!onGround+LMB` (*Aerial Rain Judgment*).
 * - `ACTION_CAST_SKILL = 1`: Kích hoạt **Thập Thương Thần Phạt (`Deca-Trident Barrage`)** (`[R]`).
 * - `ACTION_SHIFT_RAIL_LANCE = 2`: `Shift + W + LMB` -> **Piercing Rail-Lance** (xuyên 50% giáp + rách giáp 3s).
 * - `ACTION_SHIFT_RING_WARD = 3`: `Shift + S + LMB` -> **Evasive Ring Ward** (lướt lùi 3.5b + quạt 3 đinh ba + Slow II).
 * - `ACTION_CAST_TIDAL_WAVE = 4`: Triệu hồi **Sóng Thần (`Tidal Wave`)**.
 */
public record SeaWeaponsActionC2SPayload(byte actionType) implements CustomPacketPayload {
    public static final byte ACTION_ATTACK = 0;
    public static final byte ACTION_CAST_SKILL = 1;
    public static final byte ACTION_SHIFT_RAIL_LANCE = 2;
    public static final byte ACTION_SHIFT_RING_WARD = 3;
    public static final byte ACTION_CAST_TIDAL_WAVE = 4;

    public static final Type<SeaWeaponsActionC2SPayload> TYPE =
            new Type<>(AbyssalRpgMod.id("sea_weapons_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SeaWeaponsActionC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeByte(p.actionType),
                    buf -> new SeaWeaponsActionC2SPayload(buf.readByte())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

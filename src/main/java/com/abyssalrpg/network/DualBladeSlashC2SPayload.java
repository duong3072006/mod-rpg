package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin C2S đồng bộ toàn bộ Input Trigger cho Song Đao Sung Jin-Woo:
 * - `ACTION_ATTACK (0)`: Tấn công thường / tự phân nhánh Delay Toss, Shift Backstab, Aerial 1–2–3 & Parry Lethal Counter.
 * - `ACTION_HOLD_VITAL_RUSH (1)`: Giữ chuột trái sau Hit 1 hoặc 2 → **Vital Strike Rush** (6 hit xuyên giáp + xuất huyết).
 * - `ACTION_CAST_MUTILATION (2)`: Phím `[R]` / Kỹ năng → **Tử Vong Liên Kích (Mutilation)**.
 * - `ACTION_PARRY_COUNTER (3)`: Bấm LMB ngay sau `Dagger Deflect Parry` / `Shadow Mirage Dodge` → **Phản Công Đoạt Mệnh**.
 */
public record DualBladeSlashC2SPayload(byte action, int targetEntityId) implements CustomPacketPayload {
    public static final byte ACTION_ATTACK = 0;
    public static final byte ACTION_HOLD_VITAL_RUSH = 1;
    public static final byte ACTION_CAST_MUTILATION = 2;
    public static final byte ACTION_PARRY_COUNTER = 3;

    public static final CustomPacketPayload.Type<DualBladeSlashC2SPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("dual_knife_slash_c2s"));

    public DualBladeSlashC2SPayload(int targetEntityId) {
        this(ACTION_ATTACK, targetEntityId);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, DualBladeSlashC2SPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BYTE, DualBladeSlashC2SPayload::action,
                    ByteBufCodecs.VAR_INT, DualBladeSlashC2SPayload::targetEntityId,
                    DualBladeSlashC2SPayload::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

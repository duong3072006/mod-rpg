package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin C2S cho các thao tác chiến đấu của **Song Đao Đoản Kích (Dual Knife)**:
 * <ul>
 *   <li>{@code ACTION_ATTACK (0)}: Đánh thường 6 hit / Không chiến {@code GUILLOTINE_DROP} / Chạy chém {@code LOW_SLIP_LUNGE}.</li>
 *   <li>{@code ACTION_CAST_SPINNING_SLASH (2)}: Phím {@code [R]} — Thi triển Tuyệt Kỹ **Spinning Slash (Levi Ackerman)**.</li>
 *   <li>{@code ACTION_PARRY_COUNTER (3)}: Bấm LMB ngay sau Perfect Parry → **Riposte 2.2x**.</li>
 *   <li>{@code ACTION_SHIFT_SPIRAL_PIERCE (4)}: {@code Shift + W + LMB} → **Twin Spiral Pierce**.</li>
 *   <li>{@code ACTION_SHIFT_RETREAT_CUT (5)}: {@code Shift + S + LMB} → **Reverse Sweeping Retreat**.</li>
 *   <li>{@code ACTION_EARLY_SPINNING_FINISHER (6)}: Bấm LMB giữa Giai đoạn 1 lướt → tung ngay Giai đoạn 2 **X-Finisher**.</li>
 * </ul>
 */
public record DualBladeSlashC2SPayload(byte action, int targetEntityId) implements CustomPacketPayload {
    public static final byte ACTION_ATTACK = 0;
    public static final byte ACTION_CAST_SPINNING_SLASH = 2;
    public static final byte ACTION_PARRY_COUNTER = 3;
    public static final byte ACTION_SHIFT_SPIRAL_PIERCE = 4;
    public static final byte ACTION_SHIFT_RETREAT_CUT = 5;
    public static final byte ACTION_EARLY_SPINNING_FINISHER = 6;

    public static final CustomPacketPayload.Type<DualBladeSlashC2SPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("dual_knife_slash_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DualBladeSlashC2SPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BYTE, DualBladeSlashC2SPayload::action,
                    ByteBufCodecs.VAR_INT, DualBladeSlashC2SPayload::targetEntityId,
                    DualBladeSlashC2SPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

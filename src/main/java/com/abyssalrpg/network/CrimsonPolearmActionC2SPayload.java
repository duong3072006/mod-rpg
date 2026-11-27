package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói C2S gửi hành động của **Crimson Moon's Semblance (`crimson_polearm`)** từ Client lên Server:
 * - {@link #ACTION_AIR_SLASH}: LMB đánh gió / Hold-to-Slash 3 nhịp.
 * - {@link #ACTION_TOGGLE_FORM}: Phím `[R]` hoặc Chuột Phải đổi mượt giữa Dạng Thương <-> Dạng Lưỡi Hái!
 */
public record CrimsonPolearmActionC2SPayload(byte actionId, int targetEntityId) implements CustomPacketPayload {
    public static final byte ACTION_AIR_SLASH = 0;
    public static final byte ACTION_TOGGLE_FORM = 1;

    public static final Type<CrimsonPolearmActionC2SPayload> TYPE =
            new Type<>(AbyssalRpgMod.id("crimson_polearm_action_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CrimsonPolearmActionC2SPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.actionId);
                buf.writeVarInt(p.targetEntityId);
            },
            buf -> new CrimsonPolearmActionC2SPayload(buf.readByte(), buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

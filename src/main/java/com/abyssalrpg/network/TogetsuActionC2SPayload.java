package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin C2S cho **Togetsu (Sunraku Style)**:
 * - `ACTION_ATTACK (0)`: Đánh thường (Song Kiếm: 5-hit High-Speed Dual Combo; Hợp Thể: 4-hit Twin Moon Combo).
 * - `ACTION_TOGGLE_FUSE (1)`: Phím `[R]` hoặc `[Shift + Chuột Phải]` để Hợp Thể hoặc Tách Kiếm tự do.
 * - `ACTION_CAST_VORTEX (2)`: Phím `[Chuột Phải]` (ở Dạng Hợp Thể) hoặc phím Kỹ Năng — thi triển **Nguyệt Luân Xoáy Bão (`Crescent Vortex`)**.
 * - `ACTION_GUARD_STRAFE (3)`: Đồng bộ hướng phím di chuyển ngang (`A = -1`, `0`, `D = +1`) khi giữ Đỡ Song Kiếm cho Reverse Tonfa Guard & Gale Deflect Step.
 * - `ACTION_HOLD_HEAVY (4)`: Giữ Chuột Trái sau Hit 1/2 — kích hoạt **Thousand Cuts Flurry** (Song Kiếm) hoặc **Crescent Buzzsaw** (Hợp Thể).
 */
public record TogetsuActionC2SPayload(byte action, int targetEntityId) implements CustomPacketPayload {
    public static final byte ACTION_ATTACK = 0;
    public static final byte ACTION_TOGGLE_FUSE = 1;
    public static final byte ACTION_CAST_VORTEX = 2;
    public static final byte ACTION_GUARD_STRAFE = 3;
    public static final byte ACTION_HOLD_HEAVY = 4;

    public static final CustomPacketPayload.Type<TogetsuActionC2SPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("togetsu_action_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TogetsuActionC2SPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BYTE, TogetsuActionC2SPayload::action,
                    ByteBufCodecs.VAR_INT, TogetsuActionC2SPayload::targetEntityId,
                    TogetsuActionC2SPayload::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

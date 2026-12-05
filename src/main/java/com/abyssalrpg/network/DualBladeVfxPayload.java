package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C đồng bộ hiệu ứng chém 2D mượt Đỏ (`#FF1A3C`) – Xanh Băng (`#38D9FF`)
 * và Vòng Phép Fairy Tail của Tuyệt Kỹ **Spinning Slash** (không dùng vanilla particle).
 */
public record DualBladeVfxPayload(
        byte kind,
        int playerId,
        double x,
        double y,
        double z,
        double dirX,
        double dirY,
        double dirZ,
        byte comboStep,
        byte powerTier
) implements CustomPacketPayload {
    /** Tia chém va chạm mảnh Đỏ-Xanh tại điểm trúng mục tiêu. */
    public static final byte KIND_SLASH_SPARKS = 0;
    /** GĐ 1 Spinning Slash: Vòng Phép Fairy Tail phẳng dưới chân (tồn tại 0.4s) + xoáy dao Đỏ-Xanh. */
    public static final byte KIND_SPINNING_START_CIRCLE = 1;
    /** GĐ 2 Spinning Slash: Vòng Phép Fairy Tail dựng dọc + Vệt chém chữ X khổng lồ Đỏ-Xanh. */
    public static final byte KIND_SPINNING_FINISHER_CIRCLE_X = 2;
    /** Perfect Parry: Vòng chấn kim loại + tia phản đòn sắc nét. */
    public static final byte KIND_PARRY_CLASH = 3;
    /** Riposte Lethal Counter 2.2x: Vệt chữ X xuyên giáp mạnh mẽ. */
    public static final byte KIND_RIPOSTE_CRIT = 4;
    /** Shift + W Twin Spiral Pierce: Xoắn ốc kép xuyên phá 5 block. */
    public static final byte KIND_SPIRAL_PIERCE_RING = 5;
    /** Đồng bộ trạng thái Deflect Stance (`comboStep = 1` đang đỡ, `0` thả đỡ). */
    public static final byte KIND_GUARD_STATE = 6;
    /** Khung hình khựng Hitstop cục bộ (`powerTier` ticks). */
    public static final byte KIND_HITSTOP = 7;

    public static final CustomPacketPayload.Type<DualBladeVfxPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("dual_knife_vfx_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DualBladeVfxPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public DualBladeVfxPayload decode(RegistryFriendlyByteBuf buf) {
                    return new DualBladeVfxPayload(
                            buf.readByte(),
                            ByteBufCodecs.VAR_INT.decode(buf),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readByte(),
                            buf.readByte()
                    );
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, DualBladeVfxPayload p) {
                    buf.writeByte(p.kind);
                    ByteBufCodecs.VAR_INT.encode(buf, p.playerId);
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                    buf.writeDouble(p.dirX);
                    buf.writeDouble(p.dirY);
                    buf.writeDouble(p.dirZ);
                    buf.writeByte(p.comboStep);
                    buf.writeByte(p.powerTier);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.abyssalrpg.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> Client per-player Cultivation Sword state sync (drives smooth 60+ FPS riding poses,
 * hand-hiding, Sword Seal animations, bank roll, and Ultimate phase sync across all players).
 */
public record FrostSwordStateS2CPayload(
        int playerId,
        int flags,
        int mountTicks,
        int boostTicks,
        int comboStep,
        int comboAnimTicks,
        int ultPhase,
        int ultPhaseTicks,
        int ultCooldownTicks,
        float bankRollDeg,
        float flightPitchDeg
) implements CustomPacketPayload {

    public static final int FLAG_FLYING = 1 << 0;
    public static final int FLAG_BOOSTING = 1 << 1;
    public static final int FLAG_GUARD_ACTIVE = 1 << 2;
    public static final int FLAG_SWORD_HIDDEN_IN_HAND = 1 << 3;
    public static final int FLAG_ULT_CASTING = 1 << 4;
    public static final int FLAG_DISMOUNTING = 1 << 5;

    public static final CustomPacketPayload.Type<FrostSwordStateS2CPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("frost_sword_state_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FrostSwordStateS2CPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.playerId);
                buf.writeVarInt(p.flags);
                buf.writeVarInt(p.mountTicks);
                buf.writeVarInt(p.boostTicks);
                buf.writeByte(p.comboStep);
                buf.writeVarInt(p.comboAnimTicks);
                buf.writeByte(p.ultPhase);
                buf.writeVarInt(p.ultPhaseTicks);
                buf.writeVarInt(p.ultCooldownTicks);
                buf.writeFloat(p.bankRollDeg);
                buf.writeFloat(p.flightPitchDeg);
            },
            buf -> new FrostSwordStateS2CPayload(
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readByte(),
                    buf.readVarInt(),
                    buf.readByte(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readFloat(),
                    buf.readFloat()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

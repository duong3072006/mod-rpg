package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.TogetsuMoveType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C đồng bộ animation toàn thân & hiệu ứng VFX 3D cho **Togetsu (Sunraku Dual Blades & Twin Moon)**.
 */
public record TogetsuSyncPayload(
        int playerId,
        byte moveId,
        float durationTicks,
        boolean fused,
        byte vfxKind,
        double x,
        double y,
        double z,
        float yawDeg,
        float pitchDeg,
        float powerScale
) implements CustomPacketPayload {
    public static final byte VFX_NONE = 0;
    public static final byte VFX_FUSE_BURST = 3;
    public static final byte VFX_UNFUSE_BURST = 4;
    public static final byte VFX_X_SCISSOR_FINISHER = 5;
    public static final byte VFX_PROPELLER_GRIND = 6;
    public static final byte VFX_CRESCENT_SLAM_RING = 7;
    public static final byte VFX_VORTEX_DEFLECT_SPARK = 8;
    public static final byte VFX_VORTEX_DASH_DRILL = 9;
    public static final byte VFX_VORTEX_CROSS_WAVES = 10;
    public static final byte VFX_GUARD_CROSS_HIT = 12;
    public static final byte VFX_GUARD_TONFA_HIT = 13;
    public static final byte VFX_GUARD_PARRY_SPARK = 14;
    public static final byte VFX_GUARD_GALE_STEP = 15;
    public static final byte VFX_GUARD_AERIAL_HIT = 16;
    public static final byte VFX_FLURRY_CONES = 17;
    public static final byte VFX_WALTZ_SLIDE = 18;
    public static final byte VFX_BACKSTAB_STEP = 19;
    public static final byte VFX_DUAL_AIR_SLAM = 20;
    public static final byte VFX_BUZZSAW_DEFLECT = 21;
    public static final byte VFX_BOOMERANG_FLIGHT = 22;
    public static final byte VFX_FUSED_AIR_SLAM = 23;

    public static final CustomPacketPayload.Type<TogetsuSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("togetsu_sync_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TogetsuSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public TogetsuSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    return new TogetsuSyncPayload(
                            ByteBufCodecs.VAR_INT.decode(buf),
                            buf.readByte(),
                            buf.readFloat(),
                            buf.readBoolean(),
                            buf.readByte(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readFloat(),
                            buf.readFloat(),
                            buf.readFloat()
                    );
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, TogetsuSyncPayload p) {
                    ByteBufCodecs.VAR_INT.encode(buf, p.playerId);
                    buf.writeByte(p.moveId);
                    buf.writeFloat(p.durationTicks);
                    buf.writeBoolean(p.fused);
                    buf.writeByte(p.vfxKind);
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                    buf.writeFloat(p.yawDeg);
                    buf.writeFloat(p.pitchDeg);
                    buf.writeFloat(p.powerScale);
                }
            };

    public TogetsuMoveType moveType() {
        return TogetsuMoveType.byId(this.moveId);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

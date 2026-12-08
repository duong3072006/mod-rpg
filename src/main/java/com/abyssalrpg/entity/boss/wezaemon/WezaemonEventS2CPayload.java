package com.abyssalrpg.entity.boss.wezaemon;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Compact Client-Server synchronization payload for **Wezaemon the Tombguard (`abyssalrpg:wezaemon`)**:
 * Drives 3D slash arcs, Burst Dash afterimages, Iaido hilt star-glint, shockwaves, cyan lightning,
 * Kirin explosion/fusion beams, Tensei calligraphy HUD (`天晴`), 3-tick Impact Frame, Delayed Noto cut,
 * blade shatter shards, and Clear Sky cherry blossom finale — ZERO per-particle spam!
 */
public record WezaemonEventS2CPayload(
        int kind,
        int entityId,
        double x,
        double y,
        double z,
        float p1,
        float p2,
        float p3,
        float p4,
        int extra
) implements CustomPacketPayload {

    public static final int EVT_SLASH_ARC       = 1;  // p1=yaw, p2=pitch, p3=roll, p4=radius, extra=colorStyle(0=cyan-white, 1=crimson-cyan, 2=black-cyan)
    public static final int EVT_AFTERIMAGE      = 2;  // p1=bodyYaw, p2=actionId, p3=alphaScale
    public static final int EVT_IAIDO_GLINT     = 3;  // p1=radius (4-point star glint at hilt!)
    public static final int EVT_SHOCKWAVE       = 4;  // extra: 0=white air-tear, 1=air-dome, 2=magma fissures, 3=gold-parry cross+sparks, 4=brake dust+4 sparks, 5=chiburi flick droplets, 6=3D noto crimson-white cross
    public static final int EVT_TENSEI_HUD      = 5;  // extra: 1=dark sky, 2=Kanji, 3=Impact Frame, 4=Perfect Parry Flash, 5=Delayed Noto Cut (p1=remTicks), 6=Clear Sky Finale, 7=Noto Tick-95 Cross Detonate!
    public static final int EVT_LIGHTNING_BOLT  = 6;  // p1=height, p2=radius, p3=durationTicks
    public static final int EVT_KIRIN_EVENT     = 7;  // extra: 0=electric death burst, 1=fusion beam to (p1,p2,p3)
    public static final int EVT_BLADE_SHATTER   = 8;  // p1=yaw, upper half of Tachi shatters into light shards!
    public static final int EVT_PALM_REPEL      = 9;  // p1=yaw, white kinetic ring pulse from open right palm!

    public static final Type<WezaemonEventS2CPayload> TYPE =
            new Type<>(AbyssalRpgMod.id("wezaemon_event"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WezaemonEventS2CPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public WezaemonEventS2CPayload decode(RegistryFriendlyByteBuf buf) {
                    return new WezaemonEventS2CPayload(
                            buf.readVarInt(),
                            buf.readVarInt(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readFloat(),
                            buf.readFloat(),
                            buf.readFloat(),
                            buf.readFloat(),
                            buf.readVarInt()
                    );
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, WezaemonEventS2CPayload p) {
                    buf.writeVarInt(p.kind);
                    buf.writeVarInt(p.entityId);
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                    buf.writeFloat(p.p1);
                    buf.writeFloat(p.p2);
                    buf.writeFloat(p.p3);
                    buf.writeFloat(p.p4);
                    buf.writeVarInt(p.extra);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

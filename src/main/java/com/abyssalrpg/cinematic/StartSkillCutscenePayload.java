package com.abyssalrpg.cinematic;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Reusable S2C payload instructing ONLY the casting player's client to launch a cinematic skill cutscene.
 * Carries `skillId`, `durationTicks`, caster body yaw, and target focal coordinates so any future ultimate
 * can trigger bespoke multi-shot camera choreography without rewriting networking.
 */
public record StartSkillCutscenePayload(
        String skillId,
        int durationTicks,
        float anchorYawDeg,
        double targetX,
        double targetY,
        double targetZ
) implements CustomPacketPayload {
    public static final Type<StartSkillCutscenePayload> TYPE =
            new Type<>(AbyssalRpgMod.id("start_skill_cutscene"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StartSkillCutscenePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, StartSkillCutscenePayload::skillId,
                    ByteBufCodecs.VAR_INT, StartSkillCutscenePayload::durationTicks,
                    ByteBufCodecs.FLOAT, StartSkillCutscenePayload::anchorYawDeg,
                    ByteBufCodecs.DOUBLE, StartSkillCutscenePayload::targetX,
                    ByteBufCodecs.DOUBLE, StartSkillCutscenePayload::targetY,
                    ByteBufCodecs.DOUBLE, StartSkillCutscenePayload::targetZ,
                    StartSkillCutscenePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.CinderDragonBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.3 GeoModel tối giản cho Cinder Dragon:
 * - Giữ duy nhất model 57 xương `cinder_dragon.geo.json`, texture `cinder_dragon.png` và 23 animation mới.
 * - Theo dõi ma trận thực của `mouth_flame` cho luồng Hơi Thở Huyết Hỏa & 3 vòng phép Tiếng Gầm.
 * - Nghiêng thân (Roll) & uốn đuôi mượt khi rẽ hướng lúc bay (`dragon_fly`).
 */
public class CinderDragonGeoModel extends GeoModel<CinderDragonBossEntity> {
    private static final ResourceLocation MODEL = AbyssalRpgMod.id("geo/entity/cinder_dragon.geo.json");
    private static final ResourceLocation ANIMATION = AbyssalRpgMod.id("animations/entity/cinder_dragon.animation.json");
    private static final ResourceLocation TEX_NORMAL = AbyssalRpgMod.id("textures/entity/cinder_dragon.png");
    private static final ResourceLocation TEX_ENRAGED = AbyssalRpgMod.id("textures/entity/cinder_dragon_enraged.png");

    @Override
    public ResourceLocation getModelResource(CinderDragonBossEntity animatable, GeoRenderer<CinderDragonBossEntity> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(CinderDragonBossEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(CinderDragonBossEntity animatable, GeoRenderer<CinderDragonBossEntity> renderer) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(CinderDragonBossEntity animatable) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    private static final String[] TAIL_BONES = {
            "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6", "tail_7", "tail_8", "tail_9"
    };

    @Override
    public ResourceLocation getAnimationResource(CinderDragonBossEntity animatable) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(CinderDragonBossEntity animatable, long instanceId,
                                    AnimationState<CinderDragonBossEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        float dtSec = animatable.consumeClientAnimDtSec(animationState.getPartialTick());

        GeoBone mouthFlame = getAnimationProcessor().getBone(CinderDragonBossEntity.MOUTH_FLAME_BONE);
        if (mouthFlame != null) {
            mouthFlame.setTrackingMatrices(true);
        }

        boolean canBank = animatable.isFlying()
                && animatable.getSkillState() == CinderDragonBossEntity.SkillState.IDLE
                && !animatable.isDeadOrDying();
        float yawDelta = Mth.wrapDegrees(animatable.yBodyRot - animatable.yBodyRotO);
        float targetBankDeg = canBank ? Mth.clamp(yawDelta * 4.5f, -24.0f, 24.0f) : 0.0f;
        float bankDeg = animatable.stepClientFlightBank(targetBankDeg, dtSec);
        if (Math.abs(bankDeg) > 0.25f) {
            GeoBone bodyRoot = getAnimationProcessor().getBone("body_root");
            if (bodyRoot != null) {
                bodyRoot.setRotZ(bodyRoot.getRotZ() + bankDeg * Mth.DEG_TO_RAD);
            }
            float rudderStepRad = (bankDeg * 0.20f) * Mth.DEG_TO_RAD;
            for (int i = 0; i < TAIL_BONES.length; i++) {
                GeoBone tb = getAnimationProcessor().getBone(TAIL_BONES[i]);
                if (tb != null) {
                    tb.setRotY(tb.getRotY() + rudderStepRad * (0.45f + (i + 1) * 0.08f));
                }
            }
        }

        GeoBone n1 = getAnimationProcessor().getBone(CinderDragonBossEntity.NECK_1_BONE);
        GeoBone n2 = getAnimationProcessor().getBone(CinderDragonBossEntity.NECK_2_BONE);
        GeoBone n3 = getAnimationProcessor().getBone(CinderDragonBossEntity.NECK_3_BONE);
        GeoBone n4 = getAnimationProcessor().getBone(CinderDragonBossEntity.NECK_4_BONE);
        GeoBone head = getAnimationProcessor().getBone(CinderDragonBossEntity.HEAD_BONE);
        if (head == null) {
            return;
        }

        boolean locked = animatable.isCastingSkill();
        EntityModelData modelData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
        float targetYaw = (!locked && modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.netHeadYaw()), -28.0f, 28.0f) : 0.0f;
        // Kẹp cứng góc cúi xuống <= +6° ngay cả khi đi bộ/đứng yên để cổ dài 10 block không bao giờ chạm cỏ!
        float targetPitch = (!locked && modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.headPitch()), -22.0f, 6.0f) : 0.0f;
        animatable.stepClientHeadTracking(targetYaw, targetPitch, locked, dtSec);

        float w = SmoothAnimMath.smoothstep(animatable.getClientHeadTrackWeight());
        if (w <= 0.002f) {
            return;
        }
        float yawRad = animatable.getClientHeadYawDeg() * w * Mth.DEG_TO_RAD;
        float pitchRad = animatable.getClientHeadPitchDeg() * w * Mth.DEG_TO_RAD;

        if (n1 != null) n1.setRotY(n1.getRotY() + yawRad * 0.16f);
        if (n2 != null) n2.setRotY(n2.getRotY() + yawRad * 0.18f);
        if (n3 != null) {
            n3.setRotY(n3.getRotY() + yawRad * 0.20f);
            n3.setRotX(n3.getRotX() + pitchRad * 0.20f);
        }
        if (n4 != null) {
            n4.setRotY(n4.getRotY() + yawRad * 0.20f);
            n4.setRotX(n4.getRotX() + pitchRad * 0.30f);
        }
        head.setRotY(head.getRotY() + yawRad * 0.26f);
        head.setRotX(head.getRotX() + pitchRad * 0.50f);
    }
}

package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.config.CerberusConfig;
import com.abyssalrpg.entity.mythic.CerberusBossEntity;
import com.abyssalrpg.entity.mythic.cerberus.CerberusForm;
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
 * GeckoLib 4.8.3 GeoModel cho Boss Cerberus v7:
 * - Pha 1 (`TRIPLE`): `cerberus.geo.json` (3 đầu; bật `cerberus_enraged.png` khi Cuồng Nộ Tam Thủ `< 40% HP`).
 * - Pha 2 (`ALPHA_HEAD` / `FIRE_HEAD` / `SHADOW_HEAD`):
 *     + Nạp `cerberus_single.geo.json` (hoặc ẩn `neck_1/head_1/jaw_1` & `neck_3/head_3/jaw_3`) kèm texture từng vai trò
 *       (`cerberus_alpha.png`, `cerberus_fire.png`, `cerberus_shadow.png`).
 * - KHÓA CỨNG `netHeadPitch` trong `[0°, +18°]` để cả 3 đầu KHÔNG BAO GIỜ cắm mũi xuống mặt cỏ!
 */
public class CerberusGeoModel extends GeoModel<CerberusBossEntity> {
    private static final ResourceLocation MODEL_TRIPLE = AbyssalRpgMod.id("geo/entity/cerberus.geo.json");
    private static final ResourceLocation MODEL_SINGLE = AbyssalRpgMod.id("geo/entity/cerberus_single.geo.json");
    private static final ResourceLocation ANIMATION = AbyssalRpgMod.id("animations/entity/cerberus.animation.json");

    private static final ResourceLocation TEX_NORMAL = AbyssalRpgMod.id("textures/entity/cerberus.png");
    private static final ResourceLocation TEX_ENRAGED = AbyssalRpgMod.id("textures/entity/cerberus_enraged.png");
    private static final ResourceLocation TEX_ALPHA = AbyssalRpgMod.id("textures/entity/cerberus_alpha.png");
    private static final ResourceLocation TEX_FIRE = AbyssalRpgMod.id("textures/entity/cerberus_fire.png");
    private static final ResourceLocation TEX_SHADOW = AbyssalRpgMod.id("textures/entity/cerberus_shadow.png");

    @Override
    public ResourceLocation getModelResource(CerberusBossEntity animatable, GeoRenderer<CerberusBossEntity> renderer) {
        if (animatable.getCerberusForm().isSplitSingle() && CerberusConfig.get().useSeparateSingleGeo) {
            return MODEL_SINGLE;
        }
        return MODEL_TRIPLE;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(CerberusBossEntity animatable) {
        return getModelResource(animatable, null);
    }

    @Override
    public ResourceLocation getTextureResource(CerberusBossEntity animatable, GeoRenderer<CerberusBossEntity> renderer) {
        CerberusForm form = animatable.getCerberusForm();
        return switch (form) {
            case ALPHA_HEAD -> TEX_ALPHA;
            case FIRE_HEAD -> TEX_FIRE;
            case SHADOW_HEAD -> TEX_SHADOW;
            case TRIPLE -> (animatable.isOverdriveActive() || animatable.isTransitioningPhase()) ? TEX_ENRAGED : TEX_NORMAL;
        };
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(CerberusBossEntity animatable) {
        return getTextureResource(animatable, null);
    }

    @Override
    public ResourceLocation getAnimationResource(CerberusBossEntity animatable) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(CerberusBossEntity animatable, long instanceId,
                                    AnimationState<CerberusBossEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        CerberusForm form = animatable.getCerberusForm();
        boolean singleMode = form.isSplitSingle();
        boolean resetNow = animatable.consumePendingClientHeadReset();
        float dtSec = animatable.consumeClientAnimDtSec(animationState.getPartialTick());

        EntityModelData modelData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
        float safeNetYawDeg = (modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.netHeadYaw()), -35.0f, 35.0f) : 0.0f;
        // KHÓA CỨNG góc nhìn đầu: chỉ ngang (0°) hoặc ngẩng nhẹ (+18°), TUYỆT ĐỐI KHÔNG cho cắm mũi xuống cỏ!
        float safePitchDeg = (modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.headPitch()), 0.0f, 18.0f) : 0.0f;

        for (int i = 0; i < CerberusBossEntity.HEAD_COUNT; i++) {
            boolean visible = !singleMode || (i == CerberusBossEntity.SINGLE_ACTIVE_HEAD_INDEX);
            GeoBone neck = getAnimationProcessor().getBone(CerberusBossEntity.NECK_BONES[i]);
            GeoBone upperNeck = getAnimationProcessor().getBone(CerberusBossEntity.UPPER_NECK_BONES[i]);
            GeoBone head = getAnimationProcessor().getBone(CerberusBossEntity.HEAD_BONES[i]);
            GeoBone jaw = getAnimationProcessor().getBone(CerberusBossEntity.JAW_BONES[i]);

            if (neck != null) {
                neck.setHidden(!visible);
                neck.setChildrenHidden(!visible);
            }
            if (upperNeck != null) {
                upperNeck.setHidden(!visible);
                if (resetNow) {
                    upperNeck.setRotX(0.0f);
                    upperNeck.setRotY(0.0f);
                    upperNeck.setRotZ(0.0f);
                }
            }
            if (head != null) {
                head.setHidden(!visible);
                head.setTrackingMatrices(visible);
                if (resetNow) {
                    head.setRotX(0.0f);
                    head.setRotY(0.0f);
                    head.setRotZ(0.0f);
                }
            }
            if (jaw != null) {
                jaw.setHidden(!visible);
                if (resetNow) jaw.setRotX(0.0f);
            }

            if (!visible) {
                animatable.resetClientHeadTracking(i);
                continue;
            }

            boolean isCenter = (i == CerberusBossEntity.SINGLE_ACTIVE_HEAD_INDEX);
            float maxYawDeg = isCenter ? 34.0f : 16.0f;
            float maxPitchDeg = isCenter ? 18.0f : 14.0f;
            boolean locked = animatable.isHeadLockedByAnimation(i);

            float desiredYawDeg = locked ? 0.0f : Mth.clamp(safeNetYawDeg * (isCenter ? 1.0f : 0.45f), -maxYawDeg, maxYawDeg);
            float desiredPitchDeg = locked ? 0.0f : Mth.clamp(safePitchDeg * (isCenter ? 0.85f : 0.60f), 0.0f, maxPitchDeg);

            animatable.stepClientHeadTracking(i, desiredYawDeg, desiredPitchDeg, maxYawDeg, maxPitchDeg, locked, dtSec);
            float w = SmoothAnimMath.smoothstep(animatable.getClientHeadTrackWeight(i));
            if (w <= 0.002f) {
                continue;
            }
            float smYawDeg = animatable.getClientTrackedHeadYawDeg(i) * w;
            float smPitchDeg = animatable.getClientTrackedHeadPitchDeg(i) * w;

            if (upperNeck != null) {
                upperNeck.setRotY(upperNeck.getRotY() + smYawDeg * 0.35f * Mth.DEG_TO_RAD);
                upperNeck.setRotX(upperNeck.getRotX() + smPitchDeg * 0.35f * Mth.DEG_TO_RAD);
            }
            if (head != null) {
                head.setRotY(head.getRotY() + smYawDeg * 0.65f * Mth.DEG_TO_RAD);
                head.setRotX(head.getRotX() + smPitchDeg * 0.65f * Mth.DEG_TO_RAD);
            }
        }
    }
}

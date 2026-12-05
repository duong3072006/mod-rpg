package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.LeviathanBossEntity;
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
 * GeckoLib GeoModel cho Boss Leviathan v3:
 * - Khóa hoàn toàn `netHeadPitch` không cho đầu chúi xuống cỏ (`Head Pitch: 0°` ở dáng chiến đấu & chỉ cho phép ngẩng lên nhẹ).
 * - Tắt hoàn toàn head-tracking khi đang chạy skill / chuyển phase / ngủ / độn thổ / chết để keyframe animation điều khiển 100%!
 * - Kẹp cứng `netHeadYaw` trong [-42°, +42°] chống tuyệt đối xoay đầu nhiều vòng.
 */
public class LeviathanGeoModel extends GeoModel<LeviathanBossEntity> {
    private static final ResourceLocation MODEL =
            AbyssalRpgMod.id("geo/entity/leviathan.geo.json");
    private static final ResourceLocation ANIMATION =
            AbyssalRpgMod.id("animations/entity/leviathan.animation.json");
    private static final ResourceLocation TEX_NORMAL =
            AbyssalRpgMod.id("textures/entity/leviathan.png");
    private static final ResourceLocation TEX_ENRAGED =
            AbyssalRpgMod.id("textures/entity/leviathan_enraged.png");

    @Override
    public ResourceLocation getModelResource(LeviathanBossEntity animatable, GeoRenderer<LeviathanBossEntity> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(LeviathanBossEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(LeviathanBossEntity animatable, GeoRenderer<LeviathanBossEntity> renderer) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(LeviathanBossEntity animatable) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    private static final String[] TAIL_BONES = {
            "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6", "tail_7", "tail_8"
    };

    @Override
    public ResourceLocation getAnimationResource(LeviathanBossEntity animatable) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(LeviathanBossEntity animatable, long instanceId,
                                    AnimationState<LeviathanBossEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        float dtSec = animatable.consumeClientAnimDtSec(animationState.getPartialTick());

        GeoBone neck = getAnimationProcessor().getBone("neck");
        GeoBone head = getAnimationProcessor().getBone("head");
        GeoBone tailTip = getAnimationProcessor().getBone("tail_8");
        if (head != null) head.setTrackingMatrices(true);
        if (tailTip != null) tailTip.setTrackingMatrices(true);

        boolean locked = animatable.isHeadLockedByAnimation();
        EntityModelData modelData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);

        // Kẹp cứng Yaw ±42° & KHÓA netHeadPitch không bao giờ cho chúi đầu xuống mặt cỏ (chỉ ngang 0° hoặc ngẩng nhẹ lên trời)!
        float safeNetYaw = (!locked && modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.netHeadYaw()), -42.0f, 42.0f) : 0.0f;
        float safePitch = (!locked && modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.headPitch()), 0.0f, 18.0f) : 0.0f;
        animatable.stepClientHeadTracking(safeNetYaw, safePitch, locked, dtSec);

        float w = SmoothAnimMath.smoothstep(animatable.getClientHeadTrackWeight());
        if (w <= 0.002f) {
            return;
        }

        float headYawRad = animatable.getClientTrackedYawDeg() * w * Mth.DEG_TO_RAD;
        float headPitchRad = animatable.getClientTrackedPitchDeg() * w * Mth.DEG_TO_RAD;

        if (neck != null) {
            neck.setRotY(neck.getRotY() + headYawRad * 0.32f);
            neck.setRotX(neck.getRotX() + headPitchRad * 0.25f);
        }
        if (head != null) {
            head.setRotY(head.getRotY() + headYawRad * 0.52f);
            head.setRotX(head.getRotX() + headPitchRad * 0.35f);
        }

        // Đuôi bám trễ mềm theo góc cua (0 cấp phát String!)
        float tailLagYaw = Mth.clamp(-headYawRad * 0.12f, -0.24f, 0.24f);
        for (int i = 0; i < TAIL_BONES.length; i++) {
            GeoBone tail = getAnimationProcessor().getBone(TAIL_BONES[i]);
            if (tail != null) {
                tail.setRotY(tail.getRotY() + tailLagYaw * (0.30f + (i + 1) * 0.05f));
            }
        }
    }
}

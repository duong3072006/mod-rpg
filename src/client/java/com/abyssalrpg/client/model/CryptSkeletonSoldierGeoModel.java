package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mob.CryptSkeletonSoldierEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.3 GeoModel for Lính Xương Cổ Mộ ({@code abyssalrpg:crypt_skeleton_soldier}).
 */
public class CryptSkeletonSoldierGeoModel extends GeoModel<CryptSkeletonSoldierEntity> {
    private static final ResourceLocation MODEL_LOCATION =
            AbyssalRpgMod.id("geo/entity/crypt_skeleton_soldier.geo.json");
    private static final ResourceLocation TEXTURE_LOCATION =
            AbyssalRpgMod.id("textures/entity/crypt_skeleton_soldier.png");
    private static final ResourceLocation ANIMATION_LOCATION =
            AbyssalRpgMod.id("animations/entity/crypt_skeleton_soldier.animation.json");

    @Override
    public ResourceLocation getModelResource(CryptSkeletonSoldierEntity animatable, GeoRenderer<CryptSkeletonSoldierEntity> renderer) {
        return MODEL_LOCATION;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(CryptSkeletonSoldierEntity animatable) {
        return MODEL_LOCATION;
    }

    @Override
    public ResourceLocation getTextureResource(CryptSkeletonSoldierEntity animatable, GeoRenderer<CryptSkeletonSoldierEntity> renderer) {
        return TEXTURE_LOCATION;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(CryptSkeletonSoldierEntity animatable) {
        return TEXTURE_LOCATION;
    }

    @Override
    public ResourceLocation getAnimationResource(CryptSkeletonSoldierEntity animatable) {
        return ANIMATION_LOCATION;
    }

    @Override
    public void setCustomAnimations(
            CryptSkeletonSoldierEntity animatable,
            long instanceId,
            AnimationState<CryptSkeletonSoldierEntity> animationState
    ) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        if (animatable.isDeadOrDying()) {
            return;
        }
        EntityModelData modelData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
        if (modelData == null) {
            return;
        }
        GeoBone head = this.getAnimationProcessor().getBone("head");
        if (head == null) {
            return;
        }
        float clampedYaw = Mth.clamp(Mth.wrapDegrees(modelData.netHeadYaw()), -45.0f, 45.0f);
        float clampedPitch = Mth.clamp(Mth.wrapDegrees(modelData.headPitch()), -28.0f, 28.0f);
        head.setRotY(head.getInitialSnapshot().getRotY() + clampedYaw * Mth.DEG_TO_RAD);
        head.setRotX(head.getInitialSnapshot().getRotX() + clampedPitch * Mth.DEG_TO_RAD);
    }
}

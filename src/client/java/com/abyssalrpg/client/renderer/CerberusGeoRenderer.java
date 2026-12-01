package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.CerberusGeoModel;
import com.abyssalrpg.config.CerberusConfig;
import com.abyssalrpg.entity.mythic.CerberusBossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer cho Boss Cerberus v7:
 * - Ẩn hoàn toàn model trong giai đoạn hóa 3 quả cầu lửa bay tam giác (`getSplitStage() == 2`).
 * - Phóng đại động theo `getEffectiveScale()` (1.0x dạng 3 đầu TRIPLE / 0.75x 3 cá thể 1 đầu Phase 2).
 * - Lớp phát sáng `LavaEmissiveLayer` tự chọn đúng `*_glowmask.png` theo từng Form (TRIPLE / ENRAGED / ALPHA / FIRE / SHADOW).
 * - 0 hạt khói vanilla mù mịt.
 */
public final class CerberusGeoRenderer extends GeoEntityRenderer<CerberusBossEntity> {
    public CerberusGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CerberusGeoModel());
        this.shadowRadius = 2.15f * CerberusBossEntity.SCALE * CerberusConfig.get().visualScaleMultiplier;
        this.addRenderLayer(new LavaEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(CerberusBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(CerberusBossEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (entity.getSplitStage() == 2) {
            return false; // Ẩn model trong lúc hóa 3 quả cầu lửa bay tam giác!
        }
        if (super.shouldRender(entity, camera, camX, camY, camZ)) {
            return true;
        }
        return camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    protected float getDeathMaxRotation(CerberusBossEntity animatable) {
        return 0.0f;
    }

    @Override
    public void render(CerberusBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (entity.getSplitStage() == 2) {
            return;
        }

        float effScale = entity.getEffectiveScale();
        float totalRenderScale = CerberusBossEntity.BASE_RENDER_SCALE * effScale;
        this.shadowRadius = 2.15f * entity.getGameplayScale();

        poseStack.pushPose();
        if (entity.isSpawningIn()) {
            float p = entity.getSpawnProgress(partialTick);
            float emergeT = Mth.clamp(p / 0.72f, 0f, 1f);
            float ease = emergeT * emergeT * (3f - 2f * emergeT);
            float yRise = -(1f - ease) * 4.5f * entity.getGameplayScale();
            poseStack.translate(0.0, yRise, 0.0);
            poseStack.mulPose(Axis.XP.rotationDegrees((1f - ease) * -18.0f));
        }

        this.withScale(totalRenderScale);
        float safeYaw = Mth.wrapDegrees(entityYaw);
        super.render(entity, safeYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack,
                                    CerberusBossEntity animatable, BakedGeoModel model, boolean isReRender,
                                    float partialTick, int packedLight, int packedOverlay) {
        if (!isReRender && (widthScale != 1.0f || heightScale != 1.0f)) {
            poseStack.scale(widthScale, heightScale, widthScale);
        }
    }

    @Override
    public void applyRenderLayers(PoseStack poseStack, CerberusBossEntity animatable, BakedGeoModel model,
                                  @Nullable RenderType renderType, MultiBufferSource bufferSource,
                                  @Nullable VertexConsumer buffer, float partialTick,
                                  int packedLight, int packedOverlay) {
        boolean single = animatable.getCerberusForm().isSplitSingle();
        for (int i = 0; i < CerberusBossEntity.HEAD_COUNT; i++) {
            if (single && i != CerberusBossEntity.SINGLE_ACTIVE_HEAD_INDEX) continue;
            final int headIdx = i;
            model.getBone(CerberusBossEntity.HEAD_BONES[i]).ifPresent(bone -> {
                Vector3d wp = bone.getWorldPosition();
                if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                    animatable.updateClientHeadWorldPosition(headIdx, wp.x, wp.y, wp.z);
                }
            });
        }
        super.applyRenderLayers(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
    }

    private static final class LavaEmissiveLayer extends AutoGlowingGeoLayer<CerberusBossEntity> {
        LavaEmissiveLayer(GeoRenderer<CerberusBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, CerberusBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = getRenderType(animatable, bufferSource);
            if (glowType == null) return;

            int packedColor;
            if (animatable.isCerberusSleeping()) {
                float timeSec = (animatable.tickCount + partialTick) / 20.0f;
                float breath = 0.5f - 0.5f * Mth.cos(timeSec * (Mth.TWO_PI / 4.0f));
                int ch = Math.round(Mth.lerp(breath, 0.45f, 0.62f) * 255.0f);
                packedColor = (ch << 24) | (ch << 16) | (ch << 8) | ch;
            } else if (animatable.isBlazingEmissive()) {
                packedColor = 0xFFFFFFFF;
            } else {
                float timeSec = (animatable.tickCount + partialTick) / 20.0f;
                float breath = 0.5f - 0.5f * Mth.cos(timeSec * (Mth.TWO_PI / 2.4f));
                int ch = Mth.clamp(Math.round(Mth.lerp(breath, 0.78f, 1.00f) * 255.0f), 195, 255);
                packedColor = (ch << 24) | (ch << 16) | (ch << 8) | ch;
            }

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedColor);
        }
    }
}

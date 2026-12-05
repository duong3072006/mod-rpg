package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.LeviathanGeoModel;
import com.abyssalrpg.entity.mythic.LeviathanBossEntity;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer cho Boss Leviathan v3:
 * - Dùng `withScale(totalScale)` + `scaleModelForRender(!isReRender)` để `AutoGlowingGeoLayer` không bị double-scale
 *   và `GeoBone.getWorldPosition()` chụp chuẩn xác tọa độ thế giới của `head` & `tail_8`.
 * - Ẩn hoàn toàn khi đang độn thổ (`isSubmerged()`).
 * - `LeviathanEmissiveLayer` (`_glowmask.png` fullbright):
 *     + Khi ngủ (`leviathan_sleep`): hạ cường độ phát sáng vây cam vàng & mang cổ xuống đúng **25%**!
 *     + Khi `torpedo_dash` / `hydro_thermal_roar` / `cataclysm` / Enraged: bùng sáng rực cam vàng tối đa 100%!
 */
public final class LeviathanGeoRenderer extends GeoEntityRenderer<LeviathanBossEntity> {
    public LeviathanGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new LeviathanGeoModel());
        this.shadowRadius = 2.6f * LeviathanBossEntity.SCALE;
        this.addRenderLayer(new LeviathanEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(LeviathanBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(LeviathanBossEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (entity.isSubmerged()) {
            return false;
        }
        if (super.shouldRender(entity, camera, camX, camY, camZ)) {
            return true;
        }
        return camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    protected float getDeathMaxRotation(LeviathanBossEntity animatable) {
        return 0.0f;
    }

    @Override
    public void render(LeviathanBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (entity.isSubmerged()) {
            return;
        }

        float totalScale = entity.getTotalRenderScale();
        this.shadowRadius = 2.6f * entity.getEffectiveScale();

        poseStack.pushPose();
        if (entity.isSpawningIn()) {
            float p = entity.getSpawnProgress(partialTick);
            float emergeT = Mth.clamp(p / 0.72f, 0f, 1f);
            float ease = emergeT * emergeT * (3f - 2f * emergeT);
            float roarPulse = (p > 0.64f && p < 0.96f) ? Mth.sin(((p - 0.64f) / 0.32f) * Mth.PI) : 0f;
            float yRise = (-(1f - ease) * 5.2f + roarPulse * 0.75f) * entity.getEffectiveScale();
            float tremor = (1f - emergeT) * 0.14f * entity.getEffectiveScale();
            float age = entity.tickCount + partialTick;
            poseStack.translate(Mth.sin(age * 3.8f) * tremor, yRise, Mth.cos(age * 3.2f) * tremor);
            poseStack.mulPose(Axis.XP.rotationDegrees((1f - ease) * -24.0f - roarPulse * 14.0f));
        }

        this.withScale(totalScale);
        float safeYaw = Mth.wrapDegrees(entityYaw);
        super.render(entity, safeYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack,
                                    LeviathanBossEntity animatable, BakedGeoModel model, boolean isReRender,
                                    float partialTick, int packedLight, int packedOverlay) {
        if (!isReRender && (widthScale != 1.0f || heightScale != 1.0f)) {
            poseStack.scale(widthScale, heightScale, widthScale);
        }
    }

    @Override
    public void applyRenderLayers(PoseStack poseStack, LeviathanBossEntity animatable, BakedGeoModel model,
                                  @Nullable RenderType renderType, MultiBufferSource bufferSource,
                                  @Nullable VertexConsumer buffer, float partialTick,
                                  int packedLight, int packedOverlay) {
        var headBone = model.getBone("head").orElse(null);
        if (headBone != null) {
            Vector3d wp = headBone.getWorldPosition();
            if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                animatable.updateClientMouthWorldPos(wp.x, wp.y, wp.z);
            }
        }
        var tailBone = model.getBone("tail_8").orElse(null);
        if (tailBone != null) {
            Vector3d wp = tailBone.getWorldPosition();
            if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                animatable.updateClientTailWorldPos(wp.x, wp.y, wp.z);
            }
        }

        super.applyRenderLayers(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
    }

    private static final class LeviathanEmissiveLayer extends AutoGlowingGeoLayer<LeviathanBossEntity> {
        LeviathanEmissiveLayer(GeoRenderer<LeviathanBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, LeviathanBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = getRenderType(animatable, bufferSource);
            if (glowType == null) return;

            float timeSec = (animatable.tickCount + partialTick) / 20.0f;
            float targetPulse;
            if (animatable.isLeviathanSleeping()) {
                targetPulse = 0.25f;
            } else if (animatable.isBlazingEmissive()) {
                targetPulse = 1.00f;
            } else {
                float breath = 0.5f - 0.5f * Mth.cos(timeSec * (Mth.TWO_PI / 2.8f));
                targetPulse = Mth.lerp(breath, 0.84f, 1.00f);
            }
            float pulse = animatable.stepClientEmissiveIntensity(targetPulse, animatable.getClientLastAnimDtSec());
            int ch = Mth.clamp(Math.round(pulse * 255.0f), 64, 255);
            int packedColor = (ch << 24) | (ch << 16) | (ch << 8) | ch;

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedColor);
        }
    }
}

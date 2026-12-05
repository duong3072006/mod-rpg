package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.model.CyclopsWardenGeoModel;
import com.abyssalrpg.entity.mythic.CyclopsWardenBossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer cho Boss Cyclops Warden (Khổng Lồ Một Mắt Giam Tù):
 * - `RenderType.entityCutoutNoCull`: cache tĩnh 0 cấp phát, hiển thị 2 mặt sắc nét cho khố tua rua & song lồng sắt.
 * - `CyclopsEyeEmissiveLayer`: cache sẵn `GLOW_RENDER_TYPE`, phát sáng nhịp thở mượt 60+ FPS.
 */
public final class CyclopsWardenGeoRenderer extends GeoEntityRenderer<CyclopsWardenBossEntity> {
    private static final ResourceLocation BASE_TEX = AbyssalRpgMod.id("textures/entity/cyclops_warden.png");
    private static final ResourceLocation GLOW_TEX = AbyssalRpgMod.id("textures/entity/cyclops_warden_glowmask.png");
    private static final RenderType BASE_RENDER_TYPE = RenderType.entityCutoutNoCull(BASE_TEX);
    private static final RenderType GLOW_RENDER_TYPE = RenderType.entityTranslucentEmissive(GLOW_TEX);
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    public CyclopsWardenGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CyclopsWardenGeoModel());
        this.shadowRadius = 1.15f;
        this.addRenderLayer(new CyclopsEyeEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(CyclopsWardenBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return BASE_TEX.equals(texture) ? BASE_RENDER_TYPE : RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(CyclopsWardenBossEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (super.shouldRender(entity, camera, camX, camY, camZ)) {
            return true;
        }
        return camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    protected float getDeathMaxRotation(CyclopsWardenBossEntity animatable) {
        return 0.0f; // Animation death tự ngã sấp xuống đất để bật mở lồng sắt giải thoát người tù!
    }

    @Override
    public void render(CyclopsWardenBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float scale = CyclopsWardenBossEntity.RENDER_SCALE;
        this.shadowRadius = 1.15f * scale;

        poseStack.pushPose();
        if (entity.isSpawningIn()) {
            float p = entity.getSpawnProgress(partialTick);
            float emergeT = Mth.clamp(p / 0.72f, 0.0f, 1.0f);
            float ease = emergeT * emergeT * (3.0f - 2.0f * emergeT);
            poseStack.translate(0.0, -(1.0f - ease) * 2.6f, 0.0);
            poseStack.mulPose(SCRATCH_Q.rotationX((1.0f - ease) * -10.0f * Mth.DEG_TO_RAD));
        }

        poseStack.scale(scale, scale, scale);
        float safeYaw = Mth.wrapDegrees(entityYaw);
        super.render(entity, safeYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    private static final class CyclopsEyeEmissiveLayer extends AutoGlowingGeoLayer<CyclopsWardenBossEntity> {
        CyclopsEyeEmissiveLayer(GeoRenderer<CyclopsWardenBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, CyclopsWardenBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            float timeSec = (animatable.tickCount + partialTick) / 20.0f;
            float wave = 0.5f - 0.5f * Mth.cos(timeSec * (Mth.TWO_PI / 2.8f));
            boolean p2 = animatable.isEnragedVisual() || animatable.hasEnteredPhase2() || animatable.isRampageActive();
            float targetPulse = p2 ? Mth.lerp(wave, 0.90f, 1.00f) : Mth.lerp(wave, 0.76f, 0.96f);
            float pulse = animatable.stepClientEmissiveIntensity(targetPulse, animatable.getClientLastAnimDtSec());
            int alpha = Mth.clamp(Math.round(pulse * 255.0f), 170, 255);
            int packedColor = (alpha << 24) | 0x00FFFFFF;

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, GLOW_RENDER_TYPE,
                    bufferSource.getBuffer(GLOW_RENDER_TYPE), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedColor);
        }
    }
}

package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.CinderDragonGeoModel;
import com.abyssalrpg.entity.mythic.CinderDragonBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer cho Boss Cinder Dragon:
 * - Dùng `entityCutoutNoCull` để màng cánh đỏ sắc nét 2 mặt.
 * - `CinderDragonEmissiveLayer`: khi bình thường chỉ sáng nhẹ ở mắt/lõi; khi nạp lực
 *   `skill_crimson_breath` / `skill_sovereign_roar` (`getThroatEmissive() -> 1.0`) bừng sáng đỏ rực ở cổ họng!
 */
public final class CinderDragonGeoRenderer extends GeoEntityRenderer<CinderDragonBossEntity> {
    public CinderDragonGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CinderDragonGeoModel());
        this.shadowRadius = 4.6f;
        this.addRenderLayer(new CinderDragonEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(CinderDragonBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(CinderDragonBossEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (entity.noCulling) return true;
        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        if (dx * dx + dy * dy + dz * dz < 64.0 * 64.0) return true;
        return super.shouldRender(entity, camera, camX, camY, camZ)
                || camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    protected float getDeathMaxRotation(CinderDragonBossEntity animatable) {
        return 0.0f;
    }

    @Override
    public void preRender(PoseStack poseStack, CinderDragonBossEntity animatable, BakedGeoModel model,
                          @Nullable MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        if (!isReRender) {
            float scale = animatable.getConfiguredScale();
            poseStack.scale(scale, scale, scale);
        }
    }

    @Override
    public void render(CinderDragonBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float ratio = entity.getScaleRatio();
        float emergeShadow = 1.0f;

        poseStack.pushPose();
        if (entity.isSpawningIn()) {
            float p = entity.getSpawnProgress(partialTick);
            // Trồi mạnh từ sâu -12.5*ratio block dưới lòng đất lên mặt đất (Y = 0 tại p = 0.50 -> 1.60s) bằng easeOutCubic
            // để phần đầu & vai phá đất trồi lên trước rồi hãm lực uy nghi trước khi vươn ngực gầm mở cánh!
            float riseT = Mth.clamp(p / 0.50f, 0.0f, 1.0f);
            float inv = 1.0f - riseT;
            float riseEase = 1.0f - inv * inv * inv;
            float yRise = -(1.0f - riseEase) * 12.5f * ratio;

            // Rung chấn ngang chân thực lúc phá tầng đá, tắt dần mượt về 0 khi chạm mặt đất
            float tremorAmp = (1.0f - riseEase) * 0.24f * ratio;
            float age = entity.tickCount + partialTick;
            float tx = Mth.sin(age * 4.3f) * tremorAmp;
            float tz = Mth.cos(age * 3.7f) * tremorAmp;

            poseStack.translate(tx, yRise, tz);
            emergeShadow = SmoothAnimMath.smoothstep(Mth.clamp((p - 0.12f) / 0.42f, 0.0f, 1.0f));
        }

        this.shadowRadius = 4.6f * ratio * emergeShadow;
        // Quy tắc I: Khi đang thi triển bất kỳ skill/đòn nào -> ép netHeadPitch = 0 tuyệt đối!
        if (entity.isCastingSkill()) {
            entity.setXRot(0.0f);
            entity.xRotO = 0.0f;
        }
        float safeYaw = Mth.wrapDegrees(entityYaw);
        super.render(entity, safeYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    @Override
    protected void renderNameTag(CinderDragonBossEntity entity, Component displayName, PoseStack poseStack,
                                 MultiBufferSource bufferSource, int packedLight, float partialTick) {
        poseStack.pushPose();
        poseStack.translate(0.0, 5.8 * entity.getScaleRatio(), 0.0);
        super.renderNameTag(entity, displayName, poseStack, bufferSource, packedLight, partialTick);
        poseStack.popPose();
    }

    @Override
    public void renderFinal(PoseStack poseStack, CinderDragonBossEntity animatable, BakedGeoModel model,
                            MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
                            int packedLight, int packedOverlay, int colour) {
        super.renderFinal(poseStack, animatable, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, colour);

        var bone = model.getBone(CinderDragonBossEntity.MOUTH_FLAME_BONE).orElse(null);
        if (bone != null) {
            Vector3d wp = bone.getWorldPosition();
            if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                animatable.updateClientMouthFlamePos(wp.x, wp.y, wp.z);
            }
        }
    }

    private static final class CinderDragonEmissiveLayer extends AutoGlowingGeoLayer<CinderDragonBossEntity> {
        CinderDragonEmissiveLayer(GeoRenderer<CinderDragonBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, CinderDragonBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = getRenderType(animatable, bufferSource);
            if (glowType == null) return;

            float emissive = animatable.getSmoothedThroatEmissive(animatable.getClientLastAnimDtSec());
            float timeSec = (animatable.tickCount + partialTick) / 20.0f;
            boolean hotForm = animatable.isEnragedVisual() || animatable.isTransitioningPhase();

            int packedColor;
            if (hotForm) {
                float breath = 0.5f - 0.5f * Mth.cos(timeSec * (Mth.TWO_PI / 2.2f));
                float intensity = Mth.clamp(Mth.lerp(emissive, Mth.lerp(breath, 0.86f, 0.98f), 1.0f), 0.82f, 1.0f);
                int ch = Mth.clamp(Math.round(intensity * 255.0f), 205, 255);
                packedColor = (ch << 24) | (ch << 16) | (ch << 8) | ch;
            } else {
                float idlePulse = 0.30f + 0.08f * Mth.sin(timeSec * 2.4f);
                float intensity = Mth.clamp(Mth.lerp(emissive, idlePulse, 1.0f), 0.24f, 1.0f);
                int a = Mth.clamp(Math.round(intensity * 255.0f), 64, 255);
                int r = 255;
                int g = Math.round(Mth.lerp(emissive, 180.0f, 72.0f));
                int b = Math.round(Mth.lerp(emissive, 110.0f, 46.0f));
                packedColor = (a << 24) | (r << 16) | (g << 8) | b;
            }

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedColor);
        }
    }
}

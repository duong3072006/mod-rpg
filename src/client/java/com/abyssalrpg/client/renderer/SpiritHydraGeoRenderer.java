package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.SpiritHydraGeoModel;
import com.abyssalrpg.client.renderer.vfx.VfxRenderHelper;
import com.abyssalrpg.config.SpiritHydraConfig;
import com.abyssalrpg.entity.mythic.HydraBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer cho Boss Spirit Hydra 4 Đầu:
 * - `HydraEmissiveLayer`: giảm độ phát sáng xuống đúng **30%** khi ngủ (`hydra_sleep`), sáng rực khi chiến đấu / Tái Sinh!
 * - Bức Tường Tứ Cổ (`isPhalanxWallActive()`): vẽ vòng phép bảo hộ 2D kiểu Fairy Tail xanh ngọc trước ngực
 *   (tách 2 pass tuần tự an toàn tuyệt đối 100% cho Minecraft 1.21.1 BufferBuilder!).
 */
public final class SpiritHydraGeoRenderer extends GeoEntityRenderer<HydraBossEntity> {
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    private static final class ShieldTypes extends RenderType {
        private static final RenderType OUTER = createType("abyssalrpg_hydra_phalanx_outer", VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX);
        private static final RenderType INNER = createType("abyssalrpg_hydra_phalanx_inner", VfxRenderHelper.MAGIC_CIRCLE_INNER_TEX);

        private static RenderType createType(String name, ResourceLocation tex) {
            return RenderType.create(
                    name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 512, false, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setOverlayState(OVERLAY)
                            .setLightmapState(LIGHTMAP)
                            .createCompositeState(false));
        }

        private ShieldTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                            boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    public SpiritHydraGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SpiritHydraGeoModel());
        this.shadowRadius = 2.8f * HydraBossEntity.SCALE;
        this.addRenderLayer(new HydraEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(HydraBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(HydraBossEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (super.shouldRender(entity, camera, camX, camY, camZ)) return true;
        return camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    protected float getDeathMaxRotation(HydraBossEntity animatable) { return 0.0f; }

    @Override
    public void render(HydraBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float totalScale = entity.getTotalRenderScale();
        this.shadowRadius = 2.8f * entity.getEffectiveScale();

        poseStack.pushPose();
        if (entity.isSpawningIn()) {
            float p = entity.getSpawnProgress(partialTick);
            float emergeT = Mth.clamp(p / 0.72f, 0f, 1f);
            float ease = emergeT * emergeT * (3f - 2f * emergeT);
            poseStack.translate(0.0, -(1f - ease) * 4.5f * entity.getEffectiveScale(), 0.0);
            poseStack.mulPose(SCRATCH_Q.rotationX((1f - ease) * -18.0f * Mth.DEG_TO_RAD));
        }
        // Đặt scale qua GeckoLib withScale() (áp dụng SAU khi chụp entityRenderTranslations)
        // để GeoBone.getWorldPosition() giữ nguyên đúng hệ số 3.45x ở độ cao 8-13 blocks của 4 đầu rồng!
        this.withScale(totalScale);
        float safeYaw = Mth.wrapDegrees(entityYaw);
        super.render(entity, safeYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();

        // BỨC TƯỜNG TỨ CỔ: Vòng phép bảo hộ 2D Fairy Tail xanh ngọc trước lớp mang gai!
        if (entity.isAlive() && entity.isPhalanxWallActive()) {
            renderPhalanxShield(entity, partialTick, poseStack, bufferSource);
        }
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack,
                                    HydraBossEntity animatable, BakedGeoModel model, boolean isReRender,
                                    float partialTick, int packedLight, int packedOverlay) {
        // Chỉ scale ở pass chính (!isReRender); lớp emissive reRender tái sử dụng poseStack đã scale sẵn!
        if (!isReRender && (widthScale != 1.0f || heightScale != 1.0f)) {
            poseStack.scale(widthScale, heightScale, widthScale);
        }
    }

    @Override
    public void applyRenderLayers(PoseStack poseStack, HydraBossEntity animatable, BakedGeoModel model,
                                  @Nullable RenderType renderType, MultiBufferSource bufferSource,
                                  @Nullable VertexConsumer buffer, float partialTick,
                                  int packedLight, int packedOverlay) {
        // CHỤP TỌA ĐỘ 4 ĐẦU RỒNG NGAY SAU PASS CHÍNH (0 cấp phát lambda/Vec3!)
        for (int i = 0; i < HydraBossEntity.HEAD_COUNT; i++) {
            var bone = model.getBone(HydraBossEntity.HEAD_BONES[i]).orElse(null);
            if (bone != null) {
                Vector3d wp = bone.getWorldPosition();
                if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                    animatable.updateClientHeadWorldPosition(i, wp.x, wp.y, wp.z);
                }
            }
        }
        super.applyRenderLayers(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
    }

    private void renderPhalanxShield(HydraBossEntity entity, float partialTick,
                                     PoseStack poseStack, MultiBufferSource bufferSource) {
        float age = (float) SmoothAnimMath.exactTime(entity.tickCount, partialTick);
        float rem = SmoothAnimMath.remaining(entity.getPhalanxTicksRemaining(), partialTick);
        float fade = SmoothAnimMath.smoothstep(rem / 5.0f);
        if (fade <= 0.01f) return;
        float yaw = SmoothAnimMath.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        int ca = Math.round(225 * fade);

        // Pass 1: Outer circle (xong hoàn toàn trước khi lấy buffer Inner!)
        poseStack.pushPose();
        poseStack.translate(0.0, 4.4, 0.0);
        poseStack.mulPose(SCRATCH_Q.rotationY(-yaw * Mth.DEG_TO_RAD));
        poseStack.translate(0.0, 0.0, 7.6);
        poseStack.mulPose(SCRATCH_Q.rotationZ(age * 6.5f * Mth.DEG_TO_RAD));
        VertexConsumer outerVc = bufferSource.getBuffer(ShieldTypes.OUTER);
        drawShieldQuad(outerVc, poseStack.last().pose(), 5.2f, 52, 244, 228, ca);
        poseStack.popPose();

        // Pass 2: Inner counter-rotating circle
        poseStack.pushPose();
        poseStack.translate(0.0, 4.4, 0.0);
        poseStack.mulPose(SCRATCH_Q.rotationY(-yaw * Mth.DEG_TO_RAD));
        poseStack.translate(0.0, 0.0, 7.68);
        poseStack.mulPose(SCRATCH_Q.rotationZ(-age * 9.5f * Mth.DEG_TO_RAD));
        VertexConsumer innerVc = bufferSource.getBuffer(ShieldTypes.INNER);
        drawShieldQuad(innerVc, poseStack.last().pose(), 4.7f, 182, 255, 252, ca);
        poseStack.popPose();
    }

    private static void drawShieldQuad(VertexConsumer vc, Matrix4f mat, float r, int cr, int cg, int cb, int ca) {
        vc.addVertex(mat, -r, -r, 0).setColor(cr, cg, cb, ca).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +r, -r, 0).setColor(cr, cg, cb, ca).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +r, +r, 0).setColor(cr, cg, cb, ca).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, -r, +r, 0).setColor(cr, cg, cb, ca).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    @Override
    public void renderFinal(PoseStack poseStack, HydraBossEntity animatable, BakedGeoModel model,
                            MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
                            int packedLight, int packedOverlay, int colour) {
        super.renderFinal(poseStack, animatable, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, colour);

        long gt = animatable.level().getGameTime();
        var lp = Minecraft.getInstance().player;
        boolean emitIdle = lp != null && lp.distanceToSqr(animatable) <= 40.0 * 40.0
                && animatable.isAlive()
                && !animatable.isSleeping()
                && SpiritHydraConfig.get().getEffectiveParticleMultiplier() > 0.01f
                && (gt + animatable.getId()) % 16 == 0
                && animatable.consumeClientIdleParticleTick(gt);

        for (int i = 0; i < HydraBossEntity.HEAD_COUNT; i++) {
            if (emitIdle && ((int) (gt / 16) + i) % HydraBossEntity.HEAD_COUNT == 0) {
                var hp = animatable.getHeadWorldPosition(i);
                animatable.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, hp.x, hp.y + 0.3, hp.z, 0.0, 0.03, 0.0);
            }
        }
    }

    private static final class HydraEmissiveLayer extends AutoGlowingGeoLayer<HydraBossEntity> {
        HydraEmissiveLayer(GeoRenderer<HydraBossEntity> renderer) { super(renderer); }

        @Override
        public void render(PoseStack poseStack, HydraBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = getRenderType(animatable, bufferSource);
            if (glowType == null) return;

            float targetPulse;
            if (animatable.isSleeping()) {
                // Dáng Nghỉ Ngơi / Ngủ: toàn bộ mang gai xanh ngọc giảm phát sáng xuống 30%!
                targetPulse = 0.30f;
            } else {
                float timeSec = (animatable.tickCount + partialTick) / 20.0f;
                float breath = 0.5f - 0.5f * Mth.cos(timeSec * (Mth.TWO_PI / 3.0f));
                boolean hot = animatable.getSkillState() != HydraBossEntity.SkillState.IDLE || animatable.getRegenStacks() >= 2;
                targetPulse = hot ? Mth.lerp(breath, 0.90f, 1.00f) : Mth.lerp(breath, 0.78f, 0.96f);
            }
            float pulse = animatable.stepClientEmissiveIntensity(targetPulse, animatable.getClientLastAnimDtSec());

            int ch = Mth.clamp(Math.round(pulse * 255.0f), 70, 255);
            int packedColor = (ch << 24) | (ch << 16) | (ch << 8) | ch;
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedColor);
        }
    }
}

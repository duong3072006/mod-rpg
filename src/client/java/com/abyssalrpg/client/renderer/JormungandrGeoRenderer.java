package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.JormungandrGeoModel;
import com.abyssalrpg.entity.mythic.JormungandrBossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
 * GeckoLib 4.8.3 GeoEntityRenderer cho Boss Jörmungandr v4 (Rig 2 nhánh `pivot_center`):
 * - Dùng GeckoLib `withScale(totalScale)` + `scaleModelForRender(!isReRender)` để:
 *     + `GeoBone.getWorldPosition()` chụp chuẩn xác 100% vị trí thế giới của `mouth_venom` và `tail_tip_fx`.
 *     + Lớp phát sáng `SerpentEmissiveLayer` tái sử dụng PoseStack an toàn, không bao giờ bị double-scale.
 * - Ẩn sạch khi đang độn thổ (`isBurrowed()`).
 * - `SerpentEmissiveLayer`:
 *     + Khi ngủ (`serpent_sleep`): giảm độ phát sáng đôi mắt đỏ & gân năng lượng xuống đúng **20%** (`0.20f`)!
 *     + Khi dùng Áp Lực Thần Xà (`isGorgonGlareActive()`): đôi mắt đỏ bùng sáng mãnh liệt cực đại!
 */
public final class JormungandrGeoRenderer extends GeoEntityRenderer<JormungandrBossEntity> {
    public JormungandrGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new JormungandrGeoModel());
        this.shadowRadius = 2.2f;
        this.addRenderLayer(new SerpentEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(JormungandrBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(JormungandrBossEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (entity.isBurrowed()) {
            return false;
        }
        if (super.shouldRender(entity, camera, camX, camY, camZ)) {
            return true;
        }
        return camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    protected float getDeathMaxRotation(JormungandrBossEntity animatable) {
        return 0.0f;
    }

    @Override
    public void render(JormungandrBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (entity.isBurrowed()) {
            return;
        }

        float totalScale = entity.getTotalRenderScale();
        this.shadowRadius = 2.0f * totalScale;

        poseStack.pushPose();
        this.withScale(totalScale);
        float safeYaw = Mth.wrapDegrees(entityYaw);
        super.render(entity, safeYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack,
                                    JormungandrBossEntity animatable, BakedGeoModel model, boolean isReRender,
                                    float partialTick, int packedLight, int packedOverlay) {
        // Chỉ scale ở pass chính (!isReRender); lớp emissive reRender tái sử dụng poseStack đã scale!
        if (!isReRender && (widthScale != 1.0f || heightScale != 1.0f)) {
            poseStack.scale(widthScale, heightScale, widthScale);
        }
    }

    @Override
    public void applyRenderLayers(PoseStack poseStack, JormungandrBossEntity animatable, BakedGeoModel model,
                                  @Nullable RenderType renderType, MultiBufferSource bufferSource,
                                  @Nullable VertexConsumer buffer, float partialTick,
                                  int packedLight, int packedOverlay) {
        // CHỤP TỌA ĐỘ THẾ GIỚI `mouth_venom` & `tail_tip_fx` NGAY SAU PASS CHÍNH (0 cấp phát mảng/lambda/Vec3!)
        var mouthBone = model.getBone(JormungandrBossEntity.LOC_MOUTH_VENOM).orElse(null);
        if (mouthBone != null) {
            Vector3d wp = mouthBone.getWorldPosition();
            if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                animatable.updateClientMouthWorldPos(wp.x, wp.y, wp.z);
            }
        }
        var tailBone = model.getBone(JormungandrBossEntity.LOC_TAIL_TIP_FX).orElse(null);
        if (tailBone != null) {
            Vector3d wp = tailBone.getWorldPosition();
            if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                animatable.updateClientTailWorldPos(wp.x, wp.y, wp.z);
            }
        }

        super.applyRenderLayers(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
    }

    private static final class SerpentEmissiveLayer extends AutoGlowingGeoLayer<JormungandrBossEntity> {
        SerpentEmissiveLayer(GeoRenderer<JormungandrBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, JormungandrBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = getRenderType(animatable, bufferSource);
            if (glowType == null) {
                return;
            }

            int packedColor;
            if (animatable.isGorgonGlareActive()) {
                animatable.stepClientEmissiveIntensity(1.0f, animatable.getClientLastAnimDtSec());
                // Áp Lực Thần Xà (Gorgon Glare): đôi mắt đỏ thẫm bùng sáng chói lòa!
                packedColor = (255 << 24) | (255 << 16) | (105 << 8) | 118;
            } else {
                float sec = (animatable.tickCount + partialTick) / 20.0f;
                float breath = 0.5f - 0.5f * Mth.cos(sec * (Mth.TWO_PI / 2.6f));
                boolean hot = animatable.isEnragedVisual() || animatable.isTransitioningPhase();
                float targetPulse = animatable.isSerpentSleeping()
                        ? 0.20f
                        : (hot ? Mth.lerp(breath, 0.96f, 1.00f) : Mth.lerp(breath, 0.90f, 1.00f));
                float pulse = animatable.stepClientEmissiveIntensity(targetPulse, animatable.getClientLastAnimDtSec());
                int ch = Mth.clamp(Math.round(pulse * 255.0f), 51, 255);
                packedColor = (ch << 24) | (ch << 16) | (ch << 8) | ch;
            }

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay,
                    packedColor);
        }
    }
}

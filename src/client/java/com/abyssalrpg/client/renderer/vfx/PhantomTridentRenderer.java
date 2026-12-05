package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.client.model.PhantomTridentGeoModel;
import com.abyssalrpg.entity.vfx.PhantomTridentEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.Color;

/**
 * Renderer GeckoLib 4.8.3 cho **Bản Sao Đinh Ba Phép (`PhantomTridentEntity`)**:
 * - Dùng chính model & texture gốc `sea_trident.geo.json` + `sea_trident_model.png`.
 * - Phủ lớp tint năng lượng phép màu xanh băng sáng `#4CE8FF` (`alpha ≈ 0.82`) + lớp glowmask phát sáng nhẹ.
 * - Hiển thị trọn vẹn ngay khi triệu hồi và xoay mượt trục `+Y` theo vector bay `dir` bằng quaternion trực chuẩn.
 */
public final class PhantomTridentRenderer extends GeoEntityRenderer<PhantomTridentEntity> {
    private static final float BASE_SCALE = 0.88F;
    private static final float CENTER_Y_OFFSET = -5.68F / 16.0F;
    private static final Color PHANTOM_TINT = Color.ofRGBA(76, 232, 255, 210); // #4CE8FF, alpha ~0.82
    private static final RenderType GLOW_RENDER_TYPE = RenderType.eyes(PhantomTridentGeoModel.GLOW);
    private static final Vector3f SCRATCH_Y = new Vector3f();
    private static final Vector3f SCRATCH_REF = new Vector3f();
    private static final Vector3f SCRATCH_X = new Vector3f();
    private static final Vector3f SCRATCH_Z = new Vector3f();
    private static final Matrix3f SCRATCH_MAT = new Matrix3f();
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();

    private @Nullable ResourceLocation cachedBaseTexture;
    private @Nullable RenderType cachedBaseRenderType;

    public PhantomTridentRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PhantomTridentGeoModel());
        this.shadowRadius = 0.0F;
        this.addRenderLayer(new PhantomGlowLayer(this));
    }

    @Override
    public boolean shouldRender(PhantomTridentEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return camera.isVisible(entity.getBoundingBoxForCulling().inflate(1.8));
    }

    @Override
    public RenderType getRenderType(PhantomTridentEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        if (texture != cachedBaseTexture || cachedBaseRenderType == null) {
            cachedBaseTexture = texture;
            cachedBaseRenderType = RenderType.entityTranslucent(texture);
        }
        return cachedBaseRenderType;
    }

    @Override
    public Color getRenderColor(PhantomTridentEntity animatable, float partialTick, int packedLight) {
        float spawnIn = Mth.clamp((animatable.tickCount + partialTick) / 2.0F, 0.55F, 1.0F);
        int alpha = Mth.clamp(Math.round(255.0F * 0.86F * spawnIn), 110, 225);
        return Color.ofRGBA(PHANTOM_TINT.getRed(), PHANTOM_TINT.getGreen(), PHANTOM_TINT.getBlue(), alpha);
    }

    @Override
    public void render(PhantomTridentEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, LightTexture.FULL_BRIGHT);
    }

    @Override
    protected void applyRotations(PhantomTridentEntity animatable, PoseStack poseStack, float ageInTicks,
                                  float rotationYaw, float partialTick, float nativeScale) {
        Vec3 dir = animatable.getInterpolatedFlightDirection(partialTick);
        Quaternionf orient = buildAlignUpToDir(dir);
        float s = animatable.getRenderScale() * BASE_SCALE;

        poseStack.mulPose(orient);
        poseStack.scale(s, s, s);
        poseStack.translate(0.0F, CENTER_Y_OFFSET, 0.0F);
    }

    /** Xây ma trận trực chuẩn sao cho trục `+Y` của `sea_trident.geo.json` (3 mũi nhọn) trùng khít vector bay `dir`. */
    private static Quaternionf buildAlignUpToDir(Vec3 dir) {
        SCRATCH_Y.set((float) dir.x, (float) dir.y, (float) dir.z);
        if (SCRATCH_Y.lengthSquared() < 1.0E-5F) {
            SCRATCH_Y.set(0.0F, 0.0F, 1.0F);
        } else {
            SCRATCH_Y.normalize();
        }
        if (Math.abs(SCRATCH_Y.y) > 0.96F) {
            SCRATCH_REF.set(0.0F, 0.0F, 1.0F);
        } else {
            SCRATCH_REF.set(0.0F, 1.0F, 0.0F);
        }
        SCRATCH_X.set(SCRATCH_REF).cross(SCRATCH_Y).normalize();
        SCRATCH_Z.set(SCRATCH_X).cross(SCRATCH_Y).normalize();
        return SCRATCH_MAT
                .setColumn(0, SCRATCH_X)
                .setColumn(1, SCRATCH_Y)
                .setColumn(2, SCRATCH_Z)
                .getNormalizedRotation(SCRATCH_QUAT);
    }

    private static final class PhantomGlowLayer extends GeoRenderLayer<PhantomTridentEntity> {
        PhantomGlowLayer(PhantomTridentRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, PhantomTridentEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource,
                           @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            float intensity = Mth.clamp((animatable.tickCount + partialTick) / 2.0F, 0.55F, 0.92F);
            int c = Mth.clamp(Math.round(240.0F * intensity), 96, 240);
            int tint = FastColor.ARGB32.color(255, Math.round(c * 0.44F), Math.round(c * 0.94F), c);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, GLOW_RENDER_TYPE,
                    bufferSource.getBuffer(GLOW_RENDER_TYPE), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, tint);
        }
    }
}

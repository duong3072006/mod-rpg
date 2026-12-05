package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.mythic.cinder.EternalFlareStreakEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Renderer Tia Lửa (Eternal Flare Streak) cho kỹ năng "Diệt Long Tinh Quang Trận":
 * - Mô hình 2 mặt phẳng bắt chéo hình chữ X thuôn dài ~4.5 blocks (đầu nhọn lao xuống, đuôi thuôn mềm)
 *   xoay chính xác theo vector vận tốc bay.
 * - Pass ngoài (`entityTranslucentEmissive`, `cinder_flame_stream.png`): viền lửa cam đỏ sắc nét nền trong suốt.
 * - Pass lõi (`eyes` additive, `cinder_flame_core.png`): cặp mặt phẳng X lõi vàng trắng rực cuộn UV nhanh hơn.
 * - Cuộn UV (UV Scrolling) liên tục dọc chiều dài 4.5 blocks theo `tickCount + partialTick` để lửa vút mạnh từ trên trời xuống!
 */
public final class EternalFlareStreakRenderer extends EntityRenderer<EternalFlareStreakEntity> {
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    // 6 lát dọc chiều dài 4.5 blocks: z từ -4.00 (chóp đuôi) đến +0.50 (mũi nhọn dẫn đầu)
    private static final float[] SLICE_Z = { -4.00f, -3.20f, -2.20f, -1.10f, -0.15f, +0.50f };
    private static final float[] OUTER_HALF_W = { 0.02f, 0.18f, 0.36f, 0.52f, 0.64f, 0.04f };
    private static final float[] CORE_HALF_W  = { 0.01f, 0.09f, 0.20f, 0.31f, 0.40f, 0.03f };
    private static final float[] SLICE_ALPHA  = { 0.00f, 0.42f, 0.78f, 0.96f, 1.00f, 0.68f };

    private static final class FlareRenderTypes extends RenderType {
        private static final RenderType OUTER = RenderType.create(
                "abyssalrpg_flare_streak_outer",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                512,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(CinderDragonVfxRenderer.FLAME_STREAM_TEX, true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType CORE = RenderType.create(
                "abyssalrpg_flare_streak_core",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                512,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(CinderDragonVfxRenderer.FLAME_CORE_TEX, true, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private FlareRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                 boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    public EternalFlareStreakRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(EternalFlareStreakEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(4.5));
    }

    @Override
    public void render(EternalFlareStreakEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        Vec3 dir = entity.getFlightDirection();
        float horiz = (float) Math.hypot(dir.x, dir.z);
        float yawRad = horiz > 1e-4f
                ? (float) (Mth.atan2(dir.z, dir.x) - Mth.HALF_PI)
                : 0.0f;
        float pitchRad = (float) (-Mth.atan2(dir.y, Math.max(1e-4f, horiz)));
        float age = entity.tickCount + partialTick;
        float pop = 0.35f + 0.65f * SmoothAnimMath.easeOutCubic(Mth.clamp(age / 1.5f, 0.0f, 1.0f));

        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(-yawRad));
        poseStack.mulPose(SCRATCH_Q.rotationX(pitchRad));
        Matrix4f mat = poseStack.last().pose();

        // 1. PASS NGOÀI: 2 mặt phẳng bắt chéo hình chữ X (±45°) thuôn dài 4.5 blocks — lửa cam đỏ cuộn UV ngược về đuôi!
        VertexConsumer outerVc = buffers.getBuffer(FlareRenderTypes.OUTER);
        drawCrossStreak(outerVc, mat, OUTER_HALF_W, 45.0f * Mth.DEG_TO_RAD,
                0.44f, age * 0.42f, 255, 240, 225, 242.0f * pop);

        // 2. PASS LÕI: 2 mặt phẳng chữ X (0° & 90°) lõi vàng trắng phát sáng additive cuộn UV tốc độ cao!
        VertexConsumer coreVc = buffers.getBuffer(FlareRenderTypes.CORE);
        drawCrossStreak(coreVc, mat, CORE_HALF_W, 0.0f,
                0.52f, age * 0.58f, 255, 246, 205, 252.0f * pop);

        poseStack.popPose();
    }

    private static void drawCrossStreak(VertexConsumer vc, Matrix4f mat, float[] halfWidths,
                                        float baseAngleRad, float vPerBlock, float vScroll,
                                        int r, int g, int b, float maxAlpha) {
        for (int plane = 0; plane < 2; plane++) {
            float ang = baseAngleRad + plane * Mth.HALF_PI;
            float ux = Mth.cos(ang);
            float uy = Mth.sin(ang);
            float u0 = plane * 0.37f;
            float u1 = u0 + 1.0f;
            float pScroll = vScroll + plane * 0.29f;

            for (int s = 0; s < SLICE_Z.length - 1; s++) {
                float z0 = SLICE_Z[s];
                float z1 = SLICE_Z[s + 1];
                float w0 = halfWidths[s];
                float w1 = halfWidths[s + 1];
                int a0 = Mth.clamp(Math.round(maxAlpha * SLICE_ALPHA[s]), 0, 255);
                int a1 = Mth.clamp(Math.round(maxAlpha * SLICE_ALPHA[s + 1]), 0, 255);
                if (a0 <= 1 && a1 <= 1) continue;

                // Cuộn UV dương theo age => họa tiết lửa trượt ngược từ mũi (+0.5) về chóp đuôi (-4.0)!
                float v0 = (z0 + 4.0f) * vPerBlock + pScroll;
                float v1 = (z1 + 4.0f) * vPerBlock + pScroll;

                vc.addVertex(mat, -ux * w0, -uy * w0, z0).setColor(r, g, b, a0).setUv(u0, v0)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
                vc.addVertex(mat, +ux * w0, +uy * w0, z0).setColor(r, g, b, a0).setUv(u1, v0)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
                vc.addVertex(mat, +ux * w1, +uy * w1, z1).setColor(r, g, b, a1).setUv(u1, v1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
                vc.addVertex(mat, -ux * w1, -uy * w1, z1).setColor(r, g, b, a1).setUv(u0, v1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(EternalFlareStreakEntity entity) {
        return CinderDragonVfxRenderer.FLAME_STREAM_TEX;
    }
}

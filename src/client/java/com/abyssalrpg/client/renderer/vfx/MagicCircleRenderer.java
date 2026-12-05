package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.vfx.MagicCircleEntity;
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
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Renderer DUY NHẤT 1 Vòng Ma Pháp Trận 2D phẳng kiểu Fairy Tail sắc nét (chuẩn giống Excalibur / Cinder Dragon):
 * - Chỉ vẽ 1 pass sạch `entityTranslucentEmissive` (`NO_CULL`, 1 mặt phẳng duy nhất, KHÔNG chồng pass `eyes` cháy trắng,
 *   KHÔNG vẽ vòng nổi thứ 3 hay chồng nhiều vòng lên nhau!):
 *   + Tầng ngoài (`magic_circle_outer.png`): 3 viền đồng tâm + cổ ngữ + sao 8 cánh nét đôi xoay thuận chiều.
 *   + Tầng trong (`magic_circle_inner.png`): cổ ngữ trong + sao 6 cánh + huy hiệu sao trung tâm xoay ngược chiều.
 */
public class MagicCircleRenderer extends EntityRenderer<MagicCircleEntity> {
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final class CircleRenderTypes extends RenderType {
        private static final RenderType OUTER = createCircleType("abyssalrpg_ft_summon_outer", VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX);
        private static final RenderType INNER = createCircleType("abyssalrpg_ft_summon_inner", VfxRenderHelper.MAGIC_CIRCLE_INNER_TEX);

        private static RenderType createCircleType(String name, ResourceLocation tex) {
            return RenderType.create(
                    name,
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    512,
                    false,
                    true,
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

        private CircleRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                  boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    public MagicCircleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(MagicCircleEntity entity, Frustum frustum, double x, double y, double z) {
        double pad = Math.max(2.0, entity.getRadius() * 1.25 + 1.0);
        double topY = entity.isSummonMode() ? 2.5 : (entity.isErupted() ? 29.0 : 6.5);
        return frustum.isVisible(entity.getBoundingBox().inflate(pad, 0.5, pad).expandTowards(0.0, topY, 0.0));
    }

    @Override
    public void render(MagicCircleEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        float age = entity.tickCount + partialTick;
        float radius = entity.getRadius();
        int rgb = entity.getColor();
        int cr = VfxRenderHelper.r(rgb), cg = VfxRenderHelper.g(rgb), cb = VfxRenderHelper.b(rgb);
        int chargeTicks = Math.max(1, entity.getChargeTicks());
        boolean erupted = entity.isErupted();
        boolean summonMode = entity.isSummonMode();

        float chargeProg = Mth.clamp(age / chargeTicks, 0f, 1f);
        float eruptAge = Math.max(0f, age - chargeTicks);
        float fadeTicks = summonMode ? 18.0f : 14.0f;
        float fade = erupted ? SmoothAnimMath.smoothstep(Mth.clamp(1.0f - eruptAge / fadeTicks, 0f, 1f)) : 1.0f;
        if (fade <= 0.01f) return;

        float openTicks = Math.min(summonMode ? 8.0f : 6.0f, Math.max(1.0f, (float) chargeTicks));
        float openFrac = Mth.clamp(age / openTicks, 0f, 1f);
        float popEase = SmoothAnimMath.easeOutCubic(openFrac);
        float popScale = erupted
                ? (1.0f + (summonMode ? 0.18f : 0.12f) * (1.0f - fade))
                : (0.18f + 0.82f * popEase);
        float curRadius = radius * popScale;
        float spinSpeed = summonMode ? 3.2f : (3.2f + chargeProg * 4.0f);

        int alpha = Mth.clamp(Math.round(fade * 242.0f), 0, 255);
        // Nhuộm màu rực rõ theo hệ Boss (pha sáng nhẹ 22% để nét cổ ngữ nổi rõ mà không cháy trắng!)
        int or = VfxRenderHelper.mixWhite(cr, 0.22f);
        int og = VfxRenderHelper.mixWhite(cg, 0.22f);
        int ob = VfxRenderHelper.mixWhite(cb, 0.22f);
        int ir = VfxRenderHelper.mixWhite(cr, 0.36f);
        int ig = VfxRenderHelper.mixWhite(cg, 0.36f);
        int ib = VfxRenderHelper.mixWhite(cb, 0.36f);

        // 1. TẦNG NGOÀI FAIRY TAIL (1 quad duy nhất xoay thuận chiều, sát mặt đất Y + 0.022)
        poseStack.pushPose();
        poseStack.translate(0.0, 0.022, 0.0);
        poseStack.mulPose(SCRATCH_Q.rotationY(age * spinSpeed * Mth.DEG_TO_RAD));
        VertexConsumer outerVc = buffers.getBuffer(CircleRenderTypes.OUTER);
        drawSingleQuadXZ(outerVc, poseStack.last().pose(), curRadius, or, og, ob, alpha);
        poseStack.popPose();

        // 2. TẦNG TRONG FAIRY TAIL (1 quad duy nhất xoay ngược chiều, Y + 0.030 tránh z-fighting)
        poseStack.pushPose();
        poseStack.translate(0.0, 0.030, 0.0);
        poseStack.mulPose(SCRATCH_Q.rotationY(-age * spinSpeed * 1.35f * Mth.DEG_TO_RAD));
        VertexConsumer innerVc = buffers.getBuffer(CircleRenderTypes.INNER);
        drawSingleQuadXZ(innerVc, poseStack.last().pose(), curRadius, ir, ig, ib, alpha);
        poseStack.popPose();

        // Chế độ triệu hồi Boss: dừng tại đây — chỉ 1 vòng Fairy Tail phẳng sắc nét duy nhất, không thêm vòng phụ!
        if (summonMode) {
            return;
        }

        // --- CHẾ ĐỘ CHIẾN ĐẤU (COMBAT SPELL CIRCLE): giữ trụ năng lượng khi kích nổ ---
        if (!erupted && chargeProg > 0.35f) {
            float previewAlpha = SmoothAnimMath.smoothstep((chargeProg - 0.35f) / 0.65f) * 95f;
            float scrollV = -age * 0.12f;
            VertexConsumer beamTrans = buffers.getBuffer(VfxRenderHelper.EMISSIVE_BEAM);
            poseStack.pushPose();
            poseStack.mulPose(SCRATCH_Q.rotationY(age * (4f * Mth.DEG_TO_RAD)));
            VfxRenderHelper.drawCylinder(beamTrans, poseStack.last(), 10,
                    0.05f, curRadius * 0.88f, 2.2f + chargeProg * 3.5f, curRadius * (0.88f - chargeProg * 0.45f),
                    scrollV, scrollV + 2.0f, cr, cg, cb, (int) previewAlpha);
            poseStack.popPose();
        }

        if (erupted) {
            float pillarFade = SmoothAnimMath.smoothstep(Mth.clamp(1.0f - (eruptAge / 13.5f), 0f, 1f));
            float pillarRad = radius * (0.68f * pillarFade + 0.14f);
            float pillarHeight = 28.0f;
            float scroll = -age * 0.28f;

            VertexConsumer beamTrans = buffers.getBuffer(VfxRenderHelper.EMISSIVE_BEAM);
            poseStack.pushPose();
            poseStack.mulPose(SCRATCH_Q.rotationY(age * (16f * Mth.DEG_TO_RAD)));
            VfxRenderHelper.drawCylinder(beamTrans, poseStack.last(), 12,
                    0.0f, pillarRad * 1.15f, pillarHeight, pillarRad * 0.82f,
                    scroll, scroll + 4.5f, cr, cg, cb, (int) (pillarFade * 210));
            poseStack.popPose();

            VertexConsumer beamCore = buffers.getBuffer(VfxRenderHelper.EYES_BEAM);
            poseStack.pushPose();
            poseStack.mulPose(SCRATCH_Q.rotationY(-age * (24f * Mth.DEG_TO_RAD)));
            VfxRenderHelper.drawCylinder(beamCore, poseStack.last(), 8,
                    0.0f, pillarRad * 0.48f, pillarHeight, pillarRad * 0.34f,
                    scroll * 1.5f, scroll * 1.5f + 5.0f,
                    VfxRenderHelper.mixWhite(cr, 0.78f), VfxRenderHelper.mixWhite(cg, 0.78f), VfxRenderHelper.mixWhite(cb, 0.78f),
                    (int) (pillarFade * 255));
            poseStack.popPose();
        }
    }

    private static void drawSingleQuadXZ(VertexConsumer vc, Matrix4f mat, float halfSize,
                                         int r, int g, int b, int a) {
        vc.addVertex(mat, -halfSize, 0.0f, -halfSize).setColor(r, g, b, a).setUv(0.0f, 0.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, -halfSize, 0.0f, +halfSize).setColor(r, g, b, a).setUv(0.0f, 1.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, +halfSize, 0.0f, +halfSize).setColor(r, g, b, a).setUv(1.0f, 1.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, +halfSize, 0.0f, -halfSize).setColor(r, g, b, a).setUv(1.0f, 0.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicCircleEntity entity) {
        return VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX;
    }
}

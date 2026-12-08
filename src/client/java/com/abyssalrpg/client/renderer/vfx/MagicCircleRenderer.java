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
        return false;
    }

    @Override
    public void render(MagicCircleEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        // Đã xóa toàn bộ vòng phép thuật.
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

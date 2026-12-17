package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.client.WezaemonArenaClientState;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renders the **34-block circular translucent moonlit energy boundary** around Wezaemon's
 * Cherry Blossom Graveyard Arena while the boss fight is active.
 */
public final class WezaemonArenaBarrierRenderer {
    private static final int SEGMENTS = 72;
    private static final float WALL_HEIGHT = 14.0F;

    private static final class BarrierRenderTypes extends RenderType {
        private static final RenderType WALL = RenderType.create(
                "abyssalrpg_wezaemon_barrier",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.BEAM_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private BarrierRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                   boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, affectsCrumbling, sortOnUpload, setup, clear);
        }
    }

    private WezaemonArenaBarrierRenderer() {}

    public static void renderWorld(WorldRenderContext context, float clientTick) {
        if (!WezaemonArenaClientState.isActive()) {
            return;
        }
        MultiBufferSource consumers = context.consumers();
        PoseStack poseStack = context.matrixStack();
        if (consumers == null || poseStack == null) {
            return;
        }

        Camera cam = context.camera();
        Vec3 camPos = cam.getPosition();
        double cx = WezaemonArenaClientState.getCenterX();
        double cy = WezaemonArenaClientState.getCenterY();
        double cz = WezaemonArenaClientState.getCenterZ();
        float r = WezaemonArenaClientState.getRadius();

        // Skip if far away
        if (camPos.distanceToSqr(cx, cy, cz) > (r + 72.0) * (r + 72.0)) {
            return;
        }

        float time = clientTick * 0.05F;
        poseStack.pushPose();
        poseStack.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
        Matrix4f mat = poseStack.last().pose();
        VertexConsumer vc = consumers.getBuffer(BarrierRenderTypes.WALL);

        // 1. Translucent vertical energy curtain fading smoothly from glowing cyan-mint base into starry night sky
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (i / (float) SEGMENTS) * Mth.TWO_PI;
            float a1 = ((i + 1) / (float) SEGMENTS) * Mth.TWO_PI;
            float x0 = Mth.cos(a0) * r;
            float z0 = Mth.sin(a0) * r;
            float x1 = Mth.cos(a1) * r;
            float z1 = Mth.sin(a1) * r;

            float wave = 0.72F + 0.28F * Mth.sin(a0 * 12.0F - time * 2.2F);
            int alphaBot = (int) (72.0F * wave);
            int alphaMid = (int) (34.0F * wave);

            // Lower shimmering cyan-mint energy band (0 .. 4.5b)
            emitQuad(vc, mat, x0, 0.0F, z0, x1, 0.0F, z1, x1, 4.5F, z1, x0, 4.5F, z0,
                    126, 224, 214, alphaBot, 148, 128, 255, alphaMid);

            // Upper faint moonlit-violet ethereal veil (4.5 .. 14.0b) fading cleanly to alpha=0
            emitQuad(vc, mat, x0, 4.5F, z0, x1, 4.5F, z1, x1, WALL_HEIGHT, z1, x0, WALL_HEIGHT, z0,
                    148, 128, 255, alphaMid, 120, 96, 220, 0);

            // Crisp luminous ground perimeter seal ring (0.05 .. 0.42b)
            emitQuad(vc, mat, x0, 0.05F, z0, x1, 0.05F, z1, x1, 0.42F, z1, x0, 0.42F, z0,
                    145, 245, 232, 165, 145, 245, 232, 85);

            // Subtle floating upper spirit ribbon ring at Y = 6.2b
            float ribY = 6.2F + 0.35F * Mth.sin(a0 * 6.0F + time * 1.4F);
            float ribY1 = 6.2F + 0.35F * Mth.sin(a1 * 6.0F + time * 1.4F);
            emitQuad(vc, mat, x0, ribY, z0, x1, ribY1, z1, x1, ribY1 + 0.28F, z1, x0, ribY + 0.28F, z0,
                    180, 245, 255, 95, 180, 245, 255, 95);
        }

        poseStack.popPose();
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f mat,
                                 float x0, float y0, float z0,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 int rBot, int gBot, int bBot, int aBot,
                                 int rTop, int gTop, int bTop, int aTop) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        vc.addVertex(mat, x0, y0, z0).setColor(rBot, gBot, bBot, aBot).setUv(0.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x1, y1, z1).setColor(rBot, gBot, bBot, aBot).setUv(1.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x2, y2, z2).setColor(rTop, gTop, bTop, aTop).setUv(1.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x3, y3, z3).setColor(rTop, gTop, bTop, aTop).setUv(0.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
    }
}

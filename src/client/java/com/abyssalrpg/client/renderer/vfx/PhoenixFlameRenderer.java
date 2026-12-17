package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.vfx.PhoenixFlameEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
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
 * 3D Emissive Sculpted Flying Solar Phoenix & Volumetric Inferno Detonation Renderer (`PhoenixFlameEntity`):
 * - **Flight Phase:** Renders a full 3D blazing Phoenix aligned with its flight vector:
 *   streamlined body, arching neck & sharp golden beak, twin crown crest plumes,
 *   articulated 2-segment flapping multi-feather wings (`~4.4` blocks wingspan), and 3 sinuous undulating tail ribbons.
 * - **Detonation Phase (`detAge = 0..22 ticks`):** Volumetric rising 3D Solar Inferno eruption + radiating flame plumes
 *   (100% organic flame sculpture — zero flat magic circles!).
 */
public final class PhoenixFlameRenderer extends EntityRenderer<PhoenixFlameEntity> {
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    private static final class PhoenixRenderTypes extends RenderType {
        private static final RenderType OUTER = RenderType.create(
                "abyssalrpg_phoenix_flame_outer",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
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
                "abyssalrpg_phoenix_flame_core",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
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

        private PhoenixRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                   boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    public PhoenixFlameRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(PhoenixFlameEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(7.5));
    }

    @Override
    public ResourceLocation getTextureLocation(PhoenixFlameEntity entity) {
        return CinderDragonVfxRenderer.FLAME_STREAM_TEX;
    }

    @Override
    public void render(PhoenixFlameEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        float age = entity.tickCount + partialTick;
        if (entity.isDetonated()) {
            float detAge = age - entity.getDetonateTick();
            if (detAge >= 0.0F && detAge <= 22.0F) {
                renderInfernoDetonation(poseStack, buffers, detAge, age);
            }
            return;
        }

        Vec3 dir = entity.getFlightDirection();
        float horiz = (float) Math.hypot(dir.x, dir.z);
        float yawRad = horiz > 1.0E-4F ? (float) (Mth.atan2(dir.z, dir.x) - Mth.HALF_PI) : 0.0F;
        float pitchRad = (float) (-Mth.atan2(dir.y, Math.max(1.0E-4F, horiz)));

        float pop = 0.30F + 0.70F * SmoothAnimMath.easeOutCubic(Mth.clamp(age / 2.2F, 0.0F, 1.0F));
        float flapPhase = age * 0.62F;
        float bodyBob = Mth.sin(flapPhase - 0.6F) * 0.10F;

        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(-yawRad));
        poseStack.mulPose(SCRATCH_Q.rotationX(pitchRad));
        poseStack.translate(0.0F, bodyBob, 0.0F);
        poseStack.scale(pop, pop, pop);

        float scrollOuter = age * 0.38F;
        float scrollCore = age * 0.54F;
        float innerFlapDeg = Mth.sin(flapPhase) * 32.0F - 4.0F;
        float outerFlapDeg = Mth.sin(flapPhase - 0.65F) * 24.0F;
        Matrix4f bodyMat = poseStack.last().pose();

        // PASS 1 (OUTER): Draw ALL outer flame geometry before requesting CORE buffer (MC 1.21.1 BufferSource flushes on type switch!)
        VertexConsumer outer = buffers.getBuffer(PhoenixRenderTypes.OUTER);
        renderPhoenixBodyAndHead(outer, bodyMat, scrollOuter, false);
        renderPhoenixWing(poseStack, outer, +1.0F, innerFlapDeg, outerFlapDeg, scrollOuter, false);
        renderPhoenixWing(poseStack, outer, -1.0F, innerFlapDeg, outerFlapDeg, scrollOuter, false);
        renderPhoenixTail(outer, bodyMat, age, scrollOuter, false);

        // PASS 2 (CORE): Additive white-gold solar core
        VertexConsumer core = buffers.getBuffer(PhoenixRenderTypes.CORE);
        renderPhoenixBodyAndHead(core, bodyMat, scrollCore, true);
        renderPhoenixWing(poseStack, core, +1.0F, innerFlapDeg, outerFlapDeg, scrollCore, true);
        renderPhoenixWing(poseStack, core, -1.0F, innerFlapDeg, outerFlapDeg, scrollCore, true);
        renderPhoenixTail(core, bodyMat, age, scrollCore, true);

        poseStack.popPose();
    }

    private static void renderPhoenixBodyAndHead(VertexConsumer vc, Matrix4f mat, float vScroll, boolean isCore) {
        // Tapered bird fuselage from tail base (z=-0.95) through chest (z=+0.45) to sharp beak tip (z=+1.65)
        float[] z = { -0.95F, -0.45F, +0.15F, +0.65F, +1.05F, +1.35F, +1.68F };
        float[] y = { -0.02F, +0.02F, +0.05F, +0.14F, +0.28F, +0.26F, +0.19F };
        float[] w = isCore
                ? new float[] { 0.07F, 0.16F, 0.23F, 0.18F, 0.15F, 0.10F, 0.015F }
                : new float[] { 0.14F, 0.30F, 0.42F, 0.34F, 0.27F, 0.17F, 0.03F };
        float[] a = { 0.25F, 0.85F, 1.00F, 0.98F, 0.95F, 0.92F, 0.78F };

        int r = 255;
        int g = isCore ? 245 : 140;
        int b = isCore ? 175 : 28;
        float alphaBase = isCore ? 245.0F : 235.0F;

        // Draw 2 crossed planes (horizontal + vertical) for full 3D silhouette from all angles
        for (int plane = 0; plane < 2; plane++) {
            boolean vert = (plane == 1);
            for (int i = 0; i < z.length - 1; i++) {
                float v0 = z[i] * 0.55F - vScroll;
                float v1 = z[i + 1] * 0.55F - vScroll;
                int a0 = Mth.clamp((int) (alphaBase * a[i]), 0, 255);
                int a1 = Mth.clamp((int) (alphaBase * a[i + 1]), 0, 255);
                if (vert) {
                    emitQuad(vc, mat,
                            0.0F, y[i] - w[i], z[i],
                            0.0F, y[i] + w[i], z[i],
                            0.0F, y[i + 1] + w[i + 1], z[i + 1],
                            0.0F, y[i + 1] - w[i + 1], z[i + 1],
                            0.0F, v0, 1.0F, v1, r, g, b, a0, a1);
                } else {
                    emitQuad(vc, mat,
                            -w[i], y[i], z[i],
                            +w[i], y[i], z[i],
                            +w[i + 1], y[i + 1], z[i + 1],
                            -w[i + 1], y[i + 1], z[i + 1],
                            0.0F, v0, 1.0F, v1, r, g, b, a0, a1);
                }
            }
        }

        // Twin swept-back Phoenix crown crest feathers arching from head (+1.10, +0.34) backward
        float cw = isCore ? 0.055F : 0.11F;
        for (int side = -1; side <= 1; side += 2) {
            float sx = side * 0.08F;
            float sxTip = side * 0.24F;
            emitQuad(vc, mat,
                    sx, 0.30F - cw * 0.4F, 1.15F,
                    sx, 0.30F + cw * 0.8F, 1.15F,
                    sxTip, 0.62F + cw * 0.3F, 0.35F,
                    sxTip, 0.62F - cw * 0.3F, 0.35F,
                    0.0F, -vScroll, 1.0F, 0.6F - vScroll,
                    255, isCore ? 235 : 95, isCore ? 130 : 18,
                    isCore ? 225 : 210, 35);
        }
    }

    private static void renderPhoenixWing(PoseStack poseStack, VertexConsumer vc,
                                          float side, float innerFlapDeg, float outerFlapDeg,
                                          float vScroll, boolean isCore) {
        poseStack.pushPose();
        // Shoulder anchor on side of chest
        poseStack.translate(side * 0.22F, 0.10F, 0.28F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * innerFlapDeg));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * -14.0F));

        // Inner wing (5 layered primary/secondary flame feathers fanning outward & backward)
        Matrix4f innerMat = poseStack.last().pose();
        if (isCore) {
            drawWingFeathers(vc, innerMat, side, 0.0F, 1.05F, 0.34F, 0.62F, vScroll, true);
        } else {
            drawWingFeathers(vc, innerMat, side, 0.0F, 1.15F, 0.58F, 0.95F, vScroll, false);
        }

        // Articulated outer pinion wing segment (sweeping back to 2.25 blocks per side = ~4.5b wingspan!)
        poseStack.translate(side * 1.08F, 0.02F, -0.34F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * outerFlapDeg));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * -16.0F));
        Matrix4f outerMat = poseStack.last().pose();
        drawOuterPinions(vc, outerMat, side, vScroll, isCore);

        poseStack.popPose();
    }

    private static void drawWingFeathers(VertexConsumer vc, Matrix4f mat, float side,
                                         float x0, float x1, float zLead, float chord,
                                         float vScroll, boolean isCore) {
        // Main swept wing sheet (curved slightly downward at trailing edge for organic feather loft)
        int r = 255;
        int g = isCore ? 242 : 138;
        int b = isCore ? 165 : 22;
        int aLead = isCore ? 240 : 230;
        int aTrail = isCore ? 95 : 165;

        emitQuad(vc, mat,
                side * x0, +0.05F, zLead * 0.45F,
                side * x1, +0.04F, zLead * 0.15F - 0.28F,
                side * (x1 + 0.14F), -0.06F, -chord - 0.35F,
                side * x0, -0.04F, -chord * 0.78F,
                0.0F, -vScroll, 1.0F, 0.9F - vScroll,
                r, g, b, aLead, aTrail);

        // Angled 3D feather vane ribs so the wing still looks thick & fiery even edge-on
        float vaneH = isCore ? 0.09F : 0.18F;
        emitQuad(vc, mat,
                side * x0, -vaneH * 0.5F, zLead * 0.38F,
                side * x0, +vaneH, zLead * 0.38F,
                side * x1, +vaneH * 0.75F, zLead * 0.12F - 0.26F,
                side * x1, -vaneH * 0.4F, zLead * 0.12F - 0.26F,
                0.0F, -vScroll, 1.0F, 0.75F - vScroll,
                255, isCore ? 248 : 165, isCore ? 190 : 35,
                aLead, aLead);
    }

    private static void drawOuterPinions(VertexConsumer vc, Matrix4f mat, float side, float vScroll, boolean isCore) {
        // 5 distinct splayed Phoenix flame-tip pinion feathers sweeping dramatically back!
        float[] len = { 1.25F, 1.15F, 0.98F, 0.80F, 0.62F };
        float[] sweepZ = { -0.35F, -0.62F, -0.88F, -1.08F, -1.24F };
        float[] liftY = { +0.10F, +0.04F, -0.02F, -0.07F, -0.11F };
        float baseW = isCore ? 0.11F : 0.22F;

        for (int i = 0; i < len.length; i++) {
            float t = i / (float) (len.length - 1);
            float zRoot = -0.10F - t * 0.58F;
            float xTip = side * len[i];
            float zTip = zRoot + sweepZ[i];
            float yTip = liftY[i];
            int r = 255;
            int g = isCore ? (int) Mth.lerp(t, 240, 185) : (int) Mth.lerp(t, 145, 58);
            int b = isCore ? (int) Mth.lerp(t, 160, 65) : (int) Mth.lerp(t, 24, 12);

            emitQuad(vc, mat,
                    0.0F, +0.02F, zRoot + baseW * 0.55F,
                    0.0F, -0.02F, zRoot - baseW * 0.55F,
                    xTip, yTip - baseW * 0.12F, zTip - baseW * 0.14F,
                    xTip, yTip + baseW * 0.12F, zTip + baseW * 0.14F,
                    0.0F, -vScroll, 1.0F, 0.85F - vScroll,
                    r, g, b, isCore ? 235 : 225, 35);
        }
    }

    private static void renderPhoenixTail(VertexConsumer vc, Matrix4f mat,
                                          float age, float vScroll, boolean isCore) {
        // 3 sinuous tail streamers: center royal plume + left & right curved plumes
        float[] xBias = { 0.0F, -0.22F, +0.22F };
        float[] length = { 3.10F, 2.35F, 2.35F };
        float[] phaseOff = { 0.0F, 1.1F, 2.2F };
        int segs = 6;

        for (int p = 0; p < 3; p++) {
            float prevX = xBias[p] * 0.25F;
            float prevY = -0.02F;
            float prevZ = -0.82F;
            float prevW = ((p == 0) ? 0.24F : 0.17F) * (isCore ? 0.52F : 1.0F);

            for (int s = 1; s <= segs; s++) {
                float t = s / (float) segs;
                float curZ = -0.82F - t * length[p];
                float waveY = Mth.sin(age * 0.52F - t * 4.2F + phaseOff[p]) * (0.28F * t);
                float waveX = xBias[p] * (0.25F + 1.45F * t)
                        + Mth.cos(age * 0.38F - t * 3.1F + phaseOff[p]) * (0.14F * t);
                float curW = ((p == 0) ? 0.26F : 0.18F)
                        * (1.0F - 0.82F * t)
                        * (1.0F + 0.30F * Mth.sin(t * Mth.PI))
                        * (isCore ? 0.50F : 1.0F);
                float a0 = 1.0F - (s - 1) / (float) segs;
                float a1 = 1.0F - t;
                float v0 = ((s - 1) / (float) segs) * 1.4F - vScroll;
                float v1 = t * 1.4F - vScroll;

                if (isCore) {
                    emitQuad(vc, mat,
                            prevX - prevW, prevY, prevZ,
                            prevX + prevW, prevY, prevZ,
                            waveX + curW, waveY, curZ,
                            waveX - curW, waveY, curZ,
                            0.0F, v0, 1.0F, v1, 255, 240, 150,
                            (int) (235 * a0), (int) (235 * a1));
                } else {
                    int gOuter = (int) Mth.lerp(t, 150, 52);
                    emitQuad(vc, mat,
                            prevX - prevW, prevY, prevZ,
                            prevX + prevW, prevY, prevZ,
                            waveX + curW, waveY, curZ,
                            waveX - curW, waveY, curZ,
                            0.0F, v0, 1.0F, v1, 255, gOuter, 18,
                            (int) (220 * a0), (int) (220 * a1));
                    emitQuad(vc, mat,
                            prevX, prevY - prevW * 0.7F, prevZ,
                            prevX, prevY + prevW * 0.7F, prevZ,
                            waveX, waveY + curW * 0.7F, curZ,
                            waveX, waveY - curW * 0.7F, curZ,
                            0.0F, v0, 1.0F, v1, 255, gOuter, 18,
                            (int) (200 * a0), (int) (200 * a1));
                }

                prevX = waveX;
                prevY = waveY;
                prevZ = curZ;
                prevW = curW;
            }
        }
    }

    private static void renderInfernoDetonation(PoseStack poseStack, MultiBufferSource buffers,
                                                float detAge, float age) {
        float t = Mth.clamp(detAge / 22.0F, 0.0F, 1.0F);
        float expand = SmoothAnimMath.easeOutCubic(Mth.clamp(detAge / 7.5F, 0.0F, 1.0F));
        float fade = 1.0F - t * t;
        if (fade <= 0.01F) {
            return;
        }

        float scroll = age * 0.45F;
        float colH = 1.2F + 5.6F * expand;
        float colR = 1.1F + 2.6F * expand;
        float plumeLen = 1.4F + 4.4F * expand;
        float plumeW = 0.72F * (1.0F - 0.35F * t);

        poseStack.pushPose();

        // PASS 1 (OUTER): All outer fire curtains + 8 radiating flame plumes
        VertexConsumer outer = buffers.getBuffer(PhoenixRenderTypes.OUTER);
        for (int i = 0; i < 3; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 60.0F + detAge * 3.5F));
            Matrix4f m = poseStack.last().pose();
            emitQuad(outer, m,
                    -colR, -0.2F, 0.0F,
                    +colR, -0.2F, 0.0F,
                    +colR * 0.55F, colH, 0.0F,
                    -colR * 0.55F, colH, 0.0F,
                    0.0F, -scroll, 1.0F, 1.3F - scroll,
                    255, 118, 22, (int) (220 * fade), (int) (45 * fade));
            poseStack.popPose();
        }
        for (int i = 0; i < 8; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 45.0F + 12.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-26.0F - (i % 2) * 14.0F));
            Matrix4f m = poseStack.last().pose();
            emitQuad(outer, m,
                    -plumeW, 0.1F, 0.35F,
                    +plumeW, 0.1F, 0.35F,
                    +plumeW * 0.22F, 0.65F, plumeLen,
                    -plumeW * 0.22F, 0.65F, plumeLen,
                    0.0F, -scroll, 1.0F, 1.0F - scroll,
                    255, 92, 18, (int) (215 * fade), 20);
            poseStack.popPose();
        }

        // PASS 2 (CORE): All additive white-gold solar fire cores
        VertexConsumer core = buffers.getBuffer(PhoenixRenderTypes.CORE);
        for (int i = 0; i < 3; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 60.0F + detAge * 3.5F));
            Matrix4f m = poseStack.last().pose();
            emitQuad(core, m,
                    -colR * 0.58F, 0.0F, 0.0F,
                    +colR * 0.58F, 0.0F, 0.0F,
                    +colR * 0.25F, colH * 0.85F, 0.0F,
                    -colR * 0.25F, colH * 0.85F, 0.0F,
                    0.0F, -scroll * 1.3F, 1.0F, 1.1F - scroll * 1.3F,
                    255, 242, 165, (int) (245 * fade), (int) (35 * fade));
            poseStack.popPose();
        }
        for (int i = 0; i < 8; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 45.0F + 12.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-26.0F - (i % 2) * 14.0F));
            Matrix4f m = poseStack.last().pose();
            emitQuad(core, m,
                    -plumeW * 0.48F, 0.12F, 0.35F,
                    +plumeW * 0.48F, 0.12F, 0.35F,
                    +plumeW * 0.12F, 0.52F, plumeLen * 0.82F,
                    -plumeW * 0.12F, 0.52F, plumeLen * 0.82F,
                    0.0F, -scroll * 1.2F, 1.0F, 0.9F - scroll * 1.2F,
                    255, 236, 145, (int) (235 * fade), 15);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f m,
                                 float x0, float y0, float z0,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 float u0, float v0, float u1, float v1,
                                 int r, int g, int b, int aStart, int aEnd) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, aStart).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, aStart).setUv(u1, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, aEnd).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, aEnd).setUv(u0, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
    }
}

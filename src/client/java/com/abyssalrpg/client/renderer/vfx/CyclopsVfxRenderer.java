package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.network.CyclopsVfxPayload;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX Additive 24-Segment tối giản sắc nét màu cam đỏ cho Mini-Boss Cyclops Warden:
 * - 100% hòa trộn cộng sáng (`ADDITIVE_TRANSPARENCY` + `RENDERTYPE_EYES_SHADER`), 1 VertexConsumer mỗi pass -> 0 crash, 0 khói mù!
 * - Vòng phép 2D kiểu Fairy Tail cam đỏ (`cyclops_magic_outer/inner.png`), vệt vung mảnh (`nightmare_slash_ribbon.png`),
 *   vòng sóng phẳng 24 cạnh, 5 mũi gai đá nhọn 6 cạnh, lồng giam Hắc Ngục (`cyclops_prison_bars.png`),
 *   và vệt sóng đất cường hóa Cuồng Nộ Khổng Lồ!
 */
public final class CyclopsVfxRenderer {
    public static final ResourceLocation MAGIC_OUTER_TEX  = AbyssalRpgMod.id("textures/vfx/cyclops_magic_outer.png");
    public static final ResourceLocation MAGIC_INNER_TEX  = AbyssalRpgMod.id("textures/vfx/cyclops_magic_inner.png");
    public static final ResourceLocation PRISON_BARS_TEX  = AbyssalRpgMod.id("textures/vfx/cyclops_prison_bars.png");
    public static final ResourceLocation SLASH_RIBBON_TEX = AbyssalRpgMod.id("textures/vfx/nightmare_slash_ribbon.png");
    public static final ResourceLocation RING_SOFT_TEX    = AbyssalRpgMod.id("textures/vfx/leviathan_ring_soft.png");

    // Bảng màu Cam Đỏ Khổng Lồ Giam Tù
    private static final int ORANGERED_R = 255, ORANGERED_G = 62,  ORANGERED_B = 18;  // #FF3E12
    private static final int AMBER_R     = 255, AMBER_G     = 134, AMBER_B     = 28;  // #FF861C
    private static final int CORE_R      = 255, CORE_G      = 236, CORE_B      = 188; // #FFECBC
    private static final int STONE_R     = 235, STONE_G     = 96,  STONE_B     = 34;  // Gai đá rực lửa cam đỏ

    private static final int SEG_24 = 24;
    private static final int SEG_12 = 12;

    private static final class CycRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER  = createAdditive("abyssalrpg_cyc_add_magic_outer",  MAGIC_OUTER_TEX,  1536);
        private static final RenderType MAGIC_INNER  = createAdditive("abyssalrpg_cyc_add_magic_inner",  MAGIC_INNER_TEX,  1536);
        private static final RenderType PRISON_BARS  = createAdditive("abyssalrpg_cyc_add_prison_bars",  PRISON_BARS_TEX,  1536);
        private static final RenderType SLASH_RIBBON = createAdditive("abyssalrpg_cyc_add_slash_ribbon", SLASH_RIBBON_TEX, 2048);
        private static final RenderType RING_SOFT    = createAdditive("abyssalrpg_cyc_add_ring_soft",    RING_SOFT_TEX,    1024);
        private static final RenderType BEAM_SMOOTH  = createAdditive("abyssalrpg_cyc_add_beam_smooth",  VfxRenderHelper.BEAM_TEX, 1536);

        private static RenderType createAdditive(String name, ResourceLocation tex, int buf) {
            return RenderType.create(
                    name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, buf, false, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_EYES_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, true, false))
                            .setTransparencyState(ADDITIVE_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setOverlayState(OVERLAY)
                            .setLightmapState(LIGHTMAP)
                            .createCompositeState(false));
        }

        private CycRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                               boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class FlatCircle {
        final double x, y, z;
        final float startR, endR, spinSpeed;
        final long startTick;
        final float expandTicks, durationTicks;
        FlatCircle(double x, double y, double z, float startR, float endR, float spinSpeed,
                   long startTick, float expandTicks, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.startR = startR; this.endR = endR; this.spinSpeed = spinSpeed;
            this.startTick = startTick; this.expandTicks = expandTicks; this.durationTicks = durationTicks;
        }
    }

    private static final class VerticalCircle {
        final double x, y, z;
        final float yawDeg, radius;
        final long startTick;
        final float durationTicks;
        VerticalCircle(double x, double y, double z, float yawDeg, float radius, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z; this.yawDeg = yawDeg; this.radius = radius;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class ShockRing {
        final double x, y, z;
        final float startR, endR, bandWidth, bandHeight;
        final boolean vertical;
        final float yawDeg;
        final long startTick;
        final float durationTicks;
        ShockRing(double x, double y, double z, float startR, float endR, float bandWidth, float bandHeight,
                  boolean vertical, float yawDeg, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.startR = startR; this.endR = endR; this.bandWidth = bandWidth; this.bandHeight = bandHeight;
            this.vertical = vertical; this.yawDeg = yawDeg;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class SwingArc {
        final double x, y, z;
        final float yawDeg, rollDeg, innerR, outerR, startDeg, endDeg;
        final long startTick;
        final float durationTicks;
        SwingArc(double x, double y, double z, float yawDeg, float rollDeg, float innerR, float outerR,
                 float startDeg, float endDeg, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.rollDeg = rollDeg;
            this.innerR = innerR; this.outerR = outerR;
            this.startDeg = startDeg; this.endDeg = endDeg;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class StoneSpike {
        final double x, y, z;
        final float baseRadius, maxHeight, yawDeg;
        final long startTick;
        final float durationTicks;
        StoneSpike(double x, double y, double z, float baseRadius, float maxHeight, float yawDeg,
                   long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.baseRadius = baseRadius; this.maxHeight = maxHeight; this.yawDeg = yawDeg;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class PrisonCage {
        final double x, y, z;
        final float radius, height;
        final long startTick;
        final float durationTicks;
        PrisonCage(double x, double y, double z, float radius, float height, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.radius = radius; this.height = height;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class GroundWave {
        final double startX, startY, startZ;
        final double dirX, dirZ;
        final float totalDist, halfWidth, height;
        final long startTick;
        final float durationTicks;
        GroundWave(double startX, double startY, double startZ, double dirX, double dirZ,
                   float totalDist, float halfWidth, float height, long startTick, float durationTicks) {
            this.startX = startX; this.startY = startY; this.startZ = startZ;
            this.dirX = dirX; this.dirZ = dirZ;
            this.totalDist = totalDist; this.halfWidth = halfWidth; this.height = height;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final List<FlatCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<VerticalCircle> VERT_CIRCLES = new ArrayList<>();
    private static final List<ShockRing> RINGS = new ArrayList<>();
    private static final List<SwingArc> ARCS = new ArrayList<>();
    private static final List<StoneSpike> SPIKES = new ArrayList<>();
    private static final List<PrisonCage> CAGES = new ArrayList<>();
    private static final List<GroundWave> WAVES = new ArrayList<>();

    private CyclopsVfxRenderer() {}

    public static void handlePayload(ClientLevel level, CyclopsVfxPayload p, long clientTick) {
        Vec3 hDir = new Vec3(p.dirX(), 0.0, p.dirZ());
        if (hDir.lengthSqr() < 1e-4) hDir = new Vec3(0.0, 0.0, 1.0);
        else hDir = hDir.normalize();
        float yawDeg = (float) Math.toDegrees(Math.atan2(hDir.x, hDir.z));
        float r = Math.max(1.0f, p.radius());

        switch (p.kind()) {
            case CyclopsVfxPayload.KIND_SLASH_ARC -> {
                int mode = p.aux();
                if (mode == 0) {
                    // Hit 1: Hoành tảo chùy gai ngang (vệt vung mảnh)
                    ARCS.add(new SwingArc(p.x(), p.y(), p.z(), yawDeg, 0f, r * 0.56f, r * 1.02f, -88f, 88f, clientTick, 8f));
                } else if (mode == 1) {
                    // Hit 2: Đấm móc tay trái chéo hất lên
                    ARCS.add(new SwingArc(p.x(), p.y(), p.z(), yawDeg, 58f, r * 0.50f, r * 0.96f, -72f, 68f, clientTick, 8f));
                } else {
                    // Hit 3: Đập chùy dọc từ trên xuống
                    ARCS.add(new SwingArc(p.x(), p.y() + 0.6, p.z(), yawDeg, 90f, r * 0.52f, r * 1.04f, -70f, 55f, clientTick, 9f));
                }
            }
            case CyclopsVfxPayload.KIND_FLAT_SHOCKWAVE -> {
                float dur = Math.max(8f, p.aux());
                RINGS.add(new ShockRing(p.x(), p.y() + 0.12, p.z(),
                        0.8f, r, Math.max(0.75f, r * 0.15f), 0.25f, false, 0f, clientTick, dur));
            }
            case CyclopsVfxPayload.KIND_SHOULDER_IMPACT -> {
                float dur = Math.max(8f, p.aux());
                RINGS.add(new ShockRing(p.x(), p.y(), p.z(),
                        0.6f, r, 0.7f, 0.3f, true, yawDeg, clientTick, dur));
            }
            case CyclopsVfxPayload.KIND_FAIRY_CIRCLE -> {
                float dur = Math.max(10f, p.aux());
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y() + 0.10, p.z(), r * 0.28f, r, 3.8f, clientTick, 5f, dur));
            }
            case CyclopsVfxPayload.KIND_VERTICAL_GUARD -> {
                float dur = Math.max(10f, p.aux());
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, r, clientTick, dur));
            }
            case CyclopsVfxPayload.KIND_STONE_SPIKE -> {
                float dur = Math.max(14f, p.aux());
                // Vòng phép 2D cam đỏ nhỏ dưới chân + mũi gai đá nhọn 6 cạnh trồi mạnh lên!
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y() + 0.08, p.z(), 0.6f, r, 5.0f, clientTick, 3f, dur));
                SPIKES.add(new StoneSpike(p.x(), p.y(), p.z(), r * 0.42f, 4.4f, level.random.nextFloat() * 60f, clientTick, dur));
                RINGS.add(new ShockRing(p.x(), p.y() + 0.12, p.z(), 0.4f, r * 1.4f, 0.45f, 0.20f, false, 0f, clientTick, 10f));
            }
            case CyclopsVfxPayload.KIND_DARK_PRISON -> {
                float dur = Math.max(20f, p.aux());
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y() + 0.10, p.z(), r * 0.5f, r, -3.2f, clientTick, 4f, dur));
                CAGES.add(new PrisonCage(p.x(), p.y(), p.z(), r * 0.85f, 3.6f, clientTick, dur));
                RINGS.add(new ShockRing(p.x(), p.y() + 0.14, p.z(), 0.6f, r * 1.3f, 0.6f, 0.28f, false, 0f, clientTick, 12f));
            }
            case CyclopsVfxPayload.KIND_RAMPAGE_ROAR -> {
                float dur = Math.max(18f, p.aux());
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y() + 0.12, p.z(), 1.8f, r, 4.5f, clientTick, 6f, dur));
                RINGS.add(new ShockRing(p.x(), p.y() + 0.18, p.z(), 1.0f, r * 1.15f, 1.35f, 0.50f, false, 0f, clientTick, 16f));
            }
            case CyclopsVfxPayload.KIND_GROUND_WAVE -> {
                float dur = Math.max(8f, p.aux());
                WAVES.add(new GroundWave(p.x(), p.y(), p.z(), hDir.x, hDir.z, r, 2.4f, 1.8f, clientTick, dur));
            }
            case CyclopsVfxPayload.KIND_GUARD_COUNTER_FLASH -> {
                float dur = Math.max(8f, p.aux());
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, r, clientTick, dur));
                RINGS.add(new ShockRing(p.x(), p.y(), p.z(), 0.5f, r * 1.3f, 0.65f, 0.25f, true, yawDeg, clientTick, dur));
            }
            default -> {}
        }
    }

    public static void renderAll(WorldRenderContext context, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && VERT_CIRCLES.isEmpty() && RINGS.isEmpty()
                && ARCS.isEmpty() && SPIKES.isEmpty() && CAGES.isEmpty() && WAVES.isEmpty()) {
            return;
        }
        MultiBufferSource consumers = context.consumers();
        PoseStack ps = context.matrixStack();
        Camera camera = context.camera();
        if (consumers == null || ps == null || camera == null) return;

        float pt = context.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = clientTick + pt;
        Vec3 cam = camera.getPosition();

        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        renderFlatCircles(ps, consumers, now);
        renderVerticalCircles(ps, consumers, now);
        renderRings(ps, consumers, now);
        renderArcs(ps, consumers, now);
        renderStoneSpikes(ps, consumers, now);
        renderPrisonCages(ps, consumers, now);
        renderGroundWaves(ps, consumers, now);

        ps.popPose();
    }

    // 1 VertexConsumer mỗi pass -> tuyệt đối 0 lỗi "Not building!"
    private static void renderFlatCircles(PoseStack ps, MultiBufferSource buf, double now) {
        if (FLAT_CIRCLES.isEmpty()) return;
        FLAT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (FLAT_CIRCLES.isEmpty()) return;

        VertexConsumer outerVc = buf.getBuffer(CycRenderTypes.MAGIC_OUTER);
        for (FlatCircle c : FLAT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float eT = Mth.clamp(age / Math.max(1f, c.expandTicks), 0f, 1f);
            float rad = Mth.lerp(1f - (1f - eT) * (1f - eT), c.startR, c.endR);
            float fade = t < 0.12f ? (t / 0.12f) : (t > 0.78f ? (1f - t) / 0.22f : 1f);
            ps.pushPose();
            ps.translate(c.x, c.y, c.z);
            ps.mulPose(Axis.YP.rotationDegrees(age * c.spinSpeed));
            emitHorizontalQuad(outerVc, ps.last().pose(), rad, ORANGERED_R, ORANGERED_G, ORANGERED_B, fade * 0.92f);
            ps.popPose();
        }

        VertexConsumer innerVc = buf.getBuffer(CycRenderTypes.MAGIC_INNER);
        for (FlatCircle c : FLAT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float eT = Mth.clamp(age / Math.max(1f, c.expandTicks), 0f, 1f);
            float rad = Mth.lerp(1f - (1f - eT) * (1f - eT), c.startR, c.endR);
            float fade = t < 0.12f ? (t / 0.12f) : (t > 0.78f ? (1f - t) / 0.22f : 1f);
            ps.pushPose();
            ps.translate(c.x, c.y + 0.03, c.z);
            ps.mulPose(Axis.YP.rotationDegrees(-age * c.spinSpeed * 1.45f));
            emitHorizontalQuad(innerVc, ps.last().pose(), rad * 0.76f, AMBER_R, AMBER_G, AMBER_B, fade * 0.96f);
            ps.popPose();
        }
    }

    private static void renderVerticalCircles(PoseStack ps, MultiBufferSource buf, double now) {
        if (VERT_CIRCLES.isEmpty()) return;
        VERT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (VERT_CIRCLES.isEmpty()) return;

        VertexConsumer outerVc = buf.getBuffer(CycRenderTypes.MAGIC_OUTER);
        for (VerticalCircle c : VERT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float fade = t < 0.15f ? (t / 0.15f) : (t > 0.75f ? (1f - t) / 0.25f : 1f);
            ps.pushPose();
            ps.translate(c.x, c.y, c.z);
            ps.mulPose(Axis.YP.rotationDegrees(c.yawDeg));
            ps.mulPose(Axis.ZP.rotationDegrees(age * 6.0f));
            emitVerticalQuad(outerVc, ps.last().pose(), c.radius, ORANGERED_R, ORANGERED_G, ORANGERED_B, fade * 0.92f);
            ps.popPose();
        }

        VertexConsumer innerVc = buf.getBuffer(CycRenderTypes.MAGIC_INNER);
        for (VerticalCircle c : VERT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float fade = t < 0.15f ? (t / 0.15f) : (t > 0.75f ? (1f - t) / 0.25f : 1f);
            ps.pushPose();
            ps.translate(c.x, c.y, c.z);
            ps.mulPose(Axis.YP.rotationDegrees(c.yawDeg));
            ps.translate(0.0, 0.0, 0.04);
            ps.mulPose(Axis.ZP.rotationDegrees(-age * 9.0f));
            emitVerticalQuad(innerVc, ps.last().pose(), c.radius * 0.74f, CORE_R, CORE_G, CORE_B, fade * 0.95f);
            ps.popPose();
        }
    }

    private static void renderRings(PoseStack ps, MultiBufferSource buf, double now) {
        if (RINGS.isEmpty()) return;
        RINGS.removeIf(r -> (now - r.startTick) >= r.durationTicks);
        if (RINGS.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.RING_SOFT);
        for (ShockRing r : RINGS) {
            float age = (float) (now - r.startTick);
            float t = Mth.clamp(age / Math.max(1f, r.durationTicks), 0f, 1f);
            float outerR = Mth.lerp(1f - (1f - t) * (1f - t), r.startR, r.endR);
            float innerR = Math.max(0.15f, outerR - r.bandWidth);
            float fade = (1f - t) * (1f - t * 0.35f);

            ps.pushPose();
            ps.translate(r.x, r.y, r.z);
            if (r.vertical) {
                ps.mulPose(Axis.YP.rotationDegrees(r.yawDeg));
                ps.mulPose(Axis.XP.rotationDegrees(90f));
            }
            Matrix4f mat = ps.last().pose();
            int or = Math.round(ORANGERED_R * fade), og = Math.round(ORANGERED_G * fade), ob = Math.round(ORANGERED_B * fade);
            int ir = Math.round(CORE_R * fade), ig = Math.round(CORE_G * fade), ib = Math.round(CORE_B * fade);

            for (int i = 0; i < SEG_24; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / SEG_24);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / SEG_24);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                float u0 = (float) i / SEG_24, u1 = (float) (i + 1) / SEG_24;

                vtx(vc, mat, c0 * innerR, 0f, s0 * innerR, u0, 0f, ir, ig, ib, 255);
                vtx(vc, mat, c1 * innerR, 0f, s1 * innerR, u1, 0f, ir, ig, ib, 255);
                vtx(vc, mat, c1 * outerR, 0f, s1 * outerR, u1, 1f, or, og, ob, 255);
                vtx(vc, mat, c0 * outerR, 0f, s0 * outerR, u0, 1f, or, og, ob, 255);
            }
            ps.popPose();
        }
    }

    private static void renderArcs(PoseStack ps, MultiBufferSource buf, double now) {
        if (ARCS.isEmpty()) return;
        ARCS.removeIf(a -> (now - a.startTick) >= a.durationTicks);
        if (ARCS.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.SLASH_RIBBON);
        for (SwingArc s : ARCS) {
            float age = (float) (now - s.startTick);
            float t = Mth.clamp(age / Math.max(1f, s.durationTicks), 0f, 1f);
            float fade = t < 0.15f ? (t / 0.15f) : (1f - (t - 0.15f) / 0.85f);
            float grow = 0.88f + 0.14f * t;

            ps.pushPose();
            ps.translate(s.x, s.y, s.z);
            ps.mulPose(Axis.YP.rotationDegrees(s.yawDeg));
            ps.mulPose(Axis.ZP.rotationDegrees(s.rollDeg));
            Matrix4f mat = ps.last().pose();

            int br = Math.round(ORANGERED_R * fade), bg = Math.round(ORANGERED_G * fade), bb = Math.round(ORANGERED_B * fade);
            int cr = Math.round(CORE_R * fade), cg = Math.round(CORE_G * fade), cb = Math.round(CORE_B * fade);
            float inR = s.innerR * grow, outR = s.outerR * grow;

            for (int i = 0; i < SEG_24; i++) {
                float u0 = (float) i / SEG_24, u1 = (float) (i + 1) / SEG_24;
                float a0 = (float) Math.toRadians(Mth.lerp(u0, s.startDeg, s.endDeg));
                float a1 = (float) Math.toRadians(Mth.lerp(u1, s.startDeg, s.endDeg));
                float x0 = Mth.sin(a0), z0 = Mth.cos(a0);
                float x1 = Mth.sin(a1), z1 = Mth.cos(a1);

                vtx(vc, mat, x0 * inR, 0f, z0 * inR, u0, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1 * inR, 0f, z1 * inR, u1, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1 * outR, 0f, z1 * outR, u1, 1f, cr, cg, cb, 255);
                vtx(vc, mat, x0 * outR, 0f, z0 * outR, u0, 1f, cr, cg, cb, 255);
            }
            ps.popPose();
        }
    }

    /** 5 mũi gai đá nhọn 6 cạnh thuôn nhọn cho Địa Chấn Thiết Chùy. */
    private static void renderStoneSpikes(PoseStack ps, MultiBufferSource buf, double now) {
        if (SPIKES.isEmpty()) return;
        SPIKES.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        if (SPIKES.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.BEAM_SMOOTH);
        for (StoneSpike sp : SPIKES) {
            float age = (float) (now - sp.startTick);
            float t = Mth.clamp(age / Math.max(1f, sp.durationTicks), 0f, 1f);
            float rise = age < 3.5f ? (1f - (1f - age / 3.5f) * (1f - age / 3.5f)) : (t > 0.72f ? (1f - t) / 0.28f : 1f);
            float h = sp.maxHeight * Mth.clamp(rise, 0.05f, 1f);
            float fade = t > 0.72f ? Mth.clamp((1f - t) / 0.28f, 0f, 1f) : 1f;

            ps.pushPose();
            ps.translate(sp.x, sp.y, sp.z);
            ps.mulPose(Axis.YP.rotationDegrees(sp.yawDeg));
            Matrix4f mat = ps.last().pose();

            int br = Math.round(STONE_R * fade), bg = Math.round(STONE_G * fade), bb = Math.round(STONE_B * fade);
            int tr = Math.round(CORE_R * fade), tg = Math.round(CORE_G * fade), tb = Math.round(CORE_B * fade);

            // Gai đá 6 cạnh thuôn nhọn rực viền cam đỏ!
            for (int i = 0; i < 6; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / 6.0);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / 6.0);
                float x0 = Mth.cos(a0) * sp.baseRadius, z0 = Mth.sin(a0) * sp.baseRadius;
                float x1 = Mth.cos(a1) * sp.baseRadius, z1 = Mth.sin(a1) * sp.baseRadius;

                vtx(vc, mat, x0, 0f, z0, 0f, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1, 0f, z1, 1f, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1 * 0.06f, h, z1 * 0.06f, 1f, 1f, tr, tg, tb, 255);
                vtx(vc, mat, x0 * 0.06f, h, z0 * 0.06f, 0f, 1f, tr, tg, tb, 255);
            }
            ps.popPose();
        }
    }

    /** Lồng song sắt năng lượng cam đỏ bao quanh mục tiêu trong 2.0s (Hắc Ngục Triệu Hồi). */
    private static void renderPrisonCages(PoseStack ps, MultiBufferSource buf, double now) {
        if (CAGES.isEmpty()) return;
        CAGES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (CAGES.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.PRISON_BARS);
        for (PrisonCage c : CAGES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float snap = Mth.clamp(age / 3.0f, 0f, 1f);
            float curH = c.height * (1f - (1f - snap) * (1f - snap));
            float fade = t > 0.80f ? Mth.clamp((1f - t) / 0.20f, 0f, 1f) : 1f;

            ps.pushPose();
            ps.translate(c.x, c.y, c.z);
            Matrix4f mat = ps.last().pose();
            int r = Math.round(ORANGERED_R * fade), g = Math.round(ORANGERED_G * fade), b = Math.round(ORANGERED_B * fade);
            int tr = Math.round(AMBER_R * fade), tg = Math.round(AMBER_G * fade), tb = Math.round(AMBER_B * fade);

            for (int i = 0; i < SEG_12; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / SEG_12);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / SEG_12);
                float x0 = Mth.cos(a0) * c.radius, z0 = Mth.sin(a0) * c.radius;
                float x1 = Mth.cos(a1) * c.radius, z1 = Mth.sin(a1) * c.radius;
                float u0 = (float) i / 3.0f, u1 = (float) (i + 1) / 3.0f;

                vtx(vc, mat, x0, 0f, z0, u0, 1f, r, g, b, 255);
                vtx(vc, mat, x1, 0f, z1, u1, 1f, r, g, b, 255);
                vtx(vc, mat, x1, curH, z1, u1, 0f, tr, tg, tb, 255);
                vtx(vc, mat, x0, curH, z0, u0, 0f, tr, tg, tb, 255);
            }
            ps.popPose();
        }
    }

    /** Vệt sóng đất cam đỏ phóng tới trước từ đòn đánh thường cường hóa trong Cuồng Nộ Khổng Lồ! */
    private static void renderGroundWaves(PoseStack ps, MultiBufferSource buf, double now) {
        if (WAVES.isEmpty()) return;
        WAVES.removeIf(w -> (now - w.startTick) >= w.durationTicks);
        if (WAVES.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.SLASH_RIBBON);
        for (GroundWave w : WAVES) {
            float age = (float) (now - w.startTick);
            float t = Mth.clamp(age / Math.max(1f, w.durationTicks), 0f, 1f);
            float dist = w.totalDist * t;
            double wx = w.startX + w.dirX * dist;
            double wz = w.startZ + w.dirZ * dist;
            float fade = t < 0.12f ? (t / 0.12f) : (t > 0.72f ? (1f - t) / 0.28f : 1f);
            float yawDeg = (float) Math.toDegrees(Math.atan2(w.dirX, w.dirZ));

            ps.pushPose();
            ps.translate(wx, w.startY, wz);
            ps.mulPose(Axis.YP.rotationDegrees(yawDeg));
            Matrix4f mat = ps.last().pose();

            int br = Math.round(ORANGERED_R * fade), bg = Math.round(ORANGERED_G * fade), bb = Math.round(ORANGERED_B * fade);
            int cr = Math.round(CORE_R * fade), cg = Math.round(CORE_G * fade), cb = Math.round(CORE_B * fade);

            for (int i = 0; i < 12; i++) {
                float u0 = i / 12f, u1 = (i + 1) / 12f;
                float a0 = (float) Math.toRadians(Mth.lerp(u0, -72f, 72f));
                float a1 = (float) Math.toRadians(Mth.lerp(u1, -72f, 72f));
                float x0 = Mth.sin(a0) * w.halfWidth, z0 = Mth.cos(a0) * 1.4f;
                float x1 = Mth.sin(a1) * w.halfWidth, z1 = Mth.cos(a1) * 1.4f;
                float h0 = Mth.cos(a0) * w.height, h1 = Mth.cos(a1) * w.height;

                vtx(vc, mat, x0, 0f, z0 - 0.8f, u0, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1, 0f, z1 - 0.8f, u1, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1, h1, z1 + 0.6f, u1, 1f, cr, cg, cb, 255);
                vtx(vc, mat, x0, h0, z0 + 0.6f, u0, 1f, cr, cg, cb, 255);
            }
            ps.popPose();
        }
    }

    private static void emitHorizontalQuad(VertexConsumer vc, Matrix4f mat, float r, int cr, int cg, int cb, float fade) {
        int rr = Math.round(cr * fade), gg = Math.round(cg * fade), bb = Math.round(cb * fade);
        vtx(vc, mat, -r, 0f, -r, 0f, 0f, rr, gg, bb, 255);
        vtx(vc, mat, -r, 0f, r, 0f, 1f, rr, gg, bb, 255);
        vtx(vc, mat, r, 0f, r, 1f, 1f, rr, gg, bb, 255);
        vtx(vc, mat, r, 0f, -r, 1f, 0f, rr, gg, bb, 255);
    }

    private static void emitVerticalQuad(VertexConsumer vc, Matrix4f mat, float r, int cr, int cg, int cb, float fade) {
        int rr = Math.round(cr * fade), gg = Math.round(cg * fade), bb = Math.round(cb * fade);
        vtx(vc, mat, -r, -r, 0f, 0f, 1f, rr, gg, bb, 255);
        vtx(vc, mat, r, -r, 0f, 1f, 1f, rr, gg, bb, 255);
        vtx(vc, mat, r, r, 0f, 1f, 0f, rr, gg, bb, 255);
        vtx(vc, mat, -r, r, 0f, 0f, 0f, rr, gg, bb, 255);
    }

    private static void vtx(VertexConsumer vc, Matrix4f mat, float x, float y, float z,
                            float u, float v, int r, int g, int b, int a) {
        vc.addVertex(mat, x, y, z)
                .setColor(Mth.clamp(r, 0, 255), Mth.clamp(g, 0, 255), Mth.clamp(b, 0, 255), Mth.clamp(a, 0, 255))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0f, 1f, 0f);
    }
}

package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.network.CyclopsVfxPayload;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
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
import org.joml.Quaternionf;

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
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final float HALF_PI_RAD = 90.0F * Mth.DEG_TO_RAD;

    private CyclopsVfxRenderer() {}

    public static void clear() {
        FLAT_CIRCLES.clear();
        VERT_CIRCLES.clear();
        RINGS.clear();
        ARCS.clear();
        SPIKES.clear();
        CAGES.clear();
        WAVES.clear();
    }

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
        double now = SmoothAnimMath.exactTime(clientTick, pt);
        Vec3 cam = camera.getPosition();

        renderFlatCircles(ps, consumers, camera, cam, now);
        renderVerticalCircles(ps, consumers, camera, cam, now);
        renderRings(ps, consumers, camera, cam, now);
        renderArcs(ps, consumers, camera, cam, now);
        renderStoneSpikes(ps, consumers, camera, cam, now);
        renderPrisonCages(ps, consumers, camera, cam, now);
        renderGroundWaves(ps, consumers, camera, cam, now);
    }

    // 1 VertexConsumer mỗi pass -> tuyệt đối 0 lỗi "Not building!"
    private static void renderFlatCircles(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (FLAT_CIRCLES.isEmpty()) return;
        FLAT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (FLAT_CIRCLES.isEmpty()) return;

        VertexConsumer outerVc = buf.getBuffer(CycRenderTypes.MAGIC_OUTER);
        for (FlatCircle c : FLAT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, Math.max(c.startR, c.endR) + 1.0, 112.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float eT = Mth.clamp(age / Math.max(1f, c.expandTicks), 0f, 1f);
            float rad = Mth.lerp(SmoothAnimMath.easeOutQuad(eT), c.startR, c.endR);
            float fade = SmoothAnimMath.envelope(t, 0.12f, 0.22f);
            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(age * c.spinSpeed * Mth.DEG_TO_RAD));
            emitHorizontalQuad(outerVc, ps.last().pose(), rad, ORANGERED_R, ORANGERED_G, ORANGERED_B, fade * 0.92f);
            ps.popPose();
        }

        VertexConsumer innerVc = buf.getBuffer(CycRenderTypes.MAGIC_INNER);
        for (FlatCircle c : FLAT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, Math.max(c.startR, c.endR) + 1.0, 112.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float eT = Mth.clamp(age / Math.max(1f, c.expandTicks), 0f, 1f);
            float rad = Mth.lerp(SmoothAnimMath.easeOutQuad(eT), c.startR, c.endR);
            float fade = SmoothAnimMath.envelope(t, 0.12f, 0.22f);
            ps.pushPose();
            ps.translate(c.x - cam.x, c.y + 0.03 - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-age * c.spinSpeed * 1.45f * Mth.DEG_TO_RAD));
            emitHorizontalQuad(innerVc, ps.last().pose(), rad * 0.76f, AMBER_R, AMBER_G, AMBER_B, fade * 0.96f);
            ps.popPose();
        }
    }

    private static void renderVerticalCircles(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (VERT_CIRCLES.isEmpty()) return;
        VERT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (VERT_CIRCLES.isEmpty()) return;

        VertexConsumer outerVc = buf.getBuffer(CycRenderTypes.MAGIC_OUTER);
        for (VerticalCircle c : VERT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, c.radius + 1.0, 108.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float fade = SmoothAnimMath.envelope(t, 0.15f, 0.25f);
            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(c.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(age * (6.0f * Mth.DEG_TO_RAD)));
            emitVerticalQuad(outerVc, ps.last().pose(), c.radius, ORANGERED_R, ORANGERED_G, ORANGERED_B, fade * 0.92f);
            ps.popPose();
        }

        VertexConsumer innerVc = buf.getBuffer(CycRenderTypes.MAGIC_INNER);
        for (VerticalCircle c : VERT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, c.radius + 1.0, 108.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float fade = SmoothAnimMath.envelope(t, 0.15f, 0.25f);
            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(c.yawDeg * Mth.DEG_TO_RAD));
            ps.translate(0.0, 0.0, 0.04);
            ps.mulPose(SCRATCH_Q.rotationZ(-age * (9.0f * Mth.DEG_TO_RAD)));
            emitVerticalQuad(innerVc, ps.last().pose(), c.radius * 0.74f, CORE_R, CORE_G, CORE_B, fade * 0.95f);
            ps.popPose();
        }
    }

    private static void renderRings(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (RINGS.isEmpty()) return;
        RINGS.removeIf(r -> (now - r.startTick) >= r.durationTicks);
        if (RINGS.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.RING_SOFT);
        for (ShockRing r : RINGS) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, r.x, r.y, r.z, Math.max(r.startR, r.endR) + 1.2, 108.0)) continue;
            float age = (float) (now - r.startTick);
            float t = Mth.clamp(age / Math.max(1f, r.durationTicks), 0f, 1f);
            float outerR = Mth.lerp(SmoothAnimMath.easeOutQuad(t), r.startR, r.endR);
            float innerR = Math.max(0.15f, outerR - r.bandWidth);
            float fade = (1f - t) * (1f - t * 0.35f);

            ps.pushPose();
            ps.translate(r.x - cam.x, r.y - cam.y, r.z - cam.z);
            if (r.vertical) {
                ps.mulPose(SCRATCH_Q.rotationY(r.yawDeg * Mth.DEG_TO_RAD));
                ps.mulPose(SCRATCH_Q.rotationX(HALF_PI_RAD));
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

    private static void renderArcs(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (ARCS.isEmpty()) return;
        ARCS.removeIf(a -> (now - a.startTick) >= a.durationTicks);
        if (ARCS.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.SLASH_RIBBON);
        for (SwingArc s : ARCS) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, s.x, s.y, s.z, s.outerR + 1.5, 96.0)) continue;
            float age = (float) (now - s.startTick);
            float t = Mth.clamp(age / Math.max(1f, s.durationTicks), 0f, 1f);
            float fade = t < 0.15f ? (t / 0.15f) : (1f - (t - 0.15f) / 0.85f);
            float grow = 0.88f + 0.14f * t;

            ps.pushPose();
            ps.translate(s.x - cam.x, s.y - cam.y, s.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(s.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));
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
    private static void renderStoneSpikes(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (SPIKES.isEmpty()) return;
        SPIKES.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        if (SPIKES.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.BEAM_SMOOTH);
        for (StoneSpike sp : SPIKES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, sp.x, sp.y + sp.maxHeight * 0.5, sp.z, sp.maxHeight * 0.6 + sp.baseRadius + 1.0, 108.0)) continue;
            float age = (float) (now - sp.startTick);
            float t = Mth.clamp(age / Math.max(1f, sp.durationTicks), 0f, 1f);
            float rise = age < 3.5f ? SmoothAnimMath.easeOutQuad(age / 3.5f) : (t > 0.72f ? SmoothAnimMath.smoothstep((1f - t) / 0.28f) : 1f);
            float h = sp.maxHeight * Mth.clamp(rise, 0.05f, 1f);
            float fade = t > 0.72f ? SmoothAnimMath.smoothstep(Mth.clamp((1f - t) / 0.28f, 0f, 1f)) : 1f;

            ps.pushPose();
            ps.translate(sp.x - cam.x, sp.y - cam.y, sp.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(sp.yawDeg * Mth.DEG_TO_RAD));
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
    private static void renderPrisonCages(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (CAGES.isEmpty()) return;
        CAGES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (CAGES.isEmpty()) return;

        VertexConsumer vc = buf.getBuffer(CycRenderTypes.PRISON_BARS);
        for (PrisonCage c : CAGES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y + c.height * 0.5, c.z, Math.max(c.radius, c.height * 0.6) + 1.0, 108.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float snap = Mth.clamp(age / 3.0f, 0f, 1f);
            float curH = c.height * SmoothAnimMath.easeOutQuad(snap);
            float fade = t > 0.80f ? SmoothAnimMath.smoothstep(Mth.clamp((1f - t) / 0.20f, 0f, 1f)) : 1f;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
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
    private static void renderGroundWaves(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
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
            if (!VfxRenderHelper.isSphereInRange(camera, cam, wx, w.startY + 1.0, wz, w.halfWidth + 2.0, 108.0)) continue;
            float fade = SmoothAnimMath.envelope(t, 0.12f, 0.28f);
            float yawRad = (float) Math.atan2(w.dirX, w.dirZ);

            ps.pushPose();
            ps.translate(wx - cam.x, w.startY - cam.y, wz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(yawRad));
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

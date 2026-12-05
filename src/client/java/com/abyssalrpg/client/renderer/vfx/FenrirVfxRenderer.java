package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.network.FenrirVfxPayload;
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
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX Anime Sắc Nét cho Boss Fel (Fenrir — Thần Sói Bão Tố):
 * - 6 Đòn Đánh Thường: chỉ vệt chém mảnh trắng-xanh / bạc sắc nét, TUYỆT ĐỐI KHÔNG khói bụi!
 * - 8 Kỹ Năng Đặc Biệt đa nguyên tố (Phong, Hỏa, Băng, Lôi, Thổ, Thủy, Thần Thánh, Tuyệt Kỹ)
 *   với vòng phép 2D kiểu Fairy Tail nhuộm đúng màu từng hệ, luồng lửa UV-Scrolling, cột băng/đá 3D,
 *   5 tia sét ziczac từ 5 vòng phép trời, lốc xoáy nước trong suốt & chùm thánh quang vàng kim.
 * - 3 Cơ Chế Đỡ Đòn & Phản Công (lòe kết giới phản dame, tia lửa Parry, vệt tàn ảnh Thuấn Di).
 */
public final class FenrirVfxRenderer {
    private static final class FelRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER = createEmissive("abyssalrpg_fel_magic_outer", VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX, 1024, false);
        private static final RenderType MAGIC_INNER = createEmissive("abyssalrpg_fel_magic_inner", VfxRenderHelper.MAGIC_CIRCLE_INNER_TEX, 1024, false);
        private static final RenderType SLASH_BODY = createEmissive("abyssalrpg_fel_slash_body", DualBladeTrailRenderer.SLASH_ARC_TEX, 1536, false);
        private static final RenderType BEAM_BODY = createEmissive("abyssalrpg_fel_beam_body", VfxRenderHelper.BEAM_TEX, 1536, true);
        private static final RenderType FLAME_STREAM = createEmissive("abyssalrpg_fel_flame_stream", CinderDragonVfxRenderer.FLAME_STREAM_TEX, 1536, true);

        private static final RenderType SLASH_GLOW = createAdditive("abyssalrpg_fel_slash_glow", DualBladeTrailRenderer.SLASH_ARC_TEX, 1536, false);
        private static final RenderType BEAM_GLOW = createAdditive("abyssalrpg_fel_beam_glow", VfxRenderHelper.BEAM_TEX, 1536, true);
        private static final RenderType FLAME_CORE = createAdditive("abyssalrpg_fel_flame_core", CinderDragonVfxRenderer.FLAME_CORE_TEX, 1536, true);

        private static RenderType createEmissive(String name, ResourceLocation tex, int buf, boolean blur) {
            return RenderType.create(
                    name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, buf, false, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, blur, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setOverlayState(OVERLAY)
                            .setLightmapState(LIGHTMAP)
                            .createCompositeState(false));
        }

        private static RenderType createAdditive(String name, ResourceLocation tex, int buf, boolean blur) {
            return RenderType.create(
                    name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, buf, false, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_EYES_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, blur, false))
                            .setTransparencyState(ADDITIVE_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setOverlayState(OVERLAY)
                            .setLightmapState(LIGHTMAP)
                            .createCompositeState(false));
        }

        private FelRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                               boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class FlatMagicCircle {
        final double x, y, z;
        final float startR, endR, yOff;
        final int r, g, b;
        final long startTick;
        final float expandTicks, durationTicks;

        FlatMagicCircle(double x, double y, double z, float startR, float endR, float yOff,
                        int r, int g, int b, long startTick, float expandTicks, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.startR = startR; this.endR = endR; this.yOff = yOff;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.expandTicks = expandTicks; this.durationTicks = durationTicks;
        }
    }

    private static final class VerticalCircle {
        final double x, y, z;
        final float yawDeg, pitchDeg, radius;
        final int ringCount;
        final int r, g, b;
        final long startTick;
        final float durationTicks;

        VerticalCircle(double x, double y, double z, float yawDeg, float pitchDeg, float radius,
                       int ringCount, int r, int g, int b, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.radius = radius;
            this.ringCount = ringCount;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class SlashArc {
        final double x, y, z;
        final float yawDeg, pitchDeg, rollDeg;
        final float innerR, outerR, startDeg, endDeg, yOff;
        final int br, bg, bb, gr, gg, gb;
        final long startTick;
        final float durationTicks;

        SlashArc(double x, double y, double z, float yawDeg, float pitchDeg, float rollDeg,
                 float innerR, float outerR, float startDeg, float endDeg, float yOff,
                 int br, int bg, int bb, int gr, int gg, int gb, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.innerR = innerR; this.outerR = outerR; this.startDeg = startDeg; this.endDeg = endDeg;
            this.yOff = yOff;
            this.br = br; this.bg = bg; this.bb = bb;
            this.gr = gr; this.gg = gg; this.gb = gb;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class TravelingCrescent {
        final double sx, sy, sz;
        final float dx, dy, dz, yawDeg, pitchDeg, rollDeg, maxDist;
        final long startTick;
        final float durationTicks;

        TravelingCrescent(double sx, double sy, double sz, float dx, float dy, float dz,
                          float yawDeg, float pitchDeg, float rollDeg, float maxDist,
                          long startTick, float durationTicks) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.maxDist = maxDist; this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class HellfireStream {
        double prevX, prevY, prevZ, targetX, targetY, targetZ;
        float prevYaw, targetYaw, prevPitch, targetPitch, length;
        final long spawnTick;
        double updateTick, expireTick;

        HellfireStream(double x, double y, double z, float yaw, float pitch, float length, long tick) {
            this.prevX = this.targetX = x;
            this.prevY = this.targetY = y;
            this.prevZ = this.targetZ = z;
            this.prevYaw = this.targetYaw = yaw;
            this.prevPitch = this.targetPitch = pitch;
            this.length = length;
            this.spawnTick = tick;
            this.updateTick = tick;
            this.expireTick = tick + 6.5;
        }

        void refresh(double x, double y, double z, float yaw, float pitch, float length, long tick) {
            float t = Mth.clamp((float) ((tick - this.updateTick) / 2.2), 0.0f, 1.0f);
            this.prevX = Mth.lerp(t, this.prevX, this.targetX);
            this.prevY = Mth.lerp(t, this.prevY, this.targetY);
            this.prevZ = Mth.lerp(t, this.prevZ, this.targetZ);
            float cy = Mth.lerp(t, this.prevYaw, this.targetYaw);
            this.prevYaw = cy;
            this.targetYaw = cy + Mth.wrapDegrees(yaw - cy);
            this.prevPitch = Mth.lerp(t, this.prevPitch, this.targetPitch);
            this.targetPitch = pitch;
            this.targetX = x; this.targetY = y; this.targetZ = z;
            this.length = length;
            this.updateTick = tick;
            this.expireTick = tick + 6.5;
        }
    }

    private static final class Spire3D {
        final double x, y, z;
        final float height, baseRad, tiltX, tiltZ, rotY;
        final int r, g, b;
        final boolean iceCrystal;
        final long startTick;
        final float durationTicks;

        Spire3D(double x, double y, double z, float height, float baseRad, float tiltX, float tiltZ, float rotY,
                int r, int g, int b, boolean iceCrystal, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.height = height; this.baseRad = baseRad;
            this.tiltX = tiltX; this.tiltZ = tiltZ; this.rotY = rotY;
            this.r = r; this.g = g; this.b = b; this.iceCrystal = iceCrystal;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class LightningBolt3D {
        final double gx, gy, gz;
        final float topHeight;
        final int seed;
        final long startTick;
        final float durationTicks;

        LightningBolt3D(double gx, double gy, double gz, float topHeight, int seed, long startTick, float durationTicks) {
            this.gx = gx; this.gy = gy; this.gz = gz;
            this.topHeight = topHeight; this.seed = seed;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class AquaVortex3D {
        final double x, y, z;
        final float maxRadius;
        final long startTick;
        final float durationTicks;

        AquaVortex3D(double x, double y, double z, float maxRadius, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.maxRadius = maxRadius;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class HolyBeam3D {
        double prevX, prevY, prevZ, targetX, targetY, targetZ;
        float prevYaw, targetYaw, prevPitch, targetPitch, prevLength, targetLength;
        final long spawnTick;
        double updateTick, expireTick;

        HolyBeam3D(double x, double y, double z, float yawDeg, float pitchDeg, float length, long tick) {
            this.prevX = this.targetX = x;
            this.prevY = this.targetY = y;
            this.prevZ = this.targetZ = z;
            this.prevYaw = this.targetYaw = yawDeg;
            this.prevPitch = this.targetPitch = pitchDeg;
            this.prevLength = this.targetLength = length;
            this.spawnTick = tick;
            this.updateTick = tick;
            this.expireTick = tick + 6.5;
        }

        void refresh(double x, double y, double z, float yawDeg, float pitchDeg, float length, long tick) {
            float t = Mth.clamp((float) ((tick - this.updateTick) / 2.2), 0.0f, 1.0f);
            this.prevX = SmoothAnimMath.lerp(t, this.prevX, this.targetX);
            this.prevY = SmoothAnimMath.lerp(t, this.prevY, this.targetY);
            this.prevZ = SmoothAnimMath.lerp(t, this.prevZ, this.targetZ);
            float cy = Mth.lerp(t, this.prevYaw, this.targetYaw);
            this.prevYaw = cy;
            this.targetYaw = cy + Mth.wrapDegrees(yawDeg - cy);
            this.prevPitch = Mth.lerp(t, this.prevPitch, this.targetPitch);
            this.targetPitch = pitchDeg;
            this.prevLength = Mth.lerp(t, this.prevLength, this.targetLength);
            this.targetLength = length;
            this.targetX = x; this.targetY = y; this.targetZ = z;
            this.updateTick = tick;
            this.expireTick = tick + 6.5;
        }
    }

    private static final class ShadowStreak {
        final double sx, sy, sz, dx, dy, dz;
        final long startTick;
        final float durationTicks;

        ShadowStreak(double sx, double sy, double sz, double dx, double dy, double dz, long startTick, float durationTicks) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class SharpSpark {
        final double ox, oy, oz;
        final float vx, vy, vz, size;
        final int r, g, b;
        final long startTick;
        final float durationTicks;

        SharpSpark(double ox, double oy, double oz, float vx, float vy, float vz, float size,
                   int r, int g, int b, long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.vx = vx; this.vy = vy; this.vz = vz; this.size = size;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final List<FlatMagicCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<VerticalCircle> VERT_CIRCLES = new ArrayList<>();
    private static final List<SlashArc> SLASHES = new ArrayList<>();
    private static final List<TravelingCrescent> WIND_BLADES = new ArrayList<>();
    private static final List<HellfireStream> HELLFIRE_STREAMS = new ArrayList<>();
    private static final List<Spire3D> SPIRES = new ArrayList<>();
    private static final List<LightningBolt3D> BOLTS = new ArrayList<>();
    private static final List<AquaVortex3D> VORTICES = new ArrayList<>();
    private static final List<HolyBeam3D> HOLY_BEAMS = new ArrayList<>();
    private static final List<ShadowStreak> SHADOW_STREAKS = new ArrayList<>();
    private static final List<SharpSpark> SPARKS = new ArrayList<>();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final float[] SCRATCH_BOLT_PX = new float[10];
    private static final float[] SCRATCH_BOLT_PY = new float[10];
    private static final float[] SCRATCH_BOLT_PZ = new float[10];

    private FenrirVfxRenderer() {}

    public static void clear() {
        FLAT_CIRCLES.clear();
        VERT_CIRCLES.clear();
        SLASHES.clear();
        WIND_BLADES.clear();
        HELLFIRE_STREAMS.clear();
        SPIRES.clear();
        BOLTS.clear();
        VORTICES.clear();
        HOLY_BEAMS.clear();
        SHADOW_STREAKS.clear();
        SPARKS.clear();
    }

    public static void handlePayload(ClientLevel level, FenrirVfxPayload p, long clientTick) {
        float yawDeg = computeYawDeg(p.dirX(), p.dirZ());
        float horiz = (float) Math.hypot(p.dirX(), p.dirZ());
        float pitchDeg = horiz > 1e-4f ? (float) (-Mth.atan2(p.dirY(), horiz) * Mth.RAD_TO_DEG) : 0.0f;
        float rad = Math.max(1.0f, p.radius());

        switch (p.kind()) {
            // --- II. 6 ĐÒN ĐÁNH THƯỜNG (CHỈ VỆT CHÉM MẢNH TRẮNG-XANH / BẠC, 0 KHÓI!) ---
            case FenrirVfxPayload.KIND_CLAW_SWIPE -> {
                for (int i = -1; i <= 1; i++) {
                    SLASHES.add(new SlashArc(
                            p.x(), p.y() + i * 0.55, p.z(),
                            yawDeg, 0.0f, -42.0f + i * 4.0f,
                            rad * 0.42f, rad * 0.96f, -64.0f, +64.0f, i * 0.25f,
                            180, 240, 255, 240, 252, 255, clientTick, 7.5f));
                }
            }
            case FenrirVfxPayload.KIND_TWIN_FANG_X -> {
                boolean second = p.aux() > 0;
                float roll = second ? -44.0f : +10.0f;
                float sDeg = second ? +70.0f : -72.0f;
                float eDeg = second ? -70.0f : +72.0f;
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(),
                        yawDeg, 0.0f, roll,
                        rad * 0.44f, rad * 0.98f, sDeg, eDeg, 0.0f,
                        205, 232, 252, 255, 255, 255, clientTick, 8.5f));
            }
            case FenrirVfxPayload.KIND_CRUSHING_JAW -> {
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(),
                        yawDeg, 0.0f, +16.0f,
                        rad * 0.35f, rad * 0.92f, -52.0f, +62.0f, 0.0f,
                        195, 242, 255, 255, 255, 255, clientTick, 7.5f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 12, 0.30f, 0.22f, 225, 248, 255, clientTick);
            }
            case FenrirVfxPayload.KIND_SHOULDER_RAM -> {
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(),
                        yawDeg, 0.0f, -18.0f,
                        rad * 0.50f, rad * 1.02f, -85.0f, +85.0f, 0.0f,
                        175, 235, 255, 255, 255, 255, clientTick, 8.0f));
                spawnSparkBurst(p.x(), p.y() + 0.3, p.z(), 10, 0.32f, 0.22f, 245, 72, 86, clientTick);
            }
            case FenrirVfxPayload.KIND_GALE_TAIL_WHIP -> {
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(),
                        yawDeg, 0.0f, 0.0f,
                        rad * 0.58f, rad * 1.04f, -102.0f, +102.0f, 0.0f,
                        196, 238, 255, 255, 255, 255, clientTick, 9.5f));
            }
            case FenrirVfxPayload.KIND_APEX_POUNCE_LAND -> {
                // Vòng phép gió trắng bạc gọn sắc + tia gió (không dùng vòng tròn trơn thô!)
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.4f, rad, 0.03f,
                        218, 244, 255, clientTick, 4.5f, 16.0f));
                spawnSparkBurst(p.x(), p.y() + 0.5, p.z(), 14, 0.36f, 0.24f, 228, 248, 255, clientTick);
            }

            // --- III. 8 KỸ NĂNG ĐẶC BIỆT ĐA NGUYÊN TỐ (VÒNG PHÉP 2D FAIRY TAIL) ---
            case FenrirVfxPayload.KIND_WIND_CUTTER_CIRCLE -> {
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad,
                        1, 56, 245, 184, clientTick, 16.0f));
            }
            case FenrirVfxPayload.KIND_WIND_CUTTER_BLADE -> {
                float roll = (p.aux() - 1) * 18.0f;
                WIND_BLADES.add(new TravelingCrescent(
                        p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ(),
                        yawDeg, pitchDeg, roll, rad, clientTick, 11.0f));
            }
            case FenrirVfxPayload.KIND_HELLFIRE_CIRCLES -> {
                // 2 vòng phép 2D đỏ cam xoay ngược chiều nhau trước mõm
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad,
                        2, 255, 96, 36, clientTick, 34.0f));
            }
            case FenrirVfxPayload.KIND_HELLFIRE_STREAM -> {
                upsertHellfireStream(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad, clientTick);
            }
            case FenrirVfxPayload.KIND_GLACIAL_CIRCLE -> {
                // Đại ma pháp trận 2D băng giá r=10b
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.8f, rad, 0.032f,
                        92, 232, 255, clientTick, 6.0f, 44.0f));
            }
            case FenrirVfxPayload.KIND_GLACIAL_SPIRE -> {
                float rotY = (p.aux() * 47.0f) % 360.0f;
                SPIRES.add(new Spire3D(p.x(), p.y(), p.z(), rad, 0.68f, p.dirX() * 16.0f, p.dirZ() * 16.0f, rotY,
                        124, 238, 255, true, clientTick, 36.0f));
            }
            case FenrirVfxPayload.KIND_THUNDER_SKY_CIRCLE -> {
                // 5 vòng phép 2D vàng tím trên trời
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.6f, rad, 0.0f,
                        212, 138, 255, clientTick, 5.0f, 26.0f));
            }
            case FenrirVfxPayload.KIND_THUNDER_BOLT -> {
                BOLTS.add(new LightningBolt3D(p.x(), p.y(), p.z(), Math.max(8.0f, p.dirY()), p.aux(), clientTick, 10.0f));
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.7f, rad, 0.032f,
                        255, 226, 98, clientTick, 3.5f, 16.0f));
                spawnSparkBurst(p.x(), p.y() + 0.5, p.z(), 14, 0.34f, 0.24f, 235, 200, 255, clientTick);
            }
            case FenrirVfxPayload.KIND_EARTH_SPIRE -> {
                float rotY = (p.aux() * 53.0f) % 360.0f;
                SPIRES.add(new Spire3D(p.x(), p.y(), p.z(), rad, 0.82f, p.dirX() * 10.0f, p.dirZ() * 10.0f, rotY,
                        152, 132, 108, false, clientTick, 32.0f));
                spawnSparkBurst(p.x(), p.y() + 0.6, p.z(), 8, 0.26f, 0.20f, 214, 178, 126, clientTick);
            }
            case FenrirVfxPayload.KIND_AQUA_VORTEX -> {
                float dur = Math.max(30.0f, p.aux());
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.5f, rad, 0.032f,
                        42, 188, 255, clientTick, 6.0f, dur));
                VORTICES.add(new AquaVortex3D(p.x(), p.y(), p.z(), rad, clientTick, dur));
            }
            case FenrirVfxPayload.KIND_SANCTUARY_CIRCLE -> {
                // Vòng phép 2D lớn màu vàng kim rực rỡ trước ngực
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad,
                        2, 255, 224, 88, clientTick, 28.0f));
            }
            case FenrirVfxPayload.KIND_SANCTUARY_BEAM -> {
                upsertHolyBeam(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad, clientTick);
                spawnSparkBurst(p.x(), p.y(), p.z(), 8, 0.24f, 0.22f, 255, 238, 138, clientTick);
            }
            case FenrirVfxPayload.KIND_SOVEREIGN_ROAR -> {
                // 3 vòng ma pháp / áp chế trắng bạc đồng tâm lan rộng 18 blocks!
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.5f, rad, 0.035f + p.aux() * 0.01f,
                        230, 248, 255, clientTick, 9.0f, 24.0f));
                spawnSparkBurst(p.x(), p.y() + 1.0, p.z(), 16, 0.44f, 0.28f, 240, 252, 255, clientTick);
            }

            // --- IV. 3 CƠ CHẾ ĐỠ ĐÒN & PHẢN DAME ---
            case FenrirVfxPayload.KIND_AEGIS_BARRIER_ON -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y() - 2.1, p.z(), 1.5f, rad * 1.15f, 0.03f,
                        136, 234, 255, clientTick, 5.0f, 40.0f));
            }
            case FenrirVfxPayload.KIND_AEGIS_REFLECT -> {
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0.0f, rad * 0.85f,
                        1, 148, 242, 255, clientTick, 10.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 16, 0.38f, 0.26f, 185, 248, 255, clientTick);
            }
            case FenrirVfxPayload.KIND_MANE_DEFLECT -> {
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0.0f, rad * 0.72f,
                        1, 215, 248, 255, clientTick, 9.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 18, 0.40f, 0.26f, 196, 250, 255, clientTick);
                spawnSparkBurst(p.x(), p.y(), p.z(), 10, 0.30f, 0.22f, 255, 255, 255, clientTick);
            }
            case FenrirVfxPayload.KIND_SHADOW_STEP -> {
                SHADOW_STREAKS.add(new ShadowStreak(p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ(), clientTick, 11.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 12, 0.30f, 0.22f, 224, 248, 255, clientTick);
                spawnSparkBurst(p.x() + p.dirX(), p.y() + p.dirY(), p.z() + p.dirZ(), 12, 0.30f, 0.22f, 224, 248, 255, clientTick);
            }
            default -> {}
        }
    }

    private static void upsertHellfireStream(double x, double y, double z, float yaw, float pitch, float len, long tick) {
        for (HellfireStream fs : HELLFIRE_STREAMS) {
            double dx = fs.targetX - x, dy = fs.targetY - y, dz = fs.targetZ - z;
            if (dx * dx + dy * dy + dz * dz <= 16.0 * 16.0) {
                fs.refresh(x, y, z, yaw, pitch, len, tick);
                return;
            }
        }
        HELLFIRE_STREAMS.add(new HellfireStream(x, y, z, yaw, pitch, len, tick));
    }

    private static void upsertHolyBeam(double x, double y, double z, float yaw, float pitch, float len, long tick) {
        for (HolyBeam3D hb : HOLY_BEAMS) {
            double dx = hb.targetX - x, dy = hb.targetY - y, dz = hb.targetZ - z;
            if (dx * dx + dy * dy + dz * dz <= 16.0 * 16.0) {
                hb.refresh(x, y, z, yaw, pitch, len, tick);
                return;
            }
        }
        HOLY_BEAMS.add(new HolyBeam3D(x, y, z, yaw, pitch, len, tick));
    }

    private static float computeYawDeg(float dx, float dz) {
        if (dx * dx + dz * dz < 1e-6f) return 0.0f;
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
    }

    private static void spawnSparkBurst(double x, double y, double z, int count, float speed, float size,
                                        int r, int g, int b, long clientTick) {
        if (SPARKS.size() >= 180) return;
        for (int i = 0; i < count; i++) {
            double ang = (Mth.TWO_PI * i) / count;
            double pitch = ((i % 3) - 1) * 0.34;
            SPARKS.add(new SharpSpark(x, y, z,
                    (float) (Math.cos(ang) * speed),
                    (float) (Math.sin(pitch) * speed + 0.06f),
                    (float) (Math.sin(ang) * speed),
                    size, r, g, b, clientTick, 7.5f));
        }
    }

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && VERT_CIRCLES.isEmpty() && SLASHES.isEmpty()
                && WIND_BLADES.isEmpty() && HELLFIRE_STREAMS.isEmpty() && SPIRES.isEmpty()
                && BOLTS.isEmpty() && VORTICES.isEmpty() && HOLY_BEAMS.isEmpty()
                && SHADOW_STREAKS.isEmpty() && SPARKS.isEmpty()) {
            return;
        }
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        if (poseStack == null || consumers == null) return;

        Camera camera = context.camera();
        Vec3 camPos = camera.getPosition();
        Frustum frustum = context.frustum();
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = SmoothAnimMath.exactTime(clientTick, partialTick);

        FLAT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        VERT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        SLASHES.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        WIND_BLADES.removeIf(w -> (now - w.startTick) >= w.durationTicks);
        HELLFIRE_STREAMS.removeIf(h -> now >= h.expireTick);
        SPIRES.removeIf(sp -> (now - sp.startTick) >= sp.durationTicks);
        BOLTS.removeIf(b -> (now - b.startTick) >= b.durationTicks);
        VORTICES.removeIf(v -> (now - v.startTick) >= v.durationTicks);
        HOLY_BEAMS.removeIf(hb -> now >= hb.expireTick);
        SHADOW_STREAKS.removeIf(ss -> (now - ss.startTick) >= ss.durationTicks);
        SPARKS.removeIf(sp -> (now - sp.startTick) >= sp.durationTicks);

        // PASS 1: VÒNG MA PHÁP TRẬN 2D FAIRY TAIL (Outer + Inner xoay ngược chiều theo màu từng nguyên tố!)
        if (!FLAT_CIRCLES.isEmpty() || !VERT_CIRCLES.isEmpty()) {
            VertexConsumer outerVc = consumers.getBuffer(FelRenderTypes.MAGIC_OUTER);
            renderFlatCircles(poseStack, outerVc, camera, camPos, now, true);
            renderVerticalCircles(poseStack, outerVc, camera, camPos, now, true);

            VertexConsumer innerVc = consumers.getBuffer(FelRenderTypes.MAGIC_INNER);
            renderFlatCircles(poseStack, innerVc, camera, camPos, now, false);
            renderVerticalCircles(poseStack, innerVc, camera, camPos, now, false);
        }

        // PASS 2: LUỒNG LỬA HỎA NGỤC UV-SCROLLING (lửa đỏ/xanh cuộn UV thực tế!)
        if (!HELLFIRE_STREAMS.isEmpty()) {
            renderHellfireStreams(poseStack, consumers.getBuffer(FelRenderTypes.FLAME_STREAM), frustum, camera, camPos, now, false);
            renderHellfireStreams(poseStack, consumers.getBuffer(FelRenderTypes.FLAME_CORE), frustum, camera, camPos, now, true);
        }

        // PASS 3: CỘT BĂNG 3D, MŨI ĐÁ 3D, LỐC NƯỚC 3D, THÁNH QUANG & TIA SÉT
        if (!SPIRES.isEmpty() || !VORTICES.isEmpty() || !HOLY_BEAMS.isEmpty() || !BOLTS.isEmpty() || !SHADOW_STREAKS.isEmpty()) {
            VertexConsumer bodyVc = consumers.getBuffer(FelRenderTypes.BEAM_BODY);
            renderSpires(poseStack, bodyVc, camera, camPos, now, false);
            renderAquaVortices(poseStack, bodyVc, frustum, camera, camPos, now, false);
            renderHolyBeams(poseStack, bodyVc, camera, camPos, now, false);
            renderShadowStreaks(poseStack, bodyVc, camera, camPos, now, false);

            VertexConsumer glowVc = consumers.getBuffer(FelRenderTypes.BEAM_GLOW);
            renderSpires(poseStack, glowVc, camera, camPos, now, true);
            renderAquaVortices(poseStack, glowVc, frustum, camera, camPos, now, true);
            renderHolyBeams(poseStack, glowVc, camera, camPos, now, true);
            renderLightningBolts(poseStack, glowVc, camera, camPos, now);
            renderShadowStreaks(poseStack, glowVc, camera, camPos, now, true);
        }

        // PASS 4: VỆT CHÉM MẢNH 6 ĐÒN ĐÁNH THƯỜNG, 3 LƯỠI LIỀM GIÓ & TIA LỬA PARRY
        if (!SLASHES.isEmpty() || !WIND_BLADES.isEmpty() || !SPARKS.isEmpty()) {
            VertexConsumer slashBody = consumers.getBuffer(FelRenderTypes.SLASH_BODY);
            renderSlashes(poseStack, slashBody, camera, camPos, now, false);
            renderWindBlades(poseStack, slashBody, camera, camPos, now, false);

            VertexConsumer slashGlow = consumers.getBuffer(FelRenderTypes.SLASH_GLOW);
            renderSlashes(poseStack, slashGlow, camera, camPos, now, true);
            renderWindBlades(poseStack, slashGlow, camera, camPos, now, true);
            renderSparks(poseStack, slashGlow, camera, camPos, camera.rotation(), now);
        }
    }

    private static void renderFlatCircles(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean outer) {
        for (FlatMagicCircle c : FLAT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, Math.max(c.startR, c.endR) + 1.5, 128.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
            float exp = SmoothAnimMath.easeOutCubic(Mth.clamp(age / Math.max(1.0f, c.expandTicks), 0.0f, 1.0f));
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.68f) / 0.32f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            float curR = Mth.lerp(exp, c.startR, c.endR);
            float rotRad = (outer ? (age * 4.5f) : (-age * 6.2f)) * Mth.DEG_TO_RAD;
            int r = outer ? c.r : VfxRenderHelper.mixWhite(c.r, 0.32f);
            int g = outer ? c.g : VfxRenderHelper.mixWhite(c.g, 0.32f);
            int b = outer ? c.b : VfxRenderHelper.mixWhite(c.b, 0.32f);
            int a = Math.round(244 * fade);

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y + c.yOff + (outer ? 0.0f : 0.008f) - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(rotRad));
            addQuadXZ(vc, ps.last().pose(), curR, r, g, b, a);
            ps.popPose();
        }
    }

    private static void renderVerticalCircles(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean outer) {
        for (VerticalCircle c : VERT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, c.radius + 3.0, 128.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.68f) / 0.32f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-c.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(c.pitchDeg * Mth.DEG_TO_RAD));

            int rings = Math.max(1, Math.min(2, c.ringCount));
            for (int i = 0; i < rings; i++) {
                float open = SmoothAnimMath.easeOutCubic(Mth.clamp((age - i * 1.5f) / 3.0f, 0.0f, 1.0f));
                if (open <= 0.01f) continue;
                float r = c.radius * (i == 0 ? 1.0f : 0.68f) * Mth.lerp(open, 0.25f, 1.0f);
                float zOff = i * 1.35f + (outer ? 0.0f : 0.02f);
                float dir = ((i & 1) == 0 ? 1.0f : -1.0f) * (outer ? 1.0f : -1.45f);
                int cr = outer ? c.r : VfxRenderHelper.mixWhite(c.r, 0.35f);
                int cg = outer ? c.g : VfxRenderHelper.mixWhite(c.g, 0.35f);
                int cb = outer ? c.b : VfxRenderHelper.mixWhite(c.b, 0.35f);

                ps.pushPose();
                ps.translate(0.0f, 0.0f, zOff);
                ps.mulPose(SCRATCH_Q.rotationZ(age * 11.5f * dir * Mth.DEG_TO_RAD));
                addQuadXY(vc, ps.last().pose(), r, cr, cg, cb, Math.round(245 * open * fade));
                ps.popPose();
            }
            ps.popPose();
        }
    }

    private static void renderSlashes(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (SlashArc s : SLASHES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, s.x, s.y, s.z, s.outerR + 1.5, 108.0)) continue;
            float t = Mth.clamp((float) ((now - s.startTick) / s.durationTicks), 0.0f, 1.0f);
            float headP = Mth.clamp(t / 0.35f, 0.0f, 1.0f);
            float sweepHead = SmoothAnimMath.easeOutCubic(headP);
            float sweepTail = Mth.clamp((t - 0.22f) / 0.78f, 0.0f, 0.94f);
            if (sweepHead <= sweepTail + 0.02f) continue;
            float fade = (t < 0.12f) ? (t / 0.12f) : (1.0f - Mth.clamp((t - 0.38f) / 0.62f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            ps.pushPose();
            ps.translate(s.x - cam.x, s.y - cam.y, s.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-s.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(s.pitchDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            int r = glow ? s.gr : s.br;
            int g = glow ? s.gg : s.bg;
            int b = glow ? s.gb : s.bb;
            int aMax = Math.round((glow ? 245 : 215) * fade);
            float inR = glow ? Mth.lerp(0.68f, s.innerR, s.outerR) : s.innerR;
            float outR = glow ? s.outerR * 1.02f : s.outerR;

            int segs = 22;
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float u0 = Mth.lerp(f0, sweepTail, sweepHead);
                float u1 = Mth.lerp(f1, sweepTail, sweepHead);
                float a0 = Mth.lerp(u0, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                float w0 = (float) Math.pow(Math.max(0.0f, Mth.sin(f0 * Mth.PI)), 0.55);
                float w1 = (float) Math.pow(Math.max(0.0f, Mth.sin(f1 * Mth.PI)), 0.55);
                float ro0 = Mth.lerp(w0, inR, outR);
                float ro1 = Mth.lerp(w1, inR, outR);
                addColorQuad(vc, mat,
                        Mth.sin(a0) * inR, s.yOff, Mth.cos(a0) * inR,
                        Mth.sin(a0) * ro0, s.yOff, Mth.cos(a0) * ro0,
                        Mth.sin(a1) * ro1, s.yOff, Mth.cos(a1) * ro1,
                        Mth.sin(a1) * inR, s.yOff, Mth.cos(a1) * inR,
                        r, g, b, Math.round(aMax * w0), Math.round(aMax * w1));
            }
            ps.popPose();
        }
    }

    /** 3 lưỡi liềm gió xanh bạc sắc lẹm bay vút 25 blocks (Skill 1: Phong Nhận Trảm). */
    private static void renderWindBlades(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (TravelingCrescent w : WIND_BLADES) {
            float t = Mth.clamp((float) ((now - w.startTick) / w.durationTicks), 0.0f, 1.0f);
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.72f) / 0.28f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            double dist = t * w.maxDist;
            double cx = w.sx + w.dx * dist;
            double cy = w.sy + w.dy * dist;
            double cz = w.sz + w.dz * dist;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, cx, cy, cz, 3.6, 112.0)) continue;

            ps.pushPose();
            ps.translate(cx - cam.x, cy - cam.y, cz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-w.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(w.pitchDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(w.rollDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            int r = glow ? 235 : 88;
            int g = glow ? 255 : 246;
            int b = glow ? 248 : 210;
            int aMax = Math.round((glow ? 250 : 230) * fade);

            float inR = glow ? 2.1f : 1.55f;
            float outR = glow ? 2.75f : 2.65f;
            int segs = 16;
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float ang0 = Mth.lerp(f0, -68.0f, +68.0f) * Mth.DEG_TO_RAD;
                float ang1 = Mth.lerp(f1, -68.0f, +68.0f) * Mth.DEG_TO_RAD;
                float w0 = (float) Math.pow(Math.max(0.0f, Mth.sin(f0 * Mth.PI)), 0.55);
                float w1 = (float) Math.pow(Math.max(0.0f, Mth.sin(f1 * Mth.PI)), 0.55);
                float ro0 = Mth.lerp(w0, inR, outR);
                float ro1 = Mth.lerp(w1, inR, outR);
                addColorQuad(vc, mat,
                        Mth.sin(ang0) * inR, 0.0f, Mth.cos(ang0) * inR - 1.4f,
                        Mth.sin(ang0) * ro0, 0.0f, Mth.cos(ang0) * ro0 - 1.4f,
                        Mth.sin(ang1) * ro1, 0.0f, Mth.cos(ang1) * ro1 - 1.4f,
                        Mth.sin(ang1) * inR, 0.0f, Mth.cos(ang1) * inR - 1.4f,
                        r, g, b, Math.round(aMax * w0), Math.round(aMax * w1));
            }
            ps.popPose();
        }
    }

    /** Luồng lửa Hỏa Ngục UV-Scrolling (vỏ đỏ cam rực + lõi hỏa lam xanh rực cháy dài 22 blocks!). */
    private static void renderHellfireStreams(PoseStack ps, VertexConsumer vc, Frustum frustum, Camera camera, Vec3 cam, double now, boolean core) {
        final int slices = 8;
        for (HellfireStream fs : HELLFIRE_STREAMS) {
            float it = Mth.clamp((float) ((now - fs.updateTick) / 2.2), 0.0f, 1.0f);
            double cx = SmoothAnimMath.lerp(it, fs.prevX, fs.targetX);
            double cy = SmoothAnimMath.lerp(it, fs.prevY, fs.targetY);
            double cz = SmoothAnimMath.lerp(it, fs.prevZ, fs.targetZ);
            float cyaw = Mth.lerp(it, fs.prevYaw, fs.targetYaw);
            float cpitch = Mth.lerp(it, fs.prevPitch, fs.targetPitch);

            float openFrac = Mth.clamp((float) ((now - fs.spawnTick) / 3.0), 0.0f, 1.0f);
            float fadeOut = SmoothAnimMath.smoothstep(Mth.clamp((float) ((fs.expireTick - now) / 4.5), 0.0f, 1.0f));
            float env = Math.min(openFrac, fadeOut);
            if (env <= 0.01f) continue;

            float curLen = Math.max(2.0f, fs.length * (0.20f + 0.80f * SmoothAnimMath.easeOutCubic(openFrac)));
            float yawRad = cyaw * Mth.DEG_TO_RAD;
            float pitchRad = cpitch * Mth.DEG_TO_RAD;
            float cosP = Mth.cos(pitchRad);
            double midX = cx - Mth.sin(yawRad) * cosP * (curLen * 0.5);
            double midY = cy - Mth.sin(pitchRad) * (curLen * 0.5);
            double midZ = cz + Mth.cos(yawRad) * cosP * (curLen * 0.5);
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, midX, midY, midZ, curLen * 0.55 + 3.0, 136.0)) continue;

            ps.pushPose();
            ps.translate(cx - cam.x, cy - cam.y, cz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-yawRad));
            ps.mulPose(SCRATCH_Q.rotationX(pitchRad));
            Matrix4f mat = ps.last().pose();

            int cr = core ? 130 : 255;
            int cg = core ? 226 : 152;
            int cb = core ? 255 : 92;
            float wStart = core ? 0.28f : 0.48f;
            float wEnd = core ? 1.55f : 2.55f;
            float vScroll = (float) (now * (core ? 0.56 : 0.38));

            for (int plane = 0; plane < 2; plane++) {
                float ang = (core ? 0.0f : 45.0f * Mth.DEG_TO_RAD) + plane * Mth.HALF_PI;
                float ux = Mth.cos(ang), uy = Mth.sin(ang);
                for (int s = 0; s < slices; s++) {
                    float f0 = s / (float) slices, f1 = (s + 1) / (float) slices;
                    float z0 = f0 * curLen, z1 = f1 * curLen;
                    float hw0 = Mth.lerp((float) Math.pow(f0, 0.78), wStart, wEnd);
                    float hw1 = Mth.lerp((float) Math.pow(f1, 0.78), wStart, wEnd);
                    int a0 = Mth.clamp(Math.round(232 * env * (1.0f - Mth.clamp((f0 - 0.68f) / 0.32f, 0.0f, 1.0f))), 0, 255);
                    int a1 = Mth.clamp(Math.round(232 * env * (1.0f - Mth.clamp((f1 - 0.68f) / 0.32f, 0.0f, 1.0f))), 0, 255);
                    float v0 = z0 * 0.18f - vScroll;
                    float v1 = z1 * 0.18f - vScroll;
                    addUvQuad(vc, mat,
                            -ux * hw0, -uy * hw0, z0, 0.0f, v0,
                            +ux * hw0, +uy * hw0, z0, 1.4f, v0,
                            +ux * hw1, +uy * hw1, z1, 1.4f, v1,
                            -ux * hw1, -uy * hw1, z1, 0.0f, v1,
                            cr, cg, cb, a0, a1);
                }
            }
            ps.popPose();
        }
    }

    /** Cột băng nhọn 3D (Băng Ngục Trận) & Mũi nhọn đá 3D (Địa Chấn Thạch Thương). */
    private static void renderSpires(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (Spire3D sp : SPIRES) {
            if (glow && !sp.iceCrystal) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, sp.x, sp.y + sp.height * 0.5, sp.z, sp.height * 0.6 + sp.baseRad + 1.0, 112.0)) continue;
            float age = (float) (now - sp.startTick);
            float t = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
            float riseEase = SmoothAnimMath.easeOutCubic(Mth.clamp(age / 3.2f, 0.0f, 1.0f));
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.72f) / 0.28f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            float h = sp.height * riseEase;
            float rBase = sp.baseRad * (glow ? 0.58f : 1.0f);
            int cr = glow ? 232 : sp.r;
            int cg = glow ? 250 : sp.g;
            int cb = glow ? 255 : sp.b;
            int aBase = Math.round((glow ? 225 : (sp.iceCrystal ? 215 : 235)) * fade);

            ps.pushPose();
            ps.translate(sp.x - cam.x, sp.y - cam.y, sp.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(sp.rotY * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(sp.tiltX * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(sp.tiltZ * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            int sides = 4;
            for (int i = 0; i < sides; i++) {
                float a0 = (i * Mth.TWO_PI) / sides;
                float a1 = ((i + 1) * Mth.TWO_PI) / sides;
                float x0 = Mth.cos(a0) * rBase, z0 = Mth.sin(a0) * rBase;
                float x1 = Mth.cos(a1) * rBase, z1 = Mth.sin(a1) * rBase;
                addUvQuad(vc, mat,
                        x0, 0.0f, z0, 0.0f, 1.0f,
                        x1, 0.0f, z1, 1.0f, 1.0f,
                        x1 * 0.06f, h, z1 * 0.06f, 0.6f, 0.0f,
                        x0 * 0.06f, h, z0 * 0.06f, 0.4f, 0.0f,
                        cr, cg, cb, aBase, Math.round(aBase * 0.92f));
            }
            ps.popPose();
        }
    }

    /** 5 tia sét anime 3D sắc nét gãy khúc giáng từ 5 vòng phép vàng tím trên trời xuống đất! */
    private static void renderLightningBolts(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now) {
        for (LightningBolt3D bolt : BOLTS) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, bolt.gx, bolt.gy + bolt.topHeight * 0.5, bolt.gz, bolt.topHeight * 0.55 + 2.0, 128.0)) continue;
            float t = Mth.clamp((float) ((now - bolt.startTick) / bolt.durationTicks), 0.0f, 1.0f);
            float fade = 1.0f - t * t;
            if (fade <= 0.01f) continue;

            ps.pushPose();
            ps.translate(bolt.gx - cam.x, bolt.gy - cam.y, bolt.gz - cam.z);
            Matrix4f mat = ps.last().pose();

            int segs = 9;
            float[] px = SCRATCH_BOLT_PX;
            float[] py = SCRATCH_BOLT_PY;
            float[] pz = SCRATCH_BOLT_PZ;
            int flicker = (int) Math.floor(now * 0.8) + bolt.seed * 17;
            for (int i = 0; i <= segs; i++) {
                float frac = i / (float) segs;
                py[i] = frac * bolt.topHeight;
                if (i == 0 || i == segs) {
                    px[i] = 0.0f;
                    pz[i] = 0.0f;
                } else {
                    float jitter = 0.85f * Mth.sin(frac * Mth.PI);
                    px[i] = Mth.sin(i * 2.7f + flicker * 1.9f) * jitter;
                    pz[i] = Mth.cos(i * 3.1f + flicker * 2.3f) * jitter;
                }
            }

            // Vẽ 2 lớp chữ thập (vỏ tím điện rộng + lõi vàng trắng chói sắc nét!)
            for (int pass = 0; pass < 2; pass++) {
                float hw = (pass == 0) ? 0.56f : 0.22f;
                int cr = (pass == 0) ? 196 : 255;
                int cg = (pass == 0) ? 116 : 246;
                int cb = (pass == 0) ? 255 : 178;
                int a = Math.round((pass == 0 ? 210 : 255) * fade);

                for (int i = 0; i < segs; i++) {
                    // Mặt X
                    addUvQuad(vc, mat,
                            px[i] - hw, py[i], pz[i], 0, 0,
                            px[i] + hw, py[i], pz[i], 1, 0,
                            px[i + 1] + hw, py[i + 1], pz[i + 1], 1, 1,
                            px[i + 1] - hw, py[i + 1], pz[i + 1], 0, 1,
                            cr, cg, cb, a, a);
                    // Mặt Z
                    addUvQuad(vc, mat,
                            px[i], py[i], pz[i] - hw, 0, 0,
                            px[i], py[i], pz[i] + hw, 1, 0,
                            px[i + 1], py[i + 1], pz[i + 1] + hw, 1, 1,
                            px[i + 1], py[i + 1], pz[i + 1] - hw, 0, 1,
                            cr, cg, cb, a, a);
                }
            }
            ps.popPose();
        }
    }

    /** Cột lốc xoáy nước trong suốt 3D xoay tít (Skill 6: Thủy Toàn Oa). */
    private static void renderAquaVortices(PoseStack ps, VertexConsumer vc, Frustum frustum, Camera camera, Vec3 cam, double now, boolean glow) {
        for (AquaVortex3D v : VORTICES) {
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, v.x, v.y + 5.75, v.z, Math.max(v.maxRadius, 7.0) + 1.5, 128.0)) continue;
            float age = (float) (now - v.startTick);
            float t = Mth.clamp(age / v.durationTicks, 0.0f, 1.0f);
            float open = SmoothAnimMath.easeOutCubic(Mth.clamp(age / 5.0f, 0.0f, 1.0f));
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.78f) / 0.22f, 0.0f, 1.0f));
            float env = open * fade;
            if (env <= 0.01f) continue;

            ps.pushPose();
            ps.translate(v.x - cam.x, v.y - cam.y, v.z - cam.z);
            Matrix4f mat = ps.last().pose();

            int slices = 8;
            int sides = 12;
            float height = 11.5f * (0.45f + 0.55f * open);
            float spin = age * (glow ? -0.44f : 0.30f);
            float rBot = (glow ? 0.65f : 1.35f);
            float rTop = (glow ? 2.65f : v.maxRadius * 0.68f);
            int cr = glow ? 176 : 46;
            int cg = glow ? 242 : 186;
            int cb = glow ? 255 : 255;
            float maxA = glow ? 175.0f : 148.0f;

            for (int s = 0; s < slices; s++) {
                float f0 = s / (float) slices, f1 = (s + 1) / (float) slices;
                float y0 = f0 * height, y1 = f1 * height;
                float r0 = Mth.lerp((float) Math.pow(f0, 0.72), rBot, rTop);
                float r1 = Mth.lerp((float) Math.pow(f1, 0.72), rBot, rTop);
                float twist0 = spin + f0 * 3.8f;
                float twist1 = spin + f1 * 3.8f;
                int a0 = Mth.clamp(Math.round(maxA * env * Mth.sin(Mth.clamp(f0 * 0.9f + 0.1f, 0.0f, 1.0f) * Mth.PI)), 0, 255);
                int a1 = Mth.clamp(Math.round(maxA * env * Mth.sin(Mth.clamp(f1 * 0.9f + 0.1f, 0.0f, 1.0f) * Mth.PI)), 0, 255);
                float v0 = f0 * 3.0f - age * 0.22f;
                float v1 = f1 * 3.0f - age * 0.22f;

                for (int i = 0; i < sides; i++) {
                    float ang0 = (i * Mth.TWO_PI) / sides;
                    float ang1 = ((i + 1) * Mth.TWO_PI) / sides;
                    float u0 = (i * 2.0f) / sides, u1 = ((i + 1) * 2.0f) / sides;
                    addUvQuad(vc, mat,
                            Mth.cos(ang0 + twist0) * r0, y0, Mth.sin(ang0 + twist0) * r0, u0, v0,
                            Mth.cos(ang1 + twist0) * r0, y0, Mth.sin(ang1 + twist0) * r0, u1, v0,
                            Mth.cos(ang1 + twist1) * r1, y1, Mth.sin(ang1 + twist1) * r1, u1, v1,
                            Mth.cos(ang0 + twist1) * r1, y1, Mth.sin(ang0 + twist1) * r1, u0, v1,
                            cr, cg, cb, a0, a1);
                }
            }
            ps.popPose();
        }
    }

    /** Chùm tia sáng Thần Thánh vàng trắng xuyên thẳng mục tiêu (Skill 7: Thần Thánh Tịnh Hóa). */
    private static void renderHolyBeams(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (HolyBeam3D hb : HOLY_BEAMS) {
            float it = Mth.clamp((float) ((now - hb.updateTick) / 2.2), 0.0f, 1.0f);
            double hx = SmoothAnimMath.lerp(it, hb.prevX, hb.targetX);
            double hy = SmoothAnimMath.lerp(it, hb.prevY, hb.targetY);
            double hz = SmoothAnimMath.lerp(it, hb.prevZ, hb.targetZ);
            float hyaw = Mth.lerp(it, hb.prevYaw, hb.targetYaw);
            float hpitch = Mth.lerp(it, hb.prevPitch, hb.targetPitch);
            float hlen = Mth.lerp(it, hb.prevLength, hb.targetLength);

            float open = SmoothAnimMath.easeOutCubic(Mth.clamp((float) ((now - hb.spawnTick) / 2.5), 0.0f, 1.0f));
            float fade = SmoothAnimMath.smoothstep(Mth.clamp((float) ((hb.expireTick - now) / 4.0), 0.0f, 1.0f));
            float env = open * fade;
            if (env <= 0.01f) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, hx, hy, hz, hlen + 3.0, 140.0)) continue;

            ps.pushPose();
            ps.translate(hx - cam.x, hy - cam.y, hz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-hyaw * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(hpitch * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            float r = glow ? 0.72f : 1.55f;
            float len = hlen * open;
            int cr = 255;
            int cg = glow ? 252 : 226;
            int cb = glow ? 230 : 108;
            int a = Math.round((glow ? 250 : 195) * env);
            float vScroll = (float) (now * 0.45);

            for (int plane = 0; plane < 2; plane++) {
                float ang = (glow ? 45.0f * Mth.DEG_TO_RAD : 0.0f) + plane * Mth.HALF_PI;
                float ux = Mth.cos(ang) * r, uy = Mth.sin(ang) * r;
                addUvQuad(vc, mat,
                        -ux, -uy, 0.0f, 0.0f, -vScroll,
                        +ux, +uy, 0.0f, 1.0f, -vScroll,
                        +ux, +uy, len,  1.0f, 4.0f - vScroll,
                        -ux, -uy, len,  0.0f, 4.0f - vScroll,
                        cr, cg, cb, a, Math.round(a * 0.65f));
            }
            ps.popPose();
        }
    }

    /** Vệt gió tàn ảnh trắng bạc nối điểm biến mất -> vị trí sau lưng mục tiêu (Thuấn Di Tàn Ảnh). */
    private static void renderShadowStreaks(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (ShadowStreak ss : SHADOW_STREAKS) {
            float t = Mth.clamp((float) ((now - ss.startTick) / ss.durationTicks), 0.0f, 1.0f);
            float fade = 1.0f - t;
            if (fade <= 0.01f) continue;

            float len = (float) Math.sqrt(ss.dx * ss.dx + ss.dy * ss.dy + ss.dz * ss.dz);
            if (len < 0.2f) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, ss.sx + ss.dx * 0.5, ss.sy + ss.dy * 0.5, ss.sz + ss.dz * 0.5, len * 0.6 + 1.5, 112.0)) continue;
            float yawRad = computeYawDeg((float) ss.dx, (float) ss.dz) * Mth.DEG_TO_RAD;
            float horiz = (float) Math.hypot(ss.dx, ss.dz);
            float pitchRad = horiz > 1e-4f ? (float) (-Mth.atan2(ss.dy, horiz)) : 0.0f;

            ps.pushPose();
            ps.translate(ss.sx - cam.x, ss.sy - cam.y, ss.sz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-yawRad));
            ps.mulPose(SCRATCH_Q.rotationX(pitchRad));
            Matrix4f mat = ps.last().pose();

            float hw = (glow ? 0.45f : 0.95f) * fade;
            int a = Math.round((glow ? 240 : 185) * fade);
            for (int plane = 0; plane < 2; plane++) {
                float ux = (plane == 0) ? hw : 0.0f;
                float uy = (plane == 0) ? 0.0f : hw;
                addUvQuad(vc, mat,
                        -ux, -uy, 0.0f, 0, 0,
                        +ux, +uy, 0.0f, 1, 0,
                        +ux, +uy, len,  1, 2,
                        -ux, -uy, len,  0, 2,
                        220, 246, 255, Math.round(a * 0.35f), a);
            }
            ps.popPose();
        }
    }

    private static void renderSparks(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, Quaternionf camRot, double now) {
        for (SharpSpark sp : SPARKS) {
            float age = (float) (now - sp.startTick);
            float t = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
            float fade = 1.0f - t;
            if (fade <= 0.01f) continue;
            double x = sp.ox + sp.vx * age;
            double y = sp.oy + sp.vy * age - 0.014 * age * age;
            double z = sp.oz + sp.vz * age;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, x, y, z, sp.size + 0.5, 84.0)) continue;

            ps.pushPose();
            ps.translate(x - cam.x, y - cam.y, z - cam.z);
            ps.mulPose(camRot);
            float s = sp.size * (0.4f + 0.6f * fade);
            addQuadXY(vc, ps.last().pose(), s, sp.r, sp.g, sp.b, Math.round(245 * fade));
            ps.popPose();
        }
    }

    private static void addQuadXZ(VertexConsumer vc, Matrix4f mat, float halfSize, int r, int g, int b, int a) {
        vc.addVertex(mat, -halfSize, 0.0f, -halfSize).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, -halfSize, 0.0f, +halfSize).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, +halfSize, 0.0f, +halfSize).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, +halfSize, 0.0f, -halfSize).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static void addQuadXY(VertexConsumer vc, Matrix4f mat, float halfSize, int r, int g, int b, int a) {
        vc.addVertex(mat, -halfSize, -halfSize, 0.0f).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +halfSize, -halfSize, 0.0f).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +halfSize, +halfSize, 0.0f).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, -halfSize, +halfSize, 0.0f).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    private static void addColorQuad(VertexConsumer vc, Matrix4f mat,
                                     float x0, float y0, float z0,
                                     float x1, float y1, float z1,
                                     float x2, float y2, float z2,
                                     float x3, float y3, float z3,
                                     int r, int g, int b, int a0, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a0).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a0).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a1).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a1).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static void addUvQuad(VertexConsumer vc, Matrix4f mat,
                                  float x0, float y0, float z0, float u0, float v0,
                                  float x1, float y1, float z1, float u1, float v1,
                                  float x2, float y2, float z2, float u2, float v2,
                                  float x3, float y3, float z3, float u3, float v3,
                                  int r, int g, int b, int a0, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a0).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a0).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a1).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a1).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}

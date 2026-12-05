package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.network.CinderDragonVfxPayload;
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
 * Hệ thống VFX Tối Giản Sắc Nét & Vòng Phép Thuật 2D kiểu Fairy Tail cho Boss Cinder Dragon (Tầm 2.5x):
 * - 6 Đòn Đánh Thường: KHÔNG khói bụi, KHÔNG vòng phép — chỉ vệt chém sắc nét, 1 vòng hàm đỏ, 1 đường nứt đỏ thẳng, 1 trăng khuyết.
 * - 4 Kỹ Năng Đặc Biệt: Vòng Phép Thuật 2D kiểu Fairy Tail (vòng rune cổ + ngôi sao 8 cánh xoay ngược chiều)
 *   cùng chùm tia lửa rồng đặc lõi vàng viền đỏ, 7 mũi lao năng lượng đỏ rực và 2 dải lụa ánh sáng đỏ ở đầu cánh.
 * - 3 Cơ Chế Đỡ Đòn & Phản Công + Phase 2 "Hỏa Long Vô Form".
 */
public final class CinderDragonVfxRenderer {
    public static final ResourceLocation MAGIC_OUTER_TEX = AbyssalRpgMod.id("textures/vfx/cinder_magic_outer.png");
    public static final ResourceLocation MAGIC_INNER_TEX = AbyssalRpgMod.id("textures/vfx/cinder_magic_inner.png");
    public static final ResourceLocation GROUND_CRACK_TEX = AbyssalRpgMod.id("textures/vfx/cinder_ground_crack.png");
    public static final ResourceLocation STRAIGHT_CRACK_TEX = AbyssalRpgMod.id("textures/vfx/cinder_straight_crack.png");
    public static final ResourceLocation FLAME_STREAM_TEX = AbyssalRpgMod.id("textures/vfx/cinder_flame_stream.png");
    public static final ResourceLocation FLAME_CORE_TEX = AbyssalRpgMod.id("textures/vfx/cinder_flame_core.png");

    private static final class CinderRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER = createEmissiveQuad("abyssalrpg_cinder_magic_outer", MAGIC_OUTER_TEX, 768, false);
        private static final RenderType MAGIC_INNER = createEmissiveQuad("abyssalrpg_cinder_magic_inner", MAGIC_INNER_TEX, 768, false);
        private static final RenderType GROUND_CRACK = createEmissiveQuad("abyssalrpg_cinder_ground_crack", GROUND_CRACK_TEX, 512, false);
        private static final RenderType STRAIGHT_CRACK = createEmissiveQuad("abyssalrpg_cinder_straight_crack", STRAIGHT_CRACK_TEX, 512, false);
        private static final RenderType BODY = createEmissiveQuad("abyssalrpg_cinder_body", DualBladeTrailRenderer.SLASH_ARC_TEX, 1536, false);
        private static final RenderType FLAME_STREAM = createEmissiveQuad("abyssalrpg_cinder_flame_stream", FLAME_STREAM_TEX, 2048, true);

        private static final RenderType FLAME_CORE = RenderType.create(
                "abyssalrpg_cinder_flame_core",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                2048,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(FLAME_CORE_TEX, true, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType GLOW = RenderType.create(
                "abyssalrpg_cinder_glow",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(DualBladeTrailRenderer.SLASH_ARC_TEX, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static RenderType createEmissiveQuad(String name, ResourceLocation tex, int buf, boolean blur) {
            return RenderType.create(
                    name,
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    buf,
                    false,
                    true,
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

        private CinderRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                  boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    // --- Các hiệu ứng thuần Client ---
    private static final class FlatMagicCircle {
        final double x, y, z;
        final float startRadius, endRadius;
        final float yOffset;
        final long startTick;
        final float expandTicks, durationTicks;

        FlatMagicCircle(double x, double y, double z, float startRadius, float endRadius, float yOffset,
                        long startTick, float expandTicks, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.startRadius = startRadius;
            this.endRadius = endRadius;
            this.yOffset = yOffset;
            this.startTick = startTick;
            this.expandTicks = expandTicks;
            this.durationTicks = durationTicks;
        }
    }

    private static final class GroundCrack {
        final double x, y, z;
        final float radius, rotDeg;
        final boolean straightLine;
        final long startTick;
        final float durationTicks;

        GroundCrack(double x, double y, double z, float radius, float rotDeg, boolean straightLine,
                    long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.radius = radius;
            this.rotDeg = rotDeg;
            this.straightLine = straightLine;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    /** Vòng phép 2D thẳng đứng kiểu Fairy Tail (3 vòng đồng tâm Hỏa Long Hống: 4.0b/2.8b/1.8b, hoặc 1 vòng bệ phóng / Thiết Dực Bích / Parry). */
    private static final class VerticalCircles {
        final double x, y, z;
        final float yawDeg, pitchDeg;
        final float baseRadius;
        final int ringCount;
        final boolean shrinkingRoarStack; // true cho Hỏa Long Hống: 4.0b -> 2.8b -> 1.8b dọc trục bắn!
        final long startTick;
        final float durationTicks;

        VerticalCircles(double x, double y, double z, float yawDeg, float pitchDeg,
                        float baseRadius, int ringCount, boolean shrinkingRoarStack,
                        long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg;
            this.baseRadius = baseRadius;
            this.ringCount = ringCount;
            this.shrinkingRoarStack = shrinkingRoarStack;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    /** Vệt chém cong sắc nét cho 6 Đòn Đánh Thường (không khói, không vòng phép). */
    private static final class CrimsonSlashArc {
        final double x, y, z;
        final float yawDeg, pitchDeg, rollDeg;
        final float innerR, outerR, startDeg, endDeg, yOffset;
        final int bodyR, bodyG, bodyB;
        final int glowR, glowG, glowB;
        final long startTick;
        final float durationTicks;

        CrimsonSlashArc(double x, double y, double z, float yawDeg, float pitchDeg, float rollDeg,
                        float innerR, float outerR, float startDeg, float endDeg, float yOffset,
                        int bodyR, int bodyG, int bodyB, int glowR, int glowG, int glowB,
                        long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.innerR = innerR; this.outerR = outerR;
            this.startDeg = startDeg; this.endDeg = endDeg;
            this.yOffset = yOffset;
            this.bodyR = bodyR; this.bodyG = bodyG; this.bodyB = bodyB;
            this.glowR = glowR; this.glowG = glowG; this.glowB = glowB;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    /**
     * Luồng lửa rồng thực tế UV-Scrolling (hình nón mở rộng 35–42 blocks + 2 cặp mặt phẳng bắt chéo hình chữ X),
     * nội suy góc quét mượt giữa các nhịp packet để không bị giật cục hay trùng khối laser đặc!
     */
    private static final class DragonFlameStream {
        double prevX, prevY, prevZ;
        double targetX, targetY, targetZ;
        float prevYaw, targetYaw;
        float prevPitch, targetPitch;
        float prevLength, targetLength;
        float halfWidth;
        boolean enraged;
        final long spawnTick;
        double updateTick;
        double interpTicks;
        double expireTick;

        DragonFlameStream(double x, double y, double z, float yawDeg, float pitchDeg,
                          float length, float halfWidth, boolean enraged,
                          long clientTick, double interpTicks, double holdTicks) {
            this.prevX = x; this.prevY = y; this.prevZ = z;
            this.targetX = x; this.targetY = y; this.targetZ = z;
            this.prevYaw = yawDeg; this.targetYaw = yawDeg;
            this.prevPitch = pitchDeg; this.targetPitch = pitchDeg;
            this.prevLength = length; this.targetLength = length;
            this.halfWidth = halfWidth;
            this.enraged = enraged;
            this.spawnTick = clientTick;
            this.updateTick = clientTick;
            this.interpTicks = Math.max(0.5, interpTicks);
            this.expireTick = clientTick + holdTicks;
        }

        void refresh(double x, double y, double z, float yawDeg, float pitchDeg,
                     float length, float halfWidth, boolean enraged,
                     long clientTick, double interpTicks, double holdTicks) {
            float t = Mth.clamp((float) ((clientTick - this.updateTick) / Math.max(0.5, this.interpTicks)), 0.0f, 1.0f);
            this.prevX = Mth.lerp(t, this.prevX, this.targetX);
            this.prevY = Mth.lerp(t, this.prevY, this.targetY);
            this.prevZ = Mth.lerp(t, this.prevZ, this.targetZ);
            float curYaw = Mth.lerp(t, this.prevYaw, this.targetYaw);
            this.prevYaw = curYaw;
            this.targetYaw = curYaw + Mth.wrapDegrees(yawDeg - curYaw);
            this.prevPitch = Mth.lerp(t, this.prevPitch, this.targetPitch);
            this.targetPitch = pitchDeg;
            this.prevLength = Mth.lerp(t, this.prevLength, this.targetLength);
            this.targetLength = length;
            this.targetX = x; this.targetY = y; this.targetZ = z;
            this.halfWidth = halfWidth;
            this.enraged = enraged;
            this.updateTick = clientTick;
            this.interpTicks = Math.max(0.5, interpTicks);
            this.expireTick = clientTick + holdTicks;
        }
    }

    /** Mũi lao năng lượng đỏ rực bắn từ vòng phép trên không xuống đất (Diệt Long Tinh Quang Trận). */
    private static final class EnergySpearBolt {
        final double x, y, z;
        final float dirX, dirY, dirZ, totalDist;
        final long startTick;
        final float durationTicks;

        EnergySpearBolt(double x, double y, double z, float dirX, float dirY, float dirZ,
                        float totalDist, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.dirX = dirX; this.dirY = dirY; this.dirZ = dirZ;
            this.totalDist = totalDist;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    /** Dải lụa ánh sáng đỏ rực kéo dọc đầu cánh khi lướt Huyết Dực Xung Kích. */
    private static final class WingRibbonSegment {
        final double x, y, z;
        final float yawDeg, length;
        final long startTick;
        final float durationTicks;

        WingRibbonSegment(double x, double y, double z, float yawDeg, float length, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg;
            this.length = length;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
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
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.size = size;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    private static final List<FlatMagicCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<GroundCrack> CRACKS = new ArrayList<>();
    private static final List<VerticalCircles> VERT_CIRCLES = new ArrayList<>();
    private static final List<CrimsonSlashArc> SLASHES = new ArrayList<>();
    private static final List<DragonFlameStream> FLAME_STREAMS = new ArrayList<>();
    private static final List<EnergySpearBolt> SPEARS = new ArrayList<>();
    private static final List<WingRibbonSegment> RIBBONS = new ArrayList<>();
    private static final List<SharpSpark> SPARKS = new ArrayList<>();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final float[] ROAR_Z_OFFSETS = { 0.0f, 3.2f, 6.2f };
    private static final float[] ROAR_MULTS = { 1.00f, 0.70f, 0.45f };

    private CinderDragonVfxRenderer() {}

    public static void clear() {
        FLAT_CIRCLES.clear();
        CRACKS.clear();
        VERT_CIRCLES.clear();
        SLASHES.clear();
        FLAME_STREAMS.clear();
        SPEARS.clear();
        RIBBONS.clear();
        SPARKS.clear();
    }

    private static void upsertFlameStream(double x, double y, double z, float yawDeg, float pitchDeg,
                                          float length, float halfWidth, boolean enraged,
                                          long clientTick, double interpTicks, double holdTicks) {
        for (DragonFlameStream fs : FLAME_STREAMS) {
            double dx = fs.targetX - x;
            double dy = fs.targetY - y;
            double dz = fs.targetZ - z;
            if (dx * dx + dy * dy + dz * dz <= 26.0 * 26.0) {
                double dt = Math.max(1.0, clientTick - fs.updateTick);
                double adaptiveInterp = Mth.clamp(dt * 1.1, 1.15, Math.max(1.2, interpTicks));
                fs.refresh(x, y, z, yawDeg, pitchDeg, length, halfWidth, enraged, clientTick, adaptiveInterp, holdTicks);
                return;
            }
        }
        FLAME_STREAMS.add(new DragonFlameStream(
                x, y, z, yawDeg, pitchDeg, length, halfWidth, enraged, clientTick, interpTicks, holdTicks));
    }

    public static void handlePayload(ClientLevel level, CinderDragonVfxPayload p, long clientTick) {
        float yawDeg = computeYawDeg(p.dirX(), p.dirZ());
        float horiz = (float) Math.hypot(p.dirX(), p.dirZ());
        float pitchDeg = horiz > 1e-4f ? (float) (-Mth.atan2(p.dirY(), horiz) * Mth.RAD_TO_DEG) : 0.0f;
        float rad = Math.max(1.0f, p.radius());

        switch (p.kind()) {
            // --- II. 6 ĐÒN ĐÁNH THƯỜNG (VFX DUY NHẤT, SẠCH SẼ — KHÔNG KHÓI, KHÔNG VÒNG PHÉP) ---
            case CinderDragonVfxPayload.KIND_CRIMSON_CLAW -> {
                // 3 vệt cào mảnh màu đỏ tươi lướt dọc theo đầu móng vuốt (r=11b)!
                for (int i = -1; i <= 1; i++) {
                    SLASHES.add(new CrimsonSlashArc(
                            p.x(), p.y() + i * 0.85, p.z(),
                            yawDeg, 0.0f, -38.0f + i * 3.5f,
                            rad * 0.45f, rad * 0.96f, -68.0f, +68.0f, i * 0.45f,
                            215, 22, 30, 255, 72, 48,
                            clientTick, 8.5f));
                }
            }
            case CinderDragonVfxPayload.KIND_TWIN_CLAW_X -> {
                // 2 vệt chém chữ X màu đỏ-đen giao nhau sắc lẹm!
                boolean secondHit = p.dirY() > 0.5f;
                float roll = secondHit ? -46.0f : +42.0f;
                float sDeg = secondHit ? +72.0f : -72.0f;
                float eDeg = secondHit ? -72.0f : +72.0f;
                SLASHES.add(new CrimsonSlashArc(
                        p.x(), p.y(), p.z(),
                        yawDeg, 0.0f, roll,
                        rad * 0.40f, rad * 0.96f, sDeg, eDeg, 0.0f,
                        32, 4, 10, 245, 26, 36,
                        clientTick, 9.0f));
            }
            case CinderDragonVfxPayload.KIND_PREDATOR_BITE_RING -> {
                // Tia lửa đỏ sắc nét lóe tại hàm khi cắn trúng (không dùng vòng tròn mở rộng phẳng)
                spawnSparkBurst(p.x(), p.y(), p.z(), 12, 0.30f, 0.24f, 248, 42, 34, clientTick);
            }
            case CinderDragonVfxPayload.KIND_CRESCENT_TAIL -> {
                // 1 dải vệt chém dài màu đỏ sẫm quét ngang sát cỏ (cung 200°, r=16b)!
                SLASHES.add(new CrimsonSlashArc(
                        p.x(), p.y(), p.z(),
                        yawDeg, 0.0f, 0.0f,
                        rad * 0.58f, rad * 1.02f, -104.0f, +104.0f, 0.0f,
                        156, 12, 22, 232, 32, 38,
                        clientTick, 10.5f));
            }
            case CinderDragonVfxPayload.KIND_STRAIGHT_TAIL_CRACK -> {
                // 1 đường nứt sáng đỏ thẳng tắp tại điểm chóp đuôi chạm đất!
                CRACKS.add(new GroundCrack(p.x(), p.y(), p.z(), rad * 1.15f, -yawDeg, true, clientTick, 60.0f));
            }
            case CinderDragonVfxPayload.KIND_HORN_CRESCENT_UP -> {
                // 1 vệt sáng hình trăng khuyết hất thẳng lên trời!
                SLASHES.add(new CrimsonSlashArc(
                        p.x(), p.y(), p.z(),
                        yawDeg, 0.0f, 90.0f,
                        rad * 0.42f, rad * 1.00f, -84.0f, +78.0f, 0.0f,
                        220, 26, 36, 255, 198, 62,
                        clientTick, 8.5f));
            }

            // --- III. 4 KỸ NĂNG ĐẶC BIỆT (VÒNG PHÉP THUẬT 2D FAIRY TAIL & NĂNG LƯỢNG ĐẶC) ---
            case CinderDragonVfxPayload.KIND_ROAR_CIRCLES -> {
                // 3 vòng phép 2D kiểu Fairy Tail xếp thẳng hàng dọc trục bắn: 4.0b, 2.8b, 1.8b!
                VERT_CIRCLES.add(new VerticalCircles(p.x(), p.y(), p.z(), yawDeg, pitchDeg,
                        rad, 3, true, clientTick, 18.0f));
            }
            case CinderDragonVfxPayload.KIND_ROAR_BEAM -> {
                // Luồng lửa rồng thực tế UV-Scrolling mở rộng dạng hình nón + chữ X (dài 35–40b, không khối laser đặc!)
                upsertFlameStream(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad,
                        p.enraged() ? 3.25f : 2.95f, p.enraged(), clientTick, 2.2, 7.0);
            }
            case CinderDragonVfxPayload.KIND_GRAVITY_SLAM_CIRCLE -> {
                // Đại ma pháp trận 2D phẳng kiểu Fairy Tail (Y + 0.03, mở 2 -> 18 blocks trong 0.4s = 8t, xoay chậm 1.5s = 30t)!
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, rad, 0.030f, clientTick, 8.0f, 38.0f));
            }
            case CinderDragonVfxPayload.KIND_STARFALL_CIRCLE -> {
                // 1 trong 7 vòng phép 2D nhỏ kiểu Fairy Tail trên không (cao 12b, r=2.5b, xoay tụ lực 0.6s+)!
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.5f, rad, 0.0f, clientTick, 6.0f, 30.0f));
            }
            case CinderDragonVfxPayload.KIND_STARFALL_SPEAR -> {
                // Mũi lao năng lượng đỏ rực lao thẳng xuống vị trí người chơi!
                SPEARS.add(new EnergySpearBolt(p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ(), rad, clientTick, 7.0f));
            }
            case CinderDragonVfxPayload.KIND_STARFALL_IMPACT -> {
                // Vòng phép thuật 2D kiểu Fairy Tail nhỏ + tia lửa đỏ cam ngay tại điểm Tia Lửa chạm đất (không vòng tròn trơn!)
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.65f, rad, 0.035f, clientTick, 4.5f, 22.0f));
                spawnSparkBurst(p.x(), p.y() + 0.35, p.z(), 12, 0.32f, 0.24f, 255, 138, 34, clientTick);
            }
            case CinderDragonVfxPayload.KIND_BLITZ_LAUNCH_CIRCLE -> {
                // 1 vòng phép 2D thẳng đứng kiểu Fairy Tail (bán kính 6b) trước ngực làm bệ phóng!
                VERT_CIRCLES.add(new VerticalCircles(p.x(), p.y(), p.z(), yawDeg, 0.0f,
                        rad, 1, false, clientTick, 22.0f));
            }
            case CinderDragonVfxPayload.KIND_BLITZ_WING_RIBBON -> {
                // Dải lụa ánh sáng đỏ rực sắc lẹm dọc hai đầu cánh suốt quá trình lướt!
                RIBBONS.add(new WingRibbonSegment(p.x(), p.y(), p.z(), yawDeg, rad, clientTick, 9.0f));
            }

            // --- IV. 3 KIỂU ĐỠ ĐÒN & PHẢN CÔNG ---
            case CinderDragonVfxPayload.KIND_AEGIS_SHIELD_CIRCLE -> {
                // 1 vòng phép 2D lớn kiểu Fairy Tail màu đỏ vàng (bán kính 5b) chắn ngang trước 2 cánh!
                VERT_CIRCLES.add(new VerticalCircles(p.x(), p.y(), p.z(), yawDeg, 0.0f,
                        rad, 1, false, clientTick, 20.0f));
            }
            case CinderDragonVfxPayload.KIND_AEGIS_REFLECT_FLASH -> {
                VERT_CIRCLES.add(new VerticalCircles(p.x(), p.y(), p.z(), yawDeg, 0.0f,
                        rad * 0.70f, 1, false, clientTick, 8.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 12, 0.28f, 0.26f, 255, 206, 62, clientTick);
            }
            case CinderDragonVfxPayload.KIND_HORN_PARRY_CIRCLE -> {
                // 1 vòng phép nhỏ kiểu Fairy Tail + tia lửa đỏ ngay tại điểm va chạm trên sừng!
                VERT_CIRCLES.add(new VerticalCircles(p.x(), p.y(), p.z(), yawDeg, 0.0f,
                        rad * 0.72f, 1, false, clientTick, 10.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 16, 0.36f, 0.28f, 255, 48, 36, clientTick);
                spawnSparkBurst(p.x(), p.y(), p.z(), 8, 0.26f, 0.24f, 255, 214, 72, clientTick);
            }
            case CinderDragonVfxPayload.KIND_GALE_REPULSE_RING -> {
                // Vòng ma pháp trận 2D Fairy Tail gọn gàng dưới chân khi Bạo Phong Bật Nhảy (bỏ vòng tròn trơn!)
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, rad, 0.030f, clientTick, 5.0f, 18.0f));
                spawnSparkBurst(p.x(), p.y() + 0.8, p.z(), 14, 0.38f, 0.24f, 255, 128, 128, clientTick);
            }

            // --- V. PHASE 2 "HỎA LONG VÔ FORM", VỆT CHÁY & CHẾT ---
            case CinderDragonVfxPayload.KIND_PHASE_BURST -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, rad * 0.95f, 0.03f, clientTick, 8.0f, 40.0f));
                spawnSparkBurst(p.x(), p.y() + 1.8, p.z(), 20, 0.38f, 0.30f, 255, 196, 48, clientTick);
            }
            case CinderDragonVfxPayload.KIND_FIRE_PATCH -> {
                // Đã xóa hoàn toàn vòng tròn phẳng mở rộng trên đất; chỉ giữ lửa cháy thật (`Blocks.FIRE`) & hạt `FLAME`!
            }
            case CinderDragonVfxPayload.KIND_DEATH_BURST -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, rad * 0.95f, 0.03f, clientTick, 10.0f, 44.0f));
                spawnSparkBurst(p.x(), p.y() + 1.5, p.z(), 20, 0.28f, 0.30f, 235, 52, 36, clientTick);
            }
            case CinderDragonVfxPayload.KIND_SKYFALL_STRIP -> {
                double len = Math.max(1.0, Math.hypot(p.dirX(), p.dirZ()));
                double ux = p.dirX() / len;
                double uz = p.dirZ() / len;
                for (int i = -1; i <= 1; i++) {
                    double off = i * (rad * 0.42);
                    FLAT_CIRCLES.add(new FlatMagicCircle(
                            p.x() + ux * off, p.y(), p.z() + uz * off,
                            rad * 0.22f, rad * 0.32f, 0.03f, clientTick, 5.0f, 16.0f));
                }
            }
            case CinderDragonVfxPayload.KIND_BEAM_CHARGE -> {
                VERT_CIRCLES.add(new VerticalCircles(p.x(), p.y(), p.z(), yawDeg, pitchDeg,
                        3.6f, 3, true, clientTick, 10.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 10, 0.22f, 0.22f, 255, 206, 68, clientTick);
            }
            case CinderDragonVfxPayload.KIND_BEAM_STREAM -> {
                // Phase 2 Scorched Earth Breath: giữ vòng phép Fairy Tail trước mõm + phun luồng lửa UV-Scrolling thực tế!
                VERT_CIRCLES.add(new VerticalCircles(p.x(), p.y(), p.z(), yawDeg, pitchDeg,
                        3.6f, 3, true, clientTick, 8.0f));
                upsertFlameStream(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad, 3.45f, true, clientTick, 3.6, 8.5);
                spawnSparkBurst(p.x(), p.y(), p.z(), 6, 0.28f, 0.22f, 255, 165, 42, clientTick);
            }
            case CinderDragonVfxPayload.KIND_DIVE_TARGET -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), rad * 0.72f, rad * 0.95f, 0.03f, clientTick, 6.0f, 14.0f));
            }
            case CinderDragonVfxPayload.KIND_DIVE_IMPACT -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, rad * 0.95f, 0.03f, clientTick, 8.0f, 30.0f));
                CRACKS.add(new GroundCrack(p.x(), p.y(), p.z(), rad * 0.85f, (clientTick * 37) % 360, false, clientTick, 70.0f));
                spawnSparkBurst(p.x(), p.y() + 0.8, p.z(), 16, 0.36f, 0.28f, 255, 168, 38, clientTick);
            }
            case CinderDragonVfxPayload.KIND_SUPERNOVA_CHARGE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), rad * 0.78f, rad * 0.95f, 0.03f, clientTick, 6.0f, 14.0f));
                spawnSparkBurst(p.x(), p.y() + 2.5, p.z(), 12, 0.30f, 0.26f, 255, 72, 34, clientTick);
            }
            case CinderDragonVfxPayload.KIND_SUPERNOVA_BURST -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, rad * 1.05f, 0.03f, clientTick, 8.0f, 44.0f));
                CRACKS.add(new GroundCrack(p.x(), p.y(), p.z(), rad * 0.85f, (clientTick * 61) % 360, false, clientTick, 90.0f));
                spawnSparkBurst(p.x(), p.y() + 2.0, p.z(), 24, 0.44f, 0.34f, 255, 196, 52, clientTick);
            }
            case CinderDragonVfxPayload.KIND_EMBER_TARGET -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), rad * 0.72f, rad * 0.92f, 0.03f, clientTick, 6.0f, 24.0f));
            }
            case CinderDragonVfxPayload.KIND_EMBER_IMPACT -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.8f, rad * 0.95f, 0.03f, clientTick, 5.0f, 22.0f));
                CRACKS.add(new GroundCrack(p.x(), p.y(), p.z(), rad * 0.78f, (clientTick * 43) % 360, false, clientTick, 50.0f));
                spawnSparkBurst(p.x(), p.y() + 0.6, p.z(), 12, 0.30f, 0.26f, 255, 165, 36, clientTick);
            }
            default -> {}
        }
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
            double pitch = ((i % 3) - 1) * 0.32;
            float vx = (float) (Math.cos(ang) * speed);
            float vy = (float) (Math.sin(pitch) * speed + 0.05f);
            float vz = (float) (Math.sin(ang) * speed);
            SPARKS.add(new SharpSpark(x, y, z, vx, vy, vz, size, r, g, b, clientTick, 7.5f));
        }
    }

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && CRACKS.isEmpty() && VERT_CIRCLES.isEmpty()
                && SLASHES.isEmpty() && FLAME_STREAMS.isEmpty() && SPEARS.isEmpty()
                && RIBBONS.isEmpty() && SPARKS.isEmpty()) {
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
        CRACKS.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        VERT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        SLASHES.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        FLAME_STREAMS.removeIf(fs -> now >= fs.expireTick);
        SPEARS.removeIf(sp -> (now - sp.startTick) >= sp.durationTicks);
        RIBBONS.removeIf(r -> (now - r.startTick) >= r.durationTicks);
        SPARKS.removeIf(sp -> (now - sp.startTick) >= sp.durationTicks);

        // PASS 1: VẾT NỨT ĐẤT (nứt tỏa tròn & đường nứt đỏ thẳng tắp cho Thiết Vĩ Giáng Thiên)
        if (!CRACKS.isEmpty()) {
            boolean hasRadial = false, hasStraight = false;
            for (GroundCrack c : CRACKS) {
                if (c.straightLine) hasStraight = true;
                else hasRadial = true;
            }
            if (hasRadial) {
                renderCracksPass(poseStack, consumers.getBuffer(CinderRenderTypes.GROUND_CRACK), camera, camPos, now, false);
            }
            if (hasStraight) {
                renderCracksPass(poseStack, consumers.getBuffer(CinderRenderTypes.STRAIGHT_CRACK), camera, camPos, now, true);
            }
        }

        // PASS 2: VÒNG MA PHÁP TRẬN 2D FAIRY TAIL (Vòng rune ngoài + Ngôi sao 8 cánh trong xoay ngược chiều!)
        if (!FLAT_CIRCLES.isEmpty() || !VERT_CIRCLES.isEmpty()) {
            VertexConsumer outerVc = consumers.getBuffer(CinderRenderTypes.MAGIC_OUTER);
            renderFlatCirclesPass(poseStack, outerVc, camera, camPos, now, true);
            renderVerticalCirclesPass(poseStack, outerVc, camera, camPos, now, true);

            VertexConsumer innerVc = consumers.getBuffer(CinderRenderTypes.MAGIC_INNER);
            renderFlatCirclesPass(poseStack, innerVc, camera, camPos, now, false);
            renderVerticalCirclesPass(poseStack, innerVc, camera, camPos, now, false);
        }

        // PASS 3: LUỒNG LỬA RỒNG UV-SCROLLING (Hình nón mở rộng + 2 cặp mặt phẳng bắt chéo chữ X, nền alpha trong suốt!)
        if (!FLAME_STREAMS.isEmpty()) {
            renderFlameStreamsPass(poseStack, consumers.getBuffer(CinderRenderTypes.FLAME_STREAM), frustum, camera, camPos, now, false);
            renderFlameStreamsPass(poseStack, consumers.getBuffer(CinderRenderTypes.FLAME_CORE), frustum, camera, camPos, now, true);
        }

        // PASS 4: BODY (Vệt chém sắc nét, thân mũi lao, dải lụa cánh)
        if (!SLASHES.isEmpty() || !SPEARS.isEmpty() || !RIBBONS.isEmpty()) {
            VertexConsumer bodyVc = consumers.getBuffer(CinderRenderTypes.BODY);
            renderSlashesPass(poseStack, bodyVc, camera, camPos, now, false);
            renderSpearsPass(poseStack, bodyVc, camera, camPos, now, false);
            renderRibbonsPass(poseStack, bodyVc, camera, camPos, now, false);
        }

        // PASS 5: ADDITIVE GLOW (Lõi sáng vệt chém, mũi lao, dải lụa, tia lửa Parry)
        if (!SLASHES.isEmpty() || !SPEARS.isEmpty()
                || !RIBBONS.isEmpty() || !SPARKS.isEmpty()) {
            VertexConsumer glowVc = consumers.getBuffer(CinderRenderTypes.GLOW);
            renderSlashesPass(poseStack, glowVc, camera, camPos, now, true);
            renderSpearsPass(poseStack, glowVc, camera, camPos, now, true);
            renderRibbonsPass(poseStack, glowVc, camera, camPos, now, true);
            renderSparksPass(poseStack, glowVc, camera, camPos, camera.rotation(), now);
        }
    }

    private static void renderCracksPass(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos, double now, boolean straight) {
        for (GroundCrack c : CRACKS) {
            if (c.straightLine != straight) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, c.x, c.y, c.z, c.radius + 1.0, 116.0)) continue;
            float t = Mth.clamp((float) ((now - c.startTick) / c.durationTicks), 0.0f, 1.0f);
            float pop = SmoothAnimMath.easeOutCubic(Mth.clamp(t / 0.08f, 0.0f, 1.0f));
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.65f) / 0.35f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            poseStack.pushPose();
            poseStack.translate(c.x - camPos.x, c.y + 0.025f - camPos.y, c.z - camPos.z);
            poseStack.mulPose(SCRATCH_Q.rotationY(c.rotDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = poseStack.last().pose();
            addTexturedQuadXZ(vc, mat, c.radius * Mth.lerp(pop, 0.35f, 1.0f), 255, 255, 255, Math.round(245 * fade));
            poseStack.popPose();
        }
    }

    private static void renderFlatCirclesPass(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos,
                                              double now, boolean outerLayer) {
        for (FlatMagicCircle c : FLAT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, c.x, c.y, c.z, Math.max(c.startRadius, c.endRadius) + 1.5, 132.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
            float expand = SmoothAnimMath.easeOutCubic(Mth.clamp(age / Math.max(1.0f, c.expandTicks), 0.0f, 1.0f));
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.68f) / 0.32f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            float curRadius = Mth.lerp(expand, c.startRadius, c.endRadius);
            float rotRad = (outerLayer ? (age * 4.2f) : (-age * 5.8f)) * Mth.DEG_TO_RAD;

            poseStack.pushPose();
            poseStack.translate(c.x - camPos.x, c.y + c.yOffset + (outerLayer ? 0.0f : 0.008f) - camPos.y, c.z - camPos.z);
            poseStack.mulPose(SCRATCH_Q.rotationY(rotRad));
            Matrix4f mat = poseStack.last().pose();
            addTexturedQuadXZ(vc, mat, curRadius, 255, 255, 255, Math.round(248 * fade));
            poseStack.popPose();
        }
    }

    private static void renderVerticalCirclesPass(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos,
                                                  double now, boolean outerLayer) {
        for (VerticalCircles c : VERT_CIRCLES) {
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, c.x, c.y, c.z, c.baseRadius + 7.5, 132.0)) continue;
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
            float fade = SmoothAnimMath.smoothstep(1.0f - Mth.clamp((t - 0.68f) / 0.32f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            poseStack.pushPose();
            poseStack.translate(c.x - camPos.x, c.y - camPos.y, c.z - camPos.z);
            poseStack.mulPose(SCRATCH_Q.rotationY(-c.yawDeg * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationX(c.pitchDeg * Mth.DEG_TO_RAD));

            int rings = Math.max(1, Math.min(3, c.ringCount));
            for (int i = 0; i < rings; i++) {
                float open = SmoothAnimMath.easeOutCubic(Mth.clamp((age - i * 1.4f) / 3.0f, 0.0f, 1.0f));
                if (open <= 0.01f) continue;
                float r = c.baseRadius * (rings == 1 ? 1.0f : ROAR_MULTS[i]) * Mth.lerp(open, 0.30f, 1.0f);
                float zOff = (rings == 1) ? 0.0f : ROAR_Z_OFFSETS[i];
                float dir = ((i & 1) == 0 ? 1.0f : -1.0f) * (outerLayer ? 1.0f : -1.45f);
                float rotRad = age * 13.0f * dir * Mth.DEG_TO_RAD;

                poseStack.pushPose();
                poseStack.translate(0.0f, 0.0f, zOff + (outerLayer ? 0.0f : 0.025f));
                poseStack.mulPose(SCRATCH_Q.rotationZ(rotRad));
                Matrix4f mat = poseStack.last().pose();
                addTexturedQuadXY(vc, mat, r, 0.0f, 255, 255, 255, Math.round(250 * open * fade));
                poseStack.popPose();
            }
            poseStack.popPose();
        }
    }

    private static void renderSlashesPass(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos, double now, boolean glowPass) {
        for (CrimsonSlashArc s : SLASHES) {
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, s.x, s.y, s.z, s.outerR + 2.0, 116.0)) continue;
            float t = Mth.clamp((float) ((now - s.startTick) / s.durationTicks), 0.0f, 1.0f);
            float headP = Mth.clamp(t / 0.36f, 0.0f, 1.0f);
            float sweepHead = SmoothAnimMath.easeOutCubic(headP);
            float sweepTail = Mth.clamp((t - 0.22f) / 0.78f, 0.0f, 0.94f);
            if (sweepHead <= sweepTail + 0.02f) continue;
            float fade = (t < 0.12f) ? (t / 0.12f) : (1.0f - Mth.clamp((t - 0.38f) / 0.62f, 0.0f, 1.0f));
            if (fade <= 0.01f) continue;

            poseStack.pushPose();
            poseStack.translate(s.x - camPos.x, s.y - camPos.y, s.z - camPos.z);
            poseStack.mulPose(SCRATCH_Q.rotationY(-s.yawDeg * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationX(s.pitchDeg * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = poseStack.last().pose();

            int segs = 24;
            int r = glowPass ? s.glowR : s.bodyR;
            int g = glowPass ? s.glowG : s.bodyG;
            int b = glowPass ? s.glowB : s.bodyB;
            int aMax = Math.round((glowPass ? 245 : 225) * fade);

            float inR = glowPass ? Mth.lerp(0.68f, s.innerR, s.outerR) : s.innerR;
            float outR = glowPass ? s.outerR * 1.02f : s.outerR;

            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float u0 = Mth.lerp(f0, sweepTail, sweepHead);
                float u1 = Mth.lerp(f1, sweepTail, sweepHead);
                float ang0 = Mth.lerp(u0, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                float ang1 = Mth.lerp(u1, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                float w0 = (float) Math.pow(Math.max(0.0f, Mth.sin(f0 * Mth.PI)), 0.55);
                float w1 = (float) Math.pow(Math.max(0.0f, Mth.sin(f1 * Mth.PI)), 0.55);
                float ro0 = Mth.lerp(w0, inR, outR);
                float ro1 = Mth.lerp(w1, inR, outR);
                addQuad(vc, mat,
                        Mth.sin(ang0) * inR, s.yOffset, Mth.cos(ang0) * inR,
                        Mth.sin(ang0) * ro0, s.yOffset, Mth.cos(ang0) * ro0,
                        Mth.sin(ang1) * ro1, s.yOffset, Mth.cos(ang1) * ro1,
                        Mth.sin(ang1) * inR, s.yOffset, Mth.cos(ang1) * inR,
                        r, g, b, Math.round(aMax * w0), Math.round(aMax * w1));
            }
            poseStack.popPose();
        }
    }

    /**
     * Luồng lửa rồng thực tế UV-Scrolling (thay thế hoàn toàn chùm laser đặc khối):
     * - Lớp ngoài (`!corePass`, `cinder_flame_stream.png`, `entityTranslucentEmissive`): hình nón mở rộng 12 cạnh chia 8 đốt
     *   kết hợp 2 mặt phẳng bắt chéo hình chữ X (±45°), cuộn UV liên tục dọc chiều dài để tạo lưỡi lửa đỏ-cam phun trào từ mõm rồng.
     * - Lớp lõi (`corePass`, `cinder_flame_core.png`, `eyes` additive): 2 mặt phẳng X (0°/90°) + nón lõi vàng rực cuộn UV nhanh hơn.
     */
    private static void renderFlameStreamsPass(PoseStack poseStack, VertexConsumer vc, Frustum frustum, Camera camera,
                                               Vec3 camPos, double now, boolean corePass) {
        final int slices = 8;
        for (DragonFlameStream fs : FLAME_STREAMS) {
            float it = Mth.clamp((float) ((now - fs.updateTick) / Math.max(0.5, fs.interpTicks)), 0.0f, 1.0f);
            double cx = SmoothAnimMath.lerp(it, fs.prevX, fs.targetX);
            double cy = SmoothAnimMath.lerp(it, fs.prevY, fs.targetY);
            double cz = SmoothAnimMath.lerp(it, fs.prevZ, fs.targetZ);
            float cyaw = Mth.lerp(it, fs.prevYaw, fs.targetYaw);
            float cpitch = Mth.lerp(it, fs.prevPitch, fs.targetPitch);
            float baseLen = Mth.lerp(it, fs.prevLength, fs.targetLength);

            float openFrac = Mth.clamp((float) ((now - fs.spawnTick) / 3.5), 0.0f, 1.0f);
            float openEase = SmoothAnimMath.easeOutCubic(openFrac);
            float fadeOut = SmoothAnimMath.smoothstep(Mth.clamp((float) ((fs.expireTick - now) / 5.0), 0.0f, 1.0f));
            float env = Math.min(Mth.clamp(openFrac * 1.4f, 0.0f, 1.0f), fadeOut);
            if (env <= 0.01f) continue;

            float curLen = Math.max(2.0f, baseLen * (0.18f + 0.82f * openEase));
            float yawRad = cyaw * Mth.DEG_TO_RAD;
            float pitchRad = cpitch * Mth.DEG_TO_RAD;
            float cosP = Mth.cos(pitchRad);
            double midX = cx - Mth.sin(yawRad) * cosP * (curLen * 0.5);
            double midY = cy - Mth.sin(pitchRad) * (curLen * 0.5);
            double midZ = cz + Mth.cos(yawRad) * cosP * (curLen * 0.5);
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, camPos, midX, midY, midZ, curLen * 0.55 + fs.halfWidth + 2.0, 148.0)) {
                continue;
            }

            poseStack.pushPose();
            poseStack.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
            poseStack.mulPose(SCRATCH_Q.rotationY(-yawRad));
            poseStack.mulPose(SCRATCH_Q.rotationX(pitchRad));
            Matrix4f mat = poseStack.last().pose();

            if (!corePass) {
                // 1. Hình nón lửa mở rộng dần từ mõm rồng (~0.55b) ra xa (~halfWidth * 1.15)
                float outerR0 = 0.55f;
                float outerR1 = fs.halfWidth * 1.15f;
                drawScrollingFlameCone(vc, mat, 12, slices, outerR0, outerR1, curLen,
                        3.0f, 0.145f, (float) (now * 0.34), (float) (now * 0.08),
                        255, fs.enraged ? 245 : 235, fs.enraged ? 235 : 220, 232 * env, (float) now);

                // 2. Hai mặt phẳng bắt chéo hình chữ X (±45°) kéo dài suốt luồng lửa để nhìn góc nào cũng dày lửa thực tế!
                drawScrollingCrossPlanes(vc, mat, slices, 0.48f, fs.halfWidth * 1.08f, curLen * 0.98f,
                        45.0f * Mth.DEG_TO_RAD, 1.5f, 0.165f, (float) (now * 0.42),
                        255, 240, 225, 215 * env, (float) now);
            } else {
                // 3. Cặp mặt phẳng X lõi lửa vàng rực (0° & 90°, xen kẽ cặp ±45°) — additive glow cuộn UV tốc độ cao!
                int cg = fs.enraged ? 248 : 235;
                int cb = fs.enraged ? 215 : 185;
                drawScrollingCrossPlanes(vc, mat, slices, 0.36f, fs.halfWidth * 0.74f, curLen * 0.94f,
                        0.0f, 1.3f, 0.185f, (float) (now * 0.52),
                        255, cg, cb, 230 * env, (float) now);

                // 4. Nón lõi hỏa diễm trung tâm xoay ngược chiều nhẹ
                drawScrollingFlameCone(vc, mat, 8, slices, 0.28f, fs.halfWidth * 0.48f, curLen * 0.88f,
                        2.0f, 0.21f, (float) (now * 0.60), (float) (-now * 0.14),
                        255, cg, cb, 245 * env, (float) now);
            }
            poseStack.popPose();
        }
    }

    private static float flameProfileRadius(float f, float r0, float r1, float now) {
        // Mở rộng tự nhiên dạng loa phun lửa + gợn sóng nhiệt động dọc chiều dài luồng lửa
        float spread = (float) Math.pow(f, 0.78);
        float billow = 1.0f + 0.07f * Mth.sin(f * 11.0f - now * 0.85f) * Mth.sin(f * Mth.PI);
        return Mth.lerp(spread, r0, r1) * billow;
    }

    private static int flameProfileAlpha(float f, float maxAlpha) {
        float muzzleIn = Mth.clamp(f / 0.09f, 0.28f, 1.0f);
        float tipOut = 1.0f - Mth.clamp((f - 0.66f) / 0.34f, 0.0f, 1.0f);
        return Mth.clamp(Math.round(maxAlpha * muzzleIn * tipOut * tipOut), 0, 255);
    }

    private static void drawScrollingFlameCone(VertexConsumer vc, Matrix4f mat, int sides, int slices,
                                               float rStart, float rEnd, float length,
                                               float uRepeats, float vPerBlock, float vScroll, float spinRad,
                                               int cr, int cg, int cb, float maxAlpha, float now) {
        for (int s = 0; s < slices; s++) {
            float f0 = s / (float) slices;
            float f1 = (s + 1) / (float) slices;
            float z0 = f0 * length;
            float z1 = f1 * length;
            float rad0 = flameProfileRadius(f0, rStart, rEnd, now);
            float rad1 = flameProfileRadius(f1, rStart, rEnd, now);
            int a0 = flameProfileAlpha(f0, maxAlpha);
            int a1 = flameProfileAlpha(f1, maxAlpha);
            if (a0 <= 1 && a1 <= 1) continue;

            float v0 = z0 * vPerBlock - vScroll;
            float v1 = z1 * vPerBlock - vScroll;

            for (int i = 0; i < sides; i++) {
                float ang0 = spinRad + (i * Mth.TWO_PI) / sides;
                float ang1 = spinRad + ((i + 1) * Mth.TWO_PI) / sides;
                float c0 = Mth.cos(ang0), s0 = Mth.sin(ang0);
                float c1 = Mth.cos(ang1), s1 = Mth.sin(ang1);
                float u0 = (uRepeats * i) / sides;
                float u1 = (uRepeats * (i + 1)) / sides;
                addUvQuad(vc, mat,
                        c0 * rad0, s0 * rad0, z0, u0, v0,
                        c1 * rad0, s1 * rad0, z0, u1, v0,
                        c1 * rad1, s1 * rad1, z1, u1, v1,
                        c0 * rad1, s0 * rad1, z1, u0, v1,
                        cr, cg, cb, a0, a1);
            }
        }
    }

    private static void drawScrollingCrossPlanes(VertexConsumer vc, Matrix4f mat, int slices,
                                                 float wStart, float wEnd, float length,
                                                 float baseAngleRad, float uSpan, float vPerBlock, float vScroll,
                                                 int cr, int cg, int cb, float maxAlpha, float now) {
        for (int plane = 0; plane < 2; plane++) {
            float ang = baseAngleRad + plane * Mth.HALF_PI;
            float ux = Mth.cos(ang);
            float uy = Mth.sin(ang);
            float uOff = plane * 0.43f;
            float planeScroll = vScroll + plane * 0.37f;

            for (int s = 0; s < slices; s++) {
                float f0 = s / (float) slices;
                float f1 = (s + 1) / (float) slices;
                float z0 = f0 * length;
                float z1 = f1 * length;
                float hw0 = flameProfileRadius(f0, wStart, wEnd, now + plane * 1.7f);
                float hw1 = flameProfileRadius(f1, wStart, wEnd, now + plane * 1.7f);
                int a0 = flameProfileAlpha(f0, maxAlpha);
                int a1 = flameProfileAlpha(f1, maxAlpha);
                if (a0 <= 1 && a1 <= 1) continue;

                float v0 = z0 * vPerBlock - planeScroll;
                float v1 = z1 * vPerBlock - planeScroll;
                addUvQuad(vc, mat,
                        -ux * hw0, -uy * hw0, z0, uOff, v0,
                        +ux * hw0, +uy * hw0, z0, uOff + uSpan, v0,
                        +ux * hw1, +uy * hw1, z1, uOff + uSpan, v1,
                        -ux * hw1, -uy * hw1, z1, uOff, v1,
                        cr, cg, cb, a0, a1);
            }
        }
    }

    private static void addUvQuad(VertexConsumer vc, Matrix4f mat,
                                  float x0, float y0, float z0, float u0, float v0,
                                  float x1, float y1, float z1, float u1, float v1,
                                  float x2, float y2, float z2, float u2, float v2,
                                  float x3, float y3, float z3, float u3, float v3,
                                  int r, int g, int b, int a0, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a0).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a0).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a1).setUv(u2, v2)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a1).setUv(u3, v3)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** Mũi lao năng lượng đỏ rực phóng thẳng từ vòng phép trên không xuống đất (Diệt Long Tinh Quang Trận). */
    private static void renderSpearsPass(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos, double now, boolean glowPass) {
        for (EnergySpearBolt sp : SPEARS) {
            float t = Mth.clamp((float) ((now - sp.startTick) / sp.durationTicks), 0.0f, 1.0f);
            float headDist = t * sp.totalDist;
            float spearLen = Math.min(7.5f, sp.totalDist * 0.55f);
            float tailDist = Math.max(0.0f, headDist - spearLen);
            float fade = 1.0f - Mth.clamp((t - 0.80f) / 0.20f, 0.0f, 1.0f);
            if (fade <= 0.01f) continue;

            double sx = sp.x + sp.dirX * tailDist;
            double sy = sp.y + sp.dirY * tailDist;
            double sz = sp.z + sp.dirZ * tailDist;
            float segLen = Math.max(0.5f, headDist - tailDist);
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, sx + sp.dirX * segLen * 0.5, sy + sp.dirY * segLen * 0.5, sz + sp.dirZ * segLen * 0.5, segLen * 0.6 + 1.0, 128.0)) {
                continue;
            }

            float yawRad = computeYawDeg(sp.dirX, sp.dirZ) * Mth.DEG_TO_RAD;
            float horiz = (float) Math.hypot(sp.dirX, sp.dirZ);
            float pitchRad = (float) (-Mth.atan2(sp.dirY, Math.max(1e-4f, horiz)));

            poseStack.pushPose();
            poseStack.translate(sx - camPos.x, sy - camPos.y, sz - camPos.z);
            poseStack.mulPose(SCRATCH_Q.rotationY(-yawRad));
            poseStack.mulPose(SCRATCH_Q.rotationX(pitchRad));
            Matrix4f mat = poseStack.last().pose();

            float rTail = glowPass ? 0.16f : 0.34f;
            float rTip = glowPass ? 0.04f : 0.08f;
            int cr = glowPass ? 255 : 228;
            int cg = glowPass ? 210 : 24;
            int cb = glowPass ? 82 : 30;
            drawTube(vc, mat, 8, rTail, rTip, segLen, (float) (now * 0.6), cr, cg, cb, Math.round(235 * fade), Math.round(255 * fade));
            poseStack.popPose();
        }
    }

    /** 2 dải lụa ánh sáng đỏ rực kéo dọc hai đầu cánh suốt quá trình lướt Huyết Dực Xung Kích. */
    private static void renderRibbonsPass(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos, double now, boolean glowPass) {
        for (WingRibbonSegment rb : RIBBONS) {
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, rb.x, rb.y, rb.z, rb.length + 1.5, 112.0)) continue;
            float t = Mth.clamp((float) ((now - rb.startTick) / rb.durationTicks), 0.0f, 1.0f);
            float fade = 1.0f - t;
            if (fade <= 0.01f) continue;

            poseStack.pushPose();
            poseStack.translate(rb.x - camPos.x, rb.y - camPos.y, rb.z - camPos.z);
            poseStack.mulPose(SCRATCH_Q.rotationY(-rb.yawDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = poseStack.last().pose();

            float halfW = glowPass ? 0.32f : 0.68f;
            int cr = glowPass ? 255 : 225;
            int cg = glowPass ? 180 : 18;
            int cb = glowPass ? 64 : 28;
            int aFront = Math.round((glowPass ? 250 : 220) * fade);
            int aBack = Math.round(30 * fade);
            // Dải lụa phẳng ngang & đứng giao nhau kéo dọc phía sau đầu cánh
            addQuad(vc, mat, -halfW, 0.0f, 0.0f, +halfW, 0.0f, 0.0f,
                    +halfW * 0.4f, 0.0f, -rb.length, -halfW * 0.4f, 0.0f, -rb.length, cr, cg, cb, aFront, aBack);
            addQuad(vc, mat, 0.0f, -halfW, 0.0f, 0.0f, +halfW, 0.0f,
                    0.0f, +halfW * 0.4f, -rb.length, 0.0f, -halfW * 0.4f, -rb.length, cr, cg, cb, aFront, aBack);
            poseStack.popPose();
        }
    }

    private static void renderSparksPass(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos,
                                         Quaternionf camRot, double now) {
        for (SharpSpark sp : SPARKS) {
            float age = (float) (now - sp.startTick);
            float t = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
            float fade = 1.0f - t;
            if (fade <= 0.01f) continue;
            double sx = sp.ox + sp.vx * age;
            double sy = sp.oy + sp.vy * age;
            double sz = sp.oz + sp.vz * age;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, sx, sy, sz, sp.size + 0.5, 84.0)) continue;

            poseStack.pushPose();
            poseStack.translate(sx - camPos.x, sy - camPos.y, sz - camPos.z);
            poseStack.mulPose(camRot);
            Matrix4f mat = poseStack.last().pose();

            float s = sp.size * (0.55f + 0.65f * fade);
            float thin = s * 0.20f;
            int a = Math.round(245 * fade);
            addQuad(vc, mat, -thin, -s, 0, thin, -s, 0, thin, s, 0, -thin, s, 0, sp.r, sp.g, sp.b, a, a);
            addQuad(vc, mat, -s, -thin, 0, s, -thin, 0, s, thin, 0, -s, thin, 0, sp.r, sp.g, sp.b, a, a);
            poseStack.popPose();
        }
    }

    private static void drawTube(VertexConsumer vc, Matrix4f mat, int sides,
                                 float startR, float endR, float length, float spinRad,
                                 int r, int g, int b, int aNear, int aFar) {
        for (int i = 0; i < sides; i++) {
            float a0 = spinRad + i * Mth.TWO_PI / sides;
            float a1 = spinRad + (i + 1) * Mth.TWO_PI / sides;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            addQuad(vc, mat,
                    c0 * startR, s0 * startR, 0.0f,
                    c1 * startR, s1 * startR, 0.0f,
                    c1 * endR, s1 * endR, length,
                    c0 * endR, s0 * endR, length,
                    r, g, b, aNear, aFar);
        }
    }

    private static void addTexturedQuadXZ(VertexConsumer vc, Matrix4f mat, float halfSize,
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

    private static void addTexturedQuadXY(VertexConsumer vc, Matrix4f mat, float halfSize, float z,
                                          int r, int g, int b, int a) {
        vc.addVertex(mat, -halfSize, -halfSize, z).setColor(r, g, b, a).setUv(0.0f, 1.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +halfSize, -halfSize, z).setColor(r, g, b, a).setUv(1.0f, 1.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +halfSize, +halfSize, z).setColor(r, g, b, a).setUv(1.0f, 0.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, -halfSize, +halfSize, z).setColor(r, g, b, a).setUv(0.0f, 0.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    private static void addQuad(VertexConsumer vc, Matrix4f mat,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                int r, int g, int b, int a0, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a0).setUv(0.0f, 0.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a0).setUv(0.0f, 1.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a1).setUv(1.0f, 1.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a1).setUv(1.0f, 0.0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}

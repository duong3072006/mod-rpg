package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.network.JormungandrVfxPayload;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX Anime Sắc Nét cho Boss Rắn Hổ Mang Thần Thoại Jörmungandr v4:
 * - Phong cách Orochimaru/Manda (Naruto), Cobra (Fairy Tail) & Midir/Rykard:
 *   + 5 Đòn Đánh Thường: chỉ vệt chém/cắn mảnh tím đen - đỏ thẫm & đường nứt tím (0 khói mù!).
 *   + 8 Kỹ Năng Đặc Biệt: vòng phép 2D Fairy Tail sắc nét, luồng lửa độc tím-đỏ UV-Scrolling 35b,
 *     7 vòng phép trời & 7 mũi nanh, đại trận 14b & gai vảy đen trồi mặt đất, kiếm khí chữ X 30b,
 *     2 bóng ma rắn kẹp sườn, ánh nhìn Gorgon hình nón đỏ 22b & đại vụ nổ Tận Thế 18b!
 *   + 3 Thế Đỡ Đòn & Phản Công: khiên vòng phép Bạnh Cổ, tia lửa Parry "Klang!", vỏ xác rắn mờ Lột Xác!
 * - An toàn tuyệt đối Minecraft 1.21.1 BufferBuilder: mỗi RenderType vẽ trọn gói tuần tự 1 pass!
 */
public final class JormungandrVfxRenderer {
    private static final class JormRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER = createEmissive("abyssalrpg_jorm_magic_outer", VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX, 1024, false);
        private static final RenderType MAGIC_INNER = createEmissive("abyssalrpg_jorm_magic_inner", VfxRenderHelper.MAGIC_CIRCLE_INNER_TEX, 1024, false);
        private static final RenderType STRAIGHT_CRACK = createEmissive("abyssalrpg_jorm_crack", CinderDragonVfxRenderer.STRAIGHT_CRACK_TEX, 512, false);
        private static final RenderType SLASH_BODY = createEmissive("abyssalrpg_jorm_slash_body", DualBladeTrailRenderer.SLASH_ARC_TEX, 1536, false);
        private static final RenderType BEAM_BODY = createEmissive("abyssalrpg_jorm_beam_body", VfxRenderHelper.BEAM_TEX, 1536, true);
        private static final RenderType FLAME_STREAM = createEmissive("abyssalrpg_jorm_flame_stream", CinderDragonVfxRenderer.FLAME_STREAM_TEX, 1536, true);

        private static final RenderType SLASH_GLOW = createAdditive("abyssalrpg_jorm_slash_glow", DualBladeTrailRenderer.SLASH_ARC_TEX, 1536, false);
        private static final RenderType BEAM_GLOW = createAdditive("abyssalrpg_jorm_beam_glow", VfxRenderHelper.BEAM_TEX, 1536, true);
        private static final RenderType FLAME_CORE = createAdditive("abyssalrpg_jorm_flame_core", CinderDragonVfxRenderer.FLAME_CORE_TEX, 1536, true);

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

        private JormRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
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

    private static final class GroundCrack {
        final double x, y, z;
        final float yawDeg, length;
        final long startTick;
        final float durationTicks;

        GroundCrack(double x, double y, double z, float yawDeg, float length, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.length = length;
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

    private static final class FlyingCrescent {
        final double ox, oy, oz;
        final float dx, dy, dz;
        final float speed, size, rollDeg;
        final int r, g, b;
        final long startTick;
        final float durationTicks;

        FlyingCrescent(double ox, double oy, double oz, float dx, float dy, float dz,
                       float speed, float size, float rollDeg, int r, int g, int b,
                       long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.speed = speed; this.size = size; this.rollDeg = rollDeg;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class EnergyBeam {
        final double x, y, z;
        final float dx, dy, dz;
        final float length, radius0, radius1;
        final boolean uvFlame;
        final int r, g, b, cr, cg, cb;
        final long startTick;
        final float durationTicks;

        EnergyBeam(double x, double y, double z, float dx, float dy, float dz,
                   float length, float radius0, float radius1, boolean uvFlame,
                   int r, int g, int b, int cr, int cg, int cb, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.length = length; this.radius0 = radius0; this.radius1 = radius1;
            this.uvFlame = uvFlame;
            this.r = r; this.g = g; this.b = b;
            this.cr = cr; this.cg = cg; this.cb = cb;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class DarkScaleSpike {
        final double x, y, z;
        final float height, baseR;
        final int r, g, b;
        final long startTick;
        final float durationTicks;

        DarkScaleSpike(double x, double y, double z, float height, float baseR,
                       int r, int g, int b, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.height = height; this.baseR = baseR;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class PhantomSerpentLunge {
        final double sx, sy, sz;
        final double tx, ty, tz;
        final float dx, dy, dz;
        final float scale;
        final boolean stationaryHusk;
        final long startTick;
        final float durationTicks;

        PhantomSerpentLunge(double sx, double sy, double sz, double tx, double ty, double tz,
                            float scale, boolean stationaryHusk, long startTick, float durationTicks) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.tx = tx; this.ty = ty; this.tz = tz;
            double vx = tx - sx, vy = ty - sy, vz = tz - sz;
            double lenSq = vx * vx + vy * vy + vz * vz;
            if (lenSq < 1.0E-4) {
                this.dx = 0.0f; this.dy = 0.0f; this.dz = 1.0f;
            } else {
                double invLen = 1.0 / Math.sqrt(lenSq);
                this.dx = (float) (vx * invLen);
                this.dy = (float) (vy * invLen);
                this.dz = (float) (vz * invLen);
            }
            this.scale = scale; this.stationaryHusk = stationaryHusk;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final double MAX_RENDER_DIST = 128.0;
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    private static final List<FlatMagicCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<VerticalCircle> VERTICAL_CIRCLES = new ArrayList<>();
    private static final List<GroundCrack> GROUND_CRACKS = new ArrayList<>();
    private static final List<SlashArc> SLASH_ARCS = new ArrayList<>();
    private static final List<FlyingCrescent> FLYING_CRESCENTS = new ArrayList<>();
    private static final List<EnergyBeam> ENERGY_BEAMS = new ArrayList<>();
    private static final List<DarkScaleSpike> SCALE_SPIKES = new ArrayList<>();
    private static final List<PhantomSerpentLunge> PHANTOM_LUNGES = new ArrayList<>();

    private JormungandrVfxRenderer() {}

    public static void clearAll() {
        FLAT_CIRCLES.clear();
        VERTICAL_CIRCLES.clear();
        GROUND_CRACKS.clear();
        SLASH_ARCS.clear();
        FLYING_CRESCENTS.clear();
        ENERGY_BEAMS.clear();
        SCALE_SPIKES.clear();
        PHANTOM_LUNGES.clear();
    }

    public static void handlePayload(ClientLevel level, JormungandrVfxPayload p, long clientTick) {
        Vec3 dir = new Vec3(p.dirX(), p.dirY(), p.dirZ());
        double len = dir.length();
        Vec3 nDir = len > 1e-4 ? dir.scale(1.0 / len) : new Vec3(0.0, 0.0, 1.0);
        float yawDeg = (float) Math.toDegrees(Math.atan2(nDir.x, nDir.z));
        float horiz = (float) Math.hypot(nDir.x, nDir.z);
        float pitchDeg = (float) Math.toDegrees(Math.atan2(-nDir.y, Math.max(1e-4, horiz)));

        switch (p.kind()) {
            // --- III. 5 ĐÒN ĐÁNH THƯỜNG (VỆT TÍM ĐEN - ĐỎ THẪM MẢNH, 0 KHÓI MÙ!) ---
            case JormungandrVfxPayload.KIND_VIPER_STRIKE_SHOCK -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.8f, p.radius(), 0.14f,
                        215, 36, 98, clientTick, 4.0f, 10.0f));
                SLASH_ARCS.add(new SlashArc(p.x(), p.y() + 1.2, p.z(), yawDeg, 0.0f, 22.0f,
                        1.4f, Math.max(3.8f, p.radius() * 0.95f), -65.0f, 65.0f, 0.0f,
                        138, 22, 184, 245, 48, 96, clientTick, 7.0f));
            }
            case JormungandrVfxPayload.KIND_HOOD_SWEEP_ARC -> {
                SLASH_ARCS.add(new SlashArc(p.x(), p.y() + 1.6, p.z(), yawDeg, 0.0f, 5.0f,
                        p.radius() * 0.62f, p.radius(), -78.0f, 78.0f, 0.0f,
                        126, 20, 178, 242, 42, 88, clientTick, 8.0f));
            }
            case JormungandrVfxPayload.KIND_TAIL_WHIP_ARC -> {
                SLASH_ARCS.add(new SlashArc(p.x(), p.y() + 0.55, p.z(), yawDeg, 0.0f, 0.0f,
                        p.radius() * 0.68f, p.radius(), -102.0f, 102.0f, 0.0f,
                        114, 18, 176, 232, 38, 94, clientTick, 9.0f));
            }
            case JormungandrVfxPayload.KIND_TAIL_SPEAR_CRACK -> {
                GROUND_CRACKS.add(new GroundCrack(p.x(), p.y(), p.z(), yawDeg, p.radius(), clientTick, 24.0f));
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.2f, p.radius() * 0.75f, 0.10f,
                        148, 36, 220, clientTick, 4.0f, 12.0f));
            }
            case JormungandrVfxPayload.KIND_CONSTRICTOR_RING -> {
                SLASH_ARCS.add(new SlashArc(p.x(), p.y() + 0.55, p.z(), yawDeg, 0.0f, 0.0f,
                        p.radius() * 0.72f, p.radius(), 0.0f, 360.0f, 0.0f,
                        122, 18, 182, 240, 44, 96, clientTick, 10.0f));
            }

            // --- IV. 8 KỸ NĂNG ĐẶC BIỆT (FAIRY TAIL 2D CIRCLES + UV-SCROLLING VENOM BEAM) ---
            case JormungandrVfxPayload.KIND_VENOM_ROAR_CIRCLES -> {
                // 3 vòng phép 2D kiểu Fairy Tail tím-đỏ xếp dọc trục bắn trước mõm!
                VERTICAL_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, p.radius(),
                        3, 198, 42, 185, clientTick, 36.0f));
            }
            case JormungandrVfxPayload.KIND_VENOM_ROAR_BEAM -> {
                // Luồng lửa độc tím-đỏ UV-Scrolling dài 35 blocks!
                ENERGY_BEAMS.add(new EnergyBeam(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        p.radius(), 1.25f, 2.35f, true,
                        136, 24, 198, 248, 66, 132, clientTick, 5.5f));
                // Hạt độc/lửa xanh tím mảnh dọc đường bắn (gọn, không mù tầm nhìn)
                for (int i = 0; i < 3; i++) {
                    double d = 2.0 + level.random.nextDouble() * Math.min(34.0, p.radius());
                    level.addParticle(i % 2 == 0 ? ParticleTypes.DRAGON_BREATH : ParticleTypes.SOUL_FIRE_FLAME,
                            p.x() + nDir.x * d, p.y() + nDir.y * d + 0.25, p.z() + nDir.z * d,
                            nDir.x * 0.14, 0.04, nDir.z * 0.14);
                }
            }
            case JormungandrVfxPayload.KIND_VENOM_FIRE_PATCH -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), p.radius() * 0.65f, p.radius(), 0.08f,
                        138, 44, 218, clientTick, 5.0f, Math.max(40.0f, p.aux())));
                for (int i = 0; i < 2; i++) {
                    double a = level.random.nextDouble() * Math.PI * 2.0;
                    double r = level.random.nextDouble() * p.radius() * 0.75;
                    level.addParticle(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.DRAGON_BREATH,
                            p.x() + Math.cos(a) * r, p.y() + 0.18, p.z() + Math.sin(a) * r,
                            0.0, 0.05, 0.0);
                }
            }
            case JormungandrVfxPayload.KIND_FANG_BARRAGE_CIRCLE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.6f, p.radius(), 0.0f,
                        152, 28, 224, clientTick, 5.0f, 22.0f));
            }
            case JormungandrVfxPayload.KIND_FANG_BARRAGE_STREAK -> {
                ENERGY_BEAMS.add(new EnergyBeam(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        (float) Math.max(4.0, len), 0.72f, 0.18f, false,
                        148, 26, 218, 255, 86, 148, clientTick, 9.0f));
            }
            case JormungandrVfxPayload.KIND_AMBUSH_TRACK_CIRCLE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), p.radius() * 0.85f, p.radius(), 0.10f,
                        225, 34, 92, clientTick, 3.0f, 8.0f));
            }
            case JormungandrVfxPayload.KIND_AMBUSH_ERUPT -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.5f, p.radius(), 0.16f,
                        236, 38, 108, clientTick, 5.0f, 16.0f));
                ENERGY_BEAMS.add(new EnergyBeam(p.x(), p.y(), p.z(),
                        0.0f, 1.0f, 0.0f, 14.0f, 2.6f, 0.8f, false,
                        136, 22, 198, 255, 76, 128, clientTick, 12.0f));
            }
            case JormungandrVfxPayload.KIND_COILING_DOMAIN_CIRCLE -> {
                // Đại ma pháp trận 2D phẳng kiểu Fairy Tail bán kính 14 blocks!
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.5f, p.radius(), 0.11f,
                        182, 28, 152, clientTick, 10.0f, 36.0f));
            }
            case JormungandrVfxPayload.KIND_COILING_DOMAIN_SPIKE -> {
                SCALE_SPIKES.add(new DarkScaleSpike(p.x(), p.y(), p.z(), p.radius(), 0.75f,
                        72, 18, 118, clientTick, 24.0f));
            }
            case JormungandrVfxPayload.KIND_HOOD_GALE_SLASH -> {
                // 2 lưỡi liềm kiếm khí chữ X khổng lồ tím-đỏ bay vút 30 blocks!
                float roll = (p.aux() % 2 == 0) ? 34.0f : -34.0f;
                FLYING_CRESCENTS.add(new FlyingCrescent(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        1.85f, 5.2f, roll, 186, 28, 146, clientTick, 17.0f));
            }
            case JormungandrVfxPayload.KIND_PHANTOM_MIRAGE_LUNGE -> {
                // Bóng ma rắn đen tím lao kẹp sườn vào mục tiêu (`dir` là vector từ điểm xuất phát -> mục tiêu)!
                PHANTOM_LUNGES.add(new PhantomSerpentLunge(p.x(), p.y(), p.z(),
                        p.x() + p.dirX(), p.y() + p.dirY(), p.z() + p.dirZ(),
                        p.radius(), false, clientTick, 13.0f));
            }
            case JormungandrVfxPayload.KIND_GORGON_EYE_CIRCLE -> {
                // Vòng phép con mắt / ngôi sao đỏ tươi + luồng ánh sáng đỏ hình nón 22 blocks!
                VERTICAL_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, 4.2f,
                        2, 255, 32, 48, clientTick, 24.0f));
                ENERGY_BEAMS.add(new EnergyBeam(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        p.radius(), 0.65f, 5.8f, false,
                        238, 22, 42, 255, 165, 140, clientTick, 18.0f));
            }
            case JormungandrVfxPayload.KIND_WORLD_EATER_MAW_CIRCLE -> {
                VERTICAL_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, p.radius(),
                        3, 215, 28, 165, clientTick, 28.0f));
            }
            case JormungandrVfxPayload.KIND_WORLD_EATER_EXPLOSION -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, p.radius(), 0.16f,
                        198, 24, 142, clientTick, 7.0f, 28.0f));
                ENERGY_BEAMS.add(new EnergyBeam(p.x(), p.y(), p.z(),
                        0.0f, 1.0f, 0.0f, 22.0f, p.radius() * 0.42f, p.radius() * 0.18f, true,
                        152, 20, 212, 255, 76, 132, clientTick, 20.0f));
            }

            // --- V. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG ---
            case JormungandrVfxPayload.KIND_HOOD_AEGIS_SHIELD -> {
                VERTICAL_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, p.radius(),
                        2, 196, 36, 178, clientTick, 28.0f));
            }
            case JormungandrVfxPayload.KIND_HOOD_AEGIS_SPIKE -> {
                ENERGY_BEAMS.add(new EnergyBeam(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        (float) Math.max(3.0, len), 0.34f, 0.08f, false,
                        126, 232, 82, 224, 128, 255, clientTick, 8.0f));
            }
            case JormungandrVfxPayload.KIND_FANG_DEFLECT_SPARK -> {
                // Tia lửa đỏ vàng chữ X + vòng chói khi gạt kiếm "Klang!"
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0.0f, 38.0f,
                        0.8f, p.radius(), -68.0f, 68.0f, 0.0f,
                        255, 62, 72, 255, 225, 140, clientTick, 8.0f));
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0.0f, -38.0f,
                        0.8f, p.radius(), -68.0f, 68.0f, 0.0f,
                        255, 62, 72, 255, 225, 140, clientTick, 8.0f));
                for (int i = 0; i < 5; i++) {
                    level.addParticle(ParticleTypes.CRIT, p.x(), p.y(), p.z(),
                            (level.random.nextDouble() - 0.5) * 0.45,
                            0.12 + level.random.nextDouble() * 0.25,
                            (level.random.nextDouble() - 0.5) * 0.45);
                }
            }
            case JormungandrVfxPayload.KIND_SHED_SKIN_HUSK -> {
                // Lớp vỏ xác rắn mờ màu tím đen lưu lại vị trí cũ trong 1.5s!
                PHANTOM_LUNGES.add(new PhantomSerpentLunge(p.x(), p.y(), p.z(),
                        p.x() + nDir.x * 6.0, p.y(), p.z() + nDir.z * 6.0,
                        p.radius(), true, clientTick, 30.0f));
            }
            default -> {}
        }
    }

    public static void renderAll(WorldRenderContext ctx, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && VERTICAL_CIRCLES.isEmpty() && GROUND_CRACKS.isEmpty()
                && SLASH_ARCS.isEmpty() && FLYING_CRESCENTS.isEmpty() && ENERGY_BEAMS.isEmpty()
                && SCALE_SPIKES.isEmpty() && PHANTOM_LUNGES.isEmpty()) {
            return;
        }
        PoseStack ps = ctx.matrixStack();
        MultiBufferSource consumers = ctx.consumers();
        Camera cam = ctx.camera();
        if (ps == null || consumers == null || cam == null) return;

        float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = SmoothAnimMath.exactTime(clientTick, pt);
        Vec3 camPos = cam.getPosition();
        Frustum frustum = ctx.frustum();

        FLAT_CIRCLES.removeIf(e -> now - e.startTick >= e.durationTicks);
        VERTICAL_CIRCLES.removeIf(e -> now - e.startTick >= e.durationTicks);
        GROUND_CRACKS.removeIf(e -> now - e.startTick >= e.durationTicks);
        SLASH_ARCS.removeIf(e -> now - e.startTick >= e.durationTicks);
        FLYING_CRESCENTS.removeIf(e -> now - e.startTick >= e.durationTicks);
        ENERGY_BEAMS.removeIf(e -> now - e.startTick >= e.durationTicks);
        SCALE_SPIKES.removeIf(e -> now - e.startTick >= e.durationTicks);
        PHANTOM_LUNGES.removeIf(e -> now - e.startTick >= e.durationTicks);

        // PASS 1: Vòng phép ngoài Fairy Tail (phẳng & đứng)
        if (!FLAT_CIRCLES.isEmpty() || !VERTICAL_CIRCLES.isEmpty()) {
            VertexConsumer outerVc = consumers.getBuffer(JormRenderTypes.MAGIC_OUTER);
            for (FlatMagicCircle fc : FLAT_CIRCLES) renderFlatCircle(outerVc, ps, cam, camPos, frustum, fc, now, false);
            for (VerticalCircle vc : VERTICAL_CIRCLES) renderVerticalCircle(outerVc, ps, cam, camPos, frustum, vc, now, false);

            VertexConsumer innerVc = consumers.getBuffer(JormRenderTypes.MAGIC_INNER);
            for (FlatMagicCircle fc : FLAT_CIRCLES) renderFlatCircle(innerVc, ps, cam, camPos, frustum, fc, now, true);
            for (VerticalCircle vc : VERTICAL_CIRCLES) renderVerticalCircle(innerVc, ps, cam, camPos, frustum, vc, now, true);
        }

        // PASS 2: Đường nứt sáng tím đen trên cỏ
        if (!GROUND_CRACKS.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(JormRenderTypes.STRAIGHT_CRACK);
            for (GroundCrack gc : GROUND_CRACKS) renderGroundCrack(vc, ps, cam, camPos, gc, now);
        }

        // PASS 3: Vệt chém/cắn mảnh & Kiếm khí chữ X bay 30b (body rồi additive glow — không xen kẽ!)
        if (!SLASH_ARCS.isEmpty() || !FLYING_CRESCENTS.isEmpty()) {
            VertexConsumer bodyVc = consumers.getBuffer(JormRenderTypes.SLASH_BODY);
            for (SlashArc s : SLASH_ARCS) renderSlashArc(bodyVc, ps, cam, camPos, s, now, false);
            for (FlyingCrescent c : FLYING_CRESCENTS) renderFlyingCrescent(bodyVc, ps, cam, camPos, c, now, false);

            VertexConsumer glowVc = consumers.getBuffer(JormRenderTypes.SLASH_GLOW);
            for (SlashArc s : SLASH_ARCS) renderSlashArc(glowVc, ps, cam, camPos, s, now, true);
            for (FlyingCrescent c : FLYING_CRESCENTS) renderFlyingCrescent(glowVc, ps, cam, camPos, c, now, true);
        }

        // PASS 4: Luồng lửa độc UV-Scrolling 35b & Tận Thế Xà Thần
        boolean hasUvFlame = false;
        boolean hasRegularBeam = false;
        for (EnergyBeam b : ENERGY_BEAMS) {
            if (b.uvFlame) hasUvFlame = true;
            else hasRegularBeam = true;
        }
        if (hasUvFlame) {
            VertexConsumer streamVc = consumers.getBuffer(JormRenderTypes.FLAME_STREAM);
            for (EnergyBeam b : ENERGY_BEAMS) if (b.uvFlame) renderBeam(streamVc, ps, cam, camPos, frustum, b, now, false);
            VertexConsumer coreVc = consumers.getBuffer(JormRenderTypes.FLAME_CORE);
            for (EnergyBeam b : ENERGY_BEAMS) if (b.uvFlame) renderBeam(coreVc, ps, cam, camPos, frustum, b, now, true);
        }

        // PASS 5: Tia nanh, Ánh nhìn Gorgon 22b, Gai vảy đen, Bóng ma rắn & Vỏ xác Lột Xác!
        if (hasRegularBeam || !SCALE_SPIKES.isEmpty() || !PHANTOM_LUNGES.isEmpty()) {
            VertexConsumer beamBody = consumers.getBuffer(JormRenderTypes.BEAM_BODY);
            for (EnergyBeam b : ENERGY_BEAMS) if (!b.uvFlame) renderBeam(beamBody, ps, cam, camPos, frustum, b, now, false);
            for (DarkScaleSpike sp : SCALE_SPIKES) renderScaleSpike(beamBody, ps, cam, camPos, sp, now, false);
            for (PhantomSerpentLunge ph : PHANTOM_LUNGES) renderPhantomSerpent(beamBody, ps, cam, camPos, ph, now, false);

            VertexConsumer beamGlow = consumers.getBuffer(JormRenderTypes.BEAM_GLOW);
            for (EnergyBeam b : ENERGY_BEAMS) if (!b.uvFlame) renderBeam(beamGlow, ps, cam, camPos, frustum, b, now, true);
            for (DarkScaleSpike sp : SCALE_SPIKES) renderScaleSpike(beamGlow, ps, cam, camPos, sp, now, true);
            for (PhantomSerpentLunge ph : PHANTOM_LUNGES) renderPhantomSerpent(beamGlow, ps, cam, camPos, ph, now, true);
        }
    }

    private static void renderFlatCircle(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                         FlatMagicCircle fc, double now, boolean inner) {
        float age = (float) (now - fc.startTick);
        float p = Mth.clamp(age / fc.durationTicks, 0.0f, 1.0f);
        float exp = Mth.clamp(age / Math.max(1.0f, fc.expandTicks), 0.0f, 1.0f);
        float rad = Mth.lerp(SmoothAnimMath.easeOutQuad(exp), fc.startR, fc.endR) * (inner ? 0.84f : 1.0f);
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, fc.x, fc.y + fc.yOff, fc.z, rad + 1.0, MAX_RENDER_DIST)) {
            return;
        }
        float alpha = SmoothAnimMath.envelope(p, 0.14f, 0.78f) * (inner ? 0.90f : 0.96f);
        int a = Mth.clamp(Math.round(alpha * 255.0f), 0, 255);
        if (a <= 2) return;

        ps.pushPose();
        ps.translate(fc.x - camPos.x, fc.y + fc.yOff - camPos.y, fc.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY((age * (inner ? -6.5f : 4.2f)) * Mth.DEG_TO_RAD));
        Matrix4f m = ps.last().pose();
        int r = inner ? Math.min(255, fc.r + 40) : fc.r;
        int g = inner ? Math.min(255, fc.g + 30) : fc.g;
        int b = inner ? Math.min(255, fc.b + 40) : fc.b;
        emitSingleQuad(vc, m,
                -rad, 0.0f, -rad, 0.0f, 0.0f,
                -rad, 0.0f,  rad, 0.0f, 1.0f,
                 rad, 0.0f,  rad, 1.0f, 1.0f,
                 rad, 0.0f, -rad, 1.0f, 0.0f,
                r, g, b, a);
        ps.popPose();
    }

    private static void renderVerticalCircle(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                             VerticalCircle c, double now, boolean inner) {
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, c.x, c.y, c.z, c.radius + c.ringCount * 1.7 + 1.0, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - c.startTick);
        float p = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
        float alpha = SmoothAnimMath.envelope(p, 0.15f, 0.78f) * (inner ? 0.92f : 0.96f);
        int a = Mth.clamp(Math.round(alpha * 255.0f), 0, 255);
        if (a <= 2) return;

        ps.pushPose();
        ps.translate(c.x - camPos.x, c.y - camPos.y, c.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(c.yawDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationX(c.pitchDeg * Mth.DEG_TO_RAD));
        for (int k = 0; k < c.ringCount; k++) {
            float zOff = k * 1.65f;
            float scale = (1.0f - k * 0.20f) * (inner ? 0.84f : 1.0f);
            float rad = c.radius * scale;
            ps.pushPose();
            ps.translate(0.0f, 0.0f, zOff);
            float spin = age * (inner ? -8.0f : 5.5f) * ((k % 2 == 0) ? 1.0f : -1.0f);
            ps.mulPose(SCRATCH_Q.rotationZ(spin * Mth.DEG_TO_RAD));
            Matrix4f m = ps.last().pose();
            int r = inner ? Math.min(255, c.r + 36) : c.r;
            int g = inner ? Math.min(255, c.g + 28) : c.g;
            int b = inner ? Math.min(255, c.b + 36) : c.b;
            emitSingleQuad(vc, m,
                    -rad, -rad, 0.0f, 0.0f, 0.0f,
                    -rad,  rad, 0.0f, 0.0f, 1.0f,
                     rad,  rad, 0.0f, 1.0f, 1.0f,
                     rad, -rad, 0.0f, 1.0f, 0.0f,
                    r, g, b, a);
            ps.popPose();
        }
        ps.popPose();
    }

    private static void renderGroundCrack(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, GroundCrack gc, double now) {
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, gc.x, gc.y, gc.z, gc.length * 0.6 + 2.0, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - gc.startTick);
        float p = Mth.clamp(age / gc.durationTicks, 0.0f, 1.0f);
        float alpha = SmoothAnimMath.envelope(p, 0.12f, 0.65f);
        int a = Mth.clamp(Math.round(alpha * 255.0f), 0, 255);
        if (a <= 2) return;

        ps.pushPose();
        ps.translate(gc.x - camPos.x, gc.y + 0.09 - camPos.y, gc.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(gc.yawDeg * Mth.DEG_TO_RAD));
        float halfW = 1.85f;
        float halfL = gc.length * 0.55f;
        Matrix4f m = ps.last().pose();
        emitSingleQuad(vc, m,
                -halfW, 0.0f, -halfL, 0.0f, 0.0f,
                -halfW, 0.0f,  halfL, 0.0f, 1.0f,
                 halfW, 0.0f,  halfL, 1.0f, 1.0f,
                 halfW, 0.0f, -halfL, 1.0f, 0.0f,
                168, 42, 238, a);
        ps.popPose();
    }

    private static void renderSlashArc(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                       SlashArc s, double now, boolean glow) {
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, s.x, s.y + s.yOff, s.z, s.outerR * 1.15 + 1.5, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - s.startTick);
        float p = Mth.clamp(age / s.durationTicks, 0.0f, 1.0f);
        float alpha = (1.0f - p * p) * (glow ? 0.85f : 0.96f);
        int a = Mth.clamp(Math.round(alpha * 255.0f), 0, 255);
        if (a <= 2) return;

        ps.pushPose();
        ps.translate(s.x - camPos.x, s.y + s.yOff - camPos.y, s.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(s.yawDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationX(s.pitchDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));

        Matrix4f m = ps.last().pose();
        int segs = 20;
        float grow = Mth.lerp(SmoothAnimMath.easeOutCubic(Math.min(1.0f, p * 2.2f)), 0.72f, 1.08f);
        float inR = s.innerR * grow;
        float outR = s.outerR * grow * (glow ? 1.06f : 1.0f);
        int r = glow ? s.gr : s.br;
        int g = glow ? s.gg : s.bg;
        int b = glow ? s.gb : s.bb;

        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = Mth.lerp(u0, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
            float a1 = Mth.lerp(u1, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
            float s0 = Mth.sin(a0), c0 = Mth.cos(a0);
            float s1 = Mth.sin(a1), c1 = Mth.cos(a1);
            emitSingleQuad(vc, m,
                    s0 * inR,  0.0f, c0 * inR,  u0, 0.0f,
                    s0 * outR, 0.0f, c0 * outR, u0, 1.0f,
                    s1 * outR, 0.0f, c1 * outR, u1, 1.0f,
                    s1 * inR,  0.0f, c1 * inR,  u1, 0.0f,
                    r, g, b, a);
        }
        ps.popPose();
    }

    private static void renderFlyingCrescent(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                             FlyingCrescent c, double now, boolean glow) {
        float age = (float) (now - c.startTick);
        float p = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
        double dist = age * c.speed;
        double cx = c.ox + c.dx * dist;
        double cy = c.oy + c.dy * dist;
        double cz = c.oz + c.dz * dist;
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, cx, cy, cz, c.size * 1.2 + 1.5, MAX_RENDER_DIST)) {
            return;
        }
        float alpha = SmoothAnimMath.envelope(p, 0.06f, 0.72f) * (glow ? 0.88f : 0.96f);
        int a = Mth.clamp(Math.round(alpha * 255.0f), 0, 255);
        if (a <= 2) return;

        float yawRad = (float) Math.atan2(c.dx, c.dz);

        ps.pushPose();
        ps.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(yawRad));
        ps.mulPose(SCRATCH_Q.rotationZ(c.rollDeg * Mth.DEG_TO_RAD));

        Matrix4f m = ps.last().pose();
        int segs = 12;
        float outR = c.size * (glow ? 1.12f : 1.0f);
        float inR = outR * 0.56f;
        int r = glow ? 255 : c.r;
        int g = glow ? 72 : c.g;
        int b = glow ? 148 : c.b;
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = Mth.lerp(u0, -68.0f, 68.0f) * Mth.DEG_TO_RAD;
            float a1 = Mth.lerp(u1, -68.0f, 68.0f) * Mth.DEG_TO_RAD;
            float s0 = Mth.sin(a0), c0 = Mth.cos(a0);
            float s1 = Mth.sin(a1), c1 = Mth.cos(a1);
            emitSingleQuad(vc, m,
                    s0 * inR,  0.0f, c0 * inR,  u0, 0.0f,
                    s0 * outR, 0.0f, c0 * outR, u0, 1.0f,
                    s1 * outR, 0.0f, c1 * outR, u1, 1.0f,
                    s1 * inR,  0.0f, c1 * inR,  u1, 0.0f,
                    r, g, b, a);
        }
        ps.popPose();
    }

    private static void renderBeam(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                   EnergyBeam b, double now, boolean core) {
        double halfLen = b.length * 0.5;
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos,
                b.x + b.dx * halfLen, b.y + b.dy * halfLen, b.z + b.dz * halfLen,
                halfLen + Math.max(b.radius0, b.radius1) + 1.5, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - b.startTick);
        float p = Mth.clamp(age / b.durationTicks, 0.0f, 1.0f);
        float alpha = SmoothAnimMath.envelope(p, 0.14f, 0.14f) * (core ? 0.90f : 0.85f);
        int a = Mth.clamp(Math.round(alpha * 255.0f), 0, 255);
        if (a <= 2) return;

        ps.pushPose();
        ps.translate(b.x - camPos.x, b.y - camPos.y, b.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationTo(0.0f, 1.0f, 0.0f, b.dx, b.dy, b.dz));
        Matrix4f m = ps.last().pose();

        float r0 = b.radius0 * (core ? 0.56f : 1.0f);
        float r1 = b.radius1 * (core ? 0.56f : 1.0f);
        float vScroll = -(float) (now * 0.24);
        float vEnd = vScroll + Math.max(1.5f, b.length * 0.22f);
        int cr = core ? b.cr : b.r;
        int cg = core ? b.cg : b.g;
        int cb = core ? b.cb : b.b;

        int segs = 8;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segs);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            emitSingleQuad(vc, m,
                    c0 * r0, 0.0f,     s0 * r0, u0, vScroll,
                    c1 * r0, 0.0f,     s1 * r0, u1, vScroll,
                    c1 * r1, b.length, s1 * r1, u1, vEnd,
                    c0 * r1, b.length, s0 * r1, u0, vEnd,
                    cr, cg, cb, a);
        }
        ps.popPose();
    }

    private static void renderScaleSpike(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                         DarkScaleSpike sp, double now, boolean glow) {
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, sp.x, sp.y + sp.height * 0.5, sp.z,
                Math.max(sp.height, sp.baseR) + 1.5, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - sp.startTick);
        float p = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
        float rise = SmoothAnimMath.easeOutCubic(Math.min(1.0f, p * 4.5f));
        float fade = SmoothAnimMath.envelope(p, 0.0f, 0.70f);
        int a = Mth.clamp(Math.round(fade * (glow ? 185.0f : 235.0f)), 0, 255);
        if (a <= 2) return;

        float h = sp.height * rise;
        float r0 = sp.baseR * (glow ? 1.18f : 1.0f);
        ps.pushPose();
        ps.translate(sp.x - camPos.x, sp.y - camPos.y, sp.z - camPos.z);
        Matrix4f m = ps.last().pose();
        int r = glow ? 215 : sp.r;
        int g = glow ? 42 : sp.g;
        int b = glow ? 168 : sp.b;

        for (int i = 0; i < 4; i++) {
            float a0 = (float) (i * Math.PI * 0.5);
            float a1 = (float) ((i + 1) * Math.PI * 0.5);
            emitSingleQuad(vc, m,
                    Mth.cos(a0) * r0, 0.0f, Mth.sin(a0) * r0, 0.0f, 0.0f,
                    Mth.cos(a1) * r0, 0.0f, Mth.sin(a1) * r0, 1.0f, 0.0f,
                    0.0f, h, 0.0f, 0.5f, 1.0f,
                    0.0f, h, 0.0f, 0.5f, 1.0f,
                    r, g, b, a);
        }
        ps.popPose();
    }

    private static void renderPhantomSerpent(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                             PhantomSerpentLunge ph, double now, boolean glow) {
        float age = (float) (now - ph.startTick);
        float p = Mth.clamp(age / ph.durationTicks, 0.0f, 1.0f);
        float fade = ph.stationaryHusk
                ? SmoothAnimMath.smoothstep(1.0f - p) * (glow ? 0.55f : 0.72f)
                : SmoothAnimMath.envelope(p, 0.25f, 0.25f) * (glow ? 0.75f : 0.88f);
        int a = Mth.clamp(Math.round(fade * 255.0f), 0, 255);
        if (a <= 2) return;

        float travel = ph.stationaryHusk ? 0.0f : SmoothAnimMath.easeOutQuad(Mth.clamp(p * 1.35f, 0.0f, 1.0f));
        double curX = Mth.lerp(travel, ph.sx, ph.tx);
        double curY = Mth.lerp(travel, ph.sy, ph.ty);
        double curZ = Mth.lerp(travel, ph.sz, ph.tz);
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, curX, curY + 1.4, curZ, 4.5 * ph.scale + 1.5, MAX_RENDER_DIST)) {
            return;
        }

        ps.pushPose();
        ps.translate(curX - camPos.x, curY + 1.4 - camPos.y, curZ - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationTo(0.0f, 1.0f, 0.0f, ph.dx, ph.dy, ph.dz));
        Matrix4f m = ps.last().pose();

        float bodyR = (0.95f * ph.scale) * (glow ? 1.15f : 1.0f);
        float bodyLen = 7.5f * ph.scale;
        int cr = glow ? 205 : 68;
        int cg = glow ? 38 : 16;
        int cb = glow ? 235 : 112;
        int segs = 6;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segs);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            emitSingleQuad(vc, m,
                    c0 * bodyR * 0.45f, -bodyLen * 0.55f, s0 * bodyR * 0.45f, 0.0f, 0.0f,
                    c1 * bodyR * 0.45f, -bodyLen * 0.55f, s1 * bodyR * 0.45f, 1.0f, 0.0f,
                    c1 * bodyR,          bodyLen * 0.45f, s1 * bodyR,          1.0f, 1.0f,
                    c0 * bodyR,          bodyLen * 0.45f, s0 * bodyR,          0.0f, 1.0f,
                    cr, cg, cb, a);
        }
        ps.popPose();
    }

    /** Single-sided quad (4 vertices) for NO_CULL JormRenderTypes — cuts vertex & fill cost in half! */
    private static void emitSingleQuad(VertexConsumer vc, Matrix4f m,
                                       float x0, float y0, float z0, float u0, float v0,
                                       float x1, float y1, float z1, float u1, float v1,
                                       float x2, float y2, float z2, float u2, float v2,
                                       float x3, float y3, float z3, float u3, float v3,
                                       int r, int g, int b, int a) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }
}

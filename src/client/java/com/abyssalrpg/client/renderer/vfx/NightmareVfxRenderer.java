package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.network.NightmareVfxPayload;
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
 * Hệ thống VFX Tối Giản Sắc Nét Additive 24-Segment cho Boss Nightmare Knight v4:
 * - 100% hòa trộn cộng sáng (`ADDITIVE_TRANSPARENCY` + `RENDERTYPE_EYES_SHADER`) với bộ texture trắng trên nền đen
 *   (`nightmare_*.png`) -> 0 viền đen, 0 khói bụi che màn hình!
 * - Bảng màu chuẩn Hiệp Sĩ Ác Mộng: Đỏ thẫm ác quỷ (#DC102C), Đỏ huyết đen (#910616), Đỏ rực cạnh chém (#FF3430), Lõi trắng hồng (#FFE8EC).
 * - Đầy đủ hiệu ứng:
 *   + Vệt chém mảnh đỏ đen (Hit 1 ngang 180°, Hit 2 chéo lên, Hit 3 dọc bổ, Hit 5 đôi vòng 360°, Hit 6 chữ X)
 *   + Mũi khoan ánh sáng đỏ thẫm (Hit 4: Xuyên Tâm Ác Quỷ)
 *   + Vòng phép 2D kiểu Fairy Tail phẳng & dọc (hỗ trợ `KIND_CLEAR_TAG` xóa ngay vòng trời Địa Ngục Kiếm Trận!)
 *   + Lưỡi liềm kiếm khí 8x10b bay 35b (Skill 1) & 3 đợt kiếm khí chéo bay 30b (Skill 2)
 *   + 7 đại kiếm ánh sáng đỏ lao cắm đất (Skill 3) & Đại ma pháp trận 15b + 6 đường chém trồi lên (Skill 4)
 *   + Xiềng xích năng lượng đỏ cuộn UV (Skill 6) & Vệt chém không gian ngẫu nhiên trong Lãnh Địa 18b (Skill 7)
 *   + Đại vòng phép trời tụ kiếm đôi & Nhát chém ngang Nhật Thực Ác Quỷ 22 blocks (Skill 8 Pha 2 < 45% HP)
 *   + Phản đòn Khiên Cánh, tia lửa "CLANG!" Parry, hình nhân bóng đỏ mờ Shadow-Wing Counter & vụ nổ Phase 2!
 */
public final class NightmareVfxRenderer {
    public static final ResourceLocation MAGIC_OUTER_TEX    = AbyssalRpgMod.id("textures/vfx/nightmare_magic_outer.png");
    public static final ResourceLocation MAGIC_INNER_TEX    = AbyssalRpgMod.id("textures/vfx/nightmare_magic_inner.png");
    public static final ResourceLocation SLASH_RIBBON_TEX   = AbyssalRpgMod.id("textures/vfx/nightmare_slash_ribbon.png");
    public static final ResourceLocation LIGHT_SWORD_TEX    = AbyssalRpgMod.id("textures/vfx/nightmare_light_sword.png");
    public static final ResourceLocation SOUL_CHAIN_TEX     = AbyssalRpgMod.id("textures/vfx/nightmare_soul_chain.png");
    public static final ResourceLocation SHADOW_SILH_TEX    = AbyssalRpgMod.id("textures/vfx/nightmare_shadow_afterimage.png");
    public static final ResourceLocation RING_SOFT_TEX      = AbyssalRpgMod.id("textures/vfx/leviathan_ring_soft.png");

    // --- Bảng màu Đỏ Thẫm Ác Mộng ---
    private static final int BLOOD_R   = 155, BLOOD_G   = 8,   BLOOD_B   = 26;
    private static final int CRIMSON_R = 228, CRIMSON_G = 18,  CRIMSON_B = 46;
    private static final int SCARLET_R = 255, SCARLET_G = 58,  SCARLET_B = 52;
    private static final int CORE_R    = 255, CORE_G    = 236, CORE_B    = 240;

    private static final int SEG_24 = 24;
    private static final int SEG_20 = 20;
    private static final double MAX_RENDER_DIST = 128.0;
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    private static final class NkRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER  = createAdditive("abyssalrpg_nk_add_magic_outer",  MAGIC_OUTER_TEX,  1536);
        private static final RenderType MAGIC_INNER  = createAdditive("abyssalrpg_nk_add_magic_inner",  MAGIC_INNER_TEX,  1536);
        private static final RenderType SLASH_RIBBON = createAdditive("abyssalrpg_nk_add_slash_ribbon", SLASH_RIBBON_TEX, 2048);
        private static final RenderType LIGHT_SWORD  = createAdditive("abyssalrpg_nk_add_light_sword",  LIGHT_SWORD_TEX,  1536);
        private static final RenderType SOUL_CHAIN   = createAdditive("abyssalrpg_nk_add_soul_chain",   SOUL_CHAIN_TEX,   1024);
        private static final RenderType SHADOW_SILH  = createAdditive("abyssalrpg_nk_add_shadow_silh",  SHADOW_SILH_TEX,  1024);
        private static final RenderType RING_SOFT    = createAdditive("abyssalrpg_nk_add_ring_soft",    RING_SOFT_TEX,    1024);
        private static final RenderType BEAM_SMOOTH  = createAdditive("abyssalrpg_nk_add_beam_smooth",  VfxRenderHelper.BEAM_TEX, 2048);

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

        private NkRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                              boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    // =========================================================================
    // CÁC HIỆU ỨNG CLIENT
    // =========================================================================
    private static final class FlatCircle {
        final double x, y, z;
        final float startR, endR, yOff, spinSpeed;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float expandTicks, durationTicks;
        final int tagId;

        FlatCircle(double x, double y, double z, float startR, float endR, float yOff, float spinSpeed,
                   int or, int og, int ob, int ir, int ig, int ib,
                   long startTick, float expandTicks, float durationTicks, int tagId) {
            this.x = x; this.y = y; this.z = z;
            this.startR = startR; this.endR = endR; this.yOff = yOff; this.spinSpeed = spinSpeed;
            this.or = or; this.og = og; this.ob = ob;
            this.ir = ir; this.ig = ig; this.ib = ib;
            this.startTick = startTick; this.expandTicks = expandTicks; this.durationTicks = durationTicks;
            this.tagId = tagId;
        }
    }

    private static final class VerticalCircle {
        final double x, y, z;
        final float yawDeg, pitchDeg, radius;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float durationTicks;
        final int tagId;

        VerticalCircle(double x, double y, double z, float yawDeg, float pitchDeg, float radius,
                       int or, int og, int ob, int ir, int ig, int ib,
                       long startTick, float durationTicks, int tagId) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.radius = radius;
            this.or = or; this.og = og; this.ob = ob;
            this.ir = ir; this.ig = ig; this.ib = ib;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.tagId = tagId;
        }
    }

    private static final class ShockRing3D {
        final double x, y, z;
        final float startR, endR, bandWidth, bandHeight, yOff;
        final boolean vertical;
        final float yawDeg;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float durationTicks;

        ShockRing3D(double x, double y, double z, float startR, float endR, float bandWidth, float bandHeight,
                    float yOff, boolean vertical, float yawDeg,
                    int or, int og, int ob, int ir, int ig, int ib, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.startR = startR; this.endR = endR; this.bandWidth = bandWidth; this.bandHeight = bandHeight;
            this.yOff = yOff; this.vertical = vertical; this.yawDeg = yawDeg;
            this.or = or; this.og = og; this.ob = ob;
            this.ir = ir; this.ig = ig; this.ib = ib;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class SlashArc {
        final double x, y, z;
        final float yawDeg, pitchDeg, rollDeg;
        final float innerR, outerR, startDeg, endDeg;
        final int br, bg, bb, rimR, rimG, rimB;
        final long startTick;
        final float durationTicks;

        SlashArc(double x, double y, double z, float yawDeg, float pitchDeg, float rollDeg,
                 float innerR, float outerR, float startDeg, float endDeg,
                 int br, int bg, int bb, int rimR, int rimG, int rimB,
                 long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.innerR = innerR; this.outerR = outerR; this.startDeg = startDeg; this.endDeg = endDeg;
            this.br = br; this.bg = bg; this.bb = bb; this.rimR = rimR; this.rimG = rimG; this.rimB = rimB;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class CrescentWaveProj {
        final double startX, startY, startZ;
        final double dirX, dirY, dirZ;
        final float totalDist, waveRadius, waveHeight, rollDeg;
        final long startTick;
        final float durationTicks;

        CrescentWaveProj(double startX, double startY, double startZ, double dirX, double dirY, double dirZ,
                         float totalDist, float waveRadius, float waveHeight, float rollDeg,
                         long startTick, float durationTicks) {
            this.startX = startX; this.startY = startY; this.startZ = startZ;
            this.dirX = dirX; this.dirY = dirY; this.dirZ = dirZ;
            this.totalDist = totalDist; this.waveRadius = waveRadius; this.waveHeight = waveHeight; this.rollDeg = rollDeg;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class FallingLightSword {
        final double x, startY, z;
        final float dropDist, swordLen, swordHalfWidth;
        final long startTick;
        final float travelTicks, holdTicks;

        FallingLightSword(double x, double startY, double z, float dropDist, float swordLen, float swordHalfWidth,
                          long startTick, float travelTicks, float holdTicks) {
            this.x = x; this.startY = startY; this.z = z;
            this.dropDist = dropDist; this.swordLen = swordLen; this.swordHalfWidth = swordHalfWidth;
            this.startTick = startTick; this.travelTicks = travelTicks; this.holdTicks = holdTicks;
        }
    }

    private static final class BeamOrChain {
        final double x, y, z;
        final double dx, dy, dz;
        final float length, radiusStart, radiusEnd;
        final boolean chainTexture;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float durationTicks;

        BeamOrChain(double x, double y, double z, double dx, double dy, double dz,
                    float length, float radiusStart, float radiusEnd, boolean chainTexture,
                    int or, int og, int ob, int ir, int ig, int ib,
                    long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.length = length; this.radiusStart = radiusStart; this.radiusEnd = radiusEnd;
            this.chainTexture = chainTexture;
            this.or = or; this.og = og; this.ob = ob;
            this.ir = ir; this.ig = ig; this.ib = ib;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class GroundSlashStreak {
        final double x, y, z;
        final float yawDeg, tiltDeg, length, height;
        final long startTick;
        final float durationTicks;

        GroundSlashStreak(double x, double y, double z, float yawDeg, float tiltDeg, float length, float height,
                          long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.tiltDeg = tiltDeg; this.length = length; this.height = height;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class ShadowSilhouette {
        final double x, y, z;
        final float yawDeg, scale;
        final long startTick;
        final float durationTicks;

        ShadowSilhouette(double x, double y, double z, float yawDeg, float scale, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.scale = scale;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final List<FlatCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<VerticalCircle> VERT_CIRCLES = new ArrayList<>();
    private static final List<ShockRing3D> RINGS = new ArrayList<>();
    private static final List<SlashArc> SLASHES = new ArrayList<>();
    private static final List<CrescentWaveProj> CRESCENTS = new ArrayList<>();
    private static final List<FallingLightSword> FALLING_SWORDS = new ArrayList<>();
    private static final List<BeamOrChain> BEAMS = new ArrayList<>();
    private static final List<GroundSlashStreak> STREAKS = new ArrayList<>();
    private static final List<ShadowSilhouette> SILHOUETTES = new ArrayList<>();

    private NightmareVfxRenderer() {}

    public static void clearAll() {
        FLAT_CIRCLES.clear();
        VERT_CIRCLES.clear();
        RINGS.clear();
        SLASHES.clear();
        CRESCENTS.clear();
        FALLING_SWORDS.clear();
        BEAMS.clear();
        STREAKS.clear();
        SILHOUETTES.clear();
    }

    // =========================================================================
    // NHẬN GÓI TIN VFX TỪ SERVER
    // =========================================================================
    public static void handlePayload(ClientLevel level, NightmareVfxPayload p, long clientTick) {
        Vec3 dir = new Vec3(p.dirX(), p.dirY(), p.dirZ());
        Vec3 hDir = new Vec3(p.dirX(), 0.0, p.dirZ());
        if (hDir.lengthSqr() < 1e-4) hDir = new Vec3(0.0, 0.0, 1.0);
        else hDir = hDir.normalize();
        float yawDeg = (float) Math.toDegrees(Math.atan2(hDir.x, hDir.z));
        float r = Math.max(1.0f, p.radius());

        switch (p.kind()) {
            case NightmareVfxPayload.KIND_CLEAR_TAG -> {
                int tag = p.aux();
                if (tag != 0) {
                    FLAT_CIRCLES.removeIf(c -> c.tagId == tag);
                    VERT_CIRCLES.removeIf(c -> c.tagId == tag);
                }
            }
            case NightmareVfxPayload.KIND_SLASH_ARC -> {
                int mode = p.aux();
                if (mode == 0) {
                    // Hit 1: 1 dải vệt chém mảnh đỏ đen cực rộng ngang 180°!
                    SLASHES.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 0f,
                            r * 0.56f, r * 1.05f, -95f, 95f,
                            BLOOD_R, BLOOD_G, BLOOD_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, 9f));
                    SLASHES.add(new SlashArc(p.x(), p.y() + 0.06, p.z(), yawDeg, 0f, 0f,
                            r * 0.86f, r * 1.02f, -90f, 90f,
                            CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, 7f));
                } else if (mode == 1) {
                    // Hit 2: Vệt chém chéo hất lên từ dưới trái -> trên phải!
                    SLASHES.add(new SlashArc(p.x(), p.y() + 0.8, p.z(), yawDeg, 0f, 54f,
                            r * 0.54f, r * 1.02f, -80f, 75f,
                            BLOOD_R, BLOOD_G, BLOOD_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, 9f));
                } else if (mode == 2) {
                    // Hit 3: Vệt chém dọc sắc nét bổ từ trên xuống!
                    SLASHES.add(new SlashArc(p.x(), p.y() + 1.4, p.z(), yawDeg, 0f, 90f,
                            r * 0.52f, r * 1.06f, -75f, 60f,
                            CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, 10f));
                } else if (mode == 3) {
                    // Hit 5: 2 vòng vệt chém tròn 360° đồng tâm!
                    SLASHES.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 0f,
                            r * 0.72f, r * 1.04f, -180f, 180f,
                            BLOOD_R, BLOOD_G, BLOOD_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, 10f));
                    SLASHES.add(new SlashArc(p.x(), p.y() + 0.45, p.z(), yawDeg + 45f, 0f, 0f,
                            r * 0.44f, r * 0.72f, -180f, 180f,
                            CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, 9f));
                } else {
                    // Hit 6: 2 dải vệt chém chữ X màu đỏ rực!
                    SLASHES.add(new SlashArc(p.x(), p.y() + 0.6, p.z(), yawDeg, 0f, 42f,
                            r * 0.55f, r * 1.04f, -72f, 72f,
                            CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, 10f));
                    SLASHES.add(new SlashArc(p.x(), p.y() + 0.6, p.z(), yawDeg, 0f, -42f,
                            r * 0.55f, r * 1.04f, -72f, 72f,
                            BLOOD_R, BLOOD_G, BLOOD_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, 10f));
                }
            }
            case NightmareVfxPayload.KIND_THRUST_DRILL -> {
                // Hit 4: Mũi khoan ánh sáng đỏ thẫm dọc lưỡi kiếm 15 blocks!
                float dur = Math.max(8f, p.aux());
                BEAMS.add(new BeamOrChain(p.x(), p.y(), p.z(), hDir.x, 0.0, hDir.z,
                        r, 1.35f, 0.08f, false,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
                RINGS.add(new ShockRing3D(p.x() + hDir.x * 3.5, p.y(), p.z() + hDir.z * 3.5,
                        0.6f, 3.8f, 0.65f, 0.25f, 0.0f, true, yawDeg,
                        SCARLET_R, SCARLET_G, SCARLET_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
            }
            case NightmareVfxPayload.KIND_SLAM_SHOCKWAVE -> {
                float dur = Math.max(8f, p.aux());
                RINGS.add(new ShockRing3D(p.x(), p.y(), p.z(),
                        Math.max(1.0f, r * 0.16f), r, Math.max(0.8f, r * 0.14f), 0.35f, 0.14f, false, 0f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, dur));
            }
            case NightmareVfxPayload.KIND_VERTICAL_CIRCLE -> {
                int dur = Math.max(8, p.aux() & 0xFFF);
                int tag = (p.aux() >>> 12) & 0xFFFF;
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0f, r,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, dur, tag));
            }
            case NightmareVfxPayload.KIND_FLAT_CIRCLE -> {
                int dur = Math.max(10, p.aux() & 0xFFF);
                int tag = (p.aux() >>> 12) & 0xFFFF;
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y(), p.z(), r * 0.25f, r, 0.10f, 3.0f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, SCARLET_R, SCARLET_G, SCARLET_B,
                        clientTick, Math.min(7f, dur * 0.25f), dur, tag));
            }
            case NightmareVfxPayload.KIND_CRESCENT_PROJECTILE -> {
                int rollCode = p.aux();
                if (rollCode == 0) {
                    // Skill 1: Lưỡi liềm kiếm khí khổng lồ cao 8b, rộng 10b bay 35b!
                    CRESCENTS.add(new CrescentWaveProj(p.x(), p.y(), p.z(), hDir.x, 0.0, hDir.z,
                            r, 5.4f, 4.2f, 24f, clientTick, 22f));
                } else if (rollCode == 1) {
                    CRESCENTS.add(new CrescentWaveProj(p.x(), p.y(), p.z(), hDir.x, 0.0, hDir.z,
                            r, 4.0f, 3.2f, 40f, clientTick, 18f));
                } else if (rollCode == 2) {
                    CRESCENTS.add(new CrescentWaveProj(p.x(), p.y(), p.z(), hDir.x, 0.0, hDir.z,
                            r, 4.0f, 3.2f, -40f, clientTick, 18f));
                } else {
                    // Nhịp 3 Chéo X kép!
                    CRESCENTS.add(new CrescentWaveProj(p.x(), p.y(), p.z(), hDir.x, 0.0, hDir.z,
                            r, 4.4f, 3.6f, 42f, clientTick, 18f));
                    CRESCENTS.add(new CrescentWaveProj(p.x(), p.y(), p.z(), hDir.x, 0.0, hDir.z,
                            r, 4.4f, 3.6f, -42f, clientTick, 18f));
                }
            }
            case NightmareVfxPayload.KIND_FALLING_SWORD -> {
                float dropDist = Math.max(8f, Math.abs(p.dirY()));
                float travel = Math.max(5f, p.aux());
                FALLING_SWORDS.add(new FallingLightSword(p.x(), p.y(), p.z(),
                        dropDist, 10.5f, 1.55f, clientTick, travel, 7f));
            }
            case NightmareVfxPayload.KIND_METEOR_ERUPTION -> {
                float dur = Math.max(20f, p.aux());
                // Đại ma pháp trận 2D phẳng kiểu Fairy Tail bán kính 15 blocks!
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y(), p.z(), 3.0f, r, 0.12f, 3.4f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B,
                        clientTick, 6f, dur, 0));
                RINGS.add(new ShockRing3D(p.x(), p.y(), p.z(),
                        2.0f, r * 1.15f, 2.0f, 0.65f, 0.18f, false, 0f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, 18f));
                // 6 đường chém ánh sáng trồi lên từ mặt đất!
                for (int i = 0; i < 6; i++) {
                    float aDeg = yawDeg + i * 60.0f;
                    double aRad = Math.toRadians(aDeg);
                    double sx = p.x() + Math.sin(aRad) * (r * 0.48);
                    double sz = p.z() + Math.cos(aRad) * (r * 0.48);
                    STREAKS.add(new GroundSlashStreak(sx, p.y() + 0.15, sz,
                            aDeg, (i % 2 == 0 ? 18f : -18f), 9.5f, 6.2f, clientTick, 18f));
                }
            }
            case NightmareVfxPayload.KIND_SOUL_CHAIN -> {
                double len = dir.length();
                if (len > 0.5) {
                    Vec3 n = dir.scale(1.0 / len);
                    float dur = Math.max(10f, p.aux());
                    BEAMS.add(new BeamOrChain(p.x(), p.y(), p.z(), n.x, n.y, n.z,
                            (float) len, 0.68f, 0.68f, true,
                            CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
                    // Vòng trói đỏ tại điểm chộp mục tiêu
                    RINGS.add(new ShockRing3D(p.x() + dir.x, p.y() + dir.y, p.z() + dir.z,
                            0.5f, 2.8f, 0.55f, 0.45f, 0.0f, false, 0f,
                            SCARLET_R, SCARLET_G, SCARLET_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
                }
            }
            case NightmareVfxPayload.KIND_DOMAIN_SLASH -> {
                // Vệt chém không gian ngẫu nhiên trong Lãnh Địa Hắc Ám!
                STREAKS.add(new GroundSlashStreak(p.x(), p.y(), p.z(),
                        yawDeg, (float) p.aux(), r, 2.4f, clientTick, 11f));
            }
            case NightmareVfxPayload.KIND_ECLIPSE_CHARGE -> {
                float dur = Math.max(20f, p.aux());
                // Đại vòng phép 2D khổng lồ trên bầu trời + cột tụ năng lượng kéo dài đôi đại kiếm!
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y(), p.z(), 4.0f, r, 0.0f, -4.0f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B,
                        clientTick, 8f, dur, 0));
                BEAMS.add(new BeamOrChain(p.x(), p.y(), p.z(), 0.0, -1.0, 0.0,
                        25.0f, 3.2f, 1.4f, false,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
            }
            case NightmareVfxPayload.KIND_ECLIPSE_CLEAVE -> {
                float dur = Math.max(18f, p.aux());
                // Nhát chém ngang khổng lồ quét sạch 22 blocks trước mặt!
                SLASHES.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 0f,
                        r * 0.42f, r * 1.06f, -108f, 108f,
                        BLOOD_R, BLOOD_G, BLOOD_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, dur));
                SLASHES.add(new SlashArc(p.x(), p.y() + 0.18, p.z(), yawDeg, 0f, 0f,
                        r * 0.78f, r * 1.04f, -102f, 102f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, dur * 0.85f));
                RINGS.add(new ShockRing3D(p.x(), p.y() - 2.6, p.z(),
                        3.0f, r * 1.12f, 2.6f, 0.8f, 0.16f, false, 0f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
            }
            case NightmareVfxPayload.KIND_AEGIS_REFLECT -> {
                float dur = Math.max(10f, p.aux());
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0f, r * 1.15f,
                        SCARLET_R, SCARLET_G, SCARLET_B, CORE_R, CORE_G, CORE_B, clientTick, dur, 0));
                RINGS.add(new ShockRing3D(p.x(), p.y(), p.z(),
                        1.0f, r * 1.5f, 1.0f, 0.35f, 0.0f, true, yawDeg,
                        SCARLET_R, SCARLET_G, SCARLET_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
            }
            case NightmareVfxPayload.KIND_PARRY_CLANG -> {
                // Tia lửa đỏ trắng chữ X + vòng sáng kim loại "CLANG!"
                float dur = Math.max(8f, p.aux());
                STREAKS.add(new GroundSlashStreak(p.x(), p.y(), p.z(), yawDeg + 90f, 45f, r, 1.4f, clientTick, dur));
                STREAKS.add(new GroundSlashStreak(p.x(), p.y(), p.z(), yawDeg + 90f, -45f, r, 1.4f, clientTick, dur));
                RINGS.add(new ShockRing3D(p.x(), p.y(), p.z(),
                        0.4f, r * 0.95f, 0.55f, 0.25f, 0.0f, true, yawDeg,
                        SCARLET_R, SCARLET_G, SCARLET_B, CORE_R, CORE_G, CORE_B, clientTick, dur));
            }
            case NightmareVfxPayload.KIND_SHADOW_AFTERIMAGE -> {
                float dur = Math.max(14f, p.aux());
                SILHOUETTES.add(new ShadowSilhouette(p.x(), p.y(), p.z(), yawDeg, r, clientTick, dur));
                RINGS.add(new ShockRing3D(p.x(), p.y(), p.z(),
                        1.2f, 7.5f, 0.9f, 0.35f, 0.14f, false, 0f,
                        BLOOD_R, BLOOD_G, BLOOD_B, CRIMSON_R, CRIMSON_G, CRIMSON_B, clientTick, 12f));
            }
            case NightmareVfxPayload.KIND_PHASE_BURST -> {
                float dur = Math.max(28f, p.aux());
                FLAT_CIRCLES.add(new FlatCircle(p.x(), p.y(), p.z(), 4.0f, r, 0.14f, 4.2f,
                        SCARLET_R, SCARLET_G, SCARLET_B, CORE_R, CORE_G, CORE_B, clientTick, 8f, dur, 0));
                BEAMS.add(new BeamOrChain(p.x(), p.y(), p.z(), 0.0, 1.0, 0.0,
                        32.0f, 3.6f, 6.2f, false,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, CORE_R, CORE_G, CORE_B, clientTick, dur * 0.85f));
                RINGS.add(new ShockRing3D(p.x(), p.y(), p.z(),
                        2.5f, r * 1.4f, 2.4f, 0.85f, 0.18f, false, 0f,
                        SCARLET_R, SCARLET_G, SCARLET_B, CORE_R, CORE_G, CORE_B, clientTick, 22f));
            }
            case NightmareVfxPayload.KIND_SPIKE_ERUPT -> {
                RINGS.add(new ShockRing3D(p.x(), p.y(), p.z(),
                        0.4f, r * 1.8f, 0.45f, 0.25f, 0.12f, false, 0f,
                        CRIMSON_R, CRIMSON_G, CRIMSON_B, SCARLET_R, SCARLET_G, SCARLET_B, clientTick, 10f));
            }
            default -> {}
        }
    }

    // =========================================================================
    // WORLD RENDER LOOP (WorldRenderEvents.AFTER_TRANSLUCENT)
    // =========================================================================
    public static void renderAll(WorldRenderContext context, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && VERT_CIRCLES.isEmpty() && RINGS.isEmpty()
                && SLASHES.isEmpty() && CRESCENTS.isEmpty() && FALLING_SWORDS.isEmpty()
                && BEAMS.isEmpty() && STREAKS.isEmpty() && SILHOUETTES.isEmpty()) {
            return;
        }
        MultiBufferSource consumers = context.consumers();
        PoseStack poseStack = context.matrixStack();
        Camera camera = context.camera();
        if (consumers == null || poseStack == null || camera == null) return;

        float pt = context.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = SmoothAnimMath.exactTime(clientTick, pt);
        Vec3 cam = camera.getPosition();
        Frustum frustum = context.frustum();

        renderFlatCircles(poseStack, consumers, camera, cam, frustum, now);
        renderVerticalCircles(poseStack, consumers, camera, cam, frustum, now);
        renderRings(poseStack, consumers, camera, cam, now);
        renderSlashes(poseStack, consumers, camera, cam, now);
        renderCrescents(poseStack, consumers, camera, cam, frustum, now);
        renderFallingSwords(poseStack, consumers, camera, cam, now);
        renderBeams(poseStack, consumers, camera, cam, frustum, now);
        renderStreaks(poseStack, consumers, camera, cam, now);
        renderSilhouettes(poseStack, consumers, camera, cam, now);
    }

    private static void renderFlatCircles(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, Frustum frustum, double now) {
        if (FLAT_CIRCLES.isEmpty()) return;
        FLAT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (FLAT_CIRCLES.isEmpty()) return;

        // Pass 1: Outer Fairy Tail ring (1 shared BufferBuilder per RenderType in MC 1.21.1!)
        VertexConsumer outerVc = buf.getBuffer(NkRenderTypes.MAGIC_OUTER);
        for (FlatCircle c : FLAT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float expT = Mth.clamp(age / Math.max(1f, c.expandTicks), 0f, 1f);
            float rad = Mth.lerp(SmoothAnimMath.easeOutCubic(expT), c.startR, c.endR);
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, c.x, c.y + c.yOff, c.z, rad + 1.0, MAX_RENDER_DIST)) {
                continue;
            }
            float fade = SmoothAnimMath.envelope(t, 0.12f, 0.78f);
            float spin = age * c.spinSpeed;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y + c.yOff - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(spin * Mth.DEG_TO_RAD));
            emitHorizontalQuad(outerVc, ps.last().pose(), rad, c.or, c.og, c.ob, fade * 0.92f);
            ps.popPose();
        }

        // Pass 2: Inner counter-rotating Knight crest
        VertexConsumer innerVc = buf.getBuffer(NkRenderTypes.MAGIC_INNER);
        for (FlatCircle c : FLAT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float expT = Mth.clamp(age / Math.max(1f, c.expandTicks), 0f, 1f);
            float rad = Mth.lerp(SmoothAnimMath.easeOutCubic(expT), c.startR, c.endR);
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, c.x, c.y + c.yOff, c.z, rad + 1.0, MAX_RENDER_DIST)) {
                continue;
            }
            float fade = SmoothAnimMath.envelope(t, 0.12f, 0.78f);
            float spin = age * c.spinSpeed;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y + c.yOff + 0.03 - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY((-spin * 1.45f) * Mth.DEG_TO_RAD));
            emitHorizontalQuad(innerVc, ps.last().pose(), rad * 0.78f, c.ir, c.ig, c.ib, fade * 0.96f);
            ps.popPose();
        }
    }

    private static void renderVerticalCircles(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, Frustum frustum, double now) {
        if (VERT_CIRCLES.isEmpty()) return;
        VERT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (VERT_CIRCLES.isEmpty()) return;

        // Pass 1: Outer vertical Fairy Tail ring
        VertexConsumer outerVc = buf.getBuffer(NkRenderTypes.MAGIC_OUTER);
        for (VerticalCircle c : VERT_CIRCLES) {
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, c.x, c.y, c.z, c.radius + 1.0, MAX_RENDER_DIST)) {
                continue;
            }
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float open = Mth.clamp(age / 4f, 0f, 1f);
            float rad = c.radius * (0.35f + 0.65f * SmoothAnimMath.easeOutQuad(open));
            float fade = SmoothAnimMath.envelope(t, 0.15f, 0.75f);
            float spin = age * 6.5f;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(c.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(c.pitchDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(spin * Mth.DEG_TO_RAD));
            emitVerticalQuad(outerVc, ps.last().pose(), rad, c.or, c.og, c.ob, fade * 0.92f);
            ps.popPose();
        }

        // Pass 2: Inner counter-rotating Knight crest
        VertexConsumer innerVc = buf.getBuffer(NkRenderTypes.MAGIC_INNER);
        for (VerticalCircle c : VERT_CIRCLES) {
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, c.x, c.y, c.z, c.radius + 1.0, MAX_RENDER_DIST)) {
                continue;
            }
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float open = Mth.clamp(age / 4f, 0f, 1f);
            float rad = c.radius * (0.35f + 0.65f * SmoothAnimMath.easeOutQuad(open));
            float fade = SmoothAnimMath.envelope(t, 0.15f, 0.75f);
            float spin = age * 6.5f;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(c.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(c.pitchDeg * Mth.DEG_TO_RAD));
            ps.translate(0.0, 0.0, 0.05);
            ps.mulPose(SCRATCH_Q.rotationZ((-spin * 1.5f) * Mth.DEG_TO_RAD));
            emitVerticalQuad(innerVc, ps.last().pose(), rad * 0.76f, c.ir, c.ig, c.ib, fade * 0.98f);
            ps.popPose();
        }
    }

    private static void renderRings(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (RINGS.isEmpty()) return;
        RINGS.removeIf(r -> (now - r.startTick) >= r.durationTicks);
        if (RINGS.isEmpty()) return;
        VertexConsumer vc = buf.getBuffer(NkRenderTypes.RING_SOFT);

        for (ShockRing3D r : RINGS) {
            float age = (float) (now - r.startTick);
            float t = Mth.clamp(age / Math.max(1f, r.durationTicks), 0f, 1f);
            float ease = SmoothAnimMath.easeOutQuad(t);
            float outerR = Mth.lerp(ease, r.startR, r.endR);
            if (!VfxRenderHelper.isSphereInRange(camera, cam, r.x, r.y + r.yOff, r.z, outerR + r.bandHeight + 1.0, MAX_RENDER_DIST)) {
                continue;
            }
            float innerR = Math.max(0.15f, outerR - r.bandWidth);
            float fade = (1f - t) * (1f - t * 0.35f);

            ps.pushPose();
            ps.translate(r.x - cam.x, r.y + r.yOff - cam.y, r.z - cam.z);
            if (r.vertical) {
                ps.mulPose(SCRATCH_Q.rotationY(r.yawDeg * Mth.DEG_TO_RAD));
                ps.mulPose(SCRATCH_Q.rotationX(Mth.HALF_PI));
            }
            Matrix4f mat = ps.last().pose();
            int or = Math.round(r.or * fade), og = Math.round(r.og * fade), ob = Math.round(r.ob * fade);
            int ir = Math.round(r.ir * fade), ig = Math.round(r.ig * fade), ib = Math.round(r.ib * fade);

            for (int i = 0; i < SEG_24; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / SEG_24);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / SEG_24);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                float u0 = (float) i / SEG_24, u1 = (float) (i + 1) / SEG_24;

                // Flat expanding band
                vtx(vc, mat, c0 * innerR, 0f, s0 * innerR, u0, 0f, ir, ig, ib, 255);
                vtx(vc, mat, c1 * innerR, 0f, s1 * innerR, u1, 0f, ir, ig, ib, 255);
                vtx(vc, mat, c1 * outerR, 0f, s1 * outerR, u1, 1f, or, og, ob, 255);
                vtx(vc, mat, c0 * outerR, 0f, s0 * outerR, u0, 1f, or, og, ob, 255);

                // Crisp 3D rim height
                if (r.bandHeight > 0.05f) {
                    vtx(vc, mat, c0 * outerR, 0f, s0 * outerR, u0, 0f, or, og, ob, 255);
                    vtx(vc, mat, c1 * outerR, 0f, s1 * outerR, u1, 0f, or, og, ob, 255);
                    vtx(vc, mat, c1 * outerR, r.bandHeight * (1f - t * 0.6f), s1 * outerR, u1, 1f, ir, ig, ib, 255);
                    vtx(vc, mat, c0 * outerR, r.bandHeight * (1f - t * 0.6f), s0 * outerR, u0, 1f, ir, ig, ib, 255);
                }
            }
            ps.popPose();
        }
    }

    private static void renderSlashes(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (SLASHES.isEmpty()) return;
        SLASHES.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        if (SLASHES.isEmpty()) return;
        VertexConsumer vc = buf.getBuffer(NkRenderTypes.SLASH_RIBBON);

        for (SlashArc s : SLASHES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, s.x, s.y, s.z, s.outerR * 1.15 + 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            float age = (float) (now - s.startTick);
            float t = Mth.clamp(age / Math.max(1f, s.durationTicks), 0f, 1f);
            float fade = SmoothAnimMath.envelope(t, 0.14f, 0.14f);
            float grow = 0.88f + 0.16f * SmoothAnimMath.easeOutQuad(t);

            ps.pushPose();
            ps.translate(s.x - cam.x, s.y - cam.y, s.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(s.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(s.pitchDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            int br = Math.round(s.br * fade), bg = Math.round(s.bg * fade), bb = Math.round(s.bb * fade);
            int rr = Math.round(s.rimR * fade), rg = Math.round(s.rimG * fade), rb = Math.round(s.rimB * fade);
            float inR = s.innerR * grow;
            float outR = s.outerR * grow;

            for (int i = 0; i < SEG_24; i++) {
                float u0 = (float) i / SEG_24;
                float u1 = (float) (i + 1) / SEG_24;
                float a0 = Mth.lerp(u0, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                // Local +Z is forward!
                float x0 = Mth.sin(a0), z0 = Mth.cos(a0);
                float x1 = Mth.sin(a1), z1 = Mth.cos(a1);

                vtx(vc, mat, x0 * inR, 0f, z0 * inR, u0, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1 * inR, 0f, z1 * inR, u1, 0f, br, bg, bb, 255);
                vtx(vc, mat, x1 * outR, 0f, z1 * outR, u1, 1f, rr, rg, rb, 255);
                vtx(vc, mat, x0 * outR, 0f, z0 * outR, u0, 1f, rr, rg, rb, 255);
            }
            ps.popPose();
        }
    }

    private static void renderCrescents(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, Frustum frustum, double now) {
        if (CRESCENTS.isEmpty()) return;
        CRESCENTS.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        if (CRESCENTS.isEmpty()) return;
        VertexConsumer vc = buf.getBuffer(NkRenderTypes.SLASH_RIBBON);

        for (CrescentWaveProj c : CRESCENTS) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
            float dist = c.totalDist * t;
            double cx = c.startX + c.dirX * dist;
            double cy = c.startY + c.dirY * dist;
            double cz = c.startZ + c.dirZ * dist;
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, cx, cy, cz,
                    Math.max(c.waveRadius, c.waveHeight) * 1.25 + 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            float fade = SmoothAnimMath.envelope(t, 0.10f, 0.78f);
            float yawRad = (float) Math.atan2(c.dirX, c.dirZ);

            ps.pushPose();
            ps.translate(cx - cam.x, cy - cam.y, cz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(yawRad));
            ps.mulPose(SCRATCH_Q.rotationZ(c.rollDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            int br = Math.round(CRIMSON_R * fade), bg = Math.round(CRIMSON_G * fade), bb = Math.round(CRIMSON_B * fade);
            int cr = Math.round(CORE_R * fade), cg = Math.round(CORE_G * fade), cb = Math.round(CORE_B * fade);

            // 20-segment vertical curved crescent blade wave (height = 2 * waveHeight, forward arc depth = waveRadius)
            for (int i = 0; i < SEG_20; i++) {
                float u0 = (float) i / SEG_20;
                float u1 = (float) (i + 1) / SEG_20;
                float a0 = Mth.lerp(u0, -78f, 78f) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, -78f, 78f) * Mth.DEG_TO_RAD;

                float y0 = Mth.sin(a0) * c.waveHeight;
                float y1 = Mth.sin(a1) * c.waveHeight;
                float zFront0 = Mth.cos(a0) * c.waveRadius;
                float zFront1 = Mth.cos(a1) * c.waveRadius;
                float zBack0 = zFront0 - 2.6f * (0.4f + 0.6f * Mth.cos(a0));
                float zBack1 = zFront1 - 2.6f * (0.4f + 0.6f * Mth.cos(a1));

                // Cross-plane 1 (main vertical blade crescent)
                vtx(vc, mat, 0f, y0, zBack0, u0, 0f, br, bg, bb, 255);
                vtx(vc, mat, 0f, y1, zBack1, u1, 0f, br, bg, bb, 255);
                vtx(vc, mat, 0f, y1, zFront1, u1, 1f, cr, cg, cb, 255);
                vtx(vc, mat, 0f, y0, zFront0, u0, 1f, cr, cg, cb, 255);

                // Cross-plane 2 (horizontal width rib for 3D volumetric thickness from above!)
                float hw0 = c.waveRadius * 0.55f * Mth.cos(a0);
                float hw1 = c.waveRadius * 0.55f * Mth.cos(a1);
                vtx(vc, mat, -hw0, y0, zBack0, u0, 0f, br, bg, bb, 255);
                vtx(vc, mat, -hw1, y1, zBack1, u1, 0f, br, bg, bb, 255);
                vtx(vc, mat, hw1, y1, zFront1, u1, 1f, cr, cg, cb, 255);
                vtx(vc, mat, hw0, y0, zFront0, u0, 1f, cr, cg, cb, 255);
            }
            ps.popPose();
        }
    }

    private static void renderFallingSwords(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (FALLING_SWORDS.isEmpty()) return;
        FALLING_SWORDS.removeIf(s -> (now - s.startTick) >= (s.travelTicks + s.holdTicks));
        if (FALLING_SWORDS.isEmpty()) return;
        VertexConsumer vc = buf.getBuffer(NkRenderTypes.LIGHT_SWORD);

        for (FallingLightSword s : FALLING_SWORDS) {
            float age = (float) (now - s.startTick);
            float moveT = Mth.clamp(age / Math.max(1f, s.travelTicks), 0f, 1f);
            // EaseInQuad plunge accelerating straight into the ground!
            float drop = s.dropDist * SmoothAnimMath.easeInQuad(moveT);
            double tipY = s.startY - drop;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, s.x, tipY + s.swordLen * 0.5, s.z, s.swordLen * 0.6 + 2.0, MAX_RENDER_DIST)) {
                continue;
            }
            float fade = age <= s.travelTicks
                    ? Mth.clamp(age / 2.0f, 0.3f, 1.0f)
                    : SmoothAnimMath.smoothstep(Mth.clamp(1.0f - (age - s.travelTicks) / Math.max(1f, s.holdTicks), 0f, 1f));

            int r = Math.round(SCARLET_R * fade);
            int g = Math.round(SCARLET_G * fade);
            int b = Math.round(SCARLET_B * fade);
            int cr = Math.round(CORE_R * fade);
            int cg = Math.round(CORE_G * fade);
            int cb = Math.round(CORE_B * fade);

            ps.pushPose();
            ps.translate(s.x - cam.x, tipY - cam.y, s.z - cam.z);
            // Two perpendicular crossed quads forming a crisp 3D glowing greatsword from every angle!
            for (int plane = 0; plane < 2; plane++) {
                ps.pushPose();
                ps.mulPose(SCRATCH_Q.rotationY((plane * 90f + 45f) * Mth.DEG_TO_RAD));
                Matrix4f mat = ps.last().pose();
                float hw = s.swordHalfWidth;
                float h = s.swordLen;
                // v=0 is pommel (top), v=1 is blade tip (bottom y=0)
                vtx(vc, mat, -hw, h, 0f, 0f, 0f, r, g, b, 255);
                vtx(vc, mat, hw, h, 0f, 1f, 0f, r, g, b, 255);
                vtx(vc, mat, hw, 0f, 0f, 1f, 1f, cr, cg, cb, 255);
                vtx(vc, mat, -hw, 0f, 0f, 0f, 1f, cr, cg, cb, 255);
                ps.popPose();
            }
            ps.popPose();
        }
    }

    private static void renderBeams(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, Frustum frustum, double now) {
        if (BEAMS.isEmpty()) return;
        BEAMS.removeIf(b -> (now - b.startTick) >= b.durationTicks);
        if (BEAMS.isEmpty()) return;

        for (int pass = 0; pass < 2; pass++) {
            boolean wantChain = (pass == 0);
            VertexConsumer vc = null;
            for (BeamOrChain b : BEAMS) {
                if (b.chainTexture != wantChain) continue;
                double halfLen = b.length * 0.5;
                if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam,
                        b.x + b.dx * halfLen, b.y + b.dy * halfLen, b.z + b.dz * halfLen,
                        halfLen + Math.max(b.radiusStart, b.radiusEnd) + 1.5, MAX_RENDER_DIST)) {
                    continue;
                }
                if (vc == null) {
                    vc = buf.getBuffer(wantChain ? NkRenderTypes.SOUL_CHAIN : NkRenderTypes.BEAM_SMOOTH);
                }
                float age = (float) (now - b.startTick);
                float t = Mth.clamp(age / Math.max(1f, b.durationTicks), 0f, 1f);
                float fade = SmoothAnimMath.envelope(t, 0.12f, 0.12f);

                ps.pushPose();
                ps.translate(b.x - cam.x, b.y - cam.y, b.z - cam.z);
                ps.mulPose(SCRATCH_Q.rotationTo(0f, 1f, 0f, (float) b.dx, (float) b.dy, (float) b.dz));
                Matrix4f mat = ps.last().pose();

                float vScroll = -age * (b.chainTexture ? 0.28f : 0.45f);
                float vLen = b.chainTexture ? Math.max(2.0f, b.length * 0.45f) : 1.0f;

                emitTube20(vc, mat, b.length, b.radiusStart, b.radiusEnd, vScroll, vScroll + vLen,
                        Math.round(b.or * fade), Math.round(b.og * fade), Math.round(b.ob * fade));
                emitTube20(vc, mat, b.length, b.radiusStart * 0.45f, b.radiusEnd * 0.45f, vScroll * 1.4f, vScroll * 1.4f + vLen,
                        Math.round(b.ir * fade), Math.round(b.ig * fade), Math.round(b.ib * fade));
                ps.popPose();
            }
        }
    }

    private static void renderStreaks(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (STREAKS.isEmpty()) return;
        STREAKS.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        if (STREAKS.isEmpty()) return;
        VertexConsumer vc = buf.getBuffer(NkRenderTypes.SLASH_RIBBON);

        for (GroundSlashStreak s : STREAKS) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, s.x, s.y, s.z, Math.max(s.length, s.height) * 0.7 + 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            float age = (float) (now - s.startTick);
            float t = Mth.clamp(age / Math.max(1f, s.durationTicks), 0f, 1f);
            float fade = SmoothAnimMath.envelope(t, 0.18f, 0.18f);
            float stretch = 0.65f + 0.45f * SmoothAnimMath.easeOutQuad(t);

            ps.pushPose();
            ps.translate(s.x - cam.x, s.y - cam.y, s.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(s.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(s.tiltDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            float hl = s.length * 0.5f * stretch;
            float hh = s.height * 0.5f;
            int cr = Math.round(CRIMSON_R * fade), cg = Math.round(CRIMSON_G * fade), cb = Math.round(CRIMSON_B * fade);
            int er = Math.round(CORE_R * fade), eg = Math.round(CORE_G * fade), eb = Math.round(CORE_B * fade);

            vtx(vc, mat, 0f, -hh, -hl, 0f, 0f, cr, cg, cb, 255);
            vtx(vc, mat, 0f, -hh, hl, 1f, 0f, cr, cg, cb, 255);
            vtx(vc, mat, 0f, hh, hl, 1f, 1f, er, eg, eb, 255);
            vtx(vc, mat, 0f, hh, -hl, 0f, 1f, er, eg, eb, 255);
            ps.popPose();
        }
    }

    private static void renderSilhouettes(PoseStack ps, MultiBufferSource buf, Camera camera, Vec3 cam, double now) {
        if (SILHOUETTES.isEmpty()) return;
        SILHOUETTES.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        if (SILHOUETTES.isEmpty()) return;
        VertexConsumer vc = buf.getBuffer(NkRenderTypes.SHADOW_SILH);

        for (ShadowSilhouette s : SILHOUETTES) {
            float age = (float) (now - s.startTick);
            float t = Mth.clamp(age / Math.max(1f, s.durationTicks), 0f, 1f);
            float rise = t * 1.4f;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, s.x, s.y + s.scale * 1.15 + rise, s.z, s.scale * 1.5 + 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            float fade = SmoothAnimMath.smoothstep(1f - t) * 0.85f;

            ps.pushPose();
            ps.translate(s.x - cam.x, s.y + s.scale * 1.15f + rise - cam.y, s.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-camera.getYRot() * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();
            float hs = s.scale * 1.35f;
            int r = Math.round(CRIMSON_R * fade), g = Math.round(CRIMSON_G * fade), b = Math.round(CRIMSON_B * fade);

            vtx(vc, mat, -hs, -hs, 0f, 0f, 1f, r, g, b, 255);
            vtx(vc, mat, hs, -hs, 0f, 1f, 1f, r, g, b, 255);
            vtx(vc, mat, hs, hs, 0f, 1f, 0f, r, g, b, 255);
            vtx(vc, mat, -hs, hs, 0f, 0f, 0f, r, g, b, 255);
            ps.popPose();
        }
    }

    // =========================================================================
    // PRIMITIVE HELPERS
    // =========================================================================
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

    private static void emitTube20(VertexConsumer vc, Matrix4f mat, float len, float r0, float r1,
                                   float v0, float v1, int cr, int cg, int cb) {
        for (int i = 0; i < SEG_20; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / SEG_20);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / SEG_20);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float u0 = (float) i / SEG_20, u1 = (float) (i + 1) / SEG_20;

            vtx(vc, mat, c0 * r0, 0f, s0 * r0, u0, v0, cr, cg, cb, 255);
            vtx(vc, mat, c1 * r0, 0f, s1 * r0, u1, v0, cr, cg, cb, 255);
            vtx(vc, mat, c1 * r1, len, s1 * r1, u1, v1, cr, cg, cb, 255);
            vtx(vc, mat, c0 * r1, len, s0 * r1, u0, v1, cr, cg, cb, 255);
        }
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

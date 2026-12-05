package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.network.CerberusVfxPayload;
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
 * Hệ thống VFX Tối Giản Sắc Nét Additive 24-Segment cho Boss Cerberus v5:
 * - 100% hòa trộn cộng sáng (`ADDITIVE_TRANSPARENCY` + `RENDERTYPE_EYES_SHADER`) với bộ texture trắng trên nền đen
 *   (`cerberus_*.png`) -> 0 viền đen, 0 khói mù, ánh sáng cam đỏ dung nham sắc lẹm!
 * - Bảng màu chuẩn Cerberus: Đỏ dung nham (#FF3D00), Cam địa ngục (#FF6D00), Vàng nóng chảy (#FFB300), Lõi trắng vàng (#FFF4C4).
 * - Đầy đủ hiệu ứng:
 *   + Vệt cào 3 đường / chữ X / quét đuôi / hất tung / kiếm khí lửa 12b Pha 2
 *   + 3 vòng phép Fairy Tail cam vàng + 3 luồng UV-Scrolling 32b (Tri-Breath)
 *   + Đại ma pháp trận 14b + 13 cột đá dung nham 6 cạnh (Tartarus Magma Prison)
 *   + 6 vòng phép trời (tự xóa sạch ngay khi chạm đất!) + 6 tia lửa thiên thạch lao cắm đất (Hellfire Meteor Barrage)
 *   + Vòng phép 3 lớp Fairy Tail + cột lửa nén 38b 3 lớp 24 cạnh + 6 vòng nhẫn trượt (Trinity Hell-Beam)
 *   + Phễu bão lửa xoáy tròn 24 cạnh cuộn UV chéo bán kính 13b (Infernal Maelstrom Spin)
 *   + 3 sợi xích năng lượng đỏ cam cuộn UV mắt xích + vòng trói (Chains of Hades)
 *   + Hàng gai nham thạch 24b dọc đường thẳng (Chthonic Shockwave)
 *   + Vòng phép chắn trước mặt, tia lửa gạt kiếm "Klang!" & bùng nổ Overdrive Pha 2!
 */
public final class CerberusVfxRenderer {
    public static final ResourceLocation MAGIC_OUTER_TEX = AbyssalRpgMod.id("textures/vfx/cerberus_magic_outer.png");
    public static final ResourceLocation MAGIC_INNER_TEX = AbyssalRpgMod.id("textures/vfx/cerberus_magic_inner.png");
    public static final ResourceLocation FLAME_STREAM_TEX = AbyssalRpgMod.id("textures/vfx/cerberus_flame_stream.png");
    public static final ResourceLocation VORTEX_SWIRL_TEX = AbyssalRpgMod.id("textures/vfx/cerberus_vortex_swirl.png");
    public static final ResourceLocation CLAW_SLASH_TEX = AbyssalRpgMod.id("textures/vfx/cerberus_claw_slash.png");
    public static final ResourceLocation CHAIN_LINK_TEX = AbyssalRpgMod.id("textures/vfx/cerberus_chain_link.png");
    public static final ResourceLocation RING_SOFT_TEX = AbyssalRpgMod.id("textures/vfx/leviathan_ring_soft.png");

    // --- Bảng màu Dung Nham Địa Ngục ---
    private static final int LAVA_R = 255, LAVA_G = 54,  LAVA_B = 10;  // #FF360A — Đỏ dung nham
    private static final int FIRE_R = 255, FIRE_G = 112, FIRE_B = 12;  // #FF700C — Cam địa ngục
    private static final int GOLD_R = 255, GOLD_G = 186, GOLD_B = 24;  // #FFBA18 — Cam vàng nóng chảy
    private static final int CORE_R = 255, CORE_G = 246, CORE_B = 200; // #FFF6C8 — Lõi trắng vàng

    private static final int SEG_24 = 24;
    private static final int SEG_20 = 20;

    private static final class CerbRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER  = createAdditive("abyssalrpg_cerb_add_magic_outer",  MAGIC_OUTER_TEX,  1536);
        private static final RenderType MAGIC_INNER  = createAdditive("abyssalrpg_cerb_add_magic_inner",  MAGIC_INNER_TEX,  1536);
        private static final RenderType FLAME_STREAM = createAdditive("abyssalrpg_cerb_add_flame_stream", FLAME_STREAM_TEX, 2048);
        private static final RenderType VORTEX_SWIRL = createAdditive("abyssalrpg_cerb_add_vortex_swirl", VORTEX_SWIRL_TEX, 2048);
        private static final RenderType CLAW_SLASH   = createAdditive("abyssalrpg_cerb_add_claw_slash",   CLAW_SLASH_TEX,   2048);
        private static final RenderType CHAIN_LINK   = createAdditive("abyssalrpg_cerb_add_chain_link",   CHAIN_LINK_TEX,   1024);
        private static final RenderType RING_SOFT    = createAdditive("abyssalrpg_cerb_add_ring_soft",    RING_SOFT_TEX,    1024);
        private static final RenderType BEAM_SMOOTH  = createAdditive("abyssalrpg_cerb_add_beam_smooth",  VfxRenderHelper.BEAM_TEX, 2048);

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

        private CerbRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    // =========================================================================
    // CÁC ĐỐI TƯỢNG HIỆU ỨNG CLIENT
    // =========================================================================
    private static final class FlatMagicCircle {
        final double x, y, z;
        final float startR, endR, yOff, spinSpeed;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float expandTicks, durationTicks;
        final int tagId;

        FlatMagicCircle(double x, double y, double z, float startR, float endR, float yOff, float spinSpeed,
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
        final int ringCount;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float durationTicks;
        final int tagId;

        VerticalCircle(double x, double y, double z, float yawDeg, float pitchDeg, float radius, int ringCount,
                       int or, int og, int ob, int ir, int ig, int ib,
                       long startTick, float durationTicks, int tagId) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.radius = radius; this.ringCount = ringCount;
            this.or = or; this.og = og; this.ob = ob;
            this.ir = ir; this.ig = ig; this.ib = ib;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.tagId = tagId;
        }
    }

    private static final class LavaRing3D {
        final double x, y, z;
        final float startR, endR, bandWidth, bandHeight, yOff;
        final boolean vertical;
        final float yawDeg, pitchDeg;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float durationTicks;

        LavaRing3D(double x, double y, double z, float startR, float endR, float bandWidth, float bandHeight,
                   float yOff, boolean vertical, float yawDeg, float pitchDeg,
                   int or, int og, int ob, int ir, int ig, int ib, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.startR = startR; this.endR = endR; this.bandWidth = bandWidth; this.bandHeight = bandHeight;
            this.yOff = yOff; this.vertical = vertical; this.yawDeg = yawDeg; this.pitchDeg = pitchDeg;
            this.or = or; this.og = og; this.ob = ob;
            this.ir = ir; this.ig = ig; this.ib = ib;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class ClawSlashArc {
        final double x, y, z;
        final float yawDeg, pitchDeg, rollDeg;
        final float innerR, outerR, startDeg, endDeg;
        final int br, bg, bb, rimR, rimG, rimB;
        final long startTick;
        final float durationTicks;

        ClawSlashArc(double x, double y, double z, float yawDeg, float pitchDeg, float rollDeg,
                     float innerR, float outerR, float startDeg, float endDeg,
                     int br, int bg, int bb, int rimR, int rimG, int rimB, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.innerR = innerR; this.outerR = outerR; this.startDeg = startDeg; this.endDeg = endDeg;
            this.br = br; this.bg = bg; this.bb = bb;
            this.rimR = rimR; this.rimG = rimG; this.rimB = rimB;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Kiếm khí lửa 12 blocks bay thẳng phía trước ở Pha 2 Cuồng Nộ Tam Thủ! */
    private static final class FlameSwordWave {
        final double ox, oy, oz;
        final float dx, dz, speed, radius, rollDeg;
        final long startTick;
        final float durationTicks;

        FlameSwordWave(double ox, double oy, double oz, float dx, float dz,
                       float speed, float radius, float rollDeg, long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.dx = dx; this.dz = dz;
            this.speed = speed; this.radius = radius; this.rollDeg = rollDeg;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Luồng lửa 3 lớp 24 cạnh UV-Scrolling (Tri-Breath 32b & Trinity Hell-Beam 38b + vòng nhẫn trượt!). */
    private static final class NestedFlameBeam {
        final double x, y, z;
        final float dx, dy, dz;
        final float length, baseR, tipR;
        final int ringCount;
        final long startTick;
        final float durationTicks;
        final int tagId;

        NestedFlameBeam(double x, double y, double z, float dx, float dy, float dz,
                        float length, float baseR, float tipR, int ringCount,
                        long startTick, float durationTicks, int tagId) {
            this.x = x; this.y = y; this.z = z;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.length = length; this.baseR = baseR; this.tipR = tipR;
            this.ringCount = ringCount;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.tagId = tagId;
        }
    }

    /** Tia thiên thạch dung nham lao cắm từ vòng phép trên trời (đầu nón 20 cạnh + đuôi chữ X cuộn UV!). */
    private static final class MeteorFlareStreak {
        final double sx, sy, sz;
        final float dx, dy, dz;
        final float totalLength, headRadius, tailLength;
        final long startTick;
        final float durationTicks;

        MeteorFlareStreak(double sx, double sy, double sz, float dx, float dy, float dz,
                          float totalLength, float headRadius, float tailLength,
                          long startTick, float durationTicks) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.totalLength = totalLength; this.headRadius = headRadius; this.tailLength = tailLength;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Cột đá dung nham / gai nham thạch 6 cạnh nhọn phát sáng đỏ cam (Tartarus Magma Prison & Chthonic Shockwave). */
    private static final class MagmaHexSpike {
        final double x, y, z;
        final float height, baseR, yawOffset;
        final long startTick;
        final float durationTicks;

        MagmaHexSpike(double x, double y, double z, float height, float baseR, float yawOffset,
                      long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.height = height; this.baseR = baseR; this.yawOffset = yawOffset;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Phễu bão lửa xoáy tròn 24 cạnh bán kính 13b (Infernal Maelstrom Spin). */
    private static final class FlameVortexFunnel {
        final double x, y, z;
        final float botR, topR, height;
        final long startTick;
        final float durationTicks;

        FlameVortexFunnel(double x, double y, double z, float botR, float topR, float height,
                          long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.botR = botR; this.topR = topR; this.height = height;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Xiềng xích năng lượng đỏ cam cuộn UV mắt xích (Chains of Hades). */
    private static final class EnergyChainBeam {
        final double sx, sy, sz;
        final double ex, ey, ez;
        final float width;
        final long startTick;
        final float durationTicks;
        final int tagId;

        EnergyChainBeam(double sx, double sy, double sz, double ex, double ey, double ez,
                        float width, long startTick, float durationTicks, int tagId) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.ex = ex; this.ey = ey; this.ez = ez;
            this.width = width;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.tagId = tagId;
        }
    }

    private static final List<FlatMagicCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<VerticalCircle> VERT_CIRCLES = new ArrayList<>();
    private static final List<LavaRing3D> RINGS_3D = new ArrayList<>();
    private static final List<ClawSlashArc> SLASHES = new ArrayList<>();
    private static final List<FlameSwordWave> SWORD_WAVES = new ArrayList<>();
    private static final List<NestedFlameBeam> BEAMS = new ArrayList<>();
    private static final List<MeteorFlareStreak> METEORS = new ArrayList<>();
    private static final List<MagmaHexSpike> SPIKES = new ArrayList<>();
    private static final List<FlameVortexFunnel> VORTICES = new ArrayList<>();
    private static final List<EnergyChainBeam> CHAINS = new ArrayList<>();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final int[] FORM_RGB_ALPHA   = { 255, 34, 48 };
    private static final int[] FORM_RGB_FIRE    = { 255, 168, 22 };
    private static final int[] FORM_RGB_SHADOW  = { 184, 52, 255 };
    private static final int[] FORM_RGB_DEFAULT = { LAVA_R, LAVA_G, LAVA_B };

    public static void clear() {
        FLAT_CIRCLES.clear();
        VERT_CIRCLES.clear();
        RINGS_3D.clear();
        SLASHES.clear();
        SWORD_WAVES.clear();
        BEAMS.clear();
        METEORS.clear();
        SPIKES.clear();
        VORTICES.clear();
        CHAINS.clear();
    }

    private static void removeTaggedFlat(int tagId) {
        if (tagId != 0) FLAT_CIRCLES.removeIf(c -> c.tagId == tagId);
    }

    private static void removeTaggedVert(int tagId) {
        if (tagId != 0) VERT_CIRCLES.removeIf(c -> c.tagId == tagId);
    }

    private static void removeTaggedBeam(int tagId) {
        if (tagId != 0) BEAMS.removeIf(b -> b.tagId == tagId);
    }

    private static void removeTaggedChain(int tagId) {
        if (tagId != 0) CHAINS.removeIf(c -> c.tagId == tagId);
    }

    // =========================================================================
    // TIẾP NHẬN GÓI TIN TỪ SERVER
    // =========================================================================
    public static void handlePayload(ClientLevel level, CerberusVfxPayload p, long clientTick) {
        Vec3 dir = new Vec3(p.dirX(), p.dirY(), p.dirZ());
        double len = dir.length();
        Vec3 norm = len > 1e-4 ? dir.scale(1.0 / len) : new Vec3(0, 0, 1);
        float yawDeg = (float) Math.toDegrees(Math.atan2(norm.x, norm.z));
        float pitchDeg = (float) Math.toDegrees(Math.asin(Mth.clamp(norm.y, -0.999, 0.999)));
        float r = Math.max(0.5f, p.radius());

        switch (p.kind()) {
            case CerberusVfxPayload.KIND_BITE_FANG_FLASH -> {
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), r * 0.15f, r * 0.85f, 0.48f, 0.25f, 0.0f,
                        true, yawDeg, pitchDeg, FIRE_R, FIRE_G, FIRE_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 8f));
                SLASHES.add(new ClawSlashArc(p.x(), p.y() + 0.35, p.z(), yawDeg, 0f, 12f,
                        r * 0.42f, r * 0.92f, -48f, 48f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 8f));
                SLASHES.add(new ClawSlashArc(p.x(), p.y() - 0.35, p.z(), yawDeg, 0f, -12f,
                        r * 0.42f, r * 0.92f, -48f, 48f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 8f));
            }
            case CerberusVfxPayload.KIND_CLAW_TRIPLE -> {
                // 3 vệt cào mảnh sắc nét màu cam rực song song cắt chéo xuống!
                for (int i = -1; i <= 1; i++) {
                    double yOff = i * 0.62;
                    float radScale = 1.0f - Math.abs(i) * 0.08f;
                    SLASHES.add(new ClawSlashArc(p.x(), p.y() + yOff, p.z(), yawDeg, 8f, -34f,
                            r * 0.68f * radScale, r * 0.98f * radScale, -62f, 62f,
                            (i == 0 ? FIRE_R : LAVA_R), (i == 0 ? FIRE_G : LAVA_G), (i == 0 ? FIRE_B : LAVA_B),
                            GOLD_R, GOLD_G, GOLD_B, clientTick, 10f));
                }
            }
            case CerberusVfxPayload.KIND_CLAW_CROSS -> {
                // 2 vệt chém chữ X màu đỏ cam sắc nét!
                float roll = (p.aux() == 0) ? 28f : -32f;
                SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, roll,
                        r * 0.62f, r * 1.02f, -66f, 66f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 11f));
                if (p.aux() == 1) {
                    // Flash trung tâm dấu X hoàn chỉnh!
                    SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 32f,
                            r * 0.64f, r * 0.98f, -58f, 58f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 10f));
                }
            }
            case CerberusVfxPayload.KIND_LAVA_SHOCKWAVE -> {
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 1.2f, r, 1.35f, 0.85f, 0.14f,
                        false, 0f, 0f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 14f));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 0.8f, r * 0.72f, 0.85f, 0.50f, 0.24f,
                        false, 0f, 0f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 11f));
            }
            case CerberusVfxPayload.KIND_TAIL_WHIP_ARC -> {
                SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 0f,
                        r * 0.62f, r * 1.02f, -115f, 115f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 12f));
                SLASHES.add(new ClawSlashArc(p.x(), p.y() + 0.45, p.z(), yawDeg, 0f, 0f,
                        r * 0.76f, r * 1.05f, -100f, 100f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 10f));
            }
            case CerberusVfxPayload.KIND_UPPERCUT_ARC -> {
                // 3 vệt sừng hất ngược thẳng lên trời!
                for (int i = -1; i <= 1; i++) {
                    SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg + i * 16f, -15f, 88f,
                            r * 0.56f, r * 0.98f, -52f, 58f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 11f));
                }
            }
            case CerberusVfxPayload.KIND_OVERDRIVE_SLASH_WAVE -> {
                float hLen = (float) Math.hypot(norm.x, norm.z);
                float hx = hLen > 1e-4f ? (float) (norm.x / hLen) : 0f;
                float hz = hLen > 1e-4f ? (float) (norm.z / hLen) : 1f;
                float roll = switch (p.aux()) {
                    case 1 -> -26f;
                    case 2 -> 26f;
                    case 3 -> 82f;
                    default -> 0f;
                };
                // Bay đúng 12 blocks trong 8 ticks (1.50 b/tick khớp 100% hitbox server!)
                SWORD_WAVES.add(new FlameSwordWave(p.x(), p.y(), p.z(), hx, hz, 1.50f, 3.6f, roll, clientTick, 9f));
            }
            case CerberusVfxPayload.KIND_TRI_BREATH_CIRCLE -> {
                int tag = 10 + p.aux();
                removeTaggedVert(tag);
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, r, 1,
                        FIRE_R, FIRE_G, FIRE_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 8f, tag));
            }
            case CerberusVfxPayload.KIND_TRI_BREATH_BEAM -> {
                int tag = 20 + p.aux();
                removeTaggedBeam(tag);
                BEAMS.add(new NestedFlameBeam(p.x(), p.y(), p.z(), (float) norm.x, (float) norm.y, (float) norm.z,
                        r, 0.72f, 1.55f, 4, clientTick, 5f, tag));
            }
            case CerberusVfxPayload.KIND_TARTARUS_CIRCLE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.6f, r, 0.08f, 3.8f,
                        LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 10f, 34f, 0));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 2.0f, r, 1.2f, 0.55f, 0.16f,
                        false, 0f, 0f, FIRE_R, FIRE_G, FIRE_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 16f));
            }
            case CerberusVfxPayload.KIND_TARTARUS_PILLAR -> {
                SPIKES.add(new MagmaHexSpike(p.x(), p.y(), p.z(), r, 1.05f, p.aux() * 28.0f, clientTick, 24f));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 0.4f, 2.8f, 0.55f, 0.35f, 0.14f,
                        false, 0f, 0f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 10f));
            }
            case CerberusVfxPayload.KIND_METEOR_SKY_CIRCLE -> {
                int tag = 100 + p.aux();
                removeTaggedFlat(tag);
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.6f, r, 0.0f, 6.5f,
                        LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 4f, 18f, tag));
            }
            case CerberusVfxPayload.KIND_METEOR_STREAK -> {
                float totalLen = (float) Math.max(4.0, len);
                METEORS.add(new MeteorFlareStreak(p.x(), p.y(), p.z(), (float) norm.x, (float) norm.y, (float) norm.z,
                        totalLen, r * 0.72f, 7.2f, clientTick, 5.2f));
            }
            case CerberusVfxPayload.KIND_METEOR_CLEAR_CIRCLE -> {
                // XÓA NGAY vòng phép trên trời tương ứng khi thiên thạch chạm mặt đất!
                removeTaggedFlat(100 + p.aux());
                if (p.radius() > 0.5f) {
                    RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 0.5f, r, 1.15f, 0.65f, 0.14f,
                            false, 0f, 0f, LAVA_R, LAVA_G, LAVA_B, CORE_R, CORE_G, CORE_B, clientTick, 10f));
                }
            }
            case CerberusVfxPayload.KIND_TRINITY_CIRCLE_3LAYER -> {
                removeTaggedVert(200);
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, r, 3,
                        LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 8f, 200));
            }
            case CerberusVfxPayload.KIND_TRINITY_BEAM -> {
                removeTaggedBeam(201);
                BEAMS.add(new NestedFlameBeam(p.x(), p.y(), p.z(), (float) norm.x, (float) norm.y, (float) norm.z,
                        r, 1.35f, 2.55f, 6, clientTick, 5f, 201));
            }
            case CerberusVfxPayload.KIND_MAELSTROM_VORTEX -> {
                VORTICES.add(new FlameVortexFunnel(p.x(), p.y(), p.z(), r * 0.42f, r, 7.6f, clientTick, 24f));
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.2f, r, 0.10f, 9.0f,
                        LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 6f, 24f, 0));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 2.5f, r * 1.05f, 1.45f, 0.90f, 0.25f,
                        false, 0f, 0f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 18f));
            }
            case CerberusVfxPayload.KIND_HADES_CHAIN -> {
                int tag = 300 + p.aux();
                removeTaggedChain(tag);
                double ex = p.x() + p.dirX();
                double ey = p.y() + p.dirY();
                double ez = p.z() + p.dirZ();
                CHAINS.add(new EnergyChainBeam(p.x(), p.y(), p.z(), ex, ey, ez, 0.48f, clientTick, 5f, tag));
                RINGS_3D.add(new LavaRing3D(ex, ey, ez, 0.9f, 1.55f, 0.36f, 0.42f, 0.0f,
                        false, 0f, 0f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 5f));
            }
            case CerberusVfxPayload.KIND_CHTHONIC_SPIKE -> {
                SPIKES.add(new MagmaHexSpike(p.x(), p.y(), p.z(), r, 0.95f, yawDeg + p.aux() * 22f, clientTick, 20f));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 0.4f, 3.2f, 0.65f, 0.42f, 0.12f,
                        false, 0f, 0f, FIRE_R, FIRE_G, FIRE_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 10f));
            }
            case CerberusVfxPayload.KIND_OVERDRIVE_BURST -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.8f, r, 0.12f, 6.5f,
                        LAVA_R, LAVA_G, LAVA_B, CORE_R, CORE_G, CORE_B, clientTick, 8f, 36f, 0));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 1.5f, r * 1.12f, 1.85f, 1.20f, 0.25f,
                        false, 0f, 0f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 20f));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 1.0f, r * 0.78f, 1.10f, 0.85f, 1.40f,
                        false, 0f, 0f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 16f));
            }
            case CerberusVfxPayload.KIND_PHALANX_SHIELD -> {
                removeTaggedVert(210);
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0f, r, 1,
                        LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 6f, 210));
            }
            case CerberusVfxPayload.KIND_PHALANX_REFLECT -> {
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 0.6f, r, 0.85f, 0.45f, 0.0f,
                        true, yawDeg, 0f, LAVA_R, LAVA_G, LAVA_B, CORE_R, CORE_G, CORE_B, clientTick, 9f));
                SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 45f,
                        0.4f, r * 0.65f, -55f, 55f, GOLD_R, GOLD_G, GOLD_B, CORE_R, CORE_G, CORE_B, clientTick, 8f));
                SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, -45f,
                        0.4f, r * 0.65f, -55f, 55f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 8f));
            }
            case CerberusVfxPayload.KIND_PARRY_CLANG -> {
                SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 42f,
                        0.25f, r, -55f, 55f, GOLD_R, GOLD_G, GOLD_B, CORE_R, CORE_G, CORE_B, clientTick, 8f));
                SLASHES.add(new ClawSlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, -42f,
                        0.25f, r, -55f, 55f, FIRE_R, FIRE_G, FIRE_B, CORE_R, CORE_G, CORE_B, clientTick, 8f));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 0.3f, r * 1.1f, 0.45f, 0.25f, 0.0f,
                        true, yawDeg, 0f, GOLD_R, GOLD_G, GOLD_B, CORE_R, CORE_G, CORE_B, clientTick, 8f));
            }
            case CerberusVfxPayload.KIND_DEATH_CLIMAX -> {
                int[] col = formRgb(p.aux());
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.5f, r, 0.10f, 5.0f,
                        col[0], col[1], col[2], GOLD_R, GOLD_G, GOLD_B, clientTick, 6f, 26f, 0));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 1.2f, r, 1.50f, 0.90f, 0.22f,
                        false, 0f, 0f, col[0], col[1], col[2], CORE_R, CORE_G, CORE_B, clientTick, 18f));
            }
            case CerberusVfxPayload.KIND_SPLIT_SPIRAL -> {
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), r, Math.max(1.2f, r * 0.35f), 0.95f, 0.75f, 0.0f,
                        false, 0f, 0f, LAVA_R, LAVA_G, LAVA_B, GOLD_R, GOLD_G, GOLD_B, clientTick, 10f));
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y() - 0.1, p.z(), r * 0.5f, r, 0.08f, 8.5f,
                        LAVA_R, LAVA_G, LAVA_B, CORE_R, CORE_G, CORE_B, clientTick, 4f, 10f, 400));
            }
            case CerberusVfxPayload.KIND_SPLIT_EXPLOSION -> {
                int[] col = formRgb(p.aux());
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.5f, r, 0.12f, 7.0f,
                        col[0], col[1], col[2], CORE_R, CORE_G, CORE_B, clientTick, 6f, 24f, 0));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 1.0f, r * 1.15f, 1.65f, 1.15f, 0.22f,
                        false, 0f, 0f, col[0], col[1], col[2], CORE_R, CORE_G, CORE_B, clientTick, 18f));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), 0.8f, r * 0.72f, 0.95f, 0.75f, 1.20f,
                        false, 0f, 0f, GOLD_R, GOLD_G, GOLD_B, CORE_R, CORE_G, CORE_B, clientTick, 14f));
            }
            case CerberusVfxPayload.KIND_SPLIT_FIREBALL -> {
                // Quả cầu lửa năng lượng bay hình tam giác Phase 2 (màu theo vai trò: Đỏ Alpha / Vàng Fire / Tím Shadow!)
                int[] col = formRgb(p.aux());
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), r * 0.25f, r * 1.15f, 0.75f, 0.95f, 0.0f,
                        false, 0f, 0f, col[0], col[1], col[2], CORE_R, CORE_G, CORE_B, clientTick, 6f));
                RINGS_3D.add(new LavaRing3D(p.x(), p.y(), p.z(), r * 0.25f, r * 1.05f, 0.65f, 0.85f, 0.0f,
                        true, (clientTick * 24f) % 360f, 35f, col[0], col[1], col[2], GOLD_R, GOLD_G, GOLD_B, clientTick, 6f));
            }
            case CerberusVfxPayload.KIND_SPLIT_LAND_CIRCLE -> {
                int[] col = formRgb(p.aux());
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.2f, r, 0.08f, 6.0f,
                        col[0], col[1], col[2], CORE_R, CORE_G, CORE_B, clientTick, 8f, 36f, 0));
            }
            default -> {}
        }
    }

    private static int[] formRgb(int formId) {
        return switch (formId) {
            case 1 -> FORM_RGB_ALPHA;   // ALPHA_HEAD: Đỏ thẫm cuồng nộ
            case 2 -> FORM_RGB_FIRE;    // FIRE_HEAD: Cam vàng hỏa ngục
            case 3 -> FORM_RGB_SHADOW;  // SHADOW_HEAD: Tím bóng tối
            default -> FORM_RGB_DEFAULT;
        };
    }

    // =========================================================================
    // RENDER TOÀN BỘ VFX TRONG WORLD (AFTER_TRANSLUCENT — 1 PASS / RENDERTYPE)
    // =========================================================================
    public static void renderAll(WorldRenderContext context, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && VERT_CIRCLES.isEmpty() && RINGS_3D.isEmpty() && SLASHES.isEmpty()
                && SWORD_WAVES.isEmpty() && BEAMS.isEmpty() && METEORS.isEmpty()
                && SPIKES.isEmpty() && VORTICES.isEmpty() && CHAINS.isEmpty()) {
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

        FLAT_CIRCLES.removeIf(e -> now - e.startTick >= e.durationTicks);
        VERT_CIRCLES.removeIf(e -> now - e.startTick >= e.durationTicks);
        RINGS_3D.removeIf(e -> now - e.startTick >= e.durationTicks);
        SLASHES.removeIf(e -> now - e.startTick >= e.durationTicks);
        SWORD_WAVES.removeIf(e -> now - e.startTick >= e.durationTicks);
        BEAMS.removeIf(e -> now - e.startTick >= e.durationTicks);
        METEORS.removeIf(e -> now - e.startTick >= e.durationTicks);
        SPIKES.removeIf(e -> now - e.startTick >= e.durationTicks);
        VORTICES.removeIf(e -> now - e.startTick >= e.durationTicks);
        CHAINS.removeIf(e -> now - e.startTick >= e.durationTicks);

        // PASS 1: Vòng phép Fairy Tail Outer
        if (!FLAT_CIRCLES.isEmpty() || !VERT_CIRCLES.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.MAGIC_OUTER);
            for (FlatMagicCircle c : FLAT_CIRCLES) {
                if (VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, Math.max(c.startR, c.endR) + 1.0, 120.0)) {
                    drawFlatCircleLayer(poseStack, vc, cam, c, now, true);
                }
            }
            for (VerticalCircle c : VERT_CIRCLES) {
                if (VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, c.radius + 4.0, 120.0)) {
                    drawVertCircleLayer(poseStack, vc, cam, c, now, true);
                }
            }
        }

        // PASS 2: Vòng phép Fairy Tail Inner (xoay ngược chiều)
        if (!FLAT_CIRCLES.isEmpty() || !VERT_CIRCLES.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.MAGIC_INNER);
            for (FlatMagicCircle c : FLAT_CIRCLES) {
                if (VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, Math.max(c.startR, c.endR) + 1.0, 120.0)) {
                    drawFlatCircleLayer(poseStack, vc, cam, c, now, false);
                }
            }
            for (VerticalCircle c : VERT_CIRCLES) {
                if (VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, c.radius + 4.0, 120.0)) {
                    drawVertCircleLayer(poseStack, vc, cam, c, now, false);
                }
            }
        }

        // PASS 3: Luồng lửa UV-Scrolling (Tri-Breath, Trinity Beam lớp giữa/ngoài & đuôi thiên thạch X-ribbon)
        if (!BEAMS.isEmpty() || !METEORS.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.FLAME_STREAM);
            for (NestedFlameBeam b : BEAMS) {
                double mx = b.x + b.dx * (b.length * 0.5);
                double my = b.y + b.dy * (b.length * 0.5);
                double mz = b.z + b.dz * (b.length * 0.5);
                if (VfxRenderHelper.isSphereVisible(frustum, camera, cam, mx, my, mz, b.length * 0.55 + b.tipR + 2.0, 140.0)) {
                    drawBeamFlameShells(poseStack, vc, cam, b, now);
                }
            }
            for (MeteorFlareStreak m : METEORS) {
                double mx = m.sx + m.dx * (m.totalLength * 0.5);
                double my = m.sy + m.dy * (m.totalLength * 0.5);
                double mz = m.sz + m.dz * (m.totalLength * 0.5);
                if (VfxRenderHelper.isSphereInRange(camera, cam, mx, my, mz, m.totalLength * 0.6 + 2.0, 130.0)) {
                    drawMeteorTrail(poseStack, vc, cam, m, now);
                }
            }
        }

        // PASS 4: Phễu bão lửa xoáy tròn 24 cạnh cuộn UV chéo (Infernal Maelstrom Spin)
        if (!VORTICES.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.VORTEX_SWIRL);
            for (FlameVortexFunnel v : VORTICES) {
                if (VfxRenderHelper.isSphereVisible(frustum, camera, cam, v.x, v.y + v.height * 0.5, v.z, Math.max(v.topR, v.height * 0.6) + 2.0, 128.0)) {
                    drawVortexFunnel(poseStack, vc, cam, v, now);
                }
            }
        }

        // PASS 5: Vệt cào / chữ X / quét đuôi / hất tung / kiếm khí lửa 12b Pha 2
        if (!SLASHES.isEmpty() || !SWORD_WAVES.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.CLAW_SLASH);
            for (ClawSlashArc s : SLASHES) {
                if (VfxRenderHelper.isSphereInRange(camera, cam, s.x, s.y, s.z, s.outerR + 1.5, 100.0)) {
                    drawSlashArc(poseStack, vc, cam, s, now);
                }
            }
            for (FlameSwordWave w : SWORD_WAVES) {
                drawFlameSwordWave(poseStack, vc, camera, cam, w, now);
            }
        }

        // PASS 6: Xiềng xích năng lượng đỏ cam cuộn UV (Chains of Hades)
        if (!CHAINS.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.CHAIN_LINK);
            for (EnergyChainBeam ch : CHAINS) {
                double mx = (ch.sx + ch.ex) * 0.5;
                double my = (ch.sy + ch.ey) * 0.5;
                double mz = (ch.sz + ch.ez) * 0.5;
                double halfLen = 0.5 * Math.sqrt((ch.ex - ch.sx) * (ch.ex - ch.sx) + (ch.ey - ch.sy) * (ch.ey - ch.sy) + (ch.ez - ch.sz) * (ch.ez - ch.sz));
                if (VfxRenderHelper.isSphereInRange(camera, cam, mx, my, mz, halfLen + 1.5, 112.0)) {
                    drawEnergyChain(poseStack, vc, cam, ch, now);
                }
            }
        }

        // PASS 7: Vòng nhẫn sóng 3D 24 cạnh & vòng nhẫn trượt trên tia lửa
        if (!RINGS_3D.isEmpty() || !BEAMS.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.RING_SOFT);
            for (LavaRing3D r3 : RINGS_3D) {
                if (VfxRenderHelper.isSphereInRange(camera, cam, r3.x, r3.y, r3.z, Math.max(r3.startR, r3.endR) + 1.5, 116.0)) {
                    drawLavaRing3D(poseStack, vc, cam, r3, now);
                }
            }
            for (NestedFlameBeam b : BEAMS) {
                double mx = b.x + b.dx * (b.length * 0.5);
                double my = b.y + b.dy * (b.length * 0.5);
                double mz = b.z + b.dz * (b.length * 0.5);
                if (VfxRenderHelper.isSphereVisible(frustum, camera, cam, mx, my, mz, b.length * 0.55 + b.tipR + 2.0, 140.0)) {
                    drawBeamSlidingRings(poseStack, vc, cam, b, now);
                }
            }
        }

        // PASS 8: Hình học 3D mượt (Lõi beam 24 cạnh, đầu nón thiên thạch 20 cạnh, cột gai nham thạch 6 cạnh)
        if (!BEAMS.isEmpty() || !METEORS.isEmpty() || !SPIKES.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(CerbRenderTypes.BEAM_SMOOTH);
            for (NestedFlameBeam b : BEAMS) {
                double mx = b.x + b.dx * (b.length * 0.5);
                double my = b.y + b.dy * (b.length * 0.5);
                double mz = b.z + b.dz * (b.length * 0.5);
                if (VfxRenderHelper.isSphereVisible(frustum, camera, cam, mx, my, mz, b.length * 0.55 + b.tipR + 2.0, 140.0)) {
                    drawBeamCore(poseStack, vc, cam, b, now);
                }
            }
            for (MeteorFlareStreak m : METEORS) {
                double mx = m.sx + m.dx * (m.totalLength * 0.5);
                double my = m.sy + m.dy * (m.totalLength * 0.5);
                double mz = m.sz + m.dz * (m.totalLength * 0.5);
                if (VfxRenderHelper.isSphereInRange(camera, cam, mx, my, mz, m.totalLength * 0.6 + 2.0, 130.0)) {
                    drawMeteorWarhead(poseStack, vc, cam, m, now);
                }
            }
            for (MagmaHexSpike sp : SPIKES) {
                if (VfxRenderHelper.isSphereInRange(camera, cam, sp.x, sp.y + sp.height * 0.5, sp.z, sp.height * 0.6 + sp.baseR + 1.0, 108.0)) {
                    drawMagmaHexSpike(poseStack, vc, cam, sp, now);
                }
            }
        }
    }

    // =========================================================================
    // CÁC HÀM VẼ HÌNH HỌC CỘNG SÁNG (PREMULTIPLIED RGB FADE!)
    // =========================================================================
    private static void drawFlatCircleLayer(PoseStack ps, VertexConsumer vc, Vec3 cam,
                                            FlatMagicCircle c, double now, boolean outer) {
        float age = (float) Math.max(0.0, now - c.startTick);
        float prog = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
        float exp = Mth.clamp(age / Math.max(1f, c.expandTicks), 0f, 1f);
        float ease = SmoothAnimMath.easeOutCubic(exp);
        float r = Mth.lerp(ease, c.startR, c.endR) * (outer ? 1.0f : 0.78f);
        float fade = SmoothAnimMath.envelope(prog, 0.12f, 0.28f) * (outer ? 0.96f : 0.92f);

        int red = outer ? c.or : c.ir;
        int grn = outer ? c.og : c.ig;
        int blu = outer ? c.ob : c.ib;
        float spinRad = (float) (now * c.spinSpeed * (outer ? 1.0 : -1.55)) * Mth.DEG_TO_RAD;

        ps.pushPose();
        ps.translate(c.x - cam.x, c.y + c.yOff + (outer ? 0.0 : 0.03) - cam.y, c.z - cam.z);
        ps.mulPose(SCRATCH_Q.rotationY(spinRad));
        Matrix4f m = ps.last().pose();
        putQuad(vc, m, -r, 0f, -r, -r, 0f, r, r, 0f, r, r, 0f, -r, 0f, 0f, 1f, 1f, red, grn, blu, fade);
        ps.popPose();
    }

    private static void drawVertCircleLayer(PoseStack ps, VertexConsumer vc, Vec3 cam,
                                            VerticalCircle c, double now, boolean outer) {
        float age = (float) Math.max(0.0, now - c.startTick);
        float prog = Mth.clamp(age / Math.max(1f, c.durationTicks), 0f, 1f);
        float fade = SmoothAnimMath.envelope(prog, 0.15f, 0.35f);

        int red = outer ? c.or : c.ir;
        int grn = outer ? c.og : c.ig;
        int blu = outer ? c.ob : c.ib;

        for (int k = 0; k < c.ringCount; k++) {
            float scale = (1.0f - k * 0.24f) * (outer ? 1.0f : 0.76f);
            float rad = c.radius * scale;
            float zOff = k * 1.15f + (outer ? 0.0f : 0.04f);
            float spinRad = (float) (now * (outer ? 7.0 : -10.5) * (k % 2 == 0 ? 1.0 : -1.2)) * Mth.DEG_TO_RAD;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(c.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(-c.pitchDeg * Mth.DEG_TO_RAD));
            ps.translate(0f, 0f, zOff);
            ps.mulPose(SCRATCH_Q.rotationZ(spinRad));
            Matrix4f m = ps.last().pose();
            putQuad(vc, m, -rad, -rad, 0f, -rad, rad, 0f, rad, rad, 0f, rad, -rad, 0f,
                    0f, 0f, 1f, 1f, red, grn, blu, fade * (0.95f - k * 0.10f));
            ps.popPose();
        }
    }

    private static void drawLavaRing3D(PoseStack ps, VertexConsumer vc, Vec3 cam, LavaRing3D r3, double now) {
        float age = (float) Math.max(0.0, now - r3.startTick);
        float prog = Mth.clamp(age / Math.max(1f, r3.durationTicks), 0f, 1f);
        float ease = SmoothAnimMath.easeOutQuad(prog);
        float rad = Mth.lerp(ease, r3.startR, r3.endR);
        float fade = (prog < 0.14f) ? (prog / 0.14f) : (float) Math.pow(1f - prog, 1.35);
        fade = Mth.clamp(fade, 0f, 1f);

        ps.pushPose();
        ps.translate(r3.x - cam.x, r3.y + r3.yOff - cam.y, r3.z - cam.z);
        if (r3.vertical) {
            ps.mulPose(SCRATCH_Q.rotationY(r3.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX((-r3.pitchDeg + 90f) * Mth.DEG_TO_RAD));
        }
        Matrix4f m = ps.last().pose();

        float rIn = Math.max(0.08f, rad - r3.bandWidth);
        float halfH = r3.bandHeight * 0.5f * (1f - prog * 0.35f);
        for (int i = 0; i < SEG_24; i++) {
            double a0 = (Math.PI * 2.0 * i) / SEG_24;
            double a1 = (Math.PI * 2.0 * (i + 1)) / SEG_24;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float u0 = i / (float) SEG_24, u1 = (i + 1) / (float) SEG_24;
            // Đĩa phẳng mở rộng
            putQuad(vc, m,
                    c0 * rIn, 0f, s0 * rIn, c1 * rIn, 0f, s1 * rIn,
                    c1 * rad, 0f, s1 * rad, c0 * rad, 0f, s0 * rad,
                    u0, 0f, u1, 1f, r3.or, r3.og, r3.ob, fade * 0.90f);
            // Vành đứng 3D sáng rực ở mép ngoài
            putQuad(vc, m,
                    c0 * rad, -halfH, s0 * rad, c1 * rad, -halfH, s1 * rad,
                    c1 * rad, +halfH, s1 * rad, c0 * rad, +halfH, s0 * rad,
                    u0, 0f, u1, 1f, r3.ir, r3.ig, r3.ib, fade * 0.86f);
        }
        ps.popPose();
    }

    private static void drawSlashArc(PoseStack ps, VertexConsumer vc, Vec3 cam, ClawSlashArc s, double now) {
        float age = (float) Math.max(0.0, now - s.startTick);
        float prog = Mth.clamp(age / Math.max(1f, s.durationTicks), 0f, 1f);
        float sweepProg = Mth.clamp(prog / 0.38f, 0f, 1f);
        float fade = (prog < 0.16f) ? (prog / 0.16f) : (float) Math.pow(1f - prog, 1.45);
        fade = Mth.clamp(fade, 0f, 1f);

        ps.pushPose();
        ps.translate(s.x - cam.x, s.y - cam.y, s.z - cam.z);
        ps.mulPose(SCRATCH_Q.rotationY(s.yawDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationX(-s.pitchDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));
        Matrix4f m = ps.last().pose();

        float curEnd = Mth.lerp(sweepProg, s.startDeg + 18f, s.endDeg);
        float rIn = s.innerR * (1f + prog * 0.08f);
        float rOut = s.outerR * (1f + prog * 0.12f);

        for (int i = 0; i < SEG_24; i++) {
            float u0 = i / (float) SEG_24, u1 = (i + 1) / (float) SEG_24;
            float a0 = (float) Math.toRadians(Mth.lerp(u0, s.startDeg, curEnd));
            float a1 = (float) Math.toRadians(Mth.lerp(u1, s.startDeg, curEnd));
            float x0i = (float) Math.sin(a0) * rIn,  z0i = (float) Math.cos(a0) * rIn;
            float x0o = (float) Math.sin(a0) * rOut, z0o = (float) Math.cos(a0) * rOut;
            float x1i = (float) Math.sin(a1) * rIn,  z1i = (float) Math.cos(a1) * rIn;
            float x1o = (float) Math.sin(a1) * rOut, z1o = (float) Math.cos(a1) * rOut;

            putQuad(vc, m, x0i, 0f, z0i, x1i, 0f, z1i, x1o, 0f, z1o, x0o, 0f, z0o,
                    u0, 0f, u1, 1f, s.br, s.bg, s.bb, fade * 0.96f);
            // Viền lõi sáng trắng vàng sắc lẹm dọc lưỡi ngoài
            float rCoreIn = Mth.lerp(0.68f, rIn, rOut);
            float x0c = (float) Math.sin(a0) * rCoreIn, z0c = (float) Math.cos(a0) * rCoreIn;
            float x1c = (float) Math.sin(a1) * rCoreIn, z1c = (float) Math.cos(a1) * rCoreIn;
            putQuad(vc, m, x0c, 0.02f, z0c, x1c, 0.02f, z1c, x1o, 0.02f, z1o, x0o, 0.02f, z0o,
                    u0, 0.55f, u1, 1f, s.rimR, s.rimG, s.rimB, fade * 0.88f);
        }
        ps.popPose();
    }

    private static void drawFlameSwordWave(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, FlameSwordWave w, double now) {
        float age = (float) Math.max(0.0, now - w.startTick);
        float prog = Mth.clamp(age / Math.max(1f, w.durationTicks), 0f, 1f);
        float fade = (prog < 0.14f) ? (prog / 0.14f) : (float) Math.pow(1f - prog, 1.35);
        fade = Mth.clamp(fade, 0f, 1f);

        double dist = age * w.speed;
        double wx = w.ox + w.dx * dist;
        double wz = w.oz + w.dz * dist;
        if (!VfxRenderHelper.isSphereInRange(camera, cam, wx, w.oy, wz, w.radius * 1.4 + 1.0, 108.0)) return;
        float yawRad = (float) Math.atan2(w.dx, w.dz);

        ps.pushPose();
        ps.translate(wx - cam.x, w.oy - cam.y, wz - cam.z);
        ps.mulPose(SCRATCH_Q.rotationY(yawRad));
        ps.mulPose(SCRATCH_Q.rotationZ(w.rollDeg * Mth.DEG_TO_RAD));
        Matrix4f m = ps.last().pose();

        float rOut = w.radius * (1f + prog * 0.25f);
        float rIn = rOut * 0.56f;
        for (int i = 0; i < SEG_24; i++) {
            float u0 = i / (float) SEG_24, u1 = (i + 1) / (float) SEG_24;
            float a0 = (float) Math.toRadians(Mth.lerp(u0, -68f, 68f));
            float a1 = (float) Math.toRadians(Mth.lerp(u1, -68f, 68f));
            float x0i = (float) Math.sin(a0) * rIn,  z0i = (float) Math.cos(a0) * rIn - rOut * 0.55f;
            float x0o = (float) Math.sin(a0) * rOut, z0o = (float) Math.cos(a0) * rOut - rOut * 0.55f;
            float x1i = (float) Math.sin(a1) * rIn,  z1i = (float) Math.cos(a1) * rIn - rOut * 0.55f;
            float x1o = (float) Math.sin(a1) * rOut, z1o = (float) Math.cos(a1) * rOut - rOut * 0.55f;

            putQuad(vc, m, x0i, 0f, z0i, x1i, 0f, z1i, x1o, 0f, z1o, x0o, 0f, z0o,
                    u0, 0f, u1, 1f, LAVA_R, LAVA_G, LAVA_B, fade * 0.96f);
            putQuad(vc, m, x0i, 0.14f, z0i, x1i, 0.14f, z1i, x1o, 0.04f, z1o, x0o, 0.04f, z0o,
                    u0, 0.35f, u1, 1f, CORE_R, CORE_G, CORE_B, fade * 0.82f);
        }
        ps.popPose();
    }

    private static void drawBeamFlameShells(PoseStack ps, VertexConsumer vc, Vec3 cam, NestedFlameBeam b, double now) {
        float age = (float) Math.max(0.0, now - b.startTick);
        float prog = Mth.clamp(age / Math.max(1f, b.durationTicks), 0f, 1f);
        float fade = (prog > 0.60f) ? (1f - prog) / 0.40f : 1f;
        float scrollMid = (float) (-now * 0.24);
        float scrollOut = (float) (-now * 0.16);

        ps.pushPose();
        orientAlongDirection(ps, b.x - cam.x, b.y - cam.y, b.z - cam.z, b.dx, b.dy, b.dz);
        Matrix4f m = ps.last().pose();
        // Lớp giữa cam rực cuộn UV tốc độ cao
        drawFrustumTube(vc, m, b.baseR * 0.85f, b.tipR * 0.85f, b.length, SEG_24,
                scrollMid, scrollMid + b.length * 0.24f, FIRE_R, FIRE_G, FIRE_B, fade * 0.90f);
        // Lớp ngoài đỏ dung nham rộng hơn cuộn UV
        drawFrustumTube(vc, m, b.baseR * 1.22f, b.tipR * 1.25f, b.length, SEG_24,
                scrollOut, scrollOut + b.length * 0.18f, LAVA_R, LAVA_G, LAVA_B, fade * 0.65f);
        ps.popPose();
    }

    private static void drawBeamCore(PoseStack ps, VertexConsumer vc, Vec3 cam, NestedFlameBeam b, double now) {
        float age = (float) Math.max(0.0, now - b.startTick);
        float prog = Mth.clamp(age / Math.max(1f, b.durationTicks), 0f, 1f);
        float fade = (prog > 0.60f) ? (1f - prog) / 0.40f : 1f;

        ps.pushPose();
        orientAlongDirection(ps, b.x - cam.x, b.y - cam.y, b.z - cam.z, b.dx, b.dy, b.dz);
        Matrix4f m = ps.last().pose();
        drawFrustumTube(vc, m, b.baseR * 0.42f, b.tipR * 0.36f, b.length, SEG_24,
                0f, 1f, CORE_R, CORE_G, CORE_B, fade * 0.96f);
        ps.popPose();
    }

    private static void drawBeamSlidingRings(PoseStack ps, VertexConsumer vc, Vec3 cam, NestedFlameBeam b, double now) {
        if (b.ringCount <= 0) return;
        float age = (float) Math.max(0.0, now - b.startTick);
        float prog = Mth.clamp(age / Math.max(1f, b.durationTicks), 0f, 1f);
        float fade = (prog > 0.60f) ? (1f - prog) / 0.40f : 1f;

        ps.pushPose();
        orientAlongDirection(ps, b.x - cam.x, b.y - cam.y, b.z - cam.z, b.dx, b.dy, b.dz);
        Matrix4f m = ps.last().pose();

        for (int k = 0; k < b.ringCount; k++) {
            float phase = (float) ((now * 0.11 + k / (double) b.ringCount) % 1.0);
            float y = phase * b.length;
            float ringR = Mth.lerp(phase, b.baseR, b.tipR) * 1.48f;
            float rIn = ringR * 0.64f;
            float ringFade = fade * (float) Math.sin(phase * Math.PI) * 0.90f;
            for (int i = 0; i < SEG_24; i++) {
                double a0 = (Math.PI * 2.0 * i) / SEG_24;
                double a1 = (Math.PI * 2.0 * (i + 1)) / SEG_24;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float u0 = i / (float) SEG_24, u1 = (i + 1) / (float) SEG_24;
                putQuad(vc, m,
                        c0 * rIn, y, s0 * rIn, c1 * rIn, y, s1 * rIn,
                        c1 * ringR, y, s1 * ringR, c0 * ringR, y, s0 * ringR,
                        u0, 0f, u1, 1f, GOLD_R, GOLD_G, GOLD_B, ringFade);
            }
        }
        ps.popPose();
    }

    private static void drawMeteorTrail(PoseStack ps, VertexConsumer vc, Vec3 cam, MeteorFlareStreak m, double now) {
        float age = (float) Math.max(0.0, now - m.startTick);
        float prog = Mth.clamp(age / Math.max(1f, m.durationTicks), 0f, 1f);
        float headDist = prog * m.totalLength;
        float tailStart = Math.max(0f, headDist - m.tailLength);
        float len = headDist - tailStart;
        if (len < 0.25f) return;

        float fade = (prog > 0.85f) ? (1f - prog) / 0.15f : 1f;
        float scroll = (float) (-now * 0.34);

        ps.pushPose();
        orientAlongDirection(ps,
                m.sx + m.dx * tailStart - cam.x,
                m.sy + m.dy * tailStart - cam.y,
                m.sz + m.dz * tailStart - cam.z,
                m.dx, m.dy, m.dz);
        Matrix4f mat = ps.last().pose();

        float wTip = m.headRadius * 1.15f;
        float wEnd = 0.08f;
        // Dải lụa chữ X cuộn UV thuôn nhọn sắc nét
        putQuad(vc, mat, -wEnd, 0f, 0f, +wEnd, 0f, 0f, +wTip, len, 0f, -wTip, len, 0f,
                0f, scroll, 1f, scroll + 1.8f, FIRE_R, FIRE_G, FIRE_B, fade * 0.94f);
        putQuad(vc, mat, 0f, 0f, -wEnd, 0f, 0f, +wEnd, 0f, len, +wTip, 0f, len, -wTip,
                0f, scroll, 1f, scroll + 1.8f, LAVA_R, LAVA_G, LAVA_B, fade * 0.90f);
        ps.popPose();
    }

    private static void drawMeteorWarhead(PoseStack ps, VertexConsumer vc, Vec3 cam, MeteorFlareStreak m, double now) {
        float age = (float) Math.max(0.0, now - m.startTick);
        float prog = Mth.clamp(age / Math.max(1f, m.durationTicks), 0f, 1f);
        float headDist = prog * m.totalLength;
        float fade = (prog > 0.86f) ? (1f - prog) / 0.14f : 1f;

        ps.pushPose();
        orientAlongDirection(ps,
                m.sx + m.dx * (headDist - 1.6f) - cam.x,
                m.sy + m.dy * (headDist - 1.6f) - cam.y,
                m.sz + m.dz * (headDist - 1.6f) - cam.z,
                m.dx, m.dy, m.dz);
        Matrix4f mat = ps.last().pose();
        drawFrustumTube(vc, mat, m.headRadius * 0.90f, 0.05f, 2.2f, SEG_20, 0f, 1f, GOLD_R, GOLD_G, GOLD_B, fade * 0.96f);
        drawFrustumTube(vc, mat, m.headRadius * 0.48f, 0.02f, 2.0f, SEG_20, 0f, 1f, CORE_R, CORE_G, CORE_B, fade * 0.98f);
        ps.popPose();
    }

    private static void drawMagmaHexSpike(PoseStack ps, VertexConsumer vc, Vec3 cam, MagmaHexSpike sp, double now) {
        float age = (float) Math.max(0.0, now - sp.startTick);
        float prog = Mth.clamp(age / Math.max(1f, sp.durationTicks), 0f, 1f);
        float rise = Mth.clamp(age / 3.5f, 0f, 1f);
        float riseEase = 1f - (1f - rise) * (1f - rise);
        float fade = (prog > 0.65f) ? (1f - prog) / 0.35f : 1f;
        float curH = sp.height * riseEase;
        if (curH < 0.2f) return;

        ps.pushPose();
        ps.translate(sp.x - cam.x, sp.y - cam.y, sp.z - cam.z);
        ps.mulPose(SCRATCH_Q.rotationY(sp.yawOffset * Mth.DEG_TO_RAD));
        Matrix4f m = ps.last().pose();

        // Lớp ngoài 6 cạnh đỏ dung nham sắc nhọn
        drawFrustumTube(vc, m, sp.baseR, 0.04f, curH, 6, 0f, 1f, LAVA_R, LAVA_G, LAVA_B, fade * 0.92f);
        // Lõi trong 6 cạnh vàng cam rực cháy
        drawFrustumTube(vc, m, sp.baseR * 0.56f, 0.02f, curH * 0.92f, 6, 0f, 1f, GOLD_R, GOLD_G, GOLD_B, fade * 0.96f);
        ps.popPose();
    }

    private static void drawVortexFunnel(PoseStack ps, VertexConsumer vc, Vec3 cam, FlameVortexFunnel v, double now) {
        float age = (float) Math.max(0.0, now - v.startTick);
        float prog = Mth.clamp(age / Math.max(1f, v.durationTicks), 0f, 1f);
        float fade = (prog < 0.14f) ? (prog / 0.14f) : (prog > 0.72f ? (1f - prog) / 0.28f : 1f);
        fade = Mth.clamp(fade, 0f, 1f);
        float uScroll = (float) (now * 0.12);
        float vScroll = (float) (-now * 0.15);

        ps.pushPose();
        ps.translate(v.x - cam.x, v.y - cam.y, v.z - cam.z);
        Matrix4f m = ps.last().pose();

        // Phễu ngoài 24 cạnh đỏ cam cuộn UV chéo
        drawVortexShell(vc, m, v.botR, v.topR, v.height, uScroll, vScroll, LAVA_R, LAVA_G, LAVA_B, fade * 0.84f);
        // Phễu lõi 24 cạnh vàng cam quay nhanh hơn
        drawVortexShell(vc, m, v.botR * 0.65f, v.topR * 0.70f, v.height * 0.92f, uScroll * 1.45f, vScroll * 1.3f,
                GOLD_R, GOLD_G, GOLD_B, fade * 0.78f);
        ps.popPose();
    }

    private static void drawVortexShell(VertexConsumer vc, Matrix4f m, float botR, float topR, float h,
                                        float uOff, float vOff, int r, int g, int b, float fade) {
        int rings = 5;
        for (int s = 0; s < rings; s++) {
            float t0 = s / (float) rings, t1 = (s + 1) / (float) rings;
            float y0 = t0 * h, y1 = t1 * h;
            float r0 = Mth.lerp(t0 * t0 * 0.65f + t0 * 0.35f, botR, topR);
            float r1 = Mth.lerp(t1 * t1 * 0.65f + t1 * 0.35f, botR, topR);
            for (int i = 0; i < SEG_24; i++) {
                double a0 = (Math.PI * 2.0 * i) / SEG_24;
                double a1 = (Math.PI * 2.0 * (i + 1)) / SEG_24;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float u0 = uOff + i / (float) SEG_24, u1 = uOff + (i + 1) / (float) SEG_24;
                putQuad(vc, m,
                        c0 * r0, y0, s0 * r0, c1 * r0, y0, s1 * r0,
                        c1 * r1, y1, s1 * r1, c0 * r1, y1, s0 * r1,
                        u0, vOff + t0, u1, vOff + t1, r, g, b, fade);
            }
        }
    }

    private static void drawEnergyChain(PoseStack ps, VertexConsumer vc, Vec3 cam, EnergyChainBeam ch, double now) {
        double dx = ch.ex - ch.sx, dy = ch.ey - ch.sy, dz = ch.ez - ch.sz;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.25f) return;
        float nx = (float) (dx / len), ny = (float) (dy / len), nz = (float) (dz / len);
        float age = (float) Math.max(0.0, now - ch.startTick);
        float prog = Mth.clamp(age / Math.max(1f, ch.durationTicks), 0f, 1f);
        float fade = (prog > 0.70f) ? (1f - prog) / 0.30f : 1f;
        float uScroll = (float) (-now * 0.28);
        float repeats = Math.max(1.5f, len * 0.85f);
        float hw = ch.width;

        ps.pushPose();
        orientAlongDirection(ps, ch.sx - cam.x, ch.sy - cam.y, ch.sz - cam.z, nx, ny, nz);
        Matrix4f m = ps.last().pose();
        // 2 dải xích chữ thập (+) vuông góc nhau để nhìn sắc nét từ mọi góc độ!
        putQuad(vc, m, -hw, 0f, 0f, +hw, 0f, 0f, +hw, len, 0f, -hw, len, 0f,
                uScroll, 0f, uScroll + repeats, 1f, FIRE_R, FIRE_G, FIRE_B, fade * 0.96f);
        putQuad(vc, m, 0f, 0f, -hw, 0f, 0f, +hw, 0f, len, +hw, 0f, len, -hw,
                uScroll + 0.5f, 0f, uScroll + 0.5f + repeats, 1f, GOLD_R, GOLD_G, GOLD_B, fade * 0.92f);
        ps.popPose();
    }

    private static void drawFrustumTube(VertexConsumer vc, Matrix4f m, float botR, float topR, float length, int segs,
                                        float v0, float v1, int r, int g, int b, float fade) {
        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float u0 = i / (float) segs, u1 = (i + 1) / (float) segs;
            putQuad(vc, m,
                    c0 * botR, 0f, s0 * botR, c1 * botR, 0f, s1 * botR,
                    c1 * topR, length, s1 * topR, c0 * topR, length, s0 * topR,
                    u0, v0, u1, v1, r, g, b, fade);
        }
    }

    private static void orientAlongDirection(PoseStack ps, double tx, double ty, double tz, float dx, float dy, float dz) {
        ps.translate(tx, ty, tz);
        SCRATCH_Q.rotationTo(0f, 1f, 0f, dx, dy, dz);
        ps.mulPose(SCRATCH_Q);
    }

    private static void putQuad(VertexConsumer vc, Matrix4f m,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float u0, float v0, float u1, float v1,
                                int r, int g, int b, float fade) {
        float f = Mth.clamp(fade, 0f, 1f);
        if (f <= 0.005f) return;
        // Premultiplied RGB cho GL_ONE / GL_ONE additive blending -> fade-out mượt 100%!
        int pr = Math.round(r * f);
        int pg = Math.round(g * f);
        int pb = Math.round(b * f);
        int pa = Math.round(255f * f);
        vc.addVertex(m, x0, y0, z0).setColor(pr, pg, pb, pa).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x1, y1, z1).setColor(pr, pg, pb, pa).setUv(u1, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x2, y2, z2).setColor(pr, pg, pb, pa).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x3, y3, z3).setColor(pr, pg, pb, pa).setUv(u0, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }
}

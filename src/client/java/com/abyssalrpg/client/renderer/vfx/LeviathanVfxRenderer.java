package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.network.LeviathanVfxPayload;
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
 * Hệ thống VFX Additive 24-Segment Cao Cấp cho Boss Leviathan — Abyssal Deep-Sea Titan:
 *
 * 1. Chuẩn Render Cộng Sáng (ADDITIVE_TRANSPARENCY) đồng bộ bảng màu Model (#00D4FF xanh biển sâu & #FF9900 cam vàng thủy nhiệt):
 *    - Toàn bộ RenderType sử dụng `RENDERTYPE_EYES_SHADER` + `ADDITIVE_TRANSPARENCY` cùng bộ texture nền đen thuần túy
 *      (`leviathan_*.png`) + nhân sẵn độ mờ (premultiplied RGB fade) -> nền đen biến mất 100%, ánh sáng mượt sắc nét, 0 khói đen!
 *    - Toàn bộ hình trụ, hình nón, phễu xoáy, vòng nhẫn 3D và cung chém đều dùng độ mịn 20–24 segments!
 *
 * 2. Nâng cấp hình ảnh chi tiết từng chiêu thức:
 *    - Hydro-Thermal Roar: 3 lớp hình nón 24 cạnh lồng nhau (lõi vàng trắng #FFF6D6, lớp giữa xanh ngọc #00D4FF cuộn UV tốc độ cao,
 *      lớp ngoài cam vàng #FF9900) + 6 vòng nhẫn áp suất 3D 24 cạnh trượt dọc tia 38 blocks từ tâm 3 vòng phép Fairy Tail 2D trước mõm!
 *    - Abyssal Pressure Domain: Đại ma pháp trận 2D Fairy Tail xanh ngọc r=15b + cột gai pha lê 6 cạnh (Hexagonal Crystal Spikes)
 *      thuôn nhọn 2 lớp phát sáng xanh-cam!
 *    - Hydro-Magma Barrage: 7 vòng phép 2D trên trời bắn ra 7 mũi ngư lôi có đầu nón nhọn cam vàng 20 cạnh
 *      kéo theo dải đuôi lụa chữ X thuôn nhọn cuộn UV dòng nước sôi!
 *    - Tsunami Surge & Sonic Pulse: 3 lưỡi sóng năng lượng cong hình trăng khuyết 24 cạnh màu xanh ngọc viền cam lướt sát mặt đất
 *      & 3 vòng nhẫn sóng âm 3D mỏng 24 cạnh mở rộng kèm hiệu ứng alpha fade-out mượt!
 *    - Maelstrom Vortex & Leviathan's Cataclysm: Phễu xoáy 24 cạnh cuộn UV chéo (diagonal scroll) + cột trụ ánh sáng thủy nhiệt
 *      3 lớp 24 cạnh giáng từ đại ma pháp trận 2D khổng lồ trên trời kèm 6 đường chém ánh sáng 24 cạnh!
 *
 * - An toàn tuyệt đối BufferBuilder Minecraft 1.21.1: mỗi RenderType vẽ trọn gói tuần tự đúng 1 pass!
 */
public final class LeviathanVfxRenderer {
    // --- Bộ texture trắng trên nền đen thuần túy chuyên dụng cho ADDITIVE_TRANSPARENCY ---
    public static final ResourceLocation MAGIC_OUTER_TEX = AbyssalRpgMod.id("textures/vfx/leviathan_magic_outer.png");
    public static final ResourceLocation MAGIC_INNER_TEX = AbyssalRpgMod.id("textures/vfx/leviathan_magic_inner.png");
    public static final ResourceLocation HYDRO_STREAM_TEX = AbyssalRpgMod.id("textures/vfx/leviathan_hydro_stream.png");
    public static final ResourceLocation VORTEX_SWIRL_TEX = AbyssalRpgMod.id("textures/vfx/leviathan_vortex_swirl.png");
    public static final ResourceLocation SLASH_CRESCENT_TEX = AbyssalRpgMod.id("textures/vfx/leviathan_slash_crescent.png");
    public static final ResourceLocation RING_SOFT_TEX = AbyssalRpgMod.id("textures/vfx/leviathan_ring_soft.png");

    // --- Bảng màu chuẩn đồng bộ 100% với model Leviathan ---
    private static final int CYAN_R = 0,   CYAN_G = 212, CYAN_B = 255; // #00D4FF — Xanh biển sâu / ngọc
    private static final int DEEP_R = 0,   DEEP_G = 148, DEEP_B = 255; // #0094FF — Xanh vực thẳm
    private static final int ORNG_R = 255, ORNG_G = 153, ORNG_B = 0;   // #FF9900 — Cam vàng thủy nhiệt
    private static final int CORE_R = 255, CORE_G = 246, CORE_B = 212; // #FFF6D4 — Lõi vàng trắng nóng chảy
    private static final int WARN_R = 255, WARN_G = 72,  WARN_B = 18;  // #FF4812 — Cam đỏ cảnh báo Độn Thổ

    private static final int SEG_24 = 24;
    private static final int SEG_20 = 20;
    private static final double MAX_RENDER_DIST = 144.0;
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    private static final class LevRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER = createAdditive("abyssalrpg_lev_add_magic_outer", MAGIC_OUTER_TEX, 1536, true);
        private static final RenderType MAGIC_INNER = createAdditive("abyssalrpg_lev_add_magic_inner", MAGIC_INNER_TEX, 1536, true);
        private static final RenderType RING_SOFT   = createAdditive("abyssalrpg_lev_add_ring_soft",   RING_SOFT_TEX,   1024, true);
        private static final RenderType SLASH_ARC   = createAdditive("abyssalrpg_lev_add_slash_arc",   SLASH_CRESCENT_TEX, 2048, true);
        private static final RenderType HYDRO_STREAM = createAdditive("abyssalrpg_lev_add_hydro_stream", HYDRO_STREAM_TEX, 2048, true);
        private static final RenderType VORTEX_SWIRL = createAdditive("abyssalrpg_lev_add_vortex_swirl", VORTEX_SWIRL_TEX, 2048, true);
        private static final RenderType BEAM_SMOOTH = createAdditive("abyssalrpg_lev_add_beam_smooth", VfxRenderHelper.BEAM_TEX, 2048, true);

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

        private LevRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                               boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    // =========================================================================
    // CÁC ĐỐI TƯỢNG HIỆU ỨNG THUẦN CLIENT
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
                        long startTick, float expandTicks, float durationTicks) {
            this(x, y, z, startR, endR, yOff, spinSpeed, or, og, ob, ir, ig, ib, startTick, expandTicks, durationTicks, 0);
        }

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
                       int or, int og, int ob, int ir, int ig, int ib, long startTick, float durationTicks) {
            this(x, y, z, yawDeg, pitchDeg, radius, ringCount, or, og, ob, ir, ig, ib, startTick, durationTicks, 0);
        }

        VerticalCircle(double x, double y, double z, float yawDeg, float pitchDeg, float radius, int ringCount,
                       int or, int og, int ob, int ir, int ig, int ib, long startTick, float durationTicks, int tagId) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.radius = radius; this.ringCount = ringCount;
            this.or = or; this.og = og; this.ob = ob;
            this.ir = ir; this.ig = ig; this.ib = ib;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.tagId = tagId;
        }
    }

    /** Vòng nhẫn sóng 3D mỏng 24 cạnh mở rộng (dùng cho Sonic Pulse, Body Slam, Riptide Push, Dive Ripple). */
    private static final class SonicRing3D {
        final double x, y, z;
        final float startR, endR, bandWidth, bandHeight, yOff;
        final boolean vertical;
        final float yawDeg, pitchDeg;
        final int or, og, ob, ir, ig, ib;
        final long startTick;
        final float durationTicks;

        SonicRing3D(double x, double y, double z, float startR, float endR, float bandWidth, float bandHeight,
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

    /** Vệt chém 24 cạnh phát sáng cộng sáng (5-Hit Melee Combo, 6 đường chém Cataclysm, Parry X-spark). */
    private static final class SlashArc {
        final double x, y, z;
        final float yawDeg, pitchDeg, rollDeg;
        final float innerR, outerR, startDeg, endDeg;
        final int br, bg, bb, rimR, rimG, rimB;
        final long startTick;
        final float durationTicks;

        SlashArc(double x, double y, double z, float yawDeg, float pitchDeg, float rollDeg,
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

    /** Lưỡi sóng năng lượng cong hình trăng khuyết 24 cạnh màu xanh ngọc viền cam lướt sát mặt đất (Tsunami Surge 32b). */
    private static final class CrescentWave {
        final double ox, oy, oz;
        final float dx, dz;
        final float speed, radius, height;
        final long startTick;
        final float durationTicks;

        CrescentWave(double ox, double oy, double oz, float dx, float dz,
                     float speed, float radius, float height, long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.dx = dx; this.dz = dz;
            this.speed = speed; this.radius = radius; this.height = height;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /**
     * Luồng Hydro-Thermal Roar 3 lớp hình nón 24 cạnh lồng nhau + 6 vòng nhẫn áp suất trượt dọc 38 blocks!
     * (Cũng dùng cho Cột Trụ Thịnh Nộ Biển Cả 24 cạnh từ đại trận trên trời giáng xuống!)
     */
    private static final class NestedConeBeam {
        final double x, y, z;
        final float dx, dy, dz;
        final float length, baseR, tipR;
        final int ringCount;
        final boolean isVerticalPillar;
        final long startTick;
        final float durationTicks;

        NestedConeBeam(double x, double y, double z, float dx, float dy, float dz,
                       float length, float baseR, float tipR, int ringCount, boolean isVerticalPillar,
                       long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.length = length; this.baseR = baseR; this.tipR = tipR;
            this.ringCount = ringCount; this.isVerticalPillar = isVerticalPillar;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Mũi ngư lôi thủy nhiệt (Hydro-Magma Barrage & Scale Aegis Reflect): đầu nón nhọn cam vàng 20 cạnh + đuôi lụa chữ X cuộn UV! */
    private static final class HydroTorpedo {
        final double sx, sy, sz;
        final float dx, dy, dz;
        final float totalLength, headRadius, tailLength;
        final long startTick;
        final float durationTicks;

        HydroTorpedo(double sx, double sy, double sz, float dx, float dy, float dz,
                     float totalLength, float headRadius, float tailLength,
                     long startTick, float durationTicks) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.totalLength = totalLength; this.headRadius = headRadius; this.tailLength = tailLength;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Cột gai pha lê 6 cạnh thuôn nhọn phát sáng xanh cam (Abyssal Pressure Domain). */
    private static final class HexCrystalSpike {
        final double x, y, z;
        final float height, baseR, yawOffset;
        final long startTick;
        final float durationTicks;

        HexCrystalSpike(double x, double y, double z, float height, float baseR, float yawOffset,
                        long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.height = height; this.baseR = baseR; this.yawOffset = yawOffset;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Phễu xoáy nước 24 cạnh cuộn UV chéo (Maelstrom Vortex). */
    private static final class VortexFunnel {
        final double x, y, z;
        final float baseR, topR, height;
        final long startTick;
        final float durationTicks;

        VortexFunnel(double x, double y, double z, float baseR, float topR, float height,
                     long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.baseR = baseR; this.topR = topR; this.height = height;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final List<FlatMagicCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<VerticalCircle> VERTICAL_CIRCLES = new ArrayList<>();
    private static final List<SonicRing3D> SONIC_RINGS = new ArrayList<>();
    private static final List<SlashArc> SLASH_ARCS = new ArrayList<>();
    private static final List<CrescentWave> CRESCENT_WAVES = new ArrayList<>();
    private static final List<NestedConeBeam> NESTED_BEAMS = new ArrayList<>();
    private static final List<HydroTorpedo> TORPEDOES = new ArrayList<>();
    private static final List<HexCrystalSpike> HEX_SPIKES = new ArrayList<>();
    private static final List<VortexFunnel> VORTEX_FUNNELS = new ArrayList<>();

    private LeviathanVfxRenderer() {}

    public static void clearAll() {
        FLAT_CIRCLES.clear();
        VERTICAL_CIRCLES.clear();
        SONIC_RINGS.clear();
        SLASH_ARCS.clear();
        CRESCENT_WAVES.clear();
        NESTED_BEAMS.clear();
        TORPEDOES.clear();
        HEX_SPIKES.clear();
        VORTEX_FUNNELS.clear();
    }

    public static void handlePayload(ClientLevel level, LeviathanVfxPayload p, long clientTick) {
        Vec3 dir = new Vec3(p.dirX(), p.dirY(), p.dirZ());
        double len = dir.length();
        Vec3 nDir = len > 1e-4 ? dir.scale(1.0 / len) : new Vec3(0.0, 0.0, 1.0);
        float yawDeg = (float) Math.toDegrees(Math.atan2(nDir.x, nDir.z));
        float horiz = (float) Math.hypot(nDir.x, nDir.z);
        float pitchDeg = (float) Math.toDegrees(Math.atan2(-nDir.y, Math.max(1e-4, horiz)));

        switch (p.kind()) {
            // --- I. Di chuyển & Lặn ---
            case LeviathanVfxPayload.KIND_DIVE_RIPPLE -> {
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 1.2f, p.radius(), 0.75f, 0.35f, 0.08f,
                        false, 0f, 0f, CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 16.0f));
            }
            case LeviathanVfxPayload.KIND_TORPEDO_STREAK -> {
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 90f,
                        p.radius() * 0.48f, p.radius(), -58f, 58f,
                        CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 6.0f));
            }

            // --- II. Combo Đánh Thường 5 Nhịp (24-segment Additive #00D4FF & #FF9900, 0 khói!) ---
            case LeviathanVfxPayload.KIND_LUNGE_BITE_RING -> {
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 0.5f, p.radius(), 0.55f, 0.28f, 0.0f,
                        true, yawDeg, 0f, CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 10.0f));
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 22f,
                        p.radius() * 0.45f, p.radius(), -70f, 70f,
                        CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 8.0f));
            }
            case LeviathanVfxPayload.KIND_HYDRO_FIN_SLASH -> {
                // Vệt chém mảnh cam vàng #FF9900 quét ngang 150° (±75°), 24 segments
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 12f,
                        p.radius() * 0.66f, p.radius(), -76f, 76f,
                        ORNG_R, ORNG_G, ORNG_B, CORE_R, CORE_G, CORE_B, clientTick, 9.0f));
            }
            case LeviathanVfxPayload.KIND_BARREL_ROLL_RIBBON -> {
                // Dải vệt chém xoắn ốc xanh ngọc - cam vàng dọc thân khi xoay 360°
                float rollSpin = (p.aux() * 54.0f) % 360.0f;
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 84f, rollSpin,
                        p.radius() * 0.58f, p.radius(), 0f, 270f,
                        CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 9.0f));
            }
            case LeviathanVfxPayload.KIND_TIDAL_TAIL_WHIP -> {
                // Vệt chém mảnh xanh biển sâu #00D4FF viền cam quét 200° (±100°) sát mặt đất
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 0f,
                        p.radius() * 0.68f, p.radius(), -102f, 102f,
                        CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 10.0f));
            }
            case LeviathanVfxPayload.KIND_BODY_SLAM_RING -> {
                // Vòng sóng xung kích 3D mỏng 24 cạnh trên mặt cỏ r=12b
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 1.6f, p.radius(), 1.15f, 0.55f, 0.12f,
                        false, 0f, 0f, CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 14.0f));
            }

            // --- III. 8 Kỹ Năng Đặc Biệt ---
            case LeviathanVfxPayload.KIND_ROAR_CIRCLES -> {
                // Cập nhật hướng 3 vòng phép 2D bám mượt trực tiếp theo trục aim Hydro-Thermal Roar (không chồng lặp!)
                VERTICAL_CIRCLES.removeIf(vc -> vc.tagId == 200);
                VERTICAL_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, p.radius(), 3,
                        ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 8.0f, 200));
            }
            case LeviathanVfxPayload.KIND_ROAR_BEAM -> {
                // 3 lớp hình nón 24 cạnh lồng nhau + 6 vòng nhẫn áp suất trượt dọc 38 blocks!
                NESTED_BEAMS.add(new NestedConeBeam(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        p.radius(), 0.95f, 2.55f, 6, false, clientTick, 4.5f));
            }
            case LeviathanVfxPayload.KIND_PRESSURE_DOMAIN_CIRCLE -> {
                // Đại ma pháp trận 2D phẳng kiểu Fairy Tail màu xanh ngọc #00D4FF viền cam #FF9900 (r=15b)!
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.2f, p.radius(), 0.08f, 4.2f,
                        CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 10.0f, 36.0f));
            }
            case LeviathanVfxPayload.KIND_PRESSURE_SPIKE -> {
                // Cột gai pha lê 6 cạnh thuôn nhọn phát sáng xanh cam trồi từ mặt đất!
                float yawOff = (p.aux() * 37.0f) % 60.0f;
                HEX_SPIKES.add(new HexCrystalSpike(p.x(), p.y(), p.z(), p.radius(), 0.85f, yawOff, clientTick, 24.0f));
            }
            case LeviathanVfxPayload.KIND_BARRAGE_SKY_CIRCLE -> {
                // 7 vòng phép 2D kiểu Fairy Tail trên trời (gắn tagId = 100 + i để xóa sạch ngay khi ngư lôi chạm đất!)
                int tag = 100 + p.aux();
                FLAT_CIRCLES.removeIf(fc -> fc.tagId == tag);
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.5f, p.radius(), 0.0f, 6.8f,
                        ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 4.0f, 40.0f, tag));
            }
            case LeviathanVfxPayload.KIND_BARRAGE_SPEAR -> {
                // Ngư lôi thủy nhiệt: đầu nón nhọn cam vàng 20 cạnh + đuôi lụa chữ X cuộn UV bay đúng 6 ticks chạm đất!
                float dist = (float) Math.max(4.0, len);
                TORPEDOES.add(new HydroTorpedo(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        dist, 0.72f, Math.min(9.5f, dist * 0.55f), clientTick, 7.0f));
            }
            case LeviathanVfxPayload.KIND_BOILING_PATCH -> {
                // Khi mũi ngư lôi chạm mặt đất: XÓA NGAY vòng phép tương ứng (0 để lại vòng phép trên trời hay dưới cỏ!)
                int tag = 100 + p.aux();
                FLAT_CIRCLES.removeIf(fc -> fc.tagId == tag);
                // Chỉ lóe 1 vòng sóng va chạm gọn nhẹ tan biến nhanh trong 9 ticks
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 0.6f, p.radius(), 0.55f, 0.25f, 0.08f,
                        false, 0f, 0f, ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 9.0f));
            }
            case LeviathanVfxPayload.KIND_TSUNAMI_CIRCLE -> {
                // 1 vòng phép 2D thẳng đứng trước mặt
                VERTICAL_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0.0f, p.radius(), 1,
                        ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 28.0f));
            }
            case LeviathanVfxPayload.KIND_TSUNAMI_WAVE -> {
                // Lưỡi sóng năng lượng cong hình trăng khuyết 24 cạnh màu xanh ngọc viền cam lướt sát mặt đất 32b!
                float lenH = (float) Math.hypot(nDir.x, nDir.z);
                float hx = lenH > 1e-4f ? (float) (nDir.x / lenH) : 0.0f;
                float hz = lenH > 1e-4f ? (float) (nDir.z / lenH) : 1.0f;
                CRESCENT_WAVES.add(new CrescentWave(p.x(), p.y(), p.z(), hx, hz,
                        1.65f, 6.4f, 4.2f, clientTick, 20.0f));
            }
            case LeviathanVfxPayload.KIND_MAELSTROM_CIRCLE -> {
                // Vòng phép 2D xoay tít xanh ngọc trên mặt đất + PHỄU XOÁY 3D 24 CẠNH CUỘN UV CHÉO!
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, p.radius(), 0.08f, 15.0f,
                        CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 6.0f, 36.0f));
                VORTEX_FUNNELS.add(new VortexFunnel(p.x(), p.y(), p.z(),
                        2.6f, Math.min(13.5f, p.radius() * 0.85f), 14.5f, clientTick, 34.0f));
            }
            case LeviathanVfxPayload.KIND_SONIC_RING -> {
                // Vòng nhẫn sóng âm 3D mỏng 24 cạnh mở rộng 24 blocks kèm alpha fade-out mượt!
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 1.2f, p.radius(), 1.35f, 0.95f, 0.0f,
                        false, 0f, 0f, CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 16.0f));
            }
            case LeviathanVfxPayload.KIND_AMBUSH_TRACK_CIRCLE -> {
                // Vòng phép 2D cảnh báo cam đỏ đuổi theo chân người chơi
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), p.radius() * 0.85f, p.radius(), 0.08f, 9.5f,
                        WARN_R, WARN_G, WARN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 2.5f, 7.0f));
            }
            case LeviathanVfxPayload.KIND_AMBUSH_ERUPT -> {
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 1.2f, p.radius(), 1.0f, 0.55f, 0.12f,
                        false, 0f, 0f, ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 16.0f));
                NESTED_BEAMS.add(new NestedConeBeam(p.x(), p.y(), p.z(), 0f, 1f, 0f,
                        16.0f, 2.4f, 0.85f, 3, true, clientTick, 14.0f));
            }
            case LeviathanVfxPayload.KIND_CATACLYSM_SKY_CIRCLE -> {
                // Đại ma pháp trận 2D khổng lồ trên bầu trời (#FF9900 ngoài, #00D4FF trong)!
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.5f, p.radius(), 0.0f, 5.5f,
                        ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 10.0f, 46.0f));
            }
            case LeviathanVfxPayload.KIND_CATACLYSM_PILLAR -> {
                // Cột trụ ánh sáng thủy nhiệt 3 lớp 24 cạnh đường kính 10 blocks (bán kính 5.0b) giáng từ trời xuống!
                NESTED_BEAMS.add(new NestedConeBeam(p.x(), p.y(), p.z(), 0f, 1f, 0f,
                        26.0f, p.radius(), p.radius() * 0.94f, 5, true, clientTick, 26.0f));
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 2.0f, p.radius() * 2.6f, 1.4f, 0.75f, 0.14f,
                        false, 0f, 0f, ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 20.0f));
            }
            case LeviathanVfxPayload.KIND_CATACLYSM_SLASH -> {
                // 6 đường chém ánh sáng 24 cạnh xanh ngọc - cam vàng bao quanh cột!
                float roll = (p.aux() % 2 == 0) ? 48f : -48f;
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 18f, roll,
                        p.radius() * 0.56f, p.radius(), -74f, 74f,
                        CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 18.0f));
            }

            // --- IV. 3 Thế Đỡ Đòn & Phản Công ---
            case LeviathanVfxPayload.KIND_AEGIS_SHIELD_CIRCLE -> {
                VERTICAL_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0f, p.radius(), 1,
                        ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, p.aux() > 0 ? 12.0f : 32.0f));
            }
            case LeviathanVfxPayload.KIND_AEGIS_REFLECT_SPIKE -> {
                // 3 mũi ngư lôi gai nước sôi phản 40% sát thương!
                float dist = (float) Math.max(3.5, len);
                TORPEDOES.add(new HydroTorpedo(p.x(), p.y(), p.z(),
                        (float) nDir.x, (float) nDir.y, (float) nDir.z,
                        dist, 0.42f, Math.min(5.0f, dist * 0.55f), clientTick, 8.0f));
            }
            case LeviathanVfxPayload.KIND_PARRY_CLANG_SPARK -> {
                // Tia lửa cam vàng chữ X sắc nét + vòng xung kích nhỏ khi Parry "Klang!" (0 khói!)
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, 40f,
                        0.55f, p.radius(), -68f, 68f,
                        ORNG_R, ORNG_G, ORNG_B, CORE_R, CORE_G, CORE_B, clientTick, 9.0f));
                SLASH_ARCS.add(new SlashArc(p.x(), p.y(), p.z(), yawDeg, 0f, -40f,
                        0.55f, p.radius(), -68f, 68f,
                        ORNG_R, ORNG_G, ORNG_B, CORE_R, CORE_G, CORE_B, clientTick, 9.0f));
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 0.3f, p.radius() * 0.95f, 0.35f, 0.2f, 0.0f,
                        true, yawDeg, 0f, CORE_R, CORE_G, CORE_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 8.0f));
            }
            case LeviathanVfxPayload.KIND_RIPTIDE_PUSH_RING -> {
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 1.2f, p.radius(), 1.1f, 0.55f, 0.14f,
                        false, 0f, 0f, CYAN_R, CYAN_G, CYAN_B, ORNG_R, ORNG_G, ORNG_B, clientTick, 14.0f));
            }

            // --- V. Hệ Thống (Phase 2 & Death — Additive sạch 0 khói đen!) ---
            case LeviathanVfxPayload.KIND_PHASE_PULSE, LeviathanVfxPayload.KIND_DEATH_BURST -> {
                boolean hot = (p.aux() != 0);
                SONIC_RINGS.add(new SonicRing3D(p.x(), p.y(), p.z(), 1.4f, p.radius(), 0.9f, 0.45f, 0.14f,
                        false, 0f, 0f, hot ? ORNG_R : CYAN_R, hot ? ORNG_G : CYAN_G, hot ? ORNG_B : CYAN_B,
                        hot ? WARN_R : DEEP_R, hot ? WARN_G : DEEP_G, hot ? WARN_B : DEEP_B, clientTick, 14.0f));
            }
            case LeviathanVfxPayload.KIND_PHASE_CLIMAX -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 2.0f, p.radius(), 0.16f, 6.0f,
                        ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, clientTick, 6.0f, 26.0f));
                NESTED_BEAMS.add(new NestedConeBeam(p.x(), p.y(), p.z(), 0f, 1f, 0f,
                        24.0f, p.radius() * 0.34f, p.radius() * 0.22f, 4, true, clientTick, 20.0f));
            }
            default -> {}
        }
    }

    // =========================================================================
    // RENDER PIPELINE — MỖI PASS ĐÚNG 1 RENDER TYPE ADDITIVE (100% AN TOÀN 1.21.1)
    // =========================================================================
    public static void renderAll(WorldRenderContext ctx, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && VERTICAL_CIRCLES.isEmpty() && SONIC_RINGS.isEmpty()
                && SLASH_ARCS.isEmpty() && CRESCENT_WAVES.isEmpty() && NESTED_BEAMS.isEmpty()
                && TORPEDOES.isEmpty() && HEX_SPIKES.isEmpty() && VORTEX_FUNNELS.isEmpty()) {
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
        SONIC_RINGS.removeIf(e -> now - e.startTick >= e.durationTicks);
        SLASH_ARCS.removeIf(e -> now - e.startTick >= e.durationTicks);
        CRESCENT_WAVES.removeIf(e -> now - e.startTick >= e.durationTicks);
        NESTED_BEAMS.removeIf(e -> now - e.startTick >= e.durationTicks);
        TORPEDOES.removeIf(e -> now - e.startTick >= e.durationTicks);
        HEX_SPIKES.removeIf(e -> now - e.startTick >= e.durationTicks);
        VORTEX_FUNNELS.removeIf(e -> now - e.startTick >= e.durationTicks);

        // PASS 1: Vòng phép thuật 2D kiểu Fairy Tail (Outer -> Inner tuần tự)
        if (!FLAT_CIRCLES.isEmpty() || !VERTICAL_CIRCLES.isEmpty()) {
            VertexConsumer outerVc = consumers.getBuffer(LevRenderTypes.MAGIC_OUTER);
            for (FlatMagicCircle fc : FLAT_CIRCLES) renderFlatCircle(outerVc, ps, cam, camPos, frustum, fc, now, false);
            for (VerticalCircle vc : VERTICAL_CIRCLES) renderVerticalCircle(outerVc, ps, cam, camPos, frustum, vc, now, false);

            VertexConsumer innerVc = consumers.getBuffer(LevRenderTypes.MAGIC_INNER);
            for (FlatMagicCircle fc : FLAT_CIRCLES) renderFlatCircle(innerVc, ps, cam, camPos, frustum, fc, now, true);
            for (VerticalCircle vc : VERTICAL_CIRCLES) renderVerticalCircle(innerVc, ps, cam, camPos, frustum, vc, now, true);
        }

        // PASS 2: Dòng chảy thủy nhiệt cuộn UV tốc độ cao (3-layer 24-seg Cones + Torpedo X-Ribbon Tails!)
        if (!NESTED_BEAMS.isEmpty() || !TORPEDOES.isEmpty()) {
            VertexConsumer streamVc = consumers.getBuffer(LevRenderTypes.HYDRO_STREAM);
            for (NestedConeBeam b : NESTED_BEAMS) renderNestedBeamStreamLayers(streamVc, ps, cam, camPos, frustum, b, now);
            for (HydroTorpedo tp : TORPEDOES) renderTorpedoTailX(streamVc, ps, cam, camPos, tp, now);
        }

        // PASS 3: Phễu xoáy Maelstrom 24 cạnh cuộn UV chéo (Diagonal UV Scroll!)
        if (!VORTEX_FUNNELS.isEmpty()) {
            VertexConsumer swirlVc = consumers.getBuffer(LevRenderTypes.VORTEX_SWIRL);
            for (VortexFunnel vf : VORTEX_FUNNELS) renderVortexFunnel(swirlVc, ps, cam, camPos, frustum, vf, now);
        }

        // PASS 4: Hình khối tinh thể & lõi phát sáng mượt (Đầu ngư lôi 20 cạnh, Lõi vàng trắng 24 cạnh,
        //         Vòng nhẫn áp suất 24 cạnh trên tia, Cột gai pha lê 6 cạnh & Vòng nhẫn sóng âm 3D 24 cạnh!)
        if (!NESTED_BEAMS.isEmpty() || !TORPEDOES.isEmpty() || !HEX_SPIKES.isEmpty() || !SONIC_RINGS.isEmpty()) {
            VertexConsumer smoothVc = consumers.getBuffer(LevRenderTypes.BEAM_SMOOTH);
            for (NestedConeBeam b : NESTED_BEAMS) renderNestedBeamCoreAndRings(smoothVc, ps, cam, camPos, frustum, b, now);
            for (HydroTorpedo tp : TORPEDOES) renderTorpedoWarhead(smoothVc, ps, cam, camPos, tp, now);
            for (HexCrystalSpike sp : HEX_SPIKES) renderHexCrystalSpike(smoothVc, ps, cam, camPos, sp, now);
            for (SonicRing3D sr : SONIC_RINGS) renderSonicRing3D(smoothVc, ps, cam, camPos, frustum, sr, now);
        }

        // PASS 5: Hào quang đáy mượt cho gai pha lê 6 cạnh & vòng nhẫn sóng âm
        if (!HEX_SPIKES.isEmpty() || !SONIC_RINGS.isEmpty()) {
            VertexConsumer ringVc = consumers.getBuffer(LevRenderTypes.RING_SOFT);
            for (HexCrystalSpike sp : HEX_SPIKES) renderSpikeBaseHalo(ringVc, ps, cam, camPos, sp, now);
            for (SonicRing3D sr : SONIC_RINGS) renderSonicRingHalo(ringVc, ps, cam, camPos, frustum, sr, now);
        }

        // PASS 6: Vệt chém 24 cạnh & Lưỡi sóng năng lượng cong hình trăng khuyết 24 cạnh (Tsunami Surge!)
        if (!SLASH_ARCS.isEmpty() || !CRESCENT_WAVES.isEmpty()) {
            VertexConsumer slashVc = consumers.getBuffer(LevRenderTypes.SLASH_ARC);
            for (SlashArc s : SLASH_ARCS) renderSlashArc(slashVc, ps, cam, camPos, s, now);
            for (CrescentWave w : CRESCENT_WAVES) renderCrescentWave(slashVc, ps, cam, camPos, frustum, w, now);
        }
    }

    // =========================================================================
    // 1. VÒNG PHÉP THUẬT 2D KIỂU FAIRY TAIL (ADDITIVE — 0 NỀN ĐEN!)
    // =========================================================================
    private static void renderFlatCircle(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                         FlatMagicCircle fc, double now, boolean inner) {
        float age = (float) (now - fc.startTick);
        float p = Mth.clamp(age / fc.durationTicks, 0.0f, 1.0f);
        float exp = Mth.clamp(age / Math.max(1.0f, fc.expandTicks), 0.0f, 1.0f);
        float rad = Mth.lerp(SmoothAnimMath.easeOutQuad(exp), fc.startR, fc.endR) * (inner ? 0.86f : 1.0f);
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, fc.x, fc.y + fc.yOff, fc.z, rad + 1.0, MAX_RENDER_DIST)) {
            return;
        }
        float fade = smoothEnvelope(p, 0.14f, 0.76f) * (inner ? 0.92f : 1.0f);
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(fc.x - camPos.x, fc.y + fc.yOff - camPos.y, fc.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY((age * (inner ? -fc.spinSpeed * 1.4f : fc.spinSpeed)) * Mth.DEG_TO_RAD));
        Matrix4f m = ps.last().pose();
        emitAdditiveQuad(vc, m,
                -rad, 0.0f, -rad, 0.0f, 0.0f,
                -rad, 0.0f,  rad, 0.0f, 1.0f,
                 rad, 0.0f,  rad, 1.0f, 1.0f,
                 rad, 0.0f, -rad, 1.0f, 0.0f,
                inner ? fc.ir : fc.or, inner ? fc.ig : fc.og, inner ? fc.ib : fc.ob, fade);
        ps.popPose();
    }

    private static void renderVerticalCircle(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                             VerticalCircle c, double now, boolean inner) {
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, c.x, c.y, c.z, c.radius + c.ringCount * 2.1 + 1.0, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - c.startTick);
        float p = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
        float fade = (c.tagId == 200
                ? (p > 0.65f ? SmoothAnimMath.smoothstep((1.0f - p) / 0.35f) : 1.0f)
                : smoothEnvelope(p, 0.14f, 0.78f)) * (inner ? 0.92f : 1.0f);
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(c.x - camPos.x, c.y - camPos.y, c.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(c.yawDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationX(c.pitchDeg * Mth.DEG_TO_RAD));
        for (int k = 0; k < c.ringCount; k++) {
            float zOff = k * 2.0f;
            float scale = (1.0f - k * 0.18f) * (inner ? 0.86f : 1.0f);
            float rad = c.radius * scale;
            ps.pushPose();
            ps.translate(0.0f, 0.0f, zOff);
            float spin = (float) (now * (inner ? -8.5 : 5.5) * ((k % 2 == 0) ? 1.0 : -1.0));
            ps.mulPose(SCRATCH_Q.rotationZ(spin * Mth.DEG_TO_RAD));
            Matrix4f m = ps.last().pose();
            emitAdditiveQuad(vc, m,
                    -rad, -rad, 0.0f, 0.0f, 0.0f,
                    -rad,  rad, 0.0f, 0.0f, 1.0f,
                     rad,  rad, 0.0f, 1.0f, 1.0f,
                     rad, -rad, 0.0f, 1.0f, 0.0f,
                    inner ? c.ir : c.or, inner ? c.ig : c.og, inner ? c.ib : c.ob, fade);
            ps.popPose();
        }
        ps.popPose();
    }

    // =========================================================================
    // 2. HYDRO-THERMAL ROAR & CATACLYSM PILLAR: 3 LỚP HÌNH NÓN 24 CẠNH + VÒNG NHẪN ÁP SUẤT TRƯỢT DỌC!
    // =========================================================================
    private static void renderNestedBeamStreamLayers(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                                     NestedConeBeam b, double now) {
        double halfLen = b.length * 0.5;
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos,
                b.x + b.dx * halfLen, b.y + b.dy * halfLen, b.z + b.dz * halfLen,
                halfLen + Math.max(b.baseR, b.tipR) * 1.6 + 2.0, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - b.startTick);
        float p = Mth.clamp(age / b.durationTicks, 0.0f, 1.0f);
        float fade = smoothEnvelope(p, 0.14f, 0.72f);
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(b.x - camPos.x, b.y - camPos.y, b.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationTo(0.0f, 1.0f, 0.0f, b.dx, b.dy, b.dz));

        // Lớp 2 (Giữa): Xanh ngọc #00D4FF cuộn UV tốc độ cao (24 segments)
        ps.pushPose();
        ps.mulPose(SCRATCH_Q.rotationY((float) (now * 9.0) * Mth.DEG_TO_RAD));
        Matrix4f mMid = ps.last().pose();
        float vScrollMid = (float) (b.isVerticalPillar ? (now * 0.42) : -(now * 0.46));
        float vSpanMid = Math.max(2.0f, b.length * 0.18f);
        emitTaperedCylinder24(vc, mMid, 0.0f, b.length, b.baseR * 0.88f, b.tipR * 0.84f,
                vScrollMid, vScrollMid + vSpanMid, CYAN_R, CYAN_G, CYAN_B, fade * 0.88f);
        ps.popPose();

        // Lớp 3 (Ngoài): Ánh cam vàng thủy nhiệt #FF9900 xoáy ngược nhẹ (24 segments)
        ps.pushPose();
        ps.mulPose(SCRATCH_Q.rotationY((float) -(now * 5.5) * Mth.DEG_TO_RAD));
        Matrix4f mOut = ps.last().pose();
        float vScrollOut = (float) (b.isVerticalPillar ? (now * 0.28) : -(now * 0.30));
        float vSpanOut = Math.max(1.8f, b.length * 0.15f);
        emitTaperedCylinder24(vc, mOut, 0.0f, b.length, b.baseR * 1.24f, b.tipR * 1.18f,
                vScrollOut, vScrollOut + vSpanOut, ORNG_R, ORNG_G, ORNG_B, fade * 0.52f);
        ps.popPose();

        ps.popPose();
    }

    private static void renderNestedBeamCoreAndRings(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                                     NestedConeBeam b, double now) {
        double halfLen = b.length * 0.5;
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos,
                b.x + b.dx * halfLen, b.y + b.dy * halfLen, b.z + b.dz * halfLen,
                halfLen + Math.max(b.baseR, b.tipR) * 1.6 + 2.0, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - b.startTick);
        float p = Mth.clamp(age / b.durationTicks, 0.0f, 1.0f);
        float fade = smoothEnvelope(p, 0.14f, 0.72f);
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(b.x - camPos.x, b.y - camPos.y, b.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationTo(0.0f, 1.0f, 0.0f, b.dx, b.dy, b.dz));
        Matrix4f m = ps.last().pose();

        // Lớp 1 (Lõi trong cùng): Vàng trắng chói lòa #FFF6D4 (24 segments!)
        float vCore = (float) -(now * 0.55);
        emitTaperedCylinder24(vc, m, 0.0f, b.length, b.baseR * 0.42f, b.tipR * 0.38f,
                vCore, vCore + Math.max(2.0f, b.length * 0.20f), CORE_R, CORE_G, CORE_B, fade * 0.96f);

        // Các vòng nhẫn áp suất 3D mỏng 24 cạnh trượt dọc suốt chiều dài 38 blocks (hoặc giáng xuống trên cột Cataclysm)!
        float travelSpeed = b.isVerticalPillar ? -1.45f : 2.15f;
        for (int k = 0; k < b.ringCount; k++) {
            float rawPos = (float) (((now * travelSpeed + k * (b.length / Math.max(1, b.ringCount))) % b.length + b.length) % b.length);
            float tLen = rawPos / Math.max(0.01f, b.length);
            float ringFade = fade * Mth.sin(tLen * Mth.PI);
            if (ringFade <= 0.02f) continue;

            float coneR = Mth.lerp(tLen, b.baseR, b.tipR);
            float innerR = coneR * 1.08f;
            float outerR = coneR * 1.56f;
            boolean cyanRing = (k % 2 == 0);
            int rr = cyanRing ? CYAN_R : ORNG_R;
            int gg = cyanRing ? CYAN_G : ORNG_G;
            int bb = cyanRing ? CYAN_B : ORNG_B;
            emitAnnularRing24(vc, m, rawPos, innerR, outerR, 0.28f, rr, gg, bb, ringFade * 0.92f);
        }

        ps.popPose();
    }

    // =========================================================================
    // 3. ABYSSAL PRESSURE DOMAIN: CỘT GAI PHA LÊ 6 CẠNH THUÔN NHỌN PHÁT SÁNG XANH CAM!
    // =========================================================================
    private static void renderHexCrystalSpike(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                              HexCrystalSpike sp, double now) {
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, sp.x, sp.y + sp.height * 0.5, sp.z,
                Math.max(sp.height, sp.baseR * 2.2) + 1.5, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - sp.startTick);
        float p = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
        float rise = Math.min(1.0f, p * 5.2f);
        float easeRise = SmoothAnimMath.easeOutCubic(rise);
        float fade = smoothEnvelope(p, 0.0f, 0.68f);
        if (fade <= 0.01f) return;

        float h = sp.height * easeRise;
        ps.pushPose();
        ps.translate(sp.x - camPos.x, sp.y - camPos.y, sp.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(sp.yawOffset * Mth.DEG_TO_RAD));
        Matrix4f m = ps.last().pose();

        // Lớp lõi pha lê 6 cạnh thuôn nhọn: gốc xanh ngọc #00D4FF -> đỉnh vàng trắng chói #FFF6D4!
        emitHexPyramid(vc, m, h, sp.baseR * 0.72f, CYAN_R, CYAN_G, CYAN_B, CORE_R, CORE_G, CORE_B, fade * 0.94f);
        // Lớp vỏ năng lượng 6 cạnh ngoài cam vàng thủy nhiệt #FF9900!
        emitHexPyramid(vc, m, h * 1.06f, sp.baseR * 1.08f, ORNG_R, ORNG_G, ORNG_B, CYAN_R, CYAN_G, CYAN_B, fade * 0.56f);
        ps.popPose();
    }

    private static void renderSpikeBaseHalo(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                            HexCrystalSpike sp, double now) {
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, sp.x, sp.y + 0.1, sp.z, sp.baseR * 2.4 + 1.0, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - sp.startTick);
        float p = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
        float fade = smoothEnvelope(p, 0.12f, 0.68f) * 0.85f;
        if (fade <= 0.01f) return;
        float rad = sp.baseR * 2.15f;

        ps.pushPose();
        ps.translate(sp.x - camPos.x, sp.y + 0.08 - camPos.y, sp.z - camPos.z);
        Matrix4f m = ps.last().pose();
        emitAdditiveQuad(vc, m,
                -rad, 0.0f, -rad, 0.0f, 0.0f,
                -rad, 0.0f,  rad, 0.0f, 1.0f,
                 rad, 0.0f,  rad, 1.0f, 1.0f,
                 rad, 0.0f, -rad, 1.0f, 0.0f,
                CYAN_R, CYAN_G, CYAN_B, fade);
        ps.popPose();
    }

    // =========================================================================
    // 4. HYDRO-MAGMA BARRAGE: ĐẦU NGƯ LÔI NHỌN CAM VÀNG 20 CẠNH + DẢI ĐUÔI LỤA CHỮ X CUỘN UV!
    // =========================================================================
    private static void renderTorpedoWarhead(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                             HydroTorpedo tp, double now) {
        float age = (float) (now - tp.startTick);
        float p = Mth.clamp(age / tp.durationTicks, 0.0f, 1.0f);
        float fade = smoothEnvelope(p, 0.0f, 0.78f);
        if (fade <= 0.01f) return;

        // Di chuyển mượt đúng 6 ticks từ vòng phép trên trời cắm chạm mặt đất!
        float travelFrac = Math.min(1.0f, age / 6.0f);
        double curDist = tp.totalLength * travelFrac;
        double hx = tp.sx + tp.dx * curDist;
        double hy = tp.sy + tp.dy * curDist;
        double hz = tp.sz + tp.dz * curDist;
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, hx, hy, hz, tp.headRadius * 4.5 + 1.5, MAX_RENDER_DIST)) {
            return;
        }

        ps.pushPose();
        ps.translate(hx - camPos.x, hy - camPos.y, hz - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationTo(0.0f, 1.0f, 0.0f, tp.dx, tp.dy, tp.dz));
        Matrix4f m = ps.last().pose();

        float noseLen = tp.headRadius * 3.8f;
        // Đầu nón nhọn 20 cạnh: cam vàng rực #FF9900 ngoài + lõi vàng trắng #FFF6D4 trong!
        emitCone(vc, m, SEG_20, -noseLen * 0.45f, noseLen * 0.55f, tp.headRadius, 0.02f,
                ORNG_R, ORNG_G, ORNG_B, CORE_R, CORE_G, CORE_B, fade * 0.96f);
        emitCone(vc, m, SEG_20, -noseLen * 0.35f, noseLen * 0.58f, tp.headRadius * 0.52f, 0.01f,
                CORE_R, CORE_G, CORE_B, CORE_R, CORE_G, CORE_B, fade);
        ps.popPose();
    }

    private static void renderTorpedoTailX(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                           HydroTorpedo tp, double now) {
        float age = (float) (now - tp.startTick);
        float p = Mth.clamp(age / tp.durationTicks, 0.0f, 1.0f);
        float fade = smoothEnvelope(p, 0.0f, 0.76f);
        if (fade <= 0.01f) return;

        float travelFrac = Math.min(1.0f, age / 6.0f);
        double curDist = tp.totalLength * travelFrac;
        double hx = tp.sx + tp.dx * curDist;
        double hy = tp.sy + tp.dy * curDist;
        double hz = tp.sz + tp.dz * curDist;
        float tailLen = (float) Math.min(tp.tailLength, Math.max(1.2, curDist));
        if (!VfxRenderHelper.isSphereInRange(cam, camPos,
                hx - tp.dx * tailLen * 0.5, hy - tp.dy * tailLen * 0.5, hz - tp.dz * tailLen * 0.5,
                tailLen * 0.5 + tp.headRadius * 2.0 + 1.5, MAX_RENDER_DIST)) {
            return;
        }

        float wHead = tp.headRadius * 1.25f;
        float wMid = tp.headRadius * 0.75f;
        float vScroll = (float) -(now * 0.52);

        ps.pushPose();
        ps.translate(hx - camPos.x, hy - camPos.y, hz - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationTo(0.0f, 1.0f, 0.0f, tp.dx, tp.dy, tp.dz));
        ps.mulPose(SCRATCH_Q.rotationY((age * 16.0f) * Mth.DEG_TO_RAD));

        // 2 dải lụa vuông góc nhau tạo mặt cắt chữ X thuôn nhọn cuộn UV dòng nước sôi (#FF9900 -> #00D4FF)!
        for (int plane = 0; plane < 2; plane++) {
            ps.pushPose();
            ps.mulPose(SCRATCH_Q.rotationY((plane * 90.0f) * Mth.DEG_TO_RAD));
            Matrix4f m = ps.last().pose();
            // Nửa trước cam vàng nóng chảy
            emitAdditiveGradientQuad(vc, m,
                    -wHead,  0.0f,           0.0f, 0.0f, vScroll,
                     wHead,  0.0f,           0.0f, 1.0f, vScroll,
                     wMid,  -tailLen * 0.48f, 0.0f, 1.0f, vScroll + 1.4f,
                    -wMid,  -tailLen * 0.48f, 0.0f, 0.0f, vScroll + 1.4f,
                    ORNG_R, ORNG_G, ORNG_B, fade * 0.95f,
                    CYAN_R, CYAN_G, CYAN_B, fade * 0.85f);
            // Nửa sau xanh ngọc nước sôi vuốt nhọn về 0!
            emitAdditiveGradientQuad(vc, m,
                    -wMid,  -tailLen * 0.48f, 0.0f, 0.0f, vScroll + 1.4f,
                     wMid,  -tailLen * 0.48f, 0.0f, 1.0f, vScroll + 1.4f,
                     0.04f, -tailLen,         0.0f, 1.0f, vScroll + 3.0f,
                    -0.04f, -tailLen,         0.0f, 0.0f, vScroll + 3.0f,
                    CYAN_R, CYAN_G, CYAN_B, fade * 0.85f,
                    DEEP_R, DEEP_G, DEEP_B, fade * 0.05f);
            ps.popPose();
        }
        ps.popPose();
    }

    // =========================================================================
    // 5. TSUNAMI SURGE: LƯỠI SÓNG NĂNG LƯỢNG CONG TRĂNG KHUYẾT 24 CẠNH XANH NGỌC VIỀN CAM!
    // =========================================================================
    private static void renderCrescentWave(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                           CrescentWave w, double now) {
        float age = (float) (now - w.startTick);
        float p = Mth.clamp(age / w.durationTicks, 0.0f, 1.0f);
        float fade = smoothEnvelope(p, 0.08f, 0.72f);
        if (fade <= 0.01f) return;

        double dist = age * w.speed;
        double cx = w.ox + w.dx * dist;
        double cz = w.oz + w.dz * dist;
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, cx, w.oy + w.height * 0.5, cz,
                Math.max(w.radius, w.height) * 1.3 + 2.0, MAX_RENDER_DIST)) {
            return;
        }
        float yawRad = (float) Math.atan2(w.dx, w.dz);

        ps.pushPose();
        ps.translate(cx - camPos.x, w.oy - camPos.y, cz - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(yawRad));
        Matrix4f m = ps.last().pose();

        // Lưỡi sóng cong trăng khuyết 24 cạnh: ngả nhẹ về trước như ngọn sóng đại dương!
        float rad = w.radius * Mth.lerp(p, 0.86f, 1.18f);
        float h = w.height * Mth.lerp(p, 0.92f, 1.12f);

        for (int i = 0; i < SEG_24; i++) {
            float u0 = i / (float) SEG_24;
            float u1 = (i + 1) / (float) SEG_24;
            float a0 = Mth.lerp(u0, -72f, 72f) * Mth.DEG_TO_RAD;
            float a1 = Mth.lerp(u1, -72f, 72f) * Mth.DEG_TO_RAD;
            float prof0 = Mth.sin(u0 * Mth.PI);
            float prof1 = Mth.sin(u1 * Mth.PI);

            float x0 = Mth.sin(a0) * rad;
            float z0 = (Mth.cos(a0) - 0.35f) * rad * 0.58f;
            float x1 = Mth.sin(a1) * rad;
            float z1 = (Mth.cos(a1) - 0.35f) * rad * 0.58f;

            float crest0 = prof0 * h;
            float crest1 = prof1 * h;
            float lean0 = prof0 * 1.85f;
            float lean1 = prof1 * 1.85f;

            // Lớp chính xanh ngọc #00D4FF
            emitAdditiveQuad(vc, m,
                    x0, 0.05f,  z0 - 0.45f,  u0, 0.0f,
                    x0, crest0, z0 + lean0,  u0, 1.0f,
                    x1, crest1, z1 + lean1,  u1, 1.0f,
                    x1, 0.05f,  z1 - 0.45f,  u1, 0.0f,
                    CYAN_R, CYAN_G, CYAN_B, fade * 0.96f);

            // Lớp viền lưỡi trăng khuyết cam vàng #FF9900 bám sát mép sóng đang chém tới!
            float rimBase0 = crest0 * 0.62f;
            float rimBase1 = crest1 * 0.62f;
            emitAdditiveQuad(vc, m,
                    x0, rimBase0,      z0 + lean0 * 0.55f,  u0, 0.15f,
                    x0, crest0 * 1.08f, z0 + lean0 * 1.14f, u0, 1.0f,
                    x1, crest1 * 1.08f, z1 + lean1 * 1.14f, u1, 1.0f,
                    x1, rimBase1,      z1 + lean1 * 0.55f,  u1, 0.15f,
                    ORNG_R, ORNG_G, ORNG_B, fade * 0.88f);
        }

        // Thêm vệt sóng lướt phẳng hình trăng khuyết sát mặt cỏ!
        for (int i = 0; i < SEG_24; i++) {
            float u0 = i / (float) SEG_24;
            float u1 = (i + 1) / (float) SEG_24;
            float a0 = Mth.lerp(u0, -72f, 72f) * Mth.DEG_TO_RAD;
            float a1 = Mth.lerp(u1, -72f, 72f) * Mth.DEG_TO_RAD;
            float inR = rad * 0.62f;
            float outR = rad * 1.04f;
            emitAdditiveQuad(vc, m,
                    Mth.sin(a0) * inR,  0.14f, (Mth.cos(a0) - 0.35f) * inR * 0.58f,  u0, 0.0f,
                    Mth.sin(a0) * outR, 0.14f, (Mth.cos(a0) - 0.35f) * outR * 0.58f, u0, 1.0f,
                    Mth.sin(a1) * outR, 0.14f, (Mth.cos(a1) - 0.35f) * outR * 0.58f, u1, 1.0f,
                    Mth.sin(a1) * inR,  0.14f, (Mth.cos(a1) - 0.35f) * inR * 0.58f,  u1, 0.0f,
                    CYAN_R, CYAN_G, CYAN_B, fade * 0.68f);
        }
        ps.popPose();
    }

    // =========================================================================
    // 6. SONIC PULSE & SHOCKWAVE: VÒNG NHẪN SÓNG ÂM 3D MỎNG 24 CẠNH + ALPHA FADE-OUT!
    // =========================================================================
    private static void renderSonicRing3D(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                          SonicRing3D sr, double now) {
        float age = (float) (now - sr.startTick);
        float p = Mth.clamp(age / sr.durationTicks, 0.0f, 1.0f);
        float ease = SmoothAnimMath.easeOutQuad(p);
        float rad = Mth.lerp(ease, sr.startR, sr.endR);
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, sr.x, sr.y + sr.yOff, sr.z,
                rad * 1.2 + sr.bandHeight + 1.0, MAX_RENDER_DIST)) {
            return;
        }
        // Alpha fade-out cực mượt từ khi xuất hiện đến lúc tan hoàn toàn!
        float fade = (p < 0.10f ? SmoothAnimMath.smoothstep(p / 0.10f) : (float) Math.pow(1.0f - (p - 0.10f) / 0.90f, 1.45));
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(sr.x - camPos.x, sr.y + sr.yOff - camPos.y, sr.z - camPos.z);
        if (sr.vertical) {
            ps.mulPose(SCRATCH_Q.rotationY(sr.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX((sr.pitchDeg + 90.0f) * Mth.DEG_TO_RAD));
        }
        Matrix4f m = ps.last().pose();

        // Vòng nhẫn 3D 24 cạnh gồm dải phẳng ngang + thành đứng mỏng sắc nét!
        float innerR = Math.max(0.15f, rad - sr.bandWidth);
        emitAnnularRing24(vc, m, 0.0f, innerR, rad, sr.bandHeight * (1.0f - p * 0.45f),
                sr.or, sr.og, sr.ob, fade * 0.94f);
        // Vòng nhẫn lõi cam vàng #FF9900 bám sát phía trong
        emitAnnularRing24(vc, m, 0.02f, Math.max(0.1f, innerR * 0.88f), innerR * 1.04f, sr.bandHeight * 0.55f,
                sr.ir, sr.ig, sr.ib, fade * 0.78f);
        ps.popPose();
    }

    private static void renderSonicRingHalo(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                            SonicRing3D sr, double now) {
        float age = (float) (now - sr.startTick);
        float p = Mth.clamp(age / sr.durationTicks, 0.0f, 1.0f);
        float ease = SmoothAnimMath.easeOutQuad(p);
        float rad = Mth.lerp(ease, sr.startR, sr.endR) * 1.12f;
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, sr.x, sr.y + sr.yOff, sr.z, rad + 1.0, MAX_RENDER_DIST)) {
            return;
        }
        float fade = (p < 0.10f ? SmoothAnimMath.smoothstep(p / 0.10f) : (float) Math.pow(1.0f - (p - 0.10f) / 0.90f, 1.6)) * 0.52f;
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(sr.x - camPos.x, sr.y + sr.yOff - camPos.y, sr.z - camPos.z);
        if (sr.vertical) {
            ps.mulPose(SCRATCH_Q.rotationY(sr.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX((sr.pitchDeg + 90.0f) * Mth.DEG_TO_RAD));
        }
        Matrix4f m = ps.last().pose();
        emitAdditiveQuad(vc, m,
                -rad, 0.0f, -rad, 0.0f, 0.0f,
                -rad, 0.0f,  rad, 0.0f, 1.0f,
                 rad, 0.0f,  rad, 1.0f, 1.0f,
                 rad, 0.0f, -rad, 1.0f, 0.0f,
                sr.or, sr.og, sr.ob, fade);
        ps.popPose();
    }

    // =========================================================================
    // 7. MAELSTROM VORTEX: PHỄU XOÁY 24 CẠNH CUỘN UV CHÉO (DIAGONAL UV SCROLL)!
    // =========================================================================
    private static void renderVortexFunnel(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos, Frustum frustum,
                                           VortexFunnel vf, double now) {
        if (!VfxRenderHelper.isSphereVisible(frustum, cam, camPos, vf.x, vf.y + vf.height * 0.5, vf.z,
                Math.max(vf.topR * 1.2, vf.height * 0.6) + 2.0, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - vf.startTick);
        float p = Mth.clamp(age / vf.durationTicks, 0.0f, 1.0f);
        float fade = smoothEnvelope(p, 0.12f, 0.76f);
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(vf.x - camPos.x, vf.y + 0.10 - camPos.y, vf.z - camPos.z);

        // Lớp phễu chính 24 cạnh x 6 tầng độ cao cong parabol mềm, cuộn UV chéo (uScroll + vScroll)!
        renderFunnelShell(vc, ps, vf, now, 1.0f, 1.0f, CYAN_R, CYAN_G, CYAN_B, fade * 0.90f);
        // Lớp dòng xoáy cam vàng thủy nhiệt #FF9900 ngoài xoay lệch pha!
        renderFunnelShell(vc, ps, vf, now, 1.16f, -0.75f, ORNG_R, ORNG_G, ORNG_B, fade * 0.48f);

        ps.popPose();
    }

    private static void renderFunnelShell(VertexConsumer vc, PoseStack ps, VortexFunnel vf, double now,
                                          float radScale, float dirSign, int r, int g, int b, float fade) {
        ps.pushPose();
        ps.mulPose(SCRATCH_Q.rotationY((float) (now * 14.0 * dirSign) * Mth.DEG_TO_RAD));
        Matrix4f m = ps.last().pose();

        int rings = 6;
        float uShift = (float) (now * 0.08 * dirSign);
        float vShift = (float) (now * 0.22); // Kéo dòng xoáy cuộn chéo hướng xuống tâm!

        for (int ri = 0; ri < rings; ri++) {
            float t0 = ri / (float) rings;
            float t1 = (ri + 1) / (float) rings;
            float y0 = t0 * vf.height;
            float y1 = t1 * vf.height;
            // Dáng phễu loe cong mềm mại như lốc xoáy biển sâu
            float r0 = Mth.lerp(t0 * t0 * 0.72f + t0 * 0.28f, vf.baseR, vf.topR) * radScale;
            float r1 = Mth.lerp(t1 * t1 * 0.72f + t1 * 0.28f, vf.baseR, vf.topR) * radScale;
            float f0 = fade * (0.28f + 0.72f * Mth.sin(t0 * Mth.PI * 0.85f + 0.25f));
            float f1 = fade * (0.28f + 0.72f * Mth.sin(t1 * Mth.PI * 0.85f + 0.25f));
            if (ri == rings - 1) f1 *= 0.18f; // Mờ dần êm ái ở miệng phễu trên!

            float v0 = vShift + t0 * 2.2f;
            float v1 = vShift + t1 * 2.2f;

            for (int si = 0; si < SEG_24; si++) {
                float a0 = (float) (si * Math.PI * 2.0 / SEG_24);
                float a1 = (float) ((si + 1) * Math.PI * 2.0 / SEG_24);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                // Cuộn chéo U theo độ cao t -> tạo đường xoắn ốc ốc sên mượt tuyệt đối!
                float u0 = (si / (float) SEG_24) * 2.0f + uShift + t0 * 0.65f;
                float u1 = ((si + 1) / (float) SEG_24) * 2.0f + uShift + t0 * 0.65f;
                float u0Top = (si / (float) SEG_24) * 2.0f + uShift + t1 * 0.65f;
                float u1Top = ((si + 1) / (float) SEG_24) * 2.0f + uShift + t1 * 0.65f;

                emitAdditiveGradientQuad(vc, m,
                        c0 * r0, y0, s0 * r0, u0,    v0,
                        c1 * r0, y0, s1 * r0, u1,    v0,
                        c1 * r1, y1, s1 * r1, u1Top, v1,
                        c0 * r1, y1, s0 * r1, u0Top, v1,
                        r, g, b, f0,
                        r, g, b, f1);
            }
        }
        ps.popPose();
    }

    // =========================================================================
    // 8. VỆT CHÉM 24 CẠNH SẮC NÉT (COMBO 5 NHỊP, 6 CHÉM CATACLYSM, PARRY)
    // =========================================================================
    private static void renderSlashArc(VertexConsumer vc, PoseStack ps, Camera cam, Vec3 camPos,
                                       SlashArc s, double now) {
        if (!VfxRenderHelper.isSphereInRange(cam, camPos, s.x, s.y, s.z, s.outerR * 1.15 + 1.5, MAX_RENDER_DIST)) {
            return;
        }
        float age = (float) (now - s.startTick);
        float p = Mth.clamp(age / s.durationTicks, 0.0f, 1.0f);
        float fade = (1.0f - p * p);
        if (fade <= 0.01f) return;

        ps.pushPose();
        ps.translate(s.x - camPos.x, s.y - camPos.y, s.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(s.yawDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationX(s.pitchDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));

        Matrix4f m = ps.last().pose();
        float grow = Mth.lerp(SmoothAnimMath.easeOutCubic(Math.min(1.0f, p * 2.2f)), 0.76f, 1.08f);
        float inR = s.innerR * grow;
        float outR = s.outerR * grow;
        float rimIn = Mth.lerp(0.68f, inR, outR);
        float rimOut = outR * 1.05f;

        for (int i = 0; i < SEG_24; i++) {
            float u0 = i / (float) SEG_24;
            float u1 = (i + 1) / (float) SEG_24;
            float a0 = Mth.lerp(u0, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
            float a1 = Mth.lerp(u1, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
            float s0 = Mth.sin(a0), c0 = Mth.cos(a0);
            float s1 = Mth.sin(a1), c1 = Mth.cos(a1);

            // Lưỡi chính
            emitAdditiveQuad(vc, m,
                    s0 * inR,  0.0f, c0 * inR,  u0, 0.0f,
                    s0 * outR, 0.0f, c0 * outR, u0, 1.0f,
                    s1 * outR, 0.0f, c1 * outR, u1, 1.0f,
                    s1 * inR,  0.0f, c1 * inR,  u1, 0.0f,
                    s.br, s.bg, s.bb, fade * 0.95f);

            // Viền sáng sắc nét ở mép ngoài lưỡi chém
            emitAdditiveQuad(vc, m,
                    s0 * rimIn,  0.02f, c0 * rimIn,  u0, 0.2f,
                    s0 * rimOut, 0.02f, c0 * rimOut, u0, 1.0f,
                    s1 * rimOut, 0.02f, c1 * rimOut, u1, 1.0f,
                    s1 * rimIn,  0.02f, c1 * rimIn,  u1, 0.2f,
                    s.rimR, s.rimG, s.rimB, fade * 0.86f);
        }
        ps.popPose();
    }

    // =========================================================================
    // CÁC HÀM DỰNG HÌNH HỌC 24 / 20 / 6 CẠNH & PREMULTIPLIED ADDITIVE QUADS
    // =========================================================================
    private static float smoothEnvelope(float p, float fadeInEnd, float fadeOutStart) {
        return SmoothAnimMath.envelope(p, fadeInEnd, fadeOutStart);
    }

    private static void emitTaperedCylinder24(VertexConsumer vc, Matrix4f m,
                                              float y0, float y1, float r0, float r1,
                                              float v0, float v1, int r, int g, int b, float fade) {
        for (int i = 0; i < SEG_24; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / SEG_24);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / SEG_24);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float u0 = i / (float) SEG_24;
            float u1 = (i + 1) / (float) SEG_24;
            emitAdditiveQuad(vc, m,
                    c0 * r0, y0, s0 * r0, u0, v0,
                    c1 * r0, y0, s1 * r0, u1, v0,
                    c1 * r1, y1, s1 * r1, u1, v1,
                    c0 * r1, y1, s0 * r1, u0, v1,
                    r, g, b, fade);
        }
    }

    private static void emitCone(VertexConsumer vc, Matrix4f m, int segs,
                                 float y0, float y1, float r0, float r1,
                                 int br, int bg, int bb, int tr, int tg, int tb, float fade) {
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segs);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            emitAdditiveGradientQuad(vc, m,
                    c0 * r0, y0, s0 * r0, u0, 0.0f,
                    c1 * r0, y0, s1 * r0, u1, 0.0f,
                    c1 * r1, y1, s1 * r1, u1, 1.0f,
                    c0 * r1, y1, s0 * r1, u0, 1.0f,
                    br, bg, bb, fade,
                    tr, tg, tb, fade);
        }
    }

    private static void emitHexPyramid(VertexConsumer vc, Matrix4f m, float height, float baseR,
                                       int br, int bg, int bb, int tr, int tg, int tb, float fade) {
        int segs = 6;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segs);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            // Tạo độ tương phản nhẹ giữa các mặt pha lê 6 cạnh để khối sắc nét 3D!
            float facet = (i % 2 == 0) ? 1.0f : 0.78f;
            emitAdditiveGradientQuad(vc, m,
                    c0 * baseR, 0.0f,   s0 * baseR, 0.0f, 0.0f,
                    c1 * baseR, 0.0f,   s1 * baseR, 1.0f, 0.0f,
                    c1 * 0.02f, height, s1 * 0.02f, 0.55f, 1.0f,
                    c0 * 0.02f, height, s0 * 0.02f, 0.45f, 1.0f,
                    br, bg, bb, fade * facet,
                    tr, tg, tb, fade);
        }
    }

    private static void emitAnnularRing24(VertexConsumer vc, Matrix4f m, float y,
                                          float innerR, float outerR, float heightLip,
                                          int r, int g, int b, float fade) {
        float halfH = heightLip * 0.5f;
        for (int i = 0; i < SEG_24; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / SEG_24);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / SEG_24);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float u0 = i / (float) SEG_24;
            float u1 = (i + 1) / (float) SEG_24;

            // Mặt vòng phẳng ngang (mờ về 0 ở mép trong -> sáng chói ở mép ngoài)
            emitAdditiveGradientQuad(vc, m,
                    c0 * innerR, y, s0 * innerR, u0, 0.0f,
                    c1 * innerR, y, s1 * innerR, u1, 0.0f,
                    c1 * outerR, y, s1 * outerR, u1, 1.0f,
                    c0 * outerR, y, s0 * outerR, u0, 1.0f,
                    r, g, b, fade * 0.12f,
                    r, g, b, fade);

            // Thành viền 3D mỏng thẳng đứng tạo chiều sâu rõ nét khi nhìn ngang!
            if (halfH > 0.01f) {
                emitAdditiveQuad(vc, m,
                        c0 * outerR, y - halfH, s0 * outerR, u0, 0.0f,
                        c1 * outerR, y - halfH, s1 * outerR, u1, 0.0f,
                        c1 * outerR, y + halfH, s1 * outerR, u1, 1.0f,
                        c0 * outerR, y + halfH, s0 * outerR, u0, 1.0f,
                        r, g, b, fade * 0.85f);
            }
        }
    }

    /**
     * Phát quad 1 mặt (4 đỉnh) cho LevRenderTypes NO_CULL + ADDITIVE_TRANSPARENCY (cắt 50% đỉnh & overdraw!).
     */
    private static void emitAdditiveQuad(VertexConsumer vc, Matrix4f m,
                                         float x0, float y0, float z0, float u0, float v0,
                                         float x1, float y1, float z1, float u1, float v1,
                                         float x2, float y2, float z2, float u2, float v2,
                                         float x3, float y3, float z3, float u3, float v3,
                                         int r, int g, int b, float fade) {
        float f = Mth.clamp(fade, 0.0f, 1.0f);
        int pr = Mth.clamp(Math.round(r * f), 0, 255);
        int pg = Mth.clamp(Math.round(g * f), 0, 255);
        int pb = Mth.clamp(Math.round(b * f), 0, 255);
        int pa = Mth.clamp(Math.round(255.0f * f), 0, 255);
        if (pr == 0 && pg == 0 && pb == 0) return;

        vc.addVertex(m, x0, y0, z0).setColor(pr, pg, pb, pa).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x1, y1, z1).setColor(pr, pg, pb, pa).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x2, y2, z2).setColor(pr, pg, pb, pa).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x3, y3, z3).setColor(pr, pg, pb, pa).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }

    private static void emitAdditiveGradientQuad(VertexConsumer vc, Matrix4f m,
                                                 float x0, float y0, float z0, float u0, float v0,
                                                 float x1, float y1, float z1, float u1, float v1,
                                                 float x2, float y2, float z2, float u2, float v2,
                                                 float x3, float y3, float z3, float u3, float v3,
                                                 int rA, int gA, int bA, float fadeA,
                                                 int rB, int gB, int bB, float fadeB) {
        float fA = Mth.clamp(fadeA, 0.0f, 1.0f);
        float fB = Mth.clamp(fadeB, 0.0f, 1.0f);
        int prA = Mth.clamp(Math.round(rA * fA), 0, 255);
        int pgA = Mth.clamp(Math.round(gA * fA), 0, 255);
        int pbA = Mth.clamp(Math.round(bA * fA), 0, 255);
        int paA = Mth.clamp(Math.round(255.0f * fA), 0, 255);

        int prB = Mth.clamp(Math.round(rB * fB), 0, 255);
        int pgB = Mth.clamp(Math.round(gB * fB), 0, 255);
        int pbB = Mth.clamp(Math.round(bB * fB), 0, 255);
        int paB = Mth.clamp(Math.round(255.0f * fB), 0, 255);
        if (prA == 0 && pgA == 0 && pbA == 0 && prB == 0 && pgB == 0 && pbB == 0) return;

        vc.addVertex(m, x0, y0, z0).setColor(prA, pgA, pbA, paA).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x1, y1, z1).setColor(prA, pgA, pbA, paA).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x2, y2, z2).setColor(prB, pgB, pbB, paB).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, x3, y3, z3).setColor(prB, pgB, pbB, paB).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }
}

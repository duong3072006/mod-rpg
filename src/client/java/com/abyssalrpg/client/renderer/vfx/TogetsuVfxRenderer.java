package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.client.anim.DualBladeAnimState;
import com.abyssalrpg.combat.TogetsuMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX 3D hoàn toàn mới cho **Togetsu (Sunraku Dual Blades & Twin Moon)**:
 * - **Dạng Song Kiếm (`DUAL_1..5`)**: Chém chéo bạc–đen, móc ngược xanh băng, 2 vòng cung `360°` song song, đâm liên hoàn 2 nhịp, và chữ X khổng lồ tóe tia lửa bạc!
 * - **Hợp Thể (`FUSE_TRANSFORM`)**: Tia sáng xanh dương–trắng bùng nổ tại điểm nối chuôi kiếm!
 * - **Dạng Hợp Thể (`FUSED_1..4`)**: Vòng cung đại đao rộng, bánh xe lưỡi cưa `720°` (`Propeller Whirlwind`), và sóng ánh sáng trăng khuyết cắm đất `4.5` block (`Crescent Moon Slam`)!
 * - **Nguyệt Luân Xoáy Bão (`CRESCENT_VORTEX`)**: Đĩa ánh sáng cánh quạt xoay trước ngực → Ống gió xoáy hình trụ & vệt trăng khuyết kép `3.5` block → Cặp kiếm khí Trăng Khuyết giao nhau hình chữ X bay xuyên địch!
 */
public final class TogetsuVfxRenderer {
    public enum LunarPalette {
        SILVER_CYAN(70, 148, 195, 195, 240, 255, 255, 255, 255),
        WAXING_WHITE(110, 138, 175, 224, 242, 255, 255, 255, 255),
        WANING_BLACK(14, 18, 30, 62, 82, 118, 215, 238, 255);

        final int tailR, tailG, tailB;
        final int midR, midG, midB;
        final int coreR, coreG, coreB;

        LunarPalette(int tr, int tg, int tb, int mr, int mg, int mb, int cr, int cg, int cb) {
            this.tailR = tr; this.tailG = tg; this.tailB = tb;
            this.midR = mr;  this.midG = mg;  this.midB = mb;
            this.coreR = cr; this.coreG = cg; this.coreB = cb;
        }
    }

    private static final class LunarRenderTypes extends RenderType {
        private static final RenderType BODY = RenderType.create(
                "abyssalrpg_togetsu_body",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(DualBladeTrailRenderer.SLASH_ARC_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType GLOW = RenderType.create(
                "abyssalrpg_togetsu_glow",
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

        private static final RenderType SPARK = RenderType.create(
                "abyssalrpg_togetsu_spark",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                768,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.ENERGY_SLASH_TEX, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private LunarRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                 boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class ArcStrip {
        final float[] bx, by, bz, tx, ty, tz;
        final int count;
        final LunarPalette palette;
        final float delayFrac, sweepFrac;

        ArcStrip(int count, float startDeg, float endDeg, float baseR, float tipR,
                 float startY, float endY, float archY, float delayFrac, float sweepFrac, LunarPalette palette) {
            this.count = count;
            this.bx = new float[count]; this.by = new float[count]; this.bz = new float[count];
            this.tx = new float[count]; this.ty = new float[count]; this.tz = new float[count];
            this.delayFrac = delayFrac;
            this.sweepFrac = sweepFrac;
            this.palette = palette;
            for (int i = 0; i < count; i++) {
                float u = i / (float) (count - 1);
                float ang = Mth.lerp(u, startDeg, endDeg) * Mth.DEG_TO_RAD;
                float s = Mth.sin(ang);
                float c = Mth.cos(ang);
                float yt = Mth.lerp(u, startY, endY) + Mth.sin(u * Mth.PI) * archY;
                float yb = yt * 0.42F;
                this.bx[i] = s * baseR; this.by[i] = yb; this.bz[i] = c * baseR;
                this.tx[i] = s * tipR;  this.ty[i] = yt; this.tz[i] = c * tipR;
            }
        }
    }

    private static final class SlashEffect {
        final int attackerId;
        final TogetsuMoveType move;
        final double ax, ay, az;
        final float yawDeg, pitchDeg;
        final long startTick;
        final float durationTicks;
        final List<ArcStrip> strips;

        SlashEffect(int attackerId, TogetsuMoveType move, Vec3 anchor, float yawDeg, float pitchDeg,
                    long startTick, float durationTicks, List<ArcStrip> strips) {
            this.attackerId = attackerId; this.move = move;
            this.ax = anchor.x; this.ay = anchor.y; this.az = anchor.z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.strips = strips;
        }
    }

    private static final class FusionShockwave {
        final double x, y, z;
        final boolean fusing;
        final long startTick;
        final float durationTicks;

        FusionShockwave(Vec3 pos, boolean fusing, long startTick) {
            this.x = pos.x; this.y = pos.y; this.z = pos.z;
            this.fusing = fusing;
            this.startTick = startTick;
            this.durationTicks = fusing ? 11.0F : 8.5F;
        }
    }

    /** Đĩa xoay cánh quạt 3D trước ngực (`FUSED_3 Propeller` & `CRESCENT_VORTEX` Giai đoạn 1–2)! */
    private static final class SpinningDiscVfx {
        final int ownerId;
        final boolean shieldStyle;
        final long startTick;
        final float durationTicks;

        SpinningDiscVfx(int ownerId, boolean shieldStyle, float durationTicks, long startTick) {
            this.ownerId = ownerId;
            this.shieldStyle = shieldStyle;
            this.durationTicks = durationTicks;
            this.startTick = startTick;
        }
    }

    /** Sóng trăng khuyết cắm đất (`FUSED_4 Crescent Moon Slam`, bán kính 4.5 block)! */
    private static final class CrescentSlamRing {
        final double x, y, z;
        final float yawDeg, maxRadius;
        final long startTick;
        final float durationTicks;

        CrescentSlamRing(Vec3 pos, float yawDeg, float maxRadius, long startTick) {
            this.x = pos.x; this.y = pos.y; this.z = pos.z;
            this.yawDeg = yawDeg;
            this.maxRadius = Mth.clamp(maxRadius, 2.5F, 6.0F);
            this.startTick = startTick;
            this.durationTicks = 13.0F;
        }
    }

    /** Ống gió xoáy hình trụ & vệt trăng khuyết kép của `CRESCENT_VORTEX` Giai đoạn 2 (`Vortex Dash`, 3.5 blocks)! */
    private static final class VortexDashTunnel {
        final Vec3 origin;
        final float yawDeg, length;
        final long startTick;
        final float durationTicks;

        VortexDashTunnel(Vec3 origin, float yawDeg, float length, long startTick) {
            this.origin = origin;
            this.yawDeg = yawDeg;
            this.length = Mth.clamp(length, 2.0F, 6.0F);
            this.startTick = startTick;
            this.durationTicks = 12.0F;
        }
    }

    /** Hai luồng kiếm khí Trăng Khuyết giao nhau hình chữ X của `CRESCENT_VORTEX` Giai đoạn 3 (`Twin Moon Cross Slash`)! */
    private static final class TwinMoonCrossWaves {
        final Vec3 origin;
        final float yawDeg, pitchDeg, travelDist;
        final long startTick;
        final float durationTicks;

        TwinMoonCrossWaves(Vec3 origin, float yawDeg, float pitchDeg, float travelDist, long startTick) {
            this.origin = origin;
            this.yawDeg = yawDeg;
            this.pitchDeg = Mth.clamp(pitchDeg, -40.0F, 40.0F);
            this.travelDist = Mth.clamp(travelDist, 4.0F, 18.0F);
            this.startTick = startTick;
            this.durationTicks = 13.0F;
        }
    }

    private static final class LunarSpark {
        final double ox, oy, oz;
        final float vx, vy, vz, size;
        final int r, g, b;
        final long startTick;
        final float durationTicks;
        final boolean ambientStar;

        LunarSpark(double ox, double oy, double oz, float vx, float vy, float vz, float size,
                   int r, int g, int b, long startTick, float durationTicks, boolean ambientStar) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.size = size; this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.ambientStar = ambientStar;
        }
    }

    /** 6–8 vệt đâm màu bạc/xanh ngọc ngẫu nhiên trong vùng hình nón 2.5 blocks cho **Thousand Cuts Flurry**! */
    private static final class FlurryConeVfx {
        final int ownerId;
        final float yawDeg;
        final long startTick;
        final float durationTicks;
        final float[] offX = new float[8];
        final float[] offY = new float[8];
        final float[] delay = new float[8];

        FlurryConeVfx(int ownerId, float yawDeg, long startTick) {
            this.ownerId = ownerId;
            this.yawDeg = yawDeg;
            this.startTick = startTick;
            this.durationTicks = 13.0F;
            RandomSource rng = RandomSource.create(startTick * 31L + ownerId);
            for (int i = 0; i < 8; i++) {
                this.offX[i] = (rng.nextFloat() - 0.5F) * 1.15F;
                this.offY[i] = (rng.nextFloat() - 0.45F) * 0.85F;
                this.delay[i] = i * 0.085F;
            }
        }
    }

    /** Thực thể đại đao Twin Moon xoay tròn 3D bay ra 7 blocks rồi quay về tay ở 0.75s (**Boomerang Crescent Throw**)! */
    private static final class BoomerangBladeVfx {
        final int ownerId;
        final Vec3 origin;
        final Vec3 apex;
        final float yawDeg;
        final long startTick;
        final float durationTicks;

        BoomerangBladeVfx(int ownerId, Vec3 origin, float yawDeg, float pitchDeg, float dist, long startTick) {
            this.ownerId = ownerId;
            this.origin = origin;
            this.yawDeg = yawDeg;
            Vec3 look = Vec3.directionFromRotation(Mth.clamp(pitchDeg, -25.0F, 25.0F), yawDeg).normalize();
            this.apex = origin.add(look.scale(Mth.clamp(dist, 2.0F, 9.0F)));
            this.startTick = startTick;
            this.durationTicks = 12.0F; // 0.15s..0.75s = 12 ticks (0.60s bay đi & về chính xác!)
        }
    }

    private static final List<SlashEffect> SLASHES = new ArrayList<>();
    private static final List<FusionShockwave> SHOCKWAVES = new ArrayList<>();
    private static final List<SpinningDiscVfx> DISCS = new ArrayList<>();
    private static final List<CrescentSlamRing> SLAM_RINGS = new ArrayList<>();
    private static final List<VortexDashTunnel> TUNNELS = new ArrayList<>();
    private static final List<TwinMoonCrossWaves> CROSS_WAVES = new ArrayList<>();
    private static final List<FlurryConeVfx> FLURRIES = new ArrayList<>();
    private static final List<BoomerangBladeVfx> BOOMERANGS = new ArrayList<>();
    private static final List<LunarSpark> SPARKS = new ArrayList<>();

    private TogetsuVfxRenderer() {}

    public static void clear() {
        SLASHES.clear();
        SHOCKWAVES.clear();
        DISCS.clear();
        SLAM_RINGS.clear();
        TUNNELS.clear();
        CROSS_WAVES.clear();
        FLURRIES.clear();
        BOOMERANGS.clear();
        SPARKS.clear();
    }

    public static void spawnSlashTrail(int attackerId, Vec3 anchor, float yawDeg, float pitchDeg,
                                       TogetsuMoveType move, float animDurTicks, long clientTick) {
        if (!WeaponsConfig.get().enableSlashRibbon || !WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        for (int i = SLASHES.size() - 1; i >= 0; i--) {
            SlashEffect ex = SLASHES.get(i);
            if (ex.attackerId == attackerId && (clientTick - ex.startTick) <= 3L && ex.move == move) {
                return;
            }
        }
        List<ArcStrip> strips = buildStrips(move);
        if (strips.isEmpty()) return;
        if (SLASHES.size() >= 28) SLASHES.remove(0);
        float trailDur = Mth.clamp(animDurTicks * 0.92F, 5.0F, 11.0F);
        SLASHES.add(new SlashEffect(attackerId, move, anchor, yawDeg, pitchDeg, clientTick, trailDur, strips));
    }

    public static void spawnFusionShockwave(Vec3 pos, boolean fusing, long clientTick) {
        if (SHOCKWAVES.size() >= 12) SHOCKWAVES.remove(0);
        SHOCKWAVES.add(new FusionShockwave(pos, fusing, clientTick));
        spawnSilverSparkBurst(pos, clientTick);
    }

    public static void spawnPropellerBuzzsaw(int ownerId, float durTicks, long clientTick) {
        if (DISCS.size() >= 10) DISCS.remove(0);
        DISCS.add(new SpinningDiscVfx(ownerId, false, durTicks, clientTick));
    }

    public static void spawnVortexSpinShield(int ownerId, float durTicks, long clientTick) {
        if (DISCS.size() >= 10) DISCS.remove(0);
        DISCS.add(new SpinningDiscVfx(ownerId, true, durTicks, clientTick));
    }

    public static void spawnCrescentSlamRing(Vec3 pos, float yawDeg, float radius, long clientTick) {
        if (SLAM_RINGS.size() >= 10) SLAM_RINGS.remove(0);
        SLAM_RINGS.add(new CrescentSlamRing(pos, yawDeg, radius, clientTick));
        spawnSilverSparkBurst(pos.add(0.0, 0.35, 0.0), clientTick);
    }

    public static void spawnVortexDashTunnel(Vec3 origin, float yawDeg, float length, long clientTick) {
        if (TUNNELS.size() >= 8) TUNNELS.remove(0);
        TUNNELS.add(new VortexDashTunnel(origin, yawDeg, length, clientTick));
    }

    /** Vệt gió trắng mờ dưới chân và quanh lưỡi kiếm cho Pose 4 — **Gale Deflect Step** (`1.2` blocks)! */
    public static void spawnGaleStepWindTrails(Vec3 origin, float yawDeg, float sideSign, long clientTick) {
        float dirYaw = yawDeg + (sideSign < 0.0F ? -62.0F : 62.0F);
        if (TUNNELS.size() >= 8) TUNNELS.remove(0);
        TUNNELS.add(new VortexDashTunnel(origin.add(0.0, -0.35, 0.0), dirYaw, 1.8F, clientTick));
        spawnSilverSparkBurst(origin, clientTick);
    }

    public static void spawnTwinMoonCrossWaves(Vec3 origin, float yawDeg, float pitchDeg, float dist, long clientTick) {
        if (CROSS_WAVES.size() >= 8) CROSS_WAVES.remove(0);
        CROSS_WAVES.add(new TwinMoonCrossWaves(origin, yawDeg, pitchDeg, dist, clientTick));
        spawnSilverSparkBurst(origin, clientTick);
    }

    public static void spawnFlurryConeStreaks(int ownerId, Vec3 pos, float yawDeg, long clientTick) {
        if (FLURRIES.size() >= 8) FLURRIES.remove(0);
        FLURRIES.add(new FlurryConeVfx(ownerId, yawDeg, clientTick));
        spawnSilverSparkBurst(pos, clientTick);
    }

    public static void spawnBoomerangTwinMoon(int ownerId, Vec3 origin, float yawDeg, float pitchDeg, float dist, long clientTick) {
        if (BOOMERANGS.size() >= 8) BOOMERANGS.remove(0);
        BOOMERANGS.add(new BoomerangBladeVfx(ownerId, origin, yawDeg, pitchDeg, dist, clientTick));
    }

    public static void spawnBladeSparkle(Vec3 pos, int rgb, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        Minecraft mc = Minecraft.getInstance();
        RandomSource rng = mc.level != null ? mc.level.random : RandomSource.create();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        if (SPARKS.size() >= 160) SPARKS.remove(0);
        SPARKS.add(new LunarSpark(pos.x, pos.y, pos.z,
                (rng.nextFloat() - 0.5F) * 0.014F, 0.018F + rng.nextFloat() * 0.016F, (rng.nextFloat() - 0.5F) * 0.014F,
                0.044F + rng.nextFloat() * 0.022F, r, g, b, clientTick, 10.5F, true));
    }

    public static void spawnSilverSparkBurst(Vec3 pos, long clientTick) {
        Minecraft mc = Minecraft.getInstance();
        RandomSource rng = mc.level != null ? mc.level.random : RandomSource.create();
        for (int i = 0; i < 16; i++) {
            double th = (Math.PI * 2.0 * i) / 16.0 + (rng.nextDouble() - 0.5) * 0.25;
            double ph = (rng.nextDouble() - 0.25) * Math.PI * 0.7;
            float spd = 0.34F + rng.nextFloat() * 0.38F;
            boolean cyan = (i % 3 == 0);
            if (SPARKS.size() >= 160) SPARKS.remove(0);
            SPARKS.add(new LunarSpark(pos.x, pos.y, pos.z,
                    (float) (Math.cos(th) * Math.cos(ph) * spd),
                    (float) (Math.sin(ph) * spd + 0.12),
                    (float) (Math.sin(th) * Math.cos(ph) * spd),
                    0.10F + rng.nextFloat() * 0.06F,
                    cyan ? 130 : 250, cyan ? 235 : 252, 255, clientTick, 7.0F, false));
        }
    }

    private static List<ArcStrip> buildStrips(TogetsuMoveType move) {
        List<ArcStrip> list = new ArrayList<>(2);
        switch (move) {
            case DUAL_1 -> list.add(new ArcStrip(26, -80.0F, 80.0F, 0.58F, 1.82F, 0.58F, -0.44F, 0.10F, 0.10F, 0.42F, LunarPalette.WANING_BLACK));
            case DUAL_2 -> list.add(new ArcStrip(26, 82.0F, -82.0F, 0.58F, 1.82F, -0.48F, 0.62F, 0.12F, 0.10F, 0.42F, LunarPalette.SILVER_CYAN));
            case DUAL_3 -> {
                // Xoay tròn 360° tạo 2 vòng cung ánh sáng bạc/xanh nhạt song song quanh người!
                list.add(new ArcStrip(40, -180.0F, 180.0F, 0.72F, 2.05F, 0.12F, 0.12F, 0.0F, 0.04F, 0.68F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(40, 0.0F, 360.0F, 0.64F, 1.92F, -0.10F, -0.10F, 0.0F, 0.08F, 0.68F, LunarPalette.WAXING_WHITE));
            }
            case DUAL_4 -> {
                // Đâm liên hoàn 2 nhịp: 2 vệt chớp hẹp sắc nhọn nối tiếp!
                list.add(new ArcStrip(20, -26.0F, 26.0F, 0.50F, 2.18F, 0.08F, 0.02F, 0.05F, 0.04F, 0.34F, LunarPalette.WANING_BLACK));
                list.add(new ArcStrip(20, 26.0F, -26.0F, 0.50F, 2.22F, -0.04F, 0.06F, 0.05F, 0.40F, 0.36F, LunarPalette.SILVER_CYAN));
            }
            case DUAL_5 -> {
                // Bật nhảy chém chữ X khổng lồ trước ngực!
                list.add(new ArcStrip(32, -84.0F, 84.0F, 0.60F, 2.15F, 0.92F, -0.68F, 0.16F, 0.30F, 0.34F, LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(32, 84.0F, -84.0F, 0.60F, 2.15F, 0.92F, -0.68F, 0.16F, 0.32F, 0.34F, LunarPalette.SILVER_CYAN));
            }
            case FUSED_1 -> {
                list.add(new ArcStrip(34, -92.0F, 92.0F, 0.72F, 2.48F, 0.16F, -0.12F, 0.08F, 0.14F, 0.44F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(34, -92.0F, 92.0F, 0.86F, 2.58F, 0.08F, -0.20F, 0.06F, 0.16F, 0.46F, LunarPalette.WANING_BLACK));
            }
            case FUSED_2 -> {
                list.add(new ArcStrip(34, 92.0F, -92.0F, 0.72F, 2.50F, -0.58F, 0.78F, 0.14F, 0.14F, 0.44F, LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(34, 92.0F, -92.0F, 0.86F, 2.60F, -0.64F, 0.70F, 0.10F, 0.16F, 0.46F, LunarPalette.SILVER_CYAN));
            }
            case FUSED_4 -> {
                // Bổ dọc trăng khuyết uy lực từ trên không xuống mặt đất!
                list.add(new ArcStrip(32, -28.0F, 28.0F, 0.65F, 2.55F, 1.55F, -1.05F, 0.25F, 0.50F, 0.28F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(32, -28.0F, 28.0F, 0.78F, 2.65F, 1.48F, -1.10F, 0.22F, 0.52F, 0.30F, LunarPalette.WAXING_WHITE));
            }
            case DUAL_GUARD_PARRY -> {
                // Pose 3 — Twin Riposte Parry: Gạt trái mở góc xanh bạc + vệt đâm thẳng chí mạng tay phải!
                list.add(new ArcStrip(24, 15.0F, -92.0F, 0.52F, 1.85F, 0.10F, 0.28F, 0.14F, 0.16F, 0.36F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(20, -20.0F, 20.0F, 0.48F, 2.30F, 0.04F, 0.08F, 0.04F, 0.50F, 0.34F, LunarPalette.WAXING_WHITE));
            }
            case DUAL_WALTZ -> {
                // Đòn A trượt chém mắt cá chân + Đòn B bật lộn móc ngược lên trời!
                list.add(new ArcStrip(30, -105.0F, 105.0F, 0.65F, 2.05F, -0.68F, -0.68F, 0.04F, 0.04F, 0.38F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(28, -42.0F, 42.0F, 0.58F, 2.05F, -0.70F, 1.25F, 0.28F, 0.48F, 0.36F, LunarPalette.WAXING_WHITE));
            }
            case DUAL_BACKSTAB -> {
                list.add(new ArcStrip(26, -75.0F, 75.0F, 0.52F, 2.05F, 0.68F, -0.52F, 0.12F, 0.20F, 0.38F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(26, 75.0F, -75.0F, 0.52F, 2.05F, 0.68F, -0.52F, 0.12F, 0.22F, 0.38F, LunarPalette.WAXING_WHITE));
            }
            case DUAL_AIR_1 -> {
                list.add(new ArcStrip(26, -80.0F, 80.0F, 0.56F, 1.95F, 0.48F, -0.42F, 0.10F, 0.06F, 0.48F, LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(26, 80.0F, -80.0F, 0.56F, 1.95F, 0.48F, -0.42F, 0.10F, 0.08F, 0.48F, LunarPalette.SILVER_CYAN));
            }
            case DUAL_AIR_2 -> {
                list.add(new ArcStrip(40, -180.0F, 180.0F, 0.68F, 2.05F, 0.12F, 0.12F, 0.0F, 0.04F, 0.72F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(40, 0.0F, 360.0F, 0.62F, 1.95F, -0.14F, -0.14F, 0.0F, 0.08F, 0.72F, LunarPalette.WAXING_WHITE));
            }
            case FUSED_BOOMERANG -> {
                // Nhát chém ngang 360° cực rộng sau khi bắt đại đao ở mốc 0.75s!
                list.add(new ArcStrip(42, -180.0F, 180.0F, 0.85F, 2.75F, 0.08F, -0.08F, 0.05F, 0.72F, 0.24F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(42, 0.0F, 360.0F, 0.96F, 2.85F, 0.02F, -0.14F, 0.04F, 0.74F, 0.24F, LunarPalette.WAXING_WHITE));
            }
            case FUSED_LAUNCHER -> {
                list.add(new ArcStrip(34, -36.0F, 36.0F, 0.72F, 2.55F, -0.95F, 1.65F, 0.34F, 0.34F, 0.44F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(34, -36.0F, 36.0F, 0.84F, 2.68F, -1.00F, 1.60F, 0.30F, 0.36F, 0.46F, LunarPalette.WAXING_WHITE));
            }
            case FUSED_AIR_1 -> {
                list.add(new ArcStrip(32, -96.0F, 96.0F, 0.74F, 2.52F, 0.14F, -0.14F, 0.08F, 0.04F, 0.38F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(32, 96.0F, -96.0F, 0.74F, 2.52F, -0.16F, 0.22F, 0.08F, 0.42F, 0.40F, LunarPalette.WAXING_WHITE));
            }
            case FUSED_AIR_2 -> {
                list.add(new ArcStrip(38, -28.0F, 28.0F, 0.72F, 2.65F, 1.65F, -1.35F, 0.45F, 0.08F, 0.68F, LunarPalette.SILVER_CYAN));
                list.add(new ArcStrip(38, -24.0F, 24.0F, 0.86F, 2.75F, -1.30F, 1.65F, -0.35F, 0.22F, 0.65F, LunarPalette.WAXING_WHITE));
            }
            default -> {}
        }
        return list;
    }

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        if (SLASHES.isEmpty() && SHOCKWAVES.isEmpty() && DISCS.isEmpty()
                && SLAM_RINGS.isEmpty() && TUNNELS.isEmpty() && CROSS_WAVES.isEmpty()
                && FLURRIES.isEmpty() && BOOMERANGS.isEmpty() && SPARKS.isEmpty()) {
            return;
        }
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        ClientLevel level = context.world();
        if (poseStack == null || consumers == null || level == null) return;

        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        float nowF = clientTick + partialTick;
        Camera camera = context.camera();
        Vec3 camPos = camera.getPosition();
        Minecraft mc = Minecraft.getInstance();
        int localId = mc.player != null ? mc.player.getId() : -1;
        boolean firstPerson = !camera.isDetached();

        SLASHES.removeIf(s -> Math.max(0.0F, nowF - s.startTick) >= s.durationTicks);
        SHOCKWAVES.removeIf(sw -> Math.max(0.0F, nowF - sw.startTick) >= sw.durationTicks);
        DISCS.removeIf(d -> Math.max(0.0F, nowF - d.startTick) >= d.durationTicks);
        SLAM_RINGS.removeIf(sr -> Math.max(0.0F, nowF - sr.startTick) >= sr.durationTicks);
        TUNNELS.removeIf(t -> Math.max(0.0F, nowF - t.startTick) >= t.durationTicks);
        CROSS_WAVES.removeIf(cw -> Math.max(0.0F, nowF - cw.startTick) >= cw.durationTicks);
        FLURRIES.removeIf(fl -> Math.max(0.0F, nowF - fl.startTick) >= fl.durationTicks);
        BOOMERANGS.removeIf(bm -> Math.max(0.0F, nowF - bm.startTick) >= bm.durationTicks);
        SPARKS.removeIf(sp -> Math.max(0.0F, nowF - sp.startTick) >= sp.durationTicks);

        boolean hasQuads = !SLASHES.isEmpty() || !SHOCKWAVES.isEmpty() || !DISCS.isEmpty()
                || !SLAM_RINGS.isEmpty() || !TUNNELS.isEmpty() || !CROSS_WAVES.isEmpty()
                || !FLURRIES.isEmpty() || !BOOMERANGS.isEmpty();

        if (hasQuads) {
            VertexConsumer bodyVc = consumers.getBuffer(LunarRenderTypes.BODY);
            renderPass(poseStack, bodyVc, false, level, camPos, nowF, partialTick, localId, firstPerson);
            VertexConsumer glowVc = consumers.getBuffer(LunarRenderTypes.GLOW);
            renderPass(poseStack, glowVc, true, level, camPos, nowF, partialTick, localId, firstPerson);
        }

        if (!SPARKS.isEmpty()) {
            VertexConsumer sparkVc = consumers.getBuffer(LunarRenderTypes.SPARK);
            for (LunarSpark sp : SPARKS) {
                float t = Mth.clamp(Math.max(0.0F, nowF - sp.startTick) / sp.durationTicks, 0.0F, 1.0F);
                renderSpark(poseStack, sparkVc, camera, camPos, sp, t);
            }
        }
    }

    private static void renderPass(PoseStack poseStack, VertexConsumer vc, boolean glowPass,
                                   ClientLevel level, Vec3 camPos, float nowF, float partialTick,
                                   int localId, boolean firstPerson) {
        // 1. Vệt chém combo Song Kiếm & Đại Đao
        for (SlashEffect tr : SLASHES) {
            float progress = Mth.clamp(Math.max(0.0F, nowF - tr.startTick) / tr.durationTicks, 0.0F, 1.0F);
            double wx = tr.ax, wy = tr.ay, wz = tr.az;
            Entity ent = level.getEntity(tr.attackerId);
            if (ent != null && ent.isAlive()) {
                Vec3 ep = ent.getPosition(partialTick);
                wx = ep.x; wy = ep.y + ent.getEyeHeight() - 0.35; wz = ep.z;
            }
            boolean localFp = firstPerson && tr.attackerId == localId;
            boolean spin360 = (tr.move == TogetsuMoveType.DUAL_3);
            float scale = localFp ? 0.80F : 1.00F;
            float fade = progress < 0.10F ? (progress / 0.10F)
                    : (1.0F - Mth.clamp((progress - 0.55F) / 0.45F, 0.0F, 1.0F));
            fade = fade * fade * (3.0F - 2.0F * fade);
            if (fade <= 0.01F) continue;

            float alignedPitch = spin360 ? 0.0F : Mth.clamp(tr.pitchDeg * 0.70F, -45.0F, 45.0F);
            poseStack.pushPose();
            poseStack.translate(wx - camPos.x, wy - camPos.y, wz - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-tr.yawDeg));
            if (Math.abs(alignedPitch) > 0.05F) {
                poseStack.mulPose(Axis.XP.rotationDegrees(alignedPitch));
            }
            if (!spin360) {
                poseStack.translate(0.0, localFp ? -0.10 : 0.0, localFp ? 0.42 : 0.30);
            }
            poseStack.scale(scale, scale, scale);
            for (ArcStrip strip : tr.strips) {
                drawStrip(poseStack.last(), vc, glowPass, strip, progress, fade);
            }
            poseStack.popPose();
        }

        // 2. Tia sáng hợp thể / tách kiếm
        for (FusionShockwave sw : SHOCKWAVES) {
            float p = Mth.clamp(Math.max(0.0F, nowF - sw.startTick) / sw.durationTicks, 0.0F, 1.0F);
            float ease = DualBladeAnimState.easeOutQuart(p);
            float fade = (1.0F - p) * (1.0F - p);
            if (fade <= 0.01F) continue;
            float rOuter = Mth.lerp(ease, 0.45F, sw.fusing ? 3.4F : 2.2F);
            poseStack.pushPose();
            poseStack.translate(sw.x - camPos.x, sw.y - camPos.y, sw.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(p * (sw.fusing ? 240.0F : -180.0F)));
            drawLunarRing(poseStack.last(), vc, glowPass, rOuter * 0.58F, rOuter, 0.0F, fade, LunarPalette.SILVER_CYAN);
            poseStack.mulPose(Axis.XP.rotationDegrees(32.0F));
            drawLunarRing(poseStack.last(), vc, glowPass, rOuter * 0.52F, rOuter * 0.88F, 0.14F, fade, LunarPalette.WAXING_WHITE);
            poseStack.popPose();
        }

        // 3. Đĩa ánh sáng cánh quạt xoay siêu tốc (Propeller Whirlwind 720° & Crescent Vortex Deflect Shield!)
        for (SpinningDiscVfx disc : DISCS) {
            Entity ent = level.getEntity(disc.ownerId);
            if (ent == null || !ent.isAlive()) continue;
            float p = Mth.clamp(Math.max(0.0F, nowF - disc.startTick) / disc.durationTicks, 0.0F, 1.0F);
            float fade = p < 0.08F ? (p / 0.08F) : (p > 0.85F ? (1.0F - (p - 0.85F) / 0.15F) : 1.0F);
            if (fade <= 0.01F) continue;
            Vec3 ep = ent.getPosition(partialTick);
            float yaw = ent.getViewYRot(partialTick);
            Vec3 fwd = Vec3.directionFromRotation(0.0F, yaw).normalize();
            Vec3 center = ep.add(fwd.scale(disc.shieldStyle ? 1.18 : 1.32)).add(0.0, 1.05, 0.0);
            float rOuter = disc.shieldStyle ? 1.65F : 1.45F;
            float spinDeg = (nowF - disc.startTick) * (disc.shieldStyle ? 120.0F : 95.0F);

            poseStack.pushPose();
            poseStack.translate(center.x - camPos.x, center.y - camPos.y, center.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F)); // Đĩa đứng dọc ngay trước ngực chắn toàn bộ phía trước!
            poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
            drawLunarRing(poseStack.last(), vc, glowPass, rOuter * 0.45F, rOuter, 0.0F, fade * 0.92F, LunarPalette.SILVER_CYAN);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            drawLunarRing(poseStack.last(), vc, glowPass, rOuter * 0.72F, rOuter * 1.08F, 0.02F, fade * 0.78F, LunarPalette.WAXING_WHITE);
            poseStack.popPose();
        }

        // 4. Sóng ánh sáng hình trăng khuyết cắm đất (`FUSED_4 Crescent Moon Slam`)
        for (CrescentSlamRing sr : SLAM_RINGS) {
            float p = Mth.clamp(Math.max(0.0F, nowF - sr.startTick) / sr.durationTicks, 0.0F, 1.0F);
            float ease = DualBladeAnimState.easeOutQuart(p);
            float fade = (1.0F - p) * (1.0F - p);
            if (fade <= 0.01F) continue;
            float rOuter = Mth.lerp(ease, 0.70F, sr.maxRadius);
            poseStack.pushPose();
            poseStack.translate(sr.x - camPos.x, sr.y - camPos.y, sr.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-sr.yawDeg));
            drawLunarRing(poseStack.last(), vc, glowPass, rOuter * 0.54F, rOuter, 0.08F, fade, LunarPalette.SILVER_CYAN);
            drawLunarRing(poseStack.last(), vc, glowPass, rOuter * 0.76F, rOuter * 1.06F, 0.16F, fade * 0.85F, LunarPalette.WAXING_WHITE);
            poseStack.popPose();
        }

        // 5. Ống gió xoáy hình trụ & vệt trăng khuyết kép (`CRESCENT_VORTEX` Giai đoạn 2 — Vortex Dash 3.5 blocks)
        for (VortexDashTunnel tun : TUNNELS) {
            float p = Mth.clamp(Math.max(0.0F, nowF - tun.startTick) / tun.durationTicks, 0.0F, 1.0F);
            float fade = p < 0.12F ? (p / 0.12F) : (1.0F - (p - 0.12F) / 0.88F);
            if (fade <= 0.01F) continue;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, tun.yawDeg).normalize();
            for (int r = 0; r < 4; r++) {
                double dist = (r + 0.5) * (tun.length / 4.0);
                Vec3 rp = tun.origin.add(fwd.scale(dist));
                float rad = 1.15F + p * 0.55F + r * 0.08F;
                poseStack.pushPose();
                poseStack.translate(rp.x - camPos.x, rp.y - camPos.y, rp.z - camPos.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(-tun.yawDeg));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(p * 420.0F + r * 72.0F));
                drawLunarRing(poseStack.last(), vc, glowPass, rad * 0.68F, rad, 0.0F, fade * 0.80F,
                        (r % 2 == 0) ? LunarPalette.SILVER_CYAN : LunarPalette.WAXING_WHITE);
                poseStack.popPose();
            }
        }

        // 6. Cặp kiếm khí Trăng Khuyết Kép giao nhau hình chữ X (`CRESCENT_VORTEX` Giai đoạn 3 — Twin Moon Cross Slash!)
        for (TwinMoonCrossWaves cw : CROSS_WAVES) {
            float p = Mth.clamp(Math.max(0.0F, nowF - cw.startTick) / cw.durationTicks, 0.0F, 1.0F);
            float travel = DualBladeAnimState.easeOutCubic(Math.min(1.0F, p / 0.88F));
            float fade = p < 0.08F ? (p / 0.08F) : (1.0F - Mth.clamp((p - 0.68F) / 0.32F, 0.0F, 1.0F));
            if (fade <= 0.01F) continue;

            Vec3 fwd = Vec3.directionFromRotation(cw.pitchDeg, cw.yawDeg).normalize();
            Vec3 headPos = cw.origin.add(fwd.scale(1.1 + travel * (cw.travelDist - 1.1)));
            float sc = 0.88F + 0.45F * Mth.sin(Math.min(1.0F, p * 1.4F) * Mth.PI * 0.5F);

            poseStack.pushPose();
            poseStack.translate(headPos.x - camPos.x, headPos.y - camPos.y, headPos.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-cw.yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(cw.pitchDeg));
            poseStack.scale(sc, sc, sc);

            // Cánh chữ X thứ 1 (+42° — Trăng Khuyết Xanh Ngọc)
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(42.0F));
            drawCrescentBladeWave(poseStack.last(), vc, glowPass, fade, LunarPalette.SILVER_CYAN);
            poseStack.popPose();

            // Cánh chữ X thứ 2 (-42° — Trăng Non Trắng Bạc)
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(-42.0F));
            drawCrescentBladeWave(poseStack.last(), vc, glowPass, fade, LunarPalette.WAXING_WHITE);
            poseStack.popPose();

            poseStack.popPose();
        }

        // 7. 8 vệt đâm màu bạc/xanh ngọc ngẫu nhiên trong vùng hình nón 2.5 blocks (**Thousand Cuts Flurry**)!
        for (FlurryConeVfx fl : FLURRIES) {
            Entity ent = level.getEntity(fl.ownerId);
            if (ent == null || !ent.isAlive()) continue;
            float p = Mth.clamp(Math.max(0.0F, nowF - fl.startTick) / fl.durationTicks, 0.0F, 1.0F);
            Vec3 ep = ent.getPosition(partialTick).add(0.0, ent.getEyeHeight() - 0.35, 0.0);
            float yaw = ent.getViewYRot(partialTick);
            poseStack.pushPose();
            poseStack.translate(ep.x - camPos.x, ep.y - camPos.y, ep.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            for (int i = 0; i < 8; i++) {
                float u = Mth.clamp((p - fl.delay[i]) / 0.28F, 0.0F, 1.0F);
                if (u <= 0.02F || u >= 0.98F) continue;
                float fade = Mth.sin(u * Mth.PI);
                float len = 0.75F + u * 1.85F;
                float w = 0.09F * fade;
                LunarPalette pal = (i % 2 == 0) ? LunarPalette.SILVER_CYAN : LunarPalette.WAXING_WHITE;
                int r = glowPass ? pal.coreR : pal.midR;
                int g = glowPass ? pal.coreG : pal.midG;
                int b = glowPass ? pal.coreB : pal.midB;
                int a = Mth.clamp(Math.round(fade * (glowPass ? 245.0F : 210.0F)), 0, 255);
                float ox = fl.offX[i];
                float oy = fl.offY[i];
                PoseStack.Pose mat = poseStack.last();
                emitQuad(vc, mat,
                        ox - w, oy, 0.45F, 0.0F, 0.0F, r, g, b, a / 3,
                        ox + w, oy, 0.45F, 1.0F, 0.0F, r, g, b, a / 3,
                        ox + w * 0.25F, oy, 0.45F + len, 1.0F, 1.0F, r, g, b, a,
                        ox - w * 0.25F, oy, 0.45F + len, 0.0F, 1.0F, r, g, b, a);
                emitQuad(vc, mat,
                        ox, oy - w, 0.45F, 0.0F, 0.0F, r, g, b, a / 3,
                        ox, oy + w, 0.45F, 1.0F, 0.0F, r, g, b, a / 3,
                        ox, oy + w * 0.25F, 0.45F + len, 1.0F, 1.0F, r, g, b, a,
                        ox, oy - w * 0.25F, 0.45F + len, 0.0F, 1.0F, r, g, b, a);
            }
            poseStack.popPose();
        }

        // 8. Thực thể đại đao Twin Moon xoay tròn 3D bay thẳng 7 blocks rồi quay về tay (**Boomerang Crescent Throw**)!
        for (BoomerangBladeVfx bm : BOOMERANGS) {
            float p = Mth.clamp(Math.max(0.0F, nowF - bm.startTick) / bm.durationTicks, 0.0F, 1.0F);
            Vec3 curPos;
            if (p <= 0.5F) {
                float outT = p / 0.5F;
                curPos = bm.origin.lerp(bm.apex, 1.0F - (1.0F - outT) * (1.0F - outT));
            } else {
                float retT = (p - 0.5F) / 0.5F;
                Entity owner = level.getEntity(bm.ownerId);
                Vec3 handNow = (owner != null && owner.isAlive())
                        ? owner.getPosition(partialTick).add(0.0, owner.getBbHeight() * 0.62, 0.0)
                        : bm.origin;
                curPos = bm.apex.lerp(handNow, retT * retT);
            }
            float spinDeg = (nowF - bm.startTick) * 145.0F;
            poseStack.pushPose();
            poseStack.translate(curPos.x - camPos.x, curPos.y - camPos.y, curPos.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-bm.yawDeg + spinDeg));
            drawLunarRing(poseStack.last(), vc, glowPass, 0.85F, 1.72F, 0.02F, 0.96F, LunarPalette.SILVER_CYAN);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            drawLunarRing(poseStack.last(), vc, glowPass, 0.55F, 1.55F, 0.04F, 0.92F, LunarPalette.WAXING_WHITE);
            drawCrescentBladeWave(poseStack.last(), vc, glowPass, 0.88F, LunarPalette.SILVER_CYAN);
            poseStack.popPose();
        }
    }

    private static void drawStrip(PoseStack.Pose pose, VertexConsumer vc, boolean glowPass,
                                  ArcStrip strip, float progress, float fade) {
        float head = Mth.clamp((progress - strip.delayFrac) / Math.max(0.08F, strip.sweepFrac), 0.0F, 1.0F);
        if (head <= 0.02F) return;
        int maxSeg = Math.max(1, Math.min(strip.count - 1, Math.round(head * (strip.count - 1))));
        LunarPalette pal = strip.palette;

        for (int i = 0; i < maxSeg; i++) {
            float u0 = i / (float) (strip.count - 1);
            float u1 = (i + 1) / (float) (strip.count - 1);
            float w0 = Mth.sin(u0 * Mth.PI);
            float w1 = Mth.sin(u1 * Mth.PI);
            float alpha0 = Mth.clamp(fade * (0.18F + 0.82F * w0), 0.0F, 1.0F);
            float alpha1 = Mth.clamp(fade * (0.18F + 0.82F * w1), 0.0F, 1.0F);

            int rB = glowPass ? pal.midR : pal.tailR;
            int gB = glowPass ? pal.midG : pal.tailG;
            int bB = glowPass ? pal.midB : pal.tailB;
            int rT = glowPass ? pal.coreR : pal.midR;
            int gT = glowPass ? pal.coreG : pal.midG;
            int bT = glowPass ? pal.coreB : pal.midB;
            int aB0 = Mth.clamp(Math.round(alpha0 * (glowPass ? 165.0F : 130.0F)), 0, 255);
            int aB1 = Mth.clamp(Math.round(alpha1 * (glowPass ? 165.0F : 130.0F)), 0, 255);
            int aT0 = Mth.clamp(Math.round(alpha0 * (glowPass ? 245.0F : 225.0F)), 0, 255);
            int aT1 = Mth.clamp(Math.round(alpha1 * (glowPass ? 245.0F : 225.0F)), 0, 255);

            emitQuad(vc, pose,
                    strip.bx[i], strip.by[i], strip.bz[i], u0, 0.06F, rB, gB, bB, aB0,
                    strip.bx[i + 1], strip.by[i + 1], strip.bz[i + 1], u1, 0.06F, rB, gB, bB, aB1,
                    strip.tx[i + 1], strip.ty[i + 1], strip.tz[i + 1], u1, 0.94F, rT, gT, bT, aT1,
                    strip.tx[i], strip.ty[i], strip.tz[i], u0, 0.94F, rT, gT, bT, aT0);
        }
    }

    private static void drawLunarRing(PoseStack.Pose pose, VertexConsumer vc, boolean glowPass,
                                      float rInner, float rOuter, float yOff, float fade, LunarPalette pal) {
        int segs = 28;
        int rB = glowPass ? pal.midR : pal.tailR;
        int gB = glowPass ? pal.midG : pal.tailG;
        int bB = glowPass ? pal.midB : pal.tailB;
        int rT = glowPass ? pal.coreR : pal.midR;
        int gT = glowPass ? pal.coreG : pal.midG;
        int bT = glowPass ? pal.coreB : pal.midB;
        int aIn = Mth.clamp(Math.round(fade * (glowPass ? 130.0F : 110.0F)), 0, 255);
        int aOut = Mth.clamp(Math.round(fade * (glowPass ? 245.0F : 220.0F)), 0, 255);

        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = u0 * Mth.TWO_PI;
            float a1 = u1 * Mth.TWO_PI;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            emitQuad(vc, pose,
                    c0 * rInner, yOff, s0 * rInner, u0, 0.08F, rB, gB, bB, aIn,
                    c1 * rInner, yOff, s1 * rInner, u1, 0.08F, rB, gB, bB, aIn,
                    c1 * rOuter, yOff, s1 * rOuter, u1, 0.92F, rT, gT, bT, aOut,
                    c0 * rOuter, yOff, s0 * rOuter, u0, 0.92F, rT, gT, bT, aOut);
        }
    }

    private static void drawCrescentBladeWave(PoseStack.Pose pose, VertexConsumer vc, boolean glowPass,
                                              float fade, LunarPalette pal) {
        int segs = 22;
        float halfSpan = 2.55F;
        float depth = 1.65F;
        int rB = glowPass ? pal.midR : pal.tailR;
        int gB = glowPass ? pal.midG : pal.tailG;
        int bB = glowPass ? pal.midB : pal.tailB;
        int rT = glowPass ? pal.coreR : pal.midR;
        int gT = glowPass ? pal.coreG : pal.midG;
        int bT = glowPass ? pal.coreB : pal.midB;

        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float s0 = Mth.sin(u0 * Mth.PI);
            float s1 = Mth.sin(u1 * Mth.PI);
            float x0 = Mth.lerp(u0, -halfSpan, halfSpan);
            float x1 = Mth.lerp(u1, -halfSpan, halfSpan);
            float zOut0 = s0 * depth;
            float zOut1 = s1 * depth;
            float zIn0 = zOut0 - (0.35F + 0.65F * s0);
            float zIn1 = zOut1 - (0.35F + 0.65F * s1);
            int aIn0 = Mth.clamp(Math.round(fade * s0 * (glowPass ? 120.0F : 95.0F)), 0, 255);
            int aIn1 = Mth.clamp(Math.round(fade * s1 * (glowPass ? 120.0F : 95.0F)), 0, 255);
            int aOut0 = Mth.clamp(Math.round(fade * (0.20F + 0.80F * s0) * (glowPass ? 255.0F : 230.0F)), 0, 255);
            int aOut1 = Mth.clamp(Math.round(fade * (0.20F + 0.80F * s1) * (glowPass ? 255.0F : 230.0F)), 0, 255);

            emitQuad(vc, pose,
                    x0, 0.0F, zIn0, u0, 0.06F, rB, gB, bB, aIn0,
                    x1, 0.0F, zIn1, u1, 0.06F, rB, gB, bB, aIn1,
                    x1, 0.0F, zOut1, u1, 0.94F, rT, gT, bT, aOut1,
                    x0, 0.0F, zOut0, u0, 0.94F, rT, gT, bT, aOut0);
        }
    }

    private static void renderSpark(PoseStack poseStack, VertexConsumer vc, Camera camera,
                                    Vec3 camPos, LunarSpark sp, float t) {
        float px = (float) (sp.ox + sp.vx * t * sp.durationTicks - camPos.x);
        float py = (float) (sp.oy + sp.vy * t * sp.durationTicks - camPos.y);
        float pz = (float) (sp.oz + sp.vz * t * sp.durationTicks - camPos.z);
        float fade = sp.ambientStar ? Mth.sin(t * Mth.PI) : ((1.0F - t) * (1.0F - t));
        int a = Mth.clamp(Math.round(fade * 255.0F), 0, 255);
        if (a <= 4) return;
        float sz = sp.size * (sp.ambientStar ? (0.65F + 0.55F * fade) : (1.15F - t * 0.55F));

        poseStack.pushPose();
        poseStack.translate(px, py, pz);
        poseStack.mulPose(camera.rotation());
        PoseStack.Pose pose = poseStack.last();
        emitQuad(vc, pose,
                -sz, -sz, 0.0F, 0.0F, 1.0F, sp.r, sp.g, sp.b, a,
                sz, -sz, 0.0F, 1.0F, 1.0F, sp.r, sp.g, sp.b, a,
                sz, sz, 0.0F, 1.0F, 0.0F, sp.r, sp.g, sp.b, a,
                -sz, sz, 0.0F, 0.0F, 0.0F, sp.r, sp.g, sp.b, a);
        poseStack.popPose();
    }

    private static void emitQuad(VertexConsumer vc, PoseStack.Pose pose,
                                 float x0, float y0, float z0, float u0, float v0, int r0, int g0, int b0, int a0,
                                 float x1, float y1, float z1, float u1, float v1, int r1, int g1, int b1, int a1,
                                 float x2, float y2, float z2, float u2, float v2, int r2, int g2, int b2, int a2,
                                 float x3, float y3, float z3, float u3, float v3, int r3, int g3, int b3, int a3) {
        vc.addVertex(pose, x0, y0, z0).setColor(r0, g0, b0, a0).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(r1, g1, b1, a1).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(r2, g2, b2, a2).setUv(u2, v2)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x3, y3, z3).setColor(r3, g3, b3, a3).setUv(u3, v3)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}

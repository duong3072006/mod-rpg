package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.combat.TogetsuMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Hệ thống VFX Tối Giản & Tối Ưu FPS cho **Togetsu (Trăng Non & Trăng Khuyết / Hợp Nhất Song Nguyệt)**
 * đồng bộ chuẩn chung với **Dual Knife**, **Sea Trident**, **Crimson Moon's Semblance** và **Excalibur**:
 * - **0% particle vanilla, 0% vòng vẽ thủ công 112 quad, 0% pass additive gây chói lóa / tụt FPS!**
 * - **Pass 1 (`LUNAR_SLASH`, 1 pass translucent duy nhất):** Vệt chém mờ mượt Âm–Dương (Trăng Non bạc-lam & Trăng Khuyết hắc-ngân),
 *   vệt đâm mảnh (`Pin Flurry`), sóng lưỡi liềm xoay (`Wave Slash`) và sóng Trăng Khuyết (`Crescent Vorpal`).
 * - **Pass 2 (`LUNAR_SHOCKWAVE`, 1 quad/vòng):** Sóng xung kích lan tỏa/hút tụ nhẹ mắt (`SHOCKWAVE_TEX`).
 * - **Pass 3–4 (`LUNAR_CIRCLE_OUTER` / `LUNAR_CIRCLE_INNER`, 2 quad 2D Fairy Tail):** Vòng phép thuật Nguyệt Quang 2 tầng xoay ngược chiều
 *   cho Hợp Nhất `[R]`, gồng Tuyệt Kỹ *Crescent Vorpal* và dấu ấn *Moon Mark*.
 */
public final class TogetsuVfxRenderer {
    public enum LunarPalette {
        WAXING_WHITE(138, 174, 214, 224, 240, 255, 244, 250, 255, 168),
        WANING_BLACK(14, 18, 30, 52, 68, 102, 188, 216, 248, 186),
        VORPAL_LUNAR(36, 74, 128, 132, 222, 255, 244, 252, 255, 204);

        final int tailR, tailG, tailB;
        final int midR, midG, midB;
        final int coreR, coreG, coreB;
        final int peakAlpha;

        LunarPalette(int tr, int tg, int tb, int mr, int mg, int mb, int cr, int cg, int cb, int peakAlpha) {
            this.tailR = tr;
            this.tailG = tg;
            this.tailB = tb;
            this.midR = mr;
            this.midG = mg;
            this.midB = mb;
            this.coreR = cr;
            this.coreG = cg;
            this.coreB = cb;
            this.peakAlpha = peakAlpha;
        }
    }

    private static final class LunarRenderTypes extends RenderType {
        private static final RenderType LUNAR_SLASH = RenderType.create(
                "abyssalrpg_togetsu_slash",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(DualBladeTrailRenderer.SLASH_ARC_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType LUNAR_SHOCKWAVE = RenderType.create(
                "abyssalrpg_togetsu_shockwave",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                512,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.SHOCKWAVE_TEX, true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType LUNAR_CIRCLE_OUTER = RenderType.create(
                "abyssalrpg_togetsu_circle_outer",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                512,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType LUNAR_CIRCLE_INNER = RenderType.create(
                "abyssalrpg_togetsu_circle_inner",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                512,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.MAGIC_CIRCLE_INNER_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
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
            this.bx = new float[count];
            this.by = new float[count];
            this.bz = new float[count];
            this.tx = new float[count];
            this.ty = new float[count];
            this.tz = new float[count];
            this.delayFrac = delayFrac;
            this.sweepFrac = sweepFrac;
            this.palette = palette;
            for (int i = 0; i < count; i++) {
                float u = i / (float) (count - 1);
                float ang = Mth.lerp(u, startDeg, endDeg) * Mth.DEG_TO_RAD;
                float s = Mth.sin(ang);
                float c = Mth.cos(ang);
                float yt = Mth.lerp(u, startY, endY) + Mth.sin(u * Mth.PI) * archY;
                float yb = yt * 0.45F;
                this.bx[i] = s * baseR;
                this.by[i] = yb;
                this.bz[i] = c * baseR;
                this.tx[i] = s * tipR;
                this.ty[i] = yt;
                this.tz[i] = c * tipR;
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
            this.attackerId = attackerId;
            this.move = move;
            this.ax = anchor.x;
            this.ay = anchor.y;
            this.az = anchor.z;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
            this.strips = strips;
        }
    }

    /** Vòng sóng xung kích phẳng 1-quad (`SHOCKWAVE_TEX`): lan tỏa nhẹ mắt hoặc hút tụ về tâm! */
    private static final class LunarShockwave {
        final double x, y, z;
        final float startR, endR, tiltDeg;
        final int r, g, b, peakAlpha;
        final long startTick;
        final float durationTicks;
        final boolean imploding;

        LunarShockwave(Vec3 pos, float startR, float endR, float tiltDeg,
                       int r, int g, int b, int peakAlpha, long startTick, float durationTicks, boolean imploding) {
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.startR = startR;
            this.endR = endR;
            this.tiltDeg = tiltDeg;
            this.r = r;
            this.g = g;
            this.b = b;
            this.peakAlpha = peakAlpha;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
            this.imploding = imploding;
        }
    }

    /** Vòng phép thuật 2D Nguyệt Quang phong cách Fairy Tail (2 quad xoay ngược chiều, siêu nhẹ FPS)! */
    private static final class LunarMagicCircle {
        final double x, y, z;
        final float radius;
        final float spinDegPerTick;
        final int outerR, outerG, outerB;
        final int innerR, innerG, innerB;
        final int peakAlpha;
        final boolean drawOuter;
        final long startTick;
        final float durationTicks;

        LunarMagicCircle(Vec3 pos, float radius, float spinDegPerTick,
                         int outerR, int outerG, int outerB,
                         int innerR, int innerG, int innerB,
                         int peakAlpha, boolean drawOuter, long startTick, float durationTicks) {
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.radius = radius;
            this.spinDegPerTick = spinDegPerTick;
            this.outerR = outerR;
            this.outerG = outerG;
            this.outerB = outerB;
            this.innerR = innerR;
            this.innerG = innerG;
            this.innerB = innerB;
            this.peakAlpha = peakAlpha;
            this.drawOuter = drawOuter;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    /** Luồng sóng Trăng Khuyết 3D mảnh gọn của Tuyệt Kỹ Crescent Vorpal lao xuyên 22 block! */
    private static final class CrescentVorpalWave {
        final double ox, oy, oz;
        final double fx, fy, fz;
        final float yawDeg, pitchDeg;
        final float travelDist;
        final long startTick;
        final float durationTicks;

        CrescentVorpalWave(Vec3 origin, float yawDeg, float pitchDeg, float travelDist, long startTick) {
            this.ox = origin.x;
            this.oy = origin.y;
            this.oz = origin.z;
            this.yawDeg = yawDeg;
            this.pitchDeg = Mth.clamp(pitchDeg, -45.0F, 45.0F);
            Vec3 fwd = Vec3.directionFromRotation(this.pitchDeg, this.yawDeg).normalize();
            this.fx = fwd.x;
            this.fy = fwd.y;
            this.fz = fwd.z;
            this.travelDist = Mth.clamp(travelDist, 4.0F, 26.0F);
            this.startTick = startTick;
            this.durationTicks = 13.5F;
        }
    }

    /** Sóng lưỡi liềm xoay tròn 2 sắc Trắng–Đen gọn nhẹ của kỹ năng Dạng 2 (Crescent Wave Slash)! */
    private static final class SpinningCrescentWave {
        final double ox, oy, oz;
        final double fx, fy, fz;
        final float yawDeg, pitchDeg;
        final float travelDist;
        final long startTick;
        final float durationTicks;

        SpinningCrescentWave(Vec3 origin, float yawDeg, float pitchDeg, float travelDist, long startTick) {
            this.ox = origin.x;
            this.oy = origin.y;
            this.oz = origin.z;
            this.yawDeg = yawDeg;
            this.pitchDeg = Mth.clamp(pitchDeg, -42.0F, 42.0F);
            Vec3 fwd = Vec3.directionFromRotation(this.pitchDeg, this.yawDeg).normalize();
            this.fx = fwd.x;
            this.fy = fwd.y;
            this.fz = fwd.z;
            this.travelDist = Mth.clamp(travelDist, 4.0F, 20.0F);
            this.startTick = startTick;
            this.durationTicks = 11.0F;
        }
    }

    /** Vệt đâm xuyên mảnh sắc nét (2 quad chữ thập) cho 10 nhát Pin Flurry! */
    private static final class PinThrustFlash {
        final double cx, cy, cz;
        final float yawDeg, pitchDeg, rollDeg;
        final float halfLen, halfWidth;
        final LunarPalette palette;
        final long startTick;
        final float durationTicks;

        PinThrustFlash(double cx, double cy, double cz, float yawDeg, float pitchDeg, float rollDeg,
                       float halfLen, float halfWidth, LunarPalette palette, long startTick) {
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.rollDeg = rollDeg;
            this.halfLen = halfLen;
            this.halfWidth = halfWidth;
            this.palette = palette;
            this.startTick = startTick;
            this.durationTicks = 4.8F;
        }
    }

    private static final List<SlashEffect> SLASHES = new ArrayList<>();
    private static final List<LunarShockwave> SHOCKWAVES = new ArrayList<>();
    private static final List<LunarMagicCircle> MAGIC_CIRCLES = new ArrayList<>();
    private static final List<CrescentVorpalWave> VORPAL_WAVES = new ArrayList<>();
    private static final List<SpinningCrescentWave> SPINNING_WAVES = new ArrayList<>();
    private static final List<PinThrustFlash> PIN_STABS = new ArrayList<>();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final float SPIN_TILT_RAD = 10.0F * Mth.DEG_TO_RAD;
    private static final float VORPAL_TILT_RAD = 14.0F * Mth.DEG_TO_RAD;

    private TogetsuVfxRenderer() {}

    public static void clear() {
        SLASHES.clear();
        SHOCKWAVES.clear();
        MAGIC_CIRCLES.clear();
        VORPAL_WAVES.clear();
        SPINNING_WAVES.clear();
        PIN_STABS.clear();
    }

    public static void spawnSlashTrail(int attackerId, Vec3 anchor, float yawDeg, float pitchDeg,
                                       TogetsuMoveType move, float animDurTicks, long clientTick) {
        if (!WeaponsConfig.get().enableSlashRibbon || !WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        for (int i = SLASHES.size() - 1; i >= 0; i--) {
            SlashEffect ex = SLASHES.get(i);
            if (ex.attackerId == attackerId && (clientTick - ex.startTick) <= 3L
                    && (ex.move == move || (ex.move.isFusedMove() && move.isFusedMove()))) {
                return;
            }
        }
        List<ArcStrip> strips = buildStrips(move);
        if (strips.isEmpty()) {
            return;
        }
        if (SLASHES.size() >= 18) {
            SLASHES.remove(0);
        }
        float trailDur = (move == TogetsuMoveType.DUAL_5)
                ? Mth.clamp(animDurTicks * 0.72F, 5.8F, 7.2F)
                : Mth.clamp(animDurTicks * 0.62F, 4.4F, 6.4F);
        SLASHES.add(new SlashEffect(attackerId, move, anchor, yawDeg, pitchDeg, clientTick, trailDur, strips));
    }

    public static void spawnFusionShockwave(Vec3 pos, boolean fusing, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (SHOCKWAVES.size() >= 12) {
            SHOCKWAVES.remove(0);
        }
        SHOCKWAVES.add(new LunarShockwave(
                pos,
                0.45F, fusing ? 3.2F : 2.1F, 0.0F,
                fusing ? 210 : 165, fusing ? 236 : 206, 255,
                fusing ? 155 : 130, clientTick, fusing ? 9.5F : 7.0F, false));
        if (fusing) {
            if (MAGIC_CIRCLES.size() >= 8) {
                MAGIC_CIRCLES.remove(0);
            }
            MAGIC_CIRCLES.add(new LunarMagicCircle(
                    new Vec3(pos.x, pos.y - 0.90, pos.z),
                    2.65F, 3.2F,
                    196, 228, 255,
                    92, 148, 215,
                    140, true, clientTick, 13.0F));
        }
    }

    public static void spawnVorpalChargeImplosion(Vec3 pos, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (SHOCKWAVES.size() >= 12) {
            SHOCKWAVES.remove(0);
        }
        SHOCKWAVES.add(new LunarShockwave(
                pos,
                2.55F, 0.35F, 0.0F,
                148, 224, 255,
                135, clientTick, 8.5F, true));
        // Tránh chồng nhiều vòng phép thuật liên tiếp khi nhịp gồng gửi gói mỗi 4 ticks!
        boolean hasNearbyCircle = false;
        for (LunarMagicCircle existing : MAGIC_CIRCLES) {
            if (existing.drawOuter && (clientTick - existing.startTick) < 16L) {
                double dx = existing.x - pos.x;
                double dz = existing.z - pos.z;
                if (dx * dx + dz * dz < 4.0) {
                    hasNearbyCircle = true;
                    break;
                }
            }
        }
        if (!hasNearbyCircle) {
            if (MAGIC_CIRCLES.size() >= 8) {
                MAGIC_CIRCLES.remove(0);
            }
            MAGIC_CIRCLES.add(new LunarMagicCircle(
                    new Vec3(pos.x, pos.y - 0.68, pos.z),
                    2.85F, 3.6F,
                    164, 228, 255,
                    235, 248, 255,
                    145, true, clientTick, 20.0F));
        }
    }

    public static void spawnCrescentVorpalWave(Vec3 start, float yawDeg, float pitchDeg, float travelDist,
                                               long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (VORPAL_WAVES.size() >= 6) {
            VORPAL_WAVES.remove(0);
        }
        VORPAL_WAVES.add(new CrescentVorpalWave(start, yawDeg, pitchDeg, travelDist, clientTick));
        if (SHOCKWAVES.size() >= 12) {
            SHOCKWAVES.remove(0);
        }
        SHOCKWAVES.add(new LunarShockwave(
                start, 0.55F, 2.85F, 14.0F,
                168, 232, 255, 148, clientTick, 8.0F, false));
    }

    public static void spawnSpinningCrescentWave(Vec3 start, float yawDeg, float pitchDeg, float travelDist,
                                                 long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (SPINNING_WAVES.size() >= 8) {
            SPINNING_WAVES.remove(0);
        }
        SPINNING_WAVES.add(new SpinningCrescentWave(start, yawDeg, pitchDeg, travelDist, clientTick));
    }

    public static void spawnMoonMarkRing(Vec3 pos, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (MAGIC_CIRCLES.size() >= 8) {
            MAGIC_CIRCLES.remove(0);
        }
        MAGIC_CIRCLES.add(new LunarMagicCircle(
                pos,
                1.05F, 2.6F,
                215, 236, 255,
                138, 186, 236,
                132, false, clientTick, 36.0F));
    }

    public static void spawnPinStabFlash(Vec3 targetPos, float yawDeg, boolean waxing, int stabIndex, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RandomSource rng = mc.level != null ? mc.level.random : RandomSource.create();
        LunarPalette pal = waxing ? LunarPalette.WAXING_WHITE : LunarPalette.WANING_BLACK;
        float yaw = yawDeg + (stabIndex * 34.0F) + (rng.nextFloat() - 0.5F) * 20.0F;
        float pitch = -32.0F + (stabIndex % 4) * 20.0F + (rng.nextFloat() - 0.5F) * 12.0F;
        float roll = (waxing ? 32.0F : -32.0F) + (rng.nextFloat() - 0.5F) * 16.0F;
        double ox = (rng.nextDouble() - 0.5) * 0.36;
        double oy = (rng.nextDouble() - 0.5) * 0.42;
        double oz = (rng.nextDouble() - 0.5) * 0.36;
        boolean finale = (stabIndex >= 10);
        if (PIN_STABS.size() >= 18) {
            PIN_STABS.remove(0);
        }
        PIN_STABS.add(new PinThrustFlash(
                targetPos.x + ox, targetPos.y + oy, targetPos.z + oz,
                yaw, pitch, roll,
                finale ? 2.15F : (1.35F + rng.nextFloat() * 0.35F),
                finale ? 0.22F : (0.13F + rng.nextFloat() * 0.05F),
                finale ? LunarPalette.VORPAL_LUNAR : pal,
                clientTick));
    }

    /** Vòng lóe Chí Mạng siêu gọn (1 quad `SHOCKWAVE_TEX`, không nổ 12 spark rác)! */
    public static void spawnLunarCritBurst(Vec3 pos, boolean waxing, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (SHOCKWAVES.size() >= 12) {
            SHOCKWAVES.remove(0);
        }
        SHOCKWAVES.add(new LunarShockwave(
                pos,
                0.22F, 0.92F, waxing ? 18.0F : -18.0F,
                waxing ? 228 : 132, waxing ? 244 : 186, 255,
                waxing ? 140 : 128, clientTick, 4.5F, false));
    }

    private static List<ArcStrip> buildStrips(TogetsuMoveType move) {
        List<ArcStrip> list = new ArrayList<>(2);
        switch (move) {
            case DUAL_1 -> list.add(new ArcStrip(16, -80.0F, 80.0F, 0.72F, 1.78F, 0.50F, -0.38F, 0.08F, 0.08F, 0.36F,
                    LunarPalette.WANING_BLACK));
            case DUAL_2 -> list.add(new ArcStrip(16, 80.0F, -80.0F, 0.72F, 1.78F, 0.50F, -0.38F, 0.08F, 0.08F, 0.36F,
                    LunarPalette.WAXING_WHITE));
            case DUAL_3 -> {
                list.add(new ArcStrip(16, -78.0F, 66.0F, 0.72F, 1.82F, 0.30F, -0.26F, 0.08F, 0.06F, 0.36F,
                        LunarPalette.WANING_BLACK));
                list.add(new ArcStrip(16, 78.0F, -66.0F, 0.72F, 1.82F, 0.26F, -0.30F, 0.08F, 0.08F, 0.36F,
                        LunarPalette.WAXING_WHITE));
            }
            case DUAL_4 -> {
                list.add(new ArcStrip(16, -74.0F, 74.0F, 0.70F, 1.80F, -0.40F, 0.52F, 0.12F, 0.06F, 0.36F,
                        LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(16, 74.0F, -74.0F, 0.74F, 1.84F, -0.44F, 0.48F, 0.10F, 0.10F, 0.36F,
                        LunarPalette.WANING_BLACK));
            }
            case DUAL_5 -> {
                list.add(new ArcStrip(18, -86.0F, 86.0F, 0.76F, 1.96F, 0.84F, -0.56F, 0.18F, 0.16F, 0.34F,
                        LunarPalette.WANING_BLACK));
                list.add(new ArcStrip(18, 86.0F, -86.0F, 0.76F, 1.96F, 0.84F, -0.56F, 0.18F, 0.18F, 0.34F,
                        LunarPalette.WAXING_WHITE));
            }
            case FUSED_1 -> {
                list.add(new ArcStrip(18, -46.0F, 48.0F, 0.82F, 1.98F, 1.24F, -0.88F, 0.18F, 0.10F, 0.34F,
                        LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(18, -46.0F, 48.0F, 0.92F, 2.04F, 1.18F, -0.92F, 0.14F, 0.12F, 0.36F,
                        LunarPalette.WANING_BLACK));
            }
            case FUSED_2 -> {
                list.add(new ArcStrip(18, 46.0F, -48.0F, 0.82F, 1.98F, 1.24F, -0.88F, 0.18F, 0.10F, 0.34F,
                        LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(18, 46.0F, -48.0F, 0.92F, 2.04F, 1.18F, -0.92F, 0.14F, 0.12F, 0.36F,
                        LunarPalette.WANING_BLACK));
            }
            case FUSED_3 -> {
                list.add(new ArcStrip(18, 80.0F, -80.0F, 0.86F, 2.08F, -0.44F, 0.68F, 0.12F, 0.06F, 0.34F,
                        LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(18, 80.0F, -80.0F, 0.96F, 2.14F, -0.48F, 0.62F, 0.10F, 0.08F, 0.36F,
                        LunarPalette.WANING_BLACK));
            }
            case CRESCENT_WAVE_SLASH -> {
                list.add(new ArcStrip(18, 84.0F, -84.0F, 0.88F, 2.04F, -0.04F, 0.06F, 0.04F, 0.02F, 0.32F,
                        LunarPalette.WAXING_WHITE));
                list.add(new ArcStrip(18, 84.0F, -84.0F, 0.98F, 2.10F, -0.08F, 0.02F, 0.04F, 0.04F, 0.34F,
                        LunarPalette.WANING_BLACK));
            }
            default -> {
            }
        }
        return list;
    }

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        if (SLASHES.isEmpty() && SHOCKWAVES.isEmpty() && MAGIC_CIRCLES.isEmpty()
                && VORPAL_WAVES.isEmpty() && SPINNING_WAVES.isEmpty() && PIN_STABS.isEmpty()) {
            return;
        }
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        ClientLevel level = context.world();
        if (poseStack == null || consumers == null || level == null) {
            return;
        }

        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = SmoothAnimMath.exactTime(clientTick, partialTick);
        Camera camera = context.camera();
        Vec3 camPos = camera.getPosition();
        Minecraft mc = Minecraft.getInstance();
        int localId = mc.player != null ? mc.player.getId() : -1;
        boolean firstPerson = !camera.isDetached();

        // Pass 1: LUNAR_SLASH (duy nhất 1 pass translucent nhẹ mắt — vệt chém, đâm, sóng lưỡi liềm!)
        if (!SLASHES.isEmpty() || !PIN_STABS.isEmpty() || !SPINNING_WAVES.isEmpty() || !VORPAL_WAVES.isEmpty()) {
            VertexConsumer slashVc = consumers.getBuffer(LunarRenderTypes.LUNAR_SLASH);

            Iterator<SlashEffect> sit = SLASHES.iterator();
            while (sit.hasNext()) {
                SlashEffect tr = sit.next();
                float age = Math.max(0.0F, (float) (now - tr.startTick));
                if (age >= tr.durationTicks) {
                    sit.remove();
                    continue;
                }
                renderSlash(poseStack, slashVc, level, camera, camPos, tr, age / tr.durationTicks, partialTick, localId, firstPerson);
            }

            Iterator<PinThrustFlash> pit = PIN_STABS.iterator();
            while (pit.hasNext()) {
                PinThrustFlash ps = pit.next();
                float age = Math.max(0.0F, (float) (now - ps.startTick));
                if (age >= ps.durationTicks) {
                    pit.remove();
                    continue;
                }
                if (VfxRenderHelper.isSphereInRange(camera, camPos, ps.cx, ps.cy, ps.cz, ps.halfLen + 0.5, 72.0)) {
                    renderPinStab(poseStack, slashVc, camPos, ps, age / ps.durationTicks);
                }
            }

            Iterator<SpinningCrescentWave> swit = SPINNING_WAVES.iterator();
            while (swit.hasNext()) {
                SpinningCrescentWave spw = swit.next();
                float age = Math.max(0.0F, (float) (now - spw.startTick));
                if (age >= spw.durationTicks) {
                    swit.remove();
                    continue;
                }
                renderSpinningWave(poseStack, slashVc, camera, camPos, spw, age / spw.durationTicks);
            }

            Iterator<CrescentVorpalWave> vwit = VORPAL_WAVES.iterator();
            while (vwit.hasNext()) {
                CrescentVorpalWave vw = vwit.next();
                float age = Math.max(0.0F, (float) (now - vw.startTick));
                if (age >= vw.durationTicks) {
                    vwit.remove();
                    continue;
                }
                renderVorpalWave(poseStack, slashVc, camera, camPos, vw, age / vw.durationTicks);
            }
        }

        // Pass 2: LUNAR_SHOCKWAVE (1 quad phẳng mỗi vòng xung kích)
        if (!SHOCKWAVES.isEmpty()) {
            VertexConsumer shockVc = consumers.getBuffer(LunarRenderTypes.LUNAR_SHOCKWAVE);
            Iterator<LunarShockwave> swIt = SHOCKWAVES.iterator();
            while (swIt.hasNext()) {
                LunarShockwave sw = swIt.next();
                float age = Math.max(0.0F, (float) (now - sw.startTick));
                if (age >= sw.durationTicks) {
                    swIt.remove();
                    continue;
                }
                if (VfxRenderHelper.isSphereInRange(camera, camPos, sw.x, sw.y, sw.z, Math.max(sw.startR, sw.endR) + 0.5, 84.0)) {
                    renderShockwave(poseStack, shockVc, camPos, sw, age / sw.durationTicks);
                }
            }
        }

        // Pass 3 & 4: Vòng Phép Thuật 2D Nguyệt Quang phong cách Fairy Tail (tách 2 pass tuần tự an toàn BufferBuilder 1.21.1!)
        if (!MAGIC_CIRCLES.isEmpty()) {
            MAGIC_CIRCLES.removeIf(mcir -> Math.max(0.0, now - mcir.startTick) >= mcir.durationTicks);
        }
        if (!MAGIC_CIRCLES.isEmpty()) {
            boolean anyOuter = false;
            for (LunarMagicCircle c : MAGIC_CIRCLES) {
                if (c.drawOuter && VfxRenderHelper.isSphereInRange(camera, camPos, c.x, c.y, c.z, c.radius + 0.5, 88.0)) {
                    anyOuter = true;
                    break;
                }
            }
            if (anyOuter) {
                VertexConsumer outerVc = consumers.getBuffer(LunarRenderTypes.LUNAR_CIRCLE_OUTER);
                for (LunarMagicCircle c : MAGIC_CIRCLES) {
                    if (c.drawOuter && VfxRenderHelper.isSphereInRange(camera, camPos, c.x, c.y, c.z, c.radius + 0.5, 88.0)) {
                        float age = Math.max(0.0F, (float) (now - c.startTick));
                        renderMagicCircleLayer(poseStack, outerVc, camPos, c, age, true);
                    }
                }
            }
            VertexConsumer innerVc = consumers.getBuffer(LunarRenderTypes.LUNAR_CIRCLE_INNER);
            for (LunarMagicCircle c : MAGIC_CIRCLES) {
                if (VfxRenderHelper.isSphereInRange(camera, camPos, c.x, c.y, c.z, c.radius + 0.5, 88.0)) {
                    float age = Math.max(0.0F, (float) (now - c.startTick));
                    renderMagicCircleLayer(poseStack, innerVc, camPos, c, age, false);
                }
            }
        }
    }

    private static void renderSlash(PoseStack poseStack, VertexConsumer vc, ClientLevel level, Camera camera, Vec3 camPos,
                                    SlashEffect tr, float progress, float partialTick,
                                    int localId, boolean firstPerson) {
        double wx = tr.ax, wy = tr.ay, wz = tr.az;
        Entity ent = level.getEntity(tr.attackerId);
        if (ent != null && ent.isAlive()) {
            wx = SmoothAnimMath.lerp(partialTick, ent.xo, ent.getX());
            wy = SmoothAnimMath.lerp(partialTick, ent.yo, ent.getY()) + ent.getEyeHeight() - 0.34;
            wz = SmoothAnimMath.lerp(partialTick, ent.zo, ent.getZ());
        }
        boolean localFp = firstPerson && tr.attackerId == localId;
        if (!localFp && !VfxRenderHelper.isSphereInRange(camera, camPos, wx, wy, wz, 3.5, 76.0)) {
            return;
        }
        float scale = localFp ? 0.72F : 1.00F;
        float fade = progress < 0.14F ? (progress / 0.14F)
                : (1.0F - Mth.clamp((progress - 0.44F) / 0.56F, 0.0F, 1.0F));
        fade = SmoothAnimMath.smoothstep(fade);
        if (fade <= 0.015F) {
            return;
        }

        float alignedPitch = Mth.clamp(tr.pitchDeg * 0.70F, -45.0F, 45.0F);
        poseStack.pushPose();
        poseStack.translate(wx - camPos.x, wy - camPos.y, wz - camPos.z);
        poseStack.mulPose(SCRATCH_Q.rotationY(-tr.yawDeg * Mth.DEG_TO_RAD));
        if (Math.abs(alignedPitch) > 0.05F) {
            poseStack.mulPose(SCRATCH_Q.rotationX(alignedPitch * Mth.DEG_TO_RAD));
        }
        poseStack.translate(0.0, localFp ? -0.14 : 0.0, localFp ? 0.42 : 0.28);
        poseStack.scale(scale, scale, scale);
        PoseStack.Pose pose = poseStack.last();
        for (ArcStrip strip : tr.strips) {
            drawStrip(pose, vc, strip, progress, fade);
        }
        poseStack.popPose();
    }

    private static void drawStrip(PoseStack.Pose pose, VertexConsumer vc, ArcStrip strip,
                                  float progress, float globalFade) {
        float localP = Mth.clamp((progress - strip.delayFrac) / Math.max(0.15F, 1.0F - strip.delayFrac), 0.0F, 1.0F);
        float head = SmoothAnimMath.easeOutQuart(Mth.clamp(localP / strip.sweepFrac, 0.0F, 1.0F));
        float tail = Mth.clamp((localP - 0.22F) / 0.78F, 0.0F, 0.92F);
        tail = tail * tail;
        if (head <= tail + 0.03F) {
            return;
        }

        int i0 = Mth.clamp((int) Math.floor(tail * (strip.count - 1)), 0, strip.count - 2);
        int i1 = Mth.clamp((int) Math.ceil(head * (strip.count - 1)), i0 + 1, strip.count - 1);
        int span = Math.max(1, i1 - i0);
        LunarPalette pal = strip.palette;

        for (int i = i0; i < i1; i++) {
            float u0 = (i - i0) / (float) span;
            float u1 = (i + 1 - i0) / (float) span;
            float w0 = Mth.sin(u0 * Mth.PI);
            float w1 = Mth.sin(u1 * Mth.PI);

            float bx0 = Mth.lerp(1.0F - w0, strip.bx[i], strip.tx[i]);
            float by0 = Mth.lerp(1.0F - w0, strip.by[i], strip.ty[i]);
            float bz0 = Mth.lerp(1.0F - w0, strip.bz[i], strip.tz[i]);
            float bx1 = Mth.lerp(1.0F - w1, strip.bx[i + 1], strip.tx[i + 1]);
            float by1 = Mth.lerp(1.0F - w1, strip.by[i + 1], strip.ty[i + 1]);
            float bz1 = Mth.lerp(1.0F - w1, strip.bz[i + 1], strip.tz[i + 1]);

            int aOut0 = Mth.clamp(Math.round(globalFade * w0 * pal.peakAlpha), 0, 255);
            int aOut1 = Mth.clamp(Math.round(globalFade * w1 * pal.peakAlpha), 0, 255);

            // 1 quad duy nhất mỗi phân đoạn: mép trong mờ tan dần (v=0) -> mép lưỡi sắc nét (v=1)!
            emitQuad(vc, pose,
                    bx0, by0, bz0, u0, 0.0F, pal.tailR, pal.tailG, pal.tailB, aOut0 / 4,
                    bx1, by1, bz1, u1, 0.0F, pal.tailR, pal.tailG, pal.tailB, aOut1 / 4,
                    strip.tx[i + 1], strip.ty[i + 1], strip.tz[i + 1], u1, 1.0F, pal.coreR, pal.coreG, pal.coreB, aOut1,
                    strip.tx[i], strip.ty[i], strip.tz[i], u0, 1.0F, pal.coreR, pal.coreG, pal.coreB, aOut0);
        }
    }

    private static void renderPinStab(PoseStack poseStack, VertexConsumer vc, Vec3 camPos,
                                      PinThrustFlash ps, float p) {
        float exp = SmoothAnimMath.easeOutQuart(Mth.clamp(p / 0.28F, 0.0F, 1.0F));
        float fade = p < 0.14F ? (p / 0.14F) : (1.0F - Mth.clamp((p - 0.34F) / 0.66F, 0.0F, 1.0F));
        if (fade <= 0.015F) {
            return;
        }
        float len = ps.halfLen * (0.35F + 0.65F * exp);
        float w = ps.halfWidth * (1.0F - p * 0.50F);
        LunarPalette pal = ps.palette;
        int aOut = Mth.clamp(Math.round(fade * pal.peakAlpha), 0, 255);
        int aTail = aOut / 5;

        poseStack.pushPose();
        poseStack.translate(ps.cx - camPos.x, ps.cy - camPos.y, ps.cz - camPos.z);
        poseStack.mulPose(SCRATCH_Q.rotationY(-ps.yawDeg * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationX(ps.pitchDeg * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationZ(ps.rollDeg * Mth.DEG_TO_RAD));
        PoseStack.Pose pose = poseStack.last();

        // 2 dải mỏng cắt chữ thập (nhìn sắc nét từ mọi góc camera chỉ với 2 quad!)
        emitQuad(vc, pose,
                -len, -w * 0.25F, 0.0F, 0.0F, 0.15F, pal.tailR, pal.tailG, pal.tailB, aTail,
                len, -w * 0.25F, 0.0F, 1.0F, 0.15F, pal.tailR, pal.tailG, pal.tailB, aTail,
                len, w, 0.0F, 1.0F, 0.98F, pal.coreR, pal.coreG, pal.coreB, aOut,
                -len, w, 0.0F, 0.0F, 0.98F, pal.coreR, pal.coreG, pal.coreB, aOut);
        emitQuad(vc, pose,
                -len, 0.0F, -w * 0.25F, 0.0F, 0.15F, pal.tailR, pal.tailG, pal.tailB, aTail,
                len, 0.0F, -w * 0.25F, 1.0F, 0.15F, pal.tailR, pal.tailG, pal.tailB, aTail,
                len, 0.0F, w, 1.0F, 0.98F, pal.midR, pal.midG, pal.midB, aOut,
                -len, 0.0F, w, 0.0F, 0.98F, pal.midR, pal.midG, pal.midB, aOut);
        poseStack.popPose();
    }

    private static void renderSpinningWave(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos,
                                           SpinningCrescentWave spw, float p) {
        float travel = SmoothAnimMath.easeOutCubic(Math.min(1.0F, p / 0.92F));
        float fade = p < 0.10F ? (p / 0.10F) : (1.0F - Mth.clamp((p - 0.68F) / 0.32F, 0.0F, 1.0F));
        if (fade <= 0.015F) {
            return;
        }

        double dist = 1.1 + travel * (spw.travelDist - 1.1);
        double hx = spw.ox + spw.fx * dist;
        double hy = spw.oy + spw.fy * dist;
        double hz = spw.oz + spw.fz * dist;
        if (!VfxRenderHelper.isSphereInRange(camera, camPos, hx, hy, hz, 2.8, 88.0)) {
            return;
        }
        float spinRad = p * (720.0F * Mth.DEG_TO_RAD);
        float sc = 0.78F + 0.28F * Mth.sin(Math.min(1.0F, p * 1.5F) * Mth.PI * 0.5F);

        poseStack.pushPose();
        poseStack.translate(hx - camPos.x, hy - camPos.y, hz - camPos.z);
        poseStack.mulPose(SCRATCH_Q.rotationY(-spw.yawDeg * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationX(spw.pitchDeg * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationZ(SPIN_TILT_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationY(spinRad));
        poseStack.scale(sc, sc, sc);

        // 2 nửa cung đối xứng Âm–Dương gọn gàng (12 segs × 2 = 24 quad thay vì 112 quad!)
        drawHalfCrescentDisc(poseStack.last(), vc, 0.98F, 1.88F, 0.02F, 0.0F, fade, LunarPalette.WAXING_WHITE);
        drawHalfCrescentDisc(poseStack.last(), vc, 0.92F, 1.82F, -0.02F, Mth.PI, fade, LunarPalette.WANING_BLACK);
        poseStack.popPose();
    }

    private static void drawHalfCrescentDisc(PoseStack.Pose pose, VertexConsumer vc,
                                             float rInner, float rOuter, float yOff, float startRad,
                                             float fade, LunarPalette pal) {
        int segs = 12;
        float spanRad = 215.0F * Mth.DEG_TO_RAD;
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = startRad + u0 * spanRad;
            float a1 = startRad + u1 * spanRad;
            float w0 = Mth.sin(u0 * Mth.PI);
            float w1 = Mth.sin(u1 * Mth.PI);
            float ri0 = Mth.lerp(w0, rOuter * 0.92F, rInner);
            float ri1 = Mth.lerp(w1, rOuter * 0.92F, rInner);
            int al0 = Mth.clamp(Math.round(fade * w0 * pal.peakAlpha), 0, 255);
            int al1 = Mth.clamp(Math.round(fade * w1 * pal.peakAlpha), 0, 255);

            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            emitQuad(vc, pose,
                    c0 * ri0, yOff, s0 * ri0, u0, 0.0F, pal.tailR, pal.tailG, pal.tailB, al0 / 4,
                    c1 * ri1, yOff, s1 * ri1, u1, 0.0F, pal.tailR, pal.tailG, pal.tailB, al1 / 4,
                    c1 * rOuter, yOff, s1 * rOuter, u1, 1.0F, pal.coreR, pal.coreG, pal.coreB, al1,
                    c0 * rOuter, yOff, s0 * rOuter, u0, 1.0F, pal.coreR, pal.coreG, pal.coreB, al0);
        }
    }

    private static void renderVorpalWave(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos,
                                         CrescentVorpalWave vw, float p) {
        float travel = SmoothAnimMath.easeOutCubic(Mth.clamp(p / 0.86F, 0.0F, 1.0F));
        float fade = p < 0.08F ? (p / 0.08F) : (1.0F - Mth.clamp((p - 0.66F) / 0.34F, 0.0F, 1.0F));
        if (fade <= 0.015F) {
            return;
        }

        double dist = 1.35 + travel * (vw.travelDist - 1.35);
        double hx = vw.ox + vw.fx * dist;
        double hy = vw.oy + vw.fy * dist;
        double hz = vw.oz + vw.fz * dist;
        if (!VfxRenderHelper.isSphereInRange(camera, camPos, hx, hy, hz, 4.0, 96.0)) {
            return;
        }
        float scale = 0.86F + 0.46F * Mth.sin(Mth.clamp(p * 1.4F, 0.0F, 1.0F) * Mth.PI * 0.5F);

        poseStack.pushPose();
        poseStack.translate(hx - camPos.x, hy - camPos.y, hz - camPos.z);
        poseStack.mulPose(SCRATCH_Q.rotationY(-vw.yawDeg * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationX(vw.pitchDeg * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationZ(VORPAL_TILT_RAD));
        poseStack.scale(scale, scale, scale);

        PoseStack.Pose pose = poseStack.last();
        LunarPalette pal = LunarPalette.VORPAL_LUNAR;
        int segs = 16;
        float arcRad = 132.0F * Mth.DEG_TO_RAD;
        float rOuter = 2.55F;
        float rInner = 1.52F;

        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = Mth.lerp(u0, -arcRad * 0.5F, arcRad * 0.5F);
            float a1 = Mth.lerp(u1, -arcRad * 0.5F, arcRad * 0.5F);

            float t0 = (float) Math.pow(Math.max(0.0F, Mth.sin(u0 * Mth.PI)), 0.65);
            float t1 = (float) Math.pow(Math.max(0.0F, Mth.sin(u1 * Mth.PI)), 0.65);

            float ox0 = Mth.sin(a0) * rOuter;
            float oz0 = (Mth.cos(a0) - 0.38F) * rOuter;
            float ox1 = Mth.sin(a1) * rOuter;
            float oz1 = (Mth.cos(a1) - 0.38F) * rOuter;

            float ix0 = Mth.sin(a0) * Mth.lerp(t0, rOuter, rInner);
            float iz0 = (Mth.cos(a0) - 0.38F) * Mth.lerp(t0, rOuter, rInner) - 2.05F * t0;
            float ix1 = Mth.sin(a1) * Mth.lerp(t1, rOuter, rInner);
            float iz1 = (Mth.cos(a1) - 0.38F) * Mth.lerp(t1, rOuter, rInner) - 2.05F * t1;

            float yArch0 = 0.18F * Mth.cos(a0);
            float yArch1 = 0.18F * Mth.cos(a1);

            int aCore0 = Mth.clamp(Math.round(fade * t0 * pal.peakAlpha), 0, 255);
            int aCore1 = Mth.clamp(Math.round(fade * t1 * pal.peakAlpha), 0, 255);
            int aTail0 = aCore0 / 4;
            int aTail1 = aCore1 / 4;

            emitQuad(vc, pose,
                    ix0, yArch0 * 0.4F, iz0, u0, 0.04F, pal.tailR, pal.tailG, pal.tailB, aTail0,
                    ix1, yArch1 * 0.4F, iz1, u1, 0.04F, pal.tailR, pal.tailG, pal.tailB, aTail1,
                    ox1, yArch1, oz1, u1, 0.98F, pal.coreR, pal.coreG, pal.coreB, aCore1,
                    ox0, yArch0, oz0, u0, 0.98F, pal.coreR, pal.coreG, pal.coreB, aCore0);
            emitQuad(vc, pose,
                    ix0, -0.24F * t0, iz0, u0, 0.10F, pal.tailR, pal.tailG, pal.tailB, aTail0 / 2,
                    ix1, -0.24F * t1, iz1, u1, 0.10F, pal.tailR, pal.tailG, pal.tailB, aTail1 / 2,
                    ox1, 0.24F * t1, oz1, u1, 0.94F, pal.midR, pal.midG, pal.midB, Math.round(aCore1 * 0.72F),
                    ox0, 0.24F * t0, oz0, u0, 0.94F, pal.midR, pal.midG, pal.midB, Math.round(aCore0 * 0.72F));
        }
        poseStack.popPose();
    }

    private static void renderShockwave(PoseStack poseStack, VertexConsumer vc, Vec3 camPos,
                                        LunarShockwave sw, float p) {
        float ease = SmoothAnimMath.easeOutQuart(p);
        float fade = sw.imploding ? Mth.sin(p * Mth.PI) : ((1.0F - p) * (1.0F - p));
        int al = Mth.clamp(Math.round(fade * sw.peakAlpha), 0, 255);
        if (al <= 4) {
            return;
        }
        float rad = Mth.lerp(ease, sw.startR, sw.endR);

        poseStack.pushPose();
        poseStack.translate(sw.x - camPos.x, sw.y - camPos.y, sw.z - camPos.z);
        if (Math.abs(sw.tiltDeg) > 0.05F) {
            poseStack.mulPose(SCRATCH_Q.rotationX(sw.tiltDeg * Mth.DEG_TO_RAD));
        }
        poseStack.mulPose(SCRATCH_Q.rotationY(p * ((sw.imploding ? -140.0F : 120.0F) * Mth.DEG_TO_RAD)));
        emitFlatDiscQuad(vc, poseStack.last(), 0.0F, rad, sw.r, sw.g, sw.b, al);
        poseStack.popPose();
    }

    private static void renderMagicCircleLayer(PoseStack poseStack, VertexConsumer vc, Vec3 camPos,
                                               LunarMagicCircle c, float age, boolean outerLayer) {
        float prog = Mth.clamp(age / c.durationTicks, 0.0F, 1.0F);
        float fadeIn = SmoothAnimMath.smoothstep(Mth.clamp(prog / 0.18F, 0.0F, 1.0F));
        float fadeOut = SmoothAnimMath.smoothstep(1.0F - Mth.clamp((prog - 0.72F) / 0.28F, 0.0F, 1.0F));
        float alpha = fadeIn * fadeOut;
        if (alpha <= 0.015F) {
            return;
        }
        float pop = 0.78F + 0.22F * SmoothAnimMath.easeOutQuad(fadeIn);
        float r = (outerLayer ? c.radius : (c.drawOuter ? c.radius * 0.66F : c.radius)) * pop;
        float spin = outerLayer ? (age * c.spinDegPerTick) : (-age * c.spinDegPerTick * 1.45F);
        int al = Mth.clamp(Math.round((outerLayer ? c.peakAlpha : c.peakAlpha * 0.85F) * alpha), 0, 255);
        if (al <= 4) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(c.x - camPos.x, c.y - camPos.y, c.z - camPos.z);
        poseStack.mulPose(SCRATCH_Q.rotationY(spin * Mth.DEG_TO_RAD));
        if (outerLayer) {
            emitFlatDiscQuad(vc, poseStack.last(), 0.02F, r, c.outerR, c.outerG, c.outerB, al);
        } else {
            emitFlatDiscQuad(vc, poseStack.last(), 0.035F, r, c.innerR, c.innerG, c.innerB, al);
        }
        poseStack.popPose();
    }

    private static void emitFlatDiscQuad(VertexConsumer vc, PoseStack.Pose pose, float y, float radius,
                                         int r, int g, int b, int a) {
        emitQuad(vc, pose,
                -radius, y, -radius, 0.0F, 0.0F, r, g, b, a,
                -radius, y,  radius, 0.0F, 1.0F, r, g, b, a,
                 radius, y,  radius, 1.0F, 1.0F, r, g, b, a,
                 radius, y, -radius, 1.0F, 0.0F, r, g, b, a);
    }

    private static void emitQuad(VertexConsumer vc, PoseStack.Pose pose,
                                 float x0, float y0, float z0, float u0, float v0, int r0, int g0, int b0, int a0,
                                 float x1, float y1, float z1, float u1, float v1, int r1, int g1, int b1, int a1,
                                 float x2, float y2, float z2, float u2, float v2, int r2, int g2, int b2, int a2,
                                 float x3, float y3, float z3, float u3, float v3, int r3, int g3, int b3, int a3) {
        VfxRenderHelper.addVertex(vc, pose, x0, y0, z0, r0, g0, b0, a0, u0, v0, 0.0F, 1.0F, 0.0F);
        VfxRenderHelper.addVertex(vc, pose, x1, y1, z1, r1, g1, b1, a1, u1, v1, 0.0F, 1.0F, 0.0F);
        VfxRenderHelper.addVertex(vc, pose, x2, y2, z2, r2, g2, b2, a2, u2, v2, 0.0F, 1.0F, 0.0F);
        VfxRenderHelper.addVertex(vc, pose, x3, y3, z3, r3, g3, b3, a3, u3, v3, 0.0F, 1.0F, 0.0F);
    }
}

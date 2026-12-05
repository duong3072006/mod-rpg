package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống vệt chém mờ (Motion-Blur Slash Trails) thuần Đỏ (`#FF1A3C`) – Xanh Băng (`#38D9FF`)
 * cho **Dual Knife** trên cả góc nhìn Thứ 1 và Thứ 3 (0 vòng phép, 0 hạt vanilla).
 */
public final class DualBladeTrailRenderer {
    public static final ResourceLocation SLASH_ARC_TEX =
            AbyssalRpgMod.id("textures/vfx/dual_knife_slash_arc.png");

    public enum RibbonPalette {
        CRIMSON_RIGHT(115, 6, 24, 255, 26, 60, 255, 118, 138),   // Đao Phải — Đỏ (#FF1A3C)
        ICE_BLUE_LEFT(8, 56, 98, 56, 217, 255, 146, 236, 255);    // Đao Trái — Xanh Băng (#38D9FF)

        final int tailR, tailG, tailB;
        final int midR, midG, midB;
        final int coreR, coreG, coreB;

        RibbonPalette(int tailR, int tailG, int tailB, int midR, int midG, int midB,
                      int coreR, int coreG, int coreB) {
            this.tailR = tailR;
            this.tailG = tailG;
            this.tailB = tailB;
            this.midR = midR;
            this.midG = midG;
            this.midB = midB;
            this.coreR = coreR;
            this.coreG = coreG;
            this.coreB = coreB;
        }
    }

    private static final int MAX_ACTIVE_TRAILS = 48;
    private static final int CATMULL_SUBDIVS = 4;

    private static final List<SlashRibbon> RIBBONS = new ArrayList<>();

    private DualBladeTrailRenderer() {}

    private static final class RibbonRenderTypes extends RenderType {
        private static final RenderType RIBBON_BODY = RenderType.create(
                "abyssalrpg_dual_blade_ribbon_body",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(SLASH_ARC_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false)
        );

        private RibbonRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                  boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private record RibbonKnot(float x, float y, float z, float halfWidth) {}

    private static final class SlashRibbon {
        final int followEntityId;
        final double anchorX, anchorY, anchorZ;
        // Precomputed dense Catmull-Rom curve & side vectors (computed ONCE on spawn -> 0 allocs/frame!)
        final int knotCount;
        final float[] kx, ky, kz, kw;
        final float[] sx, sy, sz;
        final RibbonPalette palette;
        final long startTick;
        final float durationTicks;
        final float peakAlpha;
        final float fpOffX, fpOffY, fpOffZ;

        SlashRibbon(int followEntityId, Vec3 baseAnchor, List<RibbonKnot> localKnots,
                    RibbonPalette palette, long startTick, float durationTicks,
                    float peakAlpha, Vec3 forwardAxis, Vec3 upAxis, Vec3 bladeUpHint) {
            this.followEntityId = followEntityId;
            this.anchorX = baseAnchor.x;
            this.anchorY = baseAnchor.y;
            this.anchorZ = baseAnchor.z;
            this.palette = palette;
            this.startTick = startTick;
            this.durationTicks = Math.max(4.0F, durationTicks);
            this.peakAlpha = Mth.clamp(peakAlpha, 0.30F, 0.72F);
            Vec3 fwd = forwardAxis.lengthSqr() > 1.0E-4 ? forwardAxis.normalize() : new Vec3(0.0, 0.0, 1.0);
            Vec3 up = upAxis.lengthSqr() > 1.0E-4 ? upAxis.normalize() : new Vec3(0.0, 1.0, 0.0);
            Vec3 bladeUp = bladeUpHint.lengthSqr() > 1.0E-4 ? bladeUpHint.normalize() : up;
            this.fpOffX = (float) (up.x * -0.24 + fwd.x * 0.06);
            this.fpOffY = (float) (up.y * -0.24 + fwd.y * 0.06);
            this.fpOffZ = (float) (up.z * -0.24 + fwd.z * 0.06);

            List<RibbonKnot> dense = localKnots.size() >= 2 ? subdivideCatmullRom(localKnots, CATMULL_SUBDIVS) : localKnots;
            int n = dense.size();
            this.knotCount = n;
            this.kx = new float[n];
            this.ky = new float[n];
            this.kz = new float[n];
            this.kw = new float[n];
            this.sx = new float[n];
            this.sy = new float[n];
            this.sz = new float[n];
            for (int i = 0; i < n; i++) {
                RibbonKnot k = dense.get(i);
                this.kx[i] = k.x;
                this.ky[i] = k.y;
                this.kz[i] = k.z;
                this.kw[i] = k.halfWidth;
            }
            float ux = (float) bladeUp.x;
            float uy = (float) bladeUp.y;
            float uz = (float) bladeUp.z;
            for (int i = 0; i < n; i++) {
                int pIdx = Math.max(0, i - 1);
                int nIdx = Math.min(n - 1, i + 1);
                float tx = this.kx[nIdx] - this.kx[pIdx];
                float ty = this.ky[nIdx] - this.ky[pIdx];
                float tz = this.kz[nIdx] - this.kz[pIdx];
                float tLenSq = tx * tx + ty * ty + tz * tz;
                if (tLenSq < 1.0E-6F) {
                    tx = 1.0F; ty = 0.0F; tz = 0.0F; tLenSq = 1.0F;
                }
                float invT = 1.0F / Mth.sqrt(tLenSq);
                tx *= invT; ty *= invT; tz *= invT;

                // side = tan x bladeUp
                float sX = ty * uz - tz * uy;
                float sY = tz * ux - tx * uz;
                float sZ = tx * uy - ty * ux;
                float sLenSq = sX * sX + sY * sY + sZ * sZ;
                if (sLenSq < 1.0E-5F) {
                    // tan x (1, 0, 0) = (0, tz, -ty)
                    sX = 0.0F; sY = tz; sZ = -ty;
                    sLenSq = sY * sY + sZ * sZ;
                    if (sLenSq < 1.0E-5F) {
                        // tan x (0, 0, 1) = (ty, -tx, 0)
                        sX = ty; sY = -tx; sZ = 0.0F;
                        sLenSq = Math.max(1.0E-6F, sX * sX + sY * sY);
                    }
                }
                float invS = 1.0F / Mth.sqrt(sLenSq);
                this.sx[i] = sX * invS;
                this.sy[i] = sY * invS;
                this.sz[i] = sZ * invS;
            }
        }
    }

    public static void clear() {
        RIBBONS.clear();
    }

    private static void addRibbon(SlashRibbon r) {
        if (RIBBONS.size() >= MAX_ACTIVE_TRAILS) {
            RIBBONS.remove(0);
        }
        RIBBONS.add(r);
    }

    // ==================== SPAWN APIS ====================

    public static void spawnMoveTrail(int attackerId, Vec3 anchor, float yawDeg, float pitchDeg,
                                      DualBladeMoveType move, float durationTicks, int powerTier, long clientTick) {
        float life = Math.max(4.8F, Math.min(6.6F, durationTicks * 0.72F));
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(Mth.clamp(pitchDeg, -65.0F, 65.0F));
        double cosP = Math.cos(pitchRad);
        double sinP = Math.sin(pitchRad);

        // Hệ trục chuẩn Minecraft: (trueRight, forward, up) thuận tay
        Vec3 forward = new Vec3(-Math.sin(yawRad) * cosP, -sinP, Math.cos(yawRad) * cosP).normalize();
        Vec3 trueRight = new Vec3(-Math.cos(yawRad), 0.0, -Math.sin(yawRad)).normalize();
        Vec3 up = trueRight.cross(forward).normalize();

        switch (move) {
            case COMBO_1 -> addArcRibbon(attackerId, anchor, forward, trueRight, up,
                    RibbonPalette.CRIMSON_RIGHT, 1.80F, 0.28F, 62.0F, -58.0F, 0.52F, -0.44F, 0.26F,
                    clientTick, 4.0F, 0.52F);
            case COMBO_2 -> addArcRibbon(attackerId, anchor, forward, trueRight, up,
                    RibbonPalette.ICE_BLUE_LEFT, 1.80F, 0.28F, -64.0F, 62.0F, -0.32F, 0.42F, 0.24F,
                    clientTick, 4.0F, 0.52F);
            case COMBO_3 -> {
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 1.90F, 0.30F, 58.0F, -58.0F, 0.50F, -0.46F, 0.28F,
                        clientTick, 4.4F, 0.54F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 1.90F, 0.30F, -58.0F, 58.0F, 0.50F, -0.46F, 0.28F,
                        clientTick, 4.4F, 0.54F);
            }
            case COMBO_4 -> {
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 1.75F, 0.24F, 50.0F, -52.0F, 0.32F, -0.24F, 0.22F,
                        clientTick, 4.0F, 0.50F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 1.75F, 0.24F, -50.0F, 52.0F, -0.24F, 0.32F, 0.22F,
                        clientTick + 1L, 4.0F, 0.50F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 1.85F, 0.26F, 56.0F, -56.0F, 0.08F, -0.04F, 0.14F,
                        clientTick + 2L, 4.2F, 0.54F);
            }
            case COMBO_5 -> {
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 2.15F, 0.30F, 165.0F, -165.0F, 0.06F, 0.06F, 0.04F,
                        clientTick, 4.8F, 0.54F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 2.00F, 0.28F, -165.0F, 165.0F, -0.14F, -0.14F, 0.04F,
                        clientTick, 4.8F, 0.54F);
            }
            case COMBO_6 -> {
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 2.15F, 0.36F, 70.0F, -70.0F, 0.66F, -0.58F, 0.34F,
                        clientTick, 5.0F, 0.60F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 2.15F, 0.36F, -70.0F, 70.0F, 0.66F, -0.58F, 0.34F,
                        clientTick, 5.0F, 0.60F);
            }
            case GUILLOTINE_DROP -> {
                addVerticalPlungeRibbon(attackerId, anchor, forward, trueRight, up, 0.26F, RibbonPalette.CRIMSON_RIGHT, clientTick);
                addVerticalPlungeRibbon(attackerId, anchor, forward, trueRight, up, -0.26F, RibbonPalette.ICE_BLUE_LEFT, clientTick);
            }
            case LOW_SLIP_LUNGE -> {
                // Đồng bộ 1:1 với DUAL_SPRINT_THRUST của Togetsu: 2 vệt chém chéo lệch pha Đỏ (Phải->Trái) & Xanh (Trái->Phải)
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 1.95F, 0.32F, 82.0F, -82.0F, 0.28F, -0.22F, 0.12F,
                        clientTick, 5.2F, 0.56F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 1.95F, 0.30F, -82.0F, 82.0F, 0.22F, -0.18F, 0.12F,
                        clientTick + 1L, 5.2F, 0.54F);
            }
            case TWIN_SPIRAL_PIERCE -> {
                addHelixRibbon(attackerId, anchor, forward, trueRight, up, RibbonPalette.CRIMSON_RIGHT, 0.0F, clientTick);
                addHelixRibbon(attackerId, anchor, forward, trueRight, up, RibbonPalette.ICE_BLUE_LEFT, Mth.PI, clientTick);
            }
            case REVERSE_SWEEPING_RETREAT -> {
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 2.25F, 0.30F, 84.0F, -84.0F, -0.10F, -0.10F, 0.16F,
                        clientTick, 5.5F, 0.50F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 2.25F, 0.30F, -84.0F, 84.0F, -0.22F, -0.22F, 0.16F,
                        clientTick, 5.5F, 0.50F);
            }
            case SPINNING_SLASH_DASH -> {
                // Thuần vệt chém mờ xoay Đỏ-Xanh (không vòng phép)
                for (int ring = 0; ring < 3; ring++) {
                    long t = clientTick + ring * 3L;
                    float yOff = 0.10F * (ring - 1);
                    addArcRibbon(attackerId, anchor, forward, trueRight, up,
                            RibbonPalette.CRIMSON_RIGHT, 2.10F, 0.32F, 168.0F, -168.0F, yOff, yOff, 0.10F,
                            t, 5.5F, 0.54F);
                    addArcRibbon(attackerId, anchor, forward, trueRight, up,
                            RibbonPalette.ICE_BLUE_LEFT, 1.98F, 0.30F, -168.0F, 168.0F, -yOff, -yOff, 0.10F,
                            t, 5.5F, 0.54F);
                }
            }
            case SPINNING_SLASH_FINISHER -> {
                // Cú chém chữ X dứt điểm thuần vệt mờ Đỏ-Xanh (không vòng phép)
                float dur = Math.max(6.0F, life);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 2.50F, 0.40F, 78.0F, -78.0F, 0.78F, -0.68F, 0.36F,
                        clientTick, dur, 0.60F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 2.50F, 0.40F, -78.0F, 78.0F, 0.78F, -0.68F, 0.36F,
                        clientTick, dur, 0.60F);
            }
            case DAGGER_DEFLECT_PARRY -> addArcRibbon(attackerId, anchor, forward, trueRight, up,
                    RibbonPalette.ICE_BLUE_LEFT, 1.42F, 0.24F, -52.0F, 52.0F, -0.14F, 0.34F, 0.26F,
                    clientTick, 4.5F, 0.50F);
            case PARRY_LETHAL_COUNTER -> {
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.CRIMSON_RIGHT, 2.05F, 0.34F, 64.0F, -64.0F, 0.54F, -0.44F, 0.30F,
                        clientTick, 5.8F, 0.58F);
                addArcRibbon(attackerId, anchor, forward, trueRight, up,
                        RibbonPalette.ICE_BLUE_LEFT, 2.05F, 0.34F, -64.0F, 64.0F, 0.54F, -0.44F, 0.30F,
                        clientTick, 5.8F, 0.58F);
            }
        }
    }

    // ==================== KNOT BUILDERS ====================

    private static float crescentTaper(float t) {
        return (float) Math.pow(Math.max(0.0F, Mth.sin(t * Mth.PI)), 1.15);
    }

    private static void addArcRibbon(int entityId, Vec3 anchor, Vec3 forward, Vec3 trueRight, Vec3 up,
                                     RibbonPalette palette, float radius, float width,
                                     float startDeg, float endDeg, float yStart, float yEnd, float tilt,
                                     long startTick, float durationTicks, float peakAlpha) {
        int count = 9;
        List<RibbonKnot> knots = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            float t = (float) i / (float) (count - 1);
            float rad = Mth.lerp(t, startDeg, endDeg) * Mth.DEG_TO_RAD;
            float s = Mth.sin(rad);
            float c = Mth.cos(rad);
            float y = Mth.lerp(t, yStart, yEnd) + Mth.sin(t * Mth.PI) * tilt;
            Vec3 p = forward.scale(c * radius).add(trueRight.scale(s * radius)).add(up.scale(y));
            knots.add(new RibbonKnot((float) p.x, (float) p.y, (float) p.z, width * crescentTaper(t)));
        }

        // Đảm bảo tan × bladeUpHint luôn hướng ra ngoài để v=1 là mép lưỡi sắc và v=0 là đuôi mờ
        Vec3 tiltUp = up.add(forward.scale(-0.32)).normalize();
        Vec3 bladeUp = (endDeg > startDeg) ? tiltUp.scale(-1.0) : tiltUp;
        addRibbon(new SlashRibbon(entityId, anchor, knots, palette, startTick, durationTicks, peakAlpha,
                forward, up, bladeUp));
    }

    private static void addVerticalPlungeRibbon(int entityId, Vec3 anchor, Vec3 forward, Vec3 trueRight, Vec3 up,
                                                float rightSign, RibbonPalette palette, long startTick) {
        int count = 7;
        List<RibbonKnot> knots = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            float t = (float) i / (float) (count - 1);
            Vec3 p = forward.scale(0.85 + Math.sin(t * Mth.PI) * 0.52)
                    .add(trueRight.scale(rightSign))
                    .add(up.scale(Mth.lerp(t, 1.20F, -0.72F)));
            knots.add(new RibbonKnot((float) p.x, (float) p.y, (float) p.z, 0.26F * crescentTaper(t)));
        }
        // Với tan ~ -up, (-up) × (-trueRight) = +forward hướng về phía trước
        addRibbon(new SlashRibbon(entityId, anchor, knots, palette, startTick, 5.5F, 0.56F,
                forward, up, trueRight.scale(-1.0)));
    }

    private static void addHelixRibbon(int entityId, Vec3 anchor, Vec3 forward, Vec3 trueRight, Vec3 up,
                                       RibbonPalette palette, float phaseRad, long startTick) {
        int count = 14;
        List<RibbonKnot> knots = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            float t = (float) i / (float) (count - 1);
            float ang = phaseRad + t * Mth.TWO_PI * 1.5F;
            float r = 0.54F * (1.0F - t * 0.22F);
            Vec3 p = forward.scale(t * 4.4)
                    .add(trueRight.scale(Math.cos(ang) * r))
                    .add(up.scale(Math.sin(ang) * r));
            knots.add(new RibbonKnot((float) p.x, (float) p.y, (float) p.z, 0.22F * crescentTaper(t)));
        }
        // Dọc xoắn ốc thuận (trueRight, up), tan × (-forward) luôn hướng thẳng ra ngoài theo bán kính
        addRibbon(new SlashRibbon(entityId, anchor, knots, palette, startTick, 6.0F, 0.50F,
                forward, up, forward.scale(-1.0)));
    }

    // ==================== WORLD RENDER (SINGLE SMOOTH MOTION-BLUR PASS) ====================

    // Reusable scratch arrays for zero-allocation smooth fractional ribbon rendering
    private static final int MAX_SAMPLE_VERTS = 96;
    private static final float[] SCRATCH_CX = new float[MAX_SAMPLE_VERTS];
    private static final float[] SCRATCH_CY = new float[MAX_SAMPLE_VERTS];
    private static final float[] SCRATCH_CZ = new float[MAX_SAMPLE_VERTS];
    private static final float[] SCRATCH_SX = new float[MAX_SAMPLE_VERTS];
    private static final float[] SCRATCH_SY = new float[MAX_SAMPLE_VERTS];
    private static final float[] SCRATCH_SZ = new float[MAX_SAMPLE_VERTS];
    private static final float[] SCRATCH_W = new float[MAX_SAMPLE_VERTS];
    private static final float[] SCRATCH_U = new float[MAX_SAMPLE_VERTS];
    private static final int[] SCRATCH_OUT_A = new int[MAX_SAMPLE_VERTS];
    private static final int[] SCRATCH_IN_A = new int[MAX_SAMPLE_VERTS];
    private static final int[] SCRATCH_OUT_R = new int[MAX_SAMPLE_VERTS];
    private static final int[] SCRATCH_OUT_G = new int[MAX_SAMPLE_VERTS];
    private static final int[] SCRATCH_OUT_B = new int[MAX_SAMPLE_VERTS];

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        if (RIBBONS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Camera camera = context.camera();
        Vec3 camPos = camera.getPosition();
        MultiBufferSource buffers = context.consumers();
        PoseStack poseStack = context.matrixStack();
        if (buffers == null || poseStack == null) return;

        RIBBONS.removeIf(r -> ((clientTick - r.startTick) + partialTick) >= r.durationTicks);
        if (RIBBONS.isEmpty()) return;

        VertexConsumer bodyVc = buffers.getBuffer(RibbonRenderTypes.RIBBON_BODY);
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < RIBBONS.size(); i++) {
            drawRibbon(bodyVc, pose, mc, camera, camPos, RIBBONS.get(i), clientTick, partialTick);
        }
    }

    private static void drawRibbon(VertexConsumer vc, PoseStack.Pose pose, Minecraft mc, Camera camera, Vec3 camPos,
                                   SlashRibbon r, long clientTick, float partialTick) {
        int n = r.knotCount;
        if (n < 2) return;
        float age = (clientTick - r.startTick) + partialTick;
        if (age < 0.0F || age >= r.durationTicks) return;

        float lifeFrac = age / r.durationTicks;
        float revealMax = Mth.lerp(SmoothAnimMath.easeOutQuart(Mth.clamp(lifeFrac / 0.34F, 0.0F, 1.0F)), 0.22F, 1.0F);
        float revealMin = SmoothAnimMath.smoothstep(Mth.clamp((lifeFrac - 0.16F) / 0.78F, 0.0F, 1.0F)) * 0.86F;
        float fade = lifeFrac > 0.32F
                ? SmoothAnimMath.smoothstep(Mth.clamp(1.0F - (lifeFrac - 0.32F) / 0.68F, 0.0F, 1.0F))
                : 1.0F;
        float baseAlpha = r.peakAlpha * fade;
        if (baseAlpha <= 0.015F || revealMax <= revealMin + 0.01F) return;

        boolean isLocalFp = mc.options.getCameraType().isFirstPerson()
                && mc.player != null
                && r.followEntityId == mc.player.getId();

        float ox, oy, oz, coordScale;
        if (isLocalFp) {
            ox = r.fpOffX;
            oy = r.fpOffY;
            oz = r.fpOffZ;
            coordScale = 0.62F;
        } else {
            double ax = r.anchorX, ay = r.anchorY, az = r.anchorZ;
            if (r.followEntityId != -1 && mc.level != null) {
                Entity ent = mc.level.getEntity(r.followEntityId);
                if (ent != null) {
                    ax = SmoothAnimMath.lerp(partialTick, ent.xo, ent.getX());
                    ay = SmoothAnimMath.lerp(partialTick, ent.yo, ent.getY()) + ent.getBbHeight() * 0.56;
                    az = SmoothAnimMath.lerp(partialTick, ent.zo, ent.getZ());
                }
            }
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, ax, ay, az, 4.8, 76.0)) {
                return;
            }
            ox = (float) (ax - camPos.x);
            oy = (float) (ay - camPos.y);
            oz = (float) (az - camPos.z);
            coordScale = 1.0F;
        }

        // Smooth fractional sampling between revealMin and revealMax (eliminates discrete Math.round knot pop!)
        float fMin = revealMin * (n - 1);
        float fMax = revealMax * (n - 1);
        int firstInterior = (int) Math.floor(fMin) + 1;
        int lastInterior = (int) Math.ceil(fMax) - 1;
        int vertCount = 0;

        // 1. Exact interpolated tail vertex at fMin
        vertCount = sampleFractionalKnot(r, fMin, coordScale, ox, oy, oz, vertCount);
        // 2. Interior precomputed Catmull-Rom knots
        for (int idx = firstInterior; idx <= lastInterior && vertCount < MAX_SAMPLE_VERTS - 1; idx++) {
            SCRATCH_CX[vertCount] = ox + r.kx[idx] * coordScale;
            SCRATCH_CY[vertCount] = oy + r.ky[idx] * coordScale;
            SCRATCH_CZ[vertCount] = oz + r.kz[idx] * coordScale;
            SCRATCH_SX[vertCount] = r.sx[idx];
            SCRATCH_SY[vertCount] = r.sy[idx];
            SCRATCH_SZ[vertCount] = r.sz[idx];
            SCRATCH_W[vertCount] = r.kw[idx] * coordScale;
            SCRATCH_U[vertCount] = (idx - fMin) / (fMax - fMin);
            vertCount++;
        }
        // 3. Exact interpolated head vertex at fMax
        vertCount = sampleFractionalKnot(r, fMax, coordScale, ox, oy, oz, vertCount);
        if (vertCount < 2) return;
        SCRATCH_U[0] = 0.0F;
        SCRATCH_U[vertCount - 1] = 1.0F;

        RibbonPalette pal = r.palette;
        for (int j = 0; j < vertCount; j++) {
            float u = Mth.clamp(SCRATCH_U[j], 0.0F, 1.0F);
            SCRATCH_U[j] = u;
            float endPinch = Mth.clamp(Mth.sin(u * Mth.PI) * 1.45F, 0.0F, 1.0F);
            SCRATCH_W[j] *= endPinch;

            float lenAlpha = (u <= 0.001F || u >= 0.999F)
                    ? 0.0F
                    : Mth.clamp((float) (Math.pow(u, 1.35) * Math.pow(1.0F - u, 0.45) / 0.3634), 0.0F, 1.0F);
            int aOut = Mth.clamp(Math.round(baseAlpha * lenAlpha * 255.0F), 0, 255);
            SCRATCH_OUT_A[j] = aOut;
            SCRATCH_IN_A[j] = Math.round(aOut * 0.20F);

            float tipLift = 0.28F * u;
            float baseR = Mth.lerp(u, pal.tailR, pal.midR);
            float baseG = Mth.lerp(u, pal.tailG, pal.midG);
            float baseB = Mth.lerp(u, pal.tailB, pal.midB);
            SCRATCH_OUT_R[j] = Math.round(Mth.lerp(tipLift, baseR, pal.coreR));
            SCRATCH_OUT_G[j] = Math.round(Mth.lerp(tipLift, baseG, pal.coreG));
            SCRATCH_OUT_B[j] = Math.round(Mth.lerp(tipLift, baseB, pal.coreB));
        }

        int tr = pal.tailR;
        int tg = pal.tailG;
        int tb = pal.tailB;
        int segCount = vertCount - 1;
        for (int j = 0; j < segCount; j++) {
            int j1 = j + 1;
            float w0 = SCRATCH_W[j];
            float w1 = SCRATCH_W[j1];
            float cx0 = SCRATCH_CX[j], cy0 = SCRATCH_CY[j], cz0 = SCRATCH_CZ[j];
            float cx1 = SCRATCH_CX[j1], cy1 = SCRATCH_CY[j1], cz1 = SCRATCH_CZ[j1];
            float sx0 = SCRATCH_SX[j] * w0, sy0 = SCRATCH_SY[j] * w0, sz0 = SCRATCH_SZ[j] * w0;
            float sx1 = SCRATCH_SX[j1] * w1, sy1 = SCRATCH_SY[j1] * w1, sz1 = SCRATCH_SZ[j1] * w1;

            // v = 0 (mép trong mờ tan dần), v = 1 (mép ngoài lưỡi kiếm sắc nét)
            VfxRenderHelper.addVertex(vc, pose, cx0 - sx0, cy0 - sy0, cz0 - sz0,
                    tr, tg, tb, SCRATCH_IN_A[j], SCRATCH_U[j], 0.0F, 0.0F, 1.0F, 0.0F);
            VfxRenderHelper.addVertex(vc, pose, cx0 + sx0, cy0 + sy0, cz0 + sz0,
                    SCRATCH_OUT_R[j], SCRATCH_OUT_G[j], SCRATCH_OUT_B[j], SCRATCH_OUT_A[j], SCRATCH_U[j], 1.0F, 0.0F, 1.0F, 0.0F);
            VfxRenderHelper.addVertex(vc, pose, cx1 + sx1, cy1 + sy1, cz1 + sz1,
                    SCRATCH_OUT_R[j1], SCRATCH_OUT_G[j1], SCRATCH_OUT_B[j1], SCRATCH_OUT_A[j1], SCRATCH_U[j1], 1.0F, 0.0F, 1.0F, 0.0F);
            VfxRenderHelper.addVertex(vc, pose, cx1 - sx1, cy1 - sy1, cz1 - sz1,
                    tr, tg, tb, SCRATCH_IN_A[j1], SCRATCH_U[j1], 0.0F, 0.0F, 1.0F, 0.0F);
        }
    }

    private static int sampleFractionalKnot(SlashRibbon r, float fIdx, float coordScale,
                                            float ox, float oy, float oz, int slot) {
        if (slot >= MAX_SAMPLE_VERTS) return slot;
        int n = r.knotCount;
        int i0 = Mth.clamp((int) Math.floor(fIdx), 0, n - 1);
        int i1 = Math.min(n - 1, i0 + 1);
        float frac = fIdx - i0;
        SCRATCH_CX[slot] = ox + Mth.lerp(frac, r.kx[i0], r.kx[i1]) * coordScale;
        SCRATCH_CY[slot] = oy + Mth.lerp(frac, r.ky[i0], r.ky[i1]) * coordScale;
        SCRATCH_CZ[slot] = oz + Mth.lerp(frac, r.kz[i0], r.kz[i1]) * coordScale;
        float sX = Mth.lerp(frac, r.sx[i0], r.sx[i1]);
        float sY = Mth.lerp(frac, r.sy[i0], r.sy[i1]);
        float sZ = Mth.lerp(frac, r.sz[i0], r.sz[i1]);
        float sLenSq = sX * sX + sY * sY + sZ * sZ;
        if (sLenSq > 1.0E-6F) {
            float inv = 1.0F / Mth.sqrt(sLenSq);
            sX *= inv; sY *= inv; sZ *= inv;
        }
        SCRATCH_SX[slot] = sX;
        SCRATCH_SY[slot] = sY;
        SCRATCH_SZ[slot] = sZ;
        SCRATCH_W[slot] = Mth.lerp(frac, r.kw[i0], r.kw[i1]) * coordScale;
        return slot + 1;
    }

    private static List<RibbonKnot> subdivideCatmullRom(List<RibbonKnot> pts, int subdivs) {
        int n = pts.size();
        List<RibbonKnot> out = new ArrayList<>((n - 1) * subdivs + 1);
        for (int i = 0; i < n - 1; i++) {
            RibbonKnot p0 = pts.get(Math.max(0, i - 1));
            RibbonKnot p1 = pts.get(i);
            RibbonKnot p2 = pts.get(i + 1);
            RibbonKnot p3 = pts.get(Math.min(n - 1, i + 2));
            for (int s = 0; s < subdivs; s++) {
                float t = (float) s / (float) subdivs;
                out.add(catmull(p0, p1, p2, p3, t));
            }
        }
        out.add(pts.get(n - 1));
        return out;
    }

    private static RibbonKnot catmull(RibbonKnot p0, RibbonKnot p1, RibbonKnot p2, RibbonKnot p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        float x = 0.5F * ((2.0F * p1.x) + (-p0.x + p2.x) * t
                + (2.0F * p0.x - 5.0F * p1.x + 4.0F * p2.x - p3.x) * t2
                + (-p0.x + 3.0F * p1.x - 3.0F * p2.x + p3.x) * t3);
        float y = 0.5F * ((2.0F * p1.y) + (-p0.y + p2.y) * t
                + (2.0F * p0.y - 5.0F * p1.y + 4.0F * p2.y - p3.y) * t2
                + (-p0.y + 3.0F * p1.y - 3.0F * p2.y + p3.y) * t3);
        float z = 0.5F * ((2.0F * p1.z) + (-p0.z + p2.z) * t
                + (2.0F * p0.z - 5.0F * p1.z + 4.0F * p2.z - p3.z) * t2
                + (-p0.z + 3.0F * p1.z - 3.0F * p2.z + p3.z) * t3);
        float w = Mth.lerp(t, p1.halfWidth, p2.halfWidth);
        return new RibbonKnot(x, y, z, w);
    }
}

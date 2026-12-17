package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordVfxS2CPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 100% Zero-Allocation World VFX Pool for **Băng Hồn Cổ Kiếm**:
 *  - Pre-allocated ring buffers for 3D Ice Crescent Slash Arcs (`7 ticks` fade-out, `FULL_BRIGHT`)
 *  - Pre-allocated pool for Spirit Formation Rings & Grand Frost Shockwaves (`Y + 0.04F`, `entityCutoutNoCull`)
 *  - Pre-allocated ribbon trail buffers for Riding Sword Dual Ribbons & Flying/Guard Sword Streaks!
 */
public final class FrostSwordVfxRenderer {
    public static final ResourceLocation FORMATION_TEX = AbyssalRpgMod.id("textures/vfx/frost_sword_formation.png");
    public static final ResourceLocation SLASH_TEX = AbyssalRpgMod.id("textures/vfx/frost_sword_slash.png");

    public static final RenderType FORMATION_CUTOUT = RenderType.entityCutoutNoCull(FORMATION_TEX);
    public static final RenderType FORMATION_TRANSLUCENT = RenderType.entityTranslucentEmissive(FORMATION_TEX);
    public static final RenderType SLASH_EMISSIVE = RenderType.entityTranslucentEmissive(SLASH_TEX);
    public static final RenderType RIBBON_EYES = RenderType.eyes(SLASH_TEX);

    // 1. Pre-allocated Slash Arc Pool (zero allocations during gameplay!)
    private static final int MAX_SLASHES = 32;
    private static final class SlashEntry {
        boolean active;
        double x, y, z;
        float yawDeg, pitchDeg, rollDeg, radius;
        long startTick;
        float durationTicks;
    }
    private static final SlashEntry[] SLASH_POOL = new SlashEntry[MAX_SLASHES];
    private static int slashCursor = 0;

    // 2. Pre-allocated Formation / Shockwave Ring Pool
    private static final int MAX_RINGS = 24;
    private static final class RingEntry {
        boolean active;
        boolean vertical;
        double x, y, z;
        float yawDeg, pitchDeg;
        float startRadius, endRadius;
        long startTick;
        float durationTicks;
    }
    private static final RingEntry[] RING_POOL = new RingEntry[MAX_RINGS];
    private static int ringCursor = 0;

    // 3. Pre-allocated Ribbon Trails (Flight Dual Trails + Flying/Guard Sword Trails)
    private static final int MAX_TRAILS = 16;
    private static final int TRAIL_POINTS = 14;
    private static final class RibbonTrail {
        int keyId = Integer.MIN_VALUE;
        long lastTick = -1000L;
        int count = 0;
        int head = 0;
        boolean boosted = false;
        final double[] px = new double[TRAIL_POINTS];
        final double[] py = new double[TRAIL_POINTS];
        final double[] pz = new double[TRAIL_POINTS];
        final float[] nx = new float[TRAIL_POINTS];
        final float[] ny = new float[TRAIL_POINTS];
        final float[] nz = new float[TRAIL_POINTS];
    }
    private static final RibbonTrail[] TRAILS = new RibbonTrail[MAX_TRAILS];

    static {
        for (int i = 0; i < MAX_SLASHES; i++) SLASH_POOL[i] = new SlashEntry();
        for (int i = 0; i < MAX_RINGS; i++) RING_POOL[i] = new RingEntry();
        for (int i = 0; i < MAX_TRAILS; i++) TRAILS[i] = new RibbonTrail();
    }

    private FrostSwordVfxRenderer() {}

    public static void clear() {
        for (SlashEntry s : SLASH_POOL) s.active = false;
        for (RingEntry r : RING_POOL) r.active = false;
        for (RibbonTrail t : TRAILS) {
            t.keyId = Integer.MIN_VALUE;
            t.count = 0;
        }
    }

    public static void handlePayload(FrostSwordVfxS2CPayload p, long tick) {
        switch (p.kind()) {
            case FrostSwordVfxS2CPayload.VFX_SLASH_ARC_HORIZ,
                 FrostSwordVfxS2CPayload.VFX_SLASH_ARC_DIAG,
                 FrostSwordVfxS2CPayload.VFX_GUARD_SLASH -> {
                SlashEntry s = SLASH_POOL[slashCursor++ & (MAX_SLASHES - 1)];
                s.active = true;
                s.x = p.x(); s.y = p.y(); s.z = p.z();
                s.yawDeg = p.yawDeg(); s.pitchDeg = p.pitchDeg(); s.rollDeg = p.rollDeg();
                s.radius = p.scale();
                s.startTick = tick;
                s.durationTicks = 11.0F; // Crisp 11-tick crescent linger matched to readable sword arc!
            }
            case FrostSwordVfxS2CPayload.VFX_MOUNT_RING ->
                spawnRing(false, p.x(), p.y() + 0.04, p.z(), p.yawDeg(), 0.0F, 0.5F, p.scale(), tick, 14.0F);
            case FrostSwordVfxS2CPayload.VFX_BOOST_RING ->
                spawnRing(true, p.x(), p.y(), p.z(), p.yawDeg(), p.pitchDeg(), 0.45F, p.scale(), tick, 14.0F);
            case FrostSwordVfxS2CPayload.VFX_PIERCE_CHARGE_RING ->
                spawnRing(true, p.x(), p.y(), p.z(), p.yawDeg(), p.pitchDeg(), 0.25F, p.scale(), tick, 9.0F);
            case FrostSwordVfxS2CPayload.VFX_PIERCE_BURST -> {
                spawnRing(true, p.x(), p.y(), p.z(), p.yawDeg(), p.pitchDeg(), 0.4F, p.scale() * 1.15F, tick, 8.0F);
                SlashEntry s = SLASH_POOL[slashCursor++ & (MAX_SLASHES - 1)];
                s.active = true;
                s.x = p.x(); s.y = p.y(); s.z = p.z();
                s.yawDeg = p.yawDeg(); s.pitchDeg = p.pitchDeg(); s.rollDeg = 90.0F;
                s.radius = p.scale();
                s.startTick = tick;
                s.durationTicks = 11.0F;
            }
            case FrostSwordVfxS2CPayload.VFX_MYRIAD_GRAND_IMPACT -> {
                spawnRing(false, p.x(), p.y() + 0.04, p.z(), p.yawDeg(), 0.0F, 1.0F, p.scale(), tick, 18.0F);
                spawnRing(false, p.x(), p.y() + 0.25, p.z(), -p.yawDeg(), 0.0F, 0.6F, p.scale() * 0.72F, tick, 14.0F);
            }
            default -> {}
        }
    }

    private static void spawnRing(boolean vertical, double x, double y, double z,
                                  float yaw, float pitch, float r0, float r1, long tick, float dur) {
        RingEntry r = RING_POOL[ringCursor++ & (MAX_RINGS - 1)];
        r.active = true;
        r.vertical = vertical;
        r.x = x; r.y = y; r.z = z;
        r.yawDeg = yaw; r.pitchDeg = pitch;
        r.startRadius = r0; r.endRadius = r1;
        r.startTick = tick;
        r.durationTicks = dur;
    }

    public static void recordFlightTrail(int keyId, double x, double y, double z,
                                         float sideX, float sideY, float sideZ, boolean boosted) {
        long tick = FrostSwordClientState.getClientTick();
        RibbonTrail trail = findOrAllocateTrail(keyId, tick);
        trail.boosted = boosted;
        trail.lastTick = tick;
        trail.head = (trail.head + 1) % TRAIL_POINTS;
        trail.px[trail.head] = x;
        trail.py[trail.head] = y;
        trail.pz[trail.head] = z;
        trail.nx[trail.head] = sideX;
        trail.ny[trail.head] = sideY;
        trail.nz[trail.head] = sideZ;
        if (trail.count < TRAIL_POINTS) trail.count++;
    }

    public static void recordFlyingSwordPoint(int entityId, double x, double y, double z,
                                              float dx, float dy, float dz, boolean phantom) {
        // Compute a perpendicular ribbon normal cleanly without allocations
        float sx = -dz;
        float sz = dx;
        float len = Mth.sqrt(sx * sx + sz * sz);
        if (len < 1e-4F) { sx = 1.0F; sz = 0.0F; } else { sx /= len; sz /= len; }
        recordFlightTrail(100000 + entityId, x, y, z, sx, 0.15F, sz, !phantom);
    }

    private static RibbonTrail findOrAllocateTrail(int keyId, long tick) {
        RibbonTrail oldest = TRAILS[0];
        for (RibbonTrail t : TRAILS) {
            if (t.keyId == keyId) {
                if (tick - t.lastTick > 6L) {
                    t.count = 0; // Reset cleanly after gap so no giant teleport ribbon!
                }
                return t;
            }
            if (t.lastTick < oldest.lastTick) oldest = t;
        }
        oldest.keyId = keyId;
        oldest.count = 0;
        oldest.head = 0;
        return oldest;
    }

    public static void renderWorld(WorldRenderContext ctx) {
        MultiBufferSource buffers = ctx.consumers();
        PoseStack poseStack = ctx.matrixStack();
        if (buffers == null || poseStack == null) return;

        Camera cam = ctx.camera();
        Vec3 camPos = cam.getPosition();
        float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
        long nowTick = FrostSwordClientState.getClientTick();

        renderSlashes(poseStack, buffers, camPos, nowTick, pt);
        renderRings(poseStack, buffers, camPos, nowTick, pt);
        renderRibbons(poseStack, buffers, camPos, nowTick);
    }

    private static void renderSlashes(PoseStack poseStack, MultiBufferSource buffers, Vec3 camPos, long nowTick, float pt) {
        VertexConsumer vc = null;
        for (SlashEntry s : SLASH_POOL) {
            if (!s.active) continue;
            float elapsed = (nowTick - s.startTick) + pt;
            if (elapsed >= s.durationTicks || elapsed < 0.0F) {
                s.active = false;
                continue;
            }
            if (vc == null) vc = buffers.getBuffer(SLASH_EMISSIVE);
            float p = elapsed / s.durationTicks;
            float fade = 1.0F - p * p;
            int alpha = Mth.clamp(Math.round(fade * 240.0F), 0, 255);
            float rOuter = s.radius * (0.85F + 0.30F * p);
            float rInner = rOuter * 0.42F;

            poseStack.pushPose();
            poseStack.translate(s.x - camPos.x, s.y - camPos.y, s.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-s.yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(s.pitchDeg));
            poseStack.mulPose(Axis.ZP.rotationDegrees(s.rollDeg));

            PoseStack.Pose pose = poseStack.last();
            int segs = 12;
            float startAng = -1.65F;
            float sweep = 3.30F * Mth.clamp(0.45F + p * 0.9F, 0.0F, 1.0F);
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float a0 = startAng + u0 * sweep;
                float a1 = startAng + u1 * sweep;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

                emitV(vc, pose, s0 * rInner, 0.0F, c0 * rInner, 92, 225, 255, alpha / 3, u0, 0.0F);
                emitV(vc, pose, s0 * rOuter, 0.0F, c0 * rOuter, 210, 250, 255, alpha, u0, 1.0F);
                emitV(vc, pose, s1 * rOuter, 0.0F, c1 * rOuter, 210, 250, 255, alpha, u1, 1.0F);
                emitV(vc, pose, s1 * rInner, 0.0F, c1 * rInner, 92, 225, 255, alpha / 3, u1, 0.0F);
            }
            poseStack.popPose();
        }
    }

    private static void renderRings(PoseStack poseStack, MultiBufferSource buffers, Vec3 camPos, long nowTick, float pt) {
        // Đã xóa toàn bộ vòng trận phép thuật.
        for (RingEntry r : RING_POOL) {
            r.active = false;
        }
    }

    private static void renderRibbons(PoseStack poseStack, MultiBufferSource buffers, Vec3 camPos, long nowTick) {
        VertexConsumer vc = null;
        for (RibbonTrail t : TRAILS) {
            if (t.count < 2) continue;
            if (nowTick - t.lastTick > 10L) {
                t.count = 0;
                continue;
            }
            if (vc == null) vc = buffers.getBuffer(RIBBON_EYES);
            PoseStack.Pose pose = poseStack.last();
            float halfW = t.boosted ? 0.16F : 0.10F;

            for (int i = 0; i < t.count - 1; i++) {
                int idx0 = Math.floorMod(t.head - i, TRAIL_POINTS);
                int idx1 = Math.floorMod(t.head - i - 1, TRAIL_POINTS);
                float f0 = 1.0F - (i / (float) (t.count - 1));
                float f1 = 1.0F - ((i + 1) / (float) (t.count - 1));
                int a0 = Mth.clamp(Math.round(f0 * f0 * 210.0F), 0, 255);
                int a1 = Mth.clamp(Math.round(f1 * f1 * 210.0F), 0, 255);

                float x0 = (float) (t.px[idx0] - camPos.x);
                float y0 = (float) (t.py[idx0] - camPos.y);
                float z0 = (float) (t.pz[idx0] - camPos.z);
                float x1 = (float) (t.px[idx1] - camPos.x);
                float y1 = (float) (t.py[idx1] - camPos.y);
                float z1 = (float) (t.pz[idx1] - camPos.z);

                float w0 = halfW * f0;
                float w1 = halfW * f1;
                float ox0 = t.nx[idx0] * w0, oy0 = t.ny[idx0] * w0, oz0 = t.nz[idx0] * w0;
                float ox1 = t.nx[idx1] * w1, oy1 = t.ny[idx1] * w1, oz1 = t.nz[idx1] * w1;

                int r = t.boosted ? 185 : 108;
                int g = t.boosted ? 248 : 230;
                int b = 255;

                emitV(vc, pose, x0 - ox0, y0 - oy0, z0 - oz0, r, g, b, a0, 0.5F, 0.05F);
                emitV(vc, pose, x0 + ox0, y0 + oy0, z0 + oz0, 235, 252, 255, a0, 0.5F, 0.95F);
                emitV(vc, pose, x1 + ox1, y1 + oy1, z1 + oz1, 235, 252, 255, a1, 0.5F, 0.95F);
                emitV(vc, pose, x1 - ox1, y1 - oy1, z1 - oz1, r, g, b, a1, 0.5F, 0.05F);
            }
        }
    }

    /** Shared zero-alloc quad emitter for Bagua Sword-Formation circles (used by Myriad Formation & Ride Layer too!). */
    public static void drawFlatFormationQuad(VertexConsumer vc, PoseStack.Pose pose, float r,
                                             int red, int green, int blue, int alpha) {
        emitV(vc, pose, -r, 0.0F, -r, red, green, blue, alpha, 0.0F, 0.0F);
        emitV(vc, pose, -r, 0.0F, +r, red, green, blue, alpha, 0.0F, 1.0F);
        emitV(vc, pose, +r, 0.0F, +r, red, green, blue, alpha, 1.0F, 1.0F);
        emitV(vc, pose, +r, 0.0F, -r, red, green, blue, alpha, 1.0F, 0.0F);
    }

    private static void emitV(VertexConsumer vc, PoseStack.Pose pose,
                              float x, float y, float z,
                              int r, int g, int b, int a, float u, float v) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}

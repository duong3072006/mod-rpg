package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.entity.boss.wezaemon.WezaemonBossEntity;
import com.abyssalrpg.entity.boss.wezaemon.WezaemonEventS2CPayload;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 100% Zero-Allocation, **ZERO Magic Circle** Anime Sakuga World VFX Pool & Live Boss Aura Renderer:
 * - Pooled Effects: `AnimeSlashArcRenderer` 5-6t razor crescent ribbons, Burst Dash leg wind-streaks + 4t afterimage,
 *   4-point Iaido Tsuba cross star-glint, Radial Air-Tear Strips, Tenki Yohou Air-Dome, Kasairyu Jagged Lava Fissures,
 *   Perfect Parry Cross Impact Flash + 12 metallic sparks, Ohshike Air Cone, and Kirin jagged lightning burst!
 * - Live Boss Auras: Nyudo-Gumo fist wind suction, Raisho blade lightning, Ohshike arm air cone,
 *   Tenki Yohou chest suction streaks, Seiten Taisei rising cyan ki + crimson lightning, and Tensei 3-spiral blade vortex!
 */
public final class WezaemonVfxRenderer {
    private static final int MAX_EVENTS = 48;
    private static final class VfxEntry {
        boolean active;
        int kind, extra;
        double x, y, z;
        float p1, p2, p3, p4;
        long startTick;
        float durTicks;
    }
    private static final VfxEntry[] POOL = new VfxEntry[MAX_EVENTS];
    private static int poolCursor = 0;

    // Sword-tip ribbon ring buffer (zero allocation!)
    private static final int TRAIL_PTS = 12;
    private static int trailEntityId = -1;
    private static long trailLastTick = -1000L;
    private static int trailCount = 0;
    private static int trailHead = 0;
    private static boolean trailHot = false;
    private static final double[] TX = new double[TRAIL_PTS];
    private static final double[] TY = new double[TRAIL_PTS];
    private static final double[] TZ = new double[TRAIL_PTS];

    private static long clientTick = 0L;

    static {
        for (int i = 0; i < MAX_EVENTS; i++) POOL[i] = new VfxEntry();
    }

    private WezaemonVfxRenderer() {}

    public static void tickClient() {
        clientTick++;
    }

    public static void clearAll() {
        for (VfxEntry e : POOL) e.active = false;
        trailCount = 0;
        trailEntityId = -1;
        WezaemonHudOverlay.clearAll();
        WezaemonTenseiCamera.stopAll();
    }

    public static void handlePayload(WezaemonEventS2CPayload p) {
        if (p.kind() == WezaemonEventS2CPayload.EVT_TENSEI_HUD) {
            WezaemonHudOverlay.onTenseiEvent(p);
            return;
        }
        VfxEntry e = POOL[poolCursor];
        poolCursor = (poolCursor + 1) % MAX_EVENTS;
        e.active = true;
        e.kind = p.kind();
        e.extra = p.extra();
        e.x = p.x(); e.y = p.y(); e.z = p.z();
        e.p1 = p.p1(); e.p2 = p.p2(); e.p3 = p.p3(); e.p4 = p.p4();
        e.startTick = clientTick;
        e.durTicks = switch (p.kind()) {
            case WezaemonEventS2CPayload.EVT_SLASH_ARC      -> 5.5F; // Razor crisp 5-6t anime slash!
            case WezaemonEventS2CPayload.EVT_AFTERIMAGE     -> 4.0F; // Crisp 4t dash afterimage + leg wind streaks!
            case WezaemonEventS2CPayload.EVT_IAIDO_GLINT    -> 4.0F; // 4t cross star-glint on tsuba!
            case WezaemonEventS2CPayload.EVT_SHOCKWAVE      -> p.extra() == 1 ? 8.0F : (p.extra() == 2 ? 22.0F : 10.0F);
            case WezaemonEventS2CPayload.EVT_LIGHTNING_BOLT -> 5.0F;
            case WezaemonEventS2CPayload.EVT_KIRIN_EVENT    -> 14.0F;
            case WezaemonEventS2CPayload.EVT_BLADE_SHATTER  -> 18.0F;
            case WezaemonEventS2CPayload.EVT_PALM_REPEL     -> 8.0F;
            default -> 8.0F;
        };
    }

    public static void recordSwordTip(int entityId, double x, double y, double z, boolean hot) {
        if (entityId != trailEntityId || (clientTick - trailLastTick) > 3L) {
            trailEntityId = entityId;
            trailCount = 0;
            trailHead = 0;
        }
        trailLastTick = clientTick;
        trailHot = hot;
        TX[trailHead] = x;
        TY[trailHead] = y;
        TZ[trailHead] = z;
        trailHead = (trailHead + 1) % TRAIL_PTS;
        if (trailCount < TRAIL_PTS) trailCount++;
    }

    public static void renderWorld(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        PoseStack ps = ctx.matrixStack();
        MultiBufferSource buf = ctx.consumers();
        if (ps == null || buf == null) return;

        float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
        double exactTick = clientTick + pt;
        Camera cam = ctx.camera();
        Vec3 camPos = cam.getPosition();

        ps.pushPose();
        ps.translate(-camPos.x, -camPos.y, -camPos.z);

        // Single RT_GLOW batch across all Sakuga world VFX (maximum batching + zero buffer flush bugs!)
        VertexConsumer vc = buf.getBuffer(WezaemonHazardRenderer.RT_GLOW);

        // 1. Pooled Sakuga VFX Events with strict 68b Distance Culling (ZERO circles!)
        double cx = camPos.x, cy = camPos.y, cz = camPos.z;
        for (int i = 0; i < MAX_EVENTS; i++) {
            VfxEntry e = POOL[i];
            if (!e.active) continue;
            float elapsed = (float) (exactTick - e.startTick);
            if (elapsed >= e.durTicks) {
                e.active = false;
                continue;
            }
            double ddx = e.x - cx, ddy = e.y - cy, ddz = e.z - cz;
            if (ddx * ddx + ddy * ddy + ddz * ddz > 68.0 * 68.0) continue;
            float prog = Mth.clamp(elapsed / e.durTicks, 0.0F, 1.0F);
            renderEntry(vc, e, prog, ps);
        }

        // 2. Camera-Facing Tapered Sword-Tip Ribbon (crisp in BOTH vertical & horizontal slashes!)
        if (trailCount >= 2 && (clientTick - trailLastTick) <= 3L) {
            renderSwordTrail(vc, ps, cx, cy, cz);
        }

        // 3. Live Procedural Sakuga Boss Auras with 2-Tier Distance LOD (<40b full, 40..68b light, >68b culled!)
        renderLiveBossAuras(vc, mc, pt, (float) exactTick, ps, cx, cy, cz);

        ps.popPose();
    }

    private static void renderEntry(VertexConsumer vc, VfxEntry e, float p, PoseStack ps) {
        float fade = 1.0F - SmoothAnimMath.easeInQuad(p);
        ps.pushPose();
        ps.translate(e.x, e.y, e.z);

        switch (e.kind) {
            case WezaemonEventS2CPayload.EVT_SLASH_ARC -> {
                ps.mulPose(Axis.YP.rotationDegrees(-e.p1 + 90.0F));
                ps.mulPose(Axis.ZP.rotationDegrees(e.p2));
                ps.mulPose(Axis.XP.rotationDegrees(e.p3));
                float r = e.p4 * (0.88F + 0.22F * SmoothAnimMath.easeOutQuint(p));
                Matrix4f m = ps.last().pose();
                AnimeSlashArcRenderer.drawAnimeSlashRibbon(vc, m, r, Mth.PI * 1.18F, Math.max(0.55F, r * 0.24F), p, e.extra);
            }
            case WezaemonEventS2CPayload.EVT_AFTERIMAGE -> {
                // 4-tick crisp pale-cyan samurai silhouette + 2 razor white wind streaks along spring legs!
                ps.mulPose(Axis.YP.rotationDegrees(-e.p1));
                Matrix4f m = ps.last().pose();
                int aGhost = AnimeSlashArcRenderer.clamp255(fade * e.p3 * 135.0F);
                WezaemonHazardRenderer.drawBox(vc, m, -0.26F, 0.05F, -0.16F, 0.26F, 1.38F, 0.16F, 136, 244, 255, aGhost);
                WezaemonHazardRenderer.drawBox(vc, m, -0.38F, 1.38F, -0.22F, 0.38F, 2.18F, 0.22F, 212, 250, 255, aGhost);
                WezaemonHazardRenderer.drawBox(vc, m, -0.18F, 2.18F, -0.18F, 0.18F, 2.62F, 0.18F, 240, 254, 255, aGhost);
                // 2 crisp white wind-streak ribbons trailing backward off both spring-coil calves!
                int aWind = AnimeSlashArcRenderer.clamp255(fade * 220.0F);
                float tailLen = 2.6F + p * 1.6F;
                AnimeSlashArcRenderer.drawBeamSegment(vc, m, -0.22F, 0.45F, 0.0F, -0.22F, 0.45F, -tailLen, 0.06F * fade, 0.01F, 245, 252, 255, aWind);
                AnimeSlashArcRenderer.drawBeamSegment(vc, m,  0.22F, 0.45F, 0.0F,  0.22F, 0.45F, -tailLen, 0.06F * fade, 0.01F, 245, 252, 255, aWind);
            }
            case WezaemonEventS2CPayload.EVT_IAIDO_GLINT -> {
                // Single razor-sharp 4-point Cross Star Glint right at the Tsuba hilt (4 ticks)!
                float sc = e.p1 * SmoothAnimMath.envelope(p, 0.18F, 0.48F);
                Matrix4f m = ps.last().pose();
                int a = AnimeSlashArcRenderer.clamp255(fade * 255.0F);
                AnimeSlashArcRenderer.drawCrossStar(vc, m, sc * 1.55F, 0.11F * fade, 99, 242, 255, AnimeSlashArcRenderer.clamp255(a * 0.85F));
                AnimeSlashArcRenderer.drawCrossStar(vc, m, sc * 1.15F, 0.055F * fade, 255, 255, 255, a);
            }
            case WezaemonEventS2CPayload.EVT_SHOCKWAVE -> {
                Matrix4f m = ps.last().pose();
                if (e.extra == 1) {
                    // Tenki Yohou: Translucent pressurized air-dome wave rimmed in black-cyan (8 ticks, ZERO flat ground circle!)
                    float rad = Mth.lerp(SmoothAnimMath.easeOutQuart(p), e.p1, e.p2);
                    AnimeSlashArcRenderer.drawPressureDome(vc, m, rad, 56, 224, 232, AnimeSlashArcRenderer.clamp255(fade * 135.0F));
                    AnimeSlashArcRenderer.drawPressureDome(vc, m, rad * 0.94F, 14, 24, 34, AnimeSlashArcRenderer.clamp255(fade * 105.0F));
                } else if (e.extra == 2) {
                    // Kasairyu: 3 Jagged Molten Magma Ground Fissures (`#FF5500 -> #FFF0A6`) ripping out from Tachi tip!
                    float grow = SmoothAnimMath.easeOutQuart(Math.min(1.0F, p * 2.6F));
                    float len = Math.max(4.5F, e.p2) * grow;
                    int seed = (int) (e.startTick * 37L);
                    for (int k = 0; k < 3; k++) {
                        float ang = (k / 3.0F) * Mth.TWO_PI + 0.45F;
                        AnimeSlashArcRenderer.drawLavaFissure(vc, m, Mth.cos(ang), Mth.sin(ang), len, 0.34F, fade, seed + k * 71);
                    }
                } else if (e.extra == 3) {
                    // PERFECT PARRY CLIMAX: Giant White-Gold-Cyan Cross Impact Flash + 16 Soaring Metallic Spark Needles!
                    float flashSc = (1.0F + p * 3.9F);
                    int a = AnimeSlashArcRenderer.clamp255(fade * 255.0F);
                    AnimeSlashArcRenderer.drawCrossStar(vc, m, 3.8F * flashSc, 0.36F * fade, 255, 232, 130, AnimeSlashArcRenderer.clamp255(a * 0.88F));
                    AnimeSlashArcRenderer.drawCrossStar(vc, m, 3.0F * flashSc, 0.19F * fade, 95, 245, 255, a);
                    AnimeSlashArcRenderer.drawCrossStar(vc, m, 2.4F * flashSc, 0.11F * fade, 255, 255, 255, a);
                    for (int s = 0; s < 16; s++) {
                        float aRad = (s / 16.0F) * Mth.TWO_PI + 0.14F;
                        float elev = 0.14F + (s % 4) * 0.22F;
                        float dx = Mth.cos(aRad), dz = Mth.sin(aRad);
                        float d0 = 0.35F + p * 5.2F;
                        float d1 = d0 + 1.85F * (1.0F - p * 0.35F);
                        AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                                dx * d0, elev * d0, dz * d0,
                                dx * d1, elev * d1 + 0.18F, dz * d1,
                                0.068F * fade, 0.01F, (s & 1) == 0 ? 255 : 145, (s & 1) == 0 ? 236 : 250, (s & 1) == 0 ? 150 : 255, a);
                    }
                } else {
                    // Style 0 (Ohshike / Burst Dash / Combo 3 / Tensei Brake): 8 Radial Air-Tear Strips ripping along grass!
                    float reach = Mth.lerp(SmoothAnimMath.easeOutQuart(p), e.p1, e.p2);
                    int a = AnimeSlashArcRenderer.clamp255(fade * 225.0F);
                    for (int k = 0; k < 8; k++) {
                        float aRad = (k / 8.0F) * Mth.TWO_PI + (k % 2) * 0.16F;
                        float dx = Mth.cos(aRad), dz = Mth.sin(aRad);
                        float d0 = Math.max(0.25F, reach * 0.32F);
                        float d1 = reach * (0.85F + (k % 3) * 0.14F);
                        AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                                dx * d0, 0.10F, dz * d0,
                                dx * d1, 0.18F + (k % 2) * 0.16F, dz * d1,
                                0.14F * fade, 0.015F, 232, 248, 255, a);
                    }
                }
            }
            case WezaemonEventS2CPayload.EVT_LIGHTNING_BOLT -> {
                Matrix4f m = ps.last().pose();
                AnimeSlashArcRenderer.drawJaggedBolt(vc, m,
                        0.0F, e.p1, 0.0F, 0.0F, 0.0F, 0.0F,
                        9, 1.1F, e.p2 * 0.35F * fade, (int) (e.startTick * 41L),
                        0, 229, 255, AnimeSlashArcRenderer.clamp255(fade * 255.0F), true);
            }
            case WezaemonEventS2CPayload.EVT_KIRIN_EVENT -> {
                Matrix4f m = ps.last().pose();
                int a = AnimeSlashArcRenderer.clamp255(fade * 245.0F);
                if (e.extra == 0) {
                    // Kirin defeated: Jagged cyan electric burst + shooting spark needles (ZERO ring!)
                    int seed = (int) (e.startTick * 29L);
                    AnimeSlashArcRenderer.drawJaggedBolt(vc, m, 0, 8.5F, 0, 0, -0.4F, 0, 7, 0.85F, 0.18F * fade, seed, 0, 229, 255, a, true);
                    for (int s = 0; s < 8; s++) {
                        float aRad = (s / 8.0F) * Mth.TWO_PI;
                        float r0 = 0.3F + p * 3.2F;
                        float r1 = r0 + 1.4F;
                        AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                                Mth.cos(aRad) * r0, 0.4F + p * 1.2F, Mth.sin(aRad) * r0,
                                Mth.cos(aRad) * r1, 0.8F + p * 2.0F, Mth.sin(aRad) * r1,
                                0.06F * fade, 0.01F, 130, 245, 255, a);
                    }
                } else {
                    // Kirin fusion beam lance into Wezaemon
                    float dx = e.p1 - (float) e.x, dy = e.p2 - (float) e.y, dz = e.p3 - (float) e.z;
                    AnimeSlashArcRenderer.drawJaggedBolt(vc, m, 0, 0, 0, dx, dy, dz,
                            7, 0.45F, 0.26F * fade, (int) (e.startTick * 53L), 88, 238, 255, a, false);
                }
            }
            case WezaemonEventS2CPayload.EVT_BLADE_SHATTER -> {
                ps.mulPose(Axis.YP.rotationDegrees(-e.p1));
                ps.translate(0.0, p * 2.5 - p * p * 1.4, -p * 1.9);
                ps.mulPose(Axis.XP.rotationDegrees(p * 640.0F));
                ps.mulPose(Axis.ZP.rotationDegrees(p * 250.0F));
                Matrix4f m = ps.last().pose();
                int a = AnimeSlashArcRenderer.clamp255(fade * 250.0F);
                WezaemonHazardRenderer.drawBox(vc, m, -0.04F, -0.06F, -0.62F, 0.04F, 0.06F, 0.62F, 228, 252, 255, a);
            }
            case WezaemonEventS2CPayload.EVT_PALM_REPEL -> {
                // Sharp white compressed-air cone thrust forward + radial wind streaks (ZERO ring!)
                ps.mulPose(Axis.YP.rotationDegrees(-e.p1));
                ps.translate(0.0, 0.0, 0.45 + p * 2.8);
                Matrix4f m = ps.last().pose();
                AnimeSlashArcRenderer.drawAirCone(vc, m, 1.8F + p * 1.2F, 0.75F + p * 0.9F, 8,
                        238, 248, 255, AnimeSlashArcRenderer.clamp255(fade * 175.0F));
            }
            default -> {}
        }
        ps.popPose();
    }

    /**
     * Zero-Allocation Camera-Facing Perpendicular Sword-Tip Ribbon:
     * Computes {@code side = normalize(cross(tangent, camToPoint))} per segment so vertical overhead slashes
     * (Combo 3, Raisho, Tensei) AND horizontal slashes remain razor-crisp from EVERY camera angle!
     */
    private static void renderSwordTrail(VertexConsumer vc, PoseStack ps, double camX, double camY, double camZ) {
        Matrix4f m = ps.last().pose();
        int start = (trailHead - trailCount + TRAIL_PTS) % TRAIL_PTS;
        int cr = trailHot ? 245 : 123;
        int cg = trailHot ? 58  : 232;
        int cb = trailHot ? 78  : 255;

        float prevSx = 0.0F, prevSy = 1.0F, prevSz = 0.0F;
        boolean hasPrev = false;

        for (int i = 0; i < trailCount - 1; i++) {
            int i0 = (start + i) % TRAIL_PTS;
            int i1 = (start + i + 1) % TRAIL_PTS;

            float x0 = (float) TX[i0], y0 = (float) TY[i0], z0 = (float) TZ[i0];
            float x1 = (float) TX[i1], y1 = (float) TY[i1], z1 = (float) TZ[i1];
            float tx = x1 - x0, ty = y1 - y0, tz = z1 - z0;
            float tLen = Mth.sqrt(tx * tx + ty * ty + tz * tz);
            if (tLen < 1.0E-4F || tLen > 4.5F) {
                hasPrev = false;
                continue;
            }
            tx /= tLen; ty /= tLen; tz /= tLen;

            // Camera-facing side normal = normalize(cross(tangent, toCam))
            float vx = (float) (camX - x1), vy = (float) (camY - y1), vz = (float) (camZ - z1);
            float sx = ty * vz - tz * vy;
            float sy = tz * vx - tx * vz;
            float sz = tx * vy - ty * vx;
            float sLen = Mth.sqrt(sx * sx + sy * sy + sz * sz);
            if (sLen < 1.0E-4F) {
                sx = 0.0F; sy = 1.0F; sz = 0.0F;
            } else {
                sx /= sLen; sy /= sLen; sz /= sLen;
            }

            float pSx = hasPrev ? prevSx : sx;
            float pSy = hasPrev ? prevSy : sy;
            float pSz = hasPrev ? prevSz : sz;
            // Prevent ribbon twist flip when dot < 0
            if (pSx * sx + pSy * sy + pSz * sz < 0.0F) {
                sx = -sx; sy = -sy; sz = -sz;
            }
            prevSx = sx; prevSy = sy; prevSz = sz;
            hasPrev = true;

            float t0 = i / (float) Math.max(1, trailCount - 1);
            float t1 = (i + 1) / (float) Math.max(1, trailCount - 1);
            float wOut0 = (0.015F + t0 * t0 * 0.165F);
            float wOut1 = (0.015F + t1 * t1 * 0.165F);
            int a = AnimeSlashArcRenderer.clamp255(t1 * t1 * 225.0F);

            // Outer steel-cyan / crimson ribbon
            AnimeSlashArcRenderer.quadDouble(vc, m,
                    x0 - pSx * wOut0, y0 - pSy * wOut0, z0 - pSz * wOut0,
                    x1 -  sx * wOut1, y1 -  sy * wOut1, z1 -  sz * wOut1,
                    x1 +  sx * wOut1, y1 +  sy * wOut1, z1 +  sz * wOut1,
                    x0 + pSx * wOut0, y0 + pSy * wOut0, z0 + pSz * wOut0,
                    cr, cg, cb, a);

            // Inner blinding pure-white core (slightly offset toward camera by 0.012b for zero Z-fighting!)
            float wCore0 = wOut0 * 0.42F;
            float wCore1 = wOut1 * 0.42F;
            float vLen = Mth.sqrt(vx * vx + vy * vy + vz * vz);
            float ox = vLen > 1.0E-4F ? (vx / vLen) * 0.012F : 0.0F;
            float oy = vLen > 1.0E-4F ? (vy / vLen) * 0.012F : 0.0F;
            float oz = vLen > 1.0E-4F ? (vz / vLen) * 0.012F : 0.0F;
            AnimeSlashArcRenderer.quadDouble(vc, m,
                    x0 + ox - pSx * wCore0, y0 + oy - pSy * wCore0, z0 + oz - pSz * wCore0,
                    x1 + ox -  sx * wCore1, y1 + oy -  sy * wCore1, z1 + oz -  sz * wCore1,
                    x1 + ox +  sx * wCore1, y1 + oy +  sy * wCore1, z1 + oz +  sz * wCore1,
                    x0 + ox + pSx * wCore0, y0 + oy + pSy * wCore0, z0 + oz + pSz * wCore0,
                    255, 255, 255, a);
        }
    }

    /**
     * Live Zero-Allocation Procedural Sakuga Boss Auras with 2-Tier Distance LOD (<40b full, 40..68b light, >68b culled, ZERO circles!):
     */
    private static void renderLiveBossAuras(VertexConsumer vc, Minecraft mc, float pt, float exactTick,
                                            PoseStack ps, double camX, double camY, double camZ) {
        if (mc.level == null || mc.player == null) return;
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof WezaemonBossEntity boss) || !boss.isAlive() || boss.isInClearSkyFinale()) continue;
            double ddx = boss.getX() - camX, ddy = boss.getY() - camY, ddz = boss.getZ() - camZ;
            double distSq = ddx * ddx + ddy * ddy + ddz * ddz;
            if (distSq > 68.0 * 68.0) continue;
            boolean lowLod = distSq > 40.0 * 40.0;

            double bx = Mth.lerp(pt, boss.xo, boss.getX());
            double by = Mth.lerp(pt, boss.yo, boss.getY());
            double bz = Mth.lerp(pt, boss.zo, boss.getZ());
            float yaw = Mth.rotLerp(pt, boss.yBodyRotO, boss.yBodyRot);
            int act = boss.getAction();
            int actT = boss.getActionTick();

            ps.pushPose();
            ps.translate(bx, by, bz);
            ps.mulPose(Axis.YP.rotationDegrees(-yaw));
            Matrix4f m = ps.last().pose();

            // 1. Nyudo-Gumo Fist Suction Streamline Wind Strips (0..18, ZERO circle!)
            if (act == WezaemonBossEntity.ACT_NYUDO_GUMO && actT < 18) {
                for (int k = 0; k < 5; k++) {
                    float cyc = ((exactTick * 0.14F + k * 0.2F) % 1.0F);
                    float ang = k * 1.256F + exactTick * 0.22F;
                    float distOut = Mth.lerp(cyc, 2.3F, 0.28F);
                    float distIn  = Math.max(0.15F, distOut - 0.72F);
                    float fx = -0.45F, fy = 1.45F, fz = 0.25F;
                    AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                            fx + Mth.cos(ang) * distOut, fy + Mth.sin(ang * 1.5F) * distOut * 0.55F, fz + Mth.sin(ang) * distOut,
                            fx + Mth.cos(ang) * distIn,  fy + Mth.sin(ang * 1.5F) * distIn * 0.55F,  fz + Mth.sin(ang) * distIn,
                            0.015F, 0.085F, 240, 248, 255, AnimeSlashArcRenderer.clamp255((1.0F - Math.abs(cyc - 0.5F) * 1.8F) * 230.0F));
                }
            }

            // 2. Raisho Overhead Tachi Blade Zig-Zag Lightning (`#E6FFFF / #00D9FF`, 0..16!)
            if (act == WezaemonBossEntity.ACT_RAISHO && actT < 16) {
                int s = boss.getId() * 31 + ((int) (exactTick * 1.6F)) * 47;
                AnimeSlashArcRenderer.drawJaggedBolt(vc, m,
                        0.0F, 2.4F, 0.2F, 0.0F, 5.2F, 0.2F,
                        6, 0.26F, 0.065F, s, 0, 217, 255, 245, false);
            }

            // 3. Ohshike Lunging Right-Arm Sharp Compressed-Air Cone (`3..18`, ZERO circle!)
            if (act == WezaemonBossEntity.ACT_OHSHIKE && actT >= 3 && actT <= 18) {
                ps.pushPose();
                ps.translate(-0.35, 1.55, 0.65);
                Matrix4f cm = ps.last().pose();
                AnimeSlashArcRenderer.drawAirCone(vc, cm, 1.85F, 0.58F, 8, 238, 248, 255, 165);
                ps.popPose();
            }

            // 4. Tenki Yohou Chest Inward Dark-Cyan Suction Streaks (`0..30`, ZERO circle!)
            if (act == WezaemonBossEntity.ACT_TENKI_YOHOU && actT < 30) {
                for (int k = 0; k < 6; k++) {
                    float cyc = ((exactTick * 0.16F + k * 0.166F) % 1.0F);
                    float ang = k * 1.047F + exactTick * 0.14F;
                    float d0 = Mth.lerp(cyc, 3.8F, 0.35F);
                    float d1 = Math.max(0.20F, d0 - 1.15F);
                    float cy = 1.65F;
                    float yOff = ((k % 3) - 1) * 0.75F;
                    boolean dark = (k & 1) == 0;
                    AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                            Mth.cos(ang) * d0, cy + yOff * (d0 / 3.8F), Mth.sin(ang) * d0,
                            Mth.cos(ang) * d1, cy + yOff * (d1 / 3.8F), Mth.sin(ang) * d1,
                            0.02F, 0.10F, dark ? 24 : 76, dark ? 52 : 242, dark ? 68 : 226, 215);
                }
            }

            // 5. Seiten Taisei Dual Aura: Rising Cyan-Teal Ki Wisps + Crackling Crimson Electric Arcs (`#E6192E`, ZERO ground ring!)
            if (boss.isSeitenActive()) {
                int wispCount = lowLod ? 2 : 4;
                for (int k = 0; k < wispCount; k++) {
                    float cyc = ((exactTick * 0.09F + k * (1.0F / wispCount)) % 1.0F);
                    float ang = k * (Mth.TWO_PI / wispCount) + exactTick * 0.08F;
                    float r = 0.58F + (k % 2) * 0.24F;
                    float y0 = 0.15F + cyc * 2.1F;
                    float y1 = y0 + 0.95F;
                    int a = AnimeSlashArcRenderer.clamp255(Mth.sin(cyc * Mth.PI) * 210.0F);
                    AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                            Mth.cos(ang) * r, y0, Mth.sin(ang) * r,
                            Mth.cos(ang) * r * 0.85F, y1, Mth.sin(ang) * r * 0.85F,
                            0.06F, 0.012F, 72, 245, 220, a);
                }
                int boltCount = lowLod ? 1 : 2;
                int s = boss.getId() * 67 + ((int) (exactTick * 1.8F)) * 59;
                for (int c = 0; c < boltCount; c++) {
                    float a0 = AnimeSlashArcRenderer.hashSigned(s + c * 17) * Mth.PI;
                    float a1 = a0 + 1.1F;
                    float y0 = 0.5F + Math.abs(AnimeSlashArcRenderer.hashSigned(s + c * 29)) * 1.6F;
                    float y1 = y0 + 0.75F;
                    AnimeSlashArcRenderer.drawJaggedBolt(vc, m,
                            Mth.cos(a0) * 0.55F, y0, Mth.sin(a0) * 0.55F,
                            Mth.cos(a1) * 0.58F, y1, Mth.sin(a1) * 0.58F,
                            4, 0.22F, 0.042F, s + c * 83, 230, 25, 46, 245, false);
                }
            }

            // 6. Tensei Jodan-no-Kamae: 3 Razor-Sharp Spiral Wind Ribbons + Rising Ground Updrafts (`16..88`, ZERO circle!)
            if (act == WezaemonBossEntity.ACT_TENSEI && actT >= 16 && actT < 88) {
                float build = Mth.clamp((actT - 16.0F) / 48.0F, 0.15F, 1.0F);
                int segs = lowLod ? 6 : 9;
                float topY = 2.4F + build * 5.6F;
                for (int sp = 0; sp < 3; sp++) {
                    float baseAng = (sp / 3.0F) * Mth.TWO_PI + exactTick * 0.36F;
                    float px = Mth.cos(baseAng) * 0.75F;
                    float py = 2.2F;
                    float pz = Mth.sin(baseAng) * 0.75F;
                    for (int i = 1; i <= segs; i++) {
                        float t = i / (float) segs;
                        float rad = Mth.lerp(t, 0.80F, 0.07F) * (0.72F + 0.28F * build);
                        float ang = baseAng + t * Mth.TWO_PI * 2.1F;
                        float nx = Mth.cos(ang) * rad;
                        float ny = Mth.lerp(t, 2.2F, topY);
                        float nz = Mth.sin(ang) * rad;
                        int a = AnimeSlashArcRenderer.clamp255(Mth.sin(t * Mth.PI) * build * 240.0F);
                        AnimeSlashArcRenderer.drawBeamSegment(vc, m, px, py, pz, nx, ny, nz,
                                0.068F * (1.0F - t * 0.5F), 0.045F * (1.0F - t * 0.6F),
                                (sp == 0) ? 255 : 148, 248, 255, a);
                        px = nx; py = ny; pz = nz;
                    }
                }
                // 4 razor vertical updraft streaks tearing off the ground around Boss's feet during climax (`50..88`)!
                if (!lowLod && actT >= 50) {
                    float climax = Mth.clamp((actT - 50.0F) / 28.0F, 0.2F, 1.0F);
                    for (int k = 0; k < 4; k++) {
                        float cyc = ((exactTick * 0.14F + k * 0.25F) % 1.0F);
                        float ang = k * 1.5708F + exactTick * 0.12F;
                        float r = Mth.lerp(cyc, 2.6F, 0.65F);
                        float y0 = 0.08F + cyc * 3.8F;
                        int a = AnimeSlashArcRenderer.clamp255(Mth.sin(cyc * Mth.PI) * climax * 215.0F);
                        AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                                Mth.cos(ang) * r, y0, Mth.sin(ang) * r,
                                Mth.cos(ang) * (r * 0.78F), y0 + 1.35F, Mth.sin(ang) * (r * 0.78F),
                                0.055F, 0.010F, 225, 252, 255, a);
                    }
                }
            }

            ps.popPose();
        }
    }
}

package com.abyssalrpg.client.entity.boss.wezaemon;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * 100% Zero-Allocation Anime Sakuga Geometry Builder for **Wezaemon the Tombguard**:
 * - Razor-tapered 2-layer Crescent Slash Ribbons (`#FFFFFF` blinding core shifted `+0.01F` + `#7BE8FF` steel-cyan edge).
 * - Jagged 3D Multi-Segment Lightning Bolts (`8-10` segments + side forks, nested white core + electric cyan shell).
 * - Streamline Wind Strips, Radial Air-Tear Strips, Jagged Lava Fissures, Compressed-Air Cones & Cross Impact Flashes.
 * - ZERO magic circles, ZERO object allocations inside `render()`, `FULL_BRIGHT` crispness day & night!
 */
public final class AnimeSlashArcRenderer {
    private AnimeSlashArcRenderer() {}

    public static int clamp255(float v) {
        return Mth.clamp(Math.round(v), 0, 255);
    }

    /**
     * Draws a razor-sharp tapered 2-layer Anime Crescent Slash Ribbon (`16` segments, `0` thickness at both tips):
     * - Outer steel-cyan razor edge (`#7BE8FF` or crimson-cyan in enraged style)
     * - Inner blinding pure-white cutting core (`#FFFFFF`) offset `+0.01F` along Y to eliminate Z-fighting!
     */
    public static void drawAnimeSlashRibbon(VertexConsumer vc, Matrix4f m,
                                            float radius, float arcSpanRad, float maxWidth,
                                            float progress, int colorStyle) {
        float lifeFade = 1.0F - progress * progress;
        float thicknessScale = Math.max(0.05F, 1.0F - progress * 0.88F);
        float wOut = maxWidth * thicknessScale;
        float wCore = wOut * 0.44F;

        int or = colorStyle == 1 ? 245 : 123;
        int og = colorStyle == 1 ? 56  : 232;
        int ob = colorStyle == 1 ? 76  : 255;
        int aOut = clamp255(lifeFade * 235.0F);
        int aCore = clamp255(lifeFade * 255.0F);

        int segs = 16;
        float startAng = -arcSpanRad * 0.5F;

        // Layer 1: Steel-Cyan Outer Razor Edge
        for (int i = 0; i < segs; i++) {
            float t0 = i / (float) segs;
            float t1 = (i + 1) / (float) segs;
            float a0 = startAng + t0 * arcSpanRad;
            float a1 = startAng + t1 * arcSpanRad;
            // Fast razor-sharp taper to 0 at both tips (zero Math.pow overhead!)
            float s0Raw = Math.max(0.0F, Mth.sin(t0 * Mth.PI));
            float s1Raw = Math.max(0.0F, Mth.sin(t1 * Mth.PI));
            float p0 = Mth.sqrt(s0Raw);
            float p1 = Mth.sqrt(s1Raw);

            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float rIn0 = radius - wOut * p0;
            float rIn1 = radius - wOut * p1;

            quadDouble(vc, m,
                    c0 * rIn0, 0.0F, s0 * rIn0,
                    c0 * radius, 0.0F, s0 * radius,
                    c1 * radius, 0.0F, s1 * radius,
                    c1 * rIn1, 0.0F, s1 * rIn1,
                    or, og, ob, aOut);
        }

        // Layer 2: Blinding White Cutting Core (offset +0.01F along +Y AND -0.01F along -Y -> ZERO Z-fighting from any view!)
        for (int i = 0; i < segs; i++) {
            float t0 = i / (float) segs;
            float t1 = (i + 1) / (float) segs;
            float a0 = startAng + t0 * arcSpanRad;
            float a1 = startAng + t1 * arcSpanRad;
            float s0Raw = Math.max(0.0F, Mth.sin(t0 * Mth.PI));
            float s1Raw = Math.max(0.0F, Mth.sin(t1 * Mth.PI));
            float p0 = s0Raw * 0.65F + Mth.sqrt(s0Raw) * 0.35F;
            float p1 = s1Raw * 0.65F + Mth.sqrt(s1Raw) * 0.35F;

            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float rOut = radius * 1.01F;
            float rIn0 = rOut - wCore * p0;
            float rIn1 = rOut - wCore * p1;

            quadDouble(vc, m,
                    c0 * rIn0, 0.012F, s0 * rIn0,
                    c0 * rOut, 0.012F, s0 * rOut,
                    c1 * rOut, 0.012F, s1 * rOut,
                    c1 * rIn1, 0.012F, s1 * rIn1,
                    255, 255, 255, aCore);
        }
    }

    /**
     * Draws a colossal **3D Vertical Anime Crescent Slash Sweep** in the boss-local {@code YZ} plane
     * ({@code +Z} forward, {@code +Y} up) for **Tensei (天晴)**!
     * Includes a diamond cross-section ridge along {@code ±X} so the descending sky-cleave looks
     * razor-sharp and volumetric from BOTH dead-on First-Person Parry view AND side angles!
     */
    public static void drawVerticalTenseiCrescent(VertexConsumer vc, Matrix4f m,
                                                  float pivotY, float pivotZ,
                                                  float radius, float headAngRad, float tailAngRad,
                                                  float maxWidth, float fade) {
        int segs = 16;
        int aOuter = clamp255(fade * 225.0F);
        int aMid   = clamp255(fade * 245.0F);
        int aCore  = clamp255(fade * 255.0F);
        float span = headAngRad - tailAngRad;
        if (Math.abs(span) < 0.02F) return;

        for (int i = 0; i < segs; i++) {
            float t0 = i / (float) segs;
            float t1 = (i + 1) / (float) segs;
            float a0 = tailAngRad + t0 * span;
            float a1 = tailAngRad + t1 * span;

            // Asymmetric anime teardrop: thin whipping tail -> fat blazing head -> sharp leading point!
            float env0 = Mth.sqrt(Math.max(0.0F, Mth.sin(t0 * Mth.PI))) * (0.45F + 0.55F * t0);
            float env1 = Mth.sqrt(Math.max(0.0F, Mth.sin(t1 * Mth.PI))) * (0.45F + 0.55F * t1);

            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            float rOut0 = radius;
            float rOut1 = radius;
            float rMid0 = radius - maxWidth * 0.42F * env0;
            float rMid1 = radius - maxWidth * 0.42F * env1;
            float rIn0  = radius - maxWidth * env0;
            float rIn1  = radius - maxWidth * env1;

            float zOut0 = pivotZ + c0 * rOut0, yOut0 = pivotY + s0 * rOut0;
            float zOut1 = pivotZ + c1 * rOut1, yOut1 = pivotY + s1 * rOut1;
            float zMid0 = pivotZ + c0 * rMid0, yMid0 = pivotY + s0 * rMid0;
            float zMid1 = pivotZ + c1 * rMid1, yMid1 = pivotY + s1 * rMid1;
            float zIn0  = pivotZ + c0 * rIn0,  yIn0  = pivotY + s0 * rIn0;
            float zIn1  = pivotZ + c1 * rIn1,  yIn1  = pivotY + s1 * rIn1;

            // 3D beveled diamond ridge thickness along X so head-on Parry view sees a razor blade cleaving downward!
            float bevel0 = 0.22F * env0 * fade;
            float bevel1 = 0.22F * env1 * fade;

            // Outer trailing electric cyan-cobalt wake (both beveled cheeks)
            quadDouble(vc, m,
                    -bevel0, yMid0, zMid0,  -bevel1, yMid1, zMid1,
                     0.0F,   yIn1,  zIn1,    0.0F,   yIn0,  zIn0,
                    32, 198, 255, aOuter);
            quadDouble(vc, m,
                     bevel0, yMid0, zMid0,   bevel1, yMid1, zMid1,
                     0.0F,   yIn1,  zIn1,    0.0F,   yIn0,  zIn0,
                    32, 198, 255, aOuter);

            // Radiant ice-cyan mid-blade cutting body
            quadDouble(vc, m,
                    -bevel0 * 0.65F, yOut0, zOut0,  -bevel1 * 0.65F, yOut1, zOut1,
                    -bevel1,         yMid1, zMid1,  -bevel0,         yMid0, zMid0,
                    118, 246, 255, aMid);
            quadDouble(vc, m,
                     bevel0 * 0.65F, yOut0, zOut0,   bevel1 * 0.65F, yOut1, zOut1,
                     bevel1,         yMid1, zMid1,   bevel0,         yMid0, zMid0,
                    118, 246, 255, aMid);

            // Blinding pure-white leading razor spine (front & profile gleam!)
            float coreB0 = 0.10F * env0 * fade;
            float coreB1 = 0.10F * env1 * fade;
            quadDouble(vc, m,
                    -coreB0, yOut0, zOut0,  -coreB1, yOut1, zOut1,
                     coreB1, yOut1, zOut1,   coreB0, yOut0, zOut0,
                    255, 255, 255, aCore);
            quadDouble(vc, m,
                    0.025F, yOut0, zOut0,   0.025F, yOut1, zOut1,
                    0.025F, yMid1, zMid1,   0.025F, yMid0, zMid0,
                    255, 255, 255, aCore);
        }
    }

    /**
     * Draws a razor-thin tapered 3D beam segment between two points using 2 crossed billboarded planes (zero allocation!).
     */
    public static void drawBeamSegment(VertexConsumer vc, Matrix4f m,
                                       float x0, float y0, float z0,
                                       float x1, float y1, float z1,
                                       float r0, float r1,
                                       int r, int g, int b, int a) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F) return;
        float nx = dx / len, ny = dy / len, nz = dz / len;

        // First perpendicular vector
        float ax, ay, az;
        if (Math.abs(ny) < 0.92F) {
            ax = -nz; ay = 0.0F; az = nx;
        } else {
            ax = 1.0F; ay = 0.0F; az = 0.0F;
        }
        float al = Mth.sqrt(ax * ax + ay * ay + az * az);
        ax /= al; ay /= al; az /= al;

        // Second perpendicular vector = cross(n, a)
        float bx = ny * az - nz * ay;
        float by = nz * ax - nx * az;
        float bz = nx * ay - ny * ax;

        // Plane A
        quadDouble(vc, m,
                x0 - ax * r0, y0 - ay * r0, z0 - az * r0,
                x0 + ax * r0, y0 + ay * r0, z0 + az * r0,
                x1 + ax * r1, y1 + ay * r1, z1 + az * r1,
                x1 - ax * r1, y1 - ay * r1, z1 - az * r1,
                r, g, b, a);
        // Plane B (crossed 90 deg -> volumetric from ALL camera angles!)
        quadDouble(vc, m,
                x0 - bx * r0, y0 - by * r0, z0 - bz * r0,
                x0 + bx * r0, y0 + by * r0, z0 + bz * r0,
                x1 + bx * r1, y1 + by * r1, z1 + bz * r1,
                x1 - bx * r1, y1 - by * r1, z1 - bz * r1,
                r, g, b, a);
    }

    /**
     * Draws a crisp deterministic-seeded **Jagged 3D Lightning Bolt** (`segs` segments + optional side forks!)
     * with 2 nested geometric layers: electric outer shell + blinding pure-white inner core!
     */
    public static void drawJaggedBolt(VertexConsumer vc, Matrix4f m,
                                      float x0, float y0, float z0,
                                      float x1, float y1, float z1,
                                      int segs, float jitter, float outerRad, int seed,
                                      int or, int og, int ob, int alpha, boolean withBranches) {
        float px = x0, py = y0, pz = z0;
        for (int i = 1; i <= segs; i++) {
            float t = i / (float) segs;
            float env = Mth.sin(t * Mth.PI); // pinned exactly at start & end!
            float nx = Mth.lerp(t, x0, x1) + (hashSigned(seed + i * 31) * jitter * env);
            float ny = Mth.lerp(t, y0, y1);
            float nz = Mth.lerp(t, z0, z1) + (hashSigned(seed + i * 57 + 13) * jitter * env);

            // Outer electric shell
            drawBeamSegment(vc, m, px, py, pz, nx, ny, nz, outerRad, outerRad * 0.92F, or, og, ob, clamp255(alpha * 0.85F));
            // Blinding pure-white core
            drawBeamSegment(vc, m, px, py, pz, nx, ny, nz, outerRad * 0.42F, outerRad * 0.38F, 255, 255, 255, alpha);

            // 2-3 crisp forked branches on mid-altitude segments!
            if (withBranches && (i == 3 || i == 6 || i == 8)) {
                float bx1 = nx + hashSigned(seed + i * 91) * (jitter * 2.2F);
                float by1 = ny - Math.abs(y1 - y0) * 0.14F;
                float bz1 = nz + hashSigned(seed + i * 113) * (jitter * 2.2F);
                float bx2 = bx1 + hashSigned(seed + i * 149) * (jitter * 1.4F);
                float by2 = by1 - Math.abs(y1 - y0) * 0.11F;
                float bz2 = bz1 + hashSigned(seed + i * 173) * (jitter * 1.4F);
                drawBeamSegment(vc, m, nx, ny, nz, bx1, by1, bz1, outerRad * 0.55F, outerRad * 0.32F, or, og, ob, clamp255(alpha * 0.78F));
                drawBeamSegment(vc, m, nx, ny, nz, bx1, by1, bz1, outerRad * 0.22F, outerRad * 0.14F, 255, 255, 255, alpha);
                drawBeamSegment(vc, m, bx1, by1, bz1, bx2, by2, bz2, outerRad * 0.30F, 0.02F, or, og, ob, clamp255(alpha * 0.65F));
            }
            px = nx; py = ny; pz = nz;
        }
    }

    /** Draws a sharp tapered ground-level jagged magma fissure (`Kasairyu`, ZERO circle!). */
    public static void drawLavaFissure(VertexConsumer vc, Matrix4f m,
                                       float dirX, float dirZ, float length, float maxW,
                                       float fade, int seed) {
        int segs = 6;
        float perpX = -dirZ, perpZ = dirX;
        float px = 0.0F, pz = 0.0F;
        for (int i = 1; i <= segs; i++) {
            float t = i / (float) segs;
            float jag = hashSigned(seed + i * 41) * 0.55F * Mth.sin(t * Mth.PI);
            float nx = dirX * (t * length) + perpX * jag;
            float nz = dirZ * (t * length) + perpZ * jag;
            float w0 = maxW * (1.0F - (i - 1) / (float) segs * 0.82F);
            float w1 = maxW * (1.0F - t * 0.88F);
            // Outer fiery orange-red crack (`#FF5500`)
            quadDouble(vc, m,
                    px - perpX * w0, 0.03F, pz - perpZ * w0,
                    px + perpX * w0, 0.03F, pz + perpZ * w0,
                    nx + perpX * w1, 0.03F, nz + perpZ * w1,
                    nx - perpX * w1, 0.03F, nz - perpZ * w1,
                    255, 85, 0, clamp255(fade * 230.0F));
            // Inner blinding yellow-white magma core (`#FFF0A6`, +0.012F anti-Z-fight!)
            float cw0 = w0 * 0.42F, cw1 = w1 * 0.42F;
            quadDouble(vc, m,
                    px - perpX * cw0, 0.042F, pz - perpZ * cw0,
                    px + perpX * cw0, 0.042F, pz + perpZ * cw0,
                    nx + perpX * cw1, 0.042F, nz + perpZ * cw1,
                    nx - perpX * cw1, 0.042F, nz - perpZ * cw1,
                    255, 240, 166, clamp255(fade * 255.0F));
            px = nx; pz = nz;
        }
    }

    /** Draws a sharp translucent compressed-air pressure cone (`Ohshike` / `Palm Repel`, ZERO circle!). */
    public static void drawAirCone(VertexConsumer vc, Matrix4f m,
                                   float length, float baseRad, int sides,
                                   int r, int g, int b, int a) {
        for (int i = 0; i < sides; i++) {
            float a0 = (i / (float) sides) * Mth.TWO_PI;
            float a1 = ((i + 1) / (float) sides) * Mth.TWO_PI;
            float x0 = Mth.cos(a0) * baseRad, y0 = Mth.sin(a0) * baseRad;
            float x1 = Mth.cos(a1) * baseRad, y1 = Mth.sin(a1) * baseRad;
            quadDouble(vc, m,
                    0.0F, 0.0F, length,
                    0.0F, 0.0F, length,
                    x1, y1, 0.0F,
                    x0, y0, 0.0F,
                    r, g, b, a);
        }
    }

    /** Draws a translucent spherical pressure-dome wave (`Tenki Yohou` shock dome, ZERO flat ground circle!). */
    public static void drawPressureDome(VertexConsumer vc, Matrix4f m, float radius,
                                        int or, int og, int ob, int alpha) {
        int rings = 5;
        int segs = 16;
        for (int rIdx = 0; rIdx < rings; rIdx++) {
            float phi0 = (rIdx / (float) rings) * (Mth.PI * 0.5F);
            float phi1 = ((rIdx + 1) / (float) rings) * (Mth.PI * 0.5F);
            float y0 = Mth.sin(phi0) * radius;
            float y1 = Mth.sin(phi1) * radius;
            float rad0 = Mth.cos(phi0) * radius;
            float rad1 = Mth.cos(phi1) * radius;
            int ringA = clamp255(alpha * (1.0F - rIdx * 0.14F));
            for (int s = 0; s < segs; s++) {
                float t0 = (s / (float) segs) * Mth.TWO_PI;
                float t1 = ((s + 1) / (float) segs) * Mth.TWO_PI;
                float c0 = Mth.cos(t0), s0 = Mth.sin(t0);
                float c1 = Mth.cos(t1), s1 = Mth.sin(t1);
                quadDouble(vc, m,
                        c0 * rad0, y0, s0 * rad0,
                        c1 * rad0, y0, s1 * rad0,
                        c1 * rad1, y1, s1 * rad1,
                        c0 * rad1, y1, s0 * rad1,
                        or, og, ob, ringA);
            }
        }
    }

    /** Sharp 4-Point Cross Impact Star-Flash (Iaido Hilt Glint & Perfect Parry Climax!). */
    public static void drawCrossStar(VertexConsumer vc, Matrix4f m,
                                     float armLen, float coreW,
                                     int r, int g, int b, int a) {
        // Horizontal razor diamond
        quadDouble(vc, m, -armLen, 0, 0, 0, coreW, 0, armLen, 0, 0, 0, -coreW, 0, r, g, b, a);
        // Vertical razor diamond
        quadDouble(vc, m, 0, -armLen * 0.85F, 0, coreW, 0, 0, 0, armLen * 0.85F, 0, -coreW, 0, 0, r, g, b, a);
        // Crossed Z depth plane so visible from EVERY 360° angle!
        quadDouble(vc, m, 0, 0, -armLen, 0, coreW, 0, 0, 0, armLen, 0, -coreW, 0, r, g, b, a);
        quadDouble(vc, m, 0, -armLen * 0.85F, 0, 0, 0, coreW, 0, armLen * 0.85F, 0, 0, 0, -coreW, r, g, b, a);
    }

    public static void quadDouble(VertexConsumer vc, Matrix4f m,
                                  float x0, float y0, float z0, float x1, float y1, float z1,
                                  float x2, float y2, float z2, float x3, float y3, float z3,
                                  int r, int g, int b, int a) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, -1, 0);
    }

    public static float hashSigned(int seed) {
        int n = (seed * 0x27D4EB2D) ^ (seed >>> 15);
        n = (n * 0x165667B1) ^ (n >>> 13);
        return ((n & 0xFFFF) / 32767.5F) - 1.0F;
    }
}

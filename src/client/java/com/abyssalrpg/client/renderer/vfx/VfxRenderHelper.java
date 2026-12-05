package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Shared 3D geometry builder, cached RenderTypes, and fast Frustum/Distance culling
 * for glowing Boss & Weapon VFX (zero-allocation render-loop design).
 */
public final class VfxRenderHelper {
    public static final ResourceLocation MAGIC_CIRCLE_TEX = AbyssalRpgMod.id("textures/vfx/magic_circle.png");
    public static final ResourceLocation MAGIC_CIRCLE_OUTER_TEX = AbyssalRpgMod.id("textures/vfx/magic_circle_outer.png");
    public static final ResourceLocation MAGIC_CIRCLE_INNER_TEX = AbyssalRpgMod.id("textures/vfx/magic_circle_inner.png");
    public static final ResourceLocation ENERGY_SLASH_TEX = AbyssalRpgMod.id("textures/vfx/energy_slash.png");
    public static final ResourceLocation BEAM_TEX = AbyssalRpgMod.id("textures/vfx/beam.png");
    public static final ResourceLocation SHOCKWAVE_TEX = AbyssalRpgMod.id("textures/vfx/shockwave.png");
    public static final ResourceLocation AURA_SWIRL_TEX = AbyssalRpgMod.id("textures/vfx/aura_swirl.png");

    // Pre-cached vanilla RenderTypes — avoids per-frame Pair/map allocations inside render() loops!
    public static final RenderType EYES_BEAM = RenderType.eyes(BEAM_TEX);
    public static final RenderType EMISSIVE_BEAM = RenderType.entityTranslucentEmissive(BEAM_TEX);
    public static final RenderType EYES_SHOCKWAVE = RenderType.eyes(SHOCKWAVE_TEX);
    public static final RenderType EMISSIVE_SHOCKWAVE = RenderType.entityTranslucentEmissive(SHOCKWAVE_TEX);
    public static final RenderType EYES_AURA_SWIRL = RenderType.eyes(AURA_SWIRL_TEX);
    public static final RenderType EMISSIVE_AURA_SWIRL = RenderType.entityTranslucentEmissive(AURA_SWIRL_TEX);
    public static final RenderType EYES_MAGIC_CIRCLE = RenderType.eyes(MAGIC_CIRCLE_TEX);
    public static final RenderType EMISSIVE_MAGIC_CIRCLE = RenderType.entityTranslucentEmissive(MAGIC_CIRCLE_TEX);
    public static final RenderType EYES_ENERGY_SLASH = RenderType.eyes(ENERGY_SLASH_TEX);
    public static final RenderType EMISSIVE_ENERGY_SLASH = RenderType.entityTranslucentEmissive(ENERGY_SLASH_TEX);

    /** Precomputed unit octahedron ring (X, Z) to keep {@link #drawOctahedron} 100% zero-allocation. */
    private static final float[] OCTA_X = { 1.0f, 0.0f, -1.0f, 0.0f };
    private static final float[] OCTA_Z = { 0.0f, 1.0f, 0.0f, -1.0f };

    private VfxRenderHelper() {}

    public static int r(int rgb) { return (rgb >> 16) & 0xFF; }
    public static int g(int rgb) { return (rgb >> 8) & 0xFF; }
    public static int b(int rgb) { return rgb & 0xFF; }

    public static int mixWhite(int ch, float amount) {
        return Mth.clamp((int) (ch + (255 - ch) * amount), 0, 255);
    }

    /**
     * Zero-allocation distance + camera-behind cull for small/medium world VFX spheres.
     * Rejects effects beyond {@code maxDist + radius} or completely behind the camera near-plane.
     */
    public static boolean isSphereInRange(Camera camera, Vec3 camPos,
                                          double x, double y, double z,
                                          double radius, double maxDist) {
        double dx = x - camPos.x;
        double dy = y - camPos.y;
        double dz = z - camPos.z;
        double distSq = dx * dx + dy * dy + dz * dz;
        double limit = maxDist + radius;
        if (distSq > limit * limit) {
            return false;
        }
        // Always render if camera is inside or very near the bounding sphere
        if (distSq <= (radius + 2.5) * (radius + 2.5)) {
            return true;
        }
        Vector3f look = camera.getLookVector();
        double forwardDot = dx * look.x + dy * look.y + dz * look.z;
        return forwardDot >= -(radius + 1.5);
    }

    /**
     * Distance + full Frustum cull for large/heavy world VFX (Tsunami, Boss beams, Vortices, Magic Circles).
     */
    public static boolean isSphereVisible(@Nullable Frustum frustum, Camera camera, Vec3 camPos,
                                          double x, double y, double z,
                                          double radius, double maxDist) {
        if (!isSphereInRange(camera, camPos, x, y, z, radius, maxDist)) {
            return false;
        }
        if (frustum == null) {
            return true;
        }
        return frustum.isVisible(new AABB(
                x - radius, y - radius, z - radius,
                x + radius, y + radius, z + radius));
    }

    public static void addVertex(VertexConsumer vc, PoseStack.Pose pose,
                                 float x, float y, float z,
                                 int r, int g, int b, int a,
                                 float u, float v,
                                 float nx, float ny, float nz) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    /**
     * Emits a single-sided quad (4 vertices) for {@code NO_CULL} RenderTypes — eliminates 2x redundant overdraw!
     */
    public static void addSingleQuad(VertexConsumer vc, PoseStack.Pose pose,
                                     float x0, float y0, float z0, float u0, float v0,
                                     float x1, float y1, float z1, float u1, float v1,
                                     float x2, float y2, float z2, float u2, float v2,
                                     float x3, float y3, float z3, float u3, float v3,
                                     int r, int g, int b, int a) {
        addVertex(vc, pose, x0, y0, z0, r, g, b, a, u0, v0, 0f, 1f, 0f);
        addVertex(vc, pose, x1, y1, z1, r, g, b, a, u1, v1, 0f, 1f, 0f);
        addVertex(vc, pose, x2, y2, z2, r, g, b, a, u2, v2, 0f, 1f, 0f);
        addVertex(vc, pose, x3, y3, z3, r, g, b, a, u3, v3, 0f, 1f, 0f);
    }

    /**
     * Emits a double-sided quad (8 vertices) for back-face-culled vanilla RenderTypes ({@code eyes}, {@code entityTranslucentEmissive}).
     */
    public static void addDoubleQuad(VertexConsumer vc, PoseStack.Pose pose,
                                     float x0, float y0, float z0, float u0, float v0,
                                     float x1, float y1, float z1, float u1, float v1,
                                     float x2, float y2, float z2, float u2, float v2,
                                     float x3, float y3, float z3, float u3, float v3,
                                     int r, int g, int b, int a) {
        // Front winding
        addVertex(vc, pose, x0, y0, z0, r, g, b, a, u0, v0, 0f, 1f, 0f);
        addVertex(vc, pose, x1, y1, z1, r, g, b, a, u1, v1, 0f, 1f, 0f);
        addVertex(vc, pose, x2, y2, z2, r, g, b, a, u2, v2, 0f, 1f, 0f);
        addVertex(vc, pose, x3, y3, z3, r, g, b, a, u3, v3, 0f, 1f, 0f);
        // Back winding
        addVertex(vc, pose, x3, y3, z3, r, g, b, a, u3, v3, 0f, -1f, 0f);
        addVertex(vc, pose, x2, y2, z2, r, g, b, a, u2, v2, 0f, -1f, 0f);
        addVertex(vc, pose, x1, y1, z1, r, g, b, a, u1, v1, 0f, -1f, 0f);
        addVertex(vc, pose, x0, y0, z0, r, g, b, a, u0, v0, 0f, -1f, 0f);
    }

    /**
     * Single-sided horizontal flat disc quad (for {@code NO_CULL} RenderTypes).
     */
    public static void drawSingleHorizontalQuad(VertexConsumer vc, PoseStack.Pose pose, float y, float radius,
                                                int r, int g, int b, int a) {
        addSingleQuad(vc, pose,
                -radius, y, -radius, 0f, 0f,
                -radius, y,  radius, 0f, 1f,
                 radius, y,  radius, 1f, 1f,
                 radius, y, -radius, 1f, 0f,
                r, g, b, a);
    }

    /**
     * Horizontal flat disc quad centered at (0, y, 0) with half-extent radius (double-sided).
     */
    public static void drawHorizontalQuad(VertexConsumer vc, PoseStack.Pose pose, float y, float radius,
                                          int r, int g, int b, int a) {
        addDoubleQuad(vc, pose,
                -radius, y, -radius, 0f, 0f,
                -radius, y,  radius, 0f, 1f,
                 radius, y,  radius, 1f, 1f,
                 radius, y, -radius, 1f, 0f,
                r, g, b, a);
    }

    /**
     * Vertical tapered 3D energy cylinder/cone from y0 (radius r0) to y1 (radius r1) with scrolling V UV!
     */
    public static void drawCylinder(VertexConsumer vc, PoseStack.Pose pose, int segments,
                                    float y0, float r0, float y1, float r1,
                                    float vStart, float vEnd,
                                    int r, int g, int b, int a) {
        float invSeg = 1.0f / segments;
        float step = (float) (Math.PI * 2.0 * invSeg);
        float c0 = 1.0f, s0 = 0.0f;
        for (int i = 0; i < segments; i++) {
            float a1 = (i + 1) * step;
            float c1 = (i + 1 == segments) ? 1.0f : Mth.cos(a1);
            float s1 = (i + 1 == segments) ? 0.0f : Mth.sin(a1);
            float u0 = i * invSeg;
            float u1 = (i + 1) * invSeg;
            addDoubleQuad(vc, pose,
                    c0 * r0, y0, s0 * r0, u0, vStart,
                    c1 * r0, y0, s1 * r0, u1, vStart,
                    c1 * r1, y1, s1 * r1, u1, vEnd,
                    c0 * r1, y1, s0 * r1, u0, vEnd,
                    r, g, b, a);
            c0 = c1;
            s0 = s1;
        }
    }

    /**
     * 3D Crystalline Octahedron / Plasma Sphere built from 8 glowing diamond facets (zero allocations!).
     */
    public static void drawOctahedron(VertexConsumer vc, PoseStack.Pose pose, float radius,
                                      int r, int g, int b, int a) {
        float apexY = radius * 1.15f;
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) & 3;
            float p0x = OCTA_X[i] * radius;
            float p0z = OCTA_Z[i] * radius;
            float p1x = OCTA_X[next] * radius;
            float p1z = OCTA_Z[next] * radius;
            // Upper pyramid facet
            addDoubleQuad(vc, pose,
                    p0x, 0f, p0z, 0.15f, 0.9f,
                    p1x, 0f, p1z, 0.85f, 0.9f,
                    0f, apexY, 0f, 0.55f, 0.1f,
                    0f, apexY, 0f, 0.45f, 0.1f,
                    r, g, b, a);
            // Lower pyramid facet
            addDoubleQuad(vc, pose,
                    p1x, 0f, p1z, 0.85f, 0.1f,
                    p0x, 0f, p0z, 0.15f, 0.1f,
                    0f, -apexY, 0f, 0.45f, 0.9f,
                    0f, -apexY, 0f, 0.55f, 0.9f,
                    r, g, b, a);
        }
    }
}


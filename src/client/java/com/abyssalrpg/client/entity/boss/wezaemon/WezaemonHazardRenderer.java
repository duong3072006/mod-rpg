package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.entity.boss.wezaemon.WezaemonHazardEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * 100% Zero-Allocation, **ZERO Magic Circle** Anime Sakuga Renderer for all 11 **Wezaemon & Kirin Hazards**:
 * - Tachikaze razor `3.2b` thin crescent + twin twisting wind-threads
 * - Sculpted 5-finger Cumulonimbus Cloud Fist + flanking air-shear wings
 * - Raisho vertical crackling Static Precursor -> 10-segment 3D Jagged Lightning Bolt + 3 forks + impact sparks
 * - 12-segment undulating Kasairyu Pyroclastic Fire Wyrm with horned head & glowing crimson eyes
 * - Hai-Fubuki dark volcanic Ash Cloud (internal crimson/cyan lightning) + helical twisting Ash Columns
 * - 6 coiling ink-black silver-rimmed Shadow Snare tendrils wrapping player ankles
 * - Monumental 18b x 8b vertical Tensei Sky-Cleave (black rift core + white sheath + cyan aura + lateral wind curtains)
 * - Vertical Cyan-White Tech Glitch-Rift summoning Kirin + laser sightline & lance missiles!
 *
 * Strictly acquires only ONE active `VertexConsumer` per RenderType phase (`RT_GLOW` / `RT_SOLID`).
 */
public final class WezaemonHazardRenderer extends EntityRenderer<WezaemonHazardEntity> {
    public static final ResourceLocation TEX_WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    public static final RenderType RT_GLOW  = RenderType.entityTranslucentEmissive(TEX_WHITE);
    public static final RenderType RT_SOLID = RenderType.entityTranslucent(TEX_WHITE);

    public WezaemonHazardRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(WezaemonHazardEntity entity) {
        return TEX_WHITE;
    }

    @Override
    public void render(WezaemonHazardEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int kind = e.getHazardKind();
        float exactAge = e.getHazardAge() + pt;
        float dur = Math.max(1.0F, e.getHazardDuration());

        switch (kind) {
            case WezaemonHazardEntity.KIND_TACHIKAZE -> renderTachikaze(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_NYUDO_FIST -> renderNyudoFist(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_RAISHO_BOLT -> renderRaishoBolt(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_KASAIRYU -> renderKasairyu(e, pt, exactAge, ps, buf);
            case WezaemonHazardEntity.KIND_ASH_CLOUD -> renderAshCloud(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_ASH_COLUMN -> renderAshColumn(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_SHADOW_SNARE -> renderShadowSnare(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_TENSEI_WALL -> renderTenseiWall(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_KIRIN_MISSILE -> renderKirinMissile(e, exactAge, ps, buf);
            case WezaemonHazardEntity.KIND_KIRIN_LASER -> renderKirinLaser(e, exactAge, dur, ps, buf);
            case WezaemonHazardEntity.KIND_KIRIN_MAGIC_CIRCLE -> renderKirinGlitchRift(e, exactAge, dur, ps, buf);
            default -> {}
        }
    }

    // -------------------------------------------------------------------------
    // 1. TACHIKAZE — Razor-Thin 3.2b Wind Crescent + Twin Twisting Wind-Streak Ribbons!
    // -------------------------------------------------------------------------
    private static void renderTachikaze(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float fade = SmoothAnimMath.envelope(age / dur, 0.08F, 0.74F);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getHazardYaw()));
        ps.mulPose(Axis.XP.rotationDegrees(e.getHazardPitch()));
        ps.mulPose(Axis.ZP.rotationDegrees(5.0F));
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RT_GLOW);

        int aEdge = clamp255(fade * 255.0F);
        int aTail = clamp255(fade * 220.0F);
        float halfSpan = 1.62F; // 3.24 blocks total razor wing span!
        int segs = 14;
        float halfThick = 0.045F; // Ultra-thin ~1.5px razor profile!

        for (int i = 0; i < segs; i++) {
            float u0 = -1.0F + 2.0F * (i / (float) segs);
            float u1 = -1.0F + 2.0F * ((i + 1) / (float) segs);
            float c0 = 1.0F - u0 * u0;
            float c1 = 1.0F - u1 * u1;

            float x0 = u0 * halfSpan, x1 = u1 * halfSpan;
            float zLead0 = 0.85F * c0, zLead1 = 0.85F * c1;
            float zMid0  = zLead0 - 0.34F * c0, zMid1  = zLead1 - 0.34F * c1;
            float zTail0 = zLead0 - 0.92F * c0, zTail1 = zLead1 - 0.92F * c1;

            // Blinding pure-white leading razor edge (`#FFFFFF`)
            AnimeSlashArcRenderer.quadDouble(vc, m, x0, halfThick, zLead0, x1, halfThick, zLead1,
                    x1, 0.0F, zMid1, x0, 0.0F, zMid0, 255, 255, 255, aEdge);
            AnimeSlashArcRenderer.quadDouble(vc, m, x0, -halfThick, zLead0, x1, -halfThick, zLead1,
                    x1, 0.0F, zMid1, x0, 0.0F, zMid0, 255, 255, 255, aEdge);
            // Smooth transition into icy cyan-teal rear wake (`#63F2FF`)
            AnimeSlashArcRenderer.quadDouble(vc, m, x0, 0.012F, zMid0, x1, 0.012F, zMid1,
                    x1, 0.0F, zTail1, x0, 0.0F, zTail0, 99, 242, 255, aTail);
        }

        // 2 slender twisted Wind-Streak Ribbons streaming cleanly behind the crescent!
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -0.95F : 0.95F;
            float px = side, py = 0.0F, pz = 0.1F;
            for (int k = 1; k <= 6; k++) {
                float kt = k / 6.0F;
                float nz = 0.1F - kt * 3.8F;
                float nx = side * (1.0F - kt * 0.35F) + Mth.sin(age * 1.1F + kt * 5.0F + s * 3.1F) * 0.22F;
                float ny = Mth.cos(age * 1.1F + kt * 5.0F + s * 3.1F) * 0.16F;
                float rad = 0.06F * (1.0F - kt * 0.85F);
                AnimeSlashArcRenderer.drawBeamSegment(vc, m, px, py, pz, nx, ny, nz, rad, rad * 0.7F,
                        215, 252, 255, clamp255(fade * (1.0F - kt) * 215.0F));
                px = nx; py = ny; pz = nz;
            }
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // 2. NYUDO-GUMO — Sculpted 5-Finger Cumulonimbus Fist + Flanking Air Shear Sheets!
    // -------------------------------------------------------------------------
    private static void renderNyudoFist(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float fade = SmoothAnimMath.envelope(age / dur, 0.10F, 0.70F);
        float sc = 0.78F + 0.32F * SmoothAnimMath.easeOutCubic(Math.min(1.0F, age / 5.0F));
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getHazardYaw()));
        ps.scale(sc, sc, sc);
        Matrix4f m = ps.last().pose();

        // Phase A (RT_SOLID): Sculpted Cumulonimbus Cloud Hand (`#F2F5F8` sunlit top vs `#7E8B99` storm underside!)
        VertexConsumer svc = buf.getBuffer(RT_SOLID);
        int aBody = clamp255(fade * 238.0F);
        // Wrist cloud collar & muscular palm block
        drawShadedCloudBox(svc, m, -1.55F, -0.75F, -3.10F, 1.55F, 0.95F, -1.45F, aBody);
        drawShadedCloudBox(svc, m, -1.95F, -0.95F, -1.50F, 1.95F, 1.25F, 1.45F, aBody);
        // Sculpted knuckle ridge dome on top of palm
        drawShadedCloudBox(svc, m, -1.85F, 0.65F, 0.65F, 1.85F, 1.48F, 1.65F, aBody);

        // 4 distinctly articulated forward-lunging / clawing cumulonimbus fingers!
        for (int f = 0; f < 4; f++) {
            float fx = -1.50F + f * 1.00F;
            float len1 = (f == 1 || f == 2) ? 1.55F : 1.30F;
            float len2 = (f == 1 || f == 2) ? 1.15F : 0.92F;
            // Proximal phalanx
            drawShadedCloudBox(svc, m, fx - 0.36F, -0.35F, 1.35F, fx + 0.36F, 1.12F, 1.35F + len1, aBody);
            // Slightly curled distal phalanx (powerful grasping fist silhouette!)
            drawShadedCloudBox(svc, m, fx - 0.30F, -0.95F, 1.25F + len1, fx + 0.30F, 0.68F, 1.25F + len1 + len2, aBody);
        }
        // Prominent opposable thumb on the side
        drawShadedCloudBox(svc, m, 1.85F, -0.82F, -0.20F, 2.85F, 0.52F, 1.45F, aBody);
        drawShadedCloudBox(svc, m, 1.65F, -0.92F, 1.35F, 2.55F, 0.25F, 2.35F, aBody);

        // Phase B (RT_GLOW, acquired cleanly AFTER RT_SOLID): Compressed-air shear wings parting left & right + ground dust strips!
        VertexConsumer gvc = buf.getBuffer(RT_GLOW);
        int aAir = clamp255(fade * 195.0F);
        float wingSpread = 2.6F + age * 0.14F;
        for (float side : new float[]{-1.0F, 1.0F}) {
            // Swept aerodynamic shear sheet ripping back from the giant fist
            AnimeSlashArcRenderer.quadDouble(gvc, m,
                    side * 1.9F, 0.35F, 2.1F,
                    side * (wingSpread + 1.4F), 0.10F, -2.6F,
                    side * (wingSpread + 1.1F), -0.55F, -3.2F,
                    side * 1.9F, -0.30F, 1.6F,
                    242, 248, 255, aAir);
            // Ground-skimming dust wake ribbon
            AnimeSlashArcRenderer.quadDouble(gvc, m,
                    side * 1.1F, -1.25F, 2.4F,
                    side * (wingSpread + 0.6F), -1.25F, -3.4F,
                    side * (wingSpread - 0.2F), -1.25F, -3.6F,
                    side * 0.7F, -1.25F, 2.0F,
                    220, 232, 244, clamp255(fade * 150.0F));
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // 3. RAISHO — ZERO CIRCLES! Crackling Vertical Static Precursor -> 10-Segment 3D Jagged Bolt!
    // -------------------------------------------------------------------------
    private static void renderRaishoBolt(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float tele = e.getParam2();
        int seedBase = e.getId() * 197;
        ps.pushPose();
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RT_GLOW);

        if (age < tele) {
            // STATIC PRECURSOR (Ticks 0..10): 4 crackling ice-cyan vertical electric threads leaping upward from ground!
            float p = Mth.clamp(age / Math.max(1.0F, tele), 0.0F, 1.0F);
            boolean urgent = (tele - age) <= 3.0F;
            float intens = urgent ? (0.85F + 0.15F * Mth.sin(age * 6.0F)) : (0.35F + 0.50F * p);
            int frameSeed = seedBase + ((int) (age * (urgent ? 2.5F : 1.0F))) * 43;
            int a = clamp255(intens * 240.0F);

            for (int k = 0; k < 4; k++) {
                float ang = (k / 4.0F) * Mth.TWO_PI + p * 0.8F;
                float dist = (0.35F + (k % 2) * 0.42F) * (1.0F - p * 0.35F);
                float sx = Mth.cos(ang) * dist;
                float sz = Mth.sin(ang) * dist;
                float h = (1.1F + p * 2.0F) * (urgent ? 1.35F : 1.0F);
                AnimeSlashArcRenderer.drawJaggedBolt(vc, m,
                        sx, 0.04F, sz, sx * 0.4F, h, sz * 0.4F,
                        4, 0.24F, urgent ? 0.065F : 0.040F, frameSeed + k * 71,
                        0, 224, 255, a, false);
            }
        } else {
            // CRISP 5-TICK 3D JAGGED LIGHTNING BOLT (`Y + 26 -> 0`, 10 segments + 3 forks + 5 rising sparks!)
            float post = age - tele;
            float fade = 1.0F - Mth.clamp(post / Math.max(1.0F, dur - tele), 0.0F, 1.0F);
            if (fade > 0.02F) {
                int boltSeed = seedBase + ((int) (post * 0.8F)) * 89;
                int a = clamp255(fade * 255.0F);
                AnimeSlashArcRenderer.drawJaggedBolt(vc, m,
                        0.0F, 26.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                        10, 1.35F, 0.28F * (0.55F + 0.45F * fade), boltSeed,
                        0, 229, 255, a, true);

                // 5 tall sharp electric impact spark needles blasting upward (ZERO ground burn circle!)
                float spT = Mth.clamp(post / 5.0F, 0.0F, 1.0F);
                for (int s = 0; s < 5; s++) {
                    float aRad = (s / 5.0F) * Mth.TWO_PI + 0.35F;
                    float rx = Mth.cos(aRad), rz = Mth.sin(aRad);
                    float d0 = 0.25F + spT * 1.4F;
                    float d1 = d0 + 0.95F;
                    float y0 = 0.15F + spT * 1.2F;
                    float y1 = y0 + 1.15F;
                    AnimeSlashArcRenderer.drawBeamSegment(vc, m,
                            rx * d0, y0, rz * d0, rx * d1, y1, rz * d1,
                            0.055F * fade, 0.01F, 195, 252, 255, a);
                }
            }
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // 4. KASAIRYU — 12-Segment Undulating Pyroclastic Fire Wyrm (Horned Head + Crimson Eyes!)
    // -------------------------------------------------------------------------
    private static void renderKasairyu(WezaemonHazardEntity e, float pt, float age, PoseStack ps, MultiBufferSource buf) {
        double ex = Mth.lerp(pt, e.xo, e.getX());
        double ey = Mth.lerp(pt, e.yo, e.getY());
        double ez = Mth.lerp(pt, e.zo, e.getZ());

        ps.pushPose();
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RT_GLOW);

        int count = e.clientSegInit ? WezaemonHazardEntity.DRAGON_SEGMENTS : 1;
        // 1. Horned Dragon Head at Segment 0 (rotated along flight yaw & pitch!)
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getHazardYaw()));
        ps.mulPose(Axis.XP.rotationDegrees(e.getHazardPitch()));
        Matrix4f hm = ps.last().pose();
        // Faceted molten cranium & tapered jaw snout (`#FF3D00` outer + `#FFF6C2` blazing core)
        drawBox(vc, hm, -0.62F, -0.45F, -0.55F, 0.62F, 0.58F, 0.85F, 255, 61, 0, 240);
        drawBox(vc, hm, -0.42F, -0.32F, 0.75F, 0.42F, 0.34F, 1.65F, 255, 88, 12, 240);
        drawBox(vc, hm, -0.32F, -0.22F, -0.20F, 0.32F, 0.28F, 1.25F, 255, 246, 194, 255);
        // Swept back dragon horns
        AnimeSlashArcRenderer.drawBeamSegment(vc, hm, -0.44F, 0.48F, -0.10F, -0.88F, 1.15F, -1.15F, 0.16F, 0.03F, 255, 118, 22, 245);
        AnimeSlashArcRenderer.drawBeamSegment(vc, hm,  0.44F, 0.48F, -0.10F,  0.88F, 1.15F, -1.15F, 0.16F, 0.03F, 255, 118, 22, 245);
        // Blazing crimson dragon eyes (`#FF1A2A`)!
        drawBox(vc, hm, -0.66F, 0.08F, 0.30F, -0.52F, 0.32F, 0.72F, 255, 22, 40, 255);
        drawBox(vc, hm,  0.52F, 0.08F, 0.30F,  0.66F, 0.32F, 0.72F, 255, 22, 40, 255);
        ps.popPose();

        // 2. Smooth 12-Segment Tapered Pyroclastic Wyrm Body (`#FFF6C2` core inside `#FF3D00` faceted plates!)
        for (int i = 1; i < count; i++) {
            float ox = (float) (e.clientSegX[i] - ex);
            float oy = (float) (e.clientSegY[i] - ey);
            float oz = (float) (e.clientSegZ[i] - ez);
            float px = (float) (e.clientSegX[i - 1] - ex);
            float py = (float) (e.clientSegY[i - 1] - ey);
            float pz = (float) (e.clientSegZ[i - 1] - ez);

            float frac = i / (float) Math.max(1, count - 1);
            float rOuter = Mth.lerp(frac, 0.62F, 0.12F);
            float rCore  = rOuter * 0.52F;

            // Connected faceted fiery spine connector + glowing molten yellow-white heart!
            AnimeSlashArcRenderer.drawBeamSegment(vc, m, px, py, pz, ox, oy, oz,
                    rOuter * 1.08F, rOuter * 0.92F, 255, clamp255(Mth.lerp(frac, 95, 42)), 0, 230);
            AnimeSlashArcRenderer.drawBeamSegment(vc, m, px, py, pz, ox, oy, oz,
                    rCore, rCore * 0.85F, 255, 246, 194, 255);
            // Sharp dorsal ridge flame crest on alternating segments
            if ((i & 1) == 1 && frac < 0.85F) {
                AnimeSlashArcRenderer.drawBeamSegment(vc, m, ox, oy + rOuter * 0.6F, oz,
                        ox, oy + rOuter * 1.75F, oz, 0.12F, 0.02F, 255, 165, 36, 230);
            }
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // 5. HAI-FUBUKI ASH CLOUD — Dark Volcanic Thunderhead + Internal Crimson/Cyan Lightning!
    // -------------------------------------------------------------------------
    private static void renderAshCloud(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float fade = SmoothAnimMath.envelope(age / dur, 0.10F, 0.84F);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(age * 0.85F));
        Matrix4f m = ps.last().pose();

        // Phase A (RT_SOLID): Brooding multi-tiered dark volcanic ash cloud (`#1A1B20 -> #2C2E36`)
        VertexConsumer svc = buf.getBuffer(RT_SOLID);
        int aDark = clamp255(fade * 228.0F);
        int aMid  = clamp255(fade * 208.0F);
        drawBox(svc, m, -9.0F, -1.0F, -9.0F, 9.0F, 1.5F, 9.0F, 26, 27, 32, aDark);
        drawBox(svc, m, -6.5F, 1.2F, -6.5F, 6.5F, 3.2F, 6.5F, 38, 40, 48, aMid);
        drawBox(svc, m, -11.0F, -0.4F, -4.6F, 11.0F, 1.1F, 4.6F, 30, 32, 39, aMid);
        drawBox(svc, m, -4.6F, -0.4F, -11.0F, 4.6F, 1.1F, 11.0F, 30, 32, 39, aMid);

        // Phase B (RT_GLOW): Crisp internal crimson-orange & cyan jagged volcanic lightning bolts flashing inside cloud belly!
        VertexConsumer gvc = buf.getBuffer(RT_GLOW);
        int tickSlot = (int) (age * 0.5F);
        if ((tickSlot % 3) != 0) {
            int s = e.getId() * 31 + tickSlot * 73;
            boolean cyanBolt = (tickSlot & 1) == 0;
            float x0 = AnimeSlashArcRenderer.hashSigned(s) * 6.5F;
            float z0 = AnimeSlashArcRenderer.hashSigned(s + 11) * 6.5F;
            float x1 = AnimeSlashArcRenderer.hashSigned(s + 23) * 7.5F;
            float z1 = AnimeSlashArcRenderer.hashSigned(s + 37) * 7.5F;
            AnimeSlashArcRenderer.drawJaggedBolt(gvc, m,
                    x0, -1.05F, z0, x1, -1.25F, z1,
                    5, 1.15F, 0.14F, s,
                    cyanBolt ? 0 : 255, cyanBolt ? 217 : 78, cyanBolt ? 255 : 24,
                    clamp255(fade * 235.0F), false);
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // 6. HAI-FUBUKI ASH COLUMN — Helical Swirling Cylindrical Black Ash Vortex (ZERO Base Ring!)
    // -------------------------------------------------------------------------
    private static void renderAshColumn(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float fade = SmoothAnimMath.envelope(age / dur, 0.10F, 0.78F);
        float rad = e.getParam1();
        ps.pushPose();
        Matrix4f m = ps.last().pose();
        VertexConsumer svc = buf.getBuffer(RT_SOLID);

        // 4 twisting helical black-gray volcanic ash ribbons cascading vertically from Y+12.5 down to Y=0!
        int strands = 4;
        int segs = 10;
        float hTotal = 12.5F;
        for (int st = 0; st < strands; st++) {
            float baseAng = (st / (float) strands) * Mth.TWO_PI - age * 0.24F;
            int colR = (st & 1) == 0 ? 24 : 44;
            int colG = (st & 1) == 0 ? 25 : 46;
            int colB = (st & 1) == 0 ? 30 : 54;
            int a = clamp255(fade * ((st & 1) == 0 ? 205.0F : 165.0F));
            float rStrand = rad * ((st & 1) == 0 ? 0.76F : 0.44F);
            for (int i = 0; i < segs; i++) {
                float t0 = i / (float) segs;
                float t1 = (i + 1) / (float) segs;
                float y0 = hTotal * (1.0F - t0);
                float y1 = hTotal * (1.0F - t1);
                float a0 = baseAng + t0 * Mth.TWO_PI * 1.4F;
                float a1 = baseAng + t1 * Mth.TWO_PI * 1.4F;
                float a0b = a0 + 0.72F;
                float a1b = a1 + 0.72F;
                AnimeSlashArcRenderer.quadDouble(svc, m,
                        Mth.cos(a0) * rStrand, y0, Mth.sin(a0) * rStrand,
                        Mth.cos(a0b) * rStrand, y0, Mth.sin(a0b) * rStrand,
                        Mth.cos(a1b) * rStrand, y1, Mth.sin(a1b) * rStrand,
                        Mth.cos(a1) * rStrand, y1, Mth.sin(a1) * rStrand,
                        colR, colG, colB, a);
            }
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // 7. SHADOW SNARE — ZERO GROUND CIRCLE! 6 Coiling Black-Silver Shadow Tendrils Wrapping Ankles!
    // -------------------------------------------------------------------------
    private static void renderShadowSnare(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float fade = SmoothAnimMath.envelope(age / dur, 0.08F, 0.85F);
        float grow = SmoothAnimMath.easeOutQuart(Math.min(1.0F, age / 7.0F));
        ps.pushPose();
        Matrix4f m = ps.last().pose();

        // Phase A (RT_SOLID): 6 sharp undulating pitch-black ink tendrils (`#0D0E12`) coiling tightly up from the ground!
        VertexConsumer svc = buf.getBuffer(RT_SOLID);
        int aInk = clamp255(fade * 245.0F);
        drawShadowTendrils(svc, m, age, grow, 1.0F, 13, 14, 18, aInk);

        // Phase B (RT_GLOW): Crisp luminous silver edges (`#C8D6E5`) hugging each coiling tendril!
        VertexConsumer gvc = buf.getBuffer(RT_GLOW);
        int aRim = clamp255(fade * 225.0F);
        drawShadowTendrils(gvc, m, age, grow, 0.42F, 200, 214, 229, aRim);
        ps.popPose();
    }

    private static void drawShadowTendrils(VertexConsumer vc, Matrix4f m, float age, float grow,
                                           float widthScale, int r, int g, int b, int a) {
        int tendrils = 6;
        int segs = 7;
        for (int k = 0; k < tendrils; k++) {
            float baseAng = (k / (float) tendrils) * Mth.TWO_PI + 0.25F;
            float px = Mth.cos(baseAng) * 1.45F;
            float py = 0.02F;
            float pz = Mth.sin(baseAng) * 1.45F;
            for (int i = 1; i <= segs; i++) {
                float t = (i / (float) segs) * grow;
                // Spiral inward from 1.45b ground root tight onto player's ankles & shins (r = 0.42b, height 1.25b)!
                float rad = Mth.lerp(t, 1.45F, 0.40F);
                float ang = baseAng + t * 2.55F + Mth.sin(age * 0.28F + k) * 0.18F;
                float nx = Mth.cos(ang) * rad;
                float ny = 0.02F + t * (1.15F + (k % 2) * 0.25F);
                float nz = Mth.sin(ang) * rad;
                float w0 = (0.14F * (1.0F - (i - 1) / (float) segs * 0.72F)) * widthScale;
                float w1 = (0.14F * (1.0F - i / (float) segs * 0.85F)) * widthScale;
                AnimeSlashArcRenderer.drawBeamSegment(vc, m, px, py, pz, nx, ny, nz, w0, w1, r, g, b, a);
                px = nx; py = ny; pz = nz;
            }
        }
    }

    // -------------------------------------------------------------------------
    // 8. TENSEI SKY-CLEAVE — Multi-Layer Anime Sakuga Sky-Splitting Cleave!
    //    Layer 1 (`0..7.5t`): Colossal 8.8b overhead vertical crescent blade sweep (`+142 deg -> -16 deg`)!
    //    Layer 2 (`0..24t`): Sculpted 18b x 9.5b tapered wave-crest spatial sky-rift (NOT a flat box!)
    //            + 5 crackling vertical edge lightning arcs + twin curved ground wind-curtain shockwaves
    //            + razor-thin jagged pitch-black spatial void fissure (RT_SOLID strictly after RT_GLOW!).
    //    Layer 3 (Deflected / Perfect Parry): Fractures into 14 spinning gold-cyan crystal shards!
    // -------------------------------------------------------------------------
    private static void renderTenseiWall(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float progress = Mth.clamp(age / dur, 0.0F, 1.0F);
        float fade = 1.0F - SmoothAnimMath.easeInQuad(Math.max(0.0F, (progress - 0.32F) / 0.68F));
        float reach = e.getParam1() * SmoothAnimMath.easeOutQuint(Math.min(1.0F, age / 4.0F));
        float peakHeight = Math.max(8.8F, e.getParam2() + 1.2F);
        boolean deflected = e.isDeflected();

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getHazardYaw()));
        if (deflected) {
            ps.mulPose(Axis.ZP.rotationDegrees(32.0F + progress * 46.0F));
            fade *= (1.0F - progress * 0.72F);
        }
        Matrix4f m = ps.last().pose();

        // Phase A (RT_GLOW): Finish ALL emissive geometry cleanly BEFORE acquiring RT_SOLID!
        VertexConsumer gvc = buf.getBuffer(RT_GLOW);
        if (deflected) {
            // Perfect Parry Climax: 14 spinning razor gold-cyan-white crystal shards + sheared energy ribbons!
            int aShard = clamp255(fade * 250.0F);
            for (int s = 0; s < 14; s++) {
                float sz = (s + 0.4F) * (reach / 14.0F);
                float side = (s & 1) == 0 ? 1.0F : -1.0F;
                float drift = (0.35F + progress * (2.2F + (s % 4) * 1.35F)) * side;
                float sy = 0.85F + (s % 5) * 1.45F + progress * 1.4F;
                boolean gold = (s % 3) == 0;
                AnimeSlashArcRenderer.drawBeamSegment(gvc, m,
                        drift * 0.65F, sy, sz,
                        drift * 1.55F, sy + 1.25F, sz + 1.05F,
                        0.20F * fade, 0.015F,
                        gold ? 255 : 115, gold ? 236 : 246, gold ? 140 : 255, aShard);
            }
            // Twin sheared deflected blade arcs splitting cleanly left & right
            AnimeSlashArcRenderer.drawBeamSegment(gvc, m, 0.0F, 1.8F, 0.5F, -4.6F * progress, 4.8F, reach * 0.55F,
                    0.26F * fade, 0.02F, 255, 245, 195, aShard);
            AnimeSlashArcRenderer.drawBeamSegment(gvc, m, 0.0F, 1.8F, 0.5F,  4.6F * progress, 4.8F, reach * 0.55F,
                    0.26F * fade, 0.02F, 120, 246, 255, aShard);
        } else {
            // 1. COLOSSAL 8.8b VERTICAL OVERHEAD ANIME CRESCENT BLADE SWEEP (`Ticks 0 -> 7.5`)!
            if (age < 7.5F) {
                float swT = Mth.clamp(age / 3.4F, 0.0F, 1.0F);
                float headDeg = Mth.lerp(SmoothAnimMath.easeOutExpo(swT), 138.0F, -18.0F);
                float tailT = Mth.clamp((age - 0.6F) / 6.2F, 0.0F, 1.0F);
                float tailDeg = Mth.lerp(SmoothAnimMath.easeInOutCubic(tailT), 146.0F, -12.0F);
                float swFade = 1.0F - SmoothAnimMath.easeInQuad(Mth.clamp((age - 2.2F) / 5.3F, 0.0F, 1.0F));
                if (tailDeg > headDeg + 4.0F && swFade > 0.02F) {
                    AnimeSlashArcRenderer.drawVerticalTenseiCrescent(gvc, m,
                            1.85F, 0.25F,
                            8.8F * (0.85F + 0.18F * swT),
                            headDeg * Mth.DEG_TO_RAD, tailDeg * Mth.DEG_TO_RAD,
                            2.35F * (0.45F + 0.55F * swFade), swFade);
                }
            }

            // 2. SCULPTED 12-SEGMENT WAVE-CREST SKY-CLEAVE SHEATH (Tsunami crescent silhouette, ZERO boxy wall!)
            int segs = 12;
            int aCyan  = clamp255(fade * 210.0F);
            int aWhite = clamp255(fade * 255.0F);
            float wCyan  = 0.36F * (0.55F + 0.45F * fade);
            float wWhite = 0.15F * (0.55F + 0.45F * fade);

            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float z0 = u0 * reach;
                float z1 = u1 * reach;

                // Graceful soaring tsunami slash crest: rises 4.2b -> 9.2b crest at 0.70 -> razor spear-point tip!
                float h0 = tenseiCrestHeight(u0, peakHeight);
                float h1 = tenseiCrestHeight(u1, peakHeight);
                float taper0 = Mth.sqrt(Math.max(0.0F, 1.0F - u0 * u0));
                float taper1 = Mth.sqrt(Math.max(0.0F, 1.0F - u1 * u1));
                float wc0 = wCyan * (0.35F + 0.65F * taper0);
                float wc1 = wCyan * (0.35F + 0.65F * taper1);
                float ww0 = wWhite * (0.35F + 0.65F * taper0);
                float ww1 = wWhite * (0.35F + 0.65F * taper1);

                // Outer sculpted diamond cyan aura cheeks (tapering cleanly to razor knife-edge at top!)
                AnimeSlashArcRenderer.quadDouble(gvc, m,
                        -wc0, 0.06F, z0,  -wc1, 0.06F, z1,
                         0.0F, h1,   z1,   0.0F, h0,   z0,
                        61, 245, 255, aCyan);
                AnimeSlashArcRenderer.quadDouble(gvc, m,
                         wc0, 0.06F, z0,   wc1, 0.06F, z1,
                         0.0F, h1,   z1,   0.0F, h0,   z0,
                        61, 245, 255, aCyan);

                // Blinding pure-white inner diamond energy sheath
                float hw0 = h0 * 0.94F;
                float hw1 = h1 * 0.94F;
                AnimeSlashArcRenderer.quadDouble(gvc, m,
                        -ww0, 0.10F, z0,  -ww1, 0.10F, z1,
                         0.0F, hw1,  z1,   0.0F, hw0,  z0,
                        255, 255, 255, aWhite);
                AnimeSlashArcRenderer.quadDouble(gvc, m,
                         ww0, 0.10F, z0,   ww1, 0.10F, z1,
                         0.0F, hw1,  z1,   0.0F, hw0,  z0,
                        255, 255, 255, aWhite);
            }

            // 3. 5 CRACKLING VERTICAL EDGE LIGHTNING ARCS dancing along the severed sky-rift!
            int boltFrame = e.getId() * 41 + ((int) (age * 0.9F)) * 67;
            int aBolt = clamp255(fade * 245.0F);
            for (int b = 0; b < 5; b++) {
                float ub = 0.12F + b * 0.19F;
                float zb = ub * reach;
                float hb = tenseiCrestHeight(ub, peakHeight);
                float sideOff = ((b & 1) == 0 ? 0.16F : -0.16F);
                AnimeSlashArcRenderer.drawJaggedBolt(gvc, m,
                        sideOff, hb * 0.92F, zb,
                        sideOff * 1.4F, 0.08F, zb + 0.45F,
                        5, 0.42F, 0.065F * fade, boltFrame + b * 53,
                        61, 245, 255, aBolt, false);
            }

            // 4. TWIN BILLOWING GROUND-PARTING WHITE WIND-CURTAIN WAVES + 6 DIAGONAL SHEAR BLADES!
            float spread = 1.5F + SmoothAnimMath.easeOutQuart(progress) * 4.9F;
            float curtainH = 2.35F * fade;
            int aWind = clamp255(fade * 185.0F);
            int wSegs = 6;
            for (int i = 0; i < wSegs; i++) {
                float u0 = i / (float) wSegs;
                float u1 = (i + 1) / (float) wSegs;
                float z0 = u0 * reach;
                float z1 = u1 * reach;
                float sp0 = spread * (0.45F + 0.55F * Mth.sin(u0 * Mth.PI * 0.85F + 0.25F));
                float sp1 = spread * (0.45F + 0.55F * Mth.sin(u1 * Mth.PI * 0.85F + 0.25F));
                float ch0 = curtainH * (0.45F + 0.55F * Mth.sin(u0 * Mth.PI));
                float ch1 = curtainH * (0.45F + 0.55F * Mth.sin(u1 * Mth.PI));

                AnimeSlashArcRenderer.quadDouble(gvc, m,
                        -0.22F, 0.06F, z0,  -sp0, ch0, z0,
                        -sp1,   ch1,   z1,  -0.22F, 0.06F, z1,
                        234, 250, 255, aWind);
                AnimeSlashArcRenderer.quadDouble(gvc, m,
                         0.22F, 0.06F, z0,   sp0, ch0, z0,
                         sp1,   ch1,   z1,   0.22F, 0.06F, z1,
                        234, 250, 255, aWind);
            }
            for (int k = 0; k < 6; k++) {
                float uk = (k + 0.5F) / 6.0F;
                float zk = uk * reach;
                float side = (k & 1) == 0 ? 1.0F : -1.0F;
                AnimeSlashArcRenderer.drawBeamSegment(gvc, m,
                        side * 0.25F, 0.12F, zk,
                        side * (spread * 1.12F), 0.75F + (k % 2) * 0.65F, zk - 1.35F,
                        0.12F * fade, 0.015F, 245, 252, 255, clamp255(fade * 220.0F));
            }

            // Phase B (RT_SOLID, strictly AFTER RT_GLOW!): Razor-Thin Jagged Pitch-Black Spatial Void Fissure (`#05060A`)!
            VertexConsumer svc = buf.getBuffer(RT_SOLID);
            int aVoid = clamp255(fade * 252.0F);
            int riftSeed = e.getId() * 97;
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float z0 = u0 * reach * 0.97F;
                float z1 = u1 * reach * 0.97F;
                float j0 = 1.0F + AnimeSlashArcRenderer.hashSigned(riftSeed + i * 23) * 0.14F;
                float j1 = 1.0F + AnimeSlashArcRenderer.hashSigned(riftSeed + (i + 1) * 23) * 0.14F;
                float hv0 = tenseiCrestHeight(u0, peakHeight) * 0.84F * j0;
                float hv1 = tenseiCrestHeight(u1, peakHeight) * 0.84F * j1;
                float wv = 0.055F;
                // Dual razor-thin black rift sheets forming a crisp dimensional crack right inside the white sheath!
                AnimeSlashArcRenderer.quadDouble(svc, m,
                        -wv, 0.12F, z0,  -wv, 0.12F, z1,
                         0.0F, hv1, z1,   0.0F, hv0, z0,
                        5, 6, 10, aVoid);
                AnimeSlashArcRenderer.quadDouble(svc, m,
                         wv, 0.12F, z0,   wv, 0.12F, z1,
                         0.0F, hv1, z1,   0.0F, hv0, z0,
                        5, 6, 10, aVoid);
            }
        }
        ps.popPose();
    }

    /** Sculpted anime tsunami-crest profile for Tensei's vertical sky-cleave (`0 -> 1` along Z reach). */
    private static float tenseiCrestHeight(float u, float peakH) {
        if (u >= 0.999F) return 0.15F;
        // Rises from 0.42*peak at Boss (u=0) -> 1.00*peak towering wave crest (u=0.68) -> sharp spear tip at u=1.0!
        float tipDrop = Mth.sqrt(Math.max(0.0F, 1.0F - u * u * u));
        float waveRise = 0.44F + 0.62F * Mth.sin(Mth.clamp(u / 0.72F, 0.0F, 1.0F) * (Mth.PI * 0.5F));
        return Math.max(0.15F, peakH * waveRise * tipDrop);
    }

    // -------------------------------------------------------------------------
    // 9 & 10. KIRIN LIGHT LANCE & NARROWING RED-CYAN LASER TELEGRAPH
    // -------------------------------------------------------------------------
    private static void renderKirinMissile(WezaemonHazardEntity e, float age, PoseStack ps, MultiBufferSource buf) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getHazardYaw()));
        ps.mulPose(Axis.ZP.rotationDegrees(age * 20.0F));
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RT_GLOW);
        AnimeSlashArcRenderer.drawBeamSegment(vc, m, 0, 0, -1.1F, 0, 0, 0.75F, 0.03F, 0.20F, 92, 225, 255, 235);
        AnimeSlashArcRenderer.drawBeamSegment(vc, m, 0, 0, -0.8F, 0, 0, 0.85F, 0.02F, 0.10F, 255, 255, 255, 255);
        ps.popPose();
    }

    private static void renderKirinLaser(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float tele = e.getParam2();
        float len = e.getParam1();
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getHazardYaw()));
        ps.mulPose(Axis.XP.rotationDegrees(e.getHazardPitch()));
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RT_GLOW);

        if (age < tele) {
            // Narrowing crisp red-to-cyan laser sightline (`14 ticks`)!
            float p = Mth.clamp(age / Math.max(1.0F, tele), 0.0F, 1.0F);
            float r = Mth.lerp(p, 0.075F, 0.018F);
            int cr = clamp255(Mth.lerp(p, 245, 72));
            int cg = clamp255(Mth.lerp(p, 52, 232));
            int cb = clamp255(Mth.lerp(p, 78, 255));
            drawBox(vc, m, -r, -r, 0.0F, r, r, len, cr, cg, cb, clamp255((0.55F + 0.45F * p) * 235.0F));
        } else {
            // Straight blazing white core + electric cobalt-cyan outer laser beam!
            float fade = 1.0F - Mth.clamp((age - tele) / Math.max(1.0F, dur - tele), 0.0F, 1.0F);
            float rOut = 0.36F * fade;
            float rIn = 0.15F * fade;
            drawBox(vc, m, -rOut, -rOut, 0.0F, rOut, rOut, len, 34, 184, 255, clamp255(fade * 220.0F));
            drawBox(vc, m, -rIn, -rIn, 0.0F, rIn, rIn, len, 255, 255, 255, clamp255(fade * 255.0F));
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // 11. KIRIN PHASE 2 SUMMON — VERTICAL CYAN-WHITE TECH GLITCH-RIFT (ZERO MAGIC CIRCLE!)
    // -------------------------------------------------------------------------
    private static void renderKirinGlitchRift(WezaemonHazardEntity e, float age, float dur, PoseStack ps, MultiBufferSource buf) {
        float fade = SmoothAnimMath.envelope(age / dur, 0.12F, 0.78F);
        float open = SmoothAnimMath.easeOutBack(Math.min(1.0F, age / 9.0F));
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getHazardYaw()));
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RT_GLOW);

        int aCore = clamp255(fade * 255.0F);
        int aGlow = clamp255(fade * 210.0F);
        float h = 3.9F * open;
        float w = 0.72F * open;

        // Vertical diamond spatial tear (`cyan-white`)!
        AnimeSlashArcRenderer.quadDouble(vc, m, 0, 0.1F, 0, w, h * 0.5F, 0, 0, h, 0, -w, h * 0.5F, 0, 72, 232, 255, aGlow);
        AnimeSlashArcRenderer.quadDouble(vc, m, 0, 0.3F, 0.015F, w * 0.44F, h * 0.5F, 0.015F, 0, h - 0.2F, 0.015F, -w * 0.44F, h * 0.5F, 0.015F, 255, 255, 255, aCore);

        // Horizontal crisp mechanical tech glitch bars flickering across the rift!
        int seed = e.getId() * 53 + ((int) (age * 1.4F)) * 37;
        for (int g = 0; g < 6; g++) {
            float gy = 0.45F + g * 0.58F;
            float gw = (0.95F + Math.abs(AnimeSlashArcRenderer.hashSigned(seed + g * 19)) * 1.4F) * open;
            float gx = AnimeSlashArcRenderer.hashSigned(seed + g * 29) * 0.65F;
            AnimeSlashArcRenderer.quadDouble(vc, m, gx - gw, gy, 0.025F, gx + gw, gy, 0.025F,
                    gx + gw, gy + 0.06F, 0.025F, gx - gw, gy + 0.06F, 0.025F, 185, 250, 255, aGlow);
        }
        // Jagged mechanical electric lattice bolts arcing along the vertical tear!
        AnimeSlashArcRenderer.drawJaggedBolt(vc, m, -w * 0.8F, 0.2F, 0.0F, w * 0.8F, h, 0.0F,
                5, 0.45F, 0.055F, seed + 101, 0, 224, 255, aCore, false);
        AnimeSlashArcRenderer.drawJaggedBolt(vc, m, w * 0.8F, 0.2F, 0.0F, -w * 0.8F, h, 0.0F,
                5, 0.45F, 0.055F, seed + 211, 180, 252, 255, aGlow, false);

        // Rising pale-white air mist vertical strips (ZERO ground circle!)
        for (int s = 0; s < 4; s++) {
            float sx = (-1.1F + s * 0.75F) * open;
            float rise = ((age * 0.18F + s * 0.4F) % 1.0F) * 2.8F;
            AnimeSlashArcRenderer.quadDouble(vc, m, sx - 0.09F, rise, 0.04F, sx + 0.09F, rise, 0.04F,
                    sx + 0.05F, rise + 1.1F, 0.04F, sx - 0.05F, rise + 1.1F, 0.04F, 228, 245, 255, clamp255(fade * 145.0F));
        }
        ps.popPose();
    }

    // -------------------------------------------------------------------------
    // SHARED ZERO-ALLOCATION BOX PRIMITIVES (ZERO drawFlatRing!)
    // -------------------------------------------------------------------------
    public static int clamp255(float v) {
        return Mth.clamp(Math.round(v), 0, 255);
    }

    /** Cloud box shaded with sunlit cumulus top (`#F2F5F8`) & storm-slate underside (`#7E8B99`) for crisp volume! */
    private static void drawShadedCloudBox(VertexConsumer vc, Matrix4f m,
                                           float x0, float y0, float z0, float x1, float y1, float z1, int a) {
        quadSingle(vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 246, 249, 252, a); // Top bright cumulus
        quadSingle(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 126, 139, 153, a); // Bottom storm-slate AO
        quadSingle(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 242, 245, 248, a); // Front bright
        quadSingle(vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 178, 188, 200, a); // Back shaded
        quadSingle(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 205, 214, 224, a); // Side
        quadSingle(vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 215, 222, 232, a); // Side
    }

    public static void drawBox(VertexConsumer vc, Matrix4f m,
                               float x0, float y0, float z0, float x1, float y1, float z1,
                               int r, int g, int b, int a) {
        quadSingle(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
        quadSingle(vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a);
        quadSingle(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
        quadSingle(vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a);
        quadSingle(vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a);
        quadSingle(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
    }

    private static void quadSingle(VertexConsumer vc, Matrix4f m,
                                   float x0, float y0, float z0, float x1, float y1, float z1,
                                   float x2, float y2, float z2, float x3, float y3, float z3,
                                   int r, int g, int b, int a) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}

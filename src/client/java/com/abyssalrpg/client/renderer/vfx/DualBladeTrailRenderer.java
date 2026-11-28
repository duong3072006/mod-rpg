package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.anim.DualBladeAnimState;
import com.abyssalrpg.client.renderer.DualBladeGeoRenderer;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.DualBladeDashVfxPayload;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX Bóng Tối **Sung Jin-Woo (Shadow Monarch Assassin)** toàn diện (`NO_CULL`, Fullbright):
 * - Ribbons 5 Hit + 4 Nhánh Combo Mở Rộng (Vital Strike Rush, Shadow Step Backstab, Ruler's Dagger Toss, Aerial Shadow Reaper) + Parry/Counter.
 * - **Shadow Afterimage & Shattering Shadow Decoy** siêu nhẹ (`PlayerModel` đen bán trong suốt + viền tím neon `#8A2BE2`).
 * - **6–8 Vòng Sóng Xuyên Phá Tím Neon** (`Vital Strike Rush`).
 * - **Cặp Đoản Đao 3D Xoay Máy Cưa Bọc Aura Tím** bay 6 blocks rồi hút về tay (`Ruler's Authority Dagger Toss`).
 * - **14 Vệt Chém Tím Neon Viền Đen + Sét Tím `#9400D3` + Sóng Xung Kích Bóng Tối** (`Mutilation` & `Thiên Thạch Đen`).
 */
public final class DualBladeTrailRenderer {
    public static final ResourceLocation SLASH_ARC_TEX =
            AbyssalRpgMod.id("textures/vfx/dual_knife_slash_arc.png");

    public enum RibbonPalette {
        SHADOW_VIOLET    (14,  0, 28,  138,  43, 226,  244, 222, 255), // #0E001C -> #8A2BE2 -> #F4DEFF
        ABYSS_INDIGO     (10,  0, 20,   75,   0, 130,  204, 138, 255), // #0A0014 -> #4B0082 -> #CC8AFF
        MONARCH_LIGHTNING(18,  0, 34,  148,   0, 211,  250, 238, 255); // #120022 -> #9400D3 -> #FAEEFF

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

    private static final int MAX_ACTIVE_TRAILS = 32;
    private static final int MAX_ACTIVE_FLURRY_CUTS = 180;
    private static final int MAX_ACTIVE_LIGHTNING = 64;
    private static final int MAX_ACTIVE_AFTERIMAGES = 18;
    private static final int MAX_ACTIVE_SHOCKWAVES = 14;
    private static final int MAX_ACTIVE_PIERCE_RINGS = 40;
    private static final int MAX_ACTIVE_TOSSED_PAIRS = 8;
    private static final int MAX_ACTIVE_SPARKS = 96;
    private static final int CATMULL_SUBDIVS = 4;

    private static final List<MoveTrail> TRAILS = new ArrayList<>();
    private static final List<TargetSlashCut> FLURRY_CUTS = new ArrayList<>();
    private static final List<PurpleLightningBolt> LIGHTNING_BOLTS = new ArrayList<>();
    private static final List<ShadowAfterimage> AFTERIMAGES = new ArrayList<>();
    private static final List<ShadowShockwave> SHOCKWAVES = new ArrayList<>();
    private static final List<VitalPierceRing> PIERCE_RINGS = new ArrayList<>();
    private static final List<ThrownDaggerPair> TOSSED_PAIRS = new ArrayList<>();
    private static final List<ImpactSpark> SPARKS = new ArrayList<>();

    private static PlayerModel<AbstractClientPlayer> cachedAfterimageModel = null;
    private static ItemStack cachedKnifeStack = null;

    private DualBladeTrailRenderer() {}

    private static final class RibbonRenderTypes extends RenderType {
        private static final RenderType RIBBON_BODY = RenderType.create(
                "abyssalrpg_dual_blade_ribbon_body",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(SLASH_ARC_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false)
        );

        private static final RenderType RIBBON_GLOW = RenderType.create(
                "abyssalrpg_dual_blade_ribbon_glow",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(SLASH_ARC_TEX, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false)
        );

        private static final RenderType LIGHTNING_GLOW = RenderType.create(
                "abyssalrpg_dual_blade_lightning_glow",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.BEAM_TEX, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false)
        );

        private static final RenderType SHOCKWAVE_RING = RenderType.create(
                "abyssalrpg_dual_blade_shockwave",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                768,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.SHOCKWAVE_TEX, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false)
        );

        private static final RenderType SPARK_GLOW = RenderType.create(
                "abyssalrpg_dual_blade_spark_glow",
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
                        .createCompositeState(false)
        );

        private RibbonRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                  boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class BladeKnot {
        final float bx, by, bz;
        final float tx, ty, tz;

        BladeKnot(float bx, float by, float bz, float tx, float ty, float tz) {
            this.bx = bx;
            this.by = by;
            this.bz = bz;
            this.tx = tx;
            this.ty = ty;
            this.tz = tz;
        }
    }

    private static final class RibbonStrip {
        final float[] bx, by, bz;
        final float[] tx, ty, tz;
        final int count;
        final float startDelayFrac;
        final float sweepSpeedFrac;
        final RibbonPalette palette;

        RibbonStrip(List<BladeKnot> controlKnots, float startDelayFrac, float sweepSpeedFrac, RibbonPalette palette) {
            int n = controlKnots.size();
            int total = Math.max(2, (n - 1) * CATMULL_SUBDIVS + 1);
            this.bx = new float[total];
            this.by = new float[total];
            this.bz = new float[total];
            this.tx = new float[total];
            this.ty = new float[total];
            this.tz = new float[total];
            this.count = total;
            this.startDelayFrac = startDelayFrac;
            this.sweepSpeedFrac = sweepSpeedFrac;
            this.palette = palette;

            int idx = 0;
            for (int i = 0; i < n - 1; i++) {
                BladeKnot p0 = controlKnots.get(Math.max(0, i - 1));
                BladeKnot p1 = controlKnots.get(i);
                BladeKnot p2 = controlKnots.get(i + 1);
                BladeKnot p3 = controlKnots.get(Math.min(n - 1, i + 2));

                int steps = (i == n - 2) ? CATMULL_SUBDIVS + 1 : CATMULL_SUBDIVS;
                for (int s = 0; s < steps; s++) {
                    float t = s / (float) CATMULL_SUBDIVS;
                    this.bx[idx] = catmullRom(p0.bx, p1.bx, p2.bx, p3.bx, t);
                    this.by[idx] = catmullRom(p0.by, p1.by, p2.by, p3.by, t);
                    this.bz[idx] = catmullRom(p0.bz, p1.bz, p2.bz, p3.bz, t);
                    this.tx[idx] = catmullRom(p0.tx, p1.tx, p2.tx, p3.tx, t);
                    this.ty[idx] = catmullRom(p0.ty, p1.ty, p2.ty, p3.ty, t);
                    this.tz[idx] = catmullRom(p0.tz, p1.tz, p2.tz, p3.tz, t);
                    idx++;
                }
            }
        }
    }

    private static final class MoveTrail {
        final int attackerId;
        final DualBladeMoveType moveType;
        final double anchorX, anchorY, anchorZ;
        final float yawDeg, pitchDeg;
        final int powerTier;
        final long startTick;
        final float durationTicks;
        final List<RibbonStrip> strips;

        MoveTrail(int attackerId, DualBladeMoveType moveType, Vec3 anchor, float yawDeg, float pitchDeg,
                  int powerTier, long startTick, float durationTicks, List<RibbonStrip> strips) {
            this.attackerId = attackerId;
            this.moveType = moveType;
            this.anchorX = anchor.x;
            this.anchorY = anchor.y;
            this.anchorZ = anchor.z;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.powerTier = powerTier;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
            this.strips = strips;
        }
    }

    private static final class TargetSlashCut {
        final double cx, cy, cz;
        final float yawDeg, pitchDeg, rollDeg;
        final float halfLength, halfWidth;
        final RibbonPalette palette;
        final float startTickF;
        final float durationTicks;

        TargetSlashCut(double cx, double cy, double cz, float yawDeg, float pitchDeg, float rollDeg,
                       float halfLength, float halfWidth, RibbonPalette palette, float startTickF, float durationTicks) {
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.rollDeg = rollDeg;
            this.halfLength = halfLength;
            this.halfWidth = halfWidth;
            this.palette = palette;
            this.startTickF = startTickF;
            this.durationTicks = durationTicks;
        }
    }

    private static final class PurpleLightningBolt {
        final double[] x, y, z;
        final float width;
        final float startTickF;
        final float durationTicks;

        PurpleLightningBolt(Vec3 from, Vec3 to, int segments, float jitter, float width,
                            RandomSource rng, float startTickF, float durationTicks) {
            int count = Math.max(2, segments + 1);
            this.x = new double[count];
            this.y = new double[count];
            this.z = new double[count];
            this.width = width;
            this.startTickF = startTickF;
            this.durationTicks = durationTicks;
            for (int i = 0; i < count; i++) {
                float u = i / (float) (count - 1);
                double px = Mth.lerp(u, from.x, to.x);
                double py = Mth.lerp(u, from.y, to.y);
                double pz = Mth.lerp(u, from.z, to.z);
                if (i > 0 && i < count - 1) {
                    float env = Mth.sin(u * Mth.PI);
                    px += (rng.nextDouble() - 0.5) * 2.0 * jitter * env;
                    py += (rng.nextDouble() - 0.5) * 1.4 * jitter * env;
                    pz += (rng.nextDouble() - 0.5) * 2.0 * jitter * env;
                }
                this.x[i] = px;
                this.y[i] = py;
                this.z[i] = pz;
            }
        }
    }

    private static final class ShadowAfterimage {
        final double x, y, z;
        final float yawDeg;
        final int poseVariant; // 0..3 = Mutilation slashes, 4 = Shattering Shadow Decoy (Mirage Dodge!)
        final ResourceLocation skinTexture;
        final float startTickF;
        final float durationTicks;

        ShadowAfterimage(double x, double y, double z, float yawDeg, int poseVariant,
                         ResourceLocation skinTexture, float startTickF, float durationTicks) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yawDeg = yawDeg;
            this.poseVariant = poseVariant;
            this.skinTexture = skinTexture;
            this.startTickF = startTickF;
            this.durationTicks = durationTicks;
        }
    }

    private static final class ShadowShockwave {
        final double x, y, z;
        final float maxRadius;
        final long startTick;
        final float durationTicks;

        ShadowShockwave(double x, double y, double z, float maxRadius, long startTick, float durationTicks) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.maxRadius = maxRadius;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    /** Vòng sóng xuyên phá nhỏ màu tím neon tại đầu mũi dao cho **Vital Strike Rush** (6–8 vòng liên tiếp!). */
    private static final class VitalPierceRing {
        final int ownerId;
        final double fallbackX, fallbackY, fallbackZ;
        final float yawDeg, pitchDeg;
        final float sideOff, yOff, forwardDist;
        final float startTickF;
        final float durationTicks;

        VitalPierceRing(int ownerId, Vec3 origin, float yawDeg, float pitchDeg,
                        float sideOff, float yOff, float forwardDist, float startTickF, float durationTicks) {
            this.ownerId = ownerId;
            this.fallbackX = origin.x;
            this.fallbackY = origin.y;
            this.fallbackZ = origin.z;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.sideOff = sideOff;
            this.yOff = yOff;
            this.forwardDist = forwardDist;
            this.startTickF = startTickF;
            this.durationTicks = durationTicks;
        }
    }

    /** Cặp đoản đao 3D xoay tròn như máy cưa bọc aura tím bay song song 6 blocks rồi hút ngược về tay (`Ruler's Authority Dagger Toss`)! */
    private static final class ThrownDaggerPair {
        final int ownerId;
        final Vec3 origin;
        final Vec3 dir;
        final Vec3 right;
        final float yawDeg;
        final float maxDist;
        final long startTick;
        final float durationTicks;

        ThrownDaggerPair(int ownerId, Vec3 origin, float yawDeg, float pitchDeg, float maxDist,
                         long startTick, float durationTicks) {
            this.ownerId = ownerId;
            this.origin = origin;
            this.yawDeg = yawDeg;
            this.dir = Vec3.directionFromRotation(Mth.clamp(pitchDeg, -35.0F, 35.0F) * 0.45F, yawDeg).normalize();
            Vec3 r = new Vec3(-this.dir.z, 0.0, this.dir.x);
            this.right = r.lengthSqr() > 1e-4 ? r.normalize() : new Vec3(1.0, 0.0, 0.0);
            this.maxDist = maxDist;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    private static final class ImpactSpark {
        final double ox, oy, oz;
        final float vx, vy, vz;
        final float size;
        final int r, g, b;
        final long startTick;
        final float durationTicks;

        ImpactSpark(double ox, double oy, double oz, float vx, float vy, float vz,
                    float size, int r, int g, int b, long startTick, float durationTicks) {
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.size = size;
            this.r = r;
            this.g = g;
            this.b = b;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    public static void clear() {
        TRAILS.clear();
        FLURRY_CUTS.clear();
        LIGHTNING_BOLTS.clear();
        AFTERIMAGES.clear();
        SHOCKWAVES.clear();
        PIERCE_RINGS.clear();
        TOSSED_PAIRS.clear();
        SPARKS.clear();
    }

    public static void spawnMoveTrail(int attackerId, Vec3 anchor, float yawDeg, float pitchDeg,
                                      DualBladeMoveType moveType, float animDurationTicks,
                                      int powerTier, long clientTick) {
        WeaponsConfig cfg = WeaponsConfig.get();
        if (!cfg.enableSlashRibbon || !cfg.enableSlashVfx) return;
        for (int i = TRAILS.size() - 1; i >= 0; i--) {
            MoveTrail ex = TRAILS.get(i);
            if (ex.attackerId == attackerId && ex.moveType == moveType && (clientTick - ex.startTick) <= 2L) return;
        }

        List<RibbonStrip> strips = buildShadowAssassinStrips(moveType);
        if (strips.isEmpty()) return;
        float dur = moveType.isHeavyFinisherOrCyclone()
                ? Mth.clamp(animDurationTicks * 0.85F, 6.2F, 13.0F)
                : Mth.clamp(animDurationTicks * 0.92F, 4.8F, 7.2F);

        if (TRAILS.size() >= MAX_ACTIVE_TRAILS) TRAILS.remove(0);
        TRAILS.add(new MoveTrail(attackerId, moveType, anchor, yawDeg, pitchDeg, powerTier, clientTick, dur, strips));
    }

    /** Spawn 7 vòng sóng xuyên phá nhỏ màu tím neon liên tiếp tại mũi dao cho **Vital Strike Rush**! */
    public static void spawnVitalPierceRings(int ownerId, Vec3 origin, float yawDeg, float pitchDeg, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        for (int i = 0; i < 7; i++) {
            float side = (i % 2 == 0) ? -0.34F : 0.34F;
            float yOff = ((i % 3) - 1) * 0.14F;
            float dist = 1.45F + (i % 2) * 0.38F + (i == 6 ? 0.45F : 0.0F);
            float delay = 2.6F + i * 1.35F;
            if (PIERCE_RINGS.size() >= MAX_ACTIVE_PIERCE_RINGS) PIERCE_RINGS.remove(0);
            PIERCE_RINGS.add(new VitalPierceRing(ownerId, origin, yawDeg, pitchDeg,
                    side, yOff, dist, clientTick + delay, 4.2F));
        }
    }

    /** Spawn cặp đoản đao 3D xoay tròn bọc aura tím bay song song 6 blocks rồi hút về tay (`Ruler's Authority Dagger Toss`)! */
    public static void spawnRulersDaggerTossFlight(int ownerId, Vec3 origin, float yawDeg, float pitchDeg,
                                                   float maxDist, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        if (TOSSED_PAIRS.size() >= MAX_ACTIVE_TOSSED_PAIRS) TOSSED_PAIRS.remove(0);
        TOSSED_PAIRS.add(new ThrownDaggerPair(ownerId, origin, yawDeg, pitchDeg, maxDist, clientTick, 10.5F));
    }

    /** Spawn **Shadow Decoy** bị chém vỡ tan biến tại chỗ cũ khi kích hoạt **Shadow Mirage Dodge**! */
    public static void spawnMirageDecoyShatter(ClientLevel level, int ownerId, Vec3 oldPos, float oldYaw, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        ResourceLocation skin = DefaultPlayerSkin.getDefaultTexture();
        Entity ent = level.getEntity(ownerId);
        if (ent instanceof AbstractClientPlayer acp) {
            skin = acp.getSkin().texture();
        }
        if (AFTERIMAGES.size() >= MAX_ACTIVE_AFTERIMAGES) AFTERIMAGES.remove(0);
        AFTERIMAGES.add(new ShadowAfterimage(oldPos.x, oldPos.y, oldPos.z, oldYaw, 4, skin, clientTick, 6.0F));

        // 2 đường chém cắt vỡ Tàn Ảnh Bóng Tối!
        for (int side = -1; side <= 1; side += 2) {
            if (FLURRY_CUTS.size() >= MAX_ACTIVE_FLURRY_CUTS) FLURRY_CUTS.remove(0);
            FLURRY_CUTS.add(new TargetSlashCut(
                    oldPos.x, oldPos.y + 1.05, oldPos.z,
                    oldYaw, 6.0F, side * 42.0F,
                    1.65F, 0.24F, RibbonPalette.MONARCH_LIGHTNING, clientTick, 6.0F));
        }
        spawnImpactSparks(oldPos.add(0.0, 1.0, 0.0), clientTick);
    }

    /** Dấu cắt cổ chữ X tím rực sau lưng mục tiêu của **Shadow Step Backstab**! */
    public static void spawnBackstabCrossX(Vec3 hitPos, float yawDeg, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        for (int side = -1; side <= 1; side += 2) {
            if (FLURRY_CUTS.size() >= MAX_ACTIVE_FLURRY_CUTS) FLURRY_CUTS.remove(0);
            FLURRY_CUTS.add(new TargetSlashCut(
                    hitPos.x, hitPos.y, hitPos.z,
                    yawDeg, 4.0F, side * 44.0F,
                    2.15F, 0.32F, RibbonPalette.MONARCH_LIGHTNING, clientTick, 7.2F));
        }
        spawnCritBurst(hitPos, clientTick);
    }

    /** Tia lửa tím gạt văng vũ khí địch + sóng tròn ngắn khi **Dagger Deflect Parry** thành công! */
    public static void spawnParryDeflectBurst(Vec3 sparkPos, float yawDeg, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        if (SHOCKWAVES.size() >= MAX_ACTIVE_SHOCKWAVES) SHOCKWAVES.remove(0);
        SHOCKWAVES.add(new ShadowShockwave(sparkPos.x, sparkPos.y - 0.85, sparkPos.z, 2.2F, clientTick, 6.0F));
        for (int side = -1; side <= 1; side += 2) {
            if (FLURRY_CUTS.size() >= MAX_ACTIVE_FLURRY_CUTS) FLURRY_CUTS.remove(0);
            FLURRY_CUTS.add(new TargetSlashCut(
                    sparkPos.x, sparkPos.y, sparkPos.z,
                    yawDeg, 0.0F, side * 52.0F,
                    1.45F, 0.22F, RibbonPalette.MONARCH_LIGHTNING, clientTick, 5.5F));
        }
        spawnCritBurst(sparkPos, clientTick);
    }

    public static void spawnMutilationBlitzFlurry(DualBladeDashVfxPayload p, long clientTick) {
        WeaponsConfig cfg = WeaponsConfig.get();
        if (!cfg.enableSlashRibbon && !cfg.enableSlashVfx) return;
        Minecraft mc = Minecraft.getInstance();
        RandomSource rng = mc.level != null ? mc.level.random : RandomSource.create();
        int slashCount = 14;
        for (Vec3 targetPos : p.targetCenters()) {
            for (int i = 0; i < slashCount; i++) {
                RibbonPalette pal = (i % 3 == 0) ? RibbonPalette.MONARCH_LIGHTNING
                        : (i % 2 == 0 ? RibbonPalette.SHADOW_VIOLET : RibbonPalette.ABYSS_INDIGO);
                float yaw = p.yawDeg() + (i * 41.0F) + (rng.nextFloat() - 0.5F) * 32.0F;
                float pitch = -48.0F + (i % 5) * 24.0F + (rng.nextFloat() - 0.5F) * 16.0F;
                float roll = ((i % 2 == 0) ? 42.0F : -42.0F) + (rng.nextFloat() - 0.5F) * 26.0F;
                double ox = (rng.nextDouble() - 0.5) * 0.65;
                double oy = (rng.nextDouble() - 0.5) * 0.78;
                double oz = (rng.nextDouble() - 0.5) * 0.65;
                float delayTicks = i * 1.25F;
                if (FLURRY_CUTS.size() >= MAX_ACTIVE_FLURRY_CUTS) FLURRY_CUTS.remove(0);
                FLURRY_CUTS.add(new TargetSlashCut(
                        targetPos.x + ox, targetPos.y + oy, targetPos.z + oz,
                        yaw, pitch, roll,
                        1.85F + rng.nextFloat() * 0.65F,
                        0.26F + rng.nextFloat() * 0.10F,
                        pal, clientTick + delayTicks, 6.8F));
                if (i % 2 == 0) {
                    double a0 = rng.nextDouble() * Math.PI * 2.0;
                    double a1 = a0 + Math.PI * (0.65 + rng.nextDouble() * 0.7);
                    Vec3 bFrom = targetPos.add(Math.cos(a0) * 1.65, (rng.nextDouble() - 0.3) * 1.6, Math.sin(a0) * 1.65);
                    Vec3 bTo = targetPos.add(Math.cos(a1) * 1.55, (rng.nextDouble() - 0.5) * 1.4, Math.sin(a1) * 1.55);
                    addLightningBolt(bFrom, bTo, 5, 0.34F, 0.085F, rng, clientTick + delayTicks, 4.2F);
                }
            }
            spawnImpactSparks(targetPos, clientTick);
        }
    }

    public static void spawnShadowAfterimage(ClientLevel level, int attackerId, Vec3 clonePos, float cloneYaw,
                                             int poseVariant, Vec3 targetCenter, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        ResourceLocation skin = DefaultPlayerSkin.getDefaultTexture();
        Entity ent = level.getEntity(attackerId);
        if (ent instanceof AbstractClientPlayer acp) {
            skin = acp.getSkin().texture();
        }
        if (AFTERIMAGES.size() >= MAX_ACTIVE_AFTERIMAGES) AFTERIMAGES.remove(0);
        AFTERIMAGES.add(new ShadowAfterimage(
                clonePos.x, clonePos.y, clonePos.z,
                cloneYaw, Math.floorMod(poseVariant, 4), skin, clientTick, 4.5F));

        RandomSource rng = level.random;
        addLightningBolt(clonePos.add(0.0, 1.0, 0.0), targetCenter, 5, 0.32F, 0.095F, rng, clientTick, 4.2F);
        if (FLURRY_CUTS.size() >= MAX_ACTIVE_FLURRY_CUTS) FLURRY_CUTS.remove(0);
        FLURRY_CUTS.add(new TargetSlashCut(
                targetCenter.x + (rng.nextDouble() - 0.5) * 0.45,
                targetCenter.y + (rng.nextDouble() - 0.5) * 0.55,
                targetCenter.z + (rng.nextDouble() - 0.5) * 0.45,
                cloneYaw, (rng.nextFloat() - 0.5F) * 55.0F, (poseVariant % 2 == 0) ? 40.0F : -40.0F,
                2.05F, 0.28F,
                (poseVariant % 2 == 0) ? RibbonPalette.MONARCH_LIGHTNING : RibbonPalette.SHADOW_VIOLET,
                clientTick, 5.8F));
    }

    public static void spawnExecutionShockwave(Vec3 impact, float radius, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        Minecraft mc = Minecraft.getInstance();
        RandomSource rng = mc.level != null ? mc.level.random : RandomSource.create();

        if (SHOCKWAVES.size() >= MAX_ACTIVE_SHOCKWAVES) SHOCKWAVES.remove(0);
        SHOCKWAVES.add(new ShadowShockwave(impact.x, impact.y, impact.z, radius, clientTick, 11.0F));

        for (int i = 0; i < 3; i++) {
            double ox = (rng.nextDouble() - 0.5) * 0.6;
            double oz = (rng.nextDouble() - 0.5) * 0.6;
            addLightningBolt(impact.add(ox, 5.5, oz), impact.add(0.0, 0.1, 0.0), 7, 0.48F, 0.16F, rng, clientTick, 7.5F);
        }
        for (int side = -1; side <= 1; side += 2) {
            if (FLURRY_CUTS.size() >= MAX_ACTIVE_FLURRY_CUTS) FLURRY_CUTS.remove(0);
            FLURRY_CUTS.add(new TargetSlashCut(
                    impact.x, impact.y + 0.65, impact.z,
                    rng.nextFloat() * 180.0F, 12.0F, side * 46.0F,
                    2.85F, 0.42F, RibbonPalette.MONARCH_LIGHTNING, clientTick, 8.5F));
        }
        spawnCritBurst(impact.add(0.0, 0.5, 0.0), clientTick);
    }

    public static void spawnHit5RulerXBurst(Vec3 center, float yawDeg, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        if (SHOCKWAVES.size() >= MAX_ACTIVE_SHOCKWAVES) SHOCKWAVES.remove(0);
        SHOCKWAVES.add(new ShadowShockwave(center.x, center.y - 0.72, center.z, 3.0F, clientTick, 8.0F));

        for (int side = -1; side <= 1; side += 2) {
            if (FLURRY_CUTS.size() >= MAX_ACTIVE_FLURRY_CUTS) FLURRY_CUTS.remove(0);
            FLURRY_CUTS.add(new TargetSlashCut(
                    center.x, center.y, center.z,
                    yawDeg, 8.0F, side * 45.0F,
                    2.55F, 0.38F, RibbonPalette.MONARCH_LIGHTNING, clientTick, 7.5F));
        }
        spawnCritBurst(center, clientTick);
    }

    private static void addLightningBolt(Vec3 from, Vec3 to, int segs, float jitter, float width,
                                         RandomSource rng, float startTickF, float dur) {
        if (LIGHTNING_BOLTS.size() >= MAX_ACTIVE_LIGHTNING) LIGHTNING_BOLTS.remove(0);
        LIGHTNING_BOLTS.add(new PurpleLightningBolt(from, to, segs, jitter, width, rng, startTickF, dur));
    }

    public static void spawnImpactSparks(Vec3 hitPos, long clientTick) {
        WeaponsConfig cfg = WeaponsConfig.get();
        if (!cfg.enableSlashRibbon && !cfg.enableSlashVfx) return;
        Minecraft mc = Minecraft.getInstance();
        RandomSource rng = mc.level != null ? mc.level.random : RandomSource.create();
        int count = 6 + rng.nextInt(3);
        for (int i = 0; i < count; i++) {
            double theta = rng.nextDouble() * Math.PI * 2.0;
            double phi = (rng.nextDouble() - 0.35) * Math.PI * 0.75;
            float speed = 0.24F + rng.nextFloat() * 0.34F;
            float vx = (float) (Math.cos(theta) * Math.cos(phi) * speed);
            float vy = (float) (Math.sin(phi) * speed + 0.08);
            float vz = (float) (Math.sin(theta) * Math.cos(phi) * speed);
            boolean bright = (i % 2 == 0);
            int r = bright ? 186 : 138;
            int g = bright ? 96 : 43;
            int b = bright ? 255 : 226;
            float size = 0.068F + rng.nextFloat() * 0.045F;
            if (SPARKS.size() >= MAX_ACTIVE_SPARKS) SPARKS.remove(0);
            SPARKS.add(new ImpactSpark(hitPos.x, hitPos.y, hitPos.z, vx, vy, vz, size, r, g, b, clientTick, 5.2F));
        }
    }

    public static void spawnCritBurst(Vec3 hitPos, long clientTick) {
        WeaponsConfig cfg = WeaponsConfig.get();
        if (!cfg.enableSlashRibbon && !cfg.enableSlashVfx) return;
        Minecraft mc = Minecraft.getInstance();
        RandomSource rng = mc.level != null ? mc.level.random : RandomSource.create();
        int count = 11;
        for (int i = 0; i < count; i++) {
            double theta = (Math.PI * 2.0 * i) / count + (rng.nextDouble() - 0.5) * 0.25;
            double phi = (rng.nextDouble() - 0.30) * Math.PI * 0.65;
            float speed = 0.30F + rng.nextFloat() * 0.34F;
            float vx = (float) (Math.cos(theta) * Math.cos(phi) * speed);
            float vy = (float) (Math.sin(phi) * speed + 0.12);
            float vz = (float) (Math.sin(theta) * Math.cos(phi) * speed);
            int lane = i % 3;
            int r = (lane == 0) ? 248 : (lane == 1 ? 148 : 138);
            int g = (lane == 0) ? 228 : (lane == 1 ? 0 : 43);
            int b = (lane == 0) ? 255 : (lane == 1 ? 211 : 226);
            float size = 0.095F + rng.nextFloat() * 0.055F;
            if (SPARKS.size() >= MAX_ACTIVE_SPARKS) SPARKS.remove(0);
            SPARKS.add(new ImpactSpark(hitPos.x, hitPos.y, hitPos.z, vx, vy, vz, size, r, g, b, clientTick, 6.2F));
        }
    }

    private static List<RibbonStrip> buildShadowAssassinStrips(DualBladeMoveType move) {
        List<RibbonStrip> list = new ArrayList<>(3);
        switch (move) {
            case COMBO_1 -> list.add(sampleArcStrip(20, -112.0F, 118.0F, 0.42F, 1.92F, 0.30F, -0.06F, 0.08F, 0.0F, 0.32F, RibbonPalette.SHADOW_VIOLET));
            case COMBO_2 -> list.add(sampleReverseLeftArcStrip(20, 74.0F, -118.0F, 0.40F, 1.88F, -0.34F, 0.62F, 0.16F, 0.0F, 0.32F, RibbonPalette.ABYSS_INDIGO));
            case COMBO_3 -> {
                list.add(sampleThrustBeamStrip(14, -0.26F, 0.02F, 2.25F, 0.00F, 0.34F, RibbonPalette.SHADOW_VIOLET));
                list.add(sampleThrustBeamStrip(14,  0.26F, 0.08F, 2.38F, 0.36F, 0.34F, RibbonPalette.MONARCH_LIGHTNING));
            }
            case COMBO_4 -> {
                float outerR = (float) Mth.clamp(WeaponsConfig.get().cycloneRadius * 0.68, 2.10, 2.95);
                list.add(sampleArcStrip(30, -180.0F, 195.0F, outerR * 0.28F, outerR, 0.04F, 0.04F, 0.04F, 0.0F, 0.46F, RibbonPalette.SHADOW_VIOLET));
                list.add(sampleReverseLeftArcStrip(30, -10.0F, 365.0F, outerR * 0.26F, outerR * 0.94F, 0.22F, 0.18F, -0.04F, 0.02F, 0.46F, RibbonPalette.ABYSS_INDIGO));
            }
            case COMBO_5 -> {
                list.add(sampleDiagonalSlamStrip(20, -1.0F, 2.22F, 0.22F, 0.34F, RibbonPalette.MONARCH_LIGHTNING));
                list.add(sampleDiagonalSlamStrip(20,  1.0F, 2.22F, 0.24F, 0.34F, RibbonPalette.SHADOW_VIOLET));
            }
            case VITAL_STRIKE_RUSH -> {
                // Liên hoàn đâm 6 nhịp + đâm kép đẩy lùi
                list.add(sampleThrustBeamStrip(14, -0.34F, -0.06F, 2.35F, 0.16F, 0.26F, RibbonPalette.SHADOW_VIOLET));
                list.add(sampleThrustBeamStrip(14,  0.34F,  0.10F, 2.40F, 0.34F, 0.26F, RibbonPalette.MONARCH_LIGHTNING));
                list.add(sampleThrustBeamStrip(16,  0.00F,  0.02F, 2.85F, 0.68F, 0.24F, RibbonPalette.MONARCH_LIGHTNING));
            }
            case SHADOW_STEP_BACKSTAB -> {
                list.add(sampleDiagonalSlamStrip(18, -1.0F, 2.05F, 0.40F, 0.32F, RibbonPalette.MONARCH_LIGHTNING));
                list.add(sampleDiagonalSlamStrip(18,  1.0F, 2.05F, 0.42F, 0.32F, RibbonPalette.SHADOW_VIOLET));
            }
            case RULERS_DAGGER_TOSS -> {
                list.add(sampleArcStrip(18, -110.0F, 110.0F, 0.42F, 1.98F, 0.22F, -0.18F, 0.10F, 0.72F, 0.24F, RibbonPalette.MONARCH_LIGHTNING));
            }
            case AIR_1_SPIN -> {
                list.add(sampleArcStrip(18, -108.0F, 114.0F, 0.40F, 1.92F, 0.24F, -0.24F, 0.12F, 0.0F, 0.32F, RibbonPalette.SHADOW_VIOLET));
                list.add(sampleReverseLeftArcStrip(18, 108.0F, -114.0F, 0.38F, 1.88F, -0.22F, 0.28F, -0.10F, 0.06F, 0.32F, RibbonPalette.ABYSS_INDIGO));
            }
            case AIR_2_WHEEL -> {
                // Vòng tròn lửa tím thẳng đứng Pitch +360° trên không!
                list.add(sampleVerticalWheelStrip(26, -0.26F, 0.44F, 1.95F, 0.0F, 0.56F, RibbonPalette.MONARCH_LIGHTNING));
                list.add(sampleVerticalWheelStrip(26,  0.26F, 0.44F, 1.92F, 0.05F, 0.56F, RibbonPalette.SHADOW_VIOLET));
            }
            case AIR_3_METEOR -> {
                list.add(sampleThrustBeamStrip(14, -0.24F, -0.45F, 1.75F, 0.0F, 0.45F, RibbonPalette.MONARCH_LIGHTNING));
                list.add(sampleThrustBeamStrip(14,  0.24F, -0.45F, 1.75F, 0.0F, 0.45F, RibbonPalette.ABYSS_INDIGO));
            }
            case DAGGER_DEFLECT_PARRY -> {
                list.add(sampleReverseLeftArcStrip(16, 60.0F, -110.0F, 0.36F, 1.68F, -0.24F, 0.65F, 0.18F, 0.20F, 0.34F, RibbonPalette.MONARCH_LIGHTNING));
            }
            case PARRY_LETHAL_COUNTER -> {
                list.add(sampleThrustBeamStrip(16, -0.16F, 0.08F, 2.90F, 0.0F, 0.32F, RibbonPalette.MONARCH_LIGHTNING));
                list.add(sampleThrustBeamStrip(16,  0.16F, 0.04F, 2.75F, 0.08F, 0.32F, RibbonPalette.SHADOW_VIOLET));
            }
            default -> {}
        }
        return list;
    }

    private static RibbonStrip sampleArcStrip(int knots, float startDeg, float endDeg,
                                              float baseR, float tipR,
                                              float startY, float endY, float midArchY,
                                              float delayFrac, float speedFrac, RibbonPalette palette) {
        List<BladeKnot> list = new ArrayList<>(knots);
        for (int i = 0; i < knots; i++) {
            float u = i / (float) (knots - 1);
            float ang = Mth.lerp(u, startDeg, endDeg) * Mth.DEG_TO_RAD;
            float s = Mth.sin(ang);
            float c = Mth.cos(ang);
            float yTip = Mth.lerp(u, startY, endY) + Mth.sin(u * Mth.PI) * midArchY;
            float yBase = yTip * 0.40F;
            list.add(new BladeKnot(s * baseR, yBase, c * baseR, s * tipR, yTip, c * tipR));
        }
        return new RibbonStrip(list, delayFrac, speedFrac, palette);
    }

    /** Vòng tròn lửa tím dựng đứng theo trục dọc (`Pitch +360°`) cho **Aerial Shadow Reaper Hit 2**! */
    private static RibbonStrip sampleVerticalWheelStrip(int knots, float xOffset, float baseR, float tipR,
                                                        float delayFrac, float speedFrac, RibbonPalette palette) {
        List<BladeKnot> list = new ArrayList<>(knots);
        for (int i = 0; i < knots; i++) {
            float u = i / (float) (knots - 1);
            float ang = (u * 380.0F - 90.0F) * Mth.DEG_TO_RAD;
            float c = Mth.cos(ang);
            float s = Mth.sin(ang);
            list.add(new BladeKnot(xOffset, s * baseR, c * baseR, xOffset * 1.15F, s * tipR, c * tipR));
        }
        return new RibbonStrip(list, delayFrac, speedFrac, palette);
    }

    private static RibbonStrip sampleReverseLeftArcStrip(int knots, float startDeg, float endDeg,
                                                         float baseR, float tipR,
                                                         float startY, float endY, float midArchY,
                                                         float delayFrac, float speedFrac, RibbonPalette palette) {
        List<BladeKnot> list = new ArrayList<>(knots);
        float dirSign = (endDeg >= startDeg) ? 1.0F : -1.0F;
        float lagRad = -dirSign * 14.0F * Mth.DEG_TO_RAD;
        for (int i = 0; i < knots; i++) {
            float u = i / (float) (knots - 1);
            float baseAng = Mth.lerp(u, startDeg, endDeg) * Mth.DEG_TO_RAD;
            float tipAng = baseAng + lagRad;
            float yTip = Mth.lerp(u, startY, endY) + Mth.sin(u * Mth.PI) * midArchY;
            float yBase = yTip * 0.56F + 0.06F;
            float bx = Mth.sin(baseAng) * baseR + 0.22F;
            float bz = Mth.cos(baseAng) * baseR - 0.14F;
            float tx = Mth.sin(tipAng) * tipR + 0.22F;
            float tz = Mth.cos(tipAng) * tipR - 0.14F;
            list.add(new BladeKnot(bx, yBase, bz, tx, yTip, tz));
        }
        return new RibbonStrip(list, delayFrac, speedFrac, palette);
    }

    private static RibbonStrip sampleDiagonalSlamStrip(int knots, float sideSign, float reach,
                                                       float delayFrac, float speedFrac, RibbonPalette palette) {
        List<BladeKnot> list = new ArrayList<>(knots);
        for (int i = 0; i < knots; i++) {
            float u = i / (float) (knots - 1);
            float ang = Mth.lerp(u, -82.0F, 80.0F) * Mth.DEG_TO_RAD;
            float fwd = Mth.cos(ang);
            float swing = Mth.sin(ang);
            float tilt = 44.0F * Mth.DEG_TO_RAD;
            float lx = sideSign * (-swing * Mth.cos(tilt));
            float ly = -swing * Mth.sin(tilt) + 0.22F;
            float lz = fwd * 0.96F + 0.44F;
            list.add(new BladeKnot(lx * (reach * 0.24F), ly * (reach * 0.24F), lz * (reach * 0.24F),
                    lx * reach, ly * reach, lz * reach));
        }
        return new RibbonStrip(list, delayFrac, speedFrac, palette);
    }

    private static RibbonStrip sampleThrustBeamStrip(int knots, float sideOffsetX, float yOffset,
                                                     float length, float delayFrac, float speedFrac, RibbonPalette palette) {
        List<BladeKnot> list = new ArrayList<>(knots);
        for (int i = 0; i < knots; i++) {
            float u = i / (float) (knots - 1);
            float z = 0.28F + u * length;
            float spread = 0.32F * (1.0F - u * 0.55F);
            list.add(new BladeKnot(
                    sideOffsetX * 0.72F, yOffset - spread * 0.46F, z,
                    sideOffsetX + (sideOffsetX < 0 ? -spread : spread), yOffset + spread * 0.68F, z + 0.16F
            ));
        }
        return new RibbonStrip(list, delayFrac, speedFrac, palette);
    }

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        if (TRAILS.isEmpty() && FLURRY_CUTS.isEmpty() && LIGHTNING_BOLTS.isEmpty()
                && AFTERIMAGES.isEmpty() && SHOCKWAVES.isEmpty() && PIERCE_RINGS.isEmpty()
                && TOSSED_PAIRS.isEmpty() && SPARKS.isEmpty()) {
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
        int localPlayerId = mc.player != null ? mc.player.getId() : -1;
        boolean firstPerson = !camera.isDetached();

        TRAILS.removeIf(tr -> Math.max(0.0F, nowF - tr.startTick) >= tr.durationTicks);
        FLURRY_CUTS.removeIf(cut -> (nowF - cut.startTickF) >= cut.durationTicks);
        LIGHTNING_BOLTS.removeIf(lb -> (nowF - lb.startTickF) >= lb.durationTicks);
        AFTERIMAGES.removeIf(ai -> (nowF - ai.startTickF) >= ai.durationTicks);
        SHOCKWAVES.removeIf(sw -> Math.max(0.0F, nowF - sw.startTick) >= sw.durationTicks);
        PIERCE_RINGS.removeIf(pr -> (nowF - pr.startTickF) >= pr.durationTicks);
        TOSSED_PAIRS.removeIf(tp -> Math.max(0.0F, nowF - tp.startTick) >= tp.durationTicks);
        SPARKS.removeIf(sp -> Math.max(0.0F, nowF - sp.startTick) >= sp.durationTicks);

        // Pass 0a: Cặp đoản đao 3D xoay tròn bay 6 blocks rồi hút ngược về tay (`Ruler's Authority Dagger Toss`)!
        if (!TOSSED_PAIRS.isEmpty()) {
            renderThrownDaggerModels(poseStack, consumers, level, camPos, nowF, partialTick);
        }

        // Pass 0b: Bóng ảnh Shadow Afterimage Clones & Shattering Shadow Decoy!
        if (!AFTERIMAGES.isEmpty()) {
            renderShadowAfterimages(poseStack, consumers, camPos, nowF);
        }

        boolean hasRibbons = !TRAILS.isEmpty() || !FLURRY_CUTS.isEmpty();

        if (hasRibbons) {
            VertexConsumer bodyVc = consumers.getBuffer(RibbonRenderTypes.RIBBON_BODY);
            renderRibbonPass(poseStack, bodyVc, false, level, camPos, nowF, partialTick, localPlayerId, firstPerson);
        }
        if (hasRibbons) {
            VertexConsumer glowVc = consumers.getBuffer(RibbonRenderTypes.RIBBON_GLOW);
            renderRibbonPass(poseStack, glowVc, true, level, camPos, nowF, partialTick, localPlayerId, firstPerson);
        }

        if (!LIGHTNING_BOLTS.isEmpty()) {
            VertexConsumer boltVc = consumers.getBuffer(RibbonRenderTypes.LIGHTNING_GLOW);
            for (PurpleLightningBolt lb : LIGHTNING_BOLTS) {
                float age = nowF - lb.startTickF;
                if (age < 0.0F) continue;
                renderPurpleLightning(poseStack, boltVc, camPos, lb, age / lb.durationTicks);
            }
        }

        // Vòng sóng xung kích + vòng xuyên phá Vital Strike Rush + vòng aura máy cưa cặp đoản đao bay!
        if (!SHOCKWAVES.isEmpty() || !PIERCE_RINGS.isEmpty() || !TOSSED_PAIRS.isEmpty()) {
            VertexConsumer swVc = consumers.getBuffer(RibbonRenderTypes.SHOCKWAVE_RING);
            for (ShadowShockwave sw : SHOCKWAVES) {
                float age = Math.max(0.0F, nowF - sw.startTick);
                renderShadowShockwave(poseStack, swVc, camPos, sw, age / sw.durationTicks);
            }
            for (VitalPierceRing pr : PIERCE_RINGS) {
                float age = nowF - pr.startTickF;
                if (age < 0.0F) continue;
                renderVitalPierceRing(poseStack, swVc, level, camPos, pr, age / pr.durationTicks, partialTick);
            }
            for (ThrownDaggerPair tp : TOSSED_PAIRS) {
                float age = Math.max(0.0F, nowF - tp.startTick);
                renderThrownDaggerAuraRings(poseStack, swVc, level, camPos, tp, age / tp.durationTicks, partialTick);
            }
        }

        if (!SPARKS.isEmpty()) {
            VertexConsumer sparkVc = consumers.getBuffer(RibbonRenderTypes.SPARK_GLOW);
            for (ImpactSpark sp : SPARKS) {
                float age = Math.max(0.0F, nowF - sp.startTick);
                renderImpactSpark(poseStack, sparkVc, camera, camPos, sp, age / sp.durationTicks);
            }
        }
    }

    private static Vec3 computeThrownDaggerCenter(ClientLevel level, ThrownDaggerPair tp, float progress, float partialTick) {
        Vec3 handAnchor = tp.origin;
        Entity owner = level.getEntity(tp.ownerId);
        if (owner != null && owner.isAlive()) {
            handAnchor = owner.getPosition(partialTick).add(0.0, owner.getBbHeight() * 0.58, 0.0);
        }
        Vec3 peak = tp.origin.add(tp.dir.scale(tp.maxDist));
        if (progress < 0.28F) {
            float out = DualBladeAnimState.easeOutQuart(progress / 0.28F);
            return tp.origin.lerp(peak, out);
        }
        if (progress < 0.72F) {
            return peak; // Xoay máy cưa tại chỗ ở khoảng cách 6 blocks!
        }
        float back = DualBladeAnimState.easeInOutCubic((progress - 0.72F) / 0.28F);
        return peak.lerp(handAnchor, back);
    }

    /** Vẽ 2 thanh đoản đao 3D xoay tròn tốc độ máy cưa bay song song (`Ruler's Authority Dagger Toss`)! */
    private static void renderThrownDaggerModels(PoseStack poseStack, MultiBufferSource consumers,
                                                 ClientLevel level, Vec3 camPos, float nowF, float partialTick) {
        if (cachedKnifeStack == null) {
            cachedKnifeStack = new ItemStack(ModItems.DUAL_KNIFE);
        }
        Minecraft mc = Minecraft.getInstance();
        DualBladeGeoRenderer.setCurrentRenderEntityId(-1); // Luôn hiện model đoản đao bay 3D!
        for (ThrownDaggerPair tp : TOSSED_PAIRS) {
            float age = Math.max(0.0F, nowF - tp.startTick);
            float progress = Mth.clamp(age / tp.durationTicks, 0.0F, 1.0F);
            Vec3 center = computeThrownDaggerCenter(level, tp, progress, partialTick);
            float spinDeg = age * 92.0F; // Xoay ~1840°/giây như cặp máy cưa!

            for (int side = -1; side <= 1; side += 2) {
                Vec3 pos = center.add(tp.right.scale(side * 0.48));
                poseStack.pushPose();
                poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(-tp.yawDeg + spinDeg * side));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.scale(1.18F, 1.18F, 1.18F);
                mc.getItemRenderer().renderStatic(
                        cachedKnifeStack,
                        side < 0 ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY,
                        poseStack,
                        consumers,
                        level,
                        0
                );
                poseStack.popPose();
            }
        }
    }

    private static void renderThrownDaggerAuraRings(PoseStack poseStack, VertexConsumer vc, ClientLevel level,
                                                    Vec3 camPos, ThrownDaggerPair tp, float progress, float partialTick) {
        Vec3 center = computeThrownDaggerCenter(level, tp, progress, partialTick);
        float fade = progress < 0.12F ? (progress / 0.12F) : (1.0F - Mth.clamp((progress - 0.85F) / 0.15F, 0.0F, 1.0F));
        int a1 = Mth.clamp(Math.round(fade * 235.0F), 0, 255);
        int a2 = Mth.clamp(Math.round(fade * 195.0F), 0, 255);
        float spin = progress * 720.0F;

        for (int side = -1; side <= 1; side += 2) {
            Vec3 pos = center.add(tp.right.scale(side * 0.48));
            poseStack.pushPose();
            poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(spin * side));
            VfxRenderHelper.drawHorizontalQuad(vc, poseStack.last(), 0.0F, 0.92F, 138, 43, 226, a1);
            VfxRenderHelper.drawHorizontalQuad(vc, poseStack.last(), 0.04F, 0.62F, 148, 0, 211, a2);
            poseStack.popPose();
        }
    }

    private static void renderVitalPierceRing(PoseStack poseStack, VertexConsumer vc, ClientLevel level,
                                              Vec3 camPos, VitalPierceRing pr, float progress, float partialTick) {
        float expand = DualBladeAnimState.easeOutExpo(Mth.clamp(progress, 0.0F, 1.0F));
        float fade = 1.0F - Mth.clamp((progress - 0.25F) / 0.75F, 0.0F, 1.0F);
        if (fade <= 0.02F) return;

        Vec3 base = new Vec3(pr.fallbackX, pr.fallbackY, pr.fallbackZ);
        Entity owner = level.getEntity(pr.ownerId);
        if (owner != null && owner.isAlive()) {
            base = owner.getPosition(partialTick).add(0.0, owner.getBbHeight() * 0.58, 0.0);
        }
        Vec3 fwd = Vec3.directionFromRotation(Mth.clamp(pr.pitchDeg, -35.0F, 35.0F) * 0.45F, pr.yawDeg).normalize();
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        if (right.lengthSqr() > 1e-4) right = right.normalize();
        Vec3 pos = base.add(fwd.scale(pr.forwardDist + expand * 0.55F)).add(right.scale(pr.sideOff)).add(0.0, pr.yOff, 0.0);

        float r = 0.22F + expand * 0.52F;
        int alpha = Mth.clamp(Math.round(fade * 245.0F), 0, 255);
        poseStack.pushPose();
        poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-pr.yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        VfxRenderHelper.drawHorizontalQuad(vc, poseStack.last(), 0.0F, r, 148, 0, 211, alpha);
        VfxRenderHelper.drawHorizontalQuad(vc, poseStack.last(), 0.02F, r * 0.62F, 240, 210, 255, alpha);
        poseStack.popPose();
    }

    private static void renderShadowAfterimages(PoseStack poseStack, MultiBufferSource consumers,
                                                Vec3 camPos, float nowF) {
        if (cachedAfterimageModel == null) {
            cachedAfterimageModel = new PlayerModel<>(
                    Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            cachedAfterimageModel.young = false;
        }
        PlayerModel<AbstractClientPlayer> model = cachedAfterimageModel;

        for (ShadowAfterimage ai : AFTERIMAGES) {
            float age = nowF - ai.startTickF;
            if (age < 0.0F) continue;
            float progress = Mth.clamp(age / ai.durationTicks, 0.0F, 1.0F);
            float fade = (1.0F - progress) * (1.0F - progress * 0.45F);
            if (fade <= 0.02F) continue;

            applyAfterimageSlashPose(model, ai.poseVariant);

            poseStack.pushPose();
            poseStack.translate(ai.x - camPos.x, ai.y - camPos.y + (ai.poseVariant == 4 ? progress * 0.24 : 0.0), ai.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - ai.yawDeg));
            float shatterScale = ai.poseVariant == 4 ? (1.0F + progress * 0.28F) : 1.0F;
            poseStack.scale(-0.9375F * shatterScale, -0.9375F * shatterScale, 0.9375F * shatterScale);
            poseStack.translate(0.0F, -1.501F, 0.0F);

            int bodyAlpha = Mth.clamp(Math.round(fade * 175.0F), 0, 255);
            int shadowCoreColor = FastColor.ARGB32.color(bodyAlpha, 18, 4, 34);
            VertexConsumer shadowVc = consumers.getBuffer(RenderType.entityTranslucent(ai.skinTexture));
            model.renderToBuffer(poseStack, shadowVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, shadowCoreColor);

            poseStack.pushPose();
            poseStack.scale(1.06F, 1.04F, 1.06F);
            int rimAlpha = Mth.clamp(Math.round(fade * 145.0F), 0, 255);
            int purpleRimColor = FastColor.ARGB32.color(rimAlpha, 152, 46, 245);
            VertexConsumer rimVc = consumers.getBuffer(RenderType.entityTranslucentEmissive(ai.skinTexture));
            model.renderToBuffer(poseStack, rimVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, purpleRimColor);
            poseStack.popPose();

            poseStack.popPose();
        }
    }

    private static void applyAfterimageSlashPose(PlayerModel<AbstractClientPlayer> m, int variant) {
        m.setAllVisible(true);
        m.head.setRotation(0.10F, 0.0F, 0.0F);
        m.body.setRotation(0.32F, 0.0F, 0.0F);
        m.rightLeg.setRotation(0.55F, 0.0F, 0.14F);
        m.leftLeg.setRotation(-0.55F, 0.0F, -0.14F);
        switch (variant) {
            case 0 -> {
                m.body.yRot = -0.40F;
                m.rightArm.setRotation(-1.35F, -0.95F, 0.45F);
                m.leftArm.setRotation(0.58F, 0.20F, -0.45F);
            }
            case 1 -> {
                m.body.yRot = 0.42F;
                m.leftArm.setRotation(-1.90F, 0.90F, -0.25F);
                m.rightArm.setRotation(0.52F, -0.22F, 0.42F);
            }
            case 2 -> {
                m.body.xRot = 0.42F;
                m.rightArm.setRotation(-0.92F, -0.85F, 0.32F);
                m.leftArm.setRotation(-0.92F, 0.85F, -0.32F);
                m.leftLeg.setRotation(-0.85F, 0.0F, -0.18F);
                m.rightLeg.setRotation(0.45F, 0.0F, 0.18F);
            }
            case 4 -> {
                // Tàn Ảnh Bóng Tối bị chém vỡ trong tư thế Shadow Cross Block!
                m.body.xRot = 0.36F;
                m.rightArm.setRotation(-1.55F, -0.62F, 0.24F);
                m.leftArm.setRotation(-1.55F, 0.62F, -0.24F);
            }
            default -> {
                m.body.yRot = 0.25F;
                m.rightArm.setRotation(-1.38F, -0.25F, 1.38F);
                m.leftArm.setRotation(-1.38F, 0.25F, -1.38F);
            }
        }
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    private static void renderPurpleLightning(PoseStack poseStack, VertexConsumer vc, Vec3 camPos,
                                              PurpleLightningBolt lb, float progress) {
        float fade = progress < 0.15F
                ? (progress / 0.15F)
                : (1.0F - Mth.clamp((progress - 0.25F) / 0.75F, 0.0F, 1.0F));
        if (fade <= 0.02F) return;

        int aOuter = Mth.clamp(Math.round(fade * 235.0F), 0, 255);
        int aCore = Mth.clamp(Math.round(fade * 255.0F), 0, 255);
        PoseStack.Pose pose = poseStack.last();

        for (int i = 0; i < lb.x.length - 1; i++) {
            float x0 = (float) (lb.x[i] - camPos.x);
            float y0 = (float) (lb.y[i] - camPos.y);
            float z0 = (float) (lb.z[i] - camPos.z);
            float x1 = (float) (lb.x[i + 1] - camPos.x);
            float y1 = (float) (lb.y[i + 1] - camPos.y);
            float z1 = (float) (lb.z[i + 1] - camPos.z);

            float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
            float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-4F) continue;
            float ux = dx / len, uy = dy / len, uz = dz / len;
            float px = -uz, py = 0.0F, pz = ux;
            float plen = Mth.sqrt(px * px + pz * pz);
            if (plen < 1e-3F) {
                px = 1.0F; py = 0.0F; pz = 0.0F;
            } else {
                px /= plen; pz /= plen;
            }
            float qx = uy * pz - uz * py;
            float qy = uz * px - ux * pz;
            float qz = ux * py - uy * px;

            float w = lb.width * (1.0F - progress * 0.35F);
            emitQuad(vc, pose,
                    x0 - px * w, y0 - py * w, z0 - pz * w, 0.0F, 0.0F, 148, 0, 211, aOuter,
                    x0 + px * w, y0 + py * w, z0 + pz * w, 1.0F, 0.0F, 148, 0, 211, aOuter,
                    x1 + px * w, y1 + py * w, z1 + pz * w, 1.0F, 1.0F, 148, 0, 211, aOuter,
                    x1 - px * w, y1 - py * w, z1 - pz * w, 0.0F, 1.0F, 148, 0, 211, aOuter);
            emitQuad(vc, pose,
                    x0 - qx * w, y0 - qy * w, z0 - qz * w, 0.0F, 0.0F, 148, 0, 211, aOuter,
                    x0 + qx * w, y0 + qy * w, z0 + qz * w, 1.0F, 0.0F, 148, 0, 211, aOuter,
                    x1 + qx * w, y1 + qy * w, z1 + qz * w, 1.0F, 1.0F, 148, 0, 211, aOuter,
                    x1 - qx * w, y1 - qy * w, z1 - qz * w, 0.0F, 1.0F, 148, 0, 211, aOuter);
            float cw = w * 0.42F;
            emitQuad(vc, pose,
                    x0 - px * cw, y0 - py * cw, z0 - pz * cw, 0.25F, 0.0F, 245, 224, 255, aCore,
                    x0 + px * cw, y0 + py * cw, z0 + pz * cw, 0.75F, 0.0F, 245, 224, 255, aCore,
                    x1 + px * cw, y1 + py * cw, z1 + pz * cw, 0.75F, 1.0F, 245, 224, 255, aCore,
                    x1 - px * cw, y1 - py * cw, z1 - pz * cw, 0.25F, 1.0F, 245, 224, 255, aCore);
        }
    }

    private static void renderShadowShockwave(PoseStack poseStack, VertexConsumer vc, Vec3 camPos,
                                              ShadowShockwave sw, float progress) {
        float expand = DualBladeAnimState.easeOutExpo(Mth.clamp(progress, 0.0F, 1.0F));
        float fade = 1.0F - Mth.clamp((progress - 0.18F) / 0.82F, 0.0F, 1.0F);
        if (fade <= 0.02F) return;

        float r = sw.maxRadius * (0.20F + 0.80F * expand);
        int a1 = Mth.clamp(Math.round(fade * 235.0F), 0, 255);
        int a2 = Mth.clamp(Math.round(fade * 190.0F), 0, 255);

        poseStack.pushPose();
        poseStack.translate(sw.x - camPos.x, sw.y - camPos.y + 0.08, sw.z - camPos.z);
        VfxRenderHelper.drawHorizontalQuad(vc, poseStack.last(), 0.02F, r, 138, 43, 226, a1);
        poseStack.mulPose(Axis.YP.rotationDegrees(progress * 110.0F));
        VfxRenderHelper.drawHorizontalQuad(vc, poseStack.last(), 0.14F, r * 0.74F, 148, 0, 211, a2);
        poseStack.popPose();
    }

    private static void renderRibbonPass(PoseStack poseStack, VertexConsumer vc, boolean glowPass,
                                         ClientLevel level, Vec3 camPos, float nowF, float partialTick,
                                         int localPlayerId, boolean firstPerson) {
        for (MoveTrail tr : TRAILS) {
            float age = Math.max(0.0F, nowF - tr.startTick);
            float progress = Mth.clamp(age / tr.durationTicks, 0.0F, 1.0F);
            renderMoveTrail(poseStack, vc, glowPass, level, camPos, tr, progress, partialTick, localPlayerId, firstPerson);
        }

        for (TargetSlashCut cut : FLURRY_CUTS) {
            float age = nowF - cut.startTickF;
            if (age < 0.0F) continue;
            renderTargetSlashCut(poseStack, vc, glowPass, camPos, cut, age / cut.durationTicks);
        }
    }

    private static void renderMoveTrail(PoseStack poseStack, VertexConsumer vc, boolean glowPass,
                                        ClientLevel level, Vec3 camPos, MoveTrail tr, float progress,
                                        float partialTick, int localPlayerId, boolean firstPerson) {
        double wx = tr.anchorX, wy = tr.anchorY, wz = tr.anchorZ;
        Entity ent = level.getEntity(tr.attackerId);
        if (ent != null && ent.isAlive()) {
            Vec3 ep = ent.getPosition(partialTick);
            wx = ep.x;
            wy = ep.y + ent.getBbHeight() * 0.54;
            wz = ep.z;
        }

        boolean localFp = firstPerson && tr.attackerId == localPlayerId;
        float knifeRatio = Mth.clamp(WeaponsConfig.get().knifeRenderScale / 0.92F, 0.65F, 1.55F);
        float scale = (1.0F + tr.powerTier * 0.05F) * knifeRatio * (localFp ? 0.78F : 1.00F);

        poseStack.pushPose();
        poseStack.translate(wx - camPos.x, wy - camPos.y, wz - camPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-tr.yawDeg));
        if (localFp) {
            poseStack.translate(0.0, -0.16, 0.52);
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(tr.pitchDeg * 0.42F, -24.0F, 24.0F)));
        } else {
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(tr.pitchDeg * 0.20F, -14.0F, 14.0F)));
        }
        poseStack.scale(scale, scale, scale);

        float globalFade = progress < 0.10F
                ? (progress / 0.10F)
                : (1.0F - Mth.clamp((progress - 0.50F) / 0.50F, 0.0F, 1.0F));
        globalFade = globalFade * globalFade * (3.0F - 2.0F * globalFade);

        if (globalFade > 0.01F) {
            for (RibbonStrip strip : tr.strips) {
                drawCalligraphicStrip(poseStack.last(), vc, glowPass, strip, progress, globalFade);
            }
        }
        poseStack.popPose();
    }

    private static void renderTargetSlashCut(PoseStack poseStack, VertexConsumer vc, boolean glowPass,
                                             Vec3 camPos, TargetSlashCut cut, float progress) {
        float expand = DualBladeAnimState.easeOutExpo(Mth.clamp(progress / 0.26F, 0.0F, 1.0F));
        float fade = progress < 0.12F
                ? (progress / 0.12F)
                : (1.0F - Mth.clamp((progress - 0.34F) / 0.66F, 0.0F, 1.0F));
        if (fade <= 0.01F) return;

        float len = cut.halfLength * (0.35F + 0.65F * expand);
        float w = cut.halfWidth * (1.05F - progress * 0.55F);
        RibbonPalette pal = cut.palette;

        int aTail = Mth.clamp(Math.round(fade * 195.0F), 0, 255);
        int aMid = Mth.clamp(Math.round(fade * 248.0F), 0, 255);
        int aCore = Mth.clamp(Math.round(fade * 255.0F), 0, 255);

        poseStack.pushPose();
        poseStack.translate(cut.cx - camPos.x, cut.cy - camPos.y, cut.cz - camPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-cut.yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(cut.pitchDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(cut.rollDeg));

        PoseStack.Pose pose = poseStack.last();
        if (!glowPass) {
            emitQuad(vc, pose,
                    -len, 0.0F, 0.0F, 0.02F, 0.50F, pal.tailR, pal.tailG, pal.tailB, aTail,
                    0.0F, -w,   0.0F, 0.50F, 0.08F, pal.tailR, pal.tailG, pal.tailB, aTail,
                    0.0F,  w,   0.0F, 0.50F, 0.92F, pal.midR,  pal.midG,  pal.midB,  aMid,
                    -len, 0.0F, 0.0F, 0.02F, 0.50F, pal.midR,  pal.midG,  pal.midB,  aMid);
            emitQuad(vc, pose,
                    0.0F, -w,   0.0F, 0.50F, 0.08F, pal.tailR, pal.tailG, pal.tailB, aTail,
                     len, 0.0F, 0.0F, 0.98F, 0.50F, pal.tailR, pal.tailG, pal.tailB, aTail,
                     len, 0.0F, 0.0F, 0.98F, 0.50F, pal.midR,  pal.midG,  pal.midB,  aMid,
                    0.0F,  w,   0.0F, 0.50F, 0.92F, pal.midR,  pal.midG,  pal.midB,  aMid);
        } else {
            float midW = w * 0.50F;
            emitQuad(vc, pose,
                    -len, 0.0F,  0.01F, 0.02F, 0.92F, pal.coreR, pal.coreG, pal.coreB, aCore,
                    0.0F, -midW, 0.01F, 0.50F, 0.80F, pal.midR,  pal.midG,  pal.midB,  aMid,
                     len, 0.0F,  0.01F, 0.98F, 0.92F, pal.coreR, pal.coreG, pal.coreB, aCore,
                    0.0F,  midW, 0.01F, 0.50F, 0.98F, pal.coreR, pal.coreG, pal.coreB, aCore);
        }
        poseStack.popPose();
    }

    private static void drawCalligraphicStrip(PoseStack.Pose pose, VertexConsumer vc, boolean glowPass,
                                              RibbonStrip strip, float progress, float globalFade) {
        float localP = Mth.clamp((progress - strip.startDelayFrac) / Math.max(0.15F, 1.0F - strip.startDelayFrac), 0.0F, 1.0F);
        float headFrac = DualBladeAnimState.easeOutExpo(Mth.clamp(localP / strip.sweepSpeedFrac, 0.0F, 1.0F));
        float tailFrac = Mth.clamp((localP - 0.36F) / 0.64F, 0.0F, 0.92F);
        if (headFrac <= tailFrac + 0.03F) return;

        int iStart = Mth.clamp((int) Math.floor(tailFrac * (strip.count - 1)), 0, strip.count - 2);
        int iEnd = Mth.clamp((int) Math.ceil(headFrac * (strip.count - 1)), iStart + 1, strip.count - 1);
        int span = Math.max(1, iEnd - iStart);
        RibbonPalette pal = strip.palette;

        for (int i = iStart; i < iEnd; i++) {
            float u0 = (i - iStart) / (float) span;
            float u1 = (i + 1 - iStart) / (float) span;

            float taper0 = (float) Math.pow(Math.max(0.0F, Mth.sin(u0 * Mth.PI)), 0.62);
            float taper1 = (float) Math.pow(Math.max(0.0F, Mth.sin(u1 * Mth.PI)), 0.62);

            float bx0 = Mth.lerp(1.0F - taper0, strip.bx[i], strip.tx[i]);
            float by0 = Mth.lerp(1.0F - taper0, strip.by[i], strip.ty[i]);
            float bz0 = Mth.lerp(1.0F - taper0, strip.bz[i], strip.tz[i]);
            float tx0 = strip.tx[i], ty0 = strip.ty[i], tz0 = strip.tz[i];

            float bx1 = Mth.lerp(1.0F - taper1, strip.bx[i + 1], strip.tx[i + 1]);
            float by1 = Mth.lerp(1.0F - taper1, strip.by[i + 1], strip.ty[i + 1]);
            float bz1 = Mth.lerp(1.0F - taper1, strip.bz[i + 1], strip.tz[i + 1]);
            float tx1 = strip.tx[i + 1], ty1 = strip.ty[i + 1], tz1 = strip.tz[i + 1];

            float f0 = globalFade * (0.38F + 0.62F * taper0);
            float f1 = globalFade * (0.38F + 0.62F * taper1);

            int aMid0 = Mth.clamp(Math.round(f0 * 246.0F), 0, 255);
            int aMid1 = Mth.clamp(Math.round(f1 * 246.0F), 0, 255);
            int aCore0 = Mth.clamp(Math.round(f0 * 255.0F), 0, 255);
            int aCore1 = Mth.clamp(Math.round(f1 * 255.0F), 0, 255);

            if (!glowPass) {
                float mx0 = Mth.lerp(0.54F, bx0, tx0), my0 = Mth.lerp(0.54F, by0, ty0), mz0 = Mth.lerp(0.54F, bz0, tz0);
                float mx1 = Mth.lerp(0.54F, bx1, tx1), my1 = Mth.lerp(0.54F, by1, ty1), mz1 = Mth.lerp(0.54F, bz1, tz1);
                int aTail0 = Mth.clamp(Math.round(f0 * 180.0F), 0, 255);
                int aTail1 = Mth.clamp(Math.round(f1 * 180.0F), 0, 255);

                emitQuad(vc, pose,
                        bx0, by0, bz0, u0, 0.04F, pal.tailR, pal.tailG, pal.tailB, aTail0,
                        bx1, by1, bz1, u1, 0.04F, pal.tailR, pal.tailG, pal.tailB, aTail1,
                        mx1, my1, mz1, u1, 0.56F, pal.midR,  pal.midG,  pal.midB,  aMid1,
                        mx0, my0, mz0, u0, 0.56F, pal.midR,  pal.midG,  pal.midB,  aMid0);

                emitQuad(vc, pose,
                        mx0, my0, mz0, u0, 0.56F, pal.midR,  pal.midG,  pal.midB,  aMid0,
                        mx1, my1, mz1, u1, 0.56F, pal.midR,  pal.midG,  pal.midB,  aMid1,
                        tx1, ty1, tz1, u1, 0.98F, pal.coreR, pal.coreG, pal.coreB, aCore1,
                        tx0, ty0, tz0, u0, 0.98F, pal.coreR, pal.coreG, pal.coreB, aCore0);
            } else {
                float cx0 = Mth.lerp(0.74F, bx0, tx0), cy0 = Mth.lerp(0.74F, by0, ty0), cz0 = Mth.lerp(0.74F, bz0, tz0);
                float cx1 = Mth.lerp(0.74F, bx1, tx1), cy1 = Mth.lerp(0.74F, by1, ty1), cz1 = Mth.lerp(0.74F, bz1, tz1);

                emitQuad(vc, pose,
                        cx0, cy0 + 0.015F, cz0, u0, 0.74F, pal.midR,  pal.midG,  pal.midB,  aMid0,
                        cx1, cy1 + 0.015F, cz1, u1, 0.74F, pal.midR,  pal.midG,  pal.midB,  aMid1,
                        tx1, ty1 + 0.025F, tz1, u1, 0.98F, pal.coreR, pal.coreG, pal.coreB, aCore1,
                        tx0, ty0 + 0.025F, tz0, u0, 0.98F, pal.coreR, pal.coreG, pal.coreB, aCore0);
            }
        }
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

    private static void renderImpactSpark(PoseStack poseStack, VertexConsumer vc, Camera camera, Vec3 camPos,
                                          ImpactSpark sp, float t) {
        float ease = DualBladeAnimState.easeOutCubic(t);
        double px = sp.ox + sp.vx * ease * 3.0;
        double py = sp.oy + sp.vy * ease * 3.0 - 0.16 * t * t;
        double pz = sp.oz + sp.vz * ease * 3.0;
        float s = sp.size * (1.0F - t * 0.60F);
        int a = Mth.clamp(Math.round((1.0F - t) * 250.0F), 0, 255);
        if (s <= 0.005F || a <= 4) return;

        poseStack.pushPose();
        poseStack.translate(px - camPos.x, py - camPos.y, pz - camPos.z);
        poseStack.mulPose(camera.rotation());
        poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F + t * 90.0F));
        emitQuad(vc, poseStack.last(),
                -s, -s, 0.0F, 0.25F, 0.25F, sp.r, sp.g, sp.b, a,
                 s, -s, 0.0F, 0.75F, 0.25F, sp.r, sp.g, sp.b, a,
                 s,  s, 0.0F, 0.75F, 0.75F, sp.r, sp.g, sp.b, a,
                -s,  s, 0.0F, 0.25F, 0.75F, sp.r, sp.g, sp.b, a);
        poseStack.popPose();
    }

    private static float catmullRom(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        return 0.5F * ((2.0F * p1)
                + (-p0 + p2) * t
                + (2.0F * p0 - 5.0F * p1 + 4.0F * p2 - p3) * t2
                + (-p0 + 3.0F * p1 - 3.0F * p2 + p3) * t3);
    }
}

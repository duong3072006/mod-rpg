package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.mythic.HydraBossEntity;
import com.abyssalrpg.network.HydraVfxPayload;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX Anime Sắc Nét + Lửa Chuẩn Vanilla Minecraft cho Boss Spirit Hydra 4 Đầu:
 * - 6 Đòn Đánh Thường: chỉ vệt chém/đâm mảnh màu xanh linh hồn (Soul Cyan) & đường nứt xanh ngọc, 0 khói bụi.
 * - Hiệu ứng Lửa Chuẩn Minecraft (Vanilla Fire Style — ĐÃ XÓA HOÀN TOÀN khối chữ thập vàng cam kéo giãn!):
 *   + Luồng lửa từ miệng 4 đầu (`KIND_FLAME_ROAR_STREAM`): bắn luồng hạt `ParticleTypes.SOUL_FIRE_FLAME` kết hợp `ParticleTypes.FLAME`.
 *   + Vùng lửa mặt đất (`KIND_SOUL_FIRE_PATCH`): render bằng texture lửa gốc của Minecraft
 *     (`minecraft:block/soul_fire_0` & `minecraft:block/fire_0` từ `InventoryMenu.BLOCK_ATLAS`) đúng tỷ lệ **1x1 block** chuẩn pixel!
 * - An toàn tuyệt đối Minecraft 1.21.1 BufferBuilder: mỗi RenderType luôn vẽ trọn gói tuần tự 1 pass!
 */
public final class SpiritHydraVfxRenderer {
    private static final ResourceLocation VANILLA_SOUL_FIRE_SPRITE =
            ResourceLocation.withDefaultNamespace("block/soul_fire_0");
    private static final ResourceLocation VANILLA_FIRE_SPRITE =
            ResourceLocation.withDefaultNamespace("block/fire_0");

    private static final class HydraRenderTypes extends RenderType {
        private static final RenderType MAGIC_OUTER = createEmissive("abyssalrpg_hydra_magic_outer", VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX, 1024, false);
        private static final RenderType MAGIC_INNER = createEmissive("abyssalrpg_hydra_magic_inner", VfxRenderHelper.MAGIC_CIRCLE_INNER_TEX, 1024, false);
        private static final RenderType STRAIGHT_CRACK = createEmissive("abyssalrpg_hydra_crack", CinderDragonVfxRenderer.STRAIGHT_CRACK_TEX, 512, false);
        private static final RenderType SLASH_BODY = createEmissive("abyssalrpg_hydra_slash_body", DualBladeTrailRenderer.SLASH_ARC_TEX, 1536, false);
        private static final RenderType BEAM_BODY = createEmissive("abyssalrpg_hydra_beam_body", VfxRenderHelper.BEAM_TEX, 1536, true);
        // Texture block atlas gốc Minecraft (pixel sắc nét nearest-neighbor, tự animate khung hình chuẩn `soul_fire_0` / `fire_0`!)
        private static final RenderType VANILLA_BLOCK_FIRE = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);

        private static final RenderType SLASH_GLOW = createAdditive("abyssalrpg_hydra_slash_glow", DualBladeTrailRenderer.SLASH_ARC_TEX, 1536, false);
        private static final RenderType BEAM_GLOW = createAdditive("abyssalrpg_hydra_beam_glow", VfxRenderHelper.BEAM_TEX, 1536, true);

        private static RenderType createEmissive(String name, ResourceLocation tex, int buf, boolean blur) {
            return RenderType.create(
                    name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, buf, false, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, blur, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setOverlayState(OVERLAY)
                            .setLightmapState(LIGHTMAP)
                            .createCompositeState(false));
        }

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

        private HydraRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                 boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class FlatMagicCircle {
        final double x, y, z;
        final float startR, endR, yOff;
        final int r, g, b;
        final long startTick;
        final float expandTicks, durationTicks;

        FlatMagicCircle(double x, double y, double z, float startR, float endR, float yOff,
                        int r, int g, int b, long startTick, float expandTicks, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.startR = startR; this.endR = endR; this.yOff = yOff;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.expandTicks = expandTicks; this.durationTicks = durationTicks;
        }
    }

    private static final class VerticalCircle {
        double x, y, z;
        float yawDeg, pitchDeg;
        final float radius;
        final int ringCount;
        final int r, g, b;
        final long startTick;
        final float durationTicks;
        final int trackKey, bossId, headIdx;
        double expireTick;

        VerticalCircle(double x, double y, double z, float yawDeg, float pitchDeg, float radius,
                       int ringCount, int r, int g, int b, long startTick, float durationTicks) {
            this(x, y, z, yawDeg, pitchDeg, radius, ringCount, r, g, b, startTick, durationTicks, -1, -1, -1, startTick + durationTicks);
        }

        VerticalCircle(double x, double y, double z, float yawDeg, float pitchDeg, float radius,
                       int ringCount, int r, int g, int b, long startTick, float durationTicks,
                       int trackKey, int bossId, int headIdx, double expireTick) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.radius = radius;
            this.ringCount = ringCount;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.trackKey = trackKey; this.bossId = bossId; this.headIdx = headIdx;
            this.expireTick = expireTick;
        }

        void refresh(double x, double y, double z, float yawDeg, float pitchDeg, long tick) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg;
            this.expireTick = tick + 7.5;
        }
    }

    private static final class GroundCrack {
        final double x, y, z;
        final float yawDeg, length;
        final long startTick;
        final float durationTicks;

        GroundCrack(double x, double y, double z, float yawDeg, float length, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.length = length;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class SlashArc {
        final double x, y, z;
        final float yawDeg, pitchDeg, rollDeg;
        final float innerR, outerR, startDeg, endDeg, yOff;
        final int br, bg, bb, gr, gg, gb;
        final long startTick;
        final float durationTicks;

        SlashArc(double x, double y, double z, float yawDeg, float pitchDeg, float rollDeg,
                 float innerR, float outerR, float startDeg, float endDeg, float yOff,
                 int br, int bg, int bb, int gr, int gg, int gb, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.innerR = innerR; this.outerR = outerR; this.startDeg = startDeg; this.endDeg = endDeg;
            this.yOff = yOff;
            this.br = br; this.bg = bg; this.bb = bb;
            this.gr = gr; this.gg = gg; this.gb = gb;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    /** Ngọn lửa 1x1 block chuẩn pixel Minecraft (`minecraft:block/soul_fire_0` hoặc `minecraft:block/fire_0`, KHÔNG kéo giãn!). */
    private static final class VanillaBlockFireCell {
        final double x, y, z;
        final BlockPos blockPos;
        final boolean soulFire;
        final long startTick;
        final float durationTicks;
        long lastBlockCheckTick = Long.MIN_VALUE;
        boolean occludedByRealFire;

        VanillaBlockFireCell(double x, double y, double z, boolean soulFire, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.blockPos = BlockPos.containing(x, y, z);
            this.soulFire = soulFire;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    private static final class CrystalSpike3D {
        final double x, y, z;
        final float height, baseRad, tiltX, tiltZ, rotY;
        final long startTick;
        final float durationTicks;

        CrystalSpike3D(double x, double y, double z, float height, float baseRad, float tiltX, float tiltZ, float rotY,
                       long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.height = height; this.baseRad = baseRad;
            this.tiltX = tiltX; this.tiltZ = tiltZ; this.rotY = rotY;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class SoulBeam3D {
        double prevX, prevY, prevZ;
        double x, y, z;
        float prevYawDeg, prevPitchDeg, prevLength;
        float yawDeg, pitchDeg, length;
        final long spawnTick;
        long refreshTick;
        double expireTick;

        SoulBeam3D(double x, double y, double z, float yawDeg, float pitchDeg, float length, long tick) {
            this.prevX = this.x = x; this.prevY = this.y = y; this.prevZ = this.z = z;
            this.prevYawDeg = this.yawDeg = yawDeg;
            this.prevPitchDeg = this.pitchDeg = pitchDeg;
            this.prevLength = this.length = length;
            this.spawnTick = tick;
            this.refreshTick = tick;
            this.expireTick = tick + 6.5;
        }

        void refresh(double x, double y, double z, float yawDeg, float pitchDeg, float length, long tick) {
            this.prevX = this.x; this.prevY = this.y; this.prevZ = this.z;
            this.prevYawDeg = this.yawDeg; this.prevPitchDeg = this.pitchDeg; this.prevLength = this.length;
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.length = length;
            this.refreshTick = tick;
            this.expireTick = tick + 6.5;
        }
    }

    private static final class EnergyLine3D {
        final double sx, sy, sz, dx, dy, dz;
        final float halfWidth;
        final int r, g, b;
        final boolean travelShot;
        final long startTick;
        final float durationTicks;

        EnergyLine3D(double sx, double sy, double sz, double dx, double dy, double dz,
                     float halfWidth, int r, int g, int b, boolean travelShot, long startTick, float durationTicks) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.dx = dx; this.dy = dy; this.dz = dz;
            this.halfWidth = halfWidth;
            this.r = r; this.g = g; this.b = b;
            this.travelShot = travelShot;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class SharpSpark {
        final double ox, oy, oz;
        final float vx, vy, vz, size;
        final int r, g, b;
        final long startTick;
        final float durationTicks;

        SharpSpark(double ox, double oy, double oz, float vx, float vy, float vz, float size,
                   int r, int g, int b, long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.vx = vx; this.vy = vy; this.vz = vz; this.size = size;
            this.r = r; this.g = g; this.b = b;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final double MAX_RENDER_DIST = 128.0;
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    private static final List<FlatMagicCircle> FLAT_CIRCLES = new ArrayList<>();
    private static final List<VerticalCircle> VERT_CIRCLES = new ArrayList<>();
    private static final List<GroundCrack> CRACKS = new ArrayList<>();
    private static final List<SlashArc> SLASHES = new ArrayList<>();
    private static final List<VanillaBlockFireCell> VANILLA_FIRE_CELLS = new ArrayList<>();
    private static final List<CrystalSpike3D> SPIKES = new ArrayList<>();
    private static final List<SoulBeam3D> BEAMS = new ArrayList<>();
    private static final List<EnergyLine3D> LINES = new ArrayList<>();
    private static final List<SharpSpark> SPARKS = new ArrayList<>();

    private SpiritHydraVfxRenderer() {}

    public static void clear() {
        FLAT_CIRCLES.clear();
        VERT_CIRCLES.clear();
        CRACKS.clear();
        SLASHES.clear();
        VANILLA_FIRE_CELLS.clear();
        SPIKES.clear();
        BEAMS.clear();
        LINES.clear();
        SPARKS.clear();
    }

    public static void handlePayload(ClientLevel level, HydraVfxPayload p, long clientTick) {
        float yawDeg = computeYawDeg(p.dirX(), p.dirZ());
        float horiz = (float) Math.hypot(p.dirX(), p.dirZ());
        float pitchDeg = horiz > 1e-4f
                ? (float) (-Mth.atan2(p.dirY(), horiz) * Mth.RAD_TO_DEG)
                : (p.dirY() < 0.0f ? 89.0f : (p.dirY() > 0.0f ? -89.0f : 0.0f));
        float rad = Math.max(1.0f, p.radius());

        switch (p.kind()) {
            // --- III. 6 ĐÒN ĐÁNH THƯỜNG (CHỈ VỆT XANH LINH HỒN MẢNH, 0 KHÓI BỤI!) ---
            case HydraVfxPayload.KIND_BITE_SLASH -> {
                float roll = (p.aux() == 0) ? -28.0f : (p.aux() == 1 ? +28.0f : 0.0f);
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(), yawDeg, 0.0f, roll,
                        rad * 0.42f, rad * 0.96f, -62.0f, +62.0f, 0.0f,
                        56, 232, 248, 200, 255, 255, clientTick, 7.5f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 8, 0.28f, 0.22f, 96, 245, 255, clientTick);
            }
            case HydraVfxPayload.KIND_FANG_WHIP_ARC -> {
                boolean left = p.aux() == 0;
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(), yawDeg, 0.0f, left ? -8.0f : +8.0f,
                        rad * 0.56f, rad * 1.02f, left ? -78.0f : +78.0f, left ? +78.0f : -78.0f, 0.0f,
                        42, 236, 224, 198, 255, 252, clientTick, 8.5f));
            }
            case HydraVfxPayload.KIND_QUAD_SPEAR_THRUST -> {
                LINES.add(new EnergyLine3D(
                        p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ(),
                        0.42f, 64, 246, 255, false, clientTick, 9.0f));
                spawnSparkBurst(p.x() + p.dirX(), p.y() + p.dirY(), p.z() + p.dirZ(),
                        6, 0.30f, 0.24f, 160, 252, 255, clientTick);
            }
            case HydraVfxPayload.KIND_TAIL_SWEEP_ARC -> {
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(), yawDeg, 0.0f, 0.0f,
                        rad * 0.62f, rad * 1.04f, -112.0f, +112.0f, 0.0f,
                        48, 232, 240, 205, 255, 255, clientTick, 9.5f));
            }
            case HydraVfxPayload.KIND_TAIL_SLAM_CRACK -> {
                CRACKS.add(new GroundCrack(p.x(), p.y(), p.z(), yawDeg, rad, clientTick, 30.0f));
                spawnSparkBurst(p.x(), p.y() + 0.5, p.z(), 14, 0.36f, 0.24f, 88, 245, 236, clientTick);
            }
            case HydraVfxPayload.KIND_PINCER_CLAMP -> {
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(), yawDeg, 0.0f, -18.0f,
                        rad * 0.40f, rad * 0.96f, -85.0f, -10.0f, 0.0f,
                        56, 238, 246, 210, 255, 255, clientTick, 8.0f));
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(), yawDeg, 0.0f, +18.0f,
                        rad * 0.40f, rad * 0.96f, +85.0f, +10.0f, 0.0f,
                        56, 238, 246, 210, 255, 255, clientTick, 8.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 14, 0.32f, 0.24f, 180, 252, 255, clientTick);
            }

            // --- IV. 8 KỸ NĂNG ĐẶC BIỆT (VÒNG PHÉP FAIRY TAIL 2D & LỬA CHUẨN MINECRAFT!) ---
            case HydraVfxPayload.KIND_FLAME_ROAR_CIRCLE -> {
                upsertFlameRoarCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad, p.aux(), clientTick);
            }
            case HydraVfxPayload.KIND_FLAME_ROAR_STREAM -> {
                // Luồng lửa chuẩn Minecraft bắn trực tiếp từ tọa độ xương mõm thật của đầu i tới thẳng mục tiêu (kể cả sát chân boss)!
                spawnTrackedFlameBreathStream(level, p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ(), rad, p.aux());
            }
            case HydraVfxPayload.KIND_PRISON_CIRCLE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.8f, rad, 0.032f,
                        72, 228, 255, clientTick, 6.0f, 48.0f));
            }
            case HydraVfxPayload.KIND_PRISON_SPIKE -> {
                float rotY = (p.aux() * 47.0f) % 360.0f;
                SPIKES.add(new CrystalSpike3D(p.x(), p.y(), p.z(), rad, 0.85f,
                        p.dirX() * 14.0f, p.dirZ() * 14.0f, rotY, clientTick, 38.0f));
            }
            case HydraVfxPayload.KIND_METEOR_SKY_CIRCLE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 0.7f, rad, 0.0f,
                        52, 244, 224, clientTick, 5.0f, 34.0f));
            }
            case HydraVfxPayload.KIND_METEOR_STREAK -> {
                // Tia sao băng linh hồn + luồng hạt lửa chuẩn Minecraft dọc đường rơi!
                LINES.add(new EnergyLine3D(
                        p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ(),
                        0.45f, 64, 242, 255, true, clientTick, 8.0f));
                spawnVanillaMeteorTrail(level, p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ());
            }
            case HydraVfxPayload.KIND_SOUL_FIRE_PATCH -> {
                float dur = Math.max(40.0f, p.aux());
                // Cụm lửa chuẩn tỷ lệ 1x1 block pixel Minecraft (`block/soul_fire_0` & `block/fire_0`), KHÔNG kéo giãn!
                spawnVanillaGroundFireCluster(level, p.x(), p.y(), p.z(), rad, clientTick, dur);
            }
            case HydraVfxPayload.KIND_CONVERGENCE_CIRCLE -> {
                upsertConvergenceCircle(p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad, p.aux(), clientTick);
            }
            case HydraVfxPayload.KIND_CONVERGENCE_BEAM -> {
                upsertSoulBeam(level, p.x(), p.y(), p.z(), yawDeg, pitchDeg, rad, p.aux(), clientTick);
            }
            case HydraVfxPayload.KIND_QUAD_SHOCKWAVE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.6f, rad, 0.032f + p.aux() * 0.006f,
                        32, 192, 218, clientTick, 7.0f, 26.0f));
                spawnSparkBurst(p.x(), p.y() + 0.6, p.z(), 12, 0.40f, 0.26f, 82, 236, 245, clientTick);
            }
            case HydraVfxPayload.KIND_SOUL_CHAIN -> {
                double sx = p.x(), sy = p.y(), sz = p.z();
                double dx = p.dirX(), dy = p.dirY(), dz = p.dirZ();
                int bossId = HydraBossEntity.unpackBossIdFromAux(p.aux());
                int headIdx = HydraBossEntity.unpackHeadIndexFromAux(p.aux());
                if (bossId > 0 && headIdx >= 0 && headIdx < HydraBossEntity.HEAD_COUNT) {
                    Entity bossEnt = level.getEntity(bossId);
                    if (bossEnt instanceof HydraBossEntity hydra && hydra.isAlive()) {
                        Vec3 endPt = new Vec3(sx + dx, sy + dy, sz + dz);
                        Vec3 liveMouth = hydra.getHeadWorldPosition(headIdx);
                        sx = liveMouth.x; sy = liveMouth.y; sz = liveMouth.z;
                        dx = endPt.x - sx; dy = endPt.y - sy; dz = endPt.z - sz;
                    }
                }
                LINES.add(new EnergyLine3D(
                        sx, sy, sz, dx, dy, dz,
                        0.45f, 76, 252, 240, false, clientTick, 12.0f));
                spawnSparkBurst(sx + dx, sy + dy, sz + dz,
                        12, 0.30f, 0.22f, 118, 255, 246, clientTick);
            }
            case HydraVfxPayload.KIND_MAELSTROM_SLASH -> {
                float baseYaw = yawDeg + p.aux() * 90.0f;
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(), baseYaw, 0.0f, (p.aux() % 2 == 0) ? 7.0f : -7.0f,
                        rad * 0.48f, rad * 1.02f, -155.0f, +155.0f, (p.aux() - 1.5f) * 0.35f,
                        46, 240, 232, 205, 255, 252, clientTick, 9.5f));
            }
            case HydraVfxPayload.KIND_REGEN_BURN -> {
                // Cổ gục bốc lửa xanh linh hồn chuẩn Vanilla Minecraft!
                RandomSource rng = level.random;
                for (int i = 0; i < 8; i++) {
                    double ox = (rng.nextDouble() - 0.5) * 1.8;
                    double oy = (rng.nextDouble() - 0.3) * 1.4;
                    double oz = (rng.nextDouble() - 0.5) * 1.8;
                    level.addParticle(i % 4 == 0 ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME,
                            p.x() + ox, p.y() + oy, p.z() + oz,
                            (rng.nextDouble() - 0.5) * 0.06, 0.10 + rng.nextDouble() * 0.08, (rng.nextDouble() - 0.5) * 0.06);
                }
            }
            case HydraVfxPayload.KIND_REGEN_CIRCLE -> {
                FLAT_CIRCLES.add(new FlatMagicCircle(p.x(), p.y(), p.z(), 1.2f, rad, 0.0f,
                        64, 248, 236, clientTick, 5.0f, 34.0f));
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0.0f, rad * 0.85f,
                        2, 110, 252, 255, clientTick, 30.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 18, 0.42f, 0.28f, 130, 255, 250, clientTick);
            }

            // --- V. 3 CƠ CHẾ ĐỠ ĐÒN & PHẢN DAME ---
            case HydraVfxPayload.KIND_PHALANX_REFLECT -> {
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0.0f, rad,
                        2, 56, 246, 224, clientTick, 12.0f));
                LINES.add(new EnergyLine3D(
                        p.x(), p.y(), p.z(), p.dirX(), p.dirY(), p.dirZ(),
                        0.48f, 78, 255, 238, true, clientTick, 8.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 14, 0.38f, 0.24f, 120, 255, 245, clientTick);
            }
            case HydraVfxPayload.KIND_FANG_PARRY -> {
                VERT_CIRCLES.add(new VerticalCircle(p.x(), p.y(), p.z(), yawDeg, 0.0f, rad * 0.78f,
                        1, 148, 255, 246, clientTick, 9.0f));
                spawnSparkBurst(p.x(), p.y(), p.z(), 18, 0.42f, 0.26f, 110, 255, 242, clientTick);
                spawnSparkBurst(p.x(), p.y(), p.z(), 10, 0.30f, 0.22f, 255, 255, 255, clientTick);
            }
            case HydraVfxPayload.KIND_TAIL_COUNTER_SLASH -> {
                SLASHES.add(new SlashArc(
                        p.x(), p.y(), p.z(), yawDeg, 0.0f, -12.0f,
                        rad * 0.54f, rad * 1.02f, -105.0f, +105.0f, 0.0f,
                        56, 244, 236, 220, 255, 255, clientTick, 8.5f));
            }
            default -> {}
        }
    }

    /** Tạo mới hoặc cập nhật liên tục vòng phép 2D Fairy Tail trước mõm từng đầu để luôn xoay theo mục tiêu trong lúc phun lửa! */
    private static void upsertFlameRoarCircle(double x, double y, double z, float yawDeg, float pitchDeg,
                                              float radius, int aux, long clientTick) {
        int bossId = HydraBossEntity.unpackBossIdFromAux(aux);
        int headIdx = HydraBossEntity.unpackHeadIndexFromAux(aux);
        for (VerticalCircle c : VERT_CIRCLES) {
            if (c.trackKey == aux && c.trackKey >= 0) {
                c.refresh(x, y, z, yawDeg, pitchDeg, clientTick);
                return;
            }
        }
        VERT_CIRCLES.add(new VerticalCircle(
                x, y, z, yawDeg, pitchDeg, radius,
                1, 48, 242, 224, clientTick, 40.0f,
                aux, bossId, headIdx, clientTick + 7.5));
    }

    /**
     * Bắn luồng lửa chuẩn Vanilla Minecraft (`SOUL_FIRE_FLAME` 75% + `FLAME` 25%) trực tiếp từ tọa độ xương mõm thật của đầu `i`
     * theo vector 3D bám thẳng mục tiêu được phân bổ (không khóa Pitch = 0°, bắn chuẩn cả cự ly sát chân boss!).
     */
    private static void spawnTrackedFlameBreathStream(ClientLevel level, double ox, double oy, double oz,
                                                      float dx, float dy, float dz, float length, int aux) {
        double srcX = ox, srcY = oy, srcZ = oz;
        double dirX = dx, dirY = dy, dirZ = dz;

        int bossId = HydraBossEntity.unpackBossIdFromAux(aux);
        int headIdx = HydraBossEntity.unpackHeadIndexFromAux(aux);
        if (bossId > 0 && headIdx >= 0 && headIdx < HydraBossEntity.HEAD_COUNT) {
            Entity bossEnt = level.getEntity(bossId);
            if (bossEnt instanceof HydraBossEntity hydra && hydra.isAlive()) {
                Vec3 liveMouth = hydra.getHeadWorldPosition(headIdx);
                LivingEntity liveTarget = hydra.getFlameRoarTarget(headIdx);
                if (liveTarget != null && liveTarget.isAlive()) {
                    Vec3 targetCenter = liveTarget.position().add(0.0, Math.max(0.5, liveTarget.getBbHeight() * 0.55), 0.0);
                    Vec3 delta = targetCenter.subtract(liveMouth);
                    if (delta.lengthSqr() > 1e-4) {
                        Vec3 norm = delta.normalize();
                        dirX = norm.x; dirY = norm.y; dirZ = norm.z;
                    }
                }
                double dLen = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
                if (dLen > 1e-4) {
                    srcX = liveMouth.x + (dirX / dLen) * 1.1;
                    srcY = liveMouth.y + (dirY / dLen) * 1.1;
                    srcZ = liveMouth.z + (dirZ / dLen) * 1.1;
                }
            }
        }

        double len = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        if (len < 1e-4) return;
        double ux = dirX / len, uy = dirY / len, uz = dirZ / len;
        RandomSource rng = level.random;
        double maxDist = Math.min(35.0, Math.max(3.0, length));

        // Cắt theo bề mặt địa hình để khi bắn chúi xuống sát chân boss, hạt lửa tóe rực ngay trên mặt cỏ dưới chân người chơi!
        Vec3 start = new Vec3(srcX, srcY, srcZ);
        Vec3 end = start.add(ux * maxDist, uy * maxDist, uz * maxDist);
        HitResult hit = level.clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        Vec3 splashPoint = null;
        if (hit.getType() == HitResult.Type.BLOCK) {
            splashPoint = hit.getLocation();
            maxDist = Math.min(maxDist, start.distanceTo(splashPoint) + 0.35);
        }

        // 1. Luồng hạt lửa phụt vận tốc cao ngay từ cổ họng xuyên qua tâm vòng phép 2D
        for (int i = 0; i < 8; i++) {
            double speed = Math.min(1.45, Math.max(0.45, maxDist * 0.09)) * (0.65 + rng.nextDouble() * 0.65);
            double spread = 0.07 + (i / 8.0) * 0.11;
            double vx = ux * speed + (rng.nextDouble() - 0.5) * spread;
            double vy = uy * speed + (rng.nextDouble() - 0.45) * spread;
            double vz = uz * speed + (rng.nextDouble() - 0.5) * spread;
            var pt = (i % 4 == 0) ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME;
            level.addParticle(pt,
                    srcX + ux * (0.4 + rng.nextDouble() * Math.min(1.8, maxDist * 0.35)),
                    srcY + uy * (0.4 + rng.nextDouble() * Math.min(1.8, maxDist * 0.35)),
                    srcZ + uz * (0.4 + rng.nextDouble() * Math.min(1.8, maxDist * 0.35)),
                    vx, vy, vz);
        }

        // 2. Dải lửa rải dọc thân luồng phun đúng theo độ dài thực tế tới mục tiêu/mặt đất!
        int steps = Math.max(4, Math.min(8, (int) Math.ceil(maxDist * 0.35)));
        for (int s = 1; s <= steps; s++) {
            double frac = s / (double) steps;
            double d = 0.8 + frac * Math.max(0.5, maxDist - 0.8);
            double coneR = 0.28 + frac * 1.15;
            double px = srcX + ux * d + (rng.nextDouble() - 0.5) * coneR;
            double py = srcY + uy * d + (rng.nextDouble() - 0.5) * coneR * 0.7;
            double pz = srcZ + uz * d + (rng.nextDouble() - 0.5) * coneR;
            var pt = (s % 4 == 0) ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME;
            level.addParticle(pt, px, py, pz,
                    ux * 0.22 + (rng.nextDouble() - 0.5) * 0.05,
                    uy * 0.16 + 0.03 + rng.nextDouble() * 0.04,
                    uz * 0.22 + (rng.nextDouble() - 0.5) * 0.05);
        }

        // 3. Tóe lửa chuẩn Minecraft ngay điểm va chạm mặt cỏ (cực rõ khi khạc chúi xuống mục tiêu đứng sát chân!)
        if (splashPoint != null) {
            for (int i = 0; i < 3; i++) {
                var pt = (i % 4 == 0) ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME;
                level.addParticle(pt,
                        splashPoint.x + (rng.nextDouble() - 0.5) * 0.9,
                        splashPoint.y + 0.12,
                        splashPoint.z + (rng.nextDouble() - 0.5) * 0.9,
                        (rng.nextDouble() - 0.5) * 0.16,
                        0.08 + rng.nextDouble() * 0.10,
                        (rng.nextDouble() - 0.5) * 0.16);
            }
        }
    }

    /** Vệt hạt lửa Minecraft cho Mưa Sao Băng Oan Hồn. */
    private static void spawnVanillaMeteorTrail(ClientLevel level, double ox, double oy, double oz,
                                                float dx, float dy, float dz) {
        RandomSource rng = level.random;
        for (int i = 0; i < 8; i++) {
            double frac = i / 8.0;
            var pt = (i % 4 == 0) ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME;
            level.addParticle(pt,
                    ox + dx * frac + (rng.nextDouble() - 0.5) * 0.45,
                    oy + dy * frac + (rng.nextDouble() - 0.5) * 0.45,
                    oz + dz * frac + (rng.nextDouble() - 0.5) * 0.45,
                    dx * 0.015, dy * 0.015 + 0.02, dz * 0.015);
        }
    }

    /** Cụm lửa mặt đất tỷ lệ chuẩn 1x1 block Minecraft (`minecraft:block/soul_fire_0` & `minecraft:block/fire_0`). */
    private static void spawnVanillaGroundFireCluster(ClientLevel level, double cx, double cy, double cz,
                                                      float radius, long clientTick, float durationTicks) {
        RandomSource rng = level.random;
        int count = Math.max(3, Math.min(7, Math.round(radius * 1.3f)));
        for (int i = 0; i < count; i++) {
            if (VANILLA_FIRE_CELLS.size() >= 140) VANILLA_FIRE_CELLS.remove(0);
            double ang = (Mth.TWO_PI * i) / count + rng.nextDouble() * 0.4;
            double r = (i == 0) ? 0.0 : (0.95 + rng.nextDouble() * Math.max(0.7, radius * 0.55));
            int bx = Mth.floor(cx + Math.cos(ang) * r);
            int bz = Mth.floor(cz + Math.sin(ang) * r);
            int by = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
            double fx = bx + 0.5;
            double fz = bz + 0.5;
            boolean soul = (i % 4 != 3); // 75% soul_fire_0, 25% fire_0
            VANILLA_FIRE_CELLS.add(new VanillaBlockFireCell(fx, by, fz, soul, clientTick, durationTicks));
            level.addParticle(soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                    fx, by + 0.35, fz,
                    (rng.nextDouble() - 0.5) * 0.08, 0.10 + rng.nextDouble() * 0.08, (rng.nextDouble() - 0.5) * 0.08);
        }
    }

    /** Vòng phép 3 lớp Hội Tụ Hủy Diệt neo động tại trung điểm cả 4 đầu rồng! */
    private static void upsertConvergenceCircle(double x, double y, double z, float yawDeg, float pitchDeg,
                                                float radius, int aux, long clientTick) {
        int bossId = HydraBossEntity.unpackBossIdFromAux(aux);
        int headIdx = HydraBossEntity.unpackHeadIndexFromAux(aux);
        for (VerticalCircle c : VERT_CIRCLES) {
            if (c.trackKey == aux && c.trackKey >= 0) {
                c.refresh(x, y, z, yawDeg, pitchDeg, clientTick);
                return;
            }
        }
        VERT_CIRCLES.add(new VerticalCircle(
                x, y, z, yawDeg, pitchDeg, radius,
                3, 62, 248, 255, clientTick, 40.0f,
                aux, bossId, headIdx, clientTick + 8.5));
    }

    private static void upsertSoulBeam(ClientLevel level, double x, double y, double z,
                                       float yaw, float pitch, float len, int aux, long tick) {
        double bx = x, by = y, bz = z;
        float bYaw = yaw, bPitch = pitch;
        int bossId = HydraBossEntity.unpackBossIdFromAux(aux);
        if (bossId > 0) {
            Entity ent = level.getEntity(bossId);
            if (ent instanceof HydraBossEntity hydra && hydra.isAlive()) {
                Vec3 liveOrigin = hydra.getFourHeadsConvergencePos();
                bx = liveOrigin.x; by = liveOrigin.y; bz = liveOrigin.z;
                LivingEntity target = hydra.getFlameRoarTarget(0);
                if (target != null && target.isAlive()) {
                    Vec3 tc = target.position().add(0.0, Math.max(0.6, target.getBbHeight() * 0.55), 0.0);
                    Vec3 d = tc.subtract(liveOrigin);
                    if (d.lengthSqr() > 1e-4) {
                        Vec3 n = d.normalize();
                        bYaw = computeYawDeg((float) n.x, (float) n.z);
                        float h = (float) Math.hypot(n.x, n.z);
                        bPitch = h > 1e-4f ? (float) (-Mth.atan2(n.y, h) * Mth.RAD_TO_DEG) : (n.y < 0 ? 89.0f : -89.0f);
                    }
                }
            }
        }
        for (SoulBeam3D b : BEAMS) {
            double dx = b.x - bx, dy = b.y - by, dz = b.z - bz;
            if (dx * dx + dy * dy + dz * dz <= 24.0 * 24.0) {
                b.refresh(bx, by, bz, bYaw, bPitch, len, tick);
                return;
            }
        }
        BEAMS.add(new SoulBeam3D(bx, by, bz, bYaw, bPitch, len, tick));
    }

    private static float computeYawDeg(float dx, float dz) {
        if (dx * dx + dz * dz < 1e-6f) return 0.0f;
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
    }

    private static void spawnSparkBurst(double x, double y, double z, int count, float speed, float size,
                                        int r, int g, int b, long clientTick) {
        if (SPARKS.size() >= 200) return;
        for (int i = 0; i < count; i++) {
            double ang = (Mth.TWO_PI * i) / count;
            double pitch = ((i % 3) - 1) * 0.34;
            SPARKS.add(new SharpSpark(x, y, z,
                    (float) (Math.cos(ang) * speed),
                    (float) (Math.sin(pitch) * speed + 0.07f),
                    (float) (Math.sin(ang) * speed),
                    size, r, g, b, clientTick, 8.0f));
        }
    }

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        if (FLAT_CIRCLES.isEmpty() && VERT_CIRCLES.isEmpty() && CRACKS.isEmpty()
                && SLASHES.isEmpty() && VANILLA_FIRE_CELLS.isEmpty()
                && SPIKES.isEmpty() && BEAMS.isEmpty() && LINES.isEmpty() && SPARKS.isEmpty()) {
            return;
        }
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        if (poseStack == null || consumers == null) return;

        Camera camera = context.camera();
        Vec3 camPos = camera.getPosition();
        Frustum frustum = context.frustum();
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = SmoothAnimMath.exactTime(clientTick, partialTick);

        FLAT_CIRCLES.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        VERT_CIRCLES.removeIf(c -> now >= c.expireTick);
        CRACKS.removeIf(c -> (now - c.startTick) >= c.durationTicks);
        SLASHES.removeIf(s -> (now - s.startTick) >= s.durationTicks);
        VANILLA_FIRE_CELLS.removeIf(fc -> (now - fc.startTick) >= fc.durationTicks);
        SPIKES.removeIf(sp -> (now - sp.startTick) >= sp.durationTicks);
        BEAMS.removeIf(b -> now >= b.expireTick);
        LINES.removeIf(l -> (now - l.startTick) >= l.durationTicks);
        SPARKS.removeIf(sp -> (now - sp.startTick) >= sp.durationTicks);

        // PASS 1: ĐƯỜNG NỨT XANH NGỌC (Thiết Vĩ Giáng Đỉnh)
        if (!CRACKS.isEmpty()) {
            renderCracks(poseStack, consumers.getBuffer(HydraRenderTypes.STRAIGHT_CRACK), camera, camPos, now);
        }

        // PASS 2: LỬA MẶT ĐẤT CHUẨN VANILLA MINECRAFT (`minecraft:block/soul_fire_0` & `fire_0`, đúng tỷ lệ 1x1 block!)
        if (!VANILLA_FIRE_CELLS.isEmpty()) {
            renderVanillaBlockFireCells(poseStack, consumers.getBuffer(HydraRenderTypes.VANILLA_BLOCK_FIRE), camera, camPos, clientTick);
        }

        // PASS 3: VÒNG MA PHÁP TRẬN 2D FAIRY TAIL (Outer trước -> Inner sau, tuyệt đối không lồng 2 getBuffer!)
        if (!FLAT_CIRCLES.isEmpty() || !VERT_CIRCLES.isEmpty()) {
            VertexConsumer outerVc = consumers.getBuffer(HydraRenderTypes.MAGIC_OUTER);
            renderFlatCircles(poseStack, outerVc, camera, camPos, frustum, now, true);
            renderVerticalCircles(poseStack, outerVc, camera, camPos, frustum, partialTick, now, true);

            VertexConsumer innerVc = consumers.getBuffer(HydraRenderTypes.MAGIC_INNER);
            renderFlatCircles(poseStack, innerVc, camera, camPos, frustum, now, false);
            renderVerticalCircles(poseStack, innerVc, camera, camPos, frustum, partialTick, now, false);
        }

        // PASS 4: CỘT GAI PHA LÊ XANH ĐEN 3D, CHÙM TIA HỘI TỤ 40B, XÍCH LINH HỒN & MŨI ĐÂM
        if (!SPIKES.isEmpty() || !BEAMS.isEmpty() || !LINES.isEmpty()) {
            VertexConsumer bodyVc = consumers.getBuffer(HydraRenderTypes.BEAM_BODY);
            renderCrystalSpikes(poseStack, bodyVc, camera, camPos, now, false);
            renderSoulBeams(poseStack, bodyVc, camera, camPos, frustum, now, false);
            renderEnergyLines(poseStack, bodyVc, camera, camPos, now, false);

            VertexConsumer glowVc = consumers.getBuffer(HydraRenderTypes.BEAM_GLOW);
            renderCrystalSpikes(poseStack, glowVc, camera, camPos, now, true);
            renderSoulBeams(poseStack, glowVc, camera, camPos, frustum, now, true);
            renderEnergyLines(poseStack, glowVc, camera, camPos, now, true);
        }

        // PASS 5: VỆT CHÉM MẢNH XANH LINH HỒN (6 ĐÒN ĐÁNH THƯỜNG + LỐC XOÁY MANG GAI) & TIA LỬA
        if (!SLASHES.isEmpty()) {
            VertexConsumer slashBody = consumers.getBuffer(HydraRenderTypes.SLASH_BODY);
            renderSlashes(poseStack, slashBody, camera, camPos, now, false);
        }
        if (!SLASHES.isEmpty() || !SPARKS.isEmpty()) {
            VertexConsumer slashGlow = consumers.getBuffer(HydraRenderTypes.SLASH_GLOW);
            if (!SLASHES.isEmpty()) {
                renderSlashes(poseStack, slashGlow, camera, camPos, now, true);
            }
            if (!SPARKS.isEmpty()) {
                renderSparks(poseStack, slashGlow, camera, camPos, camera.rotation(), now);
            }
        }
    }

    /**
     * Render đúng 100% dáng khối lửa Vanilla Minecraft 1x1 block bằng sprite động từ Block Atlas
     * (`minecraft:block/soul_fire_0` & `minecraft:block/fire_0`), đúng tỷ lệ vuông 1.0 x 1.0 block không kéo giãn UV!
     */
    private static void renderVanillaBlockFireCells(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, long clientTick) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite soulSprite = atlas.apply(VANILLA_SOUL_FIRE_SPRITE);
        TextureAtlasSprite fireSprite = atlas.apply(VANILLA_FIRE_SPRITE);
        if (soulSprite == null || fireSprite == null) return;

        ClientLevel level = Minecraft.getInstance().level;
        for (VanillaBlockFireCell cell : VANILLA_FIRE_CELLS) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, cell.x, cell.y + 0.5, cell.z, 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            if (level != null) {
                if (clientTick - cell.lastBlockCheckTick >= 5L) {
                    cell.lastBlockCheckTick = clientTick;
                    BlockState existing = level.getBlockState(cell.blockPos);
                    cell.occludedByRealFire = existing.is(Blocks.FIRE) || existing.is(Blocks.SOUL_FIRE);
                }
                // Bỏ qua nếu ô đó đã có sẵn block lửa thật (Blocks.FIRE / Blocks.SOUL_FIRE) để tránh chồng mặt z-fighting!
                if (cell.occludedByRealFire) continue;
            }
            TextureAtlasSprite sp = cell.soulFire ? soulSprite : fireSprite;
            float u0 = sp.getU0(), u1 = sp.getU1();
            float v0 = sp.getV0(), v1 = sp.getV1();

            ps.pushPose();
            ps.translate(cell.x - cam.x, cell.y - cam.y, cell.z - cam.z);
            Matrix4f mat = ps.last().pose();

            // Dựng 4 mặt vách nghiêng nhẹ chuẩn block model `fire_floor0` của Minecraft (tỷ lệ 1.0 x 1.0 block!)
            float h = 1.0f;
            float b = 0.5f;   // nửa bề rộng đáy 1.0 block
            float top = 0.34f;// đỉnh nghiêng vào trong đúng như khối lửa Vanilla Minecraft
            // Mặt Bắc
            addFireFace(vc, mat, -b, 0, -b, +b, 0, -b, +b, h, -top, -b, h, -top, u0, v1, u1, v0);
            // Mặt Nam
            addFireFace(vc, mat, +b, 0, +b, -b, 0, +b, -b, h, +top, +b, h, +top, u0, v1, u1, v0);
            // Mặt Tây
            addFireFace(vc, mat, -b, 0, +b, -b, 0, -b, -top, h, -b, -top, h, +b, u0, v1, u1, v0);
            // Mặt Đông
            addFireFace(vc, mat, +b, 0, -b, +b, 0, +b, +top, h, +b, +top, h, -b, u0, v1, u1, v0);
            ps.popPose();
        }
    }

    private static void addFireFace(VertexConsumer vc, Matrix4f mat,
                                    float x0, float y0, float z0, float x1, float y1, float z1,
                                    float x2, float y2, float z2, float x3, float y3, float z3,
                                    float u0, float vBottom, float u1, float vTop) {
        vc.addVertex(mat, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, vBottom).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, vBottom).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u0, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static void renderCracks(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now) {
        for (GroundCrack c : CRACKS) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, c.length * 0.7 + 2.5, MAX_RENDER_DIST)) {
                continue;
            }
            float t = Mth.clamp((float) ((now - c.startTick) / c.durationTicks), 0.0f, 1.0f);
            float fade = SmoothAnimMath.envelope(t, 0.0f, 0.55f);
            if (fade <= 0.01f) continue;

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y + 0.04 - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-c.yawDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();
            float hw = 2.4f;
            float hl = c.length * 0.65f;
            int a = Math.round(235 * fade);
            vc.addVertex(mat, -hw, 0, -hl).setColor(58, 245, 224, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(mat, +hw, 0, -hl).setColor(58, 245, 224, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(mat, +hw, 0, +hl).setColor(160, 255, 248, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(mat, -hw, 0, +hl).setColor(160, 255, 248, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            ps.popPose();
        }
    }

    private static void renderFlatCircles(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, Frustum frustum, double now, boolean outer) {
        for (FlatMagicCircle c : FLAT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float t = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
            float exp = Mth.clamp(age / Math.max(1.0f, c.expandTicks), 0.0f, 1.0f);
            float curR = Mth.lerp(SmoothAnimMath.easeOutCubic(exp), c.startR, c.endR);
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, c.x, c.y + c.yOff, c.z, curR + 1.0, MAX_RENDER_DIST)) {
                continue;
            }
            float fade = SmoothAnimMath.envelope(t, 0.0f, 0.68f);
            if (fade <= 0.01f) continue;

            float rot = outer ? (age * 4.2f) : (-age * 6.0f);
            int r = outer ? c.r : VfxRenderHelper.mixWhite(c.r, 0.34f);
            int g = outer ? c.g : VfxRenderHelper.mixWhite(c.g, 0.34f);
            int b = outer ? c.b : VfxRenderHelper.mixWhite(c.b, 0.34f);
            int a = Math.round(244 * fade);

            ps.pushPose();
            ps.translate(c.x - cam.x, c.y + c.yOff + (outer ? 0.0f : 0.008f) - cam.y, c.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(rot * Mth.DEG_TO_RAD));
            addQuadXZ(vc, ps.last().pose(), curR, r, g, b, a);
            ps.popPose();
        }
    }

    private static void renderVerticalCircles(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, Frustum frustum,
                                              float partialTick, double now, boolean outer) {
        ClientLevel level = Minecraft.getInstance().level;
        for (VerticalCircle c : VERT_CIRCLES) {
            float age = (float) (now - c.startTick);
            float fade;
            if (c.trackKey >= 0) {
                fade = SmoothAnimMath.smoothstep(Mth.clamp((float) ((c.expireTick - now) / 4.5), 0.0f, 1.0f));
            } else {
                float t = Mth.clamp(age / c.durationTicks, 0.0f, 1.0f);
                fade = SmoothAnimMath.envelope(t, 0.0f, 0.68f);
            }
            if (fade <= 0.01f) continue;

            double drawX = c.x, drawY = c.y, drawZ = c.z;
            float drawYaw = c.yawDeg, drawPitch = c.pitchDeg;
            // Nếu là vòng phép 2D của Tứ Long Oan Hồn Hống (headIdx 0..3) hoặc Hội Tụ Hủy Diệt (headIdx 4) -> neo trực tiếp vào đầu rồng & xoay 60FPS!
            if (c.bossId > 0 && level != null) {
                Entity ent = level.getEntity(c.bossId);
                if (ent instanceof HydraBossEntity hydra && hydra.isAlive()) {
                    if (c.headIdx >= 0 && c.headIdx < HydraBossEntity.HEAD_COUNT
                            && hydra.getSkillState() == HydraBossEntity.SkillState.QUAD_SOUL_FLAME_ROAR) {
                        Vec3 mouth = hydra.getHeadWorldPosition(c.headIdx);
                        LivingEntity target = hydra.getFlameRoarTarget(c.headIdx);
                        if (target != null && target.isAlive()) {
                            double tx = SmoothAnimMath.lerp(partialTick, target.xo, target.getX());
                            double ty = SmoothAnimMath.lerp(partialTick, target.yo, target.getY()) + Math.max(0.5, target.getBbHeight() * 0.55);
                            double tz = SmoothAnimMath.lerp(partialTick, target.zo, target.getZ());
                            double dx = tx - mouth.x;
                            double dy = ty - mouth.y;
                            double dz = tz - mouth.z;
                            double lenSq = dx * dx + dy * dy + dz * dz;
                            if (lenSq > 1.0E-4) {
                                double invLen = 1.0 / Math.sqrt(lenSq);
                                double ux = dx * invLen, uy = dy * invLen, uz = dz * invLen;
                                drawX = mouth.x + ux * 1.65;
                                drawY = mouth.y + uy * 1.65;
                                drawZ = mouth.z + uz * 1.65;
                                drawYaw = computeYawDeg((float) ux, (float) uz);
                                float horiz = (float) Math.hypot(ux, uz);
                                drawPitch = horiz > 1e-4f
                                        ? (float) (-Mth.atan2(uy, horiz) * Mth.RAD_TO_DEG)
                                        : (uy < 0.0 ? 89.0f : -89.0f);
                            }
                        }
                    } else if (c.headIdx == 4
                            && hydra.getSkillState() == HydraBossEntity.SkillState.CONVERGENCE_SOUL_BEAM) {
                        Vec3 origin = hydra.getFourHeadsConvergencePos();
                        drawX = origin.x; drawY = origin.y; drawZ = origin.z;
                        LivingEntity target = hydra.getFlameRoarTarget(0);
                        if (target != null && target.isAlive()) {
                            double tx = SmoothAnimMath.lerp(partialTick, target.xo, target.getX());
                            double ty = SmoothAnimMath.lerp(partialTick, target.yo, target.getY()) + Math.max(0.6, target.getBbHeight() * 0.55);
                            double tz = SmoothAnimMath.lerp(partialTick, target.zo, target.getZ());
                            double dx = tx - origin.x;
                            double dy = ty - origin.y;
                            double dz = tz - origin.z;
                            double lenSq = dx * dx + dy * dy + dz * dz;
                            if (lenSq > 1.0E-4) {
                                double invLen = 1.0 / Math.sqrt(lenSq);
                                double ux = dx * invLen, uy = dy * invLen, uz = dz * invLen;
                                drawYaw = computeYawDeg((float) ux, (float) uz);
                                float horiz = (float) Math.hypot(ux, uz);
                                drawPitch = horiz > 1e-4f
                                        ? (float) (-Mth.atan2(uy, horiz) * Mth.RAD_TO_DEG)
                                        : (uy < 0.0 ? 89.0f : -89.0f);
                            }
                        }
                    }
                }
            }

            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, drawX, drawY, drawZ, c.radius + c.ringCount * 1.5 + 1.0, MAX_RENDER_DIST)) {
                continue;
            }

            ps.pushPose();
            ps.translate(drawX - cam.x, drawY - cam.y, drawZ - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-drawYaw * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(drawPitch * Mth.DEG_TO_RAD));

            int rings = Math.max(1, Math.min(3, c.ringCount));
            for (int i = 0; i < rings; i++) {
                float open = Mth.clamp((age - i * 1.5f) / 3.0f, 0.0f, 1.0f);
                if (open <= 0.01f) continue;
                float openEase = SmoothAnimMath.easeOutCubic(open);
                float scale = (i == 0) ? 1.0f : (i == 1 ? 0.72f : 0.48f);
                float r = c.radius * scale * Mth.lerp(openEase, 0.25f, 1.0f);
                float zOff = i * 1.45f + (outer ? 0.0f : 0.02f);
                float dir = ((i & 1) == 0 ? 1.0f : -1.0f) * (outer ? 1.0f : -1.45f);
                int cr = outer ? c.r : VfxRenderHelper.mixWhite(c.r, 0.36f);
                int cg = outer ? c.g : VfxRenderHelper.mixWhite(c.g, 0.36f);
                int cb = outer ? c.b : VfxRenderHelper.mixWhite(c.b, 0.36f);

                ps.pushPose();
                ps.translate(0.0f, 0.0f, zOff);
                ps.mulPose(SCRATCH_Q.rotationZ((age * 11.0f * dir) * Mth.DEG_TO_RAD));
                addQuadXY(vc, ps.last().pose(), r, cr, cg, cb, Math.round(244 * openEase * fade));
                ps.popPose();
            }
            ps.popPose();
        }
    }

    /** Cột gai pha lê xanh đen 3D trồi từ các đỉnh ngôi sao Ma Pháp Trận Băng Ngục. */
    private static void renderCrystalSpikes(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (CrystalSpike3D sp : SPIKES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, sp.x, sp.y + sp.height * 0.5, sp.z,
                    Math.max(sp.height, sp.baseRad) + 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            float age = (float) (now - sp.startTick);
            float t = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
            float rise = Mth.clamp(age / 3.0f, 0.0f, 1.0f);
            float riseEase = SmoothAnimMath.easeOutCubic(rise);
            float fade = SmoothAnimMath.envelope(t, 0.0f, 0.72f);
            if (fade <= 0.01f) continue;

            float h = sp.height * riseEase;
            float rBase = sp.baseRad * (glow ? 0.52f : 1.0f);
            int cr = glow ? 168 : 22;
            int cg = glow ? 252 : 128;
            int cb = glow ? 255 : 168;
            int aBase = Math.round((glow ? 225 : 235) * fade);

            ps.pushPose();
            ps.translate(sp.x - cam.x, sp.y - cam.y, sp.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(sp.rotY * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(sp.tiltX * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(sp.tiltZ * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            int sides = 5;
            for (int i = 0; i < sides; i++) {
                float a0 = (i * Mth.TWO_PI) / sides;
                float a1 = ((i + 1) * Mth.TWO_PI) / sides;
                float x0 = Mth.cos(a0) * rBase, z0 = Mth.sin(a0) * rBase;
                float x1 = Mth.cos(a1) * rBase, z1 = Mth.sin(a1) * rBase;
                addUvQuad(vc, mat,
                        x0, 0.0f, z0, 0.0f, 0.0f,
                        x1, 0.0f, z1, 1.0f, 0.0f,
                        x1 * 0.06f, h, z1 * 0.06f, 1.0f, 1.0f,
                        x0 * 0.06f, h, z0 * 0.06f, 0.0f, 1.0f,
                        cr, cg, cb, aBase, Math.round(aBase * 0.85f));
            }
            ps.popPose();
        }
    }

    /** Chùm tia Hội Tụ Hủy Diệt khổng lồ xuyên 40 blocks! */
    private static void renderSoulBeams(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, Frustum frustum, double now, boolean glow) {
        for (SoulBeam3D b : BEAMS) {
            float fadeOut = SmoothAnimMath.smoothstep(Mth.clamp((float) ((b.expireTick - now) / 4.0), 0.0f, 1.0f));
            if (fadeOut <= 0.01f) continue;

            float interp = SmoothAnimMath.smoothstep(Mth.clamp((float) (now - b.refreshTick), 0.0f, 1.0f));
            double bx = SmoothAnimMath.lerp(interp, b.prevX, b.x);
            double by = SmoothAnimMath.lerp(interp, b.prevY, b.y);
            double bz = SmoothAnimMath.lerp(interp, b.prevZ, b.z);
            float yaw = SmoothAnimMath.rotLerp(interp, b.prevYawDeg, b.yawDeg);
            float pitch = SmoothAnimMath.rotLerp(interp, b.prevPitchDeg, b.pitchDeg);
            float len = SmoothAnimMath.lerp(interp, b.prevLength, b.length);

            float yawRad = -yaw * Mth.DEG_TO_RAD;
            float pitchRad = pitch * Mth.DEG_TO_RAD;
            float cosP = Mth.cos(pitchRad);
            double halfLen = len * 0.5;
            double midX = bx + Mth.sin(yawRad) * cosP * halfLen;
            double midY = by - Mth.sin(pitchRad) * halfLen;
            double midZ = bz + Mth.cos(yawRad) * cosP * halfLen;
            if (!VfxRenderHelper.isSphereVisible(frustum, camera, cam, midX, midY, midZ, halfLen + 3.5, MAX_RENDER_DIST)) {
                continue;
            }

            ps.pushPose();
            ps.translate(bx - cam.x, by - cam.y, bz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(yawRad));
            ps.mulPose(SCRATCH_Q.rotationX(pitchRad));
            Matrix4f mat = ps.last().pose();

            float hw = glow ? 1.45f : 2.65f;
            float vScroll = (float) (now * (glow ? 0.72 : 0.45));
            int cr = glow ? 225 : 44;
            int cg = glow ? 255 : 228;
            int cb = glow ? 255 : 255;
            int a = Math.round((glow ? 250 : 215) * fadeOut);

            for (int p = 0; p < 3; p++) {
                float ang = p * (Mth.PI / 3.0f);
                float ux = Mth.cos(ang) * hw, uy = Mth.sin(ang) * hw;
                addUvQuad(vc, mat,
                        -ux, -uy, 0.0f, 0.0f, -vScroll,
                        +ux, +uy, 0.0f, 1.0f, -vScroll,
                        +ux, +uy, len, 1.0f, len * 0.14f - vScroll,
                        -ux, -uy, len, 0.0f, len * 0.14f - vScroll,
                        cr, cg, cb, a, Math.round(a * 0.45f));
            }
            ps.popPose();
        }
    }

    /** Mũi đâm Tứ Thủ Xuyên Tâm, Xích Linh Hồn, Tia Sao Băng & Gai Phản Dame. */
    private static void renderEnergyLines(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (EnergyLine3D l : LINES) {
            float t = Mth.clamp((float) ((now - l.startTick) / l.durationTicks), 0.0f, 1.0f);
            float fade = SmoothAnimMath.envelope(t, 0.0f, 0.45f);
            if (fade <= 0.01f) continue;

            double fullLen = Math.sqrt(l.dx * l.dx + l.dy * l.dy + l.dz * l.dz);
            if (fullLen < 0.2) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, cam,
                    l.sx + l.dx * 0.5, l.sy + l.dy * 0.5, l.sz + l.dz * 0.5,
                    fullLen * 0.5 + l.halfWidth + 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            float yaw = computeYawDeg((float) l.dx, (float) l.dz);
            double horiz = Math.hypot(l.dx, l.dz);
            float pitch = horiz > 1e-4 ? (float) (-Mth.atan2(l.dy, horiz) * Mth.RAD_TO_DEG) : 0.0f;

            float z0 = l.travelShot ? (float) (Math.max(0.0, t - 0.35) * fullLen) : 0.0f;
            float z1 = l.travelShot ? (float) (Math.min(1.0, t + 0.15) * fullLen) : (float) fullLen;
            if (z1 <= z0 + 0.1f) continue;

            ps.pushPose();
            ps.translate(l.sx - cam.x, l.sy - cam.y, l.sz - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-yaw * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(pitch * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            float hw = l.halfWidth * (glow ? 0.55f : 1.0f);
            int cr = glow ? VfxRenderHelper.mixWhite(l.r, 0.75f) : l.r;
            int cg = glow ? VfxRenderHelper.mixWhite(l.g, 0.75f) : l.g;
            int cb = glow ? VfxRenderHelper.mixWhite(l.b, 0.75f) : l.b;
            int a = Math.round((glow ? 250 : 215) * fade);

            for (int p = 0; p < 2; p++) {
                float ux = p == 0 ? hw : 0.0f;
                float uy = p == 0 ? 0.0f : hw;
                addUvQuad(vc, mat,
                        -ux, -uy, z0, 0.0f, 0.0f,
                        +ux, +uy, z0, 1.0f, 0.0f,
                        +ux, +uy, z1, 1.0f, 1.0f,
                        -ux, -uy, z1, 0.0f, 1.0f,
                        cr, cg, cb, Math.round(a * 0.4f), a);
            }
            ps.popPose();
        }
    }

    private static void renderSlashes(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, double now, boolean glow) {
        for (SlashArc s : SLASHES) {
            if (!VfxRenderHelper.isSphereInRange(camera, cam, s.x, s.y + s.yOff, s.z, s.outerR * 1.1 + 1.5, MAX_RENDER_DIST)) {
                continue;
            }
            float t = Mth.clamp((float) ((now - s.startTick) / s.durationTicks), 0.0f, 1.0f);
            float headP = Mth.clamp(t / 0.35f, 0.0f, 1.0f);
            float sweepHead = SmoothAnimMath.easeOutCubic(headP);
            float sweepTail = Mth.clamp((t - 0.22f) / 0.78f, 0.0f, 0.94f);
            if (sweepHead <= sweepTail + 0.02f) continue;
            float fade = SmoothAnimMath.envelope(t, 0.12f, 0.38f);
            if (fade <= 0.01f) continue;

            ps.pushPose();
            ps.translate(s.x - cam.x, s.y - cam.y, s.z - cam.z);
            ps.mulPose(SCRATCH_Q.rotationY(-s.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(s.pitchDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationZ(s.rollDeg * Mth.DEG_TO_RAD));
            Matrix4f mat = ps.last().pose();

            int r = glow ? s.gr : s.br;
            int g = glow ? s.gg : s.bg;
            int b = glow ? s.gb : s.bb;
            int aMax = Math.round((glow ? 245 : 215) * fade);
            float inR = glow ? Mth.lerp(0.70f, s.innerR, s.outerR) : s.innerR;
            float outR = glow ? s.outerR * 1.02f : s.outerR;

            int segs = 24;
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float u0 = Mth.lerp(f0, sweepTail, sweepHead);
                float u1 = Mth.lerp(f1, sweepTail, sweepHead);
                float a0 = Mth.lerp(u0, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, s.startDeg, s.endDeg) * Mth.DEG_TO_RAD;
                float w0 = (float) Math.pow(Math.max(0.0f, Mth.sin(f0 * Mth.PI)), 0.55);
                float w1 = (float) Math.pow(Math.max(0.0f, Mth.sin(f1 * Mth.PI)), 0.55);
                float ro0 = Mth.lerp(w0, inR, outR);
                float ro1 = Mth.lerp(w1, inR, outR);
                addColorQuad(vc, mat,
                        Mth.sin(a0) * inR, s.yOff, Mth.cos(a0) * inR,
                        Mth.sin(a0) * ro0, s.yOff, Mth.cos(a0) * ro0,
                        Mth.sin(a1) * ro1, s.yOff, Mth.cos(a1) * ro1,
                        Mth.sin(a1) * inR, s.yOff, Mth.cos(a1) * inR,
                        r, g, b, Math.round(aMax * w0), Math.round(aMax * w1));
            }
            ps.popPose();
        }
    }

    private static void renderSparks(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 cam, Quaternionf camRot, double now) {
        for (SharpSpark sp : SPARKS) {
            float age = (float) (now - sp.startTick);
            float t = Mth.clamp(age / sp.durationTicks, 0.0f, 1.0f);
            float fade = 1.0f - t;
            if (fade <= 0.01f) continue;

            double x = sp.ox + sp.vx * age;
            double y = sp.oy + sp.vy * age - 0.016 * age * age;
            double z = sp.oz + sp.vz * age;
            if (!VfxRenderHelper.isSphereInRange(camera, cam, x, y, z, sp.size + 1.0, MAX_RENDER_DIST)) {
                continue;
            }
            float sz = sp.size * (0.4f + 0.6f * fade);

            ps.pushPose();
            ps.translate(x - cam.x, y - cam.y, z - cam.z);
            ps.mulPose(camRot);
            Matrix4f mat = ps.last().pose();
            int a = Math.round(240 * fade);
            vc.addVertex(mat, -sz, -sz, 0).setColor(sp.r, sp.g, sp.b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
            vc.addVertex(mat, +sz, -sz, 0).setColor(sp.r, sp.g, sp.b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
            vc.addVertex(mat, +sz, +sz, 0).setColor(sp.r, sp.g, sp.b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
            vc.addVertex(mat, -sz, +sz, 0).setColor(sp.r, sp.g, sp.b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
            ps.popPose();
        }
    }

    private static void addQuadXZ(VertexConsumer vc, Matrix4f mat, float r, int cr, int cg, int cb, int ca) {
        vc.addVertex(mat, -r, 0, -r).setColor(cr, cg, cb, ca).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, +r, 0, -r).setColor(cr, cg, cb, ca).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, +r, 0, +r).setColor(cr, cg, cb, ca).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, -r, 0, +r).setColor(cr, cg, cb, ca).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static void addQuadXY(VertexConsumer vc, Matrix4f mat, float r, int cr, int cg, int cb, int ca) {
        vc.addVertex(mat, -r, -r, 0).setColor(cr, cg, cb, ca).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +r, -r, 0).setColor(cr, cg, cb, ca).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +r, +r, 0).setColor(cr, cg, cb, ca).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, -r, +r, 0).setColor(cr, cg, cb, ca).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    private static void addColorQuad(VertexConsumer vc, Matrix4f mat,
                                     float x0, float y0, float z0, float x1, float y1, float z1,
                                     float x2, float y2, float z2, float x3, float y3, float z3,
                                     int r, int g, int b, int a0, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a0).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a0).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a1).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a1).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static void addUvQuad(VertexConsumer vc, Matrix4f mat,
                                  float x0, float y0, float z0, float u0, float v0,
                                  float x1, float y1, float z1, float u1, float v1,
                                  float x2, float y2, float z2, float u2, float v2,
                                  float x3, float y3, float z3, float u3, float v3,
                                  int r, int g, int b, int a0, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a0).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a0).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a1).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a1).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}

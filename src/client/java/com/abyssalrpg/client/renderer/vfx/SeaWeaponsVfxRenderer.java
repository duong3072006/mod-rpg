package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.SeaWeaponsSyncPayload;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX tối ưu FPS cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - **Tuyệt đối không dùng particle vanilla.**
 * - **1. Vòng Phép Fairy Tail (`#2CE0FF -> #E8FFFF`):** Hỗ trợ vòng dựng đứng/nghiêng theo hướng bắn,
 *   vòng nằm ngang trên không (Hit 4 *Heaven's Fall Lance*), và vòng lớn sau/trên lưng (*Thập Thương Thần Phạt* `0.4 -> 2.8`),
 *   tan mượt trong `0.35s` (`7 ticks`), tách 2 pass tuần tự an toàn BufferBuilder 1.21.1.
 * - **2. Dải Vệt Bay Mờ Duy Nhất (`PhantomTrail`):** Mỗi bản sao đinh ba chỉ kéo theo **1 dải vệt mờ mỏng**
 *   tông xanh băng – trắng (`alpha 0.48–0.58`), tan mượt trong `3.5 ticks` sau khi chạm đích.
 * - **3. Sóng Thần 3D Khép Kín & Bọt Mượt Chuyển Sắc Alpha (`Closed 3D Volumetric Curling Wave`, `13.0b × 4.6b`, `26 ticks` = `1.3s`):**
 *   - 0% khối hộp bọt (`powder_snow.png`), 0% particle vanilla.
 *   - Mặt cắt dọc khép kín có độ dày thật: lưng dốc cong (`z=+2.4, y=0` -> đỉnh `z=0, y=4.6`) -> mái vòm đầu cuộn dày `~0.9b` tới mũi cuộn (`z=-1.6, y=3.2`) -> mặt lõm trước về chân sóng (`z=-1.0, y=0`) + 2 mặt bịt hông trái/phải.
 *   - 2 lớp thân nước cuộn UV `water_flow.png` (`0.08f` & `0.15f/tick`, `FULL_BRIGHT`): Lõi sâu (`#003B99 -> #0077E6`, `a=0.90`) + Vỏ ngoài xuyên sáng (`#00B4FF -> #7AF2FF`, `a=0.68`).
 *   - Lớp bọt đỉnh cuộn mượt (`Smooth Crest Foam Veil`, offset `+0.05`, UV `0.22f/tick`, alpha `0 -> 0.95 -> 0`) + Dải bọt tung tóe mũi cuộn (`Wispy Lip Spray Ribbon`, alpha `0.80 -> 0`) + Thảm nước liền mạch mặt cỏ (`Y + 0.03`, `13.0b × ±3.2b`, alpha `0.82 -> 0`).
 * - **4. AOE Ring mảnh (Hit 4 / Aerial Rain).**
 */
public final class SeaWeaponsVfxRenderer {
    private static final int RGB_TAIL_R = 24, RGB_TAIL_G = 166, RGB_TAIL_B = 235;
    private static final int RGB_MID_R  = 76, RGB_MID_G  = 232, RGB_MID_B  = 255; // #4CE8FF
    private static final int RGB_EDGE_R = 232, RGB_EDGE_G = 255, RGB_EDGE_B = 255; // #E8FFFF

    // Texture gốc của Minecraft cho Sóng Thần 3D Khép Kín & Bọt Mượt (thuần water_flow.png 32x1024 liền mạch, 0 khối hộp!)
    private static final ResourceLocation WATER_FLOW_TEX =
            ResourceLocation.withDefaultNamespace("textures/block/water_flow.png");

    // Bảng màu chuyển sắc xuyên sáng cho Khối Sóng Thần 3D & Vòng Phép Fairy Tail
    private static final int PORTAL_OUTER_R = 44,  PORTAL_OUTER_G = 224, PORTAL_OUTER_B = 255; // #2CE0FF
    private static final int PORTAL_INNER_R = 166, PORTAL_INNER_G = 248, PORTAL_INNER_B = 255; // #A6F8FF

    // Lớp Lõi Sâu (Inner Core): xanh đại dương đậm #003B99 -> xanh biển tươi #0077E6 (alpha 0.90)
    private static final int CORE_LO_R = 0,   CORE_LO_G = 59,  CORE_LO_B = 153; // #003B99
    private static final int CORE_HI_R = 0,   CORE_HI_G = 119, CORE_HI_B = 230; // #0077E6

    // Lớp Ngoài Xuyên Sáng (Outer Flow): xanh ngọc #00B4FF -> #3CD4FF -> xanh băng sáng #7AF2FF (alpha 0.68)
    private static final int OUTER_LO_R  = 0,   OUTER_LO_G  = 180, OUTER_LO_B  = 255; // #00B4FF
    private static final int OUTER_MID_R = 60,  OUTER_MID_G = 212, OUTER_MID_B = 255; // #3CD4FF
    private static final int OUTER_HI_R  = 122, OUTER_HI_G  = 242, OUTER_HI_B  = 255; // #7AF2FF

    // Lớp Màn Bọt Mượt & Dải Bọt Tung Tóe: trắng tinh #FFFFFF -> xanh băng #A8F8FF
    private static final int FOAM_ICE_R = 168, FOAM_ICE_G = 248, FOAM_ICE_B = 255; // #A8F8FF

    private static final class SeaRenderTypes extends RenderType {
        private static final RenderType SLASH_RIBBON = RenderType.create(
                "abyssalrpg_sea_slash_ribbon",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                2048,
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

        /** Lớp lõi sâu Sóng Thần: `water_flow.png` lọc bilinear mượt, UV liền mạch không đường kẻ lưới + COLOR_DEPTH_WRITE. */
        private static final RenderType TSUNAMI_WATER_CORE = RenderType.create(
                "abyssalrpg_sea_tsunami_water_core",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(WATER_FLOW_TEX, true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        /** Lớp nước xuyên sáng bề mặt & thảm nước tràn: `water_flow.png` lọc bilinear mượt, cuộn nhanh hơn & lệch ngang nhẹ. */
        private static final RenderType TSUNAMI_WATER_OUTER = RenderType.create(
                "abyssalrpg_sea_tsunami_water_outer",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(WATER_FLOW_TEX, true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        /** Lớp bọt đỉnh cuộn mượt, dải bọt tung tóe & vệt bọt mặt cỏ: thuần `water_flow.png` lọc bilinear mượt, NO_CULL, tắt depth-write. */
        private static final RenderType TSUNAMI_FOAM_VEIL = RenderType.create(
                "abyssalrpg_sea_tsunami_foam_veil",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(WATER_FLOW_TEX, true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType MAGIC_OUTER = RenderType.create(
                "abyssalrpg_sea_magic_outer",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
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

        private static final RenderType MAGIC_INNER = RenderType.create(
                "abyssalrpg_sea_magic_inner",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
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

        /** Sóng xung kích nhỏ khi đinh ba đánh thường va chạm mặt đất / tường: zero vanilla particles. */
        private static final RenderType GROUND_SHOCKWAVE = RenderType.create(
                "abyssalrpg_sea_ground_shockwave",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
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

        private SeaRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                               boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private record Knot(float x, float y, float z, float halfWidth) {}

    private static final class SimpleRibbon {
        final Vec3 anchor;
        final List<Knot> knots;
        final long startTick;
        final float durationTicks;
        final float peakAlpha;
        final Vec3 upHint;

        SimpleRibbon(Vec3 anchor, List<Knot> knots, long startTick, float durationTicks, float peakAlpha, Vec3 upHint) {
            this.anchor = anchor;
            this.knots = knots;
            this.startTick = startTick;
            this.durationTicks = Mth.clamp(durationTicks, 3.5F, 6.0F);
            this.peakAlpha = Mth.clamp(peakAlpha, 0.45F, 0.62F);
            this.upHint = upHint.lengthSqr() > 1.0E-4 ? upHint.normalize() : new Vec3(0.0, 1.0, 0.0);
        }
    }

    private static final class PhantomTrail {
        final List<Vec3> points = new ArrayList<>(10);
        final float halfWidth;
        long lastUpdateTick;
        Vec3 lastDir = new Vec3(0.0, 0.0, 1.0);

        PhantomTrail(float scale, long tick) {
            this.halfWidth = 0.135F * Mth.clamp(scale, 0.85F, 1.40F);
            this.lastUpdateTick = tick;
        }
    }

    private static final class TidalWaveVfx {
        final double ox, oy, oz;
        final float yawDeg, rangeBlocks, widthBlocks;
        final long startTick;
        final float durationTicks;
        boolean visibleThisFrame;

        TidalWaveVfx(Vec3 origin, float yawDeg, float rangeBlocks, float widthBlocks, long startTick, float durationTicks) {
            this.ox = origin.x; this.oy = origin.y; this.oz = origin.z;
            this.yawDeg = yawDeg; this.rangeBlocks = rangeBlocks; this.widthBlocks = widthBlocks;
            this.startTick = startTick; this.durationTicks = Math.max(8.0F, durationTicks);
        }
    }

    private static final class FairyCircle {
        final int ownerId;
        final byte mode;
        double x, y, z;
        final double followOffX, followOffY, followOffZ;
        final boolean hasFollowOffset;
        float yawDeg;
        float pitchDeg;
        final float startScale;
        final float endScale;
        final long startTick;
        final float activeTicks;
        final float fadeTicks;

        // Per-frame render scratch cached in-place (zero FairyQuad / ArrayList allocs!)
        boolean renderVisible;
        boolean renderHorizontal;
        float renderRadius;
        float renderSpinDeg;
        float renderAlphaFrac;
        int outR, outG, outB;
        int inR, inG, inB;

        FairyCircle(int ownerId, byte mode, Vec3 pos, Vec3 followOffset, boolean hasFollowOffset,
                    float yawDeg, float pitchDeg, float startScale, float endScale,
                    long startTick, float activeTicks, float fadeTicks) {
            this.ownerId = ownerId;
            this.mode = mode;
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.followOffX = followOffset.x;
            this.followOffY = followOffset.y;
            this.followOffZ = followOffset.z;
            this.hasFollowOffset = hasFollowOffset;
            this.yawDeg = yawDeg;
            this.pitchDeg = Mth.clamp(pitchDeg, -75.0F, 75.0F);
            this.startScale = startScale;
            this.endScale = endScale;
            this.startTick = startTick;
            this.activeTicks = Math.max(3.0F, activeTicks);
            this.fadeTicks = Math.max(5.0F, fadeTicks);
        }
    }

    private static final class GroundShockwave {
        final double x, y, z;
        final Direction face;
        final float maxRadius;
        final long startTick;
        final float durationTicks;

        GroundShockwave(Vec3 pos, Direction face, float maxRadius, long startTick, float durationTicks) {
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.face = face;
            this.maxRadius = Mth.clamp(maxRadius, 0.8F, 4.0F);
            this.startTick = startTick;
            this.durationTicks = Mth.clamp(durationTicks, 4.0F, 14.0F);
        }
    }

    private static final List<SimpleRibbon> RIBBONS = new ArrayList<>();
    private static final List<GroundShockwave> SHOCKWAVES = new ArrayList<>();
    private static final Int2ObjectOpenHashMap<PhantomTrail> PHANTOM_TRAILS = new Int2ObjectOpenHashMap<>();
    private static final List<TidalWaveVfx> WAVES = new ArrayList<>();
    private static final List<FairyCircle> CIRCLES = new ArrayList<>();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final float HALF_PI_RAD = 90.0F * Mth.DEG_TO_RAD;
    private static long lastKnownClientTick = 0L;

    private SeaWeaponsVfxRenderer() {}

    public static void clear() {
        RIBBONS.clear();
        SHOCKWAVES.clear();
        PHANTOM_TRAILS.clear();
        WAVES.clear();
        CIRCLES.clear();
    }

    // ==================== SPAWN & TRAIL APIS ====================

    public static void recordPhantomTrailPoint(int entityId, Vec3 pos, Vec3 dir, float scale) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        PhantomTrail tr = PHANTOM_TRAILS.get(entityId);
        if (tr == null) {
            tr = new PhantomTrail(scale, lastKnownClientTick);
            PHANTOM_TRAILS.put(entityId, tr);
        }
        tr.lastUpdateTick = lastKnownClientTick;
        if (dir.lengthSqr() > 1.0E-4) {
            tr.lastDir = dir.normalize();
        }
        if (tr.points.isEmpty() || tr.points.get(tr.points.size() - 1).distanceToSqr(pos) > 0.04) {
            tr.points.add(pos);
            if (tr.points.size() > 8) {
                tr.points.remove(0);
            }
        }
    }

    public static void spawnMagicCircle(int ownerId, byte mode, Vec3 pos, float yawDeg, float pitchDeg,
                                        float startScale, float endScale, float activeTicks, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (CIRCLES.size() >= 40) {
            CIRCLES.remove(0);
        }
        if (mode == SeaWeaponsSyncPayload.CIRCLE_TSUNAMI_PORTAL) {
            // Cổng triệu hồi Sóng Thần Fairy Tail: tồn tại tổng cộng đúng 0.6s = 12 ticks (0..4t mở, 4..6t giữ, 6..12t tan)
            CIRCLES.add(new FairyCircle(ownerId, mode, pos, Vec3.ZERO, false, yawDeg, pitchDeg,
                    startScale, endScale, clientTick, 6.0F, 6.0F));
            return;
        }
        if (mode == SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE) {
            // Vòng phép đánh thường trên đầu & lùi ra sau: bung nhanh trong 2.5t khi đinh ba phóng đi ngay rồi tan mượt 6.0t
            CIRCLES.add(new FairyCircle(ownerId, mode, pos, Vec3.ZERO, false, yawDeg, pitchDeg,
                    startScale, endScale, clientTick, Math.max(4.5F, activeTicks), 6.0F));
            return;
        }
        // Pha tan ấn mượt 8.0 ticks cho các vòng phép còn lại
        CIRCLES.add(new FairyCircle(ownerId, mode, pos, Vec3.ZERO, false, yawDeg, pitchDeg,
                startScale, endScale, clientTick, Math.max(7.0F, activeTicks), 8.0F));
    }

    public static void spawnDecaGrandCircle(int ownerId, Vec3 pos, float yawDeg,
                                            float startScale, float endScale, float activeTicks, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        CIRCLES.removeIf(c -> c.mode == SeaWeaponsSyncPayload.CIRCLE_GRAND_REAR && c.ownerId == ownerId);
        CIRCLES.add(new FairyCircle(ownerId, SeaWeaponsSyncPayload.CIRCLE_GRAND_REAR, pos, Vec3.ZERO, false, yawDeg, 0.0F,
                startScale, endScale, clientTick, activeTicks, 7.0F));
    }

    public static void spawnAoeRing(Vec3 center, float radius, long clientTick) {
        spawnAoeRing(center, radius, 2.0F, 7.0F, clientTick);
    }

    public static void spawnAoeRing(Vec3 center, float radius, float packedFaceDir, float durationTicks, long clientTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        Direction face = Direction.UP;
        if (packedFaceDir >= 1.0F && packedFaceDir <= 6.5F) {
            face = Direction.from3DDataValue(Math.round(packedFaceDir) - 1);
        }
        Vec3 offsetPos = center.add(face.getStepX() * 0.04, face.getStepY() * 0.04, face.getStepZ() * 0.04);
        if (SHOCKWAVES.size() >= 32) {
            SHOCKWAVES.remove(0);
        }
        SHOCKWAVES.add(new GroundShockwave(offsetPos, face, radius, clientTick, durationTicks > 0.5F ? durationTicks : 7.0F));
    }

    public static void spawnTidalWave(Vec3 origin, float yawDeg, float rangeBlocks, float widthBlocks,
                                      long clientTick, float durationTicks) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        if (WAVES.size() >= 8) {
            WAVES.remove(0);
        }
        WAVES.add(new TidalWaveVfx(origin, yawDeg,
                Math.max(8.0F, rangeBlocks), Math.max(4.0F, widthBlocks), clientTick, durationTicks));
    }

    private static float crescentTaper(float t) {
        return (float) Math.pow(Math.max(0.0F, Mth.sin(t * Mth.PI)), 1.15);
    }

    private static float smoothstep(float t) {
        return SmoothAnimMath.smoothstep(t);
    }

    private static float easeOutCubic(float t) {
        return SmoothAnimMath.easeOutCubic(t);
    }

    // ==================== WORLD RENDER ====================

    public static void renderWorld(WorldRenderContext context, long clientTick) {
        lastKnownClientTick = clientTick;
        if (RIBBONS.isEmpty() && SHOCKWAVES.isEmpty() && PHANTOM_TRAILS.isEmpty() && WAVES.isEmpty() && CIRCLES.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(true);
        MultiBufferSource consumers = context.consumers();
        if (consumers == null || mc.level == null) {
            return;
        }
        double now = SmoothAnimMath.exactTime(clientTick, partialTick);
        Camera camera = context.camera();
        Vec3 cam = camera.getPosition();
        Frustum frustum = context.frustum();
        PoseStack poseStack = context.matrixStack();
        poseStack.pushPose();

        // 1. Single thin translucent flight trails + AOE ribbons (camera-relative double subtraction -> 0 jitter, 0 Vec3 allocs!)
        if (!PHANTOM_TRAILS.isEmpty() || !RIBBONS.isEmpty()) {
            VertexConsumer trailVc = consumers.getBuffer(SeaRenderTypes.SLASH_RIBBON);
            Matrix4f mat = poseStack.last().pose();

            ObjectIterator<Int2ObjectMap.Entry<PhantomTrail>> pit = PHANTOM_TRAILS.int2ObjectEntrySet().fastIterator();
            while (pit.hasNext()) {
                PhantomTrail tr = pit.next().getValue();
                float staleAge = (clientTick - tr.lastUpdateTick) + partialTick;
                if (staleAge >= 4.0F) {
                    pit.remove();
                    continue;
                }
                int pts = tr.points.size();
                if (pts >= 2) {
                    Vec3 head = tr.points.get(pts - 1);
                    if (VfxRenderHelper.isSphereInRange(camera, cam, head.x, head.y, head.z, 6.0, 96.0)) {
                        float fade = (staleAge <= 0.5F) ? 1.0F : Mth.clamp(1.0F - (staleAge - 0.5F) / 3.5F, 0.0F, 1.0F);
                        renderPhantomTrail(trailVc, mat, tr, cam, fade * fade);
                    }
                }
            }

            RIBBONS.removeIf(r -> {
                float age = (clientTick - r.startTick) + partialTick;
                if (age < 0.0F) return false;
                if (age >= r.durationTicks) return true;
                if (VfxRenderHelper.isSphereInRange(camera, cam, r.anchor.x, r.anchor.y, r.anchor.z, 5.0, 88.0)) {
                    renderSimpleRibbon(trailVc, mat, r, cam, age / r.durationTicks);
                }
                return false;
            });
        }

        // 1b. Small ground/wall shockwaves on normal phantom trident collision
        if (!SHOCKWAVES.isEmpty()) {
            VertexConsumer shockVc = consumers.getBuffer(SeaRenderTypes.GROUND_SHOCKWAVE);
            SHOCKWAVES.removeIf(sw -> {
                float age = (clientTick - sw.startTick) + partialTick;
                if (age < 0.0F) return false;
                if (age >= sw.durationTicks) return true;
                if (VfxRenderHelper.isSphereInRange(camera, cam, sw.x, sw.y, sw.z, sw.maxRadius + 0.5, 84.0)) {
                    drawGroundShockwave(shockVc, poseStack, cam, sw, age / sw.durationTicks, age);
                }
                return false;
            });
        }

        // 2. Closed 3D Volumetric Curling Tsunami (zero per-frame grid/array allocs + full Frustum culling!)
        WAVES.removeIf(w -> (now - w.startTick) >= w.durationTicks);
        if (!WAVES.isEmpty()) {
            Matrix4f mat = poseStack.last().pose();
            boolean anyVisibleWave = false;
            for (int wi = 0; wi < WAVES.size(); wi++) {
                TidalWaveVfx w = WAVES.get(wi);
                if (now >= w.startTick) {
                    evalWaveFrame(w, now, cam, SCRATCH_WAVE_FRAME);
                    w.visibleThisFrame = SCRATCH_WAVE_FRAME.fade > 0.02F
                            && SCRATCH_WAVE_FRAME.hScale > 0.05F
                            && VfxRenderHelper.isSphereVisible(frustum, camera, cam,
                            SCRATCH_WAVE_FRAME.worldCx, SCRATCH_WAVE_FRAME.worldCy + 2.3, SCRATCH_WAVE_FRAME.worldCz,
                            Math.max(SCRATCH_WAVE_FRAME.halfW, 4.5F) + 3.8F, 112.0);
                    if (w.visibleThisFrame) {
                        anyVisibleWave = true;
                    }
                } else {
                    w.visibleThisFrame = false;
                }
            }

            if (anyVisibleWave) {
                // Pass 2a: Inner Deep Core (#003B99 -> #0077E6, alpha 0.90, water_flow UV 0.08f/tick, COLOR_DEPTH_WRITE)
                VertexConsumer coreVc = consumers.getBuffer(SeaRenderTypes.TSUNAMI_WATER_CORE);
                for (int wi = 0; wi < WAVES.size(); wi++) {
                    TidalWaveVfx w = WAVES.get(wi);
                    if (w.visibleThisFrame) {
                        drawVolumetricTsunamiCore(coreVc, mat, w, now, cam);
                    }
                }

                // Pass 2b: Closed Volumetric Outer Water Shell (#00B4FF -> #7AF2FF, alpha 0.68, UV 0.15f/tick) + Seamless Ground Water Carpet
                VertexConsumer outerVc = consumers.getBuffer(SeaRenderTypes.TSUNAMI_WATER_OUTER);
                for (int wi = 0; wi < WAVES.size(); wi++) {
                    TidalWaveVfx w = WAVES.get(wi);
                    if (w.visibleThisFrame) {
                        drawVolumetricTsunamiOuterAndCarpet(outerVc, mat, w, now, cam);
                    }
                }

                // Pass 2c: Smooth Crest Foam Veil (+0.05 outward, alpha 0 -> 0.95 -> 0, UV 0.22f/tick) + Wispy Lip Spray + Ground Wake Foam
                VertexConsumer foamVc = consumers.getBuffer(SeaRenderTypes.TSUNAMI_FOAM_VEIL);
                for (int wi = 0; wi < WAVES.size(); wi++) {
                    TidalWaveVfx w = WAVES.get(wi);
                    if (w.visibleThisFrame) {
                        drawSmoothCrestFoamVeilAndSpray(foamVc, mat, w, now, cam);
                    }
                }
            }
        }

        // 3. Fairy Tail Magic Circles (2 sequential passes: OUTER then INNER, zero FairyQuad/List allocs, NO_CULL single-sided!)
        if (!CIRCLES.isEmpty()) {
            boolean anyVisibleCircle = false;
            for (int i = CIRCLES.size() - 1; i >= 0; i--) {
                FairyCircle c = CIRCLES.get(i);
                float age = (clientTick - c.startTick) + partialTick;
                float totalLife = c.activeTicks + c.fadeTicks;
                if (age >= totalLife) {
                    CIRCLES.remove(i);
                    continue;
                }

                boolean isGrandRear = (c.mode == SeaWeaponsSyncPayload.CIRCLE_GRAND_REAR);
                boolean isTsunamiPortal = (c.mode == SeaWeaponsSyncPayload.CIRCLE_TSUNAMI_PORTAL);
                boolean isNormalEmerge = (c.mode == SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE);
                float openTicks = isNormalEmerge ? 2.5F : (isTsunamiPortal ? 4.0F : (isGrandRear ? 4.0F : 5.0F));
                float scale;
                float alphaFrac;
                if (age < openTicks) {
                    float u = easeOutCubic(age / openTicks);
                    scale = Mth.lerp(u, c.startScale, c.endScale);
                    alphaFrac = smoothstep(age / openTicks) * (isTsunamiPortal ? 0.90F : 0.86F);
                } else if (age < c.activeTicks) {
                    float fireSpan = Math.max(1.0F, c.activeTicks - openTicks);
                    float flash = Mth.sin(Mth.clamp((age - openTicks) / fireSpan, 0.0F, 1.0F) * Mth.PI);
                    scale = c.endScale * (1.0F + 0.055F * flash);
                    alphaFrac = (isTsunamiPortal ? 0.90F : 0.86F) + 0.12F * flash;
                } else {
                    float f = Mth.clamp((age - c.activeTicks) / c.fadeTicks, 0.0F, 1.0F);
                    scale = c.endScale;
                    alphaFrac = (float) Math.pow(1.0F - f, 1.35) * (isTsunamiPortal ? 0.90F : 0.86F);
                }

                if (isGrandRear && age < c.activeTicks && c.ownerId >= 0) {
                    Entity caster = mc.level.getEntity(c.ownerId);
                    if (caster != null && caster.isAlive()) {
                        float yR = c.yawDeg * Mth.DEG_TO_RAD;
                        double fx = -Mth.sin(yR);
                        double fz = Mth.cos(yR);
                        c.x = SmoothAnimMath.lerp(partialTick, caster.xo, caster.getX()) - fx * 0.95;
                        c.y = SmoothAnimMath.lerp(partialTick, caster.yo, caster.getY()) + 2.20;
                        c.z = SmoothAnimMath.lerp(partialTick, caster.zo, caster.getZ()) - fz * 0.95;
                    }
                } else if (isNormalEmerge && c.hasFollowOffset && age < Math.max(3.5F, c.activeTicks - 1.0F) && c.ownerId >= 0) {
                    Entity caster = mc.level.getEntity(c.ownerId);
                    if (caster != null && caster.isAlive()) {
                        c.x = SmoothAnimMath.lerp(partialTick, caster.xo, caster.getX()) + c.followOffX;
                        c.y = SmoothAnimMath.lerp(partialTick, caster.yo, caster.getY()) + c.followOffY;
                        c.z = SmoothAnimMath.lerp(partialTick, caster.zo, caster.getZ()) + c.followOffZ;
                        c.yawDeg = caster.getViewYRot(partialTick);
                        c.pitchDeg = Mth.clamp(caster.getViewXRot(partialTick), -75.0F, 75.0F);
                    }
                }

                float rad = scale * 0.56F;
                if (alphaFrac <= 0.015F || !VfxRenderHelper.isSphereInRange(camera, cam, c.x, c.y, c.z, rad + 0.5, 96.0)) {
                    c.renderVisible = false;
                    continue;
                }
                c.renderVisible = true;
                c.renderHorizontal = (c.mode == SeaWeaponsSyncPayload.CIRCLE_HORIZONTAL);
                c.renderRadius = rad;
                c.renderSpinDeg = age * (isGrandRear ? 10.0F : (isTsunamiPortal ? 8.0F : (isNormalEmerge ? 7.5F : 6.0F)));
                c.renderAlphaFrac = alphaFrac;
                c.outR = isTsunamiPortal ? PORTAL_OUTER_R : RGB_MID_R;
                c.outG = isTsunamiPortal ? PORTAL_OUTER_G : RGB_MID_G;
                c.outB = isTsunamiPortal ? PORTAL_OUTER_B : RGB_MID_B;
                c.inR  = isTsunamiPortal ? PORTAL_INNER_R : RGB_EDGE_R;
                c.inG  = isTsunamiPortal ? PORTAL_INNER_G : RGB_EDGE_G;
                c.inB  = isTsunamiPortal ? PORTAL_INNER_B : RGB_EDGE_B;
                anyVisibleCircle = true;
            }

            if (anyVisibleCircle) {
                VertexConsumer outerVc = consumers.getBuffer(SeaRenderTypes.MAGIC_OUTER);
                for (int i = 0; i < CIRCLES.size(); i++) {
                    FairyCircle c = CIRCLES.get(i);
                    if (c.renderVisible) {
                        drawFairyQuad(outerVc, poseStack, cam, c, c.renderRadius, c.renderSpinDeg,
                                c.renderAlphaFrac, c.outR, c.outG, c.outB);
                    }
                }
                VertexConsumer innerVc = consumers.getBuffer(SeaRenderTypes.MAGIC_INNER);
                for (int i = 0; i < CIRCLES.size(); i++) {
                    FairyCircle c = CIRCLES.get(i);
                    if (c.renderVisible) {
                        drawFairyQuad(innerVc, poseStack, cam, c, c.renderRadius * 0.72F, -c.renderSpinDeg * 1.25F,
                                c.renderAlphaFrac * 0.94F, c.inR, c.inG, c.inB);
                    }
                }
            }
        }

        poseStack.popPose();
    }

    private static void drawFairyQuad(VertexConsumer vc, PoseStack poseStack, Vec3 cam, FairyCircle c,
                                      float rad, float spinDeg, float alphaFrac, int r, int g, int b) {
        int a = Mth.clamp(Math.round(alphaFrac * 255.0F), 0, 255);
        if (a <= 4) return;
        poseStack.pushPose();
        poseStack.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
        if (c.renderHorizontal) {
            poseStack.mulPose(SCRATCH_Q.rotationX(HALF_PI_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationZ(spinDeg * Mth.DEG_TO_RAD));
        } else {
            poseStack.mulPose(SCRATCH_Q.rotationY(-c.yawDeg * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationX(c.pitchDeg * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationZ(spinDeg * Mth.DEG_TO_RAD));
        }
        // MAGIC_OUTER & MAGIC_INNER both use NO_CULL -> single-sided quad cuts vertex/overdraw load in half!
        VfxRenderHelper.addSingleQuad(vc, poseStack.last(),
                -rad, -rad, 0.0F, 0.0F, 0.0F,
                -rad, +rad, 0.0F, 0.0F, 1.0F,
                +rad, +rad, 0.0F, 1.0F, 1.0F,
                +rad, -rad, 0.0F, 1.0F, 0.0F,
                r, g, b, a);
        poseStack.popPose();
    }

    private static void renderPhantomTrail(VertexConsumer vc, Matrix4f mat, PhantomTrail tr, Vec3 cam, float globalFade) {
        int n = tr.points.size();
        if (n < 2 || globalFade <= 0.02F) return;

        float invSpan = 1.0F / (float) (n - 1);
        float peakAlpha = 0.55F * globalFade; // alpha 0.45..0.60 target
        for (int i = 0; i < n - 1; i++) {
            Vec3 p0 = tr.points.get(i);
            Vec3 p1 = tr.points.get(i + 1);
            double dx = p1.x - p0.x;
            double dy = p1.y - p0.y;
            double dz = p1.z - p0.z;
            double lenSq = dx * dx + dy * dy + dz * dz;
            if (lenSq < 1.0E-5) continue;
            double invLen = 1.0 / Math.sqrt(lenSq);
            double tx = dx * invLen, ty = dy * invLen, tz = dz * invLen;

            double cx = cam.x - p0.x;
            double cy = cam.y - p0.y;
            double cz = cam.z - p0.z;
            // side = tan x toCam
            double sx = ty * cz - tz * cy;
            double sy = tz * cx - tx * cz;
            double sz = tx * cy - ty * cx;
            double sLenSq = sx * sx + sy * sy + sz * sz;
            if (sLenSq < 1.0E-5) {
                // tan x (0, 1, 0) = (-tz, 0, tx)
                sx = -tz; sy = 0.0; sz = tx;
                sLenSq = sx * sx + sz * sz;
                if (sLenSq < 1.0E-5) {
                    sx = 1.0; sy = 0.0; sz = 0.0; sLenSq = 1.0;
                }
            }
            double invSLen = 1.0 / Math.sqrt(sLenSq);
            sx *= invSLen; sy *= invSLen; sz *= invSLen;

            float t0 = i * invSpan;
            float t1 = (i + 1) * invSpan;
            float w0 = tr.halfWidth * (0.15F + 0.85F * t0);
            float w1 = tr.halfWidth * (0.15F + 0.85F * t1);

            int a0 = Mth.clamp(Math.round(peakAlpha * t0 * t0 * 255.0F), 0, 255);
            int a1 = Mth.clamp(Math.round(peakAlpha * t1 * t1 * 255.0F), 0, 255);

            int r0 = Math.round(Mth.lerp(t0, RGB_TAIL_R, RGB_EDGE_R));
            int g0 = Math.round(Mth.lerp(t0, RGB_TAIL_G, RGB_EDGE_G));
            int b0 = Math.round(Mth.lerp(t0, RGB_TAIL_B, RGB_EDGE_B));
            int r1 = Math.round(Mth.lerp(t1, RGB_TAIL_R, RGB_EDGE_R));
            int g1 = Math.round(Mth.lerp(t1, RGB_TAIL_G, RGB_EDGE_G));
            int b1 = Math.round(Mth.lerp(t1, RGB_TAIL_B, RGB_EDGE_B));

            float rx0 = (float) (p0.x - cam.x);
            float ry0 = (float) (p0.y - cam.y);
            float rz0 = (float) (p0.z - cam.z);
            float rx1 = (float) (p1.x - cam.x);
            float ry1 = (float) (p1.y - cam.y);
            float rz1 = (float) (p1.z - cam.z);

            float sw0x = (float) (sx * w0), sw0y = (float) (sy * w0), sw0z = (float) (sz * w0);
            float sw1x = (float) (sx * w1), sw1y = (float) (sy * w1), sw1z = (float) (sz * w1);

            vc.addVertex(mat, rx0 - sw0x, ry0 - sw0y, rz0 - sw0z)
                    .setColor(r0, g0, b0, a0).setUv(t0, 0.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
            vc.addVertex(mat, rx1 - sw1x, ry1 - sw1y, rz1 - sw1z)
                    .setColor(r1, g1, b1, a1).setUv(t1, 0.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
            vc.addVertex(mat, rx1 + sw1x, ry1 + sw1y, rz1 + sw1z)
                    .setColor(r1, g1, b1, a1).setUv(t1, 1.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
            vc.addVertex(mat, rx0 + sw0x, ry0 + sw0y, rz0 + sw0z)
                    .setColor(r0, g0, b0, a0).setUv(t0, 1.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        }
    }

    private static void renderSimpleRibbon(VertexConsumer vc, Matrix4f mat, SimpleRibbon r, Vec3 cam, float u) {
        float fade = (u < 0.14F) ? (u / 0.14F) : (1.0F - (u - 0.14F) / 0.86F);
        fade = Mth.clamp(fade * fade, 0.0F, 1.0F);
        int n = r.knots.size();
        if (fade <= 0.02F || n < 2) return;

        float invSpan = 1.0F / (float) (n - 1);
        float baseX = (float) (r.anchor.x - cam.x);
        float baseY = (float) (r.anchor.y - cam.y);
        float baseZ = (float) (r.anchor.z - cam.z);
        double ux = r.upHint.x, uy = r.upHint.y, uz = r.upHint.z;
        float wScale = 0.85F + 0.15F * fade;
        int aOuter = Mth.clamp(Math.round(r.peakAlpha * fade * 255.0F), 0, 255);
        int aInner = Mth.clamp(Math.round(r.peakAlpha * fade * 145.0F), 0, 255);

        for (int i = 0; i < n - 1; i++) {
            Knot k0 = r.knots.get(i);
            Knot k1 = r.knots.get(i + 1);
            float t0 = i * invSpan;
            float t1 = (i + 1) * invSpan;
            double dx = k1.x - k0.x;
            double dy = k1.y - k0.y;
            double dz = k1.z - k0.z;
            double lenSq = dx * dx + dy * dy + dz * dz;
            if (lenSq < 1.0E-6) continue;
            double invLen = 1.0 / Math.sqrt(lenSq);
            double tx = dx * invLen, ty = dy * invLen, tz = dz * invLen;

            // out0 = tan x upHint
            double ox = ty * uz - tz * uy;
            double oy = tz * ux - tx * uz;
            double oz = tx * uy - ty * ux;
            double oLenSq = ox * ox + oy * oy + oz * oz;
            if (oLenSq < 1.0E-5) {
                // tan x (1, 0, 0) = (0, tz, -ty)
                ox = 0.0; oy = tz; oz = -ty;
                oLenSq = oy * oy + oz * oz;
                if (oLenSq < 1.0E-5) continue;
            }
            double invOLen = 1.0 / Math.sqrt(oLenSq);
            ox *= invOLen; oy *= invOLen; oz *= invOLen;

            float w0 = k0.halfWidth * wScale;
            float w1 = k1.halfWidth * wScale;
            float p0x = baseX + k0.x, p0y = baseY + k0.y, p0z = baseZ + k0.z;
            float p1x = baseX + k1.x, p1y = baseY + k1.y, p1z = baseZ + k1.z;
            float o0x = (float) (ox * w0), o0y = (float) (oy * w0), o0z = (float) (oz * w0);
            float o1x = (float) (ox * w1), o1y = (float) (oy * w1), o1z = (float) (oz * w1);

            vc.addVertex(mat, p0x - o0x, p0y - o0y, p0z - o0z)
                    .setColor(RGB_MID_R, RGB_MID_G, RGB_MID_B, aInner).setUv(t0, 0.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
            vc.addVertex(mat, p1x - o1x, p1y - o1y, p1z - o1z)
                    .setColor(RGB_MID_R, RGB_MID_G, RGB_MID_B, aInner).setUv(t1, 0.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
            vc.addVertex(mat, p1x + o1x, p1y + o1y, p1z + o1z)
                    .setColor(RGB_EDGE_R, RGB_EDGE_G, RGB_EDGE_B, aOuter).setUv(t1, 1.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
            vc.addVertex(mat, p0x + o0x, p0y + o0y, p0z + o0z)
                    .setColor(RGB_EDGE_R, RGB_EDGE_G, RGB_EDGE_B, aOuter).setUv(t0, 1.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        }
    }

    /** Sóng xung kích nhỏ khi bản sao đinh ba đánh thường va chạm mặt đất / tường (0 hạt vanilla). */
    private static void drawGroundShockwave(VertexConsumer vc, PoseStack poseStack, Vec3 cam, GroundShockwave sw,
                                            float progress, float age) {
        float u = Mth.clamp(progress, 0.0F, 1.0F);
        float ease = easeOutCubic(u);
        float fadeOut = (float) Math.pow(1.0F - u, 1.25);
        int outerAlpha = Mth.clamp(Math.round(0.88F * fadeOut * 255.0F), 0, 255);
        int innerAlpha = Mth.clamp(Math.round(0.74F * fadeOut * 255.0F), 0, 255);
        if (outerAlpha <= 3) return;

        float outerRad = Mth.lerp(ease, sw.maxRadius * 0.22F, sw.maxRadius);
        float innerRad = outerRad * 0.66F;

        poseStack.pushPose();
        poseStack.translate(sw.x - cam.x, sw.y - cam.y, sw.z - cam.z);
        switch (sw.face) {
            case UP, DOWN -> poseStack.mulPose(SCRATCH_Q.rotationX(HALF_PI_RAD));
            case SOUTH -> {}
            case NORTH -> poseStack.mulPose(SCRATCH_Q.rotationY(Mth.PI));
            case EAST -> poseStack.mulPose(SCRATCH_Q.rotationY(HALF_PI_RAD));
            case WEST -> poseStack.mulPose(SCRATCH_Q.rotationY(-HALF_PI_RAD));
        }

        // Vòng sóng xung kích chính (#7AF2FF) — GROUND_SHOCKWAVE uses NO_CULL -> single-sided quad!
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationZ(age * (12.0F * Mth.DEG_TO_RAD)));
        VfxRenderHelper.addSingleQuad(vc, poseStack.last(),
                -outerRad, -outerRad, 0.0F, 0.0F, 0.0F,
                -outerRad, +outerRad, 0.0F, 0.0F, 1.0F,
                +outerRad, +outerRad, 0.0F, 1.0F, 1.0F,
                +outerRad, -outerRad, 0.0F, 1.0F, 0.0F,
                OUTER_HI_R, OUTER_HI_G, OUTER_HI_B, outerAlpha);
        poseStack.popPose();

        // Gợn sóng lõi trắng sáng bên trong (#FFFFFF)
        if (innerAlpha > 3) {
            poseStack.pushPose();
            poseStack.mulPose(SCRATCH_Q.rotationZ(-age * (16.0F * Mth.DEG_TO_RAD)));
            VfxRenderHelper.addSingleQuad(vc, poseStack.last(),
                    -innerRad, -innerRad, 0.008F, 0.0F, 0.0F,
                    -innerRad, +innerRad, 0.008F, 0.0F, 1.0F,
                    +innerRad, +innerRad, 0.008F, 1.0F, 1.0F,
                    +innerRad, -innerRad, 0.008F, 1.0F, 0.0F,
                    255, 255, 255, innerAlpha);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    // ==================== CLOSED 3D VOLUMETRIC CURLING TSUNAMI (13.0b × 4.6b, +1.6b CURL, 0 CUBES, ALPHA-FADED SEAFOAM) ====================

    private static final int WAVE_COLS = 44;
    private static final int WAVE_LOOP_SEGS = 28;
    private static final int WAVE_VEIL_SEGS = 14;
    private static final int WAVE_SPRAY_ROWS = 4;
    private static final int SIDE_CAP_SEGS = 12;
    private static final float WAVE_BASE_WIDTH = 13.0F;
    private static final float WAVE_BASE_HALF_W = WAVE_BASE_WIDTH * 0.5F; // 6.50b mỗi bên
    private static final float WAVE_PEAK_HEIGHT = 4.60F;
    // water_flow.png kích thước 32x1024 liền mạch tuyệt đối qua mọi ranh giới frame:
    private static final float WATER_FLOW_V_PER_BLOCK = 1.0F / 48.0F;
    private static final float WAVE_PERIM_ARC_BLOCKS = 12.60F;
    private static final float[] SIDE_CAP_COLS = { 0.045F, 0.955F };

    // Pre-allocated Tsunami render scratch buffers — eliminates ~11,500 heap array allocs (~200 KB) per wave per frame!
    private static final double[][][] SCRATCH_WAVE_GRID = new double[WAVE_COLS + 1][WAVE_LOOP_SEGS + 1][3];
    private static final double[][][] SCRATCH_VEIL_GRID = new double[WAVE_COLS + 1][WAVE_VEIL_SEGS + 1][3];
    private static final double[][][] SCRATCH_SPRAY_GRID = new double[WAVE_COLS + 1][WAVE_SPRAY_ROWS + 1][3];
    private static final float[] SCRATCH_EDGE_ALPHA = new float[WAVE_COLS + 1];
    private static final float[] SCRATCH_AY = new float[2];
    private static final float[] SCRATCH_PM = new float[2];
    private static final float[] SCRATCH_PP = new float[2];
    private static final double[] SCRATCH_P00 = new double[3];
    private static final double[] SCRATCH_P10 = new double[3];
    private static final double[] SCRATCH_P11 = new double[3];
    private static final double[] SCRATCH_P01 = new double[3];
    private static final double[] SCRATCH_NOSE = new double[3];
    private static final int[] SCRATCH_RGB0 = new int[3];
    private static final int[] SCRATCH_RGB1 = new int[3];
    private static final int[] SCRATCH_RGB2 = new int[3];
    private static final int[] SCRATCH_RGB3 = new int[3];
    private static final WaveFrame SCRATCH_WAVE_FRAME = new WaveFrame();

    private static final class WaveFrame {
        double worldCx, worldCy, worldCz;
        double cx, cy, cz; // Camera-relative origin (full float32 precision even far from world spawn!)
        double fx, fz, rx, rz;
        float age, grow, halfW, wScale, hScale, dScale, collapse, fade;
    }

    private static void evalWaveFrame(TidalWaveVfx w, double now, Vec3 cam, WaveFrame out) {
        float age = Math.max(0.0F, (float) (now - w.startTick));
        // Pha 1 (0..4t): trào bùng từ tâm vòng phép Fairy Tail (0.25x -> 1.0x)
        float grow = (age < 4.0F) ? Mth.lerp(easeOutCubic(age / 4.0F), 0.25F, 1.0F) : 1.0F;
        // Pha 3 (20..26t): khối sóng cuộn đổ về trước & tan mờ (alpha -> 0)
        float collapse = (age > 20.0F) ? Mth.clamp((age - 20.0F) / Math.max(1.0F, w.durationTicks - 20.0F), 0.0F, 1.0F) : 0.0F;
        float fade = (age < 1.5F) ? (age / 1.5F) : (1.0F - collapse * collapse);

        float widthRefScale = Math.max(0.5F, w.widthBlocks / WAVE_BASE_WIDTH);
        float wScale = grow * widthRefScale * (1.0F + 0.04F * collapse);
        float halfW = WAVE_BASE_HALF_W * wScale;
        float hScale = grow * Mth.lerp(collapse * collapse, 1.0F, 0.16F);
        float dScale = grow * (1.0F + 0.10F * collapse);

        double dist = SeaWeaponsCombatHandler.computeTidalWaveDistance(age);
        float yawRad = w.yawDeg * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yawRad), fz = Mth.cos(yawRad);
        double rx = -Mth.cos(yawRad), rz = -Mth.sin(yawRad);

        double worldCx = w.ox + fx * dist;
        double worldCy = w.oy;
        double worldCz = w.oz + fz * dist;

        out.worldCx = worldCx;
        out.worldCy = worldCy;
        out.worldCz = worldCz;
        out.cx = worldCx - cam.x;
        out.cy = worldCy - cam.y;
        out.cz = worldCz - cam.z;
        out.fx = fx;
        out.fz = fz;
        out.rx = rx;
        out.rz = rz;
        out.age = age;
        out.grow = grow;
        out.halfW = halfW;
        out.wScale = wScale;
        out.hScale = hScale;
        out.dScale = dScale;
        out.collapse = collapse;
        out.fade = Mth.clamp(fade, 0.0F, 1.0F);
    }

    private static void waveToWorld(WaveFrame f, float lat, float y, float along, double[] out) {
        out[0] = f.cx + f.rx * lat + f.fx * along;
        out[1] = f.cy + y;
        out[2] = f.cz + f.rz * lat + f.fz * along;
    }

    /**
     * Biên dạng rìa ngang (Smooth Wall Edges): 75% vùng trung tâm (`u = 0.125..0.875`) giữ cao tối đa `1.0`,
     * hai rìa trái/phải (`u < 0.125` và `u > 0.875`) vuốt cong mượt bằng `smoothstep` xuống `0.0` chạm mặt đất.
     */
    private static float evalWallEdgeWeight(float u) {
        if (u <= 0.0F || u >= 1.0F) return 0.0F;
        if (u < 0.125F) return smoothstep(u / 0.125F);
        if (u > 0.875F) return smoothstep((1.0F - u) / 0.125F);
        return 1.0F;
    }

    /** Biên dạng đỉnh trải ngang gợn sóng nhẹ dọc 75% vùng trung tâm và vuốt mượt xuống đất ở 2 rìa. */
    private static float evalFlatCrestHeightFactor(float u, float age) {
        float edge = evalWallEdgeWeight(u);
        return edge * (1.0F + 0.055F * Mth.sin(u * 20.0F + age * 0.25F));
    }

    /** Đánh giá đường cong Cubic Bézier 1D. */
    private static float cubicBezier(float t, float p0, float p1, float p2, float p3) {
        float u = 1.0F - t;
        return u * u * u * p0
                + 3.0F * u * u * t * p1
                + 3.0F * u * t * t * p2
                + t * t * t * p3;
    }

    /**
     * Vòng mặt cắt dọc khép kín có độ dày khối nước thật (`v` chạy từ `0.00` đến `1.00`):
     * - Hệ trục cục bộ: `along = +forward` (hướng sóng lao tới = `-z` trong góc nhìn đối diện), `y = +up`.
     * - `v ∈ [0.00, 0.42]`: **Mặt lưng dốc cong** từ chân sau (`along = -2.40, y = 0.03`, tức `z = +2.4, y = 0`) vồng lên đỉnh (`along = 0.00, y = 4.60`).
     * - `v ∈ [0.42, 0.64]`: **Mái vòm đầu sóng dày `~0.9b`** uốn cong gập về trước tới mũi cuộn (`along = +1.60, y = 3.20`, tức `z = -1.6, y = 3.2`).
     * - `v ∈ [0.64, 0.80]`: **Mặt dưới mũi cuộn & vòm ống lõm** uốn ngược vào họng sóng (`along = +0.16, y = 2.40`) giữ độ dày đầu cuộn `~0.9–1.1 block`.
     * - `v ∈ [0.80, 1.00]`: **Mặt lõm phía trước** uốn mượt từ họng sóng xuống chân trước (`along = +1.00, y = 0.03`, tức `z = -1.0, y = 0`).
     */
    private static void sampleClosedWaveLoop(float v, float localPeakH, float dScale, float collapse,
                                             float surfaceRipple, float[] outAlongY) {
        float hRatio = localPeakH / WAVE_PEAK_HEIGHT;
        float vc = Mth.clamp(v, 0.0F, 1.0F);
        float along;
        float y;
        float collapsePushFull = collapse * 0.42F;
        float collapseDropFull = collapse * 0.72F;

        if (vc <= 0.42F) {
            float k = vc / 0.42F;
            along = cubicBezier(k, -2.40F, -1.50F, -0.82F, 0.00F) * dScale;
            y = cubicBezier(k, 0.03F, 0.72F, 4.48F, WAVE_PEAK_HEIGHT) * hRatio;
        } else if (vc <= 0.64F) {
            float k = (vc - 0.42F) / 0.22F;
            along = (cubicBezier(k, 0.00F, +0.85F, +1.64F, +1.60F) + collapsePushFull * k) * dScale;
            y = (cubicBezier(k, WAVE_PEAK_HEIGHT, 4.72F, 4.12F, 3.20F) - collapseDropFull * k * k) * hRatio;
        } else if (vc <= 0.80F) {
            float k = (vc - 0.64F) / 0.16F;
            float inv = 1.0F - k;
            along = (cubicBezier(k, +1.60F, +1.54F, +0.58F, +0.16F) + collapsePushFull * inv) * dScale;
            y = (cubicBezier(k, 3.20F, 2.86F, 3.74F, 2.40F) - collapseDropFull * inv * inv) * hRatio;
        } else {
            float k = (vc - 0.80F) / 0.20F;
            along = cubicBezier(k, +0.16F, -0.02F, +0.26F, +1.00F) * dScale;
            y = cubicBezier(k, 2.40F, 1.56F, 0.48F, 0.03F) * hRatio;
        }

        float crestWeight = Mth.sin(vc * Mth.PI);
        outAlongY[0] = along + surfaceRipple * crestWeight * dScale;
        outAlongY[1] = Math.max(0.03F, y);
    }

    /**
     * Tính tọa độ 3D trên mặt cắt vòng khép kín kèm dịch chuyển chính xác theo pháp tuyến hướng ra ngoài `(-dy, +da)`:
     * - `normalOffset = -0.10F`: Lớp Lõi Sâu lùi vào bên trong khối nước.
     * - `normalOffset =  0.00F`: Vỏ Nước Xuyên Sáng bên ngoài.
     * - `normalOffset = +0.05F`: Màn Bọt Đỉnh Cuộn Mượt ôm sát phía ngoài bề mặt nước.
     */
    private static void evalVolumetricWavePoint(WaveFrame f, float colFrac, float v, float normalOffset, double[] outPos) {
        float baseLat = Mth.lerp(colFrac, -WAVE_BASE_HALF_W, +WAVE_BASE_HALF_W);
        float edge = evalWallEdgeWeight(colFrac);
        float heightFactor = evalFlatCrestHeightFactor(colFrac, f.age);
        float lat = baseLat * f.wScale;
        float localPeakH = Math.max(0.0F, WAVE_PEAK_HEIGHT * heightFactor * f.hScale);
        float ripple = Mth.sin(baseLat * 1.30F + f.age * 0.40F) * 0.07F * edge;

        sampleClosedWaveLoop(v, localPeakH, f.dScale, f.collapse, ripple, SCRATCH_AY);
        float along = SCRATCH_AY[0];
        float y = SCRATCH_AY[1];

        if (Math.abs(normalOffset) > 1.0E-4F && edge > 0.001F) {
            float eps = 0.005F;
            float vM = Math.max(0.0F, v - eps);
            float vP = Math.min(1.0F, v + eps);
            float normPeakH = Math.max(0.35F, localPeakH);
            sampleClosedWaveLoop(vM, normPeakH, f.dScale, f.collapse, ripple, SCRATCH_PM);
            sampleClosedWaveLoop(vP, normPeakH, f.dScale, f.collapse, ripple, SCRATCH_PP);
            float da = SCRATCH_PP[0] - SCRATCH_PM[0];
            float dy = SCRATCH_PP[1] - SCRATCH_PM[1];
            float len = Mth.sqrt(da * da + dy * dy);
            if (len > 1.0E-5F) {
                float nAlong = -dy / len;
                float nY = +da / len;
                // Giảm dần offset sát chân sóng & rìa cánh để tuyệt đối không chọc xuống dưới mặt đất
                float footTaper = smoothstep(Math.min(1.0F, Math.min(v, 1.0F - v) / 0.07F));
                float effOffset = normalOffset * smoothstep(Math.min(1.0F, edge * 1.8F)) * (normalOffset < 0.0F ? footTaper : 1.0F);
                along += nAlong * effOffset;
                y = Math.max(0.03F, y + nY * effOffset);
            }
        }

        waveToWorld(f, lat, y, along, outPos);
    }

    /** Hệ số làm mờ alpha ở chân sóng tiếp giáp mặt đất (`0.0` tại `y = 0.03`, hòa tan mượt vào thảm nước, xóa ngằn ngang). */
    private static float evalGroundContactAlpha(float v) {
        float distFromFoot = Math.min(v, 1.0F - v);
        return smoothstep(Mth.clamp(distFromFoot / 0.075F, 0.0F, 1.0F));
    }

    /** Độ sáng màu theo chiều cao/đỉnh cuộn trên vòng mặt cắt (đạt đỉnh 1.0 tại mái vòm & mũi cuộn `v = 0.42..0.66`). */
    private static float evalCoreHeightShade(float v) {
        if (v <= 0.46F) return Mth.clamp(v / 0.46F, 0.0F, 1.0F);
        if (v <= 0.66F) return 1.0F;
        return Mth.clamp((1.0F - v) / 0.34F, 0.0F, 1.0F);
    }

    /** Vẽ 2 mặt bịt hông trái/phải khép kín (nối đôi mặt cắt trên `0.00 -> 0.64` và mặt cắt dưới `1.00 -> 0.64` hoàn toàn nằm trong lòng chữ C). */
    private static void drawVolumetricSideCaps(VertexConsumer vc, Matrix4f mat, WaveFrame f,
                                               float normalOffset, float vScroll, float uDrift,
                                               boolean isCore) {
        double[] pTop0 = SCRATCH_P00, pTop1 = SCRATCH_P10, pBot1 = SCRATCH_P11, pBot0 = SCRATCH_P01;
        int[] rgbT0 = SCRATCH_RGB0, rgbT1 = SCRATCH_RGB1, rgbB0 = SCRATCH_RGB2, rgbB1 = SCRATCH_RGB3;

        for (float colFrac : SIDE_CAP_COLS) {
            float edge = evalWallEdgeWeight(colFrac);
            float wf = smoothstep(Math.min(1.0F, edge * 2.2F));
            if (wf <= 0.02F) continue;

            for (int is = 0; is < SIDE_CAP_SEGS; is++) {
                float t0 = is / (float) SIDE_CAP_SEGS;
                float t1 = (is + 1) / (float) SIDE_CAP_SEGS;
                float vt0 = Mth.lerp(t0, 0.00F, 0.64F);
                float vt1 = Mth.lerp(t1, 0.00F, 0.64F);
                float vb0 = Mth.lerp(t0, 1.00F, 0.64F);
                float vb1 = Mth.lerp(t1, 1.00F, 0.64F);

                evalVolumetricWavePoint(f, colFrac, vt0, normalOffset, pTop0);
                evalVolumetricWavePoint(f, colFrac, vt1, normalOffset, pTop1);
                evalVolumetricWavePoint(f, colFrac, vb1, normalOffset, pBot1);
                evalVolumetricWavePoint(f, colFrac, vb0, normalOffset, pBot0);

                float u0 = t0 * 1.40F + uDrift;
                float u1 = t1 * 1.40F + uDrift;
                float tv0 = t0 * (4.60F * WATER_FLOW_V_PER_BLOCK) - vScroll;
                float tv1 = t1 * (4.60F * WATER_FLOW_V_PER_BLOCK) - vScroll;

                float aT0, aT1, aB0, aB1;
                if (isCore) {
                    sampleCoreColor(vt0, rgbT0);
                    sampleCoreColor(vt1, rgbT1);
                    sampleCoreColor(vb0, rgbB0);
                    sampleCoreColor(vb1, rgbB1);
                    aT0 = f.fade * 0.90F * evalGroundContactAlpha(vt0) * wf;
                    aT1 = f.fade * 0.90F * evalGroundContactAlpha(vt1) * wf;
                    aB0 = f.fade * 0.90F * evalGroundContactAlpha(vb0) * wf;
                    aB1 = f.fade * 0.90F * evalGroundContactAlpha(vb1) * wf;
                } else {
                    sampleOuterVolumetricColor(vt0, rgbT0);
                    sampleOuterVolumetricColor(vt1, rgbT1);
                    sampleOuterVolumetricColor(vb0, rgbB0);
                    sampleOuterVolumetricColor(vb1, rgbB1);
                    aT0 = f.fade * 0.68F * evalGroundContactAlpha(vt0) * wf;
                    aT1 = f.fade * 0.68F * evalGroundContactAlpha(vt1) * wf;
                    aB0 = f.fade * 0.68F * evalGroundContactAlpha(vb0) * wf;
                    aB1 = f.fade * 0.68F * evalGroundContactAlpha(vb1) * wf;
                }

                emitGradientUvQuad(vc, mat, pTop0, pTop1, pBot1, pBot0, u0, tv0, u1, tv1,
                        rgbT0[0], rgbT0[1], rgbT0[2], Math.round(aT0 * 255.0F),
                        rgbT1[0], rgbT1[1], rgbT1[2], Math.round(aT1 * 255.0F),
                        rgbB1[0], rgbB1[1], rgbB1[2], Math.round(aB1 * 255.0F),
                        rgbB0[0], rgbB0[1], rgbB0[2], Math.round(aB0 * 255.0F));
            }
        }
    }

    private static void sampleCoreColor(float v, int[] outRgb) {
        float h = evalCoreHeightShade(v);
        outRgb[0] = Math.round(Mth.lerp(h, CORE_LO_R, CORE_HI_R));
        outRgb[1] = Math.round(Mth.lerp(h, CORE_LO_G, CORE_HI_G));
        outRgb[2] = Math.round(Mth.lerp(h, CORE_LO_B, CORE_HI_B));
    }

    private static void sampleOuterVolumetricColor(float v, int[] outRgb) {
        // Sáng dần lên xanh băng #7AF2FF ở vùng cổ & mái vòm đầu cuộn mỏng (v = 0.36..0.72) để tạo hiệu ứng xuyên sáng!
        float hoodGlow = smoothstep(Mth.clamp(1.0F - Math.abs(v - 0.54F) / 0.24F, 0.0F, 1.0F));
        float h = Math.max(evalCoreHeightShade(v) * 0.80F, hoodGlow);
        if (h < 0.50F) {
            float k = h / 0.50F;
            outRgb[0] = Math.round(Mth.lerp(k, OUTER_LO_R, OUTER_MID_R));
            outRgb[1] = Math.round(Mth.lerp(k, OUTER_LO_G, OUTER_MID_G));
            outRgb[2] = Math.round(Mth.lerp(k, OUTER_LO_B, OUTER_MID_B));
        } else {
            float k = (h - 0.50F) / 0.50F;
            outRgb[0] = Math.round(Mth.lerp(k, OUTER_MID_R, OUTER_HI_R));
            outRgb[1] = Math.round(Mth.lerp(k, OUTER_MID_G, OUTER_HI_G));
            outRgb[2] = Math.round(Mth.lerp(k, OUTER_MID_B, OUTER_HI_B));
        }
    }

    /**
     * Pass 2a — Lớp Lõi Sâu 3D Khép Kín (`Inner Core`):
     * `#003B99 -> #0077E6`, `alpha = 0.90`, lùi vào trong `-0.10` theo pháp tuyến, cuộn UV `0.08f/tick`, `FULL_BRIGHT`, kèm 2 mặt bịt hông.
     */
    private static void drawVolumetricTsunamiCore(VertexConsumer vc, Matrix4f mat, TidalWaveVfx w, double now, Vec3 cam) {
        WaveFrame f = SCRATCH_WAVE_FRAME;
        evalWaveFrame(w, now, cam, f);
        if (f.fade <= 0.02F || f.hScale <= 0.05F) return;

        float vScroll = f.age * (0.08F * WATER_FLOW_V_PER_BLOCK);
        double[][][] grid = SCRATCH_WAVE_GRID;
        float[] edgeAlpha = SCRATCH_EDGE_ALPHA;

        for (int ix = 0; ix <= WAVE_COLS; ix++) {
            float colFrac = ix / (float) WAVE_COLS;
            float edge = evalWallEdgeWeight(colFrac);
            edgeAlpha[ix] = smoothstep(Math.min(1.0F, edge * 2.4F));
            for (int iy = 0; iy <= WAVE_LOOP_SEGS; iy++) {
                float v = iy / (float) WAVE_LOOP_SEGS;
                evalVolumetricWavePoint(f, colFrac, v, -0.10F, grid[ix][iy]);
            }
        }

        int[] rgb0 = SCRATCH_RGB0;
        int[] rgb1 = SCRATCH_RGB1;
        for (int ix = 0; ix < WAVE_COLS; ix++) {
            float wf0 = edgeAlpha[ix];
            float wf1 = edgeAlpha[ix + 1];
            if (wf0 <= 0.01F && wf1 <= 0.01F) continue;
            float u0 = (ix / (float) WAVE_COLS) * 6.50F;
            float u1 = ((ix + 1) / (float) WAVE_COLS) * 6.50F;

            for (int iy = 0; iy < WAVE_LOOP_SEGS; iy++) {
                float v0 = iy / (float) WAVE_LOOP_SEGS;
                float v1 = (iy + 1) / (float) WAVE_LOOP_SEGS;
                float tv0 = v0 * (WAVE_PERIM_ARC_BLOCKS * WATER_FLOW_V_PER_BLOCK) - vScroll;
                float tv1 = v1 * (WAVE_PERIM_ARC_BLOCKS * WATER_FLOW_V_PER_BLOCK) - vScroll;

                sampleCoreColor(v0, rgb0);
                sampleCoreColor(v1, rgb1);
                float aBase0 = f.fade * 0.90F * evalGroundContactAlpha(v0);
                float aBase1 = f.fade * 0.90F * evalGroundContactAlpha(v1);

                emitGradientUvQuad(vc, mat,
                        grid[ix][iy], grid[ix + 1][iy], grid[ix + 1][iy + 1], grid[ix][iy + 1],
                        u0, tv0, u1, tv1,
                        rgb0[0], rgb0[1], rgb0[2], Math.round(aBase0 * wf0 * 255.0F),
                        rgb0[0], rgb0[1], rgb0[2], Math.round(aBase0 * wf1 * 255.0F),
                        rgb1[0], rgb1[1], rgb1[2], Math.round(aBase1 * wf1 * 255.0F),
                        rgb1[0], rgb1[1], rgb1[2], Math.round(aBase1 * wf0 * 255.0F));
            }
        }

        drawVolumetricSideCaps(vc, mat, f, -0.10F, vScroll, 0.0F, true);
    }

    /**
     * Pass 2b — Vỏ Nước Xuyên Sáng 3D Khép Kín (`#00B4FF -> #7AF2FF`, `alpha = 0.68`, cuộn UV `0.15f/tick` + độ lệch ngang)
     * + 2 Mặt Bịt Hông + Thảm Nước Liền Mạch Mặt Cỏ (`Y + 0.03`, `13.0b` ngang, `+3.2b` trước & `-3.2b` sau, alpha fade `0.82 -> 0.0`).
     */
    private static void drawVolumetricTsunamiOuterAndCarpet(VertexConsumer vc, Matrix4f mat, TidalWaveVfx w, double now, Vec3 cam) {
        WaveFrame f = SCRATCH_WAVE_FRAME;
        evalWaveFrame(w, now, cam, f);
        if (f.fade <= 0.02F || f.hScale <= 0.05F) return;

        float vScroll = f.age * (0.15F * WATER_FLOW_V_PER_BLOCK);
        float uDrift = 0.35F + f.age * 0.020F;
        double[][][] grid = SCRATCH_WAVE_GRID;
        float[] edgeAlpha = SCRATCH_EDGE_ALPHA;

        for (int ix = 0; ix <= WAVE_COLS; ix++) {
            float colFrac = ix / (float) WAVE_COLS;
            float edge = evalWallEdgeWeight(colFrac);
            edgeAlpha[ix] = smoothstep(Math.min(1.0F, edge * 2.5F));
            for (int iy = 0; iy <= WAVE_LOOP_SEGS; iy++) {
                float v = iy / (float) WAVE_LOOP_SEGS;
                evalVolumetricWavePoint(f, colFrac, v, 0.0F, grid[ix][iy]);
            }
        }

        int[] rgb0 = SCRATCH_RGB0;
        int[] rgb1 = SCRATCH_RGB1;
        for (int ix = 0; ix < WAVE_COLS; ix++) {
            float wf0 = edgeAlpha[ix];
            float wf1 = edgeAlpha[ix + 1];
            if (wf0 <= 0.01F && wf1 <= 0.01F) continue;
            float u0 = (ix / (float) WAVE_COLS) * 6.50F + uDrift;
            float u1 = ((ix + 1) / (float) WAVE_COLS) * 6.50F + uDrift;

            for (int iy = 0; iy < WAVE_LOOP_SEGS; iy++) {
                float v0 = iy / (float) WAVE_LOOP_SEGS;
                float v1 = (iy + 1) / (float) WAVE_LOOP_SEGS;
                float tv0 = v0 * (WAVE_PERIM_ARC_BLOCKS * WATER_FLOW_V_PER_BLOCK) - vScroll;
                float tv1 = v1 * (WAVE_PERIM_ARC_BLOCKS * WATER_FLOW_V_PER_BLOCK) - vScroll;

                sampleOuterVolumetricColor(v0, rgb0);
                sampleOuterVolumetricColor(v1, rgb1);
                float aBase0 = f.fade * 0.68F * evalGroundContactAlpha(v0);
                float aBase1 = f.fade * 0.68F * evalGroundContactAlpha(v1);

                emitGradientUvQuad(vc, mat,
                        grid[ix][iy], grid[ix + 1][iy], grid[ix + 1][iy + 1], grid[ix][iy + 1],
                        u0, tv0, u1, tv1,
                        rgb0[0], rgb0[1], rgb0[2], Math.round(aBase0 * wf0 * 255.0F),
                        rgb0[0], rgb0[1], rgb0[2], Math.round(aBase0 * wf1 * 255.0F),
                        rgb1[0], rgb1[1], rgb1[2], Math.round(aBase1 * wf1 * 255.0F),
                        rgb1[0], rgb1[1], rgb1[2], Math.round(aBase1 * wf0 * 255.0F));
            }
        }

        drawVolumetricSideCaps(vc, mat, f, 0.0F, vScroll, uDrift, false);

        // Thảm nước liền mạch dưới chân sóng (Y + 0.03, rộng 13.0b, vươn +3.2b trước & kéo đuôi -3.2b sau, Vertex Alpha Fade 0.82 -> 0.0)
        drawSeamlessGroundWaterCarpet(vc, mat, f, vScroll);
    }

    /** Thảm nước liền mạch dưới chân sóng (`Y + 0.03`, `13.0b` × `[-3.2b, +3.2b]`, Vertex Alpha Fade `0.82 -> 0.0` ở mọi viền). */
    private static void drawSeamlessGroundWaterCarpet(VertexConsumer vc, Matrix4f mat, WaveFrame f, float vScroll) {
        float yGround = 0.03F;
        int rows = 8;
        float carpetVSpan = 6.40F * WATER_FLOW_V_PER_BLOCK;
        double[] p00 = SCRATCH_P00, p10 = SCRATCH_P10, p11 = SCRATCH_P11, p01 = SCRATCH_P01;

        for (int ix = 0; ix < WAVE_COLS; ix++) {
            float c0 = ix / (float) WAVE_COLS;
            float c1 = (ix + 1) / (float) WAVE_COLS;
            float baseL0 = Mth.lerp(c0, -WAVE_BASE_HALF_W, +WAVE_BASE_HALF_W);
            float baseL1 = Mth.lerp(c1, -WAVE_BASE_HALF_W, +WAVE_BASE_HALF_W);
            float e0 = evalWallEdgeWeight(c0);
            float e1 = evalWallEdgeWeight(c1);
            float wf0 = smoothstep(Math.min(1.0F, e0 * 2.2F));
            float wf1 = smoothstep(Math.min(1.0F, e1 * 2.2F));
            if (wf0 <= 0.01F && wf1 <= 0.01F) continue;

            float lat0 = baseL0 * f.wScale;
            float lat1 = baseL1 * f.wScale;
            float rear0 = (-3.20F + 0.25F * (1.0F - e0) - 0.14F * Mth.sin(baseL0 * 1.4F - f.age * 0.35F) * e0) * f.dScale;
            float rear1 = (-3.20F + 0.25F * (1.0F - e1) - 0.14F * Mth.sin(baseL1 * 1.4F - f.age * 0.35F) * e1) * f.dScale;
            float lead0 = (3.20F * (0.48F + 0.52F * e0) + apronWaveFront(baseL0, f.age) * e0) * f.dScale;
            float lead1 = (3.20F * (0.48F + 0.52F * e1) + apronWaveFront(baseL1, f.age) * e1) * f.dScale;

            float u0 = c0 * 6.50F;
            float u1 = c1 * 6.50F;

            for (int iz = 0; iz < rows; iz++) {
                float r0 = iz / (float) rows;
                float r1 = (iz + 1) / (float) rows;
                float al0A = Mth.lerp(r0, rear0, lead0);
                float al1A = Mth.lerp(r0, rear1, lead1);
                float al1B = Mth.lerp(r1, rear1, lead1);
                float al0B = Mth.lerp(r1, rear0, lead0);

                waveToWorld(f, lat0, yGround, al0A, p00);
                waveToWorld(f, lat1, yGround, al1A, p10);
                waveToWorld(f, lat1, yGround, al1B, p11);
                waveToWorld(f, lat0, yGround, al0B, p01);

                float tv0 = r0 * carpetVSpan - vScroll;
                float tv1 = r1 * carpetVSpan - vScroll;

                // Đỉnh alpha 0.82 ngay dưới chân sóng, mượt về 0.0 tại cả rìa sau (-3.2b) & rìa trước (+3.2b)
                float fade0 = 0.82F * evalCarpetLongitudinalFade(r0);
                float fade1 = 0.82F * evalCarpetLongitudinalFade(r1);
                int cr0 = Math.round(Mth.lerp(r0, OUTER_LO_R, OUTER_HI_R));
                int cg0 = Math.round(Mth.lerp(r0, OUTER_LO_G, OUTER_HI_G));
                int cb0 = Math.round(Mth.lerp(r0, OUTER_LO_B, OUTER_HI_B));
                int cr1 = Math.round(Mth.lerp(r1, OUTER_LO_R, OUTER_HI_R));
                int cg1 = Math.round(Mth.lerp(r1, OUTER_LO_G, OUTER_HI_G));
                int cb1 = Math.round(Mth.lerp(r1, OUTER_LO_B, OUTER_HI_B));

                emitGradientUvQuad(vc, mat, p00, p10, p11, p01, u0, tv0, u1, tv1,
                        cr0, cg0, cb0, Math.round(f.fade * fade0 * wf0 * 255.0F),
                        cr0, cg0, cb0, Math.round(f.fade * fade0 * wf1 * 255.0F),
                        cr1, cg1, cb1, Math.round(f.fade * fade1 * wf1 * 255.0F),
                        cr1, cg1, cb1, Math.round(f.fade * fade1 * wf0 * 255.0F));
            }
        }
    }

    /** Chuyển sắc alpha mượt cho thảm nước (`0.0` ở rìa sau & trước, `1.0` ở vùng chân sóng trung tâm). */
    private static float evalCarpetLongitudinalFade(float r) {
        if (r <= 0.0F || r >= 1.0F) return 0.0F;
        if (r < 0.24F) return smoothstep(r / 0.24F);
        if (r > 0.72F) return smoothstep((1.0F - r) / 0.28F);
        return 1.0F;
    }

    /**
     * Pass 2c — Hệ Thống Bọt Mượt Chuyển Sắc Alpha (0% Khối Hộp, thuần `water_flow.png`, `FULL_BRIGHT`, `NO_CULL`, tắt depth-write):
     * 1. **Smooth Crest Foam Veil (Màn Bọt Đỉnh Cuộn Mượt):** ôm sát bề mặt sóng ở `+0.05` từ nửa trên lưng sau (`v = 0.22`)
     *    trùm qua toàn bộ đỉnh (`v = 0.42..0.64`) và rủ xuống mặt trước mũi cuộn (`v = 0.78`), tint `#FFFFFF -> #A8F8FF`,
     *    cuộn UV tốc độ cao `0.22f/tick`, **Vertex Alpha Gradient `0.0 -> 0.95 -> 0.0`** không viền cắt cứng.
     * 2. **Wispy Lip Spray Ribbon (Dải Bọt Tung Tóe Mỏng ở Mũi Cuộn):** từ mũi cuộn (`along = +1.50` đến `+2.10`, tức `z = -1.5..-2.1`),
     *    lượn sóng nhẹ theo `ageInTicks`, tint `#FFFFFF -> #A8F8FF`, Vertex Alpha `0.80` ở gốc mũi cuộn -> `0.0` ở đầu ngọn bọt.
     * 3. **Seamless Ground Foam Wake (Bọt Trải Mặt Cỏ `Y + 0.036`):** rộng `13.0b`, trải `-3.2b .. +3.2b`, alpha fade `0.82 -> 0.0`.
     */
    private static void drawSmoothCrestFoamVeilAndSpray(VertexConsumer vc, Matrix4f mat, TidalWaveVfx w, double now, Vec3 cam) {
        WaveFrame f = SCRATCH_WAVE_FRAME;
        evalWaveFrame(w, now, cam, f);
        if (f.fade <= 0.02F || f.hScale <= 0.05F) return;

        // 1. SMOOTH CREST FOAM VEIL (offset +0.05 outward, v = 0.22..0.78, UV scroll 0.22f/tick, alpha 0.0 -> 0.95 -> 0.0)
        int veilSegs = WAVE_VEIL_SEGS;
        float veilScroll = f.age * (0.22F * WATER_FLOW_V_PER_BLOCK);
        float veilArcBlocks = 7.20F;
        double[][][] veilGrid = SCRATCH_VEIL_GRID;
        float[] edgeAlpha = SCRATCH_EDGE_ALPHA;

        for (int ix = 0; ix <= WAVE_COLS; ix++) {
            float colFrac = ix / (float) WAVE_COLS;
            float edge = evalWallEdgeWeight(colFrac);
            edgeAlpha[ix] = smoothstep(Math.min(1.0F, edge * 2.2F));
            // Rìa trên/dưới của dải bọt lượn sóng mềm tự nhiên theo colFrac & ageInTicks (không thẳng đơ như cắt giấy)
            float rearEdgeShift = 0.032F * Mth.sin(colFrac * 24.0F + f.age * 0.30F)
                    + 0.018F * Mth.cos(colFrac * 41.0F - f.age * 0.42F);
            float frontEdgeShift = 0.028F * Mth.cos(colFrac * 20.0F - f.age * 0.36F)
                    + 0.016F * Mth.sin(colFrac * 35.0F + f.age * 0.28F);
            float vStart = 0.22F + rearEdgeShift;
            float vEnd = 0.78F + frontEdgeShift;

            for (int iv = 0; iv <= veilSegs; iv++) {
                float t = iv / (float) veilSegs;
                float vLoop = Mth.lerp(t, vStart, vEnd);
                evalVolumetricWavePoint(f, colFrac, vLoop, +0.05F, veilGrid[ix][iv]);
            }
        }

        for (int ix = 0; ix < WAVE_COLS; ix++) {
            float wf0 = edgeAlpha[ix];
            float wf1 = edgeAlpha[ix + 1];
            if (wf0 <= 0.01F && wf1 <= 0.01F) continue;
            float u0 = (ix / (float) WAVE_COLS) * 8.20F;
            float u1 = ((ix + 1) / (float) WAVE_COLS) * 8.20F;

            for (int iv = 0; iv < veilSegs; iv++) {
                float t0 = iv / (float) veilSegs;
                float t1 = (iv + 1) / (float) veilSegs;
                // UV cuộn tốc độ cao (0.22f/tick) theo chiều đổ gập từ lưng -> đỉnh -> mũi cuộn
                float tv0 = t0 * (veilArcBlocks * WATER_FLOW_V_PER_BLOCK) - veilScroll;
                float tv1 = t1 * (veilArcBlocks * WATER_FLOW_V_PER_BLOCK) - veilScroll;

                float aVeil0 = f.fade * evalCrestFoamVeilAlpha(t0);
                float aVeil1 = f.fade * evalCrestFoamVeilAlpha(t1);
                float white0 = evalCrestFoamWhiteness(t0);
                float white1 = evalCrestFoamWhiteness(t1);

                int r0 = Math.round(Mth.lerp(white0, FOAM_ICE_R, 255));
                int g0 = Math.round(Mth.lerp(white0, FOAM_ICE_G, 255));
                int b0 = Math.round(Mth.lerp(white0, FOAM_ICE_B, 255));
                int r1 = Math.round(Mth.lerp(white1, FOAM_ICE_R, 255));
                int g1 = Math.round(Mth.lerp(white1, FOAM_ICE_G, 255));
                int b1 = Math.round(Mth.lerp(white1, FOAM_ICE_B, 255));

                emitGradientUvQuad(vc, mat,
                        veilGrid[ix][iv], veilGrid[ix + 1][iv], veilGrid[ix + 1][iv + 1], veilGrid[ix][iv + 1],
                        u0, tv0, u1, tv1,
                        r0, g0, b0, Math.round(aVeil0 * wf0 * 255.0F),
                        r0, g0, b0, Math.round(aVeil0 * wf1 * 255.0F),
                        r1, g1, b1, Math.round(aVeil1 * wf1 * 255.0F),
                        r1, g1, b1, Math.round(aVeil1 * wf0 * 255.0F));
            }
        }

        // 2. WISPY LIP SPRAY RIBBON (Dải bọt tung tóe mỏng ngay đầu mũi cuộn along = +1.50..+2.10, alpha 0.80 -> 0.0)
        int sprayRows = WAVE_SPRAY_ROWS;
        float sprayScroll = f.age * (0.25F * WATER_FLOW_V_PER_BLOCK);
        double[][][] sprayGrid = SCRATCH_SPRAY_GRID;
        double[] noseAnchor = SCRATCH_NOSE;

        for (int ix = 0; ix <= WAVE_COLS; ix++) {
            float colFrac = ix / (float) WAVE_COLS;
            float edge = evalWallEdgeWeight(colFrac);
            // Bám ngay gốc đầu mũi cuộn phía trước (v = 0.625, offset +0.05)
            evalVolumetricWavePoint(f, colFrac, 0.625F, +0.05F, noseAnchor);

            // Chiều dài & độ bồng bềnh của từng nhánh bọt tung tóe biến thiên mượt theo colFrac & ageInTicks
            float reach = (0.48F + 0.16F * Mth.sin(colFrac * 26.0F - f.age * 0.52F)
                    + 0.08F * Mth.cos(colFrac * 44.0F + f.age * 0.38F)) * f.dScale * (0.35F + 0.65F * edge);
            float billowY = (0.20F * Mth.sin(colFrac * 22.0F + f.age * 0.60F)
                    + 0.10F * Mth.cos(colFrac * 37.0F - f.age * 0.45F)) * f.hScale * edge;

            for (int ir = 0; ir <= sprayRows; ir++) {
                float s = ir / (float) sprayRows;
                float fwd = -0.08F * f.dScale + reach * s;
                // Bay vồng nhẹ lên rồi rủ mềm về phía trước tạo dáng bọt tung bồng bềnh
                float dy = (0.14F * Mth.sin(s * Mth.PI) - 0.34F * s * s) * f.hScale * edge + billowY * s;
                sprayGrid[ix][ir][0] = noseAnchor[0] + f.fx * fwd;
                sprayGrid[ix][ir][1] = Math.max(f.cy + 0.05F, noseAnchor[1] + dy);
                sprayGrid[ix][ir][2] = noseAnchor[2] + f.fz * fwd;
            }
        }

        for (int ix = 0; ix < WAVE_COLS; ix++) {
            float wf0 = edgeAlpha[ix];
            float wf1 = edgeAlpha[ix + 1];
            if (wf0 <= 0.01F && wf1 <= 0.01F) continue;
            float u0 = (ix / (float) WAVE_COLS) * 9.50F + 0.25F;
            float u1 = ((ix + 1) / (float) WAVE_COLS) * 9.50F + 0.25F;

            for (int ir = 0; ir < sprayRows; ir++) {
                float s0 = ir / (float) sprayRows;
                float s1 = (ir + 1) / (float) sprayRows;
                float tv0 = s0 * (1.20F * WATER_FLOW_V_PER_BLOCK) - sprayScroll;
                float tv1 = s1 * (1.20F * WATER_FLOW_V_PER_BLOCK) - sprayScroll;

                // Vertex Alpha: 0.80 ngay gốc mũi cuộn -> giảm mượt về 0.0 ở đầu ngọn bọt
                float a0 = f.fade * 0.80F * (1.0F - smoothstep(s0));
                float a1 = f.fade * 0.80F * (1.0F - smoothstep(s1));

                int r0 = Math.round(Mth.lerp(s0, 255, FOAM_ICE_R));
                int g0 = Math.round(Mth.lerp(s0, 255, FOAM_ICE_G));
                int b0 = Math.round(Mth.lerp(s0, 255, FOAM_ICE_B));
                int r1 = Math.round(Mth.lerp(s1, 255, FOAM_ICE_R));
                int g1 = Math.round(Mth.lerp(s1, 255, FOAM_ICE_G));
                int b1 = Math.round(Mth.lerp(s1, 255, FOAM_ICE_B));

                emitGradientUvQuad(vc, mat,
                        sprayGrid[ix][ir], sprayGrid[ix + 1][ir], sprayGrid[ix + 1][ir + 1], sprayGrid[ix][ir + 1],
                        u0, tv0, u1, tv1,
                        r0, g0, b0, Math.round(a0 * wf0 * 255.0F),
                        r0, g0, b0, Math.round(a0 * wf1 * 255.0F),
                        r1, g1, b1, Math.round(a1 * wf1 * 255.0F),
                        r1, g1, b1, Math.round(a1 * wf0 * 255.0F));
            }
        }

        // 3. SEAMLESS GROUND FOAM WAKE (Vệt bọt cuộn mượt trên mặt cỏ Y + 0.036, 13.0b ngang, -3.2b..+3.2b, alpha fade 0.82 -> 0.0)
        float yFoam = 0.036F;
        int wakeRows = 6;
        float wakeScroll = f.age * (0.18F * WATER_FLOW_V_PER_BLOCK);
        float wakeVSpan = 6.40F * WATER_FLOW_V_PER_BLOCK;
        double[] p00 = SCRATCH_P00, p10 = SCRATCH_P10, p11 = SCRATCH_P11, p01 = SCRATCH_P01;

        for (int ix = 0; ix < WAVE_COLS; ix++) {
            float c0 = ix / (float) WAVE_COLS;
            float c1 = (ix + 1) / (float) WAVE_COLS;
            float baseL0 = Mth.lerp(c0, -WAVE_BASE_HALF_W, +WAVE_BASE_HALF_W);
            float baseL1 = Mth.lerp(c1, -WAVE_BASE_HALF_W, +WAVE_BASE_HALF_W);
            float e0 = evalWallEdgeWeight(c0);
            float e1 = evalWallEdgeWeight(c1);
            float wf0 = edgeAlpha[ix];
            float wf1 = edgeAlpha[ix + 1];
            if (wf0 <= 0.01F && wf1 <= 0.01F) continue;

            float lat0 = baseL0 * f.wScale;
            float lat1 = baseL1 * f.wScale;
            float rear0 = (-3.20F + 0.25F * (1.0F - e0)) * f.dScale;
            float rear1 = (-3.20F + 0.25F * (1.0F - e1)) * f.dScale;
            float lead0 = (3.20F * (0.48F + 0.52F * e0) + apronWaveFront(baseL0, f.age) * e0) * f.dScale;
            float lead1 = (3.20F * (0.48F + 0.52F * e1) + apronWaveFront(baseL1, f.age) * e1) * f.dScale;

            float u0 = c0 * 8.00F + 0.15F;
            float u1 = c1 * 8.00F + 0.15F;

            for (int iz = 0; iz < wakeRows; iz++) {
                float r0 = iz / (float) wakeRows;
                float r1 = (iz + 1) / (float) wakeRows;
                float al0A = Mth.lerp(r0, rear0, lead0);
                float al1A = Mth.lerp(r0, rear1, lead1);
                float al1B = Mth.lerp(r1, rear1, lead1);
                float al0B = Mth.lerp(r1, rear0, lead0);

                waveToWorld(f, lat0, yFoam, al0A, p00);
                waveToWorld(f, lat1, yFoam, al1A, p10);
                waveToWorld(f, lat1, yFoam, al1B, p11);
                waveToWorld(f, lat0, yFoam, al0B, p01);

                float tv0 = r0 * wakeVSpan - wakeScroll;
                float tv1 = r1 * wakeVSpan - wakeScroll;

                // Bọt tập trung mượt ngay vùng chân sóng va đập (r = 0.45..0.72), fade mượt về 0.0 tại cả mép sau & mép trước
                float a0 = f.fade * 0.82F * evalGroundFoamWakeAlpha(r0);
                float a1 = f.fade * 0.82F * evalGroundFoamWakeAlpha(r1);
                float w0 = smoothstep(Mth.clamp(1.0F - Math.abs(r0 - 0.58F) / 0.35F, 0.0F, 1.0F));
                float w1 = smoothstep(Mth.clamp(1.0F - Math.abs(r1 - 0.58F) / 0.35F, 0.0F, 1.0F));

                int cr0 = Math.round(Mth.lerp(w0, FOAM_ICE_R, 255));
                int cg0 = Math.round(Mth.lerp(w0, FOAM_ICE_G, 255));
                int cb0 = Math.round(Mth.lerp(w0, FOAM_ICE_B, 255));
                int cr1 = Math.round(Mth.lerp(w1, FOAM_ICE_R, 255));
                int cg1 = Math.round(Mth.lerp(w1, FOAM_ICE_G, 255));
                int cb1 = Math.round(Mth.lerp(w1, FOAM_ICE_B, 255));

                emitGradientUvQuad(vc, mat, p00, p10, p11, p01, u0, tv0, u1, tv1,
                        cr0, cg0, cb0, Math.round(a0 * wf0 * 255.0F),
                        cr0, cg0, cb0, Math.round(a0 * wf1 * 255.0F),
                        cr1, cg1, cb1, Math.round(a1 * wf1 * 255.0F),
                        cr1, cg1, cb1, Math.round(a1 * wf0 * 255.0F));
            }
        }
    }

    /** Vertex Alpha Gradient cho Smooth Crest Foam Veil: `0.0` ở hai rìa (t=0 & t=1), đạt đỉnh `0.95` ở mái vòm & mũi cuộn (t=0.45..0.75). */
    private static float evalCrestFoamVeilAlpha(float t) {
        if (t <= 0.0F || t >= 1.0F) return 0.0F;
        if (t < 0.44F) return 0.95F * smoothstep(t / 0.44F);
        if (t <= 0.74F) return 0.95F;
        return 0.95F * smoothstep((1.0F - t) / 0.26F);
    }

    /** Độ trắng tinh (#FFFFFF) tại đỉnh & mũi cuộn (t = 0.38..0.78), chuyển sang xanh băng (#A8F8FF) về hai mép rìa. */
    private static float evalCrestFoamWhiteness(float t) {
        if (t < 0.38F) return smoothstep(t / 0.38F);
        if (t <= 0.78F) return 1.0F;
        return smoothstep((1.0F - t) / 0.22F);
    }

    /** Độ dày bọt mặt cỏ hòa tan mượt (0.0 ở cả 2 đầu r=0 & r=1, dày nhất ngay vùng chân sóng trước r=0.58). */
    private static float evalGroundFoamWakeAlpha(float r) {
        if (r <= 0.0F || r >= 1.0F) return 0.0F;
        if (r < 0.56F) return smoothstep(r / 0.56F);
        return smoothstep((1.0F - r) / 0.44F);
    }

    /** Mép lượn sóng nhẹ cho thảm nước tràn mặt cỏ. */
    private static float apronWaveFront(float baseLat, float age) {
        return 0.22F * Mth.sin(baseLat * 1.15F + age * 0.45F)
                + 0.12F * Mth.sin(baseLat * 2.45F - age * 0.68F);
    }

    private static void emitGradientUvQuad(VertexConsumer vc, Matrix4f mat,
                                           double[] p0, double[] p1, double[] p2, double[] p3,
                                           float u0, float v0, float u1, float v1,
                                           int r0, int g0, int b0, int a0,
                                           int r1, int g1, int b1, int a1,
                                           int r2, int g2, int b2, int a2,
                                           int r3, int g3, int b3, int a3) {
        int c0 = Mth.clamp(a0, 0, 255);
        int c1 = Mth.clamp(a1, 0, 255);
        int c2 = Mth.clamp(a2, 0, 255);
        int c3 = Mth.clamp(a3, 0, 255);
        if (c0 <= 3 && c1 <= 3 && c2 <= 3 && c3 <= 3) return;
        vc.addVertex(mat, (float) p0[0], (float) p0[1], (float) p0[2])
                .setColor(r0, g0, b0, c0).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, (float) p1[0], (float) p1[1], (float) p1[2])
                .setColor(r1, g1, b1, c1).setUv(u1, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, (float) p2[0], (float) p2[1], (float) p2[2])
                .setColor(r2, g2, b2, c2).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, (float) p3[0], (float) p3[1], (float) p3[2])
                .setColor(r3, g3, b3, c3).setUv(u0, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
    }
}

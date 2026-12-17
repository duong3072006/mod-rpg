package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.client.NightSkyClientState;
import com.abyssalrpg.client.anim.bluerose.BlueRoseActionType;
import com.abyssalrpg.client.anim.bluerose.BlueRoseComboState;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyComboState;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.KiritoSkillVfxPayload;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.abyssalrpg.client.renderer.vfx.KiritoVfxLut.*;

/**
 * Bộ điều phối VFX chuẩn anime *Sword Art Online: Alicization — War of Underworld* cho
 * **Night Sky Sword** & **Blue Rose Sword** (Single-Batch, Precomputed LUT, Distance LOD > 18b, 0 hạt vanilla):
 * - **Xóa bỏ hoàn toàn họa tiết ngôi sao 5 cánh kiểu phương Tây**; toàn bộ vòng ấn kỹ năng dựng bằng
 *   **Ấn Ký Thần Thánh Thuật (`SAO Sacred Arts Sigil`)** thuần hình học trong {@link KiritoVfxLut}.
 * - Chỉ sử dụng **3 pass render siêu gọn không xen kẽ**:
 *   1. `SOLID_3D` (`entityTranslucentEmissive`, `NO_CULL`, depth-write OFF): Gom toàn bộ Ấn Ký Sacred Arts,
 *      Mái vòm bầu trời đêm 35 sao, 14 rễ Gigas Cedar bò sát đất, 24 sợi vàng kim hội tụ ngược vào kiếm,
 *      12 dây leo băng gai bò sát đất, hoa hồng xanh chuyển sắc hồng-đỏ, nổ băng không lóa mù & lồng vết chém thủy tinh.
 *   2. `GLOW_ADD` (`RENDERTYPE_EYES_SHADER`, `ADDITIVE`, `NO_CULL`): Điểm nhấn sáng thanh thoát (không gây mù màn hình).
 *   3. `SLASH_RIBBON`: Vệt chém mờ đánh thường & kiếm khí `Incarnation`.
 */
public final class KiritoVfxRenderer {
    private static final float[] STARBURST_ROLLS = { +24.0F, -26.0F, +44.0F, -42.0F, +12.0F, -14.0F, +52.0F };

    private static final class KiritoRenderTypes extends RenderType {
        private static final RenderType SOLID_3D = RenderType.create(
                "abyssalrpg_kirito_solid_3d",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                8192,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.BEAM_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType GLOW_ADD = RenderType.create(
                "abyssalrpg_kirito_glow_add",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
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
                        .createCompositeState(false));

        private static final RenderType SLASH_RIBBON = RenderType.create(
                "abyssalrpg_kirito_slash_ribbon",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                2048,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(DualBladeTrailRenderer.SLASH_ARC_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private KiritoRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                  boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class SlashRibbon {
        final int playerId;
        final double fx, fy, fz;
        final float yawDeg, pitchDeg, startDeg, endDeg, rollDeg;
        final float radius, thickness, heightOffset, forwardOffset, maxAlpha;
        final byte style;
        final double startTick;
        final float durationTicks;
        final float sweepFrac;
        final boolean followPlayer;

        SlashRibbon(int playerId, double fx, double fy, double fz, float yawDeg, float pitchDeg,
                    float startDeg, float endDeg, float rollDeg, float radius, float thickness,
                    float heightOffset, float forwardOffset, float maxAlpha, byte style,
                    double startTick, float durationTicks, boolean followPlayer) {
            this(playerId, fx, fy, fz, yawDeg, pitchDeg, startDeg, endDeg, rollDeg, radius, thickness,
                    heightOffset, forwardOffset, maxAlpha, style, startTick, durationTicks,
                    Math.abs(endDeg - startDeg) > 280.0F ? 0.52F : 0.40F, followPlayer);
        }

        SlashRibbon(int playerId, double fx, double fy, double fz, float yawDeg, float pitchDeg,
                    float startDeg, float endDeg, float rollDeg, float radius, float thickness,
                    float heightOffset, float forwardOffset, float maxAlpha, byte style,
                    double startTick, float durationTicks, float sweepFrac, boolean followPlayer) {
            this.playerId = playerId;
            this.fx = fx; this.fy = fy; this.fz = fz;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg;
            this.startDeg = startDeg; this.endDeg = endDeg; this.rollDeg = rollDeg;
            this.radius = radius; this.thickness = thickness;
            this.heightOffset = heightOffset; this.forwardOffset = forwardOffset;
            this.maxAlpha = maxAlpha; this.style = style;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.sweepFrac = sweepFrac;
            this.followPlayer = followPlayer;
        }
    }

    private static final class IncarnationWave {
        final double ox, oy, oz;
        final float yawDeg, pitchDeg, range;
        final byte style;
        final double startTick;
        final float durationTicks;

        IncarnationWave(double ox, double oy, double oz, float yawDeg, float pitchDeg,
                        float range, byte style, double startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.range = range;
            this.style = style; this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final class DiamondWaveBurst {
        final double cx, cy, cz;
        final float yawDeg, scale;
        final byte styleRight, styleLeft;
        final long startTick;
        final float durationTicks;

        DiamondWaveBurst(double cx, double cy, double cz, float yawDeg, float scale,
                         byte styleRight, byte styleLeft, long startTick, float durationTicks) {
            this.cx = cx; this.cy = cy; this.cz = cz;
            this.yawDeg = yawDeg; this.scale = scale;
            this.styleRight = styleRight; this.styleLeft = styleLeft;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final List<SlashRibbon> RIBBONS = new ArrayList<>(64);
    private static final List<IncarnationWave> WAVES = new ArrayList<>(16);
    private static final List<DiamondWaveBurst> DIAMOND_WAVES = new ArrayList<>(8);

    // NightSkySkillRenderer queues
    private static final List<NightSkySkillRenderer.ExpansionDomain> NS_DOMAINS = new ArrayList<>(8);
    private static final List<NightSkySkillRenderer.TargetRootWrap> NS_TARGET_ROOTS = new ArrayList<>(16);
    private static final List<NightSkySkillRenderer.GoldenConvergenceStream> NS_CONVERGENCE = new ArrayList<>(48);
    private static final List<NightSkySkillRenderer.VorpalStrikeEffect> NS_VORPALS = new ArrayList<>(8);

    // BlueRoseSkillRenderer queues
    private static final List<BlueRoseSkillRenderer.IceDomain> BR_DOMAINS = new ArrayList<>(8);
    private static final List<BlueRoseSkillRenderer.BlueRoseBloomNode> BR_ROSES = new ArrayList<>(32);
    private static final List<BlueRoseSkillRenderer.IceShatterWave> BR_SHATTERS = new ArrayList<>(8);
    private static final List<BlueRoseSkillRenderer.SonicLeapEffect> BR_SONIC_LEAPS = new ArrayList<>(8);

    // DualBladeSkillRenderer queues
    private static final List<DualBladeSkillRenderer.DualBackSigil> DB_BACK_SIGILS = new ArrayList<>(8);
    private static final List<DualBladeSkillRenderer.BinaryVortex> DB_VORTICES = new ArrayList<>(8);
    private static final List<DualBladeSkillRenderer.SphericalCageArc> DB_CAGE_ARCS = new ArrayList<>(48);
    private static final List<DualBladeSkillRenderer.StarburstXWave> DB_X_WAVES = new ArrayList<>(8);
    private static final List<DualBladeSkillRenderer.ParryClashFlash> DB_PARRY_FLASHES = new ArrayList<>(8);
    private static final List<DualBladeSkillRenderer.EclipseHalo> DB_ECLIPSE_HALOS = new ArrayList<>(8);

    private static final Map<Integer, Long> INCARNATION_UNTIL = new HashMap<>();
    private static final Map<Integer, Integer> ABSORPTION_POINTS = new HashMap<>();
    private static final Map<Integer, Integer> ABSORPTION_TIER = new HashMap<>();
    private static final Map<Integer, Long> WING_FLIGHT_UNTIL = new HashMap<>();
    private static final Map<Integer, Integer> WING_FLIGHT_TIER = new HashMap<>();
    private static final Map<Integer, Long> PARRY_SIGIL_FLASH_START = new HashMap<>();
    private static final float PARRY_SIGIL_FLASH_DURATION_TICKS = 10.0F;

    // Màu hào quang Ánh Sao Tím (Dark-Violet Starlight) & Băng Lam cho hệ thống Hấp Thụ & Bay Cánh Song Kiếm
    private static final int[] RGB_STARLIGHT_DARK   = { 126,  44, 218 };
    private static final int[] RGB_STARLIGHT_BRIGHT = { 226, 178, 255 };
    private static final int[] RGB_NIGHT_RIBBON_IN  = {  90,  22, 168 }; // #5A16A8 (lõi tím thẫm nổi bật rõ nét cả ban ngày)
    private static final int[] RGB_NIGHT_RIBBON_OUT = { 216, 150, 255 }; // #D896FF (viền lưỡi tím ánh sao sắc nét)
    // Lệch pha sub-tick (+0.45t) khi 2 nhát Starburst/Eclipse cùng rơi trong 1 tick server -> hiện rõ đủ 16/27 đường kiếm ở 60-144 FPS!
    private static int lastFlurryPlayerId = -1;
    private static long lastFlurryTick = -1L;
    private static int sameTickFlurryCount = 0;

    // Bảng thông số 5 luồng lông cánh năng lượng Ý Niệm (Incarnation Wings) mỗi bên — Zero-Allocation!
    // Hệ tọa độ PlayerModel.body: +Y hướng XUỐNG (nên âm Y là vươn cao lên trên vai!), +Z hướng RA SAU lưng!
    // Đẩy gốc cánh lùi sau +3.5px (+0.21875F) & phóng rộng sải cánh x1.35 để thoáng sạch 100% các bộ giáp vai/cánh rồng dày!
    private static final float WING_Z_BACK_OFFSET  = 3.5F / 16.0F;
    private static final float WING_SPAN_BASE_MULT = 1.35F;
    private static final float[] WING_SPAN_X   = { 1.48F, 1.38F, 1.18F, 0.94F, 0.68F };
    private static final float[] WING_MID_Y    = { -0.56F, -0.34F, -0.10F, +0.16F, +0.36F };
    private static final float[] WING_TIP_Y    = { -0.78F, -0.44F, -0.08F, +0.28F, +0.58F };
    private static final float[] WING_TIP_Z    = { +0.58F, +0.66F, +0.72F, +0.68F, +0.58F };
    private static final float[] WING_RIBBON_W = { 0.145F, 0.135F, 0.125F, 0.112F, 0.095F };

    private KiritoVfxRenderer() {}

    public static void clearAll() {
        RIBBONS.clear();
        WAVES.clear();
        DIAMOND_WAVES.clear();
        NS_DOMAINS.clear();
        NS_TARGET_ROOTS.clear();
        NS_CONVERGENCE.clear();
        NS_VORPALS.clear();
        BR_DOMAINS.clear();
        BR_ROSES.clear();
        BR_SHATTERS.clear();
        BR_SONIC_LEAPS.clear();
        DB_BACK_SIGILS.clear();
        DB_VORTICES.clear();
        DB_CAGE_ARCS.clear();
        DB_X_WAVES.clear();
        DB_PARRY_FLASHES.clear();
        DB_ECLIPSE_HALOS.clear();
        INCARNATION_UNTIL.clear();
        ABSORPTION_POINTS.clear();
        ABSORPTION_TIER.clear();
        WING_FLIGHT_UNTIL.clear();
        WING_FLIGHT_TIER.clear();
        PARRY_SIGIL_FLASH_START.clear();
        lastFlurryPlayerId = -1;
        lastFlurryTick = -1L;
        sameTickFlurryCount = 0;
    }

    public static boolean isIncarnationActive(int entityId, long currentTick) {
        Long until = INCARNATION_UNTIL.get(entityId);
        return until != null && currentTick <= until;
    }

    public static boolean isWingFlightActive(int entityId, long currentTick) {
        Long until = WING_FLIGHT_UNTIL.get(entityId);
        return until != null && currentTick <= until;
    }

    public static int getClientAbsorptionPoints(int entityId) {
        return ABSORPTION_POINTS.getOrDefault(entityId, 0);
    }

    public static int getClientAbsorptionTier(int entityId) {
        return ABSORPTION_TIER.getOrDefault(entityId, 0);
    }

    /** Returns decaying [0..1] Perfect Parry gold-cyan sigil flash intensity for a player. */
    static float getParrySigilFlashIntensity(int playerId, double now) {
        Long start = PARRY_SIGIL_FLASH_START.get(playerId);
        if (start == null) return 0.0F;
        double elapsed = now - start;
        if (elapsed < 0.0 || elapsed >= PARRY_SIGIL_FLASH_DURATION_TICKS) return 0.0F;
        float u = Mth.clamp((float) (elapsed / PARRY_SIGIL_FLASH_DURATION_TICKS), 0.0F, 1.0F);
        return 1.0F - SmoothAnimMath.easeInOutCubic(u);
    }

    /**
     * Phủ hào quang quanh lưỡi kiếm (Ý Niệm vàng kim `#FFD54F`, Hào quang Ánh Sao Tím `#7E2CDA -> #E2B2FF`
     * trên `night_sky_blade` khi Hấp Thụ đạt Tier 2 `>= 60%` / Tier 3 `>= 90%`, và Hào quang Băng Tinh trên
     * `blue_rose_sword` khi kích hoạt Bay Cánh Song Kiếm cộng hưởng Hấp Thụ), bảo toàn 100% model `.geo.json` & texture `.png`!
     */
    public static void renderIncarnationBladeAura(PoseStack poseStack, MultiBufferSource bufferSource,
                                                  int entityId, float yStart, float yEnd, float halfWidth,
                                                  boolean isNightSky) {
        long tick = NightSkyMixinBridge.getClientTick();
        boolean incActive = isIncarnationActive(entityId, tick);
        boolean flightActive = isWingFlightActive(entityId, tick);
        int absTier = Math.max(getClientAbsorptionTier(entityId),
                flightActive ? WING_FLIGHT_TIER.getOrDefault(entityId, 0) : 0);
        boolean starlightOnNightSky = isNightSky && absTier >= 2;
        boolean frostOnBlueRose = !isNightSky && flightActive && absTier >= 2;
        if (!incActive && !starlightOnNightSky && !frostOnBlueRose) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
        double now = SmoothAnimMath.exactTime(tick, pt);
        float pulse = 0.80F + 0.20F * Mth.sin((float) (now * (absTier >= 3 ? 0.56 : 0.42)));

        int[] baseRgb;
        int[] tipRgb;
        float tierBoost;
        if (starlightOnNightSky) {
            baseRgb = RGB_STARLIGHT_DARK;
            tipRgb  = RGB_STARLIGHT_BRIGHT;
            tierBoost = absTier >= 3 ? 1.10F : 0.78F;
        } else if (frostOnBlueRose) {
            baseRgb = RGB_ICE_CYAN;
            tipRgb  = RGB_SNOW_WHITE;
            tierBoost = absTier >= 3 ? 1.02F : 0.76F;
        } else {
            baseRgb = RGB_GOLD;
            tipRgb  = RGB_FLASH_GOLD;
            tierBoost = 1.0F;
        }
        int coreA = Mth.clamp(Math.round(138.0F * pulse * tierBoost), 56, 178);
        int glowA = Mth.clamp(Math.round(108.0F * pulse * tierBoost), 44, 152);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.51F, 0.5F);
        Matrix4f mat = poseStack.last().pose();

        float wMult = (absTier >= 3 && (starlightOnNightSky || frostOnBlueRose)) ? 1.18F : 1.0F;
        float wBase = halfWidth * 1.10F * wMult;
        float wTip = halfWidth * 0.14F * wMult;

        VertexConsumer solidVc = bufferSource.getBuffer(KiritoRenderTypes.SOLID_3D);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) & 3;
            addSolidGradQuad(solidVc, mat,
                    QUAD_COS[i] * wBase, yStart, QUAD_SIN[i] * wBase,
                    QUAD_COS[next] * wBase, yStart, QUAD_SIN[next] * wBase,
                    QUAD_COS[next] * wTip, yEnd, QUAD_SIN[next] * wTip,
                    QUAD_COS[i] * wTip, yEnd, QUAD_SIN[i] * wTip,
                    baseRgb[0], baseRgb[1], baseRgb[2], coreA,
                    tipRgb[0], tipRgb[1], tipRgb[2], coreA);
        }

        VertexConsumer glowVc = bufferSource.getBuffer(KiritoRenderTypes.GLOW_ADD);
        float gw = halfWidth * 1.58F * wMult;
        float gTip = halfWidth * 0.22F * wMult;
        addBeamQuad(glowVc, mat, -gw, yStart, 0.0F, +gw, yStart, 0.0F,
                +gTip, yEnd + 0.05F, 0.0F, -gTip, yEnd + 0.05F, 0.0F,
                0.0F, 1.0F, baseRgb[0], baseRgb[1], baseRgb[2], glowA);
        addBeamQuad(glowVc, mat, 0.0F, yStart, -gw, 0.0F, yStart, +gw,
                0.0F, yEnd + 0.05F, +gTip, 0.0F, yEnd + 0.05F, -gTip,
                0.0F, 1.0F, baseRgb[0], baseRgb[1], baseRgb[2], glowA);
        poseStack.popPose();
    }

    /**
     * Render **Đôi Cánh Ý Niệm / Đôi Cánh Bay Song Kiếm (`bt5` — 5 Phút)** sau lưng nhân vật trong không gian `playerModel.body`:
     * - Ý Niệm thường: vàng kim (`#FFD54F` -> `#FFF8E1`).
     * - Bay Cánh Song Kiếm (`bt5`): nhị nguyên **Ánh Sao Tím (`#7E2CDA -> #E2B2FF`)** bên phải + **Băng Lam (`#38D9FF -> #E0FFFF`)** bên trái;
     *   khi cộng hưởng Hấp Thụ cao (`>= 60%`), mở rộng sải cánh `+18%` & cường hóa ánh sáng rực rỡ!
     */
    public static void renderIncarnationWings(PoseStack poseStack, MultiBufferSource bufferSource,
                                              Player player, float partialTick,
                                              float sprintBlend, float limbSwingAmount) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        long tick = NightSkyMixinBridge.getClientTick();
        boolean flightActive = isWingFlightActive(player.getId(), tick);
        boolean active = flightActive || isIncarnationActive(player.getId(), tick);
        if (!active) {
            NightSkyActionType nsAct = NightSkyMixinBridge.getActiveAction(player, partialTick);
            BlueRoseActionType brAct = BlueRoseMixinBridge.getActiveAction(player, partialTick);
            active = (nsAct == NightSkyActionType.STARBURST_STREAM || brAct == BlueRoseActionType.STARBURST_STREAM);
        }
        if (!active) {
            return;
        }

        int flightTier = Math.max(WING_FLIGHT_TIER.getOrDefault(player.getId(), 0), getClientAbsorptionTier(player.getId()));
        boolean empoweredWings = flightActive && flightTier >= 2;
        float spanBoost = (empoweredWings ? (flightTier >= 3 ? 1.24F : 1.15F) : (flightActive ? 1.06F : 1.0F))
                * WING_SPAN_BASE_MULT;
        float widthBoost = empoweredWings ? 1.22F : 1.06F;
        float alphaBoost = empoweredWings ? 1.32F : (flightActive ? 1.12F : 1.0F);

        double now = SmoothAnimMath.exactTime(tick, partialTick);
        float motionSweep = Mth.clamp(sprintBlend * 0.70F + limbSwingAmount * 0.45F, 0.0F, 1.0F);
        // Subtle 2.5-second (50-tick) wing-flap breathing oscillation synchronized cleanly with stance breathing
        float flapBreath = Mth.sin((float) (now * 0.1256637));
        float breathe = 0.90F + 0.10F * flapBreath;
        int baseAlpha = Mth.clamp(Math.round(115.0F * breathe * alphaBoost), 72, 168);
        int glowAlpha = Mth.clamp(Math.round(62.0F * breathe * alphaBoost), 36, 118);

        Matrix4f mat = poseStack.last().pose();

        // Tách thành 2 pass tuần tự (Pass 0: SOLID_3D -> Pass 1: GLOW_ADD) để tuyệt đối không giữ 2 VertexConsumer cùng lúc!
        int segs = 7;
        for (int pass = 0; pass < 2; pass++) {
            boolean glowPass = (pass == 1);
            VertexConsumer vc = bufferSource.getBuffer(glowPass ? KiritoRenderTypes.GLOW_ADD : KiritoRenderTypes.SOLID_3D);
            for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
                float side = (sideIdx == 0) ? -1.0F : 1.0F;
                int[] rootRgb = flightActive
                        ? (sideIdx == 0 ? RGB_STARLIGHT_DARK : RGB_ICE_CYAN)
                        : RGB_GOLD;
                int[] tipRgb = flightActive
                        ? (sideIdx == 0 ? RGB_STARLIGHT_BRIGHT : RGB_SNOW_WHITE)
                        : RGB_FLASH_GOLD;
                for (int p = 0; p < 5; p++) {
                    float phase = (float) (now * (flightActive ? 0.22 : 0.1256637) + p * 0.52 + sideIdx * 0.25);
                    float flutter = Mth.sin(phase) * (0.085F + 0.055F * motionSweep + (flightActive ? 0.045F : 0.0F));
                    float waveZ = Mth.cos(phase * 0.85F) * 0.075F + flapBreath * 0.045F;

                    float x0 = side * (0.18F + p * 0.014F);
                    float y0 = 0.14F + p * 0.060F;
                    float z0 = 0.24F + WING_Z_BACK_OFFSET;

                    // Điểm uốn giữa cánh (tự động vuốt nhẹ ra sau khi nhân vật chạy Sprint + nhịp vỗ thở mượt!)
                    float span = WING_SPAN_X[p] * spanBoost * (1.0F + flapBreath * 0.042F - 0.14F * motionSweep);
                    float x1 = side * (span * 0.56F);
                    float y1 = WING_MID_Y[p] * spanBoost + flutter * 0.55F + 0.08F * motionSweep;
                    float z1 = 0.36F + WING_Z_BACK_OFFSET + WING_TIP_Z[p] * 0.52F + 0.22F * motionSweep + waveZ;

                    // Đầu chóp lông cánh vươn cong mềm mại
                    float x2 = side * span;
                    float y2 = WING_TIP_Y[p] * spanBoost + flutter + 0.18F * motionSweep;
                    float z2 = WING_TIP_Z[p] + WING_Z_BACK_OFFSET + 0.36F * motionSweep + waveZ * 1.4F;

                    float halfW = WING_RIBBON_W[p] * widthBoost;
                    float px = x0, py = y0, pz = z0;

                    for (int i = 0; i < segs; i++) {
                        float u0 = BEZ7_U[i], u1 = BEZ7_U[i + 1];
                        float nx = BEZ7_W0[i + 1] * x0 + BEZ7_W1[i + 1] * x1 + BEZ7_W2[i + 1] * x2;
                        float ny = BEZ7_W0[i + 1] * y0 + BEZ7_W1[i + 1] * y1 + BEZ7_W2[i + 1] * y2;
                        float nz = BEZ7_W0[i + 1] * z0 + BEZ7_W1[i + 1] * z1 + BEZ7_W2[i + 1] * z2;

                        float env0 = BEZ7_SIN[i];
                        float env1 = BEZ7_SIN[i + 1];
                        float w0 = halfW * (0.18F + 0.82F * env0) * (1.0F - u0 * 0.35F);
                        float w1 = halfW * (0.18F + 0.82F * env1) * (1.0F - u1 * 0.35F);

                        int r0 = Math.round(Mth.lerp(u0, rootRgb[0], tipRgb[0]));
                        int g0 = Math.round(Mth.lerp(u0, rootRgb[1], tipRgb[1]));
                        int b0 = Math.round(Mth.lerp(u0, rootRgb[2], tipRgb[2]));
                        int r1 = Math.round(Mth.lerp(u1, rootRgb[0], tipRgb[0]));
                        int g1 = Math.round(Mth.lerp(u1, rootRgb[1], tipRgb[1]));
                        int b1 = Math.round(Mth.lerp(u1, rootRgb[2], tipRgb[2]));

                        if (!glowPass) {
                            int a0 = Mth.clamp(Math.round(baseAlpha * env0), 0, 175);
                            int a1 = Mth.clamp(Math.round(baseAlpha * env1), 0, 175);
                            addSolidGradQuad(vc, mat,
                                    px, py - w0, pz, px, py + w0, pz,
                                    nx, ny + w1, nz, nx, ny - w1, nz,
                                    r0, g0, b0, a0, r1, g1, b1, a1);
                        } else {
                            int ga0 = Mth.clamp(Math.round(glowAlpha * env0), 0, 128);
                            int ga1 = Mth.clamp(Math.round(glowAlpha * env1), 0, 128);
                            float gw0 = w0 * 0.62F;
                            float gw1 = w1 * 0.62F;
                            addBeamGradQuad(vc, mat,
                                    px, py - gw0, pz + 0.008F, px, py + gw0, pz + 0.008F,
                                    nx, ny + gw1, nz + 0.008F, nx, ny - gw1, nz + 0.008F,
                                    u0, u1, r0, g0, b0, ga0, r1, g1, b1, ga1);
                        }

                        px = nx; py = ny; pz = nz;
                    }
                }
            }
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // PAYLOAD HANDLERS
    // ═════════════════════════════════════════════════════════════════════════

    public static void handlePayload(ClientLevel level, KiritoSkillVfxPayload p, long currentTick) {
        if (p.skillType() == KiritoSkillVfxPayload.SKILL_HITSTOP) {
            if (level != null) {
                Entity ent = level.getEntity(p.playerId());
                if (ent != null) {
                    int ticks = p.hitIndex() & 0xFF;
                    NightSkyComboState.applyHitStop(ent.getUUID(), ticks);
                    BlueRoseComboState.applyHitStop(ent.getUUID(), ticks);
                }
            }
            return;
        }
        if (p.skillType() == KiritoSkillVfxPayload.SKILL_CAST_LOCK) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getId() == p.playerId()) {
                NightSkyClientState.applyLocalCastLock(p.hitIndex() & 0xFF);
            }
            return;
        }
        if (p.skillType() == KiritoSkillVfxPayload.SKILL_INCARNATION_SYNC) {
            int dur = p.hitIndex() & 0xFF;
            if (dur == 0) {
                INCARNATION_UNTIL.remove(p.playerId());
            } else {
                INCARNATION_UNTIL.merge(p.playerId(), currentTick + dur, Math::max);
            }
            return;
        }
        if (p.skillType() == KiritoSkillVfxPayload.SKILL_ABSORPTION_SYNC) {
            int pts = Mth.clamp(p.hitIndex() & 0xFF, 0, 100);
            int tier = Mth.clamp(p.rightStyle() & 0xFF, 0, 3);
            if (pts <= 0 && tier <= 0) {
                ABSORPTION_POINTS.remove(p.playerId());
                ABSORPTION_TIER.remove(p.playerId());
            } else {
                ABSORPTION_POINTS.put(p.playerId(), pts);
                ABSORPTION_TIER.put(p.playerId(), tier);
            }
            return;
        }
        if (p.skillType() == KiritoSkillVfxPayload.SKILL_WING_FLIGHT_SYNC) {
            boolean active = (p.hitIndex() != 0) && (p.yawDeg() > 0.5F);
            if (!active) {
                WING_FLIGHT_UNTIL.remove(p.playerId());
                WING_FLIGHT_TIER.remove(p.playerId());
            } else {
                long remTicks = Math.max(1L, Math.round(p.yawDeg()));
                WING_FLIGHT_UNTIL.put(p.playerId(), currentTick + remTicks);
                WING_FLIGHT_TIER.put(p.playerId(), Mth.clamp(p.rightStyle() & 0xFF, 0, 3));
            }
            return;
        }
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }

        int hit = p.hitIndex() & 0xFF;
        double x = p.x(), y = p.y(), z = p.z();

        switch (p.skillType()) {
            case KiritoSkillVfxPayload.SKILL_DIAMOND_WAVES -> {
                float waveScale = Mth.clamp(hit / 100.0F, 0.90F, 1.50F);
                DIAMOND_WAVES.add(new DiamondWaveBurst(x, y, z, p.yawDeg(), waveScale,
                        p.rightStyle(), p.leftStyle(), currentTick, 15.0F));
            }
            case KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE -> handleSkillDomain(p, hit, x, y, z, currentTick);
            case KiritoSkillVfxPayload.SKILL_INCARNATION_WAVE -> WAVES.add(new IncarnationWave(
                    x, y, z, p.yawDeg(), p.pitchDeg(), 4.5F, p.rightStyle(), currentTick, 7.5F));
            case KiritoSkillVfxPayload.SKILL_VORPAL_STRIKE -> {
                float dashLen = Mth.clamp(hit / 10.0F, 2.5F, 7.8F);
                NS_VORPALS.add(new NightSkySkillRenderer.VorpalStrikeEffect(x, y, z, p.yawDeg(), dashLen, currentTick, 14.0F));
            }
            case KiritoSkillVfxPayload.SKILL_DRAIN_STREAM -> {
                float seed = (float) ((x * 1.7 + z * 2.3) % 6.283);
                float targetH = (p.pitchDeg() > 0.35F) ? p.pitchDeg() : 1.75F;
                double cx = x, cy = y, cz = z;
                if (level != null) {
                    Entity caster = level.getEntity(p.playerId());
                    if (caster != null) {
                        cx = caster.getX();
                        cy = caster.getY();
                        cz = caster.getZ();
                    }
                }
                // Rễ cổ thụ Gigas Cedar tròn trịa cuộn quấn thân mục tiêu + sợi tơ ánh sáng vàng kim xoắn về kiếm!
                NS_TARGET_ROOTS.add(new NightSkySkillRenderer.TargetRootWrap(x, y, z, targetH, seed, currentTick, 30.0F));
                int sc = NS_CONVERGENCE.size();
                float swirlSign = ((sc & 1) == 0) ? +1.0F : -1.0F;
                float targetBladeY = 0.30F + (sc % 5) * 0.13F;
                NS_CONVERGENCE.add(new NightSkySkillRenderer.GoldenConvergenceStream(
                        p.playerId(), cx, cy, cz, x, y + targetH * 0.56, z,
                        swirlSign, 1.85F + (sc % 4) * 0.34F, 1.25F + (sc % 5) * 0.36F,
                        (sc % 5) * 1.05F, targetBladeY, currentTick, 24.0F));
            }
            case KiritoSkillVfxPayload.SKILL_ICE_ROSE_TARGET -> {
                // Tìm tâm vòng ấn (vị trí người chơi) để nhánh dây leo bò từ tâm tới đúng mục tiêu & gắn hoa hồng chuẩn kích thước 0.55–0.85b lên thân địch!
                double ox = x, oy = y, oz = z;
                if (level != null) {
                    Entity caster = level.getEntity(p.playerId());
                    if (caster != null) {
                        ox = caster.getX();
                        oy = caster.getY();
                        oz = caster.getZ();
                    }
                }
                float outYaw = (float) Math.atan2(z - oz, x - ox);
                float chestY = Mth.clamp((p.pitchDeg() > 0.25F) ? p.pitchDeg() : 0.85F, 0.35F, 1.20F);
                float roseScale = 0.94F + (BR_ROSES.size() % 3) * 0.08F; // đường kính 0.66 - 0.78b (nằm chuẩn 0.55 - 0.85b!)
                BR_ROSES.add(new BlueRoseSkillRenderer.BlueRoseBloomNode(
                        ox, oy, oz, x, y, z, outYaw, (18.0F + (BR_ROSES.size() % 4) * 4.5F) * Mth.DEG_TO_RAD,
                        roseScale, chestY, true, currentTick, Math.max(30.0F, hit + 2.0F)));
            }
            case KiritoSkillVfxPayload.SKILL_SONIC_LEAP -> handleSonicLeap(p, hit, x, y, z, currentTick);
            case KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR -> handleDoubleCircular(p, hit, x, y, z, currentTick);
            case KiritoSkillVfxPayload.SKILL_STARBURST_STREAM -> handleStarburstStream(p, hit, x, y, z, currentTick);
            case KiritoSkillVfxPayload.SKILL_PARRY_FLASH -> {
                PARRY_SIGIL_FLASH_START.put(p.playerId(), currentTick);
                DB_PARRY_FLASHES.add(
                        new DualBladeSkillRenderer.ParryClashFlash(x, y, z, p.yawDeg(), currentTick, 10.0F));
            }
            case KiritoSkillVfxPayload.SKILL_THE_ECLIPSE -> handleTheEclipse(p, hit, x, y, z, currentTick);
            case KiritoSkillVfxPayload.SKILL_DUAL_COMBO -> handleDualComboRibbon(p, hit, x, y, z, currentTick);
            case KiritoSkillVfxPayload.SKILL_SOLO_SLASH -> handleSoloSlashRibbon(p, hit, x, y, z, currentTick);
            default -> {}
        }
    }

    private static void handleSonicLeap(KiritoSkillVfxPayload p, int hit,
                                        double x, double y, double z, long currentTick) {
        float leapDist = Mth.clamp(hit / 10.0F, 2.5F, 7.2F);
        BR_SONIC_LEAPS.add(new BlueRoseSkillRenderer.SonicLeapEffect(x, y, z, p.yawDeg(), leapDist, currentTick, 18.0F));
        // rollDeg = -42°: chéo chuẩn từ Trên-Phải (-X,+Y) bổ xuống Dưới-Trái (+X,-Y)!
        RIBBONS.add(new SlashRibbon(p.playerId(), x, y + 0.56, z, p.yawDeg(), 14.0F,
                -115.0F, +115.0F, -42.0F, 3.70F, 1.10F, 0.0F, 1.00F, 0.70F,
                KiritoSkillVfxPayload.STYLE_BLUE_ROSE, currentTick + 0.85, 11.5F, 0.36F, false));
    }

    private static void handleDoubleCircular(KiritoSkillVfxPayload p, int hit,
                                             double x, double y, double z, long currentTick) {
        // Đồng bộ góc gốc theo hướng nhìn người chơi & 2 lưỡi xoay CÙNG CHIỀU lệch nhau 180° khớp động tác xoay 360°!
        if (hit == 1) {
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, p.yawDeg(), true, currentTick, 5.0F));
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, p.yawDeg(), false, currentTick, 4.8F));
        } else {
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, p.yawDeg(), true, currentTick, 4.2F));
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, p.yawDeg(), false, currentTick, 4.2F));
        }
    }

    private static void handleSkillDomain(KiritoSkillVfxPayload p, int subType,
                                          double x, double y, double z, long currentTick) {
        switch (subType) {
            case KiritoSkillVfxPayload.CIRCLE_NIGHT_SKY_EXPANSION -> {
                double groundY = y - 0.05;
                // 1. Thu thập mục tiêu trong vùng 6.0b và tự động ghép CHÍNH XÁC tối đa 4 nhánh gần nhất trong 12 rễ cổ thụ để uốn cuộn quanh thân địch!
                double[] tX = new double[8];
                double[] tY = new double[8];
                double[] tZ = new double[8];
                float[]  tH = new float[8];
                int tCount = 0;
                for (int i = 0; i < NS_TARGET_ROOTS.size() && tCount < 8; i++) {
                    NightSkySkillRenderer.TargetRootWrap tr = NS_TARGET_ROOTS.get(i);
                    if (Math.abs(currentTick - tr.startTick) <= 1L) {
                        double dx = tr.x - x, dz = tr.z - z;
                        if (dx * dx + dz * dz <= 42.25) {
                            tX[tCount] = tr.x;
                            tY[tCount] = tr.y;
                            tZ[tCount] = tr.z;
                            tH[tCount] = tr.targetHeight;
                            tCount++;
                        }
                    }
                }
                int[] rootTargets = new int[GIGAS_ROOT_COUNT];
                java.util.Arrays.fill(rootTargets, -1);
                if (tCount > 0) {
                    int maxBindRoots = 4;
                    for (int slot = 0; slot < maxBindRoots; slot++) {
                        int ti = slot % tCount;
                        float tAng = (float) Math.atan2(tZ[ti] - z, tX[ti] - x);
                        int bestR = -1;
                        float bestDiff = Float.MAX_VALUE;
                        for (int r = 0; r < GIGAS_ROOT_COUNT; r++) {
                            if (rootTargets[r] != -1) continue;
                            float diff = Math.abs(Mth.wrapDegrees((GIGAS_ROOT_ANG[r] - tAng) * Mth.RAD_TO_DEG));
                            if (diff < bestDiff) {
                                bestDiff = diff;
                                bestR = r;
                            }
                        }
                        if (bestR != -1) {
                            rootTargets[bestR] = ti;
                        }
                    }
                }

                // 2. Ấn ký Sacred Arts tím-đen + Starry Obsidian Domain (#050110 alpha 0.30->0 + 48 đốm ký ức Y:0.2->3.5b)
                //    + 12 rễ cổ thụ Gigas Cedar vươn vòm (#05000A, viền #4A148C, Y:0.0->3.4b) + Cột xoáy trung tâm!
                NS_DOMAINS.add(new NightSkySkillRenderer.ExpansionDomain(
                        p.playerId(), x, groundY, z, p.yawDeg(), 6.0F, currentTick, 32.0F,
                        tCount, tX, tY, tZ, tH, rootTargets));

                // 3. Đảm bảo CHÍNH XÁC 28 sợi tơ ánh sáng vàng kim thanh mảnh (0.045b -> 0.008b)
                //    độ cong & độ cao tự nhiên ngẫu nhiên xuất phát từ rìa vòng ấn & mục tiêu uốn xoắn thẳng vào lưỡi Night Sky Sword!
                int enemyStreams = 0;
                for (int i = 0; i < NS_CONVERGENCE.size(); i++) {
                    NightSkySkillRenderer.GoldenConvergenceStream gs = NS_CONVERGENCE.get(i);
                    if (gs.playerId == p.playerId() && Math.abs(currentTick - gs.startTick) <= 1L) {
                        enemyStreams++;
                    }
                }
                int rimStreams = Math.max(0, 28 - enemyStreams);
                for (int i = 0; i < rimStreams; i++) {
                    // Phân bố góc vàng tự nhiên (KHÔNG tỏa đều cứng như nan hoa chân nhện!)
                    float a = (i * 2.3999632F + 0.37F) % Mth.TWO_PI;
                    double startRad = 4.55 + ((i * 7) % 11) * 0.135; // 4.55 -> 5.90b
                    double rx = x + Mth.cos(a) * startRad;
                    double rz = z + Mth.sin(a) * startRad;
                    double ry = groundY + 0.18 + ((i * 5) % 9) * 0.145; // 0.18 -> 1.34b
                    float swirlSign = (((i * 3 + (i / 4)) & 1) == 0) ? +1.0F : -1.0F;
                    float swirlRad = 1.35F + ((i * 11) % 13) * 0.155F; // 1.35 -> 3.21b
                    float peakY = 0.85F + ((i * 7) % 12) * 0.182F;     // 0.85 -> 2.85b
                    float delay = ((i * 5) % 9) * 0.58F;               // 0.0 -> 4.64t lệch nhịp mềm
                    float targetBladeY = 0.24F + ((i * 3) % 7) * 0.105F; // Hội tụ dọc thân lưỡi kiếm cắm (0.24..0.87b)!
                    NS_CONVERGENCE.add(new NightSkySkillRenderer.GoldenConvergenceStream(
                            p.playerId(), x, groundY, z, rx, ry, rz,
                            swirlSign, swirlRad, peakY, delay, targetBladeY, currentTick, 24.0F));
                }
            }
            case KiritoSkillVfxPayload.CIRCLE_BLUE_ROSE_BLOOM -> {
                double groundY = y - 0.05;
                // Ấn ký Sacred Arts xanh băng mở rộng R = 10.5b + mặt băng sương mờ + 18 dây leo gai
                // + 42 bông hồng băng nở dày dọc các nhánh dây leo + 9 cụm trụ pha lê rìa ngoài (kèm dây leo & 3–4 hoa hồng/trụ)
                // + sương băng là là mặt đất, 48 đốm sáng & 56 cánh hoa hồng xanh bay xoáy lên!
                BR_DOMAINS.add(new BlueRoseSkillRenderer.IceDomain(x, groundY, z, 10.5F, currentTick, 34.0F));
            }
            case KiritoSkillVfxPayload.CIRCLE_BLUE_ROSE_SHATTER -> {
                // Nổ vỡ băng mở rộng khớp vòng ấn 10.5b (cao 0.65b, alpha 0.55->0) + 48 mảnh pha lê hình thoi!
                BR_SHATTERS.add(new BlueRoseSkillRenderer.IceShatterWave(x, y - 0.08, z, 11.0F, currentTick, 18.0F));
            }
            case KiritoSkillVfxPayload.CIRCLE_STARBURST_BACK -> {
                // 1 vòng ấn Sacred Arts nhị nguyên mỏng sau lưng khi khởi ấn (khớp 18t Starburst / 22t Eclipse)!
                DB_BACK_SIGILS.add(new DualBladeSkillRenderer.DualBackSigil(
                        p.playerId(), x, y, z, p.yawDeg(), 2.95F, currentTick, 20.0F));
            }
            case KiritoSkillVfxPayload.CIRCLE_ECLIPSE_HALO -> {
                // Vòng hào quang Nhật Thực thanh gọn khớp 22 ticks The Eclipse!
                DB_ECLIPSE_HALOS.add(new DualBladeSkillRenderer.EclipseHalo(
                        p.playerId(), x, y, z, p.yawDeg(), 3.05F, currentTick, 22.0F));
            }
            case KiritoSkillVfxPayload.CIRCLE_ICE_RESONANCE_BURST -> {
                BR_SHATTERS.add(new BlueRoseSkillRenderer.IceShatterWave(x, y, z, 2.75F, currentTick, 12.0F));
            }
            default -> {}
        }
    }

    private static double resolveSubTickStagger(int playerId, long currentTick) {
        if (playerId == lastFlurryPlayerId && currentTick == lastFlurryTick) {
            sameTickFlurryCount++;
        } else {
            lastFlurryPlayerId = playerId;
            lastFlurryTick = currentTick;
            sameTickFlurryCount = 0;
        }
        return currentTick + Math.min(0.60, sameTickFlurryCount * 0.45);
    }

    private static void handleStarburstStream(KiritoSkillVfxPayload p, int hit,
                                              double fx, double fy, double fz, long currentTick) {
        // Gom 100% vào DualBladeSkillRenderer (tối đa 2 draw call: 1 Translucent + 1 Additive Core, 0 RIBBONS/0 pushPose)!
        if (hit == 16) {
            // Lóe sáng lồng vết chém trong đúng 2 ticks rồi tan biến sạch (0 mảnh vỡ 3D nặng GPU!)
            for (int i = 0; i < DB_CAGE_ARCS.size(); i++) {
                DualBladeSkillRenderer.SphericalCageArc s = DB_CAGE_ARCS.get(i);
                if (s.playerId == p.playerId() && s.shatterTick < 0.0) {
                    s.shatterTick = currentTick;
                }
            }
            DB_X_WAVES.add(new DualBladeSkillRenderer.StarburstXWave(
                    fx, fy, fz, p.yawDeg(), p.pitchDeg(), 4.20F, 5.20F, false, currentTick, 5.0F));
            return;
        }

        double subTickStart = resolveSubTickStagger(p.playerId(), currentTick);
        boolean isNightSky = (hit % 2 == 1);
        int idx = (hit - 1) % CAGE_YAWS.length;
        float sphereR = 2.15F + (hit % 3) * 0.24F;
        // Lưỡi cung kiếm khí sắc mảnh 0.22b thuôn nhọn 2 đầu, alpha 0.65 tan sạch trong đúng 4 ticks!
        DB_CAGE_ARCS.add(new DualBladeSkillRenderer.SphericalCageArc(
                p.playerId(), fx, fy, fz,
                p.yawDeg() + CAGE_YAWS[idx], CAGE_PITCHES[idx], CAGE_ROLLS[idx], sphereR,
                isNightSky, subTickStart, 4.0F));
    }

    private static void handleTheEclipse(KiritoSkillVfxPayload p, int hit,
                                         double fx, double fy, double fz, long currentTick) {
        // Gom 100% vào DualBladeSkillRenderer (tối đa 2 draw call: 1 Translucent + 1 Additive Core, 0 RIBBONS/0 pushPose)!
        if (hit == 27) {
            for (int i = 0; i < DB_CAGE_ARCS.size(); i++) {
                DualBladeSkillRenderer.SphericalCageArc s = DB_CAGE_ARCS.get(i);
                if (s.playerId == p.playerId() && s.shatterTick < 0.0) {
                    s.shatterTick = currentTick;
                }
            }
            for (int i = 0; i < DB_ECLIPSE_HALOS.size(); i++) {
                DualBladeSkillRenderer.EclipseHalo h = DB_ECLIPSE_HALOS.get(i);
                if (h.playerId == p.playerId() && h.shatterTick < 0L) {
                    h.shatterTick = currentTick;
                }
            }
            DB_X_WAVES.add(new DualBladeSkillRenderer.StarburstXWave(
                    fx, fy, fz, p.yawDeg(), p.pitchDeg(), 4.65F, 5.80F, true, currentTick, 5.5F));
            return;
        }

        double subTickStart = resolveSubTickStagger(p.playerId(), currentTick);
        boolean isNightSky = (hit % 2 == 1);
        int idx = (hit - 1) % CAGE_YAWS.length;
        float extraYaw = (hit > 16) ? 28.0F : 0.0F;
        float sphereR = 2.25F + (hit % 4) * 0.22F;
        DB_CAGE_ARCS.add(new DualBladeSkillRenderer.SphericalCageArc(
                p.playerId(), fx, fy, fz,
                p.yawDeg() + CAGE_YAWS[idx] + extraYaw, CAGE_PITCHES[idx] * (hit > 16 ? -1.0F : 1.0F),
                CAGE_ROLLS[idx], sphereR, isNightSky, subTickStart, 4.0F));
    }

    /**
     * Đồng bộ 1:1 giữa quỹ đạo tay/kiếm (FPP & 3PP) và vệt chém 3D cho **10-Hit Song Kiếm Rose (`Night-Sky + Blue Rose`)**:
     * - Hệ tọa độ cục bộ sau `Axis.YP(-yaw)`: `+Z` = trước mặt, `-X` = PHẢI, `+X` = TRÁI, `+Y` = TRÊN.
     * - Với `Axis.ZP(rollDeg)`: `y' = x * sin(roll)` -> `roll < 0` đi chéo **Trên-Phải (-X,+Y) <-> Dưới-Trái (+X,-Y)**;
     *   `roll > 0` đi chéo **Trên-Trái (+X,+Y) <-> Dưới-Phải (-X,-Y)**.
     * - Độ trễ khởi phát `windupDelay` khớp đúng pha bung tốc `alpha = 0.22` của `SmoothAnimMath.animeSlashCurve`!
     */
    private static void handleDualComboRibbon(KiritoSkillVfxPayload p, int hit,
                                              double x, double y, double z, long currentTick) {
        switch (hit) {
            // Combo 1 (6.2t): Right Diagonal Cleave — Night-Sky snaps top-right (-114°) -> bottom-left (+114°), roll = -42°
            case 1 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -114.0F, +114.0F, -42.0F, 3.20F, 0.96F, 0.08F, 0.28F, 0.88F,
                    p.rightStyle(), currentTick + 0.55, 7.2F, 0.36F, true));
            // Combo 2 (6.2t): Left Rising Cross-Slash — Blue Rose sweeps low-left (+114°) diagonally up to upper-right (-114°), roll = +40°
            case 2 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +114.0F, -114.0F, +40.0F, 3.20F, 0.96F, 0.06F, 0.28F, 0.88F,
                    p.leftStyle(), currentTick + 0.55, 7.2F, 0.36F, true));
            // Combo 3 (6.6t): Double Horizontal Scissor Cross — Intersecting violet-black & frost-cyan X-cross ribbons at chest level!
            case 3 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -118.0F, +118.0F, -32.0F, 3.35F, 1.02F, 0.08F, 0.32F, 0.90F,
                        p.rightStyle(), currentTick + 0.60, 7.6F, 0.36F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +118.0F, -118.0F, +32.0F, 3.35F, 1.02F, 0.08F, 0.32F, 0.90F,
                        p.leftStyle(), currentTick + 0.60, 7.6F, 0.36F, true));
            }
            // Combo 4 (6.8t): Reverse-Grip Twin Uppercut — Twin upward launch crescent arcs!
            case 4 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +108.0F, -108.0F, -68.0F, 3.30F, 0.98F, 0.16F, 0.30F, 0.90F,
                        p.rightStyle(), currentTick + 0.60, 7.6F, 0.36F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -108.0F, +108.0F, +68.0F, 3.30F, 0.98F, 0.16F, 0.30F, 0.90F,
                        p.leftStyle(), currentTick + 0.60, 7.6F, 0.36F, true));
            }
            // Combo 5 (7.8t): 360° Whirlwind Finisher — Full circular dual-element slash wave!
            case 5 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -185.0F, +185.0F, -6.0F, 3.85F, 1.06F, 0.02F, 0.0F, 0.92F,
                        p.rightStyle(), currentTick + 0.70, 8.8F, 0.48F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -185.0F, +185.0F, +6.0F, 4.10F, 1.00F, 0.14F, 0.0F, 0.90F,
                        p.leftStyle(), currentTick + 0.70, 8.8F, 0.48F, true));
            }
            // Hit 6 (5.8t): Shadow Arc — Tay Phải xoay hông chém vòng cung rộng ngang vai Phải (-136°) -> Trái (+136°), roll = -6°
            case 6 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -138.0F, +138.0F, -6.0F, 3.55F, 0.98F, 0.04F, 0.26F, 0.88F,
                    p.rightStyle(), currentTick + 0.55, 7.4F, 0.38F, true));
            // Hit 7 (6.0t): Glacial Uppercut — Tay Trái hất mạnh Dưới-Phải (-98°) -> Trên-Trái (+98°), roll = +70°!
            case 7 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -102.0F, +102.0F, +70.0F, 3.18F, 0.96F, 0.18F, 0.28F, 0.88F,
                    p.leftStyle(), currentTick + 0.60, 7.2F, 0.36F, true));
            // Hit 8 (7.2t): Dual Whirlwind — Xoay thân 360° (Phải -> Trước -> Trái) quét 2 vòng đồng bộ!
            case 8 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -185.0F, +185.0F, -6.0F, 3.65F, 0.98F, 0.00F, 0.0F, 0.88F,
                        p.rightStyle(), currentTick + 0.70, 8.2F, 0.46F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -185.0F, +185.0F, +6.0F, 3.90F, 0.92F, 0.14F, 0.0F, 0.86F,
                        p.leftStyle(), currentTick + 0.70, 8.2F, 0.46F, true));
            }
            // Hit 9 (6.2t): Twin Parallel Thrust — 2 Kiếm đâm song song thẳng về tâm ngắm!
            case 9 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -42.0F, +42.0F, -14.0F, 3.70F, 0.74F, 0.08F, 0.90F, 0.88F,
                        p.rightStyle(), currentTick + 0.60, 7.4F, 0.34F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +42.0F, -42.0F, +14.0F, 3.70F, 0.74F, -0.02F, 0.90F, 0.88F,
                        p.leftStyle(), currentTick + 0.60, 7.4F, 0.34F, true));
            }
            // Hit 10 (8.8t): Eclipse Finisher — Sau pha nhảy lấy đà, 2 Kiếm bổ chéo chữ X khổng lồ từ trên xuống!
            case 10 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -136.0F, +136.0F, -44.0F, 4.25F, 1.16F, 0.12F, 0.44F, 0.92F,
                        p.rightStyle(), currentTick + 1.40, 8.8F, 0.34F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +136.0F, -136.0F, +44.0F, 4.25F, 1.16F, 0.12F, 0.44F, 0.92F,
                        p.leftStyle(), currentTick + 1.40, 8.8F, 0.34F, true));
            }
            default -> {}
        }
    }

    private static void handleSoloSlashRibbon(KiritoSkillVfxPayload p, int hit,
                                              double x, double y, double z, long currentTick) {
        boolean isBlueRose = (p.rightStyle() == KiritoSkillVfxPayload.STYLE_BLUE_ROSE);
        if (!isBlueRose) {
            // Night Sky Sword Solo 5-Hit (Tím đậm ánh sao #5A16A8 viền tím sáng #D896FF — đồng bộ 1:1 hướng & nổi bật rõ!)
            switch (hit) {
                case 1 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -108.0F, +108.0F, -44.0F, 3.05F, 0.92F, 0.06F, 0.26F, 0.86F,
                        p.rightStyle(), currentTick + 0.55, 7.0F, 0.36F, true));
                case 2 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +114.0F, -114.0F, +4.0F, 3.15F, 0.94F, 0.04F, 0.26F, 0.86F,
                        p.rightStyle(), currentTick + 0.55, 7.0F, 0.36F, true));
                case 3 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -110.0F, +110.0F, -88.0F, 3.25F, 0.96F, 0.14F, 0.28F, 0.88F,
                        p.rightStyle(), currentTick + 0.60, 7.4F, 0.36F, true));
                case 4 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -42.0F, +42.0F, -6.0F, 3.65F, 0.74F, 0.04F, 0.86F, 0.88F,
                        p.rightStyle(), currentTick + 0.65, 7.4F, 0.34F, true));
                case 5 -> {
                    // Savage Fulcrum (8.2t): Nhịp 1 hất Dưới-Trái -> Trên-Phải | Nhịp 2 bổ Trên-Phải -> Dưới-Trái!
                    RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                            +118.0F, -118.0F, -44.0F, 3.65F, 1.00F, 0.08F, 0.36F, 0.88F,
                            p.rightStyle(), currentTick + 0.60, 7.6F, 0.34F, true));
                    RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                            -118.0F, +118.0F, -44.0F, 3.78F, 1.06F, 0.08F, 0.42F, 0.92F,
                            p.rightStyle(), currentTick + 3.20, 8.2F, 0.34F, true));
                }
                default -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -108.0F, +108.0F, -34.0F, 3.15F, 0.92F, 0.06F, 0.26F, 0.86F,
                        p.rightStyle(), currentTick + 0.55, 7.0F, 0.36F, true));
            }
            return;
        }

        // Blue Rose Sword Solo 5-Hit (Xanh băng #00E5FF viền trắng #FFFFFF — sắc nét nổi bật ở mọi góc nhìn!)
        switch (hit) {
            case 1 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -106.0F, +106.0F, -40.0F, 3.02F, 0.90F, 0.06F, 0.24F, 0.86F,
                    p.rightStyle(), currentTick + 0.55, 7.0F, 0.36F, true));
            case 2 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +112.0F, -112.0F, +6.0F, 3.10F, 0.92F, 0.04F, 0.26F, 0.86F,
                    p.rightStyle(), currentTick + 0.55, 7.0F, 0.36F, true));
            case 3 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +108.0F, -108.0F, -46.0F, 3.18F, 0.94F, 0.14F, 0.26F, 0.88F,
                    p.rightStyle(), currentTick + 0.60, 7.4F, 0.36F, true));
            case 4 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -154.0F, +154.0F, -4.0F, 3.65F, 0.98F, 0.04F, 0.18F, 0.88F,
                    p.rightStyle(), currentTick + 0.65, 7.8F, 0.44F, true));
            case 5 -> {
                // Glacial Pierce (8.2t): Đâm xoáy băng thẳng tới + tia kiếm khí mảnh đồng bộ đúng nhịp đâm!
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -44.0F, +44.0F, -14.0F, 3.70F, 0.74F, 0.05F, 0.88F, 0.90F,
                        p.rightStyle(), currentTick + 0.85, 7.8F, 0.34F, true));
                WAVES.add(new IncarnationWave(x, y, z, p.yawDeg(), p.pitchDeg(), 4.4F, p.rightStyle(), currentTick + 0.85, 7.5F));
            }
            default -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -106.0F, +106.0F, -32.0F, 3.10F, 0.90F, 0.06F, 0.24F, 0.86F,
                    p.rightStyle(), currentTick + 0.55, 7.0F, 0.36F, true));
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // MAIN WORLD RENDER ENTRY (3 CLEAN SINGLE-BATCH PASSES, ZERO ALLOCATIONS)
    // ═════════════════════════════════════════════════════════════════════════

    public static void renderWorld(WorldRenderContext context, long currentTick) {
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        boolean hasCrossBlock = DualBladeSkillRenderer.anyPlayerCrossBlocking(partialTick);
        if (!hasCrossBlock && RIBBONS.isEmpty() && WAVES.isEmpty() && DIAMOND_WAVES.isEmpty()
                && NS_DOMAINS.isEmpty() && NS_TARGET_ROOTS.isEmpty() && NS_CONVERGENCE.isEmpty() && NS_VORPALS.isEmpty()
                && BR_DOMAINS.isEmpty() && BR_ROSES.isEmpty() && BR_SHATTERS.isEmpty() && BR_SONIC_LEAPS.isEmpty()
                && DB_BACK_SIGILS.isEmpty() && DB_VORTICES.isEmpty() && DB_CAGE_ARCS.isEmpty() && DB_X_WAVES.isEmpty()
                && DB_PARRY_FLASHES.isEmpty() && DB_ECLIPSE_HALOS.isEmpty()) {
            return;
        }
        double now = SmoothAnimMath.exactTime(currentTick, partialTick);
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        Camera camera = context.camera();
        if (poseStack == null || consumers == null || camera == null) {
            return;
        }
        Vec3 camPos = camera.getPosition();

        pruneExpired(now);

        boolean hasNightSky = !NS_DOMAINS.isEmpty() || !NS_TARGET_ROOTS.isEmpty()
                || !NS_CONVERGENCE.isEmpty() || !NS_VORPALS.isEmpty();
        boolean hasBlueRose = !BR_DOMAINS.isEmpty() || !BR_ROSES.isEmpty()
                || !BR_SHATTERS.isEmpty() || !BR_SONIC_LEAPS.isEmpty();
        boolean hasDual = hasCrossBlock || !DB_BACK_SIGILS.isEmpty() || !DB_VORTICES.isEmpty()
                || !DB_CAGE_ARCS.isEmpty() || !DB_X_WAVES.isEmpty()
                || !DB_PARRY_FLASHES.isEmpty() || !DB_ECLIPSE_HALOS.isEmpty();

        Matrix4f viewMat = poseStack.last().pose();

        // PASS 1: Single-Batch SOLID_3D (`entityTranslucentEmissive`, NO_CULL, depth-write OFF)
        if (hasNightSky || hasBlueRose || hasDual || !DIAMOND_WAVES.isEmpty()) {
            VertexConsumer solidVc = consumers.getBuffer(KiritoRenderTypes.SOLID_3D);
            if (hasNightSky) {
                NightSkySkillRenderer.renderSolidBatch(viewMat, solidVc, camera, camPos, now, partialTick,
                        NS_DOMAINS, NS_TARGET_ROOTS, NS_CONVERGENCE, NS_VORPALS);
            }
            if (hasBlueRose) {
                BlueRoseSkillRenderer.renderSolidBatch(viewMat, solidVc, camera, camPos, now,
                        BR_DOMAINS, BR_ROSES, BR_SHATTERS, BR_SONIC_LEAPS);
            }
            if (hasDual) {
                DualBladeSkillRenderer.renderSolidBatch(viewMat, solidVc, camera, camPos, now, partialTick,
                        DB_BACK_SIGILS, DB_VORTICES, DB_CAGE_ARCS, DB_X_WAVES, DB_PARRY_FLASHES, DB_ECLIPSE_HALOS);
            }
            if (!DIAMOND_WAVES.isEmpty()) {
                renderDiamondWaves(viewMat, solidVc, camera, camPos, now, false);
            }
        }

        // PASS 2: Single-Batch GLOW_ADD (nhẹ nhàng, KHÔNG gây lóa mù màn hình khi nổ băng!)
        boolean hasDualGlow = !DB_VORTICES.isEmpty() || !DB_CAGE_ARCS.isEmpty() || !DB_X_WAVES.isEmpty()
                || !DB_PARRY_FLASHES.isEmpty() || !DB_ECLIPSE_HALOS.isEmpty()
                || (hasCrossBlock && !PARRY_SIGIL_FLASH_START.isEmpty());
        boolean hasGlow = !NS_DOMAINS.isEmpty() || !NS_CONVERGENCE.isEmpty() || !NS_VORPALS.isEmpty()
                || !BR_SONIC_LEAPS.isEmpty() || !DIAMOND_WAVES.isEmpty() || !RIBBONS.isEmpty() || hasDualGlow;
        if (hasGlow) {
            VertexConsumer glowVc = consumers.getBuffer(KiritoRenderTypes.GLOW_ADD);
            if (!NS_DOMAINS.isEmpty() || !NS_CONVERGENCE.isEmpty() || !NS_VORPALS.isEmpty()) {
                NightSkySkillRenderer.renderGlowBatch(viewMat, glowVc, camera, camPos, now, partialTick,
                        NS_DOMAINS, NS_CONVERGENCE, NS_VORPALS);
            }
            if (!BR_SONIC_LEAPS.isEmpty()) {
                BlueRoseSkillRenderer.renderGlowBatch(viewMat, glowVc, camera, camPos, now, BR_SONIC_LEAPS);
            }
            if (hasDualGlow) {
                DualBladeSkillRenderer.renderGlowBatch(viewMat, glowVc, camera, camPos, now, partialTick,
                        DB_VORTICES, DB_CAGE_ARCS, DB_X_WAVES, DB_PARRY_FLASHES, DB_ECLIPSE_HALOS);
            }
            if (!DIAMOND_WAVES.isEmpty()) {
                renderDiamondWaves(viewMat, glowVc, camera, camPos, now, true);
            }
            if (!RIBBONS.isEmpty()) {
                renderRibbonGlowRims(poseStack, glowVc, camera, camPos, now, partialTick);
            }
        }

        // PASS 3: Slash Ribbons & Incarnation Waves
        if (!RIBBONS.isEmpty() || !WAVES.isEmpty()) {
            VertexConsumer vc = consumers.getBuffer(KiritoRenderTypes.SLASH_RIBBON);
            if (!RIBBONS.isEmpty()) renderRibbons(poseStack, vc, camera, camPos, now, partialTick);
            if (!WAVES.isEmpty()) renderIncarnationWaves(poseStack, vc, camera, camPos, now);
        }
    }

    private static void pruneExpired(double now) {
        for (int i = RIBBONS.size() - 1; i >= 0; i--) if ((now - RIBBONS.get(i).startTick) >= RIBBONS.get(i).durationTicks) RIBBONS.remove(i);
        for (int i = WAVES.size() - 1; i >= 0; i--) if ((now - WAVES.get(i).startTick) >= WAVES.get(i).durationTicks) WAVES.remove(i);
        for (int i = DIAMOND_WAVES.size() - 1; i >= 0; i--) if ((now - DIAMOND_WAVES.get(i).startTick) >= DIAMOND_WAVES.get(i).durationTicks) DIAMOND_WAVES.remove(i);

        for (int i = NS_DOMAINS.size() - 1; i >= 0; i--) if ((now - NS_DOMAINS.get(i).startTick) >= NS_DOMAINS.get(i).durationTicks) NS_DOMAINS.remove(i);
        for (int i = NS_TARGET_ROOTS.size() - 1; i >= 0; i--) if ((now - NS_TARGET_ROOTS.get(i).startTick) >= NS_TARGET_ROOTS.get(i).durationTicks) NS_TARGET_ROOTS.remove(i);
        for (int i = NS_CONVERGENCE.size() - 1; i >= 0; i--) if ((now - NS_CONVERGENCE.get(i).startTick) >= (NS_CONVERGENCE.get(i).durationTicks + NS_CONVERGENCE.get(i).delayTicks)) NS_CONVERGENCE.remove(i);
        for (int i = NS_VORPALS.size() - 1; i >= 0; i--) if ((now - NS_VORPALS.get(i).startTick) >= NS_VORPALS.get(i).durationTicks) NS_VORPALS.remove(i);

        for (int i = BR_DOMAINS.size() - 1; i >= 0; i--) if ((now - BR_DOMAINS.get(i).startTick) >= BR_DOMAINS.get(i).durationTicks) BR_DOMAINS.remove(i);
        for (int i = BR_ROSES.size() - 1; i >= 0; i--) if ((now - BR_ROSES.get(i).startTick) >= BR_ROSES.get(i).durationTicks) BR_ROSES.remove(i);
        for (int i = BR_SHATTERS.size() - 1; i >= 0; i--) if ((now - BR_SHATTERS.get(i).startTick) >= BR_SHATTERS.get(i).durationTicks) BR_SHATTERS.remove(i);
        for (int i = BR_SONIC_LEAPS.size() - 1; i >= 0; i--) if ((now - BR_SONIC_LEAPS.get(i).startTick) >= BR_SONIC_LEAPS.get(i).durationTicks) BR_SONIC_LEAPS.remove(i);

        for (int i = DB_BACK_SIGILS.size() - 1; i >= 0; i--) if ((now - DB_BACK_SIGILS.get(i).startTick) >= DB_BACK_SIGILS.get(i).durationTicks) DB_BACK_SIGILS.remove(i);
        for (int i = DB_VORTICES.size() - 1; i >= 0; i--) if ((now - DB_VORTICES.get(i).startTick) >= DB_VORTICES.get(i).durationTicks) DB_VORTICES.remove(i);
        for (int i = DB_X_WAVES.size() - 1; i >= 0; i--) if ((now - DB_X_WAVES.get(i).startTick) >= DB_X_WAVES.get(i).durationTicks) DB_X_WAVES.remove(i);
        for (int i = DB_PARRY_FLASHES.size() - 1; i >= 0; i--) if ((now - DB_PARRY_FLASHES.get(i).startTick) >= DB_PARRY_FLASHES.get(i).durationTicks) DB_PARRY_FLASHES.remove(i);
        PARRY_SIGIL_FLASH_START.values().removeIf(st -> (now - st) >= PARRY_SIGIL_FLASH_DURATION_TICKS);
        for (int i = DB_ECLIPSE_HALOS.size() - 1; i >= 0; i--) {
            DualBladeSkillRenderer.EclipseHalo h = DB_ECLIPSE_HALOS.get(i);
            boolean done = (h.shatterTick >= 0L) ? ((now - h.shatterTick) >= 2.0) : ((now - h.startTick) >= h.durationTicks);
            if (done) DB_ECLIPSE_HALOS.remove(i);
        }
        for (int i = DB_CAGE_ARCS.size() - 1; i >= 0; i--) {
            DualBladeSkillRenderer.SphericalCageArc s = DB_CAGE_ARCS.get(i);
            boolean done = (s.shatterTick >= 0.0) ? ((now - s.shatterTick) >= 2.0) : ((now - s.startTick) >= s.maxLifetimeTicks);
            if (done) DB_CAGE_ARCS.remove(i);
        }
    }

    /**
     * Render **4 Sóng Chém Kim Cương Bao Quanh** tỏa ra 4 phía từ `night_sky_blade` (phóng to `+25%` ở Tier 3 Max Absorption!).
     */
    private static void renderDiamondWaves(Matrix4f mat, VertexConsumer vc, Camera camera,
                                           Vec3 camPos, double now, boolean glowPass) {
        for (int idx = 0; idx < DIAMOND_WAVES.size(); idx++) {
            DiamondWaveBurst dw = DIAMOND_WAVES.get(idx);
            float age = Mth.clamp((float) ((now - dw.startTick) / dw.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.14F, 0.56F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, dw.cx, dw.cy, dw.cz, 6.8 * dw.scale, MAX_VFX_DIST)) continue;

            float ease = SmoothAnimMath.easeOutExpo(age);
            float dist = (0.85F + 4.85F * ease) * dw.scale;
            float halfW = (1.30F + 0.42F * ease) * dw.scale;
            float halfL = (0.76F + 0.22F * (1.0F - age)) * dw.scale;
            float halfH = (0.44F + 0.14F * (1.0F - age)) * dw.scale;
            float cx = (float) (dw.cx - camPos.x);
            float cy = (float) (dw.cy - camPos.y);
            float cz = (float) (dw.cz - camPos.z);
            float baseYawRad = dw.yawDeg * Mth.DEG_TO_RAD;

            for (int w = 0; w < 4; w++) {
                float ang = baseYawRad + (w * Mth.HALF_PI) + (Mth.HALF_PI * 0.5F);
                float fx = -Mth.sin(ang);
                float fz = Mth.cos(ang);
                float rx = fz;
                float rz = -fx;

                boolean altIce = (dw.styleLeft == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) && ((w & 1) == 1);
                int[] innerRgb = altIce ? RGB_ICE_CYAN : RGB_STARLIGHT_DARK;
                int[] outerRgb = altIce ? RGB_SNOW_WHITE : RGB_STARLIGHT_BRIGHT;
                int alpha = Mth.clamp(Math.round((glowPass ? 168.0F : 212.0F) * fade), 0, 238);

                float mx = cx + fx * dist;
                float mz = cz + fz * dist;
                float tipX = mx + fx * halfL;
                float tipZ = mz + fz * halfL;
                float tailX = mx - fx * (halfL * 0.72F);
                float tailZ = mz - fz * (halfL * 0.72F);
                float leftX = mx - rx * halfW;
                float leftZ = mz - rz * halfW;
                float rightX = mx + rx * halfW;
                float rightZ = mz + rz * halfW;

                float yOff = glowPass ? 0.018F : 0.0F;
                float yTop = cy + halfH;
                float yBot = cy - halfH * 0.85F;
                if (!glowPass) {
                    // Cánh kim cương ngang rộng + sống cánh kim cương dựng đứng 3D -> luôn sắc nét rực rỡ ở cả F5 ngang tầm mắt!
                    addSolidGradQuad(vc, mat,
                            tailX, cy + yOff, tailZ,
                            leftX, cy + yOff + 0.08F, leftZ,
                            tipX,  cy + yOff - 0.06F, tipZ,
                            rightX, cy + yOff + 0.08F, rightZ,
                            innerRgb[0], innerRgb[1], innerRgb[2], alpha,
                            outerRgb[0], outerRgb[1], outerRgb[2], alpha);
                    addSolidGradQuad(vc, mat,
                            tailX, cy, tailZ,
                            mx, yTop, mz,
                            tipX, cy, tipZ,
                            mx, yBot, mz,
                            innerRgb[0], innerRgb[1], innerRgb[2], Mth.clamp(Math.round(alpha * 0.90F), 0, 220),
                            outerRgb[0], outerRgb[1], outerRgb[2], alpha);
                } else {
                    addBeamGradQuad(vc, mat,
                            tailX, cy + yOff, tailZ,
                            leftX, cy + yOff + 0.08F, leftZ,
                            tipX,  cy + yOff - 0.06F, tipZ,
                            rightX, cy + yOff + 0.08F, rightZ,
                            0.0F, 1.0F,
                            innerRgb[0], innerRgb[1], innerRgb[2], alpha,
                            outerRgb[0], outerRgb[1], outerRgb[2], alpha);
                    addBeamGradQuad(vc, mat,
                            tailX, cy, tailZ,
                            mx, yTop * 1.0F, mz,
                            tipX, cy, tipZ,
                            mx, yBot * 1.0F, mz,
                            0.0F, 1.0F,
                            innerRgb[0], innerRgb[1], innerRgb[2], Mth.clamp(Math.round(alpha * 0.86F), 0, 210),
                            outerRgb[0], outerRgb[1], outerRgb[2], alpha);
                }
            }
        }
    }

    /** Màu lõi trong của vệt chém (Night Sky: tím ánh sao đậm #5A16A8; Blue Rose: xanh băng #00E5FF). */
    private static int[] ribbonInnerRgb(byte style) {
        if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) return RGB_ICE_CYAN;
        return RGB_NIGHT_RIBBON_IN;
    }

    /** Màu viền lưỡi ngoài của vệt chém (Night Sky: tím sáng #D896FF; Blue Rose: trắng băng #FFFFFF). */
    private static int[] ribbonOuterRgb(byte style) {
        if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) return RGB_SNOW_WHITE;
        return RGB_NIGHT_RIBBON_OUT;
    }

    private static int[] rgbFor(byte style) {
        return ribbonOuterRgb(style);
    }

    private static void renderRibbons(PoseStack poseStack, VertexConsumer vc, Camera camera,
                                      Vec3 camPos, double now, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        int count = RIBBONS.size();
        for (int idx = 0; idx < count; idx++) {
            SlashRibbon arc = RIBBONS.get(idx);
            if (now < arc.startTick) continue;
            float age = Mth.clamp((float) ((now - arc.startTick) / arc.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.14F, 0.58F);
            if (fade <= 0.01F) continue;

            double cx = arc.fx, cy = arc.fy, cz = arc.fz;
            if (arc.followPlayer && mc.level != null) {
                Entity e = mc.level.getEntity(arc.playerId);
                if (e != null) {
                    cx = Mth.lerp(partialTick, e.xo, e.getX());
                    cy = Mth.lerp(partialTick, e.yo, e.getY()) + e.getBbHeight() * 0.56 + arc.heightOffset;
                    cz = Mth.lerp(partialTick, e.zo, e.getZ());
                }
            }
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, cx, cy, cz, arc.radius + 1.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, cx, cy, cz);
            boolean fullCircle = Math.abs(arc.endDeg - arc.startDeg) > 280.0F;
            float uHead = Mth.clamp(age / Math.max(0.18F, arc.sweepFrac), 0.0F, 1.0F);
            // Dùng easeOutExpo khớp 1:1 với pha bung tốc `SmoothAnimMath.animeSlashCurve` của cánh tay & lưỡi kiếm!
            float sweep = SmoothAnimMath.easeOutExpo(uHead);
            float curEnd = Mth.lerp(sweep, arc.startDeg, arc.endDeg);
            float tailDelay = fullCircle ? 0.22F : 0.14F;
            float curStart = Mth.lerp(
                    SmoothAnimMath.easeInOutCubic(Mth.clamp((age - tailDelay) / (1.0F - tailDelay), 0.0F, 1.0F)),
                    arc.startDeg, arc.endDeg);

            poseStack.pushPose();
            poseStack.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-arc.yawDeg));
            // Bám sát góc nhìn lên/xuống thực tế của lưỡi kiếm (giữ ổn định vòng ngang 360° ở Hit 8!)
            float pitchFactor = fullCircle ? 0.22F : 0.80F;
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(arc.pitchDeg, -65.0F, 65.0F) * pitchFactor));
            if (arc.forwardOffset > 1e-4F) {
                poseStack.translate(0.0F, 0.0F, arc.forwardOffset);
            }
            poseStack.mulPose(Axis.ZP.rotationDegrees(arc.rollDeg));

            Matrix4f mat = poseStack.last().pose();
            int segs = fullCircle ? (lowLod ? 14 : 28) : (lowLod ? 7 : 14);
            float rOuter = arc.radius;
            float rInner = Math.max(0.55F, arc.radius - arc.thickness);
            int[] inRgb = ribbonInnerRgb(arc.style);
            int[] outRgb = ribbonOuterRgb(arc.style);
            float baseAlpha = arc.maxAlpha * 255.0F * fade;

            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float a0 = Mth.lerp(u0, curStart, curEnd) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, curStart, curEnd) * Mth.DEG_TO_RAD;

                float env0 = Mth.sin(u0 * Mth.PI);
                float env1 = Mth.sin(u1 * Mth.PI);
                float ri0 = Mth.lerp(env0, rOuter, rInner);
                float ri1 = Mth.lerp(env1, rOuter, rInner);

                float ox0 = Mth.sin(a0) * rOuter, oz0 = Mth.cos(a0) * rOuter;
                float ix0 = Mth.sin(a0) * ri0, iz0 = Mth.cos(a0) * ri0;
                float ox1 = Mth.sin(a1) * rOuter, oz1 = Mth.cos(a1) * rOuter;
                float ix1 = Mth.sin(a1) * ri1, iz1 = Mth.cos(a1) * ri1;

                int alphaOut = Mth.clamp(Math.round(baseAlpha * (0.48F + 0.52F * Math.max(env0, env1))), 0, 245);
                int alphaIn  = Mth.clamp(Math.round(alphaOut * 0.86F), 0, 215);
                addUvGradQuad(vc, mat, ix0, 0.0F, iz0, ox0, 0.0F, oz0, ox1, 0.0F, oz1, ix1, 0.0F, iz1,
                        u0, u1, inRgb[0], inRgb[1], inRgb[2], alphaIn, outRgb[0], outRgb[1], outRgb[2], alphaOut);
            }
            poseStack.popPose();
        }
    }

    /** Viền lưỡi kiếm phát sáng sắc mảnh (`GLOW_ADD`) giúp mọi nhát chém thường tím đậm / xanh băng bật rõ cả dưới trời sáng! */
    private static void renderRibbonGlowRims(PoseStack poseStack, VertexConsumer vc, Camera camera,
                                             Vec3 camPos, double now, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        int count = RIBBONS.size();
        for (int idx = 0; idx < count; idx++) {
            SlashRibbon arc = RIBBONS.get(idx);
            if (now < arc.startTick) continue;
            float age = Mth.clamp((float) ((now - arc.startTick) / arc.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.12F, 0.56F);
            if (fade <= 0.01F) continue;

            double cx = arc.fx, cy = arc.fy, cz = arc.fz;
            if (arc.followPlayer && mc.level != null) {
                Entity e = mc.level.getEntity(arc.playerId);
                if (e != null) {
                    cx = Mth.lerp(partialTick, e.xo, e.getX());
                    cy = Mth.lerp(partialTick, e.yo, e.getY()) + e.getBbHeight() * 0.56 + arc.heightOffset;
                    cz = Mth.lerp(partialTick, e.zo, e.getZ());
                }
            }
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, cx, cy, cz, arc.radius + 1.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, cx, cy, cz);
            boolean fullCircle = Math.abs(arc.endDeg - arc.startDeg) > 280.0F;
            float uHead = Mth.clamp(age / Math.max(0.18F, arc.sweepFrac), 0.0F, 1.0F);
            float sweep = SmoothAnimMath.easeOutExpo(uHead);
            float curEnd = Mth.lerp(sweep, arc.startDeg, arc.endDeg);
            float tailDelay = fullCircle ? 0.22F : 0.14F;
            float curStart = Mth.lerp(
                    SmoothAnimMath.easeInOutCubic(Mth.clamp((age - tailDelay) / (1.0F - tailDelay), 0.0F, 1.0F)),
                    arc.startDeg, arc.endDeg);

            poseStack.pushPose();
            poseStack.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-arc.yawDeg));
            float pitchFactor = fullCircle ? 0.22F : 0.80F;
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(arc.pitchDeg, -65.0F, 65.0F) * pitchFactor));
            if (arc.forwardOffset > 1e-4F) {
                poseStack.translate(0.0F, 0.0F, arc.forwardOffset);
            }
            poseStack.mulPose(Axis.ZP.rotationDegrees(arc.rollDeg));

            Matrix4f mat = poseStack.last().pose();
            int segs = fullCircle ? (lowLod ? 14 : 28) : (lowLod ? 7 : 14);
            float rOuter = arc.radius + 0.05F;
            float rInner = Math.max(0.65F, arc.radius - arc.thickness * 0.42F);
            int[] inRgb = ribbonInnerRgb(arc.style);
            int[] outRgb = ribbonOuterRgb(arc.style);
            float baseAlpha = arc.maxAlpha * 192.0F * fade;

            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float a0 = Mth.lerp(u0, curStart, curEnd) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, curStart, curEnd) * Mth.DEG_TO_RAD;

                float env0 = Mth.sin(u0 * Mth.PI);
                float env1 = Mth.sin(u1 * Mth.PI);
                float ri0 = Mth.lerp(env0, rOuter, rInner);
                float ri1 = Mth.lerp(env1, rOuter, rInner);

                float ox0 = Mth.sin(a0) * rOuter, oz0 = Mth.cos(a0) * rOuter;
                float ix0 = Mth.sin(a0) * ri0, iz0 = Mth.cos(a0) * ri0;
                float ox1 = Mth.sin(a1) * rOuter, oz1 = Mth.cos(a1) * rOuter;
                float ix1 = Mth.sin(a1) * ri1, iz1 = Mth.cos(a1) * ri1;

                int alphaOut = Mth.clamp(Math.round(baseAlpha * (0.35F + 0.65F * Math.max(env0, env1))), 0, 198);
                int alphaIn  = Mth.clamp(Math.round(alphaOut * 0.42F), 0, 105);
                addBeamGradQuad(vc, mat, ix0, 0.01F, iz0, ox0, 0.01F, oz0, ox1, 0.01F, oz1, ix1, 0.01F, iz1,
                        u0, u1, inRgb[0], inRgb[1], inRgb[2], alphaIn, outRgb[0], outRgb[1], outRgb[2], alphaOut);
            }
            poseStack.popPose();
        }
    }

    private static void renderIncarnationWaves(PoseStack poseStack, VertexConsumer vc, Camera camera,
                                               Vec3 camPos, double now) {
        int count = WAVES.size();
        for (int idx = 0; idx < count; idx++) {
            IncarnationWave w = WAVES.get(idx);
            if (now < w.startTick) continue;
            float age = Mth.clamp((float) ((now - w.startTick) / w.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.12F, 0.60F);
            if (fade <= 0.01F) continue;

            float travel = SmoothAnimMath.easeOutQuart(age) * w.range;
            float yr = w.yawDeg * Mth.DEG_TO_RAD;
            float pr = w.pitchDeg * Mth.DEG_TO_RAD;
            double dx = -Mth.sin(yr) * Mth.cos(pr);
            double dy = -Mth.sin(pr);
            double dz = Mth.cos(yr) * Mth.cos(pr);
            double cx = w.ox + dx * travel;
            double cy = w.oy + dy * travel;
            double cz = w.oz + dz * travel;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, cx, cy, cz, 2.2, MAX_VFX_DIST)) continue;

            poseStack.pushPose();
            poseStack.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-w.yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(w.pitchDeg));
            Matrix4f mat = poseStack.last().pose();

            int[] inRgb = ribbonInnerRgb(w.style);
            int[] outRgb = ribbonOuterRgb(w.style);
            int alphaOut = Mth.clamp(Math.round(182.0F * fade), 0, 196);
            int alphaIn  = Mth.clamp(Math.round(alphaOut * 0.72F), 0, 155);
            int segs = isFarLod(camPos, cx, cy, cz) ? 5 : 10;
            float rOuter = 1.50F;
            float rInner = 0.80F;
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float a0 = Mth.lerp(u0, -68.0F, +68.0F) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, -68.0F, +68.0F) * Mth.DEG_TO_RAD;
                float env0 = Mth.sin(u0 * Mth.PI);
                float env1 = Mth.sin(u1 * Mth.PI);
                float ri0 = Mth.lerp(env0, rOuter, rInner);
                float ri1 = Mth.lerp(env1, rOuter, rInner);
                addUvGradQuad(vc, mat,
                        Mth.sin(a0) * ri0, 0.0F, Mth.cos(a0) * ri0,
                        Mth.sin(a0) * rOuter, 0.0F, Mth.cos(a0) * rOuter,
                        Mth.sin(a1) * rOuter, 0.0F, Mth.cos(a1) * rOuter,
                        Mth.sin(a1) * ri1, 0.0F, Mth.cos(a1) * ri1,
                        u0, u1, inRgb[0], inRgb[1], inRgb[2], alphaIn, outRgb[0], outRgb[1], outRgb[2], alphaOut);
            }
            poseStack.popPose();
        }
    }
}

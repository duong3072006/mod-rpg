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
        final long startTick;
        final float durationTicks;
        final boolean followPlayer;

        SlashRibbon(int playerId, double fx, double fy, double fz, float yawDeg, float pitchDeg,
                    float startDeg, float endDeg, float rollDeg, float radius, float thickness,
                    float heightOffset, float forwardOffset, float maxAlpha, byte style,
                    long startTick, float durationTicks, boolean followPlayer) {
            this.playerId = playerId;
            this.fx = fx; this.fy = fy; this.fz = fz;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg;
            this.startDeg = startDeg; this.endDeg = endDeg; this.rollDeg = rollDeg;
            this.radius = radius; this.thickness = thickness;
            this.heightOffset = heightOffset; this.forwardOffset = forwardOffset;
            this.maxAlpha = maxAlpha; this.style = style;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.followPlayer = followPlayer;
        }
    }

    private static final class IncarnationWave {
        final double ox, oy, oz;
        final float yawDeg, pitchDeg, range;
        final byte style;
        final long startTick;
        final float durationTicks;

        IncarnationWave(double ox, double oy, double oz, float yawDeg, float pitchDeg,
                        float range, byte style, long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.range = range;
            this.style = style; this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private static final List<SlashRibbon> RIBBONS = new ArrayList<>(64);
    private static final List<IncarnationWave> WAVES = new ArrayList<>(16);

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
    // Lệch pha sub-tick (+0.45t) khi 2 nhát Starburst/Eclipse cùng rơi trong 1 tick server -> hiện rõ đủ 16/27 đường kiếm ở 60-144 FPS!
    private static int lastFlurryPlayerId = -1;
    private static long lastFlurryTick = -1L;
    private static int sameTickFlurryCount = 0;

    // Bảng thông số 5 luồng lông cánh năng lượng Ý Niệm (Incarnation Wings) mỗi bên — Zero-Allocation!
    // Hệ tọa độ PlayerModel.body: +Y hướng XUỐNG (nên âm Y là vươn cao lên trên vai!), +Z hướng RA SAU lưng!
    private static final float[] WING_SPAN_X   = { 1.48F, 1.38F, 1.18F, 0.94F, 0.68F };
    private static final float[] WING_MID_Y    = { -0.56F, -0.34F, -0.10F, +0.16F, +0.36F };
    private static final float[] WING_TIP_Y    = { -0.78F, -0.44F, -0.08F, +0.28F, +0.58F };
    private static final float[] WING_TIP_Z    = { +0.58F, +0.66F, +0.72F, +0.68F, +0.58F };
    private static final float[] WING_RIBBON_W = { 0.145F, 0.135F, 0.125F, 0.112F, 0.095F };

    private KiritoVfxRenderer() {}

    public static void clearAll() {
        RIBBONS.clear();
        WAVES.clear();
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
        lastFlurryPlayerId = -1;
        lastFlurryTick = -1L;
        sameTickFlurryCount = 0;
    }

    public static boolean isIncarnationActive(int entityId, long currentTick) {
        Long until = INCARNATION_UNTIL.get(entityId);
        return until != null && currentTick <= until;
    }

    /**
     * Phủ **hào quang vàng kim (`#FFD54F`)** quanh lưỡi kiếm trong `8s` (Night Sky Expansion & Ý Niệm Starburst Stream),
     * bảo toàn 100% model `.geo.json` & texture `.png`, chạy mượt cả FPP & F5!
     */
    public static void renderIncarnationBladeAura(PoseStack poseStack, MultiBufferSource bufferSource,
                                                  int entityId, float yStart, float yEnd, float halfWidth) {
        long tick = NightSkyMixinBridge.getClientTick();
        if (!isIncarnationActive(entityId, tick)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
        double now = SmoothAnimMath.exactTime(tick, pt);
        float pulse = 0.80F + 0.20F * Mth.sin((float) (now * 0.42));
        int coreA = Mth.clamp(Math.round(142.0F * pulse), 76, 168);
        int glowA = Mth.clamp(Math.round(108.0F * pulse), 54, 134);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.51F, 0.5F);
        Matrix4f mat = poseStack.last().pose();

        float wBase = halfWidth * 1.10F;
        float wTip = halfWidth * 0.14F;

        VertexConsumer solidVc = bufferSource.getBuffer(KiritoRenderTypes.SOLID_3D);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) & 3;
            addSolidGradQuad(solidVc, mat,
                    QUAD_COS[i] * wBase, yStart, QUAD_SIN[i] * wBase,
                    QUAD_COS[next] * wBase, yStart, QUAD_SIN[next] * wBase,
                    QUAD_COS[next] * wTip, yEnd, QUAD_SIN[next] * wTip,
                    QUAD_COS[i] * wTip, yEnd, QUAD_SIN[i] * wTip,
                    RGB_GOLD[0], RGB_GOLD[1], RGB_GOLD[2], coreA,
                    RGB_FLASH_GOLD[0], RGB_FLASH_GOLD[1], RGB_FLASH_GOLD[2], coreA);
        }

        VertexConsumer glowVc = bufferSource.getBuffer(KiritoRenderTypes.GLOW_ADD);
        float gw = halfWidth * 1.58F;
        float gTip = halfWidth * 0.22F;
        addBeamQuad(glowVc, mat, -gw, yStart, 0.0F, +gw, yStart, 0.0F,
                +gTip, yEnd + 0.05F, 0.0F, -gTip, yEnd + 0.05F, 0.0F,
                0.0F, 1.0F, RGB_GOLD[0], RGB_GOLD[1], RGB_GOLD[2], glowA);
        addBeamQuad(glowVc, mat, 0.0F, yStart, -gw, 0.0F, yStart, +gw,
                0.0F, yEnd + 0.05F, +gTip, 0.0F, yEnd + 0.05F, -gTip,
                0.0F, 1.0F, RGB_GOLD[0], RGB_GOLD[1], RGB_GOLD[2], glowA);
        poseStack.popPose();
    }

    /**
     * Render **Đôi Cánh Ý Niệm (`Incarnation Wings`)** bán trong suốt màu vàng kim (`#FFD54F` -> `#FFF8E1`,
     * `alpha 0.45`, `LightTexture.FULL_BRIGHT`) sau lưng nhân vật trong không gian `playerModel.body`
     * (100% Zero-Allocation, uốn lượn mềm mại theo chuyển động & tốc độ di chuyển nhân vật!).
     */
    public static void renderIncarnationWings(PoseStack poseStack, MultiBufferSource bufferSource,
                                              Player player, float partialTick,
                                              float sprintBlend, float limbSwingAmount) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        long tick = NightSkyMixinBridge.getClientTick();
        boolean active = isIncarnationActive(player.getId(), tick);
        if (!active) {
            NightSkyActionType nsAct = NightSkyMixinBridge.getActiveAction(player, partialTick);
            BlueRoseActionType brAct = BlueRoseMixinBridge.getActiveAction(player, partialTick);
            active = (nsAct == NightSkyActionType.STARBURST_STREAM || brAct == BlueRoseActionType.STARBURST_STREAM);
        }
        if (!active) {
            return;
        }

        double now = SmoothAnimMath.exactTime(tick, partialTick);
        float motionSweep = Mth.clamp(sprintBlend * 0.70F + limbSwingAmount * 0.45F, 0.0F, 1.0F);
        float breathe = 0.90F + 0.10F * Mth.sin((float) (now * 0.16));
        int baseAlpha = Mth.clamp(Math.round(115.0F * breathe), 72, 124); // đúng chuẩn alpha ~0.45 bán trong suốt!
        int glowAlpha = Mth.clamp(Math.round(62.0F * breathe), 36, 74);

        Matrix4f mat = poseStack.last().pose();

        // Tách thành 2 pass tuần tự (Pass 0: SOLID_3D -> Pass 1: GLOW_ADD) để tuyệt đối không giữ 2 VertexConsumer cùng lúc!
        int segs = 7;
        for (int pass = 0; pass < 2; pass++) {
            boolean glowPass = (pass == 1);
            VertexConsumer vc = bufferSource.getBuffer(glowPass ? KiritoRenderTypes.GLOW_ADD : KiritoRenderTypes.SOLID_3D);
            for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
                float side = (sideIdx == 0) ? -1.0F : 1.0F;
                for (int p = 0; p < 5; p++) {
                    float phase = (float) (now * 0.15 + p * 0.62 + sideIdx * 0.35);
                    float flutter = Mth.sin(phase) * (0.075F + 0.055F * motionSweep);
                    float waveZ = Mth.cos(phase * 0.85F) * 0.065F;

                    float x0 = side * (0.11F + p * 0.012F);
                    float y0 = 0.14F + p * 0.060F;
                    float z0 = 0.24F;

                    // Điểm uốn giữa cánh (tự động vuốt nhẹ ra sau khi nhân vật chạy Sprint!)
                    float span = WING_SPAN_X[p] * (1.0F - 0.14F * motionSweep);
                    float x1 = side * (span * 0.56F);
                    float y1 = WING_MID_Y[p] + flutter * 0.55F + 0.08F * motionSweep;
                    float z1 = 0.36F + WING_TIP_Z[p] * 0.48F + 0.22F * motionSweep + waveZ;

                    // Đầu chóp lông cánh vươn cong mềm mại
                    float x2 = side * span;
                    float y2 = WING_TIP_Y[p] + flutter + 0.18F * motionSweep;
                    float z2 = WING_TIP_Z[p] + 0.36F * motionSweep + waveZ * 1.4F;

                    float halfW = WING_RIBBON_W[p];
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

                        // Gốc lông cánh (#FFD54F) -> chóp sáng kem (#FFF8E1), tan mờ alpha -> 0 ở cả hai đầu!
                        int r0 = Math.round(Mth.lerp(u0, RGB_GOLD[0], RGB_FLASH_GOLD[0]));
                        int g0 = Math.round(Mth.lerp(u0, RGB_GOLD[1], RGB_FLASH_GOLD[1]));
                        int b0 = Math.round(Mth.lerp(u0, RGB_GOLD[2], RGB_FLASH_GOLD[2]));
                        int r1 = Math.round(Mth.lerp(u1, RGB_GOLD[0], RGB_FLASH_GOLD[0]));
                        int g1 = Math.round(Mth.lerp(u1, RGB_GOLD[1], RGB_FLASH_GOLD[1]));
                        int b1 = Math.round(Mth.lerp(u1, RGB_GOLD[2], RGB_FLASH_GOLD[2]));

                        if (!glowPass) {
                            int a0 = Mth.clamp(Math.round(baseAlpha * env0), 0, 128);
                            int a1 = Mth.clamp(Math.round(baseAlpha * env1), 0, 128);
                            addSolidGradQuad(vc, mat,
                                    px, py - w0, pz, px, py + w0, pz,
                                    nx, ny + w1, nz, nx, ny - w1, nz,
                                    r0, g0, b0, a0, r1, g1, b1, a1);
                        } else {
                            int ga0 = Mth.clamp(Math.round(glowAlpha * env0), 0, 82);
                            int ga1 = Mth.clamp(Math.round(glowAlpha * env1), 0, 82);
                            float gw0 = w0 * 0.58F;
                            float gw1 = w1 * 0.58F;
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
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }

        int hit = p.hitIndex() & 0xFF;
        double x = p.x(), y = p.y(), z = p.z();

        switch (p.skillType()) {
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
            case KiritoSkillVfxPayload.SKILL_PARRY_FLASH -> DB_PARRY_FLASHES.add(
                    new DualBladeSkillRenderer.ParryClashFlash(x, y, z, p.yawDeg(), currentTick, 9.0F));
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
        RIBBONS.add(new SlashRibbon(p.playerId(), x, y + 0.52, z, p.yawDeg(), 14.0F,
                -115.0F, +115.0F, +42.0F, 3.70F, 1.10F, 0.0F, 1.00F, 0.70F,
                KiritoSkillVfxPayload.STYLE_BLUE_ROSE, currentTick, 12.0F, false));
    }

    private static void handleDoubleCircular(KiritoSkillVfxPayload p, int hit,
                                             double x, double y, double z, long currentTick) {
        // Gom 100% vào DualBladeSkillRenderer (2 draw call duy nhất, 0 pushPose, 0 RIBBONS bản rộng)!
        // Vệt cung kiếm sắc mảnh 0.22b tan nhanh trong 4.5 ticks khớp nhịp Double Circular 8 ticks!
        if (hit == 1) {
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, true, currentTick, 5.0F));
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, false, currentTick, 4.5F));
        } else {
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, true, currentTick, 4.0F));
            DB_VORTICES.add(new DualBladeSkillRenderer.BinaryVortex(p.playerId(), x, y, z, false, currentTick, 4.2F));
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
                // 1. Ấn ký Sacred Arts xanh băng + mặt băng sương mờ (#B3E5FC, alpha 0.20) + 12 dây leo gai + 7 cụm tinh thể pha lê rìa ngoài (R=4.6..5.8b)!
                BR_DOMAINS.add(new BlueRoseSkillRenderer.IceDomain(x, groundY, z, 6.0F, currentTick, 32.0F));

                // 2. Đếm số hoa hồng đã gắn lên thân kẻ địch; trên bãi đất trống bổ sung 5–6 hoa hồng nằm gọn trên
                //    các mắt dây leo gai ở độ cao Y+0.15 -> Y+0.75b, nghiêng tự nhiên 15°–35°, đường kính chuẩn 0.55 - 0.85b!
                int enemyRoses = 0;
                for (int i = 0; i < BR_ROSES.size(); i++) {
                    BlueRoseSkillRenderer.BlueRoseBloomNode rn = BR_ROSES.get(i);
                    if (rn.wrapTargetBody && Math.abs(currentTick - rn.startTick) <= 1L) {
                        enemyRoses++;
                    }
                }
                if (enemyRoses < 4) {
                    int supplement = Math.min(OPEN_ROSE_COUNT, Math.max(2, 6 - enemyRoses));
                    for (int i = 0; i < supplement; i++) {
                        float ang = OPEN_ROSE_ANG[i];
                        float dist = OPEN_ROSE_DIST[i];
                        double rx = x + Mth.cos(ang) * dist;
                        double rz = z + Mth.sin(ang) * dist;
                        BR_ROSES.add(new BlueRoseSkillRenderer.BlueRoseBloomNode(
                                x, groundY, z, rx, groundY, rz,
                                ang, OPEN_ROSE_TILT[i],
                                OPEN_ROSE_SCALE[i], OPEN_ROSE_Y[i],
                                false, currentTick, 32.0F));
                    }
                }
            }
            case KiritoSkillVfxPayload.CIRCLE_BLUE_ROSE_SHATTER -> {
                // Nổ vỡ băng KHÔNG lóa mù: chỉ 1 vòng sóng mỏng sát mặt đất (cao 0.6b, alpha 0.55->0) + 32 mảnh pha lê hình thoi (alpha 0.75)!
                BR_SHATTERS.add(new BlueRoseSkillRenderer.IceShatterWave(x, y - 0.08, z, 6.5F, currentTick, 16.0F));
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

    private static void handleDualComboRibbon(KiritoSkillVfxPayload p, int hit,
                                              double x, double y, double z, long currentTick) {
        switch (hit) {
            // Hit 1: Dark Slant (Phải — chém chéo 45° trên-phải -> dưới-trái, đen-vàng kim)
            case 1 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -104.0F, +104.0F, +45.0F, 2.90F, 0.80F, 0.06F, 0.22F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
            // Hit 2: Frost Sweep (Trái — chém ngang từ trái -> phải, xanh băng-trắng)
            case 2 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +108.0F, -108.0F, -4.0F, 2.95F, 0.80F, 0.04F, 0.22F, 0.64F, p.leftStyle(), currentTick, 6.0F, true));
            // Hit 3: Twin Cross (2 Kiếm — cắt chéo chữ X đồng thời trước mặt)
            case 3 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -108.0F, +108.0F, +42.0F, 3.05F, 0.84F, 0.08F, 0.25F, 0.66F, p.rightStyle(), currentTick, 6.5F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +108.0F, -108.0F, -42.0F, 3.05F, 0.84F, 0.08F, 0.25F, 0.66F, p.leftStyle(), currentTick, 6.5F, true));
            }
            // Hit 4: Reverse Fang (Phải — vung ngược hất chéo từ dưới lên)
            case 4 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +102.0F, -102.0F, -46.0F, 2.95F, 0.80F, 0.12F, 0.22F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
            // Hit 5: Spiral Thrust (Trái — đâm xoáy xanh băng thẳng ngực)
            case 5 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -52.0F, +52.0F, +16.0F, 3.45F, 0.72F, 0.05F, 0.72F, 0.66F, p.leftStyle(), currentTick, 6.5F, true));
                WAVES.add(new IncarnationWave(x, y, z, p.yawDeg(), p.pitchDeg(), 3.2F, p.leftStyle(), currentTick, 5.5F));
            }
            // Hit 6: Shadow Arc (Phải — xoay hông chém vòng cung rộng ngang vai)
            case 6 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -138.0F, +138.0F, +4.0F, 3.45F, 0.88F, 0.04F, 0.22F, 0.66F, p.rightStyle(), currentTick, 6.5F, true));
            // Hit 7: Glacial Uppercut (Trái — chém hất mạnh từ dưới lên)
            case 7 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +102.0F, -102.0F, +76.0F, 3.00F, 0.84F, 0.18F, 0.25F, 0.66F, p.leftStyle(), currentTick, 6.5F, true));
            // Hit 8: Dual Whirlwind (2 Kiếm — xoay 360° quét 2 vòng cắt AOE)
            case 8 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), 0.0F,
                        -185.0F, +185.0F, +8.0F, 3.55F, 0.90F, 0.00F, 0.0F, 0.66F, p.rightStyle(), currentTick, 8.0F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), 0.0F,
                        -185.0F, +185.0F, -8.0F, 3.80F, 0.84F, 0.14F, 0.0F, 0.64F, p.leftStyle(), currentTick, 8.0F, true));
            }
            // Hit 9: Twin Parallel Thrust (2 Kiếm — đâm song song về trước)
            case 9 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -48.0F, +48.0F, +12.0F, 3.60F, 0.72F, 0.08F, 0.78F, 0.66F, p.rightStyle(), currentTick, 6.5F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +48.0F, -48.0F, -12.0F, 3.60F, 0.72F, -0.02F, 0.78F, 0.66F, p.leftStyle(), currentTick, 6.5F, true));
            }
            // Hit 10: Eclipse Finisher (2 Kiếm — bổ chéo chữ X khổng lồ!)
            case 10 -> {
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -134.0F, +134.0F, +45.0F, 4.15F, 1.08F, 0.10F, 0.42F, 0.72F, p.rightStyle(), currentTick, 9.5F, true));
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +134.0F, -134.0F, -45.0F, 4.15F, 1.08F, 0.10F, 0.42F, 0.72F, p.leftStyle(), currentTick, 9.5F, true));
            }
            default -> {}
        }
    }

    private static void handleSoloSlashRibbon(KiritoSkillVfxPayload p, int hit,
                                              double x, double y, double z, long currentTick) {
        boolean isBlueRose = (p.rightStyle() == KiritoSkillVfxPayload.STYLE_BLUE_ROSE);
        if (!isBlueRose) {
            // Night Sky Sword Solo 5-Hit (Đen tuyền #0D0214 viền vàng kim #FFD54F):
            // 1: Slant 45° | 2: Horizontal | 3: Vertical Arc | 4: Rage Spike | 5: Savage Fulcrum (Chữ X!)
            switch (hit) {
                case 1 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -106.0F, +106.0F, +45.0F, 2.95F, 0.80F, 0.06F, 0.22F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
                case 2 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        +112.0F, -112.0F, +2.0F, 3.05F, 0.82F, 0.04F, 0.22F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
                case 3 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -108.0F, +108.0F, +88.0F, 3.15F, 0.84F, 0.12F, 0.26F, 0.66F, p.rightStyle(), currentTick, 6.5F, true));
                case 4 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -42.0F, +42.0F, +6.0F, 3.55F, 0.68F, 0.04F, 0.76F, 0.66F, p.rightStyle(), currentTick, 6.0F, true));
                case 5 -> {
                    // Savage Fulcrum: Vung chéo ngược lên + bổ chéo xuống tạo 1 vệt sáng chữ X sắc nét!
                    RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                            +116.0F, -116.0F, -42.0F, 3.55F, 0.92F, 0.08F, 0.36F, 0.68F, p.rightStyle(), currentTick, 8.0F, true));
                    RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                            -116.0F, +116.0F, +42.0F, 3.65F, 0.96F, 0.08F, 0.40F, 0.70F, p.rightStyle(), currentTick + 1L, 8.0F, true));
                }
                default -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -106.0F, +106.0F, +34.0F, 3.05F, 0.80F, 0.06F, 0.24F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
            }
            return;
        }

        // Blue Rose Sword Solo 5-Hit (Xanh băng #00E5FF viền trắng #FFFFFF):
        // 1: Diagonal Sweep | 2: Reverse Backhand | 3: Rising Crescent | 4: Whirl Slash | 5: Glacial Pierce (+ tia băng mảnh!)
        switch (hit) {
            case 1 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -104.0F, +104.0F, +40.0F, 2.90F, 0.78F, 0.06F, 0.20F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
            case 2 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +110.0F, -110.0F, -4.0F, 3.00F, 0.80F, 0.04F, 0.22F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
            case 3 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    +106.0F, -106.0F, +74.0F, 3.05F, 0.82F, 0.14F, 0.24F, 0.66F, p.rightStyle(), currentTick, 6.5F, true));
            case 4 -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), 0.0F,
                    -148.0F, +148.0F, +4.0F, 3.55F, 0.86F, 0.04F, 0.18F, 0.66F, p.rightStyle(), currentTick, 7.0F, true));
            case 5 -> {
                // Glacial Pierce: Đâm xoáy thẳng tới kèm 1 tia băng mảnh sắc bén!
                RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                        -46.0F, +46.0F, +14.0F, 3.60F, 0.68F, 0.05F, 0.78F, 0.68F, p.rightStyle(), currentTick, 7.0F, true));
                WAVES.add(new IncarnationWave(x, y, z, p.yawDeg(), p.pitchDeg(), 4.2F, p.rightStyle(), currentTick, 6.5F));
            }
            default -> RIBBONS.add(new SlashRibbon(p.playerId(), x, y, z, p.yawDeg(), p.pitchDeg(),
                    -104.0F, +104.0F, +32.0F, 3.00F, 0.78F, 0.06F, 0.22F, 0.64F, p.rightStyle(), currentTick, 6.0F, true));
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // MAIN WORLD RENDER ENTRY (3 CLEAN SINGLE-BATCH PASSES, ZERO ALLOCATIONS)
    // ═════════════════════════════════════════════════════════════════════════

    public static void renderWorld(WorldRenderContext context, long currentTick) {
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        boolean hasCrossBlock = DualBladeSkillRenderer.anyPlayerCrossBlocking(partialTick);
        if (!hasCrossBlock && RIBBONS.isEmpty() && WAVES.isEmpty()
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
        if (hasNightSky || hasBlueRose || hasDual) {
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
        }

        // PASS 2: Single-Batch GLOW_ADD (nhẹ nhàng, KHÔNG gây lóa mù màn hình khi nổ băng!)
        boolean hasDualGlow = !DB_VORTICES.isEmpty() || !DB_CAGE_ARCS.isEmpty() || !DB_X_WAVES.isEmpty()
                || !DB_PARRY_FLASHES.isEmpty() || !DB_ECLIPSE_HALOS.isEmpty();
        boolean hasGlow = !NS_DOMAINS.isEmpty() || !NS_CONVERGENCE.isEmpty() || !NS_VORPALS.isEmpty()
                || !BR_SONIC_LEAPS.isEmpty() || hasDualGlow;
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

    /** Màu lõi trong của vệt chém (Night Sky: đen tuyền #0D0214; Blue Rose: xanh băng #00E5FF). */
    private static int[] ribbonInnerRgb(byte style) {
        if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) return RGB_ICE_CYAN;
        return RGB_NIGHT_SLASH_DARK;
    }

    /** Màu viền lưỡi ngoài của vệt chém (Night Sky: vàng kim #FFD54F; Blue Rose: trắng sáng #FFFFFF). */
    private static int[] ribbonOuterRgb(byte style) {
        if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) return RGB_SNOW_WHITE;
        return RGB_GOLD;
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
            float uHead = Mth.clamp(age / (fullCircle ? 0.48F : 0.36F), 0.0F, 1.0F);
            float sweep = SmoothAnimMath.easeOutQuart(uHead);
            float curEnd = Mth.lerp(sweep, arc.startDeg, arc.endDeg);
            float curStart = Mth.lerp(
                    SmoothAnimMath.easeInOutCubic(Mth.clamp((age - (fullCircle ? 0.22F : 0.15F)) / 0.78F, 0.0F, 1.0F)),
                    arc.startDeg, arc.endDeg);

            poseStack.pushPose();
            poseStack.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-arc.yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(arc.pitchDeg * 0.40F));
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

                int alphaOut = Mth.clamp(Math.round(baseAlpha * (0.42F + 0.58F * Math.max(env0, env1))), 0, 210);
                int alphaIn  = Mth.clamp(Math.round(alphaOut * 0.78F), 0, 175);
                addUvGradQuad(vc, mat, ix0, 0.0F, iz0, ox0, 0.0F, oz0, ox1, 0.0F, oz1, ix1, 0.0F, iz1,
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

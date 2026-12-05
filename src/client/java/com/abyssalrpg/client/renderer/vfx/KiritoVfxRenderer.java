package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.KiritoSkillVfxPayload;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Hệ thống VFX 3D thế giới thực cho tuyệt kỹ Song Kiếm **Kirito Dual Blades**:
 * - **`Starburst Stream` (16 Liên Trảm):** 16 dải kiếm khí bán nguyệt 3D xen kẽ màu 2 thanh kiếm
 *   (ví dụ **Tím Đêm Night-Sky × Băng Lam Blue Rose**), các nhát cắt kéo chữ X (nhát 3, 6, 9, 12),
 *   2 vòng xoáy 360° (nhát 6, 12), nhát 15 Hất X-Uppercut, và nhát 16 **Song Kiếm Xuyên Phá + 3 Vòng Xung Kích**!
 * - **`Double Circular`:** 2 vòng lốc chém 360° ngược chiều nhau liên tiếp!
 * - **`Sonic Leap`:** Vệt chém chữ V lướt bổ trên không kèm vòng sóng xung kích!
 */
public final class KiritoVfxRenderer {
    private static final class KiritoRenderTypes extends RenderType {
        private static final RenderType SLASH_BODY = RenderType.create(
                "abyssalrpg_kirito_slash_body",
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

        private static final RenderType SLASH_GLOW = RenderType.create(
                "abyssalrpg_kirito_slash_glow",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                2048,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(DualBladeTrailRenderer.SLASH_ARC_TEX, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType BURST_ADDITIVE = RenderType.create(
                "abyssalrpg_kirito_burst",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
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
                        .createCompositeState(false));

        private KiritoRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                  boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class SlashRibbon {
        final int playerId;
        final Vec3 fallbackPos;
        final float yawDeg;
        final float pitchDeg;
        final float startDeg;
        final float endDeg;
        final float rollDeg;
        final float radius;
        final float thickness;
        final float heightOffset;
        final byte style;
        final long startTick;
        final float durationTicks;

        SlashRibbon(int playerId, Vec3 fallbackPos, float yawDeg, float pitchDeg,
                    float startDeg, float endDeg, float rollDeg, float radius, float thickness,
                    float heightOffset, byte style, long startTick, float durationTicks) {
            this.playerId = playerId;
            this.fallbackPos = fallbackPos;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.startDeg = startDeg;
            this.endDeg = endDeg;
            this.rollDeg = rollDeg;
            this.radius = radius;
            this.thickness = thickness;
            this.heightOffset = heightOffset;
            this.style = style;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    private static final class PiercingFinisher {
        final Vec3 origin;
        final float yawDeg;
        final float pitchDeg;
        final byte rightStyle;
        final byte leftStyle;
        final long startTick;
        final float durationTicks;

        PiercingFinisher(Vec3 origin, float yawDeg, float pitchDeg, byte rightStyle, byte leftStyle,
                         long startTick, float durationTicks) {
            this.origin = origin;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.rightStyle = rightStyle;
            this.leftStyle = leftStyle;
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }
    }

    private static final List<SlashRibbon> RIBBONS = new ArrayList<>();
    private static final List<PiercingFinisher> FINISHERS = new ArrayList<>();

    private KiritoVfxRenderer() {}

    public static void clearAll() {
        RIBBONS.clear();
        FINISHERS.clear();
    }

    public static void handlePayload(ClientLevel level, KiritoSkillVfxPayload p, long currentTick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        Vec3 pos = new Vec3(p.x(), p.y(), p.z());
        int hit = p.hitIndex() & 0xFF;

        if (p.skillType() == KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR) {
            if (hit == 1) {
                RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                        -185.0F, +185.0F, +14.0F, 3.25F, 1.05F, 0.05F, p.rightStyle(), currentTick, 10.0F));
                spawnStyleParticles(level, pos, p.rightStyle(), 16, 2.8);
            } else {
                RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                        +190.0F, -190.0F, -16.0F, 3.65F, 1.25F, 0.15F, p.leftStyle(), currentTick, 12.0F));
                RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                        -115.0F, +115.0F, +28.0F, 3.40F, 0.90F, 0.25F, p.rightStyle(), currentTick, 9.0F));
                spawnStyleParticles(level, pos, p.leftStyle(), 22, 3.4);
            }
            return;
        }

        if (p.skillType() == KiritoSkillVfxPayload.SKILL_SONIC_LEAP) {
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    -105.0F, +105.0F, +34.0F, 2.90F, 0.95F, 0.10F, p.rightStyle(), currentTick, 8.0F));
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    +105.0F, -105.0F, -34.0F, 2.90F, 0.95F, 0.10F, p.leftStyle(), currentTick, 8.0F));
            spawnStyleParticles(level, pos, p.rightStyle(), 10, 2.0);
            spawnStyleParticles(level, pos, p.leftStyle(), 10, 2.0);
            return;
        }

        // STARBURST STREAM — 16 Nhát Liên Trảm!
        if (hit == 16) {
            FINISHERS.add(new PiercingFinisher(pos, p.yawDeg(), p.pitchDeg(), p.rightStyle(), p.leftStyle(),
                    currentTick, 16.0F));
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    -130.0F, +130.0F, +42.0F, 4.10F, 1.40F, 0.12F, p.rightStyle(), currentTick, 14.0F));
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    +130.0F, -130.0F, -42.0F, 4.10F, 1.40F, 0.12F, p.leftStyle(), currentTick, 14.0F));
            spawnStyleParticles(level, pos, p.rightStyle(), 24, 4.2);
            spawnStyleParticles(level, pos, p.leftStyle(), 24, 4.2);
            return;
        }

        if (hit == 15) {
            // Nhát 15: Twin X-Uppercut hất tung trời!
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    -115.0F, +115.0F, +58.0F, 3.45F, 1.15F, 0.28F, p.rightStyle(), currentTick, 10.0F));
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    +115.0F, -115.0F, -58.0F, 3.45F, 1.15F, 0.28F, p.leftStyle(), currentTick, 10.0F));
            spawnStyleParticles(level, pos, p.rightStyle(), 12, 2.6);
            spawnStyleParticles(level, pos, p.leftStyle(), 12, 2.6);
            return;
        }

        // Nhát 1..14: Luân phiên góc chém sắc bén chuẩn Starburst Stream + Nhát X (3, 9) + Xoáy 360° (6, 12)!
        if (hit == 6 || hit == 12) {
            byte s = (hit == 6) ? p.rightStyle() : p.leftStyle();
            float dir = (hit == 6) ? 1.0F : -1.0F;
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    -185.0F * dir, +185.0F * dir, 16.0F * dir, 3.30F, 1.05F, 0.08F, s, currentTick, 8.5F));
            spawnStyleParticles(level, pos, s, 12, 2.8);
        } else if (hit == 3 || hit == 9) {
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    -110.0F, +110.0F, +38.0F, 3.15F, 0.96F, 0.14F, p.rightStyle(), currentTick, 7.5F));
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    +110.0F, -110.0F, -38.0F, 3.15F, 0.96F, 0.14F, p.leftStyle(), currentTick, 7.5F));
            spawnStyleParticles(level, pos, p.rightStyle(), 8, 2.2);
            spawnStyleParticles(level, pos, p.leftStyle(), 8, 2.2);
        } else {
            boolean rightHand = (hit % 2 == 1);
            byte style = rightHand ? p.rightStyle() : p.leftStyle();
            float[] rolls = { +18.0F, -24.0F, +46.0F, -42.0F, +10.0F, -14.0F, +52.0F };
            float roll = rolls[(hit - 1) % rolls.length] * (rightHand ? 1.0F : -1.0F);
            float sweep = rightHand ? 1.0F : -1.0F;
            float yOff = ((hit % 3) - 1) * 0.14F;
            RIBBONS.add(new SlashRibbon(p.playerId(), pos, p.yawDeg(), p.pitchDeg(),
                    -108.0F * sweep, +108.0F * sweep, roll, 2.85F + (hit * 0.04F), 0.92F, yOff,
                    style, currentTick, 7.0F));
            spawnStyleParticles(level, pos, style, 6, 2.1);
        }
    }

    private static void spawnStyleParticles(ClientLevel level, Vec3 center, byte style, int count, double rad) {
        RandomSource rng = level.random;
        for (int i = 0; i < count; i++) {
            double ang = (Mth.TWO_PI * i) / Math.max(1, count) + rng.nextDouble() * 0.25;
            double r = 0.5 + rng.nextDouble() * rad;
            double px = center.x + Math.cos(ang) * r;
            double py = center.y + (rng.nextDouble() - 0.5) * 1.1;
            double pz = center.z + Math.sin(ang) * r;
            if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) {
                level.addParticle((i % 2 == 0) ? ParticleTypes.SNOWFLAKE : ParticleTypes.ELECTRIC_SPARK,
                        px, py, pz, Math.cos(ang) * 0.12, 0.05, Math.sin(ang) * 0.12);
            } else if (style == KiritoSkillVfxPayload.STYLE_NIGHT_SKY) {
                level.addParticle((i % 3 == 0) ? ParticleTypes.END_ROD : ParticleTypes.WITCH,
                        px, py, pz, Math.cos(ang) * 0.12, 0.05, Math.sin(ang) * 0.12);
            } else {
                level.addParticle(ParticleTypes.CRIT, px, py, pz, Math.cos(ang) * 0.14, 0.06, Math.sin(ang) * 0.14);
            }
        }
    }

    public static void renderWorld(WorldRenderContext context, long currentTick) {
        if (RIBBONS.isEmpty() && FINISHERS.isEmpty()) {
            return;
        }
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = currentTick + partialTick;
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        Camera camera = context.camera();
        if (poseStack == null || consumers == null || camera == null) {
            return;
        }
        Vec3 camPos = camera.getPosition();

        RIBBONS.removeIf(r -> (now - r.startTick) >= r.durationTicks);
        FINISHERS.removeIf(f -> (now - f.startTick) >= f.durationTicks);

        if (!RIBBONS.isEmpty()) {
            renderRibbonPass(poseStack, consumers, camPos, now, partialTick, false);
            renderRibbonPass(poseStack, consumers, camPos, now, partialTick, true);
        }
        if (!FINISHERS.isEmpty()) {
            renderFinishers(poseStack, consumers.getBuffer(KiritoRenderTypes.BURST_ADDITIVE), camPos, now);
        }
    }

    private static int[] bodyRgb(byte style) {
        if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) {
            return new int[]{ 24, 218, 255 };   // Glacial Cyan
        }
        if (style == KiritoSkillVfxPayload.STYLE_NIGHT_SKY) {
            return new int[]{ 82, 42, 232 };    // Starlight Indigo-Violet
        }
        return new int[]{ 255, 198, 48 };       // Sovereign Gold
    }

    private static int[] glowRgb(byte style) {
        if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) {
            return new int[]{ 180, 252, 255 };  // Ice-White Core
        }
        if (style == KiritoSkillVfxPayload.STYLE_NIGHT_SKY) {
            return new int[]{ 204, 154, 255 };  // Amethyst-White Core
        }
        return new int[]{ 255, 244, 190 };
    }

    private static void renderRibbonPass(PoseStack poseStack, MultiBufferSource consumers,
                                         Vec3 camPos, double now, float partialTick, boolean glowPass) {
        Minecraft mc = Minecraft.getInstance();
        VertexConsumer vc = consumers.getBuffer(glowPass ? KiritoRenderTypes.SLASH_GLOW : KiritoRenderTypes.SLASH_BODY);

        for (SlashRibbon arc : RIBBONS) {
            if (now < arc.startTick) {
                continue;
            }
            float age = Mth.clamp((float) ((now - arc.startTick) / arc.durationTicks), 0.0F, 1.0F);
            float fade = (age < 0.14F) ? (age / 0.14F)
                    : (age < 0.68F ? 1.0F : (1.0F - (age - 0.68F) / 0.32F));
            fade = Mth.clamp(fade, 0.0F, 1.0F);
            if (fade <= 0.01F) {
                continue;
            }

            Vec3 center = arc.fallbackPos;
            if (mc.level != null) {
                Entity e = mc.level.getEntity(arc.playerId);
                if (e != null) {
                    center = e.getPosition(partialTick).add(0.0, e.getBbHeight() * 0.58 + arc.heightOffset, 0.0);
                }
            }

            boolean fullCircle = Math.abs(arc.endDeg - arc.startDeg) > 280.0F;
            float uHead = Mth.clamp(age / (fullCircle ? 0.52F : 0.38F), 0.0F, 1.0F);
            float sweep = 1.0F - (1.0F - uHead) * (1.0F - uHead);
            float curEnd = Mth.lerp(sweep, arc.startDeg, arc.endDeg);
            float curStart = Mth.lerp(Mth.clamp((age - (fullCircle ? 0.24F : 0.16F)) / 0.74F, 0.0F, 1.0F),
                    arc.startDeg, arc.endDeg);

            poseStack.pushPose();
            poseStack.translate(center.x - camPos.x, center.y - camPos.y, center.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-arc.yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(arc.pitchDeg * 0.42F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(arc.rollDeg));

            Matrix4f mat = poseStack.last().pose();
            int segs = fullCircle ? 32 : 16;
            float rOuter = arc.radius;
            float rInner = Math.max(0.55F, arc.radius - arc.thickness);
            int[] rgb = glowPass ? glowRgb(arc.style) : bodyRgb(arc.style);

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

                if (glowPass) {
                    addQuad(vc, mat, ix0, 0.012F, iz0, ox0, 0.012F, oz0, ox1, 0.012F, oz1, ix1, 0.012F, iz1,
                            u0, u1, Math.round(rgb[0] * fade), Math.round(rgb[1] * fade), Math.round(rgb[2] * fade), 255);
                } else {
                    int alpha = Math.round(215.0F * fade * (0.45F + 0.55F * Math.max(env0, env1)));
                    addQuad(vc, mat, ix0, 0.0F, iz0, ox0, 0.0F, oz0, ox1, 0.0F, oz1, ix1, 0.0F, iz1,
                            u0, u1, rgb[0], rgb[1], rgb[2], alpha);
                }
            }
            poseStack.popPose();
        }
    }

    /** Vẽ Chùm Song Kiếm Xuyên Phá + 3 Vòng Xung Kích Đồng Tâm cho Nhát 16 **STARBURST STREAM FINISHER!!** */
    private static void renderFinishers(PoseStack poseStack, VertexConsumer vc, Vec3 camPos, double now) {
        for (PiercingFinisher fin : FINISHERS) {
            float age = Mth.clamp((float) ((now - fin.startTick) / fin.durationTicks), 0.0F, 1.0F);
            float fade = (age < 0.12F) ? (age / 0.12F) : (1.0F - (age - 0.12F) / 0.88F);
            if (fade <= 0.01F) {
                continue;
            }
            float extend = 1.0F - (1.0F - Mth.clamp(age / 0.28F, 0.0F, 1.0F))
                    * (1.0F - Mth.clamp(age / 0.28F, 0.0F, 1.0F));
            float beamLen = 6.6F * extend;
            float beamW = Mth.lerp(age, 0.62F, 0.18F);

            poseStack.pushPose();
            poseStack.translate(fin.origin.x - camPos.x, fin.origin.y - camPos.y, fin.origin.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-fin.yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(fin.pitchDeg * 0.45F));

            // 1. Hai chùm kiếm khí xuyên phá song song (Trái = màu kiếm trái, Phải = màu kiếm phải)
            int[] cR = glowRgb(fin.rightStyle);
            int[] cL = glowRgb(fin.leftStyle);
            for (int blade = 0; blade < 2; blade++) {
                float xOff = (blade == 0) ? -0.32F : +0.32F;
                int[] col = (blade == 0) ? cR : cL;
                int cr = Math.round(col[0] * fade);
                int cg = Math.round(col[1] * fade);
                int cb = Math.round(col[2] * fade);

                for (int plane = 0; plane < 2; plane++) {
                    poseStack.pushPose();
                    poseStack.translate(xOff, 0.0F, 0.5F);
                    poseStack.mulPose(Axis.ZP.rotationDegrees(plane == 0 ? 45.0F : -45.0F));
                    Matrix4f m = poseStack.last().pose();
                    addQuad(vc, m, -beamW, 0.0F, 0.0F, +beamW, 0.0F, 0.0F,
                            +beamW * 0.18F, 0.0F, beamLen, -beamW * 0.18F, 0.0F, beamLen,
                            0.0F, 1.0F, cr, cg, cb, 255);
                    poseStack.popPose();
                }
            }

            // 2. Ba vòng sóng xung kích đồng tâm phóng dọc trục xuyên phá!
            for (int ring = 0; ring < 3; ring++) {
                float zPos = 1.4F + ring * 1.75F + age * 1.4F;
                float rOuter = (0.75F + age * 2.10F) * (1.0F - ring * 0.16F);
                float rInner = Math.max(0.15F, rOuter - 0.34F);
                int[] col = (ring == 0) ? cR : (ring == 1 ? cL : new int[]{ 245, 250, 255 });
                int cr = Math.round(col[0] * fade);
                int cg = Math.round(col[1] * fade);
                int cb = Math.round(col[2] * fade);

                poseStack.pushPose();
                poseStack.translate(0.0F, 0.0F, zPos);
                Matrix4f m = poseStack.last().pose();
                int segs = 24;
                for (int i = 0; i < segs; i++) {
                    float a0 = (Mth.TWO_PI * i) / segs;
                    float a1 = (Mth.TWO_PI * (i + 1)) / segs;
                    float ix0 = Mth.cos(a0) * rInner, iy0 = Mth.sin(a0) * rInner;
                    float ox0 = Mth.cos(a0) * rOuter, oy0 = Mth.sin(a0) * rOuter;
                    float ix1 = Mth.cos(a1) * rInner, iy1 = Mth.sin(a1) * rInner;
                    float ox1 = Mth.cos(a1) * rOuter, oy1 = Mth.sin(a1) * rOuter;
                    addQuad(vc, m, ix0, iy0, 0.0F, ox0, oy0, 0.0F, ox1, oy1, 0.0F, ix1, iy1, 0.0F,
                            0.0F, 1.0F, cr, cg, cb, 255);
                }
                poseStack.popPose();
            }

            poseStack.popPose();
        }
    }

    private static void addQuad(VertexConsumer vc, Matrix4f mat,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float u0, float u1, int r, int g, int b, int a) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(u0, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(u0, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(u1, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(u1, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
    }
}

package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.model.FenrirGeoModel;
import com.abyssalrpg.client.renderer.vfx.VfxRenderHelper;
import com.abyssalrpg.entity.mythic.FenrirBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer cho Boss Fenrir — FEL (Thần Sói Bão Tố):
 * - `RenderType.entityCutoutNoCull`: hiển thị 2 mặt sắc nét lọn bờm má & lông chân.
 * - `DivineGaleEmissiveLayer`: phát sáng động theo đúng nguyên tố đang thi triển
 *   (xanh tím Lôi Đình trên 3 dải bờm lưng, vàng kim Thần Thánh, đỏ cam Hỏa Ngục, xanh băng Băng Ngục, xanh bạc Kết Giới!).
 * - Kết Giới Thần Thú (`isAegisBarrierActive()`): render lớp kết giới hình cầu trong suốt + 3 vòng phép 2D Fairy Tail xanh bạc xoay quanh Fel!
 */
public final class FenrirGeoRenderer extends GeoEntityRenderer<FenrirBossEntity> {
    private static final ResourceLocation TEX_BASE =
            AbyssalRpgMod.id("textures/entity/fenrir_boss.png");
    private static final ResourceLocation TEX_NORMAL_GLOW =
            AbyssalRpgMod.id("textures/entity/fenrir_boss_glowmask.png");
    private static final ResourceLocation TEX_ENRAGED_GLOW =
            AbyssalRpgMod.id("textures/entity/fenrir_boss_enraged_glowmask.png");
    private static final RenderType BASE_RENDER_TYPE = RenderType.entityCutoutNoCull(TEX_BASE);
    private static final RenderType NORMAL_GLOW_TYPE = RenderType.entityTranslucentEmissive(TEX_NORMAL_GLOW);
    private static final RenderType ENRAGED_GLOW_TYPE = RenderType.entityTranslucentEmissive(TEX_ENRAGED_GLOW);
    private static final float[][] BARRIER_TILTS = {
            {24.0f, 0.0f, 3.85f},
            {-26.0f, 60.0f, 3.65f},
            {16.0f, 120.0f, 3.55f}
    };
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    private static final class BarrierTypes extends RenderType {
        private static final RenderType CIRCLE_OUTER = createBarrierType("abyssalrpg_fel_barrier_outer", VfxRenderHelper.MAGIC_CIRCLE_OUTER_TEX);
        private static final RenderType CIRCLE_INNER = createBarrierType("abyssalrpg_fel_barrier_inner", VfxRenderHelper.MAGIC_CIRCLE_INNER_TEX);
        private static final RenderType DOME_SHELL = createBarrierType("abyssalrpg_fel_barrier_dome", VfxRenderHelper.BEAM_TEX);

        private static RenderType createBarrierType(String name, ResourceLocation tex) {
            return RenderType.create(
                    name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 512, false, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setOverlayState(OVERLAY)
                            .setLightmapState(LIGHTMAP)
                            .createCompositeState(false));
        }

        private BarrierTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                             boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    public FenrirGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new FenrirGeoModel());
        this.shadowRadius = 2.6f;
        this.addRenderLayer(new DivineGaleEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(FenrirBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return TEX_BASE.equals(texture) ? BASE_RENDER_TYPE : RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(FenrirBossEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (super.shouldRender(entity, camera, camX, camY, camZ)) {
            return true;
        }
        return camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    protected float getDeathMaxRotation(FenrirBossEntity animatable) {
        return 0.0f;
    }

    @Override
    public void render(FenrirBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float scale = FenrirBossEntity.RENDER_SCALE;
        this.shadowRadius = 2.4f * scale * 0.60f;

        poseStack.pushPose();
        if (entity.isSpawningIn()) {
            float p = entity.getSpawnProgress(partialTick);
            float emergeT = Mth.clamp(p / 0.72f, 0.0f, 1.0f);
            float ease = emergeT * emergeT * (3.0f - 2.0f * emergeT);
            poseStack.translate(0.0, -(1.0f - ease) * 3.8f, 0.0);
            poseStack.mulPose(SCRATCH_Q.rotationX((1.0f - ease) * -14.0f * Mth.DEG_TO_RAD));
        }
        poseStack.scale(scale, scale, scale);
        float safeYaw = Mth.wrapDegrees(entityYaw);
        super.render(entity, safeYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();

        // KẾT GIỚI THẦN THÚ (Fenrir's Aegis Barrier): lớp cầu kết giới trong suốt + 3 vòng phép 2D Fairy Tail xanh bạc bao quanh Fel!
        if (entity.isAlive() && entity.isAegisBarrierActive()) {
            renderAegisBarrier(entity, partialTick, poseStack, bufferSource);
        }
    }

    private void renderAegisBarrier(FenrirBossEntity entity, float partialTick,
                                    PoseStack poseStack, MultiBufferSource bufferSource) {
        float age = (float) SmoothAnimMath.exactTime(entity.tickCount, partialTick);
        float rem = SmoothAnimMath.remaining(entity.getAegisTicksRemaining(), partialTick);
        float fade = SmoothAnimMath.smoothstep(rem / 6.0f);
        if (fade <= 0.01f) return;

        poseStack.pushPose();
        poseStack.translate(0.0, 2.35, 0.0);

        // 1. Lớp kết giới hình cầu mờ xanh bạc bao bọc toàn thân Fel
        VertexConsumer domeVc = bufferSource.getBuffer(BarrierTypes.DOME_SHELL);
        float domeR = 3.55f + 0.08f * Mth.sin(age * 0.35f);
        int latRings = 6, lonSides = 14;
        int da = Math.round(78 * fade);
        Matrix4f domeMat = poseStack.last().pose();
        for (int lat = 0; lat < latRings; lat++) {
            float phi0 = -Mth.HALF_PI + (lat / (float) latRings) * Mth.PI;
            float phi1 = -Mth.HALF_PI + ((lat + 1) / (float) latRings) * Mth.PI;
            float y0 = Mth.sin(phi0) * domeR * 0.86f;
            float y1 = Mth.sin(phi1) * domeR * 0.86f;
            float r0 = Mth.cos(phi0) * domeR;
            float r1 = Mth.cos(phi1) * domeR;
            float v0 = lat / (float) latRings + age * 0.02f;
            float v1 = (lat + 1) / (float) latRings + age * 0.02f;
            for (int lon = 0; lon < lonSides; lon++) {
                float th0 = (lon * Mth.TWO_PI) / lonSides + age * 0.04f;
                float th1 = ((lon + 1) * Mth.TWO_PI) / lonSides + age * 0.04f;
                float u0 = lon / (float) lonSides;
                float u1 = (lon + 1) / (float) lonSides;
                domeVc.addVertex(domeMat, Mth.cos(th0) * r0, y0, Mth.sin(th0) * r0).setColor(150, 236, 255, da).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
                domeVc.addVertex(domeMat, Mth.cos(th1) * r0, y0, Mth.sin(th1) * r0).setColor(150, 236, 255, da).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
                domeVc.addVertex(domeMat, Mth.cos(th1) * r1, y1, Mth.sin(th1) * r1).setColor(185, 245, 255, da).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
                domeVc.addVertex(domeMat, Mth.cos(th0) * r1, y1, Mth.sin(th0) * r1).setColor(185, 245, 255, da).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            }
        }

        // 2. 3 lớp vòng phép 2D Fairy Tail xanh bạc xoay nghiêng đa trục bảo vệ quanh thân (0 cấp phát!)
        int ca = Math.round(225 * fade);

        VertexConsumer outerVc = bufferSource.getBuffer(BarrierTypes.CIRCLE_OUTER);
        for (int i = 0; i < BARRIER_TILTS.length; i++) {
            float dir = (i % 2 == 0) ? 1.0f : -1.0f;
            float[] t = BARRIER_TILTS[i];
            poseStack.pushPose();
            poseStack.mulPose(SCRATCH_Q.rotationY((t[1] + age * 4.5f * dir) * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationX(t[0] * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationZ((age * 7.0f * dir) * Mth.DEG_TO_RAD));
            drawBarrierQuad(outerVc, poseStack.last().pose(), t[2], 145, 235, 255, ca);
            poseStack.popPose();
        }

        VertexConsumer innerVc = bufferSource.getBuffer(BarrierTypes.CIRCLE_INNER);
        for (int i = 0; i < BARRIER_TILTS.length; i++) {
            float dir = (i % 2 == 0) ? 1.0f : -1.0f;
            float[] t = BARRIER_TILTS[i];
            poseStack.pushPose();
            poseStack.mulPose(SCRATCH_Q.rotationY((t[1] + age * 4.5f * dir) * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationX(t[0] * Mth.DEG_TO_RAD));
            poseStack.mulPose(SCRATCH_Q.rotationZ((-age * 4.5f * dir) * Mth.DEG_TO_RAD));
            drawBarrierQuad(innerVc, poseStack.last().pose(), t[2] * 0.92f, 224, 250, 255, ca);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void drawBarrierQuad(VertexConsumer vc, Matrix4f mat, float r, int cr, int cg, int cb, int ca) {
        vc.addVertex(mat, -r, -r, 0.0f).setColor(cr, cg, cb, ca).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +r, -r, 0.0f).setColor(cr, cg, cb, ca).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, +r, +r, 0.0f).setColor(cr, cg, cb, ca).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(mat, -r, +r, 0.0f).setColor(cr, cg, cb, ca).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    @Override
    public void renderFinal(PoseStack poseStack, FenrirBossEntity animatable, BakedGeoModel model,
                            MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
                            int packedLight, int packedOverlay, int colour) {
        super.renderFinal(poseStack, animatable, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, colour);

        var bone = model.getBone(FenrirBossEntity.HEAD_BONE).orElse(null);
        if (bone != null) {
            Vector3d wp = bone.getWorldPosition();
            if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                animatable.updateClientHeadWorldPos(wp.x, wp.y, wp.z);
            }
        }

        // Hạt gió trắng/tuyết siêu nhẹ khi người chơi ở gần <= 36 block (không tạo khói bụi!)
        if (animatable.isAlive() && !animatable.isResting() && animatable.consumeClientAmbientTick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null && mc.player.distanceToSqr(animatable) <= 36.0 * 36.0) {
                Vec3 base = animatable.position();
                double ang = (animatable.tickCount * 0.25) % (Math.PI * 2.0);
                double r = 2.4;
                boolean lightning = animatable.getSkillState() == FenrirBossEntity.SkillState.THUNDERBOLT_JUDGMENT;
                mc.level.addParticle(
                        lightning ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SNOWFLAKE,
                        base.x + Math.cos(ang) * r, base.y + 1.8 + (animatable.getRandom().nextDouble() * 2.2),
                        base.z + Math.sin(ang) * r,
                        -Math.sin(ang) * 0.07, 0.03, Math.cos(ang) * 0.07
                );
            }
        }
    }

    private static final class DivineGaleEmissiveLayer extends AutoGlowingGeoLayer<FenrirBossEntity> {
        DivineGaleEmissiveLayer(GeoRenderer<FenrirBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, FenrirBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            ResourceLocation baseTex = getTextureResource(animatable);
            if (baseTex == null) return;

            FenrirBossEntity.SkillState st = animatable.getSkillState();
            boolean elementalGlow = st == FenrirBossEntity.SkillState.THUNDERBOLT_JUDGMENT
                    || st == FenrirBossEntity.SkillState.HELLFIRE_ROAR
                    || st == FenrirBossEntity.SkillState.GLACIAL_PRISON
                    || st == FenrirBossEntity.SkillState.SACRED_SANCTUARY
                    || st == FenrirBossEntity.SkillState.SOVEREIGN_ROAR
                    || animatable.isAegisBarrierActive();

            // Dùng RenderType tĩnh đã cache (0 cấp phát String/ResourceLocation/RenderType mỗi frame!)
            RenderType glowType = elementalGlow ? ENRAGED_GLOW_TYPE : NORMAL_GLOW_TYPE;

            float timeSec = (animatable.tickCount + partialTick) / 20.0f;
            float wave = 0.5f - 0.5f * Mth.cos(timeSec * (Mth.TWO_PI / 2.8f));
            float targetPulse = elementalGlow ? Mth.lerp(wave, 0.85f, 1.00f) : Mth.lerp(wave, 0.78f, 1.00f);
            float pulse = animatable.stepClientEmissiveIntensity(targetPulse, animatable.getClientLastAnimDtSec());

            int rgb = switch (st) {
                case THUNDERBOLT_JUDGMENT -> 0xB478FF; // 3 dải bờm phát sáng Xanh Tím!
                case HELLFIRE_ROAR -> 0xFF7234;        // Đỏ cam Hỏa Ngục
                case GLACIAL_PRISON -> 0x6EF0FF;       // Xanh băng Băng Ngục
                case SACRED_SANCTUARY -> 0xFFE568;     // Vàng kim Thần Thánh
                case SOVEREIGN_ROAR -> 0xEAF8FF;       // Trắng bạc Thần Uy
                default -> animatable.isAegisBarrierActive() ? 0x8CEAFF : 0xFFFFFF;
            };

            int alpha = Mth.clamp(Math.round(pulse * 255.0f), 175, 255);
            int packedColor = (alpha << 24) | (rgb & 0x00FFFFFF);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedColor);
        }
    }
}

package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.entity.boss.wezaemon.WezaemonBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 Renderer for **Wezaemon the Tombguard (`abyssalrpg:wezaemon`)**:
 * - Uses `RenderType.entityCutoutNoCull` so 0-thickness cyan spirit ribbons render crisply double-sided.
 * - Uses selective `AutoGlowingGeoLayer` (`wezaemon_glowmask.png` in P1-2, `wezaemon_cracked_glowmask.png` in P3).
 * - Disables vanilla sideways death flop (`getDeathMaxRotation = 0`) for the standing Clear Sky Finale!
 * - Zero allocations in `render()` & tracks `sword_tip_tracker` for smooth 60+ FPS sword-qi ribbons!
 */
public final class WezaemonGeoRenderer extends GeoEntityRenderer<WezaemonBossEntity> {

    public WezaemonGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WezaemonGeoModel());
        this.shadowRadius = 0.72F;
        this.addRenderLayer(new WezaemonEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(WezaemonBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    protected float getDeathMaxRotation(WezaemonBossEntity animatable) {
        return 0.0F;
    }

    @Override
    public void render(WezaemonBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        // Peaceful luminous fade-ascension in final 14 ticks of Clear Sky Finale!
        if (entity.isInClearSkyFinale()) {
            float ft = entity.getFinaleTicks() + partialTick;
            if (ft > 74.0F) {
                float rise = SmoothAnimMath.easeInQuad((ft - 74.0F) / 16.0F);
                poseStack.translate(0.0, rise * 0.45, 0.0);
            }
        }
        super.render(entity, Mth.wrapDegrees(entityYaw), partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    @Override
    public void renderFinal(PoseStack poseStack, WezaemonBossEntity animatable, BakedGeoModel model,
                            MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
                            int packedLight, int packedOverlay, int colour) {
        super.renderFinal(poseStack, animatable, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, colour);

        var tip = model.getBone("sword_tip_tracker").orElse(null);
        if (tip != null && !animatable.isSheathed()) {
            Vector3d wp = tip.getWorldPosition();
            if (Double.isFinite(wp.x) && Double.isFinite(wp.y) && Double.isFinite(wp.z)) {
                animatable.clientSwordTipX = wp.x;
                animatable.clientSwordTipY = wp.y;
                animatable.clientSwordTipZ = wp.z;
                animatable.clientHasSwordTip = true;
                int act = animatable.getAction();
                if (act == WezaemonBossEntity.ACT_HEAD_SLASH || act == WezaemonBossEntity.ACT_COMBO_1
                        || act == WezaemonBossEntity.ACT_COMBO_2 || act == WezaemonBossEntity.ACT_COMBO_3
                        || act == WezaemonBossEntity.ACT_REAR_SPIN || act == WezaemonBossEntity.ACT_TACHIKAZE
                        || act == WezaemonBossEntity.ACT_TENSEI) {
                    WezaemonVfxRenderer.recordSwordTip(animatable.getId(), wp.x, wp.y, wp.z,
                            animatable.isSeitenActive() || act == WezaemonBossEntity.ACT_TENSEI);
                }
            }
        }
    }

    private static final class WezaemonEmissiveLayer extends AutoGlowingGeoLayer<WezaemonBossEntity> {
        WezaemonEmissiveLayer(GeoRenderer<WezaemonBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, WezaemonBossEntity anim, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = getRenderType(anim, bufferSource);
            if (glowType == null) return;

            float timeSec = (anim.tickCount + partialTick) * 0.05F;
            float breath = 0.5F - 0.5F * Mth.cos(timeSec * 2.6F);
            boolean hot = anim.isSeitenActive() || anim.isKirinFused()
                    || anim.getAction() == WezaemonBossEntity.ACT_TENSEI
                    || anim.getAction() == WezaemonBossEntity.ACT_TENKI_YOHOU;
            float target = anim.isInClearSkyFinale()
                    ? Mth.lerp(breath, 0.55F, 0.78F)
                    : (hot ? 1.0F : Mth.lerp(breath, 0.78F, 0.96F));
            anim.clientEmissive = SmoothAnimMath.expDamp(anim.clientEmissive, target, 10.0F, anim.clientLastDtSec);
            int ch = Mth.clamp(Math.round(anim.clientEmissive * 255.0F), 110, 255);
            int argb = (ch << 24) | (ch << 16) | (ch << 8) | ch;

            getRenderer().reRender(bakedModel, poseStack, bufferSource, anim, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, argb);
        }
    }
}

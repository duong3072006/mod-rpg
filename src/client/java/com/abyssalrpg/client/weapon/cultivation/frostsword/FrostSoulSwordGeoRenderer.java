package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSoulSwordItem;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * GeckoLib 4.8.3 3D Item & Shared World-Sword Renderer for **Băng Hồn Cổ Kiếm**:
 * - Renders the 3D beveled diamond blade + selective `_glowmask.png` (`LightTexture.FULL_BRIGHT` ONLY on runes,
 *   skull eyes & upper ice horn edges so the steel and leather grip receive authentic world lighting!).
 * - Zero-Allocation shared helper {@link #renderWorldSwordDirect} reuses the exact same cached {@link BakedGeoModel}
 *   for the 1.85x Riding Sword, Telekinetic Flying Sword, 3 Orbiting Guard Swords, 28 Lotus Swords & 2.8x Colossal Sword!
 */
public final class FrostSoulSwordGeoRenderer extends GeoItemRenderer<FrostSoulSwordItem> {
    private static final ResourceLocation GUI_ICON = AbyssalRpgMod.id("textures/item/frost_soul_sword.png");
    private static final RenderType GUI_ICON_TYPE = RenderType.entityTranslucent(GUI_ICON);
    private static final RenderType BASE_CUTOUT = RenderType.entityCutoutNoCull(FrostSoulSwordGeoModel.TEXTURE);
    private static final RenderType PHANTOM_TRANSLUCENT = RenderType.entityTranslucent(FrostSoulSwordGeoModel.TEXTURE);
    private static final RenderType GLOW_EYES = RenderType.eyes(FrostSoulSwordGeoModel.GLOWMASK);

    private static @Nullable FrostSoulSwordGeoRenderer instance;
    private static final ItemStack SHARED_STACK = new ItemStack(FrostSwordRegistry.FROST_SOUL_SWORD);

    private float activeGlowBoost = 0.0F;
    private boolean activePhantomMode = false;
    private int activeColorPacked = 0xFFFFFFFF;

    public FrostSoulSwordGeoRenderer() {
        super(new FrostSoulSwordGeoModel());
        this.addRenderLayer(new FrostSwordSelectiveGlowLayer(this));
        instance = this;
    }

    public static FrostSoulSwordGeoRenderer getOrCreate() {
        if (instance == null) {
            instance = new FrostSoulSwordGeoRenderer();
        }
        return instance;
    }

    /**
     * Zero-Allocation direct 3D render of the Frost Soul Sword model in world/entity space
     * (origin locked at Hilt-to-Palm `Y = 0`, blade pointing `+Y` up!).
     */
    public static void renderWorldSwordDirect(PoseStack poseStack, MultiBufferSource bufferSource,
                                              int packedLight, int packedOverlay,
                                              boolean phantomTint, float alpha, float glowBoost) {
        renderWorldSwordDirect(poseStack, bufferSource, packedLight, packedOverlay, phantomTint, alpha, glowBoost, true);
    }

    /**
     * Zero-Allocation direct 3D render of the Frost Soul Sword model in world/entity space
     * (origin locked at Hilt-to-Palm `Y = 0`, blade pointing `+Y` up!).
     * When {@code drawGlowPass == false} (Visual LOD for outer dome phantom blades), renders a single
     * crisp `FULL_BRIGHT` white-cyan translucent phantom pass to halve draw calls and hold 60+ FPS for 100 swords!
     */
    public static void renderWorldSwordDirect(PoseStack poseStack, MultiBufferSource bufferSource,
                                              int packedLight, int packedOverlay,
                                              boolean phantomTint, float alpha, float glowBoost,
                                              boolean drawGlowPass) {
        FrostSoulSwordGeoRenderer r = getOrCreate();
        FrostSoulSwordItem item = (FrostSoulSwordItem) FrostSwordRegistry.FROST_SOUL_SWORD;
        BakedGeoModel model = r.getGeoModel().getBakedModel(FrostSoulSwordGeoModel.MODEL);

        int aByte = Mth.clamp(Math.round(alpha * 255.0F), 0, 255);
        if (aByte <= 2) return;

        int tintPacked = phantomTint
                ? (drawGlowPass
                        ? FastColor.ARGB32.color(aByte, 118, 234, 255)   // Rich translucent ice-cyan spirit blade
                        : FastColor.ARGB32.color(aByte, 184, 246, 255))  // Crisp white-ice single-pass outer LOD phantom!
                : FastColor.ARGB32.color(aByte, 255, 255, 255);

        RenderType baseType = (phantomTint || aByte < 250) ? PHANTOM_TRANSLUCENT : BASE_CUTOUT;
        int effLight = phantomTint ? LightTexture.FULL_BRIGHT : packedLight;

        float prevBoost = r.activeGlowBoost;
        boolean prevPhantom = r.activePhantomMode;
        int prevColor = r.activeColorPacked;
        r.activeGlowBoost = glowBoost;
        r.activePhantomMode = phantomTint;
        r.activeColorPacked = tintPacked;
        try {
            r.currentItemStack = SHARED_STACK;
            r.reRender(model, poseStack, bufferSource, item, baseType,
                    bufferSource.getBuffer(baseType), 0.0F, effLight, packedOverlay, tintPacked);
            if (drawGlowPass) {
                int gCh = Mth.clamp(Math.round((0.82F + glowBoost * 0.18F) * alpha * 255.0F), 0, 255);
                int glowCol = FastColor.ARGB32.color(gCh, gCh, gCh, gCh);
                r.reRender(model, poseStack, bufferSource, item, GLOW_EYES,
                        bufferSource.getBuffer(GLOW_EYES), 0.0F, LightTexture.FULL_BRIGHT, packedOverlay, glowCol);
            }
        } finally {
            r.activeGlowBoost = prevBoost;
            r.activePhantomMode = prevPhantom;
            r.activeColorPacked = prevColor;
        }
    }

    @Override
    public RenderType getRenderType(FrostSoulSwordItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return BASE_CUTOUT;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (transformType == ItemDisplayContext.GUI) {
            renderCrispGuiIcon(stack, poseStack, bufferSource);
            return;
        }
        super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
    }

    private static void renderCrispGuiIcon(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource) {
        poseStack.pushPose();
        VertexConsumer vc = ItemRenderer.getFoilBufferDirect(bufferSource, GUI_ICON_TYPE, true, stack.hasFoil());
        PoseStack.Pose pose = poseStack.last();
        float z = 0.5F;
        vc.addVertex(pose, 0.0F, 0.0F, z).setColor(255, 255, 255, 255).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 1.0F, 0.0F, z).setColor(255, 255, 255, 255).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 1.0F, 1.0F, z).setColor(255, 255, 255, 255).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 0.0F, 1.0F, z).setColor(255, 255, 255, 255).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        poseStack.popPose();
    }

    private static final class FrostSwordSelectiveGlowLayer extends GeoRenderLayer<FrostSoulSwordItem> {
        FrostSwordSelectiveGlowLayer(FrostSoulSwordGeoRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, FrostSoulSwordItem animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource,
                           @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (!(getRenderer() instanceof FrostSoulSwordGeoRenderer r)) return;
            float boost = Mth.clamp(0.84F + r.activeGlowBoost * 0.16F, 0.0F, 1.0F);
            int ch = Mth.clamp(Math.round(255.0F * boost), 0, 255);
            int packedCol = FastColor.ARGB32.color(255, ch, ch, ch);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, GLOW_EYES,
                    bufferSource.getBuffer(GLOW_EYES), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedCol);
        }
    }
}

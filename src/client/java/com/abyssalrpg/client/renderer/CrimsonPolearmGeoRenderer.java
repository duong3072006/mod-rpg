package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.model.CrimsonPolearmGeoModel;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoItemRenderer sạch cho **Crimson Moon's Semblance (`crimson_polearm` — Arlecchino)**:
 * - `AutoGlowingGeoLayer`: phát sáng full-bright chọn lọc cho lưỡi hái năng lượng Huyết Nguyệt (`scythe_blade_glow`)
 *   và mắt chữ thập đỏ ở đầu thương (`crimson_polearm_model_glowmask.png`).
 * - Điều khiển bản lề `scythe_hinge` (`[0, 18, 0]`) mượt theo đường cong `easeOutBack` (`0.32s`) trên mọi góc nhìn
 *   (1st-person, F5 Front, F5 Back, Hotbar GUI & Ground) mà giữ nguyên trục cán thương `0%` drift!
 * - Renderer F5 sạch 100%: không chèn xoay/dịch chuyển lệch tâm ẩn.
 */
public final class CrimsonPolearmGeoRenderer extends GeoItemRenderer<CrimsonPolearmItem> {
    private static int currentRenderEntityId = -1;

    private float activeScytheScale = 0.0F;
    private float activeScytheTiltRad = 0.0F;

    public CrimsonPolearmGeoRenderer() {
        super(new CrimsonPolearmGeoModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    public static void setCurrentRenderEntityId(int entityId) {
        currentRenderEntityId = entityId;
    }

    @Override
    public RenderType getRenderType(CrimsonPolearmItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        int entityId = currentRenderEntityId;
        if (entityId == -1) {
            var lp = Minecraft.getInstance().player;
            if (lp != null && lp.getMainHandItem() == stack) {
                entityId = lp.getId();
            }
        }

        boolean isDisplayOnly = (transformType == ItemDisplayContext.GUI
                || transformType == ItemDisplayContext.GROUND
                || transformType == ItemDisplayContext.FIXED
                || transformType == ItemDisplayContext.HEAD
                || transformType == ItemDisplayContext.NONE);

        float prevScale = this.activeScytheScale;
        float prevTilt = this.activeScytheTiltRad;
        if (isDisplayOnly) {
            this.activeScytheScale = CrimsonPolearmItem.isScytheForm(stack) ? 1.0F : 0.0F;
            this.activeScytheTiltRad = 0.0F;
        } else {
            this.activeScytheScale = CrimsonPolearmAnimManager.getScytheHingeScale(entityId, stack, partialTick);
            this.activeScytheTiltRad = CrimsonPolearmAnimManager.getScytheHingeTiltRad(entityId, stack, partialTick);
        }

        boolean isFirstPerson = (transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);

        poseStack.pushPose();
        try {
            if (isFirstPerson) {
                poseStack.translate(0.5F, 0.5F, 0.5F);
                poseStack.translate(0.18F, -0.26F, -0.22F);
                poseStack.mulPose(Axis.YP.rotationDegrees(186.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(6.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(10.0F));
                poseStack.translate(-0.5F, -0.5F, -0.5F);
            }
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } finally {
            poseStack.popPose();
            this.activeScytheScale = prevScale;
            this.activeScytheTiltRad = prevTilt;
        }
    }

    @Override
    public void renderRecursively(PoseStack poseStack, CrimsonPolearmItem animatable, GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        if ("scythe_hinge".equals(bone.getName())) {
            float sc = this.activeScytheScale;
            if (sc <= 0.004F) {
                return;
            }
            float oldSx = bone.getScaleX();
            float oldSy = bone.getScaleY();
            float oldSz = bone.getScaleZ();
            float oldRx = bone.getRotX();
            bone.setScaleX(oldSx * sc);
            bone.setScaleY(oldSy * sc);
            bone.setScaleZ(oldSz * sc);
            bone.setRotX(oldRx + this.activeScytheTiltRad);
            try {
                super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                        isReRender, partialTick, packedLight, packedOverlay, colour);
            } finally {
                bone.setScaleX(oldSx);
                bone.setScaleY(oldSy);
                bone.setScaleZ(oldSz);
                bone.setRotX(oldRx);
            }
            return;
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, colour);
    }
}

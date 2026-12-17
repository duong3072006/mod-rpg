package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.bluerose.BlueRoseComboState;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.bluerose.BlueRoseScabbardRenderHelper;
import com.abyssalrpg.client.anim.nightsky.NightSkyComboState;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * `RenderLayer` đăng ký lên `PlayerRenderer` vẽ **Vỏ Kiếm Chéo Chữ X Sau Lưng chuẩn Kirito (SAO: Alicization)**:
 * - **Vỏ Night-Sky (`night_sky_scabbard`):** Áp sát sau lưng (`Z = +0.165F`), nghiêng chéo `+32°` (chuôi nhô trên **vai phải**).
 * - **Vỏ Blue Rose (`blue_rose_scabbard`):** Áp sát sau lưng (`Z = +0.195F`), nghiêng chéo `-32°` (chuôi Hoa Hồng Băng nhô trên **vai trái**).
 * - Bám trực tiếp `playerModel.body.translateAndRotate(poseStack)` nên **0% xuyên bụng, đùi hay chân khi chạy Sprint (`torsoPitch +24°`)!**
 * - Thanh nào đang cầm trên tay -> vỏ sau lưng tương ứng là **vỏ rỗng**; thanh nào cất trên hotbar hoặc bấm `[G]` tra vỏ ->
 *   hiển thị chuôi kiếm tra gọn khít trong miệng vỏ sau lưng!
 */
public final class BlueRoseScabbardFeatureRenderer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public BlueRoseScabbardFeatureRenderer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
            AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
            float ageInTicks, float netHeadYaw, float headPitch) {
        if (!player.isAlive() || player.isSpectator() || player.isInvisible()) {
            return;
        }

        ItemStack nightSkyStack = NightSkyComboState.findNightSkyStack(player);
        ItemStack blueRoseStack = BlueRoseComboState.findBlueRoseStack(player);
        if (nightSkyStack.isEmpty() && blueRoseStack.isEmpty()) {
            return;
        }

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        float sprintBlend = 0.0F;
        if (main.is(ModItems.NIGHT_SKY_BLADE)) {
            sprintBlend = NightSkyMixinBridge.getSprintBlend(player.getId(), partialTicks);
        } else if (main.is(ModItems.BLUE_ROSE_SWORD)) {
            sprintBlend = BlueRoseMixinBridge.getSprintBlend(player.getId(), partialTicks);
        } else {
            sprintBlend = NightSkyMixinBridge.getUnarmedSprintBlend(player.getId(), partialTicks);
        }

        poseStack.pushPose();
        this.getParentModel().body.translateAndRotate(poseStack);

        // Cape / Elytra Collision Fix:
        // - Wearing Elytra: hide back scabbards cleanly so blades never intersect Elytra wings.
        // - Wearing a visible Cape: hide empty scabbards while swords are drawn in hand, and dynamically pitch & push
        //   sheathed scabbards behind `capeX` so sheathed blades never clip through the cape!
        boolean wearingElytra = player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
        boolean wearingCape = !wearingElytra
                && player.isModelPartShown(PlayerModelPart.CAPE)
                && player.getSkin().capeTexture() != null;
        float capePitchDeg = wearingCape ? computeCapePitchDeg(player, partialTicks) : 0.0F;

        if (!wearingElytra) {
            poseStack.pushPose();
            if (wearingCape) {
                float extraZ = 0.095F + (capePitchDeg / 56.0F) * 0.14F;
                poseStack.translate(0.0F, 0.0F, extraZ);
                poseStack.mulPose(Axis.XP.rotationDegrees(capePitchDeg * 0.85F));
            }

            // 1. Vỏ Night-Sky Blade sau lưng (ẩn tuyệt đối lưỡi/chuôi trong bao khi đang cầm rút hoặc cắm kiếm [R]!)
            if (!nightSkyStack.isEmpty()) {
                boolean nsPlantingR = main.is(ModItems.NIGHT_SKY_BLADE)
                        && NightSkyMixinBridge.getActiveAction(player, partialTicks)
                                == com.abyssalrpg.client.anim.nightsky.NightSkyActionType.WEAPON_ART_2;
                boolean nsHeldDrawn = nsPlantingR
                        || (main.is(ModItems.NIGHT_SKY_BLADE)
                                && !NightSkyMixinBridge.isSwordInHipScabbard(player, partialTicks))
                        || (off.is(ModItems.NIGHT_SKY_BLADE)
                                && !NightSkyMixinBridge.shouldHideOffhandNightSky(player, partialTicks));
                boolean nsSheathed = !nsHeldDrawn;
                if (!wearingCape || nsSheathed) {
                    NightSkyBladeGeoRenderer.renderBackScabbard(
                            nightSkyStack, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                            nsSheathed, false, sprintBlend);
                    if (main.is(ModItems.NIGHT_SKY_BLADE) && off.is(ModItems.NIGHT_SKY_BLADE) && blueRoseStack.isEmpty()) {
                        NightSkyBladeGeoRenderer.renderBackScabbard(
                                off, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                                nsSheathed, true, sprintBlend);
                    }
                }
            }

            // 2. Vỏ Blue Rose Sword sau lưng (ẩn tuyệt đối lưỡi/chuôi trong bao khi đang cầm rút hoặc cắm kiếm [R]!)
            if (!blueRoseStack.isEmpty()) {
                boolean brPlantingR = main.is(ModItems.BLUE_ROSE_SWORD)
                        && BlueRoseMixinBridge.getActiveAction(player, partialTicks)
                                == com.abyssalrpg.client.anim.bluerose.BlueRoseActionType.WEAPON_ART_2;
                boolean brHeldDrawn = brPlantingR
                        || (main.is(ModItems.BLUE_ROSE_SWORD)
                                && !BlueRoseMixinBridge.isSwordInHipScabbard(player, partialTicks))
                        || (off.is(ModItems.BLUE_ROSE_SWORD)
                                && !BlueRoseMixinBridge.shouldHideOffhandBlueRose(player, partialTicks));
                boolean brSheathed = !brHeldDrawn && BlueRoseScabbardRenderHelper.isSwordSheathed(player, partialTicks);
                if (!wearingCape || brSheathed) {
                    BlueRoseSwordGeoRenderer.renderBackScabbard(
                            blueRoseStack, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                            brSheathed, false, sprintBlend);
                    if (main.is(ModItems.BLUE_ROSE_SWORD) && off.is(ModItems.BLUE_ROSE_SWORD) && nightSkyStack.isEmpty()) {
                        BlueRoseSwordGeoRenderer.renderBackScabbard(
                                off, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                                brSheathed, true, sprintBlend);
                    }
                }
            }
            poseStack.popPose();
        }

        // 3. Đôi Cánh Ý Niệm (Incarnation Wings — #FFD54F -> #FFF8E1, alpha 0.45, FULL_BRIGHT)
        //    gắn trực tiếp lên lưng playerModel.body (z + 3.5px) nên uốn lượn mềm mại theo mọi chuyển động nhân vật!
        com.abyssalrpg.client.renderer.vfx.KiritoVfxRenderer.renderIncarnationWings(
                poseStack, bufferSource, player, partialTicks, sprintBlend, limbSwingAmount);

        poseStack.popPose();
    }

    /** Matches vanilla `CapeLayer` angular pitch so sheathed back-scabbards track cleanly behind `capeX` without clipping. */
    private static float computeCapePitchDeg(AbstractClientPlayer player, float partialTicks) {
        double dx = Mth.lerp(partialTicks, player.xCloakO, player.xCloak)
                - Mth.lerp(partialTicks, player.xo, player.getX());
        double dy = Mth.lerp(partialTicks, player.yCloakO, player.yCloak)
                - Mth.lerp(partialTicks, player.yo, player.getY());
        double dz = Mth.lerp(partialTicks, player.zCloakO, player.zCloak)
                - Mth.lerp(partialTicks, player.zo, player.getZ());
        float bodyYaw = Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot);
        double sinY = Mth.sin(bodyYaw * Mth.DEG_TO_RAD);
        double cosY = -Mth.cos(bodyYaw * Mth.DEG_TO_RAD);
        float verticalLift = Mth.clamp((float) dy * 10.0F, -6.0F, 32.0F);
        float forwardSwing = Mth.clamp((float) (dx * sinY + dz * cosY) * 100.0F, 0.0F, 150.0F);
        return Mth.clamp(6.0F + forwardSwing * 0.5F + verticalLift, 6.0F, 56.0F);
    }
}

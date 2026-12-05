package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.bluerose.BlueRoseComboState;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.bluerose.BlueRoseScabbardRenderHelper;
import com.abyssalrpg.client.anim.nightsky.NightSkyComboState;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;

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
            NightSkyBladeGeoRenderer.renderBackScabbard(
                    nightSkyStack, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                    nsSheathed, false, sprintBlend);
            if (main.is(ModItems.NIGHT_SKY_BLADE) && off.is(ModItems.NIGHT_SKY_BLADE) && blueRoseStack.isEmpty()) {
                NightSkyBladeGeoRenderer.renderBackScabbard(
                        off, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                        nsSheathed, true, sprintBlend);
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
            BlueRoseSwordGeoRenderer.renderBackScabbard(
                    blueRoseStack, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                    brSheathed, false, sprintBlend);
            if (main.is(ModItems.BLUE_ROSE_SWORD) && off.is(ModItems.BLUE_ROSE_SWORD) && nightSkyStack.isEmpty()) {
                BlueRoseSwordGeoRenderer.renderBackScabbard(
                        off, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                        brSheathed, true, sprintBlend);
            }
        }

        // 3. Đôi Cánh Ý Niệm (Incarnation Wings — #FFD54F -> #FFF8E1, alpha 0.45, FULL_BRIGHT)
        //    gắn trực tiếp lên lưng playerModel.body nên uốn lượn mềm mại theo mọi chuyển động nhân vật!
        com.abyssalrpg.client.renderer.vfx.KiritoVfxRenderer.renderIncarnationWings(
                poseStack, bufferSource, player, partialTicks, sprintBlend, limbSwingAmount);

        poseStack.popPose();
    }
}

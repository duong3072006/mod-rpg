package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.bluerose.BlueRoseActionType;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;

/**
 * Bộ render Góc Nhìn Thứ Nhất (FPP) chuẩn **Kirito Compact Deep-Perspective (`scale = 0.55F`)**
 * cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)** — ủy quyền trọn vẹn sang
 * {@link NightSkyFirstPersonRigRenderer#renderKiritoFirstPerson} để đảm bảo trải nghiệm
 * Đơn Kiếm & Song Kiếm đồng bộ 100% giữa 2 thanh kiếm (0% che tâm ngắm `+`, 0% cọc thẳng đứng, 0% vỏ hông FPP).
 */
public final class BlueRoseFirstPersonRigRenderer {
    private BlueRoseFirstPersonRigRenderer() {}

    public static void render(AbstractClientPlayer player, ItemStack mainStack,
            float partialTicks, float pitch,
            PoseStack poseStack, MultiBufferSource buffer, int combinedLight) {
        if (player.isInvisible()) {
            return;
        }
        int id = player.getId();
        ItemStack offStack = player.getOffhandItem();
        boolean dualWield = BlueRoseMixinBridge.isDualWielding(player);
        boolean swordInScabbard = BlueRoseMixinBridge.isSwordInHipScabbard(player, partialTicks);
        float guard = BlueRoseMixinBridge.getGuardBlend(id, partialTicks);
        float overhead = BlueRoseMixinBridge.getGuardOverheadBlend(id, partialTicks);
        float sprint = BlueRoseMixinBridge.getSprintBlend(id, partialTicks);
        float sheathe = BlueRoseMixinBridge.getSheatheBlend(id, partialTicks);
        float actionAlpha = BlueRoseMixinBridge.getActionProgress(player);
        BlueRoseActionType blueAct = BlueRoseMixinBridge.getActiveAction(player);
        NightSkyActionType mappedAct = (blueAct != null) ? blueAct.toNightSkyAction() : null;

        NightSkyFirstPersonRigRenderer.renderKiritoFirstPerson(
                player, mainStack, offStack, dualWield, swordInScabbard,
                guard, overhead, sprint, sheathe, mappedAct, actionAlpha,
                poseStack, buffer, combinedLight);
    }
}

package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.bluerose.BlueRoseActionType;
import com.abyssalrpg.client.anim.bluerose.BlueRoseComboState;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Bộ render Góc Nhìn Thứ Nhất (FPP) chuẩn **Kirito 60+ FPS Zero-Allocation**
 * cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)** — ủy quyền trọn vẹn sang
 * {@link NightSkyFirstPersonRigRenderer#renderKiritoFirstPerson} kèm Pose-to-Pose combo hold,
 * 7-tick blendOut, Camera Sway, Strafe Tilt & Quán tính mũi kiếm!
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
        float walkBlend = BlueRoseMixinBridge.getWalkBlend(id, partialTicks);
        float guard = BlueRoseMixinBridge.getGuardBlend(id, partialTicks);
        float overhead = BlueRoseMixinBridge.getGuardOverheadBlend(id, partialTicks);
        float sprint = BlueRoseMixinBridge.getSprintBlend(id, partialTicks);
        float sheathe = BlueRoseMixinBridge.getSheatheBlend(id, partialTicks);

        Optional<BlueRoseComboState.ActiveAction> poseAct = BlueRoseMixinBridge.getPoseAction(player, partialTicks);
        BlueRoseActionType blueAct = poseAct.map(BlueRoseComboState.ActiveAction::action).orElse(null);
        NightSkyActionType mappedAct = (blueAct != null) ? blueAct.toNightSkyAction() : null;
        float actionAlpha = poseAct.map(BlueRoseComboState.ActiveAction::progress).orElse(0.0F);
        float recoveryBlendOut = poseAct.map(BlueRoseComboState.ActiveAction::recoveryBlendOut).orElse(1.0F);

        float rPitchLag = BlueRoseMixinBridge.getRightBladePitchLag(id, partialTicks);
        float rRollLag = BlueRoseMixinBridge.getRightBladeRollLag(id, partialTicks);
        float lPitchLag = BlueRoseMixinBridge.getLeftBladePitchLag(id, partialTicks);
        float lRollLag = BlueRoseMixinBridge.getLeftBladeRollLag(id, partialTicks);

        NightSkyFirstPersonRigRenderer.renderKiritoFirstPerson(
                player, mainStack, offStack, false, dualWield, swordInScabbard, partialTicks,
                walkBlend, guard, overhead, sprint, sheathe,
                mappedAct, actionAlpha, recoveryBlendOut,
                rPitchLag, rRollLag, lPitchLag, lRollLag,
                poseStack, buffer, combinedLight);
    }
}

package com.abyssalrpg.client.mixin;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.ExcaliburAnimManager;
import com.abyssalrpg.client.anim.KatanaAnimManager;
import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.registry.ModItems;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * All-Perspectives (1st, 2nd F5-Back & 3rd F5-Front) Zero-Jitter Weapon
 * View-Bob Suppression + FOV Mixin (`GameRenderer`).
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    Minecraft minecraft;

    @Unique
    private static boolean abyssalrpg$isHoldingCustomWeapon(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.is(ModItems.DUAL_KNIFE)
                || main.is(ModItems.TOGETSU)
                || main.is(ModItems.EXCALIBUR)
                || main.is(ModItems.KATANA)
                || main.is(ModItems.SEA_TRIDENT)
                || main.is(ModItems.MURAMASA)
                || main.is(ModItems.CRIMSON_POLEARM)
                || main.is(ModItems.NIGHT_SKY_BLADE)
                || off.is(ModItems.NIGHT_SKY_BLADE)
                || main.is(ModItems.BLUE_ROSE_SWORD)
                || off.is(ModItems.BLUE_ROSE_SWORD)
                || main.is(ModItems.MUMEI);
    }

    /**
     * QUY TẮC CHỐNG RUNG TUYỆT ĐỐI (CẢ GÓC NHÌN 1, 2 VÀ 3):
     * Hủy trực tiếp `GameRenderer.bobView` ngay đầu hàm khi cầm bất kỳ vũ khí
     * custom nào ->
     * triệt tiêu 100% rung bước đi trong cả `renderItemInHand` (góc nhìn 1) lẫn
     * `renderLevel` (góc nhìn 2 & 3 F5)!
     */
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$suppressCustomWeaponViewBob(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        LocalPlayer player = this.minecraft.player;
        if (player != null && abyssalrpg$isHoldingCustomWeapon(player)) {
            ci.cancel();
        }
    }

    /**
     * Độ nghiêng camera cực nhẹ (±1.2° camera roll) ở các đòn kết liễu góc nhìn thứ nhất
     * CHỈ dành cho Night Sky Sword & Blue Rose Sword (không ảnh hưởng bất kỳ vũ khí nào khác!).
     */
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void abyssalrpg$applyKiritoFinisherCameraRoll(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        LocalPlayer player = this.minecraft.player;
        if (player == null || !this.minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        FullBodyPose pose = null;
        float age = player.tickCount + partialTicks;
        float limbPos = player.walkAnimation.position(partialTicks);
        float limbSpd = player.walkAnimation.speed(partialTicks);
        if (main.is(ModItems.NIGHT_SKY_BLADE)) {
            pose = NightSkyMixinBridge.evaluateFullBodyPose(player, partialTicks, limbPos, limbSpd, age);
        } else if (main.is(ModItems.BLUE_ROSE_SWORD)) {
            pose = BlueRoseMixinBridge.evaluateFullBodyPose(player, partialTicks, limbPos, limbSpd, age);
        }
        if (pose != null && Math.abs(pose.firstPersonCameraRollDeg) > 0.02F) {
            float clampedRoll = Mth.clamp(pose.firstPersonCameraRollDeg, -1.2F, +1.2F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(clampedRoll));
        }
    }

    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double abyssalrpg$applyFlashDashFov(double original, Camera activeRenderInfo, float partialTicks,
            boolean useFOVSetting) {
        if (!useFOVSetting) {
            return original;
        }
        LocalPlayer player = this.minecraft.player;
        if (player == null) {
            return original;
        }
        // Vanilla-identical 15% smooth FOV zoom when drawing Ancient Gem Bow (vanilla only checks Items.BOW!)
        if (player.isUsingItem() && player.getUseItem().is(ModItems.ANCIENT_GEM_BOW)) {
            float usedTicks = (player.getUseItem().getUseDuration(player) - player.getUseItemRemainingTicks()) + partialTicks;
            float g = Mth.clamp(usedTicks / 20.0F, 0.0F, 1.0F);
            g *= g;
            return Mth.clamp(original * (1.0 - g * 0.15), 35.0, 125.0);
        }
        if (!WeaponsConfig.get().dashFovEffect) {
            return original;
        }
        // Kiểm tra nhanh vũ khí đang cầm trên tay chính/phụ: 0 lookup & 0 tính pose khi cầm vật phẩm vanilla!
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        FullBodyPose pose = null;
        float age = player.tickCount + partialTicks;
        if (main.is(ModItems.DUAL_KNIFE)) {
            pose = DualBladeAnimManager.evaluatePose(player, partialTicks, 0.0F, age);
        } else if (main.is(ModItems.TOGETSU)) {
            pose = TogetsuAnimManager.evaluatePose(player, partialTicks, 0.0F, age);
        } else if (main.is(ModItems.EXCALIBUR)) {
            pose = ExcaliburAnimManager.evaluatePose(player, partialTicks, 0.0F, age);
        } else if (main.is(ModItems.KATANA)) {
            pose = KatanaAnimManager.evaluatePose(player, partialTicks, 0.0F, age);
        } else if (main.is(ModItems.MURAMASA)) {
            pose = MuramasaAnimManager.evaluatePose(player, partialTicks, 0.0F, age);
        } else if (main.is(ModItems.CRIMSON_POLEARM)) {
            pose = CrimsonPolearmAnimManager.evaluatePose(player, partialTicks, 0.0F, age);
        }
        if (pose == null && (main.is(ModItems.NIGHT_SKY_BLADE) || off.is(ModItems.NIGHT_SKY_BLADE))) {
            pose = NightSkyMixinBridge.evaluateFullBodyPose(player, partialTicks, 0.0F, age);
        }
        if (pose == null && (main.is(ModItems.BLUE_ROSE_SWORD) || off.is(ModItems.BLUE_ROSE_SWORD))) {
            pose = BlueRoseMixinBridge.evaluateFullBodyPose(player, partialTicks, 0.0F, age);
        }
        if (pose == null || Math.abs(pose.fovOffsetDeg) < 0.05F) {
            return original;
        }
        return Mth.clamp(original + pose.fovOffsetDeg, 35.0, 125.0);
    }
}

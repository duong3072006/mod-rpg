package com.abyssalrpg.client.mixin;

import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimState;
import com.abyssalrpg.client.anim.KatanaAnimManager;
import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.client.anim.SeaWeaponsAnimManager;
import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.renderer.DualBladeGeoRenderer;
import com.abyssalrpg.client.renderer.ExcaliburFirstPersonRigRenderer;
import com.abyssalrpg.client.renderer.ExcaliburGeoRenderer;
import com.abyssalrpg.client.renderer.KatanaItemRenderer;
import com.abyssalrpg.client.renderer.MuramasaGeoRenderer;
import com.abyssalrpg.client.renderer.SeaTridentGeoRenderer;
import com.abyssalrpg.client.renderer.TogetsuGeoRenderer;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.combat.MuramasaMoveType;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import com.abyssalrpg.combat.TogetsuMoveType;
import com.abyssalrpg.registry.ModItems;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * First-Person 5-Hit Pose Hold + Sprint Thrust + Air Slash Mixin
 * (`ItemInHandRenderer` v2):
 * - Nhân bản cặp song đao 2 tay khi tay phụ trống.
 * - Tăng mạnh biên độ vung + đồng bộ 3 pha Pose Hold (`0%->40%` bùng nổ,
 * `40%->80%` giữ dáng rõ, `80%->100%` thu)
 * để cả 5 nhịp phân biệt tức thì ngay cả ở góc nhìn Thứ 1 không cần bật F5!
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Shadow
    private float mainHandHeight;

    @Shadow
    private float oMainHandHeight;

    @Shadow
    private float offHandHeight;

    @Shadow
    private float oOffHandHeight;

    @Shadow
    private ItemStack mainHandItem;

    @Shadow
    private ItemStack offHandItem;

    @Unique
    private boolean abyssalrpg$wasHoldingCustomWeapon;

    @Unique
    private boolean abyssalrpg$wasHoldingExcalibur;

    @Unique
    private boolean abyssalrpg$savedBob;

    @Unique
    private float abyssalrpg$savedXBobO;

    @Unique
    private float abyssalrpg$savedXBob;

    @Unique
    private float abyssalrpg$savedYBobO;

    @Unique
    private float abyssalrpg$savedYBob;

    @Unique
    private static boolean abyssalrpg$isCustomWeapon(ItemStack stack) {
        return stack.is(ModItems.DUAL_KNIFE)
                || stack.is(ModItems.TOGETSU)
                || stack.is(ModItems.EXCALIBUR)
                || stack.is(ModItems.KATANA)
                || stack.is(ModItems.SEA_TRIDENT)
                || stack.is(ModItems.MURAMASA);
    }

    @Unique
    private boolean abyssalrpg$wasOffhandExcalibur;

    @Unique
    private boolean abyssalrpg$wasHoldingKatana;

    @Unique
    private boolean abyssalrpg$lockKatanaEquip;

    @Unique
    private boolean abyssalrpg$wasHoldingTogetsu;

    @Unique
    private boolean abyssalrpg$wasTogetsuFused;

    @Unique
    private boolean abyssalrpg$wasHoldingDualKnife;

    @Unique
    private int abyssalrpg$lastSelectedSlot = -1;

    @org.spongepowered.asm.mixin.injection.Inject(method = "tick", at = @At("HEAD"))
    private void abyssalrpg$captureExcaliburBeforeTick(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        this.abyssalrpg$wasHoldingCustomWeapon = abyssalrpg$isCustomWeapon(this.mainHandItem);
        this.abyssalrpg$wasHoldingExcalibur = this.mainHandItem.is(ModItems.EXCALIBUR);
        this.abyssalrpg$wasOffhandExcalibur = this.offHandItem.is(ModItems.EXCALIBUR);
        this.abyssalrpg$wasHoldingKatana = this.mainHandItem.is(ModItems.KATANA);
        this.abyssalrpg$wasHoldingTogetsu = this.mainHandItem.is(ModItems.TOGETSU);
        this.abyssalrpg$wasHoldingDualKnife = this.mainHandItem.is(ModItems.DUAL_KNIFE);
        this.abyssalrpg$wasTogetsuFused = this.abyssalrpg$wasHoldingTogetsu
                && com.abyssalrpg.item.TogetsuItem.isFused(this.mainHandItem);

        // Chặn trước mọi xung tụt tay do đổi reference ItemStack ngay đầu tick!
        net.minecraft.client.player.LocalPlayer lp = net.minecraft.client.Minecraft.getInstance().player;
        if (lp != null && lp.getInventory().selected == this.abyssalrpg$lastSelectedSlot) {
            ItemStack held = lp.getMainHandItem();
            if (this.abyssalrpg$wasHoldingExcalibur && held.is(ModItems.EXCALIBUR)) {
                this.mainHandItem = held;
                this.mainHandHeight = 1.0F;
                this.oMainHandHeight = 1.0F;
            }
            if (this.abyssalrpg$wasHoldingKatana && held.is(ModItems.KATANA)) {
                this.mainHandItem = held;
                this.mainHandHeight = 1.0F;
                this.oMainHandHeight = 1.0F;
            }
            if (this.abyssalrpg$wasHoldingDualKnife && held.is(ModItems.DUAL_KNIFE)) {
                this.mainHandItem = held;
                this.mainHandHeight = 1.0F;
                this.oMainHandHeight = 1.0F;
            }
            ItemStack offHeld = lp.getOffhandItem();
            if (this.abyssalrpg$wasOffhandExcalibur && offHeld.is(ModItems.EXCALIBUR)) {
                this.offHandItem = offHeld;
                this.offHandHeight = 1.0F;
                this.oOffHandHeight = 1.0F;
            }
        }
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "tick", at = @At("TAIL"))
    private void abyssalrpg$stabilizeExcaliburHandHeight(
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        net.minecraft.client.player.LocalPlayer lp = net.minecraft.client.Minecraft.getInstance().player;
        if (lp == null) {
            this.abyssalrpg$lastSelectedSlot = -1;
            return;
        }
        int curSlot = lp.getInventory().selected;
        boolean sameSlot = (curSlot == this.abyssalrpg$lastSelectedSlot);
        this.abyssalrpg$lastSelectedSlot = curSlot;
        ItemStack held = lp.getMainHandItem();
        ItemStack offHeld = lp.getOffhandItem();

        if (sameSlot && this.abyssalrpg$wasHoldingCustomWeapon
                && abyssalrpg$isCustomWeapon(held)
                && held.getItem() == this.mainHandItem.getItem()) {
            // QUY TẮC CHỐNG RUNG 0%: Khóa cứng cả tay phải & tay phụ (0 tụt tay, 0 giật khi cập nhật cooldown/NBT/đỡ đòn!)
            this.mainHandItem = held;
            this.mainHandHeight = 1.0F;
            this.oMainHandHeight = 1.0F;
            if (offHeld.isEmpty()) {
                this.offHandHeight = 1.0F;
                this.oOffHandHeight = 1.0F;
            }
            this.abyssalrpg$lockKatanaEquip = held.is(ModItems.KATANA);
        } else {
            this.abyssalrpg$lockKatanaEquip = false;
        }

        if (this.abyssalrpg$wasOffhandExcalibur && offHeld.is(ModItems.EXCALIBUR)) {
            this.offHandItem = offHeld;
            this.offHandHeight = 1.0F;
            this.oOffHandHeight = 1.0F;
        }
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$preventSwordUseDip(InteractionHand hand,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (hand == InteractionHand.MAIN_HAND
                && (this.mainHandItem.is(ModItems.EXCALIBUR)
                || this.mainHandItem.is(ModItems.TOGETSU)
                || this.mainHandItem.is(ModItems.KATANA)
                || this.mainHandItem.is(ModItems.DUAL_KNIFE)
                || this.mainHandItem.is(ModItems.SEA_TRIDENT)
                || this.mainHandItem.is(ModItems.MURAMASA))) {
            ci.cancel();
        } else if (hand == InteractionHand.OFF_HAND && this.offHandItem.is(ModItems.EXCALIBUR)) {
            ci.cancel();
        }
    }

    /**
     * QUY TẮC CHỐNG RUNG 0%: Triệt tiêu hoàn toàn độ trễ lắc chuột (`xBob/yBob`) của Vanilla trong
     * `renderHandsWithItems` khi đang cầm vũ khí custom -> vũ khí đứng im chắc tay khi xoay góc nhìn!
     */
    @org.spongepowered.asm.mixin.injection.Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void abyssalrpg$lockCameraSwayBeforeHands(
            float partialTicks, PoseStack poseStack,
            net.minecraft.client.renderer.MultiBufferSource.BufferSource buffer,
            net.minecraft.client.player.LocalPlayer player, int combinedLight,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        this.abyssalrpg$savedBob = false;
        if (player != null && abyssalrpg$isCustomWeapon(player.getMainHandItem())) {
            this.abyssalrpg$savedXBobO = player.xBobO;
            this.abyssalrpg$savedXBob = player.xBob;
            this.abyssalrpg$savedYBobO = player.yBobO;
            this.abyssalrpg$savedYBob = player.yBob;
            float vx = player.getViewXRot(partialTicks);
            float vy = player.getViewYRot(partialTicks);
            player.xBobO = vx;
            player.xBob = vx;
            player.yBobO = vy;
            player.yBob = vy;
            this.abyssalrpg$savedBob = true;
        }
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void abyssalrpg$restoreCameraSwayAfterHands(
            float partialTicks, PoseStack poseStack,
            net.minecraft.client.renderer.MultiBufferSource.BufferSource buffer,
            net.minecraft.client.player.LocalPlayer player, int combinedLight,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (this.abyssalrpg$savedBob && player != null) {
            player.xBobO = this.abyssalrpg$savedXBobO;
            player.xBob = this.abyssalrpg$savedXBob;
            player.yBobO = this.abyssalrpg$savedYBobO;
            player.yBob = this.abyssalrpg$savedYBob;
            this.abyssalrpg$savedBob = false;
        }
    }

    @WrapOperation(method = "renderHandsWithItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void abyssalrpg$renderDualBladeBothHands(
            ItemInHandRenderer instance,
            AbstractClientPlayer player,
            float partialTicks,
            float pitch,
            InteractionHand hand,
            float swingProgress,
            ItemStack stack,
            float equippedProgress,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int combinedLight,
            Operation<Void> original) {
        ItemStack mainStack = player.getMainHandItem();
        boolean dualWieldActive = mainStack.is(ModItems.DUAL_KNIFE) && player.getOffhandItem().isEmpty();
        boolean togetsuActive = mainStack.is(ModItems.TOGETSU) && player.getOffhandItem().isEmpty();
        boolean excaliburActive = (hand == InteractionHand.MAIN_HAND) && stack.is(ModItems.EXCALIBUR);
        boolean katanaActive = (hand == InteractionHand.MAIN_HAND) && stack.is(ModItems.KATANA);
        boolean seaActive = mainStack.is(ModItems.SEA_TRIDENT)
                && (hand == InteractionHand.MAIN_HAND || player.getOffhandItem().isEmpty());
        boolean muramasaActive = mainStack.is(ModItems.MURAMASA)
                && (hand == InteractionHand.MAIN_HAND || player.getOffhandItem().isEmpty());

        if (muramasaActive) {
            boolean isOffhand = (hand == InteractionHand.OFF_HAND);
            ItemStack effectiveStack = isOffhand ? mainStack : stack;
            float effectiveEquip = isOffhand
                    ? (1.0F - Mth.lerp(partialTicks, this.oMainHandHeight, this.mainHandHeight))
                    : equippedProgress;
            float alpha = MuramasaAnimManager.getActionProgress(player.getId(), partialTicks);
            MuramasaMoveType move = MuramasaAnimManager.getMoveType(player.getId());
            float sprint = MuramasaAnimManager.getSprintBlend(player.getId(), partialTicks);

            poseStack.pushPose();
            if (alpha > 0.001F) {
                float ret = (alpha > 0.78F) ? (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.78F) / 0.22F)) : 1.0F;
                switch (move) {
                    case COMBO_1 -> {
                        if (!isOffhand) {
                            float rise = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.16F, 0.0F, 1.0F));
                            float sweep = DualBladeAnimState.easeInOutCubic(Mth.clamp((alpha - 0.12F) / 0.44F, 0.0F, 1.0F));
                            poseStack.translate(
                                    Mth.lerp(sweep, 0.24F * rise, -0.74F) * ret,
                                    Mth.lerp(sweep, 0.24F * rise, -0.26F) * ret,
                                    Mth.lerp(sweep, -0.06F * rise, -0.34F) * ret);
                            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, -28.0F * rise, 80.0F) * ret));
                            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(sweep, 16.0F * rise, -64.0F) * ret));
                            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(sweep, -18.0F * rise, 52.0F) * ret));
                        } else {
                            poseStack.translate(-0.08F * ret, -0.05F * ret, 0.08F * ret);
                        }
                    }
                    case COMBO_2 -> {
                        if (!isOffhand) {
                            float enter = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.10F, 0.0F, 1.0F));
                            float sweep = DualBladeAnimState.easeInOutCubic(Mth.clamp((alpha - 0.08F) / 0.46F, 0.0F, 1.0F));
                            float startScale = Mth.lerp(enter, 0.85F, 1.0F);
                            poseStack.translate(
                                    Mth.lerp(sweep, -0.74F * startScale, 0.38F) * ret,
                                    Mth.lerp(sweep, -0.26F * startScale, 0.22F) * ret,
                                    Mth.lerp(sweep, -0.34F * startScale, -0.24F) * ret);
                            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, 80.0F * startScale, -54.0F) * ret));
                            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(sweep, -64.0F * startScale, -22.0F) * ret));
                            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(sweep, 52.0F * startScale, -62.0F) * ret));
                        } else {
                            poseStack.translate(-0.06F * ret, -0.04F * ret, 0.06F * ret);
                        }
                    }
                    case COMBO_3 -> {
                        if (!isOffhand) {
                            float wind = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.16F, 0.0F, 1.0F));
                            float sweep = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.14F) / 0.44F, 0.0F, 1.0F));
                            poseStack.translate(
                                    Mth.lerp(sweep, 0.34F * wind, -0.82F) * ret,
                                    Mth.lerp(sweep, 0.06F * wind, -0.10F) * ret,
                                    Mth.lerp(sweep, -0.10F * wind, -0.38F) * ret);
                            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, -46.0F * wind, 92.0F) * ret));
                            poseStack.mulPose(Axis.XP.rotationDegrees(-74.0F * ret));
                            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(sweep, -36.0F * wind, 78.0F) * ret));
                        } else {
                            poseStack.translate(-0.10F * ret, -0.08F * ret, 0.10F * ret);
                        }
                    }
                    case IAIJUTSU_DRAW -> {
                        if (alpha < 0.30F) {
                            float c = DualBladeAnimState.easeOutCubic(alpha / 0.30F);
                            if (!isOffhand) {
                                poseStack.translate(-0.56F * c, -0.18F * c, -0.18F * c);
                                poseStack.mulPose(Axis.YP.rotationDegrees(62.0F * c));
                                poseStack.mulPose(Axis.XP.rotationDegrees(-46.0F * c));
                                poseStack.mulPose(Axis.ZP.rotationDegrees(48.0F * c));
                            } else {
                                poseStack.translate(0.24F * c, 0.06F * c, -0.18F * c);
                                poseStack.mulPose(Axis.YP.rotationDegrees(-24.0F * c));
                            }
                        } else {
                            float draw = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.30F) / 0.26F, 0.0F, 1.0F));
                            if (!isOffhand) {
                                poseStack.translate(
                                        Mth.lerp(draw, -0.68F, 0.44F) * ret,
                                        Mth.lerp(draw, -0.18F, 0.08F) * ret,
                                        Mth.lerp(draw, -0.18F, -0.36F) * ret);
                                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(draw, 72.0F, -78.0F) * ret));
                                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(draw, -46.0F, -64.0F) * ret));
                                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(draw, 48.0F, -76.0F) * ret));
                            } else {
                                poseStack.translate(
                                        Mth.lerp(draw, 0.24F, -0.12F) * ret,
                                        Mth.lerp(draw, 0.06F, -0.10F) * ret,
                                        Mth.lerp(draw, -0.18F, 0.12F) * ret);
                            }
                        }
                    }
                    case BLOOD_OATH_AWAKEN -> {
                        float b = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.38F, 0.0F, 1.0F));
                        float side = isOffhand ? -1.0F : 1.0F;
                        poseStack.translate(side * 0.18F * b * ret, -0.10F * b * ret, -0.08F * ret);
                        poseStack.mulPose(Axis.ZP.rotationDegrees(side * -22.0F * b * ret));
                    }
                }
            } else if (sprint > 0.001F) {
                if (!isOffhand) {
                    poseStack.translate(0.06F * sprint, -0.06F * sprint, 0.06F * sprint);
                    poseStack.mulPose(Axis.XP.rotationDegrees(14.0F * sprint));
                } else {
                    poseStack.translate(-0.04F * sprint, -0.04F * sprint, 0.04F * sprint);
                }
            }
            // Tắt hoàn toàn vanilla swingProgress & equip bob cho Muramasa -> 0 giật khung cuối đòn chém!
            float effectiveSwing = 0.0F;
            float finalEquip = (alpha > 0.001F) ? 0.0F : effectiveEquip;
            MuramasaGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, effectiveStack,
                        finalEquip, poseStack, buffer, combinedLight);
            } finally {
                MuramasaGeoRenderer.setCurrentRenderEntityId(-1);
                poseStack.popPose();
            }
            return;
        }

        if (seaActive) {
            boolean isOffhand = (hand == InteractionHand.OFF_HAND);
            ItemStack effectiveStack = isOffhand ? mainStack : stack;
            float effectiveEquip = isOffhand
                    ? (1.0F - Mth.lerp(partialTicks, this.oMainHandHeight, this.mainHandHeight))
                    : equippedProgress;
            float alpha = SeaWeaponsAnimManager.getActionProgress(player.getId(), partialTicks);
            SeaWeaponsMoveType move = SeaWeaponsAnimManager.getMoveType(player.getId());
            float sprint = SeaWeaponsAnimManager.getSprintBlend(player.getId(), partialTicks);

            poseStack.pushPose();
            if (alpha > 0.001F) {
                float ret = (alpha > 0.78F) ? (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.78F) / 0.22F)) : 1.0F;
                switch (move) {
                    case THRUST_1 -> {
                        if (!isOffhand) {
                            float thrust = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.14F) / 0.36F, 0.0F, 1.0F));
                            poseStack.translate(Mth.lerp(thrust, 0.12F, -0.18F) * ret, Mth.lerp(thrust, -0.06F, 0.06F) * ret,
                                    Mth.lerp(thrust, 0.16F, -0.62F) * ret);
                            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(thrust, 10.0F, -68.0F) * ret));
                        }
                    }
                    case SWEEP_2 -> {
                        if (!isOffhand) {
                            float sweep = DualBladeAnimState.easeInOutCubic(Mth.clamp((alpha - 0.10F) / 0.48F, 0.0F, 1.0F));
                            poseStack.translate(Mth.lerp(sweep, 0.28F, -0.78F) * ret, -0.14F * ret, -0.34F * ret);
                            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, -36.0F, 86.0F) * ret));
                            poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F * ret));
                            poseStack.mulPose(Axis.ZP.rotationDegrees(62.0F * ret));
                        }
                    }
                    case TRIDENT_SLAM_3 -> {
                        if (!isOffhand) {
                            float raise = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.26F, 0.0F, 1.0F));
                            float slam = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.24F) / 0.36F, 0.0F, 1.0F));
                            poseStack.translate(-0.18F * ret, Mth.lerp(slam, 0.36F * raise, -0.44F) * ret, -0.38F * ret);
                            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(slam, 28.0F * raise, -84.0F) * ret));
                        }
                    }
                    case LANTERN_TIDAL_WAVE -> {
                        // Đèn Lồng tay trái nâng cao rực sáng rồi đẩy mạnh về trước gọi SÓNG THẦN!
                        float raise = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.28F, 0.0F, 1.0F));
                        float surge = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.26F) / 0.34F, 0.0F, 1.0F));
                        if (isOffhand) {
                            poseStack.translate(Mth.lerp(surge, 0.20F * raise, 0.42F) * ret,
                                    Mth.lerp(surge, 0.36F * raise, 0.12F) * ret,
                                    Mth.lerp(surge, -0.14F * raise, -0.52F) * ret);
                            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(surge, -16.0F * raise, -38.0F) * ret));
                        } else {
                            poseStack.translate(0.14F * raise * ret, -0.12F * ret, 0.14F * ret);
                        }
                    }
                    case TRIDENT_WHIRLPOOL -> {
                        // Giơ Đinh Ba tay phải THẲNG LÊN TRỜI triệu hồi 5 Đinh Ba 3D rồi vung nhẹ chỉ lệnh!
                        float raise = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.24F, 0.0F, 1.0F));
                        float cmd = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.62F) / 0.20F, 0.0F, 1.0F));
                        if (!isOffhand) {
                            poseStack.translate(
                                    Mth.lerp(cmd, -0.16F * raise, -0.22F) * ret,
                                    Mth.lerp(cmd, 0.44F * raise, -0.10F) * ret,
                                    Mth.lerp(cmd, -0.16F * raise, -0.44F) * ret);
                            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cmd, -22.0F * raise, -8.0F) * ret));
                            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cmd, 24.0F * raise, -44.0F) * ret));
                        } else {
                            poseStack.translate(-0.08F * ret, 0.08F * raise * ret, -0.10F * ret);
                        }
                    }
                }
            } else if (sprint > 0.001F) {
                if (!isOffhand) {
                    poseStack.translate(0.08F * sprint, -0.08F * sprint, 0.08F * sprint);
                    poseStack.mulPose(Axis.XP.rotationDegrees(18.0F * sprint));
                } else {
                    poseStack.translate(-0.05F * sprint, -0.04F * sprint, -0.04F * sprint);
                }
            }
            float effectiveSwing = 0.0F;
            float finalEquip = (alpha > 0.001F) ? 0.0F : effectiveEquip;
            SeaTridentGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, effectiveStack,
                        finalEquip, poseStack, buffer, combinedLight);
            } finally {
                SeaTridentGeoRenderer.setCurrentRenderEntityId(-1);
                poseStack.popPose();
            }
            return;
        }

        if (katanaActive) {
            // Toàn bộ dáng Đỡ Chéo Cao, Tra Vỏ Iaido, Rút Kiếm, Combo 3 nhịp & Gạt Đòn góc nhìn thứ 1
            // được tính chuẩn trong Camera-Space quanh chuôi kiếm tại KatanaItemRenderer (không xoay lệch tâm Camera!).
            float alpha = KatanaAnimManager.getActionProgress(player.getId(), partialTicks);
            float guard = KatanaAnimManager.getGuardBlend(player.getId(), partialTicks);
            float sayaGuard = KatanaAnimManager.getSayaGuardBlend(player.getId(), partialTicks);
            float iaidoCharge = KatanaAnimManager.getIaidoChargeBlend(player.getId(), partialTicks);
            float effectiveSwing = 0.0F;
            float effectiveEquip = (this.abyssalrpg$lockKatanaEquip || alpha > 0.001F || guard > 0.05F || sayaGuard > 0.05F || iaidoCharge > 0.05F) ? 0.0F : equippedProgress;
            KatanaItemRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, stack,
                        effectiveEquip, poseStack, buffer, combinedLight);
            } finally {
                KatanaItemRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }

        if (excaliburActive) {
            // Kiến trúc đồng bộ 100% F5 ↔ Góc nhìn thứ nhất:
            // Hủy render Item Display JSON mặc định; vẽ trực tiếp cây xương 2 tay gập khuỷu, Excalibur 3D & vỏ Avalon 3D
            // của góc nhìn thứ ba ngay trước tầm mắt (ẩn đầu & thân, bù trừ offset Combat Idle/Blocking & Pitch Clamp 0.75f)!
            ExcaliburGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                ExcaliburFirstPersonRigRenderer.render(player, stack, partialTicks, pitch, poseStack, buffer, combinedLight);
            } finally {
                ExcaliburGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }
        // Khi tay chính đang cầm Excalibur và tay phụ trống -> không vẽ thêm cánh tay trái vanilla trùng lặp
        // vì ExcaliburFirstPersonRigRenderer đã vẽ đủ cả 2 cánh tay 2 khớp đồng bộ với F5!
        if (hand == InteractionHand.OFF_HAND && stack.isEmpty() && mainStack.is(ModItems.EXCALIBUR)) {
            return;
        }
        // Khi cầm Excalibur ở tay phụ: hủy hiệu ứng vung/nâng tay mặc định của vanilla (tương đương applyForgeHandTransform = true)!
        if (hand == InteractionHand.OFF_HAND && stack.is(ModItems.EXCALIBUR)) {
            ExcaliburGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, 0.0F, stack,
                        0.0F, poseStack, buffer, combinedLight);
            } finally {
                ExcaliburGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }

        if (!dualWieldActive && !togetsuActive) {
            original.call(instance, player, partialTicks, pitch, hand, swingProgress, stack,
                    equippedProgress, poseStack, buffer, combinedLight);
            return;
        }

        if (togetsuActive) {
            boolean isOffhand = (hand == InteractionHand.OFF_HAND);
            boolean fusedRender = TogetsuAnimManager.shouldRenderAsFused(player.getId(), mainStack, partialTicks);
            if (isOffhand && fusedRender) {
                // Dạng Đại Đao Song Nguyệt chỉ hiển thị 1 thanh Đại Đao khổng lồ duy nhất ở tay
                // phải!
                return;
            }
            ItemStack effectiveStack = isOffhand ? mainStack : stack;
            float effectiveEquip = isOffhand
                    ? (1.0F - Mth.lerp(partialTicks, this.oMainHandHeight, this.mainHandHeight))
                    : equippedProgress;

            float alpha = TogetsuAnimManager.getActionProgress(player.getId(), partialTicks);
            TogetsuMoveType move = TogetsuAnimManager.getMoveType(player.getId());
            float sprint = TogetsuAnimManager.getSprintBlend(player.getId(), partialTicks);
            float guard = fusedRender ? 0.0F : TogetsuAnimManager.getGuardBlend(player.getId(), partialTicks);

            poseStack.pushPose();
            if (alpha > 0.001F) {
                float env = DualBladeAnimState.poseHoldEnvelope(alpha);
                float sprintCarry = sprint * (1.0F - env);
                if (sprintCarry > 0.001F) {
                    if (!fusedRender && move.isDualComboMove()) {
                        abyssalrpg$applyFirstPersonNarutoSprintTuck(poseStack, isOffhand, sprintCarry);
                    } else if (fusedRender && !move.isLockedSkill()) {
                        poseStack.translate(0.03F * sprintCarry, -0.04F * sprintCarry, -0.03F * sprintCarry);
                        poseStack.mulPose(Axis.XP.rotationDegrees(6.0F * sprintCarry));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(-4.0F * sprintCarry));
                    }
                }
                abyssalrpg$applyFirstPersonTogetsuPose(poseStack, isOffhand, move, alpha,
                        TogetsuAnimManager.getGaleStepSign(player.getId()));
            } else if (guard > 0.001F) {
                float tonfa = TogetsuAnimManager.getTonfaGuardBlend(player.getId(), partialTicks);
                float aerial = TogetsuAnimManager.getAerialGuardBlend(player.getId(), partialTicks);
                float rec = TogetsuAnimManager.getGuardImpactRecoil(player.getId());
                abyssalrpg$applyFirstPersonTogetsuGuard(poseStack, isOffhand, guard, tonfa, aerial, rec);
            } else if (sprint > 0.001F) {
                if (fusedRender) {
                    // Hạ nhẹ góc cầm Đại Đao khi chạy nước rút mà không kéo lưỡi dài sát mặt phẳng
                    // cắt gần của camera
                    poseStack.translate(0.03F * sprint, -0.04F * sprint, -0.03F * sprint);
                    poseStack.mulPose(Axis.XP.rotationDegrees(6.0F * sprint));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-4.0F * sprint));
                } else {
                    // Đồng bộ 1:1 First-Person Naruto Run giống hệt Dual Knife!
                    abyssalrpg$applyFirstPersonNarutoSprintTuck(poseStack, isOffhand, sprint);
                }
            }
            float effectiveSwing = 0.0F;
            float finalEquip = (alpha > 0.001F || guard > 0.05F) ? 0.0F : effectiveEquip;
            TogetsuGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, effectiveStack,
                        finalEquip, poseStack, buffer, combinedLight);
            } finally {
                TogetsuGeoRenderer.setCurrentRenderEntityId(-1);
                poseStack.popPose();
            }
            return;
        }

        boolean isOffhand = (hand == InteractionHand.OFF_HAND);
        if (DualBladeAnimManager.isShadowVanished(player.getId())
                || DualBladeAnimManager.isDaggersThrownOut(player.getId(), partialTicks)) {
            // Tan biến vào bóng tối (Mutilation / Backstab / Mirage Dodge) HOẶC cặp đoản đao đang bay xoay 6b!
            return;
        }
        ItemStack effectiveStack = isOffhand ? mainStack : stack;
        float effectiveEquip = isOffhand
                ? (1.0F - Mth.lerp(partialTicks, this.oMainHandHeight, this.mainHandHeight))
                : equippedProgress;

        float comboAlpha = DualBladeAnimManager.getAttackProgress(player.getId(), partialTicks);
        DualBladeMoveType move = DualBladeAnimManager.getMoveType(player.getId());
        float guard = DualBladeAnimManager.getGuardBlend(player.getId(), partialTicks);
        float sprint = DualBladeAnimManager.getSprintBlend(player.getId(), partialTicks);
        boolean blockingNow = comboAlpha <= 0.001F
                && player.isUsingItem()
                && player.getUseItem().is(ModItems.DUAL_KNIFE);

        poseStack.pushPose();
        if (comboAlpha > 0.001F) {
            abyssalrpg$applyFirstPersonNightfallPose(poseStack, isOffhand, move, comboAlpha);
        } else if (blockingNow) {
            // Dùng 100% tọa độ X-Cross chuẩn Blockbench trong `dual_knife_blocking.json` (tắt hoàn toàn phép xoay/nâng tay gây hất dao lên trần màn hình!).
            // Chỉ giữ rung đẩy lùi cực nhẹ khi chặn trúng đòn và hạ thấp nhẹ nếu đang Shift + Đỡ Quét Thấp!
            float lowGuard = DualBladeAnimManager.getLowGuardBlend(player.getId(), partialTicks);
            float recoil = DualBladeAnimManager.getGuardRecoil(player.getId());
            abyssalrpg$applyFirstPersonDualKnifeGuard(poseStack, lowGuard, recoil);
        } else if (sprint > 0.001F) {
            abyssalrpg$applyFirstPersonNarutoSprintTuck(poseStack, isOffhand, sprint);
        }
        float effectiveSwing = 0.0F;
        float finalEquip = (comboAlpha > 0.001F || blockingNow || guard > 0.05F) ? 0.0F : effectiveEquip;
        DualBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
        try {
            original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, effectiveStack,
                    finalEquip, poseStack, buffer, combinedLight);
        } finally {
            DualBladeGeoRenderer.setCurrentRenderEntityId(-1);
            poseStack.popPose();
        }
    }

    @Unique
    private static void abyssalrpg$applyFirstPersonNarutoSprintTuck(PoseStack poseStack, boolean isOffhand,
            float sprint) {
        float sideSign = isOffhand ? -1.0F : 1.0F;
        poseStack.translate(sideSign * 0.07F * sprint, -0.09F * sprint, 0.08F * sprint);
        poseStack.mulPose(Axis.XP.rotationDegrees(20.0F * sprint));
        poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * -12.0F * sprint));
        poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -12.0F * sprint));
    }

    @Unique
    private static void abyssalrpg$applyFirstPersonNightfallPose(PoseStack poseStack, boolean isOffhand,
            DualBladeMoveType move, float alpha) {
        float ret = (alpha > 0.78F) ? (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.78F) / 0.22F)) : 1.0F;
        float exp = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.65F, 0.0F, 1.0F));
        float sideSign = isOffhand ? -1.0F : 1.0F;

        switch (move) {
            case COMBO_1 -> {
                // Hit 1 — Right Quick Slash: Chém xé ngang cổ/ngực cực nhanh bằng tay phải (EaseOutExpo)!
                if (!isOffhand) {
                    poseStack.translate(Mth.lerp(exp, 0.22F, -0.84F) * ret, Mth.lerp(exp, 0.14F, -0.10F) * ret,
                            -0.30F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(exp, -30.0F, 86.0F) * ret));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(72.0F * ret));
                } else {
                    poseStack.translate(-0.10F * ret, -0.08F * ret, 0.10F * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees(16.0F * ret));
                }
            }
            case COMBO_2 -> {
                // Hit 2 — Left Reverse Uppercut: Hất móc ngược tay trái từ dưới hông trái chéo lên vai phải!
                if (isOffhand) {
                    poseStack.translate(Mth.lerp(exp, -0.26F, 0.74F) * ret, Mth.lerp(exp, -0.34F, 0.34F) * ret,
                            -0.30F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(exp, 36.0F, -78.0F) * ret));
                    poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(exp, -80.0F, 18.0F) * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-54.0F * ret));
                } else {
                    poseStack.translate(0.10F * ret, -0.08F * ret, 0.10F * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees(16.0F * ret));
                }
            }
            case COMBO_3 -> {
                // Hit 3 — Twin Vital Strike: Tay phải đâm thẳng (0..0.46) -> tay trái đảo cổ tay đâm bồi (0.44..0.90)!
                float thrustR = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.46F, 0.0F, 1.0F));
                float thrustL = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.44F) / 0.42F, 0.0F, 1.0F));
                float flipSpin = Mth.sin(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F) * Mth.PI);
                if (!isOffhand) {
                    poseStack.translate(-0.16F * thrustR * ret, -0.08F * ret, (-0.64F * thrustR + 0.24F * thrustL) * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-80.0F * thrustR * ret));
                } else {
                    poseStack.translate(0.16F * thrustL * ret, -0.06F * ret, (0.16F * (1.0F - thrustL) - 0.68F * thrustL) * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees((-80.0F * thrustL + 140.0F * flipSpin) * ret));
                }
            }
            case COMBO_4 -> {
                // Hit 4 — Shadow Spin Slash 360°: Dang rộng 2 tay quét vòng lốc xoáy tím đen toàn khung nhìn!
                float spin = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.84F, 0.0F, 1.0F));
                float cyc = Mth.sin(spin * Mth.TWO_PI);
                poseStack.translate(sideSign * (-0.28F * ret + 0.22F * cyc), -0.10F * ret, -0.34F * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * (54.0F * ret + 42.0F * cyc)));
                poseStack.mulPose(Axis.XP.rotationDegrees(-74.0F * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 80.0F * ret));
            }
            case COMBO_5 -> {
                // Hit 5 — Ruler's Authority Slam: Vung cao quá đầu rồi đập chéo chữ X tím sáng rực!
                float wind = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F));
                float slam = alpha < 0.34F ? 0.0F
                        : DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.34F) / 0.32F, 0.0F, 1.0F));
                poseStack.translate(
                        sideSign * Mth.lerp(slam, 0.24F * wind, -0.58F) * ret,
                        Mth.lerp(slam, 0.36F * wind, -0.32F) * ret,
                        -0.38F * slam * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(slam, -24.0F * wind, 66.0F) * ret));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(slam, 28.0F * wind, -82.0F) * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * Mth.lerp(slam, -18.0F * wind, 58.0F) * ret));
            }
            case MUTILATION_VANISH -> {
                // Mutilation GĐ 1: Bắt chéo 2 đoản đao chặt trước ngực khi khói bóng tối bao trùm!
                float coil = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.68F, 0.0F, 1.0F));
                poseStack.translate(sideSign * -0.32F * coil, -0.06F * coil, -0.22F * coil + (isOffhand ? -0.04F : 0.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * 38.0F * coil));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 46.0F * coil));
                poseStack.mulPose(Axis.XP.rotationDegrees(-20.0F * coil));
            }
            case MUTILATION_DROP -> {
                if (alpha < 0.36F) {
                    poseStack.translate(sideSign * -0.18F, 0.10F, -0.36F);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-148.0F));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 14.0F));
                } else {
                    float rise = alpha < 0.56F ? 0.0F
                            : DualBladeAnimState.easeInOutCubic((alpha - 0.56F) / 0.44F);
                    float kneel = 1.0F - rise;
                    float leftFlourish = isOffhand
                            ? Mth.sin(Mth.clamp((alpha - 0.65F) / 0.30F, 0.0F, 1.0F) * Mth.PI) * 180.0F
                            : 0.0F;
                    poseStack.translate(sideSign * -0.20F * kneel, -0.36F * kneel, -0.36F * kneel);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-118.0F * kneel + leftFlourish));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 16.0F * kneel));
                }
            }
            case VITAL_STRIKE_RUSH -> {
                if (alpha < 0.19F) {
                    float coil = DualBladeAnimState.easeOutCubic(alpha / 0.19F);
                    poseStack.translate(sideSign * 0.14F * coil, -0.14F * coil, 0.24F * coil);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-74.0F * coil));
                } else if (alpha < 0.73F) {
                    float flurryT = (alpha - 0.19F) / 0.54F;
                    float wave = Mth.sin(flurryT * Mth.TWO_PI * 3.0F);
                    float punch = isOffhand ? (-wave * 0.5F + 0.5F) : (wave * 0.5F + 0.5F);
                    poseStack.translate(sideSign * -0.12F * punch, -0.08F, Mth.lerp(punch, 0.20F, -0.68F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-82.0F));
                } else {
                    float fin = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.73F) / 0.18F, 0.0F, 1.0F));
                    poseStack.translate(sideSign * -0.16F * fin * ret, -0.06F * ret, -0.76F * fin * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-84.0F * ret));
                }
            }
            case SHADOW_STEP_BACKSTAB -> {
                if (alpha >= 0.42F) {
                    float sl = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.42F) / 0.40F, 0.0F, 1.0F));
                    poseStack.translate(sideSign * Mth.lerp(sl, 0.26F, -0.68F) * ret, -0.06F * ret, -0.34F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(sl, -32.0F, 74.0F) * ret));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 64.0F * ret));
                }
            }
            case RULERS_DAGGER_TOSS -> {
                if (alpha < 0.20F) {
                    float t = DualBladeAnimState.easeOutExpo(alpha / 0.20F);
                    poseStack.translate(sideSign * -0.18F * t, 0.06F * t, -0.58F * t);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-74.0F * t));
                    poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * 42.0F * t));
                } else if (alpha > 0.75F) {
                    float fin = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.75F) / 0.20F, 0.0F, 1.0F));
                    poseStack.translate(sideSign * Mth.lerp(fin, 0.24F, -0.64F) * ret, -0.08F * ret, -0.34F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(fin, -24.0F, 72.0F) * ret));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 62.0F * ret));
                }
            }
            case AIR_1_SPIN -> {
                poseStack.translate(sideSign * Mth.lerp(exp, 0.24F, -0.66F) * ret, (isOffhand ? 0.14F : -0.12F) * ret, -0.32F * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(exp, -26.0F, 76.0F) * ret));
                poseStack.mulPose(Axis.XP.rotationDegrees(-66.0F * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 64.0F * ret));
            }
            case AIR_2_WHEEL -> {
                float flip = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.82F, 0.0F, 1.0F));
                poseStack.translate(sideSign * -0.20F * ret, -0.08F * ret, -0.34F * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(-360.0F * flip));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 38.0F * ret));
            }
            case AIR_3_METEOR -> {
                poseStack.translate(sideSign * -0.18F, 0.08F, -0.38F);
                poseStack.mulPose(Axis.XP.rotationDegrees(-152.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 14.0F));
            }
            case DAGGER_DEFLECT_PARRY -> {
                if (alpha < 0.28F) {
                    poseStack.translate(sideSign * 0.12F, -0.14F, 0.16F);
                } else {
                    float snap = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.28F) / 0.45F, 0.0F, 1.0F));
                    if (isOffhand) {
                        // Tay trái hất mạnh lên đập văng vũ khí địch!
                        poseStack.translate(-0.34F * snap * ret, 0.34F * snap * ret, -0.28F * ret);
                        poseStack.mulPose(Axis.ZP.rotationDegrees(-58.0F * snap * ret));
                        poseStack.mulPose(Axis.XP.rotationDegrees(-32.0F * snap * ret));
                    } else {
                        // Tay phải chĩa thẳng mũi đoản đao vào cổ họng đối phương!
                        poseStack.translate(-0.18F * snap * ret, 0.02F * ret, -0.62F * snap * ret);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-84.0F * snap * ret));
                    }
                }
            }
            case SHADOW_MIRAGE_DODGE -> {
                if (alpha >= 0.36F) {
                    float rise = alpha < 0.72F ? 0.0F : DualBladeAnimState.easeInOutCubic((alpha - 0.72F) / 0.28F);
                    float kneel = 1.0F - rise;
                    poseStack.translate(sideSign * 0.10F * kneel, -0.28F * kneel, -0.14F * kneel);
                    poseStack.mulPose(Axis.XP.rotationDegrees((isOffhand ? 24.0F : -22.0F) * kneel));
                }
            }
            case PARRY_LETHAL_COUNTER -> {
                float thrust = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.52F, 0.0F, 1.0F));
                poseStack.translate(sideSign * -0.16F * thrust * ret, 0.02F * ret, -0.80F * thrust * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(-86.0F * thrust * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 26.0F * thrust * ret));
            }
            default -> {}
        }
    }

    @Unique
    private static void abyssalrpg$applyFirstPersonDualKnifeGuard(PoseStack poseStack, float lowGuard, float recoil) {
        // Giữ 100% tọa độ X-Cross từ `dual_knife_blocking.json` khi đỡ thường (0 xoay cộng thêm, 0 giật nâng tay!).
        // Chỉ hạ nhẹ theo trục Y khi Shift + Giữ Chuột Phải (Low Reverse Sweep Guard) và đẩy Z nhẹ đúng khoảnh khắc đỡ trúng đòn!
        float kick = recoil > 0.01F ? Mth.sin(recoil * Mth.PI) : 0.0F;
        float ty = -0.08F * lowGuard - kick * 0.02F;
        float tz = kick * 0.05F;
        if (Math.abs(ty) > 0.0005F || Math.abs(tz) > 0.0005F) {
            poseStack.translate(0.0F, ty, tz);
        }
    }

    @Unique
    private static void abyssalrpg$applyFirstPersonTogetsuGuard(PoseStack poseStack, boolean isOffhand,
            float guard, float tonfa, float aerial, float recoil) {
        float sideSign = isOffhand ? -1.0F : 1.0F;
        float kick = recoil > 0.01F ? Mth.sin(recoil * Mth.PI) : 0.0F;

        // 1. Cross Scissors Guard (mặc định): 2 kiếm bắt chéo chữ X trước mặt, tay trái lệch Z -0.05F chống Z-fighting!
        float tx = sideSign * -0.34F;
        float ty = 0.04F - kick * 0.03F;
        float tz = -0.26F + (isOffhand ? -0.05F : 0.0F) + kick * 0.06F;
        float rx = -14.0F - kick * 6.0F;
        float ry = sideSign * 28.0F;
        float rz = sideSign * 44.0F;

        // 2. Reverse Tonfa Guard (khi đi ngang): Kiếm phải dựng đứng che mặt; Kiếm trái cầm ngược nằm ngang che sườn trái!
        if (tonfa > 0.001F) {
            if (!isOffhand) {
                tx = Mth.lerp(tonfa, tx, -0.22F);
                ty = Mth.lerp(tonfa, ty, 0.10F);
                tz = Mth.lerp(tonfa, tz, -0.24F);
                rx = Mth.lerp(tonfa, rx, -8.0F);
                ry = Mth.lerp(tonfa, ry, 14.0F);
                rz = Mth.lerp(tonfa, rz, 6.0F);
            } else {
                tx = Mth.lerp(tonfa, tx, 0.24F);
                ty = Mth.lerp(tonfa, ty, -0.08F);
                tz = Mth.lerp(tonfa, tz, -0.22F);
                rx = Mth.lerp(tonfa, rx, 26.0F);
                ry = Mth.lerp(tonfa, ry, -42.0F);
                rz = Mth.lerp(tonfa, rz, -78.0F);
            }
        }

        // 5. Aerial Cross Guard (trên không): Khóa chữ X cao & sát trước mặt!
        if (aerial > 0.001F) {
            tx = Mth.lerp(aerial, tx, sideSign * -0.36F);
            ty = Mth.lerp(aerial, ty, 0.14F - kick * 0.03F);
            tz = Mth.lerp(aerial, tz, -0.28F + (isOffhand ? -0.05F : 0.0F) + kick * 0.06F);
            rx = Mth.lerp(aerial, rx, -22.0F);
            ry = Mth.lerp(aerial, ry, sideSign * 30.0F);
            rz = Mth.lerp(aerial, rz, sideSign * 48.0F);
        }

        poseStack.translate(tx * guard, ty * guard, tz * guard);
        poseStack.mulPose(Axis.YP.rotationDegrees(ry * guard));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rz * guard));
        poseStack.mulPose(Axis.XP.rotationDegrees(rx * guard));
    }

    @Unique
    private static void abyssalrpg$applyFirstPersonTogetsuPose(PoseStack poseStack, boolean isOffhand,
            TogetsuMoveType move, float alpha, float galeStepSign) {
        float ret = (alpha > 0.80F) ? (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.80F) / 0.20F)) : 1.0F;
        float sideSign = isOffhand ? -1.0F : 1.0F;

        switch (move) {
            // === PHẦN I: 5 HIT SONG KIẾM SIÊU TỐC ===
            case DUAL_1 -> {
                // Hit 1: Tay phải chém chéo từ trên phải xuống dưới trái; tay trái giữ bên hông
                float cut = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.14F) / 0.48F, 0.0F, 1.0F));
                if (!isOffhand) {
                    poseStack.translate(Mth.lerp(cut, 0.24F, -0.82F) * ret, Mth.lerp(cut, 0.28F, -0.28F) * ret, -0.34F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -30.0F, 84.0F) * ret));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(64.0F * ret));
                } else {
                    poseStack.translate(-0.10F * ret, -0.10F * ret, 0.12F * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees(22.0F * ret));
                }
            }
            case DUAL_2 -> {
                // Hit 2: Tay trái cầm ngược hất móc chéo từ dưới trái lên trên phải!
                float cut = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.14F) / 0.48F, 0.0F, 1.0F));
                if (isOffhand) {
                    poseStack.translate(Mth.lerp(cut, -0.34F, 0.72F) * ret, Mth.lerp(cut, -0.36F, 0.34F) * ret, -0.34F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, 36.0F, -78.0F) * ret));
                    poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, 40.0F, -54.0F) * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-58.0F * ret));
                } else {
                    poseStack.translate(0.12F * ret, -0.08F * ret, 0.10F * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees(14.0F * ret));
                }
            }
            case DUAL_3 -> {
                // Hit 3: Xoay 360° chém kép — dang 2 kiếm nằm ngang quét song song!
                float spin = DualBladeAnimState.easeInOutCubic(Mth.clamp(alpha / 0.78F, 0.0F, 1.0F));
                float cyc = Mth.sin(spin * Mth.TWO_PI);
                poseStack.translate(sideSign * (-0.28F * ret + 0.22F * cyc), -0.10F * ret, -0.32F * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * (54.0F * ret + 38.0F * cyc)));
                poseStack.mulPose(Axis.XP.rotationDegrees(-74.0F * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 78.0F * ret));
            }
            case DUAL_4 -> {
                // Hit 4: Đâm liên hoàn 2 nhịp — Tay phải phóng trước (0..0.44), Tay trái phóng tiếp nối (0.44..0.86)!
                if (!isOffhand) {
                    float th = alpha < 0.44F ? DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.24F, 0.0F, 1.0F))
                            : (1.0F - DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.44F) / 0.24F, 0.0F, 1.0F)));
                    poseStack.translate(-0.18F * th, -0.08F * th, -0.74F * th);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-78.0F * th));
                } else {
                    float th = alpha < 0.40F ? 0.0F
                            : (alpha < 0.72F ? DualBladeAnimState.easeOutQuart((alpha - 0.40F) / 0.22F) : ret);
                    poseStack.translate(0.18F * th, -0.08F * th, -0.74F * th);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-78.0F * th));
                }
            }
            case DUAL_5 -> {
                // Hit 5: Bật nhảy vung 2 tay quá đầu (-150°) rồi đập chéo chữ X trước ngực!
                float leap = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F));
                float slam = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.34F) / 0.28F, 0.0F, 1.0F));
                poseStack.translate(
                        sideSign * Mth.lerp(slam, 0.22F * leap, -0.58F) * ret,
                        Mth.lerp(slam, 0.36F * leap, -0.34F) * ret,
                        Mth.lerp(slam, -0.10F * leap, -0.40F) * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(slam, -24.0F * leap, 68.0F) * ret));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(slam, 28.0F * leap, -82.0F) * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * Mth.lerp(slam, -18.0F * leap, 60.0F) * ret));
            }

            // === BIẾN HÌNH HỢP THỂ (0.50s) & TÁCH KIẾM (0.40s) ===
            case FUSE_TRANSFORM -> {
                if (alpha < 0.40F) {
                    float t = DualBladeAnimState.easeInOutCubic(alpha / 0.40F);
                    poseStack.translate(sideSign * -0.44F * t, -0.02F * t, -0.26F * t);
                    poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * 54.0F * t));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * (isOffhand ? -145.0F : 42.0F) * t));
                } else {
                    float t = DualBladeAnimState.easeOutCubic((alpha - 0.40F) / 0.60F);
                    poseStack.translate(Mth.lerp(t, -0.34F, 0.0F), Mth.lerp(t, 0.08F, 0.0F), Mth.lerp(t, -0.28F, 0.0F));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(t, 28.0F, 0.0F)));
                }
            }
            case UNFUSE_SPLIT -> {
                float t = Mth.sin(alpha * Mth.PI);
                poseStack.translate(sideSign * -0.30F * t, -0.04F * t, -0.20F * t);
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 38.0F * t));
            }

            // === PHẦN II: 4 HIT ĐẠI ĐAO HỢP THỂ & NGUYỆT LUÂN XOÁY BÃO ===
            case FUSED_1 -> {
                // Hit 1: Quét ngang lưỡi trước từ phải sang trái ngang tầm ngực!
                float cut = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.16F) / 0.48F, 0.0F, 1.0F));
                poseStack.translate(Mth.lerp(cut, 0.28F, -0.92F) * ret, -0.06F * ret, -0.36F * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -32.0F, 88.0F) * ret));
                poseStack.mulPose(Axis.XP.rotationDegrees(-24.0F * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, -66.0F, 76.0F) * ret));
            }
            case FUSED_2 -> {
                // Hit 2: Đảo tay quét lưỡi sau chéo từ dưới trái hất lên trên phải!
                float cut = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.16F) / 0.48F, 0.0F, 1.0F));
                poseStack.translate(Mth.lerp(cut, -0.82F, 0.36F) * ret, Mth.lerp(cut, -0.34F, 0.34F) * ret, -0.36F * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, 74.0F, -48.0F) * ret));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, -42.0F, 24.0F) * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, 64.0F, -42.0F) * ret));
            }
            case FUSED_3 -> {
                // Hit 3: Đưa đại đao ra giữa trước ngực để GeoRenderer quay cánh quạt 720°!
                float enter = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.16F, 0.0F, 1.0F));
                float w = enter * ret;
                poseStack.translate(-0.32F * w, -0.02F * w, -0.38F * w);
                poseStack.mulPose(Axis.YP.rotationDegrees(16.0F * w));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-14.0F * w));
            }
            case FUSED_4 -> {
                // Hit 4: Nhảy lộn vòng giơ cao đỉnh đầu rồi bổ cắm thẳng xuống đất!
                float leap = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.50F, 0.0F, 1.0F));
                float slam = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.50F) / 0.22F, 0.0F, 1.0F));
                poseStack.translate(-0.24F * ret, Mth.lerp(slam, 0.46F * leap, -0.48F) * ret, Mth.lerp(slam, -0.14F * leap, -0.44F) * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(slam, 36.0F * leap, -94.0F) * ret));
            }
            case CRESCENT_VORTEX -> {
                // Tuyệt kỹ 1.60s: Khiên cánh quạt xoay trước mặt (0..0.5625) -> Chém kép chữ X (0.5625..0.875) -> Đặt sau vai (0.875..1.0)!
                if (alpha < 0.5625F) {
                    float enter = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.08F, 0.0F, 1.0F));
                    poseStack.translate(-0.34F * enter, -0.02F * enter, -0.42F * enter);
                    poseStack.mulPose(Axis.YP.rotationDegrees(22.0F * enter));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-18.0F * enter));
                } else if (alpha < 0.72F) {
                    float u = DualBladeAnimState.easeOutQuart((alpha - 0.5625F) / 0.1575F);
                    poseStack.translate(Mth.lerp(u, 0.34F, -0.94F), 0.04F, -0.42F);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(u, -36.0F, 88.0F)));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(u, -64.0F, 76.0F)));
                } else if (alpha < 0.875F) {
                    float u = DualBladeAnimState.easeOutQuart((alpha - 0.72F) / 0.155F);
                    poseStack.translate(Mth.lerp(u, -0.94F, 0.38F), Mth.lerp(u, -0.26F, 0.28F), -0.42F);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(u, 88.0F, -48.0F)));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(u, 76.0F, -52.0F)));
                } else {
                    float rec = 1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.875F) / 0.125F);
                    poseStack.translate(0.18F * rec, 0.16F * rec, 0.14F * rec);
                    poseStack.mulPose(Axis.XP.rotationDegrees(28.0F * rec));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-24.0F * rec));
                }
            }
            case DUAL_GUARD_PARRY -> {
                // Pose 3 — Twin Riposte Parry (First Person):
                // Tay trái gạt tung sang bên trái + Tay phải thu sườn rồi phóng đâm chí mạng thẳng tâm ngắm!
                if (isOffhand) {
                    if (alpha < 0.22F) {
                        float t = DualBladeAnimState.easeOutCubic(alpha / 0.22F);
                        poseStack.translate(0.32F * t, 0.04F * t, -0.30F * t);
                        poseStack.mulPose(Axis.ZP.rotationDegrees(-42.0F * t));
                    } else {
                        float w = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.22F) / 0.36F, 0.0F, 1.0F));
                        poseStack.translate(Mth.lerp(w, 0.32F, -0.34F) * ret, 0.06F * ret, -0.26F * ret);
                        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(w, -28.0F, 64.0F) * ret));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(w, -42.0F, 36.0F) * ret));
                    }
                } else {
                    if (alpha < 0.52F) {
                        float coil = DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.14F) / 0.38F, 0.0F, 1.0F));
                        poseStack.translate(0.12F * coil, -0.10F * coil, 0.18F * coil);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-32.0F * coil));
                    } else {
                        float thrust = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.52F) / 0.26F, 0.0F, 1.0F));
                        poseStack.translate(Mth.lerp(thrust, 0.12F, -0.22F) * ret, -0.06F * ret, Mth.lerp(thrust, 0.18F, -0.82F) * ret);
                        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(thrust, -32.0F, -84.0F) * ret));
                    }
                }
            }
            case DUAL_GUARD_GALE_STEP -> {
                // Pose 4 — Gale Deflect Step (First Person): 2 thanh kiếm nghiêng song song 45° lướt trượt theo hướng né!
                float sign = galeStepSign < 0.0F ? -1.0F : 1.0F;
                float s = Mth.sin(alpha * Mth.PI);
                poseStack.translate(sign * 0.22F * s, -0.04F * s, -0.26F * s);
                poseStack.mulPose(Axis.YP.rotationDegrees(-34.0F * sign * s));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-45.0F * sign * s));
                poseStack.mulPose(Axis.XP.rotationDegrees(-18.0F * s));
            }
            // === PHẦN I MỞ RỘNG (FIRST PERSON) ===
            case DUAL_FLURRY -> {
                if (alpha < 0.14F) {
                    float c = DualBladeAnimState.easeOutCubic(alpha / 0.14F);
                    poseStack.translate(sideSign * 0.12F * c, -0.14F * c, 0.20F * c);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-36.0F * c));
                } else if (alpha < 0.76F) {
                    float u = (alpha - 0.14F) / 0.62F;
                    float cyc = Mth.sin(u * Mth.TWO_PI * 6.5F) * sideSign;
                    float th = Math.max(0.0F, cyc);
                    poseStack.translate(sideSign * -0.14F, -0.08F, Mth.lerp(th, 0.12F, -0.78F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-78.0F));
                } else {
                    float th = Mth.sin(((alpha - 0.76F) / 0.24F) * Mth.PI);
                    poseStack.translate(sideSign * -0.18F * th, -0.06F * th, -0.86F * th);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-82.0F * th));
                }
            }
            case DUAL_WALTZ -> {
                if (alpha < 0.48F) {
                    float t = Mth.sin((alpha / 0.48F) * Mth.PI);
                    poseStack.translate(sideSign * -0.26F * t, -0.26F * t, -0.32F * t);
                    poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * 58.0F * t));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 74.0F * t));
                } else {
                    float u = DualBladeAnimState.easeOutQuart((alpha - 0.48F) / 0.52F);
                    poseStack.translate(sideSign * -0.22F * ret, Mth.lerp(u, -0.36F, 0.42F) * ret, -0.34F * ret);
                    poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(u, -58.0F, 42.0F) * ret));
                }
            }
            case DUAL_BACKSTAB -> {
                float th = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.16F) / 0.42F, 0.0F, 1.0F));
                poseStack.translate(sideSign * -0.22F * th * ret, -0.08F * th * ret, -0.82F * th * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(-82.0F * th * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 26.0F * th * ret));
            }
            case DUAL_AIR_1 -> {
                float cut = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.55F, 0.0F, 1.0F));
                poseStack.translate(sideSign * Mth.lerp(cut, 0.22F, -0.58F) * ret, -0.06F * ret, -0.36F * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(cut, -24.0F, 68.0F) * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 56.0F * ret));
            }
            case DUAL_AIR_2 -> {
                float spin = DualBladeAnimState.easeInOutCubic(alpha);
                float cyc = Mth.sin(spin * Mth.TWO_PI);
                poseStack.translate(sideSign * (-0.24F * ret + 0.22F * cyc), -0.08F * ret, -0.34F * ret);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * (52.0F + 38.0F * cyc) * ret));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 80.0F * ret));
            }
            case DUAL_AIR_3 -> {
                poseStack.translate(sideSign * -0.20F * ret, -0.18F * ret, -0.42F * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(-154.0F * ret));
            }
            // === PHẦN II MỞ RỘNG (FIRST PERSON) ===
            case FUSED_BUZZSAW -> {
                if (alpha < 0.25F) {
                    float c = DualBladeAnimState.easeOutCubic(alpha / 0.25F);
                    poseStack.translate(0.32F * c, -0.08F * c, 0.08F * c);
                    poseStack.mulPose(Axis.YP.rotationDegrees(-38.0F * c));
                } else {
                    poseStack.translate(-0.32F * ret, -0.02F * ret, -0.40F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(18.0F * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-16.0F * ret));
                }
            }
            case FUSED_BOOMERANG -> {
                if (alpha < 0.25F) {
                    float tw = DualBladeAnimState.easeOutQuart(alpha / 0.25F);
                    poseStack.translate(Mth.lerp(tw, 0.34F, -0.82F), 0.02F, -0.38F);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(tw, -42.0F, 82.0F)));
                } else if (alpha >= 0.715F) {
                    float u = DualBladeAnimState.easeOutQuart((alpha - 0.715F) / 0.285F);
                    poseStack.translate(Mth.lerp(u, 0.36F, -0.96F) * ret, -0.04F * ret, -0.42F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(u, -36.0F, 92.0F) * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(u, -68.0F, 78.0F) * ret));
                }
            }
            case FUSED_LAUNCHER -> {
                float dip = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.38F, 0.0F, 1.0F));
                float up = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.38F) / 0.46F, 0.0F, 1.0F));
                poseStack.translate(Mth.lerp(up, -0.48F * dip, -0.14F) * ret, Mth.lerp(up, -0.50F * dip, 0.48F) * ret, -0.34F * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(up, -68.0F * dip, 44.0F) * ret));
            }
            case FUSED_AIR_1 -> {
                if (alpha < 0.48F) {
                    float cut = DualBladeAnimState.easeOutQuart(alpha / 0.48F);
                    poseStack.translate(Mth.lerp(cut, 0.28F, -0.88F), -0.04F, -0.38F);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -30.0F, 82.0F)));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, -60.0F, 72.0F)));
                } else {
                    float cut = DualBladeAnimState.easeOutQuart((alpha - 0.48F) / 0.52F);
                    poseStack.translate(Mth.lerp(cut, -0.88F, 0.34F) * ret, -0.04F * ret, -0.38F * ret);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, 82.0F, -42.0F) * ret));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, 72.0F, -58.0F) * ret));
                }
            }
            case FUSED_AIR_2 -> {
                poseStack.translate(-0.24F * ret, Mth.sin(alpha * Mth.PI) * 0.24F, -0.42F * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(-360.0F * alpha * 0.35F));
            }
            case FUSED_AIR_3 -> {
                poseStack.translate(-0.26F * ret, -0.28F * ret, -0.44F * ret);
                poseStack.mulPose(Axis.XP.rotationDegrees(-142.0F * ret));
            }
        }
    }
}

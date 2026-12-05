package com.abyssalrpg.client.mixin;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimState;
import com.abyssalrpg.client.anim.KatanaAnimManager;
import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.anim.abyssal.AbyssalMixinBridge;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.client.renderer.BlueRoseFirstPersonRigRenderer;
import com.abyssalrpg.client.renderer.BlueRoseSwordGeoRenderer;
import com.abyssalrpg.client.renderer.CrimsonPolearmGeoRenderer;
import com.abyssalrpg.client.renderer.ExcaliburFirstPersonRigRenderer;
import com.abyssalrpg.client.renderer.ExcaliburGeoRenderer;
import com.abyssalrpg.client.renderer.KatanaItemRenderer;
import com.abyssalrpg.client.renderer.MuramasaGeoRenderer;
import com.abyssalrpg.client.renderer.NightSkyBladeGeoRenderer;
import com.abyssalrpg.client.renderer.NightSkyFirstPersonRigRenderer;
import com.abyssalrpg.client.renderer.SeaTridentGeoRenderer;
import com.abyssalrpg.client.renderer.TogetsuGeoRenderer;
import com.abyssalrpg.combat.DualBladeMoveType;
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
                || stack.is(ModItems.MURAMASA)
                || stack.is(ModItems.CRIMSON_POLEARM)
                || stack.is(ModItems.NIGHT_SKY_BLADE)
                || stack.is(ModItems.BLUE_ROSE_SWORD);
    }

    @Unique
    private boolean abyssalrpg$wasOffhandExcalibur;

    @Unique
    private boolean abyssalrpg$wasHoldingKatana;

    @Unique
    private boolean abyssalrpg$lockKatanaEquip;

    @Unique
    private boolean abyssalrpg$wasHoldingMuramasa;

    @Unique
    private boolean abyssalrpg$lockMuramasaEquip;

    @Unique
    private boolean abyssalrpg$wasHoldingCrimsonPolearm;

    @Unique
    private boolean abyssalrpg$lockCrimsonPolearmEquip;

    @Unique
    private boolean abyssalrpg$wasHoldingSeaTrident;

    @Unique
    private boolean abyssalrpg$wasOffhandSeaTrident;

    @Unique
    private boolean abyssalrpg$lockSeaTridentEquip;

    @Unique
    private boolean abyssalrpg$wasHoldingNightSky;

    @Unique
    private boolean abyssalrpg$wasOffhandNightSky;

    @Unique
    private boolean abyssalrpg$lockNightSkyEquip;

    @Unique
    private boolean abyssalrpg$wasHoldingBlueRose;

    @Unique
    private boolean abyssalrpg$wasOffhandBlueRose;

    @Unique
    private boolean abyssalrpg$lockBlueRoseEquip;

    @Unique
    private int abyssalrpg$lastSelectedSlot = -1;

    @org.spongepowered.asm.mixin.injection.Inject(method = "tick", at = @At("HEAD"))
    private void abyssalrpg$captureExcaliburBeforeTick(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        this.abyssalrpg$wasHoldingCustomWeapon = abyssalrpg$isCustomWeapon(this.mainHandItem);
        this.abyssalrpg$wasHoldingExcalibur = this.mainHandItem.is(ModItems.EXCALIBUR);
        this.abyssalrpg$wasOffhandExcalibur = this.offHandItem.is(ModItems.EXCALIBUR);
        this.abyssalrpg$wasHoldingKatana = this.mainHandItem.is(ModItems.KATANA);
        this.abyssalrpg$wasHoldingMuramasa = this.mainHandItem.is(ModItems.MURAMASA);
        this.abyssalrpg$wasHoldingCrimsonPolearm = this.mainHandItem.is(ModItems.CRIMSON_POLEARM);
        this.abyssalrpg$wasHoldingSeaTrident = this.mainHandItem.is(ModItems.SEA_TRIDENT);
        this.abyssalrpg$wasOffhandSeaTrident = this.offHandItem.is(ModItems.SEA_TRIDENT);
        this.abyssalrpg$wasHoldingNightSky = this.mainHandItem.is(ModItems.NIGHT_SKY_BLADE);
        this.abyssalrpg$wasOffhandNightSky = this.offHandItem.is(ModItems.NIGHT_SKY_BLADE);
        this.abyssalrpg$wasHoldingBlueRose = this.mainHandItem.is(ModItems.BLUE_ROSE_SWORD);
        this.abyssalrpg$wasOffhandBlueRose = this.offHandItem.is(ModItems.BLUE_ROSE_SWORD);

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
            if (this.abyssalrpg$wasHoldingMuramasa && held.is(ModItems.MURAMASA)) {
                this.mainHandItem = held;
                this.mainHandHeight = 1.0F;
                this.oMainHandHeight = 1.0F;
            }
            if (this.abyssalrpg$wasHoldingCrimsonPolearm && held.is(ModItems.CRIMSON_POLEARM)) {
                this.mainHandItem = held;
                this.mainHandHeight = 1.0F;
                this.oMainHandHeight = 1.0F;
            }
            if (this.abyssalrpg$wasHoldingSeaTrident && held.is(ModItems.SEA_TRIDENT)) {
                this.mainHandItem = held;
                this.mainHandHeight = 1.0F;
                this.oMainHandHeight = 1.0F;
                if (lp.getOffhandItem().isEmpty()) {
                    this.offHandHeight = 1.0F;
                    this.oOffHandHeight = 1.0F;
                }
            }
            if (this.abyssalrpg$wasHoldingNightSky && held.is(ModItems.NIGHT_SKY_BLADE)) {
                this.mainHandItem = held;
                this.mainHandHeight = 1.0F;
                this.oMainHandHeight = 1.0F;
            }
            if (this.abyssalrpg$wasHoldingBlueRose && held.is(ModItems.BLUE_ROSE_SWORD)) {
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
            if (this.abyssalrpg$wasOffhandSeaTrident && offHeld.is(ModItems.SEA_TRIDENT)) {
                this.offHandItem = offHeld;
                this.offHandHeight = 1.0F;
                this.oOffHandHeight = 1.0F;
            }
            if (this.abyssalrpg$wasOffhandNightSky && offHeld.is(ModItems.NIGHT_SKY_BLADE)) {
                this.offHandItem = offHeld;
                this.offHandHeight = 1.0F;
                this.oOffHandHeight = 1.0F;
            }
            if (this.abyssalrpg$wasOffhandBlueRose && offHeld.is(ModItems.BLUE_ROSE_SWORD)) {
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
            // QUY TẮC CHỐNG RUNG 0%: Khóa cứng cả tay phải & tay phụ (0 tụt tay, 0 giật khi
            // cập nhật cooldown/NBT!)
            this.mainHandItem = held;
            this.mainHandHeight = 1.0F;
            this.oMainHandHeight = 1.0F;
            if (offHeld.isEmpty()) {
                this.offHandHeight = 1.0F;
                this.oOffHandHeight = 1.0F;
            }
            this.abyssalrpg$lockKatanaEquip = held.is(ModItems.KATANA);
            this.abyssalrpg$lockMuramasaEquip = held.is(ModItems.MURAMASA);
            this.abyssalrpg$lockCrimsonPolearmEquip = held.is(ModItems.CRIMSON_POLEARM);
            this.abyssalrpg$lockSeaTridentEquip = held.is(ModItems.SEA_TRIDENT);
            this.abyssalrpg$lockNightSkyEquip = held.is(ModItems.NIGHT_SKY_BLADE);
            this.abyssalrpg$lockBlueRoseEquip = held.is(ModItems.BLUE_ROSE_SWORD);
        } else {
            this.abyssalrpg$lockKatanaEquip = false;
            this.abyssalrpg$lockMuramasaEquip = false;
            this.abyssalrpg$lockCrimsonPolearmEquip = false;
            this.abyssalrpg$lockSeaTridentEquip = false;
            this.abyssalrpg$lockNightSkyEquip = false;
            this.abyssalrpg$lockBlueRoseEquip = false;
        }

        if (this.abyssalrpg$wasOffhandExcalibur && offHeld.is(ModItems.EXCALIBUR)) {
            this.offHandItem = offHeld;
            this.offHandHeight = 1.0F;
            this.oOffHandHeight = 1.0F;
        }
        if (this.abyssalrpg$wasOffhandSeaTrident && offHeld.is(ModItems.SEA_TRIDENT)) {
            this.offHandItem = offHeld;
            this.offHandHeight = 1.0F;
            this.oOffHandHeight = 1.0F;
        }
        if (this.abyssalrpg$wasOffhandNightSky && offHeld.is(ModItems.NIGHT_SKY_BLADE)) {
            this.offHandItem = offHeld;
            this.offHandHeight = 1.0F;
            this.oOffHandHeight = 1.0F;
        }
        if (this.abyssalrpg$wasOffhandBlueRose && offHeld.is(ModItems.BLUE_ROSE_SWORD)) {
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
                        || this.mainHandItem.is(ModItems.KATANA)
                        || this.mainHandItem.is(ModItems.MURAMASA)
                        || this.mainHandItem.is(ModItems.CRIMSON_POLEARM)
                        || this.mainHandItem.is(ModItems.SEA_TRIDENT)
                        || this.mainHandItem.is(ModItems.NIGHT_SKY_BLADE)
                        || this.mainHandItem.is(ModItems.BLUE_ROSE_SWORD))) {
            ci.cancel();
        } else if (hand == InteractionHand.OFF_HAND
                && (this.offHandItem.is(ModItems.EXCALIBUR)
                        || this.offHandItem.is(ModItems.SEA_TRIDENT)
                        || this.offHandItem.is(ModItems.NIGHT_SKY_BLADE)
                        || this.offHandItem.is(ModItems.BLUE_ROSE_SWORD)
                        || (this.offHandItem.isEmpty() && this.mainHandItem.is(ModItems.SEA_TRIDENT)))) {
            ci.cancel();
        }
    }

    /**
     * QUY TẮC CHỐNG RUNG 0%: Triệt tiêu hoàn toàn độ trễ lắc chuột (`xBob/yBob`)
     * của Vanilla trong
     * `renderHandsWithItems` khi đang cầm vũ khí custom -> vũ khí đứng im chắc tay
     * khi xoay góc nhìn!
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
        boolean seaActive = (mainStack.is(ModItems.SEA_TRIDENT)
                && (hand == InteractionHand.MAIN_HAND || player.getOffhandItem().isEmpty()))
                || (hand == InteractionHand.OFF_HAND && stack.is(ModItems.SEA_TRIDENT));
        boolean muramasaActive = (hand == InteractionHand.MAIN_HAND) && stack.is(ModItems.MURAMASA);
        boolean crimsonPolearmActive = (hand == InteractionHand.MAIN_HAND) && stack.is(ModItems.CRIMSON_POLEARM);
        boolean nightSkyActive = (hand == InteractionHand.MAIN_HAND) && stack.is(ModItems.NIGHT_SKY_BLADE);
        boolean blueRoseActive = (hand == InteractionHand.MAIN_HAND) && stack.is(ModItems.BLUE_ROSE_SWORD);

        if (blueRoseActive) {
            BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            if (player.getOffhandItem().is(ModItems.NIGHT_SKY_BLADE)) {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            }
            try {
                BlueRoseFirstPersonRigRenderer.render(player, stack, partialTicks, pitch, poseStack, buffer,
                        combinedLight);
            } finally {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(-1);
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }
        if (hand == InteractionHand.OFF_HAND && BlueRoseMixinBridge.isDualWielding(player)) {
            return;
        }
        if (hand == InteractionHand.OFF_HAND && stack.is(ModItems.BLUE_ROSE_SWORD)
                && !NightSkyMixinBridge.isDualWielding(player)) {
            BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, 0.0F, stack,
                        0.0F, poseStack, buffer, combinedLight);
            } finally {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }

        if (nightSkyActive) {
            // Kiến trúc đồng bộ 100% F5 ↔ FPP giống ExcaliburFirstPersonRigRenderer nhưng cầm 1 tay + hỗ trợ Song Kiếm!
            NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            if (player.getOffhandItem().is(ModItems.BLUE_ROSE_SWORD)) {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            }
            try {
                NightSkyFirstPersonRigRenderer.render(player, stack, partialTicks, pitch, poseStack, buffer,
                        combinedLight);
            } finally {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(-1);
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }
        // Khi đang cầm Song Kiếm với Night-Sky Blade ở tay chính (tay phụ là kiếm thứ 2):
        // NightSkyFirstPersonRigRenderer đã vẽ đồng bộ cả 2 thanh kiếm -> bỏ qua pass vanilla tay phụ để tránh trùng!
        // (Nếu tay phụ cầm khiên/đuốc/vật phẩm thường -> giữ nguyên cho vanilla vẽ bình thường!)
        if (hand == InteractionHand.OFF_HAND && NightSkyMixinBridge.isDualWielding(player)) {
            return;
        }
        // Khi cầm Night-Sky Blade ở tay phụ kết hợp vũ khí khác ở tay chính: khóa swing/equip 0%!
        if (hand == InteractionHand.OFF_HAND && stack.is(ModItems.NIGHT_SKY_BLADE)) {
            NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, 0.0F, stack,
                        0.0F, poseStack, buffer, combinedLight);
            } finally {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }

        if (crimsonPolearmActive) {
            // Toàn bộ Góc nhìn thứ nhất tự nhiên (Camera-Space 3D + 2 Tay Skin Thật cầm cán
            // thương/lưỡi hái,
            // Sprint, Đỡ đòn/Parry, Biến hình, Skill & Combo 5/6 nhịp) được render hợp nhất
            // trong CrimsonPolearmGeoRenderer!
            float alpha = CrimsonPolearmAnimManager.getActionProgress(player.getId(), partialTicks);
            float guard = CrimsonPolearmAnimManager.getGuardBlend(player.getId(), partialTicks);
            float effectiveSwing = 0.0F;
            float effectiveEquip = (this.abyssalrpg$lockCrimsonPolearmEquip || alpha > 0.001F || guard > 0.05F)
                    ? 0.0F
                    : equippedProgress;
            CrimsonPolearmGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, stack,
                        effectiveEquip, poseStack, buffer, combinedLight);
            } finally {
                CrimsonPolearmGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }

        if (muramasaActive) {
            // Đồng bộ 1:1 kiến trúc Damascus Katana: toàn bộ Camera-Space Quaternion Slerp,
            // vỏ kiếm Saya & tay skin thật
            // được render trực tiếp trong MuramasaGeoRenderer (0 xoay lệch tâm, 0 rung
            // vanilla swing/equip)!
            float alpha = MuramasaAnimManager.getActionProgress(player.getId(), partialTicks);
            float effectiveSwing = 0.0F;
            float effectiveEquip = (this.abyssalrpg$lockMuramasaEquip || alpha > 0.001F) ? 0.0F : equippedProgress;
            MuramasaGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, stack,
                        effectiveEquip, poseStack, buffer, combinedLight);
            } finally {
                MuramasaGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }

        if (seaActive) {
            // Toàn bộ Góc nhìn thứ nhất (Đinh Ba 52.6px bên phải giữ nguyên + Cánh tay trái
            // skin thật nắm trực tiếp
            // vòng quai Đèn Lồng bên trái trong 1 khối PoseStack cha, 0% che tâm ngắm, 0%
            // rung vanilla swing/equip)
            // được render hợp nhất thuần Camera-Space trong SeaTridentGeoRenderer!
            boolean isOffhand = (hand == InteractionHand.OFF_HAND);
            boolean directOffhand = isOffhand && stack.is(ModItems.SEA_TRIDENT);
            ItemStack effectiveStack = (isOffhand && !directOffhand) ? mainStack : stack;
            float effectiveEquip = (isOffhand && !directOffhand)
                    ? (1.0F - Mth.lerp(partialTicks, this.oMainHandHeight, this.mainHandHeight))
                    : equippedProgress;
            float alpha = AbyssalMixinBridge.getActionProgress(player.getId(), partialTicks);
            float effectiveSwing = 0.0F;
            boolean lockEquip = directOffhand ? this.abyssalrpg$wasOffhandSeaTrident
                    : this.abyssalrpg$lockSeaTridentEquip;
            float finalEquip = (lockEquip || alpha > 0.001F) ? 0.0F : effectiveEquip;
            SeaTridentGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, effectiveStack,
                        finalEquip, poseStack, buffer, combinedLight);
            } finally {
                SeaTridentGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }

        if (katanaActive) {
            // Toàn bộ dáng Đỡ Chéo Cao, Tra Vỏ Iaido, Rút Kiếm, Combo 3 nhịp & Gạt Đòn góc
            // nhìn thứ 1
            // được tính chuẩn trong Camera-Space quanh chuôi kiếm tại KatanaItemRenderer
            // (không xoay lệch tâm Camera!).
            float alpha = KatanaAnimManager.getActionProgress(player.getId(), partialTicks);
            float guard = KatanaAnimManager.getGuardBlend(player.getId(), partialTicks);
            float sayaGuard = KatanaAnimManager.getSayaGuardBlend(player.getId(), partialTicks);
            float iaidoCharge = KatanaAnimManager.getIaidoChargeBlend(player.getId(), partialTicks);
            float effectiveSwing = 0.0F;
            float effectiveEquip = (this.abyssalrpg$lockKatanaEquip || alpha > 0.001F || guard > 0.05F
                    || sayaGuard > 0.05F || iaidoCharge > 0.05F) ? 0.0F : equippedProgress;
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
            // Hủy render Item Display JSON mặc định; vẽ trực tiếp cây xương 2 tay gập
            // khuỷu, Excalibur 3D & vỏ Avalon 3D
            // của góc nhìn thứ ba ngay trước tầm mắt (ẩn đầu & thân, bù trừ offset Combat
            // Idle/Blocking & Pitch Clamp 0.75f)!
            ExcaliburGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                ExcaliburFirstPersonRigRenderer.render(player, stack, partialTicks, pitch, poseStack, buffer,
                        combinedLight);
            } finally {
                ExcaliburGeoRenderer.setCurrentRenderEntityId(-1);
            }
            return;
        }
        // Khi tay chính đang cầm Excalibur hoặc Crimson Polearm và tay phụ trống ->
        // không vẽ thêm cánh tay trái vanilla
        // trùng lặp vì bộ render FPP của chúng đã vẽ trực tiếp đủ cả 2 cánh tay skin
        // thật nắm vũ khí!
        if (hand == InteractionHand.OFF_HAND && stack.isEmpty()
                && (mainStack.is(ModItems.EXCALIBUR) || mainStack.is(ModItems.CRIMSON_POLEARM))) {
            return;
        }
        // Khi cầm Excalibur ở tay phụ: hủy hiệu ứng vung/nâng tay mặc định của vanilla
        // (tương đương applyForgeHandTransform = true)!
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
                abyssalrpg$applyFirstPersonTogetsuPose(poseStack, isOffhand, move, alpha);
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
            float finalEquip = (alpha > 0.001F) ? 0.0F : effectiveEquip;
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
        ItemStack effectiveStack = isOffhand ? mainStack : stack;
        float effectiveEquip = isOffhand
                ? (1.0F - Mth.lerp(partialTicks, this.oMainHandHeight, this.mainHandHeight))
                : equippedProgress;

        float comboAlpha = DualBladeAnimManager.getAttackProgress(player.getId(), partialTicks);
        DualBladeMoveType move = DualBladeAnimManager.getMoveType(player.getId());
        float narutoSprint = DualBladeAnimManager.getSprintBlend(player.getId(), partialTicks);

        poseStack.pushPose();
        if (comboAlpha > 0.001F) {
            float env = DualBladeAnimState.poseHoldEnvelope(comboAlpha);
            // Khi đang chạy Naruto và chém, đầu/cuối đòn chuyển mượt trực tiếp từ tư thế
            // thu dao Naruto Run!
            float sprintCarry = narutoSprint * (1.0F - env);
            if (sprintCarry > 0.001F && !move.isFlashDashPhase()) {
                abyssalrpg$applyFirstPersonNarutoSprintTuck(poseStack, isOffhand, sprintCarry);
            }
            abyssalrpg$applyFirstPersonNightfallPose(poseStack, isOffhand, move, comboAlpha);
        } else if (narutoSprint > 0.001F) {
            // Đồng bộ First Person với tư thế chạy Naruto: thu nhẹ 2 thanh dao xuôi thấp về
            // 2 bên mép dưới (0 che tâm ngắm!)
            abyssalrpg$applyFirstPersonNarutoSprintTuck(poseStack, isOffhand, narutoSprint);
        }
        // Khi đứng yên / đi bộ thường: giữ nguyên vị trí cầm kiếm cơ bản Vanilla gọn
        // gàng ở 2 góc dưới (0 vanilla swing snap, 0 rung giật)!
        float effectiveSwing = 0.0F;
        float finalEquip = (comboAlpha > 0.001F) ? 0.0F : effectiveEquip;
        original.call(instance, player, partialTicks, pitch, hand, effectiveSwing, effectiveStack,
                finalEquip, poseStack, buffer, combinedLight);
        poseStack.popPose();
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
        float env = DualBladeAnimState.poseHoldEnvelope(alpha);
        float sweep = DualBladeAnimState.poseHoldSweep(alpha);
        float sideSign = isOffhand ? -1.0F : 1.0F;

        // Cả 2 tay ở góc nhìn Thứ 1 đều xuất phát mượt từ tư thế cầm kiếm cơ bản đối
        // xứng của Vanilla
        // (Tay phải góc dưới–phải Đỏ Huyết, Tay trái góc dưới–trái Xanh Kim Cương) rồi
        // trả sạch về vị trí gốc!
        switch (move) {
            case COMBO_1 -> {
                // Nhịp 1: Dao phải (Đỏ Huyết) chém chéo rộng từ phải–trên xuống trái–dưới; dao
                // trái giữ thế thu gọn!
                if (!isOffhand) {
                    poseStack.translate(Mth.lerp(sweep, 0.20F, -0.82F) * env, Mth.lerp(sweep, 0.22F, -0.26F) * env,
                            -0.30F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, -28.0F, 82.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(66.0F * env));
                } else {
                    poseStack.translate(-0.10F * env, -0.06F * env, 0.10F * env);
                    poseStack.mulPose(Axis.XP.rotationDegrees(14.0F * env));
                }
            }
            case COMBO_2 -> {
                // Nhịp 2: Dao trái (Xanh Kim Cương) chém chéo đối xứng từ trái–trên sang
                // phải–dưới; dao phải thu gọn!
                if (isOffhand) {
                    poseStack.translate(Mth.lerp(sweep, -0.20F, 0.82F) * env, Mth.lerp(sweep, 0.22F, -0.26F) * env,
                            -0.30F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, 28.0F, -82.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-66.0F * env));
                } else {
                    poseStack.translate(0.10F * env, -0.06F * env, 0.10F * env);
                    poseStack.mulPose(Axis.XP.rotationDegrees(14.0F * env));
                }
            }
            case COMBO_3 -> {
                // Nhịp 3 (Twin Opposing Double-Arc): Dao phải cắt chéo thấp + dao trái quét
                // chéo cao song hành!
                if (!isOffhand) {
                    poseStack.translate(Mth.lerp(sweep, 0.24F, -0.74F) * env, Mth.lerp(sweep, 0.16F, -0.28F) * env,
                            -0.34F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, -32.0F, 78.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(72.0F * env));
                } else {
                    poseStack.translate(Mth.lerp(sweep, -0.24F, 0.74F) * env, Mth.lerp(sweep, -0.10F, 0.26F) * env,
                            -0.34F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(sweep, 32.0F, -78.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-64.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-72.0F * env));
                }
            }
            case COMBO_4 -> {
                // Nhịp 4 (360° Cyclone): 2 dao nằm ngang đối xứng quét vòng lốc xoáy rộng toàn
                // khung nhìn!
                float spin = DualBladeAnimState.cyclone360Spin(alpha);
                float cyc = Mth.sin(spin * Mth.TWO_PI);
                poseStack.translate(sideSign * (-0.30F * env + 0.20F * cyc), -0.14F * env, -0.32F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * (52.0F * env + 38.0F * cyc)));
                poseStack.mulPose(Axis.XP.rotationDegrees(-76.0F * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 78.0F * env));
            }
            case COMBO_5 -> {
                // Nhịp 5 Finisher (X-Rend Slam): Nhấc nhẹ cả 2 dao lên hai bên rồi bổ chéo đối
                // xứng khóa chữ X!
                float windup = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.24F, 0.0F, 1.0F));
                float slam = alpha < 0.22F ? 0.0F
                        : (alpha < 0.46F ? DualBladeAnimState.easeOutQuart((alpha - 0.22F) / 0.24F) : 1.0F);
                poseStack.translate(
                        sideSign * Mth.lerp(slam, 0.22F * windup, -0.58F) * env,
                        Mth.lerp(slam, 0.26F * windup, -0.30F) * env,
                        -0.36F * slam * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(slam, -24.0F * windup, 64.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(slam, 22.0F * windup, -78.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * Mth.lerp(slam, -18.0F * windup, 56.0F) * env));
            }
            case SPRINT_THRUST -> {
                // Sprint Opening Cross-Slash (First Person): 2 dao vung chém chéo lệch pha mượt
                // mà từ thế cầm cơ bản
                // (Tay phải Đỏ–Đen chém chéo trước, Tay trái Đen–Bạc quét nối tiếp ngay sau ->
                // đồng bộ 1:1 với F5 & Ribbon!)
                float slashR = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.36F, 0.0F, 1.0F));
                float slashL = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.14F) / 0.38F, 0.0F, 1.0F));
                if (!isOffhand) {
                    poseStack.translate(Mth.lerp(slashR, 0.18F, -0.72F) * env, Mth.lerp(slashR, 0.14F, -0.22F) * env,
                            -0.34F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(slashR, -24.0F, 72.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-64.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F * env));
                } else {
                    float lEnv = env * DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.08F) / 0.18F, 0.0F, 1.0F));
                    poseStack.translate(Mth.lerp(slashL, -0.18F, 0.72F) * lEnv, Mth.lerp(slashL, 0.10F, -0.16F) * lEnv,
                            -0.34F * lEnv);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(slashL, 24.0F, -72.0F) * lEnv));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F * lEnv));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-60.0F * lEnv));
                }
            }
            case FLASH_DASH_CHARGE -> {
                // Pha 1 Flash Dash (First Person): kéo thấp gọn 2 thanh dao nén đà sát mép
                // dưới–hai bên màn hình!
                float coil = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.45F, 0.0F, 1.0F));
                poseStack.translate(sideSign * 0.16F * coil, -0.22F * coil, 0.18F * coil);
                poseStack.mulPose(Axis.XP.rotationDegrees(30.0F * coil));
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * -18.0F * coil));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -14.0F * coil));
            }
            case FLASH_DASH_LAUNCH -> {
                // Pha 2 Flash Dash (First Person, 15 block): 2 lưỡi song sắc nghiêng sát hai
                // bên xé gió siêu tốc!
                poseStack.translate(sideSign * 0.18F, -0.20F, 0.22F);
                poseStack.mulPose(Axis.XP.rotationDegrees(36.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * -22.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -16.0F));
            }
            case FLASH_DASH_END -> {
                // Pha 3 Flash Dash (First Person): vung chéo 2 dao Đỏ Huyết + Xanh Kim Cương
                // khóa chữ X dứt khoát giữa màn hình!
                float snap = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F));
                poseStack.translate(
                        sideSign * Mth.lerp(snap, 0.18F, -0.46F) * env,
                        Mth.lerp(snap, -0.20F, -0.10F) * env,
                        Mth.lerp(snap, 0.18F, -0.34F) * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(snap, -20.0F, 62.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(snap, 26.0F, -72.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * Mth.lerp(snap, -14.0F, 56.0F) * env));
            }
            default -> {
                // Air Slash / Landing Horizontal Follow-Up
                poseStack.translate(sideSign * Mth.lerp(sweep, 0.22F, -0.66F) * env, -0.12F * env, -0.30F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(sweep, -24.0F, 72.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 64.0F * env));
            }
        }
    }

    @Unique
    private static void abyssalrpg$applyFirstPersonTogetsuPose(PoseStack poseStack, boolean isOffhand,
            TogetsuMoveType move, float alpha) {
        float env = DualBladeAnimState.poseHoldEnvelope(alpha);
        float sweep = DualBladeAnimState.poseHoldSweep(alpha);
        float sideSign = isOffhand ? -1.0F : 1.0F;

        switch (move) {
            case DUAL_1 -> {
                // Nhát 1: CHỈ Tay Phải (Lưỡi Đen) chém chéo rộng Phải-Trên -> Trái-Dưới; Tay
                // Trái thu gọn!
                float cut = alpha < 0.14F ? 0.0F
                        : (alpha < 0.52F ? DualBladeAnimState.easeOutQuart((alpha - 0.14F) / 0.38F) : 1.0F);
                if (!isOffhand) {
                    poseStack.translate(Mth.lerp(cut, 0.24F, -0.78F) * env, Mth.lerp(cut, 0.24F, -0.26F) * env,
                            -0.32F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -28.0F, 82.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(66.0F * env));
                } else {
                    poseStack.translate(-0.10F * env, -0.06F * env, 0.10F * env);
                    poseStack.mulPose(Axis.XP.rotationDegrees(14.0F * env));
                }
            }
            case DUAL_2 -> {
                // Nhát 2: CHỈ Tay Trái (Lưỡi Trắng) chém chéo rộng Trái-Trên -> Phải-Dưới; Tay
                // Phải thu gọn!
                float cut = alpha < 0.14F ? 0.0F
                        : (alpha < 0.52F ? DualBladeAnimState.easeOutQuart((alpha - 0.14F) / 0.38F) : 1.0F);
                if (isOffhand) {
                    poseStack.translate(Mth.lerp(cut, -0.24F, 0.78F) * env, Mth.lerp(cut, 0.24F, -0.26F) * env,
                            -0.32F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, 28.0F, -82.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-66.0F * env));
                } else {
                    poseStack.translate(0.10F * env, -0.06F * env, 0.10F * env);
                    poseStack.mulPose(Axis.XP.rotationDegrees(14.0F * env));
                }
            }
            case DUAL_3 -> {
                // Hit 3 v14 (Twin Scissor Whirl): cả 2 đao mở rộng rồi cắt kéo chữ X hội tụ
                // trước mặt!
                float cut = alpha < 0.14F ? 0.0F
                        : (alpha < 0.54F ? DualBladeAnimState.easeOutQuart((alpha - 0.14F) / 0.40F) : 1.0F);
                poseStack.translate(sideSign * Mth.lerp(cut, 0.26F, -0.52F) * env,
                        Mth.lerp(cut, 0.12F, -0.18F) * env, -0.34F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(cut, -32.0F, 68.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(-64.0F * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 58.0F * env));
            }
            case DUAL_4 -> {
                // Hit 4 v14 (Inverse Reverse-Grip Flurry + Moon Mark): xoay ngược cán chém hất
                // kép!
                float cut = alpha < 0.14F ? 0.0F
                        : (alpha < 0.56F ? DualBladeAnimState.easeOutQuart((alpha - 0.14F) / 0.42F) : 1.0F);
                poseStack.translate(sideSign * Mth.lerp(cut, -0.36F, 0.22F) * env,
                        Mth.lerp(cut, -0.30F, 0.28F) * env, -0.32F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(cut, 48.0F, -28.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, 72.0F, 118.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -34.0F * env));
            }
            case CRESCENT_WAVE_SLASH -> {
                // Signature RMB — Quick Crescent Wave Draw-Slash (Trái -> Phải phẳng phóng sóng
                // lưỡi liềm xoay!)
                float cut = alpha < 0.14F ? 0.0F
                        : (alpha < 0.44F ? DualBladeAnimState.easeOutQuart((alpha - 0.14F) / 0.30F) : 1.0F);
                poseStack.translate(Mth.lerp(cut, -0.96F, 0.34F) * env,
                        Mth.lerp(cut, -0.06F, 0.08F) * env, -0.44F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -52.0F, -116.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(38.0F * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(100.0F * env));
            }
            case DUAL_5 -> {
                // Hit 5 v14 (Vorpal Twin-Moon X-Cross Finisher + Asymmetric Wide Recoil):
                // 2 lưỡi bung rộng rồi chém chéo chữ X cực mạnh giữa màn hình và bung recoil ra
                // 2 bên!
                float cut = alpha < 0.20F ? 0.0F
                        : (alpha < 0.48F ? DualBladeAnimState.easeOutQuart((alpha - 0.20F) / 0.28F) : 1.0F);
                float recoil = alpha > 0.58F
                        ? DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.58F) / 0.22F, 0.0F, 1.0F))
                        : 0.0F;
                float tx = Mth.lerp(recoil, Mth.lerp(cut, 0.32F, -0.62F), 0.18F);
                float ty = Mth.lerp(recoil, Mth.lerp(cut, 0.24F, -0.30F), 0.06F);
                poseStack.translate(sideSign * tx * env, ty * env, -0.38F * env);
                poseStack.mulPose(Axis.YP
                        .rotationDegrees(sideSign * Mth.lerp(recoil, Mth.lerp(cut, -38.0F, 76.0F), -18.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(recoil, -72.0F, -32.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * Mth.lerp(recoil, 64.0F, 18.0F) * env));
            }
            case DUAL_CROUCH_UPPERCUT -> {
                // Contextual Crouch v14 (New Moon Rising Fang): hất móc song đao từ dưới lên
                // cao!
                float cut = alpha < 0.16F ? 0.0F
                        : (alpha < 0.54F ? DualBladeAnimState.easeOutQuart((alpha - 0.16F) / 0.38F) : 1.0F);
                poseStack.translate(sideSign * Mth.lerp(cut, 0.16F, -0.22F) * env,
                        Mth.lerp(cut, -0.36F, 0.38F) * env, -0.34F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(cut, -18.0F, 34.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, -24.0F, -84.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * Mth.lerp(cut, 16.0F, -26.0F) * env));
            }
            case DUAL_SPRINT_THRUST -> {
                // Giống 1:1 Dual Knife SPRINT_THRUST (First Person): 2 dao vung chém chéo lệch
                // pha mượt mà!
                float slashR = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.36F, 0.0F, 1.0F));
                float slashL = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.14F) / 0.38F, 0.0F, 1.0F));
                if (!isOffhand) {
                    poseStack.translate(Mth.lerp(slashR, 0.18F, -0.72F) * env, Mth.lerp(slashR, 0.14F, -0.22F) * env,
                            -0.34F * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(slashR, -24.0F, 72.0F) * env));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-64.0F * env));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F * env));
                } else {
                    float lEnv = env * DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.08F) / 0.18F, 0.0F, 1.0F));
                    poseStack.translate(Mth.lerp(slashL, -0.18F, 0.72F) * lEnv, Mth.lerp(slashL, 0.10F, -0.16F) * lEnv,
                            -0.34F * lEnv);
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(slashL, 24.0F, -72.0F) * lEnv));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F * lEnv));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-60.0F * lEnv));
                }
            }
            case DUAL_AIR_SLASH, DUAL_LANDING_DASH -> {
                // Giống 1:1 Dual Knife AIR_SLASH / SKILL_DASH (First Person)!
                poseStack.translate(sideSign * Mth.lerp(sweep, 0.22F, -0.66F) * env, -0.12F * env, -0.30F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(sweep, -24.0F, 72.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 64.0F * env));
            }
            case FUSE_TRANSFORM -> {
                // Kéo 2 cây đao vào giữa màn hình ghép khớp ở 50% rồi nâng Đại Đao Song Nguyệt
                // rực sáng!
                if (alpha < 0.50F) {
                    float t = DualBladeAnimState.easeInOutCubic(alpha / 0.50F);
                    poseStack.translate(sideSign * -0.44F * t, -0.04F * t, -0.26F * t);
                    poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * 52.0F * t));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 42.0F * t));
                } else {
                    float t = DualBladeAnimState.easeOutCubic((alpha - 0.50F) / 0.50F);
                    poseStack.translate(Mth.lerp(t, -0.32F, 0.0F), Mth.lerp(t, 0.14F, 0.0F), Mth.lerp(t, -0.22F, 0.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(t, -36.0F, 0.0F)));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(t, 28.0F, 0.0F)));
                }
            }
            case UNFUSE_SPLIT -> {
                float t = Mth.sin(alpha * Mth.PI);
                poseStack.translate(sideSign * -0.28F * t, -0.05F * t, -0.18F * t);
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 36.0F * t));
            }
            case FUSED_1 -> {
                // Song Nguyệt Nhát 1 (0.3s): Bổ cắm chéo từ Phải-Trên thẳng xuống Trái-Dưới!
                float cut = alpha < 0.14F ? 0.0F
                        : (alpha < 0.50F ? DualBladeAnimState.easeOutQuart((alpha - 0.14F) / 0.36F) : 1.0F);
                poseStack.translate(Mth.lerp(cut, 0.26F, -0.38F) * env,
                        Mth.lerp(cut, 0.42F, -0.52F) * env, -0.38F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -14.0F, 34.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, 26.0F, -92.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, -14.0F, 26.0F) * env));
            }
            case FUSED_2 -> {
                // Song Nguyệt Nhát 2 (0.3s): Bổ cắm chéo ngược từ Trái-Trên thẳng xuống
                // Phải-Dưới!
                float cut = alpha < 0.14F ? 0.0F
                        : (alpha < 0.50F ? DualBladeAnimState.easeOutQuart((alpha - 0.14F) / 0.36F) : 1.0F);
                poseStack.translate(Mth.lerp(cut, -0.34F, 0.28F) * env,
                        Mth.lerp(cut, 0.42F, -0.52F) * env, -0.38F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, 24.0F, -24.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, 26.0F, -92.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, 22.0F, -22.0F) * env));
            }
            case FUSED_3 -> {
                // Song Nguyệt Nhát 3 (0.3s): Chém hất vòng cung chéo thanh thoát từ Thấp-Trái
                // lên Cao-Phải!
                float cut = alpha < 0.12F ? 0.0F
                        : (alpha < 0.50F ? DualBladeAnimState.easeOutQuart((alpha - 0.12F) / 0.38F) : 1.0F);
                poseStack.translate(Mth.lerp(cut, -0.78F, 0.34F) * env,
                        Mth.lerp(cut, -0.28F, 0.30F) * env, -0.40F * env);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -38.0F, -104.0F) * env));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, 22.0F, 42.0F) * env));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, 74.0F, 112.0F) * env));
            }
            case CRESCENT_VORPAL_CHARGE -> {
                // Gồng lực rút kiếm Zenitsu góc nhìn Thứ 1: thu Đại Đao đúng chiều về hông
                // dưới-trái, rung tụ điện tăng dần!
                float enter = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.16F, 0.0F, 1.0F));
                float vib = Mth.sin(alpha * 135.0F) * (0.006F + 0.018F * alpha);
                poseStack.translate(-0.56F * enter + vib, 0.02F * enter - 0.06F * alpha + vib * 0.5F, -0.10F * enter);
                poseStack.mulPose(Axis.YP.rotationDegrees(36.0F * enter));
                poseStack.mulPose(Axis.XP.rotationDegrees(-14.0F * enter));
                poseStack.mulPose(Axis.ZP.rotationDegrees(46.0F * enter + vib * 140.0F));
            }
            case CRESCENT_VORPAL -> {
                // Bùng nổ rút kiếm Iaijutsu ngang Trái -> Phải (giải ma trận chuẩn: LƯỠI SẮC
                // TRẮNG DẪN ĐẦU 100% SANG PHẢI, dotEdge=+0.94..1.00, minZ>=0.41!)
                float cut = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.26F, 0.0F, 1.0F));
                float rec = alpha < 0.65F ? 1.0F : (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.65F) / 0.35F));
                poseStack.translate(Mth.lerp(cut, -1.14F, 0.36F) * rec, Mth.lerp(cut, -0.04F, 0.10F) * rec,
                        -0.48F * rec);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(cut, -54.4F, -116.5F) * rec));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cut, 38.2F, 37.3F) * rec));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(cut, 103.5F, 100.5F) * rec));
            }
            case DUAL_PIN_LUNGE -> {
                float t = DualBladeAnimState.easeOutCubic(alpha);
                poseStack.translate(sideSign * 0.14F * t, -0.22F * t, -0.28F * t);
                poseStack.mulPose(Axis.XP.rotationDegrees(-48.0F * t));
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * 14.0F * t));
            }
            case DUAL_PIN_FLURRY -> {
                // 12 nhát đâm so le cực tốc trước mặt ở góc nhìn Thứ 1!
                float endFade = alpha > 0.88F ? (1.0F - (alpha - 0.88F) / 0.12F) : 1.0F;
                float wave = Mth.sin(alpha * Mth.TWO_PI * 6.0F);
                float thrust = Math.max(0.0F, isOffhand ? -wave : wave);
                poseStack.translate(
                        sideSign * Mth.lerp(thrust, 0.14F, -0.22F) * endFade,
                        Mth.lerp(thrust, -0.12F, -0.26F) * endFade,
                        Mth.lerp(thrust, 0.14F, -0.68F) * endFade);
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(thrust, -24.0F, -84.0F) * endFade));
                poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * Mth.lerp(thrust, -10.0F, 26.0F) * endFade));
                poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * 16.0F * endFade));
            }
        }
    }
}

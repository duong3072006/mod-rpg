package com.abyssalrpg.client.mixin;

import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ẩn áo choàng cape vanilla khi mặc các bộ giáp boss có chi tiết lưng 3D (Cinder Dragon cánh/đuôi,
 * Nightmare Knight áo choàng/cánh, Spirit Hydra sống gai vây băng & đuôi đầu Hydra, Cerberus lưng giáp),
 * tương tự cách vanilla ẩn cape khi đeo Elytra để tránh cape cắt xuyên lưng & gốc đuôi.
 */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void abyssalrpg$hideVanillaCapeOnCustomBackArmor(PoseStack poseStack, MultiBufferSource buffer,
                                                            int packedLight, AbstractClientPlayer player,
                                                            float limbSwing, float limbSwingAmount,
                                                            float partialTicks, float ageInTicks,
                                                            float netHeadYaw, float headPitch, CallbackInfo ci) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(ModItems.CINDER_DRAGON_CHESTPLATE)
                || chest.is(ModItems.NIGHTMARE_CHESTPLATE)
                || chest.is(ModItems.SPIRIT_HYDRA_CHESTPLATE)
                || chest.is(ModItems.CERBERUS_CHESTPLATE)) {
            ci.cancel();
        }
    }
}


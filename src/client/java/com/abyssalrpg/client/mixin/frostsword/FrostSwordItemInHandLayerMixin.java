package com.abyssalrpg.client.mixin.frostsword;

import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientState;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated Third-Person Hand Hiding Mixin for **Băng Hồn Cổ Kiếm**:
 * Hides the sword in the player's hand whenever the real sword is currently mounted beneath their feet,
 * flying out in Telekinetic Slash, or floating behind their head during Vạn Kiếm Quy Tông!
 */
@Mixin(ItemInHandLayer.class)
public abstract class FrostSwordItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideFrostSwordWhenDeployed(LivingEntity entity, ItemStack stack,
                                                       ItemDisplayContext displayContext, HumanoidArm arm,
                                                       PoseStack poseStack, MultiBufferSource buffer,
                                                       int packedLight, CallbackInfo ci) {
        if (stack.is(FrostSwordRegistry.FROST_SOUL_SWORD)
                && FrostSwordClientState.isSwordHiddenInHand(entity.getId())) {
            ci.cancel();
        }
    }
}

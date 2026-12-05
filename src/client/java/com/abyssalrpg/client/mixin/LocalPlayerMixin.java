package com.abyssalrpg.client.mixin;

import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tăng tốc độ di chuyển khi giữ Đỡ Song Kiếm **Togetsu** (`Cross Scissors Guard` / `Reverse Tonfa Guard`):
 * - Vanilla giảm xung di chuyển xuống `0.20F` (`20%`) khi giữ Chuột Phải (áp dụng cho Đại Kiếm / Khiên).
 * - Khi cầm Song Kiếm Togetsu ở dạng tách rời và giữ Chuột Phải đỡ, nâng hệ số lên **`0.55F` (`55%`)**
 *   để người chơi di chuyển ngang & né đòn linh hoạt nhanh hơn đại kiếm rõ rệt!
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Shadow
    public Input input;

    @Inject(
            method = "aiStep",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/AbstractClientPlayer;aiStep()V"
            )
    )
    private void abyssalrpg$boostDualBladesGuardSpeed(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (self.isUsingItem() && !self.isPassenger() && self.getUsedItemHand() == InteractionHand.MAIN_HAND) {
            ItemStack main = self.getMainHandItem();
            if (main.is(ModItems.TOGETSU) && !TogetsuItem.isFused(main) && self.getOffhandItem().isEmpty()) {
                this.input.leftImpulse = Mth.clamp(this.input.leftImpulse * 2.75F, -0.58F, 0.58F);
                this.input.forwardImpulse = Mth.clamp(this.input.forwardImpulse * 2.75F, -0.58F, 0.58F);
            } else if (main.is(ModItems.DUAL_KNIFE) && self.getOffhandItem().isEmpty()) {
                // Shadow Cross Block (Sung Jin-Woo): giữ tốc độ di chuyển/chạy cao (62%) khi đang đỡ song đoản đao!
                this.input.leftImpulse = Mth.clamp(this.input.leftImpulse * 3.10F, -0.64F, 0.64F);
                this.input.forwardImpulse = Mth.clamp(this.input.forwardImpulse * 3.10F, -0.64F, 0.64F);
            } else if (main.is(ModItems.SEA_TRIDENT)) {
                this.input.leftImpulse = Mth.clamp(this.input.leftImpulse * 2.10F, -0.44F, 0.44F);
                this.input.forwardImpulse = Mth.clamp(this.input.forwardImpulse * 2.10F, -0.44F, 0.44F);
            }
        }
    }
}

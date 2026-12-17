package com.abyssalrpg.mixin.frostsword;

import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Isolated visual swing-duration refinement ONLY for **Băng Hồn Cổ Kiếm (`abyssalrpg:frost_soul_sword`)**:
 * Extends vanilla's fast 6-tick (`0.30s`) blur into a crisp, readable 10-tick (`0.50s`) sword sweep
 * without altering damage cooldown (`ATTACK_SPEED`) or touching any other weapon!
 */
@Mixin(LivingEntity.class)
public abstract class FrostSwordSwingDurationMixin {
    @Shadow public abstract ItemStack getMainHandItem();

    @ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
    private int abyssalrpg$crispFrostSwordSwingDuration(int original) {
        if (this.getMainHandItem().is(FrostSwordRegistry.FROST_SOUL_SWORD)) {
            return Math.max(original, 10);
        }
        return original;
    }
}

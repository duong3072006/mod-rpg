package com.abyssalrpg.mixin.frostsword;

import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordCultivationManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Isolated flight mixin for **Băng Hồn Cổ Kiếm** Sword Soaring Flight:
 * - Fall-damage immunity during flight and its `2.5s` (`50-tick`) safe landing grace period.
 * - Keeps `Pose.STANDING` when holding Shift to descend while riding the sword (just like creative flight!),
 *   eliminating all crouch pose deformation, camera eye-height dip, and hitbox shrink!
 */
@Mixin(Player.class)
public abstract class FrostSwordPlayerFlightMixin {
    @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$frostSwordSafeLanding(float fallDistance, float damageMultiplier,
                                                  DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (!self.level().isClientSide && FrostSwordCultivationManager.hasFallImmunity(self.getUUID())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "updatePlayerPose()V", at = @At("TAIL"))
    private void abyssalrpg$keepStandingPoseWhileFlyingSword(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.getPose() == Pose.CROUCHING && FrostSwordCultivationManager.isPlayerFlyingAnySide(self)) {
            self.setPose(Pose.STANDING);
        }
    }
}

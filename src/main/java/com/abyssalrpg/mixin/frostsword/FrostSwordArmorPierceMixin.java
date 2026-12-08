package com.abyssalrpg.mixin.frostsword;

import com.abyssalrpg.api.BossDefenseHolder;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordCultivationManager;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Isolated 20% Vanilla Armor & Toughness Pierce Mixin strictly scoped to **Băng Hồn Cổ Kiếm**
 * flying sword strikes and **Vạn Kiếm Quy Tông** (activates ONLY inside
 * {@link FrostSwordCultivationManager#hurtWithArmorPierce}, zero impact on any other weapon/boss!).
 */
@Mixin(LivingEntity.class)
public abstract class FrostSwordArmorPierceMixin {
    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("RETURN"), cancellable = true)
    private void abyssalrpg$applyFrostSwordSkillArmorPierce(DamageSource source, float damageAmount,
                                                            CallbackInfoReturnable<Float> cir) {
        float pierce = FrostSwordCultivationManager.getActiveArmorPierce();
        if (pierce <= 0.0F) return;

        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || source.is(DamageTypeTags.BYPASSES_ARMOR)) return;
        // Custom BossDefenseHolder bosses are handled via exact pierced-defense inverse in hurtWithArmorPierce!
        if (self instanceof BossDefenseHolder holder && holder.getBossDefense() > 0.0F) return;

        float armor = self.getArmorValue();
        if (armor > 0.0F) {
            float effArmor = armor * (1.0F - pierce);
            float effTough = (float) self.getAttributeValue(Attributes.ARMOR_TOUGHNESS) * (1.0F - pierce);
            float piercedDamage = CombatRules.getDamageAfterAbsorb(self, damageAmount, source, effArmor, effTough);
            if (piercedDamage > cir.getReturnValueF()) {
                cir.setReturnValue(piercedDamage);
            }
        }
    }
}

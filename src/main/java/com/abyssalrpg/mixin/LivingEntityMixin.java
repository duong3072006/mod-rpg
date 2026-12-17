package com.abyssalrpg.mixin;

import com.abyssalrpg.api.BossDefenseHolder;
import com.abyssalrpg.api.BossHealthHolder;
import com.abyssalrpg.combat.BlueRoseCombatHandler;
import com.abyssalrpg.combat.BossCombatEnhancer;
import com.abyssalrpg.combat.CerberusArmorHandler;
import com.abyssalrpg.combat.CinderDragonArmorHandler;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.combat.DualBladeCombatHandler;
import com.abyssalrpg.combat.ExcaliburCombatHandler;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.combat.KiritoDualBladesHandler;
import com.abyssalrpg.combat.MuramasaCombatHandler;
import com.abyssalrpg.combat.NightSkyCombatHandler;
import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.combat.SpiritHydraArmorHandler;
import com.abyssalrpg.combat.TogetsuCombatHandler;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin cho `LivingEntity`:
 * 1. Gỡ bỏ giới hạn cứng 1024.0 của `Attributes.MAX_HEALTH` cho Boss `BossHealthHolder`.
 * 2. Miễn sát thương va chạm & rơi ngắn (5–7 tick dash i-frame) khi người chơi đang phóng chiêu Chuột Phải Flash Dash.
 * 3. Áp dụng `abyssalrpg:armor_pierce` (`5/12/20%`) & `+10%` xuyên thủ của Flash Dash cho giáp vanilla
 *    (cộng dồn đồng bộ với công thức trên `BossDefenseHolder`).
 * 4. Ghi nhận sát thương thực tế sau trừ giáp/phòng thủ & kháng phép để `abyssalrpg:lifesteal` hồi máu chính xác.
 * 5. Áp dụng rút ngắn i-frame (7 ticks) độc quyền cho đòn chém trực tiếp đầy lực của Dual Blade.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique
    private static final ThreadLocal<Boolean> abyssalrpg$reentrantSpearGuardKb = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "knockback(DDD)V", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$reduceKnockbackDuringSpearGuard(double strength, double x, double z, CallbackInfo ci) {
        if (Boolean.TRUE.equals(abyssalrpg$reentrantSpearGuardKb.get())) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        double mult = CrimsonPolearmCombatHandler.getGuardKnockbackMultiplier(self, x, z);
        if (mult < 0.999) {
            ci.cancel();
            double scaled = strength * mult;
            if (scaled > 1e-4) {
                abyssalrpg$reentrantSpearGuardKb.set(Boolean.TRUE);
                try {
                    self.knockback(scaled, x, z);
                } finally {
                    abyssalrpg$reentrantSpearGuardKb.set(Boolean.FALSE);
                }
            }
        }
    }
    @ModifyReturnValue(method = "getMaxHealth", at = @At("RETURN"))
    private float abyssalrpg$overrideBossMaxHealth(float original) {
        if (this instanceof BossHealthHolder holder) {
            float bossMax = holder.getBossMaxHealth();
            if (bossMax > 0.0f) {
                return bossMax;
            }
        }
        return original;
    }

    @Inject(method = "readAdditionalSaveData", at = @At("HEAD"))
    private void abyssalrpg$restoreBossMaxHealthBeforeVanillaHealth(CompoundTag tag, CallbackInfo ci) {
        if (this instanceof BossHealthHolder holder && tag.contains("BossMaxHealth", Tag.TAG_ANY_NUMERIC)) {
            float savedMax = tag.getFloat("BossMaxHealth");
            if (Float.isFinite(savedMax) && savedMax > 0.0f) {
                holder.setBossMaxHealth(savedMax);
            }
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$cancelDamageDuringFlashDash(DamageSource source, float amount,
                                                        CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.level().isClientSide && (DualBladeCombatHandler.isDashInvulnerable(self, source)
                || DualBladeCombatHandler.tryGuardOrParryIncomingDamage(self, source, amount)
                || TogetsuCombatHandler.isPinInvulnerable(self, source)
                || MuramasaCombatHandler.isDashInvulnerable(self, source)
                || KatanaCombatHandler.isIaidoOrAirSlamInvulnerable(self, source)
                || ExcaliburCombatHandler.isFallingStarFallImmune(self, source)
                || CrimsonPolearmCombatHandler.isSkillInvulnerable(self, source)
                || SeaWeaponsCombatHandler.isSkillOrPlungeInvulnerable(self, source)
                || KatanaCombatHandler.tryParryIncomingDamage(self, source, amount)
                || ExcaliburCombatHandler.tryRoyalParryIncomingDamage(self, source, amount)
                || CrimsonPolearmCombatHandler.tryParryIncomingDamage(self, source, amount)
                || NightSkyCombatHandler.tryGuardOrParryIncomingDamage(self, source, amount)
                || BlueRoseCombatHandler.tryGuardOrParryIncomingDamage(self, source, amount)
                || KiritoDualBladesHandler.tryMitigateSkillDamage(self, source, amount)
                || KiritoDualBladesHandler.isAttackerIncapacitated(source))) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isDamageSourceBlocked", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$bypassShieldForExcalibur(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (ExcaliburCombatHandler.isTrueDamageActive()
                || ExcaliburCombatHandler.isShieldBreakingActive()
                || KatanaCombatHandler.isShieldBreakingActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$bypassArmorForExcalibur(DamageSource source, float damageAmount,
                                                    CallbackInfoReturnable<Float> cir) {
        if (ExcaliburCombatHandler.isTrueDamageActive()) {
            cir.setReturnValue(damageAmount);
        }
    }

    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$bypassMagicAndResistanceForExcalibur(DamageSource source, float damageAmount,
                                                                 CallbackInfoReturnable<Float> cir) {
        if (ExcaliburCombatHandler.isTrueDamageActive()) {
            cir.setReturnValue(damageAmount);
        }
    }

    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("RETURN"), cancellable = true)
    private void abyssalrpg$applyVanillaArmorPierce(DamageSource source, float damageAmount,
                                                    CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return;
        }
        // Boss dùng BossDefenseHolder (> 0) đã xử lý Xuyên Thủ trực tiếp trong AbstractGeoMythicBoss.computeCustomDefenseDamage
        if (self instanceof BossDefenseHolder holder && holder.getBossDefense() > 0.0f) {
            return;
        }
        float pierce = Math.max(
                Math.max(
                        DualBladeCombatHandler.getActiveArmorPierceFraction(self, source),
                        TogetsuCombatHandler.getActiveArmorPierceFraction(self, source)),
                Math.max(
                        Math.max(
                                MuramasaCombatHandler.getActiveArmorPierceFraction(self, source),
                                BossCombatEnhancer.getBossArmorPierceFraction(self, source)),
                        Math.max(
                                SeaWeaponsCombatHandler.getActiveArmorPierceFraction(self, source),
                                Math.max(
                                        ExcaliburCombatHandler.getActiveArmorPierceFraction(self, source),
                                        Math.max(
                                                KatanaCombatHandler.getActiveArmorPierceFraction(self, source),
                                                KiritoDualBladesHandler.getActiveArmorPierceFraction(self, source))))));
        float current = cir.getReturnValueF();
        if (pierce > 0.0f) {
            float armor = self.getArmorValue();
            if (armor > 0.0f) {
                float effArmor = armor * (1.0f - pierce);
                float effTough = (float) self.getAttributeValue(Attributes.ARMOR_TOUGHNESS) * (1.0f - pierce);
                float piercedDamage = CombatRules.getDamageAfterAbsorb(self, damageAmount, source, effArmor, effTough);
                current = Math.max(current, piercedDamage);
            }
        }
        float adjusted = CinderDragonArmorHandler.applyUncappedCinderArmorMitigation(self, damageAmount, current, pierce);
        if (Math.abs(adjusted - cir.getReturnValueF()) > 1e-4f) {
            cir.setReturnValue(adjusted);
        }
    }

    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
    private void abyssalrpg$recordPostMitigationDamage(DamageSource source, float damageAmount,
                                                       CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        float finalDmg = cir.getReturnValueF();
        if (!self.level().isClientSide) {
            float reduced = KiritoDualBladesHandler.applyAbsorptionDamageReduction(self, source, finalDmg);
            if (Math.abs(reduced - finalDmg) > 1e-4F) {
                finalDmg = reduced;
                cir.setReturnValue(finalDmg);
            }
        }
        DualBladeCombatHandler.recordPostMitigationDamage(self, source, finalDmg);
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void abyssalrpg$applyDualBladeHurtResistance(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            LivingEntity self = (LivingEntity) (Object) this;
            DualBladeCombatHandler.onLivingHurtReturn(self, source, true);
            TogetsuCombatHandler.onLivingHurtReturn(self, source, true);
            CinderDragonArmorHandler.onTargetHurtByAttacker(self, source);
            SpiritHydraArmorHandler.onTargetHurtByAttacker(self, source);
            CerberusArmorHandler.onTargetHurtByAttacker(self, source);
            BossCombatEnhancer.onLivingHurtByBoss(self, source, amount);
            ExcaliburCombatHandler.onLivingHurtReturn(self, source);
        }
    }
}

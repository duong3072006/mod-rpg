package com.abyssalrpg.mixin;

import com.abyssalrpg.combat.BlueRoseCombatHandler;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.combat.DualBladeCombatHandler;
import com.abyssalrpg.combat.ExcaliburCombatHandler;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.combat.MuramasaCombatHandler;
import com.abyssalrpg.combat.NightSkyCombatHandler;
import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.combat.TogetsuCombatHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Móc nối an toàn vào `Player.attack(Entity)` cho Dual Blade, Togetsu,
 * Excalibur & Katana.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Unique
    private DualBladeCombatHandler.ActiveHitContext abyssalrpg$activeDualBladeHit;

    @Unique
    private TogetsuCombatHandler.ActiveHitContext abyssalrpg$activeTogetsuHit;

    @Unique
    private ExcaliburCombatHandler.ActiveHitContext abyssalrpg$activeExcaliburHit;

    @Unique
    private SeaWeaponsCombatHandler.ActiveHitContext abyssalrpg$activeSeaHit;

    @Unique
    private MuramasaCombatHandler.ActiveHitContext abyssalrpg$activeMuramasaHit;

    @Unique
    private CrimsonPolearmCombatHandler.ActiveHitContext abyssalrpg$activeCrimsonPolearmHit;

    @Unique
    private KatanaCombatHandler.ActiveHitContext abyssalrpg$activeKatanaHit;

    @Unique
    private NightSkyCombatHandler.ActiveHitContext abyssalrpg$activeNightSkyHit;

    @Unique
    private BlueRoseCombatHandler.ActiveHitContext abyssalrpg$activeBlueRoseHit;

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$beginDualBladeAttack(Entity target, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (com.abyssalrpg.combat.KiritoDualBladesHandler.isServerAttackBlocked(self)) {
            ci.cancel();
            return;
        }
        this.abyssalrpg$activeDualBladeHit = DualBladeCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeTogetsuHit = TogetsuCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeExcaliburHit = ExcaliburCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeSeaHit = SeaWeaponsCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeMuramasaHit = MuramasaCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeCrimsonPolearmHit = CrimsonPolearmCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeKatanaHit = KatanaCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeNightSkyHit = NightSkyCombatHandler.beginPlayerAttack(self, target);
        this.abyssalrpg$activeBlueRoseHit = BlueRoseCombatHandler.beginPlayerAttack(self, target);
    }

    @ModifyArg(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 1)
    private float abyssalrpg$scaleDualBladeAttackDamage(float amount) {
        if (this.abyssalrpg$activeDualBladeHit != null) {
            return DualBladeCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeTogetsuHit != null) {
            return TogetsuCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeExcaliburHit != null) {
            return ExcaliburCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeSeaHit != null) {
            return SeaWeaponsCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeMuramasaHit != null) {
            return MuramasaCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeCrimsonPolearmHit != null) {
            return CrimsonPolearmCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeKatanaHit != null) {
            return KatanaCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeNightSkyHit != null) {
            return NightSkyCombatHandler.modifyAttackDamage(amount);
        }
        if (this.abyssalrpg$activeBlueRoseHit != null) {
            return BlueRoseCombatHandler.modifyAttackDamage(amount);
        }
        return amount;
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void abyssalrpg$finishDualBladeAttack(Entity target, CallbackInfo ci) {
        if (this.abyssalrpg$activeDualBladeHit != null) {
            DualBladeCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeDualBladeHit;
            this.abyssalrpg$activeDualBladeHit = null;
            DualBladeCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeTogetsuHit != null) {
            TogetsuCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeTogetsuHit;
            this.abyssalrpg$activeTogetsuHit = null;
            TogetsuCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeExcaliburHit != null) {
            ExcaliburCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeExcaliburHit;
            this.abyssalrpg$activeExcaliburHit = null;
            ExcaliburCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeSeaHit != null) {
            SeaWeaponsCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeSeaHit;
            this.abyssalrpg$activeSeaHit = null;
            SeaWeaponsCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeMuramasaHit != null) {
            MuramasaCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeMuramasaHit;
            this.abyssalrpg$activeMuramasaHit = null;
            MuramasaCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeCrimsonPolearmHit != null) {
            CrimsonPolearmCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeCrimsonPolearmHit;
            this.abyssalrpg$activeCrimsonPolearmHit = null;
            CrimsonPolearmCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeKatanaHit != null) {
            KatanaCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeKatanaHit;
            this.abyssalrpg$activeKatanaHit = null;
            KatanaCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeNightSkyHit != null) {
            NightSkyCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeNightSkyHit;
            this.abyssalrpg$activeNightSkyHit = null;
            NightSkyCombatHandler.finishPlayerAttack(ctx);
        }
        if (this.abyssalrpg$activeBlueRoseHit != null) {
            BlueRoseCombatHandler.ActiveHitContext ctx = this.abyssalrpg$activeBlueRoseHit;
            this.abyssalrpg$activeBlueRoseHit = null;
            BlueRoseCombatHandler.finishPlayerAttack(ctx);
        }
    }

    /**
     * Cho phép người chơi giữ phím `SHIFT` (Sneak) trên lưng **Kirin** suốt 8 giây để kiềm chế (Rodeo)
     * thay vì tự động nhảy xuống ngựa theo mặc định của Minecraft!
     */
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$holdShiftToRestrainKirin(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (self.getVehicle() instanceof com.abyssalrpg.entity.mythic.KirinGolemEntity kirin
                && kirin.isRodeoSuppressionActive()) {
            cir.setReturnValue(false);
        }
    }
}

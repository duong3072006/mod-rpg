package com.abyssalrpg.client.mixin;

import com.abyssalrpg.client.BlueRoseClientState;
import com.abyssalrpg.client.CerberusArmorClientState;
import com.abyssalrpg.client.CrimsonPolearmClientState;
import com.abyssalrpg.client.DualBladeClientState;
import com.abyssalrpg.client.ExcaliburClientState;
import com.abyssalrpg.client.KatanaClientState;
import com.abyssalrpg.client.MuramasaClientState;
import com.abyssalrpg.client.NightSkyClientState;
import com.abyssalrpg.client.SeaWeaponsClientState;
import com.abyssalrpg.client.TogetsuClientState;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftAttackMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Shadow
    @Nullable
    public Screen screen;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$onDualKnifeAirAttackStart(CallbackInfoReturnable<Boolean> cir) {
        if (this.player == null || this.screen != null || this.player.isSpectator() || this.player.isHandsBusy()) {
            return;
        }
        boolean isDualKnife = this.player.getMainHandItem().is(ModItems.DUAL_KNIFE);
        boolean isTogetsu = this.player.getMainHandItem().is(ModItems.TOGETSU);
        boolean isExcalibur = this.player.getMainHandItem().is(ModItems.EXCALIBUR);
        boolean isKatana = this.player.getMainHandItem().is(ModItems.KATANA);
        boolean isSeaTrident = this.player.getMainHandItem().is(ModItems.SEA_TRIDENT);
        boolean isMuramasa = this.player.getMainHandItem().is(ModItems.MURAMASA);
        boolean isCrimsonPolearm = this.player.getMainHandItem().is(ModItems.CRIMSON_POLEARM);
        boolean isNightSkyBlade = this.player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE);
        boolean isBlueRoseSword = this.player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD);
        if (!isDualKnife && !isTogetsu && !isExcalibur && !isKatana && !isSeaTrident
                && !isMuramasa && !isCrimsonPolearm && !isNightSkyBlade && !isBlueRoseSword) {
            return;
        }
        if (isBlueRoseSword) {
            boolean blocked;
            if (this.hitResult == null
                    || this.hitResult.getType() == HitResult.Type.MISS
                    || (this.player.isCreative() && this.hitResult.getType() == HitResult.Type.BLOCK)) {
                blocked = BlueRoseClientState.onClientAirSwing((Minecraft) (Object) this);
            } else {
                blocked = BlueRoseClientState.onClientEntitySwing((Minecraft) (Object) this);
            }
            if (blocked) {
                cir.setReturnValue(false);
            }
            return;
        }
        if (isNightSkyBlade) {
            boolean blocked;
            if (this.hitResult == null
                    || this.hitResult.getType() == HitResult.Type.MISS
                    || (this.player.isCreative() && this.hitResult.getType() == HitResult.Type.BLOCK)) {
                blocked = NightSkyClientState.onClientAirSwing((Minecraft) (Object) this);
            } else {
                blocked = NightSkyClientState.onClientEntitySwing((Minecraft) (Object) this);
            }
            if (blocked) {
                cir.setReturnValue(false);
            }
            return;
        }
        if (isCrimsonPolearm) {
            if (this.hitResult == null
                    || this.hitResult.getType() == HitResult.Type.MISS
                    || (this.player.isCreative() && this.hitResult.getType() == HitResult.Type.BLOCK)) {
                CrimsonPolearmClientState.onClientAirSwing((Minecraft) (Object) this);
            } else {
                // Kích hoạt animation 3D mượt ngay lập tức cả khi chém mục tiêu (ENTITY) lẫn
                // chạm cỏ/block trong Survival!
                CrimsonPolearmClientState.onClientEntitySwing((Minecraft) (Object) this);
            }
            return;
        }
        if (isSeaTrident) {
            if (SeaWeaponsClientState.onClientAttackStart((Minecraft) (Object) this, this.hitResult)) {
                cir.setReturnValue(false);
            }
            return;
        }
        if (this.hitResult == null || this.hitResult.getType() == HitResult.Type.MISS) {
            if (isDualKnife) {
                DualBladeClientState.onClientAirSwing((Minecraft) (Object) this);
            } else if (isTogetsu) {
                TogetsuClientState.onClientAirSwing((Minecraft) (Object) this);
            } else if (isExcalibur) {
                ExcaliburClientState.onClientAirSwing((Minecraft) (Object) this);
            } else if (isKatana) {
                KatanaClientState.onClientAirSwing((Minecraft) (Object) this);
            } else {
                MuramasaClientState.onClientAirSwing((Minecraft) (Object) this);
            }
        } else if (isDualKnife && this.hitResult instanceof EntityHitResult ehr) {
            if (DualBladeClientState.onClientEntityAttackStart((Minecraft) (Object) this, ehr.getEntity().getId())) {
                cir.setReturnValue(false);
            }
        } else if (isDualKnife && DualBladeClientState.onClientAirBlockAttackStart((Minecraft) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void abyssalrpg$onEmptyHandRightClickTail(CallbackInfo ci) {
        if (this.player == null || this.screen != null || this.player.isSpectator() || this.player.isHandsBusy()) {
            return;
        }
        if (this.player.getMainHandItem().isEmpty() && this.player.getOffhandItem().isEmpty()) {
            CerberusArmorClientState.onClientEmptyHandRightClick((Minecraft) (Object) this);
        }
    }
}

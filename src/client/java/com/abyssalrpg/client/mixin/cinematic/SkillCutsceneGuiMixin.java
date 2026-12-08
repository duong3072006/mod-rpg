package com.abyssalrpg.client.mixin.cinematic;

import com.abyssalrpg.client.cinematic.SkillCutsceneManager;
import com.abyssalrpg.client.entity.boss.wezaemon.WezaemonTenseiCamera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated Temporary HUD Suppression Mixin (`Gui`):
 * Cleanly hides Hotbar, Crosshair, Health/Armor/Food/XP, Status Icons, Scoreboard, and Overlay Actionbars
 * ONLY while a cinematic cutscene hides HUD (`SkillCutsceneManager` or `WezaemonTenseiCutscene` ticks `0..80`,
 * restoring Hotbar/HP/Shield early at Tick `81` for Parry!) — NEVER mutates `options.hideGui`!
 */
@Mixin(Gui.class)
public abstract class SkillCutsceneGuiMixin {
    private static boolean abyssalrpg$shouldHideHud() {
        return SkillCutsceneManager.isActive() || WezaemonTenseiCamera.shouldHideVanillaHud();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideCrosshairInCutscene(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (abyssalrpg$shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideHotbarInCutscene(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (abyssalrpg$shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideXpLevelInCutscene(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (abyssalrpg$shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideEffectsInCutscene(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (abyssalrpg$shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideScoreboardInCutscene(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (abyssalrpg$shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideOverlayMsgInCutscene(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (abyssalrpg$shouldHideHud()) ci.cancel();
    }
}

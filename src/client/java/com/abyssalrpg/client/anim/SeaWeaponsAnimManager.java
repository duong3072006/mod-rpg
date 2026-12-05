package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.abyssal.AbyssalActionType;
import com.abyssalrpg.client.anim.abyssal.AbyssalMixinBridge;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Facade tương thích ngược cho bộ rig **Hải Thần Đinh Ba**, ủy quyền 100% sang {@link AbyssalMixinBridge}.
 */
public final class SeaWeaponsAnimManager {
    private SeaWeaponsAnimManager() {}

    public static long getClientTick() {
        return AbyssalMixinBridge.getClientTick();
    }

    public static boolean isHoldingSeaWeapons(@Nullable Player player) {
        return AbyssalMixinBridge.isHoldingAbyssal(player);
    }

    public static boolean shouldMirrorLanternOffhand(@Nullable Player player) {
        return AbyssalMixinBridge.shouldMirrorLanternOffhand(player);
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        return AbyssalMixinBridge.getLastComputedPose(playerId);
    }

    public static float getActionProgress(int playerId, float pt) {
        return AbyssalMixinBridge.getActionProgress(playerId, pt);
    }

    public static AbyssalActionType getActionType(int playerId) {
        return AbyssalMixinBridge.getActionType(playerId);
    }

    public static SeaWeaponsMoveType getMoveType(int playerId) {
        return AbyssalMixinBridge.getMoveType(playerId);
    }

    public static float getSprintBlend(int playerId, float pt) {
        return AbyssalMixinBridge.getSprintBlend(playerId, pt);
    }

    public static float getGuardBlend(int playerId, float pt) {
        return AbyssalMixinBridge.getGuardBlend(playerId, pt);
    }

    public static float getFirstPersonGuardProgress(int playerId, float pt) {
        return AbyssalMixinBridge.getFirstPersonGuardProgress(playerId, pt);
    }

    public static float getCrouchBlend(int playerId, float pt) {
        return AbyssalMixinBridge.getCrouchBlend(playerId, pt);
    }

    public static float getAirBlend(int playerId, float pt) {
        return AbyssalMixinBridge.getAirBlend(playerId, pt);
    }

    public static float getCastGlowBoost(int playerId, boolean isLantern) {
        return AbyssalMixinBridge.getCastGlowBoost(playerId, isLantern, 0.0F);
    }

    public static float getCastGlowBoost(int playerId, boolean isLantern, float pt) {
        return AbyssalMixinBridge.getCastGlowBoost(playerId, isLantern, pt);
    }

    public static boolean isPlunging(int playerId) {
        return AbyssalMixinBridge.isPlunging(playerId);
    }

    public static void triggerMove(int playerId, SeaWeaponsMoveType move, float durationTicks) {
        AbyssalMixinBridge.triggerMove(playerId, move, durationTicks);
    }

    public static void startPlunge(int playerId) {
        AbyssalMixinBridge.startPlunge(playerId);
    }

    public static void onPlungeLanded(int playerId) {
        AbyssalMixinBridge.onPlungeLanded(playerId);
    }

    public static void cancelPlunge(int playerId) {
        AbyssalMixinBridge.cancelPlunge(playerId);
    }

    public static void triggerGuardRecoil(int playerId) {
        AbyssalMixinBridge.triggerGuardRecoil(playerId);
    }

    public static void triggerHitStop(int playerId, float ticks) {
        AbyssalMixinBridge.triggerHitStop(playerId, ticks);
    }

    public static void clearAll() {
        AbyssalMixinBridge.clearAll();
    }

    public static void tickClient(Minecraft mc) {
        AbyssalMixinBridge.tickClient(mc);
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        return AbyssalMixinBridge.applyPlayerPose(player, partialTick, limbSwingAmount, ageInTicks);
    }
}

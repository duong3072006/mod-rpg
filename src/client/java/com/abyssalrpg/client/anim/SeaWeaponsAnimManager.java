package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.abyssal.AbyssalActionType;
import com.abyssalrpg.client.anim.abyssal.AbyssalMixinBridge;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Facade tương thích ngược cho toàn bộ hệ thống animation **Hải Thần Đinh Ba & Đèn Lồng Biển**,
 * ủy quyền 100% logic sang gói {@link com.abyssalrpg.client.anim.abyssal.AbyssalMixinBridge}.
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

    public static float getCrouchBlend(int playerId, float pt) {
        return AbyssalMixinBridge.getCrouchBlend(playerId, pt);
    }

    public static float getAirBlend(int playerId, float pt) {
        return AbyssalMixinBridge.getAirBlend(playerId, pt);
    }

    public static float getCastGlowBoost(int playerId, boolean isLantern) {
        return AbyssalMixinBridge.getCastGlowBoost(playerId, isLantern);
    }

    public static void triggerMove(int playerId, SeaWeaponsMoveType move, float durationTicks) {
        AbyssalMixinBridge.triggerMove(playerId, move, durationTicks);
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

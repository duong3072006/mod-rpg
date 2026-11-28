package com.abyssalrpg.client.anim.abyssal;

import net.minecraft.world.entity.player.Player;

/**
 * Tư thế di chuyển nền cho bộ animation Đinh Ba & Đèn Lồng Biển Sâu.
 */
public enum AbyssalStance {
    STANDING,
    WALKING,
    SPRINTING,
    CROUCHING,
    AIRBORNE;

    public static AbyssalStance resolve(Player player, float walkSpeed, boolean sprinting) {
        if (!player.onGround() && !player.isInWater()) {
            return AIRBORNE;
        }
        if (player.isCrouching()) {
            return CROUCHING;
        }
        if (sprinting) {
            return SPRINTING;
        }
        return walkSpeed > 0.08F ? WALKING : STANDING;
    }
}

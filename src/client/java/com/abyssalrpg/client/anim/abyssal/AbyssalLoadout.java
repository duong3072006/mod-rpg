package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Nhận diện 2 thế cầm thích ứng cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - `TWO_HANDED`: Tay phụ trống (`offhand.isEmpty()`) -> cầm Đinh Ba 2 tay ngang thân/chĩa mũi.
 * - `ONE_HANDED`: Tay phụ có vật phẩm (đèn lồng, khiên, totem...) -> cầm Đinh Ba 1 tay, giữ nguyên tay trái vanilla.
 */
public enum AbyssalLoadout {
    NONE,
    ONE_HANDED,
    TWO_HANDED;

    public boolean isActive() {
        return this != NONE;
    }

    public boolean isTwoHanded() {
        return this == TWO_HANDED;
    }

    /** Tay phụ trống -> cầm Đèn Lồng Biển gốc (ẩn tạm thời khi Guard/Combo/Skill 2 tay). */
    public boolean hasLantern() {
        return this == TWO_HANDED;
    }

    public static AbyssalLoadout resolve(@Nullable Player player) {
        if (player == null
                || !player.isAlive()
                || !player.getMainHandItem().is(ModItems.SEA_TRIDENT)
                || player.isFallFlying()
                || player.isSwimming()
                || player.isSleeping()
                || player.isAutoSpinAttack()) {
            return NONE;
        }
        return player.getOffhandItem().isEmpty() ? TWO_HANDED : ONE_HANDED;
    }
}

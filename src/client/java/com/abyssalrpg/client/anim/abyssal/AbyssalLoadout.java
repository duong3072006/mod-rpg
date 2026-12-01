package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Nhận diện 2 trạng thái trang bị cho vũ khí Biển Sâu (`abyssalrpg:sea_trident`):
 * - `TRIDENT_WITH_LANTERN`: Cầm Đinh Ba tay phải & ô tay phụ trống -> đồng bộ Đèn Lồng Biển tay trái.
 * - `TRIDENT_ONLY`: Cầm Đinh Ba tay phải & ô tay phụ đang trang bị vật phẩm khác -> chỉ điều khiển Đinh Ba tay phải.
 */
public enum AbyssalLoadout {
    NONE,
    TRIDENT_ONLY,
    TRIDENT_WITH_LANTERN;

    public boolean isActive() {
        return this != NONE;
    }

    public boolean hasLantern() {
        return this == TRIDENT_WITH_LANTERN;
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
        return player.getOffhandItem().isEmpty() ? TRIDENT_WITH_LANTERN : TRIDENT_ONLY;
    }
}

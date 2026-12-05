package com.abyssalrpg.client.anim.nightsky;

import com.abyssalrpg.registry.ModItems;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Bộ quản lý chuỗi Combo 5 nhịp + 3 đòn ngữ cảnh + 2 Tuyệt Kỹ phía Client cho
 * **Night-Sky Blade**.
 */
public final class NightSkyComboState {
    public static final long COMBO_WINDOW_MS = 1450L;
    private static final Map<UUID, Entry> PLAYER_STATES = new HashMap<>();

    private NightSkyComboState() {
    }

    private static final class Entry {
        NightSkyActionType action;
        long startTimeMs;
    }

    public static boolean isHoldingNightSky(@Nullable Player player) {
        if (player == null || !player.isAlive()
                || player.isFallFlying() || player.isSwimming()
                || player.isSleeping() || player.isAutoSpinAttack()) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        return main != null && !main.isEmpty() && main.is(ModItems.NIGHT_SKY_BLADE);
    }

    /** Tìm Night-Sky Blade trên tay chính, tay phụ hoặc trên thanh hotbar (`0..8`) để hiển thị vỏ kiếm sau lưng! */
    public static ItemStack findNightSkyStack(@Nullable Player player) {
        if (player == null || !player.isAlive()) {
            return ItemStack.EMPTY;
        }
        ItemStack main = player.getMainHandItem();
        if (main != null && !main.isEmpty() && main.is(ModItems.NIGHT_SKY_BLADE)) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off != null && !off.isEmpty() && off.is(ModItems.NIGHT_SKY_BLADE)) {
            return off;
        }
        Inventory inv = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack st = inv.getItem(slot);
            if (!st.isEmpty() && st.is(ModItems.NIGHT_SKY_BLADE)) {
                return st;
            }
        }
        return ItemStack.EMPTY;
    }

    public static Optional<TriggeredAction> onContextualSwing(Player player) {
        if (!isHoldingNightSky(player)) {
            return Optional.empty();
        }
        long now = System.currentTimeMillis();
        Entry entry = PLAYER_STATES.computeIfAbsent(player.getUUID(), k -> new Entry());

        NightSkyActionType chosen;
        if (!player.onGround()) {
            chosen = NightSkyActionType.AIR_SLASH;
        } else if (player.isSprinting()) {
            chosen = NightSkyActionType.DASH_THRUST;
        } else if (player.isCrouching()) {
            chosen = NightSkyActionType.CROUCH_UPPERCUT;
        } else if (entry.action == null || (now - entry.startTimeMs) > COMBO_WINDOW_MS) {
            chosen = NightSkyActionType.ATTACK_1;
        } else {
            chosen = NightSkyActionType.nextGroundStep(entry.action);
        }

        entry.action = chosen;
        entry.startTimeMs = now;
        return Optional.of(new TriggeredAction(chosen, chosen.clipName()));
    }

    public static void triggerExactAction(UUID playerId, NightSkyActionType action) {
        if (playerId == null || action == null) {
            return;
        }
        Entry entry = PLAYER_STATES.computeIfAbsent(playerId, k -> new Entry());
        entry.action = action;
        entry.startTimeMs = System.currentTimeMillis();
    }

    public static Optional<TriggeredAction> triggerWeaponArt(Player player, int artIndex) {
        if (!isHoldingNightSky(player)) {
            return Optional.empty();
        }
        NightSkyActionType art = (artIndex == 2) ? NightSkyActionType.WEAPON_ART_2 : NightSkyActionType.WEAPON_ART_1;
        Entry entry = PLAYER_STATES.computeIfAbsent(player.getUUID(), k -> new Entry());
        entry.action = art;
        entry.startTimeMs = System.currentTimeMillis();
        return Optional.of(new TriggeredAction(art, art.clipName()));
    }

    public static Optional<ActiveAction> getActive(@Nullable UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        Entry entry = PLAYER_STATES.get(playerId);
        if (entry == null || entry.action == null) {
            return Optional.empty();
        }
        long elapsed = System.currentTimeMillis() - entry.startTimeMs;
        long dur = entry.action.durationMs();
        if (elapsed > Math.max(COMBO_WINDOW_MS, dur + 200L)) {
            PLAYER_STATES.remove(playerId);
            return Optional.empty();
        }
        float progress = elapsed >= dur ? 1.0f : (float) elapsed / (float) dur;
        return Optional.of(new ActiveAction(entry.action, progress));
    }

    public static void clearPlayer(@Nullable UUID playerId) {
        if (playerId != null) {
            PLAYER_STATES.remove(playerId);
        }
    }

    public static void clearAll() {
        PLAYER_STATES.clear();
    }

    public record TriggeredAction(NightSkyActionType action, String clipName) {
    }

    public record ActiveAction(NightSkyActionType action, float progress) {
    }
}

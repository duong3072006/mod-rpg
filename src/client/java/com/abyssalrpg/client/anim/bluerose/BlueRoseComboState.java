package com.abyssalrpg.client.anim.bluerose;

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
 * Bộ quản lý trạng thái Combo 5 nhịp + 3 đòn ngữ cảnh + 2 Tuyệt Kỹ + Rút/Tra kiếm (`draw`/`sheath`)
 * phía Client cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**.
 */
public final class BlueRoseComboState {
    public static final long COMBO_WINDOW_MS = 1450L;
    private static final Map<UUID, Entry> PLAYER_STATES = new HashMap<>();

    private BlueRoseComboState() {}

    private static final class Entry {
        BlueRoseActionType action;
        long startTimeMs;
    }

    public static boolean isHoldingBlueRose(@Nullable Player player) {
        if (player == null || !player.isAlive()
                || player.isFallFlying() || player.isSwimming()
                || player.isSleeping() || player.isAutoSpinAttack()) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        return main != null && !main.isEmpty() && main.is(ModItems.BLUE_ROSE_SWORD);
    }

    /** Trả về `ItemStack` của Blue Rose Sword tìm thấy trên tay chính, tay phụ hoặc trên thanh Hotbar (slot 0..8). */
    public static ItemStack findBlueRoseStack(@Nullable Player player) {
        if (player == null || !player.isAlive()) {
            return ItemStack.EMPTY;
        }
        ItemStack main = player.getMainHandItem();
        if (main != null && !main.isEmpty() && main.is(ModItems.BLUE_ROSE_SWORD)) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off != null && !off.isEmpty() && off.is(ModItems.BLUE_ROSE_SWORD)) {
            return off;
        }
        Inventory inv = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack st = inv.getItem(slot);
            if (!st.isEmpty() && st.is(ModItems.BLUE_ROSE_SWORD)) {
                return st;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean hasBlueRoseOnHotbarOrHands(@Nullable Player player) {
        return !findBlueRoseStack(player).isEmpty();
    }

    public static Optional<TriggeredAction> onEquipDraw(Player player) {
        if (!isHoldingBlueRose(player)) {
            return Optional.empty();
        }
        Entry entry = PLAYER_STATES.computeIfAbsent(player.getUUID(), k -> new Entry());
        entry.action = BlueRoseActionType.DRAW;
        entry.startTimeMs = System.currentTimeMillis();
        return Optional.of(new TriggeredAction(BlueRoseActionType.DRAW, BlueRoseActionType.DRAW.clipName()));
    }

    public static Optional<TriggeredAction> onContextualSwing(Player player) {
        if (!isHoldingBlueRose(player)) {
            return Optional.empty();
        }
        long now = System.currentTimeMillis();
        Entry entry = PLAYER_STATES.computeIfAbsent(player.getUUID(), k -> new Entry());

        BlueRoseActionType chosen;
        if (!player.onGround()) {
            chosen = BlueRoseActionType.AIR_SLASH;
        } else if (player.isSprinting()) {
            chosen = BlueRoseActionType.DASH_THRUST;
        } else if (player.isCrouching()) {
            chosen = BlueRoseActionType.CROUCH_UPPERCUT;
        } else if (entry.action == null || !entry.action.isGroundComboStep() || (now - entry.startTimeMs) > COMBO_WINDOW_MS) {
            chosen = BlueRoseActionType.ATTACK_1;
        } else {
            chosen = BlueRoseActionType.nextGroundStep(entry.action);
        }

        entry.action = chosen;
        entry.startTimeMs = now;
        return Optional.of(new TriggeredAction(chosen, chosen.clipName()));
    }

    public static void triggerExactAction(UUID playerId, BlueRoseActionType action) {
        if (playerId == null || action == null) {
            return;
        }
        Entry entry = PLAYER_STATES.computeIfAbsent(playerId, k -> new Entry());
        entry.action = action;
        entry.startTimeMs = System.currentTimeMillis();
    }

    public static Optional<TriggeredAction> triggerWeaponArt(Player player, int artIndex) {
        if (!isHoldingBlueRose(player)) {
            return Optional.empty();
        }
        BlueRoseActionType art = (artIndex == 2) ? BlueRoseActionType.WEAPON_ART_2 : BlueRoseActionType.WEAPON_ART_1;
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

    public record TriggeredAction(BlueRoseActionType action, String clipName) {}
    public record ActiveAction(BlueRoseActionType action, float progress) {}
}

package com.abyssalrpg.client.anim.nightsky;

import com.abyssalrpg.combat.KiritoDualBladesHandler;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Bộ quản lý chuỗi Combo chuẩn 60+ FPS (`SmoothAnimMath` sub-tick `partialTick` + HitStop mượt) cho **Night-Sky Blade**:
 * - Hỗ trợ cả Đơn Kiếm (5-Hit Combo) lẫn Song Kiếm kết hợp Blue Rose (**10-Hit Dual-Blades Combo**, cửa sổ `45 ticks`).
 * - Quét toàn bộ túi đồ (`0..35`) để hiển thị kiếm nằm trong bao đeo chéo trên lưng khi cất vào túi!
 */
public final class NightSkyComboState {
    public static final float SOLO_COMBO_WINDOW_TICKS = 36.0F; // 1.8s
    public static final float DUAL_COMBO_WINDOW_TICKS = 34.0F; // 1.7s
    /** Tắt dần hàm mũ độc lập FPS (`blendSpeed = 14.0F`) về tư thế đứng `Idle` khi hết cửa sổ combo (`~7.5t` chạm `99.5%`)! */
    public static final float COMBO_RECOVERY_BLEND_SPEED = 14.0F;
    public static final float COMBO_BLEND_OUT_TICKS = 7.5F;
    /** Giữ nhịp follow-through ngắn (`2.5t`) sau đòn chốt hạ Hit 6 / ngữ cảnh trước khi thu mượt bằng damping mũ về Idle. */
    public static final float FINISHER_HOLD_TICKS = 2.5F;
    /** Cross-fade mượt 3 ticks về dáng đứng chữ V ngược sau khi kết thúc các Skill Song Kiếm. */
    public static final float DUAL_SKILL_BLEND_OUT_TICKS = 3.0F;

    private static final Map<UUID, Entry> PLAYER_STATES = new HashMap<>();

    private NightSkyComboState() {}

    private static final class Entry {
        NightSkyActionType action;
        long startTick;
        float hitStopAccumulated = 0.0F;
        float hitStopRemaining = 0.0F;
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

    /** Tìm Night-Sky Blade trên tay chính, tay phụ hoặc toàn bộ túi đồ (`0..35`) để vẽ cặp bao chéo trên lưng! */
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
        int size = inv.items.size();
        for (int slot = 0; slot < size; slot++) {
            ItemStack st = inv.items.get(slot);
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
        long nowTick = NightSkyMixinBridge.getClientTick();
        Entry entry = PLAYER_STATES.computeIfAbsent(player.getUUID(), k -> new Entry());

        NightSkyActionType chosen;
        if (KiritoDualBladesHandler.isKiritoTwinBlades(player)) {
            float elapsed = SmoothAnimMath.exactElapsed(nowTick, entry.startTick, 0.0F);
            if (entry.action == null || !entry.action.isDualComboStep() || elapsed > DUAL_COMBO_WINDOW_TICKS) {
                chosen = NightSkyActionType.DUAL_1;
            } else {
                chosen = NightSkyActionType.nextDualStep(entry.action);
            }
        } else {
            float elapsed = SmoothAnimMath.exactElapsed(nowTick, entry.startTick, 0.0F);
            if (!player.onGround()) {
                chosen = NightSkyActionType.AIR_SLASH;
            } else if (player.isSprinting()) {
                chosen = NightSkyActionType.DASH_THRUST;
            } else if (player.isCrouching()) {
                chosen = NightSkyActionType.CROUCH_UPPERCUT;
            } else if (entry.action == null || !entry.action.isGroundComboStep() || elapsed > SOLO_COMBO_WINDOW_TICKS) {
                chosen = NightSkyActionType.ATTACK_1;
            } else {
                chosen = NightSkyActionType.nextGroundStep(entry.action);
            }
        }

        entry.action = chosen;
        entry.startTick = nowTick;
        entry.hitStopAccumulated = 0.0F;
        entry.hitStopRemaining = 0.0F;
        return Optional.of(new TriggeredAction(chosen, chosen.clipName()));
    }

    public static void triggerExactAction(UUID playerId, NightSkyActionType action) {
        if (playerId == null || action == null) {
            return;
        }
        Entry entry = PLAYER_STATES.computeIfAbsent(playerId, k -> new Entry());
        entry.action = action;
        entry.startTick = NightSkyMixinBridge.getClientTick();
        entry.hitStopAccumulated = 0.0F;
        entry.hitStopRemaining = 0.0F;
    }

    public static void applyHitStop(@Nullable UUID playerId, int ticks) {
        if (playerId == null || ticks <= 0) {
            return;
        }
        Entry entry = PLAYER_STATES.get(playerId);
        if (entry != null) {
            entry.hitStopRemaining = Math.max(entry.hitStopRemaining, (float) ticks);
        }
    }

    public static void tickHitStops() {
        for (Entry entry : PLAYER_STATES.values()) {
            if (entry.hitStopRemaining > 0.0F) {
                float step = Math.min(1.0F, entry.hitStopRemaining);
                entry.hitStopAccumulated += step;
                entry.hitStopRemaining = Math.max(0.0F, entry.hitStopRemaining - step);
            }
        }
    }

    public static Optional<TriggeredAction> triggerWeaponArt(Player player, int artIndex) {
        if (!isHoldingNightSky(player)) {
            return Optional.empty();
        }
        NightSkyActionType art = (artIndex == 2) ? NightSkyActionType.WEAPON_ART_2 : NightSkyActionType.WEAPON_ART_1;
        triggerExactAction(player.getUUID(), art);
        return Optional.of(new TriggeredAction(art, art.clipName()));
    }

    public static float getElapsedTicks(@Nullable UUID playerId, float partialTick) {
        if (playerId == null) {
            return 0.0F;
        }
        Entry entry = PLAYER_STATES.get(playerId);
        if (entry == null || entry.action == null) {
            return 0.0F;
        }
        return SmoothAnimMath.exactElapsedWithHitStop(
                NightSkyMixinBridge.getClientTick(), entry.startTick, partialTick,
                entry.hitStopAccumulated, entry.hitStopRemaining);
    }

    public static Optional<ActiveAction> getActive(@Nullable UUID playerId) {
        return getActive(playerId, 0.0F);
    }

    public static Optional<ActiveAction> getActive(@Nullable UUID playerId, float partialTick) {
        if (playerId == null) {
            return Optional.empty();
        }
        Entry entry = PLAYER_STATES.get(playerId);
        if (entry == null || entry.action == null) {
            return Optional.empty();
        }
        float elapsed = SmoothAnimMath.exactElapsedWithHitStop(
                NightSkyMixinBridge.getClientTick(), entry.startTick, partialTick,
                entry.hitStopAccumulated, entry.hitStopRemaining);
        float dur = entry.action.durationTicks();
        float window = entry.action.isDualComboStep() ? DUAL_COMBO_WINDOW_TICKS : SOLO_COMBO_WINDOW_TICKS;
        boolean contextualSwing = (entry.action == NightSkyActionType.AIR_SLASH
                || entry.action == NightSkyActionType.DASH_THRUST
                || entry.action == NightSkyActionType.CROUCH_UPPERCUT);
        float blendOutTicks = (entry.action.isComboStep() || contextualSwing)
                ? COMBO_BLEND_OUT_TICKS
                : (entry.action.isDualSkill() ? DUAL_SKILL_BLEND_OUT_TICKS : 0.0F);
        // Đòn nối chuỗi giữ thế kết thúc cho tới tận cuối cửa sổ combo (36-40t) -> rồi thu mượt 5 ticks về Idle!
        float holdTicks;
        if (entry.action.isComboChainableStep()) {
            holdTicks = Math.max(0.0F, window - dur);
        } else if (entry.action.isComboFinisher() || contextualSwing) {
            holdTicks = FINISHER_HOLD_TICKS;
        } else {
            holdTicks = 0.0F;
        }
        float poseTotal = dur + holdTicks + blendOutTicks;
        if (elapsed > Math.max(window + blendOutTicks, poseTotal + 2.0F)) {
            PLAYER_STATES.remove(playerId);
            return Optional.empty();
        }
        float progress = SmoothAnimMath.progress(elapsed, dur);
        float blendOut = 0.0F;
        if (blendOutTicks > 0.0F && elapsed > dur + holdTicks) {
            float recTicks = elapsed - dur - holdTicks;
            if (entry.action.isComboStep() || contextualSwing) {
                float recSec = recTicks * 0.05F;
                float expBlend = 1.0F - (float) Math.exp(-COMBO_RECOVERY_BLEND_SPEED * recSec);
                blendOut = (recTicks >= blendOutTicks) ? 1.0F : Mth.clamp(expBlend / 0.995F, 0.0F, 1.0F);
            } else {
                blendOut = SmoothAnimMath.easeInOutCubic(Mth.clamp(recTicks / blendOutTicks, 0.0F, 1.0F));
            }
        } else if (blendOutTicks <= 0.0F && elapsed >= dur) {
            blendOut = 1.0F;
        }
        return Optional.of(new ActiveAction(entry.action, progress, elapsed, blendOut));
    }

    public static void clearPlayer(@Nullable UUID playerId) {
        if (playerId != null) {
            PLAYER_STATES.remove(playerId);
        }
    }

    public static void clearAll() {
        PLAYER_STATES.clear();
    }

    public record TriggeredAction(NightSkyActionType action, String clipName) {}

    public record ActiveAction(NightSkyActionType action, float progress, float elapsedTicks, float recoveryBlendOut) {
        public boolean isPoseActive() {
            return progress < 0.999F || recoveryBlendOut < 0.999F;
        }
    }
}

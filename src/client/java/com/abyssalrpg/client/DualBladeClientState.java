package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.combat.DualBladeCombatHandler;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.network.DualBladeSlashC2SPayload;
import com.abyssalrpg.network.DualBladeVfxPayload;
import com.abyssalrpg.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Cầu nối Client & bộ nhận diện Input Trigger cho **Dual Knife** (Hybrid Grip):
 * <ul>
 *   <li><b>6-Hit Combo ({@code COMBO_1..6})</b>: cửa sổ 28 ticks (1.4s), hỗ trợ Hold-to-Slash theo Attack Speed.</li>
 *   <li><b>4 Nhánh Combo Mở Rộng</b>: {@code GUILLOTINE_DROP} (trên không không cần fallDistance >= 1.5),
 *       {@code LOW_SLIP_LUNGE} (Sprint + LMB nối thẳng Hit 3),
 *       {@code TWIN_SPIRAL_PIERCE} (Shift + W + LMB),
 *       {@code REVERSE_SWEEPING_RETREAT} (Shift + S + LMB).</li>
 *   <li><b>Tuyệt Kỹ [R] Spinning Slash (Levi Ackerman)</b>: Lướt 7.5b / 14t, bấm LMB giữa dash để tung ngay GĐ 2 Chữ X.</li>
 *   <li><b>0 hạt vanilla & 0 vòng phép</b>: toàn bộ VFX chỉ giữ lại vệt chém mờ mượt Đỏ–Xanh khi vung đao.</li>
 * </ul>
 */
public final class DualBladeClientState {
    private static long lastSwingTick = -100L;
    private static long shiftBranchCooldownUntilTick = -1000L;
    private static long plungeCooldownUntilTick = -1000L;
    private static boolean localPlunging = false;
    private static int localPlungeTicks = 0;
    private static long parryCounterUntilTick = -1000L;
    private static boolean wasAttackKeyDown = false;
    private static int localPredictedStep = 0;
    private static DualBladeMoveType lastLocalMove = DualBladeMoveType.COMBO_1;
    @Nullable
    private static DualBladeMoveType lastExtensionMove = null;
    private static long lastExtensionTick = -1000L;
    private static final float EXTENSION_BANNER_TICKS = 16.0F;

    private DualBladeClientState() {}

    public static boolean isComboExtension(@Nullable DualBladeMoveType move) {
        return move != null && move.isExtendedCombo();
    }

    public static boolean canStartPlunge(@Nullable LocalPlayer player) {
        return false;
    }

    private static void onLocalExtensionTriggered(LocalPlayer player, DualBladeMoveType move, long tick) {
        lastExtensionMove = move;
        lastExtensionTick = tick;
        float pitch = (move == DualBladeMoveType.TWIN_SPIRAL_PIERCE) ? 1.72F : 1.50F;
        player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.36F, pitch);
    }

    public static int getActiveComboStep() {
        if (lastSwingTick < 0L) return 0;
        long elapsed = DualBladeAnimManager.getClientTick() - lastSwingTick;
        if (elapsed < 0L || elapsed > DualBladeCombatHandler.COMBO_RESET_TICKS) return 0;
        if (lastLocalMove.isBasicCombo()) return lastLocalMove.id() + 1;
        if (lastLocalMove == DualBladeMoveType.LOW_SLIP_LUNGE) return 2;
        return 0;
    }

    public static float getComboRemainingFrac(float partialTick) {
        if (getActiveComboStep() <= 0) return 0.0F;
        float elapsedF = Math.max(0.0F, (DualBladeAnimManager.getClientTick() - lastSwingTick) + partialTick);
        return Mth.clamp(1.0F - elapsedF / (float) DualBladeCombatHandler.COMBO_RESET_TICKS, 0.0F, 1.0F);
    }

    public static boolean isShiftBranchOnCooldown(long tick) {
        return tick < shiftBranchCooldownUntilTick;
    }

    public static float getShiftBranchCooldownRemainingFrac(float partialTick) {
        long tick = DualBladeAnimManager.getClientTick();
        if (tick >= shiftBranchCooldownUntilTick) return 0.0F;
        return Mth.clamp(
                ((shiftBranchCooldownUntilTick - tick) - partialTick)
                        / (float) DualBladeCombatHandler.SHIFT_BRANCH_COOLDOWN_TICKS,
                0.0F, 1.0F);
    }

    private static float readClientForwardImpulse(LocalPlayer player) {
        float fwd = (player.input != null) ? player.input.forwardImpulse : player.zza;
        if (Math.abs(fwd) <= 0.01F && player.input != null) {
            if (player.input.up && !player.input.down) return 1.0F;
            if (player.input.down && !player.input.up) return -1.0F;
        }
        return fwd;
    }

    @Nullable
    public static DualBladeMoveType getArmedShiftMove(LocalPlayer player) {
        return null;
    }

    private static byte actionForMove(DualBladeMoveType move) {
        return switch (move) {
            case TWIN_SPIRAL_PIERCE -> DualBladeSlashC2SPayload.ACTION_SHIFT_SPIRAL_PIERCE;
            case REVERSE_SWEEPING_RETREAT -> DualBladeSlashC2SPayload.ACTION_SHIFT_RETREAT_CUT;
            default -> DualBladeSlashC2SPayload.ACTION_ATTACK;
        };
    }

    @Nullable
    public static DualBladeMoveType getLastExtensionMove() {
        return lastExtensionMove;
    }

    public static float getExtensionBannerAlpha(float partialTick) {
        if (lastExtensionMove == null) return 0.0F;
        float age = (DualBladeAnimManager.getClientTick() - lastExtensionTick) + partialTick;
        if (age < 0.0F || age >= EXTENSION_BANNER_TICKS) return 0.0F;
        float in = Mth.clamp(age / 2.5F, 0.0F, 1.0F);
        float out = 1.0F - Mth.clamp((age - 7.0F) / (EXTENSION_BANNER_TICKS - 7.0F), 0.0F, 1.0F);
        return in * out;
    }

    public static boolean isParryCounterReady() {
        return DualBladeAnimManager.getClientTick() <= parryCounterUntilTick;
    }

    public static void onSpecialSkillKeyPressed(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || !player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
            return;
        }
        if (DualBladeAnimManager.isSpinningSlashDashing(player.getId())) {
            return;
        }
        ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_CAST_SPINNING_SLASH, -1));
    }

    private static boolean isBlockedByLockedSkill(LocalPlayer player) {
        DualBladeMoveType curMove = DualBladeAnimManager.getMoveType(player.getId());
        float curAlpha = DualBladeAnimManager.getAttackProgress(player.getId(), 0.0F);
        return curMove.isLockedSkill() && curAlpha > 0.001F && curAlpha < 0.85F;
    }

    private static DualBladeMoveType predictNextLocalMove(LocalPlayer player, boolean offhandOccupied, long tick) {
        if (offhandOccupied) {
            return DualBladeMoveType.COMBO_1;
        }
        if (isParryCounterReady()) {
            return DualBladeMoveType.PARRY_LETHAL_COUNTER;
        }
        long elapsed = tick - lastSwingTick;
        if (elapsed > DualBladeCombatHandler.COMBO_RESET_TICKS) {
            localPredictedStep = 0;
        }
        int idx = ((localPredictedStep % 6) + 6) % 6;
        return DualBladeMoveType.byId((byte) idx);
    }

    private static boolean triggerSpinningFinisherIfDashing(LocalPlayer player) {
        if (!DualBladeAnimManager.isSpinningSlashDashing(player.getId())) {
            return false;
        }
        ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_EARLY_SPINNING_FINISHER, -1));
        double actualSpd = Math.max(1.0, player.getAttributeValue(Attributes.ATTACK_SPEED));
        float dur = DualBladeCombatHandler.computeComboDurationTicks(actualSpd, DualBladeMoveType.SPINNING_SLASH_FINISHER);
        DualBladeAnimManager.triggerLocalOptimistic(player, DualBladeMoveType.SPINNING_SLASH_FINISHER, dur, 1.0F);
        player.resetAttackStrengthTicker();
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    public static void onClientAirSwing(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || !player.getMainHandItem().is(ModItems.DUAL_KNIFE) || player.isUsingItem()) {
            return;
        }
        if (triggerSpinningFinisherIfDashing(player)) {
            return;
        }
        if (isBlockedByLockedSkill(player)) {
            return;
        }
        long tick = DualBladeAnimManager.getClientTick();
        boolean offhandOccupied = !player.getOffhandItem().isEmpty();
        DualBladeMoveType move = predictNextLocalMove(player, offhandOccupied, tick);

        boolean specialBranch = (move == DualBladeMoveType.PARRY_LETHAL_COUNTER);
        if (!specialBranch && (tick - lastSwingTick) < 4L) {
            return;
        }

        if (move == DualBladeMoveType.PARRY_LETHAL_COUNTER) {
            parryCounterUntilTick = -1000L;
            ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_PARRY_COUNTER, -1));
            triggerOptimisticMoveAndAdvance(player, move, offhandOccupied, tick);
        } else {
            ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_ATTACK, -1));
            triggerOptimisticMoveAndAdvance(player, move, offhandOccupied, tick);
        }
    }

    public static boolean onClientAirBlockAttackStart(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || !player.getMainHandItem().is(ModItems.DUAL_KNIFE) || player.isUsingItem()) {
            return false;
        }
        boolean intercept = DualBladeAnimManager.isSpinningSlashDashing(player.getId())
                || isParryCounterReady()
                || player.isCreative();
        if (!intercept) {
            return false;
        }
        onClientAirSwing(mc);
        player.resetAttackStrengthTicker();
        player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    public static boolean onClientEntityAttackStart(Minecraft mc, int targetEntityId) {
        LocalPlayer player = mc.player;
        if (player == null || !player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
            return false;
        }
        if (player.isUsingItem()) {
            return true;
        }
        if (triggerSpinningFinisherIfDashing(player)) {
            return true;
        }
        if (isBlockedByLockedSkill(player)) {
            return true;
        }
        long tick = DualBladeAnimManager.getClientTick();
        boolean offhandOccupied = !player.getOffhandItem().isEmpty();
        DualBladeMoveType move = predictNextLocalMove(player, offhandOccupied, tick);

        if (move == DualBladeMoveType.PARRY_LETHAL_COUNTER) {
            parryCounterUntilTick = -1000L;
            ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_PARRY_COUNTER, targetEntityId));
            triggerOptimisticMoveAndAdvance(player, move, offhandOccupied, tick);
            player.resetAttackStrengthTicker();
            player.swing(InteractionHand.MAIN_HAND);
            return true;
        }

        if ((tick - lastSwingTick) < 3L) {
            return true;
        }

        // Standard 6-hit combo lets vanilla Player.attack(target) fire cleanly
        triggerOptimisticMoveAndAdvance(player, move, offhandOccupied, tick);
        return false;
    }

    private static void startLocalGuillotine(LocalPlayer player, long tick) {
        localPlunging = true;
        localPlungeTicks = 0;
        lastSwingTick = tick;
        lastLocalMove = DualBladeMoveType.GUILLOTINE_DROP;
        onLocalExtensionTriggered(player, DualBladeMoveType.GUILLOTINE_DROP, tick);
        plungeCooldownUntilTick = tick + DualBladeCombatHandler.PLUNGE_COOLDOWN_TICKS;
        double actualSpd = Math.max(1.0, player.getAttributeValue(Attributes.ATTACK_SPEED));
        float maxDur = DualBladeCombatHandler.computeComboDurationTicks(actualSpd, DualBladeMoveType.GUILLOTINE_DROP);
        DualBladeAnimManager.startPlunge(player, maxDur);
    }

    private static void triggerOptimisticMoveAndAdvance(LocalPlayer player, DualBladeMoveType move,
                                                        boolean offhandOccupied, long tick) {
        lastSwingTick = tick;
        lastLocalMove = move;
        if (move.isExtendedCombo()) {
            onLocalExtensionTriggered(player, move, tick);
        }
        if (move == DualBladeMoveType.LOW_SLIP_LUNGE) {
            localPredictedStep = 2; // Chains straight to Hit 3
        } else if (move.isBasicCombo()) {
            localPredictedStep = (offhandOccupied ? 0 : (move.id() + 1) % 6);
        }
        double actualSpd = Math.max(1.0, player.getAttributeValue(Attributes.ATTACK_SPEED));
        float dur = DualBladeCombatHandler.computeComboDurationTicks(actualSpd, move);
        DualBladeAnimManager.triggerLocalOptimistic(player, move, dur, 1.0F);
    }

    public static void tickClient(Minecraft mc) {
        DualBladeAnimManager.tickClient(mc);

        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            localPlunging = false;
            localPlungeTicks = 0;
            wasAttackKeyDown = false;
            return;
        }
        if (!player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
            if (localPlunging) {
                DualBladeAnimManager.cancelPlunge(player.getId());
                localPlunging = false;
                localPlungeTicks = 0;
            }
            wasAttackKeyDown = false;
            return;
        }
        if (localPlunging) {
            localPlungeTicks++;
            if (!DualBladeAnimManager.isPlunging(player.getId())) {
                localPlunging = false;
                localPlungeTicks = 0;
            } else if (player.onGround()) {
                DualBladeAnimManager.onPlungeLanded(player.getId());
                localPlunging = false;
                localPlungeTicks = 0;
            } else if (player.isInWater() || player.getAbilities().flying || player.isFallFlying()
                    || player.isPassenger() || player.isUsingItem()
                    || localPlungeTicks >= 30) {
                DualBladeAnimManager.cancelPlunge(player.getId());
                localPlunging = false;
                localPlungeTicks = 0;
            }
        }

        // Hold-to-Slash support synchronized with Attack Speed & Survival block breaking
        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackKeyDown;
        wasAttackKeyDown = attackDown;

        if (!attackDown || justPressed || !WeaponsConfig.get().enableHoldToSlash
                || mc.screen != null || player.isSpectator() || player.isUsingItem()
                || localPlunging || isBlockedByLockedSkill(player)) {
            return;
        }

        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && !player.isCreative()) {
            return;
        }

        long tick = DualBladeAnimManager.getClientTick();
        if (player.getAttackStrengthScale(0.0F) < 0.92F || (tick - lastSwingTick) < 5L) {
            return;
        }

        if (hit instanceof EntityHitResult ehr && ehr.getEntity().isAlive() && ehr.getEntity().isAttackable()
                && mc.gameMode != null) {
            if (!onClientEntityAttackStart(mc, ehr.getEntity().getId())) {
                mc.gameMode.attack(player, ehr.getEntity());
                player.swing(InteractionHand.MAIN_HAND);
            }
        } else {
            onClientAirSwing(mc);
            player.resetAttackStrengthTicker();
            player.swing(InteractionHand.MAIN_HAND);
        }
    }

    public static void handleComboPayload(ClientLevel level, DualBladeComboPayload payload) {
        DualBladeAnimManager.onComboPacket(level, payload);
        Minecraft mc = Minecraft.getInstance();
        long tick = DualBladeAnimManager.getClientTick();
        if (mc.player != null && payload.playerId() == mc.player.getId()) {
            DualBladeMoveType m = payload.moveType();
            if (m != lastLocalMove || (tick - lastSwingTick) > 4L) {
                lastSwingTick = tick;
            }
            lastLocalMove = m;
            if (m.isExtendedCombo()) {
                lastExtensionMove = m;
                lastExtensionTick = tick;
            }
            if (m == DualBladeMoveType.LOW_SLIP_LUNGE) {
                localPredictedStep = 2;
            } else if (m.isBasicCombo()) {
                localPredictedStep = (m.id() + 1) % 6;
            }
            if (DualBladeCombatHandler.isShiftDirectionalMove(m) && shiftBranchCooldownUntilTick < tick + 25L) {
                shiftBranchCooldownUntilTick = tick + DualBladeCombatHandler.SHIFT_BRANCH_COOLDOWN_TICKS;
            }
        }
    }

    public static void handleVfxPayload(ClientLevel level, DualBladeVfxPayload p) {
        long tick = DualBladeAnimManager.getClientTick();

        switch (p.kind()) {
            case DualBladeVfxPayload.KIND_PARRY_CLASH -> {
                boolean isPerfect = (p.comboStep() == 1);
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null && p.playerId() == mc.player.getId()) {
                    if (isPerfect) {
                        parryCounterUntilTick = tick + DualBladeCombatHandler.PARRY_COUNTER_WINDOW_TICKS;
                    } else {
                        DualBladeAnimManager.triggerGuardBlockRecoil(p.playerId());
                    }
                }
            }
            case DualBladeVfxPayload.KIND_HITSTOP -> DualBladeAnimManager.triggerHitStop(
                    p.playerId(), Math.max(1.0F, p.powerTier()));
            case DualBladeVfxPayload.KIND_GUARD_STATE -> {
                // Guard pose smoothly driven by vanilla usingItem sync
            }
            default -> {}
        }
    }
}

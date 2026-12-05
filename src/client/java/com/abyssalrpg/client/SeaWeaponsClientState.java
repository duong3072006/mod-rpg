package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.SeaWeaponsAnimManager;
import com.abyssalrpg.client.anim.abyssal.AbyssalComboState;
import com.abyssalrpg.client.renderer.vfx.SeaWeaponsVfxRenderer;
import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.SeaWeaponsActionC2SPayload;
import com.abyssalrpg.network.SeaWeaponsSyncPayload;
import com.abyssalrpg.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Cầu nối Client cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - **LMB**: 5 đòn Triệu Hồi Đinh Ba Phép Auto-Aim 15b + 4 combo mở rộng (`Sprint+LMB` -> Hit 3,
 *   `Shift+W` *Piercing Rail-Lance*, `Shift+S` *Evasive Ring Ward*, `!onGround` *Aerial Rain Judgment*).
 * - **RMB**: Triệu hồi **Sóng Thần (`Tidal Wave` — bản GitHub, CD 7.0s)**.
 * - **`[R]`**: Kỹ năng **Thập Thương Thần Phạt (`Deca-Trident Barrage`, CD 9.0s)**.
 */
public final class SeaWeaponsClientState {
    private static long lastSwingTick = -100L;
    private static long lastLocalOptimisticTick = -100L;
    private static int localPredictedStep = 0;
    private static SeaWeaponsMoveType lastLocalMove = SeaWeaponsMoveType.TIDAL_COMMAND;
    private static long normalAttackCooldownUntilTick = -1000L;
    private static long shiftBranchCooldownUntilTick = -1000L;
    private static boolean wasAttackDown = false;

    private SeaWeaponsClientState() {}

    public static float getNormalAttackCooldownRemainingFrac(float partialTick) {
        long tick = SeaWeaponsAnimManager.getClientTick();
        if (tick >= normalAttackCooldownUntilTick) {
            return 0.0F;
        }
        return Mth.clamp(
                ((normalAttackCooldownUntilTick - tick) - partialTick)
                        / (float) SeaWeaponsCombatHandler.NORMAL_ATTACK_COOLDOWN_TICKS,
                0.0F, 1.0F);
    }

    public static float getNormalAttackCooldownRemainingSec(float partialTick) {
        long tick = SeaWeaponsAnimManager.getClientTick();
        if (tick >= normalAttackCooldownUntilTick) {
            return 0.0F;
        }
        return Math.max(0.0F, ((normalAttackCooldownUntilTick - tick) - partialTick) / 20.0F);
    }

    public static float getShiftBranchCooldownRemainingFrac(float partialTick) {
        long tick = SeaWeaponsAnimManager.getClientTick();
        if (tick >= shiftBranchCooldownUntilTick) {
            return 0.0F;
        }
        return Mth.clamp(
                ((shiftBranchCooldownUntilTick - tick) - partialTick)
                        / (float) SeaWeaponsCombatHandler.SHIFT_BRANCH_COOLDOWN_TICKS,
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
    public static SeaWeaponsMoveType getArmedShiftMove(LocalPlayer player) {
        return null;
    }

    public static boolean onClientAttackStart(Minecraft mc, @Nullable HitResult hitResult) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy()) {
            return false;
        }
        if (!player.getMainHandItem().is(ModItems.SEA_TRIDENT)) {
            return false;
        }
        SeaWeaponsMoveType cur = SeaWeaponsAnimManager.getMoveType(player.getId());
        float curAlpha = SeaWeaponsAnimManager.getActionProgress(player.getId(), 0.0F);
        if (curAlpha > 0.001F && cur.lockedSkill && curAlpha < 0.85F) {
            return true;
        }

        long tick = SeaWeaponsAnimManager.getClientTick();

        // Cho phép đào block trong Survival
        boolean survivalMiningBlock = (hitResult != null
                && hitResult.getType() == HitResult.Type.BLOCK
                && !player.isCreative());
        if (survivalMiningBlock) {
            return false;
        }

        // Đánh Thường 5-Hit Combo (giãn cách 16t = 0.8s, tầm 32b, giữ chuỗi 65t = 3.25s)
        if (tick < normalAttackCooldownUntilTick) {
            return true;
        }
        if (tick - lastSwingTick > AbyssalComboState.COMBO_WINDOW_TICKS) {
            localPredictedStep = 0;
        }
        lastSwingTick = tick;
        lastLocalOptimisticTick = tick;
        normalAttackCooldownUntilTick = tick + SeaWeaponsCombatHandler.NORMAL_ATTACK_COOLDOWN_TICKS;

        SeaWeaponsMoveType move = SeaWeaponsMoveType.selectAttack(
                player.onGround(), player.isInWater(), player.isFallFlying(), player.isSprinting(), localPredictedStep);
        lastLocalMove = move;
        localPredictedStep = SeaWeaponsMoveType.nextStepAfter(move, localPredictedStep);

        SeaWeaponsAnimManager.triggerMove(player.getId(), move, move.baseDisplayTicks);
        ClientPlayNetworking.send(new SeaWeaponsActionC2SPayload(SeaWeaponsActionC2SPayload.ACTION_ATTACK));
        return true;
    }

    public static void onClientAirSwing(Minecraft mc) {
        onClientAttackStart(mc, mc.hitResult);
    }

    public static void onClientEntitySwing(Minecraft mc) {
        onClientAttackStart(mc, mc.hitResult);
    }

    public static void onWhirlpoolKeyPressed(LocalPlayer player) {
        onWeaponArtKeyPressed(player);
    }

    public static void onWeaponArtKeyPressed(LocalPlayer player) {
        if (!player.getMainHandItem().is(ModItems.SEA_TRIDENT) || player.isSpectator()) {
            return;
        }
        ClientPlayNetworking.send(new SeaWeaponsActionC2SPayload(SeaWeaponsActionC2SPayload.ACTION_CAST_SKILL));
    }

    public static void tickClient(Minecraft mc) {
        SeaWeaponsAnimManager.tickClient(mc);
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackDown = false;
            return;
        }

        if (!player.getMainHandItem().is(ModItems.SEA_TRIDENT) || mc.screen != null || player.isSpectator()) {
            wasAttackDown = false;
            return;
        }

        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackDown;
        wasAttackDown = attackDown;
        HitResult hit = mc.hitResult;
        boolean canHoldCast = (hit == null
                || hit.getType() != HitResult.Type.BLOCK
                || player.isCreative());
        if (attackDown && !justPressed && WeaponsConfig.get().enableHoldToSlash && canHoldCast) {
            onClientAttackStart(mc, hit);
        }
    }

    public static void handleSyncPayload(ClientLevel level, SeaWeaponsSyncPayload p) {
        long tick = SeaWeaponsAnimManager.getClientTick();
        Vec3 pos = new Vec3(p.x(), p.y(), p.z());
        Minecraft mc = Minecraft.getInstance();
        boolean isLocal = mc.player != null && mc.player.getId() == p.playerId();

        switch (p.eventType()) {
            case SeaWeaponsSyncPayload.EVENT_CAST_COMMAND -> {
                SeaWeaponsMoveType move = SeaWeaponsMoveType.byId(p.moveId());
                boolean duplicateEcho = isLocal && (tick - lastLocalOptimisticTick) <= 4L;
                if (!duplicateEcho) {
                    SeaWeaponsAnimManager.triggerMove(p.playerId(), move, p.durationTicks());
                }
                if (isLocal) {
                    lastLocalMove = move;
                    localPredictedStep = SeaWeaponsMoveType.nextStepAfter(move, localPredictedStep);
                    lastSwingTick = tick;
                    if (!move.isShiftExtension() && !move.lockedSkill && move != SeaWeaponsMoveType.TIDAL_WAVE && !duplicateEcho) {
                        normalAttackCooldownUntilTick = tick + SeaWeaponsCombatHandler.NORMAL_ATTACK_COOLDOWN_TICKS;
                    }
                }
            }
            case SeaWeaponsSyncPayload.EVENT_HIT_STOP ->
                    SeaWeaponsAnimManager.triggerHitStop(p.playerId(), p.durationTicks());
            case SeaWeaponsSyncPayload.EVENT_MAGIC_CIRCLE ->
                    SeaWeaponsVfxRenderer.spawnMagicCircle(p.playerId(), p.moveId(), pos,
                            p.yawDeg(), p.pitchDeg(), p.param1(), p.param2(), p.durationTicks(), tick);
            case SeaWeaponsSyncPayload.EVENT_AOE_RING ->
                    SeaWeaponsVfxRenderer.spawnAoeRing(pos, p.param1(), p.param2(), p.durationTicks(), tick);
            case SeaWeaponsSyncPayload.EVENT_TIDAL_WAVE -> {
                SeaWeaponsAnimManager.triggerMove(p.playerId(), SeaWeaponsMoveType.TIDAL_WAVE,
                        SeaWeaponsMoveType.TIDAL_WAVE.baseDisplayTicks);
                SeaWeaponsVfxRenderer.spawnTidalWave(pos, p.yawDeg(), p.param1(), p.param2(), tick, p.durationTicks());
            }
            case SeaWeaponsSyncPayload.EVENT_DECA_START -> {
                SeaWeaponsAnimManager.triggerMove(p.playerId(), SeaWeaponsMoveType.DECA_TRIDENT_BARRAGE,
                        SeaWeaponsMoveType.DECA_TRIDENT_BARRAGE.baseDisplayTicks);
                SeaWeaponsVfxRenderer.spawnDecaGrandCircle(p.playerId(), pos, p.yawDeg(),
                        p.param1(), p.param2(), p.durationTicks(), tick);
            }
            default -> {}
        }
    }
}

package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.renderer.vfx.CrimsonPolearmVfxRenderer;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.combat.CrimsonPolearmMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.network.CrimsonPolearmActionC2SPayload;
import com.abyssalrpg.network.CrimsonPolearmSyncPayload;
import com.abyssalrpg.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Cầu nối Client cho **Crimson Moon's Semblance (`crimson_polearm`)** (Bộ Combo & Animation Thiết Kế Mới):
 * - **LMB:** Combo 5 nhịp Dạng Thương Quý Tộc (`SPEAR_1..5`) / Combo 6 nhịp Dạng Lưỡi Hái Xích Nguyệt (`SCYTHE_1..6`).
 * - **`[R]`:** Đổi mượt giữa Dạng Thương Quý Tộc ↔ Dạng Lưỡi Hái Xích Nguyệt.
 * - **`[G]` / `Mouse4`:** Kích hoạt Skill Đặc Trưng (*Xuyên Phá Huyết Nguyệt* / *Ách Nguyệt Thăng Thiên*).
 * - **Giữ `[RMB]`:** Đỡ Đòn & Parry (0 hiệu ứng khi đỡ thường; "Klang!" + phản đòn khi Parry chuẩn nhịp!).
 * - **VFX Tối Giản:** Chỉ sinh đường chém/đâm nhạt màu đỏ thẫm & Vòng tròn ma pháp 2D Fairy Tail qua {@link CrimsonPolearmVfxRenderer}!
 */
public final class CrimsonPolearmClientState {
    private static long lastAirSwingTick = -100L;
    private static long lastLocalOptimisticTick = -100L;
    private static int localPredictedStep = 0;
    private static boolean wasAttackDown = false;
    private static long spearSkillCdUntilTick = -1000L;
    private static long scytheSkillCdUntilTick = -1000L;
    private static float lastScytheCdDuration = (float) CrimsonPolearmCombatHandler.SCYTHE_SKILL_COOLDOWN_TICKS;

    private CrimsonPolearmClientState() {}

    public static float getSkillCooldownRemainingTicks(boolean scythe, float partialTick) {
        long until = scythe ? scytheSkillCdUntilTick : spearSkillCdUntilTick;
        float maxCd = getSkillCooldownTotalTicks(scythe);
        float now = CrimsonPolearmAnimManager.getClientTick() + partialTick;
        float rem = until - now;
        if (rem <= 0.0F || rem > maxCd + 20.0F) {
            return 0.0F;
        }
        return Math.min(rem, maxCd);
    }

    public static float getSkillCooldownTotalTicks(boolean scythe) {
        return scythe
                ? Math.max(20.0F, lastScytheCdDuration)
                : (float) CrimsonPolearmCombatHandler.SPEAR_SKILL_COOLDOWN_TICKS;
    }

    public static void onClientAirSwing(Minecraft mc) {
        triggerLocalSwing(mc, true);
    }

    public static void onClientEntitySwing(Minecraft mc) {
        triggerLocalSwing(mc, false);
    }

    private static void triggerLocalSwing(Minecraft mc, boolean sendAirPacket) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.CRIMSON_POLEARM)) {
            return;
        }
        // Không cắt ngang Skill Đặc Trưng hoặc Parry đang diễn ra
        float curAlpha = CrimsonPolearmAnimManager.getActionProgress(player.getId(), 0.0F);
        CrimsonPolearmMoveType curMove = CrimsonPolearmAnimManager.getMoveType(player.getId());
        if (curAlpha > 0.001F && curMove.isLockedAction() && curAlpha < 0.85F) {
            return;
        }

        long tick = CrimsonPolearmAnimManager.getClientTick();
        if (tick - lastAirSwingTick < 5L) {
            return;
        }
        if (tick - lastAirSwingTick > CrimsonPolearmCombatHandler.COMBO_RESET_TICKS) {
            localPredictedStep = 0;
        }
        lastAirSwingTick = tick;
        lastLocalOptimisticTick = tick;

        boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
        CrimsonPolearmMoveType move = scythe
                ? CrimsonPolearmMoveType.selectScytheAttack(player.onGround(), player.isCrouching(), player.isSprinting(), localPredictedStep)
                : CrimsonPolearmMoveType.comboByStep(false, localPredictedStep);
        if (!move.contextualMove) {
            localPredictedStep = (localPredictedStep + 1) % CrimsonPolearmMoveType.comboCount(scythe);
        }

        CrimsonPolearmAnimManager.triggerMove(player.getId(), move, move.baseDisplayTicks);
        Vec3 vfxPos = player.position().add(0.0, player.getBbHeight() * 0.62, 0.0);
        CrimsonPolearmVfxRenderer.spawnMoveVfx(player.getId(), vfxPos, player.getYRot(), move, tick);

        if (sendAirPacket) {
            ClientPlayNetworking.send(new CrimsonPolearmActionC2SPayload(CrimsonPolearmActionC2SPayload.ACTION_AIR_SLASH, -1));
        }
    }

    public static void onTransformKeyPressed(LocalPlayer player) {
        if (!player.getMainHandItem().is(ModItems.CRIMSON_POLEARM) || player.isSpectator()) {
            return;
        }
        ClientPlayNetworking.send(new CrimsonPolearmActionC2SPayload(CrimsonPolearmActionC2SPayload.ACTION_TOGGLE_FORM, -1));
    }

    public static void onSkillKeyPressed(LocalPlayer player) {
        if (!player.getMainHandItem().is(ModItems.CRIMSON_POLEARM) || player.isSpectator() || player.isPassenger()) {
            return;
        }
        // Dạng Lưỡi Hái: `[G]` = Tuyệt kỹ 1 (Masque of Red Death), `Shift+[G]` = Tuyệt kỹ 2 (Balemoon Rising Burst)
        int variant = player.isShiftKeyDown() ? 1 : 0;
        ClientPlayNetworking.send(new CrimsonPolearmActionC2SPayload(CrimsonPolearmActionC2SPayload.ACTION_CAST_SKILL, variant));
    }

    public static void tickClient(Minecraft mc) {
        CrimsonPolearmAnimManager.tickClient(mc);
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackDown = false;
            if (level == null) {
                spearSkillCdUntilTick = -1000L;
                scytheSkillCdUntilTick = -1000L;
                CrimsonPolearmVfxRenderer.clear();
            }
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.CRIMSON_POLEARM) || mc.screen != null || player.isSpectator() || player.isUsingItem()) {
            wasAttackDown = false;
            return;
        }

        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackDown;
        wasAttackDown = attackDown;
        HitResult hit = mc.hitResult;
        boolean canHoldAirSlash = (hit == null
                || hit.getType() == HitResult.Type.MISS
                || (player.isCreative() && hit.getType() == HitResult.Type.BLOCK));
        if (attackDown && !justPressed && WeaponsConfig.get().enableHoldToSlash && canHoldAirSlash) {
            onClientAirSwing(mc);
        }
    }

    public static void handleSyncPayload(ClientLevel level, CrimsonPolearmSyncPayload p) {
        CrimsonPolearmMoveType move = CrimsonPolearmMoveType.byId(p.moveId());
        long now = CrimsonPolearmAnimManager.getClientTick();
        LocalPlayer lp = Minecraft.getInstance().player;
        boolean isSelf = (lp != null && lp.getId() == p.playerId());

        switch (p.eventType()) {
            case CrimsonPolearmSyncPayload.EVENT_SLASH -> {
                boolean duplicateEcho = isSelf && (now - lastLocalOptimisticTick) <= 4L;
                if (!duplicateEcho) {
                    CrimsonPolearmAnimManager.triggerMove(p.playerId(), move, p.durationTicks());
                    CrimsonPolearmVfxRenderer.spawnMoveVfx(p.playerId(), new Vec3(p.x(), p.y(), p.z()), p.yawDeg(), move, now);
                }
                if (isSelf) {
                    int idx = move.comboStepIndex();
                    localPredictedStep = (idx >= 0) ? (idx + 1) % CrimsonPolearmMoveType.comboCount(p.scytheForm()) : 0;
                    lastAirSwingTick = now;
                }
            }
            case CrimsonPolearmSyncPayload.EVENT_TRANSFORM -> {
                CrimsonPolearmAnimManager.triggerMove(p.playerId(), move, p.durationTicks());
                if (isSelf) {
                    localPredictedStep = 0;
                }
            }
            case CrimsonPolearmSyncPayload.EVENT_SKILL -> {
                CrimsonPolearmAnimManager.triggerMove(p.playerId(), move, p.durationTicks());
                CrimsonPolearmVfxRenderer.spawnSkillVfx(p.playerId(), new Vec3(p.x(), p.y(), p.z()), p.yawDeg(), move, now);
                if (isSelf) {
                    localPredictedStep = 0;
                    if (move == CrimsonPolearmMoveType.SPEAR_SKILL_PIERCING_RAY) {
                        spearSkillCdUntilTick = now + CrimsonPolearmCombatHandler.SPEAR_SKILL_COOLDOWN_TICKS;
                    } else if (move == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_1) {
                        lastScytheCdDuration = 100.0F;
                        scytheSkillCdUntilTick = now + 100L;
                    } else if (move == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_2) {
                        lastScytheCdDuration = (float) CrimsonPolearmCombatHandler.SCYTHE_SKILL_COOLDOWN_TICKS;
                        scytheSkillCdUntilTick = now + CrimsonPolearmCombatHandler.SCYTHE_SKILL_COOLDOWN_TICKS;
                    }
                }
            }
            case CrimsonPolearmSyncPayload.EVENT_PARRY -> {
                CrimsonPolearmAnimManager.triggerMove(p.playerId(), move, p.durationTicks());
                CrimsonPolearmVfxRenderer.spawnMoveVfx(p.playerId(), new Vec3(p.x(), p.y(), p.z()), p.yawDeg(), move, now);
                if (isSelf) {
                    localPredictedStep = 0;
                }
            }
            case CrimsonPolearmSyncPayload.EVENT_SKILL_CUTS -> {
                CrimsonPolearmVfxRenderer.spawnBalemoonTripleCuts(new Vec3(p.x(), p.y(), p.z()), p.yawDeg(), now);
            }
            default -> {
            }
        }
    }
}

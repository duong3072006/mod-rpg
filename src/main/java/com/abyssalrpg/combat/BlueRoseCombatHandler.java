package com.abyssalrpg.combat;

import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.network.BlueRoseActionC2SPayload;
import com.abyssalrpg.network.BlueRoseSyncPayload;
import com.abyssalrpg.network.KiritoSkillVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bộ xử lý chiến đấu Server cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**:
 * - **Nội tại (`Eternal Ice Resonance`):** Slowness II (2s) + tích 1 tầng Băng Giá; đủ 4 tầng đóng băng cứng 1.5s + nổ băng bán kính 2.5 block.
 * - **Đơn Kiếm:** Combo 5 nhịp siêu tốc (`6 ticks`/đòn, cửa sổ `40 ticks`) + `[RMB]` **Sonic Leap** (`6.0s` CD) + `[R]` **Blue Rose Bloom** (`14.0s` CD).
 * - **Song Kiếm (kết hợp Night Sky Sword):** Mở khóa **10-Hit Dual-Blades Combo** (`4 ticks`/đòn, cửa sổ `36 ticks`) + `[RMB]` **Double Circular** + `[R]` **Starburst Stream** + `[Shift + R]` **The Eclipse**!
 */
public final class BlueRoseCombatHandler {
    public static final long COMBO_WINDOW_TICKS = KiritoDualBladesHandler.SOLO_COMBO_WINDOW_TICKS; // 40 ticks (2.0s)

    private static final Map<UUID, ServerComboState> STATES = new HashMap<>();
    private static final ThreadLocal<ActiveHitContext> CURRENT_HIT = new ThreadLocal<>();

    private BlueRoseCombatHandler() {}

    private static final class ServerComboState {
        int nextStep = 0;
        long lastSwingTick = -100L;
        long lastSheatheToggleTick = -100L;
    }

    public static final class ActiveHitContext {
        public final ServerPlayer player;
        public final ServerLevel level;
        public final BlueRoseMoveType move;
        public final Entity primaryTarget;
        public final int dualHitNumber;

        ActiveHitContext(ServerPlayer player, ServerLevel level, BlueRoseMoveType move,
                         Entity primaryTarget, int dualHitNumber) {
            this.player = player;
            this.level = level;
            this.move = move;
            this.primaryTarget = primaryTarget;
            this.dualHitNumber = dualHitNumber;
        }
    }

    public static void tickServer(MinecraftServer server) {
        if ((server.getTickCount() & 63) == 0 && !STATES.isEmpty()) {
            long now = server.overworld().getGameTime();
            STATES.entrySet().removeIf(e -> (now - e.getValue().lastSwingTick) > 240L);
        }
    }

    public static void onPlayerDisconnect(ServerPlayer player) {
        STATES.remove(player.getUUID());
    }

    public static void toggleSheathe(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        if (!stack.is(ModItems.BLUE_ROSE_SWORD)) {
            return;
        }
        long now = sl.getGameTime();
        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        if (now - st.lastSheatheToggleTick < 8L) {
            return;
        }
        st.lastSheatheToggleTick = now;
        boolean nextSheathed = !BlueRoseSwordItem.isSheathed(stack);
        BlueRoseSwordItem.setSheathed(stack, nextSheathed);
        st.nextStep = 0;

        if (nextSheathed) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_SHEATH, SoundSource.PLAYERS, 0.85F, 1.16F);
            broadcastSync(sl, sp, BlueRoseSyncPayload.EVENT_SHEATHE_STATE, BlueRoseMoveType.SHEATHE);
        } else {
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 0.90F, 1.24F);
            broadcastSync(sl, sp, BlueRoseSyncPayload.EVENT_SHEATHE_STATE, BlueRoseMoveType.UNSHEATHE);
        }
    }

    @Nullable
    public static ActiveHitContext beginPlayerAttack(Player player, Entity target) {
        if (!(player instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel sl)) {
            return null;
        }
        ItemStack main = sp.getMainHandItem();
        if (!main.is(ModItems.BLUE_ROSE_SWORD)) {
            return null;
        }
        ensureUnsheathed(sp, sl, main);
        if (target instanceof LivingEntity living && living.isAlive()) {
            living.invulnerableTime = 0;
        }
        long now = sl.getGameTime();

        if (KiritoDualBladesHandler.isKiritoTwinBlades(sp)) {
            int dualHit = KiritoDualBladesHandler.advanceDualComboStep(sp, now);
            BlueRoseMoveType move = BlueRoseMoveType.selectDualStep(dualHit - 1);
            broadcastSync(sl, sp, BlueRoseSyncPayload.EVENT_SLASH, move);
            // Blue Rose ở tay phải, Night Sky ở tay trái: Hit 2, 5, 7 dùng Night Sky -> xuyên 25% giáp!
            boolean primaryUsesNightSky = KiritoDualBladesHandler.isDualHitLeftOnly(dualHit);
            KiritoDualBladesHandler.setPrimaryHitPierce(primaryUsesNightSky ? 0.25F : 0.0F);
            ActiveHitContext ctx = new ActiveHitContext(sp, sl, move, target, dualHit);
            CURRENT_HIT.set(ctx);
            return ctx;
        }

        BlueRoseMoveType move = advanceSoloCombo(sp, now);
        broadcastSync(sl, sp, BlueRoseSyncPayload.EVENT_SLASH, move);
        playSoloMoveSound(sl, sp, move);
        KiritoDualBladesHandler.setPrimaryHitPierce(0.0F);
        ActiveHitContext ctx = new ActiveHitContext(sp, sl, move, target, 0);
        CURRENT_HIT.set(ctx);
        return ctx;
    }

    public static boolean isDualWielding(Player player) {
        ItemStack off = player.getOffhandItem();
        if (off.isEmpty() || !player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        return off.is(ModItems.BLUE_ROSE_SWORD)
                || off.is(ModItems.NIGHT_SKY_BLADE)
                || off.getItem() instanceof SwordItem
                || off.is(ModItems.EXCALIBUR)
                || off.is(ModItems.KATANA)
                || off.is(ModItems.MURAMASA)
                || off.is(ModItems.DUAL_KNIFE)
                || off.is(ModItems.TOGETSU);
    }

    public static float modifyAttackDamage(float amount) {
        ActiveHitContext ctx = CURRENT_HIT.get();
        if (ctx == null) {
            return amount;
        }
        long now = ctx.level.getGameTime();
        if (ctx.dualHitNumber > 0) {
            return KiritoDualBladesHandler.computeDualComboPrimaryDamage(ctx.player, now, amount, ctx.dualHitNumber);
        }
        return amount * ctx.move.damageMultiplier;
    }

    public static void finishPlayerAttack(ActiveHitContext ctx) {
        CURRENT_HIT.remove();
        KiritoDualBladesHandler.clearPrimaryHitPierce();
        if (ctx == null) {
            return;
        }
        if (ctx.dualHitNumber > 0) {
            KiritoDualBladesHandler.finishDualComboHit(ctx.player, ctx.level, ctx.dualHitNumber, ctx.primaryTarget);
            return;
        }
        long now = ctx.level.getGameTime();
        boolean hitAny = false;
        boolean doubleStrike = (ctx.move == BlueRoseMoveType.ATTACK_3 || ctx.move == BlueRoseMoveType.ATTACK_6);
        if (ctx.primaryTarget instanceof LivingEntity living && living.isAlive()) {
            hitAny = true;
            KiritoDualBladesHandler.onBlueRoseHit(ctx.player, ctx.level, living, now);
            if (doubleStrike) {
                float dmg2 = (float) (ctx.player.getAttributeValue(Attributes.ATTACK_DAMAGE) * ctx.move.damageMultiplier);
                living.invulnerableTime = 0;
                living.hurt(ctx.player.damageSources().playerAttack(ctx.player), dmg2);
                KiritoDualBladesHandler.onBlueRoseHit(ctx.player, ctx.level, living, now);
            }
            if (ctx.move == BlueRoseMoveType.ATTACK_4) {
                Vec3 cur = living.getDeltaMovement();
                living.setDeltaMovement(cur.x * 0.7, Math.max(cur.y, 0.24), cur.z * 0.7);
                living.hurtMarked = true;
            }
            living.invulnerableTime = 0;
        }
        if (applySoloSecondaryAoE(ctx.player, ctx.level, ctx.move, ctx.primaryTarget)) {
            hitAny = true;
        }
        if (hitAny && ctx.move == BlueRoseMoveType.ATTACK_6) {
            // Hit 6 Finisher: Hitstop 2 ticks!
            KiritoDualBladesHandler.sendHitStop(ctx.level, ctx.player, (byte) 2);
        }
        applySoloKinematics(ctx.player, ctx.move);
        sendSoloSlashRibbon(ctx.level, ctx.player, ctx.move);
    }

    public static void handleActionPacket(ServerPlayer sp, BlueRoseActionC2SPayload payload) {
        if (!(sp.level() instanceof ServerLevel sl) || sp.isSpectator()) {
            return;
        }
        ItemStack main = sp.getMainHandItem();
        if (!main.is(ModItems.BLUE_ROSE_SWORD)) {
            return;
        }
        switch (payload.actionId()) {
            case BlueRoseActionC2SPayload.ACTION_AIR_SLASH -> handleAirSlash(sp, sl, main);
            case BlueRoseActionC2SPayload.ACTION_WEAPON_ART_1 -> tryCastWeaponArt(sp, sl, main, 1);
            case BlueRoseActionC2SPayload.ACTION_WEAPON_ART_2 -> tryCastWeaponArt(sp, sl, main, 2);
            case BlueRoseActionC2SPayload.ACTION_TOGGLE_SHEATHE -> toggleSheathe(sp, sl, main);
            case BlueRoseActionC2SPayload.ACTION_ECLIPSE -> KiritoDualBladesHandler.tryCastTheEclipse(sp, sl, main);
            default -> {}
        }
    }

    private static void ensureUnsheathed(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        if (BlueRoseSwordItem.isSheathed(stack)) {
            BlueRoseSwordItem.setSheathed(stack, false);
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 0.85F, 1.24F);
            broadcastSync(sl, sp, BlueRoseSyncPayload.EVENT_SHEATHE_STATE, BlueRoseMoveType.UNSHEATHE);
        }
    }

    private static void handleAirSlash(ServerPlayer sp, ServerLevel sl, ItemStack main) {
        if (KiritoDualBladesHandler.isServerAttackBlocked(sp)) {
            return;
        }
        long now = sl.getGameTime();
        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        st.lastSwingTick = now;
        ensureUnsheathed(sp, sl, main);

        if (KiritoDualBladesHandler.isKiritoTwinBlades(sp)) {
            int dualHit = KiritoDualBladesHandler.advanceDualComboStep(sp, now);
            BlueRoseMoveType move = BlueRoseMoveType.selectDualStep(dualHit - 1);
            broadcastSync(sl, sp, BlueRoseSyncPayload.EVENT_SLASH, move);
            KiritoDualBladesHandler.finishDualComboHit(sp, sl, dualHit, null);
            return;
        }

        BlueRoseMoveType move = advanceSoloCombo(sp, now);
        broadcastSync(sl, sp, BlueRoseSyncPayload.EVENT_SLASH, move);
        playSoloMoveSound(sl, sp, move);
        boolean hitAoE = applySoloSecondaryAoE(sp, sl, move, null);
        if (hitAoE && move == BlueRoseMoveType.ATTACK_6) {
            KiritoDualBladesHandler.sendHitStop(sl, sp, (byte) 2);
        }
        applySoloKinematics(sp, move);
        sendSoloSlashRibbon(sl, sp, move);
    }

    public static boolean tryCastWeaponArt(ServerPlayer sp, ServerLevel sl, ItemStack stack, int artIndex) {
        if (KiritoDualBladesHandler.isKiritoTwinBlades(sp)) {
            return KiritoDualBladesHandler.tryCastDualSkill(sp, sl, stack, artIndex);
        }
        if (artIndex == 2) {
            return KiritoDualBladesHandler.tryCastBlueRoseBloom(sp, sl, stack);
        }
        return KiritoDualBladesHandler.tryCastSonicLeap(sp, sl, stack);
    }

    private static BlueRoseMoveType advanceSoloCombo(ServerPlayer sp, long now) {
        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        if (now - st.lastSwingTick > COMBO_WINDOW_TICKS) {
            st.nextStep = 0;
        }
        BlueRoseMoveType move = BlueRoseMoveType.selectAttack(
                sp.onGround(), sp.isCrouching(), sp.isSprinting(), st.nextStep);
        if (!move.contextualMove) {
            st.nextStep = (st.nextStep + 1) % BlueRoseMoveType.GROUND_COMBO_COUNT;
        }
        st.lastSwingTick = now;
        KiritoDualBladesHandler.recordAttackPacing(sp, now, false, move == BlueRoseMoveType.ATTACK_6);
        return move;
    }

    private static Vec3 horizontalLook(ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 1e-4) {
            float yr = sp.getYRot() * Mth.DEG_TO_RAD;
            return new Vec3(-Mth.sin(yr), 0.0, Mth.cos(yr));
        }
        return flat.normalize();
    }

    private static boolean applySoloSecondaryAoE(ServerPlayer sp, ServerLevel sl, BlueRoseMoveType move,
                                                 @Nullable Entity excludePrimary) {
        long now = sl.getGameTime();
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float dmg = (float) (baseDmg * move.damageMultiplier * (excludePrimary != null ? 0.65F : 0.85F));
        Vec3 flat = horizontalLook(sp);
        Vec3 center = sp.position().add(0.0, 1.0, 0.0).add(flat.scale(move.reach * 0.55));
        AABB box = new AABB(
                center.x - move.sweepRadius, center.y - 1.4, center.z - move.sweepRadius,
                center.x + move.sweepRadius, center.y + 1.8, center.z + move.sweepRadius);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e != excludePrimary && e.isAlive() && !e.isAlliedTo(sp));
        boolean doubleStrike = (move == BlueRoseMoveType.ATTACK_3 || move == BlueRoseMoveType.ATTACK_6);
        double minDot = (move == BlueRoseMoveType.ATTACK_6) ? -0.25 : -0.15;
        boolean hitAny = false;
        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().subtract(sp.position());
            Vec3 flatTo = new Vec3(toTarget.x, 0.0, toTarget.z);
            if (flatTo.lengthSqr() > 1e-4 && flatTo.normalize().dot(flat) < minDot) {
                continue;
            }
            if (target.distanceToSqr(sp) <= (move.reach + 1.0) * (move.reach + 1.0)) {
                hitAny = true;
                target.invulnerableTime = 0;
                target.hurt(sp.damageSources().playerAttack(sp), dmg);
                KiritoDualBladesHandler.onBlueRoseHit(sp, sl, target, now);
                if (doubleStrike && target.isAlive()) {
                    target.invulnerableTime = 0;
                    target.hurt(sp.damageSources().playerAttack(sp), dmg);
                    KiritoDualBladesHandler.onBlueRoseHit(sp, sl, target, now);
                }
                if (move == BlueRoseMoveType.ATTACK_4) {
                    Vec3 cur = target.getDeltaMovement();
                    target.setDeltaMovement(cur.x * 0.7 + flat.x * 0.14, Math.max(cur.y, 0.24), cur.z * 0.7 + flat.z * 0.14);
                    target.hurtMarked = true;
                } else if (move == BlueRoseMoveType.ATTACK_5 || move == BlueRoseMoveType.ATTACK_6 || move == BlueRoseMoveType.DASH_THRUST) {
                    target.push(flat.x * (move == BlueRoseMoveType.ATTACK_6 ? 0.60 : 0.45), 0.18, flat.z * (move == BlueRoseMoveType.ATTACK_6 ? 0.60 : 0.45));
                } else if (move == BlueRoseMoveType.CROUCH_UPPERCUT) {
                    target.push(flat.x * 0.22, 0.45, flat.z * 0.22);
                }
                target.invulnerableTime = 0;
            }
        }
        return hitAny;
    }

    private static void applySoloKinematics(ServerPlayer sp, BlueRoseMoveType move) {
        if (move == BlueRoseMoveType.ATTACK_5 || move == BlueRoseMoveType.DASH_THRUST) {
            Vec3 flat = horizontalLook(sp);
            double boost = (move == BlueRoseMoveType.ATTACK_5) ? 0.46 : 0.42;
            sp.setDeltaMovement(sp.getDeltaMovement().add(flat.x * boost, 0.0, flat.z * boost));
            sp.hurtMarked = true;
        } else if (move == BlueRoseMoveType.ATTACK_6) {
            Vec3 flat = horizontalLook(sp);
            sp.setDeltaMovement(flat.x * 0.30, Math.max(sp.getDeltaMovement().y, 0.22), flat.z * 0.30);
            sp.hurtMarked = true;
        }
    }

    private static void sendSoloSlashRibbon(ServerLevel sl, ServerPlayer sp, BlueRoseMoveType move) {
        int stepIdx = move.comboStepIndex();
        byte hitIndex = (stepIdx >= 0) ? (byte) (stepIdx + 1)
                : (byte) (move == BlueRoseMoveType.DASH_THRUST ? 5 : (move == BlueRoseMoveType.CROUCH_UPPERCUT ? 4 : 1));
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_SOLO_SLASH, hitIndex,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.56, sp.getZ(),
                sp.getYRot(), sp.getXRot(),
                KiritoSkillVfxPayload.STYLE_BLUE_ROSE, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));
    }

    private static void playSoloMoveSound(ServerLevel sl, ServerPlayer sp, BlueRoseMoveType move) {
        if (move == BlueRoseMoveType.ATTACK_6) {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.25F);
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.80F, 1.75F);
        } else {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, 1.18F + (move.comboStepIndex() + 1) * 0.04F);
        }
    }

    private static void broadcastSync(ServerLevel sl, ServerPlayer sp, byte eventType, BlueRoseMoveType move) {
        ModNetworking.sendBlueRoseSyncNearby(sl, sp.position(), new BlueRoseSyncPayload(
                eventType,
                sp.getId(),
                (byte) move.id,
                move.baseDisplayTicks,
                sp.getX(),
                sp.getY() + sp.getBbHeight() * 0.60,
                sp.getZ(),
                sp.getYRot()));
    }
}

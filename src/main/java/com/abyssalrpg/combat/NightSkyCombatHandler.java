package com.abyssalrpg.combat;

import com.abyssalrpg.item.NightSkyBladeItem;
import com.abyssalrpg.network.KiritoSkillVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.NightSkyActionC2SPayload;
import com.abyssalrpg.network.NightSkySyncPayload;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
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
 * Bộ xử lý chiến đấu Server cho **Night-Sky Blade (`abyssalrpg:night_sky_blade`)**:
 * - **Đỡ Kiếm (`Hold RMB`):** Giảm **65%** sát thương trong góc **120°** phía trước + **Perfect Parry (`5 ticks` đầu)**
 *   gạt đòn làm địch khựng **0.6s (`12 ticks`)**.
 * - **Nội tại (`Memory Absorption`):** +3%/tầng (max 10 tầng = +30%, 6s) + xuyên **25%** giáp.
 * - **Đơn Kiếm:** Combo 5 nhịp + `Shift + RMB` (hoặc nhấp nhanh RMB) **Vorpal Strike** + `[R]` **Night Sky Expansion**.
 * - **Song Kiếm (kết hợp Blue Rose Sword):** Mở khóa **10-Hit Dual-Blades Combo** + **Double Circular** + **Starburst Stream (16 Hits)** + **Ý Niệm (Incarnation)**!
 */
public final class NightSkyCombatHandler {
    public static final long COMBO_WINDOW_TICKS = KiritoDualBladesHandler.SOLO_COMBO_WINDOW_TICKS; // 45 ticks (2.25s)
    public static final long PERFECT_PARRY_WINDOW_TICKS = KiritoDualBladesHandler.PERFECT_PARRY_WINDOW_TICKS; // 5 ticks
    public static final long SOLO_PARRY_STAGGER_TICKS = 10L; // 0.5s (cầm lẻ 1 kiếm)
    public static final long DUAL_PARRY_STAGGER_TICKS = 12L; // 0.6s (song kiếm)
    private static final double GUARD_SOLO_CONE_MIN_DOT = 0.5736; // cos(55°) => 110° frontal cone (Reinforced Blade Guard)
    private static final double GUARD_DUAL_CONE_MIN_DOT = 0.50;   // cos(60°) => 120° frontal cone (Cross Block)
    private static final float GUARD_SOLO_DAMAGE_TAKEN = 0.45F;   // 55% damage reduction (1H)
    private static final float GUARD_DUAL_DAMAGE_TAKEN = 0.30F;   // 70% damage reduction (Cross Block Dual-Wield!)

    private static final Map<UUID, ServerComboState> STATES = new HashMap<>();
    private static final ThreadLocal<ActiveHitContext> CURRENT_HIT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REENTRANT_GUARD_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private NightSkyCombatHandler() {}

    private static final class ServerComboState {
        int nextStep = 0;
        long lastSwingTick = -100L;
        long guardStartTick = -100L;
        long lastParryTick = -100L;
        long lastSheatheToggleTick = -100L;
        boolean blockedDuringCurrentGuard = false;
    }

    public static final class ActiveHitContext {
        public final ServerPlayer player;
        public final ServerLevel level;
        public final NightSkyMoveType move;
        public final Entity primaryTarget;
        public final int dualHitNumber;

        ActiveHitContext(ServerPlayer player, ServerLevel level, NightSkyMoveType move,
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
            STATES.entrySet()
                    .removeIf(e -> (now - Math.max(e.getValue().lastSwingTick, e.getValue().guardStartTick)) > 240L);
        }
    }

    public static void onPlayerDisconnect(ServerPlayer player) {
        STATES.remove(player.getUUID());
    }

    public static void onStartGuard(ServerPlayer sp, ItemStack stack) {
        if (!(sp.level() instanceof ServerLevel sl) || !stack.is(ModItems.NIGHT_SKY_BLADE)) {
            return;
        }
        long now = sl.getGameTime();
        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        st.guardStartTick = now;
        st.blockedDuringCurrentGuard = false;
        if (NightSkyBladeItem.isSheathed(stack)) {
            NightSkyBladeItem.setSheathed(stack, false);
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 0.85F, 1.18F);
            broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SHEATHE_STATE, NightSkyMoveType.UNSHEATHE);
        }
    }

    public static boolean consumeDidBlockDuringGuard(ServerPlayer sp) {
        ServerComboState st = STATES.get(sp.getUUID());
        if (st == null) {
            return false;
        }
        boolean blocked = st.blockedDuringCurrentGuard;
        st.blockedDuringCurrentGuard = false;
        return blocked;
    }

    /** Chống spam nhấp nhả Đỡ Đòn: nhả nút đỡ (khi đã giữ > 4 ticks hoặc đã vào thế đỡ) áp `parryCooldown = 24 ticks`! */
    public static void onReleaseGuard(ServerPlayer sp, ServerLevel sl, int heldTicks, boolean didBlockOrParry) {
        if (heldTicks > 4 || !didBlockOrParry) {
            KiritoDualBladesHandler.triggerParryCooldown(sp, sl.getGameTime());
        }
    }

    public static void toggleSheathe(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        if (!stack.is(ModItems.NIGHT_SKY_BLADE) || sp.isUsingItem()) {
            return;
        }
        long now = sl.getGameTime();
        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        if (now - st.lastSheatheToggleTick < 8L) {
            return;
        }
        st.lastSheatheToggleTick = now;
        boolean nextSheathed = !NightSkyBladeItem.isSheathed(stack);
        NightSkyBladeItem.setSheathed(stack, nextSheathed);
        st.nextStep = 0;

        if (nextSheathed) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_SHEATH, SoundSource.PLAYERS, 0.85F, 1.10F);
            broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SHEATHE_STATE, NightSkyMoveType.SHEATHE);
        } else {
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 0.90F, 1.16F);
            broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SHEATHE_STATE, NightSkyMoveType.UNSHEATHE);
        }
    }

    /**
     * Đỡ Kiếm (`65%` giảm sát thương góc `120°` phía trước) & **Perfect Parry (`5 ticks` đầu)** làm địch khựng `0.6s` (`12 ticks`)!
     */
    public static boolean tryGuardOrParryIncomingDamage(LivingEntity victim, DamageSource source, float incomingAmount) {
        if (Boolean.TRUE.equals(REENTRANT_GUARD_DAMAGE.get())) {
            return false;
        }
        if (!(victim instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (incomingAmount <= 0.0F || !player.isAlive() || !stack.is(ModItems.NIGHT_SKY_BLADE) || source == null) {
            return false;
        }
        if (KatanaCombatHandler.isMagicSkillDamageActive() || ExcaliburCombatHandler.isTrueDamageActive()) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypeTags.BYPASSES_ARMOR)
                || source.is(DamageTypeTags.WITCH_RESISTANT_TO)
                || source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_LIGHTNING)
                || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.IS_FREEZING)) {
            return false;
        }

        boolean activelyGuarding = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        ServerComboState st = STATES.computeIfAbsent(player.getUUID(), id -> new ServerComboState());
        long now = level.getGameTime();
        boolean parryGrace = (now - st.lastParryTick) <= 4L;
        if (!activelyGuarding && !parryGrace) {
            return false;
        }

        Entity direct = source.getDirectEntity();
        Entity root = source.getEntity();
        boolean isArrow = source.is(DamageTypes.ARROW) || source.is(DamageTypes.TRIDENT)
                || direct instanceof AbstractArrow;
        boolean isMelee = !isArrow && (source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO));
        if (!isArrow && !isMelee) {
            return false;
        }

        // Góc đỡ phía trước: 120° khi Song Kiếm (dot >= 0.50), 110° khi cầm lẻ 1 kiếm (dot >= 0.5736)!
        boolean twinBlades = KiritoDualBladesHandler.isKiritoTwinBlades(player);
        double minDot = twinBlades ? GUARD_DUAL_CONE_MIN_DOT : GUARD_SOLO_CONE_MIN_DOT;
        Vec3 lookFlat = horizontalLook(player);
        Vec3 origin = source.getSourcePosition() != null ? source.getSourcePosition()
                : (direct != null ? direct.position() : (root != null ? root.position() : null));
        if (origin != null) {
            Vec3 toAtk = origin.subtract(player.position());
            Vec3 flat = new Vec3(toAtk.x, 0.0, toAtk.z);
            if (flat.lengthSqr() > 1e-4 && flat.normalize().dot(lookFlat) < minDot) {
                return false;
            }
        }

        st.blockedDuringCurrentGuard = true;
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

        if (isArrow) {
            if (direct instanceof AbstractArrow arrow && arrow.isAlive()) {
                Vec3 side = lookFlat.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
                arrow.setDeltaMovement(side.x * 0.90, 0.25, side.z * 0.90);
                arrow.hurtMarked = true;
            }
            level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 1.0F, 1.32F);
            broadcastSync(level, player, NightSkySyncPayload.EVENT_PARRY, NightSkyMoveType.PARRY_DEFLECT);
            return true;
        }

        // Perfect Parry trong 5 ticks đầu (cooldown 24 ticks chống spam):
        // - Cầm lẻ 1 kiếm: gạt hất mũi vũ khí địch lên (miễn 100%, khựng 0.5s) + tự động Riposte Slash 1.2x ST!
        // - Song Kiếm: Night Sky gạt văng (lóe tia vàng-đen, khựng 0.6s) + Blue Rose đâm phản kích 1.35x ST băng + giảm 1.5s CD!
        boolean inWindow = (now - st.guardStartTick) <= PERFECT_PARRY_WINDOW_TICKS;
        boolean perfectParry = inWindow && KiritoDualBladesHandler.isParryOffCooldown(player, now);
        if (perfectParry) {
            st.lastParryTick = now;
            KiritoDualBladesHandler.triggerParryCooldown(player, now);
            level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 1.18F, 1.18F);
            level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.75F);
            LivingEntity attackerEntity = (root instanceof LivingEntity le && le != player && le.isAlive()) ? le : null;
            if (attackerEntity != null) {
                Vec3 away = attackerEntity.position().subtract(player.position());
                Vec3 dir = new Vec3(away.x, 0.0, away.z);
                dir = dir.lengthSqr() > 1e-4 ? dir.normalize() : lookFlat;
                long stagger = twinBlades ? DUAL_PARRY_STAGGER_TICKS : SOLO_PARRY_STAGGER_TICKS;
                KiritoDualBladesHandler.applyIncapacitate(attackerEntity, now, stagger, false);
                attackerEntity.push(dir.x * (twinBlades ? 0.62 : 0.48), twinBlades ? 0.18 : 0.22,
                        dir.z * (twinBlades ? 0.62 : 0.48));
                attackerEntity.hurtMarked = true;
            }
            Vec3 clashPos = player.position().add(lookFlat.x * 0.90, player.getBbHeight() * 0.66, lookFlat.z * 0.90);
            ModNetworking.sendKiritoSkillVfxNearby(level, clashPos, new KiritoSkillVfxPayload(
                    player.getId(), KiritoSkillVfxPayload.SKILL_PARRY_FLASH, (byte) (twinBlades ? 1 : 0),
                    clashPos.x, clashPos.y, clashPos.z, player.getYRot(), player.getXRot(),
                    KiritoSkillVfxPayload.STYLE_NIGHT_SKY,
                    twinBlades ? KiritoSkillVfxPayload.STYLE_BLUE_ROSE : KiritoSkillVfxPayload.STYLE_NIGHT_SKY));
            if (twinBlades) {
                KiritoDualBladesHandler.executeDualParryCounterThrust(player, level, attackerEntity, now);
            } else {
                KiritoDualBladesHandler.executeSoloParryRiposte(player, level, attackerEntity, now, true);
            }
            broadcastSync(level, player, NightSkySyncPayload.EVENT_PARRY, NightSkyMoveType.PARRY_DEFLECT);
            return true;
        }
        // Hụt cửa sổ Parry (> 5 ticks) -> áp parryCooldown 24 ticks (vẫn cho đỡ thường -70% Song Kiếm / -55% đơn kiếm!)
        if (!inWindow) {
            KiritoDualBladesHandler.triggerParryCooldown(player, now);
        }

        level.playSound(null, player.getX(), player.getY() + 1.15, player.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.35F);
        broadcastSync(level, player, NightSkySyncPayload.EVENT_PARRY, NightSkyMoveType.PARRY_DEFLECT);
        float reduced = incomingAmount * (twinBlades ? GUARD_DUAL_DAMAGE_TAKEN : GUARD_SOLO_DAMAGE_TAKEN);
        if (reduced > 0.05F) {
            REENTRANT_GUARD_DAMAGE.set(Boolean.TRUE);
            try {
                player.hurt(source, reduced);
            } finally {
                REENTRANT_GUARD_DAMAGE.set(Boolean.FALSE);
            }
        }
        return true;
    }

    @Nullable
    public static ActiveHitContext beginPlayerAttack(Player player, Entity target) {
        if (!(player instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel sl)) {
            return null;
        }
        ItemStack main = sp.getMainHandItem();
        if (!main.is(ModItems.NIGHT_SKY_BLADE)) {
            return null;
        }
        ensureUnsheathed(sp, sl, main);
        long now = sl.getGameTime();

        if (KiritoDualBladesHandler.isKiritoTwinBlades(sp)) {
            int dualHit = KiritoDualBladesHandler.advanceDualComboStep(sp, now);
            NightSkyMoveType move = NightSkyMoveType.selectDualStep(dualHit - 1);
            broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SLASH, move);
            // Night Sky ở tay phải: Hit 1, 3, 4, 6, 8, 9, 10 dùng Night Sky trên primary hit -> xuyên 25% giáp; Hit 2, 5, 7 dùng Blue Rose -> 0%
            boolean primaryUsesNightSky = !KiritoDualBladesHandler.isDualHitLeftOnly(dualHit);
            KiritoDualBladesHandler.setPrimaryHitPierce(primaryUsesNightSky ? 0.25F : 0.0F);
            ActiveHitContext ctx = new ActiveHitContext(sp, sl, move, target, dualHit);
            CURRENT_HIT.set(ctx);
            return ctx;
        }

        NightSkyMoveType move = advanceSoloCombo(sp, now);
        broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SLASH, move);
        playSoloMoveSound(sl, sp, move);
        KiritoDualBladesHandler.setPrimaryHitPierce(0.25F);
        ActiveHitContext ctx = new ActiveHitContext(sp, sl, move, target, 0);
        CURRENT_HIT.set(ctx);
        return ctx;
    }

    public static boolean isDualWielding(Player player) {
        ItemStack off = player.getOffhandItem();
        if (off.isEmpty() || !player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return false;
        }
        return off.is(ModItems.NIGHT_SKY_BLADE)
                || off.is(ModItems.BLUE_ROSE_SWORD)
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
        float memBonus = KiritoDualBladesHandler.getMemoryDamageMultiplier(ctx.player, now);
        return amount * ctx.move.damageMultiplier * memBonus;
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
        if (ctx.primaryTarget instanceof LivingEntity living && living.isAlive()) {
            hitAny = true;
            KiritoDualBladesHandler.onNightSkyHit(ctx.player, now);
        }
        if (applySoloSecondaryAoE(ctx.player, ctx.level, ctx.move, ctx.primaryTarget)) {
            hitAny = true;
        }
        if (hitAny && ctx.move == NightSkyMoveType.ATTACK_5) {
            // Savage Fulcrum (Hit 5): Hitstop 3 ticks!
            KiritoDualBladesHandler.sendHitStop(ctx.level, ctx.player, (byte) 3);
        }
        applySoloKinematics(ctx.player, ctx.move);
        sendSoloSlashRibbon(ctx.level, ctx.player, ctx.move);
    }

    public static void handleActionPacket(ServerPlayer sp, NightSkyActionC2SPayload payload) {
        if (!(sp.level() instanceof ServerLevel sl) || sp.isSpectator()) {
            return;
        }
        ItemStack main = sp.getMainHandItem();
        if (!main.is(ModItems.NIGHT_SKY_BLADE)) {
            return;
        }
        switch (payload.actionId()) {
            case NightSkyActionC2SPayload.ACTION_AIR_SLASH -> handleAirSlash(sp, sl, main);
            case NightSkyActionC2SPayload.ACTION_WEAPON_ART_1 -> tryCastWeaponArt(sp, sl, main, 1);
            case NightSkyActionC2SPayload.ACTION_WEAPON_ART_2 -> tryCastWeaponArt(sp, sl, main, 2);
            case NightSkyActionC2SPayload.ACTION_TOGGLE_SHEATHE -> toggleSheathe(sp, sl, main);
            case NightSkyActionC2SPayload.ACTION_ECLIPSE -> KiritoDualBladesHandler.tryCastTheEclipse(sp, sl, main);
            default -> {}
        }
    }

    private static void ensureUnsheathed(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        if (NightSkyBladeItem.isSheathed(stack)) {
            NightSkyBladeItem.setSheathed(stack, false);
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 0.85F, 1.18F);
            broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SHEATHE_STATE, NightSkyMoveType.UNSHEATHE);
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
            NightSkyMoveType move = NightSkyMoveType.selectDualStep(dualHit - 1);
            broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SLASH, move);
            KiritoDualBladesHandler.finishDualComboHit(sp, sl, dualHit, null);
            return;
        }

        NightSkyMoveType move = advanceSoloCombo(sp, now);
        broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SLASH, move);
        playSoloMoveSound(sl, sp, move);
        boolean hitAoE = applySoloSecondaryAoE(sp, sl, move, null);
        if (hitAoE && move == NightSkyMoveType.ATTACK_5) {
            KiritoDualBladesHandler.sendHitStop(sl, sp, (byte) 3);
        }
        applySoloKinematics(sp, move);
        sendSoloSlashRibbon(sl, sp, move);
    }

    public static boolean tryCastWeaponArt(ServerPlayer sp, ServerLevel sl, ItemStack stack, int artIndex) {
        if (KiritoDualBladesHandler.isKiritoTwinBlades(sp)) {
            return KiritoDualBladesHandler.tryCastDualSkill(sp, sl, stack, artIndex);
        }
        if (artIndex == 2) {
            return KiritoDualBladesHandler.tryCastNightSkyExpansion(sp, sl, stack);
        }
        return KiritoDualBladesHandler.tryCastVorpalStrike(sp, sl, stack);
    }

    private static NightSkyMoveType advanceSoloCombo(ServerPlayer sp, long now) {
        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        if (now - st.lastSwingTick > COMBO_WINDOW_TICKS) {
            st.nextStep = 0;
        }
        NightSkyMoveType move = NightSkyMoveType.selectAttack(
                sp.onGround(), sp.isCrouching(), sp.isSprinting(), st.nextStep);
        if (!move.contextualMove) {
            st.nextStep = (st.nextStep + 1) % NightSkyMoveType.GROUND_COMBO_COUNT;
        }
        st.lastSwingTick = now;
        KiritoDualBladesHandler.recordAttackPacing(sp, now, false, move == NightSkyMoveType.ATTACK_5);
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

    private static boolean applySoloSecondaryAoE(ServerPlayer sp, ServerLevel sl, NightSkyMoveType move,
                                                 @Nullable Entity excludePrimary) {
        long now = sl.getGameTime();
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float memBonus = KiritoDualBladesHandler.getMemoryDamageMultiplier(sp, now);
        float dmg = (float) (baseDmg * move.damageMultiplier * memBonus * (excludePrimary != null ? 0.65F : 0.85F));
        Vec3 flat = horizontalLook(sp);
        Vec3 center = sp.position().add(0.0, 1.0, 0.0).add(flat.scale(move.reach * 0.55));
        AABB box = new AABB(
                center.x - move.sweepRadius, center.y - 1.4, center.z - move.sweepRadius,
                center.x + move.sweepRadius, center.y + 1.8, center.z + move.sweepRadius);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e != excludePrimary && e.isAlive() && !e.isAlliedTo(sp));
        boolean hitAny = false;
        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().subtract(sp.position());
            Vec3 flatTo = new Vec3(toTarget.x, 0.0, toTarget.z);
            if (flatTo.lengthSqr() > 1e-4 && flatTo.normalize().dot(flat) < -0.15) {
                continue;
            }
            if (target.distanceToSqr(sp) <= (move.reach + 1.0) * (move.reach + 1.0)) {
                hitAny = true;
                KiritoDualBladesHandler.dealPiercingHit(sp, target, dmg, 0.25F, 2);
                KiritoDualBladesHandler.onNightSkyHit(sp, now);
                if (move == NightSkyMoveType.ATTACK_4 || move == NightSkyMoveType.ATTACK_5 || move == NightSkyMoveType.DASH_THRUST) {
                    target.push(flat.x * 0.52, 0.18, flat.z * 0.52);
                } else if (move == NightSkyMoveType.CROUCH_UPPERCUT) {
                    target.push(flat.x * 0.22, 0.45, flat.z * 0.22);
                }
            }
        }
        return hitAny;
    }

    private static void applySoloKinematics(ServerPlayer sp, NightSkyMoveType move) {
        if (move == NightSkyMoveType.ATTACK_4 || move == NightSkyMoveType.ATTACK_5 || move == NightSkyMoveType.DASH_THRUST) {
            Vec3 flat = horizontalLook(sp);
            // Hit 4 (Rage Spike): lao lướt nhẹ ~1.2 block đâm thẳng mũi kiếm!
            double boost = (move == NightSkyMoveType.ATTACK_4) ? 0.58 : (move == NightSkyMoveType.ATTACK_5 ? 0.40 : 0.42);
            sp.setDeltaMovement(sp.getDeltaMovement().add(flat.x * boost, 0.0, flat.z * boost));
            sp.hurtMarked = true;
        }
    }

    private static void sendSoloSlashRibbon(ServerLevel sl, ServerPlayer sp, NightSkyMoveType move) {
        byte hitIndex = (byte) Math.max(1, (move.id % 8) + 1);
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_SOLO_SLASH, hitIndex,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.56, sp.getZ(),
                sp.getYRot(), sp.getXRot(),
                KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_NIGHT_SKY));
    }

    private static void playSoloMoveSound(ServerLevel sl, ServerPlayer sp, NightSkyMoveType move) {
        if (move == NightSkyMoveType.ATTACK_5) {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.15F);
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.70F, 1.55F);
        } else {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, 1.10F + move.id * 0.04F);
        }
    }

    private static void broadcastSync(ServerLevel sl, ServerPlayer sp, byte eventType, NightSkyMoveType move) {
        ModNetworking.sendNightSkySyncNearby(sl, sp.position(), new NightSkySyncPayload(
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

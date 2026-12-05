package com.abyssalrpg.combat;

import com.abyssalrpg.item.NightSkyBladeItem;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.NightSkyActionC2SPayload;
import com.abyssalrpg.network.NightSkySyncPayload;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Bộ xử lý chiến đấu Server cho **Night-Sky Blade
 * (`abyssalrpg:night_sky_blade`)**:
 * - Combo 5 nhịp mặt đất (`Vertical -> Horizontal -> Slant -> Sonic Leap ->
 * Vorpal Strike`) + 3 đòn ngữ cảnh.
 * - **Hold RMB (Đỡ Kiếm & Parry):** Chặn 70% sát thương cận chiến phía trước,
 * gạt tên, và **Perfect Parry**
 * (trong 4 tick đầu `0.20s`) chặn 100% sát thương + đẩy lùi & làm choáng kẻ tấn
 * công!
 * - **Phím `[G]` (Thu / Rút Kiếm):** Tra kiếm vào vỏ xanh midnight navy bên
 * hông trái hoặc rút kiếm ra;
 * đánh LMB / đỡ RMB / tung Tuyệt kỹ khi đang tra vỏ sẽ tự động rút kiếm tức
 * thì!
 * - **Tuyệt Kỹ `[R]` / `Shift+[R]`:** Enhance Armament (`WEAPON_ART_1`) &
 * Release Recollection (`WEAPON_ART_2`).
 */
public final class NightSkyCombatHandler {
    public static final long COMBO_WINDOW_TICKS = 29L;
    public static final long PERFECT_PARRY_WINDOW_TICKS = 4L;
    private static final long MIN_SWING_INTERVAL_TICKS = 5L;
    private static final long ART_1_COOLDOWN_TICKS = 120L;
    private static final long ART_2_COOLDOWN_TICKS = 200L;

    private static final Map<UUID, ServerComboState> STATES = new HashMap<>();
    private static final ThreadLocal<ActiveHitContext> CURRENT_HIT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REENTRANT_GUARD_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private NightSkyCombatHandler() {
    }

    private static final class ServerComboState {
        int nextStep = 0;
        long lastSwingTick = -100L;
        long guardStartTick = -100L;
        long lastParryTick = -100L;
        long lastSheatheToggleTick = -100L;
    }

    public static final class ActiveHitContext {
        public final ServerPlayer player;
        public final ServerLevel level;
        public final NightSkyMoveType move;
        public final Entity primaryTarget;

        ActiveHitContext(ServerPlayer player, ServerLevel level, NightSkyMoveType move, Entity primaryTarget) {
            this.player = player;
            this.level = level;
            this.move = move;
            this.primaryTarget = primaryTarget;
        }
    }

    public static void tickServer(MinecraftServer server) {
        if ((server.getTickCount() & 63) == 0 && !STATES.isEmpty()) {
            long now = server.overworld().getGameTime();
            STATES.entrySet()
                    .removeIf(e -> (now - Math.max(e.getValue().lastSwingTick, e.getValue().guardStartTick)) > 200L);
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
        if (NightSkyBladeItem.isSheathed(stack)) {
            NightSkyBladeItem.setSheathed(stack, false);
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 0.85F, 1.18F);
            broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SHEATHE_STATE, NightSkyMoveType.UNSHEATHE);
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
     * Đỡ Kiếm & Parry bằng Chuột Phải (`Hold RMB`) cho **Night-Sky Blade**:
     * - Chặn & gạt tên/đinh ba (`0%` sát thương).
     * - **Perfect Parry (`<= 4 ticks / 0.20s`):** Chặn `100%` sát thương cận chiến,
     * đẩy lùi & làm choáng kẻ địch `0.8s`.
     * - **Đỡ Thường (`> 4 ticks`):** Giảm `70%` sát thương cận chiến phía trước kèm
     * tiếng chạm thép sắc gọn.
     */
    public static boolean tryGuardOrParryIncomingDamage(LivingEntity victim, DamageSource source,
            float incomingAmount) {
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

        Vec3 lookFlat = horizontalLook(player);
        Vec3 origin = source.getSourcePosition() != null ? source.getSourcePosition()
                : (direct != null ? direct.position() : (root != null ? root.position() : null));
        if (origin != null) {
            Vec3 toAtk = origin.subtract(player.position());
            Vec3 flat = new Vec3(toAtk.x, 0.0, toAtk.z);
            if (flat.lengthSqr() > 1e-4 && flat.normalize().dot(lookFlat) < -0.15) {
                return false;
            }
        }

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

        boolean perfectParry = (now - st.guardStartTick) <= PERFECT_PARRY_WINDOW_TICKS;
        if (perfectParry) {
            st.lastParryTick = now;
            level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 1.15F, 1.18F);
            if (root instanceof LivingEntity attacker && attacker != player && attacker.isAlive()) {
                Vec3 away = attacker.position().subtract(player.position());
                Vec3 dir = new Vec3(away.x, 0.0, away.z);
                dir = dir.lengthSqr() > 1e-4 ? dir.normalize() : lookFlat;
                attacker.push(dir.x * 0.72, 0.22, dir.z * 0.72);
                attacker.hurtMarked = true;
                attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 16, 3, false, false, true));
            }
            broadcastSync(level, player, NightSkySyncPayload.EVENT_PARRY, NightSkyMoveType.PARRY_DEFLECT);
            return true;
        }

        // Đỡ thường: giảm 70% sát thương cận chiến phía trước!
        level.playSound(null, player.getX(), player.getY() + 1.15, player.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.35F);
        broadcastSync(level, player, NightSkySyncPayload.EVENT_PARRY, NightSkyMoveType.PARRY_DEFLECT);
        float reduced = incomingAmount * 0.30F;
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
        NightSkyMoveType move = advanceCombo(sp, now);
        broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SLASH, move);
        playMoveSound(sl, sp, move);
        ActiveHitContext ctx = new ActiveHitContext(sp, sl, move, target);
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
        float dualBonus = isDualWielding(ctx.player) ? 1.15F : 1.0F;
        return amount * ctx.move.damageMultiplier * dualBonus;
    }

    public static void finishPlayerAttack(ActiveHitContext ctx) {
        CURRENT_HIT.remove();
        if (ctx == null) {
            return;
        }
        applySecondaryAoE(ctx.player, ctx.level, ctx.move, ctx.primaryTarget);
        applyMoveKinematics(ctx.player, ctx.move);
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
            default -> {
            }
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
        long now = sl.getGameTime();
        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        if (now - st.lastSwingTick < MIN_SWING_INTERVAL_TICKS) {
            return;
        }
        ensureUnsheathed(sp, sl, main);
        NightSkyMoveType move = advanceCombo(sp, now);
        broadcastSync(sl, sp, NightSkySyncPayload.EVENT_SLASH, move);
        playMoveSound(sl, sp, move);
        applySecondaryAoE(sp, sl, move, null);
        applyMoveKinematics(sp, move);
    }

    public static boolean tryCastWeaponArt(ServerPlayer sp, ServerLevel sl, ItemStack stack, int artIndex) {
        if (isDualWielding(sp)) {
            return KiritoDualBladesHandler.tryCastDualSkill(sp, sl, stack, artIndex);
        }
        long now = sl.getGameTime();
        boolean isArt2 = (artIndex == 2);
        long cdUntil = isArt2
                ? NightSkyBladeItem.getArt2CooldownUntil(stack)
                : NightSkyBladeItem.getArt1CooldownUntil(stack);
        if (!sp.isCreative() && now < cdUntil) {
            float rem = (cdUntil - now) / 20.0F;
            String artName = isArt2 ? "Release Recollection" : "Enhance Armament";
            sp.displayClientMessage(Component.literal(
                    "§9✦ " + artName + " recharging: §b" + String.format(Locale.ROOT, "%.1fs", rem)), true);
            return false;
        }

        ensureUnsheathed(sp, sl, stack);
        NightSkyMoveType move = isArt2 ? NightSkyMoveType.WEAPON_ART_2 : NightSkyMoveType.WEAPON_ART_1;
        if (isArt2) {
            NightSkyBladeItem.setArt2CooldownUntil(stack, now + ART_2_COOLDOWN_TICKS);
        } else {
            NightSkyBladeItem.setArt1CooldownUntil(stack, now + ART_1_COOLDOWN_TICKS);
        }

        ServerComboState st = STATES.computeIfAbsent(sp.getUUID(), id -> new ServerComboState());
        st.nextStep = 0;
        st.lastSwingTick = now;

        byte ev = isArt2 ? NightSkySyncPayload.EVENT_WEAPON_ART_2 : NightSkySyncPayload.EVENT_WEAPON_ART_1;
        broadcastSync(sl, sp, ev, move);
        playMoveSound(sl, sp, move);
        applyWeaponArtDamage(sp, sl, move);
        applyMoveKinematics(sp, move);
        return true;
    }

    private static NightSkyMoveType advanceCombo(ServerPlayer sp, long now) {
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

    private static void applySecondaryAoE(ServerPlayer sp, ServerLevel sl, NightSkyMoveType move,
            @Nullable Entity excludePrimary) {
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float dmg = (float) (baseDmg * move.damageMultiplier * (excludePrimary != null ? 0.65F : 0.85F));
        Vec3 flat = horizontalLook(sp);
        Vec3 center = sp.position().add(0.0, 1.0, 0.0).add(flat.scale(move.reach * 0.55));
        AABB box = new AABB(
                center.x - move.sweepRadius, center.y - 1.4, center.z - move.sweepRadius,
                center.x + move.sweepRadius, center.y + 1.8, center.z + move.sweepRadius);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e != excludePrimary && e.isAlive() && !e.isAlliedTo(sp));
        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().subtract(sp.position());
            Vec3 flatTo = new Vec3(toTarget.x, 0.0, toTarget.z);
            if (flatTo.lengthSqr() > 1e-4 && flatTo.normalize().dot(flat) < -0.15) {
                continue;
            }
            if (target.distanceToSqr(sp) <= (move.reach + 1.0) * (move.reach + 1.0)) {
                target.hurt(sp.damageSources().playerAttack(sp), dmg);
                if (move == NightSkyMoveType.ATTACK_5 || move == NightSkyMoveType.DASH_THRUST) {
                    target.push(flat.x * 0.65, 0.22, flat.z * 0.65);
                } else if (move == NightSkyMoveType.CROUCH_UPPERCUT) {
                    target.push(flat.x * 0.25, 0.55, flat.z * 0.25);
                }
            }
        }
    }

    private static void applyWeaponArtDamage(ServerPlayer sp, ServerLevel sl, NightSkyMoveType move) {
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float dmg = (float) (baseDmg * move.damageMultiplier);
        Vec3 flat = horizontalLook(sp);
        Vec3 center = sp.position().add(0.0, 1.0, 0.0)
                .add(flat.scale(move == NightSkyMoveType.WEAPON_ART_2 ? 2.6 : 2.0));
        double r = move.sweepRadius;
        AABB box = new AABB(center.x - r, center.y - 2.0, center.z - r,
                center.x + r, center.y + 3.0, center.z + r);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            target.hurt(sp.damageSources().playerAttack(sp), dmg);
            double kb = (move == NightSkyMoveType.WEAPON_ART_2) ? 0.95 : 0.60;
            Vec3 away = target.position().subtract(sp.position());
            Vec3 dir = new Vec3(away.x, 0.0, away.z);
            dir = dir.lengthSqr() > 1e-4 ? dir.normalize() : flat;
            target.push(dir.x * kb, move == NightSkyMoveType.WEAPON_ART_2 ? 0.45 : 0.28, dir.z * kb);
        }
    }

    private static void applyMoveKinematics(ServerPlayer sp, NightSkyMoveType move) {
        if (move == NightSkyMoveType.AIR_SLASH && sp.isSprinting() && sp.level() instanceof ServerLevel sl) {
            KiritoDualBladesHandler.triggerSonicLeapVfx(sp, sl, sp.getMainHandItem());
            return;
        }
        if (move == NightSkyMoveType.ATTACK_5 || move == NightSkyMoveType.DASH_THRUST) {
            Vec3 flat = horizontalLook(sp);
            double boost = (move == NightSkyMoveType.ATTACK_5) ? 0.58 : 0.45;
            sp.setDeltaMovement(sp.getDeltaMovement().add(flat.x * boost, 0.0, flat.z * boost));
            sp.hurtMarked = true;
        }
    }

    private static void playMoveSound(ServerLevel sl, ServerPlayer sp, NightSkyMoveType move) {
        if (move == NightSkyMoveType.WEAPON_ART_2) {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.90F, 1.25F);
        } else if (move == NightSkyMoveType.WEAPON_ART_1) {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.75F, 1.45F);
        } else if (move == NightSkyMoveType.ATTACK_5) {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.15F);
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.55F);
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

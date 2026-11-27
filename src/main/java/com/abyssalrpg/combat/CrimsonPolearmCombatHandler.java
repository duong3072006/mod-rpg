package com.abyssalrpg.combat;

import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.network.CrimsonPolearmActionC2SPayload;
import com.abyssalrpg.network.CrimsonPolearmSyncPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Trung tâm chiến đấu Server-authoritative cho **Crimson Moon's Semblance (`crimson_polearm` — Arlecchino)**:
 * - Combo 3 đòn cho cả 2 hình thái (`COMBO_RESET_TICKS = 24` = `1.2s`).
 * - Chuyển dạng tức thì (`toggleForm` — hồi `10` ticks = `0.5s`) qua `[R]` hoặc `[RMB]`, kích hoạt animation bung bản lề `transform_to_scythe` (`0.32s`).
 * - Dạng Lưỡi Hái: quét AoE hình quạt rộng phía trước + hút `10%` sát thương thành máu (Bond of Life).
 * - Tuân thủ 100% Zero-Jitter Standard: KHÔNG gọi `sendShakeNearby` trên đòn đánh thường!
 */
public final class CrimsonPolearmCombatHandler {
    public static final int COMBO_RESET_TICKS = 24; // 1.2s
    public static final int TRANSFORM_COOLDOWN_TICKS = 10; // 0.5s

    private static final Map<UUID, PlayerPolearmState> STATES = new HashMap<>();
    private static final ThreadLocal<ActiveHitContext> ACTIVE_HIT = new ThreadLocal<>();

    private CrimsonPolearmCombatHandler() {}

    private static final class PlayerPolearmState {
        int nextComboStep = 0;
        long lastSwingTick = -1000L;
        long lastSeenTick = 0L;
    }

    public static final class ActiveHitContext {
        public final Player player;
        public final Entity rawTarget;
        @Nullable
        public final LivingEntity realTarget;
        public final ItemStack stack;
        public final boolean scytheForm;
        public final CrimsonPolearmMoveType moveType;
        public float finalDamage;
        public boolean hitLanded;

        ActiveHitContext(Player player, Entity rawTarget, @Nullable LivingEntity realTarget,
                         ItemStack stack, boolean scytheForm, CrimsonPolearmMoveType moveType) {
            this.player = player;
            this.rawTarget = rawTarget;
            this.realTarget = realTarget;
            this.stack = stack;
            this.scytheForm = scytheForm;
            this.moveType = moveType;
        }
    }

    public static boolean isHoldingCrimsonPolearm(@Nullable LivingEntity entity) {
        return entity != null && entity.getMainHandItem().is(ModItems.CRIMSON_POLEARM);
    }

    public static void tickServer(MinecraftServer server) {
        if ((server.getTickCount() & 127) == 0 && !STATES.isEmpty()) {
            long now = server.overworld().getGameTime();
            STATES.entrySet().removeIf(e -> (now - e.getValue().lastSeenTick) > 600L);
        }
    }

    public static void toggleForm(ServerPlayer player, ItemStack stack) {
        if (!stack.is(ModItems.CRIMSON_POLEARM) || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (now < CrimsonPolearmItem.getTransformCooldownUntil(stack)) {
            return;
        }
        boolean nextScythe = !CrimsonPolearmItem.isScytheForm(stack);
        CrimsonPolearmItem.setScytheForm(stack, nextScythe);
        CrimsonPolearmItem.setTransformCooldownUntil(stack, now + TRANSFORM_COOLDOWN_TICKS);

        PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
        st.nextComboStep = 0;
        st.lastSeenTick = now;

        CrimsonPolearmMoveType move = nextScythe
                ? CrimsonPolearmMoveType.TRANSFORM_TO_SCYTHE
                : CrimsonPolearmMoveType.TRANSFORM_TO_SPEAR;

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                nextScythe ? SoundEvents.BLAZE_SHOOT : SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.PLAYERS, 0.85F, nextScythe ? 1.35F : 1.15F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.70F, nextScythe ? 0.78F : 1.25F);

        player.displayClientMessage(
                Component.translatable(nextScythe
                                ? "message.abyssalrpg.crimson_polearm.to_scythe"
                                : "message.abyssalrpg.crimson_polearm.to_spear")
                        .withStyle(nextScythe ? ChatFormatting.RED : ChatFormatting.GRAY, ChatFormatting.BOLD),
                true);

        ModNetworking.sendCrimsonPolearmSyncNearby(level, player.position(), new CrimsonPolearmSyncPayload(
                CrimsonPolearmSyncPayload.EVENT_TRANSFORM,
                player.getId(),
                move.id,
                nextScythe,
                move.baseDisplayTicks,
                player.getX(),
                player.getY() + player.getBbHeight() * 0.62,
                player.getZ(),
                player.getYRot()));
    }

    public static void handleActionPacket(ServerPlayer player, CrimsonPolearmActionC2SPayload payload) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.CRIMSON_POLEARM)) {
            return;
        }
        if (payload.actionId() == CrimsonPolearmActionC2SPayload.ACTION_TOGGLE_FORM) {
            toggleForm(player, stack);
            return;
        }
        if (payload.actionId() == CrimsonPolearmActionC2SPayload.ACTION_AIR_SLASH) {
            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
            if (now - st.lastSwingTick < 5L) {
                return;
            }
            if (now - st.lastSwingTick > COMBO_RESET_TICKS) {
                st.nextComboStep = 0;
            }
            boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
            CrimsonPolearmMoveType move = CrimsonPolearmMoveType.comboByStep(scythe, st.nextComboStep);
            st.nextComboStep = (st.nextComboStep + 1) % 3;
            st.lastSwingTick = now;
            st.lastSeenTick = now;

            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F,
                    scythe ? 0.72F : 1.18F);

            ModNetworking.sendCrimsonPolearmSyncNearby(level, player.position(), new CrimsonPolearmSyncPayload(
                    CrimsonPolearmSyncPayload.EVENT_SLASH,
                    player.getId(),
                    move.id,
                    scythe,
                    move.baseDisplayTicks,
                    player.getX(),
                    player.getY() + player.getBbHeight() * 0.62,
                    player.getZ(),
                    player.getYRot()));

            if (payload.targetEntityId() >= 0) {
                Entity target = level.getEntity(payload.targetEntityId());
                if (target != null && target.isAlive() && target.isAttackable()
                        && target.distanceToSqr(player) <= 36.0) {
                    player.attack(target);
                }
            }
        }
    }

    @Nullable
    public static ActiveHitContext beginPlayerAttack(Player player, Entity target) {
        if (player.level().isClientSide || !isHoldingCrimsonPolearm(player)) {
            return null;
        }
        ItemStack stack = player.getMainHandItem();
        boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
        PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
        long now = player.level().getGameTime();
        if (now - st.lastSwingTick > COMBO_RESET_TICKS) {
            st.nextComboStep = 0;
        }
        CrimsonPolearmMoveType move = CrimsonPolearmMoveType.comboByStep(scythe, st.nextComboStep);
        st.nextComboStep = (st.nextComboStep + 1) % 3;
        st.lastSwingTick = now;
        st.lastSeenTick = now;

        LivingEntity living = (target instanceof LivingEntity le) ? le : null;
        ActiveHitContext ctx = new ActiveHitContext(player, target, living, stack, scythe, move);
        ACTIVE_HIT.set(ctx);
        return ctx;
    }

    public static float modifyAttackDamage(float originalDamage) {
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx == null) {
            return originalDamage;
        }
        ctx.hitLanded = true;
        ctx.finalDamage = originalDamage * ctx.moveType.damageMultiplier;
        return ctx.finalDamage;
    }

    public static void finishPlayerAttack(ActiveHitContext ctx) {
        ACTIVE_HIT.remove();
        if (!(ctx.player instanceof ServerPlayer sp)) {
            return;
        }
        ServerLevel level = sp.serverLevel();

        ModNetworking.sendCrimsonPolearmSyncNearby(level, sp.position(), new CrimsonPolearmSyncPayload(
                CrimsonPolearmSyncPayload.EVENT_SLASH,
                sp.getId(),
                ctx.moveType.id,
                ctx.scytheForm,
                ctx.moveType.baseDisplayTicks,
                sp.getX(),
                sp.getY() + sp.getBbHeight() * 0.62,
                sp.getZ(),
                sp.getYRot()));

        if (!ctx.hitLanded) {
            return;
        }

        // Dạng Lưỡi Hái: gặt lan diện rộng hình quạt + hút 10% máu (Bond of Life)!
        if (ctx.scytheForm && ctx.finalDamage > 1.0F) {
            float heal = Mth.clamp(ctx.finalDamage * 0.10F, 0.5F, 5.0F);
            sp.heal(heal);

            double cleaveRadius = (ctx.moveType == CrimsonPolearmMoveType.SCYTHE_3) ? 4.4 : 3.6;
            Vec3 look = Vec3.directionFromRotation(0.0F, sp.getYRot()).normalize();
            AABB box = sp.getBoundingBox().inflate(cleaveRadius, 1.5, cleaveRadius);
            List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != sp && e != ctx.rawTarget && e.isAlive() && e.isAttackable());
            float sweepDmg = ctx.finalDamage * (ctx.moveType == CrimsonPolearmMoveType.SCYTHE_3 ? 0.72F : 0.55F);
            for (LivingEntity other : nearby) {
                Vec3 toOther = other.position().subtract(sp.position());
                double distSq = toOther.horizontalDistanceSqr();
                if (distSq > cleaveRadius * cleaveRadius) {
                    continue;
                }
                Vec3 flat = new Vec3(toOther.x, 0.0, toOther.z);
                if (flat.lengthSqr() > 1e-4 && flat.normalize().dot(look) < -0.15) {
                    continue;
                }
                other.hurt(sp.damageSources().playerAttack(sp), sweepDmg);
            }
        }

        Vec3 hitPos = ctx.rawTarget.position().add(0.0, ctx.rawTarget.getBbHeight() * 0.52, 0.0);
        ModNetworking.sendCrimsonPolearmSyncNearby(level, hitPos, new CrimsonPolearmSyncPayload(
                CrimsonPolearmSyncPayload.EVENT_BLOOD_IMPACT,
                sp.getId(),
                ctx.moveType.id,
                ctx.scytheForm,
                ctx.moveType.baseDisplayTicks,
                hitPos.x, hitPos.y, hitPos.z,
                sp.getYRot()));
    }
}

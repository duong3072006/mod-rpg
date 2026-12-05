package com.abyssalrpg.combat;

import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.network.CrimsonPolearmActionC2SPayload;
import com.abyssalrpg.network.CrimsonPolearmSyncPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Trung tâm chiến đấu Server-authoritative chuẩn thiết kế mới cho **Crimson Moon's Semblance (`crimson_polearm`)**:
 * - **Dạng 1 (Thương Quý Tộc):**
 *   - Combo 5 nhịp: Trực Thích → Hoành Tảo Cán (120°) → Liên Hoàn Tam Thích (3 đâm nhanh) → Toàn Phong Xoay Trục (360°)
 *     → Xuyên Tâm Phá Trận (lướt tới trước 3 blocks).
 *   - Skill Đặc Trưng: **Xuyên Phá Huyết Nguyệt** (`0.95s`, tụ lực 0.35s + lướt xuyên 8 blocks + dừng thế).
 *   - Đỡ & Parry (`[RMB]`): Dựng thẳng thương trước mặt; Parry đúng nhịp → "Klang!" nối ngay Trực Thích phản đâm.
 * - **Dạng 2 (Lưỡi Hái Xích Nguyệt):**
 *   - Combo 6 nhịp: Huyết Nguyệt Hoành Trảm (170°) → Nghịch Lân Phản Trảm → Tử Thần Viên Vũ (360° trên không)
 *     → Câu Hồn Giật Ngược (kéo địch về sau) → Song Luân Liên Trảm (số 8 + lướt 2 blocks) → Ách Nguyệt Đoạt Mệnh (nhảy bổ dọc + giữ 0.35s).
 *   - Skill Đặc Trưng: **Ách Nguyệt Thăng Thiên** (`1.50s`, bật cao +4 blocks → lơ lửng "Snap!" chém 3 đường trong vòng 7 blocks → hạ cánh).
 *   - Đỡ & Parry (`[RMB]`): Dựng chéo 45°; Parry đúng nhịp → kẹp hất văng lên trời + xoay 180° chém ngang.
 * - Tuân thủ 100% Zero-Jitter Standard: KHÔNG gọi `sendShakeNearby` trên đòn đánh thường!
 */
public final class CrimsonPolearmCombatHandler {
    public static final int COMBO_RESET_TICKS = 30;
    public static final int TRANSFORM_COOLDOWN_TICKS = 10;
    public static final long SPEAR_SKILL_COOLDOWN_TICKS = 120L;  // 6.0s
    public static final long SCYTHE_SKILL_COOLDOWN_TICKS = 160L; // 8.0s
    public static final long PARRY_WINDOW_TICKS = 5L;            // 0.25s
    /** Nón phía trước 120° (±60°, cos 60° = 0.50) cho thế đỡ cắm thương chống đẩy lùi. */
    public static final double SPEAR_GUARD_FRONTAL_MIN_DOT = 0.50;
    /** Giữ lại 8% lực đẩy lùi (= giảm 92% knockback, nằm giữa 85%–100%) khi đang ghì cắm thương chắn đòn phía trước! */
    public static final double SPEAR_GUARD_KNOCKBACK_MULT = 0.08;

    private static final Map<UUID, PlayerPolearmState> STATES = new HashMap<>();
    private static final ThreadLocal<ActiveHitContext> ACTIVE_HIT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REENTRANT_GUARD_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private CrimsonPolearmCombatHandler() {}

    private static final class ScheduledHit {
        long executeTick;
        CrimsonPolearmMoveType move;
        int phase;
        Vec3 origin;
        Vec3 dirFlat;
        float yawDeg;

        ScheduledHit(long executeTick, CrimsonPolearmMoveType move, int phase, Vec3 origin, Vec3 dirFlat, float yawDeg) {
            this.executeTick = executeTick;
            this.move = move;
            this.phase = phase;
            this.origin = origin;
            this.dirFlat = dirFlat;
            this.yawDeg = yawDeg;
        }
    }

    private static final class PlayerPolearmState {
        int nextComboStep = 0;
        long lastSwingTick = -1000L;
        long lastSeenTick = 0L;
        long guardStartTick = -1000L;
        long lastParryTick = -1000L;
        long spearSkillCdUntil = -1000L;
        long scytheSkillCdUntil = -1000L;
        long actionLockUntilTick = -1000L;
        long invulnUntilTick = -1000L;
        long fallImmuneUntilTick = -1000L;

        // Active Skill kinematics state
        @Nullable
        CrimsonPolearmMoveType activeSkill = null;
        long skillStartTick = -1000L;
        Vec3 skillOrigin = Vec3.ZERO;
        Vec3 skillDirFlat = new Vec3(0, 0, 1);
        float skillYawDeg = 0.0F;
        double skillBaseY = 0.0;
        final Set<UUID> skillHitEntities = new HashSet<>();
        final List<ScheduledHit> scheduled = new ArrayList<>();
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

    /** Kiểm tra người chơi có đang giữ tư thế đỡ cắm thương xuống đất (Dạng Thương [RMB], không ảnh hưởng Scythe). */
    public static boolean isSpearGroundGuardActive(@Nullable LivingEntity entity) {
        if (!(entity instanceof Player player) || !player.isAlive()) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        return player.isUsingItem()
                && player.getUsedItemHand() == InteractionHand.MAIN_HAND
                && main.is(ModItems.CRIMSON_POLEARM)
                && !CrimsonPolearmItem.isScytheForm(main);
    }

    /**
     * Hệ số nhân lực đẩy lùi (`knockback`) khi người chơi đang đỡ trong tư thế cắm thương xuống đất:
     * - Trong góc 120° phía trước (`dot >= cos(60°) = 0.50`): giảm **92%** lực đẩy lùi (`0.08`).
     * - Đòn từ sau lưng hoặc ngoài góc 120° / dạng Lưỡi Hái: giữ nguyên `1.0`.
     */
    public static double getGuardKnockbackMultiplier(@Nullable LivingEntity entity, double ratioX, double ratioZ) {
        if (!isSpearGroundGuardActive(entity)) {
            return 1.0;
        }
        double lenSq = ratioX * ratioX + ratioZ * ratioZ;
        if (lenSq < 1e-6) {
            return 1.0;
        }
        double invLen = 1.0 / Math.sqrt(lenSq);
        Vec3 look = horizontalLook((Player) entity);
        double dot = (ratioX * invLen) * look.x + (ratioZ * invLen) * look.z;
        return (dot >= SPEAR_GUARD_FRONTAL_MIN_DOT) ? SPEAR_GUARD_KNOCKBACK_MULT : 1.0;
    }

    public static void onPlayerDisconnect(@Nullable ServerPlayer player) {
        if (player != null) {
            STATES.remove(player.getUUID());
        }
    }

    public static boolean isSkillInvulnerable(@Nullable LivingEntity entity, @Nullable DamageSource source) {
        if (!(entity instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel level)) {
            return false;
        }
        PlayerPolearmState st = STATES.get(sp.getUUID());
        if (st == null) {
            return false;
        }
        long now = level.getGameTime();
        if (now <= st.invulnUntilTick && (source == null || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))) {
            return true;
        }
        return now <= st.fallImmuneUntilTick && source != null && source.is(DamageTypeTags.IS_FALL);
    }

    public static boolean onStartGuard(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || !isHoldingCrimsonPolearm(player)) {
            return false;
        }
        PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
        long now = level.getGameTime();
        if (now < st.actionLockUntilTick) {
            return false;
        }
        st.guardStartTick = now;
        st.lastSeenTick = now;
        return true;
    }

    public static void tickServer(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerPolearmState st = STATES.get(player.getUUID());
            if (st == null) {
                continue;
            }
            if (!player.isAlive() || !isHoldingCrimsonPolearm(player)) {
                st.activeSkill = null;
                st.scheduled.clear();
                continue;
            }
            ServerLevel level = player.serverLevel();
            long levelNow = level.getGameTime();

            // 1. Tick active Signature Skills (kinematics + phased hits)
            if (st.activeSkill != null) {
                tickActiveSkill(player, level, st, levelNow);
            }

            // 2. Tick scheduled multi-hit combo actions (Triple Flurry, Lunge Finisher, Figure-8, Guillotine)
            if (!st.scheduled.isEmpty()) {
                Iterator<ScheduledHit> it = st.scheduled.iterator();
                while (it.hasNext()) {
                    ScheduledHit h = it.next();
                    if (levelNow >= h.executeTick) {
                        it.remove();
                        executeScheduledHit(player, level, h);
                    }
                }
            }
        }

        if ((server.getTickCount() & 127) == 0 && !STATES.isEmpty()) {
            STATES.entrySet().removeIf(e -> (now - e.getValue().lastSeenTick) > 600L
                    && e.getValue().activeSkill == null && e.getValue().scheduled.isEmpty());
        }
    }

    private static void tickActiveSkill(ServerPlayer player, ServerLevel level, PlayerPolearmState st, long now) {
        long elapsed = now - st.skillStartTick;
        if (st.activeSkill == CrimsonPolearmMoveType.SPEAR_SKILL_PIERCING_RAY) {
            // 0.00s–0.35s (ticks 0..6): Tụ lực — đứng thẳng kéo thương ngang vai phải
            // 0.35s–0.60s (ticks 7..12): Phóng người lướt xuyên thẳng tới trước 8 blocks tốc độ cao
            // 0.60s–0.95s (ticks 12..19): Trượt nhẹ dừng thế sau lưng mục tiêu
            if (elapsed < 7L) {
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(cur.x * 0.35, Math.min(cur.y, 0.0), cur.z * 0.35);
                player.hurtMarked = true;
            } else if (elapsed <= 12L) {
                if (elapsed == 7L) {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.05F, 1.35F);
                }
                // 8 blocks across 5 ticks (~1.6 blocks/tick)
                player.setDeltaMovement(st.skillDirFlat.x * 1.55, 0.0, st.skillDirFlat.z * 1.55);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;

                float dmg = getBaseAttackDamage(player) * CrimsonPolearmMoveType.SPEAR_SKILL_PIERCING_RAY.damageMultiplier;
                AABB box = player.getBoundingBox().inflate(1.65, 1.2, 1.65);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                        t -> t != player && t.isAlive() && t.isAttackable())) {
                    if (st.skillHitEntities.add(e.getUUID())) {
                        e.invulnerableTime = 0;
                        e.hurt(player.damageSources().playerAttack(player), dmg);
                        e.push(st.skillDirFlat.x * 0.45, 0.16, st.skillDirFlat.z * 0.45);
                        e.hurtMarked = true;
                    }
                }
            } else if (elapsed <= 18L) {
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(cur.x * 0.55, cur.y, cur.z * 0.55);
                player.hurtMarked = true;
            } else {
                st.activeSkill = null;
            }
            return;
        }

        if (st.activeSkill == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_1) {
            // Tuyệt kỹ 1 — Masque of Red Death (0.90s = 18 ticks): Beat 1 tại tick 4, Beat 2 xoay 360° tại tick 9!
            if (elapsed == 4L) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.15F, 0.72F);
                float beat1Dmg = getBaseAttackDamage(player) * 1.15F;
                dealArcCleaveDamage(player, level, null, 4.8, -0.35, beat1Dmg, true, false);
            } else if (elapsed == 9L) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.25F, 0.60F);
                float beat2Dmg = getBaseAttackDamage(player) * 1.45F;
                dealArcCleaveDamage(player, level, null, 5.2, -2.0, beat2Dmg, true, false);
            } else if (elapsed >= 18L) {
                st.activeSkill = null;
            }
            return;
        }

        if (st.activeSkill == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_2) {
            // Tuyệt kỹ 2 — Balemoon Rising Burst (1.00s = 20 ticks): Bật nhảy (0..5t) -> Giáng nổ (6..10t) -> Hit-Stop (11..15t)!
            if (elapsed <= 5L) {
                player.setDeltaMovement(st.skillDirFlat.x * 0.14, 0.44, st.skillDirFlat.z * 0.14);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
            } else if (elapsed <= 8L) {
                player.setDeltaMovement(st.skillDirFlat.x * 0.22, -0.76, st.skillDirFlat.z * 0.22);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
            } else if (elapsed == 9L) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.35F, 0.56F);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.05F, 1.65F);
                float totalDmg = getBaseAttackDamage(player) * CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_2.damageMultiplier;
                AABB area = new AABB(
                        player.getX() - 6.5, player.getY() - 2.0, player.getZ() - 6.5,
                        player.getX() + 6.5, player.getY() + 4.5, player.getZ() + 6.5);
                float healed = 0.0F;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area,
                        t -> t != player && t.isAlive() && t.isAttackable())) {
                    double dx = e.getX() - player.getX();
                    double dz = e.getZ() - player.getZ();
                    if (dx * dx + dz * dz <= 42.25) {
                        e.invulnerableTime = 0;
                        e.hurt(player.damageSources().playerAttack(player), totalDmg);
                        e.push(dx * 0.08, 0.34, dz * 0.08);
                        e.hurtMarked = true;
                        healed += totalDmg * 0.08F;
                    }
                }
                if (healed > 0.5F) {
                    player.heal(Mth.clamp(healed, 0.5F, 8.0F));
                }
                ModNetworking.sendCrimsonPolearmSyncNearby(level, player.position(), new CrimsonPolearmSyncPayload(
                        CrimsonPolearmSyncPayload.EVENT_SKILL_CUTS,
                        player.getId(),
                        CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_2.id,
                        true,
                        10.0F,
                        player.getX(), player.getY() + 1.0, player.getZ(),
                        st.skillYawDeg));
            } else if (elapsed >= 20L) {
                player.fallDistance = 0.0F;
                st.activeSkill = null;
            }
        }
    }

    private static void executeScheduledHit(ServerPlayer player, ServerLevel level, ScheduledHit h) {
        float baseDmg = getBaseAttackDamage(player);
        switch (h.move) {
            case SPEAR_3 -> {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.75F, 1.32F + h.phase * 0.08F);
                Vec3 dir = horizontalLook(player);
                float dmg = baseDmg * 0.55F;
                dealLineThrustDamage(player, level, player.position(), dir, 4.4, 1.25, dmg, false);
            }
            case SPEAR_5 -> {
                Vec3 dir = horizontalLook(player);
                if (!player.isPassenger() && !player.isSwimming()) {
                    player.setDeltaMovement(dir.x * 0.92, Math.max(player.getDeltaMovement().y, 0.06), dir.z * 0.92);
                    player.hurtMarked = true;
                }
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.90F, 1.20F);
                float dmg = baseDmg * CrimsonPolearmMoveType.SPEAR_5.damageMultiplier;
                dealLineThrustDamage(player, level, player.position(), dir, 4.8, 1.50, dmg, false);
            }
            case SCYTHE_4 -> {
                // Crimson Guillotine (Hit 4 kết liễu): bổ sập xuống sát mặt đất!
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.18F, 0.62F);
                float dmg = baseDmg * CrimsonPolearmMoveType.SCYTHE_4.damageMultiplier;
                dealLineThrustDamage(player, level, player.position(), horizontalLook(player), 4.8, 1.9, dmg, true);
            }
            default -> {
            }
        }
    }

    public static void toggleForm(ServerPlayer player, ItemStack stack) {
        if (!stack.is(ModItems.CRIMSON_POLEARM) || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
        if (now < st.actionLockUntilTick || now < CrimsonPolearmItem.getTransformCooldownUntil(stack)) {
            return;
        }
        boolean nextScythe = !CrimsonPolearmItem.isScytheForm(stack);
        CrimsonPolearmItem.setScytheForm(stack, nextScythe);
        CrimsonPolearmItem.setTransformCooldownUntil(stack, now + TRANSFORM_COOLDOWN_TICKS);

        st.nextComboStep = 0;
        st.lastSeenTick = now;

        CrimsonPolearmMoveType move = nextScythe
                ? CrimsonPolearmMoveType.TRANSFORM_TO_SCYTHE
                : CrimsonPolearmMoveType.TRANSFORM_TO_SPEAR;

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                nextScythe ? SoundEvents.BLAZE_SHOOT : SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.PLAYERS, 0.80F, nextScythe ? 1.35F : 1.15F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.65F, nextScythe ? 0.78F : 1.25F);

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

    public static void castSignatureSkill(ServerPlayer player, ItemStack stack) {
        castSignatureSkill(player, stack, 0);
    }

    public static void castSignatureSkill(ServerPlayer player, ItemStack stack, int variant) {
        if (!stack.is(ModItems.CRIMSON_POLEARM) || player.isSpectator() || player.isPassenger()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
        if (now < st.actionLockUntilTick || st.activeSkill != null) {
            return;
        }
        boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
        boolean burstArt = scythe && (variant == 1 || player.isCrouching());
        long cdUntil = scythe ? st.scytheSkillCdUntil : st.spearSkillCdUntil;
        if (now < cdUntil) {
            float rem = (cdUntil - now) / 20.0F;
            String name = scythe
                    ? (burstArt ? "Balemoon Rising Burst" : "Masque of Red Death")
                    : "Xuyên Phá Huyết Nguyệt";
            player.displayClientMessage(Component.literal(
                    "§c✦ " + name + " đang hồi chiêu: §e" + String.format(Locale.ROOT, "%.1fs", rem)), true);
            return;
        }

        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        CrimsonPolearmMoveType move = scythe
                ? (burstArt ? CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_2 : CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_1)
                : CrimsonPolearmMoveType.SPEAR_SKILL_PIERCING_RAY;
        Vec3 dirFlat = horizontalLook(player);
        st.activeSkill = move;
        st.skillStartTick = now;
        st.skillOrigin = player.position();
        st.skillDirFlat = dirFlat;
        st.skillYawDeg = player.getYRot();
        st.skillBaseY = player.getY();
        st.skillHitEntities.clear();
        st.scheduled.clear();
        st.nextComboStep = 0;
        st.lastSeenTick = now;

        if (move == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_1) {
            st.scytheSkillCdUntil = now + 100L; // 5.0s
            st.actionLockUntilTick = now + 16L;
            st.invulnUntilTick = now + 12L;
            st.fallImmuneUntilTick = now + 30L;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.90F, 1.15F);
            player.displayClientMessage(Component.literal("§c§l✦ TUYỆT KỸ 1: MASQUE OF RED DEATH"), true);
        } else if (move == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_2) {
            st.scytheSkillCdUntil = now + SCYTHE_SKILL_COOLDOWN_TICKS; // 8.0s
            st.actionLockUntilTick = now + 18L;
            st.invulnUntilTick = now + 14L;
            st.fallImmuneUntilTick = now + 45L;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.95F, 1.30F);
            player.displayClientMessage(Component.literal("§4§l✦ TUYỆT KỸ 2: BALEMOON RISING BURST"), true);
        } else {
            st.spearSkillCdUntil = now + SPEAR_SKILL_COOLDOWN_TICKS;
            st.actionLockUntilTick = now + 18L;
            st.invulnUntilTick = now + 14L;
            st.fallImmuneUntilTick = now + 24L;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.75F, 1.65F);
            player.displayClientMessage(Component.literal("§4§l✦ XUYÊN PHÁ HUYẾT NGUYỆT §7(Crimson Piercing Ray)"), true);
        }

        ModNetworking.sendCrimsonPolearmSyncNearby(level, player.position(), new CrimsonPolearmSyncPayload(
                CrimsonPolearmSyncPayload.EVENT_SKILL,
                player.getId(),
                move.id,
                scythe,
                move.baseDisplayTicks,
                player.getX(),
                player.getY(),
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
        if (payload.actionId() == CrimsonPolearmActionC2SPayload.ACTION_CAST_SKILL) {
            castSignatureSkill(player, stack, payload.targetEntityId());
            return;
        }
        if (payload.actionId() == CrimsonPolearmActionC2SPayload.ACTION_AIR_SLASH) {
            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
            if (now < st.actionLockUntilTick || player.isUsingItem() || now - st.lastSwingTick < 5L) {
                return;
            }
            if (now - st.lastSwingTick > COMBO_RESET_TICKS) {
                st.nextComboStep = 0;
            }
            boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
            CrimsonPolearmMoveType move = scythe
                    ? CrimsonPolearmMoveType.selectScytheAttack(player.onGround(), player.isCrouching(), player.isSprinting(), st.nextComboStep)
                    : CrimsonPolearmMoveType.comboByStep(false, st.nextComboStep);
            if (!move.contextualMove) {
                st.nextComboStep = (st.nextComboStep + 1) % CrimsonPolearmMoveType.comboCount(scythe);
            }
            st.lastSwingTick = now;
            st.lastSeenTick = now;

            applyComboKinematicsAndSchedule(player, level, st, move, now);
            playSwingSound(level, player, move);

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

            applyComboSecondaryHitbox(player, level, null, move, getBaseAttackDamage(player) * move.damageMultiplier);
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
        if (now < st.actionLockUntilTick) {
            return null;
        }
        if (now - st.lastSwingTick > COMBO_RESET_TICKS) {
            st.nextComboStep = 0;
        }
        CrimsonPolearmMoveType move = scythe
                ? CrimsonPolearmMoveType.selectScytheAttack(player.onGround(), player.isCrouching(), player.isSprinting(), st.nextComboStep)
                : CrimsonPolearmMoveType.comboByStep(false, st.nextComboStep);
        if (!move.contextualMove) {
            st.nextComboStep = (st.nextComboStep + 1) % CrimsonPolearmMoveType.comboCount(scythe);
        }
        st.lastSwingTick = now;
        st.lastSeenTick = now;

        if (player instanceof ServerPlayer sp) {
            applyComboKinematicsAndSchedule(sp, sp.serverLevel(), st, move, now);
            playSwingSound(sp.serverLevel(), sp, move);
        }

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
        // SPEAR_3 deals 3 rapid hits (first hit 0.55x + 2 follow-ups 0.55x = 1.65x total)
        float mult = (ctx.moveType == CrimsonPolearmMoveType.SPEAR_3) ? 0.55F : ctx.moveType.damageMultiplier;
        ctx.finalDamage = originalDamage * mult;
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

        if (ctx.hitLanded && ctx.scytheForm && ctx.finalDamage > 1.0F) {
            sp.heal(Mth.clamp(ctx.finalDamage * 0.10F, 0.5F, 5.0F));
        }

        float dmg = ctx.hitLanded ? ctx.finalDamage : (getBaseAttackDamage(sp) * ctx.moveType.damageMultiplier);
        applyComboSecondaryHitbox(sp, level, ctx.rawTarget, ctx.moveType, dmg);
    }

    private static void applyComboKinematicsAndSchedule(ServerPlayer player, ServerLevel level,
                                                        PlayerPolearmState st, CrimsonPolearmMoveType move, long now) {
        Vec3 dirFlat = horizontalLook(player);
        switch (move) {
            case SPEAR_3 -> {
                // Liên Hoàn Tam Thích: 3 nhịp đâm cực nhanh trong 0.40s!
                st.scheduled.add(new ScheduledHit(now + 3L, move, 1, player.position(), dirFlat, player.getYRot()));
                st.scheduled.add(new ScheduledHit(now + 6L, move, 2, player.position(), dirFlat, player.getYRot()));
            }
            case SPEAR_5 -> {
                // Xuyên Tâm Phá Trận: khuỵu gối 0.15s (3 ticks) -> lướt tới trước 3 blocks!
                st.scheduled.add(new ScheduledHit(now + 3L, move, 1, player.position(), dirFlat, player.getYRot()));
            }
            case SCYTHE_3 -> {
                // Crimson Orbit: xoay ngang toàn vòng 360° tầm eo!
                if (!player.isPassenger() && !player.isSwimming()) {
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x * 0.72 + dirFlat.x * 0.14, cur.y, cur.z * 0.72 + dirFlat.z * 0.14);
                    player.hurtMarked = true;
                }
            }
            case SCYTHE_4 -> {
                // Crimson Guillotine (Hit 4 kết liễu): bật nhẹ rồi bổ chéo nặng xuống sát mặt đất (va chạm đúng tick 8!)
                st.fallImmuneUntilTick = now + 24L;
                if (!player.isPassenger() && !player.isSwimming()) {
                    player.setDeltaMovement(dirFlat.x * 0.24, Math.max(player.getDeltaMovement().y, 0.26), dirFlat.z * 0.24);
                    player.hurtMarked = true;
                }
                st.scheduled.add(new ScheduledHit(now + 8L, move, 1, player.position(), dirFlat, player.getYRot()));
            }
            case SCYTHE_DASH_THRUST -> {
                // Chạy đánh: lao lướt tầm thấp quét chéo ngang lưỡi hái!
                if (!player.isPassenger() && !player.isSwimming()) {
                    player.setDeltaMovement(dirFlat.x * 0.82, Math.max(player.getDeltaMovement().y, 0.02), dirFlat.z * 0.82);
                    player.hurtMarked = true;
                }
            }
            case SCYTHE_CROUCH_UPPERCUT -> {
                // Ngồi đánh: bật mạnh từ tư thế thấp lên cao hất tung mục tiêu!
                if (!player.isPassenger() && !player.isSwimming()) {
                    player.setDeltaMovement(dirFlat.x * 0.22, 0.34, dirFlat.z * 0.22);
                    player.hurtMarked = true;
                }
            }
            case SCYTHE_AIR_SLASH -> {
                // Đánh trên không: bổ sập vòng cung xuống dưới!
                if (!player.isPassenger() && !player.isSwimming()) {
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x * 0.65 + dirFlat.x * 0.20, Math.min(cur.y, -0.35), cur.z * 0.65 + dirFlat.z * 0.20);
                    player.hurtMarked = true;
                }
            }
            default -> {
            }
        }
    }

    private static void applyComboSecondaryHitbox(ServerPlayer player, ServerLevel level,
                                                  @Nullable Entity excludeTarget,
                                                  CrimsonPolearmMoveType move, float dmg) {
        switch (move) {
            case SPEAR_2 -> dealArcCleaveDamage(player, level, excludeTarget, 3.8, 0.35, dmg * 0.72F, false, false);
            case SPEAR_4 -> dealArcCleaveDamage(player, level, excludeTarget, 4.0, -2.0, dmg * 0.80F, false, false);
            case SCYTHE_1 -> dealArcCleaveDamage(player, level, excludeTarget, 4.2, -0.08, dmg * 0.74F, true, false);
            case SCYTHE_2 -> dealArcCleaveDamage(player, level, excludeTarget, 4.2, -0.08, dmg * 0.74F, true, false);
            case SCYTHE_3 -> dealArcCleaveDamage(player, level, excludeTarget, 4.4, -2.0, dmg * 0.80F, true, false);
            case SCYTHE_4 -> dealArcCleaveDamage(player, level, excludeTarget, 4.3, 0.15, dmg * 0.72F, true, false);
            case SCYTHE_AIR_SLASH -> dealArcCleaveDamage(player, level, excludeTarget, 4.3, 0.0, dmg * 0.80F, true, false);
            case SCYTHE_DASH_THRUST -> dealArcCleaveDamage(player, level, excludeTarget, 4.4, 0.05, dmg * 0.76F, true, false);
            case SCYTHE_CROUCH_UPPERCUT -> {
                dealArcCleaveDamage(player, level, excludeTarget, 3.9, 0.10, dmg * 0.75F, true, false);
                // Hất tung nhẹ kẻ địch phía trước!
                Vec3 look = horizontalLook(player);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.9, 1.8, 3.9),
                        t -> t != player && t.isAlive() && t.isAttackable())) {
                    Vec3 toE = e.position().subtract(player.position());
                    Vec3 flat = new Vec3(toE.x, 0.0, toE.z);
                    if (flat.lengthSqr() <= 15.2 && (flat.lengthSqr() < 1e-4 || flat.normalize().dot(look) >= 0.10)) {
                        e.setDeltaMovement(e.getDeltaMovement().x * 0.4, 0.56, e.getDeltaMovement().z * 0.4);
                        e.hurtMarked = true;
                    }
                }
            }
            default -> {
            }
        }
    }

    private static void dealArcCleaveDamage(ServerPlayer player, ServerLevel level, @Nullable Entity excludeTarget,
                                            double radius, double minDot, float dmg, boolean healScythe, boolean pullBack) {
        Vec3 look = horizontalLook(player);
        AABB box = player.getBoundingBox().inflate(radius, 1.6, radius);
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e != excludeTarget && e.isAlive() && e.isAttackable());
        for (LivingEntity e : list) {
            Vec3 toE = e.position().subtract(player.position());
            if (toE.horizontalDistanceSqr() > radius * radius) {
                continue;
            }
            Vec3 flat = new Vec3(toE.x, 0.0, toE.z);
            if (minDot > -1.5 && flat.lengthSqr() > 1e-4 && flat.normalize().dot(look) < minDot) {
                continue;
            }
            e.hurt(player.damageSources().playerAttack(player), dmg);
            if (pullBack && flat.lengthSqr() > 0.25) {
                Vec3 back = flat.normalize().scale(-1.0);
                e.setDeltaMovement(back.x * 0.65, 0.22, back.z * 0.65);
                e.hurtMarked = true;
            }
            if (healScythe) {
                player.heal(Mth.clamp(dmg * 0.08F, 0.4F, 3.0F));
            }
        }
    }

    private static void dealLineThrustDamage(ServerPlayer player, ServerLevel level, Vec3 origin, Vec3 dirFlat,
                                             double length, double halfWidth, float dmg, boolean healScythe) {
        Vec3 center = origin.add(dirFlat.scale(length * 0.5));
        AABB box = new AABB(center, center).inflate(length * 0.55 + halfWidth, 1.6, length * 0.55 + halfWidth);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                t -> t != player && t.isAlive() && t.isAttackable())) {
            Vec3 rel = e.position().subtract(origin);
            double along = rel.x * dirFlat.x + rel.z * dirFlat.z;
            if (along < -0.3 || along > length) {
                continue;
            }
            double perpX = rel.x - dirFlat.x * along;
            double perpZ = rel.z - dirFlat.z * along;
            if (perpX * perpX + perpZ * perpZ <= halfWidth * halfWidth) {
                e.invulnerableTime = 0;
                e.hurt(player.damageSources().playerAttack(player), dmg);
                if (healScythe) {
                    player.heal(Mth.clamp(dmg * 0.08F, 0.4F, 3.0F));
                }
            }
        }
    }

    /**
     * Hệ thống **Đỡ Đòn & Parry** cho cả 2 hình thái (`[RMB]`):
     * - **Dạng Thương Parry:** Gạt văng vũ khí địch sang bên + "Klang!" + nối ngay **Trực Thích** (`1.85×`) với 1 đường đâm nhạt!
     * - **Dạng Lưỡi Hái Parry:** Kẹp góc chữ L hất văng địch lên trời + "Klang!" + xoay `180°` chém ngang (`2.00×`) với 1 đường chém nhạt!
     * - **Đỡ Thường:** Chặn `70%` sát thương cận chiến phía trước & gạt tên (Không hiệu ứng VFX!).
     */
    public static boolean tryParryIncomingDamage(LivingEntity victim, DamageSource source, float incomingAmount) {
        if (Boolean.TRUE.equals(REENTRANT_GUARD_DAMAGE.get())) {
            return false;
        }
        if (!(victim instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        if (incomingAmount <= 0.0F || !player.isAlive() || !isHoldingCrimsonPolearm(player) || source == null) {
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
        PlayerPolearmState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerPolearmState());
        long now = level.getGameTime();
        boolean parryGrace = (now - st.lastParryTick) <= 4L;
        if (!activelyGuarding && !parryGrace) {
            return false;
        }

        Entity direct = source.getDirectEntity();
        Entity root = source.getEntity();
        boolean isArrow = source.is(DamageTypes.ARROW) || source.is(DamageTypes.TRIDENT) || direct instanceof AbstractArrow;
        boolean isMelee = !isArrow && (source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO));
        if (!isArrow && !isMelee) {
            return false;
        }

        Vec3 origin = source.getSourcePosition() != null ? source.getSourcePosition()
                : (direct != null ? direct.position() : (root != null ? root.position() : null));
        double attackForwardDot = 1.0;
        if (origin != null) {
            Vec3 toAtk = origin.subtract(player.position());
            Vec3 flat = new Vec3(toAtk.x, 0.0, toAtk.z);
            if (flat.lengthSqr() > 1e-4) {
                attackForwardDot = flat.normalize().dot(horizontalLook(player));
                if (attackForwardDot < -0.15) {
                    return false;
                }
            }
        }

        ItemStack stack = player.getMainHandItem();
        boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

        if (isArrow) {
            if (direct instanceof AbstractArrow arrow && arrow.isAlive()) {
                Vec3 side = horizontalLook(player).cross(new Vec3(0, 1, 0)).normalize();
                arrow.setDeltaMovement(side.x * 0.9, 0.25, side.z * 0.9);
                arrow.hurtMarked = true;
            }
            level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 1.05F, 1.25F);
            return true;
        }

        boolean perfectParry = parryGrace || (now - st.guardStartTick) <= PARRY_WINDOW_TICKS;
        if (perfectParry) {
            st.lastParryTick = now;
            st.lastSeenTick = now;
            player.stopUsingItem();

            CrimsonPolearmMoveType parryMove = scythe
                    ? CrimsonPolearmMoveType.SCYTHE_PARRY
                    : CrimsonPolearmMoveType.SPEAR_PARRY;
            st.actionLockUntilTick = now + 7L;

            // Tiếng kim loại "Klang!" sắc gọn!
            level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 1.40F, scythe ? 0.95F : 1.18F);
            level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.72F, 1.72F);

            LivingEntity attacker = (direct instanceof LivingEntity le) ? le : (root instanceof LivingEntity rle ? rle : null);
            float counterDmg = getBaseAttackDamage(player) * parryMove.damageMultiplier;
            if (attacker != null && attacker.isAlive() && attacker != player) {
                attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false, false));
                attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 2, false, false, false));
                Vec3 pushDir = attacker.position().subtract(player.position());
                Vec3 flat = new Vec3(pushDir.x, 0.0, pushDir.z);
                flat = (flat.lengthSqr() > 1e-4) ? flat.normalize() : horizontalLook(player);
                if (scythe) {
                    // Parry Lưỡi Hái: kẹp góc chữ L hất văng lên trời + xoay 180° tung nhát chém ngang!
                    attacker.setDeltaMovement(flat.x * 0.45, 0.54, flat.z * 0.45);
                } else {
                    // Parry Thương: hất ngang vũ khí địch sang bên + nối ngay Trực Thích!
                    Vec3 side = new Vec3(-flat.z, 0.0, flat.x);
                    attacker.setDeltaMovement(flat.x * 0.48 + side.x * 0.36, 0.18, flat.z * 0.48 + side.z * 0.36);
                }
                attacker.hurtMarked = true;
                attacker.invulnerableTime = 0;
                attacker.hurt(player.damageSources().playerAttack(player), counterDmg);
                if (scythe) {
                    player.heal(Mth.clamp(counterDmg * 0.10F, 0.5F, 5.0F));
                }
            }

            player.displayClientMessage(Component.literal(scythe
                    ? "§c§l✦ PARRY LƯỠI HÁI! §fKlang! Hất văng & Xoay 180° Phản Trảm!"
                    : "§4§l✦ PARRY THƯƠNG! §fKlang! Gạt đòn & Nối Trực Thích!"), true);

            ModNetworking.sendCrimsonPolearmSyncNearby(level, player.position(), new CrimsonPolearmSyncPayload(
                    CrimsonPolearmSyncPayload.EVENT_PARRY,
                    player.getId(),
                    parryMove.id,
                    scythe,
                    parryMove.baseDisplayTicks,
                    player.getX(),
                    player.getY() + player.getBbHeight() * 0.62,
                    player.getZ(),
                    player.getYRot()));
            return true;
        }

        // Đỡ thường (giữ RMB sau cửa sổ Parry): giảm 70% sát thương, KHÔNG hiệu ứng VFX lòe loẹt!
        // Riêng tư thế cắm thương xuống đất (Dạng Thương) kháng 92% lực đẩy lùi với mọi đòn trong góc 120° phía trước!
        level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.15F);
        float reduced = incomingAmount * 0.30F;
        if (reduced > 0.25F) {
            boolean braceFront = !scythe && attackForwardDot >= SPEAR_GUARD_FRONTAL_MIN_DOT;
            Vec3 velBefore = player.getDeltaMovement();
            REENTRANT_GUARD_DAMAGE.set(Boolean.TRUE);
            try {
                player.hurt(source, reduced);
            } finally {
                REENTRANT_GUARD_DAMAGE.set(Boolean.FALSE);
            }
            if (braceFront) {
                Vec3 velAfter = player.getDeltaMovement();
                Vec3 added = velAfter.subtract(velBefore);
                player.setDeltaMovement(
                        velBefore.x + added.x * SPEAR_GUARD_KNOCKBACK_MULT,
                        velBefore.y + Math.max(0.0, added.y) * SPEAR_GUARD_KNOCKBACK_MULT,
                        velBefore.z + added.z * SPEAR_GUARD_KNOCKBACK_MULT);
                player.hurtMarked = true;
            }
        }
        return true;
    }

    private static void playSwingSound(ServerLevel level, ServerPlayer player, CrimsonPolearmMoveType move) {
        float pitch = switch (move) {
            case SPEAR_1, SPEAR_3 -> 1.32F;
            case SPEAR_2, SPEAR_4 -> 1.12F;
            case SPEAR_5 -> 0.96F;
            case SCYTHE_1, SCYTHE_2, SCYTHE_DASH_THRUST -> 0.78F;
            case SCYTHE_3, SCYTHE_AIR_SLASH, SCYTHE_CROUCH_UPPERCUT -> 0.72F;
            case SCYTHE_4 -> 0.62F;
            default -> 1.0F;
        };
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.82F, pitch);
    }

    private static float getBaseAttackDamage(ServerPlayer player) {
        return Math.max(8.0F, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    private static Vec3 horizontalLook(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        return (flat.lengthSqr() < 1e-4) ? Vec3.directionFromRotation(0.0F, player.getYRot()) : flat.normalize();
    }
}

package com.abyssalrpg.combat;

import com.abyssalrpg.entity.AbstractAbyssalBoss;
import com.abyssalrpg.entity.mythic.AbstractGeoMythicBoss;
import com.abyssalrpg.entity.mythic.CerberusBossEntity;
import com.abyssalrpg.entity.mythic.CinderDragonBossEntity;
import com.abyssalrpg.entity.mythic.CyclopsWardenBossEntity;
import com.abyssalrpg.entity.mythic.FenrirBossEntity;
import com.abyssalrpg.entity.mythic.HydraBossEntity;
import com.abyssalrpg.entity.mythic.JormungandrBossEntity;
import com.abyssalrpg.entity.mythic.LeviathanBossEntity;
import com.abyssalrpg.entity.mythic.NightmareKnightBossEntity;
import com.abyssalrpg.registry.ModEffects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Hệ thống nâng cấp chiến đấu phía server cho Boss (`AbstractAbyssalBoss`):
 * 1. Xuyên 20% Giáp (`0.20F`) trên đòn đánh từ mọi Boss (bao gồm cả Cinder Dragon).
 * 2. Gắn Debuff theo hệ nguyên tố khi Boss đánh trúng người chơi (có cooldown nội bộ 2.0s; trừ Cinder Dragon).
 * (Đã gỡ bỏ hoàn toàn cơ chế spawn sét đánh và triệu hồi quái phụ.)
 */
public final class BossCombatEnhancer {
    public static final float BOSS_ARMOR_PIERCE_FRACTION = 0.20F;
    private static final int DEBUFF_INTERNAL_COOLDOWN_TICKS = 40;

    private static final Map<UUID, Long> LAST_DEBUFF_TICK = new HashMap<>();

    private enum BossArchetype {
        INFERNO(ParticleTypes.FLAME),
        NIGHTMARE_VOID(ParticleTypes.WITCH),
        VENOM_ABYSS(ParticleTypes.ITEM_SLIME),
        OCEAN_ABYSS(ParticleTypes.BUBBLE_POP),
        APEX_TEMPEST(ParticleTypes.ELECTRIC_SPARK);

        final ParticleOptions debuffParticle;

        BossArchetype(ParticleOptions debuffParticle) {
            this.debuffParticle = debuffParticle;
        }

        static BossArchetype of(AbstractAbyssalBoss boss) {
            if (boss instanceof CinderDragonBossEntity || boss instanceof CerberusBossEntity) {
                return INFERNO;
            }
            if (boss instanceof NightmareKnightBossEntity || boss instanceof HydraBossEntity) {
                return NIGHTMARE_VOID;
            }
            if (boss instanceof LeviathanBossEntity) {
                return OCEAN_ABYSS;
            }
            if (boss instanceof JormungandrBossEntity) {
                return VENOM_ABYSS;
            }
            if (boss instanceof FenrirBossEntity || boss instanceof CyclopsWardenBossEntity) {
                return APEX_TEMPEST;
            }
            return NIGHTMARE_VOID;
        }
    }

    private BossCombatEnhancer() {}

    @Nullable
    public static AbstractAbyssalBoss resolveBossAttacker(@Nullable DamageSource source) {
        if (source == null) {
            return null;
        }
        if (source.getEntity() instanceof AbstractAbyssalBoss boss) {
            return boss;
        }
        if (source.getDirectEntity() instanceof AbstractAbyssalBoss boss) {
            return boss;
        }
        if (source.getDirectEntity() instanceof Projectile projectile
                && projectile.getOwner() instanceof AbstractAbyssalBoss boss) {
            return boss;
        }
        return null;
    }

    public static float getBossArmorPierceFraction(@Nullable LivingEntity victim, @Nullable DamageSource source) {
        if (victim == null || victim.level().isClientSide || victim instanceof AbstractAbyssalBoss) {
            return 0.0F;
        }
        AbstractAbyssalBoss boss = resolveBossAttacker(source);
        if (boss == null) {
            return 0.0F;
        }
        float pierce = BOSS_ARMOR_PIERCE_FRACTION;
        // Toái Cốt Phệ / Thần Uy Áp Chế của Fel hoặc Gạt Kiếm Độc Nha của Spirit Hydra
        if (boss instanceof FenrirBossEntity fenrir) {
            pierce = Math.max(pierce, fenrir.getBonusArmorPierceFraction(victim));
        } else if (boss instanceof HydraBossEntity hydra) {
            pierce = Math.max(pierce, hydra.getBonusArmorPierceFraction());
        }
        return pierce;
    }

    public static void onLivingHurtByBoss(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0F || !(victim instanceof Player player) || player.level().isClientSide) {
            return;
        }
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
            return;
        }
        AbstractAbyssalBoss boss = resolveBossAttacker(source);
        if (boss == null || boss instanceof CinderDragonBossEntity) {
            return;
        }

        long now = player.level().getGameTime();
        Long prev = LAST_DEBUFF_TICK.get(player.getUUID());
        if (prev != null && (now - prev) < DEBUFF_INTERNAL_COOLDOWN_TICKS) {
            return;
        }
        LAST_DEBUFF_TICK.put(player.getUUID(), now);

        boolean p2 = isBossPhase2(boss);
        BossArchetype archetype = BossArchetype.of(boss);
        switch (archetype) {
            case INFERNO -> {
                applyDebuff(player, MobEffects.WITHER, p2 ? 90 : 80, p2 ? 1 : 0);
                applyDebuff(player, MobEffects.WEAKNESS, 100, 0);
                if (p2) {
                    applyDebuff(player, MobEffects.MOVEMENT_SLOWDOWN, 55, 0);
                }
            }
            case NIGHTMARE_VOID -> {
                applyDebuff(player, MobEffects.WITHER, 85, 1);
                applyDebuff(player, MobEffects.DARKNESS, p2 ? 75 : 60, 0);
                if (p2) {
                    applyDebuff(player, MobEffects.WEAKNESS, 90, 0);
                } else {
                    applyDebuff(player, MobEffects.DIG_SLOWDOWN, 80, 0);
                }
            }
            case VENOM_ABYSS, OCEAN_ABYSS -> {
                applyDebuff(player, MobEffects.POISON, 90, 1);
                applyDebuff(player, MobEffects.MOVEMENT_SLOWDOWN, 70, 1);
                applyDebuff(player, MobEffects.DIG_SLOWDOWN, 90, 0);
            }
            case APEX_TEMPEST -> {
                applyDebuff(player, ModEffects.BLEEDING, 100, p2 ? 1 : 0);
                applyDebuff(player, MobEffects.WEAKNESS, 90, 0);
                applyDebuff(player, MobEffects.MOVEMENT_SLOWDOWN, 70, 0);
            }
        }

        if (player.level() instanceof ServerLevel sl) {
            sl.sendParticles(archetype.debuffParticle,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    10, 0.45, 0.55, 0.45, 0.04);
        }
    }

    private static void applyDebuff(Player player, Holder<MobEffect> effect, int durationTicks, int amplifier) {
        MobEffectInstance existing = player.getEffect(effect);
        if (existing != null && existing.getAmplifier() > amplifier && existing.getDuration() > 20) {
            return;
        }
        int finalDur = existing != null && existing.getAmplifier() == amplifier
                ? Math.max(existing.getDuration(), durationTicks)
                : durationTicks;
        player.addEffect(new MobEffectInstance(effect, finalDur, amplifier, false, true, true));
    }

    public static void tickBoss(AbstractAbyssalBoss boss) {
        // Đã gỡ bỏ hoàn toàn kỹ năng triệu hồi quái và spawn sét đánh trên mọi boss.
    }

    public static void tickServer(MinecraftServer server) {
        if (server.getTickCount() % 200 == 0 && LAST_DEBUFF_TICK.size() > 128) {
            LAST_DEBUFF_TICK.clear();
        }
    }

    public static void onBossDied(AbstractAbyssalBoss boss) {
        // Không còn trạng thái sét chờ hay quái triệu hồi cần dọn.
    }

    private static boolean isBossPhase2(AbstractAbyssalBoss boss) {
        return boss.getPhase() >= 2
                || (boss instanceof AbstractGeoMythicBoss geo && geo.hasEnteredPhase2());
    }
}

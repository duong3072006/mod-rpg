package com.abyssalrpg.combat;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.api.BossHealthHolder;
import com.abyssalrpg.config.ArmorConfig;
import com.abyssalrpg.item.SpiritHydraArmorItem;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Xử lý Full Set Bonus 4/4 của Bộ Giáp Spirit Hydra phía server:
 * 1. **Hồi Máu II** (`MobEffects.REGENERATION`, amp 1; làm mới chuẩn chu kỳ `120t -> <=25t` giữ đúng nhịp hồi 25t/nửa tim!)
 * 2. **Sức Mạnh I** (`MobEffects.DAMAGE_BOOST`, amp 0)
 * 3. **Tốc Độ I** (`MobEffects.MOVEMENT_SPEED`, amp 0)
 * 4. **Hấp Thụ II** (`MobEffects.ABSORPTION`, amp 1 = +4 tim vàng; giữ ổn định khi còn giáp vàng & tự hồi sau ~8s nếu vỡ!)
 * 5. **Kháng Lửa I** (`MobEffects.FIRE_RESISTANCE`, amp 0)
 * 6. **+8.0 Máu Tối Đa (+4 tim)** qua `AttributeModifier` cố định `abyssalrpg:spirit_hydra_armor_set_health`
 *    (`ADD_VALUE`), không cộng dồn khi relog/đổi world, gỡ ngay khi tháo 1 món + clamp máu an toàn,
 *    và không tác động lên `BossHealthHolder`.
 * (Tuyệt đối không ghi đè các hiệu ứng potion cấp cao hơn đang có trên người chơi.)
 */
public final class SpiritHydraArmorHandler {
    public static final ResourceLocation SET_HEALTH_MODIFIER_ID =
            AbyssalRpgMod.id("spirit_hydra_armor_set_health");

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private SpiritHydraArmorHandler() {}

    public static int countEquippedPieces(LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        int count = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (entity.getItemBySlot(slot).getItem() instanceof SpiritHydraArmorItem) {
                count++;
            }
        }
        return count;
    }

    public static boolean hasFullSet(LivingEntity entity) {
        return countEquippedPieces(entity) >= 4;
    }

    public static void tickServer(MinecraftServer server) {
        ArmorConfig cfg = ArmorConfig.get();
        int interval = Math.max(1, cfg.hydraSetBonusTickInterval);
        boolean applyEffectsThisTick = (server.getTickCount() % interval) == 0;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive()) {
                continue;
            }
            syncMaxHealthModifier(player);
            if (applyEffectsThisTick) {
                applyPeriodicSetEffects(player);
            }
        }
    }

    public static void syncPlayerImmediate(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        syncMaxHealthModifier(entity);
        applyPeriodicSetEffects(entity);
    }

    public static void syncMaxHealthModifier(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide || entity instanceof BossHealthHolder) {
            return;
        }
        AttributeInstance maxHealthAttr = entity.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttr == null) {
            return;
        }

        ArmorConfig cfg = ArmorConfig.get();
        boolean shouldHaveBonus = cfg.hydraEnableSetBonus
                && cfg.hydraSetBonusMaxHealth > 0.0
                && hasFullSet(entity);
        AttributeModifier existing = maxHealthAttr.getModifier(SET_HEALTH_MODIFIER_ID);

        if (shouldHaveBonus) {
            double bonus = cfg.hydraSetBonusMaxHealth;
            if (existing == null) {
                maxHealthAttr.addPermanentModifier(new AttributeModifier(
                        SET_HEALTH_MODIFIER_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
            } else if (Math.abs(existing.amount() - bonus) > 1e-6
                    || existing.operation() != AttributeModifier.Operation.ADD_VALUE) {
                maxHealthAttr.removeModifier(SET_HEALTH_MODIFIER_ID);
                maxHealthAttr.addPermanentModifier(new AttributeModifier(
                        SET_HEALTH_MODIFIER_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
            }
        } else if (existing != null) {
            maxHealthAttr.removeModifier(SET_HEALTH_MODIFIER_ID);
            float newMax = entity.getMaxHealth();
            if (entity.getHealth() > newMax) {
                entity.setHealth(newMax);
            }
        }
    }

    public static void applyPeriodicSetEffects(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        ArmorConfig cfg = ArmorConfig.get();
        if (!cfg.hydraEnableSetBonus || !hasFullSet(entity)) {
            return;
        }

        int duration = Math.max(40, cfg.hydraSetBonusEffectDurationTicks);

        if (cfg.hydraSetBonusFireResistance) {
            refreshAmbientEffect(entity, MobEffects.FIRE_RESISTANCE, duration, 0);
        }
        if (cfg.hydraSetBonusStrength) {
            refreshAmbientEffect(entity, MobEffects.DAMAGE_BOOST, duration, Math.max(0, cfg.hydraSetBonusStrengthAmplifier));
        }
        if (cfg.hydraSetBonusSpeed) {
            refreshAmbientEffect(entity, MobEffects.MOVEMENT_SPEED, duration, Math.max(0, cfg.hydraSetBonusSpeedAmplifier));
        }
        if (cfg.hydraSetBonusRegeneration) {
            int regenAmp = Math.max(0, cfg.hydraSetBonusRegenerationAmplifier);
            MobEffectInstance existingRegen = entity.getEffect(MobEffects.REGENERATION);
            if (existingRegen == null
                    || existingRegen.getAmplifier() < regenAmp
                    || (existingRegen.getAmplifier() == regenAmp && existingRegen.getDuration() <= 25)) {
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, regenAmp, true, false, true));
            }
        }
        if (cfg.hydraSetBonusAbsorption) {
            int absAmp = Math.max(0, cfg.hydraSetBonusAbsorptionAmplifier);
            MobEffectInstance existingAbs = entity.getEffect(MobEffects.ABSORPTION);
            if (existingAbs == null || existingAbs.getAmplifier() < absAmp) {
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, absAmp, true, false, true));
            } else if (existingAbs.getAmplifier() == absAmp
                    && entity.getAbsorptionAmount() > 0.0F
                    && existingAbs.getDuration() < 120) {
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, absAmp, true, false, true));
            }
        }
        if (cfg.hydraSetBonusWaterBreathing) {
            refreshAmbientEffect(entity, MobEffects.WATER_BREATHING, duration, 0);
        }
    }

    private static void refreshAmbientEffect(LivingEntity entity, Holder<MobEffect> effect, int duration, int targetAmp) {
        MobEffectInstance existing = entity.getEffect(effect);
        if (existing == null
                || existing.getAmplifier() < targetAmp
                || (existing.getAmplifier() == targetAmp && existing.getDuration() < duration)) {
            entity.addEffect(new MobEffectInstance(effect, duration, targetAmp, true, false, true));
        }
    }

    /**
     * Móc tùy chọn khi người mặc 4/4 Spirit Hydra Armor đánh trúng mục tiêu phía server
     * (mặc định `hydraSetBonusPoisonSeconds = 0` & `hydraSetBonusSoulFlameSeconds = 0` — tắt sau khi thay thế bộ buff).
     */
    public static void onTargetHurtByAttacker(LivingEntity victim, DamageSource source) {
        if (victim == null || victim.level().isClientSide || !victim.isAlive() || source == null) {
            return;
        }
        ArmorConfig cfg = ArmorConfig.get();
        if (!cfg.hydraEnableSetBonus
                || (cfg.hydraSetBonusPoisonSeconds <= 0 && cfg.hydraSetBonusSoulFlameSeconds <= 0)) {
            return;
        }
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == victim) {
            return;
        }
        if (!hasFullSet(attacker)) {
            return;
        }

        if (cfg.hydraSetBonusPoisonSeconds > 0) {
            int poisonTicks = cfg.hydraSetBonusPoisonSeconds * 20;
            int poisonAmp = Math.max(0, cfg.hydraSetBonusPoisonAmplifier);
            MobEffectInstance existing = victim.getEffect(MobEffects.POISON);
            if (existing == null
                    || existing.getAmplifier() < poisonAmp
                    || (existing.getAmplifier() == poisonAmp && existing.getDuration() < poisonTicks)) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, poisonTicks, poisonAmp, false, true, true));
            }
        }

        if (cfg.hydraSetBonusSoulFlameSeconds > 0) {
            int targetFireTicks = cfg.hydraSetBonusSoulFlameSeconds * 20;
            if (victim.getRemainingFireTicks() < targetFireTicks) {
                victim.igniteForSeconds(cfg.hydraSetBonusSoulFlameSeconds);
            }
            if (victim.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ParticleTypes.SOUL_FIRE_FLAME,
                        victim.getX(),
                        victim.getY() + victim.getBbHeight() * 0.55,
                        victim.getZ(),
                        6,
                        victim.getBbWidth() * 0.35,
                        victim.getBbHeight() * 0.25,
                        victim.getBbWidth() * 0.35,
                        0.03
                );
            }
        }
    }
}

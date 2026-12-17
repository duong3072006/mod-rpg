package com.abyssalrpg.item;

import com.abyssalrpg.entity.vfx.PhoenixFlameEntity;
import com.abyssalrpg.network.ModNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * **Ancient Gem Recurve Bow (`abyssalrpg:ancient_gem_bow`)** — Mythical Crystal-Encrusted Phoenix Flame Bow:
 * - **Normal Shot (`Hold RMB` -> Release):** Full bow-draw pose + Phoenix Flame Wings; fires high-velocity blazing
 *   Solar-Phoenix arrows (`~28-34` damage at full draw, works even without arrows in Survival and NEVER blocked by skill CD!).
 * - **Solar Phoenix Skill (`Shift + Hold RMB` >= 0.5s -> Release):** Full bow-draw pose charging the Solar Phoenix;
 *   on release, unleashes a flying 3D Flame Phoenix (`48` AoE explosion damage, `7.5`b blast, `5`b fire spread + 4s inferno burn, `3.5s` CD).
 * - **Zero-Jitter Compliant:** `allowComponentsUpdateAnimation = false`, static `PlayState.STOP` controller, no item-NBT mutations.
 */
public final class AncientGemBowItem extends BowItem implements GeoItem {
    public static final int PHOENIX_SKILL_COOLDOWN_TICKS = 70; // 3.5 seconds (separate from normal arrow shots!)
    private static final int PHOENIX_MIN_DRAW_TICKS = 10;      // 0.5 seconds bow draw to charge Phoenix
    private static final float PHOENIX_EXPLOSION_DAMAGE = 48.0F;

    private static final ThreadLocal<Float> ACTIVE_DRAW_POWER = ThreadLocal.withInitial(() -> 0.0F);
    private static final Map<UUID, Long> PHOENIX_READY_TICK = new ConcurrentHashMap<>();
    private static final Set<UUID> PHOENIX_CHARGING = ConcurrentHashMap.newKeySet();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public AncientGemBowItem() {
        super(new Item.Properties()
                .rarity(Rarity.EPIC)
                .durability(2400)
                .fireResistant());
    }

    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(this) || !newStack.is(this);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Always allow entering full bow-drawing pose (both normal blazing arrows & Shift-drawn Phoenix skill!)
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                PHOENIX_CHARGING.add(player.getUUID());
            } else {
                PHOENIX_CHARGING.remove(player.getUUID());
            }
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int remainingUseDuration) {
        super.onUseTick(level, livingEntity, stack, remainingUseDuration);
        int used = this.getUseDuration(stack, livingEntity) - remainingUseDuration;
        if (used <= 0) {
            return;
        }
        float draw = Mth.clamp(used / 20.0F, 0.0F, 1.0F);
        boolean chargingPhoenix = (livingEntity instanceof Player p)
                && (p.isShiftKeyDown() || (!level.isClientSide && PHOENIX_CHARGING.contains(p.getUUID())));

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            if (livingEntity instanceof Player p && p.isShiftKeyDown()) {
                PHOENIX_CHARGING.add(p.getUUID());
            }
            if (used == 2) {
                sl.playSound(null, livingEntity.getX(), livingEntity.getEyeY() - 0.15, livingEntity.getZ(),
                        SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.42F, chargingPhoenix ? 1.25F : 1.48F);
            } else if (used == PHOENIX_MIN_DRAW_TICKS && chargingPhoenix && livingEntity instanceof Player p) {
                long now = sl.getGameTime();
                long ready = PHOENIX_READY_TICK.getOrDefault(p.getUUID(), 0L);
                if (now >= ready) {
                    sl.playSound(null, livingEntity.getX(), livingEntity.getEyeY() - 0.15, livingEntity.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.95F, 1.45F);
                    sl.playSound(null, livingEntity.getX(), livingEntity.getEyeY() - 0.15, livingEntity.getZ(),
                            SoundEvents.BLAZE_AMBIENT, SoundSource.PLAYERS, 0.65F, 1.35F);
                    p.displayClientMessage(Component.translatable("message.abyssalrpg.ancient_gem_bow.phoenix_ready")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
                } else {
                    float remainSec = (ready - now) / 20.0F;
                    p.displayClientMessage(Component.translatable("message.abyssalrpg.ancient_gem_bow.phoenix_cooldown",
                                    String.format("%.1f", remainSec))
                            .withStyle(ChatFormatting.RED), true);
                }
            } else if (used == 20 && !chargingPhoenix) {
                sl.playSound(null, livingEntity.getX(), livingEntity.getEyeY() - 0.15, livingEntity.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.55F);
                sl.playSound(null, livingEntity.getX(), livingEntity.getEyeY() - 0.15, livingEntity.getZ(),
                        SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.42F, 1.70F);
            }
            return;
        }

        // Client-side crisp Phoenix embers streaming ONLY while actively drawing the bow!
        if (draw >= 0.12F && (used % 3 == 0 || (chargingPhoenix && used % 2 == 0))) {
            Vec3 look = livingEntity.getLookAngle().normalize();
            Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
            if (right.lengthSqr() < 1.0E-4) {
                right = new Vec3(1.0, 0.0, 0.0);
            } else {
                right = right.normalize();
            }
            Vec3 up = right.cross(look).normalize();

            boolean rightHand = (livingEntity.getUsedItemHand() == InteractionHand.MAIN_HAND);
            double handSide = rightHand ? 0.30 : -0.30;
            Vec3 bowCenter = livingEntity.getEyePosition()
                    .add(look.scale(0.68))
                    .add(right.scale(handSide))
                    .add(up.scale(-0.12));

            double spread = 0.46 + 0.18 * draw;
            Vec3 upperTip = bowCenter.add(up.scale(spread)).add(look.scale(0.08));
            Vec3 lowerTip = bowCenter.add(up.scale(-spread)).add(look.scale(0.08));

            double jitterX = (level.random.nextDouble() - 0.5) * 0.08;
            double jitterY = (level.random.nextDouble() - 0.5) * 0.08;
            double jitterZ = (level.random.nextDouble() - 0.5) * 0.08;

            level.addParticle(chargingPhoenix && used >= PHOENIX_MIN_DRAW_TICKS ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,
                    upperTip.x + jitterX, upperTip.y + jitterY, upperTip.z + jitterZ,
                    look.x * 0.015, 0.02 + 0.015 * draw, look.z * 0.015);
            level.addParticle(chargingPhoenix && used >= PHOENIX_MIN_DRAW_TICKS ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,
                    lowerTip.x - jitterX, lowerTip.y - jitterY, lowerTip.z - jitterZ,
                    look.x * 0.015, 0.01 + 0.012 * draw, look.z * 0.015);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entityLiving, int timeLeft) {
        if (!(entityLiving instanceof Player player)) {
            return;
        }
        int charge = this.getUseDuration(stack, player) - timeLeft;
        boolean wasPhoenixCharge = PHOENIX_CHARGING.remove(player.getUUID()) || player.isShiftKeyDown();

        // 1. [Shift + Giữ Chuột Phải >= 0.5s -> Thả] Unleash Flying Solar Phoenix directly from the drawn bow!
        if (wasPhoenixCharge && charge >= PHOENIX_MIN_DRAW_TICKS) {
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                long now = sl.getGameTime();
                long ready = PHOENIX_READY_TICK.getOrDefault(player.getUUID(), 0L);
                if (now >= ready) {
                    launchSolarPhoenix(sl, player, stack, charge);
                    PHOENIX_READY_TICK.put(player.getUUID(), now + PHOENIX_SKILL_COOLDOWN_TICKS);
                    return;
                } else {
                    float remainSec = (ready - now) / 20.0F;
                    player.displayClientMessage(Component.translatable("message.abyssalrpg.ancient_gem_bow.phoenix_cooldown",
                                    String.format("%.1f", remainSec))
                            .withStyle(ChatFormatting.RED), true);
                    // Fall through to fire a normal blazing arrow so the player's draw is never wasted!
                }
            } else {
                return;
            }
        }

        // 2. Normal Solar-Phoenix Arrow Shot (works both WITH arrows AND conjuring fiery arrow when out of arrows!)
        float power = getPowerForTime(charge);
        if (power < 0.1F) {
            return;
        }

        boolean hasAmmo = !player.getProjectile(stack).isEmpty() || player.hasInfiniteMaterials();
        if (hasAmmo) {
            ACTIVE_DRAW_POWER.set(power);
            try {
                super.releaseUsing(stack, level, player, timeLeft);
            } finally {
                ACTIVE_DRAW_POWER.remove();
            }
        } else {
            // Conjure a blazing Solar-Phoenix energy arrow so normal shooting NEVER fails in Survival without arrows!
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), stack);
                boolean fullCharge = power >= 0.90F;
                arrow.setBaseDamage(arrow.getBaseDamage() + 4.5 + (fullCharge ? 3.0 : 0.0));
                if (power >= 0.35F) {
                    arrow.igniteForSeconds(100.0F);
                }
                if (fullCharge) {
                    arrow.setCritArrow(true);
                }
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, power * 3.0F * 1.16F, 0.75F);
                sl.addFreshEntity(arrow);

                EquipmentSlot slot = (player.getUsedItemHand() == InteractionHand.MAIN_HAND)
                        ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
                stack.hurtAndBreak(1, player, slot);
                sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS,
                        1.0F, 1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F);
                player.awardStat(Stats.ITEM_USED.get(this));
            }
        }

        if (!level.isClientSide && level instanceof ServerLevel sl && power >= 0.65F) {
            Vec3 look = player.getLookAngle().normalize();
            Vec3 muzzle = player.getEyePosition().add(look.scale(0.85));
            boolean fullCharge = power >= 0.90F;
            sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z,
                    fullCharge ? 18 : 9, 0.25, 0.30, 0.25, 0.08);
            if (fullCharge) {
                sl.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                        SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.72F, 1.38F);
            }
        }
    }

    private void launchSolarPhoenix(ServerLevel sl, Player player, ItemStack stack, int chargeTicks) {
        float chargeBonus = Mth.clamp(chargeTicks / 20.0F, 0.65F, 1.0F);
        float finalDamage = PHOENIX_EXPLOSION_DAMAGE * (0.85F + 0.25F * chargeBonus); // ~48 to ~53 damage!

        Vec3 look = player.getLookAngle().normalize();
        Vec3 launchOrigin = player.getEyePosition().add(look.scale(1.4));
        PhoenixFlameEntity.spawn(sl, player, launchOrigin, look, finalDamage);

        // Bow twang + Phoenix screech + blazing launch burst + screen shake
        sl.sendParticles(ParticleTypes.FLAME, launchOrigin.x, launchOrigin.y, launchOrigin.z,
                32, 0.45, 0.45, 0.45, 0.15);
        sl.sendParticles(ParticleTypes.SMALL_FLAME, launchOrigin.x, launchOrigin.y, launchOrigin.z,
                20, 0.55, 0.55, 0.55, 0.10);
        sl.playSound(null, launchOrigin.x, launchOrigin.y, launchOrigin.z,
                SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.15F, 0.85F);
        sl.playSound(null, launchOrigin.x, launchOrigin.y, launchOrigin.z,
                SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.78F, 1.72F);
        sl.playSound(null, launchOrigin.x, launchOrigin.y, launchOrigin.z,
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.25F, 1.15F);
        sl.playSound(null, launchOrigin.x, launchOrigin.y, launchOrigin.z,
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.95F, 1.32F);
        ModNetworking.sendShakeNearby(sl, player.position(), 18.0, 0.55F, 8);

        if (!player.getAbilities().instabuild) {
            EquipmentSlot slot = (player.getUsedItemHand() == InteractionHand.MAIN_HAND)
                    ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            stack.hurtAndBreak(2, player, slot);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        player.displayClientMessage(Component.translatable("message.abyssalrpg.ancient_gem_bow.phoenix_cast")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit) {
        Projectile projectile = super.createProjectile(level, shooter, weapon, ammo, isCrit);
        float power = ACTIVE_DRAW_POWER.get();
        if (projectile instanceof AbstractArrow arrow) {
            boolean fullCharge = power >= 0.90F;
            arrow.setBaseDamage(arrow.getBaseDamage() + 4.5 + (fullCharge ? 3.0 : 0.0));
            if (power >= 0.35F) {
                arrow.igniteForSeconds(100.0F);
            }
            if (fullCharge) {
                arrow.setCritArrow(true);
            }
        }
        return projectile;
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index,
                                   float velocity, float inaccuracy, float angle, @Nullable LivingEntity target) {
        // High-velocity ancient recurve launch (+16% arrow speed, tighter accuracy!)
        super.shootProjectile(shooter, projectile, index, velocity * 1.16F, inaccuracy * 0.75F, angle, target);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.abyssalrpg.ancient_gem_bow.subtitle")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.ancient_gem_bow.draw")
                .withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.ancient_gem_bow.release")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.ancient_gem_bow.skill")
                .withStyle(ChatFormatting.RED));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

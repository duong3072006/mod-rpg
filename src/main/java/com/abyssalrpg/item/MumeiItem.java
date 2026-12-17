package com.abyssalrpg.item;

import com.abyssalrpg.entity.vfx.EnergySlashEntity;
import com.abyssalrpg.entity.vfx.LaserBeamEntity;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.abyssalrpg.network.ModNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * **Mumei (`abyssalrpg:mumei`)** — Legendary Oversized Nodachi dropped by Wezaemon the Tombguard.
 * - Zero-Jitter compliant (`allowComponentsUpdateAnimation = false`, static `PlayState.STOP` controller).
 * - `[RMB]` **Seiten:** Fast horizontal wind crescent slash (`3.5s` CD).
 * - `[Shift + RMB]` **Tensei (Sky Clear):** Massive 16-block vertical sky-splitting slash beam (`12.0s` CD).
 */
public final class MumeiItem extends SwordItem implements GeoItem {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public MumeiItem() {
        super(Tiers.NETHERITE, new Item.Properties()
                .rarity(Rarity.EPIC)
                .durability(2800)
                .fireResistant()
                .attributes(ItemAttributeModifiers.builder()
                        .add(Attributes.ATTACK_DAMAGE,
                                new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 15.0, AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .add(Attributes.ATTACK_SPEED,
                                new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.0, AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .add(Attributes.ENTITY_INTERACTION_RANGE,
                                new AttributeModifier(com.abyssalrpg.AbyssalRpgMod.id("mumei_reach"), 1.5, AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .build()));
    }

    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(this) || !newStack.is(this);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 look = player.getLookAngle().normalize();
            Vec3 start = player.getEyePosition().add(look.scale(1.1));
            float atk = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (player.isShiftKeyDown()) {
                // TENSEI (Sky Clear) — 16-block vertical sky-splitting slash beam!
                Vec3 end = start.add(look.scale(16.0));
                LaserBeamEntity.spawn(sl, player, start, end, 0.95F, 0xD8FFFF, 22, atk * 2.1F, false);
                EnergySlashEntity.spawn(sl, player, start, look, 1.75F, 8.2F, 90.0F, 0x88F7FF, atk * 1.6F, false);
                ShockwaveRingEntity.spawn(sl, player.position().add(0.0, 0.2, 0.0), 8.0F, 0x88F7FF, 18);
                for (int i = 1; i <= 16; i++) {
                    Vec3 p = start.add(look.scale(i));
                    sl.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 1.5, p.z, 4, 0.2, 2.8, 0.2, 0.04);
                }
                sl.playSound(null, player.getX(), player.getY() + 1.5, player.getZ(),
                        SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.4F, 1.05F);
                ModNetworking.sendShakeNearby(sl, player.position(), 24.0, 1.0F, 14);
                player.getCooldowns().addCooldown(this, 240);
                player.displayClientMessage(Component.literal("§b§l⚔ TENSEI — SKY CLEAR!"), true);
            } else {
                // SEITEN — fast horizontal wind crescent slash
                EnergySlashEntity.spawn(sl, player, start, look, 1.65F, 5.4F, 6.0F, 0x88F7FF, atk * 1.15F, false);
                sl.playSound(null, player.getX(), player.getY() + 1.5, player.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.25F, 1.35F);
                player.getCooldowns().addCooldown(this, 70);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.abyssalrpg.mumei.subtitle").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.mumei.seiten").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.mumei.tensei").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "mumei_ctrl", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

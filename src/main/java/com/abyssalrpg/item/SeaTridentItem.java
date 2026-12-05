package com.abyssalrpg.item;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * **Hải Thần Đinh Ba (`abyssalrpg:sea_trident` — Triệu Hồi Đinh Ba Phép & Sóng Thần)**:
 * - **Pose Đứng & Lồng Đèn:** Đứng vác đinh ba qua vai kiểu Lưỡi Hái, tay trái cầm Lồng Đèn Biển (`0.65F` 3P / `0.44F` 1P) hoặc item phụ tự nhiên.
 * - **Chuột Trái (`LMB`, Auto-Aim `15b`):** Chuỗi 5 đòn Triệu Hồi Đinh Ba Phép qua vòng phép Fairy Tail + 4 combo mở rộng (`Sprint+LMB`, `Shift+W`, `Shift+S`, `!onGround`).
 * - **Chuột Phải (`RMB`, hồi `7.0s`):** **Triệu Hồi Sóng Thần (`Tidal Wave`)** — Quét vòng xoáy 360° quanh thân + tường Sóng Thần 3D cuộn ống lao đi 22 block (hất tung, Làm Chậm II & Suy Yếu).
 * - **Phím Kỹ Năng (`[R]`, hồi `9.0s`):** **Thập Thương Thần Phạt (`Deca-Trident Barrage`)** — Khóa 18b, vòng phép lớn `0.4 -> 2.8` + 10 bản sao đinh ba xuyên thấu.
 */
public final class SeaTridentItem extends Item implements GeoItem {
    public static final double ATTACK_DAMAGE = 34.0;
    public static final double ATTACK_SPEED = 2.0;
    public static final double BONUS_REACH = 1.2; // 3.0 + 1.2 = 4.2 blocks
    public static final int MAX_DURABILITY = 2400;

    public static final String TAG_SKILL_CD_UNTIL = "SeaSkillCdUntil";
    public static final String TAG_WAVE_CD_UNTIL = "SeaWaveCdUntil";

    private static final ResourceLocation REACH_MOD_ID = AbyssalRpgMod.id("sea_trident_reach");

    public static Supplier<String> clientSkillKeyName = () -> "R";
    public static Supplier<String> clientWhirlpoolKeyName = () -> "R";
    public static BooleanSupplier clientIsOffhandOccupied = () -> false;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @SuppressWarnings("this-escape")
    public SeaTridentItem() {
        super(new Properties()
                .stacksTo(1)
                .durability(MAX_DURABILITY)
                .rarity(Rarity.EPIC)
                .fireResistant()
                .attributes(createAttributes())
                .component(DataComponents.TOOL, createToolProperties()));
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public static ItemAttributeModifiers createAttributes() {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, ATTACK_DAMAGE - 1.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                )
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, ATTACK_SPEED - 4.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                )
                .add(
                        Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(REACH_MOD_ID, BONUS_REACH, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                )
                .build();
    }

    private static Tool createToolProperties() {
        return new Tool(
                List.of(
                        Tool.Rule.minesAndDrops(List.of(Blocks.COBWEB), 15.0F),
                        Tool.Rule.overrideSpeed(BlockTags.SWORD_EFFICIENT, 1.5F)),
                1.0F,
                2);
    }

    public static long getSkillCooldownUntil(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.copyTag().getLong(TAG_SKILL_CD_UNTIL) : 0L;
    }

    public static void setSkillCooldownUntil(ItemStack stack, long tick) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putLong(TAG_SKILL_CD_UNTIL, tick);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static long getWaveCooldownUntil(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.copyTag().getLong(TAG_WAVE_CD_UNTIL) : 0L;
    }

    public static void setWaveCooldownUntil(ItemStack stack, long tick) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putLong(TAG_WAVE_CD_UNTIL, tick);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (SeaWeaponsCombatHandler.isPlayerCastingSkill(player)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            boolean triggered = SeaWeaponsCombatHandler.tryCastTidalWave(sp, sl, stack);
            return triggered ? InteractionResultHolder.success(stack) : InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
    }

    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack originalStack, ItemStack updatedStack) {
        return !(originalStack.is(this) && updatedStack.is(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String keyR = clientWhirlpoolKeyName != null ? clientWhirlpoolKeyName.get()
                : (clientSkillKeyName != null ? clientSkillKeyName.get() : "R");
        boolean oneHanded = false;
        try {
            oneHanded = clientIsOffhandOccupied != null && clientIsOffhandOccupied.getAsBoolean();
        } catch (Throwable ignored) {
        }
        tooltip.add(Component.translatable(oneHanded
                        ? "tooltip.abyssalrpg.sea_trident.stance_1h"
                        : "tooltip.abyssalrpg.sea_trident.stance_2h")
                .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.sea_trident.combo")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.sea_trident.lantern_wave")
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.sea_trident.skill", keyR)
                .withStyle(ChatFormatting.BLUE));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "sea_weapons_static", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

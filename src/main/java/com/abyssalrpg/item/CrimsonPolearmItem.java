package com.abyssalrpg.item;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.registry.ModEnchantments;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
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
import java.util.function.Supplier;

/**
 * **Crimson Moon's Semblance (`abyssalrpg:crimson_polearm`)**:
 * - **Dạng 1 — Thương Quý Tộc (`SPEAR FORM`):** Combo 5 nhịp, Skill *Xuyên Phá Huyết Nguyệt* (`[G]`/`Mouse4`), Đỡ dựng thẳng & Parry (`[RMB]`).
 * - **Dạng 2 — Lưỡi Hái Xích Nguyệt (`SCYTHE FORM` — đổi bằng `[R]`):** Combo 6 nhịp, Skill *Ách Nguyệt Thăng Thiên* (`[G]`/`Mouse4`), Đỡ chéo 45° & Parry (`[RMB]`).
 * - Chuẩn 0% Rung Vũ Khí: `allowComponentsUpdateAnimation = false`, `UseAnim.NONE`, static GeckoLib controller (`PlayState.STOP`).
 */
public final class CrimsonPolearmItem extends Item implements GeoItem {
    public static final double SPEAR_DAMAGE = 28.0;
    public static final double SCYTHE_DAMAGE = 38.0;
    public static final double SPEAR_ATTACK_SPEED = 2.2;
    public static final double SCYTHE_ATTACK_SPEED = 1.9;
    public static final double SPEAR_BONUS_REACH = 1.25;
    public static final double SCYTHE_BONUS_REACH = 1.75;
    public static final int NETHERITE_DURABILITY = 2031;

    public static Supplier<String> clientTransformKeyName = () -> "R";
    public static Supplier<String> clientSkillKeyName = () -> "G";

    private static final ResourceLocation REACH_MODIFIER_ID = AbyssalRpgMod.id("crimson_polearm_reach");
    private static final String TAG_SCYTHE_FORM = "CrimsonScytheForm";
    private static final String TAG_TRANSFORM_CD_UNTIL = "CrimsonTransformCdUntil";

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @SuppressWarnings("this-escape")
    public CrimsonPolearmItem() {
        super(new Item.Properties()
                .durability(NETHERITE_DURABILITY)
                .rarity(Rarity.EPIC)
                .fireResistant()
                .attributes(createAttributeModifiers(false))
                .component(DataComponents.TOOL, createToolProperties()));
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public static ItemAttributeModifiers createAttributeModifiers(boolean scythe) {
        double dmg = scythe ? SCYTHE_DAMAGE : SPEAR_DAMAGE;
        double spd = scythe ? SCYTHE_ATTACK_SPEED : SPEAR_ATTACK_SPEED;
        double reach = scythe ? SCYTHE_BONUS_REACH : SPEAR_BONUS_REACH;
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, dmg - 1.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, spd - 4.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(REACH_MODIFIER_ID, reach, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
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

    @SuppressWarnings("deprecation")
    public static boolean isScytheForm(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.getUnsafe().getBoolean(TAG_SCYTHE_FORM);
    }

    public static void setScytheForm(ItemStack stack, boolean scythe) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        boolean was = isScytheForm(stack);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(TAG_SCYTHE_FORM, scythe));
        if (was != scythe) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, createAttributeModifiers(scythe));
        }
    }

    public static long getTransformCooldownUntil(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0L;
        }
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.copyTag().getLong(TAG_TRANSFORM_CD_UNTIL) : 0L;
    }

    public static void setTransformCooldownUntil(ItemStack stack, long untilTick) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(TAG_TRANSFORM_CD_UNTIL, untilTick));
    }

    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(ModItems.CRIMSON_POLEARM) || !newStack.is(ModItems.CRIMSON_POLEARM);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isScytheForm(stack) || super.isFoil(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isScytheForm(stack)) {
            return Component.translatable("item.abyssalrpg.crimson_polearm.scythe")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        }
        return Component.translatable("item.abyssalrpg.crimson_polearm")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    /**
     * Giữ `[Chuột Phải]` để vào tư thế **Đỡ Đòn & Parry** (Dạng Thương: dựng thẳng trước mặt; Dạng Lưỡi Hái: dựng chéo 45°)!
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (!CrimsonPolearmCombatHandler.onStartGuard(sp)) {
                return InteractionResultHolder.pass(stack);
            }
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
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
    public int getEnchantmentValue() {
        return 20;
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(Items.NETHERITE_INGOT) || repair.is(ModEnchantments.DUAL_KNIFE_REPAIR_ITEMS)
                || super.isValidRepairItem(toRepair, repair);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        boolean scythe = isScytheForm(stack);
        String transformKey = clientTransformKeyName.get();
        String skillKey = clientSkillKeyName.get();
        if (scythe) {
            tooltip.add(Component.translatable("tooltip.abyssalrpg.crimson_polearm.mode_scythe")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.crimson_polearm.scythe_perk")
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("tooltip.abyssalrpg.crimson_polearm.mode_spear")
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.crimson_polearm.spear_perk")
                    .withStyle(ChatFormatting.WHITE));
        }
        tooltip.add(Component.translatable("tooltip.abyssalrpg.crimson_polearm.controls", transformKey, skillKey)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "static_controller", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

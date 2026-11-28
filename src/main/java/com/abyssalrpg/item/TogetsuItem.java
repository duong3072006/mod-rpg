package com.abyssalrpg.item;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.TogetsuCombatHandler;
import com.abyssalrpg.registry.ModEnchantments;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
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
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Supplier;

/**
 * **Togetsu (兎月 — Dạng Song Kiếm Sunraku & Dạng Hợp Thể Song Nguyệt · Twin Moon)**:
 * - **Phần I — Dạng Song Kiếm (`32.0` dame, tốc đánh `4.0` = `0.25s/hit`, buff `Speed II`, độ bền `2031`):**
 *   + Dáng chiến đấu Sunraku khom trọng tâm thấp, tay phải cầm thuận — tay trái cầm ngược.
 *   + Chuỗi đánh thường 5 hit siêu tốc: Right Diagonal → Left Reverse Uppercut → 360° Twin Cross → Rapid Double Thrust → Jumping X-Scissor Finisher.
 * - **Chuyển Dạng Tự Do (`[R]` hoặc `[Shift + Chuột Phải]`, tay phụ trống):**
 *   + Animation ghép/tách chuôi kiếm mượt (`0.50s` / `0.40s`), không yêu cầu nạp thanh năng lượng và không giới hạn thời gian.
 * - **Phần II — Dạng Hợp Thể Song Nguyệt (`48.0` dame, tốc đánh `2.86` = `0.35s/hit`, buff `Strength II`, `+1.5` tầm đánh):**
 *   + Chuỗi 4 hit đại đao xoay ly tâm: Front Crescent Sweep → Reverse Tail Whip → 720° Propeller Whirlwind (4 hit) → Flipping Crescent Moon Slam.
 *   + Tuyệt kỹ **`[Chuột Phải]`** hoặc phím Kỹ Năng: **Nguyệt Luân Xoáy Bão (`Crescent Vortex` — `1.60s`, hồi `7s`)** — Lá chắn cánh quạt phản đạn (`0.5s`) → Bứt tốc khoan lốc xoáy (`3.5` block) → Xoay `180°` phóng 2 luồng kiếm khí Trăng Khuyết chữ X!
 */
public final class TogetsuItem extends Item implements GeoItem {
    public static final double DUAL_DAMAGE = 32.0;
    public static final double FUSED_DAMAGE = 48.0;
    public static final double DUAL_ATTACK_SPEED = 4.0;      // 20 / 4.0 = 5 ticks (0.25s/hit — max AGI!)
    public static final double FUSED_ATTACK_SPEED = 2.8571;  // 20 / 2.8571 = 7 ticks (0.35s/hit)
    public static final double FUSED_BONUS_REACH = 1.5;      // 3.0 -> 4.5 blocks
    public static final int NETHERITE_DURABILITY = 2031;

    public static Supplier<String> clientSkillKeyName = () -> "Button 4";
    public static Supplier<String> clientFuseKeyName = () -> "R";
    public static Supplier<String> clientColorKeyName = () -> "C";

    private static final ResourceLocation REACH_MODIFIER_ID = AbyssalRpgMod.id("togetsu_fused_reach");

    private static final String TAG_FUSED = "isMerged";
    private static final String TAG_FUSED_LEGACY = "TogetsuFused";
    private static final String TAG_VORTEX_CD_UNTIL = "TogetsuVortexCdUntil";
    private static final String TAG_GLOW_STYLE = "TogetsuGlowStyle";
    private static final String TAG_GLOW_PRIMARY = "TogetsuGlowPrimary";
    private static final String TAG_GLOW_SECONDARY = "TogetsuGlowSecondary";

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("togetsu.idle");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @SuppressWarnings("this-escape")
    public TogetsuItem() {
        super(new Item.Properties()
                .durability(NETHERITE_DURABILITY)
                .rarity(Rarity.EPIC)
                .fireResistant()
                .attributes(createAttributeModifiers(false))
                .component(DataComponents.TOOL, createToolProperties()));
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public static ItemAttributeModifiers createAttributeModifiers(boolean fused) {
        double dmg = fused ? FUSED_DAMAGE : DUAL_DAMAGE;
        double spd = fused ? FUSED_ATTACK_SPEED : DUAL_ATTACK_SPEED;
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, dmg - 1.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, spd - 4.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND);
        if (fused) {
            builder.add(
                    Attributes.ENTITY_INTERACTION_RANGE,
                    new AttributeModifier(REACH_MODIFIER_ID, FUSED_BONUS_REACH, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        return builder.build();
    }

    private static Tool createToolProperties() {
        return new Tool(
                List.of(
                        Tool.Rule.minesAndDrops(List.of(Blocks.COBWEB), 15.0F),
                        Tool.Rule.overrideSpeed(BlockTags.SWORD_EFFICIENT, 1.5F)),
                1.0F,
                2);
    }

    // --- State Helpers trên ItemStack ---

    public static boolean isFused(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        return tag.contains(TAG_FUSED) ? tag.getBoolean(TAG_FUSED) : tag.getBoolean(TAG_FUSED_LEGACY);
    }

    public static void setFusionState(ItemStack stack, boolean fused) {
        if (stack == null || stack.isEmpty()) return;
        boolean wasFused = isFused(stack);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(TAG_FUSED, fused);
            stripLegacyTags(tag);
        });
        if (wasFused != fused) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, createAttributeModifiers(fused));
        }
    }

    private static void stripLegacyTags(CompoundTag tag) {
        tag.remove(TAG_FUSED_LEGACY);
        tag.remove("fusion_charge");
        tag.remove("TogetsuGauge");
        tag.remove("fusion_end_tick");
        tag.remove("TogetsuWaxingEmpowered");
        tag.remove("TogetsuWaxingBonus");
        tag.remove("TogetsuTransformCdUntil");
    }

    public static void ensureAttributesUpToDate(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd != null) {
            CompoundTag raw = cd.copyTag();
            if (raw.contains("fusion_charge") || raw.contains("TogetsuGauge")
                    || raw.contains("fusion_end_tick") || raw.contains("TogetsuWaxingEmpowered")
                    || raw.contains("TogetsuWaxingBonus") || raw.contains("TogetsuTransformCdUntil")) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, TogetsuItem::stripLegacyTags);
            }
        }
        boolean fused = isFused(stack);
        ItemAttributeModifiers mods = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        double expectedSpdMod = (fused ? FUSED_ATTACK_SPEED : DUAL_ATTACK_SPEED) - 4.0;
        if (mods != null) {
            for (ItemAttributeModifiers.Entry entry : mods.modifiers()) {
                if (entry.attribute().equals(Attributes.ATTACK_SPEED)
                        && entry.modifier().id().equals(Item.BASE_ATTACK_SPEED_ID)) {
                    if (Math.abs(entry.modifier().amount() - expectedSpdMod) > 1e-4) {
                        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, createAttributeModifiers(fused));
                    }
                    return;
                }
            }
        }
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, createAttributeModifiers(fused));
    }

    public static void setVortexCooldownUntil(ItemStack stack, long untilGameTime) {
        if (stack == null || stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(TAG_VORTEX_CD_UNTIL, untilGameTime));
    }

    public static int getVortexCooldownRemainingTicks(ItemStack stack, long nowGameTime) {
        if (stack == null || stack.isEmpty()) return 0;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return 0;
        long diff = cd.copyTag().getLong(TAG_VORTEX_CD_UNTIL) - nowGameTime;
        if (diff <= 0L || diff > TogetsuCombatHandler.VORTEX_COOLDOWN_TICKS + TogetsuCombatHandler.VORTEX_DURATION_TICKS + 40L) {
            return 0;
        }
        return (int) diff;
    }

    // --- Màu Điểm Sáng 3D ---

    public static TogetsuGlowStyle getGlowStyle(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return TogetsuGlowStyle.YIN_YANG;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return TogetsuGlowStyle.YIN_YANG;
        CompoundTag tag = cd.copyTag();
        if (!tag.contains(TAG_GLOW_STYLE)) {
            return TogetsuGlowStyle.YIN_YANG;
        }
        return TogetsuGlowStyle.byId(tag.getByte(TAG_GLOW_STYLE));
    }

    public static int getCustomPrimaryRgb(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return TogetsuGlowStyle.YIN_YANG.defaultPrimaryRgb;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return TogetsuGlowStyle.YIN_YANG.defaultPrimaryRgb;
        CompoundTag tag = cd.copyTag();
        return tag.contains(TAG_GLOW_PRIMARY) ? (tag.getInt(TAG_GLOW_PRIMARY) & 0xFFFFFF) : getGlowStyle(stack).defaultPrimaryRgb;
    }

    public static int getCustomSecondaryRgb(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return TogetsuGlowStyle.YIN_YANG.defaultSecondaryRgb;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return TogetsuGlowStyle.YIN_YANG.defaultSecondaryRgb;
        CompoundTag tag = cd.copyTag();
        return tag.contains(TAG_GLOW_SECONDARY) ? (tag.getInt(TAG_GLOW_SECONDARY) & 0xFFFFFF) : getGlowStyle(stack).defaultSecondaryRgb;
    }

    public static void setGlowColor(ItemStack stack, TogetsuGlowStyle style, int primaryRgb, int secondaryRgb) {
        if (stack == null || stack.isEmpty()) return;
        TogetsuGlowStyle safe = style != null ? style : TogetsuGlowStyle.YIN_YANG;
        int pri = (safe == TogetsuGlowStyle.CUSTOM ? primaryRgb : safe.defaultPrimaryRgb) & 0xFFFFFF;
        int sec = (safe == TogetsuGlowStyle.CUSTOM ? secondaryRgb : safe.defaultSecondaryRgb) & 0xFFFFFF;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putByte(TAG_GLOW_STYLE, safe.id);
            tag.putInt(TAG_GLOW_PRIMARY, pri);
            tag.putInt(TAG_GLOW_SECONDARY, sec);
        });
    }

    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(ModItems.TOGETSU)
                || !newStack.is(ModItems.TOGETSU)
                || isFused(oldStack) != isFused(newStack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return super.isFoil(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isFused(stack)) {
            return Component.translatable("item.abyssalrpg.togetsu.fused").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
        }
        return Component.translatable("item.abyssalrpg.togetsu").withStyle(ChatFormatting.WHITE);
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
     * Chuột Phải cho **Togetsu**:
     * - **`Shift + Chuột Phải`**: Chuyển dạng Song Kiếm ↔ Hợp Thể Song Nguyệt tự do (giống phím `[R]`, chỉ cần trống tay phụ).
     * - **`Chuột Phải` (ở Dạng Song Kiếm)**: Giữ để vào **5 Thế Đỡ Song Kiếm** (Đỡ Chữ Thập / Đỡ Tonfa Ngược / Gạt Đòn Hai Nhịp / Đỡ Trượt Xoay Người / Đỡ Trên Không)!
     * - **`Chuột Phải` (ở Dạng Hợp Thể Song Nguyệt)**: Thi triển tuyệt kỹ **Nguyệt Luân Xoáy Bão (`Crescent Vortex`)**!
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                TogetsuCombatHandler.handleToggleFuse(sp);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (isFused(stack)) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                TogetsuCombatHandler.tryCastCrescentVortex(sp, stack);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (!player.getOffhandItem().isEmpty()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            TogetsuCombatHandler.onStartDualGuard(sp);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeCharged) {
        if (!level.isClientSide && entity instanceof ServerPlayer sp) {
            TogetsuCombatHandler.onReleaseDualGuard(sp);
        }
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
        return 18;
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(Items.NETHERITE_INGOT) || repair.is(ModEnchantments.DUAL_KNIFE_REPAIR_ITEMS) || super.isValidRepairItem(toRepair, repair);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        boolean fused = isFused(stack);
        String skillKey = clientSkillKeyName.get();
        String fuseKey = clientFuseKeyName.get();
        String colorKey = clientColorKeyName.get();
        if (fused) {
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.mode_fused")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.fused_combo")
                    .withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.fused_extended")
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.reach_sweep")
                    .withStyle(ChatFormatting.WHITE));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.vortex", skillKey)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.unfuse_hint", fuseKey)
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.mode_dual")
                    .withStyle(ChatFormatting.WHITE));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.dual_controls")
                    .withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.dual_extended")
                    .withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.dual_guard")
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.fuse_hint", fuseKey)
                    .withStyle(ChatFormatting.GOLD));
        }
        TogetsuGlowStyle glowStyle = getGlowStyle(stack);
        int priRgb = glowStyle.resolvePrimaryRgb(getCustomPrimaryRgb(stack), 0.0F);
        int secRgb = glowStyle.resolveSecondaryRgb(getCustomSecondaryRgb(stack), 0.0F);
        tooltip.add(Component.translatable("tooltip.abyssalrpg.togetsu.glow_style",
                        Component.literal("◆").withStyle(s -> s.withColor(priRgb)),
                        Component.literal("◆").withStyle(s -> s.withColor(secRgb)),
                        Component.translatable(glowStyle.translationKey()).withStyle(s -> s.withColor(priRgb)),
                        colorKey)
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle_controller", 2, state -> state.setAndContinue(ANIM_IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

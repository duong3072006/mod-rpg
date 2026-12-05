package com.abyssalrpg.item;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.NightSkyCombatHandler;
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
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * **Night-Sky Blade (`abyssalrpg:night_sky_blade`)** — Kiếm Đen Cổ Thụ Gigas
 * Cedar (1:1 Insomnia.blend GLB):
 * - Dùng GeckoLib 4.8.3 `GeoItem` + `AutoGlowingGeoLayer` đọc
 * `night_sky_blade_glowmask.png` cho `starlight_core` & `starlight_aura`.
 * - Đăng ký đầy đủ toàn bộ 14 clip (`idle`, `sprint`, `airborne`, `sneak`,
 * `attack_1`..`attack_5`, `air_slash`,
 * `dash_thrust`, `crouch_uppercut`, `weapon_art_1`, `weapon_art_2`) với khóa
 * `root = [0,0,0]` chuẩn 0% rung (`AGENTS.md`).
 */
public final class NightSkyBladeItem extends Item implements GeoItem {
    public static final double ATTACK_DAMAGE = 32.0;
    public static final double ATTACK_SPEED = 2.4;
    public static final double BONUS_REACH = 0.75;
    public static final int MAX_DURABILITY = 2400;

    private static final ResourceLocation REACH_MOD_ID = AbyssalRpgMod.id("night_sky_blade_reach");
    private static final String TAG_ART1_CD_UNTIL = "NightSkyArt1CdUntil";
    private static final String TAG_ART2_CD_UNTIL = "NightSkyArt2CdUntil";
    private static final String TAG_SHEATHED = "NightSkySheathed";

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.night_sky_blade.idle");
    private static final RawAnimation ANIM_SPRINT = RawAnimation.begin().thenLoop("animation.night_sky_blade.sprint");
    private static final RawAnimation ANIM_AIRBORNE = RawAnimation.begin()
            .thenLoop("animation.night_sky_blade.airborne");
    private static final RawAnimation ANIM_SNEAK = RawAnimation.begin().thenLoop("animation.night_sky_blade.sneak");
    private static final RawAnimation ANIM_ATTACK_1 = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.attack_1");
    private static final RawAnimation ANIM_ATTACK_2 = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.attack_2");
    private static final RawAnimation ANIM_ATTACK_3 = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.attack_3");
    private static final RawAnimation ANIM_ATTACK_4 = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.attack_4");
    private static final RawAnimation ANIM_ATTACK_5 = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.attack_5");
    private static final RawAnimation ANIM_AIR_SLASH = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.air_slash");
    private static final RawAnimation ANIM_DASH_THRUST = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.dash_thrust");
    private static final RawAnimation ANIM_CROUCH_UPPERCUT = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.crouch_uppercut");
    private static final RawAnimation ANIM_WEAPON_ART_1 = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.weapon_art_1");
    private static final RawAnimation ANIM_WEAPON_ART_2 = RawAnimation.begin()
            .thenPlay("animation.night_sky_blade.weapon_art_2");

    public static Supplier<String> clientArt2KeyName = () -> "R";
    public static Supplier<String> clientSheathKeyName = () -> "G";
    public static Function<ItemStack, String> clientClipResolver = stack -> "idle";
    public static java.util.function.BooleanSupplier clientCastLockCheck = () -> false;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @SuppressWarnings("this-escape")
    public NightSkyBladeItem() {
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
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, ATTACK_DAMAGE - 1.0,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, ATTACK_SPEED - 4.0,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(REACH_MOD_ID, BONUS_REACH, AttributeModifier.Operation.ADD_VALUE),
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
    public static long getArt1CooldownUntil(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.getUnsafe().getLong(TAG_ART1_CD_UNTIL) : 0L;
    }

    public static void setArt1CooldownUntil(ItemStack stack, long tick) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putLong(TAG_ART1_CD_UNTIL, tick);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @SuppressWarnings("deprecation")
    public static long getArt2CooldownUntil(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.getUnsafe().getLong(TAG_ART2_CD_UNTIL) : 0L;
    }

    public static void setArt2CooldownUntil(ItemStack stack, long tick) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putLong(TAG_ART2_CD_UNTIL, tick);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @SuppressWarnings("deprecation")
    public static boolean isSheathed(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.getUnsafe().getBoolean(TAG_SHEATHED);
    }

    public static void setSheathed(ItemStack stack, boolean sheathed) {
        if (stack.isEmpty()) {
            return;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains(TAG_SHEATHED) && tag.getBoolean(TAG_SHEATHED) == sheathed) {
            return;
        }
        tag.putBoolean(TAG_SHEATHED, sheathed);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack,
            ItemStack newStack) {
        return !oldStack.is(ModItems.NIGHT_SKY_BLADE) || !newStack.is(ModItems.NIGHT_SKY_BLADE);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.abyssalrpg.night_sky_blade")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        // Global Cast Lock: chặn hoàn toàn đỡ đòn hoặc bấm skill chồng khi đang thi triển chiêu!
        if (!level.isClientSide && player instanceof ServerPlayer sp
                && com.abyssalrpg.combat.KiritoDualBladesHandler.isCastLocked(sp, level.getGameTime())) {
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide && clientCastLockCheck.getAsBoolean()) {
            return InteractionResultHolder.fail(stack);
        }
        // Shift + RMB: tung ngay Skill 1 (Đơn kiếm: Vorpal Strike | Song kiếm: Double Circular)
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && player instanceof ServerPlayer sp && level instanceof net.minecraft.server.level.ServerLevel sl) {
                NightSkyCombatHandler.tryCastWeaponArt(sp, sl, stack, 1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        // Giữ RMB = Đỡ Kiếm & Perfect Parry (5 ticks); nhấp nhanh RMB (<= 4 ticks) = Skill 1!
        if (level.isClientSide) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (player instanceof ServerPlayer sp) {
            NightSkyCombatHandler.onStartGuard(sp, stack);
            player.startUsingItem(hand);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeCharged) {
        if (level.isClientSide || !(entity instanceof ServerPlayer sp) || !(level instanceof net.minecraft.server.level.ServerLevel sl)) {
            return;
        }
        int heldTicks = getUseDuration(stack, entity) - timeCharged;
        boolean didBlockOrParry = NightSkyCombatHandler.consumeDidBlockDuringGuard(sp);
        NightSkyCombatHandler.onReleaseGuard(sp, sl, heldTicks, didBlockOrParry);
        if (heldTicks <= 4 && !didBlockOrParry
                && !com.abyssalrpg.combat.KiritoDualBladesHandler.isCastLocked(sp, sl.getGameTime())) {
            NightSkyCombatHandler.tryCastWeaponArt(sp, sl, stack, 1);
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
        return 22;
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(Items.NETHERITE_INGOT) || repair.is(ModEnchantments.DUAL_KNIFE_REPAIR_ITEMS)
                || super.isValidRepairItem(toRepair, repair);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.abyssalrpg.night_sky_blade.subtitle")
                .withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.night_sky_blade.combo")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.night_sky_blade.contextual")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.night_sky_blade.guard", clientSheathKeyName.get())
                .withStyle(ChatFormatting.DARK_AQUA));
        String artKey = clientArt2KeyName.get();
        tooltip.add(Component.translatable("tooltip.abyssalrpg.night_sky_blade.arts", artKey, artKey)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<NightSkyBladeItem> controller = new AnimationController<>(
                this, "night_sky_controller", 3, state -> {
                    ItemStack stack = state.getData(DataTickets.ITEMSTACK);
                    String clip = (stack != null) ? clientClipResolver.apply(stack) : "idle";
                    return state.setAndContinue(resolveAnimation(clip));
                })
                .triggerableAnim("attack_1", ANIM_ATTACK_1)
                .triggerableAnim("attack_2", ANIM_ATTACK_2)
                .triggerableAnim("attack_3", ANIM_ATTACK_3)
                .triggerableAnim("attack_4", ANIM_ATTACK_4)
                .triggerableAnim("attack_5", ANIM_ATTACK_5)
                .triggerableAnim("air_slash", ANIM_AIR_SLASH)
                .triggerableAnim("dash_thrust", ANIM_DASH_THRUST)
                .triggerableAnim("crouch_uppercut", ANIM_CROUCH_UPPERCUT)
                .triggerableAnim("weapon_art_1", ANIM_WEAPON_ART_1)
                .triggerableAnim("weapon_art_2", ANIM_WEAPON_ART_2);
        controllers.add(controller);
    }

    private static RawAnimation resolveAnimation(String clip) {
        if (clip == null) {
            return ANIM_IDLE;
        }
        return switch (clip) {
            case "sprint" -> ANIM_SPRINT;
            case "airborne" -> ANIM_AIRBORNE;
            case "sneak" -> ANIM_SNEAK;
            case "attack_1" -> ANIM_ATTACK_1;
            case "attack_2" -> ANIM_ATTACK_2;
            case "attack_3" -> ANIM_ATTACK_3;
            case "attack_4" -> ANIM_ATTACK_4;
            case "attack_5" -> ANIM_ATTACK_5;
            case "air_slash" -> ANIM_AIR_SLASH;
            case "dash_thrust" -> ANIM_DASH_THRUST;
            case "crouch_uppercut" -> ANIM_CROUCH_UPPERCUT;
            case "weapon_art_1" -> ANIM_WEAPON_ART_1;
            case "weapon_art_2" -> ANIM_WEAPON_ART_2;
            default -> ANIM_IDLE;
        };
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

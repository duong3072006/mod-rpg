package com.abyssalrpg.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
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
 * **Băng Hồn Cổ Kiếm (`abyssalrpg:frost_soul_sword`)** — Tiên Kiếm Tu Tiên 4 Tuyệt Học:
 * 1. **Ngự Kiếm Phi Hành (`[R]`):** Hóa phi kiếm phóng đại `1.85x` dưới lòng bàn chân, bay tự do 360° nghiêng cánh `±24°`, tăng tốc Ngự Phong (`Ctrl`/`Space`), miễn sát thương rơi 2.5s.
 * 2. **Ngự Kiếm Công Kích (`[Chuột Phải]`):** Khóa mục tiêu tầm `20 block`, chuỗi 3 đòn phi kiếm Bezier không giật (`Khai Phong` -> `Toàn Phong` -> `Xuyên Tâm`).
 * 3. **Kiếm Hoàn Hộ Thể (`[G]` hoặc giữ tay phụ):** 3 thanh phi kiếm băng xoay nghiêng `32°` sau lưng tự động lao chém kẻ địch trong `6.5 block`.
 * 4. **Vạn Kiếm Quy Tông (`[V]` hoặc `Shift + giữ Chuột Phải 0.5s`):** 4 pha điện ảnh với Vòng Bát Quái 5.8b, 28 phi kiếm hóa liên hoa trút mưa kiếm + Đại Kiếm 2.8x giáng tâm (KHÔNG phá block).
 */
public final class FrostSoulSwordItem extends Item implements GeoItem {
    public static final double ATTACK_DAMAGE = 25.0;
    public static final double ATTACK_SPEED = 1.8;
    public static final double BONUS_REACH = 0.75;
    public static final float TELEKINETIC_HIT_MULT = 0.80F;   // 0.8x base sword ATK per telekinetic sword strike (20.0 base)
    public static final float SKILL_HIT_MULT = 0.60F;         // 0.6x base sword ATK per skill hit (15.0 base — Guard + Myriad rain)
    public static final float ULT_FINISHER_MULT = 1.20F;      // 1.2x base sword ATK for Colossal Sword finisher (30.0 base)
    public static final float SKILL_CRIT_CHANCE = 0.40F;      // 40% critical strike chance on all Frost Sword skill hits
    public static final float SKILL_CRIT_DAMAGE_MULT = 1.40F; // +40% critical strike damage bonus (x1.40 on crit)
    public static final float SKILL_ARMOR_PIERCE = 0.20F;     // 20% armor pierce on flying sword strikes & Myriad Swords ultimate
    public static final int MAX_DURABILITY = 2600;
    public static final int SHIFT_ULT_HOLD_TICKS = 10; // 0.5s hold Shift + RMB

    private static final ResourceLocation REACH_MOD_ID = AbyssalRpgMod.id("frost_soul_sword_reach");

    public static Supplier<String> clientFlyKeyName = () -> "R";
    public static Supplier<String> clientGuardKeyName = () -> "G";
    public static Supplier<String> clientUltKeyName = () -> "V";

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public FrostSoulSwordItem() {
        super(new Properties()
                .stacksTo(1)
                .durability(MAX_DURABILITY)
                .rarity(Rarity.EPIC)
                .fireResistant()
                .attributes(createAttributes()));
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

    public static boolean isHoldingFrostSword(Player player) {
        return player.getMainHandItem().is(FrostSwordRegistry.FROST_SOUL_SWORD)
                || player.getOffhandItem().is(FrostSwordRegistry.FROST_SOUL_SWORD);
    }

    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(FrostSwordRegistry.FROST_SOUL_SWORD) || !newStack.is(FrostSwordRegistry.FROST_SOUL_SWORD);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.abyssalrpg.frost_soul_sword")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    @Override
    public int getEnchantmentValue() {
        return 22;
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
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
        // Shift + Hold RMB (0.5s) -> Ultimate Vạn Kiếm Quy Tông!
        if (player.isShiftKeyDown()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        // Regular Right-Click -> Telekinetic Flying Slash 3-Hit Combo!
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            FrostSwordCultivationManager.triggerTelekineticSlash(sp);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(entity instanceof ServerPlayer sp)) {
            return;
        }
        int usedTicks = this.getUseDuration(stack, entity) - remainingUseDuration;
        if (sp.isShiftKeyDown() && usedTicks == SHIFT_ULT_HOLD_TICKS) {
            FrostSwordCultivationManager.tryCastMyriadSwords(sp);
            sp.stopUsingItem();
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("✦ ").withStyle(ChatFormatting.AQUA)
                .append(Component.translatable("tooltip.abyssalrpg.frost_soul_sword.subtitle")
                        .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.frost_soul_sword.flight", clientFlyKeyName.get())
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.frost_soul_sword.slash")
                .withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.frost_soul_sword.guard", clientGuardKeyName.get())
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("tooltip.abyssalrpg.frost_soul_sword.ult", clientUltKeyName.get())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "frost_idle", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

package com.abyssalrpg.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Unified anatomical Boss Drop material item (`Heart / Scale / Hide / Claw / Fang`)
 * for all 7 rebuilt Bosses (fire-resistant, glint foil on rare Boss Hearts, localized source tooltip).
 */
public final class BossMaterialItem extends Item {
    private final String idKey;
    private final boolean heartFoil;
    private final ChatFormatting accentColor;

    public BossMaterialItem(String idKey, boolean heartFoil, ChatFormatting accentColor) {
        super(new Item.Properties()
                .rarity(heartFoil ? Rarity.EPIC : Rarity.RARE)
                .fireResistant()
                .stacksTo(64));
        this.idKey = idKey;
        this.heartFoil = heartFoil;
        this.accentColor = accentColor;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return this.heartFoil;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.abyssalrpg." + this.idKey + ".desc")
                .withStyle(this.accentColor));
        tooltip.add(Component.translatable("tooltip.abyssalrpg." + this.idKey + ".source")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}

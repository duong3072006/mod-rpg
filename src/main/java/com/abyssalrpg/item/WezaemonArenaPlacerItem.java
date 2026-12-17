package com.abyssalrpg.item;

import com.abyssalrpg.structure.WezaemonArenaBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Creative / debug instant-placement item (`abyssalrpg:wezaemon_arena_placer`):
 * Places the entire 34-block-radius **Moonlit Cherry Blossom Graveyard Arena** cleanly centered around the player!
 */
public final class WezaemonArenaPlacerItem extends Item {
    public WezaemonArenaPlacerItem() {
        super(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        BlockPos center = player != null ? player.blockPosition().below() : context.getClickedPos();
        placeArenaAt(sl, center, player);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl) {
            placeArenaAt(sl, player.blockPosition().below(), player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void placeArenaAt(ServerLevel sl, BlockPos center, Player player) {
        WezaemonArenaBuilder.buildArena(sl, center, null, sl.getRandom());
        sl.playSound(null, center.getX() + 0.5, center.getY() + 1.5, center.getZ() + 0.5,
                SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.8F, 0.78F);
        sl.sendParticles(ParticleTypes.CHERRY_LEAVES,
                center.getX() + 0.5, center.getY() + 3.0, center.getZ() + 0.5,
                80, 14.0, 4.0, 14.0, 0.03);

        if (player != null) {
            // Stand player safely on the freshly built flat courtyard facing North toward the Sacred Sakura & Altar
            player.teleportTo(center.getX() + 0.5, center.getY() + 1.05, center.getZ() + 0.5);
            player.setYRot(180.0F);
            player.displayClientMessage(
                    Component.literal("§d§l✿ Đã san phẳng 35 block & dựng Đấu Trường Anh Đào Đêm Trăng (R = 34)! "
                            + "§7Bia Mộ Cổ ở (0, 0, -22) [Z=" + (center.getZ() + WezaemonArenaBuilder.ALTAR_OFFSET_Z)
                            + "] — Dùng §bTombguard Incense §7để triệu hồi Wezaemon."),
                    false);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.abyssalrpg.wezaemon_arena_placer.desc").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}

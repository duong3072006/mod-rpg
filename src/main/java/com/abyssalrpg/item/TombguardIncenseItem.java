package com.abyssalrpg.item;

import com.abyssalrpg.entity.mythic.WezaemonBossEntity;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.abyssalrpg.registry.ModBlocks;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.structure.WezaemonArenaManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * **Tombguard Incense (`abyssalrpg:tombguard_incense`)**:
 * Right-click on the ground to summon **Wezaemon the Tombguard**!
 */
public final class TombguardIncenseItem extends Item {
    public TombguardIncenseItem() {
        super(new Item.Properties().rarity(Rarity.RARE).stacksTo(16).fireResistant());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().getBlockState(context.getClickedPos()).is(ModBlocks.WEZAEMON_ALTAR)) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        Player player = context.getPlayer();
        WezaemonBossEntity boss = ModEntities.WEZAEMON_BOSS.create(sl);
        if (boss == null) {
            return InteractionResult.PASS;
        }

        double sx = pos.getX() + 0.5;
        double sy = pos.getY() + 0.1;
        double sz = pos.getZ() + 0.5;
        float yaw = player != null ? (player.getYRot() + 180.0F) : 0.0F;
        boss.moveTo(sx, sy, sz, yaw, 0.0F);
        if (player != null && !player.isCreative()) {
            boss.setTarget(player);
        }
        sl.addFreshEntity(boss);
        WezaemonArenaManager.activateArena(sl, pos.below(), boss.getUUID());

        ShockwaveRingEntity.spawn(sl, new Vec3(sx, sy + 0.2, sz), 8.5F, 0x88D9C8, 22);
        sl.sendParticles(ParticleTypes.CLOUD, sx, sy + 1.0, sz, 28, 0.9, 1.2, 0.9, 0.04);
        sl.sendParticles(ParticleTypes.END_ROD, sx, sy + 1.5, sz, 24, 0.8, 1.4, 0.8, 0.05);
        sl.playSound(null, sx, sy + 1.5, sz, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.6F, 0.78F);
        sl.playSound(null, sx, sy + 1.5, sz, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.2F, 1.10F);

        if (player != null) {
            player.displayClientMessage(Component.literal("§f§l⚔ WEZAEMON THE TOMBGUARD ĐÃ GIÁNG LÂM!"), false);
            if (!player.isCreative()) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.abyssalrpg.tombguard_incense.desc").withStyle(ChatFormatting.AQUA));
    }
}

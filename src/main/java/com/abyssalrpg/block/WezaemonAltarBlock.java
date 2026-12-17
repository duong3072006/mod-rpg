package com.abyssalrpg.block;

import com.abyssalrpg.block.entity.WezaemonAltarBlockEntity;
import com.abyssalrpg.registry.ModBlockEntities;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * **Ancient Tombstone Altar (`abyssalrpg:wezaemon_altar`)**:
 * Carved samurai tombstone sheltering beneath the Giant Sacred Sakura Tree.
 * Right-click with `tombguard_incense` to begin the 3-second Moonlit Cherry Blossom summoning ritual!
 */
public final class WezaemonAltarBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE_NS = Block.box(2.0, 0.0, 4.0, 14.0, 16.0, 12.0);
    private static final VoxelShape SHAPE_EW = Block.box(4.0, 0.0, 2.0, 12.0, 16.0, 14.0);

    @SuppressWarnings("this-escape")
    public WezaemonAltarBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction dir = state.getValue(FACING);
        return (dir == Direction.EAST || dir == Direction.WEST) ? SHAPE_EW : SHAPE_NS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WezaemonAltarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        if (type == ModBlockEntities.WEZAEMON_ALTAR) {
            @SuppressWarnings("unchecked")
            BlockEntityTicker<T> ticker = (BlockEntityTicker<T>) (BlockEntityTicker<WezaemonAltarBlockEntity>) WezaemonAltarBlockEntity::serverTick;
            return ticker;
        }
        return null;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // Gentle idle incense smoke rising from the Tombstone Altar (`IDLE_SEALED` atmosphere)
        if (random.nextInt(2) == 0) {
            double sx = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.25;
            double sy = pos.getY() + 1.02;
            double sz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.25;
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, sx, sy, sz, 0.0, 0.022, 0.0);
        }
        if (random.nextInt(4) == 0) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.65;
            double y = pos.getY() + 1.05 + random.nextDouble() * 0.3;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.65;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0.0, 0.016, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.CHERRY_LEAVES,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 5.0,
                    pos.getY() + 4.5 + random.nextDouble() * 3.0,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 5.0,
                    0.0, -0.02, 0.0);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!stack.is(ModItems.TOMBGUARD_INCENSE)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof WezaemonAltarBlockEntity altarBe) {
            ServerPlayer sp = player instanceof ServerPlayer s ? s : null;
            if (altarBe.startSummonRitual(sl, sp)) {
                if (!player.isCreative()) {
                    stack.shrink(1);
                }
                return ItemInteractionResult.CONSUME;
            }
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        if (!level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof WezaemonAltarBlockEntity altarBe && altarBe.isRitualActive()) {
                player.displayClientMessage(Component.literal("§b✦ Nghi thức triệu hồi Wezaemon đang diễn ra..."), true);
            } else {
                player.displayClientMessage(
                        Component.literal("§7Bia Mộ Cổ Wezaemon — Dùng §bHương Mộ Thủ (Tombguard Incense) §7để triệu hồi!"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

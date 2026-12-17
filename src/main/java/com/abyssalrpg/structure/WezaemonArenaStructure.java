package com.abyssalrpg.structure;

import com.abyssalrpg.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.Optional;

/**
 * Natural Overworld structure generating **Wezaemon's Moonlit Cherry Blossom Graveyard Arena**
 * (`abyssalrpg:wezaemon_arena`) in `minecraft:cherry_grove` biomes.
 */
public final class WezaemonArenaStructure extends Structure {
    public static final MapCodec<WezaemonArenaStructure> CODEC = simpleCodec(WezaemonArenaStructure::new);

    public WezaemonArenaStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int y = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
        if (y < context.chunkGenerator().getSeaLevel()) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(x, y, z);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new Piece(origin))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.WEZAEMON_ARENA_TYPE;
    }

    public static final class Piece extends StructurePiece {
        private final BlockPos origin;

        public Piece(BlockPos origin) {
            super(ModStructures.WEZAEMON_ARENA_PIECE, 0, new BoundingBox(
                    origin.getX() - 44, origin.getY() - 12, origin.getZ() - 44,
                    origin.getX() + 44, origin.getY() + 36, origin.getZ() + 44
            ));
            this.origin = origin;
        }

        public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
            super(ModStructures.WEZAEMON_ARENA_PIECE, tag);
            this.origin = new BlockPos(tag.getInt("OX"), tag.getInt("OY"), tag.getInt("OZ"));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.putInt("OX", origin.getX());
            tag.putInt("OY", origin.getY());
            tag.putInt("OZ", origin.getZ());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
            WezaemonArenaBuilder.buildArena(level, origin, box, random);
        }
    }
}

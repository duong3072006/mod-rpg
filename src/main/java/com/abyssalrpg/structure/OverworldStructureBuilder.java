package com.abyssalrpg.structure;

import com.abyssalrpg.block.MythicSummonAltarBlock;
import com.abyssalrpg.registry.ModBlocks;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Core high-performance chunk-clipped procedural builder & dispatcher for ALL 7 Boss-Themed Colossal Temples:
 * Every temple is designed from scratch to match its Boss's exact model anatomy, texture palette, glowmask
 * colors, combat silhouette, and colossal rendered dimensions (13–60+ blocks):
 *   0. Fenrir           -> Bạch Lang Phong Băng Đàn (Snow-White, Pale-Ice & Mint-Gale Wolf Fang Sanctum)
 *   1. Spirit Hydra     -> U Linh Tứ Thủ Điện (Abyssal Slate, Spectral Bone & Soul-Cyan 4-Headed Citadel)
 *   2. Jörmungandr      -> Hắc Xà Cổ Độc Đàn (Obsidian-Amethyst Cobra Colosseum, Venom Canals & 3-Tier Cobra Hood)
 *   3. Leviathan        -> Thủy Nhiệt Hải Vực Cung (Deep Ocean Prismarine, Cyan Bioluminescence & Hydrothermal Magma Vents)
 *   4. Cinder Dragon    -> Hỏa Long Nham Thạch Đỉnh (Open-Sky Volcanic Basalt Caldera & Giant Dragon-Wing Arches)
 *   5. Cerberus         -> Địa Ngục Tam Thủ Đàn (Tri-Fold Underworld Bastion: Alpha Crimson / Fire Gold / Shadow Violet)
 *   6. Nightmare Knight -> Ác Mộng Huyết Thánh Đường (Open-Roof Blood-Crimson Gothic Ruin Cathedral & 82b Greatsword)
 */
public final class OverworldStructureBuilder {
    static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private OverworldStructureBuilder() {}

    public static void buildMythicTemple(WorldGenLevel level, BlockPos origin, BoundingBox clip,
                                         RandomSource rand, int bossType) {
        final int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        if (!intersectsXZ(clip, ox, oz, 75, 75)) return;

        BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();
        int god = Math.floorMod(bossType, MythicSummonAltarBlock.GOD_COUNT);
        switch (god) {
            case MythicSummonAltarBlock.GOD_FENRIR ->
                    BossTemplesPartA.buildFenrirSanctum(level, mut, ox, oy, oz, clip, rand);
            case MythicSummonAltarBlock.GOD_HYDRA ->
                    BossTemplesPartA.buildSpiritHydraCitadel(level, mut, ox, oy, oz, clip, rand);
            case MythicSummonAltarBlock.GOD_JORMUNGANDR ->
                    BossTemplesPartA.buildJormungandrVenomPit(level, mut, ox, oy, oz, clip, rand);
            case MythicSummonAltarBlock.GOD_LEVIATHAN ->
                    BossTemplesPartA.buildLeviathanTrenchPalace(level, mut, ox, oy, oz, clip, rand);
            case MythicSummonAltarBlock.GOD_CINDER_DRAGON ->
                    BossTemplesPartB.buildCinderDragonCaldera(level, mut, ox, oy, oz, clip, rand);
            case MythicSummonAltarBlock.GOD_CERBERUS ->
                    BossTemplesPartB.buildCerberusUnderworldGate(level, mut, ox, oy, oz, clip, rand);
            default ->
                    BossTemplesPartB.buildNightmareGothicCathedral(level, mut, ox, oy, oz, clip, rand);
        }
    }

    // =========================================================================
    // SHARED CHUNK-CLIPPED FAST PRIMITIVES (ZERO PER-BLOCK ALLOCATIONS)
    // =========================================================================

    static int clampMinX(int localMin, int ox, BoundingBox clip) {
        return clip == null ? localMin : Math.max(localMin, clip.minX() - ox);
    }

    static int clampMaxX(int localMax, int ox, BoundingBox clip) {
        return clip == null ? localMax : Math.min(localMax, clip.maxX() - ox);
    }

    static int clampMinZ(int localMin, int oz, BoundingBox clip) {
        return clip == null ? localMin : Math.max(localMin, clip.minZ() - oz);
    }

    static int clampMaxZ(int localMax, int oz, BoundingBox clip) {
        return clip == null ? localMax : Math.min(localMax, clip.maxZ() - oz);
    }

    static boolean intersectsXZ(BoundingBox clip, int ox, int oz, int halfX, int halfZ) {
        if (clip == null) return true;
        return clip.maxX() >= ox - halfX && clip.minX() <= ox + halfX
                && clip.maxZ() >= oz - halfZ && clip.minZ() <= oz + halfZ;
    }

    static void set(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                    int wx, int wy, int wz, BlockState state, BoundingBox clip) {
        if (clip != null && !clip.isInside(wx, wy, wz)) return;
        mut.set(wx, wy, wz);
        BlockState existing = level.getBlockState(mut);
        if (existing == state) return;
        if (state == AIR && existing.isAir()) return;
        level.setBlock(mut, state, Block.UPDATE_CLIENTS);
    }

    static void clearColumn(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                            int wx, int wz, int yFrom, int yTo, BoundingBox clip) {
        int y0 = clip == null ? yFrom : Math.max(yFrom, clip.minY());
        int y1 = clip == null ? yTo : Math.min(yTo, clip.maxY());
        int surfaceTop = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) + 2;
        if (surfaceTop >= level.getMinBuildHeight()) {
            y1 = Math.min(y1, surfaceTop);
        }
        for (int wy = y0; wy <= y1; wy++) {
            mut.set(wx, wy, wz);
            if (!level.getBlockState(mut).isAir()) {
                level.setBlock(mut, AIR, Block.UPDATE_CLIENTS);
            }
        }
    }

    static void fillFoundation(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                               int ox, int oy, int oz, int minX, int maxX, int minZ, int maxZ,
                               int depth, BlockState fillBlock, BoundingBox clip) {
        int x0 = clampMinX(minX, ox, clip);
        int x1 = clampMaxX(maxX, ox, clip);
        int z0 = clampMinZ(minZ, oz, clip);
        int z1 = clampMaxZ(maxZ, oz, clip);
        for (int x = x0; x <= x1; x++) {
            int wx = ox + x;
            for (int z = z0; z <= z1; z++) {
                int wz = oz + z;
                for (int dy = -1; dy >= -depth; dy--) {
                    int wy = oy + dy;
                    if (clip != null && (wy < clip.minY() || wy > clip.maxY())) continue;
                    mut.set(wx, wy, wz);
                    BlockState cur = level.getBlockState(mut);
                    if (cur.isAir() || !cur.getFluidState().isEmpty()) {
                        level.setBlock(mut, fillBlock, Block.UPDATE_CLIENTS);
                    } else {
                        break;
                    }
                }
            }
        }
    }

    static void placeAltar(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                           int wx, int wy, int wz, BoundingBox clip, int bossType) {
        set(level, mut, wx, wy - 1, wz, ModBlocks.RUNIC_DEEPSLATE.defaultBlockState(), clip);
        set(level, mut, wx, wy, wz, ModBlocks.MYTHIC_SUMMON_ALTAR.defaultBlockState()
                .setValue(MythicSummonAltarBlock.BOSS_TYPE, bossType), clip);
    }

    static void buildSteppedDais(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                 int ox, int oy, int oz, BoundingBox clip,
                                 int baseRadius, int height, BlockState main, BlockState trim, BlockState glow) {
        for (int y = 1; y <= height; y++) {
            int r = Math.max(4, baseRadius - (y - 1));
            int dx0 = clampMinX(-r, ox, clip), dx1 = clampMaxX(r, ox, clip);
            int dz0 = clampMinZ(-r, oz, clip), dz1 = clampMaxZ(r, oz, clip);
            for (int x = dx0; x <= dx1; x++) {
                for (int z = dz0; z <= dz1; z++) {
                    double d = Math.hypot(x, z);
                    if (d <= r + 0.35) {
                        boolean rim = d >= r - 0.85;
                        set(level, mut, ox + x, oy + y, oz + z, rim ? (y == height ? glow : trim) : main, clip);
                    }
                }
            }
        }
    }

    /** Sculpted 3D thick rounded voxel blob (for colossal fangs, horns, serpent heads, dragon wings, eyes). */
    static void drawSphereBlob(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                               int wx, int wy, int wz, int rad, BlockState st, BoundingBox clip) {
        if (!intersectsXZ(clip, wx, wz, rad + 1, rad + 1)) return;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -rad; dy <= rad; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > rad + (rad >= 2 ? 1 : 0)) continue;
                    set(level, mut, wx + dx, wy + dy, wz + dz, st, clip);
                }
            }
        }
    }

    /** Deterministic 5-block weighted masonry selector (36% / 26% / 16% / 12% / 10%) for organic ancient stone. */
    static BlockState pickWeightedStone(int x, int y, int z,
                                        BlockState primary, BlockState secondary,
                                        BlockState worn, BlockState accent, BlockState rough) {
        int h = Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, 100);
        if (h < 36) return primary;
        if (h < 62) return secondary;
        if (h < 78) return worn;
        if (h < 90) return accent;
        return rough;
    }

    /** Heavy sagging dark-forged chain cable linking two 3D points with auto-dense spacing (zero detached gaps!). */
    static void drawChainCable(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                               int x0, int y0, int z0, int x1, int y1, int z1,
                               double sag, int minSteps, BlockState anchorBlock, BlockState chainBlock, BoundingBox clip) {
        double dist = Math.sqrt((double) (x1 - x0) * (x1 - x0)
                + (double) (y1 - y0) * (y1 - y0)
                + (double) (z1 - z0) * (z1 - z0) + sag * sag * 4.0);
        int steps = Math.max(minSteps, (int) Math.ceil(dist * 1.45));
        for (int i = 1; i < steps; i++) {
            double frac = i / (double) steps;
            int cx = (int) Math.round(x0 + (x1 - x0) * frac);
            int cz = (int) Math.round(z0 + (z1 - z0) * frac);
            int cy = (int) Math.round(y0 + (y1 - y0) * frac - Math.sin(frac * Math.PI) * sag);
            set(level, mut, cx, cy, cz, (i % 4 == 0 ? anchorBlock : chainBlock), clip);
            set(level, mut, cx, cy + 1, cz, chainBlock, clip);
        }
    }

    /** Grounded 3-layer ceremonial brazier/lantern pillar so temple walkways & arena perimeters never feel empty. */
    static void placeBrazierPillar(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                   int wx, int wy, int wz, BoundingBox clip,
                                   int height, BlockState base, BlockState shaft, BlockState trim,
                                   BlockState fuelOrGlow, BlockState flameOrTop) {
        if (!intersectsXZ(clip, wx, wz, 2, 2)) return;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, mut, wx + dx, wy, wz + dz, (dx == 0 && dz == 0 ? trim : base), clip);
                if (dx == 0 || dz == 0) {
                    set(level, mut, wx + dx, wy + 1, wz + dz, (dx == 0 && dz == 0 ? shaft : trim), clip);
                }
            }
        }
        for (int y = 2; y < height; y++) {
            set(level, mut, wx, wy + y, wz, (y % 3 == 0 ? trim : shaft), clip);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) == 1 && Math.abs(dz) == 1) continue;
                set(level, mut, wx + dx, wy + height, wz + dz, (dx == 0 && dz == 0 ? fuelOrGlow : trim), clip);
            }
        }
        if (flameOrTop != null) {
            set(level, mut, wx, wy + height + 1, wz, flameOrTop, clip);
        }
    }

    /** Sculpted 3x5x3 Reliquary Canopy Shrine framing every temple Loot Chest (zero bare chests sitting on flat floor!). */
    static void placeRelicChestShrine(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                      int wx, int wy, int wz, BoundingBox clip, int tier, RandomSource rand,
                                      BlockState base, BlockState pillar, BlockState trim, BlockState lightCore) {
        if (!intersectsXZ(clip, wx, wz, 3, 3)) return;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                set(level, mut, wx + dx, wy, wz + dz, (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 ? trim : base), clip);
            }
        }
        for (int cx : new int[]{-2, 2}) {
            for (int cz : new int[]{-2, 2}) {
                // Corner pillars at (±1, ±1) for a crisp 3x3 reliquary canopy with open front/sides
                int px = wx + (cx > 0 ? 1 : -1);
                int pz = wz + (cz > 0 ? 1 : -1);
                set(level, mut, px, wy + 1, pz, pillar, clip);
                set(level, mut, px, wy + 2, pz, pillar, clip);
                set(level, mut, px, wy + 3, pz, trim, clip);
            }
        }
        // Overhanging stepped shrine roof (`y = wy + 4..5`) + glowing finial
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                set(level, mut, wx + dx, wy + 4, wz + dz,
                        (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 ? base : trim), clip);
            }
        }
        set(level, mut, wx, wy + 5, wz, lightCore, clip);
        // Chest rests solidly atop the `wy` trim pedestal inside the open canopy!
        placeLootChest(level, mut, wx, wy + 1, wz, clip, tier, rand);
    }

    static void placeSpawner(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                             int wx, int wy, int wz, BoundingBox clip,
                             EntityType<?> mobType, RandomSource rand) {
        if (clip != null && !clip.isInside(wx, wy, wz)) return;
        mut.set(wx, wy, wz);
        level.setBlock(mut, Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockEntity be = level.getBlockEntity(mut);
        if (be instanceof SpawnerBlockEntity spawner) {
            spawner.setEntityId(mobType, rand);
        }
    }

    static void placeSpawnerCage(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                 int wx, int wy, int wz, BoundingBox clip,
                                 EntityType<?> mobType, RandomSource rand, BlockState plinthBlock) {
        if (clip != null && (clip.maxX() < wx - 1 || clip.minX() > wx + 1 || clip.maxZ() < wz - 1 || clip.minZ() > wz + 1)) {
            return;
        }
        set(level, mut, wx, wy, wz, plinthBlock, clip);
        placeSpawner(level, mut, wx, wy + 1, wz, clip, mobType, rand);
        set(level, mut, wx, wy + 2, wz, Blocks.SOUL_LANTERN.defaultBlockState(), clip);
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        int[][] offsets = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] o : offsets) {
            set(level, mut, wx + o[0], wy, wz + o[1], plinthBlock, clip);
            set(level, mut, wx + o[0], wy + 1, wz + o[1], bars, clip);
            set(level, mut, wx + o[0], wy + 2, wz + o[1], bars, clip);
            set(level, mut, wx + o[0], wy + 3, wz + o[1], plinthBlock, clip);
        }
        set(level, mut, wx, wy + 3, wz, plinthBlock, clip);
    }

    static void placeLootChest(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                               int wx, int wy, int wz, BoundingBox clip, int tier, RandomSource rand) {
        if (clip != null && !clip.isInside(wx, wy, wz)) return;
        mut.set(wx, wy, wz);
        level.setBlock(mut, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockEntity be = level.getBlockEntity(mut);
        if (be instanceof ChestBlockEntity chest) {
            int s = 0;
            chest.setItem(s++, new ItemStack(Items.AMETHYST_SHARD, 4 + tier * 3));
            chest.setItem(s++, new ItemStack(Items.GOLDEN_APPLE, 2 + tier));
            chest.setItem(s++, new ItemStack(Items.DIAMOND, 3 + tier * 2));
            chest.setItem(s++, new ItemStack(Items.EXPERIENCE_BOTTLE, 4 + tier * 2));
            if (tier >= 2) {
                chest.setItem(s++, new ItemStack(Items.GOLD_INGOT, 4 + rand.nextInt(5)));
            }
            if (tier >= 3) {
                chest.setItem(s++, new ItemStack(Items.NETHERITE_SCRAP, 1 + rand.nextInt(2)));
                chest.setItem(s++, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
            }
        }
    }
}

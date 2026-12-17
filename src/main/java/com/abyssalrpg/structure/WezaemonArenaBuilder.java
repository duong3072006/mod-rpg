package com.abyssalrpg.structure;

import com.abyssalrpg.block.WezaemonAltarBlock;
import com.abyssalrpg.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * Chunk-clipped & instant-placement procedural builder for the **Moonlit Cherry Blossom Graveyard Arena**
 * (`abyssalrpg:wezaemon_arena`) inspired by *Shangri-La Frontier* and linked directly to `WezaemonState`:
 * - **Obstacle-Free Flat Combat Floor (`R = 0..34`, `y = 0`):** `deepslate_tiles`, `cracked_stone_bricks`,
 *   `mossy_stone_bricks` accented with **3 concentric rings** of `calcite` & `gilded_blackstone`
 *   (zero interior steps/pits so Kirin's 5m Warhorse & Bipedal Mecha navigate cleanly).
 * - **South Entrance — Weathered 9-Block Torii Gate (`0, 0, +32`):** `stripped_dark_oak_log` &
 *   `stripped_crimson_hyphae` pillars, curved `polished_deepslate` / `polished_blackstone` crossbeams,
 *   flanked by two stone `soul_lantern` posts.
 * - **North Landmark — Giant Sacred Sakura Tree (`0, 0, -25`):** 18–20 block tall ancient cherry tree
 *   (`cherry_log` trunk & roots + wide 16-block `cherry_leaves` canopy with hidden `shroomlight` / `sea_lantern`).
 * - **Tombstone Altar (`wezaemon_altar` at `0, 0, -22`):** Directly beneath the giant sakura's roots,
 *   flanked by two small stone lanterns and a carved incense burner.
 * - **Wezaemon Spawn Anchor (`0, 0, -16`, facing South `0°`)** & **Kirin Phase 2 Rift Anchor (`0, 0, 0`)**.
 * - **Perimeter Framing (`R = 30..34`):** 6 medium cherry blossom trees, low 1.5-block weathered stone walls,
 *   and stone lantern pillars.
 */
public final class WezaemonArenaBuilder {
    public static final int ARENA_RADIUS = 34;
    public static final int FLATTEN_RADIUS = 35;
    public static final int ALTAR_OFFSET_Z = -22;
    public static final int GIANT_TREE_OFFSET_Z = -25;
    public static final int WEZAEMON_SPAWN_OFFSET_Z = -16;
    public static final int TORII_OFFSET_Z = 32;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState DEEPSLATE_TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState CRACKED_TILES = Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState POLISHED_DEEPSLATE = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState CHISELED_DEEPSLATE = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
    private static final BlockState DEEPSLATE_BRICKS = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState MOSSY_BRICKS = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
    private static final BlockState CRACKED_BRICKS = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
    private static final BlockState STONE_BRICKS = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
    private static final BlockState GILDED_BLACKSTONE = Blocks.GILDED_BLACKSTONE.defaultBlockState();
    private static final BlockState POLISHED_BLACKSTONE = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState POLISHED_BLACKSTONE_BRICKS = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState CHISELED_BLACKSTONE = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState COBBLED_DEEPSLATE = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    private static final BlockState MOSS_BLOCK = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState GRASS_BLOCK = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState CHERRY_LOG = Blocks.CHERRY_LOG.defaultBlockState();
    private static final BlockState CHERRY_WOOD = Blocks.CHERRY_WOOD.defaultBlockState();
    private static final BlockState CHERRY_LEAVES = Blocks.CHERRY_LEAVES.defaultBlockState()
            .setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState SHROOMLIGHT = Blocks.SHROOMLIGHT.defaultBlockState();
    private static final BlockState SEA_LANTERN = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState STRIPPED_DARK_OAK_LOG = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
    private static final BlockState STRIPPED_CRIMSON_HYPHAE = Blocks.STRIPPED_CRIMSON_HYPHAE.defaultBlockState();
    private static final BlockState POLISHED_DEEPSLATE_SLAB_TOP = Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState()
            .setValue(SlabBlock.TYPE, SlabType.TOP);
    private static final BlockState MOSSY_WALL = Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState();
    private static final BlockState DEEPSLATE_WALL = Blocks.DEEPSLATE_TILE_WALL.defaultBlockState();
    private static final BlockState DEEPSLATE_SLAB = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
    private static final BlockState STONE_SLAB = Blocks.STONE_BRICK_SLAB.defaultBlockState();
    private static final BlockState BLACKSTONE_SLAB = Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState();
    private static final BlockState SOUL_LANTERN = Blocks.SOUL_LANTERN.defaultBlockState();
    private static final BlockState HANGING_SOUL_LANTERN = Blocks.SOUL_LANTERN.defaultBlockState()
            .setValue(LanternBlock.HANGING, true);
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    private static final BlockState INCENSE_BURNER = Blocks.DECORATED_POT.defaultBlockState();

    private WezaemonArenaBuilder() {}

    /**
     * Builds the complete Moonlit Cherry Blossom Graveyard Arena centered at {@code origin} (courtyard surface Y).
     * When {@code clip != null}, restricts block writes strictly to the active worldgen chunk BoundingBox.
     */
    public static void buildArena(WorldGenLevel level, BlockPos origin, @Nullable BoundingBox clip, RandomSource rand) {
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();

        // 1. Flatten full 35-block radius & lay 100% flat 34-block circular combat courtyard + foundation
        buildCourtyardAndFoundation(level, mut, ox, oy, oz, clip);

        // 2. Low 1.5-block weathered stone perimeter walls & stone lantern pillars along R = 33..34
        buildPerimeterWallsAndLanterns(level, mut, ox, oy, oz, clip);

        // 3. 6 Medium Cherry Blossom Trees framing the outer ring (R = 32..34)
        int[][] outerTrees = {
                {-24, -22, 9}, {+24, -22, 10},
                {-33,   0, 10}, {+33,   0,  9},
                {-23, +24,  9}, {+23, +24, 10}
        };
        for (int i = 0; i < outerTrees.length; i++) {
            buildMediumSakuraTree(level, mut,
                    ox + outerTrees[i][0], oy, oz + outerTrees[i][1],
                    outerTrees[i][2], i * 97 + 13, clip);
        }

        // 4. North Landmark: Towering 19-block Giant Sacred Sakura Tree at (0, 0, -25) with 16-block canopy
        buildGiantSacredSakura(level, mut, ox, oy, oz + GIANT_TREE_OFFSET_Z, clip);

        // 5. Ancient Tombstone Altar (`wezaemon_altar`) at (0, 0, -22) beneath the Giant Sakura roots
        buildAltarShrine(level, mut, ox, oy, oz, clip);

        // 6. South Entrance: Weathered 9-block Torii Gate at (0, 0, +32)
        buildToriiGate(level, mut, ox, oy, oz + TORII_OFFSET_Z, clip);

        // 7. Decorative pink petals tucked along the outer perimeter rim (R >= 33) — zero interior clutter!
        scatterOuterPetals(level, mut, ox, oy, oz, clip);
    }

    private static void buildCourtyardAndFoundation(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                                    int ox, int oy, int oz, @Nullable BoundingBox clip) {
        int outerR = FLATTEN_RADIUS + 3; // 38-block clean clearing so outer trees & perimeter walls sit seamlessly
        int minDx = clip == null ? -outerR : Math.max(-outerR, clip.minX() - ox);
        int maxDx = clip == null ? outerR : Math.min(outerR, clip.maxX() - ox);
        int minDz = clip == null ? -outerR : Math.max(-outerR, clip.minZ() - oz);
        int maxDz = clip == null ? outerR : Math.min(outerR, clip.maxZ() - oz);

        for (int dx = minDx; dx <= maxDx; dx++) {
            for (int dz = minDz; dz <= maxDz; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > outerR + 0.5) continue;

                int wx = ox + dx;
                int wz = oz + dz;
                int hash = posHash(dx, dz);

                if (dist <= ARENA_RADIUS + 0.5) {
                    // Clear completely open sky dome above the 34-block circular courtyard!
                    clearColumn(level, mut, wx, wz, oy + 1, oy + 32, clip);

                    // Solid subterranean foundation so arena never floats on slopes
                    set(level, mut, wx, oy - 1, wz, DEEPSLATE_BRICKS, clip);
                    for (int dy = -2; dy >= -10; dy--) {
                        if (clip != null && (oy + dy < clip.minY() || oy + dy > clip.maxY())) continue;
                        mut.set(wx, oy + dy, wz);
                        BlockState cur = level.getBlockState(mut);
                        if (cur.isAir() || !cur.isSolidRender(level, mut)) {
                            level.setBlock(mut, dy >= -4 ? COBBLED_DEEPSLATE : Blocks.DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }

                    // 100% flat circular courtyard floor with 3 concentric calcite + gilded_blackstone rings!
                    BlockState floor = pickCourtyardFloor(dx, dz, dist, hash);
                    set(level, mut, wx, oy, wz, floor, clip);
                } else if (dist <= FLATTEN_RADIUS + 3.5) {
                    // Flattened 35-block+ lush mossy cherry-grove apron around the perimeter
                    clearColumn(level, mut, wx, wz, oy + 1, oy + 22, clip);
                    BlockState ground = ((hash & 7) == 0) ? MOSS_BLOCK
                            : (((hash & 15) == 1) ? MOSSY_BRICKS : GRASS_BLOCK);
                    set(level, mut, wx, oy, wz, ground, clip);
                    for (int dy = -1; dy >= -8; dy--) {
                        if (clip != null && (oy + dy < clip.minY() || oy + dy > clip.maxY())) continue;
                        mut.set(wx, oy + dy, wz);
                        BlockState cur = level.getBlockState(mut);
                        if (cur.isAir() || !cur.isSolidRender(level, mut)) {
                            level.setBlock(mut, dy >= -3 ? DIRT : COBBLED_DEEPSLATE, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
    }

    private static BlockState pickCourtyardFloor(int dx, int dz, double dist, int hash) {
        // Outer perimeter border (R = 33.2..34.5)
        if (dist >= ARENA_RADIUS - 0.8) {
            return (Math.abs(dx + dz) % 5 == 0) ? GILDED_BLACKSTONE : POLISHED_DEEPSLATE;
        }
        // 3 Distinct Concentric Rings of Calcite & Gilded Blackstone at R = 8.5, R = 18.5, and R = 28.5!
        if (Math.abs(dist - 8.5) < 0.62 || Math.abs(dist - 18.5) < 0.62 || Math.abs(dist - 28.5) < 0.62) {
            return ((Math.abs(dx) + Math.abs(dz)) % 4 == 0) ? GILDED_BLACKSTONE : CALCITE;
        }
        // Central Kirin Rift Summon Medallion at (0, 0, 0) (flush, flat!)
        if (dist <= 3.2) {
            if (dist <= 1.2) return GILDED_BLACKSTONE;
            if (dist >= 2.4) return CALCITE;
            return POLISHED_DEEPSLATE;
        }
        // Ceremonial North-South stone walkway connecting South Torii (+32) to Altar (-22)
        if (Math.abs(dx) <= 2 && dz >= ALTAR_OFFSET_Z + 1 && dz <= TORII_OFFSET_Z) {
            if (Math.abs(dx) == 2) {
                return (Math.abs(dz) % 4 == 0) ? GILDED_BLACKSTONE : CALCITE;
            }
            return ((hash & 5) == 0) ? CRACKED_TILES : DEEPSLATE_TILES;
        }
        // Subtle flush East-West axis inlay
        if (Math.abs(dz) == 0 && Math.abs(dx) > 3 && Math.abs(dx) < ARENA_RADIUS - 2) {
            return (Math.abs(dx) % 5 == 0) ? GILDED_BLACKSTONE : CALCITE;
        }
        // Main weathered courtyard tiles: deepslate_tiles, cracked_stone_bricks & mossy_stone_bricks
        int r = Math.floorMod(hash, 12);
        if (r < 5) return DEEPSLATE_TILES;
        if (r < 7) return CRACKED_TILES;
        if (r < 9) return MOSSY_BRICKS;
        if (r < 11) return CRACKED_BRICKS;
        return STONE_BRICKS;
    }

    /**
     * Places the interactive Tombstone Altar (`wezaemon_altar`) at exact coordinate `(0, 0, -22)`
     * directly beneath the Giant Sacred Sakura Tree's roots, flanked by two small stone lanterns
     * and an incense burner — keeping the surrounding courtyard 100% flush and obstacle-free!
     */
    private static void buildAltarShrine(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                         int ox, int oy, int oz, @Nullable BoundingBox clip) {
        int az = oz + ALTAR_OFFSET_Z; // z = -22
        if (!intersectsXZ(clip, ox, az, 5, 4)) return;

        // Flush polished floor pad beneath the altar (zero raised steps inside inner R = 32!)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean border = (Math.abs(dx) == 3 || Math.abs(dz) == 1);
                set(level, mut, ox + dx, oy, az + dz, border ? CALCITE : POLISHED_DEEPSLATE, clip);
            }
        }
        // Hidden sea_lantern light under the altar base
        set(level, mut, ox, oy - 1, az, SEA_LANTERN, clip);

        // Two small flanking stone lanterns at (-2, 1, -22) and (+2, 1, -22)
        set(level, mut, ox - 2, oy + 1, az, MOSSY_WALL, clip);
        set(level, mut, ox - 2, oy + 2, az, SOUL_LANTERN, clip);
        set(level, mut, ox + 2, oy + 1, az, MOSSY_WALL, clip);
        set(level, mut, ox + 2, oy + 2, az, SOUL_LANTERN, clip);

        // Carved incense burner resting directly beside the tombstone altar at (+1, 1, -22) and (-1, 1, -22) tablet
        set(level, mut, ox + 1, oy + 1, az, INCENSE_BURNER, clip);
        set(level, mut, ox - 1, oy + 1, az, DEEPSLATE_SLAB, clip);

        // THE ANCIENT TOMBSTONE ALTAR (`abyssalrpg:wezaemon_altar`, facing SOUTH toward `(0, 0, 0)`!)
        BlockState altarState = ModBlocks.WEZAEMON_ALTAR.defaultBlockState()
                .setValue(WezaemonAltarBlock.FACING, Direction.SOUTH);
        set(level, mut, ox, oy + 1, az, altarState, clip);
    }

    /**
     * North Landmark — Giant Sacred Sakura Tree at exact coordinate `(0, 0, -25)`:
     * - Height: **19 blocks tall** (`18–20` block target)
     * - Trunk & flared roots built from `cherry_log` / `cherry_wood` gripping directly behind the altar (`-22`)
     * - Wide **16-block** billowing `cherry_leaves` canopy (`radius ~8` blocks across) with hidden `shroomlight`
     *   and `sea_lantern` blocks tucked inside the foliage for a soft pink-white moonlit glow!
     */
    private static void buildGiantSacredSakura(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                               int tx, int ty, int tz, @Nullable BoundingBox clip) {
        if (!intersectsXZ(clip, tx, tz, 11, 11)) return;

        // 1. Flared surface roots hugging the northern rim behind the altar (never covering altar at z = -22!)
        int[][] roots = {
                {-3,  0}, {+3,  0}, {-2, -2}, {+2, -2},
                { 0, -3}, {-3, -2}, {+3, -2}, {-2, +1}, {+2, +1}
        };
        for (int[] r : roots) {
            set(level, mut, tx + r[0], ty, tz + r[1], CHERRY_WOOD, clip);
            set(level, mut, tx + r[0], ty + 1, tz + r[1], CHERRY_WOOD, clip);
        }

        // 2. Massive gnarled sacred cherry_log trunk (height 12 blocks -> crown reaches 19–20 blocks!)
        for (int y = 0; y <= 12; y++) {
            double rad = (y < 3) ? 2.15 : (y < 8 ? 1.65 : 1.25);
            int rInt = (int) Math.ceil(rad);
            for (int dx = -rInt; dx <= rInt; dx++) {
                for (int dz = -rInt; dz <= rInt; dz++) {
                    if (Math.hypot(dx, dz) <= rad) {
                        set(level, mut, tx + dx, ty + y, tz + dz,
                                (y == 0 || y >= 11) ? CHERRY_WOOD : CHERRY_LOG, clip);
                    }
                }
            }
        }

        // 3. Sweeping arching boughs forming a grand 16-block wide canopy (`dx = -8..+8`, `y = 11..20`)!
        int[][] branches = {
                // {endDx, endDy, endDz, rx, ry, rz, useSeaLantern}
                {  0, 15, +5, 5, 3, 4, 1},  // South overhanging bough sheltering the altar at z = -22!
                { -6, 15, +3, 4, 3, 4, 0},  // Southwest graceful bough
                { +6, 15, +3, 4, 3, 4, 0},  // Southeast graceful bough
                { -6, 14, -2, 4, 3, 4, 1},  // West grand bough
                { +6, 14, -2, 4, 3, 4, 1},  // East grand bough
                { -4, 16, -5, 4, 3, 4, 0},  // Northwest upper crown
                { +4, 16, -5, 4, 3, 4, 0},  // Northeast upper crown
                {  0, 17,  0, 5, 3, 5, 1}   // Central sacred crown reaching y = +20!
        };

        for (int[] b : branches) {
            int steps = 10;
            for (int s = 0; s <= steps; s++) {
                double t = s / (double) steps;
                int bx = tx + (int) Math.round(b[0] * t);
                int by = ty + 9 + (int) Math.round((b[1] - 9) * t + Math.sin(t * Math.PI) * 1.1);
                int bz = tz + (int) Math.round(b[2] * t);
                set(level, mut, bx, by, bz, CHERRY_LOG, clip);
                if (t < 0.60) {
                    set(level, mut, bx, by - 1, bz, CHERRY_WOOD, clip);
                }
            }
            BlockState hiddenLight = (b[6] == 1) ? SEA_LANTERN : SHROOMLIGHT;
            placeCanopyCluster(level, mut, tx + b[0], ty + b[1], tz + b[2], b[3], b[4], b[5], hiddenLight, clip);
        }
    }

    private static void placeCanopyCluster(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                           int cx, int cy, int cz, int rx, int ry, int rz,
                                           BlockState hiddenLight, @Nullable BoundingBox clip) {
        if (!intersectsXZ(clip, cx, cz, rx + 1, rz + 1)) return;
        int minDx = clip == null ? -rx : Math.max(-rx, clip.minX() - cx);
        int maxDx = clip == null ? rx : Math.min(rx, clip.maxX() - cx);
        int minDz = clip == null ? -rz : Math.max(-rz, clip.minZ() - cz);
        int maxDz = clip == null ? rz : Math.min(rz, clip.maxZ() - cz);

        for (int dx = minDx; dx <= maxDx; dx++) {
            for (int dz = minDz; dz <= maxDz; dz++) {
                for (int dy = -ry; dy <= ry; dy++) {
                    double nx = dx / (double) rx;
                    double ny = dy / (double) ry;
                    double nz = dz / (double) rz;
                    double d2 = nx * nx + ny * ny + nz * nz;
                    int h = posHash(cx + dx, cz + dz + dy * 17);
                    if (d2 <= 0.92 || (d2 <= 1.10 && (h & 3) != 0)) {
                        int wx = cx + dx, wy = cy + dy, wz = cz + dz;
                        if (clip != null && !clip.isInside(wx, wy, wz)) continue;
                        mut.set(wx, wy, wz);
                        BlockState cur = level.getBlockState(mut);
                        if (cur.isAir() || cur.is(Blocks.CHERRY_LEAVES)) {
                            level.setBlock(mut, CHERRY_LEAVES, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
        // Hidden soft pink-white light (`shroomlight` / `sea_lantern`) tucked strictly inside the leaves!
        set(level, mut, cx, cy, cz, hiddenLight, clip);
        // Trailing hanging cherry leaf wisps around the outer canopy rim
        for (int dx = minDx; dx <= maxDx; dx++) {
            for (int dz = minDz; dz <= maxDz; dz++) {
                double edge = Math.hypot(dx / (double) rx, dz / (double) rz);
                int h = posHash(cx + dx * 3, cz + dz * 5);
                if (edge > 0.65 && edge < 1.02 && (h & 7) == 0) {
                    int drop = 1 + (h & 1);
                    for (int k = 1; k <= drop; k++) {
                        setIfAir(level, mut, cx + dx, cy - ry - k + 1, cz + dz, CHERRY_LEAVES, clip);
                    }
                }
            }
        }
    }

    /**
     * South Entrance — Weathered **9-block tall** traditional Torii Gate at `(0, 0, +32)`:
     * - Pillars: `stripped_dark_oak_log` & `stripped_crimson_hyphae`
     * - Curved crossbeams (`Nuki` & `Kasagi`): `polished_deepslate` & `polished_blackstone`
     * - Flanked by two stone `soul_lantern` posts!
     */
    private static void buildToriiGate(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                       int ox, int oy, int tz, @Nullable BoundingBox clip) {
        if (!intersectsXZ(clip, ox, tz, 9, 4)) return;

        // Twin weathered stone pillar plinths at x = -4 and x = +4 (y + 1 .. y + 8)
        for (int side : new int[]{-4, +4}) {
            int px = ox + side;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    set(level, mut, px + dx, oy, tz + dz, POLISHED_DEEPSLATE, clip);
                }
            }
            set(level, mut, px, oy + 1, tz, POLISHED_BLACKSTONE, clip);
            set(level, mut, px, oy + 2, tz, POLISHED_DEEPSLATE, clip);
            // Stripped dark-oak & stripped crimson-hyphae pillars (y + 3 .. y + 7)
            for (int y = 3; y <= 7; y++) {
                set(level, mut, px, oy + y, tz, (y == 3 || y == 7) ? STRIPPED_DARK_OAK_LOG : STRIPPED_CRIMSON_HYPHAE, clip);
            }
            // Flanking stone lantern posts (`soul_lantern`)
            int lx = ox + side + (side < 0 ? -2 : +2);
            set(level, mut, lx, oy + 1, tz + 1, MOSSY_BRICKS, clip);
            set(level, mut, lx, oy + 2, tz + 1, MOSSY_WALL, clip);
            set(level, mut, lx, oy + 3, tz + 1, SOUL_LANTERN, clip);
        }

        // Lower tie-beam (`Nuki`, y + 6, polished_deepslate & stripped_dark_oak_log)
        BlockState logX = STRIPPED_DARK_OAK_LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int dx = -6; dx <= 6; dx++) {
            set(level, mut, ox + dx, oy + 6, tz, (Math.abs(dx) == 6) ? POLISHED_DEEPSLATE_SLAB_TOP : logX, clip);
        }
        // Central carved shrine tablet (`Gakuzuka`) & hanging `soul_lantern`
        set(level, mut, ox, oy + 7, tz, CHISELED_BLACKSTONE, clip);
        set(level, mut, ox, oy + 5, tz, HANGING_SOUL_LANTERN, clip);

        // Upper main lintel beam (`Kasagi`, y + 8 .. y + 9, curved `polished_deepslate` & `polished_blackstone`!)
        for (int dx = -7; dx <= 7; dx++) {
            set(level, mut, ox + dx, oy + 8, tz, POLISHED_DEEPSLATE, clip);
            if (Math.abs(dx) <= 6) {
                set(level, mut, ox + dx, oy + 8, tz - 1, POLISHED_DEEPSLATE_SLAB_TOP, clip);
                set(level, mut, ox + dx, oy + 8, tz + 1, POLISHED_DEEPSLATE_SLAB_TOP, clip);
                set(level, mut, ox + dx, oy + 9, tz, (Math.abs(dx) <= 4) ? BLACKSTONE_SLAB : POLISHED_BLACKSTONE, clip);
            }
        }
        // Curved upturned wing tips reaching exact 9-block height (`oy + 9`) at x = ±7, ±8!
        BlockState stairEast = Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM);
        BlockState stairWest = Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM);
        set(level, mut, ox - 7, oy + 9, tz, stairWest, clip);
        set(level, mut, ox + 7, oy + 9, tz, stairEast, clip);
        set(level, mut, ox - 8, oy + 9, tz, DEEPSLATE_SLAB, clip);
        set(level, mut, ox + 8, oy + 9, tz, DEEPSLATE_SLAB, clip);
    }

    /**
     * Perimeter Framing (`R = 30..34`):
     * - Low **1.5-block weathered stone walls** (`mossy_stone_brick_wall` + slab cap at `R = 33.4..34.4`)
     *   ringing the outer edge while keeping the South Torii entrance wide open!
     * - **12 Traditional Stone Lantern Pillars (Toro)** spaced evenly around the outer edge.
     */
    private static void buildPerimeterWallsAndLanterns(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                                       int ox, int oy, int oz, @Nullable BoundingBox clip) {
        int outerR = ARENA_RADIUS + 1;
        int minDx = clip == null ? -outerR : Math.max(-outerR, clip.minX() - ox);
        int maxDx = clip == null ? outerR : Math.min(outerR, clip.maxX() - ox);
        int minDz = clip == null ? -outerR : Math.max(-outerR, clip.minZ() - oz);
        int maxDz = clip == null ? outerR : Math.min(outerR, clip.maxZ() - oz);

        // 1. Low 1.5-block weathered stone wall ring right at R = 33.4..34.4 (leaving inner R <= 32 100% open!)
        for (int dx = minDx; dx <= maxDx; dx++) {
            for (int dz = minDz; dz <= maxDz; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist < ARENA_RADIUS - 0.55 || dist > ARENA_RADIUS + 0.45) continue;
                // Keep South Torii entrance wide open (|dx| <= 7, dz > 26)
                if (Math.abs(dx) <= 7 && dz > 26) continue;

                int wx = ox + dx;
                int wz = oz + dz;
                int h = posHash(dx, dz);
                BlockState wall = ((h & 3) == 0) ? DEEPSLATE_WALL : MOSSY_WALL;
                set(level, mut, wx, oy + 1, wz, wall, clip);
                // Alternate weathered slab cap at y + 2 for an authentic 1.5-block broken graveyard wall silhouette
                if ((h & 3) != 0) {
                    set(level, mut, wx, oy + 2, wz, ((h & 1) == 0) ? STONE_SLAB : DEEPSLATE_SLAB, clip);
                }
            }
        }

        // 2. 12 Stone Lantern Pillars spaced evenly around R = 33.5
        int count = 14;
        for (int i = 0; i < count; i++) {
            double ang = (i / (double) count) * Math.PI * 2.0;
            int dx = (int) Math.round(Math.sin(ang) * (ARENA_RADIUS - 0.2));
            int dz = (int) Math.round(Math.cos(ang) * (ARENA_RADIUS - 0.2));
            if (Math.abs(dx) <= 7 && dz > 26) continue; // Skip Torii doorway

            int wx = ox + dx, wz = oz + dz;
            if (!intersectsXZ(clip, wx, wz, 1, 1)) continue;
            set(level, mut, wx, oy, wz, POLISHED_DEEPSLATE, clip);
            set(level, mut, wx, oy + 1, wz, MOSSY_BRICKS, clip);
            set(level, mut, wx, oy + 2, wz, MOSSY_WALL, clip);
            set(level, mut, wx, oy + 3, wz, (i % 2 == 0) ? SOUL_LANTERN : LANTERN, clip);
            set(level, mut, wx, oy + 4, wz, STONE_SLAB, clip);
        }
    }

    private static void buildMediumSakuraTree(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                              int tx, int ty, int tz, int height, int seed,
                                              @Nullable BoundingBox clip) {
        if (!intersectsXZ(clip, tx, tz, 6, 6)) return;
        int leanX = ((seed & 1) == 0 ? 1 : -1);
        int leanZ = ((seed & 2) == 0 ? 1 : -1);
        for (int y = 0; y <= height; y++) {
            int sx = (y > height / 2) ? leanX : 0;
            int sz = (y > height - 3) ? leanZ : 0;
            set(level, mut, tx + sx, ty + y, tz + sz, CHERRY_LOG, clip);
            if (y == 0) {
                set(level, mut, tx + 1, ty, tz, CHERRY_WOOD, clip);
                set(level, mut, tx - 1, ty, tz, CHERRY_WOOD, clip);
            }
        }
        placeCanopyCluster(level, mut, tx + leanX, ty + height, tz + leanZ, 4, 3, 4, SHROOMLIGHT, clip);
        placeCanopyCluster(level, mut, tx - leanX * 2, ty + height - 2, tz - leanZ, 3, 2, 3, SEA_LANTERN, clip);
    }

    private static void scatterOuterPetals(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                           int ox, int oy, int oz, @Nullable BoundingBox clip) {
        int outerR = FLATTEN_RADIUS + 3;
        int minDx = clip == null ? -outerR : Math.max(-outerR, clip.minX() - ox);
        int maxDx = clip == null ? outerR : Math.min(outerR, clip.maxX() - ox);
        int minDz = clip == null ? -outerR : Math.max(-outerR, clip.minZ() - oz);
        int maxDz = clip == null ? outerR : Math.min(outerR, clip.maxZ() - oz);

        for (int dx = minDx; dx <= maxDx; dx++) {
            for (int dz = minDz; dz <= maxDz; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist <= ARENA_RADIUS + 0.8 || dist > outerR) continue;
                int h = posHash(dx * 11, dz * 13);
                if ((h & 5) != 0) continue;
                int wx = ox + dx, wz = oz + dz;
                if (clip != null && !clip.isInside(wx, oy + 1, wz)) continue;
                mut.set(wx, oy, wz);
                BlockState below = level.getBlockState(mut);
                if (below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.MOSS_BLOCK)) {
                    mut.set(wx, oy + 1, wz);
                    if (level.getBlockState(mut).isAir()) {
                        int amount = 1 + Math.floorMod(h >> 3, 4);
                        Direction dir = Direction.from2DDataValue(Math.floorMod(h >> 5, 4));
                        BlockState petals = Blocks.PINK_PETALS.defaultBlockState()
                                .setValue(PinkPetalsBlock.AMOUNT, amount)
                                .setValue(PinkPetalsBlock.FACING, dir);
                        level.setBlock(mut, petals, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static boolean intersectsXZ(@Nullable BoundingBox clip, int cx, int cz, int halfX, int halfZ) {
        if (clip == null) return true;
        return clip.maxX() >= cx - halfX && clip.minX() <= cx + halfX
                && clip.maxZ() >= cz - halfZ && clip.minZ() <= cz + halfZ;
    }

    private static void set(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                            int wx, int wy, int wz, BlockState state, @Nullable BoundingBox clip) {
        if (clip != null && !clip.isInside(wx, wy, wz)) return;
        mut.set(wx, wy, wz);
        BlockState existing = level.getBlockState(mut);
        if (existing == state) return;
        if (state == AIR && existing.isAir()) return;
        level.setBlock(mut, state, Block.UPDATE_CLIENTS);
    }

    private static void setIfAir(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                 int wx, int wy, int wz, BlockState state, @Nullable BoundingBox clip) {
        if (clip != null && !clip.isInside(wx, wy, wz)) return;
        mut.set(wx, wy, wz);
        if (level.getBlockState(mut).isAir()) {
            level.setBlock(mut, state, Block.UPDATE_CLIENTS);
        }
    }

    private static void clearColumn(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                    int wx, int wz, int yFrom, int yTo, @Nullable BoundingBox clip) {
        int y0 = clip == null ? yFrom : Math.max(yFrom, clip.minY());
        int y1 = clip == null ? yTo : Math.min(yTo, clip.maxY());
        for (int wy = y0; wy <= y1; wy++) {
            mut.set(wx, wy, wz);
            if (!level.getBlockState(mut).isAir()) {
                level.setBlock(mut, AIR, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static int posHash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }
}

package com.abyssalrpg.structure;

import com.abyssalrpg.block.MythicSummonAltarBlock;
import com.abyssalrpg.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import static com.abyssalrpg.structure.OverworldStructureBuilder.*;

/**
 * Boss-Model-Matched Colossal Temples (Part A: Bosses 0..3):
 *   0. FENRIR        — Bạch Lang Phong Băng Đàn (Snow-White Quartz/Calcite, Pale Blue-Ice, Mint-Jade Verdant Glow — ZERO Emerald Blocks!)
 *   1. SPIRIT HYDRA  — U Linh Tứ Thủ Điện (Abyssal Slate, Spectral Bone & Blazing Soul-Cyan with 4 Grounded Sculpted Hydra Necks & Bridge Gates)
 *   2. JÖRMUNGANDR   — Hắc Xà Cổ Độc Đàn (Obsidian, Void Amethyst, Toxic Venom Canals, 3 Fanged Gatehouses & Grounded 74b King-Cobra Hood)
 *   3. LEVIATHAN     — Thủy Nhiệt Hải Vực Cung (Deep Ocean Prismarine, Watertight 3D Spherical Ribbed Dome, Sea-Bridge Gates & Magma Chimneys)
 */
final class BossTemplesPartA {
    private BossTemplesPartA() {}

    // =========================================================================
    // 0. FENRIR (Fel — Bạch Lang Thần Gió & Băng)
    //    Palette matched to fenrir_boss.png (#D8F0F0, #F0F0F0, #A8D8F0) + glowmask (#60F090 mint-emerald)
    //    WITHOUT any Emerald Blocks: uses Verdant Froglight + Waxed Weathered Cut Copper + Lime Concrete + Lime Stained Glass!
    //    Architecture: Grounded 3-Layer Snow-White Glacier Sanctum with continuous 15b Glacial Parapet Gallery linking all 12 Wolf-Mane Crests,
    //    Twin Stepped South Wolf-Fang Gatehouse Piers, Grounded 54b Howling White-Wolf Chest/Neck/Head Statue, Reliquary Shrines & Frosted Pines!
    // =========================================================================
    static void buildFenrirSanctum(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                   int ox, int oy, int oz, BoundingBox clip, RandomSource rand) {
        BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState();
        BlockState calcite = Blocks.CALCITE.defaultBlockState();
        BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        BlockState diorite = Blocks.POLISHED_DIORITE.defaultBlockState();
        BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
        BlockState blueIce = Blocks.BLUE_ICE.defaultBlockState();
        BlockState iceGlass = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        // Mint-Emerald Gale palette replacing EMERALD_BLOCK with matching vibrant mint-jade architectural & luminous blocks!
        BlockState mintGlow = Blocks.VERDANT_FROGLIGHT.defaultBlockState();
        BlockState mintCopper = Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState();
        BlockState mintConcrete = Blocks.LIME_CONCRETE.defaultBlockState();
        BlockState mintGlass = Blocks.LIME_STAINED_GLASS.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState deepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState spruceLog = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState spruceLeaves = Blocks.SPRUCE_LEAVES.defaultBlockState();

        fillFoundation(level, mut, ox, oy, oz, -66, 66, -66, 66, 16, packedIce, clip);

        // 1. Gleaming Snow-White & Pale-Ice Circular Wind-Rune Sanctum Floor (weighted 5-block frost masonry, zero empty monotone!)
        int x0 = clampMinX(-64, ox, clip), x1 = clampMaxX(64, ox, clip);
        int z0 = clampMinZ(-64, oz, clip), z1 = clampMaxZ(64, oz, clip);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double r = Math.hypot(x, z);
                if (r > 63.5) continue;
                clearColumn(level, mut, ox + x, oz + z, oy + 1, oy + 78, clip);
                double ang = Math.atan2(z, x);
                boolean runeRing = Math.abs(r - 16.0) < 0.9 || Math.abs(r - 32.0) < 0.9 || Math.abs(r - 44.0) < 1.0;
                boolean windSpiral = Math.abs(Math.sin(ang * 4.0 + r * 0.16)) > 0.96 && r > 12.0 && r < 43.0;
                boolean starSpoke = (Math.abs(Math.sin(ang * 4.0)) < 0.05) && r > 10.0 && r < 44.0;
                boolean southRoad = (z > 42 && Math.abs(x) <= 10);

                if (r <= 44.5) {
                    if (runeRing) {
                        // Luminous mint-emerald gale magic inlaid flush in the floor (Lime Stained Glass over Verdant Froglight!)
                        set(level, mut, ox + x, oy - 1, oz + z, ((x + z) % 3 == 0 ? seaLantern : mintGlow), clip);
                        set(level, mut, ox + x, oy, oz + z, ((x + z) % 4 == 0 ? mintCopper : mintGlass), clip);
                    } else if (windSpiral || starSpoke) {
                        set(level, mut, ox + x, oy, oz + z, ((x + z) % 5 == 0 ? mintCopper : blueIce), clip);
                    } else if (r < 12.0) {
                        set(level, mut, ox + x, oy, oz + z, ((x + z) & 1) == 0 ? quartz : calcite, clip);
                    } else {
                        BlockState fl = pickWeightedStone(ox + x, oy, oz + z, calcite, quartz, snow, packedIce, diorite);
                        set(level, mut, ox + x, oy, oz + z, fl, clip);
                    }
                } else if (southRoad) {
                    // Grand Carved Frost-Mint Entrance Avenue (`z = 43..63`)
                    int ax = Math.abs(x);
                    if (ax == 10) {
                        set(level, mut, ox + x, oy, oz + z, mintCopper, clip);
                        set(level, mut, ox + x, oy + 1, oz + z, ((z % 3 == 0) ? mintGlow : quartz), clip);
                        set(level, mut, ox + x, oy + 2, oz + z, ((z % 3 == 0) ? mintCopper : blueIce), clip);
                    } else if (ax == 9) {
                        set(level, mut, ox + x, oy - 1, oz + z, mintGlow, clip);
                        set(level, mut, ox + x, oy, oz + z, mintGlass, clip);
                    } else if (ax <= 3) {
                        set(level, mut, ox + x, oy, oz + z, ((x + z) % 3 == 0 ? blueIce : packedIce), clip);
                    } else {
                        set(level, mut, ox + x, oy, oz + z, pickWeightedStone(ox + x, oy, oz + z, quartz, calcite, snow, diorite, packedIce), clip);
                    }
                } else if (r <= 55.5) {
                    // Continuous Sculpted 3-Layer Glacial Parapet Gallery Wall (`r = 45..55`, height `14b`) uniting all 12 Wolf-Mane Crests!
                    // Leaves North Wolf Shrine footprint (`z < -42 && |x| <= 16`) neatly blended into the statue pedestal!
                    boolean northShrine = (z < -40 && Math.abs(x) <= 16);
                    int wallH = northShrine ? 4 : (r >= 47.0 && r <= 52.5 ? 14 : 6);
                    boolean arcadeBay = !northShrine && (r >= 47.5 && r <= 51.5) && (Math.abs(Math.sin(ang * 12.0)) > 0.42);
                    for (int y = 0; y <= wallH; y++) {
                        if (arcadeBay && y >= 5 && y <= 11) {
                            // Recessed glowing ice-mint gallery window (`r ~ 49.5`)
                            if (Math.abs(r - 49.8) < 0.75) {
                                set(level, mut, ox + x, oy + y, oz + z, (y == 8 ? mintGlow : (y % 2 == 0 ? iceGlass : mintGlass)), clip);
                            }
                            continue;
                        }
                        BlockState st;
                        if (y == wallH && wallH >= 14) {
                            st = ((x + z) % 4 == 0) ? mintCopper : blueIce;
                        } else if (y == 4 || y == 12) {
                            st = mintCopper;
                        } else {
                            st = pickWeightedStone(ox + x, oy + y, oz + z, calcite, quartz, packedIce, snow, diorite);
                        }
                        set(level, mut, ox + x, oy + y, oz + z, st, clip);
                    }
                } else {
                    // Sloped outer glacial snowdrift embankment (`r = 56..63`) grounding seamlessly into terrain
                    int driftH = Math.max(0, (int) Math.round((63.5 - r) * 0.75));
                    for (int y = 0; y <= driftH; y++) {
                        BlockState st = (y == driftH) ? snow : pickWeightedStone(ox + x, oy + y, oz + z, packedIce, calcite, snow, diorite, quartz);
                        set(level, mut, ox + x, oy + y, oz + z, st, clip);
                    }
                }
            }
        }

        // 2. TWELVE SWEPT-BACK SPIKED WOLF-MANE ICE CRESTS rising seamlessly out of the Glacial Parapet Gallery!
        for (int i = 0; i < 12; i++) {
            double ang = i * (Math.PI / 6.0);
            if (Math.abs(Math.cos(ang)) < 0.25) continue;
            double ux = Math.cos(ang), uz = Math.sin(ang);
            double tx = -uz, tz = ux;
            int peakH = 38 + (i % 3) * 8;
            for (int step = 0; step <= 26; step++) {
                double frac = step / 26.0;
                double radDist = 48.0 + frac * 11.0;
                double swirl = Math.sin(frac * Math.PI) * 3.5;
                int bx = (int) Math.round(ux * radDist + tx * swirl);
                int bz = (int) Math.round(uz * radDist + tz * swirl);
                int by = 4 + (int) Math.round(frac * peakH);
                int thick = (step < 10) ? 2 : (step < 21 ? 1 : 0);
                BlockState st = (step >= 23) ? mintGlow : (step % 4 == 0 ? blueIce : (step % 2 == 0 ? quartz : packedIce));
                drawSphereBlob(level, mut, ox + bx, oy + by, oz + bz, thick, st, clip);
                if (step == 14) {
                    set(level, mut, ox + bx, oy + by + 2, oz + bz, mintConcrete, clip);
                    set(level, mut, ox + bx, oy + by + 3, oz + bz, mintGlow, clip);
                }
            }
        }

        // 3. MONUMENTAL SOUTH WOLF-FANG GATEHOUSE (`z = +46..+54`): Twin Stepped Piers + Curved Fangs + Anchored Mint-Gale Arch!
        if (intersectsXZ(clip, ox, oz + 49, 22, 12)) {
            // Twin Heavy 3-Layer Glacial Gatehouse Piers grounding the Giant Wolf Fangs (`x = +-15, z = +45..+51, y = 1..18`)
            for (int side : new int[]{-1, 1}) {
                int px = side * 15;
                for (int y = 1; y <= 18; y++) {
                    int rx = (y <= 6 || y == 18) ? 4 : 3;
                    int rz = (y <= 6 || y == 18) ? 4 : 3;
                    for (int dx = -rx; dx <= rx; dx++) {
                        for (int dz = -rz; dz <= rz; dz++) {
                            if (Math.abs(dx) == rx && Math.abs(dz) == rz) continue;
                            BlockState st = (y == 7 || y == 18) ? mintCopper
                                    : (y >= 10 && y <= 15 && (dx == 0 || dz == 0) && (Math.abs(dx) == rx || Math.abs(dz) == rz)) ? mintGlow
                                    : pickWeightedStone(ox + px + dx, oy + y, oz + 48 + dz, quartz, calcite, packedIce, blueIce, snow);
                            set(level, mut, ox + px + dx, oy + y, oz + 48 + dz, st, clip);
                        }
                    }
                }
                // Sweeping Giant Sculpted White-Wolf Fang Arch curving inward from the pier top to meet at y = 38!
                for (int t = 0; t <= 36; t++) {
                    double frac = t / 36.0;
                    int fx = side * (int) Math.round(15.0 - frac * 11.5);
                    int fy = 14 + (int) Math.round(Math.sin(frac * Math.PI * 0.62) * 26.0);
                    int fz = 48 + (int) Math.round(Math.sin(frac * Math.PI) * 2.5);
                    int r = (t < 14) ? 2 : (t < 28 ? 1 : 0);
                    BlockState st = (t >= 31) ? mintGlow : (t % 4 == 0 ? mintCopper : (t % 2 == 0 ? quartz : blueIce));
                    drawSphereBlob(level, mut, ox + fx, oy + fy, oz + fz, r, st, clip);
                }
            }
            // Curved Structural Ice-Mint Arch Bridge connecting both Fang Tips cleanly to the Central Gale Star Crest (zero floating!)
            for (int ax = -8; ax <= 8; ax++) {
                int ay = 37 + (int) Math.round((1.0 - (ax * ax) / 64.0) * 5.0);
                set(level, mut, ox + ax, oy + ay, oz + 48, (Math.abs(ax) % 2 == 0 ? mintCopper : blueIce), clip);
                set(level, mut, ox + ax, oy + ay - 1, oz + 48, (Math.abs(ax) <= 2 ? mintGlow : quartz), clip);
            }
            // Sculpted Mint-Gale Star Crest anchored solidly atop the connecting arch (`y = 37..47`)
            for (int d = -4; d <= 4; d++) {
                set(level, mut, ox + d, oy + 42, oz + 48, (Math.abs(d) <= 1 ? mintGlow : mintGlass), clip);
                set(level, mut, ox, oy + 42 + d, oz + 48, (Math.abs(d) <= 1 ? mintGlow : mintConcrete), clip);
            }
            // 3 Pairs of Sculpted Frost-Gale Brazier Pillars lining the South Grand Entrance Avenue!
            for (int side : new int[]{-1, 1}) {
                for (int bz : new int[]{42, 54, 61}) {
                    placeBrazierPillar(level, mut, ox + side * 12, oy + 1, oz + bz, clip,
                            7, quartz, packedIce, mintCopper, mintGlow, mintGlass);
                }
            }
        }

        // 4. GROUNDED COLOSSAL 54-BLOCK WHITE-WOLF HOWLING STATUE & CRESCENT MOON SHRINE on the North Rim (`z = -50`)!
        if (intersectsXZ(clip, ox, oz - 50, 24, 20)) {
            // 4A. Massive Sculpted Snow-White Wolf Chest, Broad Neck & Tiered Glacial Shrine Pedestal (`y = 1..22`, ZERO floating head!)
            for (int dx = -13; dx <= 13; dx++) {
                int ax = Math.abs(dx);
                for (int dz = -10; dz <= 8; dz++) {
                    for (int y = 1; y <= 22; y++) {
                        double taper = 1.0 - (y / 28.0) * 0.30;
                        if (Math.hypot(dx / (13.0 * taper), (dz + 1.0) / (9.0 * taper)) > 1.0) continue;
                        // Recessed Glowing Gale-Shrine Niche carved into the front chest base (`dz >= 4, y = 2..11, |dx| <= 4`)
                        if (dz >= 4 && y >= 2 && y <= 11 && ax <= 4) {
                            if (dz == 4) {
                                set(level, mut, ox + dx, oy + y, oz - 48 + dz,
                                        (ax <= 1 && y >= 4 && y <= 9 ? mintGlow : mintGlass), clip);
                            } else if (ax == 4 || y == 11) {
                                set(level, mut, ox + dx, oy + y, oz - 48 + dz, mintCopper, clip);
                            }
                            continue;
                        }
                        BlockState st = (y == 1 || y == 13) ? mintCopper
                                : pickWeightedStone(ox + dx, oy + y, oz - 48 + dz, quartz, calcite, snow, packedIce, blueIce);
                        set(level, mut, ox + dx, oy + y, oz - 48 + dz, st, clip);
                    }
                }
            }
            // Sweeping Pale-Blue Ice Crescent Moon halo soaring behind Fenrir's Statue (`y = 24..68`, anchored into pedestal!)
            for (int i = -26; i <= 26; i++) {
                double a = (i / 26.0) * (Math.PI * 0.78);
                int mx = (int) Math.round(Math.sin(a) * 20.0);
                int my = 46 - (int) Math.round(Math.cos(a) * 19.0);
                drawSphereBlob(level, mut, ox + mx, oy + my, oz - 56, (Math.abs(i) < 18 ? 2 : 1),
                        (Math.abs(i) % 4 == 0 ? mintGlow : (Math.abs(i) % 2 == 0 ? iceGlass : blueIce)), clip);
            }
            // 4B. Sculpted Snow-White Wolf Head + Pointed Ears + Blazing Mint-Jade Eyes (`y = 16..42`, solidly joined to neck!)
            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -8; dz <= 10; dz++) {
                    for (int y = 16; y <= 42; y++) {
                        double dy = (y - 29.0) / 12.5;
                        double snoutWidth = (dz > 2) ? 6.0 : 10.2;
                        double d = Math.hypot(dx / snoutWidth, Math.hypot(dy, (dz - 1.0) / 9.5));
                        if (d > 1.02 || d < 0.70) continue;
                        if (dz > 4 && y < 27 && y > 20 && Math.abs(dx) <= 4) continue; // open howling wolf jaw
                        boolean wolfEye = (Math.abs(dx) >= 5 && Math.abs(dx) <= 8 && y >= 31 && y <= 34 && dz >= 2 && dz <= 6);
                        BlockState st = wolfEye ? mintConcrete
                                : pickWeightedStone(ox + dx, oy + y, oz - 48 + dz, quartz, calcite, snow, packedIce, diorite);
                        set(level, mut, ox + dx, oy + y, oz - 48 + dz, st, clip);
                        if (wolfEye) {
                            set(level, mut, ox + dx, oy + y, oz - 47 + dz, mintGlow, clip);
                        }
                    }
                }
            }
            // Tall Pointed Wolf Ears soaring to `y = 56`
            for (int side : new int[]{-1, 1}) {
                for (int t = 0; t <= 16; t++) {
                    int ex = side * (7 + t / 3);
                    int ey = 40 + t;
                    int ez = -50 - t / 4;
                    drawSphereBlob(level, mut, ox + ex, oy + ey, oz + ez, (t < 10 ? 2 : 1),
                            (t > 12 ? blueIce : quartz), clip);
                }
            }
            // Sharp Wolf Fangs
            for (int fx : new int[]{-3, 3}) {
                for (int y = 23; y <= 28; y++) {
                    set(level, mut, ox + fx, oy + y, oz - 40, snow, clip);
                }
            }
        }

        // 5. EIGHT SCULPTED WIND-RUNE BRAZIER OBELISKS ringing `r = 38` (keeps inner `68b` arena completely open for leaps!)
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI / 4.0) + (Math.PI / 8.0);
            int bx = (int) Math.round(Math.cos(ang) * 38.0);
            int bz = (int) Math.round(Math.sin(ang) * 38.0);
            placeBrazierPillar(level, mut, ox + bx, oy + 1, oz + bz, clip,
                    8, calcite, quartz, mintCopper, mintGlow, mintGlass);
        }

        // 6. SIX HAND-SCULPTED FROSTED SNOW-PINE TREES organically landscaped around the outer glacier rim (`r = 59..63`)
        int[][] pineCoords = {{-54, 30}, {54, 30}, {-58, -14}, {58, -14}, {-40, -48}, {40, -48}};
        for (int i = 0; i < pineCoords.length; i++) {
            int tx = ox + pineCoords[i][0];
            int tz = oz + pineCoords[i][1];
            if (!intersectsXZ(clip, tx, tz, 5, 5)) continue;
            int trunkH = 9 + (i % 3) * 2;
            for (int y = 0; y <= trunkH; y++) {
                set(level, mut, tx, oy + y, tz, spruceLog, clip);
            }
            for (int ly = 4; ly <= trunkH + 3; ly++) {
                int rad = (ly <= 6) ? 3 : (ly <= trunkH ? 2 : (ly <= trunkH + 1 ? 1 : 0));
                for (int dx = -rad; dx <= rad; dx++) {
                    for (int dz = -rad; dz <= rad; dz++) {
                        if (rad >= 2 && Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                        if (dx == 0 && dz == 0 && ly <= trunkH) continue;
                        BlockState leaf = (ly >= trunkH + 2 || (Math.abs(dx) + Math.abs(dz) == rad && (ly & 1) == 0))
                                ? snow : spruceLeaves;
                        set(level, mut, tx + dx, oy + ly, tz + dz, leaf, clip);
                    }
                }
            }
        }

        // Central Frost-Quartz Wind Dais + Fenrir Altar (uses mintGlow instead of Emerald Block!)
        buildSteppedDais(level, mut, ox, oy, oz, clip, 8, 3, quartz, blueIce, mintGlow);
        placeAltar(level, mut, ox, oy + 4, oz, clip, MythicSummonAltarBlock.GOD_FENRIR);

        // 6 Outer Guard Spawners & 4 Sculpted Glacial Reliquary Chest Shrines
        placeSpawnerCage(level, mut, ox - 36, oy + 1, oz + 20, clip, EntityType.STRAY, rand, blueIce);
        placeSpawnerCage(level, mut, ox + 36, oy + 1, oz + 20, clip, EntityType.STRAY, rand, blueIce);
        placeSpawnerCage(level, mut, ox - 36, oy + 1, oz - 20, clip, EntityType.VINDICATOR, rand, quartz);
        placeSpawnerCage(level, mut, ox + 36, oy + 1, oz - 20, clip, EntityType.VINDICATOR, rand, quartz);
        placeSpawnerCage(level, mut, ox - 20, oy + 1, oz - 38, clip, EntityType.STRAY, rand, deepslate);
        placeSpawnerCage(level, mut, ox + 20, oy + 1, oz - 38, clip, EntityType.STRAY, rand, deepslate);

        placeRelicChestShrine(level, mut, ox - 18, oy + 1, oz + 36, clip, 3, rand, calcite, quartz, mintCopper, mintGlow);
        placeRelicChestShrine(level, mut, ox + 18, oy + 1, oz + 36, clip, 3, rand, calcite, quartz, mintCopper, mintGlow);
        placeRelicChestShrine(level, mut, ox - 24, oy + 1, oz - 32, clip, 3, rand, calcite, quartz, mintCopper, mintGlow);
        placeRelicChestShrine(level, mut, ox + 24, oy + 1, oz - 32, clip, 3, rand, calcite, quartz, mintCopper, mintGlow);
    }

    // =========================================================================
    // 1. SPIRIT HYDRA (Tứ Thủ Oan Hồn — 4-Headed Spectral Titan, 11.9W x 15.3H x 41.5L!)
    //    Palette matched to spirit_hydra.png (#D8F0F0 bone-white, #181830 indigo-slate, #48F0F0 soul-cyan)!
    //    Architecture: Fortified 3-Layer Spectral Necropolis Wall (y = 1..12), 4 Arched Bone-Rib Bridge Gatehouses,
    //    Lantern-Lined Spirit Moat Causeways, 4 Grounded Moat-Pedestal Hydra Necks (68b high) & Spectral Reliquaries!
    // =========================================================================
    static void buildSpiritHydraCitadel(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                        int ox, int oy, int oz, BoundingBox clip, RandomSource rand) {
        BlockState deepslate = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState slateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState crackedSlate = Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
        BlockState darkSlate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState basalt = Blocks.POLISHED_BASALT.defaultBlockState();
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState soulSoil = Blocks.SOUL_SOIL.defaultBlockState();
        BlockState soulFire = Blocks.SOUL_FIRE.defaultBlockState();
        BlockState soulLantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState hangSoulLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState cyanGlass = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
        BlockState cyanCore = Blocks.CYAN_CONCRETE.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();

        fillFoundation(level, mut, ox, oy, oz, -66, 66, -66, 66, 14, darkSlate, clip);

        // 1. Dark Spirit-Water Moat + Fortified 3-Layer Spectral Necropolis Rim Wall + Massive 86x86 Weighted Arena Floor!
        int x0 = clampMinX(-66, ox, clip), x1 = clampMaxX(66, ox, clip);
        int z0 = clampMinZ(-66, oz, clip), z1 = clampMaxZ(66, oz, clip);
        for (int x = x0; x <= x1; x++) {
            int ax = Math.abs(x);
            for (int z = z0; z <= z1; z++) {
                int az = Math.abs(z);
                int oct = Math.max(Math.max(ax, az), (ax + az) * 7 / 10);
                if (oct > 64) continue;
                clearColumn(level, mut, ox + x, oz + z, oy + 1, oy + 78, clip);
                double r = Math.hypot(x, z);
                boolean bridge = (ax <= 7 || az <= 7); // 15-block-wide grand spirit causeways on all 4 sides!

                if (oct >= 60) {
                    // Fortified 3-Layer Spectral Necropolis Outer Wall (`oct = 60..64`, height `12b`, zero bare 2b curb!)
                    set(level, mut, ox + x, oy, oz + z, darkSlate, clip);
                    if (!bridge) {
                        boolean buttress = ((x + z) % 8 == 0);
                        int wallH = buttress ? 13 : ((oct == 64 || oct == 60) ? 10 : 12);
                        for (int y = 1; y <= wallH; y++) {
                            // Recessed glowing Soul-Cyan lancets along the middle plane (`oct == 62`)
                            if (!buttress && oct == 62 && y >= 4 && y <= 8 && ((x + z) % 4 == 0)) {
                                set(level, mut, ox + x, oy + y, oz + z, (y == 6 ? seaLantern : cyanGlass), clip);
                                continue;
                            }
                            if (!buttress && (oct == 60 || oct == 64) && y >= 5 && y <= 7 && ((x + z) % 4 == 0)) {
                                set(level, mut, ox + x, oy + y, oz + z, bars, clip);
                                continue;
                            }
                            BlockState st = (y == wallH) ? (buttress ? bone : darkSlate)
                                    : (y == 3 || y == 9 ? bone : pickWeightedStone(ox + x, oy + y, oz + z, deepslate, slateBricks, darkSlate, crackedSlate, basalt));
                            set(level, mut, ox + x, oy + y, oz + z, st, clip);
                        }
                        if (buttress && oct == 62) {
                            set(level, mut, ox + x, oy + wallH + 1, oz + z, soulSoil, clip);
                            set(level, mut, ox + x, oy + wallH + 2, oz + z, soulFire, clip);
                        }
                    }
                } else if (oct <= 43) {
                    // Colossal 86-block-wide Open Spectral Arena Floor (weighted 5-block dark slate + glowing Soul-Cyan circles!)
                    boolean soulRing = Math.abs(r - 15.0) < 0.9 || Math.abs(r - 30.0) < 1.0 || oct == 42;
                    boolean boneRay = (Math.abs(ax - az) <= 1) && r > 12.0 && r < 42.0;
                    BlockState fl;
                    if (soulRing) {
                        fl = ((x + z) % 3 == 0) ? seaLantern : cyanGlass;
                        if (fl == cyanGlass) {
                            set(level, mut, ox + x, oy - 1, oz + z, seaLantern, clip);
                        }
                    } else if (boneRay) {
                        fl = bone;
                    } else {
                        fl = pickWeightedStone(ox + x, oy, oz + z, deepslate, slateBricks, darkSlate, crackedSlate, basalt);
                    }
                    set(level, mut, ox + x, oy, oz + z, fl, clip);
                    // Low Sculpted Bone-Slate Arena Rim Balustrade along `oct == 43` (outside the 4 grand bridges!)
                    if (oct == 43 && !bridge) {
                        set(level, mut, ox + x, oy + 1, oz + z, darkSlate, clip);
                        set(level, mut, ox + x, oy + 2, oz + z, ((x + z) % 3 == 0 ? bone : deepslate), clip);
                        if ((x + z) % 6 == 0) {
                            set(level, mut, ox + x, oy + 3, oz + z, bone, clip);
                            set(level, mut, ox + x, oy + 4, oz + z, soulLantern, clip);
                        }
                    }
                } else if (bridge) {
                    // Grand Moat Bridges with Carved Side Parapets & Hanging Soul-Lantern Posts!
                    BlockState fl = (ax == 7 || az == 7) ? bone : pickWeightedStone(ox + x, oy, oz + z, darkSlate, deepslate, slateBricks, basalt, crackedSlate);
                    set(level, mut, ox + x, oy, oz + z, fl, clip);
                    boolean parapet = (ax == 7 && az >= 44) || (az == 7 && ax >= 44);
                    if (parapet) {
                        int along = (ax == 7) ? az : ax;
                        boolean post = (along % 5 == 0);
                        set(level, mut, ox + x, oy + 1, oz + z, darkSlate, clip);
                        set(level, mut, ox + x, oy + 2, oz + z, post ? bone : deepslate, clip);
                        if (post) {
                            set(level, mut, ox + x, oy + 3, oz + z, bone, clip);
                            set(level, mut, ox + x, oy + 4, oz + z, darkSlate, clip);
                            set(level, mut, ox + x, oy + 5, oz + z, soulLantern, clip);
                        }
                    }
                } else {
                    // Glowing Abyssal Spirit Moat (`y = -4..0`) lit from underneath by Soul-Cyan lanterns!
                    set(level, mut, ox + x, oy - 4, oz + z, darkSlate, clip);
                    boolean glowSpot = ((x * 13 + z * 29) & 15) == 0;
                    set(level, mut, ox + x, oy - 3, oz + z, glowSpot ? seaLantern : soulSoil, clip);
                    for (int wy = -2; wy <= 0; wy++) {
                        set(level, mut, ox + x, oy + wy, oz + z, water, clip);
                    }
                }
            }
        }

        // 1B. FOUR SCULPTED SPECTRAL BONE-RIB BRIDGE GATEHOUSES (`oct = 60..64` at N/S/E/W, open `13W x 16H` clearance!)
        int[][] gateDirs = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
        for (int[] dir : gateDirs) {
            int gx = dir[0] * 62;
            int gz = dir[1] * 62;
            int tx = -dir[1], tz = dir[0];
            if (!intersectsXZ(clip, ox + gx, oz + gz, 14, 14)) continue;
            // Twin Gatehouse Towers flanking each bridge entrance (`side * 8`)
            for (int side : new int[]{-1, 1}) {
                int px = gx + tx * side * 9;
                int pz = gz + tz * side * 9;
                for (int y = 1; y <= 24; y++) {
                    int rad = (y <= 4 || y == 24) ? 3 : 2;
                    for (int dx = -rad; dx <= rad; dx++) {
                        for (int dz = -rad; dz <= rad; dz++) {
                            if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                            BlockState st = (y % 6 == 0) ? bone
                                    : (y == 14 && (dx == 0 || dz == 0)) ? seaLantern
                                    : pickWeightedStone(ox + px + dx, oy + y, oz + pz + dz, deepslate, darkSlate, slateBricks, crackedSlate, basalt);
                            set(level, mut, ox + px + dx, oy + y, oz + pz + dz, st, clip);
                        }
                    }
                }
                set(level, mut, ox + px, oy + 25, oz + pz, soulSoil, clip);
                set(level, mut, ox + px, oy + 26, oz + pz, soulFire, clip);
            }
            // Pointed Bone-Slate Arch Header spanning cleanly above the `13W x 16H` bridge opening (`y = 16..24`)
            for (int s = -8; s <= 8; s++) {
                int archY = 17 + (int) Math.round((1.0 - (s * s) / 64.0) * 5.0);
                for (int depth = -2; depth <= 2; depth++) {
                    int wx = ox + gx + tx * s + dir[0] * depth;
                    int wz = oz + gz + tz * s + dir[1] * depth;
                    for (int y = archY; y <= archY + 3; y++) {
                        BlockState st = (y == archY + 3 || Math.abs(depth) == 2) ? bone
                                : (Math.abs(s) <= 1 && y == archY + 1 ? seaLantern : darkSlate);
                        set(level, mut, wx, oy + y, wz, st, clip);
                    }
                }
            }
            // Hanging Soul Lanterns anchored securely beneath the solid arch bridge soffit
            for (int s : new int[]{-5, 5}) {
                int archY = 17 + (int) Math.round((1.0 - (s * s) / 64.0) * 5.0);
                set(level, mut, ox + gx + tx * s, oy + archY - 1, oz + gz + tz * s, hangSoulLantern, clip);
            }
        }

        // 2. RING OF 8 SPECTRAL BONE-RIB CATHEDRAL PILLARS & SOUL-FIRE BRAZIERS along arena perimeter (`oct = 41..43`)
        int[][] pillarCoords = {
                {-40, -18}, {-40, 18}, {40, -18}, {40, 18},
                {-18, -40}, {18, -40}, {-18, 40}, {18, 40}
        };
        for (int[] p : pillarCoords) {
            if (!intersectsXZ(clip, ox + p[0], oz + p[1], 4, 4)) continue;
            for (int y = 1; y <= 34; y++) {
                int rad = (y <= 6 || y >= 31) ? 2 : 1;
                BlockState st = (y % 6 == 0) ? seaLantern : ((y % 2 == 0) ? bone : darkSlate);
                for (int dx = -rad; dx <= rad; dx++) {
                    for (int dz = -rad; dz <= rad; dz++) {
                        if (rad == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                        set(level, mut, ox + p[0] + dx, oy + y, oz + p[1] + dz, st, clip);
                    }
                }
            }
            set(level, mut, ox + p[0], oy + 35, oz + p[1], soulSoil, clip);
            set(level, mut, ox + p[0], oy + 36, oz + p[1], soulFire, clip);
        }

        // 3. EXACTLY FOUR COLOSSAL SCULPTED SPECTRAL BONE & SOUL-CYAN HYDRA NECKS + GROUNDED MOAT PEDESTALS (68b high)!
        double[] headAngles = {Math.PI * 0.25, Math.PI * 0.75, Math.PI * 1.25, Math.PI * 1.75};
        for (int i = 0; i < 4; i++) {
            double ang = headAngles[i];
            double ux = Math.cos(ang), uz = Math.sin(ang);
            double tx = -uz, tz = ux;
            // Grounded Carved Moat Bastion Pedestal supporting each Hydra Neck deep below water (`y = -4..6`)!
            int baseX = (int) Math.round(ux * 56.0);
            int baseZ = (int) Math.round(uz * 56.0);
            if (intersectsXZ(clip, ox + baseX, oz + baseZ, 8, 8)) {
                for (int y = -4; y <= 6; y++) {
                    int pr = (y <= 1) ? 5 : 4;
                    for (int dx = -pr; dx <= pr; dx++) {
                        for (int dz = -pr; dz <= pr; dz++) {
                            if (Math.hypot(dx, dz) > pr + 0.3) continue;
                            BlockState st = (y == 6) ? bone
                                    : (y == 2 && (Math.abs(dx) == pr || Math.abs(dz) == pr)) ? seaLantern
                                    : pickWeightedStone(ox + baseX + dx, oy + y, oz + baseZ + dz, darkSlate, deepslate, slateBricks, basalt, crackedSlate);
                            set(level, mut, ox + baseX + dx, oy + y, oz + baseZ + dz, st, clip);
                        }
                    }
                }
            }

            int peakH = (i == 2 || i == 3) ? 68 : 58;
            for (int t = 0; t <= 48; t++) {
                double frac = t / 48.0;
                double dist = 56.0 - frac * 22.0;
                double sway = Math.sin(frac * Math.PI * 2.0) * 4.5 * ((i & 1) == 0 ? 1.0 : -1.0);
                int nx = (int) Math.round(ux * dist + tx * sway);
                int nz = (int) Math.round(uz * dist + tz * sway);
                int ny = 3 + (int) Math.round(Math.sin(frac * Math.PI * 0.74) * (peakH - 3.0));

                int rad = (t >= 42) ? 3 : (t < 10 ? 3 : 2);
                BlockState neckBlock = (t >= 43) ? bone : ((t % 3 == 0) ? cyanGlass : ((t % 2 == 0) ? bone : darkSlate));
                drawSphereBlob(level, mut, ox + nx, oy + ny, oz + nz, rad, neckBlock, clip);
                set(level, mut, ox + nx, oy + ny + rad + 1, oz + nz, (t % 2 == 0 ? seaLantern : cyanGlass), clip);

                // Sculpted Glowing Spectral Hydra Head & Blazing Soul-Cyan Jaws (`t == 48`, zero diamond-block spam!)
                if (t == 48) {
                    int jx = (int) Math.round(nx - ux * 4.0);
                    int jz = (int) Math.round(nz - uz * 4.0);
                    drawSphereBlob(level, mut, ox + jx, oy + ny + 1, oz + jz, 2, bone, clip);
                    drawSphereBlob(level, mut, ox + jx, oy + ny - 3, oz + jz, 2, bone, clip);
                    drawSphereBlob(level, mut, ox + jx, oy + ny - 1, oz + jz, 1, cyanCore, clip);
                    set(level, mut, ox + jx, oy + ny - 1, oz + jz, seaLantern, clip);
                    for (int side : new int[]{-1, 1}) {
                        for (int h = 1; h <= 6; h++) {
                            int hx = (int) Math.round(nx + tx * side * (2 + h * 0.5) + ux * h * 0.4);
                            int hz = (int) Math.round(nz + tz * side * (2 + h * 0.5) + uz * h * 0.4);
                            set(level, mut, ox + hx, oy + ny + 2 + h, oz + hz, (h >= 5 ? seaLantern : bone), clip);
                        }
                    }
                }
            }
        }

        // 4. FOUR DIAGONAL SOUL-FIRE BRAZIER OBELISKS ringing the outer arena corners (`±29, ±29`)
        for (int sx : new int[]{-29, 29}) {
            for (int sz : new int[]{-29, 29}) {
                placeBrazierPillar(level, mut, ox + sx, oy + 1, oz + sz, clip,
                        7, darkSlate, deepslate, bone, soulSoil, soulFire);
            }
        }

        // Low Smooth Central Soul-Bone Dais (`y = 1..2`) + Spirit Hydra Altar
        buildSteppedDais(level, mut, ox, oy, oz, clip, 8, 2, darkSlate, bone, seaLantern);
        placeAltar(level, mut, ox, oy + 3, oz, clip, MythicSummonAltarBlock.GOD_HYDRA);

        // 6 Spectral Guard Spawners & 4 Sculpted Spectral Bone Reliquary Chest Shrines
        placeSpawnerCage(level, mut, ox - 34, oy + 1, oz - 24, clip, EntityType.WITHER_SKELETON, rand, darkSlate);
        placeSpawnerCage(level, mut, ox + 34, oy + 1, oz - 24, clip, EntityType.SKELETON, rand, darkSlate);
        placeSpawnerCage(level, mut, ox - 34, oy + 1, oz + 24, clip, EntityType.STRAY, rand, bone);
        placeSpawnerCage(level, mut, ox + 34, oy + 1, oz + 24, clip, EntityType.WITHER_SKELETON, rand, bone);
        placeSpawnerCage(level, mut, ox - 52, oy + 1, oz, clip, EntityType.DROWNED, rand, darkSlate);
        placeSpawnerCage(level, mut, ox + 52, oy + 1, oz, clip, EntityType.DROWNED, rand, darkSlate);

        placeRelicChestShrine(level, mut, ox - 32, oy + 1, oz, clip, 3, rand, darkSlate, deepslate, bone, seaLantern);
        placeRelicChestShrine(level, mut, ox + 32, oy + 1, oz, clip, 3, rand, darkSlate, deepslate, bone, seaLantern);
        placeRelicChestShrine(level, mut, ox, oy + 1, oz - 34, clip, 3, rand, darkSlate, deepslate, bone, seaLantern);
        placeRelicChestShrine(level, mut, ox, oy + 1, oz + 34, clip, 3, rand, darkSlate, deepslate, bone, seaLantern);
    }

    // =========================================================================
    // 2. JÖRMUNGANDR (Hắc Xà Hổ Mang Thần Thoại — 34–60 block long Obsidian-Violet Cobra!)
    //    Palette matched to jormungandr.png (#000000, #181830, #303060) + glowmask (#D80018 crimson, #C0C0F0 lavender) + Venom Green!
    //    Architecture: Weighted Obsidian-Amethyst Pit, 3 Grand Arched Serpent-Portal Gatehouses (South/East/West, 20W x 23H),
    //    14 Grounded Fang Ribs (zero floating bases!), Grounded Coiled Cobra Torso + 74b Flared 3-Tier Hood & Venom Obelisks!
    // =========================================================================
    static void buildJormungandrVenomPit(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                         int ox, int oy, int oz, BoundingBox clip, RandomSource rand) {
        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState cryingObs = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState slateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState crackedSlate = Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
        BlockState basalt = Blocks.POLISHED_BASALT.defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState purpleGlass = Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
        BlockState limeGlass = Blocks.LIME_STAINED_GLASS.defaultBlockState();
        BlockState slime = Blocks.SLIME_BLOCK.defaultBlockState();
        BlockState redstone = Blocks.REDSTONE_BLOCK.defaultBlockState();
        BlockState shroomlight = Blocks.SHROOMLIGHT.defaultBlockState();
        BlockState verdant = Blocks.VERDANT_FROGLIGHT.defaultBlockState();
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState hangSoulLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState runic = ModBlocks.RUNIC_DEEPSLATE.defaultBlockState();

        fillFoundation(level, mut, ox, oy, oz, -68, 68, -68, 68, 14, obsidian, clip);

        // 1. Massive 108-Block-Wide Weighted Obsidian & Amethyst Serpent Arena Floor with Glowing Venom Spirals!
        int x0 = clampMinX(-68, ox, clip), x1 = clampMaxX(68, ox, clip);
        int z0 = clampMinZ(-68, oz, clip), z1 = clampMaxZ(68, oz, clip);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double r = Math.hypot(x, z);
                if (r > 68.5) continue;
                clearColumn(level, mut, ox + x, oz + z, oy + 1, oy + 82, clip);
                double ang = Math.atan2(z, x);
                double spiral = Math.sin(ang * 3.0 + r * 0.22);
                boolean venomRing = Math.abs(r - 22.0) < 0.9 || Math.abs(r - 40.0) < 1.0;
                if (r < 11.0) {
                    set(level, mut, ox + x, oy, oz + z, (r > 9.4 ? amethyst : runic), clip);
                } else if (venomRing || (spiral > 0.88 && r < 54.0)) {
                    set(level, mut, ox + x, oy - 1, oz + z, ((x + z) % 3 == 0 ? verdant : slime), clip);
                    set(level, mut, ox + x, oy, oz + z, limeGlass, clip);
                } else if (spiral < -0.78 && r < 54.0) {
                    set(level, mut, ox + x, oy, oz + z, ((x + z) & 1) == 0 ? cryingObs : amethyst, clip);
                } else {
                    BlockState fl = pickWeightedStone(ox + x, oy, oz + z, blackstone, slateBricks, obsidian, crackedSlate, basalt);
                    set(level, mut, ox + x, oy, oz + z, fl, clip);
                }
            }
        }

        // 2. OUTER COILING OBSIDIAN & VOID-AMETHYST SERPENT BODY WALL (`r = 55..66.5`) with 3 Framed 22b Gate Openings!
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double r = Math.hypot(x, z);
                if (r < 55.0 || r > 66.5) continue;
                if ((z > 40 && Math.abs(x) <= 10) || (Math.abs(z) <= 10 && Math.abs(x) > 40)) continue;
                double ang = Math.atan2(z, x);
                int waveH = 19 + (int) Math.round(Math.sin(ang * 4.0) * 6.0);
                double tube = Math.abs(r - 60.8) / 5.8;
                int localH = Math.max(8, (int) Math.round(waveH * (1.0 - tube * 0.44)));
                for (int y = 1; y <= localH; y++) {
                    BlockState st;
                    if (y == localH && Math.abs(r - 60.8) < 1.6) {
                        st = ((x + z) % 3 == 0) ? redstone : amethyst;
                    } else if (y % 5 == 0) {
                        st = cryingObs;
                    } else {
                        st = pickWeightedStone(ox + x, oy + y, oz + z, blackstone, obsidian, slateBricks, crackedSlate, basalt);
                    }
                    set(level, mut, ox + x, oy + y, oz + z, st, clip);
                }
            }
        }

        // 2B. THREE GRAND ARCHED SERPENT-PORTAL GATEHOUSES (South, East, West — open `20W x 23H` so Jörmungandr glides cleanly!)
        int[][] serpentGates = {{0, 1}, {1, 0}, {-1, 0}};
        for (int[] dir : serpentGates) {
            int gx = dir[0] * 60;
            int gz = dir[1] * 60;
            int tx = -dir[1], tz = dir[0];
            if (!intersectsXZ(clip, ox + gx, oz + gz, 18, 18)) continue;
            // Twin Heavy Obsidian-Amethyst Serpent Gate Towers (`side * 12`, height `34b`)
            for (int side : new int[]{-1, 1}) {
                int px = gx + tx * side * 12;
                int pz = gz + tz * side * 12;
                for (int y = 1; y <= 32; y++) {
                    int rad = (y <= 6 || y == 32) ? 4 : 3;
                    for (int dx = -rad; dx <= rad; dx++) {
                        for (int dz = -rad; dz <= rad; dz++) {
                            if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                            boolean runeSlit = (y >= 10 && y <= 26 && (dx == 0 || dz == 0) && (Math.abs(dx) == rad || Math.abs(dz) == rad));
                            BlockState st = runeSlit ? ((y % 4 == 0) ? verdant : limeGlass)
                                    : (y == 7 || y == 20 || y == 32 ? amethyst
                                    : pickWeightedStone(ox + px + dx, oy + y, oz + pz + dz, obsidian, blackstone, slateBricks, cryingObs, basalt));
                            set(level, mut, ox + px + dx, oy + y, oz + pz + dz, st, clip);
                        }
                    }
                }
                // Fanged Serpent Spire atop each Gate Tower (`y = 33..38`)
                for (int py = 33; py <= 38; py++) {
                    drawSphereBlob(level, mut, ox + px, oy + py, oz + pz, (py <= 35 ? 1 : 0),
                            (py >= 37 ? redstone : amethyst), clip);
                }
                // Grounded Flanking Venom Brazier just outside/inside the gate (`±10` inward)
                placeBrazierPillar(level, mut, ox + gx + tx * side * 12 - dir[0] * 8, oy + 1, oz + gz + tz * side * 12 - dir[1] * 8,
                        clip, 7, obsidian, blackstone, amethyst, verdant, limeGlass);
            }
            // Overhanging Coiled Lintel Arch spanning `24W` high above the `23b`-tall gateway (`y = 23..33`)!
            for (int s = -11; s <= 11; s++) {
                int archY = 23 + (int) Math.round((1.0 - (s * s) / 121.0) * 6.0);
                for (int depth = -3; depth <= 3; depth++) {
                    int wx = ox + gx + tx * s + dir[0] * depth;
                    int wz = oz + gz + tz * s + dir[1] * depth;
                    for (int y = archY; y <= archY + 4; y++) {
                        boolean trim = (y == archY || y == archY + 4 || Math.abs(depth) == 3);
                        BlockState st = (Math.abs(s) <= 1 && y == archY + 2) ? redstone
                                : (trim ? ((Math.abs(s) % 3 == 0) ? cryingObs : amethyst) : obsidian);
                        set(level, mut, wx, oy + y, wz, st, clip);
                    }
                }
                // Hanging Ivory Venom Fangs descending 3 blocks from the solid lintel soffit (`s = ±4`)
                if (Math.abs(s) == 4) {
                    set(level, mut, ox + gx + tx * s, oy + archY - 1, oz + gz + tz * s, bone, clip);
                    set(level, mut, ox + gx + tx * s, oy + archY - 2, oz + gz + tz * s, bone, clip);
                    set(level, mut, ox + gx + tx * s, oy + archY - 3, oz + gz + tz * s, slime, clip);
                }
                if (Math.abs(s) == 7) {
                    set(level, mut, ox + gx + tx * s, oy + archY - 1, oz + gz + tz * s, hangSoulLantern, clip);
                }
            }
        }

        // 3. FOURTEEN GROUNDED HIGH-ARCHING OBSIDIAN & VENOM-TIPPED SERPENT FANG RIBS (anchored solidly from `y = 6..58`!)
        for (int i = 0; i < 14; i++) {
            double ang = i * (Math.PI * 2.0 / 14.0) + 0.12;
            if (Math.abs(Math.cos(ang)) < 0.28 || Math.abs(Math.sin(ang)) < 0.24) continue;
            double ux = Math.cos(ang), uz = Math.sin(ang);
            for (int step = 0; step <= 28; step++) {
                double frac = step / 28.0;
                double radDist = 63.0 - frac * 19.0;
                int rx = (int) Math.round(ux * radDist);
                int rz = (int) Math.round(uz * radDist);
                int ry = 6 + (int) Math.round(Math.sin(frac * Math.PI * 0.68) * 50.0);
                BlockState st = (step >= 24) ? verdant : (step % 4 == 0 ? amethyst : (step % 2 == 0 ? obsidian : blackstone));
                drawSphereBlob(level, mut, ox + rx, oy + ry, oz + rz, (step < 16 ? 2 : 1), st, clip);
                if (step == 28) {
                    set(level, mut, ox + rx, oy + ry - 1, oz + rz, limeGlass, clip);
                }
            }
        }

        // 4. GROUNDED COLOSSAL 74-BLOCK KING-COBRA STATUE + COILED SERPENT TORSO BASE on North Rim (`z = -56`)!
        if (intersectsXZ(clip, ox, oz - 56, 30, 22)) {
            // 4A. Massive Grounded Coiled Serpent Torso & North Venom Shrine Pedestal (`y = 1..36`, ZERO floating hood!)
            for (int dx = -16; dx <= 16; dx++) {
                int ax = Math.abs(dx);
                for (int dz = -6; dz <= 8; dz++) {
                    for (int y = 1; y <= 36; y++) {
                        double taper = 1.0 - (y / 44.0) * 0.35;
                        if (Math.hypot(dx / (16.0 * taper), (dz - 1.0) / (7.5 * taper)) > 1.0) continue;
                        // Glowing Recessed North Venom Shrine Niche at base (`y = 2..13, dz >= 4, |dx| <= 5`)
                        if (y >= 2 && y <= 13 && dz >= 4 && ax <= 5) {
                            if (dz == 4) {
                                set(level, mut, ox + dx, oy + y, oz - 56 + dz,
                                        (ax <= 1 && y >= 5 && y <= 10 ? verdant : (ax == 5 ? amethyst : limeGlass)), clip);
                            } else if (ax == 5 || y == 13) {
                                set(level, mut, ox + dx, oy + y, oz - 56 + dz, cryingObs, clip);
                            }
                            continue;
                        }
                        // Ribbed Violet-Amethyst Ventral Cobra Belly Plates along front center (`|dx| <= 4 && dz > 3`)
                        boolean bellyPlate = (ax <= 4 && dz >= 3 && y % 3 == 0);
                        BlockState st = bellyPlate ? amethyst
                                : (y % 6 == 0 ? cryingObs : pickWeightedStone(ox + dx, oy + y, oz - 56 + dz, obsidian, blackstone, slateBricks, crackedSlate, basalt));
                        set(level, mut, ox + dx, oy + y, oz - 56 + dz, st, clip);
                    }
                }
            }

            // 4B. Sweeping 3-Tier Teardrop Cobra Hood Fan (`x = -26..+26`, `y = 14..64`, `z = -60..-54`)
            for (int hx = -26; hx <= 26; hx++) {
                int ax = Math.abs(hx);
                for (int y = 14; y <= 64; y++) {
                    double yn = (y - 38.0) / 25.0;
                    double halfW = 26.0 * Math.pow(Math.max(0.0, 1.0 - yn * yn), 0.62) * (1.0 + 0.14 * yn);
                    if (ax > halfW) continue;
                    int hz = -59 + (int) Math.round((ax / 26.0) * 5.0);
                    boolean outerRim = (ax >= halfW - 2.3);
                    boolean innerStripe = (ax >= halfW * 0.50 && ax <= halfW * 0.68 && y > 22 && y < 56);
                    boolean hoodEyePattern = (Math.hypot((ax - 13.0) / 4.0, (y - 42.0) / 5.5) < 1.0);
                    BlockState st;
                    if (hoodEyePattern) {
                        st = (Math.hypot((ax - 13.0) / 1.8, (y - 42.0) / 2.5) < 1.0) ? redstone : purpleGlass;
                    } else if (outerRim) {
                        st = (y % 3 == 0 ? cryingObs : obsidian);
                    } else if (innerStripe) {
                        st = amethyst;
                    } else {
                        st = ((ax + y) % 4 == 0 ? obsidian : blackstone);
                    }
                    set(level, mut, ox + hx, oy + y, oz + hz, st, clip);
                    set(level, mut, ox + hx, oy + y, oz + hz - 1, obsidian, clip);
                }
            }

            // 4C. Sculpted Cobra Head jutting forward (`y = 34..56`, `z = -54..-41`) with Blazing Crimson Eyes!
            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -6; dz <= 10; dz++) {
                    for (int y = 34; y <= 56; y++) {
                        double dy = (y - 45.0) / 10.5;
                        double wLim = (dz > 2) ? 7.5 : 10.2;
                        double d = Math.hypot(dx / wLim, Math.hypot(dy, (dz - 1.0) / 8.5));
                        if (d > 1.02 || d < 0.72) continue;
                        if (dz > 3 && y < 44 && y > 37 && Math.abs(dx) <= 5) continue;
                        boolean eye = (Math.abs(dx) >= 5 && Math.abs(dx) <= 8 && y >= 47 && y <= 50 && dz >= 2 && dz <= 6);
                        BlockState st = eye ? redstone : ((y % 4 == 0) ? cryingObs : obsidian);
                        set(level, mut, ox + dx, oy + y, oz - 51 + dz, st, clip);
                    }
                }
            }
            // Twin Giant Venom-Dripping Ivory Cobra Fangs
            for (int fx : new int[]{-4, 4}) {
                for (int y = 37; y <= 44; y++) {
                    set(level, mut, ox + fx, oy + y, oz - 43, (y <= 38 ? slime : bone), clip);
                }
            }
            // Twin Sweeping Obsidian-Amethyst Cobra Horns soaring to `y = 74`
            for (int side : new int[]{-1, 1}) {
                for (int t = 0; t <= 18; t++) {
                    int hx = side * (8 + t / 2);
                    int hy = 54 + t;
                    int hz = -54 - t / 3;
                    drawSphereBlob(level, mut, ox + hx, oy + hy, oz + hz, (t < 10 ? 2 : 1),
                            (t >= 14 ? amethyst : (t % 3 == 0 ? cryingObs : obsidian)), clip);
                }
            }
        }

        // 5. EIGHT SCULPTED OBSIDIAN-VENOM BRAZIER OBELISKS ringing `r = 47` (keeps inner `84b` arena wide open for slither!)
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI / 4.0) + (Math.PI / 8.0);
            int bx = (int) Math.round(Math.cos(ang) * 47.0);
            int bz = (int) Math.round(Math.sin(ang) * 47.0);
            placeBrazierPillar(level, mut, ox + bx, oy + 1, oz + bz, clip,
                    8, obsidian, blackstone, amethyst, verdant, limeGlass);
        }

        // Low Smooth 2-Step Central Obsidian-Venom Dais + Jörmungandr Altar
        buildSteppedDais(level, mut, ox, oy, oz, clip, 8, 2, obsidian, amethyst, verdant);
        placeAltar(level, mut, ox, oy + 3, oz, clip, MythicSummonAltarBlock.GOD_JORMUNGANDR);

        // 6 Perimeter Venom Spawners & 4 Sculpted Obsidian-Amethyst Reliquary Shrines
        placeSpawnerCage(level, mut, ox - 44, oy + 1, oz + 22, clip, EntityType.CAVE_SPIDER, rand, obsidian);
        placeSpawnerCage(level, mut, ox + 44, oy + 1, oz + 22, clip, EntityType.WITCH, rand, obsidian);
        placeSpawnerCage(level, mut, ox - 44, oy + 1, oz - 22, clip, EntityType.WITHER_SKELETON, rand, cryingObs);
        placeSpawnerCage(level, mut, ox + 44, oy + 1, oz - 22, clip, EntityType.BOGGED, rand, cryingObs);
        placeSpawnerCage(level, mut, ox - 22, oy + 1, oz + 44, clip, EntityType.CAVE_SPIDER, rand, amethyst);
        placeSpawnerCage(level, mut, ox + 22, oy + 1, oz + 44, clip, EntityType.WITCH, rand, amethyst);

        placeRelicChestShrine(level, mut, ox - 16, oy + 1, oz + 46, clip, 3, rand, obsidian, blackstone, amethyst, verdant);
        placeRelicChestShrine(level, mut, ox + 16, oy + 1, oz + 46, clip, 3, rand, obsidian, blackstone, amethyst, verdant);
        placeRelicChestShrine(level, mut, ox - 26, oy + 1, oz - 42, clip, 3, rand, obsidian, blackstone, amethyst, verdant);
        placeRelicChestShrine(level, mut, ox + 26, oy + 1, oz - 42, clip, 3, rand, obsidian, blackstone, amethyst, verdant);
    }

    // =========================================================================
    // 3. LEVIATHAN (Cự Thú Biển Sâu Thủy Nhiệt — 11.6W x 13.2H x 42.0L!)
    //    Palette matched to leviathan.png (#181830, #183048, #487890) + glowmask (#00D4FF cyan + #C03000/#F07800/#F0F048 magma)!
    //    Architecture: Deep Ocean Trench + Fortified 3-Layer Reef Sea-Wall (y = 1..10), Lantern-Lined Causeways + 4 Outer Sea-Gates,
    //    4 Sculpted Arched Palace Portals, WATERTIGHT 3D SPHERICAL RIBBED DOME SKIRT (ZERO HOLES!), 12 Dorsal Fins & 8 Magma Chimneys!
    // =========================================================================
    static void buildLeviathanTrenchPalace(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                          int ox, int oy, int oz, BoundingBox clip, RandomSource rand) {
        BlockState darkPris = Blocks.DARK_PRISMARINE.defaultBlockState();
        BlockState prisBrick = Blocks.PRISMARINE_BRICKS.defaultBlockState();
        BlockState prismarine = Blocks.PRISMARINE.defaultBlockState();
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState shroomlight = Blocks.SHROOMLIGHT.defaultBlockState();
        BlockState copper = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState cyanGlass = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
        BlockState orangeGlass = Blocks.ORANGE_STAINED_GLASS.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState hangSoulLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState water = Blocks.WATER.defaultBlockState();

        fillFoundation(level, mut, ox, oy, oz, -68, 68, -68, 68, 16, darkPris, clip);

        // 1. Vast Octagonal Abyssal Hydrothermal Trench (133x133) + Fortified 3-Layer Reef Sea-Wall + Bridged Causeways!
        int x0 = clampMinX(-68, ox, clip), x1 = clampMaxX(68, ox, clip);
        int z0 = clampMinZ(-68, oz, clip), z1 = clampMaxZ(68, oz, clip);
        for (int x = x0; x <= x1; x++) {
            int ax = Math.abs(x);
            for (int z = z0; z <= z1; z++) {
                int az = Math.abs(z);
                int oct = Math.max(Math.max(ax, az), (ax + az) * 7 / 10);
                if (oct > 66) continue;
                clearColumn(level, mut, ox + x, oz + z, oy + 1, oy + 86, clip);
                double r = Math.hypot(x, z);
                boolean walkway = (ax <= 7 || az <= 7);

                if (oct >= 62) {
                    // Fortified 3-Layer Abyssal Reef Perimeter Wall (`oct = 62..66`, height `10b`)!
                    set(level, mut, ox + x, oy, oz + z, darkPris, clip);
                    if (!walkway) {
                        boolean buttress = ((x + z) % 8 == 0);
                        int wallH = buttress ? 11 : ((oct == 66 || oct == 62) ? 8 : 10);
                        for (int y = 1; y <= wallH; y++) {
                            if (!buttress && oct == 64 && y >= 4 && y <= 6 && ((x + z) % 4 == 0)) {
                                set(level, mut, ox + x, oy + y, oz + z, (y == 5 ? seaLantern : cyanGlass), clip);
                                continue;
                            }
                            BlockState st = (y == wallH) ? (buttress ? shroomlight : copper)
                                    : (y == 3 || y == 8 ? copper
                                    : pickWeightedStone(ox + x, oy + y, oz + z, darkPris, prisBrick, blackstone, prismarine, copper));
                            set(level, mut, ox + x, oy + y, oz + z, st, clip);
                        }
                    }
                } else if (r <= 36.8) {
                    // Inner Hydrothermal Sanctuary Floor (weighted 5-block ocean masonry + Magma-Crack & Water Rings!)
                    if (r >= 20.0 && r <= 26.5 && !walkway) {
                        set(level, mut, ox + x, oy - 3, oz + z, blackstone, clip);
                        boolean ventCrack = ((x * 7 + z * 13) & 7) == 0;
                        set(level, mut, ox + x, oy - 2, oz + z, ventCrack ? magma : darkPris, clip);
                        set(level, mut, ox + x, oy - 1, oz + z, water, clip);
                        set(level, mut, ox + x, oy, oz + z, water, clip);
                    } else {
                        boolean cyanRing = Math.abs(r - 14.0) < 0.9 || Math.abs(r - 35.5) < 0.9;
                        boolean magmaCrack = (Math.abs(ax - az) <= 1 && r > 12.0 && r < 35.0);
                        BlockState fl = cyanRing ? seaLantern
                                : (magmaCrack ? orangeGlass
                                : pickWeightedStone(ox + x, oy, oz + z, darkPris, prisBrick, prismarine, blackstone, copper));
                        if (fl == orangeGlass) {
                            set(level, mut, ox + x, oy - 1, oz + z, shroomlight, clip);
                        }
                        set(level, mut, ox + x, oy, oz + z, fl, clip);
                    }
                } else if (walkway) {
                    // Grand Ocean Causeways with Carved Prismarine-Copper Parapets & Glowing Lantern Posts!
                    BlockState fl = (ax == 7 || az == 7) ? copper
                            : (((x + z) % 5 == 0) ? seaLantern : pickWeightedStone(ox + x, oy, oz + z, prisBrick, darkPris, prismarine, blackstone, copper));
                    set(level, mut, ox + x, oy, oz + z, fl, clip);
                    boolean parapet = ((ax == 7 && az >= 41) || (az == 7 && ax >= 41));
                    if (parapet) {
                        int along = (ax == 7) ? az : ax;
                        boolean post = (along % 5 == 0);
                        set(level, mut, ox + x, oy + 1, oz + z, darkPris, clip);
                        set(level, mut, ox + x, oy + 2, oz + z, post ? copper : prisBrick, clip);
                        if (post) {
                            set(level, mut, ox + x, oy + 3, oz + z, blackstone, clip);
                            set(level, mut, ox + x, oy + 4, oz + z, (along % 10 == 0 ? shroomlight : seaLantern), clip);
                        }
                    }
                } else {
                    // Deep 6-Block Boiling Hydrothermal Ocean Trench (`y = -6..0`) with magma seams on seabed!
                    set(level, mut, ox + x, oy - 6, oz + z, blackstone, clip);
                    int hash = Math.abs(x * 31 + z * 17) % 19;
                    BlockState bed = (hash <= 1) ? magma : (hash == 2 ? seaLantern : (hash == 3 ? shroomlight : darkPris));
                    set(level, mut, ox + x, oy - 5, oz + z, bed, clip);
                    for (int wy = -4; wy <= 0; wy++) {
                        set(level, mut, ox + x, oy + wy, oz + z, water, clip);
                    }
                }
            }
        }

        // 2. WATERTIGHT 3D SPHERICAL RIBBED PALACE WALL & DOME SKIRT (`r = 20..39.4`, ZERO GAPS / ZERO HOLES!)
        int dx0 = clampMinX(-40, ox, clip), dx1 = clampMaxX(40, ox, clip);
        int dz0 = clampMinZ(-40, oz, clip), dz1 = clampMaxZ(40, oz, clip);
        for (int x = dx0; x <= dx1; x++) {
            for (int z = dz0; z <= dz1; z++) {
                double r = Math.hypot(x, z);
                if (r > 39.4) continue;
                double ang = Math.atan2(z, x);
                boolean rib = Math.abs(Math.sin(ang * 6.0)) < 0.11;
                boolean cardinalPortal = (Math.abs(x) <= 8 || Math.abs(z) <= 8);

                // Lower Palace Cylindrical Curtain Wall (`r = 36.4..39.2`, `y = 1..20`) with Pointed Arched Cardinal Portals!
                if (r >= 36.4 && r <= 39.2) {
                    int portalSpan = Math.min(Math.abs(x), Math.abs(z));
                    for (int y = 1; y <= 20; y++) {
                        double archCut = 8.5 * Math.max(0.0, 1.0 - Math.pow(Math.max(0.0, (y - 11.0) / 8.0), 1.6));
                        if (cardinalPortal && y <= 18 && portalSpan <= archCut) continue;
                        boolean portalRim = cardinalPortal && y <= 19 && portalSpan <= archCut + 1.4;
                        BlockState st;
                        if (portalRim) {
                            st = ((y % 4 == 0) ? shroomlight : copper);
                        } else if (rib) {
                            st = (y % 5 == 0 ? seaLantern : (y % 5 == 2 ? shroomlight : blackstone));
                        } else if (y >= 19) {
                            st = copper;
                        } else if (y >= 6 && y <= 15 && Math.abs(r - 37.8) < 0.85) {
                            st = ((y % 4 == 0) ? seaLantern : cyanGlass);
                        } else {
                            st = pickWeightedStone(ox + x, oy + y, oz + z, darkPris, prisBrick, blackstone, prismarine, copper);
                        }
                        set(level, mut, ox + x, oy + y, oz + z, st, clip);
                    }
                }

                // TRUE 3D SPHERICAL SHELL DOME SKIRT (`y = 20..50`, continuous in 3D so steep slopes NEVER leave horizontal slits!)
                if (r >= 19.2 && r <= 39.2) {
                    for (int y = 20; y <= 50; y++) {
                        double dy = (y - 19.0) / 0.88;
                        double d3 = Math.hypot(r, dy);
                        if (Math.abs(d3 - 38.0) > 1.35) continue;
                        boolean oculusRing = (r <= 21.4);
                        boolean horizBand = (y == 20 || y == 30 || y == 40);
                        BlockState domeBlock;
                        if (oculusRing || rib || horizBand) {
                            domeBlock = (y % 6 == 0) ? shroomlight : ((y % 3 == 0) ? seaLantern : copper);
                        } else {
                            domeBlock = (((x + y + z) & 1) == 0) ? cyanGlass : darkPris;
                        }
                        set(level, mut, ox + x, oy + y, oz + z, domeBlock, clip);
                    }
                }
            }
        }

        // 2B. FOUR FLANKING PALACE PORTAL TURRETS + FOUR OUTER SEA-GATE ARCHES (`N/S/E/W`)!
        int[][] seaDirs = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
        for (int[] dir : seaDirs) {
            int tx = -dir[1], tz = dir[0];
            // Flanking Twin Sea-Turrets framing each Palace Portal (`r = 39`, `side * 10`, height `28b`)
            int px0 = dir[0] * 39, pz0 = dir[1] * 39;
            if (intersectsXZ(clip, ox + px0, oz + pz0, 15, 15)) {
                for (int side : new int[]{-1, 1}) {
                    int gx = px0 + tx * side * 10;
                    int gz = pz0 + tz * side * 10;
                    for (int y = 1; y <= 26; y++) {
                        int rad = (y <= 5 || y == 26) ? 3 : 2;
                        for (int dx = -rad; dx <= rad; dx++) {
                            for (int dz = -rad; dz <= rad; dz++) {
                                if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                                BlockState st = (y % 6 == 0) ? copper
                                        : (y == 14 && (dx == 0 || dz == 0)) ? seaLantern
                                        : pickWeightedStone(ox + gx + dx, oy + y, oz + gz + dz, darkPris, blackstone, prisBrick, copper, prismarine);
                                set(level, mut, ox + gx + dx, oy + y, oz + gz + dz, st, clip);
                            }
                        }
                    }
                    set(level, mut, ox + gx, oy + 27, oz + gz, shroomlight, clip);
                    set(level, mut, ox + gx, oy + 28, oz + gz, orangeGlass, clip);
                }
            }
            // Outer Causeway Sea-Gate Arch at `oct = 64` (`13W x 15H` clearance)
            int oxg = dir[0] * 64, ozg = dir[1] * 64;
            if (intersectsXZ(clip, ox + oxg, oz + ozg, 14, 14)) {
                for (int side : new int[]{-1, 1}) {
                    int gx = oxg + tx * side * 9;
                    int gz = ozg + tz * side * 9;
                    for (int y = 1; y <= 20; y++) {
                        int rad = (y <= 4 || y == 20) ? 3 : 2;
                        for (int dx = -rad; dx <= rad; dx++) {
                            for (int dz = -rad; dz <= rad; dz++) {
                                if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                                BlockState st = (y % 5 == 0) ? copper : (y == 12 && (dx == 0 || dz == 0) ? seaLantern : darkPris);
                                set(level, mut, ox + gx + dx, oy + y, oz + gz + dz, st, clip);
                            }
                        }
                    }
                    set(level, mut, ox + gx, oy + 21, oz + gz, shroomlight, clip);
                }
                for (int s = -8; s <= 8; s++) {
                    int archY = 16 + (int) Math.round((1.0 - (s * s) / 64.0) * 4.0);
                    for (int d = -2; d <= 2; d++) {
                        int wx = ox + oxg + tx * s + dir[0] * d;
                        int wz = oz + ozg + tz * s + dir[1] * d;
                        for (int y = archY; y <= archY + 3; y++) {
                            BlockState st = (Math.abs(s) <= 1 && y == archY + 1) ? shroomlight
                                    : ((y == archY + 3 || Math.abs(d) == 2) ? copper : darkPris);
                            set(level, mut, wx, oy + y, wz, st, clip);
                        }
                    }
                    if (Math.abs(s) == 5) {
                        set(level, mut, ox + oxg + tx * s, oy + archY - 1, oz + ozg + tz * s, hangSoulLantern, clip);
                    }
                }
            }
        }

        // 3. TWELVE SWEEPING LEVIATHAN DORSAL FIN ARCHES soaring to `y = 76`!
        for (int i = 0; i < 12; i++) {
            double ang = i * (Math.PI / 6.0) + (Math.PI / 12.0);
            double ux = Math.cos(ang), uz = Math.sin(ang);
            for (int step = 0; step <= 32; step++) {
                double frac = step / 32.0;
                double radDist = 38.5 - frac * 17.5;
                int fx = (int) Math.round(ux * radDist);
                int fz = (int) Math.round(uz * radDist);
                int fy = 22 + (int) Math.round(Math.sin(frac * Math.PI * 0.68) * 52.0);
                BlockState core = (step % 4 == 0) ? seaLantern : (step % 2 == 0 ? darkPris : copper);
                drawSphereBlob(level, mut, ox + fx, oy + fy, oz + fz, (step < 18 ? 2 : 1), core, clip);
                set(level, mut, ox + fx, oy + fy + 2, oz + fz, (step % 3 == 0 ? shroomlight : orangeGlass), clip);
                if (step >= 28) {
                    set(level, mut, ox + fx, oy + fy + 3, oz + fz, seaLantern, clip);
                }
            }
        }

        // 4. EIGHT SMOKING HYDROTHERMAL MAGMA-CHIMNEY TOWERS rising out of the Deep Ocean Trench!
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI / 4.0) + (Math.PI / 8.0);
            int cx = (int) Math.round(Math.cos(ang) * 51.0);
            int cz = (int) Math.round(Math.sin(ang) * 51.0);
            if (!intersectsXZ(clip, ox + cx, oz + cz, 5, 5)) continue;
            int h = 30 + (i % 2) * 12;
            for (int y = -5; y <= h; y++) {
                int rad = (y <= 6) ? 4 : (y <= h - 10 ? 3 : 2);
                for (int dx = -rad; dx <= rad; dx++) {
                    for (int dz = -rad; dz <= rad; dz++) {
                        if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                        boolean hollowCore = (dx == 0 && dz == 0 && y > 0);
                        if (hollowCore) {
                            set(level, mut, ox + cx, oy + y, oz + cz, (y >= h - 4 ? shroomlight : magma), clip);
                        } else {
                            boolean crack = (y % 5 == 0 && (dx == 0 || dz == 0));
                            BlockState st = crack ? magma : ((y % 7 == 0) ? seaLantern : ((y % 2 == 0) ? blackstone : darkPris));
                            set(level, mut, ox + cx + dx, oy + y, oz + cz + dz, st, clip);
                        }
                    }
                }
            }
            set(level, mut, ox + cx, oy + h + 1, oz + cz, shroomlight, clip);
            set(level, mut, ox + cx, oy + h + 2, oz + cz, orangeGlass, clip);
            set(level, mut, ox + cx, oy + h + 3, oz + cz, cyanGlass, clip);
        }

        // 5. EIGHT INNER SANCTUARY CORAL-PRISMARINE SUPPORT COLUMNS (`r = 34`, grounding the dome ribs to the floor!)
        //    + FOUR HYDROTHERMAL BRAZIER OBELISKS (`±14, ±14`) enriching the interior!
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI / 4.0) + (Math.PI / 8.0);
            int px = (int) Math.round(Math.cos(ang) * 34.0);
            int pz = (int) Math.round(Math.sin(ang) * 34.0);
            if (!intersectsXZ(clip, ox + px, oz + pz, 3, 3)) continue;
            for (int y = 1; y <= 21; y++) {
                int r = (y <= 3 || y >= 19) ? 2 : 1;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) == r && Math.abs(dz) == r) continue;
                        BlockState st = (y % 6 == 0) ? seaLantern : (y % 3 == 0 ? copper : darkPris);
                        set(level, mut, ox + px + dx, oy + y, oz + pz + dz, st, clip);
                    }
                }
            }
        }
        for (int sx : new int[]{-13, 13}) {
            for (int sz : new int[]{-13, 13}) {
                placeBrazierPillar(level, mut, ox + sx, oy + 1, oz + sz, clip,
                        6, darkPris, prisBrick, copper, shroomlight, orangeGlass);
            }
        }

        // Central Hydrothermal Prismarine Dais + Leviathan Altar
        buildSteppedDais(level, mut, ox, oy, oz, clip, 9, 3, darkPris, copper, seaLantern);
        placeAltar(level, mut, ox, oy + 4, oz, clip, MythicSummonAltarBlock.GOD_LEVIATHAN);

        // 6 Abyssal Guard Spawners & 4 Sculpted Atlantis Reliquary Chest Shrines
        placeSpawnerCage(level, mut, ox - 28, oy + 1, oz + 16, clip, EntityType.GUARDIAN, rand, darkPris);
        placeSpawnerCage(level, mut, ox + 28, oy + 1, oz + 16, clip, EntityType.DROWNED, rand, darkPris);
        placeSpawnerCage(level, mut, ox - 28, oy + 1, oz - 16, clip, EntityType.DROWNED, rand, copper);
        placeSpawnerCage(level, mut, ox + 28, oy + 1, oz - 16, clip, EntityType.GUARDIAN, rand, copper);
        placeSpawnerCage(level, mut, ox, oy + 1, oz + 52, clip, EntityType.GUARDIAN, rand, blackstone);
        placeSpawnerCage(level, mut, ox, oy + 1, oz - 52, clip, EntityType.WITHER_SKELETON, rand, blackstone);

        placeRelicChestShrine(level, mut, ox - 18, oy + 1, oz + 29, clip, 3, rand, darkPris, prisBrick, copper, seaLantern);
        placeRelicChestShrine(level, mut, ox + 18, oy + 1, oz + 29, clip, 3, rand, darkPris, prisBrick, copper, seaLantern);
        placeRelicChestShrine(level, mut, ox - 18, oy + 1, oz - 29, clip, 3, rand, darkPris, prisBrick, copper, seaLantern);
        placeRelicChestShrine(level, mut, ox + 18, oy + 1, oz - 29, clip, 3, rand, darkPris, prisBrick, copper, seaLantern);
    }
}

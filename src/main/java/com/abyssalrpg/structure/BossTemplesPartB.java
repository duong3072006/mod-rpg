package com.abyssalrpg.structure;

import com.abyssalrpg.block.MythicSummonAltarBlock;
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
 * Boss-Model-Matched Colossal Temples (Part B: Bosses 4..6):
 *   4. CINDER DRAGON    — Hỏa Long Nham Thạch Đỉnh (Open-Sky Volcanic Basalt Caldera, Continuous 70b Sculpted Dragon Wings & Volcanic Gatehouse)
 *   5. CERBERUS         — Địa Ngục Tam Thủ Đàn (Tri-Fold Underworld Bastion: Alpha Crimson / Fire Gold / Shadow Violet Gates, Dense Chains & Pylons)
 *   6. NIGHTMARE KNIGHT — Ác Mộng Huyết Thánh Đường (Full Enclosed-Perimeter Blood-Crimson Gothic Ruin Cathedral, 68b Westwork, North Apse & 82b Greatsword)
 */
final class BossTemplesPartB {
    private BossTemplesPartB() {}

    // =========================================================================
    // 4. CINDER DRAGON (Hỏa Long Giáp Đá — 48b wingspan, 51b long!)
    //    Palette matched to cinder_dragon.png (#181818, #303030, #601800) + glowmask (#F0A830, #F07800 molten gold-orange)!
    //    Architecture: 100% OPEN-SKY Titanic Volcanic Basalt Caldera (`94b` unobstructed crater), Grand Volcanic South Gatehouse Bridge,
    //    CONTINUOUS 2-BLOCK-THICK 70b Dragon-Wing Arches (ZERO vertical slits!), Anchored Molten Dragon-Core Ring & Volcanic Hoard Shrines!
    // =========================================================================
    static void buildCinderDragonCaldera(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                         int ox, int oy, int oz, BoundingBox clip, RandomSource rand) {
        BlockState basalt = Blocks.BASALT.defaultBlockState();
        BlockState smoothBasalt = Blocks.SMOOTH_BASALT.defaultBlockState();
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState gilded = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState netherrack = Blocks.NETHERRACK.defaultBlockState();
        BlockState fire = Blocks.FIRE.defaultBlockState();
        BlockState shroomlight = Blocks.SHROOMLIGHT.defaultBlockState();
        BlockState ochreGlow = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
        BlockState orangeGlass = Blocks.ORANGE_STAINED_GLASS.defaultBlockState();
        BlockState redGlass = Blocks.RED_STAINED_GLASS.defaultBlockState();
        BlockState yellowGlass = Blocks.YELLOW_STAINED_GLASS.defaultBlockState();
        BlockState hangLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState lava = Blocks.LAVA.defaultBlockState();

        fillFoundation(level, mut, ox, oy, oz, -68, 68, -68, 68, 16, smoothBasalt, clip);

        // 1. Titanic Open-Sky Weighted Volcanic Basalt Caldera (`94b` unobstructed flat battle floor inside r <= 47!)
        int x0 = clampMinX(-68, ox, clip), x1 = clampMaxX(68, ox, clip);
        int z0 = clampMinZ(-68, oz, clip), z1 = clampMaxZ(68, oz, clip);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double r = Math.hypot(x, z);
                if (r > 67.5) continue;
                clearColumn(level, mut, ox + x, oz + z, oy + 1, oy + 86, clip);
                double ang = Math.atan2(z, x);
                boolean lavaVein = Math.abs(Math.sin(ang * 6.0 + r * 0.14)) > 0.965 && r > 12.0 && r < 46.0;
                boolean calderaRing = Math.abs(r - 20.0) < 0.9 || Math.abs(r - 36.0) < 0.9;
                boolean southApproach = (z > 42 && Math.abs(x) <= 10);

                if (r <= 47.0) {
                    if (lavaVein || calderaRing) {
                        set(level, mut, ox + x, oy - 1, oz + z, ((x + z) % 3 == 0 ? shroomlight : magma), clip);
                        set(level, mut, ox + x, oy, oz + z, orangeGlass, clip);
                    } else if (r < 12.0) {
                        set(level, mut, ox + x, oy, oz + z, ((x + z) % 3 == 0 ? gilded : obsidian), clip);
                    } else {
                        BlockState fl = pickWeightedStone(ox + x, oy, oz + z, blackstone, smoothBasalt, basalt, obsidian, gilded);
                        set(level, mut, ox + x, oy, oz + z, fl, clip);
                    }
                } else if (southApproach) {
                    // Grand South Volcanic Causeway Bridge over the Lava Moat with Carved Parapets & Fire Pillars!
                    int ax = Math.abs(x);
                    if (ax == 10) {
                        set(level, mut, ox + x, oy, oz + z, gilded, clip);
                        set(level, mut, ox + x, oy + 1, oz + z, obsidian, clip);
                        set(level, mut, ox + x, oy + 2, oz + z, ((z % 4 == 0) ? gilded : blackstone), clip);
                        if (z % 6 == 0) {
                            set(level, mut, ox + x, oy + 3, oz + z, netherrack, clip);
                            set(level, mut, ox + x, oy + 4, oz + z, fire, clip);
                        }
                    } else if (ax <= 2) {
                        set(level, mut, ox + x, oy - 1, oz + z, magma, clip);
                        set(level, mut, ox + x, oy, oz + z, orangeGlass, clip);
                    } else {
                        set(level, mut, ox + x, oy, oz + z, pickWeightedStone(ox + x, oy, oz + z, blackstone, obsidian, smoothBasalt, basalt, gilded), clip);
                    }
                } else if (r <= 53.5) {
                    // Molten Lava Moat Ring tucked strictly around outer perimeter (`r = 47.5..53.5`)
                    set(level, mut, ox + x, oy - 3, oz + z, obsidian, clip);
                    set(level, mut, ox + x, oy - 2, oz + z, magma, clip);
                    set(level, mut, ox + x, oy - 1, oz + z, lava, clip);
                    set(level, mut, ox + x, oy, oz + z, AIR, clip);
                } else {
                    // Jagged Stepped Volcanic Crater Rim Cliffs (`r = 54..67`, soaring `14..28b` with molten veins!)
                    double rimPeak = 1.0 - Math.abs(r - 60.5) / 7.5;
                    int cliffH = Math.max(6, (int) Math.round(rimPeak * (22.0 + Math.sin(ang * 7.0) * 6.0)));
                    for (int y = 0; y <= cliffH; y++) {
                        boolean vein = (y % 6 == 0 && Math.abs(Math.sin(ang * 12.0 + y * 0.3)) > 0.80);
                        BlockState st = vein ? magma
                                : ((y == cliffH && y > 14) ? gilded
                                : pickWeightedStone(ox + x, oy + y, oz + z, basalt, smoothBasalt, obsidian, blackstone, gilded));
                        set(level, mut, ox + x, oy + y, oz + z, st, clip);
                    }
                }
            }
        }

        // 1B. MONUMENTAL SOUTH VOLCANIC DRAGON-GATEHOUSE BRIDGE ARCH (`z = +52..+58`, open `18W x 21H`!)
        if (intersectsXZ(clip, ox, oz + 55, 18, 8)) {
            for (int side : new int[]{-1, 1}) {
                int px = side * 12;
                for (int y = 1; y <= 32; y++) {
                    int rad = (y <= 6 || y == 32) ? 4 : 3;
                    for (int dx = -rad; dx <= rad; dx++) {
                        for (int dz = -rad; dz <= rad; dz++) {
                            if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                            boolean lavaSlit = (y >= 9 && y <= 26 && (dx == 0 || dz == 0) && (Math.abs(dx) == rad || Math.abs(dz) == rad));
                            BlockState st = lavaSlit ? ((y % 4 == 0) ? shroomlight : orangeGlass)
                                    : (y == 7 || y == 19 || y == 32 ? gilded
                                    : pickWeightedStone(ox + px + dx, oy + y, oz + 55 + dz, obsidian, blackstone, smoothBasalt, basalt, gilded));
                            set(level, mut, ox + px + dx, oy + y, oz + 55 + dz, st, clip);
                        }
                    }
                }
                // Blazing Volcanic Horn Crown atop each Gate Tower (`y = 33..40`)
                for (int h = 0; h <= 7; h++) {
                    drawSphereBlob(level, mut, ox + px + side * (h / 3), oy + 33 + h, oz + 55, (h < 4 ? 1 : 0),
                            (h >= 6 ? shroomlight : obsidian), clip);
                }
            }
            // Pointed Volcanic Basalt-Gilded Gate Arch spanning cleanly above the South Bridge (`y = 21..32`)!
            for (int ax = -11; ax <= 11; ax++) {
                int archY = 21 + (int) Math.round((1.0 - (ax * ax) / 121.0) * 6.0);
                for (int dz = -3; dz <= 3; dz++) {
                    for (int y = archY; y <= archY + 4; y++) {
                        boolean trim = (y == archY || y == archY + 4 || Math.abs(dz) == 3);
                        BlockState st = (Math.abs(ax) <= 1 && y == archY + 2) ? ochreGlow
                                : (trim ? ((Math.abs(ax) % 3 == 0) ? magma : gilded) : obsidian);
                        set(level, mut, ox + ax, oy + y, oz + 55 + dz, st, clip);
                    }
                }
                if (Math.abs(ax) == 6) {
                    set(level, mut, ox + ax, oy + archY - 1, oz + 55, hangLantern, clip);
                }
            }
        }

        // 2. TWIN COLOSSAL ANATOMICAL VOLCANIC DRAGON WINGS on East & West Rim (`wz = -30..+40`, `h = 74b`)!
        //    - Sweeping armored arm-bone rises from volcanic cliff (`z=-30, y=10`) -> spiked wrist claw (`z=-4, y=66..74`)
        //      -> tapers smoothly down to a razor-sharp pointed wingtip (`z=+40, y=26`, ZERO vertical cutoff!)
        //    - Continuous 2-block-thick scalloped flame membrane fills 100% between every pair of radiating finger bones (ZERO dangling ribs!)
        int[] tipZ = {-30, -8, 8, 24, 40};
        double[] tipY = {10.0, 14.0, 18.0, 20.0, 26.0};
        double[] scallopH = {0.0, 7.5, 8.5, 7.5};
        for (int side : new int[]{-1, 1}) {
            if (!intersectsXZ(clip, ox + side * 55, oz + 5, 16, 46)) continue;

            // 2A. Fill continuous 2-block-thick scalloped volcanic wing membrane + armored leading arm-bone (`wz = -30..+40`)
            for (int wz = -30; wz <= 40; wz++) {
                double frac = (wz + 30.0) / 70.0;
                int wx = side * (58 - (int) Math.round(Math.sin(frac * Math.PI) * 6.5));

                // Upper leading arm-bone -> sweeping primary wing edge meeting tip cleanly at (z=+40, y=26)
                double yTopD;
                if (wz <= -4) {
                    double u = (wz + 30.0) / 26.0;
                    yTopD = 10.0 + Math.sin(u * Math.PI * 0.5) * 56.0;
                } else {
                    double v = (wz + 4.0) / 44.0;
                    yTopD = 66.0 - Math.pow(v, 1.35) * 40.0;
                }
                int yTop = (int) Math.round(yTopD);

                // Lower scalloped bat/dragon-wing trailing edge connecting all 5 anchor points smoothly
                int seg = 0;
                for (int i = 0; i < 4; i++) {
                    if (wz >= tipZ[i] && wz <= tipZ[i + 1]) {
                        seg = i;
                        break;
                    }
                }
                double s = (wz - tipZ[seg]) / (double) (tipZ[seg + 1] - tipZ[seg]);
                double yBotD = tipY[seg] + (tipY[seg + 1] - tipY[seg]) * s + Math.sin(s * Math.PI) * scallopH[seg];
                int yBot = Math.min(yTop, (int) Math.round(yBotD));

                // Organic fiery volcanic wing membrane (2 blocks thick along X, zero harsh tiger stripes!)
                int span = Math.max(1, yTop - yBot);
                for (int my = yBot; my <= yTop; my++) {
                    int distFromBot = my - yBot;
                    double relH = (my - yBot) / (double) span;
                    int h = Math.floorMod(wz * 73856093 ^ my * 19349663 ^ side * 83492791, 100);
                    BlockState mem;
                    if (distFromBot == 0) {
                        mem = (h < 35) ? ochreGlow : yellowGlass;
                    } else if (distFromBot <= 2) {
                        mem = (h < 22) ? shroomlight : yellowGlass;
                    } else if (relH > 0.78) {
                        mem = (h < 28) ? magma : redGlass;
                    } else {
                        mem = (h < 14) ? shroomlight : (h < 32 ? redGlass : orangeGlass);
                    }
                    set(level, mut, ox + wx, oy + my, oz + wz, mem, clip);
                    set(level, mut, ox + wx - side, oy + my, oz + wz, (distFromBot == 0 ? gilded : mem), clip);
                }

                // Thick sculpted armored Obsidian-Gilded leading arm-bone & primary outer wing spar along `yTop`
                int boneRad = (wz <= 4) ? 2 : (wz <= 28 ? 1 : 0);
                drawSphereBlob(level, mut, ox + wx, oy + yTop, oz + wz, boneRad,
                        (Math.floorMod(wz, 5) == 0 ? gilded : obsidian), clip);
            }

            // 2B. Spiked Volcanic Wrist-Claw Spur crowning the high wrist apex (`z = -4..-11`, `y = 66..75`)!
            for (int c = 0; c <= 10; c++) {
                double f = c / 10.0;
                int cz = -4 - (int) Math.round(f * 7.0);
                int cy = 66 + (int) Math.round(f * 9.0);
                double frac = (cz + 30.0) / 70.0;
                int cx = side * (58 - (int) Math.round(Math.sin(frac * Math.PI) * 6.5));
                drawSphereBlob(level, mut, ox + cx, oy + cy, oz + cz, (c < 5 ? 1 : 0),
                        (c >= 8 ? ochreGlow : (c % 3 == 0 ? gilded : obsidian)), clip);
            }

            // 2C. Three Continuous Radiating Dragon Finger Bones curving strictly INSIDE the membrane
            //     from the Wrist Apex (`z = -4, y = 65`) right down to the 3 scalloped trailing tips (`z = -8, +8, +24`)!
            for (int finger = 1; finger <= 3; finger++) {
                double endZ = tipZ[finger];
                double endY = tipY[finger] - 1.5; // crisp 1.5b obsidian claw barb protruding right at each scallop peak!
                for (int step = 0; step <= 48; step++) {
                    double f = step / 48.0;
                    double fzD = -4.0 + (endZ + 4.0) * f + Math.sin(f * Math.PI) * (finger == 1 ? -1.5 : 2.2);
                    double fyD = 65.0 + (endY - 65.0) * Math.pow(f, 0.92);
                    int fz = (int) Math.round(fzD);
                    int fy = (int) Math.round(fyD);
                    double rimFrac = Math.max(0.0, Math.min(1.0, (fz + 30.0) / 70.0));
                    int fx = side * (58 - (int) Math.round(Math.sin(rimFrac * Math.PI) * 6.5));
                    BlockState ribSt = (step >= 45) ? ochreGlow : (step % 6 == 0 ? gilded : obsidian);
                    set(level, mut, ox + fx, oy + fy, oz + fz, ribSt, clip);
                    set(level, mut, ox + fx - side, oy + fy, oz + fz, ribSt, clip);
                    set(level, mut, ox + fx + side, oy + fy, oz + fz, obsidian, clip);
                    set(level, mut, ox + fx, oy + fy + 1, oz + fz, obsidian, clip);
                }
            }
        }

        // 3. NORTH VOLCANIC DRAGON-HORN CROWN MONOLITHS (`z = -58`, soaring to `y = 76`) + ANCHORED MOLTEN CORE RING!
        if (intersectsXZ(clip, ox, oz - 58, 26, 12)) {
            for (int side : new int[]{-1, 1}) {
                for (int t = 0; t <= 44; t++) {
                    double frac = t / 44.0;
                    int hx = side * (int) Math.round(14.0 + frac * 10.0 - Math.sin(frac * Math.PI) * 5.0);
                    int hy = 10 + (int) Math.round(frac * 64.0);
                    int hz = -56 - (int) Math.round(frac * 6.0);
                    drawSphereBlob(level, mut, ox + hx, oy + hy, oz + hz, (t < 24 ? 3 : (t < 38 ? 2 : 1)),
                            (t >= 39 ? shroomlight : (t % 4 == 0 ? gilded : obsidian)), clip);
                }
                // Structural Obsidian-Gilded Strut Arms anchoring the Molten Dragon-Core Ring solidly to BOTH Volcanic Horns!
                for (int sx = 9; sx <= 16; sx++) {
                    set(level, mut, ox + side * sx, oy + 46, oz - 58, (sx % 2 == 0 ? gilded : obsidian), clip);
                    set(level, mut, ox + side * sx, oy + 47, oz - 58, obsidian, clip);
                }
            }
            // Anchored Molten Dragon-Core Ring (`y = 46`, uses Ochre Froglight + Shroomlight instead of raw Gold Blocks!)
            for (int a = 0; a < 36; a++) {
                double ang = a * (Math.PI * 2.0 / 36.0);
                int rx = (int) Math.round(Math.cos(ang) * 9.0);
                int ry = 46 + (int) Math.round(Math.sin(ang) * 9.0);
                set(level, mut, ox + rx, oy + ry, oz - 58, (a % 3 == 0 ? ochreGlow : shroomlight), clip);
                set(level, mut, ox + rx, oy + ry, oz - 57, orangeGlass, clip);
            }
        }

        // 4. EIGHT ROARING VOLCANIC FIRE-BRAZIER PILLARS ringing `r = 43` (leaves inner `80b` caldera 100% open sky!)
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI / 4.0) + (Math.PI / 8.0);
            int bx = (int) Math.round(Math.cos(ang) * 43.0);
            int bz = (int) Math.round(Math.sin(ang) * 43.0);
            placeBrazierPillar(level, mut, ox + bx, oy + 1, oz + bz, clip,
                    8, obsidian, blackstone, gilded, netherrack, fire);
        }

        // Central Molten-Gold Inlaid Basalt Dragon Nest Dais + Cinder Dragon Altar
        buildSteppedDais(level, mut, ox, oy, oz, clip, 9, 3, obsidian, gilded, shroomlight);
        placeAltar(level, mut, ox, oy + 4, oz, clip, MythicSummonAltarBlock.GOD_CINDER_DRAGON);

        // 6 Volcanic Guard Spawners & 4 Sculpted Basalt-Gilded Dragon Hoard Reliquaries
        placeSpawnerCage(level, mut, ox - 36, oy + 1, oz + 20, clip, EntityType.BLAZE, rand, gilded);
        placeSpawnerCage(level, mut, ox + 36, oy + 1, oz + 20, clip, EntityType.MAGMA_CUBE, rand, gilded);
        placeSpawnerCage(level, mut, ox - 36, oy + 1, oz - 20, clip, EntityType.WITHER_SKELETON, rand, obsidian);
        placeSpawnerCage(level, mut, ox + 36, oy + 1, oz - 20, clip, EntityType.BLAZE, rand, obsidian);
        placeSpawnerCage(level, mut, ox - 20, oy + 1, oz - 38, clip, EntityType.MAGMA_CUBE, rand, blackstone);
        placeSpawnerCage(level, mut, ox + 20, oy + 1, oz - 38, clip, EntityType.WITHER_SKELETON, rand, blackstone);

        placeRelicChestShrine(level, mut, ox - 18, oy + 1, oz + 36, clip, 3, rand, obsidian, blackstone, gilded, shroomlight);
        placeRelicChestShrine(level, mut, ox + 18, oy + 1, oz + 36, clip, 3, rand, obsidian, blackstone, gilded, shroomlight);
        placeRelicChestShrine(level, mut, ox - 18, oy + 1, oz - 36, clip, 3, rand, obsidian, blackstone, gilded, shroomlight);
        placeRelicChestShrine(level, mut, ox + 18, oy + 1, oz - 36, clip, 3, rand, obsidian, blackstone, gilded, shroomlight);
    }

    // =========================================================================
    // 5. CERBERUS (Khuyển Tam Thủ Địa Ngục — 3 Heads & 3 Phase-2 Elements!)
    //    Palette matched to cerberus.png (#180018 void-plum, #181830, #901800)
    //    + glowmask (#901800 Alpha Crimson, #F06000/#F0F0A8 Fire Gold, #6018C0 Shadow Purple)!
    //    Architecture: TRI-FOLD EQUILATERAL UNDERWORLD BASTION (`88b` weighted arena), 3 Solid-Curtain Hellhound Monoliths,
    //    3 Framed Outer Underworld Entry Gate-Pylons, Dense Dark-Forged Sky Chains & 6 Sector-Matched Fire-Brazier Obelisks!
    // =========================================================================
    static void buildCerberusUnderworldGate(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                           int ox, int oy, int oz, BoundingBox clip, RandomSource rand) {
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState slateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState crackedSlate = Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
        BlockState basalt = Blocks.POLISHED_BASALT.defaultBlockState();
        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState cryingObs = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState netherBrick = Blocks.RED_NETHER_BRICKS.defaultBlockState();
        BlockState gilded = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState netherrack = Blocks.NETHERRACK.defaultBlockState();
        BlockState fire = Blocks.FIRE.defaultBlockState();
        BlockState soulSoil = Blocks.SOUL_SOIL.defaultBlockState();
        BlockState soulFire = Blocks.SOUL_FIRE.defaultBlockState();
        BlockState redstone = Blocks.REDSTONE_BLOCK.defaultBlockState();
        BlockState shroomlight = Blocks.SHROOMLIGHT.defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState redGlass = Blocks.RED_STAINED_GLASS.defaultBlockState();
        BlockState orangeGlass = Blocks.ORANGE_STAINED_GLASS.defaultBlockState();
        BlockState purpleGlass = Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState chain = Blocks.CHAIN.defaultBlockState();

        fillFoundation(level, mut, ox, oy, oz, -64, 64, -64, 64, 15, obsidian, clip);

        // 1. Charred Underworld Circular Arena (`r <= 44`) + Fortified 3-Layer Sector-Matched Hell-Bastion Rampart!
        int x0 = clampMinX(-64, ox, clip), x1 = clampMaxX(64, ox, clip);
        int z0 = clampMinZ(-64, oz, clip), z1 = clampMaxZ(64, oz, clip);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double r = Math.hypot(x, z);
                if (r > 63.5) continue;
                clearColumn(level, mut, ox + x, oz + z, oy + 1, oy + 78, clip);
                double ang = Math.atan2(z, x);
                int sector = (ang < -Math.PI / 6.0 && ang > -5.0 * Math.PI / 6.0) ? 0
                        : (x >= 0 ? 1 : 2);
                BlockState sectorGlow = (sector == 0) ? redGlass : (sector == 1 ? orangeGlass : purpleGlass);
                BlockState sectorCore = (sector == 0) ? redstone : (sector == 1 ? shroomlight : amethyst);
                BlockState sectorTrim = (sector == 0) ? netherBrick : (sector == 1 ? gilded : cryingObs);

                boolean ring = Math.abs(r - 16.0) < 0.9 || Math.abs(r - 32.0) < 0.9 || Math.abs(r - 44.0) < 1.1;
                boolean spoke = Math.abs(Math.sin((ang + Math.PI / 2.0) * 1.5)) < 0.055 && r > 10.0 && r < 52.0;

                if (r <= 44.5) {
                    if (ring || spoke) {
                        set(level, mut, ox + x, oy - 1, oz + z, sectorCore, clip);
                        set(level, mut, ox + x, oy, oz + z, sectorGlow, clip);
                    } else if (r < 11.0) {
                        set(level, mut, ox + x, oy, oz + z, ((x + z) & 1) == 0 ? obsidian : sectorTrim, clip);
                    } else {
                        BlockState fl = pickWeightedStone(ox + x, oy, oz + z, blackstone, slateBricks, obsidian, crackedSlate, basalt);
                        set(level, mut, ox + x, oy, oz + z, fl, clip);
                    }
                } else {
                    boolean gateGap = Math.abs(Math.cos((ang + Math.PI / 2.0) * 1.5)) < 0.25;
                    if (gateGap) {
                        set(level, mut, ox + x, oy, oz + z,
                                ((x + z) % 3 == 0 ? sectorTrim : pickWeightedStone(ox + x, oy, oz + z, blackstone, obsidian, slateBricks, crackedSlate, basalt)), clip);
                    } else {
                        // 3-Layer Crenellated Hell-Bastion Rampart (`r = 45..63`, height `5..15b`) with recessed glowing rune slits!
                        int wallH = (r < 50.0) ? 5 : (int) Math.round(14.5 - Math.abs(r - 56.5) * 1.35);
                        int clampedH = Math.max(4, wallH);
                        for (int y = 0; y <= clampedH; y++) {
                            boolean runeSlot = (r >= 50.0 && r <= 53.0 && y >= 6 && y <= 9 && ((x + z) % 5 == 0));
                            BlockState st = runeSlot ? sectorGlow
                                    : ((y == clampedH && clampedH >= 10) ? ((x + z) % 3 == 0 ? sectorCore : sectorTrim)
                                    : (y % 4 == 0 ? sectorTrim
                                    : pickWeightedStone(ox + x, oy + y, oz + z, obsidian, blackstone, slateBricks, crackedSlate, basalt)));
                            set(level, mut, ox + x, oy + y, oz + z, st, clip);
                        }
                    }
                }
            }
        }

        // 1B. THREE FRAMED UNDERWORLD ENTRY GATE-PYLONS flanking the 3 outer gateways (+90° South, -30° NE, -150° NW)!
        double[] entryAngles = {Math.PI / 2.0, -Math.PI / 6.0, -5.0 * Math.PI / 6.0};
        for (int e = 0; e < 3; e++) {
            double ang = entryAngles[e];
            double ux = Math.cos(ang), uz = Math.sin(ang);
            double tx = -uz, tz = ux;
            BlockState trim = (e == 0) ? netherBrick : (e == 1 ? gilded : cryingObs);
            BlockState core = (e == 0) ? redstone : (e == 1 ? shroomlight : amethyst);
            BlockState fuel = (e == 2) ? soulSoil : netherrack;
            BlockState flame = (e == 2) ? soulFire : fire;
            for (int side : new int[]{-1, 1}) {
                int px = (int) Math.round(ux * 54.0 + tx * side * 12.5);
                int pz = (int) Math.round(uz * 54.0 + tz * side * 12.5);
                if (!intersectsXZ(clip, ox + px, oz + pz, 5, 5)) continue;
                for (int y = 1; y <= 22; y++) {
                    int rad = (y <= 5 || y == 22) ? 3 : 2;
                    for (int dx = -rad; dx <= rad; dx++) {
                        for (int dz = -rad; dz <= rad; dz++) {
                            if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                            BlockState st = (y % 5 == 0) ? trim
                                    : (y == 13 && (dx == 0 || dz == 0) ? core : obsidian);
                            set(level, mut, ox + px + dx, oy + y, oz + pz + dz, st, clip);
                        }
                    }
                }
                set(level, mut, ox + px, oy + 23, oz + pz, fuel, clip);
                set(level, mut, ox + px, oy + 24, oz + pz, flame, clip);
            }
        }

        // 2. THREE COLOSSAL TRI-ELEMENTAL HELLHOUND GATE-MONOLITHS (120° apart at r = 52, height 64b!)
        double[] gateAngles = {-Math.PI / 2.0, Math.PI / 6.0, 5.0 * Math.PI / 6.0};
        int[][] monolithTops = new int[3][3];
        for (int g = 0; g < 3; g++) {
            double ang = gateAngles[g];
            double ux = Math.cos(ang), uz = Math.sin(ang);
            double tx = -uz, tz = ux;
            int gx = (int) Math.round(ux * 52.0);
            int gz = (int) Math.round(uz * 52.0);
            monolithTops[g] = new int[]{ox + gx, oy + 58, oz + gz};

            BlockState accent = (g == 0) ? netherBrick : (g == 1 ? gilded : cryingObs);
            BlockState glow = (g == 0) ? redstone : (g == 1 ? shroomlight : amethyst);
            BlockState flameGlass = (g == 0) ? redGlass : (g == 1 ? orangeGlass : purpleGlass);

            if (intersectsXZ(clip, ox + gx, oz + gz, 18, 18)) {
                for (int side : new int[]{-1, 1}) {
                    for (int y = 1; y <= 54; y++) {
                        double lean = (y / 54.0) * 5.0;
                        int px = gx + (int) Math.round(tx * side * (11.0 - lean));
                        int pz = gz + (int) Math.round(tz * side * (11.0 - lean));
                        int rad = (y <= 14) ? 3 : (y <= 38 ? 2 : 1);
                        BlockState st = (y % 6 == 0) ? glow : (y % 3 == 0 ? accent : obsidian);
                        drawSphereBlob(level, mut, ox + px, oy + y, oz + pz, rad, st, clip);
                    }
                }
                for (int s = -16; s <= 16; s++) {
                    double sd = s * 0.5;
                    int px = gx + (int) Math.round(tx * sd);
                    int pz = gz + (int) Math.round(tz * sd);
                    drawSphereBlob(level, mut, ox + px, oy + 52, oz + pz, 2, (Math.abs(sd) <= 2.2 ? glow : obsidian), clip);
                }
                for (int side : new int[]{-1, 1}) {
                    for (int h = 0; h <= 14; h++) {
                        int fx = gx + (int) Math.round(tx * side * (6 + h / 3) - ux * (h / 4.0));
                        int fz = gz + (int) Math.round(tz * side * (6 + h / 3) - uz * (h / 4.0));
                        drawSphereBlob(level, mut, ox + fx, oy + 52 + h, oz + fz, (h < 8 ? 2 : 1),
                                (h >= 11 ? glow : bone), clip);
                    }
                }
                // 100% Continuous Diagonal Hellfire Portal Curtain (half-step sampling prevents diagonal pinholes!)
                for (int s = -13; s <= 13; s++) {
                    double sd = s * 0.5;
                    for (int y = 26; y <= 48; y++) {
                        if (Math.hypot(sd / 6.5, (y - 37.0) / 11.5) > 1.0) continue;
                        int px = gx + (int) Math.round(tx * sd);
                        int pz = gz + (int) Math.round(tz * sd);
                        BlockState cur = (Math.abs(sd) <= 1.2 && Math.abs(y - 37) <= 3) ? glow : flameGlass;
                        set(level, mut, ox + px, oy + y, oz + pz, cur, clip);
                    }
                }
            }
        }

        // 3. MASSIVE AUTO-DENSE DARK-FORGED HELL-CHAINS linking all 3 Gate-Monoliths + Tri-Flame Hell-Crown Ring!
        BlockState darkChainNode = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        for (int g = 0; g < 3; g++) {
            int[] a = monolithTops[g];
            int[] b = monolithTops[(g + 1) % 3];
            drawChainCable(level, mut, a[0], a[1], a[2], b[0], b[1], b[2], 14.0, 96, darkChainNode, chain, clip);
            drawChainCable(level, mut, a[0], a[1] - 4, a[2], ox, oy + 22, oz, 8.0, 54, darkChainNode, chain, clip);
        }
        if (intersectsXZ(clip, ox, oz, 6, 6)) {
            for (int a = 0; a < 24; a++) {
                double ang = a * (Math.PI * 2.0 / 24.0);
                int rx = (int) Math.round(Math.cos(ang) * 4.5);
                int rz = (int) Math.round(Math.sin(ang) * 4.5);
                BlockState st = (a % 3 == 0) ? redstone : (a % 3 == 1 ? shroomlight : amethyst);
                set(level, mut, ox + rx, oy + 22, oz + rz, st, clip);
            }
        }

        // 4. SIX SECTOR-MATCHED UNDERWORLD FIRE-BRAZIER OBELISKS ringing `r = 39` (keeps central `70b` arena open!)
        for (int i = 0; i < 6; i++) {
            double ang = i * (Math.PI / 3.0) + (Math.PI / 6.0);
            int bx = (int) Math.round(Math.cos(ang) * 39.0);
            int bz = (int) Math.round(Math.sin(ang) * 39.0);
            int sector = (ang < -Math.PI / 6.0 && ang > -5.0 * Math.PI / 6.0) ? 0 : (bx >= 0 ? 1 : 2);
            BlockState trim = (sector == 0) ? netherBrick : (sector == 1 ? gilded : cryingObs);
            BlockState fuel = (sector == 2) ? soulSoil : netherrack;
            BlockState flame = (sector == 2) ? soulFire : fire;
            placeBrazierPillar(level, mut, ox + bx, oy + 1, oz + bz, clip,
                    8, obsidian, blackstone, trim, fuel, flame);
        }

        // Central Charred Hell-Obsidian Dais + Cerberus Altar
        buildSteppedDais(level, mut, ox, oy, oz, clip, 9, 3, obsidian, netherBrick, magma);
        placeAltar(level, mut, ox, oy + 4, oz, clip, MythicSummonAltarBlock.GOD_CERBERUS);

        // 6 Underworld Guard Spawners & 4 Sculpted Hell-Relic Vault Shrines
        placeSpawnerCage(level, mut, ox - 34, oy + 1, oz - 16, clip, EntityType.WITHER_SKELETON, rand, netherBrick);
        placeSpawnerCage(level, mut, ox + 34, oy + 1, oz - 16, clip, EntityType.BLAZE, rand, gilded);
        placeSpawnerCage(level, mut, ox - 30, oy + 1, oz + 24, clip, EntityType.WITHER_SKELETON, rand, cryingObs);
        placeSpawnerCage(level, mut, ox + 30, oy + 1, oz + 24, clip, EntityType.MAGMA_CUBE, rand, gilded);
        placeSpawnerCage(level, mut, ox, oy + 1, oz - 38, clip, EntityType.BLAZE, rand, netherBrick);
        placeSpawnerCage(level, mut, ox, oy + 1, oz + 38, clip, EntityType.WITHER_SKELETON, rand, obsidian);

        placeRelicChestShrine(level, mut, ox - 20, oy + 1, oz - 32, clip, 3, rand, obsidian, blackstone, netherBrick, redstone);
        placeRelicChestShrine(level, mut, ox + 20, oy + 1, oz - 32, clip, 3, rand, obsidian, blackstone, gilded, shroomlight);
        placeRelicChestShrine(level, mut, ox - 20, oy + 1, oz + 32, clip, 3, rand, obsidian, blackstone, cryingObs, amethyst);
        placeRelicChestShrine(level, mut, ox + 20, oy + 1, oz + 32, clip, 3, rand, obsidian, blackstone, gilded, shroomlight);
    }

    // =========================================================================
    // 6. NIGHTMARE KNIGHT (Hiệp Sĩ Ác Mộng Khổng Lồ — 19.5 BLOCKS TALL Armored Bone-Demon!)
    //    Palette matched to nightmare_knight.png (#181818, #901830, #480000) + glowmask (#F01830 blazing blood-crimson)!
    //    Architecture: Complete Enclosed-Perimeter Open-Roof Crimson-Obsidian Gothic Ruin Cathedral (`110x84x132`):
    //    - Weighted 5-block dark Gothic masonry across floor, 5 pairs of 58b flying-buttress piers, side walls, North Apse & South Westwork
    //    - 3-Layer Gothic Clerestory Side Curtain-Walls (`x = +-41..+-43, y = 1..20`) with recessed crimson lancets closing ALL side gaps!
    //    - Monumental North Gothic Apse Wall (`z = -58..-61, y = 1..34`) + Twin 58b North Apse Corner Turrets framing the 82b Greatsword!
    //    - Monumental 3-Layer South Gothic Westwork (`z = +49..+59`, Twin 68b Belfry Towers, Arcade Wings, 3-Archivolt Portal & 3D Rose Window)
    //    - 6 Blood-Carpet Aisle Fire-Brazier Candelabras & 4 Gothic Reliquary Chest Shrines!
    // =========================================================================
    private static BlockState pickGothicStone(int x, int y, int z,
                                              BlockState blackstone, BlockState deepslate,
                                              BlockState crackedSlate, BlockState obsidian, BlockState cobbledSlate) {
        return pickWeightedStone(x, y, z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
    }

    static void buildNightmareGothicCathedral(WorldGenLevel level, BlockPos.MutableBlockPos mut,
                                              int ox, int oy, int oz, BoundingBox clip, RandomSource rand) {
        BlockState deepslate = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState crackedSlate = Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
        BlockState cobbledSlate = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState blackstoneWall = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState crimsonBrick = Blocks.RED_NETHER_BRICKS.defaultBlockState();
        BlockState redGlass = Blocks.RED_STAINED_GLASS.defaultBlockState();
        BlockState blackGlass = Blocks.BLACK_STAINED_GLASS.defaultBlockState();
        BlockState redstone = Blocks.REDSTONE_BLOCK.defaultBlockState();
        BlockState shroomlight = Blocks.SHROOMLIGHT.defaultBlockState();
        BlockState netherrack = Blocks.NETHERRACK.defaultBlockState();
        BlockState fire = Blocks.FIRE.defaultBlockState();
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

        fillFoundation(level, mut, ox, oy, oz, -54, 54, -66, 66, 18, cobbledSlate, clip);

        // 1. Monumental Gothic Cathedral Nave Floor (`x = -44..+44`, `z = -62..+65`)
        int x0 = clampMinX(-54, ox, clip), x1 = clampMaxX(54, ox, clip);
        int z0 = clampMinZ(-66, oz, clip), z1 = clampMaxZ(66, oz, clip);
        for (int x = x0; x <= x1; x++) {
            int ax = Math.abs(x);
            for (int z = z0; z <= z1; z++) {
                boolean inNave = (ax <= 44 && z >= -62 && z <= 60);
                boolean inTransept = (ax <= 52 && Math.abs(z + 4) <= 22);
                boolean inSouthApproach = (ax <= 18 && z > 60 && z <= 65);
                if (!inNave && !inTransept && !inSouthApproach) continue;
                clearColumn(level, mut, ox + x, oz + z, oy + 1, oy + 88, clip);
                boolean carpet = (ax <= 6 && z >= -44 && z <= 64);
                boolean carpetTrim = (ax == 7 && z >= -44 && z <= 64);
                boolean battleCircle = Math.abs(Math.hypot(x, z + 4) - 24.0) < 1.1;
                BlockState fl;
                if (battleCircle || carpetTrim) {
                    set(level, mut, ox + x, oy - 1, oz + z, redstone, clip);
                    fl = redGlass;
                } else if (carpet) {
                    fl = ((x + z) % 4 == 0) ? crimsonBrick : obsidian;
                } else {
                    fl = pickGothicStone(ox + x, oy, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                }
                set(level, mut, ox + x, oy, oz + z, fl, clip);
            }
        }

        // 2. FIVE PAIRS OF SOARING POINTED GOTHIC FLYING-BUTTRESS ARCHES (`gz = -44, -26, -8, +10, +28`, height `58b`)
        for (int gz = -44; gz <= 28; gz += 18) {
            for (int side : new int[]{-1, 1}) {
                if (!intersectsXZ(clip, ox + side * 38, oz + gz, 16, 6)) continue;
                for (int y = 1; y <= 44; y++) {
                    int rad = (y <= 10) ? 3 : 2;
                    boolean trimBand = (y == 11 || y == 26 || y == 42);
                    for (int dx = -rad; dx <= rad; dx++) {
                        for (int dz = -rad; dz <= rad; dz++) {
                            if (Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
                            BlockState st = trimBand
                                    ? ((dx == 0 || dz == 0) ? crimsonBrick : obsidian)
                                    : pickGothicStone(ox + side * 39 + dx, oy + y, oz + gz + dz,
                                            blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + side * 39 + dx, oy + y, oz + gz + dz, st, clip);
                        }
                    }
                    if (y >= 14 && y <= 38 && y % 6 == 0) {
                        set(level, mut, ox + side * 37, oy + y, oz + gz, redstone, clip);
                    }
                }
                for (int y = 45; y <= 58; y++) {
                    int r = (y < 51) ? 1 : 0;
                    BlockState spireSt = (y >= 56) ? crimsonBrick : (y % 4 == 0 ? obsidian : blackstone);
                    drawSphereBlob(level, mut, ox + side * 39, oy + y, oz + gz, r, spireSt, clip);
                }
                for (int s = 0; s <= 18; s++) {
                    double frac = s / 18.0;
                    int ax = side * (37 - (int) Math.round(frac * 15.0));
                    int ay = 32 + (int) Math.round(Math.sin(frac * Math.PI * 0.62) * 24.0);
                    BlockState archSt = (s % 5 == 0) ? crimsonBrick
                            : pickGothicStone(ox + ax, oy + ay, oz + gz, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                    drawSphereBlob(level, mut, ox + ax, oy + ay, oz + gz, (s < 12 ? 2 : 1), archSt, clip);
                }
            }
        }

        // 2B. CONTINUOUS 3-LAYER GOTHIC CLERESTORY SIDE CURTAIN-WALLS (`x = +-40..+-43, z = -54..+49, y = 1..22`)!
        //     Closes ALL awkward open gaps between the side buttress piers with recessed pointed stained-glass lancets & battlements!
        for (int side : new int[]{-1, 1}) {
            if (!intersectsXZ(clip, ox + side * 41, oz - 2, 5, 56)) continue;
            int sz0 = clampMinZ(-54, oz, clip), sz1 = clampMaxZ(49, oz, clip);
            for (int z = sz0; z <= sz1; z++) {
                // Skip exact pier footprint (`gz = -44, -26, -8, +10, +28` ±2) so piers project cleanly in front/behind
                int mod18 = Math.floorMod(z + 44, 18);
                if (z >= -46 && z <= 30 && (mod18 <= 2 || mod18 >= 16)) continue;
                // Two recessed Gothic pointed lancets per 18-block bay (centered around mod18 = 6 and 12)
                int bayDist = Math.min(Math.abs(mod18 - 6), Math.abs(mod18 - 12));
                boolean isBayPilaster = (mod18 == 9 || z > 32 && (z % 9 == 0));

                for (int y = 1; y <= 22; y++) {
                    // Crenellated Gothic Parapet Battlements (`y = 20..22`)
                    if (y >= 20) {
                        boolean merlon = (isBayPilaster || (Math.floorMod(z, 4) <= 1));
                        if (merlon) {
                            set(level, mut, ox + side * 42, oy + y, oz + z, (y == 22 ? crimsonBrick : obsidian), clip);
                            if (y == 20) {
                                set(level, mut, ox + side * 41, oy + y, oz + z, blackstone, clip);
                                set(level, mut, ox + side * 43, oy + y, oz + z, crimsonBrick, clip);
                            }
                        }
                        continue;
                    }
                    // Heavy Stepped Base Plinth (`y = 1..5`, full 4-block depth `x = +-40..+-43`)
                    if (y <= 5) {
                        for (int oxOff = 40; oxOff <= 43; oxOff++) {
                            if (y >= 4 && oxOff == 40 && !isBayPilaster) continue;
                            BlockState st = (y == 5) ? crimsonBrick
                                    : pickGothicStone(ox + side * oxOff, oy + y, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + side * oxOff, oy + y, oz + z, st, clip);
                        }
                        continue;
                    }
                    // Recessed Pointed Crimson Lancet Windows (`y = 6..17`, outer bars at `43/41`, stained glass core at `42`)
                    double lancetW = 2.0 * Math.max(0.0, 1.0 - Math.pow(Math.max(0.0, (y - 13.0) / 4.5), 1.5));
                    if (!isBayPilaster && y <= 17 && bayDist <= lancetW) {
                        set(level, mut, ox + side * 42, oy + y, oz + z,
                                (bayDist == 0 && y == 14 ? redstone : (((y + z) % 3 == 0) ? blackGlass : redGlass)), clip);
                        if (y % 5 == 0 || bayDist == 0) {
                            set(level, mut, ox + side * 43, oy + y, oz + z, bars, clip);
                            set(level, mut, ox + side * 41, oy + y, oz + z, bars, clip);
                        }
                    } else {
                        int xMin = (isBayPilaster || y >= 18) ? 40 : 41;
                        int xMax = (isBayPilaster || y >= 18) ? 43 : 42;
                        for (int oxOff = xMin; oxOff <= xMax; oxOff++) {
                            BlockState st = (y == 18 && (oxOff == 40 || oxOff == 43)) ? crimsonBrick
                                    : pickGothicStone(ox + side * oxOff, oy + y, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + side * oxOff, oy + y, oz + z, st, clip);
                        }
                    }
                }
            }
        }

        // 2C. MONUMENTAL NORTH GOTHIC APSE WALL (`x = -39..+39, z = -58..-61, y = 1..34`) + TWIN 58b NORTH APSE TURRETS!
        //     Frames the colossal 82-block Greatsword Monolith so the North end of the Cathedral feels grand & complete!
        for (int side : new int[]{-1, 1}) {
            int tx = side * 39;
            int tz = -57;
            if (intersectsXZ(clip, ox + tx, oz + tz, 8, 8)) {
                for (int y = 1; y <= 46; y++) {
                    int r = (y <= 8 || y == 36 || y == 46) ? 4 : 3;
                    for (int dx = -r; dx <= r; dx++) {
                        int adx = Math.abs(dx);
                        for (int dz = -r; dz <= r; dz++) {
                            int adz = Math.abs(dz);
                            if (adx == r && adz == r && y != 46) continue;
                            if (adx < r - 1 && adz < r - 1 && y > 1 && y < 45) continue;
                            // Open belfry lantern openings (`y = 37..44`)
                            if (y >= 37 && y <= 44 && ((adx >= 2 && adz <= 1) || (adz >= 2 && adx <= 1))) continue;
                            BlockState st = (y == 9 || y == 36 || y == 46) ? crimsonBrick
                                    : pickGothicStone(ox + tx + dx, oy + y, oz + tz + dz, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + tx + dx, oy + y, oz + tz + dz, st, clip);
                        }
                    }
                }
                for (int by = 38; by <= 42; by++) {
                    set(level, mut, ox + tx, oy + by, oz + tz, (by == 40 ? shroomlight : redstone), clip);
                }
                // Steep Tapered North Apse Spire (`y = 47..58`)
                for (int y = 47; y <= 58; y++) {
                    int sr = (y <= 50) ? 2 : (y <= 55 ? 1 : 0);
                    for (int dx = -sr; dx <= sr; dx++) {
                        for (int dz = -sr; dz <= sr; dz++) {
                            if (sr == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                            BlockState sp = (y >= 57) ? redstone : ((Math.abs(dx) == sr || Math.abs(dz) == sr) ? obsidian : blackstone);
                            set(level, mut, ox + tx + dx, oy + y, oz + tz + dz, sp, clip);
                        }
                    }
                }
                // Flying Arch connecting North Apse Turret (`z = -57`) to the first side pier (`gz = -44`)!
                for (int s = 0; s <= 14; s++) {
                    double f = s / 14.0;
                    int az = -54 + (int) Math.round(f * 10.0);
                    int ay = 34 + (int) Math.round(Math.sin(f * Math.PI) * 10.0);
                    drawSphereBlob(level, mut, ox + tx, oy + ay, oz + az, 1, (s % 4 == 0 ? crimsonBrick : blackstone), clip);
                }
            }
        }
        // North Apse Stained-Glass Choir Wall spanning `x = -35..+35, z = -58..-61` (peaking at `y = 34` behind Greatsword!)
        if (intersectsXZ(clip, ox, oz - 59, 36, 4)) {
            int nx0 = clampMinX(-35, ox, clip), nx1 = clampMaxX(35, ox, clip);
            for (int x = nx0; x <= nx1; x++) {
                int ax = Math.abs(x);
                int topY = (ax <= 14) ? 34 : (ax <= 26 ? 28 : 22);
                boolean isButtress = (ax == 14 || ax == 26 || ax == 35 || ax == 0);
                int bayMod = Math.floorMod(ax, 6);
                for (int y = 1; y <= topY; y++) {
                    if (y <= 6) {
                        for (int z = -61; z <= -58; z++) {
                            BlockState st = (y == 6) ? crimsonBrick
                                    : pickGothicStone(ox + x, oy + y, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + x, oy + y, oz + z, st, clip);
                        }
                        continue;
                    }
                    boolean inLancet = !isButtress && y >= 8 && y <= topY - 6 && (bayMod >= 2 && bayMod <= 4);
                    if (inLancet) {
                        set(level, mut, ox + x, oy + y, oz - 60, (bayMod == 3 && y % 6 == 0 ? redstone : ((x + y) % 3 == 0 ? blackGlass : redGlass)), clip);
                        if (bayMod == 3 || y % 6 == 0) {
                            set(level, mut, ox + x, oy + y, oz - 59, bars, clip);
                            set(level, mut, ox + x, oy + y, oz - 61, bars, clip);
                        }
                    } else {
                        int zMin = (isButtress || y >= topY - 2) ? -61 : -60;
                        int zMax = (isButtress || y >= topY - 2) ? -58 : -59;
                        for (int z = zMin; z <= zMax; z++) {
                            BlockState st = (y == topY || (y == topY - 2 && (z == -58 || z == -61))) ? crimsonBrick
                                    : pickGothicStone(ox + x, oy + y, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + x, oy + y, oz + z, st, clip);
                        }
                    }
                }
                if (isButtress) {
                    for (int py = topY + 1; py <= topY + 6; py++) {
                        set(level, mut, ox + x, oy + py, oz - 60, (py >= topY + 5 ? crimsonBrick : obsidian), clip);
                    }
                }
            }
        }

        // 3. MONUMENTAL 3-LAYER SOUTH GOTHIC WESTWORK GATEHOUSE (`x = -45..+45`, `z = +48..+62`, height `68b`!)
        // 3A. TWIN 68-BLOCK CORNER GOTHIC BELFRY TOWERS (`x = +-39`, `z = +54`)
        for (int side : new int[]{-1, 1}) {
            int tx = side * 39;
            int tz = 54;
            if (!intersectsXZ(clip, ox + tx, oz + tz, 9, 9)) continue;

            for (int y = 1; y <= 54; y++) {
                boolean plinth = (y <= 10);
                boolean cornice = (y == 11 || y == 41 || y == 54);
                boolean belfry = (y >= 42 && y <= 53);
                int r = (plinth || cornice) ? 5 : 4;
                for (int dx = -r; dx <= r; dx++) {
                    int adx = Math.abs(dx);
                    for (int dz = -r; dz <= r; dz++) {
                        int adz = Math.abs(dz);
                        if (adx == r && adz == r && !cornice) continue;
                        boolean shell = (adx >= r - 1 || adz >= r - 1);
                        if (!shell && y > 1 && y < 53) continue;

                        int lancetHalfW = (y >= 35) ? 0 : 1;
                        boolean lancetOuter = (y >= 15 && y <= 38)
                                && ((adx == 4 && adz <= lancetHalfW) || (adz == 4 && adx <= lancetHalfW));
                        boolean lancetInner = (y >= 15 && y <= 38)
                                && ((adx == 3 && adz <= lancetHalfW) || (adz == 3 && adx <= lancetHalfW));
                        if (lancetOuter) {
                            set(level, mut, ox + tx + dx, oy + y, oz + tz + dz, (y % 6 == 0 ? blackstone : bars), clip);
                            continue;
                        }
                        if (lancetInner) {
                            set(level, mut, ox + tx + dx, oy + y, oz + tz + dz, (y % 8 == 0 ? redstone : redGlass), clip);
                            continue;
                        }

                        if (belfry && y >= 43 && y <= 51 && ((adx >= 3 && adz <= 1) || (adz >= 3 && adx <= 1))) {
                            if (y == 51 && (adx == 4 || adz == 4)) {
                                set(level, mut, ox + tx + dx, oy + y, oz + tz + dz, crimsonBrick, clip);
                            }
                            continue;
                        }

                        BlockState st = cornice
                                ? ((adx == r || adz == r) ? crimsonBrick : obsidian)
                                : pickGothicStone(ox + tx + dx, oy + y, oz + tz + dz,
                                        blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                        set(level, mut, ox + tx + dx, oy + y, oz + tz + dz, st, clip);
                    }
                }
                if (y <= 40) {
                    for (int ribOff : new int[]{-2, 2}) {
                        BlockState ribSt = (y % 7 == 0) ? crimsonBrick : obsidian;
                        set(level, mut, ox + tx + ribOff, oy + y, oz + tz + 5, ribSt, clip);
                        set(level, mut, ox + tx + ribOff, oy + y, oz + tz - 5, ribSt, clip);
                        set(level, mut, ox + tx + side * 5, oy + y, oz + tz + ribOff, ribSt, clip);
                    }
                }
            }
            for (int by = 45; by <= 49; by++) {
                set(level, mut, ox + tx, oy + by, oz + tz, (by == 47 ? shroomlight : redstone), clip);
            }
            for (int cx : new int[]{-4, 4}) {
                for (int cz : new int[]{-4, 4}) {
                    for (int py = 55; py <= 62; py++) {
                        set(level, mut, ox + tx + cx, oy + py, oz + tz + cz,
                                (py >= 61 ? crimsonBrick : (py % 3 == 0 ? obsidian : blackstone)), clip);
                    }
                }
            }
            for (int y = 55; y <= 68; y++) {
                int sr = (y <= 57) ? 3 : (y <= 61 ? 2 : (y <= 65 ? 1 : 0));
                for (int dx = -sr; dx <= sr; dx++) {
                    for (int dz = -sr; dz <= sr; dz++) {
                        if (sr >= 2 && Math.abs(dx) == sr && Math.abs(dz) == sr) continue;
                        BlockState sp = (y >= 67) ? redstone
                                : ((Math.abs(dx) == sr || Math.abs(dz) == sr) ? ((y % 3 == 0) ? crimsonBrick : obsidian) : blackstone);
                        set(level, mut, ox + tx + dx, oy + y, oz + tz + dz, sp, clip);
                    }
                }
            }
            for (int s = 0; s <= 22; s++) {
                double f = s / 22.0;
                int az = 28 + (int) Math.round(f * 22.0);
                int ay = 34 + (int) Math.round(Math.sin(f * Math.PI) * 14.0);
                drawSphereBlob(level, mut, ox + tx, oy + ay, oz + az, 1,
                        (s % 4 == 0 ? crimsonBrick : blackstone), clip);
            }
        }

        // 3B. SCULPTED 3-LAYER OPEN-ARCADE GOTHIC GALLERY WINGS (`x = +-17..+-34`, `z = +51..+57`) + FLYING BUTTRESS STRUTS!
        for (int side : new int[]{-1, 1}) {
            if (!intersectsXZ(clip, ox + side * 25, oz + 54, 12, 6)) continue;
            for (int lx = 17; lx <= 34; lx++) {
                int wx = side * lx;
                boolean isPier = (lx <= 18 || (lx >= 24 && lx <= 26) || lx >= 32);
                int bayDist = Math.min(Math.abs(lx - 21), Math.abs(lx - 29));
                int topY = isPier ? 44 : 38;

                for (int y = 1; y <= topY; y++) {
                    if (y <= 8) {
                        for (int z = 52; z <= 56; z++) {
                            if (y >= 5 && (z == 52 || z == 56) && !isPier) continue;
                            BlockState st = (y == 8) ? crimsonBrick
                                    : pickGothicStone(ox + wx, oy + y, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + wx, oy + y, oz + z, st, clip);
                        }
                        continue;
                    }
                    if (isPier) {
                        int zSpan = (y <= 38) ? 3 : 2;
                        for (int dz = -zSpan; dz <= zSpan; dz++) {
                            if (Math.abs(dz) == zSpan && (lx == 18 || lx == 24 || lx == 26 || lx == 32)) continue;
                            BlockState st = (y == 22 || y == 37) ? crimsonBrick
                                    : pickGothicStone(ox + wx, oy + y, oz + 54 + dz, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + wx, oy + y, oz + 54 + dz, st, clip);
                        }
                    } else {
                        double archCut = 3.0 * Math.max(0.0, 1.0 - Math.pow(Math.max(0.0, (y - 25.0) / 8.0), 1.5));
                        if (y <= 33 && bayDist <= archCut) {
                            if (y >= 26) {
                                set(level, mut, ox + wx, oy + y, oz + 54, (bayDist == 0 && y == 29 ? redstone : redGlass), clip);
                            } else if (bayDist == 0 || y % 6 == 0) {
                                set(level, mut, ox + wx, oy + y, oz + 54, bars, clip);
                            }
                        } else {
                            int zMin = (y >= 37) ? 52 : 53;
                            int zMax = (y >= 37) ? 56 : 55;
                            for (int z = zMin; z <= zMax; z++) {
                                BlockState st = (y == 37 && (z == 52 || z == 56)) ? crimsonBrick
                                        : pickGothicStone(ox + wx, oy + y, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                                set(level, mut, ox + wx, oy + y, oz + z, st, clip);
                            }
                        }
                    }
                }
                if (lx == 25) {
                    for (int py = 45; py <= 52; py++) {
                        set(level, mut, ox + wx, oy + py, oz + 54, (py >= 51 ? crimsonBrick : obsidian), clip);
                    }
                }
            }
            for (int s = 0; s <= 22; s++) {
                double f = s / 22.0;
                int fx = side * (34 - (int) Math.round(f * 19.0));
                int fy = 40 + (int) Math.round(f * 11.0 + Math.sin(f * Math.PI) * 5.0);
                drawSphereBlob(level, mut, ox + fx, oy + fy, oz + 54, 1,
                        (s % 5 == 0 ? crimsonBrick : obsidian), clip);
                if (s == 7 || s == 14) {
                    for (int sy = 38; sy < fy; sy++) {
                        set(level, mut, ox + fx, oy + sy, oz + 54, blackstoneWall, clip);
                    }
                }
            }
        }

        // 3C. MONUMENTAL 9-BLOCK-DEEP 3-ARCHIVOLT CENTRAL GOTHIC PORTAL, 3D ROSE WINDOW & 68b WIMPERG GABLE!
        if (intersectsXZ(clip, ox, oz + 54, 19, 8)) {
            int cx0 = clampMinX(-15, ox, clip), cx1 = clampMaxX(15, ox, clip);
            for (int x = cx0; x <= cx1; x++) {
                int ax = Math.abs(x);
                int gablePeak = 63 - (ax * 4) / 3;
                for (int y = 1; y <= gablePeak; y++) {
                    double innerCut = 10.5 * Math.max(0.0, 1.0 - Math.pow(Math.max(0.0, (y - 17.0) / 11.5), 1.55));
                    double midCut   = 11.8 * Math.max(0.0, 1.0 - Math.pow(Math.max(0.0, (y - 18.0) / 12.5), 1.55));
                    double outerCut = 13.0 * Math.max(0.0, 1.0 - Math.pow(Math.max(0.0, (y - 19.0) / 13.5), 1.55));

                    double roseD = Math.hypot(x, y - 43.0);
                    boolean inRoseGlass = (roseD <= 6.4 && y >= 36);
                    boolean inRoseFrame = (roseD > 6.4 && roseD <= 8.0 && y >= 35);

                    for (int z = 49; z <= 59; z++) {
                        int dz = Math.abs(z - 54);
                        if (y >= gablePeak - 2) {
                            if (dz <= 4 || (y == gablePeak && dz == 5)) {
                                boolean edgeTrim = (y == gablePeak || dz >= 4);
                                BlockState st = edgeTrim ? ((y == gablePeak && ax % 3 == 0) ? crimsonBrick : obsidian) : blackstone;
                                set(level, mut, ox + x, oy + y, oz + z, st, clip);
                            }
                            continue;
                        }
                        if (dz > 4) continue;
                        if (inRoseFrame && dz <= 3) {
                            set(level, mut, ox + x, oy + y, oz + z, (dz == 3 ? crimsonBrick : obsidian), clip);
                            continue;
                        }
                        if (inRoseGlass) {
                            if (dz == 0) {
                                boolean wheelSpoke = (Math.abs(x) == 0 || Math.abs(y - 43) == 0
                                        || Math.abs(ax - Math.abs(y - 43)) <= 0);
                                boolean innerStoneRing = (roseD >= 3.2 && roseD <= 4.1);
                                BlockState glassSt;
                                if (roseD < 1.6) {
                                    glassSt = shroomlight;
                                } else if (wheelSpoke || innerStoneRing) {
                                    glassSt = obsidian;
                                } else {
                                    glassSt = (roseD < 3.2) ? redstone : (((x + y) % 3 == 0) ? blackGlass : redGlass);
                                }
                                set(level, mut, ox + x, oy + y, oz + z, glassSt, clip);
                            } else if (dz == 1 && (Math.abs(x) == 0 || Math.abs(y - 43) == 0)) {
                                set(level, mut, ox + x, oy + y, oz + z, bars, clip);
                            }
                            continue;
                        }
                        if (dz <= 2) {
                            if (y <= 28 && ax <= innerCut) {
                                if (dz == 0 && y >= 26 && (ax % 2 == 0)) {
                                    set(level, mut, ox + x, oy + y, oz + z, bars, clip);
                                }
                                continue;
                            }
                            boolean innerArchEdge = (y <= 29 && ax <= innerCut + 1.3);
                            BlockState st = innerArchEdge ? crimsonBrick
                                    : pickGothicStone(ox + x, oy + y, oz + z, blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + x, oy + y, oz + z, st, clip);
                        } else if (dz == 3) {
                            if (y <= 30 && ax <= midCut) continue;
                            boolean midArchEdge = (y <= 31 && ax <= midCut + 1.3);
                            if (midArchEdge || y == 34 || y == 35) {
                                set(level, mut, ox + x, oy + y, oz + z, midArchEdge ? obsidian : crimsonBrick, clip);
                            }
                        } else if (dz == 4) {
                            if (y <= 32 && ax <= outerCut) continue;
                            boolean outerArchEdge = (y <= 33 && ax <= outerCut + 1.5);
                            if (outerArchEdge) {
                                set(level, mut, ox + x, oy + y, oz + z, ((x + y) % 3 == 0 ? crimsonBrick : obsidian), clip);
                            }
                        }
                    }
                }
            }

            // Twin Heavy Flanking Portal Buttress Piers (`x = +-15`, `y = 1..54`, spires `55..63`) + Supported Hanging Lanterns!
            for (int side : new int[]{-1, 1}) {
                int px = side * 15;
                for (int y = 1; y <= 54; y++) {
                    int rx = (y <= 10) ? 2 : 1;
                    int rz = (y <= 10) ? 4 : 3;
                    boolean band = (y == 11 || y == 28 || y == 46 || y == 54);
                    for (int dx = -rx; dx <= rx; dx++) {
                        for (int dz = -rz; dz <= rz; dz++) {
                            if (Math.abs(dx) == rx && Math.abs(dz) == rz && !band) continue;
                            BlockState st = band ? crimsonBrick
                                    : pickGothicStone(ox + px + dx, oy + y, oz + 54 + dz,
                                            blackstone, deepslate, crackedSlate, obsidian, cobbledSlate);
                            set(level, mut, ox + px + dx, oy + y, oz + 54 + dz, st, clip);
                        }
                    }
                }
                for (int py = 55; py <= 63; py++) {
                    int r = (py <= 58) ? 1 : 0;
                    drawSphereBlob(level, mut, ox + px, oy + py, oz + 54, r,
                            (py >= 62 ? redstone : (py % 3 == 0 ? crimsonBrick : obsidian)), clip);
                }
                for (int lz : new int[]{50, 58}) {
                    set(level, mut, ox + side * 14, oy + 12, oz + lz, obsidian, clip);
                    set(level, mut, ox + side * 13, oy + 12, oz + lz, blackstone, clip);
                    set(level, mut, ox + side * 13, oy + 11, oz + lz, lantern, clip);
                }
            }

            // Blazing Crimson-Obsidian Gothic Cross Finial crowning the Wimperg Gable (`y = 63..71`)
            for (int y = 63; y <= 71; y++) {
                set(level, mut, ox, oy + y, oz + 54, (y >= 69 ? redstone : obsidian), clip);
            }
            for (int dx = -3; dx <= 3; dx++) {
                set(level, mut, ox + dx, oy + 68, oz + 54, (Math.abs(dx) == 3 ? redstone : crimsonBrick), clip);
            }

            // Flanking Grounded South Entrance Crimson Fire Braziers (`x = +-13, z = +61`)
            for (int side : new int[]{-1, 1}) {
                int bx = ox + side * 13;
                int bz = oz + 61;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        set(level, mut, bx + dx, oy + 1, bz + dz, obsidian, clip);
                        set(level, mut, bx + dx, oy + 2, bz + dz, (dx == 0 && dz == 0 ? netherrack : crimsonBrick), clip);
                    }
                }
                set(level, mut, bx, oy + 3, bz, fire, clip);
            }
        }

        // 4. TITANIC 82-BLOCK SCULPTED NIGHTMARE GREATSWORD MONOLITH plunged behind the North Altar (`(0, 1..82, -52)`)!
        if (intersectsXZ(clip, ox, oz - 52, 22, 8)) {
            for (int y = 1; y <= 54; y++) {
                int halfW = (y <= 10) ? Math.max(1, y / 2) : 5;
                for (int dx = -halfW; dx <= halfW; dx++) {
                    int ax = Math.abs(dx);
                    BlockState st = (ax == halfW) ? redstone
                            : (ax == 0 ? ((y % 4 == 0) ? redstone : crimsonBrick) : obsidian);
                    set(level, mut, ox + dx, oy + y, oz - 52, st, clip);
                    if (ax < halfW) {
                        set(level, mut, ox + dx, oy + y, oz - 51, (ax == 0 ? redGlass : blackstone), clip);
                        set(level, mut, ox + dx, oy + y, oz - 53, (ax == 0 ? redGlass : blackstone), clip);
                    }
                }
            }
            for (int dx = -18; dx <= 18; dx++) {
                int ax = Math.abs(dx);
                int gy = 55 + (int) Math.round(Math.pow(ax / 18.0, 1.5) * 7.0);
                drawSphereBlob(level, mut, ox + dx, oy + gy, oz - 52, (ax < 10 ? 2 : 1),
                        (ax <= 3 ? redstone : (ax % 4 == 0 ? crimsonBrick : obsidian)), clip);
            }
            for (int y = 58; y <= 78; y++) {
                drawSphereBlob(level, mut, ox, oy + y, oz - 52, 2, (y % 3 == 0 ? crimsonBrick : blackstone), clip);
            }
            drawSphereBlob(level, mut, ox, oy + 80, oz - 52, 3, redstone, clip);
        }

        // 5. EIGHT SLANTED GIANT BONE-SPIKE CLUSTERS, DARK FORGED SOUL-CHAINS & 6 GOTHIC AISLE FIRE-BRAZIER CANDELABRAS!
        int[][] spikes = {{-30, -34}, {30, -34}, {-30, 18}, {30, 18}, {-34, -8}, {34, -8}, {-22, -48}, {22, -48}};
        for (int i = 0; i < spikes.length; i++) {
            int sx = spikes[i][0], sz = spikes[i][1];
            if (!intersectsXZ(clip, ox + sx, oz + sz, 6, 6)) continue;
            int h = 18 + (i % 3) * 6;
            int leanX = (sx > 0) ? -1 : 1;
            for (int y = 1; y <= h; y++) {
                int bx = sx + (leanX * y) / 4;
                int rad = (y < h / 3) ? 2 : (y < (h * 2) / 3 ? 1 : 0);
                drawSphereBlob(level, mut, ox + bx, oy + y, oz + sz, rad, (y > h - 3 ? redstone : bone), clip);
            }
        }
        drawChainCable(level, mut, ox - 16, oy + 60, oz - 52, ox - 39, oy + 46, oz - 26, 6.0, 48, blackstoneWall, chain, clip);
        drawChainCable(level, mut, ox + 16, oy + 60, oz - 52, ox + 39, oy + 46, oz - 26, 6.0, 48, blackstoneWall, chain, clip);

        // 6 Tall Gothic Crimson Fire-Brazier Candelabras lining the Grand Blood-Carpet Aisle (outside the `r = 24` battle circle!)
        for (int side : new int[]{-1, 1}) {
            for (int az : new int[]{38, 22, -32}) {
                placeBrazierPillar(level, mut, ox + side * 11, oy + 1, oz + az, clip,
                        7, obsidian, blackstone, crimsonBrick, netherrack, fire);
            }
        }

        // Central Blood-Obsidian Knight Dais (centered at z = -4) + Nightmare Knight Altar
        buildSteppedDais(level, mut, ox, oy, oz - 4, clip, 9, 3, obsidian, crimsonBrick, redstone);
        placeAltar(level, mut, ox, oy + 4, oz - 4, clip, MythicSummonAltarBlock.GOD_NIGHTMARE_KNIGHT);

        // 6 Cathedral Guard Spawners & 4 Sculpted Gothic Reliquary Chest Shrines
        placeSpawnerCage(level, mut, ox - 32, oy + 1, oz - 22, clip, EntityType.WITHER_SKELETON, rand, crimsonBrick);
        placeSpawnerCage(level, mut, ox + 32, oy + 1, oz - 22, clip, EntityType.WITHER_SKELETON, rand, crimsonBrick);
        placeSpawnerCage(level, mut, ox - 32, oy + 1, oz + 28, clip, EntityType.SKELETON, rand, obsidian);
        placeSpawnerCage(level, mut, ox + 32, oy + 1, oz + 28, clip, EntityType.SKELETON, rand, obsidian);
        placeSpawnerCage(level, mut, ox - 36, oy + 1, oz + 4, clip, EntityType.VINDICATOR, rand, blackstone);
        placeSpawnerCage(level, mut, ox + 36, oy + 1, oz + 4, clip, EntityType.VINDICATOR, rand, blackstone);

        placeRelicChestShrine(level, mut, ox - 20, oy + 1, oz - 40, clip, 3, rand, obsidian, blackstone, crimsonBrick, redstone);
        placeRelicChestShrine(level, mut, ox + 20, oy + 1, oz - 40, clip, 3, rand, obsidian, blackstone, crimsonBrick, redstone);
        placeRelicChestShrine(level, mut, ox - 22, oy + 1, oz + 42, clip, 3, rand, obsidian, blackstone, crimsonBrick, redstone);
        placeRelicChestShrine(level, mut, ox + 22, oy + 1, oz + 42, clip, 3, rand, obsidian, blackstone, crimsonBrick, redstone);
    }
}

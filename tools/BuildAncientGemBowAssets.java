import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * Asset generator for the mythical crystal-encrusted recurve bow ("ancient_gem_bow")
 * upgraded with **Style A: Phoenix Feather-Flame Wings** (hidden in idle, igniting & unfurling on draw!):
 * - assets/abyssalrpg/textures/item/ancient_gem_bow.png (64x32 stylized pixel-art texture)
 * - assets/abyssalrpg/textures/item/ancient_gem_bow_glowmask.png (64x32 AutoGlowing emissive mask)
 * - assets/abyssalrpg/geo/item/ancient_gem_bow.geo.json (Blockbench / GeckoLib 1.12.0 model)
 * - assets/abyssalrpg/animations/item/ancient_gem_bow.animation.json (idle + pulling_0/1/2)
 * - assets/abyssalrpg/models/item/ancient_gem_bow.json (Minecraft standard display transforms)
 */
public final class BuildAncientGemBowAssets {
    private static final String ASSETS_ROOT = "D:\\cremod\\mod-rpg\\src\\main\\resources\\assets\\abyssalrpg";
    private static final String TEX_OUT     = ASSETS_ROOT + "\\textures\\item\\ancient_gem_bow.png";
    private static final String GLOW_OUT    = ASSETS_ROOT + "\\textures\\item\\ancient_gem_bow_glowmask.png";
    private static final String GEO_OUT     = ASSETS_ROOT + "\\geo\\item\\ancient_gem_bow.geo.json";
    private static final String ANIM_OUT    = ASSETS_ROOT + "\\animations\\item\\ancient_gem_bow.animation.json";
    private static final String MODEL_OUT   = ASSETS_ROOT + "\\models\\item\\ancient_gem_bow.json";

    // Exact Bow Color Palette
    private static final int BONE_HI   = 0xFEF08A;
    private static final int BONE_LT   = 0xFDE047;
    private static final int BONE_MD   = 0xEAB308;
    private static final int BONE_DK   = 0xCA8A04;
    private static final int BONE_SH   = 0x854D0E;

    private static final int CYAN_HI   = 0xE0F2FE;
    private static final int CYAN_LT   = 0x7DD3FC;
    private static final int CYAN_MD   = 0x38BDF8;
    private static final int CYAN_DK   = 0x0284C7;
    private static final int CYAN_SH   = 0x0369A1;

    private static final int CORAL_HI  = 0xFEE2E2;
    private static final int CORAL_LT  = 0xFCA5A5;
    private static final int CORAL_MD  = 0xF87171;
    private static final int CORAL_RD  = 0xEF4444;
    private static final int CORAL_DK  = 0xB91C1C;

    private static final int ORG_HI    = 0xFFEDD5;
    private static final int ORG_LT    = 0xFED7AA;
    private static final int ORG_MD    = 0xF97316;
    private static final int ORG_AM    = 0xF59E0B;
    private static final int ORG_DK    = 0xEA580C;

    private static final int TEAL_HI   = 0xCCFBF1;
    private static final int TEAL_LT   = 0x99F6E4;
    private static final int TEAL_MD   = 0x2DD4BF;
    private static final int TEAL_MN   = 0x14B8A6;
    private static final int TEAL_DK   = 0x0D9488;
    private static final int TEAL_SH   = 0x115E59;

    private static final int WOOD_SH   = 0x451A03;
    private static final int WOOD_DK   = 0x78350F;
    private static final int WOOD_MD   = 0x92400E;
    private static final int WOOD_LT   = 0xB45309;

    private static final int STR_HI    = 0xF8FAFC;
    private static final int STR_MD    = 0xE2E8F0;
    private static final int STR_DK    = 0xCBD5E1;
    private static final int SOCK_DK   = 0x3B2A36;
    private static final int SOCK_MD   = 0x523B4B;

    // Style A Phoenix Feather-Flame Palette
    private static final int FLAME_WH  = 0xFFFBEB;
    private static final int FLAME_YL  = 0xFDE047;
    private static final int FLAME_GD  = 0xFACC15;
    private static final int FLAME_AM  = 0xFB923C;
    private static final int FLAME_OR  = 0xF97316;
    private static final int FLAME_RD  = 0xEF4444;
    private static final int FLAME_CR  = 0xDC2626;
    private static final int FLAME_DK  = 0x991B1B;

    // Left Half (x = 0..31): Original 32x32 Bow Tiles
    private static final int[] UV_BONE        = {0,  0, 8, 8};
    private static final int[] UV_RUNE_PLAQUE = {8,  0, 8, 8};
    private static final int[] UV_CYAN_GEM    = {16, 0, 8, 8};
    private static final int[] UV_STRING_BONE = {24, 0, 8, 4};
    private static final int[] UV_SOCKET      = {24, 4, 8, 4};
    private static final int[] UV_CORAL_PLATE = {0,  8, 8, 8};
    private static final int[] UV_CORAL_CYAN  = {8,  8, 8, 8};
    private static final int[] UV_ORANGE      = {16, 8, 8, 8};
    private static final int[] UV_STRUT_STRIP = {24, 8, 8, 8};
    private static final int[] UV_TEAL_LIMB   = {0, 16, 8, 8};
    private static final int[] UV_TEAL_STRIPE = {8, 16, 8, 8};
    private static final int[] UV_DARK_WOOD   = {16,16, 8, 8};
    private static final int[] UV_GRIP_WRAP   = {24,16, 8, 8};
    private static final int[] UV_TEAL_TIP    = {0, 24, 8, 8};
    private static final int[] UV_ORANGE_TIP  = {8, 24, 8, 8};
    private static final int[] UV_BONE_TIP    = {16,24, 8, 8};
    private static final int[] UV_CORAL_NOTCH = {24,24, 8, 8};

    // Right Half (x = 32..63): Phoenix Feather-Flame & Solar Arrow Tiles (Emissive via Glowmask!)
    private static final int[] UV_FLAME_CORE    = {32,  0, 8, 8}; // White-hot -> Solar gold core
    private static final int[] UV_FLAME_FEATHER = {40,  0, 8, 8}; // Sculpted Phoenix Feather (gold -> orange -> crimson)
    private static final int[] UV_FLAME_ORANGE  = {48,  0, 8, 8}; // Blazing amber-orange mid plume
    private static final int[] UV_FLAME_CRIMSON = {56,  0, 8, 8}; // Fiery crimson outer feather tip
    private static final int[] UV_EMBER_SPARK   = {32,  8, 8, 8}; // Bright golden-orange ember cubes
    private static final int[] UV_ARROW_SHAFT   = {40,  8, 8, 8}; // Dark wood & gold-banded shaft
    private static final int[] UV_ARROW_FLETCH  = {48,  8, 8, 8}; // Phoenix feather fletching (gold-orange-teal)
    private static final int[] UV_ARROW_HEAD    = {56,  8, 8, 8}; // Blazing cyan-gold crystal arrowhead

    private record CubeDef(
            double ox, double oy, double oz,
            double sx, double sy, double sz,
            double px, double py, double pz,
            double rx, double ry, double rz,
            int[] uvAll,
            int[] uvNorth, int[] uvSouth, int[] uvEast, int[] uvWest, int[] uvUp, int[] uvDown
    ) {
        static CubeDef box(double ox, double oy, double oz, double sx, double sy, double sz, int[] uv) {
            return new CubeDef(ox, oy, oz, sx, sy, sz, 0, 0, 0, 0, 0, 0, uv, null, null, null, null, null, null);
        }

        static CubeDef rot(double ox, double oy, double oz, double sx, double sy, double sz,
                           double px, double py, double pz, double rx, double ry, double rz, int[] uv) {
            return new CubeDef(ox, oy, oz, sx, sy, sz, px, py, pz, rx, ry, rz, uv, null, null, null, null, null, null);
        }

        static CubeDef rotFaces(double ox, double oy, double oz, double sx, double sy, double sz,
                                double px, double py, double pz, double rx, double ry, double rz,
                                int[] uvSide, int[] uvFrontBack, int[] uvTopBot) {
            return new CubeDef(ox, oy, oz, sx, sy, sz, px, py, pz, rx, ry, rz,
                    uvSide, uvFrontBack, uvFrontBack, uvSide, uvSide, uvTopBot, uvTopBot);
        }
    }

    private record BoneDef(String name, String parent, double[] pivot, List<CubeDef> cubes) {}

    public static void main(String[] args) throws Exception {
        buildTextures64x32();
        buildGeoJson();
        buildAnimationJson();
        buildItemModelJson();
        System.out.println("Successfully generated Style A Phoenix Flame Wing ancient_gem_bow assets!");
    }

    private static void setPx(BufferedImage img, int x, int y, int argb) {
        if (x >= 0 && x < img.getWidth() && y >= 0 && y < img.getHeight()) {
            img.setRGB(x, y, argb);
        }
    }

    private static void blitOpaque(BufferedImage img, int ox, int oy, int[][] tile) {
        for (int r = 0; r < tile.length; r++) {
            for (int c = 0; c < tile[r].length; c++) {
                setPx(img, ox + c, oy + r, 0xFF000000 | (tile[r][c] & 0xFFFFFF));
            }
        }
    }

    private static void blitGlow(BufferedImage glow, int ox, int oy, int[][] tile, int alpha) {
        int a = (alpha & 0xFF) << 24;
        for (int r = 0; r < tile.length; r++) {
            for (int c = 0; c < tile[r].length; c++) {
                setPx(glow, ox + c, oy + r, a | (tile[r][c] & 0xFFFFFF));
            }
        }
    }

    private static void buildTextures64x32() throws Exception {
        BufferedImage img  = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        BufferedImage glow = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);

        // === LEFT HALF (x = 0..31): ORIGINAL BOW TEXTURE ===
        int[][] boneTile = {
            {BONE_HI, BONE_HI, BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_SH},
            {BONE_HI, BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_SH},
            {BONE_LT, BONE_LT, BONE_HI, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_DK},
            {BONE_LT, BONE_MD, BONE_LT, BONE_MD, BONE_DK, BONE_MD, BONE_DK, BONE_SH},
            {BONE_HI, BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_SH, BONE_SH},
            {BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_DK, BONE_SH},
            {BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_SH, BONE_SH, BONE_SH},
            {BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_SH, BONE_SH, BONE_SH, BONE_SH}
        };
        blitOpaque(img, 0, 0, boneTile);

        int[][] runeTile = {
            {BONE_HI, BONE_HI, BONE_HI, BONE_HI, BONE_HI, BONE_HI, BONE_LT, BONE_MD},
            {BONE_HI, BONE_LT, BONE_LT, BONE_LT, BONE_LT, BONE_LT, BONE_MD, BONE_DK},
            {BONE_HI, BONE_LT, BONE_DK, BONE_DK, BONE_DK, BONE_DK, BONE_LT, BONE_DK},
            {BONE_HI, BONE_LT, BONE_DK, BONE_HI, BONE_LT, BONE_DK, BONE_LT, BONE_DK},
            {BONE_HI, BONE_LT, BONE_DK, BONE_LT, BONE_SH, BONE_DK, BONE_LT, BONE_DK},
            {BONE_HI, BONE_LT, BONE_DK, BONE_DK, BONE_DK, BONE_DK, BONE_LT, BONE_DK},
            {BONE_LT, BONE_MD, BONE_LT, BONE_LT, BONE_LT, BONE_LT, BONE_MD, BONE_SH},
            {BONE_MD, BONE_DK, BONE_DK, BONE_DK, BONE_DK, BONE_DK, BONE_SH, BONE_SH}
        };
        blitOpaque(img, 8, 0, runeTile);

        int[][] gemTile = {
            {CYAN_HI, CYAN_HI, CYAN_LT, CYAN_LT, CYAN_MD, CYAN_MD, CYAN_DK, CYAN_SH},
            {CYAN_HI, CYAN_LT, CYAN_HI, CYAN_LT, CYAN_MD, CYAN_DK, CYAN_DK, CYAN_SH},
            {CYAN_LT, CYAN_LT, CYAN_LT, CYAN_MD, CYAN_LT, CYAN_MD, CYAN_DK, CYAN_SH},
            {CYAN_LT, CYAN_MD, CYAN_MD, CYAN_LT, CYAN_MD, CYAN_DK, CYAN_SH, CYAN_SH},
            {CYAN_MD, CYAN_MD, CYAN_LT, CYAN_MD, CYAN_DK, CYAN_DK, CYAN_SH, CYAN_SH},
            {CYAN_MD, CYAN_DK, CYAN_MD, CYAN_DK, CYAN_DK, CYAN_SH, CYAN_SH, CYAN_SH},
            {CYAN_DK, CYAN_DK, CYAN_DK, CYAN_DK, CYAN_SH, CYAN_SH, CYAN_SH, CYAN_SH},
            {CYAN_DK, CYAN_SH, CYAN_SH, CYAN_SH, CYAN_SH, CYAN_SH, CYAN_SH, CYAN_SH}
        };
        blitOpaque(img, 16, 0, gemTile);
        blitGlow(glow, 16, 0, gemTile, 210); // Subtle mystical cyan crystal glow even in idle!

        int[][] strTile = {
            {STR_HI, STR_HI, STR_HI, STR_MD, STR_MD, STR_MD, STR_DK, STR_DK},
            {STR_HI, STR_HI, STR_MD, STR_MD, STR_MD, STR_DK, STR_DK, STR_DK},
            {STR_HI, STR_MD, STR_MD, STR_DK, STR_DK, STR_DK, STR_DK, STR_MD},
            {STR_MD, STR_MD, STR_DK, STR_DK, STR_DK, STR_MD, STR_MD, STR_DK}
        };
        blitOpaque(img, 24, 0, strTile);

        int[][] sockTile = {
            {SOCK_MD, SOCK_MD, SOCK_DK, SOCK_DK, SOCK_DK, SOCK_DK, WOOD_SH, WOOD_SH},
            {SOCK_MD, SOCK_DK, SOCK_DK, SOCK_MD, SOCK_DK, WOOD_SH, WOOD_SH, SOCK_DK},
            {SOCK_DK, SOCK_DK, SOCK_MD, SOCK_DK, WOOD_SH, WOOD_SH, SOCK_DK, SOCK_DK},
            {WOOD_SH, SOCK_DK, SOCK_DK, WOOD_SH, WOOD_SH, SOCK_DK, SOCK_DK, WOOD_SH}
        };
        blitOpaque(img, 24, 4, sockTile);

        int[][] coralTile = {
            {CORAL_HI, CORAL_LT, CORAL_MD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK},
            {CORAL_LT, CORAL_MD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_HI, CORAL_HI, CORAL_HI, CORAL_LT, CORAL_MD, CORAL_RD, CORAL_DK, CORAL_DK},
            {CORAL_MD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_MD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_SH},
            {CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_SH, WOOD_SH}
        };
        blitOpaque(img, 0, 8, coralTile);

        int[][] coralCyanTile = {
            {CORAL_RD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK},
            {CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_RD, CYAN_HI,  CYAN_LT,  CYAN_MD,  CYAN_MD,  CYAN_DK,  CYAN_SH,  CORAL_DK},
            {CORAL_RD, CYAN_LT,  CYAN_MD,  CYAN_MD,  CYAN_DK,  CYAN_DK,  CYAN_SH,  CORAL_DK},
            {CORAL_RD, CYAN_LT,  CYAN_MD,  CYAN_DK,  CYAN_DK,  CYAN_SH,  CYAN_SH,  CORAL_DK},
            {CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_MD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_HI, CORAL_LT, CORAL_MD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK}
        };
        blitOpaque(img, 8, 8, coralCyanTile);
        // Subtle glow ONLY on the inner cyan energy channel (rows 2..4, cols 1..6)
        for (int r = 2; r <= 4; r++) {
            for (int c = 1; c <= 6; c++) {
                setPx(glow, 8 + c, 8 + r, 0xB0000000 | (coralCyanTile[r][c] & 0xFFFFFF));
            }
        }

        int[][] orgTile = {
            {ORG_HI, ORG_HI, ORG_LT, ORG_AM, ORG_MD, ORG_MD, ORG_DK, ORG_DK},
            {ORG_HI, ORG_LT, ORG_AM, ORG_MD, ORG_MD, ORG_DK, ORG_DK, ORG_DK},
            {ORG_LT, ORG_AM, ORG_AM, ORG_MD, ORG_MD, ORG_DK, ORG_DK, CORAL_DK},
            {ORG_LT, ORG_AM, ORG_MD, ORG_MD, ORG_DK, ORG_DK, ORG_DK, CORAL_DK},
            {ORG_AM, ORG_MD, ORG_MD, ORG_DK, ORG_DK, ORG_DK, CORAL_DK, CORAL_DK},
            {ORG_MD, ORG_MD, ORG_DK, ORG_DK, ORG_DK, CORAL_DK, CORAL_DK, CORAL_DK},
            {ORG_MD, ORG_DK, ORG_DK, ORG_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_DK},
            {ORG_DK, ORG_DK, ORG_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_DK, WOOD_SH}
        };
        blitOpaque(img, 16, 8, orgTile);

        int[][] strutTile = {
            {WOOD_SH, WOOD_DK, WOOD_DK, WOOD_MD, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH},
            {ORG_LT,  ORG_MD,  ORG_MD,  ORG_AM,  ORG_MD,  ORG_DK,  ORG_DK,  ORG_DK},
            {WOOD_SH, WOOD_DK, WOOD_MD, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {CORAL_LT,CORAL_RD,CORAL_RD,CORAL_MD,CORAL_RD,CORAL_DK,CORAL_DK,CORAL_DK},
            {WOOD_SH, WOOD_DK, WOOD_DK, WOOD_MD, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH},
            {ORG_LT,  ORG_MD,  ORG_AM,  ORG_MD,  ORG_DK,  ORG_DK,  ORG_DK,  ORG_DK},
            {WOOD_SH, WOOD_DK, WOOD_MD, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {CORAL_MD,CORAL_RD,CORAL_RD,CORAL_DK,CORAL_DK,CORAL_DK,WOOD_SH, WOOD_SH}
        };
        blitOpaque(img, 24, 8, strutTile);

        int[][] tealTile = {
            {TEAL_HI, TEAL_HI, TEAL_LT, TEAL_LT, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_SH},
            {TEAL_HI, TEAL_LT, TEAL_LT, TEAL_MD, TEAL_MN, TEAL_MN, TEAL_DK, TEAL_SH},
            {TEAL_LT, TEAL_LT, TEAL_MD, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH},
            {TEAL_LT, TEAL_MD, TEAL_MD, TEAL_MN, TEAL_MN, TEAL_DK, TEAL_SH, TEAL_SH},
            {TEAL_MD, TEAL_MD, TEAL_MN, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH},
            {TEAL_MD, TEAL_MN, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH},
            {TEAL_MN, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH, TEAL_SH},
            {TEAL_DK, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH, TEAL_SH, TEAL_SH}
        };
        blitOpaque(img, 0, 16, tealTile);

        int[][] tealStripeTile = {
            {TEAL_HI, TEAL_LT, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH},
            {TEAL_HI, TEAL_LT, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH},
            {CORAL_LT,CORAL_RD,CORAL_RD,CORAL_RD,CORAL_DK,CORAL_DK,CORAL_DK,CORAL_DK},
            {TEAL_HI, TEAL_LT, TEAL_MD, TEAL_MN, TEAL_MN, TEAL_DK, TEAL_SH, TEAL_SH},
            {TEAL_LT, TEAL_MD, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH},
            {ORG_LT,  ORG_MD,  ORG_MD,  ORG_DK,  ORG_DK,  CORAL_DK,CORAL_DK,CORAL_DK},
            {TEAL_LT, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH},
            {TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH, TEAL_SH}
        };
        blitOpaque(img, 8, 16, tealStripeTile);

        int[][] woodTile = {
            {WOOD_LT, WOOD_MD, WOOD_MD, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_DK, WOOD_SH},
            {WOOD_MD, WOOD_MD, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_DK, WOOD_DK, WOOD_SH},
            {WOOD_LT, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_DK, WOOD_MD, WOOD_DK, WOOD_SH},
            {WOOD_MD, WOOD_DK, WOOD_DK, WOOD_DK, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH},
            {WOOD_MD, WOOD_DK, WOOD_SH, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_LT, WOOD_MD, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_DK, WOOD_SH, WOOD_SH},
            {WOOD_MD, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH}
        };
        blitOpaque(img, 16, 16, woodTile);

        int[][] gripWrapTile = {
            {WOOD_SH, WOOD_SH, WOOD_DK, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_LT, ORG_MD,  ORG_AM,  ORG_MD,  WOOD_LT, WOOD_MD, WOOD_DK, WOOD_SH},
            {WOOD_SH, WOOD_SH, WOOD_DK, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_LT, ORG_MD,  ORG_AM,  ORG_MD,  WOOD_LT, WOOD_MD, WOOD_DK, WOOD_SH},
            {WOOD_SH, WOOD_SH, WOOD_DK, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_LT, ORG_MD,  ORG_AM,  ORG_MD,  WOOD_LT, WOOD_MD, WOOD_DK, WOOD_SH},
            {WOOD_SH, WOOD_SH, WOOD_DK, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_LT, ORG_MD,  ORG_AM,  ORG_MD,  WOOD_LT, WOOD_MD, WOOD_DK, WOOD_SH}
        };
        blitOpaque(img, 24, 16, gripWrapTile);

        int[][] tealTipTile = {
            {TEAL_HI, TEAL_HI, TEAL_HI, TEAL_LT, TEAL_LT, TEAL_MD, TEAL_MN, TEAL_DK},
            {TEAL_HI, TEAL_HI, TEAL_LT, TEAL_LT, TEAL_MD, TEAL_MD, TEAL_MN, TEAL_DK},
            {TEAL_HI, TEAL_LT, TEAL_LT, TEAL_MD, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_SH},
            {TEAL_LT, TEAL_LT, TEAL_MD, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH},
            {TEAL_LT, TEAL_MD, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH},
            {TEAL_MD, TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH},
            {TEAL_MD, TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH, TEAL_SH},
            {TEAL_MN, TEAL_DK, TEAL_DK, TEAL_SH, TEAL_SH, TEAL_SH, TEAL_SH, TEAL_SH}
        };
        blitOpaque(img, 0, 24, tealTipTile);

        int[][] orgTipTile = {
            {ORG_HI, ORG_LT, ORG_AM, ORG_MD, ORG_MD, ORG_DK, ORG_DK, WOOD_DK},
            {ORG_HI, ORG_LT, ORG_AM, ORG_MD, ORG_DK, ORG_DK, WOOD_DK, WOOD_SH},
            {ORG_LT, ORG_AM, ORG_MD, ORG_MD, ORG_DK, WOOD_DK, WOOD_SH, WOOD_SH},
            {ORG_AM, ORG_MD, ORG_MD, ORG_DK, ORG_DK, WOOD_DK, WOOD_SH, WOOD_SH},
            {ORG_MD, ORG_MD, ORG_DK, ORG_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {ORG_MD, ORG_DK, ORG_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH},
            {ORG_DK, ORG_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_DK,WOOD_DK,WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH}
        };
        blitOpaque(img, 8, 24, orgTipTile);

        int[][] boneTipTile = {
            {BONE_HI, BONE_HI, BONE_HI, BONE_HI, BONE_LT, BONE_LT, BONE_MD, BONE_DK},
            {BONE_HI, BONE_HI, BONE_HI, BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK},
            {BONE_HI, BONE_HI, BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_SH},
            {BONE_HI, BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_SH},
            {BONE_LT, BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_SH, BONE_SH},
            {BONE_LT, BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_SH, BONE_SH, BONE_SH},
            {BONE_MD, BONE_MD, BONE_DK, BONE_DK, BONE_SH, BONE_SH, BONE_SH, BONE_SH},
            {BONE_MD, BONE_DK, BONE_DK, BONE_SH, BONE_SH, BONE_SH, BONE_SH, BONE_SH}
        };
        blitOpaque(img, 16, 24, boneTipTile);

        int[][] coralNotchTile = {
            {CORAL_HI, CORAL_HI, CORAL_LT, CORAL_MD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK},
            {CORAL_LT, CORAL_MD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_MD, CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_RD, CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK},
            {CORAL_RD, CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_SH},
            {CORAL_RD, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_SH, WOOD_SH},
            {CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {CORAL_DK, CORAL_DK, CORAL_DK, CORAL_DK, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH}
        };
        blitOpaque(img, 24, 24, coralNotchTile);

        // === RIGHT HALF (x = 32..63): STYLE A PHOENIX FEATHER-FLAME WINGS & SOLAR ARROW ===
        // (32,0) White-Hot Solar Flame Core (100% full-bright emissive!)
        int[][] flameCoreTile = {
            {FLAME_WH, FLAME_WH, FLAME_WH, FLAME_WH, FLAME_YL, FLAME_YL, FLAME_GD, FLAME_AM},
            {FLAME_WH, FLAME_WH, FLAME_WH, FLAME_YL, FLAME_YL, FLAME_GD, FLAME_GD, FLAME_AM},
            {FLAME_WH, FLAME_WH, FLAME_YL, FLAME_YL, FLAME_GD, FLAME_GD, FLAME_AM, FLAME_OR},
            {FLAME_WH, FLAME_YL, FLAME_YL, FLAME_WH, FLAME_YL, FLAME_GD, FLAME_AM, FLAME_OR},
            {FLAME_YL, FLAME_YL, FLAME_GD, FLAME_YL, FLAME_GD, FLAME_AM, FLAME_OR, FLAME_OR},
            {FLAME_YL, FLAME_GD, FLAME_GD, FLAME_GD, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD},
            {FLAME_GD, FLAME_GD, FLAME_AM, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD},
            {FLAME_AM, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR}
        };
        blitOpaque(img, 32, 0, flameCoreTile);
        blitGlow(glow, 32, 0, flameCoreTile, 255);

        // (40,0) Sculpted Phoenix Feather Plume (golden quill spine + radiant orange barbs + crimson rim!)
        int[][] flameFeatherTile = {
            {FLAME_CR, FLAME_RD, FLAME_OR, FLAME_YL, FLAME_WH, FLAME_YL, FLAME_OR, FLAME_RD},
            {FLAME_RD, FLAME_OR, FLAME_AM, FLAME_WH, FLAME_WH, FLAME_YL, FLAME_AM, FLAME_OR},
            {FLAME_RD, FLAME_OR, FLAME_YL, FLAME_YL, FLAME_WH, FLAME_GD, FLAME_OR, FLAME_RD},
            {FLAME_CR, FLAME_RD, FLAME_OR, FLAME_YL, FLAME_YL, FLAME_AM, FLAME_OR, FLAME_CR},
            {FLAME_CR, FLAME_RD, FLAME_AM, FLAME_GD, FLAME_YL, FLAME_OR, FLAME_RD, FLAME_CR},
            {FLAME_DK, FLAME_CR, FLAME_OR, FLAME_AM, FLAME_GD, FLAME_OR, FLAME_RD, FLAME_DK},
            {FLAME_DK, FLAME_CR, FLAME_RD, FLAME_OR, FLAME_AM, FLAME_RD, FLAME_CR, FLAME_DK},
            {FLAME_DK, FLAME_DK, FLAME_CR, FLAME_RD, FLAME_OR, FLAME_CR, FLAME_DK, FLAME_DK}
        };
        blitOpaque(img, 40, 0, flameFeatherTile);
        blitGlow(glow, 40, 0, flameFeatherTile, 255);

        // (48,0) Blazing Sunburst Orange Mid Plume
        int[][] flameOrgTile = {
            {FLAME_YL, FLAME_GD, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR},
            {FLAME_YL, FLAME_AM, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_CR, FLAME_CR},
            {FLAME_GD, FLAME_AM, FLAME_OR, FLAME_YL, FLAME_OR, FLAME_RD, FLAME_CR, FLAME_DK},
            {FLAME_AM, FLAME_OR, FLAME_OR, FLAME_AM, FLAME_OR, FLAME_RD, FLAME_CR, FLAME_DK},
            {FLAME_AM, FLAME_OR, FLAME_RD, FLAME_OR, FLAME_RD, FLAME_CR, FLAME_DK, FLAME_DK},
            {FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK},
            {FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK},
            {FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK}
        };
        blitOpaque(img, 48, 0, flameOrgTile);
        blitGlow(glow, 48, 0, flameOrgTile, 245);

        // (56,0) Fiery Crimson Outer Feather Tip
        int[][] flameCrimTile = {
            {FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK},
            {FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK},
            {FLAME_RD, FLAME_RD, FLAME_OR, FLAME_RD, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK},
            {FLAME_RD, FLAME_CR, FLAME_RD, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK},
            {FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK},
            {FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK},
            {FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK},
            {FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK, FLAME_DK}
        };
        blitOpaque(img, 56, 0, flameCrimTile);
        blitGlow(glow, 56, 0, flameCrimTile, 235);

        // (32,8) Bright Golden-Orange Ember Sparks
        int[][] emberTile = {
            {FLAME_WH, FLAME_WH, FLAME_YL, FLAME_YL, FLAME_GD, FLAME_GD, FLAME_AM, FLAME_OR},
            {FLAME_WH, FLAME_YL, FLAME_YL, FLAME_GD, FLAME_GD, FLAME_AM, FLAME_OR, FLAME_OR},
            {FLAME_YL, FLAME_YL, FLAME_WH, FLAME_YL, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD},
            {FLAME_YL, FLAME_GD, FLAME_YL, FLAME_GD, FLAME_AM, FLAME_OR, FLAME_RD, FLAME_RD},
            {FLAME_GD, FLAME_GD, FLAME_AM, FLAME_AM, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR},
            {FLAME_GD, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR},
            {FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK},
            {FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK}
        };
        blitOpaque(img, 32, 8, emberTile);
        blitGlow(glow, 32, 8, emberTile, 255);

        // (40,8) Arrow Shaft (dark hardwood + pale-gold bands)
        int[][] shaftTile = {
            {WOOD_DK, WOOD_MD, WOOD_MD, BONE_MD, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH},
            {WOOD_DK, WOOD_MD, WOOD_LT, BONE_LT, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH},
            {WOOD_DK, WOOD_MD, WOOD_MD, BONE_MD, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH},
            {WOOD_SH, WOOD_DK, WOOD_MD, WOOD_LT, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_DK, WOOD_MD, WOOD_MD, BONE_MD, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH},
            {WOOD_DK, WOOD_MD, WOOD_LT, BONE_LT, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH},
            {WOOD_SH, WOOD_DK, WOOD_MD, WOOD_MD, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH},
            {WOOD_SH, WOOD_DK, WOOD_DK, WOOD_DK, WOOD_SH, WOOD_SH, WOOD_SH, WOOD_SH}
        };
        blitOpaque(img, 40, 8, shaftTile);

        // (48,8) Phoenix Arrow Fletching (fiery gold-orange feather vanes!)
        blitOpaque(img, 48, 8, flameFeatherTile);
        blitGlow(glow, 48, 8, flameFeatherTile, 220);

        // (56,8) Blazing Crystal Arrowhead (white-cyan core wreathed in solar flame!)
        int[][] headTile = {
            {FLAME_WH, CYAN_HI,  CYAN_LT,  CYAN_MD,  FLAME_YL, FLAME_OR, FLAME_RD, FLAME_CR},
            {CYAN_HI,  CYAN_HI,  CYAN_LT,  CYAN_MD,  CYAN_DK,  FLAME_YL, FLAME_OR, FLAME_RD},
            {CYAN_LT,  CYAN_HI,  FLAME_WH, CYAN_LT,  CYAN_MD,  FLAME_GD, FLAME_OR, FLAME_RD},
            {CYAN_LT,  CYAN_MD,  CYAN_LT,  CYAN_MD,  CYAN_DK,  FLAME_AM, FLAME_OR, FLAME_CR},
            {FLAME_YL, CYAN_MD,  CYAN_DK,  CYAN_DK,  FLAME_YL, FLAME_OR, FLAME_RD, FLAME_CR},
            {FLAME_OR, FLAME_YL, FLAME_AM, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_CR, FLAME_DK},
            {FLAME_RD, FLAME_OR, FLAME_OR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_DK, FLAME_DK},
            {FLAME_CR, FLAME_RD, FLAME_RD, FLAME_CR, FLAME_CR, FLAME_DK, FLAME_DK, FLAME_DK}
        };
        blitOpaque(img, 56, 8, headTile);
        blitGlow(glow, 56, 8, headTile, 255);

        File texFile = new File(TEX_OUT);
        texFile.getParentFile().mkdirs();
        ImageIO.write(img, "png", texFile);
        ImageIO.write(glow, "png", new File(GLOW_OUT));
        System.out.println("Wrote 64x32 texture & glowmask: " + TEX_OUT + " + " + GLOW_OUT);
    }

    private static void buildGeoJson() throws Exception {
        List<BoneDef> bones = new ArrayList<>();

        // 1. ROOT bone (pivot [0.0, 8.0, 0.0], rotation [0, 0, 0])
        bones.add(new BoneDef("root", null, new double[]{0.0, 8.0, 0.0}, List.of()));

        // 2. GRIP (Handle & Central Guard: Y = 4.0 to 12.0)
        List<CubeDef> gripCubes = new ArrayList<>();
        gripCubes.add(CubeDef.box(-0.75, 4.4, 3.2, 1.50, 7.2, 1.25, UV_GRIP_WRAP));
        for (double by = 5.0; by <= 11.0; by += 1.2) {
            gripCubes.add(CubeDef.box(-0.85, by - 0.18, 3.12, 1.70, 0.36, 1.40, UV_DARK_WOOD));
        }

        // Curved tan / pale-gold crescent horn bone arch
        gripCubes.add(CubeDef.box(-0.95, 6.6, 4.5, 1.90, 2.8, 2.1, UV_BONE));
        gripCubes.add(CubeDef.rot(-0.92, 9.0, 4.2, 1.84, 2.5, 2.0, 0.0, 10.25, 5.2, +22.0, 0.0, 0.0, UV_BONE));
        gripCubes.add(CubeDef.rot(-0.92, 4.5, 4.2, 1.84, 2.5, 2.0, 0.0, 5.75, 5.2, -22.0, 0.0, 0.0, UV_BONE));
        gripCubes.add(CubeDef.rot(-0.82, 11.1, 2.6, 1.64, 1.8, 2.8, 0.0, 12.00, 4.0, +38.0, 0.0, 0.0, UV_BONE_TIP));
        gripCubes.add(CubeDef.rot(-0.62, 12.0, 1.0, 1.24, 1.15, 2.2, 0.0, 12.55, 2.1, +26.0, 0.0, 0.0, UV_BONE_TIP));
        gripCubes.add(CubeDef.rot(-0.82, 3.1, 2.6, 1.64, 1.8, 2.8, 0.0, 4.00, 4.0, -38.0, 0.0, 0.0, UV_BONE_TIP));
        gripCubes.add(CubeDef.rot(-0.62, 2.85, 1.0, 1.24, 1.15, 2.2, 0.0, 3.45, 2.1, -26.0, 0.0, 0.0, UV_BONE_TIP));
        gripCubes.add(CubeDef.box(-1.10, 9.6, 3.4, 0.55, 0.55, 1.4, UV_BONE_TIP));

        // 4 Protruding Faceted Cyan/Azure Gemstone Crystals
        double[][] gems = {
            {11.05, 5.45, +28.0},
            { 9.05, 6.25,  +8.0},
            { 6.95, 6.25,  -8.0},
            { 4.95, 5.45, -28.0}
        };
        for (double[] gm : gems) {
            double gy = gm[0], gz = gm[1], gp = gm[2];
            gripCubes.add(CubeDef.rot(-1.75, gy - 0.62, gz - 0.72, 3.50, 1.24, 1.44,
                    0.0, gy, gz, gp, 0.0, 0.0, UV_CYAN_GEM));
            gripCubes.add(CubeDef.rot(-2.05, gy - 0.42, gz - 0.46, 4.10, 0.84, 0.92,
                    0.0, gy, gz, gp, 0.0, 0.0, UV_CYAN_GEM));
            gripCubes.add(CubeDef.rot(-1.35, gy - 0.48, gz + 0.15, 2.70, 0.96, 0.90,
                    0.0, gy, gz + 0.35, gp, 0.0, 0.0, UV_CYAN_GEM));
        }

        // Square / Diamond Ancient Relief Runic Plaque on left-front face
        gripCubes.add(CubeDef.rot(-1.35, 6.65, 6.55, 1.30, 2.70, 2.70,
                -0.70, 8.00, 7.90, 45.0, 0.0, 0.0, UV_RUNE_PLAQUE));
        gripCubes.add(CubeDef.rot(-1.15, 6.95, 6.35, 1.70, 2.10, 2.10,
                -0.30, 8.00, 7.40, 45.0, 0.0, 0.0, UV_BONE));

        bones.add(new BoneDef("grip", "root", new double[]{0.0, 8.0, 0.0}, gripCubes));

        // 3. UPPER_LIMB + Style A Phoenix Feather-Flame Wing (`upper_flame_wing`, hidden in idle!)
        bones.add(new BoneDef("upper_limb", "root", new double[]{0.0, 12.0, 4.4}, buildLimbCubes(true)));
        bones.add(new BoneDef("upper_flame_wing", "upper_limb", new double[]{0.0, 16.5, 6.5}, buildPhoenixFlameWingCubes(true)));

        // 4. LOWER_LIMB + Style A Phoenix Feather-Flame Wing (`lower_flame_wing`, hidden in idle!)
        bones.add(new BoneDef("lower_limb", "root", new double[]{0.0, 4.0, 4.4}, buildLimbCubes(false)));
        bones.add(new BoneDef("lower_flame_wing", "lower_limb", new double[]{0.0, -0.5, 6.5}, buildPhoenixFlameWingCubes(false)));

        // 5. BOWSTRING (articulated upper/lower halves tracking flexed tips)
        bones.add(new BoneDef("bowstring", "root", new double[]{0.0, 8.0, -0.5}, List.of()));
        bones.add(new BoneDef("bowstring_upper", "bowstring", new double[]{0.0, 24.5, -0.5}, List.of(
                CubeDef.box(-0.28, 8.0, -0.78, 0.56, 16.5, 0.56, UV_STRING_BONE)
        )));
        bones.add(new BoneDef("bowstring_lower", "bowstring", new double[]{0.0, -8.5, -0.5}, List.of(
                CubeDef.box(-0.28, -8.5, -0.78, 0.56, 16.5, 0.56, UV_STRING_BONE)
        )));

        // 6. ARROW_NOCKED (blazing phoenix crystal arrow shown ONLY while drawing the bow!)
        List<CubeDef> arrowCubes = new ArrayList<>();
        // Arrow nock positioned at Z = -0.5 in rest (translated back along Z to -10.0 as bow is drawn!)
        // Shaft runs from Z = -0.5 forward to Z = +19.5 (length 20px), resting on arrow shelf X = -0.55, Y = 8.4
        arrowCubes.add(CubeDef.box(-0.80, 8.15, -0.50, 0.50, 0.50, 19.50, UV_ARROW_SHAFT));
        // Phoenix feather fletching at tail
        arrowCubes.add(CubeDef.box(-0.63, 7.65, 0.20, 0.16, 1.50, 2.80, UV_ARROW_FLETCH));
        arrowCubes.add(CubeDef.box(-1.30, 8.32, 0.20, 1.50, 0.16, 2.80, UV_ARROW_FLETCH));
        // Faceted glowing crystal-flame arrowhead + fiery licking plume
        arrowCubes.add(CubeDef.rot(-0.98, 7.98, 18.80, 0.86, 0.86, 2.40, -0.55, 8.41, 20.0, 0.0, 0.0, 45.0, UV_ARROW_HEAD));
        arrowCubes.add(CubeDef.rot(-1.12, 7.90, 17.60, 1.14, 1.35, 2.30, -0.55, 8.58, 18.75, 16.0, 12.0, 14.0, UV_FLAME_CORE));
        arrowCubes.add(CubeDef.rot(-1.02, 8.45, 16.40, 0.94, 1.65, 2.40, -0.55, 9.28, 17.60, -24.0, -14.0, 8.0, UV_FLAME_ORANGE));
        arrowCubes.add(CubeDef.rot(-0.90, 9.05, 15.30, 0.70, 1.45, 2.00, -0.55, 9.78, 16.30, -32.0, 14.0, -10.0, UV_FLAME_CRIMSON));
        bones.add(new BoneDef("arrow_nocked", "root", new double[]{-0.55, 8.40, -0.50}, arrowCubes));

        // Serialize Blockbench / GeckoLib 1.12.0 JSON (`64x32`)
        StringBuilder sb = new StringBuilder(65536);
        sb.append("{\n");
        sb.append("  \"format_version\": \"1.12.0\",\n");
        sb.append("  \"minecraft:geometry\": [\n");
        sb.append("    {\n");
        sb.append("      \"description\": {\n");
        sb.append("        \"identifier\": \"geometry.ancient_gem_bow\",\n");
        sb.append("        \"texture_width\": 64,\n");
        sb.append("        \"texture_height\": 32,\n");
        sb.append("        \"visible_bounds_width\": 3.6,\n");
        sb.append("        \"visible_bounds_height\": 4.8,\n");
        sb.append("        \"visible_bounds_offset\": [0.0, 0.5, 0.0]\n");
        sb.append("      },\n");
        sb.append("      \"bones\": [\n");
        for (int b = 0; b < bones.size(); b++) {
            BoneDef bone = bones.get(b);
            sb.append("        {\n");
            sb.append("          \"name\": \"").append(bone.name).append("\",\n");
            if (bone.parent != null) {
                sb.append("          \"parent\": \"").append(bone.parent).append("\",\n");
            }
            sb.append(String.format(Locale.ROOT, "          \"pivot\": [%.3f, %.3f, %.3f],\n",
                    bone.pivot[0], bone.pivot[1], bone.pivot[2]));
            if (bone.cubes.isEmpty()) {
                sb.append("          \"cubes\": []\n");
            } else {
                sb.append("          \"cubes\": [\n");
                for (int c = 0; c < bone.cubes.size(); c++) {
                    CubeDef cu = bone.cubes.get(c);
                    sb.append("            {");
                    sb.append(String.format(Locale.ROOT, "\"origin\": [%.3f, %.3f, %.3f], \"size\": [%.3f, %.3f, %.3f]",
                            cu.ox, cu.oy, cu.oz, cu.sx, cu.sy, cu.sz));
                    if (Math.abs(cu.rx) > 1e-4 || Math.abs(cu.ry) > 1e-4 || Math.abs(cu.rz) > 1e-4) {
                        sb.append(String.format(Locale.ROOT, ", \"pivot\": [%.3f, %.3f, %.3f], \"rotation\": [%.2f, %.2f, %.2f]",
                                cu.px, cu.py, cu.pz, cu.rx, cu.ry, cu.rz));
                    }
                    sb.append(", \"uv\": {");
                    appendFaceUv(sb, "north", cu.uvNorth != null ? cu.uvNorth : cu.uvAll, false);
                    appendFaceUv(sb, "south", cu.uvSouth != null ? cu.uvSouth : cu.uvAll, true);
                    appendFaceUv(sb, "east",  cu.uvEast  != null ? cu.uvEast  : cu.uvAll, true);
                    appendFaceUv(sb, "west",  cu.uvWest  != null ? cu.uvWest  : cu.uvAll, true);
                    appendFaceUv(sb, "up",    cu.uvUp    != null ? cu.uvUp    : cu.uvAll, true);
                    appendFaceUv(sb, "down",  cu.uvDown  != null ? cu.uvDown  : cu.uvAll, true);
                    sb.append("}}");
                    if (c + 1 < bone.cubes.size()) sb.append(",");
                    sb.append("\n");
                }
                sb.append("          ]\n");
            }
            sb.append("        }").append(b + 1 < bones.size() ? ",\n" : "\n");
        }
        sb.append("      ]\n");
        sb.append("    }\n");
        sb.append("  ]\n");
        sb.append("}\n");

        Path outPath = Path.of(GEO_OUT);
        Files.createDirectories(outPath.getParent());
        Files.writeString(outPath, sb.toString(), StandardCharsets.UTF_8);
        System.out.println("Wrote Blockbench geo: " + GEO_OUT + " (" + bones.size() + " bones)");
    }

    private static List<CubeDef> buildLimbCubes(boolean upper) {
        List<CubeDef> out = new ArrayList<>();
        double s = upper ? 1.0 : -1.0;
        double asymZ = upper ? 0.0 : 0.20;

        addMirrored(out, upper, -0.78, 11.7, 5.2, 1.56, 3.3, 1.50, 0.0, 13.35, 5.95, -38.0, UV_DARK_WOOD);
        addMirrored(out, upper, -0.32, 12.0, 2.45, 0.64, 7.9, 0.64, 0.0, 15.95, 2.77, -13.0, UV_STRUT_STRIP);
        addMirrored(out, upper, -0.32, 12.4, 2.05, 0.64, 12.1, 0.64, 0.0, 18.45, 2.37, +24.0, UV_STRUT_STRIP);

        addMirroredFaces(out, upper, -1.25, 13.2, 5.4 + asymZ, 2.50, 6.4, 2.20,
                0.0, 16.4, 6.50 + asymZ, +34.0, UV_CORAL_CYAN, UV_CORAL_PLATE, UV_ORANGE);

        addMirrored(out, upper, -1.18, 12.6, 6.9 + asymZ, 2.36, 1.20, 1.25, 0.0, 13.20, 7.52 + asymZ, +34.0, UV_CORAL_NOTCH);
        addMirrored(out, upper, -1.18, 13.8, 6.1 + asymZ, 2.36, 1.05, 1.15, 0.0, 14.32, 6.68 + asymZ, +34.0, UV_CORAL_NOTCH);
        addMirrored(out, upper, -1.18, 15.0, 5.3 + asymZ, 2.36, 1.00, 1.05, 0.0, 15.50, 5.82 + asymZ, +34.0, UV_CORAL_NOTCH);

        addMirrored(out, upper, -1.10, 13.9, 7.2 + asymZ, 2.20, 2.35, 1.45, 0.0, 15.08, 7.92 + asymZ, +34.0, UV_ORANGE);
        addMirrored(out, upper, -1.02, 15.6, 6.1 + asymZ, 2.04, 2.15, 1.35, 0.0, 16.68, 6.78 + asymZ, +34.0, UV_ORANGE);
        addMirrored(out, upper, -1.32, 14.4, 6.1 + asymZ, 2.64, 3.20, 0.44, 0.0, 16.00, 6.32 + asymZ, +34.0, UV_STRING_BONE);

        addMirrored(out, upper, -0.96, 17.0, 5.1 + asymZ, 1.92, 2.10, 1.30, 0.0, 18.05, 5.75 + asymZ, +35.0, UV_TEAL_LIMB);
        addMirrored(out, upper, -0.88, 18.4, 4.1 + asymZ, 1.76, 2.25, 1.20, 0.0, 19.52, 4.70 + asymZ, +36.0, UV_TEAL_STRIPE);
        addMirrored(out, upper, -0.78, 19.9, 3.0 + asymZ, 1.56, 2.40, 1.10, 0.0, 21.10, 3.55 + asymZ, +37.0, UV_TEAL_LIMB);
        addMirrored(out, upper, -0.66, 21.4, 1.9 + asymZ, 1.32, 2.55, 0.96, 0.0, 22.68, 2.38 + asymZ, +38.0, UV_TEAL_LIMB);

        addMirrored(out, upper, -0.52, 17.8, 1.65, 1.04, 7.6, 0.94, 0.0, 21.6, 2.12, +36.0, UV_STRING_BONE);

        double nockY = upper ? 24.5 : -8.5;
        out.add(CubeDef.box(-0.78, nockY - 0.65, -1.18, 1.56, 1.30, 1.36, UV_SOCKET));
        out.add(CubeDef.rot(-0.62, upper ? 23.3 : -8.5, -0.35, 1.24, 1.25, 1.10,
                0.0, upper ? 23.9 : -7.9, 0.20, s * +36.0, 0.0, 0.0, UV_STRING_BONE));
        addMirrored(out, upper, -0.68, 24.1, -1.20, 1.36, 1.85, 1.65, 0.0, 25.02, -0.38, -22.0, UV_TEAL_TIP);
        addMirrored(out, upper, -0.52, 25.0, +0.10, 1.04, 1.15, 2.35, 0.0, 25.58, +1.28, -14.0, UV_TEAL_TIP);
        addMirrored(out, upper, -0.46, 25.2, +0.90, 0.92, 0.85, 1.40, 0.0, 25.62, +1.60, -10.0, UV_ORANGE_TIP);
        addMirrored(out, upper, -0.32, 22.8, -1.75, 0.64, 2.30, 0.82, 0.0, 23.95, -1.34, +42.0, UV_TEAL_LIMB);

        return out;
    }

    /**
     * Style A — **Phoenix Feather-Flame Wings**:
     * Layered sculpted voxel fire feathers sweeping smoothly along the ENTIRE outer curve
     * from the coral mid-limb guard (`u = 0.0`, Y = 13.6) all the way past the recurve tip (`u = 1.0`, Y = 25.3 -> 32.0)!
     */
    private static List<CubeDef> buildPhoenixFlameWingCubes(boolean upper) {
        List<CubeDef> out = new ArrayList<>();
        int steps = 9;
        for (int i = 0; i <= steps; i++) {
            double u = i / (double) steps;
            // Exact outer-edge spine curve matching the user's red-drawn sweep!
            double yUp = 13.6 + u * 11.7;
            double zOut = 8.3 * (1.0 - u) + 0.5 * u + Math.sin(u * Math.PI) * 1.15;
            double ny = 0.45 + 0.55 * u;
            double nz = 0.95 - 0.55 * u;
            double env = 0.74 + 0.62 * Math.sin(u * Math.PI * 0.85) + 0.52 * Math.pow(u, 2.1);

            // Layer 1: Bright white-hot / solar-gold inner feather base hugging the bow spine
            double c1Y = yUp + ny * 0.72, c1Z = zOut + nz * 0.72;
            double w1 = 1.10, h1 = 2.15 * env, d1 = 1.25 * env;
            addMirrored3D(out, upper, -w1 * 0.5, c1Y - h1 * 0.5, c1Z - d1 * 0.5, w1, h1, d1,
                    0.0, c1Y, c1Z, 38.0 - 18.0 * u, 0.0, 0.0, UV_FLAME_CORE);

            // Layer 2: Sweeping sculpted golden-orange Phoenix Feather Plume fanning along the red curve!
            double fLen = (3.3 + 2.5 * u) * env;
            double c2Y = yUp + ny * (1.75 + 0.95 * u), c2Z = zOut + nz * (1.65 + 0.45 * u);
            double w2 = 0.84, d2 = 1.38;
            double yaw2 = (i % 2 == 0 ? 12.0 : -12.0);
            addMirrored3D(out, upper, -w2 * 0.5, c2Y - fLen * 0.5, c2Z - d2 * 0.5, w2, fLen, d2,
                    0.0, c2Y, c2Z, 44.0 - 22.0 * u, yaw2, 0.0,
                    (i % 2 == 0) ? UV_FLAME_FEATHER : UV_FLAME_ORANGE);

            // Layer 3: Outer sweeping fiery orange-crimson wing feather extending out into graceful feathered points!
            double c3X = (i % 2 == 0 ? 0.36 : -0.36);
            double c3Y = yUp + ny * (3.05 + 1.35 * u), c3Z = zOut + nz * (2.40 + 0.35 * u);
            double w3 = 0.62, h3 = fLen * 1.12, d3 = 0.96;
            addMirrored3D(out, upper, c3X - w3 * 0.5, c3Y - h3 * 0.5, c3Z - d3 * 0.5, w3, h3, d3,
                    c3X, c3Y, c3Z, 48.0 - 20.0 * u, -yaw2 * 1.4, (i % 2 == 0 ? 10.0 : -10.0),
                    (i % 3 == 0) ? UV_FLAME_ORANGE : UV_FLAME_CRIMSON);

            // Layer 4: Outer crimson feathered tips + trailing glowing embers!
            if (i >= 2) {
                double c4Y = yUp + ny * (4.25 + 1.75 * u), c4Z = zOut + nz * (3.05 + 0.15 * u);
                double w4 = 0.44, h4 = fLen * 0.80, d4 = 0.66;
                addMirrored3D(out, upper, -w4 * 0.5, c4Y - h4 * 0.5, c4Z - d4 * 0.5, w4, h4, d4,
                        0.0, c4Y, c4Z, 50.0 - 24.0 * u, 0.0, 0.0, UV_FLAME_CRIMSON);
            }
            if (i % 2 == 1) {
                double ex = (i % 4 == 1 ? 1.15 : -1.15);
                double ey = yUp + ny * (5.2 + 1.8 * u), ez = zOut + nz * (3.5 + 0.2 * u);
                addMirrored3D(out, upper, ex - 0.22, ey - 0.22, ez - 0.22, 0.44, 0.44, 0.44,
                        ex, ey, ez, 24.0, 32.0, 18.0, UV_EMBER_SPARK);
            }
        }

        // Towering Phoenix Wingtip Crest erupting past the upper & lower recurve tips!
        double tipY = 25.3, tipZ = 0.5;
        addMirrored3D(out, upper, -0.70, tipY + 0.3, tipZ - 0.85, 1.40, 4.2, 1.40,
                0.0, tipY + 2.4, tipZ - 0.15, 14.0, 18.0, 8.0, UV_FLAME_CORE);
        addMirrored3D(out, upper, -0.54, tipY + 2.4, tipZ - 1.15, 1.08, 4.6, 1.08,
                0.0, tipY + 4.7, tipZ - 0.61, 18.0, -16.0, -8.0, UV_FLAME_FEATHER);
        addMirrored3D(out, upper, -0.36, tipY + 5.1, tipZ - 1.45, 0.72, 3.6, 0.72,
                0.0, tipY + 6.9, tipZ - 1.09, 22.0, 24.0, 10.0, UV_FLAME_CRIMSON);

        return out;
    }

    private static void addMirrored(List<CubeDef> out, boolean upper,
                                    double ox, double oy, double oz, double sx, double sy, double sz,
                                    double px, double py, double pz, double rxDeg, int[] uv) {
        addMirrored3D(out, upper, ox, oy, oz, sx, sy, sz, px, py, pz, rxDeg, 0.0, 0.0, uv);
    }

    private static void addMirrored3D(List<CubeDef> out, boolean upper,
                                      double ox, double oy, double oz, double sx, double sy, double sz,
                                      double px, double py, double pz, double rxDeg, double ryDeg, double rzDeg, int[] uv) {
        if (upper) {
            out.add(CubeDef.rot(ox, oy, oz, sx, sy, sz, px, py, pz, rxDeg, ryDeg, rzDeg, uv));
        } else {
            double mOy = 16.0 - (oy + sy);
            double mPy = 16.0 - py;
            out.add(CubeDef.rot(ox, mOy, oz, sx, sy, sz, px, mPy, pz, -rxDeg, ryDeg, -rzDeg, uv));
        }
    }

    private static void addMirroredFaces(List<CubeDef> out, boolean upper,
                                         double ox, double oy, double oz, double sx, double sy, double sz,
                                         double px, double py, double pz, double rxDeg,
                                         int[] uvSide, int[] uvFrontBack, int[] uvTopBot) {
        if (upper) {
            out.add(CubeDef.rotFaces(ox, oy, oz, sx, sy, sz, px, py, pz, rxDeg, 0.0, 0.0, uvSide, uvFrontBack, uvTopBot));
        } else {
            double mOy = 16.0 - (oy + sy);
            double mPy = 16.0 - py;
            out.add(CubeDef.rotFaces(ox, mOy, oz, sx, sy, sz, px, mPy, pz, -rxDeg, 0.0, 0.0, uvSide, uvFrontBack, uvTopBot));
        }
    }

    private static void appendFaceUv(StringBuilder sb, String face, int[] uv, boolean comma) {
        if (comma) sb.append(", ");
        sb.append("\"").append(face).append("\": {\"uv\": [").append(uv[0]).append(", ").append(uv[1])
          .append("], \"uv_size\": [").append(uv[2]).append(", ").append(uv[3]).append("]}");
    }

    private static void buildAnimationJson() throws Exception {
        String[] names = {"idle", "pulling_0", "pulling_1", "pulling_2"};
        double[] limbPitch = {0.0, 4.0, 9.0, 14.0};
        double[] stringCenterZ = {-0.5, -2.5, -6.0, -10.0};
        // Flame wings & flaming arrow are 100% hidden (scale 0) in idle, then ignite & unfurl on draw!
        double[] flameScale = {0.0, 0.58, 0.86, 1.08};
        double[] arrowScale = {0.0, 1.00, 1.00, 1.00};

        StringBuilder sb = new StringBuilder(6144);
        sb.append("{\n");
        sb.append("  \"format_version\": \"1.8.0\",\n");
        sb.append("  \"animations\": {\n");

        for (int i = 0; i < names.length; i++) {
            double deg = limbPitch[i];
            double rad = Math.toRadians(deg);
            double c = Math.cos(rad), s = Math.sin(rad);

            double uRelY = +12.5, uRelZ = -4.9;
            double uNewY = 12.0 + (uRelY * c + uRelZ * s);
            double uNewZ = 4.4 + (-uRelY * s + uRelZ * c);
            double uPosY = uNewY - 24.5;
            double uPosZ = uNewZ - (-0.5);

            double lNewY = 16.0 - uNewY;
            double lPosY = lNewY - (-8.5);
            double lPosZ = uNewZ - (-0.5);

            double dyU = 8.0 - uNewY;
            double dzU = stringCenterZ[i] - uNewZ;
            double lenU = Math.sqrt(dyU * dyU + dzU * dzU);
            double scaleU = lenU / 16.5;
            double strPitchU = Math.toDegrees(Math.atan2(-dzU, -dyU));
            double arrowZ = stringCenterZ[i] - (-0.5);

            sb.append("    \"animation.ancient_gem_bow.").append(names[i]).append("\": {\n");
            sb.append("      \"loop\": true,\n");
            sb.append("      \"bones\": {\n");
            sb.append(String.format(Locale.ROOT, "        \"upper_limb\": { \"rotation\": [%.2f, 0.0, 0.0] },\n", deg));
            sb.append(String.format(Locale.ROOT, "        \"lower_limb\": { \"rotation\": [%.2f, 0.0, 0.0] },\n", -deg));
            sb.append(String.format(Locale.ROOT, "        \"upper_flame_wing\": { \"scale\": [%.2f, %.2f, %.2f] },\n",
                    flameScale[i], flameScale[i], flameScale[i]));
            sb.append(String.format(Locale.ROOT, "        \"lower_flame_wing\": { \"scale\": [%.2f, %.2f, %.2f] },\n",
                    flameScale[i], flameScale[i], flameScale[i]));
            sb.append(String.format(Locale.ROOT, "        \"bowstring_upper\": { \"position\": [0.0, %.3f, %.3f], \"rotation\": [%.2f, 0.0, 0.0], \"scale\": [1.0, %.4f, 1.0] },\n",
                    uPosY, uPosZ, -strPitchU, scaleU));
            sb.append(String.format(Locale.ROOT, "        \"bowstring_lower\": { \"position\": [0.0, %.3f, %.3f], \"rotation\": [%.2f, 0.0, 0.0], \"scale\": [1.0, %.4f, 1.0] },\n",
                    lPosY, lPosZ, +strPitchU, scaleU));
            sb.append(String.format(Locale.ROOT, "        \"arrow_nocked\": { \"position\": [0.0, 0.0, %.3f], \"scale\": [%.2f, %.2f, %.2f] }\n",
                    arrowZ, arrowScale[i], arrowScale[i], arrowScale[i]));
            sb.append("      }\n");
            sb.append("    }").append(i + 1 < names.length ? ",\n" : "\n");
        }

        sb.append("  }\n");
        sb.append("}\n");

        Path outPath = Path.of(ANIM_OUT);
        Files.createDirectories(outPath.getParent());
        Files.writeString(outPath, sb.toString(), StandardCharsets.UTF_8);
        System.out.println("Wrote animation JSON: " + ANIM_OUT);
    }

    private static void buildItemModelJson() throws Exception {
        String json = """
                {
                  "parent": "builtin/entity",
                  "gui_light": "front",
                  "textures": {
                    "particle": "abyssalrpg:item/ancient_gem_bow"
                  },
                  "display": {
                    "thirdperson_righthand": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1, 1, 1]
                    },
                    "thirdperson_lefthand": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1, 1, 1]
                    },
                    "firstperson_righthand": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1, 1, 1]
                    },
                    "firstperson_lefthand": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1, 1, 1]
                    },
                    "gui": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1, 1, 1]
                    },
                    "fixed": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1, 1, 1]
                    },
                    "ground": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1, 1, 1]
                    }
                  }
                }
                """;
        Path outPath = Path.of(MODEL_OUT);
        Files.createDirectories(outPath.getParent());
        Files.writeString(outPath, json, StandardCharsets.UTF_8);
        System.out.println("Wrote item model JSON: " + MODEL_OUT);
    }
}

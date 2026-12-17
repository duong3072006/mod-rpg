import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Generates all 3D Bedrock Geo models, 512x512 textures, emissive glowmasks,
 * GeckoLib animation JSONs, and item models/textures for:
 *  - Wezaemon the Tombguard (`wezaemon_boss.geo.json`)
 *  - Kirin Form 1: Mechanical Warhorse (`kirin_steed.geo.json`)
 *  - Kirin Form 2A: Centaur Fusion (`kirin_centaur.geo.json`)
 *  - Kirin Form 2B: Bipedal Mecha with Wezaemon seated inside (`kirin_mecha.geo.json`)
 *  - Legendary Nodachi `mumei`, `kirin_core`, `tombguard_incense`, and `wezaemon_spawn_egg`
 */
public class BuildWezaemonKirinAssets {
    static final Path ASSETS = Path.of("D:\\cremod\\mod-rpg\\src\\main\\resources\\assets\\abyssalrpg");

    // 512x512 atlas tiles (8x8 grid of 64x64 tiles, padded to 56x56 inside each cell)
    static final int T_WHITE_ARMOR      = 0;  // Ceramic off-white armor with subtle anime panel shading
    static final int T_WHITE_SHADE      = 1;  // Cool pearl-grey beveled armor & undersides
    static final int T_BLACK_FRAME      = 2;  // Dark charcoal cybernetic undersuit & frame
    static final int T_GUNMETAL         = 3;  // Dark steel actuators & mechanical pins
    static final int T_SPRING_STEEL     = 4;  // Crisp helical metallic spiral/spring lower-leg coils
    static final int T_CRIMSON_WRAP     = 5;  // Detailed crimson-red cloth wraps (#B2333A)
    static final int T_MINT_RIBBON      = 6;  // Fluttering mint-cyan Kabuto ribbon (#88D9C8)
    static final int T_CYAN_GLOW        = 7;  // Emissive cyan-blue eyes, cores & optic slits (#74F5FF)
    static final int T_CABLE_DARK       = 8;  // Exposed black-and-cyan ribbed energy cables (Kirin)
    static final int T_BLADE_STEEL      = 9;  // Polished steel (Kirin mecha blade)
    static final int T_BLADE_EDGE       = 10; // Razor-sharp luminous silver-cyan blade hamon edge
    static final int T_CANNON_GLOW      = 11; // Laser cannon emitter glow (#42F5FF)
    static final int T_VIOLET_GLOW      = 12; // Violet-cyan plasma aura trim
    static final int T_GOLD_TRIM        = 13; // Subtle divine-era gold-brass vent trim
    static final int T_POD_HATCH        = 14; // Segmented white missile pod hatch with dark vents
    // Bespoke Wezaemon anime detail tiles (15..25)
    static final int T_CHEST_FRONT      = 15; // Segmented white chestplate with curved black organic seams
    static final int T_BOLT_MODULE      = 16; // White mechanical side module with recessed circular bolt port
    static final int T_PELVIS_SLITS     = 17; // White pelvis armor with 2 diagonal glowing cyan-blue slits
    static final int T_THIGH_RIBBED     = 18; // Horizontally-segmented dark-grey thigh undersuit plating
    static final int T_MEMPO_FACE       = 19; // Menacing white-and-black cybernetic samurai Mempo mask
    static final int T_KABUTO_DOME      = 20; // Glossy black Kabuto crown dome plates
    static final int T_HAIR_DARK        = 21; // Flowing dark charcoal-black samurai hair bundle
    static final int T_MUMEI_DARK_BLADE = 22; // Ultra-long curved dark obsidian-steel nodachi blade
    static final int T_BRONZE_TSUBA     = 23; // Antique bronze tsuba guard & scabbard fittings (#B8864B)
    static final int T_TSUKA_WRAP       = 24; // Dark diamond-wrapped samurai sword handle (tsuka-ito)
    static final int T_SCABBARD_SAYA    = 25; // Dark reddish-brown lacquered hip scabbard (#562027)
    // Bespoke Kirin Form 1 Mechanical Warhorse tiles (26..32)
    static final int T_STEED_CABLES     = 26; // Dense dark-blue/black exposed hydraulic & energy cables
    static final int T_HIP_VENTS        = 27; // Curved white rear hip armor etched with vertical heat-vent slits
    static final int T_DORSAL_POD       = 28; // White dorsal missile pod hatch with glowing cyan status slit
    static final int T_ARMOR_SLIT       = 29; // White ceramic armor with subtle glowing pale-cyan indicator slits
    static final int T_CHEEK_HUB        = 30; // Circular mechanical cheek/ear sensor housing
    static final int T_TAIL_TIP         = 31; // White cylindrical tail cable connector with glowing cyan ring
    static final int T_VENT_PIPE        = 32; // Brushed white-silver cylindrical steam-vent exhaust pipe
    // Bespoke Kirin Form 2B Bipedal Mecha tiles (33..34)
    static final int T_MECHA_CABLE_GLOW = 33; // Undulating glowing cyan-blue dorsal energy cables (#54D8FF)
    static final int T_PINK_SLASH_AURA  = 34; // Purple-pink energy slash ring/aura on colossal mecha nodachi (#FF4AD8)
    static final int T_MUMEI_VERT_BLADE = 35; // Vertical-axis forged dark-steel nodachi with wavy hamon (mumei item)
    static final int TOTAL_TILES        = 36;

    static class Cube {
        double ox, oy, oz, sx, sy, sz;
        double[] rot, piv;
        int tile;
        int[] faceTiles; // optional per-face override: {north, south, east, west, up, down}
        Cube(double ox, double oy, double oz, double sx, double sy, double sz, int tile) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.tile = tile;
        }
        Cube rot(double rx, double ry, double rz, double px, double py, double pz) {
            this.rot = new double[]{rx, ry, rz};
            this.piv = new double[]{px, py, pz};
            return this;
        }
        Cube faces(int north, int south, int east, int west, int up, int down) {
            this.faceTiles = new int[]{north, south, east, west, up, down};
            return this;
        }
    }

    static class Bone {
        String name, parent;
        double px, py, pz;
        List<Cube> cubes = new ArrayList<>();
        Bone(String name, String parent, double px, double py, double pz) {
            this.name = name; this.parent = parent;
            this.px = px; this.py = py; this.pz = pz;
        }
        Bone add(double ox, double oy, double oz, double sx, double sy, double sz, int tile) {
            cubes.add(new Cube(ox, oy, oz, sx, sy, sz, tile));
            return this;
        }
        Cube addCube(double ox, double oy, double oz, double sx, double sy, double sz, int tile) {
            Cube c = new Cube(ox, oy, oz, sx, sy, sz, tile);
            cubes.add(c);
            return c;
        }
        Bone addRot(double ox, double oy, double oz, double sx, double sy, double sz, int tile,
                    double rx, double ry, double rz, double rpx, double rpy, double rpz) {
            cubes.add(new Cube(ox, oy, oz, sx, sy, sz, tile).rot(rx, ry, rz, rpx, rpy, rpz));
            return this;
        }
        Cube addRotCube(double ox, double oy, double oz, double sx, double sy, double sz, int tile,
                        double rx, double ry, double rz, double rpx, double rpy, double rpz) {
            Cube c = new Cube(ox, oy, oz, sx, sy, sz, tile).rot(rx, ry, rz, rpx, rpy, rpz);
            cubes.add(c);
            return c;
        }
    }

    static int tileU(int tile) { return (tile % 8) * 64 + 4; }
    static int tileV(int tile) { return (tile / 8) * 64 + 4; }

    static String emitGeo(String id, double bw, double bh, double byOff, List<Bone> bones) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"format_version\": \"1.12.0\",\n  \"minecraft:geometry\": [\n    {\n");
        sb.append(String.format(Locale.ROOT,
                "      \"description\": {\n        \"identifier\": \"%s\",\n        \"texture_width\": 512,\n        \"texture_height\": 512,\n        \"visible_bounds_width\": %.1f,\n        \"visible_bounds_height\": %.1f,\n        \"visible_bounds_offset\": [0.0, %.1f, 0.0]\n      },\n      \"bones\": [\n",
                id, bw, bh, byOff));
        for (int bi = 0; bi < bones.size(); bi++) {
            Bone b = bones.get(bi);
            sb.append("        {\n");
            sb.append("          \"name\": \"").append(b.name).append("\",\n");
            if (b.parent != null) {
                sb.append("          \"parent\": \"").append(b.parent).append("\",\n");
            }
            sb.append(String.format(Locale.ROOT, "          \"pivot\": [%.3f, %.3f, %.3f],\n", b.px, b.py, b.pz));
            sb.append("          \"cubes\": [");
            for (int ci = 0; ci < b.cubes.size(); ci++) {
                Cube c = b.cubes.get(ci);
                sb.append(ci == 0 ? "\n            {" : ",\n            {");
                sb.append(String.format(Locale.ROOT, "\"origin\": [%.3f, %.3f, %.3f], \"size\": [%.3f, %.3f, %.3f]",
                        c.ox, c.oy, c.oz, c.sx, c.sy, c.sz));
                if (c.rot != null) {
                    sb.append(String.format(Locale.ROOT, ", \"pivot\": [%.3f, %.3f, %.3f], \"rotation\": [%.2f, %.2f, %.2f]",
                            c.piv[0], c.piv[1], c.piv[2], c.rot[0], c.rot[1], c.rot[2]));
                }
                sb.append(", \"uv\": {");
                String[] faces = {"north", "south", "east", "west", "up", "down"};
                for (int fi = 0; fi < 6; fi++) {
                    if (fi > 0) sb.append(", ");
                    int ft = (c.faceTiles != null) ? c.faceTiles[fi] : c.tile;
                    int u = tileU(ft), v = tileV(ft);
                    sb.append("\"").append(faces[fi]).append("\": {\"uv\": [").append(u).append(", ").append(v).append("], \"uv_size\": [56, 56]}");
                }
                sb.append("}}");
            }
            sb.append(b.cubes.isEmpty() ? "]\n        }" : "\n          ]\n        }");
            sb.append(bi + 1 < bones.size() ? ",\n" : "\n");
        }
        sb.append("      ]\n    }\n  ]\n}\n");
        return sb.toString();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // SHARED TEXTURE ATLAS (512x512 Diffuse + 512x512 Emissive Glowmask)
    // ═════════════════════════════════════════════════════════════════════════
    static void buildAtlas(Path diffPath, Path glowPath) throws Exception {
        BufferedImage diff = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        BufferedImage glow = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);

        for (int tile = 0; tile < TOTAL_TILES; tile++) {
            int tx = (tile % 8) * 64;
            int ty = (tile / 8) * 64;
            for (int ly = 0; ly < 64; ly++) {
                for (int lx = 0; lx < 64; lx++) {
                    double u = lx / 63.0, v = ly / 63.0;
                    int rgb;
                    int glowArgb = 0x00000000;
                    switch (tile) {
                        case T_WHITE_ARMOR -> {
                            // Crisp ceramic off-white samurai armor with subtle anime cel-bevel & cool shadow
                            boolean rim = (lx <= 4 || lx >= 59 || ly <= 4 || ly >= 59);
                            boolean innerBevel = (lx == 5 || lx == 58 || ly == 5 || ly == 58);
                            double grad = 1.0 - 0.14 * v - 0.08 * Math.abs(u - 0.5);
                            int base = rim ? 176 : (innerBevel ? 214 : (int) (244 * grad));
                            rgb = pack(base - 3, base, base + 5);
                        }
                        case T_WHITE_SHADE -> {
                            // Cool pearl-grey shaded armor for bevels, knee plates & layered seams
                            boolean rim = (lx <= 4 || lx >= 59 || ly <= 4 || ly >= 59);
                            double grad = 1.0 - 0.16 * v;
                            int base = rim ? 144 : (int) (212 * grad);
                            if (ly == 32) base -= 22;
                            rgb = pack(base - 5, base - 2, base + 7);
                        }
                        case T_BLACK_FRAME -> {
                            // Deep dark cybernetic undersuit & mechanical joints
                            boolean rib = ((ly / 5) % 2 == 0);
                            int base = rib ? 32 : 22;
                            rgb = pack(base, base + 3, base + 9);
                        }
                        case T_GUNMETAL -> {
                            int base = (int) (56 + 22 * (1.0 - Math.abs(u - 0.5) * 1.8));
                            if (ly <= 5 || ly >= 58) base -= 14;
                            rgb = pack(base, base + 5, base + 14);
                        }
                        case T_SPRING_STEEL -> {
                            // Crisp diagonal helical spiral/spring column (matching d32f5346d90d.jpg!)
                            double phase = (v * 5.4 + u * 1.15) % 1.0;
                            double cyl = 0.72 + 0.34 * Math.sin(u * Math.PI);
                            if (phase < 0.11) {
                                // Deep dark-steel recess right underneath each spiral coil lip
                                int r = (int) (46 * cyl), g = (int) (54 * cyl), b = (int) (70 * cyl);
                                rgb = pack(r, g, b);
                            } else if (phase < 0.25) {
                                // Bright specular silver-blue raised helical wrap ridge
                                int r = (int) (182 * cyl), g = (int) (198 * cyl), b = (int) (218 * cyl);
                                rgb = pack(r, g, b);
                            } else {
                                // Smooth metallic slate-steel column surface between coils
                                double slope = 1.0 - (phase - 0.25) * 0.28;
                                int r = (int) (132 * cyl * slope), g = (int) (148 * cyl * slope), b = (int) (172 * cyl * slope);
                                rgb = pack(r, g, b);
                            }
                        }
                        case T_CRIMSON_WRAP -> {
                            // Detailed crimson-red samurai fabric wraps (#B2333A) with layered overlapping folds!
                            double foldPos = (v * 4.5 + u * 0.35) % 1.0;
                            double weave = 0.94 + 0.06 * Math.sin(lx * 1.7 + ly * 0.9);
                            boolean crease = (foldPos < 0.12);
                            double shade = crease ? 0.58 : (0.86 + 0.18 * Math.sin(foldPos * Math.PI));
                            int r = (int) (178 * shade * weave);
                            int g = (int) (51 * shade * weave);
                            int b = (int) (58 * shade * weave);
                            rgb = pack(r, g, b);
                        }
                        case T_MINT_RIBBON -> {
                            // Glowing mint-cyan fluttering ribbon (#88D9C8) with silk sheen
                            double silk = Math.sin(v * Math.PI);
                            boolean edge = (lx <= 6 || lx >= 57);
                            double mul = edge ? 1.08 : (0.92 + 0.14 * silk);
                            int r = (int) (136 * mul);
                            int g = (int) (217 * mul);
                            int b = (int) (200 * mul);
                            rgb = pack(r, g, b);
                            glowArgb = (64 << 24) | (pack(136, 217, 200) & 0x00FFFFFF);
                        }
                        case T_CYAN_GLOW -> {
                            double core = 1.0 - Math.min(1.0, Math.hypot(u - 0.5, v - 0.5) * 1.25);
                            int r = (int) (96 + 150 * core);
                            int g = (int) (238 + 17 * core);
                            int b = 255;
                            rgb = pack(r, g, b);
                            glowArgb = (255 << 24) | (rgb & 0x00FFFFFF);
                        }
                        case T_CABLE_DARK -> {
                            boolean vein = ((lx % 12) >= 4 && (lx % 12) <= 6);
                            if (vein) {
                                rgb = pack(48, 210, 240);
                                glowArgb = (180 << 24) | (pack(56, 224, 255) & 0x00FFFFFF);
                            } else {
                                int rib = ((ly / 3) % 2 == 0) ? 26 : 16;
                                rgb = pack(rib, rib + 4, rib + 12);
                            }
                        }
                        case T_BLADE_STEEL -> {
                            double ridge = 1.0 - Math.abs(u - 0.5) * 1.4;
                            int base = (int) (178 + 56 * ridge);
                            rgb = pack(base - 4, base + 2, base + 12);
                        }
                        case T_BLADE_EDGE -> {
                            rgb = pack(228, 244, 255);
                            glowArgb = (95 << 24) | (pack(184, 236, 255) & 0x00FFFFFF);
                        }
                        case T_CANNON_GLOW -> {
                            double d = Math.min(1.0, Math.hypot(u - 0.5, v - 0.5) * 1.7);
                            int r = (int) (235 * (1.0 - d) + 70 * d);
                            int g = (int) (250 * (1.0 - d) + 210 * d);
                            int b = 255;
                            rgb = pack(r, g, b);
                            glowArgb = (255 << 24) | (rgb & 0x00FFFFFF);
                        }
                        case T_VIOLET_GLOW -> {
                            rgb = pack(175, 88, 255);
                            glowArgb = (230 << 24) | (rgb & 0x00FFFFFF);
                        }
                        case T_GOLD_TRIM -> rgb = pack(212, 186, 122);
                        case T_POD_HATCH -> {
                            boolean slot = (lx > 14 && lx < 50 && ((ly % 14) < 5));
                            if (slot) {
                                rgb = pack(28, 36, 48);
                                if (lx > 22 && lx < 42 && (ly % 14) == 2) {
                                    rgb = pack(72, 232, 255);
                                    glowArgb = (200 << 24) | (rgb & 0x00FFFFFF);
                                }
                            } else {
                                rgb = pack(230, 236, 244);
                            }
                        }
                        case T_CHEST_FRONT -> {
                            // Exact curved black organic panel seams of Wezaemon's white chestplate (d32f5346d90d.jpg!)
                            double cx = (u - 0.5) * 2.0; // -1..+1
                            double ax = Math.abs(cx);
                            // High collarbone U-collar black organic trim hugging top edge
                            double collarY = 0.14 - 0.10 * ax * ax;
                            boolean collarSeam = (v < collarY + 0.045 && ax < 0.54);
                            // Sweeping curved black side pectoral arches framing outer chest flanks (leaving clean white center!)
                            double archX = 0.72 + 0.16 * Math.sin(Math.min(1.0, Math.max(0.0, (v - 0.08) / 0.65)) * Math.PI);
                            boolean sideArch = (v > 0.08 && v < 0.74 && Math.abs(ax - archX) < 0.060);
                            boolean armpitCut = (v > 0.10 && v < 0.62 && ax > archX + 0.05);
                            // Subtle sculpted lower pectoral V-bevel
                            boolean lowerSeam = (Math.abs(v - (0.82 - 0.12 * ax)) < 0.022 && ax < 0.72);
                            if (collarSeam || sideArch || armpitCut) {
                                int d = armpitCut ? 24 : 18;
                                rgb = pack(d, d + 3, d + 8);
                            } else if (lowerSeam) {
                                rgb = pack(148, 156, 168);
                            } else {
                                double sculpt = 1.0 - 0.10 * ax * ax - 0.08 * v;
                                int base = (int) (244 * sculpt);
                                rgb = pack(base - 3, base, base + 5);
                            }
                        }
                        case T_BOLT_MODULE -> {
                            // White rectangular side module with recessed circular dark mechanical bolt port!
                            boolean outerFrame = (lx <= 6 || lx >= 57 || ly <= 6 || ly >= 57);
                            double dx = u - 0.5, dy = v - 0.62;
                            double rad = Math.hypot(dx * 1.15, dy * 1.0);
                            if (rad < 0.11) {
                                // Inner silver-grey mechanical bolt pin
                                rgb = pack(172, 182, 196);
                            } else if (rad < 0.20) {
                                // Deep dark recessed circular ring cavity
                                rgb = pack(24, 28, 36);
                            } else if (rad < 0.25) {
                                // Outer metallic bezel ring
                                rgb = pack(116, 124, 136);
                            } else if (outerFrame) {
                                rgb = pack(148, 156, 168);
                            } else {
                                double grad = 1.0 - 0.14 * v;
                                int base = (int) (238 * grad);
                                rgb = pack(base - 4, base, base + 5);
                            }
                        }
                        case T_PELVIS_SLITS -> {
                            // White upper pelvis armor with 2 crisp diagonal light cyan-blue glowing slits (#6CF2FF)!
                            double cx = (u - 0.5) * 2.0;
                            double ax = Math.abs(cx);
                            // Diagonal slit running inward-downward on both left and right upper flanks
                            double slitLine = 0.22 + (0.64 - ax) * 0.72;
                            boolean inSlit = (ax > 0.30 && ax < 0.62 && Math.abs(v - slitLine) < 0.042);
                            boolean slitRim = (ax > 0.27 && ax < 0.65 && Math.abs(v - slitLine) < 0.068);
                            boolean border = (lx <= 5 || lx >= 58 || ly <= 5 || ly >= 58);
                            if (inSlit) {
                                rgb = pack(116, 242, 255);
                                glowArgb = (235 << 24) | (pack(108, 242, 255) & 0x00FFFFFF);
                            } else if (slitRim) {
                                rgb = pack(78, 118, 134);
                            } else if (border) {
                                rgb = pack(162, 170, 182);
                            } else {
                                int base = (int) (240 - 22 * v - 14 * ax);
                                rgb = pack(base - 3, base, base + 5);
                            }
                        }
                        case T_THIGH_RIBBED -> {
                            // Dark-grey horizontally-segmented thigh undersuit plating (7 ribs, d32f5346d90d.jpg!)
                            double cyl = 0.76 + 0.30 * Math.sin(u * Math.PI);
                            double seg = (v * 7.0) % 1.0;
                            boolean groove = (seg < 0.16);
                            double ribTone = groove ? 0.50 : (0.86 + 0.18 * (1.0 - seg));
                            int r = (int) (68 * cyl * ribTone);
                            int g = (int) (64 * cyl * ribTone);
                            int b = (int) (72 * cyl * ribTone);
                            rgb = pack(r, g, b);
                        }
                        case T_MEMPO_FACE -> {
                            // Menacing white-and-black cybernetic samurai Mempo faceplate
                            double cx = (u - 0.5) * 2.0;
                            double ax = Math.abs(cx);
                            boolean centerV = (ax < 0.12 && v > 0.22 && v < 0.85);
                            boolean cheekSlit = (ax > 0.34 && ax < 0.74 && (Math.abs(v - 0.42) < 0.05 || Math.abs(v - 0.64) < 0.05));
                            boolean outerDark = (ax > 0.80 || v < 0.12);
                            if (outerDark || cheekSlit) {
                                rgb = pack(26, 30, 40);
                            } else if (centerV) {
                                rgb = pack(146, 154, 168);
                            } else {
                                int base = (int) (240 - 26 * v);
                                rgb = pack(base - 3, base, base + 6);
                            }
                        }
                        case T_KABUTO_DOME -> {
                            // Glossy dark black-charcoal Kabuto crown dome plates
                            double spec = Math.exp(-Math.pow((u - 0.36) * 4.0, 2) - Math.pow((v - 0.32) * 3.5, 2));
                            boolean plateLine = (Math.abs(u - 0.5) < 0.02 || Math.abs(v - 0.55) < 0.02);
                            int base = plateLine ? 18 : (int) (36 + 34 * spec - 10 * v);
                            rgb = pack(base, base + 2, base + 8);
                        }
                        case T_HAIR_DARK -> {
                            // Flowing dark raven-black samurai hair bundle
                            double strand = Math.sin(u * 26.0 + Math.sin(v * 6.0) * 1.4);
                            int base = (int) (24 + 12 * Math.max(0.0, strand));
                            rgb = pack(base, base + 3, base + 12);
                        }
                        case T_MUMEI_DARK_BLADE -> {
                            // Authentic Japanese forged dark-steel nodachi with shinogi ridge & wavy gunome hamon!
                            double hamonWave = 0.70 + 0.045 * Math.sin(u * Math.PI * 10.0) + 0.02 * Math.cos(u * Math.PI * 22.0);
                            if (v >= hamonWave) {
                                // Razor-sharp polished silver-white tempered cutting edge (ha)
                                double t = Math.min(1.0, (v - hamonWave) / Math.max(0.05, 1.0 - hamonWave));
                                int r = (int) (198 + 48 * t);
                                int g = (int) (212 + 38 * t);
                                int b = (int) (228 + 26 * t);
                                rgb = pack(r, g, b);
                                glowArgb = (58 << 24) | (pack(190, 232, 255) & 0x00FFFFFF);
                            } else if (v >= hamonWave - 0.06) {
                                // Soft misty nie/nioi transition line along the wavy hamon!
                                rgb = pack(136, 150, 170);
                            } else if (Math.abs(v - 0.34) < 0.035) {
                                // Crisp metallic shinogi central ridge highlight
                                rgb = pack(112, 124, 144);
                            } else {
                                // Deep brushed Damascus dark smoked-steel mune & shinogi-ji
                                double grain = Math.sin(u * 24.0 + Math.sin(v * 14.0) * 1.8) * 6.0;
                                double shade = (v < 0.34) ? (46 + 18 * (v / 0.34)) : (66 + 24 * ((v - 0.34) / 0.36));
                                int base = (int) (shade + grain);
                                rgb = pack(base, base + 5, base + 14);
                            }
                        }
                        case T_BRONZE_TSUBA -> {
                            // Rich brushed antique bronze-gold tsuba & fittings (#C29052 -> #744D24)
                            double sheen = 0.72 + 0.34 * Math.sin(u * Math.PI) * Math.sin(v * Math.PI);
                            boolean bevel = (lx <= 5 || lx >= 58 || ly <= 5 || ly >= 58);
                            if (bevel) sheen *= 0.70;
                            rgb = pack((int) (196 * sheen), (int) (144 * sheen), (int) (80 * sheen));
                        }
                        case T_TSUKA_WRAP -> {
                            // Authentic Japanese tsuka-ito black diamond cloth wrap over deep crimson-grey samegawa rayskin
                            double dx = Math.abs(((lx % 16) / 16.0) - 0.5) * 2.0;
                            double dy = Math.abs(((ly % 16) / 16.0) - 0.5) * 2.0;
                            double man = dx + dy;
                            if (man < 0.52) {
                                // Recessed dark-crimson/charcoal rayskin diamond window
                                rgb = pack(78, 32, 38);
                            } else if (man < 0.66) {
                                // Crisp cloth fold shadow
                                rgb = pack(18, 20, 26);
                            } else {
                                // Raised woven black silk tsuka-ito band
                                int b = 34 + (int) (10 * Math.sin(lx * 1.2 + ly * 1.2));
                                rgb = pack(b, b + 2, b + 6);
                            }
                        }
                        case T_SCABBARD_SAYA -> {
                            // Deep glossy dark reddish-brown lacquer scabbard (#562027 -> #783039)
                            double spec = Math.exp(-Math.pow((u - 0.38) * 4.5, 2));
                            double shade = 0.78 + 0.34 * spec;
                            boolean rim = (lx <= 4 || lx >= 59);
                            if (rim) shade *= 0.65;
                            rgb = pack((int) (102 * shade), (int) (36 * shade), (int) (44 * shade));
                        }
                        case T_STEED_CABLES -> {
                            // Dense braided dark-blue & obsidian-black energy cables (matching image_1cdcdb.jpg!)
                            double wave = Math.sin(v * Math.PI * 3.0) * 4.2;
                            double lane = ((lx + wave + 64.0) % 14.0) / 14.0;
                            if (lane > 0.22 && lane < 0.78) {
                                // Rounded steel-blue energy conduit cable (#3C7492 -> #63A3C2)
                                double cyl = Math.sin(((lane - 0.22) / 0.56) * Math.PI);
                                double rib = 0.88 + 0.12 * Math.sin(ly * 0.9);
                                int r = (int) ((38 + 44 * cyl) * rib);
                                int g = (int) ((82 + 64 * cyl) * rib);
                                int b = (int) ((108 + 76 * cyl) * rib);
                                rgb = pack(r, g, b);
                            } else {
                                // Deep obsidian-navy mechanical core shadow between cables
                                int base = ((ly / 4) % 2 == 0) ? 20 : 14;
                                rgb = pack(base, base + 4, base + 10);
                            }
                        }
                        case T_HIP_VENTS -> {
                            // Curved white rear hip armor etched with vertical heat-vent slits + lower cyan slit!
                            boolean border = (lx <= 4 || lx >= 59 || ly <= 4 || ly >= 59);
                            // Curved column of 7 dark recessed heat-vent slits along rear flank
                            double arcX = 0.74 - 0.16 * Math.sin(v * Math.PI);
                            int row = (int) (v * 9.0);
                            double rowFrac = (v * 9.0) - row;
                            boolean ventSlit = (row >= 1 && row <= 7 && rowFrac > 0.28 && rowFrac < 0.66
                                    && Math.abs(u - arcX) < 0.085);
                            // Glowing pale-cyan corner indicator slit
                            boolean cyanSlit = (u > 0.16 && u < 0.34 && v > 0.72 && v < 0.80);
                            if (cyanSlit) {
                                rgb = pack(124, 240, 255);
                                glowArgb = (225 << 24) | (pack(118, 238, 255) & 0x00FFFFFF);
                            } else if (ventSlit) {
                                rgb = pack(34, 40, 50);
                            } else if (border) {
                                rgb = pack(162, 168, 178);
                            } else {
                                double grad = 1.0 - 0.18 * v - 0.08 * u;
                                int base = (int) (240 * grad);
                                rgb = pack(base - 3, base, base + 5);
                            }
                        }
                        case T_DORSAL_POD -> {
                            // White segmented dorsal missile pod hatch with dark panel seams & glowing cyan status bar!
                            boolean frame = (lx <= 6 || lx >= 57 || ly <= 6 || ly >= 57);
                            boolean innerSeam = (ly == 18 || lx == 12 || lx == 51);
                            boolean cyanBar = (lx >= 20 && lx <= 44 && ly >= 42 && ly <= 49);
                            if (cyanBar) {
                                rgb = pack(128, 244, 255);
                                glowArgb = (230 << 24) | (pack(120, 242, 255) & 0x00FFFFFF);
                            } else if (frame) {
                                rgb = pack(32, 38, 48);
                            } else if (innerSeam) {
                                rgb = pack(136, 144, 156);
                            } else {
                                int base = (int) (242 - 22 * v);
                                rgb = pack(base - 3, base, base + 5);
                            }
                        }
                        case T_ARMOR_SLIT -> {
                            // Ceramic white armor plate with thin glowing pale-cyan indicator slits
                            boolean border = (lx <= 4 || lx >= 59 || ly <= 4 || ly >= 59);
                            boolean slit1 = (u > 0.24 && u < 0.44 && Math.abs(v - 0.32) < 0.036);
                            boolean slit2 = (u > 0.56 && u < 0.76 && Math.abs(v - 0.72) < 0.036);
                            if (slit1 || slit2) {
                                rgb = pack(126, 242, 255);
                                glowArgb = (230 << 24) | (pack(118, 240, 255) & 0x00FFFFFF);
                            } else if (border) {
                                rgb = pack(168, 174, 184);
                            } else {
                                double grad = 1.0 - 0.16 * v;
                                int base = (int) (242 * grad);
                                rgb = pack(base - 3, base, base + 5);
                            }
                        }
                        case T_CHEEK_HUB -> {
                            // Mechanical circular cheek sensor socket with white-silver optic lens ring
                            double r = Math.hypot(u - 0.5, v - 0.5);
                            if (r < 0.14) {
                                rgb = pack(130, 242, 255);
                                glowArgb = (220 << 24) | (rgb & 0x00FFFFFF);
                            } else if (r < 0.25) {
                                rgb = pack(228, 234, 242);
                            } else if (r < 0.38) {
                                rgb = pack(26, 30, 38);
                            } else if (r < 0.45) {
                                rgb = pack(132, 140, 152);
                            } else {
                                rgb = pack(216, 222, 232);
                            }
                        }
                        case T_TAIL_TIP -> {
                            // Sleek white cylindrical tail-cable connector with recessed glowing pale-cyan collar band!
                            double cyl = 0.78 + 0.24 * Math.sin(u * Math.PI);
                            if (v > 0.68 && v < 0.80) {
                                rgb = pack(124, 242, 255);
                                glowArgb = (235 << 24) | (pack(118, 240, 255) & 0x00FFFFFF);
                            } else if (v > 0.82 || v < 0.08) {
                                int base = (int) (78 * cyl);
                                rgb = pack(base, base + 5, base + 12);
                            } else {
                                int base = (int) (238 * cyl);
                                rgb = pack(base - 3, base, base + 5);
                            }
                        }
                        case T_VENT_PIPE -> {
                            // Brushed off-white cylindrical steam exhaust pipe with collar seams
                            double cyl = 0.74 + 0.28 * Math.sin(u * Math.PI);
                            boolean ring = (ly == 14 || ly == 48 || ly == 50);
                            int base = ring ? (int) (96 * cyl) : (int) (228 * cyl);
                            rgb = pack(base - 3, base, base + 5);
                        }
                        case T_MECHA_CABLE_GLOW -> {
                            // Undulating glowing cyan-blue dorsal mecha energy cables (#54D8FF -> #C6F8FF)
                            double cyl = Math.sin(u * Math.PI);
                            double pulse = 0.85 + 0.15 * Math.sin(v * Math.PI * 5.0);
                            int r = (int) ((44 + 106 * cyl) * pulse);
                            int g = (int) ((168 + 82 * cyl) * pulse);
                            int b = (int) ((228 + 27 * cyl) * pulse);
                            rgb = pack(r, g, b);
                            glowArgb = (210 << 24) | (pack(82, 224, 255) & 0x00FFFFFF);
                        }
                        case T_PINK_SLASH_AURA -> {
                            // Luminous purple-pink slash energy aura around colossal mecha nodachi (image_1cdcfc.jpg!)
                            double core = Math.sin(v * Math.PI);
                            int r = (int) (220 + 35 * core);
                            int g = (int) (68 + 118 * core);
                            int b = (int) (215 + 40 * core);
                            rgb = pack(r, g, b);
                            glowArgb = (245 << 24) | (pack(255, 96, 232) & 0x00FFFFFF);
                        }
                        case T_MUMEI_VERT_BLADE -> {
                            // Same authentic forged Damascus + wavy gunome hamon rotated 90 deg for vertical mumei.geo.json!
                            // (u = spine-to-edge across Z: 0.0 = dark mune spine, 1.0 = razor silver cutting edge; v = along blade Y)
                            double edgeCoord = 1.0 - u; // cutting edge faces -Z (u=0 on west/east mapped edge)
                            double hamonWave = 0.70 + 0.045 * Math.sin(v * Math.PI * 10.0) + 0.02 * Math.cos(v * Math.PI * 22.0);
                            if (edgeCoord >= hamonWave) {
                                double t = Math.min(1.0, (edgeCoord - hamonWave) / Math.max(0.05, 1.0 - hamonWave));
                                int r = (int) (198 + 48 * t);
                                int g = (int) (212 + 38 * t);
                                int b = (int) (228 + 26 * t);
                                rgb = pack(r, g, b);
                                glowArgb = (58 << 24) | (pack(190, 232, 255) & 0x00FFFFFF);
                            } else if (edgeCoord >= hamonWave - 0.06) {
                                rgb = pack(136, 150, 170);
                            } else if (Math.abs(edgeCoord - 0.34) < 0.035) {
                                rgb = pack(112, 124, 144);
                            } else {
                                double grain = Math.sin(v * 24.0 + Math.sin(edgeCoord * 14.0) * 1.8) * 6.0;
                                double shade = (edgeCoord < 0.34) ? (46 + 18 * (edgeCoord / 0.34)) : (66 + 24 * ((edgeCoord - 0.34) / 0.36));
                                int base = (int) (shade + grain);
                                rgb = pack(base, base + 5, base + 14);
                            }
                        }
                        default -> rgb = pack(235, 240, 248);
                    }
                    diff.setRGB(tx + lx, ty + ly, rgb);
                    glow.setRGB(tx + lx, ty + ly, glowArgb);
                }
            }
        }
        Files.createDirectories(diffPath.getParent());
        ImageIO.write(diff, "PNG", diffPath.toFile());
        ImageIO.write(glow, "PNG", glowPath.toFile());
    }

    static int pack(int r, int g, int b) {
        r = Math.max(0, Math.min(255, r));
        g = Math.max(0, Math.min(255, g));
        b = Math.max(0, Math.min(255, b));
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }

    // Helper: append Wezaemon's anime-accurate cybernetic samurai upper body onto any parent bone
    // (reused across Wezaemon Solo, Kirin Centaur Fusion, and Kirin Bipedal Mecha cockpit!)
    static void addWezaemonUpperBody(List<Bone> bones, String parentName, String prefix,
                                     double offY, double offZ, boolean includeRibbon, boolean includeSword) {
        // ─── 1. SLEEK V-TAPERED CYBERNETIC TORSO WITH CURVED BLACK ORGANIC PANEL SEAMS ───
        Bone torso = new Bone(prefix + "torso", parentName, 0, offY, offZ);
        // Dark cybernetic waist & upper chest inner chassis (narrow waist tapering out to athletic chest!)
        torso.add(-2.4, offY - 0.2, offZ - 1.75, 4.8, 3.4, 3.5, T_BLACK_FRAME);
        torso.add(-3.3, offY + 3.0, offZ - 2.05, 6.6, 6.8, 4.1, T_BLACK_FRAME);
        // 4-tier overlapping segmented white abdominal & breastplate armor (d32f5346d90d.jpg!)
        torso.add(-1.85, offY + 0.0, offZ - 2.25, 3.7, 2.0, 0.95, T_WHITE_ARMOR);
        torso.add(-2.35, offY + 1.85, offZ - 2.50, 4.7, 2.1, 1.05, T_WHITE_SHADE);
        torso.add(-2.90, offY + 3.80, offZ - 2.75, 5.8, 2.1, 1.15, T_WHITE_ARMOR);
        // Hero sculpted pectoral breastplate with exact curved black organic seams on front face!
        torso.addCube(-3.45, offY + 5.45, offZ - 2.98, 6.9, 4.35, 1.40, T_WHITE_ARMOR)
             .faces(T_CHEST_FRONT, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_ARMOR, T_WHITE_SHADE);
        // Side curved black organic pectoral ribs framing the flanks
        torso.addRot(-3.95, offY + 5.8, offZ - 1.9, 0.85, 3.8, 3.6, T_BLACK_FRAME, 0, 0, +10, -3.5, offY + 7.6, offZ);
        torso.addRot(+3.10, offY + 5.8, offZ - 1.9, 0.85, 3.8, 3.6, T_BLACK_FRAME, 0, 0, -10, +3.5, offY + 7.6, offZ);
        // Sculpted white clavicle collar plates & small dark bolt accents
        torso.addRot(-3.95, offY + 9.45, offZ - 2.05, 2.7, 1.15, 3.8, T_WHITE_ARMOR, 0, 0, -8, -2.8, offY + 9.8, offZ);
        torso.addRot(+1.25, offY + 9.45, offZ - 2.05, 2.7, 1.15, 3.8, T_WHITE_ARMOR, 0, 0, +8, +2.8, offY + 9.8, offZ);
        torso.add(-2.8, offY + 9.75, offZ - 2.15, 0.65, 0.65, 0.5, T_GUNMETAL);
        torso.add(+2.15, offY + 9.75, offZ - 2.15, 0.65, 0.65, 0.5, T_GUNMETAL);
        // Back cybernetic samurai armor plates & segmented dark spine channel
        torso.add(-3.15, offY + 3.4, offZ + 1.55, 6.3, 6.2, 1.15, T_WHITE_ARMOR);
        torso.add(-2.25, offY + 0.3, offZ + 1.40, 4.5, 3.3, 1.00, T_WHITE_SHADE);
        torso.add(-0.65, offY + 0.5, offZ + 2.25, 1.3, 8.6, 0.65, T_BLACK_FRAME);
        torso.add(-2.4, offY + 7.4, offZ + 2.35, 1.3, 1.5, 0.55, T_GUNMETAL);
        torso.add(+1.1, offY + 7.4, offZ + 2.35, 1.3, 1.5, 0.55, T_GUNMETAL);
        // Slender segmented dark cybernetic neck + throat guard
        torso.add(-1.15, offY + 9.6, offZ - 1.15, 2.3, 2.0, 2.3, T_BLACK_FRAME);
        torso.add(-0.80, offY + 9.9, offZ - 1.45, 1.6, 1.1, 0.5, T_WHITE_SHADE);
        bones.add(torso);

        // ─── 2. HEAD & LAYERED WHITE/BLACK KABUTO HELMET + MEMPO + CYAN OPTICS ───
        Bone head = new Bone(prefix + "head", prefix + "torso", 0, offY + 11.2, offZ);
        // Glossy black Kabuto crown dome plates (rounded 2-tier silhouette!)
        head.add(-2.55, offY + 13.1, offZ - 2.55, 5.1, 3.2, 5.4, T_KABUTO_DOME);
        head.add(-2.05, offY + 16.0, offZ - 2.10, 4.1, 1.05, 4.5, T_KABUTO_DOME);
        // Dark recessed inner visor cavity & skull core
        head.add(-2.15, offY + 11.4, offZ - 2.55, 4.3, 2.5, 4.8, T_BLACK_FRAME);
        // Menacing sculpted white-and-black mechanical face mask (Mempo)
        head.addCube(-1.95, offY + 11.35, offZ - 3.00, 3.9, 1.75, 0.92, T_WHITE_ARMOR)
            .faces(T_MEMPO_FACE, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_ARMOR, T_WHITE_SHADE);
        head.add(-0.92, offY + 10.75, offZ - 3.12, 1.84, 1.00, 0.82, T_WHITE_ARMOR); // pointed chin guard
        // Glowing cyan-blue optic eyes (#74F5FF) clearly visible inside dark visor slit!
        head.add(-2.05, offY + 13.05, offZ - 2.95, 4.10, 0.95, 0.45, T_BLACK_FRAME);
        head.addRot(-1.82, offY + 13.28, offZ - 3.12, 1.32, 0.54, 0.32, T_CYAN_GLOW, 0, 0, -10, -1.15, offY + 13.52, offZ - 2.95);
        head.addRot(+0.50, offY + 13.28, offZ - 3.12, 1.32, 0.54, 0.32, T_CYAN_GLOW, 0, 0, +10, +1.15, offY + 13.52, offZ - 2.95);
        // Sharp angled white brow V-guard sitting cleanly ABOVE the glowing cyan optics + forked forehead crest!
        head.addRot(-2.65, offY + 14.12, offZ - 3.22, 2.85, 0.92, 0.90, T_WHITE_ARMOR, -4, 0, -15, 0, offY + 14.18, offZ - 2.8);
        head.addRot(-0.20, offY + 14.12, offZ - 3.22, 2.85, 0.92, 0.90, T_WHITE_ARMOR, -4, 0, +15, 0, offY + 14.18, offZ - 2.8);
        head.add(-0.44, offY + 14.55, offZ - 3.10, 0.88, 2.05, 0.68, T_WHITE_ARMOR); // central white crest
        head.addRot(-0.66, offY + 16.05, offZ - 2.92, 0.42, 0.95, 0.60, T_WHITE_ARMOR, +12, 0, -18, -0.4, offY + 16.1, offZ - 2.75);
        head.addRot(+0.24, offY + 16.05, offZ - 2.92, 0.42, 0.95, 0.60, T_WHITE_ARMOR, +12, 0, +18, +0.4, offY + 16.1, offZ - 2.75);
        // Sweeping white forward horns (kuwagata — seamless curved taper using matched pivot!)
        head.addRot(-2.35, offY + 14.35, offZ - 3.28, 0.82, 2.65, 0.68, T_WHITE_ARMOR, -10, +6, -24, -1.95, offY + 14.45, offZ - 2.95);
        head.addRot(-2.22, offY + 16.75, offZ - 3.20, 0.52, 2.55, 0.50, T_WHITE_ARMOR, -10, +6, -24, -1.95, offY + 14.45, offZ - 2.95);
        head.addRot(+1.53, offY + 14.35, offZ - 3.28, 0.82, 2.65, 0.68, T_WHITE_ARMOR, -10, -6, +24, +1.95, offY + 14.45, offZ - 2.95);
        head.addRot(+1.70, offY + 16.75, offZ - 3.20, 0.52, 2.55, 0.50, T_WHITE_ARMOR, -10, -6, +24, +1.95, offY + 14.45, offZ - 2.95);
        // Twin swept-back narrow upper helmet ear spikes (matching d32f5346d90d.jpg!)
        head.addRot(-2.95, offY + 15.15, offZ + 0.15, 0.52, 0.64, 2.85, T_WHITE_SHADE, +18, -26, -10, -2.4, offY + 15.3, offZ + 0.2);
        head.addRot(+2.43, offY + 15.15, offZ + 0.15, 0.52, 0.64, 2.85, T_WHITE_SHADE, +18, +26, +10, +2.4, offY + 15.3, offZ + 0.2);
        // Multi-layered white side helmet cheek/neck flares (fukigaeshi & shikoro, 2 overlapping tiers!)
        head.addRot(-3.45, offY + 12.60, offZ - 1.55, 1.00, 1.85, 3.80, T_WHITE_ARMOR, 0, -8, +22, -2.6, offY + 14.4, offZ);
        head.addRot(-3.70, offY + 11.45, offZ - 1.20, 0.96, 1.55, 3.60, T_WHITE_SHADE, 0, -10, +28, -2.8, offY + 13.0, offZ);
        head.addRot(+2.45, offY + 12.60, offZ - 1.55, 1.00, 1.85, 3.80, T_WHITE_ARMOR, 0, +8, -22, +2.6, offY + 14.4, offZ);
        head.addRot(+2.74, offY + 11.45, offZ - 1.20, 0.96, 1.55, 3.60, T_WHITE_SHADE, 0, +10, -28, +2.8, offY + 13.0, offZ);
        // Rear layered white shikoro neck guard
        head.addRot(-2.85, offY + 11.65, offZ + 2.05, 5.7, 2.25, 1.05, T_WHITE_SHADE, +22, 0, 0, 0, offY + 13.9, offZ + 2.35);
        bones.add(head);

        // Dark flowing samurai hair bundle sweeping seamlessly from rear Kabuto dome (d32f5346d90d.jpg!)
        Bone hairBack = new Bone(prefix + "hair_back", prefix + "head", 0, offY + 14.0, offZ + 2.6);
        hairBack.addRot(-1.85, offY + 11.9, offZ + 2.25, 3.7, 2.8, 2.9, T_HAIR_DARK, -26, 0, 0, 0, offY + 14.0, offZ + 2.6);
        hairBack.addRot(-1.40, offY + 10.6, offZ + 4.15, 2.8, 2.2, 2.6, T_HAIR_DARK, -42, 0, 0, 0, offY + 12.2, offZ + 4.3);
        hairBack.addRot(-0.85, offY + 9.4, offZ + 5.60, 1.7, 1.4, 2.0, T_HAIR_DARK, -52, 0, 0, 0, offY + 10.4, offZ + 5.8);
        bones.add(hairBack);

        if (includeRibbon) {
            // Fluttering glowing mint-cyan (#88D9C8) ribbon anchored seamlessly inside rear Kabuto knot!
            Bone rib1 = new Bone(prefix + "ribbon_1", prefix + "head", 0, offY + 13.6, offZ + 2.2);
            rib1.add(-0.95, offY + 13.15, offZ + 1.95, 1.9, 0.9, 1.2, T_MINT_RIBBON); // headband knot anchor
            rib1.addRot(-0.82, offY + 13.42, offZ + 2.6, 1.64, 0.34, 6.8, T_MINT_RIBBON, -8, +14, 0, 0, offY + 13.6, offZ + 2.6);
            bones.add(rib1);
            Bone rib2 = new Bone(prefix + "ribbon_2", prefix + "ribbon_1", 1.60, offY + 12.65, offZ + 9.1);
            rib2.addRot(+0.84, offY + 12.48, offZ + 9.1, 1.50, 0.30, 6.4, T_MINT_RIBBON, +6, +24, 0, 1.60, offY + 12.65, offZ + 9.1);
            bones.add(rib2);
            Bone rib3 = new Bone(prefix + "ribbon_3", prefix + "ribbon_2", 4.15, offY + 13.25, offZ + 14.7);
            rib3.addRot(+3.50, offY + 13.10, offZ + 14.7, 1.32, 0.28, 3.0, T_MINT_RIBBON, +4, +16, 0, 4.15, offY + 13.25, offZ + 14.7);
            // Swallowtail notched ribbon tips
            rib3.addRot(+4.10, offY + 13.18, offZ + 17.4, 0.52, 0.26, 2.8, T_MINT_RIBBON, +8, +6, 0, 4.35, offY + 13.25, offZ + 17.4);
            rib3.addRot(+4.72, offY + 13.06, offZ + 17.4, 0.52, 0.26, 2.8, T_MINT_RIBBON, -4, +26, 0, 4.95, offY + 13.25, offZ + 17.4);
            bones.add(rib3);
        }

        // ─── 3. ARMS: ROUNDED SHOULDER CAPS + MULTI-LAYER PAULDRONS + CRIMSON WRAPS + BOLT MODULES + CLAW HANDS ───
        addWezaemonArm(bones, prefix, offY, offZ, true, includeSword);
        addWezaemonArm(bones, prefix, offY, offZ, false, false);
    }

    static void addWezaemonArm(List<Bone> bones, String prefix, double offY, double offZ, boolean right, boolean includeSword) {
        double s = right ? -1.0 : 1.0; // -X = entity right arm, +X = entity left arm
        String sideName = right ? "right" : "left";
        double shX = s * 4.85;
        double shY = offY + 8.9;

        Bone arm = new Bone(prefix + sideName + "_arm", prefix + "torso", shX, shY, offZ);
        // Rounded sculpted white shoulder ball-cap
        arm.add(shX - 1.30, shY - 1.30, offZ - 1.35, 2.60, 2.60, 2.70, T_WHITE_ARMOR);
        arm.add(shX - 1.00, shY - 1.00, offZ - 1.58, 2.00, 2.00, 3.16, T_WHITE_SHADE);
        // Multi-layered hanging white shoulder pauldron (sode) + crimson wrap + circular bolt module!
        double pBaseX = right ? (shX - 2.38) : (shX + 1.30);
        double pPivotX = right ? (shX - 1.25) : (shX + 1.25);
        double pTiltZ = right ? +13.0 : -13.0;
        // Upper curved white pauldron cap
        arm.addRot(pBaseX, shY - 0.85, offZ - 1.70, 1.05, 2.25, 3.40, T_WHITE_ARMOR, 0, 0, pTiltZ, pPivotX, shY + 1.3, offZ);
        // Crimson-red cloth wrap (#B2333A) binding the mid-pauldron
        arm.addRot(pBaseX - (right ? 0.12 : 0.04), shY - 3.05, offZ - 1.80, 1.22, 2.30, 3.60, T_CRIMSON_WRAP, 0, 0, pTiltZ, pPivotX, shY + 1.3, offZ);
        // Lower rectangular mechanical side module with recessed circular bolt accent on outer face!
        int eastFace = right ? T_BOLT_MODULE : T_WHITE_SHADE;
        int westFace = right ? T_WHITE_SHADE : T_BOLT_MODULE;
        arm.addRotCube(pBaseX - (right ? 0.10 : 0.05), shY - 5.35, offZ - 1.65, 1.20, 2.35, 3.30, T_WHITE_ARMOR,
                       0, 0, pTiltZ, pPivotX, shY + 1.3, offZ)
           .faces(T_WHITE_SHADE, T_WHITE_SHADE, eastFace, westFace, T_WHITE_ARMOR, T_GUNMETAL);
        // Slender dark upper bicep core wrapped with detailed crimson-red fabric band (#B2333A), slightly angled out cleanly past hips!
        double biX = s * 5.65;
        arm.addRot(s * 5.20 - 1.08, shY - 5.10, offZ - 1.12, 2.16, 4.15, 2.24, T_BLACK_FRAME, 0, 0, s * -7.5, shX, shY, offZ);
        arm.addRot(s * 5.20 - 1.24, shY - 4.15, offZ - 1.28, 2.48, 2.35, 2.56, T_CRIMSON_WRAP, 0, 0, s * -7.5, shX, shY, offZ);
        // Dark-grey mechanical elbow joint segment
        arm.add(biX - 0.96, shY - 6.55, offZ - 1.02, 1.92, 1.65, 2.04, T_BLACK_FRAME);
        arm.add(biX - 1.10, shY - 6.10, offZ - 0.44, 2.20, 0.85, 0.88, T_GUNMETAL);
        bones.add(arm);

        // Articulated Forearm + Flared Wrist Cuff + Segmented Robotic Claw-Like Hand (cleanly outside hip holsters!)
        double foreX = s * 6.05;
        Bone forearm = new Bone(prefix + sideName + "_forearm", prefix + sideName + "_arm", biX, shY - 5.80, offZ);
        // Slender sculpted white mechanical forearm guard (upper -> slender wrist -> flared wrist cuff)
        forearm.addRot(biX - 1.16, shY - 9.25, offZ - 1.22, 2.32, 3.05, 2.44, T_WHITE_ARMOR, 0, 0, s * -6.0, biX, shY - 5.80, offZ);
        forearm.addRot(biX - 0.98, shY - 11.45, offZ - 1.06, 1.96, 2.30, 2.12, T_WHITE_ARMOR, 0, 0, s * -6.0, biX, shY - 5.80, offZ);
        // Outer white ridge along forearm
        forearm.addRot(right ? (biX - 1.38) : (biX + 0.88), shY - 11.10, offZ - 0.70, 0.50, 4.70, 1.40, T_WHITE_SHADE, 0, 0, s * -6.0, biX, shY - 5.80, offZ);
        // Flared angular white wrist cuff
        forearm.addRot(biX - 1.22, shY - 12.15, offZ - 1.26, 2.44, 0.88, 2.52, T_WHITE_SHADE, 0, 0, s * -6.0, biX, shY - 5.80, offZ);
        // Dark mechanical wrist ball + sculpted white dorsal hand plate & dark palm
        forearm.add(foreX - 0.70, shY - 12.75, offZ - 0.76, 1.40, 0.75, 1.52, T_GUNMETAL);
        forearm.add(foreX - 0.62, shY - 14.20, offZ - 0.80, 1.24, 1.60, 1.60, T_BLACK_FRAME);
        forearm.add(right ? (foreX - 0.88) : (foreX + 0.20), shY - 14.15, offZ - 0.86, 0.68, 1.55, 1.72, T_WHITE_ARMOR);
        // Segmented Robotic Claw-Like Fingers (3 articulated multi-segment fingers + opposable thumb!)
        for (int f = 0; f < 3; f++) {
            double fz = offZ - 0.70 + f * 0.60;
            double fLen = (f == 1) ? 1.05 : 0.92;
            forearm.add(foreX - 0.24, shY - 15.05, fz, 0.48, 0.88, 0.44, T_WHITE_SHADE);
            forearm.addRot(foreX - 0.20, shY - 15.05 - fLen, fz + 0.04, 0.40, fLen, 0.36, T_GUNMETAL,
                           0, 0, right ? -18.0 : +18.0, foreX, shY - 15.05, fz + 0.22);
        }
        // Opposable segmented robotic thumb angling inward-forward
        forearm.addRot(foreX + (right ? +0.24 : -0.66), shY - 14.55, offZ - 1.22, 0.44, 1.25, 0.44, T_WHITE_SHADE,
                       -22, 0, right ? -24 : +24, foreX, shY - 13.3, offZ - 0.88);
        bones.add(forearm);

        // Razor-sleek Oversized Japanese Nodachi 'Mumei' — 12-segment continuous sori curve, octagonal ornate bronze tsuba & tapered kissaki!
        if (includeSword) {
            double gripY = shY - 13.6;
            Bone blade = new Bone(prefix + "mumei_blade", prefix + sideName + "_forearm", foreX, gripY, offZ - 0.2);
            addSleekMumeiHorizontal(blade, foreX, gripY, offZ, 38.0);
            bones.add(blade);
        }
    }

    /**
     * Sculpted razor-sleek Japanese Nodachi `Mumei` extending forward along -Z (cutting edge facing -Y,
     * graceful upward sori curve toward +Y, paper-thin octagonal bronze/iron tsuba, seppa, habaki & beveled kissaki!).
     */
    static void addSleekMumeiHorizontal(Bone blade, double cx, double cy, double cz, double bladeLen) {
        // 1. Gently curved slender oval tsuka handle (3 smooth segments extending behind fist: cz-2.2 .. cz+7.4)
        for (int i = 0; i < 3; i++) {
            double t0 = i / 3.0, t1 = (i + 1) / 3.0, tm = (t0 + t1) * 0.5;
            double z0 = (cz - 2.2) + t0 * 9.4;
            double z1 = (cz - 2.2) + t1 * 9.4;
            double y0 = cy + 0.42 * Math.pow(t0, 1.4);
            double y1 = cy + 0.42 * Math.pow(t1, 1.4);
            double zm = (z0 + z1) * 0.5, ym = (y0 + y1) * 0.5;
            double zLen = Math.hypot(z1 - z0, y1 - y0) + 0.14;
            // For +Z vectors, positive X rotation lifts +Z UPWARD (+Y)!
            double pitch = +Math.toDegrees(Math.atan2(y1 - y0, z1 - z0));
            blade.addRot(cx - 0.32, ym - 0.44, zm - zLen * 0.5, 0.64, 0.88, zLen, T_TSUKA_WRAP, pitch, 0, 0, cx, ym, zm);
        }
        // Sculpted bronze kashira pommel cap & fuchi collar
        blade.add(cx - 0.36, cy - 0.04, cz + 7.10, 0.72, 0.94, 0.55, T_BRONZE_TSUBA);
        blade.add(cx - 0.36, cy - 0.48, cz - 2.52, 0.72, 0.96, 0.45, T_BRONZE_TSUBA);
        // Thin metallic seppa washers flanking the tsuba
        blade.add(cx - 0.42, cy - 0.58, cz - 2.66, 0.84, 1.16, 0.14, T_WHITE_SHADE);
        blade.add(cx - 0.42, cy - 0.58, cz - 3.06, 0.84, 1.16, 0.14, T_WHITE_SHADE);

        // 2. SLEEK PAPER-THIN OCTAGONAL ORNATE SAMURAI TSUBA (0.26px thin — ZERO bulky square block!)
        double tz = cz - 2.92;
        blade.add(cx - 0.78, cy - 1.06, tz, 1.56, 2.12, 0.24, T_BLACK_FRAME); // thin dark iron openwork core
        blade.addRot(cx - 0.76, cy - 0.76, tz - 0.01, 1.52, 1.52, 0.26, T_BRONZE_TSUBA, 0, 0, 45.0, cx, cy, tz + 0.12); // octagonal bronze bevel
        blade.add(cx - 0.86, cy - 0.92, tz + 0.03, 1.72, 1.84, 0.18, T_BRONZE_TSUBA); // slender sculpted bronze oval rim
        blade.add(cx - 0.54, cy - 0.74, tz - 0.02, 1.08, 1.48, 0.28, T_GUNMETAL);     // recessed dark inner relief

        // 3. Tapered gleaming antique-bronze habaki blade collar
        blade.add(cx - 0.24, cy - 0.54, cz - 4.02, 0.48, 1.08, 0.98, T_BRONZE_TSUBA);

        // 4. 10-SEGMENT CONTINUOUS CURVED RAZOR-THIN NODACHI BLADE (`sori` arc + forged wavy hamon!)
        int segs = 10;
        double startZ = cz - 3.96;
        double mainLen = bladeLen - 4.6;
        for (int i = 0; i < segs; i++) {
            double t0 = i / (double) segs;
            double t1 = (i + 1) / (double) segs;
            double tm = (t0 + t1) * 0.5;
            double z0 = startZ - t0 * mainLen;
            double z1 = startZ - t1 * mainLen;
            double y0 = cy + 2.35 * Math.pow(t0, 1.78);
            double y1 = cy + 2.35 * Math.pow(t1, 1.78);
            double zm = (z0 + z1) * 0.5;
            double ym = (y0 + y1) * 0.5;
            double segLen = Math.hypot(z0 - z1, y1 - y0) + 0.16;
            // In Bedrock rx(-rot): NEGATIVE X rotation tilts -Z UPWARD toward +Y!
            double slopeDeg = -Math.toDegrees(Math.atan2(y1 - y0, z0 - z1));
            double thick = 0.26 - 0.07 * tm;  // razor-thin 0.26 -> 0.19px steel!
            double width = 0.96 - 0.22 * tm;  // sleek 0.96 -> 0.74px blade profile!
            blade.addRotCube(cx - thick * 0.5, ym - width * 0.5, zm - segLen * 0.5, thick, width, segLen,
                             T_MUMEI_DARK_BLADE, slopeDeg, 0, 0, cx, ym, zm)
                 .faces(T_BLADE_EDGE, T_GUNMETAL, T_MUMEI_DARK_BLADE, T_MUMEI_DARK_BLADE, T_GUNMETAL, T_BLADE_EDGE);
        }

        // 5. 3-STEP TAPERED BEVELED KISSAKI (RAZOR NEEDLE TIP — 100% seamless continuation of upward sori!)
        double kBaseZ = startZ - mainLen;
        double kBaseY = cy + 2.35;
        double kSlope = -Math.toDegrees(Math.atan2(2.35 * 1.78 / mainLen, 1.0));
        double[] kLens   = {1.8, 1.6, 1.4};
        double[] kWidths = {0.66, 0.42, 0.18};
        double[] kThicks = {0.18, 0.14, 0.10};
        double curZ = kBaseZ, curY = kBaseY;
        for (int k = 0; k < 3; k++) {
            double ang = kSlope - k * 2.4;
            double dz = kLens[k] * Math.cos(Math.toRadians(-ang));
            double dy = kLens[k] * Math.sin(Math.toRadians(-ang));
            double zm = curZ - dz * 0.5;
            double ym = curY + dy * 0.5 + k * 0.06;
            blade.addRotCube(cx - kThicks[k] * 0.5, ym - kWidths[k] * 0.5, zm - (kLens[k] + 0.14) * 0.5,
                             kThicks[k], kWidths[k], kLens[k] + 0.14, T_MUMEI_DARK_BLADE, ang, 0, 0, cx, ym, zm)
                 .faces(T_BLADE_EDGE, T_GUNMETAL, T_MUMEI_DARK_BLADE, T_MUMEI_DARK_BLADE, T_GUNMETAL, T_BLADE_EDGE);
            curZ -= dz;
            curY += dy;
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 1. WEZAEMON SOLO MODEL (`wezaemon_boss.geo.json`) — ANIME PROPORTIONS (d32f5346d90d.jpg)
    // ═════════════════════════════════════════════════════════════════════════
    static List<Bone> buildWezaemonSolo() {
        List<Bone> bones = new ArrayList<>();
        bones.add(new Bone("root", null, 0, 0, 0));

        // ─── PELVIS, ANGULAR KUSAZURI, CYAN-SLIT GROIN SHIELD & MECHANICAL SIDE HOLSTERS ───
        Bone pelvis = new Bone("pelvis", "root", 0, 21.8, 0);
        // Compact cybernetic pelvis core
        pelvis.add(-2.85, 19.6, -1.95, 5.7, 3.3, 3.9, T_BLACK_FRAME);
        // Sculpted white upper pelvic plate featuring the 2 diagonal light cyan-blue glowing slits!
        pelvis.addCube(-2.85, 20.45, -2.55, 5.7, 2.65, 1.15, T_WHITE_ARMOR)
              .faces(T_PELVIS_SLITS, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_ARMOR, T_WHITE_SHADE);
        // Elongated, tapered central groin shield (hanging cleanly between the thighs!)
        pelvis.add(-1.95, 18.25, -2.72, 3.9, 2.45, 1.05, T_WHITE_ARMOR);
        pelvis.add(-1.45, 16.55, -2.62, 2.9, 1.90, 0.95, T_WHITE_ARMOR);
        pelvis.add(-0.92, 15.40, -2.48, 1.84, 1.35, 0.80, T_WHITE_SHADE);
        // Back pelvis armor & tailbone fairing
        pelvis.addRot(-2.60, 17.60, +1.55, 5.2, 4.4, 1.05, T_WHITE_ARMOR, +10, 0, 0, 0, 21.8, +1.9);
        pelvis.add(-1.05, 18.30, +2.35, 2.1, 3.2, 0.75, T_WHITE_SHADE);
        // Flanking multi-layered hip armor + tilted side mechanical holsters with circular bolt ports & curved connector tubes!
        for (int side = -1; side <= 1; side += 2) {
            boolean isRight = (side < 0);
            // Upper hip skirt fairing plate (clean clearance, zero Z-fighting!)
            pelvis.addRot(isRight ? -3.95 : +2.45, 19.35, -1.55, 1.50, 2.75, 3.10, T_WHITE_SHADE, 0, 0, side * -14.0, side * 3.0, 21.8, 0);
            // Curved cylindrical white/cyan connector tube arching from upper pelvis into side holster!
            pelvis.addRot(isRight ? -4.55 : +2.45, 21.55, -1.05, 2.10, 0.90, 0.90, T_WHITE_ARMOR, 0, 0, side * 24.0, side * 3.4, 22.0, -0.55);
            pelvis.add(isRight ? -4.25 : +3.65, 21.35, -1.12, 0.60, 0.60, 1.06, T_CYAN_GLOW);
            // Tilted angular white rectangular mechanical holster/sheath mount with circular bolt accent on outer face!
            int eastF = isRight ? T_BOLT_MODULE : T_BLACK_FRAME;
            int westF = isRight ? T_BLACK_FRAME : T_BOLT_MODULE;
            pelvis.addRotCube(isRight ? -5.55 : +4.45, 16.55, -1.65, 1.10, 6.15, 3.25, T_WHITE_ARMOR,
                              -5.0, 0.0, side * -19.0, side * 4.35, 22.2, 0.0)
                  .faces(T_WHITE_SHADE, T_WHITE_SHADE, eastF, westF, T_WHITE_ARMOR, T_GUNMETAL);
            // Dark recessed gunmetal holster inner backing (separated cleanly by 0.25px to prevent Z-fighting!)
            pelvis.addRot(isRight ? -4.42 : +3.82, 16.90, -1.35, 0.60, 5.55, 2.70, T_GUNMETAL,
                          -5.0, 0.0, side * -19.0, side * 4.35, 22.2, 0.0);
        }
        bones.add(pelvis);

        // ─── LONG DARK REDDISH-BROWN HIP SCABBARD (SAYA) MOUNTED SEAMLESSLY ON LEFT HIP ───
        Bone scabbard = new Bone("hip_scabbard", "pelvis", +4.15, 20.3, +1.0);
        // Single unified angle (-22 deg pitch, +14 deg yaw, -6 deg roll) so the entire 31px scabbard is 100% seamless (0 kinks!)
        scabbard.addRot(+3.68, 19.65, -0.40, 1.02, 1.32, 1.45, T_BRONZE_TSUBA, -22, +14, -6, +4.15, 20.3, +1.0); // bronze koiguchi mouth
        scabbard.addRot(+3.66, 19.62, +1.05, 1.06, 1.36, 2.70, T_TSUKA_WRAP,   -22, +14, -6, +4.15, 20.3, +1.0); // sageo cord wrap
        scabbard.addRot(+3.74, 19.70, +1.00, 0.88, 1.22, 29.2, T_SCABBARD_SAYA,-22, +14, -6, +4.15, 20.3, +1.0); // ultra-long reddish-brown saya
        scabbard.addRot(+3.72, 19.68, +30.1, 0.94, 1.26, 1.40, T_BRONZE_TSUBA, -22, +14, -6, +4.15, 20.3, +1.0); // bronze kojiri tip cap
        bones.add(scabbard);

        // ─── SLEEK UPPER BODY + KABUTO + HAIR BUNDLE + MINT RIBBON + CRIMSON WRAPS + MUMEI ───
        addWezaemonUpperBody(bones, "pelvis", "", 22.8, 0.0, true, true);

        // ─── ICONIC SPIRAL/SPRING LEGS (RIBBED DARK THIGHS + BULKY WHITE KNEES + COIL COLUMNS) ───
        addWezaemonSpringLeg(bones, "right_leg", -1.0);
        addWezaemonSpringLeg(bones, "left_leg", +1.0);

        return bones;
    }

    static void addWezaemonSpringLeg(List<Bone> bones, String name, double s) {
        double hipX = s * 2.55;
        double legX = s * 2.80; // Slight athletic A-stance leg spacing (matching d32f5346d90d.jpg!)
        Bone leg = new Bone(name, "pelvis", hipX, 20.8, 0);

        // 1. Upper Thigh: Horizontally-segmented dark-grey plating (T_THIGH_RIBBED)
        leg.add(legX - 1.55, 17.55, -1.75, 3.10, 3.85, 3.50, T_THIGH_RIBBED);
        leg.add(legX - 1.42, 14.35, -1.60, 2.84, 3.35, 3.20, T_THIGH_RIBBED);
        // Sleek tapered white outer thigh armor plate running cleanly from hip down into knee!
        double outX = (s < 0) ? (legX - 1.98) : (legX + 0.92);
        leg.addRot(outX, 14.40, -1.55, 1.08, 6.85, 2.95, T_WHITE_ARMOR, 0, 0, s * -5.0, legX, 18.0, 0);
        leg.addRot((s < 0) ? (legX - 1.80) : (legX + 0.45), 14.65, -2.02, 1.35, 6.20, 0.72, T_WHITE_SHADE, 0, 0, s * -5.0, legX, 18.0, 0);

        // 2. Bulky Sculpted Mechanical White Knee & Stepped Cylindrical Lower-Knee Cuff (Y = 10.4 .. 15.6!)
        // Dark charcoal mechanical knee joint housing
        leg.add(legX - 1.30, 12.60, -1.42, 2.60, 2.35, 2.84, T_BLACK_FRAME);
        // Sculpted angular white kneecap shield (layered front + side knee bosses)
        leg.addRot(legX - 1.48, 12.65, -2.35, 2.96, 3.15, 1.35, T_WHITE_ARMOR, -8, 0, 0, legX, 14.0, -1.4);
        leg.add(legX - 1.75, 12.85, -1.55, 3.50, 2.25, 2.45, T_WHITE_SHADE);
        // Stepped cylindrical white lower-knee cuff right above the spiral spring column!
        leg.add(legX - 1.62, 10.75, -1.68, 3.24, 2.15, 3.36, T_WHITE_ARMOR);
        leg.add(legX - 1.38, 10.05, -1.42, 2.76, 0.85, 2.84, T_WHITE_SHADE);

        // 3. Slender Tapering Metallic Spiral/Spring Lower Leg Columns (Y = 0.75 .. 10.2!)
        double[] widths = {2.14, 1.98, 1.84, 1.70, 1.56, 1.42};
        double[] segYs  = {8.65, 7.10, 5.55, 4.00, 2.45, 0.85};
        for (int i = 0; i < widths.length; i++) {
            double w = widths[i];
            double y0 = segYs[i];
            // Core tapering metallic spring shaft (with crisp helical diagonal spiral shading!)
            leg.add(legX - w * 0.5, y0, -w * 0.5, w, 1.65, w, T_SPRING_STEEL);
            // Physical 3D tilted helical wrap ridge ring spiraling around each tier!
            double rw = w + 0.24;
            leg.addRot(legX - rw * 0.5, y0 + 0.55, -rw * 0.5, rw, 0.36, rw, T_WHITE_SHADE,
                       +12.0, 0.0, s * 10.0, legX, y0 + 0.73, 0.0);
        }

        // 4. Small Mechanical Base Tip (Y = 0.0 .. 0.90)
        leg.add(legX - 0.65, 0.30, -0.65, 1.30, 0.62, 1.30, T_GUNMETAL);
        leg.add(legX - 0.48, 0.00, -0.48, 0.96, 0.34, 0.96, T_BLACK_FRAME);
        bones.add(leg);
    }

    // Helper: Kirin armored mechanical warhorse lower body (shared between Form 1 Warhorse and Form 2A Centaur!)
    static void addKirinQuadrupedBase(List<Bone> bones) {
        bones.add(new Bone("root", null, 0, 0, 0));

        Bone body = new Bone("body", "root", 0, 26.0, 0);
        // Heavy dark inner chassis + ribbed underside
        body.add(-7.2, 20.5, -16.5, 14.4, 11.5, 33.0, T_BLACK_FRAME);
        // Sculpted white chest & flank armor plates
        body.add(-8.2, 21.5, -17.8, 16.4, 11.2, 12.5, T_WHITE_ARMOR);
        body.add(-7.8, 22.8, -5.5, 15.6, 9.2, 12.5, T_WHITE_SHADE);
        body.add(-8.4, 21.8, +6.5, 16.8, 11.0, 11.5, T_WHITE_ARMOR);
        // Glowing cyan chest laser emitter port
        body.add(-2.4, 24.0, -18.5, 4.8, 3.2, 1.2, T_CANNON_GLOW);
        // Segmented dorsal hidden missile pods (left & right along spine!)
        for (int i = 0; i < 4; i++) {
            double zOff = -4.5 + i * 4.2;
            body.add(-6.8, 31.8, zOff, 4.2, 2.6, 3.4, T_POD_HATCH);
            body.add(+2.6, 31.8, zOff, 4.2, 2.6, 3.4, T_POD_HATCH);
        }
        // Iconic dramatic swept-back white shoulder wing-fins (matching Images 7 & 8!)
        body.addRot(-11.2, 26.0, -15.5, 2.4, 19.5, 6.2, T_WHITE_ARMOR, -34, +8, +18, -9.8, 27.0, -12.0);
        body.addRot(+8.8,  26.0, -15.5, 2.4, 19.5, 6.2, T_WHITE_ARMOR, -34, -8, -18, +9.8, 27.0, -12.0);
        body.addRot(-11.4, 37.0, -11.5, 1.4, 7.5, 1.6, T_CYAN_GLOW, -34, +8, +18, -9.8, 27.0, -12.0);
        body.addRot(+10.0, 37.0, -11.5, 1.4, 7.5, 1.6, T_CYAN_GLOW, -34, -8, -18, +9.8, 27.0, -12.0);
        // Paired cylindrical angled steam heat vents protruding from shoulders
        body.addRot(-9.8, 31.5, -13.0, 2.2, 6.2, 2.2, T_GUNMETAL, -42, 0, +32, -8.5, 31.5, -12.0);
        body.addRot(+7.6, 31.5, -13.0, 2.2, 6.2, 2.2, T_GUNMETAL, -42, 0, -32, +8.5, 31.5, -12.0);
        body.addRot(-9.5, 30.0, -9.2,  2.0, 5.4, 2.0, T_GOLD_TRIM, -42, 0, +34, -8.2, 30.0, -8.5);
        body.addRot(+7.5, 30.0, -9.2,  2.0, 5.4, 2.0, T_GOLD_TRIM, -42, 0, -34, +8.2, 30.0, -8.5);
        bones.add(body);

        // Dangling Multi-Cable Tail (3 curving energy cables tipped with glowing emitter cylinders!)
        Bone tail1 = new Bone("tail_1", "body", 0, 30.0, 17.5);
        tail1.add(-2.4, 28.5, 16.5, 4.8, 3.2, 3.0, T_WHITE_ARMOR);
        tail1.addRot(-2.2, 29.0, 19.0, 1.2, 1.2, 11.0, T_CABLE_DARK, +14, -12, 0, -1.6, 29.5, 19.0);
        tail1.addRot(-0.6, 29.6, 19.0, 1.2, 1.2, 12.0, T_CABLE_DARK, +22, 0, 0, 0.0, 30.0, 19.0);
        tail1.addRot(+1.0, 29.0, 19.0, 1.2, 1.2, 11.0, T_CABLE_DARK, +14, +12, 0, +1.6, 29.5, 19.0);
        bones.add(tail1);

        Bone tail2 = new Bone("tail_2", "tail_1", 0, 26.8, 29.5);
        tail2.addRot(-3.8, 26.8, 29.2, 1.1, 1.1, 10.5, T_CABLE_DARK, +6, -16, 0, -3.2, 27.2, 29.2);
        tail2.addRot(-0.6, 25.5, 30.0, 1.1, 1.1, 11.5, T_CABLE_DARK, -8, 0, 0, 0.0, 26.0, 30.0);
        tail2.addRot(+2.7, 26.8, 29.2, 1.1, 1.1, 10.5, T_CABLE_DARK, +6, +16, 0, +3.2, 27.2, 29.2);
        // Glowing white-cyan emitter tips on all 3 tail cables
        tail2.add(-5.8, 25.8, 38.8, 1.5, 1.5, 3.4, T_CYAN_GLOW);
        tail2.add(-0.75, 26.6, 40.6, 1.5, 1.5, 3.6, T_CYAN_GLOW);
        tail2.add(+4.3, 25.8, 38.8, 1.5, 1.5, 3.4, T_CYAN_GLOW);
        bones.add(tail2);

        // 4 Articulated Mechanical Legs with exposed black joint cables, white armor shin plates & hooves
        addKirinLeg(bones, "leg_fl", -6.6, 22.5, -12.0, true);
        addKirinLeg(bones, "leg_fr", +6.6, 22.5, -12.0, true);
        addKirinLeg(bones, "leg_bl", -6.8, 22.5, +12.5, false);
        addKirinLeg(bones, "leg_br", +6.8, 22.5, +12.5, false);
    }

    static void addKirinLeg(List<Bone> bones, String name, double px, double py, double pz, boolean front) {
        Bone leg = new Bone(name, "body", px, py, pz);
        double side = px < 0 ? -1.0 : 1.0;
        // Upper thigh armor + black actuator core
        leg.add(px - 2.6, py - 9.0, pz - 3.0, 5.2, 10.0, 6.0, T_BLACK_FRAME);
        leg.add(px - 3.1 + (side * 0.4), py - 8.2, pz - 3.4, 5.6, 8.8, 6.8, T_WHITE_ARMOR);
        // Exposed black/cyan knee joint cable & kneecap
        leg.add(px - 2.0, py - 12.2, pz - 2.2, 4.0, 3.8, 4.4, T_CABLE_DARK);
        leg.add(px - 2.4, py - 12.0, pz - (front ? 3.2 : 2.8), 4.8, 3.2, 1.8, T_WHITE_SHADE);
        // Sleek tapered white armored lower shin
        leg.add(px - 1.8, py - 20.5, pz - 1.8, 3.6, 8.8, 3.6, T_WHITE_ARMOR);
        leg.add(px - 1.4, py - 20.0, pz + 1.4, 2.8, 7.6, 1.2, T_BLACK_FRAME);
        // Armored mechanical hoof
        leg.add(px - 2.1, py - 22.5, pz - 2.6, 4.2, 2.5, 4.8, T_GUNMETAL);
        leg.add(px - 1.7, py - 22.0, pz - 2.9, 3.4, 1.6, 1.0, T_WHITE_ARMOR);
        bones.add(leg);
    }

    // Shared high-detail Kirin equine chassis (used by BOTH Form 1 Warhorse and Form 2A Centaur Fusion!)
    static void addKirinSteedBodyAndLegs(List<Bone> bones) {
        bones.add(new Bone("root", null, 0, 0, 0));

        // ─── 1. SCULPTED EQUINE TORSO, SWEPT WING-FINS, 8 DORSAL MISSILE PODS & VENTED HIP ARMOR ───
        Bone body = new Bone("body", "root", 0, 30.5, 0);
        // Deep dark inner chassis & sleek dark-blue/black mechanical core
        body.add(-5.2, 24.4, -14.8, 10.4, 9.8, 31.2, T_BLACK_FRAME);
        body.add(-5.7, 25.4, -12.0, 11.4, 7.2, 23.0, T_STEED_CABLES);
        // Sculpted white chest prow curving smoothly up into lower neck collar
        body.addRot(-6.0, 24.4, -17.6, 12.0, 9.6, 7.6, T_WHITE_ARMOR, -14, 0, 0, 0, 29.0, -14.0);
        body.add(-4.2, 23.2, -15.6, 8.4, 3.0, 10.5, T_WHITE_SHADE); // sleek tapered chest keel
        // Continuous athletic white ribcage & tapered waist armor with subtle glowing cyan slits!
        body.addCube(-6.5, 25.0, -10.8, 13.0, 8.6, 19.6, T_WHITE_ARMOR)
            .faces(T_WHITE_SHADE, T_WHITE_SHADE, T_ARMOR_SLIT, T_ARMOR_SLIT, T_WHITE_SHADE, T_BLACK_FRAME);
        body.add(-5.9, 25.8, +8.2, 11.8, 8.2, 9.4, T_WHITE_ARMOR); // rear croup core
        // Segmented dark dorsal spine rail
        body.add(-1.4, 33.8, -9.2, 2.8, 1.5, 24.4, T_BLACK_FRAME);
        body.add(-1.1, 35.0, -8.8, 2.2, 0.9, 22.8, T_WHITE_SHADE);

        // ROW OF SEGMENTED WHITE DORSAL MISSILE PODS (4 pods per side = 8 pods, angled cleanly outward!)
        for (int i = 0; i < 4; i++) {
            double pz = -6.2 + i * 3.85;
            body.addRotCube(-6.25, 33.4, pz, 3.7, 2.75, 3.15, T_WHITE_ARMOR,
                            0, 0, -24, -4.3, 34.6, pz + 1.55)
                .faces(T_WHITE_SHADE, T_WHITE_SHADE, T_DORSAL_POD, T_WHITE_SHADE, T_DORSAL_POD, T_BLACK_FRAME);
            body.addRotCube(+2.55, 33.4, pz, 3.7, 2.75, 3.15, T_WHITE_ARMOR,
                            0, 0, +24, +4.3, 34.6, pz + 1.55)
                .faces(T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_SHADE, T_DORSAL_POD, T_DORSAL_POD, T_BLACK_FRAME);
        }

        // CURVED REAR HIP ARMOR PLATES ETCHED WITH VERTICAL HEAT-VENT SLITS (matching image_1cdd16.jpg!)
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            int eFace = isR ? T_HIP_VENTS : T_WHITE_SHADE;
            int wFace = isR ? T_WHITE_SHADE : T_HIP_VENTS;
            body.addRot(isR ? -7.6 : +2.4, 32.8, +8.4, 5.2, 3.0, 10.6, T_WHITE_ARMOR,
                        +16, 0, side * +16, side * 5.0, 34.2, +12.5);
            body.addRotCube(isR ? -8.9 : +6.9, 24.0, +8.2, 2.0, 10.8, 10.6, T_WHITE_ARMOR,
                            +12, side * +6, side * +10, side * 7.6, 31.8, +13.0)
                .faces(T_WHITE_SHADE, T_WHITE_SHADE, eFace, wFace, T_WHITE_ARMOR, T_WHITE_SHADE);
            body.addRot(isR ? -8.6 : +6.9, 21.0, +12.4, 1.7, 5.2, 5.8, T_WHITE_SHADE,
                        +20, side * +6, side * +10, side * 7.6, 31.8, +13.0);
        }

        // TWO TALL, SHARP SWEPT WHITE SHOULDER WING-FINS (flaring gracefully OUTWARD & UP-BACK to Y = 56.5!)
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            double pivX = side * 7.4;
            double pivY = 28.5;
            double pivZ = -10.4;
            body.addRotCube(isR ? -9.2 : +7.0, 23.4, -16.4, 2.2, 8.6, 11.2, T_WHITE_ARMOR,
                            -14, side * -6, side * +8, pivX, pivY, pivZ)
                .faces(T_WHITE_SHADE, T_WHITE_SHADE, isR ? T_ARMOR_SLIT : T_WHITE_SHADE,
                       isR ? T_WHITE_SHADE : T_ARMOR_SLIT, T_WHITE_ARMOR, T_WHITE_SHADE);
            body.addRot(isR ? -9.5 : +7.8, 22.0, -12.4, 1.7, 5.4, 9.0, T_WHITE_SHADE,
                        -22, side * -8, side * +10, pivX, pivY, pivZ);
            double finX = isR ? -9.2 : +7.3;
            double rx = -38.0, ry = side * -6.0, rz = side * +15.0;
            body.addRotCube(finX, 28.2, -14.0, 1.9, 12.2, 6.0, T_WHITE_ARMOR, rx, ry, rz, pivX, pivY, pivZ)
                .faces(T_WHITE_SHADE, T_WHITE_SHADE, isR ? T_ARMOR_SLIT : T_WHITE_SHADE,
                       isR ? T_WHITE_SHADE : T_ARMOR_SLIT, T_WHITE_ARMOR, T_WHITE_SHADE);
            body.addRot(finX + (isR ? 0.25 : 0.15), 40.0, -13.0, 1.5, 10.6, 4.0, T_WHITE_ARMOR, rx, ry, rz, pivX, pivY, pivZ);
            body.addRot(finX + (isR ? 0.45 : 0.30), 50.2, -12.2, 1.1, 7.6, 2.0, T_WHITE_ARMOR, rx, ry, rz, pivX, pivY, pivZ);
            body.addRot(finX + (isR ? 0.35 : 0.45), 53.2, -11.7, 1.25, 2.4, 0.85, T_CYAN_GLOW, rx, ry, rz, pivX, pivY, pivZ);
        }
        bones.add(body);

        // ─── ICONIC 3-CABLE NON-CROSSING S-CURVED TAIL TIPPED WITH WHITE-AND-CYAN CONNECTORS ───
        Bone tail1 = new Bone("tail_1", "body", 0, 35.5, +17.5);
        tail1.addRot(-1.8, 34.0, +15.8, 3.6, 5.6, 3.2, T_WHITE_ARMOR, -26, 0, 0, 0, 35.0, +17.5);
        double[] cY0     = {38.4, 36.4, 34.4};
        double[] cPitch1 = {+22.0,  +6.0, -8.0};
        double[] cYaw1   = { -5.0,   0.0, +5.0};
        double[] cLen1   = { 10.6,  11.0, 10.6};
        double[] cPitch2 = {+36.0, +10.0, -4.0};
        double[] cYaw2   = { -9.0,  +2.0, +9.0};
        double[] cLen2   = {  9.6,  10.2,  9.6};

        double[][] t2Start = new double[3][3];
        for (int i = 0; i < 3; i++) {
            double sx = 0.0, sy = cY0[i], sz = 18.0;
            tail1.addRot(sx - 0.60, sy - 0.60, sz, 1.20, 1.20, cLen1[i], T_STEED_CABLES,
                         cPitch1[i], cYaw1[i], 0.0, sx, sy, sz);
            double pr = Math.toRadians(cPitch1[i]);
            double yr = Math.toRadians(cYaw1[i]);
            double dy1 = cLen1[i] * Math.sin(pr);
            double dz1 = cLen1[i] * Math.cos(pr);
            t2Start[i][0] = sx + dz1 * Math.sin(yr);
            t2Start[i][1] = sy + dy1;
            t2Start[i][2] = sz + dz1 * Math.cos(yr);
        }
        bones.add(tail1);

        Bone tail2 = new Bone("tail_2", "tail_1", 0, 36.5, +28.5);
        for (int i = 0; i < 3; i++) {
            double sx = t2Start[i][0], sy = t2Start[i][1], sz = t2Start[i][2];
            tail2.addRot(sx - 0.56, sy - 0.56, sz - 0.3, 1.12, 1.12, cLen2[i] + 0.3, T_STEED_CABLES,
                         cPitch2[i], cYaw2[i], 0.0, sx, sy, sz);
            tail2.addRot(sx - 0.78, sy - 0.78, sz + cLen2[i] - 0.2, 1.56, 1.56, 5.2, T_TAIL_TIP,
                         cPitch2[i], cYaw2[i], 0.0, sx, sy, sz);
        }
        bones.add(tail2);

        // ─── ANATOMICAL ARTICULATED MECHA EQUINE LEGS (ZERO STRAIGHT PILLARS!) ───
        addKirinSteedFrontLeg(bones, "leg_fl", -6.0, -10.8);
        addKirinSteedFrontLeg(bones, "leg_fr", +6.0, -10.8);
        addKirinSteedHindLeg(bones,  "leg_bl", -6.2, +11.6);
        addKirinSteedHindLeg(bones,  "leg_br", +6.2, +11.6);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 2. KIRIN FORM 1: HIGH-DETAIL MECHANICAL WARHORSE (`kirin_steed.geo.json`)
    //    ~5.0 meters tall at 1.40x scale — directly matching image_1cdcf9 & image_1cdd16!
    // ═════════════════════════════════════════════════════════════════════════
    static List<Bone> buildKirinSteed() {
        List<Bone> bones = new ArrayList<>();
        addKirinSteedBodyAndLegs(bones);

        // ─── CURVED CABLE NECK + SEGMENTED WHITE COLLARS + 4 PROTRUDING CYLINDRICAL STEAM-VENT PIPES ───
        Bone neck = new Bone("neck", "body", 0, 32.5, -14.0);
        neck.addRot(-3.2, 30.5, -17.2, 6.4, 10.2, 6.8, T_STEED_CABLES, +30, 0, 0, 0, 32.5, -14.0);
        neck.addRot(-2.8, 38.2, -21.2, 5.6, 9.2, 6.0, T_STEED_CABLES, +22, 0, 0, 0, 39.8, -18.5);
        neck.addRot(-2.4, 44.5, -23.8, 4.8, 5.8, 5.2, T_STEED_CABLES, +10, 0, 0, 0, 45.8, -21.5);

        double[][] collars = {
                {29.8, -19.0, 8.4, 3.5, 3.4, 28.0},
                {34.2, -21.0, 7.6, 3.4, 3.2, 26.0},
                {38.6, -22.8, 6.8, 3.2, 3.0, 22.0},
                {42.6, -24.2, 6.0, 2.9, 2.8, 16.0}
        };
        for (double[] col : collars) {
            neck.addRot(-col[2] * 0.5, col[0], col[1], col[2], col[3], col[4], T_WHITE_ARMOR,
                        col[5], 0, 0, 0, col[0] + col[3] * 0.5, col[1] + col[4] * 0.5);
        }

        for (int m = 0; m < 4; m++) {
            double my = 34.0 + m * 3.8;
            double mz = -12.6 - m * 2.05;
            neck.addRot(-1.4, my, mz, 2.8, 3.0, 1.8, T_WHITE_SHADE, +26, 0, 0, 0, my + 1.5, mz + 0.9);
        }
        neck.addRot(-2.4, 40.0, -14.2, 1.0, 12.2, 3.4, T_BLACK_FRAME, -26, -6, -8, -1.8, 41.0, -13.0);
        neck.addRot(-2.5, 41.0, -14.5, 0.65, 11.5, 1.0, T_WHITE_ARMOR, -26, -6, -8, -1.8, 41.0, -13.0);
        neck.addRot(+1.4, 40.0, -14.2, 1.0, 12.2, 3.4, T_BLACK_FRAME, -26, +6, +8, +1.8, 41.0, -13.0);
        neck.addRot(+1.85, 41.0, -14.5, 0.65, 11.5, 1.0, T_WHITE_ARMOR, -26, +6, +8, +1.8, 41.0, -13.0);

        for (int side = -1; side <= 1; side += 2) {
            double p1x = side * 3.1, p1y = 39.2, p1z = -18.2;
            neck.addRot(p1x - 1.35, p1y - 1.35, p1z - 1.35, 2.7, 2.5, 2.7, T_WHITE_ARMOR,
                        -22, side * -12, side * +56, p1x, p1y, p1z);
            neck.addRot(p1x - 1.05, p1y + 0.8, p1z - 1.05, 2.1, 6.4, 2.1, T_VENT_PIPE,
                        -22, side * -12, side * +56, p1x, p1y, p1z);
            neck.addRot(p1x - 0.72, p1y + 6.9, p1z - 0.72, 1.44, 0.55, 1.44, T_BLACK_FRAME,
                        -22, side * -12, side * +56, p1x, p1y, p1z);

            double p2x = side * 3.4, p2y = 35.4, p2z = -16.4;
            neck.addRot(p2x - 1.25, p2y - 1.25, p2z - 1.25, 2.5, 2.3, 2.5, T_WHITE_ARMOR,
                        -24, side * -14, side * +60, p2x, p2y, p2z);
            neck.addRot(p2x - 0.95, p2y + 0.7, p2z - 0.95, 1.9, 5.6, 1.9, T_VENT_PIPE,
                        -24, side * -14, side * +60, p2x, p2y, p2z);
            neck.addRot(p2x - 0.65, p2y + 6.0, p2z - 0.65, 1.30, 0.50, 1.30, T_BLACK_FRAME,
                        -24, side * -14, side * +60, p2x, p2y, p2z);
        }
        bones.add(neck);

        // ─── ANGULAR AERODYNAMIC WHITE HEAD, SWEPT HORNS, MECHANICAL JAW & CHEEK SENSORS ───
        double hx = 0.0, hy = 47.8, hz = -23.0;
        Bone head = new Bone("head", "neck", hx, hy, hz);
        head.addRot(-2.3, hy - 2.6, hz - 6.8, 4.6, 4.5, 7.6, T_BLACK_FRAME, +42, 0, 0, hx, hy, hz);
        head.addRot(-2.65, hy - 1.8, hz - 7.8, 5.3, 4.2, 8.2, T_WHITE_ARMOR, +42, 0, 0, hx, hy, hz);
        head.addRot(-2.05, hy - 2.0, hz - 13.8, 4.1, 3.4, 6.4, T_WHITE_ARMOR, +42, 0, 0, hx, hy, hz);
        head.addRot(-2.35, hy - 2.2, hz - 16.0, 4.7, 2.1, 2.5, T_WHITE_SHADE, +42, 0, 0, hx, hy, hz);
        head.addRot(-1.45, hy - 1.4, hz - 15.0, 2.9, 1.15, 10.6, T_WHITE_ARMOR, +42, 0, 0, hx, hy, hz);
        head.addRot(-2.1, hy + 0.6, hz - 1.0, 4.2, 1.5, 8.6, T_WHITE_SHADE, -6, 0, 0, hx, hy + 1.4, hz);
        head.addRot(-1.40, hy - 4.3, hz - 11.4, 2.8, 1.9, 8.2, T_STEED_CABLES, +50, 0, 0, hx, hy, hz);
        head.addRot(-1.75, hy - 5.2, hz - 13.8, 3.5, 1.30, 9.4, T_WHITE_SHADE, +50, 0, 0, hx, hy, hz);
        head.addRot(-1.60, hy - 5.0, hz - 14.4, 3.2, 2.0, 1.35, T_WHITE_ARMOR, +50, 0, 0, hx, hy, hz);

        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            head.addCube(isR ? -3.35 : +2.35, hy - 2.8, hz - 4.8, 1.0, 2.5, 2.5, T_WHITE_SHADE)
                .faces(T_WHITE_SHADE, T_WHITE_SHADE, isR ? T_CHEEK_HUB : T_BLACK_FRAME,
                       isR ? T_BLACK_FRAME : T_CHEEK_HUB, T_WHITE_SHADE, T_WHITE_SHADE);
            head.addRot(isR ? -4.05 : +2.70, hy - 3.0, hz - 7.8, 1.35, 1.35, 4.2, T_VENT_PIPE,
                        +28, side * +10, 0, side * 3.0, hy - 2.3, hz - 4.2);
            head.addRot(isR ? -3.95 : +2.80, hy - 4.5, hz - 7.2, 1.15, 1.15, 3.6, T_VENT_PIPE,
                        +36, side * +8, 0, side * 3.0, hy - 3.9, hz - 4.0);
            head.addRot(isR ? -3.15 : +2.55, hy - 0.5, hz - 5.4, 0.6, 0.85, 2.8, T_CYAN_GLOW,
                        +26, 0, 0, side * 2.7, hy, hz - 4.0);
            double hpX = side * 2.65, hpY = hy + 0.6, hpZ = hz - 2.4;
            head.addRot(isR ? -3.40 : +2.05, hpY, hpZ - 1.2, 1.35, 7.4, 2.5, T_WHITE_ARMOR,
                        -34, side * -6, side * +10, hpX, hpY, hpZ);
            head.addRot(isR ? -3.20 : +2.15, hpY + 7.1, hpZ - 0.8, 1.05, 5.4, 1.5, T_WHITE_ARMOR,
                        -34, side * -6, side * +10, hpX, hpY, hpZ);
        }
        bones.add(head);

        return bones;
    }

    static void addKirinSteedFrontLeg(List<Bone> bones, String name, double px, double pz) {
        double s = px < 0 ? -1.0 : 1.0;
        Bone leg = new Bone(name, "body", px, 27.6, pz);
        // 1. Muscular white-armored upper foreleg sloping gently backward (+9 deg below pivot -> +Z) + pointed elbow spur!
        leg.addRot(px - 2.30, 17.8, pz - 2.7, 4.6, 10.2, 5.4, T_WHITE_ARMOR, +9, 0, 0, px, 27.6, pz);
        leg.addRot(px - 2.00, 18.6, pz + 1.8, 4.0, 4.4, 2.2, T_WHITE_SHADE, +9, 0, 0, px, 27.6, pz);
        leg.addRot(px - 1.85, 17.4, pz - 2.0, 3.7, 9.6, 4.0, T_BLACK_FRAME, +9, 0, 0, px, 27.6, pz);

        // Exact knee center at bottom of upper foreleg (9.8px down at +9 deg -> kz = pz + 1.53, ky = 17.9)
        double kz = pz + 1.55;
        double ky = 17.6;
        // 2. Dark mechanical carpal/knee joint + sculpted white kneecap guard
        leg.add(px - 1.70, ky - 2.6, kz - 1.85, 3.4, 3.8, 3.7, T_BLACK_FRAME);
        leg.add(px - 1.98, ky - 2.0, kz - 2.35, 3.96, 3.0, 1.5, T_WHITE_SHADE);

        // 3. Sleek tapered white lower cannon bone (sloping gently forward -5 deg below pivot -> -Z!)
        leg.addRot(px - 1.48, 4.8, kz - 1.58, 2.96, 11.2, 3.16, T_WHITE_ARMOR, -5, 0, 0, px, ky - 2.0, kz);
        leg.addRot(px - 1.08, 5.4, kz + 0.90, 2.16, 10.0, 1.05, T_BLACK_FRAME, -5, 0, 0, px, ky - 2.0, kz);

        // Exact fetlock center (10.8px down at -5 deg -> fz = kz - 0.95, fy = 4.9)
        double fz = kz - 0.95;
        leg.add(px - 1.65, 3.6, fz - 1.70, 3.3, 2.4, 3.4, T_WHITE_ARMOR);

        // 4. Angled pastern (-20 deg forward -> -Z) + SPLIT MECHANICAL CLOVEN EQUINE HOOF grounded at Y = 0.0!
        leg.addRot(px - 1.25, 1.6, fz - 1.30, 2.5, 2.6, 2.6, T_BLACK_FRAME, -20, 0, 0, px, 4.2, fz);
        double hz = fz - 1.05;
        leg.addRot(px - 1.90, 0.0, hz - 2.1, 1.65, 2.4, 3.8, T_WHITE_ARMOR, -12, 0, 0, px, 2.2, hz);
        leg.addRot(px + 0.25, 0.0, hz - 2.1, 1.65, 2.4, 3.8, T_WHITE_ARMOR, -12, 0, 0, px, 2.2, hz);
        leg.add(px - 1.60, 0.0, hz - 1.5, 3.2, 1.1, 3.2, T_GUNMETAL);
        leg.add(px - 1.20 + s * 0.1, 0.8, hz + 1.0, 2.4, 1.6, 1.4, T_WHITE_SHADE);
        bones.add(leg);
    }

    static void addKirinSteedHindLeg(List<Bone> bones, String name, double px, double pz) {
        double s = px < 0 ? -1.0 : 1.0;
        Bone leg = new Bone(name, "body", px, 28.6, pz);
        // 1. Massive muscular white upper thigh sloping FORWARD (-18 deg below pivot -> -Z toward stifle!)
        leg.addRot(px - 2.80, 18.2, pz - 3.5, 5.6, 11.2, 7.0, T_WHITE_ARMOR, -18, 0, 0, px, 28.6, pz);
        leg.addRot(px - 2.25, 18.0, pz - 2.7, 4.5, 10.6, 5.4, T_BLACK_FRAME, -18, 0, 0, px, 28.6, pz);

        // Exact stifle joint at bottom of upper thigh (10.2px down at -18 deg -> stZ = pz - 3.15, stY = 18.9)
        double stZ = pz - 3.10;
        double stY = 18.8;
        leg.add(px - 1.95, stY - 2.0, stZ - 2.1, 3.9, 3.6, 4.2, T_BLACK_FRAME);

        // 2. Muscular white gaskin sweeping BACKWARD (+36 deg below pivot -> +Z to sharp equine hock!)
        leg.addRot(px - 2.05, stY - 8.6, stZ - 2.1, 4.1, 8.8, 4.2, T_WHITE_ARMOR, +36, 0, 0, px, stY, stZ);
        leg.addRot(px - 1.65, stY - 8.2, stZ - 1.5, 3.3, 8.2, 3.0, T_BLACK_FRAME, +36, 0, 0, px, stY, stZ);

        // Exact hock joint at bottom of gaskin (8.4px down at +36 deg -> hockZ = stZ + 4.94, hockY = stY - 6.80 = 12.0)
        double hockZ = stZ + 4.90;
        double hockY = 12.0;
        leg.add(px - 1.60, hockY - 1.8, hockZ - 1.75, 3.2, 3.4, 3.5, T_BLACK_FRAME);
        leg.add(px - 1.75, hockY - 1.2, hockZ + 0.80, 3.5, 2.8, 1.8, T_WHITE_SHADE); // iconic sharp rear hock spur!

        // 3. Slender tapered white hind cannon sloping FORWARD (-13 deg below pivot -> -Z down to fetlock!)
        leg.addRot(px - 1.42, 4.2, hockZ - 1.52, 2.84, 8.2, 3.04, T_WHITE_ARMOR, -13, 0, 0, px, hockY, hockZ);
        leg.addRot(px - 1.02, 4.6, hockZ + 0.85, 2.04, 7.4, 1.00, T_BLACK_FRAME, -13, 0, 0, px, hockY, hockZ);

        // Exact fetlock center (7.8px down at -13 deg -> fz = hockZ - 1.75, fy = 4.4)
        double fz = hockZ - 1.75;
        leg.add(px - 1.60, 3.6, fz - 1.65, 3.2, 2.3, 3.3, T_WHITE_ARMOR);

        // 4. Angled pastern (-18 deg forward) + SPLIT MECHANICAL CLOVEN EQUINE HOOF grounded at Y = 0.0!
        leg.addRot(px - 1.20, 1.6, fz - 1.25, 2.4, 2.5, 2.5, T_BLACK_FRAME, -18, 0, 0, px, 4.1, fz);
        double hz = fz - 0.95;
        leg.addRot(px - 1.85, 0.0, hz - 2.0, 1.60, 2.4, 3.7, T_WHITE_ARMOR, -12, 0, 0, px, 2.2, hz);
        leg.addRot(px + 0.25, 0.0, hz - 2.0, 1.60, 2.4, 3.7, T_WHITE_ARMOR, -12, 0, 0, px, 2.2, hz);
        leg.add(px - 1.55, 0.0, hz - 1.4, 3.1, 1.1, 3.1, T_GUNMETAL);
        leg.add(px - 1.15 + s * 0.1, 0.8, hz + 1.0, 2.3, 1.5, 1.4, T_WHITE_SHADE);
        bones.add(leg);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 3. KIRIN FORM 2A: CENTAUR FUSION (`kirin_centaur.geo.json`)
    //    Seamlessly grafts our locked Wezaemon upper body onto Kirin's high-detail equine chassis
    //    with layered white-and-black angled kusazuri hip armor skirts & zero broken UV faces!
    // ═════════════════════════════════════════════════════════════════════════
    static List<Bone> buildKirinCentaur() {
        List<Bone> bones = new ArrayList<>();
        addKirinSteedBodyAndLegs(bones);

        double cz = -14.2;
        double cy = 32.8;
        // Sculpted samurai-equine fusion waist bridge (`centaur_bridge`) with angled kusazuri skirts!
        Bone bridge = new Bone("centaur_bridge", "body", 0, cy, cz);
        // Dark mechanical hydraulic fusion socket tucked cleanly inside horse chest prow
        bridge.add(-4.2, cy - 3.2, cz - 3.2, 8.4, 5.2, 6.8, T_STEED_CABLES);
        bridge.add(-3.0, cy + 1.2, cz - 2.2, 6.0, 3.8, 4.6, T_BLACK_FRAME);
        // Upper white pelvis armor featuring the 2 diagonal glowing cyan slits (`T_PELVIS_SLITS`)!
        bridge.addCube(-3.2, cy + 1.0, cz - 3.2, 6.4, 3.0, 1.3, T_WHITE_ARMOR)
              .faces(T_PELVIS_SLITS, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_ARMOR, T_WHITE_SHADE);
        // Elongated tapered central front kusazuri apron draping seamlessly over Kirin's white chest prow!
        bridge.addRot(-2.4, cy - 2.4, cz - 3.8, 4.8, 3.8, 1.2, T_WHITE_ARMOR, -14, 0, 0, 0, cy + 1.2, cz - 3.1);
        bridge.addRot(-1.7, cy - 5.0, cz - 4.3, 3.4, 2.8, 1.1, T_WHITE_SHADE, -18, 0, 0, 0, cy + 1.2, cz - 3.1);
        // Layered white-and-black angled hip armor skirts (kusazuri) + side mechanical bolt holsters
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            int eF = isR ? T_BOLT_MODULE : T_BLACK_FRAME;
            int wF = isR ? T_BLACK_FRAME : T_BOLT_MODULE;
            bridge.addRot(isR ? -5.6 : +3.8, cy - 1.4, cz - 2.6, 1.8, 5.2, 5.4, T_BLACK_FRAME,
                          0, 0, side * -18, side * 3.8, cy + 3.2, cz);
            bridge.addRotCube(isR ? -6.4 : +5.0, cy - 2.6, cz - 2.2, 1.4, 6.2, 4.4, T_WHITE_ARMOR,
                              -6, 0, side * -22, side * 4.5, cy + 3.2, cz)
                  .faces(T_WHITE_SHADE, T_WHITE_SHADE, eF, wF, T_WHITE_ARMOR, T_GUNMETAL);
            bridge.addRot(isR ? -5.0 : +2.8, cy + 2.4, cz - 1.2, 2.2, 0.95, 0.95, T_WHITE_ARMOR,
                          0, 0, side * 22, side * 3.6, cy + 2.8, cz - 0.7);
            bridge.add(isR ? -4.7 : +4.1, cy + 2.2, cz - 1.25, 0.62, 0.62, 1.08, T_CYAN_GLOW);
        }
        bridge.addRot(-3.4, cy - 0.8, cz + 2.2, 6.8, 4.4, 1.8, T_WHITE_SHADE, +18, 0, 0, 0, cy + 2.8, cz + 2.6);
        bones.add(bridge);

        // Graft our exact locked Wezaemon cybernetic samurai upper body onto the fusion waist!
        addWezaemonUpperBody(bones, "centaur_bridge", "centaur_", cy + 3.2, cz, true, true);

        return bones;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 4. KIRIN FORM 2B: BIPEDAL MECHA WITH LOCKED WEZAEMON SEATED IN OPEN CHEST COCKPIT
    //    Directly matching Shangri-La Frontier reference (`image_1cdcfc.jpg`)!
    // ═════════════════════════════════════════════════════════════════════════
    static List<Bone> buildKirinMecha() {
        List<Bone> bones = new ArrayList<>();
        bones.add(new Bone("root", null, 0, 0, 0));

        // ─── 1. MECHA PELVIS, POINTED KEEL & SWEEPING WHITE/BLACK SIDE HIP WING-SKIRTS ───
        Bone pelvis = new Bone("mecha_pelvis", "root", 0, 38.0, 0);
        pelvis.add(-8.4, 33.5, -5.8, 16.8, 8.6, 11.6, T_BLACK_FRAME);
        // Iconic elongated pointed white front keel / cockpit lower prow (image_1cdcfc.jpg!)
        pelvis.addRot(-5.0, 31.0, -9.4, 10.0, 10.8, 4.6, T_WHITE_ARMOR, +10, 0, 0, 0, 41.0, -6.5);
        pelvis.addRot(-3.5, 23.0, -9.0, 7.0, 8.8, 3.6, T_WHITE_ARMOR, +14, 0, 0, 0, 41.0, -6.5);
        pelvis.addRot(-1.9, 17.8, -8.2, 3.8, 5.8, 2.4, T_WHITE_SHADE, +14, 0, 0, 0, 41.0, -6.5);

        // Massive Sweeping Side Hip Wing-Skirts flaring cleanly OUTWARD & DOWNWARD (image_1cdcfc.jpg!)
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            double px = side * 8.6, py = 38.2, pz = -0.5;
            // Inner upper curved white hip wing arching outward (rz = side * -28 swings lateral arm downward-outward!)
            pelvis.addRot(isR ? -21.6 : +8.6, 35.4, -3.8, 13.0, 4.4, 7.8, T_WHITE_ARMOR,
                          +6, side * -12, side * -28, px, py, pz);
            // Outer curved white hip wing-tip continuing cleanly outward-downward
            double ox = side * 20.0, oy = 32.2;
            pelvis.addRot(isR ? -31.0 : +20.0, 29.8, -2.2, 11.0, 3.6, 5.6, T_WHITE_ARMOR,
                          +10, side * -14, side * -54, ox, oy, pz);
            // Long dramatic dark obsidian lower feather-fins sweeping down-outward to Y = 12 (rz = side * -32 on -Y -> outward!)
            pelvis.addRot(isR ? -20.5 : +11.5, 13.5, +1.2, 9.0, 22.0, 3.0, T_BLACK_FRAME,
                          +10, side * -14, side * -30, side * 14.0, 35.5, +1.5);
            pelvis.addRot(isR ? -24.5 : +18.5, 10.0, +2.0, 6.0, 17.0, 2.2, T_BLACK_FRAME,
                          +10, side * -14, side * -38, side * 16.5, 34.0, +2.2);
        }
        bones.add(pelvis);

        // ─── 2. OPEN UPPER-CHEST COCKPIT TORSO, CURVED DORSAL WING-BINDERS & 4 GLOWING CYAN CABLES ───
        Bone torso = new Bone("mecha_torso", "mecha_pelvis", 0, 42.0, 0);
        // Deep dark recessed open cockpit back wall & curved cockpit ring (100% OPEN in front for Wezaemon!)
        torso.add(-11.5, 42.0, +1.8, 23.0, 22.0, 10.5, T_BLACK_FRAME);
        torso.add(-10.5, 43.5, +11.2, 21.0, 19.5, 3.0, T_WHITE_ARMOR);
        // Sculpted angled white side cockpit collar bulkheads framing Wezaemon
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            torso.addRotCube(isR ? -15.4 : +10.2, 43.0, -5.2, 5.2, 19.5, 13.0, T_WHITE_ARMOR,
                             0, side * -12, side * +8, side * 11.0, 52.0, 0.0)
                 .faces(T_WHITE_SHADE, T_WHITE_SHADE, isR ? T_ARMOR_SLIT : T_BLACK_FRAME,
                        isR ? T_BLACK_FRAME : T_ARMOR_SLIT, T_WHITE_ARMOR, T_WHITE_SHADE);
            // Paired cylindrical angled flank exhaust/thruster pipes below armpits (image_1cdcfc.jpg!)
            double exX = side * 13.2, exY = 46.0, exZ = -1.5;
            torso.addRot(exX - 1.35, exY - 8.5, exZ - 1.35, 2.7, 9.2, 2.7, T_VENT_PIPE,
                         +12, 0, side * -28, exX, exY, exZ);
            torso.addRot(exX - 1.25 + side * 2.4, exY - 7.8, exZ + 1.4, 2.5, 8.2, 2.5, T_VENT_PIPE,
                         +14, 0, side * -32, exX + side * 2.4, exY, exZ + 2.6);
        }
        // Cockpit seat platform & footrest cradling Wezaemon visibly
        torso.add(-8.2, 41.8, -6.5, 16.4, 3.4, 11.0, T_GUNMETAL);
        torso.add(-6.2, 41.2, -7.8, 12.4, 3.6, 2.0, T_WHITE_SHADE);
        // Iconic tall sculpted white Mecha Head-Hood Crest rising right behind Wezaemon's Kabuto!
        torso.addRot(-4.6, 61.5, -1.0, 9.2, 11.2, 8.2, T_WHITE_ARMOR, -10, 0, 0, 0, 62.0, +2.0);
        torso.addRot(-3.4, 70.5, -1.8, 6.8, 4.0, 6.4, T_WHITE_SHADE, -10, 0, 0, 0, 62.0, +2.0);
        // HARDPOINT 3: Central Upper-Chest / Cockpit Hood Glowing Cyan Laser Cannon Core!
        torso.add(-2.8, 62.4, -3.2, 5.6, 2.6, 2.2, T_CANNON_GLOW);

        // TWO MASSIVE CURVED, HOOKED WHITE DORSAL WING-BINDERS (seamless curved arc matching image_1cdcfc.jpg!)
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            double wx = side * 10.5, wy = 61.0, wz = +8.5;
            // Lower broad angled wing base rising steeply upward-outward (rz = side * +22 -> swings +Y outward!)
            torso.addRot(isR ? -20.5 : +10.5, 60.0, +5.5, 10.0, 17.5, 4.6, T_WHITE_ARMOR,
                         -10, side * -12, side * +22, wx, wy, wz);
            // Mid sweeping dorsal binder arm curving gracefully outward (+38 deg)
            double mX = side * 16.8, mY = 76.2, mZ = +10.8;
            torso.addRot(isR ? -21.2 : +12.4, 75.0, +8.2, 8.8, 15.0, 4.2, T_WHITE_ARMOR,
                         -10, side * -12, side * +40, mX, mY, mZ);
            // Smooth curved outer canopy hook arching gracefully outward-downward at the peak!
            double tX = side * 26.0, tY = 87.2, tZ = +12.8;
            torso.addRot(isR ? -35.8 : +25.8, 84.8, +10.4, 10.0, 4.2, 4.2, T_WHITE_ARMOR,
                         -8, side * -12, side * -22, tX, tY, tZ);
            torso.addRot(isR ? -39.5 : +33.5, 81.2, +11.0, 6.0, 3.0, 3.4, T_WHITE_SHADE,
                         -8, side * -12, side * -42, side * 34.5, 83.8, tZ);
        }

        // 4 UNDULATING GLOWING CYAN-BLUE ENERGY CABLES RISING FROM UPPER BACK (3-segment organic waves + connector tips!)
        double[][] cables = {
                {-3.6, +4.2, -24.0, +16.0, -18.0, 1.00},
                {-1.2, +5.2, -10.0, +22.0,  -8.0, 1.12},
                {+1.2, +5.2, +12.0, -18.0, +14.0, 1.08},
                {+3.6, +4.2, +26.0, -14.0, +20.0, 0.94}
        };
        for (double[] cb : cables) {
            double bx = cb[0], by = 66.5, bz = cb[1];
            double s1 = 8.2 * cb[5], s2 = 8.6 * cb[5], s3 = 7.4 * cb[5];
            torso.addRot(bx - 0.62, by, bz - 0.62, 1.24, s1, 1.24, T_MECHA_CABLE_GLOW, -8, 0, cb[2], bx, by, bz);
            double x1 = bx + s1 * Math.sin(Math.toRadians(cb[2]));
            double y1 = by + s1 * Math.cos(Math.toRadians(cb[2]));
            double z1 = bz + s1 * Math.sin(Math.toRadians(8.0));
            torso.addRot(x1 - 0.58, y1 - 0.3, z1 - 0.58, 1.16, s2 + 0.3, 1.16, T_MECHA_CABLE_GLOW, -6, 0, cb[3], x1, y1, z1);
            double x2 = x1 + s2 * Math.sin(Math.toRadians(cb[3]));
            double y2 = y1 + s2 * Math.cos(Math.toRadians(cb[3]));
            double z2 = z1 + s2 * Math.sin(Math.toRadians(6.0));
            torso.addRot(x2 - 0.54, y2 - 0.3, z2 - 0.54, 1.08, s3 + 0.3, 1.08, T_MECHA_CABLE_GLOW, -4, 0, cb[4], x2, y2, z2);
            torso.addRot(x2 - 0.78, y2 + s3 - 0.2, z2 - 0.78, 1.56, 3.6, 1.56, T_TAIL_TIP, -4, 0, cb[4], x2, y2, z2);
        }
        bones.add(torso);

        // ─── 3. HARDPOINTS 1 & 2: LAYERED SHOULDER LASER CANNON PODS ───
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            Bone cannon = new Bone(isR ? "cannon_right" : "cannon_left", "mecha_torso", side * 21.5, 62.5, -1.5);
            cannon.addRot(isR ? -28.5 : +17.5, 58.0, -7.0, 11.0, 8.8, 13.5, T_WHITE_ARMOR,
                          0, side * -12, side * +18, side * 21.5, 62.5, -1.5);
            cannon.addRot(isR ? -26.0 : +19.5, 59.5, -12.5, 6.5, 5.2, 7.2, T_GUNMETAL,
                          0, side * -12, side * +18, side * 21.5, 62.5, -1.5);
            cannon.addRot(isR ? -24.8 : +20.8, 60.4, -13.6, 4.0, 3.4, 2.0, T_CANNON_GLOW,
                          0, side * -12, side * +18, side * 21.5, 62.5, -1.5);
            bones.add(cannon);
        }

        // ─── 4. LOCKED WEZAEMON SEATED VISIBLY IN OPEN CHEST COCKPIT (ZERO CLIPPING!) ───
        Bone pilotSeat = new Bone("pilot_wezaemon", "mecha_torso", 0, 46.5, -3.5);
        pilotSeat.add(-2.7, 45.2, -5.2, 5.4, 2.8, 3.6, T_BLACK_FRAME);
        pilotSeat.addCube(-2.7, 45.8, -5.9, 5.4, 2.4, 1.1, T_WHITE_ARMOR)
                 .faces(T_PELVIS_SLITS, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_SHADE, T_WHITE_ARMOR, T_WHITE_SHADE);
        pilotSeat.add(-1.6, 42.6, -6.1, 3.2, 3.4, 1.0, T_WHITE_ARMOR);
        for (int side = -1; side <= 1; side += 2) {
            boolean isR = (side < 0);
            pilotSeat.add(isR ? -3.6 : +1.0, 44.2, -8.8, 2.6, 2.6, 4.8, T_THIGH_RIBBED);
            pilotSeat.add(isR ? -3.9 : +0.9, 43.8, -9.4, 3.0, 3.0, 2.2, T_WHITE_ARMOR);
            pilotSeat.add(isR ? -3.3 : +1.3, 39.2, -9.0, 2.0, 4.8, 2.0, T_SPRING_STEEL);
        }
        bones.add(pilotSeat);
        addWezaemonUpperBody(bones, "pilot_wezaemon", "pilot_", 47.4, -3.5, false, false);
        // Wezaemon's sleek normal Mumei held cleanly at his right side angled diagonally across cockpit front without clipping!
        Bone pilotBlade = new Bone("pilot_mumei_blade", "pilot_right_forearm", -6.05, 42.8, -4.0);
        double pbx = -6.05, pby = 42.8, pbz = -4.0;
        double prx = +34.0, pry = +32.0, prz = -18.0;
        pilotBlade.addRot(pbx - 0.30, pby - 0.42, pbz - 1.8, 0.60, 0.84, 8.4, T_TSUKA_WRAP, prx, pry, prz, pbx, pby, pbz);
        pilotBlade.addRot(pbx - 0.78, pby - 0.96, pbz - 2.35, 1.56, 1.92, 0.24, T_BRONZE_TSUBA, prx, pry, prz, pbx, pby, pbz);
        pilotBlade.addRot(pbx - 0.22, pby - 0.50, pbz - 3.30, 0.44, 1.00, 0.92, T_BRONZE_TSUBA, prx, pry, prz, pbx, pby, pbz);
        pilotBlade.addRotCube(pbx - 0.14, pby - 0.48, pbz - 27.6, 0.28, 0.92, 24.4, T_MUMEI_DARK_BLADE, prx, pry, prz, pbx, pby, pbz)
                  .faces(T_BLADE_EDGE, T_GUNMETAL, T_MUMEI_DARK_BLADE, T_MUMEI_DARK_BLADE, T_GUNMETAL, T_BLADE_EDGE);
        bones.add(pilotBlade);

        // ─── 5. MASSIVE LAYERED SHOULDER PAULDRONS + CONTINUOUS ARTICULATED MECHA RIGHT ARM + COLOSSAL NODACHI ───
        // For cubes BELOW pivot (-Y): rz > 0 swings -Y toward -X (OUTWARD on Right Arm!), rz < 0 swings -Y toward +X (OUTWARD on Left Arm!)
        Bone mArmR = new Bone("mecha_right_arm", "mecha_torso", -18.5, 56.0, 0.0);
        // Massive multi-layered bulbous white shoulder pauldron (image_1cdcfc.jpg!)
        mArmR.addRot(-30.5, 51.5, -6.5, 13.0, 11.2, 13.0, T_WHITE_ARMOR, 0, -10, -14, -18.5, 56.0, 0.0);
        mArmR.addRot(-35.0, 54.5, -5.2, 8.6, 7.6, 10.4, T_WHITE_SHADE, 0, -10, -22, -18.5, 56.0, 0.0);
        // Heavy dark mechanical upper-arm actuator angling smoothly OUTWARD-DOWNWARD (+26 deg -> elbow at (-27.8, 43.2, 0))!
        double shRX = -22.2, shRY = 54.5, shRZ = 0.0;
        mArmR.addRot(shRX - 3.5, shRY - 13.2, shRZ - 3.5, 7.0, 13.4, 7.0, T_BLACK_FRAME, 0, 0, +26, shRX, shRY, shRZ);
        double elRX = shRX - 12.6 * Math.sin(Math.toRadians(26.0)); // -27.72
        double elRY = shRY - 12.6 * Math.cos(Math.toRadians(26.0)); // 43.18
        // Sculpted white elbow joint & massive armored forearm gauntlet angling cleanly OUTWARD-FORWARD to fist!
        mArmR.add(elRX - 3.6, elRY - 3.2, -3.6, 7.2, 6.4, 7.2, T_BLACK_FRAME);
        mArmR.addRot(elRX - 4.4, elRY - 12.8, -4.4, 8.8, 13.2, 8.8, T_WHITE_ARMOR, -16, 0, +32, elRX, elRY, 0.0);
        double gripX = elRX - 12.2 * Math.sin(Math.toRadians(32.0)); // -34.18
        double gripY = elRY - 12.2 * Math.cos(Math.toRadians(32.0)); // 32.83
        double gripZ = -3.4;
        // Clenched armored mecha grip fist flush at the exact wrist endpoint!
        mArmR.add(gripX - 3.4, gripY - 3.2, gripZ - 3.4, 6.8, 6.4, 6.8, T_GUNMETAL);
        mArmR.add(gripX - 3.8, gripY - 2.6, gripZ - 3.8, 7.6, 4.2, 2.2, T_WHITE_ARMOR);
        bones.add(mArmR);

        // COLOSSAL MECHA-SCALE NODACHI (`mecha_mumei`, sweeping diagonally ACROSS FRONT OF MECHA matching image_1cdcfc.jpg!)
        Bone mBlade = new Bone("mecha_mumei", "mecha_right_arm", gripX, gripY, gripZ);
        // brz = -48 deg swings -Y blade dramatically INWARD-DOWNWARD (+X, -Y) across the front of the mecha legs!
        double brx = -14.0, bry = +12.0, brz = -48.0;
        // Long armored two-handed mecha tsuka extending up-left past right grip
        mBlade.addRot(gripX - 1.35, gripY - 3.0, gripZ - 1.35, 2.7, 21.5, 2.7, T_TSUKA_WRAP, brx, bry, brz, gripX, gripY, gripZ);
        mBlade.addRot(gripX - 1.65, gripY + 18.2, gripZ - 1.65, 3.3, 2.4, 3.3, T_WHITE_SHADE, brx, bry, brz, gripX, gripY, gripZ);
        // Sculpted circular dark-and-silver mecha tsuba guard
        mBlade.addRot(gripX - 3.8, gripY - 5.2, gripZ - 3.8, 7.6, 2.2, 7.6, T_GUNMETAL, brx, bry, brz, gripX, gripY, gripZ);
        mBlade.addRot(gripX - 4.2, gripY - 4.8, gripZ - 4.2, 8.4, 1.0, 8.4, T_WHITE_SHADE, brx, bry, brz, gripX, gripY, gripZ);
        // Ultra-long 76px gleaming razor-curved mecha nodachi blade cleaving diagonally across the front!
        mBlade.addRot(gripX - 0.95, gripY - 44.0, gripZ - 2.2, 1.9, 39.2, 3.8, T_BLADE_STEEL, brx, bry, brz, gripX, gripY, gripZ);
        mBlade.addRot(gripX - 0.65, gripY - 44.0, gripZ - 3.1, 1.3, 39.2, 1.1, T_BLADE_EDGE,  brx, bry, brz, gripX, gripY, gripZ);
        mBlade.addRot(gripX - 0.85, gripY - 76.5, gripZ - 1.9, 1.7, 33.2, 3.2, T_BLADE_STEEL, brx, bry, brz, gripX, gripY, gripZ);
        mBlade.addRot(gripX - 0.55, gripY - 78.0, gripZ - 2.7, 1.1, 34.7, 1.0, T_BLADE_EDGE,  brx, bry, brz, gripX, gripY, gripZ);
        // SLEEK SWIRLING PURPLE-PINK SLASH ENERGY CRESCENTS orbiting the upper blade (octagonal arc ribbons, ZERO boxy square!)
        for (int seg = 0; seg < 6; seg++) {
            double ang = seg * 60.0;
            double rad = 7.4;
            double ox = Math.cos(Math.toRadians(ang)) * rad;
            double oz = Math.sin(Math.toRadians(ang)) * rad;
            mBlade.addRot(gripX + ox - 3.4, gripY - 12.6 + (seg % 2) * 1.4, gripZ + oz - 0.45,
                          6.8, 0.95, 0.95, T_PINK_SLASH_AURA, brx, bry + ang, brz, gripX, gripY, gripZ);
        }
        // Two sharp diagonal purple-pink plasma energy streaks trailing off the blade edge!
        mBlade.addRot(gripX - 11.5, gripY - 16.5, gripZ - 1.4, 23.0, 0.9, 1.4, T_PINK_SLASH_AURA, brx - 8, bry + 18, brz + 12, gripX, gripY, gripZ);
        mBlade.addRot(gripX - 8.5,  gripY - 22.0, gripZ - 1.2, 17.0, 0.8, 1.2, T_PINK_SLASH_AURA, brx + 6, bry - 14, brz - 8,  gripX, gripY, gripZ);
        bones.add(mBlade);

        // ─── 6. MASSIVE LAYERED SHOULDER PAULDRON + CONTINUOUS ARTICULATED MECHA LEFT ARM + OPEN SPLAYED CLAW HAND ───
        Bone mArmL = new Bone("mecha_left_arm", "mecha_torso", +18.5, 56.0, 0.0);
        mArmL.addRot(+17.5, 51.5, -6.5, 13.0, 11.2, 13.0, T_WHITE_ARMOR, 0, +10, +14, +18.5, 56.0, 0.0);
        mArmL.addRot(+26.4, 54.5, -5.2, 8.6, 7.6, 10.4, T_WHITE_SHADE, 0, +10, +22, +18.5, 56.0, 0.0);
        double shLX = +22.2, shLY = 54.5, shLZ = 0.0;
        mArmL.addRot(shLX - 3.5, shLY - 13.2, shLZ - 3.5, 7.0, 13.4, 7.0, T_BLACK_FRAME, 0, 0, -26, shLX, shLY, shLZ);
        double elLX = shLX + 12.6 * Math.sin(Math.toRadians(26.0)); // +27.72
        double elLY = shLY - 12.6 * Math.cos(Math.toRadians(26.0)); // 43.18
        mArmL.add(elLX - 3.6, elLY - 3.2, -3.6, 7.2, 6.4, 7.2, T_BLACK_FRAME);
        mArmL.addRot(elLX - 4.4, elLY - 12.8, -4.4, 8.8, 13.2, 8.8, T_WHITE_ARMOR, -16, 0, -32, elLX, elLY, 0.0);
        double palmX = elLX + 12.2 * Math.sin(Math.toRadians(32.0)); // +34.18
        double palmY = elLY - 12.2 * Math.cos(Math.toRadians(32.0)); // 32.83
        double palmZ = -3.4;
        mArmL.add(palmX - 3.4, palmY - 3.0, palmZ - 3.2, 6.8, 5.8, 6.4, T_GUNMETAL);
        mArmL.add(palmX - 3.6, palmY - 2.4, palmZ - 3.8, 7.2, 4.4, 1.8, T_WHITE_ARMOR);
        double[] fRolls = {-12, -28, -44, -58};
        for (int f = 0; f < 4; f++) {
            double fz = palmZ - 2.2 + f * 1.45;
            mArmL.addRot(palmX - 0.6, palmY - 8.2, fz, 1.6, 6.2, 1.4, T_WHITE_SHADE, -8, 0, fRolls[f], palmX, palmY - 2.4, fz + 0.7);
        }
        mArmL.addRot(palmX - 3.6, palmY - 6.8, palmZ - 3.2, 1.7, 5.2, 1.7, T_WHITE_ARMOR, -18, 0, +28, palmX - 2.4, palmY - 2.0, palmZ - 2.4);
        bones.add(mArmL);

        // ─── 7. HEROIC ARMORED BIPEDAL MECHA LEGS WITH KNEE & FLARED SHIN PLATES (38px TALL!) ───
        addMechaLeg(bones, "mecha_leg_r", -8.8);
        addMechaLeg(bones, "mecha_leg_l", +8.8);

        return bones;
    }

    static void addMechaLeg(List<Bone> bones, String name, double px) {
        double s = px < 0 ? -1.0 : 1.0;
        boolean isR = (s < 0);
        Bone leg = new Bone(name, "mecha_pelvis", px, 37.5, 0);
        // Slight heroic wide A-stance offset (hip ±8.8 -> knee ±10.8 -> foot ±12.2)
        double kx = px + s * 2.0;
        double fx = px + s * 3.2;

        // 1. Broad Sculpted White-and-Black Mecha Thigh Armor (Y = 23.0 .. 37.5)
        leg.addRot(px - 4.2, 23.0, -4.4, 8.4, 14.8, 8.8, T_BLACK_FRAME, 0, 0, s * -8, px, 37.5, 0);
        leg.addRot(px - 5.0, 24.0, -5.4, 10.0, 12.8, 6.6, T_WHITE_ARMOR, 0, 0, s * -8, px, 37.5, 0);
        leg.addRot(isR ? (px - 5.8) : (px + 3.6), 24.8, -4.0, 2.2, 10.8, 7.6, T_WHITE_SHADE, 0, 0, s * -8, px, 37.5, 0);

        // 2. Sculpted Pointed Angular Mecha Knee Shield & Dark Actuator Joint (Y = 18.0 .. 25.0)
        leg.add(kx - 3.4, 18.8, -4.0, 6.8, 5.4, 8.0, T_BLACK_FRAME);
        leg.addRot(kx - 4.2, 18.2, -6.8, 8.4, 7.6, 3.6, T_WHITE_ARMOR, -10, 0, 0, kx, 22.0, -4.5);
        leg.addRot(kx - 2.6, 24.4, -7.2, 5.2, 3.2, 2.2, T_WHITE_SHADE, -16, 0, 0, kx, 22.0, -4.5);

        // 3. Dramatic Flared Asymmetric White Shin & Outer Calf Armor Plates (image_1cdcfc.jpg, Y = 4.2 .. 20.0!)
        leg.addRot(kx - 4.0, 4.4, -4.6, 8.0, 15.6, 9.2, T_WHITE_ARMOR, 0, 0, s * -4, kx, 20.0, 0);
        // Sculpted flared outer calf wing-guard
        leg.addRot(isR ? (kx - 7.4) : (kx + 3.2), 6.0, -3.4, 4.2, 13.6, 8.2, T_WHITE_ARMOR,
                   0, 0, s * -16, kx + s * 3.4, 19.5, 0);
        leg.addRot(isR ? (kx - 5.6) : (kx + 2.8), 8.2, +3.6, 2.8, 10.6, 3.2, T_BLACK_FRAME,
                   +8, 0, s * -6, kx, 19.5, +3.6);
        leg.add(kx - 2.0, 9.8, +5.4, 4.0, 3.0, 1.2, T_CYAN_GLOW); // rear calf thruster glow

        // 4. Tapered Sharp Armored White Mecha Foot & Heel Spur (Y = 0.0 .. 4.6)
        leg.add(fx - 3.6, 0.0, -6.8, 7.2, 3.6, 12.4, T_GUNMETAL);
        leg.addRot(fx - 3.2, 1.4, -8.2, 6.4, 2.8, 6.2, T_WHITE_ARMOR, +14, 0, 0, fx, 3.6, -4.2);
        leg.add(fx - 2.4, 0.0, +4.4, 4.8, 2.6, 2.8, T_WHITE_SHADE); // rear heel spur
        bones.add(leg);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 5. MUMEI PLAYER ITEM MODEL (`geo/item/mumei.geo.json`) — RAZOR-SLEEK 12-SEGMENT CURVED NODACHI
    // ═════════════════════════════════════════════════════════════════════════
    static List<Bone> buildMumeiItem() {
        List<Bone> bones = new ArrayList<>();
        bones.add(new Bone("root", null, 0, 0, 0));
        Bone hilt = new Bone("hilt", "root", 0, 0, 0);
        // Gently curved slender oval tsuka handle (`-6.2 .. +3.1`, matching Muramasa's authentic katana profile!)
        for (int i = 0; i < 3; i++) {
            double t0 = i / 3.0, t1 = (i + 1) / 3.0;
            double yTop = 3.0 - t0 * 9.0, yBot = 3.0 - t1 * 9.0;
            double zTop = 0.45 * Math.pow(t0, 1.35), zBot = 0.45 * Math.pow(t1, 1.35);
            double ym = (yTop + yBot) * 0.5, zm = (zTop + zBot) * 0.5;
            double yLen = Math.hypot(yTop - yBot, zBot - zTop) + 0.16;
            // Below pivot (-Y), positive X rot tilts bottom toward +Z!
            double pitch = +Math.toDegrees(Math.atan2(zBot - zTop, yTop - yBot));
            hilt.addRot(-0.33, ym - yLen * 0.5, zm - 0.45, 0.66, yLen, 0.90, T_TSUKA_WRAP, pitch, 0, 0, 0, ym, zm);
        }
        // Sculpted antique bronze kashira pommel & fuchi collar + thin gleaming seppa washers
        hilt.add(-0.38, -6.35, +0.02, 0.76, 0.55, 0.96, T_BRONZE_TSUBA);
        hilt.add(-0.37, +2.78, -0.49, 0.74, 0.44, 0.98, T_BRONZE_TSUBA);
        hilt.add(-0.44, +3.16, -0.58, 0.88, 0.14, 1.16, T_WHITE_SHADE);
        hilt.add(-0.44, +3.54, -0.58, 0.88, 0.14, 1.16, T_WHITE_SHADE);
        // SLEEK PAPER-THIN OCTAGONAL ORNATE SAMURAI TSUBA (0.26px thin!)
        hilt.add(-0.80, +3.30, -1.08, 1.60, 0.24, 2.16, T_BLACK_FRAME);
        hilt.addRot(-0.78, +3.29, -0.78, 1.56, 0.26, 1.56, T_BRONZE_TSUBA, 0, 45.0, 0, 0, 3.42, 0);
        hilt.add(-0.88, +3.33, -0.94, 1.76, 0.18, 1.88, T_BRONZE_TSUBA);
        hilt.add(-0.56, +3.28, -0.76, 1.12, 0.28, 1.52, T_GUNMETAL);
        // Tapered bronze habaki blade collar
        hilt.add(-0.25, +3.66, -0.54, 0.50, 0.98, 1.08, T_BRONZE_TSUBA);
        bones.add(hilt);

        Bone blade = new Bone("blade", "root", 0, 4.6, 0);
        // 10-SEGMENT SMOOTH CONTINUOUS CURVED RAZOR-THIN NODACHI BLADE (`+4.6 .. +42.8`, vertical wavy hamon!)
        int segs = 10;
        double startY = 4.60;
        double mainLen = 33.4;
        for (int i = 0; i < segs; i++) {
            double t0 = i / (double) segs;
            double t1 = (i + 1) / (double) segs;
            double tm = (t0 + t1) * 0.5;
            double y0 = startY + t0 * mainLen;
            double y1 = startY + t1 * mainLen;
            double z0 = 2.40 * Math.pow(t0, 1.78);
            double z1 = 2.40 * Math.pow(t1, 1.78);
            double ym = (y0 + y1) * 0.5;
            double zm = (z0 + z1) * 0.5;
            double segLen = Math.hypot(y1 - y0, z1 - z0) + 0.18;
            // For +Y vectors, NEGATIVE X rotation tilts +Y smoothly back toward +Z!
            double slopeDeg = -Math.toDegrees(Math.atan2(z1 - z0, y1 - y0));
            double thick = 0.26 - 0.07 * tm;
            double width = 1.00 - 0.24 * tm;
            blade.addRotCube(-thick * 0.5, ym - segLen * 0.5, zm - width * 0.5, thick, segLen, width,
                             T_MUMEI_VERT_BLADE, slopeDeg, 0, 0, 0, ym, zm)
                 .faces(T_BLADE_EDGE, T_GUNMETAL, T_MUMEI_VERT_BLADE, T_MUMEI_VERT_BLADE, T_BLADE_EDGE, T_GUNMETAL);
        }
        // 3-step beveled needle-sharp kissaki tip
        double curY = startY + mainLen, curZ = 2.40;
        double kSlope = -Math.toDegrees(Math.atan2(2.40 * 1.78 / mainLen, 1.0));
        double[] kLens   = {1.9, 1.6, 1.4};
        double[] kWidths = {0.68, 0.42, 0.18};
        double[] kThicks = {0.18, 0.14, 0.10};
        for (int k = 0; k < 3; k++) {
            double ang = kSlope - k * 2.2;
            double dy = kLens[k] * Math.cos(Math.toRadians(-ang));
            double dz = kLens[k] * Math.sin(Math.toRadians(-ang));
            double ym = curY + dy * 0.5;
            double zm = curZ + dz * 0.5 + k * 0.06;
            blade.addRotCube(-kThicks[k] * 0.5, ym - (kLens[k] + 0.14) * 0.5, zm - kWidths[k] * 0.5,
                             kThicks[k], kLens[k] + 0.14, kWidths[k], T_MUMEI_VERT_BLADE, ang, 0, 0, 0, ym, zm)
                 .faces(T_BLADE_EDGE, T_GUNMETAL, T_MUMEI_VERT_BLADE, T_MUMEI_VERT_BLADE, T_BLADE_EDGE, T_GUNMETAL);
            curY += dy;
            curZ += dz;
        }
        bones.add(blade);
        return bones;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 6. 2D ITEM ICONS (`kirin_core.png` & `tombguard_incense.png`)
    // ═════════════════════════════════════════════════════════════════════════
    static void buildItemIcons() throws Exception {
        // 32x32 Kirin Core (Divine-Era White-Gold-Cyan Reactor Core)
        BufferedImage core = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                double dx = x - 15.5, dy = y - 15.5;
                double d = Math.hypot(dx, dy);
                double man = Math.abs(dx) + Math.abs(dy);
                if (d < 5.2) {
                    int b = (int) (255);
                    int g = (int) (230 + 25 * (1.0 - d / 5.2));
                    int r = (int) (130 + 125 * (1.0 - d / 5.2));
                    core.setRGB(x, y, pack(r, g, b));
                } else if (d < 7.5) {
                    core.setRGB(x, y, pack(28, 36, 52));
                } else if (man < 13.5 && (Math.abs(dx) < 9.5 || Math.abs(dy) < 9.5)) {
                    boolean trim = (Math.abs(dx) < 1.8 || Math.abs(dy) < 1.8);
                    core.setRGB(x, y, trim ? pack(72, 232, 255) : pack(232, 238, 246));
                } else if (man < 14.8 && (Math.abs(dx) < 10.5 && Math.abs(dy) < 10.5)) {
                    core.setRGB(x, y, pack(42, 52, 68));
                }
            }
        }
        ImageIO.write(core, "PNG", ASSETS.resolve("textures\\item\\kirin_core.png").toFile());

        // 32x32 Tombguard Incense (Ornate Black-Gold Ceremonial Incense Burner with Cyan-Mint Smoke!)
        BufferedImage inc = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = inc.createGraphics();
        g.setColor(new Color(0, 0, 0, 0));
        g.fillRect(0, 0, 32, 32);
        // Ceremonial black-and-white bowl
        g.setColor(new Color(32, 38, 52));
        g.fillRoundRect(7, 19, 18, 9, 6, 6);
        g.setColor(new Color(224, 232, 242));
        g.fillRect(6, 18, 20, 3);
        g.setColor(new Color(196, 168, 98));
        g.fillRect(10, 27, 12, 3);
        // 3 glowing incense sticks
        g.setColor(new Color(148, 36, 48));
        g.fillRect(15, 11, 2, 8);
        g.fillRect(11, 13, 2, 6);
        g.fillRect(19, 13, 2, 6);
        // Glowing ember tips & swirling mint-cyan spirit smoke
        g.setColor(new Color(92, 245, 255));
        g.fillRect(15, 9, 2, 2);
        g.fillRect(11, 11, 2, 2);
        g.fillRect(19, 11, 2, 2);
        g.setColor(new Color(136, 217, 200, 220));
        g.fillRect(14, 6, 3, 2);
        g.fillRect(16, 4, 3, 2);
        g.fillRect(13, 2, 4, 2);
        g.setColor(new Color(160, 242, 255, 175));
        g.fillRect(10, 8, 2, 2);
        g.fillRect(20, 7, 2, 2);
        g.dispose();
        ImageIO.write(inc, "PNG", ASSETS.resolve("textures\\item\\tombguard_incense.png").toFile());
    }

    static String emptyAnimJson(String animName) {
        return "{\n  \"format_version\": \"1.8.0\",\n  \"animations\": {\n    \"" + animName
                + "\": {\n      \"loop\": true,\n      \"animation_length\": 1.0,\n      \"bones\": {}\n    }\n  }\n}\n";
    }

    public static void main(String[] args) throws Exception {
        // 1. Textures & Glowmasks (refresh Mumei forged wavy hamon & sleek blade on Wezaemon, Kirin & Mumei item!)
        buildAtlas(ASSETS.resolve("textures\\entity\\wezaemon_boss.png"),
                   ASSETS.resolve("textures\\entity\\wezaemon_boss_glowmask.png"));
        buildAtlas(ASSETS.resolve("textures\\entity\\kirin_steed.png"),
                   ASSETS.resolve("textures\\entity\\kirin_steed_glowmask.png"));
        buildAtlas(ASSETS.resolve("textures\\entity\\kirin_golem.png"),
                   ASSETS.resolve("textures\\entity\\kirin_golem_glowmask.png"));
        buildAtlas(ASSETS.resolve("textures\\item\\mumei.png"),
                   ASSETS.resolve("textures\\item\\mumei_glowmask.png"));
        buildItemIcons();

        // 2. Entity Geo JSONs (Wezaemon body/armor 100% unchanged — ONLY Mumei nodachi upgraded!)
        Path geoEnt = ASSETS.resolve("geo\\entity");
        Files.createDirectories(geoEnt);
        Files.writeString(geoEnt.resolve("wezaemon_boss.geo.json"),
                emitGeo("geometry.wezaemon_boss", 3.5, 4.5, 1.8, buildWezaemonSolo()));
        Files.writeString(geoEnt.resolve("kirin_steed.geo.json"),
                emitGeo("geometry.kirin_steed", 5.5, 5.5, 2.2, buildKirinSteed()));
        Files.writeString(geoEnt.resolve("kirin_centaur.geo.json"),
                emitGeo("geometry.kirin_centaur", 5.5, 6.5, 2.8, buildKirinCentaur()));
        Files.writeString(geoEnt.resolve("kirin_mecha.geo.json"),
                emitGeo("geometry.kirin_mecha", 8.0, 9.0, 4.2, buildKirinMecha()));

        // 3. Item Geo JSON
        Path geoItem = ASSETS.resolve("geo\\item");
        Files.createDirectories(geoItem);
        Files.writeString(geoItem.resolve("mumei.geo.json"),
                emitGeo("geometry.mumei", 3.0, 4.5, 1.2, buildMumeiItem()));

        // 4. Procedural-driven GeckoLib Animation stubs (0 bone drift!)
        Path animEnt = ASSETS.resolve("animations\\entity");
        Files.createDirectories(animEnt);
        Files.writeString(animEnt.resolve("wezaemon_boss.animation.json"), emptyAnimJson("idle"));
        Files.writeString(animEnt.resolve("kirin_steed.animation.json"), emptyAnimJson("idle"));
        Files.writeString(animEnt.resolve("kirin_centaur.animation.json"), emptyAnimJson("idle"));
        Files.writeString(animEnt.resolve("kirin_mecha.animation.json"), emptyAnimJson("idle"));
        Path animItem = ASSETS.resolve("animations\\item");
        Files.createDirectories(animItem);
        Files.writeString(animItem.resolve("mumei.animation.json"), emptyAnimJson("idle"));

        // 5. Item Model JSONs
        Path modelsItem = ASSETS.resolve("models\\item");
        Files.createDirectories(modelsItem);
        Files.writeString(modelsItem.resolve("mumei.json"),
                "{\n  \"parent\": \"builtin/entity\",\n  \"gui_light\": \"front\",\n  \"textures\": { \"particle\": \"abyssalrpg:item/mumei\" }\n}\n");
        Files.writeString(modelsItem.resolve("kirin_core.json"),
                "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": { \"layer0\": \"abyssalrpg:item/kirin_core\" }\n}\n");
        Files.writeString(modelsItem.resolve("tombguard_incense.json"),
                "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": { \"layer0\": \"abyssalrpg:item/tombguard_incense\" }\n}\n");
        Files.writeString(modelsItem.resolve("wezaemon_spawn_egg.json"),
                "{\n  \"parent\": \"minecraft:item/template_spawn_egg\"\n}\n");

        System.out.println("Successfully built ALL Wezaemon + Kirin (3-Form) + Mumei 3D assets!");
    }
}

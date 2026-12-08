import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates high-detail 3D GeckoLib 4.8.3 assets for **Băng Hồn Cổ Kiếm (`abyssalrpg:frost_soul_sword`)**
 * strictly adhering to `minecraft-high-detail-craft`:
 *  - True 3D diamond-section blade (central thick spine + thin beveled edges + 4 pairs of reverse-barbed 3D serrations)
 *  - Raised Frost Rune strip offset >= 0.025 px off spine (zero Z-fighting!)
 *  - 3D sculpted Grey-Steel Skull Crossguard with recessed brow + twin glowing ice-blue eyes + upward blade spear-clasp
 *  - Articulated 3-segment curved Upper Ice-White Horns & 3-segment angular Lower Dark-Steel Horns
 *  - Octagonal dark-brown leather grip with 3 raised silver-steel rings & faceted grooved steel spherical pommel
 *  - Hilt-to-Palm locked at Y = 0 (grip centered immediately below crossguard)
 *  - 128x128 pixel-art model texture with grain, AO shadows & 15-25% edge highlights
 *  - Strict selective 128x128 `_glowmask.png` (ONLY blade runes, skull eyes, and upper ice horn edge highlights!)
 *  - 64x64 crisp GUI icon, 256x256 Bagua Sword-Formation circle, and 128x128 Crescent Ice Slash texture!
 */
public final class BuildFrostSwordAssets {
    private static final Path ASSETS = Path.of("c:\\Users\\Admin\\Desktop\\mod\\mod-rpg\\src\\main\\resources\\assets\\abyssalrpg");
    private static final int TEX = 128;

    // 128x128 Atlas UV Swatches [u, v, w, h] — non-overlapping with 2px padding & uniform texel density!
    private static final int[] UV_BLADE_SPINE  = {  2,   2, 20, 28}; // Gleaming ice-silver central ridge (#E6F0F2 -> #B8CBD1)
    private static final int[] UV_BLADE_BEVEL  = { 26,   2, 20, 28}; // Sharp beveled cutting edge (#B8CBD1 -> #7A8F99 -> #2B323A)
    private static final int[] UV_BLADE_TIP    = { 50,   2, 20, 28}; // Sleek tapered upper blade (#EEF7FA -> #9FB5C0)
    private static final int[] UV_SERRATION    = { 74,   2, 16, 16}; // Razor-edged barbed serration tooth
    private static final int[] UV_RUNE_STRIP   = { 94,   2, 16, 56}; // Raised Ancient Frost Rune script (GLOWS!)
    private static final int[] UV_SKULL_FRONT  = {  2,  34, 24, 24}; // Sculpted 3D steel skull face with recessed eyes (EYES GLOW!)
    private static final int[] UV_SKULL_STEEL  = { 30,  34, 20, 20}; // Cold shaded steel (#8E9BA8 -> #525C68 -> #36414E)
    private static final int[] UV_SKULL_EYE    = { 54,  34, 12, 12}; // Deeply inset glowing ice-blue eye (#5CE1FF -> #A8F5FF, GLOWS!)
    private static final int[] UV_LOWER_HORN   = { 70,  34, 20, 20}; // Dark cold-steel lower horn segments (NO GLOW)
    private static final int[] UV_UPPER_HORN   = {  2,  62, 22, 22}; // Luminous ice-white upper horn (#DCF6FF -> #74E3FF, RIM GLOWS!)
    private static final int[] UV_LEATHER_GRIP = { 28,  62, 20, 24}; // Textured dark-brown leather grip (#4A352A -> #2E2019, NO GLOW)
    private static final int[] UV_SILVER_RING  = { 52,  62, 18, 12}; // Polished silver-steel grip rings (#D5E2EA -> #7C8D9B, NO GLOW)
    private static final int[] UV_POMMEL_STEEL = { 74,  62, 20, 20}; // Grooved faceted cold-steel spherical pommel (NO GLOW)

    private static final class Cube {
        final double ox, oy, oz, sx, sy, sz;
        final double rx, ry, rz, px, py, pz;
        final boolean hasRot;
        final int[] uv;

        Cube(double ox, double oy, double oz, double sx, double sy, double sz, int[] uv) {
            this(ox, oy, oz, sx, sy, sz, 0, 0, 0, 0, 0, 0, false, uv);
        }

        Cube(double ox, double oy, double oz, double sx, double sy, double sz,
             double rx, double ry, double rz, double px, double py, double pz, int[] uv) {
            this(ox, oy, oz, sx, sy, sz, rx, ry, rz, px, py, pz, true, uv);
        }

        private Cube(double ox, double oy, double oz, double sx, double sy, double sz,
                     double rx, double ry, double rz, double px, double py, double pz, boolean hasRot, int[] uv) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.rx = rx; this.ry = ry; this.rz = rz;
            this.px = px; this.py = py; this.pz = pz;
            this.hasRot = hasRot;
            this.uv = uv;
        }
    }

    private static final class Bone {
        final String name;
        final String parent;
        final double px, py, pz;
        final List<Cube> cubes = new ArrayList<>();

        Bone(String name, String parent, double px, double py, double pz) {
            this.name = name;
            this.parent = parent;
            this.px = px;
            this.py = py;
            this.pz = pz;
        }

        Bone add(Cube c) {
            this.cubes.add(c);
            return this;
        }
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(ASSETS.resolve("geo/item"));
        Files.createDirectories(ASSETS.resolve("animations/item"));
        Files.createDirectories(ASSETS.resolve("models/item"));
        Files.createDirectories(ASSETS.resolve("textures/item"));
        Files.createDirectories(ASSETS.resolve("textures/vfx"));

        writeGeoModel();
        writeAnimationJson();
        writeItemModelJson();
        writeModelTextures();
        writeGuiIconTexture();
        writeFormationCircleTexture();
        writeSlashArcTexture();

        System.out.println("SUCCESS: Generated all Băng Hồn Cổ Kiếm (frost_soul_sword) 3D assets & textures!");
    }

    // =========================================================================
    // 1. GECKOLIB 4.8.3 3D MODEL (frost_soul_sword.geo.json)
    //    Axis Check: GeckoLib +Y UP (blade tip at +30.5), Hilt-to-Palm at Y = 0!
    //    Blade face faces ±X (broad flat along Z), cutting edges along ±Z!
    // =========================================================================
    private static void writeGeoModel() throws IOException {
        List<Bone> bones = new ArrayList<>();

        // Root locked at Hilt-to-Palm (Y = 0)
        bones.add(new Bone("root", null, 0, 0, 0));

        // 1A. Grip (Y = -6.0 .. +0.3): Octagonal dark-brown leather + 3 raised silver-steel rings!
        Bone grip = new Bone("grip", "root", 0, -2.8, 0);
        grip.add(new Cube(-0.56, -6.0, -0.74, 1.12, 6.3, 1.48, UV_LEATHER_GRIP));
        grip.add(new Cube(-0.74, -6.0, -0.56, 1.48, 6.3, 1.12, UV_LEATHER_GRIP));
        // 3 raised 3D silver-steel collar rings dividing the grip into segments
        for (double ry : new double[]{-5.45, -3.15, -0.85}) {
            grip.add(new Cube(-0.84, ry, -0.94, 1.68, 0.58, 1.88, UV_SILVER_RING));
            grip.add(new Cube(-0.94, ry + 0.08, -0.82, 1.88, 0.42, 1.64, UV_SILVER_RING));
        }
        bones.add(grip);

        // 1B. Pommel (Y = -8.4 .. -5.9): Faceted grooved spherical steel pommel (rounded 3D multi-cube sphere!)
        Bone pommel = new Bone("pommel", "grip", 0, -7.1, 0);
        pommel.add(new Cube(-1.05, -8.15, -1.05, 2.10, 2.10, 2.10, UV_POMMEL_STEEL));
        pommel.add(new Cube(-1.26, -7.75, -0.78, 2.52, 1.30, 1.56, UV_POMMEL_STEEL));
        pommel.add(new Cube(-0.78, -7.75, -1.26, 1.56, 1.30, 2.52, UV_POMMEL_STEEL));
        pommel.add(new Cube(-0.80, -8.40, -0.80, 1.60, 2.55, 1.60, UV_SILVER_RING));
        // Grooved diagonal steel accent ridge
        pommel.add(new Cube(-1.12, -7.45, -1.12, 2.24, 0.70, 2.24, 0, 45, 0, 0, -7.10, 0, UV_SKULL_STEEL));
        bones.add(pommel);

        // 1C. Crossguard Core (Y = +0.2 .. +5.8): Sculpted 3D Grey-Steel Skull Emblem + Recessed Brow + Twin Ice Eyes + Blade Spear-Clasp!
        Bone guard = new Bone("crossguard_core", "root", 0, 2.0, 0);
        // Collar bolster transitioning from grip into crossguard
        guard.add(new Cube(-1.05, 0.15, -1.45, 2.10, 0.85, 2.90, UV_SKULL_STEEL));
        // Main 3D Skull Cranium (sculpted multi-layer block, broad faces on ±X)
        guard.add(new Cube(-1.18, 1.00, -1.22, 2.36, 2.55, 2.44, UV_SKULL_FRONT));
        guard.add(new Cube(-1.00, 3.35, -1.05, 2.00, 0.70, 2.10, UV_SKULL_STEEL));
        // Projecting 3D Brow Ridge overhanging recessed eye sockets (both ±X sides!)
        guard.add(new Cube(-1.36, 2.55, -1.32, 2.72, 0.56, 2.64, UV_SKULL_STEEL));
        // Sculpted Cheekbone & Narrow Lower Skull Jaw
        guard.add(new Cube(-1.28, 1.45, -1.26, 2.56, 0.52, 2.52, UV_SKULL_STEEL));
        guard.add(new Cube(-0.96, 0.72, -0.82, 1.92, 0.90, 1.64, UV_SKULL_STEEL));
        // Nasal bridge dividing eye sockets
        guard.add(new Cube(-1.32, 1.85, -0.24, 2.64, 0.78, 0.48, UV_SKULL_STEEL));
        // Twin Recessed Glowing Ice-Blue Eyes set cleanly INSIDE the brow overhang (both ±X faces, 0.04px proud of recessed cheek, 0.10px tucked under brow!)
        guard.add(new Cube(-1.24, 1.98, -0.96, 2.48, 0.54, 0.58, UV_SKULL_EYE));
        guard.add(new Cube(-1.24, 1.98, +0.38, 2.48, 0.54, 0.58, UV_SKULL_EYE));
        // Pointed Central Steel Crown-Clasp rising sharply onto the blade root (Y = +3.8 .. +6.2)
        guard.add(new Cube(-0.88, 3.80, -0.88, 1.76, 1.40, 1.76, UV_SKULL_STEEL));
        guard.add(new Cube(-0.74, 4.95, -0.58, 1.48, 0.95, 1.16, UV_SKULL_STEEL));
        guard.add(new Cube(-0.58, 5.75, -0.32, 1.16, 0.75, 0.64, UV_SILVER_RING));
        bones.add(guard);

        // 1D. Upper Twin Ice-White Horns (3 articulated curving segments per side sweeping UP & OUT flanking the blade!)
        for (int side : new int[]{-1, 1}) {
            String suffix = side > 0 ? "r" : "l";
            Bone upperHorn = new Bone("upper_horns_" + suffix, "crossguard_core", 0, 2.8, side * 1.15);
            // Seg 1: Sweeps diagonally upward & outward from top of skull
            double z1 = side > 0 ? 1.10 : -2.30;
            upperHorn.add(new Cube(-0.56, 2.55, z1, 1.12, 2.25, 1.20, side * -34.0, 0, 0, 0, 2.75, side * 1.45, UV_UPPER_HORN));
            // Seg 2: Curves gracefully taller & narrower
            double z2 = side > 0 ? 2.30 : -3.26;
            upperHorn.add(new Cube(-0.44, 4.30, z2, 0.88, 2.35, 0.96, side * -22.0, 0, 0, 0, 4.45, side * 2.65, UV_UPPER_HORN));
            // Seg 3: Razor-fine ice-white horn tip flicking inward/upward like a frost crescent!
            double z3 = side > 0 ? 3.12 : -3.72;
            upperHorn.add(new Cube(-0.28, 6.28, z3, 0.56, 2.15, 0.60, side * -6.0, 0, 0, 0, 6.40, side * 3.38, UV_UPPER_HORN));
            bones.add(upperHorn);
        }

        // 1E. Lower Twin Dark Cold-Steel Horns (3 angular segments per side thrusting OUT then hooking DOWN toward grip!)
        for (int side : new int[]{-1, 1}) {
            String suffix = side > 0 ? "r" : "l";
            Bone lowerHorn = new Bone("lower_horns_" + suffix, "crossguard_core", 0, 1.5, side * 1.20);
            // Seg 1: Heavy armored horizontal shoulder wing thrusting outward
            double z1 = side > 0 ? 1.05 : -3.35;
            lowerHorn.add(new Cube(-0.68, 1.05, z1, 1.36, 1.22, 2.30, side * 10.0, 0, 0, 0, 1.65, side * 1.35, UV_LOWER_HORN));
            // Seg 2: Sharp angular elbow hooking steeply downward
            double z2 = side > 0 ? 3.05 : -4.25;
            lowerHorn.add(new Cube(-0.54, -0.75, z2, 1.08, 2.35, 1.20, side * 26.0, 0, 0, 0, 1.25, side * 3.55, UV_LOWER_HORN));
            // Seg 3: Wicked downward-hooking cold-steel talon tip curving gently back toward grip!
            double z3 = side > 0 ? 3.70 : -4.44;
            lowerHorn.add(new Cube(-0.34, -2.85, z3, 0.68, 2.20, 0.74, side * -12.0, 0, 0, 0, -0.80, side * 4.10, UV_LOWER_HORN));
            bones.add(lowerHorn);
        }

        // 1F. Blade Root & Diamond Cross-Section Lower Half (`blade_root`, Y = +4.0 .. +18.2)
        //     True 3D diamond profile: thick central ridge (±0.50 X) + stepped beveled flanks (±0.28 X) + razor edges (±0.14 X)!
        Bone bladeRoot = new Bone("blade_root", "root", 0, 4.2, 0);
        // Central diamond spine ridge (thickest along centerline)
        bladeRoot.add(new Cube(-0.52, 4.10, -0.76, 1.04, 14.10, 1.52, UV_BLADE_SPINE));
        // Mid beveled flats creating true diamond slope
        bladeRoot.add(new Cube(-0.32, 4.20, -1.28, 0.64, 14.00, 2.56, UV_BLADE_BEVEL));
        // Razor-thin outer cutting edges
        bladeRoot.add(new Cube(-0.15, 4.40, -1.68, 0.30, 13.80, 3.36, UV_BLADE_BEVEL));
        bones.add(bladeRoot);

        // 1G. Four Pairs of Crisp 3D Reverse-Barbed Serration Teeth (`blade_serrated`, Y = 6.2, 9.2, 12.2, 15.2)
        //     Angled sharply downward toward the crossguard on BOTH cutting edges (+Z & -Z) matching reference!
        Bone serrated = new Bone("blade_serrated", "blade_root", 0, 10.5, 0);
        double[] toothY = {6.35, 9.25, 12.15, 15.05};
        double[] toothOut = {1.05, 1.15, 1.08, 0.92};
        for (int i = 0; i < toothY.length; i++) {
            double ty = toothY[i];
            double len = toothOut[i];
            for (int side : new int[]{-1, 1}) {
                // Sharp beveled barb jutting outward & angled downward (-42 deg toward hilt!)
                double zStart = side > 0 ? 1.38 : -(1.38 + len);
                serrated.add(new Cube(-0.22, ty - 0.36, zStart, 0.44, 0.86, len,
                        side * 38.0, 0, 0, 0, ty, side * 1.55, UV_SERRATION));
                // Inner razor barb edge
                double zTip = side > 0 ? (1.58 + len * 0.42) : -(1.58 + len * 1.08);
                serrated.add(new Cube(-0.12, ty - 0.52, zTip, 0.24, 0.54, len * 0.68,
                        side * 44.0, 0, 0, 0, ty - 0.10, side * (1.60 + len * 0.45), UV_SERRATION));
            }
        }
        bones.add(serrated);

        // 1H. Raised Ancient Frost Rune Strip (`blade_runes`, offset +0.035px outside ±0.52X spine -> ZERO Z-fighting!)
        Bone runes = new Bone("blade_runes", "blade_root", 0, 11.4, 0);
        runes.add(new Cube(+0.555, 6.20, -0.44, 0.04, 11.40, 0.88, UV_RUNE_STRIP));
        runes.add(new Cube(-0.595, 6.20, -0.44, 0.04, 11.40, 0.88, UV_RUNE_STRIP));
        bones.add(runes);

        // 1I. Sleek Tapered Upper Blade & Razor Needle Tip (`blade_tip`, Y = +18.2 .. +30.6)
        //     5 smoothly narrowing diamond-profile segments tapering to a razor frost point!
        Bone bladeTip = new Bone("blade_tip", "blade_root", 0, 18.2, 0);
        double[][] tiers = {
            // {y0, height, halfSpineX, halfSpineZ, halfEdgeX, halfEdgeZ}
            {18.10, 3.20, 0.46, 0.68, 0.14, 1.52},
            {21.20, 2.90, 0.40, 0.56, 0.13, 1.28},
            {24.00, 2.60, 0.32, 0.44, 0.12, 0.98},
            {26.50, 2.30, 0.24, 0.30, 0.10, 0.64},
            {28.70, 1.95, 0.14, 0.16, 0.08, 0.28}
        };
        for (double[] t : tiers) {
            bladeTip.add(new Cube(-t[2], t[0], -t[3], t[2] * 2.0, t[1], t[3] * 2.0, UV_BLADE_SPINE));
            bladeTip.add(new Cube(-t[4], t[0], -t[5], t[4] * 2.0, t[1], t[5] * 2.0, UV_BLADE_TIP));
        }
        // Final gleaming needle apex (`Y = 30.55 .. 31.45`)
        bladeTip.add(new Cube(-0.08, 30.55, -0.14, 0.16, 0.95, 0.28, UV_BLADE_SPINE));
        bones.add(bladeTip);

        StringBuilder sb = new StringBuilder(16384);
        sb.append("{\n");
        sb.append("  \"format_version\": \"1.12.0\",\n");
        sb.append("  \"minecraft:geometry\": [\n");
        sb.append("    {\n");
        sb.append("      \"description\": {\n");
        sb.append("        \"identifier\": \"geometry.frost_soul_sword\",\n");
        sb.append("        \"texture_width\": ").append(TEX).append(",\n");
        sb.append("        \"texture_height\": ").append(TEX).append(",\n");
        sb.append("        \"visible_bounds_width\": 3,\n");
        sb.append("        \"visible_bounds_height\": 4,\n");
        sb.append("        \"visible_bounds_offset\": [0, 0.8, 0]\n");
        sb.append("      },\n");
        sb.append("      \"bones\": [\n");
        for (int b = 0; b < bones.size(); b++) {
            Bone bone = bones.get(b);
            sb.append("        {\n");
            sb.append("          \"name\": \"").append(bone.name).append("\",\n");
            if (bone.parent != null) {
                sb.append("          \"parent\": \"").append(bone.parent).append("\",\n");
            }
            sb.append(String.format(Locale.ROOT, "          \"pivot\": [%.3f, %.3f, %.3f]", bone.px, bone.py, bone.pz));
            if (!bone.cubes.isEmpty()) {
                sb.append(",\n          \"cubes\": [\n");
                for (int i = 0; i < bone.cubes.size(); i++) {
                    Cube c = bone.cubes.get(i);
                    sb.append("            {\n");
                    sb.append(String.format(Locale.ROOT, "              \"origin\": [%.3f, %.3f, %.3f],\n", c.ox, c.oy, c.oz));
                    sb.append(String.format(Locale.ROOT, "              \"size\": [%.3f, %.3f, %.3f],\n", c.sx, c.sy, c.sz));
                    if (c.hasRot) {
                        sb.append(String.format(Locale.ROOT, "              \"pivot\": [%.3f, %.3f, %.3f],\n", c.px, c.py, c.pz));
                        sb.append(String.format(Locale.ROOT, "              \"rotation\": [%.2f, %.2f, %.2f],\n", c.rx, c.ry, c.rz));
                    }
                    sb.append("              \"uv\": {\n");
                    String[] faces = {"north", "east", "south", "west", "up", "down"};
                    for (int f = 0; f < faces.length; f++) {
                        sb.append(String.format(Locale.ROOT,
                                "                \"%s\": {\"uv\": [%d, %d], \"uv_size\": [%d, %d]}%s\n",
                                faces[f], c.uv[0], c.uv[1], c.uv[2], c.uv[3], (f < faces.length - 1 ? "," : "")));
                    }
                    sb.append("              }\n");
                    sb.append("            }").append(i < bone.cubes.size() - 1 ? "," : "").append("\n");
                }
                sb.append("          ]\n");
            } else {
                sb.append("\n");
            }
            sb.append("        }").append(b < bones.size() - 1 ? "," : "").append("\n");
        }
        sb.append("      ]\n");
        sb.append("    }\n");
        sb.append("  ]\n");
        sb.append("}\n");

        Files.writeString(ASSETS.resolve("geo/item/frost_soul_sword.geo.json"), sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeAnimationJson() throws IOException {
        String anim = """
                {
                  "format_version": "1.8.0",
                  "animations": {
                    "animation.frost_soul_sword.idle": {
                      "loop": true,
                      "animation_length": 2.0,
                      "bones": {}
                    }
                  }
                }
                """;
        Files.writeString(ASSETS.resolve("animations/item/frost_soul_sword.animation.json"), anim, StandardCharsets.UTF_8);
    }

    // Hilt-to-Palm locked display transforms (Y = 0 in .geo.json sits right inside player palm!)
    private static void writeItemModelJson() throws IOException {
        String json = """
                {
                  "parent": "builtin/entity",
                  "gui_light": "front",
                  "textures": {
                    "particle": "abyssalrpg:item/frost_soul_sword"
                  },
                  "display": {
                    "thirdperson_righthand": {
                      "rotation": [0, 0, 0],
                      "translation": [0.0, 2.2, 0.8],
                      "scale": [0.92, 0.92, 0.92]
                    },
                    "thirdperson_lefthand": {
                      "rotation": [0, 0, 0],
                      "translation": [0.0, 2.2, 0.8],
                      "scale": [0.92, 0.92, 0.92]
                    },
                    "firstperson_righthand": {
                      "rotation": [-12, -14, 14],
                      "translation": [3.2, -2.5, -3.0],
                      "scale": [0.74, 0.74, 0.74]
                    },
                    "firstperson_lefthand": {
                      "rotation": [-12, -14, 14],
                      "translation": [3.2, -2.5, -3.0],
                      "scale": [0.74, 0.74, 0.74]
                    },
                    "ground": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 3.5, 0],
                      "scale": [0.78, 0.78, 0.78]
                    },
                    "fixed": {
                      "rotation": [0, 90, 0],
                      "translation": [0, -3.5, 0],
                      "scale": [0.85, 0.85, 0.85]
                    },
                    "gui": {
                      "rotation": [0, 0, 0],
                      "translation": [0, 0, 0],
                      "scale": [1.0, 1.0, 1.0]
                    }
                  }
                }
                """;
        Files.writeString(ASSETS.resolve("models/item/frost_soul_sword.json"), json, StandardCharsets.UTF_8);
    }

    // =========================================================================
    // 2. 128x128 PIXEL-ART TEXTURE & STRICT SELECTIVE GLOWMASK
    //    Exact Reference Palette:
    //      Blade Ice-Silver Steel : #E6F0F2 -> #B8CBD1 -> #7A8F99 | Edge Dark #2B323A
    //      Skull & Lower Horns    : #8E9BA8 -> #525C68 -> #36414E
    //      Upper Ice-White Horns  : #DCF6FF -> #74E3FF
    //      Dark Brown Leather     : #4A352A -> #2E2019
    //      Ancient Runes & Eyes   : #5CE1FF -> #A8F5FF (SELECTIVE GLOW ONLY!)
    // =========================================================================
    private static void writeModelTextures() throws IOException {
        BufferedImage base = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);
        BufferedImage glow = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);

        // 2A. Blade Central Spine (gleaming silver-ice metallic ridge with brushed frost streaks + specular highlight!)
        fillMetallicSwatch(base, UV_BLADE_SPINE, 0xE6F0F2, 0xB8CBD1, 0x7A8F99, 0x2B323A, true);

        // 2B. Blade Beveled Cutting Edge (bright razor outer rim + dark iron bevel crease)
        fillMetallicSwatch(base, UV_BLADE_BEVEL, 0xD2E3EA, 0x99B1BD, 0x5D7380, 0x2B323A, false);

        // 2C. Blade Upper Tapered Tip (extra-bright gleaming frost edge)
        fillMetallicSwatch(base, UV_BLADE_TIP, 0xF0FAFC, 0xC4D8E0, 0x7E96A4, 0x2B323A, true);

        // 2D. Serration Teeth (razor highlight on outer slope, dark iron AO at barb root)
        fillMetallicSwatch(base, UV_SERRATION, 0xEBF6F9, 0xA8BEC8, 0x627783, 0x2B323A, false);

        // 2E. Ancient Frost Rune Strip (etched glowing runes on dark frost steel groove -> GLOWMASK!)
        {
            int u0 = UV_RUNE_STRIP[0], v0 = UV_RUNE_STRIP[1], w = UV_RUNE_STRIP[2], h = UV_RUNE_STRIP[3];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    // Dark steel recessed groove border
                    int bg = (x == 0 || x == w - 1 || y == 0 || y == h - 1) ? 0xFF2B323A : 0xFF36414E;
                    base.setRGB(u0 + x, v0 + y, bg);
                }
            }
            // Draw crisp ancient Taoist/Cultivation Frost Glyph sequence down the strip!
            for (int y = 3; y < h - 3; y++) {
                boolean spineCore = (Math.abs(y % 8 - 4) <= 2);
                int cx = w / 2;
                // Central vertical spirit channel
                setGlowPixel(base, glow, u0 + cx, v0 + y, 0xFFA8F5FF, 0xFF8EF0FF);
                setGlowPixel(base, glow, u0 + cx - 1, v0 + y, 0xFF5CE1FF, 0xFF5CE1FF);
                if (y % 7 == 1 || y % 7 == 4) {
                    // Horizontal rune cross-bars & sigil prongs
                    for (int dx = -4; dx <= 4; dx++) {
                        int col = (Math.abs(dx) <= 1) ? 0xFFC2FAFF : 0xFF5CE1FF;
                        setGlowPixel(base, glow, u0 + cx + dx, v0 + y, col, col);
                    }
                } else if (spineCore && (y % 4 == 0)) {
                    // Diamond seal barbs
                    setGlowPixel(base, glow, u0 + cx - 3, v0 + y, 0xFF5CE1FF, 0xFF4CD8FF);
                    setGlowPixel(base, glow, u0 + cx + 3, v0 + y, 0xFF5CE1FF, 0xFF4CD8FF);
                    setGlowPixel(base, glow, u0 + cx - 2, v0 + y - 1, 0xFF8EF0FF, 0xFF7BEBFF);
                    setGlowPixel(base, glow, u0 + cx + 2, v0 + y - 1, 0xFF8EF0FF, 0xFF7BEBFF);
                }
            }
        }

        // 2F. Sculpted 3D Grey-Steel Skull Face (cranium shading + dark AO crevices + faint recessed eye sockets)
        {
            int u0 = UV_SKULL_FRONT[0], v0 = UV_SKULL_FRONT[1], w = UV_SKULL_FRONT[2], h = UV_SKULL_FRONT[3];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double nx = (x - w * 0.5) / (w * 0.5);
                    double ny = (y - h * 0.5) / (h * 0.5);
                    double r = Math.hypot(nx, ny);
                    int col = blendRgb(0x8E9BA8, 0x36414E, clamp01(r * 0.85));
                    if (x == 0 || y == 0 || x == w - 1 || y == h - 1) col = 0x2B323A;
                    else if (y == 1 || x == 1) col = lighten(col, 0.20);
                    // Carved cheekbone & nasal hollow shading
                    if (Math.abs(x - w / 2) <= 1 && y >= h / 2 + 1 && y <= h / 2 + 4) col = 0x262E38;
                    if (y >= h - 5 && (x % 3 == 0)) col = 0x2B323A; // sculpted teeth grooves
                    int grain = ((x * 17 + y * 31) & 3) == 0 ? 8 : -5;
                    base.setRGB(u0 + x, v0 + y, 0xFF000000 | shiftRgb(col, grain));
                }
            }
        }

        // 2G. Cold Steel General Swatch (NO glow!)
        fillMetallicSwatch(base, UV_SKULL_STEEL, 0x97A6B5, 0x626E7B, 0x3E4956, 0x242B33, false);

        // 2H. Twin Glowing Ice-Blue Skull Eyes (SELECTIVE GLOW!)
        {
            int u0 = UV_SKULL_EYE[0], v0 = UV_SKULL_EYE[1], w = UV_SKULL_EYE[2], h = UV_SKULL_EYE[3];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double d = Math.hypot((x - w * 0.5) / (w * 0.5), (y - h * 0.5) / (h * 0.5));
                    if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                        base.setRGB(u0 + x, v0 + y, 0xFF22303C);
                    } else if (d < 0.48) {
                        setGlowPixel(base, glow, u0 + x, v0 + y, 0xFFD4FCFF, 0xFFE0FDFF);
                    } else {
                        setGlowPixel(base, glow, u0 + x, v0 + y, 0xFF5CE1FF, 0xFF5CE1FF);
                    }
                }
            }
        }

        // 2I. Dark Cold-Steel Lower Horns (heavy metallic shading + AO, ZERO glow!)
        fillMetallicSwatch(base, UV_LOWER_HORN, 0x82909E, 0x525C68, 0x36414E, 0x1E252D, false);

        // 2J. Upper Ice-White Horns (glacial white-cyan crystal + SELECTIVE glowing cyan inner rim ONLY!)
        {
            int u0 = UV_UPPER_HORN[0], v0 = UV_UPPER_HORN[1], w = UV_UPPER_HORN[2], h = UV_UPPER_HORN[3];
            for (int y = 0; y < h; y++) {
                float fy = (float) y / Math.max(1, h - 1);
                for (int x = 0; x < w; x++) {
                    float fx = (float) x / Math.max(1, w - 1);
                    int col = blendRgb(0xEFFBFF, 0x8CE7FF, clamp01(fy * 0.65f + Math.abs(fx - 0.5f) * 0.55f));
                    if (x == 0 || x == w - 1) col = 0x5CE1FF;
                    int grain = ((x * 13 + y * 23) & 3) == 0 ? 10 : -4;
                    base.setRGB(u0 + x, v0 + y, 0xFF000000 | shiftRgb(col, grain));
                    // Selective glow STRICTLY along the crisp ice-blue outer rim & frost veins (keeps main white horn body shaded!)
                    if (x <= 2 || x >= w - 3 || y <= 1) {
                        int alpha = (x == 0 || x == w - 1 || y == 0) ? 235 : 140;
                        glow.setRGB(u0 + x, v0 + y, (alpha << 24) | 0x74E3FF);
                    }
                }
            }
        }

        // 2K. Textured Dark-Brown Leather Grip (diagonal criss-cross leather wrapping + dark creases, ZERO glow!)
        {
            int u0 = UV_LEATHER_GRIP[0], v0 = UV_LEATHER_GRIP[1], w = UV_LEATHER_GRIP[2], h = UV_LEATHER_GRIP[3];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    boolean seam = ((x + y) % 5 == 0) || ((x - y + 40) % 7 == 0);
                    boolean hi = ((x + y) % 5 == 1);
                    int col = seam ? 0x241812 : (hi ? 0x5B4235 : 0x4A352A);
                    if (x == 0 || x == w - 1) col = 0x2E2019;
                    int noise = ((x * 29 + y * 17) & 3) * 3 - 4;
                    base.setRGB(u0 + x, v0 + y, 0xFF000000 | shiftRgb(col, noise));
                }
            }
        }

        // 2L. Polished Silver-Steel Grip Rings (high-contrast specular metal bands, ZERO glow!)
        fillMetallicSwatch(base, UV_SILVER_RING, 0xE6F0F2, 0xA8B8C4, 0x5E6C7A, 0x2B323A, true);

        // 2M. Grooved Steel Spherical Pommel (fluted vertical ribs + dark AO grooves, ZERO glow!)
        {
            int u0 = UV_POMMEL_STEEL[0], v0 = UV_POMMEL_STEEL[1], w = UV_POMMEL_STEEL[2], h = UV_POMMEL_STEEL[3];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    boolean groove = (x % 4 == 0) || (y == 0) || (y == h - 1);
                    boolean ridge = (x % 4 == 2);
                    int col = groove ? 0x2B323A : (ridge ? 0xB8CBD1 : 0x677582);
                    double fy = Math.abs((y - h * 0.5) / (h * 0.5));
                    col = blendRgb(col, 0x2E3742, clamp01(fy * 0.45));
                    base.setRGB(u0 + x, v0 + y, 0xFF000000 | col);
                }
            }
        }

        ImageIO.write(base, "PNG", ASSETS.resolve("textures/item/frost_soul_sword_model.png").toFile());
        ImageIO.write(glow, "PNG", ASSETS.resolve("textures/item/frost_soul_sword_model_glowmask.png").toFile());
    }

    // =========================================================================
    // 3. CRISP 64x64 PIXEL-ART GUI ICON (textures/item/frost_soul_sword.png)
    //    Diagonal silhouette matching Băng Hồn Cổ Kiếm (4 serration barbs, runes, skull + twin horns, leather grip, pommel!)
    // =========================================================================
    private static void writeGuiIconTexture() throws IOException {
        int S = 64;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);

        // Sword axis runs diagonally from bottom-left (10, 54) -> top-right (57, 7)
        double ux = 1.0 / Math.sqrt(2.0), uy = -1.0 / Math.sqrt(2.0); // along blade toward tip
        double px = -uy, py = ux; // perpendicular (width across blade)
        double gx = 21.0, gy = 43.0; // crossguard skull center!

        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                double dx = x - gx, dy = y - gy;
                double along = dx * ux + dy * uy;   // -15 (pommel) .. 0 (guard) .. +52 (tip)
                double across = dx * px + dy * py;  // signed perpendicular distance
                double absA = Math.abs(across);

                int argb = 0;

                // 1) Pommel sphere (along -13.5..-9.5)
                double pDist = Math.hypot(along + 11.8, across);
                if (pDist <= 2.6) {
                    argb = (pDist > 2.0) ? 0xFF2B323A : (pDist < 1.1 ? 0xFFB8CBD1 : 0xFF5D6A77);
                }
                // 2) Leather grip with 3 silver rings (along -9.8..-1.8)
                else if (along >= -9.8 && along <= -1.8 && absA <= 1.65) {
                    boolean ring = Math.abs(along + 8.4) < 0.7 || Math.abs(along + 5.7) < 0.7 || Math.abs(along + 3.0) < 0.7;
                    if (absA > 1.25) argb = 0xFF231914;
                    else argb = ring ? (absA < 0.6 ? 0xFFE6F0F2 : 0xFF8E9BA8) : (across > 0 ? 0xFF4A352A : 0xFF2E2019);
                }
                // 3) Blade (along +2.2..+50.5) with 4 pairs of reverse-barbed serrations & glowing runes!
                else if (along >= 2.2 && along <= 50.8) {
                    double frac = (along - 2.2) / 48.6;
                    double halfW = (frac < 0.56) ? (3.55 - frac * 0.45) : (3.30 * Math.pow(Math.max(0.0, 1.0 - (frac - 0.56) / 0.44), 0.72));
                    // 4 crisp barbed serration notches along lower half (along = 7, 13, 19, 25)
                    for (double sy : new double[]{8.0, 13.8, 19.6, 25.4}) {
                        double dt = along - sy;
                        if (dt >= -1.8 && dt <= 1.2) {
                            halfW += (1.2 - dt) * 0.58;
                        }
                    }
                    if (absA <= halfW) {
                        if (absA > halfW - 0.85) {
                            argb = 0xFF2B323A; // dark steel silhouette edge
                        } else if (along >= 5.5 && along <= 26.5 && absA <= 0.92 && (((int) Math.floor(along) % 3) != 0 || absA <= 0.45)) {
                            argb = (absA <= 0.45) ? 0xFFA8F5FF : 0xFF5CE1FF; // glowing ice runes!
                        } else if (absA < 1.05) {
                            argb = 0xFFE6F0F2; // central gleaming ridge
                        } else {
                            argb = (across > 0) ? 0xFFC5D8DF : 0xFF8399A5; // diamond bevel shading
                        }
                    }
                }

                // 4) Lower Dark Cold-Steel Horns (curved out & hooking back toward hilt)
                for (int side : new int[]{-1, 1}) {
                    double hAlong = along + 1.0 + Math.pow(Math.max(0.0, (side * across - 3.2) / 5.5), 1.6) * 5.2;
                    if (side * across >= 2.2 && side * across <= 9.8 && Math.abs(hAlong) <= (1.9 - (side * across - 2.2) * 0.14)) {
                        argb = (Math.abs(hAlong) > 1.2) ? 0xFF262E38 : (hAlong > 0 ? 0xFF8E9BA8 : 0xFF47525E);
                    }
                }

                // 5) Upper Ice-White Horns (sweeping upward & slightly outward flanking blade root)
                for (int side : new int[]{-1, 1}) {
                    double targetAcross = side * (2.6 + Math.sin(clamp01((along - 1.2) / 10.5) * Math.PI * 0.72) * 5.4);
                    double distH = Math.abs(across - targetAcross);
                    double thick = 1.65 * (1.0 - clamp01((along - 1.2) / 12.5) * 0.65);
                    if (along >= 1.2 && along <= 12.2 && distH <= thick) {
                        argb = (distH > thick * 0.68) ? 0xFF5CE1FF : 0xFFE4FAFF;
                    }
                }

                // 6) Central 3D Skull Crossguard + Twin Ice-Blue Eyes + Spear Clasp (drawn on top!)
                double skullD = Math.hypot(along / 3.8, across / 3.4);
                if (skullD <= 1.0) {
                    if (skullD > 0.80) argb = 0xFF2B323A;
                    else argb = (across > 0 ? 0xFF9AA8B6 : 0xFF586472);
                    // Twin ice-blue eyes
                    if (Math.hypot(along - 0.6, Math.abs(across) - 1.3) <= 0.95) {
                        argb = 0xFF74ECFF;
                    }
                }
                // Upward central steel spear-finial gripping blade base
                if (along >= 2.8 && along <= 7.2 && absA <= (2.1 * (1.0 - (along - 2.8) / 4.8))) {
                    argb = (absA > 1.0) ? 0xFF36414E : 0xFF8E9BA8;
                }

                if (argb != 0) {
                    img.setRGB(x, y, argb);
                }
            }
        }

        ImageIO.write(img, "PNG", ASSETS.resolve("textures/item/frost_soul_sword.png").toFile());
    }

    // =========================================================================
    // 4. 256x256 CULTIVATION BAGUA / SWORD-FORMATION CIRCLE (textures/vfx/frost_sword_formation.png)
    //    High-contrast crisp ice-white & cyan Taoist sword array for Flight Mount & Myriad Swords Return!
    // =========================================================================
    private static void writeFormationCircleTexture() throws IOException {
        int S = 256;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        double half = S * 0.5;

        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                double dx = (x + 0.5 - half) / half;
                double dy = (y + 0.5 - half) / half;
                double r = Math.hypot(dx, dy);
                if (r > 0.99) continue;
                double ang = Math.atan2(dy, dx); // -PI..PI

                float alpha = 0.0F;
                boolean whiteCore = false;

                // Outer double luminous rings
                if (Math.abs(r - 0.94) < 0.024) { alpha = 1.0F; whiteCore = Math.abs(r - 0.94) < 0.010; }
                if (Math.abs(r - 0.84) < 0.016) { alpha = Math.max(alpha, 0.92F); whiteCore |= Math.abs(r - 0.84) < 0.007; }
                // Mid rune track ring + inner sword-lotus ring
                if (Math.abs(r - 0.64) < 0.018) { alpha = Math.max(alpha, 0.95F); whiteCore |= Math.abs(r - 0.64) < 0.008; }
                if (Math.abs(r - 0.36) < 0.016) { alpha = Math.max(alpha, 0.90F); whiteCore |= Math.abs(r - 0.36) < 0.007; }

                // 8 Bagua Trigram Sector Bars between r = 0.68..0.81 (3 stacked broken/solid Taoist trigram lines!)
                if (r >= 0.67 && r <= 0.81) {
                    int octant = (int) Math.floor(((ang + Math.PI) / (Math.PI * 2.0)) * 8.0) & 7;
                    double localA = (((ang + Math.PI) / (Math.PI * 2.0)) * 8.0) - Math.floor(((ang + Math.PI) / (Math.PI * 2.0)) * 8.0);
                    if (localA > 0.14 && localA < 0.86) {
                        for (int bar = 0; bar < 3; bar++) {
                            double br = 0.70 + bar * 0.044;
                            if (Math.abs(r - br) < 0.012) {
                                boolean broken = (((octant >> bar) & 1) == 1);
                                if (!broken || Math.abs(localA - 0.5) > 0.09) {
                                    alpha = Math.max(alpha, 0.92F);
                                    whiteCore |= Math.abs(r - br) < 0.005;
                                }
                            }
                        }
                    }
                }

                // Dual Rotated Interlocking Octagram Squares (8-pointed immortal star inside r = 0.64)
                for (int rot = 0; rot < 2; rot++) {
                    double ra = ang + rot * (Math.PI / 4.0);
                    double sx = Math.abs(Math.cos(ra) * r);
                    double sy = Math.abs(Math.sin(ra) * r);
                    double box = Math.max(sx, sy);
                    if (Math.abs(box - 0.44) < 0.014 && r <= 0.64) {
                        alpha = Math.max(alpha, 0.88F);
                        whiteCore |= Math.abs(box - 0.44) < 0.006;
                    }
                }

                // 8 Radial Sword-Ray Spokes + outer cardinal diamond nodes
                double spokeDist = Math.abs(Math.sin(ang * 4.0)) * r;
                if (spokeDist < 0.012 && r >= 0.16 && r <= 0.94) {
                    alpha = Math.max(alpha, 0.75F);
                }

                // Crisp Ancient Frost Seal Glyph ticks along outer ring band (`0.85..0.93`)
                if (r >= 0.855 && r <= 0.925) {
                    double tickWave = Math.sin(ang * 32.0);
                    if (tickWave > 0.62) {
                        alpha = Math.max(alpha, 0.82F);
                    }
                }

                // Central 8-petal Ice Lotus core (`r <= 0.34`)
                double petalR = 0.14 + 0.16 * Math.abs(Math.cos(ang * 4.0));
                if (Math.abs(r - petalR) < 0.016) {
                    alpha = Math.max(alpha, 0.95F);
                    whiteCore |= Math.abs(r - petalR) < 0.007;
                }
                if (r < 0.08) {
                    alpha = Math.max(alpha, 0.95F);
                    whiteCore = true;
                }

                // Soft ethereal halo glow around crisp geometry
                if (alpha > 0.01F) {
                    int aByte = Math.min(255, Math.max(0, Math.round(alpha * 255.0F)));
                    int rgb = whiteCore ? 0xE6FBFF : 0x5CE1FF;
                    img.setRGB(x, y, (aByte << 24) | rgb);
                }
            }
        }

        ImageIO.write(img, "PNG", ASSETS.resolve("textures/vfx/frost_sword_formation.png").toFile());
    }

    // =========================================================================
    // 5. 128x128 CRESCENT ICE SLASH ARC TEXTURE (textures/vfx/frost_sword_slash.png)
    // =========================================================================
    private static void writeSlashArcTexture() throws IOException {
        int S = 128;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < S; y++) {
            float v = (float) y / (S - 1); // 0 = inner trailing edge, 1 = razor outer leading edge
            for (int x = 0; x < S; x++) {
                float u = (float) x / (S - 1); // 0..1 along arc length
                float arcEnv = (float) Math.sin(u * Math.PI);
                float edgeMask = (float) Math.pow(v, 2.2) * (1.0F - (float) Math.pow(Math.max(0.0F, (v - 0.88F) / 0.12F), 2.0));
                float a = clamp01(arcEnv * edgeMask * 1.45F);
                if (a > 0.02F) {
                    int col = (v > 0.72F) ? blendRgb(0x5CE1FF, 0xF2FDFF, clamp01((v - 0.72F) / 0.20F)) : 0x3CC8F5;
                    int aByte = Math.min(255, Math.round(a * 255.0F));
                    img.setRGB(x, y, (aByte << 24) | col);
                }
            }
        }
        ImageIO.write(img, "PNG", ASSETS.resolve("textures/vfx/frost_sword_slash.png").toFile());
    }

    // =========================================================================
    // PIXEL-ART SHADING HELPERS
    // =========================================================================
    private static void fillMetallicSwatch(BufferedImage img, int[] uv,
                                           int lightCol, int midCol, int darkCol, int edgeCol, boolean brightCenter) {
        int u0 = uv[0], v0 = uv[1], w = uv[2], h = uv[3];
        for (int y = 0; y < h; y++) {
            float fy = (float) y / Math.max(1, h - 1);
            for (int x = 0; x < w; x++) {
                float fx = (float) x / Math.max(1, w - 1);
                float ridge = brightCenter ? (1.0F - Math.abs(fx - 0.5F) * 2.0F) : (1.0F - fx);
                int col = ridge > 0.5F
                        ? blendRgb(midCol, lightCol, (ridge - 0.5F) * 2.0F)
                        : blendRgb(darkCol, midCol, ridge * 2.0F);
                // Vertical brushed steel sheen + subtle frost grain
                float sheen = (float) (Math.sin((fy * 3.14159 * 2.0) + fx * 1.5) * 0.08);
                int delta = Math.round(sheen * 120.0F) + ((((x * 19 + y * 37) & 3) == 0) ? 7 : -4);
                col = shiftRgb(col, delta);
                // Crisp AO shadow & 20% edge highlight border
                if (x == 0 || y == h - 1) col = edgeCol;
                else if (x == w - 1 || y == 0) col = lighten(col, 0.18);
                img.setRGB(u0 + x, v0 + y, 0xFF000000 | col);
            }
        }
    }

    private static void setGlowPixel(BufferedImage base, BufferedImage glow, int x, int y, int baseArgb, int glowArgb) {
        if (x < 0 || y < 0 || x >= TEX || y >= TEX) return;
        base.setRGB(x, y, baseArgb);
        glow.setRGB(x, y, glowArgb);
    }

    private static float clamp01(double v) {
        return (float) Math.max(0.0, Math.min(1.0, v));
    }

    private static int blendRgb(int c1, int c2, float t) {
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * t);
        int g = Math.round(g1 + (g2 - g1) * t);
        int b = Math.round(b1 + (b2 - b1) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static int lighten(int rgb, double amount) {
        return blendRgb(rgb, 0xFFFFFF, (float) amount);
    }

    private static int shiftRgb(int rgb, int delta) {
        int r = Math.max(0, Math.min(255, ((rgb >> 16) & 0xFF) + delta));
        int g = Math.max(0, Math.min(255, ((rgb >> 8) & 0xFF) + delta));
        int b = Math.max(0, Math.min(255, (rgb & 0xFF) + delta));
        return (r << 16) | (g << 8) | b;
    }
}

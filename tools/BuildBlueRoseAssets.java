import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates v4 Canonical SAO: Alicization 512x512 GeckoLib 4.8.3 assets for
 * **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)** and **Blue Rose Scabbard (`blue_rose_scabbard`)**,
 * faithfully built from the official anime reference sheet (`2d686506.png`), physical replica (`14dd9ba6.png`,
 * `270d8712.png`, `83262f97.png`), and exploded 3D CAD blueprints (`40552021.png`, `c709ecf7.png`, `ff5a0c80.png`):
 *  1. Authentic glacial ice-silver steel blade + two-tone cerulean-azure diamond ricasso inlay framed by steel-blue cheek bevels.
 *  2. Compact sculpted 3D faceted crystal wings wrapped with raised 3D thorny vine tendrils & twin lower crystal teeth.
 *  3. Layered 3D angled-petal Royal Ice-Blue Rose centerpiece (6+5+4 angled 3D petal cubes per side) resting on 3 sepal leaves.
 *  4. Pale glacial-ice hilt with raised 3D braided cerulean X-ribbon bands at collar & pommel + round bolster + crystal pommel.
 *  5. Canonical pale ice-blue tapered scabbard with V-notch cerulean collar & Gothic shield filigree throat crest (0% dark-navy band!).
 *  6. All 16 GeckoLib clips locked static (`"bones": {}`) for 100% Zero-Jitter compliance (`AGENTS.md`).
 */
public final class BuildBlueRoseAssets {
    private static final Path ASSETS = Path.of("D:\\cremod\\mod-rpg\\src\\main\\resources\\assets\\abyssalrpg");
    private static final int TEX = 512;

    // Transparent swatch (hidden edge faces of sculpted SDF cutout plates)
    private static final int[] UV_TRANS        = {  2,   2,   2,   2};

    // Row 0 (y=0..63): Canonical glacial-steel & royal-azure crystalline swatches (padded 4px)
    private static final int[] UV_BLADE_SPINE  = { 68,   4,  56,  56}; // Cool glacial ice-silver central ridge (#E2F2FF -> #9BC6EA)
    private static final int[] UV_BLADE_BEVEL  = {132,   4,  56,  56}; // Frosted periwinkle-steel outer bevel (#9BC6EA -> #5886BA)
    private static final int[] UV_CRYSTAL_FACE = {196,   4,  56,  56}; // Faceted royal-ice crystal & thorny vine cords (#8ED4FA -> #287CC4)
    private static final int[] UV_GRIP_SHAFT   = {260,   4,  56,  56}; // Smooth pale glacial ice-white/sky grip shaft (#CBE8FA -> #8EC8EC)
    private static final int[] UV_VINE_BAND    = {324,   4,  56,  56}; // Raised cerulean braided X-wrap & thorny vine (#6AC8F8 -> #1F76BD)
    private static final int[] UV_SCAB_ICE     = {388,   4,  56,  56}; // Canonical pale glacial ice-blue scabbard body (#B4DCF6 -> #70B5E6)
    private static final int[] UV_SCAB_COLLAR  = {452,   4,  56,  56}; // Grooved cerulean scabbard throat collar & azure tip (#5AB4EE -> #247CC4)

    // High-res SDF alpha-cutout sculpted regions (west & east ±X faces; other 4 faces transparent!)
    private static final int[] UV_WINGS_OUTER  = {  8,  72, 240, 128}; // Compact canonical crystal wings + thorny vine tendrils + lower teeth
    private static final int[] UV_WINGS_RIDGE  = {256,  72, 240, 128}; // Raised central faceted crystal ridge of wings
    private static final int[] UV_ROSE_BACK    = {  8, 208, 128, 128}; // Backing rose calyx + 3 delicate sepal leaves
    private static final int[] UV_ROSE_PETAL   = {144, 208, 128, 128}; // Sculpted 3D petal swatch (#DDF4FF lip -> #3C9EE0 body -> #154C84 fold)
    private static final int[] UV_RICASSO_OUT  = {  8, 344, 128, 160}; // Two-tone steel-blue beveled ricasso body (`14dd9ba6`, `40552021`)
    private static final int[] UV_RICASSO_IN   = {144, 344, 128, 160}; // Raised cerulean-azure central diamond spear inlay (`14dd9ba6`!)
    private static final int[] UV_BLADE_TIP    = {280, 344,  96, 160}; // Slender glacial-steel diamond spear tip
    private static final int[] UV_SCAB_SHIELD  = {384, 344, 120, 160}; // Canonical Gothic filigree shield on scabbard throat (`270d8712`!)
    private static final int[] UV_SCAB_CHAPE   = {400, 208, 104, 128}; // Smooth tapered pale-ice -> azure scabbard tip (`83262f97`!)

    // Exact canonical proportions (normalized via GEO_LENGTH_NORM = 0.78 in renderer to match Night-Sky 1:1!)
    private static final double WING_Y0 = 1.65, WING_Y1 = 7.55, WING_Z_HALF = 4.85;
    private static final double ROSE_CY = 4.70, ROSE_R  = 1.48;
    private static final double RICA_Y0 = 5.65, RICA_Y1 = 13.80, RICA_Z_HALF = 1.44;
    private static final double TIP_Y0  = 41.60, TIP_Y1 = 44.80, TIP_Z_HALF  = 0.92;
    private static final double SHLD_Y0 = 5.80, SHLD_Y1 = 14.80, SHLD_Z_HALF = 1.20;
    private static final double CHAP_Y0 = 39.20, CHAP_Y1 = 46.00, CHAP_Z_HALF = 1.12;

    private static final class Cube {
        final double ox, oy, oz, sx, sy, sz;
        final double rx, ry, rz, px, py, pz;
        final boolean hasRot;
        final int[] uvSideX;
        final int[] uvOther;

        Cube(double ox, double oy, double oz, double sx, double sy, double sz, int[] uvAll) {
            this(ox, oy, oz, sx, sy, sz, 0, 0, 0, 0, 0, 0, false, uvAll, uvAll);
        }

        Cube(double ox, double oy, double oz, double sx, double sy, double sz, int[] uvSideX, int[] uvOther) {
            this(ox, oy, oz, sx, sy, sz, 0, 0, 0, 0, 0, 0, false, uvSideX, uvOther);
        }

        Cube(double ox, double oy, double oz, double sx, double sy, double sz,
             double rx, double ry, double rz, double px, double py, double pz, int[] uvAll) {
            this(ox, oy, oz, sx, sy, sz, rx, ry, rz, px, py, pz, true, uvAll, uvAll);
        }

        private Cube(double ox, double oy, double oz, double sx, double sy, double sz,
                     double rx, double ry, double rz, double px, double py, double pz, boolean hasRot,
                     int[] uvSideX, int[] uvOther) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.rx = rx; this.ry = ry; this.rz = rz;
            this.px = px; this.py = py; this.pz = pz;
            this.hasRot = hasRot;
            this.uvSideX = uvSideX;
            this.uvOther = uvOther;
        }
    }

    private static final class Bone {
        final String name;
        final String parent;
        final double px, py, pz;
        final List<Cube> cubes = new ArrayList<>();

        Bone(String name, String parent, double px, double py, double pz) {
            this.name = name; this.parent = parent;
            this.px = px; this.py = py; this.pz = pz;
        }

        void addCentered(double cx, double y0, double cz, double sx, double sy, double sz, int[] uv) {
            cubes.add(new Cube(cx - sx * 0.5, y0, cz - sz * 0.5, sx, sy, sz, uv));
        }

        void addSculptedPlate(double thickness, double y0, double y1, double zHalf, int[] uvX) {
            cubes.add(new Cube(-thickness * 0.5, y0, -zHalf, thickness, y1 - y0, zHalf * 2.0, uvX, UV_TRANS));
        }

        void addCenteredRot(double cx, double cy, double cz, double sx, double sy, double sz,
                            double rx, double ry, double rz, int[] uv) {
            cubes.add(new Cube(cx - sx * 0.5, cy - sy * 0.5, cz - sz * 0.5, sx, sy, sz, rx, ry, rz, cx, cy, cz, uv));
        }

        void addSymZRot(double cx, double cy, double czPos, double sx, double sy, double sz,
                        double rxPos, double ryPos, double rzPos, int[] uv) {
            addCenteredRot(cx, cy, +czPos, sx, sy, sz, +rxPos, +ryPos, +rzPos, uv);
            addCenteredRot(cx, cy, -czPos, sx, sy, sz, -rxPos, -ryPos, +rzPos, uv);
        }

        /** Places a real 3D angled rose petal cube around the ±X face with exact Bedrock/GeckoLib Rz*Ry*Rx Euler angles! */
        void addRosePetal3D(double signX, double roseCy, double ringR, double xOffset, double angleRad,
                            double cupDeg, double twistDeg, double thickness, double petalH, double petalW, int[] uv) {
            double ca = Math.cos(angleRad), sa = Math.sin(angleRad);
            double cx = signX * xOffset;
            double cy = roseCy + ringR * ca;
            double cz = ringR * sa;

            double cup = Math.toRadians(cupDeg);
            double tw  = Math.toRadians(twistDeg * signX);
            double uYx = signX * Math.sin(cup);
            double uYy = ca * Math.cos(cup);
            double uYz = sa * Math.cos(cup);

            double uX0x = signX * Math.cos(cup);
            double uX0y = -ca * Math.sin(cup);
            double uX0z = -sa * Math.sin(cup);

            double tanX = 0.0, tanY = -sa, tanZ = ca;
            double uXx = uX0x * Math.cos(tw) + tanX * Math.sin(tw);
            double uXy = uX0y * Math.cos(tw) + tanY * Math.sin(tw);
            double uXz = uX0z * Math.cos(tw) + tanZ * Math.sin(tw);

            double uZx = tanX * Math.cos(tw) - uX0x * Math.sin(tw);
            double uZy = tanY * Math.cos(tw) - uX0y * Math.sin(tw);
            double uZz = tanZ * Math.cos(tw) - uX0z * Math.sin(tw);

            if (signX < 0) {
                uXx = -uXx; uXy = -uXy; uXz = -uXz;
            }
            double ry = Math.toDegrees(Math.asin(clampD(-uXz, -1.0, 1.0)));
            double rz = -Math.toDegrees(Math.atan2(uXy, uXx));
            double rx = -Math.toDegrees(Math.atan2(uYz, uZz));
            addCenteredRot(cx, cy, cz, thickness, petalH, petalW, rx, ry, rz, uv);
        }
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    private static double clampD(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    private static double lerp(double a, double b, double t) { return a + (b - a) * clampD(t, 0.0, 1.0); }
    private static double smoothstep(double e0, double e1, double x) {
        double t = clampD((x - e0) / (e1 - e0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }
    private static int argb(int a, int r, int g, int b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }
    private static int mixRgb(int c1, int c2, double t) {
        double u = clampD(t, 0.0, 1.0);
        int r = (int) Math.round(((c1 >> 16) & 0xFF) * (1 - u) + ((c2 >> 16) & 0xFF) * u);
        int g = (int) Math.round(((c1 >> 8) & 0xFF) * (1 - u) + ((c2 >> 8) & 0xFF) * u);
        int b = (int) Math.round((c1 & 0xFF) * (1 - u) + (c2 & 0xFF) * u);
        return (0xFF << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    private static double sdSegment(double px, double py, double ax, double ay, double bx, double by) {
        double pax = px - ax, pay = py - ay;
        double bax = bx - ax, bay = by - ay;
        double denom = bax * bax + bay * bay;
        double h = denom < 1e-9 ? 0.0 : clampD((pax * bax + pay * bay) / denom, 0.0, 1.0);
        return Math.hypot(pax - bax * h, pay - bay * h);
    }

    private static double sdDiamondCrystal(double z, double y, double z0, double y0,
                                           double angDeg, double len, double halfW, double peakFrac) {
        double rad = Math.toRadians(angDeg);
        double ca = Math.cos(rad), sa = Math.sin(rad);
        double dz = z - z0, dy = y - y0;
        double along = dz * ca + dy * sa;
        double perp = Math.abs(-dz * sa + dy * ca);
        if (along < 0.0 || along > len) {
            double ex = (along < 0.0) ? -along : (along - len);
            return Math.hypot(ex, perp);
        }
        double u = clampD(along / len, 0.0, 1.0);
        double w = (u < peakFrac)
                ? lerp(halfW * 0.28, halfW, u / peakFrac)
                : lerp(halfW, 0.0, (u - peakFrac) / (1.0 - peakFrac));
        return perp - w;
    }

    /**
     * Canonical compact sculpted crystal wings (`2d686506`, `14dd9ba6`, `270d8712`, `ff5a0c80`):
     *  - Broad faceted primary crystal wing sweeping outward (`Z = 0.90 .. 4.70`, slightly arched `-4°`)
     *  - Secondary compact crystal facet tucked right above its shoulder (`+24°`)
     *  - Crisp downward hilt-side diamond crystal tooth flanking the collar (`-50°`)
     *  - Compact hub behind the 3D rose
     * Returns {sd, perpSigned, isVineOverlay(0/1)}.
     */
    private static double[] evalCanonicalWings(double zAbs, double y) {
        double dMain = sdDiamondCrystal(zAbs, y, 0.85, 4.72,  -4.0, 3.85, 0.78, 0.42);
        double dUp   = sdDiamondCrystal(zAbs, y, 1.35, 5.08, +26.0, 2.25, 0.56, 0.44);
        double dDn   = sdDiamondCrystal(zAbs, y, 0.82, 4.02, -52.0, 2.05, 0.54, 0.46);
        double dHub  = Math.hypot(Math.max(0.0, zAbs - 1.15), Math.max(0.0, Math.abs(y - 4.70) - 0.62)) - 0.22;

        double best = dMain;
        double ang = -4.0, zOrig = 0.85, yOrig = 4.72;
        if (dUp < best)  { best = dUp;  ang = +26.0; zOrig = 1.35; yOrig = 5.08; }
        if (dDn < best)  { best = dDn;  ang = -52.0; zOrig = 0.82; yOrig = 4.02; }
        if (dHub < best) { best = dHub; ang =   0.0; zOrig = 0.00; yOrig = 4.70; }

        double rad = Math.toRadians(ang);
        double perpSigned = -(zAbs - zOrig) * Math.sin(rad) + (y - yOrig) * Math.cos(rad);

        // Canonical thorny vine tendril curling from rose hub outward across the crystal wing (`14dd9ba6`, `ff5a0c80`)!
        double dVine = Math.min(
                sdSegment(zAbs, y, 0.90, 4.45, 2.55, 4.95),
                sdSegment(zAbs, y, 2.55, 4.95, 3.65, 4.62)
        ) - 0.13;
        double isVine = (dVine <= 0.0) ? 1.0 : 0.0;
        if (dVine < best) best = dVine;
        return new double[]{best, perpSigned, isVine};
    }

    /**
     * Exact Sketchfab Blue Rose Sword ricasso silhouette (`4eba2803.jpg`):
     *  - Crisp broad shoulder above rose (`1.34`), deep sculpted concave waist (`0.72`),
     *    sharp angular fang step-out (`1.12`) flaring out before joining the crisp straight parallel blade (`0.88`)!
     */
    private static double ricassoHalfWidth(double y) {
        double t = clampD((y - RICA_Y0) / (RICA_Y1 - RICA_Y0), 0.0, 1.0);
        if (t < 0.12) {
            return lerp(1.06, 1.34, t / 0.12);
        } else if (t < 0.56) {
            double u = (t - 0.12) / 0.44;
            return lerp(1.34, 0.72, smoothstep(0.0, 1.0, u));
        } else if (t < 0.74) {
            double u = (t - 0.56) / 0.18;
            return lerp(0.72, 1.12, u);
        } else {
            double u = (t - 0.74) / 0.26;
            return lerp(1.12, 0.88, u);
        }
    }

    /** Raised sculpted central diamond-crest cheek on ricasso tapering seamlessly into the razor central blade ridge (`4eba2803.jpg`). */
    private static double ricassoAzureInlayWidth(double y) {
        if (y < 5.95 || y > 13.75) return 0.0;
        double outer = ricassoHalfWidth(y);
        if (y < 10.60) {
            return outer * 0.58;
        }
        double u = clampD((y - 10.60) / (13.75 - 10.60), 0.0, 1.0);
        return outer * 0.58 * (1.0 - u); // Flows smoothly to razor zero point right onto the central blade crest!
    }

    private static void paintSolidSwatches(BufferedImage diff, BufferedImage glow) {
        // 1. UV_BLADE_SPINE: Razor-sharp TWO-PLANE cut-diamond crystal blade (`4eba2803.jpg`!):
        //    Exact crisp split at fx = 0.50: cool crystalline aqua bevel (`#24B4CE -> #32C9DF`) vs radiant luminous ice-cyan bevel (`#A6FDFF -> #68F2FF`)!
        {
            int x0 = UV_BLADE_SPINE[0], y0 = UV_BLADE_SPINE[1], w = UV_BLADE_SPINE[2], h = UV_BLADE_SPINE[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    boolean brightPlane = (fx >= 0.50);
                    double distEdge = Math.abs(fx - 0.50) * 2.0; // 0 at sharp central ridge -> 1 at outer edge
                    int col;
                    if (brightPlane) {
                        // Radiant luminous ice-cyan bevel plane (`4eba2803.jpg` lower bright face!)
                        col = mixRgb(0xB8FEFF, 0x62F0FF, distEdge * 0.65);
                        col = mixRgb(col, 0xDCFFFF, (1.0 - fy) * 0.14);
                        // Crisp luminous glow on the radiant plane (clean, even crystalline shine — zero stripes!)
                        int ga = (int) (105 - distEdge * 25);
                        glow.setRGB(x0 + dx, y0 + dy, argb(ga, 62, 165, 185));
                    } else {
                        // Cooler, deeper aqua-teal shaded bevel plane (`4eba2803.jpg` upper shaded face!)
                        col = mixRgb(0x36CDE2, 0x1EA6C2, distEdge * 0.72);
                        col = mixRgb(col, 0x58DEF0, (1.0 - fy) * 0.10);
                    }
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 2. UV_BLADE_BEVEL: Clean two-tone razor outer cutting edges (bright cyan on one side, cool aqua on the other!)
        {
            int x0 = UV_BLADE_BEVEL[0], y0 = UV_BLADE_BEVEL[1], w = UV_BLADE_BEVEL[2], h = UV_BLADE_BEVEL[3];
            for (int dy = 0; dy < h; dy++) {
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    boolean brightSide = (fx >= 0.50);
                    int col = brightSide ? 0x84F7FF : 0x26B5CE;
                    diff.setRGB(x0 + dx, y0 + dy, col);
                    if (brightSide) {
                        glow.setRGB(x0 + dx, y0 + dy, argb(95, 55, 155, 175));
                    }
                }
            }
        }

        // 3. UV_CRYSTAL_FACE: Faceted ice-blue crystal prism & bolster metal (`#A8DEFC -> #2C82C9`)
        {
            int x0 = UV_CRYSTAL_FACE[0], y0 = UV_CRYSTAL_FACE[1], w = UV_CRYSTAL_FACE[2], h = UV_CRYSTAL_FACE[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    int col = (fx < 0.5)
                            ? mixRgb(0xB4E4FF, 0x5CB4EE, fy * 0.65)
                            : mixRgb(0x52ACE8, 0x2674BA, fy * 0.75);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 4. UV_GRIP_SHAFT: Smooth pale glacial ice-white / sky-blue central grip (`270d8712`, `83262f97`)
        {
            int x0 = UV_GRIP_SHAFT[0], y0 = UV_GRIP_SHAFT[1], w = UV_GRIP_SHAFT[2], h = UV_GRIP_SHAFT[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.60 + 0.40 * Math.cos((fx - 0.45) * Math.PI * 1.2);
                    int base = mixRgb(0x88C2E8, 0xD4EEFC, cyl);
                    // Gentle azure tint toward collar & pommel ends like `270d8712.png`
                    double endTint = smoothstep(0.62, 1.0, Math.abs(fy - 0.5) * 2.0);
                    int col = mixRgb(base, 0x4EA6E2, endTint * 0.45);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 5. UV_VINE_BAND: Raised sculpted cerulean braided X-wrap & thorny vine (`14dd9ba6`, `270d8712`)
        {
            int x0 = UV_VINE_BAND[0], y0 = UV_VINE_BAND[1], w = UV_VINE_BAND[2], h = UV_VINE_BAND[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.55 + 0.45 * Math.cos((fx - 0.45) * Math.PI * 1.3);
                    int base = mixRgb(0x1D6FB4, 0x62C0F4, cyl);
                    // Braided diagonal X-vine relief ribs
                    double d1 = Math.abs(((fx * 2.0 + fy * 2.0) % 1.0) - 0.5) * 2.0;
                    double d2 = Math.abs(((fx * 2.0 - fy * 2.0 + 4.0) % 1.0) - 0.5) * 2.0;
                    double braid = 1.0 - Math.min(d1, d2);
                    int col = mixRgb(base, 0xA8E4FF, smoothstep(0.55, 0.95, braid) * 0.45);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 6. UV_SCAB_ICE: Canonical pale glacial ice-blue scabbard body (`2d686506`, `270d8712`, `83262f97`!)
        {
            int x0 = UV_SCAB_ICE[0], y0 = UV_SCAB_ICE[1], w = UV_SCAB_ICE[2], h = UV_SCAB_ICE[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.58 + 0.42 * Math.cos((fx - 0.42) * Math.PI * 1.35);
                    int col = mixRgb(0x6EB3E4, 0xC6E6FA, cyl * 0.88 + (1.0 - fy) * 0.12);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 7. UV_SCAB_COLLAR: Grooved cerulean scabbard throat collar & lower azure tip (`270d8712`, `83262f97`)
        {
            int x0 = UV_SCAB_COLLAR[0], y0 = UV_SCAB_COLLAR[1], w = UV_SCAB_COLLAR[2], h = UV_SCAB_COLLAR[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.52 + 0.48 * Math.cos((fx - 0.42) * Math.PI * 1.4);
                    double groove = Math.sin(fy * Math.PI * 6.0) * 0.15;
                    int col = mixRgb(0x2175BC, 0x72C8F6, clampD(cyl + groove, 0.0, 1.0));
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }
    }

    private static void paintSwordAndScabbardTextures(BufferedImage diff, BufferedImage glow) {
        for (int y = 0; y < TEX; y++) {
            for (int x = 0; x < TEX; x++) {
                diff.setRGB(x, y, 0x00000000);
                glow.setRGB(x, y, 0x00000000);
            }
        }

        paintSolidSwatches(diff, glow);

        // 1. Canonical Compact Faceted Crystal Wings + Thorny Vine Tendrils (`14dd9ba6`, `270d8712`, `ff5a0c80`)
        for (int pass = 0; pass < 2; pass++) {
            int[] uv = (pass == 0) ? UV_WINGS_OUTER : UV_WINGS_RIDGE;
            int x0 = uv[0], y0 = uv[1], w = uv[2], h = uv[3];
            double inset = (pass == 0) ? 0.0 : -0.18;
            for (int dy = 0; dy < h; dy++) {
                double y = lerp(WING_Y1, WING_Y0, (dy + 0.5) / h);
                for (int dx = 0; dx < w; dx++) {
                    double z = lerp(-WING_Z_HALF, +WING_Z_HALF, (dx + 0.5) / w);
                    double zAbs = Math.abs(z);
                    double[] res = evalCanonicalWings(zAbs, y);
                    double sd = res[0];
                    double perpSigned = res[1];
                    boolean isVine = res[2] > 0.5;
                    if (sd <= inset) {
                        int col;
                        if (isVine) {
                            // Deep royal cerulean sculpted thorny vine curling over the pale crystal wing!
                            col = mixRgb(0x185EA0, 0x5CBDF4, clampD(0.5 + perpSigned * 1.5, 0.0, 1.0));
                        } else {
                            double depth = clampD((-sd + inset) / 0.55, 0.0, 1.0);
                            boolean litFacet = (perpSigned >= 0.0);
                            // Frosted glacial ice-blue crystal facets (`#CBEBFF` tip -> `#5FB8EE` mid -> `#246DB2` cool facet!)
                            int baseCol = litFacet
                                    ? mixRgb(0xB8E6FF, 0x5EB6EC, depth * 0.55)
                                    : mixRgb(0x4CA2DF, 0x2268AC, depth * 0.78);
                            double centerCrest = Math.exp(-Math.pow(perpSigned / 0.11, 2.0));
                            double tipFrost = clampD((zAbs - 3.0) / 1.7, 0.0, 1.0);
                            col = mixRgb(baseCol, 0xE6F7FF, Math.max(centerCrest * 0.55, tipFrost * 0.42));
                            double gl = Math.max(centerCrest * 0.55, tipFrost * 0.35);
                            if (gl > 0.32) {
                                double gNorm = (gl - 0.32) / 0.68;
                                glow.setRGB(x0 + dx, y0 + dy, argb((int) (gNorm * 105), (int) (gNorm * 65), (int) (gNorm * 118), (int) (gNorm * 155)));
                            }
                        }
                        diff.setRGB(x0 + dx, y0 + dy, col);
                    }
                }
            }
        }

        // 2a. Backing Rose Calyx + 3 Curved Sepal Leaves (`UV_ROSE_BACK`, `40552021`, `ff5a0c80`)
        {
            int x0 = UV_ROSE_BACK[0], y0 = UV_ROSE_BACK[1], w = UV_ROSE_BACK[2], h = UV_ROSE_BACK[3];
            for (int dy = 0; dy < h; dy++) {
                double py = lerp(+ROSE_R, -ROSE_R, (dy + 0.5) / h);
                for (int dx = 0; dx < w; dx++) {
                    double pz = lerp(-ROSE_R, +ROSE_R, (dx + 0.5) / w);
                    double r = Math.hypot(pz, py);
                    // 3 delicate rose sepal leaves radiating cleanly beneath the 3D blossom (bottom-left, bottom-right, top)
                    double dL1 = sdDiamondCrystal(pz, py, 0.0, 0.0,  +90.0, 1.46, 0.46, 0.45);
                    double dL2 = sdDiamondCrystal(pz, py, 0.0, 0.0, -145.0, 1.44, 0.44, 0.45);
                    double dL3 = sdDiamondCrystal(pz, py, 0.0, 0.0,  -35.0, 1.44, 0.44, 0.45);
                    double dCalyx = r - 1.12;
                    double d = Math.min(dCalyx, Math.min(dL1, Math.min(dL2, dL3)));
                    if (d <= 0.0) {
                        boolean isLeaf = (dCalyx > 0.0);
                        int col = isLeaf
                                ? mixRgb(0x1E6FB4, 0x72CAF8, clampD(-d / 0.38, 0.0, 1.0))
                                : mixRgb(0x154C84, 0x3592D6, clampD(1.0 - r / 1.12, 0.0, 1.0));
                        diff.setRGB(x0 + dx, y0 + dy, col);
                    }
                }
            }
        }

        // 2b. Dedicated Sculpted 3D Royal Ice-Blue Rose Petal Swatch (`UV_ROSE_PETAL` -> `14dd9ba6`, `270d8712`!)
        {
            int x0 = UV_ROSE_PETAL[0], y0 = UV_ROSE_PETAL[1], w = UV_ROSE_PETAL[2], h = UV_ROSE_PETAL[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1); // 0 = outer curled frost lip, 1 = deep sapphire fold base
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double distCenter = Math.abs(fx - 0.5) * 2.0;
                    double baseFold = smoothstep(0.46, 1.00, fy);
                    double topLip = 1.0 - smoothstep(0.0, 0.24, fy);
                    double sideLip = smoothstep(0.68, 1.0, distCenter) * (1.0 - fy * 0.65);
                    // Canonical royal cerulean-blue rose (`#3C9EE0` body, `#144A84` deep sapphire folds, `#DCF4FF` frosted rims!)
                    int col = mixRgb(0x4AAEEB, 0x144A84, baseFold * 0.90 + distCenter * 0.16);
                    col = mixRgb(col, 0xDCF4FF, Math.max(topLip * 0.84, sideLip * 0.45));
                    diff.setRGB(x0 + dx, y0 + dy, col);
                    if (topLip > 0.30) {
                        double gl = (topLip - 0.30) / 0.70;
                        glow.setRGB(x0 + dx, y0 + dy, argb((int) (gl * 100), (int) (gl * 62), (int) (gl * 112), (int) (gl * 150)));
                    }
                }
            }
        }

        // 3. Sculpted Ice-Crystal Ricasso matching `4eba2803.jpg` (same luminous two-plane crystal split seamlessly joining the blade!)
        for (int pass = 0; pass < 2; pass++) {
            int[] uv = (pass == 0) ? UV_RICASSO_OUT : UV_RICASSO_IN;
            int x0 = uv[0], y0 = uv[1], w = uv[2], h = uv[3];
            for (int dy = 0; dy < h; dy++) {
                double y = lerp(RICA_Y1, RICA_Y0, (dy + 0.5) / h);
                double halfW = (pass == 0) ? ricassoHalfWidth(y) : ricassoAzureInlayWidth(y);
                if (halfW <= 0.02) continue;
                for (int dx = 0; dx < w; dx++) {
                    double z = lerp(-RICA_Z_HALF, +RICA_Z_HALF, (dx + 0.5) / w);
                    double zAbs = Math.abs(z);
                    if (zAbs <= halfW) {
                        double frac = zAbs / Math.max(0.04, halfW);
                        boolean brightPlane = (z >= 0.0);
                        int col;
                        if (pass == 0) {
                            // Matches exact two-plane diamond split of blade (`4eba2803.jpg`!)
                            col = brightPlane ? mixRgb(0xB8FEFF, 0x62F0FF, frac * 0.65)
                                              : mixRgb(0x36CDE2, 0x1EA6C2, frac * 0.72);
                            // Bright white-cyan specular flash along the sculpted lower ricasso waist curve (`4eba2803.jpg`!)
                            if (brightPlane && y > 7.2 && y < 11.4 && frac > 0.62) {
                                col = mixRgb(col, 0xE8FFFF, smoothstep(0.62, 0.96, frac) * 0.72);
                            }
                            if (brightPlane) {
                                glow.setRGB(x0 + dx, y0 + dy, argb(95, 58, 158, 180));
                            }
                        } else {
                            // Raised sculpted central diamond cheek plate with crisp two-plane crystal ridge!
                            col = brightPlane ? mixRgb(0xCEFFFF, 0x72F4FF, frac * 0.70)
                                              : mixRgb(0x40D4E8, 0x20A8C4, frac * 0.75);
                            if (brightPlane) {
                                glow.setRGB(x0 + dx, y0 + dy, argb(110, 68, 175, 195));
                            }
                        }
                        diff.setRGB(x0 + dx, y0 + dy, col);
                    }
                }
            }
        }

        // 4. Short, Sharp Chiseled 4-Facet Diamond Spear Tip (`Y = 41.60 .. 44.80`, matching `4eba2803.jpg` far left!)
        {
            int x0 = UV_BLADE_TIP[0], y0 = UV_BLADE_TIP[1], w = UV_BLADE_TIP[2], h = UV_BLADE_TIP[3];
            for (int dy = 0; dy < h; dy++) {
                double y = lerp(TIP_Y1, TIP_Y0, (dy + 0.5) / h);
                double u = clampD((y - TIP_Y0) / (TIP_Y1 - TIP_Y0), 0.0, 1.0);
                double halfW = 0.88 * (1.0 - u); // Crisp straight chiseled diagonal edges!
                for (int dx = 0; dx < w; dx++) {
                    double z = lerp(-TIP_Z_HALF, +TIP_Z_HALF, (dx + 0.5) / w);
                    double zAbs = Math.abs(z);
                    if (zAbs <= halfW && halfW > 0.015) {
                        double frac = zAbs / halfW;
                        boolean brightPlane = (z >= 0.0);
                        int col = brightPlane
                                ? mixRgb(0xC2FFFF, 0x6EF2FF, frac * 0.55)
                                : mixRgb(0x36CDE2, 0x1FA6C2, frac * 0.65);
                        if (u > 0.72) col = mixRgb(col, 0xE6FFFF, (u - 0.72) / 0.28 * 0.45);
                        diff.setRGB(x0 + dx, y0 + dy, col);
                        if (brightPlane) {
                            glow.setRGB(x0 + dx, y0 + dy, argb(105, 65, 170, 190));
                        }
                    }
                }
            }
        }

        // 5. Canonical Gothic Filigree Throat Shield on Scabbard (`270d8712`, `2d686506`, 0% glow!)
        {
            int x0 = UV_SCAB_SHIELD[0], y0 = UV_SCAB_SHIELD[1], w = UV_SCAB_SHIELD[2], h = UV_SCAB_SHIELD[3];
            for (int dy = 0; dy < h; dy++) {
                double y = lerp(SHLD_Y1, SHLD_Y0, (dy + 0.5) / h);
                double t = clampD((y - SHLD_Y0) / (SHLD_Y1 - SHLD_Y0), 0.0, 1.0); // 0=mouth collar, 1=lower point
                // Tapered Gothic lance-shield silhouette matching `270d8712.png`!
                double halfW = (t < 0.16)
                        ? lerp(1.08, 0.88, t / 0.16)
                        : lerp(0.88, 0.0, Math.pow((t - 0.16) / 0.84, 1.15));
                for (int dx = 0; dx < w; dx++) {
                    double z = lerp(-SHLD_Z_HALF, +SHLD_Z_HALF, (dx + 0.5) / w);
                    double zAbs = Math.abs(z);
                    // Crisp small V-notch cutout right at top center (`270d8712`!)
                    double mouthCut = 6.30 - zAbs * 0.85;
                    if (zAbs <= halfW && halfW > 0.02 && y >= mouthCut) {
                        double frac = zAbs / Math.max(0.05, halfW);
                        boolean border = (frac > 0.78) || (y - mouthCut < 0.22);
                        // Ornate Gothic diamond/vine lattice inside the lower shield (`270d8712`)
                        double lat1 = Math.abs(zAbs - Math.abs(Math.sin(t * Math.PI * 2.5)) * halfW * 0.72);
                        double lat2 = Math.abs(zAbs - (1.0 - t) * 0.35);
                        boolean filigree = border || (t > 0.25 && (lat1 < 0.11 || lat2 < 0.09));
                        int col = filigree
                                ? mixRgb(0xE0F4FF, 0x9CD4F4, frac * 0.6)
                                : mixRgb(0x7CBCE6, 0x4E96CC, frac * 0.7 + t * 0.2);
                        diff.setRGB(x0 + dx, y0 + dy, col);
                    }
                }
            }
        }

        // 6. Smooth Tapered Pale-Ice -> Cerulean Scabbard Tip (`83262f97`, `2d686506`, 0% glow!)
        {
            int x0 = UV_SCAB_CHAPE[0], y0 = UV_SCAB_CHAPE[1], w = UV_SCAB_CHAPE[2], h = UV_SCAB_CHAPE[3];
            for (int dy = 0; dy < h; dy++) {
                double y = lerp(CHAP_Y1, CHAP_Y0, (dy + 0.5) / h);
                double u = clampD((y - CHAP_Y0) / (CHAP_Y1 - CHAP_Y0), 0.0, 1.0);
                double halfW = 0.96 * Math.pow(1.0 - u, 0.78);
                for (int dx = 0; dx < w; dx++) {
                    double z = lerp(-CHAP_Z_HALF, +CHAP_Z_HALF, (dx + 0.5) / w);
                    double zAbs = Math.abs(z);
                    if (zAbs <= halfW && halfW > 0.025) {
                        double frac = zAbs / halfW;
                        double cyl = 0.62 + 0.38 * Math.cos(frac * Math.PI * 0.55);
                        // Smooth fade from pale glacial ice (`#A6D5F4`) down to sleek cerulean azure tip (`#3E96D8`)!
                        int pale = mixRgb(0x74B8E8, 0xC6E6FA, cyl);
                        int tip  = mixRgb(0x287EC4, 0x70C6F6, cyl);
                        int col = mixRgb(pale, tip, smoothstep(0.10, 0.92, u));
                        diff.setRGB(x0 + dx, y0 + dy, col);
                    }
                }
            }
        }
    }

    private static List<Bone> buildSwordBones() {
        List<Bone> bones = new ArrayList<>();
        bones.add(new Bone("root", null, 0, 0, 0));

        // 1. Canonical Pale-Ice Hilt + Raised 3D Braided Cerulean X-Wraps + Ring Bolster + Crystal Pommel (`270d8712`, `e64fa2d3`)
        Bone hilt = new Bone("hilt", "root", 0, 0, 0);
        hilt.addCentered(0, -4.90, 0, 0.58, 7.45, 0.68, UV_GRIP_SHAFT);       // Smooth pale glacial-ice central shaft
        // Raised 3D braided cerulean vine-wrap sleeves near collar & pommel (`270d8712`!)
        hilt.addCentered(0, +0.95, 0, 0.70, 1.48, 0.80, UV_VINE_BAND);        // Upper raised X-vine collar wrap
        hilt.addCentered(0, -4.65, 0, 0.70, 1.48, 0.80, UV_VINE_BAND);        // Lower raised X-vine pommel wrap
        hilt.addCentered(0, +2.45, 0, 0.88, 0.78, 0.98, UV_CRYSTAL_FACE);     // Clean cylindrical bolster ring (`e64fa2d3`)
        hilt.addCentered(0, -5.48, 0, 0.74, 0.62, 0.82, UV_CRYSTAL_FACE);     // Faceted crystal pommel base
        hilt.addCentered(0, -6.02, 0, 0.48, 0.56, 0.54, UV_BLADE_SPINE);      // Tapered hexagonal ice-crystal pommel tip
        bones.add(hilt);

        // 2. Canonical Compact Faceted Crystal Wings + Raised 3D Thorny Vine Cords (`14dd9ba6`, `270d8712`, `ff5a0c80`)
        Bone guard = new Bone("crossguard", "root", 0, 4.70, 0);
        guard.addSculptedPlate(0.50, WING_Y0, WING_Y1, WING_Z_HALF, UV_WINGS_OUTER);
        guard.addSculptedPlate(0.78, WING_Y0, WING_Y1, WING_Z_HALF, UV_WINGS_RIDGE);
        // Sculpted 3D primary crystal wing prism cores (chunky architectural ice-crystal depth in side view!)
        guard.addSymZRot(0, 4.65, 2.25, 0.44, 0.42, 2.45, +4.0, 0.0, 0.0, UV_CRYSTAL_FACE);
        // Raised 3D thorny vine tendrils wrapping across both wings (`14dd9ba6`, `ff5a0c80`!)
        guard.addSymZRot(0, 4.75, 2.05, 0.62, 0.16, 2.15, -14.0, 0.0, 0.0, UV_VINE_BAND);
        bones.add(guard);

        // 3. Sculpted Layered 3D Royal Ice-Blue Rose + 3 Sepal Leaves (`14dd9ba6`, `270d8712`, `ff5a0c80`)
        Bone rose = new Bone("blue_rose_emblem", "crossguard", 0, ROSE_CY, 0);
        rose.addCentered(0, ROSE_CY - 0.66, 0, 0.92, 1.32, 0.98, UV_CRYSTAL_FACE);
        rose.addCentered(0, ROSE_CY - 0.48, 0, 0.92, 0.98, 1.32, UV_CRYSTAL_FACE);
        rose.addSculptedPlate(0.76, ROSE_CY - ROSE_R, ROSE_CY + ROSE_R, ROSE_R, UV_ROSE_BACK);
        for (double signX : new double[]{+1.0, -1.0}) {
            // Outer blooming ring (6 angled 3D petal cubes)
            for (int i = 0; i < 6; i++) {
                double ang = Math.toRadians(i * 60.0 + 18.0);
                rose.addRosePetal3D(signX, ROSE_CY, 0.82, 0.48, ang, 46.0, 15.0, 0.15, 0.80, 0.82, UV_ROSE_PETAL);
            }
            // Middle cupped ring (5 angled 3D petal cubes)
            for (int i = 0; i < 5; i++) {
                double ang = Math.toRadians(i * 72.0 + 44.0);
                rose.addRosePetal3D(signX, ROSE_CY, 0.50, 0.68, ang, 30.0, 18.0, 0.14, 0.64, 0.64, UV_ROSE_PETAL);
            }
            // Inner spiral bud whorl (4 tightly cupped 3D petal cubes)
            for (int i = 0; i < 4; i++) {
                double ang = Math.toRadians(i * 90.0 + 22.0);
                rose.addRosePetal3D(signX, ROSE_CY, 0.24, 0.84, ang, 16.0, 22.0, 0.13, 0.44, 0.42, UV_ROSE_PETAL);
            }
        }
        bones.add(rose);

        // 4. Razor Two-Plane Cut-Diamond Crystal Blade + Sculpted Ricasso + Short Chiseled Tip (`4eba2803.jpg`!)
        Bone blade = new Bone("blade", "root", 0, 6.00, 0);
        // 4a. Unbroken single-face two-plane diamond blade (`Y = 5.80 .. 41.70`, ZERO longitudinal cube seams/stripes!)
        blade.addCentered(0, 5.80,  0.00, 0.46, 35.90, 1.62, UV_BLADE_SPINE);  // Crisp 2-plane cut-diamond crystal body
        blade.addCentered(0, 5.80,  0.00, 0.60, 35.90, 0.26, UV_BLADE_SPINE);  // Raised central diamond ridge for true 3D depth
        blade.addCentered(0, 5.80, +0.83, 0.16, 35.90, 0.14, UV_BLADE_BEVEL);  // Razor ice-cyan cutting edge (+Z)
        blade.addCentered(0, 5.80, -0.83, 0.16, 35.90, 0.14, UV_BLADE_BEVEL);  // Razor aqua cutting edge (-Z)

        // 4b. Sculpted ice-crystal ricasso with sharp concave waist & angular fang (`4eba2803.jpg`!)
        blade.addSculptedPlate(0.66, RICA_Y0, RICA_Y1, RICA_Z_HALF, UV_RICASSO_OUT);
        blade.addSculptedPlate(0.84, RICA_Y0, RICA_Y1, RICA_Z_HALF, UV_RICASSO_IN);
        blade.addCentered(0, 5.80, 0, 0.62, 2.00, 1.92, UV_BLADE_SPINE);

        // 4c. Short, sharp chiseled 4-facet diamond spear tip (`Y = 41.60 .. 44.80`) + solid inner taper core
        blade.addSculptedPlate(0.46, TIP_Y0, TIP_Y1, TIP_Z_HALF, UV_BLADE_TIP);
        blade.addCentered(0, 41.60, 0, 0.34, 1.65, 0.72, UV_BLADE_SPINE);
        blade.addCentered(0, 43.20, 0, 0.18, 1.00, 0.32, UV_BLADE_SPINE);
        blade.addSymZRot(0, 43.15, 0.44, 0.18, 3.25, 0.14, +15.2, 0.0, 0.0, UV_BLADE_BEVEL);
        bones.add(blade);

        // 5. Frost Aura bone (kept empty for 16-clip compatibility)
        bones.add(new Bone("frost_aura", "blade", 0, 22.0, 0));
        return bones;
    }

    private static List<Bone> buildScabbardBones() {
        List<Bone> bones = new ArrayList<>();
        bones.add(new Bone("root", null, 0, 0, 0));

        // Canonical Pale Glacial Ice-Blue Smooth Tapered Scabbard (`2d686506`, `270d8712`, `83262f97` — NO dark navy or mid-band!)
        Bone body = new Bone("scabbard_body", "root", 0, 6.0, 0);
        body.addCentered(0,  6.70, 0, 0.74, 16.50, 1.96, UV_SCAB_ICE);        // Upper pale-ice sheath
        body.addCentered(0, 23.10, 0, 0.70, 16.40, 1.86, UV_SCAB_ICE);        // Gently tapering lower pale-ice sheath
        bones.add(body);

        // Canonical Grooved Cerulean Throat Collar + Ornate Gothic Filigree Shield (`270d8712`!)
        Bone locket = new Bone("locket", "root", 0, 6.0, 0);
        locket.addCentered(0, 5.75, 0, 0.84, 1.25, 2.12, UV_SCAB_COLLAR);     // Grooved cerulean throat collar rim
        locket.addSculptedPlate(0.92, SHLD_Y0, SHLD_Y1, SHLD_Z_HALF, UV_SCAB_SHIELD); // Ornate Gothic filigree lance shield
        bones.add(locket);

        // Smooth Tapered Pale-Ice -> Cerulean Scabbard Tip (`83262f97`)
        Bone chape = new Bone("chape", "root", 0, 39.2, 0);
        chape.addSculptedPlate(0.74, CHAP_Y0, CHAP_Y1, CHAP_Z_HALF, UV_SCAB_CHAPE);
        chape.addCentered(0, 39.20, 0, 0.62, 2.60, 1.48, UV_SCAB_ICE);
        chape.addCentered(0, 41.70, 0, 0.46, 2.25, 0.94, UV_SCAB_COLLAR);
        chape.addCentered(0, 43.85, 0, 0.30, 1.65, 0.44, UV_SCAB_COLLAR);
        bones.add(chape);

        return bones;
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.3f", Math.abs(v) < 1e-4 ? 0.0 : v);
    }

    private static String writeGeoJson(String identifier, List<Bone> bones) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"format_version\": \"1.12.0\",\n  \"minecraft:geometry\": [\n    {\n");
        sb.append("      \"description\": {\n");
        sb.append("        \"identifier\": \"").append(identifier).append("\",\n");
        sb.append("        \"texture_width\": ").append(TEX).append(",\n");
        sb.append("        \"texture_height\": ").append(TEX).append(",\n");
        sb.append("        \"visible_bounds_width\": 3.0,\n");
        sb.append("        \"visible_bounds_height\": 4.5,\n");
        sb.append("        \"visible_bounds_offset\": [0.0, 1.2, 0.0]\n");
        sb.append("      },\n      \"bones\": [\n");
        for (int bi = 0; bi < bones.size(); bi++) {
            Bone b = bones.get(bi);
            sb.append("        {\n          \"name\": \"").append(b.name).append("\",\n");
            if (b.parent != null) {
                sb.append("          \"parent\": \"").append(b.parent).append("\",\n");
            }
            sb.append("          \"pivot\": [").append(fmt(b.px)).append(", ").append(fmt(b.py)).append(", ").append(fmt(b.pz)).append("],\n");
            sb.append("          \"cubes\": [");
            for (int ci = 0; ci < b.cubes.size(); ci++) {
                Cube c = b.cubes.get(ci);
                sb.append("\n            {\n");
                sb.append("              \"origin\": [").append(fmt(c.ox)).append(", ").append(fmt(c.oy)).append(", ").append(fmt(c.oz)).append("],\n");
                sb.append("              \"size\": [").append(fmt(c.sx)).append(", ").append(fmt(c.sy)).append(", ").append(fmt(c.sz)).append("],\n");
                if (c.hasRot) {
                    sb.append("              \"pivot\": [").append(fmt(c.px)).append(", ").append(fmt(c.py)).append(", ").append(fmt(c.pz)).append("],\n");
                    sb.append("              \"rotation\": [").append(fmt(c.rx)).append(", ").append(fmt(c.ry)).append(", ").append(fmt(c.rz)).append("],\n");
                }
                sb.append("              \"uv\": {\n");
                String[] dirs = {"north", "south", "east", "west", "up", "down"};
                for (int di = 0; di < dirs.length; di++) {
                    int[] u = (dirs[di].equals("east") || dirs[di].equals("west")) ? c.uvSideX : c.uvOther;
                    sb.append("                \"").append(dirs[di]).append("\": {\"uv\": [")
                      .append(u[0]).append(", ").append(u[1]).append("], \"uv_size\": [")
                      .append(u[2]).append(", ").append(u[3]).append("]}");
                    sb.append(di + 1 < dirs.length ? ",\n" : "\n");
                }
                sb.append("              }\n            }");
                if (ci + 1 < b.cubes.size()) sb.append(",");
            }
            sb.append(b.cubes.isEmpty() ? "]\n        }" : "\n          ]\n        }");
            sb.append(bi + 1 < bones.size() ? ",\n" : "\n");
        }
        sb.append("      ]\n    }\n  ]\n}\n");
        return sb.toString();
    }

    private static String writeStaticAnimations(String prefix, String[] clips, double[] lens, boolean[] loops) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"format_version\": \"1.8.0\",\n  \"animations\": {\n");
        for (int i = 0; i < clips.length; i++) {
            sb.append("    \"animation.").append(prefix).append(".").append(clips[i]).append("\": {\n");
            if (loops[i]) {
                sb.append("      \"loop\": true,\n");
            }
            sb.append("      \"animation_length\": ").append(fmt(lens[i])).append(",\n");
            sb.append("      \"bones\": {}\n    }");
            sb.append(i + 1 < clips.length ? ",\n" : "\n");
        }
        sb.append("  }\n}\n");
        return sb.toString();
    }

    private static String writeItemModelJson() {
        return """
                {
                  "parent": "builtin/entity",
                  "gui_light": "front",
                  "textures": {
                    "particle": "abyssalrpg:item/blue_rose_sword"
                  },
                  "display": {
                    "thirdperson_righthand": { "rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0] },
                    "thirdperson_lefthand":  { "rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0] },
                    "firstperson_righthand": { "rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0] },
                    "firstperson_lefthand":  { "rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0] },
                    "ground":                { "rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0] },
                    "fixed":                 { "rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0] },
                    "gui":                   { "rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0] }
                  }
                }
                """;
    }

    public static void main(String[] args) throws IOException {
        Files.createDirectories(ASSETS.resolve("geo\\item"));
        Files.createDirectories(ASSETS.resolve("textures\\item"));
        Files.createDirectories(ASSETS.resolve("animations\\item"));
        Files.createDirectories(ASSETS.resolve("models\\item"));

        BufferedImage diff = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);
        BufferedImage glow = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);
        paintSwordAndScabbardTextures(diff, glow);

        ImageIO.write(diff, "png", ASSETS.resolve("textures\\item\\blue_rose_sword.png").toFile());
        ImageIO.write(glow, "png", ASSETS.resolve("textures\\item\\blue_rose_sword_glowmask.png").toFile());
        ImageIO.write(diff, "png", ASSETS.resolve("textures\\item\\blue_rose_scabbard.png").toFile());
        ImageIO.write(glow, "png", ASSETS.resolve("textures\\item\\blue_rose_scabbard_glowmask.png").toFile());

        List<Bone> swordBones = buildSwordBones();
        List<Bone> scabBones = buildScabbardBones();
        Files.writeString(ASSETS.resolve("geo\\item\\blue_rose_sword.geo.json"),
                writeGeoJson("geometry.blue_rose_sword", swordBones), StandardCharsets.UTF_8);
        Files.writeString(ASSETS.resolve("geo\\item\\blue_rose_scabbard.geo.json"),
                writeGeoJson("geometry.blue_rose_scabbard", scabBones), StandardCharsets.UTF_8);

        String[] swordClips = {
                "draw", "sheath", "idle", "sprint", "airborne", "sneak",
                "attack_1", "attack_2", "attack_3", "attack_4", "attack_5",
                "air_slash", "dash_thrust", "crouch_uppercut", "weapon_art_1", "weapon_art_2"
        };
        double[] swordLens = {
                0.30, 0.28, 2.40, 0.80, 1.00, 1.20,
                0.28, 0.28, 0.30, 0.34, 0.44,
                0.36, 0.30, 0.32, 0.56, 0.64
        };
        boolean[] swordLoops = {
                false, false, true, true, true, true,
                false, false, false, false, false,
                false, false, false, false, false
        };
        Files.writeString(ASSETS.resolve("animations\\item\\blue_rose_sword.animation.json"),
                writeStaticAnimations("blue_rose_sword", swordClips, swordLens, swordLoops), StandardCharsets.UTF_8);

        String[] scabClips = {"idle", "draw", "sheath"};
        double[] scabLens = {2.00, 0.30, 0.28};
        boolean[] scabLoops = {true, false, false};
        Files.writeString(ASSETS.resolve("animations\\item\\blue_rose_scabbard.animation.json"),
                writeStaticAnimations("blue_rose_scabbard", scabClips, scabLens, scabLoops), StandardCharsets.UTF_8);

        Files.writeString(ASSETS.resolve("models\\item\\blue_rose_sword.json"),
                writeItemModelJson(), StandardCharsets.UTF_8);

        int swordCubes = swordBones.stream().mapToInt(b -> b.cubes.size()).sum();
        int scabCubes = scabBones.stream().mapToInt(b -> b.cubes.size()).sum();
        System.out.println("Generated Canonical SAO Blue Rose Sword v4 (" + swordCubes + " cubes) & Pale-Ice Scabbard (" + scabCubes + " cubes)!");
    }
}

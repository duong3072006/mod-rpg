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
    private static final int[] UV_ROSE_PETAL   = {144, 208, 128, 128}; // High-contrast sculpted 3D petal face (#DCFFFF/#98FAFF curled rim -> #46D4F7 body -> #155A8E deep fold)
    private static final int[] UV_ROSE_RIM     = {284, 212, 108, 120}; // Luminous frosted petal edge rim (#D8FFFF -> #98FAFF) so every petal ring pops in 3D!
    private static final int[] UV_RICASSO_OUT  = {  8, 344, 128, 160}; // Sharp angular faceted ice-crystal ricasso body
    private static final int[] UV_RICASSO_IN   = {144, 344, 128, 160}; // Raised sharp faceted central diamond ridge inlay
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

        Cube(double ox, double oy, double oz, double sx, double sy, double sz,
             double rx, double ry, double rz, double px, double py, double pz, int[] uvSideX, int[] uvOther) {
            this(ox, oy, oz, sx, sy, sz, rx, ry, rz, px, py, pz, true, uvSideX, uvOther);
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

        void addCenteredRotDual(double cx, double cy, double cz, double sx, double sy, double sz,
                                double rx, double ry, double rz, int[] uvSideX, int[] uvOther) {
            cubes.add(new Cube(cx - sx * 0.5, cy - sy * 0.5, cz - sz * 0.5, sx, sy, sz, rx, ry, rz, cx, cy, cz, uvSideX, uvOther));
        }

        void addSymZRot(double cx, double cy, double czPos, double sx, double sy, double sz,
                        double rxPos, double ryPos, double rzPos, int[] uv) {
            addCenteredRot(cx, cy, +czPos, sx, sy, sz, +rxPos, +ryPos, +rzPos, uv);
            addCenteredRot(cx, cy, -czPos, sx, sy, sz, -rxPos, -ryPos, +rzPos, uv);
        }

        /** Places a real 3D angled rose petal cube around the ±X face with exact Bedrock/GeckoLib Rz*Ry*Rx Euler angles! */
        void addRosePetal3D(double signX, double roseCy, double ringR, double xOffset, double angleRad,
                            double cupDeg, double twistDeg, double thickness, double petalH, double petalW,
                            int[] uvFace, int[] uvEdge) {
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
            addCenteredRotDual(cx, cy, cz, thickness, petalH, petalW, rx, ry, rz, uvFace, uvEdge);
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
     * Streamlined, sharp faceted diamond ice-crystal wings flanking the 3D rose:
     *  - Sleek primary elongated faceted diamond wing sweeping cleanly outward-upward (+7°, Z = 0.85 .. 4.80)
     *  - Crisp secondary upper diamond shard tucked neatly parallel (+28°, clean gap, zero clutter)
     *  - Crisp downward hilt-side diamond crystal accent (-46°)
     * Returns {sd, perpSigned, isSecondary(0/1)}.
     */
    private static double[] evalCanonicalWings(double zAbs, double y) {
        double dMain = sdDiamondCrystal(zAbs, y, 0.82, 4.68,  +7.0, 4.00, 0.72, 0.36);
        double dUp   = sdDiamondCrystal(zAbs, y, 1.32, 5.20, +28.0, 2.20, 0.44, 0.38);
        double dDn   = sdDiamondCrystal(zAbs, y, 0.86, 4.18, -46.0, 2.05, 0.46, 0.40);
        double dHub  = Math.hypot(Math.max(0.0, zAbs - 0.95), Math.max(0.0, Math.abs(y - 4.70) - 0.52)) - 0.16;

        double best = dMain;
        double ang = +7.0, zOrig = 0.82, yOrig = 4.68;
        if (dUp < best)  { best = dUp;  ang = +28.0; zOrig = 1.32; yOrig = 5.20; }
        if (dDn < best)  { best = dDn;  ang = -46.0; zOrig = 0.86; yOrig = 4.18; }
        if (dHub < best) { best = dHub; ang =   0.0; zOrig = 0.00; yOrig = 4.70; }

        double rad = Math.toRadians(ang);
        double perpSigned = -(zAbs - zOrig) * Math.sin(rad) + (y - yOrig) * Math.cos(rad);
        return new double[]{best, perpSigned, 0.0};
    }

    /**
     * Razor-sharp angular faceted diamond ricasso silhouette (zero bulbous oval curves!):
     *  - Crisp straight-line faceted guard seat (1.00 -> 1.14), sharp linear inward notch taper (1.14 -> 0.74),
     *    sharp angular diamond fang step-out (0.74 -> 1.04), and straight chiseled taper into the parallel blade (0.86)!
     */
    private static double ricassoHalfWidth(double y) {
        double t = clampD((y - RICA_Y0) / (RICA_Y1 - RICA_Y0), 0.0, 1.0);
        if (t < 0.12) {
            return lerp(1.00, 1.14, t / 0.12);
        } else if (t < 0.46) {
            return lerp(1.14, 0.74, (t - 0.12) / 0.34);
        } else if (t < 0.66) {
            return lerp(0.74, 1.04, (t - 0.46) / 0.20);
        } else {
            return lerp(1.04, 0.86, (t - 0.66) / 0.34);
        }
    }

    /** Raised sharp faceted central diamond ridge on ricasso tapering linearly into the razor central blade crest. */
    private static double ricassoAzureInlayWidth(double y) {
        if (y < 5.90 || y > 13.70) return 0.0;
        double outer = ricassoHalfWidth(y);
        if (y < 10.60) {
            return outer * 0.50;
        }
        double u = clampD((y - 10.60) / (13.70 - 10.60), 0.0, 1.0);
        return outer * 0.50 * (1.0 - u);
    }

    private static void paintSolidSwatches(BufferedImage diff, BufferedImage glow) {
        // 1. UV_BLADE_SPINE: Luminous two-plane cut-diamond ice-cyan blade (#98FAFF ridge -> #46D4F7 bevel -> #289CC7 shaded edge)
        {
            int x0 = UV_BLADE_SPINE[0], y0 = UV_BLADE_SPINE[1], w = UV_BLADE_SPINE[2], h = UV_BLADE_SPINE[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    boolean brightPlane = (fx >= 0.50);
                    double distEdge = Math.abs(fx - 0.50) * 2.0; // 0 at razor central ridge -> 1 at outer cutting edge
                    double ridgeFlash = Math.exp(-Math.pow(distEdge / 0.16, 2.0));
                    int col;
                    if (brightPlane) {
                        col = mixRgb(0x98FAFF, 0x46D4F7, distEdge * 0.62);
                        col = mixRgb(col, 0xDCFFFF, Math.max(ridgeFlash * 0.72, (1.0 - fy) * 0.16));
                        int ga = (int) (125 + ridgeFlash * 55 - distEdge * 25);
                        glow.setRGB(x0 + dx, y0 + dy, argb(ga, 102, 224, 245));
                    } else {
                        col = mixRgb(0x46D4F7, 0x289CC7, distEdge * 0.82);
                        col = mixRgb(col, 0x98FAFF, ridgeFlash * 0.58);
                        if (ridgeFlash > 0.25) {
                            int ga = (int) (ridgeFlash * 115);
                            glow.setRGB(x0 + dx, y0 + dy, argb(ga, 80, 198, 226));
                        }
                    }
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 2. UV_BLADE_BEVEL: Crisp luminous razor cutting edges (#98FAFF bright edge / #289CC7 cool aqua edge)
        {
            int x0 = UV_BLADE_BEVEL[0], y0 = UV_BLADE_BEVEL[1], w = UV_BLADE_BEVEL[2], h = UV_BLADE_BEVEL[3];
            for (int dy = 0; dy < h; dy++) {
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    boolean brightSide = (fx >= 0.50);
                    int col = brightSide ? 0x98FAFF : 0x32B8DE;
                    diff.setRGB(x0 + dx, y0 + dy, col);
                    if (brightSide) {
                        glow.setRGB(x0 + dx, y0 + dy, argb(120, 96, 218, 242));
                    } else {
                        glow.setRGB(x0 + dx, y0 + dy, argb(42, 40, 150, 190));
                    }
                }
            }
        }

        // 3. UV_CRYSTAL_FACE: Luminous faceted ice-cyan diamond prism (#98FAFF -> #46D4F7 -> #289CC7)
        {
            int x0 = UV_CRYSTAL_FACE[0], y0 = UV_CRYSTAL_FACE[1], w = UV_CRYSTAL_FACE[2], h = UV_CRYSTAL_FACE[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double crest = Math.exp(-Math.pow((fx - 0.5) / 0.14, 2.0));
                    int col = (fx < 0.5)
                            ? mixRgb(0x98FAFF, 0x46D4F7, fy * 0.55)
                            : mixRgb(0x46D4F7, 0x289CC7, fy * 0.72);
                    col = mixRgb(col, 0xD8FFFF, crest * 0.45);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                    if (fx < 0.5 || crest > 0.35) {
                        int ga = (int) (78 + crest * 58);
                        glow.setRGB(x0 + dx, y0 + dy, argb(ga, 86, 212, 240));
                    }
                }
            }
        }

        // 4. UV_GRIP_SHAFT: Bright frosted ice-cyan grip shaft (#B8F8FF -> #58D8F7)
        {
            int x0 = UV_GRIP_SHAFT[0], y0 = UV_GRIP_SHAFT[1], w = UV_GRIP_SHAFT[2], h = UV_GRIP_SHAFT[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.58 + 0.42 * Math.cos((fx - 0.45) * Math.PI * 1.2);
                    int base = mixRgb(0x52C8EE, 0xC6FAFF, cyl);
                    double endTint = smoothstep(0.62, 1.0, Math.abs(fy - 0.5) * 2.0);
                    int col = mixRgb(base, 0x289CC7, endTint * 0.42);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 5. UV_VINE_BAND: Crisp cerulean-cyan braided X-wrap (#98FAFF highlights -> #46D4F7 -> #289CC7)
        {
            int x0 = UV_VINE_BAND[0], y0 = UV_VINE_BAND[1], w = UV_VINE_BAND[2], h = UV_VINE_BAND[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.55 + 0.45 * Math.cos((fx - 0.45) * Math.PI * 1.3);
                    int base = mixRgb(0x289CC7, 0x5ADCF8, cyl);
                    double d1 = Math.abs(((fx * 2.0 + fy * 2.0) % 1.0) - 0.5) * 2.0;
                    double d2 = Math.abs(((fx * 2.0 - fy * 2.0 + 4.0) % 1.0) - 0.5) * 2.0;
                    double braid = 1.0 - Math.min(d1, d2);
                    int col = mixRgb(base, 0x98FAFF, smoothstep(0.55, 0.95, braid) * 0.65);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 6. UV_SCAB_ICE: Luminous pale glacial ice-cyan scabbard body (#A8F2FF -> #4BC4EB)
        {
            int x0 = UV_SCAB_ICE[0], y0 = UV_SCAB_ICE[1], w = UV_SCAB_ICE[2], h = UV_SCAB_ICE[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.58 + 0.42 * Math.cos((fx - 0.42) * Math.PI * 1.35);
                    int col = mixRgb(0x4CBCE6, 0xB8F4FF, cyl * 0.88 + (1.0 - fy) * 0.12);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                }
            }
        }

        // 7. UV_SCAB_COLLAR: Grooved cerulean scabbard throat collar & azure tip (#46D4F7 -> #289CC7)
        {
            int x0 = UV_SCAB_COLLAR[0], y0 = UV_SCAB_COLLAR[1], w = UV_SCAB_COLLAR[2], h = UV_SCAB_COLLAR[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double cyl = 0.52 + 0.48 * Math.cos((fx - 0.42) * Math.PI * 1.4);
                    double groove = Math.sin(fy * Math.PI * 6.0) * 0.15;
                    int col = mixRgb(0x289CC7, 0x7CEBFF, clampD(cyl + groove, 0.0, 1.0));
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

        // 1. Streamlined Sharp Faceted Diamond Ice-Crystal Wings (#98FAFF ridge / #46D4F7 bevel / #289CC7 cool facet)
        for (int pass = 0; pass < 2; pass++) {
            int[] uv = (pass == 0) ? UV_WINGS_OUTER : UV_WINGS_RIDGE;
            int x0 = uv[0], y0 = uv[1], w = uv[2], h = uv[3];
            double inset = (pass == 0) ? 0.0 : -0.16;
            for (int dy = 0; dy < h; dy++) {
                double y = lerp(WING_Y1, WING_Y0, (dy + 0.5) / h);
                for (int dx = 0; dx < w; dx++) {
                    double z = lerp(-WING_Z_HALF, +WING_Z_HALF, (dx + 0.5) / w);
                    double zAbs = Math.abs(z);
                    double[] res = evalCanonicalWings(zAbs, y);
                    double sd = res[0];
                    double perpSigned = res[1];
                    if (sd <= inset) {
                        double depth = clampD((-sd + inset) / 0.50, 0.0, 1.0);
                        boolean litFacet = (perpSigned >= 0.0);
                        int baseCol = litFacet
                                ? mixRgb(0x98FAFF, 0x46D4F7, depth * 0.58)
                                : mixRgb(0x46D4F7, 0x289CC7, depth * 0.80);
                        double centerCrest = Math.exp(-Math.pow(perpSigned / 0.09, 2.0));
                        double edgeSpark = 1.0 - smoothstep(0.0, 0.14, -(sd - inset));
                        double tipFrost = clampD((zAbs - 2.8) / 1.8, 0.0, 1.0);
                        int col = mixRgb(baseCol, 0xDCFFFF, Math.max(centerCrest * 0.72, Math.max(tipFrost * 0.45, edgeSpark * 0.35)));
                        diff.setRGB(x0 + dx, y0 + dy, col);

                        double gl = Math.max(centerCrest * 0.85, Math.max(litFacet ? 0.45 : 0.16, tipFrost * 0.60));
                        if (gl > 0.18) {
                            glow.setRGB(x0 + dx, y0 + dy, argb((int) (gl * 145), (int) (gl * 105), (int) (gl * 218), (int) (gl * 245)));
                        }
                    }
                }
            }
        }

        // 2a. Backing Rose Calyx + 3 Sharp Faceted Sepal Leaves (`UV_ROSE_BACK`)
        {
            int x0 = UV_ROSE_BACK[0], y0 = UV_ROSE_BACK[1], w = UV_ROSE_BACK[2], h = UV_ROSE_BACK[3];
            for (int dy = 0; dy < h; dy++) {
                double py = lerp(+ROSE_R, -ROSE_R, (dy + 0.5) / h);
                for (int dx = 0; dx < w; dx++) {
                    double pz = lerp(-ROSE_R, +ROSE_R, (dx + 0.5) / w);
                    double r = Math.hypot(pz, py);
                    double dL1 = sdDiamondCrystal(pz, py, 0.0, 0.0,  +90.0, 1.44, 0.40, 0.42);
                    double dL2 = sdDiamondCrystal(pz, py, 0.0, 0.0, -145.0, 1.42, 0.38, 0.42);
                    double dL3 = sdDiamondCrystal(pz, py, 0.0, 0.0,  -35.0, 1.42, 0.38, 0.42);
                    double dCalyx = r - 1.00;
                    double d = Math.min(dCalyx, Math.min(dL1, Math.min(dL2, dL3)));
                    if (d <= 0.0) {
                        boolean isLeaf = (dCalyx > 0.0);
                        int col = isLeaf
                                ? mixRgb(0x289CC7, 0x98FAFF, clampD(-d / 0.34, 0.0, 1.0))
                                : mixRgb(0x165A8E, 0x289CC7, clampD(1.0 - r / 1.00, 0.0, 1.0));
                        diff.setRGB(x0 + dx, y0 + dy, col);
                    }
                }
            }
        }

        // 2b. High-Contrast Sculpted 3D Blooming Rose Petal Face (`UV_ROSE_PETAL`):
        //     Bright luminous curled rim (#DCFFFF / #98FAFF) framing rich ice-cyan body (#46D4F7) & deep inner cup fold (#14588A)!
        {
            int x0 = UV_ROSE_PETAL[0], y0 = UV_ROSE_PETAL[1], w = UV_ROSE_PETAL[2], h = UV_ROSE_PETAL[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1); // 0 = outer curled luminous petal lip, 1 = deep cupped base fold
                for (int dx = 0; dx < w; dx++) {
                    double fx = dx / (double) Math.max(1, w - 1);
                    double distCenter = Math.abs(fx - 0.5) * 2.0;
                    // Subtle petal vein cup curvature so every petal reads unmistakably as a curved blooming rose petal!
                    double cupArch = Math.sqrt(Math.max(0.0, 1.0 - distCenter * distCenter * 0.55));
                    double lipDist = fy + (1.0 - cupArch) * 0.28;
                    double topLip = 1.0 - smoothstep(0.0, 0.28, lipDist);
                    double sideLip = smoothstep(0.72, 1.0, distCenter) * (1.0 - fy * 0.65);
                    double deepBase = smoothstep(0.42, 0.96, fy);
                    double innerCupShade = (1.0 - distCenter * 0.45) * smoothstep(0.32, 0.88, fy);

                    int col = mixRgb(0x46D4F7, 0x289CC7, smoothstep(0.22, 0.65, fy) * 0.78);
                    col = mixRgb(col, 0x135488, clampD(deepBase * 0.82 + innerCupShade * 0.35, 0.0, 1.0));
                    col = mixRgb(col, 0x98FAFF, Math.max(topLip * 0.88, sideLip * 0.58));
                    col = mixRgb(col, 0xE6FFFF, Math.pow(topLip, 2.2) * 0.75);
                    diff.setRGB(x0 + dx, y0 + dy, col);

                    double gl = Math.max(topLip * 0.95, sideLip * 0.55);
                    if (gl > 0.20) {
                        glow.setRGB(x0 + dx, y0 + dy, argb((int) (gl * 165), (int) (gl * 125), (int) (gl * 232), (int) (gl * 255)));
                    }
                }
            }
        }

        // 2c. Luminous Curled Petal Rim Swatch (`UV_ROSE_RIM`) for the thin thickness edges of every 3D petal cube!
        {
            int x0 = UV_ROSE_RIM[0], y0 = UV_ROSE_RIM[1], w = UV_ROSE_RIM[2], h = UV_ROSE_RIM[3];
            for (int dy = 0; dy < h; dy++) {
                double fy = dy / (double) Math.max(1, h - 1);
                for (int dx = 0; dx < w; dx++) {
                    int col = mixRgb(0xDCFFFF, 0x98FAFF, fy * 0.75);
                    diff.setRGB(x0 + dx, y0 + dy, col);
                    glow.setRGB(x0 + dx, y0 + dy, argb((int) (145 - fy * 45), 118, 232, 255));
                }
            }
        }

        // 3. Sharp Angular Faceted Ice-Crystal Ricasso (#98FAFF crest -> #46D4F7 bevel -> #289CC7 outer chamfer)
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
                        double ridgeFlash = Math.exp(-Math.pow(frac / 0.18, 2.0));
                        int col;
                        if (pass == 0) {
                            col = brightPlane ? mixRgb(0x98FAFF, 0x46D4F7, frac * 0.68)
                                              : mixRgb(0x46D4F7, 0x289CC7, frac * 0.82);
                            col = mixRgb(col, 0xDCFFFF, ridgeFlash * 0.55);
                            // Crisp faceted edge highlight at angular diamond bevel boundary
                            if (frac > 0.80) {
                                col = mixRgb(col, brightPlane ? 0xDCFFFF : 0x62E2FA, smoothstep(0.80, 1.0, frac) * 0.65);
                            }
                            if (brightPlane || ridgeFlash > 0.30) {
                                int ga = (int) (brightPlane ? (115 + ridgeFlash * 40 - frac * 22) : (ridgeFlash * 100));
                                glow.setRGB(x0 + dx, y0 + dy, argb(ga, 95, 218, 244));
                            }
                        } else {
                            // Sharp chiseled central diamond spine plate flowing seamlessly into blade ridge!
                            col = brightPlane ? mixRgb(0xC8FFFF, 0x6AE8FA, frac * 0.65)
                                              : mixRgb(0x46D4F7, 0x289CC7, frac * 0.78);
                            col = mixRgb(col, 0xE6FFFF, ridgeFlash * 0.68);
                            int ga = (int) (brightPlane ? (130 + ridgeFlash * 42) : (55 + ridgeFlash * 85));
                            glow.setRGB(x0 + dx, y0 + dy, argb(ga, 108, 228, 250));
                        }
                        diff.setRGB(x0 + dx, y0 + dy, col);
                    }
                }
            }
        }

        // 4. Short, Sharp Chiseled 4-Facet Diamond Spear Tip (`Y = 41.60 .. 44.80`)
        {
            int x0 = UV_BLADE_TIP[0], y0 = UV_BLADE_TIP[1], w = UV_BLADE_TIP[2], h = UV_BLADE_TIP[3];
            for (int dy = 0; dy < h; dy++) {
                double y = lerp(TIP_Y1, TIP_Y0, (dy + 0.5) / h);
                double u = clampD((y - TIP_Y0) / (TIP_Y1 - TIP_Y0), 0.0, 1.0);
                double halfW = 0.86 * (1.0 - u);
                for (int dx = 0; dx < w; dx++) {
                    double z = lerp(-TIP_Z_HALF, +TIP_Z_HALF, (dx + 0.5) / w);
                    double zAbs = Math.abs(z);
                    if (zAbs <= halfW && halfW > 0.015) {
                        double frac = zAbs / halfW;
                        boolean brightPlane = (z >= 0.0);
                        double ridgeFlash = Math.exp(-Math.pow(frac / 0.18, 2.0));
                        int col = brightPlane
                                ? mixRgb(0x98FAFF, 0x46D4F7, frac * 0.55)
                                : mixRgb(0x46D4F7, 0x289CC7, frac * 0.72);
                        col = mixRgb(col, 0xDCFFFF, Math.max(ridgeFlash * 0.65, u > 0.68 ? (u - 0.68) / 0.32 * 0.55 : 0.0));
                        diff.setRGB(x0 + dx, y0 + dy, col);
                        if (brightPlane || ridgeFlash > 0.25) {
                            int ga = (int) (brightPlane ? (130 + ridgeFlash * 42) : (ridgeFlash * 105));
                            glow.setRGB(x0 + dx, y0 + dy, argb(ga, 104, 224, 248));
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

        // 2. Streamlined Sharp Faceted Diamond Ice-Crystal Wings (clean silhouette, aligned 3D prism cores!)
        Bone guard = new Bone("crossguard", "root", 0, 4.70, 0);
        guard.addSculptedPlate(0.46, WING_Y0, WING_Y1, WING_Z_HALF, UV_WINGS_OUTER);
        guard.addSculptedPlate(0.76, WING_Y0, WING_Y1, WING_Z_HALF, UV_WINGS_RIDGE);
        // Clean 3D diamond prism core aligned strictly along the primary +7° crystal wing (zero mismatched stray bars!)
        guard.addSymZRot(0, 4.92, 2.30, 0.42, 0.36, 2.55, -7.0, 0.0, 0.0, UV_CRYSTAL_FACE);
        bones.add(guard);

        // 3. Sculpted Layered 3D Blooming Ice-Rose (3 stepped overlapping petal rings + frosted rims + glowing heart!)
        Bone rose = new Bone("blue_rose_emblem", "crossguard", 0, ROSE_CY, 0);
        rose.addCentered(0, ROSE_CY - 0.44, 0, 0.62, 0.88, 0.88, UV_CRYSTAL_FACE);
        rose.addSculptedPlate(0.68, ROSE_CY - ROSE_R, ROSE_CY + ROSE_R, ROSE_R, UV_ROSE_BACK);
        for (double signX : new double[]{+1.0, -1.0}) {
            // Outer blooming ring (6 wide open layered 3D petals with luminous frosted rims)
            for (int i = 0; i < 6; i++) {
                double ang = Math.toRadians(i * 60.0 + 15.0);
                rose.addRosePetal3D(signX, ROSE_CY, 0.88, 0.48, ang, 52.0, 18.0, 0.14, 0.86, 0.88, UV_ROSE_PETAL, UV_ROSE_RIM);
            }
            // Middle cupped ring (5 interleaved 3D petals projecting further outward in crisp relief)
            for (int i = 0; i < 5; i++) {
                double ang = Math.toRadians(i * 72.0 + 47.0);
                rose.addRosePetal3D(signX, ROSE_CY, 0.54, 0.72, ang, 32.0, 22.0, 0.14, 0.68, 0.70, UV_ROSE_PETAL, UV_ROSE_RIM);
            }
            // Inner spiral bud whorl (4 tightly cupped vertical petals)
            for (int i = 0; i < 4; i++) {
                double ang = Math.toRadians(i * 90.0 + 24.0);
                rose.addRosePetal3D(signX, ROSE_CY, 0.24, 0.90, ang, 14.0, 26.0, 0.13, 0.46, 0.44, UV_ROSE_PETAL, UV_ROSE_RIM);
            }
            // Luminous frosted central bud heart
            rose.addCentered(signX * 0.94, ROSE_CY - 0.13, 0.0, 0.18, 0.26, 0.26, UV_ROSE_RIM);
        }
        bones.add(rose);

        // 4. Razor Two-Plane Cut-Diamond Crystal Blade + Sharp Angular Faceted Ricasso + Short Chiseled Tip
        Bone blade = new Bone("blade", "root", 0, 6.00, 0);
        // 4a. Unbroken single-face two-plane diamond blade (`Y = 5.80 .. 41.70`, ZERO longitudinal cube seams/stripes!)
        blade.addCentered(0, 5.80,  0.00, 0.46, 35.90, 1.58, UV_BLADE_SPINE);  // Crisp 2-plane cut-diamond crystal body
        blade.addCentered(0, 5.80,  0.00, 0.60, 35.90, 0.26, UV_BLADE_SPINE);  // Raised central diamond ridge for true 3D depth
        blade.addCentered(0, 5.80, +0.81, 0.16, 35.90, 0.14, UV_BLADE_BEVEL);  // Razor ice-cyan cutting edge (+Z)
        blade.addCentered(0, 5.80, -0.81, 0.16, 35.90, 0.14, UV_BLADE_BEVEL);  // Razor aqua cutting edge (-Z)

        // 4b. Sharp angular faceted ice-crystal ricasso (zero oval bulge!)
        blade.addSculptedPlate(0.64, RICA_Y0, RICA_Y1, RICA_Z_HALF, UV_RICASSO_OUT);
        blade.addSculptedPlate(0.84, RICA_Y0, RICA_Y1, RICA_Z_HALF, UV_RICASSO_IN);
        blade.addCentered(0, 5.80, 0, 0.58, 1.85, 1.24, UV_BLADE_SPINE);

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

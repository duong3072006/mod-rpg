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
 * **Night-Sky Blade v3 & Midnight-Navy V-Notch Scabbard** (1:1 Faithful Dark Matte/Metallic Redesign):
 *  - Zero plastic neon, zero glowing crossguard gems, zero glowing center blade stripe (100% transparent glowmask).
 *  - Ultra-sleek proportions matching `image_352ba8.png` (Insomnia.blend Sketchfab reference):
 *    * Blade: straight parallel dark obsidian-plum (`#110D1A -> #1B1429`) + dark metallic violet bevel (`#2E2042`)
 *             + seamless zero-staircase angled bevel spear tip (`2` angled 3D edge rails + SDF smooth alpha-cutout core).
 *    * Crossguard: ultra-clean thin sculpted 3-part Gothic fleur-de-lis (`lá bích` ricasso plate + curved quillon petals
 *             + compact lower collar) in matte-metallic dark violet steel (`#1E152B -> #322247`), 6 clean cubes total.
 *    * Grip & Pommel: ~20% slimmer sleek charcoal grip (`#121216`) + compact refined chamfered pommel.
 *    * Scabbard: rich midnight navy pebble-leather (`#141A33`) + crisp 3-chevron dark gunmetal V-notch throat (`#22242B`, edge `#3A3D47`).
 */
public final class BuildNightSkyAssets {
    private static final Path ASSETS = Path.of("D:\\cremod\\mod-rpg\\src\\main\\resources\\assets\\abyssalrpg");
    private static final int TEX = 512;

    // Transparent 1x1 UV (discarded by entityCutoutNoCull for hidden sides of sculpted SDF relief plates)
    private static final int[] UV_TRANSPARENT    = {  2,   2,   2,   2};

    // Row 0 (y=0..63): 64x64 solid material swatches (padded by 4px to prevent atlas bleed)
    private static final int[] UV_BLADE_CORE     = { 68,   4,  56,  56}; // #110D1A -> #1B1429 obsidian-plum blade core
    private static final int[] UV_BLADE_BEVEL    = {132,   4,  56,  56}; // #2E2042 subtle dark metallic violet bevel
    private static final int[] UV_GUARD_METAL    = {196,   4,  56,  56}; // #1E152B -> #322247 dark forged violet metal
    private static final int[] UV_GRIP_CHARCOAL  = {260,   4,  56,  56}; // #121216 slender charcoal grip
    private static final int[] UV_SCAB_NAVY      = {324,   4,  56,  56}; // #141A33 midnight navy leather scabbard
    private static final int[] UV_SCAB_GUNMETAL  = {388,   4,  56,  56}; // #22242B / #3A3D47 dark gunmetal throat
    private static final int[] UV_POMMEL_STAR    = {452,   4,  56,  56}; // Recessed 4-pointed Gothic star pommel medallion (`0ecba738`)

    // High-res SDF sculpted alpha-cutout regions (west & east ±X faces; other 4 faces transparent!)
    private static final int[] UV_GUARD_OUTER    = {  8,  72, 176, 256}; // CAD 2-lobed Fleur-de-lis + Spade + Diamond Finial outer
    private static final int[] UV_GUARD_INNER    = {192,  72, 176, 256}; // Raised inner 3D beveled chamfer relief layer
    private static final int[] UV_BLADE_TIP      = {376,  72, 112, 228}; // Smooth zero-staircase spear tip core
    private static final int[] UV_SCAB_THROAT    = {  8, 336, 144, 168}; // 3-chevron dark gunmetal V-notch mouth collar
    private static final int[] UV_SCAB_TIP       = {168, 336, 120, 168}; // Smooth curved ogive midnight-navy scabbard tip

    // Exact world-space bounds (in Minecraft geo pixels) of the SDF sculpted plates
    private static final double GUARD_Y0 = 3.30, GUARD_Y1 = 10.10, GUARD_Z_HALF = 2.95;
    private static final double TIP_Y0   = 30.15, TIP_Y1  = 35.35, TIP_Z_HALF  = 0.96;
    private static final double THROAT_Y0 = 4.40, THROAT_Y1 = 10.30, THROAT_Z_HALF = 1.32;
    private static final double STIP_Y0   = 31.50, STIP_Y1  = 35.50, STIP_Z_HALF   = 1.24;

    private static final class Cube {
        final double ox, oy, oz, sx, sy, sz;
        final double rx, ry, rz, px, py, pz;
        final boolean hasRot;
        final int[] uvSideX;   // west & east (±X flat broad faces)
        final int[] uvOther;   // north, south, up, down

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
            cubes.add(new Cube(-thickness * 0.5, y0, -zHalf, thickness, y1 - y0, zHalf * 2.0, uvX, UV_TRANSPARENT));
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
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static double clampD(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double smoothstep(double e0, double e1, double x) {
        double t = clampD((x - e0) / (e1 - e0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static int argb(int a, int r, int g, int b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    private static double hash2(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >> 13)) * 1274126177;
        return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0;
    }

    // Distance from point (px, py) to segment (ax, ay)-(bx, by)
    private static double sdSegment(double px, double py, double ax, double ay, double bx, double by) {
        double pax = px - ax, pay = py - ay;
        double bax = bx - ax, bay = by - ay;
        double denom = bax * bax + bay * bay;
        double h = denom < 1e-9 ? 0.0 : clampD((pax * bax + pay * bay) / denom, 0.0, 1.0);
        double dx = pax - bax * h, dy = pay - bay * h;
        return Math.sqrt(dx * dx + dy * dy);
    }

    // Smooth polynomial union for organic forged-steel curves (zero boxy joints!)
    private static double smin(double a, double b, double k) {
        double h = Math.max(k - Math.abs(a - b), 0.0) / k;
        return Math.min(a, b) - h * h * k * 0.25;
    }

    // Distance to quadratic Bezier curve with linearly varying half-width r0 -> r1
    private static double sdTaperBezier(double px, double py,
                                        double x0, double y0, double x1, double y1, double x2, double y2,
                                        double r0, double r1) {
        double best = 1e9;
        int steps = 28;
        double prevX = x0, prevY = y0;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            double mt = 1.0 - t;
            double cx = mt * mt * x0 + 2.0 * mt * t * x1 + t * t * x2;
            double cy = mt * mt * y0 + 2.0 * mt * t * y1 + t * t * y2;
            double d = sdSegment(px, py, prevX, prevY, cx, cy);
            double r = r0 + (r1 - r0) * ((i - 0.5) / steps);
            best = Math.min(best, d - r);
            prevX = cx;
            prevY = cy;
        }
        return best;
    }

    /**
     * Analytic SDF of the canonical CAD Night-Sky Blade Gothic Fleur-de-Lis Crossguard (`a8d7702a`, `2e79ea87`, `58e5ec7a`):
     *  1) Lower Gothic 3-lobed crown (`Y = 3.40 .. 4.65`) with flared curved side horns right above the round ferrule ring.
     *  2) Lush, thick 2-lobed swept Fleur-de-Lis quillon wings (`Z = ±0.35 .. ±2.82`) with broad rounded inner scroll lobe
     *     and curved outer crescent horn sweeping upward toward the blade!
     *  3) Broad Gothic ogee spade shield (`Y = 5.20 .. 8.35`, `Z = ±1.22`) pinching to a narrow neck (`Y = 8.35`),
     *     then blooming into the signature CAD diamond spear finial (`Y = 8.40 .. 9.85`)!
     */
    private static double sdfCrossguard(double az, double y) {
        // 1) Lower Gothic crown above round ferrule ring (`Y = 3.40 .. 4.65`) with curved side horn flares (`a8d7702a`)
        double dCrownBody = Math.max(az - 0.56, Math.max(3.40 - y, y - 4.75));
        double dCrownHorn = sdTaperBezier(az, y, 0.34, 3.85, 0.78, 3.65, 1.10, 4.02, 0.24, 0.10);
        double dCollar = smin(dCrownBody, dCrownHorn, 0.14);

        // Sculpted central hub (`Y = 4.30 .. 5.65`, `az <= 0.42`)
        double dStem = Math.max(az - 0.42, Math.max(4.30 - y, y - 5.65));

        // 2) Lush 2-Lobed CAD Fleur-de-Lis Quillon Wings (`a8d7702a`, `2e79ea87`, `40963550`)
        //    - Broad rounded inner scroll lobe arching out & slightly downward-belly
        double dInnerLobe  = sdTaperBezier(az, y, 0.30, 4.88, 1.38, 5.28, 2.02, 4.82, 0.38, 0.42);
        //    - Sweeping outer crescent horn curling gracefully UPWARD toward the blade (`a8d7702a`!)
        double dOuterHorn  = sdTaperBezier(az, y, 1.32, 5.15, 2.38, 5.52, 2.74, 6.42, 0.36, 0.10);
        //    - Underside curled scroll tip tucking down neatly below the wing
        double dLowerScroll = sdTaperBezier(az, y, 0.52, 4.56, 1.48, 4.52, 2.12, 4.56, 0.28, 0.24);
        double dWing = smin(smin(dInnerLobe, dOuterHorn, 0.22), dLowerScroll, 0.18);

        // 3) Gothic Ogee Spade Shield (`Y = 5.20 .. 8.38`, `Z = ±1.22`)
        double dSpade;
        if (y >= 5.20 && y <= 8.42) {
            double hw;
            if (y < 6.22) {
                double u = (y - 5.20) / 1.02;
                hw = 0.44 + 0.78 * smoothstep(0.0, 1.0, u);
            } else if (y < 7.05) {
                double u = (y - 6.22) / 0.83;
                hw = 1.22 - 0.14 * smoothstep(0.0, 1.0, u);
            } else {
                double u = (y - 7.05) / 1.37;
                hw = 1.08 * (1.0 - smoothstep(0.0, 1.0, u) * 0.86); // Pinches cleanly to 0.15 neck
            }
            dSpade = Math.max(az - hw, Math.max(5.20 - y, y - 8.42));
        } else {
            double cy = clampD(y, 5.20, 8.42);
            double edgeZ = (y < 5.20) ? 0.44 : 0.15;
            dSpade = Math.hypot(Math.max(0.0, az - edgeZ), y - cy);
        }

        // 4) Signature CAD Diamond Spear Finial blooming above the pinched spade neck (`Y = 8.35 .. 9.88`, `a8d7702a`, `2e79ea87`)
        double dFinial;
        if (y >= 8.35 && y <= 9.88) {
            double u = (y - 8.35) / 1.53;
            double hw = (u < 0.36)
                    ? (0.14 + (0.48 - 0.14) * (u / 0.36))
                    : (0.48 * (1.0 - (u - 0.36) / 0.64));
            dFinial = Math.max(az - hw, Math.max(8.35 - y, y - 9.88));
        } else {
            double cy = clampD(y, 8.35, 9.88);
            double edgeZ = (y < 8.35) ? 0.14 : 0.0;
            dFinial = Math.hypot(Math.max(0.0, az - edgeZ), y - cy);
        }

        double dBase = smin(dCollar, dStem, 0.14);
        double dGuard = smin(dBase, dWing, 0.18);
        return smin(smin(dGuard, dSpade, 0.16), dFinial, 0.08);
    }

    /**
     * Analytic SDF of the 3-chevron dark gunmetal V-notch scabbard throat (`Y = 4.45 .. 10.25`, `az = |z| <= 1.32`).
     * Mouth cutout is at LOW Y (`Y = 4.45 .. 6.25`), chevrons point toward HIGH Y (`+Y`, down the scabbard!).
     */
    private static double sdfScabbardThroat(double az, double y) {
        double halfW = 1.30 - 0.02 * clampD((y - 4.45) / 5.80, 0.0, 1.0);
        // Deep curved U/V open mouth cutout at low Y (`Y = 4.45` at outer ears `az = 1.25`, dipping down to `Y = 6.35` at center `az = 0`)
        double mouthY = 6.35 - 1.90 * Math.pow(clampD(az / 1.24, 0.0, 1.0), 1.65);
        // Lower V-point pointing down the sheath (`Y = 10.15` at center `az = 0`, rising cleanly to `Y = 8.15` at outer edge `az = 1.30`)
        double lowerV = 10.15 - 2.00 * clampD(az / 1.30, 0.0, 1.0);

        double dSide = az - halfW;
        double dTop = mouthY - y;
        double dBot = y - lowerV;
        return Math.max(dSide, Math.max(dTop, dBot));
    }

    private static void generateTextures() throws IOException {
        BufferedImage diff = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);
        BufferedImage glow = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);

        // Initialize: 100% transparent everywhere on BOTH images -> alpha-cutout regions & glowmask stay completely clean!
        for (int y = 0; y < TEX; y++) {
            for (int x = 0; x < TEX; x++) {
                diff.setRGB(x, y, 0x00000000);
                glow.setRGB(x, y, 0x00000000); // ZERO neon glow in the dark!
            }
        }

        // === 1. Solid Material Tiles (Row 0: 64x64 each) — PBR-Baked High-Depth Shading matching Sketchfab Refs ===

        // Tile (1,0): BLADE CORE — Deep matte obsidian-cedar flat with micro-grain & crisp lateral AO crease (`681caee3`)
        paintTile(diff, 1, 0, (u, v, x, y) -> {
            double distCenter = Math.abs(u - 0.5) * 2.0; // 0 center, 1 edge next to bevel
            double edgeAo = 1.0 - smoothstep(0.62, 1.0, distCenter) * 0.42; // deep AO groove separating flat from bevel!
            double sheen = 0.78 + 0.30 * Math.pow(1.0 - distCenter, 1.6);
            double vGrad = 0.90 + 0.16 * Math.sin(v * Math.PI);
            double grain = (hash2(x / 2, y / 2) - 0.5) * 6.0 + (hash2(x, y) - 0.5) * 3.0;
            int r = (int) ((22 + sheen * 16) * vGrad * edgeAo + grain * 0.8);
            int g = (int) ((16 + sheen * 11) * vGrad * edgeAo + grain * 0.7);
            int b = (int) ((35 + sheen * 24) * vGrad * edgeAo + grain * 1.0);
            return argb(255, r, g, b);
        });

        // Tile (2,0): BLADE EDGE BEVEL — High-contrast metallic violet-silver bevel with razor specular edge (`e13cd420`, `681caee3`)
        paintTile(diff, 2, 0, (u, v, x, y) -> {
            // u = 0..1 across bevel face: sharp specular crest along center/outer rim + dark AO root
            double distCenter = Math.abs(u - 0.5) * 2.0;
            double bevelSlope = Math.pow(1.0 - distCenter * 0.82, 1.35);
            double razorSpec = Math.pow(1.0 - Math.abs(u - 0.5) * 2.0, 4.5);
            double micro = (hash2(x, y / 2) - 0.5) * 4.0;
            int r = (int) (34 + bevelSlope * 66 + razorSpec * 92 + micro);
            int g = (int) (24 + bevelSlope * 48 + razorSpec * 78 + micro);
            int b = (int) (56 + bevelSlope * 98 + razorSpec * 110 + micro);
            return argb(255, r, g, b);
        });
        // Subtle razor-edge violet-silver specular rim on glowmask (ONLY thin razor crest, never neon wash!)
        paintTile(glow, 2, 0, (u, v, x, y) -> {
            double razor = Math.pow(Math.max(0.0, 1.0 - Math.abs(u - 0.5) * 2.4), 3.2);
            if (razor < 0.08) {
                return 0x00000000;
            }
            int a = (int) (razor * 200);
            int r = (int) (razor * 92);
            int g = (int) (razor * 66);
            int b = (int) (razor * 138);
            return argb(a, r, g, b);
        });

        // Tile (3,0): GUARD & POMMEL POLISHED AMETHYST-OBSIDIAN METAL (`23bc5021`, `904849b1`)
        paintTile(diff, 3, 0, (u, v, x, y) -> {
            double cyl = 0.42 + 0.58 * Math.cos((u - 0.5) * Math.PI * 1.55);
            double specBand = Math.pow(Math.max(0.0, Math.cos((u - 0.38) * Math.PI * 2.4)), 6.0);
            double rim = Math.max(Math.abs(u - 0.5), Math.abs(v - 0.5)) * 2.0;
            double bevel = smoothstep(0.64, 0.94, rim);
            double ao = 1.0 - smoothstep(0.90, 1.00, rim) * 0.35;
            double n = (hash2(x, y) - 0.5) * 3.0;
            int r = (int) ((26 + cyl * 34 + bevel * 26 + specBand * 64) * ao + n);
            int g = (int) ((18 + cyl * 24 + bevel * 19 + specBand * 48) * ao + n);
            int b = (int) ((42 + cyl * 50 + bevel * 38 + specBand * 88) * ao + n);
            return argb(255, r, g, b);
        });

        // Tile (4,0): METALLIC CHARCOAL-CHROME GRIP — Sleek cylindrical specular sheen down the shaft (`904849b1`, `5830cf0c`)
        paintTile(diff, 4, 0, (u, v, x, y) -> {
            double cyl = 0.35 + 0.65 * Math.cos((u - 0.5) * Math.PI * 1.7);
            double chromeSpec = Math.pow(Math.max(0.0, Math.cos((u - 0.42) * Math.PI * 2.6)), 7.0);
            double fineBrush = Math.sin((v * 20.0) * Math.PI) * 2.2;
            double n = (hash2(x, y) - 0.5) * 3.0;
            int r = (int) (18 + cyl * 42 + chromeSpec * 112 + fineBrush + n);
            int g = (int) (19 + cyl * 45 + chromeSpec * 118 + fineBrush + n);
            int b = (int) (24 + cyl * 54 + chromeSpec * 132 + fineBrush + n);
            return argb(255, r, g, b);
        });

        // Tile (5,0): SCABBARD BODY — Rich midnight-navy pebble leather with bold cylindrical 3D sheen (`e13cd420`, `681caee3`)
        paintTile(diff, 5, 0, (u, v, x, y) -> {
            double cyl = 0.58 + 0.48 * Math.cos((u - 0.5) * Math.PI * 1.5);
            double leatherSpec = Math.pow(Math.max(0.0, Math.cos((u - 0.40) * Math.PI * 2.2)), 5.0);
            double pebble = (hash2(x / 2, y / 2) - 0.5) * 9.5 + (hash2(x, y) - 0.5) * 4.0;
            int r = (int) (22 * cyl + leatherSpec * 34 + pebble * 0.75);
            int g = (int) (28 * cyl + leatherSpec * 40 + pebble * 0.85);
            int b = (int) (54 * cyl + leatherSpec * 62 + pebble * 1.15);
            return argb(255, r, g, b);
        });

        // Tile (6,0): SCABBARD GUNMETAL SIDE RAILS — Polished dark gunmetal steel (`904849b1`, `5830cf0c`)
        paintTile(diff, 6, 0, (u, v, x, y) -> {
            double sheen = 0.52 + 0.55 * Math.cos((u - 0.5) * Math.PI * 1.5);
            double spec = Math.pow(Math.max(0.0, Math.cos((u - 0.40) * Math.PI * 2.5)), 6.0);
            double n = (hash2(x, y) - 0.5) * 3.5;
            int r = (int) (34 * sheen + spec * 76 + n);
            int g = (int) (37 * sheen + spec * 80 + n);
            int b = (int) (46 * sheen + spec * 92 + n);
            return argb(255, r, g, b);
        });

        // Tile (7,0): POMMEL 4-POINTED GOTHIC STAR MEDALLION (`0ecba738` far left!)
        paintTile(diff, 7, 0, (u, v, x, y) -> {
            double px = (u - 0.5) * 2.0, py = (v - 0.5) * 2.0;
            double r = Math.hypot(px, py);
            // Recessed 4-pointed astroid star (`|x|^0.65 + |y|^0.65 < 0.62`) + 4 tiny cardinal rivet dots!
            double star = Math.pow(Math.abs(px), 0.65) + Math.pow(Math.abs(py), 0.65);
            boolean inStar = star < 0.58;
            boolean inRim = Math.abs(r - 0.84) < 0.12;
            boolean rivet = (Math.hypot(Math.abs(px) - 0.72, py) < 0.08) || (Math.hypot(px, Math.abs(py) - 0.72) < 0.08);
            double hi = inRim ? 1.45 : (inStar || rivet ? 0.42 : 1.0);
            int rr = (int) (42 * hi), gg = (int) (30 * hi), bb = (int) (64 * hi);
            return argb(255, rr, gg, bb);
        });

        // === 2. High-Res SDF Sculpted Crossguard (Outer Silhouette + Raised Inner Relief) ===
        paintCrossguardSdf(diff, UV_GUARD_OUTER, 0.00, false);
        paintCrossguardSdf(diff, UV_GUARD_INNER, -0.09, true);

        // === 3. Smooth Zero-Staircase Spear Tip Core (`Y = 30.15 .. 35.25`) + Razor Rim Glow ===
        paintBladeTipSdf(diff, glow, UV_BLADE_TIP);

        // === 4. Scabbard 3-Chevron Dark Gunmetal V-Notch Mouth Collar (`Y = 4.40 .. 10.30`) ===
        paintScabbardThroatSdf(diff, UV_SCAB_THROAT);

        // === 5. Smooth Rounded-Pointed Midnight-Navy Scabbard Tip (`Y = 31.50 .. 35.50`) ===
        paintScabbardTipSdf(diff, UV_SCAB_TIP);

        Path diffOut = ASSETS.resolve("textures\\item\\night_sky_blade.png");
        Path glowOut = ASSETS.resolve("textures\\item\\night_sky_blade_glowmask.png");
        ImageIO.write(diff, "png", diffOut.toFile());
        ImageIO.write(glow, "png", glowOut.toFile());
        System.out.println("Wrote v3 512x512 textures: " + diffOut + " & " + glowOut);
    }

    private static void paintCrossguardSdf(BufferedImage img, int[] rect, double insetPx, boolean isInnerRaised) {
        int x0 = rect[0], y0 = rect[1], w = rect[2], h = rect[3];
        double eps = 0.025;
        for (int dy = 0; dy < h; dy++) {
            double vNorm = (dy + 0.5) / h;
            double yGeo = GUARD_Y1 - vNorm * (GUARD_Y1 - GUARD_Y0);
            for (int dx = 0; dx < w; dx++) {
                double uNorm = (dx + 0.5) / w;
                double zGeo = (uNorm - 0.5) * (GUARD_Z_HALF * 2.0);
                double az = Math.abs(zGeo);
                double d = sdfCrossguard(az, yGeo) - insetPx;
                if (d > 0.0) {
                    continue; // transparent alpha=0 (cutout)
                }

                // Compute analytic surface bevel normal from SDF gradient for sleek carved-steel specular edge!
                double gx = (sdfCrossguard(Math.abs(zGeo + eps), yGeo) - sdfCrossguard(Math.abs(zGeo - eps), yGeo)) / (2.0 * eps);
                double gy = (sdfCrossguard(az, yGeo + eps) - sdfCrossguard(az, yGeo - eps)) / (2.0 * eps);
                double gl = Math.hypot(gx, gy) + 1e-6;
                double nx = gx / gl, ny = gy / gl;

                double depthIn = -d; // positive distance inside the shape
                double rimMask = 1.0 - smoothstep(0.02, 0.28, depthIn);
                double outlineDark = 1.0 - smoothstep(0.0, 0.065, depthIn);

                // Sculpted 3D dome profile + central Y-spine highlight (`904849b1`)
                double dome = Math.sqrt(clampD(depthIn / 0.55, 0.0, 1.0));
                double spineRidge = (yGeo > 4.20 && yGeo < 8.90)
                        ? Math.exp(-Math.pow(az / 0.16, 2.0)) * 0.55
                        : 0.0;

                // Deep recessed AO groove inside the spade plate (`904849b1` carved bevel step!)
                double innerGroove = 0.0;
                if (yGeo > 5.75 && yGeo < 8.95) {
                    double grooveDist = Math.abs(depthIn - 0.22);
                    innerGroove = (1.0 - smoothstep(0.0, 0.085, grooveDist)) * 0.62;
                }

                // Dual-light PBR bevel shading: crisp top-left key specular + cool bottom-right bounce rim!
                double keyDot = clampD(nx * 0.58 + ny * 0.78, 0.0, 1.0);
                double rimDot = clampD(-nx * 0.45 - ny * 0.60, 0.0, 1.0);
                double specPeak = Math.pow(keyDot, 3.0) * rimMask;
                double bounceRim = Math.pow(rimDot, 2.0) * rimMask * 0.45;
                double centerSheen = isInnerRaised ? 1.18 : 0.90;
                double micro = (hash2(x0 + dx, y0 + dy) - 0.5) * 3.0;

                // High-depth sculpted violet obsidian: deep `#160E24` cavity -> bright satin chamfer `#926CD8`
                double baseR = (22 + dome * 18 + rimMask * 44 * keyDot + specPeak * 62 + bounceRim * 32 + spineRidge * 28) * centerSheen;
                double baseG = (15 + dome * 12 + rimMask * 30 * keyDot + specPeak * 44 + bounceRim * 22 + spineRidge * 20) * centerSheen;
                double baseB = (34 + dome * 28 + rimMask * 66 * keyDot + specPeak * 86 + bounceRim * 48 + spineRidge * 44) * centerSheen;

                // Deep AO forged outline & spade relief groove
                double darkFactor = (1.0 - outlineDark * 0.55) * (1.0 - innerGroove);
                int r = (int) (baseR * darkFactor + micro);
                int g = (int) (baseG * darkFactor + micro);
                int b = (int) (baseB * darkFactor + micro);
                img.setRGB(x0 + dx, y0 + dy, argb(255, r, g, b));
            }
        }
    }

    private static void paintBladeTipSdf(BufferedImage img, BufferedImage glowImg, int[] rect) {
        int x0 = rect[0], y0 = rect[1], w = rect[2], h = rect[3];
        for (int dy = 0; dy < h; dy++) {
            double vNorm = (dy + 0.5) / h;
            double yGeo = TIP_Y1 - vNorm * (TIP_Y1 - TIP_Y0);
            double frac = clampD((yGeo - TIP_Y0) / (TIP_Y1 - TIP_Y0), 0.0, 1.0); // 0 at base, 1 at razor apex
            double outerHalfW = TIP_Z_HALF * (1.0 - frac);
            double coreHalfW = 0.68 * Math.pow(1.0 - frac, 1.05);

            for (int dx = 0; dx < w; dx++) {
                double uNorm = (dx + 0.5) / w;
                double az = Math.abs((uNorm - 0.5) * (TIP_Z_HALF * 2.0));
                if (az > outerHalfW + 0.015) {
                    continue; // transparent alpha=0 -> ZERO staircase!
                }
                double micro = (hash2(x0 + dx, y0 + dy) - 0.5) * 3.5;
                if (az <= coreHalfW) {
                    // Deep matte obsidian core with dark AO edge crease next to bevel
                    double uCore = coreHalfW > 1e-4 ? (az / coreHalfW) : 0.0;
                    double edgeAo = 1.0 - smoothstep(0.62, 1.0, uCore) * 0.42;
                    double s = 1.0 - uCore * 0.65;
                    int r = (int) ((20 + s * 14) * edgeAo + micro);
                    int g = (int) ((14 + s * 10) * edgeAo + micro);
                    int b = (int) ((32 + s * 22) * edgeAo + micro);
                    img.setRGB(x0 + dx, y0 + dy, argb(255, r, g, b));
                } else {
                    // High-contrast violet-silver beveled tip gleaming sharply at apex (`e13cd420`)
                    double bFrac = clampD((az - coreHalfW) / Math.max(0.03, outerHalfW - coreHalfW), 0.0, 1.0);
                    double bevelGrad = Math.pow(bFrac, 0.75);
                    double apexBoost = smoothstep(0.45, 1.0, frac) * 0.55;
                    double razor = smoothstep(0.55, 1.0, bFrac) + apexBoost;
                    int r = (int) (36 + bevelGrad * 68 + razor * 72 + micro);
                    int g = (int) (25 + bevelGrad * 50 + razor * 60 + micro);
                    int b = (int) (58 + bevelGrad * 102 + razor * 86 + micro);
                    img.setRGB(x0 + dx, y0 + dy, argb(255, r, g, b));
                    if (bFrac > 0.62 || frac > 0.78) {
                        double gl = clampD(Math.max((bFrac - 0.62) / 0.38, (frac - 0.78) / 0.22), 0.0, 1.0);
                        glowImg.setRGB(x0 + dx, y0 + dy, argb((int) (gl * 205), (int) (gl * 98), (int) (gl * 74), (int) (gl * 148)));
                    }
                }
            }
        }
    }

    private static void paintScabbardThroatSdf(BufferedImage img, int[] rect) {
        int x0 = rect[0], y0 = rect[1], w = rect[2], h = rect[3];
        for (int dy = 0; dy < h; dy++) {
            double vNorm = (dy + 0.5) / h;
            double yGeo = THROAT_Y1 - vNorm * (THROAT_Y1 - THROAT_Y0);
            for (int dx = 0; dx < w; dx++) {
                double uNorm = (dx + 0.5) / w;
                double az = Math.abs((uNorm - 0.5) * (THROAT_Z_HALF * 2.0));
                double d = sdfScabbardThroat(az, yGeo);
                if (d > 0.0) {
                    continue; // transparent alpha=0 -> crisp curved U/V mouth cutout & sharp lower V tip!
                }

                // Local V-coordinate measuring downward distance from the curved mouth contour along the 3 nested chevrons!
                double mouthY = 6.35 - 1.90 * Math.pow(clampD(az / 1.24, 0.0, 1.0), 1.65);
                double lowerV = 10.15 - 2.00 * clampD(az / 1.30, 0.0, 1.0);
                double bandSpan = Math.max(0.25, lowerV - mouthY);
                double bandPos = clampD((yGeo - mouthY) / bandSpan, 0.0, 1.0); // 0 = mouth rim, 1 = bottom V tip

                // 3 crisp layered gunmetal V-chevrons (each band ~0.333 of span, separated by dark machined grooves!)
                double chevronPhase = (bandPos * 3.0) % 1.0;
                double isGroove = (bandPos > 0.08 && bandPos < 0.94)
                        ? (1.0 - smoothstep(0.0, 0.13, Math.min(chevronPhase, 1.0 - chevronPhase)))
                        : 0.0;
                // Crisp beveled top ridge on each of the 3 V-chevrons (`#3A3D47`)
                double bevelRidge = (1.0 - smoothstep(0.08, 0.34, Math.abs(chevronPhase - 0.22))) * (1.0 - isGroove);
                // Crisp metallic outer rim around mouth cutout & bottom V edge
                double outerEdgeHi = 1.0 - smoothstep(0.03, 0.16, -d);

                double cyl = 0.62 + 0.44 * Math.cos((az / THROAT_Z_HALF) * Math.PI * 0.68);
                double micro = (hash2(x0 + dx, y0 + dy) - 0.5) * 3.5;

                // High-contrast 3-chevron dark steel locket (`904849b1`, `5830cf0c`): deep groove `#0D0F16` -> bright steel ridge `#9AA2B8`
                double hi = clampD(bevelRidge * 0.95 + outerEdgeHi * 0.80, 0.0, 1.0);
                double r = (30 + hi * 96) * cyl * (1.0 - isGroove * 0.68) + micro;
                double g = (33 + hi * 100) * cyl * (1.0 - isGroove * 0.68) + micro;
                double b = (42 + hi * 112) * cyl * (1.0 - isGroove * 0.68) + micro;
                img.setRGB(x0 + dx, y0 + dy, argb(255, (int) r, (int) g, (int) b));
            }
        }
    }

    private static void paintScabbardTipSdf(BufferedImage img, int[] rect) {
        int x0 = rect[0], y0 = rect[1], w = rect[2], h = rect[3];
        for (int dy = 0; dy < h; dy++) {
            double vNorm = (dy + 0.5) / h;
            double yGeo = STIP_Y1 - vNorm * (STIP_Y1 - STIP_Y0);
            double frac = clampD((yGeo - STIP_Y0) / (STIP_Y1 - STIP_Y0), 0.0, 1.0);
            // Smooth rounded-pointed ogive taper matching image 1 (`media_1796178899818_61ada7e5.jpg`)!
            double halfW = STIP_Z_HALF * Math.sqrt(Math.max(0.0, 1.0 - Math.pow(frac, 1.65)));
            for (int dx = 0; dx < w; dx++) {
                double uNorm = (dx + 0.5) / w;
                double az = Math.abs((uNorm - 0.5) * (STIP_Z_HALF * 2.0));
                if (az > halfW) {
                    continue; // transparent alpha=0 -> smooth curved leather sheath end!
                }
                double cyl = 0.74 + 0.30 * Math.cos((halfW > 1e-4 ? (az / halfW) : 0.0) * Math.PI * 0.65);
                double pebble = (hash2((x0 + dx) / 2, (y0 + dy) / 2) - 0.5) * 5.0;
                int r = (int) (19 * cyl + pebble * 0.7);
                int g = (int) (25 * cyl + pebble * 0.8);
                int b = (int) (49 * cyl + pebble * 1.1);
                img.setRGB(x0 + dx, y0 + dy, argb(255, r, g, b));
            }
        }
    }

    @FunctionalInterface
    private interface TileShader {
        int eval(double u, double v, int x, int y);
    }

    private static void paintTile(BufferedImage img, int tx, int ty, TileShader shader) {
        int x0 = tx * 64, y0 = ty * 64;
        for (int dy = 0; dy < 64; dy++) {
            for (int dx = 0; dx < 64; dx++) {
                img.setRGB(x0 + dx, y0 + dy, shader.eval(dx / 63.0, dy / 63.0, x0 + dx, y0 + dy));
            }
        }
    }

    /**
     * Builds the ultra-sleek v3 Night-Sky Blade (`39.0 px`, `19` clean cubes total — ZERO clutter, ZERO staircase!).
     * Preserves exact 5-bone hierarchy (`root -> hilt -> crossguard -> starlight_core`, `blade -> starlight_aura`)
     * for 100% compatibility with all 14 clips in `night_sky_blade.animation.json`.
     */
    private static List<Bone> buildSwordBones() {
        List<Bone> bones = new ArrayList<>();

        Bone root = new Bone("root", null, 0, 0, 0);
        bones.add(root);

        // === 1. HILT: Slender Cylindrical Charcoal Grip + Bell-Cup Pommel + Star Medallion + Distinct Round Ferrule Ring (`0ecba738`, `a8d7702a`) ===
        Bone hilt = new Bone("hilt", "root", 0, 0, 0);
        // Sculpted bottom 4-pointed star medallion cap (`0ecba738` far left!)
        hilt.addCentered(0, -4.22, 0, 0.94, 0.20, 0.94, UV_POMMEL_STAR);
        // Chunky flared cylindrical bell-cup pommel (`Y = -4.05 .. -2.55`)
        hilt.addCentered(0, -4.05, 0, 1.06, 0.85, 1.10, UV_GUARD_METAL);
        hilt.addCentered(0, -4.02, 0, 1.12, 0.80, 0.92, UV_GUARD_METAL);
        hilt.addCentered(0, -3.22, 0, 0.86, 0.68, 0.90, UV_GUARD_METAL);
        // True slender cylindrical chrome-black grip (`Y = -2.56 .. +2.98`)
        hilt.addCentered(0, -2.56, 0, 0.58, 5.56, 0.62, UV_GRIP_CHARCOAL);
        hilt.addCentered(0, -2.52, 0, 0.62, 5.48, 0.54, UV_GRIP_CHARCOAL);
        // Distinct prominent round ferrule collar ring separating grip & fleur-de-lis crossguard (`0ecba738`, `40963550`)
        hilt.addCentered(0,  2.95, 0, 0.96, 0.42, 0.98, UV_GUARD_METAL);
        hilt.addCentered(0,  2.97, 0, 1.00, 0.38, 0.84, UV_GUARD_METAL);
        bones.add(hilt);

        // === 2. CROSSGUARD: Bold CAD 2-Lobed Fleur-de-Lis, Spade Shield & Diamond Finial (`a8d7702a`, `ff81c362`, `2e79ea87`) ===
        Bone guard = new Bone("crossguard", "hilt", 0, 4.50, 0);
        // 2a. Deep beveled outer silhouette (`X = 0.88`) + bold raised 3D relief plate (`X = 1.18`)
        guard.addSculptedPlate(0.88, GUARD_Y0, GUARD_Y1, GUARD_Z_HALF, UV_GUARD_OUTER);
        guard.addSculptedPlate(1.18, GUARD_Y0, GUARD_Y1, GUARD_Z_HALF, UV_GUARD_INNER);
        // 2b. Solid 3D CAD hub & wing cores tucked cleanly inside the 2-lobed fleur-de-lis (`ff81c362`, `40963550`)
        guard.addCentered(0, 3.42, 0, 0.96, 1.25, 0.86, UV_GUARD_METAL);
        guard.addCentered(0, 4.40, 0, 1.20, 3.60, 0.42, UV_GUARD_METAL);
        guard.addSymZRot(0, 5.00, 1.22, 0.84, 0.42, 1.08, -10.0, 0.0, 0.0, UV_GUARD_METAL);
        bones.add(guard);

        // === 3. STARLIGHT CORE: Empty bone ===
        Bone core = new Bone("starlight_core", "crossguard", 0, 5.50, 0);
        bones.add(core);

        // === 4. BLADE: Gracefully Tapering 3-Tier Hexagonal CAD Blade (`bb697113`, `0ecba738`, `ff81c362`) ===
        Bone blade = new Bone("blade", "hilt", 0, 5.40, 0);
        // Segment 1 (Lower ricasso-to-mid, Y=6.20..14.60, total width 2.24px)
        blade.addCentered(0,  6.20,  0.00, 0.72, 8.45, 1.40, UV_BLADE_CORE);
        blade.addCentered(0,  6.20, +0.83, 0.44, 8.45, 0.28, UV_BLADE_BEVEL);
        blade.addCentered(0,  6.20, -0.83, 0.44, 8.45, 0.28, UV_BLADE_BEVEL);
        blade.addCentered(0,  6.20, +1.03, 0.16, 8.45, 0.18, UV_BLADE_BEVEL);
        blade.addCentered(0,  6.20, -1.03, 0.16, 8.45, 0.18, UV_BLADE_BEVEL);
        // Segment 2 (Mid blade graceful taper, Y=14.60..22.80, total width 2.08px)
        blade.addCentered(0, 14.60,  0.00, 0.68, 8.25, 1.28, UV_BLADE_CORE);
        blade.addCentered(0, 14.60, +0.76, 0.42, 8.25, 0.26, UV_BLADE_BEVEL);
        blade.addCentered(0, 14.60, -0.76, 0.42, 8.25, 0.26, UV_BLADE_BEVEL);
        blade.addCentered(0, 14.60, +0.95, 0.16, 8.25, 0.18, UV_BLADE_BEVEL);
        blade.addCentered(0, 14.60, -0.95, 0.16, 8.25, 0.18, UV_BLADE_BEVEL);
        // Segment 3 (Upper slender taper into spear tip, Y=22.80..30.25, total width 1.92px)
        blade.addCentered(0, 22.80,  0.00, 0.64, 7.45, 1.18, UV_BLADE_CORE);
        blade.addCentered(0, 22.80, +0.70, 0.40, 7.45, 0.24, UV_BLADE_BEVEL);
        blade.addCentered(0, 22.80, -0.70, 0.40, 7.45, 0.24, UV_BLADE_BEVEL);
        blade.addCentered(0, 22.80, +0.88, 0.16, 7.45, 0.16, UV_BLADE_BEVEL);
        blade.addCentered(0, 22.80, -0.88, 0.16, 7.45, 0.16, UV_BLADE_BEVEL);

        // 4d. Zero-staircase 3-tier sculpted spear tip (`Y = 30.15 .. 35.35`) + solid inner taper core
        blade.addSculptedPlate(0.64, TIP_Y0, TIP_Y1, TIP_Z_HALF, UV_BLADE_TIP);
        blade.addCentered(0, 30.15, 0, 0.42, 2.55, 0.74, UV_BLADE_CORE);
        blade.addCentered(0, 32.65, 0, 0.24, 1.60, 0.36, UV_BLADE_CORE);
        blade.addSymZRot(0, 32.48, 0.405, 0.38, 4.65, 0.22, +10.85, 0.0, 0.0, UV_BLADE_BEVEL);
        blade.addSymZRot(0, 32.56, 0.485, 0.16, 4.70, 0.16, +11.45, 0.0, 0.0, UV_BLADE_BEVEL);
        bones.add(blade);

        // === 5. STARLIGHT AURA: Empty bone ===
        Bone aura = new Bone("starlight_aura", "blade", 0, 19.0, 0);
        bones.add(aura);

        return bones;
    }

    /**
     * Builds the sculpted v4 Midnight-Navy Pebble-Leather Scabbard + 3-Chevron Steel V-Notch Collar (`904849b1`).
     */
    private static List<Bone> buildScabbardBones() {
        List<Bone> bones = new ArrayList<>();
        Bone root = new Bone("root", null, 0, 0, 0);
        bones.add(root);

        Bone scabbard = new Bone("scabbard", "root", 0, 0, 0);
        // 1. Rounded-oval midnight-navy leather body (generously clears the 0.72 blade thickness!)
        scabbard.addCentered(0,  6.45, 0, 0.94, 12.75, 2.26, UV_SCAB_NAVY);
        scabbard.addCentered(0,  6.45, 0, 0.78, 12.75, 2.52, UV_SCAB_NAVY);
        scabbard.addCentered(0, 19.15, 0, 0.90, 12.50, 2.16, UV_SCAB_NAVY);
        scabbard.addCentered(0, 19.15, 0, 0.74, 12.50, 2.42, UV_SCAB_NAVY);

        // 2. Smooth curved ogive scabbard tip (`Y = 31.50 .. 35.50`) + solid tapered leather core (0% hollow edge!)
        scabbard.addSculptedPlate(0.88, STIP_Y0, STIP_Y1, STIP_Z_HALF, UV_SCAB_TIP);
        scabbard.addCentered(0, 31.50, 0, 0.72, 1.95, 1.56, UV_SCAB_NAVY);
        scabbard.addCentered(0, 33.35, 0, 0.52, 1.35, 0.94, UV_SCAB_NAVY);
        scabbard.addCentered(0, 34.55, 0, 0.34, 0.78, 0.44, UV_SCAB_NAVY);
        scabbard.addSymZRot(0, 33.20, 0.62, 0.64, 3.40, 0.30, +18.0, 0.0, 0.0, UV_SCAB_NAVY);

        // 3. Prominent 3-Chevron Steel V-Notch Throat Collar (`Y = 4.40 .. 10.30`, proud of leather body!)
        scabbard.addSculptedPlate(1.06, THROAT_Y0, THROAT_Y1, THROAT_Z_HALF, UV_SCAB_THROAT);
        scabbard.addCentered(0, 4.48, +1.22, 0.96, 3.60, 0.22, UV_SCAB_GUNMETAL);
        scabbard.addCentered(0, 4.48, -1.22, 0.96, 3.60, 0.22, UV_SCAB_GUNMETAL);

        bones.add(scabbard);
        return bones;
    }

    private static String serializeGeo(String identifier, List<Bone> bones) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"format_version\": \"1.12.0\",\n");
        sb.append("  \"minecraft:geometry\": [\n");
        sb.append("    {\n");
        sb.append("      \"description\": {\n");
        sb.append("        \"identifier\": \"").append(identifier).append("\",\n");
        sb.append("        \"texture_width\": ").append(TEX).append(",\n");
        sb.append("        \"texture_height\": ").append(TEX).append(",\n");
        sb.append("        \"visible_bounds_width\": 3.0,\n");
        sb.append("        \"visible_bounds_height\": 4.0,\n");
        sb.append("        \"visible_bounds_offset\": [0.0, 1.0, 0.0]\n");
        sb.append("      },\n");
        sb.append("      \"bones\": [\n");

        for (int bi = 0; bi < bones.size(); bi++) {
            Bone b = bones.get(bi);
            sb.append("        {\n");
            sb.append("          \"name\": \"").append(b.name).append("\",\n");
            if (b.parent != null) {
                sb.append("          \"parent\": \"").append(b.parent).append("\",\n");
            }
            sb.append(String.format(Locale.ROOT, "          \"pivot\": [%.3f, %.3f, %.3f],\n", b.px, b.py, b.pz));
            sb.append("          \"cubes\": [");
            if (!b.cubes.isEmpty()) {
                sb.append("\n");
                for (int ci = 0; ci < b.cubes.size(); ci++) {
                    Cube c = b.cubes.get(ci);
                    sb.append("            {\n");
                    sb.append(String.format(Locale.ROOT, "              \"origin\": [%.3f, %.3f, %.3f],\n", c.ox, c.oy, c.oz));
                    sb.append(String.format(Locale.ROOT, "              \"size\": [%.3f, %.3f, %.3f],\n", c.sx, c.sy, c.sz));
                    if (c.hasRot) {
                        sb.append(String.format(Locale.ROOT, "              \"pivot\": [%.3f, %.3f, %.3f],\n", c.px, c.py, c.pz));
                        sb.append(String.format(Locale.ROOT, "              \"rotation\": [%.2f, %.2f, %.2f],\n", c.rx, c.ry, c.rz));
                    }
                    int[] ux = c.uvSideX;
                    int[] uo = c.uvOther;
                    sb.append("              \"uv\": {\n");
                    sb.append(String.format(Locale.ROOT, "                \"north\": {\"uv\": [%d, %d], \"uv_size\": [%d, %d]},\n", uo[0], uo[1], uo[2], uo[3]));
                    sb.append(String.format(Locale.ROOT, "                \"south\": {\"uv\": [%d, %d], \"uv_size\": [%d, %d]},\n", uo[0], uo[1], uo[2], uo[3]));
                    sb.append(String.format(Locale.ROOT, "                \"east\":  {\"uv\": [%d, %d], \"uv_size\": [%d, %d]},\n", ux[0], ux[1], ux[2], ux[3]));
                    sb.append(String.format(Locale.ROOT, "                \"west\":  {\"uv\": [%d, %d], \"uv_size\": [%d, %d]},\n", ux[0], ux[1], ux[2], ux[3]));
                    sb.append(String.format(Locale.ROOT, "                \"up\":    {\"uv\": [%d, %d], \"uv_size\": [%d, %d]},\n", uo[0], uo[1], uo[2], uo[3]));
                    sb.append(String.format(Locale.ROOT, "                \"down\":  {\"uv\": [%d, %d], \"uv_size\": [%d, %d]}\n", uo[0], uo[1], uo[2], uo[3]));
                    sb.append("              }\n");
                    sb.append("            }").append(ci < b.cubes.size() - 1 ? ",\n" : "\n");
                }
                sb.append("          ]\n");
            } else {
                sb.append("]\n");
            }
            sb.append("        }").append(bi < bones.size() - 1 ? ",\n" : "\n");
        }
        sb.append("      ]\n");
        sb.append("    }\n");
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        generateTextures();

        List<Bone> swordBones = buildSwordBones();
        int swordCubes = swordBones.stream().mapToInt(b -> b.cubes.size()).sum();
        Path swordGeo = ASSETS.resolve("geo\\item\\night_sky_blade.geo.json");
        Files.writeString(swordGeo, serializeGeo("geometry.night_sky_blade", swordBones), StandardCharsets.UTF_8);
        System.out.println("Wrote v3 sword geo (" + swordCubes + " cubes): " + swordGeo);

        List<Bone> scabBones = buildScabbardBones();
        int scabCubes = scabBones.stream().mapToInt(b -> b.cubes.size()).sum();
        Path scabGeo = ASSETS.resolve("geo\\item\\night_sky_scabbard.geo.json");
        Files.writeString(scabGeo, serializeGeo("geometry.night_sky_scabbard", scabBones), StandardCharsets.UTF_8);
        System.out.println("Wrote v3 scabbard geo (" + scabCubes + " cubes): " + scabGeo);
    }
}

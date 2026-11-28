import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Arlecchino Transforming Polearm ("Crimson Moon's Semblance" -> `crimson_polearm`) — 1:1 Sketchfab 360° Rebuild:
 * - Sculpted 1:1 from the Sketchfab 360° reference video (`Crimson Moon's Semblance`):
 *   - Slim tapered butt finial (`Y: -22.5 .. -15.0`): tiny ivory-gold cone -> crimson sleeve -> ivory-gold band -> matte-black neck -> gold ring.
 *   - Ultra-sleek matte charcoal-black pole (`Y: -15.0 .. +11.2`, centered grip `Y = 0`) with refined upper neck knuckle rings.
 *   - Vertical hollow ivory-gold diamond crest (`Y: +11.2 .. +15.0`) cradling a deep crimson inner diamond.
 *   - Wide, razor-slim, flat-layered 4-pointed black obsidian gothic X-Star guard (`Y: +14.2 .. +21.4`, `Z: ±5.4px`, slim `X`)
 *     + twin downward-curving obsidian side horns with thin crimson & ivory-gold inner accents
 *     + large luminous crimson 4-pointed concave star core with iconic dark X-slit on BOTH front & back faces!
 *   - Iconic radiant crimson Figure-8 / hollow teardrop loop (`Y: +20.2 .. +23.2`, real open hollow center!)
 *     rising into a razor-beveled crimson flame-diamond lance tip (`Y: +23.0 .. +28.5`, with tiny vertical cutout slit!).
 *   - Preserves transforming `scythe_hinge` @ `[0, 22.8, 0]` (`scythe_frame` + `scythe_blade_glow`) for `[R]`/`[RMB]` Blood Moon Scythe!
 */
public class BuildCrimsonPolearmAssets {
    static final Path ASSETS = Path.of("D:\\cremod\\mod-rpg\\src\\main\\resources\\assets\\abyssalrpg");
    static final Path OUT_PREVIEW = Path.of("C:\\Users\\lucka\\.gemini\\antigravity\\brain\\6b270670-349b-4122-a74d-bf2d4d46e806\\crimson_polearm_blueprint_preview.png");
    static final int TEX_W = 512, TEX_H = 512;

    static final Map<String, int[]> SWATCH = new LinkedHashMap<>();
    static {
        SWATCH.put("MATTE_BLACK",      new int[]{  8,   8, 56, 56}); // Ultra-sleek matte obsidian-charcoal pole & X-star
        SWATCH.put("DARK_STEEL",       new int[]{ 72,   8, 56, 56}); // Subtle cool gunmetal bevels & neck knuckles
        SWATCH.put("IVORY_GOLD",       new int[]{136,   8, 56, 56}); // Pale champagne-ivory gold diamond crest & trims
        SWATCH.put("GOLD_SHADOW",      new int[]{200,   8, 56, 56}); // Recessed antique gold inner bevel
        SWATCH.put("CRIMSON_SCARLET",  new int[]{264,   8, 56, 56}); // Authentic Arlecchino vibrant scarlet-crimson metal
        SWATCH.put("CRIMSON_DARK",     new int[]{328,   8, 56, 56}); // Deep blood-ruby shading & bevel transitions
        SWATCH.put("CRIMSON_GLOW",     new int[]{392,   8, 56, 56}); // Luminous scarlet star & spearhead core (glowmask!)
        SWATCH.put("GLOW_EDGE",        new int[]{452,   8, 52, 56}); // Bright molten scarlet-gold razor edge (glowmask!)
        SWATCH.put("CRIMSON_DARK_SLIT",new int[]{  8,  76, 56, 56}); // Deep obsidian-burgundy central X-slit inside star
        SWATCH.put("GRIP_MATTE",       new int[]{ 72,  76, 56, 56}); // Sleek satin-charcoal tactile grip segment
        SWATCH.put("SCYTHE_ENERGY",    new int[]{136,  76,120,120}); // Radiant Blood Moon crescent energy (glowmask!)
        SWATCH.put("SPEAR_TIP_CRIMSON",new int[]{264,  76, 80,120}); // Beveled crimson flame-diamond lance gradient (glowmask!)
    }

    static class Cube {
        double ox, oy, oz, sx, sy, sz, px, py, pz, rx, ry, rz;
        boolean hasRot;
        int[] uv;
        static Cube centered(double cx, double cy, double cz, double sx, double sy, double sz,
                             double rx, double ry, double rz, String sw) {
            Cube c = new Cube();
            c.sx = Math.max(0.06, sx); c.sy = Math.max(0.06, sy); c.sz = Math.max(0.06, sz);
            c.ox = cx - c.sx * 0.5; c.oy = cy - c.sy * 0.5; c.oz = cz - c.sz * 0.5;
            c.px = cx; c.py = cy; c.pz = cz; c.rx = rx; c.ry = ry; c.rz = rz;
            c.hasRot = Math.abs(rx) > 1e-3 || Math.abs(ry) > 1e-3 || Math.abs(rz) > 1e-3;
            c.uv = SWATCH.get(sw);
            return c;
        }
    }

    static class BoneDef {
        String name, parent;
        double[] pivot;
        List<Cube> cubes = new ArrayList<>();
        BoneDef(String n, String p, double px, double py, double pz) { name=n; parent=p; pivot=new double[]{px,py,pz}; }
    }

    static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    static int clampI(int v) { return Math.max(0, Math.min(255, v)); }

    /** Helper: add a sleek bar connecting (y0,z0) -> (y1,z1) in the YZ weapon plane (slim along X). */
    static void addBarYZ(BoneDef bone, double y0, double z0, double y1, double z1,
                         double xOff, double thickX, double thickPerp, String mat) {
        double cy = 0.5 * (y0 + y1);
        double cz = 0.5 * (z0 + z1);
        double dy = y1 - y0;
        double dz = z1 - z0;
        double len = Math.hypot(dy, dz);
        if (len < 1e-4) return;
        // Bedrock cube rotation around X: positive rx rotates +Y toward -Z in our render convention (rx(-c.rx)),
        // verify: in bonesToQuads, Rc = rx(-c.rx) -> transforms (0, 1, 0) to (0, cos(-rx), sin(-rx)) = (0, cos(rx), -sin(rx))!
        //Wait: rx(d) has [5]=cos, [6]=-sin, [9]=sin, [10]=cos -> app(rx(d), (0,1,0)) = (0, cos(d), sin(d)).
        //So app(rx(-c.rx), (0,1,0)) = (0, cos(c.rx), -sin(c.rx))!
        //Therefore to align local +Y with (dy, dz), we want cos(rx) = dy/len and -sin(rx) = dz/len => rx = atan2(-dz, dy)!
        double rxDeg = Math.toDegrees(Math.atan2(-dz, dy));
        bone.cubes.add(Cube.centered(xOff, cy, cz, thickX, len + 0.08, thickPerp, rxDeg, 0, 0, mat));
    }

    static List<BoneDef> buildBones() {
        List<BoneDef> bones = new ArrayList<>();
        BoneDef root   = new BoneDef("root", null, 0, 0, 0);
        BoneDef shaft  = new BoneDef("polearm_shaft", "root", 0, 0, 0);
        BoneDef head   = new BoneDef("spear_head", "polearm_shaft", 0, 17.8, 0);
        BoneDef hinge  = new BoneDef("scythe_hinge", "polearm_shaft", 0, 21.8, 0);
        BoneDef sFrame = new BoneDef("scythe_frame", "scythe_hinge", 0, 21.8, 0);
        BoneDef sGlow  = new BoneDef("scythe_blade_glow", "scythe_hinge", 0, 21.8, 0);
        bones.addAll(List.of(root, shaft, head, hinge, sFrame, sGlow));

        // =========================================================================
        // 1. SLIM TAPERED BUTT FINIAL (Y: -22.5 .. -15.0) — 1:1 Sketchfab Video!
        //    No bulky butt wings! Tiny ivory-gold needle -> crimson sleeve -> gold band -> sleek black neck -> gold collar.
        // =========================================================================
        // Tiny ivory-gold cone needle at the very bottom (-22.5 .. -21.0)
        for (int i = 0; i < 3; i++) {
            double tm = (i + 0.5) / 3.0;
            double ym = lerp(-22.5, -21.0, tm);
            double w = lerp(0.14, 0.48, tm);
            shaft.cubes.add(Cube.centered(0, ym, 0, w, 0.58, w, 0, 0, 0, "IVORY_GOLD"));
        }
        // Tapered crimson lower ferrule sleeve (-21.0 .. -18.5)
        for (int i = 0; i < 4; i++) {
            double tm = (i + 0.5) / 4.0;
            double ym = lerp(-21.0, -18.5, tm);
            double w = lerp(0.46, 0.72, tm);
            shaft.cubes.add(Cube.centered(0, ym, 0, w * 0.92, 0.72, w, 0, 0, 0, i < 2 ? "CRIMSON_SCARLET" : "CRIMSON_DARK"));
        }
        // Crisp ivory-gold wrap band (-18.45 .. -17.95)
        shaft.cubes.add(Cube.centered(0, -18.20, 0, 0.84, 0.52, 0.84, 0, 0, 0, "IVORY_GOLD"));
        shaft.cubes.add(Cube.centered(0, -17.85, 0, 0.76, 0.24, 0.76, 0, 0, 0, "GOLD_SHADOW"));
        // Sleek matte-black tapered butt collar (-17.75 .. -15.35)
        shaft.cubes.add(Cube.centered(0, -16.55, 0, 0.74, 2.45, 0.74, 0, 0, 0, "MATTE_BLACK"));
        shaft.cubes.add(Cube.centered(0, -16.55, 0, 0.80, 2.40, 0.62, 0, 0, 0, "DARK_STEEL"));
        // Upper butt ivory-gold separator ring (-15.25 .. -14.85)
        shaft.cubes.add(Cube.centered(0, -15.05, 0, 0.88, 0.44, 0.88, 0, 0, 0, "IVORY_GOLD"));

        // =========================================================================
        // 2. ULTRA-SLEEK MATTE CHARCOAL-BLACK POLE SHAFT (Y: -14.85 .. +11.20)
        //    Clean, long, slender uninterrupted matte-black pole (grip centered at Y = 0).
        // =========================================================================
        // Lower shaft (-14.85 .. -2.9)
        shaft.cubes.add(Cube.centered(0, -8.88, 0, 0.72, 12.00, 0.80, 0, 0, 0, "MATTE_BLACK"));
        shaft.cubes.add(Cube.centered(0, -8.88, 0, 0.80, 12.00, 0.72, 0, 0, 0, "MATTE_BLACK"));
        // Subtle tactile satin-charcoal hand grip centered around Y = 0 (-2.9 .. +2.9) — seamless dark matte!
        shaft.cubes.add(Cube.centered(0,  0.00, 0, 0.82,  5.85, 0.82, 0, 0, 0, "GRIP_MATTE"));
        shaft.cubes.add(Cube.centered(0, -2.95, 0, 0.86,  0.22, 0.86, 0, 0, 0, "DARK_STEEL"));
        shaft.cubes.add(Cube.centered(0,  2.95, 0, 0.86,  0.22, 0.86, 0, 0, 0, "DARK_STEEL"));
        // Upper shaft (+2.9 .. +9.4)
        shaft.cubes.add(Cube.centered(0,  6.15, 0, 0.74,  6.55, 0.82, 0, 0, 0, "MATTE_BLACK"));
        shaft.cubes.add(Cube.centered(0,  6.15, 0, 0.82,  6.55, 0.74, 0, 0, 0, "MATTE_BLACK"));
        // Subtle upper neck stepped obsidian knuckle ridges (+9.4 .. +11.2)
        shaft.cubes.add(Cube.centered(0,  9.65, 0, 0.94,  0.55, 0.94, 0, 0, 0, "DARK_STEEL"));
        shaft.cubes.add(Cube.centered(0, 10.25, 0, 0.80,  0.65, 0.84, 0, 0, 0, "MATTE_BLACK"));
        shaft.cubes.add(Cube.centered(0, 10.85, 0, 1.02,  0.52, 1.08, 0, 0, 0, "DARK_STEEL"));
        shaft.cubes.add(Cube.centered(0, 11.22, 0, 1.12,  0.26, 1.18, 0, 0, 0, "IVORY_GOLD"));

        // =========================================================================
        // 3. VERTICAL HOLLOW IVORY-GOLD DIAMOND CREST (Y: +11.2 .. +15.0)
        //    Exact hollow diamond frame directly below the X-star guard!
        // =========================================================================
        // Four angled pale ivory-gold bars forming an open vertical kite/diamond (Z: ±1.42px, Y: 11.35..14.85)
        addBarYZ(head, 11.35,  0.00, 13.10,  1.38, 0.0, 0.62, 0.36, "IVORY_GOLD");
        addBarYZ(head, 11.35,  0.00, 13.10, -1.38, 0.0, 0.62, 0.36, "IVORY_GOLD");
        addBarYZ(head, 13.10,  1.38, 14.85,  0.00, 0.0, 0.62, 0.36, "IVORY_GOLD");
        addBarYZ(head, 13.10, -1.38, 14.85,  0.00, 0.0, 0.62, 0.36, "IVORY_GOLD");
        // Subtle recessed inner bevel bars & tiny dark ruby jewel floating in the center of the hollow diamond
        addBarYZ(head, 11.68,  0.00, 13.10,  1.06, 0.0, 0.42, 0.18, "GOLD_SHADOW");
        addBarYZ(head, 11.68,  0.00, 13.10, -1.06, 0.0, 0.42, 0.18, "GOLD_SHADOW");
        head.cubes.add(Cube.centered(0, 13.10,  0.00, 0.48, 0.92, 0.48, 45, 0, 0, "CRIMSON_DARK"));
        head.cubes.add(Cube.centered(0, 13.10,  0.00, 0.56, 0.54, 0.54, 45, 0, 0, "CRIMSON_GLOW"));
        // Side ivory-gold diamond wing tips
        head.cubes.add(Cube.centered(0, 13.10,  1.45, 0.48, 0.40, 0.42, 45, 0, 0, "IVORY_GOLD"));
        head.cubes.add(Cube.centered(0, 13.10, -1.45, 0.48, 0.40, 0.42, 45, 0, 0, "IVORY_GOLD"));
        // Neck bridge into X-star center
        head.cubes.add(Cube.centered(0, 15.15,  0.00, 0.78, 0.85, 0.92,  0, 0, 0, "MATTE_BLACK"));

        // =========================================================================
        // 4. WIDE RAZOR-SLIM 4-POINTED BLACK GOTHIC X-STAR GUARD (Center Y = +17.8)
        //    + TWIN DOWNWARD-CURVING OBSIDIAN HORNS (crimson & gold inner trim)
        //    + LARGE LUMINOUS CRIMSON 4-POINTED STAR CORE WITH DARK X-SLIT!
        // =========================================================================
        final double CY = 17.8;

        // 4A. Flat, slim matte-black core backing plate (depth X = 0.72px — sleek, NOT chunky!)
        head.cubes.add(Cube.centered(0, CY, 0, 0.72, 3.05, 3.05, 45, 0, 0, "MATTE_BLACK"));
        head.cubes.add(Cube.centered(0, CY, 0, 0.80, 2.35, 2.35,  0, 0, 0, "DARK_STEEL"));

        // 4B. Four sharp razor-tapered diagonal black obsidian X-Star spikes (±43° up/down, left/right!)
        int[][] xDirs = {{+1, +1}, {+1, -1}, {-1, +1}, {-1, -1}};
        for (int[] d : xDirs) {
            double sy = d[0], sz = d[1];
            double tipY = CY + sy * (sy > 0 ? 3.55 : 3.25);
            double tipZ = sz * (sy > 0 ? 3.45 : 3.95);
            for (int seg = 0; seg < 5; seg++) {
                double t0 = seg / 5.0, t1 = (seg + 1) / 5.0;
                double tm = 0.5 * (t0 + t1);
                double y0 = lerp(CY + sy * 0.55, tipY, t0);
                double z0 = lerp(sz * 0.55, tipZ, t0);
                double y1 = lerp(CY + sy * 0.55, tipY, t1);
                double z1 = lerp(sz * 0.55, tipZ, t1);
                double wPerp = lerp(1.55, 0.14, Math.pow(tm, 0.82));
                double wX    = lerp(0.68, 0.16, tm);
                addBarYZ(head, y0, z0, y1, z1, 0.0, wX, wPerp, seg == 4 ? "DARK_STEEL" : "MATTE_BLACK");
            }
        }
        // Smooth top & bottom concave bridge flares of the black X-star
        head.cubes.add(Cube.centered(0, CY + 2.25, 0, 0.58, 0.90, 1.45, 0, 0, 0, "MATTE_BLACK"));
        head.cubes.add(Cube.centered(0, CY - 2.25, 0, 0.58, 0.90, 1.55, 0, 0, 0, "MATTE_BLACK"));

        // 4C. Twin Sweeping Downward-Curving Obsidian Side Horns (Z: ±1.95 -> ±5.55, curving down to Y = +13.7!)
        //     with thin crimson & subtle ivory-gold inner lining (clean silhouette — no stray protruding bars!)
        double[][] hornPts = {
            {17.85, 1.95},
            {17.50, 3.35},
            {16.65, 4.60},
            {15.35, 5.40},
            {13.90, 5.18}
        };
        for (int side : new int[]{-1, +1}) {
            for (int i = 0; i < hornPts.length - 1; i++) {
                double y0 = hornPts[i][0],   z0 = side * hornPts[i][1];
                double y1 = hornPts[i+1][0], z1 = side * hornPts[i+1][1];
                double tm = (i + 0.5) / (hornPts.length - 1);
                double thick = lerp(0.98, 0.20, Math.pow(tm, 0.88));
                double thickX = lerp(0.56, 0.16, tm);
                addBarYZ(head, y0, z0, y1, z1, 0.0, thickX, thick, "MATTE_BLACK");
                // Thin crimson-scarlet accent along the inner underside of the horn
                double iy0 = y0 - 0.34 * (1.0 - tm * 0.40), iz0 = side * (hornPts[i][1] - 0.32);
                double iy1 = y1 - 0.26 * (1.0 - tm * 0.40), iz1 = side * (hornPts[i+1][1] - 0.26);
                if (i < 3) {
                    addBarYZ(head, iy0, iz0, iy1, iz1, 0.0, thickX * 0.72, lerp(0.32, 0.14, tm), "CRIMSON_SCARLET");
                    addBarYZ(head, y0 + 0.24, z0, y1 + 0.18, z1, 0.0, thickX * 0.80, 0.14, "IVORY_GOLD");
                }
            }
        }

        // 4D. LARGE BRIGHT CRIMSON 4-POINTED CONCAVE STAR CORE (BOTH FRONT +X & BACK -X FACES!)
        //     with razor-tapered cardinal points & iconic deep dark-obsidian central X-slit!
        head.cubes.add(Cube.centered(0, CY, 0, 0.94, 2.35, 2.35, 45, 0, 0, "CRIMSON_GLOW"));
        // 4 razor-tapered cardinal points (Up, Down, Left, Right — 4 smooth steps each to a needle tip!)
        for (int sgn : new int[]{-1, +1}) {
            for (int st = 0; st < 4; st++) {
                double tm = (st + 0.5) / 4.0;
                double dist = lerp(1.15, 2.75, tm);
                double w = lerp(1.15, 0.16, Math.pow(tm, 0.82));
                double xw = lerp(0.88, 0.42, tm);
                String mat = (st == 3) ? "GLOW_EDGE" : "CRIMSON_GLOW";
                head.cubes.add(Cube.centered(0, CY + sgn * dist, 0.0, xw, 0.50, w, 0, 0, 0, mat));
                head.cubes.add(Cube.centered(0, CY, sgn * dist, xw, w, 0.50, 0, 0, 0, mat));
            }
        }
        // Iconic clean DARK X-SLIT carved right through the heart of the crimson star (BOTH +X and -X faces!)
        head.cubes.add(Cube.centered(0, CY, 0, 1.06, 1.95, 0.30,  45, 0, 0, "CRIMSON_DARK_SLIT"));
        head.cubes.add(Cube.centered(0, CY, 0, 1.06, 1.95, 0.30, -45, 0, 0, "CRIMSON_DARK_SLIT"));

        // =========================================================================
        // 5. ICONIC RADIANT CRIMSON FIGURE-8 / HOLLOW TEARDROP LOOP SPEARHEAD (Y: +20.2 .. +28.6)
        //    Lower open crimson oval loop (REAL hollow see-through loop!)
        //    + Upper SOLID razor-beveled crimson flame-diamond lance tip with TINY narrow inner slit!
        // =========================================================================
        // 5A. Lower Hollow Crimson Teardrop Loop (Y: +20.2 .. +23.0, clear open oval center!)
        double[][] loopPts = {
            {20.15, 0.28},
            {20.62, 1.02},
            {21.35, 1.38},
            {22.12, 1.18},
            {22.75, 0.58},
            {23.08, 0.24}
        };
        for (int side : new int[]{-1, +1}) {
            for (int i = 0; i < loopPts.length - 1; i++) {
                double y0 = loopPts[i][0],   z0 = side * loopPts[i][1];
                double y1 = loopPts[i+1][0], z1 = side * loopPts[i+1][1];
                double wPerp = (i == 1 || i == 2) ? 0.48 : 0.38;
                double wX    = (i == 1 || i == 2) ? 0.44 : 0.38;
                addBarYZ(head, y0, z0, y1, z1, 0.0, wX, wPerp, "CRIMSON_GLOW");
                addBarYZ(head, y0, z0 + side * 0.14, y1, z1 + side * 0.14, 0.0, wX * 0.52, 0.15, "GLOW_EDGE");
            }
            // Sleek small flame-barbs hugging the widest belly of the Figure-8 loop
            addBarYZ(head, 21.15, side * 1.48, 21.75, side * 1.72, 0.0, 0.24, 0.28, "CRIMSON_SCARLET");
        }

        // 5B. Upper Sharp Beveled Flame-Diamond Crimson Lance Tip (Y: +23.0 .. +28.6)
        //     Solid beveled crimson diamond flare with a VERY NARROW subtle vertical cutout slit (Y: 23.8..25.0)!
        head.cubes.add(Cube.centered(0, 23.12, 0.0, 0.44, 0.62, 0.88, 0, 0, 0, "CRIMSON_GLOW"));
        head.cubes.add(Cube.centered(0, 23.12, 0.0, 0.52, 0.26, 0.52, 0, 0, 0, "IVORY_GOLD"));
        head.cubes.add(Cube.centered(0, 23.58, 0.0, 0.40, 0.56, 1.56, 0, 0, 0, "SPEAR_TIP_CRIMSON"));

        // Narrow subtle slit zone (Y: 23.80 .. 25.05): two thick beveled crimson wings leaving only a sleek ~0.28px central slit!
        double[][] bladeWings = {
            {23.80, 0.58, 0.82},
            {24.22, 0.82, 1.18},
            {24.65, 0.64, 0.92},
            {25.05, 0.44, 0.64}
        };
        for (int side : new int[]{-1, +1}) {
            for (int i = 0; i < bladeWings.length - 1; i++) {
                double y0 = bladeWings[i][0],   z0 = side * bladeWings[i][1];
                double y1 = bladeWings[i+1][0], z1 = side * bladeWings[i+1][1];
                double w = 0.5 * (bladeWings[i][2] + bladeWings[i+1][2]);
                addBarYZ(head, y0, z0, y1, z1, 0.0, 0.36, w, "SPEAR_TIP_CRIMSON");
                addBarYZ(head, y0, z0 + side * (w * 0.45), y1, z1 + side * (w * 0.45), 0.0, 0.20, 0.18, "GLOW_EDGE");
            }
        }

        // Solid razor-tapered upper flame-diamond lance tip (Y: +25.0 .. +28.6)
        for (int i = 0; i < 7; i++) {
            double t0 = i / 7.0, t1 = (i + 1) / 7.0, tm = 0.5 * (t0 + t1);
            double ym = lerp(25.00, 28.65, tm);
            double zW = lerp(1.52, 0.12, Math.pow(tm, 0.86));
            double xW = lerp(0.36, 0.10, Math.pow(tm, 0.90));
            head.cubes.add(Cube.centered(0, ym, 0, xW, 0.60, zW, 0, 0, 0, "SPEAR_TIP_CRIMSON"));
            head.cubes.add(Cube.centered(0, ym, 0, xW * 0.52, 0.58, zW * 1.06, 0, 0, 0, "GLOW_EDGE"));
        }

        // =========================================================================
        // 6. TRANSFORMING BLOOD MOON SCYTHE (`scythe_hinge` @ [0, 21.8, 0])
        //    Cleanly attaches behind the Figure-8 loop so `[R]` / `[RMB]` unfurls the iconic crimson scythe crescent!
        // =========================================================================
        final double HY = 21.8;
        // 6A. Continuous Curved Dorsal Counter-Horn (+Z side, smooth connected curve!)
        double[][] backPts = {
            {HY + 0.0, 0.4},
            {HY + 0.7, 2.2},
            {HY + 0.9, 4.2},
            {HY + 0.4, 6.2},
            {HY - 0.7, 7.9}
        };
        for (int i = 0; i < backPts.length - 1; i++) {
            double tm = (i + 0.5) / (backPts.length - 1);
            double y0 = backPts[i][0],   z0 = backPts[i][1];
            double y1 = backPts[i+1][0], z1 = backPts[i+1][1];
            double h = lerp(1.22, 0.30, Math.pow(tm, 0.95));
            addBarYZ(sFrame, y0, z0, y1, z1, 0.0, lerp(0.46, 0.18, tm), h, "MATTE_BLACK");
            addBarYZ(sFrame, y0 + h*0.42, z0, y1 + h*0.42, z1, 0.0, 0.28, 0.24, "IVORY_GOLD");
            addBarYZ(sGlow,  y0 - h*0.46, z0, y1 - h*0.46, z1, 0.0, 0.20, h * 0.65, "SCYTHE_ENERGY");
        }

        // 6B. Primary Sweeping Blood Moon Crescent Spine & Radiant Crimson Energy Blade (-Z side)
        int segs = 18;
        for (int i = 0; i < segs; i++) {
            double t = (i + 0.5) / segs;
            double t0 = Math.max(0.0, t - 0.03), t1 = Math.min(1.0, t + 0.03);
            double z  = -lerp(0.6, 18.4, Math.pow(t, 0.94));
            double y  = (HY + 0.3) + 2.6 * Math.sin(t * Math.PI * 0.72) - 9.4 * Math.pow(t, 1.78);
            double z0 = -lerp(0.6, 18.4, Math.pow(t0, 0.94)), z1 = -lerp(0.6, 18.4, Math.pow(t1, 0.94));
            double y0 = (HY + 0.3) + 2.6 * Math.sin(t0 * Math.PI * 0.72) - 9.4 * Math.pow(t0, 1.78);
            double y1 = (HY + 0.3) + 2.6 * Math.sin(t1 * Math.PI * 0.72) - 9.4 * Math.pow(t1, 1.78);
            double dz = z1 - z0, dy = y1 - y0;
            double angDeg = -Math.toDegrees(Math.atan2(dy, -dz));
            double segLen = Math.hypot(dz, dy) / (t1 - t0) / segs * 1.32;

            double spineH = lerp(1.18, 0.20, Math.pow(t, 1.15));
            double spineX = lerp(0.50, 0.14, Math.pow(t, 1.05));
            if (t < 0.76) {
                sFrame.cubes.add(Cube.centered(0, y + 0.28, z, spineX, spineH, segLen, angDeg, 0, 0, "MATTE_BLACK"));
                sFrame.cubes.add(Cube.centered(0, y + 0.66, z, spineX * 0.60, 0.24, segLen * 0.96, angDeg, 0, 0, "IVORY_GOLD"));
            }

            double bladeH = lerp(2.00, 3.20, Math.sin(t * Math.PI * 0.80)) * Math.pow(1.0 - Math.pow(t, 2.3), 0.62) + 0.18;
            double bladeX = lerp(0.32, 0.10, t);
            double tanL = Math.max(1e-6, Math.hypot(dz, dy));
            double ny = dz / tanL;
            double nz = -dy / tanL;
            double by = y + ny * (bladeH * 0.44 + 0.18);
            double bz = z + nz * (bladeH * 0.44 + 0.18);
            sGlow.cubes.add(Cube.centered(0, by, bz, bladeX, bladeH, segLen * 1.08, angDeg, 0, 0, "SCYTHE_ENERGY"));

            double ey = y + ny * (bladeH * 0.88 + 0.22);
            double ez = z + nz * (bladeH * 0.88 + 0.22);
            sGlow.cubes.add(Cube.centered(0, ey, ez, Math.max(0.10, bladeX * 0.50), 0.42, segLen * 1.12, angDeg, 0, 0, "GLOW_EDGE"));
        }

        // 6C. Inner luminous crimson arc linking X-star guard to mid-scythe
        for (int i = 0; i < 7; i++) {
            double t = (i + 0.5) / 7.0;
            double z = -lerp(1.6, 10.4, t);
            double y = (HY - 3.0) + 1.6 * Math.sin(t * Math.PI) - 1.3 * t;
            sGlow.cubes.add(Cube.centered(0, y, z, 0.18, 0.52, 1.85, -8 + 22 * t, 0, 0, "CRIMSON_GLOW"));
        }

        return bones;
    }

    static void writeTextures() throws Exception {
        BufferedImage diff = new BufferedImage(TEX_W, TEX_H, BufferedImage.TYPE_INT_ARGB);
        BufferedImage glow = new BufferedImage(TEX_W, TEX_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gd = diff.createGraphics();
        Graphics2D gg = glow.createGraphics();
        gd.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        gd.setColor(new Color(0x19, 0x17, 0x1D, 255)); gd.fillRect(0, 0, TEX_W, TEX_H);
        gg.setComposite(AlphaComposite.Clear); gg.fillRect(0, 0, TEX_W, TEX_H);
        gg.setComposite(AlphaComposite.SrcOver);

        // Sketchfab 1:1 Material Swatches (clean matte obsidian, pale ivory-gold, vibrant scarlet crimson!)
        fillGrad(gd, "MATTE_BLACK",       new Color(0x28262E), new Color(0x16141A), true);
        fillGrad(gd, "DARK_STEEL",        new Color(0x474452), new Color(0x27252E), true);
        fillGrad(gd, "IVORY_GOLD",        new Color(0xF3E6BE), new Color(0xC2AF82), false);
        fillGrad(gd, "GOLD_SHADOW",       new Color(0xA38F66), new Color(0x695B3E), false);
        fillGrad(gd, "CRIMSON_SCARLET",   new Color(0xE8222F), new Color(0x9E0E18), false);
        fillGrad(gd, "CRIMSON_DARK",      new Color(0x9A101A), new Color(0x4C060B), false);
        fillGrad(gd, "CRIMSON_DARK_SLIT", new Color(0x24070C), new Color(0x120306), false);

        // Satin-charcoal refined grip segment (subtle diagonal satin sheen, stays ultra-clean matte!)
        int[] gw = SWATCH.get("GRIP_MATTE");
        fillGrad(gd, "GRIP_MATTE", new Color(0x2B2932), new Color(0x18171D), true);
        gd.setColor(new Color(0x423E4B)); gd.setStroke(new BasicStroke(1.6f));
        for (int y = gw[1]; y < gw[1] + gw[3]; y += 12) {
            gd.drawLine(gw[0], y, gw[0] + gw[2], y + 10);
        }

        // Luminous Crimson Star & Figure-8 Loop Core (selective emissive in glowmask!)
        fillGrad(gd, "CRIMSON_GLOW", new Color(0xFF2834), new Color(0xCC0F1B), false);
        fillGrad(gg, "CRIMSON_GLOW", new Color(0xF0202C), new Color(0xA40A14), false);

        // Bright scarlet-vermilion razor highlight edge (selective emissive in glowmask!)
        fillGrad(gd, "GLOW_EDGE", new Color(0xFF866E), new Color(0xFF2B34), false);
        fillGrad(gg, "GLOW_EDGE", new Color(0xFF7A60), new Color(0xE81C26), false);

        // Upper beveled flame-diamond crimson spear tip (vibrant crimson body + luminous core edge)
        int[] st = SWATCH.get("SPEAR_TIP_CRIMSON");
        gd.setPaint(new GradientPaint(st[0], st[1], new Color(0xFF2A34), st[0], st[1] + st[3], new Color(0xB80E18)));
        gd.fillRect(st[0], st[1], st[2], st[3]);
        gd.setColor(new Color(0xFF6B58));
        gd.fillRect(st[0] + st[2] / 2 - 4, st[1], 8, st[3]);
        gg.setPaint(new GradientPaint(st[0], st[1], new Color(0xE81F2A), st[0], st[1] + st[3], new Color(0x880812)));
        gg.fillRect(st[0], st[1], st[2], st[3]);

        // Grand Glowing Blood Moon Energy Crescent (`SCYTHE_ENERGY`)
        int[] se = SWATCH.get("SCYTHE_ENERGY");
        gd.setPaint(new GradientPaint(se[0], se[1], new Color(0x6E060C), se[0], se[1] + se[3], new Color(0xFF281F)));
        gd.fillRect(se[0], se[1], se[2], se[3]);
        gg.setPaint(new GradientPaint(se[0], se[1], new Color(0x8A0810), se[0], se[1] + se[3], new Color(0xFF3226)));
        gg.fillRect(se[0], se[1], se[2], se[3]);
        gd.setColor(new Color(0xFF9858)); gd.setStroke(new BasicStroke(2.4f));
        gg.setColor(new Color(0xFFA060)); gg.setStroke(new BasicStroke(2.4f));
        for (int k = 0; k < 3; k++) {
            int yLine = se[1] + 24 + k * 34;
            gd.drawLine(se[0], yLine, se[0] + se[2], yLine - 10);
            gg.drawLine(se[0], yLine, se[0] + se[2], yLine - 10);
        }
        Random rng = new Random(42024L);
        for (int s = 0; s < 55; s++) {
            int sx = se[0] + 4 + rng.nextInt(se[2] - 8);
            int sy = se[1] + 4 + rng.nextInt(se[3] - 8);
            Color sp = (s % 3 == 0) ? new Color(0xFFF0B8) : new Color(0xFF7B4A);
            gd.setColor(sp); gd.fillRect(sx, sy, 2, 2);
            gg.setColor(sp); gg.fillRect(sx, sy, 2, 2);
        }

        gd.dispose(); gg.dispose();
        Path texDir = ASSETS.resolve("textures\\item");
        Files.createDirectories(texDir);
        ImageIO.write(diff, "png", texDir.resolve("crimson_polearm_model.png").toFile());
        ImageIO.write(glow, "png", texDir.resolve("crimson_polearm_model_glowmask.png").toFile());
    }

    static void fillGrad(Graphics2D g, String name, Color c1, Color c2, boolean horiz) {
        int[] r = SWATCH.get(name);
        g.setPaint(horiz
                ? new GradientPaint(r[0], r[1], c1, r[0] + r[2], r[1], c2)
                : new GradientPaint(r[0], r[1], c1, r[0], r[1] + r[3], c2));
        g.fillRect(r[0], r[1], r[2], r[3]);
    }

    static String fmt(double v) { return String.format(Locale.ROOT, "%.3f", v); }

    static void writeGeoAndAnimations(List<BoneDef> bones) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"format_version\": \"1.12.0\",\n  \"minecraft:geometry\": [\n    {\n");
        sb.append("      \"description\": {\n        \"identifier\": \"geometry.crimson_polearm\",\n");
        sb.append("        \"texture_width\": 512,\n        \"texture_height\": 512,\n");
        sb.append("        \"visible_bounds_width\": 3.2,\n        \"visible_bounds_height\": 3.8,\n        \"visible_bounds_offset\": [0.0, 0.25, 0.0]\n      },\n");
        sb.append("      \"bones\": [\n");
        for (int bi = 0; bi < bones.size(); bi++) {
            BoneDef b = bones.get(bi);
            sb.append("        {\n          \"name\": \"").append(b.name).append("\",\n");
            if (b.parent != null) sb.append("          \"parent\": \"").append(b.parent).append("\",\n");
            sb.append("          \"pivot\": [").append(fmt(b.pivot[0])).append(", ").append(fmt(b.pivot[1])).append(", ").append(fmt(b.pivot[2])).append("]");
            if (!b.cubes.isEmpty()) {
                sb.append(",\n          \"cubes\": [\n");
                for (int ci = 0; ci < b.cubes.size(); ci++) {
                    Cube c = b.cubes.get(ci);
                    sb.append("            {\"origin\": [").append(fmt(c.ox)).append(", ").append(fmt(c.oy)).append(", ").append(fmt(c.oz))
                      .append("], \"size\": [").append(fmt(c.sx)).append(", ").append(fmt(c.sy)).append(", ").append(fmt(c.sz)).append("]");
                    if (c.hasRot) {
                        sb.append(", \"pivot\": [").append(fmt(c.px)).append(", ").append(fmt(c.py)).append(", ").append(fmt(c.pz))
                          .append("], \"rotation\": [").append(fmt(c.rx)).append(", ").append(fmt(c.ry)).append(", ").append(fmt(c.rz)).append("]");
                    }
                    sb.append(", \"uv\": {");
                    String[] dirs = {"north","south","east","west","up","down"};
                    for (int di = 0; di < dirs.length; di++) {
                        sb.append("\"").append(dirs[di]).append("\": {\"uv\": [").append(c.uv[0]).append(", ").append(c.uv[1])
                          .append("], \"uv_size\": [").append(c.uv[2]).append(", ").append(c.uv[3]).append("]}");
                        if (di < dirs.length - 1) sb.append(", ");
                    }
                    sb.append("}}").append(ci < b.cubes.size() - 1 ? ",\n" : "\n");
                }
                sb.append("          ]\n");
            } else {
                sb.append("\n");
            }
            sb.append("        }").append(bi < bones.size() - 1 ? ",\n" : "\n");
        }
        sb.append("      ]\n    }\n  ]\n}\n");

        Path geoPath = ASSETS.resolve("geo\\item\\crimson_polearm.geo.json");
        Files.createDirectories(geoPath.getParent());
        Files.writeString(geoPath, sb.toString(), StandardCharsets.UTF_8);

        String animJson = """
            {
              "format_version": "1.8.0",
              "animations": {
                "idle_spear": {
                  "loop": "hold_on_last_frame",
                  "animation_length": 0.04,
                  "bones": {
                    "scythe_hinge": { "scale": [0.0, 0.0, 0.0] }
                  }
                },
                "idle_scythe": {
                  "loop": "hold_on_last_frame",
                  "animation_length": 0.04,
                  "bones": {
                    "scythe_hinge": { "scale": [1.0, 1.0, 1.0] }
                  }
                },
                "transform_to_scythe": {
                  "loop": "hold_on_last_frame",
                  "animation_length": 0.32,
                  "bones": {
                    "scythe_hinge": {
                      "scale": {
                        "0.0":  { "vector": [0.0, 0.0, 0.0], "easing": "easeOutBack" },
                        "0.22": { "vector": [1.14, 1.14, 1.14], "easing": "easeOutBack" },
                        "0.32": { "vector": [1.0, 1.0, 1.0], "easing": "easeOutCubic" }
                      },
                      "rotation": {
                        "0.0":  { "vector": [-26.0, 0.0, 0.0], "easing": "easeOutBack" },
                        "0.32": { "vector": [0.0, 0.0, 0.0], "easing": "easeOutCubic" }
                      }
                    }
                  }
                },
                "transform_to_spear": {
                  "loop": "hold_on_last_frame",
                  "animation_length": 0.24,
                  "bones": {
                    "scythe_hinge": {
                      "scale": {
                        "0.0":  { "vector": [1.0, 1.0, 1.0], "easing": "easeInBack" },
                        "0.24": { "vector": [0.0, 0.0, 0.0], "easing": "easeInCubic" }
                      }
                    }
                  }
                }
              }
            }
            """;
        Path animPath = ASSETS.resolve("animations\\item\\crimson_polearm.animation.json");
        Files.createDirectories(animPath.getParent());
        Files.writeString(animPath, animJson, StandardCharsets.UTF_8);

        String modelJson = """
            {
              "parent": "builtin/entity",
              "gui_light": "front",
              "display": {
                "thirdperson_righthand": { "translation": [0, 0.5, 0], "scale": [0.95, 0.95, 0.95] },
                "thirdperson_lefthand":  { "translation": [0, 0.5, 0], "scale": [0.95, 0.95, 0.95] },
                "firstperson_righthand": { "rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0] },
                "firstperson_lefthand":  { "rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0] },
                "ground": { "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55] },
                "gui": { "rotation": [0, 90, -42], "translation": [-0.8, -0.8, 0], "scale": [0.35, 0.35, 0.35] }
              }
            }
            """;
        Path itemModelPath = ASSETS.resolve("models\\item\\crimson_polearm.json");
        Files.createDirectories(itemModelPath.getParent());
        Files.writeString(itemModelPath, modelJson, StandardCharsets.UTF_8);
    }

    // === Orthographic & Detail Closeup Blueprint Preview ===
    static double[] id() { double[] m = new double[16]; m[0]=m[5]=m[10]=m[15]=1; return m; }
    static double[] mul(double[] a, double[] b) { double[] r=new double[16]; for(int i=0;i<4;i++)for(int j=0;j<4;j++)for(int k=0;k<4;k++)r[i*4+j]+=a[i*4+k]*b[k*4+j]; return r; }
    static double[] trans(double x, double y, double z) { double[] m=id(); m[3]=x; m[7]=y; m[11]=z; return m; }
    static double[] scale(double x, double y, double z) { double[] m=id(); m[0]=x; m[5]=y; m[10]=z; return m; }
    static double[] rx(double d) { double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r),m[]=id(); m[5]=c;m[6]=-s;m[9]=s;m[10]=c; return m; }
    static double[] ry(double d) { double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r),m[]=id(); m[0]=c;m[2]=s;m[8]=-s;m[10]=c; return m; }
    static double[] rz(double d) { double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r),m[]=id(); m[0]=c;m[1]=-s;m[4]=s;m[5]=c; return m; }
    static double[] app(double[] m, double[] p) { return new double[]{m[0]*p[0]+m[1]*p[1]+m[2]*p[2]+m[3], m[4]*p[0]+m[5]*p[1]+m[6]*p[2]+m[7], m[8]*p[0]+m[9]*p[1]+m[10]*p[2]+m[11]}; }
    static double[] norm(double[] v) { double l=Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]); return l<1e-9?new double[]{0,1,0}:new double[]{v[0]/l,v[1]/l,v[2]/l}; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]}; }
    static double dot(double[] a, double[] b) { return a[0]*b[0]+a[1]*b[1]+a[2]*b[2]; }

    static class Quad { double[][] v=new double[4][3], uv; BufferedImage diff, glow; int flatRgb=-1; }

    static List<Quad> bonesToQuads(List<BoneDef> bones, double scytheScale, double scytheTiltDeg, BufferedImage diff, BufferedImage glow) {
        List<Quad> out = new ArrayList<>();
        double[] Mhinge = mul(trans(0, 21.8, 0), mul(rx(-scytheTiltDeg), mul(scale(scytheScale, scytheScale, scytheScale), trans(0, -21.8, 0))));
        for (BoneDef b : bones) {
            boolean isScythe = b.name.equals("scythe_frame") || b.name.equals("scythe_blade_glow");
            if (isScythe && scytheScale < 0.01) continue;
            for (Cube c : b.cubes) {
                double x0=c.ox, y0=c.oy, z0=c.oz, x1=x0+c.sx, y1=y0+c.sy, z1=z0+c.sz;
                double[] bLB={x1,y0,z0},bRB={x1,y0,z1},tLB={x1,y1,z0},tRB={x1,y1,z1},tLF={x0,y1,z0},tRF={x0,y1,z1},bLF={x0,y0,z0},bRF={x0,y0,z1};
                double[] Rc = c.hasRot ? mul(rz(-c.rz), mul(ry(c.ry), rx(-c.rx))) : null;
                double[][][] fv = {{tRB,tLB,bLB,bRB},{tLF,tRF,bRF,bLF},{tLB,tLF,bLF,bLB},{tRF,tRB,bRB,bRF},{tRB,tRF,tLF,tLB},{bLB,bLF,bRF,bRB}};
                for (int fi = 0; fi < 6; fi++) {
                    Quad q = new Quad();
                    for (int vi = 0; vi < 4; vi++) {
                        double[] p = fv[fi][vi].clone();
                        if (Rc != null) { double[] rr = app(Rc, new double[]{p[0]-c.px, p[1]-c.py, p[2]-c.pz}); p = new double[]{rr[0]+c.px, rr[1]+c.py, rr[2]+c.pz}; }
                        if (isScythe) p = app(Mhinge, p);
                        q.v[vi] = new double[]{-p[0]/16.0, p[1]/16.0, p[2]/16.0};
                    }
                    q.uv = new double[][]{{c.uv[0]+c.uv[2], c.uv[1]}, {c.uv[0], c.uv[1]}, {c.uv[0], c.uv[1]+c.uv[3]}, {c.uv[0]+c.uv[2], c.uv[1]+c.uv[3]}};
                    q.diff = diff; q.glow = glow; out.add(q);
                }
            }
        }
        return out;
    }

    static void renderPanel(BufferedImage img, int ox, int oy, int pw, int ph, List<Quad> scene,
                            double camYaw, double camPitch, double targetY, double camDist, double focal,
                            String title, String sub, int accentRgb, boolean drawRuler) {
        for (int y = 0; y < ph; y++) {
            double t = y / (double)ph;
            int r=(int)(18+22*t), g=(int)(18+20*t), b=(int)(24+24*t);
            int col=(r<<16)|(g<<8)|b;
            for (int x = ox; x < ox + pw; x++) img.setRGB(x, oy + y, col);
        }
        if (drawRuler) {
            Graphics2D rg = img.createGraphics();
            rg.setColor(new Color(80, 74, 92, 130));
            for (int py = -24; py <= 28; py += 4) {
                int sy = (int)Math.round(oy + ph*0.54 - (py/16.0 - targetY) * focal);
                if (sy > oy + 44 && sy < oy + ph - 8) {
                    rg.drawLine(ox + 34, sy, ox + pw - 10, sy);
                    rg.setFont(new Font("Monospaced", Font.PLAIN, 10));
                    rg.setColor(py == 0 ? new Color(255, 215, 90) : (py == 20 ? new Color(255, 85, 95) : new Color(160, 154, 175)));
                    rg.drawString(String.format("%+d", py), ox + 6, sy + 4);
                    rg.setColor(new Color(80, 74, 92, 130));
                }
            }
            rg.dispose();
        }
        double[] zbuf = new double[pw*ph]; Arrays.fill(zbuf, 1e9);
        double cy=Math.cos(Math.toRadians(camYaw)), sy=Math.sin(Math.toRadians(camYaw));
        double cp=Math.cos(Math.toRadians(camPitch)), sp=Math.sin(Math.toRadians(camPitch));
        double[] light = norm(new double[]{0.35, 0.72, -0.58});
        for (Quad q : scene) {
            double[] u={q.v[1][0]-q.v[0][0],q.v[1][1]-q.v[0][1],q.v[1][2]-q.v[0][2]};
            double[] v={q.v[2][0]-q.v[0][0],q.v[2][1]-q.v[0][1],q.v[2][2]-q.v[0][2]};
            double shade = 0.62 + 0.38 * Math.abs(dot(norm(cross(u, v)), light));
            double[][] pt = new double[4][3];
            for (int i=0;i<4;i++) {
                double x=q.v[i][0], y=q.v[i][1]-targetY, z=q.v[i][2];
                double x1=-x*cy-z*sy, z1=-x*sy+z*cy;
                double y2=y*cp+z1*sp, z2=-y*sp+z1*cp+camDist;
                pt[i] = new double[]{ox+pw*0.5+x1*focal, oy+ph*0.54-y2*focal, z2};
            }
            tri(img, zbuf, ox, oy, pw, ph, pt[0], pt[1], pt[2], q, 0, 1, 2, shade);
            tri(img, zbuf, ox, oy, pw, ph, pt[0], pt[2], pt[3], q, 0, 2, 3, shade);
        }
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(14, 12, 20, 235)); g.fillRect(ox, oy, pw, 42);
        g.setColor(new Color((accentRgb>>16)&255, (accentRgb>>8)&255, accentRgb&255));
        g.fillRect(ox, oy, 5, 42); g.drawRect(ox, oy, pw-1, ph-1);
        g.setFont(new Font("SansSerif", Font.BOLD, 12)); g.drawString(title, ox+11, oy+18);
        g.setColor(new Color(220, 210, 224)); g.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g.drawString(sub, ox+11, oy+34);
        g.dispose();
    }

    static void tri(BufferedImage img, double[] zbuf, int ox, int oy, int pw, int ph,
                    double[] a, double[] b, double[] c, Quad q, int i0, int i1, int i2, double shade) {
        int minX=Math.max(ox,(int)Math.floor(Math.min(a[0],Math.min(b[0],c[0])))), maxX=Math.min(ox+pw-1,(int)Math.ceil(Math.max(a[0],Math.max(b[0],c[0]))));
        int minY=Math.max(oy+42,(int)Math.floor(Math.min(a[1],Math.min(b[1],c[1])))), maxY=Math.min(oy+ph-1,(int)Math.ceil(Math.max(a[1],Math.max(b[1],c[1]))));
        double area=(b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]);
        if (Math.abs(area)<1e-4) return;
        for (int y=minY;y<=maxY;y++) for (int x=minX;x<=maxX;x++) {
            double w0=((b[0]-x)*(c[1]-y)-(b[1]-y)*(c[0]-x))/area, w1=((c[0]-x)*(a[1]-y)-(c[1]-y)*(a[0]-x))/area, w2=1-w0-w1;
            if (w0<-1e-4||w1<-1e-4||w2<-1e-4) continue;
            double z = 1.0/(w0/a[2]+w1/b[2]+w2/c[2]);
            if (z<0.08) continue;
            int idx=(y-oy)*pw+(x-ox); if (z>=zbuf[idx]) continue;
            double u=w0*q.uv[i0][0]+w1*q.uv[i1][0]+w2*q.uv[i2][0], v=w0*q.uv[i0][1]+w1*q.uv[i1][1]+w2*q.uv[i2][1];
            int tx=Math.max(0,Math.min(q.diff.getWidth()-1,(int)Math.floor(u))), ty=Math.max(0,Math.min(q.diff.getHeight()-1,(int)Math.floor(v)));
            int px=q.diff.getRGB(tx,ty); if (((px>>>24)&255)<40) continue;
            int r=clampI((int)(((px>>16)&255)*shade)), g=clampI((int)(((px>>8)&255)*shade)), bl=clampI((int)((px&255)*shade));
            if (q.glow!=null) {
                int gx=q.glow.getRGB(tx,ty), ga=(gx>>>24)&255;
                if (ga>20) { double k=ga/255.0; r=clampI((int)(r*(1-k*0.65)+((gx>>16)&255)*k*1.10)); g=clampI((int)(g*(1-k*0.65)+((gx>>8)&255)*k*1.10)); bl=clampI((int)(bl*(1-k*0.65)+(gx&255)*k*1.10)); }
            }
            zbuf[idx]=z; img.setRGB(x,y,(r<<16)|(g<<8)|bl);
        }
    }

    public static void main(String[] args) throws Exception {
        List<BoneDef> bones = buildBones();
        writeTextures();
        writeGeoAndAnimations(bones);

        BufferedImage diff = ImageIO.read(ASSETS.resolve("textures\\item\\crimson_polearm_model.png").toFile());
        BufferedImage glow = ImageIO.read(ASSETS.resolve("textures\\item\\crimson_polearm_model_glowmask.png").toFile());
        List<Quad> spearQuads  = bonesToQuads(bones, 0.0, 0.0, diff, glow);
        List<Quad> scytheQuads = bonesToQuads(bones, 1.0, 0.0, diff, glow);

        int W = 1640, headerH = 54, gap = 10, PH = 540;
        int H = headerH + PH + gap * 2;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(10, 8, 14)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 68, 82)); g.setFont(new Font("SansSerif", Font.BOLD, 20));
        g.drawString("CRIMSON MOON'S SEMBLANCE — 1:1 SKETCHFAB 360 VIDEO REBUILD (`crimson_polearm.geo.json`)", 14, 26);
        g.setColor(new Color(210, 198, 214)); g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g.drawString("Hollow Ivory-Gold Diamond + Flat 4-Point Black X-Star + Twin Downward Horns + Crimson Star (Dark X-Slit) + Open Figure-8 Spearhead + Scythe Transform", 14, 45);
        g.dispose();

        int pw = (W - gap * 5) / 4;
        renderPanel(img, gap, headerH+gap, pw, PH, spearQuads, 90, 0, 0.18, 4.0, 136.0,
                "1. FULL SPEAR (Front)", "51px slim black pole, gold/red butt", 0xE6C98C, true);
        renderPanel(img, gap*2+pw, headerH+gap, pw, PH, spearQuads, 90, 0, 1.24, 4.0, 355.0,
                "2. HEAD CLOSE-UP (Front)", "X-Star, Dark X-Slit, Open Fig-8 Loop", 0xFF3E4E, false);
        renderPanel(img, gap*3+pw*2, headerH+gap, pw, PH, spearQuads, 148, 8, 1.24, 4.0, 340.0,
                "3. HEAD CLOSE-UP (3/4 Side)", "Razor-slim layered profile (not chunky!)", 0x70D6FF, false);
        renderPanel(img, gap*4+pw*3, headerH+gap, pw, PH, scytheQuads, 90, 0, 0.35, 4.0, 132.0,
                "4. SCYTHE FORM ([R]/[RMB])", "Hinge [0,22.8,0] + Blood Moon Crescent", 0xFF2838, true);

        ImageIO.write(img, "PNG", OUT_PREVIEW.toFile());
        int totalCubes = bones.stream().mapToInt(b -> b.cubes.size()).sum();
        System.out.println("Wrote 1:1 Sketchfab crimson_polearm assets (" + totalCubes + " cubes) & " + OUT_PREVIEW);
    }
}

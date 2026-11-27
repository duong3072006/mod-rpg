import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Arlecchino Transforming Polearm ("Crimson Moon's Semblance" -> `crimson_polearm`):
 * - Sculpted directly from measured proportions of `CrimsonMoonsSemblance.dae` (Genshin Impact)
 *   and authentic Blood Moon color palette sampled from `Equip_Pole_BloodMoon_01/02_Tex_Diffuse.png`.
 * - Single GeckoLib `.geo.json`: `Y = 0` at grip, shaft `Y:[-19..+22]`, hinge bone `scythe_hinge` at `[0, 18, 0]`
 *   owning `scythe_frame` + glowing crimson energy crescent `scythe_blade_glow` (`AutoGlowingGeoLayer`).
 * - Generates `crimson_polearm.geo.json`, `crimson_polearm.animation.json` (`transform_to_scythe` 0.32s easeOutBack),
 *   `crimson_polearm_model.png`, `crimson_polearm_model_glowmask.png`, `models/item/crimson_polearm.json`,
 *   AND renders a full Orthographic + 3D Stance Blueprint (`crimson_polearm_blueprint_preview.png`).
 */
public class BuildCrimsonPolearmAssets {
    static final Path ASSETS = Path.of("D:\\cremod\\mod-rpg\\src\\main\\resources\\assets\\abyssalrpg");
    static final Path OUT_PREVIEW = Path.of("C:\\Users\\lucka\\.gemini\\antigravity\\brain\\6b270670-349b-4122-a74d-bf2d4d46e806\\crimson_polearm_blueprint_preview.png");
    static final int TEX_W = 512, TEX_H = 512;

    static final Map<String, int[]> SWATCH = new LinkedHashMap<>();
    static {
        SWATCH.put("OBSIDIAN",      new int[]{  8,   8, 56, 56}); // Deep charcoal gunmetal shaft & steel frame
        SWATCH.put("IRON_EDGE",     new int[]{ 72,   8, 56, 56}); // Cool silver-slate filigree & bevel
        SWATCH.put("CHAMPAGNE_GOLD",new int[]{136,   8, 56, 56}); // Antique pale brass/gold collar & trim
        SWATCH.put("GOLD_DARK",     new int[]{200,   8, 56, 56}); // Recessed warm bronze-gold shadow
        SWATCH.put("CRIMSON_DARK",  new int[]{264,   8, 56, 56}); // Blood Moon deep ruby armor metal
        SWATCH.put("CRIMSON_BRIGHT",new int[]{328,   8, 56, 56}); // Radiant scarlet crimson blade metal
        SWATCH.put("GLOW_CORE",     new int[]{392,   8, 56, 56}); // Emissive molten scarlet-orange core (glowmask!)
        SWATCH.put("GLOW_EDGE",     new int[]{452,   8, 52, 56}); // Emissive star-speckled crimson-gold edge (glowmask!)
        SWATCH.put("RUBY_EYE",      new int[]{  8,  76, 56, 56}); // Faceted Blood Moon X-Cross Ruby Jewel (glowmask!)
        SWATCH.put("GRIP_WRAP",     new int[]{ 72,  76, 56, 56}); // Charcoal & gold cross-laced spear grip
        SWATCH.put("SCYTHE_ENERGY", new int[]{136,  76,120,120}); // Large glowing crimson energy crescent gradient (glowmask!)
        SWATCH.put("SPEAR_BLADE",   new int[]{264,  76, 80,120}); // Ornate crimson-and-obsidian lance tip
    }

    static class Cube {
        double ox, oy, oz, sx, sy, sz, px, py, pz, rx, ry, rz;
        boolean hasRot;
        int[] uv;
        static Cube centered(double cx, double cy, double cz, double sx, double sy, double sz,
                             double rx, double ry, double rz, String sw) {
            Cube c = new Cube();
            c.sx = Math.max(0.05, sx); c.sy = Math.max(0.05, sy); c.sz = Math.max(0.05, sz);
            c.ox = cx - c.sx*0.5; c.oy = cy - c.sy*0.5; c.oz = cz - c.sz*0.5;
            c.px = cx; c.py = cy; c.pz = cz; c.rx = rx; c.ry = ry; c.rz = rz;
            c.hasRot = Math.abs(rx)>1e-3 || Math.abs(ry)>1e-3 || Math.abs(rz)>1e-3;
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

    static List<BoneDef> buildBones() {
        List<BoneDef> bones = new ArrayList<>();
        BoneDef root = new BoneDef("root", null, 0, 0, 0);
        BoneDef shaft = new BoneDef("polearm_shaft", "root", 0, 0, 0);
        BoneDef head = new BoneDef("spear_head", "polearm_shaft", 0, 14, 0);
        BoneDef hinge = new BoneDef("scythe_hinge", "polearm_shaft", 0, 18, 0);
        BoneDef sFrame = new BoneDef("scythe_frame", "scythe_hinge", 0, 18, 0);
        BoneDef sGlow  = new BoneDef("scythe_blade_glow", "scythe_hinge", 0, 18, 0);
        bones.addAll(List.of(root, shaft, head, hinge, sFrame, sGlow));

        // 1. LOWER TRAIL SPIKE & BUTT FINIAL (Y: -19.0 .. -10.5 — matching Equip_Pole_BloodMoon_Trail!)
        for (int i = 0; i < 6; i++) {
            double t0 = i / 6.0, t1 = (i + 1) / 6.0, tm = 0.5 * (t0 + t1);
            double ym = lerp(-19.0, -11.4, tm);
            double w = lerp(0.16, 1.05, Math.pow(tm, 0.72));
            String mat = (i < 2) ? "CRIMSON_BRIGHT" : (i < 4 ? "CRIMSON_DARK" : "OBSIDIAN");
            shaft.cubes.add(Cube.centered(0, ym, 0, w * 0.65, 1.38, w * 1.15, 0, 0, 0, mat));
        }
        // Ornate butt cross-fins + gold collar at Y=-11.2
        shaft.cubes.add(Cube.centered(0, -11.4, -0.95, 0.36, 2.6, 0.65, -18, 0, 0, "CRIMSON_BRIGHT"));
        shaft.cubes.add(Cube.centered(0, -11.4,  0.95, 0.36, 2.6, 0.65,  18, 0, 0, "CRIMSON_BRIGHT"));
        shaft.cubes.add(Cube.centered(0, -12.6,  0.00, 0.44, 1.2, 0.72,   0, 0, 0, "RUBY_EYE"));
        shaft.cubes.add(Cube.centered(0, -10.6,  0.00, 1.22, 0.85, 1.22,  0, 0, 0, "CHAMPAGNE_GOLD"));
        shaft.cubes.add(Cube.centered(0, -10.0,  0.00, 1.06, 0.45, 1.06,  0, 0, 0, "GOLD_DARK"));

        // 2. OCTAGONAL OBSIDIAN POLEARM SHAFT & CENTERED GRIP (Y: -9.8 .. +11.6, Y = 0 dead-center in hand!)
        shaft.cubes.add(Cube.centered(0, -6.5, 0, 0.78, 6.8, 0.94, 0, 0, 0, "OBSIDIAN"));
        shaft.cubes.add(Cube.centered(0, -6.5, 0, 0.94, 6.8, 0.78, 0, 0, 0, "IRON_EDGE"));
        // Grip Sleeve around Y = 0 (-3.2 .. +3.2) with antique champagne-gold collars!
        shaft.cubes.add(Cube.centered(0,  0.0, 0, 1.02, 5.8, 1.02, 0, 0, 0, "GRIP_WRAP"));
        shaft.cubes.add(Cube.centered(0, -3.1, 0, 1.24, 0.65, 1.24, 0, 0, 0, "CHAMPAGNE_GOLD"));
        shaft.cubes.add(Cube.centered(0,  3.1, 0, 1.24, 0.65, 1.24, 0, 0, 0, "CHAMPAGNE_GOLD"));
        shaft.cubes.add(Cube.centered(0,  0.0, 0, 1.12, 0.42, 1.12, 0, 0, 0, "CRIMSON_DARK"));
        // Upper shaft Y: +3.4 .. +11.6 with crimson filigree vein!
        shaft.cubes.add(Cube.centered(0,  7.5, 0, 0.82, 8.2, 0.98, 0, 0, 0, "OBSIDIAN"));
        shaft.cubes.add(Cube.centered(0,  7.5, 0, 0.98, 8.2, 0.82, 0, 0, 0, "IRON_EDGE"));
        shaft.cubes.add(Cube.centered(0,  7.6, -0.50, 0.24, 6.4, 0.14, 0, 0, 0, "GLOW_CORE"));
        shaft.cubes.add(Cube.centered(0,  7.6,  0.50, 0.24, 6.4, 0.14, 0, 0, 0, "GLOW_CORE"));
        shaft.cubes.add(Cube.centered(0, 11.4, 0, 1.38, 0.80, 1.38, 0, 0, 0, "CHAMPAGNE_GOLD"));

        // 3. BLOOD MOON GOTHIC COLLAR & CROSS-RUBY EYE (Y: +11.8 .. +18.0 — width ±3.1px matching DAE!)
        head.cubes.add(Cube.centered(0, 13.8, 0, 1.28, 3.8, 2.65, 0, 0, 0, "OBSIDIAN"));
        head.cubes.add(Cube.centered(0, 14.0, 0, 1.48, 2.3, 2.30, 45, 0, 0, "CHAMPAGNE_GOLD"));
        // Iconic 4-pointed faceted Scarlet Blood Moon Eye (glows fiercely via AutoGlowingGeoLayer!)
        head.cubes.add(Cube.centered(0, 14.0, 0, 1.62, 1.55, 1.55, 45, 0, 0, "RUBY_EYE"));
        head.cubes.add(Cube.centered(0, 14.0, 0, 1.70, 0.46, 2.15,  0, 0, 0, "GLOW_EDGE"));
        head.cubes.add(Cube.centered(0, 14.0, 0, 1.70, 2.15, 0.46,  0, 0, 0, "GLOW_EDGE"));
        // Sweeping Gothic Wing Bolsters flanking the collar (Z: -3.2 .. +3.2!)
        head.cubes.add(Cube.centered(0, 13.6, -2.15, 0.72, 2.6, 1.85, -24, 0, 0, "CRIMSON_DARK"));
        head.cubes.add(Cube.centered(0, 13.6,  2.15, 0.72, 2.6, 1.85,  24, 0, 0, "CRIMSON_DARK"));
        head.cubes.add(Cube.centered(0, 12.6, -2.75, 0.44, 1.9, 0.95, -42, 0, 0, "CHAMPAGNE_GOLD"));
        head.cubes.add(Cube.centered(0, 12.6,  2.75, 0.44, 1.9, 0.95,  42, 0, 0, "CHAMPAGNE_GOLD"));
        head.cubes.add(Cube.centered(0, 16.4, -1.35, 0.62, 2.4, 1.10,  18, 0, 0, "OBSIDIAN"));
        head.cubes.add(Cube.centered(0, 16.4,  1.35, 0.62, 2.4, 1.10, -18, 0, 0, "OBSIDIAN"));
        // Hinge socket ring right at [0, 18, 0]
        head.cubes.add(Cube.centered(0, 17.8,  0.00, 1.15, 1.15, 1.55, 0, 0, 0, "CHAMPAGNE_GOLD"));

        // 4. SLEEK CRIMSON SPEARHEAD TIP (Y: +15.2 .. +22.0 — always visible in Spear Form & anchors Scythe crest!)
        for (int i = 0; i < 6; i++) {
            double t0 = i / 6.0, t1 = (i + 1) / 6.0, tm = 0.5 * (t0 + t1);
            double ym = lerp(15.6, 22.0, tm);
            double zW = lerp(1.95, 0.14, Math.pow(tm, 0.85));
            double xW = lerp(0.68, 0.12, Math.pow(tm, 0.90));
            head.cubes.add(Cube.centered(0, ym, 0, xW, 1.22, zW, 0, 0, 0, "SPEAR_BLADE"));
            head.cubes.add(Cube.centered(0, ym, 0, xW * 0.45, 1.16, zW * 0.42, 0, 0, 0, "GLOW_CORE"));
        }

        // 5. TRANSFORMING SCYTHE FRAME (`scythe_frame` under `scythe_hinge` @ [0, 18, 0]):
        //    Exact Genshin Sickle proportions: Back Counter-Wing (+Z to +8.4px) + Arching Dark Obsidian/Gold Crescent Spine (-Z to -17.5px)!
        //    5A. Back Counter-Wing (smooth razor-sharp obsidian-gold dorsal horn sweeping +Z & curving back)
        double[][] backArc = {
            {0.8, 18.2, 1.35, 1.9, -20},
            {2.6, 18.9, 1.15, 2.5, -14},
            {4.6, 19.2, 0.90, 2.5,  -2},
            {6.6, 18.7, 0.62, 2.5,  18},
            {8.3, 17.6, 0.30, 2.2,  36}
        };
        for (double[] s : backArc) {
            sFrame.cubes.add(Cube.centered(0, s[1], s[0], 0.56, s[2], s[3], s[4], 0, 0, "OBSIDIAN"));
            sFrame.cubes.add(Cube.centered(0, s[1] + 0.34, s[0], 0.34, 0.34, s[3]*0.96, s[4], 0, 0, "CHAMPAGNE_GOLD"));
            sGlow.cubes.add(Cube.centered(0, s[1] - 0.52, s[0], 0.24, s[2]*0.72, s[3]*1.04, s[4], 0, 0, "SCYTHE_ENERGY"));
        }

        //    5B. Primary Grand Crimson Moon Crescent Scythe Spine & Glowing Energy Blade (Z: 0 -> -18.2, curving smoothly down to Y = +10.2!)
        int segs = 18;
        for (int i = 0; i < segs; i++) {
            double t = (i + 0.5) / segs;
            double t0 = Math.max(0.0, t - 0.03), t1 = Math.min(1.0, t + 0.03);
            double z  = -lerp(0.5, 18.2, Math.pow(t, 0.94));
            double y  = 18.3 + 2.6 * Math.sin(t * Math.PI * 0.72) - 9.2 * Math.pow(t, 1.78);
            double z0 = -lerp(0.5, 18.2, Math.pow(t0, 0.94)), z1 = -lerp(0.5, 18.2, Math.pow(t1, 0.94));
            double y0 = 18.3 + 2.6 * Math.sin(t0 * Math.PI * 0.72) - 9.2 * Math.pow(t0, 1.78);
            double y1 = 18.3 + 2.6 * Math.sin(t1 * Math.PI * 0.72) - 9.2 * Math.pow(t1, 1.78);
            double dz = z1 - z0, dy = y1 - y0;
            // Exact GeckoLib tangent angle: rx(-angDeg) maps -Z -> (+dy, -dz) so every segment flows SILKY-SMOOTH along the crescent!
            double slopeDeg = Math.toDegrees(Math.atan2(dy, -dz));
            double angDeg = -slopeDeg;
            double segLen = Math.hypot(dz, dy) / (t1 - t0) / segs * 1.32;

            // Dark obsidian-gold structural spine on outer upper arc (`scythe_frame`)
            double spineH = lerp(1.32, 0.22, Math.pow(t, 1.15));
            double spineX = lerp(0.60, 0.16, Math.pow(t, 1.05));
            if (t < 0.76) {
                sFrame.cubes.add(Cube.centered(0, y + 0.32, z, spineX, spineH, segLen, angDeg, 0, 0, "OBSIDIAN"));
                sFrame.cubes.add(Cube.centered(0, y + 0.74, z, spineX * 0.62, 0.28, segLen * 0.96, angDeg, 0, 0, "CHAMPAGNE_GOLD"));
            }

            // Radiant Blood-Crimson Energy Crescent Blade (`scythe_blade_glow`, AutoGlowingGeoLayer!)
            double bladeH = lerp(2.05, 3.25, Math.sin(t * Math.PI * 0.80)) * Math.pow(1.0 - Math.pow(t, 2.3), 0.62) + 0.18;
            double bladeX = lerp(0.36, 0.12, t);
            // Inward-downward normal perpendicular to tangent (dz, dy)
            double tanL = Math.max(1e-6, Math.hypot(dz, dy));
            double ny = dz / tanL;   // negative (downward) since dz < 0
            double nz = -dy / tanL;  // inward toward shaft as blade curves down
            double by = y + ny * (bladeH * 0.44 + 0.18);
            double bz = z + nz * (bladeH * 0.44 + 0.18);
            sGlow.cubes.add(Cube.centered(0, by, bz, bladeX, bladeH, segLen * 1.08, angDeg, 0, 0, "SCYTHE_ENERGY"));

            // Razor-hot starlight scarlet-gold cutting rim along the very inner crescent edge!
            double ey = y + ny * (bladeH * 0.88 + 0.22);
            double ez = z + nz * (bladeH * 0.88 + 0.22);
            sGlow.cubes.add(Cube.centered(0, ey, ez, Math.max(0.10, bladeX * 0.52), 0.44, segLen * 1.12, angDeg, 0, 0, "GLOW_EDGE"));
        }

        // Inner crescent crimson-gold holographic arch linking collar to mid-scythe
        for (int i = 0; i < 7; i++) {
            double t = (i + 0.5) / 7.0;
            double z = -lerp(1.4, 10.2, t);
            double y = 14.8 + 1.6 * Math.sin(t * Math.PI) - 1.3 * t;
            sGlow.cubes.add(Cube.centered(0, y, z, 0.20, 0.58, 1.85, -8 + 22 * t, 0, 0, "GLOW_CORE"));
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

        // Fill base dark obsidian canvas
        gd.setColor(new Color(0x1D, 0x1C, 0x22, 255)); gd.fillRect(0, 0, TEX_W, TEX_H);
        gg.setComposite(AlphaComposite.Clear); gg.fillRect(0, 0, TEX_W, TEX_H);
        gg.setComposite(AlphaComposite.SrcOver);

        // Swatches sampled faithfully from `Equip_Pole_BloodMoon_01/02_Tex_Diffuse.png`
        fillGrad(gd, "OBSIDIAN",       new Color(0x2E2E37), new Color(0x18171D), true);
        fillGrad(gd, "IRON_EDGE",      new Color(0x6D6E7B), new Color(0x363640), true);
        fillGrad(gd, "CHAMPAGNE_GOLD", new Color(0xEFE2C2), new Color(0x9C8A6D), false);
        fillGrad(gd, "GOLD_DARK",      new Color(0x8C7B61), new Color(0x4E4335), false);
        fillGrad(gd, "CRIMSON_DARK",   new Color(0x8A0D14), new Color(0x3D0408), false);
        fillGrad(gd, "CRIMSON_BRIGHT", new Color(0xDC1B1E), new Color(0x78090F), false);

        // Grip wrap: dark iron + champagne gold diamond lacing
        int[] gw = SWATCH.get("GRIP_WRAP");
        fillGrad(gd, "GRIP_WRAP", new Color(0x28272F), new Color(0x16151B), true);
        gd.setColor(new Color(0xC5B597)); gd.setStroke(new BasicStroke(2.2f));
        for (int y = gw[1]; y < gw[1] + gw[3]; y += 14) {
            gd.drawLine(gw[0], y, gw[0] + gw[2], y + 14);
            gd.drawLine(gw[0] + gw[2], y, gw[0], y + 14);
        }

        // Spear blade: dark obsidian core + crimson edge sheen
        int[] sb = SWATCH.get("SPEAR_BLADE");
        gd.setPaint(new GradientPaint(sb[0], sb[1], new Color(0xE8221D), sb[0] + sb[2], sb[1] + sb[3], new Color(0x261419)));
        gd.fillRect(sb[0], sb[1], sb[2], sb[3]);
        gd.setColor(new Color(0xFF6B42)); gd.fillRect(sb[0] + sb[2]/2 - 4, sb[1], 8, sb[3]);

        // Glowing Core swatch (both diffuse & glowmask!)
        fillGrad(gd, "GLOW_CORE", new Color(0xFF2B20), new Color(0xB80A12), false);
        fillGrad(gg, "GLOW_CORE", new Color(0xFF2B20), new Color(0xB80A12), false);

        // Glowing Edge swatch (molten scarlet -> warm starlight gold rim!)
        fillGrad(gd, "GLOW_EDGE", new Color(0xFFE4A0), new Color(0xFF3322), false);
        fillGrad(gg, "GLOW_EDGE", new Color(0xFFE4A0), new Color(0xFF3322), false);

        // Faceted Blood Moon X-Cross Ruby Eye (both diffuse & glowmask!)
        int[] re = SWATCH.get("RUBY_EYE");
        gd.setPaint(new RadialGradientPaint(re[0]+re[2]*0.5f, re[1]+re[3]*0.5f, re[2]*0.55f,
                new float[]{0f, 0.55f, 1f}, new Color[]{new Color(0xFF9060), new Color(0xF01818), new Color(0x5A0408)}));
        gd.fillRect(re[0], re[1], re[2], re[3]);
        gg.setPaint(new RadialGradientPaint(re[0]+re[2]*0.5f, re[1]+re[3]*0.5f, re[2]*0.55f,
                new float[]{0f, 0.55f, 1f}, new Color[]{new Color(0xFF9060), new Color(0xF01818), new Color(0x70060A)}));
        gg.fillRect(re[0], re[1], re[2], re[3]);

        // Grand Glowing Crimson Moon Energy Crescent (`SCYTHE_ENERGY` with starlight sparkles & luminous ribbons!)
        int[] se = SWATCH.get("SCYTHE_ENERGY");
        GradientPaint scyGrad = new GradientPaint(se[0], se[1], new Color(0x6E060C), se[0], se[1]+se[3], new Color(0xFF281F));
        gd.setPaint(scyGrad); gd.fillRect(se[0], se[1], se[2], se[3]);
        gg.setPaint(new GradientPaint(se[0], se[1], new Color(0x880810), se[0], se[1]+se[3], new Color(0xFF3224)));
        gg.fillRect(se[0], se[1], se[2], se[3]);
        // Luminous energy veins + golden starlight speckles inspired directly by Equip_Pole_BloodMoon_02_Tex_Diffuse.png!
        gd.setColor(new Color(0xFF9858, false)); gd.setStroke(new BasicStroke(2.5f));
        gg.setColor(new Color(0xFFA060, false)); gg.setStroke(new BasicStroke(2.5f));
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
                ? new GradientPaint(r[0], r[1], c1, r[0]+r[2], r[1], c2)
                : new GradientPaint(r[0], r[1], c1, r[0], r[1]+r[3], c2));
        g.fillRect(r[0], r[1], r[2], r[3]);
    }

    static String fmt(double v) { return String.format(Locale.ROOT, "%.3f", v); }

    static void writeGeoAndAnimations(List<BoneDef> bones) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"format_version\": \"1.12.0\",\n  \"minecraft:geometry\": [\n    {\n");
        sb.append("      \"description\": {\n        \"identifier\": \"geometry.crimson_polearm\",\n");
        sb.append("        \"texture_width\": 512,\n        \"texture_height\": 512,\n");
        sb.append("        \"visible_bounds_width\": 3.2,\n        \"visible_bounds_height\": 3.6,\n        \"visible_bounds_offset\": [0.0, 0.2, 0.0]\n      },\n");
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

        // GeckoLib 4.8.3 Animation JSON: `transform_to_scythe` (0.32s, easeOutBack) + `transform_to_spear` + static zero-jitter holds!
        String animJson = """
            {
              "format_version": "1.8.0",
              "animations": {
                "idle_spear": {
                  "loop": "hold_on_last_frame",
                  "animation_length": 0.04,
                  "bones": {
                    "scythe_hinge": {
                      "scale": [0.0, 0.0, 0.0]
                    }
                  }
                },
                "idle_scythe": {
                  "loop": "hold_on_last_frame",
                  "animation_length": 0.04,
                  "bones": {
                    "scythe_hinge": {
                      "scale": [1.0, 1.0, 1.0]
                    }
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

        // Clean Item Display JSON
        String modelJson = """
            {
              "parent": "builtin/entity",
              "gui_light": "front",
              "display": {
                "thirdperson_righthand": { "translation": [0, 0.5, 0], "scale": [0.95, 0.95, 0.95] },
                "thirdperson_lefthand":  { "translation": [0, 0.5, 0], "scale": [0.95, 0.95, 0.95] },
                "firstperson_righthand": { "rotation": [0, -90, 22], "translation": [1.2, 2.0, 0.8], "scale": [0.76, 0.76, 0.76] },
                "firstperson_lefthand":  { "rotation": [0, 90, -22], "translation": [1.2, 2.0, 0.8], "scale": [0.76, 0.76, 0.76] },
                "ground": { "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55] },
                "gui": { "rotation": [0, 90, -42], "translation": [-1.2, -1.0, 0], "scale": [0.42, 0.42, 0.42] }
              }
            }
            """;
        Path itemModelPath = ASSETS.resolve("models\\item\\crimson_polearm.json");
        Files.createDirectories(itemModelPath.getParent());
        Files.writeString(itemModelPath, modelJson, StandardCharsets.UTF_8);
    }

    // === 3D Renderer for Orthographic Blueprint & Arlecchino Spear/Scythe F5 Stances ===
    static double[] id() { double[] m = new double[16]; m[0]=m[5]=m[10]=m[15]=1; return m; }
    static double[] mul(double[] a, double[] b) { double[] r=new double[16]; for(int i=0;i<4;i++)for(int j=0;j<4;j++)for(int k=0;k<4;k++)r[i*4+j]+=a[i*4+k]*b[k*4+j]; return r; }
    static double[] trans(double x, double y, double z) { double[] m=id(); m[3]=x; m[7]=y; m[11]=z; return m; }
    static double[] scale(double x, double y, double z) { double[] m=id(); m[0]=x; m[5]=y; m[10]=z; return m; }
    static double[] rx(double d) { double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r),m[]=id(); m[5]=c;m[6]=-s;m[9]=s;m[10]=c; return m; }
    static double[] ry(double d) { double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r),m[]=id(); m[0]=c;m[2]=s;m[8]=-s;m[10]=c; return m; }
    static double[] rz(double d) { double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r),m[]=id(); m[0]=c;m[1]=-s;m[4]=s;m[5]=c; return m; }
    static double[] app(double[] m, double[] p) { return new double[]{m[0]*p[0]+m[1]*p[1]+m[2]*p[2]+m[3], m[4]*p[0]+m[5]*p[1]+m[6]*p[2]+m[7], m[8]*p[0]+m[9]*p[1]+m[10]*p[2]+m[11]}; }
    static double[] appVec(double[] m, double[] v) { return new double[]{m[0]*v[0]+m[1]*v[1]+m[2]*v[2], m[4]*v[0]+m[5]*v[1]+m[6]*v[2], m[8]*v[0]+m[9]*v[1]+m[10]*v[2]}; }
    static double[] invertRigid(double[] m) { double[] r=id(); for(int i=0;i<3;i++)for(int j=0;j<3;j++)r[i*4+j]=m[j*4+i]; double tx=m[3],ty=m[7],tz=m[11]; r[3]=-(r[0]*tx+r[1]*ty+r[2]*tz); r[7]=-(r[4]*tx+r[5]*ty+r[6]*tz); r[11]=-(r[8]*tx+r[9]*ty+r[10]*tz); return r; }
    static double[] norm(double[] v) { double l=Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]); return l<1e-9?new double[]{0,1,0}:new double[]{v[0]/l,v[1]/l,v[2]/l}; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]}; }
    static double dot(double[] a, double[] b) { return a[0]*b[0]+a[1]*b[1]+a[2]*b[2]; }
    static double[] sub(double[] a, double[] b) { return new double[]{a[0]-b[0], a[1]-b[1], a[2]-b[2]}; }
    static double[] sc(double[] a, double s) { return new double[]{a[0]*s, a[1]*s, a[2]*s}; }

    static double[] solveBladeEulerXZY(double[] handWorldMat, double[] desiredAxisY_W, double[] desiredNegZ_W) {
        double[] invH = invertRigid(handWorldMat);
        double[] yTarget = norm(appVec(invH, desiredAxisY_W));
        double[] nz = appVec(invH, desiredNegZ_W);
        nz = sub(nz, sc(yTarget, dot(nz, yTarget)));
        double[] zTarget = sc(norm(nz), -1.0);
        double[] xTarget = norm(cross(yTarget, zTarget));
        zTarget = norm(cross(xTarget, yTarget));
        double[] R = id();
        R[0]=xTarget[0]; R[1]=yTarget[0]; R[2]=zTarget[0];
        R[4]=xTarget[1]; R[5]=yTarget[1]; R[6]=zTarget[1];
        R[8]=xTarget[2]; R[9]=yTarget[2]; R[10]=zTarget[2];
        double roll = Math.asin(Math.max(-1.0, Math.min(1.0, -R[1])));
        double pitch = Math.abs(Math.cos(roll))>1e-4 ? Math.atan2(R[9], R[5]) : Math.atan2(-R[6], R[10]);
        double yaw   = Math.abs(Math.cos(roll))>1e-4 ? Math.atan2(R[2], R[0]) : 0.0;
        return new double[]{Math.toDegrees(pitch), Math.toDegrees(roll), Math.toDegrees(yaw)};
    }

    static class Quad { double[][] v=new double[4][3], uv; BufferedImage diff, glow; int flatRgb=-1; }

    static List<Quad> bonesToQuads(List<BoneDef> bones, double scytheScale, double scytheTiltDeg, BufferedImage diff, BufferedImage glow) {
        List<Quad> out = new ArrayList<>();
        double[] Mhinge = mul(trans(0, 18.0, 0), mul(rx(-scytheTiltDeg), mul(scale(scytheScale, scytheScale, scytheScale), trans(0, -18.0, 0))));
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

    static List<Quad> makeBox(double x0, double y0, double z0, double x1, double y1, double z1, int rgb) {
        List<Quad> out = new ArrayList<>();
        double[][] cs={{x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}};
        int[][] idx={{0,1,2,3},{5,4,7,6},{4,0,3,7},{1,5,6,2},{3,2,6,7},{4,5,1,0}};
        for (int[] f : idx) { Quad q=new Quad(); q.v=new double[][]{cs[f[0]],cs[f[1]],cs[f[2]],cs[f[3]]}; q.flatRgb=rgb; out.add(q); }
        return out;
    }
    static List<Quad> xform(List<Quad> src, double[] M) {
        List<Quad> out = new ArrayList<>(src.size());
        for (Quad q : src) { Quad n=new Quad(); for(int i=0;i<4;i++) n.v[i]=app(M,q.v[i]); n.uv=q.uv;n.diff=q.diff;n.glow=q.glow;n.flatRgb=q.flatRgb; out.add(n); }
        return out;
    }

    static void renderScenePanel(BufferedImage img, int ox, int oy, int pw, int ph, List<Quad> scene,
                                 double camYaw, double camPitch, double targetY, double camDist, double focal, boolean ortho,
                                 String title, String sub, int accentRgb, boolean drawRuler) {
        for (int y = 0; y < ph; y++) {
            double t = y / (double)ph;
            int r=(int)(16+18*t), g=(int)(14+14*t), b=(int)(24+22*t);
            int col=(r<<16)|(g<<8)|b;
            for (int x = ox; x < ox + pw; x++) img.setRGB(x, oy + y, col);
        }
        if (drawRuler) {
            Graphics2D rg = img.createGraphics();
            rg.setColor(new Color(70, 52, 64, 140));
            for (int py = -20; py <= 24; py += 4) {
                int sy = (int)Math.round(oy + ph*0.54 - (py/16.0 - targetY) * focal);
                if (sy > oy + 44 && sy < oy + ph - 8) {
                    rg.drawLine(ox + 34, sy, ox + pw - 10, sy);
                    rg.setFont(new Font("Monospaced", Font.PLAIN, 10));
                    rg.setColor(py == 0 ? new Color(255, 215, 90) : (py == 18 ? new Color(255, 85, 95) : new Color(150, 140, 165)));
                    rg.drawString(String.format("%+d", py), ox + 6, sy + 4);
                    rg.setColor(new Color(70, 52, 64, 140));
                }
            }
            rg.dispose();
        }
        double[] zbuf = new double[pw*ph]; Arrays.fill(zbuf, 1e9);
        double cy=Math.cos(Math.toRadians(camYaw)), sy=Math.sin(Math.toRadians(camYaw));
        double cp=Math.cos(Math.toRadians(camPitch)), sp=Math.sin(Math.toRadians(camPitch));
        double[] light = norm(new double[]{0.42, 0.78, -0.45});
        for (Quad q : scene) {
            double[] u={q.v[1][0]-q.v[0][0],q.v[1][1]-q.v[0][1],q.v[1][2]-q.v[0][2]};
            double[] v={q.v[2][0]-q.v[0][0],q.v[2][1]-q.v[0][1],q.v[2][2]-q.v[0][2]};
            double shade = 0.56 + 0.44 * Math.abs(dot(norm(cross(u, v)), light));
            double[][] pt = new double[4][3];
            for (int i=0;i<4;i++) {
                double x=q.v[i][0], y=q.v[i][1]-targetY, z=q.v[i][2];
                double x1=-x*cy-z*sy, z1=-x*sy+z*cy;
                double y2=y*cp+z1*sp, z2=-y*sp+z1*cp+camDist;
                double f = ortho ? focal : (focal / Math.max(0.10, z2));
                pt[i] = new double[]{ox+pw*0.5+x1*f, oy+ph*0.54-y2*f, z2};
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
            int rgb;
            if (q.flatRgb>=0) {
                rgb=(clampI((int)(((q.flatRgb>>16)&255)*shade))<<16)|(clampI((int)(((q.flatRgb>>8)&255)*shade))<<8)|clampI((int)((q.flatRgb&255)*shade));
            } else {
                double u=w0*q.uv[i0][0]+w1*q.uv[i1][0]+w2*q.uv[i2][0], v=w0*q.uv[i0][1]+w1*q.uv[i1][1]+w2*q.uv[i2][1];
                int tx=Math.max(0,Math.min(q.diff.getWidth()-1,(int)Math.floor(u))), ty=Math.max(0,Math.min(q.diff.getHeight()-1,(int)Math.floor(v)));
                int px=q.diff.getRGB(tx,ty); if (((px>>>24)&255)<40) continue;
                int r=clampI((int)(((px>>16)&255)*shade)), g=clampI((int)(((px>>8)&255)*shade)), bl=clampI((int)((px&255)*shade));
                if (q.glow!=null) {
                    int gx=q.glow.getRGB(tx,ty), ga=(gx>>>24)&255;
                    if (ga>20) { double k=ga/255.0; r=clampI((int)(r*(1-k)+((gx>>16)&255)*k)); g=clampI((int)(g*(1-k)+((gx>>8)&255)*k)); bl=clampI((int)(bl*(1-k)+(gx&255)*k)); }
                }
                rgb=(r<<16)|(g<<8)|bl;
            }
            zbuf[idx]=z; img.setRGB(x,y,rgb);
        }
    }

    static List<Quad> buildPlayerWithPolearm(List<Quad> wepMesh, double rootY, double rootYaw, double bodyX, double bodyY,
                                             double rAX, double rAY, double rAZ, double rEX,
                                             double lAX, double lAY, double lAZ, double lEX,
                                             double[] bladeDirW, double[] edgeDirW, double offY, String tag) {
        List<Quad> scene = new ArrayList<>();
        scene.addAll(makeBox(-1.6, -0.025, -1.6, 1.6, 0.0, 1.6, 0x332D38));
        scene.addAll(makeBox(-0.85, 0.001, -0.85, 0.85, 0.004, 0.85, 0x473D4F));
        double[] Mmodel = mul(trans(0, rootY, 0), mul(ry(rootYaw), mul(scale(-1,-1,1), trans(0, -1.501, 0))));
        double[] Mhead = mul(Mmodel, mul(ry(rootYaw), rx(-4)));
        double[] Mbody = mul(Mmodel, mul(ry(bodyY), rx(bodyX)));
        double[] MrLeg = mul(Mmodel, mul(trans(-1.9/16.0, 12/16.0, 0), mul(rz(10), rx(-14))));
        double[] MlLeg = mul(Mmodel, mul(trans( 1.9/16.0, 12/16.0, 0), mul(rz(-10), rx(14))));
        double[] MrUp  = mul(Mmodel, mul(trans(-5/16.0, 2/16.0, 0), mul(rz(rAZ), mul(ry(rAY), rx(rAX)))));
        double[] MrFo  = mul(MrUp, mul(trans(0, 4/16.0, 0), rx(rEX)));
        double[] MlUp  = mul(Mmodel, mul(trans( 5/16.0, 2/16.0, 0), mul(rz(lAZ), mul(ry(lAY), rx(lAX)))));
        double[] MlFo  = mul(MlUp, mul(trans(0, 4/16.0, 0), rx(lEX)));

        scene.addAll(xform(makeBox(-4/16.0,-8/16.0,-4/16.0, 4/16.0,0,4/16.0, 0xECECEC), Mhead));
        scene.addAll(xform(makeBox(-3/16.0,-5.5/16.0,-4.06/16.0, -1.6/16.0,-3.5/16.0,-4.0/16.0, 0xD92028), Mhead));
        scene.addAll(xform(makeBox( 1.6/16.0,-5.5/16.0,-4.06/16.0,  3.0/16.0,-3.5/16.0,-4.0/16.0, 0xD92028), Mhead));
        scene.addAll(xform(makeBox(-4/16.0,0,-2/16.0, 4/16.0,12/16.0,2/16.0, 0x26242C), Mbody));
        scene.addAll(xform(makeBox(-4.2/16.0,-0.4/16.0,-2.2/16.0, 4.2/16.0,2.2/16.0,2.2/16.0, 0xB81822), Mbody));
        scene.addAll(xform(makeBox(-2/16.0,0,-2/16.0, 2/16.0,12/16.0,2/16.0, 0x2E2C36), MrLeg));
        scene.addAll(xform(makeBox(-2/16.0,0,-2/16.0, 2/16.0,12/16.0,2/16.0, 0x282630), MlLeg));
        scene.addAll(xform(makeBox(-3/16.0,-2/16.0,-2/16.0, 1/16.0,4/16.0,2/16.0, 0xE6E4EC), MrUp));
        scene.addAll(xform(makeBox(-3/16.0,0,-2/16.0, 1/16.0,6/16.0,2/16.0, 0x2A2832), MrFo));
        scene.addAll(xform(makeBox(-1/16.0,-2/16.0,-2/16.0, 3/16.0,4/16.0,2/16.0, 0xE6E4EC), MlUp));
        scene.addAll(xform(makeBox(-1/16.0,0,-2/16.0, 3/16.0,6/16.0,2/16.0, 0x2A2832), MlFo));

        double[] MrH = mul(MrUp, mul(trans(0, 4/16.0, 0), mul(rx(rEX), mul(trans(0, -4/16.0, 0), mul(rx(-90), mul(ry(180), trans(1/16.0, 2/16.0, -10/16.0)))))));
        double[] eu = solveBladeEulerXZY(MrH, norm(bladeDirW), norm(edgeDirW));
        double[] Mrot = mul(MrH, mul(rx(eu[0]), mul(rz(eu[1]), ry(eu[2]))));
        double[] rFistW = app(MrFo, new double[]{-1.0/16.0, 4.5/16.0, 0});
        double[] inB = app(invertRigid(Mrot), rFistW);
        double[] Mw = mul(Mrot, mul(trans(inB[0], inB[1] + offY, inB[2]), scale(0.95, 0.95, 0.95)));
        scene.addAll(xform(wepMesh, Mw));
        double[] buttW = app(Mw, new double[]{0, -19.0/16.0, 0});
        double[] eyeW  = app(Mw, new double[]{0,  14.0/16.0, 0});
        double[] hingeW = app(Mw, new double[]{0, 18.0/16.0, 0});
        // Check world-space head bounding box clearance (Head Y: [1.50..2.00], X/Z approx [-0.26..+0.26])
        double headDistEye = Math.sqrt(
                Math.pow(Math.max(0.0, Math.abs(eyeW[0]) - 0.26), 2)
              + Math.pow(Math.max(0.0, Math.max(1.50 - eyeW[1], eyeW[1] - 2.00)), 2)
              + Math.pow(Math.max(0.0, Math.abs(eyeW[2]) - 0.26), 2));
        System.out.printf("%s rB=(%.2f,%.2f,%.2f) off=(%.3f,%.3f,%.3f) buttY=%.2f eyeW=(%.2f,%.2f,%.2f) hingeW=(%.2f,%.2f,%.2f) headClr=%.1fpx%n",
                tag, eu[0], eu[1], eu[2], inB[0], inB[1]+offY, inB[2], buttW[1], eyeW[0], eyeW[1], eyeW[2], hingeW[0], hingeW[1], hingeW[2], headDistEye * 16.0);
        return scene;
    }

    public static void main(String[] args) throws Exception {
        List<BoneDef> bones = buildBones();
        writeTextures();
        writeGeoAndAnimations(bones);

        BufferedImage diff = ImageIO.read(ASSETS.resolve("textures\\item\\crimson_polearm_model.png").toFile());
        BufferedImage glow = ImageIO.read(ASSETS.resolve("textures\\item\\crimson_polearm_model_glowmask.png").toFile());

        List<Quad> spearQuads  = bonesToQuads(bones, 0.0, 0.0, diff, glow);
        List<Quad> midQuads    = bonesToQuads(bones, 0.62, -10.0, diff, glow);
        List<Quad> scytheQuads = bonesToQuads(bones, 1.0, 0.0, diff, glow);

        // Build 2-Row High-Res Blueprint & Dual-Form Stance Sheet!
        // Top Row (3 panels): Orthographic Spear (scale=0) | Mid Transform (0.16s easeOutBack) | Orthographic Scythe (scale=1)
        // Bottom Row (4 panels): Spear Form F5 Front | Spear Form F5 Back | Scythe Shoulder-Carry F5 Front | Scythe Shoulder-Carry F5 Back
        int W = 1740, headerH = 56, gap = 10, topH = 470, botH = 470;
        int H = headerH + topH + botH + gap * 3;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(10, 8, 14)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 72, 82)); g.setFont(new Font("SansSerif", Font.BOLD, 21));
        g.drawString("ARLECCHINO — CRIMSON MOON'S SEMBLANCE (`crimson_polearm`) BLUEPRINT & DUAL-FORM STANCES", 14, 27);
        g.setColor(new Color(210, 196, 214)); g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g.drawString("Single .geo.json (Y=0 Grip, Shaft Y:[-19..+22], Hinge [0,18,0])  |  `transform_to_scythe` 0.32s easeOutBack  |  AutoGlowingGeoLayer Crimson Energy", 14, 47);
        g.dispose();

        int tpw = (W - gap * 4) / 3;
        renderScenePanel(img, gap, headerH+gap, tpw, topH, spearQuads, 90, 0, 0.12, 4.0, 148.0, true,
                "1. DẠNG THƯƠNG (SPEAR FORM — Orthographic)", "scythe_hinge scale [0,0,0] | Cán Y:[-19..+22], Tay cầm Y=0", 0xD8B888, true);
        renderScenePanel(img, gap*2+tpw, headerH+gap, tpw, topH, midQuads, 86, 4, 0.12, 4.0, 148.0, true,
                "2. BIẾN HÌNH `transform_to_scythe` (t = 0.16s)", "Khớp bản lề [0,18,0] bung scale [0->1] (0.32s easeOutBack)", 0xFF8855, true);
        renderScenePanel(img, gap*3+tpw*2, headerH+gap, tpw, topH, scytheQuads, 90, 0, 0.12, 4.0, 148.0, true,
                "3. DẠNG LƯỠI HÁI (SCYTHE FORM — Orthographic)", "scythe_hinge scale [1,1,1] | scythe_frame + scythe_blade_glow", 0xFF3344, true);

        // Bottom Row: 2 Stances x (F5 Front + F5 Back)
        // Stance A: Dạng Thương (dựng chéo 25° bên phải, 1-DOF elbow!)
        List<Quad> spearStance = buildPlayerWithPolearm(spearQuads, -0.02, -8, 4, -10,
                -22, 6, 20, -48,
                -8, -4, -14, -22,
                new double[]{0.36, 0.90, -0.24}, new double[]{0.24, 0.14, 0.96}, 0.24, "ARLECCHINO_SPEAR_25");
        // Stance B: Dạng Lưỡi Hái (vắt chéo cao qua vai phải trong khoảng trống sau lưng, tách thoáng >= 3.5px khỏi đầu & lưng!)
        List<Quad> scytheStance = buildPlayerWithPolearm(scytheQuads, -0.03, -12, 4, -12,
                -38, 6, 36, -78,
                -10, 6, -18, -24,
                new double[]{-0.18, 0.56, 0.81}, new double[]{-0.58, -0.78, 0.22}, 0.14, "ARLECCHINO_SCYTHE_SHOULDER");

        int bpw = (W - gap * 5) / 4;
        int by0 = headerH + topH + gap * 2;
        renderScenePanel(img, gap, by0, bpw, botH, spearStance, -24, 14, 1.08, 4.65, 520.0, false,
                "DẠNG THƯƠNG (25°) — [F5 TRƯỚC]", "Dựng chéo 25° uy nghi bên phải (0 chạm đất)", 0xD8B888, false);
        renderScenePanel(img, gap*2+bpw, by0, bpw, botH, spearStance, 152, 14, 1.08, 4.65, 520.0, false,
                "DẠNG THƯƠNG (25°) — [F5 SAU]", "Cán & mũi thương tách thoáng bên sườn phải", 0xD8B888, false);
        renderScenePanel(img, gap*3+bpw*2, by0, bpw, botH, scytheStance, -24, 14, 1.18, 4.85, 520.0, false,
                "DẠNG LƯỠI HÁI — [F5 TRƯỚC]", "Vắt chéo cao qua vai phải, lưỡi trăng đỏ rực sau vai", 0xFF3344, false);
        renderScenePanel(img, gap*4+bpw*3, by0, bpw, botH, scytheStance, 152, 14, 1.18, 4.85, 520.0, false,
                "DẠNG LƯỠI HÁI — [F5 SAU]", "Khoảng trống sau lưng thoáng hoàn toàn (0 xuyên vai/đầu)", 0xFF3344, false);

        ImageIO.write(img, "png", OUT_PREVIEW.toFile());
        System.out.println("WROTE crimson_polearm assets + " + OUT_PREVIEW);
    }
}

package com.abyssalrpg.config;

import com.abyssalrpg.AbyssalRpgMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Cấu hình JSON cho Boss Rắn Hổ Mang Thần Thoại Jörmungandr v4 (`config/abyssalrpg_jormungandr.json`).
 * Giữ nguyên toàn bộ thông số chiến đấu & tương thích ngược config cũ, bổ sung thông số cho
 * bộ 5 Đòn Đánh Thường, 8 Kỹ Năng Đặc Biệt Anime (Fairy Tail 2D) & 3 Thế Đỡ Đòn/Phản Công.
 */
public final class JormungandrConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("abyssalrpg_jormungandr.json");

    private static JormungandrConfig INSTANCE = new JormungandrConfig();

    public int configVersion = 4;

    // --- Kích thước mô hình 2 nhánh v4 (`pivot_center` -> 5 đốt trên + 8 đốt thân dưới & tail_tip) ---
    public float scale = 1.0f;
    public float visualScaleMultiplier = 1.65f;     // Tổng cao cổ ~10.5 blocks, tổng dài ~34 blocks (2.5x tầm boss thần thoại)
    public float headScaleMultiplier = 1.00f;       // Cụm đầu v4 đã cân chuẩn sẵn trong .geo.json (hood +25%, đầu nâng -10°)
    public int segmentCountPhase1 = 13;             // 5 đốt nhánh trên + 8 đốt thân nhánh dưới = 13 đốt khớp trục sống
    public float segmentSpacing = 0.96f;
    public float segmentOverlapFactor = 1.34f;
    public float baseBodyDiameter = 2.28f;
    public float rearUpHeight = 5.20f;
    public float coilRadius = 4.8f;
    public float lengthFactorPhase2 = 1.15f;        // Phase 2 phình uy áp x1.15 kích thước tổng thể
    public float phase2ThicknessScale = 1.12f;
    public int proxyCount = 12;                     // 12 proxy hitbox dọc đầu (x1.5), cổ/thân (x1.0), đuôi (x0.75)
    public boolean jormungandrFancyEffects = true;

    // --- Chỉ số Phase 1 ---
    public double maxHealth = 1800.0;               // Phase 2 = 2520 HP
    public float defense = 30.0f;                   // Phase 2 = 42
    public float bossToughness = 0.0f;
    public float maxDamageReduction = 0.75f;
    public float minDamagePerHit = 0.5f;
    public double knockbackResistance = 1.0;
    public double baseMoveSpeed = 0.34;
    public double detectionRadius = 112.0;
    public double bossBarRadius = 120.0;

    // --- Hệ số sát thương bộ phận (Multipart) & Tiếp xúc thân ---
    public float headDamageMultiplier = 1.50f;
    public float bodyDamageMultiplier = 1.00f;
    public float tailDamageMultiplier = 0.75f;
    public float contactDamage = 5.0f;
    public int contactCooldownTicks = 24;

    // --- Phase 2 "Cuồng bạo" ---
    public double phase2TriggerHpRatio = 0.05;
    public double phase2StatMultiplier = 1.40;
    public double phase2TurnSpeedMultiplier = 1.25;
    public int phaseTransitionTicks = 110;
    public int minTelegraphTicks = 8;

    // --- Độc & Địa hình ---
    public int venomDurationTicks = 140;
    public int maxVenomPuddles = 12;
    public boolean terrainDamageEnabled = false;

    // --- III. Sát thương 5 Đòn Đánh Thường (Phase 1; Phase 2 nhân 1.4x) ---
    public float viperStrikeDamage = 22.0f;         // Hit 1: Độc Nha Phóng Kích (0-12b)
    public float hoodSweepDamage = 19.0f;           // Hit 2: Hắc Giác Hoành Tảo (0-10b, cung 150°)
    public float tailWhipDamage = 21.0f;            // Hit 3: Cự Vĩ Quất Roi (0-16b, cung 200°)
    public float tailSpearSlamDamage = 24.0f;       // Hit 4: Thiết Vĩ Giáng Đỉnh (8-18b, nứt đất)
    public float constrictorSpinDamage = 20.0f;     // Hit 5: Mãng Xà Cuộn Siết (r=12b, xoay 360°)

    // --- IV. Sát thương 8 Kỹ Năng Đặc Biệt (Phase 1; Phase 2 nhân 1.4x) ---
    public float venomRoarTickDamage = 9.0f;        // Skill 1: Hắc Độc Long Hống (35b UV-Scrolling beam)
    public float venomFirePatchTickDamage = 5.0f;   // Lửa độc tím/xanh trên cỏ
    public float fangBarrageDamage = 16.0f;         // Skill 2: Độc Nha Mưa Rơi (7 mũi nanh)
    public float subterraneanAmbushDamage = 24.0f;  // Skill 3: Địa Long Đột Kích
    public float coilingDeathDamage = 20.0f;        // Skill 4: Tử Vong Triền Nhiễu (r=14b)
    public float hoodGaleSlashDamage = 18.0f;       // Skill 5: Bạo Phong Bạnh Cổ (2 kiếm khí chữ X 30b)
    public float phantomMirageDamage = 17.0f;       // Skill 6: Huyễn Ảnh Phân Thân Xà (2 bóng ma + boss)
    public float gorgonGlareDamage = 15.0f;         // Skill 7: Áp Lực Thần Xà (nón 22b, hóa đá 2.0s)
    public float worldEaterDamage = 28.0f;          // Skill 8: Tận Thế Xà Thần (Tuyệt kỹ r=18b)

    // --- V. Thông số 3 Thế Đỡ Đòn & Phản Công ---
    public float hoodAegisReduction = 0.80f;        // Giảm 80% sát thương phía trước
    public float hoodAegisReflectRatio = 0.35f;     // Phản 35% sát thương bằng 3 gai độc
    public float fangDeflectChance = 0.35f;         // 35% Parry khi bị đánh liên tục đầu/cổ -> nối Hit 1 nhanh +50%
    public float shedSkinHpLossRatio = 0.15f;       // Mất > 15% HP trong 2.0s -> Lột Xác Thuấn Di 10b sau lưng

    // Giữ các trường cũ cho tương thích code cũ
    public float strikeBiteDamage = 22.0f;
    public float venomSpitDamage = 14.0f;
    public float venomPuddleTickDamage = 6.0f;
    public float tailSlamDamage = 22.0f;
    public float constrictDamage = 16.0f;
    public float hoodFlareDamage = 10.0f;
    public float burrowEruptionDamage = 22.0f;
    public float toxicNovaDamage = 16.0f;
    public float rapidStrikeDamage = 16.0f;
    public float venomRainDamage = 14.0f;
    public float ouroborosCenterStrikeDamage = 22.0f;
    public double constrictRadius = 14.0;
    public double ouroborosRadius = 14.0;
    public double ouroborosGapWidth = 6.5;
    public double ultimateHpThreshold = 0.35;
    public int ultimateCooldownTicks = 600;

    // --- Hồi máu ngoài giao tranh & Debug ---
    public double outOfCombatHealRadius = 128.0;
    public int outOfCombatHealDelayTicks = 600;
    public float outOfCombatHealPerSecond = 15.0f;
    public boolean debugLogs = false;

    public static JormungandrConfig get() {
        return INSTANCE;
    }

    public float getEffectiveVisualScale() {
        return this.scale * this.visualScaleMultiplier;
    }

    public float getEffectiveHeadScale() {
        return getEffectiveVisualScale() * this.headScaleMultiplier;
    }

    public float getScaledSegmentSpacing() {
        return this.segmentSpacing * getEffectiveVisualScale();
    }

    public float getScaledBaseBodyDiameter() {
        return this.baseBodyDiameter * getEffectiveVisualScale();
    }

    public float getScaledRearUpHeight() {
        return this.rearUpHeight * getEffectiveVisualScale();
    }

    public float getScaledCoilRadius() {
        return this.coilRadius * getEffectiveVisualScale();
    }

    public double getScaledConstrictRadius() {
        return 14.0;
    }

    public double getScaledOuroborosRadius() {
        return 14.0;
    }

    public double getScaledOuroborosGapWidth() {
        return Math.max(6.5, this.ouroborosGapWidth);
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                JsonElement el = JsonParser.parseReader(reader);
                if (el != null && el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    JormungandrConfig loaded = GSON.fromJson(obj, JormungandrConfig.class);
                    if (loaded != null) {
                        boolean migrated = false;
                        if (loaded.configVersion < 4) {
                            loaded.configVersion = 4;
                            loaded.visualScaleMultiplier = 1.65f;
                            loaded.headScaleMultiplier = 1.00f;
                            loaded.segmentCountPhase1 = 13;
                            loaded.lengthFactorPhase2 = 1.15f;
                            loaded.phase2ThicknessScale = 1.12f;
                            migrated = true;
                        }
                        loaded.sanitize();
                        INSTANCE = loaded;
                        if (migrated) save();
                        AbyssalRpgMod.LOGGER.info("Đã nạp cấu hình Jörmungandr v{} từ {}", loaded.configVersion, CONFIG_PATH);
                        return;
                    }
                }
            } catch (Exception e) {
                AbyssalRpgMod.LOGGER.warn("Lỗi đọc cấu hình Jörmungandr, dùng mặc định: {}", e.getMessage());
            }
        }
        INSTANCE = new JormungandrConfig();
        INSTANCE.sanitize();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(INSTANCE, writer);
            }
        } catch (IOException e) {
            AbyssalRpgMod.LOGGER.warn("Không thể lưu cấu hình Jörmungandr: {}", e.getMessage());
        }
    }

    private void sanitize() {
        this.scale = Math.max(0.5f, Math.min(2.5f, this.scale));
        this.visualScaleMultiplier = Math.max(0.8f, Math.min(2.6f, this.visualScaleMultiplier));
        this.headScaleMultiplier = Math.max(0.8f, Math.min(1.8f, this.headScaleMultiplier));
        this.segmentCountPhase1 = Math.max(8, Math.min(54, this.segmentCountPhase1));
        this.proxyCount = Math.max(6, Math.min(16, this.proxyCount));
        this.maxHealth = Math.max(400.0, this.maxHealth);
        this.defense = Math.max(0.0f, this.defense);
        this.maxDamageReduction = Math.max(0.10f, Math.min(0.90f, this.maxDamageReduction));
        this.minDamagePerHit = Math.max(0.1f, this.minDamagePerHit);
        this.hoodAegisReduction = Math.max(0.2f, Math.min(0.95f, this.hoodAegisReduction));
        this.hoodAegisReflectRatio = Math.max(0.05f, Math.min(0.80f, this.hoodAegisReflectRatio));
        this.fangDeflectChance = Math.max(0.0f, Math.min(0.75f, this.fangDeflectChance));
        this.shedSkinHpLossRatio = Math.max(0.05f, Math.min(0.50f, this.shedSkinHpLossRatio));
    }
}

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
 * Cấu hình JSON cho Boss Nightmare Knight v4 (lưu tại `config/abyssalrpg_nightmare_knight.json`).
 * Giữ nguyên toàn bộ thông số lõi Phase 1 (4000 HP, Defense 40, Scale 7.5f) và Phase 2 Cuồng Bạo
 * (<= 5% HP hồi đầy lên 7200 HP, Defense 72, x1.8 stat, Ultimate Eclipse < 45% HP), đồng thời bổ sung
 * thông số cân bằng cho Combo 6 Nhịp Đại Kiếm, 8 Kỹ Năng Đặc Biệt và 3 Thế Đỡ Đòn – Phản Công.
 */
public final class NightmareKnightConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("abyssalrpg_nightmare_knight.json");

    private static NightmareKnightConfig INSTANCE = new NightmareKnightConfig();

    public enum VfxQuality {
        MINIMAL(0.20f),
        LOW(0.45f),
        MEDIUM(0.85f);

        public final float presetMultiplier;
        VfxQuality(float presetMultiplier) {
            this.presetMultiplier = presetMultiplier;
        }
    }

    public int configVersion = 4;

    // --- Kích thước & Đồng bộ Animation ---
    public float scale = 7.5f;
    public float phase2AttackAnimSpeed = 1.20f;
    public boolean reducedVfxMode = true;
    public VfxQuality vfxQuality = VfxQuality.MINIMAL;
    public float particleMultiplier = 0.20f;
    public boolean footstepScreenShakeEnabled = true;

    // --- Chỉ số gốc Phase 1 (Phase 2 giữ nguyên x1.8 -> 7200 HP / 72 Def) ---
    public double maxHealth = 4000.0;
    public float defense = 40.0f;
    public float bossToughness = 0.0f;
    public float maxDamageReduction = 0.70f;
    public float minDamagePerHit = 0.5f;
    public double knockbackResistance = 1.0;
    public double baseMoveSpeed = 0.34;
    public double wingDashSpeedMultiplier = 1.75;
    public double stepHeight = 3.8;
    public double detectionRadius = 128.0;
    public double bossBarRadius = 140.0;
    public float soundRangeMultiplier = 2.5f;
    public float screenShakeRadiusMultiplier = 2.2f;

    // --- Địa hình & Hồi máu ngoài giao tranh ---
    public boolean terrainDamageEnabled = false;
    public double outOfCombatHealRadius = 128.0;
    public int outOfCombatHealDelayTicks = 600;
    public float outOfCombatHealPerSecond = 25.0f;

    // --- Phase 2 "Cuồng Bạo" (KHÔNG XÓA!) ---
    public double phase2TriggerHpRatio = 0.05;
    public double phase2StatMultiplier = 1.80;
    public double phase2TurnSpeedMultiplier = 1.30;
    public int phaseTransitionTicks = 120;
    public int minTelegraphTicks = 10;

    // --- Lãnh Địa Hắc Ám (Skill 7) ---
    public double darkDomainRadius = 18.0;
    public int darkDomainDurationTicks = 120;
    public int darkDomainBlindnessTicks = 40;

    // --- Sát thương 6 Nhịp Đánh Thường Đại Kiếm (Phase 1; Phase 2 tự nhân phase2StatMultiplier) ---
    public float wideSweepDamage = 28.0f;        // Hit 1: Hoành Tảo Ác Mộng (AABB 12x5x12)
    public float risingCleaveDamage = 26.0f;     // Hit 2: Nghịch Trảm Xé Gió (hất tung)
    public float execSlamDamage = 34.0f;         // Hit 3: Trọng Kiếm Giáng Đỉnh
    public float lungeThrustDamage = 32.0f;      // Hit 4: Xuyên Tâm Ác Quỷ
    public float wingWhirlwindDamage = 22.0f;    // Hit 5: Huyết Dực Toàn Phong (2 nhịp xoay 360°)
    public float doomCrossDamage = 22.0f;        // Hit 6: Tử Thần Thập Tự Trảm (2 nhát chữ X)

    // --- Sát thương 8 Kỹ Năng Đặc Biệt (Phase 1; Phase 2 tự nhân phase2StatMultiplier) ---
    public float crescentWaveDamage = 28.0f;     // Skill 1: Huyết Nguyệt Kiếm Khí (35b)
    public float crossBarrageDamage = 20.0f;     // Skill 2: Thập Tự Hủy Diệt (3 đợt 30b)
    public float swordRainDamage = 22.0f;        // Skill 3: Địa Ngục Kiếm Trận (7 đại kiếm)
    public float meteorSlamDamage = 36.0f;       // Skill 4: Ác Mộng Giáng Thế (r=15b + 6 đường chém)
    public float wingChargeDamage = 30.0f;       // Skill 5: Huyết Dực Xung Kích (22b)
    public float soulGraspDamage = 18.0f;        // Skill 6: Xiềng Xích Ác Mộng (kéo về nối Hit 3)
    public float darkDomainSlashDamage = 18.0f;  // Skill 7: Lãnh Địa Hắc Ám (vệt chém không gian ngẫu nhiên)
    public float eclipseDamage = 44.0f;          // Skill 8: Nhật Thực Ác Quỷ (Phase 2 < 45% HP, quét 22b!)

    // --- 3 Thế Đỡ Đòn & Phản Công ---
    public float wingAegisDamageReduction = 0.80f;  // Giảm 80% sát thương phía trước
    public float wingAegisReflectRatio = 0.40f;     // Phản 40% sát thương + đẩy lùi 6 blocks
    public float wingAegisKnockbackBlocks = 6.0f;
    public float parryChance = 0.24f;               // 24% gạt đòn cận chiến sau 3 hit liên tiếp -> nối Hit 4 (+50% tốc độ)
    public float parryCounterSpeedMult = 1.50f;
    public float shadowCounterBurstHpRatio = 0.15f; // Mất > 15% máu trong 2.0s -> dịch chuyển sau lưng 8b + Hit 1
    public int shadowCounterWindowTicks = 40;

    // --- Cooldown (ticks; Phase 2 tự chia cho phase2StatMultiplier ngoại trừ Eclipse & Guard/Parry) ---
    public int aerialVaultCooldown = 180;
    public int crescentWaveCooldown = 140;
    public int crossBarrageCooldown = 180;
    public int swordRainCooldown = 220;
    public int meteorSlamCooldown = 240;
    public int wingChargeCooldown = 170;
    public int soulGraspCooldown = 200;
    public int darkDomainCooldown = 340;
    public int wingAegisCooldown = 260;
    public int parryCooldown = 160;
    public int shadowCounterCooldown = 200;
    public double ultimateHpThreshold = 0.45;       // Tuyệt Kỹ Nhật Thực Ác Quỷ: Pha 2 < 45% HP!
    public int ultimateCooldownTicks = 600;         // 30s hồi chiêu Eclipse

    // --- Debug xoay & phòng thủ (/abyss nightmare debug) ---
    public boolean debugRotationLogs = false;

    public static NightmareKnightConfig get() {
        return INSTANCE;
    }

    public float getEffectiveParticleMultiplier() {
        VfxQuality q = this.vfxQuality != null ? this.vfxQuality : VfxQuality.MINIMAL;
        if (q == VfxQuality.MINIMAL) {
            return Math.max(0.0f, Math.min(0.35f, this.particleMultiplier));
        }
        return Math.max(this.particleMultiplier, q.presetMultiplier);
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                JsonElement el = JsonParser.parseReader(reader);
                if (el != null && el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    NightmareKnightConfig loaded = GSON.fromJson(obj, NightmareKnightConfig.class);
                    if (loaded != null) {
                        boolean migrated = false;
                        if (loaded.configVersion < 4) {
                            loaded.configVersion = 4;
                            loaded.baseMoveSpeed = 0.34;
                            loaded.wingDashSpeedMultiplier = 1.75;
                            loaded.ultimateHpThreshold = 0.45;
                            loaded.ultimateCooldownTicks = 600;
                            loaded.darkDomainRadius = 18.0;
                            loaded.darkDomainDurationTicks = 120;
                            loaded.darkDomainBlindnessTicks = 40;
                            migrated = true;
                        }
                        loaded.sanitize();
                        INSTANCE = loaded;
                        if (migrated) {
                            save();
                        }
                        AbyssalRpgMod.LOGGER.info("Đã nạp cấu hình Nightmare Knight v{} từ {}", loaded.configVersion, CONFIG_PATH);
                        return;
                    }
                }
            } catch (Exception e) {
                AbyssalRpgMod.LOGGER.warn("Lỗi đọc cấu hình Nightmare Knight, dùng giá trị mặc định: {}", e.getMessage());
            }
        }
        INSTANCE = new NightmareKnightConfig();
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
            AbyssalRpgMod.LOGGER.warn("Không thể lưu cấu hình Nightmare Knight: {}", e.getMessage());
        }
    }

    private void sanitize() {
        this.scale = Math.max(2.0f, Math.min(16.0f, this.scale));
        this.phase2AttackAnimSpeed = Math.max(1.0f, Math.min(1.40f, this.phase2AttackAnimSpeed));
        if (this.vfxQuality == null) {
            this.vfxQuality = VfxQuality.MINIMAL;
        }
        this.particleMultiplier = Math.max(0.0f, Math.min(1.0f, this.particleMultiplier));
        this.maxHealth = Math.max(500.0, Math.min(100000.0, this.maxHealth));
        this.defense = Math.max(0.0f, Math.min(500.0f, this.defense));
        this.bossToughness = Math.max(0.0f, Math.min(100.0f, this.bossToughness));
        this.maxDamageReduction = Math.max(0.10f, Math.min(0.90f, this.maxDamageReduction));
        this.minDamagePerHit = Math.max(0.1f, Math.min(10.0f, this.minDamagePerHit));
        this.knockbackResistance = Math.max(0.0, Math.min(1.0, this.knockbackResistance));
        this.baseMoveSpeed = Math.max(0.18, Math.min(0.70, this.baseMoveSpeed));
        this.wingDashSpeedMultiplier = Math.max(1.1, Math.min(2.6, this.wingDashSpeedMultiplier));
        this.stepHeight = Math.max(1.0, Math.min(6.0, this.stepHeight));
        this.detectionRadius = Math.max(48.0, Math.min(256.0, this.detectionRadius));
        this.bossBarRadius = Math.max(64.0, Math.min(256.0, this.bossBarRadius));
        this.soundRangeMultiplier = Math.max(1.0f, Math.min(5.0f, this.soundRangeMultiplier));
        this.screenShakeRadiusMultiplier = Math.max(1.0f, Math.min(4.0f, this.screenShakeRadiusMultiplier));
        this.outOfCombatHealRadius = Math.max(32.0, Math.min(256.0, this.outOfCombatHealRadius));
        this.outOfCombatHealDelayTicks = Math.max(100, Math.min(6000, this.outOfCombatHealDelayTicks));
        this.outOfCombatHealPerSecond = Math.max(0.0f, Math.min(200.0f, this.outOfCombatHealPerSecond));
        this.phase2TriggerHpRatio = Math.max(0.005, Math.min(0.25, this.phase2TriggerHpRatio));
        this.phase2StatMultiplier = Math.max(1.0, Math.min(3.0, this.phase2StatMultiplier));
        this.phase2TurnSpeedMultiplier = Math.max(1.0, Math.min(2.0, this.phase2TurnSpeedMultiplier));
        this.phaseTransitionTicks = Math.max(100, Math.min(140, this.phaseTransitionTicks));
        this.minTelegraphTicks = Math.max(8, Math.min(40, this.minTelegraphTicks));
        this.darkDomainRadius = Math.max(10.0, Math.min(36.0, this.darkDomainRadius));
        this.darkDomainDurationTicks = Math.max(40, Math.min(400, this.darkDomainDurationTicks));
        this.darkDomainBlindnessTicks = Math.max(20, Math.min(120, this.darkDomainBlindnessTicks));
        this.wingAegisDamageReduction = Math.max(0.20f, Math.min(0.95f, this.wingAegisDamageReduction));
        this.wingAegisReflectRatio = Math.max(0.05f, Math.min(1.00f, this.wingAegisReflectRatio));
        this.parryChance = Math.max(0.0f, Math.min(0.85f, this.parryChance));
        this.parryCounterSpeedMult = Math.max(1.1f, Math.min(2.0f, this.parryCounterSpeedMult));
        this.shadowCounterBurstHpRatio = Math.max(0.05f, Math.min(0.40f, this.shadowCounterBurstHpRatio));
        this.shadowCounterWindowTicks = Math.max(20, Math.min(100, this.shadowCounterWindowTicks));
        this.ultimateHpThreshold = Math.max(0.10, Math.min(0.75, this.ultimateHpThreshold));
        this.ultimateCooldownTicks = Math.max(200, Math.min(3600, this.ultimateCooldownTicks));
    }
}

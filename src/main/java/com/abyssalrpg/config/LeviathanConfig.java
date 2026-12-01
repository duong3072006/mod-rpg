package com.abyssalrpg.config;

import com.abyssalrpg.AbyssalRpgMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Cấu hình JSON cho Boss Leviathan v3 (lưu tại config/abyssalrpg_leviathan.json).
 * Hỗ trợ đầy đủ:
 * - Combo 5 nhịp cận chiến (tầm 2.5x, giãn nhịp 3.0s)
 * - 8 Kỹ năng đặc biệt kiểu Fairy Tail 2D (giãn nhịp 8.0s)
 * - 3 Thế đỡ đòn & phản công (Giáp Vảy Áp Suất, Vây Đao Gạt Kiếm, Sóng Ngầm Thoát Thân)
 * - Nội tại Thủy Quái trong nước / trời mưa (+30% tốc độ, -20% hồi chiêu kỹ năng hệ Thủy)
 */
public final class LeviathanConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("abyssalrpg_leviathan.json");

    private static final int CURRENT_CONFIG_VERSION = 4;
    private static LeviathanConfig INSTANCE = createDefault();

    public enum VfxQuality {
        OFF(0.0f),
        MINIMAL(0.35f),
        NORMAL(1.0f);

        private final float scale;

        VfxQuality(float scale) {
            this.scale = scale;
        }

        public float scale() {
            return scale;
        }
    }

    public int configVersion = 0;

    // --- Kích thước & chất lượng hình ảnh ---
    public float scale = 2.5f;
    public float visualScaleMultiplier = 1.10f;
    public float phase2AttackAnimSpeed = 1.15f;
    public VfxQuality vfxQuality = VfxQuality.NORMAL;
    public float particleMultiplier = 0.25f;

    // --- Chỉ số cơ bản Phase 1 (giữ chuẩn kiểm định Phase 1: 1500 HP, Armor 20, Toughness 8) ---
    public double maxHealth = 1500.0;
    public double armor = 20.0;
    public double armorToughness = 8.0;
    public double knockbackResistance = 1.0;
    public double baseMoveSpeed = 0.36;
    public double stepHeight = 2.5;
    public double detectionRadius = 96.0;
    public double bossBarRadius = 104.0;
    public int maxActiveMinions = 6;

    // --- Nội tại nước / trời mưa ---
    public double waterSpeedBonus = 0.30;          // +30% tốc độ khi isInWater() || isInWaterOrRain()
    public double waterCooldownReduction = 0.20;   // -20% hồi chiêu kỹ năng hệ Thủy

    // --- Phase 2 Cuồng Bạo (<= 5% HP hoặc đòn chí mạng -> bất tử 4.5s, hồi đầy 2250 HP, x1.5 stat) ---
    public double phase2TriggerHpRatio = 0.05;
    public double phase2StatMultiplier = 1.50;
    public double phase2TurnSpeedMultiplier = 1.25;
    public int phaseTransitionTicks = 90;
    public int minTelegraphTicks = 8;

    // --- Sát thương Combo 5 Nhịp Cận Chiến (Phase 1, Phase 2 tự x1.5) ---
    public float meleeDamage = 15.0f;              // Base attribute ATTACK_DAMAGE
    public float lungeBiteDamage = 22.0f;          // Hit 1: Thủy Quái Phệ
    public float hydroFinSlashDamage = 20.0f;      // Hit 2: Hoành Tảo Vây Đao
    public float spiralBarrelRollDamage = 26.0f;   // Hit 3: Toàn Phong Ngư Lôi
    public float tidalTailWhipDamage = 28.0f;      // Hit 4: Cự Vĩ Quét Sóng
    public float abyssalBodySlamDamage = 30.0f;    // Hit 5: Hải Vương Trấn Áp
    public float tailSlamDamage = 30.0f;           // Alias tương thích /leviathan test

    // --- Sát thương 8 Kỹ Năng Đặc Biệt (Phase 1, Phase 2 tự x1.5) ---
    public float hydroThermalRoarTickDamage = 13.0f;   // Skill 1: Thủy Long Hống (38b UV-Scrolling beam)
    public float pressureDomainSpikeDamage = 24.0f;    // Skill 2: Thủy Ngục Áp Suất (Slowness IV + gai)
    public float hydroMagmaSpearDamage = 18.0f;        // Skill 3: Mưa Ngư Lôi Thủy Nhiệt (7 lao + vệt sôi)
    public float tsunamiSurgeDamage = 24.0f;           // Skill 4: Đại Hồng Thủy Xung Kích (3 sóng 32b)
    public float maelstromVortexTickDamage = 9.0f;     // Skill 5: Vòng Xoáy Biển Sâu (hút)
    public float maelstromLethalBiteDamage = 32.0f;    // Skill 5: Cú cắn xuyên tâm chí mạng
    public float sonicPulseDamage = 20.0f;             // Skill 6: Pháo Đài Gầm Thét (24b, phá đạn, stun 1.2s)
    public float roarShockwaveDamage = 20.0f;          // Alias tương thích Phase 2 burst
    public float submergedAmbushDamage = 32.0f;        // Skill 7: Thủy Lôi Độn Thổ (-85° eruption bite)
    public float cataclysmPillarDamage = 38.0f;        // Skill 8: Thịnh Nộ Của Biển Cả (cột 10b + 6 chém)

    // --- Hồi chiêu 8 Kỹ Năng Đặc Biệt (ticks, Phase 2 chia 1.5; dưới nước/mưa giảm thêm 20%) ---
    public int hydroThermalRoarCooldown = 220;
    public int pressureDomainCooldown = 260;
    public int hydroMagmaBarrageCooldown = 240;
    public int tsunamiSurgeCooldown = 220;
    public int maelstromVortexCooldown = 280;
    public int sonicPulseCooldown = 220;
    public int submergedAmbushCooldown = 300;
    public int cataclysmCooldown = 600;

    // --- 3 Thế Đỡ Đòn & Phản Công ---
    public int scaleAegisCooldown = 260;
    public int hydroFinParryCooldown = 140;
    public int riptideSlipCooldown = 220;
    public float scaleAegisDamageReduction = 0.80f;    // Giảm 80% sát thương nhận vào
    public float scaleAegisReflectRatio = 0.40f;       // Phản 40% sát thương bằng 3 gai nước sôi
    public float hydroFinParryChance = 0.35f;          // 35% khi bị đánh liên tục ở tầm gần
    public float riptideSlipHpThreshold = 0.15f;       // Mất >15% HP trong 2.0s

    public boolean debugRotationLogs = false;

    private static LeviathanConfig createDefault() {
        LeviathanConfig cfg = new LeviathanConfig();
        cfg.configVersion = CURRENT_CONFIG_VERSION;
        return cfg;
    }

    public static LeviathanConfig get() {
        return INSTANCE;
    }

    public float getEffectiveParticleMultiplier() {
        VfxQuality q = this.vfxQuality != null ? this.vfxQuality : VfxQuality.NORMAL;
        return Math.max(0.0f, Math.min(2.0f, this.particleMultiplier * q.scale()));
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                LeviathanConfig loaded = GSON.fromJson(reader, LeviathanConfig.class);
                if (loaded != null) {
                    if (loaded.configVersion < CURRENT_CONFIG_VERSION) {
                        LeviathanConfig fresh = createDefault();
                        if (loaded.configVersion >= 2) {
                            fresh.maxHealth = loaded.maxHealth;
                            fresh.armor = loaded.armor;
                            fresh.armorToughness = loaded.armorToughness;
                            fresh.scale = loaded.scale;
                            if (loaded.visualScaleMultiplier > 0.0f) {
                                fresh.visualScaleMultiplier = loaded.visualScaleMultiplier;
                            }
                            fresh.debugRotationLogs = loaded.debugRotationLogs;
                        }
                        fresh.sanitize();
                        INSTANCE = fresh;
                        save();
                        AbyssalRpgMod.LOGGER.info("Đã nâng cấp cấu hình Leviathan lên v4 (5-Hit Combo + 8 Skills + 3 Guards & Counters).");
                        return;
                    }
                    loaded.sanitize();
                    INSTANCE = loaded;
                    AbyssalRpgMod.LOGGER.info("Đã nạp cấu hình Leviathan v4 từ {}", CONFIG_PATH);
                    return;
                }
            } catch (Exception e) {
                AbyssalRpgMod.LOGGER.warn("Lỗi đọc cấu hình Leviathan, dùng giá trị mặc định: {}", e.getMessage());
            }
        }
        INSTANCE = createDefault();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(INSTANCE, writer);
            }
        } catch (IOException e) {
            AbyssalRpgMod.LOGGER.warn("Không thể lưu cấu hình Leviathan: {}", e.getMessage());
        }
    }

    private void sanitize() {
        this.scale = Math.max(0.5f, Math.min(6.0f, this.scale));
        this.visualScaleMultiplier = Math.max(0.75f, Math.min(1.60f, this.visualScaleMultiplier));
        this.phase2AttackAnimSpeed = Math.max(1.00f, Math.min(1.35f, this.phase2AttackAnimSpeed));
        if (this.vfxQuality == null) this.vfxQuality = VfxQuality.NORMAL;
        this.particleMultiplier = Math.max(0.0f, Math.min(2.0f, this.particleMultiplier));
        this.maxHealth = Math.max(200.0, Math.min(50000.0, this.maxHealth));
        this.armor = Math.max(0.0, Math.min(30.0, this.armor));
        this.armorToughness = Math.max(0.0, Math.min(20.0, this.armorToughness));
        this.knockbackResistance = Math.max(0.0, Math.min(1.0, this.knockbackResistance));
        this.stepHeight = Math.max(0.6, Math.min(6.0, this.stepHeight));
        this.detectionRadius = Math.max(32.0, Math.min(192.0, this.detectionRadius));
        this.bossBarRadius = Math.max(64.0, Math.min(256.0, this.bossBarRadius));
        this.waterSpeedBonus = Math.max(0.0, Math.min(1.0, this.waterSpeedBonus));
        this.waterCooldownReduction = Math.max(0.0, Math.min(0.60, this.waterCooldownReduction));
        this.phase2TriggerHpRatio = Math.max(0.005, Math.min(0.25, this.phase2TriggerHpRatio));
        this.phase2StatMultiplier = Math.max(1.0, Math.min(3.0, this.phase2StatMultiplier));
        this.phase2TurnSpeedMultiplier = Math.max(1.0, Math.min(2.0, this.phase2TurnSpeedMultiplier));
        this.phaseTransitionTicks = Math.max(40, Math.min(200, this.phaseTransitionTicks));
        this.minTelegraphTicks = Math.max(8, Math.min(40, this.minTelegraphTicks));
        this.scaleAegisDamageReduction = Math.max(0.10f, Math.min(0.95f, this.scaleAegisDamageReduction));
        this.scaleAegisReflectRatio = Math.max(0.05f, Math.min(1.0f, this.scaleAegisReflectRatio));
        this.hydroFinParryChance = Math.max(0.0f, Math.min(0.85f, this.hydroFinParryChance));
        this.riptideSlipHpThreshold = Math.max(0.05f, Math.min(0.50f, this.riptideSlipHpThreshold));
    }
}

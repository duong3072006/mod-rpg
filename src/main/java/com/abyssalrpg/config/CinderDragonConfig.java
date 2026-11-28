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
 * Cấu hình hoàn chỉnh cho Boss Cinder Dragon (Tầm kích hoạt & Hitbox 2.5x + Fairy Tail 2D VFX + Phase 2 Vô Form):
 * - 6 Đòn Đánh Thường cận chiến (tầm 10 – 18 blocks, chỉ vệt chém sắc nét không khói).
 * - 4 Kỹ Năng Đặc Biệt anime với vòng phép thuật 2D kiểu Fairy Tail (tầm 18 – 40 blocks).
 * - 3 Cơ Chế Đỡ Đòn & Phản Công rõ ràng (Thiết Dực Bích chặn 80% + phản đạn, Hắc Giác Gạt Kiếm, Bạo Phong Bật Nhảy).
 * - Phase 2 "Hỏa Long Vô Form" (cận tử <= 5% HP -> biến hình 5.5s, 4590 HP, Def 34, Damage/Speed ×1.7, +4 chiêu Phase 2).
 */
public final class CinderDragonConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("abyssalrpg_cinder_dragon.json");

    private static CinderDragonConfig INSTANCE = new CinderDragonConfig();

    public enum VfxQuality {
        MINIMAL(0.35f),
        LOW(0.60f),
        MEDIUM(1.00f);

        public final float presetMultiplier;

        VfxQuality(float presetMultiplier) {
            this.presetMultiplier = presetMultiplier;
        }
    }

    public int configVersion = 9;

    // --- Kích thước & VFX ---
    public float scale = 5.35f;
    public float visualScaleMultiplier = 1.0f;
    public float phase2AttackAnimSpeed = 1.20f;
    public VfxQuality vfxQuality = VfxQuality.LOW;
    public float particleMultiplier = 0.45f;
    public boolean enableFootstepShake = true;
    public boolean enableDebugCommands = false;
    public boolean debugLogs = false;

    // --- Chỉ số Phase 1 ---
    public double maxHealth = 2700.0;              // Phase 2 = 2700 * 1.7 = 4590 HP
    public float defense = 20.0f;                  // Phase 2 = 20 * 1.7 = 34 (qua BossDefenseHolder)
    public float bossToughness = 0.0f;
    public float maxDamageReduction = 0.70f;
    public float minDamagePerHit = 0.5f;
    public double knockbackResistance = 1.0;
    public double baseMoveSpeed = 0.31;
    public double baseFlySpeed = 0.62;
    public double stepHeight = 2.4;
    public double detectionRadius = 112.0;
    public double bossBarRadius = 140.0;
    public float screenShakeRadiusMultiplier = 1.8f;
    public boolean terrainDamageEnabled = false;
    public double outOfCombatHealRadius = 140.0;
    public int outOfCombatHealDelayTicks = 600;
    public float outOfCombatHealPerSecond = 20.0f;

    // --- Phase 2 "Hỏa Long Vô Form" (hệ số mặc định ×1.7, xoay ×1.25) ---
    public double phase2TriggerHpRatio = 0.05;     // <= 5% maxHP hoặc đòn chí mạng
    public double phase2HealthMultiplier = 1.70;   // 2700 -> 4590 HP
    public double phase2DefenseMultiplier = 1.70;  // 20 -> 34
    public double phase2DamageMultiplier = 1.70;
    public double phase2SpeedMultiplier = 1.70;
    public double phase2CooldownDivisor = 1.70;
    public double phase2TurnSpeedMultiplier = 1.25;
    public int phaseTransitionTicks = 110;         // 5.5s bất tử biến hình
    public int minTelegraphTicks = 10;

    // --- II. 6 Đòn Đánh Thường (Tầm 2.5x: 10–18 blocks; Phase 2 tự nhân phase2DamageMultiplier) ---
    public float crimsonClawDamage = 22.0f;        // 1. Trảo Huyết Trảm (quạt 130° r=11b)
    public float twinClawCrossDamage = 18.0f;      // 2. Liên Hoàn Song Trảo (2 nhịp chữ X r=11b)
    public float predatorBiteDamage = 30.0f;       // 3. Long Hàm Xé Xác (hộp 6x5x12)
    public float crescentTailDamage = 26.0f;       // 4. Quét Đuôi Bán Nguyệt (cung 200° r=16b)
    public float meteorTailSlamDamage = 31.0f;     // 5. Thiết Vĩ Giáng Thiên (tròn r=7b)
    public float skywardHornTossDamage = 24.0f;    // 6. Toái Giác Hất Tung (hộp 7x6x10, hất 8b)

    // --- III. 4 Kỹ Năng Đặc Biệt (Vòng Phép Fairy Tail 2D & Tầm 2.5x: 18–40 blocks) ---
    public float crimsonRoarTickDamage = 9.0f;     // 1. Hỏa Long Hống (chùm tia 40b x 6b, mỗi 3t)
    public float abyssalGravityDamage = 32.0f;     // 2. Trọng Lực Diệt Long (ma pháp trận 2D r=18b)
    public float eternalStarfallSpearDamage = 22.0f;// 3. Diệt Long Tinh Quang Trận (7 lao từ 7 vòng phép, vùng 22b)
    public float crimsonBlitzDamage = 30.0f;       // 4. Huyết Dực Xung Kích (lướt 32b, rộng 14b)

    // --- 4 Chiêu Độc Quyền Phase 2 "Hỏa Long Vô Form" ---
    public float firePatchTickDamage = 5.0f;
    public float skyfallInfernoTickDamage = 9.0f;
    public float skyfallLandingDamage = 24.0f;
    public float scorchedBeamTickDamage = 12.0f;
    public float cataclysmDiveDamage = 31.0f;
    public float cataclysmWaveDamage = 20.0f;
    public float ashenSupernovaDamage = 31.0f;
    public float ashenEmberDropDamage = 20.0f;

    // --- Khoảng cách nhịp giữa các chiêu chuẩn Fel (giây -> ticks: 20 ticks = 1s) ---
    public int specialSkillIntervalTicks = 160;    // Đúng 8.0s (160t) giữa các skill đặc biệt / phép & lửa
    public int meleeAttackIntervalTicks = 60;      // Đúng 3.0s (60t) giữa các đòn đánh vật lý thường

    // --- Cooldown (ticks; Phase 2 chia phase2CooldownDivisor) ---
    public int crimsonClawCooldown = 36;
    public int twinClawCrossCooldown = 44;
    public int predatorBiteCooldown = 48;
    public int crescentTailCooldown = 50;
    public int meteorTailSlamCooldown = 56;
    public int skywardHornTossCooldown = 50;

    public int crimsonRoarCooldown = 140;
    public int abyssalGravityCooldown = 145;
    public int eternalStarfallCooldown = 165;
    public int crimsonBlitzCooldown = 155;

    // Cooldown 4 chiêu độc quyền Phase 2
    public int skyfallInfernoCooldown = 260;
    public int scorchedBeamCooldown = 220;
    public int cataclysmDiveCooldown = 240;
    public double ultimateHpThreshold = 0.45;      // Kích hoạt Tuyệt Kỹ Ashen Supernova khi HP Phase 2 <= 45%
    public int ultimateCooldownTicks = 600;        // Hồi 30s để người chơi chắc chắn thấy Tuyệt Kỹ trong trận Phase 2

    // --- IV. Hệ Thống 3 Kiểu Đỡ Đòn & Phản Công ---
    public int aegisWingDurationTicks = 36;        // 1.80s giữ Thiết Dực Bích
    public float aegisWingDotThreshold = 0.25f;
    public float aegisWingDamageMultiplier = 0.20f;// Chặn 80% sát thương cận chiến & phản ngược mọi đạn/kiếm khí!
    public int aegisWingCooldown = 110;

    public int parryRequiredMeleeHits = 3;         // 3 hit cận chiến liên tục trong 1.5s
    public int parryWindowTicks = 30;              // 1.5s
    public float parryChance = 0.30f;              // 30% gạt đòn bằng sừng
    public float parryCounterSpeedMultiplier = 1.40f;// Nối thẳng Long Hàm Xé Xác nhanh hơn 1.4x
    public int parryPlayerStaggerTicks = 12;       // Làm khựng đòn người chơi 0.6s (12t)
    public int parryInternalCooldown = 45;

    public float repulseHpLossThreshold = 0.15f;   // Mất > 15% máu trong 2.0s
    public int repulseWindowTicks = 40;            // 2.0s (40t)
    public int repulseCooldown = 150;

    public static CinderDragonConfig get() {
        return INSTANCE;
    }

    public float getEffectiveScale() {
        return this.scale * this.visualScaleMultiplier;
    }

    public float getEffectiveParticleMultiplier() {
        VfxQuality q = this.vfxQuality != null ? this.vfxQuality : VfxQuality.LOW;
        if (q == VfxQuality.MINIMAL) {
            return Math.max(0.0f, Math.min(0.45f, this.particleMultiplier));
        }
        return Math.max(this.particleMultiplier, q.presetMultiplier);
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                JsonElement el = JsonParser.parseReader(reader);
                if (el != null && el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    CinderDragonConfig loaded = GSON.fromJson(obj, CinderDragonConfig.class);
                    if (loaded != null) {
                        boolean migrated = loaded.configVersion < 10;
                        loaded.configVersion = 10;
                        if (migrated) {
                            loaded.specialSkillIntervalTicks = 160;
                            loaded.meleeAttackIntervalTicks = 60;
                            loaded.ultimateHpThreshold = 0.45;
                            loaded.ultimateCooldownTicks = 600;
                        }
                        loaded.sanitize();
                        INSTANCE = loaded;
                        if (migrated) {
                            save();
                        }
                        AbyssalRpgMod.LOGGER.info("Đã nạp cấu hình Cinder Dragon v{} từ {}", loaded.configVersion, CONFIG_PATH);
                        return;
                    }
                }
            } catch (Exception e) {
                AbyssalRpgMod.LOGGER.warn("Lỗi đọc cấu hình Cinder Dragon, dùng mặc định: {}", e.getMessage());
            }
        }
        INSTANCE = new CinderDragonConfig();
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
            AbyssalRpgMod.LOGGER.warn("Không thể lưu cấu hình Cinder Dragon: {}", e.getMessage());
        }
    }

    private void sanitize() {
        this.scale = Math.max(1.5f, Math.min(12.0f, this.scale));
        this.visualScaleMultiplier = Math.max(0.5f, Math.min(2.0f, this.visualScaleMultiplier));
        this.phase2AttackAnimSpeed = Math.max(1.0f, Math.min(1.35f, this.phase2AttackAnimSpeed));
        if (this.vfxQuality == null) this.vfxQuality = VfxQuality.LOW;
        this.particleMultiplier = Math.max(0.0f, Math.min(1.0f, this.particleMultiplier));
        this.maxHealth = Math.max(400.0, Math.min(100000.0, this.maxHealth));
        this.defense = Math.max(0.0f, Math.min(500.0f, this.defense));
        this.bossToughness = Math.max(0.0f, Math.min(100.0f, this.bossToughness));
        this.maxDamageReduction = Math.max(0.10f, Math.min(0.90f, this.maxDamageReduction));
        this.minDamagePerHit = Math.max(0.1f, Math.min(10.0f, this.minDamagePerHit));
        this.knockbackResistance = Math.max(0.0, Math.min(1.0, this.knockbackResistance));
        this.baseMoveSpeed = Math.max(0.15, Math.min(0.75, this.baseMoveSpeed));
        this.baseFlySpeed = Math.max(0.25, Math.min(1.20, this.baseFlySpeed));
        this.stepHeight = Math.max(1.0, Math.min(6.0, this.stepHeight));
        this.detectionRadius = Math.max(48.0, Math.min(256.0, this.detectionRadius));
        this.bossBarRadius = Math.max(64.0, Math.min(256.0, this.bossBarRadius));
        this.phase2TriggerHpRatio = Math.max(0.005, Math.min(0.25, this.phase2TriggerHpRatio));
        this.phase2HealthMultiplier = Math.max(1.0, Math.min(3.0, this.phase2HealthMultiplier));
        this.phase2DefenseMultiplier = Math.max(1.0, Math.min(3.0, this.phase2DefenseMultiplier));
        this.phase2DamageMultiplier = Math.max(1.0, Math.min(3.0, this.phase2DamageMultiplier));
        this.phase2SpeedMultiplier = Math.max(1.0, Math.min(2.5, this.phase2SpeedMultiplier));
        this.phase2CooldownDivisor = Math.max(1.0, Math.min(3.0, this.phase2CooldownDivisor));
        this.phase2TurnSpeedMultiplier = Math.max(1.0, Math.min(2.0, this.phase2TurnSpeedMultiplier));
        this.phaseTransitionTicks = Math.max(100, Math.min(140, this.phaseTransitionTicks));
        this.minTelegraphTicks = Math.max(10, Math.min(40, this.minTelegraphTicks));
        this.ultimateHpThreshold = Math.max(0.05, Math.min(0.75, this.ultimateHpThreshold));
        this.ultimateCooldownTicks = Math.max(300, Math.min(3600, this.ultimateCooldownTicks));
        this.specialSkillIntervalTicks = Math.max(40, Math.min(400, this.specialSkillIntervalTicks));
        this.meleeAttackIntervalTicks = Math.max(10, Math.min(200, this.meleeAttackIntervalTicks));
        this.aegisWingDamageMultiplier = Math.max(0.05f, Math.min(0.50f, this.aegisWingDamageMultiplier));
        this.parryChance = Math.max(0.0f, Math.min(0.85f, this.parryChance));
        this.parryCounterSpeedMultiplier = Math.max(1.0f, Math.min(2.0f, this.parryCounterSpeedMultiplier));
        this.repulseHpLossThreshold = Math.max(0.05f, Math.min(0.50f, this.repulseHpLossThreshold));
    }
}

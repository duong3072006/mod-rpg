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
 * Cấu hình JSON cho Boss Cerberus v7 (lưu tại config/abyssalrpg_cerberus.json):
 * - Pha 1 (`TRIPLE`, 3 đầu): Combo 6 Nhịp, 7 Kỹ Năng Hỏa Ngục (vòng phép Fairy Tail + Smart Target 3 đầu),
 *   3 Thế Đỡ Đòn & Phản Công, và **Cuồng Nộ Tam Thủ (Overdrive)** kích hoạt ở `< 40% HP` (+30% tốc độ & kiếm khí lửa 12b).
 * - Pha 2 (`ALPHA_HEAD`, `FIRE_HEAD`, `SHADOW_HEAD` — kích hoạt tại `<= 5% HP` hoặc đòn chí mạng):
 *   Chặn chết -> 5.0s bất tử nổ thành 3 quả cầu lửa bay tam giác -> tách thành **3 cá thể 1 đầu cuồng bạo**
 *   dùng chung 1 BossBar (`CerberusGroupManager`), Attack Token, chia chế độ máu `SPLIT_EQUAL` / `FULL_EACH` / `SHARED_POOL`!
 */
public final class CerberusConfig {
    public enum SplitHealthMode {
        /** Mặc định: chia đều tổng máu Phase 2 (maxHealth * 1.5 / 3 mỗi cá thể). */
        SPLIT_EQUAL,
        /** Rất khó: mỗi cá thể có đủ tổng máu Phase 2 riêng. */
        FULL_EACH,
        /** Một quỹ máu chung duy nhất: sát thương vào con nào trừ chung vào quỹ, cạn cả 3 cùng chết. */
        SHARED_POOL
    }

    public enum VfxQuality {
        OFF,
        MINIMAL,
        NORMAL,
        HIGH
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("abyssalrpg_cerberus.json");

    private static CerberusConfig INSTANCE = new CerberusConfig();

    /** Phiên bản schema config v7: khôi phục đầy đủ Phase 2 phân thân 3 cá thể + giữ nguyên tốc độ x1.3 & Overdrive <40%. */
    public int configVersion = 7;

    // --- Kích thước & Model ---
    public float scale = 1.49f;
    public float visualScaleMultiplier = 1.10f;
    public float splitScaleFactor = 0.75f;
    public boolean useSeparateSingleGeo = true;

    // --- Hiệu ứng nâng cao & HUD ---
    public boolean cerberusFancyEffects = true;
    public VfxQuality vfxQuality = VfxQuality.MINIMAL;
    public float particleMultiplier = 0.25f;
    public boolean footstepShakeEnabled = true;
    public float footstepShakeIntensity = 0.18f;
    public boolean cerberusCustomBossBarFrame = false;

    // --- Chỉ số cơ bản Pha 1 (3 đầu) ---
    public double maxHealth = 2200.0;
    public double armor = 20.0;
    public double armorToughness = 8.0;
    public double knockbackResistance = 1.0;
    public double baseMoveSpeed = 0.455;                 // Đã tăng x1.3 (0.35 -> 0.455)!
    public double stepHeight = 2.5;
    public double detectionRadius = 96.0;
    public double bossBarRadius = 104.0;

    // --- Cuồng Nộ Tam Thủ (Overdrive ở < 40% HP Pha 1) ---
    public double overdriveTriggerHpRatio = 0.40;        // < 40% HP bật Overdrive
    public double overdriveMoveSpeedBonus = 0.30;        // +30% tốc độ di chuyển
    public float overdriveAttackSpeedMultiplier = 1.30f; // +30% tốc độ đánh & animation

    // --- Phase 2: Phân Thân Tam Thủ (tách 3 cá thể 1 đầu tại <= 5% HP hoặc đòn chí mạng!) ---
    public double phase2TriggerHpRatio = 0.05;           // <= 5% HP hoặc đòn chí mạng -> tách 3 cá thể!
    public double phase2StatMultiplier = 1.50;           // Phase 2: Máu tổng x1.5, Giáp x1.5 (<=30), ST x1.5, Tốc độ +30%
    public double phase2TurnSpeedMultiplier = 1.30;
    public int phaseTransitionTicks = 100;               // 5.0s (100t) bất tử nổ 3 cầu lửa bay tam giác & đáp đất
    public int minTelegraphTicks = 8;
    public SplitHealthMode splitHealthMode = SplitHealthMode.SPLIT_EQUAL;
    public int maxSimultaneousHeavyAttackers = 1;        // Attack token: tối đa 1 cá thể tung chiêu nặng cùng lúc
    public int maxActiveHellhounds = 6;
    public float splitLandingDamage = 6.0f;              // Sát thương nổ khi 3 cầu lửa chạm đất
    public boolean lootOnlyOnFinalMemberDeath = true;    // Chỉ cá thể cuối cùng chết rơi Loot & XP

    // --- Sát thương Combo Đánh Thường 6 Nhịp (Tầm 2.5x) ---
    public float meleeDamage = 18.0f;
    public float tripleBiteHitDamage = 13.0f;
    public float magmaClawDamage = 24.0f;
    public float crossClawHitDamage = 16.0f;
    public float hellhoundPounceDamage = 30.0f;
    public float moltenTailWhipDamage = 26.0f;
    public float tripleHornUppercutDamage = 24.0f;
    public float overdriveSlashWaveDamage = 18.0f;

    // --- Sát thương 8 Kỹ Năng Đặc Biệt ---
    public float triBreathTickDamage = 13.0f;
    public float tartarusPrisonDamage = 32.0f;
    public float meteorBarrageImpactDamage = 22.0f;
    public float trinityBeamTickDamage = 18.0f;
    public float maelstromSpinTickDamage = 14.0f;
    public float chainsOfHadesClampDamage = 30.0f;
    public float chthonicShockwaveDamage = 28.0f;
    public float overdriveBurstDamage = 28.0f;

    // --- 3 Thế Đỡ Đòn & Phản Công ---
    public float moltenPhalanxDamageReduction = 0.75f;
    public float moltenPhalanxReflectRatio = 0.40f;
    public int moltenPhalanxCooldown = 240;

    public float tripleHornParryChance = 0.35f;
    public float tripleHornParryCounterDamage = 24.0f;
    public int tripleHornParryCooldown = 150;

    public float hellhoundBackstepHpThreshold = 0.15f;
    public float hellhoundBackstepBlastDamage = 20.0f;
    public int hellhoundBackstepCooldown = 220;

    // --- Cooldown 7 Kỹ Năng Chủ Động (ticks) ---
    public int triBreathCooldown = 180;
    public int tartarusPrisonCooldown = 200;
    public int meteorBarrageCooldown = 210;
    public int trinityBeamCooldown = 240;
    public int maelstromSpinCooldown = 200;
    public int chainsOfHadesCooldown = 190;
    public int chthonicShockwaveCooldown = 180;
    public int packHuntCooldown = 800;

    public boolean debugRotationLogs = false;

    public static CerberusConfig get() {
        return INSTANCE;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                JsonElement rootEl = JsonParser.parseReader(reader);
                if (rootEl != null && rootEl.isJsonObject()) {
                    JsonObject obj = rootEl.getAsJsonObject();
                    int rawVersion = obj.has("configVersion") ? obj.get("configVersion").getAsInt() : 1;
                    CerberusConfig loaded = GSON.fromJson(obj, CerberusConfig.class);
                    if (loaded != null) {
                        boolean needsSave = rawVersion < 7;
                        CerberusConfig def = new CerberusConfig();
                        if (rawVersion < 6) {
                            loaded.baseMoveSpeed = def.baseMoveSpeed;
                        }
                        if (rawVersion < 7) {
                            AbyssalRpgMod.LOGGER.info(
                                    "Nâng cấp cấu hình Cerberus v{} -> v7 (khôi phục Phase 2 tách 3 cá thể <=5% HP + giữ Overdrive <40% HP & tốc độ x1.3).",
                                    rawVersion);
                            loaded.overdriveTriggerHpRatio = def.overdriveTriggerHpRatio;
                            loaded.phase2TriggerHpRatio = def.phase2TriggerHpRatio;
                            loaded.phase2StatMultiplier = def.phase2StatMultiplier;
                            loaded.phaseTransitionTicks = def.phaseTransitionTicks;
                            loaded.useSeparateSingleGeo = true;
                            loaded.splitScaleFactor = def.splitScaleFactor;
                            loaded.splitHealthMode = def.splitHealthMode;
                            loaded.maxSimultaneousHeavyAttackers = def.maxSimultaneousHeavyAttackers;
                            loaded.lootOnlyOnFinalMemberDeath = true;
                        }
                        loaded.configVersion = 7;
                        loaded.sanitize();
                        INSTANCE = loaded;
                        if (needsSave) {
                            save();
                        }
                        AbyssalRpgMod.LOGGER.info("Đã nạp cấu hình Cerberus v{} từ {}", loaded.configVersion, CONFIG_PATH);
                        return;
                    }
                }
            } catch (Exception e) {
                AbyssalRpgMod.LOGGER.warn("Lỗi đọc cấu hình Cerberus, dùng giá trị mặc định: {}", e.getMessage());
            }
        }
        INSTANCE = new CerberusConfig();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(INSTANCE, writer);
            }
        } catch (IOException e) {
            AbyssalRpgMod.LOGGER.warn("Không thể lưu cấu hình Cerberus: {}", e.getMessage());
        }
    }

    public float getEffectiveParticleMultiplier() {
        if (!cerberusFancyEffects || vfxQuality == VfxQuality.OFF) return 0.0f;
        float base = Math.max(0.0f, Math.min(1.5f, particleMultiplier));
        return switch (vfxQuality) {
            case OFF -> 0.0f;
            case MINIMAL -> base;
            case NORMAL -> Math.min(1.0f, base * 2.2f);
            case HIGH -> Math.min(1.5f, base * 3.8f);
        };
    }

    private void sanitize() {
        this.scale = Math.max(0.5f, Math.min(6.0f, this.scale));
        this.visualScaleMultiplier = Math.max(0.75f, Math.min(2.0f, this.visualScaleMultiplier));
        this.splitScaleFactor = Math.max(0.4f, Math.min(1.25f, this.splitScaleFactor));
        this.overdriveAttackSpeedMultiplier = Math.max(1.0f, Math.min(1.80f, this.overdriveAttackSpeedMultiplier));
        this.overdriveMoveSpeedBonus = Math.max(0.0, Math.min(0.80, this.overdriveMoveSpeedBonus));
        if (this.vfxQuality == null) this.vfxQuality = VfxQuality.MINIMAL;
        this.particleMultiplier = Math.max(0.0f, Math.min(1.5f, this.particleMultiplier));
        this.footstepShakeIntensity = Math.max(0.0f, Math.min(0.60f, this.footstepShakeIntensity));
        this.maxHealth = Math.max(400.0, Math.min(50000.0, this.maxHealth));
        this.armor = Math.max(0.0, Math.min(30.0, this.armor));
        this.armorToughness = Math.max(0.0, Math.min(20.0, this.armorToughness));
        this.knockbackResistance = Math.max(0.0, Math.min(1.0, this.knockbackResistance));
        this.stepHeight = Math.max(0.6, Math.min(6.0, this.stepHeight));
        this.detectionRadius = Math.max(32.0, Math.min(192.0, this.detectionRadius));
        this.bossBarRadius = Math.max(64.0, Math.min(256.0, this.bossBarRadius));
        this.overdriveTriggerHpRatio = Math.max(0.15, Math.min(0.65, this.overdriveTriggerHpRatio));
        this.phase2TriggerHpRatio = Math.max(0.005, Math.min(0.25, this.phase2TriggerHpRatio));
        this.phase2StatMultiplier = Math.max(1.0, Math.min(3.0, this.phase2StatMultiplier));
        this.phase2TurnSpeedMultiplier = Math.max(1.0, Math.min(2.0, this.phase2TurnSpeedMultiplier));
        this.phaseTransitionTicks = Math.max(60, Math.min(140, this.phaseTransitionTicks));
        this.minTelegraphTicks = Math.max(6, Math.min(40, this.minTelegraphTicks));
        this.moltenPhalanxDamageReduction = Math.max(0.1f, Math.min(0.95f, this.moltenPhalanxDamageReduction));
        this.moltenPhalanxReflectRatio = Math.max(0.05f, Math.min(1.0f, this.moltenPhalanxReflectRatio));
        this.tripleHornParryChance = Math.max(0.0f, Math.min(0.85f, this.tripleHornParryChance));
        this.hellhoundBackstepHpThreshold = Math.max(0.05f, Math.min(0.50f, this.hellhoundBackstepHpThreshold));
        this.maxSimultaneousHeavyAttackers = Math.max(1, Math.min(3, this.maxSimultaneousHeavyAttackers));
        if (this.splitHealthMode == null) this.splitHealthMode = SplitHealthMode.SPLIT_EQUAL;
    }
}

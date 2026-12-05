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
 * Cấu hình JSON cho Boss Spirit Hydra 4 Đầu v3 (`config/abyssalrpg_spirit_hydra.json`):
 * - Tầm kích hoạt 2.5x: cận chiến 10–16 blocks (đuôi 18–20b), kỹ năng ma pháp 18–40 blocks.
 * - Nhịp chiến đấu đồng bộ chuẩn Fel/Cinder:
 *   + Kỹ năng nguyên tố/ma pháp: cách nhau đúng 5.0s (`100 ticks`), xoay vòng không lặp hết toàn bộ chiêu mới mở vòng ngẫu nhiên mới.
 *   + Đòn đánh vật lý cận chiến: cách nhau `1.4s` (`28 ticks`), xoay vòng đủ 6 đòn không lặp.
 * - Tái Sinh Đầu Rồng: mỗi mốc mất 25% máu (75% / 50% / 25% HP) gục cổ bốc lửa xanh 2.0s -> mọc lại với vòng phép Fairy Tail 2D,
 *   hồi +10% máu & tăng +15% tốc độ đánh cộng dồn!
 * - Sát thương cân bằng cho bộ giáp 35 Giáp (6/13/11/5), Toughness 5.0/món, Boss Xuyên Giáp 20%.
 */
public final class SpiritHydraConfig {
    private static final int CURRENT_CONFIG_VERSION = 4;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("abyssalrpg_spirit_hydra.json");

    public enum VfxQuality {
        MINIMAL,
        LOW,
        MEDIUM,
        HIGH
    }

    private static SpiritHydraConfig INSTANCE = createDefault();

    public int configVersion = 0;

    // --- Hệ số kích thước ngang / nhỉnh nhẹ Leviathan ---
    public float scale = 2.5f;
    public float visualScaleMultiplier = 1.15f;

    // --- Chỉ số tổng (3200 HP chia 4 đầu = 800 HP/đầu; +3 lần tái sinh +10% HP) ---
    public double maxHealth = 3200.0;
    public float bossDefense = 24.0f;
    public double armor = 18.0;
    public double armorToughness = 10.0;
    public double knockbackResistance = 1.0;
    public double baseMoveSpeed = 0.31;
    public double stepHeight = 2.6;
    public double detectionRadius = 96.0;
    public double bossBarRadius = 112.0;

    // --- Nhịp chiến đấu đồng bộ chuẩn Fel (Phép 8.0s / Vật lý 3.0s) ---
    public int magicSkillIntervalTicks = 160;         // Đúng 8.0s (160t) giữa các kỹ năng ma pháp
    public int meleeAttackIntervalTicks = 60;         // Đúng 3.0s (60t) giữa các đòn vật lý cận chiến

    // --- Cơ chế 4 Đầu & Tái Sinh Đầu Rồng (mỗi 25% HP mất -> gục 2.0s -> hồi +10% HP, +15% tốc đánh) ---
    public double headHitDamageMultiplier = 1.15;     // x1.15 khi đánh trực tiếp vào đầu/cổ
    public double regenHealFraction = 0.10;           // +10% maxHP mỗi lần tái sinh
    public double regenSpeedBonusPerStack = 0.15;     // +15% tốc độ đánh mỗi lần tái sinh (tối đa 3 tầng = +45%)

    // --- Sát thương 6 Đòn Đánh Thường Cận Chiến (cân bằng 1–2 tim lên Giáp 35 + 20% Xuyên Giáp) ---
    public float twinHeadBiteDamage = 15.0f;          // 2 nhịp x 15
    public float sweepingFangWhipDamage = 21.0f;      // Quét ngang 150°
    public float quadSpearThrustDamage = 25.0f;       // 4 đầu đâm hội tụ
    public float colossalTailSweepDamage = 23.0f;     // Quét đuôi 220°
    public float spikedTailSlamDamage = 26.0f;        // Đập đuôi dọc tạo đường nứt xanh
    public float soulPincerClampDamage = 22.0f;       // Gọng kìm kẹp giữa + Stun 0.8s

    // --- Sát thương 7 Kỹ Năng Ma Pháp (cân bằng 2–3 tim lên Giáp 35 + 20% Xuyên Giáp) ---
    public float quadFlameTickDamage = 11.0f;         // 4 luồng lửa linh hồn quét chéo 35b
    public float abyssalPrisonDamage = 31.0f;         // Ma pháp trận Băng Ngục r=12b + gai pha lê trói chân
    public float soulfireMeteorDamage = 24.0f;        // 8 tia sao băng linh hồn từ 8 vòng phép trời
    public float soulFirePatchTickDamage = 5.0f;      // Lửa xanh mặt đất
    public float convergenceBeamTickDamage = 13.0f;   // Chùm tia hội tụ 40b
    public float quadSlamShockwaveDamage = 32.0f;     // 4 vòng sóng chấn động giao thoa
    public float soulChainPullDamage = 10.0f;         // Đòn xích móc kéo
    public float soulChainChompDamage = 24.0f;        // 3 đầu cắn bồi sau khi kéo vào
    public float maelstromSpinTickDamage = 12.0f;     // Lốc xoáy mang gai 360° r=14b

    // --- 3 Cơ Chế Đỡ Đòn & Phản Dame ---
    public float phalanxDamageMultiplier = 0.20f;     // Bức Tường Tứ Cổ: giảm 80% sát thương nhận vào
    public float phalanxReflectFraction = 0.45f;      // Phản ngược 45% sát thương dưới dạng gai xanh
    public float fangParryChance = 0.22f;             // Gạt Kiếm Độc Nha: 22% đỡ cận chiến phía trước sau 3 hit liên tiếp
    public float fangParryCounterDamage = 28.0f;      // Đầu giữa cắn phản công tốc độ +50%
    public float tailCounterLashDamage = 22.0f;       // Quật Đuôi Phản Kích (3 hit sau lưng -> hất 12b ra trước)

    // --- Tối ưu hiệu ứng & debug ---
    public VfxQuality vfxQuality = VfxQuality.LOW;
    public float particleMultiplier = 0.30f;
    public boolean debugRotationLogs = false;

    private static SpiritHydraConfig createDefault() {
        SpiritHydraConfig cfg = new SpiritHydraConfig();
        cfg.configVersion = CURRENT_CONFIG_VERSION;
        return cfg;
    }

    public static SpiritHydraConfig get() {
        return INSTANCE;
    }

    public float getEffectiveParticleMultiplier() {
        float qMult = switch (this.vfxQuality == null ? VfxQuality.LOW : this.vfxQuality) {
            case MINIMAL -> 0.55f;
            case LOW -> 0.75f;
            case MEDIUM -> 1.0f;
            case HIGH -> 1.35f;
        };
        return Math.max(0.0f, Math.min(2.0f, this.particleMultiplier * qMult));
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                SpiritHydraConfig loaded = GSON.fromJson(reader, SpiritHydraConfig.class);
                if (loaded != null) {
                    boolean migrated = loaded.migrateIfNeeded();
                    loaded.sanitize();
                    INSTANCE = loaded;
                    if (migrated) {
                        save();
                        AbyssalRpgMod.LOGGER.info("Đã nâng cấp cấu hình Spirit Hydra lên v{} (3200 HP / 4 đầu, magic 5.0s, melee 1.4s)", CURRENT_CONFIG_VERSION);
                    } else {
                        AbyssalRpgMod.LOGGER.info("Đã nạp cấu hình Spirit Hydra v{} từ {}", loaded.configVersion, CONFIG_PATH);
                    }
                    return;
                }
            } catch (Exception e) {
                AbyssalRpgMod.LOGGER.warn("Lỗi đọc cấu hình Spirit Hydra, dùng mặc định: {}", e.getMessage());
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
            AbyssalRpgMod.LOGGER.warn("Không thể lưu cấu hình Spirit Hydra: {}", e.getMessage());
        }
    }

    private boolean migrateIfNeeded() {
        if (this.configVersion >= CURRENT_CONFIG_VERSION) {
            return false;
        }
        this.configVersion = CURRENT_CONFIG_VERSION;
        this.maxHealth = 3200.0;
        this.bossDefense = 24.0f;
        this.armor = 18.0;
        this.armorToughness = 10.0;
        this.magicSkillIntervalTicks = 160;
        this.meleeAttackIntervalTicks = 60;
        this.regenHealFraction = 0.10;
        this.regenSpeedBonusPerStack = 0.15;
        this.phalanxDamageMultiplier = 0.20f;
        this.phalanxReflectFraction = 0.45f;
        this.fangParryChance = 0.35f;
        return true;
    }

    private void sanitize() {
        this.scale = Math.max(0.5f, Math.min(6.0f, this.scale));
        this.visualScaleMultiplier = Math.max(0.6f, Math.min(2.5f, this.visualScaleMultiplier));
        this.maxHealth = Math.max(800.0, Math.min(50000.0, this.maxHealth));
        this.bossDefense = Math.max(0.0f, Math.min(100.0f, this.bossDefense));
        this.armor = Math.max(0.0, Math.min(30.0, this.armor));
        this.headHitDamageMultiplier = Math.max(1.0, Math.min(2.5, this.headHitDamageMultiplier));
        this.magicSkillIntervalTicks = Math.max(40, Math.min(400, this.magicSkillIntervalTicks));
        this.meleeAttackIntervalTicks = Math.max(12, Math.min(120, this.meleeAttackIntervalTicks));
        this.regenHealFraction = Math.max(0.02, Math.min(0.35, this.regenHealFraction));
        this.regenSpeedBonusPerStack = Math.max(0.0, Math.min(0.40, this.regenSpeedBonusPerStack));
        this.phalanxDamageMultiplier = Math.max(0.05f, Math.min(0.50f, this.phalanxDamageMultiplier));
        this.phalanxReflectFraction = Math.max(0.10f, Math.min(1.0f, this.phalanxReflectFraction));
        this.fangParryChance = Math.max(0.0f, Math.min(0.85f, this.fangParryChance));
        this.bossBarRadius = Math.max(64.0, Math.min(256.0, this.bossBarRadius));
        this.particleMultiplier = Math.max(0.0f, Math.min(2.0f, this.particleMultiplier));
        if (this.vfxQuality == null) this.vfxQuality = VfxQuality.LOW;
    }
}

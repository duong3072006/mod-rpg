package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.SpiritHydraConfig;
import com.abyssalrpg.entity.mythic.hydra.HydraAttackTiming;
import com.abyssalrpg.entity.mythic.hydra.HydraHitboxPartEntity;
import com.abyssalrpg.network.HydraVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * BOSS SPIRIT HYDRA — TỨ THỦ OAN HỒN (4/4 Đầu, GeckoLib 4.8.3, Tầm Kích Hoạt 2.5x):
 * I.   Quy tắc vàng 4 cổ: lệch pha độc lập 0.15–0.25s, khóa bù trừ góc âm (không cắm mõm xuống cỏ), tầm 10–16b cận chiến / 18–40b phép.
 * II.  Dáng đứng chiến đấu (`hydra_combat_idle` 3.00s), Dáng nghỉ/ngủ (`hydra_sleep` 4.50s, emissive 30%),
 *      Đi bộ bò sát (`hydra_walk` 1.80s), Trườn lướt tốc độ cao (`hydra_slither_dash` 0.90s).
 * III. 6 Đòn Đánh Thường Cận Chiến (chỉ vệt xanh linh hồn Soul Cyan mảnh, 0 khói bụi, nhịp 1.4s xoay vòng không lặp):
 *      1. Song Đầu Liên Phệ (`TWIN_HEAD_BITE`)
 *      2. Hoành Tảo Độc Nha (`SWEEPING_FANG_WHIP_L` / `_R`)
 *      3. Tứ Thủ Xuyên Tâm (`QUAD_SPEAR_THRUST`)
 *      4. Cự Vĩ Quét Ngang (`COLOSSAL_TAIL_SWEEP`)
 *      5. Thiết Vĩ Giáng Đỉnh (`SPIKED_TAIL_SLAM`)
 *      6. Gọng Kìm Oan Hồn (`SOUL_PINCER_CLAMP` — Stun 0.8s)
 * IV.  8 Kỹ Năng Đặc Biệt (vòng phép 2D kiểu Fairy Tail & lửa linh hồn, nhịp 5.0s xoay vòng không lặp):
 *      1. Tứ Long Oan Hồn Hống (`QUAD_SOUL_FLAME_ROAR` — 4 vòng phép + 4 luồng lửa xanh UV-Scrolling 35b quét chéo)
 *      2. Ma Pháp Trận Băng Ngục (`ABYSSAL_SOUL_PRISON` — đại ma pháp trận r=12b + cột gai pha lê xanh đen trói chân)
 *      3. Mưa Sao Băng Oan Hồn (`SOULFIRE_METEOR_BARRAGE` — 8 vòng phép trời + 8 tia sao băng + Blocks.SOUL_FIRE)
 *      4. Hội Tụ Hủy Diệt (`CONVERGENCE_SOUL_BEAM` — 4 đầu chụm vòng tròn + vòng phép 3 lớp + chùm tia 40b)
 *      5. Địa Chấn Tứ Phương (`QUAD_SLAM_SHOCKWAVE` — 4 đầu đập quạt + 4 vòng sóng chấn động giao thoa hất tung)
 *      6. Xích Linh Hồn Trói Buộc (`SOUL_CHAIN_SNARE` — bắn xích kéo về trước 3 đầu đang há hàm chực cắn)
 *      7. Lốc Xoáy Mang Gai (`MAELSTROM_NECK_SPIN` — xoay 360° càn quét r=14b với vệt chém xanh ngọc)
 *      8. Tái Sinh Đầu Rồng (`HYDRA_REGENERATION` — mỗi mốc mất 25% HP gục cổ bốc lửa xanh 2.0s -> vòng phép Fairy Tail mọc lại, hồi +10% HP, +15% tốc đánh!)
 * V.   3 Cơ Chế Đỡ Đòn & Phản Dame:
 *      1. Bức Tường Tứ Cổ (`PHALANX_WALL` — giảm 80% ST, lóe vòng phép Fairy Tail phản 45% dưới dạng gai xanh)
 *      2. Gạt Kiếm Độc Nha (`FANG_CROSS_PARRY` — 35% Parry cận chiến phía trước, "Klang!" + đầu giữa cắn nhanh hơn +50%)
 *      3. Quật Đuôi Phản Kích (`TAIL_COUNTER_LASH` — 3 hit sau lưng -> quất đuôi hất văng 12b ra trước mặt 4 đầu)
 */
public class HydraBossEntity extends AbstractGeoMythicBoss {
    public static final float SCALE = 2.5f;
    public static final float BASE_RENDER_SCALE = 1.20f;
    public static final float BASE_WIDTH = 2.4f;
    public static final float BASE_HEIGHT = 1.9f;
    public static final float BASE_EYE_HEIGHT = 2.1f;

    public static final int HEAD_COUNT = 4;
    public static final int FULL_HEADS_MASK = (1 << HEAD_COUNT) - 1; // 0xF

    public static final String BODY_BONE = "body";
    public static final String CHEST_BONE = "chest";
    public static final String PELVIS_BONE = "pelvis";

    public static final String[] HEAD_BONES = { "head_1", "head_2", "head_3", "head_4" };
    public static final String[] NECK_BONES = { "neck_1", "neck_2", "neck_3", "neck_4" };
    public static final String[] STUMP_BONES = { "stump_1", "stump_2", "stump_3", "stump_4" };
    public static final String[] JAW_BONES = { "jaw_1", "jaw_2", "jaw_3", "jaw_4" };
    public static final String[] HEAD_ROLE_LABELS = { "Ngoài Trái", "Giữa Trái", "Giữa Phải", "Ngoài Phải" };
    public static final float[] HEAD_BASE_FAN_YAW_DEG = { -45.0f, -15.0f, +15.0f, +45.0f };

    // Tọa độ miệng 4 đầu rồng đã khớp FK với tư thế cổ ngẩng cao (8.2b đầu ngoài, 12.1b đầu giữa ở scale 3.45!)
    public static final float[][] HEAD_MODEL_MOUTH_PIVOTS = {
            {  54.00f, 38.00f, -54.00f }, // head_1 (outer)
            {  21.50f, 56.00f, -65.00f }, // head_2 (inner)
            { -21.50f, 56.00f, -65.00f }, // head_3 (inner)
            { -54.00f, 38.00f, -54.00f }  // head_4 (outer)
    };

    public static final float[][] NECK_MODEL_ROOT_PIVOTS = {
            {  12.80f, 20.20f, -15.50f },
            {   6.20f, 23.80f, -18.20f },
            {  -6.20f, 23.80f, -18.20f },
            { -12.80f, 20.20f, -15.50f }
    };

    public record PartSpec(String name, int headIndex, float modelX, float modelY, float modelZ,
                           float baseWidth, float baseHeight, float yOffsetDown) {}

    public static final PartSpec[] MULTIPART_SPECS = {
            new PartSpec("head_1", 0,  55.39f, 27.65f, -54.07f, 3.8f, 3.8f, 1.9f),
            new PartSpec("head_2", 1,  23.42f, 46.58f, -68.27f, 3.8f, 3.8f, 1.9f),
            new PartSpec("head_3", 2, -23.42f, 46.58f, -68.27f, 3.8f, 3.8f, 1.9f),
            new PartSpec("head_4", 3, -55.39f, 27.65f, -54.07f, 3.8f, 3.8f, 1.9f),
            new PartSpec("neck_1", 0,  30.45f, 22.00f, -29.29f, 3.0f, 4.4f, 2.5f),
            new PartSpec("neck_2", 1,  12.08f, 28.50f, -33.51f, 2.9f, 5.0f, 3.2f),
            new PartSpec("neck_3", 2, -12.08f, 28.50f, -33.51f, 2.9f, 5.0f, 3.2f),
            new PartSpec("neck_4", 3, -30.45f, 22.00f, -29.29f, 3.0f, 4.4f, 2.5f),
            new PartSpec("chest_legs",  -1,  0.0f, 14.0f,  -9.0f, 6.8f, 5.2f, 2.6f),
            new PartSpec("pelvis_legs", -1,  0.0f, 13.5f,  31.0f, 6.2f, 4.8f, 2.4f),
            new PartSpec("tail",        -1,  0.0f, 25.0f,  74.0f, 4.0f, 7.0f, 2.8f)
    };

    // --- 24 Animation GeckoLib mới 100% ---
    private static final RawAnimation ANIM_COMBAT_IDLE = RawAnimation.begin().thenLoop("animation.spirit_hydra.hydra_combat_idle");
    private static final RawAnimation ANIM_SLEEP = RawAnimation.begin().thenLoop("animation.spirit_hydra.hydra_sleep");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.spirit_hydra.hydra_walk");
    private static final RawAnimation ANIM_SLITHER_DASH = RawAnimation.begin().thenLoop("animation.spirit_hydra.hydra_slither_dash");
    private static final RawAnimation ANIM_EMERGE = RawAnimation.begin().thenPlayAndHold("animation.spirit_hydra.emerge");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.spirit_hydra.death");

    private static final RawAnimation ANIM_TWIN_HEAD_BITE = RawAnimation.begin().thenPlay("animation.spirit_hydra.twin_head_bite");
    private static final RawAnimation ANIM_FANG_WHIP_L = RawAnimation.begin().thenPlay("animation.spirit_hydra.sweeping_fang_whip_l");
    private static final RawAnimation ANIM_FANG_WHIP_R = RawAnimation.begin().thenPlay("animation.spirit_hydra.sweeping_fang_whip_r");
    private static final RawAnimation ANIM_QUAD_SPEAR = RawAnimation.begin().thenPlay("animation.spirit_hydra.quad_spear_thrust");
    private static final RawAnimation ANIM_TAIL_SWEEP = RawAnimation.begin().thenPlay("animation.spirit_hydra.colossal_tail_sweep");
    private static final RawAnimation ANIM_TAIL_SLAM = RawAnimation.begin().thenPlay("animation.spirit_hydra.spiked_tail_slam");
    private static final RawAnimation ANIM_PINCER_CLAMP = RawAnimation.begin().thenPlay("animation.spirit_hydra.soul_pincer_clamp");

    private static final RawAnimation ANIM_QUAD_FLAME_ROAR = RawAnimation.begin().thenPlay("animation.spirit_hydra.quad_soul_flame_roar");
    private static final RawAnimation ANIM_ABYSSAL_PRISON = RawAnimation.begin().thenPlay("animation.spirit_hydra.abyssal_soul_prison");
    private static final RawAnimation ANIM_METEOR_BARRAGE = RawAnimation.begin().thenPlay("animation.spirit_hydra.soulfire_meteor_barrage");
    private static final RawAnimation ANIM_CONVERGENCE_BEAM = RawAnimation.begin().thenPlay("animation.spirit_hydra.convergence_soul_beam");
    private static final RawAnimation ANIM_QUAD_SHOCKWAVE = RawAnimation.begin().thenPlay("animation.spirit_hydra.quad_slam_shockwave");
    private static final RawAnimation ANIM_SOUL_CHAIN = RawAnimation.begin().thenPlay("animation.spirit_hydra.soul_chain_snare");
    private static final RawAnimation ANIM_MAELSTROM_SPIN = RawAnimation.begin().thenPlay("animation.spirit_hydra.maelstrom_neck_spin");
    private static final RawAnimation ANIM_HYDRA_REGEN = RawAnimation.begin().thenPlay("animation.spirit_hydra.hydra_regeneration");

    private static final RawAnimation ANIM_PHALANX_WALL = RawAnimation.begin().thenPlay("animation.spirit_hydra.phalanx_wall");
    private static final RawAnimation ANIM_FANG_PARRY = RawAnimation.begin().thenPlay("animation.spirit_hydra.fang_cross_parry");
    private static final RawAnimation ANIM_TAIL_COUNTER = RawAnimation.begin().thenPlay("animation.spirit_hydra.tail_counter_lash");

    public enum SkillState {
        IDLE(0),
        // III. 6 Đòn Đánh Thường Cận Chiến
        TWIN_HEAD_BITE(1),
        SWEEPING_FANG_WHIP_L(2),
        SWEEPING_FANG_WHIP_R(3),
        QUAD_SPEAR_THRUST(4),
        COLOSSAL_TAIL_SWEEP(5),
        SPIKED_TAIL_SLAM(6),
        SOUL_PINCER_CLAMP(7),
        // IV. 8 Kỹ Năng Đặc Biệt
        QUAD_SOUL_FLAME_ROAR(8),
        ABYSSAL_SOUL_PRISON(9),
        SOULFIRE_METEOR_BARRAGE(10),
        CONVERGENCE_SOUL_BEAM(11),
        QUAD_SLAM_SHOCKWAVE(12),
        SOUL_CHAIN_SNARE(13),
        MAELSTROM_NECK_SPIN(14),
        HYDRA_REGENERATION(15),
        // V. 3 Cơ Chế Đỡ Đòn & Phản Công
        PHALANX_WALL(16),
        FANG_CROSS_PARRY(17),
        TAIL_COUNTER_LASH(18),
        DEATH(19);

        public final int id;
        SkillState(int id) { this.id = id; }

        public static SkillState byId(int id) {
            for (SkillState s : values()) {
                if (s.id == id) return s;
            }
            return IDLE;
        }
    }

    private static final List<SkillState> ALL_MAGIC_SKILLS = List.of(
            SkillState.QUAD_SOUL_FLAME_ROAR,
            SkillState.ABYSSAL_SOUL_PRISON,
            SkillState.SOULFIRE_METEOR_BARRAGE,
            SkillState.CONVERGENCE_SOUL_BEAM,
            SkillState.QUAD_SLAM_SHOCKWAVE,
            SkillState.SOUL_CHAIN_SNARE,
            SkillState.MAELSTROM_NECK_SPIN
    );

    // 6 đòn vật lý chuẩn (SWEEPING_FANG_WHIP_L đại diện cho cả trái/phải trong túi xoay vòng!)
    private static final List<SkillState> ALL_MELEE_SKILLS = List.of(
            SkillState.TWIN_HEAD_BITE,
            SkillState.SWEEPING_FANG_WHIP_L,
            SkillState.QUAD_SPEAR_THRUST,
            SkillState.COLOSSAL_TAIL_SWEEP,
            SkillState.SPIKED_TAIL_SLAM,
            SkillState.SOUL_PINCER_CLAMP
    );

    private static final float[] REGEN_HP_THRESHOLDS = { 0.75f, 0.50f, 0.25f };
    private static final int[] REGEN_HEAD_ORDER = { 0, 3, 1 };

    /** Sao băng linh hồn bắn từ 8 vòng phép trời xuống mặt đất (Skill 3). */
    private static final class PendingSoulMeteor {
        final Vec3 skyPos;
        final Vec3 groundPos;
        final float damage;
        int delayTicks;

        PendingSoulMeteor(Vec3 skyPos, Vec3 groundPos, float damage, int delayTicks) {
            this.skyPos = skyPos;
            this.groundPos = groundPos;
            this.damage = damage;
            this.delayTicks = delayTicks;
        }
    }

    /** Vùng lửa linh hồn xanh cháy tạm thời trên mặt đất (không phá công trình!). */
    private static final class ActiveSoulFirePatch {
        final Vec3 pos;
        final float radius;
        int ticksLeft;
        final float tickDamage;

        ActiveSoulFirePatch(Vec3 pos, float radius, int ticksLeft, float tickDamage) {
            this.pos = pos;
            this.radius = radius;
            this.ticksLeft = ticksLeft;
            this.tickDamage = tickDamage;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_SKILL_STATE =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_NONCE =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ALIVE_HEADS_MASK =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SLITHERING =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PHALANX_TICKS =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REGEN_HEAD_INDEX =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REGEN_STACKS =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ACTION_ANIM_SPEED =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEAD_HP_0 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEAD_HP_1 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEAD_HP_2 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEAD_HP_3 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FLAME_TARGET_0 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLAME_TARGET_1 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLAME_TARGET_2 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLAME_TARGET_3 =
            SynchedEntityData.defineId(HydraBossEntity.class, EntityDataSerializers.INT);

    public static final double FLAME_ROAR_SCAN_RADIUS = 38.0;
    public static final double FLAME_ROAR_BEAM_RANGE = 35.0;

    public static final int CUSTOM_DEATH_DURATION = 56; // 2.80s khớp `death`
    private static volatile boolean debugLoggingEnabled = false;

    // --- Điều phối nhịp chuẩn Fel (8.0s phép / 3.0s vật lý) + Túi xoay vòng không lặp ---
    private int actionTicksRemaining = 0;
    private int magicIntervalTicks = 100;
    private int meleeIntervalTicks = 30;
    private final List<SkillState> remainingMagicSkills = new ArrayList<>();
    private final Set<SkillState> usedMagicInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMagicSkill = SkillState.IDLE;
    private final List<SkillState> remainingMeleeSkills = new ArrayList<>();
    private final Set<SkillState> usedMeleeInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMeleeSkill = SkillState.IDLE;

    // --- Tái Sinh Đầu Rồng (mỗi 25% HP mất: 75% / 50% / 25%) ---
    private int regenThresholdsTriggered = 0;
    private int sleepIdleTicks = 0;

    // --- 3 Cơ Chế Đỡ Đòn & Phản Dame ---
    private int phalanxCooldownTicks = 0;
    private int phalanxReflectDebounceTicks = 0;
    private int fangParryCooldownTicks = 0;
    private int tailCounterCooldownTicks = 0;
    private int consecutiveFrontPressureHits = 0;
    private long lastFrontPressureHitTick = -100L;
    private final Deque<Long> recentFrontMeleeHits = new ArrayDeque<>();
    private final Deque<Long> recentRearHits = new ArrayDeque<>();
    private boolean fangParryPierceActive = false;

    // --- Multipart 11 Proxy Hitboxes ---
    private final List<HydraHitboxPartEntity> hitboxParts = new ArrayList<>();
    private long lastPartHitGameTick = -1L;
    @Nullable
    private UUID lastPartHitAttacker = null;
    private int pendingTargetHeadIndex = -1;

    // --- Kỹ năng duy trì phía Server (Sao băng linh hồn, vùng lửa linh hồn & Blocks.SOUL_FIRE tạm) ---
    private final List<PendingSoulMeteor> pendingMeteors = new ArrayList<>();
    private final List<ActiveSoulFirePatch> activeFirePatches = new ArrayList<>();
    private final Map<BlockPos, Long> tempSoulFireBlocks = new HashMap<>();
    private final UUID[] flameRoarAssignedUuids = new UUID[HEAD_COUNT];

    // --- Trạng thái Client (0 cấp phát) ---
    private int lastClientActionNonce = -1;
    private int clientFlameRoarStartTick = -1;
    private final Vec3[] clientHeadWorldPositions = new Vec3[HEAD_COUNT];
    private final double[] clientHeadPosX = new double[HEAD_COUNT];
    private final double[] clientHeadPosY = new double[HEAD_COUNT];
    private final double[] clientHeadPosZ = new double[HEAD_COUNT];
    private final boolean[] clientHeadPosValid = new boolean[HEAD_COUNT];
    private final boolean[] clientHeadPosDirty = new boolean[HEAD_COUNT];
    private final float[] clientHeadTrackYawDeg = new float[HEAD_COUNT];
    private final float[] clientHeadTrackLookDownDeg = new float[HEAD_COUNT];
    private final float[] clientHeadTrackWeights = new float[]{1.0f, 1.0f, 1.0f, 1.0f};
    private final float[] clientRegenDroopBlend = new float[HEAD_COUNT];
    private long clientLastIdleParticleTick = -1L;
    private final float[] lastRenderedHeadYawDeg = new float[HEAD_COUNT];
    private final float[] lastRenderedHeadPitchDeg = new float[HEAD_COUNT];

    @SuppressWarnings("this-escape")
    public HydraBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
        this.moveControl = new HydraMoveControl(this);
        this.xpReward = 450;
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        float maxHp = (float) cfg.maxHealth;
        initializeBossHealth(maxHp);
        setBossDefense(cfg.bossDefense);
        initAllHeadPools(maxHp / HEAD_COUNT);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new HydraBodyRotationControl(this);
    }

    public static boolean isDebugLoggingEnabled() {
        return debugLoggingEnabled || SpiritHydraConfig.get().debugRotationLogs;
    }

    public static void setDebugLoggingEnabled(boolean enabled) {
        debugLoggingEnabled = enabled;
    }

    public float getTotalRenderScale() {
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        return BASE_RENDER_SCALE * cfg.scale * cfg.visualScaleMultiplier;
    }

    public float getEffectiveScale() {
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        return cfg.scale * cfg.visualScaleMultiplier;
    }

    public float getScaleRatio() {
        return getEffectiveScale() / SCALE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_ACTION_NONCE, 0);
        builder.define(DATA_ALIVE_HEADS_MASK, FULL_HEADS_MASK);
        builder.define(DATA_SLEEPING, false);
        builder.define(DATA_SLITHERING, false);
        builder.define(DATA_PHALANX_TICKS, 0);
        builder.define(DATA_REGEN_HEAD_INDEX, -1);
        builder.define(DATA_REGEN_STACKS, 0);
        builder.define(DATA_ACTION_ANIM_SPEED, 1.0f);
        float initPerHead = (float) (SpiritHydraConfig.get().maxHealth / HEAD_COUNT);
        builder.define(DATA_HEAD_HP_0, initPerHead);
        builder.define(DATA_HEAD_HP_1, initPerHead);
        builder.define(DATA_HEAD_HP_2, initPerHead);
        builder.define(DATA_HEAD_HP_3, initPerHead);
        builder.define(DATA_FLAME_TARGET_0, -1);
        builder.define(DATA_FLAME_TARGET_1, -1);
        builder.define(DATA_FLAME_TARGET_2, -1);
        builder.define(DATA_FLAME_TARGET_3, -1);
    }

    // --- Accessors đồng bộ Server <-> Client ---
    public SkillState getSkillState() { return SkillState.byId(this.entityData.get(DATA_SKILL_STATE)); }
    public void setSkillState(SkillState state) { this.entityData.set(DATA_SKILL_STATE, state.id); }
    public boolean isBusyInAction() { return this.actionTicksRemaining > 0 || getSkillState() != SkillState.IDLE; }
    public boolean isSleeping() { return this.entityData.get(DATA_SLEEPING); }
    public void setSleeping(boolean sleeping) {
        if (this.entityData.get(DATA_SLEEPING) != sleeping) this.entityData.set(DATA_SLEEPING, sleeping);
        if (!sleeping) this.sleepIdleTicks = 0;
    }
    public boolean isSlithering() { return this.entityData.get(DATA_SLITHERING); }
    public boolean isPhalanxWallActive() {
        return this.entityData.get(DATA_PHALANX_TICKS) > 0 || getSkillState() == SkillState.PHALANX_WALL;
    }
    public int getPhalanxTicksRemaining() { return this.entityData.get(DATA_PHALANX_TICKS); }
    public int getRegenHeadIndex() { return this.entityData.get(DATA_REGEN_HEAD_INDEX); }
    public int getRegenStacks() { return this.entityData.get(DATA_REGEN_STACKS); }
    public float getSyncedActionAnimSpeed() { return this.entityData.get(DATA_ACTION_ANIM_SPEED); }
    public int getStaggerTicks() { return getSkillState() == SkillState.HYDRA_REGENERATION ? this.actionTicksRemaining : 0; }

    public int getAliveHeadsMask() { return this.entityData.get(DATA_ALIVE_HEADS_MASK) & FULL_HEADS_MASK; }
    public void setAliveHeadsMask(int mask) {
        int clamped = mask & FULL_HEADS_MASK;
        if (clamped == 0) clamped = FULL_HEADS_MASK;
        this.entityData.set(DATA_ALIVE_HEADS_MASK, clamped);
    }
    public boolean isHeadAlive(int headIdx) {
        if (headIdx < 0 || headIdx >= HEAD_COUNT) return false;
        return (getAliveHeadsMask() & (1 << headIdx)) != 0;
    }
    public int getAliveHeadCount() {
        int regen = getRegenHeadIndex();
        return (regen >= 0 && getSkillState() == SkillState.HYDRA_REGENERATION) ? (HEAD_COUNT - 1) : HEAD_COUNT;
    }
    public List<HydraHitboxPartEntity> getActiveHitboxParts() { return this.hitboxParts; }

    private EntityDataAccessor<Float> headHpAccessor(int idx) {
        return switch (idx) {
            case 0 -> DATA_HEAD_HP_0;
            case 1 -> DATA_HEAD_HP_1;
            case 2 -> DATA_HEAD_HP_2;
            default -> DATA_HEAD_HP_3;
        };
    }

    public float getHeadHp(int headIdx) {
        if (headIdx < 0 || headIdx >= HEAD_COUNT) return 0.0f;
        return Math.max(0.0f, this.entityData.get(headHpAccessor(headIdx)));
    }

    public void setHeadHp(int headIdx, float hp) {
        if (headIdx < 0 || headIdx >= HEAD_COUNT) return;
        float cap = Math.max(1.0f, this.getMaxHealth() / HEAD_COUNT);
        this.entityData.set(headHpAccessor(headIdx), Float.isFinite(hp) ? Mth.clamp(hp, 0.0f, cap) : 0.0f);
    }

    public void initAllHeadPools(float perHeadHp) {
        float val = Math.max(0.0f, perHeadHp);
        for (int i = 0; i < HEAD_COUNT; i++) this.entityData.set(headHpAccessor(i), val);
    }

    public float sumHeadHp() {
        return getHeadHp(0) + getHeadHp(1) + getHeadHp(2) + getHeadHp(3);
    }

    private void syncHeadPoolsToCurrentHealth() {
        float share = Math.max(0.0f, this.getHealth()) / HEAD_COUNT;
        for (int i = 0; i < HEAD_COUNT; i++) {
            this.entityData.set(headHpAccessor(i), share);
        }
    }

    /** Xuyên giáp bổ sung khi phản công Gạt Kiếm Độc Nha (+40%). */
    public float getBonusArmorPierceFraction() {
        return this.fangParryPierceActive ? 0.40f : 0.0f;
    }

    public boolean isHeadLockedByAnimation(int headIdx) {
        if (!this.isAlive() || this.deathTime > 0 || this.isSpawningIn()
                || this.isRotationLocked() || this.isSleeping()) {
            return true;
        }
        return getSkillState() != SkillState.IDLE;
    }

    public static boolean isMagicSkill(SkillState state) {
        return switch (state) {
            case QUAD_SOUL_FLAME_ROAR, ABYSSAL_SOUL_PRISON, SOULFIRE_METEOR_BARRAGE,
                 CONVERGENCE_SOUL_BEAM, QUAD_SLAM_SHOCKWAVE, SOUL_CHAIN_SNARE, MAELSTROM_NECK_SPIN -> true;
            default -> false;
        };
    }

    public static boolean isMeleeSkill(SkillState state) {
        return switch (state) {
            case TWIN_HEAD_BITE, SWEEPING_FANG_WHIP_L, SWEEPING_FANG_WHIP_R,
                 QUAD_SPEAR_THRUST, COLOSSAL_TAIL_SWEEP, SPIKED_TAIL_SLAM, SOUL_PINCER_CLAMP -> true;
            default -> false;
        };
    }

    private static SkillState normalizeMeleeBagKey(SkillState state) {
        return (state == SkillState.SWEEPING_FANG_WHIP_R) ? SkillState.SWEEPING_FANG_WHIP_L : state;
    }

    // --- Tọa độ xương thế giới thật (0 cấp phát trong vòng render) ---
    public void updateClientHeadWorldPosition(int headIdx, double wx, double wy, double wz) {
        if (headIdx >= 0 && headIdx < HEAD_COUNT) {
            this.clientHeadPosX[headIdx] = wx;
            this.clientHeadPosY[headIdx] = wy;
            this.clientHeadPosZ[headIdx] = wz;
            this.clientHeadPosValid[headIdx] = true;
            this.clientHeadPosDirty[headIdx] = true;
        }
    }

    public void stepClientHeadTracking(int headIdx, float targetYawDeg, float targetLookDownDeg,
                                       boolean locked, boolean regenDroop, float dtSec) {
        if (headIdx < 0 || headIdx >= HEAD_COUNT) return;
        this.clientHeadTrackWeights[headIdx] = SmoothAnimMath.expDamp(
                this.clientHeadTrackWeights[headIdx], locked ? 0.0f : 1.0f, 12.0f, dtSec);
        float goalYaw = locked ? 0.0f : targetYawDeg;
        float goalLook = locked ? 0.0f : targetLookDownDeg;
        this.clientHeadTrackYawDeg[headIdx] = SmoothAnimMath.expDampAngle(
                this.clientHeadTrackYawDeg[headIdx], goalYaw, 10.0f, dtSec);
        this.clientHeadTrackLookDownDeg[headIdx] = SmoothAnimMath.expDamp(
                this.clientHeadTrackLookDownDeg[headIdx], goalLook, 10.0f, dtSec);
        this.clientRegenDroopBlend[headIdx] = SmoothAnimMath.expDamp(
                this.clientRegenDroopBlend[headIdx], regenDroop ? 1.0f : 0.0f, 8.0f, dtSec);
    }

    public float getClientHeadTrackYawDeg(int headIdx) { return this.clientHeadTrackYawDeg[headIdx]; }
    public float getClientHeadTrackLookDownDeg(int headIdx) { return this.clientHeadTrackLookDownDeg[headIdx]; }
    public float getClientHeadTrackWeight(int headIdx) { return this.clientHeadTrackWeights[headIdx]; }
    public float getClientRegenDroopBlend(int headIdx) { return this.clientRegenDroopBlend[headIdx]; }

    public boolean consumeClientIdleParticleTick(long gameTick) {
        if (this.clientLastIdleParticleTick == gameTick) return false;
        this.clientLastIdleParticleTick = gameTick;
        return true;
    }

    public void recordClientHeadDebugAngles(int headIdx, float yawDeg, float pitchDeg) {
        if (headIdx >= 0 && headIdx < HEAD_COUNT) {
            this.lastRenderedHeadYawDeg[headIdx] = yawDeg;
            this.lastRenderedHeadPitchDeg[headIdx] = pitchDeg;
        }
    }

    private EntityDataAccessor<Integer> flameTargetAccessor(int idx) {
        return switch (idx) {
            case 0 -> DATA_FLAME_TARGET_0;
            case 1 -> DATA_FLAME_TARGET_1;
            case 2 -> DATA_FLAME_TARGET_2;
            default -> DATA_FLAME_TARGET_3;
        };
    }

    public int getFlameRoarTargetId(int headIdx) {
        if (headIdx < 0 || headIdx >= HEAD_COUNT) return -1;
        return this.entityData.get(flameTargetAccessor(headIdx));
    }

    public void setFlameRoarTargetId(int headIdx, int entityId) {
        if (headIdx >= 0 && headIdx < HEAD_COUNT) {
            this.entityData.set(flameTargetAccessor(headIdx), entityId);
        }
    }

    public void clearFlameRoarTargets() {
        for (int i = 0; i < HEAD_COUNT; i++) {
            this.flameRoarAssignedUuids[i] = null;
            this.entityData.set(flameTargetAccessor(i), -1);
        }
    }

    /** Trả về mục tiêu đang được gán riêng cho đầu thứ i (hoạt động cả Server lẫn Client để xoay cổ/đầu/vòng phép 60FPS!). */
    @Nullable
    public LivingEntity getFlameRoarTarget(int headIdx) {
        int id = getFlameRoarTargetId(headIdx);
        if (id < 0) return null;
        Entity e = this.level().getEntity(id);
        return (e instanceof LivingEntity le && le.isAlive()) ? le : null;
    }

    /** Đóng gói (bossId, headIdx) vào trường aux 32-bit để Client neo chặt vòng phép & luồng lửa đúng từng mõm rồng! */
    public static int packBossHeadAux(int bossEntityId, int headIdx) {
        return (bossEntityId << 3) | (headIdx & 7);
    }

    public static int unpackBossIdFromAux(int aux) {
        return aux >> 3;
    }

    public static int unpackHeadIndexFromAux(int aux) {
        return aux & 7;
    }

    /** Hệ số hòa trộn mượt smoothstep (0..1) để xoay cổ/đầu vào mục tiêu trong suốt 2.40s của Tứ Long Oan Hồn Hống. */
    public float getFlameRoarTrackBlend(float partialTick) {
        if (getSkillState() != SkillState.QUAD_SOUL_FLAME_ROAR) return 0.0f;
        if (this.clientFlameRoarStartTick < 0) {
            this.clientFlameRoarStartTick = this.tickCount;
        }
        float elapsed = SmoothAnimMath.exactElapsed(this.tickCount, this.clientFlameRoarStartTick, partialTick);
        float speed = Math.max(0.5f, getSyncedActionAnimSpeed());
        float scaled = elapsed * speed;
        if (scaled < 12.0f) {
            return SmoothAnimMath.smoothstep(scaled / 12.0f);
        }
        if (scaled > 40.0f) {
            return SmoothAnimMath.smoothstep((48.0f - scaled) / 8.0f);
        }
        return 1.0f;
    }

    /** Ghi tọa độ gốc đầu nội suy theo {@code partialTick} vào mảng {@code out3} (0 cấp phát Vec3!). */
    public void fillApproxHeadAnchor(int headIdx, float partialTick, double[] out3) {
        int idx = Mth.clamp(headIdx, 0, HEAD_COUNT - 1);
        float[] pivot = HEAD_MODEL_MOUTH_PIVOTS[idx];
        double unitScale = getTotalRenderScale() / 16.0;
        double rad = SmoothAnimMath.rotLerp(partialTick, this.yBodyRotO, this.yBodyRot) * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double sideX = -Math.cos(rad);
        double sideZ = -Math.sin(rad);
        double forwardUnits = -pivot[2];
        out3[0] = SmoothAnimMath.lerp(partialTick, this.xo, this.getX()) + (sideX * pivot[0] + fwdX * forwardUnits) * unitScale;
        out3[1] = SmoothAnimMath.lerp(partialTick, this.yo, this.getY()) + (pivot[1] * unitScale);
        out3[2] = SmoothAnimMath.lerp(partialTick, this.zo, this.getZ()) + (sideZ * pivot[0] + fwdZ * forwardUnits) * unitScale;
    }

    /**
     * Chuyển tọa độ Bedrock model của Hydra sang thế giới thật khớp chính xác 100% với GeckoLib `Ry(180 - yBodyRot)`:
     * - `-modelZ` -> hướng trước `(-sin(yaw), 0, +cos(yaw))`
     * - `+modelX` -> hướng `(-cos(yaw), 0, -sin(yaw))` (đồng bộ cùng phía trái/phải với GeoEntityRenderer!)
     */
    protected Vec3 hydraModelPointToWorld(float modelX, float modelY, float modelZ, double totalRenderScale) {
        double unitScale = totalRenderScale / 16.0;
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double sideX = -Math.cos(rad);
        double sideZ = -Math.sin(rad);
        double forwardUnits = -modelZ;
        return new Vec3(
                this.getX() + (sideX * modelX + fwdX * forwardUnits) * unitScale,
                this.getY() + (modelY * unitScale),
                this.getZ() + (sideZ * modelX + fwdZ * forwardUnits) * unitScale
        );
    }

    /** Tọa độ xấp xỉ ổn định (không phụ thuộc bone client frame trước) dùng làm gốc tính góc ngắm tránh rung giật phản hồi! */
    public Vec3 getApproxHeadAnchorWorldPosition(int headIdx) {
        int idx = Mth.clamp(headIdx, 0, HEAD_COUNT - 1);
        float[] pivot = HEAD_MODEL_MOUTH_PIVOTS[idx];
        return hydraModelPointToWorld(pivot[0], pivot[1], pivot[2], getTotalRenderScale());
    }

    public Vec3 getHeadWorldPosition(int headIdx) {
        int idx = Mth.clamp(headIdx, 0, HEAD_COUNT - 1);
        if (this.level().isClientSide && this.clientHeadPosValid[idx]) {
            if (this.clientHeadPosDirty[idx] || this.clientHeadWorldPositions[idx] == null) {
                this.clientHeadWorldPositions[idx] = new Vec3(this.clientHeadPosX[idx], this.clientHeadPosY[idx], this.clientHeadPosZ[idx]);
                this.clientHeadPosDirty[idx] = false;
            }
            return this.clientHeadWorldPositions[idx];
        }
        float[] pivot = HEAD_MODEL_MOUTH_PIVOTS[idx];
        return hydraModelPointToWorld(pivot[0], pivot[1], pivot[2], getTotalRenderScale());
    }

    /** Tâm hội tụ giữa cả 4 mõm rồng (dùng cho Hội Tụ Hủy Diệt & phản đòn — cao đúng tầm 4 đầu rồng, KHÔNG từ thân!). */
    public Vec3 getFourHeadsConvergencePos() {
        double sx = 0.0, sy = 0.0, sz = 0.0;
        for (int i = 0; i < HEAD_COUNT; i++) {
            Vec3 p = getHeadWorldPosition(i);
            sx += p.x; sy += p.y; sz += p.z;
        }
        return new Vec3(sx * 0.25, sy * 0.25, sz * 0.25).add(getForwardHoriz().scale(1.8));
    }

    public Vec3 getNeckRootWorldPosition(int headIdx) {
        int idx = Mth.clamp(headIdx, 0, HEAD_COUNT - 1);
        float[] pivot = NECK_MODEL_ROOT_PIVOTS[idx];
        return hydraModelPointToWorld(pivot[0], pivot[1], pivot[2], getTotalRenderScale());
    }

    public Vec3 getChestFrontWorldPos() {
        return hydraModelPointToWorld(0.0f, 22.0f, -24.0f, getTotalRenderScale());
    }

    private Vec3 getForwardHoriz() {
        float rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(rad), 0.0, Mth.cos(rad)).normalize();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float eff = getEffectiveScale();
        return this.getBoundingBox().inflate(14.5 * eff, 9.0 * eff, 14.5 * eff);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LargeGeoGroundNavigation(this, level);
    }

    @Override
    protected int getDefaultSpawnEggFloor() { return 15; }

    @Override
    protected Component getStandaloneBossTitle() {
        int stacks = getRegenStacks();
        int alive = getAliveHeadCount();
        String bonus = stacks > 0 ? (" | Tái Sinh +" + (stacks * 15) + "% Tốc") : "";
        return Component.literal("✦ SPIRIT HYDRA — Tứ Thủ Oan Hồn (" + alive + "/" + HEAD_COUNT + " Đầu" + bonus + ") ✦")
                .withStyle(stacks >= 2 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    private void refreshBossTitle() {
        Component title = getStandaloneBossTitle();
        if (title != null) {
            this.setCustomName(title);
            this.bossEvent.setName(title);
        }
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        return createBaseBossAttributes()
                .add(Attributes.MAX_HEALTH, VANILLA_SAFE_MAX_HEALTH_ATTR)
                .add(Attributes.ATTACK_DAMAGE, cfg.twinHeadBiteDamage)
                .add(Attributes.ARMOR, cfg.armor)
                .add(Attributes.ARMOR_TOUGHNESS, cfg.armorToughness)
                .add(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed)
                .add(Attributes.FOLLOW_RANGE, cfg.detectionRadius)
                .add(Attributes.STEP_HEIGHT, cfg.stepHeight)
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
    }

    @Override
    public void configureForFloor(int floor, BlockPos arenaCenter, boolean dungeonBoss) {
        super.configureForFloor(floor, arenaCenter, dungeonBoss);
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        float maxHp = (float) cfg.maxHealth;
        initializeBossHealth(maxHp);
        setBossDefense(cfg.bossDefense);
        initAllHeadPools(maxHp / HEAD_COUNT);
        setAliveHeadsMask(FULL_HEADS_MASK);
        setAttr(Attributes.ATTACK_DAMAGE, cfg.twinHeadBiteDamage);
        setAttr(Attributes.ARMOR, cfg.armor);
        setAttr(Attributes.ARMOR_TOUGHNESS, cfg.armorToughness);
        setAttr(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed);
        setAttr(Attributes.FOLLOW_RANGE, cfg.detectionRadius);
        setAttr(Attributes.STEP_HEIGHT, cfg.stepHeight);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
        setAttr(Attributes.SCALE, 1.0);
        this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);
        refreshBossTitle();
        snapSyncPrevAngles();
    }

    @Override
    protected int computePhase(float hpRatio) { return 1; }

    @Override
    protected void onPhaseTransition(ServerLevel level, int newPhase) {}

    @Override
    public boolean doHurtTarget(Entity target) { return false; }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BossLockGoal(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new HydraChaseGoal(this));
        this.goalSelector.addGoal(7, new SafeLookAtPlayerGoal(this, 64.0f) {
            @Override public boolean canUse() { return getTarget() == null && !isBusyInAction() && super.canUse(); }
            @Override public boolean canContinueToUse() { return getTarget() == null && !isBusyInAction() && super.canContinueToUse(); }
        });
        this.goalSelector.addGoal(8, new SafeRandomLookGoal(this) {
            @Override public boolean canUse() { return getTarget() == null && !isBusyInAction() && super.canUse(); }
            @Override public boolean canContinueToUse() { return getTarget() == null && !isBusyInAction() && super.canContinueToUse(); }
        });

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // =========================================================================
    // VÒNG TICK SERVER CHÍNH: AI, MULTIPART, TÁI SINH, SAO BĂNG & LỬA LINH HỒN
    // =========================================================================
    @Override
    protected void customServerAiStep() {
        if (this.level() instanceof ServerLevel sl) {
            SpiritHydraConfig cfg = SpiritHydraConfig.get();
            this.fallDistance = 0.0f;
            syncBossBarPlayers(sl, cfg.bossBarRadius);
            ensureAndSyncHitboxParts(sl);
            tickPendingMeteors(sl);
            tickActiveFirePatches(sl);
            tickTemporarySoulFires(sl);

            // Đếm lùi nhịp chiến đấu chuẩn Fel (3.0s vật lý & 8.0s ma pháp chỉ đếm sau khi đòn kết thúc!)
            if (this.meleeIntervalTicks > 0 && !isMeleeSkill(getSkillState())) this.meleeIntervalTicks--;
            if (this.magicIntervalTicks > 0 && !isMagicSkill(getSkillState())
                    && getSkillState() != SkillState.HYDRA_REGENERATION) {
                this.magicIntervalTicks--;
            }
            if (this.phalanxCooldownTicks > 0) this.phalanxCooldownTicks--;
            if (this.phalanxReflectDebounceTicks > 0) this.phalanxReflectDebounceTicks--;
            if (this.fangParryCooldownTicks > 0) this.fangParryCooldownTicks--;
            if (this.tailCounterCooldownTicks > 0) this.tailCounterCooldownTicks--;

            int phalanxLeft = this.entityData.get(DATA_PHALANX_TICKS);
            if (phalanxLeft > 0) {
                this.entityData.set(DATA_PHALANX_TICKS, phalanxLeft - 1);
            }

            // Quản lý kết thúc action hiện tại
            if (this.actionTicksRemaining > 0) {
                this.actionTicksRemaining--;
                if (this.actionTicksRemaining <= 0 && getSkillState() != SkillState.DEATH) {
                    if (getSkillState() == SkillState.HYDRA_REGENERATION) {
                        this.entityData.set(DATA_REGEN_HEAD_INDEX, -1);
                        refreshBossTitle();
                    }
                    if (getSkillState() == SkillState.QUAD_SOUL_FLAME_ROAR
                            || getSkillState() == SkillState.CONVERGENCE_SOUL_BEAM) {
                        clearFlameRoarTargets();
                    }
                    this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
                    this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
                }
            } else if (getSkillState() != SkillState.IDLE && getSkillState() != SkillState.DEATH) {
                // Failsafe chống kẹt SkillState (vd sau reload thế giới)
                this.entityData.set(DATA_REGEN_HEAD_INDEX, -1);
                this.entityData.set(DATA_PHALANX_TICKS, 0);
                this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
                this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
            }

            // Kiểm tra Tái Sinh Đầu Rồng mỗi mốc mất 25% máu (75% / 50% / 25%)!
            if (this.isAlive() && !this.isSpawningIn() && getSkillState() != SkillState.HYDRA_REGENERATION) {
                checkRegenerationTrigger(sl);
            }

            LivingEntity curTarget = this.getTarget();
            boolean inCombat = (curTarget != null && curTarget.isAlive())
                    || isBusyInAction()
                    || this.getDeltaMovement().horizontalDistanceSqr() > 0.004;
            if (inCombat) {
                if (isSleeping()) setSleeping(false);
                this.sleepIdleTicks = 0;
            } else if (!this.isSpawningIn() && this.isAlive()) {
                this.sleepIdleTicks++;
                if (this.sleepIdleTicks >= 80 && !isSleeping()) {
                    setSleeping(true);
                }
            }

            if (!this.isSpawningIn() && this.isAlive() && curTarget != null && curTarget.isAlive()) {
                SkillState st = getSkillState();
                // Chỉ xoay mượt khi đứng dùng chiêu cần bám hướng (không tranh quyền xoay với HydraMoveControl lúc đang đi bộ!)
                if (st == SkillState.PHALANX_WALL || st == SkillState.CONVERGENCE_SOUL_BEAM) {
                    smoothRotateToward(curTarget.position().subtract(this.position()), 5.5f, 1.0f);
                } else if (st == SkillState.QUAD_SOUL_FLAME_ROAR) {
                    smoothRotateToward(curTarget.position().subtract(this.position()), 4.2f, 1.0f);
                }
                if (st == SkillState.IDLE && this.actionTicksRemaining <= 0) {
                    decideNextCombatAction(sl, curTarget);
                }
            } else {
                this.entityData.set(DATA_SLITHERING, false);
            }
        }

        this.skillCooldown = 200;
        super.customServerAiStep();
    }

    @Override
    protected int executeBossSkill(ServerLevel level, LivingEntity target) {
        return 9999; // Toàn bộ AI & kỹ năng điều phối qua bộ chọn 6 cận chiến + 8 kỹ năng đặc biệt ở trên
    }

    private void beginAction(SkillState state, int baseDurationTicks) {
        if (state != SkillState.QUAD_SOUL_FLAME_ROAR) {
            clearFlameRoarTargets();
        }
        float speed = HydraAttackTiming.getAnimSpeed(state, getRegenStacks());
        int scaledDuration = Math.max(8, Math.round(baseDurationTicks / speed));
        recordSkillUsedInBag(state);
        setSleeping(false);
        this.entityData.set(DATA_SLITHERING, false);
        this.entityData.set(DATA_SKILL_STATE, state.id);
        this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
        this.entityData.set(DATA_ACTION_ANIM_SPEED, speed);
        this.actionTicksRemaining = scaledDuration;
        this.getNavigation().stop();
        startCastAnimation(state.id, scaledDuration);
    }

    private void recordSkillUsedInBag(SkillState state) {
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        if (isMagicSkill(state)) {
            this.remainingMagicSkills.remove(state);
            this.usedMagicInCycle.add(state);
            this.lastMagicSkill = state;
            this.magicIntervalTicks = cfg.magicSkillIntervalTicks; // Đúng 8.0s (160 ticks)
        } else if (isMeleeSkill(state)) {
            SkillState key = normalizeMeleeBagKey(state);
            this.remainingMeleeSkills.remove(key);
            this.usedMeleeInCycle.add(key);
            this.lastMeleeSkill = key;
            double speedMult = 1.0 + getRegenStacks() * cfg.regenSpeedBonusPerStack;
            this.meleeIntervalTicks = Math.max(42, (int) Math.round(cfg.meleeAttackIntervalTicks / speedMult));
        }
    }

    private void faceTargetImmediate(LivingEntity target) {
        Vec3 diff = target.position().subtract(this.position());
        if (diff.horizontalDistanceSqr() > 1e-4) {
            // Xoay cung ngắn nhất tối đa 28°/lần (đồng bộ prev*) tránh giật quay vòng đột ngột trên client!
            smoothRotateToward(diff, 28.0f, 1.0f);
        }
    }

    // =========================================================================
    // BỘ ĐIỀU PHỐI XOAY VÒNG KHÔNG LẶP (5.0s PHÉP / 1.4s VẬT LÝ — TẦM 2.5x!)
    // =========================================================================
    private void decideNextCombatAction(ServerLevel level, LivingEntity target) {
        Vec3 toT = target.position().subtract(this.position());
        double dist = Math.hypot(toT.x, toT.z);
        Vec3 fwd = getForwardHoriz();
        Vec3 toHoriz = dist > 1e-4 ? new Vec3(toT.x / dist, 0.0, toT.z / dist) : fwd;
        double dot = fwd.x * toHoriz.x + fwd.z * toHoriz.z;
        // crossY = fwd.x * toHoriz.z - fwd.z * toHoriz.x (>0: bên trái, <0: bên phải)
        double cross = fwd.x * toHoriz.z - fwd.z * toHoriz.x;
        double absCross = Math.abs(cross);

        // 1. Ưu tiên 7 Kỹ Năng Ma Pháp Đặc Biệt khi đủ nhịp 5.0s (tầm 0–40 blocks, xoay vòng hết mới lặp!)
        if (this.magicIntervalTicks <= 0 && dist <= 40.0) {
            SkillState chosenMagic = pickNextMagicSkill(dist);
            if (chosenMagic != SkillState.IDLE) {
                faceTargetImmediate(target);
                dispatchAction(level, chosenMagic, target, cross);
                this.meleeIntervalTicks = Math.max(this.meleeIntervalTicks, 36);
                return;
            }
        }

        // 2. 6 Đòn Đánh Thường Cận Chiến (tầm 0–20 blocks theo góc trước/sườn/sau, xoay vòng đủ 6 đòn không lặp!)
        if (this.meleeIntervalTicks <= 0 && dist <= 20.0) {
            SkillState chosenMelee = pickNextMeleeSkill(dist, dot, absCross);
            if (chosenMelee != SkillState.IDLE) {
                if (chosenMelee == SkillState.SWEEPING_FANG_WHIP_L && cross < 0.0) {
                    chosenMelee = SkillState.SWEEPING_FANG_WHIP_R;
                }
                if (chosenMelee != SkillState.COLOSSAL_TAIL_SWEEP && chosenMelee != SkillState.SPIKED_TAIL_SLAM) {
                    faceTargetImmediate(target);
                }
                dispatchAction(level, chosenMelee, target, cross);
            }
        }
    }

    private void shuffleSkillList(List<SkillState> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            SkillState tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    private SkillState pickFromCycleBag(List<SkillState> bag, Set<SkillState> usedInCycle,
                                        List<SkillState> fullPool, List<SkillState> eligibleNow,
                                        SkillState lastUsed, @Nullable SkillState preferred) {
        if (eligibleNow.isEmpty()) return SkillState.IDLE;

        for (SkillState s : fullPool) {
            if (!usedInCycle.contains(s) && !bag.contains(s)) {
                bag.add(this.random.nextInt(bag.size() + 1), s);
            }
        }

        if (preferred != null && bag.contains(preferred) && eligibleNow.contains(preferred)) {
            return preferred;
        }
        for (SkillState s : bag) {
            if (eligibleNow.contains(s)) {
                return s;
            }
        }

        // Hết toàn bộ chiêu hợp lệ trong vòng hiện tại -> mở vòng lặp mới với thứ tự ngẫu nhiên!
        usedInCycle.clear();
        bag.clear();
        bag.addAll(fullPool);
        shuffleSkillList(bag);

        if (preferred != null && eligibleNow.contains(preferred) && (preferred != lastUsed || eligibleNow.size() <= 1)) {
            return preferred;
        }
        if (eligibleNow.size() > 1) {
            for (SkillState s : bag) {
                if (eligibleNow.contains(s) && s != lastUsed) {
                    return s;
                }
            }
        }
        for (SkillState s : bag) {
            if (eligibleNow.contains(s)) {
                return s;
            }
        }
        return eligibleNow.get(0);
    }

    private SkillState pickNextMagicSkill(double dist) {
        List<SkillState> eligible = new ArrayList<>();
        if (dist <= FLAME_ROAR_SCAN_RADIUS) eligible.add(SkillState.QUAD_SOUL_FLAME_ROAR);
        if (dist <= 34.0) eligible.add(SkillState.ABYSSAL_SOUL_PRISON);
        if (dist <= 40.0) eligible.add(SkillState.SOULFIRE_METEOR_BARRAGE);
        if (dist >= 4.0 && dist <= 40.0) eligible.add(SkillState.CONVERGENCE_SOUL_BEAM);
        if (dist <= 22.0) eligible.add(SkillState.QUAD_SLAM_SHOCKWAVE);
        if (dist >= 5.0 && dist <= 30.0) eligible.add(SkillState.SOUL_CHAIN_SNARE);
        if (dist <= 16.0) eligible.add(SkillState.MAELSTROM_NECK_SPIN);

        return pickFromCycleBag(this.remainingMagicSkills, this.usedMagicInCycle,
                ALL_MAGIC_SKILLS, eligible, this.lastMagicSkill, null);
    }

    private SkillState pickNextMeleeSkill(double dist, double dot, double absCross) {
        List<SkillState> eligible = new ArrayList<>();
        if (dist <= 13.0) eligible.add(SkillState.TWIN_HEAD_BITE);
        if (dist <= 14.0) eligible.add(SkillState.SWEEPING_FANG_WHIP_L);
        if (dist <= 15.5) eligible.add(SkillState.QUAD_SPEAR_THRUST);
        if (dist <= 18.0) eligible.add(SkillState.COLOSSAL_TAIL_SWEEP);
        if (dist >= 6.0 && dist <= 20.0) eligible.add(SkillState.SPIKED_TAIL_SLAM);
        if (dist <= 9.5) eligible.add(SkillState.SOUL_PINCER_CLAMP);

        SkillState preferred = null;
        if (dot < -0.15) {
            if (dist >= 10.0 && dist <= 20.0) preferred = SkillState.SPIKED_TAIL_SLAM;
            else if (dist <= 18.0) preferred = SkillState.COLOSSAL_TAIL_SWEEP;
        } else if (absCross > 0.48 && dist <= 13.5) {
            preferred = SkillState.SWEEPING_FANG_WHIP_L;
        } else if (dist <= 8.5 && dot > 0.20) {
            preferred = SkillState.SOUL_PINCER_CLAMP;
        } else if (dist >= 6.5 && dist <= 14.5 && dot > 0.25) {
            preferred = SkillState.QUAD_SPEAR_THRUST;
        }

        return pickFromCycleBag(this.remainingMeleeSkills, this.usedMeleeInCycle,
                ALL_MELEE_SKILLS, eligible, this.lastMeleeSkill, preferred);
    }

    private void dispatchAction(ServerLevel level, SkillState state, LivingEntity target, double cross) {
        switch (state) {
            case TWIN_HEAD_BITE -> performTwinHeadBite(level, target);
            case SWEEPING_FANG_WHIP_L -> performSweepingFangWhip(level, target, true);
            case SWEEPING_FANG_WHIP_R -> performSweepingFangWhip(level, target, false);
            case QUAD_SPEAR_THRUST -> performQuadSpearThrust(level, target);
            case COLOSSAL_TAIL_SWEEP -> performColossalTailSweep(level, target);
            case SPIKED_TAIL_SLAM -> performSpikedTailSlam(level, target);
            case SOUL_PINCER_CLAMP -> performSoulPincerClamp(level, target);
            case QUAD_SOUL_FLAME_ROAR -> performQuadSoulFlameRoar(level, target);
            case ABYSSAL_SOUL_PRISON -> performAbyssalSoulPrison(level, target);
            case SOULFIRE_METEOR_BARRAGE -> performSoulfireMeteorBarrage(level, target);
            case CONVERGENCE_SOUL_BEAM -> performConvergenceSoulBeam(level, target);
            case QUAD_SLAM_SHOCKWAVE -> performQuadSlamShockwave(level);
            case SOUL_CHAIN_SNARE -> performSoulChainSnare(level, target);
            case MAELSTROM_NECK_SPIN -> performMaelstromNeckSpin(level);
            default -> {}
        }
    }

    private int scaleDelay(int baseTick, SkillState state) {
        float speed = HydraAttackTiming.getAnimSpeed(state, getRegenStacks());
        return Math.max(1, Math.round(baseTick / speed));
    }

    // =========================================================================
    // III. 6 ĐÒN ĐÁNH THƯỜNG CẬN CHIẾN (AIM CHUẨN MỤC TIÊU + GÂY LAN DIỆN RỘNG!)
    // =========================================================================

    /** 1. Song Đầu Liên Phệ (Twin-Head Alternate Bite): 0–14b chính diện, 2 nhịp cắn liên tiếp aim thẳng mục tiêu! */
    private void performTwinHeadBite(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.TWIN_HEAD_BITE, 19);
        float dmg = SpiritHydraConfig.get().twinHeadBiteDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 1.8f, 1.05f);

        // Nhịp 1 (0.40s = 8t): Đầu giữa trái (head 2) lao tới cắn sập hàm theo hướng thực tế của mục tiêu
        scheduleAction(scaleDelay(8, SkillState.TWIN_HEAD_BITE), null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 aim = horizontalAimToward(target, getForwardHoriz());
            double biteDist = (target != null && target.isAlive())
                    ? Mth.clamp(Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()), 2.5, 9.5)
                    : 7.2;
            Vec3 bitePos = this.position().add(aim.scale(biteDist)).add(0, 2.0, 0);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_BITE_SLASH, bitePos, aim, 6.8f, 0);
            level.playSound(null, BlockPos.containing(bitePos), ModSounds.HYDRA_BITE, SoundSource.HOSTILE, 2.2f, 0.96f);
            damageOrientedBox(level, this.position(), aim, 8.5, 6.5, 14.5, dmg, 0.50, 0.18, false, false);
        });

        // Nhịp 2 (0.65s = 13t): Đầu giữa phải (head 3) cắn bồi phát thứ 2 (xóa i-frame nhịp 1 -> không bị nuốt dame!)
        scheduleAction(scaleDelay(13, SkillState.TWIN_HEAD_BITE), null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 aim = horizontalAimToward(target, getForwardHoriz());
            double biteDist = (target != null && target.isAlive())
                    ? Mth.clamp(Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()), 2.5, 10.0)
                    : 7.6;
            Vec3 bitePos = this.position().add(aim.scale(biteDist)).add(0, 2.0, 0);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_BITE_SLASH, bitePos, aim, 7.0f, 1);
            level.playSound(null, BlockPos.containing(bitePos), ModSounds.HYDRA_BITE, SoundSource.HOSTILE, 2.4f, 0.84f);
            damageOrientedBox(level, this.position(), aim, 9.0, 6.5, 15.0, dmg, 0.85, 0.26, false, true);
        });
    }

    /** 2. Hoành Tảo Độc Nha (Sweeping Fang Whip): đầu ngoài quật ngang cung 160° aim chuẩn mục tiêu, hất lan vào giữa! */
    private void performSweepingFangWhip(ServerLevel level, @Nullable LivingEntity target, boolean leftSide) {
        SkillState st = leftSide ? SkillState.SWEEPING_FANG_WHIP_L : SkillState.SWEEPING_FANG_WHIP_R;
        beginAction(st, 20);
        float dmg = SpiritHydraConfig.get().sweepingFangWhipDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_BITE, SoundSource.HOSTILE, 1.9f, 1.12f);

        scheduleAction(scaleDelay(10, st), null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 aim = horizontalAimToward(target, getForwardHoriz());
            Vec3 origin = this.position().add(0, 1.8, 0);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_FANG_WHIP_ARC,
                    origin, aim, 14.0f, leftSide ? 0 : 1);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.4f, 0.82f);

            // Hất văng mọi mục tiêu trong cung 160° vào trung tâm trước ngực Hydra!
            Vec3 centerInFront = this.position().add(aim.scale(5.5));
            AABB box = new AABB(this.getX() - 14.5, this.getY() - 2.5, this.getZ() - 14.5,
                    this.getX() + 14.5, this.getY() + 6.5, this.getZ() + 14.5);
            double cosLimit = Math.cos(Math.toRadians(80.0)); // cung 160°
            for (LivingEntity victim : getHostileTargets(level, box)) {
                Vec3 rel = victim.position().subtract(this.position());
                double h = Math.hypot(rel.x, rel.z);
                if (h > 14.5) continue;
                if (h > 3.2) {
                    double dot = (rel.x * aim.x + rel.z * aim.z) / h;
                    if (dot < cosLimit) continue;
                }
                victim.hurt(this.damageSources().mobAttack(this), dmg);
                Vec3 pullIn = centerInFront.subtract(victim.position());
                double ph = Math.max(0.2, Math.hypot(pullIn.x, pullIn.z));
                victim.setDeltaMovement((pullIn.x / ph) * 1.15, 0.34, (pullIn.z / ph) * 1.15);
                victim.hurtMarked = true;
            }
        });
    }

    /** 3. Tứ Thủ Xuyên Tâm (Quad-Spear Thrust): 4 đầu thu cổ -> phóng đồng loạt đâm hội tụ thẳng vào mục tiêu (0–16b)! */
    private void performQuadSpearThrust(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.QUAD_SPEAR_THRUST, 23);
        float dmg = SpiritHydraConfig.get().quadSpearThrustDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 2.2f, 0.88f);

        scheduleAction(scaleDelay(11, SkillState.QUAD_SPEAR_THRUST), null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 aim = horizontalAimToward(target, getForwardHoriz());
            double focusDist = (target != null && target.isAlive())
                    ? Mth.clamp(Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()), 3.0, 15.0)
                    : 11.5;
            double focusY = (target != null && target.isAlive())
                    ? (target.getY() + target.getBbHeight() * 0.5) : (this.getY() + 1.8);
            Vec3 focusPoint = new Vec3(this.getX() + aim.x * focusDist, focusY, this.getZ() + aim.z * focusDist);
            for (int i = 0; i < HEAD_COUNT; i++) {
                Vec3 start = getHeadWorldPosition(i);
                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_QUAD_SPEAR_THRUST,
                        start, focusPoint.subtract(start), 15.0f, i);
            }
            level.playSound(null, BlockPos.containing(focusPoint), SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 2.5f, 0.72f);
            level.playSound(null, BlockPos.containing(focusPoint), ModSounds.HYDRA_BITE, SoundSource.HOSTILE, 2.4f, 0.78f);
            damageOrientedBox(level, this.position(), aim, 9.0, 7.0, 16.5, dmg, 1.05, 0.30, false, false);
        });
    }

    /** 4. Cự Vĩ Quét Ngang (Colossal Tail Sweep): quét đuôi cung 250° aim chuẩn hướng mục tiêu (0–18.8b)! */
    private void performColossalTailSweep(ServerLevel level, @Nullable LivingEntity target) {
        beginAction(SkillState.COLOSSAL_TAIL_SWEEP, 22);
        float dmg = SpiritHydraConfig.get().colossalTailSweepDamage;
        level.playSound(null, this.blockPosition(), ModSounds.CINDER_WING_SWEEP, SoundSource.HOSTILE, 2.2f, 0.70f);

        scheduleAction(scaleDelay(12, SkillState.COLOSSAL_TAIL_SWEEP), null, () -> {
            if (!this.isAlive()) return;
            Vec3 sweepDir = horizontalAimToward(target, getForwardHoriz().scale(-1.0));
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_TAIL_SWEEP_ARC,
                    this.position().add(0, 1.0, 0), sweepDir, 18.8f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.6f, 0.62f);
            damageFan(level, this.position(), sweepDir, 18.8, 125.0, dmg, 1.45, 0.50, false);
        });
    }

    /** 5. Thiết Vĩ Giáng Đỉnh (Spiked Tail Slam): nhấc đuôi quật thẳng xuống vị trí mục tiêu (2–20b), nổ lan r=8.8b! */
    private void performSpikedTailSlam(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.SPIKED_TAIL_SLAM, 23);
        float dmg = SpiritHydraConfig.get().spikedTailSlamDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_AMBIENT, SoundSource.HOSTILE, 2.0f, 0.68f);

        scheduleAction(scaleDelay(13, SkillState.SPIKED_TAIL_SLAM), null, () -> {
            if (!this.isAlive()) return;
            Vec3 slamDir = horizontalAimToward(target, getForwardHoriz().scale(-1.0));
            double slamDist = 14.5;
            double impactY = this.getY();
            if (target != null && target.isAlive()) {
                double d = Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ());
                slamDist = Mth.clamp(d, 2.0, 20.0);
                impactY = target.getY();
            }
            Vec3 impact = new Vec3(this.getX() + slamDir.x * slamDist, impactY, this.getZ() + slamDir.z * slamDist);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_TAIL_SLAM_CRACK,
                    impact.add(0, 0.1, 0), slamDir, 10.5f, 0);
            ModNetworking.sendShakeNearby(level, impact, 48.0, 1.85f, 14);
            level.playSound(null, BlockPos.containing(impact), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.2f, 0.72f);
            damageRadius(level, impact, 8.8, dmg, 1.10, 0.55, false);
        });
    }

    /** 6. Gọng Kìm Oan Hồn (Soul Pincer Clamp): 2 đầu ngoài mở rộng rồi kẹp ập nát đúng vào mục tiêu (0–9.5b) + Stun 0.8s! */
    private void performSoulPincerClamp(ServerLevel level, @Nullable LivingEntity target) {
        beginAction(SkillState.SOUL_PINCER_CLAMP, 20);
        float dmg = SpiritHydraConfig.get().soulPincerClampDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 2.0f, 0.92f);

        scheduleAction(scaleDelay(10, SkillState.SOUL_PINCER_CLAMP), null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 aim = horizontalAimToward(target, getForwardHoriz());
            double clampDist = (target != null && target.isAlive())
                    ? Mth.clamp(Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()), 0.5, 9.5)
                    : 5.5;
            Vec3 clampCenter = this.position().add(aim.scale(clampDist)).add(0, 1.5, 0);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_PINCER_CLAMP, clampCenter, aim, 6.8f, 0);
            level.playSound(null, BlockPos.containing(clampCenter), ModSounds.HYDRA_BITE, SoundSource.HOSTILE, 2.6f, 0.68f);
            level.playSound(null, BlockPos.containing(clampCenter), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.4f, 0.82f);

            AABB box = new AABB(clampCenter.x - 6.2, this.getY() - 2.5, clampCenter.z - 6.2,
                    clampCenter.x + 6.2, this.getY() + 6.0, clampCenter.z + 6.2);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                if (Math.hypot(victim.getX() - clampCenter.x, victim.getZ() - clampCenter.z) <= 6.2) {
                    victim.hurt(this.damageSources().mobAttack(this), dmg);
                    // Choáng Stun 0.8s (16 ticks)!
                    victim.setDeltaMovement(0.0, Math.min(0.0, victim.getDeltaMovement().y), 0.0);
                    victim.hurtMarked = true;
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 16, 6, false, true, true));
                    victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 16, 4, false, true, true));
                    if (victim instanceof Player p && !p.getMainHandItem().isEmpty()) {
                        p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), 16);
                    }
                }
            }
        });
    }

    // =========================================================================
    // IV. 8 KỸ NĂNG ĐẶC BIỆT (VÒNG PHÉP 2D FAIRY TAIL & LỬA LINH HỒN)
    // =========================================================================

    /**
     * Skill 1: Tứ Long Oan Hồn Hống (Quad Soul-Flame Roar — 2.40s):
     * - Quét toàn bộ người chơi / mục tiêu hợp lệ trong bán kính 38 blocks, ưu tiên gần nhất -> chia `targets.get(i % targets.size())`
     *   (1 người -> 4 đầu hội tụ thẳng 1 người; nhiều người -> tự chia đều từng đầu!).
     * - Point-Blank 3D Tracking: tính vector 3D trực tiếp từ `mouthPos[i]` đến tâm thân mục tiêu (KHÔNG khóa Pitch = 0°!),
     *   cập nhật liên tục góc 4 vòng phép Fairy Tail 2D + 4 luồng lửa 35b + xoay cổ/đầu client -> bắn trúng cả khi áp sát ngay chân boss!
     */
    private void performQuadSoulFlameRoar(ServerLevel level, LivingEntity primaryTarget) {
        beginAction(SkillState.QUAD_SOUL_FLAME_ROAR, 48);
        float tickDmg = SpiritHydraConfig.get().quadFlameTickDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 3.0f, 0.72f);

        // 1. Quét toàn bộ mục tiêu trong bán kính 38 blocks, ưu tiên người chơi và sắp xếp gần nhất trước!
        assignFlameRoarTargets(level, primaryTarget);

        // 2. Từ 0.35s (7t) đến 2.00s (40t): liên tục cập nhật 4 vòng phép 2D Fairy Tail bám sát trước mõm hướng thẳng tới mục tiêu!
        for (int t = 7; t <= 40; t += 2) {
            final int curT = t;
            scheduleAction(curT, null, () -> {
                if (!this.isAlive() || getSkillState() != SkillState.QUAD_SOUL_FLAME_ROAR) return;
                if (curT == 7) {
                    level.playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0f, 1.20f);
                }
                Vec3 fallbackFwd = getForwardHoriz();
                for (int i = 0; i < HEAD_COUNT; i++) {
                    LivingEntity headTarget = resolveFlameRoarTargetForHead(level, i, primaryTarget);
                    Vec3 mouth = getHeadWorldPosition(i);
                    Vec3 dir = computeFlameAimDirection(mouth, headTarget, fallbackFwd);
                    Vec3 circlePos = mouth.add(dir.scale(1.65));
                    ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_FLAME_ROAR_CIRCLE,
                            circlePos, dir, 3.4f, packBossHeadAux(this.getId(), i));
                }
            });
        }

        // 3. Từ 0.70s–2.00s (14t..40t): 4 luồng lửa xanh linh hồn (35 blocks) khóa bám mục tiêu 3D kể cả đứng ngay dưới chân boss!
        for (int t = 14; t <= 40; t += 2) {
            final int curT = t;
            scheduleAction(curT, null, () -> {
                if (!this.isAlive() || getSkillState() != SkillState.QUAD_SOUL_FLAME_ROAR) return;
                Vec3 fallbackFwd = getForwardHoriz();
                Set<UUID> hitThisPulse = new HashSet<>();

                for (int i = 0; i < HEAD_COUNT; i++) {
                    LivingEntity headTarget = resolveFlameRoarTargetForHead(level, i, primaryTarget);
                    Vec3 mouth = getHeadWorldPosition(i);
                    Vec3 dir = computeFlameAimDirection(mouth, headTarget, fallbackFwd);

                    // Raycast tìm điểm va chạm mặt đất / tường để lửa chạm đất đúng chân mục tiêu khi bắn chúi cận chiến!
                    Vec3 rawEnd = mouth.add(dir.scale(FLAME_ROAR_BEAM_RANGE));
                    HitResult groundHit = level.clip(new ClipContext(
                            mouth, rawEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                    double beamLen = FLAME_ROAR_BEAM_RANGE;
                    Vec3 impactPos = null;
                    if (groundHit.getType() == HitResult.Type.BLOCK) {
                        impactPos = groundHit.getLocation();
                        beamLen = Math.min(FLAME_ROAR_BEAM_RANGE, mouth.distanceTo(impactPos) + 1.6);
                    }

                    ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_FLAME_ROAR_STREAM,
                            mouth.add(dir.scale(1.1)), dir, (float) beamLen, packBossHeadAux(this.getId(), i));

                    if ((curT - 14) % 4 == 0) {
                        Vec3 segEnd = mouth.add(dir.scale(beamLen));
                        double minX = Math.min(mouth.x, segEnd.x) - 3.0;
                        double minY = Math.min(mouth.y, segEnd.y) - 3.0;
                        double minZ = Math.min(mouth.z, segEnd.z) - 3.0;
                        double maxX = Math.max(mouth.x, segEnd.x) + 3.0;
                        double maxY = Math.max(mouth.y, segEnd.y) + 3.0;
                        double maxZ = Math.max(mouth.z, segEnd.z) + 3.0;
                        AABB beamBounds = new AABB(minX, minY, minZ, maxX, maxY, maxZ);

                        // Kiểm tra khoảng cách hình học chính xác tới đoạn tia 3D -> đánh trúng 100% ở mọi cự ly kể cả 0 blocks sát chân!
                        for (LivingEntity v : getHostileTargets(level, beamBounds)) {
                            Vec3 vCenter = v.position().add(0.0, v.getBbHeight() * 0.55, 0.0);
                            Vec3 vFeet = v.position().add(0.0, 0.30, 0.0);
                            double distSq = Math.min(
                                    distanceToSegmentSqr(vCenter, mouth, segEnd),
                                    distanceToSegmentSqr(vFeet, mouth, segEnd));
                            if (distSq <= 2.45 * 2.45 && hitThisPulse.add(v.getUUID())) {
                                KatanaCombatHandler.runUnparryableMagic(() ->
                                        v.hurt(this.damageSources().mobAttack(this), tickDmg));
                                v.igniteForSeconds(4);
                            }
                        }

                        // Đặt block lửa tạm thời + cụm lửa 1x1 đúng ngay vị trí luồng lửa quét chạm mặt cỏ / dưới chân mục tiêu!
                        if (i % 2 == ((curT / 4) % 2)) {
                            Vec3 fireSpot;
                            if (impactPos != null) {
                                fireSpot = impactPos;
                            } else if (headTarget != null && headTarget.isAlive()) {
                                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                        Mth.floor(headTarget.getX()), Mth.floor(headTarget.getZ()));
                                fireSpot = new Vec3(headTarget.getX(), gy, headTarget.getZ());
                            } else {
                                double gDist = 6.0 + this.random.nextDouble() * 22.0;
                                Vec3 gPt = mouth.add(dir.scale(gDist));
                                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                        Mth.floor(gPt.x), Mth.floor(gPt.z));
                                fireSpot = new Vec3(gPt.x, gy, gPt.z);
                            }
                            igniteTemporarySoulFire(level, BlockPos.containing(fireSpot), 100);
                            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_SOUL_FIRE_PATCH,
                                    fireSpot, Vec3.ZERO, 2.2f, 90);
                        }
                    }
                }
                if ((curT - 14) % 6 == 0) {
                    level.playSound(null, this.blockPosition(), ModSounds.HYDRA_BREATH, SoundSource.HOSTILE, 2.2f, 0.78f);
                }
            });
        }
    }

    /** Quét tất cả mục tiêu hợp lệ trong bán kính 38 blocks (ưu tiên Player, sắp xếp gần nhất trước) và chia đều cho 4 đầu (`i % size`). */
    private List<LivingEntity> scanFlameRoarTargets(ServerLevel level, @Nullable LivingEntity primaryTarget) {
        AABB scanBox = this.getBoundingBox().inflate(FLAME_ROAR_SCAN_RADIUS, 24.0, FLAME_ROAR_SCAN_RADIUS);
        double maxDistSq = FLAME_ROAR_SCAN_RADIUS * FLAME_ROAR_SCAN_RADIUS;
        List<LivingEntity> candidates = new ArrayList<>();
        for (LivingEntity e : getHostileTargets(level, scanBox)) {
            if (e.distanceToSqr(this) <= maxDistSq) {
                candidates.add(e);
            }
        }
        if (candidates.isEmpty() && primaryTarget != null && primaryTarget.isAlive()
                && primaryTarget.distanceToSqr(this) <= (FLAME_ROAR_SCAN_RADIUS + 6.0) * (FLAME_ROAR_SCAN_RADIUS + 6.0)) {
            candidates.add(primaryTarget);
        }
        // Nếu có người chơi thật trong tầm 38 blocks -> ưu tiên phân bổ 4 đầu cho nhóm người chơi (tránh mob rác chiếm mất đầu!)
        List<LivingEntity> players = new ArrayList<>();
        for (LivingEntity e : candidates) {
            if (e instanceof Player) {
                players.add(e);
            }
        }
        List<LivingEntity> pool = players.isEmpty() ? candidates : players;
        pool.sort((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)));
        return pool;
    }

    private void assignFlameRoarTargets(ServerLevel level, @Nullable LivingEntity primaryTarget) {
        List<LivingEntity> targets = scanFlameRoarTargets(level, primaryTarget);
        if (targets.isEmpty()) {
            clearFlameRoarTargets();
            return;
        }
        for (int i = 0; i < HEAD_COUNT; i++) {
            LivingEntity assigned = targets.get(i % targets.size());
            this.flameRoarAssignedUuids[i] = assigned.getUUID();
            setFlameRoarTargetId(i, assigned.getId());
        }
    }

    @Nullable
    private LivingEntity resolveFlameRoarTargetForHead(ServerLevel level, int headIdx, @Nullable LivingEntity primaryTarget) {
        UUID assignedId = this.flameRoarAssignedUuids[headIdx];
        if (assignedId != null) {
            Entity ent = level.getEntity(assignedId);
            if (ent instanceof LivingEntity le && le.isAlive()
                    && !(le instanceof Player p && (p.isCreative() || p.isSpectator()))
                    && le.distanceToSqr(this) <= (FLAME_ROAR_SCAN_RADIUS + 8.0) * (FLAME_ROAR_SCAN_RADIUS + 8.0)) {
                if (getFlameRoarTargetId(headIdx) != le.getId()) {
                    setFlameRoarTargetId(headIdx, le.getId());
                }
                return le;
            }
        }
        // Mục tiêu cũ đã chết hoặc ra khỏi tầm -> tự động tái phân bổ sang mục tiêu hợp lệ còn lại trong 38 blocks!
        List<LivingEntity> refreshed = scanFlameRoarTargets(level, primaryTarget);
        if (!refreshed.isEmpty()) {
            LivingEntity next = refreshed.get(headIdx % refreshed.size());
            this.flameRoarAssignedUuids[headIdx] = next.getUUID();
            setFlameRoarTargetId(headIdx, next.getId());
            return next;
        }
        this.flameRoarAssignedUuids[headIdx] = null;
        setFlameRoarTargetId(headIdx, -1);
        return (primaryTarget != null && primaryTarget.isAlive()) ? primaryTarget : null;
    }

    /** Tính vector hướng 3D trực tiếp từ tọa độ mõm `mouth` tới tâm thân/ngực mục tiêu (không kẹp góc ngang!). */
    private static Vec3 computeFlameAimDirection(Vec3 mouth, @Nullable LivingEntity target, Vec3 fallbackFwd) {
        if (target != null && target.isAlive()) {
            Vec3 targetPos = target.position().add(0.0, Math.max(0.5, target.getBbHeight() * 0.55), 0.0);
            Vec3 delta = targetPos.subtract(mouth);
            if (delta.lengthSqr() > 1e-4) {
                return delta.normalize();
            }
        }
        return new Vec3(fallbackFwd.x, -0.18, fallbackFwd.z).normalize();
    }

    /** Bình phương khoảng cách ngắn nhất từ điểm P tới đoạn thẳng AB trong không gian 3D. */
    private static double distanceToSegmentSqr(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double abLenSq = ab.lengthSqr();
        if (abLenSq < 1e-6) return p.distanceToSqr(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / abLenSq, 0.0, 1.0);
        Vec3 closest = a.add(ab.scale(t));
        return p.distanceToSqr(closest);
    }

    /** Skill 2: Ma Pháp Trận Băng Ngục (Abyssal Soul Prison — 1.50s): đại ma pháp trận r=12b -> 0.6s sau trồi gai pha lê trói chân! */
    private void performAbyssalSoulPrison(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.ABYSSAL_SOUL_PRISON, 30);
        float dmg = SpiritHydraConfig.get().abyssalPrisonDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 2.6f, 0.68f);

        final Vec3 targetPos = target.isAlive() ? target.position() : this.position().add(getForwardHoriz().scale(12.0));

        // 0.55s (11t): 2 đầu ngoài đập cằm xuống đất -> bung đại ma pháp trận 2D Fairy Tail màu xanh băng r=12b dưới chân mục tiêu!
        scheduleAction(11, null, () -> {
            if (!this.isAlive()) return;
            Vec3 centerRaw = target.isAlive() ? target.position() : targetPos;
            int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(centerRaw.x), Mth.floor(centerRaw.z));
            Vec3 groundCenter = new Vec3(centerRaw.x, gy, centerRaw.z);

            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_PRISON_CIRCLE,
                    groundCenter, Vec3.ZERO, 12.0f, 0);
            ModNetworking.sendShakeNearby(level, groundCenter, 46.0, 1.8f, 14);
            level.playSound(null, BlockPos.containing(groundCenter), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 2.4f, 0.65f);
            level.playSound(null, BlockPos.containing(groundCenter), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.2f, 0.90f);

            // Đúng 0.60s (12t) sau: từ 8 đỉnh ngôi sao + tâm vòng phép trồi lên các cột gai pha lê xanh đen đâm xuyên & trói chân!
            scheduleAction(12, null, () -> {
                if (!this.isAlive()) return;
                level.playSound(null, BlockPos.containing(groundCenter), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.6f, 0.66f);
                ModNetworking.sendShakeNearby(level, groundCenter, 46.0, 2.0f, 12);

                // 8 đỉnh ngôi sao ngoài (r=9.2b) + 6 cột trong (r=4.2b)
                for (int i = 0; i < 14; i++) {
                    double ang = (i < 8) ? (Math.PI * 2.0 * i / 8.0) : (Math.PI * 2.0 * (i - 8) / 6.0 + 0.35);
                    double rad = (i < 8) ? 9.2 : 4.0;
                    double sx = groundCenter.x + Math.cos(ang) * rad;
                    double sz = groundCenter.z + Math.sin(ang) * rad;
                    int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(sx), Mth.floor(sz));
                    float h = 5.4f + (i % 3) * 1.4f;
                    ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_PRISON_SPIKE,
                            new Vec3(sx, sy, sz), new Vec3(-Math.cos(ang) * 0.16, 1.0, -Math.sin(ang) * 0.16), h, i);
                }

                AABB box = new AABB(groundCenter.x - 12.2, groundCenter.y - 3.0, groundCenter.z - 12.2,
                        groundCenter.x + 12.2, groundCenter.y + 7.0, groundCenter.z + 12.2);
                for (LivingEntity victim : getHostileTargets(level, box)) {
                    double d = Math.hypot(victim.getX() - groundCenter.x, victim.getZ() - groundCenter.z);
                    if (d <= 12.2) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                victim.hurt(this.damageSources().mobAttack(this), dmg));
                        // Trói chân mạnh 3 giây (Slowness V = amplifier 4) + đóng băng nhẹ!
                        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4, false, true, true));
                        victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), 160));
                        victim.setDeltaMovement(0.0, 0.55, 0.0);
                        victim.hurtMarked = true;
                    }
                }
            });
        });
    }

    /** Skill 3: Mưa Sao Băng Oan Hồn (Soulfire Meteor Barrage — 2.00s): 8 vòng phép trời -> 8 tia lửa linh hồn + Blocks.SOUL_FIRE! */
    private void performSoulfireMeteorBarrage(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.SOULFIRE_METEOR_BARRAGE, 40);
        float dmg = SpiritHydraConfig.get().soulfireMeteorDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 3.0f, 0.62f);

        // 0.40s (8t): Cả 4 đầu ngửa cổ rống lên trời -> bắn 4 cột lửa linh hồn từ đúng 4 mõm rồng lên mở 8 vòng phép trời!
        scheduleAction(8, null, () -> {
            if (!this.isAlive()) return;
            for (int i = 0; i < HEAD_COUNT; i++) {
                Vec3 mouth = getHeadWorldPosition(i);
                Vec3 skyAim = new Vec3(0.0, 1.0, 0.0);
                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_FLAME_ROAR_STREAM,
                        mouth.add(0, 0.8, 0), skyAim, 12.0f, packBossHeadAux(this.getId(), i));
                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_QUAD_SPEAR_THRUST,
                        mouth, new Vec3(0.0, 10.0, 0.0), 10.0f, i);
            }
        });

        scheduleAction(10, null, () -> {
            if (!this.isAlive()) return;
            Vec3 zoneCenter = target.isAlive() ? target.position() : this.position().add(getForwardHoriz().scale(16.0));
            level.playSound(null, BlockPos.containing(zoneCenter), ModSounds.HYDRA_PHASE_CHANGE, SoundSource.HOSTILE, 2.2f, 1.15f);

            // 8 vòng phép 2D kiểu Fairy Tail cao trên đỉnh 4 đầu rồng (Y + 21b) giáng mưa sao băng xuống quanh mục tiêu!
            for (int i = 0; i < 8; i++) {
                double ang = (Math.PI * 2.0 * i) / 8.0 + this.yBodyRot * Mth.DEG_TO_RAD;
                double skyR = 11.0;
                Vec3 skyPos = new Vec3(
                        this.getX() + Math.cos(ang) * skyR,
                        this.getY() + 21.0,
                        this.getZ() + Math.sin(ang) * skyR);

                double fallR = (i == 0 || i == 4) ? 0.6 : (3.5 + this.random.nextDouble() * 11.5);
                double fallAng = (Math.PI * 2.0 * i) / 8.0 + this.random.nextDouble() * 0.5;
                double gx = zoneCenter.x + Math.cos(fallAng) * fallR;
                double gz = zoneCenter.z + Math.sin(fallAng) * fallR;
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(gx), Mth.floor(gz));
                Vec3 groundPos = new Vec3(gx, gy, gz);

                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_METEOR_SKY_CIRCLE,
                        skyPos, Vec3.ZERO, 3.0f, i);
                this.pendingMeteors.add(new PendingSoulMeteor(skyPos, groundPos, dmg, 10 + i * 3));
            }
        });
    }

    /** Skill 4: Hội Tụ Hủy Diệt (Convergence Soul Beam — 2.20s): 4 đầu chụm cao -> đại vòng phép 3 lớp giữa 4 mõm -> chùm tia 40b! */
    private void performConvergenceSoulBeam(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.CONVERGENCE_SOUL_BEAM, 44);
        float tickDmg = SpiritHydraConfig.get().convergenceBeamTickDamage;
        level.playSound(null, this.blockPosition(), ModSounds.CINDER_BEAM_CHARGE, SoundSource.HOSTILE, 2.8f, 0.92f);
        if (target.isAlive()) {
            for (int i = 0; i < HEAD_COUNT; i++) {
                setFlameRoarTargetId(i, target.getId());
            }
        }

        // 0.30s–1.85s: Giữa đúng 4 cái mõm rồng (`getFourHeadsConvergencePos()`, cao ~9-10b, KHÔNG từ thân!) hiện vòng phép 3 lớp bám mục tiêu!
        for (int t = 6; t <= 37; t += 3) {
            final int curT = t;
            scheduleAction(curT, null, () -> {
                if (!this.isAlive() || getSkillState() != SkillState.CONVERGENCE_SOUL_BEAM) return;
                Vec3 fwd = getForwardHoriz();
                Vec3 origin = getFourHeadsConvergencePos();
                Vec3 aim = (target.isAlive())
                        ? target.position().add(0, Math.max(0.6, target.getBbHeight() * 0.55), 0).subtract(origin).normalize()
                        : new Vec3(fwd.x, -0.15, fwd.z).normalize();
                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_CONVERGENCE_CIRCLE,
                        origin, aim, 5.2f, packBossHeadAux(this.getId(), 4));
            });
        }

        // 0.75s–1.85s (15t..37t): Phóng chùm tia linh hồn khổng lồ thẳng từ tâm 4 đầu rồng xuyên 40 blocks!
        scheduleAction(15, null, () -> {
            if (!this.isAlive()) return;
            level.playSound(null, this.blockPosition(), ModSounds.CINDER_BEAM_FIRE, SoundSource.HOSTILE, 3.4f, 0.85f);
            ModNetworking.sendShakeNearby(level, this.position(), 76.0, 2.4f, 22);
        });

        for (int t = 15; t <= 37; t += 3) {
            final int curT = t;
            scheduleAction(curT, null, () -> {
                if (!this.isAlive() || getSkillState() != SkillState.CONVERGENCE_SOUL_BEAM) return;
                Vec3 fwd = getForwardHoriz();
                Vec3 origin = getFourHeadsConvergencePos();
                Vec3 aim = target.isAlive()
                        ? target.position().add(0, Math.max(0.6, target.getBbHeight() * 0.55), 0).subtract(origin).normalize()
                        : new Vec3(fwd.x, -0.15, fwd.z).normalize();

                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_CONVERGENCE_BEAM,
                        origin, aim, 40.0f, packBossHeadAux(this.getId(), 4));

                double beamLen = 40.0;
                double beamRad = 3.2;
                Vec3 segEnd = origin.add(aim.scale(beamLen));
                AABB box = new AABB(origin, segEnd).inflate(beamRad + 1.0);
                for (LivingEntity v : getHostileTargets(level, box)) {
                    Vec3 eye = v.position().add(0, v.getBbHeight() * 0.55, 0);
                    if (distanceToSegmentSqr(eye, origin, segEnd) <= beamRad * beamRad && hasLineOfSight(level, origin, eye)) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                v.hurt(this.damageSources().mobAttack(this), tickDmg));
                        v.setDeltaMovement(v.getDeltaMovement().add(aim.x * 0.45, 0.14, aim.z * 0.45));
                        v.hurtMarked = true;
                    }
                }
            });
        }
    }

    /** Skill 5: Địa Chấn Tứ Phương (Quad-Slam Shockwave — 1.40s): 4 đầu đập quạt -> 4 vòng sóng chấn động giao thoa hất tung! */
    private void performQuadSlamShockwave(ServerLevel level) {
        beginAction(SkillState.QUAD_SLAM_SHOCKWAVE, 28);
        float dmg = SpiritHydraConfig.get().quadSlamShockwaveDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 2.6f, 0.74f);

        scheduleAction(14, null, () -> {
            if (!this.isAlive()) return;
            Vec3 fwd = getForwardHoriz();
            double[] fanAnglesDeg = { -48.0, -16.0, +16.0, +48.0 };
            Set<UUID> hitOnce = new HashSet<>();

            level.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0f, 0.62f);
            ModNetworking.sendShakeNearby(level, this.position(), 72.0, 2.6f, 18);

            for (int i = 0; i < 4; i++) {
                double rad = Math.toRadians(fanAnglesDeg[i]);
                double cos = Math.cos(rad), sin = Math.sin(rad);
                Vec3 dir = new Vec3(fwd.x * cos - fwd.z * sin, 0.0, fwd.x * sin + fwd.z * cos);
                double slamDist = (i == 1 || i == 2) ? 13.5 : 11.0;
                double sx = this.getX() + dir.x * slamDist;
                double sz = this.getZ() + dir.z * slamDist;
                int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(sx), Mth.floor(sz));
                Vec3 slamPos = new Vec3(sx, sy, sz);

                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_QUAD_SHOCKWAVE,
                        slamPos.add(0, 0.06, 0), Vec3.ZERO, 9.8f, i);

                AABB box = new AABB(sx - 9.8, sy - 3.0, sz - 9.8, sx + 9.8, sy + 6.0, sz + 9.8);
                for (LivingEntity v : getHostileTargets(level, box)) {
                    double d = Math.hypot(v.getX() - sx, v.getZ() - sz);
                    if (d <= 9.8 && hitOnce.add(v.getUUID())) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                v.hurt(this.damageSources().mobAttack(this), dmg));
                        v.setDeltaMovement(dir.x * 0.75, 0.96, dir.z * 0.75);
                        v.hurtMarked = true;
                    }
                }
            }
        });
    }

    /** Skill 6: Xích Linh Hồn Trói Buộc (Soul Chain Snare — 1.30s): bắn xích năng lượng kéo người chơi vào 3 đầu đang há hàm cắn! */
    private void performSoulChainSnare(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.SOUL_CHAIN_SNARE, 26);
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        level.playSound(null, this.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2.4f, 0.70f);

        final UUID victimId = target.getUUID();

        // 0.45s (9t): Đầu giữa bắn sợi xiềng xích năng lượng xanh nối thẳng vào mục tiêu & giật mạnh về phía 3 đầu!
        scheduleAction(9, null, () -> {
            if (!this.isAlive()) return;
            Entity ent = level.getEntity(victimId);
            LivingEntity victim = (ent instanceof LivingEntity le && le.isAlive()) ? le : this.getTarget();
            if (victim == null || !victim.isAlive()) return;

            Vec3 mouth = getHeadWorldPosition(1);
            Vec3 vPos = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
            if (vPos.distanceTo(mouth) > 34.0) return;

            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_SOUL_CHAIN,
                    mouth, vPos.subtract(mouth), 1.0f, packBossHeadAux(this.getId(), 1));
            level.playSound(null, victim.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 2.4f, 0.85f);

            KatanaCombatHandler.runUnparryableMagic(() ->
                    victim.hurt(this.damageSources().mobAttack(this), cfg.soulChainPullDamage));

            // Giật mạnh kéo người chơi bay thẳng về vị trí trước mặt 3 đầu đang há hàm chờ sẵn!
            Vec3 pullDest = this.position().add(getForwardHoriz().scale(6.8)).add(0, 1.0, 0);
            Vec3 pullVec = pullDest.subtract(victim.position());
            double pullLen = Math.max(1.0, pullVec.length());
            double speed = Math.min(2.35, pullLen * 0.19);
            victim.setDeltaMovement((pullVec.x / pullLen) * speed, 0.46, (pullVec.z / pullLen) * speed);
            victim.hurtMarked = true;
        });

        // 0.95s (19t): 3 đầu còn lại đang há hàm chực sẵn đồng loạt táp xuống!
        scheduleAction(19, null, () -> {
            if (!this.isAlive()) return;
            Vec3 fwd = getForwardHoriz();
            Vec3 chompPos = this.position().add(fwd.scale(7.2)).add(0, 2.0, 0);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_BITE_SLASH, chompPos, fwd, 8.2f, 2);
            level.playSound(null, BlockPos.containing(chompPos), ModSounds.HYDRA_BITE, SoundSource.HOSTILE, 2.8f, 0.72f);
            damageOrientedBox(level, this.position(), fwd, 9.5, 6.0, 13.5, cfg.soulChainChompDamage, 0.85, 0.32, true);
        });
    }

    /** Skill 7: Lốc Xoáy Mang Gai (Maelstrom Neck Spin — 1.80s): xoay 360° càn quét r=14b kéo vệt chém xanh ngọc! */
    private void performMaelstromNeckSpin(ServerLevel level) {
        beginAction(SkillState.MAELSTROM_NECK_SPIN, 36);
        float tickDmg = SpiritHydraConfig.get().maelstromSpinTickDamage;
        level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 2.6f, 0.85f);

        int[] spinTicks = { 10, 16, 22, 28 };
        for (int i = 0; i < spinTicks.length; i++) {
            final int wave = i;
            scheduleAction(spinTicks[i], null, () -> {
                if (!this.isAlive()) return;
                Vec3 center = this.position().add(0, 1.8, 0);
                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_MAELSTROM_SLASH,
                        center, getForwardHoriz(), 14.2f, wave);
                level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.5f, 0.86f + wave * 0.06f);
                damageRadius(level, this.position(), 14.2, tickDmg, 1.15, 0.32, true);
            });
        }
    }

    /** Skill 8: Tái Sinh Đầu Rồng (Hydra Regeneration — 2.00s): mỗi mốc mất 25% HP -> gục cổ bốc lửa xanh -> hồi +10% HP & +15% tốc đánh! */
    private void checkRegenerationTrigger(ServerLevel level) {
        if (this.regenThresholdsTriggered >= REGEN_HP_THRESHOLDS.length) return;
        float hpRatio = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
        if (hpRatio <= REGEN_HP_THRESHOLDS[this.regenThresholdsTriggered]) {
            int triggerIdx = this.regenThresholdsTriggered;
            this.regenThresholdsTriggered++;
            performHydraRegeneration(level, REGEN_HEAD_ORDER[triggerIdx]);
        }
    }

    private void performHydraRegeneration(ServerLevel level, int headIdx) {
        this.scheduledActions.clear();
        this.entityData.set(DATA_REGEN_HEAD_INDEX, headIdx);
        beginAction(SkillState.HYDRA_REGENERATION, 40); // 2.00s cố định
        refreshBossTitle();

        Vec3 neckPos = getNeckRootWorldPosition(headIdx).add(0, 1.8, 0);
        level.playSound(null, BlockPos.containing(neckPos), ModSounds.HYDRA_HEAD_CUT, SoundSource.HOSTILE, 2.6f, 0.78f);
        ModNetworking.sendShakeNearby(level, this.position(), 64.0, 1.6f, 16);

        // 0.00–1.30s (0..26t): Chiếc cổ gục xuống bốc lửa xanh linh hồn liên tục
        for (int t = 2; t <= 26; t += 4) {
            scheduleAction(t, null, () -> {
                if (!this.isAlive()) return;
                Vec3 burnPos = getHeadWorldPosition(headIdx);
                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_REGEN_BURN,
                        burnPos, Vec3.ZERO, 3.2f, headIdx);
            });
        }

        // 1.35s (27t): Mọc lại với vòng phép 2D kiểu Fairy Tail xoay quanh cổ, hồi +10% máu & +15% tốc độ đánh!
        scheduleAction(27, null, () -> {
            if (!this.isAlive()) return;
            SpiritHydraConfig cfg = SpiritHydraConfig.get();
            float healAmount = (float) (this.getMaxHealth() * cfg.regenHealFraction);
            this.heal(healAmount);
            syncHeadPoolsToCurrentHealth();

            int nextStacks = Math.min(3, getRegenStacks() + 1);
            this.entityData.set(DATA_REGEN_STACKS, nextStacks);
            this.entityData.set(DATA_REGEN_HEAD_INDEX, -1);
            if (nextStacks >= 2) {
                this.entityData.set(DATA_ENRAGED_VISUAL, true);
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            }
            refreshBossTitle();

            Vec3 regrowPos = getNeckRootWorldPosition(headIdx).add(0, 2.2, 0);
            Vec3 headPos = getHeadWorldPosition(headIdx);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_REGEN_CIRCLE,
                    regrowPos, headPos.subtract(regrowPos), 4.6f, headIdx);
            level.playSound(null, BlockPos.containing(regrowPos), ModSounds.HYDRA_HEAD_REGROW, SoundSource.HOSTILE, 2.8f, 0.90f);
            level.playSound(null, this.blockPosition(), ModSounds.HYDRA_ROAR, SoundSource.HOSTILE, 3.0f, 0.72f);
            ModNetworking.sendShakeNearby(level, this.position(), 76.0, 2.2f, 18);

            announceToNearbyWithRadius(level,
                    Component.literal("✦ SPIRIT HYDRA TÁI SINH ĐẦU #" + (headIdx + 1) + " (" + HEAD_ROLE_LABELS[headIdx]
                            + "): HỒI +10% MÁU & TĂNG +" + (nextStacks * 15) + "% TỐC ĐỘ ĐÁNH! ✦")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    cfg.bossBarRadius);
        });
    }

    // =========================================================================
    // V. 3 CƠ CHẾ ĐỠ ĐÒN & PHẢN DAME + ĐỊNH TUYẾN SÁT THƯƠNG MULTIPART 4 ĐẦU
    // =========================================================================
    public boolean hurtFromPart(HydraHitboxPartEntity part, DamageSource source, float amount) {
        if (this.level().isClientSide || !this.isAlive()) return false;
        long now = this.level().getGameTime();
        UUID attackerId = source.getEntity() != null ? source.getEntity().getUUID() : null;
        if (now == this.lastPartHitGameTick && attackerId != null && attackerId.equals(this.lastPartHitAttacker)) {
            return false;
        }
        this.lastPartHitGameTick = now;
        this.lastPartHitAttacker = attackerId;

        int targetHead = part.isHeadOrNeckPart() ? part.getHeadIndex() : -1;
        float mult = (targetHead >= 0) ? (float) SpiritHydraConfig.get().headHitDamageMultiplier : 1.0f;
        this.pendingTargetHeadIndex = targetHead;
        try {
            return this.hurt(source, amount * mult);
        } finally {
            this.pendingTargetHeadIndex = -1;
        }
    }

    public boolean hurtSpecificHead(int headIdx, DamageSource source, float amount) {
        int clamped = (headIdx >= 0 && headIdx < HEAD_COUNT) ? headIdx : -1;
        float mult = (clamped >= 0) ? (float) SpiritHydraConfig.get().headHitDamageMultiplier : 1.0f;
        this.pendingTargetHeadIndex = clamped;
        try {
            return this.hurt(source, amount * mult);
        } finally {
            this.pendingTargetHeadIndex = -1;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL)) {
            return false;
        }
        if (this.isSpawningIn()) return false;
        if (isSleeping()) setSleeping(false);

        // Giảm nhẹ sát thương khi đang Tái Sinh Đầu Rồng (tránh chết ngang lúc đang diễn anim mọc lại!)
        if (getSkillState() == SkillState.HYDRA_REGENERATION) {
            amount *= 0.30f;
        }

        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl && this.isAlive()) {
            SpiritHydraConfig cfg = SpiritHydraConfig.get();
            Entity attacker = source.getEntity();
            boolean isProjectile = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile;
            boolean isDirectMelee = !isProjectile
                    && source.getDirectEntity() instanceof LivingEntity direct
                    && direct == attacker
                    && attacker.distanceToSqr(this) <= 18.0 * 18.0;

            double attackDot = 1.0;
            if (attacker != null) {
                Vec3 toAtk = attacker.position().subtract(this.position());
                double h = Math.hypot(toAtk.x, toAtk.z);
                if (h > 1e-4) {
                    Vec3 fwd = getForwardHoriz();
                    attackDot = (toAtk.x * fwd.x + toAtk.z * fwd.z) / h;
                }
            }

            boolean readyToAttackSoon = this.meleeIntervalTicks <= 15 || this.magicIntervalTicks <= 15;
            boolean wasPhalanxActive = isPhalanxWallActive();

            // 1. BỨC TƯỜNG TỨ CỔ (Quad-Neck Phalanx Wall): chỉ dựng khi chịu đạn hoặc dồn sát thương nhiều đòn trước mặt (không bật 100% ở hit đầu!)
            if (!wasPhalanxActive && this.phalanxCooldownTicks <= 0
                    && getSkillState() == SkillState.IDLE && !readyToAttackSoon && attackDot > 0.05) {
                long now = sl.getGameTime();
                if (now - this.lastFrontPressureHitTick <= 50L) {
                    this.consecutiveFrontPressureHits++;
                } else {
                    this.consecutiveFrontPressureHits = 1;
                }
                this.lastFrontPressureHitTick = now;

                boolean triggerByProjectile = isProjectile && this.random.nextFloat() < 0.35f;
                boolean triggerByBurst = !isProjectile && amount >= 18.0f
                        && this.consecutiveFrontPressureHits >= 4 && this.random.nextFloat() < 0.28f;
                if (triggerByProjectile || triggerByBurst) {
                    this.consecutiveFrontPressureHits = 0;
                    activatePhalanxWall(sl, attacker);
                }
            }

            // Chỉ chặn/phản những đòn đánh VÀO tường cổ đã dựng sẵn (không nuốt/phản chính đòn vừa kích hoạt!)
            if (wasPhalanxActive && attackDot > -0.15) {
                float origDmg = amount;
                amount *= cfg.phalanxDamageMultiplier; // Giảm 80% sát thương nhận vào!

                if (this.phalanxReflectDebounceTicks <= 0
                        && attacker instanceof LivingEntity livingAttacker && livingAttacker.isAlive() && attacker != this) {
                    this.phalanxReflectDebounceTicks = 14;
                    Vec3 wallPos = getChestFrontWorldPos().add(getForwardHoriz().scale(3.0));
                    Vec3 targetCenter = livingAttacker.position().add(0, 1.1, 0);
                    // Lóe vòng phép Fairy Tail màu xanh ngọc + bắn trả sát thương có debounce 14t!
                    ModNetworking.sendHydraVfxNearby(sl, HydraVfxPayload.KIND_PHALANX_REFLECT,
                            wallPos, targetCenter.subtract(wallPos), 4.8f, 0);
                    sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.2f, 1.05f);
                    sl.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.2f, 1.35f);

                    float reflected = Mth.clamp(origDmg * cfg.phalanxReflectFraction, 4.0f, 22.0f);
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            livingAttacker.hurt(this.damageSources().indirectMagic(this, this), reflected));
                    Vec3 away = targetCenter.subtract(this.position());
                    double ah = Math.max(0.1, Math.hypot(away.x, away.z));
                    livingAttacker.setDeltaMovement((away.x / ah) * 0.85, 0.28, (away.z / ah) * 0.85);
                    livingAttacker.hurtMarked = true;
                }
            }

            // 2. GẠT KIẾM ĐỘC NHA (Fang Cross-Parry — 22% khi đánh cận chiến liên tục 3 hit phía trước!)
            if (isDirectMelee && attackDot >= -0.10 && !isPhalanxWallActive() && !readyToAttackSoon
                    && getSkillState() == SkillState.IDLE && this.fangParryCooldownTicks <= 0) {
                long now = sl.getGameTime();
                while (!this.recentFrontMeleeHits.isEmpty() && (now - this.recentFrontMeleeHits.peekFirst()) > 45L) {
                    this.recentFrontMeleeHits.pollFirst();
                }
                this.recentFrontMeleeHits.addLast(now);
                float effectiveParryChance = Math.min(0.22f, cfg.fangParryChance);
                if (this.recentFrontMeleeHits.size() >= 3 && this.random.nextFloat() < effectiveParryChance) {
                    this.recentFrontMeleeHits.clear();
                    this.fangParryCooldownTicks = 150;
                    triggerFangCrossParry(sl, (LivingEntity) attacker);
                    return false;
                }
            }

            // 3. QUẬT ĐUÔI PHẢN KÍCH (Tail Counter-Lash — 4 hit liên tục sau lưng!)
            if (isDirectMelee && attackDot < -0.15 && !readyToAttackSoon && getSkillState() == SkillState.IDLE
                    && this.tailCounterCooldownTicks <= 0) {
                long now = sl.getGameTime();
                while (!this.recentRearHits.isEmpty() && (now - this.recentRearHits.peekFirst()) > 60L) {
                    this.recentRearHits.pollFirst();
                }
                this.recentRearHits.addLast(now);
                if (this.recentRearHits.size() >= 4) {
                    this.recentRearHits.clear();
                    this.tailCounterCooldownTicks = 130;
                    triggerTailCounterLash(sl, (LivingEntity) attacker);
                }
            }
        }

        boolean applied = super.hurt(source, amount);
        if (applied && this.isAlive()) {
            syncHeadPoolsToCurrentHealth();
        }
        return applied;
    }

    private void activatePhalanxWall(ServerLevel level, @Nullable Entity attacker) {
        if (attacker instanceof LivingEntity le) faceTargetImmediate(le);
        beginAction(SkillState.PHALANX_WALL, 30); // 1.50s đồng bộ chặt giữa action và shield
        this.entityData.set(DATA_PHALANX_TICKS, 30);
        this.phalanxCooldownTicks = 240;          // 12.0s hồi chiêu rõ ràng
        level.playSound(null, this.blockPosition(), SoundEvents.IRON_GOLEM_HURT, SoundSource.HOSTILE, 2.2f, 0.72f);
        level.playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.8f, 1.25f);
    }

    private void triggerFangCrossParry(ServerLevel level, LivingEntity attacker) {
        faceTargetImmediate(attacker);
        beginAction(SkillState.FANG_CROSS_PARRY, 17); // 0.85s
        SpiritHydraConfig cfg = SpiritHydraConfig.get();

        Vec3 clashPos = this.position().add(getForwardHoriz().scale(4.8)).add(0, 2.0, 0);
        ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_FANG_PARRY,
                clashPos, attacker.position().subtract(this.position()), 3.8f, 0);
        // Tiếng kim loại "Klang!" sắc bén
        level.playSound(null, this.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 2.4f, 1.48f);
        level.playSound(null, this.blockPosition(), ModSounds.KATANA_PARRY, SoundSource.HOSTILE, 2.5f, 0.88f);

        // Khựng nhẹ người chơi (bỏ Mining Fatigue V để người chơi không bị khóa tay đánh!)
        attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 1, false, true, true));
        attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 10, 0, false, true, true));
        if (attacker instanceof Player p && !p.getMainHandItem().isEmpty()) {
            p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), 6);
        }

        final UUID targetId = attacker.getUUID();
        // 0.55s (11t, rút gọn theo tốc +50% -> ~8t): Đầu giữa lao tới cắn xé (Toái Cốt Phệ) aim thẳng mục tiêu!
        scheduleAction(8, null, () -> {
            if (!this.isAlive()) return;
            Entity ent = level.getEntity(targetId);
            LivingEntity victim = (ent instanceof LivingEntity le && le.isAlive()) ? le : this.getTarget();
            if (victim != null && victim.isAlive()) faceTargetImmediate(victim);
            Vec3 aim = horizontalAimToward(victim, getForwardHoriz());
            double biteDist = (victim != null && victim.isAlive())
                    ? Mth.clamp(Math.hypot(victim.getX() - this.getX(), victim.getZ() - this.getZ()), 2.0, 9.0)
                    : 6.8;
            Vec3 bitePos = this.position().add(aim.scale(biteDist)).add(0, 2.0, 0);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_BITE_SLASH, bitePos, aim, 7.6f, 2);
            level.playSound(null, BlockPos.containing(bitePos), ModSounds.HYDRA_BITE, SoundSource.HOSTILE, 2.8f, 0.70f);
            if (victim != null && victim.isAlive() && victim.distanceToSqr(this) <= 15.5 * 15.5) {
                this.fangParryPierceActive = true;
                try {
                    victim.hurt(this.damageSources().mobAttack(this), cfg.fangParryCounterDamage);
                } finally {
                    this.fangParryPierceActive = false;
                }
                victim.setDeltaMovement(aim.x * 1.15, 0.36, aim.z * 1.15);
                victim.hurtMarked = true;
            }
        });
    }

    private void triggerTailCounterLash(ServerLevel level, LivingEntity attacker) {
        beginAction(SkillState.TAIL_COUNTER_LASH, 16); // 0.80s
        float dmg = SpiritHydraConfig.get().tailCounterLashDamage;
        level.playSound(null, this.blockPosition(), ModSounds.CINDER_WING_SWEEP, SoundSource.HOSTILE, 2.5f, 0.82f);

        scheduleAction(7, null, () -> {
            if (!this.isAlive()) return;
            Vec3 fwd = getForwardHoriz();
            Vec3 back = fwd.scale(-1.0);
            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_TAIL_COUNTER_SLASH,
                    this.position().add(0, 1.4, 0), back, 16.0f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.6f, 0.68f);

            AABB box = new AABB(this.getX() - 16.5, this.getY() - 2.5, this.getZ() - 16.5,
                    this.getX() + 16.5, this.getY() + 6.5, this.getZ() + 16.5);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                Vec3 rel = victim.position().subtract(this.position());
                double h = Math.hypot(rel.x, rel.z);
                if (h > 16.5) continue;
                double dot = h > 0.2 ? (rel.x * fwd.x + rel.z * fwd.z) / h : -1.0;
                if (dot > 0.15) continue; // Chỉ quất những kẻ đứng sau lưng!
                victim.hurt(this.damageSources().mobAttack(this), dmg);
                // Hất văng người chơi ~12 blocks về PHÍA TRƯỚC MẶT đúng vào tầm ngắm cả 4 cái đầu Hydra!
                victim.setDeltaMovement(fwd.x * 2.15, 0.72, fwd.z * 2.15);
                victim.hurtMarked = true;
            }
        });
    }

    // =========================================================================
    // TICK SAO BĂNG LINH HỒN, VÙNG LỬA LINH HỒN & BLOCKS.SOUL_FIRE TẠM THỜI
    // =========================================================================
    private void tickPendingMeteors(ServerLevel level) {
        if (this.pendingMeteors.isEmpty()) return;
        SpiritHydraConfig cfg = SpiritHydraConfig.get();
        Iterator<PendingSoulMeteor> it = this.pendingMeteors.iterator();
        while (it.hasNext()) {
            PendingSoulMeteor m = it.next();
            m.delayTicks--;
            if (m.delayTicks > 0) continue;
            it.remove();

            ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_METEOR_STREAK,
                    m.skyPos, m.groundPos.subtract(m.skyPos), 3.5f, 0);
            level.playSound(null, BlockPos.containing(m.skyPos), ModSounds.HYDRA_SPIT, SoundSource.HOSTILE, 2.0f, 1.15f);

            // Chạm đất sau 6 ticks bay siêu tốc!
            final Vec3 impact = m.groundPos;
            final float dmg = m.damage;
            scheduleAction(6, null, () -> {
                if (!this.isAlive()) return;
                ModNetworking.sendHydraVfxNearby(level, HydraVfxPayload.KIND_SOUL_FIRE_PATCH,
                        impact.add(0, 0.08, 0), Vec3.ZERO, 4.2f, 110);
                level.playSound(null, BlockPos.containing(impact), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.8f, 1.05f);
                damageRadius(level, impact, 4.4, dmg, 0.55, 0.35, true);

                // Đặt ngọn lửa xanh `Blocks.SOUL_FIRE` + vùng đốt cháy linh hồn (tự dập sau 5.5s không phá map!)
                igniteTemporarySoulFire(level, BlockPos.containing(impact), 110);
                this.activeFirePatches.add(new ActiveSoulFirePatch(impact, 3.8f, 110, cfg.soulFirePatchTickDamage));
            });
        }
    }

    private void tickActiveFirePatches(ServerLevel level) {
        if (this.activeFirePatches.isEmpty()) return;
        Iterator<ActiveSoulFirePatch> it = this.activeFirePatches.iterator();
        while (it.hasNext()) {
            ActiveSoulFirePatch fp = it.next();
            fp.ticksLeft--;
            if (fp.ticksLeft <= 0) {
                it.remove();
                continue;
            }
            if (fp.ticksLeft % 12 == 0) {
                AABB box = new AABB(fp.pos.x - fp.radius, fp.pos.y - 1.0, fp.pos.z - fp.radius,
                        fp.pos.x + fp.radius, fp.pos.y + 2.5, fp.pos.z + fp.radius);
                for (LivingEntity v : getHostileTargets(level, box)) {
                    if (Math.hypot(v.getX() - fp.pos.x, v.getZ() - fp.pos.z) <= fp.radius + 0.5) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                v.hurt(this.damageSources().mobAttack(this), fp.tickDamage));
                        v.igniteForSeconds(3);
                    }
                }
            }
        }
    }

    private void igniteTemporarySoulFire(ServerLevel level, BlockPos center, int durationTicks) {
        BlockState soulFire = Blocks.SOUL_FIRE.defaultBlockState();
        BlockState normalFire = Blocks.FIRE.defaultBlockState();
        long expire = level.getGameTime() + durationTicks;
        for (int attempt = 0; attempt < 4; attempt++) {
            int ox = attempt == 0 ? 0 : (this.random.nextInt(3) - 1);
            int oz = attempt == 0 ? 0 : (this.random.nextInt(3) - 1);
            int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX() + ox, center.getZ() + oz);
            BlockPos fp = new BlockPos(center.getX() + ox, gy, center.getZ() + oz);
            if (!level.isInWorldBounds(fp) || !level.isInWorldBounds(fp.below())) continue;
            if (!level.isEmptyBlock(fp)) continue;
            if (!level.getBlockState(fp.below()).isFaceSturdy(level, fp.below(), Direction.UP)) continue;
            if (this.tempSoulFireBlocks.size() >= 140) break;
            // Đặt Blocks.SOUL_FIRE trên nền soul sand/soil, hoặc Blocks.FIRE trên mặt cỏ/đá để lửa thật cháy ổn định 4–5s rồi tự tắt!
            BlockState toPlace = null;
            if (soulFire.canSurvive(level, fp)) {
                toPlace = soulFire;
            } else if (normalFire.canSurvive(level, fp)) {
                toPlace = normalFire;
            }
            if (toPlace != null) {
                level.setBlock(fp, toPlace, Block.UPDATE_ALL);
                this.tempSoulFireBlocks.put(fp.immutable(), expire);
            }
        }
    }

    private void tickTemporarySoulFires(ServerLevel level) {
        if (this.tempSoulFireBlocks.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, Long>> it = this.tempSoulFireBlocks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> e = it.next();
            if (now >= e.getValue()) {
                if (level.isLoaded(e.getKey())) {
                    BlockState st = level.getBlockState(e.getKey());
                    if (st.is(Blocks.SOUL_FIRE) || st.is(Blocks.FIRE)) {
                        level.setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                it.remove();
            }
        }
    }

    private void clearTemporarySoulFires() {
        if (this.level() instanceof ServerLevel sl && !this.tempSoulFireBlocks.isEmpty()) {
            for (BlockPos pos : this.tempSoulFireBlocks.keySet()) {
                if (sl.isLoaded(pos)) {
                    BlockState st = sl.getBlockState(pos);
                    if (st.is(Blocks.SOUL_FIRE) || st.is(Blocks.FIRE)) {
                        sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        this.tempSoulFireBlocks.clear();
    }

    // =========================================================================
    // ĐỒNG BỘ 11 MULTIPART PROXY HITBOXES & HELPER SÁT THƯƠNG
    // =========================================================================
    private void ensureAndSyncHitboxParts(ServerLevel level) {
        float renderScale = getTotalRenderScale();
        float ratio = getScaleRatio();
        if (this.hitboxParts.size() != MULTIPART_SPECS.length) {
            discardAllHitboxParts();
            for (PartSpec spec : MULTIPART_SPECS) {
                this.hitboxParts.add(HydraHitboxPartEntity.create(
                        level, this, spec.name(), spec.headIndex(),
                        spec.baseWidth() * ratio, spec.baseHeight() * ratio));
            }
        }
        boolean sleeping = isSleeping();
        for (int i = 0; i < MULTIPART_SPECS.length; i++) {
            PartSpec spec = MULTIPART_SPECS[i];
            HydraHitboxPartEntity part = this.hitboxParts.get(i);
            if (part == null || part.isRemoved() || part.level() != level) {
                part = HydraHitboxPartEntity.create(
                        level, this, spec.name(), spec.headIndex(),
                        spec.baseWidth() * ratio, spec.baseHeight() * ratio);
                this.hitboxParts.set(i, part);
            }
            part.setPartActive(true);
            part.setPartDimensions(spec.baseWidth() * ratio, spec.baseHeight() * ratio);
            float my = sleeping ? Math.max(6.0f, spec.modelY() - 10.0f) : spec.modelY();
            Vec3 wp = hydraModelPointToWorld(spec.modelX(), my, spec.modelZ(), renderScale);
            double bottomY = Math.max(this.getY(), wp.y - spec.yOffsetDown() * ratio);
            part.syncPositionFromBone(wp.x, bottomY, wp.z, this.yBodyRot);
        }
    }

    private void discardAllHitboxParts() {
        for (HydraHitboxPartEntity part : this.hitboxParts) {
            if (part != null && !part.isRemoved()) part.discard();
        }
        this.hitboxParts.clear();
    }

    private List<LivingEntity> getHostileTargets(ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(LivingEntity.class, box, e ->
                e.isAlive() && e != this
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
    }

    private void damageOrientedBox(ServerLevel level, Vec3 origin, Vec3 forward,
                                   double width, double height, double length,
                                   float dmg, double knockback, double knockUp, boolean magic) {
        damageOrientedBox(level, origin, forward, width, height, length, dmg, knockback, knockUp, magic, false);
    }

    private void damageOrientedBox(ServerLevel level, Vec3 origin, Vec3 forward,
                                   double width, double height, double length,
                                   float dmg, double knockback, double knockUp, boolean magic, boolean resetIframes) {
        double halfW = width * 0.5;
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
        double bound = Math.max(length, width) + 2.5;
        AABB box = new AABB(origin.x - bound, origin.y - 2.5, origin.z - bound,
                origin.x + bound, origin.y + height + 2.5, origin.z + bound);
        for (LivingEntity v : getHostileTargets(level, box)) {
            Vec3 rel = v.position().subtract(origin);
            double fp = rel.x * forward.x + rel.z * forward.z;
            double sp = Math.abs(rel.x * right.x + rel.z * right.z);
            double dy = v.getY() - origin.y;
            if (fp < -2.8 || fp > length || sp > halfW || dy < -2.5 || dy > height) continue;
            if (resetIframes) v.invulnerableTime = 0;
            applyDamage(v, dmg, magic);
            if (knockback > 0.0 || knockUp > 0.0) {
                v.setDeltaMovement(v.getDeltaMovement().add(forward.x * knockback, knockUp, forward.z * knockback));
                v.hurtMarked = true;
            }
        }
    }

    private void damageFan(ServerLevel level, Vec3 origin, Vec3 forward, double range,
                           double halfAngleDeg, float dmg, double knockback, double knockUp, boolean magic) {
        double cosLimit = Math.cos(Math.toRadians(halfAngleDeg));
        AABB box = new AABB(origin.x - range, origin.y - 3.0, origin.z - range,
                origin.x + range, origin.y + 6.5, origin.z + range);
        for (LivingEntity v : getHostileTargets(level, box)) {
            Vec3 toV = v.position().subtract(origin);
            double h = Math.hypot(toV.x, toV.z);
            if (h > range) continue;
            if (h > 3.2 && halfAngleDeg < 179.0) {
                double dot = (toV.x * forward.x + toV.z * forward.z) / h;
                if (dot < cosLimit) continue;
            }
            applyDamage(v, dmg, magic);
            if (knockback > 0.0 || knockUp > 0.0) {
                Vec3 kb = h > 0.1 ? new Vec3(toV.x / h, 0, toV.z / h) : forward;
                v.setDeltaMovement(v.getDeltaMovement().add(kb.x * knockback, knockUp, kb.z * knockback));
                v.hurtMarked = true;
            }
        }
    }

    private void damageRadius(ServerLevel level, Vec3 center, double radius, float dmg,
                              double knockback, double knockUp, boolean magic) {
        AABB box = new AABB(center.x - radius, center.y - 3.0, center.z - radius,
                center.x + radius, center.y + 6.5, center.z + radius);
        for (LivingEntity v : getHostileTargets(level, box)) {
            double h = Math.hypot(v.getX() - center.x, v.getZ() - center.z);
            if (h > radius) continue;
            applyDamage(v, dmg, magic);
            if (knockback > 0.0 || knockUp > 0.0) {
                Vec3 away = v.position().subtract(center);
                double len = Math.max(0.1, Math.hypot(away.x, away.z));
                v.setDeltaMovement(v.getDeltaMovement().add((away.x / len) * knockback, knockUp, (away.z / len) * knockback));
                v.hurtMarked = true;
            }
        }
    }

    private void applyDamage(LivingEntity victim, float dmg, boolean magic) {
        if (magic) {
            KatanaCombatHandler.runUnparryableMagic(() ->
                    victim.hurt(this.damageSources().mobAttack(this), dmg));
        } else {
            victim.hurt(this.damageSources().mobAttack(this), dmg);
        }
    }

    private boolean hasLineOfSight(ServerLevel level, Vec3 from, Vec3 to) {
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS;
    }

    @Override
    protected void spawnAmbientAura(ServerLevel level) {
        // Sạch sẽ 0 khói bụi!
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.HYDRA_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WARDEN_HURT; }
    @Override protected SoundEvent getDeathSound() { return ModSounds.HYDRA_DEATH; }

    @Override
    public void die(DamageSource source) {
        this.pendingMeteors.clear();
        this.activeFirePatches.clear();
        clearTemporarySoulFires();
        clearFlameRoarTargets();
        discardAllHitboxParts();
        setSkillState(SkillState.DEATH);
        this.entityData.set(DATA_PHALANX_TICKS, 0);
        this.entityData.set(DATA_REGEN_HEAD_INDEX, -1);
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.blockPosition(), ModSounds.HYDRA_DEATH, SoundSource.HOSTILE, 3.0f, 0.72f);
            ModNetworking.sendShakeNearby(sl, this.position(), 84.0, 2.4f, 22);
        }
        super.die(source);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        this.setDeltaMovement(Vec3.ZERO);
        if (this.level() instanceof ServerLevel sl && this.deathTime >= CUSTOM_DEATH_DURATION && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        this.pendingMeteors.clear();
        this.activeFirePatches.clear();
        clearTemporarySoulFires();
        discardAllHitboxParts();
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
        tag.putInt("HydraRegenTriggered", this.regenThresholdsTriggered);
        tag.putInt("HydraRegenStacks", getRegenStacks());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, null, null, null, null, null, null);
        this.regenThresholdsTriggered = Mth.clamp(tag.getInt("HydraRegenTriggered"), 0, REGEN_HP_THRESHOLDS.length);
        int stacks = Mth.clamp(tag.getInt("HydraRegenStacks"), 0, 3);
        this.entityData.set(DATA_REGEN_STACKS, stacks);
        if (stacks >= 2) {
            this.entityData.set(DATA_ENRAGED_VISUAL, true);
            this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        }
        syncHeadPoolsToCurrentHealth();
        refreshBossTitle();
        if (this.isAlive()) {
            this.actionTicksRemaining = 0;
            this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
            this.entityData.set(DATA_PHALANX_TICKS, 0);
            this.entityData.set(DATA_REGEN_HEAD_INDEX, -1);
            this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
        }
        snapSyncPrevAngles();
    }

    // =========================================================================
    // BỘ ĐIỀU KHIỂN DI CHUYỂN & XOAY THÂN CHỐNG QUAY VÒNG CHO BOSS KHỔNG LỒ 6B
    // =========================================================================
    private static final class HydraBodyRotationControl extends BodyRotationControl {
        private final HydraBossEntity hydra;

        HydraBodyRotationControl(HydraBossEntity hydra) {
            super(hydra);
            this.hydra = hydra;
        }

        @Override
        public void clientTick() {
            if (this.hydra.isRotationLocked()) return;
            // Xoay thân mượt theo hướng mặt tối đa 6°/tick (bỏ bước giật 75° của vanilla gây xoay vòng!)
            float nextBody = approachAngle(this.hydra.yBodyRot, this.hydra.getYRot(), 6.0f);
            this.hydra.yBodyRot = nextBody;
            this.hydra.yBodyRotO = alignPrevAngle(this.hydra.yBodyRotO, nextBody);
        }
    }

    private static final class HydraMoveControl extends MoveControl {
        private final HydraBossEntity hydra;

        HydraMoveControl(HydraBossEntity hydra) {
            super(hydra);
            this.hydra = hydra;
        }

        @Override
        public void tick() {
            if (this.hydra.isRotationLocked() || this.hydra.isBusyInAction()) {
                this.operation = Operation.WAIT;
                this.hydra.setZza(0.0f);
                this.hydra.setXxa(0.0f);
                return;
            }
            if (this.operation != Operation.MOVE_TO) {
                this.hydra.setZza(0.0f);
                this.hydra.setXxa(0.0f);
                return;
            }

            double dx = this.wantedX - this.hydra.getX();
            double dy = this.wantedY - this.hydra.getY();
            double dz = this.wantedZ - this.hydra.getZ();
            double horizSq = dx * dx + dz * dz;
            if (horizSq < 0.36) {
                this.operation = Operation.WAIT;
                this.hydra.setZza(0.0f);
                return;
            }

            float targetYaw = wrapAngle((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f);
            float yawDiff = Mth.wrapDegrees(targetYaw - this.hydra.getYRot());
            float newYaw = approachAngle(this.hydra.getYRot(), targetYaw, 6.0f);
            float newBody = approachAngle(this.hydra.yBodyRot, newYaw, 5.5f);
            this.hydra.setYRot(newYaw);
            this.hydra.yRotO = alignPrevAngle(this.hydra.yRotO, newYaw);
            this.hydra.yBodyRot = newBody;
            this.hydra.yBodyRotO = alignPrevAngle(this.hydra.yBodyRotO, newBody);
            this.hydra.yHeadRot = newYaw;
            this.hydra.yHeadRotO = alignPrevAngle(this.hydra.yHeadRotO, newYaw);

            float baseSpeed = (float) (this.speedModifier * this.hydra.getAttributeValue(Attributes.MOVEMENT_SPEED));
            float absDiff = Math.abs(yawDiff);
            // Nếu mục tiêu ở ngang/sau lưng (> 50°): giảm tốc tiến để xoay tại chỗ trước -> TRIỆT TIÊU HOÀN TOÀN lỗi chạy vòng tròn!
            float speedScale = (absDiff <= 35.0f) ? 1.0f : (absDiff <= 65.0f ? 0.45f : 0.12f);
            this.hydra.setSpeed(baseSpeed * speedScale);
            this.hydra.setZza(baseSpeed * speedScale);

            if (dy > this.hydra.maxUpStep() && horizSq < 9.0) {
                this.hydra.getJumpControl().jump();
            }
            this.operation = Operation.WAIT;
        }
    }

    // =========================================================================
    // AI CHASE GOAL (ĐI BỘ BÒ SÁT `hydra_walk` vs LAO TỐC ĐỘ `hydra_slither_dash`, CÓ HYSTERESIS CHỐNG QUAY VÒNG!)
    // =========================================================================
    private static final class HydraChaseGoal extends Goal {
        private final HydraBossEntity hydra;
        private int repathTicks = 0;
        private boolean chasing = false;
        private boolean dashing = false;

        HydraChaseGoal(HydraBossEntity hydra) {
            this.hydra = hydra;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = this.hydra.getTarget();
            return t != null && t.isAlive() && !this.hydra.isSpawningIn() && !this.hydra.isBusyInAction();
        }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void stop() {
            this.chasing = false;
            this.dashing = false;
            this.hydra.getNavigation().stop();
            this.hydra.entityData.set(DATA_SLITHERING, false);
        }

        @Override
        public void tick() {
            LivingEntity t = this.hydra.getTarget();
            if (t == null) return;
            Vec3 toT = t.position().subtract(this.hydra.position());
            double dist = Math.hypot(toT.x, toT.z);

            // Hysteresis dừng/chạy (dừng <= 9.0b, chỉ đuổi lại khi > 11.5b) -> không giật lắc & không xoay vòng tại ranh giới!
            if (this.chasing && dist <= 9.0) {
                this.chasing = false;
            } else if (!this.chasing && dist > 11.5) {
                this.chasing = true;
            }

            if (!this.chasing) {
                this.dashing = false;
                this.hydra.getNavigation().stop();
                this.hydra.entityData.set(DATA_SLITHERING, false);
                // Đứng vững tại chỗ xoay thân mượt hướng về mục tiêu (chỉ 1 nguồn xoay duy nhất!)
                this.hydra.smoothRotateToward(toT, 5.5f, 1.0f);
                return;
            }

            // Hysteresis đi bộ vs chạy nhanh (vào dash > 18b, về walk < 13.5b)
            if (!this.dashing && dist > 18.0) this.dashing = true;
            else if (this.dashing && dist < 13.5) this.dashing = false;

            this.hydra.entityData.set(DATA_SLITHERING, this.dashing);
            double spd = this.dashing ? 1.42 : 0.96;

            // Khi tầm nhìn thông thoáng & địa hình bằng phẳng: đi thẳng bằng HydraMoveControl để boss 6b không quay vòng quanh node lưới 1x1!
            boolean flatClear = Math.abs(t.getY() - this.hydra.getY()) <= 3.0
                    && this.hydra.hasLineOfSight(t);
            if (flatClear) {
                this.hydra.getNavigation().stop();
                this.hydra.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), spd);
            } else if (--this.repathTicks <= 0) {
                this.repathTicks = this.dashing ? 8 : 12;
                if (!this.hydra.getNavigation().moveTo(t, spd)) {
                    this.hydra.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), spd);
                }
            }
        }
    }

    // =========================================================================
    // ĐĂNG KÝ CONTROLLER GECKOLIB 4.8.3 (1 CONTROLLER THỐNG NHẤT, 0 XUNG ĐỘT!)
    // =========================================================================
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            SkillState skill = getSkillState();
            if (!this.isAlive() || this.deathTime > 0 || skill == SkillState.DEATH) {
                return state.setAndContinue(ANIM_DEATH);
            }
            if (this.isSpawningIn()) {
                return state.setAndContinue(ANIM_EMERGE);
            }
            if (skill != SkillState.IDLE) {
                int nonce = this.entityData.get(DATA_ACTION_NONCE);
                if (nonce != this.lastClientActionNonce) {
                    this.lastClientActionNonce = nonce;
                    this.clientFlameRoarStartTick = (skill == SkillState.QUAD_SOUL_FLAME_ROAR) ? this.tickCount : -1;
                    state.getController().forceAnimationReset();
                }
                RawAnimation anim = rawAnimationForSkill(skill);
                if (anim != null) {
                    return state.setAndContinue(anim);
                }
            } else {
                this.clientFlameRoarStartTick = -1;
            }
            double horizSpdSq = this.getDeltaMovement().horizontalDistanceSqr();
            if (state.isMoving() || horizSpdSq > 0.0020) {
                if (isSlithering() || horizSpdSq > 0.032) {
                    return state.setAndContinue(ANIM_SLITHER_DASH);
                }
                return state.setAndContinue(ANIM_WALK);
            }
            if (isSleeping()) {
                return state.setAndContinue(ANIM_SLEEP);
            }
            return state.setAndContinue(ANIM_COMBAT_IDLE);
        }).setOverrideEasingType(EasingType.EASE_IN_OUT_SINE)
          .setAnimationSpeedHandler(anim -> (double) anim.getSyncedActionAnimSpeed()));
    }

    @Nullable
    private static RawAnimation rawAnimationForSkill(SkillState skill) {
        return switch (skill) {
            case TWIN_HEAD_BITE -> ANIM_TWIN_HEAD_BITE;
            case SWEEPING_FANG_WHIP_L -> ANIM_FANG_WHIP_L;
            case SWEEPING_FANG_WHIP_R -> ANIM_FANG_WHIP_R;
            case QUAD_SPEAR_THRUST -> ANIM_QUAD_SPEAR;
            case COLOSSAL_TAIL_SWEEP -> ANIM_TAIL_SWEEP;
            case SPIKED_TAIL_SLAM -> ANIM_TAIL_SLAM;
            case SOUL_PINCER_CLAMP -> ANIM_PINCER_CLAMP;
            case QUAD_SOUL_FLAME_ROAR -> ANIM_QUAD_FLAME_ROAR;
            case ABYSSAL_SOUL_PRISON -> ANIM_ABYSSAL_PRISON;
            case SOULFIRE_METEOR_BARRAGE -> ANIM_METEOR_BARRAGE;
            case CONVERGENCE_SOUL_BEAM -> ANIM_CONVERGENCE_BEAM;
            case QUAD_SLAM_SHOCKWAVE -> ANIM_QUAD_SHOCKWAVE;
            case SOUL_CHAIN_SNARE -> ANIM_SOUL_CHAIN;
            case MAELSTROM_NECK_SPIN -> ANIM_MAELSTROM_SPIN;
            case HYDRA_REGENERATION -> ANIM_HYDRA_REGEN;
            case PHALANX_WALL -> ANIM_PHALANX_WALL;
            case FANG_CROSS_PARRY -> ANIM_FANG_PARRY;
            case TAIL_COUNTER_LASH -> ANIM_TAIL_COUNTER;
            default -> null;
        };
    }
}

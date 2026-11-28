package com.abyssalrpg.combat;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.api.BossDefenseHolder;
import com.abyssalrpg.api.BossHealthHolder;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.entity.mythic.cinder.CinderDragonHitboxPartEntity;
import com.abyssalrpg.entity.mythic.hydra.HydraHitboxPartEntity;
import com.abyssalrpg.entity.mythic.jormungandr.JormungandrHitboxPartEntity;
import com.abyssalrpg.entity.mythic.nightmare.NightmareHitboxPartEntity;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.network.DualBladeDashVfxPayload;
import com.abyssalrpg.network.DualBladeSlashC2SPayload;
import com.abyssalrpg.network.DualBladeVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModDamageTypes;
import com.abyssalrpg.registry.ModEffects;
import com.abyssalrpg.registry.ModEnchantments;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Trung tâm chiến đấu Server-authoritative toàn diện phong cách **Sung Jin-Woo (Shadow Assassin)** cho **Dual Knife**:
 * - **Chuỗi 5 Hit cơ bản (`COMBO_1..5`)**: Right Quick Slash → Left Reverse Uppercut → Twin Vital Strike (2 hit) → Shadow Spin Slash 360° → Ruler's Authority Slam.
 * - **4 Nhánh Combo Mở Rộng**:
 *   1. **Vital Strike Rush** (Hit 1/2 → Giữ chuột): Nén bóng tối → Đâm liên hoàn 6 hit xuyên giáp → Đâm kép đẩy lùi + Bleeding/Wither.
 *   2. **Shadow Step Backstab** (`Shift + Đánh`): Tàng hình `0.15s` + khói đen → Dịch chuyển sau lưng `1.5b` quay `180°` → Cắt cổ chữ X 100% Crit + Stun `0.5s`.
 *   3. **Ruler's Authority Dagger Toss** (Hit 1/2 → Đợi `0.25s` → Đánh): Ném 2 đoản đao xoay máy cưa 6b chém 4 hit → Hút ngược về tay (`0.65s`) + lướt chém dứt điểm.
 *   4. **Aerial Shadow Reaper** (Trên không ×3): Xoay ngang lơ lửng (`+0.05`) → Cuộn dọc `Pitch +360°` vòng lửa tím → Lao Thiên Thạch Đen (`-1.4`) nổ sóng bóng tối!
 * - **4 Thế Đỡ & Né Phản Công (`Hold/Tap RMB`)**:
 *   1. **Shadow Cross Block**: Chữ X cầm ngược, giảm 50% sát thương, giữ tốc chạy cao.
 *   2. **Dagger Deflect Parry (`0.18s`)**: 0% sát thương, hất văng vũ khí địch, mở khóa **Phản Công Đoạt Mệnh (`0.85s`)**.
 *   3. **Shadow Mirage Dodge (`0.18s` / đòn nổ & diện rộng)**: Hóa bóng đen `0.2s` để lại Tàn Ảnh bị chém vỡ + lướt né `2.5b` quỳ một gối!
 *   4. **Low Reverse Sweep Guard (`Shift + Giữ RMB` / đòn thấp)**: Sụp thấp chặn đòn tầm thấp / đạn sát đất (giảm 65% sát thương).
 * - **Tuyệt kỹ `[R]` — Tử Vong Liên Kích (`MUTILATION`, `1.80s` / `36 ticks`)**: Shadow Vanish → Phantom Blitz (Bóng Ảnh + Sét Tím) → Execution Drop!
 */
public final class DualBladeCombatHandler {
    private static final ResourceLocation OFFHAND_PENALTY_MOD_ID = AbyssalRpgMod.id("dual_knife_offhand_penalty");
    private static final int COMBO_RESET_TICKS = 44;
    private static final int COMBO_LENGTH = DualBladeMoveType.MAIN_COMBO_COUNT;
    public static final long DELAY_TOSS_MIN_TICKS = 9L;   // Hit 1/2 (~4-5t) + đợi ~0.25s (5t)
    public static final long DELAY_TOSS_MAX_TICKS = 30L;
    public static final long PERFECT_PARRY_WINDOW_TICKS = 4L; // 0.18s–0.20s!
    public static final long PARRY_COUNTER_WINDOW_TICKS = 17L; // 0.85s!

    private static final Set<RelativeMovement> KEEP_LOOK_FLAGS =
            EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT);
    private static final Set<RelativeMovement> SET_ABSOLUTE_LOOK = EnumSet.noneOf(RelativeMovement.class);

    private static final Map<UUID, PlayerCombatState> PLAYER_STATES = new HashMap<>();
    private static final Map<UUID, BleedTracker> BLEED_TRACKERS = new HashMap<>();
    private static final Map<UUID, ActiveMutilation> ACTIVE_MUTILATIONS = new HashMap<>();
    private static final Map<UUID, ActiveDaggerToss> ACTIVE_DAGGER_TOSSES = new HashMap<>();
    private static final Map<UUID, ActiveAirDive> ACTIVE_AIR_DIVES = new HashMap<>();
    private static final Map<UUID, ActiveBackstabStep> ACTIVE_BACKSTABS = new HashMap<>();
    private static final List<ScheduledComboHit> SCHEDULED_COMBO_HITS = new ArrayList<>();

    private static final ThreadLocal<ActiveHitContext> ACTIVE_HIT = new ThreadLocal<>();
    private static final ThreadLocal<Float> OVERRIDE_ARMOR_PIERCE = new ThreadLocal<>();
    private static final ThreadLocal<Float> OVERRIDE_POST_MITIGATION = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REENTRANT_GUARD_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static int cleanupCounter = 0;

    private DualBladeCombatHandler() {}

    public static final class ActiveHitContext {
        public final Player player;
        public final Entity rawTarget;
        @Nullable
        public final LivingEntity realTarget;
        public final ItemStack weaponStack;
        public final float attackStrength;
        public final boolean directFullHit;
        public final int comboStep;
        public final DualBladeMoveType moveType;
        public final float lifestealPercent;
        public final float armorPiercePercent;
        public final float deepWoundsDamageBonus;
        public final float deepWoundsBleedBonus;
        public final boolean criticalTriggered;
        public final float criticalMultiplier;
        public final int hurtResistanceTicks;
        public final boolean offhandOccupied;
        public final float targetHpBeforeHit;
        public boolean attackExecuted = false;
        public boolean hitLanded = false;
        public float finalRawDamage = 0.0F;
        public float postMitigationDamage = 0.0F;

        ActiveHitContext(Player player, Entity rawTarget, @Nullable LivingEntity realTarget,
                         ItemStack weaponStack, float attackStrength, boolean directFullHit,
                         int comboStep, DualBladeMoveType moveType,
                         float lifestealPercent, float armorPiercePercent,
                         float deepWoundsDamageBonus, float deepWoundsBleedBonus,
                         boolean criticalTriggered, float criticalMultiplier,
                         int hurtResistanceTicks, boolean offhandOccupied, float targetHpBeforeHit) {
            this.player = player;
            this.rawTarget = rawTarget;
            this.realTarget = realTarget;
            this.weaponStack = weaponStack;
            this.attackStrength = attackStrength;
            this.directFullHit = directFullHit;
            this.comboStep = comboStep;
            this.moveType = moveType;
            this.lifestealPercent = lifestealPercent;
            this.armorPiercePercent = armorPiercePercent;
            this.deepWoundsDamageBonus = deepWoundsDamageBonus;
            this.deepWoundsBleedBonus = deepWoundsBleedBonus;
            this.criticalTriggered = criticalTriggered;
            this.criticalMultiplier = criticalMultiplier;
            this.hurtResistanceTicks = hurtResistanceTicks;
            this.offhandOccupied = offhandOccupied;
            this.targetHpBeforeHit = targetHpBeforeHit;
        }
    }

    private static final class PlayerCombatState {
        int nextComboStep = 0;
        int airComboStep = 0;
        DualBladeMoveType lastMove = DualBladeMoveType.COMBO_1;
        long lastSwingGameTime = -1000L;
        long lastAirSwingGameTime = -1000L;
        long lastLungeGameTime = -1000L;

        // Guard, Parry & Mirage Dodge
        long guardStartTick = -1000L;
        long parryCounterUntilTick = -1000L;
        long parryInvulnUntilTick = -1000L;
        long mirageInvulnUntilTick = -1000L;
        long lastMirageDodgeTick = -1000L;
        long fallImmuneUntilTick = -1000L;
        long stealthUntilTick = -1000L;
        boolean stealthMadeInvisible = false;
    }

    private static final class BleedTracker {
        long lastTickGameTime;
        @Nullable
        UUID lastAttackerUuid;
        float deepWoundsBleedBonus;

        BleedTracker(long lastTickGameTime, @Nullable UUID lastAttackerUuid, float deepWoundsBleedBonus) {
            this.lastTickGameTime = lastTickGameTime;
            this.lastAttackerUuid = lastAttackerUuid;
            this.deepWoundsBleedBonus = deepWoundsBleedBonus;
        }
    }

    private static final class ScheduledComboHit {
        enum Kind {
            COMBO_3_LEFT_THRUST,
            COMBO_5_RULER_SLAM,
            VITAL_RUSH_STAB,
            VITAL_RUSH_FINISHER,
            AIR_2_WHEEL_TICK
        }

        final ServerPlayer owner;
        final ServerLevel level;
        final Kind kind;
        final float damage;
        final float armorPierce;
        final float deepWoundsBonus;
        int ticksRemaining;

        ScheduledComboHit(ServerPlayer owner, ServerLevel level, Kind kind, float damage,
                          float armorPierce, float deepWoundsBonus, int delayTicks) {
            this.owner = owner;
            this.level = level;
            this.kind = kind;
            this.damage = damage;
            this.armorPierce = armorPierce;
            this.deepWoundsBonus = deepWoundsBonus;
            this.ticksRemaining = delayTicks;
        }
    }

    /** Trạng thái **Shadow Step Backstab (`0.25s`)**: Tàng hình `0.15s` → Dịch chuyển sau lưng `1.5b` quay `180°` → Cắt cổ chữ X 100% Crit + Stun `0.5s`! */
    private static final class ActiveBackstabStep {
        final ServerPlayer player;
        final ServerLevel level;
        final float baseDmg;
        final float armorPierce;
        final float deepWoundsBonus;
        final float critMult;
        @Nullable
        final UUID targetUuid;
        final Vec3 originPos;
        int tick = 0;
        boolean madeInvisible = false;

        ActiveBackstabStep(ServerPlayer player, ServerLevel level, @Nullable LivingEntity target,
                           float baseDmg, float armorPierce, float deepWoundsBonus, float critMult) {
            this.player = player;
            this.level = level;
            this.targetUuid = target != null ? target.getUUID() : null;
            this.originPos = player.position();
            this.baseDmg = baseDmg;
            this.armorPierce = armorPierce;
            this.deepWoundsBonus = deepWoundsBonus;
            this.critMult = critMult;
        }
    }

    /** Trạng thái **Ruler's Authority Dagger Toss (`0.85s` / `17 ticks`)**: Ném 2 đoản đao xoay 6b chém 4 hit rồi hút về tay ở `0.65s` + dash chém bồi! */
    private static final class ActiveDaggerToss {
        final ServerPlayer player;
        final ServerLevel level;
        final Vec3 startPos;
        final Vec3 dir;
        final float yawDeg;
        final float pitchDeg;
        final float baseDmg;
        final float armorPierce;
        final float deepWoundsBonus;
        int tick = 0;

        ActiveDaggerToss(ServerPlayer player, ServerLevel level, float baseDmg, float armorPierce, float deepWoundsBonus) {
            this.player = player;
            this.level = level;
            this.startPos = player.position().add(0.0, 1.05, 0.0);
            this.yawDeg = player.getYRot();
            this.pitchDeg = Mth.clamp(player.getXRot(), -35.0F, 35.0F);
            this.dir = Vec3.directionFromRotation(this.pitchDeg * 0.45F, this.yawDeg).normalize();
            this.baseDmg = baseDmg;
            this.armorPierce = armorPierce;
            this.deepWoundsBonus = deepWoundsBonus;
        }
    }

    /** Trạng thái **Aerial Shadow Reaper Hit 3 (Thiên Thạch Đen)**: Lao cắm đầu `motionY = -1.4`, nổ sóng bóng tối khi chạm đất! */
    private static final class ActiveAirDive {
        final ServerPlayer player;
        final ServerLevel level;
        final float baseDmg;
        final float armorPierce;
        final float deepWoundsBonus;
        int tick = 0;

        ActiveAirDive(ServerPlayer player, ServerLevel level, float baseDmg, float armorPierce, float deepWoundsBonus) {
            this.player = player;
            this.level = level;
            this.baseDmg = baseDmg;
            this.armorPierce = armorPierce;
            this.deepWoundsBonus = deepWoundsBonus;
        }
    }

    /** Trạng thái 3 giai đoạn (`1.80s` / `36 ticks`) cho tuyệt kỹ **Tử Vong Liên Kích — Mutilation**! */
    private static final class ActiveMutilation {
        final ServerPlayer player;
        final ServerLevel level;
        final float lifestealPct;
        final float totalArmorPierce;
        final float critChance;
        final float critMult;
        final float deepWoundsBonus;
        final float baseDamage;
        final float maxTotalLifesteal;

        @Nullable
        UUID lockedTargetUuid;
        Vec3 anchorPos;
        int tick = 0;
        boolean madeInvisible = false;
        boolean dropImpacted = false;
        float totalHealedSoFar = 0.0F;
        int afterimageCounter = 0;

        ActiveMutilation(ServerPlayer player, ServerLevel level, ItemStack stack,
                         @Nullable LivingEntity lockedTarget, Vec3 anchorPos) {
            this.player = player;
            this.level = level;
            this.lockedTargetUuid = lockedTarget != null ? lockedTarget.getUUID() : null;
            this.anchorPos = anchorPos;

            WeaponsConfig cfg = WeaponsConfig.get();
            int lifeLv = ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL);
            int pierceLv = ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE);
            int critLv = ModEnchantments.getLevel(level, stack, ModEnchantments.CRITICAL_STRIKE);
            int woundsLv = ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS);

            this.lifestealPct = cfg.getLifestealPercent(lifeLv);
            this.totalArmorPierce = Mth.clamp(cfg.dashArmorPierceBonus + cfg.getArmorPiercePercent(pierceLv) + 0.15F, 0.25F, 0.85F);
            this.critChance = Math.max(0.35F, cfg.getCriticalChance(critLv) + 0.25F);
            this.critMult = cfg.criticalDamageMultiplier;
            this.deepWoundsBonus = cfg.getDeepWoundsBonus(woundsLv);
            this.baseDamage = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            this.maxTotalLifesteal = cfg.maxDashLifestealTotal;
        }

        Vec3 resolveLiveAnchor() {
            if (this.lockedTargetUuid != null) {
                Entity e = this.level.getEntity(this.lockedTargetUuid);
                if (e instanceof LivingEntity living && living.isAlive()) {
                    this.anchorPos = living.position();
                }
            }
            return this.anchorPos;
        }
    }

    @Nullable
    public static LivingEntity resolveRealLivingTarget(@Nullable Entity entity) {
        if (entity == null) return null;
        if (entity instanceof LivingEntity living) return living;
        if (entity instanceof CinderDragonHitboxPartEntity part) return part.getParentBoss();
        if (entity instanceof NightmareHitboxPartEntity part) return part.getParentBoss();
        if (entity instanceof HydraHitboxPartEntity part) return part.getParentBoss();
        if (entity instanceof JormungandrHitboxPartEntity part) return part.getParentBoss();
        return null;
    }

    public static boolean isHoldingDualBlade(LivingEntity entity) {
        return entity != null && entity.getMainHandItem().is(ModItems.DUAL_KNIFE);
    }

    public static boolean isOffhandPenaltyActive(LivingEntity entity) {
        return WeaponsConfig.get().requireEmptyOffhand
                && isHoldingDualBlade(entity)
                && !entity.getOffhandItem().isEmpty();
    }

    public static boolean isPlayerDashing(Player player) {
        return player != null && (ACTIVE_MUTILATIONS.containsKey(player.getUUID())
                || ACTIVE_DAGGER_TOSSES.containsKey(player.getUUID())
                || ACTIVE_AIR_DIVES.containsKey(player.getUUID()));
    }

    /** Miễn nhiễm sát thương (I-frame) cho Mutilation, Shadow Mirage Dodge, Parry, Backstab Stealth và miễn rơi Thiên Thạch Đen! */
    public static boolean isDashInvulnerable(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof Player player) || source == null) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        long now = player.level().getGameTime();
        PlayerCombatState st = PLAYER_STATES.get(player.getUUID());
        if (source.is(DamageTypeTags.IS_FALL)) {
            if (ACTIVE_MUTILATIONS.containsKey(player.getUUID()) || ACTIVE_AIR_DIVES.containsKey(player.getUUID())) {
                return true;
            }
            if (st != null && now <= st.fallImmuneUntilTick) {
                return true;
            }
        }
        if (st != null && (now <= st.mirageInvulnUntilTick || now <= st.parryInvulnUntilTick || now <= st.stealthUntilTick)) {
            return true;
        }
        ActiveMutilation mut = ACTIVE_MUTILATIONS.get(player.getUUID());
        return mut != null && mut.tick >= 2 && mut.tick <= 30;
    }

    // ==================== HỆ THỐNG ĐỠ & NÉ PHẢN CÔNG SÁT THỦ (ASSASSIN GUARD & PARRY) ====================

    public static void onStartGuard(ServerPlayer player) {
        PlayerCombatState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerCombatState());
        st.guardStartTick = player.level().getGameTime();
    }

    public static void onReleaseGuard(ServerPlayer player) {
        PlayerCombatState st = PLAYER_STATES.get(player.getUUID());
        if (st != null) {
            st.guardStartTick = -1000L;
        }
    }

    /**
     * Xử lý toàn bộ 4 Thế Đỡ & Né Phản Công của Sung Jin-Woo tại `@At("HEAD")` của `LivingEntity.hurt(...)`:
     * 1. **Shadow Mirage Dodge**: Bấm đỡ chuẩn nhịp hoặc đang đỡ khi chịu đòn diện rộng / nổ Creeper / sát thương lớn (>=10) → hóa bóng đen `0.2s` để lại Tàn Ảnh + lướt né `2.5b` quỳ một gối!
     * 2. **Dagger Deflect Parry (`0.18s`)**: Đỡ chuẩn nhịp đòn thường → 0% sát thương, hất văng vũ khí địch (tóe tia lửa tím), mở khóa **Phản Công Đoạt Mệnh** (`0.85s`)!
     * 3. **Low Reverse Sweep Guard**: `Shift + Giữ RMB` hoặc đòn tầm thấp / đạn sát đất → giảm 65% sát thương (chặn sạch đạn)!
     * 4. **Shadow Cross Block**: Giữ RMB bình thường → giảm 50% sát thương (chặn sạch đạn), giữ tốc chạy cao!
     */
    public static boolean tryGuardOrParryIncomingDamage(LivingEntity self, DamageSource source, float amount) {
        if (REENTRANT_GUARD_DAMAGE.get() || !(self instanceof ServerPlayer player)) {
            return false;
        }
        if (!isHoldingDualBlade(player) || !player.getOffhandItem().isEmpty()) {
            return false;
        }
        if (!player.isUsingItem() || player.getUsedItemHand() != InteractionHand.MAIN_HAND) {
            return false;
        }
        if (source == null || amount <= 0.0F
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FIRE)
                || source.is(ModDamageTypes.BLEEDING)) {
            return false;
        }

        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        PlayerCombatState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerCombatState());
        long guardElapsed = st.guardStartTick > 0L ? (now - st.guardStartTick) : 999L;
        boolean perfectWindow = guardElapsed >= 0L && guardElapsed <= PERFECT_PARRY_WINDOW_TICKS;

        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        boolean isExplosion = source.is(DamageTypeTags.IS_EXPLOSION) || source.getMsgId().contains("explosion");
        boolean isBossHeavy = (attacker instanceof BossHealthHolder || attacker instanceof BossDefenseHolder) && amount >= 8.0F;
        boolean isHeavyOrAoe = isExplosion || amount >= 10.5F || isBossHeavy;

        // 1. SHADOW MIRAGE DODGE (Né tan biến bóng tối trước đòn diện rộng / vụ nổ / sát thương lớn!)
        if (isHeavyOrAoe && (perfectWindow || (now - st.lastMirageDodgeTick >= 40L && guardElapsed <= 12L))) {
            triggerShadowMirageDodge(level, player, st, source, attacker, now);
            return true;
        }

        // 2. DAGGER DEFLECT PARRY (Bấm Chuột Phải chuẩn nhịp trong 0.18s — hất văng vũ khí + mở Phản Công Đoạt Mệnh!)
        if (perfectWindow) {
            triggerDaggerDeflectParry(level, player, st, attacker, direct, now);
            return true;
        }

        // 3 & 4. SHADOW CROSS BLOCK (50% DR) / LOW REVERSE SWEEP GUARD (65% DR, Shift hoặc đòn thấp)
        boolean lowAttack = player.isShiftKeyDown()
                || (direct != null && direct.getY() < player.getY() + 0.85)
                || (attacker instanceof LivingEntity la && la.getBbHeight() <= 1.25F);

        // Chặn sạch tên/đạn bay tới phía trước!
        if (direct instanceof Projectile proj) {
            Vec3 toProj = proj.position().subtract(player.getEyePosition());
            Vec3 look = player.getLookAngle();
            if (toProj.lengthSqr() < 1e-4 || toProj.normalize().dot(look) > -0.15) {
                Vec3 bounce = look.normalize().scale(1.1);
                proj.setDeltaMovement(bounce);
                proj.hurtMarked = true;
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.95F, 1.45F);
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_GUARD_BLOCK_SPARK,
                        player.getId(), (byte) (lowAttack ? 1 : 0), (byte) 1,
                        player.getX(), player.getY() + (lowAttack ? 0.55 : 1.15), player.getZ(),
                        player.getYRot(), 0.0F, 0.0F
                ));
                return true;
            }
        }

        float reduced = amount * (lowAttack ? 0.35F : 0.50F);
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, lowAttack ? 1.38F : 1.22F);
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_GUARD_BLOCK_SPARK,
                player.getId(), (byte) (lowAttack ? 1 : 0), (byte) 0,
                player.getX(), player.getY() + (lowAttack ? 0.55 : 1.15), player.getZ(),
                player.getYRot(), 0.0F, 0.0F
        ));
        if (reduced > 0.05F) {
            REENTRANT_GUARD_DAMAGE.set(Boolean.TRUE);
            try {
                player.hurt(source, reduced);
            } finally {
                REENTRANT_GUARD_DAMAGE.set(Boolean.FALSE);
            }
        }
        return true;
    }

    private static void triggerDaggerDeflectParry(ServerLevel level, ServerPlayer player, PlayerCombatState st,
                                                  @Nullable Entity attacker, @Nullable Entity direct, long now) {
        st.parryCounterUntilTick = now + PARRY_COUNTER_WINDOW_TICKS;
        st.parryInvulnUntilTick = now + 6L;
        player.stopUsingItem();

        Vec3 sparkPos = player.position().add(Vec3.directionFromRotation(0.0F, player.getYRot()).scale(0.95)).add(0.0, 1.25, 0.0);
        if (direct instanceof Projectile proj) {
            Vec3 back = player.getLookAngle().normalize().scale(1.65);
            proj.setDeltaMovement(back);
            proj.hurtMarked = true;
        }
        if (attacker instanceof LivingEntity livingAttacker && livingAttacker != player) {
            Vec3 away = livingAttacker.position().subtract(player.position());
            Vec3 dir = away.horizontalDistanceSqr() > 1e-4
                    ? new Vec3(away.x, 0.0, away.z).normalize()
                    : Vec3.directionFromRotation(0.0F, player.getYRot());
            livingAttacker.push(dir.x * 0.72, 0.24, dir.z * 0.72);
            livingAttacker.hurtMarked = true;
            livingAttacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 3, false, false, true));
            livingAttacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 24, 1, false, false, true));
            sparkPos = player.position().add(livingAttacker.position()).scale(0.5).add(0.0, 1.15, 0.0);
        }

        level.playSound(null, sparkPos.x, sparkPos.y, sparkPos.z,
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.72F, 1.85F);
        level.playSound(null, sparkPos.x, sparkPos.y, sparkPos.z,
                ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 1.05F, 1.38F);
        ModNetworking.sendShakeNearby(level, sparkPos, 16.0, 0.36F, 4);
        ModNetworking.sendDualBladeComboNearby(level, player.position(), new DualBladeComboPayload(
                player.getId(),
                DualBladeMoveType.DAGGER_DEFLECT_PARRY.id,
                DualBladeMoveType.DAGGER_DEFLECT_PARRY.baseDisplayTicks,
                1.0F,
                player.getYRot(),
                (byte) 2,
                true, sparkPos.x, sparkPos.y, sparkPos.z
        ));
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_PARRY_DEFLECT_SPARK,
                player.getId(), (byte) 0, (byte) 2,
                sparkPos.x, sparkPos.y, sparkPos.z,
                player.getYRot(), 0.0F, 0.0F
        ));
    }

    private static void triggerShadowMirageDodge(ServerLevel level, ServerPlayer player, PlayerCombatState st,
                                                 DamageSource source, @Nullable Entity attacker, long now) {
        st.lastMirageDodgeTick = now;
        st.mirageInvulnUntilTick = now + 9L;
        st.parryCounterUntilTick = now + PARRY_COUNTER_WINDOW_TICKS;
        player.stopUsingItem();

        Vec3 oldPos = player.position();
        float oldYaw = player.getYRot();

        // Tính hướng lướt né 2.5 blocks (lùi về sau hoặc tạt ngang tránh đòn nổ/quét)
        Vec3 threatDir;
        if (attacker != null && attacker != player) {
            Vec3 away = oldPos.subtract(attacker.position());
            threatDir = away.horizontalDistanceSqr() > 1e-4
                    ? new Vec3(away.x, 0.0, away.z).normalize()
                    : Vec3.directionFromRotation(0.0F, oldYaw).scale(-1.0);
        } else if (source.getSourcePosition() != null) {
            Vec3 away = oldPos.subtract(source.getSourcePosition());
            threatDir = away.horizontalDistanceSqr() > 1e-4
                    ? new Vec3(away.x, 0.0, away.z).normalize()
                    : Vec3.directionFromRotation(0.0F, oldYaw).scale(-1.0);
        } else {
            threatDir = Vec3.directionFromRotation(0.0F, oldYaw).scale(-1.0);
        }
        // Ưu tiên lùi chéo 2.5 blocks an toàn (nếu sau lưng kẹt tường thì né ngang trái/phải!)
        Vec3 right = new Vec3(-threatDir.z, 0.0, threatDir.x);
        Vec3[] candidates = new Vec3[] {
                oldPos.add(threatDir.scale(2.5)),
                oldPos.add(right.scale(2.5)),
                oldPos.add(right.scale(-2.5)),
                oldPos.add(threatDir.scale(1.4))
        };
        Vec3 dest = oldPos;
        for (Vec3 cand : candidates) {
            Vec3 safe = resolveSafePosition(level, player, oldPos, cand);
            if (safe.distanceToSqr(oldPos) > 1.2) {
                dest = safe;
                break;
            }
        }

        player.setPos(dest.x, dest.y, dest.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.hurtMarked = true;
        if (player.connection != null) {
            player.connection.teleport(dest.x, dest.y, dest.z, 0.0F, 0.0F, KEEP_LOOK_FLAGS);
        }

        level.playSound(null, oldPos.x, oldPos.y + 1.0, oldPos.z,
                ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 1.05F, 0.72F);
        level.playSound(null, dest.x, dest.y + 1.0, dest.z,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85F, 1.35F);
        ModNetworking.sendDualBladeComboNearby(level, dest, new DualBladeComboPayload(
                player.getId(),
                DualBladeMoveType.SHADOW_MIRAGE_DODGE.id,
                DualBladeMoveType.SHADOW_MIRAGE_DODGE.baseDisplayTicks,
                1.0F,
                player.getYRot(),
                (byte) 2,
                false, 0.0, 0.0, 0.0
        ));
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_MIRAGE_DECOY_SHATTER,
                player.getId(), (byte) 0, (byte) 2,
                oldPos.x, oldPos.y, oldPos.z,
                oldYaw, (float) dest.x, (float) dest.z
        ));
    }

    @Nullable
    public static ActiveHitContext getActiveHit() {
        return ACTIVE_HIT.get();
    }

    public static float getActiveArmorPierceFraction(LivingEntity victim, DamageSource source) {
        if (source == null || source.is(DamageTypeTags.BYPASSES_ARMOR) || source.is(ModDamageTypes.BLEEDING)) {
            return 0.0F;
        }
        Float override = OVERRIDE_ARMOR_PIERCE.get();
        if (override != null && override > 0.0F) {
            return override;
        }
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx != null && ctx.directFullHit && ctx.realTarget == victim && source.getEntity() == ctx.player) {
            return ctx.armorPiercePercent;
        }
        return 0.0F;
    }

    public static void recordPostMitigationDamage(LivingEntity victim, DamageSource source, float finalDamage) {
        if (victim == null || victim.level().isClientSide || source == null || source.is(ModDamageTypes.BLEEDING)) {
            return;
        }
        if (OVERRIDE_ARMOR_PIERCE.get() != null) {
            OVERRIDE_POST_MITIGATION.set(Math.max(0.0F, finalDamage));
        }
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx != null && ctx.directFullHit && ctx.realTarget == victim && source.getEntity() == ctx.player) {
            ctx.postMitigationDamage = Math.max(0.0F, finalDamage);
        }
    }

    // ==================== TUYỆT KỸ [R]: TỬ VONG LIÊN KÍCH — MUTILATION (1.80s / 36 TICKS) ====================

    public static boolean startMutilation(ServerPlayer player, ItemStack stack) {
        if (!player.isAlive() || player.isSpectator() || !stack.is(ModItems.DUAL_KNIFE)) {
            return false;
        }
        WeaponsConfig cfg = WeaponsConfig.get();
        if (cfg.requireEmptyOffhand && !player.getOffhandItem().isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.abyssalrpg.dual_knife.dash_need_empty_offhand")
                            .withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (ACTIVE_MUTILATIONS.containsKey(player.getUUID()) || player.getCooldowns().isOnCooldown(ModItems.DUAL_KNIFE)) {
            return false;
        }

        ServerLevel level = player.serverLevel();
        player.stopUsingItem();
        player.getCooldowns().addCooldown(ModItems.DUAL_KNIFE, cfg.dashCooldownTicks);
        if (cfg.dashDurabilityCost > 0 && !player.getAbilities().instabuild) {
            stack.hurtAndBreak(cfg.dashDurabilityCost, player, EquipmentSlot.MAINHAND);
        }

        LivingEntity bestTarget = findAimedTarget(level, player, 12.0, 3.5);
        Vec3 anchor;
        if (bestTarget != null) {
            anchor = bestTarget.position();
        } else {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            HitResult blockHit = level.clip(new ClipContext(eye, eye.add(look.scale(6.0)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double fallbackDist = (blockHit.getType() == HitResult.Type.BLOCK)
                    ? Math.max(2.0, blockHit.getLocation().distanceTo(eye) - 0.5)
                    : 6.0;
            Vec3 flatLook = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            anchor = player.position().add(flatLook.scale(fallbackDist));
        }

        ActiveMutilation mut = new ActiveMutilation(player, level, stack, bestTarget, anchor);
        ACTIVE_MUTILATIONS.put(player.getUUID(), mut);

        level.playSound(null, player.getX(), player.getY() + 0.9, player.getZ(),
                ModSounds.DUAL_BLADE_DASH_CHARGE, SoundSource.PLAYERS, 1.05F, 0.72F);
        ModNetworking.sendDualBladeComboNearby(level, player.position(), new DualBladeComboPayload(
                player.getId(),
                DualBladeMoveType.MUTILATION_VANISH.id,
                DualBladeMoveType.MUTILATION_VANISH.baseDisplayTicks,
                1.0F,
                player.getYRot(),
                (byte) 1,
                false, 0.0, 0.0, 0.0
        ));
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_MUTILATION_VANISH,
                player.getId(), (byte) 0, (byte) 1,
                player.getX(), player.getY() + 0.95, player.getZ(),
                (float) anchor.x, (float) (anchor.y + 1.0), (float) anchor.z
        ));
        return true;
    }

    @Nullable
    private static LivingEntity findAimedTarget(ServerLevel level, Player player, double maxRange, double coneInflate) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 rayEnd = eye.add(look.scale(maxRange));
        HitResult blockHit = level.clip(new ClipContext(eye, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double maxDist = (blockHit.getType() == HitResult.Type.BLOCK)
                ? Math.max(2.0, blockHit.getLocation().distanceTo(eye) - 0.35)
                : maxRange;

        LivingEntity bestTarget = null;
        double bestScore = Double.MAX_VALUE;
        AABB searchBox = new AABB(player.position(), eye.add(look.scale(maxDist))).inflate(coneInflate, 2.5, coneInflate);
        for (Entity cand : level.getEntities(player, searchBox, e -> e.isAlive() && e.isPickable() && e != player)) {
            LivingEntity real = resolveRealLivingTarget(cand);
            if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
            Vec3 to = real.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > maxDist + 1.0) continue;
            double dot = dist > 1e-4 ? to.normalize().dot(look) : 1.0;
            if (dot < 0.25 && dist > 4.5) continue;
            double score = dist * (1.35 - Math.max(0.0, dot));
            if (score < bestScore) {
                bestScore = score;
                bestTarget = real;
            }
        }
        return bestTarget;
    }

    private static boolean tickActiveMutilation(ActiveMutilation m) {
        ServerPlayer player = m.player;
        ServerLevel level = m.level;
        if (!player.isAlive() || player.isRemoved() || player.level() != level) {
            restoreVisibility(m);
            return true;
        }

        int t = m.tick;
        m.tick++;
        Vec3 anchor = m.resolveLiveAnchor();
        player.fallDistance = 0.0F;

        if (t < 6) {
            Vec3 curVel = player.getDeltaMovement();
            player.setDeltaMovement(curVel.x * 0.25, Math.min(curVel.y, 0.0), curVel.z * 0.25);
            player.hurtMarked = true;
            if (t == 5) {
                player.setInvisible(true);
                m.madeInvisible = true;
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 1.05F, 0.76F);
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_MUTILATION_VANISH,
                        player.getId(), (byte) 1, (byte) 1,
                        player.getX(), player.getY() + 0.95, player.getZ(),
                        (float) anchor.x, (float) (anchor.y + 1.0), (float) anchor.z
                ));
                ModNetworking.sendDualBladeComboNearby(level, anchor, new DualBladeComboPayload(
                        player.getId(),
                        DualBladeMoveType.MUTILATION_BLITZ.id,
                        DualBladeMoveType.MUTILATION_BLITZ.baseDisplayTicks,
                        1.0F,
                        player.getYRot(),
                        (byte) 2,
                        false, 0.0, 0.0, 0.0
                ));
                List<Vec3> blitzTargets = collectBlitzTargetCenters(level, player, anchor, 4.0);
                if (blitzTargets.isEmpty()) {
                    blitzTargets.add(anchor.add(0.0, 1.0, 0.0));
                }
                ModNetworking.sendDualBladeDashVfxNearby(level, anchor, new DualBladeDashVfxPayload(
                        player.getId(),
                        player.getX(), player.getY() + 1.0, player.getZ(),
                        anchor.x, anchor.y + 1.0, anchor.z,
                        player.getYRot(),
                        blitzTargets
                ));
            }
            return false;
        }

        if (t <= 24) {
            if (!m.madeInvisible) {
                player.setInvisible(true);
                m.madeInvisible = true;
            }
            double orbitAng = (t - 6) * 0.95;
            Vec3 desired = anchor.add(Math.cos(orbitAng) * 2.15, 0.35, Math.sin(orbitAng) * 2.15);
            Vec3 safeOrbit = resolveSafePosition(level, player, anchor.add(0, 0.35, 0), desired);
            player.setPos(safeOrbit.x, safeOrbit.y, safeOrbit.z);
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            if (player.connection != null) {
                player.connection.teleport(safeOrbit.x, safeOrbit.y, safeOrbit.z, 0.0F, 0.0F, KEEP_LOOK_FLAGS);
            }

            if (t == 6 || t == 8 || t == 11 || t == 13 || t == 16 || t == 18 || t == 21 || t == 23) {
                int idx = m.afterimageCounter++;
                double ang = (idx * 2.399963) + (level.random.nextDouble() - 0.5) * 0.55;
                double rad = 1.45 + level.random.nextDouble() * 1.45;
                double yOff = (idx % 3 == 2) ? (1.15 + level.random.nextDouble() * 0.85) : 0.05;
                Vec3 clonePos = anchor.add(Math.cos(ang) * rad, yOff, Math.sin(ang) * rad);
                float cloneYaw = (float) (Mth.atan2(anchor.z - clonePos.z, anchor.x - clonePos.x) * Mth.RAD_TO_DEG) - 90.0F;
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_MUTILATION_AFTERIMAGE,
                        player.getId(), (byte) (idx % 4), (byte) 2,
                        clonePos.x, clonePos.y, clonePos.z,
                        cloneYaw, (float) anchor.x, (float) anchor.z
                ));
                deliverMutilationBlitzBurst(m, anchor, (t == 6 || t == 13 || t == 21) ? 2 : 1);
                level.playSound(null, anchor.x, anchor.y + 1.0, anchor.z,
                        (idx % 2 == 0) ? ModSounds.DUAL_BLADE_SLASH : ModSounds.DUAL_BLADE_CRIT,
                        SoundSource.PLAYERS, 0.92F, 1.18F + level.random.nextFloat() * 0.32F);
            }
            return false;
        }

        if (t == 25) {
            restoreVisibility(m);
            Vec3 above = resolveSafePosition(level, player, anchor.add(0, 0.4, 0), anchor.add(0.0, 3.0, 0.0));
            player.setPos(above.x, above.y, above.z);
            player.setDeltaMovement(0.0, -1.50, 0.0);
            player.hurtMarked = true;
            if (player.connection != null) {
                player.connection.teleport(above.x, above.y, above.z, 0.0F, 0.0F, KEEP_LOOK_FLAGS);
            }
            level.playSound(null, above.x, above.y, above.z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.85F, 1.45F);
            ModNetworking.sendDualBladeComboNearby(level, above, new DualBladeComboPayload(
                    player.getId(),
                    DualBladeMoveType.MUTILATION_DROP.id,
                    DualBladeMoveType.MUTILATION_DROP.baseDisplayTicks,
                    1.0F,
                    player.getYRot(),
                    (byte) 2,
                    false, 0.0, 0.0, 0.0
            ));
            return false;
        }

        if (!m.dropImpacted && t <= 29) {
            if (player.onGround() || player.isInWater() || t == 29) {
                m.dropImpacted = true;
                triggerExecutionShockwave(m, player.position());
            } else {
                player.setDeltaMovement(0.0, -1.50, 0.0);
                player.hurtMarked = true;
            }
        }

        if (t >= 36) {
            restoreVisibility(m);
            return true;
        }
        return false;
    }

    private static void restoreVisibility(ActiveMutilation m) {
        if (m.madeInvisible) {
            m.player.setInvisible(false);
            m.madeInvisible = false;
        }
    }

    private static Vec3 resolveSafePosition(ServerLevel level, ServerPlayer player, Vec3 from, Vec3 desired) {
        HitResult hit = level.clip(new ClipContext(
                from.add(0.0, 0.5, 0.0), desired.add(0.0, 0.5, 0.0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            Vec3 loc = hit.getLocation();
            Vec3 back = from.add(0.0, 0.5, 0.0).subtract(loc);
            if (back.lengthSqr() > 1e-4) {
                loc = loc.add(back.normalize().scale(0.55));
            }
            return new Vec3(loc.x, Math.max(from.y, loc.y - 0.5), loc.z);
        }
        return desired;
    }

    private static List<Vec3> collectBlitzTargetCenters(ServerLevel level, ServerPlayer player, Vec3 anchor, double radius) {
        AABB box = new AABB(anchor.x - radius, anchor.y - 1.5, anchor.z - radius,
                anchor.x + radius, anchor.y + 3.2, anchor.z + radius);
        List<Vec3> out = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
            LivingEntity real = resolveRealLivingTarget(cand);
            if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
            if (!seen.add(real.getUUID())) continue;
            out.add(real.getBoundingBox().getCenter());
            if (out.size() >= DualBladeDashVfxPayload.MAX_SYNC_TARGETS) break;
        }
        return out;
    }

    private static void deliverMutilationBlitzBurst(ActiveMutilation m, Vec3 anchor, int hitsCount) {
        ServerPlayer player = m.player;
        ServerLevel level = m.level;
        AABB box = new AABB(anchor.x - 3.8, anchor.y - 1.5, anchor.z - 3.8,
                anchor.x + 3.8, anchor.y + 3.4, anchor.z + 3.8);
        Set<UUID> seen = new HashSet<>();
        OVERRIDE_ARMOR_PIERCE.set(m.totalArmorPierce);
        try {
            for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                LivingEntity real = resolveRealLivingTarget(cand);
                if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                if (!seen.add(real.getUUID())) continue;
                applyBleeding(level, player, real, m.deepWoundsBonus, 1);
                real.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 14, 4, false, false, false));

                for (int h = 0; h < hitsCount && real.isAlive(); h++) {
                    float dmg = m.baseDamage * 0.42F;
                    if (m.deepWoundsBonus > 0.0F && real.hasEffect(ModEffects.BLEEDING)) {
                        dmg *= (1.0F + m.deepWoundsBonus);
                    }
                    if (level.random.nextFloat() < m.critChance) {
                        dmg *= m.critMult;
                    }
                    float hpBefore = real.getHealth();
                    real.invulnerableTime = 0;
                    real.hurtTime = 0;
                    OVERRIDE_POST_MITIGATION.remove();
                    if (cand.hurt(player.damageSources().playerAttack(player), dmg)) {
                        if (real.isAlive()) {
                            Vec3 v = real.getDeltaMovement();
                            real.setDeltaMovement(v.x * 0.15, Math.min(v.y, 0.04), v.z * 0.15);
                            real.hurtMarked = true;
                        }
                        if (m.lifestealPct > 0.0F && m.totalHealedSoFar < m.maxTotalLifesteal) {
                            Float post = OVERRIDE_POST_MITIGATION.get();
                            float actual = (post != null && post > 0.0F)
                                    ? Math.min(post, Math.max(0.0F, hpBefore))
                                    : Math.max(0.0F, hpBefore - real.getHealth());
                            float heal = Math.min(actual * m.lifestealPct, m.maxTotalLifesteal - m.totalHealedSoFar);
                            if (heal > 0.01F) {
                                player.heal(heal);
                                m.totalHealedSoFar += heal;
                            }
                        }
                    }
                }
            }
        } finally {
            OVERRIDE_ARMOR_PIERCE.remove();
            OVERRIDE_POST_MITIGATION.remove();
        }
    }

    private static void triggerExecutionShockwave(ActiveMutilation m, Vec3 impact) {
        detonateShadowShockwave(m.level, m.player, impact, 4.6, m.baseDamage * 2.25F * m.critMult,
                Math.min(0.90F, m.totalArmorPierce + 0.15F), m.deepWoundsBonus,
                DualBladeVfxPayload.KIND_MUTILATION_EXECUTION, 0.92F);
    }

    private static void detonateShadowShockwave(ServerLevel level, ServerPlayer player, Vec3 impact, double radius,
                                                float baseDmg, float armorPierce, float deepWoundsBonus,
                                                byte vfxKind, float shakeIntensity) {
        AABB box = new AABB(impact.x - radius, impact.y - 1.5, impact.z - radius,
                impact.x + radius, impact.y + 3.2, impact.z + radius);
        Set<UUID> seen = new HashSet<>();
        OVERRIDE_ARMOR_PIERCE.set(armorPierce);
        try {
            for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                LivingEntity real = resolveRealLivingTarget(cand);
                if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                if (!seen.add(real.getUUID())) continue;
                if (real.position().subtract(impact).horizontalDistanceSqr() > radius * radius) continue;
                float dmg = baseDmg;
                if (deepWoundsBonus > 0.0F && real.hasEffect(ModEffects.BLEEDING)) {
                    dmg *= (1.0F + deepWoundsBonus);
                }
                real.invulnerableTime = 0;
                real.hurtTime = 0;
                if (cand.hurt(player.damageSources().playerAttack(player), dmg)) {
                    applyBleeding(level, player, real, deepWoundsBonus, 2);
                    Vec3 out = real.position().subtract(impact);
                    Vec3 dir = out.horizontalDistanceSqr() > 1e-4
                            ? new Vec3(out.x, 0.0, out.z).normalize()
                            : Vec3.directionFromRotation(0.0F, player.getYRot());
                    real.push(dir.x * 0.95, 0.54, dir.z * 0.95);
                    real.hurtMarked = true;
                }
            }
        } finally {
            OVERRIDE_ARMOR_PIERCE.remove();
        }
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.15F, 0.85F);
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.90F, 0.65F);
        level.playSound(null, impact.x, impact.y, impact.z,
                ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.15F, 0.78F);
        ModNetworking.sendShakeNearby(level, impact, 24.0, shakeIntensity, 8);
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                vfxKind,
                player.getId(), (byte) 0, (byte) 2,
                impact.x, impact.y + 0.15, impact.z,
                (float) radius, 0.0F, 0.0F
        ));
    }

    // ==================== 4 NHÁNH COMBO MỞ RỘNG & 5 HIT COMBO ====================

    public static int computeHurtResistanceTicks(Player player) {
        WeaponsConfig cfg = WeaponsConfig.get();
        int base = cfg.dualBladeHurtResistanceTicks;
        double speed = player.getAttributeValue(Attributes.ATTACK_SPEED);
        if (speed >= 3.50) return Math.min(base, 4);
        if (speed >= 2.95) return Math.min(base, 5);
        return base;
    }

    /** Xác định đòn tiếp theo cho cả Client lẫn Server (tự nhận diện Parry Counter, Không chiến, Shift Backstab, Delay Dagger Toss & 5 Hit cơ bản). */
    public static DualBladeMoveType resolveMoveType(Player player, int comboStep, boolean offhandOccupied) {
        if (offhandOccupied) {
            return DualBladeMoveType.COMBO_1;
        }
        return DualBladeMoveType.comboByIndex(comboStep);
    }

    private static DualBladeMoveType resolveServerNextMove(ServerPlayer player, PlayerCombatState st,
                                                           boolean offhandOccupied, long now) {
        if (offhandOccupied) {
            return DualBladeMoveType.COMBO_1;
        }
        // 1. Ưu tiên cao nhất: Phản Công Đoạt Mệnh trong 0.85s sau Parry / Mirage Dodge!
        if (now <= st.parryCounterUntilTick) {
            st.parryCounterUntilTick = -1000L;
            return DualBladeMoveType.PARRY_LETHAL_COUNTER;
        }
        // 2. Nhánh 4: Không Chiến Bóng Đêm (Aerial Shadow Reaper — đánh khi ở trên không!)
        boolean airborne = !player.onGround() && !player.isInWater() && !player.isFallFlying() && !player.isPassenger();
        if (airborne) {
            if (now - st.lastAirSwingGameTime > 24L) {
                st.airComboStep = 0;
            }
            DualBladeMoveType airMove = DualBladeMoveType.aerialByIndex(st.airComboStep);
            st.airComboStep = (st.airComboStep + 1) % 3;
            st.lastAirSwingGameTime = now;
            return airMove;
        }
        // 3. Nhánh 2: Ảnh Bộ Cắt Cổ (Shift + Attack -> Shadow Step Backstab!)
        if (player.isShiftKeyDown()) {
            return DualBladeMoveType.SHADOW_STEP_BACKSTAB;
        }
        // 4. Nhánh 3: Triệu Hồi Bão Dao (Delay Combo: Hit 1/2 -> đợi ~0.25s -> đánh -> Ruler's Authority Dagger Toss!)
        long elapsed = now - st.lastSwingGameTime;
        if ((st.lastMove == DualBladeMoveType.COMBO_1 || st.lastMove == DualBladeMoveType.COMBO_2)
                && elapsed >= DELAY_TOSS_MIN_TICKS && elapsed <= DELAY_TOSS_MAX_TICKS) {
            return DualBladeMoveType.RULERS_DAGGER_TOSS;
        }
        if (elapsed > COMBO_RESET_TICKS) {
            st.nextComboStep = 0;
        }
        return DualBladeMoveType.comboByIndex(st.nextComboStep);
    }

    @Nullable
    public static ActiveHitContext beginPlayerAttack(Player player, Entity rawTarget) {
        if (player.level().isClientSide || !isHoldingDualBlade(player) || isPlayerDashing(player)) {
            return null;
        }
        ItemStack stack = player.getMainHandItem();
        LivingEntity realTarget = resolveRealLivingTarget(rawTarget);
        float strength = player.getAttackStrengthScale(0.5F);
        boolean offhandOccupied = isOffhandPenaltyActive(player);
        boolean directFullHit = strength >= 0.72F;

        PlayerCombatState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerCombatState());
        long now = player.level().getGameTime();
        DualBladeMoveType moveType = (player instanceof ServerPlayer sp)
                ? resolveServerNextMove(sp, st, offhandOccupied, now)
                : resolveMoveType(player, st.nextComboStep, offhandOccupied);
        int comboStep = moveType.isBasicCombo() ? moveType.id : 0;

        WeaponsConfig cfg = WeaponsConfig.get();
        float lifestealPct = 0.0F;
        float armorPiercePct = 0.0F;
        float deepWoundsDmgBonus = 0.0F;
        float deepWoundsBleedBonus = 0.0F;
        boolean critTriggered = false;
        float critMult = 1.0F;

        if (realTarget != null && directFullHit) {
            int lifeLv = ModEnchantments.getLevel(player.level(), stack, ModEnchantments.LIFESTEAL);
            int pierceLv = ModEnchantments.getLevel(player.level(), stack, ModEnchantments.ARMOR_PIERCE);
            int critLv = ModEnchantments.getLevel(player.level(), stack, ModEnchantments.CRITICAL_STRIKE);
            int woundsLv = ModEnchantments.getLevel(player.level(), stack, ModEnchantments.DEEP_WOUNDS);

            lifestealPct = cfg.getLifestealPercent(lifeLv);
            armorPiercePct = cfg.getArmorPiercePercent(pierceLv);
            if (moveType == DualBladeMoveType.PARRY_LETHAL_COUNTER) {
                armorPiercePct = Math.min(0.85F, armorPiercePct + 0.35F);
            }
            deepWoundsBleedBonus = cfg.getDeepWoundsBonus(woundsLv);
            if (woundsLv > 0 && realTarget.hasEffect(ModEffects.BLEEDING)) {
                deepWoundsDmgBonus = deepWoundsBleedBonus;
            }
            if (moveType == DualBladeMoveType.SHADOW_STEP_BACKSTAB || moveType == DualBladeMoveType.PARRY_LETHAL_COUNTER) {
                critTriggered = true;
                critMult = cfg.criticalDamageMultiplier;
            } else if (critLv > 0) {
                float critChance = cfg.getCriticalChance(critLv);
                if (player.level().random.nextFloat() < critChance) {
                    critTriggered = true;
                    critMult = cfg.criticalDamageMultiplier;
                }
            }
        }

        int hurtResTicks = computeHurtResistanceTicks(player);
        float hpBefore = realTarget != null ? realTarget.getHealth() : 0.0F;
        ActiveHitContext ctx = new ActiveHitContext(
                player, rawTarget, realTarget, stack, strength, directFullHit,
                comboStep, moveType, lifestealPct, armorPiercePct,
                deepWoundsDmgBonus, deepWoundsBleedBonus,
                critTriggered, critMult, hurtResTicks, offhandOccupied, hpBefore
        );
        ACTIVE_HIT.set(ctx);
        return ctx;
    }

    public static float modifyAttackDamage(float originalAmount) {
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx == null) return originalAmount;
        ctx.attackExecuted = true;
        float moveMult = switch (ctx.moveType) {
            case COMBO_1 -> 1.00F;
            case COMBO_2 -> 1.05F;
            case COMBO_3 -> 0.72F;
            case COMBO_4 -> 1.15F;
            case COMBO_5 -> 1.55F;
            case SHADOW_STEP_BACKSTAB -> 0.35F; // Phần chính 100% Crit + Stun nổ ở tick 3 sau khi dịch chuyển ra sau lưng!
            case RULERS_DAGGER_TOSS -> 0.55F;   // Sát thương chính đến từ 4 nhát cưa bay 6b + cú chém bồi!
            case AIR_1_SPIN -> 1.05F;
            case AIR_2_WHEEL -> 0.85F;          // + 0.85x nhịp bánh xe vòng tròn lửa tím!
            case AIR_3_METEOR -> 0.90F;         // + 1.85x vụ nổ Thiên Thạch Đen khi chạm đất!
            case PARRY_LETHAL_COUNTER -> 1.95F; // Phản Công Đoạt Mệnh xuyên giáp!
            default -> 1.00F;
        };
        float modified = originalAmount * moveMult * (1.0F + ctx.deepWoundsDamageBonus) * ctx.criticalMultiplier;
        ctx.finalRawDamage = modified;
        return modified;
    }

    public static void onLivingHurtReturn(LivingEntity victim, DamageSource source, boolean hurtSucceeded) {
        if (!hurtSucceeded || victim.level().isClientSide) return;
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx == null || !ctx.directFullHit) return;
        if (ctx.realTarget != victim || source.getEntity() != ctx.player) return;
        if (source.is(ModDamageTypes.BLEEDING)) return;

        ctx.hitLanded = true;
        int resTicks = ctx.hurtResistanceTicks;
        victim.invulnerableTime = 10 + resTicks;
        victim.hurtTime = Math.min(victim.hurtTime, resTicks);
    }

    public static void finishPlayerAttack(@Nullable ActiveHitContext ctx) {
        if (ctx == null) return;
        ACTIVE_HIT.remove();
        if (!ctx.attackExecuted && !ctx.hitLanded) return;

        Player player = ctx.player;
        if (!(player.level() instanceof ServerLevel level)) return;

        long now = level.getGameTime();
        PlayerCombatState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerCombatState());
        st.lastSwingGameTime = now;
        st.lastMove = ctx.moveType;
        if (ctx.offhandOccupied) {
            st.nextComboStep = 0;
        } else if (ctx.moveType.isBasicCombo()) {
            st.nextComboStep = (ctx.comboStep + 1) % COMBO_LENGTH;
        } else {
            st.nextComboStep = 0;
        }

        if (ctx.hitLanded && !(ctx.rawTarget instanceof LivingEntity) && !player.getAbilities().instabuild) {
            ctx.weaponStack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }

        Vec3 hitPos = (ctx.hitLanded && ctx.rawTarget != null) ? ctx.rawTarget.getBoundingBox().getCenter() : null;

        if (ctx.hitLanded && ctx.directFullHit && ctx.realTarget != null) {
            LivingEntity target = ctx.realTarget;
            ItemStack stack = ctx.weaponStack;
            WeaponsConfig cfg = WeaponsConfig.get();

            if (ctx.lifestealPercent > 0.0F) {
                float actualDealt = ctx.postMitigationDamage > 0.0F
                        ? Math.min(ctx.postMitigationDamage, Math.max(0.0F, ctx.targetHpBeforeHit))
                        : Math.max(0.0F, ctx.targetHpBeforeHit - target.getHealth());
                float healAmt = Math.min(cfg.maxLifestealPerHit, actualDealt * ctx.lifestealPercent);
                if (healAmt > 0.01F) player.heal(healAmt);
            }

            if (ctx.criticalTriggered && hitPos != null) {
                level.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                        ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 0.90F, 1.05F + level.random.nextFloat() * 0.14F);
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_CRIT_STRIKE,
                        player.getId(), ctx.moveType.id, (byte) 1,
                        hitPos.x, hitPos.y, hitPos.z, 0.0F, 1.0F, 0.0F
                ));
            }

            applyBleeding(level, player, target, ctx.deepWoundsBleedBonus, 1);

            if (ctx.moveType == DualBladeMoveType.COMBO_4 && !ctx.offhandOccupied) {
                triggerCyclone360Aoe(level, player, target, stack, ctx.finalRawDamage,
                        ctx.armorPiercePercent, ctx.deepWoundsBleedBonus);
            }
        }

        if (!ctx.offhandOccupied && ctx.directFullHit && player instanceof ServerPlayer sp) {
            float baseDmg = (float) Math.max(WeaponsConfig.get().dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            applyComboMoveSpecials(level, sp, st, ctx.moveType, ctx.realTarget, baseDmg,
                    ctx.armorPiercePercent, ctx.deepWoundsBleedBonus, WeaponsConfig.get().criticalDamageMultiplier, now);
        }

        emitComboAudioAndSync(level, player, ctx.moveType, ctx.criticalTriggered ? 1 : 0, hitPos);
    }

    private static void applyComboMoveSpecials(ServerLevel level, ServerPlayer player, PlayerCombatState st,
                                               DualBladeMoveType moveType, @Nullable LivingEntity primaryTarget,
                                               float baseDmg, float armorPierce, float deepWoundsBonus,
                                               float critMult, long now) {
        switch (moveType) {
            case COMBO_1, COMBO_2 -> applySafeComboLunge(level, player, st, moveType, now);
            case COMBO_3 -> {
                applySafeComboLunge(level, player, st, moveType, now);
                SCHEDULED_COMBO_HITS.add(new ScheduledComboHit(
                        player, level, ScheduledComboHit.Kind.COMBO_3_LEFT_THRUST,
                        baseDmg * 0.78F, armorPierce, deepWoundsBonus, 2));
            }
            case COMBO_5 -> {
                applySafeComboLunge(level, player, st, moveType, now);
                SCHEDULED_COMBO_HITS.add(new ScheduledComboHit(
                        player, level, ScheduledComboHit.Kind.COMBO_5_RULER_SLAM,
                        baseDmg * 0.90F, Math.max(armorPierce, 0.15F), deepWoundsBonus, 4));
            }
            case VITAL_STRIKE_RUSH -> {
                // GĐ 1 (0..3t) nén bóng tối -> GĐ 2 (3..11t) 6 nhịp đâm xuyên giáp liên tục -> GĐ 3 (11..15t) đâm kép đẩy lùi + Bleeding/Wither!
                float rushPierce = Math.min(0.85F, armorPierce + 0.35F);
                int[] stabTicks = { 3, 4, 6, 7, 9, 10 };
                for (int delay : stabTicks) {
                    SCHEDULED_COMBO_HITS.add(new ScheduledComboHit(
                            player, level, ScheduledComboHit.Kind.VITAL_RUSH_STAB,
                            baseDmg * 0.38F, rushPierce, deepWoundsBonus, delay));
                }
                SCHEDULED_COMBO_HITS.add(new ScheduledComboHit(
                        player, level, ScheduledComboHit.Kind.VITAL_RUSH_FINISHER,
                        baseDmg * 1.30F, rushPierce, deepWoundsBonus, 12));
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_VITAL_PIERCE_RINGS,
                        player.getId(), (byte) 6, (byte) 2,
                        player.getX(), player.getY() + 1.05, player.getZ(),
                        player.getYRot(), player.getXRot(), 0.0F
                ));
            }
            case SHADOW_STEP_BACKSTAB -> {
                LivingEntity lock = primaryTarget != null ? primaryTarget : findAimedTarget(level, player, 7.5, 2.2);
                ActiveBackstabStep bs = new ActiveBackstabStep(player, level, lock, baseDmg,
                        Math.min(0.85F, armorPierce + 0.25F), deepWoundsBonus, critMult);
                player.setInvisible(true);
                bs.madeInvisible = true;
                st.stealthUntilTick = now + 4L;
                ACTIVE_BACKSTABS.put(player.getUUID(), bs);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.95F, 0.78F);
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_BACKSTAB_SMOKE_X,
                        player.getId(), (byte) 0, (byte) 2,
                        player.getX(), player.getY() + 0.9, player.getZ(),
                        0.0F, 0.0F, 0.0F
                ));
            }
            case RULERS_DAGGER_TOSS -> {
                ActiveDaggerToss toss = new ActiveDaggerToss(player, level, baseDmg,
                        Math.min(0.85F, armorPierce + 0.20F), deepWoundsBonus);
                ACTIVE_DAGGER_TOSSES.put(player.getUUID(), toss);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.05F, 1.24F);
            }
            case AIR_1_SPIN -> {
                Vec3 cur = player.getDeltaMovement();
                Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
                player.setDeltaMovement(cur.x * 0.65 + fwd.x * 0.14, 0.05, cur.z * 0.65 + fwd.z * 0.14);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                st.fallImmuneUntilTick = now + 10L;
            }
            case AIR_2_WHEEL -> {
                Vec3 cur = player.getDeltaMovement();
                Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
                player.setDeltaMovement(cur.x * 0.55 + fwd.x * 0.12, 0.05, cur.z * 0.55 + fwd.z * 0.12);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                st.fallImmuneUntilTick = now + 12L;
                SCHEDULED_COMBO_HITS.add(new ScheduledComboHit(
                        player, level, ScheduledComboHit.Kind.AIR_2_WHEEL_TICK,
                        baseDmg * 0.88F, armorPierce, deepWoundsBonus, 3));
            }
            case AIR_3_METEOR -> {
                Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
                player.setDeltaMovement(fwd.x * 0.18, -1.40, fwd.z * 0.18);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                st.fallImmuneUntilTick = now + 26L;
                ACTIVE_AIR_DIVES.put(player.getUUID(), new ActiveAirDive(player, level, baseDmg,
                        Math.min(0.85F, armorPierce + 0.25F), deepWoundsBonus));
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.05F, 0.88F);
            }
            case PARRY_LETHAL_COUNTER -> {
                applySafeComboLunge(level, player, st, DualBladeMoveType.COMBO_3, now);
                Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
                Vec3 tip = player.position().add(fwd.scale(2.4)).add(0.0, 1.15, 0.0);
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_CRIT_STRIKE,
                        player.getId(), moveType.id, (byte) 2,
                        tip.x, tip.y, tip.z, 0.0F, 1.0F, 0.0F
                ));
            }
            default -> {}
        }
    }

    private static boolean tickActiveBackstab(ActiveBackstabStep bs) {
        ServerPlayer player = bs.player;
        ServerLevel level = bs.level;
        if (!player.isAlive() || player.isRemoved() || player.level() != level) {
            if (bs.madeInvisible) player.setInvisible(false);
            return true;
        }
        bs.tick++;
        if (bs.tick < 3) {
            return false; // 0.00s – 0.12s: Tan vào bóng tối (Stealth)
        }

        // Mốc 0.12s–0.15s (tick 3): Xuất hiện sau lưng mục tiêu 1.5 blocks, xoay hướng nhìn 180°, cắt cổ chữ X 100% Crit + Stun 0.5s!
        if (bs.madeInvisible) {
            player.setInvisible(false);
            bs.madeInvisible = false;
        }
        LivingEntity target = null;
        if (bs.targetUuid != null) {
            Entity e = level.getEntity(bs.targetUuid);
            if (e instanceof LivingEntity living && living.isAlive()) {
                target = living;
            }
        }
        Vec3 slashPos;
        if (target != null) {
            float targetLookYaw = target.getYHeadRot();
            Vec3 targetBack = Vec3.directionFromRotation(0.0F, targetLookYaw).normalize().scale(-1.55);
            Vec3 desiredBehind = target.position().add(targetBack.x, 0.0, targetBack.z);
            Vec3 safeBehind = resolveSafePosition(level, player, target.position(), desiredBehind);
            float faceTargetYaw = (float) (Mth.atan2(target.getZ() - safeBehind.z, target.getX() - safeBehind.x) * Mth.RAD_TO_DEG) - 90.0F;
            player.setPos(safeBehind.x, safeBehind.y, safeBehind.z);
            player.setYRot(faceTargetYaw);
            player.setYHeadRot(faceTargetYaw);
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            if (player.connection != null) {
                player.connection.teleport(safeBehind.x, safeBehind.y, safeBehind.z, faceTargetYaw, player.getXRot(), SET_ABSOLUTE_LOOK);
            }

            // Gây 100% Crit vào gáy + Choáng (Stun) 0.5s (10 ticks)!
            float critDmg = bs.baseDmg * 1.45F * bs.critMult;
            if (bs.deepWoundsBonus > 0.0F && target.hasEffect(ModEffects.BLEEDING)) {
                critDmg *= (1.0F + bs.deepWoundsBonus);
            }
            OVERRIDE_ARMOR_PIERCE.set(bs.armorPierce);
            try {
                target.invulnerableTime = 0;
                target.hurtTime = 0;
                if (target.hurt(player.damageSources().playerAttack(player), critDmg)) {
                    applyBleeding(level, player, target, bs.deepWoundsBonus, 2);
                    // Choáng 0.5s (10 ticks)
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 127, false, false, true));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 12, 4, false, false, false));
                    target.setDeltaMovement(0.0, Math.min(target.getDeltaMovement().y, 0.0), 0.0);
                    target.hurtMarked = true;
                }
            } finally {
                OVERRIDE_ARMOR_PIERCE.remove();
            }
            slashPos = target.getBoundingBox().getCenter().add(0.0, target.getBbHeight() * 0.22, 0.0);
        } else {
            // Không có mục tiêu khóa -> lướt bóng tối 3.0 blocks về phía trước + xoay 180° cắt chữ X!
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            Vec3 dest = resolveSafePosition(level, player, player.position(), player.position().add(fwd.scale(3.0)));
            float flipYaw = Mth.wrapDegrees(player.getYRot() + 180.0F);
            player.setPos(dest.x, dest.y, dest.z);
            player.setYRot(flipYaw);
            player.setYHeadRot(flipYaw);
            if (player.connection != null) {
                player.connection.teleport(dest.x, dest.y, dest.z, flipYaw, player.getXRot(), SET_ABSOLUTE_LOOK);
            }
            slashPos = dest.add(Vec3.directionFromRotation(0.0F, flipYaw).scale(1.2)).add(0.0, 1.15, 0.0);
        }

        level.playSound(null, slashPos.x, slashPos.y, slashPos.z,
                ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.10F, 1.12F);
        level.playSound(null, slashPos.x, slashPos.y, slashPos.z,
                ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 1.05F, 1.25F);
        ModNetworking.sendShakeNearby(level, slashPos, 16.0, 0.42F, 4);
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_BACKSTAB_SMOKE_X,
                player.getId(), (byte) 1, (byte) 2,
                slashPos.x, slashPos.y, slashPos.z,
                player.getYRot(), (float) bs.originPos.x, (float) bs.originPos.z
        ));
        return true;
    }

    private static boolean tickActiveDaggerToss(ActiveDaggerToss toss) {
        ServerPlayer player = toss.player;
        ServerLevel level = toss.level;
        if (!player.isAlive() || player.isRemoved() || player.level() != level) {
            return true;
        }
        int t = toss.tick++;

        // Mốc 0.15s (tick 3): Phóng 2 đoản đao xoay tròn bọc aura tím bay 6 blocks!
        if (t == 3) {
            ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                    DualBladeVfxPayload.KIND_DAGGER_TOSS_FLIGHT,
                    player.getId(), (byte) 0, (byte) 2,
                    toss.startPos.x, toss.startPos.y, toss.startPos.z,
                    toss.yawDeg, toss.pitchDeg, 6.0F
            ));
            level.playSound(null, toss.startPos.x, toss.startPos.y, toss.startPos.z,
                    ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.95F, 1.32F);
        }

        // Mốc 0.25s – 0.60s (ticks 5, 7, 9, 11): 2 đoản đao xoay máy cưa tại chỗ chém 4 hit liên tiếp!
        if (t == 5 || t == 7 || t == 9 || t == 11) {
            double dist = (t == 5) ? 3.8 : 6.0;
            Vec3 sawCenter = toss.startPos.add(toss.dir.scale(dist));
            AABB box = new AABB(sawCenter.x - 1.85, sawCenter.y - 1.4, sawCenter.z - 1.85,
                    sawCenter.x + 1.85, sawCenter.y + 1.6, sawCenter.z + 1.85);
            Set<UUID> seen = new HashSet<>();
            OVERRIDE_ARMOR_PIERCE.set(toss.armorPierce);
            try {
                for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                    LivingEntity real = resolveRealLivingTarget(cand);
                    if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                    if (!seen.add(real.getUUID())) continue;
                    float dmg = toss.baseDmg * 0.46F;
                    if (toss.deepWoundsBonus > 0.0F && real.hasEffect(ModEffects.BLEEDING)) {
                        dmg *= (1.0F + toss.deepWoundsBonus);
                    }
                    real.invulnerableTime = 0;
                    real.hurtTime = 0;
                    if (cand.hurt(player.damageSources().playerAttack(player), dmg)) {
                        applyBleeding(level, player, real, toss.deepWoundsBonus, 1);
                        Vec3 v = real.getDeltaMovement();
                        real.setDeltaMovement(v.x * 0.2, Math.min(v.y, 0.05), v.z * 0.2);
                        real.hurtMarked = true;
                    }
                }
            } finally {
                OVERRIDE_ARMOR_PIERCE.remove();
            }
            level.playSound(null, sawCenter.x, sawCenter.y, sawCenter.z,
                    ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.85F, 1.38F + (t - 5) * 0.04F);
        }

        // Mốc 0.65s (tick 13): Bắt dao (scale = 1), lướt tới trước 0.4 block chém bồi nhát chéo dứt điểm!
        if (t == 13) {
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            if (isForwardStepSafe(level, player, fwd.x, fwd.z)) {
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(Mth.clamp(cur.x + fwd.x * 0.38, -0.55, 0.55), cur.y, Mth.clamp(cur.z + fwd.z * 0.38, -0.55, 0.55));
                player.hurtMarked = true;
            }
            Vec3 cleavePos = player.position().add(fwd.scale(2.1)).add(0.0, 1.0, 0.0);
            AABB box = new AABB(cleavePos.x - 2.3, cleavePos.y - 1.2, cleavePos.z - 2.3,
                    cleavePos.x + 2.3, cleavePos.y + 1.6, cleavePos.z + 2.3);
            Set<UUID> seen = new HashSet<>();
            OVERRIDE_ARMOR_PIERCE.set(toss.armorPierce);
            try {
                for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                    LivingEntity real = resolveRealLivingTarget(cand);
                    if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                    if (!seen.add(real.getUUID())) continue;
                    real.invulnerableTime = 0;
                    real.hurtTime = 0;
                    if (cand.hurt(player.damageSources().playerAttack(player), toss.baseDmg * 1.32F)) {
                        applyBleeding(level, player, real, toss.deepWoundsBonus, 1);
                        real.push(fwd.x * 0.55, 0.22, fwd.z * 0.55);
                        real.hurtMarked = true;
                    }
                }
            } finally {
                OVERRIDE_ARMOR_PIERCE.remove();
            }
            level.playSound(null, cleavePos.x, cleavePos.y, cleavePos.z,
                    ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.05F, 1.04F);
        }

        return t >= 17;
    }

    private static boolean tickActiveAirDive(ActiveAirDive dive) {
        ServerPlayer player = dive.player;
        ServerLevel level = dive.level;
        if (!player.isAlive() || player.isRemoved() || player.level() != level) {
            return true;
        }
        dive.tick++;
        player.fallDistance = 0.0F;
        if (player.onGround() || player.isInWater() || dive.tick >= 24) {
            PlayerCombatState st = PLAYER_STATES.get(player.getUUID());
            if (st != null) {
                st.fallImmuneUntilTick = level.getGameTime() + 8L;
                st.airComboStep = 0;
            }
            detonateShadowShockwave(level, player, player.position(), 4.2, dive.baseDmg * 1.85F,
                    dive.armorPierce, dive.deepWoundsBonus, DualBladeVfxPayload.KIND_AIR_METEOR_IMPACT, 0.72F);
            return true;
        }
        Vec3 cur = player.getDeltaMovement();
        player.setDeltaMovement(cur.x * 0.88, -1.40, cur.z * 0.88);
        player.hurtMarked = true;
        return false;
    }

    private static void executeScheduledComboHit(ScheduledComboHit h) {
        ServerPlayer player = h.owner;
        ServerLevel level = h.level;
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        switch (h.kind) {
            case COMBO_3_LEFT_THRUST -> {
                Vec3 tip = player.position().add(fwd.scale(2.2)).add(0.0, 1.0, 0.0);
                AABB box = new AABB(player.position().add(0, 0.1, 0), tip).inflate(1.35, 1.0, 1.35);
                strikeFrontCone(level, player, box, h.damage, h.armorPierce, h.deepWoundsBonus, 1, false, 0.0, 0.0, 1);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.85F, 1.42F);
            }
            case COMBO_5_RULER_SLAM -> {
                Vec3 center = player.position().add(fwd.scale(2.1)).add(0.0, 0.9, 0.0);
                AABB box = new AABB(center.x - 3.4, center.y - 1.4, center.z - 3.4,
                        center.x + 3.4, center.y + 2.2, center.z + 3.4);
                strikeFrontCone(level, player, box, h.damage, h.armorPierce, h.deepWoundsBonus, 1, false, 0.88, 0.36, 8);
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.65F, 0.62F);
                level.playSound(null, center.x, center.y, center.z,
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.15F, 0.84F);
                ModNetworking.sendShakeNearby(level, center, 18.0, 0.52F, 5);
                ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                        DualBladeVfxPayload.KIND_HIT5_RULER_SLAM,
                        player.getId(), DualBladeMoveType.COMBO_5.id, (byte) 1,
                        center.x, center.y, center.z, player.getYRot(), 0.0F, 0.0F
                ));
            }
            case VITAL_RUSH_STAB -> {
                Vec3 tip = player.position().add(fwd.scale(2.5)).add(0.0, 1.0, 0.0);
                AABB box = new AABB(player.position().add(0, 0.1, 0), tip).inflate(1.25, 1.0, 1.25);
                strikeFrontCone(level, player, box, h.damage, h.armorPierce, h.deepWoundsBonus, 1, false, 0.04, 0.0, 3);
                level.playSound(null, tip.x, tip.y, tip.z,
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.72F, 1.42F + level.random.nextFloat() * 0.25F);
            }
            case VITAL_RUSH_FINISHER -> {
                if (isForwardStepSafe(level, player, fwd.x, fwd.z)) {
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(Mth.clamp(cur.x + fwd.x * 0.44, -0.60, 0.60), cur.y, Mth.clamp(cur.z + fwd.z * 0.44, -0.60, 0.60));
                    player.hurtMarked = true;
                }
                Vec3 tip = player.position().add(fwd.scale(2.7)).add(0.0, 1.0, 0.0);
                AABB box = new AABB(player.position().add(0, 0.1, 0), tip).inflate(1.55, 1.2, 1.55);
                strikeFrontCone(level, player, box, h.damage, h.armorPierce, h.deepWoundsBonus, 2, true, 0.92, 0.34, 6);
                level.playSound(null, tip.x, tip.y, tip.z,
                        ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 1.05F, 1.10F);
                ModNetworking.sendShakeNearby(level, tip, 16.0, 0.42F, 4);
            }
            case AIR_2_WHEEL_TICK -> {
                AABB box = player.getBoundingBox().inflate(2.8, 2.2, 2.8);
                strikeFrontCone(level, player, box, h.damage, h.armorPierce, h.deepWoundsBonus, 1, false, 0.18, 0.14, 6);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.90F, 1.32F);
            }
        }
    }

    private static void strikeFrontCone(ServerLevel level, ServerPlayer player, AABB box, float damage,
                                        float armorPierce, float deepWoundsBonus, int bleedStacks,
                                        boolean applyWither, double knockHoriz, double knockUp, int maxTargets) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        Set<UUID> seen = new HashSet<>();
        int hit = 0;
        OVERRIDE_ARMOR_PIERCE.set(armorPierce);
        try {
            for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                if (hit >= maxTargets) break;
                LivingEntity real = resolveRealLivingTarget(cand);
                if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                if (!seen.add(real.getUUID())) continue;
                float dmg = damage;
                if (deepWoundsBonus > 0.0F && real.hasEffect(ModEffects.BLEEDING)) {
                    dmg *= (1.0F + deepWoundsBonus);
                }
                real.invulnerableTime = 0;
                real.hurtTime = 0;
                if (cand.hurt(player.damageSources().playerAttack(player), dmg)) {
                    applyBleeding(level, player, real, deepWoundsBonus, bleedStacks);
                    if (applyWither) {
                        real.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1, false, true, true));
                    }
                    if (knockHoriz > 0.01 || knockUp > 0.01) {
                        real.push(fwd.x * knockHoriz, knockUp, fwd.z * knockHoriz);
                        real.hurtMarked = true;
                    }
                    hit++;
                }
            }
        } finally {
            OVERRIDE_ARMOR_PIERCE.remove();
        }
    }

    public static void applyBleeding(ServerLevel level, Player attacker, LivingEntity target,
                                     float deepWoundsBleedBonus, int addStacks) {
        if (!target.isAlive() || addStacks <= 0) return;
        WeaponsConfig cfg = WeaponsConfig.get();
        int maxStacks = cfg.bleedBaseMaxStacks;

        MobEffectInstance existing = target.getEffect(ModEffects.BLEEDING);
        int currentStacks = existing != null ? (existing.getAmplifier() + 1) : 0;
        int nextStacks = Math.min(maxStacks, currentStacks + addStacks);

        long now = level.getGameTime();
        BleedTracker tracker = BLEED_TRACKERS.get(target.getUUID());
        if (tracker == null || existing == null) {
            BLEED_TRACKERS.put(target.getUUID(), new BleedTracker(now, attacker.getUUID(), deepWoundsBleedBonus));
        } else {
            tracker.lastAttackerUuid = attacker.getUUID();
            tracker.deepWoundsBleedBonus = Math.max(tracker.deepWoundsBleedBonus, deepWoundsBleedBonus);
        }

        int newAmp = Math.max(0, nextStacks - 1);
        target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, cfg.bleedDurationTicks, newAmp, false, false, true));
    }

    public static float getBleedDeepWoundsBonus(LivingEntity entity) {
        BleedTracker tracker = BLEED_TRACKERS.get(entity.getUUID());
        return tracker != null ? tracker.deepWoundsBleedBonus : 0.0F;
    }

    private static void triggerCyclone360Aoe(ServerLevel level, Player player, @Nullable LivingEntity primaryTarget,
                                             ItemStack weaponStack, float mainHitDamage,
                                             float armorPiercePercent, float deepWoundsBleedBonus) {
        WeaponsConfig cfg = WeaponsConfig.get();
        double radius = cfg.cycloneRadius;
        int maxTargets = cfg.cycloneMaxTargets;
        float baseDamage = mainHitDamage > 1.0F ? mainHitDamage : (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);

        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        AABB box = player.getBoundingBox().inflate(radius, 1.5, radius);
        List<Entity> candidates = level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player);

        Set<UUID> seenReal = new HashSet<>();
        int hitCount = 0;
        if (primaryTarget != null) {
            seenReal.add(primaryTarget.getUUID());
            hitCount = 1;
        }

        int hurtResTicks = computeHurtResistanceTicks(player);
        OVERRIDE_ARMOR_PIERCE.set(armorPiercePercent);
        try {
            for (Entity cand : candidates) {
                if (hitCount >= maxTargets) break;
                LivingEntity real = resolveRealLivingTarget(cand);
                if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                if (!seenReal.add(real.getUUID())) continue;
                if (cand.getBoundingBox().distanceToSqr(center) > radius * radius) continue;

                float dmg = baseDamage;
                if (deepWoundsBleedBonus > 0.0F && real.hasEffect(ModEffects.BLEEDING)) {
                    dmg *= (1.0F + deepWoundsBleedBonus);
                }
                if (cand.hurt(player.damageSources().playerAttack(player), dmg) && real.isAlive()) {
                    real.invulnerableTime = 10 + hurtResTicks;
                    real.hurtTime = Math.min(real.hurtTime, hurtResTicks);
                    applyBleeding(level, player, real, deepWoundsBleedBonus, 1);
                    hitCount++;
                }
            }
        } finally {
            OVERRIDE_ARMOR_PIERCE.remove();
        }
    }

    public static boolean isForwardStepSafe(ServerLevel level, Player player, double dx, double dz) {
        if (!level.noCollision(player, player.getBoundingBox().move(dx * 0.55, 0.08, dz * 0.55))) {
            return false;
        }
        if (player.onGround()) {
            double probeX = player.getX() + dx * 0.85;
            double probeZ = player.getZ() + dz * 0.85;
            int bx = Mth.floor(probeX);
            int by = Mth.floor(player.getY());
            int bz = Mth.floor(probeZ);

            boolean hasSafeGround = false;
            for (int dy = 0; dy >= -2; dy--) {
                BlockPos pos = new BlockPos(bx, by + dy, bz);
                BlockState state = level.getBlockState(pos);
                if (state.getFluidState().is(FluidTags.LAVA)
                        || state.is(Blocks.LAVA)
                        || state.is(Blocks.FIRE)
                        || state.is(Blocks.SOUL_FIRE)
                        || state.is(Blocks.MAGMA_BLOCK)) {
                    return false;
                }
                if (dy < 0 && !state.getCollisionShape(level, pos).isEmpty()) {
                    hasSafeGround = true;
                    break;
                }
            }
            if (!hasSafeGround) return false;
        }
        return true;
    }

    private static void applySafeComboLunge(ServerLevel level, Player player, PlayerCombatState st,
                                            DualBladeMoveType moveType, long now) {
        WeaponsConfig cfg = WeaponsConfig.get();
        if (!cfg.enableComboLunge || now - st.lastLungeGameTime < 3L || player.isShiftKeyDown()) return;
        double dist = switch (moveType) {
            case COMBO_1 -> 0.28;
            case COMBO_3 -> 0.38;
            case COMBO_5 -> 0.22;
            default -> 0.12;
        };
        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double dx = -Math.sin(yawRad);
        double dz = Math.cos(yawRad);
        if (!isForwardStepSafe(level, player, dx, dz)) return;
        st.lastLungeGameTime = now;
        Vec3 cur = player.getDeltaMovement();
        double boostY = (moveType == DualBladeMoveType.COMBO_5 && player.onGround()) ? 0.26 : 0.0;
        player.setDeltaMovement(
                Mth.clamp(cur.x + dx * dist, -0.55, 0.55),
                boostY > 0.0 ? Math.max(cur.y, boostY) : cur.y,
                Mth.clamp(cur.z + dz * dist, -0.55, 0.55)
        );
        player.hurtMarked = true;
    }

    public static void handleSlashPacket(ServerPlayer player, DualBladeSlashC2SPayload payload) {
        if (!player.isAlive() || player.isSpectator() || !isHoldingDualBlade(player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        ItemStack stack = player.getMainHandItem();

        // 1. Phím Kỹ Năng [R]: Tuyệt kỹ Tử Vong Liên Kích (Mutilation)!
        if (payload.action() == DualBladeSlashC2SPayload.ACTION_CAST_MUTILATION) {
            startMutilation(player, stack);
            return;
        }

        if (isPlayerDashing(player)) return;
        boolean offhandOccupied = isOffhandPenaltyActive(player);
        long now = level.getGameTime();
        PlayerCombatState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerCombatState());

        // 2. Nhánh 1 — Hold Attack sau Hit 1/2: Vital Strike Rush!
        if (payload.action() == DualBladeSlashC2SPayload.ACTION_HOLD_VITAL_RUSH) {
            if (offhandOccupied || now - st.lastSwingGameTime < 3L) return;
            st.lastSwingGameTime = now;
            st.lastMove = DualBladeMoveType.VITAL_STRIKE_RUSH;
            st.nextComboStep = 0;
            WeaponsConfig cfg = WeaponsConfig.get();
            float piercePct = cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE));
            float woundsBonus = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
            float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            applyComboMoveSpecials(level, player, st, DualBladeMoveType.VITAL_STRIKE_RUSH, null,
                    baseDmg, piercePct, woundsBonus, cfg.criticalDamageMultiplier, now);
            player.resetAttackStrengthTicker();
            player.swing(InteractionHand.MAIN_HAND, true);
            emitComboAudioAndSync(level, player, DualBladeMoveType.VITAL_STRIKE_RUSH, 2, null);
            return;
        }

        // 3. Phản Công Đoạt Mệnh (ngay sau Dagger Deflect Parry / Shadow Mirage Dodge)
        if (payload.action() == DualBladeSlashC2SPayload.ACTION_PARRY_COUNTER) {
            if (offhandOccupied || now > st.parryCounterUntilTick) return;
            st.parryCounterUntilTick = -1000L;
            st.lastSwingGameTime = now;
            st.lastMove = DualBladeMoveType.PARRY_LETHAL_COUNTER;
            st.nextComboStep = 0;
            WeaponsConfig cfg = WeaponsConfig.get();
            float piercePct = Math.min(0.85F, cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE)) + 0.35F);
            float woundsBonus = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
            float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            Vec3 tip = player.position().add(fwd.scale(2.8)).add(0.0, 1.05, 0.0);
            AABB box = new AABB(player.position().add(0, 0.1, 0), tip).inflate(1.6, 1.2, 1.6);
            strikeFrontCone(level, player, box, baseDmg * 2.10F * cfg.criticalDamageMultiplier,
                    piercePct, woundsBonus, 2, false, 0.65, 0.25, 3);
            applyComboMoveSpecials(level, player, st, DualBladeMoveType.PARRY_LETHAL_COUNTER, null,
                    baseDmg, piercePct, woundsBonus, cfg.criticalDamageMultiplier, now);
            player.resetAttackStrengthTicker();
            player.swing(InteractionHand.MAIN_HAND, true);
            emitComboAudioAndSync(level, player, DualBladeMoveType.PARRY_LETHAL_COUNTER, 2, tip);
            return;
        }

        // 4. Đòn đánh thường / Hold-to-Slash / Air Swing
        if (!WeaponsConfig.get().enableHoldToSlash && payload.targetEntityId() >= 0) {
            return;
        }
        int targetId = payload.targetEntityId();
        if (targetId >= 0) {
            if (player.getAttackStrengthScale(0.5F) < 0.88F) return;
            Entity target = level.getEntity(targetId);
            if (target == null || !target.isAlive() || target == player || !target.isAttackable()) return;
            double reach = player.entityInteractionRange() + 1.15;
            Vec3 eye = player.getEyePosition();
            if (target.getBoundingBox().distanceToSqr(eye) > reach * reach) return;
            Vec3 targetPoint = clampPointToBox(eye, target.getBoundingBox());
            HitResult blockHit = level.clip(new ClipContext(
                    eye, targetPoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (blockHit.getType() == HitResult.Type.BLOCK
                    && blockHit.getLocation().distanceToSqr(eye) + 0.25 < targetPoint.distanceToSqr(eye)) {
                return;
            }
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, true);
            return;
        }

        if (now - st.lastSwingGameTime < 4L) return;
        float airStrength = player.getAttackStrengthScale(0.5F);
        boolean fullPowerAirSlash = airStrength >= 0.72F;

        DualBladeMoveType moveType = resolveServerNextMove(player, st, offhandOccupied, now);
        st.lastSwingGameTime = now;
        st.lastMove = moveType;
        if (offhandOccupied || !moveType.isBasicCombo()) {
            st.nextComboStep = 0;
        } else {
            st.nextComboStep = (moveType.id + 1) % COMBO_LENGTH;
        }

        player.resetAttackStrengthTicker();
        player.swing(InteractionHand.MAIN_HAND, true);

        if (fullPowerAirSlash && !offhandOccupied) {
            WeaponsConfig cfg = WeaponsConfig.get();
            float piercePct = cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE));
            float woundsBonus = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
            float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            if (moveType == DualBladeMoveType.COMBO_4) {
                triggerCyclone360Aoe(level, player, null, stack, baseDmg, piercePct, woundsBonus);
            } else if (moveType == DualBladeMoveType.AIR_1_SPIN || moveType == DualBladeMoveType.AIR_2_WHEEL) {
                AABB airBox = player.getBoundingBox().inflate(2.6, 1.8, 2.6);
                strikeFrontCone(level, player, airBox, baseDmg * 0.90F, piercePct, woundsBonus, 1, false, 0.15, 0.12, 4);
            }
            applyComboMoveSpecials(level, player, st, moveType, null,
                    baseDmg, piercePct, woundsBonus, cfg.criticalDamageMultiplier, now);
        }
        emitComboAudioAndSync(level, player, moveType, 0, null);
    }

    private static Vec3 clampPointToBox(Vec3 p, AABB box) {
        return new Vec3(
                Mth.clamp(p.x, box.minX, box.maxX),
                Mth.clamp(p.y, box.minY, box.maxY),
                Mth.clamp(p.z, box.minZ, box.maxZ)
        );
    }

    public static float computeComboDurationTicks(double actualAttackSpeed, DualBladeMoveType moveType) {
        if (!moveType.isBasicCombo()) {
            return moveType.baseDisplayTicks;
        }
        double safeSpd = Math.max(1.2, actualAttackSpeed);
        float speedScale = (float) Mth.clamp(2.5 / safeSpd, 0.80, 1.25);
        return Mth.clamp(moveType.baseDisplayTicks * speedScale, 4.4F, 10.5F);
    }

    private static void emitComboAudioAndSync(ServerLevel level, Player player, DualBladeMoveType moveType,
                                              int powerTier, @Nullable Vec3 hitPos) {
        float basePitch = switch (moveType) {
            case COMBO_2 -> 1.24F;
            case COMBO_3 -> 1.32F;
            case COMBO_4 -> 1.04F;
            case COMBO_5 -> 0.84F;
            case VITAL_STRIKE_RUSH -> 1.38F;
            case SHADOW_STEP_BACKSTAB -> 0.82F;
            case RULERS_DAGGER_TOSS -> 1.28F;
            case AIR_1_SPIN -> 1.26F;
            case AIR_2_WHEEL -> 1.34F;
            case AIR_3_METEOR -> 0.80F;
            case PARRY_LETHAL_COUNTER -> 1.42F;
            default -> 1.16F;
        };
        float pitch = basePitch + (level.random.nextFloat() - 0.5F) * 0.08F;
        boolean heavySound = moveType.isHeavyFinisherOrCyclone();
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                heavySound ? ModSounds.DUAL_BLADE_CROSS_SLASH : ModSounds.DUAL_BLADE_SLASH,
                SoundSource.PLAYERS, heavySound ? 0.90F : 0.72F, pitch);

        double actualSpeed = Math.max(1.2, player.getAttributeValue(Attributes.ATTACK_SPEED));
        float durationTicks = computeComboDurationTicks(actualSpeed, moveType);
        float animSpeedMult = (float) (actualSpeed / 2.5);

        boolean hasHit = (hitPos != null);
        ModNetworking.sendDualBladeComboNearby(level, player.position(), new DualBladeComboPayload(
                player.getId(),
                moveType.id,
                durationTicks,
                animSpeedMult,
                player.getYRot(),
                (byte) powerTier,
                hasHit,
                hasHit ? hitPos.x : 0.0,
                hasHit ? hitPos.y : 0.0,
                hasHit ? hitPos.z : 0.0
        ));
    }

    public static boolean consumeBleedTickReady(LivingEntity entity, int intervalTicks) {
        long now = entity.level().getGameTime();
        BleedTracker tracker = BLEED_TRACKERS.get(entity.getUUID());
        if (tracker == null) {
            BLEED_TRACKERS.put(entity.getUUID(), new BleedTracker(now, null, 0.0F));
            return false;
        }
        if (now - tracker.lastTickGameTime >= intervalTicks) {
            tracker.lastTickGameTime = now;
            return true;
        }
        return false;
    }

    @Nullable
    public static Entity resolveBleedAttacker(LivingEntity victim) {
        BleedTracker tracker = BLEED_TRACKERS.get(victim.getUUID());
        if (tracker == null || tracker.lastAttackerUuid == null) return null;
        if (victim.level() instanceof ServerLevel sl) {
            return sl.getEntity(tracker.lastAttackerUuid);
        }
        return null;
    }

    public static void syncPlayerAttributeModifiers(ServerPlayer player, long now) {
        AttributeInstance attr = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attr == null) return;
        WeaponsConfig cfg = WeaponsConfig.get();
        if (isOffhandPenaltyActive(player)) {
            double delta = cfg.offhandOccupiedAttackSpeed - cfg.dualBladeAttackSpeed;
            AttributeModifier existing = attr.getModifier(OFFHAND_PENALTY_MOD_ID);
            if (existing == null || Math.abs(existing.amount() - delta) > 1e-4) {
                attr.removeModifier(OFFHAND_PENALTY_MOD_ID);
                attr.addTransientModifier(new AttributeModifier(
                        OFFHAND_PENALTY_MOD_ID, delta, AttributeModifier.Operation.ADD_VALUE));
            }
        } else {
            attr.removeModifier(OFFHAND_PENALTY_MOD_ID);
        }
        if (player.onGround()) {
            PlayerCombatState st = PLAYER_STATES.get(player.getUUID());
            if (st != null && now - st.lastAirSwingGameTime > 4L && !ACTIVE_AIR_DIVES.containsKey(player.getUUID())) {
                st.airComboStep = 0;
            }
        }
    }

    public static void tickServer(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncPlayerAttributeModifiers(player, now);
        }

        if (!SCHEDULED_COMBO_HITS.isEmpty()) {
            Iterator<ScheduledComboHit> hitIt = SCHEDULED_COMBO_HITS.iterator();
            while (hitIt.hasNext()) {
                ScheduledComboHit h = hitIt.next();
                h.ticksRemaining--;
                if (h.ticksRemaining > 0) continue;
                hitIt.remove();
                if (!h.owner.isAlive() || h.owner.isRemoved() || !isHoldingDualBlade(h.owner)) continue;
                executeScheduledComboHit(h);
            }
        }

        if (!ACTIVE_BACKSTABS.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveBackstabStep>> it = ACTIVE_BACKSTABS.entrySet().iterator();
            while (it.hasNext()) {
                if (tickActiveBackstab(it.next().getValue())) it.remove();
            }
        }

        if (!ACTIVE_DAGGER_TOSSES.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveDaggerToss>> it = ACTIVE_DAGGER_TOSSES.entrySet().iterator();
            while (it.hasNext()) {
                if (tickActiveDaggerToss(it.next().getValue())) it.remove();
            }
        }

        if (!ACTIVE_AIR_DIVES.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveAirDive>> it = ACTIVE_AIR_DIVES.entrySet().iterator();
            while (it.hasNext()) {
                if (tickActiveAirDive(it.next().getValue())) it.remove();
            }
        }

        if (!ACTIVE_MUTILATIONS.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveMutilation>> dit = ACTIVE_MUTILATIONS.entrySet().iterator();
            while (dit.hasNext()) {
                if (tickActiveMutilation(dit.next().getValue())) dit.remove();
            }
        }

        if (++cleanupCounter >= 100) {
            cleanupCounter = 0;
            PLAYER_STATES.entrySet().removeIf(e -> server.getPlayerList().getPlayer(e.getKey()) == null);
            Iterator<Map.Entry<UUID, BleedTracker>> it = BLEED_TRACKERS.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue().lastTickGameTime > 240L) it.remove();
            }
        }
    }
}

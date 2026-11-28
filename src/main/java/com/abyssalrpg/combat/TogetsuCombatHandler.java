package com.abyssalrpg.combat;

import com.abyssalrpg.item.TogetsuGlowStyle;
import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.TogetsuActionC2SPayload;
import com.abyssalrpg.network.TogetsuColorC2SPayload;
import com.abyssalrpg.network.TogetsuSyncPayload;
import com.abyssalrpg.registry.ModEnchantments;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Trung tâm chiến đấu Server-authoritative cho **Togetsu (Sunraku Style)**:
 * - **Phần I — Dạng Song Kiếm (`32.0` dame, tốc đánh `4.0`, buff `Speed II`, độ bền `2031`):**
 *   1. `DUAL_1` (`0.25s`): Chém chéo tay phải + lướt nhẹ `0.3` block.
 *   2. `DUAL_2` (`0.25s`): Chém móc ngược tay trái.
 *   3. `DUAL_3` (`0.32s`): Xoay người chém kép `360°` quét AoE xung quanh (`3.2` block).
 *   4. `DUAL_4` (`0.28s`): Đâm liên hoàn 2 nhịp (nhát phải tức thì + nhát trái sau `3` ticks xuyên i-frame).
 *   5. `DUAL_5` (`0.45s`): Bật nhảy chém chữ X dứt điểm (`1.65×` dame, AoE phía trước + hất văng + tia lửa bạc).
 * - **Biến hình Hợp Thể tự do (`[R]` hoặc `[Shift + Chuột Phải]`, tay phụ trống):**
 *   + Animation `0.50s` (`10` ticks) hợp thể / `0.40s` (`8` ticks) tách kiếm, không yêu cầu thanh năng lượng & không hết giờ.
 * - **Phần II — Dạng Hợp Thể (`Twin Moon`, `48.0` dame, buff `Strength II`, `+1.5` tầm đánh):**
 *   1. `FUSED_1` (`0.35s`): Chém quét lưỡi trước (quét ngang rộng `4.6` block).
 *   2. `FUSED_2` (`0.35s`): Đảo tay quét lưỡi sau chéo lên (`4.6` block).
 *   3. `FUSED_3` (`0.45s`): Xoay cánh quạt tiến tới (`dash 0.8` block + xoay `720°` chém liên tiếp `4` hit cưa máy!).
 *   4. `FUSED_4` (`0.55s`): Nhảy lộn vòng `360°` bổ trăng khuyết tạo sóng ánh sáng hất tung quái (`4.5` block)!
 * - **Tuyệt kỹ Hợp Thể (`[Chuột Phải]` hoặc phím Kỹ Năng, hồi `7s`) — Nguyệt Luân Xoáy Bão (`CRESCENT_VORTEX`, `1.60s` / `32` ticks):**
 *   + Giai đoạn 1 (`0.00–0.50s`, ticks `1..10`): Lá chắn cánh quạt xoay siêu tốc — **miễn nhiễm sát thương phía trước & phản ngược mũi tên / cầu lửa**!
 *   + Giai đoạn 2 (`0.50–0.90s`, ticks `11..18`): Bứt tốc lốc xoáy xuyên mục tiêu **`3.5` blocks** như mũi khoan năng lượng (`4` hit nghiền, xuyên `30%` DEF).
 *   + Giai đoạn 3 (`0.90–1.40s`, ticks `19..28`): Phanh gấp xoay người **`180°`**, phóng **2 luồng kiếm khí trăng khuyết giao nhau hình chữ X** bay ngược lại xuyên kẻ địch (`100%` Crit, xuyên `60%` DEF)!
 *   + Giai đoạn 4 (`1.40–1.60s`, ticks `29..32`): Thu đại đao đặt chéo sau vai, đứng thẳng ngạo nghễ.
 */
public final class TogetsuCombatHandler {
    private static final int COMBO_RESET_TICKS = 44;
    private static final long TRANSFORM_GUARD_TICKS = 12L;     // 0.60s chống spam giữa lúc đang chạy animation biến hình
    public static final int VORTEX_DURATION_TICKS = 32;        // 1.60s Nguyệt Luân Xoáy Bão
    public static final int VORTEX_COOLDOWN_TICKS = 140;       // 7.0s hồi chiêu Nguyệt Luân Xoáy Bão
    private static final long PARRY_WINDOW_TICKS = 4L;         // 0.18s–0.20s cửa sổ Twin Riposte Parry (Gạt Đòn Hai Nhịp)
    private static final long GALE_STEP_COOLDOWN_TICKS = 24L;  // 1.20s hồi nội bộ Gale Deflect Step (Đỡ Trượt Xoay Người)
    private static final int AERIAL_GLIDE_MAX_TICKS = 30;      // 1.50s hãm rơi trên không tối đa mỗi lần nhảy (Aerial Cross Guard)

    private static final Map<UUID, PlayerTogetsuState> PLAYER_STATES = new HashMap<>();
    private static final Map<UUID, ActiveCrescentVortex> ACTIVE_VORTEX = new HashMap<>();
    private static final Map<UUID, ActiveDivePlunge> ACTIVE_DIVES = new HashMap<>();
    private static final Map<UUID, ActiveBuzzsaw> ACTIVE_BUZZSAWS = new HashMap<>();
    private static final Map<UUID, ActiveBoomerang> ACTIVE_BOOMERANGS = new HashMap<>();
    private static final List<ScheduledMultiHit> SCHEDULED_HITS = new ArrayList<>();
    private static final ThreadLocal<ActiveHitContext> ACTIVE_HIT = new ThreadLocal<>();
    private static final ThreadLocal<Float> OVERRIDE_ARMOR_PIERCE = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REENTRANT_GUARD_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private TogetsuCombatHandler() {}

    private static final class PlayerTogetsuState {
        int nextComboStep = 0;
        int airComboStep = 0;
        long lastSwingGameTime = -1000L;
        long lastAirSwingGameTime = -1000L;
        long lastTransformGameTime = -1000L;
        long dualGuardStartTick = -1000L;
        long lastGaleStepTick = -1000L;
        long lastParryTick = -1000L;
        int guardStrafeSign = 0;       // -1 (A/trái), 0 (không đi ngang), +1 (D/phải)
        int aerialGuardHoverTicks = 0; // Đếm tick hãm rơi trên không cho Aerial Cross Guard
        TogetsuMoveType lastMove = TogetsuMoveType.DUAL_1;
    }

    /** Hẹn giờ các hit nối tiếp trong combo cơ bản, combo mở rộng & cú đâm phản công Twin Riposte Parry. */
    private static final class ScheduledMultiHit {
        enum Kind {
            DUAL_4_SECOND_THRUST,
            FUSED_3_PROPELLER_TICK,
            FUSED_4_CRESCENT_SLAM,
            DUAL_PARRY_RIPOSTE_THRUST,
            DUAL_FLURRY_TICK,
            DUAL_FLURRY_FINISHER,
            DUAL_WALTZ_UPPERCUT,
            DUAL_AIR_2_WHEEL_TICK,
            FUSED_LAUNCHER_ASCENT,
            FUSED_AIR_1_BACK_BLADE,
            FUSED_AIR_2_SOMERSAULT_TICK
        }

        final ServerPlayer owner;
        final ServerLevel level;
        final Kind kind;
        final float damage;
        final float armorPierce;
        @Nullable
        final UUID preferredTargetId;
        int ticksRemaining;

        ScheduledMultiHit(ServerPlayer owner, ServerLevel level, Kind kind, float damage, float armorPierce, int delayTicks) {
            this(owner, level, kind, damage, armorPierce, delayTicks, null);
        }

        ScheduledMultiHit(ServerPlayer owner, ServerLevel level, Kind kind, float damage, float armorPierce,
                          int delayTicks, @Nullable UUID preferredTargetId) {
            this.owner = owner;
            this.level = level;
            this.kind = kind;
            this.damage = damage;
            this.armorPierce = armorPierce;
            this.ticksRemaining = delayTicks;
            this.preferredTargetId = preferredTargetId;
        }
    }

    /** Trạng thái lao cắm đất (`DUAL_AIR_3` `motionY = -1.4` & `FUSED_AIR_3` Thiên Nguyệt Giáng Thế `motionY = -1.3`). */
    private static final class ActiveDivePlunge {
        final ServerPlayer player;
        final ServerLevel level;
        final boolean fused;
        final float baseDamage;
        final float armorPierce;
        int ticks = 0;

        ActiveDivePlunge(ServerPlayer player, ServerLevel level, boolean fused, float baseDamage, float armorPierce) {
            this.player = player;
            this.level = level;
            this.fused = fused;
            this.baseDamage = baseDamage;
            this.armorPierce = armorPierce;
        }
    }

    /** Trạng thái **Crescent Buzzsaw (`FUSED_BUZZSAW`, 14 ticks)**: lấy đà `0.18s` -> dash `1.2b` xoay `1080°` 5 hit + gạt văng mũi tên! */
    private static final class ActiveBuzzsaw {
        final ServerPlayer player;
        final ServerLevel level;
        final float baseDamage;
        final float armorPierce;
        Vec3 dir;
        int tick = 0;

        ActiveBuzzsaw(ServerPlayer player, ServerLevel level, float baseDamage, float armorPierce) {
            this.player = player;
            this.level = level;
            this.baseDamage = baseDamage;
            this.armorPierce = armorPierce;
            this.dir = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        }
    }

    /** Trạng thái **Boomerang Crescent Throw (`FUSED_BOOMERANG`, 21 ticks)**: ném đại đao xoay 7 blocks rồi bay ngược về tay ở `0.75s` (tick 15) + chém quét bồi! */
    private static final class ActiveBoomerang {
        final ServerPlayer player;
        final ServerLevel level;
        final float baseDamage;
        final float armorPierce;
        final Vec3 origin;
        final Vec3 apex;
        final float throwYaw;
        int tick = 0;

        ActiveBoomerang(ServerPlayer player, ServerLevel level, float baseDamage, float armorPierce) {
            this.player = player;
            this.level = level;
            this.baseDamage = baseDamage;
            this.armorPierce = armorPierce;
            this.throwYaw = player.getYRot();
            Vec3 look = Vec3.directionFromRotation(Mth.clamp(player.getXRot(), -25.0F, 25.0F), this.throwYaw).normalize();
            this.origin = player.position().add(0.0, player.getBbHeight() * 0.62, 0.0);
            Vec3 rawEnd = this.origin.add(look.scale(7.0));
            HitResult wall = level.clip(new ClipContext(this.origin, rawEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double dist = (wall.getType() == HitResult.Type.BLOCK)
                    ? Math.max(2.0, wall.getLocation().distanceTo(this.origin) - 0.35)
                    : 7.0;
            this.apex = this.origin.add(look.scale(dist));
        }
    }

    /** Trạng thái 3 giai đoạn của tuyệt kỹ **Nguyệt Luân Xoáy Bão (`CRESCENT_VORTEX` — 32 ticks / 1.60s)**. */
    private static final class ActiveCrescentVortex {
        final ServerPlayer player;
        final ServerLevel level;
        final float baseDamage;
        final float armorPierce;
        Vec3 dashDir;
        float dashYawDeg;
        int tick = 0;
        boolean piercedAnyEnemy = false;

        ActiveCrescentVortex(ServerPlayer player, ServerLevel level, float baseDamage, float armorPierce) {
            this.player = player;
            this.level = level;
            this.baseDamage = baseDamage;
            this.armorPierce = armorPierce;
            this.dashYawDeg = player.getYRot();
            this.dashDir = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        }
    }

    public static final class ActiveHitContext {
        public final Player player;
        public final Entity rawTarget;
        @Nullable
        public final LivingEntity realTarget;
        public final ItemStack stack;
        public final boolean fused;
        public final TogetsuMoveType moveType;
        public final int comboStep;
        public final boolean directFullHit;
        public final boolean enchantCritTriggered;
        public final float armorPierce;
        public boolean attackExecuted;
        public boolean hitLanded;
        public float finalRawDamage;

        ActiveHitContext(Player player, Entity rawTarget, @Nullable LivingEntity realTarget,
                         ItemStack stack, boolean fused, TogetsuMoveType moveType, int comboStep,
                         boolean directFullHit, boolean enchantCritTriggered, float armorPierce) {
            this.player = player;
            this.rawTarget = rawTarget;
            this.realTarget = realTarget;
            this.stack = stack;
            this.fused = fused;
            this.moveType = moveType;
            this.comboStep = comboStep;
            this.directFullHit = directFullHit;
            this.enchantCritTriggered = enchantCritTriggered;
            this.armorPierce = armorPierce;
        }
    }

    public static boolean isHoldingTogetsu(@Nullable LivingEntity entity) {
        return entity != null && entity.getMainHandItem().is(ModItems.TOGETSU);
    }

    public static void onStartDualGuard(ServerPlayer player) {
        if (!isHoldingTogetsu(player) || TogetsuItem.isFused(player.getMainHandItem())) {
            return;
        }
        PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
        st.dualGuardStartTick = player.serverLevel().getGameTime();
    }

    public static void onReleaseDualGuard(ServerPlayer player) {
        PlayerTogetsuState st = PLAYER_STATES.get(player.getUUID());
        if (st != null) {
            st.guardStrafeSign = 0;
        }
    }

    private static boolean isActivelyDualGuarding(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        return main.is(ModItems.TOGETSU)
                && !TogetsuItem.isFused(main)
                && player.getOffhandItem().isEmpty()
                && player.isUsingItem()
                && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
    }

    /**
     * Bảo vệ & phản đòn cho **Togetsu**:
     * - **Dạng Hợp Thể (`CRESCENT_VORTEX`)**: Giai đoạn 1 miễn `100%` sát thương phía trước & phản đạn; Giai đoạn 2 miễn sát thương va chạm/rơi.
     * - **Dạng Song Kiếm (5 Thế Đỡ Song Kiếm khi giữ `[Chuột Phải]`)**:
     *   1. **Twin Riposte Parry (`Gạt Đòn Hai Nhịp`)**: Bấm đỡ trong `0.18s–0.20s` trước khi bị đánh -> miễn `100%` sát thương, hất choáng địch, tự động tung 1 nhát đâm chí mạng bằng tay phải!
     *   2. **Aerial Cross Guard (`Đỡ Trên Không`)**: Đỡ khi đang trên không -> chặn `100%` đạn / giảm `65%` cận chiến, bật giật lùi nhẹ (`motionY = 0.10`, lùi `0.4` block) & hãm rơi tự do!
     *   3. **Gale Deflect Step (`Đỡ Trượt Xoay Người`)**: Đỡ trúng đòn khi đang giữ phím di chuyển ngang (`A`/`D`) -> miễn đẩy lùi, giảm `85%` sát thương, xoay `90°` lướt vòng sang hông/sau lưng địch `1.2` block kèm vệt gió trắng!
     *   4. **Reverse Tonfa Guard (`Đỡ Cầm Ngược Kẹp Lưỡi`)**: Giữ đỡ + di chuyển ngang (`A`/`D`) -> chặn cả đòn đánh bên sườn & giảm `75%` sát thương quét ngang!
     *   5. **Cross Scissors Guard (`Đỡ Chữ Thập`)**: Giữ đỡ trực diện cơ bản -> giảm `55%` sát thương & chặn đạn phía trước!
     */
    public static boolean tryDeflectVortexOrDashDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer player) || source == null) {
            return false;
        }
        if (Boolean.TRUE.equals(REENTRANT_GUARD_DAMAGE.get())) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        // Miễn sát thương rơi khi đang lao cắm đất (`DUAL_AIR_3` hoặc `FUSED_AIR_3` Thiên Nguyệt Giáng Thế)!
        if (source.is(DamageTypeTags.IS_FALL) && ACTIVE_DIVES.containsKey(player.getUUID())) {
            return true;
        }
        ActiveCrescentVortex v = ACTIVE_VORTEX.get(player.getUUID());
        if (v != null) {
            // Giai đoạn 2: Miễn sát thương rơi/va chạm khi đang bứt tốc lốc xoáy
            if (v.tick >= 11 && v.tick <= 19) {
                return source.is(DamageTypeTags.IS_FALL) || source.getEntity() != null;
            }
            // Giai đoạn 1 (Deflect Spin — 0.00s..0.50s): Miễn nhiễm hoàn toàn mọi đòn đánh/đạn phía trước!
            if (v.tick <= 10) {
                Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
                Vec3 srcPos = source.getSourcePosition();
                if (srcPos == null && source.getEntity() != null) {
                    srcPos = source.getEntity().position();
                }
                boolean frontal = true;
                if (srcPos != null) {
                    Vec3 toSrc = new Vec3(srcPos.x - player.getX(), 0.0, srcPos.z - player.getZ());
                    if (toSrc.lengthSqr() > 1e-4) {
                        frontal = toSrc.normalize().dot(look) >= -0.22;
                    }
                }
                if (frontal) {
                    ServerLevel level = player.serverLevel();
                    Vec3 sparkPos = player.position().add(look.scale(1.15)).add(0.0, 1.05, 0.0);
                    level.playSound(null, sparkPos.x, sparkPos.y, sparkPos.z,
                            SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.05F, 1.45F);
                    level.playSound(null, sparkPos.x, sparkPos.y, sparkPos.z,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.90F, 1.70F);
                    if (source.getEntity() instanceof LivingEntity attacker && attacker != player) {
                        Vec3 push = attacker.position().subtract(player.position());
                        Vec3 dir = push.horizontalDistanceSqr() > 1e-4
                                ? new Vec3(push.x, 0.0, push.z).normalize()
                                : look;
                        attacker.push(dir.x * 0.55, 0.16, dir.z * 0.55);
                        attacker.hurtMarked = true;
                    }
                    broadcastSync(level, player, TogetsuMoveType.CRESCENT_VORTEX, true,
                            TogetsuSyncPayload.VFX_VORTEX_DEFLECT_SPARK, sparkPos, 1.0F);
                    return true;
                }
            }
        }

        // === 5 THẾ ĐỠ SONG KIẾM TOGETSU (DUAL BLADES GUARD) ===
        if (!isActivelyDualGuarding(player) || amount <= 0.0F) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
            return false;
        }
        return handleDualBladesGuard(player, source, amount);
    }

    private static boolean handleDualBladesGuard(ServerPlayer player, DamageSource source, float amount) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        ItemStack stack = player.getMainHandItem();
        PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());

        Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        Vec3 rightVec = new Vec3(-look.z, 0.0, look.x).normalize();
        Vec3 srcPos = source.getSourcePosition();
        if (srcPos == null && source.getEntity() != null) {
            srcPos = source.getEntity().position();
        }
        Vec3 toSrcH = Vec3.ZERO;
        double frontDot = 1.0;
        if (srcPos != null) {
            Vec3 raw = new Vec3(srcPos.x - player.getX(), 0.0, srcPos.z - player.getZ());
            if (raw.lengthSqr() > 1e-4) {
                toSrcH = raw.normalize();
                frontDot = toSrcH.dot(look);
            }
        }

        boolean isProjectile = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile;
        boolean airborne = !player.onGround() && !player.isInWater() && !player.isFallFlying();
        int strafeSign = st.guardStrafeSign;
        if (strafeSign == 0) {
            Vec3 vel = player.getDeltaMovement();
            double sideVel = vel.x * rightVec.x + vel.z * rightVec.z;
            if (Math.abs(sideVel) > 0.045) {
                strafeSign = sideVel > 0.0 ? 1 : -1;
            }
        }
        boolean strafing = (strafeSign != 0);

        // Kiểm tra góc chắn: Reverse Tonfa Guard (khi đi ngang) bảo vệ cả 2 bên sườn (-0.45); các thế khác bảo vệ phía trước (-0.15)
        double minArcDot = strafing ? -0.45 : -0.15;
        if (!source.is(DamageTypeTags.IS_EXPLOSION) && frontDot < minArcDot) {
            return false;
        }

        Vec3 guardPos = player.position().add(look.scale(0.85)).add(0.0, 1.08, 0.0);

        // === 1. TWIN RIPOSTE PARRY (Gạt Đòn Hai Nhịp — bấm đỡ trong 0.18s–0.20s trước khi bị đánh!) ===
        boolean parryWindow = (now - st.dualGuardStartTick) <= PARRY_WINDOW_TICKS && (now - st.lastParryTick) >= 10L;
        if (parryWindow) {
            st.lastParryTick = now;
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            }
            if (source.getDirectEntity() instanceof Projectile proj) {
                double spd = Math.max(1.55, proj.getDeltaMovement().length() * 1.60);
                Vec3 aim = Vec3.directionFromRotation(Mth.clamp(player.getXRot(), -35.0F, 35.0F), player.getYRot()).normalize();
                proj.setOwner(player);
                proj.setDeltaMovement(aim.scale(spd));
                proj.hurtMarked = true;
            }
            UUID riposteTargetId = null;
            if (source.getEntity() instanceof LivingEntity attacker && attacker != player && attacker.isAlive()) {
                riposteTargetId = attacker.getUUID();
                // Hất văng thế đánh & choáng ngắn kẻ địch!
                Vec3 pushDir = toSrcH.lengthSqr() > 1e-4 ? toSrcH : look;
                attacker.push(pushDir.x * 0.42, 0.14, pushDir.z * 0.42);
                attacker.hurtMarked = true;
                attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 3, false, true, true));
                attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 24, 1, false, true, true));
            }
            // Tự động tung 1 nhát Đâm Chí Mạng bằng tay phải sau 2 ticks (ngay khi tay trái gạt mở góc)!
            float baseDmg = (float) Math.max(TogetsuItem.DUAL_DAMAGE, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            int pierceLv = ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE);
            float ripostePierce = Mth.clamp(0.35F + resolveEnchantArmorPierce(pierceLv), 0.35F, 0.70F);
            SCHEDULED_HITS.add(new ScheduledMultiHit(
                    player, level, ScheduledMultiHit.Kind.DUAL_PARRY_RIPOSTE_THRUST,
                    baseDmg * 1.50F, ripostePierce, 2, riposteTargetId));

            level.playSound(null, guardPos.x, guardPos.y, guardPos.z,
                    SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.75F, 1.85F);
            level.playSound(null, guardPos.x, guardPos.y, guardPos.z,
                    ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 1.05F, 1.32F);
            ModNetworking.sendShakeNearby(level, guardPos, 16.0, 0.42F, 4);
            broadcastSync(level, player, TogetsuMoveType.DUAL_GUARD_PARRY, false,
                    TogetsuSyncPayload.VFX_GUARD_PARRY_SPARK, guardPos, 1.0F);
            return true;
        }

        // === 2. AERIAL CROSS GUARD (Đỡ Trên Không — chặn đạn 100%, cận chiến -65%, đẩy giật lùi motionY = 0.10 & ngang 0.4b!) ===
        if (airborne) {
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            }
            if (isProjectile) {
                if (source.getDirectEntity() instanceof Projectile proj) {
                    proj.discard();
                }
            } else {
                applyReducedGuardDamage(player, source, amount * 0.35F);
            }
            // Đẩy người giật lùi nhẹ trên không trung: motionY = 0.10, lùi ngang ~0.4 blocks!
            Vec3 away = (toSrcH.lengthSqr() > 1e-4 ? toSrcH.scale(-1.0) : look.scale(-1.0));
            player.setDeltaMovement(away.x * 0.34, 0.10, away.z * 0.34);
            player.fallDistance = 0.0F;
            player.hurtMarked = true;
            st.aerialGuardHoverTicks = Math.max(0, st.aerialGuardHoverTicks - 8);

            level.playSound(null, guardPos.x, guardPos.y, guardPos.z,
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.95F, 1.48F);
            broadcastSync(level, player, TogetsuMoveType.DUAL_1, false,
                    TogetsuSyncPayload.VFX_GUARD_AERIAL_HIT, guardPos, 1.0F);
            return true;
        }

        // === 3. GALE DEFLECT STEP (Đỡ Trượt Xoay Người — giữ A/D khi bị đánh -> miễn đẩy lùi, lướt vòng 1.2b sang hông/sau địch!) ===
        if (strafing && (now - st.lastGaleStepTick) >= GALE_STEP_COOLDOWN_TICKS) {
            st.lastGaleStepTick = now;
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            }
            if (isProjectile) {
                if (source.getDirectEntity() instanceof Projectile proj) {
                    proj.discard();
                }
            } else {
                // Giảm 85% sát thương & triệt tiêu hoàn toàn lực đẩy lùi!
                Vec3 savedVel = player.getDeltaMovement();
                applyReducedGuardDamage(player, source, amount * 0.15F);
                player.setDeltaMovement(savedVel);
            }

            // Lướt ngang + cong vòng ra hông/sau lưng kẻ địch 1.2 blocks (có kiểm tra tường clip an toàn!)
            double sideSign = (strafeSign >= 0) ? 1.0 : -1.0;
            Vec3 stepDir = rightVec.scale(sideSign * 0.88).add(look.scale(0.47)).normalize();
            Vec3 from = player.position();
            Vec3 dest = from.add(stepDir.scale(1.2));
            HitResult wall = level.clip(new ClipContext(
                    from.add(0.0, 0.6, 0.0), dest.add(0.0, 0.6, 0.0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double safeDist = (wall.getType() == HitResult.Type.BLOCK)
                    ? Math.max(0.0, wall.getLocation().distanceTo(from.add(0.0, 0.6, 0.0)) - 0.35)
                    : 1.2;
            if (safeDist > 0.15) {
                Vec3 targetPos = from.add(stepDir.scale(safeDist));
                player.teleportTo(targetPos.x, targetPos.y, targetPos.z);
                player.setDeltaMovement(stepDir.scale(0.32).add(0.0, 0.05, 0.0));
                player.hurtMarked = true;
            } else {
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
            }

            level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                    ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 1.00F, 1.42F);
            level.playSound(null, guardPos.x, guardPos.y, guardPos.z,
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.62F);
            broadcastSync(level, player, TogetsuMoveType.DUAL_GUARD_GALE_STEP, false,
                    TogetsuSyncPayload.VFX_GUARD_GALE_STEP, from.add(0.0, 0.9, 0.0), (float) sideSign);
            return true;
        }

        // === 4. REVERSE TONFA GUARD (Đỡ Cầm Ngược Kẹp Lưỡi — đi ngang chặn đòn sườn & giảm 75% sát thương quét ngang!) ===
        if (strafing) {
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            }
            if (isProjectile) {
                if (source.getDirectEntity() instanceof Projectile proj) {
                    proj.discard();
                }
            } else {
                applyReducedGuardDamage(player, source, amount * 0.25F);
            }
            level.playSound(null, guardPos.x, guardPos.y, guardPos.z,
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.90F, 1.40F);
            broadcastSync(level, player, TogetsuMoveType.DUAL_1, false,
                    TogetsuSyncPayload.VFX_GUARD_TONFA_HIT, guardPos, 1.0F);
            return true;
        }

        // === 5. CROSS SCISSORS GUARD (Đỡ Chữ Thập — giữ Chuột Phải cơ bản: giảm 55% sát thương, chặn đạn phía trước!) ===
        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
        if (isProjectile) {
            if (source.getDirectEntity() instanceof Projectile proj) {
                proj.discard();
            }
        } else {
            applyReducedGuardDamage(player, source, amount * 0.45F);
        }
        level.playSound(null, guardPos.x, guardPos.y, guardPos.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.92F, 1.32F);
        broadcastSync(level, player, TogetsuMoveType.DUAL_1, false,
                TogetsuSyncPayload.VFX_GUARD_CROSS_HIT, guardPos, 1.0F);
        return true;
    }

    private static void applyReducedGuardDamage(ServerPlayer player, DamageSource source, float reducedAmount) {
        if (reducedAmount <= 0.01F) {
            return;
        }
        REENTRANT_GUARD_DAMAGE.set(Boolean.TRUE);
        try {
            player.hurt(source, reducedAmount);
        } finally {
            REENTRANT_GUARD_DAMAGE.set(Boolean.FALSE);
        }
    }

    public static float getActiveArmorPierceFraction(LivingEntity victim, DamageSource source) {
        if (source == null || source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return 0.0F;
        }
        Float ov = OVERRIDE_ARMOR_PIERCE.get();
        if (ov != null && ov > 0.0F) {
            return ov;
        }
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx != null && ctx.directFullHit && ctx.realTarget == victim && source.getEntity() == ctx.player) {
            return ctx.armorPierce;
        }
        return 0.0F;
    }

    private static float resolveEnchantArmorPierce(int pierceLv) {
        return switch (pierceLv) {
            case 1 -> 0.05F;
            case 2 -> 0.12F;
            default -> pierceLv >= 3 ? 0.20F : 0.0F;
        };
    }

    // ==================== TICK SERVER ====================

    public static void tickServer(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ItemStack main = player.getMainHandItem();
            if (!main.is(ModItems.TOGETSU)) {
                continue;
            }
            if ((player.serverLevel().getGameTime() % 10L) == 0L) {
                TogetsuItem.ensureAttributesUpToDate(main);
                applyFormBuff(player, TogetsuItem.isFused(main));
            }
            // Pose 5: Aerial Cross Guard — hãm rơi tự do khi giữ Chuột Phải trên không trung!
            PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
            if (player.onGround() || player.isInWater() || player.isFallFlying()) {
                st.aerialGuardHoverTicks = 0;
                if (!ACTIVE_DIVES.containsKey(player.getUUID()) && (player.serverLevel().getGameTime() - st.lastAirSwingGameTime) > 4L) {
                    st.airComboStep = 0;
                }
            } else if (isActivelyDualGuarding(player) && st.aerialGuardHoverTicks < AERIAL_GLIDE_MAX_TICKS) {
                st.aerialGuardHoverTicks++;
                Vec3 vel = player.getDeltaMovement();
                if (vel.y < -0.06) {
                    player.setDeltaMovement(vel.x, Mth.lerp(0.45, vel.y, -0.05), vel.z);
                    player.hurtMarked = true;
                }
                if (player.fallDistance > 1.5F) {
                    player.fallDistance = 1.5F;
                }
            }
        }

        // 2. Xử lý các đòn multi-hit hẹn giờ
        if (!SCHEDULED_HITS.isEmpty()) {
            Iterator<ScheduledMultiHit> it = SCHEDULED_HITS.iterator();
            while (it.hasNext()) {
                ScheduledMultiHit h = it.next();
                h.ticksRemaining--;
                if (h.ticksRemaining > 0) {
                    continue;
                }
                it.remove();
                if (!h.owner.isAlive() || h.owner.isRemoved() || !isHoldingTogetsu(h.owner)) {
                    continue;
                }
                executeScheduledMultiHit(h);
            }
        }

        // 3. Xử lý tuyệt kỹ 3 giai đoạn Nguyệt Luân Xoáy Bão (`CRESCENT_VORTEX` — 32 ticks / 1.60s)
        if (!ACTIVE_VORTEX.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveCrescentVortex>> it = ACTIVE_VORTEX.entrySet().iterator();
            while (it.hasNext()) {
                ActiveCrescentVortex v = it.next().getValue();
                if (!tickCrescentVortex(v)) {
                    it.remove();
                }
            }
        }

        // 4. Xử lý lao cắm đất trên không (`DUAL_AIR_3` & `FUSED_AIR_3` Thiên Nguyệt Giáng Thế)
        if (!ACTIVE_DIVES.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveDivePlunge>> it = ACTIVE_DIVES.entrySet().iterator();
            while (it.hasNext()) {
                if (!tickDivePlunge(it.next().getValue())) {
                    it.remove();
                }
            }
        }

        // 5. Xử lý Bánh Xe Nghiền Nát (`FUSED_BUZZSAW`: xoay Roll 1080° 5 hit + gạt văng mũi tên!)
        if (!ACTIVE_BUZZSAWS.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveBuzzsaw>> it = ACTIVE_BUZZSAWS.entrySet().iterator();
            while (it.hasNext()) {
                if (!tickBuzzsaw(it.next().getValue())) {
                    it.remove();
                }
            }
        }

        // 6. Xử lý Phóng Nguyệt Luân (`FUSED_BOOMERANG`: bay 7 blocks & quay lại tay ở 0.75s + chém quét bồi!)
        if (!ACTIVE_BOOMERANGS.isEmpty()) {
            Iterator<Map.Entry<UUID, ActiveBoomerang>> it = ACTIVE_BOOMERANGS.entrySet().iterator();
            while (it.hasNext()) {
                if (!tickBoomerang(it.next().getValue())) {
                    it.remove();
                }
            }
        }
    }

    private static boolean tickDivePlunge(ActiveDivePlunge d) {
        ServerPlayer player = d.player;
        ServerLevel level = d.level;
        if (!player.isAlive() || player.isRemoved() || !isHoldingTogetsu(player)) {
            return false;
        }
        d.ticks++;
        player.fallDistance = 0.0F;
        if (player.onGround() || player.isInWater() || d.ticks >= 28) {
            Vec3 impact = player.position();
            double radius = d.fused ? 3.6 : 3.2;
            AABB box = new AABB(impact.x - radius - 0.5, impact.y - 1.2, impact.z - radius - 0.5,
                    impact.x + radius + 0.5, impact.y + 2.8, impact.z + radius + 0.5);
            float slamDmg = d.baseDamage * (d.fused ? 1.55F : 1.40F);
            OVERRIDE_ARMOR_PIERCE.set(Math.max(d.armorPierce, 0.25F));
            try {
                Set<UUID> seen = new HashSet<>();
                for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                    LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(cand);
                    if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                    if (!seen.add(real.getUUID())) continue;
                    if (real.position().subtract(impact).horizontalDistanceSqr() > radius * radius) continue;
                    real.invulnerableTime = 0;
                    real.hurtTime = 0;
                    cand.hurt(player.damageSources().playerAttack(player), slamDmg);
                    Vec3 out = real.position().subtract(impact);
                    Vec3 dir = out.horizontalDistanceSqr() > 1e-4 ? new Vec3(out.x, 0.0, out.z).normalize() : Vec3.directionFromRotation(0.0F, player.getYRot());
                    real.push(dir.x * (d.fused ? 0.72 : 0.48), d.fused ? 0.55 : 0.36, dir.z * (d.fused ? 0.72 : 0.48));
                    real.hurtMarked = true;
                    level.sendParticles(ParticleTypes.CRIT, real.getX(), real.getY() + 0.9, real.getZ(), 8, 0.3, 0.3, 0.3, 0.16);
                }
            } finally {
                OVERRIDE_ARMOR_PIERCE.remove();
            }
            level.playSound(null, impact.x, impact.y, impact.z,
                    SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.78F, d.fused ? 0.76F : 1.15F);
            level.playSound(null, impact.x, impact.y, impact.z,
                    ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.15F, d.fused ? 0.72F : 1.05F);
            ModNetworking.sendShakeNearby(level, impact, 20.0, d.fused ? 0.72F : 0.55F, 6);
            broadcastSync(level, player, d.fused ? TogetsuMoveType.FUSED_AIR_3 : TogetsuMoveType.DUAL_AIR_3,
                    d.fused, d.fused ? TogetsuSyncPayload.VFX_FUSED_AIR_SLAM : TogetsuSyncPayload.VFX_DUAL_AIR_SLAM,
                    impact.add(0.0, 0.12, 0.0), (float) radius);
            return false;
        }
        // Duy trì tốc độ lao cắm thẳng xuống đất: Dual = -1.4, Fused = -1.3
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        player.setDeltaMovement(fwd.x * 0.16, d.fused ? -1.30 : -1.40, fwd.z * 0.16);
        player.hurtMarked = true;
        return true;
    }

    private static boolean tickBuzzsaw(ActiveBuzzsaw b) {
        ServerPlayer player = b.player;
        ServerLevel level = b.level;
        if (!player.isAlive() || player.isRemoved() || !isHoldingTogetsu(player) || !TogetsuItem.isFused(player.getMainHandItem())) {
            return false;
        }
        b.tick++;
        // GĐ 1 (ticks 1..3 | 0.00–0.18s): Vặn trục lấy đà
        if (b.tick <= 3) {
            b.dir = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            return true;
        }
        // GĐ 2 (ticks 4..14 | 0.18–0.70s): Xoay cưa 1080° lướt tới 1.2 blocks, chém 5 hit cực nhanh + tự động gạt văng mũi tên!
        if (b.tick == 4) {
            applyForwardImpulse(level, player, b.dir, 0.72, 0.0);
            level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.05F, 1.30F);
        }
        // Gạt văng toàn bộ mũi tên / đạn bắn tới trước bánh xe cưa!
        Vec3 center = player.position().add(b.dir.scale(1.65)).add(0.0, 1.05, 0.0);
        AABB reflectBox = new AABB(center.x - 2.2, center.y - 1.5, center.z - 2.2, center.x + 2.2, center.y + 1.5, center.z + 2.2);
        for (Projectile proj : level.getEntitiesOfClass(Projectile.class, reflectBox, p -> p.isAlive() && p.getOwner() != player)) {
            Vec3 away = proj.position().subtract(player.position());
            Vec3 outDir = away.horizontalDistanceSqr() > 1e-4 ? new Vec3(away.x, 0.25, away.z).normalize() : b.dir;
            proj.setOwner(player);
            proj.setDeltaMovement(outDir.scale(1.45));
            proj.hurtMarked = true;
            level.playSound(null, proj.getX(), proj.getY(), proj.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.90F, 1.55F);
            broadcastSync(level, player, TogetsuMoveType.FUSED_BUZZSAW, true,
                    TogetsuSyncPayload.VFX_BUZZSAW_DEFLECT, proj.position(), 1.0F);
        }
        // 5 hit cực nhanh tại ticks 4, 6, 8, 10, 12!
        if (b.tick >= 4 && b.tick <= 12 && (b.tick % 2) == 0) {
            AABB hitBox = new AABB(player.position().add(0, 0.0, 0), center).inflate(1.95, 1.20, 1.95);
            boolean hit = hitConeTargets(level, player, hitBox, b.dir, 4.3, 0.05, b.baseDamage * 0.46F, b.armorPierce, 0.24, 0.05, 7, true);
            level.playSound(null, center.x, center.y, center.z,
                    ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.88F, 1.15F + (b.tick - 4) * 0.04F);
            if (hit) {
                broadcastSync(level, player, TogetsuMoveType.FUSED_BUZZSAW, true,
                        TogetsuSyncPayload.VFX_PROPELLER_GRIND, center, 1.0F);
            }
        }
        return b.tick < 14;
    }

    private static boolean tickBoomerang(ActiveBoomerang bm) {
        ServerPlayer player = bm.player;
        ServerLevel level = bm.level;
        if (!player.isAlive() || player.isRemoved() || !isHoldingTogetsu(player) || !TogetsuItem.isFused(player.getMainHandItem())) {
            return false;
        }
        bm.tick++;
        // GĐ 1 (ticks 3..14 | 0.15s..0.70s): Đại đao xoay tròn bay thẳng ra 7 blocks rồi vòng ngược lại tay người chơi ở tick 15 (0.75s)!
        if (bm.tick >= 3 && bm.tick <= 14) {
            if (bm.tick == 3) {
                float dist = (float) bm.origin.distanceTo(bm.apex);
                broadcastSync(level, player, TogetsuMoveType.FUSED_BOOMERANG, true,
                        TogetsuSyncPayload.VFX_BOOMERANG_FLIGHT, bm.origin, dist, bm.throwYaw);
                level.playSound(null, bm.origin.x, bm.origin.y, bm.origin.z,
                        SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.05F, 1.18F);
            }
            float u = (bm.tick - 3) / 11.0F;
            Vec3 curPos;
            if (u <= 0.5F) {
                float outT = u / 0.5F;
                curPos = bm.origin.lerp(bm.apex, 1.0F - (1.0F - outT) * (1.0F - outT));
            } else {
                float retT = (u - 0.5F) / 0.5F;
                Vec3 handNow = player.position().add(0.0, player.getBbHeight() * 0.62, 0.0);
                curPos = bm.apex.lerp(handNow, retT * retT);
            }
            if ((bm.tick & 1) == 1) {
                AABB sliceBox = new AABB(curPos.x - 1.9, curPos.y - 1.1, curPos.z - 1.9,
                        curPos.x + 1.9, curPos.y + 1.1, curPos.z + 1.9);
                OVERRIDE_ARMOR_PIERCE.set(Math.max(bm.armorPierce, 0.30F));
                try {
                    Set<UUID> seen = new HashSet<>();
                    for (Entity cand : level.getEntities(player, sliceBox, e -> e.isAlive() && e.isPickable() && e != player)) {
                        LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(cand);
                        if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                        if (!seen.add(real.getUUID())) continue;
                        real.invulnerableTime = 0;
                        real.hurtTime = 0;
                        if (cand.hurt(player.damageSources().playerAttack(player), bm.baseDamage * 0.62F)) {
                            Vec3 hp = real.getBoundingBox().getCenter();
                            level.sendParticles(ParticleTypes.CRIT, hp.x, hp.y, hp.z, 6, 0.25, 0.25, 0.25, 0.14);
                        }
                    }
                } finally {
                    OVERRIDE_ARMOR_PIERCE.remove();
                }
                level.playSound(null, curPos.x, curPos.y, curPos.z,
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.72F, 1.38F);
            }
            return true;
        }
        // GĐ 2 (tick 15..21 | 0.75s..1.05s): Bắt vũ khí lại tay (scale = 1) & tung ngay nhát chém ngang 360° cực rộng!
        if (bm.tick == 16) {
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            AABB box = player.getBoundingBox().inflate(4.9, 1.6, 4.9);
            cleaveAround(level, player, null, box, 4.85, -1.0, fwd, bm.baseDamage * 1.25F, Math.max(bm.armorPierce, 0.25F), 0.58, 0.22, 8);
            level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                    ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.20F, 0.86F);
            ModNetworking.sendShakeNearby(level, player.position(), 18.0, 0.50F, 5);
        }
        return bm.tick < 21;
    }

    private static void executeScheduledMultiHit(ScheduledMultiHit h) {
        ServerPlayer player = h.owner;
        ServerLevel level = h.level;
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();

        switch (h.kind) {
            case DUAL_4_SECOND_THRUST -> {
                // Hit 4 nhịp 2: Tay trái xoay cầm thuận phóng đâm thẳng tới trước!
                Vec3 tipCenter = player.position().add(fwd.scale(2.15)).add(0.0, 1.0, 0.0);
                AABB box = new AABB(player.position().add(0, 0.1, 0), tipCenter).inflate(1.35, 0.95, 1.35);
                hitConeTargets(level, player, box, fwd, 3.6, 0.35, h.damage, h.armorPierce, 0.18, 0.08, 4, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.86F, 1.36F);
            }
            case FUSED_3_PROPELLER_TICK -> {
                // Hit 3 Propeller Whirlwind: bánh xe lưỡi cưa xoay 720° chém liên tiếp 3–4 hit nhỏ phía trước!
                Vec3 center = player.position().add(fwd.scale(2.25)).add(0.0, 1.05, 0.0);
                AABB box = new AABB(player.position().add(0, 0.0, 0), center).inflate(1.85, 1.15, 1.85);
                boolean hit = hitConeTargets(level, player, box, fwd, 4.1, 0.12, h.damage, h.armorPierce, 0.22, 0.06, 6, true);
                level.playSound(null, center.x, center.y, center.z,
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.85F, 1.18F + level.random.nextFloat() * 0.24F);
                if (hit) {
                    broadcastSync(level, player, TogetsuMoveType.FUSED_3, true,
                            TogetsuSyncPayload.VFX_PROPELLER_GRIND, center, 1.0F);
                }
            }
            case FUSED_4_CRESCENT_SLAM -> {
                // Hit 4 Crescent Moon Slam: cắm lưỡi đại đao xuống mặt đất, tạo sóng ánh sáng trăng khuyết hất tung quái!
                Vec3 slamPos = player.position().add(fwd.scale(2.10));
                AABB box = new AABB(slamPos.x - 4.6, slamPos.y - 1.5, slamPos.z - 4.6,
                        slamPos.x + 4.6, slamPos.y + 3.2, slamPos.z + 4.6);
                OVERRIDE_ARMOR_PIERCE.set(h.armorPierce);
                try {
                    Set<UUID> seen = new HashSet<>();
                    for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                        LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(cand);
                        if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                        if (!seen.add(real.getUUID())) continue;
                        if (real.position().subtract(slamPos).horizontalDistanceSqr() > 4.5 * 4.5) continue;
                        real.invulnerableTime = 0;
                        real.hurtTime = 0;
                        cand.hurt(player.damageSources().playerAttack(player), h.damage);
                        Vec3 out = real.position().subtract(slamPos);
                        Vec3 dir = out.horizontalDistanceSqr() > 1e-4 ? new Vec3(out.x, 0.0, out.z).normalize() : fwd;
                        real.push(dir.x * 0.45, 0.56, dir.z * 0.45);
                        real.hurtMarked = true;
                        level.sendParticles(ParticleTypes.CRIT, real.getX(), real.getY() + 0.9, real.getZ(), 8, 0.3, 0.3, 0.3, 0.16);
                    }
                } finally {
                    OVERRIDE_ARMOR_PIERCE.remove();
                }
                level.playSound(null, slamPos.x, slamPos.y, slamPos.z,
                        SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.72F, 0.82F);
                level.playSound(null, slamPos.x, slamPos.y, slamPos.z,
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.15F, 0.74F);
                ModNetworking.sendShakeNearby(level, slamPos, 20.0, 0.65F, 6);
                broadcastSync(level, player, TogetsuMoveType.FUSED_4, true,
                        TogetsuSyncPayload.VFX_CRESCENT_SLAM_RING, slamPos.add(0.0, 0.12, 0.0), 4.5F);
            }
            case DUAL_PARRY_RIPOSTE_THRUST -> {
                // Pose 3 — Twin Riposte Parry: Tự động tung 1 nhát Đâm Chí Mạng bằng tay phải xuyên cổ mục tiêu!
                boolean struck = false;
                OVERRIDE_ARMOR_PIERCE.set(h.armorPierce);
                try {
                    if (h.preferredTargetId != null) {
                        Entity preferred = level.getEntity(h.preferredTargetId);
                        LivingEntity real = preferred != null ? DualBladeCombatHandler.resolveRealLivingTarget(preferred) : null;
                        if (real != null && real.isAlive() && real != player && !real.isAlliedTo(player)
                                && real.distanceToSqr(player) <= 4.8 * 4.8) {
                            real.invulnerableTime = 0;
                            real.hurtTime = 0;
                            if (preferred.hurt(player.damageSources().playerAttack(player), h.damage)) {
                                struck = true;
                                real.push(fwd.x * 0.35, 0.12, fwd.z * 0.35);
                                real.hurtMarked = true;
                                Vec3 hp = real.getBoundingBox().getCenter();
                                level.sendParticles(ParticleTypes.CRIT, hp.x, hp.y, hp.z, 14, 0.30, 0.30, 0.30, 0.18);
                            }
                        }
                    }
                } finally {
                    OVERRIDE_ARMOR_PIERCE.remove();
                }
                if (!struck) {
                    Vec3 tipCenter = player.position().add(fwd.scale(2.25)).add(0.0, 1.05, 0.0);
                    AABB box = new AABB(player.position().add(0, 0.1, 0), tipCenter).inflate(1.45, 1.0, 1.45);
                    hitConeTargets(level, player, box, fwd, 4.2, 0.25, h.damage, h.armorPierce, 0.35, 0.12, 1, true);
                }
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.05F, 1.25F);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.95F, 1.48F);
            }
            case DUAL_FLURRY_TICK -> {
                // Thousand Cuts Flurry: 6 nhát đâm tốc độ cực đại vào vùng hình nón 2.5 blocks phía trước!
                Vec3 coneTip = player.position().add(fwd.scale(1.85)).add(0.0, 1.0, 0.0);
                AABB box = new AABB(player.position().add(0, 0.1, 0), coneTip).inflate(1.35, 1.0, 1.35);
                hitConeTargets(level, player, box, fwd, 3.0, 0.35, h.damage, h.armorPierce, 0.06, 0.02, 5, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.78F, 1.38F + level.random.nextFloat() * 0.25F);
            }
            case DUAL_FLURRY_FINISHER -> {
                // GĐ 3 Thousand Cuts Flurry: Đâm kép 2 tay lao tới 0.4 block đẩy văng mục tiêu ra xa!
                applyForwardImpulse(level, player, fwd, 0.34, 0.0);
                Vec3 coneTip = player.position().add(fwd.scale(2.35)).add(0.0, 1.0, 0.0);
                AABB box = new AABB(player.position().add(0, 0.1, 0), coneTip).inflate(1.55, 1.1, 1.55);
                hitConeTargets(level, player, box, fwd, 3.6, 0.20, h.damage, Math.max(h.armorPierce, 0.25F), 0.92, 0.30, 6, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.15F, 1.12F);
                ModNetworking.sendShakeNearby(level, coneTip, 16.0, 0.48F, 4);
            }
            case DUAL_WALTZ_UPPERCUT -> {
                // Đòn B Low Sweeping Waltz: Bật lộn 360° chém móc ngược hất tung mục tiêu lên không trung!
                applyForwardImpulse(level, player, fwd, 0.16, player.onGround() ? 0.38 : 0.12);
                Vec3 center = player.position().add(fwd.scale(1.65)).add(0.0, 1.0, 0.0);
                AABB box = new AABB(player.position().add(0, -0.2, 0), center).inflate(1.75, 1.4, 1.75);
                hitConeTargets(level, player, box, fwd, 3.6, -0.10, h.damage, h.armorPierce, 0.16, 0.62, 6, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.02F, 1.28F);
            }
            case DUAL_AIR_2_WHEEL_TICK -> {
                // Aerial Blender Hit 2: Bánh xe 2 lưỡi xoay 360° chém liên tục 3 hit trên không!
                AABB box = player.getBoundingBox().inflate(2.7, 1.6, 2.7);
                hitConeTargets(level, player, box, fwd, 3.2, -1.0, h.damage, h.armorPierce, 0.10, 0.14, 5, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.80F, 1.34F);
            }
            case FUSED_LAUNCHER_ASCENT -> {
                // Crescent Moon Launcher: Đạp chân phóng xéo lên trời (motionY = 0.65) kéo theo kẻ địch bay lên cùng!
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(cur.x * 0.4 + fwd.x * 0.34, 0.65, cur.z * 0.4 + fwd.z * 0.34);
                player.hurtMarked = true;
                PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
                st.airComboStep = 0;
                st.lastAirSwingGameTime = level.getGameTime();
                Vec3 center = player.position().add(fwd.scale(2.1)).add(0.0, 1.2, 0.0);
                AABB box = new AABB(player.position().add(0, -0.3, 0), center).inflate(2.1, 1.8, 2.1);
                hitConeTargets(level, player, box, fwd, 4.4, -0.10, h.damage, Math.max(h.armorPierce, 0.20F), 0.22, 0.68, 6, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.15F, 0.92F);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 1.00F, 1.25F);
            }
            case FUSED_AIR_1_BACK_BLADE -> {
                // Aerial Twin Moon Hit 1 nhịp 2: Lưỡi sau chém quét ngược nối tiếp trên không!
                AABB box = player.getBoundingBox().inflate(4.2, 1.8, 4.2);
                hitConeTargets(level, player, box, fwd, 4.3, -0.25, h.damage, h.armorPierce, 0.14, 0.16, 6, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.94F, 0.96F);
            }
            case FUSED_AIR_2_SOMERSAULT_TICK -> {
                // Aerial Twin Moon Hit 2 nhịp 2: Vòng tròn thẳng đứng bổ dọc trên không!
                Vec3 center = player.position().add(fwd.scale(2.0)).add(0.0, 0.8, 0.0);
                AABB box = new AABB(player.position().add(0, -0.8, 0), center).inflate(2.2, 2.2, 2.2);
                hitConeTargets(level, player, box, fwd, 4.3, -0.15, h.damage, Math.max(h.armorPierce, 0.20F), 0.16, 0.12, 6, true);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.05F, 0.82F);
            }
        }
    }

    private static boolean hitConeTargets(ServerLevel level, ServerPlayer player, AABB box, Vec3 fwd,
                                          double maxRange, double minDot, float damage, float armorPierce,
                                          double pushH, double pushY, int maxTargets, boolean resetIframes) {
        boolean anyHit = false;
        Set<UUID> seen = new HashSet<>();
        OVERRIDE_ARMOR_PIERCE.set(armorPierce);
        try {
            int count = 0;
            for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                if (count >= maxTargets) break;
                LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(cand);
                if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                if (!seen.add(real.getUUID())) continue;
                Vec3 to = real.position().subtract(player.position());
                double hDist = Math.sqrt(to.horizontalDistanceSqr());
                if (hDist > maxRange) continue;
                if (hDist > 0.35 && new Vec3(to.x, 0.0, to.z).normalize().dot(fwd) < minDot) continue;
                if (resetIframes) {
                    real.invulnerableTime = 0;
                    real.hurtTime = 0;
                }
                if (cand.hurt(player.damageSources().playerAttack(player), damage)) {
                    anyHit = true;
                    count++;
                    if (pushH > 0.0 || pushY > 0.0) {
                        real.push(fwd.x * pushH, pushY, fwd.z * pushH);
                        real.hurtMarked = true;
                    }
                    Vec3 hp = real.getBoundingBox().getCenter();
                    level.sendParticles(ParticleTypes.CRIT, hp.x, hp.y, hp.z, 6, 0.25, 0.25, 0.25, 0.12);
                }
            }
        } finally {
            OVERRIDE_ARMOR_PIERCE.remove();
        }
        return anyHit;
    }

    // ==================== TUYỆT KỸ HỢP THỂ: NGUYỆT LUÂN XOÁY BÃO (CRESCENT VORTEX — 1.60s / 32 TICKS) ====================

    public static boolean tryCastCrescentVortex(ServerPlayer player, ItemStack stack) {
        if (!TogetsuItem.isFused(stack) || ACTIVE_VORTEX.containsKey(player.getUUID())) {
            return false;
        }
        if (!player.getOffhandItem().isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.abyssalrpg.togetsu.need_empty_offhand").withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        int rem = TogetsuItem.getVortexCooldownRemainingTicks(stack, now);
        if (rem > 0) {
            String remStr = String.format(Locale.ROOT, "%.1f", Math.max(0.1F, rem / 20.0F));
            player.displayClientMessage(
                    Component.translatable("message.abyssalrpg.togetsu.skill_cooldown", remStr).withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(6, player, EquipmentSlot.MAINHAND);
        }
        TogetsuItem.setVortexCooldownUntil(stack, now + VORTEX_DURATION_TICKS + VORTEX_COOLDOWN_TICKS);
        player.getCooldowns().addCooldown(ModItems.TOGETSU, VORTEX_DURATION_TICKS + VORTEX_COOLDOWN_TICKS);

        float baseDmg = (float) Math.max(TogetsuItem.FUSED_DAMAGE, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        int pierceLv = ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE);
        float armorPierce = Mth.clamp(0.30F + resolveEnchantArmorPierce(pierceLv), 0.30F, 0.75F);

        ActiveCrescentVortex vortex = new ActiveCrescentVortex(player, level, baseDmg, armorPierce);
        ACTIVE_VORTEX.put(player.getUUID(), vortex);

        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.05F, 1.32F);
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.95F, 1.18F);
        broadcastSync(level, player, TogetsuMoveType.CRESCENT_VORTEX, true,
                TogetsuSyncPayload.VFX_NONE, player.position().add(0.0, 1.0, 0.0), 1.0F);
        return true;
    }

    private static boolean tickCrescentVortex(ActiveCrescentVortex v) {
        ServerPlayer player = v.player;
        ServerLevel level = v.level;
        if (!player.isAlive() || player.isRemoved() || !isHoldingTogetsu(player)
                || !TogetsuItem.isFused(player.getMainHandItem())) {
            return false;
        }
        v.tick++;
        player.fallDistance = 0.0F;

        // --- GIAI ĐOẠN 1 (ticks 1..10 | 0.00s – 0.50s): TẠO LÁ CHẮN CÁNH QUẠT (DEFLECT SPIN) ---
        if (v.tick <= 10) {
            Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            v.dashYawDeg = player.getYRot();
            v.dashDir = look;

            // Giữ trọng tâm vững khi xoay khiên cánh quạt
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 4, 2, false, false, false));

            // Phản ngược toàn bộ mũi tên / cầu lửa / đạn phép của kẻ địch bay vào đĩa cánh quạt phía trước!
            Vec3 shieldCenter = player.position().add(look.scale(1.25)).add(0.0, 1.05, 0.0);
            AABB reflectBox = new AABB(shieldCenter.x - 2.3, shieldCenter.y - 1.6, shieldCenter.z - 2.3,
                    shieldCenter.x + 2.3, shieldCenter.y + 1.6, shieldCenter.z + 2.3);
            for (Projectile proj : level.getEntitiesOfClass(Projectile.class, reflectBox,
                    p -> p.isAlive() && p.getOwner() != player)) {
                Vec3 rel = proj.position().subtract(player.position());
                Vec3 relH = new Vec3(rel.x, 0.0, rel.z);
                if (relH.lengthSqr() > 1e-4 && relH.normalize().dot(look) < -0.10) {
                    continue;
                }
                double speed = Math.max(1.45, proj.getDeltaMovement().length() * 1.55);
                Vec3 aim = Vec3.directionFromRotation(Mth.clamp(player.getXRot(), -35.0F, 35.0F), player.getYRot()).normalize();
                proj.setOwner(player);
                proj.setDeltaMovement(aim.scale(speed));
                proj.hurtMarked = true;
                level.playSound(null, proj.getX(), proj.getY(), proj.getZ(),
                        SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.55F);
                level.playSound(null, proj.getX(), proj.getY(), proj.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.90F, 1.75F);
                broadcastSync(level, player, TogetsuMoveType.CRESCENT_VORTEX, true,
                        TogetsuSyncPayload.VFX_VORTEX_DEFLECT_SPARK, proj.position(), 1.0F);
            }

            // Nghiền nhẹ kẻ địch áp sát trực tiếp đĩa cánh quạt phía trước mỗi 3 ticks
            if (v.tick == 3 || v.tick == 6 || v.tick == 9) {
                level.playSound(null, shieldCenter.x, shieldCenter.y, shieldCenter.z,
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.72F, 1.48F);
                hitConeTargets(level, player, reflectBox, look, 2.7, 0.20, v.baseDamage * 0.32F, v.armorPierce, 0.25, 0.06, 5, true);
            }
            return true;
        }

        // --- GIAI ĐOẠN 2 (ticks 11..18 | 0.50s – 0.90s): BỨT TỐC LỐC XOÁY (VORTEX DASH — 3.5 BLOCKS) ---
        if (v.tick <= 18) {
            if (v.tick == 11) {
                v.dashYawDeg = player.getYRot();
                v.dashDir = Vec3.directionFromRotation(0.0F, v.dashYawDeg).normalize();
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.15F, 1.05F);
                ModNetworking.sendShakeNearby(level, player.position(), 18.0, 0.38F, 6);
                broadcastSync(level, player, TogetsuMoveType.CRESCENT_VORTEX, true,
                        TogetsuSyncPayload.VFX_VORTEX_DASH_DRILL, player.position().add(0.0, 1.0, 0.0), 3.5F, v.dashYawDeg);
            }

            // Lướt an toàn từng bước ~0.44 block/tick (8 ticks = 3.52 blocks), dừng gọn trước tường rắn, XUYÊN QUA mọi mob!
            double stepDist = 3.5 / 8.0;
            Vec3 from = player.position();
            Vec3 target = from.add(v.dashDir.scale(stepDist));
            HitResult wall = level.clip(new ClipContext(
                    from.add(0.0, 0.9, 0.0), target.add(0.0, 0.9, 0.0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (wall.getType() != HitResult.Type.BLOCK) {
                player.setDeltaMovement(v.dashDir.x * 0.56, 0.02, v.dashDir.z * 0.56);
                player.hurtMarked = true;
            } else {
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
            }

            // Nghiền toàn bộ kẻ địch dọc đường mũi khoan năng lượng (4 nhịp ở ticks 12, 14, 16, 18)
            if ((v.tick & 1) == 0) {
                AABB drillBox = player.getBoundingBox().inflate(2.25, 1.15, 2.25);
                OVERRIDE_ARMOR_PIERCE.set(v.armorPierce);
                try {
                    Set<UUID> seen = new HashSet<>();
                    for (Entity cand : level.getEntities(player, drillBox, e -> e.isAlive() && e.isPickable() && e != player)) {
                        LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(cand);
                        if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                        if (!seen.add(real.getUUID())) continue;
                        real.invulnerableTime = 0;
                        real.hurtTime = 0;
                        if (cand.hurt(player.damageSources().playerAttack(player), v.baseDamage * 0.52F)) {
                            v.piercedAnyEnemy = true;
                            Vec3 hp = real.getBoundingBox().getCenter();
                            level.sendParticles(ParticleTypes.CRIT, hp.x, hp.y, hp.z, 6, 0.25, 0.25, 0.25, 0.14);
                        }
                    }
                } finally {
                    OVERRIDE_ARMOR_PIERCE.remove();
                }
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.82F, 1.32F);
            }
            return true;
        }

        // --- GIAI ĐOẠN 3 (ticks 19..28 | 0.90s – 1.40s): BỘC PHÁT TRĂNG KHUYẾT KÉP (TWIN MOON CROSS SLASH) ---
        if (v.tick == 19) {
            // Phanh gấp ngay sau lưng mục tiêu!
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
        }
        if (v.tick == 21 || v.tick == 24) {
            boolean secondWave = (v.tick == 24);
            // Xoay 180° bắn ngược về phía mục tiêu vừa lướt xuyên qua!
            Vec3 reverseDir = v.dashDir.scale(-1.0).normalize();
            float reverseYaw = Mth.wrapDegrees(v.dashYawDeg + 180.0F);
            Vec3 origin = player.position().add(0.0, player.getBbHeight() * 0.62, 0.0);
            double waveRange = 13.0;
            Vec3 end = origin.add(reverseDir.scale(waveRange));
            HitResult blockHit = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double actualDist = (blockHit.getType() == HitResult.Type.BLOCK)
                    ? Math.max(2.5, blockHit.getLocation().distanceTo(origin))
                    : waveRange;
            Vec3 actualEnd = origin.add(reverseDir.scale(actualDist));

            AABB box = new AABB(origin, actualEnd).inflate(2.5, 1.7, 2.5);
            Set<UUID> seen = new LinkedHashSet<>();
            final float finalWaveDmg = v.baseDamage * (secondWave ? 1.55F : 1.35F) * 1.50F; // 100% Crit!
            OVERRIDE_ARMOR_PIERCE.set(0.60F); // Xuyên 60% giáp/BossDefense!
            try {
                for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                    if (distanceToSegmentSqr(cand.getBoundingBox().getCenter(), origin, actualEnd) > 2.4 * 2.4) {
                        continue;
                    }
                    LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(cand);
                    if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                    if (!seen.add(real.getUUID())) continue;
                    real.invulnerableTime = 0;
                    real.hurtTime = 0;
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            cand.hurt(player.damageSources().playerAttack(player), finalWaveDmg));
                    real.push(reverseDir.x * (secondWave ? 0.72 : 0.30), secondWave ? 0.38 : 0.16, reverseDir.z * (secondWave ? 0.72 : 0.30));
                    real.hurtMarked = true;
                    Vec3 hp = real.getBoundingBox().getCenter();
                    level.sendParticles(ParticleTypes.CRIT, hp.x, hp.y, hp.z, 12, 0.35, 0.35, 0.35, 0.20);
                }
            } finally {
                OVERRIDE_ARMOR_PIERCE.remove();
            }

            level.playSound(null, origin.x, origin.y, origin.z,
                    ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.20F, secondWave ? 0.76F : 0.96F);
            level.playSound(null, origin.x, origin.y, origin.z,
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.05F, secondWave ? 0.85F : 1.05F);
            ModNetworking.sendShakeNearby(level, origin, 24.0, secondWave ? 0.85F : 0.50F, secondWave ? 8 : 5);
            if (!secondWave) {
                // Phát VFX cặp kiếm khí Trăng Khuyết giao nhau hình chữ X lao ngược về phía địch!
                broadcastSync(level, player, TogetsuMoveType.CRESCENT_VORTEX, true,
                        TogetsuSyncPayload.VFX_VORTEX_CROSS_WAVES, origin, (float) actualDist, reverseYaw);
            }
        }

        // --- GIAI ĐOẠN 4 (ticks 29..32 | 1.40s – 1.60s): KẾT THÚC ĐẶT ĐẠI ĐAO CHÉO SAU VAI ---
        return v.tick < VORTEX_DURATION_TICKS;
    }

    private static double distanceToSegmentSqr(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSqr = ab.lengthSqr();
        if (lenSqr < 1e-6) return p.distanceToSqr(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / lenSqr, 0.0, 1.0);
        return p.distanceToSqr(a.add(ab.scale(t)));
    }

    // ==================== GÓI TIN C2S & ĐỔI DẠNG HỢP THỂ (100 NGUYỆN LỰC · 15 GIÂY) ====================

    public static void handleActionPacket(ServerPlayer player, TogetsuActionC2SPayload payload) {
        if (!player.isAlive() || player.isSpectator() || !isHoldingTogetsu(player)) {
            return;
        }
        switch (payload.action()) {
            case TogetsuActionC2SPayload.ACTION_TOGGLE_FUSE -> handleToggleFuse(player);
            case TogetsuActionC2SPayload.ACTION_ATTACK -> handleAttackPacket(player, payload.targetEntityId());
            case TogetsuActionC2SPayload.ACTION_CAST_VORTEX -> {
                ItemStack stack = player.getMainHandItem();
                if (TogetsuItem.isFused(stack)) {
                    tryCastCrescentVortex(player, stack);
                } else {
                    player.displayClientMessage(
                            Component.translatable("message.abyssalrpg.togetsu.need_fused_for_vortex").withStyle(ChatFormatting.YELLOW),
                            true);
                }
            }
            case TogetsuActionC2SPayload.ACTION_GUARD_STRAFE -> {
                PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
                st.guardStrafeSign = Integer.compare(payload.targetEntityId(), 0);
            }
            case TogetsuActionC2SPayload.ACTION_HOLD_HEAVY -> handleHoldHeavyPacket(player);
            default -> {}
        }
    }

    public static void handleColorPacket(ServerPlayer player, TogetsuColorC2SPayload payload) {
        if (!player.isAlive() || player.isSpectator() || !isHoldingTogetsu(player)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        TogetsuGlowStyle targetStyle;
        int pri;
        int sec;
        if (payload.cycleNext()) {
            targetStyle = TogetsuItem.getGlowStyle(stack).nextPreset();
            pri = targetStyle.defaultPrimaryRgb;
            sec = targetStyle.defaultSecondaryRgb;
        } else {
            targetStyle = TogetsuGlowStyle.byId(payload.styleId());
            pri = payload.primaryRgb() & 0xFFFFFF;
            sec = payload.secondaryRgb() & 0xFFFFFF;
        }
        TogetsuItem.setGlowColor(stack, targetStyle, pri, sec);

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.35F);

        int showPri = targetStyle.resolvePrimaryRgb(pri, 0.0F);
        int showSec = targetStyle.resolveSecondaryRgb(sec, 0.0F);
        player.displayClientMessage(
                Component.translatable("message.abyssalrpg.togetsu.color_changed",
                        Component.literal("◆").withStyle(s -> s.withColor(showPri)),
                        Component.literal("◆").withStyle(s -> s.withColor(showSec)),
                        Component.translatable(targetStyle.translationKey()).withStyle(s -> s.withColor(showPri).withBold(true)))
                        .withStyle(ChatFormatting.WHITE),
                true);
    }

    public static void handleToggleFuse(ServerPlayer player) {
        if (ACTIVE_VORTEX.containsKey(player.getUUID())) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.TOGETSU)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
        if (now - st.lastTransformGameTime < TRANSFORM_GUARD_TICKS) {
            return;
        }
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        if (!TogetsuItem.isFused(stack)) {
            tryActivateFusion(player, stack, st, now);
        } else {
            st.lastTransformGameTime = now;
            endFusionState(player, stack, st);
        }
    }

    private static boolean tryActivateFusion(ServerPlayer player, ItemStack stack, PlayerTogetsuState st, long now) {
        if (!player.getOffhandItem().isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.abyssalrpg.togetsu.need_empty_offhand").withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        ServerLevel level = player.serverLevel();
        st.nextComboStep = 0;
        st.lastTransformGameTime = now;
        TogetsuItem.setFusionState(stack, true);
        applyFormBuff(player, true);

        int remVortex = TogetsuItem.getVortexCooldownRemainingTicks(stack, now);
        if (remVortex > 0) {
            player.getCooldowns().addCooldown(ModItems.TOGETSU, remVortex);
        } else {
            player.getCooldowns().removeCooldown(ModItems.TOGETSU);
        }

        // Tiếng “cạch” kim loại kết nối chuôi kiếm + tia sáng hợp thể Song Nguyệt!
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.85F, 1.72F);
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.05F, 1.10F);
        ModNetworking.sendShakeNearby(level, player.position(), 16.0, 0.35F, 5);
        broadcastSync(level, player, TogetsuMoveType.FUSE_TRANSFORM, true,
                TogetsuSyncPayload.VFX_FUSE_BURST, player.position().add(0.0, 1.05, 0.0), 1.0F);
        player.displayClientMessage(
                Component.translatable("message.abyssalrpg.togetsu.fused_activated").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                true);
        return true;
    }

    private static void endFusionState(ServerPlayer player, ItemStack stack, PlayerTogetsuState st) {
        ServerLevel level = player.serverLevel();
        st.nextComboStep = 0;
        TogetsuItem.setFusionState(stack, false);
        applyFormBuff(player, false);
        player.getCooldowns().removeCooldown(ModItems.TOGETSU);

        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.85F, 1.32F);
        broadcastSync(level, player, TogetsuMoveType.UNFUSE_SPLIT, false,
                TogetsuSyncPayload.VFX_UNFUSE_BURST, player.position().add(0.0, 1.0, 0.0), 1.0F);
        player.displayClientMessage(
                Component.translatable("message.abyssalrpg.togetsu.unfused").withStyle(ChatFormatting.WHITE),
                true);
    }

    /**
     * Cấp buff theo từng dạng cầm Togetsu:
     * - **Dạng Hợp Thể (`fused = true`)**: Sức Mạnh II (`Strength II`), gỡ Tốc Độ II ngắn của dạng tách.
     * - **Dạng Tách Rời (`fused = false`)**: Tốc Độ II (`Speed II`), gỡ Sức Mạnh II ngắn của dạng hợp thể.
     */
    private static void applyFormBuff(ServerPlayer player, boolean fused) {
        if (fused) {
            MobEffectInstance spd = player.getEffect(MobEffects.MOVEMENT_SPEED);
            if (spd != null && spd.getAmplifier() == 1 && spd.getDuration() <= 45) {
                player.removeEffect(MobEffects.MOVEMENT_SPEED);
            }
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 1, false, false, true));
        } else {
            MobEffectInstance str = player.getEffect(MobEffects.DAMAGE_BOOST);
            if (str != null && str.getAmplifier() == 1 && str.getDuration() <= 45) {
                player.removeEffect(MobEffects.DAMAGE_BOOST);
            }
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, false, false, true));
        }
    }

    private static boolean isActionLocked(UUID id) {
        return ACTIVE_VORTEX.containsKey(id)
                || ACTIVE_DIVES.containsKey(id)
                || ACTIVE_BUZZSAWS.containsKey(id)
                || ACTIVE_BOOMERANGS.containsKey(id);
    }

    /**
     * Chọn đòn tiếp theo dựa trên 4 nhánh trigger (Air -> Shift -> Delay sau Hit 1/2 -> Chuỗi đánh thường).
     */
    private static TogetsuMoveType resolveNextMove(Player player, PlayerTogetsuState st, boolean fused, long now) {
        boolean airborne = !player.onGround() && !player.isInWater() && !player.isFallFlying();
        if (airborne) {
            int airIdx = Math.floorMod(st.airComboStep, 3);
            if (!fused) {
                return switch (airIdx) {
                    case 0 -> TogetsuMoveType.DUAL_AIR_1;
                    case 1 -> TogetsuMoveType.DUAL_AIR_2;
                    default -> TogetsuMoveType.DUAL_AIR_3;
                };
            } else {
                return switch (airIdx) {
                    case 0 -> TogetsuMoveType.FUSED_AIR_1;
                    case 1 -> TogetsuMoveType.FUSED_AIR_2;
                    default -> TogetsuMoveType.FUSED_AIR_3;
                };
            }
        }
        if (player.isShiftKeyDown()) {
            return fused ? TogetsuMoveType.FUSED_LAUNCHER : TogetsuMoveType.DUAL_BACKSTAB;
        }
        long elapsed = now - st.lastSwingGameTime;
        if (!fused && (st.lastMove == TogetsuMoveType.DUAL_1 || st.lastMove == TogetsuMoveType.DUAL_2)
                && elapsed >= 9L && elapsed <= 30L) {
            return TogetsuMoveType.DUAL_WALTZ;
        }
        if (fused && (st.lastMove == TogetsuMoveType.FUSED_1 || st.lastMove == TogetsuMoveType.FUSED_2)
                && elapsed >= 12L && elapsed <= 34L) {
            return TogetsuMoveType.FUSED_BOOMERANG;
        }
        if (elapsed > COMBO_RESET_TICKS) {
            st.nextComboStep = 0;
        }
        return fused ? TogetsuMoveType.fusedByStep(st.nextComboStep) : TogetsuMoveType.dualByStep(st.nextComboStep);
    }

    private static void advanceComboCounters(PlayerTogetsuState st, TogetsuMoveType executed, boolean fused, long now) {
        st.lastSwingGameTime = now;
        st.lastMove = executed;
        if (executed == TogetsuMoveType.DUAL_AIR_1 || executed == TogetsuMoveType.FUSED_AIR_1) {
            st.airComboStep = 1;
            st.lastAirSwingGameTime = now;
            st.nextComboStep = 0;
        } else if (executed == TogetsuMoveType.DUAL_AIR_2 || executed == TogetsuMoveType.FUSED_AIR_2) {
            st.airComboStep = 2;
            st.lastAirSwingGameTime = now;
            st.nextComboStep = 0;
        } else if (executed == TogetsuMoveType.DUAL_AIR_3 || executed == TogetsuMoveType.FUSED_AIR_3) {
            st.airComboStep = 0;
            st.lastAirSwingGameTime = now;
            st.nextComboStep = 0;
        } else if (executed.isDualComboMove() || (executed.id >= TogetsuMoveType.FUSED_1.id && executed.id <= TogetsuMoveType.FUSED_4.id)) {
            int baseIdx = fused ? (executed.id - TogetsuMoveType.FUSED_1.id) : (executed.id - TogetsuMoveType.DUAL_1.id);
            st.nextComboStep = (baseIdx + 1) % (fused ? TogetsuMoveType.FUSED_COMBO_COUNT : TogetsuMoveType.DUAL_COMBO_COUNT);
        } else {
            st.nextComboStep = 0;
        }
    }

    private static void handleHoldHeavyPacket(ServerPlayer player) {
        if (isActionLocked(player.getUUID()) || player.isUsingItem() || !player.onGround()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.TOGETSU) || !player.getOffhandItem().isEmpty()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        boolean fused = TogetsuItem.isFused(stack);
        PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
        boolean validFollowup = fused
                ? (st.lastMove == TogetsuMoveType.FUSED_1 || st.lastMove == TogetsuMoveType.FUSED_2)
                : (st.lastMove == TogetsuMoveType.DUAL_1 || st.lastMove == TogetsuMoveType.DUAL_2);
        if (!validFollowup || (now - st.lastSwingGameTime) > 32L) {
            return;
        }

        TogetsuMoveType move = fused ? TogetsuMoveType.FUSED_BUZZSAW : TogetsuMoveType.DUAL_FLURRY;
        advanceComboCounters(st, move, fused, now);
        player.resetAttackStrengthTicker();
        player.swing(InteractionHand.MAIN_HAND, true);

        float baseDmg = (float) Math.max(fused ? TogetsuItem.FUSED_DAMAGE : TogetsuItem.DUAL_DAMAGE,
                player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        int pierceLv = ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE);
        float armorPierce = resolveEnchantArmorPierce(pierceLv);

        Vec3 vfxPos = player.position().add(0.0, 1.0, 0.0);
        byte vfxKind = applyMoveSpecials(level, player, move, null, baseDmg, baseDmg, armorPierce,
                TogetsuSyncPayload.VFX_NONE, vfxPos);
        broadcastSync(level, player, move, fused, vfxKind, vfxPos, 1.0F);
    }

    // ==================== ĐÁNH THƯỜNG & COMBO MỞ RỘNG ====================

    @Nullable
    public static ActiveHitContext beginPlayerAttack(Player player, Entity rawTarget) {
        if (player.level().isClientSide || !isHoldingTogetsu(player) || isActionLocked(player.getUUID())
                || player.isUsingItem()) {
            return null;
        }
        ItemStack stack = player.getMainHandItem();
        boolean fused = TogetsuItem.isFused(stack);
        LivingEntity realTarget = DualBladeCombatHandler.resolveRealLivingTarget(rawTarget);
        float strength = player.getAttackStrengthScale(0.5F);
        boolean directFullHit = strength >= 0.70F;

        PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
        long now = player.level().getGameTime();
        TogetsuMoveType moveType = resolveNextMove(player, st, fused, now);
        int step = st.nextComboStep;

        int critLv = ModEnchantments.getLevel(player.level(), stack, ModEnchantments.CRITICAL_STRIKE);
        int pierceLv = ModEnchantments.getLevel(player.level(), stack, ModEnchantments.ARMOR_PIERCE);
        boolean vanillaFallCrit = player.fallDistance > 0.0F && !player.onGround() && !player.onClimbable() && !player.isInWater();
        boolean forceCrit = (moveType == TogetsuMoveType.DUAL_BACKSTAB);
        boolean enchantCritTriggered = directFullHit && realTarget != null && !vanillaFallCrit
                && (forceCrit || (critLv > 0 && player.level().random.nextFloat() < (critLv * 0.05F)));
        float armorPierce = forceCrit ? Math.max(0.40F, resolveEnchantArmorPierce(pierceLv)) : resolveEnchantArmorPierce(pierceLv);

        ActiveHitContext ctx = new ActiveHitContext(
                player, rawTarget, realTarget, stack, fused, moveType, step,
                directFullHit, enchantCritTriggered, armorPierce
        );
        ACTIVE_HIT.set(ctx);
        return ctx;
    }

    public static float modifyAttackDamage(float originalAmount) {
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx == null) {
            return originalAmount;
        }
        ctx.attackExecuted = true;
        float mult = switch (ctx.moveType) {
            case DUAL_1 -> 1.00F;
            case DUAL_2 -> 1.05F;
            case DUAL_3 -> 1.10F;
            case DUAL_4 -> 0.68F; // + 0.72x ở nhát đâm thứ 2 sau 3 ticks = 1.40x tổng!
            case DUAL_5 -> 1.65F; // X-Scissor Finisher!
            case DUAL_WALTZ -> 0.85F; // + 1.05x đòn Bật xoay lộn hất tung!
            case DUAL_BACKSTAB -> 1.18F; // + 1.5x guaranteed Crit = ~1.77x xuyên 40% DEF!
            case DUAL_AIR_1 -> 0.95F;
            case DUAL_AIR_2 -> 0.55F; // + 2 nhát con quay nữa = 3 hit trên không!
            case DUAL_AIR_3 -> 0.50F; // Sát thương chính ở cú cắm đất AoE!
            case FUSED_1 -> 1.00F;
            case FUSED_2 -> 1.12F;
            case FUSED_3 -> 0.52F; // + 3 nhát Propeller nữa = 2.08x tổng!
            case FUSED_4 -> 0.75F; // + cú đập Crescent Slam 1.55x khi tiếp đất!
            case FUSED_BOOMERANG -> 0.40F; // Sát thương chính ở đường bay 7b & cú chém bắt 360°!
            case FUSED_LAUNCHER -> 0.55F; // + cú hất tung trời!
            case FUSED_AIR_1 -> 0.78F; // + lưỡi sau 0.78x = 2 hit!
            case FUSED_AIR_2 -> 0.85F; // + nhịp lộn dọc 0.95x!
            case FUSED_AIR_3 -> 0.50F; // Sát thương chính ở sóng trăng 3.5b khi chạm đất!
            default -> 1.00F;
        };
        if (ctx.enchantCritTriggered) {
            mult *= 1.50F;
        }
        float modified = originalAmount * mult;
        ctx.finalRawDamage = modified;
        return modified;
    }

    public static void onLivingHurtReturn(LivingEntity victim, DamageSource source, boolean hurtSucceeded) {
        if (!hurtSucceeded || victim.level().isClientSide) {
            return;
        }
        ActiveHitContext ctx = ACTIVE_HIT.get();
        if (ctx == null || ctx.realTarget != victim || source.getEntity() != ctx.player) {
            return;
        }
        ctx.hitLanded = true;
        if (ctx.directFullHit) {
            int resTicks = ctx.fused ? 5 : 4;
            victim.invulnerableTime = 10 + resTicks;
            victim.hurtTime = Math.min(victim.hurtTime, resTicks);
        }
    }

    public static void finishPlayerAttack(@Nullable ActiveHitContext ctx) {
        if (ctx == null) {
            return;
        }
        ACTIVE_HIT.remove();
        if (!ctx.attackExecuted && !ctx.hitLanded) {
            return;
        }
        Player player = ctx.player;
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        long now = level.getGameTime();
        PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
        advanceComboCounters(st, ctx.moveType, ctx.fused, now);

        byte vfxKind = TogetsuSyncPayload.VFX_NONE;
        Vec3 vfxPos = (ctx.hitLanded && ctx.rawTarget != null)
                ? ctx.rawTarget.getBoundingBox().getCenter()
                : player.position().add(0.0, 1.0, 0.0);

        if (ctx.hitLanded && ctx.directFullHit && ctx.enchantCritTriggered) {
            level.sendParticles(ParticleTypes.CRIT, vfxPos.x, vfxPos.y, vfxPos.z, 10, 0.30, 0.30, 0.30, 0.16);
            level.playSound(null, vfxPos.x, vfxPos.y, vfxPos.z,
                    ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 0.85F, ctx.fused ? 0.90F : 1.15F);
        }

        // Hiệu ứng & cơ chế đặc thù cho từng đòn đánh trong 5-hit Dual & 4-hit Twin Moon!
        if (player instanceof ServerPlayer sp && ctx.directFullHit) {
            float baseDmg = (float) Math.max(ctx.fused ? TogetsuItem.FUSED_DAMAGE : TogetsuItem.DUAL_DAMAGE,
                    player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            vfxKind = applyMoveSpecials(level, sp, ctx.moveType, ctx.realTarget,
                    Math.max(ctx.finalRawDamage, baseDmg), baseDmg, ctx.armorPierce, vfxKind, vfxPos);
        }

        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                ctx.fused ? ModSounds.DUAL_BLADE_CROSS_SLASH : ModSounds.DUAL_BLADE_SLASH,
                SoundSource.PLAYERS, ctx.fused ? 0.96F : 0.82F, ctx.fused ? 0.84F : 1.18F);
        broadcastSync(level, player, ctx.moveType, ctx.fused, vfxKind, vfxPos, 1.0F);
    }

    private static byte applyMoveSpecials(ServerLevel level, ServerPlayer player, TogetsuMoveType move,
                                          @Nullable LivingEntity primary, float hitDmg, float baseDmg,
                                          float armorPierce, byte curVfx, Vec3 vfxPos) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        switch (move) {
            case DUAL_1 -> {
                // Lướt nhẹ tới trước ~0.3 block
                applyForwardImpulse(level, player, fwd, 0.24, 0.0);
            }
            case DUAL_2 -> {
                if (primary != null) {
                    primary.push(0.0, 0.16, 0.0);
                    primary.hurtMarked = true;
                }
            }
            case DUAL_3 -> {
                // Xoay 360° chém kép: quét toàn bộ kẻ địch xung quanh trong bán kính 3.2 block!
                AABB box = player.getBoundingBox().inflate(3.3, 1.2, 3.3);
                cleaveAround(level, player, primary, box, 3.25, -1.0, fwd, hitDmg * 0.78F, armorPierce, 0.15, 0.10, 6);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.85F, 1.38F);
            }
            case DUAL_4 -> {
                // Đâm liên hoàn 2 nhịp: hẹn nhát đâm tay trái thứ 2 sau 3 ticks (0.15s)!
                SCHEDULED_HITS.add(new ScheduledMultiHit(
                        player, level, ScheduledMultiHit.Kind.DUAL_4_SECOND_THRUST, baseDmg * 0.72F, armorPierce, 3));
            }
            case DUAL_5 -> {
                // Bật nhảy chém chữ X dứt điểm: nhảy nhẹ + hất văng mạnh + AoE phía trước + tia lửa bạc!
                applyForwardImpulse(level, player, fwd, 0.22, player.onGround() ? 0.28 : 0.0);
                if (primary != null) {
                    primary.push(fwd.x * 0.85, 0.40, fwd.z * 0.85);
                    primary.hurtMarked = true;
                }
                AABB box = player.getBoundingBox().inflate(3.6, 1.6, 3.6);
                cleaveAround(level, player, primary, box, 3.6, 0.10, fwd, hitDmg * 0.75F, armorPierce, 0.72, 0.34, 6);
                level.playSound(null, vfxPos.x, vfxPos.y, vfxPos.z,
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.12F, 1.08F);
                ModNetworking.sendShakeNearby(level, vfxPos, 18.0, 0.52F, 5);
                return TogetsuSyncPayload.VFX_X_SCISSOR_FINISHER;
            }
            case FUSED_1 -> {
                AABB box = player.getBoundingBox().inflate(4.7, 1.5, 4.7);
                cleaveAround(level, player, primary, box, 4.65, -0.08, fwd, hitDmg * 0.72F, armorPierce, 0.26, 0.08, 6);
            }
            case FUSED_2 -> {
                if (primary != null) {
                    primary.push(0.0, 0.22, 0.0);
                    primary.hurtMarked = true;
                }
                AABB box = player.getBoundingBox().inflate(4.7, 1.6, 4.7);
                cleaveAround(level, player, primary, box, 4.65, -0.05, fwd, hitDmg * 0.72F, armorPierce, 0.20, 0.22, 6);
            }
            case FUSED_3 -> {
                // Xoay cánh quạt tiến tới: lao tới 0.8 block + hẹn 3 nhát cưa liên tiếp (ticks +2, +4, +6) = 4 hit!
                applyForwardImpulse(level, player, fwd, 0.56, 0.0);
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.FUSED_3_PROPELLER_TICK, baseDmg * 0.50F, armorPierce, 2));
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.FUSED_3_PROPELLER_TICK, baseDmg * 0.50F, armorPierce, 4));
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.FUSED_3_PROPELLER_TICK, baseDmg * 0.52F, armorPierce, 6));
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 0.90F, 1.38F);
            }
            case FUSED_4 -> {
                // Nhảy lộn vòng bổ trăng khuyết: bật nhảy + hẹn sóng ánh sáng trăng khuyết hất tung sau 7 ticks (0.35s)!
                applyForwardImpulse(level, player, fwd, 0.34, player.onGround() ? 0.42 : 0.12);
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.FUSED_4_CRESCENT_SLAM, baseDmg * 1.55F, Math.max(armorPierce, 0.25F), 7));
            }
            // === PHẦN I MỞ RỘNG (DUAL BLADES) ===
            case DUAL_FLURRY -> {
                // Thousand Cuts Flurry (0.85s): 6 nhịp đâm siêu tốc ở ticks 3, 5, 7, 9, 11, 13 + đâm kép kết thúc ở tick 14!
                for (int t = 3; t <= 13; t += 2) {
                    SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.DUAL_FLURRY_TICK, baseDmg * 0.36F, armorPierce, t));
                }
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.DUAL_FLURRY_FINISHER, baseDmg * 1.25F, Math.max(armorPierce, 0.25F), 14));
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.95F, 1.48F);
                return TogetsuSyncPayload.VFX_FLURRY_CONES;
            }
            case DUAL_WALTZ -> {
                // Low Sweeping Waltz (0.58s): Đòn A trượt sát đất 1.5 blocks chém chân + Đòn B bật xoay 360° hất tung sau 6 ticks!
                applyForwardImpulse(level, player, fwd, 0.85, 0.0);
                AABB lowBox = player.getBoundingBox().inflate(3.3, 1.1, 3.3);
                cleaveAround(level, player, primary, lowBox, 3.3, 0.0, fwd, baseDmg * 0.85F, armorPierce, 0.15, 0.10, 6);
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.DUAL_WALTZ_UPPERCUT, baseDmg * 1.05F, armorPierce, 6));
                level.playSound(null, player.getX(), player.getY() + 0.5, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.95F, 1.32F);
                return TogetsuSyncPayload.VFX_WALTZ_SLIDE;
            }
            case DUAL_BACKSTAB -> {
                // Step & Backstab (Shift + Đánh): Lướt xuyên ra sau lưng mục tiêu (tối đa 4.5b) và đâm chí mạng xuyên 40% DEF!
                LivingEntity victim = primary;
                if (victim == null) {
                    Vec3 end = player.getEyePosition().add(fwd.scale(4.6));
                    AABB search = new AABB(player.position(), end).inflate(1.6, 1.4, 1.6);
                    double bestD = 4.6 * 4.6;
                    for (Entity e : level.getEntities(player, search, cand -> cand.isAlive() && cand.isPickable() && cand != player)) {
                        LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(e);
                        if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                        double d = real.distanceToSqr(player);
                        if (d < bestD) {
                            bestD = d;
                            victim = real;
                        }
                    }
                }
                if (victim != null) {
                    Vec3 enemyLook = Vec3.directionFromRotation(0.0F, victim.getYRot()).normalize();
                    Vec3 behind = victim.position().subtract(enemyLook.scale(1.35));
                    HitResult wall = level.clip(new ClipContext(
                            victim.position().add(0, 0.7, 0), behind.add(0, 0.7, 0),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                    if (wall.getType() != HitResult.Type.BLOCK) {
                        float faceYaw = (float) (Mth.atan2(victim.getZ() - behind.z, victim.getX() - behind.x) * Mth.RAD_TO_DEG) - 90.0F;
                        player.teleportTo(level, behind.x, victim.getY(), behind.z, faceYaw, player.getXRot());
                    }
                    if (primary == null) {
                        OVERRIDE_ARMOR_PIERCE.set(Math.max(armorPierce, 0.40F));
                        try {
                            victim.invulnerableTime = 0;
                            victim.hurtTime = 0;
                            victim.hurt(player.damageSources().playerAttack(player), baseDmg * 1.75F);
                        } finally {
                            OVERRIDE_ARMOR_PIERCE.remove();
                        }
                    }
                    Vec3 hp = victim.getBoundingBox().getCenter();
                    level.sendParticles(ParticleTypes.CRIT, hp.x, hp.y, hp.z, 14, 0.30, 0.30, 0.30, 0.18);
                } else {
                    applyForwardImpulse(level, player, fwd, 0.78, 0.0);
                }
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 1.05F, 1.55F);
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 1.00F, 1.24F);
                return TogetsuSyncPayload.VFX_BACKSTAB_STEP;
            }
            case DUAL_AIR_1 -> {
                // Aerial Blender Hit 1: Giữ độ cao (motionY = 0.05) + chém chữ X ngang trước mặt!
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(cur.x * 0.65 + fwd.x * 0.14, 0.05, cur.z * 0.65 + fwd.z * 0.14);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                AABB box = player.getBoundingBox().inflate(3.0, 1.6, 3.0);
                cleaveAround(level, player, primary, box, 3.1, 0.0, fwd, baseDmg * 0.90F, armorPierce, 0.12, 0.14, 5);
            }
            case DUAL_AIR_2 -> {
                // Aerial Blender Hit 2: Cuộn người Pitch +90° xoay 360° chém 3 hit liên tục trên không!
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(cur.x * 0.55 + fwd.x * 0.12, 0.04, cur.z * 0.55 + fwd.z * 0.12);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.DUAL_AIR_2_WHEEL_TICK, baseDmg * 0.52F, armorPierce, 3));
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.DUAL_AIR_2_WHEEL_TICK, baseDmg * 0.52F, armorPierce, 6));
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.92F, 1.45F);
            }
            case DUAL_AIR_3 -> {
                // Aerial Blender Hit 3: Lao cắm song kiếm xuống đất (motionY = -1.4)!
                player.setDeltaMovement(fwd.x * 0.16, -1.40, fwd.z * 0.16);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                ACTIVE_DIVES.put(player.getUUID(), new ActiveDivePlunge(player, level, false, baseDmg, armorPierce));
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 0.90F, 1.42F);
            }
            // === PHẦN II MỞ RỘNG (TWIN MOON / GREAT CRESCENT) ===
            case FUSED_BUZZSAW -> {
                // Crescent Buzzsaw (0.70s): Vặn đà 0.18s -> dash 1.2b xoay Roll 1080° 5 hit + tự động gạt văng mũi tên!
                ACTIVE_BUZZSAWS.put(player.getUUID(), new ActiveBuzzsaw(player, level, baseDmg, armorPierce));
            }
            case FUSED_BOOMERANG -> {
                // Boomerang Crescent Throw (1.05s): Ném đại đao xoay 7 blocks -> bay ngược về tay ở 0.75s + chém quét 360°!
                ACTIVE_BOOMERANGS.put(player.getUUID(), new ActiveBoomerang(player, level, baseDmg, armorPierce));
            }
            case FUSED_LAUNCHER -> {
                // Crescent Moon Launcher (0.40s): Cắm lưỡi lấy đà 0.15s (3 ticks) -> phóng trời motionY = 0.65 hất tung mục tiêu!
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.FUSED_LAUNCHER_ASCENT, baseDmg * 1.15F, armorPierce, 3));
            }
            case FUSED_AIR_1 -> {
                // Aerial Twin Moon Hit 1: Quét ngang 2 đầu lưỡi liên tiếp 2 hit + giữ độ cao!
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(cur.x * 0.65 + fwd.x * 0.14, 0.06, cur.z * 0.65 + fwd.z * 0.14);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                AABB box = player.getBoundingBox().inflate(4.2, 1.8, 4.2);
                cleaveAround(level, player, primary, box, 4.3, -0.25, fwd, baseDmg * 0.78F, armorPierce, 0.12, 0.16, 6);
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.FUSED_AIR_1_BACK_BLADE, baseDmg * 0.78F, armorPierce, 3));
            }
            case FUSED_AIR_2 -> {
                // Aerial Twin Moon Hit 2: Lộn nhào dọc Pitch +360° chém vòng tròn thẳng đứng!
                Vec3 cur = player.getDeltaMovement();
                player.setDeltaMovement(cur.x * 0.55 + fwd.x * 0.12, 0.06, cur.z * 0.55 + fwd.z * 0.12);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                SCHEDULED_HITS.add(new ScheduledMultiHit(player, level, ScheduledMultiHit.Kind.FUSED_AIR_2_SOMERSAULT_TICK, baseDmg * 0.95F, armorPierce, 5));
            }
            case FUSED_AIR_3 -> {
                // Aerial Twin Moon Hit 3 — Thiên Nguyệt Giáng Thế: Bổ lao xuống đất (motionY = -1.3) -> sóng trăng 3.5 blocks!
                player.setDeltaMovement(fwd.x * 0.16, -1.30, fwd.z * 0.16);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                ACTIVE_DIVES.put(player.getUUID(), new ActiveDivePlunge(player, level, true, baseDmg, armorPierce));
                level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.05F, 0.92F);
            }
            default -> {}
        }
        return curVfx;
    }

    private static void applyForwardImpulse(ServerLevel level, ServerPlayer player, Vec3 fwd, double horiz, double upY) {
        if (player.isShiftKeyDown()) {
            horiz *= 0.25;
        }
        if (horiz > 0.02 && !DualBladeCombatHandler.isForwardStepSafe(level, player, fwd.x, fwd.z)) {
            horiz = 0.0;
        }
        Vec3 cur = player.getDeltaMovement();
        player.setDeltaMovement(
                Mth.clamp(cur.x + fwd.x * horiz, -0.78, 0.78),
                upY > 0.0 ? Math.max(cur.y, upY) : cur.y,
                Mth.clamp(cur.z + fwd.z * horiz, -0.78, 0.78));
        player.hurtMarked = true;
    }

    private static void cleaveAround(ServerLevel level, Player player, @Nullable LivingEntity primary,
                                     AABB box, double radius, double minDot, Vec3 fwd,
                                     float cleaveDmg, float armorPierce, double pushH, double pushY, int maxTargets) {
        Set<UUID> seen = new HashSet<>();
        if (primary != null) {
            seen.add(primary.getUUID());
        }
        int hits = 0;
        OVERRIDE_ARMOR_PIERCE.set(armorPierce);
        try {
            for (Entity cand : level.getEntities(player, box, e -> e.isAlive() && e.isPickable() && e != player)) {
                if (hits >= maxTargets) break;
                LivingEntity real = DualBladeCombatHandler.resolveRealLivingTarget(cand);
                if (real == null || !real.isAlive() || real == player || real.isAlliedTo(player)) continue;
                if (!seen.add(real.getUUID())) continue;
                Vec3 to = real.position().subtract(player.position());
                if (to.horizontalDistanceSqr() > radius * radius) continue;
                if (minDot > -0.99 && to.horizontalDistanceSqr() > 0.04
                        && new Vec3(to.x, 0.0, to.z).normalize().dot(fwd) < minDot) continue;
                cand.hurt(player.damageSources().playerAttack(player), cleaveDmg);
                if (pushH > 0.0 || pushY > 0.0) {
                    Vec3 dir = to.horizontalDistanceSqr() > 1e-4 ? new Vec3(to.x, 0.0, to.z).normalize() : fwd;
                    real.push(dir.x * pushH, pushY, dir.z * pushH);
                    real.hurtMarked = true;
                }
                hits++;
            }
        } finally {
            OVERRIDE_ARMOR_PIERCE.remove();
        }
    }

    private static void handleAttackPacket(ServerPlayer player, int targetId) {
        if (isActionLocked(player.getUUID()) || player.isUsingItem()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        ItemStack stack = player.getMainHandItem();
        boolean fused = TogetsuItem.isFused(stack);
        if (targetId >= 0) {
            if (player.getAttackStrengthScale(0.5F) < 0.85F) return;
            Entity target = level.getEntity(targetId);
            if (target == null || !target.isAlive() || target == player || !target.isAttackable()) return;
            double reach = player.entityInteractionRange() + 1.2;
            if (target.getBoundingBox().distanceToSqr(player.getEyePosition()) > reach * reach) return;
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, true);
            return;
        }

        // Chém gió / kích hoạt toàn bộ nhánh combo (Normal / Air / Shift / Delay) ngay cả khi chưa chạm trúng hitbox trực tiếp!
        long now = level.getGameTime();
        PlayerTogetsuState st = PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTogetsuState());
        long minInterval = fused ? 6L : 4L;
        if (now - st.lastSwingGameTime < minInterval) {
            return;
        }
        TogetsuMoveType moveType = resolveNextMove(player, st, fused, now);
        advanceComboCounters(st, moveType, fused, now);

        player.resetAttackStrengthTicker();
        player.swing(InteractionHand.MAIN_HAND, true);

        float baseDmg = (float) Math.max(fused ? TogetsuItem.FUSED_DAMAGE : TogetsuItem.DUAL_DAMAGE,
                player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        int pierceLv = ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE);
        float armorPierce = resolveEnchantArmorPierce(pierceLv);

        Vec3 vfxPos = player.position().add(0.0, 1.0, 0.0);
        byte vfxKind = applyMoveSpecials(level, player, moveType, null, baseDmg, baseDmg, armorPierce,
                TogetsuSyncPayload.VFX_NONE, vfxPos);

        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                fused ? ModSounds.DUAL_BLADE_CROSS_SLASH : ModSounds.DUAL_BLADE_SLASH,
                SoundSource.PLAYERS, fused ? 0.92F : 0.78F, fused ? 0.84F : 1.18F);
        broadcastSync(level, player, moveType, fused, vfxKind, vfxPos, 1.0F);
    }

    private static void broadcastSync(ServerLevel level, Player player, TogetsuMoveType move, boolean fused,
                                      byte vfxKind, Vec3 pos, float powerScale) {
        broadcastSync(level, player, move, fused, vfxKind, pos, powerScale, player.getYRot());
    }

    private static void broadcastSync(ServerLevel level, Player player, TogetsuMoveType move, boolean fused,
                                      byte vfxKind, Vec3 pos, float powerScale, float yawDeg) {
        ModNetworking.sendTogetsuSyncNearby(level, player.position(), new TogetsuSyncPayload(
                player.getId(),
                move.id,
                move.baseDisplayTicks,
                fused,
                vfxKind,
                pos.x, pos.y, pos.z,
                yawDeg,
                player.getXRot(),
                powerScale
        ));
    }
}

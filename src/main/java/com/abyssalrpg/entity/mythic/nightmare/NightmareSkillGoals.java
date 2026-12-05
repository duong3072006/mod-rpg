package com.abyssalrpg.entity.mythic.nightmare;

import com.abyssalrpg.config.NightmareKnightConfig;
import com.abyssalrpg.entity.mythic.AbstractGeoMythicBoss;
import com.abyssalrpg.entity.mythic.NightmareKnightBossEntity;
import com.abyssalrpg.entity.mythic.NightmareKnightBossEntity.SkillState;
import com.abyssalrpg.entity.mythic.nightmare.NightmareAttackTiming.HitWindow;
import com.abyssalrpg.entity.mythic.nightmare.NightmareAttackTiming.SkillTimeline;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.NightmareVfxPayload;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Toàn bộ hệ thống chiến đấu v4 của Boss Nightmare Knight:
 * - 1 Động tác né không trung (`AerialVaultGoal`)
 * - Combo 6 nhịp Đại Kiếm (`Hit 1..6`, hitbox quét ngang `12x5x12` blocks ở Hit 1 & Hit 5)
 * - 8 Kỹ năng Đặc Biệt vòng phép 2D kiểu Fairy Tail (gồm Tuyệt Kỹ Pha 2 < 45% HP `Eclipse of the Fallen Knight`)
 * - 3 Thế Đỡ Đòn & Phản Công (`Wing Aegis`, `Parry -> Hit 4 tốc độ 1.5x`, `Shadow Counter -> dịch chuyển sau lưng 8b + Hit 1`)
 * - Đồng bộ 0.00-tick: `BaseNightmareSkillGoal.start()` KHÔNG tăng lại `DATA_ACTION_NONCE` (đã chạy nguyên tử ở `boss.startSkill()`).
 */
public final class NightmareSkillGoals {
    private NightmareSkillGoals() {}

    public static void registerAll(NightmareKnightBossEntity boss, GoalSelector selector) {
        // Movement skill
        selector.addGoal(1, new AerialVaultGoal(boss));
        // 6-Hit Melee Combo
        selector.addGoal(1, new WideSweepGoal(boss));
        selector.addGoal(1, new RisingCleaveGoal(boss));
        selector.addGoal(1, new ExecSlamGoal(boss));
        selector.addGoal(1, new LungeThrustGoal(boss));
        selector.addGoal(1, new WingWhirlwindGoal(boss));
        selector.addGoal(1, new DoomCrossGoal(boss));
        // 8 Signature Skills
        selector.addGoal(1, new CrescentWaveGoal(boss));
        selector.addGoal(1, new CrossBarrageGoal(boss));
        selector.addGoal(1, new SwordRainGoal(boss));
        selector.addGoal(1, new MeteorSlamGoal(boss));
        selector.addGoal(1, new WingChargeGoal(boss));
        selector.addGoal(1, new SoulGraspGoal(boss));
        selector.addGoal(1, new DarkDomainGoal(boss));
        selector.addGoal(1, new EclipseGoal(boss));
        // 3 Guard, Parry & Counter
        selector.addGoal(1, new WingAegisGoal(boss));
        selector.addGoal(1, new ParryDeflectGoal(boss));
        selector.addGoal(1, new ShadowCounterGoal(boss));

        selector.addGoal(2, new NightmareSkillSelectorGoal(boss));
        selector.addGoal(3, new NightmareChaseGoal(boss));
    }

    // =========================================================================
    // BASE SKILL GOAL — 0.00-TICK SYNC (NO DOUBLE-START NONCE!)
    // =========================================================================
    private abstract static class BaseNightmareSkillGoal extends Goal {
        protected final NightmareKnightBossEntity boss;
        protected final SkillState state;
        protected final SkillTimeline timeline;

        protected int rawTicks = 0;
        protected double prevAnimTick = 0.0;
        protected double animTick = 0.0;
        protected float animSpeed = 1.0f;
        protected final List<Set<UUID>> swingHitSets = new ArrayList<>();

        protected BaseNightmareSkillGoal(NightmareKnightBossEntity boss, SkillState state) {
            this.boss = boss;
            this.state = state;
            this.timeline = NightmareAttackTiming.forSkill(state);
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return boss.isAlive() && !boss.isRotationLocked() && boss.getSkillState() == state;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            this.rawTicks = 0;
            this.animSpeed = boss.getSyncedActionAnimSpeed();
            // Bắt đầu từ -animSpeed để tick() đầu tiên đưa animTick lên đúng 0.0 khớp tuyệt đối frame 0 trên Client!
            this.prevAnimTick = -this.animSpeed;
            this.animTick = -this.animSpeed;

            this.swingHitSets.clear();
            int winCount = Math.max(1, this.timeline.hitWindows().length);
            for (int i = 0; i < winCount; i++) {
                this.swingHitSets.add(new HashSet<>());
            }

            boss.getNavigation().stop();
            boss.setWingDashing(false);
            onSkillStart();
        }

        protected void onSkillStart() {}

        @Override
        public void stop() {
            boss.setWingAegisWindowActive(false);
            boss.setShadowVanishInvulnerable(false);
            boss.setNoGravity(false);
            if (boss.getSkillState() == state) {
                boss.finishSkill(12);
            }
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            this.rawTicks++;
            this.prevAnimTick = this.animTick;
            this.animTick += this.animSpeed;
            onSkillTick(sl, boss.getTarget());
            if (this.animTick >= this.timeline.totalTicks() && boss.getSkillState() == this.state) {
                onSkillFinish(sl, boss.getTarget());
            }
        }

        protected abstract void onSkillTick(ServerLevel level, LivingEntity target);
        protected abstract void onSkillFinish(ServerLevel level, LivingEntity target);

        protected HitWindow window(int index) { return this.timeline.hitWindows()[index]; }
        protected Set<UUID> hitSet(int index) { return this.swingHitSets.get(index); }
        protected boolean isPhase2() { return boss.isInPhase2(); }

        protected void completeRest(int p1Min, int p1Rand, int p2Min, int p2Rand) {
            int rest = isPhase2()
                    ? (p2Min + boss.getRandom().nextInt(Math.max(1, p2Rand)))
                    : (p1Min + boss.getRandom().nextInt(Math.max(1, p1Rand)));
            boss.finishSkill(rest);
        }

        protected void faceTarget(LivingEntity target, float baseDegPerTick) {
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(target.position().subtract(boss.position()),
                        baseDegPerTick, (float) NightmareKnightConfig.get().phase2TurnSpeedMultiplier);
            }
        }

        protected Vec3 horizontalForward(LivingEntity target) {
            Vec3 v = (target != null && target.isAlive())
                    ? target.position().subtract(boss.position())
                    : boss.horizontalLookDir();
            Vec3 h = new Vec3(v.x, 0.0, v.z);
            return h.lengthSqr() > 1e-4 ? h.normalize() : new Vec3(0, 0, 1);
        }

        protected Vec3 groundAt(ServerLevel level, double x, double z, double hintY) {
            int ix = Mth.floor(x);
            int iz = Mth.floor(z);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ix, iz);
            if (Math.abs(y - hintY) > 12.0) {
                y = Mth.floor(hintY);
            }
            return new Vec3(x, y, z);
        }

        /** Hitbox 12x5x12 blocks chính xác phía trước mặt boss (cho Hit 1 quét ngang đại kiếm!). */
        protected void sweepFrontBox12x5x12(ServerLevel level, int swingIdx, Vec3 forward,
                                            float dmg, double knockUp, double knockBack) {
            Set<UUID> hit = hitSet(swingIdx);
            Vec3 center = boss.position().add(forward.scale(6.0));
            // Chính xác rộng 12 x cao 5 x dài 12 blocks!
            AABB box = new AABB(
                    center.x - 6.0, boss.getY() - 0.5, center.z - 6.0,
                    center.x + 6.0, boss.getY() + 4.5, center.z + 6.0);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                if (hit.add(p.getUUID())) {
                    if (swingIdx > 0) {
                        boss.dealComboHit(p, level.damageSources().mobAttack(boss), dmg);
                    } else {
                        p.hurt(level.damageSources().mobAttack(boss), dmg);
                    }
                    Vec3 diff = p.position().subtract(boss.position());
                    Vec3 pushH = new Vec3(diff.x, 0.0, diff.z);
                    Vec3 push = pushH.lengthSqr() > 0.04 ? pushH.normalize() : forward;
                    p.setDeltaMovement(p.getDeltaMovement().add(push.x * knockBack, knockUp, push.z * knockBack));
                    p.hurtMarked = true;
                }
            }
        }

        /** Quét quạt chính diện (bán kính rộng khớp chiều dài đại kiếm). */
        protected void sweepFanWindow(ServerLevel level, int swingIdx, Vec3 origin, Vec3 forward,
                                      double range, double halfAngleDeg, float dmg,
                                      double knockUp, double knockBack, boolean bypassIFrames) {
            Set<UUID> hit = hitSet(swingIdx);
            double cosLimit = Math.cos(Math.toRadians(halfAngleDeg));
            AABB box = new AABB(origin.x - range, origin.y - 2.0, origin.z - range,
                    origin.x + range, origin.y + 6.5, origin.z + range);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                Vec3 diff = new Vec3(p.getX() - origin.x, 0.0, p.getZ() - origin.z);
                double dist = diff.length();
                if (dist > range) continue;
                if (dist > 3.2 && diff.normalize().dot(forward) < cosLimit) continue;
                if (hit.add(p.getUUID())) {
                    if (bypassIFrames) {
                        boss.dealComboHit(p, level.damageSources().mobAttack(boss), dmg);
                    } else {
                        p.hurt(level.damageSources().mobAttack(boss), dmg);
                    }
                    Vec3 push = dist > 0.2 ? diff.normalize() : forward;
                    p.setDeltaMovement(p.getDeltaMovement().add(push.x * knockBack, knockUp, push.z * knockBack));
                    p.hurtMarked = true;
                }
            }
        }

        /** Quét vòng tròn 360° quanh tâm (dùng cho Hit 5 bán kính 12b, Meteor 15b, v.v.). */
        protected void sweepRadiusWindow(ServerLevel level, int swingIdx, Vec3 center, double radius,
                                         double maxHeightDelta, float dmg,
                                         double knockUp, double knockBack, boolean bypassIFrames) {
            Set<UUID> hit = hitSet(swingIdx);
            AABB box = new AABB(center.x - radius, center.y - 2.0, center.z - radius,
                    center.x + radius, center.y + maxHeightDelta, center.z + radius);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                double dx = p.getX() - center.x;
                double dz = p.getZ() - center.z;
                double dist = Math.hypot(dx, dz);
                if (dist > radius) continue;
                if (Math.abs(p.getY() - center.y) > maxHeightDelta) continue;
                if (hit.add(p.getUUID())) {
                    if (bypassIFrames) {
                        boss.dealComboHit(p, level.damageSources().mobAttack(boss), dmg);
                    } else {
                        p.hurt(level.damageSources().mobAttack(boss), dmg);
                    }
                    Vec3 push = dist > 0.2 ? new Vec3(dx / dist, 0.0, dz / dist) : boss.horizontalLookDir();
                    p.setDeltaMovement(p.getDeltaMovement().add(push.x * knockBack, knockUp, push.z * knockBack));
                    p.hurtMarked = true;
                }
            }
        }

        protected static Vec3 rotateY(Vec3 v, double rad) {
            double c = Math.cos(rad), s = Math.sin(rad);
            return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
        }
    }

    // =========================================================================
    // I. AERIAL VAULT — Nhào Lộn Không Trung (0.90s / 18t, bật nhảy 8 blocks)
    // =========================================================================
    private static final class AerialVaultGoal extends BaseNightmareSkillGoal {
        private Vec3 leapDir = new Vec3(0, 0, -1);
        private boolean vaulted = false;

        AerialVaultGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.AERIAL_VAULT); }

        @Override
        protected void onSkillStart() {
            this.vaulted = false;
            LivingEntity t = boss.getTarget();
            Vec3 toTarget = horizontalForward(t);
            // Bật lùi tạo khoảng cách tung chiêu tầm xa hoặc nhảy chéo né đòn diện rộng
            this.leapDir = rotateY(toTarget.scale(-1.0), (boss.getRandom().nextBoolean() ? 1 : -1) * Math.toRadians(28.0));
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            faceTarget(target, 9.0f);
            if (!vaulted && animTick >= 4.0) {
                vaulted = true;
                // Vỗ mạnh cánh bật cao ~8 blocks
                boss.setDeltaMovement(leapDir.x * 1.15, 1.32, leapDir.z * 1.15);
                boss.hurtMarked = true;
                boss.playScaledSound(level, ModSounds.NIGHTMARE_LEAP, 1.9f, 0.85f);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                        boss.position(), leapDir, 7.0f, 10);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.AERIAL_VAULT, NightmareKnightConfig.get().aerialVaultCooldown);
            completeRest(6, 4, 4, 4);
        }
    }

    // =========================================================================
    // II. COMBO ĐÁNH THƯỜNG 6 NHỊP ĐẠI KIẾM (6-Hit Colossal Greatsword Combo)
    // =========================================================================

    // Hit 1: Hoành Tảo Ác Mộng (0.90s / 18t) — Quét ngang 180°, AABB 12x5x12 blocks!
    private static final class WideSweepGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);

        WideSweepGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.MELEE_WIDE_SWEEP); }

        @Override
        protected void onSkillStart() { this.lockedFwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 10.0f);
                this.lockedFwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.lockedFwd = horizontalForward(target);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLASH, 2.0f, 0.72f);
                boss.triggerScaledShake(level, 26.0, 1.5f, 10);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 2.0, 0.0), lockedFwd, 12.0f, 0);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().wideSweepDamage);
                // Mở rộng vùng quét AABB phía trước mặt boss đúng 12x5x12 blocks!
                sweepFrontBox12x5x12(level, 0, lockedFwd, dmg, 0.35, 1.15);
                sweepFanWindow(level, 0, boss.position(), lockedFwd, 12.5, 92.0, dmg, 0.35, 1.15, false);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            // 55% nối thẳng sang Hit 2 (Nghịch Trảm Xé Gió) khi mục tiêu còn trong tầm!
            if (target != null && target.isAlive() && boss.distanceTo(target) <= 12.5
                    && boss.getRandom().nextFloat() < (isPhase2() ? 0.68f : 0.52f)) {
                boss.recordUsedSkill(SkillState.MELEE_RISING_CLEAVE);
                boss.startSkill(SkillState.MELEE_RISING_CLEAVE);
                return;
            }
            completeRest(14, 8, 8, 6);
        }
    }

    // Hit 2: Nghịch Trảm Xé Gió (0.95s / 19t) — Lật lưỡi kiếm +180°, chém chéo hất tung (0-11b)
    private static final class RisingCleaveGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);

        RisingCleaveGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.MELEE_RISING_CLEAVE); }

        @Override
        protected void onSkillStart() { this.lockedFwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 10.0f);
                this.lockedFwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.lockedFwd = horizontalForward(target);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLASH, 1.9f, 0.92f);
                boss.triggerScaledShake(level, 22.0, 1.2f, 8);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 2.2, 0.0), lockedFwd, 11.5f, 1);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().risingCleaveDamage);
                // Hất tung mục tiêu lên không trung!
                sweepFanWindow(level, 0, boss.position(), lockedFwd, 11.5, 76.0, dmg, 0.95, 0.65, true);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            completeRest(14, 8, 8, 6);
        }
    }

    // Hit 3: Trọng Kiếm Giáng Đỉnh (1.20s / 24t) — 2 tay giơ cao bổ dọc xuống đất (0-13b), vệt dọc + sóng xung kích!
    private static final class ExecSlamGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);

        ExecSlamGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.MELEE_EXEC_SLAM); }

        @Override
        protected void onSkillStart() { this.lockedFwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 9.5f);
                this.lockedFwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.lockedFwd = horizontalForward(target);
                Vec3 slamPos = groundAt(level, boss.getX() + lockedFwd.x * 7.5, boss.getZ() + lockedFwd.z * 7.5, boss.getY());
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLAM, 2.3f, 0.64f);
                boss.triggerScaledShake(level, 34.0, 2.2f, 14);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 2.4, 0.0), lockedFwd, 13.0f, 2);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                        slamPos, lockedFwd, 9.5f, 14);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().execSlamDamage);
                sweepFanWindow(level, 0, boss.position(), lockedFwd, 13.5, 52.0, dmg, 0.65, 1.05, true);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            completeRest(16, 8, 9, 6);
        }
    }

    // Hit 4: Xuyên Tâm Ác Quỷ (1.00s / 20t) — Vỗ cánh lướt 6 blocks đâm thẳng (4-15b) + mũi khoan ánh sáng đỏ!
    private static final class LungeThrustGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);

        LungeThrustGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.MELEE_LUNGE_THRUST); }

        @Override
        protected void onSkillStart() { this.lockedFwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 11.0f);
                this.lockedFwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.lockedFwd = horizontalForward(target);
                // Vỗ cánh lướt nhanh tới trước ~6 blocks!
                double dashSpeed = (animSpeed > 1.3f ? 1.55 : 1.25);
                boss.setDeltaMovement(lockedFwd.x * dashSpeed, 0.08, lockedFwd.z * dashSpeed);
                boss.hurtMarked = true;
                boss.playScaledSound(level, ModSounds.NIGHTMARE_THRUST, 2.1f, animSpeed > 1.3f ? 0.98f : 0.78f);
                boss.triggerScaledShake(level, 26.0, 1.6f, 10);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_THRUST_DRILL,
                        boss.position().add(0.0, 2.2, 0.0), lockedFwd, 15.5f, 10);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().lungeThrustDamage);
                Set<UUID> hit = hitSet(0);
                for (double d = 1.5; d <= 15.5; d += 2.2) {
                    Vec3 p = boss.position().add(lockedFwd.scale(d));
                    AABB box = new AABB(p.x - 2.4, p.y - 1.2, p.z - 2.4, p.x + 2.4, p.y + 5.0, p.z + 2.4);
                    for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                        if (hit.add(victim.getUUID())) {
                            boss.dealComboHit(victim, level.damageSources().mobAttack(boss), dmg);
                            victim.setDeltaMovement(victim.getDeltaMovement().add(lockedFwd.x * 1.45, 0.35, lockedFwd.z * 1.45));
                            victim.hurtMarked = true;
                        }
                    }
                }
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            completeRest(14, 8, 8, 6);
        }
    }

    // Hit 5: Huyết Dực Toàn Phong (1.15s / 23t) — Bật nhảy xoay tròn 360° (bán kính 12b / AABB 12x5x12 quanh thân) + 2 vòng vệt chém!
    private static final class WingWhirlwindGoal extends BaseNightmareSkillGoal {
        private boolean hopped = false;

        WingWhirlwindGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.MELEE_WING_WHIRLWIND); }

        @Override
        protected void onSkillStart() { this.hopped = false; }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            if (!hopped && animTick >= 4.0) {
                hopped = true;
                Vec3 fwd = horizontalForward(target);
                boss.setDeltaMovement(fwd.x * 0.45, 0.52, fwd.z * 0.45);
                boss.hurtMarked = true;
            }
            float dmg = boss.scaledDamage(NightmareKnightConfig.get().wingWhirlwindDamage);
            for (int idx = 0; idx < 2; idx++) {
                HitWindow w = window(idx);
                if (w.crossedImpact(prevAnimTick, animTick)) {
                    boss.playScaledSound(level, ModSounds.NIGHTMARE_SLASH, 2.2f, idx == 0 ? 0.80f : 0.94f);
                    boss.triggerScaledShake(level, 30.0, 1.5f, 10);
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLASH_ARC,
                            boss.position().add(0.0, 2.1, 0.0), boss.horizontalLookDir(), 12.0f, 3);
                }
                if (w.isActive(prevAnimTick, animTick)) {
                    // Quét 360° bán kính 12 blocks (chiều cao 5 blocks -> trọn bộ 12x5x12 mọi hướng quanh boss!)
                    sweepRadiusWindow(level, idx, boss.position(), 12.5, 5.0, dmg, 0.45, 1.45, idx > 0);
                }
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            completeRest(16, 8, 9, 6);
        }
    }

    // Hit 6: Tử Thần Thập Tự Trảm (1.10s / 22t) — Tay phải chém chéo xuống + tay trái móng vuốt cào chéo ngược tạo dấu X!
    private static final class DoomCrossGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);

        DoomCrossGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.MELEE_DOOM_CROSS); }

        @Override
        protected void onSkillStart() { this.lockedFwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w1 = window(0);
            HitWindow w2 = window(1);
            if (animTick < w2.startTick()) {
                faceTarget(target, 10.0f);
                this.lockedFwd = horizontalForward(target);
            }
            float dmg = boss.scaledDamage(NightmareKnightConfig.get().doomCrossDamage);

            if (w1.crossedImpact(prevAnimTick, animTick)) {
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLASH, 2.0f, 0.84f);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 2.2, 0.0), lockedFwd, 12.0f, 4);
            }
            if (w1.isActive(prevAnimTick, animTick)) {
                sweepFanWindow(level, 0, boss.position(), lockedFwd, 12.5, 75.0, dmg, 0.30, 0.65, false);
            }

            if (w2.crossedImpact(prevAnimTick, animTick)) {
                boss.playScaledSound(level, ModSounds.NIGHTMARE_CLAW, 2.1f, 0.78f);
                boss.triggerScaledShake(level, 28.0, 1.7f, 10);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 2.2, 0.0), lockedFwd, 12.5f, 4);
            }
            if (w2.isActive(prevAnimTick, animTick)) {
                // Đẩy lùi mục tiêu ra xa ở nhát thứ 2 tạo dấu X!
                sweepFanWindow(level, 1, boss.position(), lockedFwd, 12.5, 78.0, dmg, 0.55, 1.75, true);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            completeRest(18, 8, 10, 6);
        }
    }

    // =========================================================================
    // III. 8 KỸ NĂNG ĐẶC BIỆT (8 SIGNATURE SKILLS — FAIRY TAIL 2D CIRCLES!)
    // =========================================================================

    // Skill 1: Huyết Nguyệt Kiếm Khí (1.30s / 26t) — Vòng phép 2D dọc trước kiếm -> Lưỡi liềm 8x10b bay 35 blocks!
    private static final class CrescentWaveGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);
        private boolean circleSpawned = false;

        CrescentWaveGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_CRESCENT_WAVE); }

        @Override
        protected void onSkillStart() {
            this.circleSpawned = false;
            this.lockedFwd = horizontalForward(boss.getTarget());
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < timeline.lockAimTick()) {
                faceTarget(target, 8.5f);
                this.lockedFwd = horizontalForward(target);
            }
            if (!circleSpawned && animTick >= 4.0) {
                circleSpawned = true;
                Vec3 circlePos = boss.position().add(lockedFwd.scale(4.5)).add(0.0, 4.2, 0.0);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_VERTICAL_CIRCLE,
                        circlePos, lockedFwd, 5.5f, 18);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_REALM, 1.4f, 1.15f);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.lockedFwd = horizontalForward(target);
                Vec3 origin = boss.position().add(lockedFwd.scale(5.0)).add(0.0, 3.6, 0.0);
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().crescentWaveDamage);
                // Cao 8 blocks (halfHeight=4.0), rộng 10 blocks (halfWidth=5.0), bay 35 blocks trong 22 tick!
                boss.spawnSwordWaveHazard(origin, lockedFwd, 35.0f / 22.0f, 5.0f, 4.0f, dmg, 1.25, 22);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_CRESCENT_PROJECTILE,
                        origin, lockedFwd, 35.0f, 0);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SWORD_WAVE, 2.3f, 0.72f);
                boss.triggerScaledShake(level, 30.0, 1.6f, 12);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_CRESCENT_WAVE, NightmareKnightConfig.get().crescentWaveCooldown);
            completeRest(18, 10, 10, 6);
        }
    }

    // Skill 2: Thập Tự Hủy Diệt (1.60s / 32t) — Bay lơ lửng 3b, chém 3 nhịp cực nhanh (Trái -> Phải -> Chéo) bay 30b!
    private static final class CrossBarrageGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);

        CrossBarrageGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_CROSS_BARRAGE); }

        @Override
        protected void onSkillStart() { this.lockedFwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            faceTarget(target, 9.0f);
            if (target != null && target.isAlive()) {
                this.lockedFwd = horizontalForward(target);
            }
            // Giữ trạng thái lơ lửng nhẹ nhàng (animation đã nhấc thân 3 blocks!)
            boss.setDeltaMovement(boss.getDeltaMovement().x * 0.7, 0.0, boss.getDeltaMovement().z * 0.7);
            float dmg = boss.scaledDamage(NightmareKnightConfig.get().crossBarrageDamage);

            for (int idx = 0; idx < 3; idx++) {
                HitWindow w = window(idx);
                if (w.crossedImpact(prevAnimTick, animTick)) {
                    Vec3 origin = boss.position().add(lockedFwd.scale(4.8)).add(0.0, 3.8, 0.0);
                    // Vòng phép 2D nhỏ trước mũi kiếm cho mỗi nhịp!
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_VERTICAL_CIRCLE,
                            origin, lockedFwd, 3.4f, 10);
                    boss.playScaledSound(level, ModSounds.NIGHTMARE_SWORD_WAVE, 2.0f, 0.85f + idx * 0.12f);

                    if (idx == 0) {
                        boss.spawnSwordWaveHazard(origin, lockedFwd, 30.0f / 18.0f, 3.8f, 3.5f, dmg, 0.85, 18);
                        ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_CRESCENT_PROJECTILE,
                                origin, lockedFwd, 30.0f, 1); // Nghiêng Trái
                    } else if (idx == 1) {
                        boss.spawnSwordWaveHazard(origin, lockedFwd, 30.0f / 18.0f, 3.8f, 3.5f, dmg, 0.85, 18);
                        ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_CRESCENT_PROJECTILE,
                                origin, lockedFwd, 30.0f, 2); // Nghiêng Phải
                    } else {
                        // Nhịp 3 Chéo X kép!
                        boss.spawnSwordWaveHazard(origin, lockedFwd, 30.0f / 18.0f, 4.4f, 4.0f, dmg * 1.15f, 1.35, 18);
                        ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_CRESCENT_PROJECTILE,
                                origin, lockedFwd, 30.0f, 3); // Chữ X đan chéo!
                        boss.triggerScaledShake(level, 28.0, 1.6f, 10);
                    }
                }
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_CROSS_BARRAGE, NightmareKnightConfig.get().crossBarrageCooldown);
            completeRest(20, 10, 12, 6);
        }
    }

    // Skill 3: Địa Ngục Kiếm Trận (1.80s / 36t) — Cắm kiếm 2 tay xuống đất -> 7 vòng phép trời phóng 7 đại kiếm đỏ (tự xóa vòng phép khi trúng đất!)
    private static final class SwordRainGoal extends BaseNightmareSkillGoal {
        private Vec3 rainCenter = Vec3.ZERO;
        private boolean planted = false;
        private int swordsFired = 0;

        SwordRainGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_SWORD_RAIN); }

        @Override
        protected void onSkillStart() {
            this.planted = false;
            this.swordsFired = 0;
            LivingEntity t = boss.getTarget();
            this.rainCenter = (t != null) ? t.position() : boss.position().add(boss.horizontalLookDir().scale(14.0));
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            if (animTick < 10.0) {
                faceTarget(target, 7.0f);
                if (target != null && target.isAlive()) {
                    this.rainCenter = target.position();
                }
            }
            if (!planted && animTick >= 10.0) {
                planted = true;
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLAM, 2.2f, 0.65f);
                boss.triggerScaledShake(level, 30.0, 1.8f, 12);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                        boss.position().add(boss.horizontalLookDir().scale(3.0)), Vec3.ZERO, 9.0f, 14);
            }
            // Phóng lần lượt 7 thanh đại kiếm từ 7 vòng phép 2D trên trời trong cửa sổ tick 11..25 (mỗi 2 tick 1 thanh!)
            while (planted && swordsFired < 7 && animTick >= 11.0 + swordsFired * 2.0) {
                Vec3 basePos = (target != null && target.isAlive() && swordsFired % 2 == 0)
                        ? target.position() : this.rainCenter;
                double ox, oz;
                if (swordsFired == 0) {
                    ox = 0.0; oz = 0.0;
                } else {
                    double ang = (Math.PI * 2.0 * (swordsFired - 1)) / 6.0 + boss.getRandom().nextDouble() * 0.35;
                    double rr = 4.2 + boss.getRandom().nextDouble() * 4.5;
                    ox = Math.cos(ang) * rr;
                    oz = Math.sin(ang) * rr;
                }
                Vec3 groundPos = groundAt(level, basePos.x + ox, basePos.z + oz, boss.getY());
                Vec3 skyPos = groundPos.add(0.0, 18.0, 0.0);
                int skyTagId = boss.nextVfxTagId();
                int travelTicks = 9;

                // 1. Vòng phép 2D kiểu Fairy Tail trên trời (gắn skyTagId để tự xóa ngay khi đại kiếm chạm đất!)
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_FLAT_CIRCLE,
                        skyPos, Vec3.ZERO, 3.6f, (30 & 0xFFF) | (skyTagId << 12));
                // 2. Đại kiếm ánh sáng đỏ lao cắm thẳng từ vòng phép trời xuống mặt đất!
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_FALLING_SWORD,
                        skyPos, new Vec3(0.0, -18.0, 0.0), 4.0f, travelTicks);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_THRUST, 1.3f, 1.10f + swordsFired * 0.05f);

                float dmg = boss.scaledDamage(NightmareKnightConfig.get().swordRainDamage);
                boss.scheduleFallingSword(groundPos, dmg, skyTagId, travelTicks);
                swordsFired++;
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_SWORD_RAIN, NightmareKnightConfig.get().swordRainCooldown);
            completeRest(20, 10, 12, 6);
        }
    }

    // Skill 4: Ác Mộng Giáng Thế (2.10s / 42t) — Bay vút 14 blocks, khóa mục tiêu trên không, lộn ngược lao cắm thẳng -> đại vòng phép 15b + 6 đường chém!
    private static final class MeteorSlamGoal extends BaseNightmareSkillGoal {
        private Vec3 landingPos = Vec3.ZERO;
        private Vec3 startPos = Vec3.ZERO;
        private boolean circleWarned = false;

        MeteorSlamGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_METEOR_SLAM); }

        @Override
        protected void onSkillStart() {
            this.circleWarned = false;
            this.startPos = boss.position();
            LivingEntity t = boss.getTarget();
            this.landingPos = (t != null) ? t.position() : boss.position().add(boss.horizontalLookDir().scale(14.0));
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick >= 6.0 && animTick < 18.0) {
                // Bay vút lên độ cao 14 blocks đồng thời khóa mục tiêu trên không!
                boss.setNoGravity(true);
                faceTarget(target, 10.0f);
                if (target != null && target.isAlive()) {
                    Vec3 diff = target.position().subtract(startPos);
                    Vec3 clamped = diff.horizontalDistance() > 32.0
                            ? startPos.add(new Vec3(diff.x, 0, diff.z).normalize().scale(32.0))
                            : target.position();
                    this.landingPos = AbstractGeoMythicBoss.findSafeLandingPosition(level, clamped, boss.position(), 5);
                }
                if (prevAnimTick < 6.0) {
                    boss.playScaledSound(level, ModSounds.NIGHTMARE_LEAP, 2.3f, 0.70f);
                }
                double frac = Mth.clamp((animTick - 6.0) / 12.0, 0.0, 1.0);
                double smooth = 1.0 - (1.0 - frac) * (1.0 - frac);
                double targetY = startPos.y + 14.0 * smooth;
                double nx = Mth.lerp(frac * 0.45, startPos.x, landingPos.x);
                double nz = Mth.lerp(frac * 0.45, startPos.z, landingPos.z);
                boss.setDeltaMovement(nx - boss.getX(), targetY - boss.getY(), nz - boss.getZ());
                boss.hurtMarked = true;
            } else if (animTick >= 18.0 && animTick < w.impactTick()) {
                // Khóa vị trí đáp & lao cắm thẳng như thiên thạch!
                boss.setNoGravity(true);
                if (!circleWarned) {
                    circleWarned = true;
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_FLAT_CIRCLE,
                            landingPos, Vec3.ZERO, 15.0f, 16);
                    boss.playScaledSound(level, ModSounds.NIGHTMARE_ROAR, 2.0f, 0.80f);
                }
                double rem = Math.max(1.0, (w.impactTick() - animTick) / animSpeed);
                Vec3 delta = landingPos.subtract(boss.position());
                boss.setDeltaMovement(delta.x / rem, delta.y / rem, delta.z / rem);
                boss.hurtMarked = true;
            }

            if (w.crossedImpact(prevAnimTick, animTick)) {
                boss.setNoGravity(false);
                boss.teleportTo(landingPos.x, landingPos.y, landingPos.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.snapSyncPrevAngles();
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLAM, 2.5f, 0.56f);
                boss.triggerScaledShake(level, 48.0, 2.8f, 20);
                // Đại ma pháp trận 2D phẳng r=15b + 6 đường chém ánh sáng trồi lên từ mặt đất!
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_METEOR_ERUPTION,
                        landingPos, boss.horizontalLookDir(), 15.0f, 34);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().meteorSlamDamage);
                sweepRadiusWindow(level, 0, landingPos, 15.0, 6.0, dmg, 1.05, 1.35, true);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setNoGravity(false);
            boss.setSkillCooldown(SkillState.SKILL_METEOR_SLAM, NightmareKnightConfig.get().meteorSlamCooldown);
            completeRest(18, 10, 10, 6);
        }
    }

    // Skill 5: Huyết Dực Xung Kích (1.40s / 28t) — Gập 2 cánh che trước như mũi khoan, vòng phép đẩy sau lưng, lao vút 22 blocks hất tung!
    private static final class WingChargeGoal extends BaseNightmareSkillGoal {
        private Vec3 chargeDir = new Vec3(0, 0, 1);
        private boolean thrusterSpawned = false;

        WingChargeGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_WING_CHARGE); }

        @Override
        protected void onSkillStart() {
            this.thrusterSpawned = false;
            this.chargeDir = horizontalForward(boss.getTarget());
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 10.0f);
                this.chargeDir = horizontalForward(target);
                if (!thrusterSpawned && animTick >= 3.0) {
                    thrusterSpawned = true;
                    Vec3 backPos = boss.position().subtract(chargeDir.scale(3.2)).add(0.0, 4.5, 0.0);
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_VERTICAL_CIRCLE,
                            backPos, chargeDir, 6.0f, 22);
                    boss.playScaledSound(level, ModSounds.NIGHTMARE_LEAP, 2.0f, 0.72f);
                }
            }
            if (w.isActive(prevAnimTick, animTick)) {
                // Lao đi 22 blocks trong 14 ticks (~1.57 blocks/tick)!
                double speed = (22.0 / 14.0) * animSpeed;
                boss.setDeltaMovement(chargeDir.x * speed, Math.min(0.05, boss.getDeltaMovement().y), chargeDir.z * speed);
                boss.hurtMarked = true;
                if (rawTicks % 4 == 0) {
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                            boss.position().add(0.0, 3.0, 0.0), chargeDir, 4.8f, 8);
                }
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().wingChargeDamage);
                Set<UUID> hit = hitSet(0);
                AABB box = boss.getBoundingBox().inflate(3.2, 2.0, 3.2);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    if (hit.add(victim.getUUID())) {
                        boss.dealComboHit(victim, level.damageSources().mobAttack(boss), dmg);
                        victim.setDeltaMovement(chargeDir.x * 1.45, 0.95, chargeDir.z * 1.45);
                        victim.hurtMarked = true;
                        boss.playScaledSound(level, ModSounds.NIGHTMARE_SLAM, 1.6f, 0.95f);
                    }
                }
            } else if (animTick >= w.endTick()) {
                boss.setDeltaMovement(boss.getDeltaMovement().x * 0.45, boss.getDeltaMovement().y, boss.getDeltaMovement().z * 0.45);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_WING_CHARGE, NightmareKnightConfig.get().wingChargeCooldown);
            completeRest(16, 8, 9, 6);
        }
    }

    // Skill 6: Xiềng Xích Ác Mộng (1.30s / 26t) — Giơ tay trái móng vuốt đỏ tầm 24b, vòng phép lòng bàn tay -> xiềng xích đỏ kéo giật người chơi về trước mặt -> NỐI NGAY HIT 3!
    private static final class SoulGraspGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);
        private boolean palmCircleSpawned = false;
        private boolean grabbed = false;
        private UUID grabbedTargetId = null;

        SoulGraspGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_SOUL_GRASP); }

        @Override
        protected void onSkillStart() {
            this.palmCircleSpawned = false;
            this.grabbed = false;
            this.grabbedTargetId = null;
            this.lockedFwd = horizontalForward(boss.getTarget());
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 11.0f);
                this.lockedFwd = horizontalForward(target);
                if (!palmCircleSpawned && animTick >= 4.0) {
                    palmCircleSpawned = true;
                    Vec3 palmPos = boss.getLeftHandWorldPos().add(lockedFwd.scale(2.0));
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_VERTICAL_CIRCLE,
                            palmPos, lockedFwd, 3.6f, 16);
                    boss.playScaledSound(level, ModSounds.NIGHTMARE_REALM, 1.5f, 1.25f);
                }
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                Vec3 palmPos = boss.getLeftHandWorldPos().add(lockedFwd.scale(1.5));
                LivingEntity victim = null;
                if (target != null && target.isAlive() && boss.isValidBossVictim(target) && boss.distanceTo(target) <= 26.0) {
                    victim = target;
                } else {
                    AABB search = boss.getBoundingBox().inflate(24.0, 8.0, 24.0);
                    double bestSq = 25.0 * 25.0;
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, search, boss::isValidBossVictim)) {
                        double dSq = e.distanceToSqr(boss);
                        if (dSq < bestSq) { bestSq = dSq; victim = e; }
                    }
                }
                Vec3 endPos = (victim != null) ? victim.position().add(0.0, 1.1, 0.0) : palmPos.add(lockedFwd.scale(24.0));
                Vec3 beamVec = endPos.subtract(palmPos);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SOUL_CHAIN,
                        palmPos, beamVec, 1.4f, 14);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_CLAW, 2.0f, 0.72f);

                if (victim != null) {
                    this.grabbed = true;
                    this.grabbedTargetId = victim.getUUID();
                    float dmg = boss.scaledDamage(NightmareKnightConfig.get().soulGraspDamage);
                    victim.hurt(level.damageSources().mobAttack(boss), dmg);
                }
            }
            // Kéo giật người chơi bay thẳng về trước mặt Knight trong tick 12..19!
            if (grabbed && grabbedTargetId != null && animTick >= 12.0 && animTick <= 20.0) {
                Entity e = level.getEntity(grabbedTargetId);
                if (e instanceof LivingEntity victim && victim.isAlive()) {
                    Vec3 dest = boss.position().add(lockedFwd.scale(5.2)).add(0.0, 0.6, 0.0);
                    Vec3 pull = dest.subtract(victim.position());
                    double dist = pull.length();
                    if (dist > 1.2) {
                        Vec3 vel = pull.normalize().scale(Math.min(2.2, dist * 0.48));
                        victim.setDeltaMovement(vel.x, Math.max(0.18, vel.y), vel.z);
                        victim.hurtMarked = true;
                    }
                }
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_SOUL_GRASP, NightmareKnightConfig.get().soulGraspCooldown);
            // Nếu đã chộp kéo người chơi thành công -> NỐI NGAY ĐÒN TRỌNG KIẾM GIÁNG ĐỈNH (Hit 3)!
            if (grabbed && target != null && target.isAlive() && boss.distanceTo(target) <= 15.0) {
                boss.facePositionImmediately(target.position());
                boss.recordUsedSkill(SkillState.MELEE_EXEC_SLAM);
                boss.startSkill(SkillState.MELEE_EXEC_SLAM);
                return;
            }
            completeRest(16, 8, 10, 6);
        }
    }

    // Skill 7: Lãnh Địa Hắc Ám (1.90s / 38t) — Dang rộng tay cánh, tim ngực bùng sáng -> đại vòng phép 18b + Darkness/Blindness 2s + vệt chém không gian!
    private static final class DarkDomainGoal extends BaseNightmareSkillGoal {
        private boolean unfolded = false;

        DarkDomainGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_DARK_DOMAIN); }

        @Override
        protected void onSkillStart() { this.unfolded = false; }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            if (animTick < 14.0) {
                faceTarget(target, 6.0f);
            }
            if (!unfolded && animTick >= 14.0) {
                unfolded = true;
                NightmareKnightConfig cfg = NightmareKnightConfig.get();
                double r = cfg.darkDomainRadius;
                boss.activateDarkDomain(boss.position(), cfg.darkDomainDurationTicks);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_FLAT_CIRCLE,
                        boss.position(), Vec3.ZERO, (float) r, cfg.darkDomainDurationTicks);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                        boss.position(), Vec3.ZERO, (float) r, 18);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_REALM, 2.4f, 0.65f);
                boss.triggerScaledShake(level, 40.0, 2.0f, 18);

                // Tạo hiệu ứng Darkness / Blindness nhẹ trong đúng 2 giây (40 ticks) cho mục tiêu trong 18b!
                AABB box = new AABB(boss.getX() - r, boss.getY() - 6.0, boss.getZ() - r,
                        boss.getX() + r, boss.getY() + 14.0, boss.getZ() + r);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    if (victim.distanceTo(boss) <= r) {
                        victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, cfg.darkDomainBlindnessTicks, 0, true, false, true));
                        victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, Math.max(20, cfg.darkDomainBlindnessTicks - 10), 0, true, false, true));
                    }
                }
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_DARK_DOMAIN, NightmareKnightConfig.get().darkDomainCooldown);
            completeRest(16, 8, 10, 6);
        }
    }

    // Skill 8: Tuyệt Kỹ Nhật Thực Ác Quỷ (Eclipse of the Fallen Knight — Phase 2 < 45% HP, 2.60s / 52t)
    private static final class EclipseGoal extends BaseNightmareSkillGoal {
        private Vec3 lockedFwd = new Vec3(0, 0, 1);
        private boolean chargeVfxSpawned = false;

        EclipseGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.SKILL_ECLIPSE); }

        @Override
        protected void onSkillStart() {
            this.chargeVfxSpawned = false;
            this.lockedFwd = horizontalForward(boss.getTarget());
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < timeline.lockAimTick()) {
                faceTarget(target, 7.5f);
                this.lockedFwd = horizontalForward(target);
            }
            if (!chargeVfxSpawned && animTick >= 10.0) {
                chargeVfxSpawned = true;
                Vec3 skyPos = boss.position().add(0.0, 26.0, 0.0);
                // Đại vòng phép 2D khổng lồ trên bầu trời + cột tụ năng lượng đỏ đen phóng dài gấp đôi lưỡi kiếm!
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_ECLIPSE_CHARGE,
                        skyPos, lockedFwd, 16.0f, 26);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_ULTIMATE, 2.6f, 0.65f);
                boss.triggerScaledShake(level, 56.0, 1.8f, 24);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.lockedFwd = horizontalForward(target);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLASH, 2.8f, 0.52f);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_SLAM, 2.6f, 0.55f);
                boss.triggerScaledShake(level, 64.0, 3.4f, 24);
                // Nhát chém ngang Nhật Thực Ác Quỷ quét sạch bán kính 22 blocks trước mặt!
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_ECLIPSE_CLEAVE,
                        boss.position().add(0.0, 3.0, 0.0), lockedFwd, 22.0f, 24);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                float dmg = boss.scaledDamage(NightmareKnightConfig.get().eclipseDamage);
                sweepFanWindow(level, 0, boss.position(), lockedFwd, 22.5, 98.0, dmg, 0.90, 2.10, true);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_ECLIPSE, NightmareKnightConfig.get().ultimateCooldownTicks);
            completeRest(24, 10, 18, 8);
        }
    }

    // =========================================================================
    // IV. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG (GUARD, PARRY & COUNTER)
    // =========================================================================

    // Guard 1: Khiên Cánh Ác Ma (1.60s / 32t) — Giảm 80% sát thương phía trước, phản 40% + đẩy bật 6 blocks!
    private static final class WingAegisGoal extends BaseNightmareSkillGoal {
        private boolean shieldSpawned = false;

        WingAegisGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.GUARD_WING_AEGIS); }

        @Override
        protected void onSkillStart() {
            this.shieldSpawned = false;
            boss.setSkillCooldown(SkillState.GUARD_WING_AEGIS, Math.max(240, NightmareKnightConfig.get().wingAegisCooldown));
        }

        @Override
        public void stop() {
            boss.setSkillCooldown(SkillState.GUARD_WING_AEGIS, Math.max(240, NightmareKnightConfig.get().wingAegisCooldown));
            super.stop();
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            faceTarget(target, 12.0f);
            boolean active = w.isActive(prevAnimTick, animTick);
            boss.setWingAegisWindowActive(active);

            if (!shieldSpawned && animTick >= 5.0) {
                shieldSpawned = true;
                Vec3 fwd = boss.horizontalLookDir();
                Vec3 shieldPos = boss.position().add(fwd.scale(4.2)).add(0.0, 4.4, 0.0);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_VERTICAL_CIRCLE,
                        shieldPos, fwd, 6.2f, 22);
                level.playSound(null, shieldPos.x, shieldPos.y, shieldPos.z,
                        SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.8f, 0.65f);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setWingAegisWindowActive(false);
            boss.setSkillCooldown(SkillState.GUARD_WING_AEGIS, Math.max(240, NightmareKnightConfig.get().wingAegisCooldown));
            completeRest(8, 4, 6, 4);
        }
    }

    // Parry 2: Đại Kiếm Gạt Đòn (0.85s / 17t) — Gạt văng vũ khí ("CLANG!") -> NỐI THẲNG HIT 4 TỐC ĐỘ +50% (1.5x)!
    private static final class ParryDeflectGoal extends BaseNightmareSkillGoal {
        private boolean chained = false;

        ParryDeflectGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.PARRY_DEFLECT); }

        @Override
        protected void onSkillStart() { this.chained = false; }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            Entity parryEnt = boss.getParryTargetUuid() != null ? level.getEntity(boss.getParryTargetUuid()) : target;
            LivingEntity aim = (parryEnt instanceof LivingEntity le && le.isAlive()) ? le : target;
            faceTarget(aim, 16.0f);

            // Ở tick 11 (cuối động tác xoay cổ tay) -> nối thẳng sang Hit 4 (Xuyên Tâm Ác Quỷ) với tốc độ +50% (1.5x)!
            if (!chained && animTick >= 11.0 && aim != null && aim.isAlive() && boss.distanceTo(aim) <= 18.0) {
                chained = true;
                boss.facePositionImmediately(aim.position());
                boss.recordUsedSkill(SkillState.MELEE_LUNGE_THRUST);
                boss.startSkill(SkillState.MELEE_LUNGE_THRUST, NightmareKnightConfig.get().parryCounterSpeedMult);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            completeRest(10, 4, 6, 4);
        }
    }

    // Counter 3: Bóng Ma Ác Mộng (0.95s / 19t) — Để lại hình nhân bóng đỏ mờ, dịch chuyển 8 blocks sau lưng -> NỐI NGAY HIT 1!
    private static final class ShadowCounterGoal extends BaseNightmareSkillGoal {
        private boolean vanished = false;
        private boolean teleported = false;
        private boolean chained = false;

        ShadowCounterGoal(NightmareKnightBossEntity boss) { super(boss, SkillState.COUNTER_SHADOW); }

        @Override
        protected void onSkillStart() {
            this.vanished = false;
            this.teleported = false;
            this.chained = false;
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target) {
            Entity tracked = boss.getShadowCounterTargetUuid() != null ? level.getEntity(boss.getShadowCounterTargetUuid()) : target;
            LivingEntity victim = (tracked instanceof LivingEntity le && le.isAlive()) ? le : target;

            if (!vanished && animTick >= 3.0) {
                vanished = true;
                boss.setShadowVanishInvulnerable(true);
                // Hình nhân khói/bóng đỏ mờ lưu ảnh tại vị trí cũ!
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SHADOW_AFTERIMAGE,
                        boss.position(), boss.horizontalLookDir(), 5.5f, 22);
                boss.playScaledSound(level, ModSounds.NIGHTMARE_REALM, 1.8f, 1.35f);
            }

            if (!teleported && animTick >= 9.0) {
                teleported = true;
                boss.setShadowVanishInvulnerable(false);
                if (victim != null && victim.isAlive()) {
                    // Dịch chuyển tức thời ra sau lưng người chơi đúng 8 blocks!
                    Vec3 look = victim.getLookAngle();
                    Vec3 lookH = new Vec3(look.x, 0.0, look.z);
                    Vec3 behindDir = lookH.lengthSqr() > 1e-4 ? lookH.normalize().scale(-1.0) : boss.horizontalLookDir().scale(-1.0);
                    Vec3 desired = victim.position().add(behindDir.scale(8.0));
                    Vec3 safe = AbstractGeoMythicBoss.findSafeLandingPosition(level, desired, boss.position(), 5);
                    boss.teleportTo(safe.x, safe.y, safe.z);
                    boss.facePositionImmediately(victim.position());
                    boss.snapSyncPrevAngles();
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                            safe, victim.position().subtract(safe), 7.5f, 10);
                    boss.playScaledSound(level, ModSounds.NIGHTMARE_SLASH, 1.8f, 1.15f);
                }
            }

            // Vừa hiện hình sau điểm mù (tick 12) -> tung ngay Hoành Tảo Ác Mộng (Hit 1)!
            if (!chained && teleported && animTick >= 12.0 && victim != null && victim.isAlive()) {
                chained = true;
                boss.facePositionImmediately(victim.position());
                boss.recordUsedSkill(SkillState.MELEE_WIDE_SWEEP);
                boss.startSkill(SkillState.MELEE_WIDE_SWEEP);
            }
        }

        @Override
        protected void onSkillFinish(ServerLevel level, LivingEntity target) {
            boss.setShadowVanishInvulnerable(false);
            completeRest(10, 4, 6, 4);
        }
    }

    // =========================================================================
    // V. SKILL SELECTOR — CHỌN CHIÊU THÔNG MINH THEO TẦM 2.5x & PHA 2
    // =========================================================================
    private static final class NightmareSkillSelectorGoal extends Goal {
        private final NightmareKnightBossEntity boss;
        private record Weighted(SkillState state, int weight) {}

        NightmareSkillSelectorGoal(NightmareKnightBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            if (!boss.isAlive() || boss.isSpawningIn() || boss.isTransitioningPhase() || boss.isRotationLocked()) return false;
            if (boss.getSkillState() != SkillState.IDLE || boss.getGlobalSkillRestTicks() > 0) return false;
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive() && boss.distanceTo(t) <= NightmareKnightConfig.get().detectionRadius;
        }

        @Override
        public boolean canContinueToUse() { return false; }

        @Override
        public void start() {
            LivingEntity t = boss.getTarget();
            if (t == null || !t.isAlive()) return;
            NightmareKnightConfig cfg = NightmareKnightConfig.get();
            double dist = boss.distanceTo(t);
            boolean p2 = boss.isInPhase2();
            double hpRatio = boss.getHealth() / Math.max(1.0f, boss.getMaxHealth());

            // 1. Ưu tiên tuyệt đối Tuyệt Kỹ Nhật Thực Ác Quỷ ở Phase 2 khi máu < 45%!
            if (p2 && hpRatio < cfg.ultimateHpThreshold && dist <= 24.0 && boss.isSkillReady(SkillState.SKILL_ECLIPSE)) {
                launch(SkillState.SKILL_ECLIPSE);
                return;
            }

            List<Weighted> pool = new ArrayList<>();

            // 2. Cận chiến Đại Kiếm (0 - 15 blocks): 6 nhịp combo + Guard Wing Aegis + Aerial Vault!
            if (dist <= 13.5) {
                SkillState nextComboHit = switch (boss.getMeleeComboCursor()) {
                    case 0 -> SkillState.MELEE_WIDE_SWEEP;
                    case 1 -> SkillState.MELEE_RISING_CLEAVE;
                    case 2 -> SkillState.MELEE_EXEC_SLAM;
                    case 3 -> SkillState.MELEE_LUNGE_THRUST;
                    case 4 -> SkillState.MELEE_WING_WHIRLWIND;
                    default -> SkillState.MELEE_DOOM_CROSS;
                };
                addIfReady(pool, nextComboHit, 38);
                addIfReady(pool, SkillState.MELEE_WIDE_SWEEP, 18);
                addIfReady(pool, SkillState.MELEE_EXEC_SLAM, 16);
                addIfReady(pool, SkillState.MELEE_WING_WHIRLWIND, 18);
                addIfReady(pool, SkillState.MELEE_DOOM_CROSS, 16);
                boolean recentlyHit = boss.hurtTime > 0
                        || (boss.getLastHurtByMobTimestamp() > 0 && (boss.tickCount - boss.getLastHurtByMobTimestamp()) <= 45);
                if (recentlyHit) {
                    addIfReady(pool, SkillState.GUARD_WING_AEGIS, 7);
                }
                addIfReady(pool, SkillState.AERIAL_VAULT, 8);
            }
            if (dist >= 4.0 && dist <= 15.5) {
                addIfReady(pool, SkillState.MELEE_LUNGE_THRUST, 20);
            }

            // 3. Tầm trung & áp sát (8 - 26 blocks): Lãnh Địa Hắc Ám, Xiềng Xích, Xung Kích, Giáng Thế!
            if (dist <= 19.0) {
                addIfReady(pool, SkillState.SKILL_DARK_DOMAIN, p2 ? 22 : 16);
            }
            if (dist >= 8.0 && dist <= 24.5) {
                addIfReady(pool, SkillState.SKILL_SOUL_GRASP, 22);
                addIfReady(pool, SkillState.SKILL_WING_CHARGE, 22);
            }
            if (dist >= 9.0 && dist <= 32.0) {
                addIfReady(pool, SkillState.SKILL_METEOR_SLAM, 22);
                addIfReady(pool, SkillState.SKILL_SWORD_RAIN, 22);
            }
            // 4. Tầm xa (10 - 38 blocks): Huyết Nguyệt Kiếm Khí (35b), Thập Tự Hủy Diệt (30b)!
            if (dist >= 10.0 && dist <= 36.0) {
                addIfReady(pool, SkillState.SKILL_CRESCENT_WAVE, 26);
                addIfReady(pool, SkillState.SKILL_CROSS_BARRAGE, 24);
            }

            if (pool.isEmpty()) return;
            int total = 0;
            for (Weighted w : pool) total += w.weight;
            int pick = boss.getRandom().nextInt(total);
            SkillState chosen = pool.get(0).state;
            for (Weighted w : pool) {
                pick -= w.weight;
                if (pick < 0) { chosen = w.state; break; }
            }
            launch(chosen);
        }

        private void launch(SkillState chosen) {
            boss.recordUsedSkill(chosen);
            boss.startSkill(chosen);
        }

        private void addIfReady(List<Weighted> pool, SkillState st, int weight) {
            if (!boss.isSkillReady(st)) return;
            if (boss.isBlockedByRepeatLimit(st)) return;
            pool.add(new Weighted(st, weight));
        }
    }

    // =========================================================================
    // VI. TRUY ĐUỔI MƯỢT + LƯỚT CÁNH ÁC MỘNG (`knight_wing_dash`) KHÔNG QUAY VÒNG
    // =========================================================================
    private static final class NightmareChaseGoal extends Goal {
        private final NightmareKnightBossEntity boss;
        private int pathRecalcTicks = 0;

        NightmareChaseGoal(NightmareKnightBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!boss.isAlive() || boss.isSpawningIn() || boss.isTransitioningPhase() || boss.isRotationLocked()) return false;
            if (boss.getSkillState() != SkillState.IDLE) return false;
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void stop() {
            boss.setWingDashing(false);
            boss.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity t = boss.getTarget();
            if (t == null || !t.isAlive()) {
                boss.setWingDashing(false);
                return;
            }
            double dist = boss.distanceTo(t);
            NightmareKnightConfig cfg = NightmareKnightConfig.get();

            if (dist <= 8.5) {
                boss.setWingDashing(false);
                boss.getNavigation().stop();
                boss.smoothRotateToward(t.position().subtract(boss.position()),
                        8.0f, (float) cfg.phase2TurnSpeedMultiplier);
                return;
            }

            // Khi tầm trung/xa (14..48b) và có tầm nhìn thẳng -> kích hoạt Lướt Cánh Ác Mộng (`knight_wing_dash`)!
            boolean hasLos = boss.hasLineOfSight(t);
            boolean wingDash = hasLos && dist >= 14.0 && dist <= 52.0;
            boss.setWingDashing(wingDash);
            double speedMod = wingDash ? cfg.wingDashSpeedMultiplier : 1.05;

            if (hasLos) {
                boss.getNavigation().stop();
                boss.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), speedMod);
            } else {
                if (--pathRecalcTicks <= 0) {
                    pathRecalcTicks = 12;
                    boss.getNavigation().moveTo(t, speedMod);
                }
            }
        }
    }
}

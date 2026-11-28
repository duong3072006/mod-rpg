package com.abyssalrpg.entity.mythic.cinder;

import com.abyssalrpg.config.CinderDragonConfig;
import com.abyssalrpg.entity.mythic.AbstractGeoMythicBoss;
import com.abyssalrpg.entity.mythic.CinderDragonBossEntity;
import com.abyssalrpg.entity.mythic.CinderDragonBossEntity.SkillState;
import com.abyssalrpg.item.DualBladeItem;
import com.abyssalrpg.item.ExcaliburItem;
import com.abyssalrpg.item.KatanaItem;
import com.abyssalrpg.network.CinderDragonVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Hệ thống AI chiến đấu tầm 2.5x cho Boss Cinder Dragon:
 * - II. 6 Đòn Đánh Thường (tầm 10–18 blocks, không điểm mù dưới cổ, chỉ vệt chém sắc nét không khói).
 * - III. 4 Kỹ Năng Đặc Biệt Anime với vòng phép thuật 2D kiểu Fairy Tail (tầm 18–40 blocks).
 * - IV. 3 Cơ Chế Đỡ Đòn & Phản Công (Thiết Dực Bích chặn 80% + phản đạn, Hắc Giác Gạt Kiếm -> Long Hàm Xé Xác 1.4x, Bạo Phong Bật Nhảy).
 * - V. 4 Chiêu Độc Quyền Phase 2 "Hỏa Long Vô Form" (Skyfall Inferno, Scorched Earth Beam, Cataclysm Wing Dive, Ashen Supernova).
 */
public final class CinderDragonSkillGoals {
    private CinderDragonSkillGoals() {}

    private record TargetGeom(double centerDist, double frontDist, double rearDist, double frontDot) {}

    private static TargetGeom measureTarget(CinderDragonBossEntity boss, LivingEntity target) {
        Vec3 toT = target.position().subtract(boss.position());
        double centerDist = Math.hypot(toT.x, toT.z);
        Vec3 fwd = boss.getBodyForwardHorizontal();
        double frontDot = centerDist > 1e-4 ? (toT.x * fwd.x + toT.z * fwd.z) / centerDist : 1.0;
        double frontDist = Math.hypot(target.getX() - boss.getFrontPawsWorldPos().x,
                target.getZ() - boss.getFrontPawsWorldPos().z);
        double rearDist = Math.hypot(target.getX() - boss.getRearAnchorWorldPos().x,
                target.getZ() - boss.getRearAnchorWorldPos().z);
        return new TargetGeom(centerDist, frontDist, rearDist, frontDot);
    }

    private static float turnMult(CinderDragonBossEntity boss) {
        return boss.hasEnteredPhase2() ? (float) CinderDragonConfig.get().phase2TurnSpeedMultiplier : 1.0f;
    }

    private static void breakShield(ServerLevel level, Player p) {
        if (p.isBlocking()) {
            p.getCooldowns().addCooldown(Items.SHIELD, 100);
            p.stopUsingItem();
            level.broadcastEntityEvent(p, (byte) 30);
            level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.5f, 0.9f);
        }
    }

    // =========================================================================
    // DI CHUYỂN (`dragon_walk`, `dragon_run`, `dragon_fly`)
    // =========================================================================
    public static final class DragonLocomotionGoal extends Goal {
        private final CinderDragonBossEntity boss;
        private int repathTicks = 0;
        private int flyApproachTicks = 0;
        private int flyCooldown = 140;
        private Vec3 flyDest = Vec3.ZERO;

        public DragonLocomotionGoal(CinderDragonBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive()
                    && !boss.isRotationLocked()
                    && !boss.isTransitioningPhase()
                    && !boss.hasPendingParryCounter()
                    && !boss.hasPendingGaleRepulse()
                    && boss.getSkillState() == SkillState.IDLE;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void stop() {
            boss.setRunning(false);
            if (flyApproachTicks > 0) {
                flyApproachTicks = 0;
                if (boss.isFlying() && boss.level() instanceof ServerLevel sl) {
                    Vec3 safe = AbstractGeoMythicBoss.findSafeLandingPosition(sl, boss.position(), boss.position(), 8);
                    boss.setPos(safe.x, safe.y, safe.z);
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.setFlying(false);
                }
            }
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            LivingEntity t = boss.getTarget();
            if (t == null) return;
            if (flyCooldown > 0) flyCooldown--;

            if (flyApproachTicks > 0) {
                tickFlyApproach(sl, t);
                return;
            }

            Vec3 toTarget = t.position().subtract(boss.position());
            boss.smoothRotateToward(toTarget, 8.0f, turnMult(boss));
            double dist = Math.hypot(toTarget.x, toTarget.z);
            double s = boss.getScaleRatio();

            // Quá xa (> 42b) -> bay áp sát
            if (dist > 42.0 * s && flyCooldown <= 0 && boss.onGround()) {
                this.flyApproachTicks = 44;
                this.flyCooldown = boss.scaleCooldown(240);
                Vec3 dir = new Vec3(toTarget.x, 0, toTarget.z).normalize();
                Vec3 desired = t.position().subtract(dir.scale(10.0 * s));
                this.flyDest = AbstractGeoMythicBoss.findSafeLandingPosition(sl, desired, t.position(), 8);
                boss.getNavigation().stop();
                boss.setRunning(false);
                boss.setFlying(true);
                return;
            }

            // Đã ở tầm cận chiến (<= 9.0b) -> giữ thế xoay người ra đòn thay vì đè lên đầu người chơi
            if (dist <= 9.0) {
                boss.getNavigation().stop();
                boss.setRunning(false);
                return;
            }

            boolean run = dist > 16.0 * s;
            boss.setRunning(run);
            double speedMult = run ? 1.50 : 1.05;

            if (--this.repathTicks <= 0) {
                this.repathTicks = run ? 6 : 10;
                if (!boss.getNavigation().moveTo(t, speedMult)) {
                    boss.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), speedMult);
                }
            }
        }

        private void tickFlyApproach(ServerLevel level, LivingEntity target) {
            flyApproachTicks--;
            double s = boss.getScaleRatio();
            double flyBoost = boss.hasEnteredPhase2() ? CinderDragonConfig.get().phase2SpeedMultiplier : 1.0;
            Vec3 goal = (flyApproachTicks > 14) ? this.flyDest.add(0, 9.5, 0) : this.flyDest;
            Vec3 dir = goal.subtract(boss.position());
            boss.smoothRotateToward(dir, 9.0f, turnMult(boss));
            double len = dir.length();
            if (len > 0.5) {
                boss.setDeltaMovement(dir.scale(Math.min(1.15 * s * Math.min(1.45, flyBoost), len * 0.24) / len));
            }
            if (flyApproachTicks <= 0 || (flyApproachTicks < 14 && boss.position().distanceToSqr(this.flyDest) < 9.0)) {
                boss.setPos(this.flyDest.x, this.flyDest.y, this.flyDest.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.setFlying(false);
                flyApproachTicks = 0;
                level.playSound(null, boss.blockPosition(), ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 2.4f, 0.72f);
            }
        }
    }

    // =========================================================================
    // LỚP CHA SKILL ĐỒNG BỘ 0-TICK VỚI DragonAttackTiming
    // =========================================================================
    private abstract static class TimedDragonSkillGoal extends Goal {
        protected final CinderDragonBossEntity boss;
        protected final SkillState state;
        protected final DragonAttackTiming.SkillTimeline timeline;
        protected double prevAnimTick = 0.0;
        protected double currAnimTick = 0.0;
        protected float lockedYawDeg = 0.0f;
        protected final Set<UUID> hitOnce = new HashSet<>();

        protected TimedDragonSkillGoal(CinderDragonBossEntity boss, SkillState state) {
            this.boss = boss;
            this.state = state;
            this.timeline = DragonAttackTiming.forSkill(state);
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        protected abstract boolean matchesCondition(LivingEntity target, TargetGeom geo);
        protected abstract int baseCooldown();
        protected abstract void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT);
        protected void onSkillStart(ServerLevel level, LivingEntity target) {}
        protected void onSkillEnd(ServerLevel level) {}
        protected boolean shouldFaceTargetDuringWindup() { return true; }

        @Override
        public boolean canUse() {
            if (!boss.canUseSkill(this.state)) return false;
            LivingEntity t = boss.getTarget();
            if (t == null || !t.isAlive()) return false;
            return matchesCondition(t, measureTarget(boss, t));
        }

        @Override
        public boolean canContinueToUse() {
            if (boss.isTransitioningPhase() || boss.hasPendingParryCounter() || boss.hasPendingGaleRepulse()) {
                return false;
            }
            return !boss.isRotationLocked()
                    && boss.isAlive()
                    && boss.getSkillState() == this.state
                    && this.currAnimTick < this.timeline.totalTicks();
        }

        @Override
        public void start() {
            this.prevAnimTick = 0.0;
            this.currAnimTick = 0.0;
            this.hitOnce.clear();
            boss.getNavigation().stop();
            boss.setRunning(false);
            boss.setActionSpeedMultiplier(1.0f);
            boss.setSkillState(this.state);
            LivingEntity t = boss.getTarget();
            if (t != null && shouldFaceTargetDuringWindup()) {
                Vec3 diff = t.position().subtract(boss.position());
                this.lockedYawDeg = AbstractGeoMythicBoss.wrapAngle(
                        (float) (Mth.atan2(diff.z, diff.x) * Mth.RAD_TO_DEG) - 90.0f);
            } else {
                this.lockedYawDeg = boss.yBodyRot;
            }
            if (boss.level() instanceof ServerLevel sl && t != null) {
                onSkillStart(sl, t);
            }
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            LivingEntity t = boss.getTarget();
            float speed = DragonAttackTiming.getAnimSpeed(
                    this.state, boss.hasEnteredPhase2(), boss.getActionSpeedMultiplier());
            this.prevAnimTick = this.currAnimTick;
            this.currAnimTick += speed;

            if (shouldFaceTargetDuringWindup() && t != null && t.isAlive() && this.currAnimTick <= this.timeline.lockAimTick()) {
                boss.smoothRotateToward(t.position().subtract(boss.position()), 10.5f, turnMult(boss));
                this.lockedYawDeg = boss.yBodyRot;
            }
            onSkillTick(sl, t, this.prevAnimTick, this.currAnimTick);
        }

        @Override
        public void stop() {
            if (boss.level() instanceof ServerLevel sl) {
                onSkillEnd(sl);
            }
            if (boss.getSkillState() == this.state) {
                boss.setSkillState(SkillState.IDLE);
            }
            boss.setActionSpeedMultiplier(1.0f);
            boss.setThroatEmissive(0.0f);
            if (this.state == SkillState.ASHEN_SUPERNOVA) {
                boss.markUltimateUsed();
            } else {
                boss.markSkillUsed(this.state, baseCooldown());
            }
        }

        protected Vec3 forwardFromLockedYaw() {
            double rad = this.lockedYawDeg * Mth.DEG_TO_RAD;
            return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
        }

        protected Vec3 aimTowardTarget(@Nullable LivingEntity target, Vec3 fallback) {
            return boss.horizontalAimToward(target, fallback);
        }

        protected void damageFan(ServerLevel level, Vec3 origin, Vec3 forward, double range,
                                 double halfAngleDeg, float dmg, double knockback, double knockUp,
                                 boolean uniqueHit, boolean breakShieldFlag) {
            damageFan(level, origin, forward, range, halfAngleDeg, dmg, knockback, knockUp, uniqueHit, breakShieldFlag, false);
        }

        protected void damageFan(ServerLevel level, Vec3 origin, Vec3 forward, double range,
                                 double halfAngleDeg, float dmg, double knockback, double knockUp,
                                 boolean uniqueHit, boolean breakShieldFlag, boolean resetIframes) {
            double cosLimit = Math.cos(Math.toRadians(halfAngleDeg));
            AABB box = new AABB(origin.x - range, origin.y - 4.0, origin.z - range,
                    origin.x + range, origin.y + 7.5, origin.z + range);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                if (uniqueHit && this.hitOnce.contains(p.getUUID())) continue;
                Vec3 toP = p.position().subtract(origin);
                double horiz = Math.hypot(toP.x, toP.z);
                if (horiz > range) continue;
                if (horiz > 2.8 && halfAngleDeg < 179.0) {
                    double dot = (toP.x * forward.x + toP.z * forward.z) / horiz;
                    if (dot < cosLimit) continue;
                }
                if (uniqueHit) this.hitOnce.add(p.getUUID());
                if (breakShieldFlag && p instanceof Player pl) breakShield(level, pl);
                if (resetIframes) p.invulnerableTime = 0;
                p.hurt(boss.damageSources().mobAttack(boss), dmg);
                if (knockback > 0.0 || knockUp > 0.0) {
                    Vec3 kb = horiz > 0.1 ? new Vec3(toP.x / horiz, 0, toP.z / horiz) : forward;
                    p.setDeltaMovement(p.getDeltaMovement().add(kb.x * knockback, knockUp, kb.z * knockback));
                    p.hurtMarked = true;
                }
            }
        }

        /** Hitbox hình hộp định hướng (OBB phẳng) kích thước width × height × length tính từ origin theo hướng forward! */
        protected boolean damageOrientedBox(ServerLevel level, Vec3 origin, Vec3 forward,
                                            double width, double height, double length,
                                            float dmg, double knockback, double knockUp, boolean uniqueHit) {
            double halfW = width * 0.5;
            Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
            double bound = Math.max(length, width) + 2.5;
            AABB box = new AABB(origin.x - bound, origin.y - 2.5, origin.z - bound,
                    origin.x + bound, origin.y + height + 2.5, origin.z + bound);
            boolean hitAny = false;
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                if (uniqueHit && this.hitOnce.contains(p.getUUID())) continue;
                Vec3 rel = p.position().subtract(origin);
                double fwdProj = rel.x * forward.x + rel.z * forward.z;
                double sideProj = Math.abs(rel.x * right.x + rel.z * right.z);
                double dy = p.getY() - origin.y;
                if (fwdProj < -3.0 || fwdProj > length || sideProj > halfW || dy < -2.5 || dy > height) continue;
                if (uniqueHit) this.hitOnce.add(p.getUUID());
                hitAny = true;
                p.hurt(boss.damageSources().mobAttack(boss), dmg);
                if (knockback > 0.0 || knockUp > 0.0) {
                    p.setDeltaMovement(p.getDeltaMovement().add(forward.x * knockback, knockUp, forward.z * knockback));
                    p.hurtMarked = true;
                }
            }
            return hitAny;
        }

        protected void damageRadius(ServerLevel level, Vec3 center, double radius, float dmg,
                                    double knockback, double knockUp, boolean groundOnly, boolean unparryableMagic) {
            AABB box = new AABB(center.x - radius, center.y - 3.5, center.z - radius,
                    center.x + radius, center.y + 6.5, center.z + radius);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                if (Math.hypot(p.getX() - center.x, p.getZ() - center.z) > radius) continue;
                if (groundOnly && !p.onGround() && (p.getY() - center.y) > 1.5) continue;
                if (unparryableMagic) {
                    com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                            p.hurt(boss.damageSources().mobAttack(boss), dmg));
                } else {
                    p.hurt(boss.damageSources().mobAttack(boss), dmg);
                }
                if (knockback > 0.0 || knockUp > 0.0) {
                    Vec3 away = p.position().subtract(center);
                    double h = Math.max(0.1, Math.hypot(away.x, away.z));
                    p.setDeltaMovement(p.getDeltaMovement().add((away.x / h) * knockback, knockUp, (away.z / h) * knockback));
                    p.hurtMarked = true;
                }
            }
        }

        protected void damageRadiusFire(ServerLevel level, Vec3 center, double radius, float dmg,
                                        double knockback, double knockUp, boolean groundOnly, boolean ignite) {
            AABB box = new AABB(center.x - radius, center.y - 3.5, center.z - radius,
                    center.x + radius, center.y + 6.5, center.z + radius);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                if (Math.hypot(p.getX() - center.x, p.getZ() - center.z) > radius) continue;
                if (groundOnly && !p.onGround() && (p.getY() - center.y) > 1.5) continue;
                com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                        p.hurt(boss.damageSources().mobAttack(boss), dmg));
                if (ignite) p.igniteForSeconds(4);
                if (knockback > 0.0 || knockUp > 0.0) {
                    Vec3 away = p.position().subtract(center);
                    double h = Math.max(0.1, Math.hypot(away.x, away.z));
                    p.setDeltaMovement(p.getDeltaMovement().add((away.x / h) * knockback, knockUp, (away.z / h) * knockback));
                    p.hurtMarked = true;
                }
            }
        }

        protected boolean hasLineOfSight(ServerLevel level, Vec3 from, Vec3 to) {
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
            return hit.getType() == HitResult.Type.MISS;
        }
    }

    // =========================================================================
    // IV. HỆ THỐNG 3 KIỂU ĐỠ ĐÒN & PHẢN CÔNG (3 CLEAR GUARD MECHANICS)
    // =========================================================================

    /** 1. Hắc Giác Gạt Kiếm (`parry_horn_cross` 0.25s -> nối thẳng Long Hàm Xé Xác nhanh hơn 1.4x!). */
    public static final class ParryHornCrossGoal extends Goal {
        private final CinderDragonBossEntity boss;
        private int stage = 0; // 0 = 0.00-0.25s (5t) horn deflect, 1 = 1.4x Long Hàm Xé Xác
        private double currT = 0.0;
        private UUID attackerId = null;
        private boolean hitDone = false;

        public ParryHornCrossGoal(CinderDragonBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean canUse() { return boss.hasPendingParryCounter(); }

        @Override
        public boolean canContinueToUse() {
            if (!boss.isAlive() || boss.isRotationLocked() || boss.isTransitioningPhase()) return false;
            if (stage == 0) return currT < 5.0;
            return currT < DragonAttackTiming.forSkill(SkillState.ATTACK_PREDATOR_BITE).totalTicks();
        }

        @Override
        public void start() {
            this.attackerId = boss.consumePendingParryCounter();
            this.stage = 0;
            this.currT = 0.0;
            this.hitDone = false;
            boss.getNavigation().stop();
            boss.setRunning(false);
            boss.setActionSpeedMultiplier(1.0f);
            boss.setSkillState(SkillState.PARRY_HORN_CROSS);
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            LivingEntity t = resolveTarget(sl);
            if (t != null) boss.smoothRotateToward(t.position().subtract(boss.position()), 16.0f, turnMult(boss));

            if (stage == 0) {
                this.currT += 1.0;
                if (this.currT >= 5.0) {
                    // 0.25s -> nối thẳng Long Hàm Xé Xác (Basic Attack 3) nhanh hơn 1.4x!
                    this.stage = 1;
                    this.currT = 0.0;
                    this.hitDone = false;
                    boss.setActionSpeedMultiplier(CinderDragonConfig.get().parryCounterSpeedMultiplier);
                    boss.setSkillState(SkillState.ATTACK_PREDATOR_BITE);
                    sl.playSound(null, boss.blockPosition(), ModSounds.CINDER_BITE, SoundSource.HOSTILE, 2.6f, 1.10f);
                }
                return;
            }

            this.currT += DragonAttackTiming.getAnimSpeed(
                    SkillState.ATTACK_PREDATOR_BITE, boss.hasEnteredPhase2(), boss.getActionSpeedMultiplier());
            if (!this.hitDone && this.currT >= 10.0) {
                this.hitDone = true;
                Vec3 fwd = boss.horizontalAimToward(t, boss.getBodyForwardHorizontal());
                Vec3 origin = boss.position();
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().predatorBiteDamage);
                // Hộp 9.6×8.0×20.5 phủ từ ngực đến trước mõm, aim thẳng vào mục tiêu & lan rộng!
                Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
                AABB box = new AABB(origin.x - 21.0, boss.getY() - 2.5, origin.z - 21.0,
                        origin.x + 21.0, boss.getY() + 8.5, origin.z + 21.0);
                boolean hitAny = false;
                for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    Vec3 rel = p.position().subtract(origin);
                    double fp = rel.x * fwd.x + rel.z * fwd.z;
                    double sp = Math.abs(rel.x * right.x + rel.z * right.z);
                    if (fp >= -3.0 && fp <= 20.5 && sp <= 4.8) {
                        hitAny = true;
                        p.hurt(boss.damageSources().mobAttack(boss), dmg);
                        p.setDeltaMovement(p.getDeltaMovement().add(right.x * 1.15, 0.42, right.z * 1.15));
                        p.hurtMarked = true;
                    }
                }
                if (hitAny) {
                    Vec3 jawPos = boss.getMouthFlameWorldPos();
                    ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_PREDATOR_BITE_RING,
                            new Vec3(jawPos.x, boss.getY() + 1.8, jawPos.z), fwd, 5.7f, boss.isEnragedVisual());
                }
            }
        }

        private LivingEntity resolveTarget(ServerLevel sl) {
            if (attackerId != null) {
                Entity e = sl.getEntity(attackerId);
                if (e instanceof LivingEntity le && le.isAlive()) return le;
            }
            return boss.getTarget();
        }

        @Override
        public void stop() {
            boss.setActionSpeedMultiplier(1.0f);
            if (boss.getSkillState() == SkillState.PARRY_HORN_CROSS
                    || boss.getSkillState() == SkillState.ATTACK_PREDATOR_BITE) {
                boss.setSkillState(SkillState.IDLE);
            }
        }
    }

    /** 2. Bạo Phong Bật Nhảy (`evade_gale_repulse` 1.10s = 22t): sóng 12b đẩy văng 10b + nhảy lùi 14b trên không! */
    public static final class EvadeGaleRepulseGoal extends Goal {
        private final CinderDragonBossEntity boss;
        private int ticks = 0;
        private Vec3 backDir = Vec3.ZERO;

        public EvadeGaleRepulseGoal(CinderDragonBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean canUse() { return boss.hasPendingGaleRepulse(); }

        @Override
        public boolean canContinueToUse() {
            return boss.isAlive() && !boss.isRotationLocked() && !boss.isTransitioningPhase() && ticks < 22;
        }

        @Override
        public void start() {
            boss.consumePendingGaleRepulse();
            this.ticks = 0;
            boss.getNavigation().stop();
            boss.setRunning(false);
            boss.setActionSpeedMultiplier(1.0f);
            boss.setSkillState(SkillState.EVADE_GALE_REPULSE);

            LivingEntity t = boss.getTarget();
            Vec3 away = (t != null) ? boss.position().subtract(t.position()) : boss.getBodyForwardHorizontal().scale(-1.0);
            Vec3 horiz = new Vec3(away.x, 0.0, away.z);
            this.backDir = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : boss.getBodyForwardHorizontal().scale(-1.0);
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            ticks++;
            LivingEntity t = boss.getTarget();
            if (t != null && t.isAlive()) {
                boss.smoothRotateToward(t.position().subtract(boss.position()), 14.0f, turnMult(boss));
            }

            // 0.25s (5t): Bung mạnh hai cánh -> sóng xung kích tròn màu đỏ nhạt r=12b đẩy người chơi ra xa 10b + rồng bật lùi 14b!
            if (ticks == 5) {
                double repulseRad = 12.0;
                AABB box = new AABB(boss.getX() - repulseRad, boss.getY() - 3.0, boss.getZ() - repulseRad,
                        boss.getX() + repulseRad, boss.getY() + 7.0, boss.getZ() + repulseRad);
                for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    double h = Math.hypot(p.getX() - boss.getX(), p.getZ() - boss.getZ());
                    if (h <= repulseRad) {
                        Vec3 out = h > 0.1
                                ? new Vec3((p.getX() - boss.getX()) / h, 0.0, (p.getZ() - boss.getZ()) / h)
                                : boss.getBodyForwardHorizontal();
                        // Đẩy văng ra xa ~10 blocks!
                        p.setDeltaMovement(out.x * 2.55, 0.62, out.z * 2.55);
                        p.hurtMarked = true;
                    }
                }

                // Rồng nhảy lùi 14 blocks trên không trung (5..17t = 12t)
                boss.setDeltaMovement(backDir.x * 1.55, 0.85, backDir.z * 1.55);
                boss.hurtMarked = true;
                sl.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_FLAP, SoundSource.HOSTILE, 3.2f, 0.74f);
                ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_GALE_REPULSE_RING,
                        boss.position().add(0, 0.25, 0), Vec3.ZERO, 12.0f, boss.isEnragedVisual());
            } else if (ticks > 5 && ticks <= 16) {
                boss.setDeltaMovement(backDir.x * 1.15, boss.getDeltaMovement().y, backDir.z * 1.15);
                boss.hurtMarked = true;
            }
        }

        @Override
        public void stop() {
            if (boss.getSkillState() == SkillState.EVADE_GALE_REPULSE) {
                boss.setSkillState(SkillState.IDLE);
            }
        }
    }

    /** 3. Thiết Dực Bích (`guard_aegis_wing`, 1.80s = 36t): vòng phép Fairy Tail 5b trước cánh, chặn 80% melee + phản đạn! */
    public static final class AegisWingGuardGoal extends Goal {
        private final CinderDragonBossEntity boss;
        private int holdTicks = 0;

        public AegisWingGuardGoal(CinderDragonBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!boss.canUseSkill(SkillState.GUARD_AEGIS_WING) || boss.isFlying()) return false;
            LivingEntity t = boss.getTarget();
            if (t == null || !t.isAlive()) return false;
            if (!(boss.level() instanceof ServerLevel sl)) return false;

            TargetGeom geo = measureTarget(boss, t);
            if (geo.frontDot <= CinderDragonConfig.get().aegisWingDotThreshold) return false;

            // Đạn đang bay tới
            AABB scan = boss.getBoundingBox().inflate(24.0);
            List<Projectile> incoming = sl.getEntitiesOfClass(Projectile.class, scan,
                    p -> p.isAlive() && p.getOwner() != boss && p.getDeltaMovement().lengthSqr() > 0.04);
            for (Projectile proj : incoming) {
                Vec3 toBoss = boss.position().add(0, 3.5, 0).subtract(proj.position()).normalize();
                if (proj.getDeltaMovement().normalize().dot(toBoss) > 0.25) {
                    return true;
                }
            }
            if (t instanceof Player p) {
                ItemStack main = p.getMainHandItem();
                boolean holdingRanged = main.getItem() instanceof BowItem
                        || main.getItem() instanceof CrossbowItem
                        || main.getItem() instanceof TridentItem;
                boolean chargingBigSkill = p.isUsingItem() && !main.is(Items.SHIELD);
                boolean holdingRelic = main.getItem() instanceof ExcaliburItem
                        || main.getItem() instanceof KatanaItem
                        || main.getItem() instanceof DualBladeItem;
                // Người chơi tấn công từ xa (> 12 blocks) hoặc đang tụ lực chiêu lớn (Excalibur/cung/nỏ)!
                return chargingBigSkill
                        || (geo.centerDist > 12.0 && (holdingRanged || holdingRelic) && boss.getRandom().nextFloat() < 0.22f);
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            if (boss.isTransitioningPhase() || boss.hasPendingParryCounter() || boss.hasPendingGaleRepulse()) {
                return false;
            }
            return boss.isAlive() && !boss.isRotationLocked()
                    && boss.getSkillState() == SkillState.GUARD_AEGIS_WING
                    && holdTicks < CinderDragonConfig.get().aegisWingDurationTicks;
        }

        @Override
        public void start() {
            this.holdTicks = 0;
            boss.getNavigation().stop();
            boss.setRunning(false);
            boss.setActionSpeedMultiplier(1.0f);
            boss.setSkillState(SkillState.GUARD_AEGIS_WING);
            if (boss.level() instanceof ServerLevel sl) {
                sl.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_FLAP, SoundSource.HOSTILE, 2.2f, 0.72f);
                sendShieldCircle(sl);
            }
        }

        @Override
        public void tick() {
            holdTicks++;
            LivingEntity t = boss.getTarget();
            if (t != null && t.isAlive()) {
                boss.smoothRotateToward(t.position().subtract(boss.position()), 12.0f, turnMult(boss));
            }
            if (boss.level() instanceof ServerLevel sl && holdTicks == 18) {
                sendShieldCircle(sl);
            }
        }

        private void sendShieldCircle(ServerLevel sl) {
            Vec3 fwd = boss.getBodyForwardHorizontal();
            Vec3 pos = boss.getChestFrontWorldPos().add(fwd.scale(4.8 * boss.getScaleRatio()));
            ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_AEGIS_SHIELD_CIRCLE,
                    pos, fwd, 5.0f, boss.isEnragedVisual());
        }

        @Override
        public void stop() {
            if (boss.getSkillState() == SkillState.GUARD_AEGIS_WING) {
                boss.setSkillState(SkillState.IDLE);
            }
            boss.markSkillUsed(SkillState.GUARD_AEGIS_WING, CinderDragonConfig.get().aegisWingCooldown);
        }
    }

    // =========================================================================
    // II. BỘ 6 ĐÒN ĐÁNH VẬT LÝ THƯỜNG (TẦM & HITBOX ĐÃ TĂNG ×1.5 LẦN!)
    // =========================================================================

    /** 1. Trảo Huyết Trảm (`attack_crimson_claw`, 0.95s): 0–16.5b phía trước; quạt 130° r=16.5b; 3 vệt cào đỏ tươi! */
    public static final class CrimsonClawGoal extends TimedDragonSkillGoal {
        private boolean hitDone = false;

        public CrimsonClawGoal(CinderDragonBossEntity boss) { super(boss, SkillState.ATTACK_CRIMSON_CLAW); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.frontDot > 0.20 && Math.min(geo.centerDist, geo.frontDist) <= 16.5;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().crimsonClawCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.hitDone = false;
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_SWEEP, SoundSource.HOSTILE, 2.2f, 1.04f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (!hitDone && currT >= 10.0) {
                hitDone = true;
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(target.position().subtract(boss.position()), 22.0f, turnMult(boss));
                }
                Vec3 fwd = aimTowardTarget(target, forwardFromLockedYaw());
                Vec3 origin = boss.position();
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().crimsonClawDamage);
                // Quạt 136° (halfAngle = 68°), bán kính 16.5 blocks aim trực tiếp mục tiêu & lan rộng!
                damageFan(level, origin, fwd, 16.5, 68.0, dmg, 0.85, 0.30, true, false);
                level.playSound(null, origin.x, origin.y, origin.z, ModSounds.CINDER_BITE, SoundSource.HOSTILE, 2.2f, 1.10f);
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_CRIMSON_CLAW,
                        origin.add(fwd.scale(5.0)).add(0, 2.2, 0), fwd, 16.5f, boss.isEnragedVisual());
            }
        }
    }

    /** 2. Liên Hoàn Song Trảo (`attack_twin_claw_cross`, 0.95s): 0–16.5b chính diện; 2 nhịp chém chữ X rộng 16.5b! */
    public static final class TwinClawCrossGoal extends TimedDragonSkillGoal {
        private boolean hit1Done = false;
        private boolean hit2Done = false;

        public TwinClawCrossGoal(CinderDragonBossEntity boss) { super(boss, SkillState.ATTACK_TWIN_CLAW_CROSS); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.frontDot > 0.35 && Math.min(geo.centerDist, geo.frontDist) <= 16.5;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().twinClawCrossCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.hit1Done = false;
            this.hit2Done = false;
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_SWEEP, SoundSource.HOSTILE, 2.2f, 1.10f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            Vec3 origin = boss.position();
            float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().twinClawCrossDamage);
            if (!hit1Done && currT >= 8.0) {
                hit1Done = true;
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(target.position().subtract(boss.position()), 22.0f, turnMult(boss));
                }
                Vec3 fwd = aimTowardTarget(target, forwardFromLockedYaw());
                this.hitOnce.clear();
                damageFan(level, origin, fwd, 16.5, 65.0, dmg, 0.55, 0.20, true, false, false);
                level.playSound(null, origin.x, origin.y, origin.z, ModSounds.CINDER_WING_SWEEP, SoundSource.HOSTILE, 2.4f, 1.05f);
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_TWIN_CLAW_X,
                        origin.add(fwd.scale(5.5)).add(0, 2.4, 0), new Vec3(fwd.x, 0.0, fwd.z), 16.5f, boss.isEnragedVisual());
            }
            if (!hit2Done && currT >= 12.0) {
                hit2Done = true;
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(target.position().subtract(boss.position()), 24.0f, turnMult(boss));
                }
                Vec3 fwd = aimTowardTarget(target, forwardFromLockedYaw());
                this.hitOnce.clear();
                // Xóa i-frame nhịp 1 để nhát chém thứ 2 của chữ X luôn gây đủ sát thương!
                damageFan(level, origin, fwd, 16.5, 65.0, dmg, 1.05, 0.34, true, false, true);
                level.playSound(null, origin.x, origin.y, origin.z, ModSounds.CINDER_BITE, SoundSource.HOSTILE, 2.5f, 0.92f);
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_TWIN_CLAW_X,
                        origin.add(fwd.scale(5.5)).add(0, 2.4, 0), new Vec3(fwd.x, 1.0, fwd.z), 16.5f, boss.isEnragedVisual());
            }
        }
    }

    /** 3. Long Hàm Xé Xác (`attack_predator_bite`, 0.95s): 0–20.5b phía trước; hộp 10.0×8.0×20.5b aim thẳng mục tiêu! */
    public static final class PredatorBiteGoal extends TimedDragonSkillGoal {
        private boolean hitDone = false;

        public PredatorBiteGoal(CinderDragonBossEntity boss) { super(boss, SkillState.ATTACK_PREDATOR_BITE); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.frontDot > 0.40 && geo.centerDist >= 3.0 && geo.centerDist <= 20.25;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().predatorBiteCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.hitDone = false;
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_AMBIENT, SoundSource.HOSTILE, 2.2f, 0.88f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (!hitDone && currT >= 10.0) {
                hitDone = true;
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(target.position().subtract(boss.position()), 24.0f, turnMult(boss));
                }
                Vec3 fwd = aimTowardTarget(target, forwardFromLockedYaw());
                Vec3 origin = boss.position();
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().predatorBiteDamage);
                // Hộp 10.0×8.0×20.5 phủ trọn từ sát ngực đến trước mõm, aim trực tiếp mục tiêu!
                boolean hitAny = damageOrientedBox(level, origin, fwd,
                        10.0, 8.0, 20.5, dmg, 1.10, 0.36, true);
                level.playSound(null, boss.getMouthFlameWorldPos().x, boss.getY() + 2.0, boss.getMouthFlameWorldPos().z,
                        ModSounds.CINDER_BITE, SoundSource.HOSTILE, 2.8f, 0.82f);
                if (hitAny) {
                    Vec3 jawPos = boss.getMouthFlameWorldPos();
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_PREDATOR_BITE_RING,
                            new Vec3(jawPos.x, boss.getY() + 1.8, jawPos.z), fwd, 5.7f, boss.isEnragedVisual());
                }
            }
        }
    }

    /** 4. Quét Đuôi Bán Nguyệt (`attack_crescent_tail`, 1.00s): 0–24b; cung 210° bán kính 24b aim thẳng mục tiêu! */
    public static final class CrescentTailGoal extends TimedDragonSkillGoal {
        private boolean vfxFired = false;
        private Vec3 sweepDir = new Vec3(0.0, 0.0, -1.0);

        public CrescentTailGoal(CinderDragonBossEntity boss) { super(boss, SkillState.ATTACK_CRESCENT_TAIL); }
        @Override protected boolean shouldFaceTargetDuringWindup() { return false; }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.frontDot < 0.25 && geo.centerDist <= 24.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().crescentTailCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.vfxFired = false;
            this.sweepDir = aimTowardTarget(target, forwardFromLockedYaw().scale(-1.0));
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_SWEEP, SoundSource.HOSTILE, 2.5f, 0.72f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (currT >= 10.0 && currT <= 15.0) {
                Vec3 origin = boss.position();
                if (!vfxFired) {
                    vfxFired = true;
                    this.sweepDir = aimTowardTarget(target, forwardFromLockedYaw().scale(-1.0));
                    level.playSound(null, origin.x, origin.y, origin.z, ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 2.8f, 0.78f);
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_CRESCENT_TAIL,
                            origin.add(0, 0.6, 0), this.sweepDir, 24.0f, boss.isEnragedVisual());
                }
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().crescentTailDamage);
                // Vòng cung 210° (halfAngle = 105°), bán kính 24.0 blocks aim thẳng mục tiêu & lan rộng!
                damageFan(level, origin, this.sweepDir, 24.0, 105.0, dmg, 1.50, 0.52, true, false);
            }
        }
    }

    /** 5. Thiết Vĩ Giáng Thiên (`attack_meteor_tail_slam`, 1.05s): đập đuôi aim thẳng vào vị trí mục tiêu (3–27b), r=10.5b! */
    public static final class MeteorTailSlamGoal extends TimedDragonSkillGoal {
        private boolean hitDone = false;

        public MeteorTailSlamGoal(CinderDragonBossEntity boss) { super(boss, SkillState.ATTACK_METEOR_TAIL_SLAM); }
        @Override protected boolean shouldFaceTargetDuringWindup() { return false; }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.frontDot < -0.10 && geo.centerDist >= 7.5 && geo.centerDist <= 27.75;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().meteorTailSlamCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.hitDone = false;
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_AMBIENT, SoundSource.HOSTILE, 2.2f, 0.72f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (!hitDone && currT >= 12.0) {
                hitDone = true;
                Vec3 slamDir = aimTowardTarget(target, forwardFromLockedYaw().scale(-1.0));
                double slamDist = 18.0;
                double impactY = boss.getY();
                if (target != null && target.isAlive()) {
                    double td = Math.hypot(target.getX() - boss.getX(), target.getZ() - boss.getZ());
                    slamDist = Mth.clamp(td, 3.0, 27.0);
                    impactY = target.getY();
                }
                Vec3 impactPos = new Vec3(
                        boss.getX() + slamDir.x * slamDist,
                        impactY,
                        boss.getZ() + slamDir.z * slamDist);
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().meteorTailSlamDamage);
                // Vùng tròn bán kính 10.5 blocks tại điểm đập, gây sát thương lan toàn bộ mục tiêu!
                damageRadius(level, impactPos, 10.5, dmg, 1.05, 0.52, false, false);
                level.playSound(null, impactPos.x, impactPos.y, impactPos.z, ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 3.0f, 0.68f);
                if (CinderDragonConfig.get().enableFootstepShake) {
                    ModNetworking.sendShakeNearby(level, impactPos, 54.0, 1.9f, 14);
                }
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_STRAIGHT_TAIL_CRACK,
                        impactPos, slamDir, 10.5f, boss.isEnragedVisual());
            }
        }
    }

    /** 6. Toái Giác Hất Tung (`attack_skyward_horn_toss`, 0.95s): 0–16b sát trước đầu; hộp 10.5×9.0×16.0b; hất tung! */
    public static final class SkywardHornTossGoal extends TimedDragonSkillGoal {
        private boolean hitDone = false;

        public SkywardHornTossGoal(CinderDragonBossEntity boss) { super(boss, SkillState.ATTACK_SKYWARD_HORN_TOSS); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.frontDot > 0.35 && Math.min(geo.centerDist, geo.frontDist) <= 15.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().skywardHornTossCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.hitDone = false;
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_AMBIENT, SoundSource.HOSTILE, 2.2f, 0.72f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (!hitDone && currT >= 10.0) {
                hitDone = true;
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(target.position().subtract(boss.position()), 24.0f, turnMult(boss));
                }
                Vec3 fwd = aimTowardTarget(target, forwardFromLockedYaw());
                Vec3 origin = new Vec3(boss.getX(), boss.getY(), boss.getZ());
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().skywardHornTossDamage);
                // Hộp 10.5×9.0×16.0 aim thẳng mục tiêu, hất tung ~8 blocks (motionY = +1.28)!
                damageOrientedBox(level, origin, fwd, 10.5, 9.0, 16.0, dmg, 0.55, 1.28, true);
                level.playSound(null, boss.getX() + fwd.x * 6.5, boss.getY() + 2.0, boss.getZ() + fwd.z * 6.5,
                        ModSounds.CINDER_BITE, SoundSource.HOSTILE, 2.6f, 0.86f);
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_HORN_CRESCENT_UP,
                        origin.add(fwd.scale(7.5)).add(0, 2.6, 0), fwd, 10.5f, boss.isEnragedVisual());
            }
        }
    }

    // =========================================================================
    // III. BỘ 4 KỸ NĂNG ĐẶC BIỆT ANIME (VÒNG PHÉP FAIRY TAIL 2D & TẦM 2.5x!)
    // =========================================================================

    /** 1. Hỏa Long Hống (`skill_crimson_roar`, Phase 2 ONLY — 2.80s): 12–38b; 3 vòng phép Fairy Tail + luồng lửa UV-Scrolling 40b × 6b! */
    public static final class CrimsonRoarGoal extends TimedDragonSkillGoal {
        private int lastBucket = -1;
        private int lastVfxStep = -1;
        private boolean circlesSpawned = false;
        private float lockedPitchDy = -0.06f;

        public CrimsonRoarGoal(CinderDragonBossEntity boss) { super(boss, SkillState.SKILL_CRIMSON_ROAR); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return boss.hasEnteredPhase2() && !boss.isFlying()
                    && geo.centerDist >= 6.0 && geo.centerDist <= 38.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().crimsonRoarCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.lastBucket = -1;
            this.lastVfxStep = -1;
            this.circlesSpawned = false;
            this.lockedPitchDy = computeLevelPitchDy(target);
            boss.setThroatEmissive(1.0f);
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_ROAR, SoundSource.HOSTILE, 2.8f, 0.82f);
        }

        private float computeLevelPitchDy(@Nullable LivingEntity target) {
            if (target == null) return -0.05f;
            Vec3 mouth = boss.getMouthFlameWorldPos();
            double horiz = Math.max(8.0, Math.hypot(target.getX() - mouth.x, target.getZ() - mouth.z));
            double dy = (target.getY() + 1.1 - mouth.y) / horiz;
            return (float) Mth.clamp(dy, -0.18, 0.10);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (currT < 17.0) {
                boss.setThroatEmissive(1.0f);
                if (target != null && target.isAlive()) {
                    this.lockedPitchDy = computeLevelPitchDy(target);
                }
                boss.setBreathSweepState(this.lockedYawDeg, -35.0f, this.lockedPitchDy);
                if (!circlesSpawned && currT >= 10.0) {
                    circlesSpawned = true;
                    Vec3 mouth = boss.getMouthFlameWorldPos();
                    Vec3 dir = boss.getMouthFlameDirection();
                    // 3 vòng phép 2D kiểu Fairy Tail cách mõm 3 blocks (4.0b, 2.8b, 1.8b)!
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_ROAR_CIRCLES,
                            mouth.add(dir.scale(3.0)), dir, 4.0f, boss.isEnragedVisual());
                }
                return;
            }
            if (currT <= 47.0) {
                boss.setThroatEmissive(1.0f);
                float progress = (float) Mth.clamp((currT - 17.0) / 30.0, 0.0, 1.0);
                float sweepDeg = Mth.lerp(progress, -35.0f, +35.0f);
                boss.setBreathSweepState(this.lockedYawDeg, sweepDeg, this.lockedPitchDy);
                Vec3 mouth = boss.getMouthFlameWorldPos();
                Vec3 dir = boss.getMouthFlameDirection();
                double beamLen = 40.0;
                double beamHalfWidth = 3.0;

                if (prevT < 17.0) {
                    level.playSound(null, boss.blockPosition(), ModSounds.CINDER_BEAM_FIRE, SoundSource.HOSTILE, 3.4f, 0.78f);
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_ROAR_CIRCLES,
                            mouth.add(dir.scale(3.0)), dir, 4.0f, boss.isEnragedVisual());
                }

                // Cập nhật hướng luồng lửa UV-Scrolling mỗi 2 tick để quét mượt từ mõm rồng xuyên qua 3 vòng phép Fairy Tail!
                int vfxStep = (int) Math.floor((currT - 17.0) / 2.0);
                if (vfxStep > this.lastVfxStep) {
                    this.lastVfxStep = vfxStep;
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_ROAR_BEAM,
                            mouth.add(dir.scale(1.2)), dir, (float) beamLen, boss.isEnragedVisual());
                }

                // Sát thương, tàn lửa tối giản (0 khói!) & đốt cháy mặt đất tạm thời dọc luồng lửa mỗi 3 tick!
                int bucket = (int) Math.floor((currT - 17.0) / 3.0);
                if (bucket > this.lastBucket) {
                    this.lastBucket = bucket;
                    float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().crimsonRoarTickDamage);
                    Vec3 end = mouth.add(dir.scale(beamLen));
                    AABB box = new AABB(mouth, end).inflate(beamHalfWidth + 1.0);
                    for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                        Vec3 eye = p.position().add(0, 1.0, 0);
                        Vec3 rel = eye.subtract(mouth);
                        double proj = rel.dot(dir);
                        if (proj < 0.0 || proj > beamLen) continue;
                        Vec3 closest = mouth.add(dir.scale(proj));
                        if (closest.distanceTo(eye) <= beamHalfWidth && hasLineOfSight(level, mouth, eye)) {
                            com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                                    p.hurt(boss.damageSources().mobAttack(boss), dmg));
                            p.igniteForSeconds(4);
                            p.setDeltaMovement(p.getDeltaMovement().add(dir.x * 0.52, 0.16, dir.z * 0.52));
                            p.hurtMarked = true;
                        }
                    }
                    boss.spawnBreathEmbersAndIgniteGround(level, mouth, dir, beamLen, beamHalfWidth, true);
                    if (bucket % 3 == 0) {
                        ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_ROAR_CIRCLES,
                                mouth.add(dir.scale(3.0)), dir, 4.0f, boss.isEnragedVisual());
                    }
                }
            } else {
                boss.setThroatEmissive(Math.max(0.0f, (float) (1.0 - (currT - 47.0) / 9.0)));
            }
        }

        @Override
        protected void onSkillEnd(ServerLevel level) {
            boss.setBreathSweepState(this.lockedYawDeg, 0.0f, -0.05f);
            boss.setThroatEmissive(0.0f);
        }
    }

    /** 2. Trọng Lực Diệt Long (`skill_abyssal_gravity`, 1.50s): 0–18b; đại ma pháp trận 2D Fairy Tail 2->18b hất tung! */
    public static final class AbyssalGravityGoal extends TimedDragonSkillGoal {
        private boolean slammed = false;

        public AbyssalGravityGoal(CinderDragonBossEntity boss) { super(boss, SkillState.SKILL_ABYSSAL_GRAVITY); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.centerDist <= 18.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().abyssalGravityCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.slammed = false;
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_ROAR, SoundSource.HOSTILE, 2.8f, 0.72f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (!slammed && currT >= 18.0) {
                slammed = true;
                Vec3 center = new Vec3(boss.getFrontPawsWorldPos().x, boss.getY(), boss.getFrontPawsWorldPos().z);
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().abyssalGravityDamage);
                // Sóng xung kích bán kính 18 blocks hất tung toàn bộ kẻ địch trong vùng phép!
                damageRadius(level, center, 18.0, dmg, 1.15, 1.05, false, true);
                level.playSound(null, center.x, center.y, center.z, ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 3.6f, 0.64f);
                if (CinderDragonConfig.get().enableFootstepShake) {
                    ModNetworking.sendShakeNearby(level, center, 76.0, 2.6f, 20);
                }
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_GRAVITY_SLAM_CIRCLE,
                        center, Vec3.ZERO, 18.0f, boss.isEnragedVisual());
            }
        }
    }

    /** 3. Diệt Long Tinh Quang Trận (`skill_eternal_starfall`, Phase 2 ONLY — 2.30s): 15–40b; 7 vòng phép 2D trên không -> phóng 7 Tia Lửa (EternalFlareStreakEntity)! */
    public static final class EternalStarfallGoal extends TimedDragonSkillGoal {
        private Vec3 startGround = Vec3.ZERO;
        private Vec3 hoverPos = Vec3.ZERO;
        private boolean circlesSummoned = false;

        public EternalStarfallGoal(CinderDragonBossEntity boss) { super(boss, SkillState.SKILL_ETERNAL_STARFALL); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return boss.hasEnteredPhase2() && !boss.isFlying() && geo.centerDist <= 42.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().eternalStarfallCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.circlesSummoned = false;
            this.startGround = boss.position();
            double hoverY = Math.min(level.getMaxBuildHeight() - 14, this.startGround.y + 8.0);
            for (int dy = 4; dy <= 12; dy += 2) {
                if (!level.getBlockState(boss.blockPosition().above(dy)).isAir()) {
                    hoverY = Math.min(hoverY, boss.getY() + Math.max(4.0, dy - 3.0));
                    break;
                }
            }
            this.hoverPos = new Vec3(this.startGround.x, hoverY, this.startGround.z);
            boss.setFlying(true, true);
            boss.setThroatEmissive(1.0f);
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_FLAP, SoundSource.HOSTILE, 3.0f, 0.74f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (currT < 12.0) {
                // 0.00-0.60s: bay lên lơ lửng cao 8 blocks
                boss.setDeltaMovement(this.hoverPos.subtract(boss.position()).scale(0.32));
            } else if (currT <= 36.0) {
                boss.setDeltaMovement(this.hoverPos.subtract(boss.position()).scale(0.18));
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(target.position().subtract(boss.position()), 10.0f, turnMult(boss));
                }
                if (!this.circlesSummoned) {
                    this.circlesSummoned = true;
                    level.playSound(null, boss.blockPosition(), ModSounds.CINDER_ULTIMATE, SoundSource.HOSTILE, 3.2f, 0.86f);
                    Vec3 zoneCenter = (target != null && target.isAlive()) ? target.position() : this.startGround;
                    float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().eternalStarfallSpearDamage);

                    // 7 vòng phép 2D nhỏ kiểu Fairy Tail trên không quanh rồng (cao 12 blocks, r=2.5b),
                    // sau 0.6s (12t) tụ lực bắn liên tiếp 7 mũi lao đỏ rực xuống vùng 22 blocks quanh mục tiêu!
                    for (int i = 0; i < 7; i++) {
                        double ang = (Math.PI * 2.0 * i) / 7.0 + boss.yBodyRot * Mth.DEG_TO_RAD;
                        double ringR = 11.5;
                        Vec3 skyCirclePos = new Vec3(
                                boss.getX() + Math.cos(ang) * ringR,
                                this.startGround.y + 12.0,
                                boss.getZ() + Math.sin(ang) * ringR);

                        // Điểm rơi phân bố sắc nét quanh vị trí người chơi trong vùng mưa lao bán kính 22b (mũi 0 ngắm thẳng!)
                        double targetR = (i == 0) ? 0.5 : (4.5 + boss.getRandom().nextDouble() * 14.5);
                        double tAng = (Math.PI * 2.0 * i) / 6.0 + boss.getRandom().nextDouble() * 0.5;
                        Vec3 rawGround = new Vec3(
                                zoneCenter.x + Math.cos(tAng) * targetR,
                                zoneCenter.y,
                                zoneCenter.z + Math.sin(tAng) * targetR);
                        Vec3 groundPos = AbstractGeoMythicBoss.findSafeLandingPosition(level, rawGround, zoneCenter, 6);

                        ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_STARFALL_CIRCLE,
                                skyCirclePos, Vec3.ZERO, 2.5f, boss.isEnragedVisual());
                        // Sau 0.6s (12t) + lệch 2t mỗi tia lửa -> phóng thực thể EternalFlareStreakEntity xuống mặt đất!
                        boss.addPendingStarfallSpear(skyCirclePos, groundPos, EternalFlareStreakEntity.IMPACT_RADIUS, dmg, 12 + i * 2, 0);
                    }
                }
            } else {
                // 1.80-2.30s: đáp nhẹ xuống đất
                Vec3 toGround = this.startGround.subtract(boss.position());
                boss.setDeltaMovement(toGround.scale(0.35));
                if (currT >= 44.0 || toGround.lengthSqr() < 2.5) {
                    boss.setPos(this.startGround.x, this.startGround.y, this.startGround.z);
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.setFlying(false, false);
                }
            }
        }

        @Override
        protected void onSkillEnd(ServerLevel level) {
            if (boss.isFlying()) {
                Vec3 safe = AbstractGeoMythicBoss.findSafeLandingPosition(level, this.startGround, this.startGround, 8);
                boss.setPos(safe.x, safe.y, safe.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.setFlying(false, false);
            }
        }
    }

    /** 4. Huyết Dực Xung Kích (`skill_crimson_blitz`, 1.65s): 15–35b; vòng phóng 6b -> lướt 32b rộng 14b + 2 dải lụa đỏ! */
    public static final class CrimsonBlitzGoal extends TimedDragonSkillGoal {
        private Vec3 blitzDir = Vec3.ZERO;

        public CrimsonBlitzGoal(CinderDragonBossEntity boss) { super(boss, SkillState.SKILL_CRIMSON_BLITZ); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return !boss.isFlying() && geo.frontDot > 0.10 && geo.centerDist >= 8.0 && geo.centerDist <= 38.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().crimsonBlitzCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            boss.setThroatEmissive(boss.hasEnteredPhase2() ? 0.85f : 0.0f);
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_ROAR, SoundSource.HOSTILE, 2.6f, 0.78f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            if (prevT < 12.0 && currT >= 12.0) {
                this.blitzDir = forwardFromLockedYaw();
                level.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_SWEEP, SoundSource.HOSTILE, 3.2f, 0.72f);
                // Ngay trước ngực lúc xuất phát: 1 vòng phép 2D thẳng đứng (bán kính 6 blocks) làm bệ phóng!
                Vec3 launchPos = boss.getChestFrontWorldPos().add(this.blitzDir.scale(2.5));
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_BLITZ_LAUNCH_CIRCLE,
                        launchPos, this.blitzDir, 6.0f, boss.isEnragedVisual());
            }
            if (currT >= 12.0 && currT <= 26.0) {
                // Lướt 32 blocks trong 14 ticks (~2.28 blocks/tick)!
                double dashSpeed = 2.28;
                boss.setDeltaMovement(this.blitzDir.x * dashSpeed, boss.getDeltaMovement().y, this.blitzDir.z * dashSpeed);
                boss.hurtMarked = true;

                // Bề rộng lưỡi cánh 14 blocks (halfWidth = 7.0b)!
                float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().crimsonBlitzDamage);
                Vec3 origin = boss.position();
                damageOrientedBox(level, origin, this.blitzDir, 14.0, 6.5, 9.0, dmg, 1.55, 0.45, true);

                // 2 dải lụa ánh sáng đỏ rực kéo dọc hai đầu cánh suốt quá trình lướt!
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_BLITZ_WING_RIBBON,
                        boss.getLeftWingTipWorldPos(), this.blitzDir, 5.2f, boss.isEnragedVisual());
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_BLITZ_WING_RIBBON,
                        boss.getRightWingTipWorldPos(), this.blitzDir, 5.2f, boss.isEnragedVisual());
            } else if (currT > 26.0 && currT <= 33.0) {
                // Phanh gấp trượt nhẹ 0.35s
                Vec3 vel = boss.getDeltaMovement();
                boss.setDeltaMovement(vel.x * 0.62, vel.y, vel.z * 0.62);
                boss.hurtMarked = true;
            }
        }
    }

    // =========================================================================
    // V. PHASE 2 "HỎA LONG VÔ FORM": 4 CHIÊU ĐỘC QUYỀN (KHÔNG GỌI LÍNH, KHÔNG SÉT)
    // =========================================================================

    public static final class SkyfallInfernoGoal extends TimedDragonSkillGoal {
        private Vec3 startGround = Vec3.ZERO;
        private Vec3 strafeStart = Vec3.ZERO;
        private Vec3 strafeEnd = Vec3.ZERO;
        private Vec3 strafeDir = new Vec3(0, 0, 1);
        private Vec3 landPos = Vec3.ZERO;
        private int lastVfxTick = -1;
        private int lastStrafeBucket = -1;
        private boolean streamStarted = false;
        private boolean landed = false;

        public SkyfallInfernoGoal(CinderDragonBossEntity boss) { super(boss, SkillState.SKYFALL_INFERNO); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return boss.hasEnteredPhase2() && !boss.isFlying() && geo.centerDist <= 44.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().skyfallInfernoCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.lastVfxTick = -1;
            this.lastStrafeBucket = -1;
            this.streamStarted = false;
            this.landed = false;
            this.startGround = boss.position();
            Vec3 tPos = target.position();
            Vec3 fwd = tPos.subtract(this.startGround);
            Vec3 dir = fwd.horizontalDistanceSqr() > 1.0 ? new Vec3(fwd.x, 0, fwd.z).normalize() : forwardFromLockedYaw();
            this.strafeDir = dir;

            double s = boss.getScaleRatio();
            double cruiseY = Math.min(level.getMaxBuildHeight() - 12, tPos.y + Mth.clamp(16.0 * s, 14.0, 18.0));
            for (int dy = 4; dy <= 18; dy += 2) {
                if (!level.getBlockState(boss.blockPosition().above(dy)).isAir()) {
                    cruiseY = Math.min(cruiseY, boss.getY() + Math.max(4.0, dy - 3.5));
                    break;
                }
            }
            this.strafeStart = new Vec3(tPos.x - dir.x * 20.0 * s, cruiseY, tPos.z - dir.z * 20.0 * s);
            this.strafeEnd = new Vec3(tPos.x + dir.x * 20.0 * s, cruiseY, tPos.z + dir.z * 20.0 * s);
            this.landPos = AbstractGeoMythicBoss.findSafeLandingPosition(
                    level, tPos.add(dir.scale(12.0 * s)), this.startGround, 12);

            boss.setFlying(true, false);
            boss.setThroatEmissive(1.0f);
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_ROAR, SoundSource.HOSTILE, 3.2f, 0.74f);
            ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_SKYFALL_STRIP,
                    new Vec3(tPos.x, tPos.y + 0.08, tPos.z), dir, (float) (22.0 * s), true);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            double s = boss.getScaleRatio();
            if (currT < 20.0) {
                Vec3 toStart = this.strafeStart.subtract(boss.position());
                boss.setDeltaMovement(toStart.scale(0.16));
                boss.smoothRotateToward(this.strafeEnd.subtract(this.strafeStart), 12.0f, 1.25f);
                if (((int) currT) % 7 == 0 && ((int) prevT) != ((int) currT)) {
                    Vec3 midG = new Vec3(0.5 * (this.strafeStart.x + this.strafeEnd.x),
                            this.landPos.y + 0.08, 0.5 * (this.strafeStart.z + this.strafeEnd.z));
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_SKYFALL_STRIP,
                            midG, this.strafeDir, (float) (22.0 * s), true);
                }
            } else if (currT <= 72.0) {
                double u = Mth.clamp((currT - 20.0) / 52.0, 0.0, 1.0);
                Vec3 desired = this.strafeStart.lerp(this.strafeEnd, u);
                boss.setDeltaMovement(desired.subtract(boss.position()).scale(0.45));
                boss.smoothRotateToward(this.strafeEnd.subtract(this.strafeStart), 12.0f, 1.25f);

                // 1 đường khạc lửa liên tục không ngắt quãng từ đầu đến cuối tuyến bay (`currT = 22..70`)!
                if (currT >= 22.0 && currT <= 70.0) {
                    Vec3 mouth = boss.getMouthFlameWorldPos();
                    Vec3 aimGround = new Vec3(
                            boss.getX() + this.strafeDir.x * (6.0 * s),
                            this.landPos.y,
                            boss.getZ() + this.strafeDir.z * (6.0 * s));
                    Vec3 toGround = aimGround.subtract(mouth);
                    double bLen = Math.max(12.0, toGround.length() + 2.5);
                    Vec3 bDir = toGround.normalize();

                    int curTickInt = (int) Math.floor(currT);
                    if (curTickInt > this.lastVfxTick) {
                        this.lastVfxTick = curTickInt;
                        if (!this.streamStarted) {
                            this.streamStarted = true;
                            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_BEAM_FIRE, SoundSource.HOSTILE, 3.2f, 0.78f);
                            ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_ROAR_CIRCLES,
                                    mouth.add(bDir.scale(2.6)), bDir, 3.6f, true);
                        }
                        // Cập nhật mỗi tick để luồng lửa UV-Scrolling bám chặt mõm rồng thành 1 dải lửa liền mạch!
                        ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_ROAR_BEAM,
                                mouth.add(bDir.scale(1.0)), bDir, (float) bLen, true);
                        if (curTickInt % 2 == 0) {
                            boss.spawnBreathEmbersAndIgniteGround(level, mouth, bDir, bLen, 3.0 * s, true);
                        }
                        if (curTickInt % 12 == 0) {
                            level.playSound(null, aimGround.x, aimGround.y, aimGround.z,
                                    ModSounds.CINDER_BREATH, SoundSource.HOSTILE, 2.4f, 0.74f);
                            ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_ROAR_CIRCLES,
                                    mouth.add(bDir.scale(2.6)), bDir, 3.6f, true);
                        }
                    }

                    // Sát thương lửa & vệt cháy liên tục dọc đường quét (mỗi 3 ticks)
                    int bucket = (int) Math.floor((currT - 22.0) / 3.0);
                    if (bucket > this.lastStrafeBucket) {
                        this.lastStrafeBucket = bucket;
                        float tickDmg = boss.scaleSkillDamage(CinderDragonConfig.get().skyfallInfernoTickDamage * 0.72f);
                        damageRadiusFire(level, aimGround, 6.2 * s, tickDmg, 0.18, 0.14, false, true);
                        boss.addFirePatch(aimGround, (float) (4.6 * s), 85,
                                boss.scaleSkillDamage(CinderDragonConfig.get().firePatchTickDamage));
                    }
                }
            } else if (!this.landed) {
                Vec3 toLand = this.landPos.subtract(boss.position());
                boss.setDeltaMovement(toLand.scale(0.32));
                if (currT >= 80.0 || toLand.lengthSqr() < 4.0) {
                    this.landed = true;
                    boss.setPos(this.landPos.x, this.landPos.y, this.landPos.z);
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.setFlying(false, false);
                    float landDmg = boss.scaleSkillDamage(CinderDragonConfig.get().skyfallLandingDamage);
                    double landRad = 11.5 * s;
                    damageRadiusFire(level, this.landPos, landRad, landDmg, 1.05, 0.70, false, true);
                    level.playSound(null, boss.blockPosition(), ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 3.2f, 0.72f);
                    if (CinderDragonConfig.get().enableFootstepShake) {
                        ModNetworking.sendShakeNearby(level, boss.position(), 64.0 * s, 2.3f, 18);
                    }
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_DIVE_IMPACT,
                            this.landPos, Vec3.ZERO, (float) landRad, true);
                }
            }
        }

        @Override
        protected void onSkillEnd(ServerLevel level) {
            if (boss.isFlying()) {
                Vec3 safe = AbstractGeoMythicBoss.findSafeLandingPosition(level, this.landPos, this.startGround, 8);
                boss.setPos(safe.x, safe.y, safe.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.setFlying(false, false);
            }
        }
    }

    public static final class ScorchedEarthBeamGoal extends TimedDragonSkillGoal {
        private Vec3 lockedBeamDir = new Vec3(0, 0, 1);
        private int lastBeamBucket = -1;
        private boolean beamSpawned = false;

        public ScorchedEarthBeamGoal(CinderDragonBossEntity boss) { super(boss, SkillState.SCORCHED_EARTH_BEAM); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            double s = boss.getScaleRatio();
            // Không bao giờ dùng Scorched Earth Breath khi địch đứng quá sát (< 18 blocks)!
            return boss.hasEnteredPhase2() && !boss.isFlying()
                    && geo.centerDist >= 18.0 && geo.centerDist <= 46.0 * s;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().scorchedBeamCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.lastBeamBucket = -1;
            this.beamSpawned = false;
            boss.setThroatEmissive(1.0f);
            this.lockedBeamDir = target.position().add(0, 1.0, 0).subtract(boss.getMouthFlameWorldPos()).normalize();
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_BEAM_CHARGE, SoundSource.HOSTILE, 3.0f, 0.78f);
            ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_BEAM_CHARGE,
                    boss.getMouthFlameWorldPos(), this.lockedBeamDir, 42.0f * boss.getScaleRatio(), true);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            boss.setThroatEmissive(1.0f);
            double s = boss.getScaleRatio();
            double len = 42.0 * s;
            Vec3 mouth = boss.getMouthFlameWorldPos();
            if (currT <= 22.0 && target != null && target.isAlive()) {
                this.lockedBeamDir = target.position().add(0, 1.0, 0).subtract(mouth).normalize();
            }
            if (currT < 26.0) {
                if (((int) currT) % 6 == 0 && ((int) prevT) != ((int) currT)) {
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_BEAM_CHARGE,
                            mouth, this.lockedBeamDir, (float) len, true);
                }
                return;
            }
            if (currT <= 48.0) {
                if (!this.beamSpawned) {
                    this.beamSpawned = true;
                    level.playSound(null, boss.blockPosition(), ModSounds.CINDER_BEAM_FIRE, SoundSource.HOSTILE, 3.4f, 0.74f);
                    if (CinderDragonConfig.get().enableFootstepShake) {
                        ModNetworking.sendShakeNearby(level, boss.position(), 72.0 * s, 2.1f, 20);
                    }
                }
                int bucket = (int) Math.floor((currT - 26.0) / 4.0);
                if (bucket > this.lastBeamBucket) {
                    this.lastBeamBucket = bucket;
                    float tickDmg = boss.scaleSkillDamage(CinderDragonConfig.get().scorchedBeamTickDamage);
                    double beamRadius = 3.0 * s;
                    AABB box = new AABB(mouth, mouth.add(this.lockedBeamDir.scale(len))).inflate(beamRadius + 0.6);
                    for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                        Vec3 rel = p.position().add(0, 1.0, 0).subtract(mouth);
                        double proj = rel.dot(this.lockedBeamDir);
                        if (proj < 0.0 || proj > len) continue;
                        Vec3 closest = mouth.add(this.lockedBeamDir.scale(proj));
                        if (closest.distanceTo(p.position().add(0, 1.0, 0)) <= beamRadius && hasLineOfSight(level, mouth, closest)) {
                            com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                                    p.hurt(boss.damageSources().mobAttack(boss), tickDmg));
                            p.igniteForSeconds(5);
                        }
                    }
                    boss.spawnBreathEmbersAndIgniteGround(level, mouth, this.lockedBeamDir, len, beamRadius, true);
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_BEAM_STREAM,
                            mouth.add(this.lockedBeamDir.scale(1.2)), this.lockedBeamDir, (float) len, true);
                }
            }
        }
    }

    public static final class CataclysmWingDiveGoal extends TimedDragonSkillGoal {
        private Vec3 startGround = Vec3.ZERO;
        private Vec3 hoverPoint = Vec3.ZERO;
        private Vec3 lockedImpact = Vec3.ZERO;
        private boolean impacted = false;
        private boolean wave2Fired = false;

        public CataclysmWingDiveGoal(CinderDragonBossEntity boss) { super(boss, SkillState.CATACLYSM_WING_DIVE); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            return boss.hasEnteredPhase2() && !boss.isFlying() && geo.centerDist <= 42.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().cataclysmDiveCooldown; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.impacted = false;
            this.wave2Fired = false;
            this.startGround = boss.position();
            this.lockedImpact = AbstractGeoMythicBoss.findSafeLandingPosition(level, target.position(), this.startGround, 8);
            double s = boss.getScaleRatio();
            double peakY = Math.min(level.getMaxBuildHeight() - 10, this.startGround.y + Mth.clamp(16.5 * s, 14.0, 18.0));
            for (int dy = 4; dy <= 18; dy += 2) {
                if (!level.getBlockState(boss.blockPosition().above(dy)).isAir()) {
                    peakY = Math.min(peakY, boss.getY() + Math.max(4.0, dy - 3.5));
                    break;
                }
            }
            this.hoverPoint = new Vec3(this.startGround.x, peakY, this.startGround.z);
            boss.setFlying(true, true);
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_WING_FLAP, SoundSource.HOSTILE, 3.0f, 0.74f);
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            double s = boss.getScaleRatio();
            if (currT < 22.0) {
                boss.setDeltaMovement(this.hoverPoint.subtract(boss.position()).scale(0.20));
            } else if (currT < 46.0) {
                boss.setDeltaMovement(this.hoverPoint.subtract(boss.position()).scale(0.15));
                if (currT <= 34.0 && target != null && target.isAlive()) {
                    this.lockedImpact = AbstractGeoMythicBoss.findSafeLandingPosition(level, target.position(), this.startGround, 8);
                }
                boss.smoothRotateToward(this.lockedImpact.subtract(boss.position()), 14.0f, 1.25f);
                if (((int) currT) % 6 == 0 && ((int) prevT) != ((int) currT)) {
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_DIVE_TARGET,
                            this.lockedImpact, Vec3.ZERO, (float) (11.0 * s), true);
                }
            } else if (!this.impacted) {
                Vec3 toImp = this.lockedImpact.subtract(boss.position());
                boss.setDeltaMovement(toImp.scale(0.45));
                if (currT >= 52.0 || toImp.lengthSqr() < 4.5) {
                    this.impacted = true;
                    boss.setPos(this.lockedImpact.x, this.lockedImpact.y, this.lockedImpact.z);
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.setFlying(false, false);
                    float impactDmg = boss.scaleSkillDamage(CinderDragonConfig.get().cataclysmDiveDamage);
                    double impRad = 11.0 * s;
                    damageRadiusFire(level, this.lockedImpact, impRad, impactDmg, 1.20, 0.90, false, true);
                    level.playSound(null, boss.blockPosition(), ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 3.4f, 0.72f);
                    if (CinderDragonConfig.get().enableFootstepShake) {
                        ModNetworking.sendShakeNearby(level, boss.position(), 76.0 * s, 2.7f, 22);
                    }
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_DIVE_IMPACT,
                            this.lockedImpact, Vec3.ZERO, (float) impRad, true);
                }
            } else if (!this.wave2Fired && currT >= 58.0) {
                this.wave2Fired = true;
                float waveDmg = boss.scaleSkillDamage(CinderDragonConfig.get().cataclysmWaveDamage);
                double waveRad = 20.5 * s;
                damageRadiusFire(level, this.lockedImpact, waveRad, waveDmg, 0.95, 0.55, true, true);
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_DIVE_IMPACT,
                        this.lockedImpact, Vec3.ZERO, (float) waveRad, true);
            }
        }

        @Override
        protected void onSkillEnd(ServerLevel level) {
            if (boss.isFlying()) {
                Vec3 safe = AbstractGeoMythicBoss.findSafeLandingPosition(level, this.lockedImpact, this.startGround, 8);
                boss.setPos(safe.x, safe.y, safe.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.setFlying(false, false);
            }
        }
    }

    public static final class AshenSupernovaGoal extends TimedDragonSkillGoal {
        private final List<Vec3> emberSpots = new ArrayList<>();
        private boolean burstFired = false;
        private boolean embers1Fired = false;
        private boolean embers2Fired = false;

        public AshenSupernovaGoal(CinderDragonBossEntity boss) { super(boss, SkillState.ASHEN_SUPERNOVA); }

        @Override
        protected boolean matchesCondition(LivingEntity target, TargetGeom geo) {
            if (!boss.hasEnteredPhase2() || boss.isFlying()) return false;
            float hpRatio = boss.getHealth() / Math.max(1.0f, boss.getMaxHealth());
            return hpRatio <= CinderDragonConfig.get().ultimateHpThreshold && geo.centerDist <= 40.0;
        }

        @Override protected int baseCooldown() { return CinderDragonConfig.get().ultimateCooldownTicks; }

        @Override
        protected void onSkillStart(ServerLevel level, LivingEntity target) {
            this.burstFired = false;
            this.embers1Fired = false;
            this.embers2Fired = false;
            this.emberSpots.clear();
            boss.setThroatEmissive(1.0f);
            double s = boss.getScaleRatio();
            level.playSound(null, boss.blockPosition(), ModSounds.CINDER_ULTIMATE, SoundSource.HOSTILE, 3.6f, 0.74f);
            if (CinderDragonConfig.get().enableFootstepShake) {
                ModNetworking.sendShakeNearby(level, boss.position(), 92.0 * s, 1.5f, 40);
            }
            for (int i = 0; i < 6; i++) {
                double ang = (Math.PI * 2.0 * i) / 6.0 + boss.getRandom().nextDouble() * 0.4;
                double r = (12.0 + boss.getRandom().nextDouble() * 14.0) * s;
                Vec3 raw = boss.position().add(Math.cos(ang) * r, 0.0, Math.sin(ang) * r);
                this.emberSpots.add(AbstractGeoMythicBoss.findSafeLandingPosition(level, raw, boss.position(), 5));
            }
        }

        @Override
        protected void onSkillTick(ServerLevel level, LivingEntity target, double prevT, double currT) {
            boss.setThroatEmissive(1.0f);
            double s = boss.getScaleRatio();
            if (currT < 44.0) {
                if (((int) currT) % 8 == 0 && ((int) prevT) != ((int) currT)) {
                    ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_SUPERNOVA_CHARGE,
                            boss.position().add(0, 0.08, 0), Vec3.ZERO, (float) (23.0 * s), true);
                }
                if (((int) currT) == 36 && ((int) prevT) < 36) {
                    for (Vec3 sp : this.emberSpots) {
                        ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_EMBER_TARGET,
                                sp, Vec3.ZERO, (float) (5.0 * s), true);
                    }
                }
            } else if (!this.burstFired && currT >= 46.0) {
                this.burstFired = true;
                float burstDmg = boss.scaleSkillDamage(CinderDragonConfig.get().ashenSupernovaDamage);
                double burstRad = 23.5 * s;
                damageRadiusFire(level, boss.position(), burstRad, burstDmg, 1.45, 1.00, false, true);
                level.playSound(null, boss.blockPosition(), ModSounds.CINDER_ROAR, SoundSource.HOSTILE, 3.8f, 0.72f);
                if (CinderDragonConfig.get().enableFootstepShake) {
                    ModNetworking.sendShakeNearby(level, boss.position(), 108.0 * s, 3.0f, 30);
                }
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_SUPERNOVA_BURST,
                        boss.position().add(0, 0.12, 0), Vec3.ZERO, (float) burstRad, true);
            } else if (!this.embers1Fired && currT >= 56.0) {
                this.embers1Fired = true;
                detonateEmbers(level, 0, 3);
            } else if (!this.embers2Fired && currT >= 66.0) {
                this.embers2Fired = true;
                detonateEmbers(level, 3, 6);
            }
        }

        private void detonateEmbers(ServerLevel level, int from, int to) {
            float dmg = boss.scaleSkillDamage(CinderDragonConfig.get().ashenEmberDropDamage);
            double s = boss.getScaleRatio();
            for (int i = from; i < Math.min(to, this.emberSpots.size()); i++) {
                Vec3 sp = this.emberSpots.get(i);
                damageRadiusFire(level, sp, 5.2 * s, dmg, 0.70, 0.45, false, true);
                boss.addFirePatch(sp, (float) (4.2 * s), 75,
                        boss.scaleSkillDamage(CinderDragonConfig.get().firePatchTickDamage));
                level.playSound(null, sp.x, sp.y, sp.z, ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 2.2f, 0.78f);
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_EMBER_IMPACT,
                        sp, Vec3.ZERO, (float) (5.2 * s), true);
            }
        }
    }
}

package com.abyssalrpg.entity.mythic.cyclops;

import com.abyssalrpg.entity.mythic.CyclopsWardenBossEntity;
import com.abyssalrpg.entity.mythic.CyclopsWardenBossEntity.SkillState;
import com.abyssalrpg.entity.mythic.cyclops.CyclopsAttackTiming.HitWindow;
import com.abyssalrpg.entity.mythic.cyclops.CyclopsAttackTiming.SkillTimeline;
import com.abyssalrpg.network.CyclopsVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * Hệ thống AI Combo 4 nhịp, 3 Kỹ năng vòng phép Fairy Tail cam đỏ & 2 Cơ chế Đỡ Đòn – Phản Công
 * cho Mini-Boss Cyclops Warden (tầm kích hoạt mở rộng 2.5x, đồng bộ 0.00-tick với animation).
 */
public final class CyclopsSkillGoals {
    private CyclopsSkillGoals() {}

    public static void registerAll(CyclopsWardenBossEntity boss, GoalSelector selector) {
        // Combo 4 nhịp đánh thường
        selector.addGoal(1, new MaceSweepGoal(boss));
        selector.addGoal(1, new LeftHookGoal(boss));
        selector.addGoal(1, new MaceSlamGoal(boss));
        selector.addGoal(1, new CageBashGoal(boss));

        // 3 Kỹ năng đặc trưng
        selector.addGoal(1, new SeismicMaceGoal(boss));
        selector.addGoal(1, new DarkPrisonGoal(boss));
        selector.addGoal(1, new GiantsRampageGoal(boss));

        // Đỡ đòn & Phản công sau lưng
        selector.addGoal(1, new MaceGuardGoal(boss));
        selector.addGoal(1, new BackStompCounterGoal(boss));

        selector.addGoal(2, new CyclopsSkillSelectorGoal(boss));
        selector.addGoal(3, new CyclopsChaseGoal(boss));
    }

    private abstract static class BaseCyclopsGoal extends Goal {
        protected final CyclopsWardenBossEntity boss;
        protected final SkillState state;
        protected final SkillTimeline timeline;

        protected double prevAnimTick = 0.0;
        protected double animTick = 0.0;
        protected float animSpeed = 1.0f;
        protected final List<Set<UUID>> swingHitSets = new ArrayList<>();

        protected BaseCyclopsGoal(CyclopsWardenBossEntity boss, SkillState state) {
            this.boss = boss;
            this.state = state;
            this.timeline = CyclopsAttackTiming.forSkill(state);
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return boss.isAlive() && !boss.isSpawningIn() && !boss.isRotationLocked() && boss.getSkillState() == state;
        }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void start() {
            this.animSpeed = boss.getSyncedActionAnimSpeed();
            this.prevAnimTick = -this.animSpeed;
            this.animTick = -this.animSpeed;
            this.swingHitSets.clear();
            int winCount = Math.max(1, this.timeline.hitWindows().length);
            for (int i = 0; i < winCount; i++) {
                this.swingHitSets.add(new HashSet<>());
            }
            boss.getNavigation().stop();
            boss.setSprintingState(false);
            onStart();
        }

        protected void onStart() {}

        @Override
        public void stop() {
            boss.setMaceGuardWindowActive(false);
            if (boss.getSkillState() == state) {
                boss.finishSkill(14);
            }
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            this.prevAnimTick = this.animTick;
            this.animTick += this.animSpeed;
            onTick(sl, boss.getTarget());
            if (this.animTick >= this.timeline.totalTicks() && boss.getSkillState() == this.state) {
                onFinish(sl, boss.getTarget());
            }
        }

        protected abstract void onTick(ServerLevel level, LivingEntity target);
        protected abstract void onFinish(ServerLevel level, LivingEntity target);

        protected HitWindow window(int idx) { return this.timeline.hitWindows()[idx]; }
        protected Set<UUID> hitSet(int idx) { return this.swingHitSets.get(idx); }
        protected float baseDamage() { return (float) boss.getAttributeValue(Attributes.ATTACK_DAMAGE); }

        protected void faceTarget(LivingEntity target, float degPerTick) {
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(target.position().subtract(boss.position()), degPerTick, 1.2f);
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
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            if (Math.abs(y - hintY) > 10.0) y = Mth.floor(hintY);
            return new Vec3(x, y, z);
        }

        protected void sweepFan(ServerLevel level, int idx, Vec3 origin, Vec3 forward,
                                double range, double halfAngleDeg, float dmg,
                                double knockUp, double knockBack, boolean comboBypass) {
            Set<UUID> hit = hitSet(idx);
            double cosLimit = Math.cos(Math.toRadians(halfAngleDeg));
            AABB box = new AABB(origin.x - range, origin.y - 1.5, origin.z - range,
                    origin.x + range, origin.y + 5.0, origin.z + range);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                Vec3 diff = new Vec3(p.getX() - origin.x, 0.0, p.getZ() - origin.z);
                double dist = diff.length();
                if (dist > range) continue;
                if (dist > 2.2 && diff.normalize().dot(forward) < cosLimit) continue;
                if (hit.add(p.getUUID())) {
                    if (comboBypass) {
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

        protected void sweepRadius(ServerLevel level, int idx, Vec3 center, double radius,
                                   float dmg, double knockUp, double knockBack, boolean comboBypass) {
            Set<UUID> hit = hitSet(idx);
            AABB box = new AABB(center.x - radius, center.y - 1.5, center.z - radius,
                    center.x + radius, center.y + 4.8, center.z + radius);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                double dx = p.getX() - center.x;
                double dz = p.getZ() - center.z;
                double dist = Math.hypot(dx, dz);
                if (dist > radius) continue;
                if (hit.add(p.getUUID())) {
                    if (comboBypass) {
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
    }

    // =========================================================================
    // 1. COMBO ĐÁNH THƯỜNG 4 NHỊP (TẦM MỞ RỘNG 2.5x: ~7.5 - 8.5 BLOCKS!)
    // =========================================================================

    // Hit 1: Hoành Tảo Chùy Gai Ngang (0.95s / 19t, impact=10)
    private static final class MaceSweepGoal extends BaseCyclopsGoal {
        private Vec3 fwd = new Vec3(0, 0, 1);

        MaceSweepGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.MELEE_MACE_SWEEP); }

        @Override protected void onStart() { this.fwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 11.0f);
                this.fwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.fwd = horizontalForward(target);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0f, 0.56f);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 1.8, 0.0), fwd, 7.6f, 0);
                boss.maybeSpawnRampageGroundWave(level, fwd);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                sweepFan(level, 0, boss.position(), fwd, 7.8, 86.0, baseDamage() * 1.05f, 0.34, 1.05, false);
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            boss.finishSkill(boss.isRampageActive() ? 10 : 16);
        }
    }

    // Hit 2: Đấm Móc Tay Trái (0.90s / 18t, impact=9) — đồng thời là đòn phản công khi đỡ!
    private static final class LeftHookGoal extends BaseCyclopsGoal {
        private Vec3 fwd = new Vec3(0, 0, 1);

        LeftHookGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.MELEE_LEFT_HOOK); }

        @Override protected void onStart() { this.fwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 12.0f);
                this.fwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.fwd = horizontalForward(target);
                level.playSound(null, boss.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.9f, 0.78f);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 1.9, 0.0), fwd, 6.8f, 1);
                boss.maybeSpawnRampageGroundWave(level, fwd);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                sweepFan(level, 0, boss.position(), fwd, 7.2, 68.0, baseDamage() * 1.0f, 0.78, 0.85, true);
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            boss.finishSkill(boss.isRampageActive() ? 10 : 16);
        }
    }

    // Hit 3: Đập Chùy Dọc Xuống Đất (1.15s / 23t, impact=13) — tạo 1 vòng sóng xung kích phẳng!
    private static final class MaceSlamGoal extends BaseCyclopsGoal {
        private Vec3 fwd = new Vec3(0, 0, 1);

        MaceSlamGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.MELEE_MACE_SLAM); }

        @Override protected void onStart() { this.fwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 10.0f);
                this.fwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.fwd = horizontalForward(target);
                Vec3 slamPos = groundAt(level, boss.getX() + fwd.x * 3.8, boss.getZ() + fwd.z * 3.8, boss.getY());
                level.playSound(null, slamPos.x, slamPos.y, slamPos.z,
                        SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.8f, 0.56f);
                ModNetworking.sendShakeNearby(level, slamPos, 24.0, 1.3f, 10);
                // Vệt đập dọc mảnh + 1 vòng sóng xung kích phẳng sắc nét!
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_SLASH_ARC,
                        boss.position().add(0.0, 2.0, 0.0), fwd, 7.8f, 2);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_FLAT_SHOCKWAVE,
                        slamPos, fwd, 7.5f, 14);
                boss.maybeSpawnRampageGroundWave(level, fwd);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                Vec3 slamPos = boss.position().add(fwd.scale(3.6));
                sweepRadius(level, 0, slamPos, 6.2, baseDamage() * 1.25f, 0.58, 1.05, true);
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            boss.finishSkill(boss.isRampageActive() ? 12 : 18);
        }
    }

    // Hit 4: Húc Vai Lồng Giam Sắt (1.00s / 20t, impact=9) — lao húc vai lồng sắt!
    private static final class CageBashGoal extends BaseCyclopsGoal {
        private Vec3 fwd = new Vec3(0, 0, 1);

        CageBashGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.MELEE_CAGE_BASH); }

        @Override protected void onStart() { this.fwd = horizontalForward(boss.getTarget()); }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < w.startTick()) {
                faceTarget(target, 11.0f);
                this.fwd = horizontalForward(target);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.fwd = horizontalForward(target);
                boss.setDeltaMovement(fwd.x * 1.05, 0.14, fwd.z * 1.05);
                boss.hurtMarked = true;
                level.playSound(null, boss.blockPosition(), SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.HOSTILE, 1.9f, 0.62f);
                level.playSound(null, boss.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.4f, 0.85f);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_SHOULDER_IMPACT,
                        boss.position().add(fwd.scale(2.4)).add(0.0, 2.0, 0.0), fwd, 4.6f, 12);
                boss.maybeSpawnRampageGroundWave(level, fwd);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                sweepFan(level, 0, boss.position(), fwd, 7.6, 62.0, baseDamage() * 1.12f, 0.45, 1.55, true);
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.advanceMeleeComboCursor();
            boss.finishSkill(boss.isRampageActive() ? 12 : 18);
        }
    }

    // =========================================================================
    // 2. 3 KỸ NĂNG ĐẶC TRƯNG (VÒNG PHÉP 2D KIỂU FAIRY TAIL MÀU CAM ĐỎ)
    // =========================================================================

    // Skill 1: Địa Chấn Thiết Chùy (1.45s / 29t) — Đập chùy tạo hàng 5 mũi gai đá nhọn dài 18 blocks trước mặt!
    private static final class SeismicMaceGoal extends BaseCyclopsGoal {
        private Vec3 fwd = new Vec3(0, 0, 1);
        private boolean circleSpawned = false;

        SeismicMaceGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.SKILL_SEISMIC_MACE); }

        @Override
        protected void onStart() {
            this.circleSpawned = false;
            this.fwd = horizontalForward(boss.getTarget());
        }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < timeline.lockAimTick()) {
                faceTarget(target, 9.5f);
                this.fwd = horizontalForward(target);
            }
            if (!circleSpawned && animTick >= 5.0) {
                circleSpawned = true;
                Vec3 sealPos = groundAt(level, boss.getX() + fwd.x * 3.4, boss.getZ() + fwd.z * 3.4, boss.getY());
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_FAIRY_CIRCLE,
                        sealPos, fwd, 4.2f, 20);
                level.playSound(null, sealPos.x, sealPos.y, sealPos.z,
                        SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.6f, 0.65f);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                if (target != null && target.isAlive()) this.fwd = horizontalForward(target);
                Vec3 slamPos = groundAt(level, boss.getX() + fwd.x * 3.4, boss.getZ() + fwd.z * 3.4, boss.getY());
                level.playSound(null, slamPos.x, slamPos.y, slamPos.z,
                        SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.2f, 0.50f);
                ModNetworking.sendShakeNearby(level, slamPos, 32.0, 1.7f, 14);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_FLAT_SHOCKWAVE,
                        slamPos, fwd, 7.2f, 14);

                // Hàng 5 mũi gai đá nhọn trồi lên theo đường thẳng 18 blocks trước mặt (3.6b, 7.2b, 10.8b, 14.4b, 18.0b)!
                float spikeDmg = baseDamage() * 1.20f;
                for (int i = 1; i <= 5; i++) {
                    double d = i * 3.6;
                    Vec3 sp = groundAt(level, boss.getX() + fwd.x * d, boss.getZ() + fwd.z * d, boss.getY());
                    boss.scheduleStoneSpike(sp, spikeDmg, i * 2);
                }
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_SEISMIC_MACE, 150);
            boss.finishSkill(18);
        }
    }

    // Skill 2: Hắc Ngục Triệu Hồi (1.35s / 27t) — Vòng phép cảnh báo dưới chân mục tiêu -> giam cầm/làm chậm trong 2 giây!
    private static final class DarkPrisonGoal extends BaseCyclopsGoal {
        private Vec3 prisonPos = Vec3.ZERO;
        private boolean warnSpawned = false;

        DarkPrisonGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.SKILL_DARK_PRISON); }

        @Override
        protected void onStart() {
            this.warnSpawned = false;
            LivingEntity t = boss.getTarget();
            this.prisonPos = (t != null) ? t.position() : boss.position().add(boss.horizontalLookDir().scale(8.0));
        }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (animTick < 6.0) {
                faceTarget(target, 10.0f);
                if (target != null && target.isAlive()) {
                    this.prisonPos = groundAt(level, target.getX(), target.getZ(), target.getY());
                }
            }
            // Hiện vòng phép cảnh báo 2D kiểu Fairy Tail màu cam đỏ ngay dưới chân mục tiêu!
            if (!warnSpawned && animTick >= 5.0) {
                warnSpawned = true;
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_FAIRY_CIRCLE,
                        prisonPos, Vec3.ZERO, 3.2f, 14);
                level.playSound(null, prisonPos.x, prisonPos.y, prisonPos.z,
                        SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.8f, 0.75f);
            }
            if (w.crossedImpact(prevAnimTick, animTick)) {
                // Đóng sầm lồng song sắt Hắc Ngục trong đúng 2.0s (40 ticks)!
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_DARK_PRISON,
                        prisonPos, Vec3.ZERO, 3.0f, 40);
                level.playSound(null, prisonPos.x, prisonPos.y, prisonPos.z,
                        SoundEvents.IRON_DOOR_CLOSE, SoundSource.HOSTILE, 2.2f, 0.55f);
                level.playSound(null, prisonPos.x, prisonPos.y, prisonPos.z,
                        SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.8f, 0.70f);

                double r = 3.2;
                AABB box = new AABB(prisonPos.x - r, prisonPos.y - 1.5, prisonPos.z - r,
                        prisonPos.x + r, prisonPos.y + 4.5, prisonPos.z + r);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    if (Math.hypot(victim.getX() - prisonPos.x, victim.getZ() - prisonPos.z) <= r) {
                        victim.hurt(level.damageSources().mobAttack(boss), baseDamage() * 0.85f);
                        // Giam cầm & làm chậm mạnh trong đúng 2 giây (40 ticks)!
                        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 5, false, true, true));
                        boss.addDarkPrisonHold(victim, prisonPos, 40);
                    }
                }
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_DARK_PRISON, 180);
            boss.finishSkill(14);
        }
    }

    // Skill 3: Cuồng Nộ Khổng Lồ (1.50s / 30t) — Gầm tạo vòng sóng đẩy lùi 8 blocks + cường hóa đòn thường phóng sóng đất!
    private static final class GiantsRampageGoal extends BaseCyclopsGoal {
        private boolean roared = false;

        GiantsRampageGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.SKILL_GIANTS_RAMPAGE); }

        @Override protected void onStart() { this.roared = false; }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            if (animTick < 10.0) {
                faceTarget(target, 8.0f);
            }
            if (!roared && animTick >= 14.0) {
                roared = true;
                // Cường hóa Cuồng Nộ trong 12 giây (240 ticks): mọi đòn đánh thường phóng thêm vệt sóng đất!
                boss.activateRampage(240);
                level.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.4f, 0.56f);
                ModNetworking.sendShakeNearby(level, boss.position(), 32.0, 1.8f, 16);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_RAMPAGE_ROAR,
                        boss.position(), Vec3.ZERO, 8.5f, 26);

                // Vòng sóng đẩy lùi toàn bộ kẻ địch trong bán kính 8 blocks!
                sweepRadius(level, 0, boss.position(), 8.5, baseDamage() * 0.90f, 0.52, 1.85, true);
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.setSkillCooldown(SkillState.SKILL_GIANTS_RAMPAGE, 280);
            boss.finishSkill(12);
        }
    }

    // =========================================================================
    // 3. ĐỠ ĐÒN CHÙY GAI & DẬM CHÂN PHẢN ĐÒN SAU LƯNG
    // =========================================================================

    private static final class MaceGuardGoal extends BaseCyclopsGoal {
        private boolean guardCircleSpawned = false;

        MaceGuardGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.GUARD_MACE_BLOCK); }

        @Override
        protected void onStart() {
            this.guardCircleSpawned = false;
            boss.setSkillCooldown(SkillState.GUARD_MACE_BLOCK, 220);
        }

        @Override
        public void stop() {
            boss.setSkillCooldown(SkillState.GUARD_MACE_BLOCK, 220);
            super.stop();
        }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            faceTarget(target, 14.0f);
            boolean guarding = w.isActive(prevAnimTick, animTick);
            boss.setMaceGuardWindowActive(guarding);

            if (!guardCircleSpawned && animTick >= 4.0) {
                guardCircleSpawned = true;
                Vec3 fwd = boss.horizontalLookDir();
                Vec3 shieldPos = boss.position().add(fwd.scale(1.9)).add(0.0, 2.3, 0.0);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_VERTICAL_GUARD,
                        shieldPos, fwd, 3.0f, 18);
                level.playSound(null, shieldPos.x, shieldPos.y, shieldPos.z,
                        SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.5f, 0.72f);
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.setMaceGuardWindowActive(false);
            boss.setSkillCooldown(SkillState.GUARD_MACE_BLOCK, 220);
            boss.finishSkill(8);
        }
    }

    private static final class BackStompCounterGoal extends BaseCyclopsGoal {
        private boolean stomped = false;

        BackStompCounterGoal(CyclopsWardenBossEntity boss) { super(boss, SkillState.COUNTER_BACK_STOMP); }

        @Override protected void onStart() { this.stomped = false; }

        @Override
        protected void onTick(ServerLevel level, LivingEntity target) {
            HitWindow w = window(0);
            if (!stomped && w.crossedImpact(prevAnimTick, animTick)) {
                stomped = true;
                level.playSound(null, boss.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.0f, 0.54f);
                ModNetworking.sendShakeNearby(level, boss.position(), 24.0, 1.4f, 10);
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_FLAT_SHOCKWAVE,
                        boss.position(), Vec3.ZERO, 8.5f, 14);
            }
            if (w.isActive(prevAnimTick, animTick)) {
                // Dậm chân tạo sóng xung kích đẩy bật kẻ địch phía sau/xung quanh!
                sweepRadius(level, 0, boss.position(), 8.5, baseDamage() * 0.95f, 0.50, 1.75, true);
            }
            if (animTick >= 11.0) {
                faceTarget(target, 16.0f);
            }
        }

        @Override
        protected void onFinish(ServerLevel level, LivingEntity target) {
            boss.finishSkill(10);
        }
    }

    // =========================================================================
    // 4. BỘ CHỌN CHIÊU THÔNG MINH (TẦM KÍCH HOẠT MỞ RỘNG 2.5x) & CHASE SPRINT
    // =========================================================================

    private static final class CyclopsSkillSelectorGoal extends Goal {
        private final CyclopsWardenBossEntity boss;
        private record Weighted(SkillState state, int weight) {}

        CyclopsSkillSelectorGoal(CyclopsWardenBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            if (!boss.isAlive() || boss.isSpawningIn() || boss.isRotationLocked()) return false;
            if (boss.getSkillState() != SkillState.IDLE || boss.getGlobalSkillRestTicks() > 0) return false;
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive() && boss.distanceTo(t) <= 32.0;
        }

        @Override public boolean canContinueToUse() { return false; }

        @Override
        public void start() {
            LivingEntity t = boss.getTarget();
            if (t == null || !t.isAlive()) return;
            double dist = boss.distanceTo(t);
            List<Weighted> pool = new ArrayList<>();

            // Cận chiến mở rộng 2.5x (0 - 8.2 blocks): Combo 4 nhịp + Đỡ đòn Chùy Gai
            if (dist <= 8.2) {
                SkillState nextHit = switch (boss.getMeleeComboCursor()) {
                    case 0 -> SkillState.MELEE_MACE_SWEEP;
                    case 1 -> SkillState.MELEE_LEFT_HOOK;
                    case 2 -> SkillState.MELEE_MACE_SLAM;
                    default -> SkillState.MELEE_CAGE_BASH;
                };
                pool.add(new Weighted(nextHit, 42));
                boolean recentlyHit = boss.hurtTime > 0
                        || (boss.getLastHurtByMobTimestamp() > 0 && (boss.tickCount - boss.getLastHurtByMobTimestamp()) <= 40);
                if (recentlyHit && boss.isSkillReady(SkillState.GUARD_MACE_BLOCK) && boss.getLastSkill() != SkillState.GUARD_MACE_BLOCK) {
                    pool.add(new Weighted(SkillState.GUARD_MACE_BLOCK, 8));
                }
            }

            // Kỹ năng 3: Cuồng Nộ Khổng Lồ (ưu tiên khi chưa bật buff Cuồng Nộ!)
            if (dist <= 14.0 && !boss.isRampageActive() && boss.isSkillReady(SkillState.SKILL_GIANTS_RAMPAGE)) {
                pool.add(new Weighted(SkillState.SKILL_GIANTS_RAMPAGE, 28));
            }
            // Kỹ năng 1: Địa Chấn Thiết Chùy (đường thẳng 18 blocks!)
            if (dist >= 4.0 && dist <= 18.5 && boss.isSkillReady(SkillState.SKILL_SEISMIC_MACE)) {
                pool.add(new Weighted(SkillState.SKILL_SEISMIC_MACE, 24));
            }
            // Kỹ năng 2: Hắc Ngục Triệu Hồi (giam cầm/làm chậm 2s ở tầm xa tới 20 blocks!)
            if (dist >= 5.0 && dist <= 20.5 && boss.isSkillReady(SkillState.SKILL_DARK_PRISON)) {
                pool.add(new Weighted(SkillState.SKILL_DARK_PRISON, 22));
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
            boss.recordUsedSkill(chosen);
            boss.startSkill(chosen);
        }
    }

    private static final class CyclopsChaseGoal extends Goal {
        private final CyclopsWardenBossEntity boss;
        private int pathRecalcTicks = 0;

        CyclopsChaseGoal(CyclopsWardenBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!boss.isAlive() || boss.isSpawningIn() || boss.isRotationLocked()) return false;
            if (boss.getSkillState() != SkillState.IDLE) return false;
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive();
        }

        @Override public boolean canContinueToUse() { return canUse(); }

        @Override
        public void stop() {
            boss.setSprintingState(false);
            boss.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity t = boss.getTarget();
            if (t == null || !t.isAlive()) {
                boss.setSprintingState(false);
                return;
            }
            double dist = boss.distanceTo(t);
            if (dist <= 5.2) {
                boss.setSprintingState(false);
                boss.getNavigation().stop();
                boss.smoothRotateToward(t.position().subtract(boss.position()), 9.0f, 1.2f);
                return;
            }

            boolean hasLos = boss.hasLineOfSight(t);
            // Chạy nước rút (`sprint`) khi khoảng cách 8..28 blocks -> đưa vai lồng giam sắt lao tới!
            boolean shouldSprint = hasLos && dist >= 8.0 && dist <= 30.0;
            boss.setSprintingState(shouldSprint);
            double speedMod = shouldSprint ? 1.48 : 1.05;

            if (hasLos) {
                boss.getNavigation().stop();
                boss.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), speedMod);
            } else {
                if (--pathRecalcTicks <= 0) {
                    pathRecalcTicks = 10;
                    boss.getNavigation().moveTo(t, speedMod);
                }
            }
        }
    }
}

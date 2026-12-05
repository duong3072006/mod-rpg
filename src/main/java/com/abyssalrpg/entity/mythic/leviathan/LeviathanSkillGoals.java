package com.abyssalrpg.entity.mythic.leviathan;

import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.LeviathanConfig;
import com.abyssalrpg.entity.mythic.AbstractGeoMythicBoss;
import com.abyssalrpg.entity.mythic.LeviathanBossEntity;
import com.abyssalrpg.entity.mythic.LeviathanBossEntity.SkillState;
import com.abyssalrpg.entity.mythic.leviathan.LeviathanAttackTiming.HitWindow;
import com.abyssalrpg.entity.mythic.leviathan.LeviathanAttackTiming.SkillTimeline;
import com.abyssalrpg.network.LeviathanVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Toàn bộ hệ thống AI, Combo Cận Chiến 5 Nhịp, 8 Kỹ Năng Đặc Biệt & 3 Thế Đỡ Đòn Phản Công
 * cho Boss Leviathan v3 (Thủy Quái Biển Sâu Thần Thoại).
 */
public final class LeviathanSkillGoals {
    private LeviathanSkillGoals() {}

    public static void registerAll(LeviathanBossEntity boss, GoalSelector goals) {
        // Ưu tiên 1: 3 Thế Đỡ Đòn & Phản Công
        goals.addGoal(1, new RiptideSlipCounterGoal(boss));
        goals.addGoal(1, new HydroFinParryGoal(boss));
        goals.addGoal(1, new AbyssalScaleAegisGoal(boss));

        // Ưu tiên 2: Combo 5 Nhịp Cận Chiến (tầm 2.5x, aim thẳng người chơi, lan mục tiêu!)
        goals.addGoal(2, new LungeBiteGoal(boss));
        goals.addGoal(2, new HydroFinSlashGoal(boss));
        goals.addGoal(2, new SpiralBarrelRollGoal(boss));
        goals.addGoal(2, new TidalTailWhipGoal(boss));
        goals.addGoal(2, new AbyssalBodySlamGoal(boss));

        // Ưu tiên 2: 8 Kỹ Năng Đặc Biệt (vòng phép 2D Fairy Tail xanh biển - cam vàng!)
        goals.addGoal(2, new HydroThermalRoarGoal(boss));
        goals.addGoal(2, new AbyssalPressureDomainGoal(boss));
        goals.addGoal(2, new HydroMagmaBarrageGoal(boss));
        goals.addGoal(2, new TsunamiSurgeGoal(boss));
        goals.addGoal(2, new MaelstromVortexGoal(boss));
        goals.addGoal(2, new DeepSeaSonicPulseGoal(boss));
        goals.addGoal(2, new SubmergedAmbushGoal(boss));
        goals.addGoal(2, new LeviathanCataclysmGoal(boss));

        // Ưu tiên 3: Điều phối chọn kỹ năng thông minh (túi xoay vòng không lặp, giãn nhịp 3s / 8s)
        goals.addGoal(3, new LeviathanSkillSelectorGoal(boss));
        // Ưu tiên 4: Lơ lửng chiến đấu (cao 1.5–2.0b), Bơi sóng ngang (`swim_walk`), Xung kích ngư lôi (`torpedo_dash`) & Ngủ
        goals.addGoal(4, new LeviathanSwimChaseGoal(boss));
    }

    // =========================================================================
    // LỚP CHA ĐỒNG BỘ 0-TICK CHO MỌI SKILL LEVIATHAN
    // =========================================================================
    private abstract static class BaseLeviathanGoal extends Goal {
        protected final LeviathanBossEntity boss;
        protected final SkillState ownedState;
        protected final SkillTimeline timeline;
        protected double prevAnimTick = 0.0;
        protected double animTick = 0.0;
        protected float animSpeed = 1.0f;
        protected int realTick = 0;

        protected BaseLeviathanGoal(LeviathanBossEntity boss, SkillState ownedState) {
            this.boss = boss;
            this.ownedState = ownedState;
            this.timeline = LeviathanAttackTiming.forSkill(ownedState);
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return boss.getSkillState() == ownedState
                    && !boss.isTransitioningPhase()
                    && !boss.isSpawningIn()
                    && boss.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        protected float resolveStartSpeed() {
            return LeviathanAttackTiming.getAnimSpeed(ownedState, boss.getSyncedPhase() >= 2);
        }

        @Override
        public void start() {
            // Bù trừ chính xác 1 tick transitionLength của unified controller ("main") -> 0.00 tick lệch pha!
            this.prevAnimTick = -1.0;
            this.animTick = -1.0;
            this.realTick = 0;
            this.animSpeed = resolveStartSpeed();
            boss.setLeviathanSleeping(false);
            boss.setTorpedoDashing(false);
            boss.setHeadAnimationLocked(true);
            boss.playActionAnim(timeline.animKey(), this.animSpeed);
            onSkillStart();
        }

        protected void onSkillStart() {}

        @Override
        public void stop() {
            if (boss.getSkillState() == ownedState) {
                boss.clearSyncedActionState();
            }
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel level)) return;
            this.prevAnimTick = this.animTick;
            this.animTick += this.animSpeed;
            this.realTick++;
            onSkillTick(level, boss.getTarget(), this.prevAnimTick, this.animTick, this.realTick);
        }

        protected abstract void onSkillTick(ServerLevel level, @Nullable LivingEntity target,
                                            double prevA, double currA, int tick);
    }

    // =========================================================================
    // II. COMBO ĐÁNH THƯỜNG 5 NHỊP (5-HIT MELEE COMBO — TẦM 2.5x, AIM CHUẨN, LAN MỤC TIÊU)
    // =========================================================================

    // --- HIT 1: THỦY QUÁI PHỆ (Leviathan Lunge Bite — 1.00s / 20t, tầm 0–13b, lao 6b cắn ngang ngực!) ---
    private static class LungeBiteGoal extends BaseLeviathanGoal {
        private Vec3 aimDir = new Vec3(0, 0, 1);
        private final Set<UUID> hit = new HashSet<>();

        LungeBiteGoal(LeviathanBossEntity boss) { super(boss, SkillState.LUNGE_BITE); }

        @Override
        protected float resolveStartSpeed() {
            float override = boss.consumeNextLungeBiteSpeedOverride();
            return Math.max(super.resolveStartSpeed(), override);
        }

        @Override
        protected void onSkillStart() {
            hit.clear();
            aimDir = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];

            // 0.00–0.30s (0–6t): Lấy đà thu cổ, khóa hướng chính diện thẳng vào người chơi!
            if (currA < hw.hitStartTick()) {
                if (target != null && target.isAlive()) {
                    aimDir = boss.horizontalAimToward(target, aimDir);
                }
                boss.smoothRotateToward(aimDir, 15.0f);
                boss.setDeltaMovement(aimDir.scale(-0.18));
                if (tick == 1) {
                    level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_ROAR, SoundSource.HOSTILE, 2.0f, 1.15f);
                }
                return;
            }

            // 0.30–0.45s (6–9t): Phóng lướt tới trước 6 blocks!
            if (currA <= hw.impactTick()) {
                if (target != null && target.isAlive()) {
                    aimDir = boss.horizontalAimToward(target, aimDir);
                }
                boss.smoothRotateToward(aimDir, 14.0f);
                boss.setDeltaMovement(aimDir.scale(1.65));
            } else {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.72));
            }

            // Khoảnh khắc cắn sập hàm & giật đầu sang phải (tick 9)
            if (hw.crossedImpact(prevA, currA)) {
                float dmg = LeviathanConfig.get().lungeBiteDamage * boss.skillDamageScale();
                Vec3 bitePoint = (target != null && target.isAlive() && boss.distanceTo(target) <= 13.5)
                        ? target.position().add(0.0, 1.1, 0.0)
                        : boss.position().add(aimDir.scale(7.5)).add(0.0, 1.4, 0.0);

                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_LUNGE_BITE_RING,
                        bitePoint, aimDir, 4.2f, boss.isEnragedVisual() ? 1 : 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 2.4f, 0.78f);
                level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_ATTACK, SoundSource.HOSTILE, 2.2f, 0.86f);
                ModNetworking.sendShakeNearby(level, bitePoint, 36.0, 1.25f, 8);

                // Gây sát thương chuẩn cho mục tiêu chính & lan rộng mọi mục tiêu trong tầm cắn 0–13b!
                boss.damageEntitiesInArc(level, boss.position(), aimDir, 13.5, 52.0, dmg, 0.85, 0.32, hit);
                boss.damageEntitiesInRadius(level, bitePoint, 3.8, dmg, 0.75, 0.28, false);
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(12);
            }
        }
    }

    // --- HIT 2: HOÀNH TẢO VÂY ĐAO (Hydro-Fin Slash — 1.05s / 21t, tầm 0–11b, vệt cam vàng 150°!) ---
    private static class HydroFinSlashGoal extends BaseLeviathanGoal {
        private Vec3 aimDir = new Vec3(0, 0, 1);
        private final Set<UUID> hit = new HashSet<>();

        HydroFinSlashGoal(LeviathanBossEntity boss) { super(boss, SkillState.HYDRO_FIN_SLASH); }

        @Override
        protected void onSkillStart() {
            hit.clear();
            aimDir = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];

            if (currA <= timeline.lockAimTick() && target != null && target.isAlive()) {
                aimDir = boss.horizontalAimToward(target, aimDir);
            }
            boss.smoothRotateToward(aimDir, 14.0f);
            boss.setDeltaMovement(currA < hw.impactTick() ? aimDir.scale(0.32) : boss.getDeltaMovement().scale(0.75));

            if (hw.crossedImpact(prevA, currA)) {
                float dmg = LeviathanConfig.get().hydroFinSlashDamage * boss.skillDamageScale();
                Vec3 slashPos = boss.position().add(aimDir.scale(3.2)).add(0.0, 1.6, 0.0);

                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_HYDRO_FIN_SLASH,
                        slashPos, aimDir, 11.2f, boss.isEnragedVisual() ? 1 : 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.6f, 0.68f);
                level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_ATTACK, SoundSource.HOSTILE, 2.2f, 1.08f);
                ModNetworking.sendShakeNearby(level, slashPos, 32.0, 1.1f, 8);

                // Quét ngang 150° (±75°) tầm 0–11b lan toàn bộ mục tiêu!
                boss.damageEntitiesInArc(level, boss.position(), aimDir, 11.5, 78.0, dmg, 1.05, 0.34, hit);
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(12);
            }
        }
    }

    // --- HIT 3: TOÀN PHONG NGƯ LÔI (Spiral Barrel Roll — 1.20s / 24t, lao 8b xoay 360° 0.50s, tầm 4–14b!) ---
    private static class SpiralBarrelRollGoal extends BaseLeviathanGoal {
        private Vec3 aimDir = new Vec3(0, 0, 1);
        private final Set<UUID> hit = new HashSet<>();

        SpiralBarrelRollGoal(LeviathanBossEntity boss) { super(boss, SkillState.SPIRAL_BARREL_ROLL); }

        @Override
        protected void onSkillStart() {
            hit.clear();
            aimDir = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];

            if (currA < hw.hitStartTick()) {
                if (target != null && target.isAlive()) {
                    aimDir = boss.horizontalAimToward(target, aimDir);
                }
                boss.smoothRotateToward(aimDir, 15.0f);
                boss.setDeltaMovement(aimDir.scale(-0.15));
                if (tick == 1) {
                    level.playSound(null, boss.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 2.4f, 0.78f);
                }
                return;
            }

            if (hw.isActive(prevA, currA)) {
                // Lao 8 blocks xuyên 10 ticks (0.50s) đồng thời xoay 360° biến hàng gai vây lưng thành mũi khoan cưa máy!
                boss.setDeltaMovement(aimDir.scale(0.95));
                boss.smoothRotateToward(aimDir, 8.0f);
                if (tick % 2 == 0) {
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_BARREL_ROLL_RIBBON,
                            boss.position().add(0.0, 1.8, 0.0), aimDir, 5.2f, tick);
                }
                float dmg = LeviathanConfig.get().spiralBarrelRollDamage * boss.skillDamageScale();
                Vec3 sideRight = new Vec3(-aimDir.z, 0.0, aimDir.x);
                AABB box = boss.getBoundingBox().inflate(4.6, 2.2, 4.6);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    if (hit.add(victim.getUUID())) {
                        victim.hurt(boss.damageSources().mobAttack(boss), dmg);
                        double sideSign = victim.position().subtract(boss.position()).dot(sideRight) >= 0 ? 1.0 : -1.0;
                        victim.setDeltaMovement(victim.getDeltaMovement().add(
                                sideRight.x * sideSign * 1.45 + aimDir.x * 0.45, 0.48,
                                sideRight.z * sideSign * 1.45 + aimDir.z * 0.45));
                        victim.hurtMarked = true;
                        level.playSound(null, victim.blockPosition(), ModSounds.LEVIATHAN_ATTACK, SoundSource.HOSTILE, 2.0f, 0.92f);
                    }
                }
            } else {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.75));
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(14);
            }
        }
    }

    // --- HIT 4: CỰ VĨ QUÉT SÓNG (Tidal Tail Whip — 1.25s / 25t, vòng cung 200° tầm 0–16b hất ngã diện rộng!) ---
    private static class TidalTailWhipGoal extends BaseLeviathanGoal {
        private Vec3 sweepDir = new Vec3(0, 0, 1);
        private final Set<UUID> hit = new HashSet<>();

        TidalTailWhipGoal(LeviathanBossEntity boss) { super(boss, SkillState.TIDAL_TAIL_WHIP); }

        @Override
        protected void onSkillStart() {
            hit.clear();
            sweepDir = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.74));

            if (currA <= timeline.lockAimTick() && target != null && target.isAlive()) {
                sweepDir = boss.horizontalAimToward(target, sweepDir);
                boss.smoothRotateToward(sweepDir, 14.0f);
            }

            if (hw.crossedImpact(prevA, currA)) {
                float dmg = LeviathanConfig.get().tidalTailWhipDamage * boss.skillDamageScale();
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_TIDAL_TAIL_WHIP,
                        boss.position().add(0.0, 0.85, 0.0), sweepDir, 16.0f, boss.isEnragedVisual() ? 1 : 0);
                level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_SLAM, SoundSource.HOSTILE, 2.8f, 0.72f);
                level.playSound(null, boss.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.HOSTILE, 2.4f, 0.65f);
                ModNetworking.sendShakeNearby(level, boss.position(), 44.0, 1.65f, 12);

                // Vòng cung rộng 200° (±100°) sát mặt đất tầm 0–16b, hất ngã diện rộng!
                boss.damageEntitiesInArc(level, boss.position(), sweepDir, 16.2, 102.0, dmg, 1.45, 0.62, hit);
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(14);
            }
        }
    }

    // --- HIT 5: HẢI VƯƠNG TRẤN ÁP (Abyssal Body Slam — 1.30s / 26t, nhấc -30° / +4.5Y -> nện 0.20s, r=12b hất tung!) ---
    private static class AbyssalBodySlamGoal extends BaseLeviathanGoal {
        private Vec3 aimDir = new Vec3(0, 0, 1);

        AbyssalBodySlamGoal(LeviathanBossEntity boss) { super(boss, SkillState.ABYSSAL_BODY_SLAM); }

        @Override
        protected void onSkillStart() {
            aimDir = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];

            if (currA <= timeline.lockAimTick()) {
                if (target != null && target.isAlive()) {
                    aimDir = boss.horizontalAimToward(target, aimDir);
                }
                boss.smoothRotateToward(aimDir, 12.0f);
                boss.setDeltaMovement(aimDir.x * 0.16, 0.22, aimDir.z * 0.16);
                if (tick == 1) {
                    level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_ROAR, SoundSource.HOSTILE, 2.2f, 0.80f);
                }
            } else if (currA <= hw.impactTick()) {
                // Nện mạnh xuống mặt đất trong 0.20s
                boss.setDeltaMovement(aimDir.x * 0.32, -0.58, aimDir.z * 0.32);
            } else {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.68));
            }

            if (hw.crossedImpact(prevA, currA)) {
                float dmg = LeviathanConfig.get().abyssalBodySlamDamage * boss.skillDamageScale();
                Vec3 slamCenter = boss.position().add(aimDir.scale(5.0));
                double gy = boss.sampleGroundY(level, slamCenter.x, slamCenter.z, boss.getY());
                Vec3 groundImpact = new Vec3(slamCenter.x, gy + 0.08, slamCenter.z);

                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_BODY_SLAM_RING,
                        groundImpact, aimDir, 12.0f, boss.isEnragedVisual() ? 1 : 0);
                level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_SLAM, SoundSource.HOSTILE, 3.0f, 0.62f);
                level.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0f, 0.72f);
                ModNetworking.sendShakeNearby(level, groundImpact, 52.0, 2.0f, 14);

                // Bán kính 12 blocks trước mặt -> hất tung toàn bộ mục tiêu lên trời!
                boss.damageEntitiesInRadius(level, groundImpact, 12.2, dmg, 0.65, 0.92, false);
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(16);
            }
        }
    }

    // =========================================================================
    // III. BỘ 8 KỸ NĂNG ĐẶC BIỆT (8 SIGNATURE SKILLS — FAIRY TAIL 2D CIRCLES!)
    // =========================================================================

    // --- SKILL 1: THỦY LONG HỐNG / HƠI THỞ THỦY NHIỆT (Hydro-Thermal Roar — 2.30s / 46t, 3 vòng phép + tia 38b aim thẳng mục tiêu!) ---
    private static class HydroThermalRoarGoal extends BaseLeviathanGoal {
        private Vec3 baseAim = new Vec3(0, 0, 1);

        HydroThermalRoarGoal(LeviathanBossEntity boss) { super(boss, SkillState.HYDRO_THERMAL_ROAR); }

        private Vec3 computeRoarOrigin(@Nullable LivingEntity target) {
            Vec3 mouth = boss.getMouthWorldPosition();
            if (target == null || !target.isAlive()) {
                return mouth;
            }
            Vec3 bossPos = boss.position();
            Vec3 toT = target.position().subtract(bossPos);
            double horizDist = toT.horizontalDistance();
            double mouthHoriz = mouth.subtract(bossPos).horizontalDistance();
            // Nếu mục tiêu đứng quá sát (< khoảng cách mõm), kéo gốc tia lùi gọn về trước cổ để không bao giờ bắn ngược ra sau!
            if (horizDist < mouthHoriz + 2.0 && horizDist > 0.4) {
                Vec3 hDir = new Vec3(toT.x / horizDist, 0.0, toT.z / horizDist);
                double safeFwd = Math.max(1.8, horizDist - 1.6);
                double safeY = Mth.lerp(0.55, bossPos.y + 2.4, mouth.y);
                return new Vec3(bossPos.x + hDir.x * safeFwd, safeY, bossPos.z + hDir.z * safeFwd);
            }
            return mouth;
        }

        private Vec3 computeDirectAim(Vec3 origin, @Nullable LivingEntity target) {
            if (target == null || !target.isAlive()) {
                return boss.getBodyForwardHorizontal();
            }
            Vec3 chest = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
            Vec3 diff = chest.subtract(origin);
            double hd = Math.hypot(diff.x, diff.z);
            if (hd < 0.25) {
                Vec3 hAim = boss.horizontalAimToward(target, boss.getBodyForwardHorizontal());
                return new Vec3(hAim.x, Mth.clamp(diff.y * 0.25, -0.45, 0.35), hAim.z).normalize();
            }
            // Nhắm thẳng chính xác vào ngực mục tiêu (kẹp góc cúi tối đa ~36° để không cắm thẳng xuống đất dưới bụng boss)
            double clampedY = Mth.clamp(diff.y, -hd * 0.72, hd * 0.65);
            return new Vec3(diff.x, clampedY, diff.z).normalize();
        }

        @Override
        protected void onSkillStart() {
            Vec3 origin = computeRoarOrigin(boss.getTarget());
            baseAim = computeDirectAim(origin, boss.getTarget());
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.75));
            Vec3 origin = computeRoarOrigin(target);

            // 0.00–0.75s (0–15t): Ngửa đầu -18° tụ lực, xoay nhanh khóa thẳng mục tiêu + 3 vòng phép 2D trước mõm!
            if (currA < hw.hitStartTick()) {
                if (target != null && target.isAlive()) {
                    Vec3 live = computeDirectAim(origin, target);
                    baseAim = baseAim.lerp(live, 0.45).normalize();
                    boss.smoothRotateToward(baseAim, 16.0f);
                }
                if (tick == 1 || tick % 5 == 0) {
                    if (tick == 1) {
                        level.playSound(null, boss.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2.6f, 0.76f);
                    }
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_ROAR_CIRCLES,
                            origin.add(baseAim.scale(1.6)), baseAim, 4.0f, 1);
                }
                return;
            }

            if (hw.crossedImpact(prevA, currA)) {
                level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_BEAM, SoundSource.HOSTILE, 3.2f, 0.72f);
                ModNetworking.sendShakeNearby(level, origin, 64.0, 1.8f, 22);
            }

            // 0.75–1.85s (15–37t): Bám mục tiêu liên tục và phun luồng thủy nhiệt 38b thẳng vào mục tiêu!
            if (hw.isActive(prevA, currA)) {
                if (target != null && target.isAlive()) {
                    Vec3 live = computeDirectAim(origin, target);
                    baseAim = baseAim.lerp(live, 0.34).normalize();
                    boss.smoothRotateToward(baseAim, 11.5f);
                }
                Vec3 beamDir = baseAim;

                if (tick % 2 == 0) {
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_ROAR_CIRCLES,
                            origin.add(beamDir.scale(1.4)), beamDir, 4.1f, 1);
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_ROAR_BEAM,
                            origin, beamDir, 38.0f, boss.isEnragedVisual() ? 1 : 0);
                }

                // Sát thương dọc luồng 38 blocks mỗi 4 ticks
                if (tick % 4 == 0) {
                    float tickDmg = LeviathanConfig.get().hydroThermalRoarTickDamage * boss.skillDamageScale();
                    damageAlongRay(level, origin, beamDir, 38.0, 2.85, tickDmg);
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(16);
            }
        }

        private void damageAlongRay(ServerLevel level, Vec3 origin, Vec3 dir, double length, double radius, float dmg) {
            Vec3 end = origin.add(dir.scale(length));
            AABB box = new AABB(origin, end).inflate(radius + 1.5);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                Vec3 vp = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0);
                Vec3 rel = vp.subtract(origin);
                double proj = Mth.clamp(rel.dot(dir), 0.0, length);
                Vec3 closest = origin.add(dir.scale(proj));
                if (vp.distanceToSqr(closest) <= radius * radius) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            victim.hurt(boss.damageSources().mobAttack(boss), dmg));
                    victim.igniteForSeconds(2.5f);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(dir.x * 0.38, 0.14, dir.z * 0.38));
                    victim.hurtMarked = true;
                }
            }
        }
    }

    // --- SKILL 2: THỦY NGỤC ÁP SUẤT (Abyssal Pressure Domain — 1.50s / 30t, đại trận 15b + Slowness IV 80% + gai san hô!) ---
    private static class AbyssalPressureDomainGoal extends BaseLeviathanGoal {
        private Vec3 domainCenter = Vec3.ZERO;

        AbyssalPressureDomainGoal(LeviathanBossEntity boss) { super(boss, SkillState.ABYSSAL_PRESSURE_DOMAIN); }

        @Override
        protected void onSkillStart() {
            LivingEntity t = boss.getTarget();
            Vec3 base = (t != null && t.isAlive()) ? t.position() : boss.position();
            double gy = boss.sampleGroundY((ServerLevel) boss.level(), base.x, base.z, base.y);
            domainCenter = new Vec3(base.x, gy + 0.06, base.z);
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];
            boss.setDeltaMovement(0.0, currA < 12 ? 0.12 : 0.0, 0.0);

            // Tick 1: Bung đại ma pháp trận 2D phẳng kiểu Fairy Tail xanh thẫm bán kính 15 blocks dưới chân người chơi!
            if (tick == 1) {
                level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_ROAR, SoundSource.HOSTILE, 3.0f, 0.62f);
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_PRESSURE_DOMAIN_CIRCLE,
                        domainCenter, Vec3.ZERO, 15.0f, boss.isEnragedVisual() ? 1 : 0);
            }

            // Sau 0.6s (tick 12): Áp suất nước cực đại -> Slowness IV (làm chậm 80%) + trồi lên cột nước / gai san hô nhọn!
            if (hw.crossedImpact(prevA, currA)) {
                float dmg = LeviathanConfig.get().pressureDomainSpikeDamage * boss.skillDamageScale();
                level.playSound(null, BlockPos.containing(domainCenter), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.8f, 0.72f);
                level.playSound(null, BlockPos.containing(domainCenter), ModSounds.LEVIATHAN_SLAM, SoundSource.HOSTILE, 2.6f, 0.85f);
                ModNetworking.sendShakeNearby(level, domainCenter, 48.0, 1.9f, 16);

                // Triệu hồi 18 cột nước / gai san hô nhọn trồi từ lòng đất trong đại trận bán kính 15b!
                for (int i = 0; i < 18; i++) {
                    double ang = (Math.PI * 2.0 * i) / 18.0 + (level.random.nextDouble() - 0.5) * 0.25;
                    double rad = (i < 6) ? (2.5 + level.random.nextDouble() * 3.5) : (6.5 + level.random.nextDouble() * 7.8);
                    double sx = domainCenter.x + Math.cos(ang) * rad;
                    double sz = domainCenter.z + Math.sin(ang) * rad;
                    double gy = boss.sampleGroundY(level, sx, sz, domainCenter.y);
                    float h = 4.2f + level.random.nextFloat() * 3.2f;
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_PRESSURE_SPIKE,
                            new Vec3(sx, gy, sz), Vec3.ZERO, h, i % 3);
                }

                // Nếu mục tiêu đứng trong vùng 15b -> thêm 1 gai mọc thẳng ngay dưới chân + Slowness IV (80%) + sát thương!
                AABB box = new AABB(domainCenter.x - 15.5, domainCenter.y - 4.0, domainCenter.z - 15.5,
                        domainCenter.x + 15.5, domainCenter.y + 8.0, domainCenter.z + 15.5);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    double hd = Math.hypot(victim.getX() - domainCenter.x, victim.getZ() - domainCenter.z);
                    if (hd <= 15.2) {
                        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3, false, true, true)); // Slowness IV!
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                victim.hurt(boss.damageSources().mobAttack(boss), dmg));
                        victim.setDeltaMovement(victim.getDeltaMovement().x * 0.2, 0.58, victim.getDeltaMovement().z * 0.2);
                        victim.hurtMarked = true;
                        ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_PRESSURE_SPIKE,
                                victim.position(), Vec3.ZERO, 6.2f, 2);
                    }
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(16);
            }
        }
    }

    // --- SKILL 3: MƯA NGƯ LÔI THỦY NHIỆT (Hydro-Magma Barrage — 1.80s / 36t, 7 vòng trời + 7 lao, xóa vòng phép ngay khi chạm đất!) ---
    private static class HydroMagmaBarrageGoal extends BaseLeviathanGoal {
        private static final int TORPEDO_FLIGHT_TICKS = 6;
        private final Vec3[] skyPortals = new Vec3[7];
        private final Vec3[] pendingImpacts = new Vec3[7];
        private final double[] impactAnimTick = new double[7];
        private final boolean[] impactResolved = new boolean[7];
        private int spearsFired = 0;

        HydroMagmaBarrageGoal(LeviathanBossEntity boss) { super(boss, SkillState.HYDRO_MAGMA_BARRAGE); }

        @Override
        protected void onSkillStart() {
            spearsFired = 0;
            Vec3 base = boss.position().add(0.0, 11.5, 0.0);
            Vec3 fwd = boss.getBodyForwardHorizontal();
            Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x).normalize();
            for (int i = 0; i < 7; i++) {
                double offset = (i - 3) * 3.8;
                double arcY = (3 - Math.abs(i - 3)) * 1.4;
                skyPortals[i] = base.add(right.scale(offset)).add(fwd.scale(2.5)).add(0.0, arcY, 0.0);
                pendingImpacts[i] = null;
                impactAnimTick[i] = -1.0;
                impactResolved[i] = false;
            }
        }

        private void resolveImpact(ServerLevel level, int idx) {
            if (impactResolved[idx] || pendingImpacts[idx] == null) return;
            impactResolved[idx] = true;
            Vec3 impact = pendingImpacts[idx];

            float dmg = LeviathanConfig.get().hydroMagmaSpearDamage * boss.skillDamageScale();
            boss.damageEntitiesInRadius(level, impact, 3.8, dmg, 0.55, 0.35, true);
            // Gây sát thương nước sôi tạm thời & gửi tín hiệu xóa ngay vòng phép tương ứng (KHÔNG để vòng phép trên đất!)
            boss.addBoilingPatch(level, impact, 3.2f, 5.5f * boss.skillDamageScale(), 100);
            ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_BOILING_PATCH,
                    impact, Vec3.ZERO, 3.6f, idx);
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.80));
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 8.0f);
            }

            // Tick 1: Triệu hồi đồng loạt 7 vòng phép 2D Fairy Tail màu cam-xanh trên bầu trời!
            if (tick == 1) {
                level.playSound(null, boss.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.5f, 1.35f);
                for (int i = 0; i < 7; i++) {
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_BARRAGE_SKY_CIRCLE,
                            skyPortals[i], Vec3.ZERO, 2.8f, i);
                }
            }

            // Bắn liên tiếp 7 mũi ngư lôi thủy nhiệt tại các tick: 6, 10, 14, 18, 22, 26, 30
            int nextFireTick = 6 + spearsFired * 4;
            if (spearsFired < 7 && prevA < nextFireTick && currA >= nextFireTick) {
                int idx = spearsFired;
                Vec3 portal = skyPortals[idx];
                Vec3 impact;
                if (target != null && target.isAlive()) {
                    Vec3 lead = target.position().add(target.getDeltaMovement().scale(idx % 2 == 0 ? 5.0 : 2.0));
                    double jitter = (idx == 0 || idx == 3 || idx == 6) ? 0.6 : 3.2;
                    double ang = level.random.nextDouble() * Math.PI * 2.0;
                    double ix = lead.x + Math.cos(ang) * jitter;
                    double iz = lead.z + Math.sin(ang) * jitter;
                    double gy = boss.sampleGroundY(level, ix, iz, lead.y);
                    impact = new Vec3(ix, gy + 0.1, iz);
                } else {
                    impact = portal.add(boss.getBodyForwardHorizontal().scale(12.0)).add(0, -11.5, 0);
                }

                Vec3 spearVec = impact.subtract(portal);
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_BARRAGE_SPEAR,
                        portal, spearVec, (float) spearVec.length(), idx);
                level.playSound(null, BlockPos.containing(impact), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.8f, 1.28f);

                pendingImpacts[idx] = impact;
                impactAnimTick[idx] = currA + TORPEDO_FLIGHT_TICKS;
                spearsFired++;
            }

            // Khi từng mũi ngư lôi chạm mặt đất (sau 6 ticks bay) -> kích nổ & XÓA NGAY vòng phép tương ứng!
            for (int i = 0; i < spearsFired; i++) {
                if (!impactResolved[i] && impactAnimTick[i] > 0.0 && currA >= impactAnimTick[i]) {
                    resolveImpact(level, i);
                }
            }

            if (currA >= timeline.totalTicks()) {
                for (int i = 0; i < spearsFired; i++) {
                    resolveImpact(level, i);
                }
                boss.finishSkill(16);
            }
        }
    }

    // --- SKILL 4: ĐẠI HỒNG THỦY XUNG KÍCH (Tsunami Surge — 1.60s / 32t, 1 vòng đứng + 3 lớp sóng lướt 32b!) ---
    private static class TsunamiSurgeGoal extends BaseLeviathanGoal {
        private Vec3 aimDir = new Vec3(0, 0, 1);

        TsunamiSurgeGoal(LeviathanBossEntity boss) { super(boss, SkillState.TSUNAMI_SURGE); }

        @Override
        protected void onSkillStart() {
            aimDir = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.75));
            if (currA <= timeline.lockAimTick() && target != null && target.isAlive()) {
                aimDir = boss.horizontalAimToward(target, aimDir);
                boss.smoothRotateToward(aimDir, 12.0f);
            }

            // Tick 1: Hạ thấp thân + dựng 1 vòng phép 2D thẳng đứng trước mặt!
            if (tick == 1) {
                Vec3 circlePos = boss.position().add(aimDir.scale(5.0)).add(0.0, 2.2, 0.0);
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_TSUNAMI_CIRCLE,
                        circlePos, aimDir, 5.5f, boss.isEnragedVisual() ? 1 : 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 2.6f, 0.65f);
            }

            // 3 lớp sóng năng lượng vòng cung xanh biển phóng liên tiếp tại tick 11, 16, 21 lướt 32 blocks!
            HitWindow[] waves = timeline.hitWindows();
            for (int i = 0; i < waves.length; i++) {
                if (waves[i].crossedImpact(prevA, currA)) {
                    if (target != null && target.isAlive()) {
                        aimDir = boss.horizontalAimToward(target, aimDir);
                    }
                    double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
                    Vec3 waveStart = new Vec3(boss.getX() + aimDir.x * 4.5, gy + 0.15, boss.getZ() + aimDir.z * 4.5);
                    float dmg = LeviathanConfig.get().tsunamiSurgeDamage * boss.skillDamageScale();
                    boss.spawnTsunamiWave(waveStart, aimDir, 32.0, 5.8f, dmg);
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_TSUNAMI_WAVE,
                            waveStart, aimDir, 32.0f, i);
                    level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_SLAM, SoundSource.HOSTILE, 2.6f, 0.85f + i * 0.08f);
                    ModNetworking.sendShakeNearby(level, waveStart, 42.0, 1.25f, 8);
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(16);
            }
        }
    }

    // --- SKILL 5: VÒNG XOÁY BIỂN SÂU (Maelstrom Vortex — 2.00s / 40t, vòng xoay xanh ngọc hút tâm + cắn chí mạng!) ---
    private static class MaelstromVortexGoal extends BaseLeviathanGoal {
        private Vec3 vortexCenter = Vec3.ZERO;
        private float angle = 0.0f;

        MaelstromVortexGoal(LeviathanBossEntity boss) { super(boss, SkillState.MAELSTROM_VORTEX); }

        @Override
        protected void onSkillStart() {
            LivingEntity t = boss.getTarget();
            Vec3 base = (t != null && t.isAlive()) ? t.position() : boss.position();
            double gy = boss.sampleGroundY((ServerLevel) boss.level(), base.x, base.z, base.y);
            vortexCenter = new Vec3(base.x, gy + 0.10, base.z);
            angle = (float) Math.atan2(boss.getZ() - vortexCenter.z, boss.getX() - vortexCenter.x);
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow pullWin = timeline.hitWindows()[0];
            HitWindow biteWin = timeline.hitWindows()[1];

            if (tick == 1) {
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_MAELSTROM_CIRCLE,
                        vortexCenter, Vec3.ZERO, 16.0f, boss.isEnragedVisual() ? 1 : 0);
                level.playSound(null, BlockPos.containing(vortexCenter), SoundEvents.CONDUIT_ACTIVATE, SoundSource.HOSTILE, 2.8f, 0.72f);
            }

            // 0.20–1.30s (4–26t): Bơi vòng tròn tốc độ cao quanh tâm xoáy + hút mọi người chơi ở xa trượt về tâm!
            if (pullWin.isActive(prevA, currA)) {
                angle += 0.28f;
                double orbitR = 11.5;
                Vec3 orbitTarget = new Vec3(
                        vortexCenter.x + Math.cos(angle) * orbitR,
                        vortexCenter.y + 2.4,
                        vortexCenter.z + Math.sin(angle) * orbitR);
                Vec3 move = orbitTarget.subtract(boss.position());
                boss.setDeltaMovement(move.scale(0.32));
                boss.smoothRotateToward(move, 16.0f);

                double pullR = 24.0;
                float tickDmg = LeviathanConfig.get().maelstromVortexTickDamage * boss.skillDamageScale();
                AABB box = new AABB(vortexCenter.x - pullR, vortexCenter.y - 4.0, vortexCenter.z - pullR,
                        vortexCenter.x + pullR, vortexCenter.y + 8.0, vortexCenter.z + pullR);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    Vec3 toCenter = vortexCenter.subtract(victim.position());
                    double dist = toCenter.horizontalDistance();
                    if (dist <= pullR && dist > 1.4) {
                        Vec3 pull = new Vec3(toCenter.x / dist, 0.0, toCenter.z / dist).scale(0.34);
                        Vec3 swirl = new Vec3(-pull.z, 0.0, pull.x).scale(0.55);
                        victim.setDeltaMovement(victim.getDeltaMovement().add(pull.x + swirl.x, 0.01, pull.z + swirl.z));
                        victim.hurtMarked = true;
                    }
                    if (dist <= 6.5 && tick % 8 == 0) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                victim.hurt(boss.damageSources().mobAttack(boss), tickDmg));
                    }
                }
            } else if (currA < biteWin.impactTick()) {
                // 1.30–1.65s (26–33t): Lao vút xuyên thẳng qua trung tâm xoáy!
                Vec3 dash = vortexCenter.add(0.0, 1.5, 0.0).subtract(boss.position());
                if (dash.lengthSqr() > 1e-4) {
                    Vec3 dn = dash.normalize();
                    boss.setDeltaMovement(dn.scale(1.85));
                    boss.smoothRotateToward(dn, 18.0f);
                }
            } else {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.70));
            }

            // 1.65s (33t): Cú cắn chí mạng ngay tâm xoáy!
            if (biteWin.crossedImpact(prevA, currA)) {
                float lethalDmg = LeviathanConfig.get().maelstromLethalBiteDamage * boss.skillDamageScale();
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_LUNGE_BITE_RING,
                        vortexCenter.add(0.0, 1.4, 0.0), boss.getBodyForwardHorizontal(), 7.5f, 1);
                level.playSound(null, BlockPos.containing(vortexCenter), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 3.0f, 0.62f);
                ModNetworking.sendShakeNearby(level, vortexCenter, 52.0, 2.2f, 14);
                boss.damageEntitiesInRadius(level, vortexCenter, 8.0, lethalDmg, 0.95, 0.52, false);
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(18);
            }
        }
    }

    // --- SKILL 6: PHÁO ĐÀI GẦM THÉT (Deep-Sea Sonic Pulse — 1.40s / 28t, 3 sóng âm 24b phá đạn + stun 1.2s!) ---
    private static class DeepSeaSonicPulseGoal extends BaseLeviathanGoal {
        private final Set<UUID> stunnedThisSkill = new HashSet<>();

        DeepSeaSonicPulseGoal(LeviathanBossEntity boss) { super(boss, SkillState.DEEP_SEA_SONIC_PULSE); }

        @Override
        protected void onSkillStart() {
            stunnedThisSkill.clear();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.75));
            if (target != null && target.isAlive() && currA < 10) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 12.0f);
            }
            if (tick == 1) {
                level.playSound(null, boss.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.8f, 0.78f);
            }

            // 3 vòng sóng âm tròn đồng tâm sắc nét tại tick 8, 13, 18 lan rộng 24 blocks!
            HitWindow[] pulses = timeline.hitWindows();
            for (int i = 0; i < pulses.length; i++) {
                if (pulses[i].crossedImpact(prevA, currA)) {
                    Vec3 mouth = boss.getMouthWorldPosition();
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_SONIC_RING,
                            mouth, boss.getBodyForwardHorizontal(), 24.0f, i);
                    level.playSound(null, boss.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.6f, 0.86f + i * 0.12f);
                    ModNetworking.sendShakeNearby(level, mouth, 56.0, 1.55f, 10);

                    // 1. Phá hủy TOÀN BỘ đạn phép / mũi tên trong bán kính 24 blocks!
                    AABB projBox = new AABB(mouth.x - 24.5, mouth.y - 12.0, mouth.z - 24.5,
                            mouth.x + 24.5, mouth.y + 14.0, mouth.z + 24.5);
                    for (Projectile proj : level.getEntitiesOfClass(Projectile.class, projBox)) {
                        if (proj.getOwner() != boss && proj.position().distanceToSqr(mouth) <= 24.5 * 24.5) {
                            proj.discard();
                        }
                    }

                    // 2. Gây sát thương sóng âm + LÀM CHOÁNG NGƯỜI CHƠI 1.2s (24 ticks)!
                    float dmg = (LeviathanConfig.get().sonicPulseDamage * 0.45f) * boss.skillDamageScale();
                    AABB victimBox = new AABB(boss.getX() - 24.0, boss.getY() - 6.0, boss.getZ() - 24.0,
                            boss.getX() + 24.0, boss.getY() + 10.0, boss.getZ() + 24.0);
                    for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, victimBox, boss::isValidBossVictim)) {
                        if (victim.position().distanceToSqr(boss.position()) <= 24.2 * 24.2) {
                            KatanaCombatHandler.runUnparryableMagic(() ->
                                    victim.hurt(boss.damageSources().sonicBoom(boss), dmg));
                            if (stunnedThisSkill.add(victim.getUUID())) {
                                // Choáng 1.2s (24 ticks): Slowness VI + Mining Fatigue IV + Weakness II + chặn vận tốc!
                                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 5, false, true, true));
                                victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 24, 3, false, true, true));
                                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 24, 1, false, true, true));
                                victim.setDeltaMovement(Vec3.ZERO);
                                victim.hurtMarked = true;
                            }
                        }
                    }
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(16);
            }
        }
    }

    // --- SKILL 7: THỦY LÔI ĐỘN THỔ (Submerged Ambush — 2.40s / 48t, lặn 0..16t -> ẩn đuổi 16..32t -> hiện hình vọt -85° 32..48t, đớp t=37!) ---
    private static class SubmergedAmbushGoal extends BaseLeviathanGoal {
        private Vec3 trackPos = Vec3.ZERO;
        private boolean submergedEntered = false;
        private boolean emerged = false;
        private boolean bitTarget = false;

        SubmergedAmbushGoal(LeviathanBossEntity boss) { super(boss, SkillState.SUBMERGED_AMBUSH); }

        @Override
        protected void onSkillStart() {
            submergedEntered = false;
            emerged = false;
            bitTarget = false;
            LivingEntity t = boss.getTarget();
            trackPos = (t != null && t.isAlive()) ? t.position() : boss.position();
        }

        @Override
        public void stop() {
            boss.setSubmerged(false);
            super.stop();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hideWin = timeline.hitWindows()[0];   // 16..31t (ẩn bất tử dưới đất)
            HitWindow eruptWin = timeline.hitWindows()[1];  // 32..41t (hiện hình vọt -85° & đớp tại tick 37!)

            // GIAI ĐOẠN 1 (0..16t): Lặn sâu xuống mặt đất + gợn sóng vòng tròn nước/nham thạch!
            if (currA < hideWin.hitStartTick()) {
                boss.setDeltaMovement(0.0, -0.22, 0.0);
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 10.0f);
                }
                if (tick == 1 || tick == 8) {
                    double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_DIVE_RIPPLE,
                            new Vec3(boss.getX(), gy + 0.08, boss.getZ()), Vec3.ZERO, 7.5f, boss.isEnragedVisual() ? 1 : 0);
                }
                if (tick == 1) {
                    level.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 2.8f, 0.55f);
                }
                return;
            }

            // GIAI ĐOẠN 2 (16..32t): Ẩn bất tử dưới lòng đất + vòng phép 2D cảnh báo cam đỏ đuổi theo dưới chân người chơi!
            if (currA < eruptWin.hitStartTick()) {
                if (!submergedEntered) {
                    submergedEntered = true;
                    boss.setSubmerged(true);
                    boss.setDeltaMovement(Vec3.ZERO);
                }
                if (target != null && target.isAlive() && currA <= 30.0) {
                    double gy = boss.sampleGroundY(level, target.getX(), target.getZ(), target.getY());
                    trackPos = trackPos.lerp(new Vec3(target.getX(), gy + 0.08, target.getZ()), 0.36);
                }
                boss.setPos(trackPos.x, trackPos.y + 0.5, trackPos.z);
                if (tick % 3 == 0) {
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_AMBUSH_TRACK_CIRCLE,
                            trackPos, Vec3.ZERO, 6.2f, 1);
                }
                return;
            }

            // GIAI ĐOẠN 3 (t=32+): HIỆN HÌNH NGAY LẬP TỨC và phóng thẳng đứng -85° từ lòng đất vọt lên trời!
            if (!emerged) {
                emerged = true;
                boss.setSubmerged(false);
                double gy = boss.sampleGroundY(level, trackPos.x, trackPos.z, trackPos.y);
                trackPos = new Vec3(trackPos.x, gy + 0.08, trackPos.z);
                boss.teleportTo(trackPos.x, gy + 0.65, trackPos.z);
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 180.0f);
                }
                boss.snapSyncPrevAngles();
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_AMBUSH_ERUPT,
                        trackPos, Vec3.ZERO, 8.5f, boss.isEnragedVisual() ? 1 : 0);
                level.playSound(null, BlockPos.containing(trackPos), ModSounds.LEVIATHAN_ROAR, SoundSource.HOSTILE, 3.2f, 0.72f);
                level.playSound(null, BlockPos.containing(trackPos), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.2f, 0.75f);
                ModNetworking.sendShakeNearby(level, trackPos, 56.0, 2.3f, 14);
            }

            // Đớp trọn mục tiêu đúng khoảnh khắc sập hàm trên không (t=37) khi boss đang hiển thị 100%!
            if (!bitTarget && currA >= eruptWin.impactTick()) {
                bitTarget = true;
                float dmg = LeviathanConfig.get().submergedAmbushDamage * boss.skillDamageScale();
                level.playSound(null, BlockPos.containing(trackPos), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 2.8f, 0.65f);
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_LUNGE_BITE_RING,
                        trackPos.add(0.0, 2.6, 0.0), boss.getBodyForwardHorizontal(), 6.8f, 1);
                boss.damageEntitiesInRadius(level, trackPos, 7.2, dmg, 0.55, 1.05, false);
            }

            // Chuyển động trồi nhẹ mượt cùng animation vọt -85° rồi hạ về lơ lửng 1.75b!
            if (currA <= 37.0) {
                boss.setDeltaMovement(0.0, 0.24, 0.0);
            } else {
                double desiredY = trackPos.y + 1.75;
                double dy = Mth.clamp((desiredY - boss.getY()) * 0.18, -0.30, 0.15);
                boss.setDeltaMovement(0.0, dy, 0.0);
            }

            if (currA >= timeline.totalTicks()) {
                boss.setSubmerged(false);
                boss.finishSkill(18);
            }
        }
    }

    // --- SKILL 8 (TUYỆT KỸ): THỊNH NỘ CỦA BIỂN CẢ (Leviathan's Cataclysm — 2.80s / 56t, bay 12b + cột 10b + 6 chém!) ---
    private static class LeviathanCataclysmGoal extends BaseLeviathanGoal {
        private Vec3 strikeCenter = Vec3.ZERO;
        private double startGroundY = 64.0;

        LeviathanCataclysmGoal(LeviathanBossEntity boss) { super(boss, SkillState.LEVIATHAN_CATACLYSM); }

        @Override
        protected void onSkillStart() {
            ServerLevel level = (ServerLevel) boss.level();
            startGroundY = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
            LivingEntity t = boss.getTarget();
            Vec3 base = (t != null && t.isAlive()) ? t.position() : boss.position();
            double gy = boss.sampleGroundY(level, base.x, base.z, base.y);
            strikeCenter = new Vec3(base.x, gy + 0.08, base.z);
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow hw = timeline.hitWindows()[0];

            if (tick == 1) {
                boss.announceToNearby(level, Component.literal("🌊 LEVIATHAN TUNG TUYỆT KỸ: THỊNH NỘ CỦA BIỂN CẢ! 🌊")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                level.playSound(null, boss.blockPosition(), ModSounds.LEVIATHAN_PHASE_CHANGE, SoundSource.HOSTILE, 3.2f, 0.68f);
            }

            // 0.00–1.10s (0–22t): Bay vút lên độ cao 12 blocks trong dáng chữ S uy nghi!
            if (currA <= timeline.lockAimTick()) {
                double desiredY = startGroundY + 12.0;
                double dy = Mth.clamp((desiredY - boss.getY()) * 0.22, -0.3, 0.85);
                boss.setDeltaMovement(0.0, dy, 0.0);
                if (target != null && target.isAlive()) {
                    double gy = boss.sampleGroundY(level, target.getX(), target.getZ(), target.getY());
                    strikeCenter = strikeCenter.lerp(new Vec3(target.getX(), gy + 0.08, target.getZ()), 0.25);
                    boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 9.0f);
                }
                if (tick == 8) {
                    // Đại ma pháp trận 2D khổng lồ trên bầu trời (đúng đỉnh cột trụ ánh sáng 26b)!
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_CATACLYSM_SKY_CIRCLE,
                            strikeCenter.add(0.0, 26.0, 0.0), Vec3.ZERO, 13.0f, 1);
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_PRESSURE_DOMAIN_CIRCLE,
                            strikeCenter, Vec3.ZERO, 6.5f, 1);
                }
                return;
            }

            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.80));

            // 1.40s (28t): Giáng cột năng lượng thủy nhiệt đường kính 10 blocks (bán kính 5.0b) + 6 đường chém ánh sáng!
            if (hw.crossedImpact(prevA, currA)) {
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_CATACLYSM_PILLAR,
                        strikeCenter, Vec3.ZERO, 5.0f, 1); // Bán kính 5.0 -> Đường kính đúng 10 blocks!
                for (int i = 0; i < 6; i++) {
                    double ang = (Math.PI * 2.0 * i) / 6.0;
                    Vec3 sDir = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
                    ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_CATACLYSM_SLASH,
                            strikeCenter.add(0.0, 2.2, 0.0), sDir, 9.5f, i);
                }
                level.playSound(null, BlockPos.containing(strikeCenter), ModSounds.LEVIATHAN_BEAM, SoundSource.HOSTILE, 3.4f, 0.62f);
                level.playSound(null, BlockPos.containing(strikeCenter), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0f, 0.65f);
                ModNetworking.sendShakeNearby(level, strikeCenter, 96.0, 3.2f, 26);

                float mainDmg = LeviathanConfig.get().cataclysmPillarDamage * boss.skillDamageScale();
                // Cột lõi đường kính 10b (bán kính 5.5b) nhận toàn bộ sát thương cực đại; 6 đường chém bao quanh (<= 9.5b) nhận 65%!
                boss.damageEntitiesInRadius(level, strikeCenter, 5.6, mainDmg, 0.85, 0.85, true);
                boss.damageEntitiesInRadius(level, strikeCenter, 9.6, mainDmg * 0.45f, 0.95, 0.45, true);
            } else if (hw.isActive(prevA, currA) && tick % 5 == 0) {
                float tickDmg = (LeviathanConfig.get().cataclysmPillarDamage * 0.22f) * boss.skillDamageScale();
                boss.damageEntitiesInRadius(level, strikeCenter, 5.4, tickDmg, 0.25, 0.15, true);
            }

            // Hạ độ cao mềm về lơ lửng bình thường ở 0.6s cuối
            if (currA > 42) {
                double targetY = startGroundY + 2.0;
                boss.setDeltaMovement(0.0, Mth.clamp((targetY - boss.getY()) * 0.18, -0.75, 0.2), 0.0);
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(20);
            }
        }
    }

    // =========================================================================
    // IV. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG (GUARD & COUNTER — PRIORITY 1)
    // =========================================================================

    // --- GUARD 1: GIÁP VẢY ÁP SUẤT (Abyssal Scale Aegis — 1.60s / 32t, -80% ST, phản 40% x 3 gai + đẩy 5b) ---
    private static class AbyssalScaleAegisGoal extends BaseLeviathanGoal {
        AbyssalScaleAegisGoal(LeviathanBossEntity boss) { super(boss, SkillState.ABYSSAL_SCALE_AEGIS); }

        @Override
        public boolean canUse() {
            if (boss.hasPendingScaleAegis() && boss.getSkillState() == SkillState.IDLE
                    && !boss.isTransitioningPhase() && !boss.isSpawningIn() && boss.isAlive()) {
                LivingEntity t = boss.getTarget();
                if (t == null || !t.isAlive()) {
                    boss.consumePendingScaleAegis();
                    return false;
                }
                return true;
            }
            return super.canUse();
        }

        @Override
        public void start() {
            boss.consumePendingScaleAegis();
            boss.setSkillState(SkillState.ABYSSAL_SCALE_AEGIS);
            boss.setScaleAegisCooldown(Math.max(240, LeviathanConfig.get().scaleAegisCooldown));
            super.start();
        }

        @Override
        public void stop() {
            boss.setScaleAegisCooldown(Math.max(240, LeviathanConfig.get().scaleAegisCooldown));
            super.stop();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            Vec3 aim = boss.horizontalAimToward(target, boss.getBodyForwardHorizontal());
            boss.smoothRotateToward(aim, 10.0f);

            if (tick == 1) {
                Vec3 shieldPos = boss.position().add(aim.scale(3.4)).add(0.0, 2.4, 0.0);
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_AEGIS_SHIELD_CIRCLE,
                        shieldPos, aim, 4.8f, 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.4f, 0.78f);
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(10);
            }
        }
    }

    // --- GUARD 2: VÂY ĐAO GẠT KIẾM (Hydro-Fin Parry — 0.85s / 17t -> Nối thẳng Hit 1 tốc độ +50%!) ---
    private static class HydroFinParryGoal extends BaseLeviathanGoal {
        private boolean chained = false;

        HydroFinParryGoal(LeviathanBossEntity boss) { super(boss, SkillState.HYDRO_FIN_PARRY); }

        @Override
        public boolean canUse() {
            if (boss.hasPendingHydroFinParry() && boss.getSkillState() == SkillState.IDLE
                    && !boss.isTransitioningPhase() && !boss.isSpawningIn() && boss.isAlive()) {
                return true;
            }
            return super.canUse();
        }

        @Override
        public void start() {
            chained = false;
            boss.consumePendingHydroFinParry();
            UUID cid = boss.consumeCounterAttackerId();
            if (cid != null && boss.level() instanceof ServerLevel sl) {
                Entity e = sl.getEntity(cid);
                if (e instanceof LivingEntity le && le.isAlive()) {
                    boss.setTarget(le);
                }
            }
            boss.setSkillState(SkillState.HYDRO_FIN_PARRY);
            super.start();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.70));
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 18.0f);
            }
            // Kết thúc gạt kiếm ở tick 13 -> nối thẳng ngay sang Hit 1 (Thủy Quái Phệ) với tốc độ +50% (1.5x)!
            if (!chained && currA >= 13.0) {
                chained = true;
                boss.setNextLungeBiteSpeedOverride(1.50f);
                boss.setSkillState(SkillState.LUNGE_BITE);
            } else if (currA >= timeline.totalTicks()) {
                boss.finishSkill(8);
            }
        }
    }

    // --- GUARD 3: SÓNG NGẦM THOÁT THÂN (Riptide Slip-Counter — 0.95s / 19t -> đẩy 8b + lướt 10b -> nối Hit 4!) ---
    private static class RiptideSlipCounterGoal extends BaseLeviathanGoal {
        private Vec3 lateralDir = new Vec3(1, 0, 0);
        private boolean pushed = false;
        private boolean chained = false;

        RiptideSlipCounterGoal(LeviathanBossEntity boss) { super(boss, SkillState.RIPTIDE_SLIP_COUNTER); }

        @Override
        public boolean canUse() {
            if (boss.hasPendingRiptideSlip() && !boss.isTransitioningPhase() && !boss.isSpawningIn() && boss.isAlive()) {
                return true;
            }
            return super.canUse();
        }

        @Override
        public void start() {
            pushed = false;
            chained = false;
            boss.consumePendingRiptideSlip();
            UUID cid = boss.consumeCounterAttackerId();
            if (cid != null && boss.level() instanceof ServerLevel sl) {
                Entity e = sl.getEntity(cid);
                if (e instanceof LivingEntity le && le.isAlive()) {
                    boss.setTarget(le);
                }
            }
            // Khớp animation: lướt ngang về phía PHẢI boss (trùng Roll -36° của `leviathan_riptide_slip`!)
            Vec3 fwd = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
            lateralDir = new Vec3(-fwd.z, 0.0, fwd.x).normalize();
            boss.setSkillState(SkillState.RIPTIDE_SLIP_COUNTER);
            super.start();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            // Tick 5: Đập đuôi tạo sóng xung kích xanh biển đẩy lùi người chơi ra xa 8 blocks!
            if (!pushed && currA >= 5.0) {
                pushed = true;
                ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_RIPTIDE_PUSH_RING,
                        boss.position().add(0.0, 1.0, 0.0), boss.getBodyForwardHorizontal(), 9.0f, 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 2.8f, 0.85f);
                ModNetworking.sendShakeNearby(level, boss.position(), 40.0, 1.4f, 8);

                AABB box = boss.getBoundingBox().inflate(9.5, 4.0, 9.5);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    Vec3 push = victim.position().subtract(boss.position());
                    Vec3 ph = new Vec3(push.x, 0.0, push.z);
                    ph = ph.lengthSqr() > 1e-4 ? ph.normalize() : boss.getBodyForwardHorizontal();
                    // Đẩy lùi ~8 blocks!
                    victim.setDeltaMovement(ph.x * 2.10, 0.45, ph.z * 2.10);
                    victim.hurtMarked = true;
                }
            }

            // Tick 6..15: Lướt ngang sang bên sườn 10 blocks!
            if (currA >= 6.0 && currA <= 15.0) {
                boss.setDeltaMovement(lateralDir.scale(1.18));
                if (target != null && target.isAlive()) {
                    boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 16.0f);
                }
            } else {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            }

            // Tick 16: Nối thẳng ngay sang đòn Hit 4 (Cự Vĩ Quét Sóng) vào sườn người chơi!
            if (!chained && currA >= 16.0) {
                chained = true;
                boss.setSkillState(SkillState.TIDAL_TAIL_WHIP);
            } else if (currA >= timeline.totalTicks()) {
                boss.finishSkill(8);
            }
        }
    }

    // =========================================================================
    // ĐIỀU PHỐI CHỌN KỸ NĂNG (TÚI XOAY VÒNG KHÔNG LẶP — 3.0s VẬT LÝ / 8.0s PHÉP)
    // =========================================================================
    private static class LeviathanSkillSelectorGoal extends Goal {
        private final LeviathanBossEntity boss;

        LeviathanSkillSelectorGoal(LeviathanBossEntity boss) {
            this.boss = boss;
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive()
                    && !boss.isSpawningIn()
                    && !boss.isTransitioningPhase()
                    && boss.getSkillState() == SkillState.IDLE;
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive()) return;
            if (boss.getGlobalSkillRestTicks() > 0) return;

            double dist = boss.distanceTo(target);
            float hpRatio = boss.getHealth() / Math.max(1.0f, boss.getMaxHealth());

            // 1. Ưu tiên dùng 1 trong 8 Kỹ Năng Đặc Biệt khi đủ chu kỳ 8.0s (6.4s trong nước/mưa)
            if (boss.isMagicIntervalReady()) {
                List<SkillState> eligibleMagic = new ArrayList<>();
                SkillState preferred = null;

                if (boss.isSkillReady(SkillState.LEVIATHAN_CATACLYSM)
                        && (boss.getSyncedPhase() >= 2 || hpRatio <= 0.65f) && dist <= 40.0) {
                    eligibleMagic.add(SkillState.LEVIATHAN_CATACLYSM);
                    if (boss.getSyncedPhase() >= 2 && hpRatio <= 0.45f) {
                        preferred = SkillState.LEVIATHAN_CATACLYSM;
                    }
                }
                if (boss.isSkillReady(SkillState.HYDRO_THERMAL_ROAR) && dist >= 6.0 && dist <= 38.0) {
                    eligibleMagic.add(SkillState.HYDRO_THERMAL_ROAR);
                }
                if (boss.isSkillReady(SkillState.ABYSSAL_PRESSURE_DOMAIN) && dist <= 30.0) {
                    eligibleMagic.add(SkillState.ABYSSAL_PRESSURE_DOMAIN);
                }
                if (boss.isSkillReady(SkillState.HYDRO_MAGMA_BARRAGE) && dist >= 5.0 && dist <= 36.0) {
                    eligibleMagic.add(SkillState.HYDRO_MAGMA_BARRAGE);
                }
                if (boss.isSkillReady(SkillState.TSUNAMI_SURGE) && dist <= 32.0) {
                    eligibleMagic.add(SkillState.TSUNAMI_SURGE);
                }
                if (boss.isSkillReady(SkillState.MAELSTROM_VORTEX) && dist <= 26.0) {
                    eligibleMagic.add(SkillState.MAELSTROM_VORTEX);
                }
                if (boss.isSkillReady(SkillState.DEEP_SEA_SONIC_PULSE) && dist <= 24.0) {
                    eligibleMagic.add(SkillState.DEEP_SEA_SONIC_PULSE);
                }
                if (boss.isSkillReady(SkillState.SUBMERGED_AMBUSH) && dist >= 7.0 && dist <= 34.0) {
                    eligibleMagic.add(SkillState.SUBMERGED_AMBUSH);
                }

                SkillState chosen = boss.pickNextMagicFromCycle(eligibleMagic, preferred);
                if (chosen != SkillState.IDLE) {
                    startSkillWithCooldown(chosen);
                    return;
                }
            }

            // 2. Chọn 1 trong 5 Đòn Cận Chiến (tầm kích hoạt 2.5x: 0–16 blocks, chu kỳ 3.0s)
            if (boss.isMeleeIntervalReady()) {
                List<SkillState> eligibleMelee = new ArrayList<>();
                SkillState preferred = null;

                Vec3 toT = target.position().subtract(boss.position());
                double hd = Math.hypot(toT.x, toT.z);
                Vec3 tDir = hd > 1e-3 ? new Vec3(toT.x / hd, 0.0, toT.z / hd) : boss.getBodyForwardHorizontal();
                double fwdDot = tDir.dot(boss.getBodyForwardHorizontal());

                if (dist <= 13.5) eligibleMelee.add(SkillState.LUNGE_BITE);
                if (dist <= 11.5) eligibleMelee.add(SkillState.HYDRO_FIN_SLASH);
                if (dist >= 4.0 && dist <= 14.5) eligibleMelee.add(SkillState.SPIRAL_BARREL_ROLL);
                if (dist <= 16.2) {
                    eligibleMelee.add(SkillState.TIDAL_TAIL_WHIP);
                    if (fwdDot < 0.25) {
                        preferred = SkillState.TIDAL_TAIL_WHIP; // Mục tiêu đứng bên sườn hoặc sau lưng -> quật đuôi ngay!
                    }
                }
                if (dist <= 12.5) eligibleMelee.add(SkillState.ABYSSAL_BODY_SLAM);

                SkillState chosen = boss.pickNextMeleeFromCycle(eligibleMelee, preferred);
                if (chosen != SkillState.IDLE) {
                    boss.setSkillState(chosen);
                    return;
                }
            }
            // Không tự bật Giáp Vảy Áp Suất ngẫu nhiên khi đứng chờ đánh (Aegis chỉ bật phản ứng khi bị đánh dồn dập trong hurt()!)
        }

        private void startSkillWithCooldown(SkillState chosen) {
            LeviathanConfig cfg = LeviathanConfig.get();
            int baseCd = switch (chosen) {
                case HYDRO_THERMAL_ROAR -> cfg.hydroThermalRoarCooldown;
                case ABYSSAL_PRESSURE_DOMAIN -> cfg.pressureDomainCooldown;
                case HYDRO_MAGMA_BARRAGE -> cfg.hydroMagmaBarrageCooldown;
                case TSUNAMI_SURGE -> cfg.tsunamiSurgeCooldown;
                case MAELSTROM_VORTEX -> cfg.maelstromVortexCooldown;
                case DEEP_SEA_SONIC_PULSE -> cfg.sonicPulseCooldown;
                case SUBMERGED_AMBUSH -> cfg.submergedAmbushCooldown;
                case LEVIATHAN_CATACLYSM -> cfg.cataclysmCooldown;
                default -> 180;
            };
            boss.setSkillCooldown(chosen, baseCd);
            boss.setSkillState(chosen);
        }
    }

    // =========================================================================
    // DI CHUYỂN LƠ LỬNG 1.5–2.0b, BƠI SÓNG NGANG, XUNG KÍCH NGƯ LÔI & NGỦ
    // =========================================================================
    private static class LeviathanSwimChaseGoal extends Goal {
        private final LeviathanBossEntity boss;

        LeviathanSwimChaseGoal(LeviathanBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !boss.isSpawningIn() && !boss.isTransitioningPhase()
                    && boss.getSkillState() == SkillState.IDLE;
        }

        @Override
        public void stop() {
            boss.setTorpedoDashing(false);
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel level)) return;

            // Khi đang ngủ ngoài giao tranh: hạ êm xuống mặt cỏ và dừng di chuyển!
            if (boss.isLeviathanSleeping()) {
                boss.setTorpedoDashing(false);
                double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
                double dy = Mth.clamp((gy - boss.getY()) * 0.14, -0.20, 0.10);
                boss.setDeltaMovement(0.0, Math.abs(dy) < 0.02 ? 0.0 : dy, 0.0);
                return;
            }

            LivingEntity target = boss.getTarget();
            Vec3 anchor = (target != null && target.isAlive()) ? target.position() : boss.getHomeAnchor();

            if (target != null && target.isAlive()) {
                double dist = boss.distanceTo(target);
                double groundY = boss.sampleGroundY(level, boss.getX(), boss.getZ(), target.getY());
                // Lơ lửng biển sâu cách mặt đất 1.5 – 2.0 blocks (1.75b + gợn sóng êm)!
                double desiredHoverY = target.isInWater()
                        ? target.getY() + 0.5
                        : Math.max(groundY + 1.75, target.getY() + 1.65);

                // Khi ở xa (> 21b): kích hoạt Xung Kích Thủy Lôi (`leviathan_torpedo_dash`) lao vút thẳng áp sát!
                boolean torpedo = dist > 21.0;
                boss.setTorpedoDashing(torpedo);

                if (torpedo) {
                    Vec3 dest = new Vec3(target.getX(), desiredHoverY, target.getZ());
                    boss.getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, 1.75);
                    if (boss.tickCount % 5 == 0) {
                        ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_TORPEDO_STREAK,
                                boss.position().add(0.0, 1.8, 0.0), boss.getBodyForwardHorizontal(), 3.2f, 0);
                    }
                } else if (dist > 10.5) {
                    // Áp sát tầm đánh 5-Hit Combo (0–14b) bằng động tác bơi lướt trên không (`leviathan_swim_walk`)
                    Vec3 dest = new Vec3(target.getX(), desiredHoverY, target.getZ());
                    boss.getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, 1.15);
                } else {
                    // Lượn vòng mềm ở cự ly 8.5–10.5 blocks để giữ tầm đánh thoải mái & luôn quay mặt về người chơi!
                    boss.advanceOrbitAngle(boss.getSyncedPhase() >= 2 ? 0.032f : 0.022f);
                    double desiredDist = 9.5;
                    Vec3 dest = new Vec3(
                            anchor.x + Math.cos(boss.getOrbitAngle()) * desiredDist,
                            desiredHoverY,
                            anchor.z + Math.sin(boss.getOrbitAngle()) * desiredDist);
                    boss.getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, 0.92);
                }

                // Quay đầu mượt theo người chơi (kẹp cứng ±42° yaw so với thân)
                Vec3 toT = target.position().subtract(boss.position());
                if (toT.horizontalDistanceSqr() > 1e-4) {
                    float tYaw = AbstractGeoMythicBoss.wrapAngle((float) (Mth.atan2(toT.z, toT.x) * Mth.RAD_TO_DEG) - 90.0f);
                    float nextHead = AbstractGeoMythicBoss.approachAngle(boss.yHeadRot, tYaw, 6.5f);
                    float rel = Mth.clamp(Mth.wrapDegrees(nextHead - boss.yBodyRot), -42.0f, 42.0f);
                    boss.yHeadRot = AbstractGeoMythicBoss.wrapAngle(boss.yBodyRot + rel);
                    boss.yHeadRotO = AbstractGeoMythicBoss.alignPrevAngle(boss.yHeadRotO, boss.yHeadRot);
                }

                // Chống kẹt địa hình sau 3 giây (60 ticks)
                Vec3 lastPos = boss.getLastProgressPos();
                if (lastPos == null || boss.position().distanceToSqr(lastPos) >= 1.2) {
                    boss.setLastProgressPos(boss.position());
                    boss.setStuckTicks(0);
                } else if (boss.getStuckTicks() + 1 >= 60) {
                    boss.setStuckTicks(0);
                    boss.advanceOrbitAngle(1.6f);
                    Vec3 safe = findClearSpot(level, target.position());
                    boss.teleportTo(safe.x, safe.y, safe.z);
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.snapSyncPrevAngles();
                    boss.setLastProgressPos(boss.position());
                } else {
                    boss.setStuckTicks(boss.getStuckTicks() + 1);
                }
            } else {
                // Ngoài giao tranh (trước khi ngủ): lơ lửng êm ở độ cao 1.75 blocks quanh homeAnchor
                boss.setTorpedoDashing(false);
                double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), anchor.y);
                double dy = Mth.clamp((gy + 1.75 - boss.getY()) * 0.10, -0.15, 0.15);
                boss.setDeltaMovement(boss.getDeltaMovement().x * 0.80, dy, boss.getDeltaMovement().z * 0.80);
            }
        }

        private Vec3 findClearSpot(ServerLevel level, Vec3 targetPos) {
            double rad = 11.0;
            for (int i = 0; i < 8; i++) {
                double a = (Math.PI * 2.0 * i) / 8.0;
                double cx = targetPos.x + Math.cos(a) * rad;
                double cz = targetPos.z + Math.sin(a) * rad;
                double cy = boss.sampleGroundY(level, cx, cz, targetPos.y) + 2.0;
                BlockPos bp = BlockPos.containing(cx, cy, cz);
                if (level.getBlockState(bp).isAir() && level.getBlockState(bp.above(3)).isAir()) {
                    return new Vec3(cx, cy, cz);
                }
            }
            return new Vec3(targetPos.x, targetPos.y + 4.5, targetPos.z);
        }
    }
}

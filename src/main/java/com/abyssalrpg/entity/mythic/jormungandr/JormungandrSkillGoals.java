package com.abyssalrpg.entity.mythic.jormungandr;

import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.JormungandrConfig;
import com.abyssalrpg.entity.mythic.AbstractGeoMythicBoss;
import com.abyssalrpg.entity.mythic.JormungandrBossEntity;
import com.abyssalrpg.entity.mythic.JormungandrBossEntity.SkillState;
import com.abyssalrpg.network.JormungandrVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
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
 * Toàn bộ hệ thống AI & Kỹ Năng v4 cho Boss Rắn Hổ Mang Thần Thoại Jörmungandr:
 * - III. 5-Hit Melee Combo (tầm 2.5x: 10–18 blocks, giãn nhịp 3.0s/60t, aim thẳng mục tiêu, gây lan AoE!):
 *     1. Độc Nha Phóng Kích (Viper Strike — 0–12b)
 *     2. Hắc Giác Hoành Tảo (Hood Sweep — 0–10b, cung 150°)
 *     3. Cự Vĩ Quất Roi (Colossal Tail Whip — 0–16b, cung 200°)
 *     4. Thiết Vĩ Giáng Đỉnh (Tail Spear Slam — 8–18b, nứt đất tím)
 *     5. Mãng Xà Cuộn Siết (Constrictor Spin — r=12b, xoay 360°)
 * - IV. 8 Kỹ Năng Đặc Biệt Anime (giãn nhịp 8.0s/160t, vòng phép 2D Fairy Tail, gây lan đa mục tiêu!):
 *     1. Hắc Độc Long Hống (Abyssal Venom Roar — 3 vòng phép + luồng lửa độc UV-Scrolling 35b)
 *     2. Độc Nha Mưa Rơi (Venom Fang Barrage — 7 vòng phép trời + 7 mũi nanh)
 *     3. Địa Long Đột Kích (Subterranean Ambush — độn thổ đuổi vòng đỏ -> phóng vọt -85° đớp)
 *     4. Tử Vong Triền Nhiễu (Coiling Death Domain — đại trận 14b + gai vảy đen trồi mặt đất)
 *     5. Bạo Phong Bạnh Cổ (Cobra Hood Gale Slash — 2 kiếm khí chữ X bay 30b)
 *     6. Huyễn Ảnh Phân Thân Xà (Phantom Serpent Mirage — 2 bóng ma kẹp sườn + boss cắn trực diện)
 *     7. Áp Lực Thần Xà (Gorgon's Crimson Glare — vòng phép con mắt đỏ + nón 22b hóa đá 2.0s nếu nhìn boss!)
 *     8. Tận Thế Xà Thần (World-Eater — Tuyệt Kỹ bật nhảy há hàm 75° + nổ năng lượng r=18b!)
 * - V. 3 Thế Đỡ Đòn & Phản Công:
 *     1. Khiên Bạnh Cổ Hổ Mang (Hood Aegis — giảm 80% + phản 35% bằng 3 gai độc)
 *     2. Lắc Đầu Gạt Kiếm (Fang Deflect — 35% Parry -> nối thẳng Hit 1 nhanh +50%!)
 *     3. Lột Xác Thuấn Di (Shed-Skin Slip — mất >15% HP/2s -> để lại vỏ xác + thuấn di 10b sau lưng quật Hit 3!)
 */
public final class JormungandrSkillGoals {
    private JormungandrSkillGoals() {}

    public static void registerAll(JormungandrBossEntity boss, GoalSelector goals) {
        // Ưu tiên 1: 3 Thế Đỡ Đòn & Phản Công
        goals.addGoal(1, new ShedSkinSlipGoal(boss));
        goals.addGoal(1, new FangDeflectCounterGoal(boss));
        goals.addGoal(1, new HoodAegisGoal(boss));

        // Ưu tiên 2: 5 Đòn Đánh Thường & 8 Kỹ Năng Đặc Biệt
        goals.addGoal(2, new ViperStrikeGoal(boss));
        goals.addGoal(2, new HoodSweepGoal(boss));
        goals.addGoal(2, new TailWhipGoal(boss));
        goals.addGoal(2, new TailSpearSlamGoal(boss));
        goals.addGoal(2, new ConstrictorSpinGoal(boss));

        goals.addGoal(2, new VenomRoarGoal(boss));
        goals.addGoal(2, new FangBarrageGoal(boss));
        goals.addGoal(2, new SubterraneanAmbushGoal(boss));
        goals.addGoal(2, new CoilingDeathDomainGoal(boss));
        goals.addGoal(2, new HoodGaleSlashGoal(boss));
        goals.addGoal(2, new PhantomMirageGoal(boss));
        goals.addGoal(2, new GorgonGlareGoal(boss));
        goals.addGoal(2, new WorldEaterGoal(boss));

        // Ưu tiên 3: Bộ chọn kỹ năng thông minh (túi xoay vòng không lặp, giãn nhịp 3s vật lý / 8s phép)
        goals.addGoal(3, new SerpentSkillSelectorGoal(boss));
        // Ưu tiên 4: Trườn truy đuổi (`serpent_slither_walk` / `serpent_sprint_charge` với hysteresis chống quay vòng)
        goals.addGoal(4, new SerpentChaseGoal(boss));
    }

    // =========================================================================
    // LỚP CHA CHUNG CHO MỌI SKILL JÖRMUNGANDR
    // =========================================================================
    private abstract static class BaseSerpentSkillGoal extends Goal {
        protected final JormungandrBossEntity boss;
        protected final SkillState ownedState;
        protected final String animKey;
        protected int tick = 0;

        BaseSerpentSkillGoal(JormungandrBossEntity boss, SkillState ownedState, String animKey) {
            this.boss = boss;
            this.ownedState = ownedState;
            this.animKey = animKey;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return boss.isAlive() && !boss.isRotationLocked() && !boss.isTransitioningPhase()
                    && boss.getSkillState() == ownedState;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            this.tick = 0;
            boss.setSerpentSleeping(false);
            boss.setSprintingCharge(false);
            boss.getNavigation().stop();
            boss.setActionSpeedMultiplier(1.0f);
            boss.setHeadAnimationLocked(true);
            if (animKey != null && !animKey.isEmpty()) {
                boss.playActionAnim(animKey);
            }
            onSkillStart();
        }

        protected void onSkillStart() {}

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            this.tick++;
            onSkillTick(sl, boss.getTarget(), this.tick);
        }

        protected abstract void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t);

        @Override
        public void stop() {
            if (boss.getSkillState() == ownedState) {
                boss.finishSkill(12);
            }
        }

        protected void faceTarget(@Nullable LivingEntity target, float degPerTick) {
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(target.position().subtract(boss.position()),
                        degPerTick, (float) JormungandrConfig.get().phase2TurnSpeedMultiplier);
            }
        }

        protected Vec3 aimHoriz(@Nullable LivingEntity target) {
            return boss.horizontalAimToward(target, boss.getBodyForwardHorizontal());
        }

        protected void applyVenom(LivingEntity v, int ticksCap) {
            int dur = Math.min(ticksCap, JormungandrConfig.get().venomDurationTicks);
            if (dur > 0) v.addEffect(new MobEffectInstance(MobEffects.POISON, dur, 1));
        }

        protected Vec3 groundAt(ServerLevel level, double x, double z, double hintY) {
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            if (Math.abs(y - hintY) > 12.0) y = Mth.floor(hintY);
            return new Vec3(x, y, z);
        }

        protected static Vec3 rotateY(Vec3 v, double rad) {
            double c = Math.cos(rad), s = Math.sin(rad);
            return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
        }

        protected void damageFan(ServerLevel level, Vec3 origin, Vec3 dir, double range, double halfAngleDeg,
                                 float dmg, double knockHoriz, double knockUp, boolean magic, boolean resetIframes) {
            double cosLim = Math.cos(Math.toRadians(halfAngleDeg));
            AABB box = new AABB(origin.x - range, origin.y - 3.0, origin.z - range,
                    origin.x + range, origin.y + 6.5, origin.z + range);
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                Vec3 rel = v.position().subtract(origin);
                double h = Math.hypot(rel.x, rel.z);
                if (h > range) continue;
                if (h > 3.2 && halfAngleDeg < 179.0) {
                    double dot = (rel.x * dir.x + rel.z * dir.z) / h;
                    if (dot < cosLim) continue;
                }
                if (resetIframes) v.invulnerableTime = 0;
                if (magic) {
                    KatanaCombatHandler.runUnparryableMagic(() -> v.hurt(level.damageSources().mobAttack(boss), dmg));
                } else {
                    v.hurt(level.damageSources().mobAttack(boss), dmg);
                }
                if (knockHoriz > 0.0 || knockUp > 0.0) {
                    Vec3 kb = h > 0.1 ? new Vec3(rel.x / h, 0.0, rel.z / h) : dir;
                    v.setDeltaMovement(v.getDeltaMovement().add(kb.x * knockHoriz, knockUp, kb.z * knockHoriz));
                    v.hurtMarked = true;
                }
            }
        }

        protected void damageRadius(ServerLevel level, Vec3 center, double radius, float dmg,
                                    double knockHoriz, double knockUp, boolean magic, boolean venom) {
            AABB box = new AABB(center.x - radius, center.y - 3.0, center.z - radius,
                    center.x + radius, center.y + 7.0, center.z + radius);
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                double h = Math.hypot(v.getX() - center.x, v.getZ() - center.z);
                if (h > radius) continue;
                if (magic) {
                    KatanaCombatHandler.runUnparryableMagic(() -> v.hurt(level.damageSources().mobAttack(boss), dmg));
                } else {
                    v.hurt(level.damageSources().mobAttack(boss), dmg);
                }
                if (venom) applyVenom(v, 100);
                if (knockHoriz > 0.0 || knockUp > 0.0) {
                    Vec3 away = v.position().subtract(center);
                    double len = Math.max(0.1, Math.hypot(away.x, away.z));
                    v.setDeltaMovement(v.getDeltaMovement().add((away.x / len) * knockHoriz, knockUp, (away.z / len) * knockHoriz));
                    v.hurtMarked = true;
                }
            }
        }

        protected boolean hasLineOfSight(ServerLevel level, Vec3 from, Vec3 to) {
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
            return hit.getType() == HitResult.Type.MISS;
        }
    }

    // =========================================================================
    // III. COMBO ĐÁNH THƯỜNG 5 NHỊP (TẦM 2.5x, AIM CHUẨN MỤC TIÊU, GÂY LAN AoE!)
    // =========================================================================

    /** Hit 1: Độc Nha Phóng Kích (Viper Strike — 0.85s / 17t): kéo gập cổ chữ Z -> phóng cắn 12b + sóng đỏ tím! */
    private static final class ViperStrikeGoal extends BaseSerpentSkillGoal {
        ViperStrikeGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.VIPER_STRIKE, "viper_strike");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t < 8) {
                faceTarget(target, 16.0f);
                return;
            }
            if (t == 8) {
                if (target != null && target.isAlive()) boss.facePositionImmediately(target.position());
                Vec3 dir = aimHoriz(target);
                double strikeDist = (target != null && target.isAlive())
                        ? Mth.clamp(Math.hypot(target.getX() - boss.getX(), target.getZ() - boss.getZ()), 1.5, 11.5)
                        : 7.5;
                Vec3 bitePt = boss.position().add(dir.scale(strikeDist));
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_STRIKE, 2.2f, 0.88f);
                ModNetworking.sendShakeNearby(level, bitePt, 36.0, 1.5f, 10);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_VIPER_STRIKE_SHOCK,
                        bitePt, dir, 4.6f, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().viperStrikeDamage);
                Vec3 right = new Vec3(-dir.z, 0.0, dir.x);
                // Quét dọc hành lang phóng đầu 0..12.5b để không bao giờ trượt ở mọi cự ly gần/trung!
                Set<UUID> hit = new HashSet<>();
                for (double d = 0.0; d <= 12.5; d += 2.2) {
                    Vec3 p = boss.position().add(dir.scale(d));
                    AABB box = new AABB(p.x - 3.2, boss.getY() - 2.0, p.z - 3.2, p.x + 3.2, boss.getY() + 5.5, p.z + 3.2);
                    for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                        if (hit.add(v.getUUID())) {
                            v.hurt(level.damageSources().mobAttack(boss), dmg);
                            applyVenom(v, 100);
                            // Giật mạnh sang ngang đúng mô tả Viper Strike!
                            v.setDeltaMovement(v.getDeltaMovement().add(right.x * 1.15 + dir.x * 0.45, 0.36, right.z * 1.15 + dir.z * 0.45));
                            v.hurtMarked = true;
                        }
                    }
                }
            }
            if (t >= 17) {
                boss.finishSkill(10);
            }
        }
    }

    /** Hit 2: Hắc Giác Hoành Tảo (Hood Sweep — 0.85s / 17t): vặn ngực -65° -> +65°, vệt chém tím đỏ 150° (0–10b)! */
    private static final class HoodSweepGoal extends BaseSerpentSkillGoal {
        HoodSweepGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.HOOD_SWEEP, "hood_sweep");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t < 8) {
                faceTarget(target, 16.0f);
                return;
            }
            if (t == 8) {
                if (target != null && target.isAlive()) boss.facePositionImmediately(target.position());
                Vec3 dir = aimHoriz(target);
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_FLARE, 2.0f, 1.05f);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.5f, 0.72f);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_HOOD_SWEEP_ARC,
                        boss.position(), dir, 10.8f, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().hoodSweepDamage);
                damageFan(level, boss.position(), dir, 10.8, 78.0, dmg, 1.05, 0.30, false, false);
            }
            if (t >= 17) boss.finishSkill(10);
        }
    }

    /** Hit 3: Cự Vĩ Quất Roi (Colossal Tail Whip — 1.00s / 20t): quét đuôi cung 200° sát cỏ (0–16b), hất văng ngang! */
    private static final class TailWhipGoal extends BaseSerpentSkillGoal {
        TailWhipGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.TAIL_WHIP, "tail_whip");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t == 11) {
                Vec3 sweepDir = aimHoriz(target);
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_SLAM, 2.2f, 0.85f);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.8f, 0.58f);
                ModNetworking.sendShakeNearby(level, boss.position(), 44.0, 1.65f, 12);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_TAIL_WHIP_ARC,
                        boss.position(), sweepDir, 16.5f, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().tailWhipDamage);
                damageFan(level, boss.position(), sweepDir, 16.5, 105.0, dmg, 1.65, 0.48, false, false);
            }
            if (t >= 20) boss.finishSkill(12);
        }
    }

    /** Hit 4: Thiết Vĩ Giáng Đỉnh (Tail Spear Slam — 1.05s / 21t): dựng đuôi -> quật dọc như giáo (8–18b), đường nứt tím! */
    private static final class TailSpearSlamGoal extends BaseSerpentSkillGoal {
        TailSpearSlamGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.TAIL_SPEAR_SLAM, "tail_spear_slam");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t == 12) {
                Vec3 dir = aimHoriz(target);
                double slamDist = (target != null && target.isAlive())
                        ? Mth.clamp(Math.hypot(target.getX() - boss.getX(), target.getZ() - boss.getZ()), 2.5, 18.0)
                        : 12.5;
                Vec3 impact = groundAt(level, boss.getX() + dir.x * slamDist, boss.getZ() + dir.z * slamDist, boss.getY());
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_SLAM, 2.5f, 0.65f);
                ModNetworking.sendShakeNearby(level, impact, 52.0, 2.1f, 14);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_TAIL_SPEAR_CRACK,
                        impact, dir, 11.5f, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().tailSpearSlamDamage);
                damageRadius(level, impact, 7.6, dmg, 1.15, 0.62, false, false);
            }
            if (t >= 21) boss.finishSkill(12);
        }
    }

    /** Hit 5: Mãng Xà Cuộn Siết (Constrictor Spin — 1.00s / 20t): xoay tròn 360° r=12b, hút nhẹ rồi hất tung! */
    private static final class ConstrictorSpinGoal extends BaseSerpentSkillGoal {
        ConstrictorSpinGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.CONSTRICTOR_SPIN, "constrictor_spin");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t == 6) {
                // Hút nhẹ mục tiêu quanh 12.5 blocks vào giữa vòng xoay
                AABB box = boss.getBoundingBox().inflate(12.5);
                for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    Vec3 pull = boss.position().subtract(v.position());
                    double h = Math.hypot(pull.x, pull.z);
                    if (h > 2.0 && h <= 12.5) {
                        v.setDeltaMovement(v.getDeltaMovement().add((pull.x / h) * 0.85, 0.14, (pull.z / h) * 0.85));
                        v.hurtMarked = true;
                    }
                }
            }
            if (t == 11) {
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_SLAM, 2.4f, 0.78f);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.6f, 0.68f);
                ModNetworking.sendShakeNearby(level, boss.position(), 48.0, 1.9f, 12);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_CONSTRICTOR_RING,
                        boss.position(), boss.getBodyForwardHorizontal(), 12.4f, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().constrictorSpinDamage);
                damageRadius(level, boss.position(), 12.4, dmg, 0.95, 0.82, false, true);
            }
            if (t >= 20) boss.finishSkill(12);
        }
    }

    // =========================================================================
    // IV. 8 KỸ NĂNG ĐẶC BIỆT (FAIRY TAIL 2D CIRCLES & MYTHIC SERPENT SKILLS)
    // =========================================================================

    /** Skill 1: Hắc Độc Long Hống (Abyssal Venom Roar — 2.20s / 44t): 3 vòng phép Fairy Tail + luồng lửa độc 35b! */
    private static final class VenomRoarGoal extends BaseSerpentSkillGoal {
        private Vec3 baseAimDir = new Vec3(0, 0, 1);

        VenomRoarGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.VENOM_ROAR, "venom_roar");
        }

        @Override
        protected void onSkillStart() {
            LivingEntity t = boss.getTarget();
            this.baseAimDir = aimHoriz(t);
            if (boss.level() instanceof ServerLevel sl) {
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_ROAR, 2.4f, 0.72f);
            }
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            Vec3 mouth = boss.getMouthWorldPos();
            if (t < 14) {
                faceTarget(target, 14.0f);
                if (target != null && target.isAlive()) {
                    Vec3 aim3D = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(mouth);
                    if (aim3D.lengthSqr() > 1e-4) this.baseAimDir = aim3D.normalize();
                }
                if (t == 6) {
                    // 3 vòng phép 2D kiểu Fairy Tail tím-đỏ xếp dọc trục bắn trước mõm!
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_VENOM_ROAR_CIRCLES,
                            mouth.add(baseAimDir.scale(1.8)), baseAimDir, 3.8f, 0);
                }
                return;
            }
            if (t >= 14 && t <= 38) {
                // Cập nhật hướng 3D trực tiếp vào mục tiêu + quét ngang nhẹ (±22°) để cả cận sát & tầm xa đều trúng!
                if (target != null && target.isAlive()) {
                    Vec3 liveAim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(mouth);
                    if (liveAim.lengthSqr() > 1e-4) {
                        this.baseAimDir = this.baseAimDir.lerp(liveAim.normalize(), 0.25).normalize();
                        faceTarget(target, 9.0f);
                    }
                }
                double sweepProgress = (t - 14) / 24.0;
                double sweepDeg = Mth.lerp(sweepProgress, -18.0, 18.0);
                Vec3 beamDir = rotateY(this.baseAimDir, Math.toRadians(sweepDeg)).normalize();
                double beamLen = 35.0;

                if (t == 14) {
                    boss.playScaledSound(level, ModSounds.JORMUNGANDR_SPIT, 2.8f, 0.62f);
                    ModNetworking.sendShakeNearby(level, boss.position(), 58.0, 1.8f, 18);
                }
                if ((t - 14) % 2 == 0) {
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_VENOM_ROAR_BEAM,
                            mouth.add(beamDir.scale(1.0)), beamDir, (float) beamLen, 0);
                }
                if ((t - 14) % 4 == 0) {
                    float dmg = boss.scaledDamage(JormungandrConfig.get().venomRoarTickDamage);
                    Vec3 end = mouth.add(beamDir.scale(beamLen));
                    AABB box = new AABB(mouth, end).inflate(3.4);
                    for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                        Vec3 center = v.position().add(0, v.getBbHeight() * 0.5, 0);
                        Vec3 rel = center.subtract(mouth);
                        double proj = Mth.clamp(rel.dot(beamDir), 0.0, beamLen);
                        Vec3 closest = mouth.add(beamDir.scale(proj));
                        if (closest.distanceTo(center) <= 3.1 && hasLineOfSight(level, mouth, center)) {
                            KatanaCombatHandler.runUnparryableMagic(() ->
                                    v.hurt(level.damageSources().mobAttack(boss), dmg));
                            v.igniteForSeconds(4);
                            applyVenom(v, 100);
                            v.setDeltaMovement(v.getDeltaMovement().add(beamDir.x * 0.45, 0.14, beamDir.z * 0.45));
                            v.hurtMarked = true;
                        }
                    }
                    // Để lại ngọn lửa tím/xanh độc trên mặt cỏ dọc đường quét (tự tắt sau 5s, không phá map!)
                    for (double d = 6.0; d <= 30.0; d += 8.0) {
                        Vec3 g = groundAt(level, mouth.x + beamDir.x * d, mouth.z + beamDir.z * d, boss.getY());
                        boss.igniteTemporaryVenomFire(level, BlockPos.containing(g), 100);
                        boss.addVenomPuddle(g, 2.4f, boss.scaledDamage(JormungandrConfig.get().venomFirePatchTickDamage), 90);
                    }
                }
            }
            if (t >= 44) boss.finishSkill(14);
        }
    }

    /** Skill 2: Độc Nha Mưa Rơi (Venom Fang Barrage — 1.60s / 32t): ngửa đầu -65°, 7 vòng phép trời bắn 7 mũi nanh! */
    private static final class FangBarrageGoal extends BaseSerpentSkillGoal {
        private final List<Vec3> skyPoints = new ArrayList<>();
        private final List<Vec3> groundTargets = new ArrayList<>();

        FangBarrageGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.FANG_BARRAGE, "fang_barrage");
        }

        @Override
        protected void onSkillStart() {
            skyPoints.clear();
            groundTargets.clear();
            if (boss.level() instanceof ServerLevel sl) {
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_ROAR, 2.6f, 1.35f); // Tiếng rít chói tai!
            }
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            faceTarget(target, 8.0f);
            if (t == 8) {
                Vec3 center = (target != null && target.isAlive()) ? target.position() : boss.position().add(aimHoriz(null).scale(14.0));
                for (int i = 0; i < 7; i++) {
                    double ang = (Math.PI * 2.0 * i) / 7.0;
                    double rad = (i == 0) ? 0.5 : (3.2 + (i % 3) * 2.2);
                    Vec3 g = groundAt(level, center.x + Math.cos(ang) * rad, center.z + Math.sin(ang) * rad, center.y);
                    Vec3 sky = g.add((level.random.nextDouble() - 0.5) * 4.0, 15.0 + (i % 3) * 2.0, (level.random.nextDouble() - 0.5) * 4.0);
                    skyPoints.add(sky);
                    groundTargets.add(g);
                    // 7 vòng phép thuật 2D màu tím đen trên không trung!
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_FANG_BARRAGE_CIRCLE,
                            sky, Vec3.ZERO, 2.8f, i);
                }
            }
            // Phóng liên tiếp 7 mũi nanh sắc lẹm cắm thẳng xuống vị trí người chơi (từ t=12..24, mỗi 2t 1 mũi!)
            if (t >= 12 && t <= 24 && (t - 12) % 2 == 0) {
                int idx = (t - 12) / 2;
                if (idx < skyPoints.size()) {
                    Vec3 sky = skyPoints.get(idx);
                    Vec3 impact = (idx == 0 && target != null && target.isAlive())
                            ? target.position()
                            : groundTargets.get(idx);
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_FANG_BARRAGE_STREAK,
                            sky, impact.subtract(sky), 1.0f, idx);
                    level.playSound(null, BlockPos.containing(impact), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.5f, 1.35f);
                    float dmg = boss.scaledDamage(JormungandrConfig.get().fangBarrageDamage);
                    damageRadius(level, impact, 4.2, dmg, 0.65, 0.38, true, true);
                    boss.igniteTemporaryVenomFire(level, BlockPos.containing(impact), 90);
                    boss.addVenomPuddle(impact, 2.8f, boss.scaledDamage(JormungandrConfig.get().venomFirePatchTickDamage), 90);
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_VENOM_FIRE_PATCH,
                            impact, Vec3.ZERO, 3.0f, 90);
                }
            }
            if (t >= 32) boss.finishSkill(14);
        }
    }

    /** Skill 3: Địa Long Đột Kích (Subterranean Ambush — 2.40s / 48t): độn thổ 0.8s -> vòng đỏ đuổi 0.8s -> vọt -85° đớp! */
    private static final class SubterraneanAmbushGoal extends BaseSerpentSkillGoal {
        private Vec3 ambushPos = Vec3.ZERO;

        SubterraneanAmbushGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.SUBTERRANEAN_AMBUSH, "subterranean_ambush");
        }

        @Override
        protected void onSkillStart() {
            this.ambushPos = boss.getTarget() != null ? boss.getTarget().position() : boss.position();
            if (boss.level() instanceof ServerLevel sl) {
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_BURROW, 2.2f, 0.65f);
            }
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t == 15) {
                boss.setBurrowed(true);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()),
                        boss.getX(), boss.getY() + 0.5, boss.getZ(), 20, 1.6, 0.5, 1.6, 0.14);
            }
            // 0.80s - 1.60s (16..31t): Vòng phép 2D đỏ tím đuổi theo sát dưới chân người chơi!
            if (t >= 16 && t <= 31) {
                if (target != null && target.isAlive() && t <= 27) {
                    this.ambushPos = AbstractGeoMythicBoss.findSafeLandingPosition(level, target.position(), boss.position(), 5);
                }
                if (t % 3 == 0) {
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_AMBUSH_TRACK_CIRCLE,
                            ambushPos, Vec3.ZERO, 5.2f, 0);
                }
                return;
            }
            // 1.60s (32t): Phóng vọt thẳng từ lòng đất lên trời (-85°) đớp trọn mục tiêu!
            if (t == 32) {
                boss.setBurrowed(false);
                boss.teleportTo(ambushPos.x, ambushPos.y, ambushPos.z);
                if (target != null && target.isAlive()) boss.facePositionImmediately(target.position());
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_STRIKE, 2.8f, 0.62f);
                ModNetworking.sendShakeNearby(level, ambushPos, 60.0, 2.6f, 18);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_AMBUSH_ERUPT,
                        ambushPos, Vec3.ZERO, 8.8f, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().subterraneanAmbushDamage);
                damageRadius(level, ambushPos, 6.8, dmg, 0.90, 1.15, true, true);
            }
            // 2.25s (45t): Rơi mạnh xuống đất tạo sóng xung kích thứ 2!
            if (t == 45) {
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_SLAM, 2.4f, 0.68f);
                ModNetworking.sendShakeNearby(level, boss.position(), 52.0, 1.8f, 12);
                damageRadius(level, boss.position(), 8.5, boss.scaledDamage(JormungandrConfig.get().subterraneanAmbushDamage * 0.65f),
                        1.10, 0.45, true, false);
            }
            if (t >= 48) boss.finishSkill(14);
        }
    }

    /** Skill 4: Tử Vong Triền Nhiễu (Coiling Death Domain — 1.80s / 36t): đại trận 2D r=14b -> trồi gai vảy đen! */
    private static final class CoilingDeathDomainGoal extends BaseSerpentSkillGoal {
        private Vec3 domainCenter = Vec3.ZERO;

        CoilingDeathDomainGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.COILING_DEATH_DOMAIN, "coiling_death_domain");
        }

        @Override
        protected void onSkillStart() {
            LivingEntity t = boss.getTarget();
            this.domainCenter = (t != null && t.isAlive()) ? t.position() : boss.position();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t == 6) {
                // Trượt nhanh áp sát mép vòng vây & quay đầu vào tâm đại ma pháp trận!
                Vec3 dirToCenter = domainCenter.subtract(boss.position());
                double h = Math.hypot(dirToCenter.x, dirToCenter.z);
                if (h > 11.0 && h < 34.0) {
                    Vec3 edge = domainCenter.subtract(new Vec3(dirToCenter.x / h, 0.0, dirToCenter.z / h).scale(10.0));
                    Vec3 safe = AbstractGeoMythicBoss.findSafeLandingPosition(level, edge, boss.position(), 5);
                    boss.teleportTo(safe.x, safe.y, safe.z);
                }
                boss.facePositionImmediately(domainCenter);
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_FLARE, 2.6f, 0.72f);
                // Đại ma pháp trận 2D phẳng kiểu Fairy Tail bán kính 14 blocks!
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_COILING_DOMAIN_CIRCLE,
                        domainCenter, Vec3.ZERO, 14.0f, 0);
            }
            // Sau 0.70s (t = 20): hàng loạt gai vảy đen sắc nhọn trồi lên đâm xuyên MỌI mục tiêu trong bán kính 14b!
            if (t == 20) {
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_SLAM, 2.8f, 0.62f);
                level.playSound(null, BlockPos.containing(domainCenter), SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 2.4f, 0.58f);
                ModNetworking.sendShakeNearby(level, domainCenter, 68.0, 2.4f, 18);

                for (int i = 0; i < 16; i++) {
                    double ang = (Math.PI * 2.0 * i) / 16.0;
                    double rad = (i % 2 == 0) ? 5.5 : 11.2;
                    Vec3 spPos = groundAt(level, domainCenter.x + Math.cos(ang) * rad, domainCenter.z + Math.sin(ang) * rad, domainCenter.y);
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_COILING_DOMAIN_SPIKE,
                            spPos, Vec3.ZERO, 5.8f + (i % 3) * 0.8f, i);
                }
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_COILING_DOMAIN_SPIKE,
                        domainCenter, Vec3.ZERO, 7.2f, 99);

                float dmg = boss.scaledDamage(JormungandrConfig.get().coilingDeathDamage);
                damageRadius(level, domainCenter, 14.0, dmg, 0.75, 0.88, true, true);
            }
            if (t >= 36) boss.finishSkill(14);
        }
    }

    /** Skill 5: Bạo Phong Bạnh Cổ (Cobra Hood Gale Slash — 1.30s / 26t): 2 lưỡi liềm kiếm khí chữ X bay 30 blocks! */
    private static final class HoodGaleSlashGoal extends BaseSerpentSkillGoal {
        HoodGaleSlashGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.HOOD_GALE_SLASH, "hood_gale_slash");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t < 19) faceTarget(target, 14.0f);
            if (t == 9 || t == 18) {
                int idx = (t == 9) ? 0 : 1;
                if (target != null && target.isAlive()) boss.facePositionImmediately(target.position());
                Vec3 origin = boss.serpentModelPointToWorld(idx == 0 ? 18.0f : -18.0f, 52.0f, -20.0f);
                Vec3 aim = (target != null && target.isAlive())
                        ? target.position().add(0, 1.0, 0).subtract(origin).normalize()
                        : boss.getBodyForwardHorizontal();
                Vec3 flatAim = new Vec3(aim.x, Mth.clamp(aim.y, -0.25, 0.25), aim.z).normalize();

                float dmg = boss.scaledDamage(JormungandrConfig.get().hoodGaleSlashDamage);
                boss.spawnGaleBlade(origin, flatAim, 30.0, dmg);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_HOOD_GALE_SLASH,
                        origin, flatAim, 30.0f, idx);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.8f, idx == 0 ? 0.92f : 0.78f);
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_FLARE, 2.0f, 1.12f);
            }
            if (t >= 26) boss.finishSkill(12);
        }
    }

    /** Skill 6: Huyễn Ảnh Phân Thân Xà (Phantom Serpent Mirage — 1.50s / 30t): 2 bóng ma hai sườn + boss thật cắn kẹp! */
    private static final class PhantomMirageGoal extends BaseSerpentSkillGoal {
        PhantomMirageGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.PHANTOM_MIRAGE, "phantom_mirage");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t < 18) faceTarget(target, 14.0f);
            if (t == 12) {
                // Triệu hồi 2 bóng ma rắn đen mờ hai bên sườn lao vào kẹp mục tiêu!
                Vec3 tgtPos = (target != null && target.isAlive()) ? target.position() : boss.position().add(aimHoriz(null).scale(10.0));
                Vec3 fwd = aimHoriz(target);
                Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
                Vec3 leftSpawn = tgtPos.subtract(right.scale(10.5));
                Vec3 rightSpawn = tgtPos.add(right.scale(10.5));
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_PHANTOM_MIRAGE_LUNGE,
                        leftSpawn, tgtPos.subtract(leftSpawn), 1.4f, 0);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_PHANTOM_MIRAGE_LUNGE,
                        rightSpawn, tgtPos.subtract(rightSpawn), 1.4f, 1);
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_FLARE, 2.3f, 1.18f);
            }
            if (t == 19) {
                // Cả 2 bóng ma & đòn cắn chính diện của boss thật đồng loạt kẹp nát mục tiêu!
                if (target != null && target.isAlive()) boss.facePositionImmediately(target.position());
                Vec3 dir = aimHoriz(target);
                double strikeDist = (target != null && target.isAlive())
                        ? Mth.clamp(Math.hypot(target.getX() - boss.getX(), target.getZ() - boss.getZ()), 1.5, 14.0)
                        : 9.0;
                Vec3 clampCenter = boss.position().add(dir.scale(strikeDist));
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_STRIKE, 2.6f, 0.80f);
                ModNetworking.sendShakeNearby(level, clampCenter, 48.0, 2.0f, 12);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_VIPER_STRIKE_SHOCK,
                        clampCenter, dir, 6.2f, 0);

                float mirageDmg = boss.scaledDamage(JormungandrConfig.get().phantomMirageDamage);
                // Đòn kẹp từ 2 bóng ma + cú đớp trực diện (gây lan toàn bộ mục tiêu trong vùng kẹp!)
                damageRadius(level, clampCenter, 6.4, mirageDmg * 1.45f, 0.45, 0.48, true, true);
            }
            if (t >= 30) boss.finishSkill(14);
        }
    }

    /** Skill 7: Áp Lực Thần Xà (Gorgon's Crimson Glare — 1.40s / 28t): nón ánh sáng đỏ 22b, hóa đá Stun 2.0s nếu nhìn boss! */
    private static final class GorgonGlareGoal extends BaseSerpentSkillGoal {
        GorgonGlareGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.GORGON_GLARE, "gorgon_glare");
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t < 11) faceTarget(target, 15.0f);
            if (t == 11) {
                if (target != null && target.isAlive()) boss.facePositionImmediately(target.position());
                Vec3 eyeOrigin = boss.getMouthWorldPos().add(0, 1.2, 0);
                Vec3 aim = (target != null && target.isAlive())
                        ? target.position().add(0, target.getEyeHeight(), 0).subtract(eyeOrigin).normalize()
                        : boss.getBodyForwardHorizontal();
                double range = 22.0;

                boss.playScaledSound(level, ModSounds.JORMUNGANDR_ROAR, 2.6f, 1.28f);
                level.playSound(null, boss.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0f, 0.82f);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_GORGON_EYE_CIRCLE,
                        eyeOrigin.add(aim.scale(1.6)), aim, (float) range, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().gorgonGlareDamage);
                double cosCone = Math.cos(Math.toRadians(34.0));
                AABB box = new AABB(eyeOrigin.x - range, boss.getY() - 3.0, eyeOrigin.z - range,
                        eyeOrigin.x + range, eyeOrigin.y + 8.0, eyeOrigin.z + range);
                for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    Vec3 toV = v.position().add(0, v.getEyeHeight(), 0).subtract(eyeOrigin);
                    double dist = toV.length();
                    if (dist > range || dist < 0.1) continue;
                    Vec3 dirToV = toV.scale(1.0 / dist);
                    if (dist > 3.5 && dirToV.dot(aim) < cosCone) continue;

                    // Kiểm tra người chơi có đang nhìn thẳng về phía boss không!
                    boolean lookingAtBoss = true;
                    if (v instanceof Player pl) {
                        Vec3 plLook = pl.getLookAngle().normalize();
                        Vec3 toBoss = eyeOrigin.subtract(pl.getEyePosition()).normalize();
                        lookingAtBoss = plLook.dot(toBoss) >= 0.35;
                    }
                    if (lookingAtBoss) {
                        // Hóa đá / Choáng: Stun + Slowness V trong 2.0s (40 ticks)!
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                v.hurt(level.damageSources().mobAttack(boss), dmg));
                        v.setDeltaMovement(0.0, Math.min(0.0, v.getDeltaMovement().y), 0.0);
                        v.hurtMarked = true;
                        v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4, false, true, true));
                        v.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 4, false, true, true));
                        v.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, true, true));
                        if (v instanceof Player pl) {
                            pl.displayClientMessage(Component.literal("👁 Ánh Nhìn Gorgon của Jörmungandr đã hóa đá bạn!")
                                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                            if (!pl.getMainHandItem().isEmpty()) {
                                pl.getCooldowns().addCooldown(pl.getMainHandItem().getItem(), 40);
                            }
                        }
                    } else {
                        // Đã quay mặt đi -> tránh hoàn toàn hóa đá, chỉ chịu chấn động nhẹ!
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                v.hurt(level.damageSources().mobAttack(boss), dmg * 0.30f));
                    }
                }
            }
            if (t >= 28) boss.finishSkill(14);
        }
    }

    /** Skill 8: Tận Thế Xà Thần (Jörmungandr's World-Eater — Tuyệt Kỹ 2.80s / 56t): nhảy cao, há hàm 75° + đại vòng phép, cắm đầu nổ r=18b! */
    private static final class WorldEaterGoal extends BaseSerpentSkillGoal {
        private Vec3 dropPos = Vec3.ZERO;

        WorldEaterGoal(JormungandrBossEntity boss) {
            super(boss, SkillState.WORLD_EATER, "world_eater");
        }

        @Override
        protected void onSkillStart() {
            LivingEntity t = boss.getTarget();
            this.dropPos = (t != null && t.isAlive()) ? t.position() : boss.position();
            if (boss.level() instanceof ServerLevel sl) {
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_PHASE_CHANGE, 3.0f, 0.65f);
                boss.announceToNearbyWithRadius(sl, Component.literal("☠ TUYỆT KỸ: TẬN THẾ XÀ THẦN — WORLD-EATER! ☠")
                        .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), JormungandrConfig.get().bossBarRadius);
            }
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, int t) {
            if (t <= 28 && target != null && target.isAlive()) {
                faceTarget(target, 12.0f);
                this.dropPos = AbstractGeoMythicBoss.findSafeLandingPosition(level, target.position(), boss.position(), 5);
            }
            // Bật nhảy vút lên không trung (t=12..28) -> xoay đại vòng phép 2D trước miệng đang há 75°!
            if (t == 12) {
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_ROAR, 3.0f, 0.58f);
            }
            if (t >= 12 && t <= 28) {
                Vec3 apex = dropPos.add(0, 12.5, 0);
                boss.setDeltaMovement(apex.subtract(boss.position()).scale(0.18));
                boss.hurtMarked = true;
                if (t == 20) {
                    Vec3 mouth = boss.getMouthWorldPos();
                    Vec3 downDir = dropPos.subtract(mouth).normalize();
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_WORLD_EATER_MAW_CIRCLE,
                            mouth.add(downDir.scale(2.2)), downDir, 6.2f, 0);
                    ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_AMBUSH_TRACK_CIRCLE,
                            dropPos, Vec3.ZERO, 18.0f, 0);
                }
                return;
            }
            // Lao cắm đầu xuống mục tiêu (t=29..38)
            if (t >= 29 && t <= 38) {
                Vec3 dive = dropPos.subtract(boss.position());
                if (dive.lengthSqr() > 0.25) {
                    boss.setDeltaMovement(dive.normalize().scale(2.4));
                    boss.hurtMarked = true;
                }
            }
            // t = 39 (1.95s): Cắm đầu chạm đất -> vụ nổ năng lượng tím đỏ bán kính 18 blocks!
            if (t == 39) {
                boss.teleportTo(dropPos.x, dropPos.y, dropPos.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.playScaledSound(level, ModSounds.JORMUNGANDR_SLAM, 3.4f, 0.52f);
                level.playSound(null, BlockPos.containing(dropPos), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.2f, 0.58f);
                ModNetworking.sendShakeNearby(level, dropPos, 96.0, 3.4f, 26);
                ModNetworking.sendJormungandrVfxNearby(level, JormungandrVfxPayload.KIND_WORLD_EATER_EXPLOSION,
                        dropPos, Vec3.ZERO, 18.0f, 0);

                float dmg = boss.scaledDamage(JormungandrConfig.get().worldEaterDamage);
                damageRadius(level, dropPos, 18.0, dmg, 1.75, 1.05, true, true);
            }
            if (t >= 56) {
                boss.setSkillCooldown(SkillState.WORLD_EATER, JormungandrConfig.get().ultimateCooldownTicks);
                boss.finishSkill(18);
            }
        }
    }

    // =========================================================================
    // V. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG (SERPENT GUARD & COUNTER)
    // =========================================================================

    /** V.1. Khiên Bạnh Cổ Hổ Mang (`serpent_hood_aegis`, 1.50s / 30t): khép bạnh cổ chắn phía trước, giảm 80% + phản 35% x 3 gai độc! */
    private static final class HoodAegisGoal extends Goal {
        private final JormungandrBossEntity boss;
        private int t = 0;

        HoodAegisGoal(JormungandrBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!boss.isAlive() || boss.isRotationLocked() || boss.isTransitioningPhase()) return false;
            if (boss.getSkillState() != SkillState.IDLE || !boss.isHoodAegisReady()) return false;
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive() || !(boss.level() instanceof ServerLevel sl)) return false;

            // Ưu tiên tung đòn tấn công nếu đã sẵn sàng trong tầm thay vì dựng khiên đứng yên!
            double dist = boss.distanceTo(target);
            if ((boss.isMeleeIntervalReady() && dist <= 16.0) || (boss.isMagicIntervalReady() && dist <= 34.0)) {
                return false;
            }

            // Kích hoạt khi có đạn bay tới từ phía trước (có hồi chiêu thực sự 12s!)
            AABB scan = boss.getBoundingBox().inflate(20.0);
            for (Projectile proj : sl.getEntitiesOfClass(Projectile.class, scan,
                    p -> p.isAlive() && p.getOwner() != boss && p.getDeltaMovement().lengthSqr() > 0.04)) {
                Vec3 toBoss = boss.position().add(0, 3.0, 0).subtract(proj.position()).normalize();
                if (proj.getDeltaMovement().normalize().dot(toBoss) > 0.35) {
                    return boss.getRandom().nextFloat() < 0.35f;
                }
            }
            return boss.hasPendingHoodAegis();
        }

        @Override
        public boolean canContinueToUse() {
            return boss.isAlive() && !boss.isRotationLocked() && !boss.isTransitioningPhase()
                    && boss.getSkillState() == SkillState.HOOD_AEGIS && t < 28;
        }

        @Override
        public void start() {
            boss.consumePendingHoodAegis();
            boss.setHoodAegisCooldown(240);
            this.t = 0;
            boss.setSerpentSleeping(false);
            boss.setSprintingCharge(false);
            boss.getNavigation().stop();
            boss.setActionSpeedMultiplier(1.0f);
            boss.setHeadAnimationLocked(true);
            boss.setSkillState(SkillState.HOOD_AEGIS);
            boss.playActionAnim("hood_aegis");
            if (boss.level() instanceof ServerLevel sl) {
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_FLARE, 2.2f, 0.78f);
                Vec3 fwd = boss.horizontalAimToward(boss.getTarget(), boss.getBodyForwardHorizontal());
                Vec3 shieldPos = boss.serpentModelPointToWorld(0.0f, 48.0f, -26.0f);
                ModNetworking.sendJormungandrVfxNearby(sl, JormungandrVfxPayload.KIND_HOOD_AEGIS_SHIELD,
                        shieldPos, fwd, 4.8f, 0);
            }
        }

        @Override
        public void tick() {
            t++;
            LivingEntity target = boss.getTarget();
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(target.position().subtract(boss.position()), 14.0f, 1.25f);
            }
            if (t == 14 && boss.level() instanceof ServerLevel sl) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 shieldPos = boss.serpentModelPointToWorld(0.0f, 48.0f, -26.0f);
                ModNetworking.sendJormungandrVfxNearby(sl, JormungandrVfxPayload.KIND_HOOD_AEGIS_SHIELD,
                        shieldPos, fwd, 4.8f, 0);
            }
            if (t >= 28 && boss.getSkillState() == SkillState.HOOD_AEGIS) {
                boss.finishSkill(8);
            }
        }

        @Override
        public void stop() {
            boss.setHoodAegisCooldown(240);
            boss.setSkillCooldown(SkillState.HOOD_AEGIS, 240);
            if (boss.getSkillState() == SkillState.HOOD_AEGIS) {
                boss.finishSkill(8);
            }
        }
    }

    /** V.2. Lắc Đầu Gạt Kiếm (`serpent_fang_deflect` 0.80s -> nối thẳng `Viper Strike` tốc độ +50%!). */
    private static final class FangDeflectCounterGoal extends Goal {
        private final JormungandrBossEntity boss;
        private int stage = 0; // 0 = 0.0..0.4s (8t) Parry, 1 = 1.5x Viper Strike (12t)
        private int t = 0;
        @Nullable private UUID attackerId = null;

        FangDeflectCounterGoal(JormungandrBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return boss.isAlive() && !boss.isRotationLocked() && !boss.isTransitioningPhase()
                    && boss.hasPendingFangDeflect();
        }

        @Override
        public boolean canContinueToUse() {
            if (!boss.isAlive() || boss.isRotationLocked() || boss.isTransitioningPhase()) return false;
            return (stage == 0 && t < 8) || (stage == 1 && t < 12);
        }

        @Override
        public void start() {
            boss.consumePendingFangDeflect();
            this.attackerId = boss.consumeCounterAttackerId();
            this.stage = 0;
            this.t = 0;
            boss.setSerpentSleeping(false);
            boss.setSprintingCharge(false);
            boss.getNavigation().stop();
            boss.setActionSpeedMultiplier(1.0f);
            boss.setHeadAnimationLocked(true);
            boss.setSkillState(SkillState.FANG_DEFLECT);
            boss.playActionAnim("fang_deflect");
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            t++;
            LivingEntity target = resolveAttacker(sl);
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(target.position().subtract(boss.position()), 20.0f, 1.3f);
            }

            if (stage == 0) {
                if (t >= 8) {
                    // Nối thẳng Độc Nha Phóng Kích (Hit 1) với tốc độ TĂNG +50% (1.5x)!
                    stage = 1;
                    t = 0;
                    boss.setActionSpeedMultiplier(1.50f);
                    boss.setSkillState(SkillState.VIPER_STRIKE);
                    boss.playActionAnim("viper_strike");
                }
                return;
            }
            if (t == 5) { // 8 / 1.5 ≈ 5 ticks -> cắn siêu tốc!
                if (target != null && target.isAlive()) boss.facePositionImmediately(target.position());
                Vec3 dir = boss.horizontalAimToward(target, boss.getBodyForwardHorizontal());
                double strikeDist = (target != null && target.isAlive())
                        ? Mth.clamp(Math.hypot(target.getX() - boss.getX(), target.getZ() - boss.getZ()), 1.5, 12.0)
                        : 7.5;
                Vec3 bitePt = boss.position().add(dir.scale(strikeDist));
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_STRIKE, 2.5f, 1.12f);
                ModNetworking.sendJormungandrVfxNearby(sl, JormungandrVfxPayload.KIND_VIPER_STRIKE_SHOCK,
                        bitePt, dir, 5.0f, 0);
                float dmg = boss.scaledDamage(JormungandrConfig.get().viperStrikeDamage * 1.15f);
                Set<UUID> hit = new HashSet<>();
                for (double d = 0.0; d <= 12.5; d += 2.2) {
                    Vec3 p = boss.position().add(dir.scale(d));
                    AABB box = new AABB(p.x - 3.4, boss.getY() - 2.0, p.z - 3.4, p.x + 3.4, boss.getY() + 5.5, p.z + 3.4);
                    for (LivingEntity v : sl.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                        if (hit.add(v.getUUID())) {
                            v.invulnerableTime = 0;
                            v.hurt(sl.damageSources().mobAttack(boss), dmg);
                            v.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                            v.setDeltaMovement(v.getDeltaMovement().add(dir.x * 1.05, 0.38, dir.z * 1.05));
                            v.hurtMarked = true;
                        }
                    }
                }
            }
        }

        @Nullable
        private LivingEntity resolveAttacker(ServerLevel sl) {
            if (attackerId != null && sl.getEntity(attackerId) instanceof LivingEntity le && le.isAlive()) return le;
            return boss.getTarget();
        }

        @Override
        public void stop() {
            boss.setActionSpeedMultiplier(1.0f);
            SkillState st = boss.getSkillState();
            if (st == SkillState.FANG_DEFLECT || st == SkillState.VIPER_STRIKE) {
                boss.finishSkill(10);
            }
        }
    }

    /** V.3. Lột Xác Thuấn Di (`serpent_shed_skin_slip` 0.90s): để lại vỏ xác rắn mờ tím đen -> thuấn di 10b sau lưng quật Hit 3! */
    private static final class ShedSkinSlipGoal extends Goal {
        private final JormungandrBossEntity boss;
        private int t = 0;
        private boolean chainedTailWhip = false;
        @Nullable private UUID attackerId = null;

        ShedSkinSlipGoal(JormungandrBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return boss.isAlive() && !boss.isRotationLocked() && !boss.isTransitioningPhase()
                    && boss.hasPendingShedSkinSlip();
        }

        @Override
        public boolean canContinueToUse() {
            int maxTicks = chainedTailWhip ? 26 : 18;
            return boss.isAlive() && !boss.isRotationLocked() && !boss.isTransitioningPhase()
                    && boss.getSkillState() == SkillState.SHED_SKIN_SLIP && t < maxTicks;
        }

        @Override
        public void start() {
            boss.consumePendingShedSkinSlip();
            this.attackerId = boss.consumeCounterAttackerId();
            this.t = 0;
            this.chainedTailWhip = false;
            boss.setSerpentSleeping(false);
            boss.setSprintingCharge(false);
            boss.getNavigation().stop();
            boss.setActionSpeedMultiplier(1.0f);
            boss.setHeadAnimationLocked(true);
            boss.setSkillState(SkillState.SHED_SKIN_SLIP);
            boss.playActionAnim("shed_skin_slip");

            if (boss.level() instanceof ServerLevel sl) {
                // Để lại lớp vỏ xác rắn mờ màu tím đen tại vị trí cũ!
                ModNetworking.sendJormungandrVfxNearby(sl, JormungandrVfxPayload.KIND_SHED_SKIN_HUSK,
                        boss.position(), boss.getBodyForwardHorizontal(), 1.8f, 0);
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_BURROW, 2.2f, 1.22f);
            }
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel sl)) return;
            t++;
            LivingEntity target = resolveTarget(sl);
            if (t == 6 && target != null && target.isAlive()) {
                // Thuấn di vòng ra sau lưng người chơi 10 blocks & nối trọn animation `tail_whip` (20t -> xong ở t=26)!
                Vec3 look = target.getLookAngle().multiply(1.0, 0.0, 1.0);
                if (look.lengthSqr() < 1e-4) look = new Vec3(0.0, 0.0, 1.0);
                else look = look.normalize();
                Vec3 behind = target.position().subtract(look.scale(10.0));
                Vec3 safe = AbstractGeoMythicBoss.findSafeLandingPosition(sl, behind, boss.position(), 6);
                boss.teleportTo(safe.x, safe.y, safe.z);
                boss.facePositionImmediately(target.position());
                this.chainedTailWhip = true;
                boss.playActionAnim("tail_whip");
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_FLARE, 2.2f, 1.15f);
            }
            if (t == 17) {
                // Tung ngay đòn Cự Vĩ Quất Roi (Hit 3) khớp đúng khung đập 0.55s của `tail_whip`!
                Vec3 sweepDir = boss.horizontalAimToward(target, boss.getBodyForwardHorizontal());
                boss.playScaledSound(sl, ModSounds.JORMUNGANDR_SLAM, 2.4f, 0.80f);
                sl.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.8f, 0.58f);
                ModNetworking.sendJormungandrVfxNearby(sl, JormungandrVfxPayload.KIND_TAIL_WHIP_ARC,
                        boss.position(), sweepDir, 16.5f, 0);
                float dmg = boss.scaledDamage(JormungandrConfig.get().tailWhipDamage);
                AABB box = boss.getBoundingBox().inflate(16.5);
                for (LivingEntity v : sl.getEntitiesOfClass(LivingEntity.class, box, boss::isValidBossVictim)) {
                    double h = Math.hypot(v.getX() - boss.getX(), v.getZ() - boss.getZ());
                    if (h <= 16.5) {
                        v.hurt(sl.damageSources().mobAttack(boss), dmg);
                        Vec3 away = v.position().subtract(boss.position());
                        double al = Math.max(0.1, Math.hypot(away.x, away.z));
                        v.setDeltaMovement(v.getDeltaMovement().add((away.x / al) * 1.75, 0.58, (away.z / al) * 1.75));
                        v.hurtMarked = true;
                    }
                }
            }
        }

        @Nullable
        private LivingEntity resolveTarget(ServerLevel sl) {
            if (attackerId != null && sl.getEntity(attackerId) instanceof LivingEntity le && le.isAlive()) return le;
            return boss.getTarget();
        }

        @Override
        public void stop() {
            if (boss.getSkillState() == SkillState.SHED_SKIN_SLIP) {
                boss.finishSkill(12);
            }
        }
    }

    // =========================================================================
    // BỘ CHỌN KỸ NĂNG THÔNG MINH (TÚI XOAY VÒNG KHÔNG LẶP — 3.0s VẬT LÝ / 8.0s PHÉP!)
    // =========================================================================
    private static final class SerpentSkillSelectorGoal extends Goal {
        private final JormungandrBossEntity boss;

        SerpentSkillSelectorGoal(JormungandrBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            if (!boss.isAlive() || boss.isRotationLocked() || boss.isTransitioningPhase()) return false;
            if (boss.getSkillState() != SkillState.IDLE || boss.getGlobalSkillRestTicks() > 0) return false;
            if (!boss.isMagicIntervalReady() && !boss.isMeleeIntervalReady()) return false;
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive() && boss.distanceTo(t) <= JormungandrConfig.get().detectionRadius;
        }

        @Override
        public boolean canContinueToUse() {
            // BẮT BUỘC trả false để GoalSelector đánh giá lại ở tick kế tiếp khi mục tiêu bước vào tầm đánh!
            return false;
        }

        @Override
        public void start() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive()) return;
            Vec3 toT = target.position().subtract(boss.position());
            double dist = Math.hypot(toT.x, toT.z);
            Vec3 fwd = boss.getBodyForwardHorizontal();
            double dot = dist > 1e-4 ? ((toT.x / dist) * fwd.x + (toT.z / dist) * fwd.z) : 1.0;

            // 1. Ưu tiên 8 Kỹ Năng Đặc Biệt khi đủ nhịp phép 8.0s (160 ticks) — xoay vòng không lặp!
            if (boss.isMagicIntervalReady() && dist <= 36.0) {
                List<SkillState> eligible = new ArrayList<>();
                if (dist <= 34.0) eligible.add(SkillState.VENOM_ROAR);
                if (dist <= 36.0) eligible.add(SkillState.FANG_BARRAGE);
                if (dist >= 5.0 && dist <= 32.0) eligible.add(SkillState.SUBTERRANEAN_AMBUSH);
                if (dist <= 22.0) eligible.add(SkillState.COILING_DEATH_DOMAIN);
                if (dist <= 30.0) eligible.add(SkillState.HOOD_GALE_SLASH);
                if (dist <= 18.0) eligible.add(SkillState.PHANTOM_MIRAGE);
                if (dist <= 22.0) eligible.add(SkillState.GORGON_GLARE);
                if (boss.isSkillReady(SkillState.WORLD_EATER) && dist <= 32.0) eligible.add(SkillState.WORLD_EATER);

                SkillState chosenMagic = boss.pickNextMagicFromCycle(eligible, null);
                if (chosenMagic != SkillState.IDLE) {
                    boss.setSkillState(chosenMagic);
                    return;
                }
            }

            // 2. 5 Đòn Đánh Thường Vật Lý (giãn nhịp 3.0s / 60 ticks) — xoay vòng đủ 5 đòn không lặp!
            if (boss.isMeleeIntervalReady() && dist <= 18.0) {
                List<SkillState> eligible = new ArrayList<>();
                if (dist <= 12.5) eligible.add(SkillState.VIPER_STRIKE);
                if (dist <= 10.8) eligible.add(SkillState.HOOD_SWEEP);
                if (dist <= 16.5) eligible.add(SkillState.TAIL_WHIP);
                if (dist >= 6.0 && dist <= 18.0) eligible.add(SkillState.TAIL_SPEAR_SLAM);
                if (dist <= 12.4) eligible.add(SkillState.CONSTRICTOR_SPIN);

                SkillState preferred = null;
                if (dot < -0.15 && dist <= 16.5) preferred = SkillState.TAIL_WHIP;
                else if (dist <= 10.5 && dot > 0.25) preferred = SkillState.HOOD_SWEEP;
                else if (dist >= 10.5 && dist <= 18.0) preferred = SkillState.TAIL_SPEAR_SLAM;

                SkillState chosenMelee = boss.pickNextMeleeFromCycle(eligible, preferred);
                if (chosenMelee != SkillState.IDLE) {
                    boss.setSkillState(chosenMelee);
                }
            }
        }
    }

    // =========================================================================
    // TRUY ĐUỔI MƯỢT (`serpent_slither_walk` / `serpent_sprint_charge` CÓ HYSTERESIS)
    // =========================================================================
    private static final class SerpentChaseGoal extends Goal {
        private final JormungandrBossEntity boss;
        private boolean chasing = false;

        SerpentChaseGoal(JormungandrBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!boss.isAlive() || boss.isRotationLocked() || boss.isTransitioningPhase()) return false;
            if (boss.getSkillState() != SkillState.IDLE) return false;
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void stop() {
            this.chasing = false;
            boss.setSprintingCharge(false);
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive()) return;
            double dist = Math.hypot(target.getX() - boss.getX(), target.getZ() - boss.getZ());

            // Hysteresis 8.5b / 11.0b chống giật & quay vòng tại chỗ
            if (!chasing && dist > 11.0) chasing = true;
            else if (chasing && dist < 8.5) chasing = false;

            if (!chasing) {
                boss.setSprintingCharge(false);
                boss.smoothRotateToward(target.position().subtract(boss.position()), 6.5f,
                        (float) JormungandrConfig.get().phase2TurnSpeedMultiplier);
                return;
            }

            // Chạy nước rút (`serpent_sprint_charge`) khi cách xa > 15.5b (nhả ở < 12.5b)
            boolean sprint = boss.isSprintingCharge() ? (dist > 12.5) : (dist > 15.5);
            boss.setSprintingCharge(sprint);
            double speed = sprint ? 1.55 : 1.15;
            boss.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed);
        }
    }
}

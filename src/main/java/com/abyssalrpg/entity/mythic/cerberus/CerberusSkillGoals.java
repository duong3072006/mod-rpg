package com.abyssalrpg.entity.mythic.cerberus;

import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.CerberusConfig;
import com.abyssalrpg.entity.mythic.CerberusBossEntity;
import com.abyssalrpg.entity.mythic.CerberusBossEntity.SkillState;
import com.abyssalrpg.entity.mythic.cerberus.CerberusAttackTiming.HitWindow;
import com.abyssalrpg.entity.mythic.cerberus.CerberusAttackTiming.SkillTimeline;
import com.abyssalrpg.entity.mythic.cerberus.CerberusGroupManager.EncounterGroup;
import com.abyssalrpg.network.CerberusVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Toàn bộ AI Goals cho Boss Cerberus v5 (Chúa Tể Tam Thủ Địa Ngục):
 * - 6-Hit Melee Combo (tầm kích hoạt mở rộng 2.5x; Pha 2 mỗi đòn tự bắn kèm 1 vệt kiếm khí lửa 12 blocks!)
 * - 7 Kỹ Năng Hỏa Ngục Chủ Động (vòng phép 2D kiểu Fairy Tail, Smart Target 3 đầu `targets.get(i % targets.size())`,
 *   xóa vòng phép trời ngay khi thiên thạch chạm đất, đốt lửa mặt đất thật!)
 * - 3 Thế Đỡ Đòn & Phản Công (Molten Phalanx Guard, Triple-Horn Parry, Hellhound Backstep -> auto chain Tri-Breath!)
 * - Đồng bộ 0.00-tick drift với `cerberus.animation.json` qua Single Unified `AnimationController("main", 1)`.
 */
public final class CerberusSkillGoals {
    private CerberusSkillGoals() {}

    public static void registerAll(CerberusBossEntity boss, GoalSelector goals) {
        // Priority 1: 3 Thế Đỡ Đòn & Phản Công
        goals.addGoal(1, new HellhoundBackstepGoal(boss));
        goals.addGoal(1, new TripleHornParryGoal(boss));
        goals.addGoal(1, new MoltenPhalanxGuardGoal(boss));

        // Priority 2: Combo 6 Nhịp Cận Chiến (tầm 2.5x + Kiếm Khí Lửa 12b ở Pha 2!)
        goals.addGoal(2, new TripleAlternatingBiteGoal(boss));
        goals.addGoal(2, new MagmaClawSwipeGoal(boss));
        goals.addGoal(2, new CrossClawRendGoal(boss));
        goals.addGoal(2, new HellhoundPounceGoal(boss));
        goals.addGoal(2, new MoltenTailWhipGoal(boss));
        goals.addGoal(2, new TripleHornUppercutGoal(boss));

        // Priority 2: 7 Kỹ Năng Đặc Biệt Chủ Động (Skill 8 Overdrive tự kích hoạt khi HP < 40%)
        goals.addGoal(2, new CerberusTriBreathGoal(boss));
        goals.addGoal(2, new TartarusMagmaPrisonGoal(boss));
        goals.addGoal(2, new HellfireMeteorBarrageGoal(boss));
        goals.addGoal(2, new TrinityHellBeamGoal(boss));
        goals.addGoal(2, new InfernalMaelstromSpinGoal(boss));
        goals.addGoal(2, new ChainsOfHadesGoal(boss));
        goals.addGoal(2, new ChthonicShockwaveGoal(boss));

        // Priority 3: Bộ điều phối chọn chiêu thông minh (túi xoay vòng không lặp, ưu tiên theo vị trí & khoảng cách)
        goals.addGoal(3, new CerberusSkillSelectorGoal(boss));

        // Priority 4: Di chuyển săn mồi (`cerberus_walk` / `cerberus_gallop_sprint`)
        goals.addGoal(4, new CerberusChaseGoal(boss));
    }

    // =========================================================================
    // LỚP CHA ĐỒNG BỘ 0-TICK CHO MỌI SKILL CERBERUS V5
    // =========================================================================
    private abstract static class BaseCerberusGoal extends Goal {
        protected final CerberusBossEntity boss;
        protected final SkillState ownedState;
        protected final SkillTimeline timeline;
        protected double prevAnimTick = -1.0;
        protected double animTick = -1.0;
        protected float animSpeed = 1.0f;
        protected int realTick = 0;

        protected BaseCerberusGoal(CerberusBossEntity boss, SkillState ownedState) {
            this.boss = boss;
            this.ownedState = ownedState;
            this.timeline = CerberusAttackTiming.forSkill(ownedState);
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

        @Override
        public void start() {
            // `boss.startSkill(state)` đã gửi nguyên tử (state + speed + nonce) ở cuối tick T=0.
            // Trên tick T=1: client đang chạy transitionLength=1 (T=1 -> T=2) và bắt đầu frame 0 tại T=2.
            // Khởi tạo `animTick = -animSpeed` để sau tick đầu (T=1) `animTick = 0.0`, sang T=2 -> `+animSpeed`
            // KHỚP CHÍNH XÁC 0.00 TICK giữa hình ảnh Client và sát thương Server (KHÔNG gọi playActionAnim lần 2!).
            this.animSpeed = CerberusAttackTiming.getAnimSpeed(ownedState, boss.isOverdriveActive());
            this.prevAnimTick = -this.animSpeed;
            this.animTick = -this.animSpeed;
            this.realTick = 0;
            boss.getNavigation().stop();
            boss.setCerberusSleeping(false);
            boss.setGallopSprinting(false);
            boss.setHeadAnimationLocked(true);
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
    // II. COMBO ĐÁNH THƯỜNG 6 NHỊP (TẦM 2.5X + KIẾM KHÍ LỬA 12B Ở PHA 2!)
    // =========================================================================

    // --- HIT 1: TAM ĐẦU LIÊN PHỆ (Triple Alternating Bite — 0.90s / 18t: Trái t=5 -> Phải t=9 -> Giữa t=13, 0-12b) ---
    private static class TripleAlternatingBiteGoal extends BaseCerberusGoal {
        TripleAlternatingBiteGoal(CerberusBossEntity boss) { super(boss, SkillState.TRIPLE_ALTERNATING_BITE); }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            if (target != null && target.isAlive() && currA <= 13.0) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 14.0f);
            }
            HitWindow[] wins = timeline.hitWindows(); // [0]=Trái t=5, [1]=Phải t=9, [2]=Giữa t=13
            int[] headOrder = { 0, 2, 1 };
            float[] dmgScale = { 0.95f, 0.95f, 1.35f };
            float[] pitchSound = { 1.10f, 1.00f, 0.78f };

            for (int i = 0; i < 3; i++) {
                if (wins[i].crossedImpact(prevA, currA)) {
                    Vec3 fwd = boss.getBodyForwardHorizontal();
                    Vec3 mouth = boss.getHeadWorldPosition(headOrder[i]);
                    float dmg = CerberusConfig.get().tripleBiteHitDamage * dmgScale[i] * boss.skillDamageScale();
                    boss.setDeltaMovement(fwd.scale(i == 2 ? 0.55 : 0.30));

                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_BITE_FANG_FLASH,
                            mouth.add(fwd.scale(1.2)), fwd, i == 2 ? 4.4f : 3.2f, headOrder[i]);
                    level.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 2.2f, pitchSound[i]);
                    // Bỏ qua 10-tick i-frames vanilla để CẢ 3 CÚ CẮN LIÊN TIẾP (t=5, t=9, t=13) đều gây sát thương đúng nhịp!
                    boss.damageEntitiesInCone(level, boss.position(), fwd, 12.2, 62.0, dmg, i == 2 ? 0.65 : 0.25, i == 2 ? 0.28 : 0.10, true, true);

                    // Pha 2 Overdrive: cú đớp chốt đầu giữa bắn kèm 1 vệt kiếm khí lửa 12 blocks!
                    if (i == 2) {
                        boss.launchOverdriveFlameWave(level, mouth, fwd, 0);
                    }
                }
            }
            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(10);
            }
        }
    }

    // --- HIT 2: HỎA TRẢO HOÀNH TẢO (Magma Claw Swipe — 0.95s / 19t, Impact t=9, 0-10b, 3 vệt cào cam rực + đẩy lùi!) ---
    private static class MagmaClawSwipeGoal extends BaseCerberusGoal {
        MagmaClawSwipeGoal(CerberusBossEntity boss) { super(boss, SkillState.MAGMA_CLAW_SWIPE); }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            if (target != null && target.isAlive() && currA < 8.0) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 14.0f);
            }
            if (timeline.hitWindows()[0].crossedImpact(prevA, currA)) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 origin = boss.position().add(fwd.scale(3.6)).add(0.0, 2.4, 0.0);
                float dmg = CerberusConfig.get().magmaClawDamage * boss.skillDamageScale();
                boss.setDeltaMovement(fwd.scale(0.45));

                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_CLAW_TRIPLE,
                        origin, fwd, 7.6f, 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.4f, 0.65f);
                level.playSound(null, boss.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.8f, 0.85f);
                ModNetworking.sendShakeNearby(level, origin, 32.0, 0.85f, 6);

                boss.damageEntitiesInCone(level, boss.position(), fwd, 10.5, 74.0, dmg, 1.15, 0.34, true);
                boss.launchOverdriveFlameWave(level, origin, fwd, 1);
            }
            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(10);
            }
        }
    }

    // --- HIT 3: SONG TRẢO THẬP TỰ (Cross-Claw Rend — 1.10s / 22t: Trái t=5 -> Phải t=10 tạo chữ X, 0-10b!) ---
    private static class CrossClawRendGoal extends BaseCerberusGoal {
        CrossClawRendGoal(CerberusBossEntity boss) { super(boss, SkillState.CROSS_CLAW_REND); }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            if (target != null && target.isAlive() && currA < 9.0) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 15.0f);
            }
            HitWindow w1 = timeline.hitWindows()[0]; // t=5 Trái
            HitWindow w2 = timeline.hitWindows()[1]; // t=10 Phải -> X!
            float dmg = CerberusConfig.get().crossClawHitDamage * boss.skillDamageScale();

            if (w1.crossedImpact(prevA, currA)) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 origin = boss.position().add(fwd.scale(3.4)).add(0.0, 2.2, 0.0);
                boss.setDeltaMovement(fwd.scale(0.45));
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_CLAW_CROSS,
                        origin, fwd, 7.2f, 0); // Nhát 1 (ngang chéo /)
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.2f, 0.78f);
                boss.damageEntitiesInCone(level, boss.position(), fwd, 10.4, 72.0, dmg, 0.35, 0.16, true, true);
            }
            if (w2.crossedImpact(prevA, currA)) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 origin = boss.position().add(fwd.scale(3.8)).add(0.0, 2.3, 0.0);
                boss.setDeltaMovement(fwd.scale(0.55));
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_CLAW_CROSS,
                        origin, fwd, 7.8f, 1); // Nhát 2 hoàn thành dấu X rực lửa!
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.5f, 0.62f);
                level.playSound(null, boss.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.9f, 0.80f);
                ModNetworking.sendShakeNearby(level, origin, 36.0, 1.0f, 7);
                boss.damageEntitiesInCone(level, boss.position(), fwd, 10.6, 74.0, dmg * 1.15f, 0.85, 0.30, true, true);
                boss.launchOverdriveFlameWave(level, origin, fwd, 2);
            }
            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(12);
            }
        }
    }

    // --- HIT 4: ĐỊA NGỤC PHI PHÁC (Hellhound Pounce — 1.40s / 28t: Khuỵu 0..5t -> Nhảy 10b 6..15t -> Nện đất t=16!) ---
    private static class HellhoundPounceGoal extends BaseCerberusGoal {
        private Vec3 leapDir = new Vec3(0, 0, 1);
        private double leapSpeed = 1.0;
        private boolean launched = false;
        private boolean slammed = false;

        HellhoundPounceGoal(CerberusBossEntity boss) { super(boss, SkillState.HELLHOUND_POUNCE); }

        @Override
        protected void onSkillStart() {
            launched = false;
            slammed = false;
            LivingEntity t = boss.getTarget();
            leapDir = boss.horizontalAimToward(t, boss.getBodyForwardHorizontal());
            double dist = (t != null) ? Mth.clamp(boss.distanceTo(t) - 2.0, 6.0, 11.5) : 10.0;
            leapSpeed = dist / 9.5; // ~10 blocks trong 10 ticks!
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            HitWindow leapWin = timeline.hitWindows()[0];
            HitWindow slamWin = timeline.hitWindows()[1];

            if (currA < leapWin.hitStartTick()) {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.60));
                if (target != null && target.isAlive()) {
                    leapDir = boss.horizontalAimToward(target, leapDir);
                    boss.smoothRotateToward(leapDir, 16.0f);
                    double dist = Mth.clamp(boss.distanceTo(target) - 2.0, 6.0, 11.5);
                    leapSpeed = dist / 9.5;
                }
            } else if (currA < slamWin.impactTick()) {
                if (!launched) {
                    launched = true;
                    level.playSound(null, boss.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 2.4f, 0.92f);
                    boss.setDeltaMovement(leapDir.x * leapSpeed, 0.62, leapDir.z * leapSpeed);
                } else {
                    double vy = (currA < 11.0) ? Math.max(boss.getDeltaMovement().y, 0.08) : -0.45;
                    boss.setDeltaMovement(leapDir.x * leapSpeed * 0.95, vy, leapDir.z * leapSpeed * 0.95);
                }
            } else if (!slammed) {
                slammed = true;
                boss.setDeltaMovement(Vec3.ZERO);
                double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
                Vec3 impactPos = new Vec3(boss.getX(), gy + 0.14, boss.getZ()).add(leapDir.scale(2.8));
                float dmg = CerberusConfig.get().hellhoundPounceDamage * boss.skillDamageScale();

                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_LAVA_SHOCKWAVE,
                        impactPos, Vec3.ZERO, 9.5f, 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.4f, 0.72f);
                level.playSound(null, boss.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 2.6f, 0.76f);
                ModNetworking.sendShakeNearby(level, impactPos, 48.0, 1.85f, 12);

                boss.damageEntitiesInRadius(level, impactPos, 9.2, dmg, 1.05, 0.45, true);
                boss.launchOverdriveFlameWave(level, impactPos.add(0.0, 1.4, 0.0), leapDir, 0);
            } else {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            }

            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(14);
            }
        }
    }

    // --- HIT 5: NHAM THẠCH VĨ TRẢM (Molten Tail Whip — 1.15s / 23t, Impact t=11, 0-15b hất ngã diện rộng!) ---
    private static class MoltenTailWhipGoal extends BaseCerberusGoal {
        MoltenTailWhipGoal(CerberusBossEntity boss) { super(boss, SkillState.MOLTEN_TAIL_WHIP); }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.75));
            if (timeline.hitWindows()[0].crossedImpact(prevA, currA)) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
                Vec3 center = new Vec3(boss.getX(), gy + 0.95, boss.getZ());
                float dmg = CerberusConfig.get().moltenTailWhipDamage * boss.skillDamageScale();

                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TAIL_WHIP_ARC,
                        center, fwd, 14.5f, 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.8f, 0.52f);
                level.playSound(null, boss.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 2.0f, 0.70f);
                ModNetworking.sendShakeNearby(level, center, 44.0, 1.45f, 10);

                boss.damageEntitiesInRadius(level, center, 15.0, dmg, 1.35, 0.48, true);
                Vec3 aim = (target != null && target.isAlive()) ? boss.horizontalAimToward(target, fwd) : fwd;
                boss.launchOverdriveFlameWave(level, center.add(0.0, 0.5, 0.0), aim, 0);
            }
            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(12);
            }
        }
    }

    // --- HIT 6: TAM GIÁC HẤT TUNG (Triple-Horn Uppercut — 1.05s / 21t, Impact t=10, 0-10b hất tung 6 blocks!) ---
    private static class TripleHornUppercutGoal extends BaseCerberusGoal {
        TripleHornUppercutGoal(CerberusBossEntity boss) { super(boss, SkillState.TRIPLE_HORN_UPPERCUT); }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            if (target != null && target.isAlive() && currA < 8.0) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 14.0f);
            }
            if (timeline.hitWindows()[0].crossedImpact(prevA, currA)) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 origin = boss.position().add(fwd.scale(4.0)).add(0.0, 2.2, 0.0);
                float dmg = CerberusConfig.get().tripleHornUppercutDamage * boss.skillDamageScale();
                boss.setDeltaMovement(fwd.scale(0.35));

                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_UPPERCUT_ARC,
                        origin, fwd, 7.4f, 0);
                level.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.4f, 1.10f);
                ModNetworking.sendShakeNearby(level, origin, 38.0, 1.25f, 8);

                // Hất tung mục tiêu lên không trung ~6 blocks (`vy = 1.18`)!
                boss.damageEntitiesInCone(level, boss.position(), fwd, 10.5, 76.0, dmg, 0.45, 1.18, true);
                boss.launchOverdriveFlameWave(level, origin, fwd, 3);
            }
            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(12);
            }
        }
    }

    // =========================================================================
    // III. 7 KỸ NĂNG HỎA NGỤC CHỦ ĐỘNG (VÒNG PHÉP FAIRY TAIL & SMART TARGET!)
    // =========================================================================

    // --- SKILL 1: TAM ĐẦU HỎA NGỤC HỐNG (Cerberus Tri-Breath — Smart Target 36b, 3 luồng 32b đốt cháy mặt đất!) ---
    private static class CerberusTriBreathGoal extends BaseCerberusGoal {
        private final Vec3[] smoothDirs = new Vec3[3];

        CerberusTriBreathGoal(CerberusBossEntity boss) { super(boss, SkillState.CERBERUS_TRI_BREATH); }

        @Override
        protected void onSkillStart() {
            Vec3 fwd = boss.getBodyForwardHorizontal();
            for (int i = 0; i < 3; i++) smoothDirs[i] = fwd;
        }

        private Vec3 safeHeadOrigin(int headIdx, @Nullable LivingEntity target) {
            Vec3 mouth = boss.getHeadWorldPosition(headIdx);
            if (target != null && target.isAlive()) {
                Vec3 toTgt = target.position().subtract(boss.position());
                Vec3 fwd = boss.getBodyForwardHorizontal();
                // Nếu người chơi đứng áp sát ngay dưới chân/gầm ngực boss, lùi gốc tia về cổ để không bắn vượt qua đầu!
                double distH = toTgt.horizontalDistance();
                if (distH < 5.5 || (distH > 0.2 && toTgt.x * fwd.x + toTgt.z * fwd.z < 2.0)) {
                    float xOff = (headIdx == 0) ? -12.0f : (headIdx == 2 ? 12.0f : 0.0f);
                    return boss.cerberusModelPointToWorld(xOff, 32.0f, -26.0f);
                }
            }
            return mouth;
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            List<LivingEntity> smartTargets = boss.collectSmartTargets(level, 36.0);
            LivingEntity primary = !smartTargets.isEmpty() ? smartTargets.get(0) : target;

            if (primary != null && primary.isAlive()) {
                boss.smoothRotateToward(boss.horizontalAimToward(primary, boss.getBodyForwardHorizontal()),
                        currA < 12.0 ? 14.0f : 7.5f);
            }

            if (tick == 1) {
                level.playSound(null, boss.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 3.0f, 0.78f);
            }

            // Hiện 3 vòng phép (Pha 1 TRIPLE) hoặc 1 vòng phép trước mõm giữa (Pha 2 Single) từ t=2!
            boolean singleHead = boss.getCerberusForm().isSplitSingle();
            int headStart = singleHead ? CerberusBossEntity.SINGLE_ACTIVE_HEAD_INDEX : 0;
            int headEnd = singleHead ? CerberusBossEntity.SINGLE_ACTIVE_HEAD_INDEX : 2;

            if (tick == 2 || (currA >= 12.0 && currA <= 38.0 && tick % 2 == 0)) {
                for (int i = headStart; i <= headEnd; i++) {
                    LivingEntity ht = !smartTargets.isEmpty() ? smartTargets.get(i % smartTargets.size()) : primary;
                    Vec3 mouth = safeHeadOrigin(i, ht);
                    Vec3 dir = computeAimDir(mouth, ht, i);
                    smoothDirs[i] = dir;
                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TRI_BREATH_CIRCLE,
                            mouth.add(dir.scale(0.85)), dir, singleHead ? 3.0f : 2.5f, i);
                }
            }

            // Giai đoạn phun lửa chính (12..38t): 3 luồng UV-Scrolling (hoặc 1 luồng nén ở dạng 1 đầu Phase 2) dài 32 blocks!
            HitWindow beamWin = timeline.hitWindows()[0];
            if (beamWin.isActive(prevA, currA)) {
                if (beamWin.crossedImpact(prevA, currA)) {
                    level.playSound(null, boss.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.8f, 0.85f);
                    ModNetworking.sendShakeNearby(level, boss.position(), 52.0, 1.35f, 18);
                }
                if (tick % 2 == 0) {
                    level.playSound(null, boss.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.4f, 0.72f);
                }
                float tickDmg = CerberusConfig.get().triBreathTickDamage * (singleHead ? 1.25f : 1.0f) * boss.skillDamageScale();
                for (int i = headStart; i <= headEnd; i++) {
                    LivingEntity ht = !smartTargets.isEmpty() ? smartTargets.get(i % smartTargets.size()) : primary;
                    Vec3 mouth = safeHeadOrigin(i, ht);
                    Vec3 targetDir = computeAimDir(mouth, ht, i);
                    smoothDirs[i] = smoothDirs[i].lerp(targetDir, 0.42).normalize();
                    Vec3 dir = smoothDirs[i];

                    if (tick % 2 == 0) {
                        ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TRI_BREATH_BEAM,
                                mouth, dir, 32.0f, i);
                    }
                    if (tick % 4 == 0) {
                        boss.damageEntitiesAlongRay(level, mouth, dir, 32.0, singleHead ? 2.0 : 1.65, tickDmg, 0.16, true);
                    }
                    if (tick % 5 == 0) {
                        double fireDist = (ht != null) ? Mth.clamp(mouth.distanceTo(ht.position()), 4.0, 30.0) : (10.0 + (tick % 18));
                        Vec3 burnSpot = mouth.add(dir.scale(fireDist));
                        boss.placeSafeSurfaceFire(level, burnSpot.x, burnSpot.z, burnSpot.y);
                    }
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.setSkillCooldown(SkillState.CERBERUS_TRI_BREATH, CerberusConfig.get().triBreathCooldown);
                boss.finishSkill(14);
            }
        }

        private Vec3 computeAimDir(Vec3 mouth, @Nullable LivingEntity target, int headIdx) {
            if (target != null && target.isAlive()) {
                Vec3 aimPt = target.position().add(0.0, target.getBbHeight() * 0.45, 0.0);
                Vec3 diff = aimPt.subtract(mouth);
                if (diff.lengthSqr() > 0.04) {
                    return diff.normalize();
                }
            }
            Vec3 fwd = boss.getBodyForwardHorizontal();
            double fanRad = (headIdx == 0) ? Math.toRadians(-16.0) : (headIdx == 2 ? Math.toRadians(16.0) : 0.0);
            double c = Math.cos(fanRad), s = Math.sin(fanRad);
            return new Vec3(fwd.x * c - fwd.z * s, -0.08, fwd.x * s + fwd.z * c).normalize();
        }
    }

    // --- SKILL 2: ĐỊA NGỤC TRẬN PHÁP (Tartarus Magma Prison — 1.50s / 30t: Trận 14b t=2 -> Nện chân + Trồi cột đá dung nham +0.6s = t=14!) ---
    private static class TartarusMagmaPrisonGoal extends BaseCerberusGoal {
        private Vec3 domainCenter = Vec3.ZERO;
        private boolean circleSpawned = false;
        private boolean erupted = false;

        TartarusMagmaPrisonGoal(CerberusBossEntity boss) { super(boss, SkillState.TARTARUS_MAGMA_PRISON); }

        @Override
        protected void onSkillStart() {
            circleSpawned = false;
            erupted = false;
            ServerLevel level = (ServerLevel) boss.level();
            LivingEntity t = boss.getTarget();
            Vec3 raw = (t != null && t.isAlive()) ? t.position() : boss.position().add(boss.getBodyForwardHorizontal().scale(10.0));
            double gy = boss.sampleGroundY(level, raw.x, raw.z, raw.y);
            domainCenter = new Vec3(raw.x, gy + 0.08, raw.z);
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            if (target != null && target.isAlive() && currA < 10.0) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 12.0f);
            }

            // t=2: Bung nở Đại Ma Pháp Trận 2D phẳng kiểu Fairy Tail màu đỏ cam (r = 14 blocks) dưới chân mục tiêu!
            if (!circleSpawned && currA >= 2.0) {
                circleSpawned = true;
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TARTARUS_CIRCLE,
                        domainCenter, Vec3.ZERO, 14.0f, 0);
                level.playSound(null, BlockPos.containing(domainCenter), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 2.8f, 0.65f);
                level.playSound(null, boss.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 2.6f, 0.72f);
            }

            // t=14 (+0.60s sau khi trận pháp hiện): Nện hai chân trước xuống đất -> Trồi 13 cột đá dung nham nhọn từ các đỉnh ngôi sao!
            if (!erupted && currA >= timeline.hitWindows()[0].impactTick()) {
                erupted = true;
                float dmg = CerberusConfig.get().tartarusPrisonDamage * boss.skillDamageScale();

                // 6 đỉnh ngôi sao ngoài (r=11.8b) + 6 đỉnh vòng trong (r=6.4b) + 1 cột khổng lồ ngay tâm!
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TARTARUS_PILLAR,
                        domainCenter, Vec3.ZERO, 7.6f, 0);
                for (int i = 0; i < 6; i++) {
                    double aOut = (Math.PI * 2.0 * i) / 6.0;
                    double ox = domainCenter.x + Math.cos(aOut) * 11.8;
                    double oz = domainCenter.z + Math.sin(aOut) * 11.8;
                    double oy = boss.sampleGroundY(level, ox, oz, domainCenter.y);
                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TARTARUS_PILLAR,
                            new Vec3(ox, oy, oz), Vec3.ZERO, 6.4f, i + 1);

                    double aIn = aOut + Math.PI / 6.0;
                    double ix = domainCenter.x + Math.cos(aIn) * 6.4;
                    double iz = domainCenter.z + Math.sin(aIn) * 6.4;
                    double iy = boss.sampleGroundY(level, ix, iz, domainCenter.y);
                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TARTARUS_PILLAR,
                            new Vec3(ix, iy, iz), Vec3.ZERO, 5.8f, i + 7);
                }

                level.playSound(null, BlockPos.containing(domainCenter), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0f, 0.62f);
                level.playSound(null, BlockPos.containing(domainCenter), SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.HOSTILE, 2.8f, 0.55f);
                ModNetworking.sendShakeNearby(level, domainCenter, 60.0, 2.2f, 14);

                boss.damageEntitiesInRadius(level, domainCenter, 14.0, dmg, 0.45, 0.96, true);
            }

            if (currA >= timeline.totalTicks()) {
                boss.setSkillCooldown(SkillState.TARTARUS_MAGMA_PRISON, CerberusConfig.get().tartarusPrisonCooldown);
                boss.finishSkill(16);
            }
        }
    }

    // --- SKILL 3: MƯA THIÊN THẠCH ĐỊA NGỤC (Hellfire Meteor Barrage — 1.80s / 36t: 6 vòng phép trời -> 6 tia dung nham -> xóa vòng trời & đốt Blocks.FIRE!) ---
    private static class HellfireMeteorBarrageGoal extends BaseCerberusGoal {
        private record PendingMeteor(int index, Vec3 groundPos, double impactAnimTick) {}
        private final List<PendingMeteor> pending = new ArrayList<>();
        private final boolean[] launched = new boolean[6];

        HellfireMeteorBarrageGoal(CerberusBossEntity boss) { super(boss, SkillState.HELLFIRE_METEOR_BARRAGE); }

        @Override
        protected void onSkillStart() {
            pending.clear();
            for (int i = 0; i < 6; i++) launched[i] = false;
        }

        @Override
        public void stop() {
            if (boss.level() instanceof ServerLevel sl) {
                // Dọn sạch vòng phép trời nếu skill bị cắt ngang
                for (int i = 0; i < 6; i++) {
                    if (launched[i]) {
                        ModNetworking.sendCerberusVfxNearby(sl, CerberusVfxPayload.KIND_METEOR_CLEAR_CIRCLE,
                                boss.position(), Vec3.ZERO, 0.0f, i);
                    }
                }
            }
            pending.clear();
            super.stop();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            if (tick == 1) {
                level.playSound(null, boss.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 3.2f, 0.88f);
                ModNetworking.sendShakeNearby(level, boss.position(), 56.0, 1.35f, 14);
            }

            HitWindow[] launches = timeline.hitWindows(); // 6 thiên thạch ở t=10,13,16,19,22,25
            List<LivingEntity> smartTargets = boss.collectSmartTargets(level, 36.0);
            for (int i = 0; i < launches.length; i++) {
                if (!launched[i] && currA >= launches[i].impactTick()) {
                    launched[i] = true;
                    LivingEntity pick = !smartTargets.isEmpty() ? smartTargets.get(i % smartTargets.size()) : target;
                    Vec3 base = (pick != null && pick.isAlive())
                            ? pick.position().add(pick.getDeltaMovement().scale(4.5))
                            : boss.position().add(boss.getBodyForwardHorizontal().scale(14.0));
                    double ang = (Math.PI * 2.0 * i) / 6.0 + boss.getRandom().nextDouble() * 0.4;
                    double jitter = (i == 0) ? 0.6 : (2.2 + boss.getRandom().nextDouble() * 4.2);
                    double gx = base.x + Math.cos(ang) * jitter;
                    double gz = base.z + Math.sin(ang) * jitter;
                    double gy = boss.sampleGroundY(level, gx, gz, base.y);
                    Vec3 groundPos = new Vec3(gx, gy + 0.12, gz);
                    Vec3 skyPos = groundPos.add((boss.getRandom().nextDouble() - 0.5) * 4.0, 16.5, (boss.getRandom().nextDouble() - 0.5) * 4.0);
                    Vec3 flightVec = groundPos.subtract(skyPos);

                    // Hiện vòng phép 2D Fairy Tail màu cam đỏ trên trời (tagId = 100+i) + phóng tia lửa dung nham lao cắm xuống!
                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_METEOR_SKY_CIRCLE,
                            skyPos, Vec3.ZERO, 3.6f, i);
                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_METEOR_STREAK,
                            skyPos, flightVec, 1.25f, i);
                    level.playSound(null, BlockPos.containing(skyPos), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.2f, 0.68f);

                    pending.add(new PendingMeteor(i, groundPos, currA + 5.0));
                }
            }

            // Khi thiên thạch chạm đất -> XÓA NGAY vòng phép trên trời + nổ sát thương + để lại cụm lửa cháy Blocks.FIRE!
            float impactDmg = CerberusConfig.get().meteorBarrageImpactDamage * boss.skillDamageScale();
            for (int k = pending.size() - 1; k >= 0; k--) {
                PendingMeteor pm = pending.get(k);
                if (currA >= pm.impactAnimTick()) {
                    pending.remove(k);
                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_METEOR_CLEAR_CIRCLE,
                            pm.groundPos(), Vec3.ZERO, 4.8f, pm.index());
                    level.playSound(null, BlockPos.containing(pm.groundPos()), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.4f, 0.80f);
                    ModNetworking.sendShakeNearby(level, pm.groundPos(), 42.0, 1.25f, 8);
                    boss.damageEntitiesInRadius(level, pm.groundPos(), 4.6, impactDmg, 0.65, 0.40, true);

                    // Để lại cụm lửa cháy (Blocks.FIRE) tại điểm rơi!
                    boss.placeSafeSurfaceFire(level, pm.groundPos().x, pm.groundPos().z, pm.groundPos().y);
                    for (int f = 0; f < 3; f++) {
                        double fa = (Math.PI * 2.0 * f) / 3.0 + boss.getRandom().nextDouble() * 0.5;
                        boss.placeSafeSurfaceFire(level,
                                pm.groundPos().x + Math.cos(fa) * 1.4,
                                pm.groundPos().z + Math.sin(fa) * 1.4,
                                pm.groundPos().y);
                    }
                }
            }

            if (currA >= timeline.totalTicks() && pending.isEmpty()) {
                boss.setSkillCooldown(SkillState.HELLFIRE_METEOR_BARRAGE, CerberusConfig.get().meteorBarrageCooldown);
                boss.finishSkill(16);
            }
        }
    }

    // --- SKILL 4: HỘI TỤ HỦY DIỆT (Trinity Hell-Beam — 2.10s / 42t: 3 đầu chụm tam giác + vòng 3 lớp -> Cột lửa nén 38b!) ---
    private static class TrinityHellBeamGoal extends BaseCerberusGoal {
        private Vec3 beamDir = new Vec3(0, 0, 1);

        TrinityHellBeamGoal(CerberusBossEntity boss) { super(boss, SkillState.TRINITY_HELL_BEAM); }

        @Override
        protected void onSkillStart() {
            beamDir = boss.getBodyForwardHorizontal();
        }

        private Vec3 computeOrigin(@Nullable LivingEntity target) {
            Vec3 mouth = boss.getTrinityCenterMouthPosition();
            if (target != null && target.isAlive()) {
                Vec3 to = target.position().subtract(boss.position());
                Vec3 fwd = boss.getBodyForwardHorizontal();
                if (to.horizontalDistance() < 6.0 || to.x * fwd.x + to.z * fwd.z < 2.2) {
                    return boss.cerberusModelPointToWorld(0.0f, 34.0f, -24.0f);
                }
            }
            return mouth;
        }

        private Vec3 computeAim(Vec3 origin, @Nullable LivingEntity target) {
            if (target != null && target.isAlive()) {
                Vec3 diff = target.position().add(0.0, target.getBbHeight() * 0.45, 0.0).subtract(origin);
                if (diff.lengthSqr() > 0.04) {
                    double h = Math.max(0.2, diff.horizontalDistance());
                    double clampedDy = Mth.clamp(diff.y, -h * 0.72, h * 0.55);
                    return new Vec3(diff.x, clampedDy, diff.z).normalize();
                }
            }
            return boss.getBodyForwardHorizontal();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()),
                        currA < 15.0 ? 15.0f : 6.0f);
            }

            Vec3 origin = computeOrigin(target);
            Vec3 desired = computeAim(origin, target);
            beamDir = (tick == 1) ? desired : beamDir.lerp(desired, currA < 15.0 ? 0.45 : 0.28).normalize();

            if (tick == 2 || (currA >= 6.0 && currA <= 34.0 && tick % 2 == 0)) {
                // Vòng phép 2D 3 lớp kiểu Fairy Tail tại tâm 3 cái mõm!
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TRINITY_CIRCLE_3LAYER,
                        origin.add(beamDir.scale(0.9)), beamDir, 4.6f, 0);
            }
            if (tick == 1) {
                level.playSound(null, boss.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.8f, 0.62f);
            }

            HitWindow beamWin = timeline.hitWindows()[0]; // 15..34t
            if (beamWin.isActive(prevA, currA)) {
                if (beamWin.crossedImpact(prevA, currA)) {
                    level.playSound(null, boss.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 3.4f, 0.58f);
                    level.playSound(null, boss.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0f, 0.62f);
                    ModNetworking.sendShakeNearby(level, boss.position(), 68.0, 2.4f, 22);
                }
                if (tick % 2 == 0) {
                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_TRINITY_BEAM,
                            origin, beamDir, 38.0f, 0);
                }
                if (tick % 3 == 0) {
                    float dmg = CerberusConfig.get().trinityBeamTickDamage * boss.skillDamageScale();
                    boss.damageEntitiesAlongRay(level, origin, beamDir, 38.0, 2.6, dmg, 0.42, true);
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.setSkillCooldown(SkillState.TRINITY_HELL_BEAM, CerberusConfig.get().trinityBeamCooldown);
                boss.finishSkill(18);
            }
        }
    }

    // --- SKILL 5: BÃO LỬA XOÁY TRÒN (Infernal Maelstrom Spin — 1.60s / 32t: Xoay 2 vòng 360°, r=13b hất văng xung quanh!) ---
    private static class InfernalMaelstromSpinGoal extends BaseCerberusGoal {
        InfernalMaelstromSpinGoal(CerberusBossEntity boss) { super(boss, SkillState.INFERNAL_MAELSTROM_SPIN); }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.70));
            HitWindow spinWin = timeline.hitWindows()[0]; // 6..25t

            if (spinWin.crossedImpact(prevA, currA)) {
                double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_MAELSTROM_VORTEX,
                        new Vec3(boss.getX(), gy + 0.12, boss.getZ()), Vec3.ZERO, 13.0f, 0);
                level.playSound(null, boss.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 3.0f, 0.72f);
                ModNetworking.sendShakeNearby(level, boss.position(), 56.0, 1.85f, 20);
            }

            if (spinWin.isActive(prevA, currA)) {
                if (tick % 4 == 0) {
                    level.playSound(null, boss.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.0f, 0.78f);
                    float dmg = CerberusConfig.get().maelstromSpinTickDamage * boss.skillDamageScale();
                    boss.damageEntitiesInRadius(level, boss.position(), 13.2, dmg, 1.15, 0.32, true);
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.setSkillCooldown(SkillState.INFERNAL_MAELSTROM_SPIN, CerberusConfig.get().maelstromSpinCooldown);
                boss.finishSkill(16);
            }
        }
    }

    // --- SKILL 6: XIỀNG XÍCH LINH HỒN (Chains of Hades — 1.30s / 26t: 3 sợi xích 20b t=6 -> kéo về -> 2 đầu bên cắn kẹp t=17!) ---
    private static class ChainsOfHadesGoal extends BaseCerberusGoal {
        private final List<UUID> chainedIds = new ArrayList<>();
        private boolean chainsShot = false;
        private boolean clamped = false;

        ChainsOfHadesGoal(CerberusBossEntity boss) { super(boss, SkillState.CHAINS_OF_HADES); }

        @Override
        protected void onSkillStart() {
            chainedIds.clear();
            chainsShot = false;
            clamped = false;
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            if (target != null && target.isAlive() && currA < 14.0) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 14.0f);
            }

            HitWindow chainWin = timeline.hitWindows()[0]; // 6..14t
            HitWindow clampWin = timeline.hitWindows()[1]; // 16..19t (Impact t=17!)
            Vec3 centerMouth = boss.getHeadWorldPosition(1);

            // t=6: Đầu giữa bắn ra 3 sợi xích năng lượng đỏ cam trói chặt mục tiêu tầm xa 20 blocks!
            if (!chainsShot && currA >= chainWin.impactTick()) {
                chainsShot = true;
                List<LivingEntity> smart = boss.collectSmartTargets(level, 22.0);
                for (int i = 0; i < Math.min(3, smart.size()); i++) {
                    LivingEntity victim = smart.get(i);
                    chainedIds.add(victim.getUUID());
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 4, false, true, true));
                }
                level.playSound(null, boss.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2.8f, 0.72f);
                level.playSound(null, boss.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.HOSTILE, 2.2f, 0.85f);
            }

            // 6..14t: Render 3 sợi xích căng sáng & GIẬT MẠNH kéo mục tiêu bay thẳng tới trước mặt Cerberus!
            if (chainsShot && currA <= chainWin.hitEndTick()) {
                Vec3 pullDest = boss.position().add(boss.getBodyForwardHorizontal().scale(5.2)).add(0.0, 0.8, 0.0);
                if (!chainedIds.isEmpty()) {
                    for (int i = 0; i < 3; i++) {
                        UUID uid = chainedIds.get(i % chainedIds.size());
                        Entity ent = level.getEntity(uid);
                        if (ent instanceof LivingEntity victim && victim.isAlive()) {
                            Vec3 vPos = victim.position().add(0.0, victim.getBbHeight() * 0.55, 0.0);
                            if (tick % 2 == 0) {
                                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_HADES_CHAIN,
                                        centerMouth, vPos.subtract(centerMouth), 1.0f, i);
                            }
                            // Kéo mạnh mục tiêu từ t=8 trở đi (đúng lúc đầu giữa giật ngược về sau!)
                            if (i < chainedIds.size() && currA >= 8.0) {
                                Vec3 pull = pullDest.subtract(victim.position());
                                double dist = pull.length();
                                if (dist > 1.8) {
                                    Vec3 vel = pull.normalize().scale(Math.min(1.65, dist * 0.24));
                                    victim.setDeltaMovement(vel.x, Math.max(0.18, vel.y), vel.z);
                                    victim.hurtMarked = true;
                                }
                            }
                        }
                    }
                } else if (tick == 7) {
                    // Không có mục tiêu trong tầm -> vẫn hiện 3 xích lao tới trước 20b cho khớp animation!
                    Vec3 fwd = boss.getBodyForwardHorizontal();
                    for (int i = -1; i <= 1; i++) {
                        double ang = i * Math.toRadians(12.0);
                        Vec3 d = new Vec3(fwd.x * Math.cos(ang) - fwd.z * Math.sin(ang), -0.10, fwd.x * Math.sin(ang) + fwd.z * Math.cos(ang)).scale(20.0);
                        ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_HADES_CHAIN,
                                centerMouth, d, 1.0f, i + 1);
                    }
                }
            }

            // t=17: 2 đầu hai bên (head_1 & head_3) đồng loạt sập kẹp tung đòn cắn kẹp chí mạng!
            if (!clamped && currA >= clampWin.impactTick()) {
                clamped = true;
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 clampPos = boss.position().add(fwd.scale(5.2)).add(0.0, 2.0, 0.0);
                float dmg = CerberusConfig.get().chainsOfHadesClampDamage * boss.skillDamageScale();

                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_CLAW_CROSS,
                        clampPos, fwd, 6.8f, 1);
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_BITE_FANG_FLASH,
                        clampPos, fwd, 5.2f, 1);
                level.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 3.0f, 0.62f);
                ModNetworking.sendShakeNearby(level, clampPos, 48.0, 1.85f, 10);

                boss.damageEntitiesInRadius(level, clampPos, 6.8, dmg, 0.55, 0.45, true);
            }

            if (currA >= timeline.totalTicks()) {
                boss.setSkillCooldown(SkillState.CHAINS_OF_HADES, CerberusConfig.get().chainsOfHadesCooldown);
                boss.finishSkill(14);
            }
        }
    }

    // --- SKILL 7: SÓNG XUNG KÍCH ĐỊA CHẤN (Chthonic Shockwave — 1.40s / 28t: Húc 3 đầu/sừng t=11 -> Hàng 9 gai nham thạch thẳng 24b!) ---
    private static class ChthonicShockwaveGoal extends BaseCerberusGoal {
        private Vec3 lineOrigin = Vec3.ZERO;
        private Vec3 lineDir = new Vec3(0, 0, 1);
        private int spikesEmitted = 0;

        ChthonicShockwaveGoal(CerberusBossEntity boss) { super(boss, SkillState.CHTHONIC_SHOCKWAVE); }

        @Override
        protected void onSkillStart() {
            spikesEmitted = 0;
            lineDir = boss.getBodyForwardHorizontal();
            lineOrigin = boss.position();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.65));
            if (target != null && target.isAlive() && currA < 10.0) {
                lineDir = boss.horizontalAimToward(target, lineDir);
                boss.smoothRotateToward(lineDir, 15.0f);
            }

            HitWindow waveWin = timeline.hitWindows()[0]; // 11..22t
            if (waveWin.crossedImpact(prevA, currA)) {
                lineOrigin = boss.position().add(lineDir.scale(3.6));
                level.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.6f, 0.65f);
                ModNetworking.sendShakeNearby(level, lineOrigin, 52.0, 1.95f, 14);
            }

            // Trồi liên tiếp 9 cột gai nham thạch dọc đường thẳng 24 blocks từ t=11 đến t=21!
            if (currA >= waveWin.hitStartTick() && spikesEmitted < 9) {
                int targetCount = Math.min(9, 1 + (int) Math.floor((currA - waveWin.hitStartTick()) * 0.90));
                float dmg = CerberusConfig.get().chthonicShockwaveDamage * boss.skillDamageScale();
                while (spikesEmitted < targetCount) {
                    double dist = 2.0 + spikesEmitted * 2.75; // 2.0 -> 24.0 blocks!
                    double sx = lineOrigin.x + lineDir.x * dist;
                    double sz = lineOrigin.z + lineDir.z * dist;
                    double sy = boss.sampleGroundY(level, sx, sz, boss.getY());
                    Vec3 spikePos = new Vec3(sx, sy, sz);

                    ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_CHTHONIC_SPIKE,
                            spikePos, lineDir, 4.6f + spikesEmitted * 0.22f, spikesEmitted);
                    level.playSound(null, BlockPos.containing(spikePos), SoundEvents.BASALT_BREAK, SoundSource.HOSTILE, 1.8f, 0.68f);
                    boss.damageEntitiesInRadius(level, spikePos, 3.2, dmg, 0.55, 0.78, true);
                    spikesEmitted++;
                }
            }

            if (currA >= timeline.totalTicks()) {
                boss.setSkillCooldown(SkillState.CHTHONIC_SHOCKWAVE, CerberusConfig.get().chthonicShockwaveCooldown);
                boss.finishSkill(14);
            }
        }
    }

    // =========================================================================
    // IV. 3 THẾ ĐỠ ĐÒN & PHẢN CÔNG (GUARD, PARRY & BACKSTEP)
    // =========================================================================

    // --- GUARD 1: GIÁP NHAM THẠCH TAM ĐẦU (Molten Phalanx Guard — 1.50s / 30t: -75% ST trước, phản 40% lửa + đẩy lùi) ---
    private static class MoltenPhalanxGuardGoal extends BaseCerberusGoal {
        MoltenPhalanxGuardGoal(CerberusBossEntity boss) { super(boss, SkillState.MOLTEN_PHALANX_GUARD); }

        @Override
        protected void onSkillStart() {
            boss.setPhalanxCooldown(CerberusConfig.get().moltenPhalanxCooldown);
        }

        @Override
        public void stop() {
            boss.setPhalanxCooldown(CerberusConfig.get().moltenPhalanxCooldown);
            super.stop();
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.55));
            if (target != null && target.isAlive()) {
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 10.0f);
            }
            if (tick == 1) {
                level.playSound(null, boss.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.4f, 0.72f);
            }
            if (currA >= 3.0 && currA <= 26.0 && tick % 2 == 0) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 shieldPos = boss.getTrinityCenterMouthPosition().add(fwd.scale(1.4));
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_PHALANX_SHIELD,
                        shieldPos, fwd, 4.4f, 0);
            }
            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(10);
            }
        }
    }

    // --- GUARD 2: TAM GIÁC GẠT KIẾM (Triple-Horn Parry — 0.85s / 17t: Gạt kiếm t=2 -> 2 đầu còn lại cắn xé t=9!) ---
    private static class TripleHornParryGoal extends BaseCerberusGoal {
        TripleHornParryGoal(CerberusBossEntity boss) { super(boss, SkillState.TRIPLE_HORN_PARRY); }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            LivingEntity counterTarget = resolveCounterTarget(level, target);
            if (counterTarget != null && counterTarget.isAlive() && currA < 9.0) {
                boss.smoothRotateToward(boss.horizontalAimToward(counterTarget, boss.getBodyForwardHorizontal()), 20.0f);
            }
            if (timeline.hitWindows()[1].crossedImpact(prevA, currA)) {
                Vec3 fwd = boss.getBodyForwardHorizontal();
                Vec3 pos = boss.position().add(fwd.scale(4.6)).add(0.0, 2.2, 0.0);
                float dmg = CerberusConfig.get().tripleHornParryCounterDamage * boss.skillDamageScale();
                boss.setDeltaMovement(fwd.scale(0.65));

                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_BITE_FANG_FLASH, pos, fwd, 5.2f, 1);
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_CLAW_CROSS, pos, fwd, 6.2f, 1);
                level.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 2.8f, 0.68f);
                ModNetworking.sendShakeNearby(level, pos, 36.0, 1.35f, 8);

                boss.damageEntitiesInCone(level, boss.position(), fwd, 11.5, 68.0, dmg, 0.90, 0.35, true);
                boss.launchOverdriveFlameWave(level, pos, fwd, 0);
            }
            if (currA >= timeline.totalTicks()) {
                boss.finishSkill(10);
            }
        }

        @Nullable
        private LivingEntity resolveCounterTarget(ServerLevel level, @Nullable LivingEntity fallback) {
            if (boss.counterAttackerId != null) {
                Entity e = level.getEntity(boss.counterAttackerId);
                if (e instanceof LivingEntity le && le.isAlive()) return le;
            }
            return fallback;
        }
    }

    // --- GUARD 3: BẬT NHẢY BÙNG NỔ (Hellhound Backstep — 0.90s / 18t: Đẩy 8b t=4 -> Nhảy lùi 10b -> Tự nối Tri-Breath!) ---
    private static class HellhoundBackstepGoal extends BaseCerberusGoal {
        private Vec3 backDir = new Vec3(0, 0, -1);
        private boolean blasted = false;
        private boolean leaped = false;

        HellhoundBackstepGoal(CerberusBossEntity boss) { super(boss, SkillState.HELLHOUND_BACKSTEP); }

        @Override
        protected void onSkillStart() {
            blasted = false;
            leaped = false;
            LivingEntity t = boss.getTarget();
            Vec3 toTgt = boss.horizontalAimToward(t, boss.getBodyForwardHorizontal());
            backDir = toTgt.scale(-1.0);
        }

        @Override
        protected void onSkillTick(ServerLevel level, @Nullable LivingEntity target, double prevA, double currA, int tick) {
            if (target != null && target.isAlive()) {
                Vec3 toTgt = boss.horizontalAimToward(target, boss.getBodyForwardHorizontal());
                boss.smoothRotateToward(toTgt, 18.0f);
                if (!leaped) backDir = toTgt.scale(-1.0);
            }

            // t=4: Dậm mạnh hai chân trước tạo vòng sóng lửa tròn đẩy lùi kẻ địch xung quanh ra xa 8 blocks!
            if (!blasted && currA >= timeline.hitWindows()[0].impactTick()) {
                blasted = true;
                double gy = boss.sampleGroundY(level, boss.getX(), boss.getZ(), boss.getY());
                Vec3 blastPos = new Vec3(boss.getX(), gy + 0.14, boss.getZ());
                float dmg = CerberusConfig.get().hellhoundBackstepBlastDamage * boss.skillDamageScale();

                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_LAVA_SHOCKWAVE,
                        blastPos, Vec3.ZERO, 9.0f, 1);
                level.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.6f, 0.82f);
                ModNetworking.sendShakeNearby(level, blastPos, 48.0, 1.75f, 10);

                // Đẩy lùi cực mạnh ~8 blocks!
                boss.damageEntitiesInRadius(level, blastPos, 9.2, dmg, 1.95, 0.50, true);
            }

            // 5..14t: Nhảy lùi mạnh về sau 10 blocks!
            if (currA >= 5.0 && currA <= 14.0) {
                if (!leaped) {
                    leaped = true;
                    boss.setDeltaMovement(backDir.x * 1.35, 0.58, backDir.z * 1.35);
                } else {
                    boss.setDeltaMovement(backDir.x * 1.05, boss.getDeltaMovement().y - 0.04, backDir.z * 1.05);
                }
            } else {
                boss.setDeltaMovement(boss.getDeltaMovement().scale(0.60));
            }

            // t=18: Tiếp đất và TỰ ĐỘNG TUNG NGAY Tam Đầu Hỏa Ngục Hống (`CERBERUS_TRI_BREATH`) trừng phạt người chơi!
            if (currA >= timeline.totalTicks()) {
                boss.clearSyncedActionState();
                boss.pendingChainTriBreath = true;
            }
        }
    }

    // =========================================================================
    // BỘ ĐIỀU PHỐI CHỌN KỸ NĂNG THÔNG MINH (TẦM 2.5X, TÚI XOAY VÒNG KHÔNG LẶP!)
    // =========================================================================
    private static class CerberusSkillSelectorGoal extends Goal {
        private final CerberusBossEntity boss;
        private final List<SkillState> meleeBag = new ArrayList<>();
        private final List<SkillState> magicBag = new ArrayList<>();

        private static final SkillState[] ALL_MELEE = {
                SkillState.TRIPLE_ALTERNATING_BITE,
                SkillState.MAGMA_CLAW_SWIPE,
                SkillState.CROSS_CLAW_REND,
                SkillState.HELLHOUND_POUNCE,
                SkillState.MOLTEN_TAIL_WHIP,
                SkillState.TRIPLE_HORN_UPPERCUT
        };
        private static final SkillState[] ALL_MAGIC = {
                SkillState.CERBERUS_TRI_BREATH,
                SkillState.TARTARUS_MAGMA_PRISON,
                SkillState.HELLFIRE_METEOR_BARRAGE,
                SkillState.TRINITY_HELL_BEAM,
                SkillState.INFERNAL_MAELSTROM_SPIN,
                SkillState.CHAINS_OF_HADES,
                SkillState.CHTHONIC_SHOCKWAVE
        };

        private static final SkillState[] ALPHA_MELEE = {
                SkillState.MAGMA_CLAW_SWIPE, SkillState.CROSS_CLAW_REND, SkillState.HELLHOUND_POUNCE,
                SkillState.TRIPLE_HORN_UPPERCUT, SkillState.MOLTEN_TAIL_WHIP, SkillState.TRIPLE_ALTERNATING_BITE
        };
        private static final SkillState[] FIRE_MELEE = {
                SkillState.TRIPLE_ALTERNATING_BITE, SkillState.MOLTEN_TAIL_WHIP, SkillState.MAGMA_CLAW_SWIPE
        };
        private static final SkillState[] SHADOW_MELEE = {
                SkillState.HELLHOUND_POUNCE, SkillState.CROSS_CLAW_REND, SkillState.TRIPLE_ALTERNATING_BITE,
                SkillState.MOLTEN_TAIL_WHIP, SkillState.TRIPLE_HORN_UPPERCUT
        };

        private static final SkillState[] ALPHA_MAGIC = {
                SkillState.CHTHONIC_SHOCKWAVE, SkillState.INFERNAL_MAELSTROM_SPIN, SkillState.TARTARUS_MAGMA_PRISON
        };
        private static final SkillState[] FIRE_MAGIC = {
                SkillState.CERBERUS_TRI_BREATH, SkillState.TARTARUS_MAGMA_PRISON,
                SkillState.HELLFIRE_METEOR_BARRAGE, SkillState.TRINITY_HELL_BEAM
        };
        private static final SkillState[] SHADOW_MAGIC = {
                SkillState.CHAINS_OF_HADES, SkillState.INFERNAL_MAELSTROM_SPIN, SkillState.CHTHONIC_SHOCKWAVE
        };

        CerberusSkillSelectorGoal(CerberusBossEntity boss) {
            this.boss = boss;
        }

        private SkillState[] meleePoolForForm() {
            return switch (boss.getCerberusForm()) {
                case ALPHA_HEAD -> ALPHA_MELEE;
                case FIRE_HEAD -> FIRE_MELEE;
                case SHADOW_HEAD -> SHADOW_MELEE;
                default -> ALL_MELEE;
            };
        }

        private SkillState[] magicPoolForForm() {
            return switch (boss.getCerberusForm()) {
                case ALPHA_HEAD -> ALPHA_MAGIC;
                case FIRE_HEAD -> FIRE_MAGIC;
                case SHADOW_HEAD -> SHADOW_MAGIC;
                default -> ALL_MAGIC;
            };
        }

        private boolean canAcquireHeavyTokenIfSplit() {
            if (!boss.hasSplit()) return true;
            EncounterGroup grp = boss.getGroup();
            if (grp == null || !(boss.level() instanceof ServerLevel sl)) return true;
            return grp.tryAcquireHeavyToken(boss.getUUID(), sl.getGameTime());
        }

        @Override
        public boolean canUse() {
            return boss.isAlive() && !boss.isTransitioningPhase() && !boss.isSpawningIn()
                    && boss.getSkillState() == SkillState.IDLE;
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            boolean hasLiveTarget = target != null && target.isAlive();

            // Ưu tiên 1: Các thế phản công tức thì & chuỗi Tri-Breath sau Backstep (dùng `startSkill` nguyên tử 0-tick drift!)
            if (boss.pendingHellhoundBackstep) {
                boss.pendingHellhoundBackstep = false;
                if (hasLiveTarget) {
                    boss.startSkill(SkillState.HELLHOUND_BACKSTEP);
                    return;
                }
            }
            if (boss.pendingChainTriBreath) {
                boss.pendingChainTriBreath = false;
                if (hasLiveTarget) {
                    boss.startSkill(SkillState.CERBERUS_TRI_BREATH);
                    return;
                }
            }
            if (boss.pendingTripleHornParry) {
                boss.pendingTripleHornParry = false;
                if (hasLiveTarget) {
                    boss.startSkill(SkillState.TRIPLE_HORN_PARRY);
                    return;
                }
            }
            if (boss.pendingMoltenPhalanx) {
                boss.pendingMoltenPhalanx = false;
                if (hasLiveTarget) {
                    boss.setPhalanxCooldown(CerberusConfig.get().moltenPhalanxCooldown);
                    boss.startSkill(SkillState.MOLTEN_PHALANX_GUARD);
                    return;
                }
            }

            if (!hasLiveTarget || boss.getGlobalSkillRestTicks() > 0) {
                return;
            }

            double dist = boss.distanceTo(target);
            Vec3 toTgt = boss.horizontalAimToward(target, boss.getBodyForwardHorizontal());
            double frontDot = toTgt.dot(boss.getBodyForwardHorizontal());

            // Ưu tiên 2: Kỹ Năng Hỏa Ngục Đặc Biệt (Phase 2 tôn trọng Attack Token để tối đa 1 cá thể tung chiêu nặng!)
            if (boss.isMagicIntervalReady() && dist <= 36.0) {
                SkillState magic = pickMagicSkill(dist);
                if (magic != null && canAcquireHeavyTokenIfSplit()) {
                    boss.startSkill(magic);
                    return;
                }
            }

            // Ưu tiên 3: Combo 6 Nhịp Cận Chiến (tầm kích hoạt mở rộng 2.5x: 0..15 blocks!)
            if (boss.isMeleeIntervalReady() && dist <= 15.0) {
                SkillState melee = pickMeleeHit(dist, frontDot);
                if (melee != null) {
                    if (melee == SkillState.HELLHOUND_POUNCE && !canAcquireHeavyTokenIfSplit()) {
                        melee = SkillState.TRIPLE_ALTERNATING_BITE;
                    }
                    boss.startSkill(melee);
                }
            }
        }

        @Nullable
        private SkillState pickMeleeHit(double dist, double frontDot) {
            if (frontDot < 0.25 && dist <= 15.0 && boss.getRandom().nextFloat() < 0.65f) {
                meleeBag.remove(SkillState.MOLTEN_TAIL_WHIP);
                return SkillState.MOLTEN_TAIL_WHIP;
            }
            if (meleeBag.isEmpty()) {
                Collections.addAll(meleeBag, meleePoolForForm());
                Collections.shuffle(meleeBag);
            }
            for (int i = 0; i < meleeBag.size(); i++) {
                SkillState cand = meleeBag.get(i);
                if (isMeleeInRange(cand, dist)) {
                    meleeBag.remove(i);
                    return cand;
                }
            }
            return (dist > 10.5) ? SkillState.HELLHOUND_POUNCE : SkillState.TRIPLE_ALTERNATING_BITE;
        }

        private static boolean isMeleeInRange(SkillState st, double dist) {
            return switch (st) {
                case TRIPLE_ALTERNATING_BITE -> dist <= 12.2;
                case MAGMA_CLAW_SWIPE, CROSS_CLAW_REND, TRIPLE_HORN_UPPERCUT -> dist <= 10.5;
                case HELLHOUND_POUNCE -> dist >= 5.5 && dist <= 14.5;
                case MOLTEN_TAIL_WHIP -> dist <= 15.0;
                default -> false;
            };
        }

        @Nullable
        private SkillState pickMagicSkill(double dist) {
            SkillState[] pool = magicPoolForForm();
            if (magicBag.isEmpty()) {
                Collections.addAll(magicBag, pool);
                Collections.shuffle(magicBag);
            }
            for (int i = 0; i < magicBag.size(); i++) {
                SkillState cand = magicBag.get(i);
                if (boss.getSkillCooldown(cand) <= 0 && isMagicInRange(cand, dist)) {
                    magicBag.remove(i);
                    return cand;
                }
            }
            for (SkillState cand : pool) {
                if (boss.getSkillCooldown(cand) <= 0 && isMagicInRange(cand, dist)) {
                    return cand;
                }
            }
            return null;
        }

        private static boolean isMagicInRange(SkillState st, double dist) {
            return switch (st) {
                case CERBERUS_TRI_BREATH -> dist <= 36.0;
                case TARTARUS_MAGMA_PRISON -> dist <= 32.0;
                case HELLFIRE_METEOR_BARRAGE -> dist <= 36.0;
                case TRINITY_HELL_BEAM -> dist <= 36.0;
                case INFERNAL_MAELSTROM_SPIN -> dist <= 14.0;
                case CHAINS_OF_HADES -> dist >= 7.5 && dist <= 22.0;
                case CHTHONIC_SHOCKWAVE -> dist <= 24.5;
                default -> false;
            };
        }
    }

    // =========================================================================
    // DI CHUYỂN SĂN MỒI TRỰC TIẾP (cerberus_walk / cerberus_gallop_sprint — KHÔNG QUAY VÒNG, TỐC ĐỘ X1.3!)
    // =========================================================================
    private static class CerberusChaseGoal extends Goal {
        private final CerberusBossEntity boss;
        private int repathTicks = 0;
        private int stuckTicks = 0;
        private double lastCheckX = 0.0;
        private double lastCheckZ = 0.0;

        CerberusChaseGoal(CerberusBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive()
                    && boss.getSkillState() == SkillState.IDLE
                    && !boss.isTransitioningPhase()
                    && !boss.isSpawningIn();
        }

        @Override
        public void start() {
            repathTicks = 0;
            stuckTicks = 0;
            lastCheckX = boss.getX();
            lastCheckZ = boss.getZ();
        }

        @Override
        public void stop() {
            boss.setGallopSprinting(false);
            boss.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive()) {
                boss.setGallopSprinting(false);
                return;
            }
            double dx = target.getX() - boss.getX();
            double dz = target.getZ() - boss.getZ();
            double distH = Math.hypot(dx, dz);

            // Đủ gần tầm cắn/cào -> dừng tiến, xoay mượt hướng thẳng vào mục tiêu chờ nhịp đánh!
            if (distH <= 6.2) {
                boss.setGallopSprinting(false);
                boss.getNavigation().stop();
                boss.smoothRotateToward(boss.horizontalAimToward(target, boss.getBodyForwardHorizontal()), 12.0f);
                stuckTicks = 0;
                return;
            }

            // Xa > 9.5 blocks -> bật chạy nước rút phi nước đại (`cerberus_gallop_sprint`) tốc độ cao!
            boolean sprint = distH > 9.5;
            boss.setGallopSprinting(sprint);
            double speedMult = sprint ? 1.52 : 1.08;

            // Kiểm tra bị kẹt vật cản thực sự (mỗi 8 ticks)
            if (boss.tickCount % 8 == 0) {
                double movedSq = (boss.getX() - lastCheckX) * (boss.getX() - lastCheckX)
                        + (boss.getZ() - lastCheckZ) * (boss.getZ() - lastCheckZ);
                lastCheckX = boss.getX();
                lastCheckZ = boss.getZ();
                if (movedSq < 0.12) {
                    stuckTicks = Math.min(40, stuckTicks + 8);
                } else {
                    stuckTicks = Math.max(0, stuckTicks - 10);
                }
            }

            // Ưu tiên lái THẲNG tới mục tiêu khi có tầm nhìn thông thoáng & không bị tường chắn:
            // tránh hoàn toàn việc GroundPathNavigation đặt node lưới nằm trong hitbox 8.8b làm boss chạy quay vòng!
            boolean useDirectSteer = boss.hasLineOfSight(target) && stuckTicks < 16;
            if (useDirectSteer) {
                if (!boss.getNavigation().isDone()) {
                    boss.getNavigation().stop();
                }
                boss.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speedMult);
                return;
            }

            // Fallback tìm đường vòng qua tường/vách đá cao (tự bỏ qua các node sát dưới bụng hitbox 8.8b!)
            if (--repathTicks <= 0) {
                repathTicks = 12;
                boss.getNavigation().moveTo(target, speedMult);
            }
            net.minecraft.world.level.pathfinder.Path path = boss.getNavigation().getPath();
            if (path != null && !path.isDone()) {
                while (!path.isDone() && path.getNextNodeIndex() + 1 < path.getNodeCount()) {
                    net.minecraft.core.BlockPos np = path.getNextNodePos();
                    double ndx = (np.getX() + 0.5) - boss.getX();
                    double ndz = (np.getZ() + 0.5) - boss.getZ();
                    if (ndx * ndx + ndz * ndz < 4.5 * 4.5) {
                        path.advance();
                    } else {
                        break;
                    }
                }
            }
        }
    }
}

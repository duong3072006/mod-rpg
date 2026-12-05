package com.abyssalrpg.combat;

import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.item.NightSkyBladeItem;
import com.abyssalrpg.network.BlueRoseSyncPayload;
import com.abyssalrpg.network.KiritoSkillVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.NightSkySyncPayload;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Hệ thống Tuyệt Kỹ Song Kiếm **Kirito Dual Blades (`Starburst Stream` 16 Liên Trảm + `Double Circular` 360° Kép)**
 * kích hoạt tự động khi người chơi cầm Song Kiếm với **Night-Sky Blade** và/hoặc **Blue Rose Sword**:
 * - **`[R]` (`DOUBLE CIRCULAR` — 2 Nhát Xoáy 360° Kép, 6s CD):** Lướt lao tới kèm 2 vòng chém 360° ngược chiều
 *   liên tiếp (`1.45×` + `1.70×` ATK), có dash i-frame `0.4s` & tự động đóng băng nếu có Blue Rose Sword!
 * - **`Shift + [R]` (`STARBURST STREAM` — 16 Liên Trảm Huyền Thoại, 12s CD):** Chuỗi **16 nhát chém liên thanh thực thụ**
 *   trong `2.40 giây` (`48 ticks`), nhịp tăng tốc dần đúng chuẩn anime SAO, mỗi nhát đều phá i-frame mục tiêu,
 *   lướt bám sát đối thủ, âm thanh thép tăng cao độ từng nhát, kết liễu bằng **Nhát 15 Hất X-Uppercut** và
 *   **Nhát 16 Song Kiếm Xuyên Phá Bùng Nổ (`2.60×` ATK + Sóng Băng Tinh Tú)**!
 */
public final class KiritoDualBladesHandler {
    private static final long DOUBLE_CIRCULAR_CD_TICKS = 120L;   // 6.0s
    private static final long STARBURST_STREAM_CD_TICKS = 240L;  // 12.0s

    // 16 nhịp Starburst Stream tăng tốc dần -> khoảng dừng kịch tính trước Nhát 15 (X-Uppercut) & Nhát 16 (Finisher)!
    private static final int[] STARBURST_HIT_TICKS = {
            2, 5, 8, 10, 13, 16, 18, 21, 23, 26, 28, 31, 33, 36, 40, 46
    };
    private static final int STARBURST_TOTAL_TICKS = 48;

    private static final int[] DOUBLE_CIRCULAR_HIT_TICKS = { 4, 11 };
    private static final int DOUBLE_CIRCULAR_TOTAL_TICKS = 18;

    private static final Map<UUID, ActiveSkill> ACTIVE = new HashMap<>();
    private static final ThreadLocal<Boolean> REENTRANT_MITIGATION = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private KiritoDualBladesHandler() {}

    private static final class ActiveSkill {
        final UUID playerId;
        final byte skillType;
        final int totalTicks;
        final int[] hitTicks;
        final byte rightStyle;
        final byte leftStyle;
        final boolean hasBlueRose;
        int elapsedTicks = 0;
        int nextHitIdx = 0;

        ActiveSkill(UUID playerId, byte skillType, int totalTicks, int[] hitTicks,
                    byte rightStyle, byte leftStyle, boolean hasBlueRose) {
            this.playerId = playerId;
            this.skillType = skillType;
            this.totalTicks = totalTicks;
            this.hitTicks = hitTicks;
            this.rightStyle = rightStyle;
            this.leftStyle = leftStyle;
            this.hasBlueRose = hasBlueRose;
        }
    }

    public static byte resolveBladeStyle(ItemStack stack) {
        if (stack.is(ModItems.NIGHT_SKY_BLADE)) {
            return KiritoSkillVfxPayload.STYLE_NIGHT_SKY;
        }
        if (stack.is(ModItems.BLUE_ROSE_SWORD)) {
            return KiritoSkillVfxPayload.STYLE_BLUE_ROSE;
        }
        return KiritoSkillVfxPayload.STYLE_GOLD_STEEL;
    }

    public static boolean isSkillActive(LivingEntity entity) {
        return entity != null && ACTIVE.containsKey(entity.getUUID());
    }

    public static void onPlayerDisconnect(ServerPlayer player) {
        ACTIVE.remove(player.getUUID());
    }

    /** Miễn sát thương trong pha lướt (`Double Circular` tick 0..8 & `Starburst Stream` Finisher tick 44..48) và giảm 50% ST khi đang múa 16 liên trảm! */
    public static boolean tryMitigateSkillDamage(LivingEntity victim, DamageSource source, float amount) {
        if (Boolean.TRUE.equals(REENTRANT_MITIGATION.get()) || amount <= 0.0F || source == null) {
            return false;
        }
        if (!(victim instanceof ServerPlayer sp)) {
            return false;
        }
        ActiveSkill sk = ACTIVE.get(sp.getUUID());
        if (sk == null) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        boolean dashIframe = (sk.skillType == KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR && sk.elapsedTicks <= 8)
                || (sk.skillType == KiritoSkillVfxPayload.SKILL_STARBURST_STREAM && sk.elapsedTicks >= 43);
        if (dashIframe) {
            return true;
        }
        if (sk.skillType == KiritoSkillVfxPayload.SKILL_STARBURST_STREAM) {
            float reduced = amount * 0.50F;
            if (reduced > 0.05F) {
                REENTRANT_MITIGATION.set(Boolean.TRUE);
                try {
                    sp.hurt(source, reduced);
                } finally {
                    REENTRANT_MITIGATION.set(Boolean.FALSE);
                }
            }
            return true;
        }
        return false;
    }

    public static boolean tryCastDualSkill(ServerPlayer sp, ServerLevel sl, ItemStack mainStack, int artIndex) {
        if (ACTIVE.containsKey(sp.getUUID())) {
            return false;
        }
        boolean isStarburst = (artIndex == 2);
        long now = sl.getGameTime();
        boolean isNightSkyMain = mainStack.is(ModItems.NIGHT_SKY_BLADE);
        long cdUntil = isNightSkyMain
                ? (isStarburst ? NightSkyBladeItem.getArt2CooldownUntil(mainStack) : NightSkyBladeItem.getArt1CooldownUntil(mainStack))
                : (isStarburst ? BlueRoseSwordItem.getArt2CooldownUntil(mainStack) : BlueRoseSwordItem.getArt1CooldownUntil(mainStack));

        if (!sp.isCreative() && now < cdUntil) {
            float rem = (cdUntil - now) / 20.0F;
            String label = isStarburst ? "Starburst Stream (16-Hit)" : "Double Circular";
            sp.displayClientMessage(Component.literal(
                    "§d✦ §b" + label + " recharging: §f" + String.format(Locale.ROOT, "%.1fs", rem)), true);
            return false;
        }

        // Tự động rút kiếm nếu đang tra vỏ
        if (isNightSkyMain && NightSkyBladeItem.isSheathed(mainStack)) {
            NightSkyBladeItem.setSheathed(mainStack, false);
        } else if (!isNightSkyMain && BlueRoseSwordItem.isSheathed(mainStack)) {
            BlueRoseSwordItem.setSheathed(mainStack, false);
        }

        long nextCd = now + (isStarburst ? STARBURST_STREAM_CD_TICKS : DOUBLE_CIRCULAR_CD_TICKS);
        if (isNightSkyMain) {
            if (isStarburst) NightSkyBladeItem.setArt2CooldownUntil(mainStack, nextCd);
            else NightSkyBladeItem.setArt1CooldownUntil(mainStack, nextCd);
        } else {
            if (isStarburst) BlueRoseSwordItem.setArt2CooldownUntil(mainStack, nextCd);
            else BlueRoseSwordItem.setArt1CooldownUntil(mainStack, nextCd);
        }

        ItemStack offStack = sp.getOffhandItem();
        byte rStyle = resolveBladeStyle(mainStack);
        byte lStyle = resolveBladeStyle(offStack);
        boolean hasBlueRose = mainStack.is(ModItems.BLUE_ROSE_SWORD) || offStack.is(ModItems.BLUE_ROSE_SWORD);

        byte skillType = isStarburst
                ? KiritoSkillVfxPayload.SKILL_STARBURST_STREAM
                : KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR;
        int totalTicks = isStarburst ? STARBURST_TOTAL_TICKS : DOUBLE_CIRCULAR_TOTAL_TICKS;
        int[] hitTicks = isStarburst ? STARBURST_HIT_TICKS : DOUBLE_CIRCULAR_HIT_TICKS;

        ACTIVE.put(sp.getUUID(), new ActiveSkill(sp.getUUID(), skillType, totalTicks, hitTicks, rStyle, lStyle, hasBlueRose));

        // Đồng bộ animation 2 tay Song Kiếm tới Client (chủ nhân + mọi người chơi trong 64 block!)
        if (isNightSkyMain) {
            NightSkyMoveType move = isStarburst ? NightSkyMoveType.STARBURST_STREAM : NightSkyMoveType.DOUBLE_CIRCULAR;
            ModNetworking.sendNightSkySyncNearby(sl, sp.position(), new NightSkySyncPayload(
                    isStarburst ? NightSkySyncPayload.EVENT_WEAPON_ART_2 : NightSkySyncPayload.EVENT_WEAPON_ART_1,
                    sp.getId(), (byte) move.id, move.baseDisplayTicks,
                    sp.getX(), sp.getY() + sp.getBbHeight() * 0.60, sp.getZ(), sp.getYRot()));
        } else {
            BlueRoseMoveType move = isStarburst ? BlueRoseMoveType.STARBURST_STREAM : BlueRoseMoveType.DOUBLE_CIRCULAR;
            ModNetworking.sendBlueRoseSyncNearby(sl, sp.position(), new BlueRoseSyncPayload(
                    isStarburst ? BlueRoseSyncPayload.EVENT_WEAPON_ART_2 : BlueRoseSyncPayload.EVENT_WEAPON_ART_1,
                    sp.getId(), (byte) move.id, move.baseDisplayTicks,
                    sp.getX(), sp.getY() + sp.getBbHeight() * 0.60, sp.getZ(), sp.getYRot()));
        }

        // Lực phóng mở màn & âm thanh kích hoạt Sword Skill đặc trưng SAO!
        Vec3 flat = horizontalLook(sp);
        if (isStarburst) {
            sp.setDeltaMovement(flat.x * 0.52, Math.max(sp.getDeltaMovement().y, 0.04), flat.z * 0.52);
            sp.hurtMarked = true;
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.90F, 1.55F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 1.0F, 1.28F);
            sp.displayClientMessage(Component.literal("§5✦ §b§lSTARBURST STREAM §5✦"), true);
        } else {
            sp.setDeltaMovement(flat.x * 0.88, Math.max(sp.getDeltaMovement().y, 0.08), flat.z * 0.88);
            sp.hurtMarked = true;
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.85F, 1.40F);
            sp.displayClientMessage(Component.literal("§d✦ §b§lDOUBLE CIRCULAR §d✦"), true);
        }
        return true;
    }

    /** Phát sóng VFX 3D Sonic Leap khi người chơi đang Chạy + Nhảy + Chém Song Kiếm! */
    public static void triggerSonicLeapVfx(ServerPlayer sp, ServerLevel sl, ItemStack mainStack) {
        Vec3 flat = horizontalLook(sp);
        sp.setDeltaMovement(flat.x * 0.72, -0.18, flat.z * 0.72);
        sp.hurtMarked = true;
        byte rStyle = resolveBladeStyle(mainStack);
        byte lStyle = resolveBladeStyle(sp.getOffhandItem());
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_SONIC_LEAP, (byte) 1,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.58, sp.getZ(),
                sp.getYRot(), sp.getXRot(), rStyle, lStyle));
    }

    public static void tickServer(MinecraftServer server) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ActiveSkill>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ActiveSkill sk = it.next().getValue();
            ServerPlayer sp = server.getPlayerList().getPlayer(sk.playerId);
            if (sp == null || !sp.isAlive() || sp.isSpectator() || !(sp.level() instanceof ServerLevel sl)) {
                it.remove();
                continue;
            }
            // Nếu người chơi cất hết song kiếm giữa chừng thì dừng sạch sẽ
            if (!NightSkyCombatHandler.isDualWielding(sp) && !BlueRoseCombatHandler.isDualWielding(sp)) {
                it.remove();
                continue;
            }

            sk.elapsedTicks++;
            while (sk.nextHitIdx < sk.hitTicks.length && sk.elapsedTicks >= sk.hitTicks[sk.nextHitIdx]) {
                int hitNumber = sk.nextHitIdx + 1;
                sk.nextHitIdx++;
                if (sk.skillType == KiritoSkillVfxPayload.SKILL_STARBURST_STREAM) {
                    executeStarburstHit(sp, sl, sk, hitNumber);
                } else {
                    executeDoubleCircularHit(sp, sl, sk, hitNumber);
                }
            }

            if (sk.elapsedTicks >= sk.totalTicks) {
                it.remove();
            }
        }
    }

    private static void executeDoubleCircularHit(ServerPlayer sp, ServerLevel sl, ActiveSkill sk, int hitNum) {
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float mult = (hitNum == 1) ? 1.45F : 1.75F;
        float dmg = (float) (baseDmg * mult * 1.15F);
        double rad = (hitNum == 1) ? 4.8 : 5.4;
        Vec3 flat = horizontalLook(sp);

        if (hitNum == 2) {
            sp.setDeltaMovement(flat.x * 0.48, Math.max(sp.getDeltaMovement().y, 0.04), flat.z * 0.48);
            sp.hurtMarked = true;
        }

        Vec3 center = sp.position().add(0.0, 1.0, 0.0);
        AABB box = new AABB(center.x - rad, center.y - 1.6, center.z - rad,
                center.x + rad, center.y + 2.2, center.z + rad);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp));

        for (LivingEntity target : targets) {
            if (target.distanceToSqr(sp) > (rad + 0.6) * (rad + 0.6)) {
                continue;
            }
            target.invulnerableTime = 0;
            target.hurt(sp.damageSources().playerAttack(sp), dmg);
            Vec3 away = target.position().subtract(sp.position());
            Vec3 dir = new Vec3(away.x, 0.0, away.z);
            dir = dir.lengthSqr() > 1e-4 ? dir.normalize() : flat;
            if (hitNum == 1) {
                // Nhát 1 kéo nhẹ mục tiêu vào tầm xoáy của nhát 2!
                target.push(-dir.x * 0.18 + flat.x * 0.25, 0.16, -dir.z * 0.18 + flat.z * 0.25);
            } else {
                target.push(dir.x * 0.78, 0.34, dir.z * 0.78);
                if (sk.hasBlueRose) {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2, false, false, true));
                    target.setTicksFrozen(Math.max(target.getTicksFrozen(), 90));
                }
            }
            target.hurtMarked = true;
        }

        if (hitNum == 1) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.32F);
        } else {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.18F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.90F, 1.65F);
            sp.getMainHandItem().hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
        }

        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR, (byte) hitNum,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.56, sp.getZ(),
                sp.getYRot(), sp.getXRot(), sk.rightStyle, sk.leftStyle));
    }

    private static void executeStarburstHit(ServerPlayer sp, ServerLevel sl, ActiveSkill sk, int hitNum) {
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Vec3 flat = horizontalLook(sp);
        boolean isHit15 = (hitNum == 15);
        boolean isHit16 = (hitNum == 16);

        // Bước trượt bám sát mục tiêu mượt mà từng nhát như Kirito ép góc The Gleam Eyes / Gabriel!
        double stepBoost = isHit16 ? 0.56 : (isHit15 ? 0.24 : 0.16);
        sp.setDeltaMovement(flat.x * stepBoost, isHit15 ? 0.14 : sp.getDeltaMovement().y * 0.4, flat.z * stepBoost);
        sp.hurtMarked = true;

        float mult = isHit16 ? 2.60F : (isHit15 ? 1.40F : 0.50F);
        float dmg = (float) (baseDmg * mult * 1.15F);
        double reach = isHit16 ? 6.6 : 5.8;
        double sweepRad = isHit16 ? 5.6 : 4.2;

        Vec3 center = sp.position().add(0.0, 1.0, 0.0).add(flat.scale(isHit16 ? 2.4 : 1.9));
        AABB box = new AABB(center.x - sweepRad, center.y - 1.8, center.z - sweepRad,
                center.x + sweepRad, center.y + 2.6, center.z + sweepRad);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp));

        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().subtract(sp.position());
            Vec3 flatTo = new Vec3(toTarget.x, 0.0, toTarget.z);
            if (!isHit16 && flatTo.lengthSqr() > 1e-4 && flatTo.normalize().dot(flat) < -0.15) {
                continue;
            }
            if (target.distanceToSqr(sp) > (reach + 0.8) * (reach + 0.8)) {
                continue;
            }
            // Phá i-frame giữa 16 nhát liên trảm -> đủ trọn vẹn 16 cú chém nổ sát thương liên hoàn!
            target.invulnerableTime = 0;
            target.hurt(sp.damageSources().playerAttack(sp), dmg);
            if (isHit16) {
                Vec3 dir = flatTo.lengthSqr() > 1e-4 ? flatTo.normalize() : flat;
                target.push(dir.x * 1.15, 0.48, dir.z * 1.15);
                if (sk.hasBlueRose) {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 90, 3, false, false, true));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 90, 1, false, false, true));
                    target.setTicksFrozen(Math.max(target.getTicksFrozen(), 130));
                }
            } else if (isHit15) {
                target.push(flat.x * 0.28, 0.42, flat.z * 0.28);
            } else {
                // Giữ mục tiêu khựng lại đúng tầm kiếm trong 14 nhát đầu để không bị hất bay mất khỏi combo!
                target.setDeltaMovement(flat.x * 0.14, Math.min(target.getDeltaMovement().y, 0.08), flat.z * 0.14);
                if (sk.hasBlueRose && (hitNum % 2 == 0)) {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false, true));
                }
            }
            target.hurtMarked = true;
        }

        // Âm thanh tăng cao độ dồn dập từng nhát (1 -> 15) -> Vỡ tinh thể + Sấm rền ở Nhát 16!
        if (isHit16) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.95F, 1.30F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.85F, 1.45F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.10F, 1.15F);
            sp.getMainHandItem().hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
            sp.displayClientMessage(Component.literal("§b§l✦✦ STARBURST STREAM — 16 HITS FINISHER!! ✦✦"), true);
        } else if (isHit15) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 1.05F, 1.65F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.95F, 1.90F);
            sp.displayClientMessage(Component.literal("§d✦ §bSTARBURST STREAM §7— §e§l15 HITS §d✦"), true);
        } else {
            float pitch = 1.05F + (hitNum - 1) * 0.055F;
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, pitch);
            if (hitNum % 3 == 0) {
                sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 0.65F, Math.min(2.0F, pitch + 0.12F));
            }
            String accent = (hitNum % 2 == 1) ? "§5" : "§b";
            sp.displayClientMessage(Component.literal(
                    accent + "✦ §fSTARBURST STREAM §7— " + accent + "§l" + hitNum + " §fHITS " + accent + "✦"), true);
        }

        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_STARBURST_STREAM, (byte) hitNum,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.58, sp.getZ(),
                sp.getYRot(), sp.getXRot(), sk.rightStyle, sk.leftStyle));
    }

    private static Vec3 horizontalLook(ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 1e-4) {
            float yr = sp.getYRot() * Mth.DEG_TO_RAD;
            return new Vec3(-Mth.sin(yr), 0.0, Mth.cos(yr));
        }
        return flat.normalize();
    }
}

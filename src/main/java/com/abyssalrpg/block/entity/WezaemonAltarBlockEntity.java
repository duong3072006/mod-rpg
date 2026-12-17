package com.abyssalrpg.block.entity;

import com.abyssalrpg.block.WezaemonAltarBlock;
import com.abyssalrpg.entity.mythic.KirinGolemEntity;
import com.abyssalrpg.entity.mythic.WezaemonBossEntity;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.abyssalrpg.registry.ModBlockEntities;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.structure.WezaemonArenaBuilder;
import com.abyssalrpg.structure.WezaemonArenaManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Drives the **3-second (`60-tick`) Moonlit Cherry Blossom Summoning Ritual** when a player
 * offers `tombguard_incense` at the Ancient Tombstone Altar (`abyssalrpg:wezaemon_altar`).
 */
public final class WezaemonAltarBlockEntity extends BlockEntity {
    public static final int RITUAL_DURATION_TICKS = 60; // 3.0 seconds

    private int ritualTick = 0;
    private boolean ritualActive = false;
    @Nullable
    private UUID summonerUuid;

    public WezaemonAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WEZAEMON_ALTAR, pos, state);
    }

    public boolean isRitualActive() {
        return ritualActive;
    }

    /** Resets the Tombstone Altar cleanly back to `IDLE_SEALED` after an arena wipe or boss defeat. */
    public void resetToSealed() {
        this.ritualActive = false;
        this.ritualTick = 0;
        this.summonerUuid = null;
        this.setChanged();
    }

    public boolean startSummonRitual(ServerLevel sl, @Nullable ServerPlayer player) {
        if (ritualActive) {
            return false;
        }
        // Prevent duplicate summons if Wezaemon or Kirin is already active in this arena
        AABB arenaBox = new AABB(worldPosition).inflate(WezaemonArenaBuilder.ARENA_RADIUS + 20.0);
        boolean bossAlive = !sl.getEntitiesOfClass(WezaemonBossEntity.class, arenaBox, WezaemonBossEntity::isAlive).isEmpty()
                || !sl.getEntitiesOfClass(KirinGolemEntity.class, arenaBox, KirinGolemEntity::isAlive).isEmpty();
        if (bossAlive) {
            if (player != null) {
                player.displayClientMessage(Component.literal("§c✖ Wezaemon the Tombguard đã hiện thân trong lăng mộ này!"), true);
            }
            return false;
        }

        this.ritualActive = true;
        this.ritualTick = 0;
        this.summonerUuid = player != null ? player.getUUID() : null;
        this.setChanged();

        Vec3 altarPos = Vec3.atCenterOf(worldPosition);
        ShockwaveRingEntity.spawn(sl, altarPos.add(0.0, 0.15, 0.0), 10.0F, 0x88D9C8, 28);
        sl.playSound(null, altarPos.x, altarPos.y + 1.0, altarPos.z,
                SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2.0F, 0.62F);
        sl.playSound(null, altarPos.x, altarPos.y + 1.0, altarPos.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4F, 0.72F);

        Component msg = Component.literal("§b§l✦ Khói Hương Mộ Thủ lan tỏa dưới tán Anh Đào Đêm Trăng...");
        for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, arenaBox)) {
            sp.displayClientMessage(msg, false);
        }

        // Pre-warm moonlit atmosphere immediately during the 3-second ritual!
        BlockPos arenaCenter = computeArenaCenter();
        WezaemonArenaManager.beginRitualAtmosphere(sl, arenaCenter, RITUAL_DURATION_TICKS + 40);
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WezaemonAltarBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || !be.ritualActive) {
            return;
        }

        be.ritualTick++;
        Direction facing = state.hasProperty(WezaemonAltarBlock.FACING)
                ? state.getValue(WezaemonAltarBlock.FACING)
                : Direction.SOUTH;
        Vec3 altarCenter = Vec3.atCenterOf(pos);
        // Exact Wezaemon Spawn Anchor: (0, 0, -16) relative to arena center = +6 blocks forward from altar at (0, 0, -22)!
        int spawnOffsetFromAltar = WezaemonArenaBuilder.WEZAEMON_SPAWN_OFFSET_Z - WezaemonArenaBuilder.ALTAR_OFFSET_Z;
        Vec3 spawnPoint = new Vec3(
                pos.getX() + 0.5 + facing.getStepX() * spawnOffsetFromAltar,
                pos.getY(),
                pos.getZ() + 0.5 + facing.getStepZ() * spawnOffsetFromAltar
        );

        float progress = Mth.clamp(be.ritualTick / (float) RITUAL_DURATION_TICKS, 0.0F, 1.0F);

        // Rising incense smoke directly from the altar censer
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                altarCenter.x, altarCenter.y + 0.95, altarCenter.z,
                2, 0.18, 0.15, 0.18, 0.015);

        // Swirling glowing cyan-violet mist & drifting cherry petals converging at the summoning circle!
        double spiralRadius = Mth.lerp(progress, 5.2, 0.85);
        for (int arm = 0; arm < 3; arm++) {
            double ang = be.ritualTick * 0.28 + arm * (Mth.TWO_PI / 3.0);
            double px = spawnPoint.x + Math.cos(ang) * spiralRadius;
            double pz = spawnPoint.z + Math.sin(ang) * spiralRadius;
            double py = spawnPoint.y + 0.25 + progress * 2.8;
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py, pz, 1, 0.05, 0.05, 0.05, 0.01);
            sl.sendParticles(ParticleTypes.DRAGON_BREATH, px, py - 0.15, pz, 1, 0.08, 0.05, 0.08, 0.008);
        }
        sl.sendParticles(ParticleTypes.CHERRY_LEAVES,
                spawnPoint.x, spawnPoint.y + 3.2, spawnPoint.z,
                5, 3.6, 1.8, 3.6, 0.02);
        sl.sendParticles(ParticleTypes.END_ROD,
                spawnPoint.x, spawnPoint.y + 0.3 + progress * 2.4, spawnPoint.z,
                2, 0.65, 0.45, 0.65, 0.03);

        // Timed ancient bell tolls & approaching thunder rumble at 1.0s and 2.0s
        if (be.ritualTick == 20 || be.ritualTick == 40) {
            float pitch = (be.ritualTick == 20) ? 0.72F : 0.86F;
            sl.playSound(null, spawnPoint.x, spawnPoint.y + 1.5, spawnPoint.z,
                    SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.8F, pitch);
            sl.playSound(null, spawnPoint.x, spawnPoint.y + 1.5, spawnPoint.z,
                    SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 0.75F, 0.65F + progress * 0.3F);
            ShockwaveRingEntity.spawn(sl, spawnPoint.add(0.0, 0.15, 0.0), 7.5F, 0x9C6BFF, 18);
        }

        // Climax at 3.0s (60 ticks): Thunder flash, shockwave & Wezaemon manifestation!
        if (be.ritualTick >= RITUAL_DURATION_TICKS) {
            be.completeRitual(sl, spawnPoint, facing);
        }
    }

    private void completeRitual(ServerLevel sl, Vec3 spawnPoint, Direction facing) {
        this.ritualActive = false;
        this.ritualTick = 0;
        this.setChanged();

        WezaemonBossEntity boss = ModEntities.WEZAEMON_BOSS.create(sl);
        if (boss == null) {
            return;
        }
        BlockPos arenaCenter = computeArenaCenter();
        float yaw = facing.toYRot(); // Direction.SOUTH -> yaw = 0.0F (facing South!)
        boss.moveTo(spawnPoint.x, spawnPoint.y + 0.05, spawnPoint.z, yaw, 0.0F);
        boss.setArenaCenter(arenaCenter);
        boss.sealAtAltar();

        if (summonerUuid != null && sl.getPlayerByUUID(summonerUuid) instanceof ServerPlayer sp && !sp.isCreative()) {
            boss.setTarget(sp);
        }
        sl.addFreshEntity(boss);
        // Clean IDLE_SEALED -> PHASE1_SOLO awakening transition at ritual climax!
        boss.awakenFromAltar(sl);

        // Bind Wezaemon to the 34-block Moonlit Cherry Blossom Arena (moonlit night + petals + barrier + wipe reset!)
        WezaemonArenaManager.activateArena(sl, arenaCenter, this.worldPosition, boss.getUUID());

        // Dramatic visual-only lightning bolt, shockwave, ancient bell & thunder burst!
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(spawnPoint.x, spawnPoint.y + 0.1, spawnPoint.z);
            bolt.setVisualOnly(true);
            sl.addFreshEntity(bolt);
        }
        ShockwaveRingEntity.spawn(sl, spawnPoint.add(0.0, 0.2, 0.0), 14.0F, 0x88D9C8, 28);
        ShockwaveRingEntity.spawn(sl, spawnPoint.add(0.0, 0.4, 0.0), 10.5F, 0xB26BFF, 22);
        sl.sendParticles(ParticleTypes.CHERRY_LEAVES, spawnPoint.x, spawnPoint.y + 2.5, spawnPoint.z,
                60, 5.5, 2.8, 5.5, 0.06);
        sl.sendParticles(ParticleTypes.END_ROD, spawnPoint.x, spawnPoint.y + 1.6, spawnPoint.z,
                42, 1.5, 2.0, 1.5, 0.09);
        sl.sendParticles(ParticleTypes.CLOUD, spawnPoint.x, spawnPoint.y + 0.8, spawnPoint.z,
                32, 2.2, 0.6, 2.2, 0.05);

        sl.playSound(null, spawnPoint.x, spawnPoint.y + 1.5, spawnPoint.z,
                SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.2F, 0.56F);
        sl.playSound(null, spawnPoint.x, spawnPoint.y + 1.5, spawnPoint.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.6F, 0.95F);

        AABB announceBox = new AABB(arenaCenter).inflate(WezaemonArenaBuilder.ARENA_RADIUS + 24.0);
        Component announce = Component.literal("§f§l⚔ WEZAEMON THE TOMBGUARD ĐÃ THỨC TỈNH DƯỚI ĐÊM TRĂNG ANH ĐÀO!");
        for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, announceBox)) {
            sp.displayClientMessage(announce, false);
        }
    }

    /**
     * Computes the courtyard center 28 blocks forward from the tombstone altar along its facing direction.
     */
    public BlockPos computeArenaCenter() {
        Direction facing = getBlockState().hasProperty(WezaemonAltarBlock.FACING)
                ? getBlockState().getValue(WezaemonAltarBlock.FACING)
                : Direction.SOUTH;
        int offset = Math.abs(WezaemonArenaBuilder.ALTAR_OFFSET_Z);
        return worldPosition.relative(facing, offset).below();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("RitualActive", ritualActive);
        tag.putInt("RitualTick", ritualTick);
        if (summonerUuid != null) {
            tag.putUUID("SummonerUuid", summonerUuid);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ritualActive = tag.getBoolean("RitualActive");
        ritualTick = tag.getInt("RitualTick");
        summonerUuid = tag.hasUUID("SummonerUuid") ? tag.getUUID("SummonerUuid") : null;
    }
}

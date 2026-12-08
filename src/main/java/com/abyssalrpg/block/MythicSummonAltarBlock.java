package com.abyssalrpg.block;

import com.abyssalrpg.block.entity.AltarEyeBlockEntity;
import com.abyssalrpg.entity.AbstractAbyssalBoss;
import com.abyssalrpg.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Dedicated Mythological Temple Summoning Altar.
 * Each temple binds this altar to one of the 7 Boss Titans (0..6),
 * matching the exact theme, palette, and architecture of its boss:
 *   0 = Fenrir (Fel — Divine Gale Wolf)
 *   1 = Spirit Hydra (Four-Headed Spectral Titan)
 *   2 = Jormungandr (The World Serpent)
 *   3 = Leviathan (Abyssal Hydrothermal Sea Titan)
 *   4 = Cinder Dragon (Volcanic Basalt Fire Dragon)
 *   5 = Cerberus (Three-Headed Hellhound of the Underworld)
 *   6 = Nightmare Knight (Colossal Crimson-Obsidian Bone-Demon)
 */
public class MythicSummonAltarBlock extends Block implements EntityBlock {
    public static final int GOD_FENRIR = 0;
    public static final int GOD_HYDRA = 1;
    public static final int GOD_JORMUNGANDR = 2;
    public static final int GOD_LEVIATHAN = 3;
    public static final int GOD_CINDER_DRAGON = 4;
    public static final int GOD_CERBERUS = 5;
    public static final int GOD_NIGHTMARE_KNIGHT = 6;
    public static final int GOD_COUNT = 7;

    public static final IntegerProperty BOSS_TYPE = IntegerProperty.create("boss_type", 0, 6);

    @SuppressWarnings("this-escape")
    public MythicSummonAltarBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(BOSS_TYPE, GOD_FENRIR));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BOSS_TYPE);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AltarEyeBlockEntity(pos, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int god = state.getValue(BOSS_TYPE);
        ParticleOptions p = switch (god) {
            case GOD_FENRIR -> ParticleTypes.SNOWFLAKE;
            case GOD_HYDRA -> ParticleTypes.SOUL_FIRE_FLAME;
            case GOD_JORMUNGANDR -> ParticleTypes.DRAGON_BREATH;
            case GOD_LEVIATHAN -> ParticleTypes.GLOW;
            case GOD_CINDER_DRAGON -> ParticleTypes.FLAME;
            case GOD_CERBERUS -> ParticleTypes.FLAME;
            default -> ParticleTypes.CRIMSON_SPORE;
        };
        // Swirling outer halo particle ring around the floating 3D Eye!
        double angle = (level.getGameTime() * 0.22 + random.nextDouble() * 1.4) % (Math.PI * 2.0);
        double rad = 0.68 + random.nextDouble() * 0.28;
        double px = pos.getX() + 0.5 + Math.cos(angle) * rad;
        double py = pos.getY() + 1.35 + (random.nextDouble() - 0.5) * 0.55;
        double pz = pos.getZ() + 0.5 + Math.sin(angle) * rad;
        level.addParticle(p, px, py, pz, -Math.sin(angle) * 0.03, 0.02, Math.cos(angle) * 0.03);
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.END_ROD,
                    pos.getX() + 0.5 + Math.cos(angle + Math.PI) * 0.55,
                    pos.getY() + 1.50 + (random.nextDouble() - 0.5) * 0.35,
                    pos.getZ() + 0.5 + Math.sin(angle + Math.PI) * 0.55,
                    0.0, 0.03, 0.0);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            int bossType = state.getValue(BOSS_TYPE);

            // Shift + Right-Click in Creative cycles which Mythological God is bound to this Altar
            if (serverPlayer.isShiftKeyDown() && serverPlayer.isCreative()) {
                int next = (bossType + 1) % GOD_COUNT;
                serverLevel.setBlock(pos, state.setValue(BOSS_TYPE, next), Block.UPDATE_ALL);
                serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.15f);
                serverPlayer.sendSystemMessage(Component.literal("✦ Mythic Altar attuned to: " + getGodTitle(next))
                        .withStyle(getGodColor(next), ChatFormatting.BOLD));
                return InteractionResult.SUCCESS;
            }

            EntityType<? extends AbstractAbyssalBoss> bossEntityType = getGodEntityType(bossType);

            // Guard against duplicate summons while the temple's god is already alive nearby
            AABB checkBox = new AABB(pos).inflate(96.0);
            List<? extends AbstractAbyssalBoss> existing = serverLevel.getEntities(
                    bossEntityType,
                    checkBox,
                    AbstractAbyssalBoss::isAlive
            );
            if (!existing.isEmpty()) {
                serverPlayer.sendSystemMessage(Component.literal("✖ " + getGodTitle(bossType) + " is already awakened nearby!")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.SUCCESS;
            }

            AbstractAbyssalBoss boss = bossEntityType.create(serverLevel);
            if (boss != null) {
                // Shatter & remove the Mythic Summon Altar pedestal completely as the earth splits open!
                BlockState brokenAltar = serverLevel.getBlockState(pos);
                BlockState groundBeneath = serverLevel.getBlockState(pos.below());
                serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

                serverLevel.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 2.0f, 0.65f);
                serverLevel.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2.2f, 0.55f);
                serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, brokenAltar),
                        pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                        55, 0.65, 0.65, 0.65, 0.22);
                serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                                groundBeneath.isAir() ? Blocks.DEEPSLATE.defaultBlockState() : groundBeneath),
                        pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                        75, 1.8, 0.45, 1.8, 0.28);

                // Spawn the Mythic God grounded at the exact shattered altar center so it bursts UP out of the earth!
                boss.moveTo(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, serverPlayer.getYRot() + 180.0f, 0.0f);
                boss.configureForFloor(getGodFloor(bossType), pos, false);
                serverLevel.addFreshEntity(boss);

                // Visual lightning strike splitting the sky as the altar shatters
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(serverLevel);
                if (bolt != null) {
                    bolt.moveTo(pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5);
                    bolt.setVisualOnly(true);
                    serverLevel.addFreshEntity(bolt);
                }

                serverLevel.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 2.2f, 0.68f);

                Component announce = Component.literal("☠ THE EARTH SHATTERS — " + getGodTitle(bossType) + " RISES FROM BELOW!")
                        .withStyle(getGodColor(bossType), ChatFormatting.BOLD);
                for (ServerPlayer nearby : serverLevel.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(116.0))) {
                    nearby.sendSystemMessage(announce);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static EntityType<? extends AbstractAbyssalBoss> getGodEntityType(int bossType) {
        return switch (Math.floorMod(bossType, GOD_COUNT)) {
            case GOD_FENRIR -> ModEntities.FENRIR_BOSS;
            case GOD_HYDRA -> ModEntities.HYDRA_BOSS;
            case GOD_JORMUNGANDR -> ModEntities.JORMUNGANDR_BOSS;
            case GOD_LEVIATHAN -> ModEntities.LEVIATHAN_BOSS;
            case GOD_CINDER_DRAGON -> ModEntities.CINDER_DRAGON;
            case GOD_CERBERUS -> ModEntities.CERBERUS;
            default -> ModEntities.NIGHTMARE_KNIGHT;
        };
    }

    public static int getGodFloor(int bossType) {
        return switch (Math.floorMod(bossType, GOD_COUNT)) {
            case GOD_FENRIR -> 15;
            case GOD_HYDRA -> 15;
            case GOD_JORMUNGANDR -> 16;
            case GOD_LEVIATHAN -> 18;
            case GOD_CINDER_DRAGON -> 20;
            case GOD_CERBERUS -> 16;
            default -> 20;
        };
    }

    public static String getGodKey(int bossType) {
        return switch (Math.floorMod(bossType, GOD_COUNT)) {
            case GOD_FENRIR -> "fenrir";
            case GOD_HYDRA -> "hydra";
            case GOD_JORMUNGANDR -> "jormungandr";
            case GOD_LEVIATHAN -> "leviathan";
            case GOD_CINDER_DRAGON -> "cinder_dragon";
            case GOD_CERBERUS -> "cerberus";
            default -> "nightmare_knight";
        };
    }

    public static String getGodTitle(int bossType) {
        return switch (Math.floorMod(bossType, GOD_COUNT)) {
            case GOD_FENRIR -> "FEL — FENRIR (Divine Gale Wolf)";
            case GOD_HYDRA -> "SPIRIT HYDRA (Four-Headed Spectral Titan)";
            case GOD_JORMUNGANDR -> "JÖRMUNGANDR (The World Serpent)";
            case GOD_LEVIATHAN -> "LEVIATHAN (Abyssal Hydrothermal Titan)";
            case GOD_CINDER_DRAGON -> "CINDER DRAGON (Volcanic Basalt Dragon)";
            case GOD_CERBERUS -> "CERBERUS (Three-Headed Hellhound)";
            default -> "NIGHTMARE KNIGHT (Colossal Bone-Demon)";
        };
    }

    public static ChatFormatting getGodColor(int bossType) {
        return switch (Math.floorMod(bossType, GOD_COUNT)) {
            case GOD_FENRIR -> ChatFormatting.AQUA;
            case GOD_HYDRA -> ChatFormatting.AQUA;
            case GOD_JORMUNGANDR -> ChatFormatting.DARK_PURPLE;
            case GOD_LEVIATHAN -> ChatFormatting.DARK_AQUA;
            case GOD_CINDER_DRAGON -> ChatFormatting.GOLD;
            case GOD_CERBERUS -> ChatFormatting.RED;
            default -> ChatFormatting.DARK_RED;
        };
    }

    public static int parseGodType(String key) {
        return switch (key.toLowerCase()) {
            case "fenrir", "fel", "wolf" -> GOD_FENRIR;
            case "hydra", "spirit_hydra" -> GOD_HYDRA;
            case "jormungandr", "world_serpent", "serpent", "cobra" -> GOD_JORMUNGANDR;
            case "leviathan", "ocean", "sea" -> GOD_LEVIATHAN;
            case "cinder_dragon", "cinder", "dragon" -> GOD_CINDER_DRAGON;
            case "cerberus", "hellhound" -> GOD_CERBERUS;
            case "nightmare_knight", "nightmare", "knight" -> GOD_NIGHTMARE_KNIGHT;
            default -> -1;
        };
    }
}


package com.abyssalrpg.registry;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mob.CryptSkeletonSoldierEntity;
import com.abyssalrpg.entity.mob.SoulfireArrowEntity;
import com.abyssalrpg.entity.mob.SoulfireSkeletonArcherEntity;
import com.abyssalrpg.entity.mythic.CerberusBossEntity;
import com.abyssalrpg.entity.mythic.CinderDragonBossEntity;
import com.abyssalrpg.entity.mythic.CyclopsWardenBossEntity;
import com.abyssalrpg.entity.mythic.FenrirBossEntity;
import com.abyssalrpg.entity.mythic.HydraBossEntity;
import com.abyssalrpg.entity.mythic.JormungandrBossEntity;
import com.abyssalrpg.entity.mythic.KirinGolemEntity;
import com.abyssalrpg.entity.mythic.LeviathanBossEntity;
import com.abyssalrpg.entity.mythic.NightmareKnightBossEntity;
import com.abyssalrpg.entity.mythic.WezaemonBossEntity;
import com.abyssalrpg.entity.mythic.wezaemon.KirinMissileEntity;
import com.abyssalrpg.entity.mythic.cinder.CinderDragonHitboxPartEntity;
import com.abyssalrpg.entity.mythic.cinder.EternalFlareStreakEntity;
import com.abyssalrpg.entity.mythic.hydra.HydraHitboxPartEntity;
import com.abyssalrpg.entity.mythic.jormungandr.JormungandrHitboxPartEntity;
import com.abyssalrpg.entity.mythic.jormungandr.VenomProjectileEntity;
import com.abyssalrpg.entity.mythic.nightmare.NightmareBoneSpikeEntity;
import com.abyssalrpg.entity.mythic.nightmare.NightmareHitboxPartEntity;
import com.abyssalrpg.entity.vfx.AbyssalOrbEntity;
import com.abyssalrpg.entity.vfx.EnergySlashEntity;
import com.abyssalrpg.entity.vfx.LaserBeamEntity;
import com.abyssalrpg.entity.vfx.MagicCircleEntity;
import com.abyssalrpg.entity.vfx.PhantomTridentEntity;
import com.abyssalrpg.entity.vfx.PhoenixFlameEntity;
import com.abyssalrpg.entity.vfx.SeveredHydraHeadEntity;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ModEntities {
    // Core Colossal Boss (Cinder Dragon)
    public static final EntityType<CinderDragonBossEntity> CINDER_DRAGON = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("cinder_dragon"),
            EntityType.Builder.of(CinderDragonBossEntity::new, MobCategory.MONSTER)
                    .sized(CinderDragonBossEntity.CORE_COLLISION_WIDTH,
                           CinderDragonBossEntity.CORE_COLLISION_HEIGHT)
                    .eyeHeight(CinderDragonBossEntity.CORE_EYE_HEIGHT)
                    .fireImmune()
                    .clientTrackingRange(36) // 576 blocks bao trọn sải cánh ~31 block & tầm BossBar 140 block
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<CinderDragonHitboxPartEntity> CINDER_DRAGON_HITBOX_PART = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("cinder_dragon_hitbox_part"),
            EntityType.Builder.of(CinderDragonHitboxPartEntity::new, MobCategory.MISC)
                    .sized(3.2f, 3.2f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(36)
                    .updateInterval(1)
                    .build()
    );

    // Legendary Mythological Titan Bosses (Fenrir, Spirit Hydra, Jormungandr, Leviathan, Cerberus, Nightmare Knight)
    public static final EntityType<FenrirBossEntity> FENRIR_BOSS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("fenrir_boss"),
            EntityType.Builder.of(FenrirBossEntity::new, MobCategory.MONSTER)
                    .sized(FenrirBossEntity.HITBOX_WIDTH, FenrirBossEntity.HITBOX_HEIGHT)
                    .eyeHeight(FenrirBossEntity.HITBOX_EYE_HEIGHT)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<HydraBossEntity> HYDRA_BOSS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("spirit_hydra"),
            EntityType.Builder.of(HydraBossEntity::new, MobCategory.MONSTER)
                    .sized(HydraBossEntity.BASE_WIDTH * HydraBossEntity.SCALE,
                           HydraBossEntity.BASE_HEIGHT * HydraBossEntity.SCALE)
                    .eyeHeight(HydraBossEntity.BASE_EYE_HEIGHT * HydraBossEntity.SCALE)
                    .fireImmune()
                    .clientTrackingRange(24) // 384 blocks cho Spirit Hydra 4 đầu kích thước ngang/nhỉnh Leviathan
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<HydraHitboxPartEntity> HYDRA_HITBOX_PART = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("hydra_hitbox_part"),
            EntityType.Builder.of(HydraHitboxPartEntity::new, MobCategory.MISC)
                    .sized(2.4f, 2.4f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build()
    );
    public static final EntityType<JormungandrBossEntity> JORMUNGANDR_BOSS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("jormungandr"),
            EntityType.Builder.of(JormungandrBossEntity::new, MobCategory.MONSTER)
                    .sized(JormungandrBossEntity.CORE_HEAD_WIDTH, JormungandrBossEntity.CORE_HEAD_HEIGHT)
                    .eyeHeight(JormungandrBossEntity.CORE_EYE_HEIGHT)
                    .fireImmune()
                    .clientTrackingRange(32) // 512 blocks cho thân rắn khổng lồ dài 32-45 block
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<JormungandrHitboxPartEntity> JORMUNGANDR_HITBOX_PART = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("jormungandr_hitbox_part"),
            EntityType.Builder.of(JormungandrHitboxPartEntity::new, MobCategory.MISC)
                    .sized(2.0f, 2.0f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .build()
    );
    public static final EntityType<VenomProjectileEntity> VENOM_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("venom_projectile"),
            EntityType.Builder.of(VenomProjectileEntity::new, MobCategory.MISC)
                    .sized(0.9f, 0.9f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build()
    );
    public static final EntityType<LeviathanBossEntity> LEVIATHAN_BOSS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("leviathan"),
            EntityType.Builder.of(LeviathanBossEntity::new, MobCategory.MONSTER)
                    .sized(LeviathanBossEntity.BASE_WIDTH * LeviathanBossEntity.SCALE,
                           LeviathanBossEntity.BASE_HEIGHT * LeviathanBossEntity.SCALE)
                    .eyeHeight(LeviathanBossEntity.BASE_EYE_HEIGHT * LeviathanBossEntity.SCALE)
                    .fireImmune()
                    .clientTrackingRange(24) // 24 chunks = 384 blocks để không mất boss khổng lồ khi ở xa
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<CerberusBossEntity> CERBERUS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("cerberus"),
            EntityType.Builder.of(CerberusBossEntity::new, MobCategory.MONSTER)
                    .sized(CerberusBossEntity.BASE_WIDTH * CerberusBossEntity.SCALE,
                           CerberusBossEntity.BASE_HEIGHT * CerberusBossEntity.SCALE)
                    .eyeHeight(CerberusBossEntity.BASE_EYE_HEIGHT * CerberusBossEntity.SCALE)
                    .fireImmune()
                    .clientTrackingRange(25) // 25 chunks = 400 blocks (nhân đồng bộ theo visualScaleMultiplier=1.25)
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<NightmareKnightBossEntity> NIGHTMARE_KNIGHT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("nightmare_knight"),
            EntityType.Builder.of(NightmareKnightBossEntity::new, MobCategory.MONSTER)
                    .sized(NightmareKnightBossEntity.CORE_COLLISION_WIDTH,
                           NightmareKnightBossEntity.CORE_COLLISION_HEIGHT)
                    .eyeHeight(NightmareKnightBossEntity.CORE_EYE_HEIGHT)
                    .fireImmune()
                    .clientTrackingRange(32) // 32 chunks = 512 blocks cho boss khổng lồ cao ~19.5 block
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<NightmareHitboxPartEntity> NIGHTMARE_HITBOX_PART = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("nightmare_hitbox_part"),
            EntityType.Builder.of(NightmareHitboxPartEntity::new, MobCategory.MISC)
                    .sized(2.5f, 2.5f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .build()
    );
    public static final EntityType<NightmareBoneSpikeEntity> NIGHTMARE_BONE_SPIKE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("nightmare_bone_spike"),
            EntityType.Builder.of(NightmareBoneSpikeEntity::new, MobCategory.MISC)
                    .sized(1.6f, 4.5f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<CyclopsWardenBossEntity> CYCLOPS_WARDEN = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("cyclops_warden"),
            EntityType.Builder.of(CyclopsWardenBossEntity::new, MobCategory.MONSTER)
                    .sized(CyclopsWardenBossEntity.HITBOX_WIDTH, CyclopsWardenBossEntity.HITBOX_HEIGHT)
                    .eyeHeight(CyclopsWardenBossEntity.HITBOX_EYE_HEIGHT)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<WezaemonBossEntity> WEZAEMON_BOSS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("wezaemon_boss"),
            EntityType.Builder.of(WezaemonBossEntity::new, MobCategory.MONSTER)
                    .sized(WezaemonBossEntity.HITBOX_WIDTH, WezaemonBossEntity.HITBOX_HEIGHT)
                    .eyeHeight(WezaemonBossEntity.HITBOX_EYE_HEIGHT)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<KirinGolemEntity> KIRIN_GOLEM = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("kirin_golem"),
            EntityType.Builder.of(KirinGolemEntity::new, MobCategory.MONSTER)
                    .sized(2.4F, 4.6F)
                    .eyeHeight(3.6F)
                    .fireImmune()
                    .clientTrackingRange(28)
                    .updateInterval(2)
                    .build()
    );
    public static final EntityType<KirinMissileEntity> KIRIN_MISSILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("kirin_missile"),
            EntityType.Builder.of(KirinMissileEntity::new, MobCategory.MISC)
                    .sized(0.45F, 0.45F)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(48)
                    .updateInterval(1)
                    .build()
    );

    // 5 Custom 3D Rendered Boss Spell & VFX Entities
    public static final EntityType<MagicCircleEntity> MAGIC_CIRCLE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("magic_circle"),
            EntityType.Builder.of(MagicCircleEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(96).updateInterval(1).build()
    );
    public static final EntityType<EnergySlashEntity> ENERGY_SLASH = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("energy_slash"),
            EntityType.Builder.of(EnergySlashEntity::new, MobCategory.MISC).sized(1.0f, 1.0f).clientTrackingRange(96).updateInterval(1).build()
    );
    public static final EntityType<AbyssalOrbEntity> ABYSSAL_ORB = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("abyssal_orb"),
            EntityType.Builder.of(AbyssalOrbEntity::new, MobCategory.MISC).sized(0.8f, 0.8f).clientTrackingRange(96).updateInterval(1).build()
    );
    public static final EntityType<LaserBeamEntity> LASER_BEAM = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("laser_beam"),
            EntityType.Builder.of(LaserBeamEntity::new, MobCategory.MISC).sized(1.0f, 1.0f).clientTrackingRange(128).updateInterval(1).build()
    );
    public static final EntityType<ShockwaveRingEntity> SHOCKWAVE_RING = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("shockwave_ring"),
            EntityType.Builder.of(ShockwaveRingEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(96).updateInterval(1).build()
    );
    public static final EntityType<SeveredHydraHeadEntity> SEVERED_HYDRA_HEAD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("severed_hydra_head"),
            EntityType.Builder.of(SeveredHydraHeadEntity::new, MobCategory.MISC).sized(0.85f, 0.85f).clientTrackingRange(12).updateInterval(2).build()
    );
    public static final EntityType<EternalFlareStreakEntity> ETERNAL_FLARE_STREAK = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("eternal_flare_streak"),
            EntityType.Builder.<EternalFlareStreakEntity>of(EternalFlareStreakEntity::new, MobCategory.MISC)
                    .sized(0.85f, 0.85f).clientTrackingRange(96).updateInterval(1).build()
    );
    public static final EntityType<PhantomTridentEntity> PHANTOM_TRIDENT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("phantom_trident"),
            EntityType.Builder.<PhantomTridentEntity>of(PhantomTridentEntity::new, MobCategory.MISC)
                    .sized(0.65f, 0.65f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build()
    );
    public static final EntityType<PhoenixFlameEntity> PHOENIX_FLAME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("phoenix_flame"),
            EntityType.Builder.<PhoenixFlameEntity>of(PhoenixFlameEntity::new, MobCategory.MISC)
                    .sized(1.2f, 1.2f)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .build()
    );

    // Undead Regular Mobs (`crypt_skeleton_soldier`, `soulfire_skeleton_archer`, & `soulfire_arrow`)
    public static final EntityType<CryptSkeletonSoldierEntity> CRYPT_SKELETON_SOLDIER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("crypt_skeleton_soldier"),
            EntityType.Builder.of(CryptSkeletonSoldierEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f)
                    .eyeHeight(1.72f)
                    .clientTrackingRange(10)
                    .build()
    );
    public static final EntityType<SoulfireSkeletonArcherEntity> SOULFIRE_SKELETON_ARCHER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("soulfire_skeleton_archer"),
            EntityType.Builder.of(SoulfireSkeletonArcherEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 2.0f)
                    .eyeHeight(1.74f)
                    .clientTrackingRange(10)
                    .build()
    );
    public static final EntityType<SoulfireArrowEntity> SOULFIRE_ARROW = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, AbyssalRpgMod.id("soulfire_arrow"),
            EntityType.Builder.<SoulfireArrowEntity>of(SoulfireArrowEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .eyeHeight(0.13f)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .build()
    );

    public static void init() {
        FabricDefaultAttributeRegistry.register(CINDER_DRAGON, CinderDragonBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(FENRIR_BOSS, FenrirBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(HYDRA_BOSS, HydraBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(JORMUNGANDR_BOSS, JormungandrBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(LEVIATHAN_BOSS, LeviathanBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(CERBERUS, CerberusBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(NIGHTMARE_KNIGHT, NightmareKnightBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(CYCLOPS_WARDEN, CyclopsWardenBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(WEZAEMON_BOSS, WezaemonBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(KIRIN_GOLEM, KirinGolemEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(CRYPT_SKELETON_SOLDIER, CryptSkeletonSoldierEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SOULFIRE_SKELETON_ARCHER, SoulfireSkeletonArcherEntity.createAttributes());

        SpawnPlacements.register(
                CRYPT_SKELETON_SOLDIER,
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules
        );
        SpawnPlacements.register(
                SOULFIRE_SKELETON_ARCHER,
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules
        );
        BiomeModifications.addSpawn(
                BiomeSelectors.foundInOverworld(),
                MobCategory.MONSTER,
                CRYPT_SKELETON_SOLDIER,
                18,
                1,
                3
        );
        BiomeModifications.addSpawn(
                BiomeSelectors.includeByKey(
                        Biomes.SWAMP,
                        Biomes.MANGROVE_SWAMP,
                        Biomes.DARK_FOREST,
                        Biomes.SOUL_SAND_VALLEY
                ),
                MobCategory.MONSTER,
                SOULFIRE_SKELETON_ARCHER,
                22,
                1,
                3
        );
    }

    private ModEntities() {}
}

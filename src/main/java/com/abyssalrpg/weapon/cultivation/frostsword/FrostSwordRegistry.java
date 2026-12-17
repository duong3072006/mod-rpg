package com.abyssalrpg.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

/**
 * Isolated self-contained registry for **Băng Hồn Cổ Kiếm (`abyssalrpg:frost_soul_sword`)**
 * and its 3 Cultivation EntityTypes (Flying Sword, Orbiting Guard Sword, Myriad Sword Formation).
 */
public final class FrostSwordRegistry {
    public static final Item FROST_SOUL_SWORD = Registry.register(
            BuiltInRegistries.ITEM,
            AbyssalRpgMod.id("frost_soul_sword"),
            new FrostSoulSwordItem()
    );

    public static final EntityType<FlyingFrostSwordEntity> FLYING_FROST_SWORD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            AbyssalRpgMod.id("flying_frost_sword"),
            EntityType.Builder.<FlyingFrostSwordEntity>of(FlyingFrostSwordEntity::new, MobCategory.MISC)
                    .sized(0.65F, 0.65F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .fireImmune()
                    .build()
    );

    public static final EntityType<GuardFrostSwordEntity> GUARD_FROST_SWORD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            AbyssalRpgMod.id("guard_frost_sword"),
            EntityType.Builder.<GuardFrostSwordEntity>of(GuardFrostSwordEntity::new, MobCategory.MISC)
                    .sized(0.55F, 0.55F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune()
                    .build()
    );

    public static final EntityType<MyriadSwordFormationEntity> MYRIAD_SWORD_FORMATION = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            AbyssalRpgMod.id("myriad_sword_formation"),
            EntityType.Builder.<MyriadSwordFormationEntity>of(MyriadSwordFormationEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .fireImmune()
                    .build()
    );

    private FrostSwordRegistry() {}

    public static void init() {
        FrostSwordNetwork.registerPayloads();
        FrostSwordCultivationManager.registerEvents();
        com.abyssalrpg.cinematic.SkillCutsceneServerManager.init();
    }
}

package com.abyssalrpg.entity.boss.wezaemon;

import com.abyssalrpg.AbyssalRpgMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

/**
 * 100% Self-Contained Registry for **Wezaemon the Tombguard (`abyssalrpg:wezaemon`)**:
 * - Registers Main Boss (`wezaemon`), Mechanical Warhorse (`wezaemon_kirin`), Unified Skill Hazard (`wezaemon_hazard`),
 *   Spawn Egg (`wezaemon_spawn_egg`), Entity Attributes, and Custom S2C Payload.
 * - ZERO natural wilderness spawning (Spawn Egg & `/summon` only, ready for arena/structure integration).
 * - ZERO edits to any existing bosses, mobs, weapons, or structures.
 */
public final class WezaemonRegistry {
    public static final EntityType<WezaemonBossEntity> WEZAEMON = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            AbyssalRpgMod.id("wezaemon"),
            EntityType.Builder.<WezaemonBossEntity>of(WezaemonBossEntity::new, MobCategory.MONSTER)
                    .sized(WezaemonBossEntity.HITBOX_WIDTH, WezaemonBossEntity.HITBOX_HEIGHT)
                    .eyeHeight(WezaemonBossEntity.HITBOX_EYE_HEIGHT)
                    .fireImmune()
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build()
    );

    public static final EntityType<WezaemonKirinEntity> WEZAEMON_KIRIN = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            AbyssalRpgMod.id("wezaemon_kirin"),
            EntityType.Builder.<WezaemonKirinEntity>of(WezaemonKirinEntity::new, MobCategory.MONSTER)
                    .sized(1.45F, 2.35F)
                    .eyeHeight(2.05F)
                    .fireImmune()
                    .clientTrackingRange(18)
                    .updateInterval(1)
                    .build()
    );

    public static final EntityType<WezaemonHazardEntity> WEZAEMON_HAZARD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            AbyssalRpgMod.id("wezaemon_hazard"),
            EntityType.Builder.<WezaemonHazardEntity>of(WezaemonHazardEntity::new, MobCategory.MISC)
                    .sized(1.25F, 1.25F)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build()
    );

    public static final Item WEZAEMON_SPAWN_EGG = Registry.register(
            BuiltInRegistries.ITEM,
            AbyssalRpgMod.id("wezaemon_spawn_egg"),
            new SpawnEggItem(WEZAEMON, 0xEAECEF, 0x9E242B, new Item.Properties().rarity(Rarity.EPIC))
    );

    private WezaemonRegistry() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(WEZAEMON, WezaemonBossEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WEZAEMON_KIRIN, WezaemonKirinEntity.createAttributes());
        WezaemonNetwork.registerPayloads();
        WezaemonCutsceneProtection.init();
    }
}

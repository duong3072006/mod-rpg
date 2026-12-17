package com.abyssalrpg;

import com.abyssalrpg.combat.BlueRoseCombatHandler;
import com.abyssalrpg.combat.BossCombatEnhancer;
import com.abyssalrpg.combat.CerberusArmorHandler;
import com.abyssalrpg.combat.CinderDragonArmorHandler;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.combat.DualBladeCombatHandler;
import com.abyssalrpg.combat.ExcaliburCombatHandler;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.combat.KiritoDualBladesHandler;
import com.abyssalrpg.combat.MuramasaCombatHandler;
import com.abyssalrpg.combat.NightSkyCombatHandler;
import com.abyssalrpg.combat.NightmareArmorHandler;
import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.combat.SpiritHydraArmorHandler;
import com.abyssalrpg.combat.TogetsuCombatHandler;
import com.abyssalrpg.command.AbyssCommands;
import com.abyssalrpg.config.ArmorConfig;
import com.abyssalrpg.config.CerberusConfig;
import com.abyssalrpg.config.CinderDragonConfig;
import com.abyssalrpg.config.JormungandrConfig;
import com.abyssalrpg.config.LeviathanConfig;
import com.abyssalrpg.config.NightmareKnightConfig;
import com.abyssalrpg.config.SpiritHydraConfig;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.entity.mob.SoulfireArrowEntity;
import com.abyssalrpg.entity.mythic.cerberus.CerberusGroupManager;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModBlockEntities;
import com.abyssalrpg.registry.ModBlocks;
import com.abyssalrpg.registry.ModCreativeTab;
import com.abyssalrpg.registry.ModEffects;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.registry.ModStructures;
import com.abyssalrpg.structure.WezaemonArenaManager;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AbyssalRpgMod implements ModInitializer {
    public static final String MOD_ID = "abyssalrpg";
    public static final Logger LOGGER = LoggerFactory.getLogger("AbyssalSpireRPG");

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        LeviathanConfig.load();
        SpiritHydraConfig.load();
        CerberusConfig.load();
        NightmareKnightConfig.load();
        JormungandrConfig.load();
        CinderDragonConfig.load();
        WeaponsConfig.load();
        ArmorConfig.load();
        ModSounds.init();
        ModEffects.init();
        ModBlocks.init();
        ModBlockEntities.init();
        ModEntities.init();
        ModItems.init();
        SoulfireArrowEntity.registerServerEvents();
        FrostSwordRegistry.init();
        ModStructures.init();
        ModCreativeTab.init();

        ModNetworking.registerPayloads();

        CommandRegistrationCallback.EVENT
                .register((dispatcher, registryAccess, environment) -> AbyssCommands.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(CerberusGroupManager::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(DualBladeCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(TogetsuCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(ExcaliburCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(KatanaCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(SeaWeaponsCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(MuramasaCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(CrimsonPolearmCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(NightSkyCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(BlueRoseCombatHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(KiritoDualBladesHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(NightmareArmorHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(CinderDragonArmorHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(SpiritHydraArmorHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(CerberusArmorHandler::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(BossCombatEnhancer::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(WezaemonArenaManager::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(AbyssCommands::tickActiveAudits);

        ServerLivingEntityEvents.AFTER_DEATH.register(ExcaliburCombatHandler::onEntityKilled);
        ServerLivingEntityEvents.AFTER_DEATH.register(KiritoDualBladesHandler::onEntityKilled);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ExcaliburCombatHandler.onPlayerDisconnect(handler.getPlayer());
            KatanaCombatHandler.onPlayerDisconnect(handler.getPlayer());
            CrimsonPolearmCombatHandler.onPlayerDisconnect(handler.getPlayer());
            NightSkyCombatHandler.onPlayerDisconnect(handler.getPlayer());
            BlueRoseCombatHandler.onPlayerDisconnect(handler.getPlayer());
            KiritoDualBladesHandler.onPlayerDisconnect(handler.getPlayer());
            WezaemonArenaManager.onPlayerDisconnect(handler.getPlayer());
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            NightmareArmorHandler.syncPlayerImmediate(handler.getPlayer());
            CinderDragonArmorHandler.syncPlayerImmediate(handler.getPlayer());
            SpiritHydraArmorHandler.syncPlayerImmediate(handler.getPlayer());
            CerberusArmorHandler.onPlayerJoin(handler.getPlayer());
        });
        ServerPlayConnectionEvents.DISCONNECT
                .register((handler, server) -> CerberusArmorHandler.onPlayerDisconnect(handler.getPlayer()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            NightmareArmorHandler.syncPlayerImmediate(newPlayer);
            CinderDragonArmorHandler.syncPlayerImmediate(newPlayer);
            SpiritHydraArmorHandler.syncPlayerImmediate(newPlayer);
            CerberusArmorHandler.onPlayerRespawn(newPlayer);
            KiritoDualBladesHandler.onPlayerRespawn(newPlayer);
            WezaemonArenaManager.onPlayerRespawn(newPlayer);
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            NightmareArmorHandler.syncPlayerImmediate(player);
            CinderDragonArmorHandler.syncPlayerImmediate(player);
            SpiritHydraArmorHandler.syncPlayerImmediate(player);
            CerberusArmorHandler.syncPlayerImmediate(player);
        });

        LOGGER.info("Abyssal Spire RPG initialized — 8 Colossal Bosses & 8 Boss-Themed Mythic Temples ready!");
    }
}

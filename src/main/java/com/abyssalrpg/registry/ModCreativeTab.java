package com.abyssalrpg.registry;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

public final class ModCreativeTab {
    public static final CreativeModeTab ABYSSAL_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            AbyssalRpgMod.id("abyssal_tab"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.abyssalrpg.main"))
                    .icon(() -> new ItemStack(
                            ModItems.DUAL_KNIFE != null ? ModItems.DUAL_KNIFE : ModItems.CINDER_DRAGON_HEART))
                    .displayItems((params, output) -> {
                        // Signature Two-Handed Weapons (`abyssalrpg:dual_knife`, `abyssalrpg:togetsu`)
                        // & Endgame Nightmare Knight Armor Set
                        if (ModItems.DUAL_KNIFE != null) {
                            output.accept(ModItems.DUAL_KNIFE);
                        }
                        if (ModItems.TOGETSU != null) {
                            output.accept(ModItems.TOGETSU);
                        }
                        if (ModItems.EXCALIBUR != null) {
                            output.accept(ModItems.EXCALIBUR);
                        }
                        if (ModItems.KATANA != null) {
                            output.accept(ModItems.KATANA);
                        }
                        if (ModItems.SEA_TRIDENT != null) {
                            output.accept(ModItems.SEA_TRIDENT);
                        }
                        if (ModItems.MURAMASA != null) {
                            output.accept(ModItems.MURAMASA);
                        }
                        if (ModItems.CRIMSON_POLEARM != null) {
                            output.accept(ModItems.CRIMSON_POLEARM);
                        }
                        // Temporarily hidden from Creative Tab (code kept intact for quick re-enable):
                        // if (ModItems.NIGHT_SKY_BLADE != null) {
                        //     output.accept(ModItems.NIGHT_SKY_BLADE);
                        // }
                        // if (ModItems.BLUE_ROSE_SWORD != null) {
                        //     output.accept(ModItems.BLUE_ROSE_SWORD);
                        // }
                        if (ModItems.MUMEI != null) {
                            output.accept(ModItems.MUMEI);
                        }
                        if (ModItems.ANCIENT_GEM_BOW != null) {
                            output.accept(ModItems.ANCIENT_GEM_BOW);
                        }
                        if (ModItems.TOMBGUARD_INCENSE != null) {
                            output.accept(ModItems.TOMBGUARD_INCENSE);
                        }
                        if (ModItems.WEZAEMON_ARENA_PLACER != null) {
                            output.accept(ModItems.WEZAEMON_ARENA_PLACER);
                        }
                        if (ModItems.KIRIN_CORE != null) {
                            output.accept(ModItems.KIRIN_CORE);
                        }
                        output.accept(FrostSwordRegistry.FROST_SOUL_SWORD);
                        if (ModItems.NIGHTMARE_HELMET != null) {
                            output.accept(ModItems.NIGHTMARE_HELMET);
                            output.accept(ModItems.NIGHTMARE_CHESTPLATE);
                            output.accept(ModItems.NIGHTMARE_LEGGINGS);
                            output.accept(ModItems.NIGHTMARE_BOOTS);
                        }
                        if (ModItems.CINDER_DRAGON_HELMET != null) {
                            output.accept(ModItems.CINDER_DRAGON_HELMET);
                            output.accept(ModItems.CINDER_DRAGON_CHESTPLATE);
                            output.accept(ModItems.CINDER_DRAGON_LEGGINGS);
                            output.accept(ModItems.CINDER_DRAGON_BOOTS);
                        }
                        if (ModItems.SPIRIT_HYDRA_HELMET != null) {
                            output.accept(ModItems.SPIRIT_HYDRA_HELMET);
                            output.accept(ModItems.SPIRIT_HYDRA_CHESTPLATE);
                            output.accept(ModItems.SPIRIT_HYDRA_LEGGINGS);
                            output.accept(ModItems.SPIRIT_HYDRA_BOOTS);
                        }
                        if (ModItems.CERBERUS_HELMET != null) {
                            output.accept(ModItems.CERBERUS_HELMET);
                            output.accept(ModItems.CERBERUS_CHESTPLATE);
                            output.accept(ModItems.CERBERUS_LEGGINGS);
                            output.accept(ModItems.CERBERUS_BOOTS);
                        }
                        params.holders().lookup(Registries.ENCHANTMENT).ifPresent(enchantRegistry -> {
                            for (ResourceKey<Enchantment> key : ModEnchantments.ALL_DUAL_KNIFE_ENCHANTS) {
                                enchantRegistry.get(key).ifPresent(holder -> {
                                    int maxLv = holder.value().getMaxLevel();
                                    for (int lv = 1; lv <= maxLv; lv++) {
                                        output.accept(EnchantedBookItem
                                                .createForEnchantment(new EnchantmentInstance(holder, lv)));
                                    }
                                });
                            }
                        });

                        // Boss Temple Blocks
                        output.accept(ModBlocks.MYTHIC_SUMMON_ALTAR);
                        output.accept(ModBlocks.WEZAEMON_ALTAR);
                        output.accept(ModBlocks.RUNIC_DEEPSLATE);
                        output.accept(ModBlocks.ABYSSAL_BRICK);

                        // Bespoke Model-Matched Boss Drops (7 Bosses x 4 Unique Drops — Excluding Cyclops)
                        output.accept(ModItems.FENRIR_MANE);
                        output.accept(ModItems.FENRIR_FANG);
                        output.accept(ModItems.FENRIR_CLAW);
                        output.accept(ModItems.FENRIR_EYE);

                        output.accept(ModItems.SPIRIT_HYDRA_SCALE);
                        output.accept(ModItems.SPIRIT_HYDRA_FRILL);
                        output.accept(ModItems.SPIRIT_HYDRA_HORN);
                        output.accept(ModItems.SPIRIT_HYDRA_HEART);

                        output.accept(ModItems.JORMUNGANDR_SCALE);
                        output.accept(ModItems.JORMUNGANDR_HOOD_CREST);
                        output.accept(ModItems.JORMUNGANDR_FANG);
                        output.accept(ModItems.JORMUNGANDR_EYE);

                        output.accept(ModItems.LEVIATHAN_SCALE);
                        output.accept(ModItems.LEVIATHAN_FIN);
                        output.accept(ModItems.LEVIATHAN_GILL_CREST);
                        output.accept(ModItems.LEVIATHAN_HEART);

                        output.accept(ModItems.CINDER_DRAGON_SCALE);
                        output.accept(ModItems.CINDER_DRAGON_WING_MEMBRANE);
                        output.accept(ModItems.CINDER_DRAGON_HORN);
                        output.accept(ModItems.CINDER_DRAGON_HEART);

                        output.accept(ModItems.CERBERUS_HIDE);
                        output.accept(ModItems.CERBERUS_SHOULDER_HORN);
                        output.accept(ModItems.CERBERUS_TAIL_EMBER);
                        output.accept(ModItems.CERBERUS_HEART);

                        output.accept(ModItems.NIGHTMARE_ARMOR_SHARD);
                        output.accept(ModItems.NIGHTMARE_CRIMSON_CAPE);
                        output.accept(ModItems.NIGHTMARE_WING_PLUME);
                        output.accept(ModItems.NIGHTMARE_HEART);

                        // All 8 Boss Spawn Eggs
                        output.accept(ModItems.CINDER_DRAGON_SPAWN_EGG);
                        output.accept(ModItems.FENRIR_SPAWN_EGG);
                        output.accept(ModItems.HYDRA_SPAWN_EGG);
                        output.accept(ModItems.JORMUNGANDR_SPAWN_EGG);
                        output.accept(ModItems.LEVIATHAN_SPAWN_EGG);
                        output.accept(ModItems.CERBERUS_SPAWN_EGG);
                        output.accept(ModItems.NIGHTMARE_KNIGHT_SPAWN_EGG);
                        output.accept(ModItems.CYCLOPS_WARDEN_SPAWN_EGG);
                        if (ModItems.WEZAEMON_SPAWN_EGG != null) {
                            output.accept(ModItems.WEZAEMON_SPAWN_EGG);
                        }

                        // Crypt Skeleton Soldier & Soulfire Skeleton Archer + Drops
                        output.accept(ModItems.CRYPT_SKELETON_SOLDIER_SPAWN_EGG);
                        output.accept(ModItems.SOULFIRE_SKELETON_ARCHER_SPAWN_EGG);
                        output.accept(ModItems.RUSTY_SWORD);
                        output.accept(ModItems.SOULFIRE_ARROW);
                    })
                    .build());

    public static void init() {
    }

    private ModCreativeTab() {
    }
}

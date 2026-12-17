package com.abyssalrpg.registry;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.item.AncientGemBowItem;
import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.item.BossMaterialItem;
import com.abyssalrpg.item.CerberusArmorItem;
import com.abyssalrpg.item.CinderDragonArmorItem;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.item.DualBladeItem;
import com.abyssalrpg.item.ExcaliburItem;
import com.abyssalrpg.item.KatanaItem;
import com.abyssalrpg.item.MumeiItem;
import com.abyssalrpg.item.MuramasaItem;
import com.abyssalrpg.item.NightSkyBladeItem;
import com.abyssalrpg.item.NightmareArmorItem;
import com.abyssalrpg.item.SeaTridentItem;
import com.abyssalrpg.item.SoulfireArrowItem;
import com.abyssalrpg.item.SpiritHydraArmorItem;
import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.item.TombguardIncenseItem;
import com.abyssalrpg.item.WezaemonArenaPlacerItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;

public final class ModItems {
        // =====================================================================
        // BESPOKE MODEL-MATCHED BOSS DROPS (28 Unique Items across 7 Bosses — Excluding Cyclops)
        // =====================================================================
        // 1. Fenrir (Fel — Bạch Lang Thần Thú: Bờm Lông, Nanh Sói, Móng Vuốt, Nhãn Châu Lục Bảo)
        public static final Item FENRIR_MANE = register("fenrir_mane",
                        new BossMaterialItem("fenrir_mane", false, ChatFormatting.WHITE));
        public static final Item FENRIR_FANG = register("fenrir_fang",
                        new BossMaterialItem("fenrir_fang", false, ChatFormatting.AQUA));
        public static final Item FENRIR_CLAW = register("fenrir_claw",
                        new BossMaterialItem("fenrir_claw", false, ChatFormatting.AQUA));
        public static final Item FENRIR_EYE = register("fenrir_eye",
                        new BossMaterialItem("fenrir_eye", true, ChatFormatting.GREEN));

        // 2. Spirit Hydra (Tứ Đầu Linh Xà: Vảy Đá Lửa Hồn, Mang Gai Băng, Sừng Cổ, Trái Tim Hồn Xà)
        public static final Item SPIRIT_HYDRA_SCALE = register("spirit_hydra_scale",
                        new BossMaterialItem("spirit_hydra_scale", false, ChatFormatting.DARK_AQUA));
        public static final Item SPIRIT_HYDRA_FRILL = register("spirit_hydra_frill",
                        new BossMaterialItem("spirit_hydra_frill", false, ChatFormatting.AQUA));
        public static final Item SPIRIT_HYDRA_HORN = register("spirit_hydra_horn",
                        new BossMaterialItem("spirit_hydra_horn", false, ChatFormatting.AQUA));
        public static final Item SPIRIT_HYDRA_HEART = register("spirit_hydra_heart",
                        new BossMaterialItem("spirit_hydra_heart", true, ChatFormatting.AQUA));

        // 3. Jörmungandr (Hắc Xà Khổng Lồ không chân: Vảy Bóng Đêm, Bành Mang Cổ Ngữ, Nanh Cổ Độc, Nhãn Xà Đỏ)
        public static final Item JORMUNGANDR_SCALE = register("jormungandr_scale",
                        new BossMaterialItem("jormungandr_scale", false, ChatFormatting.DARK_PURPLE));
        public static final Item JORMUNGANDR_HOOD_CREST = register("jormungandr_hood_crest",
                        new BossMaterialItem("jormungandr_hood_crest", false, ChatFormatting.LIGHT_PURPLE));
        public static final Item JORMUNGANDR_FANG = register("jormungandr_fang",
                        new BossMaterialItem("jormungandr_fang", false, ChatFormatting.LIGHT_PURPLE));
        public static final Item JORMUNGANDR_EYE = register("jormungandr_eye",
                        new BossMaterialItem("jormungandr_eye", true, ChatFormatting.RED));

        // 4. Leviathan (Hải Vương Địa Nhiệt: Vảy Biển Sâu, Vây Lưng Thủy Nhiệt, Mang Điện Quang, Lõi Thủy Triều)
        public static final Item LEVIATHAN_SCALE = register("leviathan_scale",
                        new BossMaterialItem("leviathan_scale", false, ChatFormatting.DARK_AQUA));
        public static final Item LEVIATHAN_FIN = register("leviathan_fin",
                        new BossMaterialItem("leviathan_fin", false, ChatFormatting.GOLD));
        public static final Item LEVIATHAN_GILL_CREST = register("leviathan_gill_crest",
                        new BossMaterialItem("leviathan_gill_crest", false, ChatFormatting.AQUA));
        public static final Item LEVIATHAN_HEART = register("leviathan_heart",
                        new BossMaterialItem("leviathan_heart", true, ChatFormatting.AQUA));

        // 5. Cinder Dragon (Hỏa Long Bazan: Vảy Bazan Nứt Lửa, Màng Cánh Huyết Hỏa, Hắc Giác, Trái Tim Hỏa Long)
        public static final Item CINDER_DRAGON_SCALE = register("cinder_dragon_scale",
                        new BossMaterialItem("cinder_dragon_scale", false, ChatFormatting.GOLD));
        public static final Item CINDER_DRAGON_WING_MEMBRANE = register("cinder_dragon_wing_membrane",
                        new BossMaterialItem("cinder_dragon_wing_membrane", false, ChatFormatting.RED));
        public static final Item CINDER_DRAGON_HORN = register("cinder_dragon_horn",
                        new BossMaterialItem("cinder_dragon_horn", false, ChatFormatting.GOLD));
        public static final Item CINDER_DRAGON_HEART = register("cinder_dragon_heart",
                        new BossMaterialItem("cinder_dragon_heart", true, ChatFormatting.GOLD));

        // 6. Cerberus (Tam Đầu Khuyển: Da Nứt Mạch Lửa/Tím, Sừng Vai Vòng Sắt, Hỏa Đuôi Địa Ngục, Tim Tam Lõi)
        public static final Item CERBERUS_HIDE = register("cerberus_hide",
                        new BossMaterialItem("cerberus_hide", false, ChatFormatting.DARK_RED));
        public static final Item CERBERUS_SHOULDER_HORN = register("cerberus_shoulder_horn",
                        new BossMaterialItem("cerberus_shoulder_horn", false, ChatFormatting.RED));
        public static final Item CERBERUS_TAIL_EMBER = register("cerberus_tail_ember",
                        new BossMaterialItem("cerberus_tail_ember", false, ChatFormatting.GOLD));
        public static final Item CERBERUS_HEART = register("cerberus_heart",
                        new BossMaterialItem("cerberus_heart", true, ChatFormatting.RED));

        // 7. Nightmare Knight (Hắc Kỵ Sĩ Giáp Cổ: Mảnh Giáp Gothic, Tàn Choàng Đỏ, Cánh Huyết Dực, Huyết Tâm Lồng Sắt)
        public static final Item NIGHTMARE_ARMOR_SHARD = register("nightmare_armor_shard",
                        new BossMaterialItem("nightmare_armor_shard", false, ChatFormatting.RED));
        public static final Item NIGHTMARE_CRIMSON_CAPE = register("nightmare_crimson_cape",
                        new BossMaterialItem("nightmare_crimson_cape", false, ChatFormatting.DARK_RED));
        public static final Item NIGHTMARE_WING_PLUME = register("nightmare_wing_plume",
                        new BossMaterialItem("nightmare_wing_plume", false, ChatFormatting.RED));
        public static final Item NIGHTMARE_HEART = register("nightmare_heart",
                        new BossMaterialItem("nightmare_heart", true, ChatFormatting.DARK_RED));

        // Endgame 4-Piece Nightmare Knight 3D Armor Set (GeckoLib GeoArmorRenderer)
        public static Item NIGHTMARE_HELMET;
        public static Item NIGHTMARE_CHESTPLATE;
        public static Item NIGHTMARE_LEGGINGS;
        public static Item NIGHTMARE_BOOTS;

        // Endgame 4-Piece Cinder Dragon 3D Armor Set (GeckoLib GeoArmorRenderer +
        // AutoGlowingGeoLayer)
        public static Item CINDER_DRAGON_HELMET;
        public static Item CINDER_DRAGON_CHESTPLATE;
        public static Item CINDER_DRAGON_LEGGINGS;
        public static Item CINDER_DRAGON_BOOTS;

        // Endgame 4-Piece Spirit Hydra 3D Armor Set (GeckoLib GeoArmorRenderer +
        // AutoGlowingGeoLayer)
        public static Item SPIRIT_HYDRA_HELMET;
        public static Item SPIRIT_HYDRA_CHESTPLATE;
        public static Item SPIRIT_HYDRA_LEGGINGS;
        public static Item SPIRIT_HYDRA_BOOTS;

        // Endgame 4-Piece Cerberus Netherite 3D Armor Set (GeckoLib GeoArmorRenderer +
        // Emissive Layer)
        public static Item CERBERUS_HELMET;
        public static Item CERBERUS_CHESTPLATE;
        public static Item CERBERUS_LEGGINGS;
        public static Item CERBERUS_BOOTS;

        // Signature Weapons (`dual_knife`, `togetsu`, `excalibur`, `katana`,
        // `sea_trident`, `muramasa`, `crimson_polearm`, & `night_sky_blade`)
        public static Item DUAL_KNIFE;
        public static Item TOGETSU;
        public static Item EXCALIBUR;
        public static Item KATANA;
        public static Item SEA_TRIDENT;
        public static Item MURAMASA;
        public static Item CRIMSON_POLEARM;
        public static Item NIGHT_SKY_BLADE;
        public static Item BLUE_ROSE_SWORD;
        public static Item MUMEI;
        public static Item ANCIENT_GEM_BOW;
        public static Item KIRIN_CORE;
        public static Item TOMBGUARD_INCENSE;
        public static Item WEZAEMON_ARENA_PLACER;

        // Boss Spawn Eggs (9 Colossal & Mid-Tier GeckoLib Bosses)
        public static Item CINDER_DRAGON_SPAWN_EGG;
        public static Item FENRIR_SPAWN_EGG;
        public static Item HYDRA_SPAWN_EGG;
        public static Item JORMUNGANDR_SPAWN_EGG;
        public static Item LEVIATHAN_SPAWN_EGG;
        public static Item CERBERUS_SPAWN_EGG;
        public static Item NIGHTMARE_KNIGHT_SPAWN_EGG;
        public static Item CYCLOPS_WARDEN_SPAWN_EGG;
        public static Item WEZAEMON_SPAWN_EGG;

        // Regular Undead Mobs (`crypt_skeleton_soldier` & `soulfire_skeleton_archer`) & Drops
        public static Item CRYPT_SKELETON_SOLDIER_SPAWN_EGG;
        public static Item SOULFIRE_SKELETON_ARCHER_SPAWN_EGG;
        public static Item RUSTY_SWORD;
        public static Item SOULFIRE_ARROW;

        private static <T extends Item> T register(String name, T item) {
                return Registry.register(BuiltInRegistries.ITEM, AbyssalRpgMod.id(name), item);
        }

        public static void init() {
                ModArmorMaterials.init();
                NIGHTMARE_HELMET = register("nightmare_helmet", new NightmareArmorItem(ArmorItem.Type.HELMET));
                NIGHTMARE_CHESTPLATE = register("nightmare_chestplate",
                                new NightmareArmorItem(ArmorItem.Type.CHESTPLATE));
                NIGHTMARE_LEGGINGS = register("nightmare_leggings", new NightmareArmorItem(ArmorItem.Type.LEGGINGS));
                NIGHTMARE_BOOTS = register("nightmare_boots", new NightmareArmorItem(ArmorItem.Type.BOOTS));

                CINDER_DRAGON_HELMET = register("cinder_dragon_helmet",
                                new CinderDragonArmorItem(ArmorItem.Type.HELMET));
                CINDER_DRAGON_CHESTPLATE = register("cinder_dragon_chestplate",
                                new CinderDragonArmorItem(ArmorItem.Type.CHESTPLATE));
                CINDER_DRAGON_LEGGINGS = register("cinder_dragon_leggings",
                                new CinderDragonArmorItem(ArmorItem.Type.LEGGINGS));
                CINDER_DRAGON_BOOTS = register("cinder_dragon_boots", new CinderDragonArmorItem(ArmorItem.Type.BOOTS));

                SPIRIT_HYDRA_HELMET = register("spirit_hydra_helmet", new SpiritHydraArmorItem(ArmorItem.Type.HELMET));
                SPIRIT_HYDRA_CHESTPLATE = register("spirit_hydra_chestplate",
                                new SpiritHydraArmorItem(ArmorItem.Type.CHESTPLATE));
                SPIRIT_HYDRA_LEGGINGS = register("spirit_hydra_leggings",
                                new SpiritHydraArmorItem(ArmorItem.Type.LEGGINGS));
                SPIRIT_HYDRA_BOOTS = register("spirit_hydra_boots", new SpiritHydraArmorItem(ArmorItem.Type.BOOTS));

                CERBERUS_HELMET = register("cerberus_helmet", new CerberusArmorItem(ArmorItem.Type.HELMET));
                CERBERUS_CHESTPLATE = register("cerberus_chestplate", new CerberusArmorItem(ArmorItem.Type.CHESTPLATE));
                CERBERUS_LEGGINGS = register("cerberus_leggings", new CerberusArmorItem(ArmorItem.Type.LEGGINGS));
                CERBERUS_BOOTS = register("cerberus_boots", new CerberusArmorItem(ArmorItem.Type.BOOTS));

                DUAL_KNIFE = register("dual_knife", new DualBladeItem());
                TOGETSU = register("togetsu", new TogetsuItem());
                EXCALIBUR = register("excalibur", new ExcaliburItem());
                KATANA = register("katana", new KatanaItem());
                SEA_TRIDENT = register("sea_trident", new SeaTridentItem());
                MURAMASA = register("muramasa", new MuramasaItem());
                CRIMSON_POLEARM = register("crimson_polearm", new CrimsonPolearmItem());
                NIGHT_SKY_BLADE = register("night_sky_blade", new NightSkyBladeItem());
                BLUE_ROSE_SWORD = register("blue_rose_sword", new BlueRoseSwordItem());
                MUMEI = register("mumei", new MumeiItem());
                ANCIENT_GEM_BOW = register("ancient_gem_bow", new AncientGemBowItem());
                KIRIN_CORE = register("kirin_core",
                                new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
                TOMBGUARD_INCENSE = register("tombguard_incense", new TombguardIncenseItem());
                WEZAEMON_ARENA_PLACER = register("wezaemon_arena_placer", new WezaemonArenaPlacerItem());

                CINDER_DRAGON_SPAWN_EGG = register("cinder_dragon_spawn_egg",
                                new SpawnEggItem(ModEntities.CINDER_DRAGON, 0x3D3530, 0xD43818, new Item.Properties()));
                FENRIR_SPAWN_EGG = register("fenrir_spawn_egg",
                                new SpawnEggItem(ModEntities.FENRIR_BOSS, 0xE6F5FF, 0x4E9CE8, new Item.Properties()));
                HYDRA_SPAWN_EGG = register("hydra_spawn_egg",
                                new SpawnEggItem(ModEntities.HYDRA_BOSS, 0x142622, 0xD4FF7A, new Item.Properties()));
                JORMUNGANDR_SPAWN_EGG = register("jormungandr_spawn_egg",
                                new SpawnEggItem(ModEntities.JORMUNGANDR_BOSS, 0x17171C, 0x8A74D9,
                                                new Item.Properties()));
                LEVIATHAN_SPAWN_EGG = register("leviathan_spawn_egg",
                                new SpawnEggItem(ModEntities.LEVIATHAN_BOSS, 0x0E2233, 0x1AE8FF,
                                                new Item.Properties()));
                CERBERUS_SPAWN_EGG = register("cerberus_spawn_egg",
                                new SpawnEggItem(ModEntities.CERBERUS, 0x1B0C0E, 0xFF3A14, new Item.Properties()));
                NIGHTMARE_KNIGHT_SPAWN_EGG = register("nightmare_knight_spawn_egg",
                                new SpawnEggItem(ModEntities.NIGHTMARE_KNIGHT, 0x14080C, 0xD91628,
                                                new Item.Properties()));
                CYCLOPS_WARDEN_SPAWN_EGG = register("cyclops_warden_spawn_egg",
                                new SpawnEggItem(ModEntities.CYCLOPS_WARDEN, 0x8F4E32, 0xD81B22,
                                                new Item.Properties()));
                WEZAEMON_SPAWN_EGG = register("wezaemon_spawn_egg",
                                new SpawnEggItem(ModEntities.WEZAEMON_BOSS, 0xEAEFF5, 0x3EF5FF,
                                                new Item.Properties()));

                CRYPT_SKELETON_SOLDIER_SPAWN_EGG = register("crypt_skeleton_soldier_spawn_egg",
                                new SpawnEggItem(ModEntities.CRYPT_SKELETON_SOLDIER, 0xB8A98E, 0x55FFDD,
                                                new Item.Properties()));
                SOULFIRE_SKELETON_ARCHER_SPAWN_EGG = register("soulfire_skeleton_archer_spawn_egg",
                                new SpawnEggItem(ModEntities.SOULFIRE_SKELETON_ARCHER, 0x262C37, 0x00F0FF,
                                                new Item.Properties()));
                RUSTY_SWORD = register("rusty_sword",
                                new SwordItem(
                                                Tiers.STONE,
                                                new Item.Properties()
                                                                .durability(110)
                                                                .attributes(SwordItem.createAttributes(Tiers.STONE, 3, -2.4f))
                                ) {
                                        @Override
                                        public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
                                                return repairCandidate.is(Items.IRON_NUGGET) || repairCandidate.is(Items.IRON_INGOT);
                                        }
                                });
                SOULFIRE_ARROW = register("soulfire_arrow", new SoulfireArrowItem(new Item.Properties()));
        }

        private ModItems() {
        }
}

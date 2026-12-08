package com.abyssalrpg.client.cinematic;

import com.abyssalrpg.AbyssalRpgMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Lightweight standalone client configuration (`config/abyssalrpg_cutscenes.json`) for the
 * Cinematic Skill Cutscene Engine. Allows toggling skill cutscenes on/off at any time without
 * modifying any other config files.
 */
public final class SkillCutsceneConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("abyssalrpg_cutscenes.json");

    private static SkillCutsceneConfig INSTANCE = new SkillCutsceneConfig();

    /** Master toggle for cinematic ultimate skill cutscenes (default: true). */
    public boolean enableSkillCutscenes = true;

    /** Master toggle for cinematic Boss ultimate cutscenes such as Wezaemon Tensei (default: true). */
    public boolean enableBossCutscenes = true;

    public static SkillCutsceneConfig get() {
        return INSTANCE;
    }

    public static boolean isEnabled() {
        return INSTANCE.enableSkillCutscenes;
    }

    public static boolean isBossCutscenesEnabled() {
        return INSTANCE.enableBossCutscenes;
    }

    public static boolean toggle() {
        INSTANCE.enableSkillCutscenes = !INSTANCE.enableSkillCutscenes;
        save();
        return INSTANCE.enableSkillCutscenes;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                SkillCutsceneConfig loaded = GSON.fromJson(reader, SkillCutsceneConfig.class);
                if (loaded != null) {
                    INSTANCE = loaded;
                    return;
                }
            } catch (Exception e) {
                AbyssalRpgMod.LOGGER.warn("Could not load SkillCutsceneConfig, using defaults: {}", e.getMessage());
            }
        }
        INSTANCE = new SkillCutsceneConfig();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(INSTANCE, writer);
            }
        } catch (IOException e) {
            AbyssalRpgMod.LOGGER.warn("Could not save SkillCutsceneConfig: {}", e.getMessage());
        }
    }
}

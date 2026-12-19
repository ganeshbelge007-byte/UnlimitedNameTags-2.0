package com.kingdom.nametags.managers;

import com.kingdom.nametags.utils.DebugLogger;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads, defaults, caches, and safely reloads all 11 YAML configuration files.
 */
public final class ConfigManager {

    public static final List<String> CONFIG_FILES = List.of(
            "config.yml",
            "messages.yml",
            "gui.yml",
            "permissions.yml",
            "sounds.yml",
            "effects.yml",
            "database.yml",
            "integrations.yml",
            "nametags.yml",
            "animations.yml",
            "displays.yml"
    );

    private final JavaPlugin plugin;
    private final DebugLogger logger;
    private final Map<String, FileConfiguration> configs = new LinkedHashMap<>();

    public ConfigManager(JavaPlugin plugin, DebugLogger logger) {
        this.plugin = plugin;
        this.logger = logger;
    }

    public void loadAll() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            logger.warn("Could not create plugin data directory: " + plugin.getDataFolder().getAbsolutePath());
        }
        configs.clear();
        for (String name : CONFIG_FILES) {
            File file = new File(plugin.getDataFolder(), name);
            if (!file.exists()) {
                plugin.saveResource(name, false);
            }
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            try (InputStream stream = plugin.getResource(name)) {
                if (stream != null) {
                    YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                            new InputStreamReader(stream, StandardCharsets.UTF_8)
                    );
                    yaml.setDefaults(defaults);
                }
            } catch (IOException ex) {
                logger.error("Failed reading default resource " + name, ex);
            }
            configs.put(name, yaml);
        }
        logger.setEnabled(getConfig().getBoolean("general.debug", false));
    }

    public FileConfiguration get(String fileName) {
        FileConfiguration cfg = configs.get(fileName);
        if (cfg == null) {
            throw new IllegalStateException("Configuration file not loaded: " + fileName);
        }
        return cfg;
    }

    public FileConfiguration getConfig() {
        return get("config.yml");
    }

    public FileConfiguration getMessages() {
        return get("messages.yml");
    }

    public FileConfiguration getGui() {
        return get("gui.yml");
    }

    public FileConfiguration getPermissions() {
        return get("permissions.yml");
    }

    public FileConfiguration getSounds() {
        return get("sounds.yml");
    }

    public FileConfiguration getEffects() {
        return get("effects.yml");
    }

    public FileConfiguration getDatabase() {
        return get("database.yml");
    }

    public FileConfiguration getIntegrations() {
        return get("integrations.yml");
    }

    public FileConfiguration getNametags() {
        return get("nametags.yml");
    }

    public FileConfiguration getAnimations() {
        return get("animations.yml");
    }

    public FileConfiguration getDisplays() {
        return get("displays.yml");
    }

    public String getPermission(String path, String fallback) {
        String value = getPermissions().getString(path, fallback);
        return (value == null || value.isBlank()) ? fallback : value;
    }

    public Map<String, FileConfiguration> getAll() {
        return Collections.unmodifiableMap(configs);
    }

    public void save(String fileName) {
        FileConfiguration cfg = configs.get(fileName);
        if (cfg == null) {
            return;
        }
        try {
            cfg.save(new File(plugin.getDataFolder(), fileName));
        } catch (IOException ex) {
            logger.error("Failed saving configuration file " + fileName, ex);
        }
    }
}

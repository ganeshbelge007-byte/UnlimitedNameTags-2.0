package com.kingdom.nametags.managers;

import com.kingdom.nametags.utils.DebugLogger;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Plays configurable Bukkit/Paper sounds from sounds.yml using Registry lookup.
 */
public final class SoundManager {

    private final ConfigManager configManager;
    private final DebugLogger logger;

    public SoundManager(ConfigManager configManager, DebugLogger logger) {
        this.configManager = configManager;
        this.logger = logger;
    }

    public void play(Player player, String key) {
        if (player == null || key == null || key.isBlank()) {
            return;
        }
        FileConfiguration config = configManager.getSounds();
        if (!config.getBoolean("enabled", true)) {
            return;
        }
        String base = "sounds." + key;
        if (!config.getBoolean(base + ".enabled", true)) {
            return;
        }
        String soundName = config.getString(base + ".sound", "");
        if (soundName == null || soundName.isBlank()) {
            return;
        }
        float volume = (float) config.getDouble(base + ".volume", 0.7);
        float pitch = (float) config.getDouble(base + ".pitch", 1.0);
        Sound sound = resolveSound(soundName);
        if (sound != null) {
            player.playSound(player.getLocation(), sound, volume, pitch);
        } else {
            logger.debug("Unknown sound key in sounds.yml: " + soundName);
        }
    }

    private Sound resolveSound(String raw) {
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        NamespacedKey key = normalized.contains(":")
                ? NamespacedKey.fromString(normalized)
                : NamespacedKey.minecraft(normalized.replace('_', '.'));
        if (key != null) {
            Sound fromRegistry = Registry.SOUNDS.get(key);
            if (fromRegistry != null) {
                return fromRegistry;
            }
        }
        try {
            return Registry.SOUNDS.get(NamespacedKey.minecraft(normalized));
        } catch (Exception ignored) {
            return null;
        }
    }
}

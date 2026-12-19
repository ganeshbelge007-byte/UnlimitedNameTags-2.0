package com.kingdom.nametags.managers;

import com.kingdom.nametags.utils.DebugLogger;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

/**
 * Spawns configurable particle effects from effects.yml.
 */
public final class EffectManager {

    private final ConfigManager configManager;
    private final DebugLogger logger;

    public EffectManager(ConfigManager configManager, DebugLogger logger) {
        this.configManager = configManager;
        this.logger = logger;
    }

    public void play(Player player, String key) {
        if (player == null || key == null || key.isBlank()) {
            return;
        }
        FileConfiguration config = configManager.getEffects();
        if (!config.getBoolean("enabled", true)) {
            return;
        }
        String base = "effects." + key;
        if (!config.getBoolean(base + ".enabled", true)) {
            return;
        }
        String particleName = config.getString(base + ".particle", "");
        if (particleName == null || particleName.isBlank()) {
            return;
        }
        try {
            Particle particle = Particle.valueOf(particleName.trim().toUpperCase());
            int count = config.getInt(base + ".count", 10);
            double ox = config.getDouble(base + ".offset-x", 0.4);
            double oy = config.getDouble(base + ".offset-y", 0.5);
            double oz = config.getDouble(base + ".offset-z", 0.4);
            double speed = config.getDouble(base + ".speed", 0.05);
            double yAdd = config.getDouble(base + ".y-addition", 1.0);
            Location loc = player.getLocation().add(0.0, yAdd, 0.0);
            player.getWorld().spawnParticle(particle, loc, count, ox, oy, oz, speed);
        } catch (IllegalArgumentException ex) {
            logger.debug("Unknown particle in effects.yml: " + particleName);
        }
    }
}

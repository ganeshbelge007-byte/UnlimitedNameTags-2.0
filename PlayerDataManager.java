package com.kingdom.nametags.managers;

import com.kingdom.nametags.utils.DatabaseStorage;
import com.kingdom.nametags.utils.DebugLogger;
import com.kingdom.nametags.utils.PlayerSettings;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Caches and asynchronously persists player nametag settings and unlocks.
 */
public final class PlayerDataManager {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final DatabaseStorage storage;
    private final DebugLogger logger;
    private final Map<UUID, PlayerSettings> cache = new ConcurrentHashMap<>();

    public PlayerDataManager(JavaPlugin plugin, ConfigManager configManager, DebugLogger logger) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.logger = logger;
        this.storage = new DatabaseStorage(plugin, logger);
    }

    public void initialize() {
        this.storage.initialize(configManager.getDatabase());
    }

    public PlayerSettings get(UUID uuid) {
        return cache.computeIfAbsent(uuid, storage::load);
    }

    public PlayerSettings getIfCached(UUID uuid) {
        return cache.get(uuid);
    }

    public void loadAsync(UUID uuid, Consumer<PlayerSettings> callback) {
        if (!configManager.getConfig().getBoolean("performance.async-storage", true)) {
            PlayerSettings settings = storage.load(uuid);
            cache.put(uuid, settings);
            callback.accept(settings);
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            PlayerSettings settings = storage.load(uuid);
            cache.put(uuid, settings);
            Bukkit.getScheduler().runTask(plugin, () -> callback.accept(settings));
        });
    }

    public void saveAsync(PlayerSettings settings) {
        if (settings == null) {
            return;
        }
        if (!configManager.getConfig().getBoolean("performance.async-storage", true)) {
            storage.save(settings);
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> storage.save(settings));
    }

    public void saveAllDirty() {
        for (PlayerSettings settings : cache.values()) {
            if (settings.isDirty()) {
                storage.save(settings);
            }
        }
    }

    public void saveAllDirtyAsync() {
        if (!configManager.getConfig().getBoolean("performance.async-storage", true)) {
            saveAllDirty();
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, this::saveAllDirty);
    }

    public void unload(UUID uuid) {
        PlayerSettings removed = cache.remove(uuid);
        if (removed != null && removed.isDirty()) {
            saveAsync(removed);
        }
    }

    public void shutdown() {
        try {
            saveAllDirty();
        } catch (Exception ex) {
            logger.error("Error flushing player data during shutdown", ex);
        } finally {
            cache.clear();
            storage.close();
        }
    }

    public String getBackendName() {
        return storage.getBackendType().name();
    }
}

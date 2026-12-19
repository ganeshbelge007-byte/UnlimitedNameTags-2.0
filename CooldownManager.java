package com.kingdom.nametags.managers;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player, per-command cooldown tracker driven by config.yml commands.cooldowns.
 */
public final class CooldownManager {

    private final ConfigManager configManager;
    private final Map<String, Map<UUID, Long>> cooldowns = new ConcurrentHashMap<>();

    public CooldownManager(ConfigManager configManager) {
        this.configManager = configManager;
    }

    /**
     * Returns remaining seconds (>0) if the player is on cooldown, otherwise 0 and records usage.
     */
    public long checkAndTrigger(Player player, String commandKey) {
        String bypassPerm = configManager.getPermission("base.bypass-cooldown", "kingdomnametags.bypass.cooldown");
        if (player.hasPermission(bypassPerm)) {
            return 0L;
        }
        int seconds = configManager.getConfig().getInt("commands.cooldowns." + commandKey, 0);
        if (seconds <= 0) {
            return 0L;
        }
        Map<UUID, Long> perPlayer = cooldowns.computeIfAbsent(commandKey, k -> new ConcurrentHashMap<>());
        long now = System.currentTimeMillis();
        Long expiresAt = perPlayer.get(player.getUniqueId());
        if (expiresAt != null && expiresAt > now) {
            return Math.max(1L, (long) Math.ceil((expiresAt - now) / 1000.0));
        }
        perPlayer.put(player.getUniqueId(), now + (seconds * 1000L));
        return 0L;
    }

    public void cleanup(UUID uuid) {
        for (Map<UUID, Long> map : cooldowns.values()) {
            map.remove(uuid);
        }
    }

    public void clearAll() {
        cooldowns.clear();
    }
}

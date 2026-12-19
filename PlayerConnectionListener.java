package com.kingdom.nametags.listeners;

import com.kingdom.nametags.KingdomNameTags;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

/**
 * Handles player join, disconnect cleanup, respawn refresh, and sneak visibility.
 */
public final class PlayerConnectionListener implements Listener {

    private final KingdomNameTags plugin;

    public PlayerConnectionListener(KingdomNameTags plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getPlayerDataManager().loadAsync(player.getUniqueId(), settings -> {
            if (!player.isOnline()) {
                return;
            }
            if (plugin.getConfigManager().getConfig().getBoolean("nametags.auto-update", true)) {
                plugin.getNametagManager().updatePlayer(player);
                for (Player other : Bukkit.getOnlinePlayers()) {
                    if (!other.equals(player)) {
                        plugin.getNametagManager().refreshViewerVisibility(other);
                    }
                }
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getNametagManager().removePlayerArtifacts(player);
        plugin.getCooldownManager().cleanup(player.getUniqueId());
        plugin.getPlayerDataManager().unload(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.getNametagManager().updatePlayer(player);
            }
        }, 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!plugin.getConfigManager().getConfig().getBoolean("nametags.hide-while-sneaking", true)) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.getNametagManager().updatePlayer(player);
            }
        });
    }
}

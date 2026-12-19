package com.kingdom.nametags.listeners;

import com.kingdom.nametags.KingdomNameTags;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Refreshes health, kills, and deaths below-name lines immediately when combat stats change.
 */
public final class PlayerCombatListener implements Listener {

    private final KingdomNameTags plugin;

    public PlayerCombatListener(KingdomNameTags plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            scheduleRefresh(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player) {
            scheduleRefresh(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        plugin.getNametagManager().removePlayerArtifacts(victim);
        Player killer = victim.getKiller();
        if (killer != null) {
            scheduleRefresh(killer);
        }
    }

    private void scheduleRefresh(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.getNametagManager().updatePlayer(player);
            }
        });
    }
}

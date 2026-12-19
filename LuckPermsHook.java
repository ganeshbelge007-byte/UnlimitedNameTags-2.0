package com.kingdom.nametags.integrations;

import com.kingdom.nametags.KingdomNameTags;
import com.kingdom.nametags.utils.DebugLogger;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Optional LuckPerms hook for primary group detection, prefix/suffix fallback, and live refresh events.
 */
public final class LuckPermsHook {

    private final KingdomNameTags plugin;
    private final DebugLogger logger;
    private LuckPerms luckPerms;
    private EventSubscription<UserDataRecalculateEvent> subscription;

    public LuckPermsHook(KingdomNameTags plugin, DebugLogger logger) {
        this.plugin = plugin;
        this.logger = logger;
    }

    public boolean hook(boolean listenToEvents) {
        unhook();
        if (!Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            return false;
        }
        try {
            this.luckPerms = LuckPermsProvider.get();
            if (listenToEvents) {
                this.subscription = luckPerms.getEventBus().subscribe(
                        plugin,
                        UserDataRecalculateEvent.class,
                        event -> {
                            Player player = Bukkit.getPlayer(event.getUser().getUniqueId());
                            if (player != null && player.isOnline()) {
                                Bukkit.getScheduler().runTask(plugin, () -> plugin.getNametagManager().updatePlayer(player));
                            }
                        }
                );
            }
            logger.info("Hooked into LuckPerms.");
            return true;
        } catch (Exception ex) {
            logger.warn("LuckPerms detected but could not be hooked: " + ex.getMessage());
            this.luckPerms = null;
            return false;
        }
    }

    public boolean isHooked() {
        return luckPerms != null;
    }

    public String getPrimaryGroup(Player player) {
        if (luckPerms == null || player == null) {
            return "";
        }
        User user = luckPerms.getPlayerAdapter(Player.class).getUser(player);
        return user.getPrimaryGroup();
    }

    public String getPrefix(Player player) {
        if (luckPerms == null || player == null) {
            return "";
        }
        CachedMetaData meta = luckPerms.getPlayerAdapter(Player.class).getMetaData(player);
        return meta.getPrefix() == null ? "" : meta.getPrefix();
    }

    public String getSuffix(Player player) {
        if (luckPerms == null || player == null) {
            return "";
        }
        CachedMetaData meta = luckPerms.getPlayerAdapter(Player.class).getMetaData(player);
        return meta.getSuffix() == null ? "" : meta.getSuffix();
    }

    public void unhook() {
        if (subscription != null) {
            try {
                subscription.close();
            } catch (Exception ignored) {
                // Safe teardown during reload/shutdown.
            }
            subscription = null;
        }
        luckPerms = null;
    }
}

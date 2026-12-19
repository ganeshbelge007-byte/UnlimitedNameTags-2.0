package com.kingdom.nametags.integrations;

import com.kingdom.nametags.KingdomNameTags;
import com.kingdom.nametags.nametags.NametagDefinition;
import com.kingdom.nametags.utils.DebugLogger;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Optional PlaceholderAPI integration plus built-in %kingdomnametags_*% expansion.
 */
public final class PlaceholderAPIHook {

    private final KingdomNameTags plugin;
    private final DebugLogger logger;
    private boolean hooked = false;
    private KingdomExpansion expansion;

    public PlaceholderAPIHook(KingdomNameTags plugin, DebugLogger logger) {
        this.plugin = plugin;
        this.logger = logger;
    }

    public boolean hook(boolean registerExpansion) {
        unhook();
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return false;
        }
        this.hooked = true;
        if (registerExpansion) {
            this.expansion = new KingdomExpansion(plugin);
            this.expansion.register();
        }
        logger.info("Hooked into PlaceholderAPI.");
        return true;
    }

    public boolean isHooked() {
        return hooked;
    }

    public String apply(Player player, String text) {
        if (!hooked || player == null || text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        try {
            return PlaceholderAPI.setPlaceholders(player, text);
        } catch (Exception ex) {
            return text;
        }
    }

    public void unhook() {
        if (expansion != null) {
            try {
                expansion.unregister();
            } catch (Exception ignored) {
                // Safe teardown during reload/shutdown.
            }
            expansion = null;
        }
        hooked = false;
    }

    private static final class KingdomExpansion extends PlaceholderExpansion {
        private final KingdomNameTags plugin;

        private KingdomExpansion(KingdomNameTags plugin) {
            this.plugin = plugin;
        }

        @Override
        public @NotNull String getIdentifier() {
            return "kingdomnametags";
        }

        @Override
        public @NotNull String getAuthor() {
            return "KingdomDev";
        }

        @Override
        public @NotNull String getVersion() {
            return plugin.getPluginMeta().getVersion();
        }

        @Override
        public boolean persist() {
            return true;
        }

        @Override
        public @Nullable String onRequest(OfflinePlayer offlinePlayer, @NotNull String params) {
            if (offlinePlayer == null || !offlinePlayer.isOnline()) {
                return "";
            }
            Player player = offlinePlayer.getPlayer();
            if (player == null) {
                return "";
            }
            NametagDefinition active = plugin.getNametagManager().resolveActiveNametag(player);
            return switch (params.toLowerCase()) {
                case "id", "tag" -> active == null ? "" : active.id();
                case "prefix" -> active == null ? "" : plugin.getNametagManager().renderPrefixRaw(player, active);
                case "suffix" -> active == null ? "" : plugin.getNametagManager().renderSuffixRaw(player, active);
                case "display" -> active == null ? "" : active.displayName();
                case "priority" -> active == null ? "0" : String.valueOf(active.priority());
                case "visible" -> String.valueOf(plugin.getPlayerDataManager().get(player.getUniqueId()).isOwnVisible());
                default -> null;
            };
        }
    }
}

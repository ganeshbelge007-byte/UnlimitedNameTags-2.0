package com.kingdom.nametags.integrations;

import com.kingdom.nametags.KingdomNameTags;
import com.kingdom.nametags.managers.ConfigManager;
import com.kingdom.nametags.utils.DebugLogger;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

/**
 * Coordinates all optional soft-dependencies (LuckPerms, PlaceholderAPI, Vault).
 */
public final class IntegrationManager {

    private final ConfigManager configManager;
    private final LuckPermsHook luckPermsHook;
    private final PlaceholderAPIHook placeholderAPIHook;
    private final VaultHook vaultHook;

    public IntegrationManager(KingdomNameTags plugin, ConfigManager configManager, DebugLogger logger) {
        this.configManager = configManager;
        this.luckPermsHook = new LuckPermsHook(plugin, logger);
        this.placeholderAPIHook = new PlaceholderAPIHook(plugin, logger);
        this.vaultHook = new VaultHook(logger);
    }

    public void initialize() {
        FileConfiguration cfg = configManager.getIntegrations();
        if (cfg.getBoolean("luckperms.enabled", true)) {
            luckPermsHook.hook(cfg.getBoolean("luckperms.listen-to-events", true));
        } else {
            luckPermsHook.unhook();
        }
        if (cfg.getBoolean("placeholderapi.enabled", true)) {
            placeholderAPIHook.hook(cfg.getBoolean("placeholderapi.register-expansion", true));
        } else {
            placeholderAPIHook.unhook();
        }
        if (cfg.getBoolean("vault.enabled", true)) {
            vaultHook.hook();
        } else {
            vaultHook.unhook();
        }
    }

    public void shutdown() {
        luckPermsHook.unhook();
        placeholderAPIHook.unhook();
        vaultHook.unhook();
    }

    public String parsePlaceholders(Player player, String text, String context) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        boolean allowed = switch (context) {
            case "nametag" -> configManager.getIntegrations().getBoolean("placeholderapi.parse-in-nametags", true);
            case "display" -> configManager.getIntegrations().getBoolean("placeholderapi.parse-in-displays", true);
            case "gui" -> configManager.getIntegrations().getBoolean("placeholderapi.parse-in-gui", true);
            default -> true;
        };
        if (!allowed) {
            return text;
        }
        return placeholderAPIHook.apply(player, text);
    }

    public LuckPermsHook getLuckPerms() {
        return luckPermsHook;
    }

    public PlaceholderAPIHook getPlaceholderAPI() {
        return placeholderAPIHook;
    }

    public VaultHook getVault() {
        return vaultHook;
    }
}

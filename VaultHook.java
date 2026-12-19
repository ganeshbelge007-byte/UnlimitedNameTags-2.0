package com.kingdom.nametags.integrations;

import com.kingdom.nametags.utils.DebugLogger;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Optional Vault economy integration used for %balance% below-name displays.
 */
public final class VaultHook {

    private final DebugLogger logger;
    private Economy economy;

    public VaultHook(DebugLogger logger) {
        this.logger = logger;
    }

    public boolean hook() {
        this.economy = null;
        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        this.economy = rsp.getProvider();
        logger.info("Hooked into Vault Economy (" + economy.getName() + ").");
        return true;
    }

    public boolean isHooked() {
        return economy != null;
    }

    public double getBalance(Player player) {
        if (economy == null || player == null) {
            return 0.0;
        }
        try {
            return economy.getBalance(player);
        } catch (Exception ex) {
            return 0.0;
        }
    }

    public void unhook() {
        this.economy = null;
    }
}

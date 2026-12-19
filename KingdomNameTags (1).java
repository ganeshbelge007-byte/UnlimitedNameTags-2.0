package com.kingdom.nametags;

import com.kingdom.nametags.animations.AnimationManager;
import com.kingdom.nametags.commands.NametagCommand;
import com.kingdom.nametags.commands.NametagTabCompleter;
import com.kingdom.nametags.displays.BelowNameDisplayManager;
import com.kingdom.nametags.gui.GuiManager;
import com.kingdom.nametags.integrations.IntegrationManager;
import com.kingdom.nametags.listeners.GuiListener;
import com.kingdom.nametags.listeners.PlayerCombatListener;
import com.kingdom.nametags.listeners.PlayerConnectionListener;
import com.kingdom.nametags.listeners.PlayerWorldListener;
import com.kingdom.nametags.managers.ConfigManager;
import com.kingdom.nametags.managers.ConfigValidator;
import com.kingdom.nametags.managers.CooldownManager;
import com.kingdom.nametags.managers.EffectManager;
import com.kingdom.nametags.managers.MessageManager;
import com.kingdom.nametags.managers.PlayerDataManager;
import com.kingdom.nametags.managers.SoundManager;
import com.kingdom.nametags.nametags.NametagManager;
import com.kingdom.nametags.utils.DebugLogger;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;

/**
 * Main entry point for KingdomNameTags - Premium Edition.
 */
public final class KingdomNameTags extends JavaPlugin {

    private DebugLogger debugLogger;
    private ConfigManager configManager;
    private MessageManager messageManager;
    private SoundManager soundManager;
    private EffectManager effectManager;
    private CooldownManager cooldownManager;
    private PlayerDataManager playerDataManager;
    private IntegrationManager integrationManager;
    private AnimationManager animationManager;
    private BelowNameDisplayManager displayManager;
    private NametagManager nametagManager;
    private GuiManager guiManager;
    private BukkitTask autosaveTask;

    @Override
    public void onEnable() {
        long start = System.currentTimeMillis();

        this.debugLogger = new DebugLogger(getLogger(), false);
        this.configManager = new ConfigManager(this, debugLogger);
        this.configManager.loadAll();

        this.messageManager = new MessageManager(configManager);
        this.soundManager = new SoundManager(configManager, debugLogger);
        this.effectManager = new EffectManager(configManager, debugLogger);
        this.cooldownManager = new CooldownManager(configManager);
        this.playerDataManager = new PlayerDataManager(this, configManager, debugLogger);
        this.playerDataManager.initialize();

        this.integrationManager = new IntegrationManager(this, configManager, debugLogger);
        this.integrationManager.initialize();

        this.animationManager = new AnimationManager(configManager, debugLogger);
        this.animationManager.load();

        this.displayManager = new BelowNameDisplayManager(configManager, integrationManager, debugLogger);
        this.displayManager.load();

        this.nametagManager = new NametagManager(
                this,
                configManager,
                playerDataManager,
                animationManager,
                displayManager,
                integrationManager,
                messageManager,
                debugLogger
        );
        this.nametagManager.load();

        this.guiManager = new GuiManager(
                this,
                configManager,
                nametagManager,
                animationManager,
                playerDataManager,
                messageManager,
                soundManager,
                effectManager,
                integrationManager,
                debugLogger
        );
        this.guiManager.load();

        if (configManager.getConfig().getBoolean("general.validate-on-load", true)) {
            List<String> warnings = ConfigValidator.validate(configManager);
            for (String warning : warnings) {
                debugLogger.warn("[ConfigValidation] " + warning);
            }
        }

        registerCommands();
        registerListeners();
        registerExtraAliases();

        this.nametagManager.startTasks();
        this.nametagManager.updateAllPlayers();
        startAutosaveTask();

        long elapsed = System.currentTimeMillis() - start;
        debugLogger.info("KingdomNameTags enabled in " + elapsed + "ms (Storage: " + playerDataManager.getBackendName() + ").");
    }

    @Override
    public void onDisable() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }
        if (nametagManager != null) {
            nametagManager.shutdown();
        }
        if (cooldownManager != null) {
            cooldownManager.clearAll();
        }
        if (integrationManager != null) {
            integrationManager.shutdown();
        }
        if (playerDataManager != null) {
            playerDataManager.shutdown();
        }
        getLogger().info("KingdomNameTags disabled cleanly.");
    }

    public void reloadPlugin(CommandSender sender) {
        long start = System.currentTimeMillis();
        try {
            configManager.loadAll();
            playerDataManager.saveAllDirty();
            playerDataManager.initialize();
            integrationManager.initialize();
            animationManager.load();
            displayManager.load();
            nametagManager.load();
            guiManager.load();
            nametagManager.startTasks();
            nametagManager.updateAllPlayers();
            startAutosaveTask();

            long elapsed = System.currentTimeMillis() - start;
            messageManager.send(sender, "commands.reload-success", Map.of(
                    "%time%", String.valueOf(elapsed),
                    "%nametags%", String.valueOf(nametagManager.getAll().size()),
                    "%animations%", String.valueOf(animationManager.getAll().size()),
                    "%displays%", String.valueOf(displayManager.getAll().size())
            ));

            List<String> warnings = ConfigValidator.validate(configManager);
            if (!warnings.isEmpty()) {
                messageManager.send(sender, "commands.reload-warnings", Map.of("%count%", String.valueOf(warnings.size())));
                for (String warning : warnings) {
                    debugLogger.warn("[ConfigValidation] " + warning);
                }
            }
            if (sender instanceof Player player) {
                soundManager.play(player, "reload");
            }
        } catch (Exception ex) {
            debugLogger.error("Failed to reload KingdomNameTags", ex);
            messageManager.send(sender, "commands.reload-failed", Map.of("%error%", ex.getMessage() == null ? "Unknown error" : ex.getMessage()));
        }
    }

    private void registerCommands() {
        NametagCommand executor = new NametagCommand(this);
        NametagTabCompleter completer = new NametagTabCompleter(this);

        PluginCommand nametags = getCommand("nametags");
        if (nametags != null) {
            nametags.setExecutor(executor);
        }
        PluginCommand nametag = getCommand("nametag");
        if (nametag != null) {
            nametag.setExecutor(executor);
            nametag.setTabCompleter(completer);
        }
    }

    private void registerExtraAliases() {
        try {
            org.bukkit.command.CommandMap commandMap = Bukkit.getCommandMap();
            List<String> guiAliases = configManager.getConfig().getStringList("commands.extra-aliases.nametags");
            for (String alias : guiAliases) {
                if (alias == null || alias.isBlank() || commandMap.getKnownCommands().containsKey(alias.toLowerCase())) {
                    continue;
                }
                commandMap.register(getName().toLowerCase(), new AliasForwardCommand(alias, "nametags"));
            }
            List<String> cmdAliases = configManager.getConfig().getStringList("commands.extra-aliases.nametag");
            for (String alias : cmdAliases) {
                if (alias == null || alias.isBlank() || commandMap.getKnownCommands().containsKey(alias.toLowerCase())) {
                    continue;
                }
                commandMap.register(getName().toLowerCase(), new AliasForwardCommand(alias, "nametag"));
            }
        } catch (Exception ex) {
            debugLogger.debug("Could not register extra runtime aliases: " + ex.getMessage());
        }
    }

    private void registerListeners() {
        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(new PlayerConnectionListener(this), this);
        pm.registerEvents(new PlayerWorldListener(this), this);
        pm.registerEvents(new PlayerCombatListener(this), this);
        pm.registerEvents(new GuiListener(this), this);
    }

    private void startAutosaveTask() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }
        int minutes = configManager.getConfig().getInt("performance.autosave-interval-minutes", 5);
        if (minutes <= 0) {
            return;
        }
        long periodTicks = minutes * 60L * 20L;
        this.autosaveTask = Bukkit.getScheduler().runTaskTimer(
                this,
                () -> playerDataManager.saveAllDirtyAsync(),
                periodTicks,
                periodTicks
        );
    }

    public DebugLogger getDebugLogger() {
        return debugLogger;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public SoundManager getSoundManager() {
        return soundManager;
    }

    public EffectManager getEffectManager() {
        return effectManager;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public PlayerDataManager getPlayerDataManager() {
        return playerDataManager;
    }

    public IntegrationManager getIntegrationManager() {
        return integrationManager;
    }

    public AnimationManager getAnimationManager() {
        return animationManager;
    }

    public BelowNameDisplayManager getDisplayManager() {
        return displayManager;
    }

    public NametagManager getNametagManager() {
        return nametagManager;
    }

    public GuiManager getGuiManager() {
        return guiManager;
    }

    private static final class AliasForwardCommand extends BukkitCommand {
        private final String target;

        private AliasForwardCommand(String name, String target) {
            super(name);
            this.target = target;
            setDescription("Configurable alias for /" + target);
        }

        @Override
        public boolean execute(CommandSender sender, String commandLabel, String[] args) {
            String joined = args.length == 0 ? "" : " " + String.join(" ", args);
            return Bukkit.dispatchCommand(sender, target + joined);
        }
    }
}

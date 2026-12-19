package com.kingdom.nametags.displays;

import com.kingdom.nametags.integrations.IntegrationManager;
import com.kingdom.nametags.managers.ConfigManager;
import com.kingdom.nametags.utils.DebugLogger;
import com.kingdom.nametags.utils.TimeUtil;
import org.bukkit.Statistic;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads and evaluates all independently configurable below-name stat lines from displays.yml.
 */
public final class BelowNameDisplayManager {

    private final ConfigManager configManager;
    private final IntegrationManager integrations;
    private final DebugLogger logger;
    private final Map<String, BelowNameItem> items = new LinkedHashMap<>();

    public BelowNameDisplayManager(ConfigManager configManager, IntegrationManager integrations, DebugLogger logger) {
        this.configManager = configManager;
        this.integrations = integrations;
        this.logger = logger;
    }

    public void load() {
        items.clear();
        FileConfiguration cfg = configManager.getDisplays();
        ConfigurationSection section = cfg.getConfigurationSection("items");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection node = section.getConfigurationSection(id);
            if (node == null) {
                continue;
            }
            BelowNameType type = parseType(node.getString("type", "CUSTOM"));
            BelowNameItem item = new BelowNameItem(
                    id.toLowerCase(Locale.ROOT),
                    node.getBoolean("enabled", false),
                    type,
                    node.getString("format", ""),
                    node.getString("permission", ""),
                    List.copyOf(node.getStringList("worlds"))
            );
            items.put(item.id(), item);
        }
        long activeCount = items.values().stream().filter(BelowNameItem::enabled).count();
        logger.info("Loaded " + items.size() + " below-name display definition(s) (" + activeCount + " enabled).");
    }

    public boolean isEnabled() {
        return configManager.getDisplays().getBoolean("enabled", true);
    }

    public boolean isEnabledForWorld(String worldName) {
        if (!isEnabled()) {
            return false;
        }
        String overridePath = "worlds.overrides." + worldName + ".below-name-enabled";
        if (configManager.getConfig().contains(overridePath)) {
            return configManager.getConfig().getBoolean(overridePath, true);
        }
        return true;
    }

    public Collection<BelowNameItem> getAll() {
        return Collections.unmodifiableCollection(items.values());
    }

    public List<String> renderLines(Player player) {
        if (!isEnabledForWorld(player.getWorld().getName())) {
            return List.of();
        }
        Map<String, String> values = buildMetricMap(player);
        List<String> lines = new ArrayList<>();
        for (BelowNameItem item : items.values()) {
            if (!item.enabled()) {
                continue;
            }
            if (!item.permission().isBlank() && !player.hasPermission(item.permission())) {
                continue;
            }
            if (!item.worlds().isEmpty() && item.worlds().stream().noneMatch(w -> w.equalsIgnoreCase(player.getWorld().getName()))) {
                continue;
            }
            String line = item.format();
            for (Map.Entry<String, String> entry : values.entrySet()) {
                line = line.replace(entry.getKey(), entry.getValue());
            }
            line = integrations.parsePlaceholders(player, line, "display");
            if (!line.isBlank()) {
                lines.add(line);
            }
        }
        return lines;
    }

    public int getScoreboardValue(Player player, BelowNameType type) {
        return switch (type) {
            case HEALTH -> (int) Math.ceil(player.getHealth());
            case PING -> Math.max(0, player.getPing());
            case LEVEL -> Math.max(0, player.getLevel());
            case KILLS -> safeStatistic(player, Statistic.PLAYER_KILLS);
            case DEATHS -> safeStatistic(player, Statistic.DEATHS);
            case EXPERIENCE -> Math.max(0, player.getTotalExperience());
            case BALANCE -> (int) Math.min(Integer.MAX_VALUE, Math.round(integrations.getVault().getBalance(player)));
            case PLAYTIME -> safeStatistic(player, Statistic.PLAY_ONE_MINUTE) / 1200;
            default -> 0;
        };
    }

    public Map<String, String> buildMetricMap(Player player) {
        Map<String, String> map = new LinkedHashMap<>();
        int kills = safeStatistic(player, Statistic.PLAYER_KILLS);
        int deaths = safeStatistic(player, Statistic.DEATHS);
        int playtimeTicks = safeStatistic(player, Statistic.PLAY_ONE_MINUTE);
        double balance = integrations.getVault().getBalance(player);
        boolean compact = configManager.getIntegrations().getBoolean("vault.compact-format", true);
        int decimals = configManager.getIntegrations().getInt("vault.format-decimals", 2);
        String formattedBalance = compact
                ? TimeUtil.formatCompactNumber(balance, decimals)
                : String.format(Locale.US, "%." + Math.max(0, decimals) + "f", balance);

        AttributeInstance maxHealthAttr = player.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;

        map.put("%player%", player.getName());
        map.put("%world%", player.getWorld().getName());
        map.put("%health%", String.valueOf((int) Math.ceil(player.getHealth())));
        map.put("%max_health%", String.valueOf((int) Math.ceil(maxHealth)));
        map.put("%ping%", String.valueOf(Math.max(0, player.getPing())));
        map.put("%level%", String.valueOf(player.getLevel()));
        map.put("%experience%", String.valueOf(player.getTotalExperience()));
        map.put("%kills%", String.valueOf(kills));
        map.put("%deaths%", String.valueOf(deaths));
        map.put("%balance%", formattedBalance);
        map.put("%playtime%", TimeUtil.formatPlaytimeTicks(playtimeTicks));
        map.put("%team%", resolveTeamName(player));
        return map;
    }

    public BelowNameType getScoreboardObjectiveType() {
        return parseType(configManager.getDisplays().getString("scoreboard-objective.type", "HEALTH"));
    }

    public String getScoreboardObjectiveFormat() {
        return configManager.getDisplays().getString("scoreboard-objective.format", "<#ef4444>❤</#ef4444>");
    }

    public boolean isScoreboardObjectiveEnabled() {
        return isEnabled() && configManager.getDisplays().getBoolean("scoreboard-objective.enabled", true);
    }

    private String resolveTeamName(Player player) {
        Scoreboard sb = player.getScoreboard();
        Team team = sb.getEntryTeam(player.getName());
        if (team == null) {
            return "None";
        }
        return team.getName();
    }

    private int safeStatistic(Player player, Statistic stat) {
        try {
            return Math.max(0, player.getStatistic(stat));
        } catch (Exception ex) {
            return 0;
        }
    }

    private BelowNameType parseType(String raw) {
        try {
            return BelowNameType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return BelowNameType.CUSTOM;
        }
    }
}

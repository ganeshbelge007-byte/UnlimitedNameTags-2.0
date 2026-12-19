package com.kingdom.nametags.nametags;

import com.kingdom.nametags.KingdomNameTags;
import com.kingdom.nametags.animations.AnimationManager;
import com.kingdom.nametags.displays.BelowNameDisplayManager;
import com.kingdom.nametags.integrations.IntegrationManager;
import com.kingdom.nametags.managers.ConfigManager;
import com.kingdom.nametags.managers.MessageManager;
import com.kingdom.nametags.managers.PlayerDataManager;
import com.kingdom.nametags.utils.DebugLogger;
import com.kingdom.nametags.utils.PlayerSettings;
import com.kingdom.nametags.utils.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core nametag orchestration: priority resolution, per-world rules, animations,
 * tab-list mirroring, previews, and per-player visibility.
 */
public final class NametagManager {

    private final KingdomNameTags plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final AnimationManager animationManager;
    private final BelowNameDisplayManager displayManager;
    private final IntegrationManager integrations;
    private final MessageManager messageManager;
    private final DebugLogger logger;
    private final VersionAdapter adapter;

    private final Map<String, NametagDefinition> nametags = new LinkedHashMap<>();
    private final Map<UUID, PreviewSession> activePreviews = new ConcurrentHashMap<>();

    private BukkitTask refreshTask;
    private BukkitTask animationTask;

    public NametagManager(
            KingdomNameTags plugin,
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            AnimationManager animationManager,
            BelowNameDisplayManager displayManager,
            IntegrationManager integrations,
            MessageManager messageManager,
            DebugLogger logger
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.animationManager = animationManager;
        this.displayManager = displayManager;
        this.integrations = integrations;
        this.messageManager = messageManager;
        this.logger = logger;
        this.adapter = new PaperModernAdapter(plugin, logger);
    }

    public void load() {
        nametags.clear();
        FileConfiguration config = configManager.getNametags();
        ConfigurationSection section = config.getConfigurationSection("nametags");
        if (section == null) {
            logger.warn("No 'nametags' section found in nametags.yml.");
            return;
        }

        int maxAllowed = configManager.getConfig().getInt("nametags.max-loaded-nametags", 0);
        for (String id : section.getKeys(false)) {
            if (maxAllowed > 0 && nametags.size() >= maxAllowed) {
                logger.warn("Reached nametags.max-loaded-nametags limit (" + maxAllowed + ").");
                break;
            }
            ConfigurationSection node = section.getConfigurationSection(id);
            if (node == null) {
                continue;
            }
            NametagScope scope = parseScope(node.getString("scope", "PERMISSION"));
            NametagDefinition def = new NametagDefinition(
                    id.toLowerCase(Locale.ROOT),
                    node.getString("display-name", id),
                    scope,
                    node.getString("rank", ""),
                    List.copyOf(node.getStringList("players")),
                    node.getString("permission", ""),
                    node.getInt("priority", 1),
                    node.getString("prefix", ""),
                    node.getString("suffix", ""),
                    node.getString("name-color", "<white>"),
                    node.getString("prefix-animation", ""),
                    node.getString("suffix-animation", ""),
                    node.getString("text-animation", ""),
                    List.copyOf(node.getStringList("extra-lines")),
                    node.getString("icon", "NAME_TAG"),
                    node.getInt("custom-model-data", 0),
                    List.copyOf(node.getStringList("lore")),
                    node.getBoolean("use-luckperms-affix", false),
                    node.getString("team-sort-weight", "500"),
                    node.getString("font", ""),
                    List.copyOf(node.getStringList("worlds"))
            );
            nametags.put(def.id(), def);
        }

        logger.info("Loaded " + nametags.size() + " nametag(s) using " + adapter.getAdapterName() + ".");
    }

    public void startTasks() {
        stopTasks();
        if (!configManager.getConfig().getBoolean("nametags.enabled", true)) {
            return;
        }
        if (configManager.getConfig().getBoolean("performance.cleanup-orphaned-displays", true)) {
            String entityTag = configManager.getConfig().getString("performance.display-entity-tag", "kingdom_nametags_display");
            adapter.cleanupOrphanedDisplays(entityTag);
        }

        long animInterval = Math.max(1L, configManager.getConfig().getLong("nametags.animation-interval-ticks", 2L));
        long refreshInterval = Math.max(5L, configManager.getConfig().getLong("nametags.refresh-interval-ticks", 20L));

        animationTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            animationManager.advanceTick(animInterval);
            for (Player player : Bukkit.getOnlinePlayers()) {
                tickPreviewIfActive(player);
                NametagDefinition active = getEffectiveNametagForTick(player);
                if (active != null && hasAnimation(active, player)) {
                    updatePlayer(player);
                }
            }
        }, animInterval, animInterval);

        refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAllPlayers, refreshInterval, refreshInterval);
    }

    public void stopTasks() {
        if (animationTask != null) {
            animationTask.cancel();
            animationTask = null;
        }
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
    }

    public void shutdown() {
        stopTasks();
        activePreviews.clear();
        String teamPrefix = configManager.getConfig().getString("nametags.team-prefix", "knt_");
        for (Player player : Bukkit.getOnlinePlayers()) {
            adapter.removeFloatingDisplay(player);
            adapter.removeFromManagedTeam(player, teamPrefix);
        }
        adapter.clearBelowNameObjective();
    }

    public NametagDefinition get(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return nametags.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<NametagDefinition> getAll() {
        return Collections.unmodifiableCollection(nametags.values());
    }

    public List<NametagDefinition> getSortedByPriority() {
        List<NametagDefinition> list = new ArrayList<>(nametags.values());
        list.sort(Comparator.comparingInt(NametagDefinition::priority).reversed());
        return list;
    }

    public List<NametagDefinition> getRankNametags() {
        return getSortedByPriority().stream()
                .filter(tag -> tag.scope() == NametagScope.RANK)
                .toList();
    }

    public boolean canUseNametag(Player player, NametagDefinition def) {
        if (def == null) {
            return false;
        }
        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        if (settings.hasUnlocked(def.id())) {
            return true;
        }
        String wildcard = configManager.getPermission("wildcards.all-nametags", "kingdomnametags.nametag.*");
        if (player.hasPermission(wildcard)) {
            return true;
        }
        return switch (def.scope()) {
            case DEFAULT -> true;
            case PERMISSION -> def.permission().isBlank() || player.hasPermission(def.permission());
            case RANK -> {
                String primaryGroup = integrations.getLuckPerms().getPrimaryGroup(player);
                boolean groupMatch = !def.rank().isBlank() && primaryGroup.equalsIgnoreCase(def.rank());
                boolean permMatch = !def.permission().isBlank() && player.hasPermission(def.permission());
                yield groupMatch || permMatch;
            }
            case PLAYER -> {
                boolean listed = def.players().stream().anyMatch(entry ->
                        entry.equalsIgnoreCase(player.getName()) || entry.equalsIgnoreCase(player.getUniqueId().toString())
                );
                boolean permMatch = !def.permission().isBlank() && player.hasPermission(def.permission());
                yield listed || permMatch;
            }
        };
    }

    public boolean isWorldEnabled(String worldName) {
        String mode = configManager.getConfig().getString("worlds.mode", "BLACKLIST").toUpperCase(Locale.ROOT);
        List<String> list = configManager.getConfig().getStringList("worlds.list");
        boolean inList = list.stream().anyMatch(w -> w.equalsIgnoreCase(worldName));

        String overridePath = "worlds.overrides." + worldName + ".enabled";
        if (configManager.getConfig().contains(overridePath)) {
            return configManager.getConfig().getBoolean(overridePath, true);
        }
        return "WHITELIST".equals(mode) ? inList : !inList;
    }

    public NametagRenderMode getRenderModeForWorld(String worldName) {
        String overridePath = "worlds.overrides." + worldName + ".render-mode";
        String raw = configManager.getConfig().contains(overridePath)
                ? configManager.getConfig().getString(overridePath, "HYBRID")
                : configManager.getConfig().getString("nametags.render-mode", "HYBRID");
        try {
            return NametagRenderMode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return NametagRenderMode.HYBRID;
        }
    }

    public NametagDefinition resolveActiveNametag(Player player) {
        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        boolean verifyPerm = configManager.getConfig().getBoolean("general.verify-permissions-on-update", true);
        boolean overrideWins = configManager.getConfig().getBoolean("nametags.player-override-wins", true);

        if (overrideWins && settings.getSelectedNametagId() != null) {
            NametagDefinition selected = get(settings.getSelectedNametagId());
            if (selected != null && (!verifyPerm || canUseNametag(player, selected))) {
                return selected;
            }
        }

        NametagDefinition best = null;
        for (NametagDefinition candidate : getSortedByPriority()) {
            if (!candidate.worlds().isEmpty() && candidate.worlds().stream().noneMatch(w -> w.equalsIgnoreCase(player.getWorld().getName()))) {
                continue;
            }
            if (candidate.scope() == NametagScope.DEFAULT) {
                continue;
            }
            if (canUseNametag(player, candidate)) {
                best = candidate;
                break;
            }
        }

        if (best != null) {
            return best;
        }

        String defaultId = configManager.getConfig().getString("nametags.default-nametag", "member");
        NametagDefinition def = get(defaultId);
        if (def != null) {
            return def;
        }
        return nametags.values().stream().findFirst().orElse(null);
    }

    public String describeSource(Player player, NametagDefinition active) {
        if (active == null) {
            return "None";
        }
        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        if (active.id().equalsIgnoreCase(settings.getSelectedNametagId())) {
            return "Selected";
        }
        return active.scope().name();
    }

    public void updateAllPlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayer(player);
        }
    }

    public void updatePlayer(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String teamPrefix = configManager.getConfig().getString("nametags.team-prefix", "knt_");
        if (!configManager.getConfig().getBoolean("nametags.enabled", true) || !isWorldEnabled(player.getWorld().getName())) {
            adapter.removeFloatingDisplay(player);
            adapter.removeFromManagedTeam(player, teamPrefix);
            return;
        }

        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        NametagDefinition active = getEffectiveNametagForTick(player);
        if (active == null) {
            return;
        }

        boolean hiddenBySneak = configManager.getConfig().getBoolean("nametags.hide-while-sneaking", true) && player.isSneaking();
        boolean hiddenByInvis = configManager.getConfig().getBoolean("nametags.hide-when-invisible", true) && player.isInvisible();
        boolean shouldShow = settings.isOwnVisible() && !hiddenBySneak && !hiddenByInvis;

        String rawPrefix = renderPrefixRaw(player, active);
        String rawSuffix = renderSuffixRaw(player, active);
        String worldOverridePrefix = configManager.getConfig().getString("worlds.overrides." + player.getWorld().getName() + ".nametag-prefix-override", "");
        if (!worldOverridePrefix.isEmpty()) {
            rawPrefix = worldOverridePrefix + rawPrefix;
        }

        Component prefixComp = TextUtil.parseWithFont(rawPrefix, active.font());
        Component suffixComp = TextUtil.parseWithFont(rawSuffix, active.font());
        Component nameComp = TextUtil.parseWithFont(renderNameRaw(player, active), active.font());

        NametagRenderMode mode = getRenderModeForWorld(player.getWorld().getName());
        boolean respectTeams = configManager.getConfig().getBoolean("nametags.avoid-scoreboard-conflicts", true)
                && configManager.getIntegrations().getBoolean("scoreboard.respect-existing-teams", true);

        if (mode == NametagRenderMode.TEAM || mode == NametagRenderMode.HYBRID) {
            String teamName = sanitizeTeamName(teamPrefix + active.teamSortWeight() + "_" + active.id());
            adapter.applyTeam(player, teamName, prefixComp, suffixComp, mode == NametagRenderMode.HYBRID || !shouldShow, respectTeams);
        } else {
            adapter.removeFromManagedTeam(player, teamPrefix);
        }

        if (configManager.getConfig().getBoolean("nametags.apply-to-tablist", true)) {
            Component tabLine = Component.empty().append(prefixComp).append(nameComp).append(suffixComp);
            player.playerListName(tabLine);
        }

        if ((mode == NametagRenderMode.DISPLAY || mode == NametagRenderMode.HYBRID) && shouldShow) {
            Component fullDisplay = buildFloatingComponent(player, active, prefixComp, nameComp, suffixComp);
            adapter.updateFloatingDisplay(
                    player,
                    fullDisplay,
                    (float) configManager.getConfig().getDouble("nametags.display-height-offset", 0.32),
                    (float) configManager.getConfig().getDouble("nametags.view-range", 1.0),
                    configManager.getConfig().getString("nametags.billboard", "CENTER"),
                    configManager.getConfig().getString("nametags.background-color", "#40000000"),
                    configManager.getConfig().getBoolean("nametags.text-shadow", true),
                    configManager.getConfig().getBoolean("nametags.see-through", false),
                    configManager.getConfig().getBoolean("nametags.hide-self-display", true),
                    configManager.getConfig().getString("performance.display-entity-tag", "kingdom_nametags_display")
            );
            refreshViewerVisibility(player);
        } else {
            adapter.removeFloatingDisplay(player);
        }

        boolean respectBelow = configManager.getIntegrations().getBoolean("scoreboard.respect-existing-below-name", true);
        boolean objEnabled = displayManager.isScoreboardObjectiveEnabled() && displayManager.isEnabledForWorld(player.getWorld().getName()) && mode == NametagRenderMode.TEAM;
        int score = displayManager.getScoreboardValue(player, displayManager.getScoreboardObjectiveType());
        Component label = TextUtil.parse(displayManager.getScoreboardObjectiveFormat());
        adapter.updateBelowNameObjective(player, score, label, objEnabled, respectBelow);
    }

    public void refreshViewerVisibility(Player target) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(target)) {
                boolean hideSelf = configManager.getConfig().getBoolean("nametags.hide-self-display", true);
                adapter.setDisplayVisibilityForViewer(target, viewer, !hideSelf);
                continue;
            }
            PlayerSettings viewerSettings = playerDataManager.get(viewer.getUniqueId());
            adapter.setDisplayVisibilityForViewer(target, viewer, viewerSettings.isOthersVisible());
        }
    }

    public void startPreview(Player player, NametagDefinition tag) {
        int durationSec = Math.max(2, configManager.getConfig().getInt("nametags.preview-duration-seconds", 10));
        long endMillis = System.currentTimeMillis() + (durationSec * 1000L);
        activePreviews.put(player.getUniqueId(), new PreviewSession(tag.id(), endMillis));
        updatePlayer(player);
    }

    public void removePlayerArtifacts(Player player) {
        activePreviews.remove(player.getUniqueId());
        adapter.removeFloatingDisplay(player);
        String teamPrefix = configManager.getConfig().getString("nametags.team-prefix", "knt_");
        adapter.removeFromManagedTeam(player, teamPrefix);
    }

    public String renderPrefixRaw(Player player, NametagDefinition def) {
        String raw = def.prefix();
        if (def.useLuckPermsAffix() && integrations.getLuckPerms().isHooked()) {
            String lpPrefix = integrations.getLuckPerms().getPrefix(player);
            if (!lpPrefix.isEmpty()) {
                raw = lpPrefix;
            }
        }
        String animId = def.prefixAnimation();
        if (animId != null && !animId.isBlank()) {
            String animated = animationManager.renderFrame(animId, raw);
            if (!animated.isEmpty()) {
                raw = animated + " ";
            }
        }
        return replaceCommonPlaceholders(player, raw);
    }

    public String renderSuffixRaw(Player player, NametagDefinition def) {
        String raw = def.suffix();
        if (def.useLuckPermsAffix() && integrations.getLuckPerms().isHooked()) {
            String lpSuffix = integrations.getLuckPerms().getSuffix(player);
            if (!lpSuffix.isEmpty()) {
                raw = lpSuffix;
            }
        }
        String animId = def.suffixAnimation();
        if (animId != null && !animId.isBlank()) {
            String animated = animationManager.renderFrame(animId, raw);
            if (!animated.isEmpty()) {
                raw = " " + animated;
            }
        }
        return replaceCommonPlaceholders(player, raw);
    }

    public String renderNameRaw(Player player, NametagDefinition def) {
        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        String animId = (settings.getAnimationOverrideId() != null && !settings.getAnimationOverrideId().isBlank())
                ? settings.getAnimationOverrideId()
                : def.textAnimation();
        if (animId != null && !animId.isBlank()) {
            return animationManager.renderFrame(animId, player.getName());
        }
        return (def.nameColor() == null ? "<white>" : def.nameColor()) + player.getName();
    }

    public Component buildPreviewComponent(Player player, NametagDefinition def) {
        Component prefix = TextUtil.parseWithFont(renderPrefixRaw(player, def), def.font());
        Component name = TextUtil.parseWithFont(renderNameRaw(player, def), def.font());
        Component suffix = TextUtil.parseWithFont(renderSuffixRaw(player, def), def.font());
        return Component.empty().append(prefix).append(name).append(suffix);
    }

    public VersionAdapter getAdapter() {
        return adapter;
    }

    private Component buildFloatingComponent(
            Player player,
            NametagDefinition active,
            Component prefixComp,
            Component nameComp,
            Component suffixComp
    ) {
        Component result = Component.empty().append(prefixComp).append(nameComp).append(suffixComp);

        for (String extra : active.extraLines()) {
            String parsed = replaceCommonPlaceholders(player, extra);
            if (!parsed.isBlank()) {
                result = result.append(Component.newline()).append(TextUtil.parseWithFont(parsed, active.font()));
            }
        }

        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        if (settings.isBelowNameVisible() && displayManager.isEnabledForWorld(player.getWorld().getName())) {
            for (String line : displayManager.renderLines(player)) {
                result = result.append(Component.newline()).append(TextUtil.parse(line));
            }
        }
        return result;
    }

    private String replaceCommonPlaceholders(Player player, String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String replaced = TextUtil.applyReplacements(raw, displayManager.buildMetricMap(player));
        return integrations.parsePlaceholders(player, replaced, "nametag");
    }

    private NametagDefinition getEffectiveNametagForTick(Player player) {
        PreviewSession session = activePreviews.get(player.getUniqueId());
        if (session != null && session.endMillis() > System.currentTimeMillis()) {
            NametagDefinition previewTag = get(session.nametagId());
            if (previewTag != null) {
                return previewTag;
            }
        }
        return resolveActiveNametag(player);
    }

    private void tickPreviewIfActive(Player player) {
        PreviewSession session = activePreviews.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (session.endMillis() <= System.currentTimeMillis()) {
            activePreviews.remove(player.getUniqueId());
            messageManager.send(player, "commands.preview-ended");
            updatePlayer(player);
            return;
        }
        NametagDefinition tag = get(session.nametagId());
        if (tag != null) {
            Component preview = buildPreviewComponent(player, tag);
            String label = messageManager.getRaw("commands.preview-actionbar", "<gray>Preview:</gray> %preview%");
            String[] split = label.split("%preview%", -1);
            Component bar = Component.empty()
                    .append(TextUtil.parse(split[0]))
                    .append(preview)
                    .append(split.length > 1 ? TextUtil.parse(split[1]) : Component.empty());
            player.sendActionBar(bar);
        }
    }

    private boolean hasAnimation(NametagDefinition def, Player player) {
        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        if (settings.getAnimationOverrideId() != null && !settings.getAnimationOverrideId().isBlank()) {
            return true;
        }
        return !def.prefixAnimation().isBlank() || !def.suffixAnimation().isBlank() || !def.textAnimation().isBlank();
    }

    private String sanitizeTeamName(String raw) {
        String cleaned = raw.replaceAll("[^a-zA-Z0-9_]", "");
        return cleaned.length() > 16 ? cleaned.substring(0, 16) : cleaned;
    }

    private NametagScope parseScope(String raw) {
        try {
            return NametagScope.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return NametagScope.PERMISSION;
        }
    }

    private record PreviewSession(String nametagId, long endMillis) {
    }
}

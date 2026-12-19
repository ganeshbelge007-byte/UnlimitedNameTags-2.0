package com.kingdom.nametags.nametags;

import com.kingdom.nametags.utils.DebugLogger;
import com.kingdom.nametags.utils.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modern Paper API adapter (1.21.5+) using Adventure Components, Scoreboard Teams,
 * and TextDisplay passenger entities — avoiding fragile NMS internals.
 */
public final class PaperModernAdapter implements VersionAdapter {

    private static final String OBJECTIVE_NAME = "knt_below_name";

    private final JavaPlugin plugin;
    private final DebugLogger logger;
    private final NamespacedKey tagKey;
    private final Map<UUID, UUID> activeDisplays = new ConcurrentHashMap<>();

    public PaperModernAdapter(JavaPlugin plugin, DebugLogger logger) {
        this.plugin = plugin;
        this.logger = logger;
        this.tagKey = new NamespacedKey(plugin, "display_marker");
    }

    @Override
    public String getAdapterName() {
        return "PaperModernAdapter (" + Bukkit.getMinecraftVersion() + ")";
    }

    @Override
    public void applyTeam(
            Player player,
            String teamName,
            Component prefix,
            Component suffix,
            boolean hideVanillaNameplate,
            boolean respectExistingTeams
    ) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team current = scoreboard.getEntryTeam(player.getName());
        if (respectExistingTeams && current != null && !current.getName().startsWith(teamName.substring(0, Math.min(4, teamName.length())))) {
            logger.debug("Respecting existing scoreboard team '" + current.getName() + "' for " + player.getName());
            return;
        }

        String safeName = teamName.length() > 16 ? teamName.substring(0, 16) : teamName;
        Team team = scoreboard.getTeam(safeName);
        if (team == null) {
            team = scoreboard.registerNewTeam(safeName);
        }

        if (current != null && !current.equals(team)) {
            current.removeEntry(player.getName());
        }

        team.prefix(prefix == null ? Component.empty() : prefix);
        team.suffix(suffix == null ? Component.empty() : suffix);
        team.setOption(
                Team.Option.NAME_TAG_VISIBILITY,
                hideVanillaNameplate ? Team.OptionStatus.NEVER : Team.OptionStatus.ALWAYS
        );

        if (!team.hasEntry(player.getName())) {
            team.addEntry(player.getName());
        }
    }

    @Override
    public void removeFromManagedTeam(Player player, String teamPrefix) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team current = scoreboard.getEntryTeam(player.getName());
        if (current != null && current.getName().startsWith(teamPrefix)) {
            current.removeEntry(player.getName());
            if (current.getEntries().isEmpty()) {
                current.unregister();
            }
        }
    }

    @Override
    public void updateFloatingDisplay(
            Player player,
            Component combinedText,
            float heightOffset,
            float viewRange,
            String billboard,
            String argbBackground,
            boolean shadow,
            boolean seeThrough,
            boolean hideFromSelf,
            String entityTag
    ) {
        TextDisplay display = resolveExistingDisplay(player);
        if (display == null || !display.isValid() || !display.getWorld().equals(player.getWorld())) {
            removeFloatingDisplay(player);
            display = player.getWorld().spawn(player.getLocation().add(0, 2.0, 0), TextDisplay.class, spawned -> {
                spawned.setPersistent(false);
                spawned.setInvulnerable(true);
                spawned.setGravity(false);
                spawned.setAlignment(TextDisplay.TextAlignment.CENTER);
                spawned.setInterpolationDuration(2);
                spawned.getPersistentDataContainer().set(tagKey, PersistentDataType.STRING, entityTag);
            });
            player.addPassenger(display);
            activeDisplays.put(player.getUniqueId(), display.getUniqueId());
        } else if (!player.getPassengers().contains(display)) {
            player.addPassenger(display);
        }

        display.text(combinedText == null ? Component.empty() : combinedText);
        display.setShadowed(shadow);
        display.setSeeThrough(seeThrough);
        display.setViewRange(Math.max(0.1f, viewRange));
        display.setBackgroundColor(TextUtil.parseBukkitArgb(argbBackground, Color.fromARGB(64, 0, 0, 0)));

        try {
            display.setBillboard(Display.Billboard.valueOf(billboard.toUpperCase()));
        } catch (IllegalArgumentException ex) {
            display.setBillboard(Display.Billboard.CENTER);
        }

        display.setTransformation(new Transformation(
                new Vector3f(0f, heightOffset, 0f),
                new AxisAngle4f(0f, 0f, 0f, 1f),
                new Vector3f(1f, 1f, 1f),
                new AxisAngle4f(0f, 0f, 0f, 1f)
        ));

        if (hideFromSelf) {
            player.hideEntity(plugin, display);
        } else {
            player.showEntity(plugin, display);
        }
    }

    @Override
    public void setDisplayVisibilityForViewer(Player target, Player viewer, boolean visible) {
        TextDisplay display = resolveExistingDisplay(target);
        if (display == null || !display.isValid()) {
            return;
        }
        if (visible) {
            viewer.showEntity(plugin, display);
        } else {
            viewer.hideEntity(plugin, display);
        }
    }

    @Override
    public void removeFloatingDisplay(Player player) {
        UUID entityId = activeDisplays.remove(player.getUniqueId());
        if (entityId != null) {
            Entity entity = Bukkit.getEntity(entityId);
            if (entity != null && entity.isValid()) {
                player.removePassenger(entity);
                entity.remove();
            }
        }
        for (Entity passenger : player.getPassengers()) {
            if (passenger instanceof TextDisplay && passenger.getPersistentDataContainer().has(tagKey, PersistentDataType.STRING)) {
                player.removePassenger(passenger);
                passenger.remove();
            }
        }
    }

    @Override
    public void cleanupOrphanedDisplays(String entityTag) {
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (TextDisplay display : world.getEntitiesByClass(TextDisplay.class)) {
                String stored = display.getPersistentDataContainer().get(tagKey, PersistentDataType.STRING);
                if (entityTag.equals(stored)) {
                    display.remove();
                    removed++;
                }
            }
        }
        activeDisplays.clear();
        if (removed > 0) {
            logger.info("Removed " + removed + " orphaned KingdomNameTags TextDisplay entity(ies).");
        }
    }

    @Override
    public void updateBelowNameObjective(
            Player player,
            int score,
            Component label,
            boolean enabled,
            boolean respectExistingObjective
    ) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective existing = scoreboard.getObjective(DisplaySlot.BELOW_NAME);

        if (!enabled) {
            if (existing != null && OBJECTIVE_NAME.equals(existing.getName())) {
                existing.unregister();
            }
            return;
        }

        if (existing != null && !OBJECTIVE_NAME.equals(existing.getName()) && respectExistingObjective) {
            logger.debug("Yielding BELOW_NAME objective to existing plugin objective '" + existing.getName() + "'.");
            return;
        }

        Objective objective = scoreboard.getObjective(OBJECTIVE_NAME);
        if (objective == null) {
            objective = scoreboard.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY, label);
            objective.setDisplaySlot(DisplaySlot.BELOW_NAME);
        } else {
            objective.displayName(label);
            if (objective.getDisplaySlot() != DisplaySlot.BELOW_NAME) {
                objective.setDisplaySlot(DisplaySlot.BELOW_NAME);
            }
        }
        objective.getScore(player.getName()).setScore(score);
    }

    @Override
    public void clearBelowNameObjective() {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective objective = scoreboard.getObjective(OBJECTIVE_NAME);
        if (objective != null) {
            objective.unregister();
        }
    }

    private TextDisplay resolveExistingDisplay(Player player) {
        UUID entityId = activeDisplays.get(player.getUniqueId());
        if (entityId == null) {
            return null;
        }
        Entity entity = Bukkit.getEntity(entityId);
        return (entity instanceof TextDisplay td) ? td : null;
    }
}

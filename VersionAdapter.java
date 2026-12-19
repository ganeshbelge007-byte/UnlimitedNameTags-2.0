package com.kingdom.nametags.nametags;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Version abstraction isolating Paper rendering APIs so future releases can be adapted cleanly.
 */
public interface VersionAdapter {

    String getAdapterName();

    void applyTeam(
            Player player,
            String teamName,
            Component prefix,
            Component suffix,
            boolean hideVanillaNameplate,
            boolean respectExistingTeams
    );

    void removeFromManagedTeam(Player player, String teamPrefix);

    void updateFloatingDisplay(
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
    );

    void setDisplayVisibilityForViewer(Player target, Player viewer, boolean visible);

    void removeFloatingDisplay(Player player);

    void cleanupOrphanedDisplays(String entityTag);

    void updateBelowNameObjective(
            Player player,
            int score,
            Component label,
            boolean enabled,
            boolean respectExistingObjective
    );

    void clearBelowNameObjective();
}

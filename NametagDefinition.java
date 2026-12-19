package com.kingdom.nametags.nametags;

import java.util.List;

/**
 * Immutable nametag definition loaded from nametags.yml.
 */
public record NametagDefinition(
        String id,
        String displayName,
        NametagScope scope,
        String rank,
        List<String> players,
        String permission,
        int priority,
        String prefix,
        String suffix,
        String nameColor,
        String prefixAnimation,
        String suffixAnimation,
        String textAnimation,
        List<String> extraLines,
        String icon,
        int customModelData,
        List<String> lore,
        boolean useLuckPermsAffix,
        String teamSortWeight,
        String font,
        List<String> worlds
) {
}

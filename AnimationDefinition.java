package com.kingdom.nametags.animations;

import java.util.List;

/**
 * Immutable definition loaded from animations.yml.
 */
public record AnimationDefinition(
        String id,
        String displayName,
        AnimationStyle style,
        String text,
        List<String> colors,
        boolean bold,
        int speedTicks,
        String permission,
        String icon,
        List<String> lore,
        List<String> frames
) {
}

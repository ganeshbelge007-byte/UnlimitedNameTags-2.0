package com.kingdom.nametags.displays;

import java.util.List;

/**
 * Immutable below-name display item loaded from displays.yml.
 */
public record BelowNameItem(
        String id,
        boolean enabled,
        BelowNameType type,
        String format,
        String permission,
        List<String> worlds
) {
}

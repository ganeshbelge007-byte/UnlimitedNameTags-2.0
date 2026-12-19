package com.kingdom.nametags.gui;

import java.util.List;

/**
 * Configurable GUI button item loaded from gui.yml.
 */
public record GuiElement(
        String id,
        int slot,
        String material,
        String fallbackMaterial,
        String name,
        List<String> lore,
        int customModelData,
        String sound,
        String permission,
        List<String> actions
) {
}

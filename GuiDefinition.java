package com.kingdom.nametags.gui;

import java.util.List;
import java.util.Map;

/**
 * Complete menu layout loaded from gui.yml.
 */
public record GuiDefinition(
        GuiType type,
        String title,
        int size,
        String permission,
        String openSound,
        boolean fillerEnabled,
        String fillerMaterial,
        String fillerName,
        List<String> fillerLore,
        int fillerCustomModelData,
        List<Integer> contentSlots,
        GuiElement previousButton,
        GuiElement nextButton,
        Map<Integer, GuiElement> staticItems
) {
}

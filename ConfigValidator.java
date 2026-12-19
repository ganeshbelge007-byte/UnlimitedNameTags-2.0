package com.kingdom.nametags.managers;

import com.kingdom.nametags.animations.AnimationStyle;
import com.kingdom.nametags.displays.BelowNameType;
import com.kingdom.nametags.nametags.NametagRenderMode;
import com.kingdom.nametags.nametags.NametagScope;
import com.kingdom.nametags.utils.MaterialUtil;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Validates YAML configurations on startup, reload, and /nametag admin validate.
 */
public final class ConfigValidator {

    private ConfigValidator() {
    }

    public static List<String> validate(ConfigManager configManager) {
        List<String> warnings = new ArrayList<>();

        FileConfiguration main = configManager.getConfig();
        String renderMode = main.getString("nametags.render-mode", "HYBRID").toUpperCase();
        try {
            NametagRenderMode.valueOf(renderMode);
        } catch (IllegalArgumentException ex) {
            warnings.add("config.yml: invalid nametags.render-mode '" + renderMode + "' (expected TEAM, DISPLAY, or HYBRID).");
        }

        if (main.getInt("nametags.refresh-interval-ticks", 20) < 1) {
            warnings.add("config.yml: nametags.refresh-interval-ticks should be >= 1.");
        }
        if (main.getInt("nametags.animation-interval-ticks", 2) < 1) {
            warnings.add("config.yml: nametags.animation-interval-ticks should be >= 1.");
        }

        FileConfiguration animConfig = configManager.getAnimations();
        ConfigurationSection animSection = animConfig.getConfigurationSection("animations");
        Set<String> animIds = (animSection != null) ? animSection.getKeys(false) : Set.of();
        if (animSection != null) {
            for (String id : animIds) {
                String style = animSection.getString(id + ".style", "FRAMES").toUpperCase();
                try {
                    AnimationStyle parsed = AnimationStyle.valueOf(style);
                    if (parsed == AnimationStyle.FRAMES && animSection.getStringList(id + ".frames").isEmpty()) {
                        warnings.add("animations.yml: animation '" + id + "' uses FRAMES style but has an empty frames list.");
                    }
                } catch (IllegalArgumentException ex) {
                    warnings.add("animations.yml: animation '" + id + "' has unknown style '" + style + "'.");
                }
                if (animSection.getInt(id + ".speed-ticks", 4) < 1) {
                    warnings.add("animations.yml: animation '" + id + "' speed-ticks must be >= 1.");
                }
            }
        }

        FileConfiguration tagConfig = configManager.getNametags();
        ConfigurationSection tagSection = tagConfig.getConfigurationSection("nametags");
        if (tagSection == null || tagSection.getKeys(false).isEmpty()) {
            warnings.add("nametags.yml: no nametags are defined under 'nametags:'.");
        } else {
            String defaultId = main.getString("nametags.default-nametag", "member");
            if (!tagSection.contains(defaultId)) {
                warnings.add("config.yml: default-nametag '" + defaultId + "' was not found in nametags.yml.");
            }
            for (String id : tagSection.getKeys(false)) {
                String scope = tagSection.getString(id + ".scope", "PERMISSION").toUpperCase();
                try {
                    NametagScope.valueOf(scope);
                } catch (IllegalArgumentException ex) {
                    warnings.add("nametags.yml: nametag '" + id + "' has invalid scope '" + scope + "'.");
                }
                String icon = tagSection.getString(id + ".icon", "NAME_TAG");
                if (MaterialUtil.match(icon) == null) {
                    warnings.add("nametags.yml: nametag '" + id + "' references unknown material '" + icon + "'.");
                }
                for (String key : List.of("prefix-animation", "suffix-animation", "text-animation")) {
                    String animRef = tagSection.getString(id + "." + key, "");
                    if (animRef != null && !animRef.isBlank() && !animIds.contains(animRef)) {
                        warnings.add("nametags.yml: nametag '" + id + "' references missing animation '" + animRef + "' in " + key + ".");
                    }
                }
            }
        }

        FileConfiguration displaysConfig = configManager.getDisplays();
        ConfigurationSection itemsSection = displaysConfig.getConfigurationSection("items");
        if (itemsSection != null) {
            for (String id : itemsSection.getKeys(false)) {
                String type = itemsSection.getString(id + ".type", "CUSTOM").toUpperCase();
                try {
                    BelowNameType.valueOf(type);
                } catch (IllegalArgumentException ex) {
                    warnings.add("displays.yml: item '" + id + "' has invalid type '" + type + "'.");
                }
            }
        }

        FileConfiguration guiConfig = configManager.getGui();
        ConfigurationSection menusSection = guiConfig.getConfigurationSection("menus");
        if (menusSection != null) {
            for (String menuId : menusSection.getKeys(false)) {
                int size = menusSection.getInt(menuId + ".size", 54);
                if (size < 9 || size > 54 || size % 9 != 0) {
                    warnings.add("gui.yml: menu '" + menuId + "' has invalid inventory size " + size + " (must be 9-54 multiple of 9).");
                }
                ConfigurationSection menuItems = menusSection.getConfigurationSection(menuId + ".items");
                if (menuItems != null) {
                    for (String itemId : menuItems.getKeys(false)) {
                        int slot = menuItems.getInt(itemId + ".slot", 0);
                        if (slot < 0 || slot >= size) {
                            warnings.add("gui.yml: menu '" + menuId + "' item '" + itemId + "' slot " + slot + " is out of bounds for size " + size + ".");
                        }
                    }
                }
            }
        }

        FileConfiguration effectsConfig = configManager.getEffects();
        ConfigurationSection fxSection = effectsConfig.getConfigurationSection("effects");
        if (fxSection != null) {
            for (String id : fxSection.getKeys(false)) {
                String particleName = fxSection.getString(id + ".particle", "HAPPY_VILLAGER").toUpperCase();
                try {
                    Particle.valueOf(particleName);
                } catch (IllegalArgumentException ex) {
                    warnings.add("effects.yml: effect '" + id + "' uses unknown particle '" + particleName + "'.");
                }
            }
        }

        return warnings;
    }
}

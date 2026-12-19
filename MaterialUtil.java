package com.kingdom.nametags.utils;

import org.bukkit.Material;

/**
 * Safe Material resolution with fallback support across Minecraft 1.21.5 - future releases.
 */
public final class MaterialUtil {

    private MaterialUtil() {
    }

    public static Material resolve(String primary, String fallback, Material defaultMaterial) {
        Material mat = match(primary);
        if (mat != null && mat.isItem()) {
            return mat;
        }
        Material fb = match(fallback);
        if (fb != null && fb.isItem()) {
            return fb;
        }
        return defaultMaterial;
    }

    public static Material match(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String normalized = name.trim().toUpperCase();
        Material exact = Material.getMaterial(normalized);
        if (exact != null) {
            return exact;
        }
        return Material.matchMaterial(normalized);
    }
}

package com.kingdom.nametags.animations;

import com.kingdom.nametags.managers.ConfigManager;
import com.kingdom.nametags.utils.DebugLogger;
import com.kingdom.nametags.utils.TextUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads animation presets from animations.yml and renders animated MiniMessage strings on each tick.
 */
public final class AnimationManager {

    private final ConfigManager configManager;
    private final DebugLogger logger;
    private final Map<String, AnimationDefinition> animations = new LinkedHashMap<>();
    private final Map<String, String> frameCache = new LinkedHashMap<>();
    private long serverAnimationTick = 0L;

    public AnimationManager(ConfigManager configManager, DebugLogger logger) {
        this.configManager = configManager;
        this.logger = logger;
    }

    public void load() {
        animations.clear();
        frameCache.clear();
        FileConfiguration config = configManager.getAnimations();
        ConfigurationSection section = config.getConfigurationSection("animations");
        if (section == null) {
            logger.warn("No 'animations' section found in animations.yml.");
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection node = section.getConfigurationSection(id);
            if (node == null) {
                continue;
            }
            AnimationStyle style = parseStyle(node.getString("style", "FRAMES"));
            List<String> colors = node.getStringList("colors");
            List<String> frames = node.getStringList("frames");
            int speed = Math.max(1, node.getInt("speed-ticks", 4));
            AnimationDefinition def = new AnimationDefinition(
                    id.toLowerCase(Locale.ROOT),
                    node.getString("display-name", id),
                    style,
                    node.getString("text", ""),
                    colors == null ? List.of() : List.copyOf(colors),
                    node.getBoolean("bold", false),
                    speed,
                    node.getString("permission", ""),
                    node.getString("icon", "NETHER_STAR"),
                    List.copyOf(node.getStringList("lore")),
                    frames == null ? List.of() : List.copyOf(frames)
            );
            animations.put(def.id(), def);
        }
        logger.info("Loaded " + animations.size() + " animation preset(s).");
    }

    public void advanceTick(long stepTicks) {
        serverAnimationTick += Math.max(1L, stepTicks);
        frameCache.clear();
    }

    public AnimationDefinition get(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return animations.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<AnimationDefinition> getAll() {
        return Collections.unmodifiableCollection(animations.values());
    }

    public String renderFrame(String animationId, String fallbackText) {
        AnimationDefinition def = get(animationId);
        if (def == null) {
            return fallbackText == null ? "" : fallbackText;
        }
        String cacheKey = def.id() + "|" + (fallbackText == null ? "" : fallbackText);
        String cached = frameCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        String rendered = computeFrame(def, fallbackText);
        int maxCache = configManager.getConfig().getInt("general.max-animation-cache-size", 512);
        if (frameCache.size() < maxCache) {
            frameCache.put(cacheKey, rendered);
        }
        return rendered;
    }

    private String computeFrame(AnimationDefinition def, String fallbackText) {
        long step = serverAnimationTick / Math.max(1, def.speedTicks());
        String baseText = (def.text() != null && !def.text().isEmpty())
                ? def.text()
                : (fallbackText == null ? "" : TextUtil.stripMiniMessage(fallbackText));
        String boldOpen = def.bold() ? "<bold>" : "";
        String boldClose = def.bold() ? "</bold>" : "";

        return switch (def.style()) {
            case FRAMES -> {
                if (def.frames().isEmpty()) {
                    yield baseText;
                }
                yield def.frames().get((int) (step % def.frames().size()));
            }
            case GRADIENT_SHIFT -> {
                List<String> cols = def.colors().isEmpty()
                        ? List.of("#10b981", "#34d399", "#fbbf24")
                        : def.colors();
                double phase = (step % 20L) / 20.0;
                double miniPhase = (phase * 2.0) - 1.0;
                String joined = String.join(":", cols);
                yield "<gradient:" + joined + ":" + String.format(Locale.US, "%.2f", miniPhase) + ">"
                        + boldOpen + baseText + boldClose + "</gradient>";
            }
            case RAINBOW -> {
                int phase = (int) (step % 16L);
                yield "<rainbow:" + phase + ">" + boldOpen + baseText + boldClose + "</rainbow>";
            }
            case WAVE -> {
                if (baseText.isEmpty()) {
                    yield "";
                }
                String primary = def.colors().size() >= 1 ? def.colors().get(0) : "#059669";
                String highlight = def.colors().size() >= 2 ? def.colors().get(1) : "#6ee7b7";
                int pos = (int) (step % (baseText.length() + 4));
                StringBuilder out = new StringBuilder(boldOpen);
                for (int i = 0; i < baseText.length(); i++) {
                    double dist = Math.abs(i - pos);
                    double ratio = Math.max(0.0, 1.0 - (dist / 2.2));
                    String hex = TextUtil.interpolateHex(primary, highlight, ratio);
                    out.append("<").append(hex).append(">").append(baseText.charAt(i));
                }
                yield out.append(boldClose).toString();
            }
            case PULSE -> {
                String c1 = def.colors().size() >= 1 ? def.colors().get(0) : "#b45309";
                String c2 = def.colors().size() >= 2 ? def.colors().get(1) : "#fde047";
                double wave = (Math.sin(step * 0.45) + 1.0) * 0.5;
                String hex = TextUtil.interpolateHex(c1, c2, wave);
                yield "<" + hex + ">" + boldOpen + baseText + boldClose + "</" + hex + ">";
            }
            case TYPEWRITER -> {
                if (baseText.isEmpty()) {
                    yield "";
                }
                String color = def.colors().isEmpty() ? "#34d399" : def.colors().get(0);
                int cycle = baseText.length() + 6;
                int visible = (int) Math.min(baseText.length(), (step % cycle) + 1);
                String cursor = (step % 2 == 0) ? "_" : " ";
                yield "<" + color + ">" + boldOpen + baseText.substring(0, visible)
                        + (visible < baseText.length() ? cursor : "") + boldClose + "</" + color + ">";
            }
            case SCROLL -> {
                if (baseText.isEmpty()) {
                    yield "";
                }
                String color = def.colors().isEmpty() ? "#38bdf8" : def.colors().get(0);
                String padded = baseText + "   ";
                int window = Math.min(padded.length(), Math.max(6, baseText.length()));
                int start = (int) (step % padded.length());
                StringBuilder out = new StringBuilder("<").append(color).append(">").append(boldOpen);
                for (int i = 0; i < window; i++) {
                    out.append(padded.charAt((start + i) % padded.length()));
                }
                yield out.append(boldClose).append("</").append(color).append(">").toString();
            }
            case BLINK -> {
                String c1 = def.colors().size() >= 1 ? def.colors().get(0) : "#ef4444";
                String c2 = def.colors().size() >= 2 ? def.colors().get(1) : "#7f1d1d";
                String color = (step % 2 == 0) ? c1 : c2;
                yield "<" + color + ">" + boldOpen + baseText + boldClose + "</" + color + ">";
            }
        };
    }

    private AnimationStyle parseStyle(String raw) {
        try {
            return AnimationStyle.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return AnimationStyle.FRAMES;
        }
    }
}

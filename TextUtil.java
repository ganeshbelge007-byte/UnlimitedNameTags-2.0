package com.kingdom.nametags.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.awt.Color;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adventure MiniMessage, HEX, legacy code, font, and placeholder formatting utilities.
 */
public final class TextUtil {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY_AMP = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();
    private static final LegacyComponentSerializer LEGACY_SECTION = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .build();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final Pattern LEGACY_HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile("&([0-9a-fk-orA-FK-OR])");

    private TextUtil() {
    }

    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        String normalized = normalizeLegacyToMiniMessage(input);
        Component component;
        try {
            component = MINI_MESSAGE.deserialize(normalized);
        } catch (Exception ex) {
            component = LEGACY_AMP.deserialize(input);
        }
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component parseWithFont(String input, String fontKey) {
        Component base = parse(input);
        if (fontKey != null && !fontKey.isBlank()) {
            try {
                net.kyori.adventure.key.Key key = net.kyori.adventure.key.Key.key(fontKey);
                base = base.font(key);
            } catch (Exception ignored) {
                // Invalid key ignored gracefully so rendering never crashes.
            }
        }
        return base;
    }

    public static String applyReplacements(String text, Map<String, String> placeholders) {
        if (text == null || text.isEmpty() || placeholders == null || placeholders.isEmpty()) {
            return text == null ? "" : text;
        }
        String result = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                result = result.replace(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    public static String toPlain(Component component) {
        return component == null ? "" : PLAIN.serialize(component);
    }

    public static String toLegacy(Component component) {
        return component == null ? "" : LEGACY_SECTION.serialize(component);
    }

    public static String stripMiniMessage(String text) {
        return toPlain(parse(text));
    }

    public static String interpolateHex(String startHex, String endHex, double ratio) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        Color start = parseColor(startHex, Color.WHITE);
        Color end = parseColor(endHex, Color.WHITE);
        int r = (int) Math.round(start.getRed() + (end.getRed() - start.getRed()) * clamped);
        int g = (int) Math.round(start.getGreen() + (end.getGreen() - start.getGreen()) * clamped);
        int b = (int) Math.round(start.getBlue() + (end.getBlue() - start.getBlue()) * clamped);
        return String.format("#%02x%02x%02x", r, g, b);
    }

    public static Color parseColor(String hex, Color fallback) {
        if (hex == null || hex.isBlank()) {
            return fallback;
        }
        String clean = hex.trim().replace("#", "");
        try {
            if (clean.length() == 6) {
                return new Color(Integer.parseInt(clean, 16));
            }
            if (clean.length() == 8) {
                int a = Integer.parseInt(clean.substring(0, 2), 16);
                int r = Integer.parseInt(clean.substring(2, 4), 16);
                int g = Integer.parseInt(clean.substring(4, 6), 16);
                int b = Integer.parseInt(clean.substring(6, 8), 16);
                return new Color(r, g, b, a);
            }
        } catch (NumberFormatException ignored) {
            // Fall through to default color.
        }
        return fallback;
    }

    public static org.bukkit.Color parseBukkitArgb(String hex, org.bukkit.Color fallback) {
        Color awt = parseColor(hex, null);
        if (awt == null) {
            return fallback;
        }
        return org.bukkit.Color.fromARGB(awt.getAlpha(), awt.getRed(), awt.getGreen(), awt.getBlue());
    }

    private static String normalizeLegacyToMiniMessage(String input) {
        Matcher hexMatcher = LEGACY_HEX_PATTERN.matcher(input);
        StringBuffer buffer = new StringBuffer();
        while (hexMatcher.find()) {
            hexMatcher.appendReplacement(buffer, "<#" + hexMatcher.group(1) + ">");
        }
        hexMatcher.appendTail(buffer);

        String converted = buffer.toString();
        Matcher codeMatcher = LEGACY_CODE_PATTERN.matcher(converted);
        StringBuffer out = new StringBuffer();
        while (codeMatcher.find()) {
            String replacement = switch (Character.toLowerCase(codeMatcher.group(1).charAt(0))) {
                case '0' -> "<black>";
                case '1' -> "<dark_blue>";
                case '2' -> "<dark_green>";
                case '3' -> "<dark_aqua>";
                case '4' -> "<dark_red>";
                case '5' -> "<dark_purple>";
                case '6' -> "<gold>";
                case '7' -> "<gray>";
                case '8' -> "<dark_gray>";
                case '9' -> "<blue>";
                case 'a' -> "<green>";
                case 'b' -> "<aqua>";
                case 'c' -> "<red>";
                case 'd' -> "<light_purple>";
                case 'e' -> "<yellow>";
                case 'f' -> "<white>";
                case 'k' -> "<obfuscated>";
                case 'l' -> "<bold>";
                case 'm' -> "<strikethrough>";
                case 'n' -> "<underlined>";
                case 'o' -> "<italic>";
                case 'r' -> "<reset>";
                default -> codeMatcher.group(0);
            };
            codeMatcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        codeMatcher.appendTail(out);
        return out.toString();
    }
}

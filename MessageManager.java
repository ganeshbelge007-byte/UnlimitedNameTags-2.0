package com.kingdom.nametags.managers;

import com.kingdom.nametags.utils.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Sends MiniMessage-formatted messages exclusively from messages.yml.
 */
public final class MessageManager {

    private final ConfigManager configManager;

    public MessageManager(ConfigManager configManager) {
        this.configManager = configManager;
    }

    public String getRaw(String path, String fallback) {
        FileConfiguration messages = configManager.getMessages();
        return messages.getString(path, fallback);
    }

    public Component format(String path, Map<String, String> placeholders, boolean withPrefix) {
        String raw = getRaw(path, "");
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        String prefix = withPrefix ? getRaw("prefix", "") : "";
        String combined = prefix + TextUtil.applyReplacements(raw, placeholders);
        return TextUtil.parse(combined);
    }

    public void send(CommandSender sender, String path) {
        send(sender, path, Collections.emptyMap(), true);
    }

    public void send(CommandSender sender, String path, Map<String, String> placeholders) {
        send(sender, path, placeholders, true);
    }

    public void send(CommandSender sender, String path, Map<String, String> placeholders, boolean withPrefix) {
        String raw = getRaw(path, "");
        if (raw == null || raw.isEmpty()) {
            return;
        }
        sender.sendMessage(format(path, placeholders, withPrefix));
    }

    public void sendList(CommandSender sender, String path, Map<String, String> placeholders) {
        List<String> lines = configManager.getMessages().getStringList(path);
        for (String line : lines) {
            sender.sendMessage(TextUtil.parse(TextUtil.applyReplacements(line, placeholders)));
        }
    }
}

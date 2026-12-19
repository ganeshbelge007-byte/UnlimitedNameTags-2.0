package com.kingdom.nametags.commands;

import com.kingdom.nametags.KingdomNameTags;
import com.kingdom.nametags.animations.AnimationDefinition;
import com.kingdom.nametags.nametags.NametagDefinition;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Context-aware, permission-filtered tab completion for /nametag.
 */
public final class NametagTabCompleter implements TabCompleter {

    private final KingdomNameTags plugin;

    public NametagTabCompleter(KingdomNameTags plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            @NotNull String[] args
    ) {
        if (!"nametag".equalsIgnoreCase(command.getName())) {
            return List.of();
        }
        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            addIfPermitted(sender, suggestions, "list", "commands.list", "kingdomnametags.list");
            addIfPermitted(sender, suggestions, "set", "commands.set", "kingdomnametags.set");
            addIfPermitted(sender, suggestions, "remove", "commands.remove", "kingdomnametags.remove");
            addIfPermitted(sender, suggestions, "preview", "commands.preview", "kingdomnametags.preview");
            addIfPermitted(sender, suggestions, "toggle", "commands.toggle", "kingdomnametags.toggle");
            addIfPermitted(sender, suggestions, "reload", "base.reload", "kingdomnametags.reload");
            addIfPermitted(sender, suggestions, "give", "commands.give", "kingdomnametags.give");
            addIfPermitted(sender, suggestions, "clear", "commands.clear", "kingdomnametags.clear");
            addIfPermitted(sender, suggestions, "admin", "commands.admin", "kingdomnametags.admin");
            return filter(suggestions, args[0]);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            switch (sub) {
                case "set", "preview" -> suggestions.addAll(allNametagIds());
                case "remove", "give", "clear" -> suggestions.addAll(onlinePlayers());
                case "toggle" -> suggestions.addAll(List.of("self", "others", "belowname"));
                case "admin" -> {
                    if (sender.hasPermission(plugin.getConfigManager().getPermission("commands.admin", "kingdomnametags.admin"))) {
                        suggestions.addAll(List.of("gui", "debug", "validate", "info", "anim", "version"));
                    }
                }
                default -> {
                }
            }
            return filter(suggestions, args[1]);
        }

        if (args.length == 3) {
            switch (sub) {
                case "set" -> {
                    if (sender.hasPermission(plugin.getConfigManager().getPermission("commands.set-others", "kingdomnametags.set.others"))) {
                        suggestions.addAll(onlinePlayers());
                    }
                }
                case "give" -> suggestions.addAll(allNametagIds());
                case "admin" -> {
                    String action = args[1].toLowerCase(Locale.ROOT);
                    if ("debug".equals(action)) {
                        suggestions.addAll(List.of("on", "off"));
                    } else if ("info".equals(action) || "anim".equals(action)) {
                        suggestions.addAll(onlinePlayers());
                    }
                }
                default -> {
                }
            }
            return filter(suggestions, args[2]);
        }

        if (args.length == 4 && "admin".equals(sub) && "anim".equalsIgnoreCase(args[1])) {
            suggestions.add("none");
            for (AnimationDefinition anim : plugin.getAnimationManager().getAll()) {
                suggestions.add(anim.id());
            }
            return filter(suggestions, args[3]);
        }

        return List.of();
    }

    private void addIfPermitted(CommandSender sender, List<String> list, String value, String permPath, String fallback) {
        if (sender.hasPermission(plugin.getConfigManager().getPermission(permPath, fallback))) {
            list.add(value);
        }
    }

    private List<String> allNametagIds() {
        return plugin.getNametagManager().getAll().stream().map(NametagDefinition::id).toList();
    }

    private List<String> onlinePlayers() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
    }

    private List<String> filter(List<String> source, String token) {
        String lower = token.toLowerCase(Locale.ROOT);
        return source.stream()
                .filter(entry -> entry.toLowerCase(Locale.ROOT).startsWith(lower))
                .sorted()
                .toList();
    }
}

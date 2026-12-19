package com.kingdom.nametags.commands;

import com.kingdom.nametags.KingdomNameTags;
import com.kingdom.nametags.animations.AnimationDefinition;
import com.kingdom.nametags.gui.GuiType;
import com.kingdom.nametags.managers.ConfigValidator;
import com.kingdom.nametags.nametags.NametagDefinition;
import com.kingdom.nametags.utils.PlayerSettings;
import com.kingdom.nametags.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Handles /nametags and /nametag subcommands with permissions, cooldowns, and configurable messages.
 */
public final class NametagCommand implements CommandExecutor {

    private final KingdomNameTags plugin;

    public NametagCommand(KingdomNameTags plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        String cmdName = command.getName().toLowerCase(Locale.ROOT);
        if ("nametags".equals(cmdName) || args.length == 0) {
            return handleOpenGui(sender);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "list" -> handleList(sender);
            case "set" -> handleSet(sender, args);
            case "remove" -> handleRemove(sender, args);
            case "preview" -> handlePreview(sender, args);
            case "reload" -> handleReload(sender);
            case "give" -> handleGive(sender, args);
            case "clear" -> handleClear(sender, args);
            case "toggle" -> handleToggle(sender, args);
            case "admin" -> handleAdmin(sender, args);
            case "gui", "menu" -> handleOpenGui(sender);
            default -> {
                plugin.getMessageManager().sendList(sender, "help", Map.of());
                yield true;
            }
        };
    }

    private boolean handleOpenGui(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().send(sender, "general.players-only");
            return true;
        }
        String perm = plugin.getConfigManager().getPermission("commands.gui", "kingdomnametags.use");
        if (!checkPermAndCooldown(player, perm, "gui")) {
            return true;
        }
        if (!checkWorldEnabled(player)) {
            return true;
        }
        plugin.getGuiManager().open(player, GuiType.MAIN, 1);
        return true;
    }

    private boolean handleList(CommandSender sender) {
        String perm = plugin.getConfigManager().getPermission("commands.list", "kingdomnametags.list");
        if (!sender.hasPermission(perm)) {
            plugin.getMessageManager().send(sender, "general.no-permission", Map.of("%permission%", perm));
            return true;
        }
        if (sender instanceof Player player && !checkCooldownOnly(player, "list")) {
            return true;
        }
        List<NametagDefinition> all = plugin.getNametagManager().getSortedByPriority();
        if (all.isEmpty()) {
            plugin.getMessageManager().send(sender, "commands.list-empty");
            return true;
        }
        plugin.getMessageManager().send(sender, "commands.list-header", Map.of("%count%", String.valueOf(all.size())), false);
        for (NametagDefinition tag : all) {
            String status = plugin.getMessageManager().getRaw("commands.list-status-unlocked", "Unlocked");
            String previewRaw = tag.prefix() + tag.displayName() + tag.suffix();
            if (sender instanceof Player player) {
                NametagDefinition active = plugin.getNametagManager().resolveActiveNametag(player);
                boolean isActive = active != null && active.id().equalsIgnoreCase(tag.id());
                boolean canUse = plugin.getNametagManager().canUseNametag(player, tag);
                status = isActive
                        ? plugin.getMessageManager().getRaw("commands.list-status-active", "Active")
                        : (canUse
                        ? plugin.getMessageManager().getRaw("commands.list-status-unlocked", "Unlocked")
                        : plugin.getMessageManager().getRaw("commands.list-status-locked", "Locked"));
                previewRaw = TextUtil.toLegacy(plugin.getNametagManager().buildPreviewComponent(player, tag));
            }
            String entry = plugin.getMessageManager().getRaw("commands.list-entry", "%id% - %preview%");
            entry = TextUtil.applyReplacements(entry, Map.of(
                    "%id%", tag.id(),
                    "%priority%", String.valueOf(tag.priority()),
                    "%preview%", previewRaw,
                    "%status%", status
            ));
            sender.sendMessage(TextUtil.parse(entry));
        }
        return true;
    }

    private boolean handleSet(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(sender, "general.invalid-usage", Map.of("%usage%", "/nametag set <id> [player]"));
            return true;
        }
        String tagId = args[1].toLowerCase(Locale.ROOT);
        NametagDefinition tag = plugin.getNametagManager().get(tagId);
        if (tag == null) {
            plugin.getMessageManager().send(sender, "general.nametag-not-found", Map.of("%nametag%", tagId));
            return true;
        }

        if (args.length >= 3) {
            String perm = plugin.getConfigManager().getPermission("commands.set-others", "kingdomnametags.set.others");
            if (!sender.hasPermission(perm)) {
                plugin.getMessageManager().send(sender, "general.no-permission", Map.of("%permission%", perm));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                plugin.getMessageManager().send(sender, "general.player-not-found", Map.of("%player%", args[2]));
                return true;
            }
            PlayerSettings settings = plugin.getPlayerDataManager().get(target.getUniqueId());
            settings.setSelectedNametagId(tag.id());
            settings.addUnlock(tag.id());
            plugin.getPlayerDataManager().saveAsync(settings);
            plugin.getNametagManager().updatePlayer(target);
            plugin.getSoundManager().play(target, "nametag-equip");
            plugin.getEffectManager().play(target, "nametag-equip");
            plugin.getMessageManager().send(sender, "commands.set-other-success", Map.of("%player%", target.getName(), "%nametag%", tag.id()));
            plugin.getMessageManager().send(target, "commands.set-success", Map.of("%nametag%", tag.id()));
            return true;
        }

        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().send(sender, "general.players-only");
            return true;
        }
        String perm = plugin.getConfigManager().getPermission("commands.set", "kingdomnametags.set");
        if (!checkPermAndCooldown(player, perm, "set")) {
            return true;
        }
        if (!plugin.getConfigManager().getConfig().getBoolean("nametags.allow-player-selection", true) && !player.hasPermission("kingdomnametags.admin")) {
            plugin.getMessageManager().send(player, "general.no-permission", Map.of("%permission%", "nametags.allow-player-selection"));
            return true;
        }
        if (!plugin.getNametagManager().canUseNametag(player, tag)) {
            plugin.getMessageManager().send(player, "commands.set-locked", Map.of("%nametag%", tag.id()));
            plugin.getSoundManager().play(player, "error");
            return true;
        }
        PlayerSettings settings = plugin.getPlayerDataManager().get(player.getUniqueId());
        settings.setSelectedNametagId(tag.id());
        plugin.getPlayerDataManager().saveAsync(settings);
        plugin.getNametagManager().updatePlayer(player);
        plugin.getSoundManager().play(player, "nametag-equip");
        plugin.getEffectManager().play(player, "nametag-equip");
        plugin.getMessageManager().send(player, "commands.set-success", Map.of("%nametag%", tag.id()));
        return true;
    }

    private boolean handleRemove(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            String perm = plugin.getConfigManager().getPermission("commands.remove-others", "kingdomnametags.remove.others");
            if (!sender.hasPermission(perm)) {
                plugin.getMessageManager().send(sender, "general.no-permission", Map.of("%permission%", perm));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                plugin.getMessageManager().send(sender, "general.player-not-found", Map.of("%player%", args[1]));
                return true;
            }
            PlayerSettings settings = plugin.getPlayerDataManager().get(target.getUniqueId());
            settings.setSelectedNametagId(null);
            settings.setAnimationOverrideId(null);
            plugin.getPlayerDataManager().saveAsync(settings);
            plugin.getNametagManager().updatePlayer(target);
            plugin.getEffectManager().play(target, "nametag-remove");
            plugin.getMessageManager().send(sender, "commands.remove-other-success", Map.of("%player%", target.getName()));
            plugin.getMessageManager().send(target, "commands.remove-success");
            return true;
        }
        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().send(sender, "general.players-only");
            return true;
        }
        String perm = plugin.getConfigManager().getPermission("commands.remove", "kingdomnametags.remove");
        if (!checkPermAndCooldown(player, perm, "remove")) {
            return true;
        }
        PlayerSettings settings = plugin.getPlayerDataManager().get(player.getUniqueId());
        settings.setSelectedNametagId(null);
        settings.setAnimationOverrideId(null);
        plugin.getPlayerDataManager().saveAsync(settings);
        plugin.getNametagManager().updatePlayer(player);
        plugin.getSoundManager().play(player, "nametag-remove");
        plugin.getEffectManager().play(player, "nametag-remove");
        plugin.getMessageManager().send(player, "commands.remove-success");
        return true;
    }

    private boolean handlePreview(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().send(sender, "general.players-only");
            return true;
        }
        String perm = plugin.getConfigManager().getPermission("commands.preview", "kingdomnametags.preview");
        if (!checkPermAndCooldown(player, perm, "preview")) {
            return true;
        }
        NametagDefinition tag = args.length >= 2
                ? plugin.getNametagManager().get(args[1])
                : plugin.getNametagManager().resolveActiveNametag(player);
        if (tag == null) {
            plugin.getMessageManager().send(player, "general.nametag-not-found", Map.of("%nametag%", args.length >= 2 ? args[1] : "default"));
            return true;
        }
        plugin.getNametagManager().startPreview(player, tag);
        plugin.getSoundManager().play(player, "preview-start");
        plugin.getEffectManager().play(player, "preview-start");
        int seconds = plugin.getConfigManager().getConfig().getInt("nametags.preview-duration-seconds", 10);
        plugin.getMessageManager().send(player, "commands.preview-started", Map.of("%nametag%", tag.id(), "%seconds%", String.valueOf(seconds)));
        return true;
    }

    private boolean handleReload(CommandSender sender) {
        String perm = plugin.getConfigManager().getPermission("base.reload", "kingdomnametags.reload");
        if (!sender.hasPermission(perm)) {
            plugin.getMessageManager().send(sender, "general.no-permission", Map.of("%permission%", perm));
            return true;
        }
        plugin.reloadPlugin(sender);
        return true;
    }

    private boolean handleGive(CommandSender sender, String[] args) {
        String perm = plugin.getConfigManager().getPermission("commands.give", "kingdomnametags.give");
        if (!sender.hasPermission(perm)) {
            plugin.getMessageManager().send(sender, "general.no-permission", Map.of("%permission%", perm));
            return true;
        }
        if (args.length < 3) {
            plugin.getMessageManager().send(sender, "general.invalid-usage", Map.of("%usage%", "/nametag give <player> <id>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(sender, "general.player-not-found", Map.of("%player%", args[1]));
            return true;
        }
        NametagDefinition tag = plugin.getNametagManager().get(args[2]);
        if (tag == null) {
            plugin.getMessageManager().send(sender, "general.nametag-not-found", Map.of("%nametag%", args[2]));
            return true;
        }
        PlayerSettings settings = plugin.getPlayerDataManager().get(target.getUniqueId());
        boolean added = settings.addUnlock(tag.id());
        if (!added) {
            plugin.getMessageManager().send(sender, "commands.give-already-owned", Map.of("%player%", target.getName(), "%nametag%", tag.id()));
            return true;
        }
        plugin.getPlayerDataManager().saveAsync(settings);
        plugin.getNametagManager().updatePlayer(target);
        plugin.getSoundManager().play(target, "nametag-unlock");
        plugin.getEffectManager().play(target, "nametag-unlock");
        plugin.getMessageManager().send(sender, "commands.give-success", Map.of("%player%", target.getName(), "%nametag%", tag.id()));
        plugin.getMessageManager().send(target, "commands.give-received", Map.of("%nametag%", tag.id()));
        return true;
    }

    private boolean handleClear(CommandSender sender, String[] args) {
        String perm = plugin.getConfigManager().getPermission("commands.clear", "kingdomnametags.clear");
        if (!sender.hasPermission(perm)) {
            plugin.getMessageManager().send(sender, "general.no-permission", Map.of("%permission%", perm));
            return true;
        }
        if (args.length < 2) {
            plugin.getMessageManager().send(sender, "general.invalid-usage", Map.of("%usage%", "/nametag clear <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(sender, "general.player-not-found", Map.of("%player%", args[1]));
            return true;
        }
        PlayerSettings settings = plugin.getPlayerDataManager().get(target.getUniqueId());
        settings.clearAll();
        plugin.getPlayerDataManager().saveAsync(settings);
        plugin.getNametagManager().updatePlayer(target);
        plugin.getEffectManager().play(target, "clear-data");
        plugin.getMessageManager().send(sender, "commands.clear-success", Map.of("%player%", target.getName()));
        plugin.getMessageManager().send(target, "commands.clear-target");
        return true;
    }

    private boolean handleToggle(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().send(sender, "general.players-only");
            return true;
        }
        String perm = plugin.getConfigManager().getPermission("commands.toggle", "kingdomnametags.toggle");
        if (!checkPermAndCooldown(player, perm, "toggle")) {
            return true;
        }
        String mode = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "self";
        PlayerSettings settings = plugin.getPlayerDataManager().get(player.getUniqueId());
        switch (mode) {
            case "others" -> {
                boolean next = !settings.isOthersVisible();
                settings.setOthersVisible(next);
                for (Player other : Bukkit.getOnlinePlayers()) {
                    if (!other.equals(player)) {
                        plugin.getNametagManager().refreshViewerVisibility(other);
                    }
                }
                plugin.getMessageManager().send(player, next ? "commands.toggle-others-enabled" : "commands.toggle-others-disabled");
                plugin.getSoundManager().play(player, next ? "toggle-on" : "toggle-off");
            }
            case "belowname" -> {
                boolean next = !settings.isBelowNameVisible();
                settings.setBelowNameVisible(next);
                plugin.getNametagManager().updatePlayer(player);
                plugin.getMessageManager().send(player, next ? "commands.toggle-belowname-enabled" : "commands.toggle-belowname-disabled");
                plugin.getSoundManager().play(player, next ? "toggle-on" : "toggle-off");
            }
            default -> {
                boolean next = !settings.isOwnVisible();
                settings.setOwnVisible(next);
                plugin.getNametagManager().updatePlayer(player);
                plugin.getMessageManager().send(player, next ? "commands.toggle-enabled" : "commands.toggle-disabled");
                plugin.getSoundManager().play(player, next ? "toggle-on" : "toggle-off");
            }
        }
        plugin.getPlayerDataManager().saveAsync(settings);
        return true;
    }

    private boolean handleAdmin(CommandSender sender, String[] args) {
        String perm = plugin.getConfigManager().getPermission("commands.admin", "kingdomnametags.admin");
        if (!sender.hasPermission(perm)) {
            plugin.getMessageManager().send(sender, "general.no-permission", Map.of("%permission%", perm));
            return true;
        }
        if (args.length < 2) {
            plugin.getMessageManager().sendList(sender, "commands.admin-help", Map.of());
            return true;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "gui" -> {
                if (!(sender instanceof Player player)) {
                    plugin.getMessageManager().send(sender, "general.players-only");
                    return true;
                }
                plugin.getGuiManager().open(player, GuiType.ADMIN, 1);
            }
            case "debug" -> {
                boolean next = args.length >= 3
                        ? args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("true")
                        : !plugin.getDebugLogger().isEnabled();
                plugin.getDebugLogger().setEnabled(next);
                plugin.getConfigManager().getConfig().set("general.debug", next);
                plugin.getConfigManager().save("config.yml");
                plugin.getMessageManager().send(sender, next ? "commands.admin-debug-on" : "commands.admin-debug-off");
            }
            case "validate" -> {
                List<String> warnings = ConfigValidator.validate(plugin.getConfigManager());
                if (warnings.isEmpty()) {
                    plugin.getMessageManager().send(sender, "commands.admin-validate-ok");
                } else {
                    plugin.getMessageManager().send(sender, "commands.admin-validate-warnings", Map.of("%count%", String.valueOf(warnings.size())));
                    for (String warning : warnings) {
                        plugin.getMessageManager().send(sender, "commands.admin-validate-entry", Map.of("%warning%", warning), false);
                    }
                }
            }
            case "info" -> {
                if (args.length < 3) {
                    plugin.getMessageManager().send(sender, "general.invalid-usage", Map.of("%usage%", "/nametag admin info <player>"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    plugin.getMessageManager().send(sender, "general.player-not-found", Map.of("%player%", args[2]));
                    return true;
                }
                PlayerSettings s = plugin.getPlayerDataManager().get(target.getUniqueId());
                NametagDefinition active = plugin.getNametagManager().resolveActiveNametag(target);
                plugin.getMessageManager().sendList(sender, "commands.admin-info-lines", Map.of(
                        "%player%", target.getName(),
                        "%nametag%", active == null ? "none" : active.id(),
                        "%source%", plugin.getNametagManager().describeSource(target, active),
                        "%animation%", s.getAnimationOverrideId() == null ? "none" : s.getAnimationOverrideId(),
                        "%own_visible%", String.valueOf(s.isOwnVisible()),
                        "%others_visible%", String.valueOf(s.isOthersVisible()),
                        "%belowname_visible%", String.valueOf(s.isBelowNameVisible()),
                        "%unlocked_count%", String.valueOf(s.getUnlockedNametags().size())
                ));
            }
            case "anim" -> {
                if (args.length < 4) {
                    plugin.getMessageManager().send(sender, "general.invalid-usage", Map.of("%usage%", "/nametag admin anim <player> <id|none>"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    plugin.getMessageManager().send(sender, "general.player-not-found", Map.of("%player%", args[2]));
                    return true;
                }
                String animId = args[3].toLowerCase(Locale.ROOT);
                PlayerSettings s = plugin.getPlayerDataManager().get(target.getUniqueId());
                if ("none".equals(animId)) {
                    s.setAnimationOverrideId(null);
                } else {
                    AnimationDefinition anim = plugin.getAnimationManager().get(animId);
                    if (anim == null) {
                        plugin.getMessageManager().send(sender, "general.animation-not-found", Map.of("%animation%", animId));
                        return true;
                    }
                    s.setAnimationOverrideId(anim.id());
                }
                plugin.getPlayerDataManager().saveAsync(s);
                plugin.getNametagManager().updatePlayer(target);
                plugin.getMessageManager().send(sender, "commands.admin-anim-set", Map.of("%player%", target.getName(), "%animation%", animId));
            }
            case "version" -> plugin.getMessageManager().sendList(sender, "commands.admin-version-lines", Map.of(
                    "%version%", plugin.getPluginMeta().getVersion(),
                    "%server%", Bukkit.getName() + " " + Bukkit.getMinecraftVersion(),
                    "%render_mode%", plugin.getConfigManager().getConfig().getString("nametags.render-mode", "HYBRID"),
                    "%lp%", plugin.getIntegrationManager().getLuckPerms().isHooked() ? "Yes" : "No",
                    "%papi%", plugin.getIntegrationManager().getPlaceholderAPI().isHooked() ? "Yes" : "No",
                    "%vault%", plugin.getIntegrationManager().getVault().isHooked() ? "Yes" : "No"
            ));
            default -> plugin.getMessageManager().sendList(sender, "commands.admin-help", Map.of());
        }
        return true;
    }

    private boolean checkPermAndCooldown(Player player, String permission, String cooldownKey) {
        if (!player.hasPermission(permission)) {
            plugin.getMessageManager().send(player, "general.no-permission", Map.of("%permission%", permission));
            plugin.getSoundManager().play(player, "error");
            return false;
        }
        return checkCooldownOnly(player, cooldownKey);
    }

    private boolean checkCooldownOnly(Player player, String cooldownKey) {
        long remaining = plugin.getCooldownManager().checkAndTrigger(player, cooldownKey);
        if (remaining > 0L) {
            plugin.getMessageManager().send(player, "general.cooldown", Map.of("%seconds%", String.valueOf(remaining)));
            plugin.getSoundManager().play(player, "error");
            return false;
        }
        return true;
    }

    private boolean checkWorldEnabled(Player player) {
        if (!plugin.getConfigManager().getConfig().getBoolean("nametags.enabled", true)) {
            plugin.getMessageManager().send(player, "general.plugin-disabled");
            return false;
        }
        String worldName = player.getWorld().getName();
        if (!plugin.getNametagManager().isWorldEnabled(worldName)) {
            plugin.getMessageManager().send(player, "general.world-disabled", Map.of("%world%", worldName));
            return false;
        }
        return true;
    }
}

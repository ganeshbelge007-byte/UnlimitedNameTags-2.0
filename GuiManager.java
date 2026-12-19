package com.kingdom.nametags.gui;

import com.kingdom.nametags.KingdomNameTags;
import com.kingdom.nametags.animations.AnimationDefinition;
import com.kingdom.nametags.animations.AnimationManager;
import com.kingdom.nametags.integrations.IntegrationManager;
import com.kingdom.nametags.managers.ConfigManager;
import com.kingdom.nametags.managers.ConfigValidator;
import com.kingdom.nametags.managers.EffectManager;
import com.kingdom.nametags.managers.MessageManager;
import com.kingdom.nametags.managers.PlayerDataManager;
import com.kingdom.nametags.managers.SoundManager;
import com.kingdom.nametags.nametags.NametagDefinition;
import com.kingdom.nametags.nametags.NametagManager;
import com.kingdom.nametags.utils.DebugLogger;
import com.kingdom.nametags.utils.MaterialUtil;
import com.kingdom.nametags.utils.PlayerSettings;
import com.kingdom.nametags.utils.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fully config-driven inventory GUI builder and click-action dispatcher reading gui.yml.
 */
public final class GuiManager {

    private final KingdomNameTags plugin;
    private final ConfigManager configManager;
    private final NametagManager nametagManager;
    private final AnimationManager animationManager;
    private final PlayerDataManager playerDataManager;
    private final MessageManager messageManager;
    private final SoundManager soundManager;
    private final EffectManager effectManager;
    private final IntegrationManager integrations;
    private final DebugLogger logger;
    private final Map<GuiType, GuiDefinition> definitions = new EnumMap<>(GuiType.class);

    public GuiManager(
            KingdomNameTags plugin,
            ConfigManager configManager,
            NametagManager nametagManager,
            AnimationManager animationManager,
            PlayerDataManager playerDataManager,
            MessageManager messageManager,
            SoundManager soundManager,
            EffectManager effectManager,
            IntegrationManager integrations,
            DebugLogger logger
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.nametagManager = nametagManager;
        this.animationManager = animationManager;
        this.playerDataManager = playerDataManager;
        this.messageManager = messageManager;
        this.soundManager = soundManager;
        this.effectManager = effectManager;
        this.integrations = integrations;
        this.logger = logger;
    }

    public void load() {
        definitions.clear();
        FileConfiguration cfg = configManager.getGui();
        for (GuiType type : GuiType.values()) {
            ConfigurationSection menu = cfg.getConfigurationSection("menus." + type.getConfigKey());
            if (menu == null) {
                logger.warn("Missing menu section 'menus." + type.getConfigKey() + "' in gui.yml.");
                continue;
            }
            int size = normalizeSize(menu.getInt("size", 27));
            List<Integer> contentSlots = menu.getIntegerList("content-slots");
            Map<Integer, GuiElement> staticItems = new LinkedHashMap<>();

            ConfigurationSection itemsSection = menu.getConfigurationSection("items");
            if (itemsSection != null) {
                for (String id : itemsSection.getKeys(false)) {
                    ConfigurationSection item = itemsSection.getConfigurationSection(id);
                    if (item == null) {
                        continue;
                    }
                    int slot = item.getInt("slot", 0);
                    if (slot < 0 || slot >= size) {
                        continue;
                    }
                    GuiElement element = new GuiElement(
                            id,
                            slot,
                            item.getString("material", "STONE"),
                            item.getString("fallback-material", "PAPER"),
                            item.getString("name", id),
                            List.copyOf(item.getStringList("lore")),
                            item.getInt("custom-model-data", 0),
                            item.getString("sound", "gui-click"),
                            item.getString("permission", ""),
                            List.copyOf(item.getStringList("actions"))
                    );
                    staticItems.put(slot, element);
                }
            }

            GuiElement prevBtn = loadPaginationButton(menu.getConfigurationSection("pagination.previous"), "previous", "PREV_PAGE");
            GuiElement nextBtn = loadPaginationButton(menu.getConfigurationSection("pagination.next"), "next", "NEXT_PAGE");

            definitions.put(type, new GuiDefinition(
                    type,
                    menu.getString("title", type.name()),
                    size,
                    menu.getString("permission", ""),
                    menu.getString("open-sound", "gui-open"),
                    menu.getBoolean("filler.enabled", true),
                    menu.getString("filler.material", "GRAY_STAINED_GLASS_PANE"),
                    menu.getString("filler.name", " "),
                    List.copyOf(menu.getStringList("filler.lore")),
                    menu.getInt("filler.custom-model-data", 0),
                    List.copyOf(contentSlots),
                    prevBtn,
                    nextBtn,
                    staticItems
            ));
        }
        logger.info("Loaded " + definitions.size() + " GUI menu definition(s).");
    }

    public void open(Player player, GuiType type, int page) {
        GuiDefinition def = definitions.get(type);
        if (def == null) {
            messageManager.send(player, "general.error-occurred", Map.of("%error%", "GUI '" + type.getConfigKey() + "' is not configured in gui.yml"));
            return;
        }
        String perm = def.permission();
        if (!perm.isBlank() && !player.hasPermission(perm)) {
            messageManager.send(player, "general.no-permission", Map.of("%permission%", perm));
            soundManager.play(player, "error");
            return;
        }

        int safePage = Math.max(1, page);
        Map<String, String> placeholders = buildPlaceholders(player, safePage);
        Component title = TextUtil.parse(integrations.parsePlaceholders(player, TextUtil.applyReplacements(def.title(), placeholders), "gui"));
        GuiHolder holder = new GuiHolder(type, safePage);
        Inventory inventory = Bukkit.createInventory(holder, def.size(), title);
        holder.setInventory(inventory);

        if (def.fillerEnabled()) {
            ItemStack filler = createItem(
                    player,
                    def.fillerMaterial(),
                    "GRAY_STAINED_GLASS_PANE",
                    def.fillerName(),
                    def.fillerLore(),
                    def.fillerCustomModelData(),
                    placeholders
            );
            for (int i = 0; i < def.size(); i++) {
                inventory.setItem(i, filler);
            }
        }

        boolean hasNext = false;
        if (type == GuiType.NAMETAGS) {
            hasNext = populateNametags(player, holder, inventory, def, safePage, nametagManager.getSortedByPriority(), placeholders);
        } else if (type == GuiType.RANKS) {
            hasNext = populateNametags(player, holder, inventory, def, safePage, nametagManager.getRankNametags(), placeholders);
        } else if (type == GuiType.ANIMATIONS) {
            hasNext = populateAnimations(player, holder, inventory, def, safePage, new ArrayList<>(animationManager.getAll()), placeholders);
        }

        for (GuiElement item : def.staticItems().values()) {
            ItemStack stack = createItem(
                    player,
                    item.material(),
                    item.fallbackMaterial(),
                    item.name(),
                    item.lore(),
                    item.customModelData(),
                    placeholders
            );
            inventory.setItem(item.slot(), stack);
            holder.bindSlot(item.slot(), item.actions(), item.sound(), item.permission());
        }

        if (safePage > 1 && def.previousButton() != null && def.previousButton().slot() < def.size()) {
            GuiElement prev = def.previousButton();
            inventory.setItem(prev.slot(), createItem(player, prev.material(), prev.fallbackMaterial(), prev.name(), prev.lore(), prev.customModelData(), placeholders));
            holder.bindSlot(prev.slot(), prev.actions(), prev.sound(), prev.permission());
        }
        if (hasNext && def.nextButton() != null && def.nextButton().slot() < def.size()) {
            GuiElement next = def.nextButton();
            inventory.setItem(next.slot(), createItem(player, next.material(), next.fallbackMaterial(), next.name(), next.lore(), next.customModelData(), placeholders));
            holder.bindSlot(next.slot(), next.actions(), next.sound(), next.permission());
        }

        player.openInventory(inventory);
        soundManager.play(player, def.openSound());
    }

    public void handleClick(Player player, GuiHolder holder, int slot) {
        List<String> actions = holder.getActions(slot);
        if (actions.isEmpty()) {
            return;
        }
        String requiredPerm = holder.getPermission(slot);
        if (requiredPerm != null && !requiredPerm.isBlank() && !player.hasPermission(requiredPerm)) {
            messageManager.send(player, "general.no-permission", Map.of("%permission%", requiredPerm));
            soundManager.play(player, "error");
            return;
        }
        String clickSound = holder.getSound(slot);
        if (clickSound != null && !clickSound.isBlank()) {
            soundManager.play(player, clickSound);
        }

        for (String action : actions) {
            executeAction(player, holder, action);
        }
    }

    private void executeAction(Player player, GuiHolder holder, String rawAction) {
        String action = rawAction.trim();
        String upper = action.toUpperCase();

        switch (upper) {
            case "OPEN_MAIN" -> open(player, GuiType.MAIN, 1);
            case "OPEN_NAMETAGS" -> open(player, GuiType.NAMETAGS, 1);
            case "OPEN_RANKS" -> open(player, GuiType.RANKS, 1);
            case "OPEN_ANIMATIONS" -> open(player, GuiType.ANIMATIONS, 1);
            case "OPEN_PREVIEW" -> open(player, GuiType.PREVIEW, 1);
            case "OPEN_SETTINGS" -> open(player, GuiType.SETTINGS, 1);
            case "OPEN_ADMIN" -> open(player, GuiType.ADMIN, 1);
            case "CLOSE" -> player.closeInventory();
            case "PREV_PAGE" -> open(player, holder.getGuiType(), Math.max(1, holder.getPage() - 1));
            case "NEXT_PAGE" -> open(player, holder.getGuiType(), holder.getPage() + 1);
            case "TOGGLE_OWN" -> {
                PlayerSettings s = playerDataManager.get(player.getUniqueId());
                boolean next = !s.isOwnVisible();
                s.setOwnVisible(next);
                playerDataManager.saveAsync(s);
                nametagManager.updatePlayer(player);
                messageManager.send(player, next ? "commands.toggle-enabled" : "commands.toggle-disabled");
                soundManager.play(player, next ? "toggle-on" : "toggle-off");
                open(player, GuiType.SETTINGS, 1);
            }
            case "TOGGLE_OTHERS" -> {
                PlayerSettings s = playerDataManager.get(player.getUniqueId());
                boolean next = !s.isOthersVisible();
                s.setOthersVisible(next);
                playerDataManager.saveAsync(s);
                for (Player other : Bukkit.getOnlinePlayers()) {
                    if (!other.equals(player)) {
                        nametagManager.refreshViewerVisibility(other);
                    }
                }
                messageManager.send(player, next ? "commands.toggle-others-enabled" : "commands.toggle-others-disabled");
                soundManager.play(player, next ? "toggle-on" : "toggle-off");
                open(player, GuiType.SETTINGS, 1);
            }
            case "TOGGLE_BELOWNAME" -> {
                PlayerSettings s = playerDataManager.get(player.getUniqueId());
                boolean next = !s.isBelowNameVisible();
                s.setBelowNameVisible(next);
                playerDataManager.saveAsync(s);
                nametagManager.updatePlayer(player);
                messageManager.send(player, next ? "commands.toggle-belowname-enabled" : "commands.toggle-belowname-disabled");
                soundManager.play(player, next ? "toggle-on" : "toggle-off");
                open(player, GuiType.SETTINGS, 1);
            }
            case "CLEAR_NAMETAG" -> {
                PlayerSettings s = playerDataManager.get(player.getUniqueId());
                s.setSelectedNametagId(null);
                s.setAnimationOverrideId(null);
                playerDataManager.saveAsync(s);
                nametagManager.updatePlayer(player);
                effectManager.play(player, "nametag-remove");
                messageManager.send(player, "commands.remove-success");
                open(player, holder.getGuiType(), holder.getPage());
            }
            case "ADMIN_RELOAD" -> {
                String perm = configManager.getPermission("base.reload", "kingdomnametags.reload");
                if (!player.hasPermission(perm)) {
                    messageManager.send(player, "general.no-permission", Map.of("%permission%", perm));
                    return;
                }
                plugin.reloadPlugin(player);
                open(player, GuiType.ADMIN, 1);
            }
            case "ADMIN_VALIDATE" -> {
                List<String> warnings = ConfigValidator.validate(configManager);
                if (warnings.isEmpty()) {
                    messageManager.send(player, "commands.admin-validate-ok");
                } else {
                    messageManager.send(player, "commands.admin-validate-warnings", Map.of("%count%", String.valueOf(warnings.size())));
                    for (String warning : warnings) {
                        messageManager.send(player, "commands.admin-validate-entry", Map.of("%warning%", warning), false);
                    }
                }
            }
            case "ADMIN_TOGGLE_DEBUG" -> {
                boolean next = !logger.isEnabled();
                logger.setEnabled(next);
                configManager.getConfig().set("general.debug", next);
                configManager.save("config.yml");
                messageManager.send(player, next ? "commands.admin-debug-on" : "commands.admin-debug-off");
                open(player, GuiType.ADMIN, 1);
            }
            default -> {
                if (upper.startsWith("EQUIP:")) {
                    String tagId = action.substring(6).trim();
                    NametagDefinition def = nametagManager.get(tagId);
                    if (def == null) {
                        messageManager.send(player, "general.nametag-not-found", Map.of("%nametag%", tagId));
                        return;
                    }
                    if (!nametagManager.canUseNametag(player, def)) {
                        messageManager.send(player, "commands.set-locked", Map.of("%nametag%", def.id()));
                        soundManager.play(player, "error");
                        return;
                    }
                    PlayerSettings s = playerDataManager.get(player.getUniqueId());
                    s.setSelectedNametagId(def.id());
                    playerDataManager.saveAsync(s);
                    nametagManager.updatePlayer(player);
                    soundManager.play(player, "nametag-equip");
                    effectManager.play(player, "nametag-equip");
                    messageManager.send(player, "commands.set-success", Map.of("%nametag%", def.id()));
                    open(player, holder.getGuiType(), holder.getPage());
                } else if (upper.startsWith("ANIM:")) {
                    String animId = action.substring(5).trim();
                    PlayerSettings s = playerDataManager.get(player.getUniqueId());
                    if ("NONE".equalsIgnoreCase(animId)) {
                        s.setAnimationOverrideId(null);
                        playerDataManager.saveAsync(s);
                        nametagManager.updatePlayer(player);
                        open(player, GuiType.ANIMATIONS, holder.getPage());
                        return;
                    }
                    AnimationDefinition anim = animationManager.get(animId);
                    if (anim == null) {
                        messageManager.send(player, "general.animation-not-found", Map.of("%animation%", animId));
                        return;
                    }
                    if (!anim.permission().isBlank() && !player.hasPermission(anim.permission())) {
                        messageManager.send(player, "general.no-permission", Map.of("%permission%", anim.permission()));
                        soundManager.play(player, "error");
                        return;
                    }
                    s.setAnimationOverrideId(anim.id());
                    playerDataManager.saveAsync(s);
                    nametagManager.updatePlayer(player);
                    soundManager.play(player, "nametag-equip");
                    messageManager.send(player, "commands.admin-anim-set", Map.of("%player%", player.getName(), "%animation%", anim.id()));
                    open(player, GuiType.ANIMATIONS, holder.getPage());
                } else if (upper.startsWith("PREVIEW:")) {
                    String tagId = action.substring(8).trim();
                    NametagDefinition def = nametagManager.get(tagId);
                    if (def == null) {
                        def = nametagManager.resolveActiveNametag(player);
                    }
                    if (def != null) {
                        player.closeInventory();
                        nametagManager.startPreview(player, def);
                        effectManager.play(player, "preview-start");
                        soundManager.play(player, "preview-start");
                        int secs = configManager.getConfig().getInt("nametags.preview-duration-seconds", 10);
                        messageManager.send(player, "commands.preview-started", Map.of("%nametag%", def.id(), "%seconds%", String.valueOf(secs)));
                    }
                } else if (upper.startsWith("COMMAND:")) {
                    String cmd = action.substring(8).trim().replace("%player%", player.getName());
                    player.performCommand(cmd);
                } else if (upper.startsWith("CONSOLE:")) {
                    String cmd = action.substring(8).trim().replace("%player%", player.getName());
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                }
            }
        }
    }

    private boolean populateNametags(
            Player player,
            GuiHolder holder,
            Inventory inventory,
            GuiDefinition def,
            int page,
            List<NametagDefinition> tags,
            Map<String, String> basePlaceholders
    ) {
        List<Integer> slots = def.contentSlots();
        if (slots.isEmpty()) {
            return false;
        }
        int start = (page - 1) * slots.size();
        int end = Math.min(tags.size(), start + slots.size());
        NametagDefinition active = nametagManager.resolveActiveNametag(player);

        for (int i = start; i < end; i++) {
            NametagDefinition tag = tags.get(i);
            int slot = slots.get(i - start);
            boolean unlocked = nametagManager.canUseNametag(player, tag);
            boolean isActive = active != null && active.id().equalsIgnoreCase(tag.id());
            List<String> lore = new ArrayList<>(tag.lore());
            lore.add("");
            lore.add(isActive ? "<gold>Currently active</gold>" : (unlocked ? "<green>Click to equip</green>" : "<red>Locked</red>"));

            ItemStack stack = createItem(
                    player,
                    tag.icon(),
                    "NAME_TAG",
                    tag.displayName(),
                    lore,
                    tag.customModelData(),
                    basePlaceholders
            );
            inventory.setItem(slot, stack);
            holder.bindSlot(slot, List.of("EQUIP:" + tag.id()), unlocked ? "nametag-equip" : "error", "");
        }
        return end < tags.size();
    }

    private boolean populateAnimations(
            Player player,
            GuiHolder holder,
            Inventory inventory,
            GuiDefinition def,
            int page,
            List<AnimationDefinition> animations,
            Map<String, String> basePlaceholders
    ) {
        List<Integer> slots = def.contentSlots();
        if (slots.isEmpty()) {
            return false;
        }
        int start = (page - 1) * slots.size();
        int end = Math.min(animations.size(), start + slots.size());
        PlayerSettings settings = playerDataManager.get(player.getUniqueId());

        for (int i = start; i < end; i++) {
            AnimationDefinition anim = animations.get(i);
            int slot = slots.get(i - start);
            boolean allowed = anim.permission().isBlank() || player.hasPermission(anim.permission());
            boolean isSelected = anim.id().equalsIgnoreCase(settings.getAnimationOverrideId());
            List<String> lore = new ArrayList<>(anim.lore());
            lore.add("");
            lore.add(isSelected ? "<gold>Active override (click to reset)</gold>" : (allowed ? "<green>Click to apply</green>" : "<red>No permission</red>"));

            ItemStack stack = createItem(
                    player,
                    anim.icon(),
                    "NETHER_STAR",
                    anim.displayName(),
                    lore,
                    0,
                    basePlaceholders
            );
            inventory.setItem(slot, stack);
            String action = isSelected ? "ANIM:NONE" : "ANIM:" + anim.id();
            holder.bindSlot(slot, List.of(action), allowed ? "gui-click" : "error", "");
        }
        return end < animations.size();
    }

    private ItemStack createItem(
            Player player,
            String materialName,
            String fallbackName,
            String rawName,
            List<String> rawLore,
            int customModelData,
            Map<String, String> placeholders
    ) {
        Material mat = MaterialUtil.resolve(materialName, fallbackName, Material.PAPER);
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            String formattedName = integrations.parsePlaceholders(player, TextUtil.applyReplacements(rawName, placeholders), "gui");
            meta.displayName(TextUtil.parse(formattedName));
            if (rawLore != null && !rawLore.isEmpty()) {
                List<Component> loreComponents = new ArrayList<>();
                for (String line : rawLore) {
                    String parsed = integrations.parsePlaceholders(player, TextUtil.applyReplacements(line, placeholders), "gui");
                    loreComponents.add(TextUtil.parse(parsed));
                }
                meta.lore(loreComponents);
            }
            if (customModelData > 0) {
                meta.setCustomModelData(customModelData);
            }
            if (meta instanceof SkullMeta skullMeta) {
                skullMeta.setOwningPlayer(player);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Map<String, String> buildPlaceholders(Player player, int page) {
        PlayerSettings settings = playerDataManager.get(player.getUniqueId());
        NametagDefinition active = nametagManager.resolveActiveNametag(player);
        String activeId = active == null ? "none" : active.id();
        String activePreview = active == null ? player.getName() : TextUtil.toLegacy(nametagManager.buildPreviewComponent(player, active));
        String activeSource = nametagManager.describeSource(player, active);
        String activeAnim = settings.getAnimationOverrideId() == null ? "Default" : settings.getAnimationOverrideId();

        Map<String, String> map = new LinkedHashMap<>();
        map.put("%player%", player.getName());
        map.put("%page%", String.valueOf(page));
        map.put("%active_tag%", activeId);
        map.put("%active_preview%", activePreview);
        map.put("%active_source%", activeSource);
        map.put("%active_animation%", activeAnim);
        map.put("%own_visible%", settings.isOwnVisible() ? "Enabled" : "Hidden");
        map.put("%others_visible%", settings.isOthersVisible() ? "Enabled" : "Hidden");
        map.put("%belowname_visible%", settings.isBelowNameVisible() ? "Enabled" : "Hidden");
        map.put("%debug_mode%", logger.isEnabled() ? "Enabled" : "Disabled");
        return map;
    }

    private GuiElement loadPaginationButton(ConfigurationSection section, String id, String action) {
        if (section == null) {
            return null;
        }
        return new GuiElement(
                id,
                section.getInt("slot", 45),
                section.getString("material", "ARROW"),
                "ARROW",
                section.getString("name", id),
                List.copyOf(section.getStringList("lore")),
                section.getInt("custom-model-data", 0),
                section.getString("sound", "gui-page"),
                "",
                List.of(action)
        );
    }

    private int normalizeSize(int raw) {
        int clamped = Math.max(9, Math.min(54, raw));
        int rem = clamped % 9;
        return rem == 0 ? clamped : Math.min(54, clamped + (9 - rem));
    }
}

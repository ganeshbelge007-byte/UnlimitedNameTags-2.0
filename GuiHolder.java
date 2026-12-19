package com.kingdom.nametags.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom InventoryHolder carrying menu type, current page, and slot action bindings.
 */
public final class GuiHolder implements InventoryHolder {

    private final GuiType guiType;
    private final int page;
    private final Map<Integer, List<String>> slotActions = new HashMap<>();
    private final Map<Integer, String> slotSounds = new HashMap<>();
    private final Map<Integer, String> slotPermissions = new HashMap<>();
    private Inventory inventory;

    public GuiHolder(GuiType guiType, int page) {
        this.guiType = guiType;
        this.page = page;
    }

    public GuiType getGuiType() {
        return guiType;
    }

    public int getPage() {
        return page;
    }

    public void bindSlot(int slot, List<String> actions, String sound, String permission) {
        slotActions.put(slot, actions);
        if (sound != null && !sound.isBlank()) {
            slotSounds.put(slot, sound);
        }
        if (permission != null && !permission.isBlank()) {
            slotPermissions.put(slot, permission);
        }
    }

    public List<String> getActions(int slot) {
        return slotActions.getOrDefault(slot, List.of());
    }

    public String getSound(int slot) {
        return slotSounds.get(slot);
    }

    public String getPermission(int slot) {
        return slotPermissions.get(slot);
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}

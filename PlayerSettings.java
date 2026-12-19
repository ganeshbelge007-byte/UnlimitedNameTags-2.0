package com.kingdom.nametags.utils;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Holds persistent per-player nametag preferences and unlocks.
 */
public final class PlayerSettings {

    private final UUID uniqueId;
    private String selectedNametagId;
    private String animationOverrideId;
    private boolean ownVisible;
    private boolean othersVisible;
    private boolean belowNameVisible;
    private final Set<String> unlockedNametags;
    private boolean dirty;

    public PlayerSettings(UUID uniqueId) {
        this.uniqueId = uniqueId;
        this.selectedNametagId = null;
        this.animationOverrideId = null;
        this.ownVisible = true;
        this.othersVisible = true;
        this.belowNameVisible = true;
        this.unlockedNametags = new HashSet<>();
        this.dirty = false;
    }

    public UUID getUniqueId() {
        return uniqueId;
    }

    public String getSelectedNametagId() {
        return selectedNametagId;
    }

    public void setSelectedNametagId(String selectedNametagId) {
        this.selectedNametagId = (selectedNametagId == null || selectedNametagId.isBlank()) ? null : selectedNametagId.toLowerCase();
        this.dirty = true;
    }

    public String getAnimationOverrideId() {
        return animationOverrideId;
    }

    public void setAnimationOverrideId(String animationOverrideId) {
        this.animationOverrideId = (animationOverrideId == null || animationOverrideId.isBlank()) ? null : animationOverrideId.toLowerCase();
        this.dirty = true;
    }

    public boolean isOwnVisible() {
        return ownVisible;
    }

    public void setOwnVisible(boolean ownVisible) {
        this.ownVisible = ownVisible;
        this.dirty = true;
    }

    public boolean isOthersVisible() {
        return othersVisible;
    }

    public void setOthersVisible(boolean othersVisible) {
        this.othersVisible = othersVisible;
        this.dirty = true;
    }

    public boolean isBelowNameVisible() {
        return belowNameVisible;
    }

    public void setBelowNameVisible(boolean belowNameVisible) {
        this.belowNameVisible = belowNameVisible;
        this.dirty = true;
    }

    public Set<String> getUnlockedNametags() {
        return Collections.unmodifiableSet(unlockedNametags);
    }

    public boolean hasUnlocked(String nametagId) {
        return nametagId != null && unlockedNametags.contains(nametagId.toLowerCase());
    }

    public boolean addUnlock(String nametagId) {
        if (nametagId == null || nametagId.isBlank()) {
            return false;
        }
        boolean added = unlockedNametags.add(nametagId.toLowerCase());
        if (added) {
            this.dirty = true;
        }
        return added;
    }

    public void setUnlockedNametags(Set<String> ids) {
        this.unlockedNametags.clear();
        if (ids != null) {
            for (String id : ids) {
                if (id != null && !id.isBlank()) {
                    this.unlockedNametags.add(id.toLowerCase());
                }
            }
        }
    }

    public void clearAll() {
        this.selectedNametagId = null;
        this.animationOverrideId = null;
        this.ownVisible = true;
        this.othersVisible = true;
        this.belowNameVisible = true;
        this.unlockedNametags.clear();
        this.dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markClean() {
        this.dirty = false;
    }
}

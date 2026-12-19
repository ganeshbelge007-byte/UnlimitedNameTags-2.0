package com.kingdom.nametags.gui;

/**
 * Available inventory GUI screens configured in gui.yml.
 */
public enum GuiType {
    MAIN("main"),
    NAMETAGS("nametags"),
    RANKS("ranks"),
    ANIMATIONS("animations"),
    PREVIEW("preview"),
    SETTINGS("settings"),
    ADMIN("admin");

    private final String configKey;

    GuiType(String configKey) {
        this.configKey = configKey;
    }

    public String getConfigKey() {
        return configKey;
    }
}

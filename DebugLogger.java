package com.kingdom.nametags.utils;

import java.util.logging.Logger;

/**
 * Lightweight debug logger controlled by config.yml general.debug and /nametag admin debug.
 */
public final class DebugLogger {

    private final Logger logger;
    private volatile boolean enabled;

    public DebugLogger(Logger logger, boolean enabled) {
        this.logger = logger;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void debug(String message) {
        if (enabled) {
            logger.info("[DEBUG] " + message);
        }
    }

    public void info(String message) {
        logger.info(message);
    }

    public void warn(String message) {
        logger.warning(message);
    }

    public void error(String message, Throwable throwable) {
        logger.severe(message + (throwable != null ? ": " + throwable.getMessage() : ""));
    }
}

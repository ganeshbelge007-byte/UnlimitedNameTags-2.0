package com.kingdom.nametags.utils;

import java.util.Locale;

/**
 * Human-readable duration and compact currency formatting utilities.
 */
public final class TimeUtil {

    private TimeUtil() {
    }

    public static String formatPlaytimeTicks(long ticks) {
        long totalSeconds = Math.max(0L, ticks / 20L);
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;

        if (days > 0) {
            return days + "d " + hours + "h";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return minutes + "m";
    }

    public static String formatCompactNumber(double value, int decimals) {
        double abs = Math.abs(value);
        String fmt = "%." + Math.max(0, decimals) + "f";
        if (abs >= 1_000_000_000.0) {
            return String.format(Locale.US, fmt + "B", value / 1_000_000_000.0);
        }
        if (abs >= 1_000_000.0) {
            return String.format(Locale.US, fmt + "M", value / 1_000_000.0);
        }
        if (abs >= 1_000.0) {
            return String.format(Locale.US, fmt + "K", value / 1_000.0);
        }
        return String.format(Locale.US, fmt, value);
    }
}

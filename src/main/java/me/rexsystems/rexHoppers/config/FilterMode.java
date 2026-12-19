package me.rexsystems.rexHoppers.config;

import java.util.Locale;

public enum FilterMode {
    /** Everything is taken. */
    OFF,
    /** Only listed items are taken. */
    WHITELIST,
    /** Everything except listed items is taken. */
    BLACKLIST;

    public FilterMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static FilterMode parse(String value, FilterMode fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}

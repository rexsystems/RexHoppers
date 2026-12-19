package me.rexsystems.rexHoppers.config;

import java.util.Locale;

/** Where a hopper picks items up from, besides its own top face. */
public enum CollectMode {
    /** Only what a vanilla hopper would get. */
    NONE,
    /** The whole chunk the hopper is in. */
    CHUNK,
    /** A sphere around the hopper, size set by the level's {@code radius}. */
    RADIUS;

    public static CollectMode parse(String value, CollectMode fallback) {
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

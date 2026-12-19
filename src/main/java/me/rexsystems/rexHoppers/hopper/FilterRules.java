package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.config.FilterMode;

import java.util.Collection;

public final class FilterRules {

    private FilterRules() {
    }

    public static boolean accepts(FilterMode mode, Collection<String> entries, String material) {
        if (mode == null || mode == FilterMode.OFF) {
            return true;
        }
        boolean listed = material != null && entries.contains(material);
        return mode == FilterMode.WHITELIST ? listed : !listed;
    }
}

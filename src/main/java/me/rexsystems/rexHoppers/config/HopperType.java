package me.rexsystems.rexHoppers.config;

import java.util.Collections;
import java.util.List;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;

/** A kind of hopper from {@code hoppers.yml}. */
public record HopperType(
        String id,
        String displayName,
        List<String> lore,
        String material,
        boolean glow,
        CollectMode collect,
        Set<CaptureSource> capture,
        int perChunkLimit,
        FilterMode defaultFilterMode,
        List<String> defaultFilter,
        NavigableMap<Integer, LevelSpec> levels
) {

    public HopperType {
        lore = lore == null ? List.of() : List.copyOf(lore);
        defaultFilter = defaultFilter == null ? List.of() : List.copyOf(defaultFilter);
        capture = capture == null ? Set.of() : Set.copyOf(capture);
        levels = Collections.unmodifiableNavigableMap(new TreeMap<>(levels));
        if (levels.isEmpty()) {
            throw new IllegalArgumentException("Hopper type " + id + " has no levels");
        }
    }

    public int maxLevel() {
        return levels.lastKey();
    }

    /** The spec for a level, clamped into the levels that exist. */
    public LevelSpec level(int level) {
        Integer key = levels.floorKey(level);
        if (key == null) {
            key = levels.firstKey();
        }
        return levels.get(key);
    }

    public LevelSpec next(int level) {
        Integer key = levels.higherKey(level);
        return key == null ? null : levels.get(key);
    }

    public boolean collects() {
        return collect != CollectMode.NONE;
    }

    public boolean captures(CaptureSource source) {
        return collect != CollectMode.NONE && capture.contains(source);
    }
}

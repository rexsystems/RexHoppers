package me.rexsystems.rexHoppers.config;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Ways a collecting hopper takes items. Captured items go straight into storage and never
 * exist as dropped entities, which is what keeps big farms cheap.
 */
public enum CaptureSource {
    /** Any item that appears in the area: farms, dispensers, explosions, block drops. */
    ITEM_SPAWN,
    /** Drops of mobs that die in the area, before they hit the ground. Players are never included. */
    MOB_DEATH,
    /** Drops of blocks broken in the area. */
    BLOCK_BREAK;

    public static Set<CaptureSource> parse(List<String> values) {
        EnumSet<CaptureSource> set = EnumSet.noneOf(CaptureSource.class);
        if (values == null) {
            return set;
        }
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String clean = value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
            if (clean.equals("ALL")) {
                return EnumSet.allOf(CaptureSource.class);
            }
            try {
                set.add(valueOf(clean));
            } catch (IllegalArgumentException ignored) {
                // Unknown names are skipped; ConfigManager warns about them.
            }
        }
        return set;
    }
}

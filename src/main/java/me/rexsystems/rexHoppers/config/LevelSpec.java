package me.rexsystems.rexHoppers.config;

import org.bukkit.configuration.ConfigurationSection;

/** What one level of a hopper type can do. Missing keys copy the level below. */
public record LevelSpec(
        int level,
        int transferAmount,
        int transferInterval,
        long storage,
        int links,
        int linkRange,
        int filterSlots,
        int radius,
        double sellMultiplier,
        boolean autoSell,
        boolean autoSmelt,
        boolean xp,
        boolean pull,
        Cost cost
) {

    public static final LevelSpec BASE = new LevelSpec(1, 1, 8, 320L, 0, 16, 0, 0, 1.0D,
            false, false, false, true, Cost.FREE);

    public LevelSpec {
        level = Math.max(1, level);
        transferAmount = Math.max(0, transferAmount);
        transferInterval = Math.max(1, transferInterval);
        storage = Math.max(0L, storage);
        links = Math.max(0, links);
        linkRange = Math.max(1, linkRange);
        filterSlots = Math.max(0, Math.min(36, filterSlots));
        radius = Math.max(0, Math.min(32, radius));
        sellMultiplier = Math.max(0D, sellMultiplier);
        cost = cost == null ? Cost.FREE : cost;
    }

    /** Reads one level; anything not set is taken from {@code below}. Cost is never inherited. */
    public static LevelSpec read(int level, ConfigurationSection section, LevelSpec below) {
        LevelSpec base = below == null ? BASE : below;
        if (section == null) {
            return new LevelSpec(level, base.transferAmount, base.transferInterval, base.storage, base.links,
                    base.linkRange, base.filterSlots, base.radius, base.sellMultiplier, base.autoSell,
                    base.autoSmelt, base.xp, base.pull, Cost.FREE);
        }
        return new LevelSpec(
                level,
                section.getInt("transfer-amount", base.transferAmount),
                section.getInt("transfer-interval", base.transferInterval),
                section.getLong("storage", base.storage),
                section.getInt("links", base.links),
                section.getInt("link-range", base.linkRange),
                section.getInt("filter-slots", base.filterSlots),
                section.getInt("radius", base.radius),
                section.getDouble("sell-multiplier", base.sellMultiplier),
                section.getBoolean("auto-sell", base.autoSell),
                section.getBoolean("auto-smelt", base.autoSmelt),
                section.getBoolean("xp", base.xp),
                section.getBoolean("pull", base.pull),
                Cost.read(section, "cost"));
    }

    /** Items moved per second, for menus. */
    public double itemsPerSecond() {
        return transferAmount * 20.0D / transferInterval;
    }
}

package me.rexsystems.rexHoppers.api;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Entry point for other plugins. Events live in {@code me.rexsystems.rexHoppers.api.event}.
 * Reading is safe from any thread; anything that touches blocks must run on the hopper's region.
 */
public final class RexHoppersAPI {

    private RexHoppersAPI() {
    }

    private static RexHoppers plugin() {
        RexHoppers instance = RexHoppers.instance();
        if (instance == null) {
            throw new IllegalStateException("RexHoppers is not enabled");
        }
        return instance;
    }

    /** The hopper at a block, or null. */
    public static RexHopper getHopper(Location location) {
        return location == null || location.getWorld() == null ? null : plugin().hoppers().at(BlockPos.of(location));
    }

    public static List<RexHopper> getHoppers(UUID owner) {
        return plugin().hoppers().owned(owner);
    }

    public static Collection<RexHopper> getAllHoppers() {
        return plugin().hoppers().all();
    }

    public static Set<String> getTypes() {
        return plugin().settings().types.keySet();
    }

    /** A hopper item of a type and level, or null for an unknown type. */
    public static ItemStack createItem(String type, int level, int amount) {
        HopperType hopperType = plugin().settings().type(type);
        return hopperType == null ? null : plugin().items().create(plugin().settings(), hopperType, level, amount);
    }

    /** Type id of a hopper item, or null when the item is not one. */
    public static String getItemType(ItemStack item) {
        return plugin().items().type(item);
    }

    /** Puts items into a hopper's storage, following its filter. Returns how many were taken. */
    public static int insert(RexHopper hopper, ItemStack item) {
        return plugin().service().offer(hopper, item, true);
    }
}

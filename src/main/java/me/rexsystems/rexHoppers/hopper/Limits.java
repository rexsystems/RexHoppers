package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.util.Messages;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.util.ArrayList;
import java.util.List;

public final class Limits {

    public static final int UNLIMITED = -1;

    private final RexHoppers plugin;

    public Limits(RexHoppers plugin) {
        this.plugin = plugin;
    }

    /** Total hoppers this player may own; -1 for no limit. */
    public int total(Player player) {
        if (player.hasPermission("rexhoppers.limit.unlimited")) {
            return UNLIMITED;
        }
        return resolve(plugin.settings().limitDefault, granted(player), "rexhoppers.limit.");
    }

    /** Hoppers of one type this player may own; -1 for no limit, -2 when the type has no own limit. */
    public int perType(Player player, String type) {
        if (player.hasPermission("rexhoppers.limit.unlimited")) {
            return UNLIMITED;
        }
        return resolve(plugin.settings().typeLimit(type), granted(player), "rexhoppers.limit." + type + ".");
    }

    private static List<String> granted(Player player) {
        List<String> result = new ArrayList<>();
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (info.getValue() && info.getPermission().startsWith("rexhoppers.limit.")) {
                result.add(info.getPermission());
            }
        }
        return result;
    }

    /**
     * The highest number among granted {@code prefix<number>} permissions, or {@code base} when
     * none is granted. {@code prefix unlimited} gives -1. A base of -1 stays unlimited.
     */
    public static int resolve(int base, Iterable<String> granted, String prefix) {
        if (base == UNLIMITED) {
            return UNLIMITED;
        }
        int best = Integer.MIN_VALUE;
        for (String permission : granted) {
            if (!permission.startsWith(prefix)) {
                continue;
            }
            String rest = permission.substring(prefix.length());
            if (rest.equalsIgnoreCase("unlimited")) {
                return UNLIMITED;
            }
            if (rest.isEmpty() || !rest.chars().allMatch(Character::isDigit) || rest.length() > 9) {
                continue;
            }
            best = Math.max(best, Integer.parseInt(rest));
        }
        return best == Integer.MIN_VALUE ? base : best;
    }

    /** A filled-in message saying why the player cannot place here, or null when they can. */
    public String checkPlace(Player player, HopperType type, BlockPos pos) {
        Settings settings = plugin.settings();
        HopperManager hoppers = plugin.hoppers();
        if (type.perChunkLimit() > 0
                && hoppers.countInChunk(pos.world(), pos.chunkKey(), type.id()) >= type.perChunkLimit()
                && !player.hasPermission("rexhoppers.bypass")) {
            return Messages.fill(settings.message("chunk-limit-reached"),
                    Messages.vars("limit", type.perChunkLimit(), "type", type.displayName()));
        }
        int total = total(player);
        int owned = hoppers.countOwned(player.getUniqueId(), null);
        if (total != UNLIMITED && owned >= total) {
            return Messages.fill(settings.message("limit-reached"), Messages.vars("count", owned, "limit", total));
        }
        int typeLimit = perType(player, type.id());
        if (typeLimit >= 0) {
            int ofType = hoppers.countOwned(player.getUniqueId(), type.id());
            if (ofType >= typeLimit) {
                return Messages.fill(settings.message("type-limit-reached"),
                        Messages.vars("count", ofType, "limit", typeLimit, "type", type.displayName()));
            }
        }
        return null;
    }
}

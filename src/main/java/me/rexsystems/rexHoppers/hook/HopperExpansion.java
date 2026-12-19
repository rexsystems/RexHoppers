package me.rexsystems.rexHoppers.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.hopper.Limits;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/**
 * <ul>
 *     <li>{@code %rexhoppers_count%} / {@code %rexhoppers_count_<type>%} - hoppers the player owns</li>
 *     <li>{@code %rexhoppers_limit%} / {@code %rexhoppers_limit_<type>%} - how many they may own (∞ for no limit)</li>
 *     <li>{@code %rexhoppers_stored%} - items in all their hoppers' storage</li>
 *     <li>{@code %rexhoppers_earned%} / {@code %rexhoppers_earned_raw%} - money their hoppers ever made</li>
 *     <li>{@code %rexhoppers_sold%} - items their hoppers ever sold</li>
 * </ul>
 */
public final class HopperExpansion extends PlaceholderExpansion {

    private final RexHoppers plugin;

    public HopperExpansion(RexHoppers plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "rexhoppers";
    }

    @Override
    public String getAuthor() {
        return "RexSystems";
    }

    @Override
    @SuppressWarnings("deprecation")
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null) {
            return "";
        }
        String key = params.toLowerCase(Locale.ROOT);
        List<RexHopper> owned = plugin.hoppers().owned(player.getUniqueId());
        if (key.equals("count")) {
            return String.valueOf(owned.size());
        }
        if (key.startsWith("count_")) {
            String type = key.substring("count_".length());
            return String.valueOf(owned.stream().filter(hopper -> type.equals(hopper.type())).count());
        }
        if (key.equals("limit") || key.startsWith("limit_")) {
            Player online = player.getPlayer();
            if (online == null) {
                return "";
            }
            int limit = key.equals("limit") ? plugin.limits().total(online)
                    : plugin.limits().perType(online, key.substring("limit_".length()));
            return limit == Limits.UNLIMITED || limit == -2 ? "∞" : String.valueOf(limit);
        }
        if (key.equals("stored")) {
            long total = 0;
            for (RexHopper hopper : owned) {
                synchronized (hopper.lock()) {
                    total += hopper.storage().total();
                }
            }
            return plugin.settings().number(total);
        }
        if (key.equals("earned") || key.equals("earned_raw")) {
            double total = 0;
            for (RexHopper hopper : owned) {
                total += hopper.earned();
            }
            return key.equals("earned") ? plugin.settings().money(total) : String.format(Locale.US, "%.2f", total);
        }
        if (key.equals("sold")) {
            long total = 0;
            for (RexHopper hopper : owned) {
                total += hopper.sold();
            }
            return plugin.settings().number(total);
        }
        return null;
    }
}

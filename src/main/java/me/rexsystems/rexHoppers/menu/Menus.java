package me.rexsystems.rexHoppers.menu;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.CollectMode;
import me.rexsystems.rexHoppers.config.Cost;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.ItemKeys;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import me.rexsystems.rexHoppers.util.Numbers;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Opens menus, redraws open ones, and builds the placeholder values they share. */
public final class Menus {

    private final RexHoppers plugin;

    public Menus(RexHoppers plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player player, RexHopper hopper) {
        new MainMenu(plugin, player, hopper).open();
    }

    /** Redraws live menus once a second, each on its viewer's own thread. */
    public void refreshOpen() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            SchedulerUtils.runForPlayer(plugin, player, () -> {
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu && menu.live()) {
                    menu.refresh();
                }
            });
        }
    }

    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            SchedulerUtils.runForPlayer(plugin, player, () -> {
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                    player.closeInventory();
                }
            });
        }
    }

    public static Map<String, String> values(RexHoppers plugin, RexHopper hopper) {
        Settings settings = plugin.settings();
        HopperType type = settings.type(hopper.type());
        LevelSpec spec = type == null ? LevelSpec.BASE : type.level(hopper.level());
        long stored;
        long capacity;
        int kinds;
        synchronized (hopper.lock()) {
            stored = hopper.storage().total();
            capacity = hopper.storage().capacity();
            kinds = hopper.storage().kinds();
        }
        int percent = capacity <= 0 ? 0 : (int) Math.min(100, stored * 100 / capacity);
        Map<String, String> values = Messages.vars(
                "type", type == null ? hopper.type() : type.displayName(),
                "level", hopper.level(),
                "max_level", type == null ? hopper.level() : type.maxLevel(),
                "owner", hopper.ownerName(),
                "location", hopper.pos().pretty(),
                "stored", settings.number(stored),
                "capacity", settings.number(capacity),
                "percent", percent,
                "kinds", kinds,
                "speed", speed(spec),
                "links", hopper.links().size(),
                "max_links", spec.links(),
                "link_range", spec.linkRange(),
                "collected", settings.number(hopper.collected()),
                "sold", settings.number(hopper.sold()),
                "earned", settings.money(hopper.earned()),
                "filter_mode", hopper.filterMode().name(),
                "filter_count", hopper.filter().size(),
                "void_count", hopper.voidList().size(),
                "filter_slots", spec.filterSlots(),
                "xp", settings.number(hopper.xp()),
                "interval", Numbers.duration(settings.sellIntervalSeconds),
                "multiplier", trim(spec.sellMultiplier()),
                "radius", spec.radius());
        if (type != null && type.collect() == CollectMode.RADIUS) {
            values.put("area", Messages.fill(settings.text("area-radius", "a {radius} block radius"), values));
        } else {
            values.put("area", settings.text("area-chunk", "this chunk"));
        }
        return values;
    }

    static String speed(LevelSpec spec) {
        double value = spec.itemsPerSecond();
        return value == Math.floor(value) ? String.valueOf((long) value) : String.format(Locale.US, "%.1f", value);
    }

    static String trim(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.format(Locale.US, "%.2f", value);
    }

    public static String state(Settings settings, boolean on) {
        return settings.text(on ? "state-on" : "state-off", on ? "<green>ON" : "<red>OFF");
    }

    public static String word(Settings settings, boolean on) {
        return settings.text(on ? "word-on" : "word-off", on ? "on" : "off");
    }

    /** "<lang:...>" for plain items, the item's own name for items that have one. */
    public static String itemName(ItemStack item) {
        if (item == null) {
            return "?";
        }
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().serialize(item.getItemMeta().displayName());
        }
        return "<lang:" + item.getType().translationKey() + ">";
    }

    public static String itemName(String key) {
        ItemStack prototype = ItemKeys.prototype(key);
        return prototype == null ? "?" : itemName(prototype);
    }

    public static String materialName(String material) {
        Material type = Material.matchMaterial(material);
        return type == null ? material : "<lang:" + type.translationKey() + ">";
    }

    public static String cost(Settings settings, Cost cost) {
        if (cost.isFree()) {
            return settings.text("free", "<green>free");
        }
        List<String> parts = new ArrayList<>();
        if (cost.hasMoney()) {
            parts.add(Messages.fill(settings.text("cost-money", "<green>{money}"),
                    Messages.vars("money", settings.money(cost.money().doubleValue()))));
        }
        if (cost.xpLevels() > 0) {
            parts.add(Messages.fill(settings.text("cost-xp", "<aqua>{levels} XP levels"), Messages.vars("levels", cost.xpLevels())));
        }
        if (cost.hasItems()) {
            parts.add(Messages.fill(settings.text("cost-items", "<white>{amount}x {item}"),
                    Messages.vars("amount", cost.itemAmount(), "item", materialName(cost.itemMaterial()))));
        }
        return String.join(settings.text("cost-separator", "<gray>, "), parts);
    }

    /** Lines describing what the next level changes. */
    public static String changes(Settings settings, HopperType type, LevelSpec from, LevelSpec to) {
        List<String> lines = new ArrayList<>();
        change(settings, lines, "stat-speed", speed(from) + "/s", speed(to) + "/s");
        change(settings, lines, "stat-storage", settings.number(from.storage()), settings.number(to.storage()));
        change(settings, lines, "stat-links", String.valueOf(from.links()), String.valueOf(to.links()));
        change(settings, lines, "stat-range", String.valueOf(from.linkRange()), String.valueOf(to.linkRange()));
        change(settings, lines, "stat-filter", String.valueOf(from.filterSlots()), String.valueOf(to.filterSlots()));
        if (type.collect() == CollectMode.RADIUS) {
            change(settings, lines, "stat-radius", String.valueOf(from.radius()), String.valueOf(to.radius()));
        }
        change(settings, lines, "stat-multiplier", "x" + trim(from.sellMultiplier()), "x" + trim(to.sellMultiplier()));
        unlock(settings, lines, "unlock-auto-sell", from.autoSell(), to.autoSell());
        unlock(settings, lines, "unlock-auto-smelt", from.autoSmelt(), to.autoSmelt());
        unlock(settings, lines, "unlock-xp", from.xp(), to.xp());
        unlock(settings, lines, "unlock-pull", from.pull(), to.pull());
        return String.join("\n", lines);
    }

    private static void change(Settings settings, List<String> lines, String nameKey, String from, String to) {
        if (from.equals(to)) {
            return;
        }
        lines.add(Messages.fill(settings.text("change-line", "<gray>{name}: <white>{from} <dark_gray>→ <green>{to}"),
                Messages.vars("name", settings.text(nameKey, nameKey), "from", from, "to", to)));
    }

    private static void unlock(Settings settings, List<String> lines, String nameKey, boolean before, boolean after) {
        if (!before && after) {
            lines.add(Messages.fill(settings.text("change-unlock", "<green>+ {name}"),
                    Messages.vars("name", settings.text(nameKey, nameKey))));
        }
    }

    public static String trustedList(Settings settings, RexHopper hopper) {
        List<String> names = new ArrayList<>();
        for (UUID id : hopper.trusted()) {
            OfflinePlayer player = Bukkit.getOfflinePlayer(id);
            names.add("<dark_gray> • <white>" + (player.getName() == null ? id.toString().substring(0, 8) : player.getName()));
        }
        if (names.isEmpty()) {
            return settings.text("nobody", "<dark_gray>nobody yet");
        }
        return String.join("\n", names);
    }
}

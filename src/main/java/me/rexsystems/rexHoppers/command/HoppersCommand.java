package me.rexsystems.rexHoppers.command;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.Limits;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.menu.Menus;
import me.rexsystems.rexHoppers.util.Messages;
import me.rexsystems.rexHoppers.util.Numbers;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import me.rexsystems.rexHoppers.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class HoppersCommand implements TabExecutor {

    private static final List<String> PLAYER = List.of("help", "list", "limits", "trust", "untrust", "cancel");
    private static final List<String> ADMIN = List.of("give", "info", "open", "setlevel", "remove", "stats", "reload");

    private final RexHoppers plugin;

    public HoppersCommand(RexHoppers plugin) {
        this.plugin = plugin;
    }

    private Settings settings() {
        return plugin.settings();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        boolean admin = sender.hasPermission("rexhoppers.admin");
        if (ADMIN.contains(sub) && !admin) {
            Messages.send(sender, settings(), "no-permission");
            return true;
        }
        if (!sender.hasPermission("rexhoppers.use") && !admin) {
            Messages.send(sender, settings(), "no-permission");
            return true;
        }
        switch (sub) {
            case "give" -> give(sender, args);
            case "list" -> list(sender, args, admin);
            case "limits" -> limits(sender);
            case "trust" -> trust(sender, args, true);
            case "untrust" -> trust(sender, args, false);
            case "cancel" -> cancel(sender);
            case "info" -> info(sender);
            case "open" -> open(sender);
            case "setlevel" -> setLevel(sender, args);
            case "remove" -> remove(sender);
            case "stats" -> stats(sender);
            case "reload" -> reload(sender);
            default -> help(sender, admin);
        }
        return true;
    }

    private void help(CommandSender sender, boolean admin) {
        for (String line : settings().help) {
            sender.sendMessage(TextParser.parse(line));
        }
        if (admin) {
            for (String line : settings().adminHelp) {
                sender.sendMessage(TextParser.parse(line));
            }
        }
    }

    private void give(CommandSender sender, String[] args) {
        Settings settings = settings();
        if (args.length < 3) {
            sender.sendMessage(TextParser.parse("<red>/rh give <player> <type> [level] [amount]"));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Messages.send(sender, settings, "unknown-player", Messages.vars("player", TextParser.escapeValue(args[1])));
            return;
        }
        HopperType type = settings.type(args[2]);
        if (type == null) {
            Messages.send(sender, settings, "unknown-type", Messages.vars("type", TextParser.escapeValue(args[2]),
                    "types", String.join(", ", settings.types.keySet())));
            return;
        }
        int level = 1;
        int amount = 1;
        if (args.length >= 4) {
            Integer parsed = Numbers.parseInt(args[3]);
            if (parsed == null || parsed < 1) {
                Messages.send(sender, settings, "invalid-number", Messages.vars("value", TextParser.escapeValue(args[3])));
                return;
            }
            level = Math.min(type.maxLevel(), parsed);
        }
        if (args.length >= 5) {
            Integer parsed = Numbers.parseInt(args[4]);
            if (parsed == null || parsed < 1) {
                Messages.send(sender, settings, "invalid-number", Messages.vars("value", TextParser.escapeValue(args[4])));
                return;
            }
            amount = Math.min(2304, parsed);
        }
        int finalLevel = level;
        int finalAmount = amount;
        SchedulerUtils.runForPlayer(plugin, target, () -> {
            boolean dropped = false;
            int left = finalAmount;
            while (left > 0) {
                int stack = Math.min(64, left);
                left -= stack;
                ItemStack item = plugin.items().create(settings, type, finalLevel, stack);
                for (ItemStack rest : target.getInventory().addItem(item).values()) {
                    me.rexsystems.rexHoppers.listener.CollectListener.quietly(
                            () -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
                    dropped = true;
                }
            }
            Map<String, String> values = Messages.vars("amount", finalAmount, "type", type.displayName(),
                    "level", finalLevel, "player", target.getName());
            Messages.send(target, settings, "received", values);
            if (dropped) {
                Messages.send(target, settings, "inventory-full-dropped");
            }
        });
        Messages.send(sender, settings, "given", Messages.vars("amount", amount, "type", type.displayName(),
                "level", level, "player", target.getName()));
    }

    private void list(CommandSender sender, String[] args, boolean admin) {
        Settings settings = settings();
        OfflinePlayer target;
        if (args.length >= 2 && admin) {
            target = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                Messages.send(sender, settings, "unknown-player", Messages.vars("player", TextParser.escapeValue(args[1])));
                return;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            Messages.send(sender, settings, "players-only");
            return;
        }
        String name = target.getName() == null ? "?" : target.getName();
        List<RexHopper> owned = plugin.hoppers().owned(target.getUniqueId());
        if (owned.isEmpty()) {
            Messages.send(sender, settings, "list-empty", Messages.vars("player", name));
            return;
        }
        Messages.send(sender, settings, "list-header", Messages.vars("player", name, "count", owned.size()));
        int shown = 0;
        for (RexHopper hopper : owned) {
            if (++shown > 50) {
                break;
            }
            Map<String, String> values = Menus.values(plugin, hopper);
            sender.sendMessage(TextParser.parse(Messages.fill(settings.text("list-entry", "{type} {location}"), values)));
        }
    }

    private void limits(CommandSender sender) {
        Settings settings = settings();
        if (!(sender instanceof Player player)) {
            Messages.send(sender, settings, "players-only");
            return;
        }
        int total = plugin.limits().total(player);
        Messages.send(player, settings, "limits", Messages.vars(
                "count", plugin.hoppers().countOwned(player.getUniqueId(), null),
                "limit", total == Limits.UNLIMITED ? "∞" : String.valueOf(total)));
        for (HopperType type : settings.types.values()) {
            int limit = plugin.limits().perType(player, type.id());
            if (limit == -2) {
                continue;
            }
            player.sendMessage(TextParser.parse(Messages.fill(settings.text("limits-type", "{type}: {count}/{limit}"),
                    Messages.vars("type", type.displayName(),
                            "count", plugin.hoppers().countOwned(player.getUniqueId(), type.id()),
                            "limit", limit == Limits.UNLIMITED ? "∞" : String.valueOf(limit)))));
        }
    }

    /** The RexHopper the player looks at, or null after telling them. */
    private RexHopper targeted(CommandSender sender, boolean mustOwn) {
        Settings settings = settings();
        if (!(sender instanceof Player player)) {
            Messages.send(sender, settings, "players-only");
            return null;
        }
        Block block = player.getTargetBlockExact(6);
        RexHopper hopper = block == null || block.getType() != Material.HOPPER ? null : plugin.hoppers().at(BlockPos.of(block));
        if (hopper == null) {
            Messages.send(player, settings, "look-at-hopper");
            return null;
        }
        if (mustOwn && !player.getUniqueId().equals(hopper.owner()) && !player.hasPermission("rexhoppers.bypass")) {
            Messages.send(player, settings, "not-yours", Messages.vars("owner", hopper.ownerName()));
            return null;
        }
        return hopper;
    }

    private void trust(CommandSender sender, String[] args, boolean add) {
        Settings settings = settings();
        if (args.length < 2) {
            sender.sendMessage(TextParser.parse("<red>/rh " + (add ? "trust" : "untrust") + " <player>"));
            return;
        }
        RexHopper hopper = targeted(sender, true);
        if (hopper == null) {
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
        if (target == null) {
            Messages.send(sender, settings, "unknown-player", Messages.vars("player", TextParser.escapeValue(args[1])));
            return;
        }
        String name = target.getName() == null ? args[1] : target.getName();
        Map<String, String> values = Messages.vars("player", TextParser.escapeValue(name));
        if (add) {
            if (target.getUniqueId().equals(hopper.owner()) || !hopper.trust(target.getUniqueId())) {
                Messages.send(sender, settings, "trusted-already", values);
                return;
            }
            Messages.send(sender, settings, "trusted-added", values);
        } else {
            if (!hopper.untrust(target.getUniqueId())) {
                Messages.send(sender, settings, "trusted-not", values);
                return;
            }
            Messages.send(sender, settings, "trusted-removed", values);
        }
        plugin.saveNow(hopper);
    }

    private void cancel(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, settings(), "players-only");
            return;
        }
        if (plugin.links().end(player.getUniqueId()) == null) {
            Messages.send(player, settings(), "link-nothing");
        } else {
            Messages.send(player, settings(), "link-cancelled");
        }
    }

    private void info(CommandSender sender) {
        RexHopper hopper = targeted(sender, false);
        if (hopper != null) {
            sender.sendMessage(TextParser.parse(Messages.fill(settings().message("info"), Menus.values(plugin, hopper))));
        }
    }

    private void open(CommandSender sender) {
        RexHopper hopper = targeted(sender, false);
        if (hopper != null) {
            plugin.menus().openMain((Player) sender, hopper);
        }
    }

    private void setLevel(CommandSender sender, String[] args) {
        Settings settings = settings();
        if (args.length < 2) {
            sender.sendMessage(TextParser.parse("<red>/rh setlevel <level>"));
            return;
        }
        Integer level = Numbers.parseInt(args[1]);
        if (level == null || level < 1) {
            Messages.send(sender, settings, "invalid-number", Messages.vars("value", TextParser.escapeValue(args[1])));
            return;
        }
        RexHopper hopper = targeted(sender, false);
        if (hopper == null) {
            return;
        }
        HopperType type = settings.type(hopper.type());
        int clamped = type == null ? level : Math.min(type.maxLevel(), level);
        hopper.level(clamped);
        plugin.hoppers().refresh(hopper);
        plugin.saveNow(hopper);
        Messages.send(sender, settings, "set-level", Messages.vars("level", clamped));
    }

    private void remove(CommandSender sender) {
        RexHopper hopper = targeted(sender, false);
        if (hopper != null) {
            plugin.removeHopper(hopper);
            Messages.send(sender, settings(), "admin-removed");
        }
    }

    private void stats(CommandSender sender) {
        int active = 0;
        for (RexHopper hopper : plugin.hoppers().all()) {
            if (hopper.active()) {
                active++;
            }
        }
        Messages.send(sender, settings(), "stats", Messages.vars(
                "total", plugin.hoppers().size(),
                "active", active,
                "chunks", plugin.hoppers().activeChunkCount(),
                "ms", String.format(Locale.US, "%.2f", plugin.engine().lastSecondMillis())));
        sender.sendMessage(TextParser.parse("<dark_gray> • <gray>Price sources: <white>" + plugin.sell().prices().activeSources()
                + " <dark_gray>| <gray>Smelting recipes: <white>" + plugin.service().smelter().size()
                + " <dark_gray>| <gray>Storage: <white>" + settings().storageType));
    }

    private void reload(CommandSender sender) {
        long start = System.currentTimeMillis();
        plugin.reload();
        Messages.send(sender, settings(), "reloaded", Messages.vars("ms", System.currentTimeMillis() - start,
                "types", String.join(", ", settings().types.keySet())));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = sender.hasPermission("rexhoppers.admin");
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(PLAYER);
            if (admin) {
                options.addAll(ADMIN);
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("give") || sub.equals("trust") || sub.equals("untrust") || (sub.equals("list") && admin)) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    options.add(player.getName());
                }
            } else if (sub.equals("setlevel")) {
                options.addAll(List.of("1", "2", "3", "4", "5"));
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give") && admin) {
            options.addAll(settings().types.keySet());
        } else if (args.length == 4 && args[0].equalsIgnoreCase("give") && admin) {
            HopperType type = settings().type(args[2]);
            int max = type == null ? 5 : type.maxLevel();
            for (int i = 1; i <= max; i++) {
                options.add(String.valueOf(i));
            }
        } else if (args.length == 5 && args[0].equalsIgnoreCase("give") && admin) {
            options.addAll(List.of("1", "16", "64"));
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(last));
        return options;
    }
}

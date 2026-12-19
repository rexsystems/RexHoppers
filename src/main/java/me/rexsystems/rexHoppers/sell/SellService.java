package me.rexsystems.rexHoppers.sell;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.api.event.HopperSellEvent;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hook.VaultHook;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.ItemKeys;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SellService {

    public enum Status { SOLD, NOTHING, NO_ECONOMY, FAILED }

    public record Result(Status status, long items, double money) {
        static final Result NOTHING = new Result(Status.NOTHING, 0, 0D);
        static final Result NO_ECONOMY = new Result(Status.NO_ECONOMY, 0, 0D);
        static final Result FAILED = new Result(Status.FAILED, 0, 0D);
    }

    private static final class Summary {
        long items;
        double money;
    }

    private final RexHoppers plugin;
    private final PriceRouter prices;
    private final Map<UUID, Summary> summaries = new ConcurrentHashMap<>();

    public SellService(RexHoppers plugin) {
        this.plugin = plugin;
        this.prices = new PriceRouter(plugin::settings);
    }

    public PriceRouter prices() {
        return prices;
    }

    public SellPlan plan(RexHopper hopper, String onlyKey) {
        SellPlan plan = new SellPlan();
        HopperType type = plugin.settings().type(hopper.type());
        if (type == null) {
            return plan;
        }
        LevelSpec spec = type.level(hopper.level());
        Map<String, Long> snapshot;
        synchronized (hopper.lock()) {
            snapshot = hopper.storage().snapshot();
        }
        for (Map.Entry<String, Long> entry : snapshot.entrySet()) {
            if (onlyKey != null && !onlyKey.equals(entry.getKey())) {
                continue;
            }
            plan.add(entry.getKey(), entry.getValue(), prices.price(entry.getKey()), spec.sellMultiplier());
        }
        return plan;
    }

    public double worth(RexHopper hopper) {
        return plan(hopper, null).money();
    }

    /** Sells everything with a price (or only {@code onlyKey}). Call on the hopper's region or the player's thread. */
    public Result sell(RexHopper hopper, String onlyKey, boolean automatic) {
        if (!VaultHook.available()) {
            return Result.NO_ECONOMY;
        }
        SellPlan plan = plan(hopper, onlyKey);
        if (plan.isEmpty()) {
            return Result.NOTHING;
        }
        UUID owner = hopper.owner();
        if (owner == null) {
            return Result.NOTHING;
        }
        BlockPos pos = hopper.pos();
        World world = pos.bukkitWorld();
        Map<String, Long> named = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : plan.amounts().entrySet()) {
            String key = entry.getKey();
            named.merge(ItemKeys.isPlain(key) ? ItemKeys.material(key) : key, entry.getValue(), Long::sum);
        }
        HopperSellEvent event = new HopperSellEvent(hopper.id(), owner,
                world == null ? new Location(null, pos.x(), pos.y(), pos.z()) : pos.toLocation(world),
                hopper.type(), named, plan.money(), automatic);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return Result.NOTHING;
        }
        double factor = plan.money() > 0D ? event.getMoney() / plan.money() : 0D;

        Map<String, Long> removed = new LinkedHashMap<>();
        long items = 0;
        double money = 0D;
        synchronized (hopper.lock()) {
            for (Map.Entry<String, Long> entry : plan.amounts().entrySet()) {
                long taken = hopper.storage().remove(entry.getKey(), entry.getValue());
                if (taken > 0) {
                    removed.put(entry.getKey(), taken);
                    items += taken;
                    money += taken * plan.unitPrice(entry.getKey()) * plan.multiplier() * factor;
                }
            }
        }
        if (items <= 0) {
            return Result.NOTHING;
        }
        money = SellPlan.cents(money);
        OfflinePlayer account = Bukkit.getOfflinePlayer(owner);
        if (money > 0D && !VaultHook.deposit(account, BigDecimal.valueOf(money))) {
            synchronized (hopper.lock()) {
                for (Map.Entry<String, Long> entry : removed.entrySet()) {
                    hopper.storage().forceAdd(entry.getKey(), entry.getValue());
                }
            }
            plugin.getLogger().warning("The economy refused a deposit of " + money + " for " + owner + "; items were put back.");
            return Result.FAILED;
        }
        hopper.countSale(items, money);
        plugin.saveNow(hopper);
        if (automatic && plugin.settings().summaryEnabled) {
            Summary summary = summaries.computeIfAbsent(owner, key -> new Summary());
            synchronized (summary) {
                summary.items += items;
                summary.money += money;
            }
        }
        return new Result(Status.SOLD, items, money);
    }

    /** Tells online owners what their hoppers earned since the last summary. */
    public void flushSummaries() {
        Settings settings = plugin.settings();
        for (UUID owner : summaries.keySet()) {
            Summary summary = summaries.remove(owner);
            if (summary == null) {
                continue;
            }
            long items;
            double money;
            synchronized (summary) {
                items = summary.items;
                money = summary.money;
            }
            Player player = Bukkit.getPlayer(owner);
            if (player == null || items <= 0) {
                continue;
            }
            Map<String, String> values = Messages.vars(
                    "items", settings.number(items),
                    "money", settings.money(money),
                    "minutes", Math.max(1, settings.summaryIntervalSeconds / 60));
            SchedulerUtils.runForPlayer(plugin, player, () -> {
                if ("actionbar".equals(settings.summaryDisplay)) {
                    Messages.actionBar(player, Messages.fill(settings.message("sell-summary-actionbar"), values));
                } else if (!"none".equals(settings.summaryDisplay)) {
                    Messages.send(player, settings, "sell-summary", values);
                }
            });
        }
    }
}

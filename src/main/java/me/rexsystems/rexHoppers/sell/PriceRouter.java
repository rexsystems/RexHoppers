package me.rexsystems.rexHoppers.sell;

import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.ItemKeys;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** Asks the price sources in the configured order and remembers answers for a while. */
public final class PriceRouter {

    private record Cached(double price, long expires) {
    }

    private final Supplier<Settings> settings;
    private final Map<String, PriceSource> sources = new LinkedHashMap<>();
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public PriceRouter(Supplier<Settings> settings) {
        this.settings = settings;
        add(new RexShopPrices());
        add(new ShopGuiPlusPrices());
        add(new EssentialsPrices());
        add(new ConfigPrices(settings));
    }

    private void add(PriceSource source) {
        sources.put(source.name(), source);
    }

    public void clear() {
        cache.clear();
    }

    /** Unit price for a storage key, 0 when nothing prices it. */
    public double price(String key) {
        long now = System.currentTimeMillis();
        Cached cached = cache.get(key);
        if (cached != null && cached.expires > now) {
            return cached.price;
        }
        ItemStack single = ItemKeys.prototype(key);
        double price = single == null ? 0D : lookup(single);
        long ttl = settings.get().priceCacheSeconds * 1000L;
        if (ttl > 0) {
            cache.put(key, new Cached(price, now + ttl));
        }
        return price;
    }

    private double lookup(ItemStack single) {
        List<String> order = settings.get().priceSources;
        for (String name : order) {
            PriceSource source = sources.get(name);
            if (source == null) {
                continue;
            }
            try {
                if (!source.available()) {
                    continue;
                }
                double price = source.price(single.clone());
                if (price > 0D && Double.isFinite(price)) {
                    return price;
                }
            } catch (Throwable ignored) {
                // A broken third-party hook must never stop a hopper.
            }
        }
        return 0D;
    }

    public String activeSources() {
        StringBuilder builder = new StringBuilder();
        for (String name : settings.get().priceSources) {
            PriceSource source = sources.get(name);
            if (source != null && source.available()) {
                if (!builder.isEmpty()) {
                    builder.append(", ");
                }
                builder.append(name);
            }
        }
        return builder.isEmpty() ? "none" : builder.toString();
    }
}

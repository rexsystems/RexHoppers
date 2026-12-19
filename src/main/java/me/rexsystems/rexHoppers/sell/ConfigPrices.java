package me.rexsystems.rexHoppers.sell;

import me.rexsystems.rexHoppers.config.Settings;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.function.Supplier;

/** prices.yml. Only plain items are priced, so a renamed or enchanted item is never sold as a plain one. */
public final class ConfigPrices implements PriceSource {

    private final Supplier<Settings> settings;

    public ConfigPrices(Supplier<Settings> settings) {
        this.settings = settings;
    }

    @Override
    public String name() {
        return "CONFIG";
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public double price(ItemStack single) {
        if (single.hasItemMeta()) {
            return 0D;
        }
        BigDecimal price = settings.get().prices.get(single.getType().name());
        return price == null ? 0D : price.doubleValue();
    }
}

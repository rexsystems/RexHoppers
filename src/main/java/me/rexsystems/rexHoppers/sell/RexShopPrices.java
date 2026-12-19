package me.rexsystems.rexHoppers.sell;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.math.BigDecimal;

/**
 * Sell prices from RexShop, read through its public methods so RexHoppers does not need
 * RexShop to build. Prices follow RexShop's dynamic pricing at the moment of the sale.
 */
public final class RexShopPrices implements PriceSource {

    private Plugin plugin;
    private Method service;
    private Method sellable;
    private Method matches;
    private Method sellPrice;
    private boolean failed;

    @Override
    public String name() {
        return "REXSHOP";
    }

    @Override
    public boolean available() {
        if (failed) {
            return false;
        }
        Plugin current = Bukkit.getPluginManager().getPlugin("RexShop");
        if (current == null || !current.isEnabled()) {
            return false;
        }
        if (current != plugin) {
            try {
                service = current.getClass().getMethod("service");
                Class<?> serviceClass = service.getReturnType();
                sellable = serviceClass.getMethod("sellable", Material.class);
                Class<?> itemClass = sellable.getReturnType();
                matches = serviceClass.getMethod("matches", ItemStack.class, itemClass);
                sellPrice = serviceClass.getMethod("sellPrice", itemClass, int.class);
                plugin = current;
            } catch (ReflectiveOperationException | RuntimeException failure) {
                failed = true;
                Bukkit.getLogger().warning("[RexHoppers] This RexShop version has no price methods RexHoppers knows; skipping it.");
                return false;
            }
        }
        return true;
    }

    @Override
    public double price(ItemStack single) {
        try {
            Object shop = service.invoke(plugin);
            if (shop == null) {
                return 0D;
            }
            Object item = sellable.invoke(shop, single.getType());
            if (item == null) {
                return 0D;
            }
            if (!Boolean.TRUE.equals(matches.invoke(shop, single, item))) {
                return 0D;
            }
            Object price = sellPrice.invoke(shop, item, 1);
            return price instanceof BigDecimal decimal ? decimal.doubleValue() : 0D;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            return 0D;
        }
    }
}

package me.rexsystems.rexHoppers.sell;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

/** ShopGUI+ sell prices through its static API, by reflection. */
public final class ShopGuiPlusPrices implements PriceSource {

    private Method method;
    private boolean failed;

    @Override
    public String name() {
        return "SHOPGUIPLUS";
    }

    @Override
    public boolean available() {
        if (failed || !Bukkit.getPluginManager().isPluginEnabled("ShopGUIPlus")) {
            return false;
        }
        if (method == null) {
            try {
                Class<?> api = Class.forName("net.brcdev.shopgui.ShopGuiPlusApi");
                method = api.getMethod("getItemStackPriceSell", ItemStack.class);
            } catch (ReflectiveOperationException | LinkageError failure) {
                failed = true;
                return false;
            }
        }
        return true;
    }

    @Override
    public double price(ItemStack single) {
        try {
            Object value = method.invoke(null, single);
            double price = value instanceof Number number ? number.doubleValue() : 0D;
            return price > 0D ? price : 0D;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            return 0D;
        }
    }
}

package me.rexsystems.rexHoppers.sell;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.math.BigDecimal;

/** EssentialsX worth.yml, by reflection. */
public final class EssentialsPrices implements PriceSource {

    private Plugin plugin;
    private Method getWorth;
    private Method getPrice;
    private boolean failed;

    @Override
    public String name() {
        return "ESSENTIALS";
    }

    @Override
    public boolean available() {
        if (failed) {
            return false;
        }
        Plugin current = Bukkit.getPluginManager().getPlugin("Essentials");
        if (current == null || !current.isEnabled()) {
            return false;
        }
        if (current != plugin) {
            try {
                getWorth = current.getClass().getMethod("getWorth");
                Class<?> worth = getWorth.getReturnType();
                getPrice = null;
                for (Method method : worth.getMethods()) {
                    Class<?>[] parameters = method.getParameterTypes();
                    if (method.getName().equals("getPrice") && parameters.length == 2
                            && parameters[1] == ItemStack.class && parameters[0].isInstance(current)) {
                        getPrice = method;
                        break;
                    }
                }
                if (getPrice == null) {
                    throw new NoSuchMethodException("getPrice");
                }
                plugin = current;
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
            Object worth = getWorth.invoke(plugin);
            if (worth == null) {
                return 0D;
            }
            Object value = getPrice.invoke(worth, plugin, single);
            return value instanceof BigDecimal decimal && decimal.signum() > 0 ? decimal.doubleValue() : 0D;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            return 0D;
        }
    }
}

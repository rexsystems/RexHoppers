package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.util.Messages;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Map;

/** The item form of a hopper: type and level live in the item's data, the rest is cosmetic. */
public final class HopperItems {

    private final NamespacedKey typeKey;
    private final NamespacedKey levelKey;

    public HopperItems(Plugin plugin) {
        this.typeKey = new NamespacedKey(plugin, "type");
        this.levelKey = new NamespacedKey(plugin, "level");
    }

    public ItemStack create(Settings settings, HopperType type, int level, int amount) {
        // The item must place a hopper block, so it is always a hopper.
        Material material = Material.HOPPER;
        int clamped = Math.max(1, Math.min(type.maxLevel(), level));
        LevelSpec spec = type.level(clamped);
        ItemStack item = new ItemStack(material, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        Map<String, String> values = values(settings, type, spec);
        meta.displayName(Messages.item(Messages.fill(type.displayName(), values)
                + (type.maxLevel() > 1 ? " <dark_gray>[<gray>" + clamped + "</gray>]" : "")));
        meta.lore(Messages.lore(type.lore(), values));
        if (type.glow()) {
            meta.setEnchantmentGlintOverride(true);
        }
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(typeKey, PersistentDataType.STRING, type.id());
        data.set(levelKey, PersistentDataType.INTEGER, clamped);
        item.setItemMeta(meta);
        return item;
    }

    public static Map<String, String> values(Settings settings, HopperType type, LevelSpec spec) {
        return Messages.vars(
                "level", spec.level(),
                "max_level", type.maxLevel(),
                "storage", settings.number(spec.storage()),
                "speed", format(spec.itemsPerSecond()),
                "links", spec.links(),
                "radius", spec.radius());
    }

    static String format(double value) {
        if (value == Math.floor(value)) {
            return String.valueOf((long) value);
        }
        return String.format(java.util.Locale.US, "%.1f", value);
    }

    /** Type id of a hopper item, or null for any other item. */
    public String type(ItemStack item) {
        if (item == null || item.getType() != Material.HOPPER || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
    }

    public int level(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 1;
        }
        Integer level = item.getItemMeta().getPersistentDataContainer().get(levelKey, PersistentDataType.INTEGER);
        return level == null ? 1 : Math.max(1, level);
    }

    public boolean isHopper(ItemStack item) {
        return type(item) != null;
    }
}

package me.rexsystems.rexHoppers.hopper;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Storage keys for items. Plain items are {@code M:MATERIAL}, readable in the database and
 * cheap to compare. Items with any data (names, enchantments, potions) keep all of it as
 * {@code B:<base64 of Paper's item bytes>}, which Paper upgrades between Minecraft versions.
 */
public final class ItemKeys {

    private static final String PLAIN = "M:";
    private static final String FULL = "B:";
    private static final Map<String, ItemStack> PROTOTYPES = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> BROKEN = new ConcurrentHashMap<>();

    private ItemKeys() {
    }

    public static String key(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        if (!item.hasItemMeta()) {
            return PLAIN + item.getType().name();
        }
        ItemStack one = item.asOne();
        String key = FULL + Base64.getEncoder().encodeToString(one.serializeAsBytes());
        PROTOTYPES.putIfAbsent(key, one);
        return key;
    }

    public static String plainKey(Material material) {
        return PLAIN + material.name();
    }

    public static boolean isPlain(String key) {
        return key != null && key.startsWith(PLAIN);
    }

    /** A fresh single item for this key, or null when the item no longer exists. */
    public static ItemStack prototype(String key) {
        if (key == null) {
            return null;
        }
        if (key.startsWith(PLAIN)) {
            Material material = Material.matchMaterial(key.substring(PLAIN.length()));
            return material == null || material.isAir() || !material.isItem() ? null : new ItemStack(material);
        }
        if (!key.startsWith(FULL) || BROKEN.containsKey(key)) {
            return null;
        }
        ItemStack cached = PROTOTYPES.get(key);
        if (cached == null) {
            try {
                cached = ItemStack.deserializeBytes(Base64.getDecoder().decode(key.substring(FULL.length())));
                PROTOTYPES.put(key, cached);
            } catch (Throwable failure) {
                BROKEN.put(key, Boolean.TRUE);
                return null;
            }
        }
        return cached.clone();
    }

    /** Material name of the item behind a key, or null. */
    public static String material(String key) {
        if (key == null) {
            return null;
        }
        if (key.startsWith(PLAIN)) {
            return key.substring(PLAIN.length());
        }
        ItemStack prototype = prototype(key);
        return prototype == null ? null : prototype.getType().name();
    }

    public static int maxStack(String key) {
        ItemStack prototype = prototype(key);
        return prototype == null ? 64 : Math.max(1, prototype.getMaxStackSize());
    }
}

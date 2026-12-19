package me.rexsystems.rexHoppers.config;

import org.bukkit.configuration.ConfigurationSection;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Price of an upgrade. Any mix of money (Vault), experience levels and items; all parts must
 * be paid at once.
 */
public record Cost(BigDecimal money, int xpLevels, String itemMaterial, int itemAmount) {

    public static final Cost FREE = new Cost(BigDecimal.ZERO, 0, null, 0);

    public Cost {
        money = money == null || money.signum() < 0 ? BigDecimal.ZERO : money;
        xpLevels = Math.max(0, xpLevels);
        itemAmount = itemMaterial == null ? 0 : Math.max(0, itemAmount);
        if (itemAmount == 0) {
            itemMaterial = null;
        }
    }

    public boolean isFree() {
        return money.signum() == 0 && xpLevels == 0 && itemMaterial == null;
    }

    public boolean hasMoney() {
        return money.signum() > 0;
    }

    public boolean hasItems() {
        return itemMaterial != null && itemAmount > 0;
    }

    /**
     * Reads {@code cost: {money: 25000, xp-levels: 10, item: DIAMOND_BLOCK, item-amount: 4}}.
     * A plain number means money.
     */
    public static Cost read(ConfigurationSection parent, String path) {
        if (parent == null) {
            return FREE;
        }
        if (parent.isConfigurationSection(path)) {
            ConfigurationSection section = parent.getConfigurationSection(path);
            String material = section.getString("item");
            return new Cost(
                    decimal(section.get("money")),
                    section.getInt("xp-levels", 0),
                    material == null || material.isBlank() ? null : material.trim().toUpperCase(Locale.ROOT),
                    section.getInt("item-amount", material == null ? 0 : 1));
        }
        Object raw = parent.get(path);
        if (raw == null) {
            return FREE;
        }
        return new Cost(decimal(raw), 0, null, 0);
    }

    static BigDecimal decimal(Object raw) {
        if (raw == null) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (NumberFormatException failure) {
            return BigDecimal.ZERO;
        }
    }
}

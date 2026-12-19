package me.rexsystems.rexHoppers.sell;

import org.bukkit.inventory.ItemStack;

/** Sell price of one item, or 0 when this source has none. */
public interface PriceSource {

    String name();

    boolean available();

    double price(ItemStack single);
}

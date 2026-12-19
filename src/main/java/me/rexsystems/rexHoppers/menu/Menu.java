package me.rexsystems.rexHoppers.menu;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.ItemSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import me.rexsystems.rexHoppers.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Map;

/**
 * A menu for one hopper. Clicks never move real items: every click in a RexHoppers menu is
 * cancelled first, then handled here, which rules out the drag and shift-click dupes other
 * hopper plugins had.
 */
public abstract class Menu implements InventoryHolder {

    protected final RexHoppers plugin;
    protected final Player viewer;
    protected final RexHopper hopper;
    private Inventory inventory;

    protected Menu(RexHoppers plugin, Player viewer, RexHopper hopper) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.hopper = hopper;
    }

    protected abstract int size();

    protected abstract String title();

    /** Fills the inventory. Called on open and on every refresh. */
    protected abstract void render(Inventory inventory);

    /** A click in the menu's own slots. */
    public abstract void click(int slot, ClickType click);

    /** A click on an item in the player's own inventory while the menu is open. */
    public void clickOwn(ItemStack item, ClickType click) {
    }

    /** Whether the menu redraws itself every second while open. */
    public boolean live() {
        return false;
    }

    public RexHopper hopper() {
        return hopper;
    }

    public void open() {
        inventory = Bukkit.createInventory(this, size(), TextParser.parse(title()));
        render(inventory);
        viewer.openInventory(inventory);
    }

    public void refresh() {
        if (inventory == null) {
            return;
        }
        if (hopper.removed()) {
            viewer.closeInventory();
            return;
        }
        inventory.clear();
        render(inventory);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    protected Settings settings() {
        return plugin.settings();
    }

    protected void fill(Inventory inventory) {
        ItemStack filler = button(settings().item("filler", "GRAY_STAINED_GLASS_PANE"), Map.of());
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
    }

    protected static ItemStack button(ItemSpec spec, Map<String, String> values) {
        Material material = Material.matchMaterial(spec.material());
        if (material == null || !material.isItem() || material.isAir()) {
            material = Material.STONE;
        }
        ItemStack item = named(new ItemStack(material), spec.name(), spec.lore(), values, spec.customModelData());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    @SuppressWarnings("deprecation")
    protected static ItemStack named(ItemStack item, String name, List<String> lore, Map<String, String> values,
                                     int customModelData) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (name != null && !name.isEmpty()) {
            meta.displayName(Messages.item(Messages.fill(name, values)));
        }
        if (lore != null && !lore.isEmpty()) {
            meta.lore(Messages.lore(lore, values));
        }
        if (customModelData > 0) {
            meta.setCustomModelData(customModelData);
        }
        item.setItemMeta(meta);
        return item;
    }

    protected boolean allowed() {
        if (hopper.removed()) {
            viewer.closeInventory();
            return false;
        }
        if (!hopper.canUse(viewer.getUniqueId()) && !viewer.hasPermission("rexhoppers.bypass")) {
            viewer.closeInventory();
            return false;
        }
        return true;
    }
}

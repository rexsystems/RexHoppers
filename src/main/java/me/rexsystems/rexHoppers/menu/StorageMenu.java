package me.rexsystems.rexHoppers.menu;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.ItemSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.ItemKeys;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StorageMenu extends Menu {

    private static final int PER_PAGE = 45;
    private static final int PREVIOUS = 45;
    private static final int BACK = 48;
    private static final int SELL_ALL = 50;
    private static final int NEXT = 53;

    private int page;
    private final List<String> shown = new ArrayList<>();

    public StorageMenu(RexHoppers plugin, Player viewer, RexHopper hopper, int page) {
        super(plugin, viewer, hopper);
        this.page = Math.max(0, page);
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected String title() {
        return Messages.fill(settings().menuString("storage.title", "Storage"), Menus.values(plugin, hopper));
    }

    @Override
    public boolean live() {
        return true;
    }

    @Override
    protected void render(Inventory inventory) {
        Settings settings = settings();
        Map<String, Long> snapshot;
        synchronized (hopper.lock()) {
            snapshot = hopper.storage().snapshot();
        }
        List<String> keys = new ArrayList<>(snapshot.keySet());
        keys.sort((a, b) -> Long.compare(snapshot.get(b), snapshot.get(a)));
        int pages = Math.max(1, (keys.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        shown.clear();
        Map<String, String> values = Menus.values(plugin, hopper);
        ItemSpec entry = settings.item("storage.entry", "STONE");
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && start + i < keys.size(); i++) {
            String key = keys.get(start + i);
            ItemStack display = ItemKeys.prototype(key);
            if (display == null) {
                shown.add(null);
                continue;
            }
            long amount = snapshot.get(key);
            double price = plugin.sell().prices().price(key);
            Map<String, String> entryValues = new HashMap<>(values);
            entryValues.put("item", Menus.itemName(display));
            entryValues.put("amount", settings.number(amount));
            entryValues.put("worth", price > 0 ? settings.money(price * amount) : "-");
            boolean ownName = display.hasItemMeta() && display.getItemMeta().hasDisplayName();
            display.setAmount((int) Math.max(1, Math.min(display.getMaxStackSize(), amount)));
            inventory.setItem(i, named(display, ownName ? null : entry.name(), entry.lore(), entryValues, 0));
            shown.add(key);
        }
        if (keys.isEmpty()) {
            inventory.setItem(22, button(settings.item("storage.empty", "LIGHT_GRAY_STAINED_GLASS_PANE"), values));
        }
        if (page > 0) {
            inventory.setItem(PREVIOUS, button(settings.item("storage.previous", "ARROW"), values));
        }
        if (page < pages - 1) {
            inventory.setItem(NEXT, button(settings.item("storage.next", "ARROW"), values));
        }
        inventory.setItem(BACK, button(settings.item("storage.back", "OAK_DOOR"), values));
        if (settings.sellingEnabled) {
            Map<String, String> sell = new HashMap<>(values);
            sell.put("worth", settings.money(plugin.sell().worth(hopper)));
            inventory.setItem(SELL_ALL, button(settings.item("storage.sell-all", "EMERALD"), sell));
        }
        for (int slot = PER_PAGE; slot < 54; slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, button(settings.item("filler", "GRAY_STAINED_GLASS_PANE"), values));
            }
        }
    }

    @Override
    public void click(int slot, ClickType click) {
        if (!allowed()) {
            return;
        }
        if (slot == PREVIOUS && page > 0) {
            page--;
            refresh();
            return;
        }
        if (slot == NEXT) {
            page++;
            refresh();
            return;
        }
        if (slot == BACK) {
            new MainMenu(plugin, viewer, hopper).open();
            return;
        }
        if (slot == SELL_ALL && settings().sellingEnabled) {
            MainMenu.sellAll(plugin, viewer, hopper, null);
            refresh();
            return;
        }
        if (slot < 0 || slot >= shown.size()) {
            return;
        }
        String key = shown.get(slot);
        if (key == null) {
            return;
        }
        if (click.isShiftClick()) {
            if (settings().sellingEnabled) {
                MainMenu.sellAll(plugin, viewer, hopper, key);
            }
        } else if (click == ClickType.LEFT || click == ClickType.RIGHT) {
            withdraw(key, click == ClickType.RIGHT);
        }
        refresh();
    }

    private void withdraw(String key, boolean all) {
        ItemStack prototype = ItemKeys.prototype(key);
        if (prototype == null) {
            return;
        }
        int max = prototype.getMaxStackSize();
        int space = space(viewer.getInventory(), prototype);
        int want = Math.min(all ? space : max, space);
        Settings settings = settings();
        if (want <= 0) {
            Messages.send(viewer, settings, "inventory-full");
            return;
        }
        int taken = plugin.service().take(hopper, key, want);
        if (taken <= 0) {
            return;
        }
        int left = taken;
        int notGiven = 0;
        while (left > 0) {
            ItemStack give = prototype.clone();
            int amount = Math.min(max, left);
            give.setAmount(amount);
            left -= amount;
            for (ItemStack rest : viewer.getInventory().addItem(give).values()) {
                notGiven += rest.getAmount();
            }
        }
        plugin.service().putBack(hopper, key, notGiven);
        int given = taken - notGiven;
        plugin.saveNow(hopper);
        if (given > 0) {
            viewer.playSound(viewer.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5F, 1.2F);
            Messages.send(viewer, settings, "took-items",
                    Messages.vars("amount", settings.number(given), "item", Menus.itemName(prototype)));
        }
    }

    /** How many of this item fit in the player's main inventory. */
    static int space(PlayerInventory inventory, ItemStack item) {
        int max = item.getMaxStackSize();
        int space = 0;
        for (ItemStack slot : inventory.getStorageContents()) {
            if (slot == null || slot.getType().isAir()) {
                space += max;
            } else if (slot.isSimilar(item)) {
                space += Math.max(0, max - slot.getAmount());
            }
        }
        return space;
    }
}

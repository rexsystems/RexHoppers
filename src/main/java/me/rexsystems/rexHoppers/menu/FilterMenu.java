package me.rexsystems.rexHoppers.menu;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.ItemSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Filter and destroyed-items lists. Entries are materials, shown as ghost items: clicking an
 * item in your own inventory adds its kind, and your item never leaves your inventory.
 */
public final class FilterMenu extends Menu {

    private static final int SLOTS = 36;
    private static final int MODE = 45;
    private static final int SWITCH = 47;
    private static final int CLEAR = 49;
    private static final int BACK = 53;

    private final boolean voidList;

    public FilterMenu(RexHoppers plugin, Player viewer, RexHopper hopper, boolean voidList) {
        super(plugin, viewer, hopper);
        this.voidList = voidList;
    }

    @Override
    protected int size() {
        return 54;
    }

    private int slots() {
        HopperType type = settings().type(hopper.type());
        return type == null ? 0 : Math.min(SLOTS, type.level(hopper.level()).filterSlots());
    }

    private List<String> entries() {
        return voidList ? hopper.voidList() : hopper.filter();
    }

    @Override
    protected String title() {
        Map<String, String> values = Menus.values(plugin, hopper);
        values.put("list", settings().text(voidList ? "list-void" : "list-filter", voidList ? "Destroyed items" : "Filter"));
        values.put("count", String.valueOf(entries().size()));
        values.put("slots", String.valueOf(slots()));
        return Messages.fill(settings().menuString("filter.title", "{list}"), values);
    }

    @Override
    protected void render(Inventory inventory) {
        Settings settings = settings();
        Map<String, String> values = Menus.values(plugin, hopper);
        List<String> entries = entries();
        int slots = slots();
        ItemSpec entry = settings.item("filter.entry", "STONE");
        for (int i = 0; i < SLOTS; i++) {
            if (i < entries.size()) {
                Material material = Material.matchMaterial(entries.get(i));
                ItemStack item = new ItemStack(material == null || !material.isItem() ? Material.BARRIER : material);
                inventory.setItem(i, named(item, null, entry.lore(), values, 0));
            } else if (i < slots) {
                inventory.setItem(i, button(settings.item("filter.open-slot", "LIGHT_GRAY_STAINED_GLASS_PANE"), values));
            } else {
                inventory.setItem(i, button(settings.item("filter.locked", "BLACK_STAINED_GLASS_PANE"), values));
            }
        }
        if (!voidList) {
            inventory.setItem(MODE, button(settings.item("filter.mode", "COMPARATOR"), values));
        }
        inventory.setItem(SWITCH, voidList
                ? button(settings.item("filter.switch-filter", "HOPPER"), values)
                : button(settings.item("filter.switch-void", "LAVA_BUCKET"), values));
        inventory.setItem(CLEAR, button(settings.item("filter.clear", "TNT"), values));
        inventory.setItem(BACK, button(settings.item("filter.back", "OAK_DOOR"), values));
        Map<String, String> none = new HashMap<>();
        for (int slot = SLOTS; slot < 54; slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, button(settings.item("filler", "GRAY_STAINED_GLASS_PANE"), none));
            }
        }
    }

    @Override
    public void click(int slot, ClickType click) {
        if (!allowed()) {
            return;
        }
        List<String> entries = entries();
        if (slot >= 0 && slot < entries.size()) {
            hopper.removeFilter(voidList, entries.get(slot));
            sound();
            refresh();
            return;
        }
        switch (slot) {
            case MODE -> {
                if (!voidList) {
                    hopper.filterMode(hopper.filterMode().next());
                    sound();
                    refresh();
                }
            }
            case SWITCH -> new FilterMenu(plugin, viewer, hopper, !voidList).open();
            case CLEAR -> {
                hopper.clearFilter(voidList);
                sound();
                refresh();
            }
            case BACK -> new MainMenu(plugin, viewer, hopper).open();
            default -> {
            }
        }
    }

    @Override
    public void clickOwn(ItemStack item, ClickType click) {
        if (!allowed()) {
            return;
        }
        String material = item.getType().name();
        if (entries().contains(material)) {
            return;
        }
        if (!hopper.addFilter(voidList, material, slots())) {
            Messages.send(viewer, settings(), "filter-full");
            return;
        }
        sound();
        refresh();
    }

    private void sound() {
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.2F);
    }
}

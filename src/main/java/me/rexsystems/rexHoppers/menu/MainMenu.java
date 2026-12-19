package me.rexsystems.rexHoppers.menu;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.api.event.HopperUpgradeEvent;
import me.rexsystems.rexHoppers.config.Cost;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hook.VaultHook;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.sell.SellService;
import me.rexsystems.rexHoppers.util.Messages;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.Map;

public final class MainMenu extends Menu {

    static final int INFO = 4;
    static final int UPGRADE = 10;
    static final int STORAGE = 12;
    static final int FILTER = 14;
    static final int LINKS = 16;
    static final int COLLECT = 19;
    static final int AUTO_SELL = 21;
    static final int AUTO_SMELT = 23;
    static final int PULL = 25;
    static final int XP = 29;
    static final int SELL = 31;
    static final int BUFFER = 33;
    static final int TRUSTED = 38;
    static final int CLOSE = 42;

    public MainMenu(RexHoppers plugin, Player viewer, RexHopper hopper) {
        super(plugin, viewer, hopper);
    }

    @Override
    protected int size() {
        return 45;
    }

    @Override
    protected String title() {
        return Messages.fill(settings().menuString("main.title", "{type}"), Menus.values(plugin, hopper));
    }

    @Override
    public boolean live() {
        return true;
    }

    private HopperType type() {
        return settings().type(hopper.type());
    }

    @Override
    protected void render(Inventory inventory) {
        Settings settings = settings();
        HopperType type = type();
        if (type == null) {
            fill(inventory);
            return;
        }
        LevelSpec spec = type.level(hopper.level());
        Map<String, String> values = Menus.values(plugin, hopper);

        ItemStack info = plugin.items().create(settings, type, hopper.level(), 1);
        var infoSpec = settings.item("main.info", "HOPPER");
        inventory.setItem(INFO, named(info, infoSpec.name(), infoSpec.lore(), values, 0));

        LevelSpec next = type.next(hopper.level());
        if (next == null) {
            inventory.setItem(UPGRADE, button(settings.item("main.upgrade-max", "NETHER_STAR"), values));
        } else {
            Map<String, String> upgrade = new java.util.HashMap<>(values);
            upgrade.put("next_level", String.valueOf(next.level()));
            upgrade.put("changes", Menus.changes(settings, type, spec, next));
            upgrade.put("cost", Menus.cost(settings, next.cost()));
            inventory.setItem(UPGRADE, button(settings.item("main.upgrade", "EXPERIENCE_BOTTLE"), upgrade));
        }

        inventory.setItem(STORAGE, button(settings.item("main.storage", "CHEST"), values));
        inventory.setItem(FILTER, spec.filterSlots() > 0
                ? button(settings.item("main.filter", "HOPPER"), values)
                : button(settings.item("main.filter-locked", "BARRIER"), values));
        inventory.setItem(LINKS, spec.links() > 0
                ? button(settings.item("main.links", "ENDER_PEARL"), values)
                : button(settings.item("main.links-locked", "BARRIER"), values));

        if (type.collects()) {
            inventory.setItem(COLLECT, button(settings.item("main.collect", "LODESTONE"), toggle(values, hopper.collect())));
        }
        if (settings.sellingEnabled) {
            feature(inventory, AUTO_SELL, "main.auto-sell", "GOLD_INGOT", spec.autoSell(), hopper.autoSell(),
                    unlockLevel(type, "sell"), values);
        }
        feature(inventory, AUTO_SMELT, "main.auto-smelt", "FURNACE", spec.autoSmelt(), hopper.autoSmelt(),
                unlockLevel(type, "smelt"), values);
        if (spec.pull()) {
            inventory.setItem(PULL, button(settings.item("main.pull", "PISTON"), toggle(values, hopper.pull())));
        }
        if (spec.xp() || hopper.xp() > 0) {
            inventory.setItem(XP, button(settings.item("main.xp", "EXPERIENCE_BOTTLE"), values));
        }
        if (settings.sellingEnabled) {
            Map<String, String> sell = new java.util.HashMap<>(values);
            sell.put("worth", settings.money(plugin.sell().worth(hopper)));
            inventory.setItem(SELL, button(settings.item("main.sell", "EMERALD"), sell));
        }
        inventory.setItem(BUFFER, button(settings.item("main.buffer", "HOPPER_MINECART"), values));
        Map<String, String> trusted = new java.util.HashMap<>(values);
        trusted.put("trusted", Menus.trustedList(settings, hopper));
        inventory.setItem(TRUSTED, button(settings.item("main.trusted", "PLAYER_HEAD"), trusted));
        inventory.setItem(CLOSE, button(settings.item("main.close", "BARRIER"), values));
        fill(inventory);
    }

    private Map<String, String> toggle(Map<String, String> values, boolean on) {
        Map<String, String> result = new java.util.HashMap<>(values);
        result.put("state", Menus.state(settings(), on));
        result.put("opposite", Menus.word(settings(), !on));
        return result;
    }

    private void feature(Inventory inventory, int slot, String path, String material, boolean unlocked, boolean on,
                         int unlockLevel, Map<String, String> values) {
        if (unlocked) {
            inventory.setItem(slot, button(settings().item(path, material), toggle(values, on)));
        } else if (unlockLevel > 0) {
            Map<String, String> locked = new java.util.HashMap<>(values);
            locked.put("unlock_level", String.valueOf(unlockLevel));
            inventory.setItem(slot, button(settings().item(path + "-locked", "BARRIER"), locked));
        }
    }

    private static int unlockLevel(HopperType type, String feature) {
        for (LevelSpec spec : type.levels().values()) {
            if (feature.equals("sell") ? spec.autoSell() : spec.autoSmelt()) {
                return spec.level();
            }
        }
        return 0;
    }

    @Override
    public void click(int slot, ClickType click) {
        if (!allowed()) {
            return;
        }
        HopperType type = type();
        if (type == null) {
            return;
        }
        LevelSpec spec = type.level(hopper.level());
        Settings settings = settings();
        switch (slot) {
            case UPGRADE -> upgrade(type);
            case STORAGE -> new StorageMenu(plugin, viewer, hopper, 0).open();
            case FILTER -> {
                if (spec.filterSlots() > 0) {
                    new FilterMenu(plugin, viewer, hopper, false).open();
                }
            }
            case LINKS -> {
                if (spec.links() > 0) {
                    new LinksMenu(plugin, viewer, hopper).open();
                }
            }
            case COLLECT -> {
                if (type.collects()) {
                    hopper.toggles(!hopper.collect(), hopper.autoSell(), hopper.autoSmelt(), hopper.pull());
                    clickSound();
                    refresh();
                }
            }
            case AUTO_SELL -> {
                if (spec.autoSell() && settings.sellingEnabled) {
                    hopper.toggles(hopper.collect(), !hopper.autoSell(), hopper.autoSmelt(), hopper.pull());
                    clickSound();
                    refresh();
                }
            }
            case AUTO_SMELT -> {
                if (spec.autoSmelt()) {
                    hopper.toggles(hopper.collect(), hopper.autoSell(), !hopper.autoSmelt(), hopper.pull());
                    clickSound();
                    refresh();
                }
            }
            case PULL -> {
                if (spec.pull()) {
                    hopper.toggles(hopper.collect(), hopper.autoSell(), hopper.autoSmelt(), !hopper.pull());
                    clickSound();
                    refresh();
                }
            }
            case XP -> takeXp();
            case SELL -> {
                if (settings.sellingEnabled) {
                    sellAll(plugin, viewer, hopper, null);
                    refresh();
                }
            }
            case BUFFER -> openBuffer();
            case CLOSE -> viewer.closeInventory();
            default -> {
            }
        }
    }

    private void clickSound() {
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.2F);
    }

    static void sellAll(RexHoppers plugin, Player viewer, RexHopper hopper, String onlyKey) {
        Settings settings = plugin.settings();
        SellService.Result result = plugin.sell().sell(hopper, onlyKey, false);
        switch (result.status()) {
            case SOLD -> {
                Messages.send(viewer, settings, "sold",
                        Messages.vars("items", settings.number(result.items()), "money", settings.money(result.money())));
                viewer.playSound(viewer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7F, 1.0F);
            }
            case NO_ECONOMY -> Messages.send(viewer, settings, "no-economy");
            default -> Messages.send(viewer, settings, "sold-nothing");
        }
    }

    private void takeXp() {
        long taken = hopper.takeXp(Integer.MAX_VALUE);
        if (taken <= 0) {
            Messages.send(viewer, settings(), "no-xp");
            return;
        }
        viewer.giveExp((int) taken);
        plugin.saveNow(hopper);
        viewer.playSound(viewer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6F, 1.4F);
        Messages.send(viewer, settings(), "took-xp", Messages.vars("xp", settings().number(taken)));
        refresh();
    }

    private void openBuffer() {
        BlockPos pos = hopper.pos();
        World world = pos.bukkitWorld();
        if (world == null || !SchedulerUtils.ownsLocation(world, pos.x(), pos.z())
                || !world.isChunkLoaded(pos.chunkX(), pos.chunkZ())) {
            return;
        }
        Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
        BlockState state = block.getState(false);
        if (block.getType() == Material.HOPPER && state instanceof org.bukkit.block.Hopper hopperState) {
            viewer.openInventory(hopperState.getInventory());
        }
    }

    private void upgrade(HopperType type) {
        Settings settings = settings();
        int from = hopper.level();
        LevelSpec next = type.next(from);
        if (next == null) {
            Messages.send(viewer, settings, "upgrade-max");
            return;
        }
        Cost cost = next.cost();
        String costText = Menus.cost(settings, cost);
        if (cost.hasMoney() && !VaultHook.available()) {
            Messages.send(viewer, settings, "upgrade-no-economy");
            return;
        }
        Material material = cost.hasItems() ? Material.matchMaterial(cost.itemMaterial()) : null;
        boolean affordable = (!cost.hasMoney() || VaultHook.has(viewer, cost.money()))
                && viewer.getLevel() >= cost.xpLevels()
                && (!cost.hasItems() || (material != null && count(material) >= cost.itemAmount()));
        if (!affordable) {
            Messages.send(viewer, settings, "upgrade-cannot-afford", Messages.vars("cost", costText));
            viewer.playSound(viewer.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7F, 1.0F);
            return;
        }
        BlockPos pos = hopper.pos();
        World world = pos.bukkitWorld();
        HopperUpgradeEvent event = new HopperUpgradeEvent(viewer, hopper.id(),
                world == null ? viewer.getLocation() : pos.toLocation(world), type.id(), from, next.level());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        if (cost.hasMoney() && !VaultHook.withdraw(viewer, cost.money())) {
            Messages.send(viewer, settings, "upgrade-cannot-afford", Messages.vars("cost", costText));
            return;
        }
        boolean applied;
        synchronized (hopper.lock()) {
            applied = hopper.level() == from && !hopper.removed();
            if (applied) {
                hopper.level(next.level());
            }
        }
        if (!applied) {
            // Someone else upgraded it a moment earlier: give the money back.
            if (cost.hasMoney()) {
                VaultHook.deposit(viewer, cost.money());
            }
            refresh();
            return;
        }
        if (cost.xpLevels() > 0) {
            viewer.setLevel(Math.max(0, viewer.getLevel() - cost.xpLevels()));
        }
        if (cost.hasItems() && material != null) {
            remove(material, cost.itemAmount());
        }
        plugin.hoppers().refresh(hopper);
        plugin.saveNow(hopper);
        Messages.send(viewer, settings, "upgraded", Messages.vars("level", next.level()));
        viewer.playSound(viewer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8F, 1.0F);
        refresh();
    }

    private int count(Material material) {
        ItemStack plain = new ItemStack(material);
        int total = 0;
        for (ItemStack item : viewer.getInventory().getStorageContents()) {
            if (item != null && item.isSimilar(plain)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private void remove(Material material, int amount) {
        ItemStack plain = new ItemStack(material);
        int left = amount;
        ItemStack[] contents = viewer.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || !item.isSimilar(plain)) {
                continue;
            }
            int take = Math.min(left, item.getAmount());
            item.setAmount(item.getAmount() - take);
            contents[i] = item.getAmount() <= 0 ? null : item;
            left -= take;
        }
        viewer.getInventory().setStorageContents(contents);
    }

    static BigDecimal zero() {
        return BigDecimal.ZERO;
    }
}

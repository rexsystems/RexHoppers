package me.rexsystems.rexHoppers.menu;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.ContainerIO;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LinksMenu extends Menu {

    private static final int SLOTS = 27;
    private static final int BACK = 27;
    private static final int ADD = 31;

    private List<BlockPos> shown = List.of();

    public LinksMenu(RexHoppers plugin, Player viewer, RexHopper hopper) {
        super(plugin, viewer, hopper);
    }

    @Override
    protected int size() {
        return 36;
    }

    @Override
    protected String title() {
        return Messages.fill(settings().menuString("links.title", "Links"), Menus.values(plugin, hopper));
    }

    private LevelSpec spec() {
        HopperType type = settings().type(hopper.type());
        return type == null ? LevelSpec.BASE : type.level(hopper.level());
    }

    @Override
    protected void render(Inventory inventory) {
        Settings settings = settings();
        Map<String, String> values = Menus.values(plugin, hopper);
        shown = hopper.links();
        var entry = settings.item("links.entry", "CHEST");
        for (int i = 0; i < shown.size() && i < SLOTS; i++) {
            BlockPos link = shown.get(i);
            Map<String, String> linkValues = new HashMap<>(values);
            linkValues.put("location", link.pretty());
            linkValues.put("distance", String.valueOf((int) Math.round(Math.sqrt(link.distanceSquared(hopper.pos())))));
            Material material = Material.CHEST;
            String status = settings.text("status-unloaded", "<yellow>chunk not loaded");
            World world = link.bukkitWorld();
            if (world != null && world.isChunkLoaded(link.chunkX(), link.chunkZ())
                    && SchedulerUtils.ownsLocation(world, link.x(), link.z())) {
                Block block = world.getBlockAt(link.x(), link.y(), link.z());
                boolean holds = plugin.hoppers().at(link) != null || ContainerIO.canHold(block);
                status = settings.text(holds ? "status-loaded" : "status-missing", holds ? "<green>working" : "<red>no container");
                if (holds && block.getType().isItem()) {
                    material = block.getType();
                }
            }
            linkValues.put("status", status);
            linkValues.put("block", Menus.materialName(material.name()));
            ItemStack icon = button(new me.rexsystems.rexHoppers.config.ItemSpec(material.name(), entry.name(), entry.lore(),
                    entry.customModelData()), linkValues);
            inventory.setItem(i, icon);
        }
        inventory.setItem(BACK, button(settings.item("links.back", "OAK_DOOR"), values));
        inventory.setItem(ADD, shown.size() < spec().links()
                ? button(settings.item("links.add", "LIME_DYE"), values)
                : button(settings.item("links.full", "GRAY_DYE"), values));
        fill(inventory);
    }

    @Override
    public void click(int slot, ClickType click) {
        if (!allowed()) {
            return;
        }
        Settings settings = settings();
        if (slot >= 0 && slot < shown.size() && slot < SLOTS) {
            BlockPos link = shown.get(slot);
            if (hopper.removeLink(link)) {
                plugin.saveNow(hopper);
                Messages.send(viewer, settings, "link-removed", Messages.vars("location", link.pretty()));
            }
            refresh();
            return;
        }
        if (slot == BACK) {
            new MainMenu(plugin, viewer, hopper).open();
            return;
        }
        if (slot == ADD && shown.size() < spec().links()) {
            plugin.links().start(viewer.getUniqueId(), hopper.id(), settings.linkTimeoutSeconds * 1000L);
            viewer.closeInventory();
            Messages.send(viewer, settings, "link-start", Messages.vars("range", spec().linkRange()));
        }
    }
}

package me.rexsystems.rexHoppers.listener;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public final class BlockListener implements Listener {

    private final RexHoppers plugin;

    public BlockListener(RexHoppers plugin) {
        this.plugin = plugin;
    }

    /** Limits and permission, checked before protection plugins at MONITOR see the result. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlaceCheck(BlockPlaceEvent event) {
        String typeId = plugin.items().type(event.getItemInHand());
        if (typeId == null) {
            return;
        }
        Player player = event.getPlayer();
        Settings settings = plugin.settings();
        HopperType type = settings.type(typeId);
        if (type == null) {
            // The type was removed from hoppers.yml; place it as a normal hopper would be confusing.
            event.setCancelled(true);
            Messages.send(player, settings, "unknown-type", Messages.vars("type", typeId, "types", String.join(", ", settings.types.keySet())));
            return;
        }
        if (!player.hasPermission("rexhoppers.place")) {
            event.setCancelled(true);
            Messages.send(player, settings, "no-permission");
            return;
        }
        String deny = plugin.limits().checkPlace(player, type, BlockPos.of(event.getBlockPlaced()));
        if (deny != null) {
            event.setCancelled(true);
            player.sendMessage(me.rexsystems.rexHoppers.util.TextParser.parse(deny));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        ItemStack hand = event.getItemInHand();
        String typeId = plugin.items().type(hand);
        if (typeId == null) {
            return;
        }
        HopperType type = plugin.settings().type(typeId);
        if (type == null || event.getBlockPlaced().getType() != Material.HOPPER) {
            return;
        }
        int level = Math.min(type.maxLevel(), plugin.items().level(hand));
        RexHopper hopper = plugin.createHopper(BlockPos.of(event.getBlockPlaced()), type, level, event.getPlayer());
        Messages.send(event.getPlayer(), plugin.settings(), "placed",
                Messages.vars("type", type.displayName(), "level", hopper.level()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.HOPPER) {
            return;
        }
        RexHopper hopper = plugin.hoppers().at(BlockPos.of(block));
        if (hopper == null) {
            return;
        }
        Player player = event.getPlayer();
        Settings settings = plugin.settings();
        boolean admin = player.hasPermission("rexhoppers.bypass");
        if (settings.ownerOnlyBreak && !admin && !hopper.canUse(player.getUniqueId())) {
            event.setCancelled(true);
            Messages.send(player, settings, "not-yours", Messages.vars("owner", hopper.ownerName()));
            return;
        }
        long stored;
        synchronized (hopper.lock()) {
            stored = hopper.storage().total();
        }
        if (settings.requireEmptyToBreak && stored > 0 && !(admin && player.isSneaking())) {
            event.setCancelled(true);
            Messages.send(player, settings, "storage-not-empty", Messages.vars("stored", settings.number(stored)));
            return;
        }
        HopperType type = settings.type(hopper.type());
        event.setDropItems(false);
        Location drop = block.getLocation().add(0.5, 0.5, 0.5);
        // Drop the 5 normal slots ourselves and empty them, so nothing can drop twice.
        BlockState state = block.getState(false);
        if (state instanceof org.bukkit.block.Hopper hopperState) {
            Inventory buffer = hopperState.getInventory();
            for (ItemStack item : buffer.getContents()) {
                if (item != null && !item.getType().isAir()) {
                    block.getWorld().dropItemNaturally(drop, item.clone());
                }
            }
            buffer.clear();
        }
        plugin.removeHopper(hopper);
        if (type != null) {
            block.getWorld().dropItemNaturally(drop, plugin.items().create(settings, type, hopper.level(), 1));
            Messages.send(player, settings, "broken", Messages.vars("type", type.displayName(), "level", hopper.level()));
        } else {
            block.getWorld().dropItemNaturally(drop, new ItemStack(Material.HOPPER));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        handleExplosion(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        handleExplosion(event.blockList());
    }

    private void handleExplosion(List<Block> blocks) {
        Settings settings = plugin.settings();
        Iterator<Block> iterator = blocks.iterator();
        while (iterator.hasNext()) {
            Block block = iterator.next();
            if (block.getType() != Material.HOPPER) {
                continue;
            }
            RexHopper hopper = plugin.hoppers().at(BlockPos.of(block));
            if (hopper == null) {
                continue;
            }
            if (settings.explosionProof) {
                iterator.remove();
                continue;
            }
            // Not protected: it breaks like a block, the item keeps its level, storage is lost.
            iterator.remove();
            HopperType type = settings.type(hopper.type());
            plugin.removeHopper(hopper);
            block.setType(Material.AIR);
            if (type != null) {
                block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5),
                        plugin.items().create(settings, type, hopper.level(), 1));
            }
        }
    }

    /** Hopper items cannot be used as crafting ingredients, so nobody loses an upgraded hopper to a minecart recipe. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (plugin.items().isHopper(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    static UUID id(Player player) {
        return player.getUniqueId();
    }
}

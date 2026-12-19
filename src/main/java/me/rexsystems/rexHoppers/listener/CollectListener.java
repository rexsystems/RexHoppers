package me.rexsystems.rexHoppers.listener;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.CaptureSource;
import me.rexsystems.rexHoppers.config.FilterMode;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.ChunkKeys;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Captures items before they become entities. Every handler first does one map lookup for the
 * chunk, so servers pay almost nothing where no collecting hopper stands.
 */
public final class CollectListener implements Listener {

    /** Drops spawned right after a player death in this chunk are left alone. */
    private static final ThreadLocal<long[]> RECENT_DEATH = new ThreadLocal<>();
    private static final long DEATH_WINDOW_NANOS = 100_000_000L;

    /** Set while RexHoppers itself drops items (a broken hopper, a full inventory), so no hopper grabs them. */
    private static final ThreadLocal<Boolean> QUIET = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final RexHoppers plugin;

    /** Runs {@code action} with capturing off for this thread. */
    public static void quietly(Runnable action) {
        boolean before = QUIET.get();
        QUIET.set(Boolean.TRUE);
        try {
            action.run();
        } finally {
            QUIET.set(before);
        }
    }

    public CollectListener(RexHoppers plugin) {
        this.plugin = plugin;
    }

    /** Collecting hoppers that cover this spot and capture this way, specialised (whitelist) ones first. */
    private List<RexHopper> candidates(Location location, CaptureSource source) {
        World world = location.getWorld();
        if (world == null) {
            return List.of();
        }
        List<RexHopper> collectors = plugin.hoppers().collectors(world.getName(),
                ChunkKeys.key(location.getBlockX() >> 4, location.getBlockZ() >> 4));
        if (collectors.isEmpty()) {
            return List.of();
        }
        Settings settings = plugin.settings();
        List<RexHopper> first = new ArrayList<>(2);
        List<RexHopper> rest = new ArrayList<>(2);
        for (RexHopper hopper : collectors) {
            if (!hopper.active() || hopper.removed() || !hopper.collect()) {
                continue;
            }
            HopperType type = settings.type(hopper.type());
            if (type == null || !type.captures(source)) {
                continue;
            }
            LevelSpec spec = type.level(hopper.level());
            if (!plugin.service().covers(hopper, type, spec, location)) {
                continue;
            }
            BlockPos pos = hopper.pos();
            if (!SchedulerUtils.ownsLocation(world, pos.x(), pos.z())) {
                continue;
            }
            (hopper.filterMode() == FilterMode.WHITELIST ? first : rest).add(hopper);
        }
        first.addAll(rest);
        return first;
    }

    /** Offers a stack to the candidates; returns what is left (amount 0 when all was taken). */
    private int offerAll(List<RexHopper> candidates, ItemStack stack) {
        int left = stack.getAmount();
        for (RexHopper hopper : candidates) {
            if (left <= 0) {
                break;
            }
            ItemStack part = stack.clone();
            part.setAmount(left);
            left -= plugin.service().offer(hopper, part, true);
        }
        return Math.max(0, left);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!plugin.settings().ignoreDeathDrops) {
            return;
        }
        Location location = event.getEntity().getLocation();
        RECENT_DEATH.set(new long[]{ChunkKeys.key(location.getBlockX() >> 4, location.getBlockZ() >> 4), System.nanoTime()});
    }

    private static boolean justDied(Location location) {
        long[] death = RECENT_DEATH.get();
        if (death == null) {
            return false;
        }
        if (System.nanoTime() - death[1] > DEATH_WINDOW_NANOS) {
            RECENT_DEATH.remove();
            return false;
        }
        return death[0] == ChunkKeys.key(location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (QUIET.get()) {
            return;
        }
        Item item = event.getEntity();
        Location location = item.getLocation();
        List<RexHopper> candidates = candidates(location, CaptureSource.ITEM_SPAWN);
        if (candidates.isEmpty() || !plugin.service().collectable(item) || justDied(location)) {
            return;
        }
        ItemStack stack = item.getItemStack();
        int left = offerAll(candidates, stack);
        if (left <= 0) {
            event.setCancelled(true);
        } else if (left < stack.getAmount()) {
            ItemStack rest = stack.clone();
            rest.setAmount(left);
            item.setItemStack(rest);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player) {
            return;
        }
        List<RexHopper> candidates = candidates(entity.getLocation(), CaptureSource.MOB_DEATH);
        if (candidates.isEmpty()) {
            return;
        }
        Iterator<ItemStack> drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            ItemStack drop = drops.next();
            if (drop == null || drop.getType().isAir()) {
                continue;
            }
            int left = offerAll(candidates, drop);
            if (left <= 0) {
                drops.remove();
            } else {
                drop.setAmount(left);
            }
        }
        int exp = event.getDroppedExp();
        if (exp <= 0) {
            return;
        }
        Settings settings = plugin.settings();
        for (RexHopper hopper : candidates) {
            HopperType type = settings.type(hopper.type());
            if (type == null || !type.level(hopper.level()).xp()) {
                continue;
            }
            long room = settings.xpMax - hopper.xp();
            long taken = Math.min(exp, Math.max(0L, room));
            if (taken > 0) {
                hopper.addXp(taken);
                event.setDroppedExp((int) (exp - taken));
            }
            return;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDrops(BlockDropItemEvent event) {
        List<RexHopper> candidates = candidates(event.getBlock().getLocation(), CaptureSource.BLOCK_BREAK);
        if (candidates.isEmpty()) {
            return;
        }
        Iterator<Item> items = event.getItems().iterator();
        while (items.hasNext()) {
            Item item = items.next();
            ItemStack stack = item.getItemStack();
            int left = offerAll(candidates, stack);
            if (left <= 0) {
                items.remove(); // removed items are never spawned
            } else if (left < stack.getAmount()) {
                ItemStack rest = stack.clone();
                rest.setAmount(left);
                item.setItemStack(rest);
            }
        }
    }

    /** Items landing on top of a hopper follow its filter and destroyed list. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(InventoryPickupItemEvent event) {
        RexHopper hopper = hopperOf(event.getInventory());
        if (hopper == null) {
            return;
        }
        ItemStack stack = event.getItem().getItemStack();
        String material = stack.getType().name();
        if (hopper.voids(material)) {
            event.setCancelled(true);
            hopper.countCollected(stack.getAmount());
            event.getItem().remove();
            return;
        }
        if (!hopper.accepts(material)) {
            event.setCancelled(true);
        }
    }

    /**
     * RexHoppers move items with their own engine, at their own speed. Vanilla moves started
     * by a RexHopper are cancelled; moves into one from other hoppers follow its filter.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        RexHopper initiator = hopperOf(event.getInitiator());
        if (initiator != null) {
            event.setCancelled(true);
            return;
        }
        RexHopper destination = hopperOf(event.getDestination());
        if (destination != null) {
            String material = event.getItem().getType().name();
            if (!destination.voids(material) && !destination.accepts(material)) {
                event.setCancelled(true);
            }
        }
    }

    private RexHopper hopperOf(Inventory inventory) {
        if (inventory == null || inventory.getType() != org.bukkit.event.inventory.InventoryType.HOPPER) {
            return null;
        }
        InventoryHolder holder = inventory.getHolder(false);
        if (!(holder instanceof org.bukkit.block.Hopper block)) {
            return null; // hopper minecarts and plugin menus
        }
        return plugin.hoppers().at(BlockPos.of(block.getLocation()));
    }
}

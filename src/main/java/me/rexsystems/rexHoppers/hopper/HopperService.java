package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.CollectMode;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What a hopper does with items: take them in, move them out, sweep its area, sell.
 * Every method that touches blocks or entities must run on the region that owns the hopper.
 */
public final class HopperService {

    private final RexHoppers plugin;
    private final Smelter smelter = new Smelter();

    public HopperService(RexHoppers plugin) {
        this.plugin = plugin;
    }

    public Smelter smelter() {
        return smelter;
    }

    private Settings settings() {
        return plugin.settings();
    }

    /**
     * Puts items into storage. Returns how many of {@code stack} were taken; items on the
     * destroyed list count as taken. {@code stack} is not changed.
     */
    public int offer(RexHopper hopper, ItemStack stack, boolean checkFilter) {
        if (stack == null || stack.getType().isAir() || stack.getAmount() <= 0 || hopper.removed()) {
            return 0;
        }
        HopperType type = settings().type(hopper.type());
        if (type == null) {
            return 0;
        }
        LevelSpec spec = type.level(hopper.level());
        String material = stack.getType().name();
        int amount = stack.getAmount();
        if (hopper.voids(material)) {
            hopper.countCollected(amount);
            return amount;
        }
        if (checkFilter && !hopper.accepts(material)) {
            return 0;
        }
        String key;
        int perInput = 1;
        Smelter.Result smelted = spec.autoSmelt() && hopper.autoSmelt() && !stack.hasItemMeta()
                ? smelter.result(stack.getType()) : null;
        if (smelted != null) {
            key = ItemKeys.plainKey(smelted.material());
            perInput = smelted.amount();
        } else {
            key = ItemKeys.key(stack);
        }
        if (key == null) {
            return 0;
        }
        synchronized (hopper.lock()) {
            long room = hopper.storage().free() / perInput;
            int taken = (int) Math.min(amount, room);
            if (taken <= 0) {
                return 0;
            }
            hopper.storage().add(key, (long) taken * perInput);
            hopper.countCollected(taken);
            return taken;
        }
    }

    /** Whether a hopper would take at least one of these, without taking anything. */
    public boolean wouldAccept(RexHopper hopper, ItemStack stack) {
        String material = stack.getType().name();
        if (hopper.voids(material)) {
            return true;
        }
        if (!hopper.accepts(material)) {
            return false;
        }
        synchronized (hopper.lock()) {
            return hopper.storage().free() > 0;
        }
    }

    /** Offers an item entity's stack and updates or removes the entity. Returns items taken. */
    public int absorbEntity(RexHopper hopper, Item item) {
        ItemStack stack = item.getItemStack();
        int taken = offer(hopper, stack, true);
        if (taken <= 0) {
            return 0;
        }
        if (taken >= stack.getAmount()) {
            item.remove();
        } else {
            ItemStack rest = stack.clone();
            rest.setAmount(stack.getAmount() - taken);
            item.setItemStack(rest);
        }
        return taken;
    }

    /** Whether a dropped item is fair game for collecting hoppers. */
    public boolean collectable(Item item) {
        Settings settings = settings();
        if (!item.isValid() || item.isDead()) {
            return false;
        }
        if (item.getPickupDelay() >= 32767 || !item.canPlayerPickup()) {
            return false; // display items of shops and holograms
        }
        if (settings.ignorePlayerDrops && item.getThrower() != null) {
            return false;
        }
        return !settings.ignoreOwnedItems || item.getOwner() == null;
    }

    /** One engine step for one hopper. {@code tick} is the engine clock in server ticks. */
    public void tick(RexHopper hopper, World world, long tick, boolean sweepAllowed) {
        if (hopper.removed()) {
            return;
        }
        Settings settings = settings();
        HopperType type = settings.type(hopper.type());
        if (type == null) {
            return;
        }
        LevelSpec spec = type.level(hopper.level());
        // Sweeps and sales ride along with transfers, which come at least every few seconds.
        if (tick < hopper.nextTransfer()) {
            return;
        }
        boolean transferDue = true;
        boolean sweepDue = sweepAllowed && settings.sweepSeconds > 0 && type.collects() && hopper.collect()
                && tick >= hopper.nextSweep();
        boolean sellDue = settings.sellingEnabled && spec.autoSell() && hopper.autoSell();
        if (sellDue && hopper.nextSell() == 0L) {
            // Spread first sales out so a restart does not sell every hopper in the same tick.
            hopper.nextSell(tick + ThreadLocalRandom.current().nextLong(settings.sellIntervalSeconds * 20L + 1));
        }
        sellDue = sellDue && tick >= hopper.nextSell();
        if (!transferDue && !sweepDue && !sellDue) {
            return;
        }
        BlockPos pos = hopper.pos();
        Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
        if (block.getType() != Material.HOPPER) {
            plugin.removeOrphan(hopper);
            return;
        }
        BlockState state = block.getState(false);
        if (!(state instanceof org.bukkit.block.Hopper hopperState)) {
            return;
        }
        if (transferDue) {
            hopper.nextTransfer(tick + spec.transferInterval());
            absorbBuffer(hopper, hopperState.getInventory());
            BlockData data = block.getBlockData();
            boolean enabled = !(data instanceof org.bukkit.block.data.type.Hopper hopperData) || hopperData.isEnabled();
            if (enabled) {
                pull(hopper, spec, block);
                push(hopper, spec, block, data);
            }
        }
        if (sweepDue) {
            hopper.nextSweep(tick + settings.sweepSeconds * 20L);
            sweep(hopper, type, spec, world);
        }
        if (sellDue) {
            hopper.nextSell(tick + settings.sellIntervalSeconds * 20L);
            plugin.sell().sell(hopper, null, true);
        }
    }

    /** Moves whatever sits in the 5 normal slots into storage. */
    void absorbBuffer(RexHopper hopper, Inventory buffer) {
        for (int slot = 0; slot < buffer.getSize(); slot++) {
            ItemStack item = buffer.getItem(slot);
            if (ContainerIO.isEmpty(item)) {
                continue;
            }
            int amount = item.getAmount();
            int taken = offer(hopper, item, false);
            if (taken <= 0) {
                continue;
            }
            if (taken >= amount) {
                buffer.setItem(slot, null);
            } else {
                ItemStack rest = item.clone();
                rest.setAmount(amount - taken);
                buffer.setItem(slot, rest);
            }
        }
    }

    void pull(RexHopper hopper, LevelSpec spec, Block block) {
        if (!spec.pull() || !hopper.pull()) {
            return;
        }
        Block above = block.getRelative(BlockFace.UP);
        if (plugin.hoppers().at(BlockPos.of(above)) != null) {
            return; // the hopper above pushes into us itself
        }
        Inventory inventory = ContainerIO.inventory(above);
        if (inventory == null) {
            return;
        }
        int budget = spec.transferAmount();
        for (int slot : ContainerIO.takeSlots(inventory)) {
            if (budget <= 0) {
                break;
            }
            ItemStack item = inventory.getItem(slot);
            if (ContainerIO.isEmpty(item)) {
                continue;
            }
            int amount = item.getAmount();
            ItemStack part = item.clone();
            part.setAmount(Math.min(budget, amount));
            int taken = offer(hopper, part, true);
            if (taken <= 0) {
                continue;
            }
            budget -= taken;
            if (taken >= amount) {
                inventory.setItem(slot, null);
            } else {
                ItemStack rest = item.clone();
                rest.setAmount(amount - taken);
                inventory.setItem(slot, rest);
            }
        }
    }

    void push(RexHopper hopper, LevelSpec spec, Block block, BlockData data) {
        int budget = spec.transferAmount();
        boolean empty;
        synchronized (hopper.lock()) {
            empty = hopper.storage().isEmpty();
        }
        if (budget <= 0 || empty) {
            return;
        }
        if (data instanceof org.bukkit.block.data.type.Hopper hopperData) {
            Block facing = block.getRelative(hopperData.getFacing());
            budget -= pushTo(hopper, BlockPos.of(facing), facing, budget);
        }
        if (budget <= 0) {
            return;
        }
        List<BlockPos> links = hopper.linksRotated();
        if (links.isEmpty()) {
            return;
        }
        World world = block.getWorld();
        for (BlockPos link : links) {
            if (budget <= 0) {
                break;
            }
            if (!link.world().equals(world.getName())
                    || !SchedulerUtils.ownsLocation(world, link.x(), link.z())
                    || !world.isChunkLoaded(link.chunkX(), link.chunkZ())) {
                continue; // never load chunks for a link
            }
            budget -= pushTo(hopper, link, world.getBlockAt(link.x(), link.y(), link.z()), budget);
        }
    }

    /** Moves up to {@code budget} items into one target and returns how many moved. */
    private int pushTo(RexHopper hopper, BlockPos targetPos, Block target, int budget) {
        RexHopper other = plugin.hoppers().at(targetPos);
        if (other == hopper) {
            return 0;
        }
        Inventory inventory = other == null ? ContainerIO.inventory(target) : null;
        if (other == null && inventory == null) {
            return 0;
        }
        int maxKinds = settings().maxKindsPerPush;
        List<String> keys;
        synchronized (hopper.lock()) {
            keys = hopper.storage().keys();
        }
        int moved = 0;
        int tries = 0;
        for (String key : keys) {
            if (moved >= budget || tries >= maxKinds) {
                break;
            }
            tries++;
            ItemStack prototype = ItemKeys.prototype(key);
            if (prototype == null) {
                continue;
            }
            int want;
            synchronized (hopper.lock()) {
                want = (int) Math.min(budget - moved, Math.min(hopper.storage().amount(key), prototype.getMaxStackSize()));
                if (want <= 0) {
                    continue;
                }
                hopper.storage().remove(key, want);
            }
            prototype.setAmount(want);
            int in = other != null ? offer(other, prototype, true) : ContainerIO.insert(inventory, prototype);
            if (in < want) {
                synchronized (hopper.lock()) {
                    hopper.storage().forceAdd(key, want - in);
                }
            }
            moved += in;
        }
        if (moved > 0) {
            synchronized (hopper.lock()) {
                hopper.storage().rotate();
            }
            hopper.markDirty();
            if (other != null) {
                other.markDirty();
            }
        }
        return moved;
    }

    /** Picks up loose items lying in the hopper's area. */
    void sweep(RexHopper hopper, HopperType type, LevelSpec spec, World world) {
        BlockPos pos = hopper.pos();
        if (type.collect() == CollectMode.CHUNK) {
            if (!world.isChunkLoaded(pos.chunkX(), pos.chunkZ())) {
                return;
            }
            Chunk chunk = world.getChunkAt(pos.chunkX(), pos.chunkZ());
            for (Entity entity : chunk.getEntities()) {
                if (entity instanceof Item item && collectable(item)) {
                    if (absorbEntity(hopper, item) > 0 && isFull(hopper)) {
                        return;
                    }
                }
            }
            return;
        }
        int radius = spec.radius();
        if (radius <= 0) {
            return;
        }
        Location center = new Location(world, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
        double max = (double) radius * radius;
        for (Item item : world.getNearbyEntitiesByType(Item.class, center, radius)) {
            if (item.getLocation().distanceSquared(center) <= max && collectable(item)) {
                if (absorbEntity(hopper, item) > 0 && isFull(hopper)) {
                    return;
                }
            }
        }
    }

    /** True when a point is inside the hopper's collecting area. */
    public boolean covers(RexHopper hopper, HopperType type, LevelSpec spec, Location location) {
        BlockPos pos = hopper.pos();
        if (!pos.world().equals(location.getWorld().getName())) {
            return false;
        }
        if (type.collect() == CollectMode.CHUNK) {
            return (location.getBlockX() >> 4) == pos.chunkX() && (location.getBlockZ() >> 4) == pos.chunkZ();
        }
        if (type.collect() == CollectMode.RADIUS) {
            double dx = location.getX() - (pos.x() + 0.5);
            double dy = location.getY() - (pos.y() + 0.5);
            double dz = location.getZ() - (pos.z() + 0.5);
            return dx * dx + dy * dy + dz * dz <= (double) spec.radius() * spec.radius();
        }
        return false;
    }

    private static boolean isFull(RexHopper hopper) {
        synchronized (hopper.lock()) {
            return hopper.storage().free() <= 0;
        }
    }

    /** Takes up to {@code max} of one stored item out of storage, ready to hand to a player. */
    public int take(RexHopper hopper, String key, int max) {
        synchronized (hopper.lock()) {
            int taken = (int) hopper.storage().remove(key, max);
            if (taken > 0) {
                hopper.markDirty();
            }
            return taken;
        }
    }

    public void putBack(RexHopper hopper, String key, int amount) {
        if (amount <= 0) {
            return;
        }
        synchronized (hopper.lock()) {
            hopper.storage().forceAdd(key, amount);
            hopper.markDirty();
        }
    }
}

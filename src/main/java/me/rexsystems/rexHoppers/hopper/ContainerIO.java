package me.rexsystems.rexHoppers.hopper;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/** Putting items into and taking them out of block containers. Call only on the block's own region. */
public final class ContainerIO {

    private ContainerIO() {
    }

    /** The live inventory of a block that can take items, or null. */
    public static Inventory inventory(Block block) {
        if (block == null) {
            return null;
        }
        BlockState state = block.getState(false);
        if (!(state instanceof Container container)) {
            return null;
        }
        Inventory inventory = container.getInventory();
        if (inventory instanceof BrewerInventory) {
            return null;
        }
        String type = inventory.getType().name();
        if (type.equals("CRAFTER") || type.equals("LECTERN") || type.equals("JUKEBOX")) {
            return null;
        }
        return inventory;
    }

    public static boolean canHold(Block block) {
        return inventory(block) != null;
    }

    /** Puts up to {@code stack.getAmount()} in and returns how many went in. */
    public static int insert(Inventory inventory, ItemStack stack) {
        if (inventory == null || stack == null || stack.getAmount() <= 0) {
            return 0;
        }
        if (inventory.getType() == InventoryType.SHULKER_BOX && Tag.SHULKER_BOXES.isTagged(stack.getType())) {
            return 0;
        }
        if (inventory instanceof FurnaceInventory furnace) {
            return insertFurnace(furnace, stack);
        }
        Map<Integer, ItemStack> left = inventory.addItem(stack.clone());
        int notMoved = 0;
        for (ItemStack rest : left.values()) {
            notMoved += rest.getAmount();
        }
        return stack.getAmount() - notMoved;
    }

    private static int insertFurnace(FurnaceInventory furnace, ItemStack stack) {
        boolean fuel = stack.getType().isFuel();
        ItemStack current = fuel ? furnace.getFuel() : furnace.getSmelting();
        int max = stack.getMaxStackSize();
        if (current == null || current.getType().isAir()) {
            int amount = Math.min(max, stack.getAmount());
            ItemStack placed = stack.clone();
            placed.setAmount(amount);
            if (fuel) {
                furnace.setFuel(placed);
            } else {
                furnace.setSmelting(placed);
            }
            return amount;
        }
        if (!current.isSimilar(stack)) {
            return 0;
        }
        int room = max - current.getAmount();
        int amount = Math.min(room, stack.getAmount());
        if (amount <= 0) {
            return 0;
        }
        current.setAmount(current.getAmount() + amount);
        if (fuel) {
            furnace.setFuel(current);
        } else {
            furnace.setSmelting(current);
        }
        return amount;
    }

    /** Slots items may be taken from: everything, or only the result slot of a furnace. */
    public static int[] takeSlots(Inventory inventory) {
        if (inventory instanceof FurnaceInventory) {
            return new int[]{2};
        }
        int[] slots = new int[inventory.getSize()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i;
        }
        return slots;
    }

    public static boolean isEmpty(ItemStack item) {
        return item == null || item.getType() == Material.AIR || item.getAmount() <= 0;
    }
}

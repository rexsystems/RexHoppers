package me.rexsystems.rexHoppers.listener;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.hopper.ChunkKeys;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import org.bukkit.Chunk;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

import java.util.ArrayList;
import java.util.List;

/** Hoppers only work while their chunk is loaded, and never load a chunk themselves. */
public final class ChunkListener implements Listener {

    private final RexHoppers plugin;

    public ChunkListener(RexHoppers plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        plugin.activateChunk(chunk.getWorld(), ChunkKeys.key(chunk.getX(), chunk.getZ()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(ChunkUnloadEvent event) {
        Chunk chunk = event.getChunk();
        String world = chunk.getWorld().getName();
        long key = ChunkKeys.key(chunk.getX(), chunk.getZ());
        List<RexHopper> inChunk = plugin.hoppers().inChunk(world, key);
        if (inChunk.isEmpty()) {
            return;
        }
        plugin.hoppers().chunkActive(world, key, false);
        List<RexHopper> dirty = new ArrayList<>();
        for (RexHopper hopper : inChunk) {
            if (hopper.dirty()) {
                dirty.add(hopper);
            }
        }
        plugin.save(dirty);
    }
}

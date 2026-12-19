package me.rexsystems.rexHoppers.hopper;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Drives every hopper. One timer walks the chunks that are loaded and hold hoppers; each chunk
 * with work is handled on its own region (inline on Paper, one region task per chunk on Folia).
 * Hoppers in unloaded chunks cost nothing.
 */
public final class HopperEngine {

    private final RexHoppers plugin;
    private ScheduledTask task;
    private volatile long tick;
    private volatile boolean sweepAllowed = true;

    private final AtomicLong nanosThisWindow = new AtomicLong();
    private volatile long lastWindowNanos;
    private long windowStart;

    public HopperEngine(RexHoppers plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        Settings settings = plugin.settings();
        sweepAllowed = settings.sweepWithStackers || !stackerInstalled();
        if (!sweepAllowed && settings.sweepSeconds > 0) {
            plugin.getLogger().info("An item stacker plugin is installed, so the loose item sweep is off. "
                    + "Items are still captured as they appear.");
        }
        int interval = settings.engineInterval;
        windowStart = System.currentTimeMillis();
        task = SchedulerUtils.runSyncTimer(plugin, () -> run(interval), interval, interval);
    }

    public void stop() {
        SchedulerUtils.cancel(task);
        task = null;
    }

    public long tick() {
        return tick;
    }

    /** Milliseconds of engine work in the last full second. */
    public double lastSecondMillis() {
        return lastWindowNanos / 1_000_000D;
    }

    private static boolean stackerInstalled() {
        for (String name : new String[]{"RoseStacker", "WildStacker", "UltimateStacker", "StackMob"}) {
            if (Bukkit.getPluginManager().getPlugin(name) != null) {
                return true;
            }
        }
        return false;
    }

    private void run(int interval) {
        tick += interval;
        long now = System.currentTimeMillis();
        if (now - windowStart >= 1000L) {
            lastWindowNanos = nanosThisWindow.getAndSet(0L);
            windowStart = now;
        }
        long currentTick = tick;
        HopperManager hoppers = plugin.hoppers();
        boolean folia = SchedulerUtils.isFolia();
        for (Map.Entry<String, Set<Long>> entry : hoppers.activeChunks().entrySet()) {
            World world = Bukkit.getWorld(entry.getKey());
            if (world == null) {
                continue;
            }
            for (Long chunk : entry.getValue()) {
                List<RexHopper> list = hoppers.inChunk(entry.getKey(), chunk);
                if (list.isEmpty() || !anyDue(list, currentTick)) {
                    continue;
                }
                int cx = ChunkKeys.x(chunk);
                int cz = ChunkKeys.z(chunk);
                if (folia) {
                    SchedulerUtils.runAtChunk(plugin, world, cx, cz, () -> process(world, entry.getKey(), chunk, currentTick));
                } else {
                    process(world, entry.getKey(), chunk, currentTick);
                }
            }
        }
    }

    private static boolean anyDue(List<RexHopper> list, long tick) {
        for (RexHopper hopper : list) {
            if (tick >= hopper.nextTransfer()) {
                return true;
            }
        }
        return false;
    }

    private void process(World world, String worldName, long chunk, long currentTick) {
        long start = System.nanoTime();
        try {
            if (!world.isChunkLoaded(ChunkKeys.x(chunk), ChunkKeys.z(chunk))) {
                plugin.hoppers().chunkActive(worldName, chunk, false);
                return;
            }
            for (RexHopper hopper : plugin.hoppers().inChunk(worldName, chunk)) {
                try {
                    plugin.service().tick(hopper, world, currentTick, sweepAllowed);
                } catch (Throwable failure) {
                    plugin.getLogger().warning("Hopper at " + hopper.pos().pretty() + " failed a tick: " + failure);
                    hopper.nextTransfer(currentTick + 200L); // back off instead of spamming
                }
            }
        } finally {
            nanosThisWindow.addAndGet(System.nanoTime() - start);
        }
    }
}

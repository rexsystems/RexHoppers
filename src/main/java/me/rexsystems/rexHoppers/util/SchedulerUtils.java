package me.rexsystems.rexHoppers.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.plugin.Plugin;

public final class SchedulerUtils {

    private static final boolean FOLIA = classExists("io.papermc.paper.threadedregions.RegionizedServer");

    private SchedulerUtils() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    public static ScheduledTask runSyncTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(),
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public static void runSync(Plugin plugin, Runnable task) {
        if (plugin == null || task == null) {
            return;
        }
        Bukkit.getGlobalRegionScheduler().run(plugin, scheduledTask -> task.run());
    }

    public static void runSyncLater(Plugin plugin, Runnable task, long delayTicks) {
        if (plugin == null || task == null) {
            return;
        }
        long delay = Math.max(1L, delayTicks);
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, scheduledTask -> task.run(), delay);
    }

    public static void runAtLocation(Plugin plugin, Location location, Runnable task) {
        if (location == null || location.getWorld() == null) {
            runSync(plugin, task);
            return;
        }
        Bukkit.getRegionScheduler().run(plugin, location, scheduledTask -> task.run());
    }

    public static void runForPlayer(Plugin plugin, Player player, Runnable task) {
        runForPlayer(plugin, player, task, null);
    }

    public static void runForPlayer(Plugin plugin, Player player, Runnable task, Runnable retired) {
        if (player == null || task == null || plugin == null) {
            return;
        }
        player.getScheduler().run(plugin, scheduledTask -> task.run(), retired);
    }

    public static void runForPlayerLater(Plugin plugin, Player player, Runnable task, long delayTicks) {
        if (player == null || task == null || plugin == null) {
            return;
        }
        long delay = Math.max(1L, delayTicks);
        player.getScheduler().runDelayed(plugin, scheduledTask -> task.run(), null, delay);
    }

    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null || task == null || plugin == null) {
            return;
        }
        entity.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }

    public static void runAtChunk(Plugin plugin, World world, int chunkX, int chunkZ, Runnable task) {
        if (plugin == null || world == null || task == null) {
            return;
        }
        Bukkit.getRegionScheduler().run(plugin, world, chunkX, chunkZ, scheduledTask -> task.run());
    }

    public static ScheduledTask runAsyncTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        long delayMs = Math.max(1L, delayTicks) * 50L;
        long periodMs = Math.max(1L, periodTicks) * 50L;
        return Bukkit.getAsyncScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(),
                delayMs, periodMs, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    /** True when the calling thread may touch this location right now (always true off Folia). */
    public static boolean ownsLocation(World world, int blockX, int blockZ) {
        if (!FOLIA) {
            return true;
        }
        try {
            return Bukkit.isOwnedByCurrentRegion(world, blockX >> 4, blockZ >> 4);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void cancel(ScheduledTask task) {
        if (task != null) {
            try {
                task.cancel();
            } catch (Throwable ignored) {
            }
        }
    }
}

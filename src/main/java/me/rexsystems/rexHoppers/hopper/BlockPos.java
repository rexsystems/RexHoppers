package me.rexsystems.rexHoppers.hopper;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Objects;

/** A block position that does not hold a world reference, so it is safe to keep forever. */
public record BlockPos(String world, int x, int y, int z) {

    public BlockPos {
        Objects.requireNonNull(world, "world");
    }

    public static BlockPos of(Block block) {
        return new BlockPos(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    public static BlockPos of(Location location) {
        return new BlockPos(location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public int chunkX() {
        return x >> 4;
    }

    public int chunkZ() {
        return z >> 4;
    }

    public long chunkKey() {
        return ChunkKeys.key(chunkX(), chunkZ());
    }

    public double distanceSquared(BlockPos other) {
        double dx = x - other.x;
        double dy = y - other.y;
        double dz = z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    public boolean sameWorld(BlockPos other) {
        return other != null && world.equals(other.world);
    }

    public World bukkitWorld() {
        return Bukkit.getWorld(world);
    }

    public Location toLocation(World world) {
        return new Location(world, x, y, z);
    }

    /** {@code world,x,y,z}. World names cannot contain commas on any supported platform. */
    public String serialize() {
        return world + "," + x + "," + y + "," + z;
    }

    public static BlockPos parse(String value) {
        if (value == null) {
            return null;
        }
        int last = value.lastIndexOf(',');
        if (last < 0) {
            return null;
        }
        int middle = value.lastIndexOf(',', last - 1);
        int first = middle < 0 ? -1 : value.lastIndexOf(',', middle - 1);
        if (first <= 0) {
            return null;
        }
        try {
            return new BlockPos(value.substring(0, first),
                    Integer.parseInt(value.substring(first + 1, middle).trim()),
                    Integer.parseInt(value.substring(middle + 1, last).trim()),
                    Integer.parseInt(value.substring(last + 1).trim()));
        } catch (NumberFormatException failure) {
            return null;
        }
    }

    public String pretty() {
        return x + ", " + y + ", " + z + " (" + world + ")";
    }
}

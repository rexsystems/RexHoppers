package me.rexsystems.rexHoppers.hopper;

public final class ChunkKeys {

    private ChunkKeys() {
    }

    public static long key(int chunkX, int chunkZ) {
        return ((long) chunkZ << 32) | (chunkX & 0xFFFFFFFFL);
    }

    public static int x(long key) {
        return (int) key;
    }

    public static int z(long key) {
        return (int) (key >> 32);
    }
}

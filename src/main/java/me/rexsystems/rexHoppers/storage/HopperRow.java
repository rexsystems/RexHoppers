package me.rexsystems.rexHoppers.storage;

/** One database row, already turned into plain values. */
public record HopperRow(String id, String world, int x, int y, int z, String type, int level,
                        String owner, String ownerName, String data, long placedAt) {
}

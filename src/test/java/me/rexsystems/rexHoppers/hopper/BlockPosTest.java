package me.rexsystems.rexHoppers.hopper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BlockPosTest {

    @Test
    void serializeRoundTrip() {
        BlockPos pos = new BlockPos("world_nether", -17, 64, 300);
        assertEquals(pos, BlockPos.parse(pos.serialize()));
    }

    @Test
    void worldNamesMayContainCommas() {
        BlockPos pos = new BlockPos("odd,name", 1, 2, 3);
        assertEquals(pos, BlockPos.parse(pos.serialize()));
    }

    @Test
    void brokenValuesGiveNull() {
        assertNull(BlockPos.parse("world,1,2"));
        assertNull(BlockPos.parse("world,a,2,3"));
        assertNull(BlockPos.parse(null));
    }

    @Test
    void chunkMathHandlesNegatives() {
        BlockPos pos = new BlockPos("w", -1, 0, -17);
        assertEquals(-1, pos.chunkX());
        assertEquals(-2, pos.chunkZ());
        long key = pos.chunkKey();
        assertEquals(-1, ChunkKeys.x(key));
        assertEquals(-2, ChunkKeys.z(key));
    }
}

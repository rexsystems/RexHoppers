package me.rexsystems.rexHoppers.storage;

import me.rexsystems.rexHoppers.config.FilterMode;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HopperCodecTest {

    @Test
    void everythingSurvivesARoundTrip() {
        UUID owner = UUID.randomUUID();
        UUID friend = UUID.randomUUID();
        RexHopper hopper = new RexHopper(UUID.randomUUID(), new BlockPos("world", 10, 70, -5), "chunk", 3, owner, "Alex", 1234L);
        synchronized (hopper.lock()) {
            hopper.storage().capacity(10_000);
            hopper.storage().add("M:WHEAT", 500);
            hopper.storage().add("B:abc+/=", 2);
        }
        hopper.trust(friend);
        hopper.addXp(77);
        hopper.filterMode(FilterMode.BLACKLIST);
        hopper.addFilter(false, "ROTTEN_FLESH", 9);
        hopper.addFilter(true, "COBBLESTONE", 9);
        hopper.addLink(new BlockPos("world", 12, 70, -5));
        hopper.toggles(false, true, false, true);
        hopper.countSale(40, 12.5);

        HopperRow row = HopperCodec.toRow(hopper);
        RexHopper back = HopperCodec.fromRow(row);

        assertNotNull(back);
        assertEquals(hopper.id(), back.id());
        assertEquals(hopper.pos(), back.pos());
        assertEquals("chunk", back.type());
        assertEquals(3, back.level());
        assertEquals(owner, back.owner());
        assertEquals("Alex", back.ownerName());
        assertEquals(1234L, back.placedAt());
        synchronized (back.lock()) {
            assertEquals(500, back.storage().amount("M:WHEAT"));
            assertEquals(2, back.storage().amount("B:abc+/="));
        }
        assertTrue(back.canUse(friend));
        assertEquals(77, back.xp());
        assertEquals(FilterMode.BLACKLIST, back.filterMode());
        assertEquals(List.of("ROTTEN_FLESH"), back.filter());
        assertTrue(back.voids("COBBLESTONE"));
        assertEquals(List.of(new BlockPos("world", 12, 70, -5)), back.links());
        assertFalse(back.collect());
        assertTrue(back.autoSell());
        assertFalse(back.autoSmelt());
        assertEquals(40, back.sold());
        assertEquals(12.5, back.earned(), 1e-9);
        assertFalse(back.dirty());
    }

    @Test
    void brokenJsonStillLoadsTheHopper() {
        HopperRow row = new HopperRow(UUID.randomUUID().toString(), "world", 0, 64, 0, "chunk", 1,
                UUID.randomUUID().toString(), "Alex", "{not json", 0L);
        RexHopper hopper = HopperCodec.fromRow(row);
        assertNotNull(hopper);
        synchronized (hopper.lock()) {
            assertTrue(hopper.storage().isEmpty());
        }
    }

    @Test
    void rowWithoutIdIsSkipped() {
        assertNull(HopperCodec.fromRow(new HopperRow("nope", "world", 0, 0, 0, "chunk", 1, "", "?", "", 0L)));
    }
}

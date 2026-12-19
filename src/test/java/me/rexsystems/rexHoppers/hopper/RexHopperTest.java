package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.config.FilterMode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RexHopperTest {

    private static RexHopper hopper() {
        return new RexHopper(UUID.randomUUID(), new BlockPos("world", 0, 64, 0), "chunk", 1, UUID.randomUUID(), "Alex", 0L);
    }

    @Test
    void linksRotateSoEveryLinkGetsItsTurn() {
        RexHopper hopper = hopper();
        BlockPos a = new BlockPos("world", 1, 64, 0);
        BlockPos b = new BlockPos("world", 2, 64, 0);
        BlockPos c = new BlockPos("world", 3, 64, 0);
        hopper.addLink(a);
        hopper.addLink(b);
        hopper.addLink(c);
        assertEquals(List.of(a, b, c), hopper.linksRotated());
        assertEquals(List.of(b, c, a), hopper.linksRotated());
        assertEquals(List.of(c, a, b), hopper.linksRotated());
    }

    @Test
    void duplicateLinksAreRefused() {
        RexHopper hopper = hopper();
        BlockPos a = new BlockPos("world", 1, 64, 0);
        assertTrue(hopper.addLink(a));
        assertFalse(hopper.addLink(a));
    }

    @Test
    void filterRespectsSlots() {
        RexHopper hopper = hopper();
        assertTrue(hopper.addFilter(false, "WHEAT", 2));
        assertTrue(hopper.addFilter(false, "CARROT", 2));
        assertFalse(hopper.addFilter(false, "POTATO", 2));
        hopper.filterMode(FilterMode.WHITELIST);
        assertTrue(hopper.accepts("WHEAT"));
        assertFalse(hopper.accepts("POTATO"));
    }

    @Test
    void voidListIsSeparate() {
        RexHopper hopper = hopper();
        hopper.addFilter(true, "COBBLESTONE", 9);
        assertTrue(hopper.voids("COBBLESTONE"));
        assertTrue(hopper.filter().isEmpty());
    }

    @Test
    void ownerAndTrustedCanUse() {
        UUID owner = UUID.randomUUID();
        UUID friend = UUID.randomUUID();
        RexHopper hopper = new RexHopper(UUID.randomUUID(), new BlockPos("w", 0, 0, 0), "chunk", 1, owner, "A", 0L);
        assertTrue(hopper.canUse(owner));
        assertFalse(hopper.canUse(friend));
        hopper.trust(friend);
        assertTrue(hopper.canUse(friend));
        hopper.untrust(friend);
        assertFalse(hopper.canUse(friend));
    }

    @Test
    void xpTakesOnlyWhatIsThere() {
        RexHopper hopper = hopper();
        hopper.addXp(30);
        assertEquals(30, hopper.takeXp(100));
        assertEquals(0, hopper.takeXp(100));
    }
}

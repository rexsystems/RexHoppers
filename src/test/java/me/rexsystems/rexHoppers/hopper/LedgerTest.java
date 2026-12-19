package me.rexsystems.rexHoppers.hopper;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LedgerTest {

    @Test
    void addStopsAtCapacity() {
        Ledger ledger = new Ledger(100);
        assertEquals(60, ledger.add("M:WHEAT", 60));
        assertEquals(40, ledger.add("M:CARROT", 64));
        assertEquals(0, ledger.add("M:WHEAT", 1));
        assertEquals(100, ledger.total());
        assertEquals(0, ledger.free());
    }

    @Test
    void removeNeverGoesNegative() {
        Ledger ledger = new Ledger(1000);
        ledger.add("M:BONE", 10);
        assertEquals(10, ledger.remove("M:BONE", 50));
        assertEquals(0, ledger.amount("M:BONE"));
        assertEquals(0, ledger.remove("M:BONE", 1));
        assertTrue(ledger.isEmpty());
        assertEquals(0, ledger.kinds());
    }

    @Test
    void forceAddGoesPastCapacityForPutBacks() {
        Ledger ledger = new Ledger(10);
        ledger.add("M:STONE", 10);
        ledger.forceAdd("M:STONE", 5);
        assertEquals(15, ledger.total());
        assertEquals(0, ledger.free());
    }

    @Test
    void rotateMovesFirstKeyToBack() {
        Ledger ledger = new Ledger(1000);
        ledger.add("a", 1);
        ledger.add("b", 1);
        ledger.add("c", 1);
        ledger.rotate();
        assertEquals(List.of("b", "c", "a"), ledger.keys());
    }

    @Test
    void loadSkipsEmptyEntries() {
        Ledger ledger = new Ledger(10);
        ledger.load(Map.of("a", 5L, "b", 0L));
        assertEquals(5, ledger.total());
        assertEquals(1, ledger.kinds());
    }

    @Test
    void lowerCapacityKeepsItemsButTakesNoMore() {
        Ledger ledger = new Ledger(100);
        ledger.add("a", 80);
        ledger.capacity(50);
        assertEquals(80, ledger.total());
        assertEquals(0, ledger.add("a", 1));
    }
}

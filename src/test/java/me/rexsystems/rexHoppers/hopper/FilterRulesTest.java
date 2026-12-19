package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.config.FilterMode;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterRulesTest {

    @Test
    void offTakesEverything() {
        assertTrue(FilterRules.accepts(FilterMode.OFF, Set.of("WHEAT"), "DIAMOND"));
    }

    @Test
    void whitelistTakesOnlyListed() {
        assertTrue(FilterRules.accepts(FilterMode.WHITELIST, Set.of("WHEAT"), "WHEAT"));
        assertFalse(FilterRules.accepts(FilterMode.WHITELIST, Set.of("WHEAT"), "DIAMOND"));
    }

    @Test
    void blacklistTakesAllButListed() {
        assertFalse(FilterRules.accepts(FilterMode.BLACKLIST, Set.of("ROTTEN_FLESH"), "ROTTEN_FLESH"));
        assertTrue(FilterRules.accepts(FilterMode.BLACKLIST, Set.of("ROTTEN_FLESH"), "BONE"));
    }

    @Test
    void emptyWhitelistTakesNothing() {
        assertFalse(FilterRules.accepts(FilterMode.WHITELIST, Set.of(), "WHEAT"));
    }
}

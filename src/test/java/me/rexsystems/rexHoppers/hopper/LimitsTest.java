package me.rexsystems.rexHoppers.hopper;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LimitsTest {

    @Test
    void highestGrantedNumberWins() {
        assertEquals(80, Limits.resolve(50, List.of("rexhoppers.limit.20", "rexhoppers.limit.80"), "rexhoppers.limit."));
    }

    @Test
    void permissionCanLowerTheDefault() {
        assertEquals(5, Limits.resolve(50, List.of("rexhoppers.limit.5"), "rexhoppers.limit."));
    }

    @Test
    void noPermissionKeepsBase() {
        assertEquals(50, Limits.resolve(50, List.of("rexhoppers.limit.chunk.3"), "rexhoppers.limit."));
    }

    @Test
    void typePermissionsAreSeparate() {
        assertEquals(3, Limits.resolve(6, List.of("rexhoppers.limit.chunk.3", "rexhoppers.limit.90"), "rexhoppers.limit.chunk."));
    }

    @Test
    void unlimited() {
        assertEquals(Limits.UNLIMITED, Limits.resolve(50, List.of("rexhoppers.limit.unlimited"), "rexhoppers.limit."));
        assertEquals(Limits.UNLIMITED, Limits.resolve(Limits.UNLIMITED, List.of("rexhoppers.limit.5"), "rexhoppers.limit."));
    }

    @Test
    void typeWithoutOwnLimitStaysWithout() {
        assertEquals(-2, Limits.resolve(-2, List.of(), "rexhoppers.limit.upgraded."));
    }
}

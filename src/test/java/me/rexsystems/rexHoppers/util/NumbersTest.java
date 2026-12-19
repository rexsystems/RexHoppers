package me.rexsystems.rexHoppers.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumbersTest {

    @Test
    void smallNumbersAreGrouped() {
        assertEquals("9,999", Numbers.format(9999, true));
        assertEquals("1,234,567", Numbers.format(1234567, false));
        assertEquals("2.5", Numbers.format(2.5, true));
    }

    @Test
    void bigNumbersAreCompact() {
        assertEquals("12.3K", Numbers.format(12_345, true));
        assertEquals("1.5M", Numbers.format(1_500_000, true));
        assertEquals("1M", Numbers.format(999_999, true));
    }

    @Test
    void durations() {
        assertEquals("45s", Numbers.duration(45));
        assertEquals("1m", Numbers.duration(60));
        assertEquals("2m 5s", Numbers.duration(125));
        assertEquals("1h 30m", Numbers.duration(5400));
    }
}

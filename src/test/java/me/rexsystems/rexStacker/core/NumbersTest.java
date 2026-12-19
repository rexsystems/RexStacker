package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NumbersTest {

    @Test
    void grouped() {
        assertEquals("1,234,567", Numbers.format(1_234_567, false));
        assertEquals("999", Numbers.format(999, true));
    }

    @Test
    void compact() {
        assertEquals("1.2k", Numbers.format(1_250, true));
        assertEquals("3.4M", Numbers.format(3_499_999, true));
        assertEquals("10k", Numbers.format(10_000, true));
    }

    @Test
    void parse() {
        assertEquals(12, Numbers.parseInt(" 12 "));
        assertNull(Numbers.parseInt("x"));
    }
}

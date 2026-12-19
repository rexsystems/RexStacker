package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeathModeTest {

    @Test
    void singleKillsOne() {
        assertEquals(1, DeathMode.SINGLE.kills(50, 5, false));
    }

    @Test
    void allKillsWholeStack() {
        assertEquals(50, DeathMode.ALL.kills(50, 5, false));
    }

    @Test
    void amountIsCappedByStack() {
        assertEquals(5, DeathMode.AMOUNT.kills(50, 5, false));
        assertEquals(3, DeathMode.AMOUNT.kills(3, 5, false));
        assertEquals(1, DeathMode.AMOUNT.kills(10, 0, false));
    }

    @Test
    void killAllCauseOverridesMode() {
        assertEquals(50, DeathMode.SINGLE.kills(50, 1, true));
    }

    @Test
    void parseFallsBack() {
        assertEquals(DeathMode.ALL, DeathMode.parse("all", DeathMode.SINGLE));
        assertEquals(DeathMode.SINGLE, DeathMode.parse("nonsense", DeathMode.SINGLE));
        assertEquals(DeathMode.SINGLE, DeathMode.parse(null, DeathMode.SINGLE));
    }
}

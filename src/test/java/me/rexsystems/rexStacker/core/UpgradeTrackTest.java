package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpgradeTrackTest {

    private final UpgradeTrack track = new UpgradeTrack("speed", List.of(
            new UpgradeTrack.Level(100, 0.8),
            new UpgradeTrack.Level(200, 0.6)));

    @Test
    void levelZeroUsesFallback() {
        assertEquals(1.0, track.value(0, 1.0));
    }

    @Test
    void levelsUseTheirValue() {
        assertEquals(0.8, track.value(1, 1.0));
        assertEquals(0.6, track.value(2, 1.0));
        assertEquals(0.6, track.value(99, 1.0));
    }

    @Test
    void nextLevelAndMax() {
        assertEquals(100, track.next(0).cost());
        assertEquals(200, track.next(1).cost());
        assertNull(track.next(2));
        assertTrue(track.isMax(2));
        assertEquals(2, track.maxLevel());
    }

    @Test
    void emptyTrackIsAlwaysMax() {
        UpgradeTrack empty = new UpgradeTrack("range", null);
        assertTrue(empty.isMax(0));
        assertEquals(16.0, empty.value(3, 16.0));
    }
}

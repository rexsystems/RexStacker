package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CycleGateTest {

    @Test
    void firstSpawnOfATickOnly() {
        CycleGate gate = new CycleGate();
        long key = CycleGate.blockKey(1, 10, 64, -20);
        assertTrue(gate.first(key, 100));
        assertFalse(gate.first(key, 100));
        assertFalse(gate.first(key, 100));
        assertTrue(gate.first(key, 300));
    }

    @Test
    void differentSpawnersAreIndependent() {
        CycleGate gate = new CycleGate();
        assertTrue(gate.first(CycleGate.blockKey(1, 0, 64, 0), 5));
        assertTrue(gate.first(CycleGate.blockKey(1, 1, 64, 0), 5));
        assertTrue(gate.first(CycleGate.blockKey(2, 0, 64, 0), 5));
    }

    @Test
    void oldEntriesAreSwept() {
        CycleGate gate = new CycleGate();
        for (int i = 0; i < 100; i++) {
            gate.first(CycleGate.blockKey(1, i, 64, 0), 10);
        }
        gate.first(CycleGate.blockKey(1, 0, 70, 0), 1000);
        assertTrue(gate.size() <= 2);
    }

    @Test
    void keysDifferForNegativeCoordinates() {
        assertNotEquals(CycleGate.blockKey(1, -1, 64, 0), CycleGate.blockKey(1, 1, 64, 0));
        assertNotEquals(CycleGate.blockKey(1, 0, -5, 0), CycleGate.blockKey(1, 0, 5, 0));
    }
}

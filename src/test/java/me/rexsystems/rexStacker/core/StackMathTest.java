package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StackMathTest {

    @Test
    void mergeFitsCompletely() {
        StackMath.Merge merge = StackMath.merge(10, 5, 100);
        assertEquals(15, merge.target());
        assertTrue(merge.sourceEmpty());
    }

    @Test
    void mergeOverflowKeepsRemainder() {
        StackMath.Merge merge = StackMath.merge(90, 25, 100);
        assertEquals(100, merge.target());
        assertEquals(15, merge.source());
    }

    @Test
    void mergeIntoFullStackChangesNothing() {
        StackMath.Merge merge = StackMath.merge(100, 7, 100);
        assertEquals(100, merge.target());
        assertEquals(7, merge.source());
    }

    @Test
    void mergeNeverOverflowsInt() {
        StackMath.Merge merge = StackMath.merge(Integer.MAX_VALUE - 1, Integer.MAX_VALUE, 0);
        assertEquals(Integer.MAX_VALUE, merge.target());
        assertEquals(Integer.MAX_VALUE - 1, merge.source());
    }

    @Test
    void mergeConservesTotal() {
        for (int target = 1; target < 60; target += 7) {
            for (int source = 1; source < 60; source += 5) {
                StackMath.Merge merge = StackMath.merge(target, source, 50);
                assertEquals(target + source, merge.target() + merge.source());
            }
        }
    }

    @Test
    void smallerStackMovesIntoBigger() {
        assertTrue(StackMath.aIntoB(3, 1, 10, 2));
        assertFalse(StackMath.aIntoB(10, 1, 3, 2));
    }

    @Test
    void olderEntityWinsATie() {
        assertTrue(StackMath.aIntoB(5, 20, 5, 10));
        assertFalse(StackMath.aIntoB(5, 10, 5, 20));
    }

    @Test
    void zeroMaxMeansUnlimited() {
        assertEquals(Integer.MAX_VALUE, StackMath.clampMax(0));
        assertEquals(250, StackMath.clampMax(250));
    }
}

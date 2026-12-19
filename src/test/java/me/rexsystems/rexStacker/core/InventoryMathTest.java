package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InventoryMathTest {

    @Test
    void emptyInventoryHoldsFullStacks() {
        assertEquals(36 * 64, InventoryMath.capacity(new int[36], new boolean[36], 64));
    }

    @Test
    void partialSimilarStacksCount() {
        int[] amounts = {10, 64, 0, 30};
        boolean[] similar = {true, true, false, false};
        // 54 more in slot 0, 64 in the empty slot, nothing in the full or different ones.
        assertEquals(54 + 64, InventoryMath.capacity(amounts, similar, 64));
    }

    @Test
    void unstackableItems() {
        assertEquals(3, InventoryMath.capacity(new int[]{0, 0, 0, 1}, new boolean[]{false, false, false, true}, 1));
    }
}

package me.rexsystems.rexStacker.core;

public final class InventoryMath {

    private InventoryMath() {
    }

    /**
     * How many items fit in an inventory.
     *
     * @param amounts  amount per slot, 0 for an empty slot
     * @param similar  whether the item in each slot is the same as the one being added
     * @param maxStack max stack size of the item
     */
    public static long capacity(int[] amounts, boolean[] similar, int maxStack) {
        int max = Math.max(1, maxStack);
        long free = 0;
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] <= 0) {
                free += max;
            } else if (similar[i] && amounts[i] < max) {
                free += max - amounts[i];
            }
        }
        return free;
    }
}

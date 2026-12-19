package me.rexsystems.rexStacker.core;

/**
 * Extra kills roll the real loot table up to a cap. Past the cap, the rolled drops are
 * scaled so a kill of 5,000 mobs costs the same as a kill of 64.
 */
public final class LootMath {

    private LootMath() {
    }

    public static int rolls(int extraKills, int cap) {
        if (extraKills <= 0) {
            return 0;
        }
        if (cap <= 0) {
            return extraKills;
        }
        return Math.min(extraKills, cap);
    }

    public static double factor(int extraKills, int rolls) {
        if (rolls <= 0 || extraKills <= rolls) {
            return 1.0;
        }
        return (double) extraKills / rolls;
    }

    /**
     * Scales an amount and rounds the remainder by chance, so the expected value is exact.
     *
     * @param random a number in [0, 1)
     */
    public static long scale(long amount, double factor, double random) {
        if (amount <= 0) {
            return 0;
        }
        double exact = amount * factor;
        long whole = (long) Math.floor(exact);
        if (random < exact - whole) {
            whole++;
        }
        return whole;
    }

    /** Experience for a death of {@code kills} mobs, without overflowing. */
    public static int experience(int single, int kills, boolean multiply) {
        if (!multiply || kills <= 1) {
            return single;
        }
        long total = (long) single * kills;
        return (int) Math.min(Integer.MAX_VALUE, total);
    }
}

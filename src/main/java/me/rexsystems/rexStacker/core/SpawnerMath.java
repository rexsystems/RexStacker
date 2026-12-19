package me.rexsystems.rexStacker.core;

import java.util.random.RandomGenerator;

public final class SpawnerMath {

    private SpawnerMath() {
    }

    public record Delays(int min, int max) {
    }

    /**
     * Mobs that a stack of spawners spawns in one cycle: every spawner in the stack rolls
     * between 1 and its spawn count, like a vanilla spawner with free space around it.
     */
    public static long cycleTotal(int stackSize, int spawnCount, RandomGenerator random) {
        int stack = Math.max(1, stackSize);
        int count = Math.max(1, spawnCount);
        if (count == 1) {
            return stack;
        }
        long total = 0;
        for (int i = 0; i < stack; i++) {
            total += 1 + random.nextInt(count);
        }
        return total;
    }

    public static Delays delays(int baseMin, int baseMax, double multiplier) {
        double m = multiplier <= 0 ? 1.0 : multiplier;
        int min = (int) Math.max(1, Math.round(Math.max(0, baseMin) * m));
        int max = (int) Math.max(1, Math.round(Math.max(1, baseMax) * m));
        if (max < min) {
            max = min;
        }
        return new Delays(min, max);
    }

    /** Vanilla experience for breaking a spawner without Silk Touch: 15 to 43. */
    public static int breakExperience(RandomGenerator random) {
        return 15 + random.nextInt(15) + random.nextInt(15);
    }

    /** How many of {@code count} spawners survive a drop chance in percent. */
    public static int rollDrops(int count, double chancePercent, RandomGenerator random) {
        if (chancePercent <= 0 || count <= 0) {
            return 0;
        }
        if (chancePercent >= 100) {
            return count;
        }
        int dropped = 0;
        for (int i = 0; i < count; i++) {
            if (random.nextDouble() * 100.0 < chancePercent) {
                dropped++;
            }
        }
        return dropped;
    }
}

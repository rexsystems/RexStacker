package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnerMathTest {

    @Test
    void cycleTotalStaysInRange() {
        SplittableRandom random = new SplittableRandom(1);
        for (int i = 0; i < 1000; i++) {
            long total = SpawnerMath.cycleTotal(10, 4, random);
            assertTrue(total >= 10 && total <= 40, "total " + total);
        }
    }

    @Test
    void cycleTotalAveragesLikeTenSpawners() {
        SplittableRandom random = new SplittableRandom(7);
        long sum = 0;
        int runs = 20_000;
        for (int i = 0; i < runs; i++) {
            sum += SpawnerMath.cycleTotal(10, 4, random);
        }
        assertEquals(25.0, (double) sum / runs, 0.1);
    }

    @Test
    void spawnCountOfOneIsExact() {
        assertEquals(7, SpawnerMath.cycleTotal(7, 1, new SplittableRandom()));
    }

    @Test
    void delaysScaleAndStayOrdered() {
        SpawnerMath.Delays delays = SpawnerMath.delays(200, 800, 0.5);
        assertEquals(100, delays.min());
        assertEquals(400, delays.max());
        SpawnerMath.Delays tiny = SpawnerMath.delays(200, 800, 0.0001);
        assertTrue(tiny.min() >= 1 && tiny.max() >= tiny.min());
        SpawnerMath.Delays swapped = SpawnerMath.delays(900, 100, 1.0);
        assertTrue(swapped.max() >= swapped.min());
    }

    @Test
    void breakExperienceMatchesVanillaRange() {
        SplittableRandom random = new SplittableRandom(3);
        for (int i = 0; i < 1000; i++) {
            int xp = SpawnerMath.breakExperience(random);
            assertTrue(xp >= 15 && xp <= 43);
        }
    }

    @Test
    void dropRolls() {
        SplittableRandom random = new SplittableRandom(5);
        assertEquals(0, SpawnerMath.rollDrops(10, 0, random));
        assertEquals(10, SpawnerMath.rollDrops(10, 100, random));
        int dropped = SpawnerMath.rollDrops(10_000, 25, random);
        assertTrue(dropped > 2300 && dropped < 2700, "dropped " + dropped);
    }
}

package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootMathTest {

    @Test
    void rollsAreCapped() {
        assertEquals(10, LootMath.rolls(10, 64));
        assertEquals(64, LootMath.rolls(5000, 64));
        assertEquals(0, LootMath.rolls(0, 64));
        assertEquals(700, LootMath.rolls(700, 0));
    }

    @Test
    void factorScalesUpPastCap() {
        assertEquals(1.0, LootMath.factor(10, 10));
        assertEquals(5000 / 64.0, LootMath.factor(5000, 64), 1e-9);
    }

    @Test
    void scaleKeepsExpectedValue() {
        Random random = new Random(42);
        long total = 0;
        int runs = 100_000;
        for (int i = 0; i < runs; i++) {
            total += LootMath.scale(3, 2.5, random.nextDouble());
        }
        double average = (double) total / runs;
        assertEquals(7.5, average, 0.05);
    }

    @Test
    void scaleOfWholeFactorIsExact() {
        assertEquals(30, LootMath.scale(10, 3.0, 0.99));
        assertEquals(0, LootMath.scale(0, 3.0, 0.0));
    }

    @Test
    void experienceMultipliesWithoutOverflow() {
        assertEquals(50, LootMath.experience(5, 10, true));
        assertEquals(5, LootMath.experience(5, 10, false));
        assertEquals(Integer.MAX_VALUE, LootMath.experience(Integer.MAX_VALUE, 5, true));
        assertTrue(LootMath.experience(1, 1, true) == 1);
    }
}

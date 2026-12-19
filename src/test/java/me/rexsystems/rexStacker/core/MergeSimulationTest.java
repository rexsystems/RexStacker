package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Models a mob farm without a server: mobs appear at random spots and every stack merges
 * with stacks in range, using the same arithmetic as the plugin. Checks that no mob is ever
 * lost or created and shows how many entities are left.
 */
class MergeSimulationTest {

    private static final class Stack {
        final double x;
        final double z;
        final int id;
        int size;

        Stack(double x, double z, int id, int size) {
            this.x = x;
            this.z = z;
            this.id = id;
            this.size = size;
        }
    }

    private static List<Stack> simulate(int mobs, double area, double radius, int max, long seed) {
        SplittableRandom random = new SplittableRandom(seed);
        List<Stack> stacks = new ArrayList<>();
        for (int i = 0; i < mobs; i++) {
            stacks.add(new Stack(random.nextDouble() * area, random.nextDouble() * area, i, 1));
        }
        // A few passes of the periodic check, like several check intervals going by.
        for (int pass = 0; pass < 4; pass++) {
            for (int i = 0; i < stacks.size(); i++) {
                Stack a = stacks.get(i);
                if (a.size == 0 || a.size >= max) {
                    continue;
                }
                for (int j = 0; j < stacks.size() && a.size > 0; j++) {
                    Stack b = stacks.get(j);
                    if (b == a || b.size == 0 || b.size >= max) {
                        continue;
                    }
                    double dx = a.x - b.x;
                    double dz = a.z - b.z;
                    if (dx * dx + dz * dz > radius * radius) {
                        continue;
                    }
                    boolean aMoves = StackMath.aIntoB(a.size, a.id, b.size, b.id);
                    Stack source = aMoves ? a : b;
                    Stack target = aMoves ? b : a;
                    StackMath.Merge merge = StackMath.merge(target.size, source.size, max);
                    target.size = merge.target();
                    source.size = merge.source();
                    if (source == a) {
                        break;
                    }
                }
            }
            stacks.removeIf(stack -> stack.size == 0);
        }
        return stacks;
    }

    @Test
    void farmOfTenThousandMobsCollapses() {
        int mobs = 10_000;
        long start = System.nanoTime();
        List<Stack> stacks = simulate(mobs, 12, 5, 250, 11);
        long micros = (System.nanoTime() - start) / 1000;
        int total = stacks.stream().mapToInt(stack -> stack.size).sum();
        assertEquals(mobs, total, "mobs were lost or created");
        assertTrue(stacks.stream().allMatch(stack -> stack.size <= 250), "a stack went past the max");
        // 10,000 mobs in a 12x12 kill room fit in about 40 full stacks.
        assertTrue(stacks.size() <= 80, "still " + stacks.size() + " entities");
        System.out.printf("Farm model: %d mobs -> %d entities (%.1f%% fewer) in %d us%n",
                mobs, stacks.size(), 100.0 * (mobs - stacks.size()) / mobs, micros);
    }

    @Test
    void spreadOutMobsMostlyStaySingle() {
        List<Stack> stacks = simulate(200, 2000, 5, 250, 3);
        int total = stacks.stream().mapToInt(stack -> stack.size).sum();
        assertEquals(200, total);
        assertTrue(stacks.size() > 150, "mobs far apart should not be pulled together");
    }
}

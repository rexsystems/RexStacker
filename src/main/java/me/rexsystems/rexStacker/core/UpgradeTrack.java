package me.rexsystems.rexStacker.core;

import java.util.List;

/**
 * One upgrade path (speed, amount or range). Level 0 is the spawner's default;
 * level N uses the N-th configured entry.
 */
public record UpgradeTrack(String id, List<Level> levels) {

    public record Level(double cost, double value) {
    }

    public UpgradeTrack {
        levels = levels == null ? List.of() : List.copyOf(levels);
    }

    public int maxLevel() {
        return levels.size();
    }

    public int clamp(int level) {
        return Math.max(0, Math.min(level, maxLevel()));
    }

    public boolean isMax(int level) {
        return level >= maxLevel();
    }

    /** The level bought after {@code level}, or null when it is already the highest. */
    public Level next(int level) {
        int index = clamp(level);
        return index >= levels.size() ? null : levels.get(index);
    }

    /** The value at {@code level}, or {@code fallback} at level 0. */
    public double value(int level, double fallback) {
        int index = clamp(level);
        return index == 0 ? fallback : levels.get(index - 1).value();
    }
}

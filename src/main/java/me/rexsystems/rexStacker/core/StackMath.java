package me.rexsystems.rexStacker.core;

/** Pure stack arithmetic, shared by mobs, items and spawners. */
public final class StackMath {

    private StackMath() {
    }

    /** Result of moving a source stack into a target stack. {@code source == 0} means the source is used up. */
    public record Merge(int target, int source) {
        public boolean sourceEmpty() {
            return source <= 0;
        }
    }

    public static Merge merge(int target, int source, int max) {
        int cap = max <= 0 ? Integer.MAX_VALUE : max;
        int t = Math.max(1, target);
        int s = Math.max(0, source);
        if (t >= cap) {
            return new Merge(t, s);
        }
        long total = (long) t + s;
        if (total <= cap) {
            return new Merge((int) total, 0);
        }
        return new Merge(cap, (int) (total - cap));
    }

    /**
     * Decides the direction of a merge so the bigger stack survives and nothing visibly jumps.
     * With equal sizes the older entity (lower id) survives.
     *
     * @return true when A should move into B
     */
    public static boolean aIntoB(int sizeA, int idA, int sizeB, int idB) {
        if (sizeA != sizeB) {
            return sizeA < sizeB;
        }
        return idA > idB;
    }

    /** Clamps a configured size into a sane range. */
    public static int clampMax(int configured) {
        if (configured <= 0) {
            return Integer.MAX_VALUE;
        }
        return configured;
    }
}

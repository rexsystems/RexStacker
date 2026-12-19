package me.rexsystems.rexStacker.core;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Remembers which spawner already spawned in a given tick. The first spawn of a cycle
 * carries the whole cycle's mobs and the rest of that cycle is skipped.
 * One gate per thread (region) keeps this lock-free on Folia.
 */
public final class CycleGate {

    private static final ThreadLocal<CycleGate> PER_THREAD = ThreadLocal.withInitial(CycleGate::new);

    private final Map<Long, Long> lastTick = new HashMap<>();
    private long lastSweep;

    public static CycleGate current() {
        return PER_THREAD.get();
    }

    /** @return true for the first call with this key in this tick */
    public boolean first(long key, long tick) {
        Long previous = lastTick.put(key, tick);
        if (tick - lastSweep > 200) {
            sweep(tick);
        }
        return previous == null || previous != tick;
    }

    private void sweep(long tick) {
        lastSweep = tick;
        Iterator<Map.Entry<Long, Long>> iterator = lastTick.entrySet().iterator();
        while (iterator.hasNext()) {
            if (tick - iterator.next().getValue() > 100) {
                iterator.remove();
            }
        }
    }

    public int size() {
        return lastTick.size();
    }

    /** Packs a block position into one long, like vanilla's BlockPos.asLong, plus a world hash. */
    public static long blockKey(int worldHash, int x, int y, int z) {
        long pos = ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
        return pos * 31 + worldHash;
    }
}

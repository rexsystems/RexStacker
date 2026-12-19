package me.rexsystems.rexStacker.stack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Thread-safe counters for /rexstacker stats and placeholders. Sizes are mirrored here so
 * the numbers can be read from any thread without touching entities.
 */
public final class StackStats {

    private final Map<UUID, Integer> mobs = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> items = new ConcurrentHashMap<>();
    private final LongAdder checks = new LongAdder();
    private final LongAdder nanos = new LongAdder();
    private volatile long checksPerSecond;
    private volatile double msPerSecond;
    private volatile long lastRoll = System.nanoTime();

    public void mob(UUID id, int size) {
        mobs.put(id, Math.max(1, size));
    }

    public void item(UUID id, int amount) {
        items.put(id, Math.max(1, amount));
    }

    public void forget(UUID id) {
        mobs.remove(id);
        items.remove(id);
    }

    public void timed(long elapsedNanos) {
        checks.increment();
        nanos.add(elapsedNanos);
    }

    /** Called once a second by a timer. */
    public void roll() {
        long now = System.nanoTime();
        double seconds = Math.max(0.001, (now - lastRoll) / 1_000_000_000.0);
        lastRoll = now;
        checksPerSecond = Math.round(checks.sumThenReset() / seconds);
        msPerSecond = nanos.sumThenReset() / 1_000_000.0 / seconds;
    }

    public int mobStacks() {
        int count = 0;
        for (int size : mobs.values()) {
            if (size > 1) {
                count++;
            }
        }
        return count;
    }

    public long mobsRepresented() {
        long total = 0;
        for (int size : mobs.values()) {
            total += size;
        }
        return total;
    }

    public int trackedMobEntities() {
        return mobs.size();
    }

    public int itemStacks() {
        int count = 0;
        for (int size : items.values()) {
            if (size > 1) {
                count++;
            }
        }
        return count;
    }

    public long itemsRepresented() {
        long total = 0;
        for (int size : items.values()) {
            total += size;
        }
        return total;
    }

    /** Mob entities that would exist without stacking, minus those that do. */
    public long entitiesSaved() {
        return Math.max(0, mobsRepresented() - mobs.size());
    }

    public long checksPerSecond() {
        return checksPerSecond;
    }

    public double msPerSecond() {
        return msPerSecond;
    }

    public void clear() {
        mobs.clear();
        items.clear();
    }
}

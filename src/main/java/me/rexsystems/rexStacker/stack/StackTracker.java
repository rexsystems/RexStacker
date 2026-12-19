package me.rexsystems.rexStacker.stack;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Gives every stackable mob and item a repeating check on its own entity scheduler.
 * Checks start at a random offset so the work is spread evenly over the interval, and each
 * runs on the thread that owns the entity (works the same on Paper and Folia).
 */
public final class StackTracker implements Listener {

    private record Tracked(Entity entity, ScheduledTask task) {
    }

    private final RexStacker plugin;
    private final Map<UUID, Tracked> tracked = new ConcurrentHashMap<>();

    public StackTracker(RexStacker plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        track(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        untrack(event.getEntity().getUniqueId());
    }

    public void track(Entity entity) {
        if (!plugin.settings().worldEnabled(entity.getWorld().getName())) {
            return;
        }
        int interval;
        if (entity instanceof Mob mob) {
            if (!plugin.settings().mobs().enabled() || !plugin.settings().mobs().typeEnabled(MobStacks.typeName(mob))) {
                return;
            }
            interval = plugin.settings().mobs().checkInterval();
            plugin.stats().mob(mob.getUniqueId(), MobStacks.size(mob));
        } else if (entity instanceof Item item) {
            if (!plugin.settings().items().enabled()) {
                return;
            }
            interval = plugin.settings().items().checkInterval();
            plugin.stats().item(item.getUniqueId(), ItemStacks.amount(item));
        } else {
            return;
        }
        long delay = 1 + ThreadLocalRandom.current().nextInt(interval);
        ScheduledTask task = SchedulerUtils.runForEntityTimer(plugin, entity, scheduled -> check(entity, scheduled), delay, interval);
        if (task == null) {
            return;
        }
        Tracked previous = tracked.put(entity.getUniqueId(), new Tracked(entity, task));
        if (previous != null) {
            previous.task().cancel();
        }
    }

    public void untrack(UUID id) {
        Tracked removed = tracked.remove(id);
        if (removed != null) {
            removed.task().cancel();
        }
        plugin.stats().forget(id);
    }

    private void check(Entity entity, ScheduledTask scheduled) {
        if (!entity.isValid()) {
            scheduled.cancel();
            untrack(entity.getUniqueId());
            return;
        }
        long start = System.nanoTime();
        try {
            if (entity instanceof Mob mob) {
                plugin.mobs().tryMerge(mob);
            } else if (entity instanceof Item item) {
                plugin.items().tryMerge(item);
            }
        } finally {
            plugin.stats().timed(System.nanoTime() - start);
        }
    }

    /** Runs a check for every tracked entity right away. */
    public void checkAll() {
        for (Tracked entry : tracked.values()) {
            Entity entity = entry.entity();
            SchedulerUtils.runForEntity(plugin, entity, () -> check(entity, entry.task()));
        }
    }

    /** Re-creates every task so a new interval from a reload applies at once. */
    public void restart() {
        for (Tracked entry : tracked.values()) {
            entry.task().cancel();
        }
        Map<UUID, Tracked> copy = Map.copyOf(tracked);
        tracked.clear();
        plugin.stats().clear();
        for (Tracked entry : copy.values()) {
            Entity entity = entry.entity();
            SchedulerUtils.runForEntity(plugin, entity, () -> {
                if (entity.isValid()) {
                    track(entity);
                }
            });
        }
    }

    /** Picks up entities that were already loaded before the plugin started (Paper only; Folia starts empty). */
    public void trackLoaded() {
        if (SchedulerUtils.isFolia()) {
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.isValid()) {
                    track(entity);
                }
            }
        }
    }

    public Iterable<Entity> entities() {
        return tracked.values().stream().map(Tracked::entity)::iterator;
    }

    public void shutdown() {
        for (Tracked entry : tracked.values()) {
            entry.task().cancel();
        }
        tracked.clear();
    }
}

package me.rexsystems.rexStacker.util;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.util.function.Consumer;

/**
 * Paper and Folia share the region scheduler API, so every task here runs on the
 * thread that owns the entity, block or chunk it touches.
 */
public final class SchedulerUtils {

    private static final boolean FOLIA = classExists("io.papermc.paper.threadedregions.RegionizedServer");

    private SchedulerUtils() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public static ScheduledTask runSyncTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(),
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    public static void runSync(Plugin plugin, Runnable task) {
        Bukkit.getGlobalRegionScheduler().run(plugin, scheduledTask -> task.run());
    }

    public static void runAtLocation(Plugin plugin, Location location, Runnable task) {
        if (location == null || location.getWorld() == null) {
            runSync(plugin, task);
            return;
        }
        Bukkit.getRegionScheduler().run(plugin, location, scheduledTask -> task.run());
    }

    public static void runAtChunk(Plugin plugin, World world, int chunkX, int chunkZ, Runnable task) {
        Bukkit.getRegionScheduler().run(plugin, world, chunkX, chunkZ, scheduledTask -> task.run());
    }

    /** Runs now when this thread owns the location, otherwise on the owning region. */
    public static void runAtLocationNow(Plugin plugin, Location location, Runnable task) {
        if (location != null && location.getWorld() != null && Bukkit.isOwnedByCurrentRegion(location)) {
            task.run();
            return;
        }
        runAtLocation(plugin, location, task);
    }

    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null || task == null || plugin == null) {
            return;
        }
        entity.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }

    public static void runForEntityLater(Plugin plugin, Entity entity, Runnable task, long delayTicks) {
        if (entity == null || task == null || plugin == null) {
            return;
        }
        entity.getScheduler().runDelayed(plugin, scheduledTask -> task.run(), null, Math.max(1L, delayTicks));
    }

    /** Repeats on the entity's own scheduler until the entity is gone or the task cancels itself. */
    public static ScheduledTask runForEntityTimer(Plugin plugin, Entity entity, Consumer<ScheduledTask> task,
                                                  long delayTicks, long periodTicks) {
        return entity.getScheduler().runAtFixedRate(plugin, task, null,
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }
}

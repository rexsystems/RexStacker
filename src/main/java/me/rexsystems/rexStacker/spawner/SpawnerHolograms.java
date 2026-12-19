package me.rexsystems.rexStacker.spawner;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.config.SpawnerSettings;
import me.rexsystems.rexStacker.core.CycleGate;
import me.rexsystems.rexStacker.core.Numbers;
import me.rexsystems.rexStacker.stack.StackKeys;
import me.rexsystems.rexStacker.util.SchedulerUtils;
import me.rexsystems.rexStacker.util.Texts;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Text above stacked spawners, made of non-persistent text displays: they are never saved,
 * so a crash or a removed plugin can't leave floating text behind.
 */
public final class SpawnerHolograms {

    private final RexStacker plugin;
    private record Shown(UUID id, UUID world, int chunkX, int chunkZ) {
    }

    private final Map<Long, Shown> displays = new ConcurrentHashMap<>();

    public SpawnerHolograms(RexStacker plugin) {
        this.plugin = plugin;
    }

    private static long key(Block block) {
        return CycleGate.blockKey(block.getWorld().getUID().hashCode(), block.getX(), block.getY(), block.getZ());
    }

    /** Call on the thread that owns the block. */
    public void refresh(Block block, SpawnerData data) {
        SpawnerSettings settings = plugin.settings().spawners();
        long key = key(block);
        TextDisplay display = existing(key);
        boolean show = settings.enabled() && settings.hologramEnabled() && data != null
                && data.type() != null && data.size() >= settings.hologramMinAmount();
        if (!show) {
            if (display != null) {
                display.remove();
            }
            displays.remove(key);
            return;
        }
        var text = Texts.amountName(settings.hologramFormat(),
                Numbers.format(data.size(), plugin.settings().compactNumbers()), SpawnerService.mobName(data.type()));
        if (display != null && display.isValid()) {
            display.text(text);
            return;
        }
        Location location = block.getLocation().add(0.5, settings.hologramHeight(), 0.5);
        TextDisplay created = block.getWorld().spawn(location, TextDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setBillboard(Display.Billboard.CENTER);
            spawned.text(text);
            spawned.getPersistentDataContainer().set(StackKeys.HOLOGRAM, PersistentDataType.BYTE, (byte) 1);
        });
        displays.put(key, new Shown(created.getUniqueId(), block.getWorld().getUID(), block.getX() >> 4, block.getZ() >> 4));
    }

    public void remove(Block block) {
        Shown shown = displays.remove(key(block));
        if (shown != null) {
            Entity entity = Bukkit.getEntity(shown.id());
            if (entity != null) {
                entity.remove();
            }
        }
    }

    private TextDisplay existing(long key) {
        Shown shown = displays.get(key);
        if (shown == null) {
            return null;
        }
        Entity entity = Bukkit.getEntity(shown.id());
        return entity instanceof TextDisplay display && display.isValid() ? display : null;
    }

    /** Shows holograms for the stacked spawners in a chunk that just loaded. */
    public void loadChunk(Chunk chunk) {
        SpawnerSettings settings = plugin.settings().spawners();
        if (!settings.enabled() || !settings.hologramEnabled()) {
            return;
        }
        for (BlockState state : chunk.getTileEntities(block -> block.getType() == Material.SPAWNER, false)) {
            if (state instanceof CreatureSpawner spawner) {
                SpawnerData data = SpawnerData.read(spawner);
                if (data.size() >= settings.hologramMinAmount()) {
                    refresh(state.getBlock(), data);
                }
            }
        }
    }

    public void unloadChunk(Chunk chunk) {
        UUID world = chunk.getWorld().getUID();
        int x = chunk.getX();
        int z = chunk.getZ();
        // Displays are not saved, so only our map needs cleaning.
        displays.values().removeIf(shown -> shown.chunkX() == x && shown.chunkZ() == z && shown.world().equals(world));
    }

    /** Builds holograms for already loaded chunks after a start or reload (Paper only). */
    public void loadAll() {
        if (SchedulerUtils.isFolia()) {
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                for (Entity entity : chunk.getEntities()) {
                    if (entity instanceof TextDisplay display
                            && display.getPersistentDataContainer().has(StackKeys.HOLOGRAM, PersistentDataType.BYTE)) {
                        display.remove();
                    }
                }
                loadChunk(chunk);
            }
        }
    }

    /** Removes every hologram (Paper only; on Folia they disappear when their chunks unload). */
    public void removeAll() {
        if (!SchedulerUtils.isFolia()) {
            for (Shown shown : displays.values()) {
                Entity entity = Bukkit.getEntity(shown.id());
                if (entity != null) {
                    entity.remove();
                }
            }
        }
        displays.clear();
    }
}

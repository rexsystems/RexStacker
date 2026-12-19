package me.rexsystems.rexStacker.spawner;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.config.SpawnerSettings;
import me.rexsystems.rexStacker.core.Numbers;
import me.rexsystems.rexStacker.core.SpawnerMath;
import me.rexsystems.rexStacker.core.UpgradeTrack;
import me.rexsystems.rexStacker.stack.StackKeys;
import me.rexsystems.rexStacker.util.Texts;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnerService {

    /** What a spawner item holds. {@code type} is null for an empty spawner. */
    public record ItemData(EntityType type, int perItem, int speed, int amount, int range) {
    }

    private final RexStacker plugin;

    public SpawnerService(RexStacker plugin) {
        this.plugin = plugin;
    }

    public SpawnerSettings settings() {
        return plugin.settings().spawners();
    }

    public static boolean isSpawner(Block block) {
        return block != null && block.getType() == Material.SPAWNER;
    }

    public SpawnerData read(Block block) {
        if (!isSpawner(block) || !(block.getState() instanceof CreatureSpawner spawner)) {
            return null;
        }
        return SpawnerData.read(spawner);
    }

    /** Saves a spawner stack into the block, applies its upgrades and refreshes the hologram. */
    public void write(Block block, SpawnerData data) {
        if (!(block.getState() instanceof CreatureSpawner spawner)) {
            return;
        }
        if (data.type() != null && spawner.getSpawnedType() != data.type()) {
            spawner.setSpawnedType(data.type());
        }
        data.writeData(spawner.getPersistentDataContainer());
        applyValues(spawner, data);
        spawner.update(true, false);
        plugin.holograms().refresh(block, data);
    }

    private int level(UpgradeTrack track, int level) {
        return settings().upgradesEnabled() ? track.clamp(level) : 0;
    }

    public SpawnerMath.Delays delays(SpawnerData data) {
        SpawnerSettings.Defaults defaults = settings().defaults();
        double multiplier = settings().speed().value(level(settings().speed(), data.speed()), 1.0);
        return SpawnerMath.delays(defaults.minDelay(), defaults.maxDelay(), multiplier);
    }

    public int spawnCount(SpawnerData data) {
        int extra = (int) Math.round(settings().spawnAmount().value(level(settings().spawnAmount(), data.amount()), 0));
        return Math.max(1, settings().defaults().spawnCount() + extra);
    }

    public int playerRange(SpawnerData data) {
        SpawnerSettings.Defaults defaults = settings().defaults();
        return (int) Math.max(1, Math.round(settings().range().value(level(settings().range(), data.range()), defaults.playerRange())));
    }

    private void applyValues(CreatureSpawner spawner, SpawnerData data) {
        SpawnerMath.Delays delays = delays(data);
        // Bukkit checks min <= max on every call, so the order depends on the direction.
        if (delays.max() >= spawner.getMinSpawnDelay()) {
            spawner.setMaxSpawnDelay(delays.max());
            spawner.setMinSpawnDelay(delays.min());
        } else {
            spawner.setMinSpawnDelay(delays.min());
            spawner.setMaxSpawnDelay(delays.max());
        }
        if (spawner.getDelay() > delays.max()) {
            spawner.setDelay(delays.max());
        }
        spawner.setSpawnCount(spawnCount(data));
        spawner.setMaxNearbyEntities(settings().defaults().maxNearbyEntities());
        spawner.setRequiredPlayerRange(playerRange(data));
    }

    public static Component mobName(EntityType type) {
        return type == null ? Component.text("Empty") : Component.translatable(type);
    }

    public ItemStack createItem(EntityType type, int stackSize, int speed, int amount, int range) {
        int size = Math.max(1, stackSize);
        ItemStack item = new ItemStack(Material.SPAWNER);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        boolean compact = plugin.settings().compactNumbers();
        Map<String, String> values = new HashMap<>();
        values.put("amount", Numbers.format(size, compact));
        values.put("speed", String.valueOf(speed));
        values.put("spawn_amount", String.valueOf(amount));
        values.put("range", String.valueOf(range));
        Map<String, Component> components = Map.of("name", mobName(type));
        String nameFormat = size > 1 ? settings().itemStackedName() : settings().itemName();
        meta.displayName(Texts.item(Texts.render(nameFormat, values, components)));
        meta.lore(Texts.itemLines(settings().itemLore(), values, components));
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(StackKeys.SPAWNER_TYPE, PersistentDataType.STRING, SpawnerData.typeKey(type));
        if (size > 1) {
            data.set(StackKeys.SPAWNER_SIZE, PersistentDataType.INTEGER, size);
        }
        if (speed > 0) {
            data.set(StackKeys.UPGRADE_SPEED, PersistentDataType.INTEGER, speed);
        }
        if (amount > 0) {
            data.set(StackKeys.UPGRADE_AMOUNT, PersistentDataType.INTEGER, amount);
        }
        if (range > 0) {
            data.set(StackKeys.UPGRADE_RANGE, PersistentDataType.INTEGER, range);
        }
        if (meta instanceof BlockStateMeta stateMeta && type != null) {
            BlockState state = stateMeta.getBlockState();
            if (state instanceof CreatureSpawner spawner) {
                spawner.setSpawnedType(type);
                stateMeta.setBlockState(spawner);
            }
        }
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createItem(SpawnerData data, int stackSize, boolean keepUpgrades) {
        return keepUpgrades
                ? createItem(data.type(), stackSize, data.speed(), data.amount(), data.range())
                : createItem(data.type(), stackSize, 0, 0, 0);
    }

    public ItemData readItem(ItemStack item) {
        if (item == null || item.getType() != Material.SPAWNER) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return new ItemData(null, 1, 0, 0, 0);
        }
        PersistentDataContainer data = meta.getPersistentDataContainer();
        EntityType type = SpawnerData.parseType(data.get(StackKeys.SPAWNER_TYPE, PersistentDataType.STRING));
        if (type == null && meta instanceof BlockStateMeta stateMeta && stateMeta.hasBlockState()
                && stateMeta.getBlockState() instanceof CreatureSpawner spawner) {
            type = spawner.getSpawnedType();
        }
        return new ItemData(type,
                Math.max(1, SpawnerData.get(data, StackKeys.SPAWNER_SIZE, 1)),
                SpawnerData.get(data, StackKeys.UPGRADE_SPEED, 0),
                SpawnerData.get(data, StackKeys.UPGRADE_AMOUNT, 0),
                SpawnerData.get(data, StackKeys.UPGRADE_RANGE, 0));
    }

    /** Whether breaking a spawner with this tool gives the spawner back. */
    public boolean dropsFor(Player player, ItemStack tool) {
        if (player.hasPermission("rexstacker.spawner.nosilk")) {
            return true;
        }
        SpawnerSettings spawners = settings();
        if (!spawners.silkRequired()) {
            return true;
        }
        boolean silk = tool != null && !tool.getType().isAir() && tool.containsEnchantment(Enchantment.SILK_TOUCH);
        if (!silk) {
            return false;
        }
        if (spawners.silkPermission() && !player.hasPermission("rexstacker.spawner.silktouch")) {
            return false;
        }
        double chance = spawners.silkChance();
        return chance >= 100 || ThreadLocalRandom.current().nextDouble() * 100.0 < chance;
    }

    /** Spawner items for {@code count} spawners, as one stacked item or several. */
    public List<ItemStack> items(SpawnerData data, int count, boolean keepUpgrades) {
        List<ItemStack> out = new ArrayList<>();
        if (count <= 0) {
            return out;
        }
        if (count == 1 || keepUpgrades) {
            // A whole stack with upgrades stays one item, so upgrades are never multiplied.
            out.add(createItem(data, count, keepUpgrades));
            return out;
        }
        ItemStack single = createItem(data, 1, false);
        int max = Math.max(1, single.getMaxStackSize());
        int left = count;
        while (left > 0) {
            ItemStack part = single.clone();
            part.setAmount(Math.min(max, left));
            out.add(part);
            left -= part.getAmount();
        }
        return out;
    }

    /** Gives items to a player (dropping what doesn't fit) or drops them at a location. */
    public void deliver(Player player, Location location, List<ItemStack> items, boolean toInventory) {
        Location center = location.clone().add(0.5, 0.5, 0.5);
        for (ItemStack item : items) {
            if (toInventory && player != null) {
                for (ItemStack left : player.getInventory().addItem(item).values()) {
                    center.getWorld().dropItemNaturally(center, left);
                }
            } else {
                center.getWorld().dropItemNaturally(center, item);
            }
        }
    }
}

package me.rexsystems.rexStacker.spawner;

import me.rexsystems.rexStacker.stack.StackKeys;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

/** A spawner stack: its mob, how many spawners it holds and its upgrade levels. */
public record SpawnerData(EntityType type, int size, int speed, int amount, int range) {

    public SpawnerData {
        size = Math.max(1, size);
        speed = Math.max(0, speed);
        amount = Math.max(0, amount);
        range = Math.max(0, range);
    }

    public static SpawnerData read(CreatureSpawner spawner) {
        PersistentDataContainer data = spawner.getPersistentDataContainer();
        return new SpawnerData(
                spawner.getSpawnedType(),
                get(data, StackKeys.SPAWNER_SIZE, 1),
                get(data, StackKeys.UPGRADE_SPEED, 0),
                get(data, StackKeys.UPGRADE_AMOUNT, 0),
                get(data, StackKeys.UPGRADE_RANGE, 0));
    }

    /** Writes the stack data into the state. The caller applies values and calls update(). */
    public void writeData(PersistentDataContainer data) {
        put(data, StackKeys.SPAWNER_SIZE, size, 1);
        put(data, StackKeys.UPGRADE_SPEED, speed, 0);
        put(data, StackKeys.UPGRADE_AMOUNT, amount, 0);
        put(data, StackKeys.UPGRADE_RANGE, range, 0);
    }

    public SpawnerData withSize(int newSize) {
        return new SpawnerData(type, newSize, speed, amount, range);
    }

    public SpawnerData withType(EntityType newType) {
        return new SpawnerData(newType, size, speed, amount, range);
    }

    public SpawnerData withLevels(int newSpeed, int newAmount, int newRange) {
        return new SpawnerData(type, size, newSpeed, newAmount, newRange);
    }

    public SpawnerData withoutUpgrades() {
        return new SpawnerData(type, size, 0, 0, 0);
    }

    public boolean hasUpgrades() {
        return speed > 0 || amount > 0 || range > 0;
    }

    static int get(PersistentDataContainer data, NamespacedKey key, int fallback) {
        Integer value = data.get(key, PersistentDataType.INTEGER);
        return value == null ? fallback : value;
    }

    private static void put(PersistentDataContainer data, NamespacedKey key, int value, int empty) {
        if (value == empty) {
            data.remove(key);
        } else {
            data.set(key, PersistentDataType.INTEGER, value);
        }
    }

    public static String typeKey(EntityType type) {
        return type == null ? "" : type.getKey().toString();
    }

    public static EntityType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        NamespacedKey key = NamespacedKey.fromString(value);
        if (key == null) {
            return null;
        }
        EntityType type = Registry.ENTITY_TYPE.get(key);
        if (type == null || !type.isSpawnable() || !type.isAlive()) {
            return null;
        }
        return type;
    }
}

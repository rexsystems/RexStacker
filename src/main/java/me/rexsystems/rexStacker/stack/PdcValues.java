package me.rexsystems.rexStacker.stack;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Reads values written by other plugins without knowing their type in advance. */
final class PdcValues {

    private static final List<PersistentDataType<?, ?>> TYPES = List.of(
            PersistentDataType.STRING,
            PersistentDataType.INTEGER,
            PersistentDataType.LONG,
            PersistentDataType.DOUBLE,
            PersistentDataType.FLOAT,
            PersistentDataType.SHORT,
            PersistentDataType.BYTE);

    private PdcValues() {
    }

    static Object read(PersistentDataContainer container, NamespacedKey key) {
        for (PersistentDataType<?, ?> type : TYPES) {
            try {
                if (container.has(key, type)) {
                    return container.get(key, type);
                }
            } catch (RuntimeException ignored) {
                // Stored with another type; try the next one.
            }
        }
        return null;
    }

    static boolean has(PersistentDataContainer container, NamespacedKey key) {
        return read(container, key) != null || container.getKeys().contains(key);
    }
}

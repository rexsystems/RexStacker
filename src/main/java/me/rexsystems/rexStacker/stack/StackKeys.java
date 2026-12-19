package me.rexsystems.rexStacker.stack;

import org.bukkit.NamespacedKey;

/** Every value RexStacker keeps lives in persistent data on the entity, block or item itself. */
public final class StackKeys {

    private static final String NS = "rexstacker";

    /** Mobs in a mob stack (absent = 1). */
    public static final NamespacedKey MOB_SIZE = new NamespacedKey(NS, "size");
    /** Set while the custom name shows our stack text, so player names are never overwritten. */
    public static final NamespacedKey NAMED_BY_US = new NamespacedKey(NS, "named");
    /** Spawn reason the mob had when it first appeared. */
    public static final NamespacedKey SPAWN_REASON = new NamespacedKey(NS, "reason");
    /** Items in a ground item pile (absent = the item stack's own amount). */
    public static final NamespacedKey ITEM_AMOUNT = new NamespacedKey(NS, "amount");
    /** Spawners in a spawner stack, on the block and on spawner items. */
    public static final NamespacedKey SPAWNER_SIZE = new NamespacedKey(NS, "spawner_size");
    /** Mob of a spawner item. */
    public static final NamespacedKey SPAWNER_TYPE = new NamespacedKey(NS, "spawner_type");
    public static final NamespacedKey UPGRADE_SPEED = new NamespacedKey(NS, "upgrade_speed");
    public static final NamespacedKey UPGRADE_AMOUNT = new NamespacedKey(NS, "upgrade_amount");
    public static final NamespacedKey UPGRADE_RANGE = new NamespacedKey(NS, "upgrade_range");
    /** Marks our spawner hologram text displays. */
    public static final NamespacedKey HOLOGRAM = new NamespacedKey(NS, "hologram");

    private StackKeys() {
    }
}

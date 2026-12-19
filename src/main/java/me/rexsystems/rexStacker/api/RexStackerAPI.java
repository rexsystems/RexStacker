package me.rexsystems.rexStacker.api;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.spawner.SpawnerData;
import me.rexsystems.rexStacker.stack.ItemStacks;
import me.rexsystems.rexStacker.stack.MobStacks;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;

/**
 * Small API for other plugins. Call every method on the thread that owns the entity or
 * block (the main thread on Paper, its region thread on Folia).
 */
public final class RexStackerAPI {

    private RexStackerAPI() {
    }

    private static RexStacker plugin() {
        return RexStacker.getPlugin(RexStacker.class);
    }

    /** Mobs in this mob's stack, 1 when it is not stacked. */
    public static int getStackSize(Entity entity) {
        return MobStacks.size(entity);
    }

    /** Sets a mob's stack size and updates its name. */
    public static void setStackSize(LivingEntity entity, int size) {
        plugin().mobs().setSize(entity, Math.max(1, size));
    }

    /** Items in a ground item pile. */
    public static int getItemAmount(Item item) {
        return ItemStacks.amount(item);
    }

    public static void setItemAmount(Item item, int amount) {
        plugin().items().setAmount(item, amount);
    }

    /** Spawners in a spawner stack, 0 when the block is not a spawner. */
    public static int getSpawnerStackSize(Block block) {
        SpawnerData data = plugin().spawners().read(block);
        return data == null ? 0 : data.size();
    }

    /** A spawner item holding {@code stackSize} spawners of a mob. */
    public static ItemStack createSpawnerItem(EntityType type, int stackSize) {
        return plugin().spawners().createItem(type, stackSize, 0, 0, 0);
    }
}

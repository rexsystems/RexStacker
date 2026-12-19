package me.rexsystems.rexStacker.stack;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.core.InventoryMath;
import me.rexsystems.rexStacker.core.StackMath;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ItemListener implements Listener {

    private static final ThreadLocal<Boolean> INTERNAL_DROP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final RexStacker plugin;
    private final ItemStacks items;

    public ItemListener(RexStacker plugin, ItemStacks items) {
        this.plugin = plugin;
        this.items = items;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent event) {
        if (INTERNAL_DROP.get()) {
            return;
        }
        if (items.mergeOnSpawn(event.getEntity(), event.getLocation())) {
            event.setCancelled(true);
        }
    }

    /** Vanilla merges would lose the real pile size, so RexStacker does every merge itself. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVanillaMerge(ItemMergeEvent event) {
        Item source = event.getEntity();
        Item target = event.getTarget();
        if (!items.canStack(source) || !items.canStack(target)) {
            if (ItemStacks.oversized(source) || ItemStacks.oversized(target)) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        if (source.getItemStack().isSimilar(target.getItemStack())) {
            items.merge(source, target, StackMath.clampMax(plugin.settings().items().maxStack()));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        Item item = event.getItem();
        if (!ItemStacks.oversized(item)) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            if (!plugin.settings().items().allowMobPickup()) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        int total = ItemStacks.amount(item);
        ItemStack proto = item.getItemStack();
        int added = give(player.getInventory(), proto, total);
        if (added <= 0) {
            return;
        }
        // The client shrinks its copy of the item by the animated amount; leave at least one
        // when part of the pile stays, or the pile would vanish for this player.
        int shown = proto.getAmount();
        int animated = added >= total ? Math.min(added, shown) : Math.min(added, shown - 1);
        if (animated > 0) {
            player.playPickupItemAnimation(item, animated);
        }
        if (added >= total) {
            item.remove();
        } else {
            items.setAmount(item, total - added);
        }
    }

    /**
     * A mob took part of an oversized pile (only with allow-mob-pickup). The entity keeps the
     * shown stack for vanilla to handle, and everything past it becomes its own pile.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobPickupDone(EntityPickupItemEvent event) {
        Item item = event.getItem();
        if (event.getEntity() instanceof Player || !ItemStacks.oversized(item)) {
            return;
        }
        int total = ItemStacks.amount(item);
        ItemStack shown = item.getItemStack();
        int extra = total - shown.getAmount();
        item.getPersistentDataContainer().remove(StackKeys.ITEM_AMOUNT);
        if (extra > 0) {
            drop(item.getLocation(), shown, extra);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        Item item = event.getItem();
        if (!ItemStacks.oversized(item)) {
            return;
        }
        event.setCancelled(true);
        int total = ItemStacks.amount(item);
        int added = give(event.getInventory(), item.getItemStack(), total);
        if (added <= 0) {
            return;
        }
        if (added >= total) {
            item.remove();
        } else {
            items.setAmount(item, total - added);
        }
    }

    /** Drops a new pile without it merging back into anything this tick. */
    private void drop(Location location, ItemStack proto, int amount) {
        ItemStack first = proto.clone();
        first.setAmount(Math.min(amount, Math.max(1, proto.getMaxStackSize())));
        INTERNAL_DROP.set(Boolean.TRUE);
        try {
            Item pile = location.getWorld().dropItem(location, first);
            pile.setPickupDelay(10);
            items.setAmount(pile, amount);
        } finally {
            INTERNAL_DROP.set(Boolean.FALSE);
        }
    }

    /**
     * Adds up to {@code total} of an item to an inventory.
     *
     * @return how many were added
     */
    static int give(Inventory inventory, ItemStack proto, int total) {
        int maxStack = Math.max(1, Math.min(proto.getMaxStackSize(), inventory.getMaxStackSize()));
        ItemStack[] contents = inventory.getStorageContents();
        int[] amounts = new int[contents.length];
        boolean[] similar = new boolean[contents.length];
        for (int i = 0; i < contents.length; i++) {
            ItemStack slot = contents[i];
            if (slot == null || slot.getType().isAir()) {
                amounts[i] = 0;
            } else {
                amounts[i] = slot.getAmount();
                similar[i] = slot.isSimilar(proto);
            }
        }
        long want = Math.min(total, InventoryMath.capacity(amounts, similar, maxStack));
        if (want <= 0) {
            return 0;
        }
        List<ItemStack> batch = new ArrayList<>();
        long remaining = want;
        while (remaining > 0) {
            ItemStack part = proto.clone();
            int amount = (int) Math.min(maxStack, remaining);
            part.setAmount(amount);
            batch.add(part);
            remaining -= amount;
        }
        Map<Integer, ItemStack> left = inventory.addItem(batch.toArray(new ItemStack[0]));
        long leftover = 0;
        for (ItemStack stack : left.values()) {
            leftover += stack.getAmount();
        }
        return (int) (want - leftover);
    }

}

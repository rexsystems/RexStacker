package me.rexsystems.rexStacker.stack;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.api.event.StackMergeEvent;
import me.rexsystems.rexStacker.config.ItemSettings;
import me.rexsystems.rexStacker.config.NameDisplay;
import me.rexsystems.rexStacker.core.Numbers;
import me.rexsystems.rexStacker.core.StackMath;
import me.rexsystems.rexStacker.util.Texts;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Ground item piles. One item entity holds any number of the same item; the entity itself
 * shows at most one normal stack, and the real amount lives in its persistent data.
 */
public final class ItemStacks {

    private final RexStacker plugin;

    public ItemStacks(RexStacker plugin) {
        this.plugin = plugin;
    }

    private ItemSettings settings() {
        return plugin.settings().items();
    }

    public static int amount(Item item) {
        Integer stored = item.getPersistentDataContainer().get(StackKeys.ITEM_AMOUNT, PersistentDataType.INTEGER);
        int shown = item.getItemStack().getAmount();
        return stored == null || stored < shown ? shown : stored;
    }

    /** True when the pile holds more than its item entity shows, so vanilla must not handle it alone. */
    public static boolean oversized(Item item) {
        return amount(item) > item.getItemStack().getAmount();
    }

    public void setAmount(Item item, int total) {
        if (total <= 0) {
            item.remove();
            return;
        }
        ItemStack stack = item.getItemStack();
        int shown = Math.min(total, Math.max(1, stack.getMaxStackSize()));
        PersistentDataContainer data = item.getPersistentDataContainer();
        if (total > shown) {
            data.set(StackKeys.ITEM_AMOUNT, PersistentDataType.INTEGER, total);
        } else {
            data.remove(StackKeys.ITEM_AMOUNT);
        }
        if (stack.getAmount() != shown) {
            stack.setAmount(shown);
            item.setItemStack(stack);
        }
        if (item.isValid()) {
            plugin.stats().item(item.getUniqueId(), total);
        }
        updateName(item, total);
    }

    public void updateName(Item item, int total) {
        NameDisplay display = settings().name();
        PersistentDataContainer data = item.getPersistentDataContainer();
        boolean ours = data.has(StackKeys.NAMED_BY_US, PersistentDataType.BYTE);
        if (display.shows(total)) {
            if (!ours && item.customName() != null) {
                return;
            }
            item.customName(Texts.amountName(display.format(),
                    Numbers.format(total, plugin.settings().compactNumbers()), displayName(item.getItemStack())));
            item.setCustomNameVisible(display.alwaysVisible());
            data.set(StackKeys.NAMED_BY_US, PersistentDataType.BYTE, (byte) 1);
        } else if (ours) {
            item.customName(null);
            item.setCustomNameVisible(false);
            data.remove(StackKeys.NAMED_BY_US);
        }
    }

    public static Component displayName(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            Component name = meta.displayName();
            if (name != null) {
                return name;
            }
        }
        return Component.translatable(stack);
    }

    public boolean canStack(Item item) {
        ItemSettings items = settings();
        if (!items.enabled() || !plugin.settings().worldEnabled(item.getWorld().getName())) {
            return false;
        }
        ItemStack stack = item.getItemStack();
        if (stack.getType().isAir() || !items.allows(stack.getType().name())) {
            return false;
        }
        // Shop displays and protected loot: never touch them.
        if (item.getOwner() != null || item.isUnlimitedLifetime() || !item.canPlayerPickup()) {
            return false;
        }
        if (item.getPickupDelay() > 1200) {
            return false;
        }
        return !MobStacks.playerNamed(item);
    }

    private boolean similar(Item a, Item b) {
        return a.getItemStack().isSimilar(b.getItemStack());
    }

    public void tryMerge(Item item) {
        if (!item.isValid() || !canStack(item)) {
            return;
        }
        int max = StackMath.clampMax(settings().maxStack());
        int amount = amount(item);
        if (amount >= max) {
            return;
        }
        double radius = settings().mergeRadius();
        for (Entity near : item.getNearbyEntities(radius, radius, radius)) {
            if (!(near instanceof Item other) || !other.isValid() || !Bukkit.isOwnedByCurrentRegion(other)) {
                continue;
            }
            int otherAmount = amount(other);
            if (otherAmount >= max || !canStack(other) || !similar(item, other)) {
                continue;
            }
            boolean itemMoves = StackMath.aIntoB(amount, item.getEntityId(), otherAmount, other.getEntityId());
            Item source = itemMoves ? item : other;
            Item target = itemMoves ? other : item;
            if (!merge(source, target, max)) {
                continue;
            }
            if (source == item) {
                return;
            }
            amount = amount(item);
            if (amount >= max) {
                return;
            }
        }
    }

    public boolean merge(Item source, Item target, int max) {
        int sourceAmount = amount(source);
        int targetAmount = amount(target);
        StackMath.Merge result = StackMath.merge(targetAmount, sourceAmount, max);
        if (result.target() == targetAmount) {
            return false;
        }
        StackMergeEvent event = new StackMergeEvent(target, source, targetAmount, sourceAmount, result.target());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        // Keep the younger age, so a pile that keeps growing doesn't despawn with everything in it.
        target.setTicksLived(Math.max(1, Math.min(target.getTicksLived(), source.getTicksLived())));
        setAmount(target, result.target());
        if (result.sourceEmpty()) {
            source.remove();
        } else {
            setAmount(source, result.source());
        }
        return true;
    }

    /** @return true when the spawning item went into a pile and its spawn should be cancelled */
    public boolean mergeOnSpawn(Item item, Location location) {
        if (item.getThrower() != null || !canStack(item)) {
            return false;
        }
        int max = StackMath.clampMax(settings().maxStack());
        int amount = amount(item);
        double radius = settings().mergeRadius();
        Item best = null;
        int bestAmount = 0;
        for (Item other : location.getWorld().getNearbyEntitiesByType(Item.class, location, radius)) {
            if (other == item || !other.isValid() || !Bukkit.isOwnedByCurrentRegion(other)) {
                continue;
            }
            int otherAmount = amount(other);
            if (otherAmount >= max || otherAmount <= bestAmount || !canStack(other) || !similar(item, other)) {
                continue;
            }
            best = other;
            bestAmount = otherAmount;
        }
        if (best == null) {
            return false;
        }
        StackMath.Merge result = StackMath.merge(bestAmount, amount, max);
        StackMergeEvent event = new StackMergeEvent(best, item, bestAmount, amount, result.target());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        setAmount(best, result.target());
        if (result.sourceEmpty()) {
            return true;
        }
        setAmount(item, result.source());
        return false;
    }
}

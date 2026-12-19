package me.rexsystems.rexStacker.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.stack.StackStats;
import org.bukkit.OfflinePlayer;

import java.util.Locale;

/**
 * PlaceholderAPI placeholders, all server-wide:
 * {@code %rexstacker_mob_stacks%}, {@code _mobs}, {@code _item_stacks}, {@code _items},
 * {@code _entities_saved}, {@code _checks_per_second}, {@code _task_ms}.
 */
public final class StackerExpansion extends PlaceholderExpansion {

    private final RexStacker plugin;

    public StackerExpansion(RexStacker plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "rexstacker";
    }

    @Override
    public String getAuthor() {
        return "RexSystems";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        StackStats stats = plugin.stats();
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "mob_stacks" -> String.valueOf(stats.mobStacks());
            case "mobs" -> String.valueOf(stats.mobsRepresented());
            case "item_stacks" -> String.valueOf(stats.itemStacks());
            case "items" -> String.valueOf(stats.itemsRepresented());
            case "entities_saved" -> String.valueOf(stats.entitiesSaved());
            case "checks_per_second" -> String.valueOf(stats.checksPerSecond());
            case "task_ms" -> String.format(Locale.ROOT, "%.2f", stats.msPerSecond());
            default -> null;
        };
    }
}

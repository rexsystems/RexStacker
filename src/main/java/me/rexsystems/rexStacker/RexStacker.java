package me.rexsystems.rexStacker;

import me.rexsystems.rexStacker.command.StackerCommand;
import me.rexsystems.rexStacker.config.ConfigManager;
import me.rexsystems.rexStacker.config.Settings;
import me.rexsystems.rexStacker.hook.StackerExpansion;
import me.rexsystems.rexStacker.hook.VaultHook;
import me.rexsystems.rexStacker.spawner.SpawnerHolograms;
import me.rexsystems.rexStacker.spawner.SpawnerListener;
import me.rexsystems.rexStacker.spawner.SpawnerMenu;
import me.rexsystems.rexStacker.spawner.SpawnerService;
import me.rexsystems.rexStacker.stack.ItemListener;
import me.rexsystems.rexStacker.stack.ItemStacks;
import me.rexsystems.rexStacker.stack.MobListener;
import me.rexsystems.rexStacker.stack.MobStacks;
import me.rexsystems.rexStacker.stack.StackStats;
import me.rexsystems.rexStacker.stack.StackTracker;
import me.rexsystems.rexStacker.util.SchedulerUtils;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bstats.bukkit.Metrics;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class RexStacker extends JavaPlugin {

    /** bStats plugin id from bstats.org. 0 keeps metrics off until an id is registered. */
    private static final int BSTATS_PLUGIN_ID = 36149;

    private ConfigManager configManager;
    private final StackStats stats = new StackStats();
    private MobStacks mobs;
    private ItemStacks items;
    private SpawnerService spawners;
    private SpawnerHolograms holograms;
    private SpawnerMenu menus;
    private StackTracker tracker;
    private StackerExpansion expansion;
    private ScheduledTask statsTask;

    @Override
    public void onEnable() {
        if (!isPaper()) {
            getLogger().severe("RexStacker needs Paper, Purpur or Folia 1.21 or newer. Disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.configManager = new ConfigManager(this);
        this.configManager.load();
        if (BSTATS_PLUGIN_ID > 0) {
            new Metrics(this, BSTATS_PLUGIN_ID);
        }

        this.mobs = new MobStacks(this);
        this.items = new ItemStacks(this);
        this.spawners = new SpawnerService(this);
        this.holograms = new SpawnerHolograms(this);
        this.menus = new SpawnerMenu(this, spawners);
        this.tracker = new StackTracker(this);

        PluginManager plugins = getServer().getPluginManager();
        plugins.registerEvents(tracker, this);
        plugins.registerEvents(new MobListener(this, mobs), this);
        plugins.registerEvents(new ItemListener(this, items), this);
        plugins.registerEvents(new SpawnerListener(this, spawners), this);
        plugins.registerEvents(menus, this);

        StackerCommand command = new StackerCommand(this);
        PluginCommand pluginCommand = getCommand("rexstacker");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }
        if (plugins.isPluginEnabled("PlaceholderAPI")) {
            this.expansion = new StackerExpansion(this);
            this.expansion.register();
        }
        if (settings().spawners().upgradesEnabled()
                && settings().spawners().currency() == me.rexsystems.rexStacker.config.SpawnerSettings.Currency.VAULT
                && !VaultHook.available()) {
            getLogger().info("No Vault economy found. Spawner upgrades need one, or set spawners.upgrades.currency to EXP_LEVELS.");
        }

        this.statsTask = SchedulerUtils.runSyncTimer(this, stats::roll, 20L, 20L);
        tracker.trackLoaded();
        holograms.loadAll();
        getLogger().info("RexStacker enabled.");
    }

    @Override
    public void onDisable() {
        if (statsTask != null) {
            statsTask.cancel();
        }
        if (menus != null) {
            menus.closeAll();
        }
        if (tracker != null) {
            tracker.shutdown();
        }
        if (holograms != null) {
            holograms.removeAll();
        }
        if (expansion != null) {
            expansion.unregister();
        }
        getLogger().info("RexStacker disabled.");
    }

    public void reload() {
        menus.closeAll();
        configManager.load();
        tracker.restart();
        if (!SchedulerUtils.isFolia()) {
            holograms.removeAll();
            holograms.loadAll();
        }
    }

    private static boolean isPaper() {
        try {
            Class.forName("io.papermc.paper.threadedregions.scheduler.EntityScheduler");
            Class.forName("com.destroystokyo.paper.event.entity.EntityAddToWorldEvent");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public Settings settings() {
        return configManager.settings();
    }

    public StackStats stats() {
        return stats;
    }

    public MobStacks mobs() {
        return mobs;
    }

    public ItemStacks items() {
        return items;
    }

    public SpawnerService spawners() {
        return spawners;
    }

    public SpawnerHolograms holograms() {
        return holograms;
    }

    public SpawnerMenu menus() {
        return menus;
    }

    public StackTracker tracker() {
        return tracker;
    }
}

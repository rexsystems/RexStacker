package me.rexsystems.rexStacker.config;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.core.DeathMode;
import me.rexsystems.rexStacker.core.NameFilter;
import me.rexsystems.rexStacker.core.UpgradeTrack;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ConfigManager {

    private final RexStacker plugin;
    private volatile Settings settings;

    public ConfigManager(RexStacker plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        new ConfigAutoUpdater(plugin).update();
        plugin.reloadConfig();
        this.settings = read(plugin.getConfig());
    }

    public Settings settings() {
        return settings;
    }

    private Settings read(FileConfiguration config) {
        Set<String> disabledWorlds = new HashSet<>();
        for (String world : config.getStringList("general.disabled-worlds")) {
            disabledWorlds.add(world.toLowerCase(Locale.ROOT));
        }
        return new Settings(
                Set.copyOf(disabledWorlds),
                config.getBoolean("general.compact-numbers", false),
                readMobs(config),
                readItems(config),
                readSpawners(config),
                readMessages(config),
                config.getStringList("messages.stats"),
                config.getStringList("messages.help"),
                readMenuItems(config));
    }

    private MobSettings readMobs(FileConfiguration config) {
        Map<String, TypeRule> overrides = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("mobs.overrides");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection rule = section.getConfigurationSection(key);
                if (rule == null) {
                    continue;
                }
                overrides.put(NameFilter.normalize(key), new TypeRule(
                        rule.contains("enabled") ? rule.getBoolean("enabled") : null,
                        rule.contains("max-stack-size") ? rule.getInt("max-stack-size") : null,
                        rule.contains("merge-radius") ? rule.getDouble("merge-radius") : null,
                        rule.contains("death-mode") ? DeathMode.parse(rule.getString("death-mode"), null) : null,
                        rule.contains("death-amount") ? rule.getInt("death-amount") : null));
            }
        }
        Set<String> killAll = new HashSet<>();
        for (String cause : config.getStringList("mobs.death.kill-all-causes")) {
            killAll.add(NameFilter.normalize(cause));
        }
        return new MobSettings(
                config.getBoolean("mobs.enabled", true),
                config.getInt("mobs.max-stack-size", 250),
                config.getDouble("mobs.merge-radius", 5.0),
                Math.max(5, config.getInt("mobs.check-interval-ticks", 40)),
                config.getBoolean("mobs.require-line-of-sight", true),
                NameFilter.of(config.getString("mobs.types.mode"), config.getStringList("mobs.types.list")),
                NameFilter.of(config.getString("mobs.spawn-reasons.mode"), config.getStringList("mobs.spawn-reasons.list")),
                config.getBoolean("mobs.conditions.stack-babies-with-adults", false),
                config.getBoolean("mobs.conditions.stack-named", false),
                config.getBoolean("mobs.conditions.match-equipment", true),
                List.copyOf(config.getStringList("mobs.ignore-metadata")),
                keys(config.getStringList("mobs.ignore-pdc-keys")),
                keys(config.getStringList("mobs.match-pdc-keys")),
                readName(config, "mobs.name", "<yellow><amount>x</yellow> <white><name></white>"),
                DeathMode.parse(config.getString("mobs.death.mode"), DeathMode.SINGLE),
                Math.max(1, config.getInt("mobs.death.amount", 5)),
                Set.copyOf(killAll),
                config.getInt("mobs.death.loot-roll-cap", 64),
                config.getBoolean("mobs.death.multiply-experience", true),
                config.getBoolean("mobs.transform-whole-stack", true),
                config.getBoolean("mobs.spawner-mobs.disable-ai", false),
                Map.copyOf(overrides));
    }

    private ItemSettings readItems(FileConfiguration config) {
        return new ItemSettings(
                config.getBoolean("items.enabled", true),
                config.getInt("items.max-stack-size", 100000),
                Math.max(0.5, Math.min(16.0, config.getDouble("items.merge-radius", 3.0))),
                Math.max(5, config.getInt("items.check-interval-ticks", 60)),
                NameFilter.of("blacklist", config.getStringList("items.blacklist")),
                config.getBoolean("items.allow-mob-pickup", false),
                readName(config, "items.name", "<white><amount>x</white> <aqua><name></aqua>"));
    }

    private SpawnerSettings readSpawners(FileConfiguration config) {
        SpawnerSettings.ExplosionMode explosionMode;
        try {
            explosionMode = SpawnerSettings.ExplosionMode.valueOf(
                    config.getString("spawners.explosions.mode", "BREAK_ONE").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            explosionMode = SpawnerSettings.ExplosionMode.BREAK_ONE;
        }
        SpawnerSettings.Currency currency;
        try {
            currency = SpawnerSettings.Currency.valueOf(
                    config.getString("spawners.upgrades.currency", "VAULT").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            currency = SpawnerSettings.Currency.VAULT;
        }
        int minDelay = Math.max(1, config.getInt("spawners.defaults.min-spawn-delay", 200));
        int maxDelay = Math.max(minDelay, config.getInt("spawners.defaults.max-spawn-delay", 800));
        SpawnerSettings.Defaults defaults = new SpawnerSettings.Defaults(
                minDelay,
                maxDelay,
                Math.max(1, config.getInt("spawners.defaults.spawn-count", 4)),
                Math.max(1, config.getInt("spawners.defaults.max-nearby-entities", 6)),
                Math.max(1, config.getInt("spawners.defaults.required-player-range", 16)));
        return new SpawnerSettings(
                config.getBoolean("spawners.enabled", true),
                config.getInt("spawners.max-stack-size", 100),
                Math.max(0, Math.min(8, config.getInt("spawners.merge-radius", 3))),
                config.getBoolean("spawners.pre-stack-spawns", true),
                Math.max(0, config.getInt("spawners.max-nearby-mobs", 0)),
                config.getBoolean("spawners.silk-touch.required", true),
                config.getDouble("spawners.silk-touch.chance", 100.0),
                config.getBoolean("spawners.silk-touch.permission", false),
                config.getBoolean("spawners.drop-to-inventory", false),
                config.getBoolean("spawners.sneak-breaks-whole-stack", true),
                config.getBoolean("spawners.allow-egg-change", false),
                explosionMode,
                config.getDouble("spawners.explosions.drop-chance", 0.0),
                defaults,
                config.getString("spawners.item.name", "<yellow><name> Spawner"),
                config.getString("spawners.item.stacked-name", "<yellow><amount>x <name> Spawner"),
                config.getStringList("spawners.item.lore"),
                config.getBoolean("spawners.hologram.enabled", true),
                Math.max(1, config.getInt("spawners.hologram.min-amount", 2)),
                config.getString("spawners.hologram.format", "<yellow><amount>x</yellow> <white><name> Spawner</white>"),
                config.getDouble("spawners.hologram.height", 1.35),
                config.getBoolean("spawners.menu.enabled", true),
                config.getBoolean("spawners.menu.require-sneak", false),
                config.getString("spawners.menu.title", "<dark_gray><name> Spawner"),
                config.getBoolean("spawners.upgrades.enabled", true),
                currency,
                track(config, "speed"),
                track(config, "spawn-amount"),
                track(config, "range"));
    }

    private UpgradeTrack track(FileConfiguration config, String id) {
        List<UpgradeTrack.Level> levels = new ArrayList<>();
        for (Map<?, ?> raw : config.getMapList("spawners.upgrades." + id + ".levels")) {
            double cost = number(raw.get("cost"), 0);
            double value = number(raw.get("value"), 0);
            levels.add(new UpgradeTrack.Level(Math.max(0, cost), value));
        }
        return new UpgradeTrack(id, levels);
    }

    private static double number(Object raw, double fallback) {
        if (raw instanceof Number number) {
            return number.doubleValue();
        }
        if (raw != null) {
            try {
                return Double.parseDouble(raw.toString().trim());
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return fallback;
    }

    private NameDisplay readName(FileConfiguration config, String path, String fallbackFormat) {
        return new NameDisplay(
                config.getBoolean(path + ".enabled", true),
                config.getString(path + ".format", fallbackFormat),
                config.getBoolean(path + ".always-visible", true),
                config.getInt(path + ".min-amount", 2));
    }

    private List<NamespacedKey> keys(List<String> raw) {
        List<NamespacedKey> keys = new ArrayList<>();
        for (String entry : raw) {
            NamespacedKey key = entry == null ? null : NamespacedKey.fromString(entry.trim().toLowerCase(Locale.ROOT));
            if (key != null) {
                keys.add(key);
            } else {
                plugin.getLogger().warning("Ignoring invalid persistent data key '" + entry + "' (use namespace:key).");
            }
        }
        return List.copyOf(keys);
    }

    private Map<String, String> readMessages(FileConfiguration config) {
        Map<String, String> messages = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("messages");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (section.isString(key)) {
                    messages.put(key, section.getString(key, ""));
                }
            }
        }
        messages.putIfAbsent("prefix", "<dark_gray>[<gold>Stacker</gold>]</dark_gray> ");
        return Map.copyOf(messages);
    }

    private Map<String, MenuItemSpec> readMenuItems(FileConfiguration config) {
        Map<String, MenuItemSpec> items = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("menu-items");
        if (section == null) {
            return Map.of();
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection item = section.getConfigurationSection(key);
            if (item == null) {
                continue;
            }
            Material material = Material.matchMaterial(item.getString("material", "STONE"));
            if (material == null || !material.isItem()) {
                plugin.getLogger().warning("Menu item '" + key + "' has an unknown material; using STONE.");
                material = Material.STONE;
            }
            items.put(key, new MenuItemSpec(material, item.getInt("slot", -1),
                    item.getString("name", ""), item.getStringList("lore")));
        }
        return Map.copyOf(items);
    }
}

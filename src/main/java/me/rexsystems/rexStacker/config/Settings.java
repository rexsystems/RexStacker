package me.rexsystems.rexStacker.config;

import java.util.List;
import java.util.Map;
import java.util.Set;

public record Settings(
        Set<String> disabledWorlds,
        boolean compactNumbers,
        MobSettings mobs,
        ItemSettings items,
        SpawnerSettings spawners,
        Map<String, String> messages,
        List<String> stats,
        List<String> help,
        Map<String, MenuItemSpec> menuItems
) {

    public boolean worldEnabled(String world) {
        return world != null && !disabledWorlds.contains(world.toLowerCase(java.util.Locale.ROOT));
    }

    public String message(String key) {
        String raw = messages.getOrDefault(key, "");
        return raw.replace("<prefix>", messages.getOrDefault("prefix", ""));
    }

    public MenuItemSpec menuItem(String key) {
        return menuItems.get(key);
    }
}

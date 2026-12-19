package me.rexsystems.rexStacker.config;

import me.rexsystems.rexStacker.core.UpgradeTrack;

import java.util.List;

public record SpawnerSettings(
        boolean enabled,
        int maxStack,
        int mergeRadius,
        boolean preStackSpawns,
        int maxNearbyMobs,
        boolean silkRequired,
        double silkChance,
        boolean silkPermission,
        boolean dropToInventory,
        boolean sneakBreaksWholeStack,
        boolean allowEggChange,
        ExplosionMode explosionMode,
        double explosionDropChance,
        Defaults defaults,
        String itemName,
        String itemStackedName,
        List<String> itemLore,
        boolean hologramEnabled,
        int hologramMinAmount,
        String hologramFormat,
        double hologramHeight,
        boolean menuEnabled,
        boolean menuRequireSneak,
        String menuTitle,
        boolean upgradesEnabled,
        Currency currency,
        UpgradeTrack speed,
        UpgradeTrack spawnAmount,
        UpgradeTrack range
) {

    public enum ExplosionMode { PROTECT, BREAK_ONE, BREAK_ALL }

    public enum Currency { VAULT, EXP_LEVELS }

    public record Defaults(int minDelay, int maxDelay, int spawnCount, int maxNearbyEntities, int playerRange) {
    }
}

package me.rexsystems.rexStacker.config;

import me.rexsystems.rexStacker.core.NameFilter;

public record ItemSettings(
        boolean enabled,
        int maxStack,
        double mergeRadius,
        int checkInterval,
        NameFilter blacklist,
        boolean allowMobPickup,
        NameDisplay name
) {

    public boolean allows(String material) {
        return enabled && blacklist.allows(material);
    }
}

package me.rexsystems.rexStacker.config;

import me.rexsystems.rexStacker.core.DeathMode;

/** Per mob type values. A null field falls back to the global mob setting. */
public record TypeRule(Boolean enabled, Integer maxStack, Double mergeRadius, DeathMode deathMode, Integer deathAmount) {
}

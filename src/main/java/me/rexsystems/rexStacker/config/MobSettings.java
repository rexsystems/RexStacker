package me.rexsystems.rexStacker.config;

import me.rexsystems.rexStacker.core.DeathMode;
import me.rexsystems.rexStacker.core.NameFilter;
import me.rexsystems.rexStacker.core.StackMath;
import org.bukkit.NamespacedKey;

import java.util.List;
import java.util.Map;
import java.util.Set;

public record MobSettings(
        boolean enabled,
        int maxStack,
        double mergeRadius,
        int checkInterval,
        boolean lineOfSight,
        NameFilter types,
        NameFilter spawnReasons,
        boolean babiesWithAdults,
        boolean stackNamed,
        boolean matchEquipment,
        List<String> ignoreMetadata,
        List<NamespacedKey> ignorePdcKeys,
        List<NamespacedKey> matchPdcKeys,
        NameDisplay name,
        DeathMode deathMode,
        int deathAmount,
        Set<String> killAllCauses,
        int lootRollCap,
        boolean multiplyExperience,
        boolean transformWholeStack,
        boolean spawnerNoAi,
        Map<String, TypeRule> overrides
) {

    private TypeRule rule(String type) {
        return type == null ? null : overrides.get(type);
    }

    public boolean typeEnabled(String type) {
        if (!enabled || !types.allows(type)) {
            return false;
        }
        TypeRule rule = rule(type);
        return rule == null || rule.enabled() == null || rule.enabled();
    }

    public int maxStack(String type) {
        TypeRule rule = rule(type);
        int value = rule != null && rule.maxStack() != null ? rule.maxStack() : maxStack;
        return StackMath.clampMax(value);
    }

    public double mergeRadius(String type) {
        TypeRule rule = rule(type);
        double value = rule != null && rule.mergeRadius() != null ? rule.mergeRadius() : mergeRadius;
        return Math.max(0.5, Math.min(value, 32.0));
    }

    public DeathMode deathMode(String type) {
        TypeRule rule = rule(type);
        return rule != null && rule.deathMode() != null ? rule.deathMode() : deathMode;
    }

    public int deathAmount(String type) {
        TypeRule rule = rule(type);
        return rule != null && rule.deathAmount() != null ? rule.deathAmount() : deathAmount;
    }
}

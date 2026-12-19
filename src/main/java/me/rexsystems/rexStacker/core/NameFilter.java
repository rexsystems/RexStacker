package me.rexsystems.rexStacker.core;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** A blacklist or whitelist of names (mob types, spawn reasons, materials), case-insensitive. */
public record NameFilter(boolean whitelist, Set<String> names) {

    public static NameFilter of(String mode, Collection<String> names) {
        boolean white = mode != null && mode.trim().equalsIgnoreCase("whitelist");
        Set<String> set = new HashSet<>();
        if (names != null) {
            for (String name : names) {
                if (name != null && !name.isBlank()) {
                    set.add(normalize(name));
                }
            }
        }
        return new NameFilter(white, Set.copyOf(set));
    }

    public static NameFilter allowAll() {
        return new NameFilter(false, Set.of());
    }

    public boolean allows(String name) {
        if (name == null) {
            return !whitelist;
        }
        boolean listed = names.contains(normalize(name));
        return whitelist == listed;
    }

    public static String normalize(String name) {
        String value = name.trim().toUpperCase(Locale.ROOT);
        int colon = value.indexOf(':');
        if (colon >= 0 && value.startsWith("MINECRAFT:")) {
            value = value.substring(colon + 1);
        }
        return value.replace(' ', '_').replace('-', '_');
    }
}

package me.rexsystems.rexStacker.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NameFilterTest {

    @Test
    void blacklist() {
        NameFilter filter = NameFilter.of("blacklist", List.of("villager", "minecraft:warden"));
        assertFalse(filter.allows("VILLAGER"));
        assertFalse(filter.allows("WARDEN"));
        assertTrue(filter.allows("ZOMBIE"));
    }

    @Test
    void whitelist() {
        NameFilter filter = NameFilter.of("whitelist", List.of("cow", "iron golem"));
        assertTrue(filter.allows("COW"));
        assertTrue(filter.allows("IRON_GOLEM"));
        assertFalse(filter.allows("PIG"));
    }

    @Test
    void unknownModeIsBlacklist() {
        assertTrue(NameFilter.of("??", List.of()).allows("anything"));
    }
}

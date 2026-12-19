package me.rexsystems.rexStacker.config;

import me.rexsystems.rexStacker.core.DeathMode;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Catches typos in the shipped config.yml and plugin.yml before a server owner sees them. */
class DefaultConfigTest {

    @SuppressWarnings("unchecked")
    private static Map<String, Object> load(String name) {
        InputStream stream = DefaultConfigTest.class.getClassLoader().getResourceAsStream(name);
        assertNotNull(stream, name + " is missing");
        return new Yaml().load(stream);
    }

    @SuppressWarnings("unchecked")
    private static Object at(Map<String, Object> root, String path) {
        Object current = root;
        for (String part : path.split("\\.")) {
            assertTrue(current instanceof Map, "no section above " + path);
            current = ((Map<String, Object>) current).get(part);
        }
        return current;
    }

    @Test
    void configVersionMatchesUpdater() {
        assertEquals(ConfigAutoUpdater.CURRENT_CONFIG_VERSION, at(load("config.yml"), "config-version"));
    }

    @Test
    void deathModeIsValid() {
        Object mode = at(load("config.yml"), "mobs.death.mode");
        assertEquals(DeathMode.SINGLE, DeathMode.parse(String.valueOf(mode), null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void overridesUseKnownKeys() {
        Map<String, Object> overrides = (Map<String, Object>) at(load("config.yml"), "mobs.overrides");
        Set<String> known = Set.of("enabled", "max-stack-size", "merge-radius", "death-mode", "death-amount");
        for (Object rule : overrides.values()) {
            for (String key : ((Map<String, Object>) rule).keySet()) {
                assertTrue(known.contains(key), "unknown override key " + key);
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void upgradeCostsRise() {
        for (String track : List.of("speed", "spawn-amount", "range")) {
            List<Map<String, Object>> levels = (List<Map<String, Object>>) at(load("config.yml"), "spawners.upgrades." + track + ".levels");
            assertFalse(levels.isEmpty(), track);
            double last = -1;
            for (Map<String, Object> level : levels) {
                double cost = ((Number) level.get("cost")).doubleValue();
                assertTrue(cost > last, track + " costs must rise");
                assertNotNull(level.get("value"));
                last = cost;
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void menuSlotsAreUniqueAndInside() {
        Map<String, Object> items = (Map<String, Object>) at(load("config.yml"), "menu-items");
        Set<Integer> slots = new HashSet<>();
        for (Map.Entry<String, Object> entry : items.entrySet()) {
            Map<String, Object> item = (Map<String, Object>) entry.getValue();
            assertNotNull(item.get("material"), entry.getKey());
            Object slot = item.get("slot");
            if (slot == null) {
                continue; // the filler
            }
            int value = ((Number) slot).intValue();
            assertTrue(value >= 0 && value < 27, entry.getKey() + " slot outside the menu");
            assertTrue(slots.add(value), entry.getKey() + " shares a slot");
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyMessageUsedInCodeExists() {
        Map<String, Object> messages = (Map<String, Object>) at(load("config.yml"), "messages");
        for (String key : List.of("no-permission", "reloaded", "player-not-found", "unknown-mob", "invalid-number",
                "given", "spawner-stacked", "spawner-full", "spawner-picked-up", "spawner-not-dropped",
                "spawner-egg-blocked", "spawner-taken", "spawner-take-last", "spawner-added-from-inventory",
                "spawner-none-in-inventory", "spawner-gone", "upgrade-bought", "upgrade-max", "upgrade-no-money",
                "upgrade-no-economy", "cleared", "stacked-now", "inspect-entity", "inspect-spawner", "inspect-nothing",
                "stats", "help")) {
            assertTrue(messages.containsKey(key), "missing message " + key);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void pluginYmlDeclaresCommandAndPermissions() {
        Map<String, Object> plugin = load("plugin.yml");
        assertEquals("me.rexsystems.rexStacker.RexStacker", plugin.get("main"));
        assertEquals(true, plugin.get("folia-supported"));
        assertNotNull(((Map<String, Object>) plugin.get("commands")).get("rexstacker"));
        Map<String, Object> permissions = (Map<String, Object>) plugin.get("permissions");
        for (String permission : List.of("rexstacker.admin", "rexstacker.spawner.place", "rexstacker.spawner.stack",
                "rexstacker.spawner.breakstack", "rexstacker.spawner.silktouch", "rexstacker.spawner.nosilk",
                "rexstacker.spawner.menu", "rexstacker.spawner.upgrade", "rexstacker.spawner.take",
                "rexstacker.spawner.changetype")) {
            assertTrue(permissions.containsKey(permission), "missing permission " + permission);
        }
    }

    @Test
    void userOwnedSectionsAreNotRefilled() {
        assertTrue(ConfigAutoUpdater.isUserOwned("mobs.overrides.IRON_GOLEM.death-mode"));
        assertFalse(ConfigAutoUpdater.isUserOwned("mobs.max-stack-size"));
    }
}

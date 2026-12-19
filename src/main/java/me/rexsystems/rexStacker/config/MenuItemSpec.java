package me.rexsystems.rexStacker.config;

import org.bukkit.Material;

import java.util.List;

public record MenuItemSpec(Material material, int slot, String name, List<String> lore) {
}

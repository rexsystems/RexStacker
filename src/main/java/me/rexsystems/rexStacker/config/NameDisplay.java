package me.rexsystems.rexStacker.config;

public record NameDisplay(boolean enabled, String format, boolean alwaysVisible, int minAmount) {

    public boolean shows(int amount) {
        return enabled && amount >= Math.max(1, minAmount);
    }
}

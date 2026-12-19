package me.rexsystems.rexStacker.core;

import java.util.Locale;

public enum DeathMode {
    SINGLE,
    ALL,
    AMOUNT;

    public static DeathMode parse(String raw, DeathMode fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    /**
     * How many mobs of a stack die from one death.
     *
     * @param size    mobs in the stack, at least 1
     * @param amount  mobs per kill for {@link #AMOUNT}
     * @param killAll true when the damage cause always kills the whole stack
     */
    public int kills(int size, int amount, boolean killAll) {
        int stack = Math.max(1, size);
        if (killAll) {
            return stack;
        }
        return switch (this) {
            case SINGLE -> 1;
            case ALL -> stack;
            case AMOUNT -> Math.max(1, Math.min(stack, amount));
        };
    }
}

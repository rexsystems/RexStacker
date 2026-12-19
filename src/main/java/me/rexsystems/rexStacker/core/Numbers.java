package me.rexsystems.rexStacker.core;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Numbers {

    private static final ThreadLocal<DecimalFormat> GROUPED = ThreadLocal.withInitial(
            () -> new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT)));
    private static final ThreadLocal<DecimalFormat> ONE_DECIMAL = ThreadLocal.withInitial(
            () -> new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    private Numbers() {
    }

    public static String format(long value, boolean compact) {
        if (!compact || Math.abs(value) < 1000) {
            return GROUPED.get().format(value);
        }
        String[] units = {"k", "M", "B", "T"};
        double scaled = value;
        int unit = -1;
        while (Math.abs(scaled) >= 1000 && unit < units.length - 1) {
            scaled /= 1000.0;
            unit++;
        }
        String text = ONE_DECIMAL.get().format(Math.floor(scaled * 10) / 10);
        return text + units[unit];
    }

    public static Integer parseInt(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}

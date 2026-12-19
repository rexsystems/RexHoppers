package me.rexsystems.rexHoppers.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Numbers {

    private static final String[] SUFFIXES = {"", "K", "M", "B", "T", "Q"};
    private static final ThreadLocal<DecimalFormat> GROUPED = ThreadLocal.withInitial(() ->
            new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US)));
    private static final ThreadLocal<DecimalFormat> ONE_DECIMAL = ThreadLocal.withInitial(() ->
            new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.US)));

    private Numbers() {
    }

    /** 1234567 -> 1,234,567 or 1.2M when {@code compact}. */
    public static String format(double value, boolean compact) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        if (!compact || Math.abs(value) < 10_000D) {
            return GROUPED.get().format(value);
        }
        int index = 0;
        double scaled = Math.abs(value);
        while (scaled >= 1000D && index < SUFFIXES.length - 1) {
            scaled /= 1000D;
            index++;
        }
        // 999.95K would round to "1000K"; move up a step instead.
        if (scaled >= 999.95D && index < SUFFIXES.length - 1) {
            scaled /= 1000D;
            index++;
        }
        return (value < 0 ? "-" : "") + ONE_DECIMAL.get().format(scaled) + SUFFIXES[index];
    }

    public static String format(long value, boolean compact) {
        return format((double) value, compact);
    }

    public static String plain(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        BigDecimal stripped = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0);
        }
        return stripped.toPlainString();
    }

    public static Integer parseInt(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException failure) {
            return null;
        }
    }

    /** 125 seconds -> "2m 5s". */
    public static String duration(long seconds) {
        if (seconds < 60) {
            return seconds + "s";
        }
        long minutes = seconds / 60;
        long rest = seconds % 60;
        if (minutes < 60) {
            return rest == 0 ? minutes + "m" : minutes + "m " + rest + "s";
        }
        long hours = minutes / 60;
        long restMinutes = minutes % 60;
        return restMinutes == 0 ? hours + "h" : hours + "h " + restMinutes + "m";
    }
}

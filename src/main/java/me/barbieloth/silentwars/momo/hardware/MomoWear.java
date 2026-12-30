package me.barbieloth.silentwars.momo.hardware;

import java.util.Locale;

public final class MomoWear {

    public static final int CRITICAL = 8000;
    public static final int MAX = 10000;
    public static final int BASE_CAPACITY = 10000;

    private MomoWear() {
    }

    public static int clamp(int wear) {

        return Math.max(0, Math.min(MAX, wear));
    }

    public static int advance(int wear, int amount) {

        return (int) Math.min(
                MAX,
                (long) clamp(wear) + Math.max(0, amount)
        );
    }

    public static double efficiency(int wear) {

        int value = clamp(wear);

        return value == MAX
                ? 0
                : 1.0 - 0.60 * value / MAX;
    }

    public static int batteryCapacity(int wear) {

        return (int) Math.round(
                BASE_CAPACITY * efficiency(wear)
        );
    }

    public static int chargePercent(int energy, int capacity) {

        if (capacity <= 0) {

            return 0;
        }

        return Math.max(
                0,
                Math.min(100, energy * 100 / capacity)
        );
    }

    public static int powerConsumption(int base, int wear) {

        return (int) Math.round(
                base * (1.0 + (double) clamp(wear) / MAX)
        );
    }

    public static int reactionTicks(int base, int wear) {

        return (int) Math.ceil(
                base / Math.max(0.4, efficiency(wear))
        );
    }

    public static String format(int wear) {

        return String.format(
                Locale.ROOT,
                "%.2f",
                clamp(wear) / 100.0
        );
    }
}
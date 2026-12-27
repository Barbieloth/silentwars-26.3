package me.barbieloth.silentwars.signal;

import java.util.Locale;

public class Frequency {
    public static final int STEPS = 80;
    private static final int PMR_MHZ = 446;

    public static int of(int mhz, int step) {
        return mhz * STEPS + step;
    }

    public static int ofChannel(int channel) {
        return of(PMR_MHZ, channel - 1);
    }

    public static double toMhz(int frequency) {
        return frequency / STEPS + 0.00625 + (frequency % STEPS) * 0.0125;
    }

    public static long toHz(int frequency) {

        return frequency * 12_500L + 6_250L;
    }
    public static String format(int frequency) {
        return String.format(Locale.ROOT, "%.5f", toMhz(frequency));
    }
}
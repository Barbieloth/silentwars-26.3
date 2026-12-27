package me.barbieloth.silentwars.signal;

public final class FmBand {

    public static final int MIN_CHANNEL = 875;

    public static final int MAX_CHANNEL = 1080;

    public static final int DEFAULT_CHANNEL = 1000;

    public static final long CHANNEL_STEP_HZ = 100_000L;

    private FmBand() {
    }

    public static long toHz(int channel) {

        return channel * CHANNEL_STEP_HZ;
    }

    public static boolean isValidFrequency(long frequencyHz) {

        return frequencyHz >= toHz(MIN_CHANNEL)

                && frequencyHz <= toHz(MAX_CHANNEL)

                && frequencyHz % CHANNEL_STEP_HZ == 0;
    }

    public static int wrapChannel(
            int channel,
            int step
    ) {

        int count =
                MAX_CHANNEL - MIN_CHANNEL + 1;

        return MIN_CHANNEL + Math.floorMod(
                channel - MIN_CHANNEL + step,
                count
        );
    }

    public static String format(int channel) {

        return channel / 10
                + "."
                + channel % 10;
    }

    public static String formatHz(long frequencyHz) {

        return format(
                (int) (frequencyHz / CHANNEL_STEP_HZ)
        );
    }
}
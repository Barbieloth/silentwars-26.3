package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.config.ServerConfig;

public enum RadioTier {

    SIMPLE(0, new int[][]{}),

    PRO(446, new int[][]{
            {400, 470}
    }),

    MILITARY(145, new int[][]{
            {136, 174},
            {400, 470}
    });

    public final int defaultMhz;

    private final int[][] bands;

    RadioTier(
            int defaultMhz,
            int[][] bands
    ) {

        this.defaultMhz = defaultMhz;
        this.bands = bands;
    }

    public double getRange() {

        return switch (this) {

            case SIMPLE -> ServerConfig.value(
                    ServerConfig.SIMPLE_RADIO_RANGE
            );

            case PRO -> ServerConfig.value(
                    ServerConfig.PRO_RADIO_RANGE
            );

            case MILITARY -> ServerConfig.value(
                    ServerConfig.MILITARY_RADIO_RANGE
            );
        };
    }

    public int stepMhz(int mhz, int step) {

        int next = mhz;

        do {

            next += step;

            if (next >= 470) {
                next = bands[0][0];
            }

            if (next < bands[0][0]) {
                next = 469;
            }

        } while (!allows(next));

        return next;
    }

    public boolean allows(int mhz) {

        for (int[] band : bands) {

            if (mhz >= band[0]
                    && mhz < band[1]) {

                return true;
            }
        }

        return false;
    }
}

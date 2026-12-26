package me.barbieloth.silentwars.items;

public enum RadioTier {
    // ranges are whole MHz pairs: from (inclusive), to (exclusive)
    SIMPLE(200, 0, new int[][]{}),
    PRO(600, 446, new int[][]{{400, 470}}),
    MILITARY(1200, 145, new int[][]{{136, 174}, {400, 470}});

    public final double range;
    public final int defaultMhz;
    private final int[][] bands;

    RadioTier(double range, int defaultMhz, int[][] bands) {
        this.range = range;
        this.defaultMhz = defaultMhz;
        this.bands = bands;
    }

    public int stepMhz(int mhz, int step) {
        int next = mhz;
        do {
            next += step;
            if (next >= 470) next = bands[0][0];
            if (next < bands[0][0]) next = 469;
        } while (!allows(next));
        return next;
    }

    private boolean allows(int mhz) {
        for (int[] band : bands) {
            if (mhz >= band[0] && mhz < band[1]) return true;
        }
        return false;
    }
}
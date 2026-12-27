package me.barbieloth.silentwars.document;

public final class EnvelopeImprintGeometry {

    public static final int SCALE = 2;
    public static final int SIZE = StampPattern.SIZE * SCALE;

    public static final int MIN_X = 18;
    public static final int MAX_X = 158;
    public static final int DEFAULT_X = 88;

    public static final int SNAP_DISTANCE = 10;

    private static final int[] SEAM = {
            85, 84, 84, 84, 84, 84, 84, 84,
            84, 84, 84, 84, 84, 84, 86, 86,
            86, 86, 86, 86, 86, 86, 88, 88,
            88, 88, 90, 90, 90, 90, 90, 92,
            92, 94, 94, 96, 97, 97, 98, 98,
            99, 99, 100, 100, 101, 101, 102, 103,
            103, 103, 103, 103, 103, 103, 103, 104,
            104, 104, 104, 104, 104, 104, 105, 105,
            105, 105, 105, 105, 105, 105, 105, 105,
            105, 105, 105, 105, 106, 106, 106, 106,
            106, 106, 106, 106, 106, 106
    };

    private EnvelopeImprintGeometry() {
    }

    public static int getSeamY(int x) {

        int clamped = Math.max(2, Math.min(173, x));

        int mirrored = Math.min(clamped, 175 - clamped);

        return SEAM[mirrored - 2];
    }

    public static boolean isValidX(int x) {
        return x >= MIN_X && x <= MAX_X;
    }

    public static boolean canPlace(int x, int y) {

        return isValidX(x)

                && Math.abs(
                (long) y - getSeamY(x)
        ) <= SNAP_DISTANCE;
    }

    public static boolean isFrontPixel(int x, int y) {
        return y >= getSeamY(x);
    }
}
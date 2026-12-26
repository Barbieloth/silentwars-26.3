package me.barbieloth.silentwars.document;

public final class EnvelopeSealGeometry {

    public static final int WIDTH = 48;

    public static final int MIN_X = 26;
    public static final int MAX_X = 150;

    public static final int MIN_STAMP_DISTANCE =
            WIDTH / 2 + EnvelopeImprintGeometry.SIZE / 2 + 2;

    private EnvelopeSealGeometry() {
    }

    public static int left(int x) {
        return x - WIDTH / 2;
    }

    public static int right(int x) {
        return x + WIDTH / 2;
    }

    public static int top(int x) {

        int min = Integer.MAX_VALUE;

        for (int px = left(x); px < right(x); px++) {

            min = Math.min(
                    min,
                    EnvelopeImprintGeometry.getSeamY(px)
            );
        }

        return min - 8;
    }

    public static int bottom(int x) {

        int max = Integer.MIN_VALUE;

        for (int px = left(x); px < right(x); px++) {

            max = Math.max(
                    max,
                    EnvelopeImprintGeometry.getSeamY(px)
            );
        }

        return max + 14;
    }

    public static boolean isValidX(int x) {
        return x >= MIN_X && x <= MAX_X;
    }

    public static boolean canPlace(
            int x,
            int y,
            int imprintX
    ) {

        if (!isValidX(x)) {
            return false;
        }

        int seamY = EnvelopeImprintGeometry.getSeamY(x);

        return y >= seamY - 10
                && y <= seamY + 10
                && Math.abs(x - imprintX) >= MIN_STAMP_DISTANCE;
    }

    public static boolean contains(
            int centerX,
            int x,
            int y
    ) {

        return x >= left(centerX)
                && x < right(centerX)
                && y >= top(centerX)
                && y < bottom(centerX);
    }
}
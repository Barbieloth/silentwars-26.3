package me.barbieloth.silentwars.document;

public final class StampPattern {

    public static final int SIZE = 16;
    public static final int PIXEL_COUNT = 256;
    public static final int ENCODED_LENGTH = 64;

    public static final String EMPTY = "0".repeat(ENCODED_LENGTH);

    private StampPattern() {
    }

    public static boolean isValid(String pattern) {

        if (pattern == null || pattern.length() != ENCODED_LENGTH) {
            return false;
        }

        return pattern.matches("[0-9a-f]{64}");
    }

    public static boolean isEmpty(String pattern) {
        return EMPTY.equals(pattern);
    }

    public static String encode(boolean[] pixels) {

        if (pixels.length != PIXEL_COUNT) {
            throw new IllegalArgumentException("Invalid pixel count");
        }

        char[] result = new char[ENCODED_LENGTH];

        for (int i = 0; i < ENCODED_LENGTH; i++) {

            int value = 0;

            for (int j = 0; j < 4; j++) {

                if (pixels[i * 4 + j]) {
                    value |= 1 << j;
                }
            }

            result[i] = Character.forDigit(value, 16);
        }

        return new String(result);
    }

    public static boolean[] decode(String pattern) {

        boolean[] pixels = new boolean[PIXEL_COUNT];

        if (!isValid(pattern)) {
            return pixels;
        }

        for (int i = 0; i < ENCODED_LENGTH; i++) {

            int value = Character.digit(pattern.charAt(i), 16);

            for (int j = 0; j < 4; j++) {
                pixels[i * 4 + j] = (value & (1 << j)) != 0;
            }
        }

        return pixels;
    }
}
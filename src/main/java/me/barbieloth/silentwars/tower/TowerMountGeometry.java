package me.barbieloth.silentwars.tower;

public final class TowerMountGeometry {

    private static final Mount[] MOUNTS_4 = {
            mount(8, 2, 0),
            mount(14, 8, 90),
            mount(8, 14, 180),
            mount(2, 8, 270)
    };

    private static final Mount[] MOUNTS_8 = {
            mount(4.2, 2, 0),
            mount(11.8, 2, 0),
            mount(14, 4.2, 90),
            mount(14, 11.8, 90),
            mount(11.8, 14, 180),
            mount(4.2, 14, 180),
            mount(2, 11.8, 270),
            mount(2, 4.2, 270)
    };

    private TowerMountGeometry() {
    }

    private static Mount mount(
            double x,
            double z,
            int azimuth
    ) {
        return new Mount(
                x / 16.0,
                16.0 / 16.0,
                z / 16.0,
                azimuth
        );
    }

    public static Mount getMount(
            int capacity,
            int slot
    ) {
        Mount[] mounts = switch (capacity) {

            case 4 -> MOUNTS_4;

            case 8 -> MOUNTS_8;

            default -> throw new IllegalArgumentException(
                    "Invalid platform capacity: " + capacity
            );
        };

        return mounts[slot];
    }

    public static float getScale(int capacity) {

        return switch (capacity) {

            case 4 -> 0.55F;

            case 8 -> 0.38F;

            default -> throw new IllegalArgumentException(
                    "Invalid platform capacity: " + capacity
            );
        };
    }

    public record Mount(
            double x,
            double y,
            double z,
            int azimuth
    ) {
    }
}
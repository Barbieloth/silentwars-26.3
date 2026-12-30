package me.barbieloth.silentwars.momo.hardware;

public final class MomoServiceLayout {

    public static final int WIDTH = 320;
    public static final int HEIGHT = 244;

    public static final int INVENTORY_X = 80;
    public static final int INVENTORY_Y = 164;
    public static final int HOTBAR_Y = 224;

    public static final Hatch REPAIR =
            new Hatch(172, 99, 128, 13);

    public static final Hatch WAKE =
            new Hatch(173, 125, 128, 20);

    private static final Hatch[] HATCHES = {

            new Hatch(72, 56, 24, 22),

            new Hatch(72, 21, 24, 22),

            new Hatch(108, 63, 24, 22),

            new Hatch(36, 63, 24, 22),

            new Hatch(86, 109, 24, 22),

            new Hatch(58, 109, 24, 22)
    };

    private MomoServiceLayout() {
    }

    public static Hatch hatch(int index) {

        return HATCHES[index];
    }

    public static int findHatch(double x, double y) {

        for (int i = 0; i < HATCHES.length; i++) {

            if (HATCHES[i].contains(x, y)) {

                return i;
            }
        }

        return -1;
    }

    public record Hatch(
            int x,
            int y,
            int width,
            int height
    ) {

        public boolean contains(
                double mouseX,
                double mouseY
        ) {

            return mouseX >= x
                    && mouseX < x + width
                    && mouseY >= y
                    && mouseY < y + height;
        }

        public int slotX() {

            return x + 4;
        }

        public int slotY() {

            return y + 3;
        }

        public boolean containsSlot(
                double mouseX,
                double mouseY
        ) {

            return mouseX >= slotX()
                    && mouseX < slotX() + 16
                    && mouseY >= slotY()
                    && mouseY < slotY() + 16;
        }
    }
}

package me.barbieloth.silentwars.client.renderer;

import me.barbieloth.silentwars.document.StampPattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class StampPatternRenderer {

    private StampPatternRenderer() {
    }

    public static void draw(
            GuiGraphicsExtractor graphics,
            String pattern,
            int x,
            int y,
            int scale,
            int color
    ) {

        boolean[] pixels = StampPattern.decode(pattern);

        for (int row = 0; row < StampPattern.SIZE; row++) {

            for (int col = 0; col < StampPattern.SIZE; col++) {

                if (!pixels[row * StampPattern.SIZE + col]) {
                    continue;
                }

                int px = x + col * scale;
                int py = y + row * scale;

                graphics.fill(
                        px,
                        py,
                        px + scale,
                        py + scale,
                        color
                );
            }
        }
    }
}
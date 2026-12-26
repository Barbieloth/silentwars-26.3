package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.document.EnvelopeImprintGeometry;
import me.barbieloth.silentwars.document.StampPattern;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class EnvelopeImprintRenderer {

    private EnvelopeImprintRenderer() {
    }

    public static void draw(
            GuiGraphicsExtractor graphics,
            String pattern,
            int originX,
            int originY,
            int centerX,
            boolean opened,
            int color
    ) {

        boolean[] pixels = StampPattern.decode(pattern);

        int size = EnvelopeImprintGeometry.SIZE;
        int scale = EnvelopeImprintGeometry.SCALE;

        int centerY = EnvelopeImprintGeometry.getSeamY(centerX);

        int startX = centerX - size / 2;
        int startY = centerY - size / 2;

        for (int y = 0; y < size; y++) {

            for (int x = 0; x < size; x++) {

                int patternX = x / scale;
                int patternY = y / scale;

                int index = patternY * StampPattern.SIZE + patternX;

                if (!pixels[index]) {
                    continue;
                }

                int px = startX + x;
                int py = startY + y;

                if (opened
                        && !EnvelopeImprintGeometry.isFrontPixel(px, py)) {

                    continue;
                }

                graphics.fill(
                        originX + px,
                        originY + py,
                        originX + px + 1,
                        originY + py + 1,
                        color
                );
            }
        }
    }
}
package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.document.EnvelopeImprintGeometry;
import me.barbieloth.silentwars.document.EnvelopeSeal;
import me.barbieloth.silentwars.document.EnvelopeSealGeometry;
import me.barbieloth.silentwars.items.SealItem;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class EnvelopeSealRenderer {

    private static final int PAPER_COLOR = 0xFFE0DFC2;
    private static final int BORDER_COLOR = 0xFF68745A;
    private static final int BAND_COLOR = 0xFF7D9276;
    private static final int TEXT_COLOR = 0xFF30382B;
    private static final int TORN_COLOR = 0xFFA59376;

    private EnvelopeSealRenderer() {
    }

    public static void draw(
            GuiGraphicsExtractor graphics,
            Font font,
            EnvelopeSeal seal,
            int originX,
            int originY,
            boolean opened,
            boolean preview
    ) {

        int left = EnvelopeSealGeometry.left(seal.x());
        int right = EnvelopeSealGeometry.right(seal.x());

        int top = EnvelopeSealGeometry.top(seal.x());
        int bottom = EnvelopeSealGeometry.bottom(seal.x());

        for (int x = left; x < right; x++) {

            int seamY =
                    EnvelopeImprintGeometry.getSeamY(x);

            int startY = opened
                    ? Math.max(top, seamY)
                    : top;

            if (startY >= bottom) {
                continue;
            }

            boolean edge = x == left || x == right - 1;

            graphics.fill(
                    originX + x,
                    originY + startY,
                    originX + x + 1,
                    originY + bottom,
                    color(
                            edge ? BORDER_COLOR : PAPER_COLOR,
                            preview
                    )
            );

            if (!opened && !edge) {

                int bandBottom = Math.min(
                        top + 6,
                        seamY
                );

                if (bandBottom > top) {

                    graphics.fill(
                            originX + x,
                            originY + top,
                            originX + x + 1,
                            originY + bandBottom,
                            color(BAND_COLOR, preview)
                    );
                }
            }

            if (opened && (x - left) % 3 != 2) {

                graphics.fill(
                        originX + x,
                        originY + startY,
                        originX + x + 1,
                        originY + startY + 1,
                        TORN_COLOR
                );
            }
        }

        graphics.fill(
                originX + left,
                originY + bottom - 1,
                originX + right,
                originY + bottom,
                color(BORDER_COLOR, preview)
        );

        drawCenteredText(
                graphics,
                font,
                seal.name(),
                originX + seal.x(),
                originY + bottom - 12,
                color(TEXT_COLOR, preview)
        );

        drawCenteredText(
                graphics,
                font,
                SealItem.formatNumber(seal.number()),
                originX + seal.x(),
                originY + bottom - 6,
                color(TEXT_COLOR, preview)
        );
    }

    private static int color(
            int color,
            boolean preview
    ) {

        if (!preview) {
            return color;
        }

        return (color & 0x00FFFFFF) | 0x88000000;
    }

    private static void drawCenteredText(
            GuiGraphicsExtractor graphics,
            Font font,
            String text,
            int centerX,
            int y,
            int color
    ) {

        int width = Math.max(
                1,
                font.width(text)
        );

        float scale = Math.min(
                0.5F,
                (EnvelopeSealGeometry.WIDTH - 4F) / width
        );

        float x = centerX - width * scale / 2F;

        graphics.pose().pushMatrix();

        graphics.pose().translate(x, y);

        graphics.pose().scale(scale, scale);

        graphics.text(
                font,
                Component.literal(text),
                0,
                0,
                color,
                false
        );

        graphics.pose().popMatrix();
    }
}
package me.barbieloth.silentwars.client.tooltip;

import me.barbieloth.silentwars.client.renderer.StampPatternRenderer;
import me.barbieloth.silentwars.tooltip.StampTooltip;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

public class ClientStampTooltip implements ClientTooltipComponent {

    private final String pattern;

    private static final int SCALE = 3;
    private static final int SIZE = 48;
    private static final int PADDING = 3;

    public ClientStampTooltip(StampTooltip tooltip) {
        this.pattern = tooltip.pattern();
    }

    @Override
    public int getWidth(Font font) {
        return SIZE + PADDING * 2;
    }

    @Override
    public int getHeight(Font font) {
        return SIZE + PADDING * 2 + 2;
    }

    @Override
    public void extractImage(
            Font font,
            int x,
            int y,
            int width,
            int height,
            GuiGraphicsExtractor graphics
    ) {

        graphics.fill(
                x,
                y,
                x + SIZE + PADDING * 2,
                y + SIZE + PADDING * 2,
                0xFFE5CFAB
        );

        StampPatternRenderer.draw(
                graphics,
                pattern,
                x + PADDING,
                y + PADDING,
                SCALE,
                0xFF963A35
        );
    }
}
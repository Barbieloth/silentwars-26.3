package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.menu.TowerMenu;
import me.barbieloth.silentwars.tower.controller.ControllerTier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class TowerScreen
        extends AbstractContainerScreen<TowerMenu> {

    private static final int BACKGROUND = 0xFF171D23;

    private static final int PANEL = 0xFF222B34;

    private static final int BORDER = 0xFF52616D;

    private static final int SLOT_COLOR = 0xFF10161C;

    private static final int TEXT = 0xFFD3DDE3;

    private static final int SECONDARY_TEXT = 0xFF8A9CAA;

    private static final int GREEN = 0xFF53C987;

    private static final int RED = 0xFFD96767;

    private static final int WARNING = 0xFFDBAD55;

    public TowerScreen(
            TowerMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, 196, 220);
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(
                graphics,
                mouseX,
                mouseY,
                partialTick
        );

        graphics.fill(
                leftPos,
                topPos,
                leftPos + imageWidth,
                topPos + imageHeight,
                BORDER
        );

        graphics.fill(
                leftPos + 1,
                topPos + 1,
                leftPos + imageWidth - 1,
                topPos + imageHeight - 1,
                BACKGROUND
        );

        graphics.fill(
                leftPos + 8,
                topPos + 34,
                leftPos + 112,
                topPos + 100,
                PANEL
        );

        graphics.fill(
                leftPos + 118,
                topPos + 34,
                leftPos + 188,
                topPos + 100,
                PANEL
        );

        for (int i = 0; i < menu.getAntennaSlots(); i++) {

            drawSlot(
                    graphics,
                    TowerMenu.antennaX(i),
                    TowerMenu.antennaY(i),
                    BORDER
            );
        }

        drawSlot(
                graphics,
                148,
                65,
                menu.getControllerTier() == null
                        ? BORDER
                        : GREEN
        );

        for (int row = 0; row < 3; row++) {

            for (int col = 0; col < 9; col++) {

                drawSlot(
                        graphics,
                        17 + col * 18,
                        132 + row * 18,
                        BORDER
                );
            }
        }

        for (int i = 0; i < 9; i++) {

            drawSlot(
                    graphics,
                    17 + i * 18,
                    192,
                    BORDER
            );
        }
    }

    private void drawSlot(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int color
    ) {
        int px = leftPos + x;
        int py = topPos + y;

        graphics.fill(
                px - 1,
                py - 1,
                px + 17,
                py + 17,
                color
        );

        graphics.fill(
                px,
                py,
                px + 16,
                py + 16,
                SLOT_COLOR
        );
    }

    @Override
    protected void extractLabels(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {
        graphics.text(
                font,
                title,
                9,
                9,
                TEXT,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.antenna_count",
                        menu.getInstalledAntennas(),
                        menu.getAntennaSlots()
                ),
                9,
                22,
                SECONDARY_TEXT,
                false
        );

        for (int i = 0; i < menu.getAntennaSlots(); i++) {

            graphics.text(
                    font,
                    String.valueOf(i + 1),
                    TowerMenu.antennaX(i) + 5,
                    TowerMenu.antennaY(i) - 11,
                    SECONDARY_TEXT,
                    false
            );
        }

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.controller"
                ),
                122,
                45,
                TEXT,
                false
        );

        graphics.text(
                font,
                getStatus(),
                9,
                106,
                getStatusColor(),
                false
        );

        graphics.text(
                font,
                playerInventoryTitle,
                17,
                120,
                SECONDARY_TEXT,
                false
        );
    }

    private Component getStatus() {

        ControllerTier tier = menu.getControllerTier();

        if (tier == null) {

            return Component.translatable(
                    "status.silentwars.no_controller"
            );
        }

        if (menu.getInstalledAntennas() == 0) {

            return Component.translatable(
                    "status.silentwars.no_antennas"
            );
        }

        if (menu.hasIncompatibleAntennas()) {

            return Component.translatable(
                    "status.silentwars.incompatible_antennas"
            );
        }

        if (menu.isOverloaded()) {

            return Component.translatable(
                    "status.silentwars.controller_overload"
            );
        }

        return Component.translatable(
                "status.silentwars.configuration_required"
        );
    }

    private int getStatusColor() {

        if (menu.getControllerTier() == null) {
            return RED;
        }

        if (menu.isOverloaded()
                || menu.hasIncompatibleAntennas()) {
            return WARNING;
        }

        return SECONDARY_TEXT;
    }
}
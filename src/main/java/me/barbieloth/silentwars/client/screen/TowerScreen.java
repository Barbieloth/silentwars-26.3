package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.menu.TowerMenu;
import me.barbieloth.silentwars.network.SaveAntennaConfigPayload;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.controller.ControllerTier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.math.BigDecimal;
import java.util.Objects;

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

    private EditBox frequencyBox;
    private EditBox azimuthBox;
    private EditBox powerBox;

    private Button portButton;
    private Button enabledButton;
    private Button saveButton;

    private int selectedPort;
    private boolean enabled;
    private boolean canConfigure;

    private AntennaConfiguration observed;

    public TowerScreen(
            TowerMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, 312, 220);
    }

    @Override
    protected void init() {

        super.init();

        portButton = addRenderableWidget(
                Button.builder(
                        Component.empty(),
                        button -> selectNextPort()
                ).bounds(
                        leftPos + 202,
                        topPos + 14,
                        102,
                        20
                ).build()
        );

        frequencyBox = createField(
                202, 49, 102,
                "label.silentwars.frequency_mhz",
                16
        );

        azimuthBox = createField(
                202, 84, 102,
                "label.silentwars.azimuth",
                3
        );

        powerBox = createField(
                202, 119, 102,
                "label.silentwars.power",
                3
        );

        enabledButton = addRenderableWidget(
                Button.builder(
                        Component.empty(),
                        button -> {

                            enabled = !enabled;

                            updateControls();
                        }
                ).bounds(
                        leftPos + 202,
                        topPos + 148,
                        102,
                        20
                ).build()
        );

        saveButton = addRenderableWidget(
                Button.builder(
                        Component.translatable(
                                "button.silentwars.port_save"
                        ),
                        button -> save()
                ).bounds(
                        leftPos + 202,
                        topPos + 178,
                        102,
                        20
                ).build()
        );

        frequencyBox.setResponder(value -> updateControls());
        azimuthBox.setResponder(value -> updateControls());
        powerBox.setResponder(value -> updateControls());

        loadPort();
    }

    private EditBox createField(
            int x,
            int y,
            int width,
            String label,
            int maxLength
    ) {

        EditBox box = new EditBox(
                font,
                leftPos + x,
                topPos + y,
                width,
                18,
                Component.translatable(label)
        );

        box.setMaxLength(maxLength);

        return addRenderableWidget(box);
    }

    private void selectNextPort() {

        selectedPort =
                (selectedPort + 1)
                        % menu.getAntennaSlots();

        loadPort();
    }

    private void loadPort() {

        observed = menu.getPortConfiguration(selectedPort);

        canConfigure = menu.canConfigurePort(selectedPort);

        portButton.setMessage(
                Component.translatable(
                        "button.silentwars.port",
                        selectedPort + 1
                )
        );

        if (observed == null) {

            frequencyBox.setValue("");
            azimuthBox.setValue("");
            powerBox.setValue("");

            enabled = false;

        } else {

            frequencyBox.setValue(
                    observed.formatFrequency()
            );

            azimuthBox.setValue(
                    String.valueOf(observed.azimuth())
            );

            powerBox.setValue(
                    String.valueOf(observed.power())
            );

            enabled = observed.enabled();
        }

        updateControls();
    }

    private AntennaConfiguration readDraft() {

        if (!canConfigure || observed == null) {
            return null;
        }

        try {

            String frequency = frequencyBox
                    .getValue()
                    .strip()
                    .replace(',', '.');

            if (!frequency.matches(
                    "\\d{1,6}(\\.\\d{1,6})?"
            )) {
                return null;
            }

            long frequencyHz =
                    new BigDecimal(frequency)
                            .movePointRight(6)
                            .longValueExact();

            int azimuth = Integer.parseInt(
                    azimuthBox.getValue()
            );

            int power = Integer.parseInt(
                    powerBox.getValue()
            );

            return new AntennaConfiguration(
                    selectedPort,
                    observed.antennaType(),
                    azimuth,
                    frequencyHz,
                    power,
                    enabled
            );

        } catch (IllegalArgumentException
                 | ArithmeticException exception) {

            return null;
        }
    }

    private void updateControls() {

        frequencyBox.setEditable(canConfigure);
        azimuthBox.setEditable(canConfigure);
        powerBox.setEditable(canConfigure);

        enabledButton.active = canConfigure;

        enabledButton.setMessage(
                Component.translatable(
                        enabled
                                ? "button.silentwars.port_enabled"
                                : "button.silentwars.port_disabled"
                )
        );

        saveButton.active = readDraft() != null;
    }

    private void save() {

        AntennaConfiguration configuration = readDraft();

        if (configuration == null) {
            return;
        }

        ClientPacketDistributor.sendToServer(
                new SaveAntennaConfigPayload(
                        menu.containerId,
                        configuration
                )
        );
    }

    @Override
    protected void containerTick() {

        super.containerTick();

        AntennaConfiguration current =
                menu.getPortConfiguration(selectedPort);

        boolean currentCanConfigure =
                menu.canConfigurePort(selectedPort);

        if (!Objects.equals(current, observed)
                || currentCanConfigure != canConfigure) {

            loadPort();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {

        if (!event.isEscape()
                && !event.isCycleFocus()
                && getFocused() instanceof EditBox box
                && box.canConsumeInput()) {

            box.keyPressed(event);

            return true;
        }

        return super.keyPressed(event);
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

        graphics.fill(
                leftPos + 196,
                topPos + 8,
                leftPos + 308,
                topPos + 212,
                PANEL
        );

        for (int i = 0; i < menu.getAntennaSlots(); i++) {

            drawSlot(
                    graphics,
                    TowerMenu.antennaX(i),
                    TowerMenu.antennaY(i),
                    i == selectedPort ? GREEN : BORDER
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
                font, title,
                9, 9,
                TEXT, false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.antenna_count",
                        menu.getInstalledAntennas(),
                        menu.getAntennaSlots()
                ),
                9, 22,
                SECONDARY_TEXT, false
        );

        for (int i = 0; i < menu.getAntennaSlots(); i++) {

            graphics.text(
                    font,
                    String.valueOf(i + 1),
                    TowerMenu.antennaX(i) + 5,
                    TowerMenu.antennaY(i) - 11,
                    i == selectedPort
                            ? GREEN
                            : SECONDARY_TEXT,
                    false
            );
        }

        drawLabel(
                graphics,
                "label.silentwars.controller",
                122, 45
        );

        graphics.text(
                font,
                getStatus(),
                9, 106,
                getStatusColor(),
                false
        );

        graphics.text(
                font,
                playerInventoryTitle,
                17, 120,
                SECONDARY_TEXT, false
        );

        drawLabel(
                graphics,
                "label.silentwars.frequency_mhz",
                202, 38
        );

        drawLabel(
                graphics,
                "label.silentwars.azimuth",
                202, 73
        );

        drawLabel(
                graphics,
                "label.silentwars.power",
                202, 108
        );
    }

    private void drawLabel(
            GuiGraphicsExtractor graphics,
            String key,
            int x,
            int y
    ) {

        graphics.text(
                font,
                Component.translatable(key),
                x, y,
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
                "status.silentwars.configured_ports",
                menu.getActiveAntennas(),
                tier.getMaxAntennas()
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

        return menu.getActiveAntennas() > 0
                ? GREEN
                : SECONDARY_TEXT;
    }
}
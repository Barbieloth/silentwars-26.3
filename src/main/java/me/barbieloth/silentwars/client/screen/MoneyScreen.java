package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.items.CashItem;
import me.barbieloth.silentwars.menu.MoneyMenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

public class MoneyScreen
        extends AbstractContainerScreen<MoneyMenu> {

    private final List<Button> moneyButtons =
            new ArrayList<>();

    private final List<Button> pinButtons =
            new ArrayList<>();

    public MoneyScreen(
            MoneyMenu menu,
            Inventory inventory,
            Component title
    ) {

        super(menu, inventory, title, 250, 210);
    }

    @Override
    protected void init() {

        super.init();

        moneyButtons.clear();
        pinButtons.clear();

        for (int i = 0; i < 11; i++) {

            int index = i;

            int x = 8 + i / 6 * 120;

            int y = 48 + i % 6 * 23;

            moneyButtons.add(
                    addButton(
                            "+",
                            x + 70,
                            y,
                            20,
                            MoneyMenu.DEPOSIT + index
                    )
            );

            moneyButtons.add(
                    addButton(
                            "-",
                            x + 94,
                            y,
                            20,
                            MoneyMenu.WITHDRAW + index
                    )
            );
        }

        if (menu.isAtm()) {

            for (int number = 1; number <= 9; number++) {

                int index = number - 1;

                pinButtons.add(
                        addButton(
                                Integer.toString(number),
                                70 + index % 3 * 38,
                                64 + index / 3 * 26,
                                34,
                                MoneyMenu.PIN_DIGIT + number
                        )
                );
            }

            pinButtons.add(
                    addButton(
                            "C",
                            70,
                            142,
                            34,
                            MoneyMenu.PIN_CLEAR
                    )
            );

            pinButtons.add(
                    addButton(
                            "0",
                            108,
                            142,
                            34,
                            MoneyMenu.PIN_DIGIT
                    )
            );

            pinButtons.add(
                    addButton(
                            "OK",
                            146,
                            142,
                            34,
                            MoneyMenu.PIN_CONFIRM
                    )
            );
        }

        updateButtons();
    }

    private Button addButton(
            String text,
            int x,
            int y,
            int width,
            int id
    ) {

        return addRenderableWidget(
                Button.builder(
                                Component.literal(text),
                                button -> sendButton(id)
                        )
                        .bounds(
                                leftPos + x,
                                topPos + y,
                                width,
                                20
                        )
                        .build()
        );
    }

    private void sendButton(int id) {

        Minecraft minecraft =
                Minecraft.getInstance();

        if (minecraft.gameMode != null) {

            minecraft.gameMode.handleInventoryButtonClick(
                    menu.containerId,
                    id
            );
        }
    }

    private boolean showMoney() {

        return !menu.isAtm()
                || menu.authenticated();
    }

    private void updateButtons() {

        boolean showMoney = showMoney();

        for (Button button : moneyButtons) {

            button.visible = showMoney;
            button.active = showMoney;
        }

        for (Button button : pinButtons) {

            button.visible = !showMoney;
            button.active = !showMoney;
        }
    }

    @Override
    protected void containerTick() {

        super.containerTick();

        updateButtons();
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
                0xFF292F34
        );

        graphics.fill(
                leftPos + 5,
                topPos + 23,
                leftPos + imageWidth - 5,
                topPos + 43,
                0xFF172522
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
                8,
                8,
                0xFFFFFFFF,
                false
        );

        if (showMoney()) {

            graphics.text(
                    font,
                    Component.translatable(
                            "money.silentwars.total",
                            menu.balance()
                    ),
                    9,
                    29,
                    0xFF9DE6AE,
                    false
            );

            for (int i = 0; i < 11; i++) {

                int x = 8 + i / 6 * 120;

                int y = 54 + i % 6 * 23;

                graphics.text(
                        font,
                        Component.literal(
                                CashItem.DENOMINATIONS.get(i)
                                        + " x" + menu.count(i)
                        ),
                        x,
                        y,
                        0xFFE0E4E7,
                        false
                );
            }

        } else {

            graphics.text(
                    font,
                    Component.translatable(
                            "money.silentwars.enter_pin"
                    ),
                    9,
                    29,
                    0xFFE0E4E7,
                    false
            );

            String masked = "*".repeat(
                    Math.clamp(menu.pinLength(), 0, 4)
            );

            graphics.text(
                    font,
                    Component.literal(masked),
                    111,
                    50,
                    0xFFFFFFFF,
                    false
            );
        }

        if (menu.status() != 0) {

            graphics.text(
                    font,
                    Component.translatable(
                            "money.silentwars.status."
                                    + menu.status()
                    ),
                    8,
                    194,
                    0xFFFF9A91,
                    false
            );
        }
    }
}
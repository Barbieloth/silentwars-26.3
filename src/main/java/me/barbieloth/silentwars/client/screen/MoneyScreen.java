package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.economy.BankAccount;
import me.barbieloth.silentwars.items.CashItem;
import me.barbieloth.silentwars.menu.MoneyMenu;
import me.barbieloth.silentwars.network.BankTransferPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import me.barbieloth.silentwars.economy.BankTransaction;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import me.barbieloth.silentwars.SilentWars;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class MoneyScreen
        extends AbstractContainerScreen<MoneyMenu> {

    private final List<Button> moneyButtons = new ArrayList<>();
    private final List<Button> pinButtons = new ArrayList<>();

    private EditBox recipientBox;
    private EditBox amountBox;

    private Button transferButton;
    private Button pageButton;

    private boolean transferPage;
    private static final DateTimeFormatter HISTORY_DATE =
            DateTimeFormatter.ofPattern("dd.MM.yy HH:mm")
                    .withZone(ZoneId.systemDefault());

    private Button historyButton;
    private Button historyPrevious;
    private Button historyNext;
    private static final Identifier WALLET_TEXTURE =
            moneyTexture("wallet");

    private static final Identifier ATM_TEXTURE =
            moneyTexture("atm");

    private static final Identifier PIN_TEXTURE =
            moneyTexture("atm_pin");

    private static final Identifier TRANSFER_TEXTURE =
            moneyTexture("atm_transfer");

    private static final Identifier HISTORY_TEXTURE =
            moneyTexture("atm_history");
    private boolean historyPage;
    public MoneyScreen(
            MoneyMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, 250, 234);
    }

    @Override
    protected void init() {
        super.init();

        moneyButtons.clear();
        pinButtons.clear();

        for (int i = 0; i < 11; i++) {
            int x = 8 + i / 6 * 120;
            int y = 48 + i % 6 * 23;

            moneyButtons.add(
                    addButton(
                            "+",
                            x + 70,
                            y,
                            20,
                            MoneyMenu.DEPOSIT + i
                    )
            );

            moneyButtons.add(
                    addButton(
                            "-",
                            x + 94,
                            y,
                            20,
                            MoneyMenu.WITHDRAW + i
                    )
            );
        }

        if (menu.isAtm()) {
            initPin();
            initTransfer();
            initHistory();
        }

        updateButtons();
    }

    private void initPin() {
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
                addButton("C", 70, 142, 34, MoneyMenu.PIN_CLEAR)
        );

        pinButtons.add(
                addButton("0", 108, 142, 34, MoneyMenu.PIN_DIGIT)
        );

        pinButtons.add(
                addButton("OK", 146, 142, 34, MoneyMenu.PIN_CONFIRM)
        );
    }

    private void initTransfer() {
        String previousRecipient = recipientBox == null
                ? ""
                : recipientBox.getValue();

        String previousAmount = amountBox == null
                ? ""
                : amountBox.getValue();

        recipientBox = new EditBox(
                font,
                leftPos + 10,
                topPos + 66,
                230,
                20,
                Component.translatable(
                        "money.silentwars.recipient"
                )
        );

        recipientBox.setMaxLength(19);
        recipientBox.setValue(previousRecipient);

        addRenderableWidget(recipientBox);

        amountBox = new EditBox(
                font,
                leftPos + 10,
                topPos + 112,
                230,
                20,
                Component.translatable(
                        "money.silentwars.amount"
                )
        );

        amountBox.setMaxLength(10);
        amountBox.setValue(previousAmount);

        addRenderableWidget(amountBox);

        transferButton = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "money.silentwars.transfer"
                                ),
                                button -> sendTransfer()
                        )
                        .bounds(
                                leftPos + 10,
                                topPos + 150,
                                230,
                                20
                        )
                        .build()
        );

        pageButton = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "money.silentwars.transfers"
                                ),
                                button -> {
                                    if (historyPage) {
                                        historyPage = false;
                                        transferPage = true;

                                        sendButton(
                                                MoneyMenu.HISTORY_CLOSE
                                        );
                                    } else {
                                        transferPage = !transferPage;
                                    }

                                    updateButtons();
                                }
                        )
                        .bounds(
                                leftPos + 10,
                                topPos + 190,
                                112,
                                20
                        )
                        .build()
        );

        recipientBox.setResponder(value -> updateButtons());
        amountBox.setResponder(value -> updateButtons());
    }

    private String recipient() {
        return recipientBox.getValue().replace(" ", "");
    }

    private int amount() {
        String value = amountBox.getValue();

        if (!value.matches("[0-9]{1,10}")) {
            return 0;
        }

        try {
            int result = Integer.parseInt(value);

            return result > 0 && result <= BankAccount.MAX_BALANCE
                    ? result
                    : 0;

        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private void sendTransfer() {
        if (!menu.authenticated()
                || !recipient().matches("[0-9]{16}")
                || amount() <= 0
                || amount() > menu.balance()) {
            return;
        }

        ClientPacketDistributor.sendToServer(
                new BankTransferPayload(
                        menu.containerId,
                        recipient(),
                        amount()
                )
        );

        amountBox.setValue("");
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
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(
                    menu.containerId,
                    id
            );
        }
    }

    private boolean showMoney() {
        return !menu.isAtm() || menu.authenticated();
    }

    private void updateButtons() {
        boolean authorized = showMoney();

        if (!authorized) {
            transferPage = false;
            historyPage = false;
        }

        boolean showCash = authorized
                && !transferPage
                && !historyPage;

        for (Button button : moneyButtons) {
            button.visible = showCash;
            button.active = showCash;
        }

        for (Button button : pinButtons) {
            button.visible = !authorized;
            button.active = !authorized;
        }

        if (!menu.isAtm() || pageButton == null) {
            return;
        }

        boolean showTransfer = menu.authenticated()
                && transferPage;

        boolean showHistory = menu.authenticated()
                && historyPage;

        pageButton.visible = menu.authenticated();
        pageButton.active = menu.authenticated();

        pageButton.setMessage(
                Component.translatable(
                        transferPage
                                ? "money.silentwars.cash"
                                : "money.silentwars.transfers"
                )
        );

        recipientBox.visible = showTransfer;
        recipientBox.active = showTransfer;

        amountBox.visible = showTransfer;
        amountBox.active = showTransfer;

        transferButton.visible = showTransfer;

        transferButton.active = showTransfer
                && recipient().matches("[0-9]{16}")
                && amount() > 0
                && amount() <= menu.balance();

        if (!showTransfer) {
            recipientBox.setFocused(false);
            amountBox.setFocused(false);
        }

        if (historyButton == null) {
            return;
        }

        historyButton.visible = menu.authenticated();
        historyButton.active = menu.authenticated();

        historyButton.setMessage(
                Component.translatable(
                        historyPage
                                ? "money.silentwars.cash"
                                : "money.silentwars.history"
                )
        );

        historyPrevious.visible = showHistory;
        historyNext.visible = showHistory;

        historyPrevious.active = showHistory
                && menu.historyPage() > 0;

        historyNext.active = showHistory
                && menu.historyPage() < menu.historyPageCount() - 1;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (transferPage
                && !event.isEscape()
                && !event.isCycleFocus()) {

            if (recipientBox.canConsumeInput()) {
                recipientBox.keyPressed(event);
                return true;
            }

            if (amountBox.canConsumeInput()) {
                amountBox.keyPressed(event);
                return true;
            }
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

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                getBackgroundTexture(),
                leftPos,
                topPos,
                0,
                0,
                imageWidth,
                imageHeight,
                250,
                234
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

            if (historyPage) {
                drawHistory(graphics);
            } else if (transferPage) {
                drawTransferLabels(graphics);
            } else {
                drawCashLabels(graphics);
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

            graphics.text(
                    font,
                    Component.literal(
                            "*".repeat(
                                    Math.clamp(menu.pinLength(), 0, 4)
                            )
                    ),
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
                            "money.silentwars.status." + menu.status()
                    ),
                    8,
                    218,
                    menu.status() == 7
                            ? 0xFF9DE6AE
                            : 0xFFFF9A91,
                    false
            );
        }
    }

    private void drawCashLabels(GuiGraphicsExtractor graphics) {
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
    }

    private void drawTransferLabels(
            GuiGraphicsExtractor graphics
    ) {
        graphics.text(
                font,
                Component.translatable(
                        "money.silentwars.recipient"
                ),
                10,
                53,
                0xFFE0E4E7,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "money.silentwars.amount"
                ),
                10,
                99,
                0xFFE0E4E7,
                false
        );
    }
    private void initHistory() {
        historyButton = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "money.silentwars.history"
                                ),
                                button -> {
                                    historyPage = !historyPage;
                                    transferPage = false;

                                    sendButton(
                                            historyPage
                                                    ? MoneyMenu.HISTORY_OPEN
                                                    : MoneyMenu.HISTORY_CLOSE
                                    );

                                    updateButtons();
                                }
                        )
                        .bounds(
                                leftPos + 128,
                                topPos + 190,
                                112,
                                20
                        )
                        .build()
        );

        historyPrevious = addButton(
                "<",
                10,
                170,
                35,
                MoneyMenu.HISTORY_PREVIOUS
        );

        historyNext = addButton(
                ">",
                205,
                170,
                35,
                MoneyMenu.HISTORY_NEXT
        );
    }
    private void drawHistory(GuiGraphicsExtractor graphics) {
        if (menu.historyTotal() == 0) {
            graphics.text(
                    font,
                    Component.translatable(
                            "money.silentwars.history_empty"
                    ),
                    10,
                    76,
                    0xFFE0E4E7,
                    false
            );
        }

        for (int row = 0; row < MoneyMenu.HISTORY_ROWS; row++) {
            BankTransaction transaction = menu.historyEntry(row);

            if (transaction == null) {
                continue;
            }

            int y = 48 + row * 30;

            String amount = transaction.delta() > 0
                    ? "+" + transaction.delta()
                    : Integer.toString(transaction.delta());

            int color = transaction.delta() > 0
                    ? 0xFF9DE6AE
                    : 0xFFFF9A91;

            graphics.text(
                    font,
                    Component.translatable(
                            "money.silentwars.transaction."
                                    + transaction.kind()
                    ),
                    10,
                    y,
                    0xFFE0E4E7,
                    false
            );

            graphics.text(
                    font,
                    Component.literal(amount),
                    240 - font.width(amount),
                    y,
                    color,
                    false
            );

            String details = HISTORY_DATE.format(
                    Instant.ofEpochMilli(
                            transaction.timestamp()
                    )
            );

            if (transaction.counterparty() >= 0) {
                details += "  **** " + String.format(
                        Locale.ROOT,
                        "%04d",
                        transaction.counterparty()
                );
            }

            graphics.text(
                    font,
                    Component.literal(details),
                    10,
                    y + 10,
                    0xFF9DA6AC,
                    false
            );

            graphics.text(
                    font,
                    Component.translatable(
                            "money.silentwars.total",
                            transaction.balance()
                    ),
                    10,
                    y + 20,
                    0xFF9DA6AC,
                    false
            );
        }

        String page = (menu.historyPage() + 1)
                + " / "
                + menu.historyPageCount();

        graphics.text(
                font,
                Component.literal(page),
                125 - font.width(page) / 2,
                176,
                0xFFFFFFFF,
                false
        );
    }
    private static Identifier moneyTexture(String name) {

        return Identifier.fromNamespaceAndPath(
                SilentWars.MODID,
                "textures/gui/gui_" + name + ".png"
        );
    }

    private Identifier getBackgroundTexture() {

        if (!menu.isAtm()) {
            return WALLET_TEXTURE;
        }

        if (!menu.authenticated()) {
            return PIN_TEXTURE;
        }

        if (historyPage) {
            return HISTORY_TEXTURE;
        }

        if (transferPage) {
            return TRANSFER_TEXTURE;
        }

        return ATM_TEXTURE;
    }
}
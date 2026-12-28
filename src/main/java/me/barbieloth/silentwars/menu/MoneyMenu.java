package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.economy.BankStorage;
import me.barbieloth.silentwars.economy.CardData;
import me.barbieloth.silentwars.economy.WalletData;
import me.barbieloth.silentwars.items.BankCardItem;
import me.barbieloth.silentwars.items.CashItem;
import me.barbieloth.silentwars.items.WalletItem;
import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModMenus;
import me.barbieloth.silentwars.service.CashService;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import me.barbieloth.silentwars.economy.BankTransaction;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import me.barbieloth.silentwars.blocks.AtmBlock;
import java.util.UUID;

public class MoneyMenu extends AbstractContainerMenu {

    public static final int DEPOSIT = 0;
    public static final int WITHDRAW = 20;

    public static final int PIN_DIGIT = 40;
    public static final int PIN_CLEAR = 50;
    public static final int PIN_CONFIRM = 51;

    private static final int AUTH = 11;
    private static final int BALANCE_LOW = 12;
    private static final int BALANCE_HIGH = 13;
    private static final int PIN_LENGTH = 14;
    private static final int STATUS = 15;
    public static final int HISTORY_OPEN = 60;
    public static final int HISTORY_PREVIOUS = 61;
    public static final int HISTORY_NEXT = 62;
    public static final int HISTORY_CLOSE = 63;

    public static final int HISTORY_ROWS = 4;

    private static final int HISTORY_TOTAL = 16;
    private static final int HISTORY_PAGE = 17;
    private static final int HISTORY_OFFSET = 18;
    private static final int HISTORY_ENTRY_SIZE = 10;

    private boolean historyOpen;
    private final int[] data = new int[
            HISTORY_OFFSET + HISTORY_ROWS * HISTORY_ENTRY_SIZE
            ];

    private final Inventory inventory;
    private final boolean atm;
    private final ItemStack lockedItem;
    private final int lockedSlot;
    private final ServerLevel level;
    private final BlockPos atmPos;

    private final StringBuilder pin =
            new StringBuilder();

    private UUID authenticatedCard;

    public MoneyMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {

        this(
                containerId,
                inventory,
                buffer.readBoolean(),
                null,
                null,
                null
        );
    }

    private MoneyMenu(
            int containerId,
            Inventory inventory,
            boolean atm,
            ItemStack lockedItem,
            ServerLevel level,
            BlockPos atmPos
    ) {

        super(ModMenus.MONEY_MENU.get(), containerId);

        this.inventory = inventory;
        this.atm = atm;
        this.lockedItem = lockedItem;
        this.level = level;
        this.atmPos = atmPos;

        lockedSlot = inventory.getSelectedSlot();

        for (int i = 0; i < data.length; i++) {

            addDataSlot(DataSlot.shared(data, i));
        }

        refresh();
    }

    public static void openWallet(ServerPlayer player) {

        open(player, false, null);
    }

    public static void openAtm(
            ServerPlayer player,
            BlockPos pos
    ) {

        open(player, true, pos.immutable());
    }

    private static void open(
            ServerPlayer player,
            boolean atm,
            BlockPos pos
    ) {

        ItemStack stack = player.getMainHandItem();

        player.openMenu(
                new SimpleMenuProvider(

                        (id, inventory, p) ->
                                new MoneyMenu(
                                        id,
                                        inventory,
                                        atm,
                                        stack,
                                        player.level(),
                                        pos
                                ),

                        Component.translatable(
                                atm
                                        ? "menu.silentwars.atm"
                                        : "menu.silentwars.wallet"
                        )
                ),

                buffer -> buffer.writeBoolean(atm)
        );
    }

    public boolean isAtm() {

        return atm;
    }

    public boolean authenticated() {

        return data[AUTH] != 0;
    }

    public int count(int index) {

        return data[index];
    }

    public int balance() {

        return (data[BALANCE_LOW] & 0xFFFF)

                | ((data[BALANCE_HIGH] & 0xFFFF) << 16);
    }

    public int pinLength() {

        return data[PIN_LENGTH];
    }

    public int status() {

        return data[STATUS];
    }

    private void setBalance(int balance) {

        data[BALANCE_LOW] = balance & 0xFFFF;

        data[BALANCE_HIGH] =
                (balance >>> 16) & 0xFFFF;
    }

    private BankStorage bank() {

        return BankStorage.get(level.getServer());
    }

    private UUID cardId() {

        return lockedItem.get(
                ModComponents.BANK_CARD_ID.get()
        );
    }

    @Override
    public boolean stillValid(Player player) {

        if (lockedItem == null) {
            return true;
        }

        if (player.level() != level

                || inventory.getSelectedSlot() != lockedSlot

                || inventory.getItem(lockedSlot) != lockedItem

                || lockedItem.isEmpty()) {

            return false;
        }

        if (!atm) {

            return lockedItem.getItem()
                    instanceof WalletItem;
        }

        if (!(lockedItem.getItem() instanceof BankCardItem)

                || !level.hasChunkAt(atmPos)

                || !AtmBlock.isComplete(level, atmPos)

                || player.distanceToSqr(
                atmPos.getX() + 0.5,
                atmPos.getY() + 0.5,
                atmPos.getZ() + 0.5
        ) > 64) {

            return false;
        }

        UUID id = cardId();

        CardData card = lockedItem.get(
                ModComponents.BANK_CARD_DATA.get()
        );

        return id != null
                && card != null
                && bank().valid(id, card);
    }

    @Override
    public boolean clickMenuButton(
            Player player,
            int buttonId
    ) {

        if (!(player instanceof ServerPlayer)

                || player.containerMenu != this

                || !stillValid(player)

                || lockedItem == null

                || !getCarried().isEmpty()) {

            return false;
        }

        data[STATUS] = 0;

        if (atm && authenticated()
                && (!cardId().equals(authenticatedCard)
                || bank().locked(cardId()))) {

            data[AUTH] = 0;

            authenticatedCard = null;
        }

        if (atm && !authenticated()) {

            handlePin(buttonId);

        }else if (atm
                && buttonId >= HISTORY_OPEN
                && buttonId <= HISTORY_CLOSE) {

            handleHistoryButton(buttonId);
        } else if (buttonId >= DEPOSIT
                && buttonId < DEPOSIT + WalletData.SIZE) {

            deposit(buttonId - DEPOSIT);

        } else if (buttonId >= WITHDRAW
                && buttonId < WITHDRAW + WalletData.SIZE) {

            withdraw(buttonId - WITHDRAW);

        } else {

            return false;
        }

        refresh();

        broadcastChanges();

        return true;
    }

    private void handlePin(int buttonId) {

        if (buttonId >= PIN_DIGIT
                && buttonId < PIN_DIGIT + 10) {

            if (pin.length() < 4) {

                pin.append(
                        buttonId - PIN_DIGIT
                );
            }

        } else if (buttonId == PIN_CLEAR) {

            pin.setLength(0);

        } else if (buttonId == PIN_CONFIRM
                && pin.length() == 4) {

            if (bank().authenticate(
                    cardId(),
                    pin.toString()
            )) {

                authenticatedCard = cardId();

                data[AUTH] = 1;

            } else {

                data[STATUS] =
                        bank().locked(cardId())
                                ? 2
                                : 1;
            }

            pin.setLength(0);
        }
    }

    private void deposit(int index) {

        int available = CashService.count(
                inventory,
                index
        );

        if (available == 0) {

            data[STATUS] = 3;

            return;
        }

        if (atm) {

            long amount = (long) available
                    * CashItem.DENOMINATIONS.get(index);

            if (!bank().changeBalance(
                    cardId(),
                    amount
            )) {

                data[STATUS] = 4;

                return;
            }

            int moved = CashService.take(
                    inventory,
                    index,
                    available
            );

            int actualAmount = moved
                    * CashItem.DENOMINATIONS.get(index);

            if (actualAmount != amount) {
                bank().changeBalance(
                        cardId(),
                        actualAmount - amount
                );
            }

            bank().recordCash(
                    cardId(),
                    actualAmount
            );

        } else {

            WalletData wallet =
                    WalletItem.getData(lockedItem);

            int capacity = WalletData.CAPACITY
                    - wallet.count(index);

            if (capacity <= 0) {

                data[STATUS] = 4;

                return;
            }

            int moved = CashService.take(
                    inventory,
                    index,
                    Math.min(available, capacity)
            );

            saveWallet(
                    wallet.with(
                            index,
                            wallet.count(index) + moved
                    )
            );
        }
    }

    private void withdraw(int index) {

        if (atm) {

            int value =
                    CashItem.DENOMINATIONS.get(index);

            if (!bank().changeBalance(
                    cardId(),
                    -value
            )) {

                data[STATUS] = 5;

                return;
            }

            int moved = CashService.give(
                    inventory,
                    index,
                    1
            );

            if (moved == 0) {
                bank().changeBalance(
                        cardId(),
                        value
                );

                data[STATUS] = 6;

            } else {
                bank().recordCash(
                        cardId(),
                        -value
                );
            }

        } else {

            WalletData wallet =
                    WalletItem.getData(lockedItem);

            int amount = Math.min(
                    64,
                    wallet.count(index)
            );

            if (amount == 0) {

                data[STATUS] = 3;

                return;
            }

            int moved = CashService.give(
                    inventory,
                    index,
                    amount
            );

            if (moved == 0) {

                data[STATUS] = 6;

                return;
            }

            saveWallet(
                    wallet.with(
                            index,
                            wallet.count(index) - moved
                    )
            );
        }
    }

    private void saveWallet(WalletData wallet) {

        lockedItem.set(
                ModComponents.WALLET_DATA.get(),
                wallet
        );

        inventory.setChanged();
    }

    private void refresh() {

        if (lockedItem == null) {
            return;
        }
        if (atm && authenticated()
                && (!Objects.equals(cardId(), authenticatedCard)
                || bank().locked(cardId()))) {

            data[AUTH] = 0;
            authenticatedCard = null;
            historyOpen = false;
            pin.setLength(0);
        }
        data[PIN_LENGTH] = pin.length();

        if (!atm) {

            WalletData wallet =
                    WalletItem.getData(lockedItem);

            for (int i = 0; i < WalletData.SIZE; i++) {

                data[i] = wallet.count(i);
            }

            setBalance(wallet.total());

        } else {

            for (int i = 0; i < WalletData.SIZE; i++) {

                data[i] = CashService.count(
                        inventory,
                        i
                );
            }

            setBalance(
                    authenticated()

                            ? bank().balance(cardId())

                            : 0
            );
        }
        refreshHistory();
    }

    @Override
    public void clicked(
            int slotId,
            int button,
            ContainerInput input,
            Player player
    ) {
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int index
    ) {

        return ItemStack.EMPTY;
    }
    public void transfer(
            ServerPlayer player,
            String recipientNumber,
            int amount
    ) {
        if (!atm
                || lockedItem == null
                || player.containerMenu != this
                || !stillValid(player)
                || !authenticated()
                || !getCarried().isEmpty()) {
            return;
        }

        UUID senderId = cardId();

        if (!senderId.equals(authenticatedCard)
                || bank().locked(senderId)) {

            data[AUTH] = 0;
            authenticatedCard = null;
            pin.setLength(0);
            data[STATUS] = 12;

            refresh();
            broadcastChanges();
            return;
        }

        BankStorage.TransferResult result = bank().transfer(
                senderId,
                recipientNumber,
                amount
        );

        data[STATUS] = switch (result) {
            case SUCCESS -> 7;
            case RECIPIENT_INVALID -> 8;
            case SELF_TRANSFER -> 9;
            case INVALID_AMOUNT -> 10;
            case LIMIT_EXCEEDED -> 11;
            case SENDER_INVALID -> 12;
            case INSUFFICIENT_FUNDS -> 5;
        };

        refresh();
        broadcastChanges();
    }

    @Override
    public void broadcastChanges() {
        if (lockedItem != null) {
            refresh();
        }

        super.broadcastChanges();
    }
    private void handleHistoryButton(int buttonId) {
        switch (buttonId) {
            case HISTORY_OPEN -> {
                historyOpen = true;
                data[HISTORY_PAGE] = 0;
            }

            case HISTORY_PREVIOUS -> {
                if (historyOpen) {
                    data[HISTORY_PAGE] = Math.max(
                            0,
                            data[HISTORY_PAGE] - 1
                    );
                }
            }

            case HISTORY_NEXT -> {
                if (historyOpen) {
                    data[HISTORY_PAGE] = Math.min(
                            historyPageCount() - 1,
                            data[HISTORY_PAGE] + 1
                    );
                }
            }

            case HISTORY_CLOSE -> {
                historyOpen = false;
                data[HISTORY_PAGE] = 0;
            }
        }
    }

    public int historyPage() {
        return data[HISTORY_PAGE];
    }

    public int historyTotal() {
        return data[HISTORY_TOTAL];
    }

    public int historyPageCount() {
        return Math.max(
                1,
                (historyTotal() + HISTORY_ROWS - 1)
                        / HISTORY_ROWS
        );
    }

    private void writeWords(
            int offset,
            long value,
            int count
    ) {
        for (int i = 0; i < count; i++) {
            data[offset + i] =
                    (int) ((value >>> (i * 16)) & 0xFFFF);
        }
    }

    private long readWords(
            int offset,
            int count
    ) {
        long value = 0;

        for (int i = 0; i < count; i++) {
            value |= (long) (data[offset + i] & 0xFFFF)
                    << (i * 16);
        }

        return value;
    }

    public BankTransaction historyEntry(int row) {
        if (row < 0 || row >= HISTORY_ROWS) {
            return null;
        }

        int offset = HISTORY_OFFSET
                + row * HISTORY_ENTRY_SIZE;

        int kind = data[offset];

        if (kind == 0) {
            return null;
        }

        return new BankTransaction(
                kind,
                readWords(offset + 5, 4),
                (int) readWords(offset + 1, 2),
                (int) readWords(offset + 3, 2),
                data[offset + 9]
        );
    }

    private void refreshHistory() {
        Arrays.fill(
                data,
                HISTORY_OFFSET,
                data.length,
                0
        );

        if (!atm
                || !historyOpen
                || !authenticated()
                || !Objects.equals(cardId(), authenticatedCard)
                || bank().locked(cardId())) {

            historyOpen = false;
            data[HISTORY_TOTAL] = 0;
            data[HISTORY_PAGE] = 0;

            return;
        }

        List<BankTransaction> transactions =
                bank().history(cardId());

        data[HISTORY_TOTAL] = transactions.size();

        data[HISTORY_PAGE] = Math.clamp(
                data[HISTORY_PAGE],
                0,
                historyPageCount() - 1
        );

        int start = historyPage() * HISTORY_ROWS;

        for (int row = 0; row < HISTORY_ROWS; row++) {
            int index = start + row;

            if (index >= transactions.size()) {
                break;
            }

            BankTransaction transaction = transactions.get(index);

            int offset = HISTORY_OFFSET
                    + row * HISTORY_ENTRY_SIZE;

            data[offset] = transaction.kind();

            writeWords(
                    offset + 1,
                    transaction.delta(),
                    2
            );

            writeWords(
                    offset + 3,
                    transaction.balance(),
                    2
            );

            writeWords(
                    offset + 5,
                    transaction.timestamp(),
                    4
            );

            data[offset + 9] = transaction.counterparty();
        }
    }
}
package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.document.EnvelopeData;
import me.barbieloth.silentwars.document.EnvelopeState;
import me.barbieloth.silentwars.document.EnvelopeStorage;
import me.barbieloth.silentwars.items.EnvelopeItem;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModItems;
import me.barbieloth.silentwars.registry.ModMenus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.items.StampItem;
import java.util.List;
import java.util.UUID;
import me.barbieloth.silentwars.document.EnvelopeImprintGeometry;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.items.StampItem;
import me.barbieloth.silentwars.document.EnvelopeSeal;
import me.barbieloth.silentwars.document.EnvelopeSealGeometry;
import me.barbieloth.silentwars.document.SealStorage;
import me.barbieloth.silentwars.document.SealBatch;
import me.barbieloth.silentwars.items.SealItem;

public class EnvelopeMenu extends AbstractContainerMenu {

    public static final int BUTTON_CLOSE = 0;
    public static final int BUTTON_OPEN = 1;
    private final SimpleContainer documents;

    private final Inventory inventory;
    private final EnvelopeState state;
    private final int lockedSlot;

    private final EnvelopeStorage storage;
    private final UUID envelopeId;

    private EnvelopeData currentData;

    public EnvelopeMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {
        this(
                containerId,
                inventory,
                buffer.readVarInt(),
                EnvelopeState.values()[buffer.readVarInt()],
                null,
                null,
                null
        );
    }

    private EnvelopeMenu(
            int containerId,
            Inventory inventory,
            int lockedSlot,
            EnvelopeState state,
            EnvelopeStorage storage,
            UUID envelopeId,
            EnvelopeData data
    ) {
        super(ModMenus.ENVELOPE_MENU.get(), containerId);

        this.inventory = inventory;
        this.lockedSlot = lockedSlot;
        this.state = state;
        this.storage = storage;
        this.envelopeId = envelopeId;
        this.currentData = data;

        this.documents = new SimpleContainer(3);

        // Загружаем документы только в доступное меню
        if (data != null && areDocumentsVisible()) {
            List<ItemStack> items = data.documents();

            for (int i = 0; i < 3; i++) {
                documents.setItem(i, items.get(i));
            }
        }

        addDocumentSlots();
        addPlayerInventory();
        addPlayerHotbar();
    }

    public static void open(ServerPlayer player) {

        Inventory inventory = player.getInventory();

        int slot = inventory.getSelectedSlot();

        ItemStack envelope = inventory.getItem(slot);

        if (!(envelope.getItem() instanceof EnvelopeItem)) {
            return;
        }

        UUID id = envelope.get(ModComponents.ENVELOPE_ID.get());

        if (id == null) {
            return;
        }

        EnvelopeStorage storage = EnvelopeStorage.get(
                player.level().getServer()
        );

        EnvelopeData data = storage.find(id);

        if (data == null) {
            return;
        }

        String title = switch (data.state()) {
            case EMPTY -> "menu.silentwars.envelope";
            case CLOSED -> "menu.silentwars.envelope_closed";
            case SEALED -> "menu.silentwars.envelope_sealed";
            case OPENED -> "menu.silentwars.envelope_opened";
        };

        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, playerInventory, p) ->
                                new EnvelopeMenu(
                                        containerId,
                                        playerInventory,
                                        slot,
                                        data.state(),
                                        storage,
                                        id,
                                        data
                                ),
                        Component.translatable(title)
                ),
                buffer -> {
                    buffer.writeVarInt(slot);
                    buffer.writeVarInt(data.state().id());
                }
        );
    }

    public EnvelopeState getState() {
        return state;
    }

    public boolean areDocumentsVisible() {
        return state == EnvelopeState.EMPTY
                || state == EnvelopeState.OPENED;
    }

    public boolean hasDocuments() {
        return !documents.isEmpty();
    }

    public boolean isLockedSlot(int index) {
        return lockedSlot == index;
    }

    private void addDocumentSlots() {

        for (int i = 0; i < 3; i++) {

            addSlot(new Slot(documents, i, 61 + i * 18, 72) {

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return state == EnvelopeState.EMPTY
                            && stack.is(ModItems.DOCUMENT.get());
                }

                @Override
                public boolean mayPickup(Player player) {
                    return areDocumentsVisible();
                }

                @Override
                public boolean isActive() {
                    return areDocumentsVisible();
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public int getMaxStackSize(ItemStack stack) {
                    return 1;
                }
            });
        }
    }

    private void addPlayerInventory() {

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {

                int index = col + row * 9 + 9;

                addSlot(new Slot(
                        inventory,
                        index,
                        8 + col * 18,
                        144 + row * 18
                ));
            }
        }
    }

    private void addPlayerHotbar() {

        for (int i = 0; i < 9; i++) {

            final int index = i;

            addSlot(new Slot(
                    inventory,
                    index,
                    8 + index * 18,
                    202
            ) {
                @Override
                public boolean mayPickup(Player player) {
                    return index != lockedSlot;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return index != lockedSlot;
                }
            });
        }
    }

    @Override
    public boolean stillValid(Player player) {

        if (storage == null) {
            return true;
        }

        if (player.getInventory().getSelectedSlot() != lockedSlot) {
            return false;
        }

        ItemStack stack = inventory.getItem(lockedSlot);

        return stack.getItem() instanceof EnvelopeItem
                && envelopeId.equals(
                stack.get(ModComponents.ENVELOPE_ID.get())
        )
                && storage.find(envelopeId) == currentData;
    }

    @Override
    public void clicked(
            int slotId,
            int button,
            ContainerInput input,
            Player player
    ) {

        if (!stillValid(player)) {
            return;
        }

        int envelopeSlotId = 30 + lockedSlot;

        if (slotId == envelopeSlotId) {
            return;
        }

        if (input == ContainerInput.SWAP && button == lockedSlot) {
            return;
        }

        if (slotId >= 0 && slotId < 3 && !areDocumentsVisible()) {
            return;
        }

        super.clicked(slotId, button, input, player);

        if (storage != null && areDocumentsVisible()) {
            saveDocuments();
        }
    }

    private void saveDocuments() {

        EnvelopeData updated = new EnvelopeData(
                state,
                List.of(
                        documents.getItem(0),
                        documents.getItem(1),
                        documents.getItem(2)
                ),
                currentData.imprint(),
                currentData.imprintX(),
                currentData.seal()
        );

        if (storage.replace(envelopeId, currentData, updated)) {
            currentData = updated;
        }
    }

    // Shift + ЛКМ
    @Override
    public ItemStack quickMoveStack(Player player, int index) {

        if (!stillValid(player)
                || index < 0
                || index >= slots.size()
                || index == 30 + lockedSlot
                || !areDocumentsVisible()) {

            return ItemStack.EMPTY;
        }

        Slot slot = slots.get(index);

        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < 3) {

            if (!moveItemStackTo(stack, 3, 39, true)) {
                return ItemStack.EMPTY;
            }

        } else {

            if (state != EnvelopeState.EMPTY
                    || !stack.is(ModItems.DOCUMENT.get())) {

                return ItemStack.EMPTY;
            }

            if (!moveItemStackTo(stack, 0, 3, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);

        return original;
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {

        if (!(player instanceof ServerPlayer serverPlayer)
                || storage == null
                || !stillValid(player)
                || !getCarried().isEmpty()) {

            return false;
        }

        EnvelopeData updated;

        if (buttonId == BUTTON_CLOSE
                && state == EnvelopeState.EMPTY
                && currentData.hasDocuments()) {

            updated = currentData.close();

        } else if (buttonId == BUTTON_OPEN
                && (state == EnvelopeState.CLOSED
                || state == EnvelopeState.SEALED)) {

            updated = currentData.open();

        } else {

            return false;
        }

        if (!storage.replace(envelopeId, currentData, updated)) {
            return false;
        }

        currentData = updated;

        ItemStack envelope = inventory.getItem(lockedSlot);

        EnvelopeItem.syncEnvelope(envelope, updated);

        inventory.setChanged();

        serverPlayer.closeContainer();

        EnvelopeMenu.open(serverPlayer);

        return true;
    }
    public String getImprint() {

        return inventory.getItem(lockedSlot).getOrDefault(
                ModComponents.ENVELOPE_IMPRINT.get(),
                StampPattern.EMPTY
        );
    }

    public int getImprintX() {

        return inventory.getItem(lockedSlot).getOrDefault(
                ModComponents.ENVELOPE_IMPRINT_X.get(),
                EnvelopeImprintGeometry.DEFAULT_X
        );
    }

    public boolean hasImprint() {

        String pattern = getImprint();

        return StampPattern.isValid(pattern)
                && !StampPattern.isEmpty(pattern);
    }

    public boolean canApplyStamp() {

        ItemStack stamp = getCarried();

        return state == EnvelopeState.CLOSED
                && !hasImprint()
                && stamp.getItem() instanceof StampItem
                && StampItem.hasPattern(stamp);
    }
    public boolean applyStamp(
            ServerPlayer player,
            int x,
            int y
    ) {

        if (storage == null
                || currentData == null
                || !stillValid(player)
                || currentData.hasImprint()
                || !canApplyStamp()
                || !EnvelopeImprintGeometry.canPlace(x, y)) {

            return false;
        }

        String pattern = StampItem.getPattern(getCarried());

        EnvelopeData updated = currentData.withImprint(
                pattern,
                x
        );

        if (!storage.replace(envelopeId, currentData, updated)) {
            return false;
        }

        currentData = updated;

        EnvelopeItem.syncEnvelope(
                inventory.getItem(lockedSlot),
                updated
        );

        inventory.setChanged();

        broadcastChanges();

        return true;
    }
    public EnvelopeSeal getSeal() {

        return inventory.getItem(lockedSlot).get(
                ModComponents.ENVELOPE_SEAL.get()
        );
    }

    public boolean hasSeal() {
        return getSeal() != null;
    }

    public boolean canApplySeal() {

        ItemStack stack = getCarried();

        return state == EnvelopeState.CLOSED
                && hasImprint()
                && !hasSeal()
                && stack.getItem() instanceof SealItem
                && SealItem.hasData(stack)
                && SealBatch.isValidName(
                SealItem.getSealName(stack)
        );
    }

    public boolean canPlaceSeal(int x, int y) {

        return canApplySeal()
                && EnvelopeSealGeometry.canPlace(
                x,
                y,
                getImprintX()
        );
    }

    public boolean applySeal(
            ServerPlayer player,
            int x,
            int y
    ) {

        if (storage == null
                || currentData == null
                || !stillValid(player)
                || !currentData.hasImprint()
                || currentData.hasSeal()
                || !canPlaceSeal(x, y)) {

            return false;
        }

        ItemStack sealStack = getCarried();

        UUID batchId = SealItem.getBatchId(sealStack);

        String name = SealItem.getSealName(sealStack);

        int number = SealItem.getSealNumber(sealStack);

        SealStorage sealStorage = SealStorage.get(
                player.level().getServer()
        );

        if (!sealStorage.isIssued(
                batchId,
                name,
                number
        )) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.seal_invalid"
                    )
            );

            return false;
        }

        if (storage.isSealUsed(number)) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.seal_already_used"
                    )
            );

            return false;
        }

        EnvelopeSeal seal = new EnvelopeSeal(
                batchId,
                name,
                number,
                x
        );

        EnvelopeData updated = currentData.withSeal(seal);

        if (!storage.replace(
                envelopeId,
                currentData,
                updated
        )) {

            return false;
        }

        currentData = updated;

        sealStack.shrink(1);

        if (sealStack.isEmpty()) {
            setCarried(ItemStack.EMPTY);
        }

        EnvelopeItem.syncEnvelope(
                inventory.getItem(lockedSlot),
                updated
        );

        inventory.setChanged();

        player.closeContainer();

        EnvelopeMenu.open(player);

        return true;
    }
}
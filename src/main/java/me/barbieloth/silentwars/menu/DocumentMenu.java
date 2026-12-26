package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.document.DocumentData;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.items.DocumentItem;
import me.barbieloth.silentwars.items.StampItem;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModMenus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DocumentMenu extends AbstractContainerMenu {

    private final Inventory inventory;
    private final int lockedSlot;
    private final ItemStack document;

    private final DocumentData initialData;

    public DocumentMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {

        this(
                containerId,
                inventory,
                buffer.readVarInt(),
                null,
                DocumentData.STREAM_CODEC.decode(buffer)
        );
    }

    private DocumentMenu(
            int containerId,
            Inventory inventory,
            int lockedSlot,
            ItemStack document,
            DocumentData initialData
    ) {

        super(
                ModMenus.DOCUMENT_MENU.get(),
                containerId
        );

        this.inventory = inventory;
        this.lockedSlot = lockedSlot;
        this.document = document;
        this.initialData = initialData;
    }

    public static void open(ServerPlayer player) {

        Inventory inventory = player.getInventory();

        int slot = inventory.getSelectedSlot();

        ItemStack stack = inventory.getItem(slot);

        if (!(stack.getItem() instanceof DocumentItem)) {
            return;
        }

        DocumentData data = DocumentItem.getData(stack);

        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, inv, p) ->
                                new DocumentMenu(
                                        containerId,
                                        inv,
                                        slot,
                                        stack,
                                        data
                                ),
                        Component.translatable(
                                "menu.silentwars.document"
                        )
                ),

                buffer -> {

                    buffer.writeVarInt(slot);

                    DocumentData.STREAM_CODEC.encode(
                            buffer,
                            data
                    );
                }
        );
    }

    public DocumentData getInitialData() {
        return initialData;
    }

    public List<StampChoice> getAvailableStamps() {

        List<StampChoice> stamps = new ArrayList<>();

        for (int slot = 0; slot < 36; slot++) {

            ItemStack stack = inventory.getItem(slot);

            if (stack.getItem() instanceof StampItem
                    && StampItem.hasPattern(stack)) {

                stamps.add(
                        new StampChoice(
                                slot,
                                StampItem.getPattern(stack)
                        )
                );
            }
        }

        return stamps;
    }

    public boolean saveDocument(
            ServerPlayer player,
            String title,
            String text,
            boolean sign,
            int stampSlot,
            String expectedPattern
    ) {

        if (document == null
                || !stillValid(player)
                || DocumentItem.getData(document).isSigned()) {

            return false;
        }

        title = title.strip();

        text = text.replace("\r\n", "\n")
                .replace('\r', '\n');

        if (!DocumentData.isValidTitle(title)
                || !DocumentData.isValidText(text)) {

            return false;
        }

        Optional<DocumentData.Signature> signature =
                Optional.empty();

        if (sign) {

            if (title.isBlank() || text.isBlank()) {
                return false;
            }

            String pattern = StampPattern.EMPTY;

            if (stampSlot != -1) {

                if (stampSlot < 0 || stampSlot >= 36) {
                    return false;
                }

                ItemStack stamp = inventory.getItem(stampSlot);

                if (!(stamp.getItem() instanceof StampItem)
                        || !StampItem.hasPattern(stamp)
                        || !StampItem.getPattern(stamp)
                        .equals(expectedPattern)) {

                    player.sendOverlayMessage(
                            Component.translatable(
                                    "message.silentwars.document_stamp_missing"
                            )
                    );

                    return false;
                }

                pattern = StampItem.getPattern(stamp);

            } else if (!StampPattern.isEmpty(expectedPattern)) {

                return false;
            }

            signature = Optional.of(
                    new DocumentData.Signature(
                            player.getUUID(),
                            player.getName().getString(),
                            pattern
                    )
            );
        }

        DocumentData updated = new DocumentData(
                title,
                text,
                signature
        );

        document.set(
                ModComponents.DOCUMENT_DATA.get(),
                updated
        );

        inventory.setChanged();

        player.sendOverlayMessage(
                Component.translatable(
                        sign
                                ? "message.silentwars.document_signed"
                                : "message.silentwars.document_saved"
                )
        );

        player.closeContainer();

        return true;
    }

    @Override
    public boolean stillValid(Player player) {

        if (document == null) {
            return true;
        }

        return inventory.getSelectedSlot() == lockedSlot
                && inventory.getItem(lockedSlot) == document
                && document.getItem() instanceof DocumentItem;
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

    public record StampChoice(
            int slot,
            String pattern
    ) {
    }
}
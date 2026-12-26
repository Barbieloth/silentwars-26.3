package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.document.SealBatch;
import me.barbieloth.silentwars.document.SealStorage;
import me.barbieloth.silentwars.items.SealPackItem;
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

import java.util.UUID;

public class SealPackEditorMenu extends AbstractContainerMenu {

    private final int lockedSlot;
    private final ItemStack pack;

    public SealPackEditorMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {

        this(
                containerId,
                buffer.readVarInt(),
                null
        );
    }

    private SealPackEditorMenu(
            int containerId,
            int lockedSlot,
            ItemStack pack
    ) {

        super(
                ModMenus.SEAL_PACK_EDITOR_MENU.get(),
                containerId
        );

        this.lockedSlot = lockedSlot;
        this.pack = pack;
    }

    public static void open(ServerPlayer player) {

        Inventory inventory = player.getInventory();

        int slot = inventory.getSelectedSlot();

        ItemStack stack = inventory.getItem(slot);

        if (!(stack.getItem() instanceof SealPackItem)
                || SealPackItem.isNamed(stack)) {

            return;
        }

        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, inv, p) ->
                                new SealPackEditorMenu(
                                        containerId,
                                        slot,
                                        stack
                                ),
                        Component.translatable(
                                "menu.silentwars.seal_pack_editor"
                        )
                ),
                buffer -> buffer.writeVarInt(slot)
        );
    }

    @Override
    public boolean stillValid(Player player) {

        if (pack == null) {
            return true;
        }

        Inventory inventory = player.getInventory();

        return inventory.getSelectedSlot() == lockedSlot
                && inventory.getItem(lockedSlot) == pack
                && pack.getItem() instanceof SealPackItem
                && !SealPackItem.isNamed(pack);
    }

    public boolean saveName(
            ServerPlayer player,
            String input
    ) {

        if (pack == null || !stillValid(player)) {
            return false;
        }

        String name = input.strip();

        if (!SealBatch.isValidName(name)) {
            return false;
        }

        SealStorage storage = SealStorage.get(
                player.level().getServer()
        );

        UUID id = storage.create(name);

        if (id == null) {
            return false;
        }

        SealPackItem.syncPack(
                pack,
                id,
                storage.find(id)
        );

        player.getInventory().setChanged();

        player.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.seal_pack_registered"
                )
        );

        player.closeContainer();

        return true;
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
}
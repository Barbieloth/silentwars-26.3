package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.document.StampPattern;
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

public class StampEditorMenu extends AbstractContainerMenu {

    private final int lockedSlot;
    private final ItemStack stamp;
    private final String initialPattern;

    public StampEditorMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {
        this(
                containerId,
                buffer.readVarInt(),
                null,
                buffer.readUtf(StampPattern.ENCODED_LENGTH)
        );
    }

    private StampEditorMenu(
            int containerId,
            int lockedSlot,
            ItemStack stamp,
            String initialPattern
    ) {
        super(ModMenus.STAMP_EDITOR_MENU.get(), containerId);

        this.lockedSlot = lockedSlot;
        this.stamp = stamp;
        this.initialPattern = initialPattern;
    }

    public static void open(ServerPlayer player) {

        Inventory inventory = player.getInventory();

        int slot = inventory.getSelectedSlot();

        ItemStack stack = inventory.getItem(slot);

        if (!(stack.getItem() instanceof StampItem)
                || StampItem.hasPattern(stack)) {
            return;
        }

        String savedPattern = StampItem.getPattern(stack);

        String pattern = StampPattern.isValid(savedPattern)
                ? savedPattern
                : StampPattern.EMPTY;

        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, inv, p) ->
                                new StampEditorMenu(
                                        containerId,
                                        slot,
                                        stack,
                                        pattern
                                ),
                        Component.translatable(
                                "menu.silentwars.stamp_editor"
                        )
                ),
                buffer -> {
                    buffer.writeVarInt(slot);
                    buffer.writeUtf(
                            pattern,
                            StampPattern.ENCODED_LENGTH
                    );
                }
        );
    }

    public String getInitialPattern() {
        return initialPattern;
    }

    @Override
    public boolean stillValid(Player player) {

        if (stamp == null) {
            return true;
        }

        Inventory inventory = player.getInventory();

        return inventory.getSelectedSlot() == lockedSlot
                && inventory.getItem(lockedSlot) == stamp
                && stamp.getItem() instanceof StampItem;
    }

    public boolean savePattern(
            ServerPlayer player,
            String pattern
    ) {

        if (!stillValid(player)
                || stamp == null
                || StampItem.hasPattern(stamp)
                || !StampPattern.isValid(pattern)
                || StampPattern.isEmpty(pattern)) {

            return false;
        }

        stamp.set(
                ModComponents.STAMP_PATTERN.get(),
                pattern
        );

        player.getInventory().setChanged();

        player.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.stamp_saved"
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
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
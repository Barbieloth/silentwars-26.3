package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.registry.ModMenus;

import momo.motion.MomoDirector;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import me.barbieloth.silentwars.SilentWars;

public class MomoMenu extends AbstractContainerMenu {

    public static final int OUTFIT_BUTTON_OFFSET = 100;

    public static final int SHUTDOWN_BUTTON = 200;
    public static final int TRANSFER_BUTTON = 201;

    private static final int KEY_PRESENT = 1;
    private static final int TRANSFER_PENDING = 2;

    private final MomoEntity momo;
    private final Player viewer;

    private final DataSlot outfit = DataSlot.standalone();
    private final DataSlot security = DataSlot.standalone();

    public MomoMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {
        this(containerId, inventory, (MomoEntity) null);
    }

    public MomoMenu(
            int containerId,
            Inventory inventory,
            MomoEntity momo
    ) {

        super(ModMenus.MOMO_MENU.get(), containerId);

        this.momo = momo;
        this.viewer = inventory.player;

        outfit.set(
                momo == null
                        ? MomoEntity.ALL_OUTFIT
                        : momo.getOutfitMask()
        );

        updateSecurity();

        addDataSlot(outfit);
        addDataSlot(security);
    }
    public boolean isFor(MomoEntity entity) {

        return momo == entity;
    }
    public static void open(
            ServerPlayer player,
            MomoEntity momo
    ) {

        if (!momo.isOwner(player)
                || momo.isShuttingDown()) {
            return;
        }

        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, p) ->
                                new MomoMenu(
                                        id,
                                        inventory,
                                        momo
                                ),
                        momo.getName()
                ),
                buffer -> {}
        );
    }

    private void updateSecurity() {

        if (momo == null) {
            return;
        }

        int flags = 0;

        if (momo.canAdminister(viewer)) {
            flags |= KEY_PRESENT;
        }

        if (momo.isTransferPending()) {
            flags |= TRANSFER_PENDING;
        }

        security.set(flags);
    }

    public boolean hasAccessKey() {
        return (security.get() & KEY_PRESENT) != 0;
    }

    public boolean isTransferPending() {
        return (security.get() & TRANSFER_PENDING) != 0;
    }

    public boolean isLayerVisible(int index) {
        return (outfit.get() & (1 << index)) != 0;
    }

    @Override
    public void broadcastChanges() {

        if (momo != null) {

            outfit.set(momo.getOutfitMask());

            updateSecurity();
        }

        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {

        return momo == null
                || (momo.isAlive()
                && momo.isOwner(player)
                && !momo.isShuttingDown()
                && momo.level() == player.level()
                && player.distanceToSqr(momo) <= 64);
    }

    @Override
    public boolean clickMenuButton(
            Player player,
            int buttonId
    ) {

        if (!(player instanceof ServerPlayer serverPlayer)
                || player.containerMenu != this
                || momo == null
                || !stillValid(player)) {

            return false;
        }

        if (buttonId == SHUTDOWN_BUTTON
                || buttonId == MomoDirector.Clip.SHUTDOWN.ordinal()) {

            SilentWars.LOGGER.info(
                    "Momo shutdown requested. Key authorized: {}",
                    momo.canAdminister(serverPlayer)
            );

            if (!momo.canAdminister(serverPlayer)) {

                serverPlayer.closeContainer();

                serverPlayer.sendOverlayMessage(
                        Component.translatable(
                                "label.silentwars.momo_key_missing"
                        )
                );

                return false;
            }

            boolean success = momo.beginShutdown(serverPlayer);

            serverPlayer.closeContainer();

            SilentWars.LOGGER.info(
                    "Momo shutdown accepted: {}",
                    success
            );

            return success;
        }

        if (buttonId == TRANSFER_BUTTON) {

            boolean success = momo.isTransferPending()
                    ? momo.cancelOwnershipTransfer(serverPlayer)
                    : momo.beginOwnershipTransfer(serverPlayer);

            broadcastChanges();

            return success;
        }

        int layerIndex = buttonId - OUTFIT_BUTTON_OFFSET;

        if (layerIndex >= 0
                && layerIndex < MomoDirector.Layer.values().length) {

            momo.toggleOutfit(layerIndex);

            broadcastChanges();

            return true;
        }

        if (buttonId >= 0
                && buttonId < MomoDirector.Clip.values().length) {

            momo.playAnimation(buttonId);

            serverPlayer.closeContainer();

            return true;
        }

        return false;
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int index
    ) {
        return ItemStack.EMPTY;
    }
}
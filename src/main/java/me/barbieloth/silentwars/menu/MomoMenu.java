package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.registry.ModMenus;

import momo.motion.MomoDirector;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public class MomoMenu extends AbstractContainerMenu {

    public static final int OUTFIT_BUTTON_OFFSET = 100;

    private final MomoEntity momo;

    private final DataSlot outfit = DataSlot.standalone();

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

        outfit.set(
                momo == null
                        ? MomoEntity.ALL_OUTFIT
                        : momo.getOutfitMask()
        );

        addDataSlot(outfit);
    }

    public static void open(
            ServerPlayer player,
            MomoEntity momo
    ) {
        if (!momo.isOwner(player)) {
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

    public boolean isLayerVisible(int index) {
        return (outfit.get() & (1 << index)) != 0;
    }

    @Override
    public void broadcastChanges() {
        if (momo != null) {
            outfit.set(momo.getOutfitMask());
        }

        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {

        return momo == null
                || (momo.isAlive()
                && momo.isOwner(player)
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
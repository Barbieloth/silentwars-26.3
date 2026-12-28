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
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public class MomoMenu extends AbstractContainerMenu {

    private final MomoEntity momo;

    public MomoMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {

        this(containerId, null);
    }

    private MomoMenu(
            int containerId,
            MomoEntity momo
    ) {

        super(
                ModMenus.MOMO_MENU.get(),
                containerId
        );

        this.momo = momo;
    }

    public static void open(
            ServerPlayer player,
            MomoEntity momo
    ) {

        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, p) ->
                                new MomoMenu(id, momo),

                        Component.translatable(
                                "menu.silentwars.momo"
                        )
                ),

                buffer -> {
                }
        );
    }

    @Override
    public boolean stillValid(Player player) {

        if (momo == null) {
            return true;
        }

        return momo.isAlive()
                && player.level() == momo.level()
                && player.distanceToSqr(momo) <= 64.0;
    }

    @Override
    public boolean clickMenuButton(
            Player player,
            int buttonId
    ) {

        if (!(player instanceof ServerPlayer serverPlayer)
                || player.containerMenu != this
                || momo == null
                || !stillValid(player)
                || buttonId < 0
                || buttonId >= MomoDirector.Clip.values().length) {

            return false;
        }

        momo.playAnimation(buttonId);

        serverPlayer.closeContainer();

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
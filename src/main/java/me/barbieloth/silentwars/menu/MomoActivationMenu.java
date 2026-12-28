package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.blockentity.MomoInactiveBlockEntity;
import me.barbieloth.silentwars.blocks.MomoInactiveBlock;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.registry.ModEntities;
import me.barbieloth.silentwars.registry.ModMenus;

import momo.motion.MomoDirector;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class MomoActivationMenu extends AbstractContainerMenu {

    public static final int MAX_NAME_LENGTH = 24;

    private final MomoInactiveBlockEntity inactive;

    public MomoActivationMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {
        this(containerId, null);
    }

    public MomoActivationMenu(
            int containerId,
            MomoInactiveBlockEntity inactive
    ) {
        super(
                ModMenus.MOMO_ACTIVATION_MENU.get(),
                containerId
        );

        this.inactive = inactive;
    }

    public static void open(
            ServerPlayer player,
            MomoInactiveBlockEntity inactive
    ) {
        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, p) ->
                                new MomoActivationMenu(id, inactive),
                        Component.translatable(
                                "menu.silentwars.momo_activation"
                        )
                ),
                buffer -> {}
        );
    }

    public static boolean validName(String name) {
        return name != null
                && !name.isBlank()
                && name.length() <= MAX_NAME_LENGTH
                && name.chars().noneMatch(
                Character::isISOControl
        );
    }

    @Override
    public boolean stillValid(Player player) {
        if (inactive == null) {
            return true;
        }

        var level = inactive.getLevel();
        var pos = inactive.getBlockPos();

        return level != null
                && player.level() == level
                && level.hasChunkAt(pos)
                && level.getBlockEntity(pos) == inactive
                && player.distanceToSqr(
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5
        ) <= 64;
    }

    public void activate(
            ServerPlayer player,
            String input
    ) {
        if (player.containerMenu != this
                || inactive == null
                || !stillValid(player)
                || !validName(input)) {
            return;
        }

        String name = input.strip();

        if (!(inactive.getLevel() instanceof ServerLevel level)) {
            return;
        }

        BlockPos pos = inactive.getBlockPos();
        BlockState state = level.getBlockState(pos);

        if (!level.getBlockState(pos.above()).isAir()) {
            showBlockedMessage(player);
            return;
        }

        MomoEntity momo = new MomoEntity(
                ModEntities.MOMO.get(),
                level
        );

        momo.absSnapTo(
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                state.getValue(MomoInactiveBlock.FACING).toYRot(),
                0
        );

        momo.setCustomName(Component.literal(name));
        momo.setCustomNameVisible(true);
        momo.setPersistenceRequired();

        if (!level.removeBlock(pos, false)) {
            return;
        }

        if (!level.noCollision(momo, momo.getBoundingBox())
                || !level.addFreshEntity(momo)) {

            level.setBlock(
                    pos,
                    state,
                    Block.UPDATE_ALL
            );

            showBlockedMessage(player);
            player.closeContainer();
            return;
        }

        momo.playAnimation(
                MomoDirector.Clip.BOOT_UP.ordinal()
        );

        player.closeContainer();
    }

    private void showBlockedMessage(ServerPlayer player) {
        player.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.momo_blocked"
                )
        );
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int index
    ) {
        return ItemStack.EMPTY;
    }
}
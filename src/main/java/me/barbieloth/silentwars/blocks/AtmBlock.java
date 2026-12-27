package me.barbieloth.silentwars.blocks;

import me.barbieloth.silentwars.items.BankCardItem;
import me.barbieloth.silentwars.menu.MoneyMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class AtmBlock extends Block {

    public AtmBlock(Properties properties) {

        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {

        if (hand == InteractionHand.MAIN_HAND
                && stack.getItem() instanceof BankCardItem) {

            if (player instanceof ServerPlayer serverPlayer) {

                if (BankCardItem.activate(
                        serverPlayer,
                        stack
                )) {

                    MoneyMenu.openAtm(
                            serverPlayer,
                            pos
                    );

                } else {

                    player.sendOverlayMessage(
                            Component.translatable(
                                    "money.silentwars.card_invalid"
                            )
                    );
                }
            }

            return InteractionResult.SUCCESS;
        }

        return super.useItemOn(
                stack,
                state,
                level,
                pos,
                player,
                hand,
                hitResult
        );
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {

        if (player instanceof ServerPlayer) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "money.silentwars.card_required"
                    )
            );
        }

        return InteractionResult.SUCCESS;
    }
}
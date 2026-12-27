package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.economy.WalletData;
import me.barbieloth.silentwars.menu.MoneyMenu;
import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class WalletItem extends Item {

    public WalletItem(Properties properties) {

        super(properties);
    }

    public static WalletData getData(ItemStack stack) {

        return stack.getOrDefault(
                ModComponents.WALLET_DATA.get(),
                WalletData.EMPTY
        );
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {

        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer) {

            MoneyMenu.openWallet(serverPlayer);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        tooltip.accept(
                Component.translatable(
                        "money.silentwars.total",
                        getData(stack).total()
                ).withStyle(ChatFormatting.GOLD)
        );
    }
}
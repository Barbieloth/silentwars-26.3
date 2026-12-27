package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.economy.BankStorage;
import me.barbieloth.silentwars.economy.CardData;
import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.UUID;
import java.util.function.Consumer;

public class BankCardItem extends Item {

    public BankCardItem(Properties properties) {

        super(properties);
    }

    public static boolean activate(
            ServerPlayer player,
            ItemStack stack
    ) {

        BankStorage bank = BankStorage.get(
                player.level().getServer()
        );

        UUID id = stack.get(
                ModComponents.BANK_CARD_ID.get()
        );

        CardData data = stack.get(
                ModComponents.BANK_CARD_DATA.get()
        );

        if (id != null || data != null) {

            return id != null
                    && data != null
                    && bank.valid(id, data);
        }

        BankStorage.IssuedCard issued =
                bank.issue(
                        player.getScoreboardName()
                );

        stack.set(
                ModComponents.BANK_CARD_ID.get(),
                issued.id()
        );

        stack.set(
                ModComponents.BANK_CARD_DATA.get(),
                issued.card()
        );

        player.getInventory().setChanged();

        player.sendSystemMessage(
                Component.translatable(
                        "money.silentwars.pin_issued",
                        issued.pin()
                ).withStyle(ChatFormatting.GOLD)
        );

        return true;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        CardData card = stack.get(
                ModComponents.BANK_CARD_DATA.get()
        );

        if (card == null) {

            tooltip.accept(
                    Component.translatable(
                            "money.silentwars.card_inactive"
                    )
            );

            return;
        }

        tooltip.accept(
                Component.literal(
                        card.formattedNumber()
                ).withStyle(ChatFormatting.GOLD)
        );

        tooltip.accept(
                Component.literal(card.owner())
        );

        tooltip.accept(
                Component.literal(
                        "VALID THRU: "
                                + card.formattedExpiry()
                )
        );

        tooltip.accept(
                Component.literal(
                        "CVV: " + card.cvv()
                )
        );
    }
}
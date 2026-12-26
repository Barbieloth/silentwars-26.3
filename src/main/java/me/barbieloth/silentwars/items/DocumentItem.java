package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.document.DocumentData;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.menu.DocumentMenu;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.tooltip.StampTooltip;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Consumer;

public class DocumentItem extends Item {

    public DocumentItem(Properties properties) {
        super(properties);
    }

    public static DocumentData getData(ItemStack stack) {

        return stack.getOrDefault(
                ModComponents.DOCUMENT_DATA.get(),
                DocumentData.EMPTY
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
            DocumentMenu.open(serverPlayer);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        DocumentData data = getData(stack);

        if (!data.title().isBlank()) {

            tooltip.accept(
                    Component.literal(data.title())
                            .withStyle(ChatFormatting.WHITE)
            );
        }

        if (data.isSigned()) {

            DocumentData.Signature signature =
                    data.signature().orElseThrow();

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.document_author",
                            signature.authorName()
                    ).withStyle(ChatFormatting.GRAY)
            );

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.document_signed"
                    ).withStyle(ChatFormatting.GREEN)
            );

        } else {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.document_draft"
                    ).withStyle(ChatFormatting.YELLOW)
            );
        }
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(
            ItemStack stack
    ) {

        String pattern = getData(stack).getStamp();

        if (!StampPattern.isValid(pattern)
                || StampPattern.isEmpty(pattern)) {

            return Optional.empty();
        }

        return Optional.of(
                new StampTooltip(pattern)
        );
    }
}
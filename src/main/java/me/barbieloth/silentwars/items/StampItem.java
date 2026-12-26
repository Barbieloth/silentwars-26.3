package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.menu.StampEditorMenu;
import me.barbieloth.silentwars.registry.ModComponents;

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
import me.barbieloth.silentwars.tooltip.StampTooltip;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import java.util.Optional;
import java.util.function.Consumer;

public class StampItem extends Item {

    public StampItem(Properties properties) {
        super(properties);
    }

    public static String getPattern(ItemStack stack) {

        return stack.getOrDefault(
                ModComponents.STAMP_PATTERN.get(),
                StampPattern.EMPTY
        );
    }

    public static boolean hasPattern(ItemStack stack) {

        String pattern = getPattern(stack);

        return StampPattern.isValid(pattern)
                && !StampPattern.isEmpty(pattern);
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

            ItemStack stack = player.getItemInHand(hand);

            if (hasPattern(stack)) {

                player.sendOverlayMessage(
                        Component.translatable(
                                "message.silentwars.stamp_locked"
                        )
                );

                return InteractionResult.SUCCESS;
            }

            StampEditorMenu.open(serverPlayer);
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

        tooltip.accept(
                Component.translatable(
                        hasPattern(stack)
                                ? "tooltip.silentwars.stamp_ready"
                                : "tooltip.silentwars.stamp_empty"
                )
        );
        if (hasPattern(stack)) {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.stamp_locked"
                    )
            );
        }
    }
    @Override
    public Optional<TooltipComponent> getTooltipImage(
            ItemStack stack
    ) {

        if (!hasPattern(stack)) {
            return Optional.empty();
        }

        return Optional.of(
                new StampTooltip(getPattern(stack))
        );
    }
}
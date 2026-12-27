package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.signal.FmBand;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class RadioReceiverItem extends Item {

    public RadioReceiverItem(Properties properties) {

        super(properties);
    }

    public static int getChannel(ItemStack stack) {

        return stack.getOrDefault(
                ModComponents.FM_CHANNEL.get(),
                FmBand.DEFAULT_CHANNEL
        );
    }

    public static long getFrequency(ItemStack stack) {

        return FmBand.toHz(
                getChannel(stack)
        );
    }

    public static boolean isEnabled(ItemStack stack) {

        return stack.getOrDefault(
                ModComponents.FM_ENABLED.get(),
                false
        );
    }

    public static boolean tunedTo(
            ItemStack stack,
            long frequencyHz
    ) {

        return stack.getItem() instanceof RadioReceiverItem

                && isEnabled(stack)

                && getFrequency(stack) == frequencyHz;
    }

    public void tune(
            ItemStack stack,
            int direction,
            boolean fast
    ) {

        int step = Integer.signum(direction)
                * (fast ? 10 : 1);

        int channel = FmBand.wrapChannel(
                getChannel(stack),
                step
        );

        stack.set(
                ModComponents.FM_CHANNEL.get(),
                channel
        );
    }

    public Component describe(ItemStack stack) {

        return Component.translatable(
                "message.silentwars.fm_receiver",
                FmBand.format(getChannel(stack)),
                Component.translatable(
                        isEnabled(stack)

                                ? "status.silentwars.fm_on"

                                : "status.silentwars.fm_off"
                )
        );
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {

        if (!level.isClientSide()) {

            ItemStack stack =
                    player.getItemInHand(hand);

            stack.set(
                    ModComponents.FM_ENABLED.get(),
                    !isEnabled(stack)
            );

            player.sendOverlayMessage(
                    describe(stack)
            );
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
                describe(stack).copy().withStyle(
                        isEnabled(stack)

                                ? ChatFormatting.GREEN

                                : ChatFormatting.GRAY
                )
        );

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.fm_controls"
                ).withStyle(ChatFormatting.DARK_GRAY)
        );
    }
}
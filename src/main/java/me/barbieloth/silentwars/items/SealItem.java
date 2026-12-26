package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

public class SealItem extends Item {

    public SealItem(Properties properties) {
        super(properties);
    }

    public static UUID getBatchId(ItemStack stack) {

        return stack.get(ModComponents.SEAL_BATCH_ID.get());
    }

    public static String getSealName(ItemStack stack) {

        return stack.getOrDefault(
                ModComponents.SEAL_NAME.get(),
                ""
        );
    }

    public static int getSealNumber(ItemStack stack) {

        return stack.getOrDefault(
                ModComponents.SEAL_NUMBER.get(),
                0
        );
    }

    public static String formatNumber(int number) {

        return String.format(
                Locale.ROOT,
                "%06d",
                number
        );
    }

    public static boolean hasData(ItemStack stack) {

        return getBatchId(stack) != null
                && !getSealName(stack).isBlank()
                && getSealNumber(stack) > 0;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        if (!hasData(stack)) {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.seal_invalid"
                    ).withStyle(ChatFormatting.RED)
            );

            return;
        }

        tooltip.accept(
                Component.literal(getSealName(stack))
                        .withStyle(ChatFormatting.GRAY)
        );

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.seal_number",
                        formatNumber(getSealNumber(stack))
                ).withStyle(ChatFormatting.GOLD)
        );
    }
}
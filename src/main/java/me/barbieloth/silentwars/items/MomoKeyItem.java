package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.momo.MomoKeyData;
import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.function.Consumer;

public class MomoKeyItem extends Item {

    public MomoKeyItem(Properties properties) {
        super(properties);
    }

    public static MomoKeyData getData(ItemStack stack) {

        return stack.get(
                ModComponents.MOMO_KEY_DATA.get()
        );
    }

    public static boolean isBlank(ItemStack stack) {

        return stack.getItem() instanceof MomoKeyItem
                && stack.getCount() == 1
                && getData(stack) == null;
    }

    public static boolean bind(
            ItemStack stack,
            MomoIdentity identity
    ) {

        if (!isBlank(stack) || identity == null) {
            return false;
        }

        stack.set(
                ModComponents.MOMO_KEY_DATA.get(),
                new MomoKeyData(
                        identity.androidId(),
                        identity.keyId()
                )
        );

        return true;
    }

    public static boolean matches(
            ItemStack stack,
            MomoIdentity identity
    ) {

        if (!(stack.getItem() instanceof MomoKeyItem)
                || stack.getCount() != 1
                || identity == null) {
            return false;
        }

        MomoKeyData data = getData(stack);

        return data != null
                && data.androidId().equals(identity.androidId())
                && data.keyId().equals(identity.keyId());
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        MomoKeyData data = getData(stack);

        if (data == null) {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.momo_key_blank"
                    ).withStyle(ChatFormatting.YELLOW)
            );

            return;
        }

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.momo_key_bound"
                ).withStyle(ChatFormatting.GREEN)
        );

        String serial = data.androidId()
                .toString()
                .substring(0, 8)
                .toUpperCase(Locale.ROOT);

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.momo_key_serial",
                        serial
                ).withStyle(ChatFormatting.GRAY)
        );
    }
    public static boolean rekey(
            ItemStack stack,
            MomoIdentity previous,
            MomoIdentity replacement
    ) {

        if (!matches(stack, previous)
                || replacement == null
                || !previous.androidId().equals(
                replacement.androidId()
        )) {
            return false;
        }

        stack.set(
                ModComponents.MOMO_KEY_DATA.get(),
                new MomoKeyData(
                        replacement.androidId(),
                        replacement.keyId()
                )
        );

        return true;
    }
}
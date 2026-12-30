package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoWear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class MomoPartItem extends Item {

    public MomoPartItem(Properties properties) {

        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {

        return super.getName(stack).copy().append(" " + MomoPart.generation(stack).label);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        int wear = MomoPart.getWear(stack);
        var tier = MomoPart.generation(stack);

        tooltip.accept(Component.translatable(
                "tooltip.silentwars.momo_generation_stats",
                tier.performance, tier.powerSaving
        ).withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable(
                "tooltip.silentwars.momo_generation_wear",
                tier.operatingWear, tier.damageWear
        ).withStyle(ChatFormatting.GRAY));

        ChatFormatting color = wear >= MomoWear.CRITICAL
                ? ChatFormatting.RED
                : wear >= 5000
                ? ChatFormatting.YELLOW
                : ChatFormatting.GREEN;

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.momo_part_wear",
                        MomoWear.format(wear)
                ).withStyle(color)
        );

        if (MomoPart.isBroken(stack)) {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.momo_part_broken"
                    ).withStyle(ChatFormatting.RED)
            );
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {

        return MomoPart.getWear(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {

        return Math.round(
                13.0F * (
                        1.0F - MomoPart.getWear(stack)
                                / (float) MomoWear.MAX
                )
        );
    }

    @Override
    public int getBarColor(ItemStack stack) {

        int wear = MomoPart.getWear(stack);

        if (wear >= MomoWear.CRITICAL) {

            return 0xDF4444;
        }

        if (wear >= 5000) {

            return 0xE8BA48;
        }

        return 0x54CD78;
    }
}

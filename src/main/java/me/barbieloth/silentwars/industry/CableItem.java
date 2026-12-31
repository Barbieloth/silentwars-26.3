package me.barbieloth.silentwars.industry;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

final class CableItem extends Item {
    private final Cable cable;

    CableItem(Properties properties,Cable cable) {
        super(properties);
        this.cable=cable;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.literal(cable.area+" mm²   ·   "+(int)cable.amps+" A   ·   "+
                String.format(java.util.Locale.ROOT,"%.4f Ω/m",cable.rho/cable.area)));
        tooltip.accept(Component.translatable("grid.silentwars.cable_hint"));
    }
}

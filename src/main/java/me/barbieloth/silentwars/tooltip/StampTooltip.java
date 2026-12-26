package me.barbieloth.silentwars.tooltip;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record StampTooltip(
        String pattern
) implements TooltipComponent {
}
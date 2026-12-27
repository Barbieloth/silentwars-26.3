package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.tower.controller.ControllerTier;

import net.minecraft.world.item.Item;

public class ControllerItem extends Item {

    private final ControllerTier tier;

    public ControllerItem(
            ControllerTier tier,
            Properties properties
    ) {
        super(properties);

        this.tier = tier;
    }

    public ControllerTier getTier() {
        return tier;
    }
}
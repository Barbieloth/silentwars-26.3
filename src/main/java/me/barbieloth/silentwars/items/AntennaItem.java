package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.tower.antenna.AntennaType;

import net.minecraft.world.item.Item;

public class AntennaItem extends Item {

    private final AntennaType type;

    public AntennaItem(
            AntennaType type,
            Properties properties
    ) {
        super(properties);

        this.type = type;
    }

    public AntennaType getType() {
        return type;
    }
}
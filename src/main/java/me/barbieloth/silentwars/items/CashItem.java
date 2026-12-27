package me.barbieloth.silentwars.items;

import net.minecraft.world.item.Item;

import java.util.List;

public class CashItem extends Item {

    public static final List<Integer> DENOMINATIONS =
            List.of(
                    1, 2, 5, 10, 20, 50,
                    100, 200, 500, 1000, 2000
            );

    private final int value;

    public CashItem(
            int value,
            Properties properties
    ) {

        super(properties);

        this.value = value;
    }

    public int getValue() {

        return value;
    }
}
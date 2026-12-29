package me.barbieloth.silentwars.momo.hardware;

import me.barbieloth.silentwars.registry.ModItems;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum MomoPart {

    CHEST,
    HEAD,
    LEFT_ARM,
    RIGHT_ARM,
    LEFT_LEG,
    RIGHT_LEG;

    public Item getItem() {

        return switch (this) {

            case CHEST -> ModItems.MOMO_BATTERY.get();

            case HEAD -> ModItems.MOMO_PROCESSOR.get();

            case LEFT_ARM -> ModItems.MOMO_SENSOR.get();

            case RIGHT_ARM, LEFT_LEG ->
                    ModItems.MOMO_SERVO.get();

            case RIGHT_LEG ->
                    ModItems.MOMO_POWER_MODULE.get();
        };
    }

    public ItemStack createStack() {

        return new ItemStack(getItem());
    }

    public boolean accepts(ItemStack stack) {

        return ItemStack.isSameItemSameComponents(
                stack,
                createStack()
        );
    }

    public String translationKey() {

        return "label.silentwars.momo_panel."
                + ordinal();
    }
}
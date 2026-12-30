package me.barbieloth.silentwars.momo.hardware;

import me.barbieloth.silentwars.registry.ModComponents;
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

    public ItemStack createStack(int wear) {

        return createStack(MomoGeneration.MK_I, wear);
    }

    public ItemStack createStack(MomoGeneration generation, int wear) {

        ItemStack stack = createStack();

        if (generation != MomoGeneration.MK_I) {

            stack.set(ModComponents.MOMO_GENERATION.get(), generation);
        }

        setWear(stack, wear);

        return stack;
    }

    public boolean accepts(ItemStack stack) {

        return !stack.isEmpty()
                && stack.is(getItem())
                && stack.getCount() == 1;
    }

    public static MomoGeneration generation(ItemStack stack) {

        return stack.getOrDefault(ModComponents.MOMO_GENERATION.get(), MomoGeneration.MK_I);
    }

    public static int getWear(ItemStack stack) {

        if (stack.isEmpty()) {

            return 0;
        }

        Integer wear = stack.get(
                ModComponents.MOMO_PART_WEAR.get()
        );

        return wear == null
                ? 0
                : MomoWear.clamp(wear);
    }

    public static void setWear(ItemStack stack, int wear) {

        if (stack.isEmpty()) {

            return;
        }

        stack.set(
                ModComponents.MOMO_PART_WEAR.get(),
                MomoWear.clamp(wear)
        );
    }

    public static boolean isBroken(ItemStack stack) {

        return !stack.isEmpty()
                && getWear(stack) >= MomoWear.MAX;
    }

    public String translationKey() {

        return "label.silentwars.momo_panel."
                + ordinal();
    }
}

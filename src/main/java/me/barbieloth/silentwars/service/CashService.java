package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.registry.ModItems;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class CashService {

    private CashService() {
    }

    public static int count(
            Inventory inventory,
            int denomination
    ) {

        int count = 0;

        for (int slot = 0; slot < 36; slot++) {

            ItemStack stack = inventory.getItem(slot);

            if (stack.is(
                    ModItems.BANKNOTES.get(denomination).get()
            )) {

                count += stack.getCount();
            }
        }

        return count;
    }

    public static int take(
            Inventory inventory,
            int denomination,
            int amount
    ) {

        int remaining = amount;

        for (int slot = 0;
             slot < 36 && remaining > 0;
             slot++) {

            ItemStack stack = inventory.getItem(slot);

            if (!stack.is(
                    ModItems.BANKNOTES.get(denomination).get()
            )) {

                continue;
            }

            int removed = Math.min(
                    remaining,
                    stack.getCount()
            );

            stack.shrink(removed);

            remaining -= removed;

            if (stack.isEmpty()) {

                inventory.setItem(
                        slot,
                        ItemStack.EMPTY
                );
            }
        }

        inventory.setChanged();

        return amount - remaining;
    }

    public static int give(
            Inventory inventory,
            int denomination,
            int amount
    ) {

        ItemStack template = new ItemStack(
                ModItems.BANKNOTES.get(denomination).get()
        );

        int remaining = amount;

        for (int slot = 0;
             slot < 36 && remaining > 0;
             slot++) {

            ItemStack stack = inventory.getItem(slot);

            if (stack.isEmpty()) {
                continue;
            }

            if (!ItemStack.isSameItemSameComponents(
                    stack,
                    template
            )) {

                continue;
            }

            int added = Math.min(
                    remaining,
                    Math.max(
                            0,
                            stack.getMaxStackSize()
                                    - stack.getCount()
                    )
            );

            stack.grow(added);

            remaining -= added;
        }

        for (int slot = 0;
             slot < 36 && remaining > 0;
             slot++) {

            if (!inventory.getItem(slot).isEmpty()) {
                continue;
            }

            int added = Math.min(
                    remaining,
                    template.getMaxStackSize()
            );

            ItemStack stack = template.copy();

            stack.setCount(added);

            inventory.setItem(slot, stack);

            remaining -= added;
        }

        inventory.setChanged();

        return amount - remaining;
    }
}
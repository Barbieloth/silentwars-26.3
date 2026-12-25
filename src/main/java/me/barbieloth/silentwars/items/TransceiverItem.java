package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class TransceiverItem extends Item {
    public static final int MAX_FREQUENCY = 16;
    private static final int ANTENNA_MAX = 3;

    public TransceiverItem(Properties properties) {
        super(properties);
    }

    public static int getFrequency(ItemStack stack) {
        return stack.getOrDefault(ModComponents.FREQUENCY.get(), 1);
    }

    public static void changeFrequency(ItemStack stack, int step) {
        int next = Math.floorMod(getFrequency(stack) - 1 + step, MAX_FREQUENCY) + 1;
        stack.set(ModComponents.FREQUENCY.get(), next);
    }

    // extends the antenna while held, retracts it otherwise
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        if (level.getGameTime() % 2 != 0) return;

        boolean held = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
        int current = stack.getOrDefault(ModComponents.ANTENNA.get(), 0);
        int next = Math.clamp(current + (held ? 1 : -1), 0, ANTENNA_MAX);
        if (next != current) {
            stack.set(ModComponents.ANTENNA.get(), next);
        }
    }

    // without this the hand would bob on every data change
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("message.silentwars.frequency", getFrequency(stack)));
    }
}
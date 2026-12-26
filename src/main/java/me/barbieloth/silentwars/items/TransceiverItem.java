package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class TransceiverItem extends Item {
    public static final int MAX_FREQUENCY = 16;
    public static final int ANTENNA_MAX = 2;

    public TransceiverItem(Properties properties) {
        super(properties);
    }

    public static int getFrequency(ItemStack stack) {
        return stack.getOrDefault(ModComponents.FREQUENCY.get(), 1);
    }

    public static int getAntenna(ItemStack stack) {
        return stack.getOrDefault(ModComponents.ANTENNA.get(), 0);
    }

    public static void changeFrequency(ItemStack stack, int step) {
        int next = Math.floorMod(getFrequency(stack) - 1 + step, MAX_FREQUENCY) + 1;
        stack.set(ModComponents.FREQUENCY.get(), next);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            ItemStack stack = player.getItemInHand(hand);
            int target = stack.getOrDefault(ModComponents.ANTENNA_TARGET.get(), ANTENNA_MAX);
            int next = (target + 1) % (ANTENNA_MAX + 1);
            stack.set(ModComponents.ANTENNA_TARGET.get(), next);
            player.sendOverlayMessage(Component.translatable("message.silentwars.antenna", next));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        if (level.getGameTime() % 3 != 0) return;

        boolean held = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
        int goal = held ? stack.getOrDefault(ModComponents.ANTENNA_TARGET.get(), ANTENNA_MAX) : 0;
        int current = getAntenna(stack);
        if (current != goal) {
            stack.set(ModComponents.ANTENNA.get(), current + Integer.signum(goal - current));
        }
    }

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
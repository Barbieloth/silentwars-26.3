package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class RadioItem extends Item {
    public static final int MAX_FREQUENCY = 16;

    public RadioItem(Properties properties) {
        super(properties);
    }

    public static int getFrequency(ItemStack stack) {
        return stack.getOrDefault(ModComponents.FREQUENCY.get(), 1);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            ItemStack stack = player.getItemInHand(hand);
            int step = player.isShiftKeyDown() ? -1 : 1;
            int next = Math.floorMod(getFrequency(stack) - 1 + step, MAX_FREQUENCY) + 1;
            stack.set(ModComponents.FREQUENCY.get(), next);
            player.sendOverlayMessage(Component.translatable("message.silentwars.frequency", next));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("message.silentwars.frequency", getFrequency(stack)));
    }
}
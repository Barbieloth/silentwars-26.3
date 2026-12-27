package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.signal.Frequency;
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
import me.barbieloth.silentwars.config.ServerConfig;
import java.util.function.Consumer;

public class TransceiverItem extends Item {
    public static final int MAX_CHANNEL = 16;
    public static final int ANTENNA_MAX = 2;

    private final RadioTier tier;

    public TransceiverItem(RadioTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public RadioTier tier() {
        return tier;
    }

    public static int getChannel(ItemStack stack) {
        return stack.getOrDefault(ModComponents.FREQUENCY.get(), 1);
    }

    public int getFrequency(ItemStack stack) {
        if (tier == RadioTier.SIMPLE) {
            return Frequency.ofChannel(getChannel(stack));
        }
        return stack.getOrDefault(ModComponents.TUNING.get(), Frequency.of(tier.defaultMhz, 0));
    }

    public static int getAntenna(ItemStack stack) {
        return stack.getOrDefault(ModComponents.ANTENNA.get(), 0);
    }

    public Component describe(ItemStack stack) {
        String mhz = Frequency.format(getFrequency(stack));
        return tier == RadioTier.SIMPLE
                ? Component.translatable("message.silentwars.frequency", getChannel(stack), mhz)
                : Component.translatable("message.silentwars.tuned", mhz);
    }

    // fine = true changes the fraction, otherwise the whole MHz
    public void tune(ItemStack stack, int step, boolean fine) {
        if (tier == RadioTier.SIMPLE) {
            int next = Math.floorMod(getChannel(stack) - 1 + step, MAX_CHANNEL) + 1;
            stack.set(ModComponents.FREQUENCY.get(), next);
            return;
        }
        int current = getFrequency(stack);
        int mhz = current / Frequency.STEPS;
        int fraction = current % Frequency.STEPS;
        if (fine) {
            fraction = Math.floorMod(fraction + step, Frequency.STEPS);
        } else {
            mhz = tier.stepMhz(mhz, step);
        }
        stack.set(ModComponents.TUNING.get(), Frequency.of(mhz, fraction));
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
        if (level.getGameTime() % ServerConfig.value(
                ServerConfig.ANTENNA_EXTENSION_TICKS
        ) != 0) {

            return;
        }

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
        tooltip.accept(describe(stack));
    }
}
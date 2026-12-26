package me.barbieloth.silentwars.signal;

import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public class Signal {
    public static final double VOICE_RANGE = 30;
    public static final double RADIO_RANGE = 500;
    private static final double[] ANTENNA_POWER = {0.25, 0.6, 1.0};

    public static boolean inRange(ServerPlayer from, ServerPlayer to, double range) {
        return from.level() == to.level() && from.distanceToSqr(to) <= range * range;
    }

    public static double radioRange(int senderAntenna, int receiverAntenna) {
        return RADIO_RANGE * (power(senderAntenna) + power(receiverAntenna)) / 2;
    }

    private static double power(int antenna) {
        return ANTENNA_POWER[Math.clamp(antenna, 0, ANTENNA_POWER.length - 1)];
    }

    public static ItemStack heldRadio(ServerPlayer player) {
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem() instanceof TransceiverItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static int receiverAntenna(ServerPlayer player, int frequency) {
        int best = -1;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof TransceiverItem && TransceiverItem.getFrequency(stack) == frequency) {
                best = Math.max(best, TransceiverItem.getAntenna(stack));
            }
        }
        return best;
    }
}
package me.barbieloth.silentwars.signal;

import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public class Signal {
    public static final double VOICE_RANGE = 30;
    public static final double RADIO_RANGE = 500;

    public static boolean inRange(ServerPlayer from, ServerPlayer to, double range) {
        return from.level() == to.level() && from.distanceToSqr(to) <= range * range;
    }

    // 0 means the player is not holding a radio
    public static int heldFrequency(ServerPlayer player) {
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem() instanceof TransceiverItem) {
                return TransceiverItem.getFrequency(stack);
            }
        }
        return 0;
    }

    public static boolean isTunedTo(ServerPlayer player, int frequency) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof TransceiverItem && TransceiverItem.getFrequency(stack) == frequency) {
                return true;
            }
        }
        return false;
    }
}
package me.barbieloth.silentwars.chat;

import me.barbieloth.silentwars.items.TransceiverItem;
import me.barbieloth.silentwars.signal.Signal;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

import java.util.Set;

public class ChatHandler {
    private static final Set<String> BLOCKED = Set.of("msg", "tell", "w", "me", "teammsg", "tm");

    @SubscribeEvent
    public static void onChat(ServerChatEvent event) {
        event.setCanceled(true);

        ServerPlayer sender = event.getPlayer();
        String text = event.getRawText();
        String name = sender.getScoreboardName();

        ItemStack radio = Signal.heldRadio(sender);
        int frequency = radio.isEmpty() ? 0 : TransceiverItem.getFrequency(radio);
        int antenna = radio.isEmpty() ? 0 : TransceiverItem.getAntenna(radio);

        for (ServerPlayer listener : sender.level().getServer().getPlayerList().getPlayers()) {
            int receiver = frequency > 0 ? Signal.receiverAntenna(listener, frequency) : -1;

            if (receiver >= 0 && Signal.inRange(sender, listener, Signal.radioRange(antenna, receiver))) {
                listener.sendSystemMessage(Component
                        .translatable("chat.silentwars.transceiver", frequency, name, text)
                        .withStyle(ChatFormatting.GREEN));
            } else if (Signal.inRange(sender, listener, Signal.VOICE_RANGE)) {
                listener.sendSystemMessage(Component.translatable("chat.silentwars.local", name, text));
            }
        }

        sender.level().getServer().sendSystemMessage(
                Component.literal("[chat f=" + frequency + "] " + name + ": " + text));
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent event) {
        var context = event.getParseResults().getContext();
        CommandSourceStack source = context.getSource();
        if (context.getNodes().isEmpty()
                || !(source.getEntity() instanceof ServerPlayer)
                || source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return;
        }
        if (BLOCKED.contains(context.getNodes().get(0).getNode().getName())) {
            event.setCanceled(true);
            source.sendFailure(Component.translatable("message.silentwars.no_private"));
        }
    }
}
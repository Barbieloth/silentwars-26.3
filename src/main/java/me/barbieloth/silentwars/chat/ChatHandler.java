package me.barbieloth.silentwars.chat;

import me.barbieloth.silentwars.items.TransceiverItem;
import me.barbieloth.silentwars.service.RadioNetworkService;
import me.barbieloth.silentwars.signal.Callsigns;
import me.barbieloth.silentwars.signal.Frequency;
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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import me.barbieloth.silentwars.items.BroadcastMicrophoneItem;
import me.barbieloth.silentwars.service.BroadcastService;
import me.barbieloth.silentwars.config.ServerConfig;

public class ChatHandler {

    private static final Set<String> BLOCKED =
            Set.of("msg", "tell", "w", "me", "teammsg", "tm");

    private static final int SOS_FREQUENCY =
            Frequency.ofChannel(8);

    private static final Map<UUID, Long> LAST_SOS =
            new HashMap<>();

    @SubscribeEvent
    public static void onChat(ServerChatEvent event) {

        event.setCanceled(true);

        ServerPlayer sender = event.getPlayer();

        var server = sender.level().getServer();

        String text = event.getRawText();
        ItemStack microphone = sender.getMainHandItem();

        if (microphone.getItem()
                instanceof BroadcastMicrophoneItem) {

            BroadcastService.broadcast(
                    sender,
                    microphone,
                    text
            );

            return;
        }
        String name = sender.getScoreboardName();

        String callsign =
                Callsigns.get(server).of(sender.getUUID());

        Component onAir = callsign == null

                ? Component.translatable(
                "chat.silentwars.unknown"
        )

                : Component.literal(callsign);

        ItemStack held = Signal.heldRadio(sender);

        int frequency =
                held.getItem() instanceof TransceiverItem radio

                        ? radio.getFrequency(held)

                        : -1;

        double senderReach = Signal.reach(held);

        boolean sos = frequency == SOS_FREQUENCY;

        boolean onRadio = frequency >= 0;

        if (sos) {

            long now = System.currentTimeMillis();

            long left = LAST_SOS.getOrDefault(
                    sender.getUUID(),
                    0L

            ) + ServerConfig.value(
                    ServerConfig.SOS_COOLDOWN
            ) * 1000L - now;

            if (left > 0) {

                sender.sendSystemMessage(
                        Component.translatable(
                                "message.silentwars.sos_wait",
                                (left + 999) / 1000
                        )
                );

                onRadio = false;

            } else {

                LAST_SOS.put(
                        sender.getUUID(),
                        now
                );
            }
        }

        RadioNetworkService.Transmission transmission =
                RadioNetworkService.prepareTransmission(
                        sender,
                        onRadio ? frequency : -1,
                        senderReach
                );

        for (ServerPlayer listener
                : server.getPlayerList().getPlayers()) {

            double receiverReach = 0;

            if (onRadio) {

                receiverReach = sos

                        ? Signal.anyReach(listener)

                        : Signal.receiverReach(
                        listener,
                        frequency
                );
            }

            double directQuality = receiverReach > 0

                    ? Signal.quality(
                    sender,
                    listener,
                    (senderReach + receiverReach) / 2
            )

                    : 0;

            double relayQuality = receiverReach > 0

                    ? RadioNetworkService.relayQuality(
                    listener,
                    receiverReach,
                    transmission
            )

                    : 0;

            boolean relayed =
                    relayQuality > directQuality;

            double quality = Math.max(
                    directQuality,
                    relayQuality
            );

            if (quality > 0) {

                var line = Component.translatable(
                        "chat.silentwars.transceiver",
                        Frequency.format(frequency),
                        Signal.bars(quality),
                        onAir,
                        Signal.distort(text, quality)
                );

                if (relayed) {

                    line = Component.literal("[RPT] ")
                            .append(line);
                }

                listener.sendSystemMessage(
                        sos

                                ? Component.literal("[SOS] ")
                                .append(line)
                                .withStyle(ChatFormatting.RED)

                                : line.withStyle(ChatFormatting.GREEN)
                );
            }

            if (Signal.inRange(
                    sender,
                    listener,
                    Signal.voiceRange()
            ) && (quality == 0 || listener != sender)) {

                listener.sendSystemMessage(
                        Component.translatable(
                                "chat.silentwars.local",
                                name,
                                text
                        )
                );
            }
        }

        String channel = frequency >= 0

                ? Frequency.format(frequency)

                : "-";

        server.sendSystemMessage(
                Component.literal(
                        "[chat " + channel + "] "
                                + name
                                + " ("
                                + (callsign == null ? "-" : callsign)
                                + "): "
                                + text
                )
        );
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent event) {

        var context =
                event.getParseResults().getContext();

        CommandSourceStack source =
                context.getSource();

        if (context.getNodes().isEmpty()

                || !(source.getEntity() instanceof ServerPlayer)

                || source.permissions().hasPermission(
                Permissions.COMMANDS_GAMEMASTER
        )) {

            return;
        }

        if (BLOCKED.contains(
                context.getNodes().get(0).getNode().getName()
        )) {

            event.setCanceled(true);

            source.sendFailure(
                    Component.translatable(
                            "message.silentwars.no_private"
                    )
            );
        }
    }
}
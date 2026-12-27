package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.config.ServerConfig;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.items.RadioReceiverItem;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.signal.FmBand;
import me.barbieloth.silentwars.signal.Signal;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.antenna.AntennaType;
import me.barbieloth.silentwars.tower.controller.ControllerConfiguration;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

public final class BroadcastService {
    private static final Map<ServerPlayer, Long> LAST_BROADCAST =
            new WeakHashMap<>();

    private BroadcastService() {
    }

    public static AntennaConfiguration getBroadcastPort(
            TowerPlatformBlockEntity platform,
            int slot
    ) {

        if (slot < 0 || slot >= platform.getAntennaSlots()) {

            return null;
        }

        AntennaConfiguration configuration =
                ControllerConfiguration.resolve(
                        platform.getController(),
                        platform.getAntenna(slot),
                        slot
                );

        if (configuration == null

                || !configuration.enabled()

                || !configuration.antennaType()
                .equals(AntennaType.BROADCAST.name())

                || !FmBand.isValidFrequency(
                configuration.frequencyHz()
        )) {

            return null;
        }

        return configuration;
    }

    private static boolean hasOperationalController(
            TowerPlatformBlockEntity platform
    ) {

        if (!(platform.getController().getItem()
                instanceof ControllerItem controller)) {

            return false;
        }

        int active = 0;

        for (int i = 0;
             i < platform.getAntennaSlots();
             i++) {

            AntennaConfiguration configuration =
                    ControllerConfiguration.resolve(
                            platform.getController(),
                            platform.getAntenna(i),
                            i
                    );

            if (configuration != null
                    && configuration.enabled()) {

                active++;
            }
        }

        return active <= controller.getTier()
                .getMaxAntennas();
    }

    public static boolean hasReceiver(
            ServerPlayer player,
            long frequencyHz
    ) {

        if (RadioReceiverItem.tunedTo(
                player.getMainHandItem(),
                frequencyHz
        ) || RadioReceiverItem.tunedTo(
                player.getOffhandItem(),
                frequencyHz
        )) {

            return true;
        }

        var inventory = player.getInventory();

        for (int i = 0;
             i < inventory.getContainerSize();
             i++) {

            if (RadioReceiverItem.tunedTo(
                    inventory.getItem(i),
                    frequencyHz
            )) {

                return true;
            }
        }

        return false;
    }

    public static void broadcast(
            ServerPlayer sender,
            ItemStack microphone,
            String text
    ) {

        GlobalPos location = microphone.get(
                ModComponents.BROADCAST_TOWER.get()
        );

        int slot = microphone.getOrDefault(
                ModComponents.BROADCAST_PORT.get(),
                -1
        );

        if (location == null || slot < 0) {

            fail(
                    sender,
                    "message.silentwars.microphone_unbound"
            );

            return;
        }

        ServerLevel level = sender.level();

        if (!level.dimension()
                .equals(location.dimension())) {

            fail(
                    sender,
                    "message.silentwars.broadcast_out_of_range"
            );

            return;
        }

        BlockPos pos = location.pos();

        Vec3 origin = Vec3.atCenterOf(pos);

        if (origin.distanceTo(sender.position())
                > ServerConfig.value(
                ServerConfig.MICROPHONE_RANGE
        )) {

            fail(
                    sender,
                    "message.silentwars.broadcast_out_of_range"
            );

            return;
        }

        if (!level.hasChunkAt(pos)

                || !(level.getBlockEntity(pos)
                instanceof TowerPlatformBlockEntity platform)) {

            fail(
                    sender,
                    "message.silentwars.broadcast_unavailable"
            );

            return;
        }

        int height = TowerService.getMastHeight(
                level,
                pos
        );

        if (!TowerService.hasFoundation(
                level,
                pos,
                height
        ) || !hasOperationalController(platform)) {

            fail(
                    sender,
                    "message.silentwars.broadcast_unavailable"
            );

            return;
        }

        AntennaConfiguration configuration =
                getBroadcastPort(platform, slot);

        if (configuration == null) {

            fail(
                    sender,
                    "message.silentwars.broadcast_unavailable"
            );

            return;
        }

        long now = System.nanoTime();

        Long previous = LAST_BROADCAST.get(sender);

        if (previous != null

                && now - previous < ServerConfig.value(
                ServerConfig.BROADCAST_COOLDOWN
        ) * 1_000_000L) {

            return;
        }

        LAST_BROADCAST.put(sender, now);

        TowerData tower = new TowerData(
                location,
                height
        );

        double range =
                SignalPropagationService.antennaRange(
                        tower,
                        configuration
                );

        long frequencyHz =
                configuration.frequencyHz();

        String frequency =
                FmBand.formatHz(frequencyHz);

        String station =
                microphone.getHoverName().getString();

        int receivers = 0;

        for (ServerPlayer listener
                : level.getServer()
                .getPlayerList().getPlayers()) {

            if (listener.level() != level) {
                continue;
            }

            if (!hasReceiver(
                    listener,
                    frequencyHz
            )) {

                continue;
            }

            double quality =
                    RadioEnvironmentService.quality(
                            level,
                            origin.add(0, 0.65, 0),
                            new Vec3(
                                    listener.getX(),
                                    listener.getEyeY(),
                                    listener.getZ()
                            ),
                            range
                    );

            if (quality <= 0) {
                continue;
            }

            listener.sendSystemMessage(
                    Component.translatable(
                            "chat.silentwars.broadcast",
                            frequency,
                            Signal.bars(quality),
                            station,
                            Signal.distort(text, quality)
                    ).withStyle(ChatFormatting.AQUA)
            );

            receivers++;
        }

        sender.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.broadcast_sent",
                        receivers
                )
        );

        level.getServer().sendSystemMessage(
                Component.literal(
                        "[FM " + frequency + "] "
                                + station
                                + " (" + sender.getScoreboardName() + "): "
                                + text
                )
        );
    }

    private static void fail(
            ServerPlayer player,
            String key
    ) {

        player.sendOverlayMessage(
                Component.translatable(key)
        );
    }
}
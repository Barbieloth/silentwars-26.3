package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.signal.Frequency;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.antenna.AntennaType;
import me.barbieloth.silentwars.tower.controller.ControllerConfiguration;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class RadioNetworkService {

    private RadioNetworkService() {
    }

    public record Repeater(
            BlockPos position,
            double range
    ) {

        public Vec3 center() {

            return Vec3.atCenterOf(position);
        }
    }

    public static List<Repeater> getRepeaters(
            ServerLevel level,
            int frequency
    ) {

        if (frequency < 0) {
            return List.of();
        }

        long frequencyHz =
                Frequency.toHz(frequency);

        List<Repeater> repeaters =
                new ArrayList<>();

        for (TowerData tower
                : TowerService.getTowers(level)) {

            BlockPos pos = tower.location().pos();

            if (!level.hasChunkAt(pos)) {
                continue;
            }

            if (!(level.getBlockEntity(pos)
                    instanceof TowerPlatformBlockEntity platform)) {

                continue;
            }

            if (!TowerService.hasFoundation(
                    level,
                    pos,
                    tower.mastHeight()
            )) {

                continue;
            }

            ItemStack controller =
                    platform.getController();

            if (!(controller.getItem()
                    instanceof ControllerItem controllerItem)) {

                continue;
            }

            int activePorts = countActivePorts(platform);

            if (activePorts > controllerItem.getTier()
                    .getMaxAntennas()) {

                continue;
            }

            for (int slot = 0;
                 slot < platform.getAntennaSlots();
                 slot++) {

                ItemStack stack =
                        platform.getAntenna(slot);

                if (!(stack.getItem()
                        instanceof AntennaItem antenna)) {

                    continue;
                }

                if (antenna.getType()
                        != AntennaType.OMNIDIRECTIONAL) {

                    continue;
                }

                AntennaConfiguration configuration =
                        ControllerConfiguration.resolve(
                                controller,
                                stack,
                                slot
                        );

                if (configuration == null
                        || !configuration.enabled()
                        || configuration.frequencyHz()
                        != frequencyHz) {

                    continue;
                }

                double range =
                        SignalPropagationService.antennaRange(
                                tower,
                                configuration
                        );

                repeaters.add(
                        new Repeater(
                                pos.immutable(),
                                range
                        )
                );
            }
        }

        return List.copyOf(repeaters);
    }

    private static int countActivePorts(
            TowerPlatformBlockEntity platform
    ) {

        int count = 0;

        for (int slot = 0;
             slot < platform.getAntennaSlots();
             slot++) {

            AntennaConfiguration configuration =
                    ControllerConfiguration.resolve(
                            platform.getController(),
                            platform.getAntenna(slot),
                            slot
                    );

            if (configuration != null
                    && configuration.enabled()) {

                count++;
            }
        }

        return count;
    }

    public static double relayQuality(
            ServerPlayer sender,
            ServerPlayer receiver,
            double senderReach,
            double receiverReach,
            List<Repeater> repeaters
    ) {

        if (sender.level() != receiver.level()
                || senderReach <= 0
                || receiverReach <= 0) {

            return 0;
        }

        Vec3 senderPosition =
                new Vec3(
                        sender.getX(),
                        sender.getEyeY(),
                        sender.getZ()
                );

        Vec3 receiverPosition =
                new Vec3(
                        receiver.getX(),
                        receiver.getEyeY(),
                        receiver.getZ()
                );

        double best = 0;

        for (Repeater repeater : repeaters) {

            double upload =
                    SignalPropagationService.linkQuality(
                            senderPosition,
                            repeater.center(),
                            senderReach,
                            repeater.range()
                    );

            if (upload <= 0) {
                continue;
            }

            double download =
                    SignalPropagationService.linkQuality(
                            repeater.center(),
                            receiverPosition,
                            repeater.range(),
                            receiverReach
                    );

            double quality =
                    Math.min(upload, download);

            best = Math.max(best, quality);

            if (best >= 1.0) {
                return 1.0;
            }
        }

        return best;
    }
}
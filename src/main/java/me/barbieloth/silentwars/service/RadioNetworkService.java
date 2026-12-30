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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public final class RadioNetworkService {

    private RadioNetworkService() {
    }

    private record Node(
            BlockPos position,
            double accessRange,
            List<RadioRelayService.Dish> dishes
    ) {

        public Vec3 center() {

            return Vec3.atCenterOf(position)
                    .add(0, 0.65, 0);
        }

        public Vec3 relayCenter() {

            return Vec3.atCenterOf(position)
                    .add(0, 0.65, 0);
        }
    }

    private record Visit(
            int index,
            double quality
    ) {
    }

    public record Downlink(
            Vec3 position,
            double range,
            double quality
    ) {
    }

    public record Transmission(
            ServerLevel level,
            List<Downlink> downlinks
    ) {

        public Transmission {

            downlinks = List.copyOf(downlinks);
        }
    }

    private static List<Node> collectNodes(
            ServerLevel level,
            long frequencyHz
    ) {

        List<Node> nodes = new ArrayList<>();

        for (TowerData tower
                : TowerService.getTowers(level)) {

            if (!tower.operational()) {
                continue;
            }

            double accessRange = 0;

            List<RadioRelayService.Dish> dishes =
                    new ArrayList<>();

            for (AntennaConfiguration configuration
                    : tower.ports()) {

                if (!configuration.enabled()) {
                    continue;
                }

                AntennaType type = AntennaType.valueOf(
                        configuration.antennaType()
                );

                double range =
                        SignalPropagationService.antennaRange(
                                tower,
                                configuration
                        );

                if (type == AntennaType.OMNIDIRECTIONAL
                        && configuration.frequencyHz()
                        == frequencyHz) {

                    accessRange = Math.max(
                            accessRange,
                            range
                    );
                }

                if (type == AntennaType.RADIO_RELAY) {

                    dishes.add(
                            new RadioRelayService.Dish(
                                    configuration.frequencyHz(),
                                    configuration.azimuth(),
                                    range
                            )
                    );
                }
            }

            if (accessRange > 0 || !dishes.isEmpty()) {

                nodes.add(
                        new Node(
                                tower.location().pos(),
                                accessRange,
                                List.copyOf(dishes)
                        )
                );
            }
        }

        return List.copyOf(nodes);
    }

    public static Transmission prepareTransmission(
            ServerPlayer sender,
            int frequency,
            double senderReach
    ) {

        ServerLevel level = sender.level();

        if (frequency < 0 || senderReach <= 0) {

            return new Transmission(
                    level,
                    List.of()
            );
        }

        List<Node> nodes = collectNodes(
                level,
                Frequency.toHz(frequency)
        );

        Vec3 senderPosition = new Vec3(
                sender.getX(),
                sender.getEyeY(),
                sender.getZ()
        );

        double[] best = new double[nodes.size()];

        boolean[] settled = new boolean[nodes.size()];

        PriorityQueue<Visit> queue =
                new PriorityQueue<>(
                        Comparator.comparingDouble(
                                Visit::quality
                        ).reversed()
                );

        for (int i = 0; i < nodes.size(); i++) {

            Node node = nodes.get(i);

            if (node.accessRange() <= 0) {
                continue;
            }

            double quality =
                    SignalPropagationService.linkQuality(
                            level,
                            senderPosition,
                            node.center(),
                            senderReach,
                            node.accessRange()
                    );

            if (quality <= 0) {
                continue;
            }

            best[i] = quality;

            queue.add(
                    new Visit(i, quality)
            );
        }

        while (!queue.isEmpty()) {

            Visit visit = queue.poll();

            int index = visit.index();

            if (settled[index]
                    || visit.quality() < best[index]) {

                continue;
            }

            settled[index] = true;

            Node current = nodes.get(index);

            if (current.dishes().isEmpty()) {
                continue;
            }

            for (int i = 0; i < nodes.size(); i++) {

                if (i == index
                        || settled[i]
                        || best[i] >= visit.quality()) {

                    continue;
                }

                Node target = nodes.get(i);

                if (target.dishes().isEmpty()) {
                    continue;
                }

                double connection =
                        RadioRelayService.connectionQuality(
                                level,
                                current.position(),
                                target.position(),
                                current.dishes(),
                                target.dishes()
                        );

                if (connection <= 0) {
                    continue;
                }

                double quality = Math.min(
                        visit.quality(),
                        connection
                );

                if (quality <= best[i]) {
                    continue;
                }

                best[i] = quality;

                queue.add(
                        new Visit(i, quality)
                );
            }
        }

        List<Downlink> downlinks =
                new ArrayList<>();

        for (int i = 0; i < nodes.size(); i++) {

            Node node = nodes.get(i);

            if (best[i] <= 0
                    || node.accessRange() <= 0) {

                continue;
            }

            downlinks.add(
                    new Downlink(
                            node.center(),
                            node.accessRange(),
                            best[i]
                    )
            );
        }

        return new Transmission(
                level,
                downlinks
        );
    }

    public static double relayQuality(
            LivingEntity receiver,
            double receiverReach,
            Transmission transmission
    ) {

        if (receiver.level() != transmission.level()
                || receiverReach <= 0) {

            return 0;
        }

        Vec3 receiverPosition =
                new Vec3(
                        receiver.getX(),
                        receiver.getEyeY(),
                        receiver.getZ()
                );

        double best = 0;

        for (Downlink downlink : transmission.downlinks()) {

            double download =
                    SignalPropagationService.linkQuality(
                            transmission.level(),
                            downlink.position(),
                            receiverPosition,
                            downlink.range(),
                            receiverReach
                    );

            double quality = Math.min(
                    downlink.quality(),
                    download
            );

            best = Math.max(best, quality);

            if (best >= 1.0) {
                return 1.0;
            }
        }

        return best;
    }
}

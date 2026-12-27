package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.signal.Signal;
import me.barbieloth.silentwars.tower.antenna.AntennaType;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class RadioRelayService {

    private RadioRelayService() {
    }

    public record Dish(
            long frequencyHz,
            int azimuth,
            double range
    ) {
    }

    public static double connectionQuality(
            ServerLevel level,
            Vec3 from,
            Vec3 to,
            List<Dish> transmitters,
            List<Dish> receivers
    ) {

        if (transmitters.isEmpty()
                || receivers.isEmpty()) {

            return 0;
        }

        double distance = from.distanceTo(to);

        double best = 0;

        for (Dish transmitter : transmitters) {

            if (distance >= transmitter.range()) {
                continue;
            }

            if (!SignalPropagationService.insideBeam(
                    from,
                    to,
                    AntennaType.RADIO_RELAY,
                    transmitter.azimuth()
            )) {

                continue;
            }

            for (Dish receiver : receivers) {

                if (transmitter.frequencyHz()
                        != receiver.frequencyHz()) {

                    continue;
                }

                if (distance >= receiver.range()) {
                    continue;
                }

                if (!SignalPropagationService.insideBeam(
                        to,
                        from,
                        AntennaType.RADIO_RELAY,
                        receiver.azimuth()
                )) {

                    continue;
                }

                double effectiveRange =
                        Math.min(
                                transmitter.range(),
                                receiver.range()
                        );

                double quality = Signal.quality(
                        distance,
                        effectiveRange
                );

                best = Math.max(best, quality);
            }
        }

        if (best <= 0) {
            return 0;
        }

        if (!hasLineOfSight(level, from, to)) {
            return 0;
        }

        return best;
    }

    public static boolean hasLineOfSight(
            ServerLevel level,
            Vec3 from,
            Vec3 to
    ) {

        return BlockGetter.<Boolean, ServerLevel>traverseBlocks(
                from,
                to,
                level,

                (world, pos) -> {

                    if (!world.hasChunkAt(pos)) {
                        return false;
                    }

                    var state = world.getBlockState(pos);

                    if (state.isAir()) {
                        return null;
                    }

                    var shape =
                            state.getCollisionShape(
                                    world,
                                    pos
                            );

                    if (shape.clip(from, to, pos) != null) {

                        return false;
                    }

                    return null;
                },

                world -> true
        );
    }
}
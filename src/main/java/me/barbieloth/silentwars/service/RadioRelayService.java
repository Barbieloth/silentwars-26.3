package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.signal.Signal;
import me.barbieloth.silentwars.tower.antenna.AntennaType;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import me.barbieloth.silentwars.config.ServerConfig;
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
            BlockPos first,
            BlockPos second,
            List<Dish> transmitters,
            List<Dish> receivers
    ) {

        if (transmitters.isEmpty()
                || receivers.isEmpty()) {

            return 0;
        }

        Vec3 from = RelayPathService.center(first);
        Vec3 to = RelayPathService.center(second);

        double distance = from.distanceTo(to);

        double weather =
                RadioEnvironmentService.weatherFactor(
                        level,
                        true
                );

        double best = 0;

        for (Dish transmitter : transmitters) {

            if (distance >= transmitter.range() * weather) {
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

                if (distance >= receiver.range() * weather) {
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

                double effectiveRange = Math.min(
                        transmitter.range(),
                        receiver.range()
                ) * weather;

                double quality = Signal.quality(
                        distance,
                        effectiveRange
                ) * weather;

                best = Math.max(
                        best,
                        quality
                );
            }
        }

        if (best < ServerConfig.value(
                ServerConfig.MIN_SIGNAL_QUALITY
        )) {

            return 0;
        }

        if (!RelayPathService.hasLineOfSight(
                level,
                first,
                second
        )) {

            return 0;
        }

        return best;
    }
}
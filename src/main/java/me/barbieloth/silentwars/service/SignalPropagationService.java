package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.signal.Signal;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.antenna.AntennaType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import me.barbieloth.silentwars.config.ServerConfig;

public final class SignalPropagationService {
    private SignalPropagationService() {
    }

    public static double antennaRange(
            TowerData tower,
            AntennaConfiguration configuration
    ) {

        double power =
                configuration.power() / 100.0;

        double multiplier =
                configuration.antennaType()
                        .equals(AntennaType.RADIO_RELAY.name())

                        ? ServerConfig.value(
                        ServerConfig.RADIO_RELAY_MULTIPLIER
                )

                        : 1.0;

        return tower.range()
                * Math.sqrt(power)
                * multiplier;
    }

    public static double azimuth(
            Vec3 origin,
            Vec3 target
    ) {

        double dx = target.x - origin.x;
        double dz = target.z - origin.z;

        double angle = Math.toDegrees(
                Math.atan2(dx, -dz)
        );

        return (angle + 360.0) % 360.0;
    }

    public static boolean insideBeam(
            Vec3 origin,
            Vec3 target,
            AntennaType type,
            int antennaAzimuth
    ) {

        if (!type.isDirectional()) {
            return true;
        }

        double dx = target.x - origin.x;
        double dz = target.z - origin.z;

        if (dx * dx + dz * dz < 0.0001) {
            return true;
        }

        double targetAzimuth =
                azimuth(origin, target);

        double difference = Math.abs(
                targetAzimuth - antennaAzimuth
        );

        difference = Math.min(
                difference,
                360.0 - difference
        );

        return difference <= type.getBeamWidth() / 2.0;
    }

    public static double linkQuality(
            Vec3 origin,
            Vec3 target,
            double transmitterRange,
            double receiverRange
    ) {

        if (transmitterRange <= 0
                || receiverRange <= 0) {

            return 0;
        }

        double distance =
                origin.distanceTo(target);

        double effectiveRange =
                (transmitterRange + receiverRange) / 2.0;

        return Signal.quality(
                distance,
                effectiveRange
        );
    }
    public static double linkQuality(
            ServerLevel level,
            Vec3 origin,
            Vec3 target,
            double transmitterRange,
            double receiverRange
    ) {

        if (transmitterRange <= 0
                || receiverRange <= 0) {

            return 0;
        }

        double effectiveRange =
                (transmitterRange + receiverRange) / 2.0;

        return RadioEnvironmentService.quality(
                level,
                origin,
                target,
                effectiveRange
        );
    }
}
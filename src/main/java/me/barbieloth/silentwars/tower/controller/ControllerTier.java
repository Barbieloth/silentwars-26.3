package me.barbieloth.silentwars.tower.controller;

import me.barbieloth.silentwars.tower.antenna.AntennaType;

import java.util.Set;

public enum ControllerTier {

    BASIC(
            2,
            AntennaType.OMNIDIRECTIONAL,
            AntennaType.RADIO_RELAY
    ),

    PROFESSIONAL(
            4,
            AntennaType.OMNIDIRECTIONAL,
            AntennaType.RADIO_RELAY,
            AntennaType.SECTOR,
            AntennaType.BROADCAST
    ),

    ADVANCED(
            8,
            AntennaType.values()
    );

    private final int maxAntennas;

    private final Set<AntennaType> supportedTypes;

    ControllerTier(
            int maxAntennas,
            AntennaType... supportedTypes
    ) {
        this.maxAntennas = maxAntennas;
        this.supportedTypes = Set.of(supportedTypes);
    }

    public int getMaxAntennas() {
        return maxAntennas;
    }

    public boolean supports(AntennaType type) {
        return supportedTypes.contains(type);
    }
}
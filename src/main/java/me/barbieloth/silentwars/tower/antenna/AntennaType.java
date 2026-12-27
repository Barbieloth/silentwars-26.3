package me.barbieloth.silentwars.tower.antenna;

public enum AntennaType {

    SECTOR(120),
    RADIO_RELAY(16),
    MASSIVE_MIMO(120),
    OMNIDIRECTIONAL(360),
    BROADCAST(360),
    SATELLITE(12);

    private final int beamWidth;

    AntennaType(int beamWidth) {
        this.beamWidth = beamWidth;
    }

    public int getBeamWidth() {
        return beamWidth;
    }

    public boolean isDirectional() {
        return beamWidth < 360;
    }
}
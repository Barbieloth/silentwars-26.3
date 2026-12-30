package me.barbieloth.silentwars.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class ServerConfig {

    private static final ModConfigSpec.Builder BUILDER =
            new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue
            LOCAL_CHAT_RANGE = decimal(
            "chat", "localChatRange", 30, 1, 1000
    );

    public static final ModConfigSpec.IntValue
            SOS_COOLDOWN = integer(
            "chat", "sosCooldownSeconds", 30, 0, 3600
    );

    public static final ModConfigSpec.DoubleValue
            SIMPLE_RADIO_RANGE = decimal(
            "radio", "simpleRange", 200, 1, 5000
    );

    public static final ModConfigSpec.DoubleValue
            PRO_RADIO_RANGE = decimal(
            "radio", "professionalRange", 600, 1, 5000
    );

    public static final ModConfigSpec.DoubleValue
            MILITARY_RADIO_RANGE = decimal(
            "radio", "militaryRange", 1200, 1, 5000
    );

    public static final ModConfigSpec.DoubleValue
            ANTENNA_RETRACTED = decimal(
            "radio", "antennaRetracted", 0.25, 0.01, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            ANTENNA_HALF = decimal(
            "radio", "antennaHalfExtended", 0.6, 0.01, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            ANTENNA_FULL = decimal(
            "radio", "antennaFullyExtended", 1.0, 0.01, 1.0
    );

    public static final ModConfigSpec.IntValue
            ANTENNA_EXTENSION_TICKS = integer(
            "radio", "antennaExtensionTicks", 3, 1, 100
    );

    public static final ModConfigSpec.DoubleValue
            CLEAR_SIGNAL_PART = decimal(
            "radio", "clearSignalPart", 0.6, 0.0, 0.95
    );

    public static final ModConfigSpec.DoubleValue
            TOWER_BASE_RANGE = decimal(
            "tower", "baseRange", 400, 1, 2000
    );

    public static final ModConfigSpec.DoubleValue
            TOWER_RANGE_PER_BLOCK = decimal(
            "tower", "rangePerBlock", 50, 0, 100
    );

    public static final ModConfigSpec.DoubleValue
            RADIO_RELAY_MULTIPLIER = decimal(
            "tower", "radioRelayMultiplier", 2.0, 0.1, 4.0
    );

    public static final ModConfigSpec.IntValue
            TOWER_UPDATE_TICKS = integer(
            "tower", "updateTicks", 100, 20, 1200
    );

    public static final ModConfigSpec.BooleanValue
            OBSTACLES_ENABLED = bool(
            "environment", "obstaclesEnabled", true
    );

    public static final ModConfigSpec.DoubleValue
            MIN_SIGNAL_QUALITY = decimal(
            "environment", "minimumSignalQuality", 0.05, 0.001, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            LEAVES_FACTOR = decimal(
            "environment", "leavesFactor", 0.97, 0.0, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            WOOD_FACTOR = decimal(
            "environment", "woodFactor", 0.92, 0.0, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            SOLID_FACTOR = decimal(
            "environment", "solidFactor", 0.86, 0.0, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            FLUID_FACTOR = decimal(
            "environment", "fluidFactor", 0.80, 0.0, 1.0
    );

    public static final ModConfigSpec.BooleanValue
            WEATHER_ENABLED = bool(
            "weather", "enabled", true
    );

    public static final ModConfigSpec.DoubleValue
            RADIO_RAIN_FACTOR = decimal(
            "weather", "radioRainFactor", 0.98, 0.01, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            RADIO_THUNDER_FACTOR = decimal(
            "weather", "radioThunderFactor", 0.82, 0.01, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            RELAY_RAIN_FACTOR = decimal(
            "weather", "relayRainFactor", 0.90, 0.01, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            RELAY_THUNDER_FACTOR = decimal(
            "weather", "relayThunderFactor", 0.65, 0.01, 1.0
    );

    public static final ModConfigSpec.DoubleValue
            MICROPHONE_RANGE = decimal(
            "broadcast", "microphoneRange", 48, 1, 256
    );

    public static final ModConfigSpec.IntValue
            BROADCAST_COOLDOWN = integer(
            "broadcast", "cooldownMillis", 1000, 0, 60000
    );

    public static final ModConfigSpec.IntValue
            MAP_REQUEST_COOLDOWN = integer(
            "map", "requestCooldownMillis", 1000, 100, 60000
    );

    public static final ModConfigSpec.IntValue
            MOMO_DAMAGE_WEAR_PER_HEALTH_POINT = integer(
            "momo", "damageWearPerHealthPoint", 450, 0, Integer.MAX_VALUE
    );

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ServerConfig() {
    }

    private static ModConfigSpec.DoubleValue decimal(
            String section,
            String name,
            double value,
            double min,
            double max
    ) {

        return BUILDER.defineInRange(
                List.of(section, name),
                value,
                min,
                max
        );
    }

    private static ModConfigSpec.IntValue integer(
            String section,
            String name,
            int value,
            int min,
            int max
    ) {

        return BUILDER.defineInRange(
                List.of(section, name),
                value,
                min,
                max
        );
    }

    private static ModConfigSpec.BooleanValue bool(
            String section,
            String name,
            boolean value
    ) {

        return BUILDER.define(
                List.of(section, name),
                value
        );
    }

    public static <T> T value(
            ModConfigSpec.ConfigValue<T> config
    ) {

        return SPEC.isLoaded()
                ? config.get()
                : config.getDefault();
    }
}
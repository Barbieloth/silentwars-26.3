package me.barbieloth.silentwars.tower.antenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.tower.TowerMountGeometry;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.math.BigDecimal;

public record AntennaConfiguration(
        int slot,
        String antennaType,
        int azimuth,
        long frequencyHz,
        int power,
        boolean enabled
) {

    public static final long MIN_FREQUENCY = 1_000_000L;
    public static final long MAX_FREQUENCY = 100_000_000_000L;

    public static final Codec<AntennaConfiguration> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.intRange(0, 7)
                                    .fieldOf("slot")
                                    .forGetter(AntennaConfiguration::slot),

                            Codec.STRING
                                    .fieldOf("antenna_type")
                                    .forGetter(AntennaConfiguration::antennaType),

                            Codec.intRange(0, 359)
                                    .fieldOf("azimuth")
                                    .forGetter(AntennaConfiguration::azimuth),

                            Codec.LONG
                                    .fieldOf("frequency_hz")
                                    .forGetter(AntennaConfiguration::frequencyHz),

                            Codec.intRange(1, 100)
                                    .fieldOf("power")
                                    .forGetter(AntennaConfiguration::power),

                            Codec.BOOL
                                    .fieldOf("enabled")
                                    .forGetter(AntennaConfiguration::enabled)

                    ).apply(instance, AntennaConfiguration::new)
            );

    public static final StreamCodec<ByteBuf, AntennaConfiguration> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    AntennaConfiguration::slot,

                    ByteBufCodecs.stringUtf8(32),
                    AntennaConfiguration::antennaType,

                    ByteBufCodecs.VAR_INT,
                    AntennaConfiguration::azimuth,

                    ByteBufCodecs.VAR_LONG,
                    AntennaConfiguration::frequencyHz,

                    ByteBufCodecs.VAR_INT,
                    AntennaConfiguration::power,

                    ByteBufCodecs.BOOL,
                    AntennaConfiguration::enabled,

                    AntennaConfiguration::new
            );

    public AntennaConfiguration {

        if (slot < 0 || slot > 7
                || azimuth < 0 || azimuth > 359
                || frequencyHz < MIN_FREQUENCY
                || frequencyHz > MAX_FREQUENCY
                || power < 1 || power > 100) {

            throw new IllegalArgumentException(
                    "Invalid antenna configuration"
            );
        }

        AntennaType.valueOf(antennaType);
    }

    public static AntennaConfiguration defaults(
            int slot,
            int capacity,
            AntennaType type
    ) {

        long frequency = switch (type) {
            case OMNIDIRECTIONAL -> 446_006_250L;
            case RADIO_RELAY -> 5_800_000_000L;
            case SECTOR, MASSIVE_MIMO -> 3_500_000_000L;
            case BROADCAST -> 100_000_000L;
            case SATELLITE -> 12_000_000_000L;
        };

        int azimuth = TowerMountGeometry
                .getMount(capacity, slot)
                .azimuth();

        return new AntennaConfiguration(
                slot,
                type.name(),
                azimuth,
                frequency,
                100,
                false
        );
    }

    public String formatFrequency() {

        return BigDecimal.valueOf(frequencyHz, 6)
                .stripTrailingZeros()
                .toPlainString();
    }
}
package me.barbieloth.silentwars.tower;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;

import net.minecraft.core.GlobalPos;

import java.util.List;

public record TowerData(
        GlobalPos location,
        int mastHeight,
        boolean operational,
        List<AntennaConfiguration> ports
) {

    public static final int MAX_HEIGHT = 32;

    public static final double BASE_RANGE = 400;

    public static final double RANGE_PER_BLOCK = 50;

    public static final Codec<TowerData> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            GlobalPos.CODEC
                                    .fieldOf("location")
                                    .forGetter(TowerData::location),

                            Codec.intRange(0, MAX_HEIGHT)
                                    .fieldOf("mast_height")
                                    .forGetter(TowerData::mastHeight),

                            Codec.BOOL
                                    .optionalFieldOf(
                                            "operational",
                                            false
                                    )
                                    .forGetter(TowerData::operational),

                            AntennaConfiguration.CODEC.listOf()
                                    .optionalFieldOf(
                                            "ports",
                                            List.of()
                                    )
                                    .forGetter(TowerData::ports)

                    ).apply(instance, TowerData::new)
            );

    public TowerData {
        ports = List.copyOf(ports);
    }

    public TowerData(
            GlobalPos location,
            int mastHeight
    ) {

        this(
                location,
                mastHeight,
                false,
                List.of()
        );
    }

    public double range() {

        return BASE_RANGE
                + mastHeight * RANGE_PER_BLOCK;
    }
}
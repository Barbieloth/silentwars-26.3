package me.barbieloth.silentwars.tower;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;

import net.minecraft.core.GlobalPos;
import me.barbieloth.silentwars.config.ServerConfig;
import java.util.List;

public record TowerData(
        GlobalPos location,
        int mastHeight,
        boolean operational,
        List<AntennaConfiguration> ports
) {

    public static final int MAX_HEIGHT = 32;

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

        return rangeForHeight(mastHeight);
    }

    public static double rangeForHeight(int height) {

        return ServerConfig.value(
                ServerConfig.TOWER_BASE_RANGE
        ) + height * ServerConfig.value(
                ServerConfig.TOWER_RANGE_PER_BLOCK
        );
    }
}
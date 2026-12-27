package me.barbieloth.silentwars.tower;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

public record TowerData(
        GlobalPos location,
        int mastHeight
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
                                    .forGetter(TowerData::mastHeight)

                    ).apply(instance, TowerData::new)
            );

    public double range() {
        return BASE_RANGE + mastHeight * RANGE_PER_BLOCK;
    }
}
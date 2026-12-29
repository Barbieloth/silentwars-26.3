package me.barbieloth.silentwars.momo.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

public record MomoHomeSettings(
        Optional<GlobalPos> location,
        int radius
) {

    public static final int MIN_RADIUS = 4;
    public static final int MAX_RADIUS = 24;
    public static final int DEFAULT_RADIUS = 8;
    public static final int RADIUS_STEP = 4;

    public static final MomoHomeSettings DEFAULT =
            new MomoHomeSettings(
                    Optional.empty(),
                    DEFAULT_RADIUS
            );

    public MomoHomeSettings {

        radius = Math.max(
                MIN_RADIUS,
                Math.min(MAX_RADIUS, radius)
        );
    }

    public static final Codec<MomoHomeSettings> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            GlobalPos.CODEC
                                    .optionalFieldOf("location")
                                    .forGetter(MomoHomeSettings::location),

                            Codec.intRange(
                                            MIN_RADIUS,
                                            MAX_RADIUS
                                    )
                                    .optionalFieldOf(
                                            "radius",
                                            DEFAULT_RADIUS
                                    )
                                    .forGetter(MomoHomeSettings::radius)

                    ).apply(instance, MomoHomeSettings::new)
            );

    public static final StreamCodec<ByteBuf, MomoHomeSettings> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.optional(
                            GlobalPos.STREAM_CODEC
                    ),
                    MomoHomeSettings::location,

                    ByteBufCodecs.VAR_INT,
                    MomoHomeSettings::radius,

                    MomoHomeSettings::new
            );

    public MomoHomeSettings withLocation(
            GlobalPos position
    ) {

        return new MomoHomeSettings(
                Optional.of(position),
                radius
        );
    }

    public MomoHomeSettings withoutLocation() {

        return new MomoHomeSettings(
                Optional.empty(),
                radius
        );
    }

    public MomoHomeSettings withRadius(int radius) {

        return new MomoHomeSettings(
                location,
                radius
        );
    }
}
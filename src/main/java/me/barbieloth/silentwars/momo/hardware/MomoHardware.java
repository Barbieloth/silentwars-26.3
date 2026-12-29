package me.barbieloth.silentwars.momo.hardware;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record MomoHardware(
        int energy,
        int installedMask
) {

    public static final int CAPACITY = 10000;

    public static final int ALL_PARTS = 63;

    public static final MomoHardware DEFAULT =
            new MomoHardware(
                    CAPACITY,
                    ALL_PARTS
            );

    public MomoHardware {

        installedMask &= ALL_PARTS;

        energy = Math.max(
                0,
                Math.min(CAPACITY, energy)
        );

        if ((installedMask & 1) == 0) {

            energy = 0;
        }
    }

    public static final Codec<MomoHardware> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.INT
                                    .fieldOf("energy")
                                    .forGetter(MomoHardware::energy),

                            Codec.INT
                                    .fieldOf("installed")
                                    .forGetter(MomoHardware::installedMask)

                    ).apply(instance, MomoHardware::new)
            );

    public static final StreamCodec<ByteBuf, MomoHardware> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    MomoHardware::energy,

                    ByteBufCodecs.VAR_INT,
                    MomoHardware::installedMask,

                    MomoHardware::new
            );
}
package me.barbieloth.silentwars.momo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record MomoStoredData(
        MomoIdentity identity,
        String name,
        int outfit,
        float health
) {

    public static final Codec<MomoStoredData> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            MomoIdentity.CODEC
                                    .fieldOf("identity")
                                    .forGetter(MomoStoredData::identity),

                            Codec.STRING
                                    .fieldOf("name")
                                    .forGetter(MomoStoredData::name),

                            Codec.INT
                                    .fieldOf("outfit")
                                    .forGetter(MomoStoredData::outfit),

                            Codec.FLOAT
                                    .fieldOf("health")
                                    .forGetter(MomoStoredData::health)

                    ).apply(instance, MomoStoredData::new)
            );

    public static final StreamCodec<ByteBuf, MomoStoredData> STREAM_CODEC =
            StreamCodec.composite(
                    MomoIdentity.STREAM_CODEC,
                    MomoStoredData::identity,

                    ByteBufCodecs.stringUtf8(32767),
                    MomoStoredData::name,

                    ByteBufCodecs.VAR_INT,
                    MomoStoredData::outfit,

                    ByteBufCodecs.FLOAT,
                    MomoStoredData::health,

                    MomoStoredData::new
            );
}
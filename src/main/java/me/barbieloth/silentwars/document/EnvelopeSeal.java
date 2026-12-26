package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

public record EnvelopeSeal(
        UUID batchId,
        String name,
        int number,
        int x
) {

    public static final Codec<EnvelopeSeal> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            UUIDUtil.STRING_CODEC
                                    .fieldOf("batch_id")
                                    .forGetter(EnvelopeSeal::batchId),

                            Codec.STRING
                                    .fieldOf("name")
                                    .forGetter(EnvelopeSeal::name),

                            Codec.intRange(1, Integer.MAX_VALUE)
                                    .fieldOf("number")
                                    .forGetter(EnvelopeSeal::number),

                            Codec.intRange(
                                            EnvelopeSealGeometry.MIN_X,
                                            EnvelopeSealGeometry.MAX_X
                                    )
                                    .fieldOf("x")
                                    .forGetter(EnvelopeSeal::x)

                    ).apply(instance, EnvelopeSeal::new)
            );

    public static final StreamCodec<ByteBuf, EnvelopeSeal> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC,
                    EnvelopeSeal::batchId,

                    ByteBufCodecs.stringUtf8(
                            SealBatch.MAX_NAME_LENGTH
                    ),
                    EnvelopeSeal::name,

                    ByteBufCodecs.VAR_INT,
                    EnvelopeSeal::number,

                    ByteBufCodecs.VAR_INT,
                    EnvelopeSeal::x,

                    EnvelopeSeal::new
            );

    public EnvelopeSeal {

        if (batchId == null
                || !SealBatch.isValidName(name)
                || number <= 0
                || !EnvelopeSealGeometry.isValidX(x)) {

            throw new IllegalArgumentException("Invalid envelope seal");
        }
    }
}
package me.barbieloth.silentwars.momo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

public record MomoKeyData(
        UUID androidId,
        UUID keyId
) {

    public static final Codec<MomoKeyData> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            UUIDUtil.STRING_CODEC
                                    .fieldOf("android")
                                    .forGetter(MomoKeyData::androidId),

                            UUIDUtil.STRING_CODEC
                                    .fieldOf("key")
                                    .forGetter(MomoKeyData::keyId)

                    ).apply(instance, MomoKeyData::new)
            );

    public static final StreamCodec<ByteBuf, MomoKeyData> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC,
                    MomoKeyData::androidId,

                    UUIDUtil.STREAM_CODEC,
                    MomoKeyData::keyId,

                    MomoKeyData::new
            );
}
package me.barbieloth.silentwars.momo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

public record MomoIdentity(
        UUID ownerId,
        UUID androidId,
        UUID keyId
) {

    public static final Codec<MomoIdentity> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            UUIDUtil.STRING_CODEC
                                    .fieldOf("owner")
                                    .forGetter(MomoIdentity::ownerId),

                            UUIDUtil.STRING_CODEC
                                    .fieldOf("android")
                                    .forGetter(MomoIdentity::androidId),

                            UUIDUtil.STRING_CODEC
                                    .fieldOf("key")
                                    .forGetter(MomoIdentity::keyId)

                    ).apply(instance, MomoIdentity::new)

            );
    public static final StreamCodec<ByteBuf, MomoIdentity> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC,
                    MomoIdentity::ownerId,

                    UUIDUtil.STREAM_CODEC,
                    MomoIdentity::androidId,

                    UUIDUtil.STREAM_CODEC,
                    MomoIdentity::keyId,

                    MomoIdentity::new
            );

    public MomoIdentity transferTo(UUID newOwner) {
        return new MomoIdentity(
                newOwner,
                androidId,
                UUID.randomUUID()
        );
    }
    public static MomoIdentity create(UUID ownerId) {

        return new MomoIdentity(
                ownerId,
                UUID.randomUUID(),
                UUID.randomUUID()
        );
    }
}
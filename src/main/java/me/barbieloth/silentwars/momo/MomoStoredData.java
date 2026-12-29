package me.barbieloth.silentwars.momo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.barbieloth.silentwars.momo.behavior.MomoMode;
import me.barbieloth.silentwars.momo.behavior.MomoHomeSettings;
import me.barbieloth.silentwars.momo.hardware.MomoHardware;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record MomoStoredData(
        MomoIdentity identity,
        String name,
        int outfit,
        float health,
        int modeId,
        MomoHomeSettings homeSettings,
        MomoHardware hardware
) {

    public MomoStoredData(
            MomoIdentity identity,
            String name,
            int outfit,
            float health,
            int modeId,
            MomoHomeSettings homeSettings
    ) {

        this(
                identity,
                name,
                outfit,
                health,
                modeId,
                homeSettings,
                MomoHardware.DEFAULT
        );
    }

    public MomoStoredData(
            MomoIdentity identity,
            String name,
            int outfit,
            float health,
            int modeId
    ) {

        this(
                identity,
                name,
                outfit,
                health,
                modeId,
                MomoHomeSettings.DEFAULT
        );
    }

    public MomoStoredData(
            MomoIdentity identity,
            String name,
            int outfit,
            float health
    ) {

        this(
                identity,
                name,
                outfit,
                health,
                MomoMode.WANDER.id()
        );
    }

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
                                    .forGetter(MomoStoredData::health),

                            Codec.INT
                                    .optionalFieldOf(
                                            "mode",
                                            MomoMode.WANDER.id()
                                    )
                                    .forGetter(MomoStoredData::modeId),

                            MomoHomeSettings.CODEC
                                    .optionalFieldOf(
                                            "home_settings",
                                            MomoHomeSettings.DEFAULT
                                    )
                                    .forGetter(MomoStoredData::homeSettings),

                            MomoHardware.CODEC
                                    .optionalFieldOf(
                                            "hardware",
                                            MomoHardware.DEFAULT
                                    )
                                    .forGetter(MomoStoredData::hardware)

                    ).apply(instance, MomoStoredData::new)
            );

    public static final StreamCodec<ByteBuf, MomoStoredData> STREAM_CODEC =
            new StreamCodec<>() {

                @Override
                public void encode(
                        ByteBuf buffer,
                        MomoStoredData data
                ) {

                    MomoIdentity.STREAM_CODEC.encode(
                            buffer,
                            data.identity()
                    );

                    ByteBufCodecs.stringUtf8(32767).encode(
                            buffer,
                            data.name()
                    );

                    ByteBufCodecs.VAR_INT.encode(
                            buffer,
                            data.outfit()
                    );

                    ByteBufCodecs.FLOAT.encode(
                            buffer,
                            data.health()
                    );

                    ByteBufCodecs.VAR_INT.encode(
                            buffer,
                            data.modeId()
                    );

                    MomoHomeSettings.STREAM_CODEC.encode(
                            buffer,
                            data.homeSettings()
                    );

                    MomoHardware.STREAM_CODEC.encode(
                            buffer,
                            data.hardware()
                    );
                }

                @Override
                public MomoStoredData decode(ByteBuf buffer) {

                    return new MomoStoredData(
                            MomoIdentity.STREAM_CODEC.decode(buffer),
                            ByteBufCodecs.stringUtf8(32767).decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.FLOAT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            MomoHomeSettings.STREAM_CODEC.decode(buffer),
                            MomoHardware.STREAM_CODEC.decode(buffer)
                    );
                }
            };
}
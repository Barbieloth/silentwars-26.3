package me.barbieloth.silentwars.momo.hardware;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record MomoHardware(
        int energy,
        int installedMask,
        List<Integer> wear,
        List<MomoGeneration> generations
) {

    public static final int CAPACITY = MomoWear.BASE_CAPACITY;

    public static final int PART_COUNT = 6;

    public static final int ALL_PARTS = 63;

    public static final List<Integer> DEFAULT_WEAR =
            Collections.nCopies(PART_COUNT, 0);

    public static final List<MomoGeneration> DEFAULT_GENERATIONS =
            Collections.nCopies(PART_COUNT, MomoGeneration.MK_I);

    public static final MomoHardware DEFAULT =
            new MomoHardware(
                    CAPACITY,
                    ALL_PARTS,
                    DEFAULT_WEAR
            );

    public MomoHardware(int energy, int installedMask) {

        this(
                energy,
                installedMask,
                DEFAULT_WEAR
        );
    }

    public MomoHardware(int energy, int installedMask, List<Integer> wear) {

        this(energy, installedMask, wear, DEFAULT_GENERATIONS);
    }

    public MomoHardware {

        installedMask &= ALL_PARTS;

        if (wear.size() != PART_COUNT || generations.size() != PART_COUNT) {

            throw new IllegalArgumentException(
                    "Invalid Momo hardware size"
            );
        }

        List<Integer> normalized = new ArrayList<>();
        List<MomoGeneration> tiers = new ArrayList<>();

        for (int i = 0; i < PART_COUNT; i++) {

            tiers.add((installedMask & (1 << i)) == 0
                    ? MomoGeneration.MK_I : generations.get(i));
            normalized.add(
                    (installedMask & (1 << i)) == 0
                            ? 0
                            : MomoWear.clamp(wear.get(i))
            );
        }

        wear = List.copyOf(normalized);
        generations = List.copyOf(tiers);

        int capacity = (installedMask & 1) == 0
                ? 0
                : generations.get(0).batteryCapacity(wear.get(0));

        energy = Math.max(
                0,
                Math.min(capacity, energy)
        );
    }

    public int getWear(int index) {

        return wear.get(index);
    }

    private static final Codec<List<Integer>> WEAR_CODEC =
            Codec.intRange(0, MomoWear.MAX)
                    .listOf()
                    .comapFlatMap(
                            values -> values.size() == PART_COUNT

                                    ? DataResult.success(values)

                                    : DataResult.error(
                                    () -> "Invalid Momo wear data"
                            ),

                            values -> values
                    );

    public static final Codec<MomoHardware> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(

                            Codec.INT
                                    .fieldOf("energy")
                                    .forGetter(MomoHardware::energy),

                            Codec.INT
                                    .fieldOf("installed")
                                    .forGetter(MomoHardware::installedMask),

                            WEAR_CODEC
                                    .optionalFieldOf(
                                            "wear",
                                            DEFAULT_WEAR
                                    )
                                    .forGetter(MomoHardware::wear),

                            MomoGeneration.CODEC.listOf(PART_COUNT, PART_COUNT)
                                    .optionalFieldOf("generations", DEFAULT_GENERATIONS)
                                    .forGetter(MomoHardware::generations)

                    ).apply(instance, MomoHardware::new)
            );

    public static final StreamCodec<ByteBuf, MomoHardware>
            STREAM_CODEC = StreamCodec.of(

            (buffer, data) -> {

                buffer.writeInt(data.energy());

                buffer.writeByte(data.installedMask());

                for (int value : data.wear()) {

                    buffer.writeShort(value);
                }

                for (MomoGeneration generation : data.generations()) {

                    MomoGeneration.STREAM_CODEC.encode(buffer, generation);
                }
            },

            buffer -> {

                int energy = buffer.readInt();

                int installed = buffer.readUnsignedByte();

                List<Integer> wear = new ArrayList<>();

                for (int i = 0; i < PART_COUNT; i++) {

                    wear.add(buffer.readUnsignedShort());
                }

                List<MomoGeneration> tiers = new ArrayList<>();
                for (int i = 0; i < PART_COUNT; i++) {

                    tiers.add(MomoGeneration.STREAM_CODEC.decode(buffer));
                }

                return new MomoHardware(
                        energy,
                        installed,
                        wear,
                        tiers
                );
            }
    );
}

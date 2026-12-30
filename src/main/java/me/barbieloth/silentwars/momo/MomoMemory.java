package me.barbieloth.silentwars.momo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;
import java.util.Optional;

public record MomoMemory(int experience, Optional<GlobalPos> charger, boolean returning,
                         List<Job> history, List<Hazard> hazards) {

    public static final int MAX_XP = 100;
    public static final int LIMIT = 12;
    public static final MomoMemory EMPTY = new MomoMemory(0, Optional.empty(), false, List.of(), List.of());

    public record Job(int action, String result, GlobalPos destination, List<BlockPos> route) {
        public static final Codec<Job> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 3).fieldOf("action").forGetter(Job::action),
                Codec.string(1, 24).fieldOf("result").forGetter(Job::result),
                GlobalPos.CODEC.fieldOf("destination").forGetter(Job::destination),
                BlockPos.CODEC.listOf(0, LIMIT).fieldOf("route").forGetter(Job::route)
        ).apply(i, Job::new));

        public Job {
            route = List.copyOf(route);
        }
    }

    public record Hazard(GlobalPos location, long until) {
        public static final Codec<Hazard> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("location").forGetter(Hazard::location),
                Codec.LONG.fieldOf("until").forGetter(Hazard::until)
        ).apply(i, Hazard::new));
    }

    public static final Codec<MomoMemory> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, MAX_XP).fieldOf("xp").forGetter(MomoMemory::experience),
            GlobalPos.CODEC.optionalFieldOf("charger").forGetter(MomoMemory::charger),
            Codec.BOOL.optionalFieldOf("returning", false).forGetter(MomoMemory::returning),
            Job.CODEC.listOf(0, LIMIT).fieldOf("jobs").forGetter(MomoMemory::history),
            Hazard.CODEC.listOf(0, LIMIT).fieldOf("hazards").forGetter(MomoMemory::hazards)
    ).apply(i, MomoMemory::new));

    public static final StreamCodec<ByteBuf, MomoMemory> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public MomoMemory {
        history = List.copyOf(history);
        hazards = List.copyOf(hazards);
    }
}

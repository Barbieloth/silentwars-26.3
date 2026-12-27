package me.barbieloth.silentwars.tower.relay;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.barbieloth.silentwars.SilentWars;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RelayPathStorage extends SavedData {

    public record Path(
            GlobalPos first,
            GlobalPos second,
            List<Long> chunks,
            List<Long> clearChunks
    ) {

        public static final Codec<Path> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                GlobalPos.CODEC
                                        .fieldOf("first")
                                        .forGetter(Path::first),

                                GlobalPos.CODEC
                                        .fieldOf("second")
                                        .forGetter(Path::second),

                                Codec.LONG.listOf()
                                        .fieldOf("chunks")
                                        .forGetter(Path::chunks),

                                Codec.LONG.listOf()
                                        .fieldOf("clear_chunks")
                                        .forGetter(Path::clearChunks)

                        ).apply(instance, Path::new)
                );

        public Path {

            chunks = List.copyOf(chunks);

            clearChunks = List.copyOf(clearChunks);
        }
    }

    private record Key(
            GlobalPos first,
            GlobalPos second
    ) {
    }

    private static final Codec<RelayPathStorage> CODEC =
            Path.CODEC.listOf()
                    .fieldOf("paths")
                    .xmap(
                            RelayPathStorage::new,
                            RelayPathStorage::getPaths
                    )
                    .codec();

    private static final SavedDataType<RelayPathStorage> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "relay_paths"
                    ),
                    RelayPathStorage::new,
                    CODEC
            );

    private final Map<Key, Path> paths =
            new HashMap<>();

    private RelayPathStorage() {
    }

    private RelayPathStorage(List<Path> saved) {

        for (Path path : saved) {

            paths.put(
                    new Key(path.first(), path.second()),
                    path
            );
        }
    }

    public static RelayPathStorage get(
            MinecraftServer server
    ) {

        return server.getDataStorage()
                .computeIfAbsent(TYPE);
    }

    public Path find(
            GlobalPos first,
            GlobalPos second
    ) {

        return paths.get(
                new Key(first, second)
        );
    }

    public void put(Path path) {

        Path previous = paths.put(
                new Key(path.first(), path.second()),
                path
        );

        if (!path.equals(previous)) {
            setDirty();
        }
    }

    public void removeTower(GlobalPos tower) {

        boolean removed = paths.values().removeIf(
                path -> path.first().equals(tower)
                        || path.second().equals(tower)
        );

        if (removed) {
            setDirty();
        }
    }

    public List<Path> getPaths() {

        return List.copyOf(paths.values());
    }
}
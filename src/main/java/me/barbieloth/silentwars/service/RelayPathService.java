package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.tower.relay.RelayPathStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class RelayPathService {

    private RelayPathService() {
    }

    public static Vec3 center(BlockPos position) {

        return Vec3.atCenterOf(position)
                .add(0, 0.65, 0);
    }

    private static long chunkKey(
            int x,
            int z
    ) {

        return ((long) x << 32)
                | (z & 0xFFFFFFFFL);
    }

    private static long chunkKey(BlockPos pos) {

        return chunkKey(
                pos.getX() >> 4,
                pos.getZ() >> 4
        );
    }

    private static boolean blocked(
            BlockGetter world,
            BlockPos pos,
            Vec3 from,
            Vec3 to
    ) {

        var state = world.getBlockState(pos);

        if (state.isAir()) {
            return false;
        }

        return state.getCollisionShape(world, pos)
                .clip(from, to, pos) != null;
    }

    public static boolean hasLineOfSight(
            ServerLevel level,
            BlockPos a,
            BlockPos b
    ) {

        BlockPos firstPos =
                a.asLong() <= b.asLong() ? a : b;

        BlockPos secondPos =
                a.asLong() <= b.asLong() ? b : a;

        GlobalPos first = new GlobalPos(
                level.dimension(),
                firstPos.immutable()
        );

        GlobalPos second = new GlobalPos(
                level.dimension(),
                secondPos.immutable()
        );

        Vec3 from = center(firstPos);
        Vec3 to = center(secondPos);

        RelayPathStorage storage =
                RelayPathStorage.get(level.getServer());

        RelayPathStorage.Path previous =
                storage.find(first, second);

        Set<Long> clear = new HashSet<>();

        if (previous != null) {

            clear.addAll(
                    previous.clearChunks()
            );
        }

        Set<Long> crossed = new HashSet<>();

        Map<Long, Boolean> observed =
                new HashMap<>();

        Map<Long, LevelChunk> loaded =
                new HashMap<>();

        BlockGetter.<Boolean, ServerLevel>traverseBlocks(
                from,
                to,
                level,

                (world, pos) -> {

                    long key = chunkKey(pos);

                    crossed.add(key);

                    if (!loaded.containsKey(key)) {

                        loaded.put(
                                key,
                                world.getChunkSource()
                                        .getChunkNow(
                                                pos.getX() >> 4,
                                                pos.getZ() >> 4
                                        )
                        );
                    }

                    LevelChunk chunk = loaded.get(key);

                    if (chunk == null) {
                        return null;
                    }

                    if (Boolean.FALSE.equals(
                            observed.get(key)
                    )) {

                        return null;
                    }

                    observed.put(
                            key,
                            !blocked(
                                    chunk,
                                    pos,
                                    from,
                                    to
                            )
                    );

                    return null;
                },

                world -> true
        );

        observed.forEach((key, passable) -> {

            if (passable) {

                clear.add(key);

            } else {

                clear.remove(key);
            }
        });

        clear.retainAll(crossed);

        storage.put(
                new RelayPathStorage.Path(
                        first,
                        second,
                        crossed.stream().sorted().toList(),
                        clear.stream().sorted().toList()
                )
        );

        return clear.containsAll(crossed)
                && !crossed.isEmpty();
    }

    public static void refreshChunk(
            ServerLevel level,
            LevelChunk chunk
    ) {

        long key = chunkKey(
                chunk.getPos().x(),
                chunk.getPos().z()
        );

        RelayPathStorage storage =
                RelayPathStorage.get(level.getServer());

        for (RelayPathStorage.Path path
                : storage.getPaths()) {

            if (!path.first().dimension()
                    .equals(level.dimension())

                    || !path.chunks().contains(key)) {

                continue;
            }

            Vec3 from = center(
                    path.first().pos()
            );

            Vec3 to = center(
                    path.second().pos()
            );

            boolean passable =
                    BlockGetter.<Boolean, LevelChunk>traverseBlocks(
                            from,
                            to,
                            chunk,

                            (world, pos) -> {

                                if (chunkKey(pos) != key) {
                                    return null;
                                }

                                if (blocked(
                                        world,
                                        pos,
                                        from,
                                        to
                                )) {

                                    return false;
                                }

                                return null;
                            },

                            world -> true
                    );

            Set<Long> clear =
                    new HashSet<>(path.clearChunks());

            if (passable) {

                clear.add(key);

            } else {

                clear.remove(key);
            }

            storage.put(
                    new RelayPathStorage.Path(
                            path.first(),
                            path.second(),
                            path.chunks(),
                            clear.stream().sorted().toList()
                    )
            );
        }
    }
}
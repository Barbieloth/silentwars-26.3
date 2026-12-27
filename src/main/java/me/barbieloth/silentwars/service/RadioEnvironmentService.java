package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.signal.Signal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

public final class RadioEnvironmentService {

    private static final double MIN_QUALITY = 0.05;

    private static final double LEAVES_FACTOR = 0.97;
    private static final double WOOD_FACTOR = 0.92;
    private static final double SOLID_FACTOR = 0.86;
    private static final double FLUID_FACTOR = 0.80;

    private RadioEnvironmentService() {
    }

    public static double weatherFactor(
            ServerLevel level,
            boolean relay
    ) {

        if (!level.canHaveWeather()) {
            return 1.0;
        }

        if (level.isThundering()) {
            return relay ? 0.65 : 0.82;
        }

        if (level.isRaining()) {
            return relay ? 0.90 : 0.98;
        }

        return 1.0;
    }

    public static double quality(
            ServerLevel level,
            Vec3 from,
            Vec3 to,
            double range
    ) {

        double weather = weatherFactor(
                level,
                false
        );

        double quality = Signal.quality(
                from.distanceTo(to),
                range * weather
        ) * weather;

        if (quality < MIN_QUALITY) {
            return 0;
        }

        if (from.distanceToSqr(to) < 0.0001) {
            return quality;
        }

        return applyObstacles(
                level,
                from,
                to,
                quality
        );
    }

    private static double applyObstacles(
            ServerLevel level,
            Vec3 from,
            Vec3 to,
            double quality
    ) {

        BlockPos start = BlockPos.containing(from);
        BlockPos end = BlockPos.containing(to);

        Map<Long, LevelChunk> chunks =
                new HashMap<>();

        double[] remaining = {quality};

        return BlockGetter.<Double, ServerLevel>traverseBlocks(
                from,
                to,
                level,

                (world, pos) -> {

                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;

                    long key = ((long) chunkX << 32)
                            | (chunkZ & 0xFFFFFFFFL);

                    if (!chunks.containsKey(key)) {

                        chunks.put(
                                key,
                                world.getChunkSource()
                                        .getChunkNow(
                                                chunkX,
                                                chunkZ
                                        )
                        );
                    }

                    LevelChunk chunk = chunks.get(key);

                    if (chunk == null) {
                        return null;
                    }

                    var state = chunk.getBlockState(pos);

                    if (state.isAir()) {
                        return null;
                    }

                    if (!state.getFluidState().isEmpty()) {

                        remaining[0] *= FLUID_FACTOR;

                    } else if (!pos.equals(start)
                            && !pos.equals(end)) {

                        if (state.is(BlockTags.LEAVES)) {

                            remaining[0] *= LEAVES_FACTOR;

                        } else if (
                                state.getCollisionShape(
                                        chunk,
                                        pos
                                ).clip(
                                        from,
                                        to,
                                        pos
                                ) != null
                        ) {

                            if (state.is(BlockTags.LOGS)
                                    || state.is(BlockTags.PLANKS)) {

                                remaining[0] *= WOOD_FACTOR;

                            } else {

                                remaining[0] *= SOLID_FACTOR;
                            }
                        }
                    }

                    if (remaining[0] < MIN_QUALITY) {
                        return 0.0;
                    }

                    return null;
                },

                world -> remaining[0]
        );
    }
}
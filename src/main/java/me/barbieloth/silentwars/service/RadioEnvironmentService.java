package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.signal.Signal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import me.barbieloth.silentwars.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;

public final class RadioEnvironmentService {
    private RadioEnvironmentService() {
    }

    public static double weatherFactor(
            ServerLevel level,
            boolean relay
    ) {

        if (!ServerConfig.value(
                ServerConfig.WEATHER_ENABLED
        ) || !level.canHaveWeather()) {

            return 1.0;
        }

        if (level.isThundering()) {

            return relay

                    ? ServerConfig.value(
                    ServerConfig.RELAY_THUNDER_FACTOR
            )

                    : ServerConfig.value(
                    ServerConfig.RADIO_THUNDER_FACTOR
            );
        }

        if (level.isRaining()) {

            return relay

                    ? ServerConfig.value(
                    ServerConfig.RELAY_RAIN_FACTOR
            )

                    : ServerConfig.value(
                    ServerConfig.RADIO_RAIN_FACTOR
            );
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

        if (quality < ServerConfig.value(
                ServerConfig.MIN_SIGNAL_QUALITY
        )) {

            return 0;
        }

        if (!ServerConfig.value(
                ServerConfig.OBSTACLES_ENABLED
        ) || from.distanceToSqr(to) < 0.0001) {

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
        double minQuality = ServerConfig.value(
                ServerConfig.MIN_SIGNAL_QUALITY
        );

        double leavesFactor = ServerConfig.value(
                ServerConfig.LEAVES_FACTOR
        );

        double woodFactor = ServerConfig.value(
                ServerConfig.WOOD_FACTOR
        );

        double solidFactor = ServerConfig.value(
                ServerConfig.SOLID_FACTOR
        );

        double fluidFactor = ServerConfig.value(
                ServerConfig.FLUID_FACTOR
        );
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

                        remaining[0] *= fluidFactor;

                    } else if (!pos.equals(start)
                            && !pos.equals(end)) {

                        if (state.is(BlockTags.LEAVES)) {

                            remaining[0] *= leavesFactor;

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

                                remaining[0] *= woodFactor;

                            } else {

                                remaining[0] *= solidFactor;
                            }
                        }
                    }

                    if (remaining[0] < minQuality) {
                        return 0.0;
                    }

                    return null;
                },

                world -> remaining[0]
        );
    }
}
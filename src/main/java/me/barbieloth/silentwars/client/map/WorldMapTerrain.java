package me.barbieloth.silentwars.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WorldMapTerrain {

    private static final int UNKNOWN = 0xFF171E21;

    private static final int MAX_CACHED_CHUNKS = 32768;

    private static final int SCAN_RADIUS = 12;

    private static final List<int[]> OFFSETS =
            new ArrayList<>();

    private static final Map<
            Object,
            LinkedHashMap<Long, int[]>
            > DIMENSIONS = new HashMap<>();

    private static Object connection;

    private static int cursor;

    private static int previousX = Integer.MIN_VALUE;
    private static int previousZ = Integer.MIN_VALUE;

    private static ClientLevel previousLevel;

    static {

        for (int z = -SCAN_RADIUS; z <= SCAN_RADIUS; z++) {

            for (int x = -SCAN_RADIUS; x <= SCAN_RADIUS; x++) {

                OFFSETS.add(new int[]{x, z});
            }
        }

        OFFSETS.sort(
                Comparator.comparingInt(
                        offset -> offset[0] * offset[0]
                                + offset[1] * offset[1]
                )
        );
    }

    private WorldMapTerrain() {
    }

    public static void tick(Minecraft minecraft) {

        if (connection != minecraft.getConnection()) {

            DIMENSIONS.clear();

            connection = minecraft.getConnection();

            previousLevel = null;

            cursor = 0;
        }

        ClientLevel level = minecraft.level;

        if (level == null || minecraft.player == null) {
            return;
        }

        int centerX =
                minecraft.player.blockPosition().getX() >> 4;

        int centerZ =
                minecraft.player.blockPosition().getZ() >> 4;

        if (centerX != previousX
                || centerZ != previousZ
                || previousLevel != level) {

            cursor = 0;

            previousX = centerX;
            previousZ = centerZ;

            previousLevel = level;
        }

        for (int i = 0; i < 24; i++) {

            int[] offset = OFFSETS.get(cursor);

            cursor = (cursor + 1) % OFFSETS.size();

            capture(
                    level,
                    centerX + offset[0],
                    centerZ + offset[1]
            );
        }
    }

    private static long key(int x, int z) {

        return ((long) x << 32)
                | (z & 0xFFFFFFFFL);
    }

    private static LinkedHashMap<Long, int[]> cache(
            ClientLevel level
    ) {

        return DIMENSIONS.computeIfAbsent(
                level.dimension(),
                dimension -> new LinkedHashMap<>()
        );
    }

    private static void capture(
            ClientLevel level,
            int chunkX,
            int chunkZ
    ) {

        LevelChunk chunk = level.getChunkSource()
                .getChunk(
                        chunkX,
                        chunkZ,
                        ChunkStatus.FULL,
                        false
                );

        if (chunk == null) {
            return;
        }

        int[] pixels = new int[64];

        BlockPos.MutableBlockPos pos =
                new BlockPos.MutableBlockPos();

        for (int z = 0; z < 8; z++) {

            for (int x = 0; x < 8; x++) {

                int localX = x * 2 + 1;
                int localZ = z * 2 + 1;

                int y = chunk.getHeight(
                        Heightmap.Types.WORLD_SURFACE,
                        localX,
                        localZ
                );

                int northY = chunk.getHeight(
                        Heightmap.Types.WORLD_SURFACE,
                        localX,
                        Math.max(0, localZ - 1)
                );

                pos.set(
                        chunkX * 16 + localX,
                        y,
                        chunkZ * 16 + localZ
                );

                int color = 0;

                for (int depth = 0; depth < 8; depth++) {

                    pos.setY(y - depth);

                    color = chunk.getBlockState(pos)
                            .getMapColor(level, pos)
                            .col;

                    if (color != 0) {
                        break;
                    }
                }

                double light = y > northY

                        ? 1.12

                        : y < northY ? 0.82 : 1.0;

                pixels[z * 8 + x] =
                        shade(color, light);
            }
        }

        LinkedHashMap<Long, int[]> cache = cache(level);

        long key = key(chunkX, chunkZ);

        cache.remove(key);
        cache.put(key, pixels);

        while (cache.size() > MAX_CACHED_CHUNKS) {

            cache.remove(
                    cache.keySet().iterator().next()
            );
        }
    }

    private static int shade(
            int color,
            double light
    ) {

        if (color == 0) {
            return UNKNOWN;
        }

        int r = Math.min(
                255,
                (int) (((color >> 16) & 255) * light)
        );

        int g = Math.min(
                255,
                (int) (((color >> 8) & 255) * light)
        );

        int b = Math.min(
                255,
                (int) ((color & 255) * light)
        );

        return 0xFF000000
                | (r << 16)
                | (g << 8)
                | b;
    }

    public static int color(
            ClientLevel level,
            int worldX,
            int worldZ
    ) {

        int[] pixels = cache(level).get(
                key(
                        worldX >> 4,
                        worldZ >> 4
                )
        );

        if (pixels == null) {
            return UNKNOWN;
        }

        int x = (worldX & 15) / 2;
        int z = (worldZ & 15) / 2;

        return pixels[z * 8 + x];
    }
}
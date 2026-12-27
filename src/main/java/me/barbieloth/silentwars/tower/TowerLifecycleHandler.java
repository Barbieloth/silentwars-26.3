package me.barbieloth.silentwars.tower;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.service.RelayPathService;
import me.barbieloth.silentwars.service.TowerService;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import me.barbieloth.silentwars.config.ServerConfig;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class TowerLifecycleHandler {

    @SubscribeEvent
    public static void onChunkUnload(
            ChunkEvent.Unload event
    ) {

        if (!(event.getLevel()
                instanceof ServerLevel level)) {

            return;
        }

        LevelChunk chunk = event.getChunk();

        for (var blockEntity
                : chunk.getBlockEntities().values()) {

            if (blockEntity
                    instanceof TowerPlatformBlockEntity platform) {

                TowerService.capture(
                        level,
                        chunk,
                        platform
                );
            }
        }

        RelayPathService.refreshChunk(
                level,
                chunk
        );
    }

    @SubscribeEvent
    public static void onLevelTick(
            LevelTickEvent.Post event
    ) {

        if (!(event.getLevel()
                instanceof ServerLevel level)) {

            return;
        }

        if (level.getGameTime() % ServerConfig.value(
                ServerConfig.TOWER_UPDATE_TICKS
        ) != 0) {

            return;
        }

        TowerService.getTowers(level);
    }
}
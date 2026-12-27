package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.blocks.TowerPlatformBlock;
import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.TowerStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public final class TowerService {

    private TowerService() {
    }

    public static boolean isTower(BlockState state) {

        return state.getBlock() instanceof TowerPlatformBlock
                || state.is(ModBlocks.RADIO_ANTENNA.get());
    }

    public static int getMastHeight(
            ServerLevel level,
            BlockPos antenna
    ) {

        int height = 0;

        for (int i = 1; i <= TowerData.MAX_HEIGHT; i++) {

            BlockPos pos = antenna.below(i);

            if (!level.getBlockState(pos)
                    .is(ModBlocks.RADIO_MAST.get())) {

                break;
            }

            height++;
        }

        return height;
    }

    public static boolean hasFoundation(
            ServerLevel level,
            BlockPos antenna,
            int mastHeight
    ) {

        if (mastHeight <= 0) {
            return false;
        }

        BlockPos foundation =
                antenna.below(mastHeight + 1);

        BlockState state =
                level.getBlockState(foundation);

        if (state.is(ModBlocks.RADIO_MAST.get())) {
            return false;
        }

        return state.isFaceSturdy(
                level,
                foundation,
                Direction.UP
        );
    }

    public static void register(
            ServerLevel level,
            BlockPos antenna
    ) {

        TowerData tower = new TowerData(
                new GlobalPos(
                        level.dimension(),
                        antenna.immutable()
                ),
                getMastHeight(level, antenna)
        );

        TowerStorage.get(level.getServer())
                .put(tower);
    }

    public static void unregister(
            ServerLevel level,
            BlockPos antenna
    ) {

        TowerStorage.get(level.getServer())
                .remove(
                        new GlobalPos(
                                level.dimension(),
                                antenna
                        )
                );
    }

    public static void mastChanged(
            ServerLevel level,
            BlockPos mast
    ) {

        for (int i = 1; i <= TowerData.MAX_HEIGHT; i++) {

            BlockPos pos = mast.above(i);

            BlockState state = level.getBlockState(pos);

            if (isTower(state)) {

                register(level, pos);

                return;
            }

            if (!state.is(ModBlocks.RADIO_MAST.get())) {
                break;
            }
        }
    }

    public static List<TowerData> getTowers(
            ServerLevel level
    ) {

        TowerStorage storage =
                TowerStorage.get(level.getServer());

        List<TowerData> result =
                new ArrayList<>();

        for (TowerData tower : storage.getTowers()) {

            if (!tower.location().dimension()
                    .equals(level.dimension())) {

                continue;
            }

            BlockPos pos = tower.location().pos();

            if (!level.hasChunkAt(pos)) {

                result.add(tower);

                continue;
            }

            if (!isTower(level.getBlockState(pos))) {

                storage.remove(tower.location());

                continue;
            }

            TowerData updated = new TowerData(
                    tower.location(),
                    getMastHeight(level, pos)
            );

            storage.put(updated);

            result.add(updated);
        }

        return result;
    }
}
package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.blocks.TowerPlatformBlock;
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.TowerStorage;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.controller.ControllerConfiguration;
import me.barbieloth.silentwars.tower.relay.RelayPathStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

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
            BlockGetter world,
            BlockPos antenna
    ) {

        int height = 0;

        for (int i = 1; i <= TowerData.MAX_HEIGHT; i++) {

            if (!world.getBlockState(antenna.below(i))
                    .is(ModBlocks.RADIO_MAST.get())) {

                break;
            }

            height++;
        }

        return height;
    }

    public static boolean hasFoundation(
            BlockGetter world,
            BlockPos antenna,
            int mastHeight
    ) {

        if (mastHeight <= 0) {
            return false;
        }

        BlockPos foundation =
                antenna.below(mastHeight + 1);

        BlockState state =
                world.getBlockState(foundation);

        return !state.is(ModBlocks.RADIO_MAST.get())

                && state.isFaceSturdy(
                world,
                foundation,
                Direction.UP
        );
    }

    public static TowerData snapshot(
            ServerLevel level,
            BlockGetter world,
            TowerPlatformBlockEntity platform
    ) {

        BlockPos pos = platform.getBlockPos();

        int height = getMastHeight(world, pos);

        ItemStack controller = platform.getController();

        List<AntennaConfiguration> ports =
                new ArrayList<>();

        int active = 0;

        for (int slot = 0;
             slot < platform.getAntennaSlots();
             slot++) {

            ItemStack stack = platform.getAntenna(slot);

            if (!(stack.getItem()
                    instanceof AntennaItem antenna)) {

                continue;
            }

            AntennaConfiguration configuration =
                    ControllerConfiguration.resolve(
                            controller,
                            stack,
                            slot
                    );

            if (configuration == null) {

                configuration =
                        AntennaConfiguration.defaults(
                                slot,
                                platform.getAntennaSlots(),
                                antenna.getType()
                        );
            }

            if (configuration.enabled()) {
                active++;
            }

            ports.add(configuration);
        }

        boolean operational =
                controller.getItem()
                        instanceof ControllerItem controllerItem

                        && active <= controllerItem.getTier()
                        .getMaxAntennas()

                        && hasFoundation(
                        world,
                        pos,
                        height
                );

        return new TowerData(
                new GlobalPos(
                        level.dimension(),
                        pos.immutable()
                ),
                height,
                operational,
                ports
        );
    }

    public static void capture(
            ServerLevel level,
            BlockGetter world,
            TowerPlatformBlockEntity platform
    ) {

        if (!(world.getBlockState(platform.getBlockPos())
                .getBlock() instanceof TowerPlatformBlock)) {

            return;
        }

        TowerStorage.get(level.getServer())
                .put(snapshot(level, world, platform));
    }

    public static void register(
            ServerLevel level,
            BlockPos antenna
    ) {

        LevelChunk chunk = level.getChunkSource()
                .getChunkNow(
                        antenna.getX() >> 4,
                        antenna.getZ() >> 4
                );

        if (chunk == null) {
            return;
        }

        BlockState state = chunk.getBlockState(antenna);

        if (!isTower(state)) {
            return;
        }

        if (chunk.getBlockEntity(antenna)
                instanceof TowerPlatformBlockEntity platform) {

            capture(level, chunk, platform);

        } else if (state.is(ModBlocks.RADIO_ANTENNA.get())) {

            TowerStorage.get(level.getServer())
                    .put(
                            new TowerData(
                                    new GlobalPos(
                                            level.dimension(),
                                            antenna.immutable()
                                    ),
                                    getMastHeight(chunk, antenna)
                            )
                    );
        }
    }

    public static void unregister(
            ServerLevel level,
            BlockPos antenna
    ) {

        GlobalPos location = new GlobalPos(
                level.dimension(),
                antenna.immutable()
        );

        TowerStorage.get(level.getServer())
                .remove(location);

        RelayPathStorage.get(level.getServer())
                .removeTower(location);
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

        List<TowerData> result = new ArrayList<>();

        for (TowerData saved : storage.getTowers()) {

            if (!saved.location().dimension()
                    .equals(level.dimension())) {

                continue;
            }

            BlockPos pos = saved.location().pos();

            LevelChunk chunk = level.getChunkSource()
                    .getChunkNow(
                            pos.getX() >> 4,
                            pos.getZ() >> 4
                    );

            if (chunk == null) {

                result.add(saved);

                continue;
            }

            if (!isTower(chunk.getBlockState(pos))) {

                unregister(level, pos);

                continue;
            }

            TowerData updated;

            if (chunk.getBlockEntity(pos)
                    instanceof TowerPlatformBlockEntity platform) {

                updated = snapshot(
                        level,
                        chunk,
                        platform
                );

            } else {

                updated = new TowerData(
                        saved.location(),
                        getMastHeight(chunk, pos)
                );
            }

            storage.put(updated);

            result.add(updated);
        }

        return List.copyOf(result);
    }
}
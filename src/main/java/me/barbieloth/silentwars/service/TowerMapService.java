package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.network.TowerMapPayload;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.controller.ControllerConfiguration;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class TowerMapService {

    private TowerMapService() {
    }

    public static TowerMapPayload createSnapshot(
            ServerPlayer player
    ) {

        ServerLevel level = player.level();

        List<TowerData> registered =
                new ArrayList<>(
                        TowerService.getTowers(level)
                );

        registered.sort(
                Comparator.comparingDouble(tower -> {

                    double dx = tower.location().pos().getX()
                            - player.getX();

                    double dz = tower.location().pos().getZ()
                            - player.getZ();

                    return dx * dx + dz * dz;
                })
        );

        List<TowerMapPayload.Tower> towers =
                new ArrayList<>();

        for (TowerData tower : registered) {

            if (towers.size() >= TowerMapPayload.MAX_TOWERS) {
                break;
            }

            BlockPos pos = tower.location().pos();

            boolean loaded = level.hasChunkAt(pos);

            List<TowerMapPayload.Port> ports =
                    new ArrayList<>();

            if (loaded && level.getBlockEntity(pos)
                    instanceof TowerPlatformBlockEntity platform) {

                collectPorts(level, tower, platform, ports);
            }

            towers.add(
                    new TowerMapPayload.Tower(
                            pos,
                            tower.mastHeight(),
                            loaded,
                            ports
                    )
            );
        }

        return new TowerMapPayload(towers);
    }

    private static void collectPorts(
            ServerLevel level,
            TowerData tower,
            TowerPlatformBlockEntity platform,
            List<TowerMapPayload.Port> ports
    ) {

        ItemStack controller = platform.getController();

        int active = 0;

        for (int slot = 0;
             slot < platform.getAntennaSlots();
             slot++) {

            AntennaConfiguration configuration =
                    ControllerConfiguration.resolve(
                            controller,
                            platform.getAntenna(slot),
                            slot
                    );

            if (configuration != null
                    && configuration.enabled()) {

                active++;
            }
        }

        boolean operational =

                controller.getItem()
                        instanceof ControllerItem controllerItem

                        && active <= controllerItem.getTier()
                        .getMaxAntennas()

                        && TowerService.hasFoundation(
                        level,
                        tower.location().pos(),
                        tower.mastHeight()
                );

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

                configuration = AntennaConfiguration.defaults(
                        slot,
                        platform.getAntennaSlots(),
                        antenna.getType()
                );
            }

            int range = 0;

            if (operational && configuration.enabled()) {

                range = (int)
                        SignalPropagationService.antennaRange(
                                tower,
                                configuration
                        );
            }

            ports.add(
                    new TowerMapPayload.Port(
                            configuration,
                            range
                    )
            );
        }
    }
}
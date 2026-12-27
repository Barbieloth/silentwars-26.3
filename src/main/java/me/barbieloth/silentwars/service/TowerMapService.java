package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.network.TowerMapPayload;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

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

                    double dx =
                            tower.location().pos().getX()
                                    - player.getX();

                    double dz =
                            tower.location().pos().getZ()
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

            List<TowerMapPayload.Port> ports =
                    new ArrayList<>();

            for (AntennaConfiguration configuration
                    : tower.ports()) {

                int range = 0;

                if (tower.operational()
                        && configuration.enabled()) {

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

            towers.add(
                    new TowerMapPayload.Tower(
                            pos,
                            tower.mastHeight(),
                            level.hasChunkAt(pos),
                            ports
                    )
            );
        }

        return new TowerMapPayload(towers);
    }
}
package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.signal.Signal;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.TowerStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

public final class TowerService {

    private TowerService() {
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
                .remove(new GlobalPos(
                        level.dimension(),
                        antenna
                ));
    }

    public static void mastChanged(
            ServerLevel level,
            BlockPos mast
    ) {
        for (int i = 1; i <= TowerData.MAX_HEIGHT; i++) {

            BlockPos pos = mast.above(i);

            var state = level.getBlockState(pos);

            if (state.is(ModBlocks.RADIO_ANTENNA.get())) {

                register(level, pos);

                return;
            }

            if (!state.is(ModBlocks.RADIO_MAST.get())) {
                break;
            }
        }
    }

    public static List<TowerData> getTowers(ServerLevel level) {

        TowerStorage storage = TowerStorage.get(
                level.getServer()
        );

        List<TowerData> result = new ArrayList<>();

        for (TowerData tower : storage.getTowers()) {

            if (!tower.location().dimension()
                    .equals(level.dimension())) {
                continue;
            }

            BlockPos pos = tower.location().pos();

            if (level.hasChunkAt(pos)) {

                if (!level.getBlockState(pos)
                        .is(ModBlocks.RADIO_ANTENNA.get())) {

                    storage.remove(tower.location());

                    continue;
                }

                TowerData updated = new TowerData(
                        tower.location(),
                        getMastHeight(level, pos)
                );

                storage.put(updated);

                result.add(updated);

            } else {

                result.add(tower);
            }
        }

        return result;
    }

    private static double distance(
            ServerPlayer player,
            BlockPos pos
    ) {
        double x = player.getX() - (pos.getX() + 0.5);
        double y = player.getY() - (pos.getY() + 0.5);
        double z = player.getZ() - (pos.getZ() + 0.5);

        return Math.sqrt(x * x + y * y + z * z);
    }

    public static double relayQuality(
            ServerPlayer sender,
            ServerPlayer receiver,
            double senderReach,
            double receiverReach,
            List<TowerData> towers
    ) {
        if (sender.level() != receiver.level()
                || senderReach <= 0
                || receiverReach <= 0) {
            return 0;
        }

        double best = 0;

        for (TowerData tower : towers) {

            BlockPos pos = tower.location().pos();

            double upload = Signal.quality(
                    distance(sender, pos),
                    (senderReach + tower.range()) / 2
            );

            if (upload <= 0) {
                continue;
            }

            double download = Signal.quality(
                    distance(receiver, pos),
                    (receiverReach + tower.range()) / 2
            );

            double quality = Math.min(upload, download);

            best = Math.max(best, quality);

            if (best >= 1) {
                return 1;
            }
        }

        return best;
    }
}
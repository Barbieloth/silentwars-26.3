package me.barbieloth.silentwars.momo.behavior;

import me.barbieloth.silentwars.entity.MomoEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class MomoDoorController {

    private final MomoEntity momo;

    private final Map<BlockPos, BlockState> openedDoors =
            new HashMap<>();

    public MomoDoorController(MomoEntity momo) {
        this.momo = momo;
    }

    public void tick(boolean allowOpening) {

        if (!(momo.level() instanceof ServerLevel level)) {
            return;
        }

        closePassedDoors(level);

        if (!allowOpening) {
            return;
        }

        Path path = momo.getNavigation().getPath();

        if (path == null || path.isDone()) {
            return;
        }

        int start = path.getNextNodeIndex();

        int end = Math.min(
                start + 2,
                path.getNodeCount()
        );

        for (int i = start; i < end; i++) {

            BlockPos pos = path.getNode(i).asBlockPos();

            tryOpen(level, pos);
            tryOpen(level, pos.above());
        }
    }

    private void tryOpen(
            ServerLevel level,
            BlockPos pos
    ) {

        if (!level.hasChunkAt(pos)) {
            return;
        }

        BlockState state = level.getBlockState(pos);

        if (!(state.getBlock() instanceof DoorBlock)
                || !state.is(BlockTags.WOODEN_DOORS)) {

            return;
        }

        if (state.getValue(DoorBlock.HALF)
                == DoubleBlockHalf.UPPER) {

            pos = pos.below();

            state = level.getBlockState(pos);
        }

        if (!(state.getBlock() instanceof DoorBlock door)) {
            return;
        }

        if (state.getValue(DoorBlock.OPEN)
                || state.getValue(DoorBlock.POWERED)) {

            return;
        }

        if (distanceToDoor(pos) > 3.24) {
            return;
        }

        openedDoors.put(pos.immutable(), state);

        door.setOpen(
                momo,
                level,
                state,
                pos,
                true
        );
    }

    private void closePassedDoors(ServerLevel level) {

        Iterator<Map.Entry<BlockPos, BlockState>> iterator =
                openedDoors.entrySet().iterator();

        while (iterator.hasNext()) {

            Map.Entry<BlockPos, BlockState> entry =
                    iterator.next();

            BlockPos pos = entry.getKey();

            if (!level.hasChunkAt(pos)) {

                iterator.remove();

                continue;
            }

            BlockState state = level.getBlockState(pos);

            if (!(state.getBlock() instanceof DoorBlock door)
                    || !state.getValue(DoorBlock.OPEN)
                    || state.getValue(DoorBlock.POWERED)) {

                iterator.remove();

                continue;
            }

            if (!state.setValue(DoorBlock.OPEN, false)
                    .equals(entry.getValue())) {

                iterator.remove();

                continue;
            }

            if (distanceToDoor(pos) < 5.76) {
                continue;
            }

            AABB doorway = new AABB(
                    pos.getX() - 0.3,
                    pos.getY(),
                    pos.getZ() - 0.3,
                    pos.getX() + 1.3,
                    pos.getY() + 2,
                    pos.getZ() + 1.3
            );

            boolean occupied = !level.getEntities(
                    momo,
                    doorway,
                    entity -> entity instanceof LivingEntity
                            && entity.isAlive()
            ).isEmpty();

            if (occupied) {
                continue;
            }

            door.setOpen(
                    momo,
                    level,
                    state,
                    pos,
                    false
            );

            iterator.remove();
        }
    }

    private double distanceToDoor(BlockPos pos) {

        return momo.distanceToSqr(
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5
        );
    }
}
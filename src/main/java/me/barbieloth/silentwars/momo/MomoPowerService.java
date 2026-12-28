package me.barbieloth.silentwars.momo;

import me.barbieloth.silentwars.blockentity.MomoInactiveBlockEntity;
import me.barbieloth.silentwars.blocks.MomoInactiveBlock;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

public final class MomoPowerService {

    private MomoPowerService() {
    }

    public static boolean canShutdown(MomoEntity momo) {

        if (!(momo.level() instanceof ServerLevel level)
                || !momo.isAlive()
                || !momo.hasOwner()
                || momo.isPassenger()
                || momo.isVehicle()) {

            return false;
        }

        BlockPos pos = momo.blockPosition();
        BlockPos below = pos.below();

        AABB bounds = new AABB(
                pos.getX() + 0.075,
                pos.getY(),
                pos.getZ() + 0.075,
                pos.getX() + 0.925,
                pos.getY() + 1.85,
                pos.getZ() + 0.925
        );

        return MomoInactiveBlock.canPlaceAt(level, pos)
                && level.getBlockState(below).isFaceSturdy(
                level,
                below,
                Direction.UP
        )
                && level.isUnobstructed(
                momo,
                Shapes.create(bounds)
        );
    }

    public static boolean shutdown(MomoEntity momo) {

        if (!canShutdown(momo)) {
            return false;
        }

        ServerLevel level = (ServerLevel) momo.level();

        BlockPos pos = momo.blockPosition();

        MomoStoredData data = momo.createStoredData();

        BlockState state = ModBlocks.MOMO_INACTIVE.get()
                .defaultBlockState()
                .setValue(
                        MomoInactiveBlock.FACING,
                        Direction.fromYRot(momo.getYRot())
                );

        MomoInactiveBlockEntity inactive =
                MomoInactiveBlock.placeFull(
                        level,
                        pos,
                        state
                );

        if (inactive == null) {
            return false;
        }

        inactive.setStoredData(data);

        momo.discard();

        return true;
    }
}
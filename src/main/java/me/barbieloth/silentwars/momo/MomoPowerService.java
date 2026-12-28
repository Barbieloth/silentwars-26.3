package me.barbieloth.silentwars.momo;

import me.barbieloth.silentwars.blockentity.MomoInactiveBlockEntity;
import me.barbieloth.silentwars.blocks.MomoInactiveBlock;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.registry.ModBlocks;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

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

        return level.hasChunkAt(pos)
                && level.getBlockState(pos).isAir()
                && level.getBlockState(below).isFaceSturdy(
                level,
                below,
                Direction.UP
        )
                && level.isUnobstructed(
                momo,
                Shapes.create(new AABB(pos))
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

        if (!level.setBlock(
                pos,
                state,
                Block.UPDATE_ALL
        )) {
            return false;
        }

        if (!(level.getBlockEntity(pos)
                instanceof MomoInactiveBlockEntity inactive)) {

            if (level.getBlockState(pos).is(
                    ModBlocks.MOMO_INACTIVE.get()
            )) {
                level.removeBlock(pos, false);
            }

            return false;
        }

        inactive.setStoredData(data);

        momo.discard();

        return true;
    }
}
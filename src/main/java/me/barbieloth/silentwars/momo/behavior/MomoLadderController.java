package me.barbieloth.silentwars.momo.behavior;

import me.barbieloth.silentwars.entity.MomoEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class MomoLadderController {

    private static final int MAX_HEIGHT = 12;
    private static final int MAX_TICKS = 200;

    private static final Direction[] HORIZONTAL = {
            Direction.NORTH,
            Direction.SOUTH,
            Direction.WEST,
            Direction.EAST
    };

    private final MomoEntity momo;

    private BlockPos ladder;
    private BlockPos exit;

    private Direction facing;

    private int ticks;
    private int cooldown;

    private boolean climbing;
    private boolean exiting;

    public MomoLadderController(MomoEntity momo) {
        this.momo = momo;
    }

    public boolean isClimbing() {
        return climbing || exiting;
    }

    public boolean isActive() {
        return ladder != null;
    }

    public void cancel() {

        ladder = null;
        exit = null;
        facing = null;

        ticks = 0;

        climbing = false;
        exiting = false;
    }

    public boolean tick(BlockPos target) {

        if (!(momo.level() instanceof ServerLevel level)) {
            return false;
        }

        if (cooldown > 0) {
            cooldown--;
        }

        if (ladder == null) {

            if (cooldown > 0
                    || target.getY() - momo.getY() < 2
                    || !momo.onGround()) {

                return false;
            }

            if (!findLadder(level, target)) {

                cooldown = 20;

                return false;
            }
        }

        if (++ticks > MAX_TICKS
                || !level.hasChunkAt(ladder)
                || !level.hasChunkAt(exit)
                || !level.getBlockState(ladder).is(Blocks.LADDER)
                || !isSafeExit(level, exit)) {

            return fail();
        }

        momo.getNavigation().stop();

        double ladderX =
                ladder.getX() + 0.5 + facing.getStepX() * 0.1;

        double ladderZ =
                ladder.getZ() + 0.5 + facing.getStepZ() * 0.1;

        if (momo.getY() >= exit.getY() - 0.15) {

            exiting = true;
        }

        if (exiting) {

            double dx = exit.getX() + 0.5 - momo.getX();
            double dz = exit.getZ() + 0.5 - momo.getZ();

            if (dx * dx + dz * dz < 0.16
                    && momo.onGround()
                    && momo.getY() >= exit.getY() - 0.1) {

                cancel();

                return false;
            }

            if (momo.getY() < exit.getY() - 0.5) {
                return fail();
            }

            double velocityY = momo.onClimbable()
                    ? 0.2
                    : momo.getDeltaMovement().y;

            move(dx, velocityY, dz);

            return true;
        }

        double dx = ladderX - momo.getX();
        double dz = ladderZ - momo.getZ();

        if (momo.onClimbable()) {

            climbing = true;

            move(dx, 0.2, dz);

            return true;
        }

        if (climbing) {
            return fail();
        }

        move(
                dx,
                momo.getDeltaMovement().y,
                dz
        );

        return true;
    }

    private boolean findLadder(
            ServerLevel level,
            BlockPos target
    ) {

        BlockPos origin = momo.blockPosition();

        double bestScore = Double.MAX_VALUE;

        for (int x = -2; x <= 2; x++) {

            for (int z = -2; z <= 2; z++) {

                BlockPos candidate = origin.offset(x, 0, z);

                if (!level.hasChunkAt(candidate)) {
                    continue;
                }

                BlockState state = level.getBlockState(candidate);

                if (!state.is(Blocks.LADDER)) {
                    continue;
                }

                double distance = momo.distanceToSqr(
                        candidate.getX() + 0.5,
                        candidate.getY(),
                        candidate.getZ() + 0.5
                );

                if (distance > 4.0) {
                    continue;
                }

                Direction direction =
                        state.getValue(LadderBlock.FACING);

                BlockPos top = candidate;

                int height = 0;

                while (height < MAX_HEIGHT
                        && level.hasChunkAt(top)
                        && isMatchingLadder(level, top, direction)) {

                    top = top.above();

                    height++;
                }

                if (height < 2
                        || Math.abs(top.getY() - target.getY()) > 2
                        || isMatchingLadder(level, top, direction)) {

                    continue;
                }

                for (Direction side : HORIZONTAL) {

                    BlockPos candidateExit =
                            top.relative(side);

                    if (!isSafeExit(level, candidateExit)) {
                        continue;
                    }

                    double dx =
                            target.getX() - candidateExit.getX();

                    double dz =
                            target.getZ() - candidateExit.getZ();

                    double targetDistance = dx * dx + dz * dz;

                    if (targetDistance > 36) {
                        continue;
                    }

                    double score = distance + targetDistance;

                    if (score < bestScore) {

                        bestScore = score;

                        ladder = candidate.immutable();
                        exit = candidateExit.immutable();
                        facing = direction;
                    }
                }
            }
        }

        return ladder != null;
    }

    private boolean isMatchingLadder(
            ServerLevel level,
            BlockPos pos,
            Direction direction
    ) {

        if (!level.hasChunkAt(pos)) {
            return false;
        }

        BlockState state = level.getBlockState(pos);

        return state.is(Blocks.LADDER)
                && state.getValue(LadderBlock.FACING)
                == direction;
    }

    private boolean isSafeExit(
            ServerLevel level,
            BlockPos pos
    ) {

        if (!level.hasChunkAt(pos)) {
            return false;
        }

        BlockPos below = pos.below();

        BlockState floor = level.getBlockState(below);

        return level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir()
                && !floor.is(Blocks.MAGMA_BLOCK)
                && floor.isFaceSturdy(
                level,
                below,
                Direction.UP
        );
    }

    private void move(
            double dx,
            double velocityY,
            double dz
    ) {

        momo.setDeltaMovement(
                new Vec3(
                        clamp(dx * 0.4, 0.15),
                        velocityY,
                        clamp(dz * 0.4, 0.15)
                )
        );
    }

    private double clamp(double value, double limit) {

        return Math.max(
                -limit,
                Math.min(limit, value)
        );
    }

    private boolean fail() {

        cancel();

        cooldown = 40;

        return false;
    }
}
package me.barbieloth.silentwars.momo.behavior;

import me.barbieloth.silentwars.entity.MomoEntity;

import momo.motion.MomoDirector;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class MomoBehavior {

    private static final int ROAM_RADIUS = 8;
    private static final int VERTICAL_RADIUS = 3;

    private static final double WALK_SPEED = 0.65;
    private static final double RUN_SPEED = 1.20;

    private static final double LOOK_DISTANCE = 6.0;

    private final MomoEntity momo;
    private final MomoDirector director;

    private BlockPos anchor;

    private int movementCooldown = 100;
    private int movementGrace;

    private boolean running;
    private boolean paused;

    private double previousX;
    private double previousZ;

    public MomoBehavior(MomoEntity momo) {

        this.momo = momo;

        this.director = new MomoDirector(
                momo.getRandom().nextLong()
        );
    }

    public void beforeTick(boolean blocked) {

        previousX = momo.getX();
        previousZ = momo.getZ();

        if (anchor == null) {
            anchor = momo.blockPosition();
        }

        if (blocked) {

            pause();

            return;
        }

        paused = false;

        if (!momo.getNavigation().isDone()) {

            momo.setLookingAtOwner(false);

            return;
        }

        running = false;

        updateLook();

        if (movementCooldown > 0) {

            movementCooldown--;

            return;
        }

        if (director.current().clip()
                != MomoDirector.Clip.IDLE) {

            return;
        }

        if (!momo.onGround()) {
            return;
        }

        startRandomMovement();

        resetMovementCooldown();
    }

    public void afterTick() {

        if (paused) {
            return;
        }

        for (MomoDirector.Layer layer
                : MomoDirector.Layer.values()) {

            director.setVisible(
                    layer,
                    momo.isLayerVisible(layer)
            );
        }

        double dx = momo.getX() - previousX;
        double dz = momo.getZ() - previousZ;

        double movement = dx * dx + dz * dz;

        if (movement > 0.0004) {

            movementGrace = 3;

        } else if (movementGrace > 0) {

            movementGrace--;
        }

        MomoDirector.Clip base =
                MomoDirector.Clip.IDLE;

        if (momo.isInWater()) {

            base = MomoDirector.Clip.SWIM;

        } else if (!momo.onGround()
                && momo.getDeltaMovement().y < -0.1) {

            base = MomoDirector.Clip.FALL;

        } else if (movementGrace > 0) {

            base = running
                    ? MomoDirector.Clip.RUN
                    : MomoDirector.Clip.WALK;
        }

        MomoDirector.Cue cue =
                director.update(base);

        momo.setAutomaticAnimation(cue.clip());
    }

    private void startRandomMovement() {

        if (!(momo.level() instanceof ServerLevel level)) {
            return;
        }

        if (!isInsideArea(momo.blockPosition())) {
            anchor = momo.blockPosition();
        }

        Vec3 destination = LandRandomPos.getPos(
                momo,
                6,
                2,
                pos -> isInsideArea(pos)
                        ? 0.0
                        : Double.NEGATIVE_INFINITY
        );

        if (destination == null) {
            return;
        }

        BlockPos target = BlockPos.containing(
                destination.x,
                destination.y,
                destination.z
        );

        if (!level.hasChunkAt(target)
                || !isInsideArea(target)) {

            return;
        }

        Path path = momo.getNavigation()
                .createPath(target, 0);

        if (path == null
                || !path.canReach()
                || !isPathInsideArea(path)) {

            return;
        }

        boolean shouldRun =
                momo.getRandom().nextInt(5) == 0;

        double speed = shouldRun
                ? RUN_SPEED
                : WALK_SPEED;

        if (momo.getNavigation().moveTo(path, speed)) {

            running = shouldRun;

            momo.setLookingAtOwner(false);
        }
    }

    private boolean isPathInsideArea(Path path) {

        for (int i = 0; i < path.getNodeCount(); i++) {

            BlockPos pos = path.getNode(i)
                    .asBlockPos();

            if (!isInsideArea(pos)) {
                return false;
            }
        }

        return true;
    }

    private boolean isInsideArea(BlockPos pos) {

        if (anchor == null) {
            return false;
        }

        double dx = pos.getX() - anchor.getX();
        double dz = pos.getZ() - anchor.getZ();

        int dy = pos.getY() - anchor.getY();

        return dx * dx + dz * dz
                <= ROAM_RADIUS * ROAM_RADIUS
                && Math.abs(dy) <= VERTICAL_RADIUS;
    }

    private void updateLook() {

        if (!(momo.level() instanceof ServerLevel level)
                || momo.getIdentity() == null
                || momo.getAnimationIndex()
                != MomoDirector.Clip.IDLE.ordinal()) {

            momo.setLookingAtOwner(false);

            return;
        }

        ServerPlayer owner = level.getServer()
                .getPlayerList()
                .getPlayer(
                        momo.getIdentity().ownerId()
                );

        if (owner == null
                || owner.level() != level
                || !owner.isAlive()
                || owner.isSpectator()
                || momo.distanceToSqr(owner)
                > LOOK_DISTANCE * LOOK_DISTANCE
                || !momo.hasLineOfSight(owner)) {

            momo.setLookingAtOwner(false);

            return;
        }

        momo.getLookControl().setLookAt(
                owner,
                12.0F,
                30.0F
        );

        momo.setLookingAtOwner(true);
    }

    private void resetMovementCooldown() {

        movementCooldown =
                100 + momo.getRandom().nextInt(141);
    }

    public void pause() {

        momo.getNavigation().stop();

        momo.setLookingAtOwner(false);

        running = false;
        movementGrace = 0;
        movementCooldown = 80;

        if (!paused) {

            director.cancel();

            paused = true;
        }
    }
}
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
    private static final double FOLLOW_SPEED = 0.90;
    private static final double RUN_SPEED = 1.20;

    private static final double LOOK_DISTANCE = 6.0;

    private static final double FOLLOW_START = 4.0;
    private static final double FOLLOW_STOP = 2.5;
    private static final double FOLLOW_RUN = 8.0;
    private static final double FOLLOW_LIMIT = 32.0;

    private final MomoEntity momo;
    private final MomoDirector director;

    private MomoMode mode = MomoMode.WANDER;

    private BlockPos anchor;

    private int movementCooldown = 100;
    private int movementGrace;
    private int followCooldown;

    private boolean running;
    private boolean following;
    private boolean paused;

    private double previousX;
    private double previousZ;

    public MomoBehavior(MomoEntity momo) {

        this.momo = momo;

        this.director = new MomoDirector(
                momo.getRandom().nextLong()
        );
    }

    public MomoMode getMode() {
        return mode;
    }

    public void setMode(MomoMode newMode) {

        if (newMode == null) {
            return;
        }

        mode = newMode;

        anchor = null;

        pause();

        movementCooldown = 40;
    }

    public void beforeTick(boolean blocked) {

        previousX = momo.getX();
        previousZ = momo.getZ();

        if (blocked) {

            pause();

            return;
        }

        paused = false;

        switch (mode) {

            case FOLLOW -> tickFollow();

            case STAY -> tickStay();

            case SIT -> tickSit();

            case WANDER -> tickWander();
        }
    }

    private ServerPlayer getOwner() {

        if (!(momo.level() instanceof ServerLevel level)
                || momo.getIdentity() == null) {

            return null;
        }

        ServerPlayer owner = level.getServer()
                .getPlayerList()
                .getPlayer(
                        momo.getIdentity().ownerId()
                );

        if (owner == null
                || owner.level() != level
                || !owner.isAlive()
                || owner.isSpectator()) {

            return null;
        }

        return owner;
    }

    private void tickFollow() {

        ServerPlayer owner = getOwner();

        if (owner == null) {

            stopMovement();

            momo.setLookingAtOwner(false);

            return;
        }

        double distance = momo.distanceToSqr(owner);

        if (distance > FOLLOW_LIMIT * FOLLOW_LIMIT) {

            stopMovement();

            momo.setLookingAtOwner(false);

            return;
        }

        if (distance <= FOLLOW_STOP * FOLLOW_STOP) {

            stopMovement();

            updateLook();

            return;
        }

        if (!following
                && distance <= FOLLOW_START * FOLLOW_START) {

            stopMovement();

            updateLook();

            return;
        }

        following = true;

        momo.setLookingAtOwner(false);

        if (followCooldown > 0) {

            followCooldown--;

            return;
        }

        followCooldown = 10;

        running =
                distance > FOLLOW_RUN * FOLLOW_RUN;

        double speed = running
                ? RUN_SPEED
                : FOLLOW_SPEED;

        if (!momo.getNavigation().moveTo(owner, speed)) {

            momo.getNavigation().stop();

            running = false;
        }
    }

    private void tickStay() {

        stopMovement();

        updateLook();
    }

    private void tickSit() {

        stopMovement();

        momo.setLookingAtOwner(false);
    }

    private void tickWander() {

        if (anchor == null) {

            anchor = momo.blockPosition();
        }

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

        } else if (mode == MomoMode.SIT
                && momo.onGround()) {

            base = MomoDirector.Clip.SIT;

        } else if (mode != MomoMode.STAY
                && mode != MomoMode.SIT
                && movementGrace > 0) {

            base = running
                    ? MomoDirector.Clip.RUN
                    : MomoDirector.Clip.WALK;
        }

        MomoDirector.Cue cue =
                director.update(base);

        momo.setAutomaticAnimation(
                cue.clip()
        );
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

        if (momo.getAnimationIndex()
                != MomoDirector.Clip.IDLE.ordinal()) {

            momo.setLookingAtOwner(false);

            return;
        }

        ServerPlayer owner = getOwner();

        if (owner == null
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

    private void stopMovement() {

        momo.getNavigation().stop();

        running = false;
        following = false;
        followCooldown = 0;
        movementGrace = 0;
    }

    public void pause() {

        stopMovement();

        momo.setLookingAtOwner(false);

        movementCooldown = 80;

        if (!paused) {

            director.cancel();

            paused = true;
        }

        momo.setAutomaticAnimation(
                mode == MomoMode.SIT
                        && momo.onGround()
                        ? MomoDirector.Clip.SIT
                        : MomoDirector.Clip.IDLE
        );
    }
}
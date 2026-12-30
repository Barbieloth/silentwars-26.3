package me.barbieloth.silentwars.momo.behavior;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.momo.MomoRadio;

import momo.motion.MomoDirector;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.GlobalPos;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoWear;

public final class MomoBehavior {

    private static final int VERTICAL_RADIUS = 3;

    private static final double WALK_SPEED = 0.65;
    private static final double FOLLOW_SPEED = 0.90;
    private static final double RUN_SPEED = 1.20;

    private static final double LOOK_DISTANCE = 6.0;

    private static final double FOLLOW_START = 4.0;
    private static final double FOLLOW_STOP = 2.5;
    private static final double FOLLOW_RUN = 8.0;
    private static final double FOLLOW_LIMIT = 32.0;
    public static final double HOME_RETURN_LIMIT = 32.0;

    private MomoHomeSettings homeSettings =
            MomoHomeSettings.DEFAULT;

    private int homeCooldown;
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
    private final MomoDoorController doors;
    private final MomoLadderController ladder;

    private double previousY;

    private int airTicks;

    public MomoBehavior(MomoEntity momo) {

        this.momo = momo;

        this.director = new MomoDirector(
                momo.getRandom().nextLong()
        );

        this.doors = new MomoDoorController(momo);
        this.ladder = new MomoLadderController(momo);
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
        previousY = momo.getY();
        previousZ = momo.getZ();

        if (blocked) {

            pause();

            doors.tick(false);

            return;
        }

        paused = false;

        if (momo.mind().seekCharge()) {
            running = false;
            following = false;
            momo.setLookingAtOwner(false);
            doors.tick(true);
            return;
        }

        if (momo.work().active()) {
            running = false;
            following = false;
            momo.setLookingAtOwner(false);
            momo.work().tick(getOwner());
            doors.tick(true);
            return;
        }

        switch (mode) {

            case FOLLOW -> tickFollow();

            case STAY -> tickStay();

            case SIT -> tickSit();

            case WANDER -> tickWander();

            case RETURN_HOME -> tickReturnHome();
        }

        doors.tick(true);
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

        double detectionRange =
                FOLLOW_LIMIT * momo.maintenance()
                        .getPartEfficiency(MomoPart.LEFT_ARM);

        double distance = momo.distanceToSqr(owner);

        if (distance > detectionRange * detectionRange) {
            momo.setLookingAtOwner(false);
            if (!MomoRadio.authorized(owner, momo)) {
                stopMovement();
            } else if (followCooldown > 0) {
                followCooldown--;
            } else {
                following = MomoRadio.approach(owner, momo, RUN_SPEED);
                running = following;
                followCooldown = 19;
            }
            return;
        }

        if (ladder.tick(owner.blockPosition())) {

            following = true;
            running = false;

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

        followCooldown = MomoWear.reactionTicks(
                10,
                momo.maintenance().getPartEfficiency(MomoPart.HEAD)
        );

        running = distance > FOLLOW_RUN * FOLLOW_RUN;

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

        BlockPos home = getHomeInCurrentDimension();

        if (homeSettings.location().isPresent()
                && home == null) {

            stopMovement();

            updateLook();

            return;
        }

        if (home != null) {

            anchor = home;

        } else if (anchor == null) {

            anchor = momo.blockPosition();
        }

        if (home != null
                && !isInsideArea(momo.blockPosition())) {

            navigateHome(false);

            return;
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
        double dy = momo.getY() - previousY;
        double dz = momo.getZ() - previousZ;

        double movement = dx * dx + dz * dz;

        if (movement > 0.0004) {

            movementGrace = 3;

        } else if (movementGrace > 0) {

            movementGrace--;
        }

        boolean inWater = momo.isInWater();

        boolean climbing =
                momo.onClimbable() || ladder.isClimbing();

        if (!momo.onGround()
                && !inWater
                && !climbing) {

            if (airTicks == 0) {

                director.cancel();
            }

            airTicks++;

            momo.setAutomaticAnimation(
                    dy > 0.015
                            ? MomoDirector.Clip.JUMP
                            : MomoDirector.Clip.FALL
            );

            return;
        }

        boolean landed =
                airTicks >= 3
                        && momo.onGround()
                        && !inWater
                        && !climbing;

        airTicks = 0;

        if (landed) {

            director.play(MomoDirector.Clip.LAND);
        }

        MomoDirector.Clip base =
                MomoDirector.Clip.IDLE;

        if (inWater) {

            base = MomoDirector.Clip.SWIM;

        } else if (climbing) {

            base = MomoDirector.Clip.WALK;

        } else if (momo.mind().returning() || momo.work().active()) {
            base = movementGrace > 0 ? MomoDirector.Clip.WALK : MomoDirector.Clip.IDLE;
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

        MomoDirector.Cue cue = director.update(base);

        momo.setAutomaticAnimation(
                cue.clip()
        );
    }

    private void startRandomMovement() {

        if (!(momo.level() instanceof ServerLevel level)) {
            return;
        }

        if (!isInsideArea(momo.blockPosition())) {

            if (homeSettings.location().isPresent()) {

                return;
            }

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

        int radius = homeSettings.radius();

        return dx * dx + dz * dz
                <= radius * radius
                && Math.abs(dy) <= VERTICAL_RADIUS;
    }

    private void updateLook() {

        if (momo.getAnimationIndex()
                != MomoDirector.Clip.IDLE.ordinal()) {

            momo.setLookingAtOwner(false);

            return;
        }

        ServerPlayer owner = getOwner();

        double detectionRange =
                LOOK_DISTANCE * momo.maintenance()
                        .getPartEfficiency(MomoPart.LEFT_ARM);

        if (owner == null
                || momo.distanceToSqr(owner)
                > detectionRange * detectionRange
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

        int base = 100 + momo.getRandom().nextInt(141);

        movementCooldown = MomoWear.reactionTicks(
                base,
                momo.maintenance().getPartEfficiency(MomoPart.HEAD)
        );
    }
    private void stopMovement() {

        momo.getNavigation().stop();

        ladder.cancel();

        running = false;
        following = false;

        followCooldown = 0;
        movementGrace = 0;
    }

    public void pause() {

        homeCooldown = 0;
        airTicks = 0;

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
    public MomoHomeSettings getHomeSettings() {

        return homeSettings;
    }

    public void setHomeSettings(
            MomoHomeSettings settings
    ) {

        if (settings == null) {
            return;
        }

        homeSettings = settings;

        anchor = null;

        pause();
    }

    public BlockPos getHomeInCurrentDimension() {

        GlobalPos home =
                homeSettings.location().orElse(null);

        if (home == null
                || !home.dimension().equals(
                momo.level().dimension()
        )) {

            return null;
        }

        return home.pos();
    }

    public double getHomeDistanceSqr() {

        BlockPos home = getHomeInCurrentDimension();

        if (home == null) {

            return Double.POSITIVE_INFINITY;
        }

        return momo.distanceToSqr(
                home.getX() + 0.5,
                home.getY(),
                home.getZ() + 0.5
        );
    }

    public boolean canReturnHome() {

        return getHomeInCurrentDimension() != null
                && getHomeDistanceSqr()
                <= HOME_RETURN_LIMIT * HOME_RETURN_LIMIT;
    }
    private void tickReturnHome() {

        navigateHome(true);
    }

    private void navigateHome(boolean stayAfterArrival) {

        if (!(momo.level() instanceof ServerLevel level)) {
            return;
        }

        BlockPos home = getHomeInCurrentDimension();

        if (home == null) {

            stopMovement();

            momo.setLookingAtOwner(false);

            return;
        }

        double distance = getHomeDistanceSqr();

        if (distance > HOME_RETURN_LIMIT * HOME_RETURN_LIMIT
                || !level.hasChunkAt(home)) {

            stopMovement();

            return;
        }

        if ((distance > 1.0 || ladder.isActive())
                && ladder.tick(home)) {

            running = false;

            momo.setLookingAtOwner(false);

            return;
        }

        if (distance <= 1.0) {

            stopMovement();

            homeCooldown = 0;

            if (stayAfterArrival) {

                setMode(MomoMode.STAY);
            }

            return;
        }

        momo.setLookingAtOwner(false);

        if (!momo.getNavigation().isDone()) {
            return;
        }

        if (homeCooldown > 0) {

            homeCooldown--;

            return;
        }

        homeCooldown = 40;

        Path path = momo.getNavigation()
                .createPath(home, 0);

        if (path == null || !path.canReach()) {

            stopMovement();

            return;
        }

        boolean shouldRun = distance > 64;

        boolean success = momo.getNavigation().moveTo(
                path,
                shouldRun
                        ? RUN_SPEED
                        : FOLLOW_SPEED
        );

        running = success && shouldRun;
    }
}

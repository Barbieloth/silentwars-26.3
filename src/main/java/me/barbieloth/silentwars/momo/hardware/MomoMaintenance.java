package me.barbieloth.silentwars.momo.hardware;

import me.barbieloth.silentwars.blocks.MomoServiceBedBlock;
import me.barbieloth.silentwars.entity.MomoEntity;

import momo.motion.MomoDirector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import net.minecraft.world.entity.player.Player;

public final class MomoMaintenance {

    private static final int CHARGE_RATE = 25;

    private final MomoEntity momo;

    private int energy = MomoHardware.CAPACITY;
    private int clock;

    private GlobalPos dock;

    private final SimpleContainer parts =
            new SimpleContainer(6) {

                @Override
                public void setChanged() {

                    super.setChanged();

                    if (getItem(0).isEmpty()) {

                        energy = 0;
                    }
                }
            };

    public MomoMaintenance(MomoEntity momo) {

        this.momo = momo;

        restore(MomoHardware.DEFAULT);
    }

    public SimpleContainer getParts() {

        return parts;
    }

    public int getEnergy() {

        return energy;
    }

    public int getPercent() {

        return energy / 100;
    }

    public int getInstalledMask() {

        int mask = 0;

        for (int i = 0; i < parts.getContainerSize(); i++) {

            if (MomoPart.values()[i].accepts(
                    parts.getItem(i)
            )) {

                mask |= 1 << i;
            }
        }

        return mask;
    }

    public boolean hasPower() {

        return energy > 0
                && getInstalledMask()
                == MomoHardware.ALL_PARTS;
    }

    public MomoHardware snapshot() {

        return new MomoHardware(
                energy,
                getInstalledMask()
        );
    }

    public void restore(MomoHardware hardware) {

        for (MomoPart part : MomoPart.values()) {

            int i = part.ordinal();

            parts.setItem(
                    i,
                    (hardware.installedMask() & (1 << i)) != 0
                            ? part.createStack()
                            : ItemStack.EMPTY
            );
        }

        energy = hardware.energy();
    }

    public boolean isDockedAt(BlockPos pos) {

        return dock != null
                && dock.dimension().equals(
                momo.level().dimension()
        )
                && dock.pos().equals(pos);
    }

    public boolean dock(
            ServerPlayer player,
            BlockPos head
    ) {

        if (!(momo.level() instanceof ServerLevel level)
                || player.level() != level
                || !momo.canAdminister(player)
                || !momo.isAlive()
                || momo.isServicing()
                || momo.isShuttingDown()
                || momo.isTransferPending()
                || momo.isPassenger()
                || momo.isVehicle()
                || player.distanceToSqr(momo) > 64
                || !MomoServiceBedBlock.isComplete(level, head)) {

            return false;
        }

        Direction facing = level.getBlockState(head)
                .getValue(MomoServiceBedBlock.FACING);

        Vec3 center =
                MomoServiceBedBlock.getCenter(
                        head,
                        facing
                );

        if (momo.distanceToSqr(
                center.x,
                center.y,
                center.z
        ) > 36) {

            return false;
        }

        AABB area =
                MomoServiceBedBlock.getServiceArea(
                        head,
                        facing
                );

        if (!MomoServiceBedBlock.hasClearance(
                level,
                head,
                facing,
                momo
        )
                || !level.getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> entity != momo
                        && entity.isAlive()
        ).isEmpty()) {

            return false;
        }

        dock = new GlobalPos(
                level.dimension(),
                head.immutable()
        );

        momo.prepareMaintenance();

        momo.setServicePanels(0);

        momo.setNoAi(true);
        momo.setNoGravity(true);
        momo.noPhysics = true;
        pinToBed(level);

        return true;
    }

    private boolean hasBed(ServerLevel level) {

        return dock != null
                && dock.dimension().equals(
                level.dimension()
        )
                && MomoServiceBedBlock.isComplete(
                level,
                dock.pos()
        );
    }

    private void pinToBed(ServerLevel level) {

        if (!hasBed(level)) {
            return;
        }

        Direction facing =
                level.getBlockState(dock.pos())
                        .getValue(MomoServiceBedBlock.FACING);

        Vec3 center =
                MomoServiceBedBlock.getCenter(
                        dock.pos(),
                        facing
                );

        float rotation =
                facing.getOpposite().toYRot();

        momo.setYRot(rotation);
        momo.setYHeadRot(rotation);
        momo.setYBodyRot(rotation);
        momo.setXRot(0);

        momo.setPos(
                center.x,
                center.y,
                center.z
        );

        momo.setDeltaMovement(Vec3.ZERO);
    }

    public void tick() {

        if (!(momo.level() instanceof ServerLevel level)) {
            return;
        }

        clock++;

        boolean updateEnergy = clock >= 20;

        if (updateEnergy) {

            clock = 0;
        }

        if (momo.isServicing()) {

            momo.setNoAi(true);

            boolean validBed = hasBed(level);
            momo.noPhysics = validBed;
            momo.setNoGravity(validBed);

            if (validBed) {

                pinToBed(level);

                if (updateEnergy
                        && (getInstalledMask() & 1) != 0
                        && (getInstalledMask() & 32) != 0
                        && (momo.getServicePanels() & 33) == 0) {

                    energy = Math.min(
                            MomoHardware.CAPACITY,
                            energy + CHARGE_RATE
                    );
                }
            }

            return;
        }

        if (updateEnergy && hasPower()) {

            energy = Math.max(
                    0,
                    energy - getConsumption()
            );
        }

        if (!hasPower()) {

            momo.setNoAi(true);

            momo.enterLowPowerState();

        } else {

            momo.setNoAi(false);
        }
    }

    private int getConsumption() {

        int animation = momo.getAnimationIndex();

        if (animation == MomoDirector.Clip.RUN.ordinal()) {
            return 5;
        }

        if (animation == MomoDirector.Clip.WALK.ordinal()
                || animation == MomoDirector.Clip.SWIM.ordinal()) {

            return 3;
        }

        return 1;
    }

    public boolean togglePanel(
            ServerPlayer player,
            int index
    ) {

        if (!momo.isServicing()
                || !canService(player)
                || player.level() != momo.level()
                || player.distanceToSqr(momo) > 64
                || index < 0
                || index >= 6) {

            return false;
        }

        momo.setServicePanels(
                momo.getServicePanels() ^ (1 << index)
        );

        return true;
    }

    public boolean canWake() {

        return momo.isServicing()
                && momo.getServicePanels() == 0
                && getInstalledMask() == MomoHardware.ALL_PARTS
                && energy >= 100;
    }

    public boolean wake(ServerPlayer player) {

        if (!(momo.level() instanceof ServerLevel level)
                || !canService(player)
                || player.level() != level
                || player.distanceToSqr(momo) > 64
                || !canWake()) {

            return false;
        }

        BlockPos exit = findExit(level);

        if (exit == null) {

            player.sendOverlayMessage(
                    net.minecraft.network.chat.Component.translatable(
                            "message.silentwars.momo_service_unavailable"
                    )
            );

            return false;
        }

        dock = null;
        momo.noPhysics = false;
        momo.setNoGravity(false);

        momo.setPos(
                exit.getX() + 0.5,
                exit.getY(),
                exit.getZ() + 0.5
        );

        momo.setServicePanels(-1);

        momo.setNoAi(false);

        momo.playAnimation(
                MomoDirector.Clip.BOOT_UP.ordinal()
        );

        return true;
    }

    private BlockPos findExit(ServerLevel level) {

        BlockPos origin = dock == null
                ? momo.blockPosition()
                : dock.pos();

        for (int dy : new int[]{0, 1, -1}) {

            for (int radius = 1; radius <= 3; radius++) {

                for (int x = -radius; x <= radius; x++) {

                    for (int z = -radius; z <= radius; z++) {

                        if (Math.max(Math.abs(x), Math.abs(z)) != radius) {

                            continue;
                        }

                        BlockPos pos = origin.offset(x, dy, z);

                        if (!level.hasChunkAt(pos)) {

                            continue;
                        }

                        BlockPos below = pos.below();

                        if (!level.getBlockState(pos).isAir()
                                || !level.getBlockState(pos.above()).isAir()
                                || !level.getBlockState(below).isFaceSturdy(
                                level,
                                below,
                                Direction.UP
                        )) {

                            continue;
                        }

                        AABB bounds = new AABB(
                                pos.getX() + 0.2,
                                pos.getY(),
                                pos.getZ() + 0.2,

                                pos.getX() + 0.8,
                                pos.getY() + 1.85,
                                pos.getZ() + 0.8
                        );

                        if (level.noCollision(momo, bounds)
                                && level.getEntitiesOfClass(
                                LivingEntity.class,
                                bounds,
                                entity -> entity != momo
                                        && entity.isAlive()
                        ).isEmpty()) {

                            return pos;
                        }
                    }
                }
            }
        }

        return null;
    }

    public void save(ValueOutput output) {

        output.store(
                "momo_hardware",
                MomoHardware.CODEC,
                snapshot()
        );

        output.storeNullable(
                "momo_service_dock",
                GlobalPos.CODEC,
                dock
        );

        output.putInt(
                "momo_service_panels",
                momo.getServicePanels()
        );
    }

    public void load(ValueInput input) {

        restore(
                input.read(
                        "momo_hardware",
                        MomoHardware.CODEC
                ).orElse(MomoHardware.DEFAULT)
        );

        dock = input.read(
                "momo_service_dock",
                GlobalPos.CODEC
        ).orElse(null);

        if (dock != null) {

            momo.prepareMaintenance();

            momo.setServicePanels(
                    input.getIntOr(
                            "momo_service_panels",
                            0
                    ) & 63
            );

            momo.setNoAi(true);
            boolean validBed =
                    momo.level() instanceof ServerLevel level
                            && hasBed(level);

            momo.noPhysics = validBed;

            momo.setNoGravity(validBed);
        } else {

            momo.setServicePanels(-1);
        }
    }
    public boolean canService(Player player) {

        if (!(player instanceof ServerPlayer)
                || !momo.isOwner(player)) {

            return false;
        }

        if (momo.canAdminister(player)) {

            return true;
        }

        var inventory = player.getInventory();

        for (int i = 0; i < inventory.getContainerSize(); i++) {

            if (momo.isAccessKey(inventory.getItem(i))) {

                return true;
            }
        }

        return player.containerMenu instanceof MomoServiceMenu menu
                && menu.isFor(momo)
                && momo.isAccessKey(menu.getCarried());
    }
}
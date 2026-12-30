package me.barbieloth.silentwars.momo.hardware;

import me.barbieloth.silentwars.blocks.MomoServiceBedBlock;
import me.barbieloth.silentwars.config.ServerConfig;
import me.barbieloth.silentwars.entity.MomoEntity;

import momo.motion.MomoDirector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import net.minecraft.world.entity.player.Player;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class MomoMaintenance {

    private static final int CHARGE_RATE = 25;
    public static final int REPAIR_WEAR = MomoWear.MAX / 4;
    public static final int REPAIR_HEALTH = 4;
    private static final double PROJECTILE_MULTIPLIER = 1.5;
    private static final int EXPLOSION_PARTS = 3;

    private final MomoEntity momo;

    private int energy = MomoHardware.CAPACITY;
    private int clock;
    private int powerRemainder;
    private final int[] wearRemainder = new int[MomoHardware.PART_COUNT];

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

        return MomoWear.chargePercent(
                energy,
                getCapacity()
        );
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
                && getInstalledMask() == MomoHardware.ALL_PARTS
                && getBrokenMask() == 0;
    }

    public MomoHardware snapshot() {

        List<Integer> wear = new ArrayList<>();
        List<MomoGeneration> tiers = new ArrayList<>();

        for (int i = 0; i < MomoHardware.PART_COUNT; i++) {

            wear.add(getWear(i));
            tiers.add(MomoPart.generation(parts.getItem(i)));
        }

        return new MomoHardware(
                energy,
                getInstalledMask(),
                wear,
                tiers
        );
    }

    public void restore(MomoHardware hardware) {

        for (MomoPart part : MomoPart.values()) {

            int index = part.ordinal();

            boolean installed =
                    (hardware.installedMask() & (1 << index)) != 0;

            parts.setItem(
                    index,
                    installed
                            ? part.createStack(hardware.generations().get(index), hardware.getWear(index))
                            : ItemStack.EMPTY
            );
        }

        energy = Math.min(
                hardware.energy(),
                getCapacity()
        );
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

        energy = Math.min(
                energy,
                getCapacity()
        );

        updateMovementWear();

        if (momo.isServicing()) {

            momo.setNoAi(true);

            boolean validBed = hasBed(level);

            momo.noPhysics = validBed;

            momo.setNoGravity(validBed);

            if (validBed) {

                pinToBed(level);

                int mask = getInstalledMask();

                int broken = getBrokenMask();

                if (updateEnergy
                        && (mask & 33) == 33
                        && (broken & 33) == 0
                        && (momo.getServicePanels() & 33) == 0) {

                    energy = Math.min(
                            getCapacity(),
                            energy + getChargeRate()
                    );
                }
            }

            return;
        }

        if (updateEnergy && momo.mind().docked()
                && (getInstalledMask() & 33) == 33 && (getBrokenMask() & 33) == 0) {
            boolean depleted = energy == 0;
            energy = Math.min(getCapacity(), energy + getChargeRate() * 4);
            if (depleted && hasPower() && !momo.isShuttingDown()) {
                momo.playAnimation(MomoDirector.Clip.BOOT_UP.ordinal());
            }
        } else if (updateEnergy && hasPower()) {

            energy = Math.max(
                    0,
                    energy - getConsumption()
            );

            updateWear();
        }

        if (!hasPower()) {

            powerDown();

        } else {

            momo.setNoAi(false);
        }
    }

    public int getChargeRate() {

        var module = parts.getItem(MomoPart.RIGHT_LEG.ordinal());
        return (int) Math.round(CHARGE_RATE * MomoPart.generation(module).multiplier());
    }

    private int getConsumption() {

        int animation = momo.getAnimationIndex();

        int base = 1;

        if (animation == MomoDirector.Clip.RUN.ordinal()) {

            base = 5;

        } else if (
                animation == MomoDirector.Clip.WALK.ordinal()
                        || animation == MomoDirector.Clip.SWIM.ordinal()
        ) {

            base = 3;
        }

        int saving = 0;
        for (int i = 0; i < MomoHardware.PART_COUNT; i++) {

            saving += MomoPart.generation(parts.getItem(i)).powerSaving;
        }

        int cost = MomoWear.powerConsumption(
                base,
                getWear(MomoPart.RIGHT_LEG.ordinal())
        );

        // Carry hundredths so even the idle cost of one unit can benefit.
        powerRemainder += cost * (100 - saving);
        int consumed = powerRemainder / 100;
        powerRemainder %= 100;
        return consumed;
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

    public boolean atServiceBed() {

        return momo.level() instanceof ServerLevel level
                && momo.isServicing() && hasBed(level)
                && momo.blockPosition().closerThan(dock.pos(), 2.0);
    }

    public boolean repairComponent(MomoPart part) {

        int index = part.ordinal();
        ItemStack stack = parts.getItem(index);
        int wear = MomoPart.getWear(stack);

        if (!atServiceBed() || (momo.getServicePanels() & (1 << index)) == 0
                || !part.accepts(stack) || wear == 0) {

            return false;
        }

        MomoPart.setWear(stack, wear - REPAIR_WEAR);
        wearRemainder[index] = 0;
        finishWearUpdate();
        updateMovementWear();
        return true;
    }

    public boolean repairBody() {

        float before = momo.getHealth();
        if (!atServiceBed() || momo.getServicePanels() != 0
                || !momo.isAlive() || before >= momo.getMaxHealth()) {

            return false;
        }

        momo.heal(REPAIR_HEALTH);
        return momo.getHealth() > before;
    }

    public boolean canWake() {

        return momo.isServicing()
                && momo.getServicePanels() == 0
                && getInstalledMask() == MomoHardware.ALL_PARTS
                && getBrokenMask() == 0
                && getPercent() >= 1;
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
    public int getWear(int index) {

        return MomoPart.getWear(parts.getItem(index));
    }

    public int getBrokenMask() {

        int mask = 0;

        for (int i = 0; i < parts.getContainerSize(); i++) {

            if (MomoPart.isBroken(parts.getItem(i))) {

                mask |= 1 << i;
            }
        }

        return mask;
    }

    public double getPartEfficiency(MomoPart part) {

        ItemStack stack = parts.getItem(part.ordinal());

        if (!part.accepts(stack)) {

            return 0;
        }

        return MomoPart.generation(stack).multiplier() * MomoWear.efficiency(
                MomoPart.getWear(stack)
        );
    }

    public int getCapacity() {

        ItemStack battery = parts.getItem(
                MomoPart.CHEST.ordinal()
        );

        if (!MomoPart.CHEST.accepts(battery)) {

            return 0;
        }

        return MomoPart.generation(battery).batteryCapacity(
                MomoPart.getWear(battery)
        );
    }

    private void powerDown() {

        momo.setNoAi(true);
        momo.enterLowPowerState();
    }

    public void applyDamageWear(DamageSource source, float healthLost) {

        if (!(momo.level() instanceof ServerLevel) || healthLost <= 0) {

            return;
        }

        int rate = ServerConfig.value(
                ServerConfig.MOMO_DAMAGE_WEAR_PER_HEALTH_POINT
        );

        if (rate == 0) {

            return;
        }

        int targets = getInstalledMask() & ~getBrokenMask();
        double wear = (double) healthLost * rate;

        if (source.is(DamageTypeTags.IS_EXPLOSION)) {

            targets = randomTargets(targets, EXPLOSION_PARTS);

        } else if (source.is(DamageTypeTags.IS_FALL)) {

            // The right leg contains the power module.
            targets &= (1 << MomoPart.LEFT_LEG.ordinal())
                    | (1 << MomoPart.RIGHT_LEG.ordinal())
                    | (1 << MomoPart.CHEST.ordinal());

        } else if (source.is(DamageTypeTags.IS_FIRE)) {

            targets &= (1 << MomoPart.RIGHT_LEG.ordinal())
                    | (1 << MomoPart.CHEST.ordinal());

        } else {

            targets = randomTargets(targets, 1);

            if (source.is(DamageTypeTags.IS_PROJECTILE)) {

                wear *= PROJECTILE_MULTIPLIER;
            }
        }

        if (targets == 0) {

            return;
        }

        for (MomoPart part : MomoPart.values()) {

            if ((targets & (1 << part.ordinal())) != 0) {

                var tier = MomoPart.generation(parts.getItem(part.ordinal()));
                int amount = (int) Math.min(MomoWear.MAX, Math.round(wear * tier.damageWear / 100.0));
                applyWear(part, amount);
            }
        }

        finishWearUpdate();

        if (!momo.isServicing() && !hasPower()) {

            powerDown();
        }
    }

    private int randomTargets(int available, int count) {

        List<Integer> candidates = new ArrayList<>(MomoHardware.PART_COUNT);

        for (MomoPart part : MomoPart.values()) {

            int bit = 1 << part.ordinal();

            if ((available & bit) != 0) {

                candidates.add(bit);
            }
        }

        int result = 0;

        while (!candidates.isEmpty() && count-- > 0) {

            int index = momo.getRandom().nextInt(candidates.size());
            result |= candidates.remove(index);
        }

        return result;
    }

    private void wearPart(MomoPart part, int amount) {

        int index = part.ordinal();
        var tier = MomoPart.generation(parts.getItem(index));
        wearRemainder[index] += amount * tier.operatingWear;
        applyWear(part, wearRemainder[index] / 100);
        wearRemainder[index] %= 100;
    }

    private void applyWear(MomoPart part, int amount) {

        if (amount == 0) {

            return;
        }

        ItemStack stack = parts.getItem(part.ordinal());

        if (!part.accepts(stack)) {

            return;
        }

        int before = MomoPart.getWear(stack);
        int after = MomoWear.advance(before, amount);

        MomoPart.setWear(stack, after);

        boolean critical = before < MomoWear.CRITICAL && after >= MomoWear.CRITICAL;
        boolean failed = before < MomoWear.MAX && after == MomoWear.MAX;

        if ((!critical && !failed)
                || !momo.hasOwner()
                || !(momo.level() instanceof ServerLevel level)) {

            return;
        }

        ServerPlayer owner = level.getServer().getPlayerList()
                .getPlayer(momo.getIdentity().ownerId());

        if (owner != null) {

            owner.sendSystemMessage(Component.translatable(
                    failed
                            ? "message.silentwars.momo_part_failed"
                            : "message.silentwars.momo_part_critical",
                    stack.getHoverName(),
                    Component.translatable(part.translationKey())
            ));
        }
    }

    private void updateWear() {

        int animation = momo.getAnimationIndex();

        boolean running =
                animation == MomoDirector.Clip.RUN.ordinal();

        boolean moving = running
                || animation == MomoDirector.Clip.WALK.ordinal()
                || animation == MomoDirector.Clip.SWIM.ordinal();

        wearPart(
                MomoPart.CHEST,
                running ? 2 : 1
        );

        wearPart(
                MomoPart.HEAD,
                running ? 2 : 1
        );

        wearPart(
                MomoPart.LEFT_ARM,
                1
        );

        wearPart(
                MomoPart.RIGHT_LEG,
                running ? 2 : 1
        );

        if (moving) {

            wearPart(
                    MomoPart.RIGHT_ARM,
                    running ? 2 : 1
            );

            wearPart(
                    MomoPart.LEFT_LEG,
                    running ? 4 : 2
            );
        }

        finishWearUpdate();
    }

    private void finishWearUpdate() {

        parts.setChanged();

        energy = Math.min(energy, getCapacity());
    }

    private void updateMovementWear() {

        var attribute = momo.getAttribute(
                Attributes.MOVEMENT_SPEED
        );

        if (attribute == null) {

            return;
        }

        // Split the upgrade bonus across the two servos, preserving Mk I speed.
        double arm = MomoPart.generation(parts.getItem(MomoPart.RIGHT_ARM.ordinal())).multiplier();
        double leg = MomoPart.generation(parts.getItem(MomoPart.LEFT_LEG.ordinal())).multiplier();
        double speed = MomoPart.LEFT_LEG.accepts(parts.getItem(MomoPart.LEFT_LEG.ordinal()))
                ? 0.25 * (arm + leg) / 2 * MomoWear.efficiency(getWear(MomoPart.LEFT_LEG.ordinal()))
                : 0;

        if (attribute.getBaseValue() != speed) {

            attribute.setBaseValue(speed);
        }
    }
}

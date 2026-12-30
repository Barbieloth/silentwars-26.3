package me.barbieloth.silentwars.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;

import me.barbieloth.silentwars.menu.MomoMenu;
import me.barbieloth.silentwars.menu.MomoCargoMenu;
import me.barbieloth.silentwars.menu.MomoRemoteMenu;
import me.barbieloth.silentwars.momo.MomoWork;
import net.minecraft.world.Containers;

import momo.motion.MomoDirector;
import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.items.MomoKeyItem;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import me.barbieloth.silentwars.momo.MomoStoredData;
import me.barbieloth.silentwars.momo.MomoMind;
import me.barbieloth.silentwars.momo.MomoMemory;
import me.barbieloth.silentwars.momo.MomoPowerService;
import me.barbieloth.silentwars.momo.behavior.MomoHomeSettings;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import me.barbieloth.silentwars.momo.behavior.MomoBehavior;
import me.barbieloth.silentwars.momo.behavior.MomoMode;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.pathfinder.PathType;
import me.barbieloth.silentwars.momo.hardware.MomoMaintenance;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class MomoEntity extends PathfinderMob implements GeoEntity {
    private static final int TRANSFER_DURATION = 20 * 120;

    private int transferTicks;
    private final MomoMind mind = new MomoMind(this);
    private final MomoWork work = new MomoWork(this);

    private int shutdownTicks;
    private static final String CONTROLLER = "momo_controller";
    private MomoIdentity identity;
    private static final MomoDirector.Clip[] CLIPS =
            MomoDirector.Clip.values();
    public static final int ALL_OUTFIT =
            (1 << MomoDirector.Layer.values().length) - 1;
    private static final EntityDataAccessor<Boolean> LOOKING_AT_OWNER =
            SynchedEntityData.defineId(
                    MomoEntity.class,
                    EntityDataSerializers.BOOLEAN
            );

    private final MomoBehavior behavior =
            new MomoBehavior(this);
    private static final EntityDataAccessor<Integer> OUTFIT_STATE =
            SynchedEntityData.defineId(
                    MomoEntity.class,
                    EntityDataSerializers.INT
            );
    private static final EntityDataAccessor<Integer> ANIMATION_STATE =
            SynchedEntityData.defineId(
                    MomoEntity.class,
                    EntityDataSerializers.INT
            );
    private static final EntityDataAccessor<Integer> SERVICE_PANELS =
            SynchedEntityData.defineId(
                    MomoEntity.class,
                    EntityDataSerializers.INT
            );

    private static final RawAnimation SERVICE_ANIMATION =
            RawAnimation.begin()
                    .thenLoop("animation.momo.service");

    private final MomoMaintenance maintenance =
            new MomoMaintenance(this);
    private static final RawAnimation[] ANIMATIONS =
            new RawAnimation[CLIPS.length];

    static {
        for (int i = 0; i < CLIPS.length; i++) {

            MomoDirector.Clip clip = CLIPS[i];

            ANIMATIONS[i] = switch (clip.mode) {

                case LOOP -> RawAnimation.begin()
                        .thenLoop(clip.animation);

                case ONCE -> RawAnimation.begin()
                        .thenPlay(clip.animation);

                case HOLD -> RawAnimation.begin()
                        .thenPlayAndHold(clip.animation);
            };
        }
    }

    private final AnimatableInstanceCache cache =
            GeckoLibUtil.createInstanceCache(this);

    private int remainingTicks;

    private int lastRenderedState = -1;

    public MomoEntity(
            EntityType<? extends PathfinderMob> type,
            Level level
    ) {
        super(type, level);

        setNoAi(false);
        setPersistenceRequired();

        getNavigation().setCanOpenDoors(true);
        getNavigation().setCanFloat(true);

        setPathfindingMalus(PathType.LAVA, -1.0F);

        setPathfindingMalus(PathType.FIRE, -1.0F);
        setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, -1.0F);

        setPathfindingMalus(PathType.DAMAGING, -1.0F);
        setPathfindingMalus(PathType.DAMAGING_IN_NEIGHBOR, -1.0F);

        setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, -1.0F);

        setPathfindingMalus(PathType.POWDER_SNOW, -1.0F);
        setPathfindingMalus(PathType.ON_TOP_OF_POWDER_SNOW, -1.0F);

        setPathfindingMalus(PathType.WATER, 8.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {

        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(
            SynchedEntityData.Builder builder
    ) {
        super.defineSynchedData(builder);
        builder.define(OUTFIT_STATE, ALL_OUTFIT);
        builder.define(
                ANIMATION_STATE,
                MomoDirector.Clip.IDLE.ordinal()
        );
        builder.define(
                LOOKING_AT_OWNER,
                false
        );
        builder.define(SERVICE_PANELS, -1);
    }

    public int getAnimationIndex() {

        int index = entityData.get(ANIMATION_STATE) & 63;

        return index < CLIPS.length
                ? index
                : MomoDirector.Clip.IDLE.ordinal();
    }

    public void playAnimation(int index) {

        if (level().isClientSide()
                || index < 0
                || index >= CLIPS.length
                || isServicing()
                || !maintenance.hasPower()) {

            return;
        }

        MomoDirector.Clip clip = CLIPS[index];

        behavior.pause();

        setAnimationState(index);

        if (clip == MomoDirector.Clip.IDLE) {

            remainingTicks = 0;

        } else if (clip.mode == MomoDirector.Mode.LOOP) {

            remainingTicks = Math.max(
                    100,
                    clip.ticks + clip.fadeTicks
            );

        } else {

            remainingTicks =
                    clip.ticks + clip.fadeTicks;
        }
    }

    @Override
    public void tick() {

        boolean server = !level().isClientSide();

        boolean blocked = true;

        if (server && isAlive()) {

            blocked = isBehaviorBlocked();

            behavior.beforeTick(blocked);
        }

        super.tick();
        if (isServicing()) {

            setBoundingBox(
                    makeBoundingBox(position())
            );
        }
        if (!server || !isAlive()) {
            return;
        }
        maintenance.tick();

        if (isServicing()) {
            return;
        }
        if (transferTicks > 0) {
            transferTicks--;
        }

        if (shutdownTicks > 0) {

            shutdownTicks--;

            if (shutdownTicks == 0) {

                if (!MomoPowerService.shutdown(this)) {

                    playAnimation(
                            MomoDirector.Clip.IDLE.ordinal()
                    );

                    if (level() instanceof ServerLevel level
                            && identity != null) {

                        ServerPlayer owner = level.getServer()
                                .getPlayerList()
                                .getPlayer(identity.ownerId());

                        if (owner != null) {

                            owner.sendOverlayMessage(
                                    Component.translatable(
                                            "message.silentwars.momo_shutdown_blocked"
                                    )
                            );
                        }
                    }
                }
            }

            return;
        }

        if (remainingTicks > 0) {

            remainingTicks--;

            if (remainingTicks == 0) {

                setAnimationState(
                        MomoDirector.Clip.IDLE.ordinal()
                );
            }

            return;
        }

        if (!blocked) {

            behavior.afterTick();
        }
    }

    @Override
    protected InteractionResult mobInteract(
            Player player,
            InteractionHand hand
    ) {

        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if (isServicing()) {

            MomoServiceMenu.open(
                    serverPlayer,
                    this
            );

            return InteractionResult.SUCCESS;
        }
        if (isShuttingDown()) {
            return InteractionResult.SUCCESS;
        }

        if (!hasOwner()) {

            ItemStack key = player.getMainHandItem();

            if (!MomoKeyItem.isBlank(key)) {

                player.sendOverlayMessage(
                        Component.translatable(
                                "message.silentwars.momo_unregistered"
                        )
                );

                return InteractionResult.SUCCESS;
            }

            MomoIdentity newIdentity =
                    MomoIdentity.create(player.getUUID());

            if (initializeIdentity(newIdentity)) {

                MomoKeyItem.bind(key, newIdentity);

                player.getInventory().setChanged();
            }
        }

        if (!isOwner(player)) {

            if (!acceptOwnershipTransfer(serverPlayer)) {

                player.sendOverlayMessage(
                        Component.translatable(
                                "message.silentwars.momo_access_denied"
                        )
                );

                return InteractionResult.SUCCESS;
            }
        }

        behavior.pause();

        MomoMenu.open(serverPlayer, this);

        return InteractionResult.SUCCESS;
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers
    ) {

        controllers.add(
                new AnimationController<MomoEntity>(
                        CONTROLLER,
                        3,
                        test -> {

                            MomoEntity momo = test.animatable();
                            if (momo.isServicing()) {

                                momo.lastRenderedState = -1;

                                test.controller().setTransitionTicks(0);

                                return test.setAndContinue(
                                        SERVICE_ANIMATION
                                );
                            }
                            int state = momo.entityData.get(
                                    ANIMATION_STATE
                            );

                            int index = momo.getAnimationIndex();

                            MomoDirector.Clip clip = CLIPS[index];

                            if (state != momo.lastRenderedState) {

                                if (momo.lastRenderedState != -1
                                        && (momo.lastRenderedState & 63)
                                        == index) {

                                    test.controller().reset();
                                }

                                test.controller()
                                        .setTransitionTicks(
                                                clip.fadeTicks
                                        );

                                momo.lastRenderedState = state;
                            }

                            return test.setAndContinue(
                                    ANIMATIONS[index]
                            );
                        }
                )
        );
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
    public int getOutfitMask() {
        return entityData.get(OUTFIT_STATE);
    }

    public boolean isLayerVisible(MomoDirector.Layer layer) {
        return (getOutfitMask() & (1 << layer.ordinal())) != 0;
    }

    public void toggleOutfit(int index) {
        if (level().isClientSide()) {
            return;
        }

        if (index < 0
                || index >= MomoDirector.Layer.values().length) {
            return;
        }

        entityData.set(
                OUTFIT_STATE,
                getOutfitMask() ^ (1 << index)
        );
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {

        super.addAdditionalSaveData(output);

        output.putInt(
                "momo_outfit",
                getOutfitMask()
        );

        output.storeNullable(
                "momo_identity",
                MomoIdentity.CODEC,
                identity
        );
        output.putInt(
                "momo_mode",
                getMode().id()
        );
        output.store(
                "momo_home",
                MomoHomeSettings.CODEC,
                getHomeSettings()
        );
        maintenance.save(output);
        work.save(output);
        output.store("momo_memory", MomoMemory.CODEC, mind.snapshot());
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {

        super.readAdditionalSaveData(input);

        entityData.set(
                OUTFIT_STATE,
                input.getIntOr(
                        "momo_outfit",
                        ALL_OUTFIT
                ) & ALL_OUTFIT
        );

        identity = input.read(
                "momo_identity",
                MomoIdentity.CODEC
        ).orElse(null);
        setNoAi(false);
        behavior.setHomeSettings(
                MomoHomeSettings.DEFAULT
        );
        behavior.setMode(
                MomoMode.fromId(
                        input.getIntOr(
                                "momo_mode",
                                MomoMode.WANDER.id()
                        )
                )

        );
        behavior.setHomeSettings(
                input.read(
                        "momo_home",
                        MomoHomeSettings.CODEC
                ).orElse(MomoHomeSettings.DEFAULT)
        );
        maintenance.load(input);
        work.load(input);
        mind.restore(input.read("momo_memory", MomoMemory.CODEC).orElse(MomoMemory.EMPTY));
    }
    public MomoIdentity getIdentity() {
        return identity;
    }

    public boolean initializeIdentity(MomoIdentity identity) {

        if (level().isClientSide()
                || this.identity != null
                || identity == null) {
            return false;
        }

        this.identity = identity;

        return true;
    }

    public boolean hasOwner() {
        return identity != null;
    }

    public boolean isOwner(Player player) {

        return identity != null
                && identity.ownerId().equals(player.getUUID());
    }

    public boolean isAccessKey(ItemStack stack) {

        return MomoKeyItem.matches(
                stack,
                identity
        );
    }

    public boolean canAdminister(Player player) {

        if (level().isClientSide() || !isOwner(player)) {
            return false;
        }

        return isAccessKey(player.getMainHandItem())
                || isAccessKey(player.getOffhandItem());
    }
    public MomoStoredData createStoredData() {

        return new MomoStoredData(
                identity,
                getName().getString(),
                getOutfitMask(),
                getHealth(),
                getMode().id(),
                getHomeSettings(),
                maintenance.snapshot(),
                work.snapshot(),
                mind.snapshot()
        );
    }

    public void restoreStoredData(MomoStoredData data) {

        if (level().isClientSide()
                || data == null
                || identity != null) {
            return;
        }

        if (!initializeIdentity(data.identity())) {
            return;
        }

        setCustomName(Component.literal(data.name()));
        setCustomNameVisible(true);

        entityData.set(
                OUTFIT_STATE,
                data.outfit() & ALL_OUTFIT
        );

        float health = data.health();

        if (!Float.isFinite(health)) {
            health = getMaxHealth();
        }
        behavior.setHomeSettings(
                data.homeSettings()
        );

        behavior.setMode(
                MomoMode.fromId(data.modeId())
        );
        setHealth(
                Math.max(
                        0.01F,
                        Math.min(health, getMaxHealth())
                )
        );
        maintenance.restore(data.hardware());
        work.restore(data.cargo());
        mind.restore(data.memory());
    }
    public boolean isTransferPending() {
        return transferTicks > 0;
    }

    public boolean isShuttingDown() {
        return shutdownTicks > 0;
    }

    public boolean beginOwnershipTransfer(
            ServerPlayer owner
    ) {

        if (!canAdminister(owner)
                || !isAlive()
                || isShuttingDown()
                || owner.level() != level()
                || owner.distanceToSqr(this) > 64
                || isServicing()) {

            return false;
        }

        transferTicks = TRANSFER_DURATION;

        owner.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.momo_transfer_started"
                )
        );

        return true;
    }

    public boolean cancelOwnershipTransfer(
            ServerPlayer owner
    ) {

        if (!isOwner(owner)
                || !isTransferPending()
                || owner.level() != level()
                || owner.distanceToSqr(this) > 64) {

            return false;
        }

        transferTicks = 0;

        owner.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.momo_transfer_cancelled"
                )
        );

        return true;
    }

    public boolean acceptOwnershipTransfer(
            ServerPlayer newOwner
    ) {

        if (!isTransferPending()
                || isShuttingDown()
                || !isAlive()
                || isOwner(newOwner)
                || identity == null
                || newOwner.level() != level()
                || newOwner.distanceToSqr(this) > 64
                || isServicing()) {

            return false;
        }

        ItemStack key = newOwner.getMainHandItem();

        if (!isAccessKey(key)) {
            key = newOwner.getOffhandItem();
        }

        if (!isAccessKey(key)) {
            return false;
        }

        MomoIdentity replacement =
                identity.transferTo(newOwner.getUUID());

        if (!MomoKeyItem.rekey(
                key,
                identity,
                replacement
        )) {
            return false;
        }

        work.cancel();
        mind.restore(MomoMemory.EMPTY);
        identity = replacement;

        transferTicks = 0;
        remainingTicks = 0;

        behavior.setMode(MomoMode.STAY);
        newOwner.getInventory().setChanged();

        newOwner.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.momo_transfer_success"
                )
        );

        return true;
    }
    public boolean beginShutdown(ServerPlayer player) {

        if (!canAdminister(player)
                || isShuttingDown()
                || !isAlive()
                || player.level() != level()
                || player.distanceToSqr(this) > 64
                || isServicing()) {

            return false;
        }

        if (!MomoPowerService.canShutdown(this)) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.momo_shutdown_blocked"
                    )
            );

            return false;
        }

        transferTicks = 0;

        MomoDirector.Clip clip =
                MomoDirector.Clip.SHUTDOWN;

        playAnimation(clip.ordinal());

        shutdownTicks = Math.max(
                1,
                clip.ticks + clip.fadeTicks
        );

        player.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.momo_shutting_down"
                )
        );

        return true;
    }
    public boolean isLookingAtOwner() {

        return entityData.get(
                LOOKING_AT_OWNER
        );
    }

    public void setLookingAtOwner(boolean looking) {

        if (level().isClientSide()) {
            return;
        }

        if (isLookingAtOwner() != looking) {

            entityData.set(
                    LOOKING_AT_OWNER,
                    looking
            );
        }
    }

    private boolean hasOpenOwnerMenu() {

        if (!(level() instanceof ServerLevel level)
                || identity == null) {

            return false;
        }

        ServerPlayer owner = level.getServer()
                .getPlayerList()
                .getPlayer(identity.ownerId());

        return owner != null
                && owner.level() == level
                && ((owner.containerMenu instanceof MomoMenu menu && menu.isFor(this))
                || (owner.containerMenu instanceof MomoCargoMenu cargo && cargo.isFor(this)));
    }

    private boolean isBehaviorBlocked() {

        return !hasOwner()
                || !maintenance.hasPower()
                || isServicing()
                || isShuttingDown()
                || isTransferPending()
                || remainingTicks > 0
                || hasOpenOwnerMenu();
    }
    private void setAnimationState(int index) {

        int state = entityData.get(
                ANIMATION_STATE
        );

        int nextState =
                ((state + 64) & ~63) | index;

        entityData.set(
                ANIMATION_STATE,
                nextState
        );
    }

    public void setAutomaticAnimation(
            MomoDirector.Clip clip
    ) {

        if (level().isClientSide()
                || isServicing()
                || !maintenance.hasPower()
                || remainingTicks > 0
                || isShuttingDown()) {

            return;
        }

        if (getAnimationIndex() != clip.ordinal()) {

            setAnimationState(
                    clip.ordinal()
            );
        }
    }
    public MomoMode getMode() {

        return behavior.getMode();
    }

    public boolean changeMode(
            ServerPlayer player,
            MomoMode mode
    ) {

        if (level().isClientSide()
                || mode == null
                || !isAlive()
                || !isOwner(player)
                || isShuttingDown()
                || isTransferPending()
                || player.level() != level()
                || !MomoRemoteMenu.inControlRange(player, this)) {

            return false;
        }

        if (getAnimationIndex()
                != MomoDirector.Clip.BOOT_UP.ordinal()) {

            remainingTicks = 0;
        }
        if (mode == MomoMode.RETURN_HOME
                && !behavior.canReturnHome()) {

            return false;
        }
        work.cancel();
        behavior.setMode(mode);

        return true;
    }
    public MomoHomeSettings getHomeSettings() {

        return behavior.getHomeSettings();
    }

    public double getHomeDistanceSqr() {

        return behavior.getHomeDistanceSqr();
    }

    public boolean canReturnHome() {

        return behavior.canReturnHome();
    }

    private boolean canChangeHome(ServerPlayer player) {

        return !level().isClientSide()
                && isAlive()
                && isOwner(player)
                && !isShuttingDown()
                && !isTransferPending()
                && player.level() == level()
                && player.distanceToSqr(this) <= 64;
    }

    public boolean assignHome(ServerPlayer player) {

        if (!canChangeHome(player)) {

            return false;
        }

        if (!onGround() || isInWater()) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.momo_invalid_home"
                    )
            );

            return false;
        }

        GlobalPos home = new GlobalPos(
                level().dimension(),
                blockPosition()
        );

        behavior.setHomeSettings(
                getHomeSettings().withLocation(home)
        );

        return true;
    }

    public boolean clearHome(ServerPlayer player) {

        if (!canChangeHome(player)) {

            return false;
        }

        behavior.setHomeSettings(
                getHomeSettings().withoutLocation()
        );

        if (getMode() == MomoMode.RETURN_HOME) {

            behavior.setMode(MomoMode.STAY);
        }

        return true;
    }

    public boolean changeHomeRadius(
            ServerPlayer player,
            int difference
    ) {

        if (!canChangeHome(player)) {

            return false;
        }

        if (difference != MomoHomeSettings.RADIUS_STEP
                && difference != -MomoHomeSettings.RADIUS_STEP) {

            return false;
        }

        int radius =
                getHomeSettings().radius() + difference;

        behavior.setHomeSettings(
                getHomeSettings().withRadius(radius)
        );

        return true;
    }
    @Override
    public int getMaxFallDistance() {
        return 2;
    }
    @Override
    public boolean hurtServer(
            ServerLevel level,
            DamageSource source,
            float damage
    ) {

        float previousHealth = getHealth();

        boolean result = super.hurtServer(
                level,
                source,
                damage
        );

        if (!result
                || !isAlive()
                || getHealth() >= previousHealth) {

            return result;
        }

        if (shutdownTicks > 0) {

            shutdownTicks = 0;
            remainingTicks = 0;
        }

        if (previousHealth > getHealth() && !isServicing()) {
            mind.rememberDanger();
        }
        maintenance.applyDamageWear(source, previousHealth - getHealth());

        if (!maintenance.hasPower() || isServicing()) {

            return result;
        }

        if (getAnimationIndex()
                == MomoDirector.Clip.HURT.ordinal()
                && remainingTicks > 0) {

            return result;
        }

        playAnimation(
                MomoDirector.Clip.HURT.ordinal()
        );

        return result;
    }
    public MomoMind mind() {
        return mind;
    }

    public MomoWork work() {
        return work;
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        // Cargo belongs to the player and is independent of the mob loot rule.
        Containers.dropContents(level, this, work.cargo());
    }

    public MomoMaintenance maintenance() {

        return maintenance;
    }

    public boolean isServicing() {

        return entityData.get(SERVICE_PANELS) >= 0;
    }

    public int getServicePanels() {

        return entityData.get(SERVICE_PANELS);
    }

    public void setServicePanels(int panels) {

        if (level().isClientSide()) {
            return;
        }

        entityData.set(
                SERVICE_PANELS,
                panels < 0 ? -1 : panels & 63
        );
    }

    public void prepareMaintenance() {

        remainingTicks = 0;
        transferTicks = 0;

        behavior.pause();

        setLookingAtOwner(false);
    }

    public void enterLowPowerState() {

        remainingTicks = 0;

        if (!isShuttingDown()
                && getAnimationIndex()
                != MomoDirector.Clip.SHUTDOWN.ordinal()) {

            behavior.pause();
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);

            setAnimationState(
                    MomoDirector.Clip.SHUTDOWN.ordinal()
            );
        }
    }
    @Override
    protected AABB makeBoundingBox(Vec3 position) {

        if (entityData == null || !isServicing()) {

            return super.makeBoundingBox(position);
        }

        Direction facing =
                Direction.fromYRot(getYRot());

        boolean alongZ =
                facing.getAxis() == Direction.Axis.Z;

        double halfX = alongZ ? 0.37 : 0.87;
        double halfZ = alongZ ? 0.87 : 0.37;

        return new AABB(
                position.x - halfX,
                position.y,
                position.z - halfZ,

                position.x + halfX,
                position.y + 0.98,
                position.z + halfZ
        );
    }

    @Override
    public void onSyncedDataUpdated(
            EntityDataAccessor<?> accessor
    ) {

        super.onSyncedDataUpdated(accessor);

        if (SERVICE_PANELS.equals(accessor)) {

            setBoundingBox(
                    makeBoundingBox(position())
            );
        }
    }
}

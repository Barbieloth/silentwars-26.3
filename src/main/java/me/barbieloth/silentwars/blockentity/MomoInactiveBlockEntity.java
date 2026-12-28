package me.barbieloth.silentwars.blockentity;

import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;

import me.barbieloth.silentwars.momo.MomoStoredData;
import me.barbieloth.silentwars.registry.ModBlockEntities;
import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class MomoInactiveBlockEntity
        extends BlockEntity implements GeoBlockEntity {

    private static final RawAnimation INACTIVE =
            RawAnimation.begin()
                    .thenLoop("animation.momo.inactive");

    private final AnimatableInstanceCache cache =
            GeckoLibUtil.createInstanceCache(this);

    private MomoStoredData storedData;

    public MomoInactiveBlockEntity(
            BlockPos pos,
            BlockState state
    ) {
        super(
                ModBlockEntities.MOMO_INACTIVE.get(),
                pos,
                state
        );
    }

    public MomoStoredData getStoredData() {
        return storedData;
    }

    public void setStoredData(MomoStoredData data) {
        storedData = data;
        setChanged();
    }

    public boolean isRegistered() {
        return storedData != null;
    }

    public boolean isOwner(Player player) {
        return storedData != null
                && storedData.identity()
                .ownerId()
                .equals(player.getUUID());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {

        super.saveAdditional(output);

        output.storeNullable(
                "momo_stored_data",
                MomoStoredData.CODEC,
                storedData
        );
    }

    @Override
    protected void loadAdditional(ValueInput input) {

        super.loadAdditional(input);

        storedData = input.read(
                "momo_stored_data",
                MomoStoredData.CODEC
        ).orElse(null);
    }

    @Override
    protected void collectImplicitComponents(
            DataComponentMap.Builder components
    ) {

        super.collectImplicitComponents(components);

        if (storedData != null) {

            components.set(
                    ModComponents.MOMO_STORED_DATA.get(),
                    storedData
            );
        }
    }

    @Override
    protected void applyImplicitComponents(
            DataComponentGetter components
    ) {

        super.applyImplicitComponents(components);

        storedData = components.get(
                ModComponents.MOMO_STORED_DATA.get()
        );

        setChanged();
    }

    @Override
    public void removeComponentsFromTag(
            ValueOutput output
    ) {

        super.removeComponentsFromTag(output);

        output.discard("momo_stored_data");
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers
    ) {

        controllers.add(
                new AnimationController<MomoInactiveBlockEntity>(
                        "inactive",
                        0,
                        test -> test.setAndContinue(INACTIVE)
                )
        );
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
package me.barbieloth.silentwars.blockentity;

import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;

import me.barbieloth.silentwars.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class MomoInactiveBlockEntity
        extends BlockEntity implements GeoBlockEntity {

    private static final RawAnimation INACTIVE =
            RawAnimation.begin()
                    .thenLoop("animation.momo.inactive");

    private final AnimatableInstanceCache cache =
            GeckoLibUtil.createInstanceCache(this);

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
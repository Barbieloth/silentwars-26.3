package me.barbieloth.silentwars.client.renderer;

import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.registry.ModEntities;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class MomoRenderer<
        R extends LivingEntityRenderState & GeoRenderState>
        extends GeoEntityRenderer<MomoEntity, R> {

    public MomoRenderer(
            EntityRendererProvider.Context context
    ) {

        super(
                context,
                ModEntities.MOMO.get()
        );

        withRenderLayer(
                new AutoGlowingGeoLayer<>(this)
        );
    }
}
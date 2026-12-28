package me.barbieloth.silentwars.client.renderer;

import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoBlockRenderer;
import com.geckolib.renderer.base.GeoRenderState;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.blockentity.MomoInactiveBlockEntity;

import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

public class MomoInactiveRenderer<R extends BlockEntityRenderState>
        extends GeoBlockRenderer<MomoInactiveBlockEntity, R> {

    public MomoInactiveRenderer(
            BlockEntityRendererProvider.Context context
    ) {
        super(context, new InactiveModel());

        withScale(1.0F);
    }
    @Override
    public AABB getRenderBoundingBox(
            MomoInactiveBlockEntity blockEntity
    ) {

        BlockPos pos = blockEntity.getBlockPos();

        return new AABB(
                pos.getX() - 0.5,
                pos.getY(),
                pos.getZ() - 0.5,
                pos.getX() + 1.5,
                pos.getY() + 2.5,
                pos.getZ() + 1.5
        );
    }
    private static class InactiveModel
            extends GeoModel<MomoInactiveBlockEntity> {

        @Override
        public Identifier getModelResource(
                GeoRenderState state
        ) {
            return Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "entity/momo"
            );
        }

        @Override
        public Identifier getTextureResource(
                GeoRenderState state
        ) {
            return Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/entity/momo.png"
            );
        }

        @Override
        public Identifier getAnimationResource(
                MomoInactiveBlockEntity animatable
        ) {
            return Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "block/momo_inactive"
            );
        }

    }
}
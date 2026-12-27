package me.barbieloth.silentwars.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.tower.TowerMountGeometry;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.controller.ControllerConfiguration;

public class TowerPlatformRenderer implements
        BlockEntityRenderer<
                TowerPlatformBlockEntity,
                TowerPlatformRenderState> {

    private final ItemModelResolver itemModelResolver;

    public TowerPlatformRenderer(
            BlockEntityRendererProvider.Context context
    ) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public TowerPlatformRenderState createRenderState() {

        return new TowerPlatformRenderState();
    }

    @Override
    public void extractRenderState(
            TowerPlatformBlockEntity blockEntity,
            TowerPlatformRenderState state,
            float partialTicks,
            Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderer.super.extractRenderState(
                blockEntity,
                state,
                partialTicks,
                cameraPosition,
                breakProgress
        );

        state.antennaSlots = blockEntity.getAntennaSlots();

        for (int i = 0; i < state.antennas.length; i++) {

            ItemStackRenderState itemState = state.antennas[i];

            itemState.clear();

            if (i >= state.antennaSlots) {
                continue;
            }

            ItemStack stack = blockEntity.getAntenna(i);

            if (stack.isEmpty()
                    || !(stack.getItem() instanceof AntennaItem)) {
                continue;
            }
            AntennaConfiguration configuration =
                    ControllerConfiguration.resolve(
                            blockEntity.getController(),
                            stack,
                            i
                    );

            state.azimuths[i] = configuration != null

                    ? configuration.azimuth()

                    : TowerMountGeometry.getMount(
                    state.antennaSlots,
                    i
            ).azimuth();
            itemModelResolver.updateForTopItem(
                    itemState,
                    stack,
                    ItemDisplayContext.NONE,
                    blockEntity.getLevel(),
                    null,
                    blockEntity.getBlockPos().hashCode() + i
            );
        }
    }

    @Override
    public void submit(
            TowerPlatformRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera
    ) {
        float scale = TowerMountGeometry.getScale(
                state.antennaSlots
        );

        for (int i = 0; i < state.antennaSlots; i++) {

            ItemStackRenderState antenna = state.antennas[i];

            if (antenna.isEmpty()) {
                continue;
            }

            TowerMountGeometry.Mount mount =
                    TowerMountGeometry.getMount(
                            state.antennaSlots,
                            i
                    );

            poseStack.pushPose();

            poseStack.translate(
                    mount.x(),
                    mount.y() + scale * 0.5,
                    mount.z()
            );

            poseStack.rotateDegrees(
                    Axis.YP,
                    180.0F - state.azimuths[i]
            );

            poseStack.scale(
                    scale,
                    scale,
                    scale
            );

            antenna.submit(
                    poseStack,
                    submitNodeCollector,
                    state.lightCoords,
                    OverlayTexture.NO_OVERLAY,
                    0
            );

            poseStack.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(
            TowerPlatformBlockEntity blockEntity
    ) {
        BlockPos pos = blockEntity.getBlockPos();

        return new AABB(
                pos.getX() - 0.5,
                pos.getY(),
                pos.getZ() - 0.5,

                pos.getX() + 1.5,
                pos.getY() + 2.0,
                pos.getZ() + 1.5
        );
    }
}
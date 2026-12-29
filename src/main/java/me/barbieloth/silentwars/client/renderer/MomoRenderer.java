package me.barbieloth.silentwars.client.renderer;

import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.registry.ModEntities;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;

import momo.motion.MomoDirector;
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
    private static final DataTicket<Integer> OUTFIT =
            DataTicket.create(
                    "silentwars_momo_outfit",
                    Integer.class
            );
    private static final DataTicket<Boolean> OWNER_LOOK =
            DataTicket.create(
                    "silentwars_momo_owner_look",
                    Boolean.class
            );

    private static final DataTicket<Float> HEAD_YAW =
            DataTicket.create(
                    "silentwars_momo_head_yaw",
                    Float.class
            );

    private static final DataTicket<Float> HEAD_PITCH =
            DataTicket.create(
                    "silentwars_momo_head_pitch",
                    Float.class
            );
    private static final DataTicket<Boolean> SERVICING =
            DataTicket.create(
                    "silentwars_momo_servicing",
                    Boolean.class
            );

    private static final DataTicket<Integer> SERVICE_PANELS =
            DataTicket.create(
                    "silentwars_momo_service_panels",
                    Integer.class
            );
    @Override
    public void addRenderData(
            MomoEntity animatable,
            Void relatedObject,
            R renderState,
            float partialTick
    ) {

        super.addRenderData(
                animatable,
                relatedObject,
                renderState,
                partialTick
        );

        renderState.addGeckolibData(
                OUTFIT,
                animatable.getOutfitMask()
        );

        renderState.addGeckolibData(
                OWNER_LOOK,
                animatable.isLookingAtOwner()
                        && animatable.getAnimationIndex()
                        == MomoDirector.Clip.IDLE.ordinal()
        );

        renderState.addGeckolibData(
                HEAD_YAW,
                renderState.yRot
        );

        renderState.addGeckolibData(
                HEAD_PITCH,
                renderState.xRot
        );
        renderState.addGeckolibData(
                SERVICING,
                animatable.isServicing()
        );

        renderState.addGeckolibData(
                SERVICE_PANELS,
                animatable.getServicePanels()
        );
    }

    @Override
    public void adjustModelBonesForRender(
            RenderPassInfo<R> renderPassInfo,
            BoneSnapshots snapshots
    ) {

        int outfit = renderPassInfo.getOrDefaultGeckolibData(
                OUTFIT,
                MomoEntity.ALL_OUTFIT
        );
        boolean servicing =
                renderPassInfo.getOrDefaultGeckolibData(
                        SERVICING,
                        false
                );

        int servicePanels =
                renderPassInfo.getOrDefaultGeckolibData(
                        SERVICE_PANELS,
                        0
                );

        if (servicing) {

            outfit = 0;
        }
        for (MomoDirector.Layer layer
                : MomoDirector.Layer.values()) {

            boolean visible =
                    (outfit & (1 << layer.ordinal())) != 0;

            for (String bone : layer.bones) {

                snapshots.ifPresent(
                        bone,
                        snapshot -> {

                            snapshot.skipRender(!visible);

                            snapshot.skipChildrenRender(
                                    !visible
                            );
                        }
                );
            }

        }
        String[] panelBones = {
                "service_chest",
                "service_head",
                "service_left_arm",
                "service_right_arm",
                "service_left_leg",
                "service_right_leg"
        };

        snapshots.ifPresent(
                "service_base",
                snapshot -> {

                    snapshot.skipRender(!servicing);
                    snapshot.skipChildrenRender(!servicing);
                }
        );

        for (int i = 0; i < panelBones.length; i++) {

            boolean visible =
                    servicing
                            && (servicePanels & (1 << i)) == 0;

            snapshots.ifPresent(
                    panelBones[i],
                    snapshot -> {

                        snapshot.skipRender(!visible);

                        snapshot.skipChildrenRender(!visible);
                    }
            );
        }
        boolean looking =
                renderPassInfo.getOrDefaultGeckolibData(
                        OWNER_LOOK,
                        false
                );

        if (looking) {

            float yaw =
                    renderPassInfo.getOrDefaultGeckolibData(
                            HEAD_YAW,
                            0.0F
                    );

            float pitch =
                    renderPassInfo.getOrDefaultGeckolibData(
                            HEAD_PITCH,
                            0.0F
                    );

            yaw = Math.max(
                    -65.0F,
                    Math.min(65.0F, yaw)
            );

            pitch = Math.max(
                    -30.0F,
                    Math.min(30.0F, pitch)
            );

            final float headYaw =
                    (float) Math.toRadians(yaw);

            final float headPitch =
                    (float) Math.toRadians(pitch);

            snapshots.ifPresent(
                    "head",
                    snapshot -> {

                        snapshot.setRotY(headYaw);

                        snapshot.setRotX(headPitch);
                    }
            );
        }
    }
}
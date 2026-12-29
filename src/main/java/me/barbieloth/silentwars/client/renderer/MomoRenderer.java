package me.barbieloth.silentwars.client.renderer;

import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.entity.MomoEntity;

import momo.motion.MomoDirector;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

public class MomoRenderer<
        R extends LivingEntityRenderState & GeoRenderState>
        extends GeoEntityRenderer<MomoEntity, R> {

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

    private static final DataTicket<Integer> SERVICE_PANELS =
            DataTicket.create(
                    "silentwars_momo_service_panels",
                    Integer.class
            );

    public MomoRenderer(
            EntityRendererProvider.Context context
    ) {

        super(
                context,
                new MomoModel()
        );

        withRenderLayer(
                new AutoGlowingGeoLayer<MomoEntity, Void, R>(
                        this
                ) {

                    @Override
                    protected RenderType getRenderType(
                            R renderState
                    ) {

                        if (renderState.getOrDefaultGeckolibData(
                                SERVICE_PANELS,
                                -1
                        ) >= 0) {

                            return null;
                        }

                        return super.getRenderType(renderState);
                    }
                }
        );
    }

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
                !animatable.isServicing()
                        && animatable.isLookingAtOwner()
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
                SERVICE_PANELS,
                animatable.getServicePanels()
        );
    }

    @Override
    public void adjustModelBonesForRender(
            RenderPassInfo<R> renderPassInfo,
            BoneSnapshots snapshots
    ) {

        int panels =
                renderPassInfo.getOrDefaultGeckolibData(
                        SERVICE_PANELS,
                        -1
                );

        boolean servicing = panels >= 0;

        int outfit = servicing
                ? 0
                : renderPassInfo.getOrDefaultGeckolibData(
                OUTFIT,
                MomoEntity.ALL_OUTFIT
        );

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

        if (servicing) {
            return;
        }

        boolean looking =
                renderPassInfo.getOrDefaultGeckolibData(
                        OWNER_LOOK,
                        false
                );

        if (!looking) {
            return;
        }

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

        final float headYaw =
                (float) Math.toRadians(
                        Math.max(
                                -65.0F,
                                Math.min(65.0F, yaw)
                        )
                );

        final float headPitch =
                (float) Math.toRadians(
                        Math.max(
                                -30.0F,
                                Math.min(30.0F, pitch)
                        )
                );

        snapshots.ifPresent(
                "head",
                snapshot -> {

                    snapshot.setRotY(headYaw);
                    snapshot.setRotX(headPitch);
                }
        );
    }

    private static class MomoModel
            extends GeoModel<MomoEntity> {

        private static final Identifier MODEL =
                Identifier.fromNamespaceAndPath(
                        SilentWars.MODID,
                        "entity/momo"
                );

        private static final Identifier ANIMATION =
                Identifier.fromNamespaceAndPath(
                        SilentWars.MODID,
                        "entity/momo"
                );

        private static final Identifier NORMAL_TEXTURE =
                Identifier.fromNamespaceAndPath(
                        SilentWars.MODID,
                        "textures/entity/momo.png"
                );

        private static final Identifier[] SERVICE_TEXTURES =
                new Identifier[64];

        static {

            for (int i = 0; i < 64; i++) {

                SERVICE_TEXTURES[i] =
                        Identifier.fromNamespaceAndPath(
                                SilentWars.MODID,
                                "textures/entity/momo_service/"
                                        + i
                                        + ".png"
                        );
            }
        }

        @Override
        public Identifier getModelResource(
                GeoRenderState state
        ) {

            return MODEL;
        }

        @Override
        public Identifier getTextureResource(
                GeoRenderState state
        ) {

            int panels =
                    state.getOrDefaultGeckolibData(
                            SERVICE_PANELS,
                            -1
                    );

            if (panels < 0) {

                return NORMAL_TEXTURE;
            }

            return SERVICE_TEXTURES[panels & 63];
        }

        @Override
        public Identifier getAnimationResource(
                MomoEntity animatable
        ) {

            return ANIMATION;
        }
    }
}
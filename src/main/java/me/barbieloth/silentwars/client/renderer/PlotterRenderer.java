package me.barbieloth.silentwars.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import me.barbieloth.silentwars.industry.GridNode;
import me.barbieloth.silentwars.industry.Industry.Device;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

public final class PlotterRenderer implements BlockEntityRenderer<GridNode,PlotterRenderer.State> {
    private static final Identifier INK = Identifier.fromNamespaceAndPath("silentwars","textures/block/plotter_ink.png");
    private static final float PAPER_Y=12.27F/16;

    public PlotterRenderer(BlockEntityRendererProvider.Context context) {}

    public static final class State extends BlockEntityRenderState {
        int[] samples;
        Direction facing;
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(GridNode node,State state,float partialTick,Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(node,state,partialTick,camera,overlay);
        state.samples=node.device()==Device.GRAPH_PLOTTER ? node.graphSnapshot() : null;
        if (state.samples!=null) state.facing=node.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public void submit(State state,PoseStack stack,SubmitNodeCollector collector,CameraRenderState camera) {
        if (state.samples==null) return;
        int[] samples=state.samples;
        int light=state.lightCoords;
        stack.pushPose();
        stack.translate(.5,0,.5);
        stack.rotateDegrees(Axis.YP,switch (state.facing) {
            case EAST -> -90;
            case SOUTH -> 180;
            case WEST -> 90;
            default -> 0;
        });
        stack.translate(-.5,0,-.5);
        collector.submitCustomGeometry(stack,RenderTypes.entityCutout(INK),(pose,out) -> {
            float step=10.75F/16/samples.length;
            float previous=plotDepth(samples[0]);
            for (int i=0;i<samples.length;i++) {
                float x=2.5F/16+i*step;
                float depth=plotDepth(samples[i]);
                quad(pose,out,light,x,depth,x+step,depth+.009F);
                if (depth!=previous) {
                    quad(pose,out,light,x,Math.min(depth,previous),x+.009F,Math.max(depth,previous)+.009F);
                }
                previous=depth;
            }
        });
        stack.popPose();
    }

    private static float plotDepth(int tenths) {
        return (7.625F-3.875F*tenths/GridNode.GRAPH_SCALE)/16;
    }

    private static void quad(PoseStack.Pose pose,VertexConsumer out,int light,float x,float z,float endX,float endZ) {
        vertex(pose,out,light,x,endZ,0,1);
        vertex(pose,out,light,endX,endZ,1,1);
        vertex(pose,out,light,endX,z,1,0);
        vertex(pose,out,light,x,z,0,0);
    }

    private static void vertex(PoseStack.Pose pose,VertexConsumer out,int light,float x,float z,float u,float v) {
        out.addVertex(pose,x,PAPER_Y,z).setColor(0xffffffff).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,0,1,0);
    }
}

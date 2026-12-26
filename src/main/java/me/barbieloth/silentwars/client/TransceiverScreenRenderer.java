package me.barbieloth.silentwars.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

import java.util.function.Consumer;

public class TransceiverScreenRenderer implements SpecialModelRenderer<Integer> {
    private static final float TEXT_SCALE = 0.012f;

    @Override
    public Integer extractArgument(ItemStack stack) {
        return TransceiverItem.getFrequency(stack);
    }

    @Override
    public void submit(Integer frequency, PoseStack poseStack, SubmitNodeCollector collector,
                       int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor) {
        if (frequency == null) return;

        var text = Component.literal(String.format("%02d", frequency)).getVisualOrderText();
        float x = -Minecraft.getInstance().font.width(text) / 2f;

        poseStack.pushPose();
        poseStack.translate(7.18f / 16f, 6.0f / 16f, 7.5f / 16f);
        poseStack.rotate(Axis.YP.rotationDegrees(-90));
        poseStack.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
        collector.submitText(poseStack, x, -4, text, false, Font.DisplayMode.POLYGON_OFFSET,
                0xF000F0, 0xFF55FF55, 0, 0);
        poseStack.popPose();
    }

    public void getExtents(Consumer<Vector3fc> output) {
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<Integer> {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Integer> bake(SpecialModelRenderer.BakingContext context) {
            return new TransceiverScreenRenderer();
        }
    }
}
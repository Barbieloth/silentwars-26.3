package me.barbieloth.silentwars.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import me.barbieloth.silentwars.items.RadioTier;
import me.barbieloth.silentwars.items.TransceiverItem;
import me.barbieloth.silentwars.signal.Frequency;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

import java.util.function.Consumer;

public class TransceiverScreenRenderer implements SpecialModelRenderer<TransceiverScreenRenderer.ScreenText> {

    public record ScreenText(String top, String bottom, float bottomScale) {
    }

    @Override
    public ScreenText extractArgument(ItemStack stack) {
        if (!(stack.getItem() instanceof TransceiverItem radio)) return null;

        String mhz = Frequency.format(radio.getFrequency(stack)); // 446.00625
        if (radio.tier() == RadioTier.SIMPLE) {
            String channel = String.format("%02d", TransceiverItem.getChannel(stack));
            return new ScreenText(channel, mhz.substring(0, 7), 0.0045f);
        }
        return new ScreenText(mhz.substring(0, 3), mhz.substring(3), 0.005f);
    }

    @Override
    public void submit(ScreenText screen, PoseStack poseStack, SubmitNodeCollector collector,
                       int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor) {
        if (screen == null) return;
        line(poseStack, collector, screen.top(), 6.35f, 0.01f);
        line(poseStack, collector, screen.bottom(), 5.4f, screen.bottomScale());
    }

    private void line(PoseStack poseStack, SubmitNodeCollector collector, String value, float y, float scale) {
        var text = Component.literal(value).getVisualOrderText();
        float x = -Minecraft.getInstance().font.width(text) / 2f;

        poseStack.pushPose();
        poseStack.translate(7.18f / 16f, y / 16f, 7.5f / 16f);
        poseStack.rotate(Axis.YP.rotationDegrees(-90));
        poseStack.scale(scale, -scale, scale);
        collector.submitText(poseStack, x, -4, text, false, Font.DisplayMode.POLYGON_OFFSET,
                0xF000F0, 0xFF55FF55, 0, 0);
        poseStack.popPose();
    }

    public void getExtents(Consumer<Vector3fc> output) {
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<ScreenText> {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<ScreenText> bake(SpecialModelRenderer.BakingContext context) {
            return new TransceiverScreenRenderer();
        }
    }
}
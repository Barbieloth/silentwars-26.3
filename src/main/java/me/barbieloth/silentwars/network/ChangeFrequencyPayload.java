package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;
import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ChangeFrequencyPayload(int step, boolean fine) implements CustomPacketPayload {
    public static final Type<ChangeFrequencyPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(SilentWars.MODID, "change_frequency"));

    public static final StreamCodec<ByteBuf, ChangeFrequencyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChangeFrequencyPayload::step,
            ByteBufCodecs.BOOL, ChangeFrequencyPayload::fine,
            ChangeFrequencyPayload::new);

    @Override
    public Type<ChangeFrequencyPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, ChangeFrequencyPayload::handle);
    }

    private static void handle(ChangeFrequencyPayload payload, IPayloadContext context) {
        ItemStack stack = context.player().getMainHandItem();
        if (stack.getItem() instanceof TransceiverItem radio) {
            radio.tune(stack, Integer.signum(payload.step()), payload.fine());
            context.player().sendOverlayMessage(radio.describe(stack));
        }
    }
}
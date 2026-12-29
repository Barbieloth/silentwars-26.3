package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;
import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record MomoServiceActionPayload(
        int containerId,
        int action
) implements CustomPacketPayload {

    public static final Type<MomoServiceActionPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "momo_service_action"
                    )
            );

    public static final StreamCodec<ByteBuf, MomoServiceActionPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    MomoServiceActionPayload::containerId,

                    ByteBufCodecs.VAR_INT,
                    MomoServiceActionPayload::action,

                    MomoServiceActionPayload::new
            );

    @Override
    public Type<MomoServiceActionPayload> type() {
        return TYPE;
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {

        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                MomoServiceActionPayload::handle
        );
    }

    private static void handle(
            MomoServiceActionPayload payload,
            IPayloadContext context
    ) {

        context.enqueueWork(() -> {

            if (!(context.player() instanceof ServerPlayer player)
                    || !(player.containerMenu instanceof MomoServiceMenu menu)
                    || menu.containerId != payload.containerId()
                    || !menu.stillValid(player)) {

                return;
            }

            menu.clickMenuButton(
                    player,
                    payload.action()
            );
        });
    }
}
package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.MomoActivationMenu;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record MomoActivatePayload(
        int containerId,
        String name
) implements CustomPacketPayload {

    public static final Type<MomoActivatePayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "momo_activate"
                    )
            );

    public static final StreamCodec<ByteBuf, MomoActivatePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    MomoActivatePayload::containerId,
                    ByteBufCodecs.stringUtf8(
                            MomoActivationMenu.MAX_NAME_LENGTH
                    ),
                    MomoActivatePayload::name,
                    MomoActivatePayload::new
            );

    @Override
    public Type<MomoActivatePayload> type() {
        return TYPE;
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {
        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                MomoActivatePayload::handle
        );
    }

    private static void handle(
            MomoActivatePayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.containerMenu
                    instanceof MomoActivationMenu menu)) {
                return;
            }

            if (menu.containerId != payload.containerId()) {
                return;
            }

            menu.activate(player, payload.name());
        });
    }
}
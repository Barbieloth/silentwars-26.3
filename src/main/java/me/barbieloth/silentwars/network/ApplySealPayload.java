package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.EnvelopeMenu;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ApplySealPayload(
        int containerId,
        int x,
        int y
) implements CustomPacketPayload {

    public static final Type<ApplySealPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "apply_seal"
                    )
            );

    public static final StreamCodec<ByteBuf, ApplySealPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ApplySealPayload::containerId,

                    ByteBufCodecs.VAR_INT,
                    ApplySealPayload::x,

                    ByteBufCodecs.VAR_INT,
                    ApplySealPayload::y,

                    ApplySealPayload::new
            );

    @Override
    public Type<ApplySealPayload> type() {
        return TYPE;
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {

        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                ApplySealPayload::handle
        );
    }

    private static void handle(
            ApplySealPayload payload,
            IPayloadContext context
    ) {

        context.enqueueWork(() -> {

            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.containerMenu instanceof EnvelopeMenu menu)) {
                return;
            }

            if (menu.containerId != payload.containerId()) {
                return;
            }

            menu.applySeal(
                    player,
                    payload.x(),
                    payload.y()
            );
        });
    }
}
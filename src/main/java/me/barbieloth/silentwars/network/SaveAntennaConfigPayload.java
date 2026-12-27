package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.TowerMenu;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SaveAntennaConfigPayload(
        int containerId,
        AntennaConfiguration configuration
) implements CustomPacketPayload {

    public static final Type<SaveAntennaConfigPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "save_antenna_config"
                    )
            );

    public static final StreamCodec<ByteBuf, SaveAntennaConfigPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    SaveAntennaConfigPayload::containerId,

                    AntennaConfiguration.STREAM_CODEC,
                    SaveAntennaConfigPayload::configuration,

                    SaveAntennaConfigPayload::new
            );

    @Override
    public Type<SaveAntennaConfigPayload> type() {
        return TYPE;
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {

        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                SaveAntennaConfigPayload::handle
        );
    }

    private static void handle(
            SaveAntennaConfigPayload payload,
            IPayloadContext context
    ) {

        context.enqueueWork(() -> {

            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.containerMenu instanceof TowerMenu menu)) {
                return;
            }

            if (menu.containerId != payload.containerId()) {
                return;
            }

            menu.savePort(
                    player,
                    payload.configuration()
            );
        });
    }
}
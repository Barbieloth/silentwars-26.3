package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.menu.StampEditorMenu;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SaveStampPayload(
        int containerId,
        String pattern
) implements CustomPacketPayload {

    public static final Type<SaveStampPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "save_stamp"
                    )
            );

    public static final StreamCodec<ByteBuf, SaveStampPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    SaveStampPayload::containerId,
                    ByteBufCodecs.stringUtf8(
                            StampPattern.ENCODED_LENGTH
                    ),
                    SaveStampPayload::pattern,
                    SaveStampPayload::new
            );

    @Override
    public Type<SaveStampPayload> type() {
        return TYPE;
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {
        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                SaveStampPayload::handle
        );
    }

    private static void handle(
            SaveStampPayload payload,
            IPayloadContext context
    ) {

        context.enqueueWork(() -> {

            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.containerMenu instanceof StampEditorMenu menu)) {
                return;
            }

            if (menu.containerId != payload.containerId()) {
                return;
            }

            menu.savePattern(player, payload.pattern());
        });
    }
}
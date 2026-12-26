package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.document.SealBatch;
import me.barbieloth.silentwars.menu.SealPackEditorMenu;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SaveSealPackPayload(
        int containerId,
        String name
) implements CustomPacketPayload {

    public static final Type<SaveSealPackPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "save_seal_pack"
                    )
            );

    public static final StreamCodec<ByteBuf, SaveSealPackPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    SaveSealPackPayload::containerId,
                    ByteBufCodecs.stringUtf8(
                            SealBatch.MAX_NAME_LENGTH
                    ),
                    SaveSealPackPayload::name,
                    SaveSealPackPayload::new
            );

    @Override
    public Type<SaveSealPackPayload> type() {
        return TYPE;
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {

        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                SaveSealPackPayload::handle
        );
    }

    private static void handle(
            SaveSealPackPayload payload,
            IPayloadContext context
    ) {

        context.enqueueWork(() -> {

            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.containerMenu instanceof SealPackEditorMenu menu)) {
                return;
            }

            if (menu.containerId != payload.containerId()) {
                return;
            }

            menu.saveName(
                    player,
                    payload.name()
            );
        });
    }
}
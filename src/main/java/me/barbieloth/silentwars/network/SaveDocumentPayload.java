package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.document.DocumentData;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.menu.DocumentMenu;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SaveDocumentPayload(
        int containerId,
        String title,
        String text,
        boolean sign,
        int stampSlot,
        String stampPattern
) implements CustomPacketPayload {

    public static final Type<SaveDocumentPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "save_document"
                    )
            );

    public static final StreamCodec<ByteBuf, SaveDocumentPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    SaveDocumentPayload::containerId,

                    ByteBufCodecs.stringUtf8(
                            DocumentData.MAX_TITLE_LENGTH
                    ),
                    SaveDocumentPayload::title,

                    ByteBufCodecs.stringUtf8(
                            DocumentData.MAX_TEXT_LENGTH
                    ),
                    SaveDocumentPayload::text,

                    ByteBufCodecs.BOOL,
                    SaveDocumentPayload::sign,

                    ByteBufCodecs.VAR_INT,
                    SaveDocumentPayload::stampSlot,

                    ByteBufCodecs.stringUtf8(
                            StampPattern.ENCODED_LENGTH
                    ),
                    SaveDocumentPayload::stampPattern,

                    SaveDocumentPayload::new
            );

    @Override
    public Type<SaveDocumentPayload> type() {
        return TYPE;
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {

        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                SaveDocumentPayload::handle
        );
    }

    private static void handle(
            SaveDocumentPayload payload,
            IPayloadContext context
    ) {

        context.enqueueWork(() -> {

            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.containerMenu instanceof DocumentMenu menu)) {
                return;
            }

            if (menu.containerId != payload.containerId()) {
                return;
            }

            menu.saveDocument(
                    player,
                    payload.title(),
                    payload.text(),
                    payload.sign(),
                    payload.stampSlot(),
                    payload.stampPattern()
            );
        });
    }
}
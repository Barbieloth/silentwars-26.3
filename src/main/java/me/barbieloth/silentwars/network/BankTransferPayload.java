package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;
import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.MoneyMenu;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record BankTransferPayload(
        int containerId,
        String recipientNumber,
        int amount
) implements CustomPacketPayload {

    public static final Type<BankTransferPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "bank_transfer"
                    )
            );

    public static final StreamCodec<ByteBuf, BankTransferPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    BankTransferPayload::containerId,

                    ByteBufCodecs.stringUtf8(16),
                    BankTransferPayload::recipientNumber,

                    ByteBufCodecs.VAR_INT,
                    BankTransferPayload::amount,

                    BankTransferPayload::new
            );

    @Override
    public Type<BankTransferPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(
                TYPE,
                CODEC,
                BankTransferPayload::handle
        );
    }

    private static void handle(
            BankTransferPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.containerMenu instanceof MoneyMenu menu)) {
                return;
            }

            if (menu.containerId != payload.containerId()) {
                return;
            }

            menu.transfer(
                    player,
                    payload.recipientNumber(),
                    payload.amount()
            );
        });
    }
}
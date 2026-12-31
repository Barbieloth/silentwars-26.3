package me.barbieloth.silentwars.industry;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.WeakHashMap;

// Only a key state crosses the network. Positions, paths and cost are computed by the server.
public record WireMode(boolean alternate) implements CustomPacketPayload {
    private static final Type<WireMode> TYPE = new Type<>(Identifier.fromNamespaceAndPath("silentwars","wire_mode"));
    private static final WeakHashMap<ServerPlayer,Boolean> ACTIVE = new WeakHashMap<>();
    private static final StreamCodec<ByteBuf,WireMode> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, WireMode::alternate, WireMode::new);

    @Override public Type<WireMode> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE,CODEC,(mode,ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (mode.alternate && p.isAlive() && !p.isSpectator() && p.getMainHandItem().is(Industry.item("surface_tool"))) {
                ACTIVE.put(p,true);
            } else ACTIVE.remove(p);
        }));
    }

    static boolean manual(ServerPlayer player) {
        return player.isShiftKeyDown() || ACTIVE.containsKey(player);
    }
}

package me.barbieloth.silentwars.industry;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.Optional;
import java.util.Set;

public record WireSync(long chunk, long id, Optional<Wire> route) implements CustomPacketPayload {
    private static final Type<WireSync> TYPE = new Type<>(Identifier.fromNamespaceAndPath("silentwars","wire_sync"));
    private static final StreamCodec<ByteBuf, WireSync> CODEC = StreamCodec.composite(
            ByteBufCodecs.LONG, WireSync::chunk, ByteBufCodecs.LONG, WireSync::id,
            ByteBufCodecs.optional(ByteBufCodecs.fromCodec(Wire.CODEC)), WireSync::route, WireSync::new);
    @Override public Type<WireSync> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE,CODEC,(msg,ctx) -> ctx.enqueueWork(() ->
                WireStore.get(ctx.player().level()).receive(msg.chunk,msg.id,msg.route.orElse(null))));
    }

    public static void sent(ChunkWatchEvent.Sent event) {
        if (!event.getPlayer().connection.hasChannel(TYPE)) return;
        var store = WireStore.get(event.getLevel());
        long key = event.getPos().pack();
        for (long id : store.in(key))
            PacketDistributor.sendToPlayer(event.getPlayer(),new WireSync(key,id,Optional.of(store.find(id))));
    }

    public static void forget(ChunkWatchEvent.UnWatch event) {
        if (event.getPlayer().connection.hasChannel(TYPE) && !WireStore.get(event.getLevel()).in(event.getPos().pack()).isEmpty())
            PacketDistributor.sendToPlayer(event.getPlayer(),new WireSync(event.getPos().pack(),0,Optional.empty()));
    }

    static void broadcast(ServerLevel level, Set<Long> keys, long id, Wire wire) {
        for (long key : keys)
            for (var player : level.getChunkSource().chunkMap.getPlayers(ChunkPos.unpack(key),false))
                if (player.connection.hasChannel(TYPE))
                    PacketDistributor.sendToPlayer(player,new WireSync(key,id,Optional.ofNullable(wire)));
    }
}

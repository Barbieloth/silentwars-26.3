package me.barbieloth.silentwars.network;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.config.ServerConfig;
import me.barbieloth.silentwars.service.TowerMapService;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public record TowerMapPayload(
        List<Tower> towers
) implements CustomPacketPayload {

    public static final int MAX_TOWERS = 512;

    private static final Map<ServerPlayer, Long> LAST_REQUEST =
            new WeakHashMap<>();

    public record Port(
            AntennaConfiguration configuration,
            int range
    ) {
    }

    public record Tower(
            BlockPos position,
            int height,
            boolean loaded,
            List<Port> ports
    ) {

        public Tower {
            ports = List.copyOf(ports);
        }
    }

    public TowerMapPayload {
        towers = List.copyOf(towers);
    }

    public static final Type<TowerMapPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "tower_map"
                    )
            );

    public static final StreamCodec<ByteBuf, TowerMapPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {

                        buffer.writeInt(payload.towers.size());

                        for (Tower tower : payload.towers) {

                            buffer.writeInt(tower.position().getX());
                            buffer.writeInt(tower.position().getY());
                            buffer.writeInt(tower.position().getZ());

                            buffer.writeInt(tower.height());
                            buffer.writeBoolean(tower.loaded());

                            buffer.writeByte(tower.ports().size());

                            for (Port port : tower.ports()) {

                                AntennaConfiguration.STREAM_CODEC.encode(
                                        buffer,
                                        port.configuration()
                                );

                                buffer.writeInt(port.range());
                            }
                        }
                    },

                    buffer -> {

                        int count = buffer.readInt();

                        if (count < 0 || count > MAX_TOWERS) {

                            throw new IllegalArgumentException(
                                    "Invalid tower count"
                            );
                        }

                        List<Tower> towers = new ArrayList<>();

                        for (int i = 0; i < count; i++) {

                            BlockPos pos = new BlockPos(
                                    buffer.readInt(),
                                    buffer.readInt(),
                                    buffer.readInt()
                            );

                            int height = buffer.readInt();

                            boolean loaded = buffer.readBoolean();

                            int portCount = buffer.readUnsignedByte();

                            if (portCount > 8) {

                                throw new IllegalArgumentException(
                                        "Invalid port count"
                                );
                            }

                            List<Port> ports = new ArrayList<>();

                            for (int j = 0; j < portCount; j++) {

                                AntennaConfiguration configuration =
                                        AntennaConfiguration.STREAM_CODEC
                                                .decode(buffer);

                                ports.add(
                                        new Port(
                                                configuration,
                                                buffer.readInt()
                                        )
                                );
                            }

                            towers.add(
                                    new Tower(
                                            pos,
                                            height,
                                            loaded,
                                            ports
                                    )
                            );
                        }

                        return new TowerMapPayload(towers);
                    }
            );

    @Override
    public Type<TowerMapPayload> type() {
        return TYPE;
    }

    public record Request() implements CustomPacketPayload {

        public static final Type<Request> TYPE =
                new Type<>(
                        Identifier.fromNamespaceAndPath(
                                SilentWars.MODID,
                                "tower_map_request"
                        )
                );

        public static final StreamCodec<ByteBuf, Request> CODEC =
                StreamCodec.of(
                        (buffer, payload) -> {},
                        buffer -> new Request()
                );

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {

        event.registrar("1")
                .playToClient(TYPE, CODEC)
                .playToServer(
                        Request.TYPE,
                        Request.CODEC,
                        (payload, context) -> {

                            context.enqueueWork(() -> {

                                if (!(context.player()
                                        instanceof ServerPlayer player)) {

                                    return;
                                }

                                long now = System.nanoTime();

                                Long previous = LAST_REQUEST.get(player);

                                if (previous != null
                                        && now - previous
                                        < ServerConfig.value(
                                        ServerConfig.MAP_REQUEST_COOLDOWN
                                ) * 1_000_000L) {

                                    return;
                                }

                                LAST_REQUEST.put(player, now);

                                PacketDistributor.sendToPlayer(
                                        player,
                                        TowerMapService.createSnapshot(player)
                                );
                            });
                        }
                );
    }
}
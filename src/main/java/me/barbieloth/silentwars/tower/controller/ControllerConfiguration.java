package me.barbieloth.silentwars.tower.controller;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.antenna.AntennaType;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public record ControllerConfiguration(
        List<AntennaConfiguration> ports
) {

    public static final ControllerConfiguration EMPTY =
            new ControllerConfiguration(List.of());

    public static final Codec<ControllerConfiguration> CODEC =
            AntennaConfiguration.CODEC.listOf()
                    .xmap(
                            ControllerConfiguration::new,
                            ControllerConfiguration::ports
                    );

    public static final StreamCodec<ByteBuf, ControllerConfiguration> STREAM_CODEC =
            StreamCodec.of(
                    (buffer, configuration) -> {

                        buffer.writeByte(
                                configuration.ports().size()
                        );

                        for (AntennaConfiguration port
                                : configuration.ports()) {

                            AntennaConfiguration.STREAM_CODEC
                                    .encode(buffer, port);
                        }
                    },

                    buffer -> {

                        int size = buffer.readUnsignedByte();

                        if (size > 8) {

                            throw new IllegalArgumentException(
                                    "Invalid port count"
                            );
                        }

                        List<AntennaConfiguration> ports =
                                new ArrayList<>();

                        for (int i = 0; i < size; i++) {

                            ports.add(
                                    AntennaConfiguration.STREAM_CODEC
                                            .decode(buffer)
                            );
                        }

                        return new ControllerConfiguration(ports);
                    }
            );

    public ControllerConfiguration {

        ports = List.copyOf(ports);

        if (ports.size() > 8
                || ports.stream()
                .map(AntennaConfiguration::slot)
                .distinct()
                .count() != ports.size()) {

            throw new IllegalArgumentException(
                    "Invalid controller configuration"
            );
        }
    }

    public static ControllerConfiguration from(
            ItemStack controller
    ) {

        return controller.getOrDefault(
                ModComponents.CONTROLLER_CONFIGURATION.get(),
                EMPTY
        );
    }

    public AntennaConfiguration find(
            int slot,
            AntennaType type
    ) {

        for (AntennaConfiguration port : ports) {

            if (port.slot() == slot
                    && port.antennaType().equals(type.name())) {

                return port;
            }
        }

        return null;
    }

    public ControllerConfiguration with(
            AntennaConfiguration configuration
    ) {

        List<AntennaConfiguration> updated =
                new ArrayList<>(ports);

        updated.removeIf(
                port -> port.slot() == configuration.slot()
        );

        updated.add(configuration);

        return new ControllerConfiguration(updated);
    }

    public static boolean canConfigure(
            ItemStack controller,
            ItemStack antenna
    ) {

        return controller.getItem()
                instanceof ControllerItem controllerItem

                && antenna.getItem()
                instanceof AntennaItem antennaItem

                && controllerItem.getTier()
                .supports(antennaItem.getType());
    }

    public static AntennaConfiguration resolve(
            ItemStack controller,
            ItemStack antenna,
            int slot
    ) {

        if (!canConfigure(controller, antenna)) {
            return null;
        }

        AntennaItem antennaItem =
                (AntennaItem) antenna.getItem();

        return from(controller).find(
                slot,
                antennaItem.getType()
        );
    }
}
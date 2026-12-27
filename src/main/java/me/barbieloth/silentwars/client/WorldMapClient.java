package me.barbieloth.silentwars.client;

import com.mojang.blaze3d.platform.InputConstants;

import me.barbieloth.silentwars.client.map.WorldMapTerrain;
import me.barbieloth.silentwars.client.screen.WorldMapScreen;
import me.barbieloth.silentwars.network.TowerMapPayload;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

public final class WorldMapClient {

    public static final KeyMapping OPEN_MAP =
            new KeyMapping(
                    "key.silentwars.open_map",
                    InputConstants.Type.KEYBOARD,
                    InputConstants.KEY_M,
                    KeyMapping.Category.MISC
            );

    private WorldMapClient() {
    }

    public static void registerKeys(
            RegisterKeyMappingsEvent event
    ) {

        event.register(OPEN_MAP);
    }

    public static void registerPayloads(
            RegisterClientPayloadHandlersEvent event
    ) {

        event.register(
                TowerMapPayload.TYPE,
                (payload, context) -> {

                    context.enqueueWork(() -> {

                        Minecraft minecraft =
                                Minecraft.getInstance();

                        if (minecraft.gui.screen()
                                instanceof WorldMapScreen screen) {

                            screen.receive(payload);
                        }
                    });
                }
        );
    }

    public static void tick(ClientTickEvent.Post event) {

        Minecraft minecraft = Minecraft.getInstance();

        WorldMapTerrain.tick(minecraft);

        while (OPEN_MAP.consumeClick()) {

            if (minecraft.player == null
                    || minecraft.level == null) {

                continue;
            }

            if (minecraft.gui.screen() == null) {

                minecraft.gui.setScreen(
                        new WorldMapScreen()
                );
            }
        }
    }
}
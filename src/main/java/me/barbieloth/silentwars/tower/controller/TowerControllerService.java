package me.barbieloth.silentwars.tower.controller;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;

import net.minecraft.world.item.ItemStack;

public final class TowerControllerService {

    private TowerControllerService() {
    }

    public static boolean save(
            TowerPlatformBlockEntity platform,
            AntennaConfiguration configuration
    ) {

        int slot = configuration.slot();

        if (slot < 0 || slot >= platform.getAntennaSlots()) {
            return false;
        }

        ItemStack controller = platform.getController();
        ItemStack antenna = platform.getAntenna(slot);

        if (!ControllerConfiguration.canConfigure(
                controller,
                antenna
        )) {
            return false;
        }

        ControllerItem controllerItem =
                (ControllerItem) controller.getItem();

        AntennaItem antennaItem =
                (AntennaItem) antenna.getItem();

        if (!configuration.antennaType()
                .equals(antennaItem.getType().name())) {

            return false;
        }

        ControllerConfiguration updated =
                ControllerConfiguration.from(controller)
                        .with(configuration);

        int active = 0;

        for (int i = 0; i < platform.getAntennaSlots(); i++) {

            ItemStack installed = platform.getAntenna(i);

            if (!(installed.getItem()
                    instanceof AntennaItem installedAntenna)) {

                continue;
            }

            if (!controllerItem.getTier()
                    .supports(installedAntenna.getType())) {

                continue;
            }

            AntennaConfiguration port = updated.find(
                    i,
                    installedAntenna.getType()
            );

            if (port != null && port.enabled()) {
                active++;
            }
        }

        if (configuration.enabled()
                && active > controllerItem.getTier()
                .getMaxAntennas()) {

            return false;
        }

        ItemStack updatedController = controller.copy();

        updatedController.set(
                ModComponents.CONTROLLER_CONFIGURATION.get(),
                updated
        );

        platform.setItem(
                platform.getControllerSlot(),
                updatedController
        );

        return true;
    }
}
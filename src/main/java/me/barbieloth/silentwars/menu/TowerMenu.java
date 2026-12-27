package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.registry.ModMenus;
import me.barbieloth.silentwars.tower.controller.ControllerTier;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.controller.ControllerConfiguration;
import me.barbieloth.silentwars.tower.controller.TowerControllerService;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

public class TowerMenu extends AbstractContainerMenu {

    private final Container equipment;

    private final int antennaSlots;

    public TowerMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {
        this(
                containerId,
                inventory,
                readSlotCount(buffer)
        );
    }

    private TowerMenu(
            int containerId,
            Inventory inventory,
            int antennaSlots
    ) {
        this(
                containerId,
                inventory,
                new SimpleContainer(antennaSlots + 1),
                antennaSlots
        );
    }

    public TowerMenu(
            int containerId,
            Inventory inventory,
            TowerPlatformBlockEntity platform
    ) {
        this(
                containerId,
                inventory,
                platform,
                platform.getAntennaSlots()
        );
    }

    private TowerMenu(
            int containerId,
            Inventory inventory,
            Container equipment,
            int antennaSlots
    ) {
        super(ModMenus.TOWER_MENU.get(), containerId);

        this.equipment = equipment;
        this.antennaSlots = antennaSlots;

        checkContainerSize(
                equipment,
                antennaSlots + 1
        );

        addEquipmentSlots();
        addPlayerInventory(inventory);
    }

    private static int readSlotCount(
            RegistryFriendlyByteBuf buffer
    ) {
        int count = buffer.readVarInt();

        if (count != 4 && count != 8) {
            throw new IllegalArgumentException(
                    "Invalid antenna slot count: " + count
            );
        }

        return count;
    }

    public int getAntennaSlots() {
        return antennaSlots;
    }

    public static int antennaX(int slot) {
        return 16 + slot % 4 * 22;
    }

    public static int antennaY(int slot) {
        return 50 + slot / 4 * 30;
    }

    public ItemStack getController() {
        return equipment.getItem(antennaSlots);
    }

    public ItemStack getAntenna(int slot) {

        if (slot < 0 || slot >= antennaSlots) {
            return ItemStack.EMPTY;
        }

        return equipment.getItem(slot);
    }

    public ControllerTier getControllerTier() {

        if (getController().getItem()
                instanceof ControllerItem controller) {

            return controller.getTier();
        }

        return null;
    }

    public int getInstalledAntennas() {

        int count = 0;

        for (int i = 0; i < antennaSlots; i++) {

            if (getAntenna(i).getItem()
                    instanceof AntennaItem) {
                count++;
            }
        }

        return count;
    }

    public boolean hasIncompatibleAntennas() {

        ControllerTier tier = getControllerTier();

        if (tier == null) {
            return false;
        }

        for (int i = 0; i < antennaSlots; i++) {

            if (getAntenna(i).getItem()
                    instanceof AntennaItem antenna
                    && !tier.supports(antenna.getType())) {

                return true;
            }
        }

        return false;
    }

    public boolean isOverloaded() {

        ControllerTier tier = getControllerTier();

        return tier != null
                && getActiveAntennas()
                > tier.getMaxAntennas();
    }

    private void addEquipmentSlots() {

        for (int i = 0; i < antennaSlots; i++) {

            addEquipmentSlot(
                    i,
                    antennaX(i),
                    antennaY(i)
            );
        }

        addEquipmentSlot(
                antennaSlots,
                148,
                65
        );
    }

    private void addEquipmentSlot(
            int index,
            int x,
            int y
    ) {
        addSlot(new Slot(equipment, index, x, y) {

            @Override
            public boolean mayPlace(ItemStack stack) {

                return TowerPlatformBlockEntity.accepts(
                        index,
                        antennaSlots,
                        stack
                );
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }
        });
    }

    private void addPlayerInventory(
            Inventory inventory
    ) {

        for (int row = 0; row < 3; row++) {

            for (int col = 0; col < 9; col++) {

                addSlot(new Slot(
                        inventory,
                        col + row * 9 + 9,
                        17 + col * 18,
                        132 + row * 18
                ));
            }
        }

        for (int i = 0; i < 9; i++) {

            addSlot(new Slot(
                    inventory,
                    i,
                    17 + i * 18,
                    192
            ));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return equipment.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int index
    ) {
        if (!stillValid(player)
                || index < 0
                || index >= slots.size()) {
            return ItemStack.EMPTY;
        }

        Slot slot = slots.get(index);

        if (!slot.hasItem()
                || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();

        ItemStack original = stack.copy();

        int equipmentEnd = antennaSlots + 1;

        if (index < equipmentEnd) {

            if (!moveItemStackTo(
                    stack,
                    equipmentEnd,
                    slots.size(),
                    true
            )) {
                return ItemStack.EMPTY;
            }

        } else if (stack.getItem()
                instanceof AntennaItem) {

            if (!moveItemStackTo(
                    stack,
                    0,
                    antennaSlots,
                    false
            )) {
                return ItemStack.EMPTY;
            }

        } else if (stack.getItem()
                instanceof ControllerItem) {

            if (!moveItemStackTo(
                    stack,
                    antennaSlots,
                    equipmentEnd,
                    false
            )) {
                return ItemStack.EMPTY;
            }

        } else {

            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {

            slot.set(ItemStack.EMPTY);

        } else {

            slot.setChanged();
        }

        if (original.getCount() == stack.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);

        return original;
    }
    public boolean canConfigurePort(int slot) {

        return ControllerConfiguration.canConfigure(
                getController(),
                getAntenna(slot)
        );
    }

    public AntennaConfiguration getPortConfiguration(int slot) {

        if (!(getAntenna(slot).getItem()
                instanceof AntennaItem antenna)) {

            return null;
        }

        AntennaConfiguration configuration =
                ControllerConfiguration.resolve(
                        getController(),
                        getAntenna(slot),
                        slot
                );

        if (configuration != null) {
            return configuration;
        }

        return AntennaConfiguration.defaults(
                slot,
                antennaSlots,
                antenna.getType()
        );
    }

    public int getActiveAntennas() {

        int active = 0;

        for (int i = 0; i < antennaSlots; i++) {

            AntennaConfiguration configuration =
                    ControllerConfiguration.resolve(
                            getController(),
                            getAntenna(i),
                            i
                    );

            if (configuration != null
                    && configuration.enabled()) {

                active++;
            }
        }

        return active;
    }

    public void savePort(
            ServerPlayer player,
            AntennaConfiguration configuration
    ) {

        if (player.containerMenu != this
                || !stillValid(player)) {

            return;
        }

        if (!(equipment instanceof TowerPlatformBlockEntity platform)) {
            return;
        }

        if (!TowerControllerService.save(
                platform,
                configuration
        )) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.port_rejected"
                    )
            );

            return;
        }

        broadcastChanges();
    }
}
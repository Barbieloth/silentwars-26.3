package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.momo.hardware.MomoHardware;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.registry.ModMenus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import me.barbieloth.silentwars.registry.ModItems;
import me.barbieloth.silentwars.momo.hardware.MomoServiceLayout;
import me.barbieloth.silentwars.momo.hardware.MomoWear;

public class MomoServiceMenu extends AbstractContainerMenu {

    public static final int WAKE_BUTTON = 10;
    public static final int REPAIR_BODY = 11;
    public static final int REPAIR_PART = 12;
    private final DataSlot bodyPercent = DataSlot.standalone();

    private final MomoEntity momo;
    private final Player viewer;

    private final DataSlot panels =
            DataSlot.standalone();

    private final DataSlot energy =
            DataSlot.standalone();

    private final DataSlot installed =
            DataSlot.standalone();
    private final DataSlot actionStatus =
            DataSlot.standalone();
    public MomoServiceMenu(
            int id,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {

        this(
                id,
                inventory,
                (MomoEntity) null
        );
    }

    public MomoServiceMenu(
            int id,
            Inventory inventory,
            MomoEntity momo
    ) {

        super(
                ModMenus.MOMO_SERVICE_MENU.get(),
                id
        );
        addDataSlot(actionStatus);
        this.momo = momo;
        this.viewer = inventory.player;

        SimpleContainer parts = momo == null
                ? new SimpleContainer(6)
                : momo.maintenance().getParts();

        for (MomoPart part : MomoPart.values()) {

            int index = part.ordinal();

            addSlot(
                    new Slot(
                            parts,
                            index,
                            MomoServiceLayout.hatch(index).slotX(),
                            MomoServiceLayout.hatch(index).slotY()
                    ) {

                        @Override
                        public boolean isActive() {

                            return isPanelOpen(index);
                        }

                        @Override
                        public boolean mayPlace(ItemStack stack) {

                            return canEdit(index)
                                    && !hasItem()
                                    && part.accepts(stack);
                        }

                        @Override
                        public boolean mayPickup(Player player) {

                            return canEdit(index)
                                    && stillValid(player);
                        }

                        @Override
                        public int getMaxStackSize() {

                            return 1;
                        }
                    }
            );
        }

        for (int row = 0; row < 3; row++) {

            for (int column = 0; column < 9; column++) {

                addSlot(
                        new Slot(
                                inventory,
                                9 + row * 9 + column,

                                MomoServiceLayout.INVENTORY_X
                                        + column * 18,

                                MomoServiceLayout.INVENTORY_Y
                                        + row * 18
                        )
                );
            }
        }

        for (int column = 0; column < 9; column++) {

            addSlot(
                    new Slot(
                            inventory,
                            column,

                            MomoServiceLayout.INVENTORY_X
                                    + column * 18,

                            MomoServiceLayout.HOTBAR_Y
                    )
            );
        }

        updateData();

        addDataSlot(panels);
        addDataSlot(energy);
        addDataSlot(installed);
        addDataSlot(bodyPercent);
    }

    public static void open(
            ServerPlayer player,
            MomoEntity momo
    ) {

        if (!momo.isAlive()
                || !momo.isServicing()
                || !momo.maintenance().canService(player)
                || player.level() != momo.level()
                || player.distanceToSqr(momo) > 64) {

            return;
        }

        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, p) ->
                                new MomoServiceMenu(
                                        id,
                                        inventory,
                                        momo
                                ),
                        Component.translatable(
                                "menu.silentwars.momo_service"
                        )
                ),
                buffer -> {}
        );
    }

    public boolean isPanelOpen(int index) {

        return (panels.get() & (1 << index)) != 0;
    }

    private boolean canEdit(int index) {

        if (momo == null) {

            return isPanelOpen(index);
        }

        return stillValid(viewer)
                && momo.maintenance().canService(viewer)
                && (momo.getServicePanels() & (1 << index)) != 0;
    }

    public int getBodyPercent() {

        return bodyPercent.get();
    }

    public int getEnergyPercent() {

        return energy.get();
    }

    public boolean canWake() {

        return panels.get() == 0
                && energy.get() >= 1
                && installed.get() == MomoHardware.ALL_PARTS
                && !hasBrokenPart();
    }

    private void updateData() {

        if (momo == null) {
            return;
        }

        panels.set(
                momo.getServicePanels()
        );

        energy.set(
                momo.maintenance().getPercent()
        );

        installed.set(
                momo.maintenance().getInstalledMask()
        );
        bodyPercent.set((int) Math.floor(100.0 * momo.getHealth() / momo.getMaxHealth()));
    }

    @Override
    public void broadcastChanges() {

        updateData();

        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {

        return momo == null
                || (momo.isAlive()
                && momo.isServicing()
                && momo.isOwner(player)
                && player.level() == momo.level()
                && player.distanceToSqr(momo) <= 64);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {

        if (!(player instanceof ServerPlayer serverPlayer)
                || player.containerMenu != this
                || momo == null
                || !stillValid(player)) {

            return false;
        }

        if (!momo.maintenance().canService(player)) {

            return finishAction(1);
        }

        if (id >= 0 && id < MomoPart.values().length) {

            if (!hasServiceTool()) {

                return finishAction(2);
            }

            return finishAction(
                    momo.maintenance().togglePanel(
                            serverPlayer,
                            id
                    ) ? 0 : 1
            );
        }

        if (id == REPAIR_BODY || (id >= REPAIR_PART && id < REPAIR_PART + MomoHardware.PART_COUNT)) {

            return repair(serverPlayer, id);
        }

        if (id != WAKE_BUTTON) {

            return false;
        }

        if (momo.getServicePanels() != 0) {

            return finishAction(3);
        }

        if (momo.maintenance().getInstalledMask()
                != MomoHardware.ALL_PARTS) {

            return finishAction(4);
        }

        if (momo.maintenance().getBrokenMask() != 0) {

            return finishAction(7);
        }

        if (momo.maintenance().getPercent() < 1) {

            return finishAction(5);
        }

        if (!momo.maintenance().wake(serverPlayer)) {

            return finishAction(6);
        }

        serverPlayer.closeContainer();

        return true;
    }

    private boolean repair(ServerPlayer player, int id) {

        if (!hasServiceTool()) {

            return finishAction(2);
        }

        var service = momo.maintenance();
        if (!service.atServiceBed()) {

            return finishAction(8);
        }

        boolean body = id == REPAIR_BODY;
        int index = id - REPAIR_PART;
        if (body && momo.getServicePanels() != 0) {

            return finishAction(3);
        }

        if (!body && (!canEdit(index) || !MomoPart.values()[index].accepts(getSlot(index).getItem()))) {

            return finishAction(4);
        }

        if (body ? momo.getHealth() >= momo.getMaxHealth() : getPartWear(index) == 0) {

            return finishAction(11);
        }

        ItemStack material = findMaterial(player, body ? Items.IRON_INGOT : Items.COPPER_INGOT);
        if (!player.isCreative() && material.isEmpty()) {

            return finishAction(body ? 9 : 10);
        }

        boolean changed = body
                ? service.repairBody()
                : service.repairComponent(MomoPart.values()[index]);

        if (!changed) {

            return finishAction(11);
        }

        if (!player.isCreative()) {

            material.shrink(1);
            player.getInventory().setChanged();
        }

        return finishAction(0);
    }

    private static ItemStack findMaterial(Player player, Item material) {

        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {

            ItemStack stack = inventory.getItem(i);
            if (stack.is(material)) {

                return stack;
            }
        }

        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int index
    ) {

        return ItemStack.EMPTY;
    }
    public int getPanelMask() {

        return panels.get() & 63;
    }

    public int getInstalledMask() {

        return installed.get() & 63;
    }

    public boolean isPartInstalled(int index) {

        return (getInstalledMask() & (1 << index)) != 0;
    }

    public boolean hasToolOnCursor() {

        return getCarried().is(
                ModItems.MOMO_SERVICE_TOOL.get()
        );
    }

    public int getInstalledCount() {

        return Integer.bitCount(
                getInstalledMask()
        );
    }
    public boolean isFor(MomoEntity entity) {

        return momo == entity;
    }

    public boolean hasServiceTool() {

        return hasToolOnCursor()
                || (getCarried().isEmpty()
                && (viewer.getMainHandItem().is(
                ModItems.MOMO_SERVICE_TOOL.get()
        )
                || viewer.getOffhandItem().is(
                ModItems.MOMO_SERVICE_TOOL.get()
        )));
    }

    public String getActionStatusKey() {

        return switch (actionStatus.get()) {

            case 1 -> "label.silentwars.momo_key_missing";
            case 2 -> "label.silentwars.momo_diag_tool";
            case 3 -> "label.silentwars.momo_diag_close";
            case 4 -> "label.silentwars.momo_service_missing_parts";
            case 5 -> "label.silentwars.momo_diag_low";
            case 6 -> "label.silentwars.momo_service_exit_blocked";
            case 7 -> "label.silentwars.momo_service_broken_parts";
            case 8 -> "label.silentwars.momo_repair_bed";
            case 9 -> "label.silentwars.momo_repair_iron";
            case 10 -> "label.silentwars.momo_repair_copper";
            case 11 -> "label.silentwars.momo_repair_none";

            default -> "";
        };
    }

    private boolean finishAction(int status) {

        actionStatus.set(status);

        broadcastChanges();

        return status == 0;
    }
    public int getPartWear(int index) {

        return MomoPart.getWear(
                getSlot(index).getItem()
        );
    }

    public boolean hasBrokenPart() {

        for (int i = 0; i < MomoHardware.PART_COUNT; i++) {

            if (isPartInstalled(i)
                    && getPartWear(i) >= MomoWear.MAX) {

                return true;
            }
        }

        return false;
    }
}

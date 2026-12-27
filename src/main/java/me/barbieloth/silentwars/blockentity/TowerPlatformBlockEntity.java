package me.barbieloth.silentwars.blockentity;

import me.barbieloth.silentwars.blocks.TowerPlatformBlock;
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import me.barbieloth.silentwars.service.TowerService;

public class TowerPlatformBlockEntity
        extends BlockEntity implements Container {

    private final int antennaSlots;

    private final NonNullList<ItemStack> items;

    public TowerPlatformBlockEntity(
            BlockPos pos,
            BlockState state
    ) {
        super(
                ModBlockEntities.TOWER_PLATFORM.get(),
                pos,
                state
        );

        TowerPlatformBlock platform =
                (TowerPlatformBlock) state.getBlock();

        this.antennaSlots = platform.getAntennaSlots();

        this.items = NonNullList.withSize(
                antennaSlots + 1,
                ItemStack.EMPTY
        );
    }

    public int getAntennaSlots() {
        return antennaSlots;
    }

    public int getControllerSlot() {
        return antennaSlots;
    }

    public ItemStack getController() {
        return items.get(getControllerSlot());
    }

    public ItemStack getAntenna(int slot) {

        if (slot < 0 || slot >= antennaSlots) {
            return ItemStack.EMPTY;
        }

        return items.get(slot);
    }

    public static boolean accepts(
            int slot,
            int antennaSlots,
            ItemStack stack
    ) {
        if (slot < 0 || slot > antennaSlots) {
            return false;
        }

        if (slot == antennaSlots) {
            return stack.getItem() instanceof ControllerItem;
        }

        return stack.getItem() instanceof AntennaItem;
    }

    @Override
    public boolean canPlaceItem(
            int slot,
            ItemStack stack
    ) {
        return accepts(
                slot,
                antennaSlots,
                stack
        );
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {

        for (ItemStack stack : items) {

            if (!stack.isEmpty()) {
                return false;
            }
        }

        return true;
    }

    @Override
    public ItemStack getItem(int slot) {

        if (slot < 0 || slot >= items.size()) {
            return ItemStack.EMPTY;
        }

        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(
            int slot,
            int amount
    ) {
        ItemStack removed = ContainerHelper.removeItem(
                items,
                slot,
                amount
        );

        if (!removed.isEmpty()) {
            setChanged();
        }

        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {

        ItemStack removed = ContainerHelper.takeItem(
                items,
                slot
        );

        if (!removed.isEmpty()) {
            setChanged();
        }

        return removed;
    }

    @Override
    public void setItem(
            int slot,
            ItemStack stack
    ) {
        if (slot < 0 || slot >= items.size()) {
            return;
        }

        if (!stack.isEmpty()
                && (!canPlaceItem(slot, stack)
                || stack.getCount() > 1)) {
            return;
        }

        items.set(slot, stack);

        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {

        return !isRemoved()
                && Container.stillValidBlockEntity(
                this,
                player
        );
    }

    @Override
    public void clearContent() {

        for (int i = 0; i < items.size(); i++) {
            items.set(i, ItemStack.EMPTY);
        }

        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {

        super.saveAdditional(output);

        ContainerHelper.saveAllItems(
                output,
                items
        );
    }

    @Override
    protected void loadAdditional(ValueInput input) {

        super.loadAdditional(input);

        for (int i = 0; i < items.size(); i++) {
            items.set(i, ItemStack.EMPTY);
        }

        ContainerHelper.loadAllItems(
                input,
                items
        );
    }

    @Override
    public void preRemoveSideEffects(
            BlockPos pos,
            BlockState state
    ) {

        if (getLevel() instanceof ServerLevel serverLevel) {

            Containers.dropContents(
                    serverLevel,
                    pos,
                    this
            );

            clearContent();

            TowerService.unregister(
                    serverLevel,
                    pos
            );
        }

        super.preRemoveSideEffects(pos, state);
    }
    @Override
    public CompoundTag getUpdateTag(
            HolderLookup.Provider registries
    ) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {

        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setChanged() {

        super.setChanged();

        if (getLevel() instanceof ServerLevel serverLevel
                && !isRemoved()
                && serverLevel.getBlockEntity(getBlockPos()) == this) {

            BlockState state = getBlockState();
            TowerService.capture(
                    serverLevel,
                    serverLevel,
                    this
            );
            serverLevel.sendBlockUpdated(
                    getBlockPos(),
                    state,
                    state,
                    Block.UPDATE_CLIENTS
            );
        }
    }
    @Override
    public void onLoad() {

        super.onLoad();

        if (getLevel() instanceof ServerLevel serverLevel) {

            TowerService.register(
                    serverLevel,
                    getBlockPos()
            );
        }
    }
}
package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.blockentity.MomoInactiveBlockEntity;
import me.barbieloth.silentwars.blocks.MomoInactiveBlock;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.registry.ModEntities;
import me.barbieloth.silentwars.registry.ModMenus;

import momo.motion.MomoDirector;
import me.barbieloth.silentwars.momo.MomoStoredData;
import me.barbieloth.silentwars.registry.ModItems;
import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class MomoActivationMenu extends AbstractContainerMenu {

    public static final int MAX_NAME_LENGTH = 24;

    private final MomoInactiveBlockEntity inactive;

    private final SimpleContainer keyContainer =
            new SimpleContainer(1);
    private final boolean registered;
    private final String storedName;
    public MomoActivationMenu(
            int containerId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {

        this(
                containerId,
                inventory,
                null,
                buffer.readBoolean(),
                buffer.readUtf(32767)
        );
    }

    public MomoActivationMenu(
            int containerId,
            Inventory inventory,
            MomoInactiveBlockEntity inactive
    ) {

        this(
                containerId,
                inventory,
                inactive,
                inactive.isRegistered(),
                inactive.isRegistered()
                        ? inactive.getStoredData().name()
                        : ""
        );
    }

    private MomoActivationMenu(
            int containerId,
            Inventory inventory,
            MomoInactiveBlockEntity inactive,
            boolean registered,
            String storedName
    ) {

        super(
                ModMenus.MOMO_ACTIVATION_MENU.get(),
                containerId
        );

        this.inactive = inactive;
        this.registered = registered;
        this.storedName = storedName;

        addKeySlot();
        addPlayerSlots(inventory);
    }

    private void addKeySlot() {

        addSlot(
                new Slot(keyContainer, 0, 184, 86) {

                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return acceptsKey(stack);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }

                    @Override
                    public int getMaxStackSize(ItemStack stack) {
                        return 1;
                    }
                }
        );
    }

    private void addPlayerSlots(Inventory inventory) {

        for (int row = 0; row < 3; row++) {

            for (int col = 0; col < 9; col++) {

                addSlot(
                        new Slot(
                                inventory,
                                col + row * 9 + 9,
                                29 + col * 18,
                                163 + row * 18
                        )
                );
            }
        }

        for (int col = 0; col < 9; col++) {

            addSlot(
                    new Slot(
                            inventory,
                            col,
                            29 + col * 18,
                            221
                    )
            );
        }
    }

    public boolean hasBlankKey() {

        return MomoKeyItem.isBlank(
                keyContainer.getItem(0)
        );
    }

    public static void open(
            ServerPlayer player,
            MomoInactiveBlockEntity inactive
    ) {

        if (inactive.isRegistered()
                && !inactive.isOwner(player)) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.momo_access_denied"
                    )
            );

            return;
        }

        boolean registered = inactive.isRegistered();

        String name = registered
                ? inactive.getStoredData().name()
                : "";

        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, p) ->
                                new MomoActivationMenu(
                                        id,
                                        inventory,
                                        inactive
                                ),
                        Component.translatable(
                                registered
                                        ? "menu.silentwars.momo_reactivation"
                                        : "menu.silentwars.momo_activation"
                        )
                ),
                buffer -> {
                    buffer.writeBoolean(registered);
                    buffer.writeUtf(name, 32767);
                }
        );
    }

    public static boolean validName(String name) {

        return name != null
                && !name.isBlank()
                && name.length() <= MAX_NAME_LENGTH
                && name.chars().noneMatch(
                Character::isISOControl
        );
    }

    @Override
    public boolean stillValid(Player player) {

        if (inactive == null) {
            return true;
        }

        var level = inactive.getLevel();
        var pos = inactive.getBlockPos();

        return level != null
                && player.level() == level
                && level.hasChunkAt(pos)
                && level.getBlockEntity(pos) == inactive
                && inactive.isRegistered() == registered
                && (!registered || inactive.isOwner(player))
                && player.distanceToSqr(
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5
        ) <= 64;
    }

    public void activate(
            ServerPlayer player,
            String input
    ) {

        if (player.containerMenu != this
                || inactive == null
                || !stillValid(player)
                || !hasAcceptedKey()
                || !getCarried().isEmpty()) {

            return;
        }

        if (!registered && !validName(input)) {
            return;
        }

        if (!(inactive.getLevel()
                instanceof ServerLevel level)) {

            return;
        }

        ItemStack key = keyContainer.getItem(0);

        MomoStoredData storedData =
                inactive.getStoredData();

        BlockPos pos = inactive.getBlockPos();
        BlockState state = level.getBlockState(pos);

        if (!level.getBlockState(pos.above()).isAir()) {

            showBlockedMessage(player);
            return;
        }

        MomoEntity momo = new MomoEntity(
                ModEntities.MOMO.get(),
                level
        );

        momo.absSnapTo(
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                state.getValue(
                        MomoInactiveBlock.FACING
                ).toYRot(),
                0
        );

        MomoIdentity identity;

        if (registered) {

            if (storedData == null
                    || !MomoKeyItem.matches(
                    key,
                    storedData.identity()
            )) {

                return;
            }

            identity = storedData.identity();

            momo.restoreStoredData(storedData);

            if (!identity.equals(momo.getIdentity())) {
                return;
            }

        } else {

            identity = MomoIdentity.create(
                    player.getUUID()
            );

            momo.setCustomName(
                    Component.literal(input.strip())
            );

            momo.setCustomNameVisible(true);

            if (!momo.initializeIdentity(identity)) {
                return;
            }
        }

        momo.setPersistenceRequired();

        if (!level.removeBlock(pos, false)) {
            return;
        }

        if (!level.noCollision(
                momo,
                momo.getBoundingBox()
        ) || !level.addFreshEntity(momo)) {

            restoreInactive(
                    player,
                    level,
                    pos,
                    state,
                    storedData
            );

            showBlockedMessage(player);

            player.closeContainer();

            return;
        }

        if (!registered) {

            if (keyContainer.getItem(0) != key
                    || !MomoKeyItem.bind(key, identity)) {

                momo.discard();

                restoreInactive(
                        player,
                        level,
                        pos,
                        state,
                        storedData
                );

                player.closeContainer();

                return;
            }
        }

        keyContainer.setChanged();

        momo.playAnimation(
                MomoDirector.Clip.BOOT_UP.ordinal()
        );

        player.closeContainer();
    }

    private void showBlockedMessage(ServerPlayer player) {

        player.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.momo_blocked"
                )
        );
    }

    @Override
    public void removed(Player player) {

        super.removed(player);

        if (player instanceof ServerPlayer) {

            clearContainer(player, keyContainer);
        }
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

        if (index == 0) {

            if (!moveItemStackTo(
                    stack,
                    1,
                    slots.size(),
                    true
            )) {
                return ItemStack.EMPTY;
            }

        } else if (acceptsKey(stack)) {

            if (!moveItemStackTo(
                    stack,
                    0,
                    1,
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

        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);

        return original;
    }
    public boolean isRegistered() {
        return registered;
    }

    public String getStoredName() {
        return storedName;
    }

    private boolean acceptsKey(ItemStack stack) {

        if (!registered) {
            return MomoKeyItem.isBlank(stack);
        }

        if (inactive != null) {

            MomoStoredData data =
                    inactive.getStoredData();

            return data != null
                    && MomoKeyItem.matches(
                    stack,
                    data.identity()
            );
        }

        return stack.getItem() instanceof MomoKeyItem
                && stack.getCount() == 1
                && MomoKeyItem.getData(stack) != null;
    }

    public boolean hasAcceptedKey() {

        return acceptsKey(
                keyContainer.getItem(0)
        );
    }
    private void restoreInactive(
            ServerPlayer player,
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            MomoStoredData data
    ) {

        if (level.getBlockState(pos).isAir()
                && level.setBlock(
                pos,
                state,
                Block.UPDATE_ALL
        )) {

            if (level.getBlockEntity(pos)
                    instanceof MomoInactiveBlockEntity restored) {

                restored.setStoredData(data);

                return;
            }

            if (level.getBlockState(pos).is(state.getBlock())) {
                level.removeBlock(pos, false);
            }
        }

        ItemStack stack = new ItemStack(
                ModItems.MOMO_INACTIVE.get()
        );

        if (data != null) {

            stack.set(
                    ModComponents.MOMO_STORED_DATA.get(),
                    data
            );
        }

        player.getInventory().add(stack);

        if (!stack.isEmpty()) {
            player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }
}
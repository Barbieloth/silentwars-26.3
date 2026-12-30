package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.momo.MomoWork;
import me.barbieloth.silentwars.registry.ModMenus;
import net.minecraft.core.GlobalPos;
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

import java.util.Objects;

public final class MomoCargoMenu extends AbstractContainerMenu {

    public static final int X = 21;
    public static final int CARGO_Y = 46;
    public static final int INVENTORY_Y = 128;
    public static final int HOTBAR_Y = 186;

    private final MomoEntity momo;
    private final Player viewer;
    private final DataSlot task = DataSlot.standalone();
    private final DataSlot error = DataSlot.standalone();
    private final GlobalPos target;

    private static boolean canAccess(Player player, MomoEntity momo) {
        return momo.isAlive() && player.isAlive() && !player.isSpectator() && momo.isOwner(player)
                && player.level() == momo.level() && player.distanceToSqr(momo) <= 64
                && !momo.isServicing() && !momo.isShuttingDown() && !momo.isTransferPending();
    }

    public static void open(ServerPlayer player, MomoEntity momo) {
        if (!canAccess(player, momo)) {
            return;
        }
        GlobalPos mark = MomoWork.markedTarget(momo, player);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new MomoCargoMenu(id, inventory, momo, mark),
                Component.translatable("menu.silentwars.momo_cargo")
        ), buffer -> {
            buffer.writeBoolean(mark != null);
            if (mark != null) {
                GlobalPos.STREAM_CODEC.encode(buffer, mark);
            }
        });
    }

    public MomoCargoMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, null, buffer.readBoolean() ? GlobalPos.STREAM_CODEC.decode(buffer) : null);
    }

    public MomoCargoMenu(int id, Inventory inventory, MomoEntity momo, GlobalPos target) {
        super(ModMenus.MOMO_CARGO_MENU.get(), id);
        this.momo = momo;
        this.viewer = inventory.player;
        this.target = target;
        var storage = momo == null ? new SimpleContainer(MomoWork.SIZE) : momo.work().cargo();
        task.set(momo == null ? 0 : momo.work().task());
        addDataSlot(task);
        addDataSlot(error);

        for (int i = 0; i < MomoWork.SIZE; i++) {
            addSlot(new Slot(storage, i, X + 18 * i, CARGO_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return editable() && MomoWork.accepts(stack);
                }

                @Override
                public boolean mayPickup(Player player) {
                    return player == viewer && editable();
                }
            });
        }
        for (int i = 0; i < 36; i++) {
            int y = i < 9 ? HOTBAR_Y : INVENTORY_Y + (i / 9 - 1) * 18;
            addSlot(new Slot(inventory, i, X + i % 9 * 18, y));
        }
    }

    public boolean isFor(MomoEntity entity) {
        return momo == entity;
    }

    public GlobalPos target() {
        return target;
    }

    public int task() {
        return momo == null ? task.get() : momo.work().task();
    }

    public boolean failed() {
        return error.get() != 0;
    }

    private boolean editable() {
        return task() == MomoWork.IDLE && stillValid(viewer);
    }

    @Override
    public boolean stillValid(Player player) {
        return viewer == player && (momo == null || canAccess(player, momo));
    }

    @Override
    public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer owner) || momo == null || player.containerMenu != this
                || !stillValid(player) || !getCarried().isEmpty()) {
            return false;
        }
        boolean marked = action == MomoWork.DELIVER || action == MomoWork.FETCH;
        if ((marked && !Objects.equals(target, MomoWork.markedTarget(momo, owner)))
                || !momo.work().assign(owner, action)) {
            error.set(1);
            broadcastChanges();
            return false;
        }
        error.set(0);
        task.set(momo.work().task());
        if (action != MomoWork.IDLE) {
            owner.closeContainer();
        } else {
            broadcastChanges();
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (player != viewer || !editable() || index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = getSlot(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack before = stack.copy();
        boolean moved = index < MomoWork.SIZE
                ? moveItemStackTo(stack, MomoWork.SIZE, slots.size(), true)
                : MomoWork.accepts(stack) && moveItemStackTo(stack, 0, MomoWork.SIZE, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return before;
    }
}

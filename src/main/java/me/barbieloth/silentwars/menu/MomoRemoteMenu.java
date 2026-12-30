package me.barbieloth.silentwars.menu;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.TransceiverItem;
import me.barbieloth.silentwars.momo.MomoRadio;
import me.barbieloth.silentwars.momo.MomoWork;
import me.barbieloth.silentwars.momo.behavior.MomoMode;
import me.barbieloth.silentwars.momo.hardware.MomoHardware;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class MomoRemoteMenu extends AbstractContainerMenu {

    public static final int MODE = 10;
    public static final int READY = 1;
    public static final int SERVICE = 2;
    public static final int FAULT = 3;
    public static final int BUSY = 4;
    public static final int INTERVAL = 10;

    private static final int SIGNAL = 0, RELAY = 1, FREQUENCY = 2, STATE = 3;
    private static final int X = 4, Y = 6, Z = 7, CHARGE = 9, BODY = 10;
    private static final int CURRENT_MODE = 11, TASK = 12, CARGO = 13, HOME = 14;
    private static final int RESULT = 15, MARKED = 16, WEAR = 17;
    private static final int TIER = WEAR + MomoHardware.PART_COUNT;
    private static final int COUNT = TIER + MomoHardware.PART_COUNT;

    private final SimpleContainerData data = new SimpleContainerData(COUNT);
    private final Player viewer;
    private final MomoEntity momo;
    private long nextUpdate;
    private long nextAction;
    private long clearResultAt;

    public static void open(ServerPlayer owner) {
        var key = owner.getMainHandItem();
        if (owner.getCooldowns().isOnCooldown(key)) {
            return;
        }
        owner.getCooldowns().addCooldown(key, INTERVAL);
        if (!(owner.getOffhandItem().getItem() instanceof TransceiverItem)) {
            owner.sendOverlayMessage(Component.translatable("message.silentwars.remote_radio"));
            return;
        }
        if (MomoRadio.frequency(owner) < 0) {
            owner.sendOverlayMessage(Component.translatable("message.silentwars.remote_frequency"));
            return;
        }
        var momo = MomoRadio.find(owner);
        if (momo == null) {
            owner.sendOverlayMessage(Component.translatable("message.silentwars.remote_missing"));
            return;
        }
        owner.openMenu(new SimpleMenuProvider(
                (id, inventory, player) -> new MomoRemoteMenu(id, inventory, momo),
                Component.translatable("menu.silentwars.momo_remote")
        ), buffer -> {});
    }

    public MomoRemoteMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, (MomoEntity) null);
    }

    public MomoRemoteMenu(int id, Inventory inventory, MomoEntity momo) {
        super(ModMenus.MOMO_REMOTE_MENU.get(), id);
        this.viewer = inventory.player;
        this.momo = momo;
        addDataSlots(data);
        if (momo != null && viewer instanceof ServerPlayer owner) {
            sample(owner);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return viewer == player && (momo == null || (player instanceof ServerPlayer owner
                && MomoRadio.authorized(owner, momo)));
    }

    // Local menus retain their eight-block limit. Remote actions recheck RF at execution.
    public static boolean inControlRange(ServerPlayer owner, MomoEntity target) {
        if (owner.containerMenu instanceof MomoRemoteMenu remote) {
            return remote.momo == target && remote.stillValid(owner) && remote.sample(owner);
        }
        return owner.distanceToSqr(target) <= 64;
    }

    private boolean sample(ServerPlayer owner) {
        nextUpdate = owner.level().getGameTime() + INTERVAL;
        var link = MomoRadio.link(owner, momo);
        if (link.percent() == 0) {
            for (int i = 0; i < COUNT; i++) {
                data.set(i, 0);
            }
            return false;
        }
        data.set(SIGNAL, link.percent());
        data.set(RELAY, link.relayed() ? 1 : 0);
        data.set(FREQUENCY, link.frequency());
        var service = momo.maintenance();
        int state = momo.isServicing() ? SERVICE
                : momo.isShuttingDown() || momo.isTransferPending() ? BUSY
                : service.hasPower() ? READY : FAULT;
        data.set(STATE, state);
        BlockPos pos = momo.blockPosition();
        writeCoordinate(X, pos.getX());
        data.set(Y, pos.getY());
        writeCoordinate(Z, pos.getZ());
        data.set(CHARGE, service.getPercent());
        data.set(BODY, (int) Math.floor(100.0 * momo.getHealth() / momo.getMaxHealth()));
        data.set(CURRENT_MODE, momo.getMode().id());
        data.set(TASK, momo.work().task());
        int occupied = 0;
        for (int i = 0; i < MomoWork.SIZE; i++) {
            if (!momo.work().cargo().getItem(i).isEmpty()) {
                occupied++;
            }
        }
        data.set(CARGO, occupied);
        data.set(HOME, momo.canReturnHome() ? 1 : 0);
        var mark = MomoWork.markedTarget(momo, owner);
        data.set(MARKED, mark != null && mark.dimension().equals(owner.level().dimension())
                && mark.pos().closerToCenterThan(momo.position(), MomoWork.RANGE) ? 1 : 0);
        for (int i = 0; i < MomoHardware.PART_COUNT; i++) {
            var part = service.getParts().getItem(i);
            data.set(WEAR + i, service.getWear(i));
            data.set(TIER + i, part.isEmpty() ? 0 : MomoPart.generation(part).ordinal() + 1);
        }
        return state == READY;
    }

    // Vanilla menu data packets transmit signed shorts.
    private void writeCoordinate(int index, int value) {
        data.set(index, (short) value);
        data.set(index + 1, value >> 16);
    }

    private int coordinate(int index) {
        return (data.get(index + 1) << 16) | (data.get(index) & 0xffff);
    }

    @Override
    public void broadcastChanges() {
        if (momo != null && viewer instanceof ServerPlayer owner) {
            long now = owner.level().getGameTime();
            if (now >= nextUpdate) {
                sample(owner);
            }
            if (now >= clearResultAt && result() != 0) {
                data.set(RESULT, 0);
            }
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer owner) || momo == null || player.containerMenu != this
                || !stillValid(owner) || owner.level().getGameTime() < nextAction) {
            return false;
        }
        boolean mode = id >= MODE && id < MODE + MomoMode.values().length;
        if (!mode && (id < MomoWork.IDLE || id > MomoWork.RETURN)) {
            return false;
        }
        nextAction = owner.level().getGameTime() + 5;
        boolean success = mode ? !momo.work().active() && momo.changeMode(owner, MomoMode.fromId(id - MODE))
                : momo.work().assign(owner, id);
        if (success) {
            data.set(CURRENT_MODE, momo.getMode().id());
            data.set(TASK, momo.work().task());
        }
        data.set(RESULT, success ? 1 : -1);
        clearResultAt = owner.level().getGameTime() + 40;
        broadcastChanges();
        return success;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    public int signal() { return data.get(SIGNAL); }
    public int frequency() { return data.get(FREQUENCY) & 0xffff; }
    public boolean relayed() { return data.get(RELAY) != 0; }
    public int state() { return data.get(STATE); }
    public BlockPos position() { return new BlockPos(coordinate(X), data.get(Y), coordinate(Z)); }
    public int charge() { return data.get(CHARGE); }
    public int body() { return data.get(BODY); }
    public MomoMode mode() { return MomoMode.fromId(data.get(CURRENT_MODE)); }
    public int task() { return data.get(TASK); }
    public int occupied() { return data.get(CARGO); }
    public boolean homeAvailable() { return data.get(HOME) != 0; }
    public boolean marked() { return data.get(MARKED) != 0; }
    public int result() { return data.get(RESULT); }
    public int wear(int index) { return data.get(WEAR + index); }
    public int tier(int index) { return data.get(TIER + index); }
}

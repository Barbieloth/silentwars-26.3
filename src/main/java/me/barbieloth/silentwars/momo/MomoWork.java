package me.barbieloth.silentwars.momo;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.menu.MomoRemoteMenu;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class MomoWork {

    public static final int SIZE = 9;
    public static final int RANGE = 32;
    public static final int IDLE = 0;
    public static final int DELIVER = 1;
    public static final int FETCH = 2;
    public static final int RETURN = 3;

    private final MomoEntity momo;
    private final SimpleContainer cargo = new SimpleContainer(SIZE);
    private int task;
    private GlobalPos target;
    private int elapsed;
    private GlobalPos collectedFrom;
    private final List<BlockPos> route = new ArrayList<>();

    public MomoWork(MomoEntity momo) {
        this.momo = momo;
    }

    public SimpleContainer cargo() {
        return cargo;
    }

    public int task() {
        return task;
    }

    public boolean active() {
        return task != IDLE;
    }

    public static boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && stack.canFitInsideContainerItems()
                && !stack.is(ModItems.MOMO_INACTIVE.get())
                && !stack.is(ModItems.MOMO_KEY.get())
                && !stack.has(ModComponents.MOMO_STORED_DATA.get());
    }

    public ItemContainerContents snapshot() {
        return ItemContainerContents.fromItems(cargo.getItems());
    }

    public void restore(ItemContainerContents contents) {
        contents.copyInto(cargo.getItems());
        cargo.setChanged();
    }

    public void save(ValueOutput output) {
        output.store("momo_cargo", ItemContainerContents.CODEC, snapshot());
        output.putInt("momo_task", task);
        output.storeNullable("momo_collected", GlobalPos.CODEC, collectedFrom);
        output.store("momo_route", BlockPos.CODEC.listOf(0, MomoMemory.LIMIT), route);
        output.storeNullable("momo_target", GlobalPos.CODEC, target);
    }

    public void load(ValueInput input) {
        restore(input.read("momo_cargo", ItemContainerContents.CODEC).orElse(ItemContainerContents.EMPTY));
        task = input.getIntOr("momo_task", IDLE);
        collectedFrom = task == RETURN ? input.read("momo_collected", GlobalPos.CODEC).orElse(null) : null;
        route.clear();
        route.addAll(input.read("momo_route", BlockPos.CODEC.listOf(0, MomoMemory.LIMIT)).orElse(List.of()));
        target = input.read("momo_target", GlobalPos.CODEC).orElse(null);
        elapsed = 0;
        if (task == RETURN) {
            target = null;
        } else if ((task != DELIVER && task != FETCH) || target == null) {
            task = IDLE;
            target = null;
        }
    }

    public static GlobalPos markedTarget(MomoEntity momo, ServerPlayer owner) {
        ItemStack key = owner.getMainHandItem();
        if (!momo.isAccessKey(key)) {
            key = owner.getOffhandItem();
        }
        return momo.isAccessKey(key) ? key.get(ModComponents.MOMO_TARGET.get()) : null;
    }

    private static BaseContainerBlockEntity accessible(ServerLevel level, BlockPos pos, ServerPlayer owner) {
        if (!level.hasChunkAt(pos) || !level.mayInteract(owner, pos)
                || !owner.mayBuild() || owner.isSpectator()
                || !(level.getBlockEntity(pos) instanceof BaseContainerBlockEntity block)
                || block.isLocked() || !block.canOpen(owner)) {
            return null;
        }
        if (block instanceof RandomizableContainerBlockEntity random && random.getLootTable() != null) {
            return null;
        }
        return block;
    }

    public static Container equipment(ServerLevel level, BlockPos pos, ServerPlayer owner) {
        var block = accessible(level, pos, owner);
        if (block instanceof ChestBlockEntity && block.getBlockState().getBlock() instanceof ChestBlock chest) {
            var state = block.getBlockState();
            if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                var other = pos.relative(ChestBlock.getConnectedDirection(state));
                if (!(accessible(level, other, owner) instanceof ChestBlockEntity)) {
                    return null;
                }
            }
            return ChestBlock.getContainer(chest, state, level, pos, false);
        }
        return block instanceof BarrelBlockEntity || block instanceof HopperBlockEntity
                || block instanceof AbstractFurnaceBlockEntity ? block : null;
    }

    public boolean assign(ServerPlayer owner, int action) {
        if (!(momo.level() instanceof ServerLevel level) || owner.level() != level
                || !momo.isOwner(owner) || !momo.isAlive() || !owner.isAlive() || owner.isSpectator()
                || !MomoRemoteMenu.inControlRange(owner, momo) || momo.isServicing() || momo.isTransferPending()
                || momo.isShuttingDown() || action < IDLE || action > RETURN) {
            return false;
        }
        if (action == IDLE) {
            if (!active()) {
                return false;
            }
            remember(owner, "cancelled");
            cancel();
            return true;
        }
        boolean validLoad = action == FETCH ? cargo.isEmpty() : !cargo.isEmpty();
        if (active() || !momo.maintenance().hasPower() || !momo.canAdminister(owner) || !validLoad) {
            return false;
        }

        GlobalPos mark = action == RETURN ? null : markedTarget(momo, owner);
        if (action != RETURN && (mark == null || !mark.dimension().equals(level.dimension())
                || !mark.pos().closerToCenterThan(momo.position(), RANGE)
                || equipment(level, mark.pos(), owner) == null)) {
            return false;
        }
        if (!momo.mind().accepts(owner, mark)) {
            return false;
        }
        route.clear();
        task = action;
        target = mark;
        elapsed = 0;
        return true;
    }

    public void cancel() {
        if (active()) {
            momo.getNavigation().stop();
        }
        task = IDLE;
        route.clear();
        collectedFrom = null;
        target = null;
        elapsed = 0;
    }

    private void remember(ServerPlayer owner, String result) {
        GlobalPos destination = collectedFrom != null ? collectedFrom : target;
        momo.mind().record(collectedFrom != null ? FETCH : task, result,
                destination != null ? destination : new GlobalPos(owner.level().dimension(), owner.blockPosition()), route);
    }

    private void finish(ServerPlayer owner, String result) {
        remember(owner, result);
        cancel();
        owner.sendSystemMessage(Component.translatable("message.silentwars.work_" + result));
    }

    // Called by the server behavior controller only while Momo is free to move.
    public void tick(ServerPlayer owner) {
        if (!active() || !(momo.level() instanceof ServerLevel level)) {
            return;
        }
        if (owner == null || !momo.isOwner(owner) || owner.isSpectator()
                || !owner.isAlive() || owner.level() != level) {
            momo.getNavigation().stop();
            return;
        }

        BlockPos pos = task == RETURN ? owner.blockPosition() : target.pos();
        if (++elapsed > 600 || !level.hasChunkAt(pos)
                || (target != null && !target.dimension().equals(level.dimension()))) {
            finish(owner, "unreachable");
            return;
        }
        if (!pos.closerToCenterThan(momo.position(), RANGE + 2)) {
            if (task != RETURN || !MomoRadio.authorized(owner, momo)
                    || (elapsed % 20 == 1 && !MomoRadio.approach(owner, momo, 1.0))) {
                finish(owner, "unreachable");
            }
            return;
        }

        if (target != null && (route.isEmpty() || route.getLast().distSqr(momo.blockPosition()) >= 9)
                && route.size() < MomoMemory.LIMIT) {
            route.add(momo.blockPosition());
        }
        Vec3 point = task == RETURN ? owner.getEyePosition() : Vec3.atCenterOf(pos);
        if (momo.getEyePosition().distanceToSqr(point) > 5.0625 || !visible(level, point, pos)) {
            if (elapsed % 20 == 1 || (elapsed % 5 == 1 && momo.getNavigation().isDone())) {
                var path = target == null ? momo.getNavigation().createPath(pos, 1) : momo.mind().route(target);
                if (path != null && !momo.mind().safe(path)) {
                    finish(owner, "risk");
                    return;
                }
                if (path != null) {
                    momo.getNavigation().moveTo(path, momo.mind().speed());
                }
            }
            return;
        }

        momo.getNavigation().stop();
        if (task == RETURN) {
            giveToOwner(owner);
            finish(owner, cargo.isEmpty() ? "done" : "leftover");
            return;
        }
        var block = equipment(level, pos, owner);
        if (block == null) {
            finish(owner, "unavailable");
        } else if (task == FETCH) {
            if (!takeOneStack(block)) {
                finish(owner, "empty");
                return;
            }
            collectedFrom = target;
            task = RETURN;
            target = null;
            elapsed = 0;
        } else {
            unload(level, block);
            finish(owner, cargo.isEmpty() ? "done" : "leftover");
        }
    }

    private boolean visible(ServerLevel level, Vec3 point, BlockPos pos) {
        var hit = level.clip(new ClipContext(momo.getEyePosition(), point,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, momo));
        return hit.getType() == HitResult.Type.MISS || (task != RETURN && hit.getBlockPos().equals(pos));
    }

    private boolean takeOneStack(Container block) {
        if (!cargo.isEmpty()) {
            return false;
        }
        // Furnaces expose only their finished product to a collection order.
        for (int i = block instanceof AbstractFurnaceBlockEntity ? 2 : 0; i < block.getContainerSize(); i++) {
            ItemStack stack = block.getItem(i);
            if (accepts(stack) && block.canTakeItem(cargo, i, stack)) {
                ItemStack taken = block.removeItem(i, Math.min(stack.getCount(), cargo.getMaxStackSize(stack)));
                cargo.setItem(0, taken);
                block.setChanged();
                return !taken.isEmpty();
            }
        }
        return false;
    }

    private static boolean canCook(ServerLevel level, AbstractFurnaceBlockEntity furnace, ItemStack stack) {
        var input = new SingleRecipeInput(stack);
        var recipes = level.recipeAccess();
        if (furnace instanceof BlastFurnaceBlockEntity) {
            return recipes.getRecipeFor(RecipeType.BLASTING, input, level).isPresent();
        }
        if (furnace instanceof SmokerBlockEntity) {
            return recipes.getRecipeFor(RecipeType.SMOKING, input, level).isPresent();
        }
        return recipes.getRecipeFor(RecipeType.SMELTING, input, level).isPresent();
    }

    private void unload(ServerLevel level, Container block) {
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = cargo.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            Direction face = Direction.UP;
            if (block instanceof AbstractFurnaceBlockEntity furnace && !canCook(level, furnace, stack)) {
                if (!stack.has(DataComponents.COOKING_FUEL)) {
                    continue;
                }
                face = Direction.NORTH;
            }
            cargo.setItem(i, HopperBlockEntity.addItem(cargo, block, stack, face));
        }
        block.setChanged();
    }

    private void giveToOwner(ServerPlayer owner) {
        var inventory = owner.getInventory();
        // Never use creative-mode overflow deletion or equipment slots.
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = cargo.getItem(i);
            for (int slot = 0; slot < 36 && !stack.isEmpty(); slot++) {
                ItemStack existing = inventory.getItem(slot);
                if (existing.isEmpty()) {
                    inventory.setItem(slot, stack.copyAndClear());
                } else if (ItemStack.isSameItemSameComponents(existing, stack)) {
                    int count = Math.min(stack.getCount(), Math.max(0, inventory.getMaxStackSize(stack) - existing.getCount()));
                    existing.grow(count);
                    stack.shrink(count);
                }
            }
        }
        inventory.setChanged();
        cargo.setChanged();
    }
}

package me.barbieloth.silentwars.gametest;

import io.netty.buffer.Unpooled;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.menu.MomoCargoMenu;
import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.momo.MomoStoredData;
import me.barbieloth.silentwars.momo.MomoWork;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

import static me.barbieloth.silentwars.gametest.MomoDamageTests.check;
import static me.barbieloth.silentwars.gametest.MomoDamageTests.spawn;
import static me.barbieloth.silentwars.momo.MomoWork.*;

final class MomoWorkTests {

    private record Setup(MomoEntity momo, ServerPlayer owner, BlockPos pos, BaseContainerBlockEntity block) {
        MomoWork work() {
            return momo.work();
        }

        MomoCargoMenu open() {
            var menu = new MomoCargoMenu(1, owner.getInventory(), momo, markedTarget(momo, owner));
            owner.containerMenu = menu;
            return menu;
        }
    }

    private static Setup setup(GameTestHelper helper, Block block, int distance) {
        var level = helper.getLevel();
        var momo = spawn(helper);
        var owner = helper.makeMockServerPlayerInLevel();
        owner.setPos(momo.position().add(0, 0, 1));
        var identity = new MomoIdentity(owner.getUUID(), UUID.randomUUID(), UUID.randomUUID());
        momo.initializeIdentity(identity);
        var key = ModItems.MOMO_KEY.toStack();
        MomoKeyItem.bind(key, identity);
        owner.setItemInHand(InteractionHand.MAIN_HAND, key);
        var pos = momo.blockPosition().east(distance);
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        owner.setShiftKeyDown(true);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        key.getItem().useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, hit));
        owner.setShiftKeyDown(false);
        check(new GlobalPos(level.dimension(), pos).equals(markedTarget(momo, owner)), "mark equipment");
        return new Setup(momo, owner, pos, (BaseContainerBlockEntity) level.getBlockEntity(pos));
    }

    static void cargo(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        var menu = s.open();
        var owner = s.owner;
        owner.getInventory().setItem(3, new ItemStack(Items.APPLE, 18));
        check(!menu.quickMoveStack(owner, SIZE + 3).isEmpty(), "load cargo");
        check(s.work().cargo().getItem(0).getCount() == 18 && owner.getInventory().getItem(3).isEmpty(),
                "item conservation");
        check(!menu.getSlot(1).mayPlace(owner.getMainHandItem())
                && !menu.getSlot(1).mayPlace(ModItems.MOMO_INACTIVE.toStack()), "reject recursive cargo");
        check(!menu.quickMoveStack(owner, 0).isEmpty() && s.work().cargo().isEmpty(), "unload cargo");
        check(!menu.clickMenuButton(owner, DELIVER), "cannot deliver nothing");
    }

    static void overflow(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        for (int i = 1; i < 36; i++) {
            s.owner.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        s.block.setItem(0, new ItemStack(Items.APPLE, 7));
        check(s.work().assign(s.owner, FETCH), "collect with full inventory");
        s.work().tick(s.owner);
        s.work().tick(s.owner);
        check(!s.work().active() && s.work().cargo().countItem(Items.APPLE) == 7
                && s.block.isEmpty(), "full recipient keeps cargo on Momo");
        check(s.work().assign(s.owner, DELIVER), "deliver remainder");
        helper.getLevel().removeBlock(s.pos, false);
        s.work().tick(s.owner);
        check(!s.work().active() && s.work().cargo().countItem(Items.APPLE) == 7, "target removed");
    }

    static void blocked(GameTestHelper helper) {
        var s = setup(helper, Blocks.CHEST, 1);
        helper.getLevel().setBlockAndUpdate(s.pos.above(), Blocks.STONE.defaultBlockState());
        check(!s.work().assign(s.owner, FETCH), "blocked chest");
        helper.getLevel().removeBlock(s.pos.above(), false);
        check(s.work().assign(s.owner, FETCH), "open chest");
        s.work().tick(null);
        check(s.work().active(), "no owner pauses order");
        s.work().tick(s.owner);
        check(!s.work().active() && s.work().cargo().isEmpty(), "empty chest");
    }

    static void shipment(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        for (int i = 0; i < s.block.getContainerSize(); i++) {
            s.block.setItem(i, new ItemStack(Items.STONE, 64));
        }
        s.block.setItem(0, new ItemStack(Items.APPLE, 60));
        s.work().cargo().setItem(0, new ItemStack(Items.APPLE, 10));
        check(s.work().assign(s.owner, DELIVER), "delivery order");
        s.work().tick(s.owner);
        check(s.block.getItem(0).getCount() == 64 && s.work().cargo().getItem(0).getCount() == 6
                && !s.work().active(), "partial delivery");
        check(s.work().assign(s.owner, RETURN), "bring back");
        s.work().tick(s.owner);
        check(s.owner.getInventory().countItem(Items.APPLE) == 6 && s.work().cargo().isEmpty(), "return");
    }

    static void furnace(GameTestHelper helper) {
        var s = setup(helper, Blocks.FURNACE, 1);
        s.work().cargo().setItem(0, new ItemStack(Items.DIAMOND, 1));
        check(s.work().assign(s.owner, DELIVER), "incompatible load");
        s.work().tick(s.owner);
        check(s.block.isEmpty() && s.work().cargo().getItem(0).is(Items.DIAMOND), "invalid furnace input");
        s.work().cargo().setItem(0, new ItemStack(Items.RAW_IRON, 5));
        s.work().cargo().setItem(1, new ItemStack(Items.COAL, 2));
        check(s.work().assign(s.owner, DELIVER), "load furnace");
        s.work().tick(s.owner);
        check(s.block.getItem(0).is(Items.RAW_IRON) && s.block.getItem(1).is(Items.COAL)
                && s.work().cargo().isEmpty(), "input and fuel");
        s.block.setItem(2, new ItemStack(Items.IRON_INGOT, 3));
        check(s.work().assign(s.owner, FETCH), "collect output");
        s.work().tick(s.owner);
        check(s.work().task() == RETURN && s.block.getItem(2).isEmpty(), "return leg");
        s.work().tick(s.owner);
        check(s.owner.getInventory().countItem(Items.IRON_INGOT) == 3 && s.block.getItem(0).getCount() == 5
                && s.block.getItem(1).getCount() == 2, "only collect output");
    }

    static void persistence(GameTestHelper helper) {
        var s = setup(helper, Blocks.CHEST, 1);
        var registry = helper.getLevel().registryAccess();
        var part = MomoPart.HEAD.createStack(MomoGeneration.MK_III, 1234);
        s.work().cargo().setItem(8, part);
        check(s.work().assign(s.owner, DELIVER), "persist order");
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
        s.work().save(out);
        s.work().cancel();
        s.work().cargo().clearContent();
        s.work().load(TagValueInput.create(ProblemReporter.DISCARDING, registry, out.buildResult()));
        check(s.work().task() == DELIVER && ItemStack.matches(part, s.work().cargo().getItem(8)), "saved order");

        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry);
        try {
            MomoStoredData.STREAM_CODEC.encode(buffer, s.momo.createStoredData());
            var data = MomoStoredData.STREAM_CODEC.decode(buffer);
            var restored = spawn(helper);
            restored.restoreStoredData(data);
            check(ItemStack.matches(part, restored.work().cargo().getItem(8)), "shutdown cargo");
        } finally {
            buffer.release();
        }
        s.work().tick(s.owner);
        check(ItemStack.matches(part, s.block.getItem(0)) && s.work().cargo().isEmpty(), "resume order");
    }

    static void access(GameTestHelper helper) {
        var s = setup(helper, Blocks.HOPPER, 1);
        var menu = s.open();
        check(!menu.clickMenuButton(s.owner, 99), "invalid action");
        var stranger = helper.makeMockServerPlayerInLevel();
        check(!menu.stillValid(stranger) && !s.work().assign(stranger, FETCH), "wrong owner");
        check(s.work().assign(s.owner, FETCH) && !menu.getSlot(0).mayPickup(s.owner), "locked cargo");
        check(menu.clickMenuButton(s.owner, IDLE) && !s.work().active(), "cancel");
        var key = s.owner.getMainHandItem();
        key.set(ModComponents.MOMO_TARGET.get(), new GlobalPos(helper.getLevel().dimension(), s.pos.east(60)));
        check(!s.work().assign(s.owner, FETCH), "distant destination");
        s.owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(!s.work().assign(s.owner, FETCH), "missing key");
    }

    static void death(GameTestHelper helper) {
        var momo = spawn(helper);
        var level = helper.getLevel();
        momo.work().cargo().setItem(8, new ItemStack(Items.EMERALD, 37));
        momo.hurtServer(level, level.damageSources().genericKill(), 100);
        int count = level.getEntitiesOfClass(ItemEntity.class, momo.getBoundingBox().inflate(2))
                .stream().map(ItemEntity::getItem).filter(item -> item.is(Items.EMERALD))
                .mapToInt(ItemStack::getCount).sum();
        check(count == 37 && momo.work().cargo().isEmpty(), "drop cargo once on death");
    }

    static void route(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 4);
        for (int x = -1; x <= 5; x++) {
            for (int z = -1; z <= 1; z++) {
                helper.getLevel().setBlockAndUpdate(s.momo.blockPosition().offset(x, -1, z),
                        Blocks.STONE.defaultBlockState());
            }
        }
        s.block.setItem(0, new ItemStack(Items.DIAMOND, 3));
        var menu = s.open();
        check(menu.clickMenuButton(s.owner, FETCH), "accept menu order");
        helper.succeedWhen(() -> {
            helper.assertTrue(!s.work().active(), "still travelling " + s.momo.position());
            helper.assertTrue(s.owner.getInventory().countItem(Items.DIAMOND) == 3
                    && s.block.isEmpty() && s.work().cargo().isEmpty(), "complete round trip");
        });
    }
}

package me.barbieloth.silentwars.gametest;

import me.barbieloth.silentwars.blocks.MomoServiceBedBlock;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoServiceLayout;
import me.barbieloth.silentwars.momo.hardware.MomoWear;
import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.UUID;

import static me.barbieloth.silentwars.gametest.MomoDamageTests.check;
import static me.barbieloth.silentwars.gametest.MomoDamageTests.spawn;
import static me.barbieloth.silentwars.menu.MomoServiceMenu.REPAIR_BODY;
import static me.barbieloth.silentwars.menu.MomoServiceMenu.REPAIR_PART;

final class MomoRepairTests {

    private record Station(MomoEntity momo, ServerPlayer owner, MomoServiceMenu menu, BlockPos head) {

        boolean click(int action) {
            return menu.clickMenuButton(owner, action);
        }
    }

    private static Station setup(GameTestHelper helper, GameType mode) {

        var level = helper.getLevel();
        var momo = spawn(helper);
        var owner = (ServerPlayer) helper.makeMockServerPlayer(mode);
        owner.setPos(momo.position());
        var identity = new MomoIdentity(owner.getUUID(), UUID.randomUUID(), UUID.randomUUID());
        momo.initializeIdentity(identity);
        var key = ModItems.MOMO_KEY.toStack();
        MomoKeyItem.bind(key, identity);
        owner.setItemInHand(InteractionHand.MAIN_HAND, key);
        owner.setItemInHand(InteractionHand.OFF_HAND, ModItems.MOMO_SERVICE_TOOL.toStack());

        BlockPos head = momo.blockPosition();
        level.setBlockAndUpdate(head, ModBlocks.MOMO_SERVICE_BED.get().defaultBlockState()
                .setValue(MomoServiceBedBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(head.south(), ModBlocks.MOMO_SERVICE_BED_END.get().defaultBlockState()
                .setValue(MomoServiceBedBlock.FACING, Direction.NORTH));
        check(momo.maintenance().dock(owner, head), "dock on complete bed");
        var menu = new MomoServiceMenu(1, owner.getInventory(), momo);
        owner.containerMenu = menu;
        return new Station(momo, owner, menu, head);
    }

    static void body(GameTestHelper helper) {

        var station = setup(helper, GameType.SURVIVAL);
        var momo = station.momo();
        var before = momo.maintenance().snapshot();
        momo.setHealth(15.5F);
        check(!station.click(REPAIR_BODY), "missing iron");
        var iron = new ItemStack(Items.IRON_INGOT, 3);
        station.owner().getInventory().setItem(3, iron);
        check(station.click(0) && !station.click(REPAIR_BODY) && station.click(0), "open hatch");
        check(station.click(REPAIR_BODY) && momo.getHealth() == 19.5F
                && station.menu().getBodyPercent() == 97, "partial body repair");
        check(station.click(REPAIR_BODY) && momo.getHealth() == momo.getMaxHealth(), "health cap");
        check(!station.click(REPAIR_BODY) && iron.getCount() == 1, "no waste at full health");
        check(before.equals(momo.maintenance().snapshot()), "body must not change hardware");
        check(momo.createStoredData().health() == 20, "stored health");
    }

    static void components(GameTestHelper helper) {

        var station = setup(helper, GameType.SURVIVAL);
        var service = station.momo().maintenance();
        var copper = new ItemStack(Items.COPPER_INGOT, 11);
        station.owner().getInventory().setItem(3, copper);
        for (var part : MomoPart.values()) {
            int index = part.ordinal();
            int action = REPAIR_PART + index;
            var stack = part.createStack(MomoGeneration.MK_III, index == 1 ? MomoWear.MAX : 250);
            service.getParts().setItem(index, stack);
            check(!station.click(action), "closed panel " + part);
            check(station.click(index) && station.click(action), "repair " + part);
            if (index == 1) {
                check(service.getWear(index) == 7500 && service.getBrokenMask() == 0, "recover failed CPU");
                check(station.click(action) && station.click(action) && station.click(action), "finish CPU");
            }
            check(!station.click(action) && service.getWear(index) == 0, "wear floor " + part);
            check(MomoPart.generation(service.getParts().getItem(index)) == MomoGeneration.MK_III,
                    "preserve generation " + part);
            check(station.click(index), "close panel");
        }
        check(copper.getCount() == 2 && service.canWake(), "cost and readiness");
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        service.save(output);
        var snapshot = service.snapshot();
        service.getParts().clearContent();
        service.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(),
                output.buildResult()));
        check(service.snapshot().equals(snapshot) && service.canWake(), "repair persistence");
        helper.getLevel().setBlockAndUpdate(station.head().east().below(), Blocks.STONE.defaultBlockState());
        check(service.wake(station.owner()) && !station.momo().isNoAi(), "restart after repair");
    }

    static void access(GameTestHelper helper) {

        var station = setup(helper, GameType.SURVIVAL);
        var player = station.owner();
        var service = station.momo().maintenance();
        service.getParts().setItem(0, MomoPart.CHEST.createStack(5000));
        check(station.click(0) && !station.click(REPAIR_PART), "missing copper");
        var copper = new ItemStack(Items.COPPER_INGOT, 2);
        player.getInventory().setItem(3, copper);
        check(!station.click(-1) && !station.click(REPAIR_PART + 6)
                && !station.click(Integer.MAX_VALUE), "invalid actions");
        var stranger = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
        stranger.setPos(station.momo().position());
        stranger.containerMenu = station.menu();
        check(!station.menu().clickMenuButton(stranger, REPAIR_PART), "foreign player");
        var key = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.MOMO_KEY.toStack());
        check(!station.click(REPAIR_PART), "invalid key");
        player.setItemInHand(InteractionHand.MAIN_HAND, key);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        check(!station.click(REPAIR_PART), "missing tool");
        player.setItemInHand(InteractionHand.OFF_HAND, ModItems.MOMO_SERVICE_TOOL.toStack());
        player.setPos(station.momo().position().add(20, 0, 0));
        check(!station.click(REPAIR_PART), "too far");
        player.setPos(station.momo().position());
        player.containerMenu = player.inventoryMenu;
        check(!station.click(REPAIR_PART), "stale menu");
        player.containerMenu = station.menu();
        helper.getLevel().removeBlock(station.head().south(), false);
        check(!station.click(REPAIR_PART), "broken bed");
        check(copper.getCount() == 2 && service.getWear(0) == 5000, "denials must not mutate");
    }

    static void creative(GameTestHelper helper) {

        var station = setup(helper, GameType.CREATIVE);
        station.momo().setHealth(10);
        check(station.click(REPAIR_BODY) && station.momo().getHealth() == 14, "creative body");
        var parts = station.momo().maintenance().getParts();
        parts.setItem(0, ItemStack.EMPTY);
        check(station.click(0) && !station.click(REPAIR_PART), "missing part");
        parts.setItem(0, MomoPart.CHEST.createStack(8000));
        check(station.click(REPAIR_PART) && station.momo().maintenance().getWear(0) == 5500,
                "creative component");
        var box = MomoServiceLayout.REPAIR;
        check(box.contains(172, 99) && !box.contains(300, 99) && !box.contains(172, 112)
                && box.y() + box.height() < MomoServiceLayout.WAKE.y(), "repair hitbox");
    }
}

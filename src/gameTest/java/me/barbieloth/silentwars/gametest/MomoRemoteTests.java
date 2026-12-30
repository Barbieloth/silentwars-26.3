package me.barbieloth.silentwars.gametest;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.menu.MomoRemoteMenu;
import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.momo.MomoRadio;
import me.barbieloth.silentwars.momo.MomoWork;
import me.barbieloth.silentwars.momo.behavior.MomoMode;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoHardware;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoWear;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModItems;
import me.barbieloth.silentwars.signal.Frequency;
import me.barbieloth.silentwars.tower.TowerData;
import me.barbieloth.silentwars.tower.TowerStorage;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.antenna.AntennaType;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

import java.util.List;
import java.util.UUID;

import static me.barbieloth.silentwars.gametest.MomoDamageTests.check;
import static me.barbieloth.silentwars.gametest.MomoDamageTests.spawn;

final class MomoRemoteTests {

    private record Setup(MomoEntity momo, ServerPlayer owner, ItemStack key, ItemStack radio) {
        MomoRemoteMenu open() {
            var menu = new MomoRemoteMenu(1, owner.getInventory(), momo);
            owner.containerMenu = menu;
            return menu;
        }

        void distance(int blocks) {
            owner.setPos(momo.position().add(0, blocks, 0));
        }
    }

    private static Setup setup(GameTestHelper helper) {
        var momo = spawn(helper);
        var owner = helper.makeMockServerPlayerInLevel();
        var identity = MomoIdentity.create(owner.getUUID());
        momo.initializeIdentity(identity);
        var key = ModItems.MOMO_KEY.toStack();
        MomoKeyItem.bind(key, identity);
        var radio = ModItems.TRANSCEIVER.toStack();
        owner.setItemInHand(InteractionHand.MAIN_HAND, key);
        owner.setItemInHand(InteractionHand.OFF_HAND, radio);
        var setup = new Setup(momo, owner, key, radio);
        setup.distance(16);
        return setup;
    }

    static void telemetry(GameTestHelper helper) {
        var s = setup(helper);
        s.momo.setHealth(15);
        s.momo.work().cargo().setItem(3, new ItemStack(Items.COAL, 7));
        s.momo.maintenance().getParts().setItem(1, MomoPart.HEAD.createStack(MomoGeneration.MK_III, 8134));
        s.key.getItem().use(helper.getLevel(), s.owner, InteractionHand.MAIN_HAND);
        check(s.owner.containerMenu instanceof MomoRemoteMenu, "key opens remote");
        var menu = (MomoRemoteMenu) s.owner.containerMenu;
        check(menu.position().equals(s.momo.blockPosition()) && menu.frequency() == Frequency.ofChannel(1),
                "coordinates and unsigned frequency");
        check(menu.body() == 75 && menu.charge() == 100 && menu.occupied() == 1, "body, charge, cargo");
        check(menu.tier(1) == 3 && menu.wear(1) == 8134 && menu.state() == MomoRemoteMenu.READY,
                "generation and wear");
        check(menu.slots.isEmpty(), "no remote inventory slots");
    }

    static void access(GameTestHelper helper) {
        var s = setup(helper);
        var menu = s.open();
        var stranger = helper.makeMockServerPlayerInLevel();
        stranger.setItemInHand(InteractionHand.MAIN_HAND, s.key.copy());
        stranger.setItemInHand(InteractionHand.OFF_HAND, s.radio.copy());
        check(!menu.stillValid(stranger) && MomoRadio.find(stranger) == null, "owner check");
        s.owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.MOMO_KEY.toStack());
        check(!menu.stillValid(s.owner) && !menu.clickMenuButton(s.owner, 11), "key revoked");
        s.owner.setItemInHand(InteractionHand.MAIN_HAND, s.key);
        s.owner.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        check(!menu.stillValid(s.owner), "radio removed");
        s.owner.setItemInHand(InteractionHand.OFF_HAND, s.radio);
        s.owner.containerMenu = s.owner.inventoryMenu;
        check(!menu.clickMenuButton(s.owner, 11), "stale session");
    }

    static void signal(GameTestHelper helper) {
        var s = setup(helper);
        s.distance(150);
        check(s.open().signal() == 0, "retracted antenna range");
        s.radio.set(ModComponents.ANTENNA.get(), 2);
        check(s.open().signal() > 0, "extended antenna range");
        s.radio.set(ModComponents.FREQUENCY.get(), 8);
        check(s.open().signal() == 0, "SOS reserved");
        s.radio.set(ModComponents.FREQUENCY.get(), 17);
        check(s.open().signal() == 0, "invalid channel");
        var pro = ModItems.TRANSCEIVER_PRO.toStack();
        s.owner.setItemInHand(InteractionHand.OFF_HAND, pro);
        check(s.open().signal() > 0, "professional transceiver");
        pro.set(ModComponents.TUNING.get(), Frequency.of(100, 0));
        check(s.open().signal() == 0, "invalid band");
        s.owner.setItemInHand(InteractionHand.OFF_HAND, ModItems.TRANSCEIVER_MILITARY.toStack());
        check(s.open().frequency() == Frequency.of(145, 0), "military band");
    }

    static void relay(GameTestHelper helper) {
        var s = setup(helper);
        s.distance(180);
        var level = helper.getLevel();
        var storage = TowerStorage.get(level.getServer());
        var location = new GlobalPos(level.dimension(), s.momo.blockPosition().east(400).above(90));
        var antenna = new AntennaConfiguration(0, AntennaType.OMNIDIRECTIONAL.name(), 0,
                Frequency.toHz(Frequency.ofChannel(1)), 100, true);
        check(s.open().signal() == 0, "no direct link");
        storage.put(new TowerData(location, TowerData.MAX_HEIGHT, true, List.of(antenna)));
        try {
            var menu = s.open();
            check(menu.relayed() && menu.signal() > 0, "relay on matching frequency");
            check(menu.clickMenuButton(s.owner, 11) && s.momo.getMode() == MomoMode.STAY, "relayed command");
            s.radio.set(ModComponents.FREQUENCY.get(), 2);
            check(s.open().signal() == 0, "relay rejects different frequency");
        } finally {
            storage.remove(location);
        }
    }

    static void commands(GameTestHelper helper) {
        var s = setup(helper);
        check(!s.momo.changeMode(s.owner, MomoMode.STAY), "preserve local range");
        var menu = s.open();
        check(!menu.clickMenuButton(s.owner, -1) && !menu.clickMenuButton(s.owner, Integer.MAX_VALUE),
                "command bounds");
        check(menu.clickMenuButton(s.owner, 12) && s.momo.getMode() == MomoMode.SIT, "sit");
        check(!menu.clickMenuButton(s.owner, 13), "rate limit");
        check(s.open().clickMenuButton(s.owner, 13) && s.momo.getMode() == MomoMode.WANDER, "wander");
        check(s.open().clickMenuButton(s.owner, 10) && s.momo.getMode() == MomoMode.FOLLOW, "follow");
        check(!s.open().clickMenuButton(s.owner, 14), "no home");
        s.distance(2);
        helper.getLevel().setBlockAndUpdate(s.momo.blockPosition().below(), Blocks.STONE.defaultBlockState());
        s.momo.setOnGround(true);
        check(s.momo.assignHome(s.owner), "set local home");
        s.distance(16);
        check(s.open().clickMenuButton(s.owner, 14), "return home");
    }

    static void work(GameTestHelper helper) {
        var s = setup(helper);
        var level = helper.getLevel();
        var pos = s.momo.blockPosition().east();
        level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        s.key.set(ModComponents.MOMO_TARGET.get(), new GlobalPos(level.dimension(), pos));
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos);
        s.momo.work().cargo().setItem(0, new ItemStack(Items.APPLE, 3));
        check(s.open().clickMenuButton(s.owner, MomoWork.DELIVER), "dispatch");
        s.momo.work().tick(s.owner);
        check(barrel.getItem(0).getCount() == 3 && s.momo.work().cargo().isEmpty(), "delivered");
        check(s.open().clickMenuButton(s.owner, MomoWork.FETCH), "fetch");
        s.momo.work().tick(s.owner);
        check(s.open().task() == MomoWork.RETURN, "task telemetry");
        check(!s.open().clickMenuButton(s.owner, MomoRemoteMenu.MODE + MomoMode.SIT.id())
                && s.momo.work().active(), "explicit cancellation required");
        check(s.open().clickMenuButton(s.owner, MomoWork.IDLE), "cancel");
        check(s.momo.work().cargo().countItem(Items.APPLE) == 3, "cargo retained");
        check(s.open().clickMenuButton(s.owner, MomoWork.RETURN), "return cargo");
    }

    static void fault(GameTestHelper helper) {
        var s = setup(helper);
        var service = s.momo.maintenance();
        service.getParts().setItem(1, MomoPart.HEAD.createStack(MomoWear.MAX));
        var menu = s.open();
        check(menu.state() == MomoRemoteMenu.FAULT && !menu.clickMenuButton(s.owner, 11), "diagnostic only");
        service.restore(MomoHardware.DEFAULT);
        s.momo.setServicePanels(0);
        check(s.open().state() == MomoRemoteMenu.SERVICE && !s.open().clickMenuButton(s.owner, 11), "docked");
        s.momo.setServicePanels(-1);
        service.restore(new MomoHardware(0, MomoHardware.ALL_PARTS));
        check(s.open().signal() == 0, "no battery power");
    }

    static void guidance(GameTestHelper helper) {
        var s = setup(helper);
        var start = s.momo.position();
        var level = helper.getLevel();
        // Exercise the first waypoint beyond the normal 32-block sensor radius.
        for (int x = -1; x <= 16; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlockAndUpdate(s.momo.blockPosition().offset(x, -1, z), Blocks.STONE.defaultBlockState());
            }
        }
        s.owner.setPos(start.add(38, 0, 0));
        var menu = s.open();
        check(menu.clickMenuButton(s.owner, MomoRemoteMenu.MODE + MomoMode.FOLLOW.id()), "remote follow");
        helper.succeedWhen(() -> {
            helper.assertTrue(s.momo.getX() > start.x + 2, "approach beyond sensor range");
            helper.assertTrue(s.momo.distanceToSqr(s.owner) > 32 * 32, "still outside local range");
        });
    }

    static void reconnect(GameTestHelper helper) {
        var s = setup(helper);
        var menu = s.open();
        s.distance(200);
        check(!menu.clickMenuButton(s.owner, 11) && menu.signal() == 0 && menu.charge() == 0,
                "revalidate radio before command, clear stale data");
        s.distance(16);
        s.momo.setHealth(10);
        helper.runAfterDelay(MomoRemoteMenu.INTERVAL + 1, () -> {
            menu.broadcastChanges();
            helper.assertTrue(menu.signal() > 0 && menu.body() == 50, "reconnect and refresh");
            helper.assertTrue(menu.clickMenuButton(s.owner, MomoRemoteMenu.MODE + MomoMode.STAY.id()),
                    "control restored");
            helper.succeed();
        });
    }
}

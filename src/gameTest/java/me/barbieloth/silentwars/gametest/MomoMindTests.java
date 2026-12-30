package me.barbieloth.silentwars.gametest;

import io.netty.buffer.Unpooled;
import me.barbieloth.silentwars.blocks.MomoChargerBlock;
import me.barbieloth.silentwars.momo.MomoMemory;
import me.barbieloth.silentwars.momo.MomoStoredData;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoHardware;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import static me.barbieloth.silentwars.gametest.MomoDamageTests.check;
import static me.barbieloth.silentwars.gametest.MomoDamageTests.spawn;
import static me.barbieloth.silentwars.gametest.MomoWorkTests.setup;
import static me.barbieloth.silentwars.momo.MomoWork.*;

final class MomoMindTests {

    private static BlockPos station(MomoWorkTests.Setup s, int distance) {
        var pad = s.momo().blockPosition().below().south(distance);
        s.owner().level().setBlockAndUpdate(pad, ModBlocks.MOMO_CHARGER.get().defaultBlockState());
        check(MomoChargerBlock.bind(s.owner(), pad), "owner binds station");
        return pad;
    }

    private static void deliver(MomoWorkTests.Setup s) {
        s.work().cargo().setItem(0, new ItemStack(Items.APPLE));
        check(s.work().assign(s.owner(), DELIVER), "accept order");
        s.work().tick(s.owner());
        check(!s.work().active() && s.work().cargo().isEmpty(), "complete delivery");
    }

    static void learning(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        var mind = s.momo().mind();
        for (int i = 0; i < 15; i++) {
            deliver(s);
        }
        var memory = mind.snapshot();
        check(memory.history().size() == MomoMemory.LIMIT && memory.experience() == 15, "bounded training");
        var job = memory.history().getFirst();
        check(job.destination().pos().equals(s.pos()) && !job.route().isEmpty(), "remember equipment and path");
        double initial = mind.speed();
        s.momo().maintenance().getParts().setItem(MomoPart.HEAD.ordinal(),
                MomoPart.HEAD.createStack(MomoGeneration.MK_III, 0));
        check(initial > 1 && mind.speed() > initial && mind.software() == MomoGeneration.MK_III, "software upgrade");
    }

    static void risk(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        var momo = s.momo();
        momo.hurtServer(helper.getLevel(), momo.damageSources().generic(), 1);
        check(!momo.mind().snapshot().hazards().isEmpty(), "damage memory");
        s.work().cargo().setItem(0, new ItemStack(Items.APPLE));
        check(!s.work().assign(s.owner(), DELIVER) && !s.work().cargo().isEmpty(), "reject unsafe target");
        check(momo.mind().snapshot().experience() == 0, "no failed order XP");
    }

    static void transfer(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        station(s, 0);
        deliver(s);
        var next = helper.makeMockServerPlayerInLevel();
        next.setPos(s.owner().position());
        check(s.momo().beginOwnershipTransfer(s.owner()), "start transfer");
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        next.setItemInHand(hand, s.owner().getMainHandItem());
        s.owner().setItemInHand(hand, ItemStack.EMPTY);
        check(s.momo().acceptOwnershipTransfer(next), "transfer");
        check(s.momo().mind().snapshot().equals(MomoMemory.EMPTY), "clear private data");
    }

    static void world(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        station(s, 0);
        deliver(s);
        check(s.work().assign(s.owner(), FETCH), "start fetch");
        s.work().tick(s.owner());
        var registry = helper.getLevel().registryAccess();
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
        s.momo().addAdditionalSaveData(out);
        var expected = s.momo().mind().snapshot();
        s.momo().mind().restore(MomoMemory.EMPTY);
        s.work().cancel();
        s.momo().readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, registry, out.buildResult()));
        check(s.momo().mind().snapshot().equals(expected) && s.work().task() == RETURN, "reload mid-fetch");
        s.work().tick(s.owner());
        var memory = s.momo().mind().snapshot();
        check(memory.experience() == 2 && memory.history().getFirst().action() == FETCH,
                "credit original fetch once");
    }

    static void memory(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        station(s, 0);
        deliver(s);
        s.momo().mind().rememberDanger();
        var expected = s.momo().mind().snapshot();
        var registry = helper.getLevel().registryAccess();
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
        out.store("stored", MomoStoredData.CODEC, s.momo().createStoredData());
        var input = TagValueInput.create(ProblemReporter.DISCARDING, registry, out.buildResult());
        var stored = input.read("stored", MomoStoredData.CODEC).orElseThrow();
        check(stored.memory().equals(expected), "persistent memory");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry);
        try {
            MomoStoredData.STREAM_CODEC.encode(buf, stored);
            var restored = spawn(helper);
            restored.restoreStoredData(MomoStoredData.STREAM_CODEC.decode(buf));
            check(expected.equals(restored.mind().snapshot()) && !buf.isReadable(), "activation memory");
        } finally {
            buf.release();
        }
    }

    static void node(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        var pad = station(s, 0);
        var level = helper.getLevel();
        var other = helper.makeMockServerPlayerInLevel();
        other.setPos(s.owner().position());
        check(!MomoChargerBlock.bind(other, pad), "reject stranger");
        level.setBlockAndUpdate(pad.west(), ModBlocks.MOMO_COMPUTE_NODE.get().defaultBlockState());
        check(!s.momo().mind().online(), "unpowered node");
        level.setBlockAndUpdate(pad.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState());
        check(s.momo().mind().online(), "powered node");
        deliver(s);
        level.setBlockAndUpdate(pad.west(2), Blocks.AIR.defaultBlockState());
        deliver(s);
        check(s.momo().mind().snapshot().experience() == 3, "remote training and local fallback");
    }

    static void reserve(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        s.momo().maintenance().restore(new MomoHardware(100, 63));
        s.work().cargo().setItem(0, new ItemStack(Items.APPLE));
        check(!s.work().assign(s.owner(), DELIVER), "low battery");
        var pad = station(s, 0);
        helper.getLevel().setBlockAndUpdate(pad, Blocks.STONE.defaultBlockState());
        check(!s.momo().mind().seekCharge(), "removed pad");
    }

    static void depleted(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        station(s, 0);
        var power = s.momo().maintenance();
        s.momo().setOnGround(true);
        power.restore(new MomoHardware(0, 63));
        for (int i = 0; i < 20; i++) {
            power.tick();
        }
        check(power.hasPower() && !s.momo().isNoAi(), "cold start");
        power.restore(new MomoHardware(0, 31));
        for (int i = 0; i < 20; i++) {
            power.tick();
        }
        check(power.getEnergy() == 0, "missing module blocks charge");
    }

    static void autodock(GameTestHelper helper) {
        var s = setup(helper, Blocks.BARREL, 1);
        var momo = s.momo();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 5; z++) {
                helper.getLevel().setBlockAndUpdate(momo.blockPosition().offset(x, -1, z),
                        Blocks.STONE.defaultBlockState());
            }
        }
        var pad = station(s, 4);
        s.work().cargo().setItem(0, new ItemStack(Items.APPLE));
        check(s.work().assign(s.owner(), DELIVER), "order before discharge");
        momo.maintenance().restore(new MomoHardware(1000, 63));
        helper.runAfterDelay(80, () -> {
            check(momo.mind().docked() && momo.maintenance().getEnergy() > 1000, "automatic charging");
            check(s.work().active() && !s.work().cargo().isEmpty(), "preserve order");
            for (int i = 0; i < 1600; i++) {
                momo.maintenance().tick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!momo.mind().returning() && momo.maintenance().getPercent() >= 89
                    && !s.work().active() && s.block().getItem(0).is(Items.APPLE),
                    "resume delivery from " + pad + " at " + momo.position());
        });
    }
}

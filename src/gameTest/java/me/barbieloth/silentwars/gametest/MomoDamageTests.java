package me.barbieloth.silentwars.gametest;

import io.netty.channel.embedded.EmbeddedChannel;
import me.barbieloth.silentwars.config.ServerConfig;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.momo.hardware.MomoHardware;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoWear;
import me.barbieloth.silentwars.registry.ModEntities;
import me.barbieloth.silentwars.registry.ModItems;
import momo.motion.MomoDirector;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.UUID;
import java.util.function.Consumer;

@EventBusSubscriber(modid = "silentwars")
public final class MomoDamageTests {

    private static BlockPos spawnPoint(GameTestHelper helper) {
        // The template only guarantees ticking at its origin. Keep the spawn in that chunk.
        var origin = helper.absolutePos(BlockPos.ZERO);
        var preferred = new BlockPos(1, 1, 1);
        return ChunkPos.containing(origin).contains(helper.absolutePos(preferred))
                ? preferred : new BlockPos(0, 1, 0);
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {

        var environment = event.registerEnvironment(
                Identifier.fromNamespaceAndPath("silentwars", "momo")
        );
        var data = new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 80, 0, true);

        register(event, data, "mind_learning", MomoMindTests::learning);
        register(event, data, "mind_risk", MomoMindTests::risk);
        register(event, data, "mind_transfer", MomoMindTests::transfer);
        register(event, data, "mind_world", MomoMindTests::world);
        register(event, data, "mind_memory", MomoMindTests::memory);
        register(event, data, "mind_node", MomoMindTests::node);
        register(event, data, "mind_reserve", MomoMindTests::reserve);
        register(event, data, "mind_depleted", MomoMindTests::depleted);
        registerAsync(event, new TestData<>(environment, data.structure(), 180, 0, true), "mind_autodock", MomoMindTests::autodock);
        register(event, data, "remote_telemetry", MomoRemoteTests::telemetry);
        register(event, data, "remote_access", MomoRemoteTests::access);
        register(event, data, "remote_signal", MomoRemoteTests::signal);
        register(event, data, "remote_relay", MomoRemoteTests::relay);
        register(event, data, "remote_commands", MomoRemoteTests::commands);
        register(event, data, "remote_work", MomoRemoteTests::work);
        register(event, data, "remote_fault", MomoRemoteTests::fault);
        registerAsync(event, data, "remote_guidance", MomoRemoteTests::guidance);
        registerAsync(event, data, "remote_reconnect", MomoRemoteTests::reconnect);
        register(event, data, "work_overflow", MomoWorkTests::overflow);
        register(event, data, "work_blocked", MomoWorkTests::blocked);
        register(event, data, "work_death", MomoWorkTests::death);
        register(event, data, "cargo", MomoWorkTests::cargo);
        register(event, data, "shipment", MomoWorkTests::shipment);
        register(event, data, "furnace", MomoWorkTests::furnace);
        register(event, data, "work_save", MomoWorkTests::persistence);
        register(event, data, "work_access", MomoWorkTests::access);
        registerAsync(event, new TestData<>(environment, data.structure(), 180, 0, true),
                "work_route", MomoWorkTests::route);
        register(event, data, "repair_body", MomoRepairTests::body);
        register(event, data, "repair_components", MomoRepairTests::components);
        register(event, data, "repair_access", MomoRepairTests::access);
        register(event, data, "repair_creative", MomoRepairTests::creative);
        register(event, data, "parts", MomoGenerationTests::parts);
        register(event, data, "generations", MomoGenerationTests::generations);
        register(event, data, "upgrade", MomoGenerationTests::upgrade);
        register(event, data, "persistence", MomoGenerationTests::persistence);
        register(event, data, "sources", MomoDamageTests::sources);
        register(event, data, "partial", MomoDamageTests::partial);
        register(event, data, "health", MomoDamageTests::health);
        register(event, data, "recovery", MomoDamageTests::recovery);
    }

    private static void register(RegisterGameTestsEvent event,
            TestData<Holder<TestEnvironmentDefinition<?>>> data,
            String name, Consumer<GameTestHelper> test) {

        registerAsync(event, data, name, helper -> {
            test.accept(helper);
            helper.succeed();
        });
    }

    private static void registerAsync(RegisterGameTestsEvent event,
            TestData<Holder<TestEnvironmentDefinition<?>>> data,
            String name, Consumer<GameTestHelper> test) {

        var id = Identifier.fromNamespaceAndPath("silentwars", "momo_" + name);
        event.registerTest(id, new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id), data
        ) {
            @Override
            public void run(GameTestHelper helper) {
                // The empty template can straddle a chunk boundary at Momo's spawn.
                var chunk = ChunkPos.containing(helper.absolutePos(spawnPoint(helper)));
                if (!helper.getLevel().areEntitiesActuallyLoadedAndTicking(chunk)) {
                    helper.runAfterDelay(1, () -> run(helper));
                    return;
                }
                test.accept(helper);
            }
        });
    }

    static MomoEntity spawn(GameTestHelper helper) {
        return helper.spawn(ModEntities.MOMO.get(), spawnPoint(helper));
    }

    static void check(boolean ok, String message) {
        if (!ok) {
            throw new IllegalStateException(message);
        }
    }

    private static void hit(GameTestHelper helper, DamageSource source, int count, int amount, int mask) {

        var momo = spawn(helper);
        momo.hurtServer(helper.getLevel(), source, 2);
        var hardware = momo.maintenance().snapshot();
        int affected = 0;
        for (MomoPart part : MomoPart.values()) {
            int wear = hardware.getWear(part.ordinal());
            if (wear != 0) {
                affected |= 1 << part.ordinal();
                check(wear == amount, source + " " + hardware);
            }
        }
        check(Integer.bitCount(affected) == count && (mask == 0 || affected == mask),
                source + " " + hardware);
        momo.discard();
    }

    private static void sources(GameTestHelper helper) {

        var sources = helper.getLevel().damageSources();
        check(ServerConfig.MOMO_DAMAGE_WEAR_PER_HEALTH_POINT.getDefault() == 450, "default rate");
        hit(helper, sources.generic(), 1, 900, 0);
        hit(helper, sources.trident(spawn(helper), null), 1, 1350, 0);
        hit(helper, sources.fall(), 3, 900, 49);
        hit(helper, sources.inFire(), 2, 900, 33);
        hit(helper, sources.explosion(null, null), 3, 900, 0);
    }

    private static void partial(GameTestHelper helper) {

        var momo = spawn(helper);
        var level = helper.getLevel();
        var service = momo.maintenance();
        service.restore(new MomoHardware(5000, 3));
        service.getParts().setItem(1, MomoPart.HEAD.createStack(MomoWear.MAX));
        momo.hurtServer(level, level.damageSources().explosion(null, null), 1.5F);
        check(service.getWear(0) == 675 && service.getWear(1) == MomoWear.MAX
                && service.getInstalledMask() == 3, "partial hardware");
    }

    private static void health(GameTestHelper helper) {

        var level = helper.getLevel();
        var momo = spawn(helper);
        var source = level.damageSources().generic();
        momo.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(1);
        momo.setAbsorptionAmount(1);
        momo.hurtServer(level, source, 2);
        check(momo.getHealth() == 19, "absorption");
        momo.hurtServer(level, source, 2);
        check(momo.getHealth() == 19, "blocked hit");
        momo.hurtServer(level, source, 4);
        check(momo.getHealth() == 17, "second hit during hurt");
        var before = momo.maintenance().snapshot();
        check(before.wear().stream().mapToInt(Integer::intValue).sum() == 1350, "actual HP " + before);

        var rate = ServerConfig.MOMO_DAMAGE_WEAR_PER_HEALTH_POINT;
        int previous = rate.get();
        try {
            rate.set(0);
            momo.hurtServer(level, source, 6);
            check(momo.getHealth() == 15 && before.equals(momo.maintenance().snapshot()), "zero rate");
        } finally {
            rate.set(previous);
        }
    }

    private static void recovery(GameTestHelper helper) {

        var level = helper.getLevel();
        var momo = spawn(helper);
        var owner = helper.makeMockServerPlayerInLevel();
        owner.setPos(momo.position());
        var identity = new MomoIdentity(owner.getUUID(), UUID.randomUUID(), UUID.randomUUID());
        momo.initializeIdentity(identity);
        var key = ModItems.MOMO_KEY.toStack();
        MomoKeyItem.bind(key, identity);
        owner.setItemInHand(InteractionHand.MAIN_HAND, key);

        var service = momo.maintenance();
        int leg = MomoPart.RIGHT_LEG.ordinal();
        service.getParts().setItem(leg, MomoPart.RIGHT_LEG.createStack(7900));
        momo.hurtServer(level, level.damageSources().inFire(), 2);
        check(service.getWear(leg) == 8800 && service.hasPower(), "critical");
        momo.hurtServer(level, level.damageSources().inFire(), 3);
        check(service.getWear(leg) == 9250, "continued critical wear");
        momo.setDeltaMovement(0.5, 0, 0);
        momo.hurtServer(level, level.damageSources().inFire(), 6);
        check(service.getWear(leg) == MomoWear.MAX && !service.hasPower(), "failure");
        check(momo.isNoAi() && momo.getNavigation().isDone()
                && momo.getDeltaMovement().horizontalDistanceSqr() == 0
                && momo.getAnimationIndex() == MomoDirector.Clip.SHUTDOWN.ordinal(), "shutdown");
        var channel = (EmbeddedChannel) owner.connection.getConnection().channel();
        channel.flushOutbound();
        var warnings = channel.outboundMessages().stream()
                .filter(ClientboundSystemChatPacket.class::isInstance)
                .map(ClientboundSystemChatPacket.class::cast)
                .map(packet -> packet.content().getContents())
                .filter(TranslatableContents.class::isInstance)
                .map(TranslatableContents.class::cast)
                .map(TranslatableContents::getKey)
                .filter(keyName -> keyName.startsWith("message.silentwars.momo_part_"))
                .toList();
        check(warnings.equals(java.util.List.of(
                "message.silentwars.momo_part_critical",
                "message.silentwars.momo_part_failed"
        )), "owner warnings " + warnings);

        MomoHardware snapshot = service.snapshot();
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        service.save(output);
        service.restore(MomoHardware.DEFAULT);
        service.load(TagValueInput.create(
                ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()
        ));
        check(snapshot.equals(service.snapshot()), "hardware restore");
        momo.setServicePanels(0);
        check(!service.canWake(), "broken part prevents boot");
        service.getParts().setItem(leg, MomoPart.RIGHT_LEG.createStack());
        level.setBlockAndUpdate(momo.blockPosition().east().below(), Blocks.STONE.defaultBlockState());
        check(service.wake(owner) && !momo.isNoAi()
                && momo.getAnimationIndex() == MomoDirector.Clip.BOOT_UP.ordinal(), "restart");
    }
}

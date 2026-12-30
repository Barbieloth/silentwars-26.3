package me.barbieloth.silentwars.gametest;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.momo.MomoStoredData;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoHardware;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoWear;
import me.barbieloth.silentwars.registry.ModCreativeTabs;
import me.barbieloth.silentwars.registry.ModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static me.barbieloth.silentwars.gametest.MomoDamageTests.check;
import static me.barbieloth.silentwars.gametest.MomoDamageTests.spawn;
import static me.barbieloth.silentwars.momo.hardware.MomoGeneration.*;

final class MomoGenerationTests {

    static void parts(GameTestHelper helper) {

        var level = helper.getLevel();
        var registry = level.registryAccess();
        var tab = ModCreativeTabs.SILENT_WARS_TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, registry));
        for (var generation : MomoGeneration.values()) {
            for (var part : MomoPart.values()) {
                long entries = tab.getDisplayItems().stream()
                        .filter(part::accepts)
                        .filter(stack -> MomoPart.generation(stack) == generation)
                        .count();
                check(entries == 1, "creative tab " + generation + " " + part);
            }
        }

        var stack = MomoPart.RIGHT_ARM.createStack(MK_II, 7654);
        var ops = registry.createSerializationContext(JsonOps.INSTANCE);
        var saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        var restored = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry);
        try {
            ItemStack.STREAM_CODEC.encode(buffer, restored);
            var result = ItemStack.STREAM_CODEC.decode(buffer);
            check(MomoPart.LEFT_LEG.accepts(result) && MomoPart.generation(result) == MK_II
                    && MomoPart.getWear(result) == 7654, "detached servo save and sync");
        } finally {
            buffer.release();
        }
    }

    static void generations(GameTestHelper helper) {

        verify(helper, MK_I, 10000, 25, 10, 100, 100, 900);
        verify(helper, MK_II, 12500, 31, 8, 82, 75, 720);
        verify(helper, MK_III, 15000, 38, 7, 64, 50, 540);
    }

    private static void verify(GameTestHelper helper, MomoGeneration tier,
                               int capacity, int charge, int reaction,
                               int consumption, int wear, int damage) {

        var momo = spawn(helper);
        var service = momo.maintenance();
        service.restore(new MomoHardware(5000, MomoHardware.ALL_PARTS,
                MomoHardware.DEFAULT_WEAR, Collections.nCopies(MomoHardware.PART_COUNT, tier)));

        for (var part : MomoPart.values()) {
            var stack = service.getParts().getItem(part.ordinal());
            check(part.accepts(stack) && stack.getHoverName().getString().endsWith(tier.label),
                    "item name and type " + tier + " " + part);
        }

        check(service.getCapacity() == capacity && service.getChargeRate() == charge, "power " + tier);
        check(service.getPartEfficiency(MomoPart.LEFT_ARM) == tier.multiplier(), "sensor " + tier);
        check(MomoWear.reactionTicks(10, service.getPartEfficiency(MomoPart.HEAD)) == reaction,
                "processor " + tier);

        for (int tick = 0; tick < 2000; tick++) {
            service.tick();
        }

        check(momo.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() == 0.25 * tier.multiplier(),
                "servo " + tier);
        check(service.getEnergy() == 5000 - consumption, "consumption " + tier + " " + service.snapshot());
        check(service.getWear(0) == wear && service.getWear(1) == wear, "lifetime " + tier);
        momo.hurtServer(helper.getLevel(), helper.getLevel().damageSources().inFire(), 2);
        check(service.getWear(0) == wear + damage && service.getWear(5) == wear + damage,
                "fire resistance " + tier);
        momo.discard();
    }

    static void upgrade(GameTestHelper helper) {

        var momo = spawn(helper);
        var owner = helper.makeMockServerPlayerInLevel();
        owner.setPos(momo.position());
        var identity = new MomoIdentity(owner.getUUID(), UUID.randomUUID(), UUID.randomUUID());
        momo.initializeIdentity(identity);
        var key = ModItems.MOMO_KEY.toStack();
        MomoKeyItem.bind(key, identity);
        owner.setItemInHand(InteractionHand.MAIN_HAND, key);
        momo.setServicePanels(1 << MomoPart.HEAD.ordinal());
        var menu = new MomoServiceMenu(1, owner.getInventory(), momo);
        var slot = menu.getSlot(MomoPart.HEAD.ordinal());
        check(slot.mayPickup(owner), "owner access");
        var old = slot.remove(1);
        check(MomoPart.generation(old) == MK_I, "legacy part");
        check(!slot.mayPlace(MomoPart.CHEST.createStack(MK_III, 0)), "wrong type");
        var upgrade = MomoPart.HEAD.createStack(MK_III, 250);
        check(slot.mayPlace(upgrade), "upgrade rejected");
        slot.set(upgrade);
        momo.setServicePanels(0);
        check(!slot.mayPickup(owner), "closed panel");
        var snapshot = momo.maintenance().snapshot();
        check(snapshot.generations().get(1) == MK_III && snapshot.getWear(1) == 250
                && snapshot.generations().get(0) == MK_I && momo.maintenance().canWake(),
                "mixed equipment " + snapshot);
    }

    static void persistence(GameTestHelper helper) {

        var legacy = MomoHardware.CODEC.encodeStart(JsonOps.INSTANCE, MomoHardware.DEFAULT)
                .getOrThrow().getAsJsonObject();
        check(!legacy.has("generations"), "legacy format");
        check(MomoHardware.CODEC.parse(JsonOps.INSTANCE, legacy).getOrThrow().equals(MomoHardware.DEFAULT),
                "legacy decode");

        var momo = spawn(helper);
        momo.initializeIdentity(new MomoIdentity(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
        var mixed = new MomoHardware(14000, 63, List.of(100, 200, 300, 400, 500, 600),
                List.of(MK_III, MK_I, MK_II, MK_III, MK_II, MK_I));
        var service = momo.maintenance();
        service.restore(mixed);
        var registry = helper.getLevel().registryAccess();
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
        service.save(output);
        service.restore(MomoHardware.DEFAULT);
        service.load(TagValueInput.create(ProblemReporter.DISCARDING, registry, output.buildResult()));
        check(service.snapshot().equals(mixed), "world save and load");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry);
        try {
            MomoStoredData.STREAM_CODEC.encode(buffer, momo.createStoredData());
            var decoded = MomoStoredData.STREAM_CODEC.decode(buffer);
            check(decoded.hardware().equals(mixed) && !buffer.isReadable(), "stored Momo network data");
        } finally {
            buffer.release();
        }

        momo.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fall(), 2);
        check(service.snapshot().wear().equals(List.of(640, 200, 300, 400, 1220, 1500)),
                "per-slot fall resistance " + service.snapshot());
    }
}

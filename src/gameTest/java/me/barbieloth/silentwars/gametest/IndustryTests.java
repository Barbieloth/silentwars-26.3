package me.barbieloth.silentwars.gametest;

import me.barbieloth.silentwars.industry.GridNode;
import me.barbieloth.silentwars.industry.GridMenu;
import me.barbieloth.silentwars.industry.WireStore;
import me.barbieloth.silentwars.industry.BoardDesign;
import me.barbieloth.silentwars.industry.Cable;
import me.barbieloth.silentwars.industry.WirePlan;
import me.barbieloth.silentwars.industry.SurfaceRouter;
import me.barbieloth.silentwars.industry.Terminals;
import me.barbieloth.silentwars.industry.ThermalGenerator;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import me.barbieloth.silentwars.industry.WireHit;
import me.barbieloth.silentwars.industry.Industry;
import me.barbieloth.silentwars.industry.Wire;
import me.barbieloth.silentwars.industry.WireCurve;
import me.barbieloth.silentwars.industry.WireProfile;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModGameRules;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import me.barbieloth.silentwars.industry.GridBlock;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.function.Consumer;

import static me.barbieloth.silentwars.industry.Industry.Device.*;
import static me.barbieloth.silentwars.industry.Industry.item;

@EventBusSubscriber(modid = "silentwars")
public final class IndustryTests {
    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        var env = event.registerEnvironment(id("industry"));
        var data = new TestData<>(env, Identifier.withDefaultNamespace("empty"), 200, 0, true);
        test(event, data, "air_catenary", IndustryTests::catenary);
        test(event, data, "air_slopes", IndustryTests::slopes);
        test(event, data, "air_clearance", IndustryTests::clearance);
        test(event, data, "air_spool", IndustryTests::spool);
        test(event, data, "air_vertical", IndustryTests::vertical);
        test(event, data, "wire_corners", IndustryTests::corners);
        test(event, data, "wire_detour", IndustryTests::detour);
        test(event, data, "wire_ports", IndustryTests::ports);
        test(event, data, "wire_editing", IndustryTests::editing);
        test(event, data, "wire_detached", IndustryTests::detached);
        test(event, data, "wire_branch_unpaid", IndustryTests::unpaid);
        test(event, data, "wire_branch_reverse", IndustryTests::reverseBranch);
        test(event, data, "wire_branch_cancel", IndustryTests::cancelBranch);
        test(event, data, "wire_branch", IndustryTests::branch);
        test(event, data, "wire_reservation", IndustryTests::reservation);
        test(event, data, "wire_empty_splice", IndustryTests::emptySplice);
        test(event, data, "wire_surface_bundle", IndustryTests::floorBundle);
        test(event, data, "wire_channels", IndustryTests::channels);
        test(event, data, "wire_bundle", IndustryTests::bundle);
        test(event, data, "wire_fixtures", IndustryTests::fixtures);
        test(event, data, "wire_alternate", IndustryTests::alternate);
        test(event, data, "wire_stress", IndustryTests::stress);
        test(event, data, "wire_legacy", IndustryTests::legacy);
        test(event, data, "wire_draft", IndustryTests::draft);
        test(event, data, "wire_accounting", IndustryTests::accounting);
        test(event, data, "wire_orphan", IndustryTests::orphan);
        test(event, data, "survival", IndustryTests::survival);
        test(event, data, "mounts", IndustryTests::mounts);
        test(event, data, "lamp", IndustryTests::lamp);
        test(event, data, "minerals", IndustryTests::minerals);
        test(event, data, "processing", IndustryTests::processing);
        test(event,new TestData<>(env,Identifier.withDefaultNamespace("empty"),360,0,true),
                "electronics_production",IndustryTests::electronicsProduction);
        test(event, data, "warehousing", IndustryTests::warehousing);
        test(event, data, "machine_menu", IndustryTests::machineMenu);
        test(event, data, "machine_panels", IndustryTests::panels);
        test(event, data, "power", IndustryTests::power);
        test(event, data, "thermal_generator", IndustryTests::thermalGenerator);
        test(event, data, "thermal_generator_rotated", IndustryTests::rotatedThermalGenerator);
        test(event, data, "parallel_dc", IndustryTests::parallelDC);
        test(event, data, "protection", IndustryTests::protection);
        test(event, data, "board", IndustryTests::board);
        test(event, data, "materials", IndustryTests::materials);
        test(event, data, "instruments", IndustryTests::instruments);
        test(event, data, "voltage_plot", IndustryTests::voltagePlot);
        test(event, data, "switch", IndustryTests::disconnect);
        test(event, data, "geometry", IndustryTests::geometry);
        test(event, data, "cut", IndustryTests::cut);
        test(event, data, "persistence", IndustryTests::persistence);
        test(event, data, "automation", IndustryTests::automation);
        test(event, data, "loop", IndustryTests::loop);
        var rules=GameRuleMap.of();
        rules.set(ModGameRules.CLOSED_CIRCUITS.get(),true);
        var closedEnv=event.registerEnvironment(id("closed_grid"),new TestEnvironmentDefinition.SetGameRules(rules));
        var closedData=new TestData<>(closedEnv,Identifier.withDefaultNamespace("empty"),120,0,true);
        test(event,closedData,"closed_return",IndustryTests::closedReturn);
        test(event,closedData,"closed_series_sources",IndustryTests::closedSeriesSources);
        test(event,closedData,"closed_breaker",IndustryTests::closedBreaker);
        test(event,closedData,"closed_waveform",IndustryTests::closedWaveform);
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath("silentwars", name);
    }

    private static void test(RegisterGameTestsEvent event, TestData<Holder<TestEnvironmentDefinition<?>>> data,
                             String name, Consumer<GameTestHelper> body) {
        var key = id("industry_" + name);
        event.registerTest(key, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, key), data) {
            @Override public void run(GameTestHelper helper) {
                body.accept(helper);
            }
        });
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException(reason);
    }

    private static GridNode node(GameTestHelper h, int x, int z, Industry.Device type) {
        var p = h.absolutePos(new BlockPos(x, 2, z));
        h.getLevel().setBlockAndUpdate(p, Industry.block(type).defaultBlockState());
        return (GridNode) h.getLevel().getBlockEntity(p);
    }

    private static void tool(ServerPlayer p, GridNode a, GridNode b, String name) {
        var stack = new ItemStack(item(name));
        p.setPos(Vec3.atCenterOf(a.getBlockPos().above()));
        a.use(p, stack, p.position());
        check(stack.has(ModComponents.WIRE_START.get()), "pick first terminal");
        b.use(p, stack, p.position());
    }

    private static void wire(ServerPlayer p, GridNode a, GridNode b) {
        int before = a.wires().size();
        tool(p, a, b, "surface_tool");
        check(a.wires().size() == before + 1, "join " + a.device() + " to " + b.device());
    }

    private static void catenary(GameTestHelper h) {
        Vec3 a = new Vec3(12, 5, -7);
        Vec3 b = a.add(24, 0, 0);
        double previous = 0;
        for (int sag = 0; sag < 3; sag++) {
            var curve = new WireCurve(a, b, true, new WireProfile(sag, 1));
            double drop = a.y - curve.minimumY();
            check(drop > previous && curve.length() > a.distanceTo(b), "increasing slack");
            previous = drop;
            check(curve.point(0).equals(a) && curve.point(1).equals(b), "exact terminals");
            check(Math.abs(curve.point(0.5).y - curve.minimumY()) < 1e-9, "midpoint minimum");
            check(Math.abs(curve.tangent(0.5).y) < 1e-9, "horizontal tangent");
            double quarterDrop = a.y - curve.point(0.25).y;
            check(Math.abs(quarterDrop - drop * 0.75) > 1e-5, "not a parabolic approximation");
        }
        var regular = new WireCurve(a, b, true, WireProfile.DEFAULT);
        double scale = 12 / 0.42;
        check(Math.abs(regular.minimumY() - (5 - scale * (Math.cosh(0.42) - 1))) < 1e-9,
                "analytic catenary height");
        h.succeed();
    }

    private static void slopes(GameTestHelper h) {
        Vec3 a = new Vec3(123456.5, 15.5, -987654.25);
        for (Vec3 delta : new Vec3[]{new Vec3(13, 7, 8), new Vec3(4, -19, 0),
                new Vec3(0.000002, 23, 0), new Vec3(0, -24, 0), new Vec3(0, 12, 0)}) {
            Vec3 b = a.add(delta);
            var forward = new WireCurve(a, b, true, new WireProfile(2, 0));
            var reverse = new WireCurve(b, a, true, new WireProfile(2, 0));
            double measured = 0;
            Vec3 last = a;
            for (int i = 1; i <= 1000; i++) {
                double t = i / 1000.0;
                var p = forward.point(t);
                check(p.distanceTo(reverse.point(1 - t)) < 1e-7, "direction-independent catenary");
                check(p.y >= forward.minimumY() - 1e-8 && p.y <= a.lerp(b, t).y + 1e-8, "bounded curve");
                check(Math.abs(forward.tangent(t).length() - 1) < 1e-8, "finite unit tangent");
                if (delta.horizontalDistance() == 0) {
                    check(p.equals(a.lerp(b, t)), "vertical wire stays straight");
                }
                measured += p.distanceTo(last);
                last = p;
            }
            check(Math.abs(forward.length() - measured) < 0.00001, "arc length agrees with integration");
        }
        h.succeed();
    }

    private static void clearance(GameTestHelper h) {
        var level = h.getLevel();
        var start = h.absolutePos(new BlockPos(0, 2, 0));
        var end = start.east(3);
        var a = Vec3.atLowerCornerOf(start).add(0.5, 0.8, 0.94);
        var b = a.add(3, 0, 0);
        level.setBlockAndUpdate(start.east().south(), Blocks.STONE.defaultBlockState());
        var thin = new WireCurve(a, b, true, new WireProfile(1, 0));
        var thick = new WireCurve(a, b, true, new WireProfile(1, 2));
        check(thin.radius() < WireProfile.DEFAULT.radius() && thick.radius() > WireProfile.DEFAULT.radius(),
                "distinct gauges");
        check(thin.clear(level, start, end) && !thick.clear(level, start, end), "clearance includes adjacent block");
        level.setBlockAndUpdate(start.east().below(), Blocks.STONE.defaultBlockState());
        Vec3 low = a.add(0, -0.42, 0);
        check(new WireCurve(low, low.add(3, 0, 0), true, new WireProfile(0, 0)).clear(level, start, end)
                && !new WireCurve(low, low.add(3, 0, 0), true, new WireProfile(2, 0)).clear(level, start, end),
                "sag changes clearance");
        h.succeed();
    }

    private static void spool(GameTestHelper h) {
        var player = survivalPlayer(h);
        var source = node(h, 0, 1, GENERATOR);
        var sink = node(h, 3, 1, CRUSHER);
        clearBeneathSpan(h,source);
        var tool = new ItemStack(item("overhead_tool"));
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.setPos(Vec3.atCenterOf(source.getBlockPos().above()));
        check(WireProfile.of(tool).equals(WireProfile.DEFAULT), "old spool default");
        tool.getItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(true);
        tool.getItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        var selected = new WireProfile(2, 2);
        check(WireProfile.of(tool).equals(selected), "independent sag and gauge");
        source.use(player, tool, player.position());
        tool.getItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        check(!tool.has(ModComponents.WIRE_START.get()) && WireProfile.of(tool).equals(selected),
                "cancel keeps spool settings");
        source.use(player, tool, player.position());
        var cable = item("insulated_cable");
        player.getInventory().setItem(2, new ItemStack(cable, 3));
        sink.use(player, tool, player.position());
        check(source.wires().isEmpty() && player.getInventory().countItem(cable) == 3, "chord alone is insufficient");
        player.getInventory().setItem(2, new ItemStack(cable, 4));
        sink.use(player, tool, player.position());
        tool.getItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        reload(h, source);
        reload(h, sink);
        var wire = source.wires().getFirst();
        check(wire.equals(sink.wires().getFirst()) && wire.profile().equals(selected)
                && !WireProfile.of(tool).equals(selected), "independent persisted settings");
        check(wire.length() > 3 && wire.paid() == 4 && player.getInventory().countItem(cable) == 0,
                "arc charged exactly once");
        h.succeed();
    }

    private static void vertical(GameTestHelper h) {
        // Only the template origin is guaranteed to tick when the test starts at a chunk edge.
        var source = node(h, 0, 0, GENERATOR);
        var top = source.getBlockPos().above(3);
        h.getLevel().setBlockAndUpdate(top, Industry.block(CRUSHER).defaultBlockState());
        var sink = (GridNode) h.getLevel().getBlockEntity(top);
        tool(h.makeMockServerPlayerInLevel(), source, sink, "overhead_tool");
        var wire = source.wires().getFirst();
        check(wire.length() == 3 && wire.curve(0).tangent(0.5).equals(Vec3.Y_AXIS), "vertical span");
        source.energy().set(320);
        h.runAfterDelay(45, () -> {
            check(source.wires().size() == 1 && sink.wires().size() == 1, "vertical span survived validation");
            check(source.energy().getAmountAsInt() == 0 && losses(sink,320),
                    "vertical transfer: source=" + source.energy().getAmountAsInt()
                            + ", sink=" + sink.energy().getAmountAsInt());
            h.succeed();
        });
    }

    private static void legacyEnd(GameTestHelper h, GridNode from, GridNode to, long id, boolean air) {
        var reg = h.getLevel().registryAccess();
        var old = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, reg);
        var link = old.childrenList("links").addChild();
        link.store("other", BlockPos.CODEC, to.getBlockPos());
        link.store("face", Direction.CODEC, Wire.face(to.getBlockState()));
        link.putBoolean("clip", to.getBlockState().hasProperty(GridBlock.FACING));
        link.putBoolean("overhead", air);
        link.putInt("paid", 2);
        link.putLong("id", id);
        from.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, reg, old.buildResult()));
    }

    private static void reload(GameTestHelper h, GridNode node) {
        var reg = h.getLevel().registryAccess();
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, reg);
        node.saveWithoutMetadata(out);
        var saved = out.buildResult();
        check(saved.contains("wire_routes") && !saved.contains("links"), "only new wire format written");
        node.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, reg, saved));
    }

    private static void legacy(GameTestHelper h) {
        var source = node(h, 2, 1, GENERATOR);
        var sink = node(h, 0, 1, CRUSHER);
        legacyEnd(h, source, sink, 174, true);
        reload(h, source);
        legacyEnd(h, sink, source, 174, true);
        var line = source.wires().getFirst();
        check(line.equals(sink.wires().getFirst()) && line.segmentCount() == 1
                && line.id() == 174 && line.profile().equals(WireProfile.DEFAULT) && line.overhead() && line.paid() == 2, "legacy wire migration");
        var oldFaces=java.util.List.of(
                Vec3.atLowerCornerOf(source.getBlockPos()).add(2/16.,3.5/16.,.5/16.),
                Vec3.atLowerCornerOf(sink.getBlockPos()).add(10/16.,3.5/16.,.5/16.));
        var oldWire=new Wire(175,false,3,source.getBlockPos(),java.util.Optional.of(sink.getBlockPos()),
                oldFaces,WireProfile.DEFAULT,-1,false,false,Cable.COPPER);
        check(Terminals.contact(source,oldWire).equals(Terminals.point(source,0))
                && Terminals.contact(sink,oldWire).equals(Terminals.point(sink,1)),
                "retired face contacts map to the remaining sockets");
        check(!Terminals.available(source,0) && !Terminals.available(sink,0),"legacy sockets remain reserved");
        source.energy().set(200);
        h.runAfterDelay(12, () -> {
            check(losses(sink,200), "migrated wire transfers energy");
            h.succeed();
        });
    }

    private static ItemStack begin(ServerPlayer p, GridNode source) {
        var tool = new ItemStack(item("surface_tool"));
        p.setPos(Vec3.atCenterOf(source.getBlockPos().above()));
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        source.use(p, tool, p.position());
        return tool;
    }

    private static void bend(ServerPlayer p, BlockPos wall, double x) {
        p.level().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        var hit = new BlockHitResult(Vec3.atLowerCornerOf(wall).add(x, 0.75, 0), Direction.NORTH, wall, false);
        var tool = p.getMainHandItem();
        tool.getItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
    }

    private static void draft(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var source = node(h, 0, 1, GENERATOR);
        var sink = node(h, 3, 1, CRUSHER);
        var tool = begin(p, source);
        var wall = source.getBlockPos().east().south();
        bend(p, wall, 0.5);
        bend(p, wall.east(), 0.5);
        var open = source.wires().getFirst();
        check(open.open() && open.segmentCount() == 3 && open.endpoint().x == wall.getX()+1.53125 && open.start().equals(source.getBlockPos()),
                "merge collinear wall runs and retain final free end");
        tool.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(!tool.has(ModComponents.WIRE_ROUTE.get()) && !tool.has(ModComponents.WIRE_START.get()),
                "deselect without removing the draft");
        reload(h, source);
        source.energy().set(200);
        h.runAfterDelay(45, () -> {
            check(open.equals(source.wires().getFirst()) && source.energy().getAmountAsInt() == 200
                    && sink.energy().getAmountAsInt() == 0, "open cable survives validation without power flow");
            var replacement = begin(p, source);
            check(replacement.get(ModComponents.WIRE_ROUTE.get()) == open.id(), "resume by id");
            sink.use(p, replacement, p.position());
            reload(h, sink);
            reload(h, source);
            var closed = sink.wires().getFirst();
            check(closed.equals(source.wires().getFirst()) && !closed.open() && closed.id() == open.id()
                    && closed.segmentCount() > open.segmentCount() && closed.points().subList(0,open.segmentCount()).equals(open.points().subList(0,open.segmentCount()))
                    && Math.abs(closed.points().get(open.segmentCount()-1).distanceTo(open.endpoint())
                    + open.endpoint().distanceTo(closed.points().get(open.segmentCount()))
                    - closed.segment(open.segmentCount()-1).length())<1e-7,
                    "finish and persist the same route");
        });
        h.runAfterDelay(60, () -> {
            check(losses(sink,200), "completed route transfers energy");
            h.succeed();
        });
    }

    private static void accounting(GameTestHelper h) {
        var p = survivalPlayer(h);
        var source = node(h, 0, 1, GENERATOR);
        var sink = node(h, 3, 1, CRUSHER);
        var tool = begin(p, source);
        var wall = source.getBlockPos().east().south();
        var cable = item("insulated_cable");
        p.getInventory().setItem(3, new ItemStack(cable, 3));
        bend(p, wall, 0.5);
        bend(p, wall, 0.75);
        var draft = source.wires().getFirst();
        check(draft.paid() == 3 && draft.segmentCount() == 3 && draft.endpoint().x == wall.getX()+.78125 && p.getInventory().countItem(cable) == 0,
                "round total, not each segment");
        sink.use(p, tool, p.position());
        check(source.wires().getFirst().equals(draft) && sink.wires().isEmpty(), "no partial payment");
        p.getInventory().setItem(3, new ItemStack(cable, 4));
        sink.use(p, tool, p.position());
        var finished = sink.wires().getFirst();
        check(finished.paid() == Math.ceil(finished.length()) && finished.paid() + p.getInventory().countItem(cable) == 7,
                "no double charge after finishing");
        h.succeed();
    }

    private static void orphan(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var source = node(h, 0, 1, GENERATOR);
        var sink = node(h, 3, 1, CRUSHER);
        var stale = begin(p, source);
        bend(p, source.getBlockPos().east().south(), 0.5);
        source.use(p, new ItemStack(item("wire_cutters")), p.position());
        check(source.wires().isEmpty(), "remove open end");
        begin(p, source);
        bend(p, source.getBlockPos().east().south(), 0.75);
        sink.use(p, stale, p.position());
        check(sink.wires().isEmpty() && source.wires().getFirst().open(), "stale tool cannot finish new draft");
        h.succeed();
    }

    private static ServerPlayer survivalPlayer(GameTestHelper h) {
        var p = (ServerPlayer) h.makeMockServerPlayer(GameType.SURVIVAL);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, p,
                CommonListenerCookie.createInitial(p.getGameProfile(), false));
        return p;
    }

    private static void corners(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(1,4,1));
        level.setBlockAndUpdate(origin,Blocks.STONE.defaultBlockState());
        Vec3 center = Vec3.atCenterOf(origin);
        Vec3 west = center.add(-.53125,.03125,.03125);
        for (Direction face : java.util.List.of(Direction.UP,Direction.DOWN,Direction.NORTH)) {
            var end = Wire.surfacePoint(center.add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(.5)),face);
            var path = SurfaceRouter.path(level,west,end);
            check(path != null && path.size() == 2 && path.getLast().equals(end),"outside corner " + face + " " + path);
        }
        for (int sign : new int[]{-1,1}) {
            level.setBlockAndUpdate(origin.west().offset(0,sign,0),Blocks.STONE.defaultBlockState());
            var end = center.add(-.96875,.46875*sign,.03125);
            var path = SurfaceRouter.path(level,west,end);
            check(path != null && path.size() == 2 && path.getLast().equals(end),"inside corner " + sign);
        }
        h.succeed();
    }

    private static void detour(GameTestHelper h) {
        var origin = h.absolutePos(new BlockPos(0,2,1));
        var level = h.getLevel();
        for (int x=0; x<4; x++) for (int y=0; y<2; y++) {
            level.setBlockAndUpdate(origin.offset(x,y,0),Blocks.STONE.defaultBlockState());
        }
        var a = Wire.surfacePoint(Vec3.atLowerCornerOf(origin).add(.499,.77,0),Direction.NORTH);
        check(a.equals(Vec3.atLowerCornerOf(origin).add(.46875,.78125,-.03125)),"snap to pixel grid");
        for (double offset : new double[]{0,.125}) {
            var start = a.add(0,offset,0);
            check(SurfaceRouter.path(level,start,start.add(3,0,0)).size()==1,"parallel straight");
        }
        level.setBlockAndUpdate(origin.east().north(),Blocks.STONE.defaultBlockState());
        var path = SurfaceRouter.path(level,a,a.add(3,0,0));
        check(path != null && path.size() >= 3,"automatic detour");
        var prev = a;
        for (var next : path) {
            check(new WireCurve(prev,next,false,WireProfile.DEFAULT).clear(level,null,null),"detour clearance");
            prev = next;
        }
        check(SurfaceRouter.join(level,a,a.add(3,0,0),null,null,false,true)==null,"manual mode must not tunnel through solid blocks");
        h.succeed();
    }

    private static void ports(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h,0,1,JUNCTION);
        var b = node(h,3,1,DISCONNECT);
        var stack = new ItemStack(item("surface_tool"));
        p.setPos(Vec3.atCenterOf(a.getBlockPos().above()));
        for (int i=0; i<8; i++) {
            var pin = Terminals.point(a,i);
            check(Terminals.aimed(a,pin)==i && a.getBlockState().getShape(h.getLevel(),a.getBlockPos())
                    .toAabbs().stream().anyMatch(box -> box.move(a.getBlockPos()).contains(pin)),"pin geometry");
        }
        a.use(p,stack,Terminals.point(a,2));
        b.use(p,stack,Terminals.point(b,1));
        reload(h,a);
        check(!Terminals.available(a,2) && Terminals.available(a,1) && !Terminals.available(b,1),"reserved pins");
        a.use(p,stack,Terminals.point(a,2));
        check(!stack.has(ModComponents.WIRE_START.get()),"occupied pin rejected");
        h.succeed();
    }

    private static void aim(ServerPlayer p, Vec3 point, ItemStack tool) {
        p.setItemInHand(InteractionHand.MAIN_HAND,tool);
        p.setPos(point.add(0,1,0));
        p.setXRot(90);
        p.setYRot(0);
        var hit = WireHit.pick(p);
        check(hit != null && hit.point().distanceTo(point)<.01,"pick actual cable " + point);
        tool.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);
    }

    private static void editing(GameTestHelper h) {
        var p = survivalPlayer(h);
        var a = node(h,0,1,GENERATOR);
        var b = node(h,3,1,CRUSHER);
        p.getInventory().setItem(3,new ItemStack(item("insulated_cable"),3));
        pair(p,a,1,b,0,false);
        var start = a.wires().getFirst().points().getFirst();
        var tool = new ItemStack(item("surface_tool"));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.DYE.pick(net.minecraft.world.item.DyeColor.RED)));
        aim(p,start.add(1.5,0,0),tool);
        reload(h,a);
        check(a.wires().equals(b.wires()) && a.wires().getFirst().tint() >= 0 && p.getOffhandItem().isEmpty(),"persistent dye");
        var cutter = new ItemStack(item("wire_cutters"));
        aim(p,start.add(2,0,0),cutter);
        aim(p,start.add(1,0,0),cutter);
        var left = a.wires().getFirst();
        var right = b.wires().getFirst();
        check(left.open() && right.open() && left.paid()+right.paid()==2,"two paid ends");
        var dropped = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(start,start.add(3,0,0)).inflate(1));
        check(dropped.stream().map(e -> e.getItem()).filter(i -> i.is(item("insulated_cable")))
                .mapToInt(ItemStack::getCount).sum()==1,"exact refund");
        aim(p,left.endpoint(),tool);
        check(tool.get(ModComponents.WIRE_ROUTE.get())==left.id(),"select loose end");
        p.getInventory().setItem(3,new ItemStack(item("insulated_cable"),1));
        p.setShiftKeyDown(true);
        aim(p,right.endpoint(),tool);
        check(a.wires().equals(b.wires()) && !a.wires().getFirst().open() && a.wires().getFirst().paid()==3,"merge");
        h.succeed();
    }

    private static void detached(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h,0,1,GENERATOR);
        var b = node(h,3,1,CRUSHER);
        pair(p,a,1,b,0,false);
        var original = a.wires().getFirst();
        var point = original.points().getFirst().add(1.25,0,0);
        var chunk = h.getLevel().getChunkAt(a.getBlockPos());
        chunk.removeBlockEntity(a.getBlockPos());
        try {
            var tool = new ItemStack(item("surface_tool"));
            aim(p,point,tool);
            check(WirePlan.source(h.getLevel(),tool)!=null && !chunk.getBlockEntities().containsKey(a.getBlockPos()),
                    "picking a tap never looks up the original terminal");
        } finally {
            chunk.setBlockEntity(a);
        }
        h.succeed();
    }

    private static void unpaid(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h,0,1,GENERATOR);
        var b = node(h,3,1,CRUSHER);
        var c = node(h,1,3,ELECTRIC_FURNACE);
        pair(p,a,1,b,0,false);
        var original = a.wires().getFirst();
        var point = original.points().getFirst().add(1.25,0,0);
        var tool = new ItemStack(item("surface_tool"));
        var builder = survivalPlayer(h);
        aim(builder,point,tool);
        c.use(builder,tool,builder.position());
        check(c.wires().isEmpty() && a.wires().getFirst().equals(original) && b.wires().getFirst().equals(original)
                && WirePlan.source(h.getLevel(),tool)!=null,"no debit or split on failure");
        builder.getInventory().setItem(3,new ItemStack(item("insulated_cable"),10));
        c.use(builder,tool,builder.position());
        check(c.wires().size()==1 && c.wires().getFirst().paid()+builder.getInventory().countItem(item("insulated_cable"))==10,
                "retry charges only the new leg");
        h.succeed();
    }

    private static void reverseBranch(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h,0,1,GENERATOR);
        var b = node(h,3,1,CRUSHER);
        var c = node(h,1,3,ELECTRIC_FURNACE);
        pair(p,a,1,b,0,false);
        var original = a.wires().getFirst();
        var point = original.points().getFirst().add(1.25,0,0);
        var tool = begin(p,c);
        aim(p,point,tool);
        check(!tool.has(ModComponents.WIRE_START.get()) && c.wires().size()==1 && c.wires().getFirst().toJoint(),
                "finish directly on trunk");
        var store = WireStore.get(h.getLevel());
        var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        var copy = WireStore.CODEC.parse(ops,WireStore.CODEC.encodeStart(ops,store).getOrThrow()).getOrThrow();
        var pin = c.wires().getFirst().endpoint();
        check(copy.find(original.id())==null && copy.joint(pin).wires().size()==3
                && copy.joint(pin).wires().containsAll(a.wires()) && copy.joint(pin).wires().containsAll(b.wires()),
                "dimension storage rebuilds all legs without terminal entities");
        h.succeed();
    }

    private static void cancelBranch(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h,0,1,GENERATOR);
        var b = node(h,3,1,CRUSHER);
        pair(p,a,1,b,0,false);
        var original = a.wires().getFirst();
        var point = original.points().getFirst().add(1.25,0,0);
        var tool = new ItemStack(item("surface_tool"));
        aim(p,point,tool);
        p.setXRot(-90);
        tool.getItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);
        check(!tool.has(ModComponents.WIRE_START.get()) && a.wires().getFirst().equals(original)
                && b.wires().getFirst().equals(original) && h.getLevel().isEmptyBlock(BlockPos.containing(point)),
                "cancel leaves no ghost block or split");
        aim(p,point,tool);
        a.use(p,new ItemStack(item("wire_cutters")),p.position());
        check(WirePlan.source(h.getLevel(),tool)==null && b.wires().isEmpty(),"stale tap rejected");
        h.succeed();
    }

    private static void branch(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h,0,1,GENERATOR);
        var b = node(h,3,1,CRUSHER);
        var c = node(h,1,3,ELECTRIC_FURNACE);
        pair(p,a,1,b,0,false);
        var point = a.wires().getFirst().points().getFirst().add(1.25,0,0);
        var tool = new ItemStack(item("surface_tool"));
        aim(p,point,tool);
        check(h.getLevel().isEmptyBlock(BlockPos.containing(point)) && a.wires().equals(b.wires()),"tap deferred");
        var pin = Terminals.point(WirePlan.source(h.getLevel(),tool),0);
        c.use(p,tool,p.position());
        var joint = WireStore.get(h.getLevel()).joint(pin);
        check(joint != null && h.getLevel().isEmptyBlock(BlockPos.containing(point)),"logical junction");
        check(joint.wires().size()==3 && c.wires().size()==1,"three legs");
        a.energy().set(300);
        h.runAfterDelay(20,()->{
            check(b.energy().getAmountAsInt()>0 && c.energy().getAmountAsInt()>0
                    && b.energy().amount()+c.energy().amount()>299 && b.energy().amount()+c.energy().amount()<300,"branch distribution");
            h.succeed();
        });
    }

    private static void pair(ServerPlayer p,GridNode a,int i,GridNode b,int j,boolean air) {
        var tool = new ItemStack(item(air ? "overhead_tool" : "surface_tool"));
        p.setPos(Vec3.atCenterOf(a.getBlockPos().above()));
        a.use(p,tool,Terminals.point(a,i));
        b.use(p,tool,Terminals.point(b,j));
        check(!Terminals.available(a,i) && !Terminals.available(b,j),"connection " + i + " to " + j);
    }

    private static void emptySplice(GameTestHelper h) {
        var joint = node(h,1,1,SPLICE);
        var origin = Vec3.atCenterOf(joint.getBlockPos());
        check(!Terminals.ready(joint) && !Terminals.available(joint,0), "no terminal before route sync");
        check(Terminals.point(joint,0).equals(origin) && Terminals.aimed(joint,origin)==-1,
                "empty splice never looks up static pins");
        h.runAfterDelay(3, () -> {
            check(h.getLevel().isEmptyBlock(joint.getBlockPos()),"orphan splice removed");
            h.succeed();
        });
    }

    private static void floorBundle(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var level=h.getLevel();
        for (int z=0;z<4;z++) {
            level.setBlockAndUpdate(h.absolutePos(new BlockPos(1,1,z)),Blocks.STONE.defaultBlockState());
        }
        var a=node(h,1,0,TERMINAL_STRIP);
        var b=node(h,1,3,TERMINAL_STRIP);
        for (int i=0;i<3;i++) pair(p,a,2*i+1,b,2*i,false);
        reload(h,a);
        check(a.wires().equals(b.wires()) && a.wires().size()==3,"three wired pairs");
        for (var wire:a.wires()) {
            boolean onFloor=false;
            for (int i=0;i<wire.segmentCount();i++) {
                var segment=wire.segment(i);
                var delta=segment.to().subtract(segment.from());
                check((delta.x==0?0:1)+(delta.y==0?0:1)+(delta.z==0?0:1)==1,"orthogonal floor lead");
                if (Math.abs(delta.z)>1) {
                    onFloor=true;
                    check(segment.from().y==a.getBlockPos().getY()+1./32,"flush floor insulation");
                    check(SurfaceRouter.join(level,segment.from(),segment.to(),null,null,false,true)==null,
                            "overlapping manual cable rejected");
                }
            }
            check(onFloor,"guided drop outside the terminal housing");
        }
        var mid = a.wires().getFirst().points().stream().filter(v -> v.y==a.getBlockPos().getY()+1./32)
                .findFirst().orElseThrow().with(Direction.Axis.Z,a.getBlockPos().getZ()+1.53125);
        var tool = new ItemStack(item("surface_tool"));
        aim(p,mid,tool);
        var joint = WirePlan.source(level,tool);
        check(joint!=null && Terminals.point(joint,0).distanceTo(mid)<.001 && level.isEmptyBlock(BlockPos.containing(mid))
                && a.wires().equals(b.wires()),"floor tap waits without changing trunk");
        var outer = a.wires().getLast().points().stream().filter(v -> v.y==mid.y)
                .findFirst().orElseThrow().with(Direction.Axis.Z,mid.z);
        int direction = mid.x < outer.x ? -1 : 1;
        for (var point : java.util.List.of(mid,outer)) {
            var branch = new ItemStack(item("surface_tool"));
            aim(p,point,branch);
            var dest = point.add(direction,0,0);
            var floor = BlockPos.containing(dest).below();
            level.setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
            p.setXRot(-90);
            var click = new BlockHitResult(dest.add(0,-1./32,0),Direction.UP,floor,false);
            branch.getItem().useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,click));
            var tap = WireStore.get(level).joint(point);
            check(tap!=null && tap.wires().size()==3 && tap.wires().stream().anyMatch(Wire::open),
                    "each outside lane supports a floor branch");
            direction = -direction;
        }
        check(BlockPos.containing(mid).equals(BlockPos.containing(outer)) && level.isEmptyBlock(BlockPos.containing(mid))
                && WireStore.get(level).joint(mid)!=WireStore.get(level).joint(outer),"independent taps in one voxel");
        h.succeed();
    }

    private static void channels(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var source = node(h,0,0,GENERATOR);
        var sw = node(h,0,1,TRIPLE_SWITCH);
        var strip = node(h,0,2,TERMINAL_STRIP);
        var correct = node(h,0,3,CRUSHER);
        var isolated = node(h,2,3,CRUSHER);
        pair(p,source,0,sw,0,false);
        pair(p,sw,1,strip,0,false);
        pair(p,sw,3,strip,2,false);
        pair(p,strip,1,correct,0,false);
        pair(p,strip,3,isolated,0,false);
        reload(h,strip);
        sw.use(p,ItemStack.EMPTY,p.position());
        reload(h,sw);
        source.energy().set(300);
        h.runAfterDelay(10,()->{
            check(source.energy().getAmountAsInt()==300,"open all three poles");
            sw.use(p,ItemStack.EMPTY,p.position());
        });
        h.runAfterDelay(30,()->{
            check(losses(correct,300) && isolated.energy().getAmountAsInt()==0,
                    "isolated channels must not leak energy");
            h.succeed();
        });
    }

    private static void bundle(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h,0,0,CROSSARM);
        var b = node(h,0,3,CROSSARM);
        for (int i=0;i<3;i++) pair(p,a,2*i+1,b,2*i,true);
        reload(h,a);
        check(a.wires().size()==3 && a.wires().equals(b.wires()),"parallel overhead spans");
        for (int i=1;i<3;i++) {
            var point = a.wires().get(i).curve(0).point(.5);
            check(Math.abs(point.distanceTo(a.wires().get(i-1).curve(0).point(.5))-5./16)<1e-6,
                    "even spacing along catenaries");
        }
        h.succeed();
    }

    private static void fixtures(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(1,2,1));
        for (var type : Industry.Device.values()) {
            if (type==SPLICE || type==WIRE_CLIP) continue;
            var state = Industry.block(type).defaultBlockState();
            var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
            for (var dir : Direction.Plane.HORIZONTAL) {
                if (state.hasProperty(facing)) state=state.setValue(facing,dir);
                h.getLevel().setBlockAndUpdate(pos,state);
                var n = (GridNode)h.getLevel().getBlockEntity(pos);
                for (int i=0;i<Terminals.count(type);i++) {
                    Vec3 pin = Terminals.point(n,i);
                    check(Terminals.aimed(n,pin)==i && state.getShape(h.getLevel(),pos).toAabbs().stream()
                            .anyMatch(box->box.move(pos).contains(pin)),type+" pin "+i+" "+dir);
                }
            }
        }
        h.succeed();
    }

    private static void alternate(GameTestHelper h) {
        var p=Vec3.atCenterOf(h.absolutePos(new BlockPos(1,4,1)));
        var q=p.add(1,.25,.5);
        var path=SurfaceRouter.join(h.getLevel(),p,q,null,null,false,true);
        check(path!=null && path.equals(java.util.List.of(p.add(0,.25,0),p.add(0,.25,.5),q)),
                "shortest axis first, no diagonal");
        h.succeed();
    }

    private static void reservation(GameTestHelper h) {
        var a = node(h,0,1,GENERATOR);
        var b = node(h,3,1,CRUSHER);
        var c = node(h,0,3,CRUSHER);
        var first = h.makeMockServerPlayerInLevel();
        var second = survivalPlayer(h);
        var wire = item("insulated_cable");
        second.getInventory().setItem(3,new ItemStack(wire,8));
        var tool = begin(first,a);
        var stale = begin(second,a);
        b.use(first,tool,Terminals.point(b,0));
        c.use(second,stale,Terminals.point(c,0));
        check(a.wires().size()==1 && c.wires().isEmpty() && second.getInventory().countItem(wire)==8,
                "late connection cannot steal a terminal or spend cable");
        check(!stale.has(ModComponents.WIRE_START.get()),"expired selection cleared");
        h.succeed();
    }

    private static void stress(GameTestHelper h) {
        // A serpentine chain makes every dispatch visit all 128 nodes.
        var p = h.makeMockServerPlayerInLevel();
        GridNode source = null, last = null;
        var level = h.getLevel();
        for (int i=0;i<128;i++) {
            int y=i/16, row=i/4, z=row%4, x=i%4;
            var pos=h.absolutePos(new BlockPos(row%2==0 ? x : 3-x,2+y,y%2==0 ? z : 3-z));
            var kind=i==0 ? GENERATOR : i==127 ? CRUSHER : JUNCTION;
            level.setBlockAndUpdate(pos,Industry.block(kind).defaultBlockState());
            var next=(GridNode)level.getBlockEntity(pos);
            if (last!=null) {
                // Use the outward pins so the layer above does not obstruct a raised crossover.
                var d=pos.subtract(last.getBlockPos());
                int out=d.getX()>0?2:d.getX()<0?1:d.getZ()>0?4:d.getZ()<0?3:0;
                int in=d.getX()>0?1:d.getX()<0?2:d.getZ()>0?3:d.getZ()<0?4:0;
                pair(p,last,last==source ? 1 : out,next,kind==CRUSHER ? 0 : in,false);
            }
            else source=next;
            last=next;
        }
        var a=source;
        var b=last;
        a.energy().set(3200);
        long before=System.nanoTime();
        h.runAfterDelay(110,()->{
            check(losses(b,3200) && a.energy().getAmountAsInt()==0,"128 node throughput");
            System.out.println("WIRE_STRESS 128 nodes, 127 links, 110 ticks, ms="+(System.nanoTime()-before)/1000000);
            h.succeed();
        });
    }

    private static void survival(GameTestHelper h) {
        var p = survivalPlayer(h);
        var a = node(h, 0, 1, GENERATOR);
        var b = node(h, 3, 1, CRUSHER);
        var cable = item("insulated_cable");
        p.getInventory().setItem(2, new ItemStack(cable, 2));
        tool(p, a, b, "surface_tool");
        check(a.wires().isEmpty() && p.getInventory().countItem(cable) == 2, "atomic insufficient cable");
        p.getInventory().setItem(3, new ItemStack(cable, 3));
        pair(p,a,1,b,0,false);
        check(p.getInventory().countItem(cable) == 2 && b.wires().getFirst().paid() == 3, "exact cable payment");
        var fuel = new ItemStack(Items.COAL, 4);
        a.use(p, fuel, p.position());
        check(a.getItem(0).getCount() == 4 && fuel.isEmpty(), "survival input");
        h.succeed();
    }

    private static void mounts(GameTestHelper h) {
        var world = h.getLevel();
        var p = h.absolutePos(new BlockPos(1, 2, 1));
        for (Direction face : Direction.values()) {
            var support = p.relative(face.getOpposite());
            world.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
            var state = Industry.block(WIRE_CLIP).defaultBlockState().setValue(GridBlock.FACING, face);
            check(state.canSurvive(world, p), "mount on " + face);
            world.setBlockAndUpdate(p, state);
            check(state.getShape(world, p).bounds().move(p).contains(Wire.anchor(p, state)), "anchor on clip " + face);
            world.setBlockAndUpdate(support, Blocks.AIR.defaultBlockState());
            check(world.getBlockState(p).isAir(), "lost support " + face);
        }
        h.succeed();
    }

    private static void lamp(GameTestHelper h) {
        var lamp = node(h, 1, 1, INDUSTRIAL_LAMP);
        lamp.energy().set(25);
        h.runAfterDelay(10, () -> check(lamp.getBlockState().getValue(GridBlock.LIT), "lamp lights"));
        h.runAfterDelay(35, () -> {
            check(!lamp.getBlockState().getValue(GridBlock.LIT) && lamp.energy().getAmountAsInt() == 0,
                    "lamp runs out");
            h.succeed();
        });
    }

    private static void minerals(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var plains = registries.lookupOrThrow(Registries.BIOME).getValue(Biomes.PLAINS);
        var nether = registries.lookupOrThrow(Registries.BIOME).getValue(Biomes.NETHER_WASTES);
        for (var m : Industry.MINERALS) {
            var feature = registries.lookupOrThrow(Registries.PLACED_FEATURE).getValue(id(m.name() + "_ore"));
            check(feature != null && plains.getGenerationSettings().hasFeature(feature)
                    && !nether.getGenerationSettings().hasFeature(feature), "overworld ore " + m.name());
            check(Industry.process(CRUSHER, item("raw_" + m.name())) == item("crushed_" + m.name()), "crush");
            check(Industry.process(ELECTRIC_FURNACE, item("crushed_" + m.name())) == item(m.product()), "refine");
        }
        h.succeed();
    }

    private static void processing(GameTestHelper h) {
        var crusher = node(h, 0, 0, CRUSHER);
        var furnace = node(h, 1, 0, ELECTRIC_FURNACE);
        var cutter = node(h, 2, 0, WAFER_CUTTER);
        for (var n : new GridNode[]{crusher, furnace, cutter}) n.energy().set(1200);
        crusher.setItem(0, new ItemStack(item("raw_quartzite")));
        furnace.setItem(0, new ItemStack(item("crushed_quartzite")));
        cutter.setItem(0, new ItemStack(item("silicon")));
        h.runAfterDelay(115, () -> {
            check(crusher.getItem(1).is(item("crushed_quartzite")) && crusher.getItem(1).getCount() == 2, "crush");
            check(furnace.getItem(1).is(item("silicon")) && furnace.energy().getAmountAsInt() == 0, "silicon");
            check(cutter.getItem(1).is(item("silicon_wafer")) && cutter.getItem(1).getCount() == 4, "wafers");
            h.succeed();
        });
    }

    private static void electronicsProduction(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var assembler=node(h,0,0,ELECTRONICS_ASSEMBLER);
        var source=node(h,1,0,CREATIVE_VOLTAGE_SOURCE);
        var tester=node(h,2,0,BOARD_TESTER);
        wire(p,source,assembler);
        wire(p,source,tester);

        String[][] batches={{"etching_batch","circuit_board"},{"diode_batch","diode"},
                {"transistor_batch","transistor"},{"pcb_mounting_batch","unverified_control_board"}};
        int[] yields={4,8,6,2};
        for (int i=0;i<batches.length;i++) {
            var input=item(batches[i][0]);
            check(Industry.process(ELECTRONICS_ASSEMBLER,input)==item(batches[i][1])
                    && Industry.productionCount(ELECTRONICS_ASSEMBLER,input)==yields[i],
                    "production batch "+batches[i][0]);
        }
        var kit=new ItemStack(item("pcb_mounting_batch"));
        check(assembler.canPlaceItemThroughFace(0,kit,Direction.UP) && !tester.canPlaceItem(0,kit)
                && !tester.canPlaceItem(0,new ItemStack(item("control_board"))),"separate mounting and testing inputs");
        assembler.setItem(0,kit);
        assembler.setItem(1,new ItemStack(item("unverified_control_board"),63));
        h.runAfterDelay(20,()->{
            check(assembler.getItem(0).getCount()==1 && assembler.getItem(1).getCount()==63,
                    "batch waits until there is room for the entire output");
            assembler.removeItem(1,64);
        });
        h.runAfterDelay(70,()->reload(h,assembler));
        h.runAfterDelay(137,()->{
            check(assembler.getItem(0).isEmpty() && assembler.getItem(1).is(item("unverified_control_board"))
                    && assembler.getItem(1).getCount()==2,"mounting completes across save and load");
            check(tester.canPlaceItemThroughFace(0,assembler.getItem(1),Direction.WEST)
                    && tester.canTakeItemThroughFace(1,new ItemStack(item("control_board")),Direction.DOWN),
                    "input and output are accessible to hoppers");
            tester.setItem(0,assembler.removeItem(1,64));
        });
        h.runAfterDelay(252,()->{
            check(tester.getItem(0).getCount()==1 && tester.getItem(1).is(item("control_board"))
                    && tester.getItem(1).getCount()==1,"tester certifies one board per cycle");
        });
        h.runAfterDelay(261,()->{
            check(tester.getItem(0).getCount()==1,"second board is still being checked");
        });
        h.runAfterDelay(349,()->{
            check(tester.getItem(0).isEmpty() && tester.getItem(1).getCount()==2,
                    "two finished control boards from the mounted batch");
            h.succeed();
        });
    }

    private static void warehousing(GameTestHelper h) {
        var n = node(h, 1, 1, CRUSHER);
        n.energy().set(4000);
        n.setItem(0, new ItemStack(item("raw_bauxite")));
        n.setItem(1, new ItemStack(item("crushed_bauxite"), 63));
        h.runAfterDelay(110, () -> {
            check(n.getItem(1).getCount() == 63 && n.getItem(0).getCount() == 1
                    && n.energy().getAmountAsInt() == 4000, "blocked output consumes nothing");
            h.succeed();
        });
    }

    private static boolean losses(GridNode sink,double supplied) {
        return sink.energy().amount()>supplied*.95 && sink.energy().amount()<supplied;
    }

    private static void parallelDC(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var a=node(h,0,0,GENERATOR);
        var b=node(h,3,0,CRUSHER);
        pair(p,a,1,b,1,false);
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(item("nichrome_cable")));
        pair(p,a,0,b,0,false);
        var lines=a.wires();
        check(lines.size()==2 && lines.get(1).cable()==Cable.NICHROME,"two dissimilar conductors");
        double r=1/(1/lines.getFirst().resistance()+1/lines.getLast().resistance());
        double expected=320-Math.pow(320/.25/240,2)*r*.25;
        a.energy().set(320);
        h.runAfterDelay(15,()->{
            check(Math.abs(b.energy().amount()-expected)<1e-6,"parallel equivalent resistance");
            h.succeed();
        });
    }

    private static void protection(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var a=node(h,0,0,GENERATOR);
        var breaker=node(h,1,0,CIRCUIT_BREAKER);
        var b=node(h,2,0,CRUSHER);
        wire(p,a,breaker);
        wire(p,breaker,b);
        p.setShiftKeyDown(true);
        a.use(p,new ItemStack(item("meter")),p.position());
        p.setShiftKeyDown(false);
        reload(h,a);
        check(a.voltage()==120,"voltage selector saved");
        a.energy().set(320);
        h.runAfterDelay(12,()->{
            reload(h,breaker);
            check(breaker.tripped() && b.energy().amount()==0 && a.energy().amount()==320,"8 A overload latches without debit");
            breaker.use(p,ItemStack.EMPTY,p.position());
            a.energy().set(100);
        });
        h.runAfterDelay(25,()->{
            check(!breaker.tripped() && losses(b,100),"manual reset under safe load");
            h.succeed();
        });
    }

    private static void board(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var relay=node(h,0,0,SIGNAL_RELAY);
        var contact=node(h,2,0,CONTACTOR);
        p.setPos(Vec3.atCenterOf(relay.getBlockPos().above()));
        var board=new ItemStack(item("logic_board"));
        p.setItemInHand(InteractionHand.MAIN_HAND,board);
        int slot=p.getInventory().getSelectedSlot();
        String cells="I+!+O"+".".repeat(58);
        check(!BoardDesign.check("I.O"+".".repeat(60)).valid() && !BoardDesign.check("I+O......++"+".".repeat(52)).valid()
                && !BoardDesign.check("I+O"+".".repeat(59)+"+").valid(),"broken, shorted and detached traces");
        check(BoardDesign.check("IRBO"+".".repeat(59)).run(2)==0 && BoardDesign.check("IRBO"+".".repeat(59)).run(3)==15,
                "ordered signals");
        var edit=new BoardDesign(slot,BoardDesign.BLANK,cells);
        check(!new BoardDesign(slot+1,BoardDesign.BLANK,cells).save(p) && edit.save(p) && !edit.save(p),"validate hand and reject stale saves");
        check(!contact.connected() && relay.connected(),"default contact polarity");
        contact.use(p,board,p.position());
        reload(h,contact);
        check(contact.connected(),"inverted board closes contactor");
        for(var n:java.util.List.of(relay,contact))
            h.getLevel().setBlockAndUpdate(n.getBlockPos().south(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        check(!contact.connected() && !relay.connected(),"redstone opens relay and inverted contactor");
        p.setShiftKeyDown(true);
        contact.use(p,ItemStack.EMPTY,p.position());
        check(contact.getItem(0).isEmpty() && contact.connected(),"eject restores normal control");
        h.succeed();
    }

    private static void materials(GameTestHelper h) {
        var p=survivalPlayer(h);
        var a=node(h,0,0,GENERATOR);
        var b=node(h,3,0,CRUSHER);
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(item("aluminium_cable"),8));
        pair(p,a,1,b,0,false);
        var w=a.wires().getFirst();
        check(w.cable()==Cable.ALUMINIUM && p.getOffhandItem().getCount()+w.paid()==8,"consume exact cable type");
        check(Math.abs(w.resistance()-w.length()*.0282/2.5)<1e-9,"resistivity and area");
        reload(h,b);
        check(b.wires().getFirst().equals(w),"cable type survived save");
        a.use(p,new ItemStack(item("wire_cutters")),p.position());
        var drops=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(a.getBlockPos()).inflate(.5));
        check(drops.stream().anyMatch(e->e.getItem().is(item("aluminium_cable")) && e.getItem().getCount()==w.paid()),
                "correct material returned");
        h.succeed();
    }

    private static void instruments(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var source=node(h,0,0,GENERATOR);
        var a=node(h,1,0,AMMETER);
        var v=node(h,2,0,VOLTMETER);
        var w=node(h,3,0,WATTMETER);
        var sink=node(h,3,1,CRUSHER);
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(item("light_cable")));
        wire(p,source,a);
        wire(p,a,v);
        wire(p,v,w);
        wire(p,w,sink);
        source.energy().set(4000);
        h.runAfterDelay(15,()->{
            check(source.energy().amount()<4000 && Math.abs((4000-source.energy().amount())%240)<.001,
                    "light wire limited to 4 A at 240 V");
            check(sink.energy().amount()>0 && sink.energy().amount()<4000-source.energy().amount(),"positive losses");
            for (var n:java.util.List.of(a,v,w)) check(n.getBlockState().getValue(GridBlock.LIT),"live instrument");
            h.succeed();
        });
    }

    private static void voltagePlot(GameTestHelper h) {
        var creative=h.makeMockServerPlayerInLevel();
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var plotter=node(h,1,0,GRAPH_PLOTTER);
        var lamp=node(h,2,0,INDUSTRIAL_LAMP);
        creative.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(item("light_cable")));
        wire(creative,source,plotter);
        wire(creative,source,lamp);
        var controls=openMachine(creative,source);
        var survival=survivalPlayer(h);
        var restricted=openMachine(survival,source);
        check(!restricted.clickMenuButton(survival,0) && !restricted.clickMenuButton(survival,1),
                "source controls require creative mode");
        h.runAfterDelay(16,()->{
            var trace=plotter.graphSnapshot();
            check(trace[trace.length-1]==2400 && lamp.energy().amount()>0 && source.energy().amount()==0,
                    "fuel-free source powers load and plotter reads 240 V");
            check(controls.clickMenuButton(creative,0),"creative voltage selector");
        });
        h.runAfterDelay(32,()->{
            var trace=plotter.graphSnapshot();
            check(trace[trace.length-1]==1200,"plotter reads the changed voltage");
            var reg=h.getLevel().registryAccess();
            var data=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,reg);
            plotter.saveWithoutMetadata(data);
            var restored=new GridNode(plotter.getBlockPos(),plotter.getBlockState());
            restored.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING,reg,data.buildResult()));
            check(java.util.Arrays.equals(trace,restored.graphSnapshot()),"saved voltage trace");
            check(controls.clickMenuButton(creative,1),"creative output switch");
        });
        h.runAfterDelay(50,()->{
            var trace=plotter.graphSnapshot();
            check(trace[trace.length-1]==0,"plotter reads zero once the source is off");
            h.succeed();
        });
    }

    private static GridMenu openMachine(ServerPlayer player,GridNode node) {
        player.setPos(Vec3.atCenterOf(node.getBlockPos().above()));
        // The embedded GameTest connection does not negotiate NeoForge's open-screen channel.
        var menu=GridMenu.create(1,player.getInventory(),node);
        player.containerMenu=menu;
        check(menu.device==node.device() && menu.stillValid(player),"machine identity and distance");
        return menu;
    }

    private static void machineMenu(GameTestHelper h) {
        var p=survivalPlayer(h);
        var n=node(h,0,0,CRUSHER);
        n.energy().set(1600);
        var menu=openMachine(p,n);
        check(menu.slots.size()==38 && !menu.getSlot(1).mayPlace(new ItemStack(Items.COAL))
                && !menu.getSlot(0).mayPlace(new ItemStack(Items.COAL)),"reject invalid inserts");
        p.getInventory().setItem(9,new ItemStack(item("raw_bauxite"),3));
        check(!menu.quickMoveStack(p,2).isEmpty() && n.getItem(0).getCount()==3 && p.getInventory().getItem(9).isEmpty(),
                "shift click to real hopper input");
        check(!menu.clickMenuButton(p,0) && !menu.clickMenuButton(p,1),"no unrelated actions");
        n.setItem(1,new ItemStack(item("crushed_bauxite"),63));
        menu.broadcastChanges();
        check(menu.status().equals("full_output"),"output blockage");
        check(menu.quickMoveStack(p,1).getCount()==63 && n.getItem(1).isEmpty(),"shift-click extracts");
        h.runAfterDelay(110,()->{
            menu.broadcastChanges();
            check(menu.getSlot(1).getItem().getCount()==2 && menu.energy()<1600 && n.getItem(0).getCount()==2,
                    "recipe changes live menu contents");
            h.getLevel().removeBlock(n.getBlockPos(),false);
            check(!menu.stillValid(p),"removed node invalidates menu");
            h.succeed();
        });
    }

    private static void panels(GameTestHelper h) {
        for (var type:Industry.Device.values()) {
            if (Terminals.polarizedPanel(type)) {
                int expected=type==WATTMETER ? 3 : 2;
                check(Terminals.count(type)==expected,"panel contact count on "+type);
            }
        }
        var p=survivalPlayer(h);
        for(var type:java.util.List.of(GENERATOR,BATTERY_BANK,GRID_PORT,SOLAR_PANEL,CONTACTOR,SIGNAL_RELAY,ELECTRIC_FURNACE,WAFER_CUTTER)) {
            var n=node(h,0,0,type);
            if(type==BATTERY_BANK)n.energy().set(91234);
            var m=openMachine(p,n);
            if(type==BATTERY_BANK)check(m.energy()==91234 && m.capacity()==100000,"bank data exceeds signed short");
            if(type.source())check(m.clickMenuButton(p,0) && n.voltage()==120 && m.voltage()==120,"voltage button");
            if(type==GENERATOR)check(m.getSlot(0).mayPlace(new ItemStack(Items.CHARCOAL))
                    && !m.getSlot(0).mayPlace(new ItemStack(Items.IRON_INGOT)),"fuel validation");
            if(type.programmable()) {
                check(!m.getSlot(0).mayPlace(new ItemStack(item("logic_board"))),"reject blank board");
                check(m.clickMenuButton(p,1) && !m.enabled(),"disable from panel");
            }
            p.closeContainer();
            check(!m.clickMenuButton(p,0),"stale action rejected");
        }
        h.succeed();
    }

    private static void thermalPart(ServerLevel level,BlockPos controller,Direction front,
                                    ThermalGenerator.Part part,Direction sectionFacing) {
        var item=(net.minecraft.world.item.BlockItem)Industry.item(part.id);
        level.setBlockAndUpdate(part.position(controller,front),item.getBlock().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING,sectionFacing));
    }

    private static void thermalGenerator(GameTestHelper h) {
        var world=h.getLevel();
        var player=h.makeMockServerPlayerInLevel();
        var source=node(h,0,0,THERMAL_GENERATOR);
        var sink=node(h,3,0,CRUSHER);
        var pos=source.getBlockPos();
        var front=Direction.NORTH;
        var radiator=ThermalGenerator.Part.RADIATOR;
        var radiatorPos=radiator.position(pos,front);
        source.setItem(0,new ItemStack(Items.CHARCOAL,2));
        wire(player,source,sink);
        var menu=openMachine(player,source);
        check(menu.generatorStructure()==0 && menu.getSlot(0).mayPlace(new ItemStack(Items.CHARCOAL))
                && !menu.getSlot(0).mayPlace(new ItemStack(Items.PAPER)),"controller reports sections and filters fuel");

        for (var part:ThermalGenerator.Part.values()) thermalPart(world,pos,front,part,front);
        thermalPart(world,pos,front,radiator,Direction.EAST);
        int[] pausedProgress={0};
        double[] pausedEnergy={0};
        GridNode[] restored={null};

        h.runAfterDelay(16,()->{
            menu.broadcastChanges();
            check(Integer.bitCount(menu.generatorStructure())==2 && source.getItem(0).getCount()==2
                    && source.energy().amount()==0 && sink.energy().amount()==0,"wrong orientation prevents ignition");
            thermalPart(world,pos,front,radiator,front);
        });
        h.runAfterDelay(41,()->{
            menu.broadcastChanges();
            check(menu.generatorStructure()==ThermalGenerator.COMPLETE && source.getItem(0).getCount()==1
                    && source.getBlockState().getValue(GridBlock.LIT) && sink.energy().amount()>0 && source.energy().amount()>0,
                    "completed rig generates and transfers power");
            pausedProgress[0]=menu.progress();
            pausedEnergy[0]=source.energy().amount();
            world.removeBlock(radiatorPos,false);
            sink.energy().set(0);
        });
        h.runAfterDelay(65,()->{
            menu.broadcastChanges();
            check(!source.getBlockState().getValue(GridBlock.LIT) && menu.progress()==pausedProgress[0]
                    && source.energy().amount()==pausedEnergy[0] && sink.energy().amount()==0 && menu.watts()==0,
                    "dismantling stops fuel and isolates stored energy");
            var registry=world.registryAccess();
            var data=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,registry);
            source.saveWithoutMetadata(data);
            var replacement=new GridNode(pos,source.getBlockState());
            replacement.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING,registry,data.buildResult()));
            world.removeBlockEntity(pos);
            world.setBlockEntity(replacement);
            restored[0]=replacement;
            check(replacement.energy().amount()==pausedEnergy[0] && replacement.getItem(0).getCount()==1
                    && replacement.wires().size()==1,"fuel, buffer and wiring restore from saved data");
        });
        h.runAfterDelay(86,()->{
            check(sink.energy().amount()==0 && restored[0].energy().amount()==pausedEnergy[0],
                    "reloaded controller waits for a complete rig");
            thermalPart(world,pos,front,radiator,front);
        });
        h.runAfterDelay(113,()->{
            check(restored[0].getBlockState().getValue(GridBlock.LIT) && restored[0].getItem(0).getCount()==1
                    && sink.energy().amount()>0,"reassembly resumes saved burn and network output");
            h.succeed();
        });
    }

    private static void rotatedThermalGenerator(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,1));
        var front=Direction.EAST;
        world.setBlockAndUpdate(pos,Industry.block(THERMAL_GENERATOR).defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING,front));
        var controller=(GridNode)world.getBlockEntity(pos);
        for (var part:ThermalGenerator.Part.values()) thermalPart(world,pos,front,part,front);
        controller.setItem(0,new ItemStack(Items.COAL));
        h.runAfterDelay(15,()->{
            check(controller.getBlockState().getValue(GridBlock.LIT) && controller.energy().amount()>=400,
                    "completed east-facing rig generates");
            h.succeed();
        });
    }

    private static void power(GameTestHelper h) {
        var world = h.getLevel();
        var port = node(h, 0, 1, GRID_PORT);
        var sink = node(h, 2, 1, CRUSHER);
        wire(h.makeMockServerPlayerInLevel(), port, sink);
        for(var node : java.util.List.of(port,sink)) for (Direction dir:Direction.values())
            check(world.getCapability(Capabilities.Energy.BLOCK,node.getBlockPos(),dir)==null,"no external energy capability");
        port.energy().set(320);
        double current=320/.25/240;
        double expected=320-current*current*port.wires().getFirst().resistance()*.25;
        h.runAfterDelay(15, () -> {
            check(Math.abs(sink.energy().amount()-expected)<1e-6 && port.energy().amount()<1e-6,
                    "source energy equals delivered joules plus I²Rt");
            reload(h,sink);
            check(Math.abs(sink.energy().amount()-expected)<1e-6,"fractional joules persist");
            h.succeed();
        });
    }

    private static void disconnect(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var source = node(h, 0, 1, GENERATOR);
        var sw = node(h, 1, 1, DISCONNECT);
        var target = node(h, 2, 1, BATTERY_BANK);
        wire(p, source, sw);
        wire(p, sw, target);
        sw.use(p, ItemStack.EMPTY, p.position());
        source.setItem(0, new ItemStack(Items.COAL));
        h.runAfterDelay(15, () -> {
            check(target.energy().getAmountAsInt() == 0 && source.energy().getAmountAsInt() > 0, "open switch");
            sw.use(p, ItemStack.EMPTY, p.position());
        });
        h.runAfterDelay(35, () -> {
            check(target.energy().getAmountAsInt() > 0, "closed switch");
            h.succeed();
        });
    }

    private static void clearBeneathSpan(GameTestHelper h, GridNode source) {
        // Low front sockets need space under a sagging cable, including the insulation radius.
        for (int x=0;x<=3;x++) for(int z=-1;z<=0;z++)
            h.getLevel().setBlockAndUpdate(source.getBlockPos().offset(x,-1,z),Blocks.AIR.defaultBlockState());
    }

    private static void geometry(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h, 0, 1, GENERATOR);
        var b = node(h, 3, 1, INDUSTRIAL_LAMP);
        clearBeneathSpan(h,a);
        BlockPos middle = a.getBlockPos().east();
        h.getLevel().setBlockAndUpdate(middle, Blocks.STONE.defaultBlockState());
        tool(p, a, b, "overhead_tool");
        check(a.wires().isEmpty(), "reject curve through solid block");
        h.getLevel().setBlockAndUpdate(middle, Blocks.AIR.defaultBlockState());
        tool(p, a, b, "overhead_tool");
        check(a.wires().size() == 1 && a.wires().getFirst().overhead(), "aerial wire");
        Vec3 from = Terminals.point(a,0);
        Vec3 to = a.wires().getFirst().endpoint();
        check(a.wires().getFirst().curve(0).point(0.5).y < from.y
                && new WireCurve(from, to, false, WireProfile.DEFAULT).point(0.5).y == from.y, "sag and straight run");
        tool(p, a, b, "surface_tool");
        check(b.wires().size() == 1, "reject duplicate");
        h.succeed();
    }

    private static void cut(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var a = node(h, 0, 0, JUNCTION);
        var b = node(h, 1, 0, JUNCTION);
        wire(p, a, b);
        b.use(p, new ItemStack(item("wire_cutters")), p.position());
        check(a.wires().isEmpty() && b.wires().isEmpty(), "cut both ends");
        wire(p, a, b);
        h.getLevel().setBlockAndUpdate(a.getBlockPos(), Blocks.AIR.defaultBlockState());
        check(b.wires().isEmpty(), "break cleans peer");
        h.succeed();
    }

    private static void persistence(GameTestHelper h) {
        var a = node(h, 0, 0, GENERATOR);
        var b = node(h, 2, 0, CRUSHER);
        wire(h.makeMockServerPlayerInLevel(), a, b);
        b.energy().set(955);
        b.setItem(0, new ItemStack(item("raw_cobaltite"), 3));
        var reg = h.getLevel().registryAccess();
        var data = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, reg);
        b.saveWithoutMetadata(data);
        var restored = new GridNode(b.getBlockPos(), b.getBlockState());
        restored.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, reg, data.buildResult()));
        check(b.wires().equals(restored.wires()) && restored.energy().getAmountAsInt() == 955
                && restored.getItem(0).getCount() == 3, "restore wires, power and input");
        h.succeed();
    }

    private static void automation(GameTestHelper h) {
        var n = node(h, 0, 0, CRUSHER);
        check(n.canPlaceItemThroughFace(0, new ItemStack(item("raw_silver")), Direction.UP)
                && !n.canPlaceItem(0, new ItemStack(Items.DIAMOND))
                && !n.canPlaceItem(1, new ItemStack(item("raw_silver")))
                && n.getSlotsForFace(Direction.DOWN)[0] == 1, "hopper rules");
        h.succeed();
    }

    private static void closedReturn(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var sink=node(h,3,0,CRUSHER);
        pair(p,source,0,sink,0,false);
        h.runAfterDelay(16,()->{
            check(sink.energy().amount()==0,"one conductor cannot power a two-terminal load");
            pair(p,source,1,sink,1,false);
        });
        h.runAfterDelay(37,()->{
            check(sink.energy().amount()>100,"return conductor closes the power circuit");
            sink.use(p,new ItemStack(item("wire_cutters")),Terminals.point(sink,1));
            sink.energy().set(0);
        });
        h.runAfterDelay(55,()->{
            check(sink.energy().amount()==0,"cutting the return stops the load");
            h.succeed();
        });
    }

    private static void closedSeriesSources(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var a=node(h,0,0,GENERATOR);
        var b=node(h,1,2,GENERATOR);
        var sink=node(h,3,0,CRUSHER);
        pair(p,a,0,sink,0,false);
        pair(p,b,1,sink,1,false);
        pair(p,a,1,b,0,false);
        a.energy().set(3200);
        b.energy().set(3200);
        h.runAfterDelay(22,()->{
            check(sink.energy().amount()>100 && a.energy().amount()<3200 && b.energy().amount()<3200,
                    "both series supplies transfer energy in the same solution");
            check(Math.abs(a.energy().amount()-b.energy().amount())<.001,"identical series sources carry equal current");
            h.succeed();
        });
    }

    private static void closedWaveform(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var plotter=node(h,3,0,GRAPH_PLOTTER);
        pair(p,source,0,plotter,0,false);
        pair(p,source,1,plotter,1,false);
        var menu=openMachine(p,source);
        check(menu.waveformAvailable() && menu.clickMenuButton(p,2) && menu.waveform()==1,
                "creative source can pick the waveform in a closed-circuit world");
        reload(h,source);
        h.runAfterDelay(104,()->{
            var samples=java.util.Arrays.stream(plotter.graphSnapshot()).summaryStatistics();
            check(samples.getMax()>2200 && samples.getMin()<-2200,
                    "plotter stores both polarities of the reloaded waveform: "+samples);
            h.succeed();
        });
    }

    private static void closedBreaker(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var fuse=node(h,3,0,CIRCUIT_BREAKER);
        pair(p,source,0,fuse,0,false);
        pair(p,source,1,fuse,1,false);
        h.runAfterDelay(20,()->{
            check(fuse.tripped(),"series overcurrent opens the breaker");
            h.succeed();
        });
    }

    private static void loop(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        var source = node(h, 0, 0, BATTERY_BANK);
        var a = node(h, 1, 0, JUNCTION);
        var b = node(h, 1, 2, JUNCTION);
        var c = node(h, 2, 1, JUNCTION);
        var sink = node(h, 3, 1, CRUSHER);
        wire(p, source, a);
        wire(p, a, b);
        wire(p, b, c);
        wire(p, c, a);
        wire(p, c, sink);
        source.energy().set(1200);
        h.runAfterDelay(50, () -> {
            check(source.energy().getAmountAsInt() == 0 && losses(sink,1200),
                    "loop conserves energy");
            h.succeed();
        });
    }
}

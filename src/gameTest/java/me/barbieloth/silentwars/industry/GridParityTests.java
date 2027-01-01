package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModGameRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static me.barbieloth.silentwars.industry.Industry.Device.*;

@EventBusSubscriber(modid="silentwars")
public final class GridParityTests {
    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        var rules=GameRuleMap.of();
        rules.set(ModGameRules.CLOSED_CIRCUITS.get(),true);
        var env=event.registerEnvironment(id("grid_parity"),new TestEnvironmentDefinition.SetGameRules(rules));
        var data=new TestData<>(env,Identifier.withDefaultNamespace("empty"),365,0,true);
        eventTest(event,data,"wire_heat",GridParityTests::wireHeat);
        eventTest(event,data,"active_cooling",GridParityTests::activeCooling);
        eventTest(event,data,"ground_return",GridParityTests::groundReturn);
        eventTest(event,data,"isolated_transformer",GridParityTests::transformer);
        eventTest(event,data,"analog_board",GridParityTests::analogBoard);
        eventTest(event,data,"recessed_surface_lead",GridParityTests::surfaceLead);
    }

    private static void eventTest(RegisterGameTestsEvent event,TestData<net.minecraft.core.Holder<TestEnvironmentDefinition<?>>> data,
                                  String name,Consumer<GameTestHelper> body) {
        var key=id("parity_"+name);
        event.registerTest(key,new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION,key),data) {
            @Override public void run(GameTestHelper helper) { body.accept(helper); }
        });
    }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath("silentwars",name); }

    private static GridNode node(GameTestHelper h,int x,int z,Industry.Device device) {
        var pos=h.absolutePos(new BlockPos(x,6,z));
        h.getLevel().setBlockAndUpdate(pos,Industry.block(device).defaultBlockState());
        return (GridNode)h.getLevel().getBlockEntity(pos);
    }

    private static void check(boolean ok,String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static Wire link(GameTestHelper h,GridNode a,int first,GridNode b,int second) {
        var world=h.getLevel();
        var wire=new Wire(world.getRandom().nextLong() & Long.MAX_VALUE,false,1,a.getBlockPos(),Optional.of(b.getBlockPos()),
                List.of(Terminals.point(a,first),Terminals.point(b,second)),WireProfile.DEFAULT,-1,false,false,Cable.COPPER);
        WireStore.get(world).change(world,List.of(),List.of(wire));
        return wire;
    }

    private static void wireHeat(GameTestHelper h) {
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var splice=node(h,3,0,JUNCTION);
        var a=link(h,source,0,splice,0);
        var b=link(h,source,1,splice,1);
        h.runAfterDelay(18,()->{
            var store=WireStore.get(h.getLevel());
            check(store.find(a.id())==null && store.find(b.id())==null && source.wires().isEmpty(),
                    "short overheats cables and removes both routes");
            h.succeed();
        });
    }

    private static void activeCooling(GameTestHelper h) {
        var cold=node(h,0,0,CRUSHER);
        var hot=node(h,0,3,CRUSHER);
        var world=h.getLevel();
        var fan=((BlockItem)Industry.item("grid_cooling_fan")).getBlock();
        var fanPos=cold.getBlockPos().east();
        world.setBlockAndUpdate(fanPos,fan.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.WEST));
        world.setBlockAndUpdate(fanPos.east(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        for (var machine:List.of(cold,hot)) {
            var registry=world.registryAccess();
            var output=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,registry);
            machine.saveWithoutMetadata(output);
            output.putDouble("temperature",162);
            output.putBoolean("heat_tripped",true);
            machine.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING,registry,output.buildResult()));
            check(machine.heatTripped(),"thermal protection survives serialization");
        }
        h.runAfterDelay(55,()->{
            check(!cold.heatTripped() && hot.heatTripped() && cold.temperature()<90 && hot.temperature()>135,
                    "powered fan clears protection before passive cooling");
            h.succeed();
        });
    }

    private static void groundReturn(GameTestHelper h) {
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var sink=node(h,3,0,CRUSHER);
        var first=node(h,0,2,GROUND_ROD);
        var second=node(h,3,2,GROUND_ROD);
        for(int x=0;x<=3;x++) for(int z=1;z<=3;z++) {
            var soil=h.absolutePos(new BlockPos(x,5,z));
            h.getLevel().setBlockAndUpdate(soil,Blocks.STONE.defaultBlockState());
        }
        link(h,source,0,sink,0);
        link(h,source,1,first,0);
        link(h,sink,1,second,0);
        h.runAfterDelay(24,()->{
            check(sink.energy().amount()>.01,"separate rods complete a circuit through a shared ground");
            h.getLevel().removeBlock(second.getBlockPos().below(),false);
        });
        h.runAfterDelay(52,()->sink.energy().set(0));
        h.runAfterDelay(74,()->{
            check(sink.energy().amount()==0,"unsupported grounding rod opens the return");
            h.succeed();
        });
    }

    private static void transformer(GameTestHelper h) {
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var transformer=node(h,2,0,GRID_TRANSFORMER);
        var scope=node(h,3,2,GRAPH_PLOTTER);
        link(h,source,0,transformer,0);
        link(h,source,1,transformer,1);
        link(h,transformer,2,scope,0);
        link(h,transformer,3,scope,1);
        h.runAfterDelay(103,()->{
            var graph=scope.graphSnapshot();
            check(Math.abs(graph[graph.length-1])<180,"transformer rejects sustained DC");
            source.cycleWaveform();
        });
        h.runAfterDelay(335,()->{
            var stats=java.util.Arrays.stream(scope.graphSnapshot()).summaryStatistics();
            check(stats.getMax()>900 && stats.getMax()<1500 && stats.getMin()<-900 && stats.getMin()>-1500,
                    "isolated winding steps the waveform down: "+stats);
            var a=transformer.network.terminal(0);
            var b=transformer.network.terminal(2);
            check(a!=null && b!=null && a.reference()!=b.reference(),"windings have independent common-mode references");
            var owner=h.makeMockServerPlayerInLevel();
            owner.setPos(Vec3.atCenterOf(transformer.getBlockPos().above()));
            var menu=GridMenu.create(1,owner.getInventory(),transformer);
            owner.containerMenu=menu;
            check(menu.clickMenuButton(owner,3) && menu.turnsRatio()==2 && transformer.secondaryRatio()==1,
                    "validated menu action changes the turns ratio");
            h.succeed();
        });
    }

    private static void analogBoard(GameTestHelper h) {
        var source=node(h,0,0,CREATIVE_VOLTAGE_SOURCE);
        var socket=node(h,3,0,ANALOG_BOARD_SOCKET);
        var board=new ItemStack(Industry.item("analog_board"));
        var layout="IRCLO"+".".repeat(BoardDesign.SIZE-5);
        board.set(ModComponents.BOARD_LAYOUT.get(),layout);
        check(BoardDesign.check(layout,true).valid() && !BoardDesign.check(layout).valid(),"analog editor validates RLC path independently");
        check(socket.canPlaceItem(0,board),"socket accepts a valid analog board");
        socket.setItem(0,board);
        link(h,source,0,socket,0);
        link(h,source,1,socket,1);
        double[] first={0};
        h.runAfterDelay(20,()->{
            first[0]=socket.inductorCurrent();
            check(first[0]>.1 && socket.capacitorVoltage()>30,"current flows while the capacitor charges");
            var reg=h.getLevel().registryAccess();
            var tag=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,reg);
            socket.saveWithoutMetadata(tag);
            var copy=new GridNode(socket.getBlockPos(),socket.getBlockState());
            copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING,reg,tag.buildResult()));
            check(copy.capacitorVoltage()==socket.capacitorVoltage() && copy.inductorCurrent()==first[0],
                    "analog state persists with the socket");
        });
        h.runAfterDelay(150,()->{
            check(socket.capacitorVoltage()>180 && socket.inductorCurrent()<first[0]*.2,"DC current falls after charging");
            socket.removeItem(0,1);
            check(socket.capacitorVoltage()==0 && socket.inductorCurrent()==0,"removing the board clears stored circuit state");
            h.succeed();
        });
    }

    private static void surfaceLead(GameTestHelper h) {
        var socket=node(h,0,0,ANALOG_BOARD_SOCKET);
        var target=node(h,3,0,CREATIVE_VOLTAGE_SOURCE);
        for (int x=-1;x<=4;x++) for (int z=-2;z<=0;z++)
            h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,5,z)),Blocks.STONE.defaultBlockState());
        var player=h.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(socket.getBlockPos().above()));
        var tool=new ItemStack(Industry.item("surface_tool"));
        socket.use(player,tool,Terminals.point(socket,0));
        target.use(player,tool,Terminals.point(target,0));
        check(socket.wires().size()==1,"surface tool can connect the recessed socket");
        var path=socket.wires().getFirst().points();
        check(path.get(1).z<path.getFirst().z,"first cable segment leaves the housing perpendicular to the panel: "+path);
        h.succeed();
    }
}

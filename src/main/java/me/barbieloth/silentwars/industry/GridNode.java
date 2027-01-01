package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;

import java.util.Arrays;
import java.util.List;

import static me.barbieloth.silentwars.industry.Industry.Device;
import static me.barbieloth.silentwars.industry.Industry.item;

public final class GridNode extends BlockEntity implements WorldlyContainer {
    private static final int[] INPUT = {0}, OUTPUT = {1}, NONE = {};
    private final SimpleContainer slots = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            GridNode.this.setChanged();
        }
    };
    private final JouleBuffer energy;
    private final Device device;
    Vec3 pin;
    Wire pending;
    private boolean legacyRoutes;

    static GridNode junction(Vec3 point, Wire pending) {
        var node = new GridNode(BlockPos.containing(point), Industry.block(Device.SPLICE).defaultBlockState());
        node.pin = point;
        node.pending = pending;
        return node;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            var store=WireStore.get(world);
            store.restore(world,this,legacyRoutes);
            if (device==Device.GROUND_ROD) store.electrodes.add(getBlockPos());
            legacyRoutes = false;
        }
    }

    final GridLinks links = new GridLinks(this);
    final GridNetwork network = new GridNetwork();
    public static final int GRAPH_SAMPLES = 32;
    public static final int GRAPH_SCALE = 2400;
    private static final Codec<List<Integer>> GRAPH_CODEC = Codec.intRange(-GRAPH_SCALE,GRAPH_SCALE).listOf(GRAPH_SAMPLES,GRAPH_SAMPLES);
    private final int[] graph;
    private int waveform;
    private double temperature=GridThermals.AMBIENT;
    private boolean heatTripped;
    private double electricalHeat;
    private long groundScanned=Long.MIN_VALUE;
    private double groundResistance=Double.POSITIVE_INFINITY;
    private double transformerBias;
    private int turnsRatio=1;
    private long lastTransformerPass=Long.MIN_VALUE;
    private double capacitorVoltage, inductorCurrent;
    private int progress;
    private int burn;
    int voltage=240;
    boolean tripped;
    public int voltage() { return voltage; }
    public boolean tripped() { return tripped; }
    void trip() {
        tripped=true;
        sync();
    }

    private boolean enabled = true;

    public GridNode(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GRID.get(), pos, state);
        device = ((GridBlock) state.getBlock()).device;
        graph = device == Device.GRAPH_PLOTTER ? new int[GRAPH_SAMPLES] : null;
        int capacity = device.conductor() ? 0 : switch (device) {
            case BATTERY_BANK -> 100_000;
            case GRID_PORT -> 16_000;
            case THERMAL_GENERATOR -> 12_000;
            case INDUSTRIAL_LAMP -> 100;
            case GRAPH_PLOTTER, CREATIVE_VOLTAGE_SOURCE -> 0;
            default -> 4000;
        };
        energy = new JouleBuffer(capacity,this::setChanged);
    }

    public int[] graphSnapshot() {
        return graph == null ? new int[0] : graph.clone();
    }

    private void sampleVoltage(long now) {
        int sample = Math.clamp(network.voltageTenths(now),-GRAPH_SCALE,GRAPH_SCALE);
        if (Arrays.stream(graph).allMatch(value -> value == sample)) return;
        System.arraycopy(graph,1,graph,0,graph.length-1);
        graph[graph.length-1]=sample;
        sync();
    }

    public Device device() { return device; }
    public JouleBuffer energy() { return energy; }
    public List<Wire> wires() { return List.copyOf(links.wires); }

    public boolean connected() {
        if (!device.switched()) return true;
        if (!enabled || tripped) return false;
        int signal=level.getBestNeighborSignal(getBlockPos());
        if (device.programmable()) {
            if (getItem(0).is(item("logic_board")))
                return BoardDesign.check(BoardDesign.read(getItem(0))).run(signal)>0;
            return device==Device.CONTACTOR ? signal>0 : signal==0;
        }
        return signal==0;
    }

    double groundResistance(long ticks) {
        if (groundScanned==Long.MIN_VALUE || ticks-groundScanned>=20) {
            groundScanned=ticks;
            groundResistance=GroundElectrode.resistance(level,getBlockPos());
        }
        return groundResistance;
    }

    double capacitorVoltage() { return capacitorVoltage; }
    double inductorCurrent() { return inductorCurrent; }
    void sampleBoard(double capacitor,double current) {
        capacitorVoltage=Math.clamp(capacitor,-100_000,100_000);
        inductorCurrent=Math.clamp(current,-100_000,100_000);
        setChanged();
    }

    private void resetAnalogBoard() {
        capacitorVoltage=inductorCurrent=0;
    }

    int turnsRatio() { return turnsRatio; }
    double secondaryRatio() { return Math.scalb(1,turnsRatio-2); }

    void cycleTurnsRatio() {
        turnsRatio=(turnsRatio+1)%5;
        sync();
    }

    double transformerBias() { return transformerBias; }
    void samplePrimary(double volts,long time) {
        long elapsed=lastTransformerPass==Long.MIN_VALUE ? 1 : Math.max(1,time-lastTransformerPass);
        transformerBias+=(volts-transformerBias)*(1-Math.exp(-elapsed/8.));
        lastTransformerPass=time;
        setChanged();
    }

    double temperature() { return temperature; }
    boolean heatTripped() { return heatTripped; }
    void electricalHeat(double watts) { electricalHeat+=Math.max(0,watts); }

    boolean running() { return getBlockState().getValue(GridBlock.LIT); }
    boolean enabled() { return enabled; }
    int workPercent() { return device.fueledGenerator() ? burn*100/80 : progress*5; }

    int generatorStructure() {
        return level==null ? 0 : ThermalGenerator.structure(level,getBlockPos(),getBlockState().getValue(StationFrame.FRONT));
    }

    void cycleVoltage() {
        voltage=voltage==240 ? 120 : voltage==120 ? 48 : 240;
        sync();
    }

    int waveform() { return waveform; }

    void cycleWaveform() {
        waveform=(waveform+1)%4;
        sync();
    }

    double sourceEmf(long ticks) {
        if (waveform==0) return voltage;
        // Periods are integer game ticks so the phase remains stable after reloading a world.
        int period=switch (waveform) {
            case 1 -> 80;
            case 2 -> 40;
            default -> 20;
        };
        return voltage*Math.sin(2*Math.PI*Math.floorMod(ticks,period)/period);
    }

    void toggle() {
        if (tripped) tripped=false;
        else enabled=!enabled;
        sync();
    }

    boolean outputBlocked() {
        if (!device.machine() || getItem(0).isEmpty() || getItem(1).isEmpty()) return false;
        var out=getItem(1);
        var input=getItem(0).getItem();
        return !out.is(Industry.process(device,input)) || out.getCount()+Industry.productionCount(device,input)>out.getMaxStackSize();
    }

    public void tick() {
        if (!(level instanceof ServerLevel world)) {
            return;
        }
        long now = world.getGameTime();
        if (!links.wires.isEmpty() && (now + getBlockPos().asLong()) % 40 == 0) {
            links.validate(world);
        }
        if (device == Device.SPLICE) {
            if (links.wires.isEmpty()) world.removeBlock(getBlockPos(), false);
            return;
        }
        // Sample one tick after the network pass so block-entity tick order cannot skew the trace.
        if (graph!=null && now % GridNetwork.INTERVAL == 1) sampleVoltage(now);
        if (now % GridNetwork.INTERVAL != 0 || device.conductor() && !device.switched() && !device.instrument()) {
            return;
        }
        boolean canSupply=!heatTripped && (device!=Device.THERMAL_GENERATOR || generatorStructure()==ThermalGenerator.COMPLETE);
        boolean active = switch (device) {
            case GENERATOR -> canSupply && generate(100);
            case THERMAL_GENERATOR -> canSupply && generate(ThermalGenerator.ENERGY_PER_PASS);
            case SOLAR_PANEL -> canSupply && world.dimensionType().hasSkyLight() && world.isBrightOutside()
                    && world.canSeeSky(getBlockPos().above()) && fill(world.isRaining() ? 10 : 40);
            case INDUSTRIAL_LAMP -> !heatTripped && spend(5);
            case DISCONNECT, TRIPLE_SWITCH, CONTACTOR, SIGNAL_RELAY, CIRCUIT_BREAKER -> connected();
            case VOLTMETER, AMMETER, WATTMETER, GRAPH_PLOTTER -> network.active(now);
            case CREATIVE_VOLTAGE_SOURCE -> enabled;
            case BATTERY_BANK, GRID_PORT -> energy.amount() > 0;
            default -> !heatTripped && process();
        };
        if ((device.source() || device==Device.ANALOG_BOARD_SOCKET) && !links.wires.isEmpty()) {
            if (GridNetwork.closedMode(world)) {
                ClosedGridNetwork.dispatch(world,this);
            } else if (device.source() && canSupply && (device==Device.CREATIVE_VOLTAGE_SOURCE ? enabled : energy.amount()>0)) {
                GridNetwork.dispatch(world,this);
            }
        }
        if (device.machine() || device.fueledGenerator() || device==Device.INDUSTRIAL_LAMP) {
            updateTemperature(world,active ? device.processingEnergy()*.4 : 0);
            active &= !heatTripped;
        }
        var state = getBlockState();
        if (state.getValue(GridBlock.LIT) != active) {
            world.setBlock(getBlockPos(), state.setValue(GridBlock.LIT, active), Block.UPDATE_ALL);
        }
    }

    private void updateTemperature(ServerLevel world,double workHeat) {
        double next=GridThermals.machine(world,getBlockPos(),temperature,electricalHeat+workHeat);
        electricalHeat=0;
        boolean tripped=heatTripped ? next>GridThermals.RESET : next>=GridThermals.TRIP;
        if (next!=temperature || tripped!=heatTripped) {
            temperature=next;
            heatTripped=tripped;
            setChanged();
        }
    }

    private boolean generate(int rate) {
        if (energy.amount() + rate > energy.getCapacityAsInt()) {
            return false;
        }
        if (burn == 0) {
            if (!canPlaceItem(0, getItem(0))) {
                return false;
            }
            removeItem(0, 1);
            burn = 80;
        }
        burn--;
        return fill(rate);
    }

    private boolean fill(int amount) {
        if (energy.amount() >= energy.getCapacityAsInt()) {
            return false;
        }
        energy.set(Math.min(energy.amount() + amount, energy.getCapacityAsInt()));
        return true;
    }

    private boolean spend(int cost) {
        if (energy.amount() < cost) {
            return false;
        }
        energy.set(energy.amount() - cost);
        return true;
    }

    private boolean process() {
        if (getItem(0).isEmpty()) {
            return false;
        }
        var product = Industry.process(device, getItem(0).getItem());
        var out = getItem(1);
        int count = Industry.productionCount(device,getItem(0).getItem());
        if (product == Items.AIR || outputBlocked()) {
            return false;
        }
        if (!spend(device.processingEnergy())) {
            return false;
        }
        if (++progress >= 20) {
            progress = 0;
            removeItem(0, 1);
            setItem(1, new ItemStack(product, out.getCount() + count));
        }
        return true;
    }

    public void use(ServerPlayer owner, ItemStack stack, Vec3 hit) {
        if (owner.level() != level || !owner.isAlive() || owner.isSpectator()
                || !getBlockPos().closerToCenterThan(owner.position(), 8)
                || !owner.level().mayInteract(owner, getBlockPos())) {
            return;
        }
        if (device.boardSocket() && stack.is(item(device.programmable()?"logic_board":"analog_board")) && owner.mayBuild()) {
            if (getItem(0).isEmpty() && accepts(device,stack)) {
                setItem(0,stack.split(1));
                sync();
            }
            return;
        }
        if (device.boardSocket() && stack.isEmpty() && owner.isShiftKeyDown() && owner.mayBuild()) {
            owner.getInventory().placeItemBackInInventory(removeItem(0,1),net.minecraft.util.Prediction.SERVER_ONLY);
            sync();
            return;
        }
        if (stack.is(item("meter"))) {
            if (!owner.isShiftKeyDown() && GridNetwork.closedMode(owner.level())
                    && ClosedGridNetwork.measure(owner,this,stack,hit)) return;
            if (owner.isShiftKeyDown() && device.source() && owner.mayBuild()
                    && (device!=Device.CREATIVE_VOLTAGE_SOURCE || owner.isCreative())) {
                cycleVoltage();
            }
            if (device.instrument() || device.conductor() || owner.isShiftKeyDown())
                owner.sendOverlayMessage(network.report(this,level.getGameTime()));
            else report(owner);
            return;
        }
        if (!owner.mayBuild()) {
            return;
        }
        if (stack.is(item("overhead_tool")) || stack.is(item("surface_tool"))) {
            links.connect(owner, stack, stack.is(item("overhead_tool")), hit);
            return;
        }
        if (stack.is(item("wire_cutters"))) {
            links.cut(owner, stack, hit);
            return;
        }
        if (stack.isEmpty() && !owner.isShiftKeyDown() && (device.machine() || device.source() || device.boardSocket() || graph!=null || device==Device.GRID_TRANSFORMER)) {
            GridMenu.open(owner,this);
            return;
        }
        if (stack.isEmpty() && device.switched()) {
            toggle();
            return;
        }
        if (stack.isEmpty()) {
            int slot = getItem(1).isEmpty() ? 0 : 1;
            var taken = removeItem(slot, 64);
            if (!taken.isEmpty()) {
                owner.getInventory().placeItemBackInInventory(taken, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        } else if (canPlaceItem(0, stack)) {
            var in = getItem(0);
            if (in.isEmpty() || ItemStack.isSameItemSameComponents(stack, in)) {
                int n = Math.min(stack.getCount(), stack.getMaxStackSize() - in.getCount());
                if (n > 0) {
                    setItem(0, stack.copyWithCount(in.getCount() + n));
                    stack.consume(n, owner);
                }
            }
        }
    }

    private void report(ServerPlayer owner) {
        owner.sendOverlayMessage(Component.translatable("grid.silentwars.status", energy.getAmountAsInt(),
                energy.getCapacityAsInt(), links.wires.size(), getItem(0).getCount(), getItem(1).getCount(),
                workPercent(),
                network.report(this,level.getGameTime())));
    }

    void sync() {
        setChanged();
        if (level instanceof ServerLevel server) {
            server.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("indexed_wires", !legacyRoutes);
        output.store("wire_routes", Wire.CODEC.listOf(0, 8), links.wires);
        output.store("input", ItemStack.OPTIONAL_CODEC, getItem(0));
        output.store("output", ItemStack.OPTIONAL_CODEC, getItem(1));
        output.putInt("progress", progress);
        output.putInt("burn", burn);
        output.putBoolean("enabled", enabled);
        output.putInt("energy",energy.getAmountAsInt());
        output.putDouble("joules",energy.amount());
        output.putInt("voltage",voltage);
        output.putBoolean("tripped",tripped);
        if (device==Device.GRID_TRANSFORMER) {
            output.putDouble("magnetic_bias",transformerBias);
            output.putInt("turns_ratio",turnsRatio);
        }
        if (device==Device.ANALOG_BOARD_SOCKET) {
            output.putDouble("capacitor_voltage",capacitorVoltage);
            output.putDouble("inductor_current",inductorCurrent);
        }
        if (temperature>GridThermals.AMBIENT) output.putDouble("temperature",temperature);
        if (heatTripped) output.putBoolean("heat_tripped",true);
        if (device==Device.CREATIVE_VOLTAGE_SOURCE) output.putInt("waveform",waveform);
        if (graph!=null) output.store("voltage_history",GRAPH_CODEC,Arrays.stream(graph).boxed().toList());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        legacyRoutes = !input.getBooleanOr("indexed_wires",false);
        links.wires.clear();
        var routes = input.read("wire_routes", Wire.CODEC.listOf(0, 8)).orElseGet(() ->
                input.read("links", Wire.Legacy.CODEC.listOf(0, 8)).orElse(List.of()).stream()
                        .map(old -> old.upgrade(getBlockPos(), getBlockState())).filter(Wire::valid).toList());
        for (Wire wire : routes) {
            if (wire.start().equals(getBlockPos()) || wire.end().filter(getBlockPos()::equals).isPresent()) {
                links.wires.add(wire);
            }
        }
        slots.setItem(0, input.read("input", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        slots.setItem(1, input.read("output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        progress = Math.clamp(input.getIntOr("progress", 0), 0, 19);
        burn = Math.clamp(input.getIntOr("burn", 0), 0, 80);
        enabled = input.getBooleanOr("enabled", true);
        energy.set(input.getDoubleOr("joules",input.getIntOr("energy",0)));
        voltage=switch(input.getIntOr("voltage",240)) { case 48 -> 48; case 120 -> 120; default -> 240; };
        tripped=input.getBooleanOr("tripped",false);
        capacitorVoltage=readElectricState(input,"capacitor_voltage");
        inductorCurrent=readElectricState(input,"inductor_current");
        turnsRatio=Math.clamp(input.getIntOr("turns_ratio",1),0,4);
        double bias=input.getDoubleOr("magnetic_bias",0);
        transformerBias=Double.isFinite(bias)?Math.clamp(bias,-100_000,100_000):0;
        double degrees=input.getDoubleOr("temperature",GridThermals.AMBIENT);
        temperature=Double.isFinite(degrees)?Math.clamp(degrees,GridThermals.AMBIENT,1000):GridThermals.AMBIENT;
        heatTripped=input.getBooleanOr("heat_tripped",false) && temperature>GridThermals.RESET;
        waveform=Math.clamp(input.getIntOr("waveform",0),0,3);
        if (graph!=null) {
            Arrays.fill(graph,0);
            input.read("voltage_history",GRAPH_CODEC).ifPresent(samples -> {
                for (int i=0;i<graph.length;i++) graph[i]=samples.get(i);
            });
        }
    }

    private static double readElectricState(ValueInput input,String key) {
        double value=input.getDoubleOr(key,0);
        return Double.isFinite(value)?Math.clamp(value,-100_000,100_000):0;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel world) {
            if (device==Device.GROUND_ROD) WireStore.get(world).electrodes.remove(pos);
            for (Wire wire : wires()) {
                links.remove(world, wire, true);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override public int[] getSlotsForFace(Direction dir) {
        if (dir == Direction.DOWN) {
            return device.machine() ? OUTPUT : NONE;
        }
        return device.machine() || device.fueledGenerator() ? INPUT : NONE;
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot != 0 || stack.isEmpty()) {
            return false;
        }
        return accepts(device,stack);
    }

    static boolean accepts(Device device,ItemStack stack) {
        if (device.boardSocket()) {
            boolean analog=device==Device.ANALOG_BOARD_SOCKET;
            return stack.is(item(analog?"analog_board":"logic_board")) && BoardDesign.check(BoardDesign.read(stack),analog).valid();
        }
        if (device.fueledGenerator()) {
            return stack.is(Items.COAL) || stack.is(Items.CHARCOAL);
        }
        return device.machine() && Industry.process(device, stack.getItem()) != Items.AIR;
    }

    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction dir) {
        return canPlaceItem(slot, stack);
    }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction dir) {
        return slot == 1 && dir == Direction.DOWN;
    }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }
    @Override public int getContainerSize() { return 2; }
    @Override public boolean isEmpty() { return slots.isEmpty(); }
    @Override public ItemStack getItem(int slot) { return slots.getItem(slot); }
    @Override public ItemStack removeItem(int slot, int count) {
        var removed = slots.removeItem(slot, count);
        if (slot == 0 && getItem(0).isEmpty()) {
            progress = 0;
            if (device==Device.ANALOG_BOARD_SOCKET) resetAnalogBoard();
        }
        return removed;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        if (slot == 0) {
            progress = 0;
            if (device==Device.ANALOG_BOARD_SOCKET) resetAnalogBoard();
        }
        return slots.removeItemNoUpdate(slot);
    }
    @Override public void setItem(int slot, ItemStack stack) {
        if (slot == 0 && !ItemStack.isSameItemSameComponents(stack, getItem(0))) {
            progress = 0;
            if (device==Device.ANALOG_BOARD_SOCKET) resetAnalogBoard();
        }
        slots.setItem(slot, stack);
    }
    @Override public void clearContent() {
        slots.clearContent();
        if (device==Device.ANALOG_BOARD_SOCKET) resetAnalogBoard();
        progress = 0;
    }
}

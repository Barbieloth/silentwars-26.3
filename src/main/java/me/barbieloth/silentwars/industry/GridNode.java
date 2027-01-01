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
            WireStore.get(world).restore(world,this,legacyRoutes);
            legacyRoutes = false;
        }
    }

    final GridLinks links = new GridLinks(this);
    final GridNetwork network = new GridNetwork();
    public static final int GRAPH_SAMPLES = 32;
    public static final int GRAPH_SCALE = 2400;
    private static final Codec<List<Integer>> GRAPH_CODEC = Codec.intRange(0,GRAPH_SCALE).listOf(GRAPH_SAMPLES,GRAPH_SAMPLES);
    private final int[] graph;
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
        int sample = Math.clamp(network.voltageTenths(now),0,GRAPH_SCALE);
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

    boolean running() { return getBlockState().getValue(GridBlock.LIT); }
    boolean enabled() { return enabled; }
    int workPercent() { return device==Device.GENERATOR ? burn*100/80 : progress*5; }

    void cycleVoltage() {
        voltage=voltage==240 ? 120 : voltage==120 ? 48 : 240;
        sync();
    }

    void toggle() {
        if (tripped) tripped=false;
        else enabled=!enabled;
        sync();
    }

    private int yieldCount() {
        return device==Device.CRUSHER ? 2 : device==Device.WAFER_CUTTER ? 4 : 1;
    }

    boolean outputBlocked() {
        if (!device.machine() || getItem(0).isEmpty() || getItem(1).isEmpty()) return false;
        var out=getItem(1);
        return !out.is(Industry.process(device,getItem(0).getItem())) || out.getCount()+yieldCount()>out.getMaxStackSize();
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
        boolean active = switch (device) {
            case GENERATOR -> generate();
            case SOLAR_PANEL -> world.dimensionType().hasSkyLight() && world.isBrightOutside()
                    && world.canSeeSky(getBlockPos().above()) && fill(world.isRaining() ? 10 : 40);
            case INDUSTRIAL_LAMP -> spend(5);
            case DISCONNECT, TRIPLE_SWITCH, CONTACTOR, SIGNAL_RELAY, CIRCUIT_BREAKER -> connected();
            case VOLTMETER, AMMETER, WATTMETER, GRAPH_PLOTTER -> network.active(now);
            case CREATIVE_VOLTAGE_SOURCE -> enabled;
            case BATTERY_BANK, GRID_PORT -> energy.amount() > 0;
            default -> process();
        };
        if (device.source() && (device==Device.CREATIVE_VOLTAGE_SOURCE ? enabled : energy.amount()>0) && !links.wires.isEmpty()) {
            GridNetwork.dispatch(world, this);
        }
        var state = getBlockState();
        if (state.getValue(GridBlock.LIT) != active) {
            world.setBlock(getBlockPos(), state.setValue(GridBlock.LIT, active), Block.UPDATE_ALL);
        }
    }

    private boolean generate() {
        if (energy.amount() + 100 > energy.getCapacityAsInt()) {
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
        return fill(100);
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
        int count = yieldCount();
        if (product == Items.AIR || outputBlocked()) {
            return false;
        }
        if (!spend(device == Device.CRUSHER ? 40 : 60)) {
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
        if (device.programmable() && stack.is(item("logic_board")) && owner.mayBuild()) {
            if (getItem(0).isEmpty() && BoardDesign.check(BoardDesign.read(stack)).valid()) {
                setItem(0,stack.split(1));
                sync();
            }
            return;
        }
        if (device.programmable() && stack.isEmpty() && owner.isShiftKeyDown() && owner.mayBuild()) {
            owner.getInventory().placeItemBackInInventory(removeItem(0,1),net.minecraft.util.Prediction.SERVER_ONLY);
            sync();
            return;
        }
        if (stack.is(item("meter"))) {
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
        if (stack.isEmpty() && !owner.isShiftKeyDown() && (device.machine() || device.source() || device.programmable() || graph!=null)) {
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
                device == Device.GENERATOR ? burn * 100 / 80 : progress * 5,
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
        if (graph!=null) {
            Arrays.fill(graph,0);
            input.read("voltage_history",GRAPH_CODEC).ifPresent(samples -> {
                for (int i=0;i<graph.length;i++) graph[i]=samples.get(i);
            });
        }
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
        return device.machine() || device == Device.GENERATOR ? INPUT : NONE;
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot != 0 || stack.isEmpty()) {
            return false;
        }
        return accepts(device,stack);
    }

    static boolean accepts(Device device,ItemStack stack) {
        if (device.programmable()) return stack.is(item("logic_board")) && BoardDesign.check(BoardDesign.read(stack)).valid();
        if (device == Device.GENERATOR) {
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
        }
        return removed;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        if (slot == 0) {
            progress = 0;
        }
        return slots.removeItemNoUpdate(slot);
    }
    @Override public void setItem(int slot, ItemStack stack) {
        if (slot == 0 && !ItemStack.isSameItemSameComponents(stack, getItem(0))) {
            progress = 0;
        }
        slots.setItem(slot, stack);
    }
    @Override public void clearContent() {
        slots.clearContent();
        progress = 0;
    }
}

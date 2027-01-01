package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import static me.barbieloth.silentwars.industry.Industry.Device;

public final class GridMenu extends AbstractContainerMenu {
    private final GridNode node;
    private final Player viewer;
    public final Device device;
    private final int machineSlots;
    private static final int GRAPH_OFFSET=12;
    private final SimpleContainerData data;

    public static GridMenu create(int id, Inventory inventory, GridNode node) {
        return new GridMenu(id,inventory,node.device(),node);
    }

    static void open(ServerPlayer player, GridNode node) {
        if (!canAccess(player,node)) return;
        player.openMenu(new SimpleMenuProvider(
                (id,inv,p) -> create(id,inv,node),
                Component.translatable(node.getBlockState().getBlock().getDescriptionId())),
                buffer -> buffer.writeVarInt(node.device().ordinal()));
    }

    private static boolean canAccess(Player p,GridNode node) {
        return p instanceof ServerPlayer owner && owner.isAlive() && !owner.isSpectator() && owner.mayBuild()
                && !node.isRemoved() && node.getLevel()==owner.level() && owner.level().hasChunkAt(node.getBlockPos())
                && owner.level().mayInteract(owner,node.getBlockPos()) && node.stillValid(p);
    }

    public GridMenu(int id,Inventory inv,RegistryFriendlyByteBuf buffer) {
        this(id,inv,Device.values()[buffer.readVarInt()],null);
    }

    private GridMenu(int id,Inventory inv,Device device,GridNode node) {
        super(ModMenus.GRID_MENU.get(),id);
        this.node=node;
        this.device=device;
        data=new SimpleContainerData(GRAPH_OFFSET+switch (device) {
            case GRAPH_PLOTTER -> GridNode.GRAPH_SAMPLES;
            case THERMAL_GENERATOR, GRID_TRANSFORMER -> 1;
            case CREATIVE_VOLTAGE_SOURCE -> 2;
            default -> 0;
        });
        viewer=inv.player;
        Container storage=node==null ? new SimpleContainer(2) : node;
        if (device.machine() || device.fueledGenerator() || device.boardSocket()) {
            addSlot(new Slot(storage,0,device.machine()?28:40,48) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return GridNode.accepts(device,stack);
                }
            });
        }
        if (device.machine()) {
            addSlot(new Slot(storage,1,84,48) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
        }
        machineSlots=slots.size();
        for (int row=0;row<3;row++) for (int col=0;col<9;col++)
            addSlot(new Slot(inv,9+row*9+col,23+col*18,126+row*18));
        for (int col=0;col<9;col++) addSlot(new Slot(inv,col,23+col*18,184));
        refresh();
        addDataSlots(data);
    }

    private void refresh() {
        if (node==null) return;
        // Keep each synchronized value inside a signed short even with the large bank.
        int amount=node.energy().getAmountAsInt();
        data.set(0,amount%1000);
        data.set(1,amount/1000);
        data.set(2,node.energy().getCapacityAsInt()/1000);
        data.set(3,node.workPercent());
        data.set(4,node.voltage());
        data.set(5,node.links.wires.size());
        data.set(6,node.running()?1:0);
        data.set(7,node.outputBlocked()?1:0);
        data.set(8,node.enabled()?1:0);
        data.set(9,device.programmable()?viewer.level().getBestNeighborSignal(node.getBlockPos()):0);
        int mask=device==Device.THERMAL_GENERATOR ? node.generatorStructure() : ThermalGenerator.COMPLETE;
        data.set(11,node.heatTripped()?1:0);
        data.set(10,mask==ThermalGenerator.COMPLETE ? node.network.power(viewer.level().getGameTime()) : 0);
        if (device==Device.THERMAL_GENERATOR) data.set(GRAPH_OFFSET,mask);
        if (device==Device.GRID_TRANSFORMER) data.set(GRAPH_OFFSET,node.turnsRatio());
        if (device==Device.CREATIVE_VOLTAGE_SOURCE) {
            data.set(GRAPH_OFFSET,node.waveform());
            data.set(GRAPH_OFFSET+1,viewer.level() instanceof net.minecraft.server.level.ServerLevel world
                    && GridNetwork.closedMode(world)?1:0);
        }
        if (device==Device.GRAPH_PLOTTER) {
            int[] samples=node.graphSnapshot();
            for (int i=0;i<samples.length;i++) data.set(GRAPH_OFFSET+i,samples[i]);
        }
    }

    public int energy() { return data.get(0)+data.get(1)*1000; }
    public int capacity() { return data.get(2)*1000; }
    public int progress() { return data.get(3); }
    public int voltage() { return data.get(4); }
    public int links() { return data.get(5); }
    public boolean running() { return data.get(6)!=0; }
    public boolean enabled() { return data.get(8)!=0; }
    public int signal() { return data.get(9); }
    public int turnsRatio() { return data.get(GRAPH_OFFSET); }
    public int waveform() { return data.get(GRAPH_OFFSET); }
    public boolean waveformAvailable() { return data.get(GRAPH_OFFSET+1)!=0; }
    public int generatorStructure() { return data.get(GRAPH_OFFSET); }
    public int graphSample(int index) { return data.get(GRAPH_OFFSET+index); }
    public boolean canConfigure() { return device!=Device.CREATIVE_VOLTAGE_SOURCE || viewer.isCreative(); }
    public int watts() { return data.get(10); }
    public String status() {
        if (data.get(11)!=0) return "heat_alarm";
        if (data.get(7)!=0) return "full_output";
        if (device.machine() && getSlot(0).hasItem() && energy()<device.processingEnergy() && !running())
            return "low_power";
        return running()?"run":"idle";
    }

    @Override public void broadcastChanges() {
        if (node!=null && stillValid(viewer)) refresh();
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return viewer==player && (node==null || canAccess(player,node));
    }

    @Override public boolean clickMenuButton(Player player,int action) {
        if (node==null || player.containerMenu!=this || !stillValid(player) || !getCarried().isEmpty() || !canConfigure()) return false;
        if (action==0 && device.source()) node.cycleVoltage();
        else if (action==1 && (device.programmable() || device==Device.CREATIVE_VOLTAGE_SOURCE)) node.toggle();
        else if (action==3 && device==Device.GRID_TRANSFORMER) node.cycleTurnsRatio();
        else if (action==2 && device==Device.CREATIVE_VOLTAGE_SOURCE
                && player.level() instanceof net.minecraft.server.level.ServerLevel world && GridNetwork.closedMode(world)) node.cycleWaveform();
        else return false;
        broadcastChanges();
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player,int index) {
        if (!stillValid(player) || index<0 || index>=slots.size()) return ItemStack.EMPTY;
        Slot slot=getSlot(index);
        var stack=slot.getItem();
        if (stack.isEmpty() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var before=stack.copy();
        boolean moved;
        if (index<machineSlots) moved=moveItemStackTo(stack,machineSlots,slots.size(),true);
        else if (machineSlots>0 && getSlot(0).mayPlace(stack)) moved=moveItemStackTo(stack,0,1,false);
        else if (index<machineSlots+27) moved=moveItemStackTo(stack,machineSlots+27,slots.size(),false);
        else moved=moveItemStackTo(stack,machineSlots,machineSlots+27,false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player,stack);
        return before;
    }
}

package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import static me.barbieloth.silentwars.industry.Industry.Device;

// A terminal is an electrical node. Branches join nodes through resistance or a source.
final class ClosedGridNetwork {
    private static final int MAX_BLOCKS=256, MAX_TERMINALS=512;
    private static final double DT=GridNetwork.INTERVAL/20.;
    private static final double SERIES_RESISTANCE=.005, PROBE_RESISTANCE=1_000_000;
    private static final double EPSILON=1e-7;

    private record Port(GridNode node,int pin) {}
    private record Transformer(GridNode node,int p,int q,int s,int t,double ratio,double resistance) {
        double primary(double[] v) { return v[p]-v[q]; }
        double secondary(double[] v) { return v[s]-v[t]; }
        double combination(double[] v) { return ratio*primary(v)-secondary(v); }

        void stamp(double[] vector,double value) {
            vector[p]+=ratio*value;
            vector[q]-=ratio*value;
            vector[s]-=value;
            vector[t]+=value;
        }
    }
    private enum Kind { CABLE, PASSIVE, LOAD, SOURCE, SWITCH, PROBE, WATTMETER_SHUNT, ANALOG }
    private record Branch(int a,int b,double resistance,double emf,Kind kind,GridNode node,Wire wire) {
        double current(double[] voltage) { return (voltage[a]-voltage[b]-emf)/resistance; }
    }

    record TerminalReading(long time,Object reference,double volts) {}

    static boolean measure(ServerPlayer player,GridNode target,ItemStack meter,Vec3 hit) {
        int pin=Terminals.aimed(target,hit);
        if (pin<0) return false;
        var world=player.level();
        var origin=meter.get(ModComponents.WIRE_START.get());
        if (origin==null || !origin.dimension().equals(world.dimension())) {
            GridTool.reset(meter);
            meter.set(ModComponents.WIRE_START.get(),GlobalPos.of(world.dimension(),target.getBlockPos()));
            meter.set(ModComponents.WIRE_PORT.get(),pin);
            player.sendOverlayMessage(Component.translatable("grid.silentwars.probe_first"));
            return true;
        }
        int firstPin=meter.getOrDefault(ModComponents.WIRE_PORT.get(),-1);
        GridTool.reset(meter);
        if (firstPin<0 || !origin.pos().closerToCenterThan(player.position(),16)
                || !world.hasChunkAt(origin.pos()) || !world.mayInteract(player,origin.pos())
                || !(world.getBlockEntity(origin.pos()) instanceof GridNode first)
                || firstPin>=Terminals.count(first.device())) {
            player.sendOverlayMessage(Component.translatable("grid.silentwars.probe_unavailable"));
            return true;
        }
        long time=world.getGameTime()/GridNetwork.INTERVAL;
        var a=first.network.terminal(separate(first.device())?firstPin:0);
        var b=target.network.terminal(separate(target.device())?pin:0);
        if (a==null || b==null || a.time!=b.time || a.time<time-1 || a.reference!=b.reference) {
            player.sendOverlayMessage(Component.translatable("grid.silentwars.probe_unavailable"));
        } else {
            player.sendOverlayMessage(Component.literal(GridNetwork.units(a.volts-b.volts)+" V"));
        }
        return true;
    }

    private final Map<Port,Integer> ports=new HashMap<>();
    private final List<Branch> branches=new ArrayList<>();
    private final List<Transformer> transformers=new ArrayList<>();
    private final Map<GridNode,Double> capacitorCompanions=new HashMap<>();
    private final LinkedHashSet<GridNode> nodes=new LinkedHashSet<>();

    static void dispatch(ServerLevel world,GridNode root) {
        long time=world.getGameTime()/GridNetwork.INTERVAL;
        if (root.network.closedVisited(time)) return;
        var circuit=new ClosedGridNetwork();
        circuit.collect(world,root,time);
        if (circuit.ports.size()>MAX_TERMINALS || circuit.branches.isEmpty()) return;

        // Resettable breakers and reverse-blocking non-storage supplies open before energy is committed.
        double[] voltage=circuit.solve();
        if (voltage==null) return;
        for (int attempt=0;attempt<circuit.nodes.size();attempt++) {
            double[] solved=voltage;
            boolean changed=circuit.branches.removeIf(branch -> {
                double current=branch.current(solved);
                if (branch.kind==Kind.SOURCE && branch.node.device()!=Device.CREATIVE_VOLTAGE_SOURCE
                        && !buffer(branch.node.device()) && current>EPSILON) return true;
                if (branch.kind==Kind.SWITCH && branch.node.device()==Device.CIRCUIT_BREAKER
                        && Math.abs(current)>8+EPSILON) {
                    branch.node.trip();
                    return true;
                }
                return false;
            });
            if (!changed) break;
            voltage=circuit.solve();
            if (voltage==null) return;
        }
        circuit.publish(world,time,voltage);
    }

    private void collect(ServerLevel world,GridNode root,long time) {
        var queue=new ArrayList<GridNode>();
        boolean earthScanned=false;
        var seen=new HashSet<Long>();
        nodes.add(root);
        queue.add(root);
        for (int i=0;i<queue.size();i++) {
            var node=queue.get(i);
            node.network.markClosed(time);
            addDevice(node,world.getGameTime());
            if (!earthScanned && node.device()==Device.GROUND_ROD && Double.isFinite(node.groundResistance(world.getGameTime()))) {
                earthScanned=true;
                var electrodes=WireStore.get(world).electrodes;
                var iterator=electrodes.iterator();
                while (iterator.hasNext()) {
                    var pos=iterator.next();
                    if (!world.hasChunkAt(pos)) {
                        iterator.remove();
                        continue;
                    }
                    if (!(world.getBlockEntity(pos) instanceof GridNode rod) || rod.device()!=Device.GROUND_ROD) {
                        iterator.remove();
                        continue;
                    }
                    if (!rod.links.wires.isEmpty() && Double.isFinite(rod.groundResistance(world.getGameTime()))
                            && nodes.add(rod)) queue.add(rod);
                    if (nodes.size()>MAX_BLOCKS) {
                        for (var queued:queue) queued.network.markClosed(time);
                        branches.clear();
                        return;
                    }
                }
            }
            for (var wire:node.links.wires) {
                if (wire.open() || !seen.add(wire.id())) continue;
                var peer=node.links.peer(world,wire);
                if (peer==null) continue;
                if (nodes.add(peer)) {
                    if (nodes.size()>MAX_BLOCKS) {
                        // Do not energize a partially discovered circuit.
                        for (var queued:queue) queued.network.markClosed(time);
                        peer.network.markClosed(time);
                        branches.clear();
                        return;
                    }
                    queue.add(peer);
                }
                int a=port(node,wire), b=port(peer,wire);
                if (a>=0 && b>=0) branches.add(new Branch(a,b,Math.max(1e-6,wire.resistance()),0,Kind.CABLE,null,wire));
                if (ports.size()>MAX_TERMINALS) {
                    for (var queued:queue) queued.network.markClosed(time);
                    return;
                }
            }
        }
    }

    private int index(GridNode node,int pin) {
        return ports.computeIfAbsent(new Port(node,pin),key -> ports.size());
    }

    private int port(GridNode node,Wire wire) {
        if (!separate(node.device())) return index(node,0);
        int pin=Terminals.aimed(node,Terminals.contact(node,wire));
        return pin<0 ? -1 : index(node,pin);
    }

    private static boolean separate(Device device) {
        return device.isolatedPairs() || device.machine() || device.source() || device.instrument()
                || device.switched() || device==Device.GRAPH_PLOTTER || device==Device.INDUSTRIAL_LAMP
                || device==Device.GROUND_ROD || device==Device.GRID_TRANSFORMER || device==Device.ANALOG_BOARD_SOCKET;
    }

    private static boolean buffer(Device device) { return device==Device.GRID_PORT || device==Device.BATTERY_BANK; }

    private void addDevice(GridNode node,long ticks) {
        var device=node.device();
        if (!separate(device)) return;
        if (device==Device.GROUND_ROD) {
            double resistance=node.groundResistance(ticks);
            if (Double.isFinite(resistance))
                branches.add(new Branch(index(node,0),index(null,0),resistance,0,Kind.PASSIVE,node,null));
        } else if (device==Device.GRID_TRANSFORMER) {
            transformers.add(new Transformer(node,index(node,0),index(node,1),index(node,2),index(node,3),node.secondaryRatio(),.08));
        } else if (device==Device.ANALOG_BOARD_SOCKET) {
            addAnalogBoard(node);
        } else if (device.isolatedPairs()) {
            if (node.connected()) {
                for (int pin=0;pin<Terminals.count(device);pin+=2)
                    add(node,pin,pin+1,SERIES_RESISTANCE,0,Kind.SWITCH);
            }
        } else if (device.switched()) {
            if (node.connected()) add(node,0,1,SERIES_RESISTANCE,0,Kind.SWITCH);
        } else if (device.source()) {
            addSource(node,ticks);
        } else if (device==Device.VOLTMETER) {
            add(node,0,1,1e9,0,Kind.PROBE);
        } else if (device==Device.GRAPH_PLOTTER) {
            add(node,0,1,20_000,0,Kind.PROBE);
        } else if (device==Device.WATTMETER) {
            add(node,0,1,SERIES_RESISTANCE,0,Kind.PASSIVE);
            add(node,0,2,PROBE_RESISTANCE,0,Kind.WATTMETER_SHUNT);
        } else if (device.instrument()) {
            add(node,0,1,SERIES_RESISTANCE,0,Kind.PASSIVE);
        } else {
            double room=node.energy().getCapacityAsInt()-node.energy().amount();
            double demand=node.heatTripped()?0:Math.min(room,device.machine()?device.processingEnergy():5);
            if (demand>EPSILON) add(node,0,1,240.*240*DT/demand,0,Kind.LOAD);
            else add(node,0,1,PROBE_RESISTANCE,0,Kind.PROBE);
        }
    }

    private void addAnalogBoard(GridNode node) {
        var board=node.getItem(0);
        if (!board.is(Industry.item("analog_board"))) return;
        var circuit=BoardDesign.check(BoardDesign.read(board),true);
        if (!circuit.valid()) return;
        double resistance=.02, capacitor=0, inductor=0;
        for (int i=0;i<circuit.program().length();i++) {
            switch (circuit.program().charAt(i)) {
                case 'R' -> resistance+=220;
                case 'C' -> capacitor+=DT/.01;
                case 'L' -> inductor+=2/DT;
                default -> {}
            }
        }
        // Backward Euler companions use the previous capacitor voltage and inductor current.
        capacitorCompanions.put(node,capacitor);
        add(node,0,1,resistance+capacitor+inductor,
                node.capacitorVoltage()-inductor*node.inductorCurrent(),Kind.ANALOG);
    }

    private void addSource(GridNode node,long ticks) {
        var device=node.device();
        if (node.heatTripped()) return;
        if (device==Device.CREATIVE_VOLTAGE_SOURCE) {
            if (node.enabled()) add(node,0,1,1e-4,node.sourceEmf(ticks),Kind.SOURCE);
            return;
        }
        if (device==Device.THERMAL_GENERATOR && node.generatorStructure()!=ThermalGenerator.COMPLETE) return;
        double charge=node.energy().amount();
        int capacity=node.energy().getCapacityAsInt();
        double emf=buffer(device)?node.voltage()*charge/capacity:node.voltage();
        double budget=Math.min(device==Device.THERMAL_GENERATOR?ThermalGenerator.ENERGY_PER_PASS:320,charge);
        if (budget>EPSILON) {
            // V²/(4R) bounds the power a finite source can deliver in one pass.
            double resistance=Math.max(1e-4,emf*emf*DT/(4*budget));
            if (buffer(device)) {
                double room=capacity-charge;
                resistance=Math.max(resistance,Math.pow(node.voltage()-emf,2)*DT/Math.max(EPSILON,room));
            }
            add(node,0,1,resistance,emf,Kind.SOURCE);
        } else if (buffer(device) && capacity>0) {
            add(node,0,1,240.*240*DT/320,0,Kind.SOURCE);
        }
    }

    private void add(GridNode node,int a,int b,double resistance,double emf,Kind kind) {
        branches.add(new Branch(index(node,a),index(node,b),resistance,emf,kind,node,null));
    }

    private int[] components() {
        int[] root=new int[ports.size()];
        for (int i=0;i<root.length;i++) root[i]=i;
        for (var b:branches) root[component(root,b.a)]=component(root,b.b);
        for (var transformer:transformers) {
            root[component(root,transformer.p)]=component(root,transformer.q);
            root[component(root,transformer.s)]=component(root,transformer.t);
        }
        return root;
    }

    private double[] solve() {
        int size=ports.size();
        int[] root=components();
        boolean[] reference=new boolean[size];
        for (int i=0;i<size;i++) reference[component(root,i)]=true;

        double[] diag=new double[size], residual=new double[size], voltage=new double[size];
        for (var b:branches) {
            double g=1/b.resistance;
            diag[b.a]+=g;
            diag[b.b]+=g;
            residual[b.a]+=g*b.emf;
            residual[b.b]-=g*b.emf;
        }
        for (var t:transformers) {
            double conductance=1/t.resistance;
            diag[t.p]+=t.ratio*t.ratio*conductance;
            diag[t.q]+=t.ratio*t.ratio*conductance;
            diag[t.s]+=conductance;
            diag[t.t]+=conductance;
            // The coupling is isolated. Its slow magnetic bias rejects a sustained DC component.
            t.stamp(residual,t.ratio*t.node.transformerBias()*conductance);
        }
        double[] direction=new double[size], product=new double[size];
        double weighted=0;
        for (int i=0;i<size;i++) {
            if (reference[i]) residual[i]=0;
            else {
                direction[i]=residual[i]/diag[i];
                weighted+=residual[i]*direction[i];
            }
        }
        double tolerance=Math.max(1e-28,weighted*1e-25);
        for (int step=0;weighted>tolerance && step<4*size;step++) {
            Arrays.fill(product,0);
            for (var b:branches) {
                double current=(direction[b.a]-direction[b.b])/b.resistance;
                product[b.a]+=current;
                product[b.b]-=current;
            }
            for (var t:transformers) t.stamp(product,t.combination(direction)/t.resistance);
            double dot=0;
            for (int i=0;i<size;i++) if (!reference[i]) dot+=direction[i]*product[i];
            if (!(dot>0)) return null;
            double scale=weighted/dot, next=0;
            for (int i=0;i<size;i++) if (!reference[i]) {
                voltage[i]+=scale*direction[i];
                residual[i]-=scale*product[i];
                next+=residual[i]*residual[i]/diag[i];
            }
            for (int i=0;i<size;i++) if (!reference[i])
                direction[i]=residual[i]/diag[i]+next/weighted*direction[i];
            weighted=next;
        }
        return weighted<=tolerance ? voltage : null;
    }

    private static int component(int[] parents,int i) {
        while (parents[i]!=i) {
            parents[i]=parents[parents[i]];
            i=parents[i];
        }
        return i;
    }

    private void publish(ServerLevel world,long time,double[] voltage) {
        var store=WireStore.get(world);
        var readings=store.readings;
        var burned=new ArrayList<Wire>();
        int[] roots=components();
        Object[] references=new Object[roots.length];
        for (var entry:ports.entrySet()) {
            var port=entry.getKey();
            int index=entry.getValue(), root=component(roots,index);
            if (references[root]==null) references[root]=new Object();
            if (port.node==null) continue;
            port.node.network.recordTerminal(port.pin,new TerminalReading(time,references[root],voltage[index]));
        }
        for (var branch:branches) {
            double volts=voltage[branch.a]-voltage[branch.b];
            double amps=branch.current(voltage);
            if (Math.abs(amps)<EPSILON) amps=0;
            if (branch.kind==Kind.CABLE) {
                readings.put(branch.wire.id(),new GridNetwork.Reading(time,Math.abs(volts),Math.abs(amps),
                        amps*amps*branch.resistance,Math.abs(amps)>branch.wire.cable().amps));
                if (store.heatCable(branch.wire,world.getGameTime(),amps*amps*branch.resistance)) burned.add(branch.wire);
                continue;
            }
            var node=branch.node;
            if (branch.kind==Kind.WATTMETER_SHUNT) continue;
            double watts=volts*amps;
            if (branch.kind==Kind.ANALOG)
                node.sampleBoard(node.capacitorVoltage()+amps*capacitorCompanions.get(node),amps);
            if (node.device()==Device.WATTMETER) {
                double measured=voltage[branch.a]-voltage[ports.get(new Port(node,2))];
                node.network.recordClosed(time,measured,Math.abs(amps),Math.abs(measured*amps));
                continue;
            }
            if (branch.kind==Kind.LOAD) node.electricalHeat(Math.max(0,watts)*.12);
            if (branch.kind==Kind.SOURCE && node.device().fueledGenerator())
                node.electricalHeat(amps*amps*branch.resistance*.2);
            if (branch.kind==Kind.LOAD || branch.kind==Kind.SOURCE && node.device()!=Device.CREATIVE_VOLTAGE_SOURCE) {
                if (Math.abs(watts)>EPSILON) node.energy().set(node.energy().amount()+watts*DT);
            }
            node.network.recordClosed(time,volts,Math.abs(amps),Math.abs(watts));
        }
        for (var t:transformers) {
            double current=(t.combination(voltage)-t.ratio*t.node.transformerBias())/t.resistance;
            t.node.samplePrimary(t.primary(voltage),time);
            double secondary=t.secondary(voltage);
            t.node.network.recordClosed(time,secondary,Math.abs(current),Math.abs(secondary*current));
        }
        if (!burned.isEmpty()) store.change(world,burned,List.of());
        // Equipment with an open switch or an idle supply still exposes voltage across its own terminals.
        for (var node:nodes) {
            if (!separate(node.device()) || node.network.closedReading(time)) continue;
            Integer a=ports.get(new Port(node,0)), b=ports.get(new Port(node,1));
            if (a!=null && b!=null) node.network.recordClosed(time,voltage[a]-voltage[b],0,0);
        }
    }
}

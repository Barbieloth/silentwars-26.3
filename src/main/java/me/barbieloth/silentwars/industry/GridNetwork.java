package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModGameRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

import static me.barbieloth.silentwars.industry.Industry.Device;

// Each source owns one regulated DC pass per 250 ms. The implicit return is ideal.
// Solve G*dV = I for voltage drops relative to that source, including parallel paths.
final class GridNetwork {
    static final int INTERVAL = 5;
    private static final double DT = INTERVAL / 20.;
    private static final int MAX_NODES = 256;
    private long window = Long.MIN_VALUE;
    private double volts, amps, watts;
    private long closedVisit=Long.MIN_VALUE, closedResult=Long.MIN_VALUE;
    private boolean limited;
    private ClosedGridNetwork.TerminalReading[] terminals;

    private record Channel(GridNode node,int lane) {}
    private record Edge(int a,int b,Wire wire,double r) {}
    record Reading(long window,double volts,double amps,double loss,boolean limited) {}

    static boolean closedMode(ServerLevel level) {
        return level.getGameRules().get(ModGameRules.CLOSED_CIRCUITS.get());
    }

    boolean closedVisited(long time) { return closedVisit==time; }
    boolean closedReading(long time) { return closedResult==time; }
    void markClosed(long time) {
        closedVisit=time;
        if (terminals!=null) Arrays.fill(terminals,null);
    }

    void recordTerminal(int pin,ClosedGridNetwork.TerminalReading reading) {
        if (terminals==null) terminals=new ClosedGridNetwork.TerminalReading[8];
        terminals[pin]=reading;
    }

    ClosedGridNetwork.TerminalReading terminal(int pin) {
        return terminals==null || pin<0 || pin>=terminals.length ? null : terminals[pin];
    }

    void recordClosed(long time,double v,double i,double w) {
        window=closedResult=time;
        volts=Math.abs(v)<1e-7 ? 0 : v;
        amps=i;
        watts=w;
        limited=false;
    }

    private void record(long time,double v,double i,boolean limit) {
        if (time!=window) {
            amps=watts=volts=0;
            limited=false;
            window=time;
        }
        closedResult=Long.MIN_VALUE;
        amps+=i;
        watts+=v*i;
        volts=Math.max(volts,v);
        limited|=limit;
    }

    int power(long time) {
        return window>=time/INTERVAL-1 ? (int)Math.clamp(Math.round(watts),0,32767) : 0;
    }

    boolean active(long time) { return window>=time/INTERVAL-1 && (Math.abs(volts)>0 || amps>0); }

    int voltageTenths(long ticks) {
        return active(ticks) ? (int) Math.round(volts * 10) : 0;
    }

    static String units(double value) { return String.format(Locale.ROOT,"%.3f",value); }

    Component report(GridNode n,long ticks) {
        boolean fresh = window>=ticks/INTERVAL-1;
        boolean incomplete=n.device()==Device.THERMAL_GENERATOR && n.generatorStructure()!=ThermalGenerator.COMPLETE;
        if (incomplete) return Component.literal("0 V  ·  0 A  ·  0 W").append(" · ")
                .append(Component.translatable("grid.silentwars.structure_incomplete"));
        boolean closed=n.getLevel() instanceof ServerLevel level && closedMode(level);
        if (closed) fresh=closedResult>=ticks/INTERVAL-1;
        double v=closed ? (fresh ? volts : 0)
                : n.device()==Device.CREATIVE_VOLTAGE_SOURCE && !n.enabled() ? 0
                : n.device().source() ? n.voltage : fresh ? volts : 0;
        double a=fresh ? amps : 0, w=fresh ? watts : 0;
        String text=switch(n.device()) {
            case AMMETER -> units(a)+" A";
            case VOLTMETER, GRAPH_PLOTTER -> units(v)+" V";
            case WATTMETER -> units(w)+" W";
            default -> units(v)+" V  ·  "+units(a)+" A  ·  "+units(w)+" W";
        };
        var msg=Component.literal(text);
        if (closed && n.device()==Device.GROUND_ROD) {
            double resistance=n.groundResistance(ticks);
            msg.append(" · ").append(Double.isFinite(resistance) ? Component.literal(units(resistance)+" Ω")
                    : Component.translatable("grid.silentwars.ground_disconnected"));
        }
        if (n.device().machine() || n.device().fueledGenerator() || n.device()==Device.INDUSTRIAL_LAMP)
            msg.append(" · ").append(Component.translatable("grid.silentwars.temperature",Math.round(n.temperature())));
        if (n.heatTripped()) msg.append(Component.translatable("grid.silentwars.heat_tripped"));
        if (n.tripped) msg.append(Component.translatable("grid.silentwars.tripped"));
        else if (fresh && limited) msg.append(Component.translatable("grid.silentwars.limited"));
        if (n.device().switched() && !n.tripped) {
            msg.append(" · ").append(Component.translatable(n.connected() ? "grid.silentwars.on" : "grid.silentwars.off"));
        }
        return msg;
    }

    static void probe(ServerPlayer p,Wire wire) {
        var reading=WireStore.get(p.level()).readings.get(wire.id());
        if (reading==null || reading.window<p.level().getGameTime()/INTERVAL-1) reading=new Reading(0,0,0,0,false);
        var msg=Component.translatable("item.silentwars."+wire.cable().id).append("  "+units(reading.volts)+" V  "+
                units(reading.amps)+"/"+(int)wire.cable().amps+" A  "+units(wire.resistance())+" Ω  ΔP "+
                units(reading.loss)+" W");
        if (closedMode(p.level())) msg.append(" · ").append(Component.translatable("grid.silentwars.temperature",
                Math.round(WireStore.get(p.level()).cableTemperature(wire,p.level().getGameTime()))));
        if (wire.open()) msg.append(Component.translatable("grid.silentwars.unfinished"));
        else if (reading.limited) msg.append(Component.translatable(closedMode(p.level())
                ? "grid.silentwars.cable_overrated" : "grid.silentwars.limited"));
        p.sendOverlayMessage(msg);
    }

    static void dispatch(ServerLevel world,GridNode source) {
        var ids=new LinkedHashMap<Channel,Integer>();
        var nodes=new ArrayList<GridNode>();
        var edges=new ArrayList<Edge>();
        var seen=new HashSet<Long>();
        ids.put(new Channel(source,0),0);
        nodes.add(source);
        for (int i=0;i<nodes.size();i++) {
            var node=nodes.get(i);
            if (i>0 && !node.device().conductor()) continue;
            for (var wire:node.links.wires) {
                if (wire.open() || seen.contains(wire.id())) continue;
                if (node.device().isolatedPairs() && !Integer.valueOf(i).equals(ids.get(new Channel(node,Terminals.lane(node,wire))))) continue;
                var peer=node.links.peer(world,wire);
                if (peer==null || !peer.connected()) continue;
                if (peer!=source && peer.device().source() && !buffer(peer.device())) continue;
                var key=new Channel(peer,Terminals.lane(peer,wire));
                Integer j=ids.get(key);
                if (j==null) {
                    if (nodes.size()>=MAX_NODES) continue;
                    j=nodes.size();
                    ids.put(key,j);
                    nodes.add(peer);
                }
                seen.add(wire.id());
                edges.add(new Edge(i,j,wire,Math.max(1e-6,wire.resistance())));
            }
        }
        if (edges.isEmpty()) return;
        long time=world.getGameTime()/INTERVAL;
        double[] loads=new double[nodes.size()];
        boolean creative=source.device()==Device.CREATIVE_VOLTAGE_SOURCE;
        int supplyLimit=source.device()==Device.THERMAL_GENERATOR ? ThermalGenerator.ENERGY_PER_PASS : 320;
        double budget=creative ? supplyLimit : Math.min(supplyLimit,source.energy().amount());
        for (int pass=0;pass<2 && budget>0;pass++) {
            if (pass==1 && buffer(source.device())) break;
            double total=0;
            for (int i=1;i<nodes.size();i++) {
                var n=nodes.get(i);
                if (n.device().conductor() || (pass==0 ? n.device().source() : !buffer(n.device()))) continue;
                var energy=n.energy();
                loads[i]=Math.min(320,energy.getCapacityAsInt()-energy.amount());
                total+=loads[i];
            }
            if (total==0) continue;
            double fraction=Math.min(1,budget/total);
            for (int i=1;i<nodes.size();i++) if (buffer(nodes.get(i).device())==(pass==1))
                loads[i]*=fraction/(source.voltage*DT);
            budget=Math.max(0,budget-total);
        }
        var drops=solve(edges,loads);
        if (drops==null) return;
        var readings=WireStore.get(world).readings;
        double factor=1;
        for (double drop:drops) if (drop>source.voltage*.8) factor=Math.min(factor,source.voltage*.8/drop);
        double[] through=new double[nodes.size()];
        for (var e:edges) {
            double current=(drops[e.b]-drops[e.a])/e.r;
            through[current>0 ? e.a : e.b]+=Math.abs(current);
            var prev=readings.get(e.wire.id());
            double available=e.wire.cable().amps-(prev!=null && prev.window==time ? prev.amps : 0);
            if (Math.abs(current)>1e-8) factor=Math.min(factor,Math.max(0,available)/Math.abs(current));
        }
        for (int i=1;i<nodes.size();i++) {
            var n=nodes.get(i);
            double prior=n.network.window==time ? n.network.amps : 0;
            if (n.device()==Device.CIRCUIT_BREAKER && prior+through[i]*factor>8.000001) {
                n.trip();
                return;
            }
        }
        double spent=0;
        boolean limited=factor<.999999;
        for (int i=0;i<nodes.size();i++) {
            var n=nodes.get(i);
            double v=Math.clamp(source.voltage-drops[i]*factor,0,source.voltage);
            double amps=loads[i]*factor;
            if (amps>0) {
                n.energy().set(n.energy().amount()+amps*v*DT);
                spent+=amps*source.voltage*DT;
            }
            n.network.record(time,v,amps+through[i]*factor,limited);
        }
        if (!creative) source.energy().set(source.energy().amount()-spent);
        for (var e:edges) {
            double current=Math.abs(drops[e.b]-drops[e.a])*factor/e.r;
            var old=readings.get(e.wire.id());
            boolean same=old!=null && old.window==time;
            double sum=current+(same ? old.amps : 0);
            double loss=current*current*e.r+(same ? old.loss : 0);
            readings.put(e.wire.id(),new Reading(time,source.voltage-Math.max(drops[e.a],drops[e.b])*factor,
                    sum,loss,limited || same && old.limited));
        }
    }

    private static boolean buffer(Device device) {
        return device==Device.BATTERY_BANK || device==Device.GRID_PORT;
    }

    // Preconditioned conjugate gradients. Row zero is the fixed voltage reference.
    private static double[] solve(List<Edge> edges,double[] demand) {
        int n=demand.length;
        double[] x=new double[n], r=demand.clone(), p=new double[n], ap=new double[n], diag=new double[n];
        for (var e:edges) {
            diag[e.a]+=1/e.r;
            diag[e.b]+=1/e.r;
        }
        double rz=0;
        for (int i=1;i<n;i++) {
            p[i]=r[i]/diag[i];
            rz+=r[i]*p[i];
        }
        if (rz==0) return x;
        double epsilon=rz*1e-18;
        for (int k=0;k<3*n;k++) {
            Arrays.fill(ap,0);
            for (var e:edges) {
                double d=(p[e.a]-p[e.b])/e.r;
                ap[e.a]+=d;
                ap[e.b]-=d;
            }
            double dot=0;
            for (int i=1;i<n;i++) dot+=p[i]*ap[i];
            if (!(dot>0)) return null;
            double alpha=rz/dot;
            double next=0;
            for (int i=1;i<n;i++) {
                x[i]+=alpha*p[i];
                r[i]-=alpha*ap[i];
                next+=r[i]*r[i]/diag[i];
            }
            if (next<=epsilon) return x;
            for (int i=1;i<n;i++) p[i]=r[i]/diag[i]+next/rz*p[i];
            rz=next;
        }
        return null;
    }
}

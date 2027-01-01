package me.barbieloth.silentwars.industry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

// One authoritative route per dimension. Terminals are local views, never owners.
public final class WireStore extends SavedData {
    public static final Codec<WireStore> CODEC = RecordCodecBuilder.create(i -> i.group(
            Wire.CODEC.listOf().fieldOf("routes").forGetter(s -> List.copyOf(s.routes.values())),
            Codec.LONG.listOf().fieldOf("imported").forGetter(s -> List.copyOf(s.imported)),
            Codec.unboundedMap(Codec.STRING,Codec.doubleRange(GridThermals.AMBIENT,1000))
                    .optionalFieldOf("cable_temperatures",Map.of()).forGetter(WireStore::saveHeat)
    ).apply(i, WireStore::new));
    private static final SavedDataType<WireStore> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("silentwars","wires"), WireStore::new, CODEC);
    private static final Map<Level, WireStore> CLIENT = new WeakHashMap<>();
    final Map<Long, GridNetwork.Reading> readings = new HashMap<>();
    private final Map<Long, Wire> routes = new LinkedHashMap<>();
    final Set<BlockPos> electrodes=new HashSet<>();
    private final Map<Long,Heat> heat=new HashMap<>();
    private record Heat(double degrees,long time) {}
    private final Map<Long, Set<Long>> chunks = new HashMap<>();
    private final Map<Vec3, GridNode> joints = new HashMap<>();
    // Prevent a sleeping pre-migration terminal from resurrecting a deleted route.
    private final Set<Long> imported = new HashSet<>();

    private WireStore() {}
    private WireStore(List<Wire> wires,List<Long> migrated,Map<String,Double> temperatures) {
        imported.addAll(migrated);
        for (var wire:wires) {
            index(wire);
            Double degrees=temperatures.get(Long.toString(wire.id()));
            if (degrees!=null) heat.put(wire.id(),new Heat(degrees,Long.MIN_VALUE));
        }
    }

    private Map<String,Double> saveHeat() {
        var saved=new HashMap<String,Double>();
        heat.forEach((id,reading) -> saved.put(Long.toString(id),reading.degrees));
        return saved;
    }

    private double cooled(Wire wire,long now) {
        var previous=heat.get(wire.id());
        if (previous==null) return GridThermals.AMBIENT;
        if (previous.time==Long.MIN_VALUE) return previous.degrees;
        double seconds=Math.max(0,now-previous.time-GridNetwork.INTERVAL)/20.;
        double length=Math.max(.1,wire.length());
        return GridThermals.step(previous.degrees,0,2*wire.cable().area*length,.18*length,seconds);
    }

    double cableTemperature(Wire wire,long now) {
        return cooled(wire,now);
    }

    boolean heatCable(Wire wire,long now,double watts) {
        double length=Math.max(.1,wire.length());
        double temperature=GridThermals.step(cooled(wire,now),watts,2*wire.cable().area*length,
                .18*length,GridNetwork.INTERVAL/20.);
        if (temperature>GridThermals.AMBIENT+.05) {
            heat.put(wire.id(),new Heat(temperature,now));
            setDirty();
        } else if (heat.remove(wire.id())!=null) {
            setDirty();
        }
        return temperature>=GridThermals.BURN;
    }

    public static WireStore get(Level level) {
        if (level instanceof ServerLevel server) return server.getDataStorage().computeIfAbsent(TYPE);
        return CLIENT.computeIfAbsent(level, k -> new WireStore());
    }

    public Collection<Wire> wires() { return Collections.unmodifiableCollection(routes.values()); }
    public Wire find(long id) { return routes.get(id); }
    public GridNode joint(Vec3 p) { return joints.get(p); }

    private static Set<Long> keys(AABB box) {
        var keys = new LinkedHashSet<Long>();
        for (int x = (int)Math.floor(box.minX)>>4; x <= (int)Math.floor(box.maxX)>>4; x++)
            for (int z = (int)Math.floor(box.minZ)>>4; z <= (int)Math.floor(box.maxZ)>>4; z++)
                keys.add(ChunkPos.pack(x,z));
        return keys;
    }

    private static Set<Long> keys(Wire w) {
        var keys = new LinkedHashSet<Long>();
        for (int i=0;i<w.segmentCount();i++) {
            var s=w.segment(i);
            keys.addAll(keys(new AABB(s.from(),s.to()).inflate(.1)));
        }
        return keys;
    }

    Collection<Wire> near(AABB box) {
        var found = new LinkedHashSet<Wire>();
        for (long key : keys(box)) for (long id : chunks.getOrDefault(key,Set.of())) found.add(routes.get(id));
        return found;
    }

    private void index(Wire w) {
        routes.put(w.id(),w);
        for (long key : keys(w)) chunks.computeIfAbsent(key,k -> new LinkedHashSet<>()).add(w.id());
        if (w.fromJoint()) attach(w.points().getFirst(),w);
        if (w.toJoint()) attach(w.endpoint(),w);
    }

    private void attach(Vec3 p, Wire w) {
        joints.computeIfAbsent(p,k -> GridNode.junction(k,null)).links.wires.add(w);
    }

    private void detach(Vec3 p, Wire w) {
        var node = joints.get(p);
        node.links.wires.remove(w);
        if (node.links.wires.isEmpty()) joints.remove(p);
    }

    private void erase(Wire w) {
        readings.remove(w.id());
        heat.remove(w.id());
        routes.remove(w.id());
        for (long key : keys(w)) {
            var ids = chunks.get(key);
            ids.remove(w.id());
            if (ids.isEmpty()) chunks.remove(key);
        }
        if (w.fromJoint()) detach(w.points().getFirst(),w);
        if (w.toJoint()) detach(w.endpoint(),w);
    }

    GridNode endpoint(Level level, Wire w, boolean first) {
        if (first ? w.fromJoint() : w.toJoint()) return joint(first ? w.points().getFirst() : w.endpoint());
        var pos = first ? w.start() : w.end().orElse(null);
        return pos != null && level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof GridNode n ? n : null;
    }

    // Editing may resume at a visible loose end while its original machine sleeps.
    // This transient contact is never indexed or used for energy dispatch.
    GridNode editingStart(Level level, Wire w) {
        if (!w.open() || w.fromJoint() || level.hasChunkAt(w.start())) return endpoint(level,w,true);
        var terminal = new GridNode(w.start(), Industry.block(Industry.Device.SPLICE).defaultBlockState());
        terminal.links.wires.add(w);
        return terminal;
    }

    void restore(ServerLevel level, GridNode n, boolean legacy) {
        if (legacy) {
            for (var w : List.copyOf(n.links.wires)) {
                if (imported.add(w.id()) && !routes.containsKey(w.id())) change(level,List.of(),List.of(w));
            }
            n.setChanged();
        }
        var pos = n.getBlockPos();
        n.links.wires.clear();
        for (var w : near(new AABB(pos))) {
            if (!w.fromJoint() && w.start().equals(pos) || !w.toJoint() && w.end().filter(pos::equals).isPresent())
                n.links.wires.add(w);
        }
    }

    void change(ServerLevel level, List<Wire> remove, List<Wire> add) {
        var touched = new HashSet<GridNode>();
        for (var w : remove) {
            if (!w.equals(routes.get(w.id()))) throw new IllegalStateException("Stale wire edit");
            for (boolean first : new boolean[]{true,false}) {
                var node = endpoint(level,w,first);
                if (node != null && node.pin == null) {
                    node.links.wires.remove(w);
                    touched.add(node);
                }
            }
            erase(w);
        }
        for (var w : add) {
            index(w);
            for (boolean first : new boolean[]{true,false}) {
                var node = endpoint(level,w,first);
                if (node != null && node.pin == null) {
                    if (!node.links.wires.contains(w)) node.links.wires.add(w);
                    touched.add(node);
                }
            }
        }
        setDirty();
        touched.forEach(GridNode::sync);
        for (var w : remove) WireSync.broadcast(level,keys(w),w.id(),null);
        for (var w : add) WireSync.broadcast(level,keys(w),w.id(),w);
    }

    Set<Long> in(long chunk) { return chunks.getOrDefault(chunk,Set.of()); }

    // A client keeps the route while at least one crossed chunk is tracked.
    private final Map<Long, Set<Long>> watched = new HashMap<>();
    void receive(long chunk, long id, Wire w) {
        if (w == null && id == 0) {
            for (long old : Set.copyOf(in(chunk))) unwatch(chunk,old);
        } else if (w == null) unwatch(chunk,id);
        else {
            watched.computeIfAbsent(id,k -> new HashSet<>()).add(chunk);
            var old = routes.get(id);
            if (w.equals(old)) return;
            if (old != null) erase(old);
            index(w);
        }
    }

    private void unwatch(long chunk,long id) {
        var set = watched.get(id);
        if (set != null && set.remove(chunk) && set.isEmpty()) {
            watched.remove(id);
            erase(routes.get(id));
        }
    }
}

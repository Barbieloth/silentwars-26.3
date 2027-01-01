package me.barbieloth.silentwars.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

// Grid coordinates are kept as ints, including near the world border where packed longs wrap.
public final class SurfaceRouter {
    private static final Direction[] AXES = Direction.values();
    private static final double STEP = 1./16;
    private static final double HALF = STEP/2;
    private final Map<BlockPos,List<AABB>> shapes = new HashMap<>();
    private final Map<BlockPos,List<AABB>> cables = new HashMap<>();
    private final List<Vec3> reserved = new ArrayList<>();
    private Vec3 fromTap, toTap;
    private List<Vec3> partial;

    private static List<Vec3> turns(Step step, Vec3 end) {
        var path = new ArrayList<Vec3>();
        for (var s=step; s.parent!=null && s.parent.parent!=null; s=s.parent) {
            if (s.dir != s.parent.dir) path.add(position(s.parent.point));
        }
        Collections.reverse(path);
        path.add(end);
        return path;
    }
    private final Level level;
    private final BlockPos start, end;

    private SurfaceRouter(Level level, BlockPos start, BlockPos end) {
        this.level = level;
        this.start = start;
        this.end = end;
    }

    private record Step(BlockPos point, Step parent, Direction dir, int cost, int estimate, int gap) {}

    private static BlockPos cell(Vec3 p) {
        return BlockPos.containing(p.scale(16));
    }

    private static Vec3 position(BlockPos p) {
        return Vec3.atCenterOf(p).scale(STEP);
    }

    // Only inspect loaded chunks. Index nearby cable sections by the cells they actually cross.
    private void neighbours(Vec3 a, Vec3 b, Wire old, Wire tail) {
        for (var pos : new BlockPos[]{start,end}) {
            if (pos==null || !level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof GridNode n)) continue;
            for (int i=0;i<Terminals.count(n.device());i++) {
                var pin=Terminals.point(n,i);
                if (pin.distanceTo(a)>.01 && pin.distanceTo(b)>.01) reserved.add(pin);
            }
        }
        var region = new AABB(a,b).inflate(3);
        for (var w : WireStore.get(level).near(region)) {
            if (w.overhead() || w.equals(old) || w.equals(tail)) continue;
            for (int i=0; i<w.segmentCount(); i++) {
                var s = w.segment(i);
                // Keep legacy diagonal runs from occupying a whole rectangular area.
                int parts = axisCount(s.to().subtract(s.from())) > 1 ? (int)Math.ceil(s.length()*16) : 1;
                for (int j=0;j<parts;j++) {
                    var box = new AABB(s.from().lerp(s.to(),j/(double)parts),
                            s.from().lerp(s.to(),(j+1.)/parts));
                    var range = box.inflate(2*STEP+.001);
                    if (!range.intersects(region)) continue;
                    for (var p : BlockPos.betweenClosed(BlockPos.containing(range.minX,range.minY,range.minZ),
                            BlockPos.containing(range.maxX,range.maxY,range.maxZ))) {
                        cables.computeIfAbsent(p.immutable(),k -> new ArrayList<>()).add(box);
                    }
                }
            }
        }
    }

    private static double distance(Vec3 p,AABB box) {
        return Math.max(Math.max(box.minX-p.x,p.x-box.maxX), Math.max(Math.max(box.minY-p.y,p.y-box.maxY),
                Math.max(box.minZ-p.z,p.z-box.maxZ)));
    }

    private double separation(Vec3 p) {
        if (fromTap != null && p.distanceTo(fromTap)<.101 || toTap != null && p.distanceTo(toTap)<.101) return 1;
        double d = 1;
        for (var pin : reserved) d=Math.min(d,p.distanceTo(pin));
        for (var box : cables.getOrDefault(BlockPos.containing(p),List.of())) d = Math.min(d,distance(p,box));
        return d;
    }

    // -1 solid, 0 unsupported, 1 on a face or outside edge, 2 adjacent to a parallel run.
    private int support(BlockPos pixel) {
        Vec3 p = position(pixel);
        double r = HALF + 1e-6;
        boolean supported = false;
        for (var at : BlockPos.betweenClosed(BlockPos.containing(p.subtract(r,r,r)), BlockPos.containing(p.add(r,r,r)))) {
            var boxes = shapes.get(at);
            if (boxes == null) {
                if (!level.hasChunkAt(at)) return -1;
                boxes = level.getBlockState(at).getCollisionShape(level,at).toAabbs().stream()
                        .map(b -> b.move(at)).toList();
                shapes.put(at.immutable(),boxes);
            }
            for (var box : boxes) {
                double d = distance(p,box);
                if (d < HALF-1e-6) return -1;
                if (d <= r) supported = true;
            }
        }
        double gap = separation(p);
        if (gap < STEP*1.5) return -1;
        return supported ? gap <= STEP*2.01 ? 2 : 1 : 0;
    }

    public static List<Vec3> path(Level level, Vec3 a, Vec3 b) {
        return new SurfaceRouter(level,null,null).search(a,b,null);
    }

    private List<Vec3> search(Vec3 a, Vec3 b, Direction previous) {
        var first = cell(a);
        var last = cell(b);
        if (support(first)<0 || support(last)<0 || first.distManhattan(last)>Wire.SURFACE_LIMIT*16) return null;
        var queue = new PriorityQueue<>(Comparator.comparingInt(Step::estimate)
                .thenComparing(Comparator.comparingInt(Step::cost).reversed()));
        var best = new HashMap<BlockPos,Integer>();
        var supports = new HashMap<BlockPos,Integer>();
        best.put(first,0);
        queue.add(new Step(first,null,previous,0,0,0));
        boolean detailed = start!=null && end!=null && fromTap==null && toTap==null || support(first)==0 || support(last)==0;
        Step closest = queue.element();
        // Keep a one-pixel alternative for narrow openings. The other edge jumps to
        // the next shape transition, grid boundary or target plane.
        for (int budget=detailed ? 6144 : 1024; !queue.isEmpty() && budget>0; budget--) {
            var here = queue.remove();
            if (here.cost != best.get(here.point)) continue;
            if (here.point.equals(last)) return turns(here,b);
            if (here.point.distManhattan(last)<closest.point.distManhattan(last)) closest=here;
            for (var dir : AXES) {
                if (!detailed && here.dir != null && dir == here.dir.getOpposite()) continue;
                int cost = here.cost + (here.dir==null || dir==here.dir ? 0 : 5);
                int gap = here.gap;
                int terrain = supports.computeIfAbsent(here.point,this::support);
                BlockPos next = here.point;
                for (int step=1;step<=16;step++) {
                    next = next.relative(dir);
                    int support = supports.computeIfAbsent(next,this::support);
                    if (support<0) break;
                    gap = support==0 ? gap+1 : 0;
                    if (gap>16 || gap>1 && step==1 && here.dir!=dir) break;
                    cost += gap>0 ? 14 : support==2 ? 4 : 5;
                    int coord = next.get(dir.getAxis());
                    boolean stop = detailed || coord == last.get(dir.getAxis()) || terrain != support
                            || (coord & 15)==0 || (coord & 15)==15 || step==16;
                    if (!stop && step!=1 && supports.computeIfAbsent(next.relative(dir),this::support)<0) stop=true;
                    if ((stop || step==1) && cost<best.getOrDefault(next,Integer.MAX_VALUE)) {
                        best.put(next,cost);
                        queue.add(new Step(next,here,dir,cost,cost+6*next.distManhattan(last),gap));
                    }
                    if (stop) break;
                }
            }
        }
        if (partial!=null && closest.parent!=null && position(first).equals(a)) {
            partial.clear();
            partial.addAll(turns(closest,position(closest.point)));
        }
        return null;
    }

    private static int axisCount(Vec3 d) {
        return (d.x==0?0:1)+(d.y==0?0:1)+(d.z==0?0:1);
    }

    // Alternate routing takes the shortest dimension first, with stable X,Y,Z tie breaking.
    private static List<Vec3> axes(Vec3 a,Vec3 b,Direction previous) {
        var order = new ArrayList<>(List.of(Direction.Axis.values()));
        Vec3 delta=b.subtract(a);
        order.sort(Comparator.comparingDouble(axis -> previous!=null && previous.getAxis()==axis
                ? -1 : Math.abs(delta.get(axis))));
        var result = new ArrayList<Vec3>();
        for (var axis : order) {
            if (a.get(axis)==b.get(axis)) continue;
            a = a.with(axis,b.get(axis));
            result.add(a);
        }
        return result;
    }

    private boolean clear(Vec3 from,List<Vec3> path) {
        for (var to : path) {
            var curve = new WireCurve(from,to,false,WireProfile.DEFAULT);
            if (!curve.clear(level,fromTap==null ? start : null,toTap==null ? end : null)) return false;
            int steps = (int)Math.ceil(curve.length()*32);
            for (int n=0; n<=steps && steps>0; n++) {
                var p = curve.point((double)n/steps);
                if (separation(p)<1.5*STEP && !nearSplice(p,start) && !nearSplice(p,end)) return false;
            }
            from=to;
        }
        return true;
    }

    private boolean nearSplice(Vec3 p,BlockPos pos) {
        return pos!=null && pos.closerToCenterThan(p,1) && level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof GridNode node
                && node.device()==Industry.Device.SPLICE && Terminals.point(node,0).distanceTo(p)<.13;
    }

    public static List<Vec3> join(Level level, Vec3 a, Vec3 b, BlockPos start, BlockPos end, boolean lead, boolean manual) {
        return join(level,a,b,start,end,lead,manual,null,null,null,null,null);
    }

    static List<Vec3> join(Level level, Vec3 a, Vec3 b, BlockPos start, BlockPos end, boolean lead,
                           boolean manual, Wire old, Wire tail, Vec3 fromTap, Vec3 toTap, List<Vec3> partial) {
        var router = new SurfaceRouter(level,start,end);
        router.partial=partial;
        router.fromTap=fromTap;
        router.toTap=toTap;
        router.neighbours(a,b,old,tail);
        Direction previous = null;
        if (old!=null) {
            var d = old.curve(old.segmentCount()-1).tangent(1);
            for (var axis : AXES) if (Vec3.atLowerCornerOf(axis.getUnitVec3i()).dot(d)>.999) previous=axis;
        }
        if (manual) {
            var path = axes(a,b,null);
            return router.clear(a,path) ? path : null;
        }
        // Lead from a recessed lug out of the housing before turning toward the support face.
        boolean guidePanels=router.recessed(start) || router.recessed(end);
        Vec3 out = old==null ? router.floorExit(start,a,guidePanels) : null;
        Vec3 in = tail==null ? router.floorExit(end,b,guidePanels) : null;
        if ((out!=null || in!=null) && (out!=null || position(cell(a)).equals(a))
                && (in!=null || position(cell(b)).equals(b))) {
            Vec3 x = out==null ? a : out, y = in==null ? b : in;
            var mid = router.search(x,y,previous);
            if (mid!=null) {
                var guided = new ArrayList<Vec3>();
                if (out!=null) guided.addAll(stripLead(a,out));
                if (!x.equals(y)) guided.addAll(mid);
                if (in!=null) {
                    var approach = stripLead(b,in);
                    approach.removeLast();
                    guided.addAll(approach.reversed());
                    guided.add(b);
                }
                if (router.clear(a,guided)) return guided;
            }
        }
        if (lead && fromTap==null && toTap==null && (axisCount(b.subtract(a))==1 || a.distanceTo(b)<=1.75)) {
            var direct = axes(a,b,previous);
            if (router.clear(a,direct)) return direct;
        }
        if (lead && end!=null && old==null && tail==null && Math.abs(a.y-b.y)<.01 && Math.abs(a.y-Math.floor(a.y)-.98)<.01) {
            var raised = router.bypass(a,b);
            if (raised!=null) return raised;
        }
        Vec3 enter = router.access(a), exit = router.access(b);
        if (enter!=null && exit!=null) {
            var path = router.search(enter,exit,previous);
            if (path!=null) {
                var result = new ArrayList<>(axes(a,enter,previous));
                if (!enter.equals(exit)) result.addAll(path);
                result.addAll(axes(exit,b,null));
                if (router.clear(a,result)) return result;
            }
        }
        // Keep standalone equipment links usable where there is no supporting wall.
        if (lead && (fromTap==null && toTap==null || end!=null && (fromTap==null || toTap==null))) {
            var fallback = axes(a,b,previous);
            if (router.clear(a,fallback)) return fallback;
            return router.bypass(a,b);
        }
        return null;
    }

    private boolean recessed(BlockPos pos) {
        if (pos==null || !level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof GridNode node)) return false;
        return switch (node.device()) {
            case GRID_TRANSFORMER, ANALOG_BOARD_SOCKET, GROUND_ROD -> true;
            default -> false;
        };
    }

    private Vec3 floorExit(BlockPos pos,Vec3 pin,boolean guidePanels) {
        if (pos==null || !BlockPos.containing(pin).equals(pos)
                || !(level.getBlockEntity(pos) instanceof GridNode node)) return null;
        var device=node.device();
        boolean strip=device==Industry.Device.TERMINAL_STRIP || device==Industry.Device.TRIPLE_SWITCH;
        boolean panel=guidePanels && Terminals.panel(device);
        if (!strip && !panel) return null;
        Vec3 d=pin.subtract(Vec3.atCenterOf(pos));
        var facing=node.getBlockState().getValue(StationFrame.FRONT);
        Vec3 normal=Vec3.atLowerCornerOf(facing.getUnitVec3i());
        Vec3 dir=strip ? normal.scale(Math.signum(d.dot(normal))) : normal;
        var exit=cell(pin.add(dir.scale((strip?5:2)*STEP)).with(Direction.Axis.Y,pos.getY()+HALF));
        return support(exit)>0 ? position(exit) : null;
    }

    private static ArrayList<Vec3> stripLead(Vec3 pin,Vec3 foot) {
        var result=new ArrayList<Vec3>();
        Vec3 top=foot.with(Direction.Axis.Y,pin.y);
        Vec3 delta=top.subtract(pin);
        var axis=Math.abs(delta.x)>Math.abs(delta.z) ? Direction.Axis.X : Direction.Axis.Z;
        Vec3 outer=pin.with(axis,top.get(axis));
        result.add(outer);
        if (!outer.equals(top)) result.add(top);
        result.add(foot);
        return result;
    }

    private List<Vec3> bypass(Vec3 a,Vec3 b) {
        // Try the other exit directions before adding a raised or sideways offset.
        for (var dir : AXES) {
            var path = axes(a,b,dir);
            if (clear(a,path)) return path;
        }
        for (var dir : new Direction[]{Direction.UP,Direction.EAST,Direction.SOUTH,Direction.WEST,Direction.NORTH,Direction.DOWN}) {
            var offset = Vec3.atLowerCornerOf(dir.getUnitVec3i()).scale(2*STEP);
            var path = axes(a.add(offset),b.add(offset),null);
            path.addFirst(a.add(offset));
            path.add(b);
            if (clear(a,path)) return path;
        }
        return null;
    }

    private Vec3 access(Vec3 point) {
        var at=cell(point);
        if (support(at)>=0) return position(at);
        for (int i=1;i<=6;i++) for (var axis:AXES) {
            var next=at.relative(axis,i);
            if (support(next)>0) return position(next);
        }
        return null;
    }
}

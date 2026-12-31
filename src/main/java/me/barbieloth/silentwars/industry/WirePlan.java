package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Optional;

// A preview and a transaction use the same route, port availability and metre rounding.
public record WirePlan(Wire route, Wire old, Wire tail, int due, boolean clear) {
    public static GridNode source(Level level,ItemStack tool) {
        var start = tool.get(ModComponents.WIRE_START.get());
        if (start == null || !start.dimension().equals(level.dimension())) return null;
        var id = tool.get(ModComponents.WIRE_ROUTE.get());
        if (id != null) {
            var w = WireStore.get(level).find(id);
            if (w == null) return null;
            var mark = tool.get(ModComponents.WIRE_CUT.get());
            if (mark != null && tool.is(Industry.item("surface_tool"))) {
                float along = Float.intBitsToFloat(mark);
                if (!Float.isFinite(along)) return null;
                var node = WireHit.tap(level,w,along);
                return node != null && node.getBlockPos().equals(start.pos()) ? node : null;
            }
            if (!w.start().equals(start.pos())) return null;
            return WireStore.get(level).editingStart(level,w);
        }
        return level.hasChunkAt(start.pos()) && level.getBlockEntity(start.pos()) instanceof GridNode n ? n : null;
    }

    public static WirePlan plan(Level level, GridNode source, ItemStack tool, Vec3 point, GridNode target,
                                Wire tail, boolean manual, Cable selectedCable) {
        boolean air = tool.is(Industry.item("overhead_tool"));
        boolean tapping = source.pin != null && tool.has(ModComponents.WIRE_CUT.get());
        Long selected = tapping ? null : tool.get(ModComponents.WIRE_ROUTE.get());
        Wire old = selected == null ? null : source.links.wires.stream()
                .filter(w -> w.open() && w.id() == selected).findFirst().orElse(null);
        if (old!=null && tail!=null && old.cable()!=tail.cable()) return null;
        Cable cable = old!=null ? old.cable() : tail!=null ? tail.cable() : selectedCable;
        int port = tool.getOrDefault(ModComponents.WIRE_PORT.get(), 0);
        if (source.pending != null && target != null && source.pending.equals(target.pending)
                || old != null && (old.equals(tail) || target != null && old.equals(target.pending))
                || old == null && (selected != null || !Terminals.available(source, port))
                || air && (target == null || old != null || tail != null)
                || tail != null && (!tail.open() || target == null || !target.links.wires.contains(tail))
                || target != null && (source == target || old == null && tail == null && source.links.wires.stream()
                .anyMatch(w -> target.getBlockPos().equals(w.other(source.getBlockPos())) && w.overhead() != air))) return null;
        var points = new ArrayList<Vec3>();
        if (old != null) points.addAll(old.points());
        else points.add(Terminals.point(source, port));
        var end = Optional.ofNullable(target).map(GridNode::getBlockPos);
        Vec3 from = points.getLast();
        if (!(from.distanceToSqr(point) <= (air ? 26 * 26 : 14 * 14))) return null;
        boolean touch = tail != null && from.distanceTo(point) < .001;
        var partial = new ArrayList<Vec3>();
        var path = touch ? java.util.List.<Vec3>of() : air ? java.util.List.of(point) : SurfaceRouter.join(level, from, point,
                source.getBlockPos(), end.orElse(null), old == null || target != null && tail == null, manual, old, tail, source.pin, target == null ? null : target.pin, partial);
        if (path == null && !partial.isEmpty() && !partial.getFirst().equals(from)) points.addAll(partial);
        else if (path == null || path.isEmpty() && !touch) points.add(point);
        else points.addAll(path);
        if (tail != null && path != null) {
            for (int i = tail.points().size() - 2; i >= 0; i--) points.add(tail.points().get(i));
        }
        for (int i=points.size()-2;i>0;i--) {
            var a=points.get(i).subtract(points.get(i-1));
            var b=points.get(i+1).subtract(points.get(i));
            if (a.dot(b)>0 && a.cross(b).lengthSqr()<1e-18) points.remove(i);
        }
        int paid = (old == null ? 0 : old.paid()) + (tail == null ? 0 : tail.paid());
        int tint = old != null ? old.tint() : tail != null ? tail.tint() : source.pending != null ? source.pending.tint() : -1;
        var route = new Wire(old == null ? 0 : old.id(), air, paid, source.getBlockPos(), end, points,
                air ? WireProfile.of(tool) : WireProfile.DEFAULT, tint,
                source.pin != null,target != null && target.pin != null,cable);
        int credit = tail != null ? paid : old == null ? 0 : (int) Math.ceil(old.length());
        int due = (int) Math.ceil(route.length()) - credit;
        return new WirePlan(route, old, tail, Math.max(0, due), path != null && route.valid()
                && paid + Math.max(0, due) <= 32 && (route.loaded(level) ? route.unobstructed(level)
                : !air && (old != null || tail != null) && level.hasChunkAt(net.minecraft.core.BlockPos.containing(from))
                && level.hasChunkAt(net.minecraft.core.BlockPos.containing(point))));
    }
}

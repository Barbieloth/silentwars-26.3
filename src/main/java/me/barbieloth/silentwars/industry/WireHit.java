package me.barbieloth.silentwars.industry;

import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// Recomputed on the server. A client never supplies a cable id or a cut coordinate.
public record WireHit(Wire wire, Vec3 point, double along, double depth) {
    public boolean freeEnd() {
        return wire.open() && wire.length() - along <= .16;
    }

    public GridNode target(Level level) {
        return freeEnd() ? WireStore.get(level).editingStart(level,wire) : tap(level,wire,along);
    }

    static GridNode tap(Level level, Wire w, double distance) {
        if (w.overhead() || distance < 0 || distance > w.length()+.001) return null;
        var store = WireStore.get(level);
        if (distance < .125 || w.length()-distance < .125) {
            var node = store.endpoint(level,w,distance < .125);
            return node != null && node.device()==Industry.Device.SPLICE && Terminals.available(node,0) ? node : null;
        }
        Vec3 point = WireEdit.prefix(w.points(),distance).getLast();
        if (store.joint(point) != null) return null;
        return GridNode.junction(point,w);
    }

    public static WireHit pick(Player player) {
        var eye = player.getEyePosition();
        var stop = player.pick(Math.min(8, player.blockInteractionRange()), 1, false).getLocation();
        Vec3 ray = stop.subtract(eye).normalize();
        var box = new AABB(eye, stop).inflate(.09);
        double max = eye.distanceTo(stop);
        WireHit best = null;
        for (var w : WireStore.get(player.level()).near(box)) {
            double distance = 0;
            for (int i = 0; i < w.segmentCount(); i++) {
                Vec3 start = w.points().get(i), end = w.points().get(i+1);
                var bounds = new AABB(start,end);
                if (w.overhead()) bounds = bounds.expandTowards(0,-6,0);
                if (box.intersects(bounds)) {
                    var curve = w.curve(i);
                    int steps = w.overhead() ? curve.steps() : 1;
                    Vec3 a = start;
                    for (int j = 1; j <= steps; j++) {
                        Vec3 b = curve.point((double) j / steps);
                        Vec3 d = b.subtract(a);
                        Vec3 perpendicular = d.subtract(ray.scale(d.dot(ray)));
                        double t = Math.clamp(eye.subtract(a).dot(perpendicular) /
                                Math.max(1e-12, perpendicular.lengthSqr()), 0, 1);
                        Vec3 point = a.lerp(b,t);
                        double depth = point.subtract(eye).dot(ray);
                        double tolerance = curve.radius() + .022;
                        if (depth > 0 && depth <= max && point.distanceToSqr(eye.add(ray.scale(depth))) < tolerance*tolerance) {
                            max = depth;
                            double snap = w.overhead() ? t : Math.clamp(Math.round(t*curve.length()*16)/(16*curve.length()),0,1);
                            if (t*curve.length() < .03) snap=0;
                            if ((1-t)*curve.length() < .03) snap=1;
                            best = new WireHit(w,a.lerp(b,snap),distance+(j-1+snap)*curve.length()/steps,depth);
                        }
                        a = b;
                    }
                }
                distance += start.distanceTo(end);
            }
        }
        return best;
    }
}

package me.barbieloth.silentwars.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// The renderer and obstruction tests use identical vertices along the analytic curve.
public final class WireCurve {
    private final Vec3 from;
    private final Vec3 to;
    private final Vec3 delta;
    private final double horizontal;
    private final double u;
    private final double offset;
    private final double radius;
    private final boolean overhead;
    private final double length;

    public WireCurve(Vec3 from, Vec3 to, boolean overhead, WireProfile profile) {
        this.overhead = overhead;
        this.from = from;
        this.to = to;
        delta = to.subtract(from);
        horizontal = delta.horizontalDistance();
        radius = overhead ? profile.radius() : 1.0 / 32;
        if (!overhead || horizontal < 1.0e-6) {
            u = offset = 0;
            length = delta.length();
            return;
        }

        // Reduce slack on steep spans. For y = a cosh((x-x0)/a) + c,
        // the boundary condition is dy = 2a sinh(u) sinh(offset), u = H/(2a).
        u = profile.bend() * horizontal / delta.length();
        double projected = horizontal * Math.sinh(u) / u;
        double ratio = Math.abs(delta.y) / projected;
        offset = Math.copySign(Math.log(ratio + Math.hypot(1, ratio)), delta.y);
        length = Math.hypot(projected, delta.y);
    }

    public double length() { return length; }
    public double radius() { return radius; }

    public int steps() {
        return !overhead ? 4 : u == 0 ? 1 : Math.max(12, (int) Math.ceil(length * 4));
    }

    public Vec3 point(double t) {
        if (t <= 0) return from;
        if (t >= 1) return to;
        if (u == 0) return from.lerp(to, t);
        // Difference of coshes in product form avoids subtracting nearly equal values.
        double rise = horizontal / u * Math.sinh(u * t) * Math.sinh(offset + u * (t - 1));
        return from.add(delta.x * t, rise, delta.z * t);
    }

    public Vec3 tangent(double t) {
        if (u == 0) return delta.normalize();
        double dy = horizontal * Math.sinh(offset + u * (2 * t - 1));
        return new Vec3(delta.x, dy, delta.z).normalize();
    }

    public double minimumY() {
        if (u == 0) return Math.min(from.y, to.y);
        return point(0.5 - offset / (2 * u)).y;
    }

    public boolean clear(Level level, BlockPos start, BlockPos end) {
        if (!overhead) {
            // Keep existing surface routes and their clearance rules unchanged.
            int samples = (int) Math.ceil(length * 16) + 4;
            for (int i = 1; i < samples; i++) {
                Vec3 p = point((double) i / samples);
                BlockPos pos = BlockPos.containing(p);
                if (pos.equals(start) || pos.equals(end)) continue;
                if (!level.hasChunkAt(pos)) return false;
                var shape = level.getBlockState(pos).getCollisionShape(level, pos);
                if (!shape.isEmpty() && shape.toAabbs().stream()
                        .anyMatch(box -> box.move(pos).inflate(radius - 1e-6).contains(p))) return false;
            }
            return true;
        }
        Vec3 a = from;
        int steps = steps();
        for (int i = 1; i <= steps; i++) {
            Vec3 b = point((double) i / steps);
            if (!clearSection(level, start, end, a, b)) return false;
            a = b;
        }
        return true;
    }

    private boolean clearSection(Level level, BlockPos start, BlockPos end, Vec3 a, Vec3 b) {
        var min = BlockPos.containing(Math.min(a.x, b.x) - radius, Math.min(a.y, b.y) - radius,
                Math.min(a.z, b.z) - radius);
        var max = BlockPos.containing(Math.max(a.x, b.x) + radius, Math.max(a.y, b.y) + radius,
                Math.max(a.z, b.z) + radius);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            if (pos.equals(start) || pos.equals(end)) continue;
            if (!level.hasChunkAt(pos)) return false;
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            for (var box : shape.toAabbs()) {
                var expanded = box.move(pos).inflate(radius);
                if (expanded.contains(a) || expanded.contains(b) || expanded.clip(a, b).isPresent()) {
                    return false;
                }
            }
        }
        return true;
    }
}

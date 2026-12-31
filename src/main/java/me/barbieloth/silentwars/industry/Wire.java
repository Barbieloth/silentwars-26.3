package me.barbieloth.silentwars.industry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

// One immutable route shared by both terminals. Consecutive vertices define a segment.
// An unfinished route has only its source terminal, but its last vertex is still a real point.
public record Wire(long id, boolean overhead, int paid, BlockPos start,
                   Optional<BlockPos> end, List<Vec3> points, WireProfile profile, int tint,
                   boolean fromJoint, boolean toJoint, Cable cable) {
    public double resistance() { return length()*cable.rho/cable.area; }

    public Wire(long id, boolean overhead, int paid, BlockPos start, Optional<BlockPos> end,
                List<Vec3> points, WireProfile profile, int tint) {
        this(id,overhead,paid,start,end,points,profile,tint,false,false,Cable.COPPER);
    }

    boolean startsAt(GridNode n) {
        return fromJoint ? points.getFirst().equals(n.pin) : n.pin == null && start.equals(n.getBlockPos());
    }

    public Wire(long id, boolean overhead, int paid, BlockPos start, Optional<BlockPos> end,
                List<Vec3> points, WireProfile profile) {
        this(id, overhead, paid, start, end, points, profile, -1);
    }

    public static final int LIMIT = 24;
    public static final int MAX_POINTS = 33;
    public static final int SURFACE_LIMIT = 12;

    public static final Codec<Wire> CODEC = RecordCodecBuilder.<Wire>create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(Wire::id),
            Codec.BOOL.fieldOf("overhead").forGetter(Wire::overhead),
            Codec.intRange(0, 32).fieldOf("paid").forGetter(Wire::paid),
            BlockPos.CODEC.fieldOf("start").forGetter(Wire::start),
            BlockPos.CODEC.optionalFieldOf("end").forGetter(Wire::end),
            Vec3.CODEC.listOf(2, MAX_POINTS).fieldOf("points").forGetter(Wire::points),
            WireProfile.CODEC.optionalFieldOf("profile", WireProfile.DEFAULT).forGetter(Wire::profile),
            Codec.intRange(-1, 0xffffff).optionalFieldOf("tint", -1).forGetter(Wire::tint),
            Codec.BOOL.optionalFieldOf("from_joint",false).forGetter(Wire::fromJoint),
            Codec.BOOL.optionalFieldOf("to_joint",false).forGetter(Wire::toJoint),
            Cable.CODEC.optionalFieldOf("cable",Cable.COPPER).forGetter(Wire::cable)
    ).apply(i, Wire::new)).validate(w -> w.valid() ? DataResult.success(w)
            : DataResult.error(() -> "Invalid wire route " + w.id));

    public Wire {
        points = List.copyOf(points);
    }

    // The old format had a different 'other' field at each end. Ordering the nodes
    // gives the same route at both ends even when they load in different sessions.
    record Legacy(BlockPos other, Direction face, boolean clip, boolean overhead, int paid, long id) {
        static final Codec<Legacy> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("other").forGetter(Legacy::other),
                Direction.CODEC.fieldOf("face").forGetter(Legacy::face),
                Codec.BOOL.fieldOf("clip").forGetter(Legacy::clip),
                Codec.BOOL.fieldOf("overhead").forGetter(Legacy::overhead),
                Codec.intRange(0, 32).fieldOf("paid").forGetter(Legacy::paid),
                Codec.LONG.fieldOf("id").forGetter(Legacy::id)
        ).apply(i, Legacy::new));

        Wire upgrade(BlockPos pos, BlockState state) {
            Vec3 local = anchor(pos, state);
            Vec3 remote = anchor(other, face, clip);
            return pos.compareTo(other) < 0
                    ? new Wire(id, overhead, paid, pos, Optional.of(other), List.of(local, remote), WireProfile.DEFAULT)
                    : new Wire(id, overhead, paid, other, Optional.of(pos), List.of(remote, local), WireProfile.DEFAULT);
        }
    }

    public record Segment(Vec3 from, Vec3 to) {
        public double length() {
            return from.distanceTo(to);
        }
    }

    public int segmentCount() {
        return points.size() - 1;
    }

    public Segment segment(int index) {
        return new Segment(points.get(index), points.get(index + 1));
    }

    public WireCurve curve(int index) {
        var s = segment(index);
        return new WireCurve(s.from, s.to, overhead, profile);
    }

    public double length() {
        if (overhead) return curve(0).length();
        double length = 0;
        for (int i = 0; i < segmentCount(); i++) {
            length += segment(i).length();
        }
        return length;
    }

    public boolean open() {
        return end.isEmpty();
    }

    public Vec3 endpoint() {
        return points.getLast();
    }

    public BlockPos other(BlockPos pos) {
        return start.equals(pos) ? end.orElse(null) : start;
    }

    boolean valid() {
        if (open() && toJoint || overhead && (fromJoint || toJoint)) return false;
        if (points.size() < 2 || points.size() > MAX_POINTS || overhead && (open() || segmentCount() != 1)
                || !BlockPos.containing(points.getFirst()).equals(start)) {
            return false;
        }
        if (end.isPresent()) {
            var target = end.get();
            int limit = overhead ? LIMIT : SURFACE_LIMIT;
            if (target.equals(start) && !fromJoint && !toJoint || points.getFirst().equals(endpoint()) || !BlockPos.containing(endpoint()).equals(target)
                    || start.distSqr(target) > limit * limit) {
                return false;
            }
        }
        for (int i = 0; i < segmentCount(); i++) {
            if (!(segment(i).length() >= 0.001)) {
                return false;
            }
        }
        // Direct legacy runs used block distance. Offset clips can add a fraction of a block.
        if (overhead) return segment(0).length() <= LIMIT + 2;
        return length() <= (!open() && segmentCount() == 1 ? SURFACE_LIMIT + 2 : SURFACE_LIMIT);
    }

    boolean loaded(Level level) {
        for (int i = 0; i < segmentCount(); i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            double r = overhead ? profile.radius() : 0.034;
            var low = BlockPos.containing(Math.min(a.x, b.x) - r, Math.min(a.y, b.y), Math.min(a.z, b.z) - r);
            var high = BlockPos.containing(Math.max(a.x, b.x) + r, Math.max(a.y, b.y), Math.max(a.z, b.z) + r);
            if (!level.hasChunksAt(low, high)) {
                return false;
            }
        }
        return true;
    }

    boolean unobstructed(Level level) {
        for (int i = 0; i < segmentCount(); i++) {
            if (!curve(i).clear(level, fromJoint ? null : start, toJoint ? null : end.orElse(null))) {
                return false;
            }
        }
        return true;
    }

    public static Vec3 surfacePoint(Vec3 hit, Direction face) {
        // Cable centres sit half a pixel out from the face, so square insulation lies flush.
        Vec3 p = hit.add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(1e-6));
        return Vec3.atCenterOf(BlockPos.containing(p.scale(16))).scale(1./16);
    }

    public static Direction face(BlockState state) {
        return state.hasProperty(GridBlock.FACING) ? state.getValue(GridBlock.FACING) : Direction.UP;
    }

    public static Vec3 anchor(BlockPos pos, BlockState state) {
        return anchor(pos, face(state), state.hasProperty(GridBlock.FACING));
    }

    private static Vec3 anchor(BlockPos pos, Direction face, boolean clip) {
        if (!clip) {
            return Vec3.atCenterOf(pos).add(0, 0.48, 0);
        }
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(-0.28));
    }

}

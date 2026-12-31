package me.barbieloth.silentwars.industry;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import static me.barbieloth.silentwars.industry.Industry.Device;

public final class Terminals {

    public static int count(Device device) {
        return switch (device) {
            case WIRE_CLIP -> 2;
            case SPLICE -> 1;
            default -> GridGeometry.pins(device.name()).length;
        };
    }

    // The client can receive the splice block before its routes, or lose the last
    // route before the block is removed. Neither state exposes a usable contact.
    public static boolean ready(GridNode node) {
        return node.pin != null || node.device() != Device.SPLICE || !node.links.wires.isEmpty();
    }

    public static Vec3 contact(GridNode node, Wire wire) {
        return wire.startsAt(node) ? wire.points().getFirst() : wire.endpoint();
    }

    public static Vec3 point(GridNode node, int index) {
        if (node.pin != null) return node.pin;
        var state = node.getBlockState();
        var pos = node.getBlockPos();
        if (node.device() == Device.SPLICE) {
            return ready(node) ? contact(node, node.links.wires.getFirst()) : Vec3.atCenterOf(pos);
        }
        if (node.device() == Device.WIRE_CLIP) {
            var axis = Wire.face(state).getAxis() == Direction.Axis.X ? Vec3.Z_AXIS : Vec3.X_AXIS;
            return Wire.anchor(pos,state).add(axis.scale(index == 0 ? -.09375 : .09375));
        }
        var pin = GridGeometry.pins(node.device().name())[index];
        var dir = state.hasProperty(StationFrame.FRONT) ? state.getValue(StationFrame.FRONT) : Direction.NORTH;
        return Vec3.atLowerCornerOf(pos).add(StationFrame.rotate(pin,dir));
    }

    static int lane(GridNode node, Wire wire) {
        if (!node.device().isolatedPairs()) return 0;
        int index = aimed(node,contact(node,wire));
        return index < 0 ? -1 : index / 2;
    }

    public static boolean available(GridNode node, int index) {
        if (!ready(node) || index < 0 || index >= count(node.device())) return false;
        if (node.device() == Device.SPLICE) return node.links.wires.size() < 4;
        Vec3 p = point(node,index);
        return node.links.wires.size() < count(node.device())
                && node.links.wires.stream().noneMatch(w -> contact(node,w).distanceToSqr(p) < .01);
    }

    public static int aimed(GridNode node, Vec3 hit) {
        if (!ready(node)) return -1;
        double min = .145 * .145;
        int selected = -1;
        for (int i = 0; i < count(node.device()); i++) {
            double d = point(node, i).distanceToSqr(hit);
            if (d < min) {
                selected = i;
                min = d;
            }
        }
        return selected;
    }

    // These roles describe existing electrical behaviour. Paired conductors are reversible.
    public static String role(Device device) {
        return switch (device) {
            case GENERATOR, SOLAR_PANEL -> "output";
            case CRUSHER, ELECTRIC_FURNACE, WAFER_CUTTER, INDUSTRIAL_LAMP -> "input";
            case GRID_PORT, BATTERY_BANK -> "bidirectional";
            default -> "through";
        };
    }

    public static int choose(GridNode node, Vec3 hit) {
        int aimed = aimed(node, hit);
        if (aimed >= 0) return aimed;
        for (int i = 0; i < count(node.device()); i++) {
            if (available(node, i)) return i;
        }
        return 0;
    }
}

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

    public static boolean panel(Device device) {
        return switch (device) {
            case GENERATOR, SOLAR_PANEL, BATTERY_BANK, GRID_PORT, CRUSHER, ELECTRIC_FURNACE, WAFER_CUTTER,
                    DISCONNECT, INDUSTRIAL_LAMP, JUNCTION, CONTACTOR, SIGNAL_RELAY, CIRCUIT_BREAKER,
                    AMMETER, VOLTMETER, WATTMETER, GRAPH_PLOTTER, CREATIVE_VOLTAGE_SOURCE, ELECTRONICS_ASSEMBLER, BOARD_TESTER, THERMAL_GENERATOR, GROUND_ROD, GRID_TRANSFORMER, ANALOG_BOARD_SOCKET -> true;
            default -> false;
        };
    }

    public static boolean polarizedPanel(Device device) {
        return panel(device) && device!=Device.JUNCTION && device!=Device.GROUND_ROD && device!=Device.GRID_TRANSFORMER;
    }

    private static boolean widePanel(Device device) {
        return switch (device) {
            case GENERATOR, SOLAR_PANEL, BATTERY_BANK, GRID_PORT, CRUSHER, ELECTRIC_FURNACE,
                    WAFER_CUTTER, INDUSTRIAL_LAMP -> true;
            default -> false;
        };
    }

    // Version 1.1.0 saved absolute contact positions instead of port numbers.
    private static final int[][] LEGACY = {{8,8},{3,8},{13,8},{8,3},{8,13},{3,3},{13,3},{13,13}};

    public static Vec3 contact(GridNode node, Wire wire) {
        var p=wire.startsAt(node) ? wire.points().getFirst() : wire.endpoint();
        var device=node.device();
        if (panel(device)) {
            var local=p.subtract(Vec3.atLowerCornerOf(node.getBlockPos()));
            boolean wide=widePanel(device);
            if (Math.abs(local.y-.98)<1e-5) {
                int oldCount=wide ? 4 : count(device);
                for (int i=0;i<oldCount;i++) {
                    if (Math.abs(local.x-LEGACY[i][0]/16.)<1e-5 && Math.abs(local.z-LEGACY[i][1]/16.)<1e-5)
                        return point(node,wide ? (i<2 ? 0 : 1) : i);
                }
            } else {
                // Saved face contacts keep their wire routes and reserve the nearest remaining socket.
                if (wide && oldFaceContact(node,local,10)) return point(node,1);
                if ((wide && oldFaceContact(node,local,2)) || (device==Device.GRAPH_PLOTTER && oldFaceContact(node,local,8)))
                    return point(node,0);
            }
        }
        return p;
    }

    private static boolean oldFaceContact(GridNode node,Vec3 local,int x) {
        return local.distanceToSqr(StationFrame.rotate(new Vec3(x/16.,3.5/16.,.5/16.),facing(node)))<1e-10;
    }

    private static Direction facing(GridNode node) {
        var state=node.getBlockState();
        return state.hasProperty(StationFrame.FRONT) ? state.getValue(StationFrame.FRONT) : Direction.NORTH;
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
        return Vec3.atLowerCornerOf(pos).add(StationFrame.rotate(pin,facing(node)));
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
            case GENERATOR, SOLAR_PANEL, CREATIVE_VOLTAGE_SOURCE -> "output";
            case CRUSHER, ELECTRIC_FURNACE, WAFER_CUTTER, INDUSTRIAL_LAMP, GRAPH_PLOTTER -> "input";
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

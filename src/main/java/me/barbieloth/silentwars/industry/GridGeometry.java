package me.barbieloth.silentwars.industry;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.*;

final class GridGeometry {
    private record Layout(boolean oriented, Vec3[] pins, EnumMap<Direction,VoxelShape> shapes) {}
    private static final Map<String,Layout> DATA = new HashMap<>();
    static { GridLayouts.load(); }

    private static Vec3 point(double[] p,int offset) {
        return new Vec3(p[offset]/16,p[offset+1]/16,p[offset+2]/16);
    }

    static void register(String id, boolean oriented, double[][] pins, double[][] boxes) {
        var shapes = new EnumMap<Direction,VoxelShape>(Direction.class);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (!oriented && dir != Direction.NORTH) continue;
            var shape = Shapes.empty();
            for (var box : boxes) {
                var a = StationFrame.rotate(point(box,0),dir);
                var b = StationFrame.rotate(point(box,3),dir);
                shape = Shapes.or(shape,Shapes.box(Math.min(a.x,b.x),a.y,Math.min(a.z,b.z),
                        Math.max(a.x,b.x),b.y,Math.max(a.z,b.z)));
            }
            shapes.put(dir,shape);
        }
        DATA.put(id,new Layout(oriented,Arrays.stream(pins).map(p -> point(p,0)).toArray(Vec3[]::new),shapes));
    }

    static boolean rotates(String id) {
        var layout = DATA.get(id);
        return layout != null && layout.oriented;
    }

    static Vec3[] pins(String id) {
        return DATA.get(id.toLowerCase(Locale.ROOT)).pins;
    }

    static VoxelShape shape(String id, Direction dir) {
        return DATA.get(id.toLowerCase(Locale.ROOT)).shapes.get(dir);
    }
}

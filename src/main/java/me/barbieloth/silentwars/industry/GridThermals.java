package me.barbieloth.silentwars.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;

final class GridThermals {
    static final double AMBIENT=20;
    static final double TRIP=140, RESET=90, BURN=175;
    private static final double STEP=GridNetwork.INTERVAL/20.;

    static double step(double current,double watts,double mass,double cooling,double seconds) {
        if (seconds<=0) return current;
        double equilibrium=AMBIENT+watts/cooling;
        return Math.clamp(equilibrium+(current-equilibrium)*Math.exp(-cooling*seconds/mass),AMBIENT,1000);
    }

    static double machine(Level level,BlockPos pos,double temperature,double watts) {
        double cooling=1.2;
        for (Direction direction:Direction.values()) {
            var neighbor=pos.relative(direction);
            if (!level.hasChunkAt(neighbor)) continue;
            var state=level.getBlockState(neighbor);
            if (state.getFluidState().is(FluidTags.WATER)) cooling+=2;
            if (state.getBlock() instanceof StationFrame frame && frame.matches("grid_cooling_fan")
                    && state.getValue(StationFrame.FRONT)==direction.getOpposite()
                    && level.hasNeighborSignal(neighbor)) cooling+=7;
        }
        return step(temperature,watts,20,cooling,STEP);
    }

    private GridThermals() {}
}

package me.barbieloth.silentwars.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public final class ThermalGenerator {
    static final int ENERGY_PER_PASS = 400;

    public enum Part {
        COMBUSTOR("generator_combustor",1,0),
        ALTERNATOR("generator_alternator",2,0),
        RADIATOR("generator_radiator",2,1);

        public final String id;
        public final int behind;
        public final int above;

        Part(String id,int behind,int above) {
            this.id=id;
            this.behind=behind;
            this.above=above;
        }

        public int bit() { return 1<<ordinal(); }

        public BlockPos position(BlockPos controller,Direction front) {
            return controller.relative(front.getOpposite(),behind).above(above);
        }
    }

    private static final Part[] PARTS = Part.values();
    public static final int COMPLETE = (1<<PARTS.length)-1;

    // The layout and owner follow from each block's position and facing. No claims are stored.
    static int structure(Level level,BlockPos controller,Direction front) {
        int mask=0;
        for (Part part:PARTS) {
            BlockPos pos=part.position(controller,front);
            if (!level.hasChunkAt(pos)) continue;
            var state=level.getBlockState(pos);
            if (state.getBlock() instanceof StationFrame frame && frame.matches(part.id)
                    && state.getValue(StationFrame.FRONT)==front) {
                mask|=part.bit();
            }
        }
        return mask;
    }

    private ThermalGenerator() {}
}

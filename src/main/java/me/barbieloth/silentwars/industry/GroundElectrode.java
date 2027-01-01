package me.barbieloth.silentwars.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.HashSet;

final class GroundElectrode {
    private static final TagKey<Block> CONDUCTIVE=TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("silentwars","conductive_ground"));
    private static final Direction[] SIDES=Direction.values();

    static double resistance(Level level,BlockPos rod) {
        BlockPos origin=rod.below();
        var queue=new ArrayDeque<BlockPos>();
        var seen=new HashSet<BlockPos>();
        queue.add(origin);
        seen.add(origin);
        int solid=0, conductive=0;
        while (!queue.isEmpty()) {
            var pos=queue.removeFirst();
            if (!level.hasChunkAt(pos)) continue;
            var state=level.getBlockState(pos);
            if (state.is(CONDUCTIVE)) conductive++;
            else if (solid<10 && state.isRedstoneConductor(level,pos)) solid++;
            else continue;
            if (solid>=10 && conductive>=64) break;
            for (Direction side:SIDES) {
                var next=pos.relative(side);
                if (next.distManhattan(origin)<10 && seen.add(next)) queue.addLast(next);
            }
        }
        return solid<10 ? Double.POSITIVE_INFINITY : 5000-(4999./64)*Math.min(conductive,64);
    }

    private GroundElectrode() {}
}

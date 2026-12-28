package me.barbieloth.silentwars.blocks;

import me.barbieloth.silentwars.service.TowerService;
import me.barbieloth.silentwars.tower.TowerData;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RadioTowerBlock extends Block {

    private final boolean antenna;

    public RadioTowerBlock(
            Properties properties,
            boolean antenna
    ) {
        super(properties);

        this.antenna = antenna;
    }

    @Override
    protected void onPlace(
            BlockState state,
            Level level,
            BlockPos pos,
            BlockState oldState,
            boolean movedByPiston
    ) {
        super.onPlace(
                state,
                level,
                pos,
                oldState,
                movedByPiston
        );

        if (!(level instanceof ServerLevel serverLevel)
                || oldState.is(this)) {
            return;
        }

        if (antenna) {

            TowerService.register(serverLevel, pos);

        } else {

            TowerService.mastChanged(serverLevel, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(
            BlockState state,
            ServerLevel level,
            BlockPos pos,
            boolean movedByPiston
    ) {
        super.affectNeighborsAfterRemoval(
                state,
                level,
                pos,
                movedByPiston
        );

        if (level.getBlockState(pos).is(this)) {
            return;
        }

        if (antenna) {

            TowerService.unregister(level, pos);

        } else {

            TowerService.mastChanged(level, pos);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (!antenna) {
            return InteractionResult.PASS;
        }

        if (level instanceof ServerLevel serverLevel) {

            int height = TowerService.getMastHeight(
                    serverLevel,
                    pos
            );

            int range = (int) TowerData.rangeForHeight(height);

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.tower_info",
                            height,
                            range
                    )
            );
        }

        return InteractionResult.SUCCESS;
    }
    private static final VoxelShape MAST_SHAPE =
            Block.box(2, 0, 2, 14, 16, 14);

    private static final VoxelShape ANTENNA_SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 12.5, 14),
            Block.box(0, 12.5, 0, 16, 16, 3.6),
            Block.box(0, 12.5, 12.4, 16, 16, 16),
            Block.box(0, 12.5, 3.6, 3.6, 16, 12.4),
            Block.box(12.4, 12.5, 3.6, 16, 16, 12.4),
            Block.box(4, 3, 13, 12, 12, 16)
    );

    @Override
    protected VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context
    ) {
        return antenna
                ? ANTENNA_SHAPE
                : MAST_SHAPE;
    }
}
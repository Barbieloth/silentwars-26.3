package me.barbieloth.silentwars.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TowerPlatformBlock extends Block {

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 3, 13),
            Block.box(0.5, 3, 0.5, 15.5, 4.5, 15.5),
            Block.box(5, 4.5, 5, 11, 8, 11)
    );

    private final int antennaSlots;

    public TowerPlatformBlock(
            Properties properties,
            int antennaSlots
    ) {
        super(properties);

        this.antennaSlots = antennaSlots;
    }

    public int getAntennaSlots() {
        return antennaSlots;
    }

    @Override
    protected VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context
    ) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (!level.isClientSide()) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.platform_empty",
                            antennaSlots
                    )
            );
        }

        return InteractionResult.SUCCESS;
    }
}
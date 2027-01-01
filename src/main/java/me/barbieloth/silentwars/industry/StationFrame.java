package me.barbieloth.silentwars.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class StationFrame extends Block {
    static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction> FRONT =
            BlockStateProperties.HORIZONTAL_FACING;
    private final String id;

    StationFrame(Properties properties, String id) {
        super(properties);
        this.id = id;
        registerDefaultState(defaultBlockState().setValue(FRONT, Direction.NORTH));
    }

    boolean matches(String model) { return id.equals(model); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(FRONT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FRONT, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GridGeometry.shape(id,state.getValue(FRONT));
    }

    static Vec3 rotate(Vec3 pin, Direction direction) {
        return switch (direction) {
            case EAST -> new Vec3(1-pin.z,pin.y,pin.x);
            case SOUTH -> new Vec3(1-pin.x,pin.y,1-pin.z);
            case WEST -> new Vec3(pin.z,pin.y,1-pin.x);
            default -> pin;
        };
    }
}

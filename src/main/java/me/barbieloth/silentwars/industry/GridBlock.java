package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

import static me.barbieloth.silentwars.industry.Industry.Device;

public class GridBlock extends Block implements EntityBlock {
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty LIT = BlockStateProperties.LIT;
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final Map<Direction, VoxelShape> CLIP = Shapes.rotateAll(box(5, 5, 10, 11, 11, 16));
    private final VoxelShape housing;
    final Device device;

    public static final class Clip extends GridBlock {
        public Clip(Properties properties) {
            super(properties, Device.WIRE_CLIP);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getClickedFace());
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            Direction dir = state.getValue(FACING);
            return canSupportCenter(level, pos.relative(dir.getOpposite()), dir);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                         Direction side, BlockPos neighbor, BlockState next, RandomSource random) {
            return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
        }
    }

    static final class Oriented extends GridBlock {
        Oriented(Properties properties, Device device) {
            super(properties,device);
            registerDefaultState(defaultBlockState().setValue(StationFrame.FRONT, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(StationFrame.FRONT);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(StationFrame.FRONT, context.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            var model = state.getValue(LIT) && (device == Device.TRIPLE_SWITCH || Terminals.panel(device))
                    ? device.name()+"_on" : device.name();
            return GridGeometry.shape(model,state.getValue(StationFrame.FRONT));
        }
    }

    public GridBlock(Properties properties, Device device) {
        super(properties);
        this.device = device;
        housing = device == Device.SPLICE || device == Device.WIRE_CLIP ? Shapes.empty() :
                GridGeometry.shape(device.name(),Direction.NORTH);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return device == Device.WIRE_CLIP ? CLIP.get(state.getValue(FACING)) : housing;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GridNode(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != ModBlockEntities.GRID.get() ? null
                : (world, pos, current, entity) -> ((GridNode) entity).tick();
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                           Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof GridNode node) {
            if (Terminals.aimed(node,hit.getLocation()) < 0 && WireEdit.interact(player,stack)) {
                return InteractionResult.SUCCESS;
            }
            if (player instanceof ServerPlayer owner) node.use(owner, stack, hit.getLocation());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer owner && level.getBlockEntity(pos) instanceof GridNode node) {
            node.use(owner, ItemStack.EMPTY, hit.getLocation());
        }
        return InteractionResult.SUCCESS;
    }
}

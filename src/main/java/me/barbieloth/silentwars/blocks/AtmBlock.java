package me.barbieloth.silentwars.blocks;

import me.barbieloth.silentwars.items.BankCardItem;
import me.barbieloth.silentwars.menu.MoneyMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

public class AtmBlock extends Block {

    public static final EnumProperty<Direction> FACING =
            BlockStateProperties.HORIZONTAL_FACING;

    public static final EnumProperty<DoubleBlockHalf> HALF =
            BlockStateProperties.DOUBLE_BLOCK_HALF;

    private static final Map<Direction, VoxelShape> LOWER_SHAPES =
            createShapes(false);

    private static final Map<Direction, VoxelShape> UPPER_SHAPES =
            createShapes(true);

    public AtmBlock(Properties properties) {
        super(properties);

        registerDefaultState(
                stateDefinition.any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(HALF, DoubleBlockHalf.LOWER)
        );
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> builder
    ) {
        builder.add(FACING, HALF);
    }

    @Override
    public BlockState getStateForPlacement(
            BlockPlaceContext context
    ) {

        Level level = context.getLevel();
        BlockPos upperPos = context.getClickedPos().above();

        if (level.isOutsideBuildHeight(upperPos)
                || !level.getBlockState(upperPos).isAir()) {
            return null;
        }

        BlockState state = defaultBlockState()
                .setValue(
                        FACING,
                        context.getHorizontalDirection().getOpposite()
                )
                .setValue(HALF, DoubleBlockHalf.LOWER);

        if (!level.isUnobstructed(
                state.setValue(HALF, DoubleBlockHalf.UPPER),
                upperPos,
                CollisionContext.empty()
        )) {
            return null;
        }

        return state;
    }

    @Override
    public void setPlacedBy(
            Level level,
            BlockPos pos,
            BlockState state,
            LivingEntity placer,
            ItemStack stack
    ) {
        super.setPlacedBy(level, pos, state, placer, stack);

        if (!(level instanceof ServerLevel serverLevel)
                || state.getValue(HALF) != DoubleBlockHalf.LOWER) {
            return;
        }

        BlockPos upperPos = pos.above();

        if (!serverLevel.getBlockState(upperPos).isAir()
                || !serverLevel.setBlock(
                upperPos,
                state.setValue(HALF, DoubleBlockHalf.UPPER),
                Block.UPDATE_ALL
        )) {

            if (serverLevel.removeBlock(pos, false)
                    && placer instanceof ServerPlayer player
                    && !player.isCreative()) {

                Block.popResource(
                        serverLevel,
                        pos,
                        new ItemStack(this)
                );
            }
        }
    }

    public static BlockPos getLowerPos(
            BlockPos pos,
            BlockState state
    ) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER
                ? pos.below()
                : pos;
    }

    public static boolean isComplete(
            LevelReader level,
            BlockPos lowerPos
    ) {

        if (!level.hasChunkAt(lowerPos)
                || level.isOutsideBuildHeight(lowerPos.above())) {
            return false;
        }

        BlockState lower = level.getBlockState(lowerPos);
        BlockState upper = level.getBlockState(lowerPos.above());

        return lower.getBlock() instanceof AtmBlock
                && lower.getValue(HALF) == DoubleBlockHalf.LOWER
                && upper.is(lower.getBlock())
                && upper.getValue(HALF) == DoubleBlockHalf.UPPER
                && upper.getValue(FACING) == lower.getValue(FACING);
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

        BlockPos otherPos =
                state.getValue(HALF) == DoubleBlockHalf.LOWER
                        ? pos.above()
                        : pos.below();

        BlockState other = level.getBlockState(otherPos);

        if (other.is(this)
                && other.getValue(HALF) != state.getValue(HALF)
                && other.getValue(FACING) == state.getValue(FACING)) {

            level.removeBlock(otherPos, false);
        }
    }

    @Override
    protected VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context
    ) {
        Direction facing = state.getValue(FACING);

        return state.getValue(HALF) == DoubleBlockHalf.LOWER
                ? LOWER_SHAPES.get(facing)
                : UPPER_SHAPES.get(facing);
    }

    private static Map<Direction, VoxelShape> createShapes(
            boolean upper
    ) {

        Map<Direction, VoxelShape> shapes =
                new EnumMap<>(Direction.class);

        for (Direction direction : Direction.Plane.HORIZONTAL) {

            VoxelShape shape;

            if (upper) {

                shape = Shapes.or(
                        rotatedBox(direction, 1, 0, 3, 15, 15, 15),
                        rotatedBox(direction, 0.5, 15, 2, 15.5, 16, 15.5),
                        rotatedBox(direction, 2, 0, 0.5, 14, 3, 3),
                        rotatedBox(direction, 2, 4, 2, 14, 13, 3)
                );

            } else {

                shape = Shapes.or(
                        rotatedBox(direction, 0, 0, 1, 16, 1.5, 16),
                        rotatedBox(direction, 1, 1.5, 3, 15, 16, 15),
                        rotatedBox(direction, 2, 2.25, 2.125, 14, 9.75, 3),
                        rotatedBox(direction, 2, 10, 2, 14, 14, 3),
                        rotatedBox(direction, 1, 14.5, 2.75, 15, 15.5, 3)
                );
            }

            shapes.put(direction, shape);
        }

        return shapes;
    }

    private static VoxelShape rotatedBox(
            Direction direction,
            double x1,
            double y1,
            double z1,
            double x2,
            double y2,
            double z2
    ) {

        return switch (direction) {

            case EAST -> Block.box(
                    16 - z2, y1, x1,
                    16 - z1, y2, x2
            );

            case SOUTH -> Block.box(
                    16 - x2, y1, 16 - z2,
                    16 - x1, y2, 16 - z1
            );

            case WEST -> Block.box(
                    z1, y1, 16 - x2,
                    z2, y2, 16 - x1
            );

            default -> Block.box(
                    x1, y1, z1,
                    x2, y2, z2
            );
        };
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {

        if (hand == InteractionHand.MAIN_HAND
                && stack.getItem() instanceof BankCardItem) {

            if (player instanceof ServerPlayer serverPlayer) {

                BlockPos lowerPos = getLowerPos(pos, state);

                if (!isComplete(level, lowerPos)) {

                    player.sendOverlayMessage(
                            Component.translatable(
                                    "money.silentwars.atm_incomplete"
                            )
                    );

                    return InteractionResult.SUCCESS;
                }

                if (BankCardItem.activate(serverPlayer, stack)) {

                    MoneyMenu.openAtm(
                            serverPlayer,
                            lowerPos
                    );

                } else {

                    player.sendOverlayMessage(
                            Component.translatable(
                                    "money.silentwars.card_invalid"
                            )
                    );
                }
            }

            return InteractionResult.SUCCESS;
        }

        return super.useItemOn(
                stack,
                state,
                level,
                pos,
                player,
                hand,
                hitResult
        );
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {

        if (player instanceof ServerPlayer) {

            player.sendOverlayMessage(
                    Component.translatable(
                            isComplete(level, getLowerPos(pos, state))
                                    ? "money.silentwars.card_required"
                                    : "money.silentwars.atm_incomplete"
                    )
            );
        }

        return InteractionResult.SUCCESS;
    }
}
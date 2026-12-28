package me.barbieloth.silentwars.blocks;

import me.barbieloth.silentwars.blockentity.MomoInactiveBlockEntity;
import me.barbieloth.silentwars.menu.MomoActivationMenu;
import me.barbieloth.silentwars.momo.MomoStoredData;
import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MomoInactiveBlock extends Block implements EntityBlock {

    public static final EnumProperty<Direction> FACING =
            BlockStateProperties.HORIZONTAL_FACING;

    public static final EnumProperty<DoubleBlockHalf> HALF =
            BlockStateProperties.DOUBLE_BLOCK_HALF;

    private static final VoxelShape LOWER_SHAPE =
            Block.box(
                    1.2, 0, 1.2,
                    14.8, 16, 14.8
            );

    private static final VoxelShape UPPER_SHAPE =
            Block.box(
                    1.2, 0, 1.2,
                    14.8, 13.6, 14.8
            );

    public MomoInactiveBlock(Properties properties) {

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

        BlockState state = defaultBlockState()
                .setValue(
                        FACING,
                        context.getHorizontalDirection()
                                .getOpposite()
                )
                .setValue(
                        HALF,
                        DoubleBlockHalf.LOWER
                );

        if (level.isOutsideBuildHeight(upperPos)
                || !level.getBlockState(upperPos).isAir()
                || !level.isUnobstructed(
                state.setValue(
                        HALF,
                        DoubleBlockHalf.UPPER
                ),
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

        super.setPlacedBy(
                level,
                pos,
                state,
                placer,
                stack
        );

        if (!(level instanceof ServerLevel serverLevel)
                || state.getValue(HALF) != DoubleBlockHalf.LOWER) {

            return;
        }

        if (ensureUpper(serverLevel, pos, state)) {
            return;
        }

        ItemStack replacement = new ItemStack(this);

        MomoStoredData data = stack.get(
                ModComponents.MOMO_STORED_DATA.get()
        );

        if (serverLevel.getBlockEntity(pos)
                instanceof MomoInactiveBlockEntity inactive
                && inactive.getStoredData() != null) {

            data = inactive.getStoredData();
        }

        if (data != null) {

            replacement.set(
                    ModComponents.MOMO_STORED_DATA.get(),
                    data
            );
        }

        if (serverLevel.removeBlock(pos, false)
                && placer instanceof ServerPlayer player
                && !player.isCreative()) {

            Block.popResource(
                    serverLevel,
                    pos,
                    replacement
            );
        }
    }

    public static boolean ensureUpper(
            ServerLevel level,
            BlockPos pos,
            BlockState state
    ) {

        if (isComplete(level, pos)) {
            return true;
        }

        BlockPos upperPos = pos.above();

        if (level.isOutsideBuildHeight(upperPos)
                || !level.getBlockState(upperPos).isAir()) {

            return false;
        }

        return level.setBlock(
                upperPos,
                state.setValue(
                        HALF,
                        DoubleBlockHalf.UPPER
                ),
                Block.UPDATE_ALL
        ) && isComplete(level, pos);
    }

    public static boolean canPlaceAt(
            LevelReader level,
            BlockPos pos
    ) {

        return !level.isOutsideBuildHeight(pos)
                && !level.isOutsideBuildHeight(pos.above())
                && level.hasChunkAt(pos)
                && level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir();
    }

    public static MomoInactiveBlockEntity placeFull(
            ServerLevel level,
            BlockPos pos,
            BlockState state
    ) {

        if (!canPlaceAt(level, pos)) {
            return null;
        }

        BlockState lower = state.setValue(
                HALF,
                DoubleBlockHalf.LOWER
        );

        if (!level.setBlock(
                pos,
                lower,
                Block.UPDATE_ALL
        )) {

            return null;
        }

        if (!ensureUpper(level, pos, lower)
                || !(level.getBlockEntity(pos)
                instanceof MomoInactiveBlockEntity inactive)) {

            level.removeBlock(pos, false);

            return null;
        }

        return inactive;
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
            BlockPos pos
    ) {

        if (!level.hasChunkAt(pos)
                || level.isOutsideBuildHeight(pos.above())) {

            return false;
        }

        BlockState lower = level.getBlockState(pos);
        BlockState upper = level.getBlockState(pos.above());

        return lower.getBlock() instanceof MomoInactiveBlock
                && lower.getValue(HALF) == DoubleBlockHalf.LOWER
                && upper.is(lower.getBlock())
                && upper.getValue(HALF) == DoubleBlockHalf.UPPER
                && upper.getValue(FACING) == lower.getValue(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(
            BlockPos pos,
            BlockState state
    ) {

        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            return null;
        }

        return new MomoInactiveBlockEntity(
                pos,
                state
        );
    }

    @Override
    protected VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context
    ) {

        return state.getValue(HALF) == DoubleBlockHalf.UPPER
                ? UPPER_SHAPE
                : LOWER_SHAPE;
    }

    @Override
    public BlockState playerWillDestroy(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player
    ) {

        BlockState result = super.playerWillDestroy(
                level,
                pos,
                state,
                player
        );

        if (level instanceof ServerLevel serverLevel
                && player.isCreative()
                && state.getValue(HALF) == DoubleBlockHalf.UPPER
                && isComplete(serverLevel, pos.below())) {

            serverLevel.removeBlock(
                    pos.below(),
                    false
            );
        }

        return result;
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

        boolean upper =
                state.getValue(HALF) == DoubleBlockHalf.UPPER;

        BlockPos otherPos = upper
                ? pos.below()
                : pos.above();

        BlockState other = level.getBlockState(otherPos);

        if (!other.is(this)
                || other.getValue(HALF) == state.getValue(HALF)
                || other.getValue(FACING) != state.getValue(FACING)) {

            return;
        }

        if (upper) {

            level.destroyBlock(otherPos, true);

        } else {

            level.removeBlock(otherPos, false);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {

        if (player instanceof ServerPlayer serverPlayer
                && level instanceof ServerLevel serverLevel) {

            BlockPos lowerPos = getLowerPos(
                    pos,
                    state
            );

            if (level.getBlockEntity(lowerPos)
                    instanceof MomoInactiveBlockEntity momo) {

                if (!isComplete(level, lowerPos)) {

                    BlockState lowerState =
                            level.getBlockState(lowerPos);

                    BlockPos upperPos = lowerPos.above();

                    if (!level.isUnobstructed(
                            lowerState.setValue(
                                    HALF,
                                    DoubleBlockHalf.UPPER
                            ),
                            upperPos,
                            CollisionContext.empty()
                    ) || !ensureUpper(
                            serverLevel,
                            lowerPos,
                            lowerState
                    )) {

                        player.sendOverlayMessage(
                                Component.translatable(
                                        "message.silentwars.momo_blocked"
                                )
                        );

                        return InteractionResult.SUCCESS;
                    }
                }

                MomoActivationMenu.open(
                        serverPlayer,
                        momo
                );
            }
        }

        return InteractionResult.SUCCESS;
    }
}
package me.barbieloth.silentwars.blocks;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import me.barbieloth.silentwars.registry.ModBlocks;
import net.minecraft.world.phys.shapes.Shapes;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MomoServiceBedBlock extends Block {

    public static final EnumProperty<Direction> FACING =
            BlockStateProperties.HORIZONTAL_FACING;

    private final boolean end;

    private static final VoxelShape FOOT_SHAPE =
            Block.box(
                    0, 0, 0,
                    16, 8, 16
            );

    public MomoServiceBedBlock(
            Properties properties,
            boolean end
    ) {

        super(properties);

        this.end = end;

        registerDefaultState(
                stateDefinition.any()
                        .setValue(FACING, Direction.NORTH)
        );
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> builder
    ) {

        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(
            BlockPlaceContext context
    ) {

        if (end) {
            return null;
        }

        Level level = context.getLevel();

        Direction facing =
                context.getHorizontalDirection().getOpposite();

        BlockPos other = context.getClickedPos()
                .relative(facing.getOpposite());

        BlockState second =
                ModBlocks.MOMO_SERVICE_BED_END.get()
                        .defaultBlockState()
                        .setValue(FACING, facing);

        if (!level.hasChunkAt(other)
                || level.isOutsideBuildHeight(other)
                || !level.getBlockState(other).isAir()
                || !level.isUnobstructed(
                second,
                other,
                CollisionContext.empty()
        )) {

            return null;
        }

        return defaultBlockState()
                .setValue(FACING, facing);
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

        if (!(level instanceof ServerLevel server)
                || end) {

            return;
        }

        Direction facing = state.getValue(FACING);

        BlockPos other = pos.relative(
                facing.getOpposite()
        );

        if (!server.getBlockState(other).isAir()
                || !server.setBlock(
                other,
                ModBlocks.MOMO_SERVICE_BED_END.get()
                        .defaultBlockState()
                        .setValue(FACING, facing),
                Block.UPDATE_ALL
        )) {

            if (server.removeBlock(pos, false)
                    && placer instanceof ServerPlayer player
                    && !player.isCreative()) {

                Block.popResource(
                        server,
                        pos,
                        new ItemStack(this)
                );
            }
        }
    }

    public static boolean isComplete(
            LevelReader level,
            BlockPos head
    ) {

        if (!level.hasChunkAt(head)) {
            return false;
        }

        BlockState first = level.getBlockState(head);

        if (!first.is(ModBlocks.MOMO_SERVICE_BED.get())) {
            return false;
        }

        Direction facing = first.getValue(FACING);

        BlockPos foot = head.relative(
                facing.getOpposite()
        );

        if (!level.hasChunkAt(foot)) {
            return false;
        }

        BlockState second = level.getBlockState(foot);

        return second.is(
                ModBlocks.MOMO_SERVICE_BED_END.get()
        ) && second.getValue(FACING) == facing;
    }

    public static Vec3 getCenter(
            BlockPos head,
            Direction facing
    ) {

        return new Vec3(
                head.getX() + 0.5
                        - facing.getStepX() * 0.5,

                head.getY() + 0.5,

                head.getZ() + 0.5
                        - facing.getStepZ() * 0.5
        );
    }

    public static AABB getServiceArea(
            BlockPos head,
            Direction facing
    ) {

        BlockPos foot = head.relative(
                facing.getOpposite()
        );

        return new AABB(
                Math.min(head.getX(), foot.getX()),
                head.getY() + 0.5,
                Math.min(head.getZ(), foot.getZ()),

                Math.max(head.getX(), foot.getX()) + 1,
                head.getY() + 2.5,
                Math.max(head.getZ(), foot.getZ()) + 1
        );
    }

    @Override
    protected VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context
    ) {

        if (end) {

            return FOOT_SHAPE;
        }

        Direction facing = state.getValue(FACING);

        return Shapes.or(

                rotatedBox(
                        facing,
                        0, 0, 0,
                        16, 14.5, 4
                ),

                rotatedBox(
                        facing,
                        0, 0, 4,
                        16, 13, 8
                ),

                rotatedBox(
                        facing,
                        0, 0, 8,
                        16, 11.5, 12
                ),

                rotatedBox(
                        facing,
                        0, 0, 12,
                        16, 10, 16
                )
        );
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

        Direction facing = state.getValue(FACING);

        BlockPos other = pos.relative(
                end ? facing : facing.getOpposite()
        );

        BlockState otherState =
                level.getBlockState(other);

        Block expected = end
                ? ModBlocks.MOMO_SERVICE_BED.get()
                : ModBlocks.MOMO_SERVICE_BED_END.get();

        if (!otherState.is(expected)
                || otherState.getValue(FACING) != facing) {

            return;
        }

        if (end) {

            level.destroyBlock(other, true);

        } else {

            level.removeBlock(other, false);
        }
    }

    @Override
    public BlockState playerWillDestroy(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player
    ) {

        if (end
                && player.isCreative()
                && level instanceof ServerLevel server) {

            BlockPos head =
                    pos.relative(state.getValue(FACING));

            if (isComplete(server, head)) {

                server.removeBlock(head, false);
            }
        }

        return super.playerWillDestroy(
                level,
                pos,
                state,
                player
        );
    }

    private InteractionResult interact(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player
    ) {

        if (!(player instanceof ServerPlayer serverPlayer)
                || !(level instanceof ServerLevel server)) {

            return InteractionResult.SUCCESS;
        }

        BlockPos head = end
                ? pos.relative(state.getValue(FACING))
                : pos;

        if (!isComplete(level, head)) {

            return InteractionResult.SUCCESS;
        }

        AABB area = getServiceArea(
                head,
                state.getValue(FACING)
        );

        for (MomoEntity momo : server.getEntitiesOfClass(
                MomoEntity.class,
                area.inflate(2)
        )) {

            if (momo.maintenance().isDockedAt(head)) {

                MomoServiceMenu.open(
                        serverPlayer,
                        momo
                );

                return InteractionResult.SUCCESS;
            }
        }

        MomoEntity selected = null;

        double nearest = 36;

        for (MomoEntity momo : server.getEntitiesOfClass(
                MomoEntity.class,
                area.inflate(6)
        )) {

            double distance =
                    momo.distanceToSqr(
                            head.getX() + 0.5,
                            head.getY(),
                            head.getZ() + 0.5
                    );

            if (distance < nearest
                    && momo.canAdminister(player)
                    && !momo.isServicing()) {

                nearest = distance;
                selected = momo;
            }
        }

        if (selected != null
                && selected.maintenance().dock(
                serverPlayer,
                head
        )) {

            MomoServiceMenu.open(
                    serverPlayer,
                    selected
            );

        } else {

            serverPlayer.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.momo_service_unavailable"
                    )
            );
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {

        return interact(
                state,
                level,
                pos,
                player
        );
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {

        if (hand == InteractionHand.MAIN_HAND
                && stack.getItem() instanceof MomoKeyItem) {

            return interact(
                    state,
                    level,
                    pos,
                    player
            );
        }

        return super.useItemOn(
                stack,
                state,
                level,
                pos,
                player,
                hand,
                hit
        );
    }
    private static VoxelShape rotatedBox(
            Direction facing,
            double x1,
            double y1,
            double z1,
            double x2,
            double y2,
            double z2
    ) {

        return switch (facing) {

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
    public static boolean hasClearance(
            ServerLevel level,
            BlockPos head,
            Direction facing,
            MomoEntity momo
    ) {

        BlockPos foot = head.relative(
                facing.getOpposite()
        );

        AABB headArea = new AABB(
                head.getX(),
                head.getY() + 1,
                head.getZ(),

                head.getX() + 1,
                head.getY() + 2.5,
                head.getZ() + 1
        );

        AABB footArea = new AABB(
                foot.getX(),
                foot.getY() + 0.5,
                foot.getZ(),

                foot.getX() + 1,
                foot.getY() + 2.5,
                foot.getZ() + 1
        );

        return level.noCollision(momo, headArea)
                && level.noCollision(momo, footArea);
    }
}
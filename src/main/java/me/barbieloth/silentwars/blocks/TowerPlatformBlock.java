package me.barbieloth.silentwars.blocks;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.menu.TowerMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import me.barbieloth.silentwars.items.BroadcastMicrophoneItem;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public class TowerPlatformBlock
        extends Block implements EntityBlock {

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 12.5, 14),
            Block.box(0, 12.5, 0, 16, 16, 3.6),
            Block.box(0, 12.5, 12.4, 16, 16, 16),
            Block.box(0, 12.5, 3.6, 3.6, 16, 12.4),
            Block.box(12.4, 12.5, 3.6, 16, 16, 12.4),
            Block.box(4, 3, 13, 12, 12, 16)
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
    public BlockEntity newBlockEntity(
            BlockPos pos,
            BlockState state
    ) {
        return new TowerPlatformBlockEntity(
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
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos)
                instanceof TowerPlatformBlockEntity platform) {

            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inventory, p) ->
                                    new TowerMenu(
                                            containerId,
                                            inventory,
                                            platform
                                    ),
                            Component.translatable(
                                    "menu.silentwars.tower_platform",
                                    antennaSlots
                            )
                    ),
                    buffer -> buffer.writeVarInt(
                            antennaSlots
                    )
            );
        }

        return InteractionResult.SUCCESS;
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

        if (stack.getItem()
                instanceof BroadcastMicrophoneItem microphone) {

            return microphone.bind(
                    level,
                    player,
                    stack,
                    pos
            );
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
}
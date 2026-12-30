package me.barbieloth.silentwars.blocks;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.MomoKeyItem;
import me.barbieloth.silentwars.momo.MomoWork;
import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;

public final class MomoChargerBlock extends Block {

    public MomoChargerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof MomoKeyItem)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer owner) {
            if (bind(owner, pos)) {
                owner.sendOverlayMessage(Component.translatable("message.silentwars.charger_bound", pos.toShortString()));
            } else {
                owner.sendOverlayMessage(Component.translatable("message.silentwars.charger_failed"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    public static boolean bind(ServerPlayer owner, BlockPos pos) {
        ServerLevel level = owner.level();
        if (owner.isSpectator() || !owner.isAlive() || !owner.mayBuild()
                || !pos.closerToCenterThan(owner.position(), 8) || !level.hasChunkAt(pos)
                || !level.mayInteract(owner, pos) || !level.getBlockState(pos).is(ModBlocks.MOMO_CHARGER.get())) {
            return false;
        }
        var matches = new ArrayList<MomoEntity>(2);
        level.getEntities(ModEntities.MOMO.get(), m -> m.isAlive() && m.isOwner(owner)
                && m.isAccessKey(owner.getMainHandItem()) && !m.isTransferPending() && !m.isShuttingDown()
                && pos.closerToCenterThan(m.position(), MomoWork.RANGE), matches, 2);
        if (matches.size() != 1) {
            return false;
        }
        matches.getFirst().mind().bind(pos);
        return true;
    }

    public static boolean online(ServerLevel level, BlockPos charger) {
        for (Direction direction : Direction.values()) {
            BlockPos node = charger.relative(direction);
            if (level.hasChunkAt(node) && level.getBlockState(node).is(ModBlocks.MOMO_COMPUTE_NODE.get())
                    && level.hasNeighborSignal(node)) {
                return true;
            }
        }
        return false;
    }
}

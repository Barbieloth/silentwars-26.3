package me.barbieloth.silentwars.industry;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class LogicBoardItem extends Item {
    public static Runnable openEditor = () -> {};

    public LogicBoardItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand!=InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) openEditor.run();
        return InteractionResult.SUCCESS;
    }
}

package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

final class GridTool extends Item {
    GridTool(Properties properties) {
        super(properties);
    }

    static void reset(ItemStack tool) {
        tool.remove(ModComponents.WIRE_START.get());
        tool.remove(ModComponents.WIRE_ROUTE.get());
        tool.remove(ModComponents.WIRE_CUT.get());
        tool.remove(ModComponents.WIRE_PORT.get());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var tool = context.getItemInHand();
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof GridNode node) {
            if (context.getPlayer() instanceof ServerPlayer owner) node.use(owner,tool,context.getClickLocation());
            return InteractionResult.SUCCESS;
        }
        if (context.getPlayer() != null && WireEdit.interact(context.getPlayer(), tool)) return InteractionResult.SUCCESS;
        var start = tool.get(ModComponents.WIRE_START.get());
        if (start == null || !tool.is(Industry.item("surface_tool"))) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() instanceof ServerPlayer owner) {
            var world = owner.level();
            var pos = context.getClickedPos();
            var source = WirePlan.source(world,tool);
            if (!owner.isAlive() || !owner.mayBuild() || !pos.closerToCenterThan(context.getClickLocation(), 1.0) || owner.isSpectator()
                    || !pos.closerToCenterThan(owner.position(), 8) || !world.hasChunkAt(pos)
                    || !world.mayInteract(owner, pos) || !world.dimension().equals(start.dimension())
                    || !world.mayInteract(owner, start.pos())
                    || source == null
                    || world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
                return InteractionResult.FAIL;
            }
            source.links.extend(owner, tool, Wire.surfacePoint(context.getClickLocation(), context.getClickedFace()), null, null);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        if (stack.is(Industry.item("meter"))) tooltip.accept(Component.translatable("grid.silentwars.meter_hint"));
        if (stack.is(Industry.item("surface_tool")) || stack.is(Industry.item("overhead_tool")))
            tooltip.accept(Component.translatable("grid.silentwars.cable_hint"));
        if (stack.is(Industry.item("surface_tool"))) tooltip.accept(Component.translatable("grid.silentwars.surface_hint"));
        if (stack.is(Industry.item("wire_cutters"))) tooltip.accept(Component.translatable("grid.silentwars.cut_hint"));
        if (stack.is(Industry.item("overhead_tool"))) {
            tooltip.accept(WireProfile.of(stack).description());
            tooltip.accept(Component.translatable("grid.silentwars.spool_hint"));
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var tool = player.getItemInHand(hand);
        if (WireEdit.interact(player, tool)) return InteractionResult.SUCCESS;
        if (!tool.has(ModComponents.WIRE_START.get())) {
            if (!tool.is(Industry.item("overhead_tool"))) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                var profile = WireProfile.of(tool).next(player.isShiftKeyDown());
                tool.set(ModComponents.WIRE_PROFILE.get(), profile);
                player.sendOverlayMessage(profile.description());
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) {
            reset(tool);
            player.sendOverlayMessage(Component.translatable("grid.silentwars.reset"));
        }
        return InteractionResult.SUCCESS;
    }
}

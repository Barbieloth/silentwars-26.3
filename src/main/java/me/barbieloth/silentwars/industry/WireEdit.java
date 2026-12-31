package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static me.barbieloth.silentwars.industry.Industry.item;

final class WireEdit {
    static boolean interact(Player player, ItemStack tool) {
        if (tool.is(item("meter"))) {
            var hit = WireHit.pick(player);
            if (hit == null) return false;
            if (player instanceof ServerPlayer p) GridNetwork.probe(p,hit.wire());
            return true;
        }
        if (!tool.is(item("wire_cutters")) && !tool.is(item("surface_tool"))) return false;
        WireHit hit = WireHit.pick(player);
        if (hit == null) return false;
        if (player instanceof ServerPlayer server) apply(server, tool, hit);
        return true;
    }

    private static void message(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable("grid.silentwars." + key));
    }

    private static void apply(ServerPlayer player, ItemStack tool, WireHit hit) {
        var level = player.level();
        Wire w = hit.wire();
        var store = WireStore.get(level);
        var pos = BlockPos.containing(hit.point());
        if (!player.isAlive() || player.isSpectator() || !player.mayBuild()
                || !level.mayInteract(player,pos) || !level.mayInteract(player,w.start())
                || !w.open() && !level.mayInteract(player,w.end().orElseThrow())) return;
        var start = tool.get(ModComponents.WIRE_START.get());
        var origin = new GlobalPos(level.dimension(), w.start());
        var dye = player.getOffhandItem();
        var color = DyeColor.getColor(dye);
        if (tool.is(item("wire_cutters"))) {
            if (w.overhead() || player.isShiftKeyDown()) {
                store.change(level,List.of(w),List.of());
                if (w.paid()>0) Block.popResource(level,pos,new ItemStack(w.cable().item(),w.paid()));
                GridTool.reset(tool);
                message(player,"cut");
                return;
            }
            int mark = (int) Math.round(hit.along() * 1024);
            if (!origin.equals(start) || !Long.valueOf(w.id()).equals(tool.get(ModComponents.WIRE_ROUTE.get()))) {
                GridTool.reset(tool);
                tool.set(ModComponents.WIRE_START.get(),origin);
                tool.set(ModComponents.WIRE_ROUTE.get(),w.id());
                tool.set(ModComponents.WIRE_CUT.get(),mark);
                message(player,"mark");
                return;
            }
            int first = tool.getOrDefault(ModComponents.WIRE_CUT.get(),mark);
            GridTool.reset(tool);
            if (Math.abs((long)first - mark) < 48 || first < 0 || first > w.length()*1024+1) return;
            double low = Math.min(first,mark)/1024., high = Math.min(w.length(), Math.max(first,mark)/1024.);
            if (low < .04) low = 0;
            if (w.open() || high > w.length() - .04) high = w.length();
            message(player,cut(player,w,low,high,pos) ? "cut" : "blocked");
        } else if (color != null && !dye.isEmpty()) {
            int tint = color.getTextureDiffuseColor() & 0xffffff;
            if (w.tint() == tint) return;
            var painted = new Wire(w.id(),w.overhead(),w.paid(),w.start(),w.end(),w.points(),w.profile(),tint,w.fromJoint(),w.toJoint(),w.cable());
            store.change(level,List.of(w),List.of(painted));
            dye.consume(1,player);
            message(player,"dyed");
        } else if (!w.overhead()) {
            if (start == null) {
                GridTool.reset(tool);
                if (hit.freeEnd()) {
                    tool.set(ModComponents.WIRE_START.get(),origin);
                    tool.set(ModComponents.WIRE_ROUTE.get(),w.id());
                    player.sendOverlayMessage(Component.translatable("grid.silentwars.resume",w.segmentCount()));
                } else {
                    var tap = hit.target(level);
                    if (tap == null) {
                        message(player,"blocked");
                        return;
                    }
                    tool.set(ModComponents.WIRE_START.get(),new GlobalPos(level.dimension(),tap.getBlockPos()));
                    if (tap.pin != null) {
                        tool.set(ModComponents.WIRE_ROUTE.get(),w.id());
                        tool.set(ModComponents.WIRE_CUT.get(),Float.floatToIntBits((float)hit.along()));
                    }
                    message(player,"tap");
                }
                return;
            }
            GridNode source = WirePlan.source(level,tool);
            GridNode target = hit.target(level);
            if (source == null) {
                GridTool.reset(tool);
                message(player,"reset");
            } else if (target == null || !level.mayInteract(player,start.pos())) message(player,"blocked");
            else source.links.extend(player,tool,hit.freeEnd() ? w.endpoint() : Terminals.point(target,0),
                    target,hit.freeEnd() ? w : null);
        }
    }

    static List<Vec3> prefix(List<Vec3> points, double distance) {
        var result = new ArrayList<Vec3>();
        result.add(points.getFirst());
        for (int i = 1; i < points.size(); i++) {
            Vec3 a = points.get(i-1), b = points.get(i);
            double length = a.distanceTo(b);
            if (distance < length) {
                if (distance >= .001) result.add(a.lerp(b,distance/length));
                break;
            }
            result.add(b);
            distance -= length;
        }
        return result;
    }

    // Divide the original payment once. Fractional units remain on the surviving cable.
    static boolean divide(ServerPlayer player, GridNode node, List<Wire> remove, List<Wire> add) {
        if (node == null || node.pending == null) return true;
        var w = node.pending;
        var level = player.level();
        if (remove.contains(w) || !w.equals(WireStore.get(level).find(w.id()))
                || !level.mayInteract(player,w.start()) || !level.mayInteract(player,w.end().orElse(w.start()))
                || !level.getWorldBorder().isWithinBounds(node.getBlockPos())) return false;
        double along = 0;
        for (int i=0;i<w.segmentCount();i++) {
            var s = w.segment(i);
            double offset = s.from().distanceTo(node.pin);
            if (Math.abs(offset+node.pin.distanceTo(s.to())-s.length()) < 1e-7) {
                along += offset;
                int left = (int)Math.round(w.paid()*along/w.length());
                var before = new ArrayList<>(w.points().subList(0,i+1));
                if (offset < .001) before.removeLast();
                before.add(node.pin);
                var after = new ArrayList<>(w.points().subList(i+1,w.points().size()));
                if (node.pin.distanceTo(s.to()) < .001) after.removeFirst();
                after.addFirst(node.pin);
                var first = new Wire(level.getRandom().nextLong(),false,left,w.start(),Optional.of(node.getBlockPos()),
                        before,w.profile(),w.tint(),w.fromJoint(),true,w.cable());
                var second = new Wire(level.getRandom().nextLong(),false,w.paid()-left,node.getBlockPos(),w.end(),
                        after,w.profile(),w.tint(),true,w.toJoint(),w.cable());
                if (!first.valid() || !second.valid()) return false;
                remove.add(w);
                add.add(first);
                add.add(second);
                return true;
            }
            along += s.length();
        }
        return false;
    }

    private static boolean cut(ServerPlayer player, Wire w, double low, double high, BlockPos drop) {
        var level = player.level();
        double length = w.length();
        int refund = (int)Math.floor(w.paid()*(high-low)/length + 1e-8);
        int kept = w.paid()-refund;
        int left = low == 0 ? 0 : high == length ? kept : (int)Math.round(kept*low/(low+length-high));
        var parts = new ArrayList<Wire>();
        if (low > 0) parts.add(new Wire(level.getRandom().nextLong(),false,left,w.start(),Optional.empty(),
                prefix(w.points(),low),w.profile(),w.tint(),w.fromJoint(),false,w.cable()));
        if (high < length) parts.add(new Wire(level.getRandom().nextLong(),false,kept-left,w.end().orElseThrow(),
                Optional.empty(),prefix(w.points().reversed(),length-high),w.profile(),w.tint(),w.toJoint(),false,w.cable()));
        if (parts.stream().anyMatch(wire -> !wire.valid())) return false;
        WireStore.get(level).change(level,List.of(w),parts);
        if (refund > 0) Block.popResource(level,drop,new ItemStack(w.cable().item(),refund));
        return true;
    }
}

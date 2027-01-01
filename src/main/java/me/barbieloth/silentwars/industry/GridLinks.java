package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;


final class GridLinks {
    final List<Wire> wires = new ArrayList<>();
    private final GridNode node;

    GridLinks(GridNode node) {
        this.node = node;
    }

    private BlockPos pos() {
        return node.getBlockPos();
    }

    private static void message(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("grid.silentwars." + key, args));
    }

    GridNode peer(ServerLevel world, Wire wire) {
        if (wire.open()) {
            return null;
        }
        var target = WireStore.get(world).endpoint(world,wire,!wire.startsAt(node));
        return target != null && target.links.wires.contains(wire) ? target : null;
    }

    private Wire draft() {
        return wires.stream().filter(Wire::open).findFirst().orElse(null);
    }

    void connect(ServerPlayer owner, ItemStack tool, boolean overhead, Vec3 hit) {
        ServerLevel world = owner.level();
        var component = ModComponents.WIRE_START.get();
        GlobalPos start = tool.get(component);
        if (start == null) {
            int port = Terminals.choose(node, hit);
            Wire existing = overhead ? null : Terminals.aimed(node, hit) < 0 ? draft() :
                    wires.stream().filter(w -> w.open() && Terminals.contact(node,w).distanceToSqr(Terminals.point(node, port)) < .01)
                            .findFirst().orElse(null);
            if (existing == null && !Terminals.available(node, port)) {
                message(owner, "full");
                return;
            }
            GridTool.reset(tool);
            tool.set(ModComponents.WIRE_PORT.get(), port);
            tool.set(component, new GlobalPos(world.dimension(), pos()));
            if (existing != null) {
                tool.set(ModComponents.WIRE_ROUTE.get(), existing.id());
                message(owner, "resume", existing.segmentCount());
            } else {
                message(owner, "start", pos().toShortString());
            }
            return;
        }
        GridNode source = WirePlan.source(world,tool);
        if (source == null || source == node || !world.mayInteract(owner,start.pos())) {
            GridTool.reset(tool);
            message(owner, "reset");
            return;
        }
        int port = Terminals.choose(node, hit);
        if (!Terminals.available(node, port)) {
            message(owner, "full");
            return;
        }
        source.links.extend(owner, tool, Terminals.point(node, port), node, null);
    }

    void extend(ServerPlayer owner, ItemStack tool, Vec3 point, GridNode target, Wire tail) {
        ServerLevel world = owner.level();
        var plan = WirePlan.plan(world, node, tool, point, target, tail, WireMode.manual(owner),Cable.select(owner.getOffhandItem()));
        if (plan == null) {
            GridTool.reset(tool);
            message(owner, "reset");
            return;
        }
        var route = plan.route();
        if (!route.valid()) {
            message(owner, "route_limit", route.overhead() ? Wire.LIMIT : Wire.SURFACE_LIMIT, Wire.MAX_POINTS - 1);
            return;
        }
        if (!plan.clear() || plan.old()!=null && !plan.old().equals(WireStore.get(world).find(plan.old().id()))) {
            message(owner, "blocked");
            return;
        }
        int cost = (int) Math.ceil(route.length());
        int due = owner.isCreative() ? 0 : plan.due();
        var inventory = owner.getInventory();
        var cable = route.cable().item();
        if (inventory.countItem(cable) < due) {
            message(owner, "cost", due, Component.translatable("item.silentwars."+route.cable().id));
            return;
        }
        var remove = new ArrayList<Wire>();
        var add = new ArrayList<Wire>();
        if (plan.old()!=null) remove.add(plan.old());
        if (tail!=null) remove.add(tail);
        if (!WireEdit.divide(owner,node,remove,add) || !WireEdit.divide(owner,target,remove,add)) {
            message(owner,"blocked");
            return;
        }
        int left = due;
        for (int i = 0; left > 0 && i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(cable)) {
                left -= inventory.removeItem(i, left).getCount();
            }
        }
        long id = plan.old() == null ? world.getRandom().nextLong() : route.id();
        var wire = new Wire(id, route.overhead(), route.paid() + due, pos(), route.end(), route.points(),
                route.profile(), route.tint(),route.fromJoint(),route.toJoint(),route.cable());
        add.add(wire);
        WireStore.get(world).change(world,remove,add);
        tool.remove(ModComponents.WIRE_CUT.get());
        if (target == null) {
            tool.set(ModComponents.WIRE_ROUTE.get(), id);
            message(owner, "draft", wire.segmentCount(), cost);
        } else {
            GridTool.reset(tool);
            message(owner, "connected", cost);
        }
    }

    void cut(ServerPlayer owner, ItemStack tool, Vec3 hit) {
        GridTool.reset(tool);
        Vec3 origin = Wire.anchor(pos(), node.getBlockState());
        Vec3 look = hit.subtract(origin).normalize();
        int port = Terminals.aimed(node, hit);
        var nearest = wires.stream().filter(w -> port < 0 ||
                Terminals.contact(node,w).distanceToSqr(Terminals.point(node,port)) < .01).max(Comparator.comparingDouble(w -> {
            int index = w.start().equals(pos()) ? 1 : w.points().size() - 2;
            return w.points().get(index).subtract(origin).normalize().dot(look);
        })).orElse(null);
        if (nearest == null) {
            return;
        }
        var other = nearest.other(pos());
        if (nearest.open() || owner.level().mayInteract(owner, other)) {
            remove(owner.level(), nearest, false);
            message(owner, "cut");
        }
    }

    void remove(ServerLevel world, Wire wire, boolean breaking) {
        var store = WireStore.get(world);
        if (!wire.equals(store.find(wire.id()))) {
            wires.remove(wire);
            return;
        }
        store.change(world,List.of(wire),List.of());
        refund(world,wire);
    }

    private void refund(ServerLevel world, Wire wire) {
        if (wire.paid() > 0) {
            Block.popResource(world, pos(), new ItemStack(wire.cable().item(), wire.paid()));
        }
    }

    void validate(ServerLevel world) {
        for (Wire wire : List.copyOf(wires)) {
            if (!wire.open()) {
                if (!world.hasChunkAt(wire.other(pos()))) {
                    continue;
                }
                if (peer(world, wire) == null) {
                    remove(world, wire, false);
                    continue;
                }
            }
            if ((wire.startsAt(node) || wire.fromJoint()) && wire.loaded(world) && !wire.unobstructed(world)) {
                remove(world, wire, false);
            }
        }
    }
}

package me.barbieloth.silentwars.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.barbieloth.silentwars.industry.GridNode;
import me.barbieloth.silentwars.industry.Wire;
import me.barbieloth.silentwars.industry.Cable;
import me.barbieloth.silentwars.industry.WireCurve;
import me.barbieloth.silentwars.industry.WireProfile;
import me.barbieloth.silentwars.industry.Industry;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.industry.WireHit;
import me.barbieloth.silentwars.industry.WirePlan;
import me.barbieloth.silentwars.industry.Terminals;
import net.minecraft.client.Minecraft;
import me.barbieloth.silentwars.industry.WireStore;
import net.minecraft.util.context.ContextKey;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.util.LinkedHashMap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class WireRenderer {
    private static final Identifier JACKET = Identifier.fromNamespaceAndPath("silentwars", "textures/block/cable_jacket.png");
    private static final int FERRULE = -1;
    private static final Identifier RUBBER = Identifier.fromNamespaceAndPath("silentwars", "textures/block/wire_rubber.png");
    private static boolean alternate;
    private record Request(BlockPos source, int port, Long id, Vec3 point, BlockPos target,
                           Wire tail, boolean manual, boolean air, WireProfile profile) {}
    private static Request lastRequest;
    private static WirePlan cachedPreview;
    private static int validUntil;
    private record Key(Vec3 from, Vec3 to, boolean overhead, WireProfile profile, int lod) {}
    private record Ring(Vec3[] points, Vec3[] normals, BlockPos sample) {}
    private record Span(Ring[] rings, Vec3 base, int tint, int[] light, boolean square) {}
    private static final LinkedHashMap<Key,Ring[]> CACHE = new LinkedHashMap<>(128,.75f,true);
    private static WireHit hover;
    private static WirePlan preview;
    private static Vec3 selectedCut;

    private static final int OUTLINE=-2;
    private record Pin(AABB bounds,Component label,int color) {}
    private static Pin focused;

    public static void layers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath("silentwars","terminal_hint"),(g,delta) -> {
            var mc=Minecraft.getInstance();
            if (focused==null || mc.gui.screen()!=null) return;
            int width=mc.font.width(focused.label);
            int x=(g.guiWidth()-width)/2, y=g.guiHeight()/2+22;
            g.fill(x-6,y-4,x+width+6,y+13,0xdf081327);
            g.fill(x-6,y-4,x-4,y+13,focused.color);
            g.text(mc.font,focused.label,x,y,0xffecedf3,false);
        });
    }

    private static Pin focus(Minecraft mc) {
        if (mc.level==null || mc.player==null || mc.gui.screen()!=null
                || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK
                || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof GridNode node)) return null;
        var tool=mc.player.getMainHandItem();
        if (!tool.is(Industry.item("surface_tool")) && !tool.is(Industry.item("overhead_tool"))) return null;
        int port=Terminals.aimed(node,hit.getLocation());
        if (port<0) return null;
        boolean polarized=Terminals.polarizedPanel(node.device());
        String role=switch (node.device()) {
            case GRID_TRANSFORMER -> port<2?"primary":"secondary";
            case GROUND_ROD -> "ground";
            case WATTMETER -> port==2?"reference":port==0?"positive":"negative";
            default -> polarized ? (port==0?"positive":"negative") : Terminals.role(node.device());
        };
        boolean red=polarized && port==0 || node.device()==Industry.Device.GRID_TRANSFORMER && port%2==0;
        int color=node.device()==Industry.Device.GROUND_ROD ? 0xff6bcc80 : red ? 0xffff524d : 0xff388dff;
        int number=node.device()==Industry.Device.GRID_TRANSFORMER ? port%2+1 : port+1;
        var label=Component.translatable("grid.silentwars.pin_"+role,number);
        if (node.device().isolatedPairs())
            label.append(Component.translatable("grid.silentwars.pin_channel",port/2+1));
        label.append(Component.translatable(Terminals.available(node,port)
                ? "grid.silentwars.pin_free" : "grid.silentwars.pin_busy"));
        Vec3 point=Terminals.point(node,port);
        var pos=node.getBlockPos();
        var bounds=new AABB(point,point).inflate(.072);
        for (var local:node.getBlockState().getShape(mc.level,pos).toAabbs()) {
            var box=local.move(pos);
            if (box.contains(point) && box.getXsize()<=.25 && box.getYsize()<=.25 && box.getZsize()<=.25) {
                bounds=box.inflate(.009);
                break;
            }
        }
        if (!bounds.inflate(.015).contains(hit.getLocation())) return null;
        return new Pin(bounds,label,color);
    }

    private static void outline(State state,Level level,Vec3 base,AABB box,int color) {
        for (int i=0;i<8;i++) {
            var p=new Vec3((i&1)==0?box.minX:box.maxX,(i&2)==0?box.minY:box.maxY,(i&4)==0?box.minZ:box.maxZ);
            for (int axis=0;axis<3;axis++) {
                if ((i & (1<<axis))!=0) continue;
                Vec3 q=switch(axis) {
                    case 0 -> p.add(box.getXsize(),0,0);
                    case 1 -> p.add(0,box.getYsize(),0);
                    default -> p.add(0,0,box.getZsize());
                };
                span(state,level,base,new Key(p,q,false,WireProfile.DEFAULT,OUTLINE),color,true);
            }
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        focused=focus(mc);
        boolean ctrl = mc.player != null && mc.level != null && mc.gui.screen() == null
                && mc.player.getMainHandItem().is(Industry.item("surface_tool"))
                && com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL);
        if (alternate != ctrl) {
            alternate = ctrl;
            if (mc.player != null && mc.level != null) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                        new me.barbieloth.silentwars.industry.WireMode(ctrl));
            }
        }
        if (mc.player != null && mc.player.tickCount % 2 != 0 && mc.level != null) return;
        hover = null;
        preview = null;
        selectedCut = null;
        if (mc.level == null || mc.player == null || mc.gui.screen()!=null) {
            lastRequest = null;
            cachedPreview = null;
            CACHE.clear();
            return;
        }
        var player = mc.player;
        var tool = player.getMainHandItem();
        boolean air = tool.is(Industry.item("overhead_tool"));
        boolean cutters = tool.is(Industry.item("wire_cutters"));
        if (!air && !cutters && !tool.is(Industry.item("surface_tool"))) return;
        var first = tool.get(ModComponents.WIRE_START.get());
        GridNode source = WirePlan.source(mc.level,tool);
        if (source != null) {
            var n = source;
            if (!Terminals.ready(n)) return;
            Long id = tool.get(ModComponents.WIRE_ROUTE.get());
            if (cutters && id!=null && tool.has(ModComponents.WIRE_CUT.get())) {
                for (var w:n.wires()) if (w.id()==id) {
                    selectedCut=cutPoint(w,tool.getOrDefault(ModComponents.WIRE_CUT.get(),0)/1024.);
                    break;
                }
            }
        }
        Wire tail = null;
        GridNode target = null;
        Vec3 point;
        var hit = mc.hitResult instanceof BlockHitResult h && h.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? h : null;
        GridNode machine = hit != null && mc.level.getBlockEntity(hit.getBlockPos()) instanceof GridNode n ? n : null;
        if (!air && (machine == null || Terminals.aimed(machine,hit.getLocation()) < 0)) hover = WireHit.pick(player);
        if (machine != null && hover == null) {
            var n = machine;
            if (!Terminals.ready(n)) return;
            int port = Terminals.choose(n,hit.getLocation());
            if (cutters && Terminals.aimed(n,hit.getLocation()) < 0) return;
            if (!Terminals.available(n,port) || n==source) return;
            point = Terminals.point(n,port);
            target = n;
        } else {
            if (air) return;
            if (hover != null) {
                target = hover.target(mc.level);
                if (target == null || source == target) return;
                tail = hover.freeEnd() ? hover.wire() : null;
                point = tail == null ? Terminals.point(target,0) : tail.endpoint();
            } else {
                if (hit == null) return;
                point = Wire.surfacePoint(hit.getLocation(),hit.getDirection());
            }
        }
        if (source == null || cutters) return;
        var request = new Request(first.pos(),tool.getOrDefault(ModComponents.WIRE_PORT.get(),0),
                tool.get(ModComponents.WIRE_ROUTE.get()),point,target==null ? null : target.getBlockPos(),
                tail,alternate || player.isShiftKeyDown(),air,WireProfile.of(tool));
        // Keep stationary crosshairs from rebuilding the entire local surface graph every tick.
        if (!request.equals(lastRequest) || player.tickCount >= validUntil || player.tickCount < validUntil-6) {
            cachedPreview = WirePlan.plan(mc.level,source,tool,point,target,tail,request.manual,Cable.select(player.getOffhandItem()));
            lastRequest = request;
            validUntil = player.tickCount + 6;
        }
        preview = cachedPreview;
        if (preview != null && player.tickCount % 6 == 0) {
            player.sendOverlayMessage(Component.translatable("grid.silentwars.preview",
                    String.format(java.util.Locale.ROOT,"%.2f",preview.route().length()),player.isCreative() ? 0 : preview.due()));
        }
    }

    private static Vec3 cutPoint(Wire wire, double length) {
        for (int i = 0; i < wire.segmentCount(); i++) {
            var curve = wire.curve(i);
            if (length <= curve.length()) return curve.point(length / curve.length());
            length -= curve.length();
        }
        return wire.endpoint();
    }

    public static final class State {
        private final List<Span> spans = new ArrayList<>();
        private final List<Span> surface = new ArrayList<>();
    }

    private static final ContextKey<State> STATE = new ContextKey<>(Identifier.fromNamespaceAndPath("silentwars","wires"));

    public static void extract(ExtractLevelRenderStateEvent event) {
        State state = new State();
        event.getRenderState().setRenderData(STATE,state);
        Level level = event.getLevel();
        Vec3 base = event.getCamera().position();
        for (Wire wire : WireStore.get(level).wires()) {
            var bounds = new AABB(wire.start()).inflate(.12);
            for (var p : wire.points()) bounds = bounds.minmax(new AABB(p,p).inflate(.12));
            if (wire.overhead()) bounds = bounds.expandTowards(0,-6,0);
            if (!event.getFrustum().isVisible(bounds)) continue;
            double distance = base.distanceToSqr(wire.points().getFirst());
            int lod = distance > 1600 ? 2 : distance > 400 ? 1 : 0;
            if (preview != null && (wire.equals(preview.old()) || wire.equals(preview.tail()))) continue;
            boolean highlighted = hover != null && hover.wire().equals(wire);
            int color = wire.tint() != -1 ? 0xff000000 | wire.tint() : wire.overhead() && wire.cable()==Cable.COPPER ? 0xff545964 : 0xff000000 | wire.cable().color;
            add(state,level,base,wire,lod,highlighted ? 0xffffdc51 : color,highlighted);
            if (highlighted) marker(state,level,base,hover.point(),0xffffffff);
            if (wire.open()) marker(state,level,base,wire.endpoint(),0xffe7a25a);
            if (wire.toJoint()) marker(state,level,base,wire.endpoint(),0xffedb449);
            if (wire.fromJoint()) marker(state,level,base,wire.points().getFirst(),0xffedb449);
        }
        if (focused!=null) outline(state,level,base,focused.bounds,focused.color);
        if (selectedCut!=null) marker(state,level,base,selectedCut,0xff61eaff);
        if (preview != null) {
            add(state,level,base,preview.route(),0,preview.clear() ? 0xff58f6ad : 0xffff4835,true);
        }
    }

    private static void marker(State state, Level level, Vec3 base, Vec3 p, int tint) {
        for (Vec3 dir : List.of(Vec3.X_AXIS,Vec3.Y_AXIS,Vec3.Z_AXIS)) {
            Vec3 d = dir.scale(.095);
            span(state,level,base,new Key(p.subtract(d),p.add(d),false,WireProfile.DEFAULT,0),tint,true);
        }
    }

    private static void add(State state, Level level, Vec3 base, Wire wire, int lod, int tint, boolean bright) {
        for (int i = 0; i < wire.segmentCount(); i++) {
            var s = wire.segment(i);
            if (s.length() < .001) continue;
            Vec3 from = s.from(), to = s.to();
            if (!wire.overhead()) {
                // Butt one square end against the side of the next run, without coplanar overlap.
                Vec3 dir = to.subtract(from).normalize();
                if (i > 0 && Math.abs(dir.dot(wire.curve(i-1).tangent(1))) < .001)
                    from = from.add(dir.scale(1./32));
                if (i+1 < wire.segmentCount() && Math.abs(dir.dot(wire.curve(i+1).tangent(0))) < .001)
                    to = to.add(dir.scale(1./32));
                if (to.subtract(from).dot(dir) <= .0001) continue;
            }
            span(state,level,base,new Key(from,to,wire.overhead(),wire.profile(),lod),tint,bright);
        }
        if (!wire.overhead()) {
            sleeve(state,level,base,wire.points().getFirst(),wire.points().get(1));
            if (!wire.open()) sleeve(state,level,base,wire.endpoint(),wire.points().get(wire.points().size()-2));
        }
    }

    private static void sleeve(State state,Level level,Vec3 base,Vec3 tip,Vec3 next) {
        if (tip.distanceTo(next) > .14) {
            var end = tip.add(next.subtract(tip).normalize().scale(.125));
            span(state,level,base,new Key(tip,end,false,WireProfile.DEFAULT,FERRULE),0xffd79a58,false);
        }
    }

    private static void span(State state, Level level, Vec3 base, Key key, int tint, boolean bright) {
        var rings = CACHE.computeIfAbsent(key,WireRenderer::mesh);
        if (CACHE.size() > 1024) CACHE.pollFirstEntry();
        int[] lights = new int[rings.length];
        for (int i = 0; i < rings.length; i++) {
            lights[i] = bright ? LightCoordsUtil.FULL_BRIGHT :
                    i > 0 && rings[i].sample.equals(rings[i-1].sample) ? lights[i-1] :
                            LightCoordsUtil.getLightCoords(level,rings[i].sample);
        }
        (key.overhead ? state.spans : state.surface).add(new Span(rings,base,tint,lights,!key.overhead));
    }

    public static void render(SubmitCustomGeometryEvent event) {
        State state = event.getLevelRenderState().getRenderData(STATE);
        if (state == null) return;
        PoseStack stack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        if (!state.surface.isEmpty()) {
            collector.submitCustomGeometry(stack, RenderTypes.entityCutout(RUBBER), (pose,out) -> {
                for (var span : state.surface) draw(pose,out,span);
            });
        }
        if (!state.spans.isEmpty()) {
            collector.submitCustomGeometry(stack, RenderTypes.entityCutout(JACKET), (pose, out) -> {
                for (var span : state.spans) {
                    draw(pose, out, span);
                }
            });
        }
    }

    private static Ring[] mesh(Key key) {
        var curve = new WireCurve(key.from,key.to,key.overhead,key.profile);
        int sides = key.overhead ? 8 - 2 * key.lod : 4;
        int steps = key.overhead ? Math.max(1, Math.max(curve.steps(),(int)Math.ceil(curve.length())) >> key.lod)
                : Math.max(1,(int)Math.ceil(curve.length()) >> Math.max(0,key.lod));
        Vec3 delta = key.to.subtract(key.from);
        double horizontal = delta.horizontalDistance();
        Vec3 side = horizontal < 1.0e-6 ? Vec3.X_AXIS : delta.cross(Vec3.Y_AXIS).scale(1.0 / horizontal);
        Ring[] result = new Ring[steps+1];
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            Vec3 point = curve.point(t);
            Vec3 up = curve.tangent(t).cross(side).normalize();
            Vec3[] positions = new Vec3[sides], normals = new Vec3[sides];
            for (int j = 0; j < sides; j++) {
                double angle = j * 2 * Math.PI / sides + (key.overhead ? 0 : Math.PI / 4);
                normals[j] = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                positions[j] = point.add(normals[j].scale(curve.radius() * (key.overhead ? 1 : Math.sqrt(2) * (key.lod == FERRULE ? 1.55 : key.lod == OUTLINE ? .29 : 1))));
            }
            result[i] = new Ring(positions,normals,BlockPos.containing(point));
        }
        return result;
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer out, Span span) {
        int sides = span.rings[0].points.length;
        for (int i = 1; i < span.rings.length; i++) {
            for (int j = 0; j < sides; j++) {
                int next = (j + 1) % sides;
                vertex(pose,out,span,i-1,j,0,0);
                vertex(pose,out,span,i-1,next,1,0);
                vertex(pose,out,span,i,next,1,1);
                vertex(pose,out,span,i,j,0,1);
            }
        }
        if (span.square) {
            for (int i : new int[]{0,span.rings.length-1}) {
                for (int j=0;j<4;j++) vertex(pose,out,span,i,i==0?3-j:j,j==1||j==2?1:0,j>=2?1:0,true);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Span span, int i, int j, float u, float v) {
        vertex(pose,out,span,i,j,u,v,false);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Span span, int i, int j, float u, float v,
                               boolean cap) {
        var p = span.rings[i].points[j].subtract(span.base);
        var normal = span.rings[i].normals[j];
        if (cap) {
            normal = span.rings[i].points[0].subtract(span.rings[i==0 ? 1 : i-1].points[0]).normalize();
        } else if (span.square) {
            int other = (j+(u==0 ? 1 : 3))%4;
            normal = normal.add(span.rings[i].normals[other]).normalize();
        }
        int tint = span.tint, light = span.light[i];
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(tint).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

}

package me.barbieloth.silentwars.industry;

import io.netty.buffer.ByteBuf;
import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;

// A single signal path. Both editor and server compile the same orthogonal net.
public record BoardDesign(int slot,String previous,String layout) implements CustomPacketPayload {
    public static final int WIDTH=9, HEIGHT=7, SIZE=WIDTH*HEIGHT;
    public static final String BLANK=".".repeat(SIZE);
    public static final String PARTS="+IO!RB.", ANALOG_PARTS="+IORCL.";
    private static final Type<BoardDesign> TYPE=new Type<>(Identifier.fromNamespaceAndPath("silentwars","board_design"));
    private static final StreamCodec<ByteBuf,BoardDesign> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoardDesign::slot, ByteBufCodecs.stringUtf8(SIZE), BoardDesign::previous,
            ByteBufCodecs.stringUtf8(SIZE), BoardDesign::layout, BoardDesign::new);

    @Override public Type<BoardDesign> type() { return TYPE; }

    public static String read(ItemStack board) {
        return board.getOrDefault(ModComponents.BOARD_LAYOUT.get(),BLANK);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE,CODEC,(edit,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) edit.save(player);
        }));
    }

    public boolean save(ServerPlayer p) {
        var hand=p.getMainHandItem();
        if (!p.isAlive() || p.isSpectator() || !p.mayBuild() || p.getInventory().getSelectedSlot()!=slot
                || !hand.is(Industry.item("logic_board")) && !hand.is(Industry.item("analog_board"))
                || hand.getCount()!=1 || !read(hand).equals(previous)
                || !check(layout,hand.is(Industry.item("analog_board"))).valid()) return false;
        hand.set(ModComponents.BOARD_LAYOUT.get(),layout);
        p.getInventory().setChanged();
        p.sendOverlayMessage(Component.translatable("grid.silentwars.saved"));
        return true;
    }

    public record Circuit(String status,String program) {
        public boolean valid() { return status.equals("ready"); }
        public int run(int signal) {
            if (!valid()) return 0;
            for (int i=0;i<program.length();i++) signal=switch(program.charAt(i)) {
                case '!' -> 15-signal;
                case 'R' -> Math.max(0,signal-2);
                case 'B' -> signal==0 ? 0 : 15;
                default -> signal;
            };
            return signal;
        }
    }

    public static List<Integer> neighbors(int i) {
        var result=new ArrayList<Integer>(4);
        if (i>=WIDTH) result.add(i-WIDTH);
        if (i<SIZE-WIDTH) result.add(i+WIDTH);
        if (i%WIDTH!=0) result.add(i-1);
        if (i%WIDTH!=WIDTH-1) result.add(i+1);
        return result;
    }

    public static Circuit check(String cells) { return check(cells,false); }

    public static Circuit check(String cells,boolean analog) {
        String palette=analog?ANALOG_PARTS:PARTS;
        if (cells.length()!=SIZE || cells.chars().anyMatch(c -> palette.indexOf(c)<0)) return new Circuit("invalid","");
        int at=cells.indexOf('I'), end=cells.indexOf('O');
        if (at<0 || end<0 || at!=cells.lastIndexOf('I') || end!=cells.lastIndexOf('O')) return new Circuit("pins","");
        int previous=-1;
        var program=new StringBuilder();
        boolean[] seen=new boolean[SIZE];
        while (at>=0 && !seen[at]) {
            seen[at]=true;
            program.append(cells.charAt(at));
            int next=-1;
            for (int j:neighbors(at)) {
                if (j==previous || cells.charAt(j)=='.') continue;
                if (next!=-1 || at==end) return new Circuit("shorted","");
                next=j;
            }
            if (at==end) return program.length()==cells.chars().filter(c->c!='.').count()
                    ? new Circuit("ready",program.toString()) : new Circuit("island","");
            previous=at;
            at=next;
        }
        return new Circuit("broken","");
    }
}

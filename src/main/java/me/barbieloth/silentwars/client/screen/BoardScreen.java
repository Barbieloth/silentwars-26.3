package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.industry.BoardDesign;
import me.barbieloth.silentwars.industry.Industry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import static com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
import static com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT;
import static me.barbieloth.silentwars.industry.BoardDesign.*;

public final class BoardScreen extends Screen {
    private static final int CELL=18, W=296, H=204;
    private static final String[] TOOLS={"trace","input","output","invert","attenuate","boost","erase"};
    private static final String[] ANALOG_TOOLS={"trace","input","output","analog_resistor","analog_capacitor","analog_inductor","erase"};
    private int left,top,slot,tool;
    private boolean analog;
    private String previous;
    private char[] cells;
    private BoardDesign.Circuit compiled;
    private int drawing=-1;
    private Button save;

    public BoardScreen() { super(label("pcb")); }

    private static Component label(String id) { return Component.translatable("grid.silentwars."+id); }

    @Override
    protected void init() {
        left=(width-W)/2;
        top=(height-H)/2;
        if (cells==null) {
            slot=minecraft.player.getInventory().getSelectedSlot();
            analog=minecraft.player.getMainHandItem().is(Industry.item("analog_board"));
            previous=BoardDesign.read(minecraft.player.getMainHandItem());
            cells=previous.toCharArray();
            compiled=check(previous,analog);
        }
        drawing=-1;
        for (int i=0;i<TOOLS.length;i++) {
            int id=i;
            addRenderableWidget(new Control(i,top+29+i*18,18,label((analog?ANALOG_TOOLS:TOOLS)[i]),button -> tool=id));
        }
        save=addRenderableWidget(new Control(-1,top+177,19,label("save"),button -> {
            if (!compiled.valid()) return;
            ClientPacketDistributor.sendToServer(new BoardDesign(slot,previous,new String(cells)));
            onClose();
        }));
        save.active=compiled.valid();
    }

    private final class Control extends Button {
        private final int id;

        Control(int id,int y,int height,Component text,OnPress action) {
            super(BoardScreen.this.left+181,y,105,height,text,action,DEFAULT_NARRATION);
            this.id=id;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float partial) {
            int x=getX(),y=getY(),bottom=y+getHeight()-1;
            boolean hot=active && isHoveredOrFocused();
            int tone=!active ? 0xff25343c : id<0 ? 0xff397758 : id==tool ? 0xff376855 : 0xff20303a;
            g.fill(x,y,x+getWidth(),bottom,hot ? 0xff91c8ef : tone);
            if (hot) g.fill(x+1,y+1,x+getWidth()-1,bottom-1,tone);
            if (id>=0) {
                if (id==tool) g.fill(x,y,x+2,bottom,0xff8affce);
                g.text(BoardScreen.this.font,""+(analog?ANALOG_PARTS:PARTS).charAt(id),x+6,y+5,0xfff4bc6e,false);
            }
            g.text(BoardScreen.this.font,getMessage(),x+(id<0 ? 10 : 20),y+(id<0 ? 6 : 5),
                    active ? 0xffe2ebea : 0xff74858c,false);
        }
    }

    private int index(double x,double y) {
        x-=left+10;
        y-=top+29;
        return x<0 || x>=WIDTH*CELL || y<0 || y>=HEIGHT*CELL ? -1 : (int)x/CELL + WIDTH*((int)y/CELL);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial) {
        int x=left,y=top;
        g.fill(x,y,x+W,y+H,0xff0e171c);
        g.fill(x+1,y+1,x+W-1,y+22,0xff263944);
        g.text(font,title,x+10,y+8,0xfff2ce90,false);
        g.text(font,"SW   /   PCB-09",x+W-84,y+8,0xffa0c2c8,false);
        int hover=index(mx,my);
        for (int i=0;i<SIZE;i++) {
            int cx=x+19+i%WIDTH*CELL,cy=y+38+i/WIDTH*CELL;
            char part=cells[i];
            g.fill(cx-9,cy-9,cx+9,cy+9,i==hover?0xff376855:0xff153e35);
            g.fill(cx-1,cy-1,cx+1,cy+1,0xff759883);
            if (part=='.') continue;
            for (int j:neighbors(i)) if (cells[j]!='.') {
                int dx=(j%WIDTH-i%WIDTH)*9,dy=(j/WIDTH-i/WIDTH)*9;
                g.fill(cx+Math.min(dx,0)-1,cy+Math.min(dy,0)-1,cx+Math.max(dx,0)+2,cy+Math.max(dy,0)+2,0xffde9649);
            }
            boolean pin=part=='I'||part=='O';
            int r=part=='+'?3:6;
            g.fill(cx-r,cy-r,cx+r,cy+r,pin?0xff9eeed7:0xffe9b96e);
            if (part!='+') g.text(font,""+part,cx-3,cy-4,0xff152428,false);
        }
        g.text(font,label(compiled.status()),x+10,y+161,compiled.valid()?0xff82e1b6:0xffffb28e,false);
        g.text(font,label("pcb_hint"),x+10,y+183,0xffa2b7c2,false);
        super.extractRenderState(g,mx,my,partial);
    }

    private void paint(int i,int button) {
        if (i<0) return;
        cells[i]=button==MOUSE_BUTTON_RIGHT ? '.' : (analog?ANALOG_PARTS:PARTS).charAt(tool);
        compiled=check(new String(cells),analog);
        save.active=compiled.valid();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        drawing=-1;
        int i=index(e.x(),e.y());
        if (i<0 || e.button()!=MOUSE_BUTTON_LEFT && e.button()!=MOUSE_BUTTON_RIGHT) return super.mouseClicked(e,twice);
        drawing=e.button();
        paint(i,drawing);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent e) {
        boolean painted=drawing==e.button();
        drawing=-1;
        return super.mouseReleased(e) || painted;
    }

    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        if (drawing!=e.button()) return super.mouseDragged(e,dx,dy);
        paint(index(e.x(),e.y()),drawing);
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}

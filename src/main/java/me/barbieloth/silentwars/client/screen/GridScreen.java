package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.industry.GridMenu;
import me.barbieloth.silentwars.industry.GridNode;
import me.barbieloth.silentwars.industry.Industry;
import me.barbieloth.silentwars.industry.Industry.Device;
import me.barbieloth.silentwars.industry.ThermalGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class GridScreen extends AbstractContainerScreen<GridMenu> {
    private static final int PAPER=0xffeee5ca, MUTED=0xffbfbda9, DARK=0xff1d211e, AMBER=0xffffc269;
    private Button control;
    private Button output;
    private Button waveform;
    private List<Component> inputGuide=List.of();

    public GridScreen(GridMenu menu, Inventory inv, Component title) {
        super(menu,inv,title,206,210);
    }

    private static MutableComponent label(String name,Object... args) {
        return Component.translatable("grid.silentwars."+name,args);
    }

    private Component buttonText() {
        if (menu.device==Device.GRID_TRANSFORMER) {
            int ratio=menu.turnsRatio()-2;
            return label("turns_ratio",1<<Math.max(0,-ratio),1<<Math.max(0,ratio));
        }
        if (!menu.device.source()) return label(menu.enabled()?"enabled":"disabled");
        boolean sine=menu.device==Device.CREATIVE_VOLTAGE_SOURCE && menu.waveformAvailable() && menu.waveform()!=0;
        return label(sine?"waveform_peak":"power_set",menu.voltage());
    }

    @Override protected void init() {
        super.init();
        control=null;
        output=null;
        waveform=null;
        inputGuide=buildInputGuide();
        if (menu.canConfigure() && (menu.device.source() || menu.device.programmable() || menu.device==Device.GRID_TRANSFORMER)) {
            control=addRenderableWidget(Button.builder(buttonText(),b -> {
                if (minecraft.gameMode!=null)
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                            menu.device==Device.GRID_TRANSFORMER?3:menu.device.source()?0:1);
            }).bounds(leftPos+108,topPos+46,84,19).build());
        }
        if (menu.device==Device.CREATIVE_VOLTAGE_SOURCE && menu.canConfigure()) {
            output=addRenderableWidget(Button.builder(outputText(),b -> {
                if (minecraft.gameMode!=null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1);
            }).bounds(leftPos+108,topPos+79,84,19).build());
            waveform=addRenderableWidget(Button.builder(waveformText(),b -> {
                if (minecraft.gameMode!=null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,2);
            }).bounds(leftPos+14,topPos+58,86,19).build());
            waveform.visible=menu.waveformAvailable();
        }
    }

    private List<Component> buildInputGuide() {
        var recipes=Industry.electronicsProcesses(menu.device);
        if (recipes.isEmpty()) return List.of();
        var lines=new ArrayList<Component>();
        lines.add(label("electronics_inputs"));
        for (var recipe:recipes) {
            var input=new ItemStack(Industry.item(recipe.input())).getHoverName();
            var product=new ItemStack(Industry.item(recipe.product())).getHoverName();
            lines.add(label("electronics_result",input,recipe.count(),product));
        }
        return List.copyOf(lines);
    }

    @Override protected void extractTooltip(GuiGraphicsExtractor graphics,int mouseX,int mouseY) {
        super.extractTooltip(graphics,mouseX,mouseY);
        if (!inputGuide.isEmpty() && hoveredSlot==menu.getSlot(0) && !hoveredSlot.hasItem()
                && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font,inputGuide,Optional.empty(),mouseX,mouseY);
        } else if (menu.device==Device.THERMAL_GENERATOR && mouseX>=leftPos+107 && mouseX<leftPos+195
                && mouseY>=topPos+66 && mouseY<topPos+78) {
            graphics.setTooltipForNextFrame(font,structureGuide(),Optional.empty(),mouseX,mouseY);
        }
    }

    private List<Component> structureGuide() {
        var guide=new ArrayList<Component>();
        guide.add(label("structure_guide"));
        for (var part:ThermalGenerator.Part.values()) {
            var name=new ItemStack(Industry.item(part.id)).getHoverName();
            boolean installed=(menu.generatorStructure() & part.bit())!=0;
            guide.add(label("structure_part",name,part.behind,part.above)
                    .withStyle(installed?ChatFormatting.GREEN:ChatFormatting.RED));
        }
        return guide;
    }

    private Component waveformText() {
        return label("waveform_"+menu.waveform());
    }

    private Component outputText() {
        return label(menu.enabled()?"source_on":"source_off");
    }

    @Override protected void containerTick() {
        super.containerTick();
        if (output!=null) output.setMessage(outputText());
        if (waveform!=null) {
            waveform.visible=menu.waveformAvailable();
            waveform.setMessage(waveformText());
        }
        if (control!=null) control.setMessage(buttonText());
    }

    private void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int color) {
        g.fill(leftPos+x,topPos+y,leftPos+x+w,topPos+y+h,color);
    }

    private void bar(GuiGraphicsExtractor g,int x,int y,int w,int h,int amount,int max,int color) {
        rect(g,x,y,w,h,0xff141713);
        int length=max==0 ? 0 : (w-2)*Math.clamp(amount,0,max)/max;
        if (length>0) rect(g,x+1,y+1,length,h-2,color);
        for (int i=6;i<w;i+=6) rect(g,x+i,y,1,h,0x8831322b);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta) {
        rect(g,0,0,206,210,0xff171916);
        rect(g,1,1,204,208,0xff908b79);
        rect(g,2,2,202,206,0xff474c43);
        rect(g,4,4,198,19,0xff272b26);
        rect(g,7,26,192,81,0xff333832);
        rect(g,9,28,188,43,0xff282d28);
        rect(g,9,74,188,31,0xff202520);
        rect(g,10,10,5,6,menu.running()?0xffa8d77c:0xff88684c);
        for(int x:new int[]{5,197}) for(int y:new int[]{5,202}) {
            rect(g,x,y,3,3,0xffb6af97);
            rect(g,x,y+1,3,1,DARK);
        }
        if (menu.device.machine()) {
            bar(g,50,53,28,6,menu.progress(),100,AMBER);
            for(int i=0;i<3;i++) rect(g,76+i,52+i,1,7-2*i,PAPER);
        } else if (menu.device.fueledGenerator()) {
            bar(g,62,48,6,16,menu.progress(),100,AMBER);
        }
        if (menu.device==Device.GRAPH_PLOTTER) graph(g);
        if (!menu.device.boardSocket() && menu.device!=Device.GRAPH_PLOTTER
                && menu.device!=Device.CREATIVE_VOLTAGE_SOURCE && menu.device!=Device.GRID_TRANSFORMER) bar(g,15,91,176,8,menu.energy(),menu.capacity(),0xffadc588);
        for(var slot:menu.slots) {
            int x=slot.x,y=slot.y;
            rect(g,x-1,y-1,18,18,0xff75776b);
            rect(g,x-1,y-1,17,17,0xff141714);
            rect(g,x,y,16,16,y<100?0xff171a17:0xff313630);
        }
    }

    private void graph(GuiGraphicsExtractor g) {
        rect(g,14,45,159,48,0xffe4d5af);
        for (int i=0;i<5;i++) rect(g,14,46+11*i,159,1,0xffbaad8a);
        for (int i=0;i<8;i++) rect(g,16+20*i,45,1,48,0xffbaad8a);
        int previous=90;
        for (int i=0;i<GridNode.GRAPH_SAMPLES;i++) {
            int y=68-22*menu.graphSample(i)/GridNode.GRAPH_SCALE;
            int x=16+5*i;
            if (i>0) rect(g,x,Math.min(y,previous),1,Math.abs(y-previous)+1,DARK);
            rect(g,x,y,i+1==GridNode.GRAPH_SAMPLES?1:5,1,DARK);
            previous=y;
        }
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g,int mx,int my) {
        g.text(font,font.plainSubstrByWidth(title.getString(),174),20,10,PAPER,false);
        var d=menu.device;
        if (d==Device.GRAPH_PLOTTER) {
            int sample=menu.graphSample(GridNode.GRAPH_SAMPLES-1);
            g.text(font,label("graph_voltage",(sample<0?"−":"")+Math.abs(sample/10)+"."+Math.abs(sample%10)),15,33,PAPER,false);
            g.text(font,"240",176,45,PAPER,false);
            g.text(font,"0",176,66,PAPER,false);
            g.text(font,"−240",176,86,PAPER,false);
            g.text(font,label("graph_time"),16,95,MUTED,false);
        } else if (d==Device.CREATIVE_VOLTAGE_SOURCE) {
            g.text(font,label("unlimited"),16,35,MUTED,false);
            g.text(font,buttonText(),16,48,PAPER,false);
            g.text(font,menu.watts()+" W",16,84,AMBER,false);
            if (!menu.canConfigure()) g.text(font,outputText(),110,84,PAPER,false);
        } else if (d==Device.GRID_TRANSFORMER) {
            g.text(font,label("isolated_windings"),16,36,PAPER,false);
        } else if (d.machine()) {
            g.text(font,label("feed"),17,33,MUTED,false);
            g.text(font,label("product"),74,33,MUTED,false);
            g.text(font,label(menu.status()),123,34,AMBER,false);
            g.text(font,menu.progress()+" %",123,51,PAPER,false);
        } else {
            var name=d.boardSocket()?"pcb_slot":d.fueledGenerator()?"fuel":"charge";
            g.text(font,label(name),16,33,MUTED,false);
            if (d.source() && !d.fueledGenerator())
                g.text(font,(100L*menu.energy()/Math.max(1,menu.capacity()))+" %",16,51,PAPER,false);
            if (d.fueledGenerator()) g.text(font,menu.progress()+"%",73,52,AMBER,false);
            boolean thermal=d==Device.THERMAL_GENERATOR;
            String status=thermal && menu.generatorStructure()!=ThermalGenerator.COMPLETE ? "structure_incomplete" : menu.status();
            g.text(font,label(d.programmable()?"control":status),110,33,MUTED,false);
            if (thermal) {
                int mask=menu.generatorStructure();
                var sections=label("structure_sections",Integer.bitCount(mask),Integer.bitCount(ThermalGenerator.COMPLETE));
                g.text(font,sections,110,68,mask==ThermalGenerator.COMPLETE?PAPER:AMBER,false);
            }
        }
        if (d.programmable()) {
            g.text(font,label("input_signal",menu.signal()),16,80,PAPER,false);
            g.text(font,Component.translatable(menu.running()?"grid.silentwars.on":"grid.silentwars.off"),16,93,AMBER,false);
        } else if (d==Device.GRID_TRANSFORMER) {
            g.text(font,label("transformer_hint"),16,87,MUTED,false);
        } else if (d==Device.ANALOG_BOARD_SOCKET) {
            g.text(font,label("analog_series"),16,87,MUTED,false);
        } else if (d!=Device.GRAPH_PLOTTER && d!=Device.CREATIVE_VOLTAGE_SOURCE) {
            g.text(font,menu.energy()+" / "+menu.capacity()+" J",15,79,PAPER,false);
            String power=menu.watts()+" W";
            g.text(font,power,190-font.width(power),79,AMBER,false);
        }
        g.text(font,playerInventoryTitle,22,112,PAPER,false);
        var lines=label("lines",menu.links());
        g.text(font,lines,183-font.width(lines),112,MUTED,false);
    }
}

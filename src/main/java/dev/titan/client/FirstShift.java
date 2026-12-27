package dev.titan.client;

import dev.titan.Titan;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import static dev.titan.client.WorkshopUi.*;

/** The lesson is local to one visit and never touches a player's inventory. */
final class FirstShift {
    static final int COUNT=5;
    private static final int CARD_X=120, CARD_Y=91, GRID_X=7, GRID_Y=7, CELL=24;
    private final FirstShiftArt art=new FirstShiftArt();
    private final ItemStack example=new ItemStack(Titan.MINI.get());
    private final ItemStack[] cells=new ItemStack[10];
    private final Button[] slots=new Button[9];
    final boolean automatic;
    int page;
    private int selected=-1,ticks;
    private boolean recipe;

    FirstShift(boolean automatic) { this.automatic=automatic; }

    static Component tr(String suffix,Object... args) {
        return Component.translatable("titan.intro."+suffix,args);
    }
    private Component title() { return tr(page+".title"); }
    private Component text() {
        if(page==1 && !recipe) return tr("missing");
        return page==COUNT-1 ? tr(page+".body",SettingsClient.binding()) : tr(page+".body");
    }
    Component narration() {
        return tr("step",page+1,COUNT).copy().append(". ").append(title()).append(". ").append(text());
    }
    void turn(int delta) {
        page+=delta;
        ticks=0;
        selected=-1;
    }
    void tick() {
        ticks++;
        if(page==1 && ticks%10==0) refreshRecipe();
    }
    float time(float partial,boolean animate) { return animate ? (ticks+partial)/20f : 60; }

    // Transparent keyboard targets use the same grid as the live data-pack recipe.
    void ingredients(int left,int top,java.util.function.Consumer<Button> add) {
        if(page!=1) return;
        for(int i=0;i<slots.length;i++) {
            int index=i;
            var b=new Button(left+CARD_X+GRID_X+CELL*(i%3),top+CARD_Y+GRID_Y+CELL*(i/3),
                CELL,CELL,Component.empty(),button->selected=selected==index ? -1 : index,s->s.get()) {
                @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {}
            };
            slots[i]=b;
            add.accept(b);
        }
        refreshRecipe();
    }
    private void refreshRecipe() {
        recipe=RecipesScreen.fillGrid("mini_quarry",example,cells);
        for(int i=0;i<slots.length;i++) {
            var b=slots[i];
            b.active=b.visible=recipe && !cells[i].isEmpty();
            if(b.active) b.setMessage(Component.literal(required(i)+" × ").append(cells[i].getHoverName()));
            else if(selected==i) selected=-1;
        }
    }
    private int required(int index) {
        int count=0;
        for(int i=0;i<9;i++) if(ItemStack.isSameItemSameTags(cells[index],cells[i])) count++;
        return count;
    }

    void draw(GuiGraphics g,Font font,int mx,int my,float seconds) {
        // The speech is readable immediately. Only the pointer, diagram and progress strip move.
        int bob=seconds>=.32f ? 0 : Math.round(3*(1-seconds/.32f)*(1-seconds/.32f));
        paper(g,118,9+bob,179,75);
        for(int row=-7;row<=7;row++) {
            int x=110+Math.abs(row), y=35+row+bob;
            g.fill(x,y,121,y+1,INK);
            if(Math.abs(row)<7) g.fill(x+2,y,122,y+1,PAPER);
        }
        fit(g,font,title().copy().withStyle(ChatFormatting.BOLD),126,17+bob,130,0xff87481c);
        var num=Component.literal((page+1)+" / "+COUNT);
        g.drawString(font,num,289-font.width(num),17+bob,0xff865225,false);
        g.fill(126,30+bob,289,31+bob,0xffddb477);
        lines(g,font,text(),126,33+bob,163,45,BROWN);
        g.fill(118,89,297,179,INK);
        var p=g.pose();
        p.pushPose();
        p.translate(CARD_X,CARD_Y,0);
        if(page==1) craft(g,font,mx-CARD_X,my-CARD_Y,seconds);
        else art.draw(g,page,seconds);
        p.popPose();
        // Five lamps along the bottom of the mechanic's portrait.
        int length=page*20+Math.round(14*Math.min(1,seconds*3));
        g.fill(17,169,101,172,INK);
        g.fill(17,170,17+Math.min(84,length),171,GOLD);
        for(int i=0;i<COUNT;i++) {
            int x=19+20*i;
            g.fill(x-5,165,x+5,175,INK);
            g.fill(x-3,167,x+3,173,i<page ? MINT : i==page ? GOLD : RIM);
            if(i==page) g.fill(x-2,167,x+2,169,0xffffefae);
        }
    }

    private void craft(GuiGraphics g,Font font,int mx,int my,float seconds) {
        g.fill(0,0,175,86,RECESS);
        if(!recipe) {
            g.renderItem(example,79,24);
            centeredFit(g,font,example.getHoverName(),87,50,155,GOLD);
            return;
        }
        int hot=-1;
        for(int i=0;i<9;i++) {
            if(slots[i].visible && (slots[i].isFocused() || mx>=GRID_X && my>=GRID_Y &&
                mx<GRID_X+3*CELL && my<GRID_Y+3*CELL && (mx-GRID_X)/CELL+3*((my-GRID_Y)/CELL)==i)) hot=i;
        }
        int mark=selected>=0 ? selected : hot;
        for(int i=0;i<9;i++) {
            int x=GRID_X+CELL*(i%3),y=GRID_Y+CELL*(i/3);
            boolean highlight=mark>=0 && ItemStack.isSameItemSameTags(cells[mark],cells[i]);
            g.fill(x,y,x+24,y+24,i==hot ? IVORY : highlight ? MINT : INK);
            g.fill(x+2,y+2,x+22,y+22,highlight ? 0xff336d61 : 0xff797c8a);
            g.fill(x+2,y+2,x+22,y+3,0x60000000);
            float t=Math.max(0,1-(seconds-i*.038f)*5);
            if(t<1) g.renderItem(cells[i],x+4,y+4-Math.round(t*t*4));
        }
        int dx=seconds<.6f ? -Math.round(4*(1-seconds/.6f)) : 0;
        g.fill(85+dx,39,97+dx,43,GOLD);
        for(int k=-6;k<=6;k++) g.fill(95+dx,41+k,102+dx-Math.abs(k),42+k,GOLD);
        int x=118;
        g.fill(x,10,x+39,49,GOLD);
        g.fill(x+2,12,x+37,47,INK);
        var p=g.pose();
        p.pushPose();
        p.translate(x+4,14,0);
        p.scale(2,2,1);
        g.renderItem(cells[9],0,0);
        p.popPose();
        Component info=mark>=0 ? slots[mark].getMessage() : cells[9].getHoverName();
        lines(g,font,info,91,53,80,26,mark>=0 ? MINT : IVORY);
    }
}

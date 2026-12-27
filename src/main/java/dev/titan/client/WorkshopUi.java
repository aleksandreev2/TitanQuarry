package dev.titan.client;

import dev.titan.Mechanic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;

/** Shared drawing helpers for the workshop, dialogue and machine controls. */
final class WorkshopUi {
    static final int INK=0xff161720,STEEL=0xff393b48,RIM=0xff777888,RECESS=0xff242731,
        GOLD=0xffffbe40,PAPER=0xfffff0cd,IVORY=0xfffff7e7,MINT=0xff80ecb5,
        BROWN=0xff382618,MUTED=0xffcacbd6,AQUA=0xff76e5ed,RED=0xffff987e;
    private WorkshopUi() {}

    // A maxLength of 3 turns a pasted 1280 into an actionable 128. Keep excess
    // digits visible and reject the entire value, including input too big for int.
    static void numeric(EditBox field) {
        field.setMaxLength(32);
        field.setFilter(s->s.chars().allMatch(c->c>='0' && c<='9'));
    }
    static int number(EditBox field,int digits) {
        String s=field.getValue();
        return s.isEmpty() || s.length()>digits ? 0 : Integer.parseInt(s);
    }

    static void frame(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x+2,y+5,x+w+2,y+h+3,0x68000000);
        g.fill(x,y,x+w,y+h,INK);
        g.fill(x+1,y+1,x+w-1,y+h-2,RIM);
        g.fill(x+2,y+2,x+w-2,y+h-3,STEEL);
        g.fill(x+2,y+2,x+w-2,y+3,0xff999ba4);
        for(int a:new int[]{x+4,x+w-6}) for(int b:new int[]{y+4,y+h-7}) {
            g.fill(a,b,a+2,b+3,INK);
            g.fill(a,b,a+2,b+1,RIM);
        }
    }

    static void paper(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x,y,x+w,y+h,INK);
        g.fill(x+1,y+1,x+w-1,y+h-2,0xffc19155);
        g.fill(x+2,y+2,x+w-2,y+h-4,PAPER);
        g.fill(x+2,y+2,x+w-2,y+4,0xfffff9eb);
    }

    static void bubble(GuiGraphics g) {
        paper(g,118,9,179,67);
        for(int row=-8;row<=8;row++) {
            int x=109+Math.abs(row);
            g.fill(x,41+row,121,42+row,INK);
            if(Math.abs(row)<8) g.fill(x+2,41+row,122,42+row,PAPER);
        }
    }

    static void button(GuiGraphics g,int x,int y,int w,int h,boolean active,boolean hot,boolean gold) {
        hot&=active;
        gold&=active;
        int fill=!active ? 0xff424450 : gold ? hot ? 0xffffd573 : GOLD : hot ? 0xff696d7c : 0xff505361;
        g.fill(x,y,x+w,y+h,hot ? IVORY : INK);
        g.fill(x+1,y+1,x+w-1,y+h-1,fill);
        g.fill(x+1,y+1,x+w-1,y+2,gold ? 0xffffe79c : active ? 0xff858794 : 0xff5c5e6b);
        g.fill(x+1,y+h-3,x+w-1,y+h-1,gold ? 0xffbf741c : 0xff292a35);
    }

    static void centered(GuiGraphics g,Font f,Component text,int x,int y,int color) {
        g.drawString(f,text,x-f.width(text)/2,y,color,false);
    }
    static void centeredFit(GuiGraphics g,Font f,Component text,int x,int y,int maxWidth,int color) {
        fit(g,f,text,x-Math.min(f.width(text),maxWidth)/2,y,maxWidth,color);
    }
    static void fit(GuiGraphics g,Font f,Component text,int x,int y,int maxWidth,int color) {
        float scale=Math.min(1f,maxWidth/(float)Math.max(1,f.width(text)));
        g.pose().pushPose();
        g.pose().translate(x,y+Math.round(4*(1-scale)),0);
        g.pose().scale(scale,scale,1);
        g.drawString(f,text,0,0,color,false);
        g.pose().popPose();
    }
    static void lines(GuiGraphics g,Font f,Component message,int x,int y,int width,int height,int color) {
        var lines=f.split(message,width);
        if(lines.isEmpty()) return;
        // Reflow at a slightly wider virtual width before scaling a long translation.
        // Otherwise a single extra line can shrink the whole paragraph unnecessarily.
        float scale=1;
        if(lines.size()*10>height+2) {
            scale=(float)Math.sqrt((height+2f)/(lines.size()*10));
            lines=f.split(message,(int)(width/scale));
        }
        int leading=lines.size()*11*scale<=height+2 ? 11 : 10;
        scale=Math.min(scale,(height+2f)/(lines.size()*leading));
        var p=g.pose();
        p.pushPose();
        p.translate(x,y+Math.round((height-(lines.size()*leading-2)*scale)/2f),0);
        p.scale(scale,scale,1);
        int offset=0;
        for(var line:lines) {
            g.drawString(f,line,0,offset,color,false);
            offset+=leading;
        }
        p.popPose();
    }

    static Villager portrait(Level level) {
        var actor=EntityType.VILLAGER.create(level);
        Mechanic.mark(actor);
        return actor;
    }

    static void drawPortrait(GuiGraphics g,Font font,Villager portrait,int left,int top,int mx,int my) {
        g.pose().pushPose();
        g.pose().translate(left,top,0);
        workshop(g,font);
        g.pose().popPose();
        g.enableScissor(left+11,top+11,left+107,top+134);
        float turn=Mth.clamp((left+57-mx)/220f,-.75f,.5f);
        float tilt=Mth.clamp((top+55-my)/470f,-.22f,.18f);
        InventoryScreen.renderEntityInInventoryFollowsAngle(g,left+59,top+195,84,turn,tilt,portrait);
        g.disableScissor();
    }

    // Sunset over the quarry. Pixel silhouettes and a truss frame the live portrait.
    private static void workshop(GuiGraphics g,Font font) {
        g.fill(9,9,109,156,INK);
        g.fill(10,10,108,155,0xffaf6b29);
        g.fillGradient(11,11,107,134,0xff874348,0xffffc45d);
        g.fill(14,41,33,44,0xffffb56f);
        g.fill(21,38,39,41,0xfffca96c);
        g.fill(86,49,107,52,0xffffbc69);
        g.fill(80,52,98,54,0xffffbb66);
        g.fill(17,62,38,77,0xffffeaa0);
        g.fill(20,59,35,80,0xffffeaa0);
        for(int i=0;i<16;i++) {
            int x=11+i*6,y=94-(i*17%13);
            g.fill(x,y,x+6,134,0xffa64e31);
            g.fill(x,y+18,x+6,134,0xff583035);
        }
        for(int x:new int[]{11,95}) {
            g.fill(x,11,x+2,134,0xff432531);
            g.fill(x+10,11,x+12,134,0xff432531);
            for(int y=14;y<130;y+=22) for(int i=0;i<10;i++) {
                g.fill(x+i+1,y+i,x+i+3,y+i+3,0xff432531);
                g.fill(x+i+1,y+20-i,x+i+3,y+22-i,0xff432531);
            }
        }
        g.fill(11,11,107,15,0xff452936);
        g.fill(11,17,107,19,0xff673338);
        g.fill(86,15,87,72,0xff593034);
        g.fill(83,69,90,75,0xff452936);
        g.fill(86,74,88,79,0xff452936);
        g.fill(83,78,88,80,0xff452936);
        g.fill(82,76,84,79,0xff452936);
        g.fill(10,134,108,155,INK);
        g.fill(11,135,107,154,GOLD);
        g.fill(11,135,107,136,0xffffe9a3);
        g.fill(11,152,107,154,0xffc8791d);
        for(int x:new int[]{15,92}) for(int i=0;i<9;i++)
            g.fill(x+5-i/2,140+i,x+9-i/2,141+i,0xff744421);
        centeredFit(g,font,Component.translatable("titan.mechanic.name").withStyle(ChatFormatting.BOLD),59,140,92,INK);
    }
}

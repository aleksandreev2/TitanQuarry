package dev.titan.client;

import dev.titan.Titan;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static dev.titan.client.WorkshopUi.*;

/** Small cutaway plates for the workshop manual. Coordinates are local to the 102 x 104 print. */
final class GuideIllustration {
    private static final int SUN=0xffffe9a2, BRASS=0xffb95f1e, IRON=0xff9495a4,
        DARK=0xff28232f, LINE=0xff282031, GLOW=0xff59f7e2;
    private final GuiGraphics g;
    private boolean wall;
    private final ItemStack[] cells;

    private GuideIllustration(GuiGraphics graphics,ItemStack[] cells) { g=graphics; this.cells=cells; }

    @SuppressWarnings("deprecation")
    static void draw(GuiGraphics g,GuidePage page,ItemStack[] cells) {
        java.util.Arrays.fill(cells,ItemStack.EMPTY);
        // In 1.20.1 an unmanaged fill flushes the GUI buffer for every tiny highlight.
        g.drawManaged(()->new GuideIllustration(g,cells).paint(page));
    }

    private void paint(GuidePage page) {
        sky();
        switch(page.id) {
            case "start" -> recipe(page.recipe,new ItemStack(Titan.MINI.get()),GLOW);
            case "super" -> recipe(page.recipe,new ItemStack(Titan.ADVANCED.get()),0xffff8840);
            case "colossus" -> recipe(page.recipe,new ItemStack(Titan.COLOSSUS.get()),0xffdda2ff);
            case "beer" -> recipe(page.recipe,new ItemStack(Titan.BEER.get()),GOLD);
            case "modules" -> recipe(page.recipe,dev.titan.Upgrade.TURBINE.stack(),GLOW);
            case "tablet" -> recipe(page.recipe,new ItemStack(Titan.TABLET.get()),AQUA);
            case "side_drill" -> recipe(page.recipe,dev.titan.Upgrade.SIDE_DRILL.stack(),GOLD);
            case "hammer", "mechanic", "repair", "treat" -> lesson(page.id);
            default -> cutaway(page.id);
        }
    }

    // The tunnel uses the same working parts mounted sideways against the wall.
    private void box(int x,int y,int w,int h,int color) {
        if(wall) {
            int ox=x,ow=w;
            x=y; y=103-ox-ow; w=h; h=ow;
        }
        int l=Math.max(0,x),t=Math.max(0,y),r=Math.min(102,x+w),b=Math.min(104,y+h);
        if(l<r && t<b) g.fill(l,t,r,b,color);
    }
    private void panel(int x,int y,int w,int h,int color) {
        box(x,y,w,h,INK);
        box(x+1,y+1,w-2,h-2,color);
        box(x+1,y+1,w-2,1,0x58ffffff);
        box(x+1,y+h-3,w-2,2,0x45000000);
    }
    private void item(ItemStack stack,int x,int y,int size) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        pose.scale(size/16f,size/16f,1);
        g.renderItem(stack,0,0);
        pose.popPose();
    }
    private void glint(int x,int y,int color) {
        box(x-2,y,5,1,color);
        box(x,y-2,1,5,color);
        box(x,y,1,1,IVORY);
    }
    private void right(int x,int y) {
        box(x,y-2,12,5,INK);
        box(x,y-1,10,3,GOLD);
        for(int i=-6;i<=6;i++) box(x+6,y+i,7-Math.abs(i),1,GOLD);
    }
    private void arrow(int x,int y,int sign) {
        box(x-2,y-6,5,13,INK);
        box(x-1,y-6,3,13,GOLD);
        for(int i=0;i<6;i++) box(x-5+i,y+sign*(i+2),11-2*i,1,GOLD);
    }

    private void sky() {
        g.fillGradient(0,0,102,104,0xff5e4066,0xffed8151);
        g.fillGradient(0,0,102,61,0xff914356,0xffffd068);
        box(68,5,17,23,SUN); box(65,8,23,17,SUN);
        box(27,8,23,2,0xffe38961); box(31,6,10,2,0xffe38961);
        box(79,13,21,2,0xffffbb6a); box(55,17,17,2,0xffffbe65);
        for(int i=0;i<15;i++) {
            int y=31-i*19%12;
            box(i*7,y,9,41-y,0xffb35c45);
            box(i*7,y+11,9,47-y,0xff743747);
        }
        for(int x:new int[]{5,10,91}) {
            box(x,15,4,31,0xff683544); box(x-1,14,6,2,0xff532a3e);
            box(x,18,4,2,0xffb76447); box(x+2,9,5,3,0x66ffd6a2);
            box(x+5,6,6,3,0x48ffd6a2);
        }
        box(0,48,102,14,0xff51293a);
    }

    private void earth(boolean large,boolean stop) {
        box(0,59,102,45,0xff39303b);
        for(int j=0;j<5;j++) for(int i=0;i<11;i++) {
            int x=i*10-(j%2)*4,y=59+j*9;
            int tone=(i*31+j*17)%5;
            int color=stop && j>=4 ? 0xff292830 : j==0 ? 0xff925033 : 0xff56505b+0x040404*tone;
            box(x,y,10,8,color);
            box(x+1,y+1,5,1,0x22ffffff);
            box(x+6,y+4,3,2,0x22000000);
            if(stop && j>=4) {
                box(x,y,4,3,0xff61606b); box(x+6,y+5,4,3,0xff767782);
                box(x+2,y+4,3,3,INK);
            } else if(j>0 && tone==1) {
                int ore=j%2==0 ? AQUA : GOLD;
                box(x+2,y+3,3,2,ore);box(x+6,y+5,2,2,ore);
            }
        }
        int edge=large ? 10 : 23;
        box(0,58,102,2,0xffd18a46);
        box(edge,58,102-edge*2,37,INK);
        box(edge+2,60,98-edge*2,35,0xff282735);
        for(int i=0;i<4;i++) {
            box(edge+2,61+i*9,98-edge*2,2,0xff343142);
            box(edge+4,63+i*9,3,3,0xff484252);
            box(95-edge,65+i*9,4,2,0xff3d394b);
        }
    }

    private void lamp(int x,int y) {
        box(x-3,y-3,13,11,0x28ffbc3a);
        box(x-1,y-1,9,8,BRASS);
        box(x,y,7,5,GOLD);
        box(x+1,y,5,4,IVORY);
        for(int i=0;i<5;i++) box(x-i,y+5+i*3,7+2*i,3,0x35ffd268-i*0x08000000);
    }
    private void rig(boolean paused) {
        for(int x:new int[]{11,81}) {
            panel(x,25,10,32,STEEL);
            box(x+2,29,3,23,IRON);
            panel(x-2,35,14,12,GOLD);
            box(x,41,10,3,BRASS);
            panel(x-4,53,18,6,STEEL);
            box(x,54,10,2,GOLD);
        }
        for(int i=0;i<12;i++) {
            box(17+2*i,22-i,4,2,LINE);
            box(82-2*i,22-i,4,2,LINE);
        }
        panel(7,22,88,12,GOLD);
        box(9,26,84,4,BRASS);
        for(int x:new int[]{11,69}) for(int i=0;i<4;i++)
            box(x+i*5,25,3,6,LINE);
        panel(35,12,32,26,STEEL);
        panel(38,15,26,18,GOLD);
        box(43,18,16,10,INK);
        for(int i=0;i<4;i++) box(44+i*4,19,2,8,IRON);
        box(41,31,20,2,BRASS);
        for(int x:new int[]{9,31,38,62,68,90}) box(x,23,2,2,SUN);
        lamp(24,35);lamp(71,35);
        panel(7,43,19,15,BRASS);
        panel(9,44,15,10,STEEL);
        box(11,46,11,5,INK);
        box(12,47,6,2,paused ? RED : GLOW);
        box(20,47,1,3,IVORY);
        box(11,54,3,2,INK);box(16,54,3,2,INK);
    }

    private void drill(int tip,boolean stopped) {
        int y=tip-26;
        for(int x:new int[]{43,55}) {
            box(x,37,4,y-37,INK);
            box(x+1,37,2,y-37,IRON);
        }
        panel(39,y,24,13,STEEL);
        panel(41,y+2,20,8,GOLD);
        for(int i=0;i<3;i++) box(45+i*5,y+4,3,3,INK);
        for(int i=0;i<7;i++) {
            int w=8-i;
            box(51-w,y+12+2*i,w*2,2,i%2==0 ? IRON : 0xff535560);
            box(52-w,y+12+2*i,2,2,IVORY);
        }
        if(!stopped) {
            glint(39,tip-6,GOLD); glint(60,tip-2,GOLD);
            box(43,tip-1,3,2,SUN);box(62,tip-9,2,3,BRASS);
        }
    }

    private void cutaway(String page) {
        if(page.equals("tunnel")) box(59,0,43,104,0xff39303b);
        wall=page.equals("tunnel");
        boolean stop=page.equals("stops"),pause=page.equals("pause");
        boolean model=page.equals("creative") || page.equals("titan");
        earth(model,stop);
        rig(pause);
        drill(stop ? 95 : pause ? 66 : 81,stop || pause);
        if(page.equals("bounds") || model) {
            int x=model ? 9 : 22;
            box(x,58,102-x*2,1,GLOW); box(x,94,102-x*2,1,GLOW);
            for(int i:new int[]{x,101-x}) {
                box(i,58,1,37,GLOW);
                for(int j:new int[]{58,94}) box(i-1,j-1,3,3,IVORY);
            }
        }
        if(wall || page.equals("shaft")) arrow(68,76,1);
        wall=false;
        switch(page) {
            case "fuel", "storage" -> {
                boolean fuel=page.equals("fuel");
                panel(12,67,78,29,STEEL);
                panel(16,70,23,23,0xffab865a);
                item(new ItemStack(fuel ? Items.COAL : Items.IRON_INGOT),18,72,19);
                right(44,81);
                panel(62,70,23,23,INK);
                if(fuel) for(int i=0;i<10;i++) box(69+i,74+i*2/3,1,15-2*(i*2/3),MINT);
                else item(new ItemStack(Items.CHEST),64,72,19);
            }
            case "pause" -> {
                panel(39,71,24,21,BRASS);
                box(45,75,4,12,IVORY);box(53,75,4,12,IVORY);
                arrow(71,80,-1);
            }
            case "stops" -> {
                panel(61,67,15,15,RED);
                box(66,72,5,5,INK);
            }
            case "creative", "titan" -> {
                boolean creative=page.equals("creative");
                panel(13,65,27,27,creative ? AQUA : GOLD);
                item(new ItemStack(creative ? Titan.CREATIVE.get() : Titan.ITEM.get()),15,67,23);
                right(67,81);
            }
        }
    }

    private void workshop() {
        box(0,24,102,80,DARK);
        for(int x=0;x<102;x+=9) {
            box(x,25,8,58,0xff6b3b33);
            box(x,26,1,56,0xff895038);
            box(x+4,31+x%6,2,14,0x33000000);
        }
        panel(0,20,102,7,0xff945737);
        for(int x:new int[]{1,95}) panel(x,0,6,84,0xff58302f);
        box(19,0,2,12,INK);
        box(15,9,10,4,LINE);
        lamp(16,12);
        box(0,81,102,23,0xff432732);
        box(0,81,102,5,0xffc77b3e);
        box(0,81,102,1,SUN);
        for(int x:new int[]{2,44,85}) {
            panel(x,85,15,19,STEEL);
            box(x+3,89,3,3,IRON);box(x+9,96,3,3,IRON);
        }
    }

    private void recipe(String id,ItemStack output,int accent) {
        workshop();
        panel(2,24,58,58,STEEL);
        RecipesScreen.fillGrid(id,output,cells);
        for(int i=0;i<9;i++) {
            int x=4+18*(i%3),y=26+18*(i/3);
            panel(x,y,18,18,0xff847365);
            if(!cells[i].isEmpty()) {
                box(x+1,y+1,16,16,PAPER);
                item(cells[i],x+1,y+1,16);
            }
        }
        panel(60,44,13,17,INK);
        right(60,52);
        panel(72,37,29,31,accent);
        panel(74,39,25,26,RECESS);
        item(cells[9],75,40,23);
        glint(79,31,accent);glint(94,71,accent);
        item(new ItemStack(Items.CRAFTING_TABLE),21,82,20);
    }

    private void villager(int x,boolean trained) {
        int skin=0xffb76d4d,shade=0xff713c31;
        panel(x+3,49,26,33,trained ? STEEL : 0xff744237);
        box(x+6,53,19,24,trained ? 0xff555668 : 0xff996344);
        box(x+5,72,21,4,INK);box(x+13,71,6,6,GOLD);
        panel(x,56,31,11,trained ? STEEL : shade);
        box(x+4,58,7,6,skin);box(x+20,58,7,6,skin);
        box(x+11,59,9,5,shade);
        panel(x+3,25,26,30,skin);
        box(x+5,29,3,21,0xffcd835a);
        box(x+23,27,4,24,shade);
        box(x+8,37,16,3,0xff462329);
        for(int dx:new int[]{7,18}) {
            box(x+dx,41,6,3,IVORY);
            box(x+dx+2,41,2,3,0xff337869);
        }
        if(trained) {
            panel(x+2,22,28,13,GOLD);
            box(x+6,20,20,4,BRASS);
            box(x+7,20,17,2,SUN);
            panel(x,31,32,5,GOLD);
            panel(x+12,23,8,9,STEEL);
            box(x+14,25,4,4,IVORY);
            box(x+2,39,28,6,LINE);
            for(int dx:new int[]{5,17}) {
                panel(x+dx,37,10,10,BRASS);
                box(x+dx+2,39,6,5,0xff388597);
                box(x+dx+2,39,3,2,AQUA);
            }
            box(x+4,52,3,4,GOLD);box(x+24,52,3,4,GOLD);
        }
        panel(x+12,43,7,12,shade);
        box(x+13,44,4,8,0xffc07a54);
    }

    private void lesson(String page) {
        workshop();
        boolean train=page.equals("mechanic"),manual=page.equals("hammer");
        boolean drink=page.equals("treat"),pay=page.equals("repair");
        if(train) villager(5,false);
        else {
            panel(5,32,35,37,STEEL);
            panel(8,35,29,30,PAPER);
            item(new ItemStack(drink ? Titan.BEER.get() : pay ? Items.EMERALD : Titan.HAMMER.get()),10,37,25);
            glint(10,31,SUN);glint(37,66,drink ? GOLD : MINT);
        }
        if(manual) {
            panel(59,33,39,39,GOLD);
            panel(62,36,33,33,RECESS);
            item(new ItemStack(Titan.ITEM.get()),64,38,29);
            glint(65,32,IVORY);glint(96,42,GOLD);
            panel(55,74,43,7,INK);
            for(int i=0;i<7;i++) box(57+6*i,76,4,3,i<5 ? MINT : STEEL);
        } else villager(64,true);
        panel(42,47,19,17,DARK);
        right(45,55);
        if(train || pay || drink) {
            panel(39,66,24,23,BRASS);
            box(41,68,20,18,RECESS);
            item(new ItemStack(train ? Titan.HAMMER.get() : Titan.ITEM.get()),42,68,18);
        }
    }
}

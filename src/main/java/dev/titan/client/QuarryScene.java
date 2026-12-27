package dev.titan.client;

import dev.titan.Rig;
import net.minecraft.client.gui.GuiGraphics;

/** A 112 by 42 pixel cutaway. The hoist follows the drill's interpolated rotation. */
final class QuarryScene {
    private static final int INK=0xff171623, STEEL=0xff494756, LIP=0xffa69a96,
        LIGHT=0xfffff2ac, OCHRE=0xffff9a27;
    private static final int[] RIDGE={14,15,17,18,17,16,16,15,14,16,15,13,14,16,18,17,16,16,15,12,13,12,14,15,14,17,18,17};

    static void draw(GuiGraphics g,int x,int y,Rig rig,float partial) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        horizon(g);
        pit(g);
        int paint=rig.tier.color;
        bridge(g,paint);
        boolean moving=rig.state==Rig.State.CUTTING;
        float angle=moving ? rig.oldAngle+(rig.angle-rig.oldAngle)*partial : 0;
        int center=56+Math.round(17*(float)Math.sin(Math.toRadians(angle/7)));
        hoist(g,center,paint,moving,(int)(angle/30));
        pose.popPose();
    }

    private static void horizon(GuiGraphics g) {
        g.fill(0,0,112,4,0xffde583c);
        g.fill(0,4,112,9,0xfff67a38);
        g.fill(0,9,112,15,0xffffac49);
        g.fill(0,15,112,23,0xffffce6a);
        g.fill(0,3,10,4,0xfff98d4b);
        g.fill(22,4,40,5,0xffffaa55);
        g.fill(26,3,32,4,0xffffaa55);
        g.fill(59,6,91,7,0xffffba57);
        g.fill(74,5,83,6,0xffffba57);
        g.fill(7,6,15,16,LIGHT);
        g.fill(6,7,16,15,LIGHT);
        g.fill(8,5,14,17,LIGHT);
        g.fill(0,12,10,13,0xffffc961);
        g.fill(11,14,25,15,0xffffc961);
        for(int i=0;i<RIDGE.length;i++) g.fill(i*4,RIDGE[i],i*4+4,23,0xffc26037);
        int plant=0xff8a3d35;
        g.fill(2,15,6,21,plant);
        g.fill(0,17,10,22,plant);
        g.fill(93,14,112,21,plant);
        g.fill(96,11,101,15,plant);
        g.fill(103,5,106,15,plant);
        g.fill(109,9,111,15,plant);
        g.fill(102,5,107,6,plant);
        g.fill(103,8,106,9,0xffef8651);
        g.fill(104,3,109,4,0xffbd533a);
        g.fill(107,1,112,3,0xffbd533a);
        for(int i=0;i<3;i++) g.fill(97+4*i,16,99+4*i,17,0xffffac43);
        // Lattice crane and counterweight across the ridge.
        g.fill(78,1,80,14,plant);
        g.fill(66,4,87,5,plant);
        g.fill(83,5,87,7,plant);
        g.fill(68,5,69,9,plant);
        for(int i=0;i<3;i++) g.fill(69+3*i,3-i,72+3*i,4-i,plant);
    }

    private static void pit(GuiGraphics g) {
        g.fill(0,20,112,42,0xffa44a33);
        g.fill(0,21,112,23,0xff713036);
        g.fill(0,23,112,42,0xff512633);
        g.fill(0,26,112,27,0xff924033);
        g.fill(0,27,112,42,0xff402232);
        g.fill(0,31,112,32,0xff743233);
        g.fill(0,32,112,42,0xff2d1f2c);
        g.fill(0,38,112,42,0xff201b29);
        for(int i=0;i<5;i++) {
            int x=i*7,y=21+i*4;
            g.fill(0,y,11+x,42,0xff4a2632);
            g.fill(101-x,y,112,42,0xff4a2632);
            g.fill(0,y,11+x,y+1,0xffec7437);
            g.fill(101-x,y,112,y+1,0xffec7437);
            g.fill(0,y+1,8+x,42,INK);
            g.fill(104-x,y+1,112,42,INK);
            g.fill(x,y+2,x+4,y+3,0xff61303a);
            g.fill(108-x,y+2,112-x,y+3,0xff61303a);
        }
        for(int i=0;i<10;i++) {
            int x=3+i*11,y=17+(i*5)%3;
            g.fill(x,y,x+1,21,0xff713036);
        }
        g.fill(0,18,112,19,0xff713036);
    }

    private static void bridge(GuiGraphics g,int paint) {
        g.fill(19,9,93,17,INK);
        g.fill(22,9,90,10,LIP);
        g.fill(22,10,90,11,paint);
        g.fill(22,15,90,16,paint);
        for(int n=0;n<16;n++) for(int i=0;i<4;i++) {
            int x=24+n*4+i,y=11+((n&1)==0 ? i : 3-i);
            g.fill(x,y,x+2,y+1,paint);
        }
        for(int x=24;x<90;x+=8) g.fill(x,11,x+1,15,STEEL);
        tower(g,20,paint);
        tower(g,92,paint);
    }

    private static void tower(GuiGraphics g,int x,int paint) {
        g.fill(x-4,10,x+4,34,INK);
        g.fill(x-3,11,x-1,33,STEEL);
        g.fill(x+1,11,x+3,33,STEEL);
        g.fill(x-3,12,x-2,31,LIP);
        for(int y=16;y<32;y+=5) g.fill(x-4,y,x+4,y+1,0xff736577);
        g.fill(x-6,30,x+6,35,INK);
        g.fill(x-5,31,x+5,32,paint);
        g.fill(x-5,8,x+5,14,INK);
        g.fill(x-4,9,x+4,12,paint);
        g.fill(x-2,9,x+2,13,STEEL);
        g.fill(x-1,9,x,12,LIP);
        g.fill(x-3,4,x+3,8,INK);
        g.fill(x-2,5,x+2,8,OCHRE);
        g.fill(x-1,5,x+1,7,LIGHT);
        g.fill(x-4,8,x+4,9,LIP);
    }

    private static void hoist(GuiGraphics g,int x,int paint,boolean moving,int step) {
        g.fill(x-8,7,x+8,18,INK);
        g.fill(x-6,5,x+6,7,INK);
        g.fill(x-5,6,x+5,7,LIP);
        g.fill(x-7,8,x+7,15,paint);
        g.fill(x-5,8,x+5,16,INK);
        g.fill(x-4,9,x+4,15,STEEL);
        for(int i=-3;i<=3;i+=2) g.fill(x+i,9,x+i+1,14,LIP);
        g.fill(x-6,16,x+6,17,paint);
        g.fill(x-5,18,x-4,23,INK);
        g.fill(x+4,18,x+5,23,INK);
        g.fill(x-2,18,x+2,24,INK);
        g.fill(x-1,18,x,23,LIP);
        int y=moving ? 22+((step/6)&1) : 21;
        g.fill(x-7,y,x+7,y+7,INK);
        g.fill(x-6,y+1,x+6,y+5,paint);
        for(int i=-4;i<=4;i+=4) {
            g.fill(x+i,y+1,x+i+2,y+3,INK);
            g.fill(x+i-1,y+3,x+i+1,y+5,INK);
        }
        g.fill(x-6,y+5,x-3,y+6,LIGHT);
        g.fill(x+3,y+5,x+6,y+6,LIGHT);
        // Sweep a stepped silver helix around a tapered, gunmetal shaft.
        for(int i=0;i<10;i++) {
            int w=Math.min(5,10-i);
            int h=y+7+i;
            g.fill(x-w,h,x+w,h+1,INK);
            g.fill(x-w,h,x,h+1,STEEL);
            for(int j=-w;j<w;j++) {
                int phase=(i+j/3+step)&3;
                if(phase==0) g.fill(x+j,h,x+j+1,h+1,j<0 ? 0xfff0dbc1 : LIP);
            }
        }
        if(moving) {
            g.fill(x-3,38,x+3,40,OCHRE);
            g.fill(x-1,37,x+1,40,LIGHT);
            for(int i=0;i<4;i++) {
                int d=3+((step+i*3)&7),h=39-((step+i*5)&3);
                int left=x+(i%2==0 ? -d : d);
                g.fill(left,h,left+2,h+1,i<2 ? OCHRE : LIGHT);
            }
        }
    }
}

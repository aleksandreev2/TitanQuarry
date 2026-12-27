package dev.titan.client;

import dev.titan.RigTier;
import dev.titan.Titan;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static dev.titan.client.WorkshopUi.*;

/** Four wordless plates for the first shift, in local 175 x 86 coordinates. */
final class FirstShiftArt {
    private static final int PAINT=RigTier.MINI.color, SHADE=0xff117d84, EDGE=0xffadfff0,
        SUN=0xffffefa6, AMBER=0xffff9129, CHROME=0xffb3afbd;
    private static final int[] HILLS={32,29,25,22,25,28,30,28,24,26,28,32,31,33,28,28,26,22,24,28,30,29};
    private final ItemStack core=new ItemStack(Titan.MINI.get()), coal=new ItemStack(Items.COAL);
    private final ItemStack[] drops={new ItemStack(Items.COBBLESTONE),new ItemStack(Items.RAW_IRON),coal};
    private GuiGraphics g;

    @SuppressWarnings("deprecation")
    void draw(GuiGraphics graphics,int page,float seconds) {
        if(page==1) return;
        float t=Math.max(0,Math.min(2,seconds));
        g=graphics;
        try {
            graphics.drawManaged(()->{
                switch(page) {
                    case 0 -> {
                        mine(29,146,43);
                        rig(22,153,103-Math.round(19*ease(t,0,.7f)),ease(t,.67f,1.73f),t);
                    }
                    case 2 -> plan(t);
                    case 3 -> fuel(t);
                    case 4 -> collect(t);
                }
            });
        } finally { g=null; }
    }

    private static float ease(float t,float a,float b) {
        float p=Math.max(0,Math.min(1,(t-a)/(b-a)));
        return p*p*(3-2*p);
    }
    private void box(int x,int y,int w,int h,int color) {
        int x2=Math.min(175,x+w),y2=Math.min(86,y+h);
        if(x2>Math.max(0,x) && y2>Math.max(0,y)) g.fill(Math.max(0,x),Math.max(0,y),x2,y2,color);
    }
    private void plate(int x,int y,int w,int h,int color) {
        box(x,y,w,h,INK);
        box(x+1,y+1,w-2,h-2,color);
        box(x+1,y+1,w-2,1,0x60ffffff);
        box(x+1,y+h-3,w-2,2,0x50000000);
    }
    private void item(ItemStack stack,float x,float y,int size) {
        var p=g.pose();
        p.pushPose();
        p.translate(x-size*.5f,y-size*.5f,0);
        p.scale(size/16f,size/16f,1);
        g.renderItem(stack,0,0);
        p.popPose();
    }
    private void lamp(int x,int y) {
        box(x-6,y-5,13,11,0x25ff9d22);
        box(x-4,y-3,9,7,0x50ffad36);
        box(x-2,y-2,5,5,AMBER);
        box(x-1,y-1,3,3,SUN);
        box(x,y,1,1,IVORY);
    }
    private void glint(int x,int y) {
        box(x-2,y,5,1,GOLD);
        box(x,y-2,1,5,GOLD);
        box(x,y,1,1,IVORY);
    }

    // Sunset above the open cast, with a second, cooler palette below the rails.
    private void mine(int left,int right,int sun) {
        g.fillGradient(0,0,175,42,0xff99375c,0xffffbe58);
        box(0,7,175,10,0x38ff9667);
        box(0,17,175,25,0x40ffbd5e);
        box(sun-11,4,22,16,0x40ffb245);
        box(sun-6,3,12,18,SUN);
        box(sun-9,6,18,12,SUN);
        box(sun-19,12,24,2,0xffffaf63);
        box(sun+8,6,25,2,0xffff9859);
        box(sun+15,5,9,1,0xffff9859);
        for(int i=0;i<HILLS.length;i++) {
            box(8*i,HILLS[i],8,20,0xffbb5341);
            box(8*i,7+HILLS[21-i],8,13,0xff78354a);
        }
        for(int i=0;i<3;i++) {
            int x=114+8*i,y=12-i*3;
            box(x,y,4,29,0xff602f46);
            box(x-1,y,6,2,0xff53253b);
            box(x,y+4,4,2,0xffd46247);
            box(x+2,y-4,5,2,0x66ffd396);
            box(x+6,y-6,8,2,0x45ffd396);
        }
        box(107,29,37,13,0xff582a40);
        for(int x=110;x<141;x+=6) box(x,32,3,2,0xffffab4c);
        box(0,41,175,45,0xff302536);
        for(int row=0;row<5;row++) for(int i=0;i<15;i++) {
            int x=13*i-6*(row&1),y=41+9*row,grain=(i*41+row*19)%7;
            box(x,y,12,8,row==0 ? 0xff995338 : 0xff484052+0x040404*grain);
            box(x+2,y+1,5,1,0x28ffffff);
            box(x+7,y+5,4,2,0x30201429);
            if(row>0 && grain==2) {
                box(x+1,y+4,3,2,PAINT);
                box(x+5,y+2,4,2,AQUA);
            }
        }
        box(0,40,175,2,0xffffa146);
        g.fillGradient(left,41,right,74,0xff54293f,INK);
        for(int y=44;y<73;y+=9) {
            box(left,y,right-left,2,0x35b28080);
            box(left,y,4,8,0x78000000);
            box(right-4,y,4,8,0x78000000);
        }
        box(left,74,right-left,2,0xff9f5642);
    }

    private void tower(int x) {
        plate(x-4,20,9,21,STEEL);
        box(x-2,24,2,14,CHROME);
        for(int y=28;y<38;y+=5) box(x-4,y,9,1,INK);
        plate(x-7,35,15,7,SHADE);
        box(x-5,36,11,1,PAINT);
        plate(x-6,15,13,11,PAINT);
        plate(x-3,16,7,9,STEEL);
        box(x-1,17,2,5,CHROME);
        box(x-4,13,9,2,INK);
        lamp(x,11);
    }

    private void rig(int l,int r,int x,float stroke,float time) {
        plate(l,16,r-l,10,SHADE);
        box(l+1,18,r-l-2,5,INK);
        for(int i=0;i<r-l-2;i++) {
            int y=18+Math.min(i%10,9-i%10);
            box(l+1+i,y,1,2,PAINT);
        }
        box(l+2,17,r-l-4,1,EDGE);
        box(l+2,24,r-l-4,1,PAINT);
        tower(l);
        tower(r);
        for(int s=-1;s<=1;s+=2) {
            int a=(s<0 ? l+10 : r-10);
            box(a-2,41,5,10,INK);
            for(int i=0;i<5;i++) box(a-2-i,53+i*3,5+2*i,3,0x35ffaf3e-i*0x08000000);
            lamp(a,51);
        }
        int y=39+Math.round(stroke*11);
        plate(x-12,12,25,17,STEEL);
        plate(x-9,9,19,18,PAINT);
        box(x-6,13,13,10,INK);
        for(int i=-4;i<=4;i+=2) box(x+i,14,1,7,CHROME);
        box(x-6,27,13,2,SHADE);
        for(int s=-1;s<=1;s+=2) {
            int a=x+s*5;
            box(a-2,29,5,y-29,INK);
            box(a-1,29,2,y-29,CHROME);
            box(a-2,31,5,4,STEEL);
        }
        plate(x-10,y,21,10,PAINT);
        for(int i=-6;i<=6;i+=5) {
            box(x+i,y+2,3,2,INK);
            box(x+i-1,y+4,3,2,INK);
        }
        for(int s=-1;s<=1;s+=2) box(x+s*8-1,y+7,3,2,SUN);
        int spin=Math.round(time*9);
        for(int i=0;i<15;i++) {
            int w=Math.min(6,15-i),h=y+i+10;
            box(x-w,h,2*w+1,1,INK);
            box(x-w,h,w,1,STEEL);
            for(int j=-w;j<=w;j++) {
                int p=(i+spin+(j+6)/3)%5;
                if(p<2) box(x+j,h,1,1,p==0 ? CHROME : RIM);
            }
        }
        if(stroke>.9f) {
            lamp(x,74);
            glint(x-9,71);
            glint(x+6,68);
            box(x+11,72,2,1,AMBER);
        }
    }

    private void plan(float t) {
        // The first cut is one block beyond the controller. Trace the rows away from the operator.
        box(0,0,175,86,0xff42543e);
        for(int j=0;j<9;j++) for(int i=0;i<17;i++) {
            int x=i*11-6,y=j*11-5,n=(i*71+j*37+i*j*13)%11;
            boolean rock=x+n>141-j*2 || x+n<19-j;
            int tile=rock ? 0xff5c5960+0x030303*n : 0xff577541+0x030401*n;
            box(x,y,11,11,tile);
            box(x+n/2,y+2,5,2,0x21ffffac);
            box(x+7,y+5,3,2,0x300e1824);
            if(n==4 && !rock) {
                box(x+3,y+3,2,6,0xff426235);
                box(x+1,y+5,6,2,0xffb4cf64);
                box(x+2,y+4,2,2,SUN);
            }
        }
        box(57,5,61,59,0x70302b26);
        box(59,5,57,57,INK);
        for(int j=0;j<5;j++) for(int i=0;i<5;i++) {
            int x=60+11*i,y=6+11*j;
            float start=.12f+(4-j)*.2f;
            boolean traced=t>=start;
            box(x,y,10,10,traced ? ((i+j)%2==0 ? 0xff146469 : 0xff227b74) : 0xff5d6643);
            box(x+1,y+1,8,1,traced ? 0xff469994 : 0xff8c955c);
            box(x+5,y+6,3,2,0x30131623);
            if(traced && t<start+.24f) box(x,y,10,10,0x55fff1a1);
        }
        int height=Math.round(56*ease(t,0,1.1f));
        box(59,60,57,2,GOLD);
        box(59,61-height,2,height,GOLD);
        box(114,61-height,2,height,GOLD);
        box(59,61-height,57,2,GOLD);
        for(int s=-1;s<=1;s+=2) {
            int corner=87+s*28;
            box(corner-2,59,5,5,SUN);
            box(corner-2,59-height,5,5,SUN);
            int a=87+s*42;
            box(a-2,22,5,33,INK);
            box(a-1,22,3,32,GOLD);
            for(int k=0;k<8;k++) {
                box(a-k,12+k,2*k+1,4,INK);
                if(k>0) box(a-k+1,13+k,2*k-1,2,GOLD);
            }
        }
        plate(80,61,15,15,GOLD);
        box(82,63,11,11,INK);
        item(core,87.5f,68.5f,14);
        // Shoulders, gloves and the crown of the operator's hard hat, looking north.
        plate(79,78,17,8,SHADE);
        for(int i=0;i<2;i++) box(80+i*12,78,3,4,0xffe8a577);
        plate(83,76,9,9,AMBER);
        box(84,77,7,4,GOLD);
        box(85,77,2,4,SUN);
    }

    private void chevrons(int x,int y,boolean lit) {
        for(int i=0;i<2;i++) for(int j=-4;j<=4;j++) {
            int u=x+7*i-Math.abs(j);
            box(u-1,y+j,6,1,INK);
            box(u,y+j,3,1,lit ? GOLD : RIM);
        }
    }

    private void socket(int cx,int cy,boolean fuel) {
        plate(cx-12,cy-12,24,24,fuel ? GOLD : RIM);
        box(cx-10,cy-10,20,20,INK);
        box(cx-9,cy-9,18,18,0xff696978);
    }

    private void fuel(float t) {
        mine(111,156,91);
        float run=ease(t,1.05f,1.86f);
        rig(104,163,134,run,Math.max(0,t-1));
        plate(6,8,83,70,STEEL);
        socket(24,28,false);
        socket(71,28,true);
        chevrons(42,28,true);
        float a=ease(t,.14f,.86f);
        int press=t>.94f && t<1.19f ? 2 : 0;
        plate(12,46+press,70,24-press,GOLD);
        for(int i=0;i<12;i++) {
            int h=7-i*3/5;
            box(42+i,57+press-h,1,2*h+1,BROWN);
        }
        for(int i=0;i<4;i++) box(17+i*16,72,13,2,t>=1.04f+i*.1f ? MINT : INK);
        // Keep one piece of coal in the player slot to make the still frame legible.
        item(coal,24,28,16);
        item(coal,24+47*a,28-48*a*(1-a),18);
    }

    private void collect(float t) {
        mine(18,62,75);
        rig(11,69,40,1,Math.min(t,1.4f));
        plate(88,22,83,46,STEEL);
        plate(98,16,63,9,SHADE);
        for(int x=104;x<157;x+=7) box(x,19,4,2,PAINT);
        chevrons(75,44,true);
        for(int i=0;i<drops.length;i++) {
            int cx=104+25*i;
            socket(cx,44,false);
            float start=.08f+.39f*i;
            float a=ease(t,start,start+.82f);
            box(cx-6,59,12,3,a>=1 ? MINT : INK);
            if(a<=0) continue;
            if(a==1) glint(cx+8,34);
            item(drops[i],46+(cx-46)*a,67-23*a-128*a*(1-a),16);
        }
    }
}
